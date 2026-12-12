package com.mishkat.livethemes;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Home-screen widgets: next prayer and a live countdown.
 * The countdown is a Chronometer, so it ticks without waking the app;
 * an alarm at the next prayer time moves the widget on to the following prayer.
 * City, calculation method and GPS location come from the app's own prayer settings.
 */
public abstract class PrayerWidget extends AppWidgetProvider {

    static final String ACTION_TICK = "com.mishkat.livethemes.PRAYER_WIDGET_TICK";

    static final int[] CELL = {R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5};
    static final int[] CELL_NAME = {R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5};
    static final int[] CELL_TIME = {R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5};

    static final int GOLD = 0xFFEBCE86, CREAM = 0xFFFFEFD0, NAVY = 0xFF0F2350;

    /** Small widget: next prayer + countdown. */
    public static class Small extends PrayerWidget {
        @Override int layout() { return R.layout.widget_prayer_small; }
    }

    /** Large widget: next prayer + countdown + all six times. */
    public static class Large extends PrayerWidget {
        @Override int layout() { return R.layout.widget_prayer_large; }
    }

    abstract int layout();

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        updateAll(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (ACTION_TICK.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a) || Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            updateAll(c);
        }
    }

    @Override
    public void onDisabled(Context c) {
        if (!hasAnyWidget(c)) cancelAlarm(c);
    }

    // ------------------------------------------------------------------ data

    static final class Next {
        long[] times;      // today's six times (Fajr..Isha)
        int index;         // index of the next prayer (never 1 = sunrise)
        long target;       // its time in millis
        boolean tomorrow;  // next prayer is tomorrow's Fajr
        String place;
        TimeZone zone;
    }

    static Next compute(Context c) {
        SharedPreferences p = c.getSharedPreferences(ClockRenderer.PREFS, Context.MODE_PRIVATE);
        int city = Math.max(0, Math.min(p.getInt("prayer_city", 0), PrayerRenderer.CITIES.length - 1));
        int method = Math.max(0, Math.min(p.getInt("prayer_method", 0), PrayerRenderer.METHODS.length - 1));
        boolean gps = p.getBoolean("prayer_gps", false);
        boolean ramadan = p.getBoolean("prayer_ramadan", false);
        double lat = gps ? p.getFloat("prayer_lat", 30.0444f) : PrayerRenderer.LAT[city];
        double lon = gps ? p.getFloat("prayer_lon", 31.2357f) : PrayerRenderer.LON[city];

        Next n = new Next();
        n.zone = gps ? TimeZone.getDefault() : TimeZone.getTimeZone("Africa/Cairo");
        n.place = gps ? "موقعي" : PrayerRenderer.CITIES[city];
        Calendar now = Calendar.getInstance(n.zone);
        long ms = now.getTimeInMillis();
        n.times = PrayerRenderer.times(now, lat, lon, method, ramadan);
        n.index = -1;
        for (int i = 0; i < 6; i++) {
            if (i != 1 && n.times[i] > ms) { n.index = i; n.target = n.times[i]; break; }
        }
        if (n.index < 0) {
            Calendar t = (Calendar) now.clone();
            t.add(Calendar.DATE, 1);
            n.index = 0;
            n.target = PrayerRenderer.times(t, lat, lon, method, ramadan)[0];
            n.tomorrow = true;
        }
        return n;
    }

    // ------------------------------------------------------------------ drawing

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Next n = compute(c);
        render(c, m, Small.class, R.layout.widget_prayer_small, n);
        render(c, m, Large.class, R.layout.widget_prayer_large, n);
        if (hasAnyWidget(c)) {
            // wake at the next prayer or at midnight (to roll the date), whichever comes first
            Calendar mid = Calendar.getInstance();
            mid.add(Calendar.DATE, 1);
            mid.set(Calendar.HOUR_OF_DAY, 0); mid.set(Calendar.MINUTE, 0); mid.set(Calendar.SECOND, 5); mid.set(Calendar.MILLISECOND, 0);
            scheduleAlarm(c, Math.min(n.target, mid.getTimeInMillis()));
        }
    }

    static void render(Context c, AppWidgetManager m, Class<?> cls, int layout, Next n) {
        int[] ids = m.getAppWidgetIds(new ComponentName(c, cls));
        if (ids == null || ids.length == 0) return;
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);

        rv.setTextViewText(R.id.next_name, PrayerRenderer.N[n.index] + " - " + PrayerRenderer.time(n.target, n.zone));
        java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.US);
        rv.setTextViewText(R.id.date, df.format(new java.util.Date()));
        long remaining = Math.max(0, n.target - System.currentTimeMillis());
        rv.setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + remaining, null, true);
        rv.setChronometerCountDown(R.id.countdown, true);

        if (layout == R.layout.widget_prayer_large) {
            rv.setTextViewText(R.id.footer, n.place + "  ·  " + hijri(n.zone));
            for (int i = 0; i < 6; i++) {
                boolean on = i == n.index;
                rv.setTextViewText(CELL_NAME[i], PrayerRenderer.N[i]);
                rv.setTextViewText(CELL_TIME[i], shortTime(n.times[i], n.zone));
                rv.setInt(CELL[i], "setBackgroundResource", on ? R.drawable.widget_cell_on : R.drawable.widget_cell_off);
                rv.setTextColor(CELL_NAME[i], on ? NAVY : GOLD);
                rv.setTextColor(CELL_TIME[i], on ? NAVY : CREAM);
            }
        }

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.root, pi);

        m.updateAppWidget(ids, rv);
    }

    static String shortTime(long t, TimeZone zone) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("h:mm", java.util.Locale.US);
        f.setTimeZone(zone);
        return f.format(new java.util.Date(t));
    }

    static String hijri(TimeZone zone) {
        try {
            String[] months = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
                    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
            android.icu.util.IslamicCalendar h = new android.icu.util.IslamicCalendar();
            h.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
            h.setTimeZone(android.icu.util.TimeZone.getTimeZone(zone.getID()));
            h.setTimeInMillis(System.currentTimeMillis());
            return h.get(android.icu.util.Calendar.DAY_OF_MONTH) + " " + months[h.get(android.icu.util.Calendar.MONTH)]
                    + " " + h.get(android.icu.util.Calendar.EXTENDED_YEAR) + " هـ";
        } catch (Throwable t) {
            return "";
        }
    }

    // ------------------------------------------------------------------ alarm

    static boolean hasAnyWidget(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m.getAppWidgetIds(new ComponentName(c, Small.class)).length > 0
                || m.getAppWidgetIds(new ComponentName(c, Large.class)).length > 0;
    }

    static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, Small.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void scheduleAlarm(Context c, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = tickIntent(c);
        long when = at + 1000;
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else {
                am.setWindow(AlarmManager.RTC_WAKEUP, when, 60_000, pi);
            }
        } catch (SecurityException e) {
            am.setWindow(AlarmManager.RTC_WAKEUP, when, 60_000, pi);
        }
    }

    static void cancelAlarm(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tickIntent(c));
    }
}

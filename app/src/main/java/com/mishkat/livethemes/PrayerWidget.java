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

    static final String KEY_THEME = "widget_theme", KEY_DESIGN = "widget_design", KEY_OPACITY = "widget_opacity";
    static final String[] DESIGN_NAMES = {"أربعة عناصر", "مختصر", "عدّاد كبير"};
    static final int[] SMALL_LAYOUTS = {R.layout.widget_prayer_small, R.layout.widget_prayer_small_b, R.layout.widget_prayer_small_c};

    static final String[] THEME_NAMES = {"كحلي وذهبي", "زمردي وذهبي", "أسود وذهبي", "عاجي وذهبي", "أبيض وأزرق", "شفاف", "بدون خلفية"};
    static final int[] SWATCH_BG = {0xFF0F2350, 0xFF0B5A41, 0xFF0A0A0A, 0xFFF7EEDB, 0xFFFFFFFF, 0x66000000, 0x00000000};
    static final int[] SWATCH_ACCENT = {GOLD, GOLD, GOLD, 0xFFC9A04E, 0xFF1A3FD0, 0xFFFFFFFF, 0xFFFFFFFF};
    static final int[] BG = {R.drawable.widget_bg, R.drawable.widget_bg_emerald, R.drawable.widget_bg_black,
            R.drawable.widget_bg_ivory, R.drawable.widget_bg_white, R.drawable.widget_bg_glass, R.drawable.widget_bg_glass};
    //                    prayer name  main text   countdown   muted
    static final int[][] COLORS = {
            {GOLD, CREAM, 0xFFFF8A7A, 0xFFB9AD8C},
            {GOLD, CREAM, 0xFFFFA08F, 0xFFB9C9B4},
            {GOLD, CREAM, 0xFFFF8A7A, 0xFFAAAAAA},
            {0xFF7A5A1E, 0xFF3B2F1A, 0xFFB23A2E, 0xFF8C7A55},
            {0xFF1A3FD0, 0xFF1A3FD0, 0xFFC00000, 0xFF555555},
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFD27A, 0xFFDDDDDD},
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFD27A, 0xFFF0F0F0},
    };
    /** Background per theme at 0%, 10% … 100% opacity (prepared drawables: no alpha call needed in the widget). */
    static final int[][] BG_LEVEL = {
            {R.drawable.widget_bg_0_0, R.drawable.widget_bg_0_1, R.drawable.widget_bg_0_2, R.drawable.widget_bg_0_3, R.drawable.widget_bg_0_4, R.drawable.widget_bg_0_5, R.drawable.widget_bg_0_6, R.drawable.widget_bg_0_7, R.drawable.widget_bg_0_8, R.drawable.widget_bg_0_9, R.drawable.widget_bg_0_10},
            {R.drawable.widget_bg_1_0, R.drawable.widget_bg_1_1, R.drawable.widget_bg_1_2, R.drawable.widget_bg_1_3, R.drawable.widget_bg_1_4, R.drawable.widget_bg_1_5, R.drawable.widget_bg_1_6, R.drawable.widget_bg_1_7, R.drawable.widget_bg_1_8, R.drawable.widget_bg_1_9, R.drawable.widget_bg_1_10},
            {R.drawable.widget_bg_2_0, R.drawable.widget_bg_2_1, R.drawable.widget_bg_2_2, R.drawable.widget_bg_2_3, R.drawable.widget_bg_2_4, R.drawable.widget_bg_2_5, R.drawable.widget_bg_2_6, R.drawable.widget_bg_2_7, R.drawable.widget_bg_2_8, R.drawable.widget_bg_2_9, R.drawable.widget_bg_2_10},
            {R.drawable.widget_bg_3_0, R.drawable.widget_bg_3_1, R.drawable.widget_bg_3_2, R.drawable.widget_bg_3_3, R.drawable.widget_bg_3_4, R.drawable.widget_bg_3_5, R.drawable.widget_bg_3_6, R.drawable.widget_bg_3_7, R.drawable.widget_bg_3_8, R.drawable.widget_bg_3_9, R.drawable.widget_bg_3_10},
            {R.drawable.widget_bg_4_0, R.drawable.widget_bg_4_1, R.drawable.widget_bg_4_2, R.drawable.widget_bg_4_3, R.drawable.widget_bg_4_4, R.drawable.widget_bg_4_5, R.drawable.widget_bg_4_6, R.drawable.widget_bg_4_7, R.drawable.widget_bg_4_8, R.drawable.widget_bg_4_9, R.drawable.widget_bg_4_10},
            {R.drawable.widget_bg_5_0, R.drawable.widget_bg_5_1, R.drawable.widget_bg_5_2, R.drawable.widget_bg_5_3, R.drawable.widget_bg_5_4, R.drawable.widget_bg_5_5, R.drawable.widget_bg_5_6, R.drawable.widget_bg_5_7, R.drawable.widget_bg_5_8, R.drawable.widget_bg_5_9, R.drawable.widget_bg_5_10},
            {R.drawable.widget_bg_6_0, R.drawable.widget_bg_6_1, R.drawable.widget_bg_6_2, R.drawable.widget_bg_6_3, R.drawable.widget_bg_6_4, R.drawable.widget_bg_6_5, R.drawable.widget_bg_6_6, R.drawable.widget_bg_6_7, R.drawable.widget_bg_6_8, R.drawable.widget_bg_6_9, R.drawable.widget_bg_6_10}};
    static final int[] DIVIDER = {R.drawable.widget_divider_0, R.drawable.widget_divider_1, R.drawable.widget_divider_2,
            R.drawable.widget_divider_3, R.drawable.widget_divider_4, R.drawable.widget_divider_5,
            R.drawable.widget_divider_6};
    static final boolean[] LIGHT = {false, false, false, true, true, false, false};

    /** A colour per prayer: Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha (light tints for dark themes, deeper for light ones). */
    static final int[] PRAYER_TINT = {0xFF8FB8FF, 0xFFFFC27A, 0xFFF3D27A, 0xFFF0A860, 0xFFFF9A8A, 0xFFC4B0FF};
    static final int[] PRAYER_DEEP = {0xFF1F55C0, 0xFFC0661A, 0xFF9A7414, 0xFFB5560E, 0xFFC0392B, 0xFF5B3FB0};
    static final int[] CELL_ON = {R.drawable.widget_cell_on_0, R.drawable.widget_cell_on_1, R.drawable.widget_cell_on_2,
            R.drawable.widget_cell_on_3, R.drawable.widget_cell_on_4, R.drawable.widget_cell_on_5};

    static int theme(Context c) {
        int t = c.getSharedPreferences(ClockRenderer.PREFS, Context.MODE_PRIVATE).getInt(KEY_THEME, 0);
        return t < 0 || t >= THEME_NAMES.length ? 0 : t;
    }

    static int smallLayout(Context c) {
        int d = c.getSharedPreferences(ClockRenderer.PREFS, Context.MODE_PRIVATE).getInt(KEY_DESIGN, 0);
        return SMALL_LAYOUTS[d < 0 || d >= SMALL_LAYOUTS.length ? 0 : d];
    }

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
        render(c, m, Small.class, smallLayout(c), n);
        render(c, m, Large.class, R.layout.widget_prayer_large, n);
        try { CalendarWidget.updateAll(c); } catch (Exception ignored) { }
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
        m.updateAppWidget(ids, build(c, layout, n));
    }

    /** The widget's views for one layout, in the chosen colour theme. Also used for the in-app preview. */
    static RemoteViews build(Context c, int layout, Next n) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);
        int t = theme(c);
        int[] col = COLORS[t];

        int opacity = c.getSharedPreferences(ClockRenderer.PREFS, Context.MODE_PRIVATE).getInt(KEY_OPACITY, 100);
        rv.setImageViewResource(R.id.bg, BG_LEVEL[t][Math.round(Math.max(0, Math.min(100, opacity)) / 10f)]);
        rv.setTextViewText(R.id.next_name, PrayerRenderer.N[n.index] + " - " + PrayerRenderer.time(n.target, n.zone));
        java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.US);
        rv.setTextViewText(R.id.date, df.format(new java.util.Date()));
        long remaining = Math.max(0, n.target - System.currentTimeMillis());
        rv.setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + remaining, null, true);
        rv.setChronometerCountDown(R.id.countdown, true);
        rv.setTextColor(R.id.next_name, col[0]);
        rv.setTextColor(R.id.clock, col[1]);
        rv.setTextColor(R.id.countdown, col[2]);
        rv.setTextColor(R.id.date, col[2]);
        rv.setInt(R.id.divider, "setBackgroundResource", DIVIDER[t]);
        rv.setTextColor(R.id.label, col[3]);

        if (layout == R.layout.widget_prayer_large) {
            rv.setTextViewText(R.id.footer, n.place + "  ·  " + hijri(n.zone));
            rv.setTextColor(R.id.footer, col[1]);
            for (int i = 0; i < 6; i++) {
                boolean on = i == n.index;
                int tint = LIGHT[t] ? PRAYER_DEEP[i] : PRAYER_TINT[i];
                rv.setTextViewText(CELL_NAME[i], PrayerRenderer.N[i]);
                rv.setTextViewText(CELL_TIME[i], shortTime(n.times[i], n.zone));
                rv.setInt(CELL[i], "setBackgroundResource", on ? CELL_ON[i] : R.drawable.widget_cell_off);
                rv.setTextColor(CELL_NAME[i], on ? NAVY : tint);
                rv.setTextColor(CELL_TIME[i], on ? NAVY : col[1]);
            }
        }

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.root, pi);
        return rv;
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
                || m.getAppWidgetIds(new ComponentName(c, Large.class)).length > 0
                || CalendarWidget.hasAny(c);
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

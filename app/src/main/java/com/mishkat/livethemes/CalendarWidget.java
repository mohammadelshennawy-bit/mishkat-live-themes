package com.mishkat.livethemes;

import android.Manifest;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Home-screen calendar: today on top and tomorrow below it, from the calendars synced
 * on the phone (the Google account's calendars). Same colour themes and transparency as the prayer widget.
 */
public abstract class CalendarWidget extends AppWidgetProvider {

    /** 4 × 1: one line per day (first event, then "+N"). */
    public static class Small extends CalendarWidget { }

    /** 4 × 2: up to three lines per day. */
    public static class Large extends CalendarWidget { }

    static final int[] T_EV = {R.id.today_e0, R.id.today_e1, R.id.today_e2, R.id.today_e3};
    static final int[] N_EV = {R.id.tom_e0, R.id.tom_e1, R.id.tom_e2, R.id.tom_e3};

    static final String[] DAYS = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
    static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو",
            "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        PrayerWidget.updateAll(c);   // refreshes this widget too, and schedules the midnight refresh
    }

    static boolean hasAny(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m.getAppWidgetIds(new ComponentName(c, Small.class)).length > 0
                || m.getAppWidgetIds(new ComponentName(c, Large.class)).length > 0;
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] s = m.getAppWidgetIds(new ComponentName(c, Small.class));
        int[] l = m.getAppWidgetIds(new ComponentName(c, Large.class));
        if (s.length == 0 && l.length == 0) return;
        List<Ev>[] days = load(c);
        if (s.length > 0) m.updateAppWidget(s, build(c, R.layout.widget_calendar_small, days));
        if (l.length > 0) m.updateAppWidget(l, build(c, R.layout.widget_calendar_large, days));
    }

    static boolean permitted(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    // ------------------------------------------------------------------ data

    static final class Ev {
        String title;
        long begin;
        boolean allDay;
        int color;
    }

    static long startOfDay(int addDays) {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, 0);
        k.set(Calendar.MINUTE, 0);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        k.add(Calendar.DATE, addDays);
        return k.getTimeInMillis();
    }

    /** Events of today [0] and tomorrow [1]; null when the calendar permission is missing. */
    @SuppressWarnings("unchecked")
    static List<Ev>[] load(Context c) {
        if (!permitted(c)) return null;
        List<Ev>[] out = new List[]{new ArrayList<Ev>(), new ArrayList<Ev>()};
        long d0 = startOfDay(0), d1 = startOfDay(1), d2 = startOfDay(2);
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        // all-day events are stored in UTC: widen the window by a day on both sides, then filter
        ContentUris.appendId(b, d0 - 86400000L);
        ContentUris.appendId(b, d2 + 86400000L);
        String[] proj = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.DISPLAY_COLOR};
        try (Cursor cur = c.getContentResolver().query(b.build(), proj,
                CalendarContract.Instances.VISIBLE + "=1", null, CalendarContract.Instances.BEGIN + " ASC")) {
            if (cur == null) return out;
            int tzOff = TimeZone.getDefault().getOffset(d0);
            while (cur.moveToNext()) {
                Ev e = new Ev();
                e.title = cur.getString(0);
                if (e.title == null || e.title.trim().isEmpty()) e.title = "(بدون عنوان)";
                long begin = cur.getLong(1), end = cur.getLong(2);
                e.allDay = cur.getInt(3) == 1;
                e.color = cur.isNull(4) ? 0xFF8FB8FF : (cur.getInt(4) | 0xFF000000);
                e.begin = begin;
                if (e.allDay) {   // shift UTC midnights to local midnights
                    begin -= tzOff;
                    end -= tzOff;
                }
                if (end <= begin) end = begin + 1;
                if (begin < d1 && end > d0) out[0].add(e);
                if (begin < d2 && end > d1) out[1].add(e);
            }
        } catch (Exception ignored) {
        }
        for (List<Ev> day : out) {
            // all-day events first, then by start time
            java.util.Collections.sort(day, (x, y) -> x.allDay != y.allDay ? (x.allDay ? -1 : 1) : Long.compare(x.begin, y.begin));
        }
        return out;
    }

    // ------------------------------------------------------------------ drawing

    static String head(String word, int addDays, boolean month) {
        Calendar k = Calendar.getInstance();
        k.add(Calendar.DATE, addDays);
        return word + " · " + DAYS[k.get(Calendar.DAY_OF_WEEK) - 1] + " " + k.get(Calendar.DAY_OF_MONTH)
                + (month ? " " + MONTHS[k.get(Calendar.MONTH)] : "");
    }

    static RemoteViews build(Context c, int layout, List<Ev>[] days) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);
        SharedPreferences p = c.getSharedPreferences(ClockRenderer.PREFS, Context.MODE_PRIVATE);
        int t = PrayerWidget.theme(c);
        int[] col = PrayerWidget.COLORS[t];
        int opacity = Math.max(0, Math.min(100, p.getInt(PrayerWidget.KEY_OPACITY, 100)));
        rv.setImageViewResource(R.id.bg, PrayerWidget.BG_LEVEL[t][Math.round(opacity / 10f)]);
        rv.setInt(R.id.divider, "setBackgroundResource", PrayerWidget.DIVIDER[t]);

        boolean small = layout == R.layout.widget_calendar_small;
        rv.setTextViewText(R.id.today_head, head("اليوم", 0, !small));
        rv.setTextViewText(R.id.tom_head, head("غدًا", 1, !small));
        rv.setTextColor(R.id.today_head, col[0]);
        rv.setTextColor(R.id.tom_head, col[0]);

        int slots = small ? 1 : 3;
        fill(rv, T_EV, days == null ? null : days[0], slots, col, true);
        fill(rv, N_EV, days == null ? null : days[1], slots, col, false);

        // tap a day: open the phone's calendar on that day; without permission: open the app to grant it
        PendingIntent today, tomorrow;
        if (days == null) {
            Intent open = new Intent(c, MainActivity.class).putExtra("tab", MainActivity.TAB_WIDGETS);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            today = tomorrow = PendingIntent.getActivity(c, 30, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            today = dayIntent(c, 0, 31);
            tomorrow = dayIntent(c, 1, 32);
        }
        rv.setOnClickPendingIntent(R.id.col_today, today);
        rv.setOnClickPendingIntent(R.id.col_tom, tomorrow);
        return rv;
    }

    static PendingIntent dayIntent(Context c, int addDays, int req) {
        Uri.Builder b = CalendarContract.CONTENT_URI.buildUpon().appendPath("time");
        ContentUris.appendId(b, startOfDay(addDays) + 9 * 3600000L);
        Intent i = new Intent(Intent.ACTION_VIEW, b.build());
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void fill(RemoteViews rv, int[] ids, List<Ev> evs, int slots, int[] col, boolean first) {
        for (int i = 0; i < ids.length; i++) {
            rv.setViewVisibility(ids[i], i < slots ? View.VISIBLE : View.GONE);
            rv.setTextViewText(ids[i], "");
            rv.setTextColor(ids[i], col[1]);
        }
        if (evs == null) {
            rv.setTextViewText(ids[0], first ? "اضغط لمنح إذن قراءة التقويم" : "—");
            rv.setTextColor(ids[0], col[3]);
            return;
        }
        if (evs.isEmpty()) {
            rv.setTextViewText(ids[0], "لا مواعيد");
            rv.setTextColor(ids[0], col[3]);
            return;
        }
        int n = evs.size();
        for (int i = 0; i < slots && i < n; i++) {
            if (i == slots - 1 && n > slots && slots > 1) {
                rv.setTextViewText(ids[i], "+" + (n - slots + 1) + " مواعيد أخرى");
                rv.setTextColor(ids[i], col[3]);
                break;
            }
            Ev e = evs.get(i);
            SpannableStringBuilder sb = new SpannableStringBuilder();
            sb.append("● ");
            sb.setSpan(new ForegroundColorSpan(e.color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int s = sb.length();
            sb.append(e.allDay ? "طوال اليوم" : PrayerRenderer.time(e.begin, TimeZone.getDefault()));
            sb.setSpan(new ForegroundColorSpan(col[2]), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append("  ").append(e.title);
            if (slots == 1 && n > 1) {   // one line only: count the rest at its end
                int m = sb.length();
                sb.append("  +").append(String.valueOf(n - 1));
                sb.setSpan(new ForegroundColorSpan(col[3]), m, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            rv.setTextViewText(ids[i], sb);
        }
    }
}

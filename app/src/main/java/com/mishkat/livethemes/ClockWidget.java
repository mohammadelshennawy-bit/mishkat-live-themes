package com.mishkat.livethemes;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.widget.RemoteViews;

/**
 * Home-screen analog clock in the same design as the lock-screen clock (shape, colours, markers, hands).
 * The dial and each hand are drawn once as pictures; Android's AnalogClock turns the hands,
 * so the widget keeps time without the app running. Custom designs need Android 12+;
 * older phones show the default Mishkat dial.
 */
public class ClockWidget extends AppWidgetProvider {

    static final String KEY_FACE_OPACITY = "wclock_face_opacity";
    static final int SIZE = 480;

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        updateAll(c);
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ClockWidget.class));
        if (ids == null || ids.length == 0) return;
        m.updateAppWidget(ids, build(c));
    }

    static RemoteViews build(Context c) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
        if (Build.VERSION.SDK_INT >= 31) {
            SharedPreferences p = c.getSharedPreferences(ClockRenderer.PREFS, Context.MODE_PRIVATE);
            ClockRenderer.Style st = ClockRenderer.Style.from(p);
            int opacity = Math.max(0, Math.min(100, p.getInt(KEY_FACE_OPACITY, 100)));
            rv.setIcon(R.id.analog, "setDial", Icon.createWithBitmap(dial(c, st, opacity)));
            rv.setIcon(R.id.analog, "setHourHand", Icon.createWithBitmap(hand(st, 0)));
            rv.setIcon(R.id.analog, "setMinuteHand", Icon.createWithBitmap(hand(st, 1)));
            rv.setIcon(R.id.analog, "setSecondHand", Icon.createWithBitmap(st.seconds ? hand(st, 2)
                    : Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)));
        }
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        rv.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return rv;
    }

    /** Scale used by ClockRenderer: its sizes are fractions of the screen width w, with dial radius R = 0.31 w. */
    static float radius() { return SIZE * 0.46f; }
    static int unit() { return Math.round(radius() / 0.31f); }

    /** Dial: face (with adjustable transparency), rim, minute ticks, hour markers and the Mishkat name. */
    static Bitmap dial(Context c, ClockRenderer.Style st, int opacity) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        ClockRenderer.Palette pal = ClockRenderer.PALETTES[st.palette];
        float R = radius(), cx = SIZE / 2f, cy = SIZE / 2f;
        int w = unit();

        cv.saveLayerAlpha(0, 0, SIZE, SIZE, Math.round(255 * opacity / 100f));
        ClockRenderer.drawFace(cv, w, cx, cy, R, st.shape, pal);
        cv.restore();
        // keep the rim solid even when the face is see-through
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeJoin(Paint.Join.ROUND);
        rim.setColor(pal.rim);
        rim.setStrokeWidth(w * 0.011f);
        Path face = ClockRenderer.shapePath(st.shape, cx, cy, R);
        cv.drawPath(face, rim);

        float markR = R * ClockRenderer.markScale(st.shape);
        if (st.ticks) ClockRenderer.minuteTicks(cv, w, cx, cy, markR, pal.mark);
        ClockRenderer.drawMarks(cv, w, cx, cy, markR, st.marks, pal, ClockRenderer.font(c), false, false);
        Paint brand = ClockRenderer.plain(ClockRenderer.font(c), w * 0.032f, pal.num);
        brand.setAlpha(190);
        cv.drawText("مشكاة", cx, cy - R * 0.30f, brand);
        return b;
    }

    /** One hand pointing at 12, on a canvas the size of the dial (AnalogClock rotates it about the centre). */
    static Bitmap hand(ClockRenderer.Style st, int which) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        ClockRenderer.Palette pal = ClockRenderer.PALETTES[st.palette];
        float R = radius(), cx = SIZE / 2f, cy = SIZE / 2f;
        int w = unit();
        float L = R * ClockRenderer.markScale(st.shape);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(pal.hand);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setShadowLayer(w * 0.008f, 0, w * 0.004f, 0x88000000);
        if (which == 0) {
            if (st.hands == 0) ClockRenderer.dauphine(cv, cx, cy, 0, L * 0.58f, w * 0.026f, p);
            else ClockRenderer.line(cv, cx, cy, 0, L * 0.55f, w * 0.03f, st.hands == 1 ? w * 0.022f : w * 0.011f, p);
        } else if (which == 1) {
            if (st.hands == 0) ClockRenderer.dauphine(cv, cx, cy, 0, L * 0.88f, w * 0.022f, p);
            else ClockRenderer.line(cv, cx, cy, 0, L * 0.85f, w * 0.03f, st.hands == 1 ? w * 0.014f : w * 0.008f, p);
            if (!st.seconds) centre(cv, w, cx, cy, pal.hand, pal);
        } else {
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
            s.setColor(pal.sec);
            s.setStrokeCap(Paint.Cap.ROUND);
            s.setShadowLayer(w * 0.006f, 0, w * 0.003f, 0x77000000);
            ClockRenderer.line(cv, cx, cy, 0, L * 0.95f, L * 0.22f, w * 0.005f, s);
            s.setStyle(Paint.Style.STROKE);
            s.setStrokeWidth(w * 0.004f);
            cv.drawCircle(cx, cy + L * 0.16f, w * 0.012f, s);
            centre(cv, w, cx, cy, pal.sec, pal);
        }
        return b;
    }

    static void centre(Canvas cv, int w, float cx, float cy, int color, ClockRenderer.Palette pal) {
        Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
        d.setColor(color);
        cv.drawCircle(cx, cy, w * 0.020f, d);
        d.setColor(pal.faceBottom);
        cv.drawCircle(cx, cy, w * 0.008f, d);
    }
}

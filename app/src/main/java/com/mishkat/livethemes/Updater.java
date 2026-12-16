package com.mishkat.livethemes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * In-app updates from the GitHub Releases of this app's repository.
 * Checks the latest release, and if it is newer than the installed version offers to download it
 * and opens Android's installer, which installs it over the current app (same signing key).
 */
public final class Updater {

    static final String LATEST = "https://api.github.com/repos/mohammadelshennawy-bit/mishkat-live-themes/releases/latest";
    static final String PREFS = "updater";
    static final long DAY = 24L * 60 * 60 * 1000;

    private static long pendingId = -1;

    private Updater() {}

    /** Called when the app opens: checks at most once a day, silently if there is nothing new. */
    public static void autoCheck(Activity a) {
        SharedPreferences p = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = p.getLong("last_check", 0);
        if (System.currentTimeMillis() - last < DAY) return;
        p.edit().putLong("last_check", System.currentTimeMillis()).apply();
        check(a, false);
    }

    /** Checks now. With manual = true it also reports "you have the latest version" and errors. */
    public static void check(Activity a, boolean manual) {
        if (manual) toast(a, "جارٍ البحث عن تحديث…");
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                JSONObject rel = new JSONObject(read(c.getInputStream()));
                String tag = rel.optString("tag_name", "");
                String notes = rel.optString("body", "");
                String apk = null;
                JSONArray assets = rel.optJSONArray("assets");
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    JSONObject as = assets.getJSONObject(i);
                    if (as.optString("name").toLowerCase().endsWith(".apk")) { apk = as.optString("browser_download_url"); break; }
                }
                String current = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
                final String url = apk;
                if (url != null && newer(tag, current)) {
                    a.runOnUiThread(() -> offer(a, tag, notes, url));
                } else if (manual) {
                    a.runOnUiThread(() -> toast(a, "لديك أحدث إصدار (" + current + ") ✓"));
                }
            } catch (Exception e) {
                if (manual) a.runOnUiThread(() -> toast(a, "تعذّر البحث عن تحديث؛ تأكد من الاتصال بالإنترنت"));
            }
        }).start();
    }

    /** true if version tag (e.g. "v1.5.2") is higher than the installed one ("1.5.0"). */
    static boolean newer(String tag, String current) {
        int[] a = parse(tag), b = parse(current);
        for (int i = 0; i < 4; i++) {
            if (a[i] != b[i]) return a[i] > b[i];
        }
        return false;
    }

    static int[] parse(String v) {
        int[] out = new int[4];
        if (v == null) return out;
        String[] parts = v.replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < parts.length && i < 4; i++) {
            try { out[i] = Integer.parseInt(parts[i]); } catch (Exception ignored) { }
        }
        return out;
    }

    static void offer(Activity a, String tag, String notes, String url) {
        if (a.isFinishing()) return;
        String msg = "يتوفر إصدار جديد من التطبيق: " + tag.replace("v", "")
                + (notes.trim().isEmpty() ? "" : "\n\n" + notes.trim())
                + "\n\nيُثبَّت فوق الإصدار الحالي دون أن تفقد إعداداتك.";
        new AlertDialog.Builder(a)
                .setTitle("تحديث متاح")
                .setMessage(msg)
                .setPositiveButton("تحديث الآن", (d, w) -> download(a, url, tag))
                .setNegativeButton("لاحقًا", null)
                .show();
    }

    /* Play Protect flags debug-signed apps that install APKs themselves,
       so the update is handed to the browser, which downloads it and lets
       Android's own installer install it over the current version. */
    static void download(Activity a, String url, String tag) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            toast(a, "يُنزَّل التحديث الآن؛ افتحه من الإشعارات واضغط «تحديث»");
        } catch (Exception e) {
            toast(a, "تعذّر فتح رابط التحديث");
        }
    }

    static String read(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }
}

package com.aptunnel.newyear;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * PENGUMUMAN ADMIN -> NOTIFIKASI ANDROID di semua pengguna
 * (permintaan pemilik 2026-12-28: "add notifikasi di atas seperti notif
 * pada umumnya karena admin bisa mengirim pengumuman ke semua pengguna").
 *
 * CARA KERJA:
 *  - Admin kirim lewat Bot Telegram: /announce <pesan> (hapus: /announce_off).
 *  - Worker admin menyimpan pesan di KV; APK membaca saat dibuka:
 *      GET https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/announce
 *    -> {"body": "teks"|null, "updated": "YYYY-MM-DD HH:mm"|null}
 *  - Kalau ada pengumuman yang belum pernah ditampilkan (beda timestamp
 *    dengan yang terakhir), tampilkan NOTIFIKASI ANDROID ASLI di status
 *    bar / heads-up di atas layar — seperti notif pada umumnya. Ketuk
 *    notifikasi -> membuka aplikasi.
 *  - Dipanggil dari NewYearGreeting.onAppStart (sudah ter-hook di
 *    MainActivity.onCreate oleh rebrand.sh).
 */
public final class Announcer {

    private static final String ANNOUNCE_URL =
            "https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/announce?t=";
    private static final String PREFS = "aptunnel_announce";
    private static final String CHANNEL_ID = "aptunnel_pengumuman";
    private static final int NOTIF_ID = 2027;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Announcer() { }

    /** Dipanggil dari NewYearGreeting.onAppStart (hook MainActivity). */
    public static void check(final Activity act) {
        if (act == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String body = null;
                String updated = null;
                try {
                    String json = httpGet(ANNOUNCE_URL
                            + System.currentTimeMillis());
                    JSONObject o = new JSONObject(json);
                    body = o.optString("body", null);
                    updated = o.optString("updated", null);
                } catch (Throwable ignore) {
                    return; // offline / worker mati -> tidak apa-apa
                }
                if (body == null || body.trim().length() == 0) return;
                final String fBody = body.trim();
                final String fUpdated = (updated == null) ? fBody : updated;
                // dedup: jangan tampilkan ulang pengumuman yang sama
                try {
                    SharedPreferences p = act.getSharedPreferences(
                            PREFS, Context.MODE_PRIVATE);
                    if (fUpdated.equals(p.getString("last", null))) return;
                    p.edit().putString("last", fUpdated).apply();
                } catch (Throwable t) { /* tetap tampil */ }
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        notifyUser(act, fBody);
                    }
                });
            }
        }, "aptunnel-announce").start();
    }

    private static void notifyUser(Activity act, String body) {
        try {
            NotificationManager nm = (NotificationManager)
                    act.getSystemService(Context.NOTIFICATION_SERVICE);

            // channel (Android 8+)
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                        "Pengumuman Admin",
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("Pengumuman dari admin APTunnel");
                ch.enableLights(true);
                try { ch.enableVibration(true); } catch (Throwable ignore) { }
                nm.createNotificationChannel(ch);
            }

            // ketuk notifikasi -> buka aplikasi
            PendingIntent pi = null;
            try {
                android.content.Intent in = act.getPackageManager()
                        .getLaunchIntentForPackage(act.getPackageName());
                if (in != null) {
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 23) {
                        flags |= PendingIntent.FLAG_IMMUTABLE;
                    }
                    pi = PendingIntent.getActivity(act, 0, in, flags);
                }
            } catch (Throwable ignore) { }

            int icon = act.getApplicationInfo().icon;
            if (icon == 0) icon = android.R.drawable.ic_dialog_info;

            Notification.Builder b = (Build.VERSION.SDK_INT >= 26)
                    ? new Notification.Builder(act, CHANNEL_ID)
                    : new Notification.Builder(act);
            b.setSmallIcon(icon)
             .setContentTitle("\uD83D\uDCE3 Pengumuman Admin APTunnel")
             .setContentText(body)
             .setStyle(new Notification.BigTextStyle().bigText(body))
             .setAutoCancel(true)
             .setPriority(Notification.PRIORITY_HIGH)
             .setDefaults(Notification.DEFAULT_ALL);
            if (pi != null) b.setContentIntent(pi);

            try { nm.notify(NOTIF_ID, b.build()); } catch (Throwable ignore) { }
        } catch (Throwable ignore) {
            // notifikasi opsional — jangan crash
        }
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(5000);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("User-Agent", "APTunnel-Announce");
        int code = c.getResponseCode();
        if (code != 200) throw new Exception("HTTP " + code);
        BufferedReader r = new BufferedReader(
                new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        try {
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        } finally {
            try { r.close(); } catch (Throwable ignore) { }
        }
        return b.toString();
    }
}

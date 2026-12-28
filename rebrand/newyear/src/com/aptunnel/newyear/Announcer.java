package com.aptunnel.newyear;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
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
 * pada umumnya karena admin bisa mengirim pengumuman ke semua pengguna";
 * "pake nada juga").
 *
 * CARA KERJA:
 *  - Admin kirim lewat Bot Telegram: /announce <pesan> (hapus: /announce_off).
 *  - Worker admin menyimpan pesan di KV; APK membaca SAAT APLIKASI DIBUKA
 *    (dipanggil dari NewYearGreeting.onAppStart, hook MainActivity.onCreate
 *    oleh rebrand.sh):
 *      GET https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/announce
 *    -> {"body": "teks"|null, "updated": "YYYY-MM-DD HH:mm"|null}
 *  - Kalau ada pengumuman yang belum pernah ditampilkan (beda timestamp
 *    dengan yang terakhir), tampilkan NOTIFIKASI ANDROID ASLI di status
 *    bar / heads-up DENGAN NADA (suara notifikasi default + getar + lampu;
 *    channel aptunnel_pengumuman2 supaya setting suara berlaku). Ketuk
 *    notifikasi -> membuka aplikasi.
 *  - CATATAN: fitur poll BACKGROUND (AnnouncePoll + BOOT_COMPLETED) sudah
 *    DIHAPUS atas permintaan pemilik 2026-12-28 ("hapus lagi bc nyh dan
 *    pungsinya seperti sebelumnya") — kembali perilaku semula: cek hanya
 *    saat aplikasi dibuka. (Alarm sisa dari build lama jatuh sendiri:
 *    sekali jalan tanpa receiver, tidak menjadwal ulang, tanpa efek.)
 *  - Android 13+: izin runtime POST_NOTIFICATIONS diminta saat app dibuka.
 */
public final class Announcer {

    private static final String ANNOUNCE_URL =
            "https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/announce?t=";
    private static final String PREFS = "aptunnel_announce";
    private static final String CHANNEL_ID_OLD = "aptunnel_pengumuman";
    // channel baru: suara notifikasi EKSPLISIT (setting channel lama yang
    // sudah dibuat tanpa setSound tidak bisa diubah pada Android 8+)
    private static final String CHANNEL_ID = "aptunnel_pengumuman2";
    private static final int NOTIF_ID = 2027;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Announcer() { }

    /** Dipanggil dari NewYearGreeting.onAppStart (hook MainActivity). */
    public static void check(final Activity act) {
        if (act == null) return;
        askNotifPermission(act); // Android 13+: izin notifikasi
        new Thread(new Runnable() {
            @Override
            public void run() {
                String json = null;
                try {
                    json = httpGet(ANNOUNCE_URL + System.currentTimeMillis());
                } catch (Throwable ignore) {
                    return; // offline / worker mati -> tidak apa-apa
                }
                try {
                    JSONObject o = new JSONObject(json);
                    String body = o.optString("body", null);
                    String updated = o.optString("updated", null);
                    if (body == null || body.trim().length() == 0) return;
                    final String fBody = body.trim();
                    final String fUpdated =
                            (updated == null) ? fBody : updated;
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
                } catch (Throwable ignore) { }
            }
        }, "aptunnel-announce").start();
    }

    // ------------------------------------------- izin (Android 13+)

    private static void askNotifPermission(Activity act) {
        try {
            if (Build.VERSION.SDK_INT < 33) return; // TIRAMISU
            String perm = "android.permission.POST_NOTIFICATIONS";
            if (act.checkSelfPermission(perm)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return;
            }
            android.content.SharedPreferences p = null;
            boolean asked = false;
            try {
                p = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                asked = p.getBoolean("notif_asked", false);
                p.edit().putBoolean("notif_asked", true).apply();
            } catch (Throwable ignore) { }
            // dialog sistem masih bisa muncul? (belum pernah diminta, atau
            // baru ditolak sekali — bukan "jangan tanya lagi")
            if (!asked || act.shouldShowRequestPermissionRationale(perm)) {
                act.requestPermissions(new String[]{perm}, 4242);
                return;
            }
            // DITOLAK PERMANEN: dialog tak akan muncul lagi — tanpa bantuan,
            // notifikasi (termasuk IKON NOTIF KONEKSI di status bar) tidak
            // akan pernah kembali. Buka setelan notifikasi aplikasi SEKALI
            // SAJA supaya tinggal diaktifkan; setelah itu tidak diganggu lagi.
            try {
                if (p != null && p.getBoolean("notif_setelan_dibuka", false)) {
                    return;
                }
                if (p != null) {
                    p.edit().putBoolean("notif_setelan_dibuka", true).apply();
                }
                android.content.Intent in = new android.content.Intent(
                        android.provider.Settings
                                .ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,
                                act.getPackageName());
                act.startActivity(in);
            } catch (Throwable ignore) { }
        } catch (Throwable ignore) { }
    }

    private static void notifyUser(Context ctx, String body) {
        try {
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channelId = ensureChannel(nm);

            // ketuk notifikasi -> buka aplikasi
            PendingIntent pi = null;
            try {
                android.content.Intent in = ctx.getPackageManager()
                        .getLaunchIntentForPackage(ctx.getPackageName());
                if (in != null) {
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 23) {
                        flags |= PendingIntent.FLAG_IMMUTABLE;
                    }
                    pi = PendingIntent.getActivity(ctx, 0, in, flags);
                }
            } catch (Throwable ignore) { }

            int icon = ctx.getApplicationInfo().icon;
            if (icon == 0) icon = android.R.drawable.ic_dialog_info;

            Notification.Builder b = (Build.VERSION.SDK_INT >= 26)
                    ? new Notification.Builder(ctx, channelId)
                    : new Notification.Builder(ctx);
            b.setSmallIcon(icon)
             .setContentTitle("\uD83D\uDCE3 Pengumuman Admin APTunnel")
             .setContentText(body)
             .setStyle(new Notification.BigTextStyle().bigText(body))
             .setAutoCancel(true)
             .setPriority(Notification.PRIORITY_HIGH)
             .setDefaults(Notification.DEFAULT_ALL); // suara+getar < Android 8
            if (Build.VERSION.SDK_INT >= 21) {
                b.setVisibility(Notification.VISIBILITY_PUBLIC); // lockscreen
            }
            if (pi != null) b.setContentIntent(pi);

            try { nm.notify(NOTIF_ID, b.build()); } catch (Throwable ignore) { }
        } catch (Throwable ignore) {
            // notifikasi opsional — jangan crash
        }
    }

    /**
     * Channel dengan NADA NOTIFIKASI default + getar + lampu (Android 8+).
     * ID channel BARU (aptunnel_pengumuman2) supaya setting suara benar-
     * benar berlaku; channel lama dihapus. Return channel lama utk Android
     * < 8 (suara lewat setDefaults di builder).
     */
    private static String ensureChannel(NotificationManager nm) {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                        "Pengumuman Admin",
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("Pengumuman dari admin APTunnel");
                ch.enableLights(true);
                ch.setLightColor(0xFF2FE262);
                ch.setVibrationPattern(new long[]{0, 350, 250, 350});
                ch.setSound(
                        RingtoneManager.getDefaultUri(
                                RingtoneManager.TYPE_NOTIFICATION),
                        new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(AudioAttributes
                                        .CONTENT_TYPE_SONIFICATION)
                                .build());
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
                try { nm.deleteNotificationChannel(CHANNEL_ID_OLD); }
                catch (Throwable ignore) { }
                return CHANNEL_ID;
            }
        } catch (Throwable ignore) { }
        return CHANNEL_ID_OLD;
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

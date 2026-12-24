package com.aptunnel.auto;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Auto-update APTunnel (di dalam aplikasi, tanpa browser).
 *
 * Setiap kali aplikasi dibuka (maks. sekali per 10 menit), versi terbaru
 * dicek dari update/version.json di branch "release-info" repo (ditulis
 * otomatis oleh CI setiap build; 3 mirror seperti Config Otomatis).
 * Kalau versionCode di file lebih besar dari versi terpasang:
 *
 *   1) Dialog pemberitahuan: "Update APTunnel tersedia" + tombol
 *      [Update Sekarang] / [Nanti].
 *   2) Tap Update -> dialog progres "Mohon menunggu, aplikasi sedang
 *      diunduh..." dengan persentase (%) dan MB yang sudah diunduh.
 *   3) Selesai -> APK dipasang lewat PackageInstaller (dialog pasang
 *      bawaan Android muncul; pengguna tinggal konfirmasi).
 *
 * Unduhan langsung dari GitHub Release "latest" (URL aset tetap, dibangun
 * ulang CI dengan --clobber setiap build).
 */
public final class UpdateChecker {

    private static final String PREFS = "aptunnel_update";
    private static final long MIN_INTERVAL_MS = 10 * 60 * 1000; // cek tiap 10 menit

    // {url, tipe} — "raw" = isi file langsung, "api" = JSON GitHub Contents
    private static final String[][] SOURCES = {
        {"https://raw.githubusercontent.com/Ris-Project/tunnelvpn/release-info/update/version.json?t=", "raw"},
        {"https://api.github.com/repos/Ris-Project/tunnelvpn/contents/update/version.json?ref=release-info&t=", "api"},
        {"https://cdn.jsdelivr.net/gh/Ris-Project/tunnelvpn@release-info/update/version.json?t=", "raw"},
    };
    private static final String APK_URL =
            "https://github.com/Ris-Project/tunnelvpn/releases/download/latest/APTunnel.apk";

    private static final int C_BG = 0xF20E1116;
    private static final int C_TEXT = 0xFFF2F4F8;
    private static final int C_DIM = 0xFF9AA3AF;
    private static final int C_ACCENT = 0xFF2E6BFF;

    // PendingIntent.FLAG_MUTABLE (baru ada di API 31; nilainya konstanta penuh)
    private static final int FLAG_MUTABLE = 0x02000000;

    private static volatile boolean checking = false;
    private static volatile boolean cancelled = false;
    private static volatile PackageInstaller.Session activeSession = null;

    private static final Handler main = new Handler(Looper.getMainLooper());

    private UpdateChecker() {
    }

    /** Dipanggil dari MainActivity.onCreate (smali hook) tiap aplikasi dibuka. */
    public static void onLaunch(final Activity act) {
        if (act == null || checking || act.isFinishing()) return;
        SharedPreferences p = act.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - p.getLong("last_check", 0L) < MIN_INTERVAL_MS) return;
        checking = true;
        // beri jeda sekejap supaya aplikasi tampil dulu (jangan ganggu buka)
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                checkAsync(act);
            }
        }, 1200L);
    }

    private static void checkAsync(final Activity act) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                long at = System.currentTimeMillis();
                String body = null;
                int latest = 0;
                String versionName = "";
                for (int i = 0; i < SOURCES.length && body == null; i++) {
                    try {
                        String raw = httpGet(SOURCES[i][0] + at);
                        if ("api".equals(SOURCES[i][1])) {
                            raw = unwrapApi(raw);
                        }
                        JSONObject o = new JSONObject(raw);
                        int v = o.optInt("versionCode", 0);
                        if (v <= 0) throw new Exception("versionCode kosong");
                        latest = v;
                        versionName = o.optString("versionName", "").trim();
                        body = raw;
                    } catch (Throwable ignore) {
                        // mirror gagal -> coba berikutnya; semua gagal = diam saja
                    }
                }
                final int fLatest = latest;
                final String fName = versionName;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        checking = false;
                        try {
                            act.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
                                    .edit().putLong("last_check", System.currentTimeMillis()).apply();
                        } catch (Throwable ignore) { }
                        if (fLatest <= 0 || act.isFinishing()) return;
                        int installed;
                        try {
                            PackageInfo pi = act.getPackageManager()
                                    .getPackageInfo(act.getPackageName(), 0);
                            installed = pi.versionCode;
                        } catch (Throwable t) {
                            return;
                        }
                        if (fLatest <= installed) return; // sudah versi terbaru
                        showConfirm(act, fLatest, fName, installed);
                    }
                });
            }
        }, "aptunnel-updatecheck").start();
    }

    // ---------- dialog konfirmasi ----------

    private static void showConfirm(final Activity act, final int latest,
                                    final String versionName, final int installed) {
        try {
            Dialog d = new Dialog(act);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            d.setCanceledOnTouchOutside(true);

            LinearLayout root = new LinearLayout(act);
            root.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_BG);
            bg.setCornerRadius(dp(act, 16));
            root.setBackground(bg);
            root.setPadding(dp(act, 20), dp(act, 20), dp(act, 20), dp(act, 16));

            TextView title = new TextView(act);
            title.setText("Update APTunnel Tersedia");
            title.setTextColor(C_TEXT);
            title.setTextSize(18f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            root.addView(title);

            TextView msg = new TextView(act);
            String vName = TextUtils.isEmpty(versionName) ? ("v" + latest) : versionName;
            msg.setText("Versi baru " + vName + " tersedia (terpasang: v" + installed
                    + ").\n\nUnduh & pasang sekarang? Unduhan langsung di dalam aplikasi"
                    + " dengan progres persen — tidak perlu browser.");
            msg.setTextColor(C_DIM);
            msg.setTextSize(14f);
            msg.setPadding(0, dp(act, 10), 0, dp(act, 4));
            root.addView(msg);

            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.END);
            row.setPadding(0, dp(act, 12), 0, 0);

            Button later = new Button(act);
            later.setText("Nanti");
            later.setTextColor(C_DIM);
            later.setAllCaps(false);
            later.setBackground(roundBtn(act, 0x22FFFFFF));
            later.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (v.getTag() instanceof Dialog) ((Dialog) v.getTag()).dismiss();
                }
            });
            later.setTag(d);
            row.addView(later, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            Button go = new Button(act);
            go.setText("Update Sekarang");
            go.setTextColor(Color.WHITE);
            go.setAllCaps(false);
            go.setBackground(roundBtn(act, C_ACCENT));
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.leftMargin = dp(act, 10);
            go.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Object tag = v.getTag();
                    if (tag instanceof Dialog) ((Dialog) tag).dismiss();
                    startUpdate(act, latest);
                }
            });
            go.setTag(d);
            row.addView(go, glp);
            root.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            d.setContentView(root);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(0x00000000));
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            d.show();
        } catch (Throwable t) {
            // konteks tidak cocok untuk dialog — abaikan
        }
    }

    // ---------- unduhan + pemasangan ----------

    private static void startUpdate(final Activity act, final int latest) {
        // Android 8+: butuh izin "install aplikasi tidak dikenal" (sekali saja)
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                if (!act.getPackageManager().canRequestPackageInstalls()) {
                    Toast.makeText(act, "Aktifkan \u201cIzinkan dari sumber ini\u201d untuk"
                            + " APTunnel di layar berikut, lalu tap Update lagi.",
                            Toast.LENGTH_LONG).show();
                    try {
                        act.startActivity(new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + act.getPackageName())));
                    } catch (Throwable t) {
                        act.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
                    }
                    return;
                }
            } catch (Throwable t) {
                // lanjut — biarkan sistem yang menolak kalau perlu
            }
        }
        showProgressAndDownload(act, latest);
    }

    private static void showProgressAndDownload(final Activity act, final int latest) {
        try {
            final Dialog d = new Dialog(act);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            d.setCanceledOnTouchOutside(false);

            LinearLayout root = new LinearLayout(act);
            root.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_BG);
            bg.setCornerRadius(dp(act, 16));
            root.setBackground(bg);
            root.setPadding(dp(act, 20), dp(act, 20), dp(act, 20), dp(act, 16));

            TextView title = new TextView(act);
            title.setText("Mengunduh Update APTunnel (v" + latest + ")");
            title.setTextColor(C_TEXT);
            title.setTextSize(16f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            root.addView(title);

            final TextView wait = new TextView(act);
            wait.setText("Mohon menunggu, aplikasi sedang diunduh...");
            wait.setTextColor(C_DIM);
            wait.setTextSize(13f);
            wait.setPadding(0, dp(act, 8), 0, dp(act, 10));
            root.addView(wait);

            final ProgressBar bar = new ProgressBar(act, null,
                    android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(0);
            root.addView(bar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            final TextView pct = new TextView(act);
            pct.setText("0%");
            pct.setTextColor(C_TEXT);
            pct.setTextSize(26f);
            pct.setTypeface(Typeface.DEFAULT_BOLD);
            pct.setGravity(Gravity.CENTER);
            pct.setPadding(0, dp(act, 10), 0, dp(act, 2));
            root.addView(pct, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            final TextView status = new TextView(act);
            status.setText("Menyiapkan unduhan...");
            status.setTextColor(C_DIM);
            status.setTextSize(12f);
            status.setGravity(Gravity.CENTER);
            status.setPadding(0, 0, 0, dp(act, 6));
            root.addView(status, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            Button cancel = new Button(act);
            cancel.setText("Batalkan");
            cancel.setTextColor(C_DIM);
            cancel.setAllCaps(false);
            cancel.setBackground(roundBtn(act, 0x22FFFFFF));
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cancelled = true;
                    try { d.dismiss(); } catch (Throwable ignore) { }
                }
            });
            root.addView(cancel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            d.setContentView(root);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(0x00000000));
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            d.setOnCancelListener(null);
            d.show();
            cancelled = false;

            downloadAsync(act, d, bar, pct, status);
        } catch (Throwable t) {
            Toast.makeText(act, "Gagal memulai update.", Toast.LENGTH_SHORT).show();
        }
    }

    private static void downloadAsync(final Activity act, final Dialog d,
                                      final ProgressBar bar, final TextView pct,
                                      final TextView status) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                PackageInstaller.Session session = null;
                OutputStream out = null;
                HttpURLConnection c = null;
                try {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            try { status.setText("Menghubungkan ke server..."); } catch (Throwable ignore) { }
                        }
                    });
                    c = (HttpURLConnection) new URL(APK_URL).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setRequestProperty("User-Agent", "APTunnel-Updater");
                    int code = c.getResponseCode();
                    if (code != 200) throw new Exception("HTTP " + code);
                    long total = c.getContentLengthLong();
                    if (total <= 0) total = 48L * 1024L * 1024L;

                    PackageInstaller pi = act.getPackageManager().getPackageInstaller();
                    PackageInstaller.SessionParams params =
                            new PackageInstaller.SessionParams(
                                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                    params.setSize(total);
                    int sessionId = pi.createSession(params);
                    session = pi.openSession(sessionId);
                    activeSession = session;
                    out = session.openWrite("APTunnel.apk", 0, total);

                    java.io.InputStream in = c.getInputStream();
                    byte[] buf = new byte[65536];
                    long written = 0;
                    int lastPct = -1;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        if (cancelled) throw new InterruptedException("dibatalkan");
                        out.write(buf, 0, n);
                        written += n;
                        int p = (int) Math.min(100L, (written * 100L) / Math.max(1L, total));
                        if (p != lastPct) {
                            lastPct = p;
                            postProgress(bar, pct, status, p, written, total);
                        }
                    }
                    out.flush();
                    if (Build.VERSION.SDK_INT >= 29) {
                        try { session.fsync(out); } catch (Throwable ignore) { }
                    }
                    out.close();
                    out = null;

                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                bar.setProgress(100);
                                pct.setText("100%");
                                status.setText("Unduhan selesai — menyiapkan pemasangan...");
                            } catch (Throwable ignore) { }
                        }
                    });

                    int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 31) {
                        flags |= FLAG_MUTABLE;
                    }
                    android.app.PendingIntent pint = android.app.PendingIntent.getBroadcast(
                            act, 0,
                            new Intent("com.aptunnel.auto.UPDATE_STATUS")
                                    .setPackage(act.getPackageName()),
                            flags);
                    session.commit(pint.getIntentSender());
                    activeSession = null;

                    // sistem Android menampilkan dialog pasang; tutup dialog unduhan
                    main.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            try { d.dismiss(); } catch (Throwable ignore) { }
                        }
                    }, 800L);
                } catch (final Throwable t) {
                    try {
                        if (out != null) out.close();
                    } catch (Throwable ignore) { }
                    PackageInstaller.Session s = activeSession;
                    activeSession = null;
                    if (s != null) {
                        try { s.abandon(); } catch (Throwable ignore) { }
                    }
                    if (session != null) {
                        try { session.abandon(); } catch (Throwable ignore) { }
                    }
                    if (cancelled) return;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            try { d.dismiss(); } catch (Throwable ignore) { }
                            String m = (t.getMessage() == null)
                                    ? t.getClass().getSimpleName() : t.getMessage();
                            Toast.makeText(act, "Gagal mengunduh update: " + m
                                    + ". Cek koneksi lalu buka aplikasi lagi.",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                } finally {
                    try { if (c != null) c.disconnect(); } catch (Throwable ignore) { }
                }
            }
        }, "aptunnel-updater").start();
    }

    private static void postProgress(final ProgressBar bar, final TextView pct,
                                     final TextView status, final int p,
                                     final long written, final long total) {
        main.post(new Runnable() {
            @Override
            public void run() {
                try {
                    bar.setProgress(p);
                    pct.setText(p + "%");
                    status.setText(String.format(Locale.US,
                            "%.1f MB / %.1f MB — mohon menunggu...",
                            written / 1048576.0, total / 1048576.0));
                } catch (Throwable ignore) { }
            }
        });
    }

    // ---------- util ----------

    private static int dp(Activity act, int v) {
        float s = act.getResources().getDisplayMetrics().density;
        return Math.round(v * s);
    }

    private static GradientDrawable roundBtn(Activity act, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(act, 12));
        return g;
    }

    /** Ambil isi JSON dari JSON Contents API GitHub (field content, base64). */
    private static String unwrapApi(String apiJson) throws Exception {
        JSONObject o = new JSONObject(apiJson);
        String content = o.optString("content", "");
        if (content.length() == 0) {
            throw new Exception("API kosong");
        }
        byte[] b;
        if ("base64".equals(o.optString("encoding", "base64"))) {
            b = Base64.decode(content, Base64.DEFAULT);
        } else {
            b = content.getBytes(StandardCharsets.UTF_8);
        }
        return new String(b, StandardCharsets.UTF_8);
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(12000);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("User-Agent", "APTunnel-Updater");
        int code = c.getResponseCode();
        if (code != 200) {
            throw new Exception("HTTP " + code);
        }
        BufferedReader r = new BufferedReader(
                new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        try {
            String line;
            while ((line = r.readLine()) != null) {
                b.append(line).append('\n');
            }
        } finally {
            try { r.close(); } catch (Throwable ignore) { }
        }
        return b.toString();
    }
}

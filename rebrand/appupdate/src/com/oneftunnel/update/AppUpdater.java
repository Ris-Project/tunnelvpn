package com.oneftunnel.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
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

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * JETunnel AppUpdater — UPDATE APLIKASI DI DALAM APLIKASI (permintaan
 * pemilik 2026-12-28: "add update aplikasi agar versi lama ikut terupdate,
 * untuk update download nyah di aplikasi aja").
 *
 * CARA KERJA:
 *  1) Cek versi baru dari sumber admin (branch release-info repo ini, plus
 *     asset version.json di GitHub Release "latest" sebagai cadangan):
 *       https://raw.githubusercontent.com/Ris-Project/tunnelvpn/release-info/update/version.json
 *       https://github.com/Ris-Project/tunnelvpn/releases/download/latest/version.json
 *     Isinya {"versionCode": N, "versionName": "x.y.z", "apkUrl": "..."}.
 *     CI menulis file ini OTOMATIS setiap build (versionCode monoton naik),
 *     jadi SETIAP update apa pun (config/banner/apapun) selalu memperbarui
 *     APK juga.
 *  2) Kalau versionCode di server > versi terpasang:
 *     - MainActivity: dialog "Update Aplikasi" (onAppStart, dipasang via
 *       patch smali onCreate).
 *     - Halaman Config Otomatis: banner neon di atas layar (attachBanner).
 *  3) Tombol Update: APK DIUNDUH DI DALAM APLIKASI (HttpURLConnection ke
 *     apkUrl, tanpa browser) ke files/update/JETunnel-update.apk, progress
 *     ditampilkan, lalu langsung memunculkan dialog pemasangan (Pasang).
 *  4) Android 8+: kalau izin "Install unknown apps" belum aktif, halaman
 *     izin dibuka sekali; setelah diaktifkan, tap Update lagi -> pasang.
 *
 * Tidak memakai resource ID aplikasi sama sekali (semua UI dibangun kode)
 * supaya classes3.dex tidak bergantung pada resource patch apktool. File APK
 * dibagikan ke installer lewat UpdateFileProvider (provider mini milik
 * sendiri — androidx FileProvider dihapus R8 dari APK dasar).
 */
public final class AppUpdater {

    // mirror Worker admin (v5 2027-01-02): operator seluler Indonesia sering
    // melimitir/memblokir github.com di jaringan data, sehingga cek versi DAN
    // unduhan APK update sering gagal/terpotong. Worker menyediakan endpoint
    // /update (version.json) dan /apk (proxy APK release "latest") sebagai
    // cadangan otomatis.
    private static final String WORKER_URL_BASE =
            "https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev";
    private static final String APK_URL_MIRROR = WORKER_URL_BASE + "/apk";

    // sumber version.json (satu file yang ditulis CI setiap build).
    // v5 2027-01-02: mirror Worker jadi sumber ke-3 (diproby dari edge
    // Cloudflare — bisa dijangkau walau HP tidak bisa akses GitHub).
    private static final String[] VERSION_URLS = {
        "https://raw.githubusercontent.com/Ris-Project/tunnelvpn/release-info/update/version.json?t=",
        "https://github.com/Ris-Project/tunnelvpn/releases/download/latest/version.json?t=",
        WORKER_URL_BASE + "/update?t=",
    };
    // apk default kalau apkUrl di version.json kosong
    private static final String APK_URL_DEFAULT =
            "https://github.com/Ris-Project/tunnelvpn/releases/download/latest/JETunnel.apk";

    private static final String PREFS = "jetunnel_update";
    private static final String KEY_DISMISSED = "dismissed_code";
    private static final String KEY_LAST_CHECK = "last_check";

    // v4 2027-01-01: SADAR TEMA TERANG/GELAP — palet dipilih saat banner/
    // dialog dibangun (applyPalette) sesuai uiMode. Merah tombol unduh tetap
    // sama di kedua mode (permintaan pemilik).
    private static int C_PANEL;
    private static int C_TEXT;
    private static int C_DIM;
    private static int C_GREEN;
    private static int C_GREEN_DK;
    private static int C_CYAN;
    private static int C_YELLOW;
    private static int C_LINE;
    private static int C_CARD; // kartu banner: gelap di mode gelap, putih di terang

    // v4.2 2027-01-01: pemanggil BISA memaksa mode (halaman Config Otomatis
    // mengikuti toggle bulan aplikasi, bukan uiMode sistem — extra
    // jetunnel_night). null = ikut uiMode Context seperti biasa. WAJIB
    // dilepas lagi pemanggil (setNightOverride(null)) saat layarnya ditutup,
    // karena nilainya statik.
    private static volatile Boolean nightOverride = null;

    /** Paksa palet banner/dialog update mengikuti mode halaman pemanggil. */
    public static void setNightOverride(Boolean night) {
        nightOverride = night;
    }

    private static void applyPalette(Context ctx) {
        boolean night = (nightOverride != null)
                ? nightOverride.booleanValue()
                : (ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (night) {
            C_PANEL = 0xFF0C1730;
            C_TEXT = 0xFFF2F4F8;
            C_DIM = 0xFF93A6C9;
            C_GREEN = 0xFF19D75E;
            C_GREEN_DK = 0xFF0F9E46;
            C_CYAN = 0xFF35E05C;
            C_YELLOW = 0xFFFFE14D;
            C_LINE = 0xFF2FE262;
            C_CARD = 0xF20D2417;
        } else {
            C_PANEL = 0xFFFFFFFF;
            C_TEXT = 0xFF182019;
            C_DIM = 0xFF3F4C44;
            C_GREEN = 0xFF16A34A;
            C_GREEN_DK = 0xFF15803D;
            C_CYAN = 0xFF16A34A;
            C_YELLOW = 0xFF9A6C00;
            C_LINE = 0xFF1FB356;
            C_CARD = 0xF2FFFFFF;
        }
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // id "pribadi" buatan utk menandai view banner (di luar rentang id res aplikasi)
    private static final int BANNER_VIEW_ID = 0x7F0D1001;

    // status unduhan (biar tidak dobel unduh + banner bisa update progress)
    private static volatile boolean downloading = false;
    private static volatile int downloadProgress = -1; // persen, -1 = belum
    private static TextView bannerProgressView;

    private AppUpdater() { }

    // ================================================================ info

    /** versionCode aplikasi yang terpasang (0 kalau gagal baca). */
    public static int installedCode(Context ctx) {
        try {
            android.content.pm.PackageInfo pi = ctx.getPackageManager()
                    .getPackageInfo(ctx.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) {
                return (int) Math.min(Integer.MAX_VALUE, pi.getLongVersionCode());
            }
            return pi.versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int dp(Context c, int d) {
        return Math.round(d * c.getResources().getDisplayMetrics().density);
    }

    // ======================================================== pemicu utama

    /** Dipanggil dari MainActivity.onCreate (patch smali): cek versi baru,
     *  kalau ada tampilkan dialog update (sekali per versi — kalau pengguna
     *  tap "Nanti", dialog tidak muncul lagi sampai versi lebih baru). */
    public static void onAppStart(final Activity act) {
        if (act == null || act.isFinishing()) return;
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                checkAndShowDialog(act, false);
            }
        }, 1800L);
    }

    /** Dipanggil dari halaman Config Otomatis: pasang banner update di atas
     *  daftar (index) — banner tampil begitu cek selesai & ada versi baru. */
    public static void attachBanner(final Activity act, final LinearLayout parent,
                                    final int index) {
        if (act == null || parent == null) return;
        checkAsync(act, new UpdateListener() {
            @Override
            public void onResult(final VersionInfo v) {
                if (v == null || !v.isNewer || act.isFinishing()) return;
                final View bv = buildBanner(act, v);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            // buang banner lama yang mungkin sudah terpasang
                            for (int i = parent.getChildCount() - 1; i >= 0; i--) {
                                View c = parent.getChildAt(i);
                                if (c != null && c.getId() == BANNER_VIEW_ID) {
                                    parent.removeViewAt(i);
                                }
                            }
                            bv.setId(BANNER_VIEW_ID);
                            parent.addView(bv, Math.min(index, parent.getChildCount()));
                        } catch (Throwable ignore) { }
                    }
                });
            }
        });
    }

    /** Cek + dialog (dipakai onAppStart; cek jaringan dibatasi 30 menit —
     *  di luar itu info versi terakhir yang terlihat dipakai dari cache). */
    public static void checkAndShowDialog(final Activity act, boolean force) {
        if (act == null) return;
        SharedPreferences p = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = p.getLong(KEY_LAST_CHECK, 0L);
        if (!force && System.currentTimeMillis() - last < 30L * 60L * 1000L) {
            // cek jaringan terlalu baru — tampilkan dialog dari info tersimpan
            maybeShowDialog(act, cachedVersion(act, p));
            return;
        }
        checkAsync(act, new UpdateListener() {
            @Override
            public void onResult(VersionInfo v) {
                maybeShowDialog(act, v);
            }
        });
    }

    private static VersionInfo cachedVersion(Context ctx, SharedPreferences p) {
        try {
            VersionInfo v = new VersionInfo();
            v.code = p.getInt("last_code", 0);
            v.name = p.getString("last_name", "");
            v.apkUrl = p.getString("last_url", APK_URL_DEFAULT);
            v.isNewer = v.code > installedCode(ctx);
            if (!v.isNewer) return null;
            return v;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void maybeShowDialog(final Activity act, final VersionInfo v) {
        if (v == null || !v.isNewer) return;
        if (act.isFinishing()) return;
        SharedPreferences p = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (p.getInt(KEY_DISMISSED, 0) == v.code) return; // sudah ditolak utk versi ini
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (!act.isFinishing()) showDialog(act, v);
            }
        });
    }

    // ============================================================ cek versi

    private interface UpdateListener {
        void onResult(VersionInfo v);
    }

    private static final class VersionInfo {
        int code;
        String name = "";
        String apkUrl = "";
        boolean isNewer;
    }

    private static void checkAsync(final Activity act, final UpdateListener cb) {
        try {
            act.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply();
        } catch (Throwable ignore) { }
        new Thread(new Runnable() {
            @Override
            public void run() {
                VersionInfo found = null;
                final int installed = installedCode(act);
                for (int i = 0; i < VERSION_URLS.length && found == null; i++) {
                    try {
                        String body = httpGet(VERSION_URLS[i] + System.currentTimeMillis());
                        JSONObject o = new JSONObject(body);
                        VersionInfo v = new VersionInfo();
                        v.code = o.optInt("versionCode", 0);
                        v.name = o.optString("versionName", "");
                        v.apkUrl = o.optString("apkUrl", "").trim();
                        if (TextUtils.isEmpty(v.apkUrl)) v.apkUrl = APK_URL_DEFAULT;
                        if (v.code > 0 && v.code > installed) {
                            v.isNewer = true;
                            found = v;
                        }
                    } catch (Throwable ignore) { /* coba sumber berikutnya */ }
                }
                final VersionInfo fv = found;
                // simpan info versi terakhir yang terlihat (untuk dialog cached)
                if (fv != null) {
                    try {
                        act.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                                .putInt("last_code", fv.code)
                                .putString("last_name", fv.name)
                                .putString("last_url", fv.apkUrl)
                                .apply();
                    } catch (Throwable ignore) { }
                }
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(fv);
                    }
                });
            }
        }, "jetunnel-appupdate").start();
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(12000);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("User-Agent", "JETunnel-AppUpdate");
        int code = c.getResponseCode();
        if (code != 200) throw new Exception("HTTP " + code);
        InputStream in = c.getInputStream();
        try {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            try { in.close(); } catch (Throwable ignore) { }
        }
    }

    // ================================================================= UI

    private static GradientDrawable pillBg(int fill, int stroke, int radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        if (stroke != 0) g.setStroke(2, stroke);
        return g;
    }

    private static GradientDrawable redGradient(float radiusPx) {
        // tombol update MERAH (permintaan pemilik 2026-12-31 'yang tombol hijau
        // jadi tombol merah') — judul banner/dialog tetap aksen hijau C_GREEN
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFFEF4444, 0xFFDC2626});
        g.setCornerRadius(radiusPx);
        g.setStroke(2, 0xFFFCA5A5);
        return g;
    }

    /** Banner update neon di atas layar Config Otomatis (hanya tampil bila
     *  ada versi baru): judul + keterangan + tombol Update Sekarang. */
    private static View buildBanner(final Activity act, final VersionInfo v) {
        applyPalette(act);
        LinearLayout wrap = new LinearLayout(act);
        wrap.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable card = new GradientDrawable();
        // v4.2: ikut mode — dulu gelap permanen 0xF20D2417, teks palet
        // terang jadi gelap-di-kartu-gelap (tak terbaca) di mode terang.
        card.setColor(C_CARD);
        card.setCornerRadius(dp(act, 18));
        card.setStroke(2, C_LINE);
        wrap.setBackground(card);
        wrap.setPadding(dp(act, 12), dp(act, 12), dp(act, 12), dp(act, 12));

        TextView title = new TextView(act);
        SpannableString ss = new SpannableString("\uD83D\uDE80 Update Aplikasi Tersedia");
        ss.setSpan(new ForegroundColorSpan(C_GREEN), 2, ss.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(ss);
        title.setTextColor(C_TEXT);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setShadowLayer(12f, 0f, 0f, C_GREEN);
        wrap.addView(title);

        TextView sub = new TextView(act);
        String nm = TextUtils.isEmpty(v.name) ? ("build " + v.code) : v.name;
        sub.setText("Versi baru " + nm + " siap dipasang. Update diunduh "
                + "LANGSUNG DI APLIKASI (tanpa browser) — versi lama & config "
                + "tersimpan ikut aman.");
        sub.setTextColor(C_DIM);
        sub.setTextSize(12f);
        sub.setPadding(0, dp(act, 4), 0, 0);
        wrap.addView(sub);

        TextView prog = new TextView(act);
        prog.setTextColor(C_YELLOW);
        prog.setTextSize(12f);
        prog.setTypeface(Typeface.DEFAULT_BOLD);
        prog.setVisibility(View.GONE);
        wrap.addView(prog);
        bannerProgressView = prog;
        if (downloading && downloadProgress >= 0) {
            prog.setVisibility(View.VISIBLE);
            prog.setText("Mengunduh update... " + downloadProgress + "%");
        }

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.topMargin = dp(act, 10);
        wrap.addView(row, rl);

        Button go = new Button(act);
        go.setText("\u2B07\uFE0F UPDATE SEKARANG");
        go.setTextColor(Color.WHITE);
        go.setTextSize(13f);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setAllCaps(false);
        go.setBackgroundTintList(null);
        go.setBackground(redGradient(dp(act, 20)));
        row.addView(go, new LinearLayout.LayoutParams(0, dp(act, 44), 1f));
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View clicked) {
                downloadAndInstall(act);
            }
        });

        return wrap;
    }

    /** Dialog update di Beranda (dibangun kode, tema gelap neon). */
    private static void showDialog(final Activity act, final VersionInfo v) {
        applyPalette(act);
        try {
            String nm = TextUtils.isEmpty(v.name) ? ("build " + v.code) : v.name;
            LinearLayout panel = new LinearLayout(act);
            panel.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_PANEL);
            bg.setCornerRadius(dp(act, 20));
            bg.setStroke(2, C_LINE);
            panel.setBackground(bg);
            int pad = dp(act, 18);
            panel.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(act);
            SpannableString ss = new SpannableString("\uD83D\uDE80 Update Aplikasi");
            ss.setSpan(new ForegroundColorSpan(C_GREEN), 2, ss.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            title.setText(ss);
            title.setTextColor(C_TEXT);
            title.setTextSize(18f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setShadowLayer(14f, 0f, 0f, C_GREEN);
            title.setGravity(Gravity.CENTER);
            panel.addView(title);

            TextView body = new TextView(act);
            body.setText("Versi baru " + nm + " tersedia.\n\n"
                    + "Update diunduh LANGSUNG DI APLIKASI (tanpa browser), "
                    + "lalu tinggal tap Pasang. Config tersimpan tidak hilang.");
            body.setTextColor(C_DIM);
            body.setTextSize(13f);
            body.setPadding(0, dp(act, 12), 0, dp(act, 4));
            panel.addView(body);

            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rl.topMargin = dp(act, 12);
            panel.addView(row, rl);

            Button later = new Button(act);
            later.setText("Nanti");
            later.setTextColor(C_CYAN);
            later.setTextSize(13f);
            later.setTypeface(Typeface.DEFAULT_BOLD);
            later.setAllCaps(false);
            later.setBackgroundTintList(null);
            later.setBackground(pillBg(0x330C1730, C_LINE, 20));
            row.addView(later, new LinearLayout.LayoutParams(0, dp(act, 44), 1f));

            Button go = new Button(act);
            go.setText("Update Sekarang");
            go.setTextColor(Color.WHITE);
            go.setTextSize(13f);
            go.setTypeface(Typeface.DEFAULT_BOLD);
            go.setAllCaps(false);
            go.setBackgroundTintList(null);
            go.setBackground(redGradient(dp(act, 20)));
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, dp(act, 44), 1f);
            gl.leftMargin = dp(act, 8);
            row.addView(go, gl);

            final AlertDialog dlg = new AlertDialog.Builder(act).create();
            Window w = dlg.getWindow();
            if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.setView(panel);
            dlg.setCanceledOnTouchOutside(false);
            later.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View clicked) {
                    try {
                        act.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                                .edit().putInt(KEY_DISMISSED, v.code).apply();
                    } catch (Throwable ignore) { }
                    dlg.dismiss();
                }
            });
            go.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View clicked) {
                    dlg.dismiss();
                    downloadAndInstall(act);
                }
            });
            dlg.show();
        } catch (Throwable ignore) { /* dialog gagal — banner di layar lain tetap ada */ }
    }

    // =================================================== unduh + pemasangan

    /** Unduh APK di dalam aplikasi lalu buka dialog pemasangan. */
    public static void downloadAndInstall(final Activity act) {
        if (downloading) {
            Toast.makeText(act, "Update sedang diunduh...", Toast.LENGTH_SHORT).show();
            return;
        }
        final String url = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("last_url", APK_URL_DEFAULT);
        downloading = true;
        downloadProgress = 0;
        setBannerProgress(0);
        Toast.makeText(act, "Mengunduh update di aplikasi...", Toast.LENGTH_SHORT).show();

        final AlertDialog[] progressDlg = new AlertDialog[1];
        final TextView[] pctView = new TextView[1];
        final ProgressBar[] barView = new ProgressBar[1];
        if (!act.isFinishing()) {
            try {
                LinearLayout panel = new LinearLayout(act);
                panel.setOrientation(LinearLayout.VERTICAL);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(C_PANEL);
                bg.setCornerRadius(dp(act, 20));
                bg.setStroke(2, C_LINE);
                panel.setBackground(bg);
                int pad = dp(act, 18);
                panel.setPadding(pad, pad, pad, pad);
                TextView t = new TextView(act);
                t.setText("\u2B07\uFE0F Mengunduh Update");
                t.setTextColor(C_TEXT);
                t.setTextSize(15f);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setGravity(Gravity.CENTER);
                panel.addView(t);
                ProgressBar bar = new ProgressBar(act, null,
                        android.R.attr.progressBarStyleHorizontal);
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                bl.topMargin = dp(act, 12);
                panel.addView(bar, bl);
                TextView pct = new TextView(act);
                pct.setTextColor(C_DIM);
                pct.setTextSize(12f);
                pct.setGravity(Gravity.CENTER);
                pct.setText("Menyiapkan...");
                LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                pl.topMargin = dp(act, 6);
                panel.addView(pct, pl);
                AlertDialog pd = new AlertDialog.Builder(act).create();
                Window w = pd.getWindow();
                if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                pd.setView(panel);
                pd.setCanceledOnTouchOutside(false);
                pd.show();
                progressDlg[0] = pd;
                pctView[0] = pct;
                barView[0] = bar;
            } catch (Throwable ignore) { }
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                File dir = new File(act.getFilesDir(), "update");
                if (!dir.exists()) dir.mkdirs();
                final File apk = new File(dir, "JETunnel-update.apk");
                // v5 2027-01-02: unduhan DIVERIFIKASI + retry + mirror Worker.
                // Dulu: koneksi terpotong di tengah menghasilkan APK SETENGAH
                // JADI yang lolos cek 100KB dan tetap ditawarkan ke installer
                // -> "Aplikasi tidak terinstal". Sekarang ukuran wajib sama
                // dengan Content-Length dan magic bytes ZIP wajib benar,
                // dicoba 2x per URL: apkUrl (version.json) -> mirror Worker.
                String err = null;
                try {
                    java.util.ArrayList<String> urls = new java.util.ArrayList<String>();
                    if (url != null && url.trim().length() > 0) urls.add(url.trim());
                    if (!urls.contains(APK_URL_MIRROR)) urls.add(APK_URL_MIRROR);
                    Throwable last = null;
                    boolean ok = false;
                    for (int u = 0; u < urls.size() && !ok; u++) {
                        for (int attempt = 1; attempt <= 2 && !ok; attempt++) {
                            try {
                                downloadTo(urls.get(u), apk, pctView[0], barView[0]);
                                ok = true;
                            } catch (Throwable t) {
                                last = t;
                                try { if (apk.exists()) apk.delete(); }
                                catch (Throwable ignore) { }
                                downloadProgress = 0;
                                if (attempt < 2 || u < urls.size() - 1) {
                                    try { Thread.sleep(800L); }
                                    catch (InterruptedException ie) { }
                                }
                            }
                        }
                    }
                    if (!ok && last != null) {
                        err = (last.getMessage() == null)
                                ? last.getClass().getSimpleName() : last.getMessage();
                    }
                } catch (final Throwable t) {
                    err = (t.getMessage() == null) ? t.getClass().getSimpleName() : t.getMessage();
                    try { if (apk.exists()) apk.delete(); } catch (Throwable ignore) { }
                }
                final String fErr = err;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        downloading = false;
                        try {
                            if (progressDlg[0] != null) progressDlg[0].dismiss();
                        } catch (Throwable ignore) { }
                        if (fErr != null) {
                            setBannerProgress(-1);
                            Toast.makeText(act, "Gagal mengunduh update: " + fErr
                                    + ". Coba lagi — kalau terus gagal coba lewat WiFi, "
                                    + "GitHub sering dilimitir di jaringan data.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        Toast.makeText(act, "Update selesai diunduh — tap Pasang.",
                                Toast.LENGTH_LONG).show();
                        promptInstall(act, apk);
                    }
                });
            }
        }, "jetunnel-apkdl").start();
    }

    /** v5 2027-01-02: unduh SATU URL ke file APK + VERIFIKASI LENGKAP.
     *  Gagal (Exception) bila:
     *   - HTTP status != 200;
     *   - ukuran terunduh != Content-Length (koneksi terpotong di tengah —
     *     penyebab utama "Aplikasi tidak terinstal" sebelumnya);
     *   - file < 100KB (jelas bukan APK) ATAU magic bytes bukan ZIP
     *     ("PK\\u0003\\u0004" — menolak respons sampah/halaman blokir
     *     operator yang balas HTTP 200).
     *  Progres % tetap mengupdate banner + dialog selama mengunduh. */
    private static void downloadTo(String url, File apk,
                                   final TextView pct, final ProgressBar bar)
            throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "JETunnel-AppUpdate");
        c.setRequestProperty("Accept", "application/vnd.android.package-archive, */*");
        int code;
        try {
            code = c.getResponseCode();
        } catch (Throwable t) {
            throw new Exception("koneksi gagal ("
                    + t.getClass().getSimpleName() + ")");
        }
        if (code != 200) throw new Exception("HTTP " + code);
        long total = c.getContentLength();
        InputStream in = c.getInputStream();
        FileOutputStream out = new FileOutputStream(apk);
        long got = 0;
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                got += n;
                if (total > 0) {
                    int pct2 = (int) (got * 100 / total);
                    if (pct2 != downloadProgress) {
                        downloadProgress = pct2;
                        setBannerProgress(pct2);
                        postProgress(pct, bar, pct2,
                                got / (1024f * 1024f), total / (1024f * 1024f));
                    }
                }
            }
        } finally {
            try { out.close(); } catch (Throwable ignore) { }
            try { in.close(); } catch (Throwable ignore) { }
        }
        if (total > 0 && got != total) {
            throw new Exception("unduhan terpotong: " + (got / 1048576f)
                    + " dari " + (total / 1048576f) + " MB");
        }
        if (apk.length() < 100000L) { // file < 100KB = pasti bukan APK
            throw new Exception("File terunduh tidak lengkap");
        }
        // magic bytes ZIP "PK\x03\x04" — tolak respons sampah/HTML
        java.io.FileInputStream chk = new java.io.FileInputStream(apk);
        try {
            byte[] m = new byte[4];
            int rd = 0;
            while (rd < 4) {
                int r2 = chk.read(m, rd, 4 - rd);
                if (r2 < 0) break;
                rd += r2;
            }
            if (rd < 4 || m[0] != 'P' || m[1] != 'K'
                    || m[2] != 0x03 || m[3] != 0x04) {
                throw new Exception("file terunduh bukan APK valid");
            }
        } finally {
            try { chk.close(); } catch (Throwable ignore) { }
        }
    }

    private static void postProgress(final TextView pct, final ProgressBar bar,
                                     final int p, final float mb, final float totalMb) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (bar != null) bar.setProgress(p);
                    if (pct != null) {
                        pct.setText(String.format("Mengunduh... %d%% (%.1f / %.1f MB)",
                                p, mb, totalMb));
                    }
                } catch (Throwable ignore) { }
            }
        });
    }

    private static void setBannerProgress(int pct) {
        final int f = pct;
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                TextView tv = bannerProgressView;
                if (tv == null) return;
                try {
                    if (f < 0) {
                        tv.setVisibility(View.GONE);
                    } else {
                        tv.setVisibility(View.VISIBLE);
                        tv.setText("Mengunduh update... " + f + "%");
                    }
                } catch (Throwable ignore) { }
            }
        });
    }

    /** Buka dialog pemasangan APK (FileProvider content://). Android 8+ yang
     *  belum memberi izin "Install unknown apps" diarahkan ke halaman izin
     *  sekali — setelah diaktifkan, tap Update lagi langsung Pasang. */
    public static void promptInstall(final Activity act, File apk) {
        try {
            android.content.pm.PackageManager pm = act.getPackageManager();
            if (Build.VERSION.SDK_INT >= 26 && !pm.canRequestPackageInstalls()) {
                try {
                    Intent st = new Intent(
                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + act.getPackageName()));
                    act.startActivity(st);
                    Toast.makeText(act, "Aktifkan 'Izinkan dari sumber ini' untuk "
                            + "JETunnel, lalu tap Update lagi untuk memasang.",
                            Toast.LENGTH_LONG).show();
                } catch (Throwable t2) {
                    Toast.makeText(act, "Aktifkan izin install aplikasi dari "
                            + "sumber tidak dikenal untuk JETunnel di Pengaturan.",
                            Toast.LENGTH_LONG).show();
                }
                return;
            }
            // content:// via UpdateFileProvider (authority <pkg>.apupdate).
            // BUKAN androidx FileProvider — kelas itu dihapus R8 di APK dasar.
            Uri uri = new Uri.Builder()
                    .scheme("content")
                    .authority(act.getPackageName() + ".apupdate")
                    .appendPath("apk")
                    .appendPath(apk.getName())
                    .build();
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            act.startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(act, "Gagal membuka pemasangan: "
                    + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }
}

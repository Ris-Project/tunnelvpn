package com.aptunnel.auto;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Config Otomatis APTunnel (v2 — sumber: Bot Telegram admin via Worker).
 *
 * DAFTAR LANGSUNG TAMPIL TANPA INTERNET:
 *   1) Saat layar dibuka, daftar config BAWAAN yang tertanam di dalam APK
 *      (assets/configs_aptunnel.json, di-bundel saat build) langsung
 *      dirender — tidak butuh koneksi internet sama sekali.
 *   2) Kalau sebelumnya pengguna pernah tap "Perbarui" saat online, hasil
 *      pengambilan terakhir dicache (autoconfig_cache_v2.json, format v2 —
 *      cache lama format lain diabaikan total). Cache dengan tanggal lebih
 *      baru ditampilkan; kalau tanggalnya SAMA dengan bawaan, KEDUANYA
 *      DIGABUNG (union) — config bawaan tidak pernah disembunyikan oleh
 *      cache yang isinya lebih sedikit/basi.
 *   3) Layar ini OTOMATIS mengambil daftar terbaru dari server admin
 *      (Worker Cloudflare yang menjalankan Bot Telegram) saat dibuka
 *      online, dan tombol "Perbarui" bisa selalu dipakai manual.
 *
 * SUMBER DAFTAR: Worker Cloudflare milik admin
 *   https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config
 *   - Admin mengirim config ke Bot Telegram (webhook di Worker), Worker
 *     menyimpannya (KV) dan endpoint /config menyajikannya sebagai JSON
 *     daftar {updated, configs:[{name, link, date, note}]}.
 *   - Satu sumber, tanpa mirror GitHub/CDN: langsung isinya paling baru,
 *     tidak ada cache CDN basi, tidak kena rate-limit, tidak diblokir ISP
 *     (workers.dev).
 *
 * Tap salah satu config -> dibuka lewat jalur impor resmi aplikasi:
 *   - link aptunnel:// (link share bawaan aplikasi) -> ACTION_VIEW;
 *   - link lain (vless://, vmess://, trojan://, ss://, ssh://, dst.) ->
 *     ACTION_SEND text/plain ke aplikasi ini sendiri (dialog impor bawaan
 *     menerima teks/URI mentah).
 * Pemasangan config perlu internet, tapi MELIHAT daftar tidak.
 */
public class AutoConfigActivity extends Activity {

    // {url, tipe} — tipe "raw" = isi respons langsung berupa JSON daftar.
    // Satu sumber: Worker Cloudflare milik admin (backend Bot Telegram).
    // Admin mengirim config ke bot, bot (webhook di Worker) menyimpannya,
    // endpoint /config menyajikan daftar terbaru. Param t= hanya cache-buster.
    private static final String[][] SOURCES = {
        {"https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config?t=", "raw"},
    };

    // daftar config bawaan yang tertanam di APK (disiapkan rebrand.sh saat build)
    private static final String ASSET_FILE = "configs_aptunnel.json";
    // cache hasil "Perbarui" terakhir yang berhasil (internal storage).
    // v2: nama+format BARU — cache versi lama otomatis diabaikan total, jadi
    // isi basi/lama dari mirror CDN yang pernah tersimpan di HP pengguna
    // tidak akan pernah menimpa daftar bawaan lagi.
    private static final String CACHE_FILE = "autoconfig_cache_v2.json";

    // tema navy neon (senada layar utama APTunnel — latar perisai + peta dunia)
    private static final int C_BG = 0xFF0A0F1E;
    private static final int C_PANEL = 0xE6121D32;   // kartu navy, sedang transparan
    private static final int C_PANEL_STROKE = 0x4D3E7BFF; // garis neon tipis
    private static final int C_TEXT = 0xFFF2F4F8;
    private static final int C_DIM = 0xFF93A6C9;
    private static final int C_ACCENT = 0xFF2E6BFF;
    private static final int C_ACCENT_HI = 0xFF3E7BFF;
    private static final int C_ACCENT_LO = 0xFF1F4FD0;
    private static final int C_BADGE = 0xFF2E6FFF;   // pill BARU biru (foto pemilik)
    private static final int C_CYAN = 0xFF35CFF5;    // aksen cyan (judul/tanggal/petir, foto pemilik)

    private final Handler main = new Handler(Looper.getMainLooper());

    private LinearLayout listContainer;
    private TextView statusView;
    private TextView updatedView;
    private ProgressBar progress;
    private Button refreshButton;

    private final List<Item> items = new ArrayList<Item>();
    private boolean hasLocal = false;
    // tanggal "updated" dari daftar yang SEDANG ditampilkan — dipakai agar
    // mirror/cache yang lebih lama tidak menimpa daftar yang lebih baru
    private String shownUpdated = "";

    private static final class Item {
        String name;
        String link;
        String date;
        String note;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ==== tema neon: gambar latar (perisai + gembok + peta dunia) di belakang ====
        // aset autoconfig_bg.png dipasang rebrand.sh ke res/drawable-nodpi saat build.
        FrameLayout rootF = new FrameLayout(this);
        rootF.setBackgroundColor(C_BG);
        try {
            int rid = getResources().getIdentifier("autoconfig_bg", "drawable", getPackageName());
            if (rid != 0) {
                ImageView bg = new ImageView(this);
                bg.setImageResource(rid);
                bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                rootF.addView(bg, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } catch (Throwable ignore) { /* tanpa gambar latar pun layar tetap jalan */ }

        // dekorasi garis diagonal di pojok kanan atas (foto pemilik)
        try {
            int srid = getResources().getIdentifier("autoconfig_stripes", "drawable", getPackageName());
            if (srid != 0) {
                ImageView stripes = new ImageView(this);
                stripes.setImageResource(srid);
                FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                        dp(140), dp(56), Gravity.TOP | Gravity.END);
                slp.topMargin = dp(14);
                slp.rightMargin = dp(8);
                rootF.addView(stripes, slp);
            }
        } catch (Throwable ignore) { }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        // ==== header foto pemilik: ikon perisai | garis pembatas | judul 2 warna ====
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView shieldIcon = iconView("autoconfig_shield", dp(46), dp(46));
        if (shieldIcon != null) {
            headerRow.addView(shieldIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));
        }

        View vdiv = new View(this);
        GradientDrawable divBg = new GradientDrawable();
        divBg.setColor(C_ACCENT_HI);
        vdiv.setBackground(divBg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(2), dp(46));
        dlp.leftMargin = dp(12);
        dlp.rightMargin = dp(12);
        headerRow.addView(vdiv, dlp);

        LinearLayout headCol = new LinearLayout(this);
        headCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        SpannableString tt = new SpannableString("Config Otomatis");
        tt.setSpan(new ForegroundColorSpan(C_TEXT), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tt.setSpan(new ForegroundColorSpan(C_CYAN), 7, 15, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(tt);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        // glow neon di belakang judul, seperti gaya layar utama
        title.setShadowLayer(18f, 0f, 0f, C_ACCENT);
        headCol.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Daftar config resmi dari Admin APTunnel. Config langsung tampil tanpa internet (bawaan/tersimpan). Config baru dari admin muncul OTOMATIS saat online \u2014 tanpa perlu tap Perbarui.");
        subtitle.setTextColor(C_DIM);
        subtitle.setTextSize(13f);
        subtitle.setPadding(0, dp(4), 0, dp(12));
        headCol.addView(subtitle);

        headerRow.addView(headCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(headerRow);

        refreshButton = new Button(this);
        refreshButton.setText("Perbarui (cek config baru)");
        refreshButton.setTextColor(Color.WHITE);
        refreshButton.setTextSize(14f);
        refreshButton.setAllCaps(false);
        // gradien neon biru kiri->kanan + ikon segarkan (foto pemilik)
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_ACCENT, 0xFF4C9AFF});
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x669FC6FF);
        refreshButton.setBackground(bg);
        refreshButton.setMinimumHeight(dp(50));
        refreshButton.setCompoundDrawablePadding(dp(8));
        int rrid = rid("autoconfig_refresh");
        if (rrid != 0) refreshButton.setCompoundDrawablesWithIntrinsicBounds(rrid, 0, 0, 0);
        refreshButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchList();
            }
        });
        root.addView(refreshButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        updatedView = new TextView(this);
        updatedView.setTextColor(C_DIM);
        updatedView.setTextSize(12f);
        updatedView.setGravity(Gravity.CENTER_VERTICAL);

        // bar info "Sumber: ... | Diperbarui admin: ..." dalam pill rounded
        // + ikon orang, tanggal cyan (foto pemilik)
        LinearLayout infoPill = new LinearLayout(this);
        infoPill.setOrientation(LinearLayout.HORIZONTAL);
        infoPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable ipBg = new GradientDrawable();
        ipBg.setColor(0xE60C1730);
        ipBg.setCornerRadius(dp(20));
        ipBg.setStroke(dp(1), C_PANEL_STROKE);
        infoPill.setBackground(ipBg);
        infoPill.setPadding(dp(12), dp(8), dp(12), dp(8));
        ImageView person = iconView("autoconfig_person", dp(15), dp(15));
        if (person != null) {
            infoPill.addView(person, new LinearLayout.LayoutParams(dp(15), dp(15)));
            updatedView.setPadding(dp(8), 0, 0, 0);
        }
        infoPill.addView(updatedView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(10);
        root.addView(infoPill, ilp);

        // ==== bar status (Total config + notifikasi) DI ATAS DAFTAR ====
        // Dulu pill ini ada di BAWAH layar: tidak kelihatan karena tertutup
        // tombol navigasi HP (home/back). Pemilik minta pindah ke atas supaya
        // Total config dan notifikasi offline langsung terlihat saat dibuka.
        statusView = new TextView(this);
        statusView.setTextColor(C_DIM);
        statusView.setTextSize(12f);
        statusView.setGravity(Gravity.CENTER);

        LinearLayout statusPill = new LinearLayout(this);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER);
        GradientDrawable spBg = new GradientDrawable();
        spBg.setColor(0xE60C1730);
        spBg.setCornerRadius(dp(14));
        spBg.setStroke(dp(1), 0x3D3E7BFF);
        statusPill.setBackground(spBg);
        statusPill.setPadding(dp(12), dp(8), dp(12), dp(8));
        statusPill.addView(statusView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = dp(6);
        root.addView(statusPill, stlp);

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE); // hanya muncul saat benar-benar mengambil data
        root.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(28)));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(true);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(0, dp(8), 0, dp(8));
        scroll.addView(listContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ==== isi layar di atas latar ====
        rootF.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootF, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // LANGSUNG TAMPIL: render daftar bawaan/cache tanpa jaringan.
        // Parsing JSON-nya kecil (beberapa KB), aman di UI thread.
        showLocalList();

        // OTOMATIS: saat layar dibuka online, segarkan daftar dari server
        // admin (dibatasi maksimal 1x per menit biar tidak spam request).
        autoRefreshMaybe();
    }

    private int dp(int v) {
        float s = getResources().getDisplayMetrics().density;
        return Math.round(v * s);
    }

    /** ID resource drawable berdasarkan nama (aset tema dipasang rebrand.sh);
     *  0 kalau tidak ada — layar tetap jalan tanpa ikon. */
    private int rid(String name) {
        try {
            return getResources().getIdentifier(name, "drawable", getPackageName());
        } catch (Throwable t) {
            return 0;
        }
    }

    private ImageView iconView(String name, int w, int h) {
        int r = rid(name);
        if (r == 0) return null;
        ImageView iv = new ImageView(this);
        iv.setImageResource(r);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    /** Teks bar info: tanggal "Diperbarui admin" cyan + bold seperti foto pemilik. */
    private CharSequence updatedText(String sourceLabel, String updated) {
        String base = "Sumber: " + sourceLabel
                + (TextUtils.isEmpty(updated) ? "" : "  |  Diperbarui admin: " + updated);
        if (TextUtils.isEmpty(updated)) return base;
        SpannableString ss = new SpannableString(base);
        int s = base.length() - updated.length();
        ss.setSpan(new ForegroundColorSpan(C_CYAN), s, base.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ss.setSpan(new StyleSpan(Typeface.BOLD), s, base.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    // ---------- daftar bawaan / cache (tanpa internet) ----------

    /** Render daftar config dari cache "Perbarui" terakhir atau dari aset bawaan APK.
     *  - Cache hanya dipakai kalau formatnya v2 (cache lama diabaikan total).
     *  - Tanggal cache lebih baru  -> tampilkan cache.
     *  - Tanggal bawaan lebih baru -> tampilkan bawaan.
     *  - Tanggal SAMA             -> gabungkan keduanya (union), supaya cache
     *    lama yang isinya lebih sedikit tidak pernah menyembunyikan config
     *    bawaan yang lebih banyak. */
    private void showLocalList() {
        String cacheJson = readCache();
        String assetJson = readAssetList();
        String json = null;
        String source = null;
        boolean merged = false;
        if (cacheJson != null && assetJson != null) {
            int cmp = compareUpdated(updatedOf(cacheJson), updatedOf(assetJson));
            if (cmp > 0) {
                json = cacheJson;
                source = "Tersimpan (offline)";
            } else if (cmp < 0) {
                json = assetJson;
                source = "Bawaan aplikasi (offline)";
            } else {
                merged = true;
            }
        } else if (cacheJson != null) {
            json = cacheJson;
            source = "Tersimpan (offline)";
        } else if (assetJson != null) {
            json = assetJson;
            source = "Bawaan aplikasi (offline)";
        }
        try {
            hasLocal = true;
            if (merged) {
                renderMerged(cacheJson, assetJson);
            } else if (json != null) {
                render(json, source);
            } else {
                hasLocal = false;
                statusView.setText("Config bawaan tidak ditemukan. Tap Perbarui dengan koneksi internet.");
            }
        } catch (Throwable t) {
            hasLocal = false;
            statusView.setText("Daftar bawaan tidak valid (hubungi admin).");
        }
    }

    /** Gabungkan daftar bawaan + daftar tersimpan (tanggal "updated" sama):
     *  semua config bawaan tetap tampil, plus config yang hanya ada di cache
     *  (mis. ditambahkan admin hari itu dan sudah di-Perbarui pengguna).
     *  Duplikat nama dibuang — nama bawaan menang untuk urutan tampil. */
    private void renderMerged(String cacheJson, String assetJson) throws Exception {
        JSONObject a = new JSONObject(assetJson);
        JSONArray arrA = a.optJSONArray("configs");
        if (arrA == null) {
            render(assetJson, "Bawaan aplikasi (offline)");
            return;
        }
        Set<String> names = new HashSet<String>();
        JSONArray mergedArr = new JSONArray();
        for (int i = 0; i < arrA.length(); i++) {
            JSONObject e = arrA.optJSONObject(i);
            if (e == null) continue;
            mergedArr.put(e);
            String nm = e.optString("name", "").trim();
            if (nm.length() > 0) names.add(nm);
        }
        JSONObject c = new JSONObject(cacheJson);
        JSONArray arrC = c.optJSONArray("configs");
        if (arrC != null) {
            for (int i = 0; i < arrC.length(); i++) {
                JSONObject e = arrC.optJSONObject(i);
                if (e == null) continue;
                String nm = e.optString("name", "").trim();
                if (nm.length() == 0 || names.contains(nm)) continue;
                names.add(nm);
                mergedArr.put(e);
            }
        }
        JSONObject out = new JSONObject();
        out.put("updated", a.optString("updated", c.optString("updated", "")));
        out.put("configs", mergedArr);
        render(out.toString(), "Bawaan + Tersimpan (offline)");
    }

    private String readAssetList() {
        try {
            InputStream in = getAssets().open(ASSET_FILE);
            try {
                String s = readAll(in);
                new JSONObject(s); // validasi cepat
                return s;
            } finally {
                try { in.close(); } catch (Throwable ignore) { }
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private String readCache() {
        try {
            File f = getFileStreamPath(CACHE_FILE);
            if (!f.exists() || f.length() == 0) return null;
            FileInputStream in = new FileInputStream(f);
            try {
                String s = readAll(in);
                JSONObject o = new JSONObject(s);
                // HANYA cache format v2 yang dipakai — cache versi lama diabaikan
                // total (ini yang menyembuhkan HP dengan cache lama berisi
                // daftar basi dari mirror CDN yang belum di-purge).
                if (o.optInt("cacheVersion", 0) != 2) return null;
                if (o.optJSONArray("configs") == null) return null;
                return s;
            } finally {
                try { in.close(); } catch (Throwable ignore) { }
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private void saveCache(String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONObject wrapped = new JSONObject();
            wrapped.put("cacheVersion", 2);
            wrapped.put("updated", o.optString("updated", ""));
            JSONArray arr = o.optJSONArray("configs");
            if (arr != null) wrapped.put("configs", arr);
            OutputStream os = openFileOutput(CACHE_FILE, MODE_PRIVATE);
            try {
                os.write(wrapped.toString().getBytes(StandardCharsets.UTF_8));
            } finally {
                try { os.close(); } catch (Throwable ignore) { }
            }
        } catch (Throwable ignore) {
            // cache hanya optimasi — gagal simpan tidak masalah
        }
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8));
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

    // ---------- networking (tombol Perbarui + auto-refresh saat dibuka) ----------

    private final Runnable autoTick = new Runnable() {
        @Override
        public void run() {
            autoRefreshMaybe();
            main.postDelayed(this, 45000L);
        }
    };

    /** Auto-refresh config baru TANPA perlu tap "Perbarui": dijalankan
     *  setiap layar dibuka / dikunjungi lagi (onCreate + onResume) dan
     *  berkala selama layar terbuka (autoTick, tiap 45 detik).
     *  Pencobaan dibatasi minimal 15 detik sekali (anti-spam rotasi layar).
     *  Jadi begitu admin menambahkan config lewat Bot Telegram, config
     *  langsung muncul sendiri di layar saat aplikasi online. */
    private void autoRefreshMaybe() {
        try {
            SharedPreferences p = getSharedPreferences("aptunnel_auto", MODE_PRIVATE);
            long last = p.getLong("last_attempt", 0L);
            if (System.currentTimeMillis() - last > 15000L) {
                fetchList();
            }
        } catch (Throwable ignore) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // layar dikunjungi lagi (mis. balik dari aplikasi lain) -> cek config
        // baru juga, tetap otomatis tanpa perlu tap Perbarui
        autoRefreshMaybe();
        main.postDelayed(autoTick, 45000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(autoTick);
    }

    private void fetchList() {
        // catat waktu percobaan (sukses/gagal) untuk jeda auto-refresh
        try {
            getSharedPreferences("aptunnel_auto", MODE_PRIVATE)
                    .edit().putLong("last_attempt", System.currentTimeMillis()).apply();
        } catch (Throwable ignore) { }
        setBusy(true);
        statusView.setTextColor(C_DIM);
        statusView.setText("Mengambil daftar config dari admin...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                String body = null;
                int mirror = 0;
                final long at = System.currentTimeMillis();
                for (int i = 0; i < SOURCES.length; i++) {
                    try {
                        String raw = httpGet(SOURCES[i][0] + at);
                        validate(raw); // tolak respons sampah/HTML (HTTP 200 pun)
                        body = raw;
                        mirror = i + 1;
                        break;
                    } catch (Throwable t) {
                        err = (t.getMessage() == null) ? t.getClass().getSimpleName() : t.getMessage();
                    }
                }
                final String fBody = body;
                final String fErr = err;
                final int fMirror = mirror;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        setBusy(false);
                        if (fErr != null && fBody == null) {
                            statusView.setTextColor(C_DIM);
                            if (fErr.contains("HTTP 404")) {
                                statusView.setText("Server admin belum berisi config (worker belum aktif). Admin kirim config lewat Bot Telegram dulu, lalu tap Perbarui.");
                            } else if (hasLocal) {
                                // warna amber + teks sesuai posisi baru (bar status
                                // sekarang di ATAS, daftar ada DI BAWAHnya)
                                statusView.setTextColor(0xFFFFC46B);
                                statusView.setText("Tidak ada koneksi internet \u2014 tetap menampilkan config tersimpan di bawah. Saat online, config terbaru admin muncul otomatis.");
                            } else {
                                statusView.setText("Gagal mengambil daftar (" + SOURCES.length
                                        + " sumber dicoba: " + fErr + "). Cek koneksi internet; jika VPN/tunnel "
                                        + "sedang aktif coba matikan sementara lalu tap Perbarui.");
                            }
                            return;
                        }
                        try {
                            if (compareUpdated(updatedOf(fBody), shownUpdated) >= 0) {
                                saveCache(fBody);
                                hasLocal = true;
                                render(fBody, "Admin APTunnel (Bot)");
                            } else {
                                statusView.setText("Server masih menyimpan daftar lebih lama."
                                        + " Daftar di layar sudah paling baru \u2014 coba lagi nanti.");
                            }
                        } catch (Throwable t) {
                            // sertakan detail kegagalan supaya admin bisa tahu
                            // apa yang salah dengan isi daftar dari server
                            String det = (t.getMessage() == null)
                                    ? t.getClass().getSimpleName() : t.getMessage();
                            statusView.setText("Format daftar config tidak valid (hubungi admin)."
                                    + " Detail: " + det);
                        }
                    }
                });
            }
        }, "aptunnel-autoconfig").start();
    }

    /** Validasi isi daftar: harus JSON dengan array "configs" — menolak
     *  respons sampah (halaman HTML / pesan blokir operator yang balas 200). */
    private static void validate(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        if (o.optJSONArray("configs") == null) {
            throw new Exception("daftar configs tidak ada");
        }
    }

    /** Baca tanggal "updated" dari JSON daftar ("" kalau tidak ada/tidak valid). */
    private static String updatedOf(String json) {
        try {
            return new JSONObject(json).optString("updated", "").trim();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Bandingkan dua nilai "updated" (mis. "2026-12-24" atau
     *  "2026-12-24 22:30"). >= 0 berarti a lebih baru/sama. Kalau keduanya
     *  memuat jam, jam ikut dibandingkan — admin bisa menambah jam saat
     *  mengedit file supaya perubahan di hari yang sama tetap terdeteksi. */
    private static int compareUpdated(String a, String b) {
        if (a == null) a = "";
        if (b == null) b = "";
        boolean da = a.matches("\\d{4}-\\d{2}-\\d{2}.*");
        boolean db = b.matches("\\d{4}-\\d{2}-\\d{2}.*");
        if (da && db) {
            if (a.trim().length() > 10 && b.trim().length() > 10) {
                return a.trim().compareTo(b.trim());
            }
            return a.substring(0, 10).compareTo(b.substring(0, 10));
        }
        return a.compareTo(b);
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(12000);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("User-Agent", "APTunnel-AutoConfig");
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

    // ---------- rendering ----------

    private void render(String json, String sourceLabel) throws Exception {
        JSONObject o = new JSONObject(json);
        String updated = o.optString("updated", null);
        JSONArray arr = o.optJSONArray("configs");
        shownUpdated = TextUtils.isEmpty(updated) ? "" : updated.trim();

        items.clear();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject e = arr.optJSONObject(i);
                if (e == null) continue;
                // SEMUA config di daftar ditampilkan — config dengan link
                // kosong juga tampil (kartunya memberi tahu "link kosong")
                // supaya jumlah kartu selalu sama dengan jumlah config admin.
                Item it = new Item();
                it.link = e.optString("link", "").trim();
                it.name = e.optString("name", "").trim();
                if (TextUtils.isEmpty(it.name)) it.name = "Config " + (i + 1);
                it.date = e.optString("date", "").trim();
                it.note = e.optString("note", "").trim();
                items.add(it);
            }
        }

        SharedPreferences p = getSharedPreferences("aptunnel_auto", MODE_PRIVATE);
        Set<String> seen = p.getStringSet("seen", new HashSet<String>());

        updatedView.setText(updatedText(sourceLabel, updated));

        statusView.setTextColor(C_DIM);
        statusView.setText("");
        listContainer.removeAllViews();

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Belum ada config otomatis dari admin.");
            empty.setTextColor(C_DIM);
            empty.setTextSize(14f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(24), 0, 0);
            listContainer.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            // deteksi link duplikat: dua config atau lebih yang link-nya sama
            // persis akan menghasilkan SATU config yang sama saat dipasang —
            // ditandai jelas di kartunya supaya admin langsung tahu
            java.util.HashMap<String, Integer> linkCount = new java.util.HashMap<String, Integer>();
            for (int i = 0; i < items.size(); i++) {
                String lk = items.get(i).link;
                Integer n = linkCount.get(lk);
                linkCount.put(lk, n == null ? 1 : n + 1);
            }
            int fresh = 0;
            for (int i = 0; i < items.size(); i++) {
                final Item it = items.get(i);
                boolean isNew = !seen.contains(key(it));
                if (isNew) fresh++;
                Integer cnt = linkCount.get(it.link);
                try {
                    // satu kartu gagal tidak boleh menggagalkan seluruh daftar
                    listContainer.addView(buildRow(it, isNew, cnt == null ? 1 : cnt),
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                } catch (Throwable t) { /* lanjut ke config berikutnya */ }
            }
            if (fresh > 0) {
                statusView.setTextColor(0xFFE8F1FF);
                statusView.setText("Total: " + items.size() + " config ("
                        + fresh + " baru). Tap untuk memasang (butuh internet).");
            } else {
                statusView.setTextColor(C_DIM);
                statusView.setText("Total: " + items.size()
                        + " config. Semua sudah pernah dipasang. Tap untuk memasang ulang.");
            }
        }

    }

    private View buildRow(final Item it, boolean isNew, int dupCount) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(C_PANEL);
        panel.setCornerRadius(dp(14));
        // garis tepi neon tipis — senada tema layar utama
        panel.setStroke(dp(1), C_PANEL_STROKE);
        row.setBackground(panel);
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        // badge logo bulat A + orbit di kiri kartu (foto pemilik)
        ImageView logo = iconView("autoconfig_logo", dp(40), dp(40));
        if (logo != null) {
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(40), dp(40));
            llp.rightMargin = dp(10);
            head.addView(logo, llp);
        }

        TextView name = new TextView(this);
        name.setText(it.name);
        name.setTextColor(C_TEXT);
        name.setTextSize(16f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        // nama config admin (mis. "Confix XL", "ILFix", "Jabar") bisa panjang:
        // beri 2 baris sebelum dipotong
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (isNew) {
            TextView badge = new TextView(this);
            badge.setText("BARU");
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(11f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(9), dp(2), dp(9), dp(3));
            GradientDrawable b = new GradientDrawable();
            b.setColor(C_BADGE);
            b.setCornerRadius(dp(9));
            b.setStroke(dp(1), 0x55BFD9FF);
            badge.setBackground(b);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.leftMargin = dp(8);
            head.addView(badge, bp);
        }
        row.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (dupCount > 1) {
            TextView dup = new TextView(this);
            dup.setText("Link sama persis dengan config lain (" + dupCount
                    + "x) — dipasang hanya jadi 1 config. Ganti link salah satunya.");
            dup.setTextColor(0xFFFFB74D);
            dup.setTextSize(12f);
            dup.setPadding(0, dp(6), 0, 0);
            row.addView(dup, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        String meta = "";
        if (!TextUtils.isEmpty(it.date)) meta += it.date;
        if (!TextUtils.isEmpty(it.note)) meta += (meta.length() > 0 ? "  |  " : "") + it.note;
        if (meta.length() > 0) {
            TextView metaView = new TextView(this);
            metaView.setText(meta);
            metaView.setTextColor(C_DIM);
            metaView.setTextSize(12f);
            metaView.setPadding(0, dp(3), 0, 0);
            row.addView(metaView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        boolean noLink = TextUtils.isEmpty(it.link);
        TextView open = new TextView(this);
        open.setText(noLink
                ? "Link config kosong — hubungi admin"
                : "Tap untuk memasang config ini");
        open.setTextColor(noLink ? C_DIM : C_CYAN);
        open.setTextSize(12f);
        int boltRid = noLink ? 0 : rid("autoconfig_bolt");
        if (boltRid != 0) {
            open.setCompoundDrawablesWithIntrinsicBounds(boltRid, 0, 0, 0);
            open.setCompoundDrawablePadding(dp(6));
        }
        open.setPadding(0, dp(6), 0, 0);
        row.addView(open, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (TextUtils.isEmpty(it.link)) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Link config kosong (hubungi admin).", Toast.LENGTH_SHORT).show();
                } else {
                    openConfig(it);
                }
            }
        });

        wrap.addView(row);
        listContainer.addView(wrap, lp);
        return wrap;
    }

    private void openConfig(Item it) {
        try {
            Intent i;
            if (it.link.startsWith("aptunnel://") || it.link.startsWith("1ftunnel://")) {
                // link share bawaan aplikasi -> jalur VIEW resmi (dialog impor)
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(it.link));
            } else {
                // URI/teks mentah lain (vless://, vmess://, trojan://, ss://,
                // ssh://, dsb.) -> dialog impor bawaan via ACTION_SEND
                i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, it.link);
            }
            i.setPackage(getPackageName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            SharedPreferences p = getSharedPreferences("aptunnel_auto", MODE_PRIVATE);
            Set<String> seen = new HashSet<String>(p.getStringSet("seen", new HashSet<String>()));
            seen.add(key(it));
            p.edit().putStringSet("seen", seen).apply();
        } catch (Throwable t) {
            Toast.makeText(this, "Gagal membuka config.", Toast.LENGTH_SHORT).show();
        }
    }

    private static String key(Item it) {
        return it.name + "|" + String.valueOf(it.link.hashCode());
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        refreshButton.setEnabled(!busy);
        refreshButton.setText(busy ? "Memuat..." : "Perbarui (cek config baru)");
    }
}

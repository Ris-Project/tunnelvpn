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

    // tema navy neon cyber (senada layar utama APTunnel — neon biru + cyan)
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
    private static final int C_CYAN_HI = 0xFF5FF0FF; // cyan lebih terang (tombol pasang, foto pemilik)
    private static final int C_BTN_FILL_A = 0xFF14367E; // tombol Perbarui: gradien biru gelap
    private static final int C_BTN_FILL_B = 0xFF0B1B44;
    private static final int C_PILL_FILL = 0xE60C1730; // pill info/status
    private static final int C_INSTALL_FILL = 0x331A4A9E; // tombol pasang: biru transparan

    private final Handler main = new Handler(Looper.getMainLooper());

    private LinearLayout listContainer;
    private TextView statusView;
    private TextView updatedView;
    private ProgressBar progress;
    // tombol Perbarui gaya kartu (ikon lingkaran + judul + subjudul + chevron)
    private LinearLayout refreshCard;
    private TextView refreshTitle;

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

        // dekorasi garis diagonal di pojok kanan atas tidak dipakai lagi —
        // background cyber baru sudah memuat sorot neon diagonal sendiri

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        // ==== header modern: logo APTunnel | garis | judul 2 warna | perisai ====
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        // logo bulat APTunnel (orbit "A") di kiri — lebih modern dari ikon saja
        ImageView logo = iconView("autoconfig_logo", dp(48), dp(48));
        if (logo != null) {
            headerRow.addView(logo, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }

        View vdiv = new View(this);
        GradientDrawable divBg = new GradientDrawable();
        divBg.setColor(C_ACCENT_HI);
        vdiv.setBackground(divBg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(2), dp(44));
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

        // subjudul lebih pendek & ringkas; kata "Perbarui" disorot cyan
        TextView subtitle = new TextView(this);
        String subText = "Daftar config resmi Admin APTunnel — langsung tampil "
                + "tanpa internet. Config baru muncul OTOMATIS saat online, "
                + "tanpa perlu tap Perbarui.";
        SpannableString ss = new SpannableString(subText);
        int ps = subText.lastIndexOf("Perbarui");
        if (ps >= 0) {
            ss.setSpan(new ForegroundColorSpan(C_CYAN), ps, subText.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss.setSpan(new StyleSpan(Typeface.BOLD), ps, subText.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        subtitle.setText(ss);
        subtitle.setTextColor(C_DIM);
        subtitle.setTextSize(12f);
        subtitle.setPadding(0, dp(4), 0, dp(12));
        headCol.addView(subtitle);

        headerRow.addView(headCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // perisai neon di pojok kanan atas (senada mockup pemilik)
        ImageView shieldIcon = iconView("autoconfig_shield", dp(34), dp(34));
        if (shieldIcon != null) {
            LinearLayout.LayoutParams slp2 =
                    new LinearLayout.LayoutParams(dp(34), dp(34));
            slp2.leftMargin = dp(6);
            headerRow.addView(shieldIcon, slp2);
        }
        root.addView(headerRow);

        // ==== tombol Perbarui elegan & mencolok: kartu gradien bercahaya ====
        // ikon segarkan dalam lingkaran gradien + judul + subjudul + chevron
        refreshCard = new LinearLayout(this);
        refreshCard.setOrientation(LinearLayout.HORIZONTAL);
        refreshCard.setGravity(Gravity.CENTER_VERTICAL);
        refreshCard.setClickable(true);
        refreshCard.setFocusable(true);
        GradientDrawable rbg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_BTN_FILL_A, C_BTN_FILL_B});
        rbg.setCornerRadius(dp(20));
        rbg.setStroke(dp(2), 0xFF3E7BFF);
        refreshCard.setBackground(rbg);
        refreshCard.setPadding(dp(12), dp(10), dp(12), dp(10));

        // lingkaran gradien biru berisi ikon segarkan putih
        FrameLayout circle = new FrameLayout(this);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setShape(GradientDrawable.OVAL);
        cbg.setColors(new int[]{C_ACCENT_HI, C_ACCENT_LO});
        cbg.setOrientation(GradientDrawable.Orientation.TL_BR);
        circle.setBackground(cbg);
        ImageView ricon = iconView("autoconfig_refresh", dp(22), dp(22));
        if (ricon != null) {
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    dp(22), dp(22), Gravity.CENTER);
            circle.addView(ricon, flp);
        }
        refreshCard.addView(circle, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout rtxtCol = new LinearLayout(this);
        rtxtCol.setOrientation(LinearLayout.VERTICAL);
        rtxtCol.setPadding(dp(10), 0, 0, 0);

        refreshTitle = new TextView(this);
        refreshTitle.setText("Perbarui (cek config baru)");
        refreshTitle.setTextColor(C_TEXT);
        refreshTitle.setTextSize(15f);
        refreshTitle.setTypeface(Typeface.DEFAULT_BOLD);
        rtxtCol.addView(refreshTitle);

        TextView refreshSub = new TextView(this);
        refreshSub.setText("Klik untuk mendapatkan config terbaru");
        refreshSub.setTextColor(C_DIM);
        refreshSub.setTextSize(11f);
        rtxtCol.addView(refreshSub);

        refreshCard.addView(rtxtCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // chevron '>' penanda tombol bisa ditekan
        TextView chev = new TextView(this);
        chev.setText("\u203A");
        chev.setTextColor(C_CYAN);
        chev.setTextSize(28f);
        chev.setTypeface(Typeface.DEFAULT_BOLD);
        refreshCard.addView(chev, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refreshCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchList();
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(4);
        root.addView(refreshCard, rlp);

        updatedView = new TextView(this);
        updatedView.setTextColor(C_DIM);
        updatedView.setTextSize(12f);
        updatedView.setGravity(Gravity.CENTER_VERTICAL);

        // ==== informasi admin RINGKAS dalam pill: ikon orang + tanggal cyan ====
        LinearLayout infoPill = new LinearLayout(this);
        infoPill.setOrientation(LinearLayout.HORIZONTAL);
        infoPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable ipBg = new GradientDrawable();
        ipBg.setColor(C_PILL_FILL);
        ipBg.setCornerRadius(dp(20));
        ipBg.setStroke(dp(1), C_PANEL_STROKE);
        infoPill.setBackground(ipBg);
        infoPill.setPadding(dp(12), dp(7), dp(12), dp(7));
        ImageView person = iconView("autoconfig_person", dp(14), dp(14));
        if (person != null) {
            infoPill.addView(person, new LinearLayout.LayoutParams(dp(14), dp(14)));
            updatedView.setPadding(dp(7), 0, 0, 0);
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
        spBg.setColor(C_PILL_FILL);
        spBg.setCornerRadius(dp(14));
        spBg.setStroke(dp(1), 0x3D3E7BFF);
        statusPill.setBackground(spBg);
        statusPill.setPadding(dp(12), dp(7), dp(12), dp(7));
        // ikon petir cyan kecil di depan teks status (senada mockup pemilik)
        ImageView boltIcon = iconView("autoconfig_bolt", dp(13), dp(13));
        if (boltIcon != null) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(13), dp(13));
            blp.rightMargin = dp(6);
            statusPill.addView(boltIcon, blp);
        }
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

    /** Teks info admin RINGKAS: "Admin APTunnel (Bot)  •  Diperbarui: ..."
     *  — tanggal cyan + bold (permintaan pemilik: info lebih ringkas). */
    private CharSequence updatedText(String sourceLabel, String updated) {
        String base = "Admin APTunnel (Bot)"
                + (TextUtils.isEmpty(updated) ? "" : "  \u2022  Diperbarui: " + updated);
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
            listContainer.addView(buildFooter(), new LinearLayout.LayoutParams(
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
            // footer tagline di bawah kartu terakhir (mockup pemilik)
            listContainer.addView(buildFooter(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

    }

    /** Kartu config RAPI & PADAT: logo bulat + nama + badge BARU🔥, baris
     *  tanggal/note, lalu tombol pemasangan gaya pill neon (mockup pemilik). */
    private View buildRow(final Item it, boolean isNew, int dupCount) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(C_PANEL);
        panel.setCornerRadius(dp(18));
        // garis tepi neon tipis — senada tema layar utama
        panel.setStroke(dp(1), C_PANEL_STROKE);
        row.setBackground(panel);
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        // badge logo bulat A + orbit di kiri kartu (foto pemilik)
        ImageView logo = iconView("autoconfig_logo", dp(38), dp(38));
        if (logo != null) {
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(38), dp(38));
            llp.rightMargin = dp(9);
            head.addView(logo, llp);
        }

        // nama config dengan ikon bar-chart (mockup pemilik) di depannya
        TextView name = new TextView(this);
        name.setText("\uD83D\uDCCA " + it.name);
        name.setTextColor(C_TEXT);
        name.setTextSize(15f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        // nama config admin (mis. "Confix XL", "ILFix", "Jabar") bisa panjang:
        // beri 2 baris sebelum dipotong
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (isNew) {
            TextView badge = new TextView(this);
            // badge "BARU🔥" (mockup pemilik) — pill gradien biru menyala
            badge.setText("BARU \uD83D\uDD25");
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(10f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(9), dp(3), dp(9), dp(3));
            GradientDrawable b = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{C_ACCENT_HI, C_BADGE});
            b.setCornerRadius(dp(11));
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
                    + "x) \u2014 dipasang hanya jadi 1 config. Ganti link salah satunya.");
            dup.setTextColor(0xFFFFB74D);
            dup.setTextSize(11f);
            dup.setPadding(0, dp(5), 0, 0);
            row.addView(dup, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // baris meta ringkas: 📅 tanggal (cyan) | 🛡 note — sesuai mockup
        boolean hasDate = !TextUtils.isEmpty(it.date);
        boolean hasNote = !TextUtils.isEmpty(it.note);
        if (hasDate || hasNote) {
            String meta = (hasDate ? "\uD83D\uDCC5 " + it.date : "")
                    + (hasDate && hasNote ? "   |   " : "")
                    + (hasNote ? "\uD83D\uDEE1 " + it.note : "");
            TextView metaView = new TextView(this);
            metaView.setText(meta);
            metaView.setTextColor(C_DIM);
            metaView.setTextSize(11f);
            metaView.setPadding(0, dp(4), 0, 0);
            if (hasDate) {
                // sorot tanggal dengan cyan agar kartu lebih hidup (mockup pemilik)
                SpannableString ms = new SpannableString(meta);
                int ds = meta.indexOf(it.date);
                if (ds >= 0) {
                    ms.setSpan(new ForegroundColorSpan(C_CYAN), ds,
                            ds + it.date.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    metaView.setText(ms);
                }
            }
            row.addView(metaView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // ==== tombol pemasangan config: pill neon biru-cyan + panah ====
        boolean noLink = TextUtils.isEmpty(it.link);
        LinearLayout install = new LinearLayout(this);
        install.setOrientation(LinearLayout.HORIZONTAL);
        install.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(C_INSTALL_FILL);
        ibg.setCornerRadius(dp(20));
        ibg.setStroke(dp(1), noLink ? 0x3393A6C9 : 0x6635CFF5);
        install.setBackground(ibg);
        install.setPadding(dp(12), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(9);
        install.setClickable(true);
        install.setFocusable(true);

        TextView open = new TextView(this);
        open.setText(noLink
                ? "Link config kosong \u2014 hubungi admin"
                : "\uD83C\uDF80 Tap untuk memasang config ini");
        open.setTextColor(noLink ? C_DIM : C_CYAN_HI);
        open.setTextSize(12f);
        open.setTypeface(noLink ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD);
        open.setPadding(0, 0, 0, 0);
        install.addView(open, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!noLink) {
            // panah dalam lingkaran kecil di ujung kanan tombol
            FrameLayout arrow = new FrameLayout(this);
            GradientDrawable abg = new GradientDrawable();
            abg.setShape(GradientDrawable.OVAL);
            abg.setColor(0x552E6BFF);
            abg.setStroke(dp(1), 0x8835CFF5);
            arrow.setBackground(abg);
            TextView at = new TextView(this);
            at.setText("\u2192");
            at.setTextColor(Color.WHITE);
            at.setTextSize(12f);
            at.setGravity(Gravity.CENTER);
            arrow.addView(at, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
            install.addView(arrow, new LinearLayout.LayoutParams(dp(22), dp(22)));

            install.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openConfig(it);
                }
            });
        }
        row.addView(install, ilp);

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

    /** Footer tagline di bawah daftar (mockup pemilik): logo + "AP Tunnel —
     *  Koneksi Stabil, Akses Tanpa Batas". */
    private View buildFooter() {
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(18), 0, dp(10));

        TextView t1 = new TextView(this);
        t1.setText("AP Tunnel");
        t1.setTextColor(C_CYAN);
        t1.setTextSize(14f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        t1.setShadowLayer(14f, 0f, 0f, C_ACCENT);
        t1.setGravity(Gravity.CENTER);
        foot.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText("Koneksi Stabil, Akses Tanpa Batas");
        t2.setTextColor(C_DIM);
        t2.setTextSize(11f);
        t2.setGravity(Gravity.CENTER);
        t2.setPadding(0, dp(3), 0, 0);
        foot.addView(t2);
        return foot;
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
        refreshCard.setEnabled(!busy);
        refreshCard.setAlpha(busy ? 0.55f : 1f);
        refreshTitle.setText(busy ? "Memuat..." : "Perbarui (cek config baru)");
    }
}

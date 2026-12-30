package com.aptunnel.auto;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.text.style.StyleSpan;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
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
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.aptunnel.update.AppUpdater;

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
 *   - PRIMARY: langsung dari Worker — isinya paling baru, tidak ada cache
 *     CDN basi, tidak kena rate-limit.
 *   - CADANGAN (laporan pemilik 2026-12-29: "kalo pake WiFi bisa tapi kalo
 *     pake data kuota gabisa"): operator seluler Indonesia memblokir
 *     *.workers.dev di jaringan data, jadi kalau sumber utama gagal,
 *     SALINAN OTOMATIS dari CI (workflow mirror-configs.yml — tiap 6 jam +
 *     tiap push main) dicoba berurutan, sumber pertama yang berhasil dipakai:
 *       2) GitHub Pages (ris-project.github.io)
 *       3) raw.githubusercontent.com branch "mirror"
 *       4) cdn.jsdelivr.net @mirror (cache jsDelivr bisa basi ±12 jam,
 *          hanya jaring terakhir)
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
    // Sumber utama: Worker Cloudflare milik admin (backend Bot Telegram).
    // Admin mengirim config ke bot, bot (webhook di Worker) menyimpannya,
    // endpoint /config menyajikan daftar terbaru. Param t= hanya cache-buster.
    // Sumber 2-4 = salinan otomatis CI (workflow mirror-configs.yml) — dicoba
    // berurutan HANYA kalau sumber sebelumnya gagal (mis. *.workers.dev
    // diblokir operator saat pakai data kuota); sumber pertama yang berhasil
    // dipakai, jadi selama Worker sehat isi daftar selalu paling segar.
    private static final String[][] SOURCES = {
        {"https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config?t=", "raw", "worker"},
        {"https://ris-project.github.io/tunnelvpn/configs.json?t=", "raw", "github.io"},
        {"https://raw.githubusercontent.com/Ris-Project/tunnelvpn/mirror/configs.json?t=", "raw", "github-raw"},
        {"https://cdn.jsdelivr.net/gh/Ris-Project/tunnelvpn@mirror/configs.json?t=", "raw", "jsdelivr"},
    };

    // daftar config bawaan yang tertanam di APK (disiapkan rebrand.sh saat build)
    private static final String ASSET_FILE = "configs_aptunnel.json";
    // cache hasil "Perbarui" terakhir yang berhasil (internal storage).
    // v2: nama+format BARU — cache versi lama otomatis diabaikan total, jadi
    // isi basi/lama dari mirror CDN yang pernah tersimpan di HP pengguna
    // tidak akan pernah menimpa daftar bawaan lagi.
    private static final String CACHE_FILE = "autoconfig_cache_v2.json";

    // tema navy neon cyber (senada layar utama APTunnel — neon biru + cyan)
    private static final int C_BG = 0xFF0A0F0C;
    private static final int C_PANEL = 0xF20D1710;   // kartu navy gelap (foto pemilik)
    private static final int C_PANEL_STROKE = 0x6635E05C; // garis neon lebih jelas (foto pemilik)
    private static final int C_TEXT = 0xFFF2F4F8;
    private static final int C_DIM = 0xFF93C9A4;
    private static final int C_BRIGHT = 0xFFDDFAD9;  // deskripsi header terang (foto pemilik)
    private static final int C_ACCENT = 0xFF2EBF5C;
    private static final int C_ACCENT_HI = 0xFF3EE760;
    private static final int C_ACCENT_LO = 0xFF1F8F38;
    private static final int C_BADGE = 0xFF2ED25C;   // pill BARU biru (foto pemilik)
    private static final int C_GREEN = 0xFF2FBF5F;   // badge hijau "N baru" di bar status (foto pemilik)
    private static final int C_CYAN = 0xFF35E05C;    // aksen cyan (judul/tanggal/petir, foto pemilik)
    private static final int C_CYAN_HI = 0xFF5FF07C; // cyan lebih terang (tombol pasang, foto pemilik)
    private static final int C_BTN_FILL_A = 0xFF2BB44E; // tombol Perbarui: gradien biru TERANG (foto pemilik)
    private static final int C_BTN_FILL_B = 0xFF0D5B2A;
    private static final int C_PILL_FILL = 0xE60C1A10; // pill info/status
    private static final int C_INSTALL_FILL = 0x4D1E8F38; // tombol pasang: biru transparan (foto pemilik)

    // Donasi (permintaan pemilik 2026-12-29): EMAS — beda dari Perbarui hijau
    private static final int C_DONASI_A = 0xFFFFD34D; // gradien FAB Donasi: emas terang
    private static final int C_DONASI_B = 0xFFE8A312; // gradien FAB Donasi: emas gelap

    // banner Password (foto pemilik): kuning neon + hijau WA
    private static final int C_WARN = 0xFFFFE14D;      // kuning neon border/teks
    private static final int C_WARN_CARD = 0xE6101408; // latar kartu gelap kemerah-hijauan
    private static final int C_WA_GREEN = 0xFF19D75E;  // gradien tombol WA
    private static final int C_WA_GREEN_DK = 0xFF0F9E46;

    // Channel WhatsApp resmi APTunnel (senada tombol "Gabung Channel" Beranda)
    private static final String WA_CHANNEL =
            "https://whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d";

    // ==== INDIKATOR PERSENTASE SERVER (permintaan pemilik 2026-12-30) ====
    // 3 indikator di SETIAP kartu config: Kestabilan (hijau), Kecepatan
    // (biru), Status Aktif (hijau terang) — masing-masing progress bar
    // horizontal + angka persentase. Angka BUKAN acak/statis: dihitung dari
    // pengujian koneksi nyata (TCP probe ke server config).
    private static final int C_MET_STAB = 0xFF2EBF5C;    // kestabilan: hijau (tema)
    private static final int C_MET_SPEED = 0xFF3AA6FF;   // kecepatan: biru neon
    private static final int C_MET_ACTIVE = 0xFF5CFF7E;  // status aktif: hijau terang
    private static final int C_MET_OFFLINE = 0xFFFF5A5A; // server tidak bisa dihubungi
    private static final int C_MET_DIM = 0xFF8FAF9A;     // teks "Belum diuji"/"Menguji..."
    private static final int C_MET_TRACK = 0x24FFFFFF;   // rel (track) progress bar

    // jumlah probe TCP per config tiap putaran uji
    private static final int PROBES = 3;
    // timeout satu probe (ms)
    private static final int PROBE_TIMEOUT_MS = 4000;
    // jeda antar probe (ms)
    private static final int PROBE_GAP_MS = 250;
    // hasil uji lebih tua dari ini diuji ulang saat pengecekan berkala
    private static final long RECHECK_MS = 3L * 60L * 1000L;
    // interval pengecekan server berkala selama layar terbuka
    private static final long METRIC_TICK_MS = 90L * 1000L;
    // hasil uji tersimpan lebih tua dari ini dianggap "Belum diuji" lagi
    private static final long METRIC_FRESH_MS = 12L * 3600L * 1000L;

    // file cache hasil uji (internal storage) — autoconfig_metrics_v1.json
    private static final String METRICS_FILE = "autoconfig_metrics_v1.json";

    // state indikator
    private static final int MS_UNTESTED = 0;  // belum pernah diuji
    private static final int MS_TESTING = 1;    // sedang diuji
    private static final int MS_OK = 2;         // teruji, server merespons
    private static final int MS_OFFLINE = 3;    // teruji, server tidak bisa dihubungi

    private final Handler main = new Handler(Looper.getMainLooper());

    private LinearLayout listContainer;
    private TextView statusView;
    private TextView updatedView;
    private ProgressBar progress;
    // tombol Perbarui gaya kartu (ikon segarkan + garis vertikal + judul + subjudul + chevron)
    private LinearLayout refreshCard;
    private TextView refreshTitle;
    // tombol bulat Perbarui melayang (FAB pojok kanan bawah) — pemicu manual
    // pengganti tombol kartu yang disembunyikan (permintaan pemilik 2026-12-29)
    private FrameLayout fabWrap;
    private ObjectAnimator fabSpin;
    // tombol bulat Donasi melayang (di SEBELAH KIRI FAB Perbarui) — buka
    // dialog QRIS donasi server (permintaan pemilik 2026-12-29)
    private FrameLayout donasiWrap;

    private final List<Item> items = new ArrayList<Item>();
    private boolean hasLocal = false;
    // tanggal "updated" dari daftar yang SEDANG ditampilkan — dipakai agar
    // mirror/cache yang lebih lama tidak menimpa daftar yang lebih baru
    private String shownUpdated = "";

    // ==== state indikator persentase server ====
    // hasil uji per config (kunci = name|hashCode(link), sama dengan key(Item))
    private final Map<String, Metrics> metrics = new ConcurrentHashMap<String, Metrics>();
    // tampilan indikator per kartu yang sedang tampil (thread UI saja)
    private final Map<String, CardHud> huds = new HashMap<String, CardHud>();
    // link -> "host:port" hasil ekstraksi ("" = sudah dicoba tapi gagal)
    private final Map<String, String> epCache = new ConcurrentHashMap<String, String>();
    // kunci config yang sedang diantrikan/diuji (anti dobel)
    private final Set<String> inFlight = Collections.synchronizedSet(new HashSet<String>());
    // pool kecil untuk probe PARALEL (4 config sekaligus) — semua kartu
    // langsung "Menguji..." hampir bersamaan begitu layar dibuka dan hasil
    // uji jauh lebih cepat masuk. Dulu antriannya satu-per-satu, jadi kartu
    // selain yang pertama diam di "Belum diuji" belasan detik sampai
    // gilirannya — terkesan indikator baru jalan setelah config di-tap
    // "pasang" (laporan pemilik 2026-12-30).
    private ExecutorService metricsExec;
    private final AtomicInteger metricThreadNo = new AtomicInteger(1);

    // hasil uji satu config — SEMUA angka hasil pengukuran nyata:
    //   active = tingkat keberhasilan probe (ketersediaan server)
    //   stab   = tingkat sukses probe x konsistensi latensi (rendah jitter)
    //   speed  = skor dari rata-rata waktu respons TCP (makin cepat makin tinggi)
    private static final class Metrics {
        volatile int state = MS_UNTESTED;
        volatile int stab;
        volatile int speed;
        volatile int active;
        volatile long testedAt;
        volatile String ep;      // "host:port" yang diuji
        volatile int probes;     // jumlah probe dijalankan
        volatile int ok;        // jumlah probe sukses
    }

    /** Tampilan indikator satu kartu — dipakai thread UI untuk memasang hasil. */
    private final class CardHud {
        TextView cap;                       // keterangan kecil kanan atas blok
        final TextView[] vals = new TextView[3];
        final View[] fills = new View[3];
        final View[] rests = new View[3];

        void apply(Metrics m) {
            if (m == null) { setAll(MS_UNTESTED, 0, 0, 0, 0); return; }
            setAll(m.state, m.stab, m.speed, m.active, m.testedAt);
        }

        private void setAll(int state, int stab, int speed, int active, long testedAt) {
            int[] colors = {C_MET_STAB, C_MET_SPEED, C_MET_ACTIVE};
            if (state == MS_OK) {
                cap.setTextColor(C_MET_DIM);
                cap.setText("diuji " + timeLabel(testedAt));
                int[] v = {stab, speed, active};
                for (int i = 0; i < 3; i++) {
                    vals[i].setTextColor(colors[i]);
                    vals[i].setText(v[i] + "%");
                    setBar(i, v[i]);
                }
            } else if (state == MS_OFFLINE) {
                cap.setTextColor(C_MET_OFFLINE);
                cap.setText("diuji " + timeLabel(testedAt));
                // server tidak bisa dihubungi -> tampilkan status OFFLINE
                vals[0].setTextColor(colors[0]);
                vals[0].setText("0%");
                setBar(0, 0);
                vals[1].setTextColor(colors[1]);
                vals[1].setText("0%");
                setBar(1, 0);
                vals[2].setTextColor(C_MET_OFFLINE);
                vals[2].setText("OFFLINE");
                setBar(2, 0);
            } else if (state == MS_TESTING) {
                if (testedAt <= 0) {
                    // belum punya hasil sama sekali: "Menguji..." — bukan 100%
                    cap.setTextColor(C_MET_DIM);
                    cap.setText("mohon tunggu");
                    for (int i = 0; i < 3; i++) {
                        vals[i].setTextColor(C_MET_DIM);
                        vals[i].setText("Menguji...");
                        setBar(i, 0);
                    }
                } else {
                    // sedang menguji ulang: pertahankan angka lama sambil menunggu
                    cap.setTextColor(C_MET_DIM);
                    cap.setText("Menguji ulang...");
                    int[] v = {stab, speed, active};
                    for (int i = 0; i < 3; i++) {
                        vals[i].setTextColor(colors[i]);
                        vals[i].setText(v[i] + "%");
                        setBar(i, v[i]);
                    }
                }
            } else { // MS_UNTESTED
                cap.setTextColor(C_MET_DIM);
                cap.setText(deviceOnline() ? "\u2014" : "butuh internet");
                for (int i = 0; i < 3; i++) {
                    vals[i].setTextColor(C_MET_DIM);
                    vals[i].setText("Belum diuji");
                    setBar(i, 0);
                }
            }
        }

        /** isi progress bar sesuai persen (0..100). */
        private void setBar(int i, int pct) {
            if (pct < 0) pct = 0;
            if (pct > 100) pct = 100;
            View fill = fills[i];
            View rest = rests[i];
            LinearLayout.LayoutParams flp = (LinearLayout.LayoutParams) fill.getLayoutParams();
            flp.width = 0;
            flp.weight = pct;
            fill.setLayoutParams(flp);
            LinearLayout.LayoutParams rlp = (LinearLayout.LayoutParams) rest.getLayoutParams();
            rlp.width = 0;
            rlp.weight = 100 - pct;
            rest.setLayoutParams(rlp);
            fill.setVisibility(pct > 0 ? View.VISIBLE : View.INVISIBLE);
        }
    }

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
        // Jarak atas header PERSIS SEPERTI BERANDA (permintaan pemilik
        // 2026-12-25: "turunkan lagi agar seperti yang di beranda").
        // appHeader Beranda = paddingTop 8dip di bawah status bar:
        //   - jendela edge-to-edge (Android 15+): tinggi status bar + 8dip
        //   - jendela biasa: inset sudah dihitung dekor (0) -> 8dip polos
        // di kedua mode posisinya sama dengan header Beranda.
        root.setPadding(dp(16), dp(8), dp(16), dp(16));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int sb;
                if (Build.VERSION.SDK_INT >= 30) {
                    sb = insets.getInsets(WindowInsets.Type.statusBars()).top;
                } else {
                    sb = insets.getSystemWindowInsetTop();
                }
                v.setPadding(v.getPaddingLeft(), sb + dp(8),
                        v.getPaddingRight(), v.getPaddingBottom());
                // tombol bulat Perbarui tidak boleh tertutup navbar gestur:
                // jarak bawahnya = tinggi navigation bar + jarak tetap
                int nb;
                if (Build.VERSION.SDK_INT >= 30) {
                    nb = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                } else {
                    nb = insets.getSystemWindowInsetBottom();
                }
                if (fabWrap != null) {
                    FrameLayout.LayoutParams flp =
                            (FrameLayout.LayoutParams) fabWrap.getLayoutParams();
                    flp.bottomMargin = nb + dp(16);
                    fabWrap.setLayoutParams(flp);
                }
                // tombol bulat Donasi ikut navbar gestur, DI ATAS FAB
                // Perbarui: (nb + 16) + tinggi FAB 58 + jarak 12
                if (donasiWrap != null) {
                    FrameLayout.LayoutParams dlp =
                            (FrameLayout.LayoutParams) donasiWrap.getLayoutParams();
                    dlp.bottomMargin = nb + dp(86);
                    donasiWrap.setLayoutParams(dlp);
                }
                return insets;
            }
        });

        // ==== header modern: logo APTunnel | judul 2 warna | perisai ====
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        // logo bulat APTunnel (orbit "A") besar di kiri — foto pemilik
        ImageView logo = iconView("autoconfig_logo", dp(56), dp(56));
        if (logo != null) {
            headerRow.addView(logo, new LinearLayout.LayoutParams(dp(56), dp(56)));
        }

        LinearLayout headCol = new LinearLayout(this);
        headCol.setOrientation(LinearLayout.VERTICAL);
        headCol.setPadding(dp(12), 0, 0, 0);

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

        headerRow.addView(headCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // perisai neon di pojok kanan atas (senada mockup pemilik)
        ImageView shieldIcon = iconView("autoconfig_shield", dp(44), dp(44));
        if (shieldIcon != null) {
            LinearLayout.LayoutParams slp2 =
                    new LinearLayout.LayoutParams(dp(44), dp(44));
            slp2.leftMargin = dp(6);
            headerRow.addView(shieldIcon, slp2);
        }
        root.addView(headerRow);

        // deskripsi 4 baris di bawah header (lebar penuh, menjorok sejajar judul)
        // — teks terang, penutup "tap Perbarui." disorot cyan (mockup pemilik)
        TextView subtitle = new TextView(this);
        String subText = "Daftar config resmi dari Admin APTunnel. Config langsung "
                + "tampil tanpa internet (bawaan/tersimpan). Config baru dari admin "
                + "muncul OTOMATIS saat online \u2014 tanpa perlu tap Perbarui.";
        SpannableString ss = new SpannableString(subText);
        int ps = subText.lastIndexOf("tap Perbarui.");
        if (ps >= 0) {
            ss.setSpan(new ForegroundColorSpan(C_CYAN), ps, subText.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss.setSpan(new StyleSpan(Typeface.BOLD), ps, subText.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        subtitle.setText(ss);
        subtitle.setTextColor(C_BRIGHT);
        subtitle.setTextSize(12f);
        subtitle.setLineSpacing(dp(2), 1f);
        subtitle.setPadding(dp(68), dp(10), 0, dp(12));
        root.addView(subtitle);

        // ==== tombol Perbarui elegan & mencolok: kartu gradien biru TERANG ====
        // ikon segarkan putih besar + garis vertikal + judul + subjudul + chevron
        refreshCard = new LinearLayout(this);
        refreshCard.setOrientation(LinearLayout.HORIZONTAL);
        refreshCard.setGravity(Gravity.CENTER_VERTICAL);
        refreshCard.setClickable(true);
        refreshCard.setFocusable(true);
        GradientDrawable rbg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_BTN_FILL_A, C_BTN_FILL_B});
        rbg.setCornerRadius(dp(24));
        rbg.setStroke(dp(2), 0xFF6FE88C);
        refreshCard.setBackground(rbg);
        refreshCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        // ikon segarkan putih besar langsung di kartu (tanpa lingkaran)
        ImageView ricon = iconView("autoconfig_refresh", dp(40), dp(40));
        if (ricon != null) {
            refreshCard.addView(ricon, new LinearLayout.LayoutParams(dp(40), dp(40)));
        }

        // garis vertikal tipis pemisah ikon & teks (mockup pemilik)
        View vdiv2 = new View(this);
        GradientDrawable divBg2 = new GradientDrawable();
        divBg2.setColor(0x66FFFFFF);
        vdiv2.setBackground(divBg2);
        LinearLayout.LayoutParams dlp2 = new LinearLayout.LayoutParams(dp(1), dp(40));
        dlp2.leftMargin = dp(12);
        dlp2.rightMargin = dp(12);
        refreshCard.addView(vdiv2, dlp2);

        LinearLayout rtxtCol = new LinearLayout(this);
        rtxtCol.setOrientation(LinearLayout.VERTICAL);

        refreshTitle = new TextView(this);
        refreshTitle.setText("Perbarui (cek config baru)");
        refreshTitle.setTextColor(C_TEXT);
        refreshTitle.setTextSize(16f);
        refreshTitle.setTypeface(Typeface.DEFAULT_BOLD);
        rtxtCol.addView(refreshTitle);

        TextView refreshSub = new TextView(this);
        refreshSub.setText("Klik untuk mendapatkan config terbaru");
        refreshSub.setTextColor(0xFFBFFFC9);
        refreshSub.setTextSize(12f);
        rtxtCol.addView(refreshSub);

        refreshCard.addView(rtxtCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // chevron '>' putih penanda tombol bisa ditekan (mockup pemilik)
        TextView chev = new TextView(this);
        chev.setText("\u203A");
        chev.setTextColor(Color.WHITE);
        chev.setTextSize(30f);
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
        rlp.topMargin = dp(12);
        root.addView(refreshCard, rlp);

        // ==== banner "Config ini berisi Password" + tombol Join Channel WA ====
        // (foto pemilik 2026-12-28): kartu bergaris kuning neon di bawah tombol
        // Perbarui — peringatan password + ajakan join channel WhatsApp untuk
        // dapat update password terbaru. Klik di mana saja -> buka channel WA.
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(10);
        root.addView(buildPasswordBanner(), plp);

        updatedView = new TextView(this);
        updatedView.setTextColor(C_BRIGHT);
        updatedView.setTextSize(11f);
        updatedView.setGravity(Gravity.CENTER_VERTICAL);

        // ==== informasi admin RINGKAS dalam satu pill (teks bisa wrap 2 baris) ====
        // ikon orang + "Sumber: ... | Diperbarui admin: <tanggal cyan>"
        LinearLayout infoPill = new LinearLayout(this);
        infoPill.setOrientation(LinearLayout.HORIZONTAL);
        infoPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable ipBg = new GradientDrawable();
        ipBg.setColor(C_PILL_FILL);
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
        ilp.topMargin = dp(12);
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
        spBg.setStroke(dp(1), 0x3D35E05C);
        statusPill.setBackground(spBg);
        statusPill.setPadding(dp(12), dp(7), dp(12), dp(7));
        // ikon bar-chart biru kecil di depan teks status (mockup pemilik)
        ImageView barsIcon = iconView("autoconfig_bars", dp(14), dp(14));
        if (barsIcon != null) {
            // oranye -> biru neon (SRC_IN mengganti warna, bentuk tetap)
            barsIcon.setColorFilter(0xFF6FE88C, PorterDuff.Mode.SRC_IN);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(14), dp(14));
            blp.rightMargin = dp(6);
            statusPill.addView(barsIcon, blp);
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
        // padding bawah lebih besar: sisakan ruang agar kartu config terakhir
        // tidak tertutup tombol bulat Perbarui + Donasi (FAB bertumpuk 128dp)
        // di pojok kanan bawah
        listContainer.setPadding(0, dp(8), 0, dp(140));
        scroll.addView(listContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ==== SEMBUNYIKAN HEADER (permintaan pemilik 2026-12-28): logo +
        // judul "Config Otomatis" + perisai + deskripsi + tombol Perbarui
        // tidak ditampilkan — layar langsung dibuka dengan banner/password +
        // daftar config. Mengambil config baru tetap OTOMATIS saat layar
        // dibuka (autoRefreshMaybe), jadi tanpa tombol Perbarui pun daftar
        // tetap segarkan sendiri saat online. Pemicu manualnya kini TOMBOL
        // BULAT PERBARUI (FAB pojok kanan bawah, dibuat di bawah —
        // permintaan pemilik 2026-12-29 "add tombol bulat perbarui").
        headerRow.setVisibility(View.GONE);
        subtitle.setVisibility(View.GONE);
        refreshCard.setVisibility(View.GONE);

        // ==== TOMBOL BULAT PERBARUI (permintaan pemilik 2026-12-29) ====
        // bulat penuh, gradien neon hijau, ikon segarkan putih, melayang di
        // pojok KANAN BAWAH di atas daftar (FAB) — pengganti tombol kartu
        // Perbarui yang disembunyikan. Tap = ambil daftar terbaru dari server
        // admin (worker -> mirror cadangan berurutan). Saat memuat, ikon
        // berputar dan tombol meredup (setBusy). Jarak bawah mengikuti
        // tinggi navbar gestur (listener insets di atas).
        fabWrap = new FrameLayout(this);
        GradientDrawable fabBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{C_BTN_FILL_A, C_BTN_FILL_B});
        fabBg.setShape(GradientDrawable.OVAL);
        fabBg.setStroke(dp(2), 0xFF6FE88C);
        fabWrap.setBackground(fabBg);
        fabWrap.setClickable(true);
        fabWrap.setFocusable(true);
        fabWrap.setElevation(dp(6));
        ImageView fabIcon = iconView("autoconfig_refresh", dp(26), dp(26));
        if (fabIcon != null) {
            fabWrap.addView(fabIcon, new FrameLayout.LayoutParams(
                    dp(26), dp(26), Gravity.CENTER));
        }
        fabWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchList();
            }
        });
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(
                dp(58), dp(58), Gravity.BOTTOM | Gravity.END);
        fabLp.rightMargin = dp(18);
        fabLp.bottomMargin = dp(18);
        rootF.addView(fabWrap, fabLp);

        // ==== TOMBOL BULAT DONASI (permintaan pemilik 2026-12-29) ====
        // bulat penuh, gradien EMAS, ikon hati putih, melayang DI ATAS
        // tombol Perbarui (FAB) — posisi revisi pemilik 2026-12-30 'di atas
        // nya aja jangan disebelah nyah'. Tap = dialog QRIS donasi server
        // (gambar QRIS merchant gopay RISWAN-CELL, TASIKMALAYA — rebrand.sh
        // memasangnya sebagai donasi_qris.png). Jarak bawah mengikuti
        // tinggi navbar gestur (listener insets di atas).
        donasiWrap = new FrameLayout(this);
        GradientDrawable donasiBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{C_DONASI_A, C_DONASI_B});
        donasiBg.setShape(GradientDrawable.OVAL);
        donasiBg.setStroke(dp(2), 0xFFFFE9A8);
        donasiWrap.setBackground(donasiBg);
        donasiWrap.setClickable(true);
        donasiWrap.setFocusable(true);
        donasiWrap.setElevation(dp(6));
        ImageView donasiIcon = iconView("donasi_heart", dp(24), dp(24));
        if (donasiIcon != null) {
            donasiWrap.addView(donasiIcon, new FrameLayout.LayoutParams(
                    dp(24), dp(24), Gravity.CENTER));
        } else {
            // cadangan tanpa aset: glyph hati unicode — tombol tetap ada
            TextView dh = new TextView(this);
            dh.setText("\u2764");
            dh.setTextColor(Color.WHITE);
            dh.setTextSize(18f);
            dh.setGravity(Gravity.CENTER);
            donasiWrap.addView(dh, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        }
        donasiWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDonasiDialog();
            }
        });
        FrameLayout.LayoutParams donasiLp = new FrameLayout.LayoutParams(
                dp(58), dp(58), Gravity.BOTTOM | Gravity.END);
        donasiLp.rightMargin = dp(18);  // satu kolom dengan FAB Perbarui
        donasiLp.bottomMargin = dp(88); // 18 + 58 + 12: DI ATAS FAB Perbarui
        rootF.addView(donasiWrap, donasiLp);

        // ==== isi layar di atas latar ====
        rootF.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootF, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // UPDATE APLIKASI DI DALAM APLIKASI: kalau CI menerbitkan versi baru,
        // banner "Update Aplikasi Tersedia" muncul otomatis di paling atas
        // layar ini (unduh APK langsung di aplikasi, tanpa browser).
        try {
            AppUpdater.attachBanner(this, root, 0);
        } catch (Throwable ignore) { /* fitur update opsional */ }

        // LANGSUNG TAMPIL: render daftar bawaan/cache tanpa jaringan.
        // Parsing JSON-nya kecil (beberapa KB), aman di UI thread.
        // Cache hasil uji indikator dimuat DULU supaya render kartu bisa
        // langsung memasang angka terakhir (hasil pengukuran nyata).
        loadMetricsCache();
        metricsExec = Executors.newFixedThreadPool(4, new java.util.concurrent.ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "aptunnel-metrics-" + metricThreadNo.getAndIncrement());
                t.setDaemon(true);
                return t;
            }
        });
        showLocalList();

        // OTOMATIS: saat layar dibuka online, segarkan daftar dari server
        // admin (dibatasi maksimal 1x per menit biar tidak spam request).
        autoRefreshMaybe();
    }

    /** Banner "Config ini berisi Password" (foto pemilik 2026-12-28):
     *  kartu gelap bergaris kuning neon + halo glow, gembok emas di atas bar
     *  hazard, judul putih+kuning, ajakan join channel WA (kata "update
     *  password" kuning), tombol hijau "Join Channel" dengan glyph WhatsApp,
     *  aksen garis kuning '//' di atas tombol dan emoji tangan penunjuk. */
    private View buildPasswordBanner() {
        // halo glow kuning di sekeliling kartu (FrameLayout beralas lembut)
        FrameLayout glow = new FrameLayout(this);
        GradientDrawable halo = new GradientDrawable();
        halo.setCornerRadius(dp(24));
        halo.setColor(0x30FFE14D);
        glow.setBackground(halo);
        glow.setClickable(true);
        glow.setFocusable(true);
        int gp = dp(4);
        glow.setPadding(gp, gp, gp, gp);
        glow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWaChannel();
            }
        });

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setColor(C_WARN_CARD);
        bg.setStroke(dp(2), C_WARN);
        card.setBackground(bg);
        card.setPadding(dp(10), dp(10), dp(8), dp(10));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWaChannel();
            }
        });

        // kiri: gembok emas di atas bar hazard kuning-hitam
        ImageView lock = iconView("autoconfig_lockwarn", dp(46), dp(52));
        if (lock != null) {
            card.addView(lock, new LinearLayout.LayoutParams(dp(46), dp(52)));
        }

        // tengah: judul + ajakan join channel
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = dp(9);
        clp.rightMargin = dp(6);

        TextView t1 = new TextView(this);
        String s1 = "Config ini berisi Password";
        SpannableString ss1 = new SpannableString(s1);
        int y1 = s1.lastIndexOf("Password");
        if (y1 >= 0) {
            ss1.setSpan(new ForegroundColorSpan(C_WARN), y1, s1.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t1.setText(ss1);
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(15f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(t1);

        TextView t2 = new TextView(this);
        String s2 = "Pastikan join Channel WhatsApp kami untuk mendapatkan "
                + "update password terbaru!";
        SpannableString ss2 = new SpannableString(s2);
        int y2 = s2.indexOf("update password");
        if (y2 >= 0) {
            ss2.setSpan(new ForegroundColorSpan(C_WARN), y2, y2 + "update password".length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss2.setSpan(new StyleSpan(Typeface.BOLD), y2, y2 + "update password".length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t2.setText(ss2);
        t2.setTextColor(0xFFE8EEF8);
        t2.setTextSize(11f);
        t2.setLineSpacing(dp(1), 1f);
        col.addView(t2);

        card.addView(col, clp);

        // kanan: tombol hijau "Join Channel" (glyph WhatsApp + teks 2 baris)
        LinearLayout join = new LinearLayout(this);
        join.setOrientation(LinearLayout.HORIZONTAL);
        join.setGravity(Gravity.CENTER);
        GradientDrawable jbg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_WA_GREEN, C_WA_GREEN_DK});
        jbg.setCornerRadius(dp(16));
        jbg.setStroke(dp(1), 0xFF5CFF9D);
        join.setBackground(jbg);
        join.setPadding(dp(9), dp(7), dp(9), dp(7));
        join.setClickable(true);
        join.setFocusable(true);
        join.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWaChannel();
            }
        });

        ImageView wa = iconView("autoconfig_wa", dp(20), dp(20));
        if (wa != null) {
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(dp(20), dp(20));
            wlp.rightMargin = dp(5);
            join.addView(wa, wlp);
        }
        TextView jt = new TextView(this);
        jt.setText("Join\nChannel");
        jt.setTextColor(Color.WHITE);
        jt.setTextSize(11f);
        jt.setTypeface(Typeface.DEFAULT_BOLD);
        jt.setGravity(Gravity.CENTER);
        join.addView(jt, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(join, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        glow.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // aksen: dua garis kuning '//' di pojok kanan atas kartu (di atas tombol)
        ImageView spark = iconView("autoconfig_spark", dp(24), dp(16));
        if (spark != null) {
            FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                    dp(24), dp(16), Gravity.TOP | Gravity.END);
            slp.rightMargin = dp(4);
            spark.setLayoutParams(slp);
            glow.addView(spark);
        }
        // emoji tangan penunjuk di pojok kanan bawah (senada foto pemilik)
        TextView hand = new TextView(this);
        hand.setText("\uD83D\uDC46");
        hand.setTextSize(21f);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        hlp.rightMargin = dp(2);
        hlp.bottomMargin = dp(0);
        hand.setLayoutParams(hlp);
        glow.addView(hand);

        return glow;
    }

    /** Buka Channel WhatsApp resmi APTunnel (banner Join Channel). */
    private void openWaChannel() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(WA_CHANNEL)));
        } catch (Throwable t) {
            Toast.makeText(this, "Link channel: " + WA_CHANNEL, Toast.LENGTH_LONG).show();
        }
    }

    /** Dialog DONASI SERVER (permintaan pemilik 2026-12-29): kartu gelap neon
     *  bergaris emas, judul hati+"Donasi Server", gambar QRIS merchant (gopay
     *  RISWAN-CELL, TASIKMALAYA) di kartu putih, hint scan e-wallet/m-banking,
     *  tombol Tutup. Gambar = res/drawable-nodpi/donasi_qris.png (dipasang
     *  rebrand.sh) — kalau gambar tidak ada, dialog tetap jalan dgn info NMID. */
    private void openDonasiDialog() {
        try {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_PANEL);
            bg.setCornerRadius(dp(22));
            bg.setStroke(dp(2), C_DONASI_A);
            panel.setBackground(bg);
            int pad = dp(18);
            panel.setPadding(pad, pad, pad, pad);

            // judul: hati merah + "Donasi Server" emas (glow lembut)
            TextView title = new TextView(this);
            SpannableString ts = new SpannableString("\u2764 Donasi Server");
            ts.setSpan(new ForegroundColorSpan(0xFFFF5A6E), 0, 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ts.setSpan(new ForegroundColorSpan(C_DONASI_A), 1, ts.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            title.setText(ts);
            title.setTextSize(18f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setShadowLayer(14f, 0f, 0f, C_DONASI_A);
            title.setGravity(Gravity.CENTER);
            panel.addView(title);

            TextView body = new TextView(this);
            body.setText("Dukungan Anda membantu biaya server & pembaruan "
                    + "config. Scan QRIS di bawah dengan aplikasi e-wallet "
                    + "atau m-banking mana saja (Gopay, DANA, OVO, "
                    + "ShopeePay, dll).");
            body.setTextColor(C_DIM);
            body.setTextSize(13f);
            body.setGravity(Gravity.CENTER);
            body.setPadding(0, dp(10), 0, dp(10));
            panel.addView(body);

            // gambar QRIS di dalam kartu PUTIH (QRIS wajib latar terang agar
            // mudah discan); FIT_CENTER dgn rasio gambar asli 1200x1700
            ImageView qr = iconView("donasi_qris", dp(210), dp(298));
            if (qr != null) {
                FrameLayout qrCard = new FrameLayout(this);
                GradientDrawable qbg = new GradientDrawable();
                qbg.setColor(0xFFFFFFFF);
                qbg.setCornerRadius(dp(14));
                qrCard.setBackground(qbg);
                qrCard.setPadding(dp(10), dp(10), dp(10), dp(10));
                qrCard.addView(qr, new FrameLayout.LayoutParams(
                        dp(210), dp(298), Gravity.CENTER));
                LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                qlp.gravity = Gravity.CENTER;
                panel.addView(qrCard, qlp);
            } else {
                TextView noq = new TextView(this);
                noq.setText("Gambar QRIS tidak tersedia di build ini.\n\n"
                        + "QRIS merchant: RISWAN-CELL, TASIKMALAYA\n"
                        + "NMID: ID1022235316125");
                noq.setTextColor(C_TEXT);
                noq.setTextSize(13f);
                noq.setGravity(Gravity.CENTER);
                noq.setPadding(0, dp(6), 0, dp(6));
                panel.addView(noq, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            Button close = new Button(this);
            close.setText("Tutup");
            close.setTextColor(Color.WHITE);
            close.setTextSize(13f);
            close.setTypeface(Typeface.DEFAULT_BOLD);
            close.setAllCaps(false);
            close.setBackgroundTintList(null);
            GradientDrawable cbg = new GradientDrawable();
            cbg.setCornerRadius(dp(20));
            cbg.setColor(C_INSTALL_FILL);
            cbg.setStroke(dp(1), 0x9935E05C);
            close.setBackground(cbg);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            clp.topMargin = dp(14);
            panel.addView(close, clp);

            final AlertDialog dlg = new AlertDialog.Builder(this).create();
            Window w = dlg.getWindow();
            if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            // dibungkus ScrollView: di layar pendek dialog tetap bisa discroll
            ScrollView sc = new ScrollView(this);
            sc.addView(panel, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            dlg.setView(sc);
            dlg.setCanceledOnTouchOutside(true);
            dlg.show();
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });
        } catch (Throwable t) {
            Toast.makeText(this, "QRIS Donasi: RISWAN-CELL, TASIKMALAYA "
                    + "(NMID ID1022235316125)", Toast.LENGTH_LONG).show();
        }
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

    /** Teks info admin RINGKAS dalam pill: "Sumber: <asal daftar>   |   Diperbarui
     *  admin: [kalender] <tanggal>" — tanggal cyan + bold, ikon kalender kecil
     *  di depannya (mockup pemilik). */
    private CharSequence updatedText(String sourceLabel, String updated) {
        if (TextUtils.isEmpty(updated)) {
            return "Sumber: " + sourceLabel;
        }
        String head = "Sumber: " + sourceLabel + "   |   Diperbarui admin: ";
        // satu spasi di depan tanggal digantikan ikon kalender (ImageSpan)
        String base = head + " " + updated;
        SpannableString ss = new SpannableString(base);
        int s = head.length();
        Bitmap cal = scaledIconBitmap("autoconfig_calendar", dp(14));
        if (cal != null) {
            ss.setSpan(new ImageSpan(this, cal, ImageSpan.ALIGN_BASELINE),
                    s, s + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        ss.setSpan(new ForegroundColorSpan(C_CYAN), s, base.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ss.setSpan(new StyleSpan(Typeface.BOLD), s, base.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    /** Bitmap drawable dgn nama, diskalakan ke ukuran dip — null kalau tidak ada. */
    private Bitmap scaledIconBitmap(String name, int sizePx) {
        try {
            int r = rid(name);
            if (r == 0) return null;
            Bitmap src = BitmapFactory.decodeResource(getResources(), r);
            if (src == null) return null;
            if (src.getWidth() == sizePx && src.getHeight() == sizePx) return src;
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true);
        } catch (Throwable t) {
            return null;
        }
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
        // pengecekan server berkala untuk indikator persentase: diuji ulang
        // config yang hasilnya sudah tua (>3 menit) tiap 1,5 menit selama
        // layar terbuka (permintaan: "pengecekan server secara berkala")
        main.postDelayed(metricTick, METRIC_TICK_MS);
        // uji ulang LANGSUNG (tanpa menunggu tick 90 detik) config yang
        // belum pernah diuji / hasilnya sudah tua begitu layar aktif kembali
        // — habis memasang config, balik dari aplikasi lain, atau saat
        // jaringan baru menyala. Yang masih segar/sedang diuji dilewati
        // otomatis, jadi pemanggilan ini murah.
        kickServerTests();
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(autoTick);
        main.removeCallbacks(metricTick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (metricsExec != null) {
            metricsExec.shutdownNow();
            metricsExec = null;
        }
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
                StringBuilder err = new StringBuilder();
                String body = null;
                int mirror = 0;
                final long at = System.currentTimeMillis();
                for (int i = 0; i < SOURCES.length; i++) {
                    final int idx = i;
                    // progres per sumber tampil di bar status — kalau operator
                    // memblokir salah satu jalur, kelihatan sumber mana yang
                    // macet (diagnosa "WiFi bisa, data kuota tidak")
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (progress.getVisibility() != View.VISIBLE) return;
                            statusView.setText("Mengambil daftar config dari admin... (sumber "
                                    + (idx + 1) + "/" + SOURCES.length + ": " + SOURCES[idx][2] + ")");
                        }
                    });
                    try {
                        String raw = httpGet(SOURCES[i][0] + at);
                        validate(raw); // tolak respons sampah/HTML (HTTP 200 pun)
                        body = raw;
                        mirror = i + 1;
                        break;
                    } catch (Throwable t) {
                        if (err.length() > 0) err.append("; ");
                        err.append(SOURCES[i][2]).append("=").append(errOf(t));
                    }
                }
                final String fBody = body;
                final String fErr = err.length() == 0 ? null : err.toString();
                final int fMirror = mirror;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        setBusy(false);
                        if (fErr != null && fBody == null) {
                            statusView.setTextColor(C_DIM);
                            if (fErr.startsWith("worker=HTTP 404") && !fErr.contains("; ")) {
                                statusView.setText("Server admin belum berisi config (worker belum aktif). Admin kirim config lewat Bot Telegram dulu, lalu buka lagi layar ini.");
                            } else if (hasLocal) {
                                // warna amber: semua sumber gagal — daftar tersimpan
                                // tetap tampil; detail per sumber memudahkan diagnosa
                                // (mis. WiFi berhasil, data kuota diblokir operator)
                                statusView.setTextColor(0xFFFFC46B);
                                statusView.setText("Tidak bisa menghubungi server admin \u2014 config tersimpan tetap tampil di bawah. Coba WiFi / buka lagi layar ini nanti / matikan VPN sementara. Detail: " + fErr);
                            } else {
                                statusView.setText("Gagal mengambil daftar (" + SOURCES.length
                                        + " sumber dicoba: " + fErr + "). Cek koneksi internet; jika VPN/tunnel "
                                        + "sedang aktif coba matikan sementara lalu buka lagi layar ini.");
                            }
                            return;
                        }
                        try {
                            if (compareUpdated(updatedOf(fBody), shownUpdated) >= 0) {
                                saveCache(fBody);
                                hasLocal = true;
                                // label sumber SELALU "Admin APTunnel (Bot)" —
                                // jalur yang dipakai (worker/mirror github.io/
                                // github-raw/jsdelivr) TIDAK ditampilkan di UI
                                // (permintaan pemilik 2026-12-29: 'sembunyikan
                                // via github.io nya')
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
    /** Ringkas penyebab gagal satu sumber (untuk teks diagnosa di bar status). */
    private static String errOf(Throwable t) {
        if (t instanceof java.net.SocketTimeoutException) return "timeout";
        if (t instanceof java.net.UnknownHostException) return "DNS";
        String m = t.getMessage();
        if (m == null || m.length() == 0) return t.getClass().getSimpleName();
        return m.length() > 70 ? m.substring(0, 70) + "..." : m;
    }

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
        c.setConnectTimeout(6000);
        c.setReadTimeout(8000);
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
        // kartu dibangun ulang -> pemetaan tampilan indikator ikut di-reset
        huds.clear();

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
                statusView.setTextColor(0xFFE9F1FF);
                statusView.setText(totalText(items.size(), fresh));
            } else {
                statusView.setTextColor(C_DIM);
                statusView.setText("Total: " + items.size()
                        + " config. Semua sudah pernah dipasang. Tap untuk memasang ulang.");
            }
            // footer tagline di bawah kartu terakhir (mockup pemilik)
            listContainer.addView(buildFooter(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // uji server SEMUA config secara otomatis (antri berurutan) —
        // config yang hasilnya masih segar tidak diuji ulang
        kickServerTests();
    }

    /** Teks status "Total: N config ( [badge hijau X baru] ). Tap untuk memasang
     *  (butuh internet)." — badge hijau digambar sebagai bitmap inline
     *  (ImageSpan) persis seperti mockup pemilik. */
    private CharSequence totalText(int total, int fresh) {
        String pre = "Total: " + total + " config ( ";
        String suf = " ). Tap untuk memasang (butuh internet).";
        SpannableString ss = new SpannableString(pre + " " + suf);
        ImageSpan badge = new ImageSpan(this, makeBadge(fresh + " baru \uD83D\uDD25"),
                ImageSpan.ALIGN_BASELINE);
        ss.setSpan(badge, pre.length(), pre.length() + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    /** Badge hijau kecil "N baru" (mockup pemilik) — bitmap bulat panjang. */
    private Bitmap makeBadge(String label) {
        float ts = 10f * getResources().getDisplayMetrics().scaledDensity;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(ts);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        float tw = p.measureText(label);
        int h = Math.max(dp(16), (int) (ts * 1.8f));
        int w = (int) (tw + h * 0.85f);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(C_GREEN);
        cv.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, bg);
        p.setColor(Color.WHITE);
        float ty = h / 2f - (p.ascent() + p.descent()) / 2f;
        cv.drawText(label, h * 0.42f, ty, p);
        return bm;
    }

    /** Kartu config RAPI & PADAT (mockup pemilik): kolom kiri logo + petir,
     *  kolom kanan: ikon bar-chart oranye + nama + badge BARU\uD83D\uDD25, baris
     *  tanggal/note (kalender + perisai hijau), lalu tombol pemasangan pill
     *  neon cyan dengan panah putih. */
    private View buildRow(final Item it, boolean isNew, int dupCount) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(C_PANEL);
        panel.setCornerRadius(dp(20));
        // garis tepi neon — senada tema layar utama
        panel.setStroke(dp(1), C_PANEL_STROKE);
        row.setBackground(panel);
        row.setClickable(true);
        row.setFocusable(true);

        // ==== kolom kiri: logo bulat A + petir cyan di bawahnya (mockup) ====
        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        ImageView logo = iconView("autoconfig_logo", dp(54), dp(54));
        if (logo != null) {
            leftCol.addView(logo, new LinearLayout.LayoutParams(dp(54), dp(54)));
        }
        ImageView bolt = iconView("autoconfig_bolt", dp(30), dp(30));
        if (bolt != null) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(30), dp(30));
            blp.topMargin = dp(16);
            blp.gravity = Gravity.CENTER_HORIZONTAL;
            leftCol.addView(bolt, blp);
        }
        row.addView(leftCol, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ==== kolom kanan ====
        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setPadding(dp(12), 0, 0, 0);

        // baris nama: ikon bar-chart oranye + nama + badge BARU🔥
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView bars = iconView("autoconfig_bars", dp(20), dp(20));
        if (bars != null) {
            LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(dp(20), dp(20));
            blp2.rightMargin = dp(8);
            head.addView(bars, blp2);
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
        name.setLineSpacing(dp(1), 1f);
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
            b.setStroke(dp(1), 0x55BFFFC9);
            badge.setBackground(b);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.leftMargin = dp(8);
            head.addView(badge, bp);
        }
        rightCol.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (dupCount > 1) {
            TextView dup = new TextView(this);
            dup.setText("Link sama persis dengan config lain (" + dupCount
                    + "x) \u2014 dipasang hanya jadi 1 config. Ganti link salah satunya.");
            dup.setTextColor(0xFFFFB74D);
            dup.setTextSize(11f);
            dup.setPadding(0, dp(5), 0, 0);
            rightCol.addView(dup, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // baris meta: [kalender] tanggal (cyan bold) | [perisai hijau] note
        boolean hasDate = !TextUtils.isEmpty(it.date);
        boolean hasNote = !TextUtils.isEmpty(it.note);
        if (hasDate || hasNote) {
            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.HORIZONTAL);
            meta.setGravity(Gravity.CENTER_VERTICAL);
            meta.setPadding(0, dp(7), 0, 0);
            if (hasDate) {
                ImageView cal = iconView("autoconfig_calendar", dp(15), dp(15));
                if (cal != null) {
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(15), dp(15));
                    clp.rightMargin = dp(6);
                    meta.addView(cal, clp);
                }
                TextView date = new TextView(this);
                date.setText(it.date);
                date.setTextColor(C_CYAN);
                date.setTextSize(12f);
                date.setTypeface(Typeface.DEFAULT_BOLD);
                meta.addView(date, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (hasDate && hasNote) {
                View sep = new View(this);
                GradientDrawable sepBg = new GradientDrawable();
                sepBg.setColor(0x55FFFFFF);
                sep.setBackground(sepBg);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(1), dp(14));
                slp.leftMargin = dp(10);
                slp.rightMargin = dp(10);
                meta.addView(sep, slp);
            }
            if (hasNote) {
                ImageView sc = iconView("autoconfig_shieldcheck", dp(15), dp(15));
                if (sc != null) {
                    LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(dp(15), dp(15));
                    slp2.rightMargin = dp(6);
                    meta.addView(sc, slp2);
                }
                TextView note = new TextView(this);
                note.setText(it.note);
                note.setTextColor(0xFFC8F0D4);
                note.setTextSize(12f);
                note.setMaxLines(2);
                note.setEllipsize(TextUtils.TruncateAt.END);
                meta.addView(note, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            rightCol.addView(meta, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // ==== indikator persentase server (permintaan pemilik 2026-12-30) ====
        // 3 progress bar kecil (kestabilan/kecepatan/status aktif) di dalam
        // kartu — angka hasil pengujian koneksi nyata, bukan angka acak.
        // Tidak menutupi/mengubah fungsi kartu & tombol pemasangan.
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(9);
        rightCol.addView(buildMetricsBlock(it), mlp);

        // ==== tombol pemasangan config: pill neon cyan + panah putih (mockup) ====
        boolean noLink = TextUtils.isEmpty(it.link);
        LinearLayout install = new LinearLayout(this);
        install.setOrientation(LinearLayout.HORIZONTAL);
        install.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(C_INSTALL_FILL);
        ibg.setCornerRadius(dp(22));
        ibg.setStroke(dp(1), noLink ? 0x3393C9A4 : 0x9935E05C);
        install.setBackground(ibg);
        install.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(10);
        install.setClickable(true);
        install.setFocusable(true);

        TextView open = new TextView(this);
        open.setText(noLink
                ? "Link config kosong \u2014 hubungi admin"
                : "\uD83D\uDE80 Tap untuk memasang config ini");
        open.setTextColor(noLink ? C_DIM : C_CYAN_HI);
        open.setTextSize(13f);
        open.setTypeface(noLink ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD);
        install.addView(open, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!noLink) {
            // panah dalam lingkaran putih di ujung kanan tombol (mockup pemilik)
            FrameLayout arrow = new FrameLayout(this);
            GradientDrawable abg = new GradientDrawable();
            abg.setShape(GradientDrawable.OVAL);
            abg.setColor(0x2235E05C);
            abg.setStroke(dp(1), 0xDDFFFFFF);
            arrow.setBackground(abg);
            TextView at = new TextView(this);
            at.setText("\u2192");
            at.setTextColor(Color.WHITE);
            at.setTextSize(12f);
            at.setGravity(Gravity.CENTER);
            arrow.addView(at, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(24), dp(24));
            alp.leftMargin = dp(6);
            install.addView(arrow, alp);

            install.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openConfig(it);
                }
            });
        }
        rightCol.addView(install, ilp);

        row.addView(rightCol, new LinearLayout.LayoutParams(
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

    // ---------- indikator persentase server (permintaan pemilik 2026-12-30) ----------

    /** Pengecekan server berkala selama layar terbuka: tiap 1,5 menit uji
     *  ulang config yang hasilnya sudah tua (lebih dari 3 menit). */
    private final Runnable metricTick = new Runnable() {
        @Override
        public void run() {
            kickServerTests();
            main.postDelayed(this, METRIC_TICK_MS);
        }
    };

    /** Blok 3 indikator di dalam kartu: judul mini + keterangan waktu uji,
     *  lalu Kestabilan (hijau), Kecepatan (biru), Status Aktif (hijau
     *  terang) — masing-masing label + angka persen + progress bar
     *  horizontal. Kompact (10sp/4dp) supaya kartu tidak jadi besar. */
    private View buildMetricsBlock(final Item it) {
        final String k = key(it);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        CardHud hud = new CardHud();

        // baris judul mini: "STATUS SERVER" (kiri) + keterangan waktu uji (kanan)
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("STATUS SERVER");
        title.setTextColor(C_MET_DIM);
        title.setTextSize(9f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.14f);
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cap = new TextView(this);
        cap.setTextColor(C_MET_DIM);
        cap.setTextSize(9f);
        head.addView(cap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(head);
        hud.cap = cap;

        String[] labels = {
                "\uD83D\uDFE2 Kestabilan",   // hijau
                "\uD83D\uDE80 Kecepatan",    // biru
                "\u26A1 Status Aktif",       // hijau terang
        };
        int[] colors = {C_MET_STAB, C_MET_SPEED, C_MET_ACTIVE};
        int[][] grads = {
                {0xFF3ED96A, 0xFF1F9C44},
                {0xFF58B7FF, 0xFF1670E0},
                {0xFF8CFFAB, 0xFF2BCB52},
        };
        for (int i = 0; i < 3; i++) {
            // baris label + angka persen
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView lab = new TextView(this);
            lab.setText(labels[i]);
            lab.setTextColor(colors[i]);
            lab.setTextSize(10f);
            lab.setTypeface(Typeface.DEFAULT_BOLD);
            line.addView(lab, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView val = new TextView(this);
            val.setText("Belum diuji");
            val.setTextColor(C_MET_DIM);
            val.setTextSize(10f);
            val.setTypeface(Typeface.DEFAULT_BOLD);
            line.addView(val, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(4);
            wrap.addView(line, llp);
            hud.vals[i] = val;

            // progress bar horizontal: rel gelap + isi gradien sebesar persen
            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            GradientDrawable track = new GradientDrawable();
            track.setColor(C_MET_TRACK);
            track.setCornerRadius(dp(3));
            bar.setBackground(track);
            View fill = new View(this);
            GradientDrawable fbg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT, grads[i]);
            fbg.setCornerRadius(dp(3));
            fill.setBackground(fbg);
            fill.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 0f));
            fill.setVisibility(View.INVISIBLE);
            View rest = new View(this);
            rest.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            bar.addView(fill);
            bar.addView(rest);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
            blp.topMargin = dp(2);
            wrap.addView(bar, blp);
            hud.fills[i] = fill;
            hud.rests[i] = rest;
        }

        huds.put(k, hud);
        Metrics m = metrics.get(k);
        if (m != null) hud.apply(m);
        return wrap;
    }

    /** Masukkan SEMUA config ke antrian uji server (otomatis untuk semua,
     *  bukan satu-satu). Config yang sedang diuji atau hasilnya masih segar
     *  tidak diuji ulang. Kalau HP sedang offline, uji ditunda supaya semua
     *  server tidak salah ditandai OFFLINE. */
    private void kickServerTests() {
        if (metricsExec == null) return;
        if (!deviceOnline()) return;
        long now = System.currentTimeMillis();
        for (int i = 0; i < items.size(); i++) {
            final Item it = items.get(i);
            final String k = key(it);
            Metrics m = metrics.get(k);
            if (m != null && m.state == MS_TESTING) continue;
            if (m != null && m.state != MS_UNTESTED && now - m.testedAt < RECHECK_MS) continue;
            // link yang sudah terbukti tak-bisa-diekstrak tidak dicoba lagi
            String known = epCache.get(it.link);
            if (known != null && known.length() == 0) continue;
            enqueueTest(it, k);
        }
    }

    /** Antri satu config ke pool tester. Kartu LANGSUNG diberi tanda
     *  "Menguji..." SEKARANG — bukan menunggu giliran eksekusi — supaya
     *  semua kartu terlihat hidup serempak begitu layar dibuka (dulu kartu
     *  ke-2 dst. diam di "Belum diuji" belasan detik sampai gilirannya
     *  tiba, terkesan indikator baru jalan setelah config di-tap pasang). */
    private void enqueueTest(final Item it, final String k) {
        if (metricsExec == null) return;
        if (!inFlight.add(k)) return;
        // kondisi sebelum uji — dipulihkan bila uji batal/gagal dini
        final Metrics prev = metrics.get(k);
        Metrics t = new Metrics();
        t.state = MS_TESTING;
        if (prev != null) {
            t.stab = prev.stab;
            t.speed = prev.speed;
            t.active = prev.active;
            t.testedAt = prev.testedAt;
            t.ep = prev.ep;
            t.probes = prev.probes;
            t.ok = prev.ok;
        }
        metrics.put(k, t);
        postHud(k);
        try {
            metricsExec.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        runTest(it, k, prev);
                    } catch (Throwable t2) {
                        // jaga-jaga: jangan biarkan kartu nyangkut di "Menguji..."
                        Metrics cur = metrics.get(k);
                        if (cur != null && cur.state == MS_TESTING) {
                            metrics.put(k, prev != null ? prev : new Metrics());
                            postHud(k);
                        }
                    } finally {
                        inFlight.remove(k);
                    }
                }
            });
        } catch (Throwable rej) {
            // pool sudah dimatikan (layar ditutup) — pulihkan kondisi lama
            inFlight.remove(k);
            metrics.put(k, prev != null ? prev : new Metrics());
            postHud(k);
        }
    }

    /** Uji ulang SEKARANG config yang BARU SAJA dipasang (tap tombol
     *  "Tap untuk memasang config ini") — pemilik 2026-12-30: indikator
     *  config yang dipasang harus langsung jalan saat itu juga, hasilnya
     *  sudah siap saat pengguna kembali ke layar ini. */
    private void retestNow(Item it) {
        if (it == null || metricsExec == null) return;
        if (!deviceOnline()) return; // jangan tandai OFFLINE saat HP offline
        final String k = key(it);
        Metrics m = metrics.get(k);
        if (m != null && m.state == MS_TESTING) return; // sedang berjalan
        enqueueTest(it, k);
    }

    /** UJI SERVER SATU CONFIG (di thread pool background) — sumber angka
     *  semua indikator. Tiga probe TCP ke host:port server config:
     *    - Status Aktif  = tingkat keberhasilan probe (ketersediaan).
     *      0/3 sukses -> OFFLINE.
     *    - Kestabilan   = tingkat sukses x konsistensi latensi antar probe
     *      (jitter kecil = stabil).
     *    - Kecepatan    = skor dari rata-rata waktu respons TCP
     *      (100% pada <=60 ms, turun linear sampai lantai 5% di ~860 ms).
     *  Tidak ada angka acak/statis — semuanya hasil pengukuran.
     *  Tanda "Menguji..." sudah dipasang saat masuk antrian (enqueueTest);
     *  `prev` = kondisi sebelum uji, dipulihkan bila uji batal/gagal dini. */
    private void runTest(final Item it, final String k, final Metrics prev) {
        String ep = endpointFor(it.link);
        if (ep == null) {
            // server tidak terbaca dari link -> kembali ke "Belum diuji"
            metrics.put(k, prev != null ? prev : new Metrics());
            postHud(k);
            return;
        }
        int at = ep.lastIndexOf(':');
        if (at <= 0 || at == ep.length() - 1) {
            metrics.put(k, prev != null ? prev : new Metrics());
            postHud(k);
            return;
        }
        String host = ep.substring(0, at);
        int port;
        try {
            port = Integer.parseInt(ep.substring(at + 1));
        } catch (Throwable t) {
            metrics.put(k, prev != null ? prev : new Metrics());
            postHud(k);
            return;
        }

        // ---- 3 probe TCP ----
        long[] lat = new long[PROBES];
        int ok = 0;
        for (int i = 0; i < PROBES; i++) {
            if (Thread.interrupted()) { // layar ditutup: batalkan, jangan ubah hasil
                metrics.put(k, prev != null ? prev : new Metrics());
                postHud(k);
                return;
            }
            long ms = -1L;
            try {
                long t0 = SystemClock.elapsedRealtime();
                Socket sock = new Socket();
                try {
                    sock.connect(new InetSocketAddress(host, port), PROBE_TIMEOUT_MS);
                    ms = SystemClock.elapsedRealtime() - t0;
                } finally {
                    try { sock.close(); } catch (Throwable ignore) { }
                }
            } catch (Throwable ignore) { }
            if (ms >= 0) {
                lat[ok] = ms;
                ok++;
            }
            if (i < PROBES - 1) {
                try {
                    Thread.sleep(PROBE_GAP_MS);
                } catch (InterruptedException e) {
                    metrics.put(k, prev != null ? prev : new Metrics());
                    postHud(k);
                    return;
                }
            }
        }

        // ---- hitung angka dari hasil pengukuran ----
        Metrics r = new Metrics();
        r.ep = ep;
        r.probes = PROBES;
        r.ok = ok;
        r.testedAt = System.currentTimeMillis();
        if (ok <= 0) {
            r.state = MS_OFFLINE;   // server tidak bisa dihubungi
            r.active = 0;
            r.stab = 0;
            r.speed = 0;
        } else {
            r.state = MS_OK;
            r.active = (int) Math.round(100.0 * ok / PROBES);
            double sum = 0;
            for (int i = 0; i < ok; i++) sum += (double) lat[i];
            double avg = sum / ok;
            // kecepatan: makin cepat respons server makin tinggi persennya
            int spd = (int) Math.round(100.0 - (avg - 60.0) / 8.0);
            if (spd > 100) spd = 100;
            if (spd < 5) spd = 5;
            r.speed = spd;
            // kestabilan: sukses probe x konsistensi latensi (jitter)
            double success = (double) ok / PROBES;
            double consist;
            if (ok >= 2) {
                double sq = 0;
                for (int i = 0; i < ok; i++) {
                    double d = (double) lat[i] - avg;
                    sq += d * d;
                }
                double sd = Math.sqrt(sq / ok);
                double jitter = avg > 0 ? sd / avg : 1.0;
                consist = 1.0 - Math.min(1.0, jitter);
            } else {
                consist = 0.35; // baru 1 probe sukses — konsistensi belum terukur
            }
            int stb = (int) Math.round(100.0 * success * consist);
            if (stb > 99) stb = 99;
            if (stb < 1) stb = 1;
            r.stab = stb;
        }
        metrics.put(k, r);
        saveMetricsCache();
        postHud(k);
    }

    /** Pasang hasil uji ke tampilan kartu (thread UI). */
    private void postHud(final String k) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                CardHud h = huds.get(k);
                if (h == null) return;
                h.apply(metrics.get(k));
            }
        });
    }

    /** Apakah perangkat punya jaringan aktif — supaya server tidak salah
     *  ditandai OFFLINE hanya karena HP offline/mode pesawat. */
    private boolean deviceOnline() {
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true; // tidak bisa dicek: anggap online
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return true;
        }
    }

    /** "host:port" server dari link config. Link aptunnel:// dibongkar
     *  lewat decoder resmi aplikasi; link skema mentah (vless/vmess/trojan/
     *  ss/ssh) diparse langsung. Null kalau tidak bisa (tampil "Belum diuji").
     *  Hasil di-cache per link. */
    private String endpointFor(String link) {
        if (link == null || link.length() == 0) return null;
        String cached = epCache.get(link);
        if (cached != null) return cached.length() == 0 ? null : cached;
        String ep = null;
        try {
            String s = link.trim();
            String low = s.toLowerCase(Locale.ROOT);
            if (low.startsWith("aptunnel://") || low.startsWith("1ftunnel://")) {
                ep = endpointViaAppDecoder(s);
            } else if (low.indexOf("://") >= 0) {
                ep = endpointFromRawUri(s);
            }
        } catch (Throwable t) {
            ep = null;
        }
        epCache.put(link, ep == null ? "" : ep);
        return ep;
    }

    // refleksi ke decoder link bawaan aplikasi (x3.k/x3.h di APK dasar).
    // Nama kelas internal bisa berubah antar versi aplikasi dasar — semua
    // kegagalan refleksi ditangani: indikator cukup menampilkan "Belum
    // diuji", tidak ada fitur lain yang terganggu.
    private static boolean sDecoderTried = false;
    private static Constructor<?> sDecoderCtor = null;
    private static Method sDecoderA = null;
    private Object decoder = null;

    private void initDecoder() throws Exception {
        ClassLoader cl = getClassLoader();
        if (!sDecoderTried) {
            sDecoderTried = true;
            Class<?> kClass = Class.forName("x3.k", false, cl);
            Class<?> hClass = Class.forName("x3.h", false, cl);
            Constructor<?> hc = hClass.getDeclaredConstructor(kClass);
            hc.setAccessible(true);
            Method ma = hClass.getDeclaredMethod("a", String.class, char[].class);
            ma.setAccessible(true);
            sDecoderCtor = hc;
            sDecoderA = ma;
        }
        if (sDecoderCtor == null || sDecoderA == null) {
            throw new IllegalStateException("decoder tidak tersedia");
        }
        Class<?> kClass = Class.forName("x3.k", false, cl);
        Constructor<?> kc = kClass.getDeclaredConstructor(Context.class);
        kc.setAccessible(true);
        Object kObj = kc.newInstance(getApplicationContext());
        decoder = sDecoderCtor.newInstance(kObj);
    }

    /** Bongkar link aptunnel://c/... menjadi "host:port" lewat decoder
     *  bawaan aplikasi (TunnelConfig.endpoint()). */
    private String endpointViaAppDecoder(String link) throws Exception {
        synchronized (this) {
            if (decoder == null) {
                initDecoder();
            }
        }
        if (decoder == null || sDecoderA == null) return null;
        Object cfg = sDecoderA.invoke(decoder, link, new char[0]);
        if (cfg == null) return null;
        Method ep;
        try {
            ep = cfg.getClass().getMethod("endpoint");
        } catch (Throwable t) {
            ep = cfg.getClass().getDeclaredMethod("endpoint");
            ep.setAccessible(true);
        }
        Object r = ep.invoke(cfg);
        if (r == null) return null;
        String s = String.valueOf(r).trim();
        return s.length() == 0 ? null : s;
    }

    /** "host:port" dari link skema mentah: vless://, vmess://, trojan://,
     *  ss://, ssh:// dsb. — tanpa perlu decoder aplikasi. */
    private static String endpointFromRawUri(String link) {
        int p = link.indexOf("://");
        if (p < 0) return null;
        String scheme = link.substring(0, p).trim().toLowerCase(Locale.ROOT);
        String body = link.substring(p + 3);
        int hash = body.indexOf('#');
        if (hash >= 0) body = body.substring(0, hash);
        int q = body.indexOf('?');
        if (q >= 0) body = body.substring(0, q);

        if ("vmess".equals(scheme)) {
            // vmess://BASE64(JSON) — alamat server di field "add" dan "port"
            String json = b64DecodeText(body);
            if (json != null) {
                try {
                    JSONObject o = new JSONObject(json);
                    String host = o.optString("add", "").trim();
                    int port = o.optInt("port", 0);
                    if (host.length() > 0 && port >= 1 && port <= 65535) {
                        return host + ":" + port;
                    }
                } catch (Throwable ignore) { }
            }
            return null;
        }
        if ("ss".equals(scheme)) {
            // ss://BASE64(metode:pass)@host:port ATAU ss://BASE64(metode:pass@host:port)
            int at = body.lastIndexOf('@');
            if (at >= 0) {
                String hp = hostPortOf(body.substring(at + 1));
                if (hp != null) return hp;
            }
            String dec = b64DecodeText(body);
            if (dec != null) {
                String hp = hostPortOf(dec);
                if (hp != null) return hp;
                int at2 = dec.lastIndexOf('@');
                if (at2 >= 0) {
                    hp = hostPortOf(dec.substring(at2 + 1));
                    if (hp != null) return hp;
                }
            }
            return null;
        }
        // vless://uuid@host:port, trojan://pass@host:port,
        // ssh://user:pass@server:22@target:443, dsb. — server yang dihubungkan
        // aplikasi adalah segmen host:port PERTAMA setelah kredensial
        String[] segs = body.split("@");
        if (segs.length == 1) return hostPortOf(segs[0]);
        for (int i = 1; i < segs.length; i++) {
            String hp = hostPortOf(segs[i]);
            if (hp != null) return hp;
        }
        return null;
    }

    /** "host:port" dari kandidat teks — null kalau bukan bentuk host:port valid. */
    private static String hostPortOf(String s) {
        if (s == null) return null;
        s = s.trim();
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        if (s.length() == 0) return null;
        int colon = s.lastIndexOf(':');
        if (colon <= 0 || colon == s.length() - 1) return null;
        String host = s.substring(0, colon).trim();
        String portS = s.substring(colon + 1).trim();
        if (host.length() == 0 || portS.length() == 0) return null;
        for (int i = 0; i < portS.length(); i++) {
            char c = portS.charAt(i);
            if (c < '0' || c > '9') return null;
        }
        int port;
        try {
            port = Integer.parseInt(portS);
        } catch (Throwable t) {
            return null;
        }
        if (port < 1 || port > 65535) return null;
        boolean ipv6 = false;
        if (host.startsWith("[") && host.endsWith("]") && host.length() > 2) {
            ipv6 = true;
        }
        if (!ipv6 && host.indexOf(':') >= 0) return null; // ada ':' lain = bukan host:port
        if (host.indexOf(' ') >= 0) return null;
        return host + ":" + port;
    }

    /** Base64 ke teks (standar + urlsafe, padding boleh absen) — null kalau gagal. */
    private static String b64DecodeText(String s) {
        if (s == null) return null;
        try {
            String t = s.trim();
            byte[] raw;
            try {
                raw = Base64.decode(t, Base64.DEFAULT);
            } catch (Throwable e) {
                raw = Base64.decode(t.replace('-', '+').replace('_', '/'), Base64.DEFAULT);
            }
            return new String(raw, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        }
    }

    /** "14:02" kalau diuji hari ini, "30/12 14:02" kalau bukan hari ini. */
    private static String timeLabel(long t) {
        if (t <= 0) return "-";
        try {
            Calendar c = Calendar.getInstance();
            int nowD = c.get(Calendar.DAY_OF_YEAR);
            int nowY = c.get(Calendar.YEAR);
            c.setTimeInMillis(t);
            boolean sameDay = c.get(Calendar.DAY_OF_YEAR) == nowD
                    && c.get(Calendar.YEAR) == nowY;
            SimpleDateFormat f = sameDay
                    ? new SimpleDateFormat("HH:mm", Locale.getDefault())
                    : new SimpleDateFormat("d/M HH:mm", Locale.getDefault());
            return f.format(new Date(t));
        } catch (Throwable ignore) {
            return "-";
        }
    }

    /** Muat cache hasil uji terakhir (pernah berhasil diuji = hasil nyata,
     *  boleh ditampilkan lagi; lebih tua dari 12 jam dianggap "Belum diuji"). */
    private void loadMetricsCache() {
        try {
            File f = getFileStreamPath(METRICS_FILE);
            if (!f.exists() || f.length() == 0) return;
            FileInputStream in = new FileInputStream(f);
            String s;
            try {
                s = readAll(in);
            } finally {
                try { in.close(); } catch (Throwable ignore) { }
            }
            JSONObject root = new JSONObject(s);
            JSONObject es = root.optJSONObject("entries");
            if (es == null) return;
            long now = System.currentTimeMillis();
            Iterator<String> it = es.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject e = es.optJSONObject(k);
                if (e == null) continue;
                Metrics m = new Metrics();
                m.state = e.optInt("st", MS_UNTESTED);
                if (m.state != MS_OK && m.state != MS_OFFLINE) m.state = MS_UNTESTED;
                m.stab = e.optInt("s", 0);
                m.speed = e.optInt("v", 0);
                m.active = e.optInt("a", 0);
                m.testedAt = e.optLong("t", 0L);
                String ep = e.optString("ep", "");
                m.ep = ep.length() == 0 ? null : ep;
                m.probes = e.optInt("n", 0);
                m.ok = e.optInt("ok", 0);
                if (m.state != MS_UNTESTED && now - m.testedAt > METRIC_FRESH_MS) {
                    m.state = MS_UNTESTED; // terlalu tua: jangan tampilkan angka lama
                }
                metrics.put(k, m);
            }
        } catch (Throwable ignore) {
            // cache hanya optimasi — gagal dimuat tidak masalah
        }
    }

    /** Simpan hasil uji supaya angka nyata tetap tampil saat layar dibuka lagi. */
    private void saveMetricsCache() {
        try {
            JSONObject es = new JSONObject();
            long cutoff = System.currentTimeMillis() - METRIC_FRESH_MS;
            int n = 0;
            for (Map.Entry<String, Metrics> e : metrics.entrySet()) {
                Metrics m = e.getValue();
                if (m == null) continue;
                if (m.state == MS_TESTING || m.state == MS_UNTESTED) continue;
                if (m.testedAt < cutoff) continue;
                JSONObject o = new JSONObject();
                o.put("st", m.state);
                o.put("s", m.stab);
                o.put("v", m.speed);
                o.put("a", m.active);
                o.put("t", m.testedAt);
                o.put("ep", m.ep == null ? "" : m.ep);
                o.put("n", m.probes);
                o.put("ok", m.ok);
                es.put(e.getKey(), o);
                n++;
                if (n >= 300) break;
            }
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("entries", es);
            OutputStream os = openFileOutput(METRICS_FILE, MODE_PRIVATE);
            try {
                os.write(root.toString().getBytes(StandardCharsets.UTF_8));
            } finally {
                try { os.close(); } catch (Throwable ignore) { }
            }
        } catch (Throwable ignore) {
            // cache hanya optimasi — gagal simpan tidak masalah
        }
    }

    /** Footer tagline di bawah daftar (mockup pemilik): garis | pesawat +
     *  "APTunnel" | garis, lalu "Koneksi Stabil, Akses Tanpa Batas". */
    private View buildFooter() {
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(20), 0, dp(12));

        LinearLayout frow = new LinearLayout(this);
        frow.setOrientation(LinearLayout.HORIZONTAL);
        frow.setGravity(Gravity.CENTER_VERTICAL);

        frow.addView(hline(), new LinearLayout.LayoutParams(0, dp(1), 1f));

        ImageView plane = iconView("autoconfig_plane", dp(36), dp(24));
        if (plane != null) {
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(36), dp(24));
            plp.leftMargin = dp(10);
            plp.rightMargin = dp(10);
            frow.addView(plane, plp);
        }

        TextView t1 = new TextView(this);
        t1.setText("APTunnel");
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(19f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        t1.setShadowLayer(14f, 0f, 0f, C_ACCENT);
        frow.addView(t1, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        frow.addView(hline(), new LinearLayout.LayoutParams(0, dp(1), 1f));
        foot.addView(frow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView t2 = new TextView(this);
        t2.setText("Koneksi Stabil, Akses Tanpa Batas");
        t2.setTextColor(0xFFCBD8F0);
        t2.setTextSize(12f);
        t2.setGravity(Gravity.CENTER);
        t2.setPadding(0, dp(4), 0, 0);
        foot.addView(t2);
        return foot;
    }

    /** Garis neon horizontal tipis untuk footer. */
    private View hline() {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x5577E89A);
        v.setBackground(g);
        return v;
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
            // config yang baru dipasang LANGSUNG diuji (ulang) indikatornya
            // saat tombol "Tap untuk memasang config ini" ditekan — hasilnya
            // sudah siap saat pengguna kembali ke layar ini
            retestNow(it);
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
        // tombol bulat Perbarui (FAB): meredup + ikon berputar saat memuat,
        // tombol dinonaktifkan supaya tidak dobel request
        if (fabWrap != null) {
            fabWrap.setEnabled(!busy);
            fabWrap.setAlpha(busy ? 0.75f : 1f);
            if (busy) {
                if (fabSpin == null) {
                    fabSpin = ObjectAnimator.ofFloat(fabWrap, View.ROTATION, 0f, 360f);
                    fabSpin.setDuration(1100L);
                    fabSpin.setRepeatCount(ObjectAnimator.INFINITE);
                    fabSpin.setInterpolator(new LinearInterpolator());
                }
                if (!fabSpin.isRunning()) fabSpin.start();
            } else if (fabSpin != null && fabSpin.isRunning()) {
                fabSpin.cancel();
                fabWrap.setRotation(0f);
            }
        }
    }
}

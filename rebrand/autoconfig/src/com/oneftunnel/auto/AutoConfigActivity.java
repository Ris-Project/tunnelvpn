package com.oneftunnel.auto;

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
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.oneftunnel.update.AppUpdater;

/**
 * Config Otomatis 1FTunnel (v2 — sumber: Bot Telegram admin via Worker).
 *
 * DAFTAR LANGSUNG TAMPIL TANPA INTERNET:
 *   1) Saat layar dibuka, daftar config BAWAAN yang tertanam di dalam APK
 *      (assets/configs_1ftunnel.json, di-bundel saat build) langsung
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
 *   - link 1ftunnel:// (link share bawaan aplikasi) -> ACTION_VIEW;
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
    private static final String ASSET_FILE = "configs_1ftunnel.json";
    // cache hasil "Perbarui" terakhir yang berhasil (internal storage).
    // v2: nama+format BARU — cache versi lama otomatis diabaikan total, jadi
    // isi basi/lama dari mirror CDN yang pernah tersimpan di HP pengguna
    // tidak akan pernah menimpa daftar bawaan lagi.
    private static final String CACHE_FILE = "autoconfig_cache_v2.json";

    // tema POLOS (flat minimalis — satu aksen hijau kalem, tanpa glow/neon)
    // v4 2027-01-01: SADAR TEMA TERANG/GELAP — palet dipilih di onCreate
    // sesuai uiMode (tombol bulan Beranda / mode sistem HP). Merah tombol,
    // popup & WA serta emas Donasi TETAP SAMA di kedua mode (permintaan
    // pemilik). Sebelumnya semua gelap permanen (mode terang belum ada).
    private static int C_BG;
    private static int C_PANEL;        // kartu flat polos
    private static int C_PANEL_STROKE; // garis aksen tipis
    private static int C_TEXT;
    private static int C_DIM;
    private static int C_BRIGHT;       // deskripsi header
    private static int C_ACCENT;
    private static int C_ACCENT_HI;
    private static int C_ACCENT_LO;
    private static int C_BADGE;        // pill BARU hijau polos
    private static int C_GREEN;        // badge hijau "N baru" di bar status
    private static int C_CYAN;         // aksen (judul/tanggal/petir)
    private static int C_PILL_FILL;    // pill info/status
    private static int C_WARN;         // kuning lembut border/teks banner password
    private static int C_WARN_CARD;    // latar kartu panel polos
    private static int C_SUBTLE;       // subjudul kartu perbarui (v4: ikut mode)
    private static int C_ACCENT_SOFT;  // ikon bar-chart hijau (v4: ikut mode)
    private static final int C_CYAN_HI = 0xFFF87171; // aksen terang (tombol pasang) — merah
    private static final int C_BTN_FILL_A = 0xFFEF4444; // tombol Perbarui: merah polos (permintaan pemilik 2026-12-31)
    private static final int C_BTN_FILL_B = 0xFFDC2626;
    private static final int C_INSTALL_FILL = 0x24EF4444; // tombol pasang: merah lembut
    // Donasi (permintaan pemilik 2026-12-29): EMAS — beda dari Perbarui hijau
    private static final int C_DONASI_A = 0xFFFFD34D; // gradien FAB Donasi: emas terang
    private static final int C_DONASI_B = 0xFFE8A312; // gradien FAB Donasi: emas gelap
    private static final int C_WA_BTN_A = 0xFFEF4444;   // gradien tombol WA (merah — permintaan pemilik 2026-12-31)
    private static final int C_WA_BTN_DK = 0xFFDC2626;

    /** Palet POLOS per mode (v4 2027-01-01 'add mode tema terang'). */
    private static void applyPalette(boolean night) {
        if (night) {
            C_BG = 0xFF0F1512;
            C_PANEL = 0xF2182019;
            C_PANEL_STROKE = 0x4022C55E;
            C_TEXT = 0xFFE7EDE9;
            C_DIM = 0xFF8FA098;
            C_BRIGHT = 0xFFD9E2DC;
            C_ACCENT = 0xFF22C55E;
            C_ACCENT_HI = 0xFF34D868;
            C_ACCENT_LO = 0xFF15803D;
            C_BADGE = 0xFF22C55E;
            C_GREEN = 0xFF22C55E;
            C_CYAN = 0xFF22C55E;
            C_PILL_FILL = 0xE6182019;
            C_WARN = 0xFFE7C26A;
            C_WARN_CARD = 0xE6182019;
            C_SUBTLE = 0xFFC2D6C9;
            C_ACCENT_SOFT = 0xFF4ADE80;
        } else {
            C_BG = 0xFFF6F8F7;
            C_PANEL = 0xFFFFFFFF;
            C_PANEL_STROKE = 0x2E16A34A;
            C_TEXT = 0xFF182019;
            C_DIM = 0xFF3F4C44;
            C_BRIGHT = 0xFF2A3630;
            C_ACCENT = 0xFF16A34A;
            C_ACCENT_HI = 0xFF15803D;
            C_ACCENT_LO = 0xFF166534;
            C_BADGE = 0xFF16A34A;
            C_GREEN = 0xFF16A34A;
            C_CYAN = 0xFF16A34A;
            C_PILL_FILL = 0xE6FFFFFF;
            C_WARN = 0xFF9A7B1E;
            C_WARN_CARD = 0xE6FFFFFF;
            C_SUBTLE = 0xFF3F4C44;
            C_ACCENT_SOFT = 0xFF16A34A;
        }
    }

    // WhatsApp admin (banner "Beli Akun VPN Premium" beranda — permintaan
    // pemilik 2027-01-02: hapus Join Channel, beli premium -> chat WA admin)
    private static final String WA_PREMIUM =
            "https://wa.me/6285888801241";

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
    // handler crash bawaan sebelum halaman ini menggantinya (dipulihkan di
    // onDestroy supaya layar lain tidak terpengaruh)
    private Thread.UncaughtExceptionHandler prevCrashHandler;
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

        // v4.1 2027-01-01: halaman ini Activity BIASA (bukan AppCompatActivity),
        // jadi uiMode resource-nya mengikuti SISTEM, bukan toggle bulan di
        // aplikasi (keluhan pemilik: 'di mode gelap kok gak berubah masih
        // terang'). Mode efektif aplikasi dikirim MainActivity lewat extra
        // "1ftunnel_night" (dari AppCompat sDefaultNightMode); fallback sistem.
        boolean sysNight = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        android.content.Intent ini = getIntent();
        boolean night = (ini != null)
                ? ini.getBooleanExtra("1ftunnel_night", sysNight) : sysNight;
        applyPalette(night);

        // ==== v4.2.1 2027-01-01: STATUS BAR & NAV BAR IKUT TEMA HALAMAN ====
        // Halaman ini Activity biasa yang mewarisi tema TERANG aplikasi dasar;
        // di mode gelap ikon status bar tetap GELAP di atas latar gelap
        // (jam/baterai tidak kelihatan — laporan pemilik 2027-01-01) dan
        // navigation bar bawah tetap abu-abu TERANG.
        // v4.2.1 (laporan pemilik 'terus berhenti' saat buka halaman):
        // SEMUA operasi bar dibungkus try/catch dan WindowInsetsController
        // dipanggil lewat REFLEKSI (tanpa referensi kelas langsung) supaya
        // tidak ada risiko gagal-verifikasi di ROM tertentu — bar hanyalah
        // kosmetik, TIDAK BOLEH bikin halaman crash.
        final Window win = getWindow();
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                win.addFlags(android.view.WindowManager.LayoutParams
                        .FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                win.setStatusBarColor(C_BG);
                win.setNavigationBarColor(C_BG);
            }
        } catch (Throwable ignore) { /* kosmetik — abaikan */ }
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                // flag legacy: masih diterjemahkan sistem ke tampilan ikon
                // baru di semua Android (23+) — jalur paling aman
                int lightFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) {
                    lightFlags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                View decor = win.getDecorView();
                decor.setSystemUiVisibility(night
                        ? (decor.getSystemUiVisibility() & ~lightFlags)
                        : (decor.getSystemUiVisibility() | lightFlags));
                if (Build.VERSION.SDK_INT >= 30) {
                    // controller hanya tersedia SETELAH window terpasang —
                    // di onCreate masih null, jadi dijadwalkan lewat post().
                    // Dipanggil via refleksi: kelas WindowInsetsController
                    // tidak pernah disebut langsung di dex.
                    decor.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                Object ic = android.view.Window.class
                                        .getMethod("getInsetsController")
                                        .invoke(win);
                                if (ic == null) return;
                                Class<?> wic = Class.forName(
                                        "android.view.WindowInsetsController");
                                int light = wic.getField(
                                        "APPEARANCE_LIGHT_STATUS_BARS").getInt(null)
                                        | wic.getField(
                                        "APPEARANCE_LIGHT_NAVIGATION_BARS").getInt(null);
                                ic.getClass().getMethod("setSystemBarsAppearance",
                                        int.class, int.class)
                                        .invoke(ic, night ? 0 : light, light);
                            } catch (Throwable ignore) { /* kosmetik */ }
                        }
                    });
                }
            }
        } catch (Throwable ignore) { /* kosmetik — abaikan */ }

        // ==== v4.2.1: PELACAK CRASH HALAMAN INI (diagnosa 'terus berhenti')
        // Kalau ada error yang lolos, jejaknya DISIMPAN ke file dan 1 baris
        // penyebabnya muncul di Toast — lalu handler bawaan tetap dipanggil
        // supaya dialog sistem tetap tampil seperti biasa.
        final Thread.UncaughtExceptionHandler prevCrash =
                Thread.getDefaultUncaughtExceptionHandler();
        prevCrashHandler = prevCrash;
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    java.io.StringWriter sw = new java.io.StringWriter();
                    e.printStackTrace(new java.io.PrintWriter(sw));
                    String trace = sw.toString();
                    try {
                        java.io.File dir = getExternalFilesDir("logs");
                        if (dir != null) {
                            java.io.PrintWriter pw = new java.io.PrintWriter(
                                    new java.io.File(dir, "crash_config.txt"));
                            pw.print(trace);
                            pw.close();
                        }
                    } catch (Throwable ignore) { }
                    try {
                        Toast.makeText(AutoConfigActivity.this,
                                "1FTunnel error: " + e.getClass().getSimpleName()
                                        + " " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    } catch (Throwable ignore) { }
                } catch (Throwable ignore) { }
                if (prevCrash != null) prevCrash.uncaughtException(t, e);
            }
        });

        // ==== tema POLOS: latar warna solid flat, TANPA gambar latar ====
        // (autoconfig_bg.png tidak dipasang lagi — permintaan pemilik
        // 2026-12-31 'ganti tampilan polos')
        FrameLayout rootF = new FrameLayout(this);
        rootF.setBackgroundColor(C_BG);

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

        // [=== header: logo 1FTunnel | judul 2 warna | perisai ===]
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        // logo bulat 1FTunnel asli (dari APK dasar) besar di kiri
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
        // tema polos: tanpa glow di belakang judul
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
        String subText = "Daftar config resmi dari Admin 1FTunnel. Config langsung "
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
        rbg.setStroke(dp(2), 0xFFFCA5A5);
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
        refreshSub.setTextColor(C_SUBTLE);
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

        // ==== banner "Beli Akun VPN Premium" (permintaan pemilik 2027-01-02) ====
        // Banner Join Channel WhatsApp di beranda DIHAPUS — diganti banner
        // beli akun premium: kartu neon bergaris emas + tombol hijau
        // WhatsApp. Klik di mana saja -> chat WA admin (wa.me).
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(10);
        root.addView(buildPremiumBanner(), plp);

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
        spBg.setStroke(dp(1), 0x4022C55E);
        statusPill.setBackground(spBg);
        statusPill.setPadding(dp(12), dp(7), dp(12), dp(7));
        // ikon bar-chart biru kecil di depan teks status (mockup pemilik)
        ImageView barsIcon = iconView("autoconfig_bars", dp(14), dp(14));
        if (barsIcon != null) {
            // oranye -> biru neon (SRC_IN mengganti warna, bentuk tetap)
            barsIcon.setColorFilter(C_ACCENT_SOFT, PorterDuff.Mode.SRC_IN);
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
        fabBg.setStroke(dp(2), 0xFFFCA5A5);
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
            // v4.2: banner/dialog update ikut mode HALAMAN INI (toggle bulan
            // aplikasi), bukan uiMode sistem — sama seperti palet layar, jadi
            // kartunya tidak putih di halaman gelap / gelap di halaman putih.
            AppUpdater.setNightOverride(Boolean.valueOf(night));
            AppUpdater.attachBanner(this, root, 0);
        } catch (Throwable ignore) { /* fitur update opsional */ }

        // LANGSUNG TAMPIL: render daftar bawaan/cache tanpa jaringan.
        // Parsing JSON-nya kecil (beberapa KB), aman di UI thread.
        showLocalList();

        // OTOMATIS: saat layar dibuka online, segarkan daftar dari server
        // admin (dibatasi maksimal 1x per menit biar tidak spam request).
        autoRefreshMaybe();
    }

    /** Banner "Beli Akun VPN Premium" (permintaan pemilik 2027-01-02):
     *  kartu gelap bergaris emas neon + halo glow, gembok emas di atas bar
     *  hazard, judul putih+kuning, ajakan order akun premium via WhatsApp
     *  (kata "WhatsApp admin" kuning), tombol hijau "Beli Premium" dengan
     *  glyph WhatsApp, aksen garis kuning '//' di atas tombol dan emoji
     *  tangan penunjuk. Seluruh kartu klik -> chat WA admin (wa.me). */
    private View buildPremiumBanner() {
        // halo glow kuning di sekeliling kartu (FrameLayout beralas lembut)
        FrameLayout glow = new FrameLayout(this);
        GradientDrawable halo = new GradientDrawable();
        halo.setCornerRadius(dp(24));
        halo.setColor(0x1AE7C26A);
        glow.setBackground(halo);
        glow.setClickable(true);
        glow.setFocusable(true);
        int gp = dp(4);
        glow.setPadding(gp, gp, gp, gp);
        glow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWaPremium();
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
                openWaPremium();
            }
        });

        // kiri: gembok emas di atas bar hazard kuning-hitam
        ImageView lock = iconView("autoconfig_lockwarn", dp(46), dp(52));
        if (lock != null) {
            card.addView(lock, new LinearLayout.LayoutParams(dp(46), dp(52)));
        }

        // tengah: judul + ajakan order via WhatsApp
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = dp(9);
        clp.rightMargin = dp(6);

        TextView t1 = new TextView(this);
        String s1 = "Beli Akun VPN Premium";
        SpannableString ss1 = new SpannableString(s1);
        int y1 = s1.lastIndexOf("Premium");
        if (y1 >= 0) {
            ss1.setSpan(new ForegroundColorSpan(C_WARN), y1, s1.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t1.setText(ss1);
        t1.setTextColor(C_TEXT);
        t1.setTextSize(15f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(t1);

        TextView t2 = new TextView(this);
        String s2 = "Order akun premium langsung ke WhatsApp admin — "
                + "fast respon & aktif instan!";
        SpannableString ss2 = new SpannableString(s2);
        int y2 = s2.indexOf("WhatsApp admin");
        if (y2 >= 0) {
            ss2.setSpan(new ForegroundColorSpan(C_WARN), y2, y2 + "WhatsApp admin".length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss2.setSpan(new StyleSpan(Typeface.BOLD), y2, y2 + "WhatsApp admin".length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t2.setText(ss2);
        t2.setTextColor(C_BRIGHT);
        t2.setTextSize(11f);
        t2.setLineSpacing(dp(1), 1f);
        col.addView(t2);

        card.addView(col, clp);

        // kanan: tombol hijau "Beli Premium" (glyph WhatsApp + teks 2 baris)
        LinearLayout join = new LinearLayout(this);
        join.setOrientation(LinearLayout.HORIZONTAL);
        join.setGravity(Gravity.CENTER);
        GradientDrawable jbg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_WA_BTN_A, C_WA_BTN_DK});
        jbg.setCornerRadius(dp(16));
        jbg.setStroke(dp(1), 0xFFFCA5A5);
        join.setBackground(jbg);
        join.setPadding(dp(9), dp(7), dp(9), dp(7));
        join.setClickable(true);
        join.setFocusable(true);
        join.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWaPremium();
            }
        });

        ImageView wa = iconView("autoconfig_wa", dp(20), dp(20));
        if (wa != null) {
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(dp(20), dp(20));
            wlp.rightMargin = dp(5);
            join.addView(wa, wlp);
        }
        TextView jt = new TextView(this);
        jt.setText("Beli\nPremium");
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

    /** Buka chat WhatsApp admin (banner Beli Akun VPN Premium -> wa.me). */
    private void openWaPremium() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(WA_PREMIUM)));
        } catch (Throwable t) {
            Toast.makeText(this, "Link WA: " + WA_PREMIUM, Toast.LENGTH_LONG).show();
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
            // tema polos: tanpa glow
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
            cbg.setStroke(dp(1), 0x99EF4444);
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

    @Override
    protected void onDestroy() {
        // Lepas paksaan mode banner update (override-nya STATIK — jangan
        // bocor ke layar lain: Beranda/dialog update harus kembali mengikuti
        // mode Context masing-masing).
        try {
            AppUpdater.setNightOverride(null);
        } catch (Throwable ignore) { /* fitur update opsional */ }
        // pulihkan handler crash bawaan (pelacak crash hanya untuk halaman ini)
        if (prevCrashHandler != null) {
            Thread.setDefaultUncaughtExceptionHandler(prevCrashHandler);
            prevCrashHandler = null;
        }
        super.onDestroy();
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
            SharedPreferences p = getSharedPreferences("1ftunnel_auto", MODE_PRIVATE);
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
            getSharedPreferences("1ftunnel_auto", MODE_PRIVATE)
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
                                // warna amber IKUT MODE (C_WARN): emas terang
                                // di mode gelap, emas gelap terbaca di pill
                                // putih mode terang — daftar tersimpan
                                // tetap tampil; detail per sumber memudahkan
                                // diagnosa (mis. WiFi berhasil, data kuota
                                // diblokir operator)
                                statusView.setTextColor(C_WARN);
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
                                // label sumber SELALU "Admin 1FTunnel (Bot)" —
                                // jalur yang dipakai (worker/mirror github.io/
                                // github-raw/jsdelivr) TIDAK ditampilkan di UI
                                // (permintaan pemilik 2026-12-29: 'sembunyikan
                                // via github.io nya')
                                render(fBody, "Admin 1FTunnel (Bot)");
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
        }, "1ftunnel-autoconfig").start();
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
        c.setRequestProperty("User-Agent", "1FTunnel-AutoConfig");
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
                // FIX 2027-01-02: link dinormalisasi saat dirender juga —
                // cache lama di HP (ftunnel:// hasil bug regex bot) ikut
                // tersembuhkan tanpa menunggu daftar baru dari server
                it.link = normalizeLink(e.optString("link", "").trim());
                it.name = e.optString("name", "").trim();
                if (TextUtils.isEmpty(it.name)) it.name = "Config " + (i + 1);
                it.date = e.optString("date", "").trim();
                it.note = e.optString("note", "").trim();
                items.add(it);
            }
        }

        SharedPreferences p = getSharedPreferences("1ftunnel_auto", MODE_PRIVATE);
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
                // v4.2: dulu 0xFFE7EDE9 (putih permanen) — di pill PUTIH mode
                // terang teks "Total: N config ( N baru )" tidak terlihat.
                // Kini ikut palet: terang di mode gelap, gelap di mode terang.
                statusView.setTextColor(C_TEXT);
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
            b.setStroke(dp(1), 0x554ADE80);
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
            dup.setTextColor(C_WARN); // ikut mode (dulu emas permanen)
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
                sepBg.setColor(C_PANEL_STROKE); // ikut mode (dulu putih 0x55FFFFFF)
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
                note.setTextColor(C_DIM); // ikut mode (dulu 0xFFBFD4C6 — tak terbaca di kartu putih)
                note.setTextSize(12f);
                note.setMaxLines(2);
                note.setEllipsize(TextUtils.TruncateAt.END);
                meta.addView(note, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            rightCol.addView(meta, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // ==== tombol pemasangan config: pill neon cyan + panah putih (mockup) ====
        boolean noLink = TextUtils.isEmpty(it.link);
        LinearLayout install = new LinearLayout(this);
        install.setOrientation(LinearLayout.HORIZONTAL);
        install.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(C_INSTALL_FILL);
        ibg.setCornerRadius(dp(22));
        ibg.setStroke(dp(1), noLink ? 0x338FA098 : 0x99EF4444);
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
            abg.setColor(0x33EF4444);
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

    /** Footer tagline di bawah daftar (mockup pemilik): garis | pesawat +
     *  "1FTunnel" | garis, lalu "Koneksi Stabil, Akses Tanpa Batas". */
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
        t1.setText("1FTunnel");
        t1.setTextColor(C_TEXT);
        t1.setTextSize(19f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        // tema polos: tanpa glow
        frow.addView(t1, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        frow.addView(hline(), new LinearLayout.LayoutParams(0, dp(1), 1f));
        foot.addView(frow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView t2 = new TextView(this);
        t2.setText("Koneksi Stabil, Akses Tanpa Batas");
        t2.setTextColor(C_BRIGHT);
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
        g.setColor(0x554ADE80);
        v.setBackground(g);
        return v;
    }

    private void openConfig(Item it) {
        try {
            Intent i;
            // NORMALISASI SCHEME: daftar lama (era build APTunnel) masih
            // memuat link aptunnel://, sedangkan app 1FTunnel asli hanya
            // mengenal 1ftunnel:// (intent-filter + parser) — jadi link
            // lama diterjemahkan dulu, payload-nya sama persis.
            // FIX 2027-01-02: daftar/cache lama juga bisa memuat
            // "ftunnel://..." (huruf "1" hilang oleh bug regex bot masa
            // lalu) — dinormalisasi balik supaya config lama tetap bisa
            // dipasang tanpa menunggu daftar baru dari server.
            String link = normalizeLink(it.link);
            if (link.startsWith("1ftunnel://")) {
                // link share bawaan aplikasi -> jalur VIEW resmi (dialog impor)
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(link));
            } else {
                // URI/teks mentah lain (vless://, vmess://, trojan://, ss://,
                // ssh://, dsb.) -> dialog impor bawaan via ACTION_SEND
                i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, link);
            }
            i.setPackage(getPackageName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            SharedPreferences p = getSharedPreferences("1ftunnel_auto", MODE_PRIVATE);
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

    /** Normalisasi scheme link config ke bentuk yang dikenali app 1FTunnel asli:
     *  aptunnel:// (era APTunnel lama) dan ftunnel:// (huruf "1" hilang oleh
     *  bug regex bot masa lalu) -> 1ftunnel://. Payload setelah scheme sama
     *  persis, jadi link tetap valid. Link lain dikembalikan apa adanya. */
    private static String normalizeLink(String link) {
        if (link == null) return "";
        if (link.startsWith("aptunnel://")) {
            return "1ftunnel://" + link.substring("aptunnel://".length());
        }
        if (link.startsWith("ftunnel://")) {
            return "1ftunnel://" + link.substring("ftunnel://".length());
        }
        return link;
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

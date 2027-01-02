package com.oneftunnel.auto;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.oneftunnel.update.AppUpdater;

/**
 * Config Otomatis JETunnel (v3 — sumber: Bot Telegram admin via Worker).
 *
 * REBRAND 2027-01-02: 1FTunnel -> JETunnel (nama, teks, scheme jetunnel://,
 * logo baru). Semua fitur lama dipertahankan.
 *
 * DAFTAR LANGSUNG TAMPIL TANPA INTERNET:
 *   1) Saat layar dibuka, daftar config BAWAAN yang tertanam di dalam APK
 *      (assets/configs_jetunnel.json, di-bundel saat build) langsung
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
 * FITUR BARU v3 (permintaan pemilik 2027-01-02 — sama seperti Aksi Config
 * di halaman Config, tapi untuk daftar Config Gratis + tersimpan sendiri):
 *   - IMPOR LINK  : tempel link config (jetunnel://, vless://, vmess://,
 *                   trojan://, ss://, ssh:// — satu per baris, boleh
 *                   "Nama | link | catatan") -> masuk "Config Kamu".
 *   - IMPOR FILE  : pilih file .txt/.json berisi link -> Config Kamu.
 *   - IMPOR QR    : pindai QR dengan app pemindai (kalau terpasang) atau
 *                   pilih gambar QR dari galeri/screenshot -> didekode
 *                   ZXing di dalam aplikasi -> Config Kamu.
 *   - SALIN LINK  : tiap kartu config punya tombol salin link penuh ke
 *                   clipboard (satu tap, langsung bisa di-paste).
 *   - QR          : tiap kartu config bisa DITAMPILKAN sebagai QR —
 *                   pindahkan config ke HP lain tanpa ketik.
 *   - CADANGKAN   : simpan SEMUA config (Config Kamu + daftar admin yang
 *                   sedang tampil) ke satu file JSON (SAF, pilih lokasi).
 *   - PULIHKAN    : baca file cadangan (format yang sama dengan /backup
 *                   bot & impor file) -> masuk Config Kamu.
 *   Config Kamu tersimpan di HP (my_configs.json) — tidak hilang saat
 *   daftar admin berubah, dan ikut dicadangkan.
 *
 * SUMBER DAFTAR: Worker Cloudflare milik admin
 *   https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config
 *   - Admin mengirim config ke Bot Telegram (webhook di Worker), Worker
 *     menyimpannya (KV) dan endpoint /config menyajikannya sebagai JSON
 *     daftar {updated, configs:[{name, link, date, note}]}.
 *   - PRIMARY: langsung dari Worker — isinya paling baru, tidak ada cache
 *     CDN basi, tidak kena rate-limit.
 *   - CADANGAN: kalau operator memblokir *.workers.dev di jaringan data,
 *     SALINAN OTOMATIS dari CI (workflow mirror-configs.yml) dicoba
 *     berurutan: GitHub Pages -> raw.githubusercontent -> jsDelivr.
 *
 * Tap salah satu config -> dibuka lewat jalur impor resmi aplikasi:
 *   - link jetunnel:// (link share bawaan aplikasi) -> ACTION_VIEW;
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
    private static final String ASSET_FILE = "configs_jetunnel.json";
    // cache hasil "Perbarui" terakhir yang berhasil (internal storage).
    // v2: nama+format BARU — cache versi lama otomatis diabaikan total, jadi
    // isi basi/lama dari mirror CDN yang pernah tersimpan di HP pengguna
    // tidak akan pernah menimpa daftar bawaan lagi.
    private static final String CACHE_FILE = "autoconfig_cache_v2.json";
    // daftar "Config Kamu" (hasil Impor Link/File/QR + Pulihkan) — tersimpan
    // di internal storage, tidak pernah ditimpa daftar admin.
    private static final String MY_FILE = "my_configs.json";

    // kode permintaan onActivityResult (SAF + pemindai QR eksternal)
    private static final int REQ_IMPORT_FILE = 21;
    private static final int REQ_PICK_QR = 22;
    private static final int REQ_RESTORE = 23;
    private static final int REQ_SCAN_CAMERA = 24;
    private static final int REQ_BACKUP = 25;

    // scheme yang dianggap link config (urutan bebas — prefiks unik)
    private static final String[] LEGACY_PREFIX = {
        "aptunnel://", "ftunnel://", "1ftunnel://",
    };

    // pola scheme link config — digit pertama diizinkan (jetunnel/1ftunnel)
    private static final Pattern SCHEME_RE =
            Pattern.compile("^\\d?[a-zA-Z][a-zA-Z0-9+.-]*://");
    private static final Pattern SCHEME_FIND =
            Pattern.compile("\\d?[a-zA-Z][a-zA-Z0-9+.-]*://\\S*");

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
    // chip aksi (Impor Link / File / QR, Cadangkan, Pulihkan): hijau lembut
    private static final int C_CHIP_TEXT = 0xFF15803D;
    private static final int C_CHIP_TEXT_DK = 0xFFBBF7D0;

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

    // baris aksi Impor/Cadangkan/Pulihkan — DISSEMBUNYIKAN (permintaan
    // pemilik 2027-01-02); akses tersembunyi: tekan-tahan banner premium
    private View actionChips;

    private final List<Item> items = new ArrayList<Item>();      // daftar admin
    private final List<Item> myItems = new ArrayList<Item>();    // Config Kamu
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
        // "jetunnel_night" (dari AppCompat sDefaultNightMode); fallback sistem.
        boolean sysNight = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        android.content.Intent ini = getIntent();
        boolean night = (ini != null)
                ? ini.getBooleanExtra("jetunnel_night", sysNight) : sysNight;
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
                                "JETunnel error: " + e.getClass().getSimpleName()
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

        // [=== header: logo JETunnel | judul 2 warna | perisai ===]
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        // logo bulat JETunnel (baru, rebrand 2027-01-02) besar di kiri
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
        String subText = "Daftar config resmi dari Admin JETunnel. Config langsung "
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

        // ==== BARIS AKSI (FITUR 2027-01-02) — DISSEMBUNYIKAN ====
        // PERMINTAAN PEMILIK 2027-01-02 (screenshot halaman Config Gratis):
        // baris tombol Impor Link / Impor File / Impor QR / Cadangkan /
        // Pulihkan JANGAN DITAMPILKAN ("jagan di tampilkan sembunyikan aja
        // atau hapus"). Baris tetap DIBANGUN tapi View.GONE — tampilan
        // halaman kembali persis seperti sebelum fitur. Fungsinya TIDAK
        // hilang: akses tersembunyi lewat TEKAN-TAHAN banner "Beli Akun
        // VPN Premium" (showHiddenActionsMenu).
        actionChips = buildActionChips();
        actionChips.setVisibility(View.GONE);
        root.addView(actionChips, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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

        // muat "Config Kamu" (hasil impor/pulihkan sebelumnya) dari storage
        loadMyConfigs();

        // LANGSUNG TAMPIL: render daftar bawaan/cache tanpa jaringan.
        // Parsing JSON-nya kecil (beberapa KB), aman di UI thread.
        showLocalList();

        // OTOMATIS: saat layar dibuka online, segarkan daftar dari server
        // admin (dibatasi maksimal 1x per menit biar tidak spam request).
        autoRefreshMaybe();
    }

    // ================== BARIS AKSI: chip Impor/Cadangkan/Pulihkan ==================

    /** Baris chip aksi yang bisa digulir ke samping. */
    private View buildActionChips() {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setFillViewport(true);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int pad = dp(0);
        row.setPadding(pad, dp(8), pad, 0);
        hsv.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addChip(row, "\uD83D\uDD17 Impor Link", new Runnable() {
            @Override public void run() { openImportLinkDialog(); }
        });
        addChip(row, "\uD83D\uDCC4 Impor File", new Runnable() {
            @Override public void run() { openImportFileDialog(); }
        });
        addChip(row, "\uD83D\uDCF7 Impor QR", new Runnable() {
            @Override public void run() { openImportQrDialog(); }
        });
        addChip(row, "\uD83D\uDCBE Cadangkan", new Runnable() {
            @Override public void run() { startBackup(); }
        });
        addChip(row, "\u267B\uFE0F Pulihkan", new Runnable() {
            @Override public void run() { startRestore(); }
        });
        return hsv;
    }

    private void addChip(LinearLayout row, String label, final Runnable action) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextColor(isNightPalette() ? C_CHIP_TEXT_DK : C_CHIP_TEXT);
        chip.setTextSize(12.5f);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setPadding(dp(14), dp(8), dp(14), dp(8));
        chip.setClickable(true);
        chip.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_PILL_FILL);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x5922C55E);
        chip.setBackground(bg);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    action.run();
                } catch (Throwable t) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Gagal: " + t.getClass().getSimpleName(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        row.addView(chip, lp);
    }

    /** Palet gelap? (dipakai chip utk warna teks — palet statik diset onCreate). */
    private boolean isNightPalette() {
        return C_BG == 0xFF0F1512;
    }

    // ================== IMPOR LINK ==================

    /** Dialog tempel link config (mirip "Impor Link" di Aksi Config app,
     *  tapi hasilnya masuk daftar Config Kamu di halaman ini). */
    private void openImportLinkDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        panel.setPadding(pad, dp(14), pad, dp(6));

        TextView title = new TextView(this);
        title.setText("\uD83D\uDD17 Impor Link");
        title.setTextColor(C_TEXT);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Tempel link config — satu per baris. Format: jetunnel://, "
                + "vless://, vmess://, trojan://, ss://, ssh://. Boleh kasih nama: "
                + "Nama | link | catatan.");
        hint.setTextColor(C_DIM);
        hint.setTextSize(12f);
        hint.setPadding(0, dp(6), 0, dp(8));
        panel.addView(hint);

        final EditText input = new EditText(this);
        input.setHint("jetunnel://c/... atau vless://...");
        input.setTextColor(C_TEXT);
        input.setHintTextColor(C_DIM);
        input.setTextSize(13f);
        input.setMinLines(3);
        input.setMaxLines(6);
        input.setGravity(Gravity.TOP);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setBackground(new GradientDrawable());
        GradientDrawable eb = new GradientDrawable();
        eb.setColor(C_PILL_FILL);
        eb.setCornerRadius(dp(12));
        eb.setStroke(dp(1), C_PANEL_STROKE);
        input.setBackground(eb);
        input.setPadding(dp(10), dp(10), dp(10), dp(10));
        panel.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final AlertDialog dlg = new AlertDialog.Builder(this).create();
        dlg.setView(panel);
        dlg.setCanceledOnTouchOutside(true);

        Button ok = new Button(this);
        ok.setText("Impor");
        ok.setTextColor(Color.WHITE);
        ok.setAllCaps(false);
        ok.setTypeface(Typeface.DEFAULT_BOLD);
        ok.setBackgroundTintList(null);
        GradientDrawable obg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_BTN_FILL_A, C_BTN_FILL_B});
        obg.setCornerRadius(dp(18));
        obg.setStroke(dp(1), 0xFFFCA5A5);
        ok.setBackground(obg);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        olp.topMargin = dp(12);
        olp.bottomMargin = dp(10);
        panel.addView(ok, olp);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                String txt = input.getText() == null ? "" : input.getText().toString();
                int n = addMyEntries(extractEntries(txt), "Impor Link");
                toastImportResult(n);
            }
        });
        dlg.show();
    }

    // ================== IMPOR FILE ==================

    /** Pilih file berisi link config (.txt / .json daftar) lewat SAF. */
    private void openImportFileDialog() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        String[] mimes = {"text/*", "application/json", "application/octet-stream"};
        it.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
        try {
            startActivityForResult(it, REQ_IMPORT_FILE);
        } catch (Throwable t) {
            Toast.makeText(this, "Tidak bisa membuka pemilih file: "
                    + t.getClass().getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    // ================== IMPOR QR CODE ==================

    /** Dialog pilih cara impor QR: kamera (app pemindai eksternal) atau
     *  pilih gambar QR dari galeri/screenshot (didekode ZXing lokal). */
    private void openImportQrDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        panel.setPadding(pad, dp(14), pad, dp(14));

        TextView title = new TextView(this);
        title.setText("\uD83D\uDCF7 Impor QR Code");
        title.setTextColor(C_TEXT);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);

        TextView hint = new TextView(this);
        hint.setText("QR berisi link config (jetunnel://, vless://, dsb.). "
                + "Pindai lewat kamera, atau pilih gambar QR dari galeri / "
                + "screenshot / chat.");
        hint.setTextColor(C_DIM);
        hint.setTextSize(12f);
        hint.setPadding(0, dp(6), 0, dp(10));
        panel.addView(hint);

        final AlertDialog dlg = new AlertDialog.Builder(this).create();
        dlg.setView(panel);
        dlg.setCanceledOnTouchOutside(true);

        // tombol 1: pindai dengan kamera (app pemindai QR eksternal).
        // Kalau tidak ada app pemindai -> toast arahkan ke pilih gambar.
        Button cam = new Button(this);
        cam.setText("\uD83D\uDCF8  Pindai dengan kamera");
        cam.setTextColor(Color.WHITE);
        cam.setAllCaps(false);
        cam.setTypeface(Typeface.DEFAULT_BOLD);
        cam.setBackgroundTintList(null);
        GradientDrawable cbg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{C_BTN_FILL_A, C_BTN_FILL_B});
        cbg.setCornerRadius(dp(18));
        cbg.setStroke(dp(1), 0xFFFCA5A5);
        cam.setBackground(cbg);
        panel.addView(cam, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        cam.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent it = new Intent("com.google.zing.client.android.SCAN");
                    it.putExtra("SCAN_MODE", "QR_CODE_MODE");
                    startActivityForResult(it, REQ_SCAN_CAMERA);
                    dlg.dismiss();
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Tidak ada aplikasi pemindai QR terpasang — "
                            + "pakai \"Pilih gambar QR\".",
                            Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Kamera: " + t.getClass().getSimpleName(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });

        // tombol 2: pilih gambar QR (galeri/screenshot) -> dekode ZXing
        Button img = new Button(this);
        img.setText("\uD83D\uDDBC  Pilih gambar QR");
        img.setTextColor(0xFF15803D);
        img.setAllCaps(false);
        img.setTypeface(Typeface.DEFAULT_BOLD);
        img.setBackgroundTintList(null);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(C_INSTALL_FILL);
        ibg.setCornerRadius(dp(18));
        ibg.setStroke(dp(1), 0x99EF4444);
        img.setBackground(ibg);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        ilp.topMargin = dp(10);
        panel.addView(img, ilp);
        img.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                it.addCategory(Intent.CATEGORY_OPENABLE);
                it.setType("image/*");
                try {
                    startActivityForResult(it, REQ_PICK_QR);
                } catch (Throwable t) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Tidak bisa membuka galeri: "
                                    + t.getClass().getSimpleName(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        dlg.show();
    }

    /** Dekode QR dari stream gambar (ZXing) — null kalau tidak terbaca.
     *  Gambar besar di-downsample (maks sisi ~1600px) supaya hemat memori;
     *  QR terang-gelap terbalik (screenshot dark mode) ikut dicoba. */
    private String decodeQr(InputStream in) {
        try {
            byte[] data = readAllBytes(in);
            if (data.length == 0) return null;
            // ukuran asli (tanpa alokasi piksel)
            BitmapFactory.Options bo = new BitmapFactory.Options();
            bo.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bo);
            int sample = 1;
            while ((bo.outWidth / sample > 1600 || bo.outHeight / sample > 1600)
                    && sample < 64) {
                sample *= 2;
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (bmp == null) return null;
            try {
                return decodeQrBitmap(bmp);
            } finally {
                bmp.recycle();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private String decodeQrBitmap(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        Map<DecodeHintType, Object> hints = new EnumMap<DecodeHintType, Object>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        QRCodeReader reader = new QRCodeReader();
        // 1) coba normal
        try {
            LuminanceSource src = new RGBLuminanceSource(w, h, px);
            Result r = reader.decode(new BinaryBitmap(new HybridBinarizer(src)), hints);
            if (r != null && r.getText() != null) return r.getText();
        } catch (Throwable ignore) { }
        // 2) coba terbalik (QR putih-di-hitam, tema gelap)
        try {
            LuminanceSource src = new RGBLuminanceSource(w, h, px).invert();
            Result r = reader.decode(new BinaryBitmap(new HybridBinarizer(src)), hints);
            if (r != null && r.getText() != null) return r.getText();
        } catch (Throwable ignore) { }
        return null;
    }

    /** Hasil QR (teks) -> config: tampilkan kalau bukan link. */
    private void handleQrText(String text) {
        if (text == null || text.trim().length() == 0) {
            Toast.makeText(this, "QR tidak terbaca dari gambar itu — coba "
                    + "gambar yang lebih jelas/penuh.", Toast.LENGTH_LONG).show();
            return;
        }
        List<Item> parsed = extractEntries(text);
        if (parsed.isEmpty()) {
            // QR valid tapi bukan link config — tampilkan isinya supaya
            // pengguna tahu apa yang tersimpan di QR itu
            showQrTextDialog(text.trim());
            return;
        }
        int n = addMyEntries(parsed, "Impor QR");
        toastImportResult(n);
    }

    /** QR berisi teks non-config: tampilkan di dialog (bisa dibaca/salin). */
    private void showQrTextDialog(String text) {
        try {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(18);
            panel.setPadding(pad, dp(14), pad, dp(14));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_PANEL);
            bg.setCornerRadius(dp(20));
            bg.setStroke(dp(1), C_PANEL_STROKE);
            panel.setBackground(bg);

            TextView t = new TextView(this);
            t.setText("QR ini bukan link config");
            t.setTextColor(C_TEXT);
            t.setTextSize(16f);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            panel.addView(t);

            TextView body = new TextView(this);
            String show = text.length() > 800 ? text.substring(0, 800) + "…" : text;
            body.setText(show);
            body.setTextColor(C_BRIGHT);
            body.setTextSize(13f);
            body.setPadding(0, dp(8), 0, 0);
            panel.addView(body);

            Button close = new Button(this);
            close.setText("Tutup");
            close.setTextColor(Color.WHITE);
            close.setAllCaps(false);
            close.setBackgroundTintList(null);
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(C_INSTALL_FILL);
            cbg.setCornerRadius(dp(18));
            cbg.setStroke(dp(1), 0x99EF4444);
            close.setBackground(cbg);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            clp.topMargin = dp(12);
            panel.addView(close, clp);

            AlertDialog dlg = new AlertDialog.Builder(this).create();
            Window w = dlg.getWindow();
            if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            ScrollView sc = new ScrollView(this);
            sc.addView(panel, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dlg.setView(sc);
            dlg.setCanceledOnTouchOutside(true);
            dlg.show();
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dlg.dismiss(); }
            });
        } catch (Throwable t) {
            Toast.makeText(this, "QR: " + text.substring(0, Math.min(60, text.length())),
                    Toast.LENGTH_LONG).show();
        }
    }

    // ================== CADANGKAN / PULIHKAN ==================

    /** Cadangkan: tulis SEMUA config yang tampil (Config Kamu + daftar admin
     *  saat ini) ke satu file JSON — pengguna memilih lokasi (SAF). */
    private void startBackup() {
        int total = myItems.size() + items.size();
        if (total == 0) {
            Toast.makeText(this, "Belum ada config untuk dicadangkan.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmm").format(new Date());
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/json");
        it.putExtra(Intent.EXTRA_TITLE, "JETunnel-backup-" + stamp + ".json");
        try {
            startActivityForResult(it, REQ_BACKUP);
        } catch (Throwable t) {
            Toast.makeText(this, "Tidak bisa membuat file cadangan: "
                    + t.getClass().getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Tulis isi cadangan ke Uri hasil ACTION_CREATE_DOCUMENT. */
    private void writeBackup(Uri uri) {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < myItems.size(); i++) arr.put(itemJson(myItems.get(i)));
            for (int i = 0; i < items.size(); i++) arr.put(itemJson(items.get(i)));
            JSONObject o = new JSONObject();
            o.put("app", "JETunnel");
            o.put("updated", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
            o.put("configs", arr);
            OutputStream os = getContentResolver().openOutputStream(uri, "w");
            if (os == null) throw new Exception("stream null");
            try {
                os.write(o.toString().getBytes(StandardCharsets.UTF_8));
            } finally {
                try { os.close(); } catch (Throwable ignore) { }
            }
            Toast.makeText(this, "Cadangan tersimpan: " + arr.length()
                    + " config (Config Kamu + daftar admin).", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Gagal menulis cadangan: "
                    + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private JSONObject itemJson(Item it) throws Exception {
        JSONObject o = new JSONObject();
        o.put("name", it.name);
        o.put("link", it.link);
        o.put("date", it.date);
        o.put("note", it.note);
        return o;
    }

    /** Pulihkan: pilih file cadangan (.json hasil Cadangkan / file daftar
     *  dari bot /backup) -> isinya masuk Config Kamu. */
    private void startRestore() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        String[] mimes = {"application/json", "text/*", "application/octet-stream"};
        it.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
        try {
            startActivityForResult(it, REQ_RESTORE);
        } catch (Throwable t) {
            Toast.makeText(this, "Tidak bisa membuka pemilih file: "
                    + t.getClass().getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    // ================== HASIL ACTIVITY (SAF + pemindai kamera) ==================

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        try {
            if (requestCode == REQ_SCAN_CAMERA) {
                // hasil pemindai QR eksternal (SCAN_RESULT)
                if (resultCode == RESULT_OK && data != null) {
                    String r = data.getStringExtra("SCAN_RESULT");
                    handleQrText(r);
                } else if (resultCode == RESULT_CANCELED) {
                    Toast.makeText(this, "Pindai dibatalkan.", Toast.LENGTH_SHORT).show();
                }
                return;
            }
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            Uri uri = data.getData();
            if (requestCode == REQ_PICK_QR) {
                // gambar QR -> dekode di thread belakang (gambar bisa besar)
                final Uri fUri = uri;
                statusView.setTextColor(C_DIM);
                statusView.setText("Membaca QR dari gambar...");
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        String text = null;
                        try {
                            InputStream in = getContentResolver().openInputStream(fUri);
                            if (in != null) {
                                try { text = decodeQr(in); }
                                finally { try { in.close(); } catch (Throwable ignore) { } }
                            }
                        } catch (Throwable ignore) { }
                        final String fText = text;
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                statusView.setText("");
                                handleQrText(fText);
                            }
                        });
                    }
                }, "jetunnel-qr").start();
                return;
            }
            if (requestCode == REQ_IMPORT_FILE || requestCode == REQ_RESTORE) {
                String src = (requestCode == REQ_RESTORE) ? "Pulihkan" : "Impor File";
                String content = null;
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in != null) {
                        try { content = readAllCapped(in); }
                        finally { try { in.close(); } catch (Throwable ignore) { } }
                    }
                } catch (Throwable t) {
                    Toast.makeText(this, "Gagal membaca file: "
                            + t.getMessage(), Toast.LENGTH_LONG).show();
                    return;
                }
                if (content == null || content.trim().length() == 0) {
                    Toast.makeText(this, "File kosong / tidak bisa dibaca.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                List<Item> parsed = parseConfigFile(content);
                if (parsed == null) {
                    // null = file config terenkripsi app (ekspor asli .jenl)
                    Toast.makeText(this, "File ini config terenkripsi JETunnel "
                            + "(hasil Ekspor File asli). Buka lewat halaman "
                            + "Config \u2192 Aksi Config \u2192 Impor File.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                if (parsed.isEmpty()) {
                    Toast.makeText(this, "Tidak ada link config ditemukan di file itu.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                int n = addMyEntries(parsed, src);
                if (n > 0) {
                    Toast.makeText(this, (requestCode == REQ_RESTORE
                            ? "Pulihkan: " : "Impor File: ") + n
                            + " config masuk Config Kamu.", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Semua config di file sudah ada di "
                            + "Config Kamu (link sama).", Toast.LENGTH_LONG).show();
                }
                return;
            }
            if (requestCode == REQ_BACKUP) {
                writeBackup(uri);
                return;
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Gagal memproses hasil: "
                    + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    // ================== PARSER LINK (port logika bot) ==================

    /** Parse isi file config: .json daftar {configs:[...]} atau teks berisi
     *  link (satu per baris, "Nama | link | catatan" didukung).
     *  return null = file config terenkripsi app (bukan teks/JSON). */
    private List<Item> parseConfigFile(String content) {
        String c = content.trim();
        // JSON daftar (format /config worker, /backup bot, hasil Cadangkan)
        if (c.startsWith("{")) {
            try {
                JSONObject o = new JSONObject(c);
                JSONArray arr = o.optJSONArray("configs");
                if (arr != null) {
                    List<Item> out = new ArrayList<Item>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject e = arr.optJSONObject(i);
                        if (e == null) continue;
                        String link = normalizeLink(e.optString("link", "").trim());
                        if (!SCHEME_RE.matcher(link).find()) continue;
                        Item it = new Item();
                        it.link = link;
                        it.name = e.optString("name", "").trim();
                        it.date = e.optString("date", "").trim();
                        it.note = e.optString("note", "").trim();
                        out.add(it);
                    }
                    return out;
                }
                return new ArrayList<Item>();
            } catch (Throwable t) {
                return new ArrayList<Item>();
            }
        }
        // biner / config terenkripsi app (ekspor asli) — bukan teks
        if (c.indexOf('\u0000') >= 0 || !c.contains("://")) {
            return null;
        }
        return extractEntries(c);
    }

    /** Ambil config dari teks bebas. Satu baris = satu config.
     *  Menerima jetunnel://, vless://, vmess://, trojan://, ss://, ssh:// —
     *  link lama (1ftunnel:// era 1FTunnel, aptunnel:// era APTunnel,
     *  ftunnel:// hasil bug regex bot) otomatis dinormalisasi ke jetunnel://.
     *  "Nama | link | catatan" didukung. */
    private static List<Item> extractEntries(String text) {
        List<Item> out = new ArrayList<Item>();
        Set<String> seen = new HashSet<String>();
        if (text == null) return out;
        String[] lines = text.split("\\r?\\n");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.length() == 0) continue;
            String name = "", note = "", link = line;
            String[] parts = line.split("\\|");
            if (parts.length >= 2) {
                int idx = -1;
                for (int i = 0; i < parts.length; i++) {
                    if (SCHEME_RE.matcher(parts[i].trim()).find()) { idx = i; break; }
                }
                if (idx > 0) {
                    StringBuilder nb = new StringBuilder();
                    for (int i = 0; i < idx; i++) {
                        if (nb.length() > 0) nb.append(" | ");
                        nb.append(parts[i].trim());
                    }
                    name = nb.toString().trim();
                    link = parts[idx].trim();
                    StringBuilder nb2 = new StringBuilder();
                    for (int i = idx + 1; i < parts.length; i++) {
                        if (nb2.length() > 0) nb2.append(" | ");
                        nb2.append(parts[i].trim());
                    }
                    note = nb2.toString().trim();
                } else if (idx == 0) {
                    link = parts[0].trim();
                    StringBuilder nb2 = new StringBuilder();
                    for (int i = 1; i < parts.length; i++) {
                        if (nb2.length() > 0) nb2.append(" | ");
                        nb2.append(parts[i].trim());
                    }
                    note = nb2.toString().trim();
                }
            }
            // baris dengan awalan teks (mis. "config baru: vless://..") -> ambil dari skema
            Matcher m = SCHEME_FIND.matcher(link);
            if (m.find() && m.start() > 0) link = link.substring(m.start());
            link = link.trim();
            link = link.replaceAll("^[`\"'<\\[]+", "").replaceAll("[`\"'>\\]]+$", "").trim();
            link = normalizeLink(link);
            if (!SCHEME_RE.matcher(link).find()) continue;
            if (seen.contains(link)) continue;
            seen.add(link);
            Item it = new Item();
            it.link = link;
            it.name = name;
            it.note = note;
            out.add(it);
        }
        return out;
    }

    /** Nama config dari fragment URI di akhir link (#Nama). */
    private static String nameFromLink(String link) {
        int idx = link.lastIndexOf('#');
        if (idx < 0 || idx == link.length() - 1) return "";
        String raw = link.substring(idx + 1);
        // decode %20 dsb.
        try {
            raw = java.net.URLDecoder.decode(raw, "UTF-8");
        } catch (Throwable ignore) { }
        raw = raw.replace('+', ' ').replaceAll("[_\\s]+", " ").trim();
        return raw.length() > 60 ? raw.substring(0, 60) : raw;
    }

    // ================== CONFIG KAMU (storage lokal) ==================

    private void loadMyConfigs() {
        myItems.clear();
        try {
            File f = getFileStreamPath(MY_FILE);
            if (!f.exists() || f.length() == 0) return;
            FileInputStream in = new FileInputStream(f);
            String s;
            try { s = readAll(in); }
            finally { try { in.close(); } catch (Throwable ignore) { } }
            JSONObject o = new JSONObject(s);
            JSONArray arr = o.optJSONArray("configs");
            if (arr == null) return;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject e = arr.optJSONObject(i);
                if (e == null) continue;
                String link = normalizeLink(e.optString("link", "").trim());
                if (link.length() == 0) continue;
                Item it = new Item();
                it.link = link;
                it.name = e.optString("name", "").trim();
                it.date = e.optString("date", "").trim();
                it.note = e.optString("note", "").trim();
                myItems.add(it);
            }
        } catch (Throwable ignore) {
            // file rusak -> mulai kosong (jangan crash halaman)
            myItems.clear();
        }
    }

    private void saveMyConfigs() {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < myItems.size(); i++) arr.put(itemJson(myItems.get(i)));
            JSONObject o = new JSONObject();
            o.put("configs", arr);
            OutputStream os = openFileOutput(MY_FILE, MODE_PRIVATE);
            try {
                os.write(o.toString().getBytes(StandardCharsets.UTF_8));
            } finally {
                try { os.close(); } catch (Throwable ignore) { }
            }
        } catch (Throwable ignore) {
            // penyimpanan lokal — gagal simpan tidak boleh crash
        }
    }

    /** Tambah config ke Config Kamu (dedup by link), simpan + render ulang.
     *  return jumlah config BENAR-BENAR baru yang ditambahkan. */
    private int addMyEntries(List<Item> parsed, String source) {
        if (parsed == null || parsed.isEmpty()) return 0;
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < myItems.size(); i++) seen.add(myItems.get(i).link);
        String today = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        int num = myItems.size();
        int added = 0;
        for (int i = 0; i < parsed.size(); i++) {
            Item p = parsed.get(i);
            if (p.link == null || p.link.length() == 0 || seen.contains(p.link)) continue;
            seen.add(p.link);
            num++;
            Item it = new Item();
            it.link = p.link;
            it.name = (p.name != null && p.name.trim().length() > 0)
                    ? p.name.trim()
                    : (nameFromLink(p.link).length() > 0
                        ? nameFromLink(p.link)
                        : "Config Kamu #" + num);
            it.date = p.date != null && p.date.trim().length() > 0 ? p.date.trim() : today;
            it.note = p.note != null && p.note.trim().length() > 0
                    ? p.note.trim() : source;
            myItems.add(it);
            added++;
        }
        if (added > 0) {
            saveMyConfigs();
            rerenderList();
        }
        return added;
    }

    private void deleteMyConfig(Item it) {
        for (int i = 0; i < myItems.size(); i++) {
            if (myItems.get(i).link.equals(it.link)) {
                myItems.remove(i);
                break;
            }
        }
        saveMyConfigs();
        rerenderList();
        Toast.makeText(this, "Config dihapus dari Config Kamu.",
                Toast.LENGTH_SHORT).show();
    }

    private void toastImportResult(int n) {
        if (n > 0) {
            Toast.makeText(this, n + " config masuk Config Kamu \u2713",
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Tidak ada link config valid "
                    + "(atau semuanya sudah ada).", Toast.LENGTH_LONG).show();
        }
    }

    // ================== SALIN LINK + QR ==================

    /** Salin link config penuh ke clipboard. */
    private void copyLink(Item it) {
        try {
            String link = normalizeLink(it.link);
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) throw new Exception("clipboard null");
            cm.setPrimaryClip(ClipData.newPlainText("Config", link));
            Toast.makeText(this, "Link config tersalin \u2713 (paste di mana saja).",
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Gagal menyalin: "
                    + t.getClass().getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Dialog QR berisi link config — pindahkan config ke HP lain tanpa
     *  ketik: HP lain pindai QR ini (kamera / pilih gambar). */
    private void showQrDialog(final Item it) {
        try {
            final String link = normalizeLink(it.link);
            // gambar QR digambar di belakang (encode bisa berat utk link panjang)
            statusView.setTextColor(C_DIM);
            statusView.setText("Membuat QR...");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final Bitmap qr = makeQr(link, dp(320));
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("");
                            if (qr == null) {
                                Toast.makeText(AutoConfigActivity.this,
                                        "Gagal membuat QR (link terlalu panjang?).",
                                        Toast.LENGTH_LONG).show();
                                return;
                            }
                            showQrBitmapDialog(it.name, link, qr);
                        }
                    });
                }
            }, "jetunnel-qrgen").start();
        } catch (Throwable t) {
            Toast.makeText(this, "QR: " + t.getClass().getSimpleName(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void showQrBitmapDialog(String name, String link, final Bitmap qr) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        panel.setPadding(pad, dp(14), pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_PANEL);
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(2), C_ACCENT);
        panel.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("\uD83D\uDCC4 QR Config \u2014 " + name);
        title.setTextColor(C_TEXT);
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        panel.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Pindai QR ini dari HP lain (Impor QR \u2192 kamera / gambar) "
                + "untuk memasang config yang sama.");
        sub.setTextColor(C_DIM);
        sub.setTextSize(12f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(10));
        panel.addView(sub);

        // QR di kartu PUTIH (QR wajib latar terang & quiet zone)
        FrameLayout card = new FrameLayout(this);
        GradientDrawable qbg = new GradientDrawable();
        qbg.setColor(0xFFFFFFFF);
        qbg.setCornerRadius(dp(14));
        card.setBackground(qbg);
        int qsz = dp(300);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(qr);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(iv, new FrameLayout.LayoutParams(qsz, qsz, Gravity.CENTER));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        panel.addView(card, clp);

        Button copy = new Button(this);
        copy.setText("\uD83D\uDCCB Salin Link");
        copy.setTextColor(Color.WHITE);
        copy.setAllCaps(false);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setBackgroundTintList(null);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(C_INSTALL_FILL);
        cbg.setCornerRadius(dp(18));
        cbg.setStroke(dp(1), 0x99EF4444);
        copy.setBackground(cbg);
        LinearLayout.LayoutParams colp = new LinearLayout.LayoutParams(
                0, dp(44), 1f);
        colp.topMargin = dp(12);
        panel.addView(copy, colp);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager)
                        getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Config", link));
                    Toast.makeText(AutoConfigActivity.this,
                            "Link tersalin \u2713", Toast.LENGTH_SHORT).show();
                }
            }
        });

        Button close = new Button(this);
        close.setText("Tutup");
        close.setTextColor(Color.WHITE);
        close.setAllCaps(false);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setBackgroundTintList(null);
        GradientDrawable xbg = new GradientDrawable();
        xbg.setColor(0x33FFFFFF);
        xbg.setCornerRadius(dp(18));
        xbg.setStroke(dp(1), C_PANEL_STROKE);
        close.setBackground(xbg);
        LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(
                0, dp(44), 1f);
        xlp.topMargin = dp(12);
        xlp.leftMargin = dp(8);
        panel.addView(close, xlp);

        final AlertDialog[] dlgRef = new AlertDialog[1];
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlgRef[0].dismiss(); }
        });

        AlertDialog dlg = new AlertDialog.Builder(this).create();
        dlgRef[0] = dlg;
        Window w = dlg.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        ScrollView sc = new ScrollView(this);
        sc.addView(panel, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlg.setView(sc);
        dlg.setCanceledOnTouchOutside(true);
        dlg.show();
    }

    /** Buat bitmap QR dari teks (ZXing, error correction M, margin 1). */
    private static Bitmap makeQr(String content, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<EncodeHintType, Object>(EncodeHintType.class);
            hints.put(EncodeHintType.MARGIN, Integer.valueOf(1));
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            QRCodeWriter w = new QRCodeWriter();
            BitMatrix m = w.encode(content, BarcodeFormat.QR_CODE,
                    size, size, hints);
            int wid = m.getWidth(), hei = m.getHeight();
            int[] px = new int[wid * hei];
            for (int y = 0; y < hei; y++) {
                for (int x = 0; x < wid; x++) {
                    px[y * wid + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
                }
            }
            return Bitmap.createBitmap(px, wid, hei, Bitmap.Config.ARGB_8888);
        } catch (Throwable t) {
            return null;
        }
    }

    // ================== banner premium & donasi (fitur lama) ==================

    // ================== MENU TERSEMBUNYI (permintaan pemilik 2027-01-02) ==================
    // "dibagian config gratis ini jagan di tampilkan sembunyikan aja atau
    //  hapus" — SEMUA tombol aksi (baris chip + tombol kartu) dihilangkan
    // dari tampilan halaman. Dua pintu tersembunyi menggantikannya:
    //   1) TEKAN-TAHAN banner "Beli Akun VPN Premium" -> menu aksi halaman
    //      (Impor Link / Impor File / Impor QR / Cadangkan / Pulihkan);
    //   2) TEKAN-TAHAN kartu config -> aksi kartu (Salin Link / QR / Hapus).
    // Long-press tidak menampilkan elemen apa pun di halaman (halaman tetap
    // bersih seperti sebelum fitur), tapi fungsinya tetap hidup.

    /** Dialog aksi kartu config (tersembunyi — tekan-tahan kartu):
     *  Salin Link / Tampilkan QR / Hapus (khusus Config Kamu). */
    private void showCardActions(final Item it, final boolean isMine) {
        try {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_PANEL);
            bg.setCornerRadius(dp(22));
            bg.setStroke(dp(2), C_ACCENT);
            panel.setBackground(bg);
            int pad = dp(18);
            panel.setPadding(pad, dp(14), pad, dp(8));

            TextView title = new TextView(this);
            title.setText(it.name);
            title.setTextColor(C_TEXT);
            title.setTextSize(16f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            panel.addView(title);

            TextView sub = new TextView(this);
            String lk = it.link == null ? "" : it.link;
            sub.setText(lk.length() > 64 ? lk.substring(0, 64) + "\u2026" : lk);
            sub.setTextColor(C_DIM);
            sub.setTextSize(11f);
            sub.setPadding(0, dp(3), 0, dp(8));
            panel.addView(sub);

            final AlertDialog dlg = new AlertDialog.Builder(this).create();
            dlg.setCanceledOnTouchOutside(true);

            panel.addView(menuButton("\uD83D\uDCCB Salin Link", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); copyLink(it); }
            }));
            if (!TextUtils.isEmpty(it.link)) {
                panel.addView(menuButton("\uD83D\uDCC4 Tampilkan QR", false, new Runnable() {
                    @Override public void run() { dlg.dismiss(); showQrDialog(it); }
                }));
            }
            if (isMine) {
                panel.addView(menuButton("\u2715 Hapus dari Config Kamu", true, new Runnable() {
                    @Override public void run() { dlg.dismiss(); deleteMyConfig(it); }
                }));
            }
            panel.addView(menuButton("Tutup", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); }
            }));
            Window w = dlg.getWindow();
            if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            ScrollView sc = new ScrollView(this);
            sc.addView(panel, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dlg.setView(sc);
            dlg.show();
        } catch (Throwable t) {
            Toast.makeText(this, "Gagal: " + t.getClass().getSimpleName(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** Menu aksi halaman (tersembunyi — tekan-tahan banner Beli Akun VPN
     *  Premium): Impor Link / Impor File / Impor QR / Cadangkan / Pulihkan.
     *  Inilah pengganti baris chip yang disembunyikan. */
    private void showHiddenActionsMenu() {
        try {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(C_PANEL);
            bg.setCornerRadius(dp(22));
            bg.setStroke(dp(2), C_ACCENT);
            panel.setBackground(bg);
            int pad = dp(18);
            panel.setPadding(pad, dp(14), pad, dp(8));

            TextView title = new TextView(this);
            title.setText("Menu Config");
            title.setTextColor(C_TEXT);
            title.setTextSize(17f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            panel.addView(title);

            TextView sub = new TextView(this);
            sub.setText("Menu tersembunyi — tombol-tombol ini tidak "
                    + "ditampilkan di halaman (permintaan pemilik).");
            sub.setTextColor(C_DIM);
            sub.setTextSize(11f);
            sub.setPadding(0, dp(3), 0, dp(8));
            panel.addView(sub);

            final AlertDialog dlg = new AlertDialog.Builder(this).create();
            dlg.setCanceledOnTouchOutside(true);

            panel.addView(menuButton("\uD83D\uDD17 Impor Link", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); openImportLinkDialog(); }
            }));
            panel.addView(menuButton("\uD83D\uDCC4 Impor File", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); openImportFileDialog(); }
            }));
            panel.addView(menuButton("\uD83D\uDCF7 Impor QR", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); openImportQrDialog(); }
            }));
            panel.addView(menuButton("\uD83D\uDCBE Cadangkan", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); startBackup(); }
            }));
            panel.addView(menuButton("\u267B\uFE0F Pulihkan", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); startRestore(); }
            }));
            panel.addView(menuButton("Tutup", false, new Runnable() {
                @Override public void run() { dlg.dismiss(); }
            }));
            Window w = dlg.getWindow();
            if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            ScrollView sc = new ScrollView(this);
            sc.addView(panel, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dlg.setView(sc);
            dlg.show();
        } catch (Throwable t) {
            Toast.makeText(this, "Gagal: " + t.getClass().getSimpleName(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** Baris tombol standar utk dialog menu tersembunyi. */
    private View menuButton(String label, boolean danger, final Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(danger ? 0xFFF87171 : (isNightPalette() ? 0xFFBBF7D0 : 0xFF15803D));
        b.setTextSize(13.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(dp(14), 0, dp(8), 0);
        b.setBackgroundTintList(null);
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(C_INSTALL_FILL);
        bgd.setCornerRadius(dp(16));
        bgd.setStroke(dp(1), danger ? 0x99EF4444 : 0x4022C55E);
        b.setBackground(bgd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    action.run();
                } catch (Throwable t) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Gagal: " + t.getClass().getSimpleName(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        return b;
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

        // TEKAN-TAHAN banner = pintu tersembunyi menu aksi halaman (Impor
        // Link/File/QR, Cadangkan, Pulihkan) — PERMINTAAN PEMILIK
        // 2027-01-02: baris tombolnya JANGAN DITAMPILKAN di halaman, jadi
        // semua aksesnya dipindah ke sini (long-press tidak terlihat,
        // klik biasa tetap membuka chat WA admin).
        glow.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showHiddenActionsMenu();
                return true;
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

    private static byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            b.write(buf, 0, n);
        }
        return b.toByteArray();
    }

    /** Baca stream teks maksimal 2 MB — kirim file gambar/raksasa ke
     *  pemilih teks tidak boleh memakan memori / menggantung layar. */
    private static String readAllCapped(InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        try {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) {
                b.append(buf, 0, n);
                if (b.length() > 2_000_000) {
                    throw new Exception("file terlalu besar (>2 MB)");
                }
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
            SharedPreferences p = getSharedPreferences("jetunnel_auto", MODE_PRIVATE);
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
            getSharedPreferences("jetunnel_auto", MODE_PRIVATE)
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
                                // label sumber SELALU "Admin JETunnel (Bot)" —
                                // jalur yang dipakai (worker/mirror github.io/
                                // github-raw/jsdelivr) TIDAK ditampilkan di UI
                                // (permintaan pemilik 2026-12-29: 'sembunyikan
                                // via github.io nya')
                                render(fBody, "Admin JETunnel (Bot)");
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
        }, "jetunnel-autoconfig").start();
    }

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
        c.setRequestProperty("User-Agent", "JETunnel-AutoConfig");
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
                // link dinormalisasi saat dirender — cache lama di HP
                // (era 1FTunnel/APTunnel) ikut tersembuhkan tanpa menunggu
                // daftar baru dari server
                it.link = normalizeLink(e.optString("link", "").trim());
                it.name = e.optString("name", "").trim();
                if (TextUtils.isEmpty(it.name)) it.name = "Config " + (i + 1);
                it.date = e.optString("date", "").trim();
                it.note = e.optString("note", "").trim();
                items.add(it);
            }
        }

        updatedView.setText(updatedText(sourceLabel, updated));
        rerenderList();
    }

    /** Render ulang seluruh daftar (Config Kamu + Config Admin) — dipanggil
     *  setiap daftar berubah (render / tambah / hapus / pulihkan). */
    private void rerenderList() {
        SharedPreferences p = getSharedPreferences("jetunnel_auto", MODE_PRIVATE);
        Set<String> seen = p.getStringSet("seen", new HashSet<String>());

        statusView.setTextColor(C_DIM);
        statusView.setText("");
        listContainer.removeAllViews();

        // ==== bagian CONFIG KAMU (hasil Impor Link/File/QR + Pulihkan) ====
        if (!myItems.isEmpty()) {
            listContainer.addView(sectionHeader("\uD83D\uDC64 CONFIG KAMU (" + myItems.size()
                    + ") — hasil impor & pulihkan, tersimpan di HP ini"));
            java.util.HashMap<String, Integer> myLinkCount = new java.util.HashMap<String, Integer>();
            for (int i = 0; i < myItems.size(); i++) {
                String lk = myItems.get(i).link;
                Integer n = myLinkCount.get(lk);
                myLinkCount.put(lk, n == null ? 1 : n + 1);
            }
            for (int i = 0; i < myItems.size(); i++) {
                final Item it = myItems.get(i);
                Integer cnt = myLinkCount.get(it.link);
                try {
                    listContainer.addView(buildRow(it, false, cnt == null ? 1 : cnt, true),
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                } catch (Throwable t) { /* satu kartu gagal -> lanjut */ }
            }
        }

        // ==== bagian CONFIG ADMIN (daftar dari bot/bawaan/cache) ====
        if (!items.isEmpty()) {
            listContainer.addView(sectionHeader("\uD83D\uDD17 CONFIG ADMIN (" + items.size()
                    + ") — dari Bot Telegram admin"));
        }

        if (items.isEmpty()) {
            if (myItems.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText("Belum ada config. Impor lewat tombol Impor Link / "
                        + "Impor File / Impor QR di atas — daftar admin muncul "
                        + "otomatis saat online.");
                empty.setTextColor(C_DIM);
                empty.setTextSize(14f);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(24), 0, 0);
                listContainer.addView(empty, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            listContainer.addView(buildFooter(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }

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
                listContainer.addView(buildRow(it, isNew, cnt == null ? 1 : cnt, false),
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } catch (Throwable t) { /* lanjut ke config berikutnya */ }
        }

        int total = items.size() + myItems.size();
        if (fresh > 0) {
            // v4.2: dulu 0xFFE7EDE9 (putih permanen) — di pill PUTIH mode
            // terang teks "Total: N config ( N baru )" tidak terlihat.
            // Kini ikut palet: terang di mode gelap, gelap di mode terang.
            statusView.setTextColor(C_TEXT);
            statusView.setText(totalText(total, fresh));
        } else {
            statusView.setTextColor(C_DIM);
            statusView.setText("Total: " + total + " config"
                    + (myItems.isEmpty() ? "" : " (" + myItems.size() + " punyamu)")
                    + ". Semua sudah pernah dipasang. Tap untuk memasang ulang.");
        }
        // footer tagline di bawah kartu terakhir (mockup pemilik)
        listContainer.addView(buildFooter(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** Judul bagian (Config Kamu / Config Admin) — pill kecil di atas daftar. */
    private View sectionHeader(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(C_ACCENT);
        t.setTextSize(11.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(4), dp(10), dp(4), dp(2));
        return t;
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
     *  kolom kanan: ikon bar-chart + nama + badge BARU\uD83D\uDD25, baris
     *  tanggal/note (kalender + perisai hijau), lalu tombol pemasangan pill
     *  neon cyan dengan panah putih + baris aksi SALIN LINK / QR / HAPUS. */
    private View buildRow(final Item it, boolean isNew, int dupCount, final boolean isMine) {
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
        // garis tepi neon — senada tema layar utama (Config Kamu: garis
        // aksen lebih pekat supaya beda dari kartu admin)
        panel.setStroke(dp(1), isMine ? 0x6622C55E : C_PANEL_STROKE);
        row.setBackground(panel);
        row.setClickable(true);
        row.setFocusable(true);

        // ==== kolom kiri: logo bulat JETunnel + petir cyan di bawahnya ====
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

        // baris nama: ikon bar-chart + nama + badge BARU🔥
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
                sepBg.setColor(C_PANEL_STROKE);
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
                note.setTextColor(C_DIM);
                note.setTextSize(12f);
                note.setMaxLines(2);
                note.setEllipsize(TextUtils.TruncateAt.END);
                meta.addView(note, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            rightCol.addView(meta, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // ==== tombol pemasangan config: pill neon cyan + panah putih ====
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

        // ==== AKSI KARTU (Salin Link / QR / Hapus) — DISSEMBUNYIKAN ====
        // PERMINTAAN PEMILIK 2027-01-02: tombol Salin Link/QR/Hapus di kartu
        // JANGAN DITAMPILKAN ("sembunyikan aja atau hapus") — kartu kembali
        // rapi seperti sebelumnya. Fungsinya pindah ke TEKAN-TAHAN kartu
        // (long-press — dialog aksi, pola standar Android, tidak terlihat).
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showCardActions(it, isMine);
                return true;
            }
        });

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

    /** Pill aksi kecil (Salin Link / QR / Hapus) di kartu config.
     *  weight > 0 = mengisi sisa lebar; 0 = lebar isi. */
    private View actionPill(String label, float weight, final Runnable action) {
        TextView pill = new TextView(this);
        pill.setText(label);
        pill.setTextColor(isNightPalette() ? 0xFFBBF7D0 : 0xFF15803D);
        pill.setTextSize(11.5f);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(10), dp(6), dp(10), dp(6));
        pill.setClickable(true);
        pill.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x1A22C55E);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x4022C55E);
        pill.setBackground(bg);
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    action.run();
                } catch (Throwable t) {
                    Toast.makeText(AutoConfigActivity.this,
                            "Gagal: " + t.getClass().getSimpleName(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                weight > 0 ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.topMargin = dp(4);
        if (weight == 0) lp.leftMargin = dp(6);
        pill.setLayoutParams(lp);
        return pill;
    }

    /** Footer tagline di bawah daftar: garis | pesawat + "JETunnel" | garis,
     *  lalu "Koneksi Stabil, Akses Tanpa Batas". */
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
        t1.setText("JETunnel");
        t1.setTextColor(C_TEXT);
        t1.setTextSize(19f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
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
            // NORMALISASI SCHEME: daftar lama (era 1FTunnel/APTunnel) masih
            // memuat link 1ftunnel:// / aptunnel:// / ftunnel://, sedangkan
            // app hasil rebrand ini mengenal jetunnel:// — link lama
            // diterjemahkan dulu, payload-nya sama persis.
            String link = normalizeLink(it.link);
            if (link.startsWith("jetunnel://")) {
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
            SharedPreferences p = getSharedPreferences("jetunnel_auto", MODE_PRIVATE);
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

    /** Normalisasi scheme link config ke bentuk yang dikenali app hasil
     *  rebrand ini (jetunnel://): link era 1FTunnel (1ftunnel://), era
     *  APTunnel (aptunnel://), dan hasil bug regex bot lama (ftunnel://)
     *  semua diterjemahkan. Payload setelah scheme sama persis, jadi link
     *  tetap valid. Link lain dikembalikan apa adanya. */
    private static String normalizeLink(String link) {
        if (link == null) return "";
        String l = link.trim();
        for (int i = 0; i < LEGACY_PREFIX.length; i++) {
            String p = LEGACY_PREFIX[i];
            if (l.startsWith(p)) {
                return "jetunnel://" + l.substring(p.length());
            }
        }
        return l;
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

package com.aptunnel.promo;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Halaman PROMO WA Business APTunnel — tombol ke-4 bar nav bawah
 * (permintaan pemilik 2026-12-25).
 *
 * Kartu promosi "OPEN JASA WA BUSINESS" sebelumnya menumpang di Beranda;
 * sekarang punya HALAMAN SENDIRI supaya keempat tombol nav bawah
 * (Beranda | Config | Config Gratis | Promo WA) masing-masing membuka
 * halamannya sendiri.
 *
 * Isi halaman = kartu promosi yang SAMA PERSIS dengan tampilan lama
 * (foto referensi pemilik):
 *   - banner_promo_wa.png  — SEMUA info promo (jasa, rate, nomor WA)
 *     sudah ada di dalam gambar banner;
 *   - tombol SALIN NO WA   -> nomor 085888801241 ke clipboard;
 *   - tombol CHAT ADMIN    -> buka https://wa.me/6285888801241
 * Teks promo panjang sengaja TIDAK ditulis ulang di halaman ini — semua
 * sudah ada di banner (permintaan pemilik, senada kartu Beranda lama).
 *
 * Tema: navy cyber senada aplikasi + aksen hijau WA pada kartu, tampilan
 * tetap VERTIKAL (scroll) — tidak melebar.
 */
public class PromoWaActivity extends Activity {

    private static final String NO_WA = "085888801241";
    private static final String LINK_WA = "https://wa.me/6285888801241";

    // tema navy neon cyber senada aplikasi; aksen hijau WA untuk kartu promosi
    private static final int C_BG = 0xFF0A0F1E;
    private static final int C_TEXT = 0xFFF2F4F8;
    private static final int C_DIM = 0xFF93A6C9;
    private static final int C_GREEN = 0xFF37D97A;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ==== latar cyber navy (gambar tema di belakang, warna dasar di bawahnya) ====
        FrameLayout rootF = new FrameLayout(this);
        rootF.setBackgroundColor(C_BG);
        try {
            int bgRid = rid("autoconfig_bg");
            if (bgRid != 0) {
                ImageView bg = new ImageView(this);
                bg.setImageResource(bgRid);
                bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                rootF.addView(bg, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } catch (Throwable ignore) { /* tanpa gambar latar pun halaman tetap jalan */ }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        // Jarak atas header PERSIS SEPERTI BERANDA (permintaan pemilik
        // 2026-12-25: "turunkan lagi agar seperti yang di beranda") —
        // senada dengan halaman Config Otomatis: tinggi status bar + 8dip
        // (edge-to-edge) atau 8dip polos (jendela biasa), sama dengan
        // paddingTop appHeader Beranda.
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
                return insets;
            }
        });

        // ==== header: logo APTunnel + judul dua warna (putih + hijau WA) ====
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView logo = iconView("autoconfig_logo", dp(48), dp(48));
        if (logo != null) {
            headerRow.addView(logo, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }

        TextView title = new TextView(this);
        SpannableString tt = new SpannableString("Promo WA Business");
        tt.setSpan(new ForegroundColorSpan(C_TEXT), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tt.setSpan(new ForegroundColorSpan(C_GREEN), 6, tt.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(tt);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        // glow neon hijau di belakang judul, senada gaya layar utama
        title.setShadowLayer(16f, 0f, 0f, C_GREEN);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(12);
        headerRow.addView(title, tlp);
        root.addView(headerRow);

        TextView sub = new TextView(this);
        sub.setText("Jasa WA Business & AI Agent langsung dari Admin APTunnel");
        sub.setTextColor(C_DIM);
        sub.setTextSize(12f);
        sub.setPadding(dp(60), dp(6), 0, dp(4));
        root.addView(sub);

        // ==== kartu promosi (persis kartu lama di Beranda — dipindah utuh) ====
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int cardRid = rid("bg_promo_card");
        if (cardRid != 0) {
            // border hijau neon ganda + padding 12dip sudah di dalam drawable
            card.setBackgroundResource(cardRid);
        } else {
            GradientDrawable fb = new GradientDrawable();
            fb.setCornerRadius(dp(18));
            fb.setColor(0xFF0B1F14);
            fb.setStroke(dp(2), C_GREEN);
            card.setBackground(fb);
            card.setPadding(dp(12), dp(12), dp(12), dp(12));
        }

        // banner promosi — SEMUA info promo (jasa, rate, nomor) sudah di gambar.
        // Pakai background stretch persis seperti kartu lama di Beranda (150dip).
        ImageView banner = new ImageView(this);
        int bannerRid = rid("banner_promo_wa");
        if (bannerRid != 0) {
            banner.setBackgroundResource(bannerRid);
        }
        banner.setContentDescription("Promo Jasa WA Business");
        banner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWa();
            }
        });
        card.addView(banner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));

        // ==== tombol aksi: SALIN NO WA (hijau) + CHAT ADMIN (outline biru) ====
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(12);
        card.addView(row, rowLp);

        Button bCopy = new Button(this);
        bCopy.setText("\uD83D\uDCCB SALIN NO WA");
        bCopy.setTextColor(0xFFFFFFFF);
        bCopy.setTextSize(13f);
        bCopy.setTypeface(Typeface.DEFAULT_BOLD);
        int greenRid = rid("bg_btn_wa_green");
        if (greenRid != 0) {
            bCopy.setBackgroundResource(greenRid);
        } else {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFF19D75E, 0xFF0F9E46});
            g.setCornerRadius(dp(21));
            g.setStroke(dp(1), 0xFF5CFF9D);
            bCopy.setBackground(g);
        }
        // jangan ditint tema — sama seperti app:backgroundTint="@null" di layout lama
        bCopy.setBackgroundTintList(null);
        bCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyNoWa();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        clp.rightMargin = dp(5);
        row.addView(bCopy, clp);

        Button bChat = new Button(this);
        bChat.setText("\uD83D\uDCAC CHAT ADMIN");
        bChat.setTextColor(0xFF8DEEFF);
        bChat.setTextSize(13f);
        bChat.setTypeface(Typeface.DEFAULT_BOLD);
        int outRid = rid("bg_btn_wa_outline");
        if (outRid != 0) {
            bChat.setBackgroundResource(outRid);
        } else {
            GradientDrawable o = new GradientDrawable();
            o.setCornerRadius(dp(21));
            o.setColor(0xFF0C1730);
            o.setStroke(dp(2), 0xFF3E7BFF);
            bChat.setBackground(o);
        }
        bChat.setBackgroundTintList(null);
        bChat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWa();
            }
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        hlp.leftMargin = dp(5);
        row.addView(bChat, hlp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(12);
        root.addView(card, cardLp);

        scroll.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rootF.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(rootF, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Salin nomor WA admin ke clipboard + toast konfirmasi (perilaku lama). */
    private void copyNoWa() {
        try {
            Object svc = getSystemService("clipboard");
            if (svc instanceof ClipboardManager) {
                ((ClipboardManager) svc).setPrimaryClip(
                        ClipData.newPlainText("no_wa_admin", NO_WA));
                Toast.makeText(this, "No WA admin disalin: " + NO_WA,
                        Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Throwable ignore) { }
        Toast.makeText(this, "Salin manual: " + NO_WA, Toast.LENGTH_LONG).show();
    }

    /** Buka chat WhatsApp admin (wa.me) + toast bila gagal (perilaku lama). */
    private void openWa() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(LINK_WA)));
            return;
        } catch (Throwable ignore) { }
        Toast.makeText(this, "Gagal membuka WhatsApp. Hubungi admin: " + NO_WA,
                Toast.LENGTH_LONG).show();
    }

    private int dp(int v) {
        float s = getResources().getDisplayMetrics().density;
        return Math.round(v * s);
    }

    /** ID resource drawable berdasarkan nama (dipasang rebrand.sh saat build);
     *  0 kalau tidak ada — halaman tetap jalan tanpa gambar. */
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
}

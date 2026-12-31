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
 * Isi halaman = kartu promosi POLOS (revisi pemilik 2026-12-31 'ganti
 * tampilan polos' + 'untuk banner hapus'):
 *   - kartu teks polos: pill badge "PROMO JASA TERBATAS", judul
 *     "OPEN JASA WA BUSINESS", fitur, pill harga, nomor WA admin
 *     (gambar banner_promo_wa TIDAK DIPAKAI LAGI);
 *   - tombol Salin No WA -> nomor ke clipboard;
 *   - tombol Chat Admin  -> buka link wa.me admin.
 *
 * Tema: polos gelap (flat, satu aksen hijau #22c55e, tanpa glow/neon),
 * tampilan tetap VERTIKAL (scroll) — tidak melebar.
 */
public class PromoWaActivity extends Activity {

    private static final String NO_WA = "085888801241";
    private static final String LINK_WA = "https://wa.me/6285888801241";

    // tema POLOS (flat minimalis — latar netral, kartu flat, satu aksen hijau)
    private static final int C_BG = 0xFF0F1512;
    private static final int C_TEXT = 0xFFE7EDE9;
    private static final int C_DIM = 0xFF8FA098;
    private static final int C_GREEN = 0xFF22C55E;
    private static final int C_PANEL = 0xF2182019;
    private static final int C_LINE = 0xFF2A342D;
    private static final int C_GREEN_SOFT = 0x2422C55E; // pill badge lembut
    private static final int C_PANEL_STROKE = 0x5522C55E; // garis badge tipis

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ==== latar POLOS: warna solid flat, TANPA gambar latar ====
        FrameLayout rootF = new FrameLayout(this);
        rootF.setBackgroundColor(C_BG);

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
        // tema polos: tanpa glow di belakang judul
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

        // ==== kartu promosi POLOS (banner gambar DIHAPUS — permintaan pemilik
        // 2026-12-31 'untuk banner hapus' + 'ganti tampilan polos'): isi kartu
        // kini teks polos — pill badge, judul, fitur, pill harga, nomor WA.
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int cardRid = rid("bg_promo_card");
        if (cardRid != 0) {
            // kartu panel flat + garis tipis + padding 14dip ada di drawable
            card.setBackgroundResource(cardRid);
        } else {
            GradientDrawable fb = new GradientDrawable();
            fb.setCornerRadius(dp(16));
            fb.setColor(C_PANEL);
            fb.setStroke(dp(1), C_LINE);
            card.setBackground(fb);
            card.setPadding(dp(14), dp(14), dp(14), dp(14));
        }
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWa();
            }
        });

        // pill badge "PROMO JASA TERBATAS" (hijau lembut, tanpa glow)
        TextView badge = new TextView(this);
        badge.setText("PROMO JASA TERBATAS");
        badge.setTextColor(C_GREEN);
        badge.setTextSize(10f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setLetterSpacing(0.08f);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(999));
        badgeBg.setColor(C_GREEN_SOFT);
        badgeBg.setStroke(dp(1), C_PANEL_STROKE);
        badge.setBackground(badgeBg);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        card.addView(badge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // judul besar polos
        TextView h1 = new TextView(this);
        h1.setText("OPEN JASA WA BUSINESS");
        h1.setTextColor(C_TEXT);
        h1.setTextSize(18f);
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams h1lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        h1lp.topMargin = dp(10);
        card.addView(h1, h1lp);

        // fitur promo satu baris polos
        TextView feats = new TextView(this);
        feats.setText("AI Agent \u00b7 Nyari Siaran Bisnis \u00b7 MetaOne Max Kredit 5.000");
        feats.setTextColor(C_DIM);
        feats.setTextSize(11.5f);
        card.addView(feats, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // pill harga: Rate Jasa & Kerjain Sendiri
        LinearLayout prices = new LinearLayout(this);
        prices.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        prlp.topMargin = dp(12);
        prices.setLayoutParams(prlp);
        card.addView(prices);
        String[] priceTexts = {"Rate Jasa: Rp500.000", "Kerjain Sendiri: Rp650.000"};
        for (int i = 0; i < priceTexts.length; i++) {
            TextView price = new TextView(this);
            price.setText(priceTexts[i]);
            price.setTextColor(C_TEXT);
            price.setTextSize(11.5f);
            price.setTypeface(Typeface.DEFAULT_BOLD);
            GradientDrawable pbg = new GradientDrawable();
            pbg.setCornerRadius(dp(999));
            pbg.setColor(C_BG);
            pbg.setStroke(dp(1), C_LINE);
            price.setBackground(pbg);
            price.setPadding(dp(10), dp(6), dp(10), dp(6));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = dp(8);
            prices.addView(price, plp);
        }

        // baris nomor WA: lingkaran hijau lembut + label WHATSAPP + nomor besar
        LinearLayout waRow = new LinearLayout(this);
        waRow.setOrientation(LinearLayout.HORIZONTAL);
        waRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams wrlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        wrlp.topMargin = dp(14);
        waRow.setLayoutParams(wrlp);
        card.addView(waRow);

        FrameLayout waBadge = new FrameLayout(this);
        GradientDrawable waBg = new GradientDrawable();
        waBg.setShape(GradientDrawable.OVAL);
        waBg.setColor(C_GREEN_SOFT);
        waBadge.setBackground(waBg);
        ImageView waIcon = iconView("autoconfig_wa", dp(20), dp(20));
        if (waIcon != null) {
            waBadge.addView(waIcon, new FrameLayout.LayoutParams(
                    dp(20), dp(20), Gravity.CENTER));
        } else {
            TextView waTxt = new TextView(this);
            waTxt.setText("\uD83D\uDCAC");
            waTxt.setGravity(Gravity.CENTER);
            waTxt.setTextSize(15f);
            waBadge.addView(waTxt, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        }
        waRow.addView(waBadge, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout waCol = new LinearLayout(this);
        waCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        wclp.leftMargin = dp(12);
        waCol.setLayoutParams(wclp);
        TextView waLabel = new TextView(this);
        waLabel.setText("WHATSAPP");
        waLabel.setTextColor(C_DIM);
        waLabel.setTextSize(9.5f);
        waLabel.setTypeface(Typeface.DEFAULT_BOLD);
        waLabel.setLetterSpacing(0.12f);
        waCol.addView(waLabel);
        TextView waNumber = new TextView(this);
        waNumber.setText(NO_WA);
        waNumber.setTextColor(C_TEXT);
        waNumber.setTextSize(16f);
        waNumber.setTypeface(Typeface.DEFAULT_BOLD);
        waCol.addView(waNumber);
        waRow.addView(waCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // catatan penutup kartu
        TextView note = new TextView(this);
        note.setText("Minat? Langsung hubungi admin via WhatsApp!");
        note.setTextColor(C_DIM);
        note.setTextSize(11f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(12);
        card.addView(note, nlp);

        // ==== tombol aksi: Salin No WA (hijau polos) + Chat Admin (outline) ====
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(12);
        root.addView(row, rowLp);

        Button bCopy = new Button(this);
        bCopy.setText("\uD83D\uDCCB Salin No WA");
        bCopy.setTextColor(0xFFFFFFFF);
        bCopy.setTextSize(13f);
        bCopy.setTypeface(Typeface.DEFAULT_BOLD);
        bCopy.setAllCaps(false);
        int greenRid = rid("bg_btn_wa_green");
        if (greenRid != 0) {
            bCopy.setBackgroundResource(greenRid);
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(12));
            g.setColor(C_GREEN);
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
        bChat.setText("\uD83D\uDCAC Chat Admin");
        bChat.setTextColor(C_TEXT);
        bChat.setTextSize(13f);
        bChat.setTypeface(Typeface.DEFAULT_BOLD);
        bChat.setAllCaps(false);
        int outRid = rid("bg_btn_wa_outline");
        if (outRid != 0) {
            bChat.setBackgroundResource(outRid);
        } else {
            GradientDrawable o = new GradientDrawable();
            o.setCornerRadius(dp(12));
            o.setColor(0x00000000);
            o.setStroke(dp(1), C_LINE);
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

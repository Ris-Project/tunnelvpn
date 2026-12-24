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
import android.text.TextUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Config Otomatis APTunnel.
 * Mengambil daftar config dari admin (configs.json di GitHub) lalu menampilkannya.
 * Tap salah satu config -> membuka dialog impor bawaan aplikasi (link aptunnel://).
 * Tombol Perbarui / pembukaan layar selalu mengambil daftar terbaru dari admin,
 * jadi config baru yang ditambahkan admin otomatis muncul di sini.
 *
 * raw.githubusercontent.com sering di-reset (diblokir) oleh sebagian ISP/operator,
 * jadi pengambilan mencoba beberapa sumber (mirror) secara berurutan:
 *   1) raw.githubusercontent.com  (langsung, paling update)
 *   2) cdn.jsdelivr.net           (mirror CDN GitHub)
 *   3) api.github.com Contents    (JSON, konten base64)
 */
public class AutoConfigActivity extends Activity {

    // {url, tipe} — tipe "raw" = isi file langsung, "api" = JSON GitHub Contents
    // (param t= timestamp hanya cache-buster, diabaikan server)
    private static final String[][] SOURCES = {
        {"https://raw.githubusercontent.com/Ris-Project/tunnelvpn/main/configs/configs.json?t=", "raw"},
        {"https://cdn.jsdelivr.net/gh/Ris-Project/tunnelvpn@main/configs/configs.json?t=", "raw"},
        {"https://api.github.com/repos/Ris-Project/tunnelvpn/contents/configs/configs.json?ref=main&t=", "api"},
    };

    private static final int C_BG = 0xFF0E1116;
    private static final int C_PANEL = 0xFF171B22;
    private static final int C_TEXT = 0xFFF2F4F8;
    private static final int C_DIM = 0xFF9AA3AF;
    private static final int C_ACCENT = 0xFF2E6BFF;
    private static final int C_BADGE = 0xFF1F7A3D;

    private final Handler main = new Handler(Looper.getMainLooper());

    private LinearLayout listContainer;
    private TextView statusView;
    private TextView updatedView;
    private ProgressBar progress;
    private Button refreshButton;

    private final List<Item> items = new ArrayList<Item>();

    private static final class Item {
        String name;
        String link;
        String date;
        String note;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText("Config Otomatis");
        title.setTextColor(C_TEXT);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Daftar config resmi dari Admin APTunnel. Tap config untuk memasang. Config baru dari admin akan muncul otomatis di layar ini.");
        subtitle.setTextColor(C_DIM);
        subtitle.setTextSize(13f);
        subtitle.setPadding(0, dp(4), 0, dp(12));
        root.addView(subtitle);

        refreshButton = new Button(this);
        refreshButton.setText("Perbarui (cek config baru)");
        refreshButton.setTextColor(Color.WHITE);
        refreshButton.setTextSize(14f);
        refreshButton.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_ACCENT);
        bg.setCornerRadius(dp(12));
        refreshButton.setBackground(bg);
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
        updatedView.setPadding(0, dp(8), 0, 0);
        updatedView.setGravity(Gravity.CENTER);
        root.addView(updatedView);

        progress = new ProgressBar(this);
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

        statusView = new TextView(this);
        statusView.setTextColor(C_DIM);
        statusView.setTextSize(12f);
        statusView.setPadding(0, dp(8), 0, 0);
        statusView.setGravity(Gravity.CENTER);
        root.addView(statusView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);

        fetchList();
    }

    private int dp(int v) {
        float s = getResources().getDisplayMetrics().density;
        return Math.round(v * s);
    }

    // ---------- networking ----------

    private void fetchList() {
        setBusy(true);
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
                        if ("api".equals(SOURCES[i][1])) {
                            raw = unwrapApi(raw);
                        }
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
                            statusView.setText("Gagal mengambil daftar (" + SOURCES.length
                                    + " sumber dicoba). Cek koneksi internet; jika VPN/tunnel "
                                    + "sedang aktif coba matikan sementara lalu tap Perbarui.");
                            return;
                        }
                        try {
                            render(fBody, at, fMirror);
                        } catch (Throwable t) {
                            statusView.setText("Format daftar config tidak valid (hubungi admin).");
                        }
                    }
                });
            }
        }, "aptunnel-autoconfig").start();
    }

    /** Ambil isi JSON daftar config dari JSON Contents API GitHub (field content, base64). */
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

    private void render(String json, long at, int mirror) throws Exception {
        JSONObject o = new JSONObject(json);
        String updated = o.optString("updated", null);
        JSONArray arr = o.optJSONArray("configs");

        items.clear();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject e = arr.optJSONObject(i);
                if (e == null) continue;
                String link = e.optString("link", "").trim();
                if (TextUtils.isEmpty(link)) continue;
                Item it = new Item();
                it.link = link;
                it.name = e.optString("name", "").trim();
                if (TextUtils.isEmpty(it.name)) it.name = "Config " + (i + 1);
                it.date = e.optString("date", "").trim();
                it.note = e.optString("note", "").trim();
                items.add(it);
            }
        }

        SharedPreferences p = getSharedPreferences("aptunnel_auto", MODE_PRIVATE);
        Set<String> seen = p.getStringSet("seen", new HashSet<String>());

        updatedView.setText("Sumber: Admin APTunnel (GitHub"
                + (mirror > 1 ? " - mirror " + mirror : "")
                + ")"
                + (TextUtils.isEmpty(updated) ? "" : "  |  Diperbarui admin: " + updated));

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
            int fresh = 0;
            for (int i = 0; i < items.size(); i++) {
                final Item it = items.get(i);
                boolean isNew = !seen.contains(key(it));
                if (isNew) fresh++;
                listContainer.addView(buildRow(it, isNew),
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (fresh > 0) {
                statusView.setTextColor(0xFF7BD88F);
                statusView.setText(fresh + " config baru dari admin. Tap untuk memasang.");
            } else {
                statusView.setTextColor(C_DIM);
                statusView.setText("Semua config sudah terpasang. Tap config untuk memasang ulang.");
            }
        }

        SharedPreferences.Editor ed = p.edit();
        ed.putLong("last_check", at);
        ed.apply();
    }

    private View buildRow(final Item it, boolean isNew) {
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
        panel.setCornerRadius(dp(12));
        row.setBackground(panel);
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        name.setText(it.name);
        name.setTextColor(C_TEXT);
        name.setTextSize(15f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (isNew) {
            TextView badge = new TextView(this);
            badge.setText("BARU");
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(10f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(8), dp(2), dp(8), dp(3));
            GradientDrawable b = new GradientDrawable();
            b.setColor(C_BADGE);
            b.setCornerRadius(dp(8));
            badge.setBackground(b);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.leftMargin = dp(8);
            head.addView(badge, bp);
        }
        row.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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

        TextView open = new TextView(this);
        open.setText("Tap untuk memasang config ini");
        open.setTextColor(0xFF8FB3FF);
        open.setTextSize(12f);
        open.setPadding(0, dp(6), 0, 0);
        row.addView(open, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openConfig(it);
            }
        });

        wrap.addView(row);
        listContainer.addView(wrap, lp);
        return wrap;
    }

    private void openConfig(Item it) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(it.link));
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

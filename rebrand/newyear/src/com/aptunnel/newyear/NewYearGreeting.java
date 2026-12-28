package com.aptunnel.newyear;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Random;

/**
 * Greeting "SELAMAT MENUJU TAHUN BARU" + PETASAN BERSUARA di Beranda
 * (permintaan pemilik 2026-12-28: "add selamat menuju tahun baru
 * bergonceng petasan bersuara di beranda setiap kali di buka dan bisa di
 * on off kan lewat bot").
 *
 * CARA KERJA:
 *  - Dipanggil dari MainActivity.onCreate (patch smali) setiap aplikasi
 *    DIBUKA — sekali per proses (rotasi layar tidak mengulang).
 *  - Cek saklar lewat Bot: GET Worker admin
 *      https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/greeting
 *    -> {"petasan": true|false, "updated": "..."}.
 *    Admin mengatur lewat Bot Telegram: /petasan_on, /petasan_off,
 *    /petasan (lihat status). Hasil terakhir di-cache (kalau offline,
 *    pakai nilai cache; default ON kalau belum pernah cek).
 *  - Kalau ON: overlay penuh di atas Beranda — kembang api dianimasikan
 *    (digambar kode), teks "Selamat Menuju Tahun Baru <tahun>!", LAGU
 *    TAHUN BARU 1 MENIT (assets/lagu.ogg, gen_lagu_tahunbaru.py) + SUARA
 *    KEMBANG API (assets/petasan.ogg, gen_fireworks_sound.py).
 *  - Auto tutup 60 detik (selesai lagu), atau KETUK untuk LEWATI.
 */
public final class NewYearGreeting {

    // endpoint saklar (dikelola Bot Telegram admin)
    private static final String GREETING_URL =
            "https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/greeting?t=";
    private static final String PREFS = "aptunnel_newyear";
    private static final long SHOW_MS = 60000L;  // durasi overlay = lagu 1 menit
    private static final long START_DELAY_MS = 2200L; // tunggu Beranda siap

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean sShownThisProcess = false; // sekali per buka app
    private static MediaPlayer sPlayerSong;
    private static MediaPlayer sPlayerFx;
    private static boolean sBannerOn = false; // banner tahun baru menempel
    private static final long BANNER_RECHECK_MS = 2500L;

    private NewYearGreeting() { }

    /** Dipanggil dari MainActivity.onCreate (patch smali). */
    public static void onAppStart(final Activity act) {
        if (act == null) return;
        // notifikasi pengumuman admin (broadcast lewat Bot /announce)
        try { Announcer.check(act); } catch (Throwable ignore) { }
        if (sShownThisProcess) return;
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (act.isFinishing() || sShownThisProcess) return;
                checkThenShow(act);
            }
        }, START_DELAY_MS);
    }

    // ------------------------------------------------------- saklar bot

    private static boolean enabledFlag(Context ctx, String key) {
        // nilai cache; default ON kalau belum pernah berhasil cek
        try {
            SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            return p.getBoolean(key, true);
        } catch (Throwable t) {
            return true;
        }
    }

    private static void checkThenShow(final Activity act) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean greet = enabledFlag(act, "petasan");
                boolean banner = enabledFlag(act, "banner");
                try {
                    String body = httpGet(GREETING_URL + System.currentTimeMillis());
                    JSONObject o = new JSONObject(body);
                    greet = o.optBoolean("petasan", greet);
                    banner = o.optBoolean("banner", banner);
                    try {
                        act.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                                .edit().putBoolean("petasan", greet)
                                .putBoolean("banner", banner).apply();
                    } catch (Throwable ignore) { }
                } catch (Throwable ignore) {
                    // offline / worker mati -> pakai nilai cache (default ON)
                }
                final boolean fGreet = greet;
                final boolean fBanner = banner;
                if (!fGreet && !fBanner) return;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (act.isFinishing()) return;
                        if (fBanner) {
                            sBannerOn = true;
                            swapBanner(act);
                            // banner TETAP: dipasang ulang tiap 2.5 dtk,
                            // jadi tetap tampil walau pindah halaman /
                            // kembali ke Beranda / keluar-masuk aplikasi
                            MAIN.postDelayed(sBannerKeep, BANNER_RECHECK_MS);
                        }
                        if (fGreet && !sShownThisProcess) {
                            show(act);
                        }
                    }
                });
            }
        }, "aptunnel-greeting").start();
    }

    // ================================================== banner tahun baru
    // Saat saklar banner ON: ImageView banner Beranda (MATCH_PARENT x 140dip,
    // pasangan rebrand 'banner_aptunnel') diganti gambar 'banner_tahunbaru'
    // dan DIPASANG ULANG otomatis tiap 2.5 dtk selama proses hidup, jadi
    // banner TETAP TAHUN BARU walau pindah halaman, kembali ke Beranda,
    // atau keluar-masuk aplikasi. Saat OFF: tidak disentuh -> semula.

    private static final Runnable sBannerKeep = new Runnable() {
        @Override
        public void run() {
            if (!sBannerOn) return;
            swapBanner(null); // null: pakai activity tersimpan
            MAIN.postDelayed(sBannerKeep, BANNER_RECHECK_MS);
        }
    };
    private static Activity sBannerAct;

    private static void swapBanner(final Activity act) {
        try {
            final Activity a = (act != null) ? act : sBannerAct;
            if (a == null || a.isFinishing()) return;
            if (sBannerAct == null) sBannerAct = a;
            int newId = a.getResources().getIdentifier(
                    "banner_tahunbaru", "drawable", a.getPackageName());
            if (newId == 0) return; // build lama tanpa gambar banner
            ViewGroup content = (ViewGroup) a.getWindow().getDecorView()
                    .findViewById(android.R.id.content);
            if (content == null) return;
            java.util.ArrayList<android.widget.ImageView> imgs =
                    new java.util.ArrayList<android.widget.ImageView>();
            collectImageViews(content, imgs);
            int target = Math.round(dp(a, 140));
            int tol = dp(a, 3);
            for (int i = 0; i < imgs.size(); i++) {
                android.widget.ImageView iv = imgs.get(i);
                ViewGroup.LayoutParams lp = iv.getLayoutParams();
                if (iv.getBackground() != null && lp != null
                        && lp.width == ViewGroup.LayoutParams.MATCH_PARENT
                        && Math.abs(lp.height - target) <= tol
                        && !"aptunnel_banner_ny".equals(iv.getTag())) {
                    iv.setBackgroundResource(newId);
                    iv.setTag("aptunnel_banner_ny");
                    return;
                }
            }
        } catch (Throwable ignore) { /* banner opsional */ }
    }

    private static void collectImageViews(View v,
            java.util.ArrayList<android.widget.ImageView> out) {
        if (v instanceof android.widget.ImageView) {
            out.add((android.widget.ImageView) v);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collectImageViews(g.getChildAt(i), out);
            }
        }
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(5000);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("User-Agent", "APTunnel-Greeting");
        int code = c.getResponseCode();
        if (code != 200) throw new Exception("HTTP " + code);
        BufferedReader r = new BufferedReader(
                new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        try {
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        } finally {
            try { r.close(); } catch (Throwable ignore) { }
        }
        return b.toString();
    }

    // ============================================================ overlay

    /** Tahun target: Desember -> tahun depan; Januari..Nov -> tahun ini. */
    private static int targetYear() {
        Calendar c = Calendar.getInstance();
        int y = c.get(Calendar.YEAR);
        return (c.get(Calendar.MONTH) == Calendar.DECEMBER) ? y + 1 : y;
    }

    private static void show(final Activity act) {
        try {
            ViewGroup content = (ViewGroup) act.getWindow()
                    .getDecorView().findViewById(android.R.id.content);
            if (content == null) return;
            sShownThisProcess = true;

            final FrameLayout overlay = new FrameLayout(act);
            overlay.setBackgroundColor(0x66000000);
            overlay.setClickable(true);
            overlay.setFocusable(true);

            // kembang api + petasan (digambar kode)
            final FireworksView fireworks = new FireworksView(act);
            overlay.addView(fireworks, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));

            // kolom teks ucapan di tengah
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);

            TextView t1 = new TextView(act);
            t1.setText("\uD83C\uDF86 Selamat Menuju \uD83C\uDF86");
            t1.setTextColor(Color.WHITE);
            t1.setTextSize(24f);
            t1.setTypeface(Typeface.DEFAULT_BOLD);
            t1.setShadowLayer(20f, 0f, 0f, 0xFF2FE262);
            t1.setGravity(Gravity.CENTER);
            col.addView(t1);

            TextView t2 = new TextView(act);
            t2.setText("Tahun Baru " + targetYear() + "!");
            t2.setTextColor(0xFFFFD34D);
            t2.setTextSize(34f);
            t2.setTypeface(Typeface.DEFAULT_BOLD);
            t2.setShadowLayer(24f, 0f, 0f, 0xFFFFD34D);
            t2.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams t2lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            t2lp.topMargin = dp(act, 6);
            col.addView(t2, t2lp);

            TextView t3 = new TextView(act);
            t3.setText("APTunnel \u2022 Fast \u2022 Secure \u2022 Reliable");
            t3.setTextColor(0xFF9DFFAB);
            t3.setTextSize(13f);
            t3.setTypeface(Typeface.DEFAULT_BOLD);
            t3.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams t3lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            t3lp.topMargin = dp(act, 10);
            col.addView(t3, t3lp);

            TextView hint = new TextView(act);
            hint.setText("Ketuk untuk lewati \u25B6");
            hint.setTextColor(0xFF93C9A4);
            hint.setTextSize(11f);
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = dp(act, 22);
            col.addView(hint, hlp);

            overlay.addView(col, clp);

            // ketuk di mana saja -> tutup
            overlay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismiss(act, overlay);
                }
            });

            content.addView(overlay, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));

            // lagu tahun baru 1 menit + suara kembang api (assets/)
            playAudio(act);

            // auto tutup
            MAIN.postDelayed(new Runnable() {
                @Override
                public void run() {
                    dismiss(act, overlay);
                }
            }, SHOW_MS);
        } catch (Throwable ignore) { /* greeting opsional — jangan crash */ }
    }

    private static void playAudio(final Activity act) {
        sPlayerSong = openPlayer(act, "lagu.ogg", 1.0f);     // lagu 1 menit
        sPlayerFx = openPlayer(act, "petasan.ogg", 0.6f);    // kembang api
    }

    private static MediaPlayer openPlayer(final Activity act, String asset,
            float vol) {
        try {
            android.content.res.AssetFileDescriptor afd = act.getAssets()
                    .openFd(asset);
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(),
                    afd.getLength());
            afd.close();
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setVolume(vol, vol);
            mp.prepare();
            mp.start();
            return mp;
        } catch (Throwable t) {
            return null; // tanpa suara pun greeting tetap tampil
        }
    }

    private static void dismiss(final Activity act, final View overlay) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                try {
                    ViewGroup p = (ViewGroup) overlay.getParent();
                    if (p != null) p.removeView(overlay);
                } catch (Throwable ignore) { }
                MediaPlayer[] all = { sPlayerSong, sPlayerFx };
                sPlayerSong = null;
                sPlayerFx = null;
                for (MediaPlayer mp : all) {
                    if (mp == null) continue;
                    try {
                        mp.stop();
                        mp.release();
                    } catch (Throwable ignore) { }
                }
            }
        });
    }

    private static int dp(Context c, int d) {
        return Math.round(d * c.getResources().getDisplayMetrics().density);
    }

    // ===================================================== kembang api

    /** View animasi: burst kembang api acak + jejak petasan jatuh.
     *  Loop render via postInvalidateDelayed (~30 fps), berhenti otomatis
     *  saat view dilepas dari jendela (onDetachedFromWindow). */
    private static final class FireworksView extends View {

        private static final int[] COLORS = {
                0xFF39FF14, 0xFFFFD34D, 0xFFFF5252,
                0xFF40FFC4, 0xFFFFFFFF, 0xFF2FE262,
        };

        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Random mRnd = new Random();
        private final Handler mHandler = new Handler(Looper.getMainLooper());

        private final java.util.ArrayList<Burst> mBursts =
                new java.util.ArrayList<Burst>();
        private final java.util.ArrayList<Streak> mStreaks =
                new java.util.ArrayList<Streak>();

        private long mLastFrame;
        private long mEndAt;
        private boolean mStopped;

        private static final class Particle {
            float vx, vy;
            int color;
            float size;
        }

        private static final class Burst {
            float x, y;
            java.util.ArrayList<Particle> parts =
                    new java.util.ArrayList<Particle>();
            float age;
        }

        private static final class Streak {
            float x, y, vx, vy;   // roket NAIK: vy negatif
            int color;
            float age;
        }

        FireworksView(Context c) {
            super(c);
            long now = android.os.SystemClock.uptimeMillis();
            mLastFrame = now;
            mEndAt = now + SHOW_MS;
        }

        private void spawnBurstAt(float bx, float by) {
            Burst b = new Burst();
            b.x = bx;
            b.y = by;
            int n = 26 + mRnd.nextInt(14);
            float speed = Math.max(getWidth(), getHeight()) * 0.0016f
                    * (0.8f + mRnd.nextFloat() * 0.6f);
            int color = COLORS[mRnd.nextInt(COLORS.length)];
            for (int i = 0; i < n; i++) {
                Particle p = new Particle();
                double ang = (Math.PI * 2 * i) / n + mRnd.nextDouble() * 0.2;
                float sp = speed * (0.55f + mRnd.nextFloat() * 0.75f);
                p.vx = (float) Math.cos(ang) * sp;
                p.vy = (float) Math.sin(ang) * sp;
                p.color = (mRnd.nextInt(4) == 0) ? Color.WHITE : color;
                p.size = 2.5f + mRnd.nextFloat() * 2.5f;
                b.parts.add(p);
            }
            mBursts.add(b);
        }

        /** Roket kembang api: melesat NAIK dari bawah, lalu meledak di puncak. */
        private void spawnStreak() {
            Streak s = new Streak();
            s.x = (float) (getWidth() * (0.08 + mRnd.nextDouble() * 0.84));
            s.y = getHeight() + dp(getContext(), 8);
            s.vx = (mRnd.nextFloat() - 0.5f) * dp(getContext(), 60);
            s.vy = -(dp(getContext(), 620) + mRnd.nextInt(dp(getContext(), 220)));
            s.color = COLORS[mRnd.nextInt(COLORS.length)];
            s.age = 0;
            mStreaks.add(s);
        }

        private final Runnable mFrame = new Runnable() {
            @Override
            public void run() {
                if (mStopped) return;
                long now = android.os.SystemClock.uptimeMillis();
                float dt = Math.min(0.05f, (now - mLastFrame) / 1000f);
                mLastFrame = now;
                // roket baru tiap ~0.3s (melesat NAIK dari bawah)
                if (now < mEndAt && mStreaks.size() < 7 && mRnd.nextInt(8) == 0) {
                    spawnStreak();
                }
                // umur
                for (int i = mBursts.size() - 1; i >= 0; i--) {
                    Burst b = mBursts.get(i);
                    b.age += dt;
                    if (b.age > 1.6f) mBursts.remove(i);
                }
                float g2 = dp(getContext(), 500); // gravitasi utk roket naik
                for (int i = mStreaks.size() - 1; i >= 0; i--) {
                    Streak s = mStreaks.get(i);
                    s.age += dt;
                    s.x += s.vx * dt;
                    s.y += s.vy * dt;
                    s.vy += g2 * dt;           // melambat saat naik
                    // puncak: kecepatan hampir habis -> MELEDAK
                    if (s.vy > -dp(getContext(), 70) || s.y < dp(getContext(), 40)
                            || s.age > 2.2f) {
                        spawnBurstAt(s.x, s.y);
                        mStreaks.remove(i);
                    }
                }
                invalidate();
                mHandler.postDelayed(this, 33);
            }
        };

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            mStopped = false;
            mLastFrame = android.os.SystemClock.uptimeMillis();
            mHandler.post(mFrame);
        }

        @Override
        protected void onDetachedFromWindow() {
            mStopped = true;
            mHandler.removeCallbacks(mFrame);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float g = dp(getContext(), 420); // gravitasi px/s^2
            // burst
            for (int bi = 0; bi < mBursts.size(); bi++) {
                Burst b = mBursts.get(bi);
                float life = 1.6f;
                for (int pi = 0; pi < b.parts.size(); pi++) {
                    Particle p = b.parts.get(pi);
                    float t = b.age;
                    float px = b.x + p.vx * t;
                    float py = b.y + p.vy * t + 0.5f * g * t * t;
                    float a = 1f - (t / life);
                    if (a <= 0) continue;
                    mPaint.setColor(p.color);
                    mPaint.setAlpha((int) (a * 255));
                    canvas.drawCircle(px, py, p.size * (0.6f + a), mPaint);
                }
                // kilat pusat burst di awal
                if (b.age < 0.18f) {
                    mPaint.setColor(Color.WHITE);
                    mPaint.setAlpha((int) (255 * (1f - b.age / 0.18f)));
                    canvas.drawCircle(b.x, b.y, dp(getContext(), 10) * (1f - b.age / 0.18f), mPaint);
                }
            }
            // roket naik: jejak di bawah roket + percik
            for (int si = 0; si < mStreaks.size(); si++) {
                Streak s = mStreaks.get(si);
                float a = 1f - (s.age / 2.2f);
                mPaint.setColor(s.color);
                mPaint.setAlpha((int) (a * 230));
                mPaint.setStrokeWidth(dp(getContext(), 3));
                float len = dp(getContext(), 20);
                canvas.drawLine(s.x, s.y + len, s.x, s.y, mPaint);
                // percik kecil di ekor (di bawah roket)
                mPaint.setAlpha((int) (a * 150));
                for (int k = 1; k <= 4; k++) {
                    float yy = s.y + len + k * dp(getContext(), 9);
                    if (yy < getHeight()) {
                        canvas.drawCircle(s.x + (mRnd.nextFloat() - 0.5f) * dp(getContext(), 7),
                                yy, 1.8f, mPaint);
                    }
                }
                // kepala roket menyala
                mPaint.setAlpha((int) (a * 255));
                mPaint.setColor(Color.WHITE);
                canvas.drawCircle(s.x, s.y, dp(getContext(), 3), mPaint);
            }
            mPaint.setAlpha(255);
        }
    }
}

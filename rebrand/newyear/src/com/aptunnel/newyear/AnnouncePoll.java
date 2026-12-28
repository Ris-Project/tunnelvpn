package com.aptunnel.newyear;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;

/**
 * PENGUMUMAN ADMIN -> NOTIFIKASI BAHKAN SAAT APLIKASI TIDAK DIBUKA
 * (permintaan pemilik 2026-12-28: "pake nada juga dan walau pun tidak
 * buka aplikasi bc tetep terkirim di notif").
 *
 * Sebelumnya Announcer hanya dicek saat MainActivity.onCreate, jadi
 * pengumuman baru sampai kalau user kebetulan membuka aplikasi. Sekarang:
 *
 * CARA KERJA (rantai alarm, tahan Doze, tanpa FCM):
 *  - AlarmManager.setAndAllowWhileIdle(ELAPSED_REALTIME_WAKEUP) tiap
 *    POLL_MS (10 menit) memanggil receiver ini. Saat menyala:
 *      1. GET Worker admin /announce (thread via goAsync, wajib selesai
 *         < ~10 dtk; timeout HTTP 4+5 dtk)
 *      2. Ada pengumuman yang belum pernah ditampilkan (beda timestamp
 *         dengan "last" di prefs aptunnel_announce — dedup SAMA dengan
 *         Announcer saat app dibuka, jadi tidak dobel) -> tampilkan
 *         NOTIFIKASI + NADA (channel suara default + getar + lampu).
 *      3. Pasang alarm BERIKUTNYA (rantai jalan terus sendiri).
 *  - android.intent.action.BOOT_COMPLETED: rantai dipasang lagi setelah
 *    HP restart + cek langsung sekali.
 *  - App dibuka: Announcer.check() -> AnnouncePoll.ensureScheduled()
 *    memasang ulang alarm (jadi rantai tetap hidup walau receiver
 *    pernah dimatikan sistem, mis. force-stop).
 *  - Tidak butuh SCHEDULE_EXACT_ALARM (setAndAllowWhileIdle bebas
 *    permission khusus; di Doze dibatasi ~1x/15 mnt per app, aman).
 */
public final class AnnouncePoll extends BroadcastReceiver {

    public static final String ACTION_POLL = "com.aptunnel.action.ANNOUNCE_POLL";
    /** interval cek pengumuman di background: 10 menit */
    private static final long POLL_MS = 10L * 60L * 1000L;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        final Context c = ctx.getApplicationContext();
        final String action = (intent != null && intent.getAction() != null)
                ? intent.getAction() : ACTION_POLL;
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // boot / tick / app dibuka: pastikan alarm terpasang
                    scheduleNext(c);
                    // cek langsung (walau baru saja boot — kalau internet
                    // belum siap, fetch gagal diam dan menunggu tick berikut)
                    String[] ann = null;
                    try { ann = Announcer.fetchAnnouncement(); }
                    catch (Throwable ignore) { } // offline -> nanti tick lagi
                    if (ann != null) {
                        String updated = (ann[1] == null) ? ann[0] : ann[1];
                        if (!updated.equals(Announcer.lastShown(c))) {
                            Announcer.markShown(c, updated);
                            Announcer.postNotification(c, ann[0]);
                        }
                    }
                } catch (Throwable ignore) {
                    // poll opsional — jangan crash receiver
                } finally {
                    try { pr.finish(); } catch (Throwable ignore) { }
                }
            }
        }, "aptunnel-poll").start();
    }

    /** Pastikan rantai alarm poll terpasang (app dibuka / boot). */
    public static void ensureScheduled(Context ctx) {
        try {
            if (ctx != null) scheduleNext(ctx.getApplicationContext());
        } catch (Throwable ignore) { }
    }

    /** Pasang alarm tick berikutnya (idempoten: PI sama di-update). */
    private static void scheduleNext(Context c) {
        try {
            AlarmManager am = (AlarmManager)
                    c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            long at = SystemClock.elapsedRealtime() + POLL_MS;
            // WAKEUP + allowWhileIdle: menyala walau HP tidur/Doze, tanpa
            // permission SCHEDULE_EXACT_ALARM (Android 12+ aman).
            am.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pollPI(c));
        } catch (Throwable ignore) { }
    }

    private static PendingIntent pollPI(Context c) {
        Intent in = new Intent(c, AnnouncePoll.class).setAction(ACTION_POLL);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 0, in, flags);
    }
}

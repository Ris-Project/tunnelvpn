package com.oneftunnel.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlin.concurrent.thread

/**
 * VpnService lengkap: bikin TUN via establish(), jalankan engine (SSH/Xray)
 * yang menyediakan SOCKS5 lokal, lalu serahkan fd TUN ke hev-socks5-tunnel
 * (tun2socks). Semua socket aplikasi sendiri di-exclude dari VPN lewat
 * addDisallowedApplication(uid) sehingga tidak terjadi routing loop.
 */
class TunnelVpnService : VpnService() {

    companion object {
        private const val TAG = "1FTunnel"
        const val ACTION_CONNECT = "com.oneftunnel.app.action.CONNECT"
        const val ACTION_DISCONNECT = "com.oneftunnel.app.action.DISCONNECT"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val ACTION_STATUS = "com.oneftunnel.app.action.STATUS"
        const val EXTRA_STATE = "state"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_LOG = "log"

        const val STATE_DISCONNECTED = "DISCONNECTED"
        const val STATE_CONNECTING = "CONNECTING"
        const val STATE_CONNECTED = "CONNECTED"
        const val STATE_DISCONNECTING = "DISCONNECTING"
        const val STATE_ERROR = "ERROR"

        @Volatile var currentState: String = STATE_DISCONNECTED
            private set
        @Volatile var currentMessage: String = ""
            private set

        fun fmtBytes(b: Long): String {
            val kb = b / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> "%.2f GB".format(gb)
                mb >= 1.0 -> "%.1f MB".format(mb)
                kb >= 1.0 -> "%.0f KB".format(kb)
                else -> "$b B"
            }
        }
    }

    private var engine: Engine? = null
    private var tunFd: Int = -1
    private var monitor: Thread? = null
    private var workThread: Thread? = null
    @Volatile private var cleaningUp = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground("Menghubungkan…")
        when (intent?.action) {
            ACTION_CONNECT -> {
                val profile = ProfileStore.find(this, intent.getStringExtra(EXTRA_PROFILE_ID))
                if (profile == null) {
                    fail("Profil tidak ditemukan")
                    return START_NOT_STICKY
                }
                workThread?.interrupt()
                workThread = thread(name = "tunnel-work") { connectInternal(profile) }
            }
            ACTION_DISCONNECT -> thread(name = "tunnel-stop") { disconnect() }
        }
        return START_NOT_STICKY
    }

    private fun connectInternal(p: TunnelProfile) {
        if (currentState != STATE_DISCONNECTED) disconnectInternal(finalState = STATE_DISCONNECTED)
        setState(STATE_CONNECTING, "Menyiapkan ${p.name} …")
        cleaningUp = false
        try {
            if (p.protocol == Protocol.SLOWDNS)
                throw UnsupportedOperationException(
                    "SlowDNS: entry point libdnstt belum dipulihkan (fase rekonstruksi berikutnya)"
                )

            val eng: Engine = when (p.protocol) {
                Protocol.SSH -> SshEngine(p) { logLine(it) }
                else -> XrayEngine(p, this) { logLine(it) }
            }
            eng.start()
            // Work thread lama / disconnect selama start: jangan lanjut
            if (cleaningUp || currentState != STATE_CONNECTING) {
                runCatching { eng.stop() }
                return
            }

            val builder = Builder()
                .addAddress(HevTunnel.VPN_IPV4, 32)
                .addAddress(HevTunnel.VPN_IPV6, 128)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .setMtu(HevTunnel.MTU)
                // mapdns: DNS palsu yang dijawab hev lewat SOCKS5-TCP (butuh di SSH mode)
                .addDnsServer(HevTunnel.MAPDNS_ADDR)
                .addDnsServer("8.8.8.8")
                // Semua trafik aplikasi ini bypass VPN -> socket SSH/Xray tidak loop
                .addDisallowedApplication(applicationInfo.uid)
                .setSession("1FTunnel")
            val vpn = builder.establish()
                ?: throw IllegalStateException("establish() null — izin VPN dicabut atau kosong")
            tunFd = vpn.detachFd()

            val socksPort = eng.localSocksPort
            logLine("hev: mulai tun2socks (fd=$tunFd, socks=127.0.0.1:$socksPort)")
            val configFile = java.io.File(cacheDir, "hev-config.yaml")
            val ok = HevTunnel.start(configFile, socksPort, tunFd) { logLine(it) }
            if (!ok) throw IllegalStateException("hev tun2socks gagal start (semua varian config dicoba)")
            if (cleaningUp) { // disconnect/prepare terjadi saat hev start
                HevTunnel.stop()
                runCatching { eng.stop() }
                return
            }

            engine = eng
            setState(STATE_CONNECTED, "Terhubung: ${p.name}")
            monitor = thread(name = "tunnel-monitor") { monitorLoop() }
        } catch (e: InterruptedException) {
            disconnectInternal(finalState = STATE_DISCONNECTED)
        } catch (e: Exception) {
            Log.e(TAG, "connect failed", e)
            logLine("ERROR: ${e.message ?: e.javaClass.simpleName}")
            fail(e.message ?: "gagal membuat tunnel")
        }
    }

    private fun monitorLoop() {
        var deadCount = 0
        while (currentState == STATE_CONNECTED) {
            try {
                Thread.sleep(2000)
            } catch (_: InterruptedException) {
                return
            }
            val running = HevTunnel.isRunning()
            if (running) deadCount = 0 else deadCount++
            if (deadCount >= 3) {
                logLine("hev: tunnel mati terdeteksi")
                fail("tunnel berhenti tidak terduga")
                return
            }
            val stats = HevTunnel.stats()
            if (stats != null && stats.size >= 4) {
                val text = "Terhubung • ↓ ${fmtBytes(stats[3])}  ↑ ${fmtBytes(stats[1])}"
                startAsForeground(text)
            }
        }
    }

    private fun disconnectInternal(finalState: String, message: String = "") {
        if (cleaningUp) return
        cleaningUp = true
        setState(STATE_DISCONNECTING, "Memutus …")
        HevTunnel.stop()
        runCatching { engine?.stop() }
        engine = null
        val fd = tunFd
        tunFd = -1
        if (fd >= 0) runCatching { ParcelFileDescriptor.adoptFd(fd).close() }
        runCatching { monitor?.interrupt() }
        monitor = null
        stopForeground(true)
        stopSelf()
        setState(finalState, message)
    }

    private fun disconnect() = disconnectInternal(finalState = STATE_DISCONNECTED)

    private fun fail(msg: String) = disconnectInternal(finalState = STATE_ERROR, message = msg)

    override fun onRevoke() {
        logLine("VPN dicabut oleh sistem")
        fail("VPN dicabut oleh sistem")
    }

    override fun onDestroy() {
        if (currentState == STATE_CONNECTED || currentState == STATE_CONNECTING)
            disconnectInternal(finalState = STATE_DISCONNECTED)
        super.onDestroy()
    }

    // ---------- UI plumbing ----------

    private fun setState(state: String, message: String) {
        currentState = state
        currentMessage = message
        val i = Intent(ACTION_STATUS).setPackage(packageName)
            .putExtra(EXTRA_STATE, state)
            .putExtra(EXTRA_MESSAGE, message)
        sendBroadcast(i)
    }

    private fun logLine(line: String) {
        Log.d("1FTunnel", line)
        val i = Intent(ACTION_STATUS).setPackage(packageName)
            .putExtra(EXTRA_LOG, line)
        sendBroadcast(i)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("tunnel", "Status VPN", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun startAsForeground(text: String) {
        val b: Notification.Builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, "tunnel")
        } else {
            Notification.Builder(this)
        }
        val n = b.setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("1FTunnel")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }
}

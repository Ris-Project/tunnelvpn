package com.oneftunnel.app

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.oneftunnel.app.TunnelVpnService.Companion.ACTION_CONNECT
import com.oneftunnel.app.TunnelVpnService.Companion.ACTION_DISCONNECT
import com.oneftunnel.app.TunnelVpnService.Companion.ACTION_STATUS
import com.oneftunnel.app.TunnelVpnService.Companion.EXTRA_LOG
import com.oneftunnel.app.TunnelVpnService.Companion.EXTRA_MESSAGE
import com.oneftunnel.app.TunnelVpnService.Companion.EXTRA_PROFILE_ID
import com.oneftunnel.app.TunnelVpnService.Companion.EXTRA_STATE

/**
 * UI utama rekonstruksi fase 2: daftar profil, pilih, connect/disconnect,
 * status + trafik, dan log. Semua dibangun programatik (mengikuti gaya starter).
 */
class MainActivity : Activity() {

    companion object {
        private const val REQ_VPN = 41
        private const val REQ_NOTIF = 42
        private const val MAX_LOG_LINES = 120
    }

    private lateinit var listContainer: LinearLayout
    private lateinit var statusPill: TextView
    private lateinit var bigBtn: Button
    private lateinit var messageView: TextView
    private lateinit var trafficView: TextView
    private lateinit var logView: TextView

    private val profiles = mutableListOf<TunnelProfile>()
    private var selectedId: String? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, i: Intent?) {
            i ?: return
            i.getStringExtra(EXTRA_LOG)?.let { appendLog(it) }
            val msg = i.getStringExtra(EXTRA_MESSAGE)
            if (msg != null) messageView.text = msg
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        loadProfiles()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
    }

    override fun onResume() {
        super.onResume()
        loadProfiles()
        ContextCompat.registerReceiver(this, receiver, IntentFilter(ACTION_STATUS),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        render()
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(receiver) }
    }

    // ---------- UI build ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(16))
        }

        root.addView(TextView(this).apply {
            text = "1FTunnel"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
        })

        statusPill = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(4), dp(12), dp(4))
        }
        root.addView(statusPill, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        messageView = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(8), 0, 0)
        }
        root.addView(messageView)

        trafficView = TextView(this).apply {
            textSize = 12f
            setTypeface(Typeface.MONOSPACE)
            setPadding(0, dp(4), 0, 0)
        }
        root.addView(trafficView)

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(listContainer) },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) })

        logView = TextView(this).apply {
            textSize = 11f
            setTypeface(Typeface.MONOSPACE)
            maxLines = 8
            setBackgroundColor(Color.rgb(245, 245, 245))
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        root.addView(logView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(Button(this).apply {
            text = "+ Tambah profil"
            setOnClickListener { startActivity(Intent(this@MainActivity, EditProfileActivity::class.java)) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        bigBtn = Button(this).apply {
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setOnClickListener { onBigButton() }
        }
        root.addView(bigBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8) })

        return root
    }

    private fun appendLog(line: String) {
        val t = logView.text.toString()
        val lines = (t + "\n" + line).split("\n")
        logView.text = lines.takeLast(MAX_LOG_LINES).joinToString("\n")
        // Update trafik dari pesan notifikasi juga dicerminkan di trafficView
        if (line.startsWith("__TRAFFIC__")) trafficView.text = line.removePrefix("__TRAFFIC__")
    }

    // ---------- Profil ----------

    private fun loadProfiles() {
        profiles.clear()
        profiles.addAll(ProfileStore.load(this))
        if (selectedId == null) selectedId = profiles.firstOrNull()?.id
        renderProfiles()
        render()
    }

    private fun renderProfiles() {
        listContainer.removeAllViews()
        if (profiles.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "Belum ada profil.\nTambahkan profil SSH / VMess / VLESS / Trojan untuk mulai."
                textSize = 14f
                setPadding(0, dp(24), 0, dp(24))
            })
            return
        }
        profiles.forEach { p ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setBackgroundColor(
                    if (p.id == selectedId) Color.rgb(227, 242, 253) else Color.rgb(248, 248, 248))
                setOnClickListener {
                    selectedId = p.id
                    renderProfiles()
                    render()
                }
            }
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(TextView(this).apply {
                text = p.name
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
            })
            texts.addView(TextView(this).apply {
                text = "${p.protocol.name} • ${p.host}:${p.port}"
                textSize = 12f
            })
            row.addView(texts, LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(this).apply {
                text = "✎"
                setOnClickListener { v ->
                    v.isClickable = false
                    startActivity(Intent(this@MainActivity, EditProfileActivity::class.java)
                        .putExtra("id", p.id))
                }
            })
            listContainer.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            })
        }
    }

    // ---------- Status & tombol ----------

    private fun render() {
        val st = TunnelVpnService.currentState
        val (label, color) = when (st) {
            TunnelVpnService.STATE_CONNECTED -> "TERHUBUNG" to Color.rgb(27, 94, 32)
            TunnelVpnService.STATE_CONNECTING -> "MENGHUBUNGKAN" to Color.rgb(230, 81, 0)
            TunnelVpnService.STATE_DISCONNECTING -> "MEMUTUS" to Color.rgb(69, 90, 100)
            TunnelVpnService.STATE_ERROR -> "ERROR" to Color.rgb(183, 28, 28)
            else -> "TERPUTUS" to Color.rgb(96, 125, 139)
        }
        statusPill.text = label
        statusPill.setBackgroundColor(color)

        val busy = st == TunnelVpnService.STATE_CONNECTING || st == TunnelVpnService.STATE_CONNECTED ||
            st == TunnelVpnService.STATE_DISCONNECTING
        bigBtn.text = if (busy) "STOP" else "MULAI (tap profil dulu)"
        bigBtn.isEnabled = if (busy) true else selectedId != null

        // Trafik dari stats native bila terhubung (jangan sentuh native saat app start biasa)
        if (st == TunnelVpnService.STATE_CONNECTED) {
            val stats = runCatching { HevTunnel.stats() }.getOrNull()
            if (stats != null && stats.size >= 4)
                trafficView.text = "↓ ${TunnelVpnService.fmtBytes(stats[3])}   ↑ ${TunnelVpnService.fmtBytes(stats[1])}"
            else trafficView.text = ""
        } else trafficView.text = ""
    }

    private fun onBigButton() {
        val st = TunnelVpnService.currentState
        val busy = st == TunnelVpnService.STATE_CONNECTING || st == TunnelVpnService.STATE_CONNECTED ||
            st == TunnelVpnService.STATE_DISCONNECTING
        if (busy) {
            startService(Intent(this, TunnelVpnService::class.java).setAction(ACTION_DISCONNECT))
            return
        }
        val p = profiles.firstOrNull { it.id == selectedId } ?: return
        if (p.protocol == Protocol.SLOWDNS) {
            appendLog("SlowDNS belum diimplementasi pada fase ini — pakai SSH/VMess/VLESS/Trojan.")
            return
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            startActivityForResult(prepare, REQ_VPN)
        } else {
            launchConnect(p.id)
        }
    }

    private fun launchConnect(id: String) {
        val i = Intent(this, TunnelVpnService::class.java)
            .setAction(ACTION_CONNECT)
            .putExtra(EXTRA_PROFILE_ID, id)
        ContextCompat.startForegroundService(this, i)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_VPN) {
            if (resultCode == RESULT_OK) selectedId?.let { launchConnect(it) }
            else appendLog("Izin VPN ditolak — tidak bisa memulai tunnel.")
        }
    }
}

package com.oneftunnel.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Engine VMess/VLESS/Trojan: menjalankan libxray.so (executable Xray-core yang
 * diekstrak dari APK asli) sebagai proses dengan config JSON dinamis, lalu
 * memakai inbound SOCKS5-nya sebagai upstream hev-socks5-tunnel.
 * Pola yang sama dipakai v2rayNG untuk menjalankan Xray di Android.
 */
class XrayEngine(
    private val p: TunnelProfile,
    private val ctx: Context,
    private val log: (String) -> Unit
) : Engine {
    private val workDir = File(ctx.cacheDir, "xray").apply { mkdirs() }
    private var proc: Process? = null
    override var localSocksPort: Int = 0
        private set

    override fun start() {
        val port = pickPort()
        val file = File(workDir, "cfg-${p.id}.json").also { it.writeText(buildConfig(port)) }
        val exe = File(ctx.applicationInfo.nativeLibraryDir, "libxray.so")
        if (!exe.exists()) throw IllegalStateException("libxray.so tidak ditemukan di nativeLibraryDir")

        // Resolusi domain dilakukan SEBELUM TUN naik; config memakai IP agar
        // Xray tidak perlu DNS internal. SNI tetap memakai domain.
        val ip = runCatching { InetAddress.getByName(p.host).hostAddress }.getOrNull() ?: p.host
        if (ip != p.host) file.writeText(buildConfig(port, ip))

        log("Xray: menjalankan ${exe.name} untuk ${p.protocol.name} $ip:${p.port} ...")
        val pr = ProcessBuilder(exe.absolutePath, "run", "-c", file.absolutePath, "-format", "json")
            .redirectErrorStream(true)
            .start()
        proc = pr
        thread(name = "xray-log", isDaemon = true) {
            try {
                pr.inputStream.bufferedReader().forEachLine { line -> log("xray: $line") }
            } catch (_: Exception) { }
        }
        waitPort(port, 20000)
        localSocksPort = port
        log("Xray: inbound SOCKS5 aktif di 127.0.0.1:$port")
    }

    override fun stop() {
        runCatching { proc?.destroy() }
        proc = null
    }

    private fun pickPort(): Int =
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }

    private fun waitPort(port: Int, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (proc?.isAlive != true)
                throw IllegalStateException("proses xray keluar lebih awal (lihat log)")
            try {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 500) }
                return
            } catch (_: Exception) { }
            Thread.sleep(300)
        }
        throw IllegalStateException("port xray $port tidak kunjung aktif (timeout)")
    }

    private fun buildConfig(port: Int, host: String = p.host): String {
        val inbound = JSONObject()
            .put("listen", "127.0.0.1")
            .put("port", port)
            .put("protocol", "socks")
            .put("settings", JSONObject().put("udp", true))
            .put("sniffing", JSONObject().put("enabled", true)
                .put("destOverride", JSONArray(listOf("http", "tls"))))

        val outbound = JSONObject()
        when (p.protocol) {
            Protocol.VMESS, Protocol.VLESS -> {
                val user = if (p.protocol == Protocol.VMESS)
                    JSONObject().put("id", p.uuid ?: "").put("alterId", 0).put("security", "auto")
                else
                    JSONObject().put("id", p.uuid ?: "").put("encryption", "none")
                outbound.put("protocol", p.protocol.name.lowercase())
                outbound.put("settings", JSONObject().put("vnext", JSONArray().put(
                    JSONObject()
                        .put("address", host)
                        .put("port", p.port)
                        .put("users", JSONArray().put(user)))))
            }
            Protocol.TROJAN -> {
                outbound.put("protocol", "trojan")
                outbound.put("settings", JSONObject().put("servers", JSONArray().put(
                    JSONObject()
                        .put("address", host)
                        .put("port", p.port)
                        .put("password", p.password ?: ""))))
            }
            else -> throw IllegalArgumentException("Protokol ${p.protocol} tidak memakai engine Xray")
        }

        val stream = JSONObject()
        if (!p.wsPath.isNullOrEmpty()) stream.put("network", "ws") else stream.put("network", "tcp")
        if (p.tls) {
            stream.put("security", "tls")
            stream.put("tlsSettings", JSONObject()
                .put("serverName", p.sni?.takeIf { it.isNotEmpty() } ?: p.host)
                .put("allowInsecure", true))
        } else {
            stream.put("security", "none")
        }
        if (!p.wsPath.isNullOrEmpty()) {
            val ws = JSONObject().put("path", p.wsPath)
            if (!p.sni.isNullOrEmpty()) ws.put("headers", JSONObject().put("Host", p.sni))
            stream.put("wsSettings", ws)
        }
        outbound.put("streamSettings", stream)

        val root = JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("inbounds", JSONArray().put(inbound))
            .put("outbounds", JSONArray()
                .put(outbound)
                .put(JSONObject().put("protocol", "freedom")))
        return root.toString()
    }
}

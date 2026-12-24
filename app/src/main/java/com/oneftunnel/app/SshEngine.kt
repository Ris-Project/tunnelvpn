package com.oneftunnel.app

import com.jcraft.jsch.JSch
import com.jcraft.jsch.ChannelDirectTCPIP
import com.jcraft.jsch.Session

/**
 * Engine SSH: sesi JSch (paket kom.github.mwiede:jsch — API identik dengan JSch
 * yang dipakai APK asli) + SOCKS5 lokal via Socks5Server di atas direct-tcpip.
 */
class SshEngine(
    private val p: TunnelProfile,
    private val log: (String) -> Unit
) : Engine {
    private var session: Session? = null
    private var socks: Socks5Server? = null
    override var localSocksPort: Int = 0
        private set

    override fun start() {
        val user = p.username ?: ""
        val port = if (p.port in 1..65535) p.port else 22
        val s = JSch().getSession(user, p.host, port)
        s.setPassword(p.password ?: "")
        s.setConfig("StrictHostKeyChecking", "no")
        s.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        s.setServerAliveInterval(15000)
        s.setServerAliveCountMax(3)
        log("SSH: menghubungi $user@${p.host}:$port ...")
        s.connect(20000)
        log("SSH: tersambung.")
        session = s

        val server = Socks5Server({ host, rport ->
            val ch = s.openChannel("direct-tcpip") as ChannelDirectTCPIP
            ch.setHost(host)
            ch.setPort(rport)
            ch.connect(15000)
            val ins = ch.inputStream ?: throw IllegalStateException("stream channel null")
            val outs = ch.outputStream
            ins to outs
        }, log)
        localSocksPort = server.start()
        socks = server
        log("SOCKS5 lokal aktif di 127.0.0.1:$localSocksPort")
    }

    override fun stop() {
        socks?.stop()
        runCatching { session?.disconnect() }
    }
}

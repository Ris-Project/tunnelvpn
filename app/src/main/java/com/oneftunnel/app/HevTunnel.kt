package com.oneftunnel.app

import com.oneftunnel.app.nativebridge.HevSocks5Tunnel
import java.io.File

/**
 * Pengatur hev-socks5-tunnel (tun2socks) via bridge TProxy*.
 * Config YAML hanya memakai key yang terkonfirmasi ada di .so:
 * tunnel(mtu/ipv4/ipv6), socks5(address/port), mapdns(address/port/network/cache-size),
 * misc(log-level). Start dicoba bertahap: path+mapdns → path tanpa mapdns → YAML string,
 * karena semantik parameter String pada wrapper tidak bisa dipastikan statis.
 */
object HevTunnel {
    const val MTU = 8500
    const val VPN_IPV4 = "198.18.0.1"
    const val VPN_IPV6 = "fc00::1"

    /** Address DNS palsu yang di-intercept mapdns (harus di dalam MAPDNS_NETWORK). */
    const val MAPDNS_ADDR = "10.111.222.22"
    const val MAPDNS_NETWORK = "10.111.222.0/24"

    fun yaml(socksPort: Int, withMapDns: Boolean): String = buildString {
        append("tunnel:\n")
        append("  mtu: $MTU\n")
        append("  ipv4: '$VPN_IPV4'\n")
        append("  ipv6: '$VPN_IPV6'\n")
        append("socks5:\n")
        append("  address: '127.0.0.1'\n")
        append("  port: $socksPort\n")
        if (withMapDns) {
            append("mapdns:\n")
            append("  address: '$MAPDNS_ADDR'\n")
            append("  port: 53\n")
            append("  network: '$MAPDNS_NETWORK'\n")
            append("  cache-size: 1000\n")
        }
        append("misc:\n")
        append("  log-level: 'warn'\n")
    }

    /** Coba start dengan beberapa varian config; return true hanya jika hev benar-benar jalan. */
    fun start(configFile: File, socksPort: Int, tunFd: Int, log: (String) -> Unit): Boolean {
        val variants = listOf(
            yaml(socksPort, withMapDns = true),
            yaml(socksPort, withMapDns = false)
        )
        for (content in variants) {
            configFile.writeText(content)
            val started = runCatching { HevSocks5Tunnel.TProxyStartService(configFile.absolutePath, tunFd) }
                .onFailure { log("hev: TProxyStartService(path) error: ${it.message}") }
                .getOrDefault(false)
            Thread.sleep(1200)
            if (started && isRunning()) return true
            log("hev: varian path tidak jalan, coba varian berikutnya ...")
        }
        // Varian terakhir: YAML dikirim sebagai string
        val started = runCatching { HevSocks5Tunnel.TProxyStartService(variants[0], tunFd) }
            .onFailure { log("hev: TProxyStartService(string) error: ${it.message}") }
            .getOrDefault(false)
        Thread.sleep(1200)
        return started && isRunning()
    }

    fun isRunning(): Boolean =
        runCatching { HevSocks5Tunnel.TProxyIsRunning() }.getOrDefault(false)

    fun stats(): LongArray? =
        runCatching { HevSocks5Tunnel.TProxyGetStats() }.getOrNull()

    fun stop() {
        runCatching { HevSocks5Tunnel.TProxyStopService() }
    }
}

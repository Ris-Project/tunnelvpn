package com.oneftunnel.app.nativebridge

/**
 * JNI bridge yang TERDAFTAR di dalam `libhev-socks5-tunnel.so` (RegisterNatives
 * pada JNI_OnLoad). Nama metode, signature, dan urutannya dipulihkan dengan
 * membedah tabel relocation ELF (.data + .rela.dyn) — lihat scripts/extract_jni_names.py.
 *
 *  TProxyStartService  (Ljava/lang/String;I)Z   -> hev_socks5_tunnel_main_*(config, tunFd)
 *  TProxyStopService   ()Z
 *  TProxyIsRunning     ()Z
 *  TProxyGetStats      ()[J                     -> [txPackets, txBytes, rxPackets, rxBytes]
 *  TProxyFlowWatch     (I)I
 *
 * Semua metode HARUS memakai nama/signature persis seperti di atas.
 */
object HevSocks5Tunnel {
    init {
        // Dipanggil pertama kali saat user menekan Connect — bukan saat app launch,
        // supaya masalah native tidak pernah mengganggu UI.
        System.loadLibrary("hev-socks5-tunnel")
    }

    /** @param config path file YAML (atau YAML string) + fd TUN dari VpnService.Builder.establish() */
    external fun TProxyStartService(config: String?, tunFd: Int): Boolean

    external fun TProxyStopService(): Boolean

    external fun TProxyIsRunning(): Boolean

    /** long[] statistik trafik (txPackets, txBytes, rxPackets, rxBytes) atau null. */
    external fun TProxyGetStats(): LongArray?

    /** Flow watcher internal aplikasi asli (anti-tamper/telemetry) — tidak dipakai. */
    external fun TProxyFlowWatch(flag: Int): Int
}

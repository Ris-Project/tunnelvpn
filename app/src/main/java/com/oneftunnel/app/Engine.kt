package com.oneftunnel.app

/** Abstraksi engine tunnel lokal: menghasilkan SOCKS5 di 127.0.0.1:<port>. */
interface Engine {
    /** Port SOCKS5 lokal yang sudah aktif setelah start() sukses. */
    val localSocksPort: Int

    /** Blocking sampai SOCKS5 lokal siap; throw Exception bila gagal. */
    fun start()

    fun stop()
}

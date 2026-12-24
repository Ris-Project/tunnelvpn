package com.oneftunnel.app

/** Clean-room profile model based on fields and validation strings found in the APK DEX. */
data class TunnelProfile(
    val id: String,
    val name: String,
    val protocol: Protocol,
    val host: String,
    val port: Int,
    val username: String? = null,
    val password: String? = null,
    val uuid: String? = null,
    val sni: String? = null,
    val payload: String? = null,
    val wsPath: String? = null,
    val tls: Boolean = false
)

enum class Protocol { SSH, VMESS, VLESS, TROJAN, SLOWDNS }

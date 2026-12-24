package com.oneftunnel.app

/**
 * Library names are present in the supplied APK. JNI signatures and startup contract
 * were not recovered yet, so do not call these methods until matching native bindings
 * or the original wrapper code is reverse-engineered.
 */
object NativeEngines {
    val availableLibraries = listOf(
        "xray", "dnstt", "hev-socks5-tunnel", "oneftunnel-security"
    )

    fun loadExtractedLibraries(): List<String> = buildList {
        for (name in availableLibraries) {
            try { System.loadLibrary(name); add(name) }
            catch (_: UnsatisfiedLinkError) { /* Report missing ABI/library in diagnostics. */ }
        }
    }
}

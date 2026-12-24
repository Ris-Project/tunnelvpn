# 1FTunnel reconstruction starter

This is a **starter project**, not a recovered copy of the original source code and not yet a functional VPN app.

## What is included
- Kotlin Android project skeleton.
- `VpnService` entry-point scaffold.
- A basic tunnel profile model for SSH, VMess, VLESS, Trojan and SlowDNS.
- Native `.so` libraries extracted unchanged from the user-provided APK for ARM64 and ARMv7.
- SlowDNS license asset and APK build metadata.

## What is not complete
- Original Kotlin/Java source, original layouts, navigation and resources have not been fully decompiled.
- JNI signatures and native engine startup contract are unknown; loading the libraries alone does not make the engines work.
- SSH, Xray, SlowDNS, payload/TLS/SNI, import/export, load-balance and security flows are not wired into the app.
- Gradle build has not been tested in this environment. The app is not a production-ready replacement.

## Next reverse-engineering steps
1. Decompile `classes.dex` and `classes2.dex` with JADX to recover class and method bodies.
2. Decode the binary AndroidManifest and resources with apktool.
3. Trace `com.oneftunnel.app.nativebridge` and JNI declarations to identify native call signatures.
4. Verify native library licenses and redistribution rights before sharing/releasing an APK.
5. Implement VPN TUN lifecycle, engine process lifecycle, profile persistence and safe import/export.

## Build
Open this folder in Android Studio with JDK 17 and Android SDK 36 installed, then sync Gradle. This only builds the scaffold if dependencies and SDK are available; it does not recreate original app behavior.

## Source APK fingerprint
See `docs/APK_METADATA.txt`.

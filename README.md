# APTunnel — rebrand & reconstruction of 1FTunnel v0.7.26

Two builds live in this repo:

1. **APTunnel (rebranded original APK)** — `rebrand/` + workflow
   `build-aptunnel.yml`. The original `1FTunnel v0.7.26` APK is decompiled with
   apktool, every `1FTunnel` string (app name, notifications, User-Agent) is
   replaced with `APTunnel`, missing Material attrs are re-declared, rebuilt,
   zipaligned and signed (v1+v2) with the repo's own keystore (stored in GitHub
   Secrets). The package id stays `com.oneftunnel.app` so all engines keep working.
   Artifact name: `APTunnel-apk`.
   Extra patches applied by `rebrand/rebrand.sh`:
   - the connect-time validator (`x3/k.e(TunnelConfig)`), which pins the APK's
     signing-certificate SHA-256 to the original 1FTunnel cert and fails
     connects with `ERR Invalid config.`, is neutralized so this re-signed
     build can actually tunnel;
   - the export/import config-file validator (`x3/k.d(Z)`, `c()`) is neutralized
     as well;
   - **certificate-hash constants are re-pinned to the CI keystore**: the native
     `liboneftunnel-security.so` verifies the APK certificate *natively* (reads
     `/base.apk`, parses the APK Signing Block, SHA-256-compares the cert against
     the hardcoded hex of the original 1FTunnel cert) inside
     `NativeSecurity.encrypt/decrypt` — so before this patch, exporting or
     importing a config file always failed with `Invalid config.` even though
     the smali validators were neutralized. The workflow now computes the
     SHA-256 of the signing certificate from the keystore secret
     (`keytool -exportcert | sha256sum`) and passes it to `rebrand.sh` via
     `SIGNING_CERT_SHA256`, which replaces the 64-char hex constant in both
     ABIs of `liboneftunnel-security.so` and in `smali/x3/k.smali` (same length,
     in-place, offsets untouched). Export/import now work and community 1FTunnel
     config files/links keep decrypting;
   - the "Impor Link" placeholder shows `aptunnel://` (link parser and share
     builder still use/accept `1ftunnel://` so community config links keep
     working);
   - exported config files are now named `<config>.aptnl` (was `.1ftnl`);
     import stays MIME-based so old `.1ftnl` files keep importing;
   - the Beranda page gets a branded banner (circular APTunnel badge, globe,
     "Fast / Secure / Reliable" tagline) above the profile panel — image at
     `rebrand/icons/banner_aptunnel.png` inserted into `fragment_home.xml`;
   - the config-note HTML template ("Config by 1FTunnel") becomes a two-line
     note rendered in the WebView:
     `Config by APTunnel Version <versionName>` / `All Rights Reserved © 2026`
     — the version is read from `apktool.yml` at build time, so it always
     follows the APK version. Because notes are stored as full HTML *inside
     each config*, old configs would keep showing the old text:
     `TunnelConfig.getMessage()` is patched with a regex
     (`(?s)<h3>Config by.*?</h3>` → new note) that transparently upgrades
     EVERY old note variant — original 1FTunnel, first rebrand, previous
     1-line format, community oddities (extra symbols, nested tags) — on
     every read (display, editor, export), so existing configs show the new
     note without recreating them. Verified with JVM unit tests
     (`scripts/NoteRegexTest.java`). Since that changes the JSON
     serialization,
     `TunnelConfig.getChecksum()` is patched to return `null` so the
     import-time checksum validation ("Config checksum does not match") always
     passes and community configs keep importing; all other validations (UUID,
     name, ports, …) still run;
   - the launcher icon is replaced with the generated APTunnel logo at every
     density (`drawable-mdpi`…`drawable-xxxhdpi`, 48–192 px, plus the nodpi
     fallback) — if a phone still shows the old icon after updating, uninstall
     the app first and reinstall (launcher icon cache), or reboot;
   - `versionCode` is now unique and monotonically increasing per build
     (CI: `152 + GITHUB_RUN_NUMBER`, e.g. 160, 161, …; local fallback: base
     +1). Previously every build was versionCode 153, which made new files
     indistinguishable from old ones on a phone — check `versionCode` in
     Settings → Apps to verify which build is installed.
2. **APTunnel (Recon)** — the clean-room Kotlin reconstruction (`app/`), also
   renamed to APTunnel. Its separate CI workflow was removed — only the
   `build-aptunnel.yml` workflow builds in CI now.

Original app copyright belongs to its developer; the APK here is for personal
use/study. See `docs/APK_METADATA.txt` for the source fingerprint.

## Reconstruction (APTunnel Recon)

Clean-room reconstruction of 1FTunnel v0.7.26. Phase 2 wires a **real tunneling
stack** around the native libraries extracted from the original APK. This is
still not the original source code, but the app is now a functional VPN client
skeleton.

## What is wired now
- **Profile management UI** — add/edit/select SSH, VMess, VLESS, Trojan profiles
  (host, port, user, password, UUID, SNI, payload, WS path, TLS), stored locally.
- **SSH engine** — JSch session + minimal SOCKS5 (CONNECT) server built on
  `direct-tcpip` channels, as upstream for tun2socks.
- **Xray engine** — `libxray.so` (full Xray-core CLI binary) executed with a
  generated config (VMess/VLESS/Trojan, TLS, WebSocket), SOCKS5 inbound local.
- **tun2socks** — `libhev-socks5-tunnel.so` started through the JNI bridge
  **registered inside the library itself** (recovered by ELF relocation analysis:
  class `com.oneftunnel.app.nativebridge.HevSocks5Tunnel`, methods
  `TProxyStartService/TProxyStopService/TProxyIsRunning/TProxyGetStats/TProxyFlowWatch`).
- **VpnService lifecycle** — TUN via `establish()`, all-traffic routes (IPv4+IPv6),
  app-UID disallowed (no routing loop), foreground notification with live traffic,
  monitor thread with auto-stop on tunnel death.
- **DNS** — hev `mapdns` enabled (fake DNS answered over SOCKS5-TCP) so DNS works
  even with the TCP-only SSH SOCKS5.

## Still not complete
- **SlowDNS** — `libdnstt.so` is a Go executable; its CLI arguments in the
  original app were not recovered yet. Selecting a SlowDNS profile shows a clear
  error instead of pretending to work.
- Payload injection (SSH bug host/payload lines) is stored per profile but not
  applied by the SSH engine yet.
- Import/export of subscription links, load balance, and the original security
  (`liboneftunnel-security.so`) flows are not reimplemented.
- The native bridge may perform original-app integrity checks; if a device
  refuses to start, check the in-app log.

## Build
Open in Android Studio (JDK 17, SDK 36) or just push — GitHub Actions builds the
signed APK automatically on every push to `main` (see
`.github/workflows/build-aptunnel.yml`), uploads it as the `APTunnel-apk`
artifact and publishes it to the rolling **`latest` GitHub Release**, so the
newest APK can always be downloaded without logging in.

## Source APK fingerprint
See `docs/APK_METADATA.txt`. Native libraries are copied unchanged from the
supplied APK and remain proprietary/third-party components.

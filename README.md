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
   - the config-note HTML template ("Config by 1FTunnel") becomes the plain
    `Config by APTunnel` — no version suffix, no copyright line (owner's
    request); CI sanity-checks that the long variant never reappears;
  - the Beranda note box falls back to the same `Config by APTunnel` template
    when a config has no note stored (e.g. Xray or imported community configs),
    so every profile shows a note instead of an empty box;
   - the launcher icon is replaced with the generated APTunnel logo at every
     density (`drawable-mdpi`…`drawable-xxxhdpi`, 48–192 px, plus the nodpi
     fallback) — if a phone still shows the old icon after updating, uninstall
     the app first and reinstall (launcher icon cache), or reboot;
  - **Config Otomatis feature (offline-first)**: the activity
    `com.aptunnel.auto.AutoConfigActivity` (Java source kept in
    `rebrand/autoconfig/src/`, compiled to `classes3.dex` on every CI build
    via javac+d8 — see `rebrand/autoconfig/compile.sh` for local builds) is
    registered in the manifest and wired to a "Config Otomatis (config
    terbaru dari Admin)" button (and a clickable banner) on the Beranda page.
    **The config list shows up instantly, with no internet at all**: the
    admin's `configs/configs.json` is bundled into the APK as
    `assets/configs_aptunnel.json` at build time and rendered the moment the
    screen opens; a successful "Perbarui" is cached to internal storage so
    the latest known list also shows offline. The "Perbarui (cek config
    baru)" button still fetches `configs/configs.json` from this repo's
    public URL (2 mirrors, commit-fresh first: api.github.com Contents API,
    then raw.githubusercontent), lists the admin-published configs (with a
    `BARU` badge
    for unseen ones), and a tap opens the app's own import dialog through
    the stock `aptunnel://` VIEW-intent path. The admin
    adds/updates/removes configs by editing `configs/configs.json` on GitHub —
    existing users get the new list via "Perbarui" (no APK rebuild
    needed); fresh installs get the bundled list immediately; see
    `configs/PANDUAN-ADMIN.md`; mirror responses are validated as JSON
    before use, and among the bundled list, the cached list and the
    freshly fetched list, the one with the newest `updated` date always
    wins (a stale CDN mirror can never downgrade the displayed list);
   - **In-app auto-update**: on every app launch (throttled to once per
    10 minutes) `com.aptunnel.auto.UpdateChecker` (same `classes3.dex`)
    compares the installed `versionCode` against
    `update/version.json` on the `release-info` branch (3 mirrors: raw,
    GitHub Contents API, jsDelivr — purged by CI after each build). If a
    newer build exists it shows an in-app notice dialog with an
    **"Update Sekarang"** button; tapping it downloads the signed APK
    straight from the rolling `latest` release inside the app, with a
    progress dialog ("Mohon menunggu, aplikasi sedang diunduh...") showing
    **percent + MB**, then installs it via `PackageInstaller` (system
    install dialog; `REQUEST_INSTALL_PACKAGES` permission added by the
    build) — no browser, no manual download. CI publishes
    `update/version.json` to the `release-info` branch after every build
    (that branch does not trigger the workflow);
   - `versionCode` is unique and monotonically increasing per build (CI:
     `152 + GITHUB_RUN_NUMBER`, e.g. 166, 167, …; local fallback: base +1)
     so every new release installs cleanly over the previous one — never a
     downgrade; check `versionCode` in Settings → Apps to verify which
     build is installed.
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

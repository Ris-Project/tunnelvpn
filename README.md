# APTunnel — rebrand & reconstruction of 1FTunnel v0.7.26

## 🚀 OPEN JASA WA BUSINESS

Promo ini kini punya **halaman sendiri** di APK: tombol ke-4 bar nav bawah
**"Promo WA"** (Beranda | Config | Config Gratis | Promo WA — kartu promosi
pindah dari Beranda ke halaman sendiri, permintaan pemilik 2026-12-25:
masing-masing tombol nav punya halamannya sendiri). Isi kartu sama persis:
banner + tombol SALIN NO WA (salin 085888801241) + CHAT ADMIN (wa.me).

![Promo Jasa WA Business](rebrand/icons/banner_promo_wa.png)

🔍 Nyari Siaran Bisnis
⚡ MetaOne Max Kredit 5.000
🤖 AI AGENT

| 💰 Rate Jasa | 🛠️ Kerjain Sendiri |
| :---: | :---: |
| **Rp500.000** | **Rp650.000** |

📩 Minat?
✅ Langsung hubungi admin
💬 Via WhatsApp! **[085888801241](https://wa.me/6285888801241)** — tap untuk chat langsung

Nomor juga bisa disalin langsung di dalam aplikasi APTunnel: kartu promo di
**Beranda** → tombol **📋 SALIN NO WA** (tombol **💬 CHAT ADMIN** membuka chat
WhatsApp admin). Kartu kini menampilkan **banner saja** — teks promo panjang
disembunyikan karena seluruh isi promo sudah ada di dalam gambar banner
(owner's request, 2026-12-25).

---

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
   - developer credits and the channel gateway follow the owner's rebrand:
     every visible "1FORCR" becomes "APTunnel" (Developer & community panel,
     Terms items 5-6, app-info dialog), the About footer becomes
     "APTunnel by RiswanTSM", and every Telegram mention (panel title,
     description, open-channel button, no-app error, privacy/terms contact
     lines, app-info label) becomes the official WhatsApp channel
     "CHANNEL WA APPTUNNEL" (https://whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d)
     — `rebrand.sh` fails the build if any of these stop applying;
   - a "Gabung Grup WA SniffConfig" button is added right below the existing
     "Gabung Channel" button on Beranda (owner's request): new id
     `waGroupButton` (`0x7f090333`, ids.xml + public.xml), a new MaterialButton
     in `fragment_home.xml`, and the home click listener `f4/a` gains selector
     `0x6` opening https://chat.whatsapp.com/EBhiLCEwVouDILGPO3fdH3 via the
     fragment's `P(url)` helper (same graceful error handling as the channel
     button; selector `0x5` keeps opening the channel);
   - a scrolling rainbow warning line ("DILARANG KERAS: Menjual /
     memperdagangkan config dan akun tanpa izin pemilik…") sits between the
     banner and the profile panel on Beranda (owner's request): a marquee
     TextView (new id `marqueeWarningText`, `0x7f090334`) is inserted below
     the banner in `fragment_home.xml`, and the home fragment hook
     (`f4/j`) sets the rainbow HTML via `Html.fromHtml` (7 font colors),
     forces `setEllipsize(MARQUEE)` at runtime (aapt drops the XML
     `ellipsize` attribute during build) and `setSelected(true)` so the
     text actually scrolls forever;
  - the Beranda page gets a branded banner above the profile panel — the
    neon sci-fi frame version ("A" ring logo + shield, globe, italic
    "APTunnel", "Fast • Secure • Reliable" tagline), cropped from the
    owner's design photo into `rebrand/icons/banner_aptunnel.png` and
    inserted into `fragment_home.xml`;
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
  - **neon dark theme (matches the owner's design photo)**: the whole app is
    reskinned to a black + neon-cyan sci-fi look in BOTH system modes (the
    `values` and `values-night` palettes are forced identical):
    glowing cyan panel frames (`bg_panel`, `bg_input`, popups), a green→blue
    gradient connect button (`bg_connect_neon`, with the runtime red/teal
    background tint in `f4/j.smali` removed so the gradient always shows), a
    green glowing status pill (`bg_status`), a floating rounded bottom
    navigation pill with a cyan active state (`bg_bottom_nav` +
    `res/color/nav_item_tint.xml`), a header title pill (`bg_title_pill`),
    neon icons next to the Profil/Catatan labels (`ic_neon_person`,
    `ic_neon_bars`), and outlined buttons/chips restyled with cyan strokes.
    CI sanity-checks that all six new theme resources plus the banner
    (1225×477) ship inside the APK;
   - **dark mode on first launch (owner's request)**: the app now opens in
     DARK mode out of the box — no more light look on phones whose system
     mode is light. The `AppSettings` default `ThemeMode` used to be
     `SYSTEM` (`MODE_NIGHT_FOLLOW_SYSTEM`), so on a light-mode phone the
     app opened in light mode. `rebrand.sh` now (1) flips the three
     `SYSTEM` defaults in `AppSettings.smali` (both mask constructors plus
     the serializer encoder comparison) to `DARK` — covering the very
     first run (no stored settings yet), missing JSON keys, and settings
     reset — and (2) remaps `ThemeMode.SYSTEM` to `MODE_NIGHT_YES` in the
     theme applier (`p3/w.c`) so settings saved by older builds with
     `theme=SYSTEM` also open dark. Explicit user picks (LIGHT/DARK via
     the header toggle button) keep working exactly as before. CI fails
     the build if either patch stops applying;
   - **in-app app update (owner's request 2026-12-28)**: `AppUpdater`
     (`com.aptunnel.update`, `classes3.dex`) checks `update/version.json`
     on the `release-info` branch (written by CI on every build), shows a
     dialog on Home + a banner on the Config Otomatis screen when a newer
     `versionCode` exists, downloads the APK **inside the app** (no
     browser) with a progress dialog, then opens the system install prompt
     via the self-contained `UpdateFileProvider` (androidx FileProvider is
     R8-stripped from the base APK). `REQUEST_INSTALL_PACKAGES` is declared
     again for Android 8+ ("Install unknown apps" prompt). The old class
     name `UpdateChecker` stays forbidden by the CI sanity check;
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

## Config Otomatis (v2 — config dari admin via Bot Telegram)
- APK has a **Config Otomatis** screen reachable via the 3rd bottom-nav tab
  **"Config Gratis"** (Beranda | Config | Config Gratis | Promo WA — the old
  big "CONFIG OTOMATIS" button on Beranda was MOVED to this tab) and
  the tappable Beranda banner:
  offline-first list bundled as `assets/configs_aptunnel.json` (from
  `configs/configs.json`), auto-refreshed online from the admin's
  **Cloudflare Worker** `.../config`, plus a manual **Perbarui** button.
- The admin pushes configs to a **Telegram bot** whose webhook runs on the
  worker (`wrangler.toml` + `src/worker.js` at repo root, deployed
  automatically by the Cloudflare Workers Builds integration on every push):
  bot commands `/tambah /ganti /lihat /hapus /status`, plain config links
  appended automatically. Setup & deploy: **`docs/PANDUAN-WORKER.md`**, list
  format: `configs/PANDUAN-ADMIN.md`.
- Tapping a config opens the app's own import dialog via `aptunnel://` link
  (or ACTION_SEND for raw `vless://`/`vmess://`/`trojan://`/`ss://`/`ssh://`).
- **Redesigned UI v4 (owner's reference photo, 2026-12-25)**: big circular
  APTunnel logo + two-tone title, bright 4-line description with cyan
  "tap Perbarui", glowing BLUE "Perbarui" card (big refresh icon + divider +
  subtitle + white chevron), info pill "Sumber: ... | Diperbarui admin: ..."
  (date cyan), status pill with an inline GREEN "N baru" badge drawn as a
  bitmap, config cards in two columns (logo + lightning bolt left; orange
  bar-chart icon + name + BARU badge, calendar date + green shield-check
  note, neon install pill "Tap untuk memasang config ini" + white arrow
  right), footer "APTunnel — Koneksi Stabil, Akses Tanpa Batas" with the
  paper-plane logo, and a darker cyber background (neon diagonals, dot
  matrix, HUD corner frame — `autoconfig_bg.png`). New theme icons:
  `autoconfig_bars/calendar/shieldcheck/plane.png` (generated by
  `scripts/gen_autoconfig_assets.py`). Layout stays vertical on every
  screen size.
- The activity source is `rebrand/autoconfig/` (compiled to `classes3.dex` in
  CI). v4 (2026-12-28) adds the **"Config ini berisi Password"** banner
  exactly like the owner's photo (gold padlock over hazard stripes,
  yellow neon border + glow, "Password" and "update password" highlighted
  yellow, green **Join Channel** WhatsApp button opening the WA channel,
  spark + pointing-hand accents) plus the `AppUpdater` update banner at
  the top of the screen. New icons: `autoconfig_wa/lockwarn/spark.png`
  (generated by `scripts/gen_autoconfig_assets2.py`). The class name
  `UpdateChecker` stays forbidden by the CI sanity check.
- **Indikator persentase server (owner's request, 2026-12-30)**: every config
  card now carries 3 compact indicators — 🟢 **Kestabilan** (green),
  🚀 **Kecepatan** (blue) and ⚡ **Status Aktif** (bright green) — each a
  horizontal progress bar + percentage, styled to the dark-green/neon theme
  without changing anything else on the card (logo, name, date, BARU badge
  and install button stay as they were). **No random/static numbers**:
  every percentage is computed from real connection tests the app runs
  itself. The server `host:port` of each config is extracted by
  re-using the app's own decoder for `aptunnel://c/...` links (via
  reflection into the base APK's `x3.k`/`x3.h` → `TunnelConfig.endpoint()`,
  fully guarded — a decode failure just leaves that card at "Belum diuji")
  and by parsing raw `vless://`/`vmess://`/`trojan://`/`ss://`/`ssh://`
  links directly. For every config a background worker then runs 3 TCP
  probes and derives:
  - **Status Aktif** = probe success rate (server availability). 0/3 →
    the indicator shows **OFFLINE** (red).
  - **Kestabilan** = probe success rate × latency consistency (low jitter
    between probes = stable).
  - **Kecepatan** = score from the average TCP response time (100% at
    ≤60 ms, linear down to a 5% floor around 860 ms).
  Configs are re-checked periodically (~every 90 s while the screen is open;
  each result stays fresh for 3 min) and results are cached to
  `autoconfig_metrics_v1.json` (results older than 12 h show as
  "Belum diuji" again). A config that has never been tested shows
  **"Belum diuji"** — never a fake 100%. When the phone itself is offline
  no tests run (so servers aren't wrongly marked OFFLINE).
- **Instant visible testing (owner feedback, 2026-12-30: cards looked idle
  until the install button was tapped)**: the original single-threaded queue
  probed configs one-by-one, so all cards except the first sat at
  "Belum diuji" for tens of seconds before their turn came — by the time the
  user finished tapping "Tap untuk memasang config ini", results had arrived
  and it *looked* like the tap started them. Now: tests kick automatically
  the moment the screen opens, **up to 4 configs are probed in parallel**,
  every card flips to "Menguji..." within ~a second of entering the queue
  (visible feedback that the feature is running), returning to the screen
  (e.g. after the import dialog) immediately re-kicks stale tests without
  waiting for the 90 s tick, and tapping **"Tap untuk memasang config ini"
  forces an instant re-test of that config** (`retestNow`) so its indicators
  are fresh right after install. CI sanity checks verify the feature in the
  built APK (`Kestabilan`, `Status Aktif`, `Belum diuji`, `OFFLINE`,
  `STATUS SERVER`, `aptunnel-metrics`, `retestNow`).

## Source APK fingerprint
See `docs/APK_METADATA.txt`. Native libraries are copied unchanged from the
supplied APK and remain proprietary/third-party components.

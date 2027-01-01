# APTunnel — rebrand & reconstruction of 1FTunnel v0.7.26

## Fitur Promo WA — DIHAPUS TOTAL

Permintaan pemilik 2026-12-31 (**"hapus beresihkan promo wa"**): tombol nav
ke-4 **"Promo WA"**, halaman PromoWaActivity, kartu promosi "OPEN JASA WA
BUSINESS", nomor WA admin 085888801241 + link wa.me, ikon `ic_nav_promo`,
id `navPromoWa`, dan semua drawable promosi (`bg_promo_card`,
`bg_btn_wa_green`, `bg_btn_wa_outline`, `banner_promo_wa`) DIHAPUS dari
APK. Nav bawah kembali **3 tombol** (Beranda | Config | Config Gratis).
Source `rebrand/promowa/` sudah tidak ada, dan CI memverifikasi APK bersih
total dari semua sisa fitur ini (aktivitas, link, judul menu, ikon, aset).

**Redesign Bottom Navigation Bar (2026-12-30)**: ketiga tab (Beranda | Config
| Config Gratis) masing-masing tetap membuka halamannya sendiri —
fungsi, ikon, dan navigasi asli TIDAK berubah. Yang baru hanya tampilan:
container pill penuh mengambang (margin 16dip, radius 32dip), **pill
indikator** (Widget.APTunnel.NavIndicator 56x32dip) di belakang ikon tab
terpilih, ikon terpilih jadi gelap kontras di atas pill (`nav_icon_tint`),
label terpilih tetap hijau (`nav_item_tint`), ripple tekan halus. Perhatian
teknis: attr ukuran indikator library Material APK ini adalah
`android:width`/`android:height` (BUKAN minWidth/minHeight — diabaikan
parser d2/o, pill jadi 0x0; terverifikasi dari smali + arsc).

**Tampilan POLOS (2026-12-31, permintaan pemilik: "ganti tampilan polos" +
"untuk banner hapus" + "untuk tahun baru hapus juga dan menuju tahun baru
juga hapus" + "hapus beresihkan promo wa")**: seluruh aplikasi di-reskin
jadi flat minimalis — latar gelap netral, kartu flat putih/gelap dgn garis
tipis, SATU aksen hijau kalem #22c55e, tanpa glow/gradien/neon; latar gambar
(bg_app/bg_config/autoconfig_bg) jadi warna solid; banner gambar Beranda
DIHAPUS (diganti kartu hero polos); fitur Tahun Baru (greeting "Selamat
Menuju Tahun Baru" + kembang api/petasan bersuara + banner tahun baru +
saklar bot /petasan_*/banner_* + endpoint Worker /greeting) DIHAPUS TOTAL;
fitur Promo WA DIHAPUS TOTAL (lihat di atas). CI memverifikasi APK bersih
dari semua sisa itu.

**Selalu gelap (2027-01-01)**: laporan pemilik "kenapa saat mode terang malah
ginih" (strip putih di atas + ikon tak terlihat saat tap bulan). Penyebab:
reskin POLOS mengunci palet gelap di values & values-night, tapi warna yang
TIDAK terkunci (windowBackground `background_material_light` putih, dll.)
bocor dari config terang asli 1FTunnel saat night OFF; di HP Android 15+
(targetSdk 36) `statusBarColor/navigationBarColor` diabaikan sistem
(edge-to-edge), jadi strip itu tampak putih dgn ikon putih tak terlihat.
Perbaikan: mapping `ThemeMode.LIGHT` di `p3/w.c` juga dipetakan
`MODE_NIGHT_YES` — night selalu ON apa pun pilihan (default DARK, SYSTEM,
LIGHT via tombol bulan), aplikasi selalu tampil gelap polos, strip putih
hilang. Tombol bulan tetap ada tapi tidak mengubah tampilan lagi.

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
     the drawer "Beli akun VPN premium" item opens a WhatsApp CHAT with the
     admin number (https://wa.me/6285888801241 — owner's request 2026-12-31
     "menuju ke nomer wa", restored from before the Promo WA removal) with an
     auto-filled message ("Halo Admin, saya berminat membeli akun VPN Premium
     APTunnel. Apakah masih tersedia?" via `?text=` — wording chosen by the
     owner, so customers just press send);
     the other Telegram-turned-channel links keep pointing at the channel);
   - the "Gabung Grup WA SniffConfig" button was REMOVED (owner's request,
     2026-12-31): the `waGroupButton` id (`0x7f090333`), its MaterialButton in
     `fragment_home.xml`, the `f4/a` selector `0x6` (group URL) and its
     listener in `f4/j` are all gone from `rebrand.sh` — the home screen now
     shows no WhatsApp group button at all;
   - a scrolling warning line ("Gunakan dengan bijak, resiko ditanggung
     sendiri!") sits between the plain hero card and the profile panel on
     Beranda (owner's request): a marquee TextView (new id
     `marqueeWarningText`, `0x7f090334`) is inserted above the profile
     panel in `fragment_home.xml` (the old image banner was removed), and
     the home fragment hook
     (`f4/j`) sets the rainbow HTML via `Html.fromHtml` (7 font colors),
     forces `setEllipsize(MARQUEE)` at runtime (aapt drops the XML
     `ellipsize` attribute during build) and `setSelected(true)` so the
     text actually scrolls forever;
  - the Beranda page gets a **plain hero card** above the profile panel
    (owner's request 2026-12-31: "untuk banner hapus" + tampilan polos) —
    the old image banner (`banner_aptunnel.png`, 1225×477) is REMOVED and
    replaced by a flat card: round "A" logo + "APTunnel" + "Fast · Secure ·
    Reliable" tagline, no glow; CI sanity-checks the APK ships **without**
    any banner image;
   - the config-note HTML template ("Config by 1FTunnel") becomes the plain
    `Config by APTunnel` — no version suffix, no copyright line (owner's
    request); CI sanity-checks that the long variant never reappears;
  - the Beranda note box falls back to the same `Config by APTunnel` template
    when a config has no note stored (e.g. Xray or imported community configs),
    so every profile shows a note instead of an empty box;
   - ALL logos replaced with the **new blue "AP" swirl logo** (owner's
     request 2027-01-01: "ganti semuah logo dengan seperti ini" — the owner
     supplied the artwork). Source: `rebrand/icons/logo_ap_source.png`,
     processed by `scripts/gen_logo_ap.py` (black canvas -> transparent +
     22%-radius rounded mask): launcher icon at every density
     (`drawable-mdpi`…`drawable-xxxhdpi`, 48–192 px + the nodpi fallback —
     launcher AND round icon AND the Beranda hero card all point at
     `logo_aptunnel`), the Config Gratis page logo (`autoconfig_logo.png`)
     and a white "AP" glyph notification icon (`ic_stat_aptunnel-*`) —
     if a phone still shows the old icon after updating, uninstall the app
     first and reinstall (launcher icon cache), or reboot;
  - **plain ("polos") theme + REAL light mode (owner's request 2026-12-31
    "ganti tampilan polos" + 2027-01-01 "add mode tema terang")**: the whole
    app is reskinned to a flat minimalist look — `values/` now holds a
    LIGHT palette (white cards, dark ink, accent `#16a34a`) and
    `values-night/` the approved DARK palette (pixel-identical to the
    previous POLOS dark), so the header moon toggle really switches
    light/dark; all reskin drawables reference `@color` (not hex): flat
    cards + thin borders
    (`bg_panel`, `bg_input`, popups), **red action buttons** (owner's request
    2026-12-31: "yang tombol hijau jadi tombol merah" — the big connect
    button `bg_connect_neon`, all Primary buttons `bg_btn_neon` (Buat SSH,
    Buat Xray, Gunakan Config, dialog prompts), the config-card "Gunakan
    Config" pill (runtime tint repointed to a new pinned `btn_red` `#ef4444`
    color resource in `c4/i1`'s AdaptiveButtonRow), the Config Otomatis
    FAB Perbarui / install pill / Join Channel / "Tutup" pill and the
    AppUpdater download buttons — all `#ef4444`; the status Snackbar popup
    ("APTunnel Tersambung" on connect) is red too (owner's request
    2026-12-31: "bagian ini juga pake merah" — the `k4/e` popup tint now
    points at `btn_red` and the Material `design_snackbar_background_color`
    fallback is `#ef4444` as well); non-button accents like the
    nav indicator, badges, labels and icons stay green), a flat status pill (`bg_status`), a floating rounded
    bottom navigation pill with a soft-green active state (`bg_bottom_nav` +
    `res/color/nav_item_tint.xml`), a header title pill (`bg_title_pill`),
    outline icons next to the Profil/Catatan labels (`ic_neon_person`,
    `ic_neon_bars`), and flat backgrounds `bg_app`/`bg_config` — now shape
    XMLs reading `@color/bg_app_color`/`@color/bg_config_color` (the solid
    PNGs are gone; they could not follow the theme). Status-bar icons follow
    the mode again (`light_system_bars` true in `values/`, false in
    `values-night/`; previously forced false). The AutoConfig page and the
    AppUpdater banner/dialog pick their palette at runtime from the active
    ui mode. CI sanity-checks the theme resources + the XML backgrounds;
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
     `theme=SYSTEM` also open dark. `ThemeMode.LIGHT` keeps mapping to
     `MODE_NIGHT_NO` — v4 2027-01-01 the light theme really works (commit
     6785b68 had briefly forced LIGHT to dark while the light palette was
     incomplete). CI fails the build if the patches stop applying;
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
  **"Config Gratis"** (Beranda | Config | Config Gratis — the old
  big "CONFIG OTOMATIS" button on Beranda was MOVED to this tab):
  offline-first list bundled as `assets/configs_aptunnel.json` (from
  `configs/configs.json`), auto-refreshed online from the admin's
  **Cloudflare Worker** `.../config`, plus a manual **Perbarui** FAB button.
- The admin pushes configs to a **Telegram bot** whose webhook runs on the
  worker (`wrangler.toml` + `src/worker.js` at repo root, deployed
  automatically by the Cloudflare Workers Builds integration on every push):
  bot commands `/tambah /ganti /lihat /hapus /status`, plain config links
  appended automatically. Setup & deploy: **`docs/PANDUAN-WORKER.md`**, list
  format: `configs/PANDUAN-ADMIN.md`.
- Tapping a config opens the app's own import dialog via `aptunnel://` link
  (or ACTION_SEND for raw `vless://`/`vmess://`/`trojan://`/`ss://`/`ssh://`).
- **Restyled UI v5 — polos (owner's request 2026-12-31: "ganti tampilan
  polos")**: the screen is now flat minimalist — solid dark background
  (no `autoconfig_bg.png` artwork anymore), soft-green accents instead of
  neon, flat info pills ("Sumber: ... | Diperbarui admin: ..."), flat config
  cards (logo + bolt left; bar-chart icon + name + soft-green BARU badge,
  calendar date + shield-check note, soft install pill "Tap untuk memasang
  config ini"), and a footer "APTunnel — Koneksi Stabil, Akses Tanpa Batas".
  Theme icons stay: `autoconfig_bars/calendar/shieldcheck/plane.png`
  (generated by `scripts/gen_autoconfig_assets.py`). Layout stays vertical
  on every screen size.
- The activity source is `rebrand/autoconfig/` (compiled to `classes3.dex` in
  CI). It keeps the **"Config ini berisi Password"** banner (restyled soft
  amber on flat dark card, "Password" and "update password" highlighted,
  green **Join Channel** WhatsApp button opening the WA channel) plus the
  `AppUpdater` update banner at the top of the screen. Icons:
  `autoconfig_wa/lockwarn/spark.png` (generated by
  `scripts/gen_autoconfig_assets2.py`). The class name
  `UpdateChecker` stays forbidden by the CI sanity check.

## Source APK fingerprint
See `docs/APK_METADATA.txt`. Native libraries are copied unchanged from the
supplied APK and remain proprietary/third-party components.

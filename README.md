# 1FTunnel — APK asli + fitur Config Gratis

## ROLLBACK KE 1FTUNNEL ASLI (2027-01-02)

Permintaan pemilik 2027-01-02 (**"kembalikan lagi ke awal 1FTunnel untuk
config gratisnya tetep ada namun versi 1FTunnel jangan Aptunnel lagi**"):
build di repo ini **TIDAK lagi men-rebrand** APK menjadi APTunnel. Seluruh
era kustomisasi APTunnel (tema polos, tombol merah, logo AP, kartu hero,
teks berjalan, link WA, catatan config "Config by APTunnel", scheme
`aptunnel://`, ekstensi `.aptnl`) **sudah dibuang total**.

APK yang dihasilkan sekarang adalah **1FTunnel v0.7.26 ASLI, apa adanya** —
nama aplikasi `1FTunnel`, tema hijau/teal asli, logo `logo_1ftunnel` asli,
menu & link Telegram asli, scheme `1ftunnel://`, ekstensi `.1ftnl`, catatan
config `<h3>Config by 1FTunnel</h3>` — ditambah **fitur Config Gratis** dan
**update otomatis di dalam aplikasi**. Identitas asli diverifikasi CI: build
**GAGAL** jika ada satu saja string `APTunnel`/`aptunnel` tersisa di dex,
resource, atau manifest.

Yang tetap dipertahankan dari build sebelumnya (bukan branding, jadi aman):
versi **0.7.30 (159)** dan **minSdk 21** (permintaan pemilik 2027-01-02).

---

## Build di repo ini

1. **1FTunnel (APK asli + Config Gratis)** — `rebrand/` + workflow
   `build-1ftunnel.yml`. APK dasar `rebrand/base/1ftunnel-v0.7.26.apk`
   didekode apktool, dipatch minimal, di-build ulang, zipalign, lalu di-sign
   kunci repo sendiri (secrets GitHub). Package id tetap `com.oneftunnel.app`.
   Artifact: `1FTunnel-apk`, release asset: `1FTunnel.apk`.

### Patch yang dipasang `rebrand/rebrand.sh` (dan itu saja)

- **Bypass validator signature** (`smali/x3/k.smali` — `e(TunnelConfig)`,
  `c()`, `d(Z)` → selalu true). Tanpa ini APK yang di-sign ulang selalu gagal
  konek dengan `ERR Invalid config.`;
- **Re-pin hash sertifikat native**: `liboneftunnel-security.so` (kedua ABI)
  memverifikasi sertifikat APK langsung di level native. Workflow menghitung
  SHA-256 sertifikat keystore (`keytool -exportcert | sha256sum`) dan
  mengirimnya via `SIGNING_CERT_SHA256`; konstanta hex 64-char diganti
  in-place (offset tidak berubah). Ekspor/impor config jalan dan file config
  komunitas 1FTunnel tetap terdekripsi;
- **FIX SLOWDNS (2027-01-02)** — engine SlowDNS `libdnstt.so` dijalankan
  sebagai PROSES ANAK dan memverifikasi APK sendiri: membaca `base.apk`
  (dua direktori di atas `nativeLibraryDir`), parsing APK Signing Block,
  lalu membandingkan SHA-256 sertifikat dengan **32 byte mentah** yang
  tertanam (beda bentuk dari hex ASCII di liboneftunnel-security.so —
  itulah kenapa lolos dari patch lama). Tanpa patch ini SEMUA engine
  SlowDNS langsung mati di APK re-signed: `SlowDNS engine exited before
  connecting (exit code 1)` di tiap resolver — dialami semua build
  re-signed sejak rebrand pertama, sementara APK asli di `rebrand/base`
  lancar (laporan pemilik 2027-01-02). `rebrand.sh` kini juga menukar
  32 byte mentah itu dengan byte hash sertifikat keystore CI, DAN
  memperbarui konstanta hash FILE libdnstt di `x3/k.smali g()`
  (`d4159e14…`/`2eb6a277…` → hash file hasil patch, pra-cek hash asli
  divalidasi dulu) supaya cek integritas `g()` tetap lulus seperti APK
  asli. CI memverifikasi raw hash baru ADA dan raw hash lama HILANG di
  kedua ABI;
- **GANTI LINK (2027-01-02, permintaan pemilik)**:
  - tombol **"Gabung Channel"** (Beranda): `t.me/OneFTunnel` →
    `https://whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d`
    (patch `smali/f4/a.smali` jalur default listener — link Telegram di
    halaman Tentang tidak disentuh);
  - menu drawer **"Beli akun VPN premium"** (`nav_premium_store`):
    `https://www.1forcrkuota.com` → `https://wa.me/6285888801241`
    (patch `smali/b2/v.smali`, senada banner Beli Premium).
    CI memverifikasi kedua link ADA di `classes.dex` dan `1forcrkuota`
    HILANG dari semua dex;
- **Fitur CONFIG GRATIS**:
  - tab ke-3 nav bawah: **Beranda | Config | Config Gratis** (item tanpa id,
    ikon `ic_nav_free` senada warna ikon asli, dispatch via patch
    `androidx/lifecycle/c0.smali` → `MainActivity.onOpenAutoConfig`);
  - `classes3.dex` = `AutoConfigActivity` (`com.oneftunnel.auto`) +
    `AppUpdater` + `UpdateFileProvider` (`com.oneftunnel.update`) —
    di-compile dari `rebrand/autoconfig/src` + `rebrand/appupdate/src`
    (javac + d8, lihat `rebrand/autoconfig/compile.sh`);
  - **OFFLINE-FIRST**: `configs/configs.json` dibundel ke
    `assets/configs_1ftunnel.json` — daftar langsung tampil tanpa internet,
    otomatis segar dari Worker saat online;
  - **SUMBER LIVE**: Worker Bot Telegram admin
    `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config` + 3 mirror
    cadangan non-workers.dev (GitHub Pages / branch mirror / jsDelivr —
    dijaga workflow `mirror-configs.yml`) yang dicoba berurutan kalau
    operator memblokir workers.dev;
  - banner **"Config ini berisi Password"**, tombol **Join Channel WA**,
    tombol bulat **Donasi Server** + dialog QRIS;
  - logo halaman = **logo 1FTunnel asli** (dari APK dasar);
  - **NORMALISASI LINK LAMA**: config era APTunnel di daftar bot masih
    memuat link `aptunnel://` — aplikasi 1FTunnel asli hanya mengenal
    `1ftunnel://`, jadi `openConfig` otomatis menerjemahkan
    `aptunnel://c/…` → `1ftunnel://c/…` saat dibuka. Semua config lama
    tetap bisa dipakai tanpa admin perlu mengirim ulang.
    (Link yang di-paste MANUAL ke dialog Impor Link tetap harus
    `1ftunnel://…` — link share baru dari app otomatis memakai format itu.);
  - **FIX LINK "1" HILANG (2027-01-02)**: regex bot lama memotong huruf
    "1" di awal scheme — link `1ftunnel://c/…` yang dikirim admin ke bot
    tersimpan sebagai `ftunnel://c/…` sehingga config tak bisa dipasang
    ("Belum ada config" di Beranda). Kini: regex bot diperbaiki (digit awal
    scheme diizinkan), data lama di KV otomatis dinormalisasi balik ke
    `1ftunnel://` (self-heal saat /config dibaca), dan APK juga
    menormalisasi `ftunnel://` saat merender/membuka config (cache lama di
    HP ikut tersembuhkan).;
- **APP UPDATER** (`com.oneftunnel.update.AppUpdater`): cek
  `update/version.json` di branch `release-info` (+ asset version.json di
  release "latest" + mirror Worker `/update`), dialog/banner update,
  unduh APK **di dalam aplikasi** dengan progress, lalu dialog pemasangan
  via `UpdateFileProvider`. Kalau GitHub diblokir operator, unduhan cadangan
  lewat Worker `/apk`;
- **Versi 0.7.30 (159) + minSdk 21**: `versionCode`/`versionName` diset CI
  (env `ONEF_VERSION_CODE`/`ONEF_VERSION_NAME`), string versi hardcoded di
  smali (log beranda "0.7.26 (152)", User-Agent, dsb) ikut dipatch,
  `minSdkVersion` 24 → 21 (Android 5.0+).

### Sanity check CI (build gagal kalau ada yang lepas)

- **0 jejak APTunnel**: dex (`APTunnel` huruf besar), `resources.arsc` +
  `AndroidManifest.xml` (`aptunnel` case-insensitive, encoding UTF-8 dan
  UTF-16), tanpa aset `logo_aptunnel`/`configs_aptunnel`;
- **Identitas asli ADA**: string `1FTunnel` di resources, scheme `1ftunnel`
  di manifest, `res/drawable-nodpi/logo_1ftunnel.png`;
- **Config Gratis lengkap**: classes3.dex (`com.oneftunnel.*`, TANPA
  `com/aptunnel`), asset offline, 13 ikon + 2 aset Donasi, judul tab
  "Config Gratis" di menu nav, dispatch `onOpenAutoConfig`, normalisasi
  `aptunnel://`, banner Password, link channel WA;
- **Anti-regresi fitur yang sudah dihapus total**: Promo WA, kuota config,
  indikator persentase server, fitur Tahun Baru, pengumuman /announce;
- **Konstanta native** cocok dengan SHA-256 sertifikat keystore.

## Rantai update (versi lama ikut terupdate)

1. Setiap push ke `main` → CI build APK baru → upload artifact + release
   "latest" (asset `1FTunnel.apk`) → tulis `update/version.json`
   (`versionCode`, `versionName`, `apkUrl`) ke release asset **dan** commit
   branch `release-info`.
2. AppUpdater di HP pengguna membaca `version.json` (branch release-info →
   asset release → Worker `/update`), membandingkan `versionCode`, lalu
   mengunduh `apkUrl` (release → Worker `/apk`).
   Aset release berganti nama `APTunnel.apk` → `1FTunnel.apk` pada rollback
   ini — **versi lama TIDAK putus** karena `apkUrl` selalu dibaca ulang dari
   `version.json` terbaru.
3. **Catatan versi**: `versionCode` 159 LEBIH RENDAH dari build lama terakhir
   (296) — pengguna dengan build CI lama (≥ 296) tidak ditawari update
   otomatis dan install manual harus uninstall dulu; perangkat dengan versi
   ≤ 159 naik normal. Nama secrets keystore TETAP
   `APTUNNEL_KEYSTORE_B64`/`APTUNNEL_KS_PASS`/`APTUNNEL_KEY_ALIAS`/
   `APTUNNEL_KEY_PASS` (label saja — isi keystore tidak berubah; ganti nama
   secrets = harus set ulang di Settings dan build gagal).

## Build lokal

```bash
# 1) compile classes3.dex (butuh android.jar + d8 dari Android SDK)
ANDROID_JAR=$ANDROID_HOME/platforms/android-34/android.jar \
  D8=$ANDROID_HOME/build-tools/34.0.0/d8 \
  bash rebrand/autoconfig/compile.sh rebrand/autoconfig-classes3.dex

# 2) decode + patch + rebuild (APK unsigned; tanpa SIGNING_CERT_SHA256
#    cek sertifikat native tetap memakai hash asli — cukup untuk uji UI)
APKTOOL_JAR=/path/to/apktool.jar \
  AUTOCONFIG_DEX=$PWD/rebrand/autoconfig-classes3.dex \
  bash rebrand/rebrand.sh
# hasil: rebrand/1FTunnel-unsigned.apk
```

Di CI semua otomatis: compile → decode keystore dari secrets → hitung hash
sertifikat → patch → sign → sanity → publish.

## Bot admin config (Worker Cloudflare)

`src/worker.js` + `wrangler.toml` — backend Bot Telegram admin. Admin
mengirim config ke bot → tersimpan di KV → endpoint `/config` menyajikan
daftar. Endpoint lain: `/update` (mirror version.json), `/apk` (mirror APK
release), `/setup` (pasang webhook). Deploy otomatis oleh Cloudflare
Workers Builds pada setiap push ke `main`. Panduan: `docs/PANDUAN-WORKER.md`
(bot) dan `configs/PANDUAN-ADMIN.md` (cara kirim config + kasih nama).

## Rekonstruksi (legacy)

`app/` adalah starter rekonstruksi clean-room Kotlin 1FTunnel (Phase 2:
SSH/Xray + tun2socks). Tidak dibuild CI dan bukan sumber APK — disimpan
sebagai arsitektur referensi.

---

Original app copyright belongs to its developer; the APK here is for personal
use/study. See `docs/APK_METADATA.txt` for the source fingerprint.

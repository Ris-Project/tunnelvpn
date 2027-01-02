# JETunnel — rebrand 1FTunnel + fitur Config Gratis

## REBRAND JETUNNEL (2027-01-02)

Permintaan pemilik 2027-01-02 (**"ganti nama apk jadi JETunnel … dan untuk
impor link dan import file dan salin link juga dan import qr code juga dan
untuk cadangakn dan pulihkan dan di bot juga dan logo juga"**): build di
repo ini sekarang me-REBRAND APK dasar 1FTunnel v0.7.26 menjadi
**JETunnel**:

- **Nama aplikasi** `JETunnel` (semua string yang terlihat pemakai —
  beranda, drawer, Tentang, notifikasi, User-Agent);
- **Scheme link** `1ftunnel://` → **`jetunnel://`** (parser, share link,
  intent-filter, MIME);
- **Ekstensi file config** `.1ftnl` → **`.jenl`** (magic file `1FTNL`
  TIDAK disentuh — file ekspor lama tetap bisa diimpor);
- **Logo baru** — `rebrand/icons/logo_jetunnel.png` (launcher) +
  `ic_stat_jetunnel-*.png` (ikon notifikasi 5 density), dibuat
  `scripts/gen_jetunnel_logo.py` (monogram JE + cincin terowongan + sapuan
  jet, gradien teal→hijau senada tema asli);
- **Link Telegram lama** (semua `t.me/OneFTunnel`: tombol Gabung Channel
  Beranda + halaman Tentang) → channel WhatsApp admin; kredit
  `by 1FORCR` → `by RiswanTSM`;
- **Package id TETAP** `com.oneftunnel.app` (ganti package id = membusak
  seluruh smali; tidak terlihat pemakai);
- **Link lama tetap jalan**: `1ftunnel://` (era 1FTunnel), `aptunnel://`
  (era APTunnel), `ftunnel://` (hasil bug regex bot) otomatis
  dinormalisasi ke `jetunnel://` — di APK (saat render/membuka) DAN di bot
  (saat disimpan + migrasi data KV lama).

### FITUR BARU halaman Config Gratis (APK)

Satu baris aksi chip di atas daftar (permintaan pemilik — sama seperti
Aksi Config di halaman Config, plus cadangan/pulihkan):

| Tombol | Fungsi |
| --- | --- |
| **🔗 Impor Link** | dialog tempel link (`jetunnel://`, `vless://`, `vmess://`, `trojan://`, `ss://`, `ssh://`; boleh `Nama \| link \| catatan`, satu per baris) |
| **📄 Impor File** | pilih file `.txt`/`.json` berisi link/daftar config |
| **🖼 Impor QR** | pindai QR lewat app pemindai (kalau terpasang) ATAU pilih gambar QR dari galeri/screenshot — didekode **ZXing** di dalam aplikasi (gambar terbalik tema gelap ikut dicoba) |
| **💾 Cadangkan** | simpan SEMUA config (Config Kamu + daftar admin yang tampil) ke satu file JSON — pilih lokasi |
| **♻️ Pulihkan** | baca file cadangan (format sama dengan `/backup` bot) → masuk Config Kamu |

Tambahan di **tiap kartu config**: tombol **📋 Salin Link** (link penuh ke
clipboard), **📄 QR** (tampilkan QR config — pindah ke HP lain tanpa
ketik), dan **✕ Hapus** untuk config milik sendiri.

Hasil impor masuk bagian **CONFIG KAMU** (atas daftar) — tersimpan di HP
(`my_configs.json`), tidak pernah tertimpa daftar admin. Bagian bawah =
**CONFIG ADMIN** seperti biasa (offline-first: aset bawaan + cache,
auto-refresh dari Worker saat online, mirror cadangan otomatis).

### FITUR BARU di BOT (Worker)

- **Kirim FOTO/gambar QR** → QR didekode di server (**jsQR**; JPEG via
  jpeg-js, PNG via UPNG+pako — semua di-vendor di `src/lib/`), config di
  dalamnya ditambahkan. Caption foto = nama config;
- **`/backup`** → bot mengirim file cadangan JSON seluruh daftar (kirim
  balik untuk memulihkan / ganti daftar; file ini juga bisa langsung
  di-Pulihkan dari halaman Config Gratis APK);
- **`/link N`** → tampilkan satu link dalam kotak kode — tap untuk salin
  cepat;
- Impor link / impor file `.txt` / `.json` tetap seperti sebelumnya.

---

## Build di repo ini

1. **JETunnel (rebrand + Config Gratis)** — `rebrand/` + workflow
   `build-jetunnel.yml`. APK dasar `rebrand/base/1ftunnel-v0.7.26.apk`
   didekode apktool, di-rebrand + dipatch, di-build ulang, zipalign, lalu
   di-sign kunci repo sendiri (secrets GitHub). Package id tetap
   `com.oneftunnel.app`. Artifact: `JETunnel-apk`, release asset:
   `JETunnel.apk`.

### Patch yang dipasang `rebrand/rebrand.sh`

- **REBRAND JETUNNEL**: sed `1FTunnel→JETunnel`, `1ftunnel→jetunnel`,
  `.1ftnl→.jenl`, rename resource `logo_1ftunnel/ic_stat_1ftunnel/
  Theme.OneFTunnel` → `*_jetunnel/Theme.JETunnel`, logo + ikon notifikasi
  baru terpasang, link `t.me/OneFTunnel` → channel WhatsApp, `1FORCR` →
  `RiswanTSM`. Magic file ekspor `1FTNL` sengaja tidak disentuh.
- **Bypass validator signature** (`smali/x3/k.smali` — `e(TunnelConfig)`,
  `c()`, `d(Z)` → selalu true). Tanpa ini APK yang di-sign ulang selalu
  gagal konek dengan `ERR Invalid config.`;
- **Re-pin hash sertifikat native**: `liboneftunnel-security.so` (kedua
  ABI) memverifikasi sertifikat APK langsung di level native. Workflow
  menghitung SHA-256 sertifikat keystore (`keytool -exportcert |
  sha256sum`) dan mengirimnya via `SIGNING_CERT_SHA256`; konstanta hex
  64-char diganti in-place (offset tidak berubah). Ekspor/impor config
  jalan dan file config lama tetap terdekripsi;
- **FIX SLOWDNS (2027-01-02)** — engine SlowDNS `libdnstt.so` dijalankan
  sebagai PROSES ANAK dan memverifikasi APK sendiri: membaca `base.apk`,
  parsing APK Signing Block, lalu membandingkan SHA-256 sertifikat dengan
  **32 byte mentah** yang tertanam. `rebrand.sh` menukar 32 byte itu
  dengan hash sertifikat keystore CI DAN memperbarui konstanta hash FILE
  libdnstt di `x3/k.smali g()` supaya cek integritas tetap lulus;
- **FITUR CONFIG GRATIS**:
  - tab ke-3 nav bawah: **Beranda | Config | Config Gratis** (dispatch
    via patch `androidx/lifecycle/c0.smali` → `MainActivity.onOpenAutoConfig`);
  - `classes3.dex` = `AutoConfigActivity` (`com.oneftunnel.auto`) +
    `AppUpdater` + `UpdateFileProvider` (`com.oneftunnel.update`) +
    **ZXing core** (QR decode/encode) — di-compile dari
    `rebrand/autoconfig/src` + `rebrand/appupdate/src` + zxing core jar
    (diunduh otomatis, lihat `rebrand/autoconfig/compile.sh`);
  - **OFFLINE-FIRST**: `configs/configs.json` dibundel ke
    `assets/configs_jetunnel.json` — daftar langsung tampil tanpa internet,
    otomatis segar dari Worker saat online;
  - **SUMBER LIVE**: Worker Bot Telegram admin
    `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config` + 3 mirror
    cadangan non-workers.dev (GitHub Pages / branch mirror / jsDelivr —
    dijaga workflow `mirror-configs.yml`);
  - banner **"Beli Akun VPN Premium"**, tombol **Donasi Server** + dialog
    QRIS — tetap dari build sebelumnya;
- **APP UPDATER** (`com.oneftunnel.update.AppUpdater`): cek
  `update/version.json` di branch `release-info` (+ asset version.json di
  release "latest" + mirror Worker `/update`), dialog/banner update,
  unduh APK **di dalam aplikasi** dengan progress, lalu dialog pemasangan
  via `UpdateFileProvider`. Kalau GitHub diblokir operator, unduhan
  cadangan lewat Worker `/apk`;
- **Versi 0.8.0 (160) + minSdk 21**: `versionCode`/`versionName` diset CI
  (env `ONEF_VERSION_CODE`/`ONEF_VERSION_NAME`), string versi hardcoded di
  smali (log beranda, User-Agent, dsb) ikut dipatch, `minSdkVersion` 21
  (Android 5.0+).

### Sanity check CI (build gagal kalau ada yang lepas)

- **Rebrand JETunnel bersih**: 0 `1ftunnel`/`aptunnel` (case-insensitive)
  di dex dasar, `resources.arsc`, manifest; `JETunnel` + scheme
  `jetunnel` + `logo_jetunnel.png` + `ic_stat_jetunnel-*.png` ADA;
- **Fitur baru lengkap di classes3.dex**: Impor Link/File/QR, Cadangkan,
  Pulihkan, Salin Link, CONFIG KAMU, `my_configs.json`, ZXing
  (QRCodeReader/QRCodeWriter/RGBLuminanceSource), normalisasi
  `1ftunnel://`+`aptunnel://`+`ftunnel://`, URL APK `JETunnel.apk`;
- **Ganti link**: channel WA (Beranda + Tentang) & wa.me admin ADA di
  classes.dex; `t.me/OneFTunnel` & `1forcrkuota` HILANG dari semua dex;
- **Anti-regresi fitur yang sudah dihapus total**: Promo WA, kuota config,
  indikator persentase server, fitur Tahun Baru, pengumuman /announce;
- **Konstanta native** cocok dengan SHA-256 sertifikat keystore.

## Rantai update (versi lama ikut terupdate)

1. Setiap push ke `main` → CI build APK baru → upload artifact + release
   "latest" (asset `JETunnel.apk`) → tulis `update/version.json`
   (`versionCode`, `versionName`, `apkUrl`) ke release asset **dan** commit
   branch `release-info`.
2. AppUpdater di HP pengguna membaca `version.json` (branch release-info →
   asset release → Worker `/update`), membandingkan `versionCode`, lalu
   mengunduh `apkUrl` (release → Worker `/apk`).
   Aset release berganti nama `1FTunnel.apk` → `JETunnel.apk` pada rebrand
   ini — **versi lama TIDAK putus** karena `apkUrl` selalu dibaca ulang
   dari `version.json` terbaru.
3. **Catatan versi**: 160 > 159 → pemakai build 1FTunnel-era CI terakhir
   (159) **ditawari update otomatis**. Pengguna build era APTunnel
   (versionCode ≥ 296) tidak ditawari update (160 < 296) — install manual
   harus uninstall dulu. Nama secrets keystore TETAP
   `APTUNNEL_KEYSTORE_B64`/`APTUNNEL_KS_PASS`/`APTUNNEL_KEY_ALIAS`/
   `APTUNNEL_KEY_PASS` (label saja — isi keystore tidak berubah).

## Build lokal

```bash
# 0) (sekali) buat aset logo baru
python3 scripts/gen_jetunnel_logo.py

# 1) compile classes3.dex (butuh android.jar + d8 dari Android SDK;
#    ZXing core diunduh otomatis ke ~/.cache/jetunnel/)
ANDROID_JAR=$ANDROID_HOME/platforms/android-34/android.jar \
  D8=$ANDROID_HOME/build-tools/34.0.0/d8 \
  bash rebrand/autoconfig/compile.sh rebrand/autoconfig-classes3.dex

# 2) decode + rebrand + patch + rebuild (APK unsigned; tanpa
#    SIGNING_CERT_SHA256 cek sertifikat native tetap memakai hash asli —
#    cukup untuk uji UI)
APKTOOL_JAR=/path/to/apktool.jar \
  AUTOCONFIG_DEX=$PWD/rebrand/autoconfig-classes3.dex \
  bash rebrand/rebrand.sh
# hasil: rebrand/JETunnel-unsigned.apk
```

Di CI semua otomatis: compile → decode keystore dari secrets → hitung hash
sertifikat → patch → sign → sanity → publish.

## Bot admin config (Worker Cloudflare)

`src/worker.js` + `wrangler.toml` — backend Bot Telegram admin. Admin
mengirim config ke bot → tersimpan di KV → endpoint `/config` menyajikan
daftar. Endpoint lain: `/update` (mirror version.json), `/apk` (mirror APK
release), `/setup` (pasang webhook). Deploy otomatis oleh Cloudflare
Workers Builds pada setiap push ke `main`. Panduan: `docs/PANDUAN-WORKER.md`
(bot) dan `configs/PANDUAN-ADMIN.md` (cara kirim config, kasih nama, foto
QR, /backup, /link).

Library QR bot di-vendor di `src/lib/` (tanpa npm install): `jsQR.js`
(decode QR), `jpeg-js.js` (decode JPEG — foto Telegram), `UPNG.js` +
`pako.js` (decode PNG — gambar QR yang dikirim sebagai file).

## Rekonstruksi (legacy)

`app/` adalah starter rekonstruksi clean-room Kotlin 1FTunnel (Phase 2:
SSH/Xray + tun2socks). Tidak dibuild CI dan bukan sumber APK — disimpan
sebagai arsitektur referensi.

---

Original app copyright belongs to its developer; the APK here is for personal
use/study. See `docs/APK_METADATA.txt` for the source fingerprint.

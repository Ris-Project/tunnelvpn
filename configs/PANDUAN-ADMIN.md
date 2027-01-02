# Config Gratis JETunnel — Panduan Admin

## Cara memberi NAMA config (tanpa "Config Admin #1")

Di Bot Telegram admin, config dikirim dengan format **`Nama | link`** (satu
config per baris). Nama inilah yang tampil di layar **Config Gratis** APK:

```
Confix XL | vless://uuid@host:443?...#XL1
ILFix | ssh://user:pass@host:22@ip:443
Jabar | vmess://...
```

Ketiga baris di atas menghasilkan kartu **Confix XL**, **ILFix**, dan
**Jabar** di APK (bukan "Config Admin #1").

- Nama juga diambil otomatis dari **fragment URI** di akhir link
  (`vless://...#Confix%20XL` -> "Confix XL").
- Catatan opsional: `Confix XL | vless://... | bebas kuota`.
- Ganti nama config yang sudah ada: **`/nama 2 Confix XL`** (nomor dari
  /lihat).
- Link lama era sebelumnya (`1ftunnel://`, `aptunnel://`, `ftunnel://`)
  otomatis dikonversi ke **`jetunnel://`** — tidak perlu kirim ulang.
- Daftar lengkap perintah bot: **[docs/PANDUAN-WORKER.md](../docs/PANDUAN-WORKER.md)**.

## Cara kirim config dari QR code (BARU)

Kirim **FOTO** yang berisi QR code langsung ke chat bot — QR didekode
otomatis di server, config di dalamnya langsung ditambahkan ke daftar.
Caption foto (kalau diisi, dan bukan link) dipakai sebagai **nama** config.
Gambar QR yang dikirim sebagai **file** PNG/JPEG juga diterima.

## Cadangkan & pulihkan daftar lewat bot (BARU)

- **`/backup`** — bot membalas dengan **file JSON** berisi seluruh daftar
  config saat itu (mis. `JETunnel-backup-2027-01-02_2130.json`). Simpan
  file itu.
- **Memulihkan**: kirim balik file JSON itu ke bot → seluruh daftar
  diganti dengan isi file (ganti). File yang sama juga bisa dibuka langsung
  dari APK: halaman **Config Gratis → ♻️ Pulihkan** (masuk ke bagian
  "Config Kamu" di HP, tanpa mengubah daftar bot).

## Dua tempat daftar config

1. **Sumber LANGSUNG (utama): Bot Telegram admin via Worker Cloudflare**
   - Admin mengirim config ke Bot Telegram → Worker menyimpan → APK
     mengambil dari `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config`.
   - Ini sumber live: config baru langsung muncul di APK tanpa build ulang.
   - Cara deploy & perintah bot: lihat **[docs/PANDUAN-WORKER.md](../docs/PANDUAN-WORKER.md)**.

2. **Bawaan OFFLINE (cadangan): file `configs/configs.json` di repo ini**
   - File ini di-bundel ke APK sebagai `assets/configs_jetunnel.json`
     setiap build, jadi daftar tampil walau HP pengguna belum pernah online.
   - Format:
     ```json
     {
       "updated": "2027-01-02",
       "configs": [
         { "name": "Config Admin #1 (2 Jan 2027)",
           "link": "jetunnel://c/...", "date": "2027-01-02",
           "note": "keterangan singkat" }
       ]
     }
     ```
   - `link` boleh: link share bawaan aplikasi (`jetunnel://c/...`) ATAU URI
     mentah yang dikenali dialog impor aplikasi (`vless://`, `vmess://`,
     `trojan://`, `ss://`, `ssh://`, dll).
   - Kalau file ini dibiarkan kosong (`configs: []`), layar Config Gratis
     menampilkan pesan "Belum ada config" sampai pengguna tap **Perbarui**
     dan mengambil daftar dari bot.

## Fitur di sisi APK (halaman Config Gratis, BARU 2027-01-02)

Baris aksi di atas daftar (semua hasilnya masuk bagian **CONFIG KAMU** —
tersimpan di HP, tidak terpengaruh perubahan daftar admin):

- **🔗 Impor Link** — tempel link config (boleh banyak baris, format
  `Nama | link | catatan`).
- **📄 Impor File** — pilih file `.txt` (berisi link) / `.json` (daftar
  config, termasuk file `/backup` dari bot).
- **🖼 Impor QR** — pindai QR lewat app pemindai di HP, atau pilih gambar
  QR dari galeri/screenshot/chat.
- **💾 Cadangkan** — simpan SEMUA config yang tampil (Config Kamu +
  daftar admin) ke satu file JSON di HP.
- **♻️ Pulihkan** — baca file cadangan → masuk Config Kamu.
- Tiap kartu config punya **📋 Salin Link** (link penuh ke clipboard),
  **📄 QR** (tampilkan QR untuk dipindai HP lain), dan **✕ Hapus** (config
  milik sendiri).

## Catatan penting

- Auto-update aplikasi ADA (AppUpdater) — setiap build CI baru dengan
  `versionCode` lebih tinggi ditawarkan sebagai update di dalam aplikasi.
- Tanggal `updated` (boleh `YYYY-MM-DD` atau `YYYY-MM-DD HH:mm`) dipakai APK
  untuk memilih daftar paling baru antara bawaan, cache, dan server.
- **Mirror CADANGAN otomatis** (2026-12-29 — karena operator seluler
  Indonesia memblokir `*.workers.dev` di jaringan data, laporan pemilik:
  "kalo pake WiFi bisa tapi kalo pake data kuota gabisa"): workflow
  `mirror-configs.yml` menyalin isi `/config` Worker ke 3 jalur non-
  workers.dev setiap 6 jam + tiap push main (GitHub Pages / branch mirror /
  jsDelivr). APK mencoba Worker dulu, lalu ketiganya berurutan.

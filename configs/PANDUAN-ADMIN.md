# Config Otomatis APTunnel — Panduan Admin

## Cara memberi NAMA config (tanpa "Config Admin #1")

Di Bot Telegram admin, config dikirim dengan format **`Nama | link`** (satu
config per baris). Nama inilah yang tampil di layar **Config Otomatis** APK:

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
- Daftar lengkap perintah bot: **[docs/PANDUAN-WORKER.md](../docs/PANDUAN-WORKER.md)**.

## KUOTA config (persen terpakai, permintaan 2026-12-30)

Tiap config dibatasi **100 ORANG** — batas 100 ini **GLOBAL**: otomatis
berlaku untuk semua config, tidak perlu ditulis ulang tiap kali. APK
menampilkan **persen + bar kemajuan** di kartu config (100% = penuh, merah)
supaya pengguna tahu config mana yang masih ada slot. Dua cara mengisinya:

1. **Saat mengirim config** — segmen terakhir boleh `terpakai/batas`:

   ```
   Confix XL | vless://... | bebas kuota | 65/100
   Telkomsel Maxstream | vmess://... | 12/50
   ```

   (batas tidak ditulis -> otomatis **100** — kuota 100 = batasan 100 orang).

2. **Update kapan saja** lewat perintah bot (nomor dari /lihat):

   ```
   /kuota 5 65        -> config #5 terpakai 65/100 (batas 100 otomatis)
   /kuota 5 65/150    -> config dengan batas berbeda (custom 150)
   /kuota 5 0         -> kosongkan info kuota (persen disembunyikan)
   ```

   `/lihat` juga menampilkan baris `Kuota: 65/100 (65%)`. Perintah lama
   `/pakai` masih diterima sebagai alias.

Info kuota hanya **angka untuk ditampilkan** — tidak membatasi apa pun di
sisi server; admin yang menjaga angkanya tetap akurat.

## Dua tempat daftar config

1. **Sumber LANGSUNG (utama): Bot Telegram admin via Worker Cloudflare**
   - Admin mengirim config ke Bot Telegram → Worker menyimpan → APK
     mengambil dari `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config`.
   - Ini sumber live: config baru langsung muncul di APK tanpa build ulang.
   - Cara deploy & perintah bot: lihat **[docs/PANDUAN-WORKER.md](../docs/PANDUAN-WORKER.md)**.

2. **Bawaan OFFLINE (cadangan): file `configs/configs.json` di repo ini**
   - File ini di-bundel ke APK sebagai `assets/configs_aptunnel.json` setiap
     build, jadi daftar tampil walau HP pengguna belum pernah online.
   - Format:
     ```json
     {
       "updated": "2026-12-25",
       "configs": [
         { "name": "Config Admin #1 (25 Des 2026)",
           "link": "aptunnel://c/...", "date": "2026-12-25",
           "note": "keterangan singkat",
         "used": 65, "quota": 100 }
       ]
     }
     ```
   - `link` boleh: link share bawaan aplikasi (`aptunnel://c/...`) ATAU URI
     mentah yang dikenali dialog impor aplikasi (`vless://`, `vmess://`,
     `trojan://`, `ss://`, `ssh://`, dll).
   - Kalau file ini dibiarkan kosong (`configs: []`), layar Config Otomatis
     menampilkan pesan "Belum ada config otomatis dari admin" sampai pengguna
     tap **Perbarui** dan mengambil daftar dari bot.

## Catatan penting

- Auto-update aplikasi TIDAK ada (dihapus permanen) — hanya daftar config
  yang diperbarui.
- Tanggal `updated` (boleh `YYYY-MM-DD` atau `YYYY-MM-DD HH:mm`) dipakai APK
  untuk memilih daftar paling baru antara bawaan, cache, dan server.
- **Mirror CADANGAN otomatis** (2026-12-29 — karena operator seluler
  Indonesia memblokir `*.workers.dev` di jaringan data, laporan pemilik:
  "kalo pake WiFi bisa tapi kalo pake data kuota gabisa"): workflow CI
  `mirror-configs.yml` menyalin isi `/config` ke 3 jalur non-workers.dev
  tiap 6 jam + tiap push main — GitHub Pages
  (`ris-project.github.io/tunnelvpn/configs.json`), branch `mirror` (raw
  githubusercontent), dan jsDelivr. APK mencoba Worker dulu (paling segar),
  baru mirror berurutan kalau Worker tidak terjangkau. Snapshot mirror
  maksimal basi 6 jam, dan tidak pernah menimpa daftar yang lebih baru di
  APK (proteksi tanggal `updated`). Tidak ada yang perlu dikerjakan manual.

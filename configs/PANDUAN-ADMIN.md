# Config Otomatis APTunnel — Panduan Admin

## Dua tempat daftar config

1. **Sumber LANGSUNG (utama): Bot Telegram admin via Worker Cloudflare**
   - Admin mengirim config ke Bot Telegram → Worker menyimpan → APK
     mengambil dari `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config`.
   - Ini sumber live: config baru langsung muncul di APK tanpa build ulang.
   - Cara deploy & perintah bot: lihat **[worker/PANDUAN-ADMIN.md](../worker/PANDUAN-ADMIN.md)**.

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
           "note": "keterangan singkat" }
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

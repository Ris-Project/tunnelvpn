# Worker Bot Telegram APTunnel — Panduan Deploy & Penggunaan

Worker ini menjalankan **Bot Telegram admin** + endpoint **/config** yang
dibaca fitur **Config Otomatis** di APK APTunnel. Admin mengirim config lewat
chat Telegram, semua pengguna APK mendapatkannya lewat tombol **Perbarui**.

Target: `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev`

---

## A. Deploy ke Cloudflare (sekali saja, ± 5 menit)

Prasyarat: akun Cloudflare gratis + Node.js di komputer.

```bash
cd worker
npm install -g wrangler      # atau: npx wrangler (tanpa install)
wrangler login               # buka browser, izinkan

# 1) buat KV (penyimpanan daftar config)
wrangler kv namespace create CONFIG_KV
#    -> salin "id" yang muncul, paste ke worker/wrangler.toml
#       bagian [[kv_namespaces]] id = "..."

# 2) set token bot (dari @BotFather)
wrangler secret put BOT_TOKEN
#    -> paste token bot, Enter

# (opsional, disarankan)
# wrangler secret put WEBHOOK_SECRET   # string rahasia bebas utk webhook
# wrangler secret put FETCH_KEY       # kalau ingin /config butuh ?key=

# 3) deploy
wrangler deploy
```

## B. Pasang webhook — OTOMATIS

Setelah deploy, pilih salah satu (keduanya melakukan hal yang sama):

- Buka di browser: **`https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/setup`**
- Atau kirim `/setup` ke bot di Telegram.

Worker memanggil `setWebhook` ke dirinya sendiri (`<origin>/telegram`)
otomatis — tidak perlu copy-paste URL manual.

Cek status kapan saja: `/status` di chat bot (webhook, pending, jumlah config).

## C. Mengirim config ke pengguna (perintah admin)

| Perintah / bentuk pesan        | Efek                                       |
|--------------------------------|--------------------------------------------|
| Kirim link config langsung (1 per baris) | **ditambahkan** ke daftar         |
| `/tambah` + link               | ditambahkan                                |
| `/ganti` + link                | ganti seluruh daftar                       |
| Kirim file **.json** daftar    | ganti seluruh daftar (format di bawah)     |
| Kirim file **.txt** berisi link| ditambahkan                                |
| `/lihat`                       | lihat daftar aktif                         |
| `/hapus`                       | kosongkan daftar                           |
| `/status`                      | cek webhook & jumlah config                |
| `/setup`                       | pasang webhook otomatis                    |

Format file `.json` (sama dengan yang dibaca APK):

```json
{
  "updated": "2026-12-25 10:00",
  "configs": [
    {
      "name": "Config SSH SGDO-01 (25 Des)",
      "link": "ssh://user:pass@host:port@172.16.0.1:443",
      "date": "2026-12-25",
      "note": "bebas kuota"
    },
    {
      "name": "Config Xray CDN (25 Des)",
      "link": "vless://uuid@host:443?...#Xray-CDN",
      "date": "2026-12-25",
      "note": "1 GB/day"
    }
  ]
}
```

**Isi `link` boleh:**
- `aptunnel://c/...` — link share bawaan aplikasi (dibuat dari fitur Bagikan
  di aplikasi). Dipasang lewat dialog impor resmi.
- `vless://`, `vmess://`, `trojan://`, `ss://` — Xray langsung diimpor.
- `ssh://` atau format akun SSH yang dikenali dialog impor aplikasi.
- `http(s)://` — link subscription.

## D. Sisi pengguna (APK)

1. Buka APTunnel → **Config Otomatis** (tombol di Beranda / tap banner).
2. Layar otomatis mengambil daftar terbaru dari worker ini saat online.
3. Tap salah satu config → dialog impor bawaan aplikasi terbuka → config
   masuk seperti impor biasa.

Daftar juga selalu tersedia offline: hasil **Perbarui** terakhir dicache di
HP, dan daftar bawaan ikut tertanam di APK saat build
(`configs/configs.json`).

## E. Keamanan

- Hanya chat dengan ID `ADMIN_ID` (default `7545471466`) yang bisa mengubah
  daftar — chat lain ditolak.
- `GET /config` terbuka (datanya memang untuk semua pengguna). Kalau ingin
  dibatasi, set `FETCH_KEY` lalu APK perlu diminta memuat `?key=`.
- **Jangan pernah** menaruh token bot di dalam APK — hanya di Worker secret.

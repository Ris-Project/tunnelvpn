# Worker Bot Telegram JETunnel — Panduan Deploy & Penggunaan

Worker ini menjalankan **Bot Telegram admin** + endpoint **/config** yang
dibaca fitur **Config Gratis** di APK JETunnel (rebrand 2027-01-02 dari
1FTunnel). Admin mengirim config lewat chat Telegram (link, file, atau FOTO
QR code), semua pengguna APK mendapatkannya otomatis saat online.

Target: `https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev`

File di repo:
- `wrangler.toml` (root) — konfigurasi worker + var ADMIN_ID + `keep_vars`
  (BOT_TOKEN sengaja TIDAK di file ini; di-set sebagai Secret dashboard)
- `src/worker.js` — kode worker (bot + endpoint)
- `src/lib/` — library QR di-vendor (tanpa npm install): `jsQR.js`
  (dekode QR), `jpeg-js.js` (dekode JPEG — foto Telegram), `UPNG.js` +
  `pako.js` (dekode PNG — gambar QR yang dikirim sebagai file)

---

## A. Deploy — OTOMATIS lewat push

Integrasi **Cloudflare Workers Builds** sudah terhubung ke repo ini: setiap
push ke `main` otomatis menjalankan `wrangler deploy` dan worker langsung
live. Tidak ada langkah manual di komputer.

- KV namespace `CONFIG_KV` **auto-provisioned** saat deploy pertama
  (binding di wrangler.toml tanpa id) — tidak perlu dibuat manual.
- **WAJIB (sekali, ±1 menit): set token bot sebagai Secret** — token TIDAK
  ditulis di repo (repo publik): dashboard Cloudflare → Workers →
  `tunnelvpn` → Settings → Variables and Secrets → **Add** → tipe
  **Secret**, nama `BOT_TOKEN`, isi token dari @BotFather. Secret langsung
  aktif tanpa deploy ulang. Sebelum secret ini diisi, bot belum menjawab
  (endpoint `/config` tetap jalan).

Cek status build: commit di GitHub → check **"Workers Builds: tunnelvpn"**,
atau dashboard Cloudflare → Workers → `tunnelvpn` → Builds.

## B. Pasang webhook — OTOMATIS

Setelah worker live (build Cloudflare hijau), pilih salah satu (keduanya
melakukan hal yang sama):

- Buka di browser: **`https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/setup`**
- Atau kirim `/setup` ke bot di Telegram.

Worker memanggil `setWebhook` ke dirinya sendiri (`<origin>/telegram`)
otomatis — tidak perlu copy-paste URL manual.

Cek status kapan saja: `/status` di chat bot (webhook, pending, jumlah config).

## C. Mengirim config ke pengguna (perintah admin)

| Perintah / bentuk pesan        | Efek                                       |
|--------------------------------|--------------------------------------------|
| `Nama \| link` (1 per baris)         | ditambahkan **dengan nama** (mis. `Confix XL \| vless://...`) |
| Kirim link config langsung (1 per baris) | **ditambahkan** ke daftar (nama dari fragment `#` link, kalau ada) |
| `/tambah` + link               | ditambahkan                                |
| `/ganti` + link                | ganti seluruh daftar                       |
| `/nama 2 Confix XL`            | ganti nama config nomor 2                  |
| Kirim file **.json** daftar    | ganti seluruh daftar (format di bawah) — dipakai juga untuk **memulihkan cadangan** |
| Kirim file **.txt** berisi link| ditambahkan                                |
| Kirim **FOTO/gambar QR code**  | QR didekode otomatis di server (jsQR) — config di dalamnya **ditambahkan**; caption foto = nama config |
| `/backup`                      | bot mengirim **file cadangan JSON** seluruh daftar (kirim balik untuk memulihkan; bisa juga di-Pulihkan langsung dari APK) |
| `/link 2`                      | tampilkan **satu link** config nomor 2 dalam kotak kode — tap untuk salin cepat |
| `/lihat`                       | lihat daftar aktif — **link penuh bisa disalin** (tap link di dalam kotak); daftar panjang dipaging dengan tombol ⬅️ ➡️ |
| `/hapus`                       | kosongkan daftar                           |
| `/status`                      | cek webhook & jumlah config                |
| `/setup`                       | pasang webhook otomatis                    |

### Memberi nama config (Confix XL, ILFix, Jabar, ...)

Kirim satu pesan berisi satu config per baris dengan format **`Nama | link`**:

```
Confix XL | vless://uuid@host:443?...#XL1
ILFix | ssh://user:pass@host:22@ip:443
Jabar | vmess://...
```

- Nama di kiri `|` yang tampil di APK; link di kanan.
- Catatan opsional setelah link: `Confix XL | vless://... | bebas kuota`.
- Tanpa nama, bot memakai nama di fragment URI link (`#Confix%20XL` ->
  "Confix XL"); kalau tidak ada juga, otomatis `Config Admin #N (tanggal)`.
- Ganti nama config yang sudah masuk daftar: **`/nama <nomor> <nama baru>`**
  (nomor dari `/lihat`), contoh: `/nama 1 Confix XL`.

Format file `.json` (sama dengan yang dibaca APK):

```json
{
  "updated": "2026-12-25 10:00",
  "configs": [
    {
      "name": "Confix XL",
      "link": "vless://uuid@host:443?...#XL1",
      "date": "2026-12-25",
      "note": "bebas kuota"
    },
    {
      "name": "ILFix",
      "link": "ssh://user:pass@host:22@172.16.0.1:443",
      "date": "2026-12-25",
      "note": ""
    },
    {
      "name": "Jabar",
      "link": "vmess://...",
      "date": "2026-12-25",
      "note": ""
    }
  ]
}
```

**Isi `link` boleh:**
- `jetunnel://c/...` — link share bawaan aplikasi (dibuat dari fitur Bagikan
  di aplikasi). Dipasang lewat dialog impor resmi.
- `vless://`, `vmess://`, `trojan://`, `ss://` — Xray langsung diimpor.
- `ssh://` atau format akun SSH yang dikenali dialog impor aplikasi.
- `http(s)://` — link subscription.

## D. Sisi pengguna (APK)

1. Buka JETunnel → tab **Config Gratis** di nav bawah.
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
  dibatasi, set secret `FETCH_KEY` lalu APK perlu diminta memuat `?key=`.
- Sebaiknya BOT_TOKEN disimpan sebagai Secret (lihat bagian A), bukan vars.

## F. Saklar Petasan / Greeting Tahun Baru (DIHAPUS TOTAL)

Fitur greeting "Selamat Menuju Tahun Baru" + petasan bersuara + banner tahun
baru **DIHAPUS TOTAL** (permintaan pemilik 2026-12-31: "untuk tahun baru
hapus juga dan menuju tahun baru juga hapus"). Perintah bot `/petasan_*` dan
`/banner_*`, endpoint `GET /greeting`, dan KV `greeting` sudah tidak ada lagi
di `src/worker.js`. (Deploy ulang worker agar versi lama benar-benar tertimpa.)

Setelah mengubah `src/worker.js`, deploy ulang worker supaya perintah &
endpoint baru aktif:

```bash
npx wrangler deploy
```

Tidak perlu `/setup` ulang — webhook lama tetap mengarah ke worker yang sama.

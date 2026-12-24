# PANDUAN ADMIN — APTunnel

> ## ⚠️ FITUR "CONFIG OTOMATIS" SUDAH DIHAPUS (mulai v183)
>
> Layar **Config Otomatis** (daftar config dari `configs.json`), tombol
> berandanya, dan bundel offline-nya **sudah dihapus dari aplikasi** karena
> gagal menambahkan config di lapangan. File `configs.json` di repo ini
> **tidak dibaca lagi oleh aplikasi** (disimpan hanya sebagai arsip).
>
> **Cara membagikan config sekarang (manual):**
> 1. Buat config di aplikasi APTunnel → **Config → Config Actions →
>    Share / Bagikan sebagai Link** → dapatkan link `aptunnel://c/...`
>    (satu link = satu config; **pastikan tiap config punya link BERBEDA**).
> 2. Bagikan link itu langsung ke pengguna (WhatsApp/Telegram/catatan).
> 3. Pengguna men-tap link → aplikasi APTunnel terbuka → dialog impor
>    muncul → tekan **Import**. Ini jalur impor resmi aplikasi dasar dan
>    selalu menambah config baru ke daftar.
>
> **Auto-update aplikasi TETAP AKTIF** (UpdateChecker): setiap build CI
> menulis versi ke branch `release-info` dan aplikasi menawarkan update
> dengan progres unduhan di dalam aplikasi. Lihat bagian 8.

---

## 1. Cara mendapatkan LINK config (dari aplikasi APTunnel sendiri)

1. Buka aplikasi **APTunnel** → buat / pilih config yang ingin dibagikan.
2. Masuk menu **Config → Config Actions → Share / Bagikan sebagai Link**.
   Aplikasi akan menghasilkan link satu baris berformat:

   ```
   aptunnel://c/1PkkrAMVmGVKJQj1SALlCOpbJ...
   ```

3. Salin link tersebut (satu link = satu config).

   > Format `aptunnel://1FTnl/...` dari versi lama juga tetap diterima.
   > Yang penting link diawali `aptunnel://` (hasil bagikan aplikasi APTunnel).
   > Link mentah `vmess://` / `vless://` / `trojan://` tidak akan terbuka
   > langsung dari layar Config Otomatis.

## 2. Cara menambahkan config ke daftar (lewat situs GitHub, tanpa tools)

> **TIDAK BERLAKU LAGI** — layar Config Otomatis sudah dihapus (v183),
> aplikasi tidak lagi membaca `configs.json`. Bagikan link `aptunnel://c/...`
> langsung ke pengguna (lihat banner di atas). Bagian ini disimpan sebagai
> arsip sejarah.

1. Buka `https://github.com/Ris-Project/tunnelvpn` → folder `configs`.
2. Klik **`configs.json`** → ikon pensil (**Edit in place**) — butuh login akun
   yang punya akses tulis.
3. Tambahkan satu blok seperti ini di dalam array `configs` (pisahkan dengan
   koma dari entri sebelumnya):

   ```json
   {
     "updated": "2026-12-25",
     "configs": [
       {
         "name": "Telkomsel SSL/TLS 7 Hari",
         "link": "aptunnel://c/1PkkrAMVmGVKJQj1SALlCOpbJ...",
         "date": "2026-12-25",
         "note": "umur 7 hari, Kuota tiket"
       }
     ]
   }
   ```

4. Klik **Commit changes**. Selesai — config baru otomatis muncul di aplikasi
   pengguna setelah mereka menekan tombol **Perbarui** di layar Config Otomatis
   (tidak perlu build ulang APK).

## 3. Daftar bawaan offline (langsung tampil tanpa internet)

Sejak build sekarang, file JSON ini **juga di-bundel ke dalam APK** sebagai
`assets/configs_aptunnel.json` saat CI membangun. Artinya:

- Begitu pengguna **menginstall APK**, daftar config **langsung tampil** di
  layar Config Otomatis — **tanpa internet sama sekali** (tidak ada lagi
  layar kosong "Gagal mengambil daftar" seperti versi lama).
- Pengguna yang sudah lama menginstall mendapat config terbaru lewat tombol
  **Perbarui** (online); hasilnya tersimpan dan juga tampil saat offline
  nanti.
- Jadi **config yang dipasang di file ini saat build** = config bawaan yang
  langsung terlihat oleh semua pengguna baru. Setiap kali ingin memperbarui
  daftar bawaan untuk pengguna baru, cukup edit file ini lalu push — CI
  otomatis membangun APK baru dengan daftar terbaru.

## 4. Field JSON

| Field     | Wajib | Keterangan                                                        |
|-----------|-------|-------------------------------------------------------------------|
| `updated` | ya    | Tanggal terakhir admin memperbarui daftar (tampil di aplikasi).   |
| `configs` | ya    | Array daftar config (boleh kosong `[]`).                          |
| `name`    | ya    | Nama config yang tampil ke pengguna (bebas, singkat dan jelas).   |
| `link`    | ya    | Link `aptunnel://c/...` hasil bagikan dari aplikasi APTunnel.     |
| `date`    | opsional | Tanggal config dibuat / masa aktif, tampil di baris config.     |
| `note`    | opsional | Catatan singkat, mis. "umur 7 hari" atau "untuk Tri".           |

## 5. Hal yang perlu diperhatikan

- **JSON harus valid** (klik kanan → format, atau cek di https://jsonlint.com).
  Salah koma = daftar gagal dimuat (pengguna melihat pesan "Format daftar
  config tidak valid").
- Jaga link tetap di **satu baris** (tanpa Enter di tengah link).
- Menghapus blok config di JSON = config hilang dari daftar di aplikasi pengguna.
- Mengubah `link` pada `name` yang sama akan menandai config itu "BARU" lagi
  untuk semua pengguna (badge hijau).

## 6. Sisi aplikasi pengguna (sudah otomatis oleh CI)

- Tombol **"Config Otomatis (config terbaru dari Admin)"** ada di Beranda
  (di bawah banner), banner juga bisa di-tap.
- Layar Config Otomatis **langsung menampilkan daftar bawaan/tersimpan tanpa
  internet**; tombol **Perbarui** mengambil daftar terbaru dari file ini
  (butuh internet).
- Config yang belum pernah di-tap pengguna diberi badge **BARU**.
- Saat config di-tap, dialog impor bawaan APTunnel terbuka dengan config sudah
  terisi — pengguna tinggal menekan **Import**.

## 7. Mirror sumber (anti diblokir operator & anti salinan basi)

Aplikasi mencoba sumber berikut berurutan sampai berhasil. Setiap respons
divalidasi sebagai JSON daftar (respons sampah/HTML tidak dipakai):

1. `api.github.com` Contents API (**UTAMA**) — selalu berisi commit terbaru,
   tidak lewat cache CDN, jadi edit admin **langsung terlihat**.
2. `raw.githubusercontent.com` (cadangan) — dipakai kalau api kena
   rate-limit; cache CDN-nya bisa menyimpan salinan basi sampai ±5 menit
   setelah commit, jadi kalau tap **Perbarui** tepat setelah commit dan
   daftarnya masih lama, tunggu ±1 menit lalu tap **Perbarui** lagi.

**jsDelivr TIDAK dipakai lagi** untuk configs.json: repo ini sudah melewati
batas ukuran paket jsDelivr (50 MB — base APK ikut tersimpan di dalam repo),
jadi jsDelivr membalas HTTP 403 atau menyajikan salinan lama. Jangan gunakan
juga link purge jsDelivr untuk configs.json — purge hanya meng-cache balasan
403.

Catatan penting:

- **Semua config di file PASTI tampil semua** — termasuk config yang link-nya
  kosong (kartunya bertuliskan "Link config kosong — hubungi admin"). Jumlah
  kartu di aplikasi selalu = jumlah entri di configs.json.
- Aplikasi menampilkan daftar dengan tanggal `updated` paling baru di antara
  (bawaan APK, cache pengguna, hasil Perbarui); kalau tanggalnya sama,
  keduanya digabung — config tidak pernah hilang karena cache lama.
- Cache di HP pengguna memakai format v2 (autoconfig_cache_v2.json); cache
  versi lama otomatis diabaikan total, jadi HP yang pernah menyimpan daftar
  basi dari mirror lama otomatis pulih setelah memasang APK terbaru.
- Opsional: isi `updated` dengan jam, mis. `"updated": "2026-12-24 22:30"`,
  supaya beberapa kali edit di hari yang sama tetap terdeteksi lebih baru.
- Setiap commit admin memicu build APK baru yang aset daftarnya ikut file
  terbaru + pengguna diingatkan lewat dialog auto-update.
- Jika semua sumber gagal di HP pengguna: cek kuota/koneksi, atau matikan
  sementara VPN/tunnel yang sedang aktif lalu tap **Perbarui**.

## 8. Auto-update aplikasi (otomatis oleh CI)

Setiap kali build CI sukses, workflow otomatis menulis `update/version.json`
(berisi `versionCode` terbaru) ke **branch `release-info`** branch khusus yang
TIDAK memicu build baru, lalu membersihkan cache jsDelivr. Aplikasi:

- cek versi terbaru **setiap aplikasi dibuka** (maks. sekali per 10 menit);
- kalau ada versi lebih baru → dialog **"Update APTunnel Tersedia"** dengan
  tombol **Update Sekarang**;
- unduhan langsung di dalam aplikasi dengan **progres persen (%) + MB**
  ("Mohon menunggu, aplikasi sedang diunduh...");
- selesai unduh → dialog pasang bawaan Android muncul (pengguna tinggal
  konfirmasi; saat pertama kali Android minta izin "Install aplikasi tidak
  dikenal" — sekali saja).

Jadi pengguna tidak perlu lagi buka browser/GitHub untuk update APK. Admin
tidak perlu melakukan apa pun — semua otomatis setiap push ke `main`.

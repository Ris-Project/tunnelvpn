#!/usr/bin/env bash
# Compile AutoConfigActivity (Java) -> classes3.dex untuk rebrand.sh.
#
# Butuh (set sebagai env):
#   ANDROID_JAR — android.jar dari platform SDK
#                 (mis. $ANDROID_HOME/platforms/android-34/android.jar)
#   D8          — d8 dari Android build-tools
#                 (mis. $ANDROID_HOME/build-tools/34.0.0/d8)
#
# Contoh pakai (lokal):
#   ANDROID_JAR=$ANDROID_HOME/platforms/android-34/android.jar \
#     D8=$ANDROID_HOME/build-tools/34.0.0/d8 \
#     bash rebrand/autoconfig/compile.sh
# -> menghasilkan rebrand/autoconfig/classes3.dex, lalu:
#   AUTOCONFIG_DEX=rebrand/autoconfig/classes3.dex bash rebrand/rebrand.sh
#
# Di CI (.github/workflows/build-aptunnel.yml) langkah "Compile Config
# Otomatis" mengerjakan hal yang sama otomatis pada setiap build.
#
# v2: AutoConfigActivity (sumber daftar config = Worker Cloudflare admin,
#      backend Bot Telegram, bukan GitHub).
# v3: + PromoWaActivity — halaman tombol ke-4 nav bawah 'Promo WA'
#      (kartu promosi WA Business pindah dari Beranda ke halaman sendiri;
#      permintaan pemilik 2026-12-25).
# v4: + AppUpdater (com.aptunnel.update) — UPDATE APLIKASI DI DALAM
#      APLIKASI (permintaan pemilik 2026-12-28): cek version.json dari
#      branch release-info, banner/dialog update, unduh APK di aplikasi,
#      lalu dialog pemasangan. Kelas bernama AppUpdater — BUKAN
#      "UpdateChecker" (nama fitur lama yang dulu dihapus).
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="${ANDROID_JAR:?set ANDROID_JAR=/path/to/android.jar}"
D8="${D8:?set D8=/path/to/d8}"
OUT="${1:-$HERE/classes3.dex}"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -Xlint:-options \
      -d "$WORK/classes" \
      "$HERE/src/com/aptunnel/auto/AutoConfigActivity.java" \
      "$HERE/../promowa/src/com/aptunnel/promo/PromoWaActivity.java" \
      "$HERE/../appupdate/src/com/aptunnel/update/AppUpdater.java" \
      "$HERE/../appupdate/src/com/aptunnel/update/UpdateFileProvider.java" \
      "$HERE/../newyear/src/com/aptunnel/newyear/NewYearGreeting.java"

jar cf "$WORK/autoconfig.jar" -C "$WORK/classes" .

# d8 tidak membuat direktori output sendiri
mkdir -p "$WORK/dex"
"$D8" --release --lib "$ANDROID_JAR" --min-api 21 \
      --output "$WORK/dex" "$WORK/autoconfig.jar"

mv "$WORK/dex/classes.dex" "$OUT"

# sanity: dex hasil compile harus memuat kode offline-first + URL worker
grep -aq "configs_aptunnel.json" "$OUT" || {
  echo "ERROR: dex hasil tidak berisi kode offline-first (stale?)" >&2
  exit 1
}
grep -aq "tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat URL Worker admin (source salah?)" >&2
  exit 1
}
grep -aq "autoconfig_bg" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat tema autoconfig_bg (source lama?)" >&2
  exit 1
}
grep -aq "autoconfig_shield" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat ikon tema (autoconfig_shield) — source lama?" >&2
  exit 1
}
grep -aq "autoconfig_logo" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat badge kartu (autoconfig_logo) — source lama?" >&2
  exit 1
}
grep -aq "PromoWaActivity" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat PromoWaActivity (halaman Promo WA) — source lama?" >&2
  exit 1
}
grep -aq "wa.me/6285888801241" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat link wa.me admin (PromoWaActivity lama?)" >&2
  exit 1
}
# banner Password + Join Channel WA (foto pemilik 2026-12-28)
grep -aq "Config ini berisi Password" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat banner 'Config ini berisi Password'" >&2
  exit 1
}
grep -aq "whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat link Channel WhatsApp (banner Join Channel)" >&2
  exit 1
}
grep -aq "autoconfig_lockwarn" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat ikon gembok banner Password — source lama?" >&2
  exit 1
}
# AppUpdater: update aplikasi di dalam aplikasi (permintaan pemilik 2026-12-28)
grep -aq "AppUpdater" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat AppUpdater (update aplikasi di aplikasi)" >&2
  exit 1
}
grep -aq "release-info/update/version.json" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat URL version.json (sumber update)" >&2
  exit 1
}
# tombol bulat Donasi + dialog QRIS (permintaan pemilik 2026-12-29)
grep -aq "Donasi Server" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat dialog 'Donasi Server' (source lama?)" >&2
  exit 1
}
grep -aq "donasi_qris" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat nama aset donasi_qris (source lama?)" >&2
  exit 1
}
# INDIKATOR PERSENTASE SERVER (permintaan pemilik 2026-12-30): 3 indikator
# (kestabilan/kecepatan/status aktif) di SETIAP kartu config — angka hasil
# pengujian koneksi nyata, "Belum diuji" kalau belum diuji, OFFLINE kalau
# server tidak bisa dihubungi.
grep -aq "Kestabilan" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat indikator 'Kestabilan' (source lama?)" >&2
  exit 1
}
grep -aq "Status Aktif" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat indikator 'Status Aktif' (source lama?)" >&2
  exit 1
}
grep -aq "Belum diuji" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat teks 'Belum diuji' (indikator persentase)" >&2
  exit 1
}
grep -aq "OFFLINE" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat status 'OFFLINE' (indikator persentase)" >&2
  exit 1
}
grep -aq "STATUS SERVER" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat judul 'STATUS SERVER' (blok indikator kartu)" >&2
  exit 1
}
grep -aq "aptunnel-metrics" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat thread tester 'aptunnel-metrics' (source lama?)" >&2
  exit 1
}
# uji ulang instan config yang baru di-tap "pasang" (laporan pemilik
# 2026-12-30: indikator harus langsung jalan saat config dipasang)
grep -aq "retestNow" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat retestNow (uji ulang saat config dipasang — source lama?)" >&2
  exit 1
}
# Fitur KUOTA config DIHAPUS TOTAL atas permintaan pemilik 2026-12-30
# ('hapus aja lagi batasan kuota') — dex TIDAK BOLEH lagi memuat baris
# kuota (persen + bar) di kartu config.
grep -aq "buildUsageRow" "$OUT" && {
  echo "ERROR: dex masih memuat sisa baris kuota (buildUsageRow) — fitur kuota harus sudah dihapus" >&2
  exit 1
}
grep -aq "Kuota " "$OUT" && {
  echo "ERROR: dex masih memuat label 'Kuota ' — fitur kuota harus sudah dihapus" >&2
  exit 1
}
# NewYearGreeting: greeting tahun baru + petasan bersuara (saklar lewat bot)
grep -aq "NewYearGreeting" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat NewYearGreeting (greeting tahun baru)" >&2
  exit 1
}
# Fitur pengumuman admin (/announce) DIHAPUS TOTAL atas permintaan
# pemilik 2026-12-29 — dex TIDAK BOLEH lagi memuat sisa-sisanya.
grep -aq "aptunnel_announce" "$OUT" && {
  echo "ERROR: dex masih memuat sisa Announcer (aptunnel_announce) — fitur /announce harus sudah dihapus" >&2
  exit 1
}
grep -aq "aptunnel_pengumuman2" "$OUT" && {
  echo "ERROR: dex masih memuat sisa channel aptunnel_pengumuman2 — fitur /announce harus sudah dihapus" >&2
  exit 1
}
grep -aq "Announcer" "$OUT" && {
  echo "ERROR: dex masih memuat kelas Announcer — fitur /announce harus sudah dihapus" >&2
  exit 1
}
grep -aq "workers.dev/greeting" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat URL saklar /greeting (bot)" >&2
  exit 1
}
grep -aq "banner_tahunbaru" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat banner tahun baru (saklar /banner, source lama?)" >&2
  exit 1
}
grep -aq "lagu.ogg" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat nama aset lagu.ogg" >&2
  exit 1
}
grep -aq "petasan.ogg" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat nama aset suara petasan.ogg" >&2
  exit 1
}
if grep -aq "UpdateChecker" "$OUT"; then
  echo "ERROR: dex hasil memuat UpdateChecker — pakai nama kelas AppUpdater" >&2
  exit 1
fi
echo "OK: $OUT ($(wc -c < "$OUT") bytes)"

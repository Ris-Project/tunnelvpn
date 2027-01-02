#!/usr/bin/env bash
# Compile AutoConfigActivity (Java) -> classes3.dex untuk rebrand.sh.
#
# Butuh (set sebagai env):
#   ANDROID_JAR — android.jar dari platform SDK
#                 (mis. $ANDROID_HOME/platforms/android-34/android.jar)
#   D8          — d8 dari Android build-tools
#                 (mis. $ANDROID_HOME/build-tools/34.0.0/d8)
#   ZXING_JAR   — (opsional) path jar ZXing core. Kalau tidak diset, script
#                 mengunduhnya otomatis (Maven Central -> mirror Aliyun) ke
#                 ~/.cache/jetunnel/zxing-core-3.4.1.jar.
#
# Contoh pakai (lokal):
#   ANDROID_JAR=$ANDROID_HOME/platforms/android-34/android.jar \
#     D8=$ANDROID_HOME/build-tools/34.0.0/d8 \
#     bash rebrand/autoconfig/compile.sh
# -> menghasilkan rebrand/autoconfig/classes3.dex, lalu:
#   AUTOCONFIG_DEX=rebrand/autoconfig/classes3.dex bash rebrand/rebrand.sh
#
# Di CI (.github/workflows/build-jetunnel.yml) langkah "Compile Config
# Gratis" mengerjakan hal yang sama otomatis pada setiap build.
#
# v8 (2027-01-02, REBRAND JETUNNEL): teks terlihat pemakai "1FTunnel" ->
#      "JETunnel", asset configs_1ftunnel.json -> configs_jetunnel.json,
#      scheme share jetunnel:// (link lama 1ftunnel:// era 1FTunnel,
#      aptunnel:// era APTunnel, ftunnel:// hasil bug regex bot semuanya
#      tetap dinormalisasi otomatis ke jetunnel://).
#      + FITUR BARU (permintaan pemilik 2027-01-02): Impor Link, Impor
#      File, Impor QR Code (kamera app pemindai / gambar galeri — dekode
#      ZXing), Salin Link, tampilkan QR per config, Cadangkan & Pulihkan.
#      Karena itu build kini ikut men-dex ZXing core (QR reader/writer)
#      ke dalam classes3.dex — minSdk aman (3.4.1 = Java 7).
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="${ANDROID_JAR:?set ANDROID_JAR=/path/to/android.jar}"
D8="${D8:?set D8=/path/to/d8}"
OUT="${1:-$HERE/classes3.dex}"

# ---------- ZXing core (QR decode/encode) ----------
ZXING_VER="3.4.1"
ZXING_URLS=(
  "https://repo1.maven.org/maven2/com/google/zxing/core/${ZXING_VER}/core-${ZXING_VER}.jar"
  "https://maven.aliyun.com/repository/public/com/google/zxing/core/${ZXING_VER}/core-${ZXING_VER}.jar"
  "https://dl.google.com/android/maven2/com/google/zxing/core/${ZXING_VER}/core-${ZXING_VER}.jar"
)
if [ -z "${ZXING_JAR:-}" ]; then
  CACHE_DIR="${HOME}/.cache/jetunnel"
  ZXING_JAR="$CACHE_DIR/zxing-core-${ZXING_VER}.jar"
fi
if [ ! -f "$ZXING_JAR" ] || ! unzip -l "$ZXING_JAR" 2>/dev/null | grep "QRCodeReader" >/dev/null; then
  mkdir -p "$(dirname "$ZXING_JAR")"
  ok=""
  for u in "${ZXING_URLS[@]}"; do
    echo "unduh ZXing core: $u"
    # catatan: grep tanpa -q (pipefail + -q memutus pipe unzip -> SIGPIPE)
    if curl -sfL --retry 2 -A "Mozilla/5.0" -o "$ZXING_JAR" "$u" \
       && unzip -l "$ZXING_JAR" 2>/dev/null | grep "QRCodeReader" >/dev/null; then
      ok=1; break
    fi
  done
  [ -n "$ok" ] || { echo "ERROR: gagal mengunduh ZXing core (coba set ZXING_JAR manual)" >&2; exit 1; }
fi
echo "ZXing core: $ZXING_JAR ($(wc -c < "$ZXING_JAR") bytes)"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -Xlint:-options \
      -cp "$ZXING_JAR" \
      -d "$WORK/classes" \
      "$HERE/src/com/oneftunnel/auto/AutoConfigActivity.java" \
      "$HERE/../appupdate/src/com/oneftunnel/update/AppUpdater.java" \
      "$HERE/../appupdate/src/com/oneftunnel/update/UpdateFileProvider.java"

jar cf "$WORK/autoconfig.jar" -C "$WORK/classes" .

# d8 tidak membuat direktori output sendiri; ZXing ikut di-dex bersama
# kelas Config Gratis (satu classes3.dex)
mkdir -p "$WORK/dex"
"$D8" --release --lib "$ANDROID_JAR" --min-api 21 \
      --output "$WORK/dex" "$WORK/autoconfig.jar" "$ZXING_JAR"

mv "$WORK/dex/classes.dex" "$OUT"

# sanity: dex hasil compile harus memuat kode offline-first + URL worker
grep -aq "configs_jetunnel.json" "$OUT" || {
  echo "ERROR: dex hasil tidak berisi kode offline-first (stale?)" >&2
  exit 1
}
grep -aq "tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat URL Worker admin (source salah?)" >&2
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
# banner Beli Akun VPN Premium (permintaan pemilik 2027-01-02)
grep -aq "Beli Akun VPN Premium" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat banner 'Beli Akun VPN Premium'" >&2
  exit 1
}
grep -aq "wa.me/6285888801241" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat link WA admin (wa.me banner Beli Premium)" >&2
  exit 1
}
grep -aq "autoconfig_lockwarn" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat ikon gembok banner Password — source lama?" >&2
  exit 1
}
# AppUpdater: update aplikasi di dalam aplikasi
grep -aq "AppUpdater" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat AppUpdater (update aplikasi di aplikasi)" >&2
  exit 1
}
grep -aq "release-info/update/version.json" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat URL version.json (sumber update)" >&2
  exit 1
}
grep -aq "JETunnel.apk" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat URL APK JETunnel.apk (sumber update)" >&2
  exit 1
}
# tombol bulat Donasi + dialog QRIS
grep -aq "Donasi Server" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat dialog 'Donasi Server' (source lama?)" >&2
  exit 1
}
grep -aq "donasi_qris" "$OUT" || {
  echo "ERROR: dex hasil tidak memuat nama aset donasi_qris (source lama?)" >&2
  exit 1
}
# v8 JETUNNEL: FITUR BARU — Impor Link / Impor File / Impor QR / Salin
# Link / QR / Cadangkan / Pulihkan + library ZXing ikut ter-dex.
for MARK in "Impor Link" "Impor File" "Impor QR" "Cadangkan" "Pulihkan" \
            "Salin Link" "CONFIG KAMU" "my_configs.json"; do
  grep -aq "$MARK" "$OUT" || {
    echo "ERROR: dex tidak memuat fitur baru '$MARK' (source lama?)" >&2
    exit 1
  }
done
for MARK in "com/google/zxing/qrcode/QRCodeReader" \
            "com/google/zxing/qrcode/QRCodeWriter" \
            "com/google/zxing/RGBLuminanceSource"; do
  grep -aq "$MARK" "$OUT" || {
    echo "ERROR: dex tidak memuat ZXing ($MARK) — QR tidak akan jalan" >&2
    exit 1
  }
done
# v8 JETUNNEL: dex WAJIB memuat normalisasi link lama (1ftunnel:// era
# 1FTunnel, aptunnel:// era APTunnel, ftunnel:// hasil bug regex bot) dan
# WAJIB BERSIH dari branding 1FTunnel/APTunnel.
for MARK in "1ftunnel://" "aptunnel://" "ftunnel://"; do
  grep -aq "$MARK" "$OUT" || {
    echo "ERROR: dex tidak memuat normalisasi $MARK — link lama tidak akan bisa dibuka" >&2
    exit 1
  }
done
if grep -aq "1FTunnel" "$OUT"; then
  echo "ERROR: dex masih memuat string '1FTunnel' — branding harus JETunnel (rebrand 2027-01-02)" >&2
  exit 1
fi
if grep -aq "APTunnel" "$OUT"; then
  echo "ERROR: dex masih memuat string 'APTunnel' — branding harus JETunnel" >&2
  exit 1
fi
if grep -aq "com/aptunnel" "$OUT"; then
  echo "ERROR: dex masih memuat package com/aptunnel lama" >&2
  exit 1
fi
# Halaman PROMO WA tetap TERHAPUS (permintaan pemilik 2026-12-31 'hapus
# beresihkan promo wa') — dex TIDAK BOLEH lagi memuat PromoWaActivity.
# Link wa.me admin kembali DISENGAJA lewat banner "Beli Akun VPN Premium"
# (permintaan pemilik 2027-01-02); kehadirannya diwajibkan pada cek banner.
grep -aq "PromoWaActivity" "$OUT" && {
  echo "ERROR: dex masih memuat PromoWaActivity — fitur Promo WA harus sudah dihapus total" >&2
  exit 1
}
# Fitur KUOTA config DIHAPUS TOTAL atas permintaan pemilik 2026-12-30
grep -aq "buildUsageRow" "$OUT" && {
  echo "ERROR: dex masih memuat sisa baris kuota (buildUsageRow) — fitur kuota harus sudah dihapus" >&2
  exit 1
}
grep -aq "Kuota " "$OUT" && {
  echo "ERROR: dex masih memuat label 'Kuota ' — fitur kuota harus sudah dihapus" >&2
  exit 1
}
# Fitur INDIKATOR PERSENTASE SERVER DIHAPUS TOTAL atas permintaan
# pemilik 2026-12-30 — dex TIDAK BOLEH memuat sisa indikator.
for MARK in "Kestabilan" "STATUS SERVER" "Belum diuji" "OFFLINE" \
            "retestNow" "aptunnel-metrics" "CardHud"; do
  grep -aq "$MARK" "$OUT" && {
    echo "ERROR: dex masih memuat sisa indikator persentase ('$MARK') — fitur harus sudah dihapus total" >&2
    exit 1
  }
done
# FITUR TAHUN BARU DIHAPUS TOTAL atas permintaan pemilik 2026-12-31.
for MARK in "NewYearGreeting" "workers.dev/greeting" "banner_tahunbaru" \
            "lagu.ogg" "petasan.ogg"; do
  grep -aq "$MARK" "$OUT" && {
    echo "ERROR: dex masih memuat sisa fitur tahun baru ('$MARK') — harus sudah dihapus total" >&2
    exit 1
  }
done
# Fitur pengumuman admin (/announce) DIHAPUS TOTAL atas permintaan
# pemilik 2026-12-29.
for MARK in "aptunnel_announce" "aptunnel_pengumuman2" "Announcer"; do
  grep -aq "$MARK" "$OUT" && {
    echo "ERROR: dex masih memuat sisa fitur /announce ('$MARK') — harus sudah dihapus" >&2
    exit 1
  }
done
if grep -aq "UpdateChecker" "$OUT"; then
  echo "ERROR: dex hasil memuat UpdateChecker — pakai nama kelas AppUpdater" >&2
  exit 1
fi
if grep -aq "autoconfig_bg" "$OUT"; then
  echo "ERROR: dex masih memuat autoconfig_bg — halaman Config Gratis tanpa gambar latar (source lama?)" >&2
  exit 1
fi
echo "OK: $OUT ($(wc -c < "$OUT") bytes)"

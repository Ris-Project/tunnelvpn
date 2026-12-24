#!/usr/bin/env bash
# Compile UpdateChecker (Java) -> classes3.dex untuk rebrand.sh.
# (Fitur Config Otomatis/AutoConfigActivity sudah DIHAPUS — v183; dex ini
#  kini hanya berisi kelas auto-update UpdateChecker.)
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
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="${ANDROID_JAR:?set ANDROID_JAR=/path/to/android.jar}"
D8="${D8:?set D8=/path/to/d8}"
OUT="${1:-$HERE/classes3.dex}"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -Xlint:-options \
      -d "$WORK/classes" \
      "$HERE"/src/com/aptunnel/auto/*.java

jar cf "$WORK/autoconfig.jar" -C "$WORK/classes" .

# d8 tidak membuat direktori output sendiri
mkdir -p "$WORK/dex"
"$D8" --release --lib "$ANDROID_JAR" --min-api 21 \
      --output "$WORK/dex" "$WORK/autoconfig.jar"

mv "$WORK/dex/classes.dex" "$OUT"

# sanity: dex hasil compile harus berisi kelas UpdateChecker (auto-update)
# dan TIDAK lagi berisi AutoConfigActivity (fitur Config Otomatis dihapus)
grep -aq "UpdateChecker" "$OUT" || {
  echo "ERROR: dex hasil tidak berisi kelas UpdateChecker (auto-update)" >&2
  exit 1
}
grep -aq "AutoConfigActivity" "$OUT" && {
  echo "ERROR: dex hasil masih berisi AutoConfigActivity (fitur sudah dihapus)" >&2
  exit 1
}
echo "OK: $OUT ($(wc -c < "$OUT") bytes)"

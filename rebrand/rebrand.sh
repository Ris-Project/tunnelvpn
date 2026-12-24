#!/usr/bin/env bash
# Rebrand 1FTunnel v0.7.26 -> APTunnel dan rebuild APK (unsigned).
# Dipakai lokal dan oleh CI (.github/workflows/build-aptunnel.yml).
# Butuh: java, python3, dan APKTOOL_JAR (path jar apktool).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APKTOOL_JAR="${APKTOOL_JAR:?set APKTOOL_JAR=/path/to/apktool.jar}"
# jadikan absolut — script akan cd ke dalam build dir, path relatif tak lagi valid
APKTOOL_JAR="$(realpath "$APKTOOL_JAR")"
BASE_APK="$ROOT/rebrand/base/1ftunnel-v0.7.26.apk"
WORK="$ROOT/rebrand/build"
OUT="$ROOT/rebrand/APTunnel-unsigned.apk"

rm -rf "$WORK"
mkdir -p "$WORK"

echo "==> decode $BASE_APK"
java -jar "$APKTOOL_JAR" d -f --no-debug-info -q -o "$WORK/src" "$BASE_APK"
cd "$WORK/src"

echo "==> patch: 1FTunnel -> APTunnel (values + smali + manifest)"
# smali literal (judul notifikasi, User-Agent, dll)
grep -rl "1FTunnel" smali* | xargs sed -i 's/1FTunnel/APTunnel/g'
# resource strings/arrays (app_name, dsb) di semua locale
find res -name '*.xml' -exec grep -l "1FTunnel" {} \; | xargs -r sed -i 's/1FTunnel/APTunnel/g'
sed -i 's/1FTunnel/APTunnel/g' AndroidManifest.xml

echo "==> fix attr Material yang hilang saat dekompilasi"
python3 - "$WORK/src/res/values/attrs.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p).read()
if "state_liftable" not in c:
    add = ('    <attr name="state_liftable" format="boolean" />\n'
           '    <attr name="state_lifted" format="boolean" />\n'
           '    <attr name="state_dragged" format="boolean" />\n'
           '</resources>')
    assert c.count('</resources>') == 1
    open(p, 'w').write(c.replace('</resources>', add))
    print("   attrs.xml: ditambahkan state_liftable/state_lifted/state_dragged")
else:
    print("   attrs.xml: sudah ada, skip")
PY

echo "==> bypass cek signature pada validator konek (smali/x3/k.smali method e)"
# APK rebrand di-sign kunci sendiri -> validator x3/k.e(TunnelConfig), yang
# membandingkan SHA-256 sertifikat dengan milik 1FTunnel asli
# (d5d66658...327d589), menolak dan connect gagal "ERR Invalid config.".
# Method ini dinetralkan agar build rebrand bisa konek.
python3 - "$WORK/src/smali/x3/k.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
pat = re.compile(
    r'\.method public final e\(Lcom/oneftunnel/app/data/model/TunnelConfig;\)Z.*?\.end method',
    re.S)
new = (".method public final e(Lcom/oneftunnel/app/data/model/TunnelConfig;)Z\n"
       "    .locals 1\n\n"
       "    const/4 v0, 0x1\n\n"
       "    return v0\n"
       ".end method")
c2, n = pat.subn(new, c, count=1)
assert n == 1, "validator method x3/k.e(TunnelConfig) tidak ditemukan"
open(p, "w").write(c2)
print("   x3/k.e(TunnelConfig) -> selalu true (cek signature di-bypass)")
PY

echo "==> patch hint impor link: 1ftunnel:// -> aptunnel://"
# hint dialog Impor Link (id + en); parser link tetap menerima 1ftunnel://
# dan builder share tetap membuat 1ftunnel:// agar kompatibel dengan link
# yang beredar di komunitas
find "$WORK/src/res" -name 'strings.xml' -path '*/values*' \
  -exec sed -i 's|1ftunnel://|aptunnel://|g' {} \;

echo "==> ganti link situs & channel jadi WhatsApp (permintaan pemilik)"
# menu drawer yang membuka situs 1forcrkuota.com -> chat WhatsApp pribadi
grep -rl "1forcrkuota\.com" "$WORK/src"/smali* 2>/dev/null | xargs -r \
  sed -i 's|https://www\.1forcrkuota\.com|https://wa.me/6285888801241|g'
# tombol "Gabung Channel" (t.me/OneFTunnel) + link Telegram di About
# -> channel WhatsApp
grep -rl "t\.me/OneFTunnel" "$WORK/src"/smali* 2>/dev/null | xargs -r \
  sed -i 's|https://t\.me/OneFTunnel|https://whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d|g'

echo "==> rebuild (unsigned)"
java -jar "$APKTOOL_JAR" b -q -o "$OUT" "$WORK/src"
echo "==> selesai: $OUT"

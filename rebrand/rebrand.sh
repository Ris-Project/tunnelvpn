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

echo "==> bypass cek signature pada validator konek & ekspor (smali/x3/k.smali)"
# APK rebrand di-sign kunci sendiri -> validator x3/k, yang membandingkan
# SHA-256 sertifikat dengan milik 1FTunnel asli (d5d66658...327d589), menolak:
#   e(TunnelConfig)  -> dipakai jalur connect  -> "ERR Invalid config."
#   d(Z)             -> dipakai jalur ekspor/impor file config -> "Invalid config"
#   c()              -> hasil verifikasi signature (cache), prasyarat d(Z)
# Ketiganya dinetralkan agar build rebrand bisa konek & ekspor.
python3 - "$WORK/src/smali/x3/k.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
bodies = {
    r'\.method public final e\(Lcom/oneftunnel/app/data/model/TunnelConfig;\)Z.*?\.end method':
        (".method public final e(Lcom/oneftunnel/app/data/model/TunnelConfig;)Z\n"
         "    .locals 1\n\n    const/4 v0, 0x1\n\n    return v0\n.end method"),
    r'\.method public final c\(\)Z.*?\.end method':
        ".method public final c()Z\n    .locals 1\n\n    const/4 v0, 0x1\n\n    return v0\n.end method",
    r'\.method public final d\(Z\)Z.*?\.end method':
        ".method public final d(Z)Z\n    .locals 1\n\n    const/4 v0, 0x1\n\n    return v0\n.end method",
}
for pat, new in bodies.items():
    c, n = re.subn(pat, lambda m, new=new: new, c, count=1, flags=re.S)
    assert n == 1, f"method tidak ditemukan: {pat}"
open(p, "w").write(c)
print("   x3/k: e(TunnelConfig), c(), d(Z) -> selalu true (cek signature di-bypass)")
PY

echo "==> patch konstanta SHA-256 sertifikat di native lib & smali (fix ekspor/impor 'Invalid config.')"
# AKAR MASALAH: liboneftunnel-security.so memverifikasi sertifikat APK langsung
# di level NATIVE — membaca /base.apk, parsing APK Signing Block, menghitung
# SHA-256 sertifikat (di-lowercase-kan) lalu membandingkannya dengan konstanta
# hex milik 1FTunnel asli. Patch smali e()/c()/d(Z) di atas TIDAK menetralkan
# ini, sehingga NativeSecurity.encrypt/decrypt tetap melempar
# InvalidConfigException -> toast "Invalid config." saat ekspor/impor config.
# SOLUSI: ganti konstanta hex 64-char dengan SHA-256 sertifikat keystore yang
# dipakai menandatangani build ini (dihitung otomatis di workflow CI dan
# dikirim lewat env SIGNING_CERT_SHA256). Panjang string sama (64 char) jadi
# patch in-place aman (offset adr/adrp tidak berubah).
if [ -z "${SIGNING_CERT_SHA256:-}" ]; then
  echo "   WARNING: SIGNING_CERT_SHA256 tidak diset — cek sertifikat native tetap memakai hash 1FTunnel asli (build lokal unsigned)"
else
  python3 - "$WORK/src" "$SIGNING_CERT_SHA256" <<'PY'
import glob, os, re, sys
root, new_hash = sys.argv[1], sys.argv[2].strip().lower()
assert re.fullmatch(r"[0-9a-f]{64}", new_hash), \
    "SIGNING_CERT_SHA256 harus 64 karakter hex lowercase, dapat: %r" % new_hash
OLD = b"d5d6665868244981a7ce3e9ea543610af83ed3b9c00322f0a7ffed88d327d589"
NEW = new_hash.encode()
targets = sorted(glob.glob(os.path.join(root, "lib", "*", "liboneftunnel-security.so"))) \
        + [os.path.join(root, "smali", "x3", "k.smali")]
assert targets, "target patch hash sertifikat tidak ditemukan"
for p in targets:
    assert os.path.exists(p), f"target hilang: {p}"
    data = open(p, "rb").read()
    n = data.count(OLD)
    assert n == 1, f"{os.path.relpath(p, root)}: konstanta hash ditemukan {n}x (harus tepat 1x)"
    open(p, "wb").write(data.replace(OLD, NEW))
    print(f"   {os.path.relpath(p, root)}: hash sertifikat -> {new_hash}")
PY
fi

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

echo "==> bersihkan sisa '1ftunnel' (lowercase) di smali, res, manifest, assets"
# scheme link, MIME type, tag internal (parser, builder share, backup) —
# diganti aptunnel agar tidak ada '1ftunnel' tersisa di app
grep -rl "1ftunnel" smali* 2>/dev/null | xargs -r sed -i 's/1ftunnel/aptunnel/g'
find res -name '*.xml' -exec grep -l "1ftunnel" {} \; | xargs -r sed -i 's/1ftunnel/aptunnel/g'
sed -i 's/1ftunnel/aptunnel/g' AndroidManifest.xml
sed -i 's/1FTunnel/APTunnel/g; s/1ftunnel/aptunnel/g' assets/licenses/slowdns.txt

echo "==> rename resource ikon & theme (logo_1ftunnel, ic_stat_1ftunnel, Theme.OneFTunnel)"
find res -type f \( -name 'logo_1ftunnel*' -o -name 'ic_stat_1ftunnel*' \) | while read -r f; do
  mv "$f" "$(dirname "$f")/$(basename "$f" | sed 's/logo_1ftunnel/logo_aptunnel/; s/ic_stat_1ftunnel/ic_stat_aptunnel/')"
done
grep -rl "logo_1ftunnel\|ic_stat_1ftunnel\|Theme.OneFTunnel" res AndroidManifest.xml 2>/dev/null | xargs -r \
  sed -i 's/logo_1ftunnel/logo_aptunnel/g; s/ic_stat_1ftunnel/ic_stat_aptunnel/g; s/Theme.OneFTunnel/Theme.APTunnel/g'

echo "==> pasang ikon APTunnel baru (hasil generate)"
cp "$ROOT/rebrand/icons/logo_aptunnel.png" "$WORK/src/res/drawable-nodpi/logo_aptunnel.png"
# ikon launcher per-densitas (48/72/96/144/192px) agar tajam di semua perangkat
# dan terbaca konsisten oleh launcher/resolver (bukan hanya fallback nodpi)
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  cp "$ROOT/rebrand/icons/logo_aptunnel-$d.png" "$WORK/src/res/drawable-$d/logo_aptunnel.png"
done
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  cp "$ROOT/rebrand/icons/ic_stat_aptunnel-$d.png" "$WORK/src/res/drawable-$d/ic_stat_aptunnel.png"
done

echo "==> pasang banner beranda APTunnel (logo + tagline, seperti desain pemilik)"
cp "$ROOT/rebrand/icons/banner_aptunnel.png" "$WORK/src/res/drawable-nodpi/banner_aptunnel.png"
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p).read()
if "banner_aptunnel" in c:
    print("   fragment_home: banner sudah terpasang, skip")
else:
    banner = ('        <ImageView android:layout_width="fill_parent" android:layout_height="140.0dip"'
              ' android:layout_marginBottom="12.0dip" android:background="@drawable/banner_aptunnel"'
              ' android:contentDescription="@string/app_name" />\n')
    anchor = '        <LinearLayout android:orientation="vertical" android:background="@drawable/bg_panel"'
    assert anchor in c, "anchor panel profil tidak ditemukan di fragment_home.xml"
    c = c.replace(anchor, banner + anchor, 1)
    open(p, "w").write(c)
    print("   fragment_home: ImageView banner disisipkan di atas panel profil")
PY

echo "==> ganti ekstensi file config: .1ftnl -> .aptnl"
# builder nama file ekspor (smali) + pesan gagal impor (values/values-in);
# impor sendiri berbasis MIME (octet-stream) jadi file lama tetap bisa diimpor
grep -rl "\.1ftnl" smali* 2>/dev/null | xargs -r sed -i 's/\.1ftnl/.aptnl/g'
find res -name 'strings.xml' -path '*/values*' -exec sed -i 's/\.1ftnl/.aptnl/g' {} \;

echo "==> catatan config 2 baris: 'Config by APTunnel Version <versi>' + 'All Rights Reserved © 2026'"
# template HTML catatan config (smali c4/f0 & c4/i1) memuat <h3>Config by 1FTunnel</h3>
# yang setelah rebrand global menjadi 'Config by APTunnel'. Teksnya diganti menjadi
# DUA BARIS (<br>) dan memuat versi APK (diambil dari versionName apktool.yml,
# jadi otomatis ikut versi APK setiap build). &copy; pakai entity HTML karena
# teks ini dirender WebView, sekaligus aman sebagai string ASCII di smali.
python3 - "$WORK/src" <<'PY'
import glob, os, re, sys
root = sys.argv[1]
ym = open(os.path.join(root, "apktool.yml"), encoding="utf-8").read()
m = re.search(r"^\s*versionName:\s*'?([^'\s]+)'?", ym, re.M)
assert m, "versionName tidak ditemukan di apktool.yml"
ver = m.group(1)
old = "<h3>Config by APTunnel</h3>"
new = f"<h3>Config by APTunnel Version {ver}<br>All Rights Reserved &copy; 2026</h3>"
total = 0
for p in glob.glob(os.path.join(root, "smali*", "**", "*.smali"), recursive=True):
    c = open(p, encoding="utf-8").read()
    n = c.count(old)
    if n:
        open(p, "w", encoding="utf-8").write(c.replace(old, new))
        total += n
        print(f"   {os.path.relpath(p, root)}: {n}x -> 2 baris 'Config by APTunnel Version {ver}' / 'All Rights Reserved (c) 2026'")
assert total >= 3, f"template catatan 'Config by' hanya ditemukan {total}x (harus >= 3)"
print(f"   versi dipakai: {ver} (dari versionName APK)")

# MIGRASI catatan lama: catatan tersimpan sebagai HTML utuh di DALAM data config,
# jadi config lama (dibuat sebelum patch) tetap memuat teks lama walau template
# aplikasi sudah baru. Patch TunnelConfig.getMessage() agar setiap kali catatan
# dibaca (tampilan Beranda, editor, serializer ekspor), SEMUA format catatan lama
# di-upgrade ke format 2 baris sekarang:
#   1. '<h3>Config by APTunnel</h3>'                    (rebrand pertama)
#   2. '<h3>Config by 1FTunnel</h3>'                   (config komunitas asli)
#   3. '<h3>Config by APTunnel 0.7.26 | (c) ... '</h3>' (format 1 baris build sblm)
# Config lama di HP langsung tampil baru tanpa harus dibuat ulang; simpan ulang
# config akan membetulkan data tersimpannya.
#
# KONSEKUENSI + COMPENSATION: getMessage() yang mengubah teks juga mengubah hasil
# serialisasi JSON config, sedangkan validasi impor (s3/b0.a, dipakai juga saat
# impor di t3/p — gagal = IllegalArgumentException) membandingkan checksum
# tersimpan dengan SHA-256 atas JSON hasil re-serialisasi (via getMessage), jadi
# config komunitas lama akan ditolak dengan "Config checksum does not match".
# Karena itu getChecksum() juga dipatch selalu mengembalikan null: validasi
# checksum dilewati (config tanpa checksum memang dilewati dari sananya), dan
# file ekspor tidak lagi menyertakan checksum. Validasi lain (UUID, name, port,
# dst.) tetap berjalan normal.
tp = os.path.join(root, "smali", "com", "oneftunnel", "app", "data", "model", "TunnelConfig.smali")
assert os.path.exists(tp), "TunnelConfig.smali tidak ditemukan"
c = open(tp, encoding="utf-8").read()

old_getter = (".method public final getMessage()Ljava/lang/String;\n"
              "    .locals 1\n\n"
              "    iget-object v0, p0, Lcom/oneftunnel/app/data/model/TunnelConfig;->message:Ljava/lang/String;\n\n"
              "    return-object v0\n"
              ".end method")
# Regex replaceAll (bukan exact-match): config komunitas bisa membawa varian
# teks catatan apa pun, jadi tangkap SEMUA '<h3>Config by ...</h3>' termasuk
# yang nested/multiline. Teks format baru ikut match tapi ter-replace dengan
# isi yang sama (idempoten). $ dan \ tidak ada di teks pengganti, jadi aman
# terhadap aturan escape replaceAll.
regex_old = "(?s)<h3>Config by.*?</h3>"
new_getter = (".method public final getMessage()Ljava/lang/String;\n"
              "    .locals 3\n\n"
              "    iget-object v0, p0, Lcom/oneftunnel/app/data/model/TunnelConfig;->message:Ljava/lang/String;\n\n"
              "    if-eqz v0, :cond_ret\n\n"
              '    const-string v1, "' + regex_old + '"\n\n'
              "    invoke-static {v1}, Ljava/util/regex/Pattern;->compile(Ljava/lang/String;)Ljava/util/regex/Pattern;\n\n"
              "    move-result-object v1\n\n"
              "    invoke-virtual {v1, v0}, Ljava/util/regex/Pattern;->matcher(Ljava/lang/CharSequence;)Ljava/util/regex/Matcher;\n\n"
              "    move-result-object v1\n\n"
              '    const-string v2, "' + new + '"\n\n'
              "    invoke-virtual {v1, v2}, Ljava/util/regex/Matcher;->replaceAll(Ljava/lang/String;)Ljava/lang/String;\n\n"
              "    move-result-object v0\n\n"
              "    :cond_ret\n    return-object v0\n.end method")
assert old_getter in c, "bentuk TunnelConfig.getMessage() tidak sesuai perkiraan"
c = c.replace(old_getter, new_getter, 1)

old_ck = (".method public final getChecksum()Ljava/lang/String;\n"
          "    .locals 1\n\n"
          "    iget-object v0, p0, Lcom/oneftunnel/app/data/model/TunnelConfig;->checksum:Ljava/lang/String;\n\n"
          "    return-object v0\n"
          ".end method")
new_ck = (".method public final getChecksum()Ljava/lang/String;\n"
          "    .locals 1\n\n"
          "    const/4 v0, 0x0\n\n"
          "    return-object v0\n"
          ".end method")
assert old_ck in c, "bentuk TunnelConfig.getChecksum() tidak sesuai perkiraan"
c = c.replace(old_ck, new_ck, 1)

open(tp, "w", encoding="utf-8").write(c)
print("   TunnelConfig.getMessage(): SEMUA varian catatan lama di-upgrade via regex saat dibaca")
print("   TunnelConfig.getChecksum(): selalu null (validasi checksum config dilewati)")
PY

echo "==> set versionCode (harus monoton naik antar build yang dipublish)"
# Dulu: bump +1 dari base -> SEMUA build selalu versionCode 153, file baru tak
# bisa dibedakan dari lama di HP dan update bisa terlewat. Sekarang: CI memberi
# APTUNNEL_VERSION_CODE=152+GITHUB_RUN_NUMBER (monoton naik tiap run, cek di
# workflow), jadi tiap build punya versionCode unik dan makin besar. Build
# lokal tanpa env: fallback bump +1.
python3 - "$WORK/src/apktool.yml" <<'PY'
import os, re, sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
env = os.environ.get("APTUNNEL_VERSION_CODE", "").strip()
if env:
    assert re.fullmatch(r"\d+", env), "APTUNNEL_VERSION_CODE harus angka: %r" % env
    src = "APTUNNEL_VERSION_CODE (CI: 152+run_number)"
else:
    m = re.search(r"versionCode:\s*(\d+)", c)
    assert m, "versionCode tidak ditemukan di apktool.yml"
    env = str(int(m.group(1)) + 1)
    src = "bump otomatis (+1, build lokal)"
c2, n = re.subn(r"versionCode:\s*\d+", f"versionCode: {env}", c, count=1)
assert n == 1, "versionCode tidak ditemukan di apktool.yml"
open(p, "w", encoding="utf-8").write(c2)
print(f"   versionCode -> {env} ({src})")
PY

echo "==> rebuild (unsigned)"
java -jar "$APKTOOL_JAR" b -q -o "$OUT" "$WORK/src"
echo "==> selesai: $OUT"

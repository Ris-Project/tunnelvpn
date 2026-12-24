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

echo "==> catatan config: 'Config by APTunnel' (polos, permintaan pemilik)"
# Template HTML catatan config (smali c4/f0 & c4/i1) memuat <h3>Config by 1FTunnel</h3>
# yang sudah diubah rebrand global menjadi <h3>Config by APTunnel</h3>.
# Catatan default harus PLENG: 'Config by APTunnel' — tanpa versi APK dan tanpa
# '| (c) 2026 All Rights Reserved'. Blok ini hanya memverifikasi template polos,
# dan memastikan tidak ada sisa varian panjang dari eksperimen sebelumnya.
python3 - "$WORK/src" <<'PY'
import glob, os, sys
root = sys.argv[1]
plain = "<h3>Config by APTunnel</h3>"
total = 0
stale = 0
for p in glob.glob(os.path.join(root, "smali*", "**", "*.smali"), recursive=True):
    c = open(p, encoding="utf-8").read()
    total += c.count(plain)
    for bad in ("Config by APTunnel Version", "All Rights Reserved", "&#10003;"):
        stale += c.count(bad)
assert total >= 3, f"template catatan polos 'Config by APTunnel' hanya {total}x (harus >= 3)"
assert stale == 0, f"masih ada {stale} sisa catatan panjang lama di smali"
print(f"   template catatan polos 'Config by APTunnel': {total}x; sisa format lama: 0")
PY

echo "==> beranda: fallback catatan 'Config by APTunnel' untuk config tanpa catatan"
# Kotak Catatan di Beranda (smali f4/j, method V) hanya merender
# config.getMessage(); kalau null/kosong (mis. config Xray atau config hasil
# impor link komunitas yang tidak membawa catatan) kotaknya disembunyikan.
# Patch: saat message null, pakai template catatan yang sama dengan dialog
# (diambil dari c4/i1.smali agar selalu sinkron dengan format catatan di atas),
# sehingga SEMUA config — SSH maupun Xray — selalu punya catatan di Beranda.
python3 - "$WORK/src" <<'PY'
import glob, os, re, sys
root = sys.argv[1]
# 1) ambil baris const-string template catatan dari smali dialog (c4/i1),
#    lalu ganti register targetnya menjadi v0
tpl_line = None
for p in glob.glob(os.path.join(root, "smali*", "c4", "i1.smali")):
    for line in open(p, encoding="utf-8"):
        if "<h3>Config by APTunnel</h3>" in line and line.strip().startswith("const-string"):
            tpl_line = line.strip()
            break
    if tpl_line:
        break
assert tpl_line, "template catatan tidak ditemukan di c4/i1.smali"
tpl_line = re.sub(r"^const-string v\d+", "const-string v0", tpl_line)
# 2) sisipkan fallback di f4/j.smali (Beranda, method V) tepat setelah
#    getMessage() dikembalikan null
patched = 0
for p in glob.glob(os.path.join(root, "smali*", "f4", "j.smali")):
    c = open(p, encoding="utf-8").read()
    old = ("    :goto_c\n"
           "    if-nez v0, :cond_14\n\n"
           "    goto :goto_d\n\n"
           "    :cond_14\n")
    new = ("    :goto_c\n"
           "    if-nez v0, :cond_14\n\n"
           + tpl_line + "\n\n"
           "    :cond_14\n")
    n = c.count(old)
    assert n == 1, f"pola fallback catatan Beranda ditemukan {n}x (harus 1x)"
    c = c.replace(old, new)
    open(p, "w", encoding="utf-8").write(c)
    patched += 1
assert patched >= 1, "f4/j.smali tidak ditemukan"
print("   f4/j: catatan kosong/null di Beranda -> fallback 'Config by APTunnel'")
PY

echo "==> fitur Config Otomatis APTunnel (daftar config dari admin)"
# Aktivitas com.aptunnel.auto.AutoConfigActivity menampilkan daftar config
# admin dan saat di-tap membuka dialog impor bawaan lewat VIEW intent
# aptunnel:// (jalur impor link resmi aplikasi).
#
# OFFLINE-FIRST: daftar config di-BUNDEL ke assets APK saat build
# (configs/configs.json -> assets/configs_aptunnel.json), jadi begitu
# pengguna menginstall, daftar LANGSUNG TAMPIL tanpa internet sama sekali.
# Tombol "Perbarui" tetap mengambil daftar terbaru dari repo GitHub admin
# (3 mirror) dan menyimpannya ke cache internal, jadi config baru muncul
# tanpa build ulang APK. Admin tinggal menambah/mengubah configs/configs.json
# di repo. Lihat configs/PANDUAN-ADMIN.md.
#   1) bundel daftar config bawaan ke assets APK
mkdir -p "$WORK/src/assets"
cp "$ROOT/configs/configs.json" "$WORK/src/assets/configs_aptunnel.json"
echo "   assets/configs_aptunnel.json: $(wc -c < "$WORK/src/assets/configs_aptunnel.json") bytes (bawaan offline)"
#   2) dex aktivitas hasil compile (javac + d8) — WAJIB tersedia.
#      CI meng-compile otomatis setiap build; build lokal pakai
#      rebrand/autoconfig/compile.sh (butuh android.jar + d8 dari SDK).
if [ -z "${AUTOCONFIG_DEX:-}" ]; then
  echo "ERROR: AUTOCONFIG_DEX tidak diset — dex AutoConfigActivity dibutuhkan." >&2
  echo "  Compile dulu: bash rebrand/autoconfig/compile.sh \\$ANDROID_JAR \\$D8" >&2
  echo "  (di CI langkah 'Compile Config Otomatis' mengerjakan ini otomatis)" >&2
  exit 1
fi
AUTOCONFIG_DEX="$(realpath "$AUTOCONFIG_DEX")"
# sanity: dex harus berasal dari source TERBARU (punya kode offline-first
# dan auto-update UpdateChecker)
if ! grep -aq "configs_aptunnel.json" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX dex lama/stale — tidak berisi kode offline-first." >&2
  echo "  Compile ulang: bash rebrand/autoconfig/compile.sh" >&2
  exit 1
fi
if ! grep -aq "UpdateChecker" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX dex lama/stale — tidak berisi kelas UpdateChecker." >&2
  echo "  Compile ulang: bash rebrand/autoconfig/compile.sh" >&2
  exit 1
fi
echo "   dex aktivitas: $AUTOCONFIG_DEX ($(wc -c < "$AUTOCONFIG_DEX") bytes)"
#   3) daftarkan aktivitas di AndroidManifest
python3 - "$WORK/src/AndroidManifest.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "AutoConfigActivity" in c:
    print("   manifest: aktivitas sudah terdaftar, skip")
else:
    act = ('    <activity android:exported="false" '
           'android:name="com.aptunnel.auto.AutoConfigActivity" />\n')
    assert c.count("</application>") == 1, "</application> tidak unik di manifest"
    c = c.replace("</application>", act + "</application>")
    open(p, "w", encoding="utf-8").write(c)
    print("   manifest: com.aptunnel.auto.AutoConfigActivity terdaftar (exported=false)")
PY
#   4) beranda: banner jadi clickable + tombol 'Config Otomatis' di bawahnya
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "onOpenAutoConfig" in c:
    print("   fragment_home: tombol Config Otomatis sudah ada, skip")
else:
    banner_old = ('        <ImageView android:layout_width="fill_parent" android:layout_height="140.0dip"'
                  ' android:layout_marginBottom="12.0dip" android:background="@drawable/banner_aptunnel"'
                  ' android:contentDescription="@string/app_name" />\n')
    banner_new = ('        <ImageView android:layout_width="fill_parent" android:layout_height="140.0dip"'
                  ' android:layout_marginBottom="8.0dip" android:background="@drawable/banner_aptunnel"'
                  ' android:clickable="true" android:focusable="true" android:contentDescription="@string/app_name"'
                  ' android:onClick="onOpenAutoConfig" />\n'
                  '        <Button android:id="@+id/btn_auto_config" android:layout_width="fill_parent"'
                  ' android:layout_height="wrap_content" android:layout_marginBottom="12.0dip"'
                  ' android:onClick="onOpenAutoConfig" android:text="Config Otomatis (config terbaru dari Admin)" />\n')
    assert banner_old in c, "blok banner beranda tidak ditemukan di fragment_home.xml"
    c = c.replace(banner_old, banner_new, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   fragment_home: banner clickable + tombol 'Config Otomatis' disisipkan")
PY
#   5) metode pembuka aktivitas di MainActivity (dipanggil android:onClick)
python3 - "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "onOpenAutoConfig" in c:
    print("   MainActivity: metode pembuka sudah ada, skip")
else:
    meth = ("\n.method public onOpenAutoConfig(Landroid/view/View;)V\n"
            "    .locals 2\n\n"
            "    new-instance v0, Landroid/content/Intent;\n\n"
            "    const-class v1, Lcom/aptunnel/auto/AutoConfigActivity;\n\n"
            "    invoke-direct {v0, p0, v1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V\n\n"
            "    invoke-virtual {p0, v0}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V\n\n"
            "    return-void\n"
            ".end method\n")
    if not c.endswith("\n"):
        c += "\n"
    open(p, "w", encoding="utf-8").write(c + meth)
    print("   MainActivity: metode onOpenAutoConfig ditambahkan")
PY
#   6) auto-update: sisipkan pemanggil UpdateChecker.onLaunch di akhir onCreate
#      launcher (MainActivity) — tiap aplikasi dibuka, UpdateChecker mengecek
#      versi baru (release-info branch) dan menawarkan update dengan progres %
#      di dalam aplikasi (tanpa browser).
#      CATATAN: onCreate memakai .locals 19 sehingga p0 = v19 — invoke-static
#      biasa hanya menerima register v0-v15, jadi p0 harus dipindah ke v0
#      dengan move-object/from16 dulu (pola yang sama dengan kode asli).
python3 - "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "UpdateChecker" in c:
    print("   MainActivity: hook UpdateChecker sudah ada, skip")
else:
    m = re.search(r'(\.method public final onCreate\(Landroid/os/Bundle;\)V\n)(.*?)(\.end method)', c, re.S)
    assert m, "onCreate MainActivity tidak ditemukan"
    body = m.group(2)
    n = body.count("    return-void")
    assert n == 1, f"return-void onCreate MainActivity ditemukan {n}x (harus 1)"
    hook = ("    move-object/from16 v0, p0\n\n"
            "    invoke-static {v0}, Lcom/aptunnel/auto/UpdateChecker;->onLaunch"
            "(Landroid/app/Activity;)V\n\n")
    new_body = body.replace("    return-void", hook + "    return-void", 1)
    c = c[:m.start(2)] + new_body + c[m.end(2):]
    open(p, "w", encoding="utf-8").write(c)
    print("   MainActivity: hook UpdateChecker->onLaunch disisipkan di akhir onCreate")
PY
#   7) auto-update: izin pasang paket (PackageInstaller, Android 8+)
python3 - "$WORK/src/AndroidManifest.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "REQUEST_INSTALL_PACKAGES" in c:
    print("   manifest: permission update sudah ada, skip")
else:
    assert c.count("</manifest>") == 1, "</manifest> tidak unik di manifest"
    c = c.replace("</manifest>",
                  '    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />\n'
                  '</manifest>')
    open(p, "w", encoding="utf-8").write(c)
    print("   manifest: REQUEST_INSTALL_PACKAGES ditambahkan (auto-update)")
PY

echo "==> set versionCode (monoton naik antar build yang dipublish)"
# Tetap dipertahankan walau konten di-revert ke 37dd2f8: kalau versionCode
# balik ke 153, build baru tidak bisa ter-install menggantikan APK release
# terakhir (165) karena Android menolak downgrade. CI memberi
# APTUNNEL_VERSION_CODE=152+GITHUB_RUN_NUMBER (monoton naik tiap run);
# build lokal tanpa env: fallback bump +1.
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

echo "==> sisipkan classes3.dex (aktivitas Config Otomatis) ke APK"
# apktool hanya menggabungkan dex dari smali — dex hasil compile javac+d8
# disisipkan langsung ke zip APK unsigned (zipalign + apksigner jalan setelah
# ini di workflow, jadi alignment/signature aman). Base APK hanya punya
# classes.dex + classes2.dex, jadi classes3.dex belum ada.
python3 - "$OUT" "$AUTOCONFIG_DEX" <<'PY'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
data = open(dex, "rb").read()
assert data[:4] == b"dex\n", "AUTOCONFIG_DEX bukan file dex valid"
with zipfile.ZipFile(apk, "a") as z:
    assert "classes3.dex" not in z.namelist(), "classes3.dex sudah ada di APK"
    z.writestr("classes3.dex", data, compress_type=zipfile.ZIP_DEFLATED)
print(f"   classes3.dex disisipkan: {len(data)} bytes")
PY

echo "==> selesai: $OUT"

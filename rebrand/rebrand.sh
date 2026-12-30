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

echo "==> kredit developer & label channel WhatsApp (permintaan pemilik)"
# Footer About: "APTunnel by 1FORCR" -> "APTunnel by RiswanTSM".
# HARUS dijalankan SEBELUM replace 1FORCR di bawahnya, agar tidak berubah
# menjadi "APTunnel by APTunnel".
grep -rl "by 1FORCR" res smali* assets 2>/dev/null | xargs -r \
  sed -i 's/APTunnel by 1FORCR/APTunnel by RiswanTSM/g; s/1FTunnel by 1FORCR/APTunnel by RiswanTSM/g'
# Sisa kredit 1FORCR -> APTunnel: nama developer di panel Developer & Komunitas
# (hardcoded di fragment_about.xml), poin 5-6 Syarat & Ketentuan (values +
# values-in), dan baris "Developer: 1FORCR" pada dialog info aplikasi
# (smali a4/a.smali).
grep -rl "1FORCR" res smali* assets 2>/dev/null | xargs -r \
  sed -i 's/1FORCR/APTunnel/g'
# Teks channel Telegram -> Channel WhatsApp resmi: CHANNEL WA APPTUNNEL.
# Menyentuh judul panel, deskripsi, tombol, pesan error tanpa aplikasi WhatsApp,
# serta baris kontak di Kebijakan Privasi & Syarat (values + values-in;
# locale lain tidak memuat string ini sehingga fallback ke values/).
find res -name 'strings.xml' -path '*/values*' -exec sed -i \
  -e 's/Channel Telegram resmi/Channel WhatsApp resmi/g' \
  -e 's/Official Telegram channel/Official WhatsApp channel/g' \
  -e 's/Gabung @OneFTunnel/Gabung CHANNEL WA APPTUNNEL/g' \
  -e 's/Join @OneFTunnel/Join CHANNEL WA APPTUNNEL/g' \
  -e 's/Buka Channel Telegram/Buka Channel WhatsApp/g' \
  -e 's/Open Telegram Channel/Open WhatsApp Channel/g' \
  -e 's/membuka channel Telegram/membuka channel WhatsApp/g' \
  -e 's/open the Telegram channel/open the WhatsApp channel/g' \
  -e 's/Tombol Telegram dan toko/Tombol WhatsApp dan toko/g' \
  -e 's/The Telegram and store buttons/The WhatsApp and store buttons/g' \
  -e 's/Telegram @OneFTunnel atau grup @Oneftnl\./Channel WhatsApp APTunnel./g' \
  -e 's/Telegram @OneFTunnel or the @Oneftnl group\./WhatsApp channel APTunnel./g' \
  {} \;
# Label "Telegram:" pada teks info aplikasi (URL-nya sudah WhatsApp) -> "Channel WA:"
grep -rl "Telegram: https://whatsapp\.com/channel" smali* 2>/dev/null | xargs -r \
  sed -i 's|Telegram: https://whatsapp\.com/channel|Channel WA: https://whatsapp.com/channel|g'
# verifikasi: kredit & channel WA wajib terpasang — build gagal kalau tidak
if grep -rq "1FORCR" res smali* assets 2>/dev/null; then
  echo "ERROR: masih ada sisa '1FORCR' setelah patch kredit" >&2; exit 1
fi
if grep -rq "OneFTunnel\|Oneftnl" res/values*/strings.xml 2>/dev/null; then
  echo "ERROR: masih ada handle channel lama (@OneFTunnel/@Oneftnl) di strings" >&2; exit 1
fi
grep -q "APTunnel by RiswanTSM" res/layout/fragment_about.xml \
  || { echo "ERROR: footer 'APTunnel by RiswanTSM' tidak terpasang" >&2; exit 1; }
grep -q "CHANNEL WA APPTUNNEL" res/values-in/strings.xml \
  || { echo "ERROR: label 'CHANNEL WA APPTUNNEL' tidak terpasang" >&2; exit 1; }
grep -q "Buka Channel WhatsApp" res/values-in/strings.xml \
  || { echo "ERROR: tombol 'Buka Channel WhatsApp' tidak terpasang" >&2; exit 1; }
echo "   kredit RiswanTSM + channel WA: terpasang"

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
# Banner TAHUN BARU (permintaan pemilik 2026-12-28): digambar kode saat
# saklar /banner_on lewat Bot; OFF -> banner Beranda kembali semula.
test -f "$ROOT/rebrand/assets/banner_tahunbaru.png" \
  || { echo "ERROR: rebrand/assets/banner_tahunbaru.png tidak ada (jalankan scripts/gen_banner_tahunbaru.py)" >&2; exit 1; }
cp "$ROOT/rebrand/assets/banner_tahunbaru.png" "$WORK/src/res/drawable-nodpi/banner_tahunbaru.png"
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

echo "==> tombol 'Gabung Grup WA SniffConfig' di bawah 'Gabung Channel' (permintaan pemilik)"
# 1) id baru waGroupButton (0x7f090333 = max id type=id + 1) di ids.xml + public.xml
python3 - "$WORK/src/res/values/ids.xml" "$WORK/src/res/values/public.xml" <<'PY'
import sys
ids_p, pub_p = sys.argv[1], sys.argv[2]
c = open(ids_p).read()
if 'name="waGroupButton"' in c:
    print("   ids.xml: waGroupButton sudah ada, skip")
else:
    anchor = '<item type="id" name="telegramChannelButton" />'
    assert anchor in c, "anchor telegramChannelButton tidak ada di ids.xml"
    open(ids_p, "w").write(c.replace(
        anchor,
        anchor + '\n    <item type="id" name="waGroupButton" />', 1))
p = open(pub_p).read()
if 'name="waGroupButton"' in p:
    print("   public.xml: waGroupButton sudah ada, skip")
else:
    assert 'id="0x7f090333"' not in p, "id 0x7f090333 sudah dipakai resource lain!"
    anchor = '<public type="id" name="telegramChannelButton" id="0x7f090294" />'
    assert anchor in p, "anchor telegramChannelButton tidak ada di public.xml"
    open(pub_p, "w").write(p.replace(
        anchor,
        anchor + '\n    <public type="id" name="waGroupButton" id="0x7f090333" />', 1))
print("   ids.xml + public.xml: waGroupButton = 0x7f090333")
PY
# 2) tombol baru di fragment_home.xml, tepat di bawah tombol Gabung Channel
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "waGroupButton" in c:
    print("   fragment_home: tombol grup WA sudah ada, skip")
else:
    m = re.search(
        r'<com\.google\.android\.material\.button\.MaterialButton [^>]*'
        r'android:id="@id/telegramChannelButton"[^>]*>',
        c)
    assert m, "elemen tombol Gabung Channel tidak ditemukan di fragment_home.xml"
    btn = ('\n                <com.google.android.material.button.MaterialButton android:textSize="13.0sp"'
           ' android:id="@id/waGroupButton"'
           ' android:layout_width="fill_parent" android:layout_height="wrap_content"'
           ' android:layout_marginTop="8.0dip"'
           ' android:text="Gabung Grup WA SniffConfig" app:icon="@drawable/ic_link_action"'
           ' app:iconSize="18.0dip" style="@style/Widget.OneFTunnel.Button.Secondary" />')
    c = c.replace(m.group(0), m.group(0) + btn, 1)
    open(p, "w").write(c)
    print("   fragment_home: tombol 'Gabung Grup WA SniffConfig' ditambahkan")
PY
# 3) f4/a.smali: selector 0x6 -> URL grup WA; selector 0x5 (channel) tetap URL channel
#    (blok default packed-switch memegang kasus channel; selector lain >=5 juga
#    jatuh ke sini, jadi dibedakan lewat if-ne)
python3 - "$WORK/src/smali/f4/a.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "chat.whatsapp.com/EBhiLCEwVouDILGPO3fdH3" in c:
    print("   f4/a: URL grup WA sudah ada, skip")
else:
    pat = (r'sget-object v0, Lf4/j;->E0:Ll5/p;\s*\n\s*'
           r'const-string v0, "https://whatsapp\.com/channel/0029Vb96X3y3gvWdvI5MmU3d"\s*\n\s*'
           r'invoke-virtual \{v5, v0\}, Lf4/j;->P\(Ljava/lang/String;\)V')
    new = ('    const/4 v6, 0x6\n\n'
           '    if-ne v0, v6, :cond_apt_chnl\n\n'
           '    const-string v0, "https://chat.whatsapp.com/EBhiLCEwVouDILGPO3fdH3?s=cl&p=a&iam=2"\n\n'
           '    goto :goto_apt_open\n\n'
           '    :cond_apt_chnl\n'
           '    sget-object v0, Lf4/j;->E0:Ll5/p;\n\n'
           '    const-string v0, "https://whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d"\n\n'
           '    :goto_apt_open\n'
           '    invoke-virtual {v5, v0}, Lf4/j;->P(Ljava/lang/String;)V')
    c2, n = re.subn(pat, lambda _: new, c, count=1)
    assert n == 1, "blok default f4/a (URL channel) tidak unik"
    open(p, "w").write(c2)
    print("   f4/a: selector 0x6 -> grup WA SniffConfig (0x5 tetap channel)")
PY
# 4) f4/j.smali: pasang listener tombol baru (findViewById root binding + selector 0x6)
python3 - "$WORK/src/smali/f4/j.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "0x7f090333" in c:
    print("   f4/j: listener grup WA sudah dipasang, skip")
else:
    pat = (r'iget-object v0, v0, Lv3/f;->x:Lcom/google/android/material/button/MaterialButton;\s*\n\s*'
           r'new-instance v2, Lf4/a;\s*\n\s*'
           r'const/4 v3, 0x5\s*\n\s*'
           r'invoke-direct \{v2, v1, v3\}, Lf4/a;-><init>\(Lf4/j;I\)V\s*\n\s*'
           r'invoke-virtual \{v0, v2\}, Landroid/view/View;->setOnClickListener\(Landroid/view/View\$OnClickListener;\)V')
    m = re.search(pat, c)
    assert m, "blok attach tombol channel (field x) tidak ditemukan di f4/j.smali"
    add = ('\n\n'
           '    invoke-virtual {v1}, Lf4/j;->N()Lv3/f;\n\n'
           '    move-result-object v0\n\n'
           '    iget-object v0, v0, Lv3/f;->a:Landroidx/core/widget/NestedScrollView;\n\n'
           '    const v3, 0x7f090333\n\n'
           '    invoke-static {v0, v3}, Lh/a;->t(Landroid/view/View;I)Landroid/view/View;\n\n'
           '    move-result-object v0\n\n'
           '    check-cast v0, Lcom/google/android/material/button/MaterialButton;\n\n'
           '    new-instance v2, Lf4/a;\n\n'
           '    const/4 v3, 0x6\n\n'
           '    invoke-direct {v2, v1, v3}, Lf4/a;-><init>(Lf4/j;I)V\n\n'
           '    invoke-virtual {v0, v2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V')
    c = c.replace(m.group(0), m.group(0) + add, 1)
    open(p, "w").write(c)
    print("   f4/j: tombol grup WA (0x7f090333) -> listener selector 0x6")
PY
# verifikasi tombol grup WA: id, layout, listener smali, URL — build gagal kalau tidak lengkap
grep -q 'name="waGroupButton" id="0x7f090333"' res/values/public.xml \
  || { echo "ERROR: id waGroupButton tidak ada di public.xml" >&2; exit 1; }
grep -q "waGroupButton" res/values/ids.xml \
  || { echo "ERROR: item waGroupButton tidak ada di ids.xml" >&2; exit 1; }
grep -q "Gabung Grup WA SniffConfig" res/layout/fragment_home.xml \
  || { echo "ERROR: tombol 'Gabung Grup WA SniffConfig' tidak ada di fragment_home.xml" >&2; exit 1; }
grep -q "chat.whatsapp.com/EBhiLCEwVouDILGPO3fdH3" smali/f4/a.smali \
  || { echo "ERROR: URL grup WA tidak ada di smali/f4/a.smali" >&2; exit 1; }
grep -q "0x7f090333" smali/f4/j.smali \
  || { echo "ERROR: listener tombol grup WA (0x7f090333) tidak dipasang di f4/j.smali" >&2; exit 1; }
echo "   tombol grup WA SniffConfig: terpasang"

echo "==> sembunyikan tombol 'Gabung Channel' di Beranda (permintaan pemilik 2026-12-28)"
# Tombol telegramChannelButton ('Gabung Channel' / 'Join Channel') pada panel
# profil Beranda disembunyikan TOTAL: ukuran 0dip + visibility gone — view
# tetap ADA di layout supaya view binding & listener smali (f4/j selector 0x5)
# tidak NPE, dan 0dip membuat AdaptiveButtonRow tidak menyisakan celah kosong
# (helper onMeasure-nya mengukur semua anak tanpa menyaring GONE).
# Tombol 'Coba Lagi' (reconnectButton) TETAP tampil.
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
m = re.search(r'<com\.google\.android\.material\.button\.MaterialButton [^>]*android:id="@id/telegramChannelButton"[^>]*/>', c)
assert m, "tombol telegramChannelButton tidak ditemukan di fragment_home.xml"
tag = m.group(0)
if 'android:visibility="gone"' in tag:
    print("   fragment_home: tombol Gabung Channel sudah disembunyikan, skip")
else:
    new_tag = tag.replace(
        'android:layout_width="fill_parent" android:layout_height="wrap_content"',
        'android:layout_width="0.0dip" android:layout_height="0.0dip" '
        'android:visibility="gone"', 1)
    assert new_tag != tag, "atribut ukuran tombol Gabung Channel tidak cocok"
    c = c[:m.start()] + new_tag + c[m.end():]
    open(p, "w", encoding="utf-8").write(c)
    print("   fragment_home: tombol 'Gabung Channel' disembunyikan (0dip + gone)")
PY
grep 'android:id="@id/telegramChannelButton"' "$WORK/src/res/layout/fragment_home.xml" | \
  grep -q 'android:visibility="gone"' \
  || { echo "ERROR: tombol Gabung Channel tidak tersembunyi di fragment_home.xml" >&2; exit 1; }
echo "   tombol 'Gabung Channel' Beranda: tersembunyi"

echo "==> teks berjalan pelangi 'DILARANG KERAS' di bawah banner (permintaan pemilik)"
# 1) id baru marqueeWarningText (0x7f090334) di ids.xml + public.xml
python3 - "$WORK/src/res/values/ids.xml" "$WORK/src/res/values/public.xml" <<'PY'
import sys
ids_p, pub_p = sys.argv[1], sys.argv[2]
c = open(ids_p).read()
if 'name="marqueeWarningText"' in c:
    print("   ids.xml: marqueeWarningText sudah ada, skip")
else:
    anchor = '<item type="id" name="waGroupButton" />'
    assert anchor in c, "anchor waGroupButton tidak ada di ids.xml"
    open(ids_p, "w").write(c.replace(
        anchor,
        anchor + '\n    <item type="id" name="marqueeWarningText" />', 1))
p = open(pub_p).read()
if 'name="marqueeWarningText"' in p:
    print("   public.xml: marqueeWarningText sudah ada, skip")
else:
    assert 'id="0x7f090334"' not in p, "id 0x7f090334 sudah dipakai resource lain!"
    anchor = '<public type="id" name="waGroupButton" id="0x7f090333" />'
    assert anchor in p, "anchor waGroupButton tidak ada di public.xml"
    open(pub_p, "w").write(p.replace(
        anchor,
        anchor + '\n    <public type="id" name="marqueeWarningText" id="0x7f090334" />', 1))
print("   ids.xml + public.xml: marqueeWarningText = 0x7f090334")
PY
# 2) TextView berjalan di fragment_home.xml, tepat di bawah banner / di atas panel profil
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "marqueeWarningText" in c:
    print("   fragment_home: teks berjalan sudah ada, skip")
else:
    m = re.search(r'<ImageView [^>]*banner_aptunnel[^>]*/>', c)
    assert m, "banner tidak ditemukan di fragment_home.xml"
    tv = ('\n        <TextView android:textSize="13.0sp" android:textStyle="bold"'
          ' android:id="@id/marqueeWarningText"'
          ' android:layout_width="fill_parent" android:layout_height="wrap_content"'
          ' android:layout_marginBottom="10.0dip"'
          ' android:background="@drawable/bg_title_pill"'
          ' android:singleLine="true" android:ellipsize="marquee"'
          ' android:marqueeRepeatLimit="marquee_forever" android:scrollHorizontally="true"'
          ' android:gravity="center"'
          ' android:text="\U0001F4E2 Gunakan dengan bijak, resiko ditanggung sendiri! \u203A" />')
    c = c.replace(m.group(0), m.group(0) + tv, 1)
    open(p, "w").write(c)
    print("   fragment_home: TextView berjalan ditambahkan di bawah banner")
PY
# 3) f4/j.smali: isi teks pelangi (Html.fromHtml) + setSelected(true) agar marquee benar jalan
python3 - "$WORK/src/smali/f4/j.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "0x7f090334" in c:
    print("   f4/j: teks pelangi sudah dipasang, skip")
else:
    pat = (r'const v3, 0x7f090333\s*\n\s*'
           r'invoke-static \{v0, v3\}, Lh/a;->t\(Landroid/view/View;I\)Landroid/view/View;\s*\n\s*'
           r'move-result-object v0\s*\n\s*'
           r'check-cast v0, Lcom/google/android/material/button/MaterialButton;\s*\n\s*'
           r'new-instance v2, Lf4/a;\s*\n\s*'
           r'const/4 v3, 0x6\s*\n\s*'
           r'invoke-direct \{v2, v1, v3\}, Lf4/a;-><init>\(Lf4/j;I\)V\s*\n\s*'
           r'invoke-virtual \{v0, v2\}, Landroid/view/View;->setOnClickListener\(Landroid/view/View\$OnClickListener;\)V')
    m = re.search(pat, c)
    assert m, "blok tombol grup WA tidak ditemukan di f4/j.smali"
    html = ("\U0001F4E2  Gunakan dengan bijak, "
            "<font color='#33ccff'>resiko ditanggung sendiri!</font>  \u203A")
    add = ('\n\n'
           '    invoke-virtual {v1}, Lf4/j;->N()Lv3/f;\n\n'
           '    move-result-object v0\n\n'
           '    iget-object v0, v0, Lv3/f;->a:Landroidx/core/widget/NestedScrollView;\n\n'
           '    const v3, 0x7f090334\n\n'
           '    invoke-static {v0, v3}, Lh/a;->t(Landroid/view/View;I)Landroid/view/View;\n\n'
           '    move-result-object v0\n\n'
           '    check-cast v0, Landroid/widget/TextView;\n\n'
           f'    const-string v3, "{html}"\n\n'
           '    invoke-static {v3}, Landroid/text/Html;->fromHtml(Ljava/lang/String;)Landroid/text/Spanned;\n\n'
           '    move-result-object v3\n\n'
           '    invoke-virtual {v0, v3}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V\n\n'
           '    sget-object v3, Landroid/text/TextUtils$TruncateAt;->MARQUEE:Landroid/text/TextUtils$TruncateAt;\n\n'
           '    invoke-virtual {v0, v3}, Landroid/widget/TextView;->setEllipsize(Landroid/text/TextUtils$TruncateAt;)V\n\n'
           '    const/4 v3, 0x1\n\n'
           '    invoke-virtual {v0, v3}, Landroid/widget/TextView;->setSelected(Z)V')
    c = c.replace(m.group(0), m.group(0) + add, 1)
    open(p, "w").write(c)
    print("   f4/j: teks pelangi berjalan (Html.fromHtml + setSelected)")
PY
# verifikasi teks berjalan pelangi
grep -q 'name="marqueeWarningText" id="0x7f090334"' res/values/public.xml \
  || { echo "ERROR: id marqueeWarningText tidak ada di public.xml" >&2; exit 1; }
grep -q "marqueeWarningText" res/values/ids.xml \
  || { echo "ERROR: item marqueeWarningText tidak ada di ids.xml" >&2; exit 1; }
grep -q "marqueeWarningText" res/layout/fragment_home.xml \
  || { echo "ERROR: TextView berjalan tidak ada di fragment_home.xml" >&2; exit 1; }
grep -q "0x7f090334" smali/f4/j.smali \
  || { echo "ERROR: hook teks berjalan (0x7f090334) tidak dipasang di f4/j.smali" >&2; exit 1; }
grep -q "Html;->fromHtml" smali/f4/j.smali \
  || { echo "ERROR: Html.fromHtml tidak ada di f4/j.smali" >&2; exit 1; }
grep -q "setEllipsize(Landroid/text/TextUtils\$TruncateAt;)V" smali/f4/j.smali \
  || { echo "ERROR: setEllipsize(MARQUEE) tidak ada di f4/j.smali" >&2; exit 1; }
grep -q "setSelected(Z)V" smali/f4/j.smali \
  || { echo "ERROR: setSelected tidak ada di f4/j.smali" >&2; exit 1; }
echo "   teks pelangi berjalan 'DILARANG KERAS': terpasang"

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

echo "==> tema navy-biru APTunnel (tampilan & tema kaya di foto pemilik)"
# Reskin penuh v2: navy gelap + panel neon biru ala sci-fi (frame glow), tombol
# connect gradient cyan->biru, pill status hijau neon, bottom nav pill
# mengambang, judul header pill, latar gambar neon (bg_app/bg_config) di
# seluruh halaman — senada layar Config Otomatis (foto pemilik).
#  1) palet warna — values (mode terang) & values-night (mode gelap) dibuat
#     SAMA, aplikasi selalu tampil neon gelap apa pun mode sistem
python3 - "$WORK/src" <<'PY'
import glob, os, re, sys
root = sys.argv[1]
PAL = {
    "surface": "#ff070b08",
    "panel": "#ff0c1a10",
    "panel_soft": "#ff122b18",
    "teal": "#ff2fe262",
    "teal_dark": "#ff9dffab",
    "teal_soft": "#ff14301c",
    "ink": "#ffeefcff",
    "muted": "#ff8fb49e",
    "line": "#ff2e7a4e",
    # status_background/line = latar pill status "APTunnel Tersambung"
    # (bg_status). PILIHAN BARU 2026-12-29 (permintaan pemilik: 'jangan
    # warna hijau solid, poin tidak jelas'): panel gelap + garis neon —
    # senada kartu Config Otomatis, teks putih jadi jelas terbaca
    "status_background": "#f20d1710",
    "status_line": "#ff35e05c",
    "red": "#ffff6b61",
    "red_soft": "#ff3a1d1b",
    "green": "#ff37e37e",
    "blue": "#ff3e7bff",
    "amber": "#fff0b449",
    "warning_background": "#ff3b2f14",
    "warning_line": "#ff8a6d1f",
}
# CATATAN: form_input_stroke / form_toggle_* ada sebagai file selector di
# res/color/ (bukan values) dan merujuk palet (teal/line/ink/panel) — ikut
# neon otomatis. JANGAN mendefinisikannya ulang di values (aapt2 konflik).
files = sorted(set(glob.glob(os.path.join(root, "res", "values", "colors.xml"))
                   + glob.glob(os.path.join(root, "res", "values-night", "colors.xml"))))
assert len(files) == 2, f"colors.xml values/values-night: {files}"
total = 0
for p in files:
    c = open(p, encoding="utf-8").read()
    subs = 0
    for name, hexv in PAL.items():
        c, n = re.subn(r'<color name="%s">[^<]*</color>' % re.escape(name),
                       '<color name="%s">%s</color>' % (name, hexv), c)
        subs += n
        if n == 0:
            c = c.replace("</resources>",
                          f'    <color name="{name}">{hexv}</color>\n</resources>')
            subs += 1
    open(p, "w", encoding="utf-8").write(c)
    total += subs
    print(f"   {os.path.relpath(p, root)}: {subs} warna neon")
assert total >= 24, f"palet hanya {total} warna (harus >= 24)"
PY
#  2) ikon status bar/system bar putih (latap hitam) di kedua mode
sed -i 's|<bool name="light_system_bars">true</bool>|<bool name="light_system_bars">false</bool>|' "$WORK/src/res/values/bools.xml"

#  3) drawable panel, input, status pill, popup menu -> versi neon
cat > "$WORK/src/res/drawable/bg_panel.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="20.0dip" />
            <solid android:color="#142fe262" />
            <stroke android:width="5.0dip" android:color="#265de87f" />
        </shape>
    </item>
    <item android:bottom="3.0dip" android:left="3.0dip" android:right="3.0dip" android:top="3.0dip">
        <shape android:shape="rectangle">
            <corners android:radius="16.0dip" />
            <gradient android:angle="270.0" android:endColor="#ff071309" android:startColor="#ff0e2a1c" />
            <stroke android:width="1.5dip" android:color="#ff4ce87f" />
            <padding android:bottom="12.0dip" android:left="12.0dip" android:right="12.0dip" android:top="12.0dip" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_input.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ff0c1a10" />
    <stroke android:width="1.0dip" android:color="#ff2e7a4e" />
    <corners android:radius="10.0dip" />
    <padding android:bottom="8.0dip" android:left="12.0dip" android:right="12.0dip" android:top="8.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_status.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="20.0dip" />
            <solid android:color="#3337ff8c" />
            <stroke android:width="4.0dip" android:color="#2647ff9d" />
        </shape>
    </item>
    <item android:bottom="2.0dip" android:left="2.0dip" android:right="2.0dip" android:top="2.0dip">
        <shape android:shape="rectangle">
            <corners android:radius="18.0dip" />
            <gradient android:angle="0.0" android:endColor="#ff0f9e46" android:startColor="#ff19d75e" />
            <stroke android:width="1.0dip" android:color="#ff5cff9d" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_action_menu.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ff0c1a10" />
    <stroke android:width="1.0dip" android:color="#ff2e7a4e" />
    <corners android:radius="18.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_connect_neon.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="27.0dip" />
            <solid android:color="#262fe262" />
            <stroke android:width="5.0dip" android:color="#335de87f" />
        </shape>
    </item>
    <item android:bottom="2.5dip" android:left="2.5dip" android:right="2.5dip" android:top="2.5dip">
        <shape android:shape="rectangle">
            <corners android:radius="25.0dip" />
            <solid android:color="#f20d1710" />
            <stroke android:width="2.0dip" android:color="#ff35e05c" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_bottom_nav.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="32.0dip" />
            <solid android:color="#262fe262" />
            <stroke android:width="5.0dip" android:color="#2e5de87f" />
        </shape>
    </item>
    <item android:bottom="2.5dip" android:left="2.5dip" android:right="2.5dip" android:top="2.5dip">
        <shape android:shape="rectangle">
            <corners android:radius="29.5dip" />
            <gradient android:angle="270.0" android:startColor="#ff0e2015" android:endColor="#ff0a130d" />
            <stroke android:width="1.5dip" android:color="#ff35e05c" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_title_pill.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ff0c1a10" />
    <stroke android:width="1.0dip" android:color="#ff2e7a4e" />
    <corners android:radius="16.0dip" />
    <padding android:bottom="8.0dip" android:left="16.0dip" android:right="16.0dip" android:top="8.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_btn_neon.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="16.0dip" />
            <solid android:color="#1a2fe262" />
            <stroke android:width="4.0dip" android:color="#265de87f" />
        </shape>
    </item>
    <item android:bottom="2.0dip" android:left="2.0dip" android:right="2.0dip" android:top="2.0dip">
        <shape android:shape="rectangle">
            <corners android:radius="14.0dip" />
            <solid android:color="#4d1e8f38" />
            <stroke android:width="1.5dip" android:color="#ff2fe262" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_search_neon.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ff0c1a10" />
    <stroke android:width="1.5dip" android:color="#ff2fe262" />
    <corners android:radius="24.0dip" />
    <padding android:bottom="10.0dip" android:left="14.0dip" android:right="12.0dip" android:top="10.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/ic_neon_search.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="18.0dip" android:height="18.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="#ff9dffab"
        android:pathData="M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z" />
</vector>
XML
cat > "$WORK/src/res/drawable/ic_neon_person.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="16.0dip" android:height="16.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="#ff2fe262"
        android:pathData="M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z" />
</vector>
XML
cat > "$WORK/src/res/drawable/ic_neon_bars.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="16.0dip" android:height="16.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="#ff2fe262"
        android:pathData="M4,13h4v7h-4z M10,7h4v13h-4z M16,1h4v19h-4z" />
</vector>
XML
mkdir -p "$WORK/src/res/color"
cat > "$WORK/src/res/color/nav_item_tint.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<selector
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:color="#ff2fe262" android:state_checked="true" />
    <item android:color="#ff8fae9c" />
</selector>
XML
# ikon nav (redesign 2026-12-30): terpilih GELAP supaya kontras di atas pill
# indikator neon; tidak terpilih hijau pudar seperti semula. Label tetap
# memakai nav_item_tint (terpilih neon) — dua selector terpisah karena
# ikon berada DI DALAM pill indikator, label DI LUAR pill (di bar gelap).
cat > "$WORK/src/res/color/nav_icon_tint.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<selector
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:color="#ff0c1a10" android:state_checked="true" />
    <item android:color="#ff8fae9c" />
</selector>
XML
cat > "$WORK/src/res/drawable/ic_title_bolt.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="20.0dip" android:height="20.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="#ff2fe262"
        android:pathData="M11,21h-1l1,-7L7.5,14c-0.58,0 -0.57,-0.32 -0.38,-0.66 0.19,-0.34 0.05,-0.08 0.07,-0.12C8.48,10.94 10.42,7.54 13,3h1l-1,7h3.5c0.49,0 0.56,0.33 0.47,0.51l-0.07,0.15C12,17.5 11,21 11,21z" />
</vector>
XML
#  3b) latar gambar tema navy (bg_app utk seluruh aplikasi, bg_config khusus
#      halaman Config dgn beam neon + watermark logo + peta dunia) — hasil
#      scripts/gen_bg2.py
for png in bg_app bg_config; do
  test -f "$ROOT/rebrand/icons/$png.png" \
    || { echo "ERROR: rebrand/icons/$png.png tidak ada (jalankan scripts/gen_bg2.py)" >&2; exit 1; }
  cp "$ROOT/rebrand/icons/$png.png" "$WORK/src/res/drawable-nodpi/$png.png"
done
echo "   drawable-nodpi/bg_app.png + bg_config.png terpasang"
#  4) item popup/dropdown yang masih hard-code putih -> navy gelap
for f in bg_action_menu_item.xml bg_dropdown_option.xml; do
  p="$WORK/src/res/drawable/$f"
  assert_cnt=$(grep -c '#ffffffff' "$p" || true)
  if [ "$assert_cnt" -ge 1 ]; then
    sed -i 's|#ffffffff|#ff0a140e|g' "$p"
    echo "   $f: solid putih -> navy gelap ($assert_cnt tempat)"
  fi
done

#  5) styles tombol: stroke outlined -> neon cyan (Secondary & Chip)
python3 - "$WORK/src/res/values/styles.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
def patch_style(c, style, old, new):
    m = re.search(r'<style name="%s".*?</style>' % re.escape(style), c, re.S)
    assert m, f"style {style} tidak ditemukan"
    b = m.group(0)
    assert old in b, f"{style}: {old!r} tidak ada di blok style"
    return c[:m.start()] + b.replace(old, new, 1) + c[m.end():]
c = patch_style(c, "Widget.OneFTunnel.Button.Secondary",
                'strokeColor">@color/line', 'strokeColor">@color/teal')
c = patch_style(c, "Widget.OneFTunnel.Button.Chip",
                'strokeColor">@color/line', 'strokeColor">@color/teal')
open(p, "w", encoding="utf-8").write(c)
print("   styles: stroke Secondary & Chip -> cyan neon")
PY

#  6) layout activity_main: bottom nav pill mengambang (redesign 2026-12-30:
#     margin 16dip, indikator pill neon Widget.APTunnel.NavIndicator di
#     belakang ikon tab terpilih, ikon tint nav_icon_tint, ripple neon halus)
#     + status putih + judul app jadi pill neon italic
python3 - "$WORK/src/res/layout/activity_main.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
old_nav = ('<com.google.android.material.bottomnavigation.BottomNavigationView android:id="@id/bottomNavigation" '
           'android:background="@color/panel" android:layout_width="fill_parent" android:layout_height="72.0dip" '
           'app:itemActiveIndicatorStyle="@null" app:itemBackground="@android:color/transparent" app:itemIconSize="24.0dip" '
           'app:itemIconTint="@color/teal" app:itemRippleColor="@android:color/transparent" app:itemTextColor="@color/ink" '
           'app:labelVisibilityMode="labeled" app:menu="@menu/bottom_nav" />')
new_nav = ('<com.google.android.material.bottomnavigation.BottomNavigationView android:id="@id/bottomNavigation" '
           'android:background="@drawable/bg_bottom_nav" android:layout_width="fill_parent" android:layout_height="64.0dip" '
           'android:layout_marginTop="8.0dip" android:layout_marginBottom="14.0dip" android:layout_marginStart="16.0dip" '
           'android:layout_marginEnd="16.0dip" '
           'app:itemActiveIndicatorStyle="@style/Widget.APTunnel.NavIndicator" '
           'app:itemBackground="@android:color/transparent" app:itemIconSize="24.0dip" '
           'app:itemIconTint="@color/nav_icon_tint" app:itemRippleColor="#332fe262" '
           'app:itemTextColor="@color/nav_item_tint" app:labelVisibilityMode="labeled" app:menu="@menu/bottom_nav" />')
assert c.count(old_nav) == 1, "tag BottomNavigationView tidak persis 1x"
c = c.replace(old_nav, new_nav)
old_status = 'android:textStyle="bold" android:textColor="@color/teal_dark" android:id="@id/headerStatusText"'
assert c.count(old_status) == 1, "headerStatusText tidak persis 1x"
c = c.replace(old_status,
              'android:textStyle="bold" android:textColor="#ffffffff" android:id="@id/headerStatusText"')
old_title = ('<TextView android:textSize="20.0sp" android:textStyle="bold" android:textColor="@color/ink" '
             'android:ellipsize="end" android:gravity="center_vertical" android:layout_width="0.0dip" '
             'android:layout_height="wrap_content" android:text="@string/app_name" android:maxLines="1" '
             'android:includeFontPadding="false" android:layout_weight="1.0" android:layout_marginStart="8.0dip" />')
new_title = ('<TextView android:textSize="20.0sp" android:textStyle="bold|italic" android:textColor="#ffffffff" '
             'android:ellipsize="end" android:gravity="center_vertical" android:background="@drawable/bg_title_pill" '
             'android:drawableStart="@drawable/ic_title_bolt" android:drawablePadding="8.0dip" '
             'android:layout_width="0.0dip" android:layout_height="wrap_content" android:text="@string/app_name" '
             'android:maxLines="1" android:includeFontPadding="false" android:layout_weight="1.0" '
             'android:layout_marginStart="8.0dip" android:layout_marginEnd="8.0dip" />')
assert c.count(old_title) == 1, "tag judul app tidak persis 1x"
c = c.replace(old_title, new_title)
open(p, "w", encoding="utf-8").write(c)
print("   activity_main: bottom nav pill, status putih, judul pill italic")
PY
#  7) drawer: pill versi -> teks putih
sed -i 's|android:textColor="@color/teal_dark" android:id="@id/drawerVersionText"|android:textColor="#ffffffff" android:id="@id/drawerVersionText"|' "$WORK/src/res/layout/drawer_header.xml"

#  8) fragment_home: label Profil putih bold + ikon person, judul Catatan
#     + ikon bars, tombol connect -> gradient neon (backgroundTint null)
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
old_prof = ('<TextView android:textSize="14.0sp" android:textColor="@color/muted" '
            'android:layout_width="fill_parent" android:layout_height="wrap_content" '
            'android:text="@string/home_profile_label" />')
new_prof = ('<TextView android:textSize="14.0sp" android:textStyle="bold" android:textColor="@color/teal" '
            'android:drawableStart="@drawable/ic_neon_person" android:drawablePadding="8.0dip" '
            'android:layout_width="fill_parent" android:layout_height="wrap_content" '
            'android:text="@string/home_profile_label" />')
assert c.count(old_prof) == 1, "label Profil tidak persis 1x"
c = c.replace(old_prof, new_prof)
old_note = ('<TextView android:textSize="12.0sp" android:textStyle="bold" android:textColor="@color/ink" '
            'android:id="@id/noteTitleText"')
assert c.count(old_note) == 1, "noteTitleText tidak persis 1x"
c = c.replace(old_note,
              '<TextView android:textSize="12.0sp" android:textStyle="bold" android:textColor="@color/ink" '
              'android:drawableStart="@drawable/ic_neon_bars" android:drawablePadding="8.0dip" '
              'android:id="@id/noteTitleText"')
old_conn = ('<com.google.android.material.button.MaterialButton android:id="@id/connectButton" '
            'android:layout_width="fill_parent" android:layout_height="52.0dip" android:layout_marginTop="16.0dip" '
            'android:text="@string/action_connect" app:icon="@drawable/ic_power" '
            'style="@style/Widget.OneFTunnel.Button.Primary" />')
new_conn = ('<com.google.android.material.button.MaterialButton android:id="@id/connectButton" '
            'android:background="@drawable/bg_connect_neon" app:backgroundTint="@null" android:textStyle="bold" '
            'android:layout_width="fill_parent" android:layout_height="52.0dip" android:layout_marginTop="16.0dip" '
            'android:text="@string/action_connect" app:icon="@drawable/ic_power" '
            'style="@style/Widget.OneFTunnel.Button.Primary" />')
assert c.count(old_conn) == 1, "tombol connect tidak persis 1x"
c = c.replace(old_conn, new_conn)
open(p, "w", encoding="utf-8").write(c)
print("   fragment_home: label Profil + ikon, Catatan + ikon, connect gradient")
PY

#  8b) activity_main: latar navy bg_app di root DrawerLayout + contentRoot &
#      appHeader transparan supaya gambar terlihat sampai ke area header
python3 - "$WORK/src/res/layout/activity_main.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p).read()
reps = [
    ('android:id="@id/mainRoot" android:background="@color/surface"',
     'android:id="@id/mainRoot" android:background="@drawable/bg_app"'),
    ('android:id="@id/contentRoot" android:background="@color/surface"',
     'android:id="@id/contentRoot" android:background="@android:color/transparent"'),
    ('android:id="@id/appHeader" android:background="@color/surface"',
     'android:id="@id/appHeader" android:background="@android:color/transparent"'),
]
for old, new in reps:
    assert c.count(old) == 1, f"anchor activity_main tidak unik: {old}"
    c = c.replace(old, new)
open(p, "w").write(c)
print("   activity_main: latar bg_app + header/content transparan")
PY

#  8c) fragment_config: latar bg_config (beam neon + watermark) di root +
#      kotak pencarian jadi pill neon dgn ikon kaca pembesar
python3 - "$WORK/src/res/layout/fragment_config.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p).read()
old_root = ('<LinearLayout android:orientation="vertical" android:padding="16.0dip"'
            ' android:layout_width="fill_parent" android:layout_height="fill_parent"')
assert c.count(old_root) == 1, "root fragment_config tidak unik"
c = c.replace(old_root,
              '<LinearLayout android:orientation="vertical" android:background="@drawable/bg_config"'
              ' android:padding="16.0dip" android:layout_width="fill_parent"'
              ' android:layout_height="fill_parent"')
old_search = '<EditText android:id="@id/searchEdit" android:background="@drawable/bg_input"'
assert c.count(old_search) == 1, "searchEdit tidak unik"
c = c.replace(old_search,
              '<EditText android:id="@id/searchEdit"'
              ' android:drawableStart="@drawable/ic_neon_search"'
              ' android:drawablePadding="10.0dip"'
              ' android:background="@drawable/bg_search_neon"')
open(p, "w").write(c)
print("   fragment_config: latar bg_config + pencarian pill neon")
PY

#  8d) styles: semua tombol Primary (Buat SSH/Xray, Gunakan Config, dll)
#      memakai gradien neon bg_btn_neon seperti di foto pemilik
python3 - "$WORK/src/res/values/styles.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
m = re.search(r'<style name="Widget\.OneFTunnel\.Button\.Primary".*?</style>', c, re.S)
assert m, "style Primary tidak ditemukan"
b = m.group(0)
old = '<item name="backgroundTint">@color/teal</item>'
assert b.count(old) == 1, "backgroundTint Primary tidak unik"
b2 = b.replace(old,
               '<item name="android:background">@drawable/bg_btn_neon</item>'
               '<item name="backgroundTint">@null</item>')
c = c[:m.start()] + b2 + c[m.end():]
open(p, "w", encoding="utf-8").write(c)
print("   styles: tombol Primary -> gradien bg_btn_neon")
PY

#  8e) styles: INDIKATOR AKTIF NAV BAWAH (redesign 2026-12-30, permintaan
#      pemilik: 'Redesign Bottom Navigation Bar ... Pertahankan fungsi, ikon,
#      serta navigasi asli setiap tombol') — pill neon di belakang ikon tab
#      terpilih, digambar library Material (d2/o membaca style ini lewat
#      itemActiveIndicatorStyle). PENTING terverifikasi dari smali + arsc
#      binary APK ini: attr ukuran pill adalah android:width (0x1010159,
#      diparse sebagai LEBAR) dan android:height (0x1010155, TINGGI) —
#      BUKAN android:minWidth/minHeight (attr itu diabaikan parser, pill
#      jadi 0x0 tak terlihat). android:color=warna pill (0x10101a5),
#      marginHorizontal=jarak dari tepi item, shapeAppearance=bentuk.
#      cornerSize 50% = ujung pill penuh membulat. Idempoten.
python3 - "$WORK/src/res/values/styles.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if 'name="Widget.APTunnel.NavIndicator"' in c:
    print("   styles: NavIndicator sudah ada, skip")
else:
    add = ('    <style name="Widget.APTunnel.NavIndicator" parent="">\n'
           '        <item name="android:width">56.0dip</item>\n'
           '        <item name="android:height">32.0dip</item>\n'
           '        <item name="marginHorizontal">8.0dip</item>\n'
           '        <item name="android:color">#ff2fe262</item>\n'
           '        <item name="shapeAppearance">@style/ShapeAppearance.APTunnel.NavPill</item>\n'
           '    </style>\n'
           '    <style name="ShapeAppearance.APTunnel.NavPill" parent="">\n'
           '        <item name="cornerFamily">rounded</item>\n'
           '        <item name="cornerSize">50.0%</item>\n'
           '    </style>\n')
    assert c.count('</resources>') == 1, "</resources> tidak unik di styles.xml"
    open(p, "w", encoding="utf-8").write(c.replace('</resources>', add + '</resources>'))
    print("   styles: indikator pill neon nav bawah (Widget.APTunnel.NavIndicator 56x32dip + NavPill)")
PY

#  9) smali f4/j: buang setBackgroundTintList runtime agar gradient tetap
#     tampil di kedua state (tersambung/terputus) — sebelumnya tint diubah
#     merah/teal saat runtime dan menutupi background gradient
python3 - "$WORK/src/smali/f4/j.smali" <<'PY'
import sys
p = sys.argv[1]
needle = "setBackgroundTintList(Landroid/content/res/ColorStateList;)V"
lines = open(p, encoding="utf-8").readlines()
hits = [i for i, ln in enumerate(lines) if needle in ln
        and "MaterialButton;->" in ln]
assert len(hits) == 1, f"setBackgroundTintList MaterialButton di f4/j: {len(hits)}x (harus 1x)"
del lines[hits[0]]
open(p, "w", encoding="utf-8").writelines(lines)
print("   f4/j: runtime tint connect dibuang (gradient permanen)")
PY

#  9b) smali k4/e (dialog prompt — tombol besar "Gunakan Config" / "Hubungkan"
#      di dialog detail config): buang JUGA setBackgroundTintList runtime yang
#      mewarnai tombol @color/green (#ff37e37e hijau menyala) — tint ini
#      MENIMPA drawable bg_btn_neon sehingga tombol tetap tampak hijau solid
#      walau drawable sudah diganti gelap+neon (permintaan pemilik 2026-12-29:
#      'di bagian ini juga'). Tint tanpa syarat -> aman dibuang; tombol
#      kembali tampil dgn bg_btn_neon (panel gelap + garis neon).
python3 - "$WORK/src/smali/k4/e.smali" <<'PY'
import sys
p = sys.argv[1]
needle = ("invoke-virtual {v3, v0}, Lk2/h;->setBackgroundTintList("
          "Landroid/content/res/ColorStateList;)V")
lines = open(p, encoding="utf-8").readlines()
hits = [i for i, ln in enumerate(lines) if needle in ln]
assert len(hits) == 1, f"setBackgroundTintList k2/h di k4/e: {len(hits)}x (harus 1x)"
del lines[hits[0]]
open(p, "w", encoding="utf-8").writelines(lines)
print("   k4/e: tint hijau runtime tombol prompt dibuang (bg_btn_neon permanen)")
PY

#  9c) smali c4/i1 (KARTU DETAIL CONFIG di layar Config, judul mis.
#      'SSH / Server terkunci / 7 kolom terkunci'): tombol 'Gunakan Config' di
#      sini DIBUAT PROGRAMATIK oleh method L([Lp4/f;Integer) -> bukan dari
#      style Primary dan bukan dialog k4/e, jadi patch 8d/9b tidak kena.
#      Tombol utama (index == highlight) diberi tint @color/teal (#ff2fe262
#      hijau menyala solid). v15 dipakai utk tint DAN strokeColor -> diganti
#      @color/red (0x7f060304, #ff6b61): isi + garis tepi MERAH, teks putih
#      (permintaan pemilik 2026-12-29: 'merah aja jgn hitam').
python3 - "$WORK/src/smali/c4/i1.smali" <<'PY'
import sys
p = sys.argv[1]
needle = "const v15, 0x7f060315"
lines = open(p, encoding="utf-8").readlines()
hits = [i for i, ln in enumerate(lines) if needle in ln]
assert len(hits) == 1, f"const teal (v15) di c4/i1: {len(hits)}x (harus 1x)"
lines[hits[0]] = lines[hits[0]].replace("0x7f060315", "0x7f060304")
open(p, "w", encoding="utf-8").writelines(lines)
print("   c4/i1: tombol utama kartu config teal -> MERAH (isi + garis)")
PY

#  10) sanity: semua aset tema baru harus ada
for f in bg_connect_neon.xml bg_bottom_nav.xml bg_title_pill.xml \
         ic_neon_person.xml ic_neon_bars.xml bg_btn_neon.xml \
         bg_search_neon.xml ic_neon_search.xml; do
  test -f "$WORK/src/res/drawable/$f" || { echo "ERROR: res/drawable/$f hilang" >&2; exit 1; }
done
test -f "$WORK/src/res/color/nav_item_tint.xml" || { echo "ERROR: nav_item_tint.xml hilang" >&2; exit 1; }
for png in bg_app bg_config; do
  test -f "$WORK/src/res/drawable-nodpi/$png.png" || { echo "ERROR: drawable-nodpi/$png.png hilang" >&2; exit 1; }
done
grep -q "@drawable/bg_app" res/layout/activity_main.xml \
  || { echo "ERROR: latar bg_app tidak terpasang di activity_main" >&2; exit 1; }
grep -q "@drawable/bg_config" res/layout/fragment_config.xml \
  || { echo "ERROR: latar bg_config tidak terpasang di fragment_config" >&2; exit 1; }
echo "   tema navy-biru: semua aset terpasang"

echo "==> fitur Config Otomatis APTunnel v2 (sumber: Bot Telegram via Worker admin)"
# Aktivitas com.aptunnel.auto.AutoConfigActivity menampilkan daftar config
# admin; saat config di-tap membuka dialog impor bawaan lewat link
# aptunnel:// (jalur resmi aplikasi) atau ACTION_SEND untuk URI mentah
# (vless://, vmess://, trojan://, ss://, ssh://).
#
# SUMBER LIVE: Worker Cloudflare admin
#   https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config
#   (backend Bot Telegram; admin mengirim config lewat bot, lihat
#   docs/PANDUAN-WORKER.md).
# UPDATE APLIKASI (v4): com.aptunnel.update.AppUpdater — cek version.json di
#   branch release-info (ditulis CI setiap build), banner/dialog update,
#   unduh APK di dalam aplikasi, lalu dialog pemasangan (Pasang).
#
# OFFLINE-FIRST: daftar config di-BUNDEL ke assets APK saat build
# (configs/configs.json -> assets/configs_aptunnel.json), jadi daftar
# langsung tampil tanpa internet; layar otomatis segarkan dari worker saat
# online (maks 1x/menit) dan tombol "Perbarui" tersedia manual.
#   1) bundel daftar config bawaan ke assets APK
mkdir -p "$WORK/src/assets"
cp "$ROOT/configs/configs.json" "$WORK/src/assets/configs_aptunnel.json"
echo "   assets/configs_aptunnel.json: $(wc -c < "$WORK/src/assets/configs_aptunnel.json") bytes (bawaan offline)"
#   1b) latar tema layar Config Otomatis (perisai + gembok + peta dunia, senada
#       tema neon gelap aplikasi) — dibaca AutoConfigActivity via getIdentifier
test -f "$ROOT/rebrand/icons/autoconfig_bg.png" \
  || { echo "ERROR: rebrand/icons/autoconfig_bg.png tidak ada (jalankan scripts/gen_autoconfig_assets.py)" >&2; exit 1; }
cp "$ROOT/rebrand/icons/autoconfig_bg.png" "$WORK/src/res/drawable-nodpi/autoconfig_bg.png"
echo "   res/drawable-nodpi/autoconfig_bg.png: $(wc -c < "$WORK/src/res/drawable-nodpi/autoconfig_bg.png") bytes (tema Config Otomatis)"
#   1c) ikon-ikon tema Config Otomatis (hasil scripts/gen_autoconfig_assets.py):
#       perisai header, garis diagonal, ikon segarkan, orang, petir, badge logo,
#       bar-chart, kalender, perisai centang, pesawat footer — dibaca
#       AutoConfigActivity via getIdentifier (aman kalau tidak ada)
#       v4: + autoconfig_wa / autoconfig_lockwarn / autoconfig_spark —
#         ikon banner "Config ini berisi Password" (foto pemilik 2026-12-28,
#         hasil scripts/gen_autoconfig_assets2.py)
for png in autoconfig_shield autoconfig_stripes autoconfig_refresh \
           autoconfig_person autoconfig_bolt autoconfig_logo \
           autoconfig_bars autoconfig_calendar autoconfig_shieldcheck autoconfig_plane \
           autoconfig_wa autoconfig_lockwarn autoconfig_spark; do
  test -f "$ROOT/rebrand/icons/$png.png" \
    || { echo "ERROR: rebrand/icons/$png.png tidak ada (jalankan scripts/gen_autoconfig_assets.py / _assets2.py)" >&2; exit 1; }
  cp "$ROOT/rebrand/icons/$png.png" "$WORK/src/res/drawable-nodpi/$png.png"
done
echo "   ikon tema Config Otomatis: 13 PNG terpasang (shield/stripes/refresh/person/bolt/logo/bars/calendar/shieldcheck/plane/wa/lockwarn/spark)"
#   1d) aset tombol Donasi (permintaan pemilik 2026-12-29 'add tombol bulat
#       Donasi server di sebelah perbarui config'):
#       donasi_heart.png = ikon hati putih utk FAB emas (hasil
#         scripts/gen_donasi_aset.py),
#       donasi_qris.png  = gambar QRIS merchant gopay RISWAN-CELL
#         (disalin pemilik ke rebrand/icons/) utk dialog donasi
for png in donasi_heart donasi_qris; do
  test -f "$ROOT/rebrand/icons/$png.png" \
    || { echo "ERROR: rebrand/icons/$png.png tidak ada (heart: python3 scripts/gen_donasi_aset.py; qris: salin gambar QRIS merchant ke rebrand/icons/donasi_qris.png)" >&2; exit 1; }
  cp "$ROOT/rebrand/icons/$png.png" "$WORK/src/res/drawable-nodpi/$png.png"
done
echo "   aset Donasi: donasi_heart.png + donasi_qris.png terpasang (FAB emas + dialog QRIS)"
#   2) dex aktivitas hasil compile (javac + d8) — WAJIB tersedia.
#      CI meng-compile otomatis setiap build; build lokal pakai
#      rebrand/autoconfig/compile.sh (butuh android.jar + d8 dari SDK).
if [ -z "${AUTOCONFIG_DEX:-}" ]; then
  echo "ERROR: AUTOCONFIG_DEX tidak diset — dex AutoConfigActivity dibutuhkan." >&2
  echo "  Compile dulu: ANDROID_JAR=... D8=... bash rebrand/autoconfig/compile.sh" >&2
  echo "  (di CI langkah 'Compile Config Otomatis' mengerjakan ini otomatis)" >&2
  exit 1
fi
AUTOCONFIG_DEX="$(realpath "$AUTOCONFIG_DEX")"
# sanity: dex harus berasal dari source TERBARU (offline-first + URL worker
# + banner Password + AppUpdater)
if ! grep -aq "configs_aptunnel.json" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX dex lama/stale — tidak berisi kode offline-first." >&2
  echo "  Compile ulang: bash rebrand/autoconfig/compile.sh" >&2
  exit 1
fi
if ! grep -aq "tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat URL Worker admin — compile ulang." >&2
  exit 1
fi
if ! grep -aq "autoconfig_bg" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat tema autoconfig_bg — compile ulang (source lama?)." >&2
  exit 1
fi
if ! grep -aq "PromoWaActivity" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat PromoWaActivity (halaman tombol Promo WA) — compile ulang." >&2
  exit 1
fi
if ! grep -aq "wa.me/6285888801241" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat link wa.me admin (halaman Promo WA) — compile ulang." >&2
  exit 1
fi
if ! grep -aq "Config ini berisi Password" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat banner 'Config ini berisi Password' (foto pemilik) — compile ulang." >&2
  exit 1
fi
if ! grep -aq "whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat link Channel WhatsApp (banner Join Channel) — compile ulang." >&2
  exit 1
fi
if ! grep -aq "AppUpdater" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat AppUpdater (update aplikasi di aplikasi) — compile ulang." >&2
  exit 1
fi
if ! grep -aq "release-info/update/version.json" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat URL version.json (sumber update) — compile ulang." >&2
  exit 1
fi
# tombol bulat Donasi + dialog QRIS (permintaan pemilik 2026-12-29)
if ! grep -aq "Donasi Server" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat dialog 'Donasi Server' (source lama?) — compile ulang." >&2
  exit 1
fi
if ! grep -aq "donasi_qris" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat nama aset donasi_qris (source lama?) — compile ulang." >&2
  exit 1
fi
# Fitur KUOTA config DIHAPUS TOTAL atas permintaan pemilik 2026-12-30
# ('hapus aja lagi batasan kuota') — dex TIDAK BOLEH lagi memuat baris
# kuota (persen + bar) di kartu config.
if grep -aq "buildUsageRow" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat sisa baris kuota (buildUsageRow) — fitur kuota harus sudah dihapus." >&2
  exit 1
fi
if grep -aq "Kuota " "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat label 'Kuota ' — fitur kuota harus sudah dihapus." >&2
  exit 1
fi
# Fitur INDIKATOR PERSENTASE SERVER DIHAPUS TOTAL atas permintaan pemilik
# 2026-12-30 ('dahlah hapus lagi bersihkan kaya seblumnya') — dex TIDAK
# BOLEH lagi memuat sisa indikator kestabilan/kecepatan/status aktif
# (progress bar persen + pengujian server) di kartu config.
for MARK in "Kestabilan" "STATUS SERVER" "Belum diuji" "OFFLINE" \
            "retestNow" "aptunnel-metrics" "CardHud"; do
  if grep -aq "$MARK" "$AUTOCONFIG_DEX"; then
    echo "ERROR: $AUTOCONFIG_DEX masih memuat sisa indikator persentase ('$MARK') — fitur harus sudah dihapus total." >&2
    exit 1
  fi
done
if grep -aq "UpdateChecker" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX memuat UpdateChecker — nama kelas harus AppUpdater." >&2
  exit 1
fi
echo "   dex aktivitas: $AUTOCONFIG_DEX ($(wc -c < "$AUTOCONFIG_DEX") bytes)"
#   3) daftarkan KEDUA aktivitas di AndroidManifest (Config Otomatis + Promo WA)
python3 - "$WORK/src/AndroidManifest.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
changed = False
if "AutoConfigActivity" in c:
    print("   manifest: AutoConfigActivity sudah terdaftar, skip")
else:
    act = ('    <activity android:exported="false" '
           'android:name="com.aptunnel.auto.AutoConfigActivity" />\n')
    assert c.count("</application>") == 1, "</application> tidak unik di manifest"
    c = c.replace("</application>", act + "</application>")
    changed = True
    print("   manifest: com.aptunnel.auto.AutoConfigActivity terdaftar (exported=false)")
if "PromoWaActivity" in c:
    print("   manifest: PromoWaActivity sudah terdaftar, skip")
else:
    act = ('    <activity android:exported="false" '
           'android:name="com.aptunnel.promo.PromoWaActivity" />\n')
    assert c.count("</application>") == 1, "</application> tidak unik di manifest"
    c = c.replace("</application>", act + "</application>")
    changed = True
    print("   manifest: com.aptunnel.promo.PromoWaActivity terdaftar (exported=false)")
if changed:
    open(p, "w", encoding="utf-8").write(c)
else:
    print("   manifest: kedua aktivitas sudah terdaftar, skip")
PY

#   3b) UPDATE APLIKASI DI DALAM APLIKASI (permintaan pemilik 2026-12-28):
#       - permission REQUEST_INSTALL_PACKAGES (dialog Pasang APK, Android 8+)
#       - UpdateFileProvider (provider mini milik APTunnel, HANYA API
#         framework — androidx FileProvider DIHAPUS R8 di APK dasar) utk
#         membagikan file APK hasil unduhan ke installer
#         (authority com.oneftunnel.app.apupdate = getPackageName()+".apupdate")
#       - hook MainActivity.onCreate -> AppUpdater.onAppStart (dialog update)
python3 - "$WORK/src/AndroidManifest.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
changed = False
# 1) permission install (sebagai child langsung <manifest>, sebelum <application>)
if "REQUEST_INSTALL_PACKAGES" in c:
    print("   manifest: REQUEST_INSTALL_PACKAGES sudah ada, skip")
else:
    perm = ('    <uses-permission '
            'android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>\n')
    assert c.count("<application") == 1, "<application> tidak unik di manifest"
    c = c.replace("<application", perm + "<application", 1)
    changed = True
    print("   manifest: permission REQUEST_INSTALL_PACKAGES terpasang")
# 1b) permission notifikasi (Android 13+) — izin runtime wajib di
#     Android 13+ (mis. ikon notif koneksi di status bar)
if "POST_NOTIFICATIONS" in c:
    print("   manifest: POST_NOTIFICATIONS sudah ada, skip")
else:
    perm2 = ('    <uses-permission '
             'android:name="android.permission.POST_NOTIFICATIONS"/>\n')
    assert c.count("<application") == 1, "<application> tidak unik di manifest"
    c = c.replace("<application", perm2 + "<application", 1)
    changed = True
    print("   manifest: permission POST_NOTIFICATIONS terpasang")
# 2) provider APK update di dalam <application>
if "UpdateFileProvider" in c:
    print("   manifest: UpdateFileProvider sudah ada, skip")
else:
    prov = ('        <provider android:authorities="com.oneftunnel.app.apupdate" '
            'android:exported="false" android:grantUriPermissions="true" '
            'android:name="com.aptunnel.update.UpdateFileProvider" />\n')
    assert c.count("</application>") == 1, "</application> tidak unik di manifest"
    c = c.replace("</application>", prov + "</application>", 1)
    changed = True
    print("   manifest: provider UpdateFileProvider (apupdate) terpasang")
if changed:
    open(p, "w", encoding="utf-8").write(c)
PY
# 3) hook MainActivity.onCreate -> AppUpdater.onAppStart (cek versi baru saat
#    aplikasi dibuka; dialog "Update Aplikasi" kalau ada versi lebih baru)
python3 - "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "AppUpdater;->onAppStart" in c:
    print("   MainActivity: hook AppUpdater sudah ada, skip")
else:
    old = "    invoke-super/range {p0 .. p1}, Lh/l;->onCreate(Landroid/os/Bundle;)V\n"
    assert c.count(old) == 1, "invoke-super onCreate di MainActivity tidak unik"
    # p0 = v19 (locals 19) — di luar v0-v15, jadi p0 dimove ke v0 dulu.
    # v0 aman diclobber: instruksi berikutnya (sget-boolean v0) menulis ulang
    # v0 sebelum ada yang membacanya.
    new = (old + "\n"
           "    move-object/from16 v0, p0\n\n"
           "    invoke-static {v0}, "
           "Lcom/aptunnel/update/AppUpdater;->onAppStart(Landroid/app/Activity;)V\n\n"
           "    invoke-static {v0}, "
           "Lcom/aptunnel/newyear/NewYearGreeting;->onAppStart(Landroid/app/Activity;)V\n")
    c = c.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   MainActivity: AppUpdater.onAppStart + NewYearGreeting.onAppStart dipasang di onCreate")
PY
# verifikasi fitur update aplikasi
grep -q "REQUEST_INSTALL_PACKAGES" "$WORK/src/AndroidManifest.xml" \
  || { echo "ERROR: permission REQUEST_INSTALL_PACKAGES tidak ada di manifest" >&2; exit 1; }
grep -q "com.aptunnel.update.UpdateFileProvider" "$WORK/src/AndroidManifest.xml" \
  || { echo "ERROR: provider UpdateFileProvider tidak ada di manifest" >&2; exit 1; }
grep -q "com.oneftunnel.app.apupdate" "$WORK/src/AndroidManifest.xml" \
  || { echo "ERROR: authority apupdate tidak ada di manifest" >&2; exit 1; }
grep -q "AppUpdater;->onAppStart" "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" \
  || { echo "ERROR: hook AppUpdater.onAppStart tidak ada di MainActivity.smali" >&2; exit 1; }
grep -q "NewYearGreeting;->onAppStart" "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" \
  || { echo "ERROR: hook NewYearGreeting.onAppStart tidak ada di MainActivity.smali" >&2; exit 1; }
echo "   fitur update aplikasi: terpasang (permission + provider APK + hook onCreate)"

echo "==> greeting TAHUN BARU + petasan bersuara (permintaan pemilik 2026-12-28)"
# Overlay "Selamat Menuju Tahun Baru <tahun>!" + animasi kembang api/petasan
# + SUARA PETASAN (assets/petasan.ogg) tampil setiap aplikasi DIBUKA.
# Saklar ON/OFF dikelola admin lewat Bot Telegram (/petasan_on, /petasan_off,
# /petasan) -> endpoint Worker /greeting -> dibaca NewYearGreeting saat buka.
test -f "$ROOT/rebrand/assets/petasan.ogg" \
  || { echo "ERROR: rebrand/assets/petasan.ogg tidak ada (jalankan scripts/gen_fireworks_sound.py)" >&2; exit 1; }
test -f "$ROOT/rebrand/assets/lagu.ogg" \
  || { echo "ERROR: rebrand/assets/lagu.ogg tidak ada (jalankan scripts/gen_lagu_tahunbaru.py)" >&2; exit 1; }
mkdir -p "$WORK/src/assets"
cp "$ROOT/rebrand/assets/petasan.ogg" "$WORK/src/assets/petasan.ogg"
cp "$ROOT/rebrand/assets/lagu.ogg" "$WORK/src/assets/lagu.ogg"
echo "   assets/petasan.ogg: $(wc -c < "$WORK/src/assets/petasan.ogg") bytes (suara kembang api)"
echo "   assets/lagu.ogg: $(wc -c < "$WORK/src/assets/lagu.ogg") bytes (lagu tahun baru 1 menit)"
if ! grep -aq "NewYearGreeting" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat NewYearGreeting — compile ulang." >&2
  exit 1
fi
if ! grep -aq "workers.dev/greeting" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat URL saklar /greeting — compile ulang." >&2
  exit 1
fi
echo "   greeting tahun baru + petasan: terpasang (setiap buka app, saklar lewat bot)"

#   4) beranda: banner jadi clickable + tombol 'Config Otomatis' di bawah
#      teks berjalan 'DILARANG KERAS' (di atas panel profil)
# CATATAN v5: tombol besar 'CONFIG OTOMATIS (CONFIG TERBARU DARI ADMIN)' TIDAK
# DIBUAT lagi di Beranda — pemilik pindahkan ke BAR NAV BAWAH sebagai tab ke-3
# 'Config Gratis' (langkah 5b). Banner beranda tetap bisa di-tap.
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if 'android:onClick="onOpenAutoConfig"' in c:
    print("   fragment_home: banner sudah clickable, skip")
else:
    m = re.search(r'<ImageView [^>]*banner_aptunnel[^>]*/>', c)
    assert m, "banner beranda tidak ditemukan di fragment_home.xml"
    banner = m.group(0)
    banner2 = banner.replace('/>', ' android:clickable="true" android:focusable="true" android:onClick="onOpenAutoConfig" />', 1)
    c = c.replace(banner, banner2, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   fragment_home: banner jadi clickable (buka Config Otomatis)")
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
#   5b) NAV BAWAH 4 TOMBOL: Beranda | Config | Config Gratis | Promo WA
#       (tombol ke-3 'Config Gratis' permintaan pemilik 2026-12-25;
#       tombol ke-4 'Promo WA' permintaan pemilik 2026-12-25 — kartu
#       promosi WA Business pindah dari Beranda ke halaman sendiri,
#       supaya masing-masing tombol punya halaman).
#       - menu bottom_nav: item ke-3 TANPA android:id (getItemId() = 0,
#         unik vs nav_home/nav_config) + judul literal 'Config Gratis'
#         + ikon vector petir ic_nav_free; item ke-4 DENGAN id baru
#         navPromoWa (0x7f090335, ids.xml + public.xml pola waGroupButton)
#         + ikon vector gelembung chat ic_nav_promo (ditint nav_item_tint);
#       - klik keduanya di-dispatch lewat patch smali androidx/lifecycle/c0.smali
#         (satu-satunya lokasi getItemId() nav_home/nav_config dibandingkan):
#         id==0 -> MainActivity.onOpenAutoConfig (Config Gratis),
#         id==0x7f090335 -> MainActivity.onOpenPromoWa (Promo WA);
#         listener balik false supaya tab sebelumnya tetap terpilih saat
#         balik dari layar Config Otomatis / halaman Promo WA.
python3 - "$WORK/src/res/menu/bottom_nav.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "ic_nav_free" in c:
    print("   bottom_nav: item Config Gratis sudah ada, skip")
else:
    add = ('    <item android:icon="@drawable/ic_nav_free" '
           'android:title="Config Gratis" />\n')
    assert c.count("</menu>") == 1, "</menu> tidak unik di bottom_nav.xml"
    c = c.replace("</menu>", add + "</menu>")
    open(p, "w", encoding="utf-8").write(c)
    print("   bottom_nav: item ke-3 'Config Gratis' ditambahkan (tanpa id)")
PY
#   5c) id baru navPromoWa (0x7f090335 = lanjutan id patch) di ids.xml +
#       public.xml (pola yang sama dengan waGroupButton 0x7f090333 /
#       marqueeWarningText 0x7f090334) — dipakai item ke-4 menu nav bawah.
python3 - "$WORK/src/res/values/ids.xml" "$WORK/src/res/values/public.xml" <<'PY'
import sys
pi, pp = sys.argv[1], sys.argv[2]
ci = open(pi, encoding="utf-8").read()
cp = open(pp, encoding="utf-8").read()
if 'name="navPromoWa"' in ci:
    print("   ids.xml: navPromoWa sudah ada, skip")
else:
    anchor = '<item type="id" name="marqueeWarningText" />'
    assert anchor in ci, "anchor marqueeWarningText tidak ada di ids.xml"
    open(pi, "w", encoding="utf-8").write(
        ci.replace(anchor, anchor + '\n    <item type="id" name="navPromoWa" />', 1))
if 'name="navPromoWa"' in cp:
    print("   public.xml: navPromoWa sudah ada, skip")
else:
    assert 'id="0x7f090335"' not in cp, "id 0x7f090335 sudah dipakai resource lain!"
    anchor = '<public type="id" name="marqueeWarningText" id="0x7f090334" />'
    assert anchor in cp, "anchor marqueeWarningText (public.xml) tidak ada"
    open(pp, "w", encoding="utf-8").write(
        cp.replace(anchor, anchor + '\n    <public type="id" name="navPromoWa" id="0x7f090335" />', 1))
print("   ids.xml + public.xml: navPromoWa = 0x7f090335")
PY
python3 - "$WORK/src/res/menu/bottom_nav.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "ic_nav_promo" in c:
    print("   bottom_nav: item Promo WA sudah ada, skip")
else:
    add = ('    <item android:icon="@drawable/ic_nav_promo" '
           'android:id="@id/navPromoWa" '
           'android:title="Promo WA" />\n')
    assert c.count("</menu>") == 1, "</menu> tidak unik di bottom_nav.xml"
    c = c.replace("</menu>", add + "</menu>")
    open(p, "w", encoding="utf-8").write(c)
    print("   bottom_nav: item ke-4 'Promo WA' ditambahkan (id navPromoWa)")
PY
cat > "$WORK/src/res/drawable/ic_nav_promo.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector android:height="24.0dip" android:width="24.0dip" android:viewportWidth="24.0" android:viewportHeight="24.0"
  xmlns:android="http://schemas.android.com/apk/res/android">
    <path android:fillColor="@color/ink" android:pathData="M20,2L4,2C2.9,2 2.01,2.9 2.01,4L2,22l4,-4h14c1.1,0 2,-0.9 2,-2L22,4c0,-1.1 -0.9,-2 -2,-2zM20,16L4,16L4,4h16v12z" />
    <path android:fillColor="@color/ink" android:pathData="M6,8h12v2L6,10zM6,11.5h12v2L6,13.5z" />
</vector>
XML
cat > "$WORK/src/res/drawable/ic_nav_free.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector android:height="24.0dip" android:width="24.0dip" android:viewportWidth="24.0" android:viewportHeight="24.0"
  xmlns:android="http://schemas.android.com/apk/res/android">
    <path android:fillColor="@color/ink" android:pathData="M11,21h-1l1,-7L7.5,14c-0.58,0 -0.57,-0.32 -0.38,-0.66 0.19,-0.34 0.05,-0.08 0.07,-0.12C8.48,10.94 10.42,7.54 13,3h1l-1,7h3.5c0.49,0 0.56,0.33 0.47,0.51l-0.07,0.15C12,17.5 11,21 11,21z" />
</vector>
XML
python3 - "$WORK/src/smali/androidx/lifecycle/c0.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "onOpenPromoWa" in c:
    print("   c0.smali: patch nav Config Gratis + Promo WA sudah ada, skip")
else:
    old = "\n    :cond_4\n    move p1, v0\n"
    assert c.count(old) == 1, "anchor :cond_4 di c0.smali tidak unik (smali berubah?)"
    new = ("\n    :cond_4\n"
           "    const/4 v2, 0x0\n\n"
           "    if-ne p2, v2, :cond_4b\n\n"
           "    const/4 p2, 0x0\n\n"
           "    invoke-virtual {p1, p2}, Lcom/oneftunnel/app/MainActivity;->onOpenAutoConfig(Landroid/view/View;)V\n\n"
           "    move p1, v1\n\n"
           "    goto :goto_1\n\n"
           "    :cond_4b\n"
           "    const v2, 0x7f090335\n\n"
           "    if-ne p2, v2, :cond_promo_wa\n\n"
           "    const/4 p2, 0x0\n\n"
           "    invoke-virtual {p1, p2}, Lcom/oneftunnel/app/MainActivity;->onOpenPromoWa(Landroid/view/View;)V\n\n"
           "    move p1, v1\n\n"
           "    goto :goto_1\n\n"
           "    :cond_promo_wa\n"
           "    move p1, v0\n")
    c = c.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   c0.smali: tab tanpa id (Config Gratis) -> onOpenAutoConfig; tab navPromoWa -> onOpenPromoWa")
PY
#   6) verifikasi injeksi Config Otomatis — build gagal kalau ada yang lepas
if grep -q "btn_auto_config" res/layout/fragment_home.xml; then
  echo "ERROR: tombol besar btn_auto_config masih ada di fragment_home (sudah dipindah ke nav bawah)" >&2
  exit 1
fi
grep -q "onOpenAutoConfig" res/layout/fragment_home.xml \
  || { echo "ERROR: onClick banner Config Otomatis tidak ada di fragment_home.xml" >&2; exit 1; }
grep -q "onOpenAutoConfig" smali/com/oneftunnel/app/MainActivity.smali \
  || { echo "ERROR: metode onOpenAutoConfig tidak ada di MainActivity.smali" >&2; exit 1; }
grep -q "AutoConfigActivity" AndroidManifest.xml \
  || { echo "ERROR: AutoConfigActivity tidak terdaftar di manifest" >&2; exit 1; }
#   6b) verifikasi NAV BAWAH 4 TOMBOL (Beranda | Config | Config Gratis | Promo WA)
NITEMS=$(grep -c "<item" res/menu/bottom_nav.xml || true)
if [ "$NITEMS" != "4" ]; then
  echo "ERROR: menu nav bawah harus 4 item (dapat: $NITEMS)" >&2
  exit 1
fi
grep -q "ic_nav_free" res/menu/bottom_nav.xml \
  || { echo "ERROR: item 'Config Gratis' (ic_nav_free) tidak ada di bottom_nav.xml" >&2; exit 1; }
test -f "$WORK/src/res/drawable/ic_nav_free.xml" \
  || { echo "ERROR: res/drawable/ic_nav_free.xml tidak ada" >&2; exit 1; }
grep -q "ic_nav_promo" res/menu/bottom_nav.xml \
  || { echo "ERROR: item 'Promo WA' (ic_nav_promo) tidak ada di bottom_nav.xml" >&2; exit 1; }
test -f "$WORK/src/res/drawable/ic_nav_promo.xml" \
  || { echo "ERROR: res/drawable/ic_nav_promo.xml tidak ada" >&2; exit 1; }
grep -q 'name="navPromoWa" id="0x7f090335"' res/values/public.xml \
  || { echo "ERROR: id navPromoWa (0x7f090335) tidak ada di public.xml" >&2; exit 1; }
grep -q "onOpenAutoConfig" smali/androidx/lifecycle/c0.smali \
  || { echo "ERROR: patch klik nav Config Gratis tidak ada di c0.smali" >&2; exit 1; }
grep -q "onOpenPromoWa" smali/androidx/lifecycle/c0.smali \
  || { echo "ERROR: patch klik nav Promo WA (0x7f090335) tidak ada di c0.smali" >&2; exit 1; }
#   6c) verifikasi REDESIGN NAV BAWAH (2026-12-30): pill indikator neon +
#       container pill penuh — fungsi/ikon/navigasi 4 tab TIDAK boleh berubah
grep -q 'itemActiveIndicatorStyle="@style/Widget.APTunnel.NavIndicator"' res/layout/activity_main.xml \
  || { echo "ERROR: nav bawah belum memakai style indikator Widget.APTunnel.NavIndicator" >&2; exit 1; }
if grep -q 'itemActiveIndicatorStyle="@null"' res/layout/activity_main.xml; then
  echo "::error::nav bawah masih menonaktifkan indikator (@null)" >&2; exit 1
fi
grep -q 'name="Widget.APTunnel.NavIndicator"' res/values/styles.xml \
  || { echo "ERROR: style Widget.APTunnel.NavIndicator tidak ada di styles.xml" >&2; exit 1; }
grep -q 'name="ShapeAppearance.APTunnel.NavPill"' res/values/styles.xml \
  || { echo "ERROR: style ShapeAppearance.APTunnel.NavPill tidak ada di styles.xml" >&2; exit 1; }
# attr ukuran pill WAJIB android:width/android:height (minWidth/minHeight
# diabaikan parser d2/o -> pill 0x0 tak terlihat — jebakan silent failure!)
grep -q 'name="android:width">56.0dip' res/values/styles.xml \
  || { echo "ERROR: NavIndicator harus pakai android:width (bukan minWidth)" >&2; exit 1; }
grep -q 'name="android:height">32.0dip' res/values/styles.xml \
  || { echo "ERROR: NavIndicator harus pakai android:height (bukan minHeight)" >&2; exit 1; }
test -f res/color/nav_icon_tint.xml \
  || { echo "ERROR: res/color/nav_icon_tint.xml tidak ada" >&2; exit 1; }
grep -q 'itemIconTint="@color/nav_icon_tint"' res/layout/activity_main.xml \
  || { echo "ERROR: ikon nav belum memakai nav_icon_tint" >&2; exit 1; }
grep -q 'android:radius="32.0dip"' res/drawable/bg_bottom_nav.xml \
  || { echo "ERROR: bg_bottom_nav belum pill penuh (radius 32dip)" >&2; exit 1; }
echo "   nav bawah redesign: pill indikator neon 56x32 + container pill penuh (terpasang)"
echo "   nav bawah 4 tombol: Beranda | Config | Config Gratis | Promo WA (terpasang)"
python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); assert isinstance(d.get("configs"), list); print("   assets/configs_aptunnel.json valid: %d config bawaan" % len(d["configs"]))' "$WORK/src/assets/configs_aptunnel.json"
test -f "$WORK/src/res/drawable-nodpi/autoconfig_bg.png" \
  || { echo "ERROR: autoconfig_bg.png tidak masuk ke res/drawable-nodpi APK" >&2; exit 1; }
for png in autoconfig_shield autoconfig_stripes autoconfig_refresh \
           autoconfig_person autoconfig_bolt autoconfig_logo \
           autoconfig_bars autoconfig_calendar autoconfig_shieldcheck autoconfig_plane \
           autoconfig_wa autoconfig_lockwarn autoconfig_spark \
           donasi_heart donasi_qris; do
  test -f "$WORK/src/res/drawable-nodpi/$png.png" \
    || { echo "ERROR: $png.png tidak masuk ke res/drawable-nodpi APK" >&2; exit 1; }
done
echo "   fitur Config Otomatis v4: terpasang (banner Password + Join Channel + AppUpdater + tombol Donasi)"

echo "==> halaman PROMO WA (tombol ke-4 nav bawah) — kartu promosi pindah dari Beranda"
# Kartu promosi 'OPEN JASA WA BUSINESS' TIDAK lagi dibuat di Beranda
# (permintaan pemilik 2026-12-25: "bagian ini pindahkan jadi di tombol
# promosi wa, agar masing2 punya halaman, jadi 4 tombol"). Seluruh kartu
# (banner + tombol SALIN NO WA + CHAT ADMIN) kini jadi isi HALAMAN SENDIRI
# PromoWaActivity (classes3.dex, source rebrand/promowa/), dibuka lewat
# tombol ke-4 bar nav bawah 'Promo WA' (langkah 5c di atas).
# Isi kartu tidak berubah — sama persis tampilan lama:
#   - banner_promo_wa.png  (SEMUA info promo sudah ada di gambar banner —
#     teks promo panjang tetap tidak ditulis ulang)
#   - SALIN NO WA  -> ClipboardManager (nomor 085888801241 bisa disalin)
#   - CHAT ADMIN   -> buka https://wa.me/6285888801241
# Salin nomor & chat kini ditangani PromoWaActivity sendiri (Java), bukan
# lagi metode smali MainActivity — MainActivity hanya membuka halamannya.
test -f "$ROOT/rebrand/icons/banner_promo_wa.png" \
  || { echo "ERROR: rebrand/icons/banner_promo_wa.png tidak ada (jalankan scripts/gen_promo_banner.py)" >&2; exit 1; }
cp "$ROOT/rebrand/icons/banner_promo_wa.png" "$WORK/src/res/drawable-nodpi/banner_promo_wa.png"
#  1) drawable kartu + tombol promosi (hijau WA + outline biru, senada tema)
cat > "$WORK/src/res/drawable/bg_promo_card.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="22.0dip" />
            <solid android:color="#1422d97a" />
            <stroke android:width="5.0dip" android:color="#2637d97a" />
        </shape>
    </item>
    <item android:bottom="3.0dip" android:left="3.0dip" android:right="3.0dip" android:top="3.0dip">
        <shape android:shape="rectangle">
            <corners android:radius="18.0dip" />
            <gradient android:angle="270.0" android:startColor="#ff0d1a2e" android:endColor="#ff0b1f14" />
            <stroke android:width="1.5dip" android:color="#ff37d97a" />
            <padding android:bottom="12.0dip" android:left="12.0dip" android:right="12.0dip" android:top="12.0dip" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_btn_wa_green.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<layer-list
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <corners android:radius="23.0dip" />
            <solid android:color="#3319d75e" />
            <stroke android:width="4.0dip" android:color="#2647ff9d" />
        </shape>
    </item>
    <item android:bottom="2.0dip" android:left="2.0dip" android:right="2.0dip" android:top="2.0dip">
        <shape android:shape="rectangle">
            <corners android:radius="21.0dip" />
            <gradient android:angle="0.0" android:endColor="#ff0f9e46" android:startColor="#ff19d75e" />
            <stroke android:width="1.0dip" android:color="#ff5cff9d" />
        </shape>
    </item>
</layer-list>
XML
cat > "$WORK/src/res/drawable/bg_btn_wa_outline.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ff0c1a10" />
    <stroke android:width="1.5dip" android:color="#ff2fe262" />
    <corners android:radius="23.0dip" />
</shape>
XML
#  2) fragment_home BERSIH dari kartu promosi — kartu sudah pindah utuh ke
#     halaman PromoWaActivity (tombol ke-4 nav bawah). Kalau ada sisa kartu
#     (banner/tombol/onClick lama), build GAGAL supaya tidak dobel tampil.
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
for token in ("banner_promo_wa", "promo_wa_card", "btn_copy_wa", "btn_chat_wa",
              "onCopyWaAdmin", "onChatWaAdmin"):
    assert token not in c, (
        "kartu promosi (%s) masih ada di fragment_home.xml — harus pindah "
        "ke halaman PromoWaActivity (tombol nav ke-4)" % token)
print("   fragment_home: bersih dari kartu promosi (pindah ke halaman Promo WA)")
PY
#  3) MainActivity.smali: HANYA metode pembuka halaman onOpenPromoWa
#     (dipanggil patch c0.smali saat tab navPromoWa ditap). Salin nomor &
#     chat admin kini ditangani PromoWaActivity sendiri — metode lama
#     onCopyWaAdmin/onChatWaAdmin TIDAK DIBUAT lagi.
python3 - "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "onOpenPromoWa" in c:
    print("   MainActivity: metode pembuka halaman Promo WA sudah ada, skip")
else:
    meth = (
        "\n\n"
        ".method public onOpenPromoWa(Landroid/view/View;)V\n"
        "    .locals 2\n"
        "\n"
        "    new-instance v0, Landroid/content/Intent;\n"
        "\n"
        "    const-class v1, Lcom/aptunnel/promo/PromoWaActivity;\n"
        "\n"
        "    invoke-direct {v0, p0, v1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V\n"
        "\n"
        "    invoke-virtual {p0, v0}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V\n"
        "\n"
        "    return-void\n"
        ".end method\n")
    if not c.endswith("\n"):
        c += "\n"
    open(p, "w", encoding="utf-8").write(c + meth)
    print("   MainActivity: metode onOpenPromoWa (buka halaman Promo WA) ditambahkan")
PY
#  4) verifikasi halaman promosi — build gagal kalau ada yang lepas
# fragment_home harus bersih TOTAL dari kartu promosi (sudah pindah halaman):
for token in banner_promo_wa bg_promo_card promo_wa_card onCopyWaAdmin onChatWaAdmin; do
  if grep -q "$token" res/layout/fragment_home.xml; then
    echo "ERROR: sisa kartu promosi ($token) masih ada di fragment_home.xml (harus pindah ke halaman Promo WA)" >&2
    exit 1
  fi
done
# teks promo panjang juga TIDAK boleh ada di layout (info lengkap sudah di banner):
if grep -q "OPEN JASA WA BUSINESS&#10;" res/layout/fragment_home.xml; then
  echo "ERROR: teks promo panjang masih ada di fragment_home.xml (harus disembunyikan — sudah ada di banner)" >&2
  exit 1
fi
# MainActivity hanya membuka halaman: onOpenPromoWa ada, metode lama hilang:
grep -q "onOpenPromoWa" smali/com/oneftunnel/app/MainActivity.smali \
  || { echo "ERROR: metode onOpenPromoWa tidak ada di MainActivity.smali" >&2; exit 1; }
if grep -q "onCopyWaAdmin" smali/com/oneftunnel/app/MainActivity.smali \
   || grep -q "onChatWaAdmin" smali/com/oneftunnel/app/MainActivity.smali; then
  echo "ERROR: metode lama onCopyWaAdmin/onChatWaAdmin masih ada di MainActivity.smali (kini di PromoWaActivity)" >&2
  exit 1
fi
grep -q "PromoWaActivity" AndroidManifest.xml \
  || { echo "ERROR: PromoWaActivity tidak terdaftar di manifest" >&2; exit 1; }
test -f res/drawable/bg_promo_card.xml \
  && test -f res/drawable/bg_btn_wa_green.xml \
  && test -f res/drawable/bg_btn_wa_outline.xml \
  || { echo "ERROR: drawable promosi hilang" >&2; exit 1; }
test -f res/drawable-nodpi/banner_promo_wa.png \
  || { echo "ERROR: banner_promo_wa.png tidak masuk drawable-nodpi" >&2; exit 1; }
echo "   halaman Promo WA: terpasang (kartu utuh pindah dari Beranda — tombol nav ke-4 + salin no + chat)"

echo "==> mode gelap langsung saat pertama kali buka (permintaan pemilik)"
# Akar masalah: default ThemeMode di AppSettings = SYSTEM (ikuti sistem HP),
# dan mapping SYSTEM -> MODE_NIGHT_FOLLOW_SYSTEM (-1). Di HP yang mode
# sistemnya TERANG, aplikasi pun terbuka TERANG saat pertama kali diinstal.
# Patch dua titik:
#  1) AppSettings.smali — kedua konstruktor default (mask): SYSTEM -> DARK.
#     Menutup: run pertama (belum ada data), key JSON hilang, dan reset
#     settings — semua kini default ke GELAP.
#  2) p3/w.smali method c(ThemeMode) — mapping SYSTEM: -1 (ikut sistem)
#     -> 2 (MODE_NIGHT_YES), supaya theme=SYSTEM yang tersimpan di JSON
#     versi lama pun langsung tampil gelap. Pilihan eksplisit user
#     (LIGHT/DARK via tombol toggle) tetap dihormati.
python3 - "$WORK/src" <<'PY'
import glob, os, re, sys
root = sys.argv[1]
SYS = "Lcom/oneftunnel/app/data/model/ThemeMode;->SYSTEM:Lcom/oneftunnel/app/data/model/ThemeMode;"
DARK = "Lcom/oneftunnel/app/data/model/ThemeMode;->DARK:Lcom/oneftunnel/app/data/model/ThemeMode;"

#  1) default ThemeMode SYSTEM -> DARK (konstruktor mask p2 + v24, dan
#     perbandingan default di encoder serializer v2)
hits = sorted(glob.glob(os.path.join(root, "smali*",
             "com/oneftunnel/app/data/model/AppSettings.smali")))
assert len(hits) == 1, f"AppSettings.smali tidak unik: {hits}"
p = hits[0]
c = open(p, encoding="utf-8").read()
for reg in ("p2", "v24", "v2"):
    old = f"    sget-object {reg}, {SYS}"
    assert c.count(old) == 1, f"default SYSTEM ({reg}) tidak unik di AppSettings"
    c = c.replace(old, f"    sget-object {reg}, {DARK}", 1)
open(p, "w", encoding="utf-8").write(c)
print("   AppSettings: default theme SYSTEM -> DARK (2 konstruktor + encoder)")

#  2) p3/w.c(ThemeMode): SYSTEM -> MODE_NIGHT_YES (2), bukan follow system (-1)
hits = sorted(glob.glob(os.path.join(root, "smali*", "p3", "w.smali")))
assert len(hits) == 1, f"p3/w.smali tidak unik: {hits}"
p = hits[0]
c = open(p, encoding="utf-8").read()
m = re.search(r"\.method public static c\(Lcom/oneftunnel/app/data/model/ThemeMode;\)V.*?\.end method",
              c, re.S)
assert m, "method c(ThemeMode) tidak ditemukan di p3/w.smali"
b = m.group(0)
old = ":cond_2\n    move p0, v0\n\n    :goto_0"
new = ":cond_2\n    move p0, v1\n\n    :goto_0"
assert b.count(old) == 1, "blok mapping SYSTEM tidak unik di method c"
c = c[:m.start()] + b.replace(old, new, 1) + c[m.end():]
open(p, "w", encoding="utf-8").write(c)
print("   p3/w: ThemeMode SYSTEM -> MODE_NIGHT_YES (gelap, bukan ikut sistem)")
PY
# verifikasi mode gelap default — build gagal kalau patch tidak lengkap
if grep -rq "ThemeMode;->SYSTEM" smali*/com/oneftunnel/app/data/model/AppSettings.smali 2>/dev/null; then
  echo "ERROR: masih ada default SYSTEM di AppSettings (patch dark mode kurang)" >&2; exit 1
fi
cnt=$(grep -h "ThemeMode;->DARK" smali*/com/oneftunnel/app/data/model/AppSettings.smali 2>/dev/null | wc -l)
[ "$cnt" -ge 3 ] || { echo "ERROR: default DARK AppSettings tidak lengkap ($cnt/3)" >&2; exit 1; }
grep -q "move p0, v1" smali*/p3/w.smali \
  || { echo "ERROR: mapping SYSTEM->MODE_NIGHT_YES tidak ada di p3/w" >&2; exit 1; }
echo "   mode gelap default saat pertama kali buka: terpasang"

echo "==> set versionCode + versionName (monoton naik antar build yang dipublish)"
# Tetap dipertahankan walau konten di-revert ke 37dd2f8: kalau versionCode
# balik ke 153, build baru tidak bisa ter-install menggantikan APK release
# terakhir (165) karena Android menolak downgrade. CI memberi
# APTUNNEL_VERSION_CODE=152+GITHUB_RUN_NUMBER (monoton naik tiap run);
# build lokal tanpa env: fallback bump +1.
# versionName ikut diset (APTUNNEL_VERSION_NAME, mis. "1.0.189") supaya yang
# tampil di Info aplikasi & AppUpdater konsisten dengan version.json.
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
vn = os.environ.get("APTUNNEL_VERSION_NAME", "").strip()
if vn:
    assert re.fullmatch(r"[0-9A-Za-z._-]+", vn), "APTUNNEL_VERSION_NAME aneh: %r" % vn
    c2, n2 = re.subn(r"versionName:\s*'?[^'\n]*'?", f"versionName: {vn}", c2, count=1)
    assert n2 == 1, "versionName tidak ditemukan di apktool.yml"
    src += f", versionName {vn}"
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

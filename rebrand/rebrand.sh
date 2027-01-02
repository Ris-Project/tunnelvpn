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
# menu drawer "Beli akun VPN premium" yang membuka situs 1forcrkuota.com
# -> CHAT WA ADMIN wa.me/6285888801241 (permintaan pemilik 2026-12-31 'ko ini
# menuju ke channel harus nyah menuju ke nomer wa' — kembali ke nomor admin
# seperti sebelum fitur Promo WA dihapus; wa.me langsung membuka chat WA)
# + PESAN OTOMATIS (permintaan pemilik 2026-12-31 'saat ke ke wa beri kata
# otomatis jadi orang tinggal langsung kirim tanpa mengetik', teks final
# pilihan pemilik): parameter ?text= URL-encoded -> chat langsung terisi,
# customer tinggal tekan kirim (koma=%2C spasi=%20 tanda tanya=%3F)
grep -rl "1forcrkuota\.com" "$WORK/src"/smali* 2>/dev/null | xargs -r \
  sed -i 's|https://www\.1forcrkuota\.com|https://wa.me/6285888801241?text=Halo%20Admin%2C%20saya%20berminat%20membeli%20akun%20VPN%20Premium%20APTunnel.%20Apakah%20masih%20tersedia%3F|g'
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

echo "==> kartu hero POLOS Beranda (logo + nama + tagline — banner gambar DIHAPUS, permintaan pemilik 2026-12-31 'untuk banner hapus' + tampilan polos)"
# Banner beranda (banner_aptunnel.png) TIDAK DIPASANG LAGI — diganti kartu
# hero flat polos: logo bulat A + nama APTunnel + tagline, tanpa glow.
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p).read()
if 'android:text="Fast' in c:
    print("   fragment_home: kartu hero polos sudah terpasang, skip")
else:
    hero = ('        <LinearLayout android:orientation="horizontal" android:background="@drawable/bg_panel"'
            ' android:layout_width="fill_parent" android:layout_height="wrap_content"'
            ' android:layout_marginBottom="12.0dip" android:gravity="center_vertical">\n'
            '            <ImageView android:layout_width="46.0dip" android:layout_height="46.0dip"'
            ' android:src="@drawable/logo_aptunnel" android:contentDescription="@string/app_name" />\n'
            '            <LinearLayout android:orientation="vertical" android:layout_width="wrap_content"'
            ' android:layout_height="wrap_content" android:layout_marginStart="12.0dip">\n'
            '                <TextView android:textSize="16.0sp" android:textStyle="bold" android:textColor="@color/ink"'
            ' android:layout_width="wrap_content" android:layout_height="wrap_content"'
            ' android:text="@string/app_name" />\n'
            '                <TextView android:textSize="11.0sp" android:textColor="@color/muted"'
            ' android:layout_width="wrap_content" android:layout_height="wrap_content"'
            ' android:text="Fast \u00b7 Secure \u00b7 Reliable" />\n'
            '            </LinearLayout>\n'
            '        </LinearLayout>\n')
    anchor = '        <LinearLayout android:orientation="vertical" android:background="@drawable/bg_panel"'
    assert anchor in c, "anchor panel profil tidak ditemukan di fragment_home.xml"
    c = c.replace(anchor, hero + anchor, 1)
    open(p, "w").write(c)
    print("   fragment_home: kartu hero polos (logo + nama + tagline) di atas panel profil")
PY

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
#    (anchor = telegramChannelButton BAWAAN base APK — id tombol WA SniffConfig
#    sudah DIHAPUS permintaan pemilik 2026-12-31, lihat commit penghapusnya)
python3 - "$WORK/src/res/values/ids.xml" "$WORK/src/res/values/public.xml" <<'PY'
import sys
ids_p, pub_p = sys.argv[1], sys.argv[2]
c = open(ids_p).read()
if 'name="marqueeWarningText"' in c:
    print("   ids.xml: marqueeWarningText sudah ada, skip")
else:
    anchor = '<item type="id" name="telegramChannelButton" />'
    assert anchor in c, "anchor telegramChannelButton tidak ada di ids.xml"
    open(ids_p, "w").write(c.replace(
        anchor,
        anchor + '\n    <item type="id" name="marqueeWarningText" />', 1))
p = open(pub_p).read()
if 'name="marqueeWarningText"' in p:
    print("   public.xml: marqueeWarningText sudah ada, skip")
else:
    assert 'id="0x7f090334"' not in p, "id 0x7f090334 sudah dipakai resource lain!"
    anchor = '<public type="id" name="telegramChannelButton" id="0x7f090294" />'
    assert anchor in p, "anchor telegramChannelButton tidak ada di public.xml"
    open(pub_p, "w").write(p.replace(
        anchor,
        anchor + '\n    <public type="id" name="marqueeWarningText" id="0x7f090334" />', 1))
print("   ids.xml + public.xml: marqueeWarningText = 0x7f090334")
PY
# 2) TextView berjalan di fragment_home.xml — di bawah kartu hero polos,
#    di atas panel profil (anchor panel: banner sudah DIHAPUS 2026-12-31)
python3 - "$WORK/src/res/layout/fragment_home.xml" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "marqueeWarningText" in c:
    print("   fragment_home: teks berjalan sudah ada, skip")
else:
    tv = ('\n        <TextView android:textSize="13.0sp" android:textStyle="bold"'
          ' android:id="@id/marqueeWarningText"'
          ' android:layout_width="fill_parent" android:layout_height="wrap_content"'
          ' android:layout_marginBottom="10.0dip"'
          ' android:background="@drawable/bg_title_pill"'
          ' android:singleLine="true" android:ellipsize="marquee"'
          ' android:marqueeRepeatLimit="marquee_forever" android:scrollHorizontally="true"'
          ' android:gravity="center"'
          ' android:text="\U0001F4E2 Gunakan dengan bijak, resiko ditanggung sendiri! \u203A" />')
    anchor = '        <LinearLayout android:orientation="vertical" android:background="@drawable/bg_panel"'
    assert anchor in c, "anchor panel profil tidak ditemukan di fragment_home.xml"
    c = c.replace(anchor, tv + anchor, 1)
    open(p, "w").write(c)
    print("   fragment_home: TextView berjalan ditambahkan di atas panel profil")
PY
# 3) f4/j.smali: isi teks pelangi (Html.fromHtml) + setSelected(true) agar marquee benar jalan
#    (anchor = blok attach tombol channel BAWAAN, field x + selector 0x5 — bukan
#    tombol WA SniffConfig yang sudah dihapus 2026-12-31)
python3 - "$WORK/src/smali/f4/j.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p).read()
if "0x7f090334" in c:
    print("   f4/j: teks pelangi sudah dipasang, skip")
else:
    pat = (r'iget-object v0, v0, Lv3/f;->x:Lcom/google/android/material/button/MaterialButton;\s*\n\s*'
           r'new-instance v2, Lf4/a;\s*\n\s*'
           r'const/4 v3, 0x5\s*\n\s*'
           r'invoke-direct \{v2, v1, v3\}, Lf4/a;-><init>\(Lf4/j;I\)V\s*\n\s*'
           r'invoke-virtual \{v0, v2\}, Landroid/view/View;->setOnClickListener\(Landroid/view/View\$OnClickListener;\)V')
    m = re.search(pat, c)
    assert m, "blok attach tombol channel (field x, selector 0x5) tidak ditemukan di f4/j.smali"
    html = ("\U0001F4E2  Gunakan dengan bijak, "
            "<font color='#16a34a'>resiko ditanggung sendiri!</font>  \u203A")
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
# gradien teks catatan: mid-tone agar terbaca di kartu putih (mode terang)
# dan tetap hidup di mode gelap — v4 2027-01-01 'warna text disesuaikan'
python3 - "$WORK/src" <<'PY'
import glob, os, sys
root = sys.argv[1]
GRAD = {"#00ff66": "#00c853", "#00ffff": "#00b8d4", "#a855f7": "#8b5cf6"}
sites = 0
for p in glob.glob(os.path.join(root, "smali*", "**", "*.smali"), recursive=True):
    c = open(p, encoding="utf-8").read()
    n = sum(c.count(k) for k in GRAD)
    if n == 0:
        continue
    for k, v in GRAD.items():
        c = c.replace(k, v)
    open(p, "w", encoding="utf-8").write(c)
    sites += n
assert sites >= 4, f"warna gradien catatan hanya {sites}x (harus >= 4)"
print(f"   gradien catatan -> mid-tone ({sites} tempat): terbaca di mode terang & gelap")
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

echo "==> tema POLOS APTunnel (flat minimalis — permintaan pemilik 2026-12-31 'ganti tampilan polos')"
# Reskin v3 POLOS: latar gelap netral + kartu flat + SATU aksen hijau kalem
# (#22c55e), TANPA glow/frame neon/gradien — senada mockup tampilan polos
# yang disetujui pemilik (aptunnel-polos). Struktur & nama aset sama persis
# dengan tema sebelumnya, jadi semua patch & sanity check tetap valid.
#  1) palet warna — v4 (2027-01-01, permintaan pemilik 'add mode tema
#     terang'): values/ = palet TERANG (kartu putih, tinta hijau gelap,
#     aksen hijau #16a34a agar kontras di atas putih) dan values-night/ =
#     palet GELAP (persis palet POLOS gelap yang sudah disetujui pemilik).
#     Tombol bulan di header kini benar-benar berganti tema terang/gelap.
#     Semua drawable reskin memakai @color/... (bukan hex) supaya ikut palet.
python3 - "$WORK/src" <<'PY'
import glob, os, re, sys
root = sys.argv[1]
PAL_LIGHT = {
    "surface": "#fff6f8f7",
    "panel": "#ffffffff",
    "panel_soft": "#ffedf2ee",
    "teal": "#ff16a34a",
    "teal_dark": "#ff15803d",
    "teal_soft": "#ffe3f5e9",
    "ink": "#ff182019",
    "muted": "#ff5c6b62",
    "line": "#ffd7e0da",
    # status_background/line = latar pill status "APTunnel Tersambung"
    # (bg_status): pill putih semi-transparan + garis tipis
    "status_background": "#f2ffffff",
    "status_line": "#ffd7e0da",
    "red": "#ffdc2626",
    "red_soft": "#fffdecec",
    "green": "#ff16a34a",
    "blue": "#ff2f6fd0",
    "amber": "#ffb45309",
    "warning_background": "#fffff6dc",
    "warning_line": "#ffd9b545",
    # popup Snackbar status ('APTunnel Tersambung'/'Terputus') -> latar merah
    # (permintaan pemilik 2026-12-31 'bagian ini juga pake merah'); merah
    # jenuh #ef4444 senada tombol, sama di kedua mode
    "design_snackbar_background_color": "#ffef4444",
    # latar aplikasi (bg_app/bg_config kini shape XML, bukan PNG)
    "bg_app_color": "#fff6f8f7",
    "bg_config_color": "#fff6f8f7",
}
PAL_NIGHT = {
    "surface": "#ff0f1512",
    "panel": "#ff182019",
    "panel_soft": "#ff1f2a23",
    "teal": "#ff22c55e",
    "teal_dark": "#ff4ade80",
    "teal_soft": "#ff1a2b20",
    "ink": "#ffe7ede9",
    "muted": "#ff8fa098",
    "line": "#ff2a342d",
    "status_background": "#f2182019",
    "status_line": "#ff2a342d",
    "red": "#ffff6b61",
    "red_soft": "#ff3a1d1b",
    "green": "#ff22c55e",
    "blue": "#ff5b8def",
    "amber": "#ffe7c26a",
    "warning_background": "#ff2a2314",
    "warning_line": "#ff6b561f",
    "design_snackbar_background_color": "#ffef4444",
    "bg_app_color": "#ff0f1512",
    "bg_config_color": "#ff101714",
}
# CATATAN: form_input_stroke / form_toggle_* ada sebagai file selector di
# res/color/ (bukan values) dan merujuk palet (teal/line/ink/panel) — ikut
# tema otomatis. JANGAN mendefinisikannya ulang di values (aapt2 konflik).
files = sorted(set(glob.glob(os.path.join(root, "res", "values", "colors.xml"))
                   + glob.glob(os.path.join(root, "res", "values-night", "colors.xml"))))
assert len(files) == 2, f"colors.xml values/values-night: {files}"
total = 0
for p in files:
    PAL = PAL_NIGHT if "values-night" in os.path.dirname(p) else PAL_LIGHT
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
#  2) ikon status bar per mode: values/bools.xml TIDAK dipaksa false lagi
#     (2027-01-01) — bawaan base APK: values/ (terang) = true (ikon GELAP di
#     atas status bar terang), values-night/ (gelap) = false (ikon putih di
#     atas status bar gelap). Sebelumnya dipaksa false di kedua mode untuk
#     selalu-gelap; itu membuat ikon tak terlihat saat mode terang.

#  3) drawable panel, input, status pill, popup menu -> versi POLOS (flat,
#     tanpa layer glow & gradien — kartu solid + garis tepi tipis)
cat > "$WORK/src/res/drawable/bg_panel.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/panel" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="16.0dip" />
    <padding android:bottom="12.0dip" android:left="12.0dip" android:right="12.0dip" android:top="12.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_input.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/panel" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="12.0dip" />
    <padding android:bottom="8.0dip" android:left="12.0dip" android:right="12.0dip" android:top="8.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_status.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/status_background" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="20.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_action_menu.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/panel" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="18.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_connect_neon.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ffef4444" />
    <corners android:radius="27.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_bottom_nav.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/panel" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="32.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_title_pill.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/panel" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="16.0dip" />
    <padding android:bottom="8.0dip" android:left="16.0dip" android:right="16.0dip" android:top="8.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_btn_neon.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#ffef4444" />
    <corners android:radius="16.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_search_neon.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/panel" />
    <stroke android:width="1.0dip" android:color="@color/line" />
    <corners android:radius="24.0dip" />
    <padding android:bottom="10.0dip" android:left="14.0dip" android:right="12.0dip" android:top="10.0dip" />
</shape>
XML
cat > "$WORK/src/res/drawable/ic_neon_search.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="18.0dip" android:height="18.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="@color/muted"
        android:pathData="M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z" />
</vector>
XML
cat > "$WORK/src/res/drawable/ic_neon_person.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="16.0dip" android:height="16.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="@color/teal"
        android:pathData="M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z" />
</vector>
XML
cat > "$WORK/src/res/drawable/ic_neon_bars.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="16.0dip" android:height="16.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="@color/teal"
        android:pathData="M4,13h4v7h-4z M10,7h4v13h-4z M16,1h4v19h-4z" />
</vector>
XML
mkdir -p "$WORK/src/res/color"
cat > "$WORK/src/res/color/nav_item_tint.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<selector
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:color="@color/teal" android:state_checked="true" />
    <item android:color="@color/muted" />
</selector>
XML
# ikon nav (redesign 2026-12-30): terpilih GELAP supaya kontras di atas pill
# indikator; tidak terpilih abu netral. Label tetap memakai nav_item_tint
# (terpilih hijau polos) — dua selector terpisah karena ikon berada DI DALAM
# pill indikator, label DI LUAR pill (di bar gelap).
cat > "$WORK/src/res/color/nav_icon_tint.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<selector
  xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:color="#ff0f1512" android:state_checked="true" />
    <item android:color="@color/muted" />
</selector>
XML
cat > "$WORK/src/res/drawable/ic_title_bolt.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="20.0dip" android:height="20.0dip"
    android:viewportWidth="24.0" android:viewportHeight="24.0">
    <path android:fillColor="@color/teal"
        android:pathData="M11,21h-1l1,-7L7.5,14c-0.58,0 -0.57,-0.32 -0.38,-0.66 0.19,-0.34 0.05,-0.08 0.07,-0.12C8.48,10.94 10.42,7.54 13,3h1l-1,7h3.5c0.49,0 0.56,0.33 0.47,0.51l-0.07,0.15C12,17.5 11,21 11,21z" />
</vector>
XML
#  3b) latar tema POLOS (bg_app utk seluruh aplikasi, bg_config utk halaman
#      Config) — v4 2027-01-01: shape XML solid @color (bukan PNG) supaya
#      ikut palet terang/gelap otomatis. PNG bawaan base APK dihapus supaya
#      tidak konflik dengan XML (nama resource sama).
for png in bg_app.png bg_config.png; do
  rm -f "$WORK/src/res/drawable-nodpi/$png"
done
cat > "$WORK/src/res/drawable/bg_app.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/bg_app_color" />
</shape>
XML
cat > "$WORK/src/res/drawable/bg_config.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<shape
  xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@color/bg_config_color" />
</shape>
XML
echo "   res/drawable/bg_app.xml + bg_config.xml terpasang (solid @color, ikut tema)"
#  4) item popup/dropdown yang masih hard-code putih -> panel gelap polos
for f in bg_action_menu_item.xml bg_dropdown_option.xml; do
  p="$WORK/src/res/drawable/$f"
  assert_cnt=$(grep -c '#ffffffff' "$p" || true)
  if [ "$assert_cnt" -ge 1 ]; then
    sed -i 's|#ffffffff|@color/panel|g' "$p"
    echo "   $f: solid putih -> @color/panel (ikut tema, $assert_cnt tempat)"
  fi
done

#  6) layout activity_main: bottom nav pill mengambang (redesign 2026-12-30:
#     margin 16dip, indikator pill Widget.APTunnel.NavIndicator di
#     belakang ikon tab terpilih, ikon tint nav_icon_tint, ripple halus)
#     + status putih + judul app jadi pill polos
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
           'app:itemIconTint="@color/nav_icon_tint" app:itemRippleColor="#3322c55e" '
           'app:itemTextColor="@color/nav_item_tint" app:labelVisibilityMode="labeled" app:menu="@menu/bottom_nav" />')
assert c.count(old_nav) == 1, "tag BottomNavigationView tidak persis 1x"
c = c.replace(old_nav, new_nav)
old_status = 'android:textStyle="bold" android:textColor="@color/teal_dark" android:id="@id/headerStatusText"'
assert c.count(old_status) == 1, "headerStatusText tidak persis 1x"
c = c.replace(old_status,
              'android:textStyle="bold" android:textColor="@color/ink" android:id="@id/headerStatusText"')
old_title = ('<TextView android:textSize="20.0sp" android:textStyle="bold" android:textColor="@color/ink" '
             'android:ellipsize="end" android:gravity="center_vertical" android:layout_width="0.0dip" '
             'android:layout_height="wrap_content" android:text="@string/app_name" android:maxLines="1" '
             'android:includeFontPadding="false" android:layout_weight="1.0" android:layout_marginStart="8.0dip" />')
new_title = ('<TextView android:textSize="20.0sp" android:textStyle="bold" android:textColor="@color/ink" '
             'android:ellipsize="end" android:gravity="center_vertical" android:background="@drawable/bg_title_pill" '
             'android:drawableStart="@drawable/ic_title_bolt" android:drawablePadding="8.0dip" '
             'android:layout_width="0.0dip" android:layout_height="wrap_content" android:text="@string/app_name" '
             'android:maxLines="1" android:includeFontPadding="false" android:layout_weight="1.0" '
             'android:layout_marginStart="8.0dip" android:layout_marginEnd="8.0dip" />')
assert c.count(old_title) == 1, "tag judul app tidak persis 1x"
c = c.replace(old_title, new_title)
open(p, "w", encoding="utf-8").write(c)
print("   activity_main: bottom nav pill, status putih, judul pill polos")
PY
#  7) drawer: pill versi -> teks putih
sed -i 's|android:textColor="@color/teal_dark" android:id="@id/drawerVersionText"|android:textColor="@color/ink" android:id="@id/drawerVersionText"|' "$WORK/src/res/layout/drawer_header.xml"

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
#      memakai tombol MERAH bg_btn_neon (permintaan pemilik 2026-12-31
#      'yang tombol hijau jadi tombol merah' — lanjutan tombol connect;
#      tombol aksi kini merah seragam, aksen tema tetap hijau)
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
           '        <item name="android:color">@color/teal</item>\n'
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

#  9b) smali k4/e: popup Snackbar status (muncul saat konek -> "APTunnel
#      Tersambung", saat putus -> popup status lain) — tint runtime di blok
#      popup menunjuk @color/green (0x7f060064). PERMINTAAN PEMILIK
#      2026-12-31 'bagian ini juga pake merah': tunjuk const ke btn_red
#      (0x7f060326, #ffef4444 — merah jenuh senada tombol; merah jenuh tidak
#      dibalik smart dark mode HP pemilik, abu-abu gelap fallback style
#      #323232 sebelumnya terbalik jadi abu terang di HP pemilik).
#      Catatan: ini SATU-SATUNYA setBackgroundTintList k2/h di k4/e (tint
#      popup, bukan tombol dialog prompt seperti dulu disangka).
python3 - "$WORK/src/smali/k4/e.smali" <<'PY'
import re, sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "const v3, 0x7f060326" in c:
    print("   k4/e: tint popup sudah merah, skip")
else:
    pat = (r'const v3, 0x7f060064\s*\n\s*'
           r'invoke-static \{v0, v3\}, Lv/b;->a\(Landroid/content/Context;I\)I\s*\n\s*'
           r'move-result v0\s*\n\s*'
           r'invoke-static \{v0\}, Landroid/content/res/ColorStateList;->valueOf\(I\)Landroid/content/res/ColorStateList;\s*\n\s*'
           r'move-result-object v0\s*\n\s*'
           r'iget-object v3, v12, Lk2/i;->i:Lk2/h;\s*\n\s*'
           r'invoke-virtual \{v3, v0\}, Lk2/h;->setBackgroundTintList\(Landroid/content/res/ColorStateList;\)V')
    m = re.search(pat, c)
    assert m, "blok tint popup snackbar (green) tidak ditemukan di k4/e.smali"
    c = c.replace(m.group(0), m.group(0).replace("0x7f060064", "0x7f060326"), 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   k4/e: tint popup status 'APTunnel Tersambung' -> btn_red #ffef4444")
PY
# verifikasi popup merah: const btn_red dipasang + fallback drawable snackbar merah
grep -q "const v3, 0x7f060326" "$WORK/src/smali/k4/e.smali" \
  || { echo "ERROR: tint popup btn_red (0x7f060326) tidak dipasang di k4/e.smali" >&2; exit 1; }
grep -q 'name="design_snackbar_background_color">#ffef4444' "$WORK/src/res/values/colors.xml" \
  || { echo "ERROR: design_snackbar_background_color tidak merah di colors.xml" >&2; exit 1; }
echo "   popup status 'APTunnel Tersambung': MERAH"

#  9c) smali c4/i1 (kartu config di layar Config): tombol utama 'Gunakan
#      Config' pada kartu dibuat PROGRAMATIK lewat AdaptiveButtonRow dgn
#      RUNTIME TINT @color/teal (hijau #22c55e) — tint ini menimpa drawable
#      apapun sehingga ganti bg_btn_neon saja tidak menjangkaunya. Permintaan
#      pemilik 2026-12-31 'yang tombol hijau jadi tombol merah': tambah
#      color BARU btn_red #ef4444 (id dipin 0x7f060326 di public.xml, pola
#      pinning sama seperti navPromoWa dulu) lalu tunjuk const
#      tint tombol ke btn_red. @color/teal TIDAK diubah — dipakai label nav,
#      badge, ikon & teks aksen di seluruh app (yang bukan tombol).
python3 - "$WORK/src/res/values/public.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if 'name="btn_red"' in c:
    print("   public.xml: btn_red sudah ada, skip")
else:
    assert 'id="0x7f060326"' not in c, "id 0x7f060326 sudah dipakai resource lain!"
    anchor = '<public type="color" name="zxing_viewfinder_mask" id="0x7f060325" />'
    assert anchor in c, "anchor zxing_viewfinder_mask (public.xml) tidak ada"
    open(p, "w", encoding="utf-8").write(c.replace(
        anchor, anchor + '\n    <public type="color" name="btn_red" id="0x7f060326" />', 1))
    print("   public.xml: btn_red = 0x7f060326")
PY
python3 - "$WORK/src/res/values/colors.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if 'name="btn_red"' in c:
    print("   colors.xml: btn_red sudah ada, skip")
else:
    anchor = '<color name="zxing_viewfinder_mask">#60000000</color>'
    assert anchor in c, "anchor zxing_viewfinder_mask (colors.xml) tidak ada"
    # cukup di values/ — tanpa override night, mode gelap pakai nilai sama
    open(p, "w", encoding="utf-8").write(c.replace(
        anchor, anchor + '\n    <color name="btn_red">#ffef4444</color>', 1))
    print("   colors.xml: btn_red #ffef4444 ditambahkan")
PY
python3 - "$WORK/src/smali/c4/i1.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
MSTART = (".method public final L([Lp4/f;Ljava/lang/Integer;)"
          "Lcom/oneftunnel/app/ui/common/AdaptiveButtonRow;")
i = c.find(MSTART)
assert i != -1, "method L (AdaptiveButtonRow) tidak ditemukan di c4/i1.smali"
j = c.find(".end method", i)
assert j != -1, ".end method untuk method L tidak ditemukan"
seg = c[i:j]
old = "    const v15, 0x7f060315\n"
n = seg.count(old)
assert n == 1, "const v15 teal di method L c4/i1: %dx (harus 1x)" % n
seg = seg.replace(old, "    const v15, 0x7f060326\n", 1)
open(p, "w", encoding="utf-8").write(c[:i] + seg + c[j:])
print("   c4/i1: tombol utama AdaptiveButtonRow ('Gunakan Config' kartu) -> btn_red")
PY

#  10) sanity: semua aset tema baru harus ada
for f in bg_connect_neon.xml bg_bottom_nav.xml bg_title_pill.xml \
         ic_neon_person.xml ic_neon_bars.xml bg_btn_neon.xml \
         bg_search_neon.xml ic_neon_search.xml; do
  test -f "$WORK/src/res/drawable/$f" || { echo "ERROR: res/drawable/$f hilang" >&2; exit 1; }
done
test -f "$WORK/src/res/color/nav_item_tint.xml" || { echo "ERROR: nav_item_tint.xml hilang" >&2; exit 1; }
# tombol merah: color btn_red terpasang + tint kartu menunjuk btn_red
grep -q 'name="btn_red" id="0x7f060326"' res/values/public.xml \
  || { echo "ERROR: id btn_red (0x7f060326) tidak ada di public.xml" >&2; exit 1; }
grep -q 'name="btn_red">#ffef4444' res/values/colors.xml \
  || { echo "ERROR: warna btn_red (#ffef4444) tidak ada di colors.xml" >&2; exit 1; }
python3 - "$WORK/src/smali/c4/i1.smali" <<'PY'
import sys
c = open(sys.argv[1], encoding="utf-8").read()
MSTART = (".method public final L([Lp4/f;Ljava/lang/Integer;)"
          "Lcom/oneftunnel/app/ui/common/AdaptiveButtonRow;")
i = c.find(MSTART)
assert i != -1, "method L (AdaptiveButtonRow) tidak ditemukan di sanity"
j = c.find(".end method", i)
seg = c[i:j]
assert "0x7f060326" in seg, "tint tombol kartu (method L) belum btn_red"
assert "0x7f060315" not in seg, "tint teal masih di method L (harus btn_red)"
print("   sanity: tombol kartu (AdaptiveButtonRow) memakai btn_red")
PY
for xml in bg_app.xml bg_config.xml; do
  test -f "$WORK/src/res/drawable/$xml" || { echo "ERROR: res/drawable/$xml hilang" >&2; exit 1; }
done
test ! -f "$WORK/src/res/drawable-nodpi/bg_app.png" || { echo "ERROR: drawable-nodpi/bg_app.png masih ada (harus shape XML)" >&2; exit 1; }
test ! -f "$WORK/src/res/drawable-nodpi/bg_config.png" || { echo "ERROR: drawable-nodpi/bg_config.png masih ada (harus shape XML)" >&2; exit 1; }
grep -q "@color/bg_app_color" "$WORK/src/res/drawable/bg_app.xml" \
  || { echo "ERROR: bg_app.xml tidak memakai @color/bg_app_color" >&2; exit 1; }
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
# Latar gambar autoconfig_bg.png TIDAK DIPASANG LAGI — tema polos: halaman
# Config Gratis memakai warna solid flat (AutoConfigActivity C_BG), tanpa
# gambar latar (permintaan pemilik 2026-12-31 'ganti tampilan polos').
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
if grep -aq "autoconfig_bg" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat autoconfig_bg — tema polos tanpa gambar latar (compile ulang)." >&2
  exit 1
fi
# Fitur PROMO WA DIHAPUS TOTAL atas permintaan pemilik 2026-12-31
# ('hapus beresihkan promo wa') — halaman PromoWaActivity, tombol nav ke-4,
# kartu promosi, nomor WA admin & link wa.me TIDAK BOLEH ada lagi di dex.
if grep -aq "PromoWaActivity" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat PromoWaActivity — fitur Promo WA harus sudah dihapus total (compile ulang)." >&2
  exit 1
fi
if grep -aq "wa.me/6285888801241" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat link wa.me admin — fitur Promo WA harus sudah dihapus total (compile ulang)." >&2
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
           "Lcom/aptunnel/update/AppUpdater;->onAppStart(Landroid/app/Activity;)V\n")
    c = c.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   MainActivity: AppUpdater.onAppStart dipasang di onCreate")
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
echo "   fitur update aplikasi: terpasang (permission + provider APK + hook onCreate)"

# FITUR TAHUN BARU DIHAPUS TOTAL (permintaan pemilik 2026-12-31: 'untuk tahun
# baru hapus juga dan menuju tahun baru juga hapus') — overlay greeting
# "Selamat Menuju Tahun Baru" + kembang api/petasan bersuara + banner tahun
# baru + saklar bot (/petasan_*, /banner_*) + endpoint Worker /greeting
# semuanya dibuang. Dex TIDAK BOLEH lagi memuat sisa-sisanya.
if grep -aq "NewYearGreeting" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat NewYearGreeting — fitur tahun baru harus sudah dihapus total" >&2
  exit 1
fi
if grep -aq "workers.dev/greeting" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat URL saklar /greeting — fitur tahun baru harus sudah dihapus total" >&2
  exit 1
fi
echo "   fitur tahun baru (greeting + petasan + banner): DIHAPUS TOTAL"
#   5) metode pembuka aktivitas di MainActivity (dipanggil android:onClick)
python3 - "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "onOpenAutoConfig" in c:
    print("   MainActivity: metode pembuka sudah ada, skip")
else:
    # v4.1 2027-01-01: kirim mode night EFEKTIF aplikasi ke AutoConfigActivity.
    # Halaman itu Activity BIASA (bukan AppCompatActivity) — uiMode resource-nya
    # mengikuti SISTEM, jadi toggle bulan di aplikasi tidak mengubahnya
    # (keluhan pemilik: 'di mode gelap kok gak berubah masih terang').
    # Sumber mode: h/r.h = AppCompat sDefaultNightMode (patch p3/w memetakan
    # SYSTEM/DARK -> 2, LIGHT -> 1). 2 = gelap -> extra aptunnel_night=true.
    meth = ("\n.method public onOpenAutoConfig(Landroid/view/View;)V\n"
            "    .locals 4\n\n"
            "    new-instance v0, Landroid/content/Intent;\n\n"
            "    const-class v1, Lcom/aptunnel/auto/AutoConfigActivity;\n\n"
            "    invoke-direct {v0, p0, v1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V\n\n"
            "    sget v2, Lh/r;->h:I\n\n"
            "    const/4 v3, 0x2\n\n"
            "    if-ne v2, v3, :cond_terang\n\n"
            "    const/4 v3, 0x1\n\n"
            "    goto :goto_put\n\n"
            "    :cond_terang\n"
            "    const/4 v3, 0x0\n\n"
            "    :goto_put\n"
            "    const-string v2, \"aptunnel_night\"\n\n"
            "    invoke-virtual {v0, v2, v3}, Landroid/content/Intent;->putExtra(Ljava/lang/String;Z)Landroid/content/Intent;\n\n"
            "    invoke-virtual {p0, v0}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V\n\n"
            "    return-void\n"
            ".end method\n")
    if not c.endswith("\n"):
        c += "\n"
    open(p, "w", encoding="utf-8").write(c + meth)
    print("   MainActivity: metode onOpenAutoConfig ditambahkan")
PY
#   5b) NAV BAWAH 3 TOMBOL: Beranda | Config | Config Gratis
#       (tombol ke-3 'Config Gratis' permintaan pemilik 2026-12-25 — tombol
#       besar CONFIG OTOMATIS di Beranda pindah ke bar nav bawah).
#       Fitur PROMO WA DIHAPUS TOTAL atas permintaan pemilik 2026-12-31
#       ('hapus beresihkan promo wa') — TANPA id navPromoWa, TANPA ikon
#       ic_nav_promo, TANPA dispatch onOpenPromoWa (kembali ke 3 tombol).
#       - menu bottom_nav mendapat item ke-3 TANPA android:id (getItemId()
#         = 0, unik vs nav_home/nav_config) + judul literal 'Config Gratis'
#         + ikon vector petir baru ic_nav_free (ditint nav_item_tint);
#       - klik di-dispatch lewat patch smali androidx/lifecycle/c0.smali
#         (satu-satunya lokasi getItemId() nav_home/nav_config dibandingkan):
#         id==0 -> MainActivity.onOpenAutoConfig, listener balik false supaya
#         tab sebelumnya tetap terpilih saat balik dari layar Config Otomatis.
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
if "onOpenAutoConfig" in c:
    print("   c0.smali: patch nav Config Gratis sudah ada, skip")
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
           "    move p1, v0\n")
    c = c.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   c0.smali: tab nav tanpa id (Config Gratis) -> onOpenAutoConfig")
PY
#   6) verifikasi injeksi Config Otomatis — build gagal kalau ada yang lepas
if grep -q "btn_auto_config" res/layout/fragment_home.xml; then
  echo "ERROR: tombol besar btn_auto_config masih ada di fragment_home (sudah dipindah ke nav bawah)" >&2
  exit 1
fi
# Banner beranda (jalur klik lama ke Config Otomatis) SUDAH DIHAPUS —
# fragment_home TIDAK BOLEH lagi memuat onClick onOpenAutoConfig; pembuka
# halaman kini hanya tab 'Config Gratis' di nav bawah (patch c0.smali di atas).
if grep -q "onOpenAutoConfig" res/layout/fragment_home.xml; then
  echo "ERROR: onClick banner Config Otomatis masih ada di fragment_home.xml — banner beranda harus sudah dihapus" >&2
  exit 1
fi
grep -q "onOpenAutoConfig" smali/com/oneftunnel/app/MainActivity.smali \
  || { echo "ERROR: metode onOpenAutoConfig tidak ada di MainActivity.smali" >&2; exit 1; }
grep -q "AutoConfigActivity" AndroidManifest.xml \
  || { echo "ERROR: AutoConfigActivity tidak terdaftar di manifest" >&2; exit 1; }
#   6b) verifikasi NAV BAWAH 3 TOMBOL (Beranda | Config | Config Gratis)
NITEMS=$(grep -c "<item" res/menu/bottom_nav.xml || true)
if [ "$NITEMS" != "3" ]; then
  echo "ERROR: menu nav bawah harus 3 item (dapat: $NITEMS)" >&2
  exit 1
fi
grep -q "ic_nav_free" res/menu/bottom_nav.xml \
  || { echo "ERROR: item 'Config Gratis' (ic_nav_free) tidak ada di bottom_nav.xml" >&2; exit 1; }
test -f "$WORK/src/res/drawable/ic_nav_free.xml" \
  || { echo "ERROR: res/drawable/ic_nav_free.xml tidak ada" >&2; exit 1; }
grep -q "onOpenAutoConfig" smali/androidx/lifecycle/c0.smali \
  || { echo "ERROR: patch klik nav Config Gratis tidak ada di c0.smali" >&2; exit 1; }
# anti-regresi: sisa tombol/halaman Promo WA TIDAK BOLEH ada (dihapus total)
if grep -q "ic_nav_promo" res/menu/bottom_nav.xml; then
  echo "ERROR: sisa tombol 'Promo WA' (ic_nav_promo) masih ada di bottom_nav.xml — fitur Promo WA harus sudah dihapus total" >&2
  exit 1
fi
if grep -q "navPromoWa" res/values/public.xml || grep -q "navPromoWa" res/values/ids.xml; then
  echo "ERROR: id navPromoWa masih ada di values — fitur Promo WA harus sudah dihapus total" >&2
  exit 1
fi
if grep -q "onOpenPromoWa" smali/androidx/lifecycle/c0.smali; then
  echo "ERROR: dispatch onOpenPromoWa masih ada di c0.smali — fitur Promo WA harus sudah dihapus total" >&2
  exit 1
fi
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
echo "   nav bawah redesign: pill indikator polos 56x32 + container pill penuh (terpasang)"
echo "   nav bawah 3 tombol: Beranda | Config | Config Gratis (terpasang)"
python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); assert isinstance(d.get("configs"), list); print("   assets/configs_aptunnel.json valid: %d config bawaan" % len(d["configs"]))' "$WORK/src/assets/configs_aptunnel.json"
if test -f "$WORK/src/res/drawable-nodpi/autoconfig_bg.png"; then
  echo "ERROR: autoconfig_bg.png masih dipasang — tema polos tanpa gambar latar" >&2
  exit 1
fi
for png in autoconfig_shield autoconfig_stripes autoconfig_refresh \
           autoconfig_person autoconfig_bolt autoconfig_logo \
           autoconfig_bars autoconfig_calendar autoconfig_shieldcheck autoconfig_plane \
           autoconfig_wa autoconfig_lockwarn autoconfig_spark \
           donasi_heart donasi_qris; do
  test -f "$WORK/src/res/drawable-nodpi/$png.png" \
    || { echo "ERROR: $png.png tidak masuk ke res/drawable-nodpi APK" >&2; exit 1; }
done
echo "   fitur Config Otomatis v4: terpasang (banner Password + Join Channel + AppUpdater + tombol Donasi)"

# Fitur PROMO WA DIHAPUS TOTAL atas permintaan pemilik 2026-12-31
# ('hapus beresihkan promo wa') — tombol nav ke-4 'Promo WA', halaman
# PromoWaActivity (source rebrand/promowa/ DIHAPUS), kartu promosi di
# Beranda, nomor WA admin 085888801241, link wa.me, dan semua drawable
# promosi TIDAK dibuat lagi. Anti-regresi: build GAGAL bila ada sisa.
echo "==> fitur Promo WA dihapus total (permintaan pemilik 2026-12-31)"
if grep -q "PromoWaActivity" AndroidManifest.xml; then
  echo "ERROR: PromoWaActivity masih terdaftar di manifest — fitur Promo WA harus sudah dihapus total" >&2
  exit 1
fi
if grep -q "onOpenPromoWa\|onCopyWaAdmin\|onChatWaAdmin" smali/com/oneftunnel/app/MainActivity.smali; then
  echo "ERROR: metode promo WA masih ada di MainActivity.smali — fitur Promo WA harus sudah dihapus total" >&2
  exit 1
fi
for token in banner_promo_wa promo_wa_card btn_copy_wa btn_chat_wa \
            onCopyWaAdmin onChatWaAdmin "OPEN JASA WA BUSINESS"; do
  if grep -q "$token" res/layout/fragment_home.xml; then
    echo "ERROR: sisa kartu promosi ($token) masih ada di fragment_home.xml — fitur Promo WA harus sudah dihapus total" >&2
    exit 1
  fi
done
for dres in bg_promo_card bg_btn_wa_green bg_btn_wa_outline ic_nav_promo; do
  if test -f "res/drawable/$dres.xml"; then
    echo "ERROR: drawable promosi $dres.xml masih ada — fitur Promo WA harus sudah dihapus total" >&2
    exit 1
  fi
done
echo "   fitur Promo WA: DIHAPUS TOTAL (nav kembali 3 tombol, tanpa halaman/kartu/nomor promo)"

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
#     versi lama pun langsung tampil gelap.
#  3) v4 2027-01-01 — tema terang benar-benar jalan lagi: LIGHT dipetakan
#     kembali ke 1 (MODE_NIGHT_NO). Versi sebelumnya memetakan LIGHT -> YES
#     (selalu gelap) karena palet terang belum lengkap — mode terang
#     menampilkan sisa config terang asli 1FTunnel (windowBackground putih,
#     ikon status bar tak terlihat). Kini palet TERANG lengkap tersedia
#     (blok palet v4 di atas + semua drawable @color), jadi LIGHT aman.
#     Catatan teknis: di smali method c, konstanta v1=0x2 (MODE_NIGHT_YES)
#     dan v2=0x1 (MODE_NIGHT_NO) — terverifikasi dari h/e0.u (mode 1 ->
#     uiMode 0x10 NO, mode 2 -> uiMode 0x20 YES).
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
b = b.replace(old, new, 1)

#  3) LIGHT TETAP -> MODE_NIGHT_NO (1) — v4 2027-01-01: tema terang aktif
light_no = ":cond_1\n    move p0, v2\n\n    goto :goto_0"
assert b.count(light_no) == 1, "blok mapping LIGHT (MODE_NIGHT_NO) tidak ada/diubah di method c"
c = c[:m.start()] + b + c[m.end():]
open(p, "w", encoding="utf-8").write(c)
print("   p3/w: SYSTEM -> MODE_NIGHT_YES; LIGHT -> MODE_NIGHT_NO (tema terang aktif)")
PY
# verifikasi mode gelap default — build gagal kalau patch tidak lengkap
if grep -rq "ThemeMode;->SYSTEM" smali*/com/oneftunnel/app/data/model/AppSettings.smali 2>/dev/null; then
  echo "ERROR: masih ada default SYSTEM di AppSettings (patch dark mode kurang)" >&2; exit 1
fi
cnt=$(grep -h "ThemeMode;->DARK" smali*/com/oneftunnel/app/data/model/AppSettings.smali 2>/dev/null | wc -l)
[ "$cnt" -ge 3 ] || { echo "ERROR: default DARK AppSettings tidak lengkap ($cnt/3)" >&2; exit 1; }
grep -q "move p0, v1" smali*/p3/w.smali \
  || { echo "ERROR: mapping SYSTEM->MODE_NIGHT_YES tidak ada di p3/w" >&2; exit 1; }
echo "   default gelap (SYSTEM/DARK -> MODE_NIGHT_YES) + LIGHT -> MODE_NIGHT_NO: terpasang"

echo "==> set versionCode + versionName (disamakan dengan 1FTunnel: 0.7.30 / 159)"
# CI memberi APTUNNEL_VERSION_CODE=159 + APTUNNEL_VERSION_NAME=0.7.30 agar
# build tampil persis seperti 1FTunnel asli (permintaan pemilik 2027-01-02).
# Build lokal tanpa env: fallback bump +1 dari apktool.yml (versionName tetap).
# versionName ikut diset supaya yang tampil di Info aplikasi & AppUpdater
# konsisten dengan version.json.
# String versi yang HARDCODED di smali (log beranda "… 0.7.26 (152)",
# "… 0.7.26", User-Agent "…/0.7.26") juga dipatch mengikuti versi ini.
python3 - "$WORK/src/apktool.yml" "$WORK/src" <<'PY'
import os, re, sys, glob
p, srcdir = sys.argv[1], sys.argv[2]
c = open(p, encoding="utf-8").read()
env = os.environ.get("APTUNNEL_VERSION_CODE", "").strip()
if env:
    assert re.fullmatch(r"\d+", env), "APTUNNEL_VERSION_CODE harus angka: %r" % env
    src = "APTUNNEL_VERSION_CODE (CI: samakan 1FTunnel)"
else:
    m = re.search(r"versionCode:\s*(\d+)", c)
    assert m, "versionCode tidak ditemukan di apktool.yml"
    env = str(int(m.group(1)) + 1)
    src = "bump otomatis (+1, build lokal)"
c2, n = re.subn(r"versionCode:\s*\d+", f"versionCode: {env}", c, count=1)
assert n == 1, "versionCode tidak ditemukan di apktool.yml"
vn = os.environ.get("APTUNNEL_VERSION_NAME", "").strip()
if not vn:
    m = re.search(r"versionName:\s*'?([^'\n]*)'?", c2)
    vn = (m.group(1) if m else "0.7.26").strip() or "0.7.26"
assert re.fullmatch(r"[0-9A-Za-z._-]+", vn), "APTUNNEL_VERSION_NAME aneh: %r" % vn
c2, n2 = re.subn(r"versionName:\s*'?[^'\n]*'?", f"versionName: {vn}", c2, count=1)
assert n2 == 1, "versionName tidak ditemukan di apktool.yml"
# Perluas dukungan perangkat (permintaan pemilik 2027-01-02 "bisa install
# untuk semua versi hp android"): minSdkVersion 24 (Android 7.0) -> 21
# (Android 5.0). Batas aman terendah utk APK ini: native multidex
# (classes.dex+classes2.dex+classes3.dex) butuh API 21+, AndroidX/Material
# juga berbasis 21 — di bawah 21 app ter-install tapi pasti crash saat buka.
# Guard SDK_INT di kode sudah benar (mis. NotificationChannel dibungkus
# SDK_INT>=26). targetSdk TIDAK diubah (36) supaya Android baru tetap normal;
# ABI base sudah arm64-v8a + armeabi-v7a (HP 32-bit & 64-bit tercakup).
c2, n3 = re.subn(r"minSdkVersion:\s*\d+", "minSdkVersion: 21", c2, count=1)
assert n3 == 1, "minSdkVersion tidak ditemukan di apktool.yml"
open(p, "w", encoding="utf-8").write(c2)
print(f"   versionCode -> {env} ({src}, versionName {vn}, minSdk -> 21)")

# Patch versi yang HARDCODED di smali: base 1FTunnel v0.7.26 (versionCode 152).
# (a) INT konstanta versionCode tampilan: pola
#       const/16 vX, 0x98
#       invoke-static {vX}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
#     diikuti (±15 baris) const-string "0.7.26" — ada tepat 2 titik:
#     header drawer (MainActivity) & halaman Tentang (a4/d), keduanya
#     diformat lewat resource drawer_version_format ("Versi %1$s (%2$d)").
#     Konstanta 0x98 lain (core/a: daftar int generik, l4/a: default
#     AppSettings) BUKAN versi dan WAJIB dibiarkan.
# (b) Pola "0.7.26 (152)" (log beranda, 1 kemunculan) -> "{vn} ({vc})".
# (c) Sisa "0.7.26" (judul, User-Agent "APTunnel/0.7.26", dsb) -> versionName.
vc_hex = f"0x{int(env):x}"
pat_int = re.compile(
    r"(const(?:/16)? (?:v|p)\d+, )0x98"
    r"(\n\s*invoke-static \{(?:v|p)\d+\}, Ljava/lang/Integer;->valueOf\(I\)Ljava/lang/Integer;)"
)
pat_pair = f"0.7.26 (152)"
hit_int, hit_pair, hit_all, files = 0, 0, 0, 0
for f in glob.glob(os.path.join(srcdir, "smali*", "**", "*.smali"), recursive=True):
    t = open(f, encoding="utf-8", errors="surrogateescape").read()
    if "0.7.26" not in t and "0x98" not in t:
        continue
    def sub_int(m, _t=t):
        global hit_int
        tail = _t[m.end():m.end() + 600]
        if "const-string" in tail and '"0.7.26"' in tail:
            hit_int += 1
            return f"{m.group(1)}{vc_hex}{m.group(2)}"
        return m.group(0)
    t2 = pat_int.sub(sub_int, t)
    t2 = t2.replace(pat_pair, f"{vn} ({env})")
    hit_pair += t.count(pat_pair)
    t2 = t2.replace("0.7.26", vn)
    hit_all += t2.count("0.7.26")
    if t2 != t:
        open(f, "w", encoding="utf-8", errors="surrogateescape").write(t2)
        files += 1
assert hit_int == 2, f"int versionCode 0x98 (tampilan) harus tepat 2x ter-patch, dapat {hit_int}"
assert hit_pair == 1, f"string '0.7.26 (152)' harus tepat 1x di smali, dapat {hit_pair}"
assert hit_all == 0, f"masih ada sisa '0.7.26' di smali ({hit_all} kemunculan)"
print(f"   versi tampilan smali -> {vn} ({env}): {files} file dipatch "
      f"(int 0x98->0x{int(env):x} {hit_int}x, log beranda 1x, sisa 0.7.26: 0)")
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

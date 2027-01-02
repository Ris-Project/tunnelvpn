#!/usr/bin/env bash
# Build JETunnel (rebrand 1FTunnel v0.7.26) + fitur Config Gratis + update
# otomatis.
#
# REBRAND 2027-01-02 (permintaan pemilik: "ganti nama apk jadi JETunnel ...
# dan logo juga"): APK dasar 1FTunnel v0.7.26 di-rebrand jadi JETunnel:
#   - nama aplikasi 1FTunnel -> JETunnel (semua string yang terlihat);
#   - scheme link 1ftunnel:// -> jetunnel:// (parser, share, intent-filter);
#   - ekstensi file config .1ftnl -> .jenl (magic file "1FTNL" TIDAK
#     disentuh — format file tetap kompatibel dengan config lama);
#   - logo launcher + ikon notifikasi baru (rebrand/icons/logo_jetunnel.png
#     + ic_stat_jetunnel-*.png, dibuat scripts/gen_jetunnel_logo.py);
#   - link Telegram lama (t.me/OneFTunnel, Beranda + Tentang) -> channel
#     WhatsApp admin; kredit "by 1FORCR" -> "by RiswanTSM";
#   - Package id TETAP com.oneftunnel.app (mengganti package id = membusak
#     seluruh smali; tidak terlihat pemakai).
#
# FITUR BARU di halaman Config Gratis (permintaan pemilik 2027-01-02 —
# "untuk impor link dan import file dan salin link juga dan import qr code
# juga dan untuk cadangakn dan pulihkan dan di bot juga"): Impor Link,
# Impor File, Impor QR (kamera/gambar — ZXing), Salin Link, tampilkan QR
# per config, Cadangkan, Pulihkan — semua di classes3.dex
# (com.oneftunnel.auto), hasil impor tersimpan lokal sebagai "Config Kamu".
# Versi BOT-nya (decode QR dari foto, /backup, /link) di src/worker.js.
#
# Patch lain yang dipasang di atas APK dasar:
#   1. BYPASS VALIDATOR SIGNATURE (smali x3/k e()/c()/d(Z)) + RE-PIN hash
#      sertifikat di native lib liboneftunnel-security.so — WAJIB agar APK
#      yang di-sign dengan keystore sendiri bisa konek & ekspor/impor
#      config (tanpa ini selalu "ERR Invalid config." / "Invalid config.").
#   2. FITUR CONFIG GRATIS — tab ke-3 nav bawah (Beranda | Config |
#      Config Gratis) + asset offline-first configs_jetunnel.json.
#      Sumber daftar live: Worker Bot Telegram admin
#      https://tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config
#      (3 mirror cadangan non-workers.dev otomatis dicoba berurutan).
#      Link lama (1ftunnel:// era 1FTunnel, aptunnel:// era APTunnel,
#      ftunnel:// hasil bug regex bot) otomatis dinormalisasi ke
#      jetunnel:// saat dibuka, jadi semua config lama tetap jalan.
#   3. APP UPDATER — cek version.json (branch release-info, ditulis CI
#      tiap build), unduh APK di dalam aplikasi + dialog pemasangan.
#   4. VERSI 0.8.0 (160) + minSdk 21.
#
# Dipakai lokal dan oleh CI (.github/workflows/build-jetunnel.yml).
# Butuh: java, python3, APKTOOL_JAR (path jar apktool), AUTOCONFIG_DEX
# (dex hasil rebrand/autoconfig/compile.sh), dan opsional
# SIGNING_CERT_SHA256 (hash sertifikat keystore CI, 64 hex lowercase).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APKTOOL_JAR="${APKTOOL_JAR:?set APKTOOL_JAR=/path/to/apktool.jar}"
# jadikan absolut — script akan cd ke dalam build dir, path relatif tak lagi valid
APKTOOL_JAR="$(realpath "$APKTOOL_JAR")"
BASE_APK="$ROOT/rebrand/base/1ftunnel-v0.7.26.apk"
WORK="$ROOT/rebrand/build"
OUT="$ROOT/rebrand/JETunnel-unsigned.apk"

rm -rf "$WORK"
mkdir -p "$WORK"

echo "==> decode $BASE_APK"
java -jar "$APKTOOL_JAR" d -f --no-debug-info -q -o "$WORK/src" "$BASE_APK"
cd "$WORK/src"

echo "==> REBRAND JETUNNEL: nama, scheme, ekstensi, logo, link"
# Urutan penting: (a) string branding, (b) scheme/ekstensi, (c) handle
# Telegram & kredit, (d) rename file resource + pasang logo baru.
# Package com.oneftunnel.* TIDAK tersentuh ("oneftunnel" tidak memuat
# "1ftunnel"), begitu juga kelas OneFTunnelApplication dan nama style
# internal Widget.OneFTunnel.* (tidak terlihat pemakai; rename class =
# risiko ClassNotFound).
#
# (a) 1FTunnel -> JETunnel (smali + res xml + manifest + lisensi)
grep -rl "1FTunnel" smali* | xargs -r sed -i 's/1FTunnel/JETunnel/g'
find res -name '*.xml' -exec grep -l "1FTunnel" {} + | xargs -r sed -i 's/1FTunnel/JETunnel/g'
sed -i 's/1FTunnel/JETunnel/g' AndroidManifest.xml
sed -i 's/1FTunnel/JETunnel/g; s/1ftunnel/jetunnel/g' assets/licenses/slowdns.txt
# (b) scheme/MIME/tag internal: 1ftunnel -> jetunnel (parser, share link,
#     intent-filter, MIME x-1ftunnel-config, tag backup) + ekstensi file
#     config .1ftnl -> .jenl. MAGIC file "1FTNL" sengaja TIDAK disentuh
#     (format file ekspor tetap sama, config lama tetap bisa diimpor).
grep -rl "1ftunnel" smali* | xargs -r sed -i 's/1ftunnel/jetunnel/g'
find res -name '*.xml' -exec grep -l "1ftunnel" {} + | xargs -r sed -i 's/1ftunnel/jetunnel/g'
sed -i 's/1ftunnel/jetunnel/g' AndroidManifest.xml
grep -rl '\.1ftnl' smali* | xargs -r sed -i 's/\.1ftnl/.jenl/g'
#     ekstensi file BACKUP ekspor: .1ftnb (singkatan "1FTunnel backup",
#     dipakai nama file Ekspor File "…-backup-YYYYMMDD-HHmmss.1ftnb" di
#     c4/i1.smali) -> .jenb. Luput dari patch .1ftnl karena bentuknya
#     singkatan (tidak memuat kata "1ftunnel") — laporan pemilik
#     2027-01-02: file ekspor masih "JETunnel-backup-….1ftnb".
grep -rl '\.1ftnb' smali* | xargs -r sed -i 's/\.1ftnb/.jenb/g'
find res -name 'strings.xml' -path '*/values*' -exec sed -i -e 's/\.1ftnl/.jenl/g' -e 's/\.1ftnb/.jenb/g' {} +
# (b2) KOMPATIBILITAS IMPOR BACKUP/LOAD-BALANCE LAMA (2027-01-02, laporan
#     pemilik: file backup era 1FTunnel berisi "format":
#     "1ftunnel-config-backup" — sed global (b) ikut mengubah PEMBACA
#     p3/w.smali & core/b.smali sehingga app JETunnel menolak file lama!
#     Patch: pembaca menerima kedua format — baru "jetunnel-config-backup"
#     (ditulis file baru) dan lama "1ftunnel-config-backup" (file ekspor
#     era 1FTunnel tetap bisa dipulihkan). Load-balance sama pola.
#     Entri di dalam file tetap divalidasi magic "1FTnl." (tidak berubah).
python3 - "$WORK/src/smali/p3/w.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if '"1ftunnel-config-backup"' in c:
    print("   p3/w: fallback format backup lama sudah ada, skip")
else:
    old = ('    const-string v3, "jetunnel-config-backup"\n\n'
           '    invoke-static {v1, v3}, Ld5/r;->a(Ljava/lang/Object;Ljava/lang/Object;)Z\n\n'
           '    move-result v1\n\n'
           '    if-eqz v1, :cond_a\n\n'
           '    iget p0, p0, Lcom/oneftunnel/app/core/ConfigBackupCodec$BackupEnvelope;->b:I\n')
    assert c.count(old) == 1, "blok validasi format backup di p3/w.smali tidak unik (smali berubah?)"
    new = ('    const-string v3, "jetunnel-config-backup"\n\n'
           '    invoke-static {v1, v3}, Ld5/r;->a(Ljava/lang/Object;Ljava/lang/Object;)Z\n\n'
           '    move-result v1\n\n'
           '    if-nez v1, :cond_je_bak\n\n'
           '    iget-object v1, p0, Lcom/oneftunnel/app/core/ConfigBackupCodec$BackupEnvelope;->a:Ljava/lang/String;\n\n'
           '    const-string v3, "1ftunnel-config-backup"\n\n'
           '    invoke-static {v1, v3}, Ld5/r;->a(Ljava/lang/Object;Ljava/lang/Object;)Z\n\n'
           '    move-result v1\n\n'
           '    if-eqz v1, :cond_a\n\n'
           '    :cond_je_bak\n'
           '    iget p0, p0, Lcom/oneftunnel/app/core/ConfigBackupCodec$BackupEnvelope;->b:I\n')
    open(p, "w", encoding="utf-8").write(c.replace(old, new, 1))
    print("   p3/w: impor backup menerima format lama '1ftunnel-config-backup'")
PY
python3 - "$WORK/src/smali/com/oneftunnel/app/core/b.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if '"1ftunnel-load-balance"' in c:
    print("   b: fallback format load-balance lama sudah ada, skip")
else:
    old = ('    const-string v6, "jetunnel-load-balance"\n\n'
           '    invoke-static {v0, v6}, Ld5/r;->a(Ljava/lang/Object;Ljava/lang/Object;)Z\n\n'
           '    move-result v0\n\n'
           '    if-eqz v0, :cond_9\n\n'
           '    iget v0, p0, Lcom/oneftunnel/app/core/LoadBalanceBundleCodec$Envelope;->b:I\n')
    assert c.count(old) == 1, "blok validasi format load-balance di b.smali tidak unik (smali berubah?)"
    new = ('    const-string v6, "jetunnel-load-balance"\n\n'
           '    invoke-static {v0, v6}, Ld5/r;->a(Ljava/lang/Object;Ljava/lang/Object;)Z\n\n'
           '    move-result v0\n\n'
           '    if-nez v0, :cond_je_lb\n\n'
           '    iget-object v0, p0, Lcom/oneftunnel/app/core/LoadBalanceBundleCodec$Envelope;->a:Ljava/lang/String;\n\n'
           '    const-string v6, "1ftunnel-load-balance"\n\n'
           '    invoke-static {v0, v6}, Ld5/r;->a(Ljava/lang/Object;Ljava/lang/Object;)Z\n\n'
           '    move-result v0\n\n'
           '    if-eqz v0, :cond_9\n\n'
           '    :cond_je_lb\n'
           '    iget v0, p0, Lcom/oneftunnel/app/core/LoadBalanceBundleCodec$Envelope;->b:I\n')
    open(p, "w", encoding="utf-8").write(c.replace(old, new, 1))
    print("   b: impor load-balance menerima format lama '1ftunnel-load-balance'")
PY
# (c) handle Telegram lama + kredit developer -> JETunnel / channel WA
#     (Beranda f4/a, Tentang a4/a+a4/b, teks privacy/terms di strings)
find res -path '*/values*/strings.xml' -exec sed -i -e 's/Telegram @OneFTunnel atau grup @Oneftnl\./Channel WhatsApp JETunnel./g' -e 's/Telegram @OneFTunnel or the @Oneftnl group\./JETunnel WhatsApp channel./g' -e 's/@OneFTunnel/Channel WhatsApp JETunnel/g' {} +
#     judul & tombol channel (permintaan pemilik 2027-01-02, screenshot
#     Beranda bagian "Developer & komunitas": "bagian ini bukn channel
#     telegram tapi channel whatsapp yang sesuai"): SEMUA sisa kata
#     'Telegram' di strings pengguna -> 'WhatsApp' — mencakup judul
#     "Channel Telegram resmi" -> "Channel WhatsApp resmi", tombol
#     "Buka Channel Telegram" -> "Buka Channel WhatsApp", toast "buka
#     channel Telegram", dan teks kebijakan privasi "Tombol Telegram dan
#     toko" -> "Tombol WhatsApp dan toko". (Nama string resource lowercase
#     seperti about_official_telegram TIDAK tersentuh — case-sensitive,
#     referensi @string/ dari layout tetap valid.)
find res -path '*/values*/strings.xml' -exec sed -i 's/Telegram/WhatsApp/g' {} +
find res -name '*.xml' -exec grep -l "1FORCR" {} + | xargs -r sed -i 's/by 1FORCR/by RiswanTSM/g; s/1FORCR/JETunnel/g'
grep -rl "1FORCR" smali* | xargs -r sed -i 's/Developer: 1FORCR/Developer: RiswanTSM/g; s/1FORCR/JETunnel/g'
#     link t.me/OneFTunnel (Beranda + halaman Tentang) -> channel WhatsApp
grep -rl "https://t.me/OneFTunnel" smali* | xargs -r sed -i 's|https://t.me/OneFTunnel|https://whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d|g'
grep -rl "Telegram: https://whatsapp.com" smali* | xargs -r sed -i 's|Telegram: https://whatsapp.com|WhatsApp: https://whatsapp.com|g'
# (d) rename resource logo/ikon + tema, lalu pasang LOGO BARU JETunnel
find res -type f \( -name 'logo_1ftunnel*' -o -name 'ic_stat_1ftunnel*' \) | while read -r f; do
  mv "$f" "$(dirname "$f")/$(basename "$f" | sed 's/logo_1ftunnel/logo_jetunnel/; s/ic_stat_1ftunnel/ic_stat_jetunnel/')"
done
grep -rl "logo_1ftunnel\|ic_stat_1ftunnel\|Theme.OneFTunnel" res AndroidManifest.xml 2>/dev/null | xargs -r sed -i 's/logo_1ftunnel/logo_jetunnel/g; s/ic_stat_1ftunnel/ic_stat_jetunnel/g; s/Theme.OneFTunnel/Theme.JETunnel/g'
test -f "$ROOT/rebrand/icons/logo_jetunnel.png" || { echo "ERROR: rebrand/icons/logo_jetunnel.png tidak ada (jalankan scripts/gen_jetunnel_logo.py)" >&2; exit 1; }
cp "$ROOT/rebrand/icons/logo_jetunnel.png" res/drawable-nodpi/logo_jetunnel.png
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  test -f "$ROOT/rebrand/icons/ic_stat_jetunnel-$d.png" || { echo "ERROR: rebrand/icons/ic_stat_jetunnel-$d.png tidak ada" >&2; exit 1; }
  cp "$ROOT/rebrand/icons/ic_stat_jetunnel-$d.png" "res/drawable-$d/ic_stat_jetunnel.png"
done
echo "   rebrand: nama/scheme/ekstensi/link/logo -> JETunnel (logo + 5 ikon notifikasi baru terpasang)"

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
# APK di-sign kunci sendiri -> validator x3/k, yang membandingkan SHA-256
# sertifikat dengan milik 1FTunnel asli (d5d66658...327d589), menolak:
#   e(TunnelConfig)  -> dipakai jalur connect  -> "ERR Invalid config."
#   d(Z)             -> dipakai jalur ekspor/impor file config -> "Invalid config"
#   c()              -> hasil verifikasi signature (cache), prasyarat d(Z)
# Ketiganya dinetralkan agar build yang di-sign ulang bisa konek & ekspor.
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

echo "==> patch konstanta SHA-256 sertifikat di native lib & smali (fix ekspor/impor + fix SlowDNS)"
# TIGA titik verifikasi sertifikat APK harus di-re-pin ke keystore build ini
# (semuanya membandingkan SHA-256 sertifikat signing dengan hash 1FTunnel
# asli d5d66658...327d589):
#
# 1) HEX ASCII 64-char — liboneftunnel-security.so: NativeSecurity.encrypt/
#    decrypt membaca /base.apk, parsing APK Signing Block, membandingkan hash
#    sertifikat. Tanpa patch: toast "Invalid config." saat ekspor/impor
#    (sudah diperbaiki sejak rebrand pertama).
#
# 2) HEX ASCII 64-char — smali/x3/k.smali g(): membandingkan hash sertifikat
#    RUNTIME (PackageManager) + SHA-256 FILE libhev/libxray/libdnstt hasil
#    ekstraksi terhadap konstanta. Tanpa patch: cek integritas g() gagal.
#
# 3) 32 BYTE MENTAH (raw big-endian) — libdnstt.so (FIX 2027-01-02, permintaan
#    pemilik "kalo di aplikasi yang di dalam file rebrand/base masih bisa ko
#    slowdns coba perbaiki lagi semuah"): engine SlowDNS dijalankan sebagai
#    PROSES ANAK dan memverifikasi APK SENDIRI — membaca base.apk (dua
#    direktori di atas nativeLibraryDir), parsing APK Signing Block, lalu
#    membandingkan SHA-256 sertifikat dengan 32 byte mentah yang tertanam.
#    Tanpa patch ini SEMUA engine SlowDNS langsung mati di APK re-signed:
#    "SlowDNS engine exited before connecting (exit code 1)" di tiap resolver
#    — dialami SEMUA build re-signed sejak rebrand pertama (hanya titik 1
#    yang pernah di-re-pin). Bukti: raw hash ditemukan tepat 1x di kedua ABI
#    + string "/base.apk" ada di libdnstt.so, dan APK ASLI (rebrand/base)
#    dengan config yang sama LANCAR.
#
# Konsekuensi titik 3: isi FILE libdnstt.so berubah -> hash file di g()
# (d4159e14... utk arm64, 2eb6a277... utk armeabi) ikut diperbarui ke hash
# file hasil patch, supaya cek integritas g() tetap lulus seperti APK asli.
# libhev/libxray TIDAK tersentuh — konstanta hash filenya dibiarkan.
#
# Semua patch in-place panjang identik (64 char / 32 byte) — offset
# instruksi adr/adrp di native tidak bergeser.
if [ -z "${SIGNING_CERT_SHA256:-}" ]; then
  echo "   WARNING: SIGNING_CERT_SHA256 tidak diset — cek sertifikat native tetap memakai hash 1FTunnel asli (build lokal unsigned; SlowDNS/ekspor-impor hanya utk verifikasi UI)"
else
  python3 - "$WORK/src" "$SIGNING_CERT_SHA256" <<'PY'
import glob, hashlib, os, re, sys
root, new_hash = sys.argv[1], sys.argv[2].strip().lower()
assert re.fullmatch(r"[0-9a-f]{64}", new_hash), \
    "SIGNING_CERT_SHA256 harus 64 karakter hex lowercase, dapat: %r" % new_hash

OLD_HEX = b"d5d6665868244981a7ce3e9ea543610af83ed3b9c00322f0a7ffed88d327d589"
NEW_HEX = new_hash.encode()
OLD_RAW = bytes.fromhex("d5d6665868244981a7ce3e9ea543610af83ed3b9c00322f0a7ffed88d327d589")
NEW_RAW = bytes.fromhex(new_hash)
# konstanta hash FILE libdnstt asli di g() (terverifikasi = SHA-256 file base)
DNSTT_FILE_HASH = {"arm64-v8a": "d4159e146a04cf8a9f1efa06efdcb41b6194effa30b1c8ecfb0e0db62c6c6527",
                   "armeabi-v7a": "2eb6a2774566268a2dc1eaabb5b5dac3b8c69e58cee6f545384838f56559e490"}

# --- 1) hex ASCII: liboneftunnel-security.so + x3/k.smali ---
targets_hex = sorted(glob.glob(os.path.join(root, "lib", "*", "liboneftunnel-security.so"))) \
        + [os.path.join(root, "smali", "x3", "k.smali")]
assert targets_hex, "target patch hash sertifikat tidak ditemukan"
for p in targets_hex:
    data = open(p, "rb").read()
    n = data.count(OLD_HEX)
    assert n == 1, f"{os.path.relpath(p, root)}: konstanta hash hex ditemukan {n}x (harus tepat 1x)"
    open(p, "wb").write(data.replace(OLD_HEX, NEW_HEX))
    print(f"   {os.path.relpath(p, root)}: hash sertifikat (hex) -> {new_hash}")

# --- 2)+3) raw 32 byte di libdnstt.so + konstanta file-hash g() menyesuaikan ---
ks_path = os.path.join(root, "smali", "x3", "k.smali")
ks = open(ks_path, "rb").read()
for abi, const_old in DNSTT_FILE_HASH.items():
    lib = os.path.join(root, "lib", abi, "libdnstt.so")
    assert os.path.exists(lib), f"lib/{abi}/libdnstt.so tidak ada — engine SlowDNS wajib ada"
    data = open(lib, "rb").read()
    # pra-cek: file base memang cocok dengan konstanta g() (base APK berganti = abort)
    pre = hashlib.sha256(data).hexdigest()
    assert pre == const_old, \
        f"lib/{abi}/libdnstt.so: hash file {pre} != konstanta g() {const_old} — base APK berubah?"
    n = data.count(OLD_RAW)
    assert n == 1, f"lib/{abi}/libdnstt.so: hash mentah ditemukan {n}x (harus tepat 1x)"
    patched = data.replace(OLD_RAW, NEW_RAW)
    open(lib, "wb").write(patched)
    new_file_hash = hashlib.sha256(patched).hexdigest()
    m = ks.count(const_old.encode())
    assert m == 1, f"x3/k.smali: konstanta file-hash {abi} ditemukan {m}x (harus tepat 1x)"
    ks = ks.replace(const_old.encode(), new_file_hash.encode())
    print(f"   lib/{abi}/libdnstt.so: hash sertifikat (32 byte mentah) -> {new_hash}; "
          f"g() file-hash -> {new_file_hash}")
open(ks_path, "wb").write(ks)

# --- verifikasi akhir: hash lama HABIS di semua bentuk ---
for p in sorted(glob.glob(os.path.join(root, "lib", "*", "*.so"))):
    d = open(p, "rb").read()
    assert OLD_HEX not in d, f"{p}: masih ada hash hex lama"
    assert OLD_RAW not in d, f"{p}: masih ada hash mentah lama"
print("   verifikasi: 0 sisa hash sertifikat lama (hex + mentah) di semua native lib")
PY
fi

echo "==> pasang fitur CONFIG GRATIS (tab nav + asset + manifest + dispatch)"
# OFFLINE-FIRST: daftar config di-BUNDEL ke assets APK saat build
# (configs/configs.json -> assets/configs_jetunnel.json), jadi daftar
# langsung tampil tanpa internet; layar otomatis menyegarkan dari worker
# saat online dan tombol "Perbarui" tersedia manual.
#   1) bundel daftar config bawaan ke assets APK
mkdir -p "$WORK/src/assets"
cp "$ROOT/configs/configs.json" "$WORK/src/assets/configs_jetunnel.json"
echo "   assets/configs_jetunnel.json: $(wc -c < "$WORK/src/assets/configs_jetunnel.json") bytes (bawaan offline)"

#   1c) ikon-ikon tema halaman Config Gratis (hasil
#       scripts/gen_autoconfig_assets.py / _assets2.py):
#       perisai header, garis diagonal, ikon segarkan, orang, petir, badge
#       logo, bar-chart, kalender, perisai centang, pesawat footer — dibaca
#       AutoConfigActivity via getIdentifier (aman kalau tidak ada).
#       autoconfig_logo.png = LOGO JETUNNEL BARU (hasil
#       scripts/gen_jetunnel_logo.py, rebrand 2027-01-02).
#       + autoconfig_wa / autoconfig_lockwarn / autoconfig_spark —
#         ikon banner "Config ini berisi Password".
for png in autoconfig_shield autoconfig_stripes autoconfig_refresh \
           autoconfig_person autoconfig_bolt autoconfig_logo \
           autoconfig_bars autoconfig_calendar autoconfig_shieldcheck autoconfig_plane \
           autoconfig_wa autoconfig_lockwarn autoconfig_spark; do
  test -f "$ROOT/rebrand/icons/$png.png" \
    || { echo "ERROR: rebrand/icons/$png.png tidak ada (jalankan scripts/gen_autoconfig_assets.py / _assets2.py)" >&2; exit 1; }
  cp "$ROOT/rebrand/icons/$png.png" "$WORK/src/res/drawable-nodpi/$png.png"
done
echo "   ikon halaman Config Gratis: 13 PNG terpasang (logo = JETunnel baru)"

#   1d) aset tombol Donasi (FAB emas + dialog QRIS — fitur Config Gratis)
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
  echo "  (di CI langkah 'Compile Config Gratis' mengerjakan ini otomatis)" >&2
  exit 1
fi
AUTOCONFIG_DEX="$(realpath "$AUTOCONFIG_DEX")"
# sanity: dex harus berasal dari source TERBARU (package com.oneftunnel,
# offline-first configs_jetunnel.json, URL worker, normalisasi link lama,
# fitur baru Impor/Cadangkan/Pulihkan, TANPA branding 1FTunnel/APTunnel)
if ! grep -aq "com/oneftunnel/auto/AutoConfigActivity" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat com/oneftunnel/auto/AutoConfigActivity (stale/versi lama?)" >&2
  exit 1
fi
if ! grep -aq "configs_jetunnel.json" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX dex lama/stale — tidak berisi kode offline-first." >&2
  exit 1
fi
for FEAT in "Impor Link" "Impor File" "Impor QR" "Cadangkan" "Pulihkan" \
           "Salin Link" "my_configs.json"; do
  if ! grep -aq "$FEAT" "$AUTOCONFIG_DEX"; then
    echo "ERROR: $AUTOCONFIG_DEX tidak memuat fitur baru '$FEAT' (source lama?)" >&2
    exit 1
  fi
done
if ! grep -aq "com/google/zxing/qrcode/QRCodeReader" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat ZXing — fitur QR tidak akan jalan (compile ulang)" >&2
  exit 1
fi
if ! grep -aq "tunnelvpn.jsiwjsushehsuwhabwhsus.workers.dev/config" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX tidak memuat URL Worker admin (source salah?)" >&2
  exit 1
fi
for LEGACY in "1ftunnel://" "aptunnel://" "ftunnel://"; do
  if ! grep -aq "$LEGACY" "$AUTOCONFIG_DEX"; then
    echo "ERROR: $AUTOCONFIG_DEX tidak memuat normalisasi link lama $LEGACY — config lama tidak akan bisa dibuka." >&2
    exit 1
  fi
done
if grep -aq "1FTunnel" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat string '1FTunnel' — branding harus JETunnel (rebrand 2027-01-02)." >&2
  exit 1
fi
if grep -aq "APTunnel" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat string 'APTunnel' — branding harus JETunnel." >&2
  exit 1
fi
if grep -aq "com/aptunnel" "$AUTOCONFIG_DEX"; then
  echo "ERROR: $AUTOCONFIG_DEX masih memuat package com/aptunnel lama — compile ulang dari source com/oneftunnel." >&2
  exit 1
fi
echo "   dex Config Gratis: source terbaru + fitur Impor/Cadangkan/Pulihkan + ZXing, branding JETunnel"

#   3) daftarkan aktivitas di AndroidManifest
python3 - "$WORK/src/AndroidManifest.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "AutoConfigActivity" in c:
    print("   manifest: aktivitas sudah terdaftar, skip")
else:
    act = ('    <activity android:exported="false" '
           'android:name="com.oneftunnel.auto.AutoConfigActivity" />\n')
    assert c.count("</application>") == 1, "</application> tidak unik di manifest"
    c = c.replace("</application>", act + "</application>")
    open(p, "w", encoding="utf-8").write(c)
    print("   manifest: com.oneftunnel.auto.AutoConfigActivity terdaftar (exported=false)")
PY

#   3b) UPDATE APLIKASI DI DALAM APLIKASI:
#       - permission REQUEST_INSTALL_PACKAGES (dialog Pasang APK, Android 8+)
#       - UpdateFileProvider (provider mini, HANYA API framework — androidx
#         FileProvider DIHAPUS R8 di APK dasar) utk membagikan file APK hasil
#         unduhan ke installer (authority com.oneftunnel.app.apupdate
#         = getPackageName()+".apupdate")
#       - permission POST_NOTIFICATIONS (izin runtime notif, Android 13+)
python3 - "$WORK/src/AndroidManifest.xml" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
changed = False
if "REQUEST_INSTALL_PACKAGES" in c:
    print("   manifest: REQUEST_INSTALL_PACKAGES sudah ada, skip")
else:
    perm = ('    <uses-permission '
            'android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>\n')
    assert c.count("<application") == 1, "<application> tidak unik di manifest"
    c = c.replace("<application", perm + "<application", 1)
    changed = True
    print("   manifest: permission REQUEST_INSTALL_PACKAGES terpasang")
if "POST_NOTIFICATIONS" in c:
    print("   manifest: POST_NOTIFICATIONS sudah ada, skip")
else:
    perm2 = ('    <uses-permission '
             'android:name="android.permission.POST_NOTIFICATIONS"/>\n')
    assert c.count("<application") == 1, "<application> tidak unik di manifest"
    c = c.replace("<application", perm2 + "<application", 1)
    changed = True
    print("   manifest: permission POST_NOTIFICATIONS terpasang")
if "UpdateFileProvider" in c:
    print("   manifest: UpdateFileProvider sudah ada, skip")
else:
    prov = ('        <provider android:authorities="com.oneftunnel.app.apupdate" '
            'android:exported="false" android:grantUriPermissions="true" '
            'android:name="com.oneftunnel.update.UpdateFileProvider" />\n')
    assert c.count("</application>") == 1, "</application> tidak unik di manifest"
    c = c.replace("</application>", prov + "</application>", 1)
    changed = True
    print("   manifest: provider UpdateFileProvider (apupdate) terpasang")
if changed:
    open(p, "w", encoding="utf-8").write(c)
PY

#   3c) hook MainActivity.onCreate -> AppUpdater.onAppStart (cek versi baru
#       saat aplikasi dibuka; dialog "Update Aplikasi" kalau ada versi lebih baru)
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
           "Lcom/oneftunnel/update/AppUpdater;->onAppStart(Landroid/app/Activity;)V\n")
    c = c.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   MainActivity: AppUpdater.onAppStart dipasang di onCreate")
PY
# verifikasi fitur update aplikasi
grep -q "REQUEST_INSTALL_PACKAGES" "$WORK/src/AndroidManifest.xml" \
  || { echo "ERROR: permission REQUEST_INSTALL_PACKAGES tidak ada di manifest" >&2; exit 1; }
grep -q "com.oneftunnel.update.UpdateFileProvider" "$WORK/src/AndroidManifest.xml" \
  || { echo "ERROR: provider UpdateFileProvider tidak ada di manifest" >&2; exit 1; }
grep -q "com.oneftunnel.app.apupdate" "$WORK/src/AndroidManifest.xml" \
  || { echo "ERROR: authority apupdate tidak ada di manifest" >&2; exit 1; }
grep -q "AppUpdater;->onAppStart" "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" \
  || { echo "ERROR: hook AppUpdater.onAppStart tidak ada di MainActivity.smali" >&2; exit 1; }
echo "   fitur update aplikasi: terpasang (permission + provider APK + hook onCreate)"

#   4) metode pembuka aktivitas di MainActivity (dipanggil dispatch nav)
python3 - "$WORK/src/smali/com/oneftunnel/app/MainActivity.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
if "onOpenAutoConfig" in c:
    print("   MainActivity: metode pembuka sudah ada, skip")
else:
    # kirim mode night EFEKTIF aplikasi ke AutoConfigActivity.
    # Halaman itu Activity BIASA (bukan AppCompatActivity) — uiMode resource-nya
    # mengikuti SISTEM, jadi pilihan tema di aplikasi tidak mengubahnya.
    # Sumber mode: h/r.h = AppCompat sDefaultNightMode. 2 = gelap ->
    # extra jetunnel_night=true.
    meth = ("\n.method public onOpenAutoConfig(Landroid/view/View;)V\n"
            "    .locals 4\n\n"
            "    new-instance v0, Landroid/content/Intent;\n\n"
            "    const-class v1, Lcom/oneftunnel/auto/AutoConfigActivity;\n\n"
            "    invoke-direct {v0, p0, v1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V\n\n"
            "    sget v2, Lh/r;->h:I\n\n"
            "    const/4 v3, 0x2\n\n"
            "    if-ne v2, v3, :cond_terang\n\n"
            "    const/4 v3, 0x1\n\n"
            "    goto :goto_put\n\n"
            "    :cond_terang\n"
            "    const/4 v3, 0x0\n\n"
            "    :goto_put\n"
            "    const-string v2, \"jetunnel_night\"\n\n"
            "    invoke-virtual {v0, v2, v3}, Landroid/content/Intent;->putExtra(Ljava/lang/String;Z)Landroid/content/Intent;\n\n"
            "    invoke-virtual {p0, v0}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V\n\n"
            "    return-void\n"
            ".end method\n")
    if not c.endswith("\n"):
        c += "\n"
    open(p, "w", encoding="utf-8").write(c + meth)
    print("   MainActivity: metode onOpenAutoConfig ditambahkan")
PY

#   5) NAV BAWAH 3 TOMBOL: Beranda | Config | Config Gratis
#       - menu bottom_nav mendapat item ke-3 TANPA android:id (getItemId()
#         = 0, unik vs nav_home/nav_config) + judul literal 'Config Gratis'
#         + ikon vector petir baru ic_nav_free (fillColor @color/teal,
#         senada ikon ic_home/ic_key bawaan app asli);
#       - klik di-dispatch lewat patch smali androidx/lifecycle/c0.smali
#         (satu-satunya lokasi getItemId() nav_home/nav_config dibandingkan):
#         id==0 -> MainActivity.onOpenAutoConfig, listener balik false supaya
#         tab sebelumnya tetap terpilih saat balik dari layar Config Gratis.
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
    <path android:fillColor="@color/teal" android:pathData="M11,21h-1l1,-7L7.5,14c-0.58,0 -0.57,-0.32 -0.38,-0.66 0.19,-0.34 0.05,-0.08 0.07,-0.12C8.48,10.94 10.42,7.54 13,3h1l-1,7h3.5c0.49,0 0.56,0.33 0.47,0.51l-0.07,0.15C12,17.5 11,21 11,21z" />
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

#   6) verifikasi injeksi Config Gratis — build gagal kalau ada yang lepas
grep -q "onOpenAutoConfig" smali/com/oneftunnel/app/MainActivity.smali \
  || { echo "ERROR: metode onOpenAutoConfig tidak ada di MainActivity.smali" >&2; exit 1; }
grep -q "AutoConfigActivity" AndroidManifest.xml \
  || { echo "ERROR: AutoConfigActivity tidak terdaftar di manifest" >&2; exit 1; }
NITEMS=$(grep -c "<item" res/menu/bottom_nav.xml || true)
if [ "$NITEMS" != "3" ]; then
  echo "ERROR: menu nav bawah harus 3 item (dapat: $NITEMS)" >&2
  exit 1
fi
grep -q "ic_nav_free" res/menu/bottom_nav.xml \
  || { echo "ERROR: item 'Config Gratis' (ic_nav_free) tidak ada di bottom_nav.xml" >&2; exit 1; }
grep -q '@color/teal' res/drawable/ic_nav_free.xml \
  || { echo "ERROR: ic_nav_free harus memakai @color/teal (senada ikon bawaan)" >&2; exit 1; }
grep -q "onOpenAutoConfig" smali/androidx/lifecycle/c0.smali \
  || { echo "ERROR: patch klik nav Config Gratis tidak ada di c0.smali" >&2; exit 1; }
python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); assert isinstance(d.get("configs"), list); print("   assets/configs_jetunnel.json valid: %d config bawaan" % len(d["configs"]))' "$WORK/src/assets/configs_jetunnel.json"
for png in autoconfig_shield autoconfig_stripes autoconfig_refresh \
           autoconfig_person autoconfig_bolt autoconfig_logo \
           autoconfig_bars autoconfig_calendar autoconfig_shieldcheck autoconfig_plane \
           autoconfig_wa autoconfig_lockwarn autoconfig_spark \
           donasi_heart donasi_qris; do
  test -f "$WORK/src/res/drawable-nodpi/$png.png" \
    || { echo "ERROR: $png.png tidak masuk ke res/drawable-nodpi APK" >&2; exit 1; }
done
echo "   fitur Config Gratis: terpasang (asset offline + ikon + tab nav + dispatch + Donasi)"

#   7) GANTI LINK (permintaan pemilik 2027-01-02, diperluas rebrand
#      JETunnel): SEMUA link t.me/OneFTunnel (Beranda f4/a + halaman
#      Tentang a4/a & a4/b) sudah diganti ke channel WhatsApp di tahap
#      REBRAND (sed global). Di sini tinggal link drawer:
#      - Menu drawer "Beli akun VPN premium" (nav_premium_store 0x7f09019f,
#        handler b2/v.smali): https://www.1forcrkuota.com ->
#        https://wa.me/6285888801241 (chat WA admin, senada banner).
python3 - "$WORK/src/smali/b2/v.smali" <<'PY'
import sys
p = sys.argv[1]
c = open(p, encoding="utf-8").read()
NEW = "https://wa.me/6285888801241"
if NEW in c:
    print("   b2/v: link Beli Premium -> wa.me sudah ada, skip")
else:
    old = 'const-string v1, "https://www.1forcrkuota.com"'
    assert c.count(old) == 1, "const-string 1forcrkuota di b2/v.smali tidak unik (smali berubah?)"
    c = c.replace(old, 'const-string v1, "%s"' % NEW, 1)
    open(p, "w", encoding="utf-8").write(c)
    print("   b2/v: drawer Beli akun VPN premium -> chat WA admin")
PY
grep -q "whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d" "$WORK/src/smali/f4/a.smali" \
  || { echo "ERROR: link channel WA tidak ada di f4/a.smali" >&2; exit 1; }
grep -q "whatsapp.com/channel/0029Vb96X3y3gvWdvI5MmU3d" "$WORK/src/smali/a4/b.smali" \
  || { echo "ERROR: link channel WA tidak ada di a4/b.smali (Tentang)" >&2; exit 1; }
grep -q "wa.me/6285888801241" "$WORK/src/smali/b2/v.smali" \
  || { echo "ERROR: link wa.me tidak ada di b2/v.smali" >&2; exit 1; }
if grep -rq "t.me/OneFTunnel" "$WORK/src/smali" 2>/dev/null; then
  echo "ERROR: masih ada link t.me/OneFTunnel di smali:" >&2
  grep -rl "t.me/OneFTunnel" "$WORK/src/smali" | head -3 >&2
  exit 1
fi
if grep -rq "1forcrkuota" "$WORK/src/smali" 2>/dev/null; then
  echo "ERROR: masih ada jejak 1forcrkuota di smali:" >&2
  grep -rl "1forcrkuota" "$WORK/src/smali" | head -3 >&2
  exit 1
fi
echo "   link diganti: semua t.me/OneFTunnel -> channel WA, Beli Premium -> wa.me admin"

echo "==> verifikasi REBRAND JETUNNEL: 0 jejak 1ftunnel/aptunnel di APK dasar"
# APK dasar (manifest/res/smali utama) harus BERSIH dari branding lama
# (case-insensitive '1ftunnel' & 'aptunnel' — kelas OneFTunnelApplication,
# package com.oneftunnel dan style internal Widget.OneFTunnel.* TIDAK
# termasuk: 'oneftunnel' bukan '1ftunnel'). Satu-satunya yang boleh ada:
# MAGIC file ekspor '1FTNL' (format biner, bukan branding) dan string
# normalisasi di dalam classes3.dex (disisipkan SETELAH tahap ini).
# DUA konstanta legacy disengaja ada (fallback pembaca impor, blok b2):
# "1ftunnel-config-backup" + "1ftunnel-load-balance" — di-whitelist.
LEAKS=$(grep -ri "1ftunnel" AndroidManifest.xml res smali* 2>/dev/null \
  | grep -v 'const-string v[0-9]*, "1ftunnel-config-backup"' \
  | grep -v 'const-string v[0-9]*, "1ftunnel-load-balance"' || true)
if [ -n "$LEAKS" ]; then
  echo "ERROR: masih ada jejak '1ftunnel' (case-insensitive):" >&2
  echo "$LEAKS" | head -5 >&2
  exit 1
fi
if grep -rqi "aptunnel" AndroidManifest.xml res smali* 2>/dev/null; then
  echo "ERROR: masih ada jejak 'aptunnel' (case-insensitive):" >&2
  grep -rli "aptunnel" AndroidManifest.xml res smali* 2>/dev/null | head -5 >&2
  exit 1
fi
if grep -rq "OneFTunnel\|Oneftnl" res/values*/strings.xml 2>/dev/null; then
  echo "ERROR: masih ada handle Telegram lama di strings:" >&2
  grep -rl "OneFTunnel\|Oneftnl" res/values*/strings.xml | head -3 >&2
  exit 1
fi
if grep -rq "Telegram" res/values*/strings.xml 2>/dev/null; then
  echo "ERROR: masih ada teks 'Telegram' di strings (harus WhatsApp):" >&2
  grep -rl "Telegram" res/values*/strings.xml | head -3 >&2
  exit 1
fi
if grep -rq "1FORCR" res smali* 2>/dev/null; then
  echo "ERROR: masih ada kredit 1FORCR:" >&2
  grep -rl "1FORCR" res smali* 2>/dev/null | head -3 >&2
  exit 1
fi
python3 - res/values/strings.xml <<'PY'
import sys
c = open(sys.argv[1], encoding="utf-8").read()
assert '<string name="app_name">JETunnel</string>' in c, \
    "app_name harus 'JETunnel' (rebrand)"
print("   app_name: JETunnel")
PY
grep -q 'android:scheme="jetunnel"' AndroidManifest.xml \
  || { echo "ERROR: scheme intent-filter harus jetunnel" >&2; exit 1; }
test -f res/drawable-nodpi/logo_jetunnel.png \
  || { echo "ERROR: logo_jetunnel.png tidak ada" >&2; exit 1; }
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  test -f "res/drawable-$d/ic_stat_jetunnel.png" \
    || { echo "ERROR: res/drawable-$d/ic_stat_jetunnel.png tidak ada" >&2; exit 1; }
done
grep -q 'Theme.JETunnel' AndroidManifest.xml \
  || { echo "ERROR: manifest harus memakai Theme.JETunnel" >&2; exit 1; }
# 0 singkatan '1ftn' lowercase di mana pun (cek case-SENSITIF supaya
# magic file ekspor '1FTNL' UPPERCASE — format biner, sengaja dipertahankan
# agar file lama tetap terbaca — tidak ikut ter flagged). Ini menangkap
# SEMUA varian ekstensi (.1ftnl, .1ftnb, dsb) sekaligus.
LEAKS2=$(grep -r "1ftn" res smali* AndroidManifest.xml 2>/dev/null \
  | grep -v 'const-string v[0-9]*, "1ftunnel-config-backup"' \
  | grep -v 'const-string v[0-9]*, "1ftunnel-load-balance"' || true)
if [ -n "$LEAKS2" ]; then
  echo "ERROR: masih ada singkatan '1ftn' (ekstensi harus .jenl/.jenb):" >&2
  echo "$LEAKS2" | head -3 >&2
  exit 1
fi
# cek positif: patch fallback legacy WAJIB diterapkan di kedua pembaca
grep -q 'const-string v[0-9]*, "1ftunnel-config-backup"' smali/p3/w.smali \
  || { echo "ERROR: fallback '1ftunnel-config-backup' tidak ada di p3/w.smali (blok b2 lepas?)" >&2; exit 1; }
grep -q 'const-string v[0-9]*, "1ftunnel-load-balance"' "smali/com/oneftunnel/app/core/b.smali" \
  || { echo "ERROR: fallback '1ftunnel-load-balance' tidak ada di b.smali (blok b2 lepas?)" >&2; exit 1; }
grep -q ':cond_je_bak' smali/p3/w.smali \
  || { echo "ERROR: label fallback backup tidak ada di p3/w.smali" >&2; exit 1; }
grep -q ':cond_je_lb' "smali/com/oneftunnel/app/core/b.smali" \
  || { echo "ERROR: label fallback load-balance tidak ada di b.smali" >&2; exit 1; }
echo "   kompatibilitas impor lama: pembaca menerima 1ftunnel-config-backup + 1ftunnel-load-balance"
echo "   rebrand bersih: 0 '1ftunnel'/'aptunnel'/handle lama di manifest/res/smali; logo baru terpasang"

echo "==> set versionCode + versionName (JETunnel: 0.8.0 / 160)"
# CI memberi ONEF_VERSION_CODE=160 + ONEF_VERSION_NAME=0.8.0 (rebrand
# JETunnel + fitur baru Impor/Cadangkan/Pulihkan). 160 > 159 -> pengguna
# build 1FTunnel-era CI terakhir (159) DITAWARI update otomatis oleh
# AppUpdater. Build lokal tanpa env: fallback bump +1 dari apktool.yml.
# String versi yang HARDCODED di smali (log beranda "… 0.7.26 (152)",
# "… 0.7.26", User-Agent "…/0.7.26") juga dipatch mengikuti versi ini.
python3 - "$WORK/src/apktool.yml" "$WORK/src" <<'PY'
import os, re, sys, glob
p, srcdir = sys.argv[1], sys.argv[2]
c = open(p, encoding="utf-8").read()
env = os.environ.get("ONEF_VERSION_CODE", "").strip()
if env:
    assert re.fullmatch(r"\d+", env), "ONEF_VERSION_CODE harus angka: %r" % env
    src = "ONEF_VERSION_CODE (CI: samakan 1FTunnel)"
else:
    m = re.search(r"versionCode:\s*(\d+)", c)
    assert m, "versionCode tidak ditemukan di apktool.yml"
    env = str(int(m.group(1)) + 1)
    src = "bump otomatis (+1, build lokal)"
c2, n = re.subn(r"versionCode:\s*\d+", f"versionCode: {env}", c, count=1)
assert n == 1, "versionCode tidak ditemukan di apktool.yml"
vn = os.environ.get("ONEF_VERSION_NAME", "").strip()
if not vn:
    m = re.search(r"versionName:\s*'?([^'\n]*)'?", c2)
    vn = (m.group(1) if m else "0.7.26").strip() or "0.7.26"
assert re.fullmatch(r"[0-9A-Za-z._-]+", vn), "ONEF_VERSION_NAME aneh: %r" % vn
c2, n2 = re.subn(r"versionName:\s*'?[^'\n]*'?", f"versionName: {vn}", c2, count=1)
assert n2 == 1, "versionName tidak ditemukan di apktool.yml"
# minSdk 21 (Android 5.0) — permintaan pemilik 2027-01-02, dipertahankan.
# Batas aman terendah utk APK ini: native multidex butuh API 21+,
# AndroidX/Material juga berbasis 21. targetSdk TIDAK diubah (36).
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
# (c) Sisa "0.7.26" (judul, User-Agent "1FTunnel/0.7.26", dsb) -> versionName.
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

echo "==> sisipkan classes3.dex (aktivitas Config Gratis) ke APK"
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

echo "==> selesai: $OUT (JETunnel + Config Gratis + Impor/Cadangkan/Pulihkan)"

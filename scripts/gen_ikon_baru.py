#!/usr/bin/env python3
"""Ikon APLIKASI + ikon BAR STATUS dari logo APTunnel baru (permintaan
pemilik 2026-12-30: 'ganti icon aplikasi dengan ini dan untuk status
terhubung yang di bar status juga ganti, jangan AP').

Sumber: gambar logo yang dikirim pemilik (rebrand/icons/logo_baru_source.png,
disalin manual dari chat). Deterministik, tanpa random.

Menghasilkan PNG di rebrand/icons/:
  - logo_aptunnel.png            : 512px (drawable-nodpi, dipakai in-app)
  - logo_aptunnel-{d}.png        : 48/72/96/144/192px (mdpi..xxxhdpi) —
    badge logo dipotong tepat ke pinggiran + sudut TRANSPARAN (launcher
    yang memotong bentuk sendiri), bukan latar hitam kotak
  - ic_stat_aptunnel-{d}.png     : 24/36/48/72/96px — SILUET PUTIH emblem
    (monogram AT + swoosh + gembok, TANPA teks "AP/APTUNNEL") utk ikon
    notifikasi 'Terhubung' di bar status (ikon bar status Android wajib
    putih polos, teks jadi gumpalan di ukuran 24dp)
"""
import os
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ICONS = os.path.join(os.path.dirname(HERE), "rebrand", "icons")
SRC = os.path.join(ICONS, "logo_baru_source.png")

LAUNCHER = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
IC_STAT = {"mdpi": 24, "hdpi": 36, "xhdpi": 48, "xxhdpi": 72, "xxxhdpi": 96}


def load_source():
    im = Image.open(SRC).convert("RGBA")
    px = im.load()
    W, H = im.size
    # bbox badge (pinggiran hijau terang) — piksel yang tidak hampir hitam
    mnx, mny, mxx, mxy = W, H, 0, 0
    for y in range(H):
        for x in range(W):
            r, g, b, a = px[x, y]
            if max(r, g, b) > 60:
                if x < mnx: mnx = x
                if y < mny: mny = y
                if x > mxx: mxx = x
                if y > mxy: mxy = y
    return im.crop((mnx, mny, mxx + 1, mxy + 1))


def rounded_alpha(size, radius_frac):
    """Mask alpha sudut membulat (radius fraksi dari sisi)."""
    S = size * 4  # supersample agar tepi halus
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * radius_frac), fill=255)
    return m.resize((size, size), Image.LANCZOS)


def gen_launcher(badge):
    """Ikon launcher: badge utuh, sudut transparan (radius menyusul lengkung
    pinggiran badge ~19%), semua densitas + versi 512."""
    side = min(badge.size)
    # buat persegi di tengah badge (badge hampir persegi 1156x1144)
    w, h = badge.size
    left = (w - side) // 2
    top = (h - side) // 2
    sq = badge.crop((left, top, left + side, top + side))
    # tambahkan margin kecil supaya garis pinggiran tidak menempel tepi
    pad = int(side * 0.01)
    canvas = Image.new("RGBA", (side + pad * 2, side + pad * 2), (0, 0, 0, 0))
    canvas.paste(sq, (pad, pad))
    side = canvas.size[0]
    r = rounded_alpha(side, 0.19)
    out = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    out.paste(canvas, (0, 0), r)
    out.save(os.path.join(ICONS, "logo_aptunnel.png"))
    big = out.resize((512, 512), Image.LANCZOS)
    big.save(os.path.join(ICONS, "logo_aptunnel.png"))
    for d, s in LAUNCHER.items():
        out.resize((s, s), Image.LANCZOS).save(
            os.path.join(ICONS, "logo_aptunnel-%s.png" % d))


def gen_ic_stat(badge=None):
    """Ikon bar status: glyph PUTIH 'AT + gembok' digambar bersih mengikuti
    monogram logo baru (digambar kode, gaya sama dgn ikon repo lain) — BUKAN
    teks 'AP' yang lama. Ikon bar status Android wajib putih polos;
    siluet artwork asli (globe+swoosh) jadi gumpalan di 24dp, jadi pakai
    monogram polos: segitiga A berlekuk + T bar pendek + padlock kecil.
    Digambar 384px (supersample) lalu diturunkan ke 24/36/48/72/96."""
    S = 384
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    W_ = (255, 255, 255, 255)
    Z_ = (0, 0, 0, 0)

    # --- A: segitiga besar berlekuk (lekuk dalam = lubang, gaya logo) ---
    d.polygon([(140, 56), (24, 340), (256, 340)], fill=W_)
    d.polygon([(140, 206), (108, 340), (172, 340)], fill=Z_)  # lekuk dalam

    # --- T: bar atas + stem pendek (di logo stem berhenti sebelum gembok) ---
    d.rectangle([140, 56, 364, 116], fill=W_)
    d.rectangle([252, 116, 308, 204], fill=W_)

    # --- gembok kecil kanan-bawah (badan + benteng kunci) ---
    d.rounded_rectangle([248, 260, 356, 340], radius=18, fill=W_)
    d.arc([272, 216, 332, 282], start=180, end=360, fill=W_, width=17)
    # lubang kunci transparan (terlihat di ukuran besar, menyatu di kecil)
    d.ellipse([286, 282, 318, 314], fill=Z_)
    d.rectangle([294, 296, 310, 332], fill=Z_)

    for dens, s in IC_STAT.items():
        im.resize((s, s), Image.LANCZOS).save(
            os.path.join(ICONS, "ic_stat_aptunnel-%s.png" % dens))


def preview():
    """Strip pratinjau ke /tmp untuk dicek visual (tak di-commit)."""
    row1 = [Image.open(os.path.join(ICONS, "logo_aptunnel-xxhdpi.png")),
            Image.open(os.path.join(ICONS, "logo_aptunnel.png")).resize((144, 144), Image.LANCZOS)]
    row2 = [Image.open(os.path.join(ICONS, "ic_stat_aptunnel-%s.png" % d)) for d in IC_STAT]
    W = 160 + sum(i.width + 12 for i in row2)
    strip = Image.new("RGB", (W, 180), (16, 22, 18))
    x = 12
    for i in row1:
        strip.paste(i, (x, 12), i)
        x += i.width + 12
    x = 12
    y = 160 - max(i.height for i in row2) - 8
    for i in row2:
        strip.paste(i, (x, y), i)
        x += i.width + 12
    strip.save("/tmp/render/ikon_baru_preview.png")


if __name__ == "__main__":
    badge = load_source()
    print("badge:", badge.size)
    gen_launcher(badge)
    gen_ic_stat(badge)
    preview()
    print("OK -> rebrand/icons/ (logo_aptunnel* + ic_stat_aptunnel*)")

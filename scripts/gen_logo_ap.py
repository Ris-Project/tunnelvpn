#!/usr/bin/env python3
# Generator ikon/logo APTunnel dari logo AP biru baru (permintaan pemilik
# 2027-01-01 'ganti semuah logo dengan seperti ini'): sumber
# rebrand/icons/logo_ap_source.png (logo biru "AP" dengan swirl).
#
# Hasil (ditulis ke rebrand/icons/):
#   logo_aptunnel.png            512x512   — dipakai rebrand.sh utk
#                                          drawable-nodpi (launcher + hero)
#   logo_aptunnel-{d}.png        48..192   — launcher per densitas
#                                          (mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi)
#   autoconfig_logo.png          170x170   — logo halaman Config Gratis
#   ic_stat_aptunnel-{d}.png     24..96    — ikon notifikasi putih (glyph AP)
#
# Langkah:
#  1) piksel nyaris hitam murni (latar di luar bentuk) -> transparan
#  2) mask rounded-square (radius 22%) -> sudut ikon rapi
#  3) glyph notifikasi: piksel terang (huruf AP + swirl putih) -> putih
#
# Jalankan dari root repo:  python3 scripts/gen_logo_ap.py
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SRC = os.path.join(ROOT, "rebrand", "icons", "logo_ap_source.png")
OUT = os.path.join(ROOT, "rebrand", "icons")

LAUNCHER = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
NOTIF = {"mdpi": 24, "hdpi": 36, "xhdpi": 48, "xxhdpi": 72, "xxxhdpi": 96}


def load_base(size):
    """RGBA: latar hitam -> transparan + mask rounded-square radius 22%."""
    im = Image.open(SRC).convert("RGB")
    side = min(im.size)
    left = (im.width - side) // 2
    top = (im.height - side) // 2
    im = im.crop((left, top, left + side, top + side))
    # buang latar nyaris hitam murni di luar bentuk (logo sendiri memakai
    # biru tua (0,32,210) dsb. yang jauh dari hitam murni)
    px = im.load()
    alpha = Image.new("L", im.size, 0)
    ap = alpha.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b = px[x, y]
            if max(r, g, b) <= 14:
                ap[x, y] = 0
            else:
                ap[x, y] = 255
    # rounded-square mask (radius 22% dari sisi) — supersedes tepi kasar
    mask = Image.new("L", (side * 4, side * 4), 0)
    d = ImageDraw.Draw(mask)
    rad = int(side * 4 * 0.22)
    d.rounded_rectangle((0, 0, side * 4 - 1, side * 4 - 1), radius=rad, fill=255)
    mask = mask.resize((side, side), Image.LANCZOS)
    alpha = Image.composite(alpha, Image.new("L", im.size, 0), mask)
    out = im.convert("RGBA")
    out.putalpha(alpha)
    return out


def save(im, name):
    p = os.path.join(OUT, name)
    im.save(p, "PNG")
    print("  %s (%dx%d)" % (name, im.width, im.height))


def main():
    if not os.path.exists(SRC):
        sys.exit("ERROR: %s tidak ada" % SRC)
    base = load_base(0)

    big = base.resize((512, 512), Image.LANCZOS)
    save(big, "logo_aptunnel.png")
    for d, s in LAUNCHER.items():
        save(base.resize((s, s), Image.LANCZOS), "logo_aptunnel-%s.png" % d)
    save(base.resize((170, 170), Image.LANCZOS), "autoconfig_logo.png")

    # glyph notifikasi putih: hanya piksel TERANG (huruf AP putih + swirl
    # putih); badan biru dibuang supaya jelas sebagai ikon status bar
    g = Image.open(SRC).convert("RGB")
    side = min(g.size)
    g = g.crop(((g.width - side) // 2, (g.height - side) // 2,
                (g.width + side) // 2, (g.height + side) // 2))
    grey = g.convert("L")
    # threshold lembut: lum >= 150 penuh, < 120 transparan
    lut = []
    for v in range(256):
        if v >= 150:
            lut.append(255)
        elif v <= 120:
            lut.append(0)
        else:
            lut.append(int((v - 120) * 255 / 30))
    ga = grey.point(lut)
    ga = ga.filter(ImageFilter.MaxFilter(3))  # tebalkan sedikit utk 24px
    glyph = Image.new("RGBA", g.size, (255, 255, 255, 0))
    white = Image.new("RGBA", g.size, (255, 255, 255, 255))
    glyph = Image.composite(white, glyph, ga)
    glyph.putalpha(ga)
    for d, s in NOTIF.items():
        save(glyph.resize((s, s), Image.LANCZOS), "ic_stat_aptunnel-%s.png" % d)
    print("selesai ->", OUT)


if __name__ == "__main__":
    main()

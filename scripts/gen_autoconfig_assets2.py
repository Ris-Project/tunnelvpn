#!/usr/bin/env python3
"""Ikon tambahan layar 'Config Otomatis' (banner 'Config ini berisi Password').

Menghasilkan PNG di rebrand/icons/ (deterministik, tanpa random):
  - autoconfig_wa.png       : glyph WhatsApp putih (bubble + handset) utk tombol Join Channel
  - autoconfig_lockwarn.png : gembok emas di atas bar strip kuning-hitam (hazard)
  - autoconfig_spark.png    : dua garis kuning '//' di atas tombol Join Channel
"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "rebrand", "icons")
os.makedirs(OUT, exist_ok=True)

WHITE = (255, 255, 255, 255)
GOLD = (255, 211, 77, 255)
GOLD_DK = (232, 185, 59, 255)
DARK = (74, 50, 0, 255)
YELLOW = (255, 225, 77, 255)
BLACK = (10, 10, 10, 255)


def cap(d, xy, r, color):
    """Lingkaran kecil utk ujung garis (round cap)."""
    x, y = xy
    d.ellipse([x - r, y - r, x + r, y + r], fill=color)


def gen_wa():
    """Glyph WhatsApp putih: bubble bulat + ekor kiri-bawah + handset di dalam."""
    S = 72
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # bubble: outline bulat
    d.ellipse([4, 4, 62, 62], outline=WHITE, width=5)
    # ekor bubble ke kiri-bawah
    d.polygon([(15, 47), (9, 66), (32, 55)], fill=WHITE)
    # handset: kurva tebal + 2 ujung bulat (seperti ikon telepon WA)
    cx, cy, rx, ry = 33.0, 33.0, 15.0, 10.5
    bbox = [cx - rx, cy - ry, cx + rx, cy + ry]
    a1, a2 = 300, 130  # derajat (PIL: clockwise, y ke bawah)
    d.arc(bbox, start=min(a1, a2), end=max(a1, a2), fill=WHITE, width=7)
    import math
    def pt(a):
        rad = math.radians(a)
        return (cx + rx * math.cos(rad), cy + ry * math.sin(rad))
    p1, p2 = pt(a1), pt(a2)
    for p in (p1, p2):
        cap(d, p, 5.5, WHITE)
    img.save(os.path.join(OUT, "autoconfig_wa.png"), optimize=True)


def gen_lockwarn():
    """Gembok emas di atas bar hazard kuning-hitam (kiri banner Password)."""
    W, H = 112, 128
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # bar hazard: kuning + garis diagonal hitam
    bar_y = 96
    stripes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(stripes)
    x = -24
    while x < W + 24:
        sd.line([(x, H), (x + 40, bar_y - 4)], fill=BLACK, width=13)
        cap(sd, (x, H), 6.5, BLACK)
        cap(sd, (x + 40, bar_y - 4), 6.5, BLACK)
        x += 26
    d.rectangle([0, bar_y, W, H], fill=GOLD)
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rectangle([0, bar_y, W, H], fill=255)
    img.alpha_composite(Image.composite(stripes, Image.new("RGBA", (W, H), (0, 0, 0, 0)), mask))
    # re-fill bar lalu strip hitam di atasnya
    d2 = ImageDraw.Draw(img)
    d2.rectangle([0, bar_y, W, H], fill=GOLD)
    stripes2 = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd2 = ImageDraw.Draw(stripes2)
    x = -24
    while x < W + 24:
        sd2.line([(x, H), (x + 40, bar_y - 4)], fill=BLACK, width=13)
        cap(sd2, (x, H), 6.5, BLACK)
        cap(sd2, (x + 40, bar_y - 4), 6.5, BLACK)
        x += 26
    black_strip = stripes2.crop((0, bar_y, W, H))
    img.paste(black_strip, (0, bar_y), black_strip)
    # shackel (arc atas)
    d2.arc([32, 10, 80, 58], start=180, end=360, fill=GOLD_DK, width=11)
    # badan gembok
    d2.rounded_rectangle([22, 44, 90, 104], radius=12, fill=GOLD, outline=(138, 90, 0, 255), width=3)
    # lubang kunci
    d2.ellipse([47, 62, 65, 80], fill=DARK)
    d2.rounded_rectangle([52, 72, 60, 92], radius=3, fill=DARK)
    img.save(os.path.join(OUT, "autoconfig_lockwarn.png"), optimize=True)


def gen_spark():
    """Dua garis kuning '//' (aksen di atas tombol Join Channel)."""
    W, H = 46, 30
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for x0, y0, x1, y1 in [(6, 26, 16, 5), (24, 26, 34, 5)]:
        d.line([(x0, y0), (x1, y1)], fill=YELLOW, width=7)
        cap(d, (x0, y0), 3.5, YELLOW)
        cap(d, (x1, y1), 3.5, YELLOW)
    img.save(os.path.join(OUT, "autoconfig_spark.png"), optimize=True)


if __name__ == "__main__":
    gen_wa()
    gen_lockwarn()
    gen_spark()
    for f in ("autoconfig_wa.png", "autoconfig_lockwarn.png", "autoconfig_spark.png"):
        p = os.path.join(OUT, f)
        print(f, os.path.getsize(p), "bytes")

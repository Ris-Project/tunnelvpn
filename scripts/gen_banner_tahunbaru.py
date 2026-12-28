#!/usr/bin/env python3
"""Banner Tahun Baru untuk Beranda (1080x420) -> PNG hijau neon.

Tema menyatu dengan tema hijau neon app (bg #0A1F14, neon #2FE262/#39FF14).
"""
from PIL import Image, ImageDraw, ImageFont

W, H = 1080, 420
img = Image.new("RGB", (W, H), (7, 26, 16))
d = ImageDraw.Draw(img)

# latar gradient gelap->hijau tua
for y in range(H):
    t = y / H
    r = int(7 + 10 * t)
    g = int(26 + 30 * t)
    b = int(16 + 16 * t)
    d.line([(0, y), (W, y)], fill=(r, g, b))

# glow radial sederhana di kiri & kanan
glow = Image.new("L", (W, H), 0)
gd = ImageDraw.Draw(glow)
for cx, cy, rad, a in ((180, 210, 240, 70), (900, 210, 240, 70)):
    for i in range(rad, 0, -6):
        gd.ellipse([cx - i, cy - i, cx + i, cy + i], fill=int(a * (1 - i / rad)))
green = Image.new("RGB", (W, H), (47, 226, 98))
img = Image.composite(Image.blend(img, green, 0.35), img, glow)
d = ImageDraw.Draw(img)

# bingkai neon
d.rounded_rectangle([6, 6, W - 7, H - 7], radius=26,
                    outline=(57, 255, 20), width=5)
d.rounded_rectangle([14, 14, W - 15, H - 15], radius=22,
                    outline=(20, 90, 45), width=3)

FB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
f_big = ImageFont.truetype(FB, 58)
f_mid = ImageFont.truetype(FB, 34)
f_sml = ImageFont.truetype(FB, 26)

def center(y, text, font, fill, glow=(47, 226, 98)):
    bb = d.textbbox((0, 0), text, font=font)
    x = (W - (bb[2] - bb[0])) // 2 - bb[0]
    # glow
    for dx, dy in ((-3, 0), (3, 0), (0, -3), (0, 3)):
        d.text((x + dx, y + dy), text, font=font, fill=glow)
    d.text((x, y), text, font=font, fill=fill)

center(66, "SELAMAT TAHUN BARU 2027!", f_big, (255, 255, 255))
center(158, "Semoga Tahun Baru Membawa Kesehatan,", f_mid, (157, 255, 171))
center(206, "Kesuksesan & Keberkahan untuk Kita Semua", f_mid, (157, 255, 171))
center(286, "* Terbangun bersama langit yang berbintang *", f_sml, (255, 211, 77))
center(340, "APTunnel \u2022 Fast \u2022 Secure \u2022 Reliable", f_sml, (57, 255, 20))

# kembang api dekoratif (titik-titik burst)
import math, random
random.seed(7)
for cx, cy in ((110, 100), (970, 110), (140, 330), (940, 320)):
    col = random.choice([(255, 211, 77), (57, 255, 20), (255, 255, 255)])
    for i in range(18):
        ang = 2 * math.pi * i / 18
        r1 = random.randint(16, 40)
        x, y = cx + r1 * math.cos(ang), cy + r1 * math.sin(ang)
        d.line([(cx, cy), (x, y)], fill=col, width=2)
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=col)

img.save("/tmp/banner_tahunbaru.png")
print("banner ok")

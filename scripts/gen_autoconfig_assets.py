#!/usr/bin/env python3
"""Generate tema visual layar 'Config Otomatis' APTunnel (senada foto pemilik).

Menghasilkan PNG di rebrand/icons/:
  - autoconfig_bg.png          : latar cyber neon (garis diagonal biru, glow, bingkai sudut bawah)
  - autoconfig_bars.png        : ikon bar-chart oranye (depan nama config)
  - autoconfig_calendar.png    : ikon kalender biru (baris tanggal)
  - autoconfig_shieldcheck.png : perisai hijau + centang ('Dikirim Admin via Bot')
  - autoconfig_plane.png       : pesawat kertas cyan (footer APTunnel)

Deterministik (tanpa random) supaya hasil build selalu sama.
"""
import os
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "rebrand", "icons")
os.makedirs(OUT, exist_ok=True)


def radial_glow(size, cx, cy, radius, rgb, alpha):
    """RGBA layer with a soft radial glow that FADES TO ZERO at `radius`."""
    w, h = size
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    steps = 30
    for i in range(steps, 0, -1):
        f = i / steps  # 1 -> 0
        a = int(alpha * (1 - f) ** 2)
        r = radius * f
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(rgb[0], rgb[1], rgb[2], a))
    layer = layer.filter(ImageFilter.GaussianBlur(radius / 6))
    return layer


def glow_line(draw_target, pts, width, rgb, alpha, blur_w=None):
    """Draw a glowing polyline: blurred underlay + crisp core."""
    W, H = draw_target.size
    lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    d.line(pts, fill=(rgb[0], rgb[1], rgb[2], alpha), width=width, joint="curve")
    core = lay.copy()
    if blur_w is None:
        blur_w = width * 4
    lay = lay.filter(ImageFilter.GaussianBlur(blur_w))
    draw_target.alpha_composite(lay)
    draw_target.alpha_composite(lay)
    draw_target.alpha_composite(core)


# ---------------------------------------------------------------- background
def gen_bg():
    W, H = 900, 1950
    img = Image.new("RGB", (W, H), (4, 7, 17))
    # gradien vertikal halus
    grad = Image.new("L", (1, H))
    for y in range(H):
        f = y / H
        grad.putpixel((0, y), int(255 * (0.5 + 0.5 * (1 - abs(f - 0.45) * 1.6))))
    grad = grad.resize((W, H))
    base = Image.new("RGB", (W, H), (6, 12, 28))
    img = Image.composite(base, img, grad)

    img = img.convert("RGBA")

    # glow besar: kanan-atas, kiri-atas tipis, bawah-tengah (halus, latar tetap gelap)
    img.alpha_composite(radial_glow((W, H), int(W * 1.02), int(H * 0.08), W * 0.62, (30, 99, 255), 62))
    img.alpha_composite(radial_glow((W, H), int(-W * 0.08), int(H * 0.03), W * 0.5, (18, 60, 150), 42))
    img.alpha_composite(radial_glow((W, H), int(W * 0.5), int(H * 1.00), W * 0.75, (30, 99, 255), 70))
    img.alpha_composite(radial_glow((W, H), int(W * 0.85), int(H * 0.42), W * 0.35, (53, 207, 245), 24))

    # ---- garis diagonal neon di pojok kanan atas (foto pemilik) ----
    lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    stripes = [(-420, -60, 340, 640, 6), (-320, -60, 470, 700, 4), (-540, -60, 220, 560, 3)]
    for x1, y1, x2, y2, w in stripes:
        glow_line(lay, [(x1, y1), (x2, y2)], w, (86, 156, 255), 165)
    img.alpha_composite(lay)

    # garis diagonal panjang samar melintasi kanan
    lay2 = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    glow_line(lay2, [(W * 0.55, -40), (W * 1.15, H * 0.30)], 2, (53, 140, 255), 70)
    glow_line(lay2, [(W * 0.62, -40), (W * 1.22, H * 0.26)], 2, (53, 140, 255), 45)
    img.alpha_composite(lay2)

    # ---- bingkai sudut bawah gaya cyber HUD (foto pemilik) ----
    lay3 = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    y0, y1 = int(H * 0.912), int(H * 0.985)
    # garis horizontal samar
    glow_line(lay3, [(0, y0 - 40), (W, y0 - 40)], 2, (46, 107, 255), 40)
    # bracket kiri & kanan (mirror)
    glow_line(lay3, [(-10, y0), (W * 0.16, y0), (W * 0.30, y1)], 4, (77, 155, 255), 135)
    glow_line(lay3, [(W + 10, y0), (W * 0.84, y0), (W * 0.70, y1)], 4, (77, 155, 255), 135)
    # garis tengah bawah
    glow_line(lay3, [(W * 0.30, y1), (W * 0.70, y1)], 2, (46, 107, 255), 85)
    # tick vertikal kecil
    glow_line(lay3, [(W * 0.30, y1), (W * 0.30, H)], 2, (77, 155, 255), 95)
    glow_line(lay3, [(W * 0.70, y1), (W * 0.70, H)], 2, (77, 155, 255), 95)
    img.alpha_composite(lay3)

    # ---- dot matrix samar (pojok) ----
    dots = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dd = ImageDraw.Draw(dots)
    for gx in range(0, W, 26):
        for gy in range(0, int(H * 0.24), 26):
            dd.ellipse([gx, gy, gx + 3, gy + 3], fill=(90, 140, 255, 20))
    for gx in range(int(W * 0.05), int(W * 0.55), 26):
        for gy in range(int(H * 0.86), int(H * 0.91), 26):
            dd.ellipse([gx, gy, gx + 3, gy + 3], fill=(90, 140, 255, 22))
    img.alpha_composite(dots)

    img.convert("RGB").save(os.path.join(OUT, "autoconfig_bg.png"), optimize=True)
    print("autoconfig_bg.png", img.size)


# ------------------------------------------------------------------- ikon2
def glow_shield(p, body_a, body_b, check=False):
    S = p.size[0]
    # glow di belakang perisai
    gl = Image.new("RGBA", p.size, (0, 0, 0, 0))
    dg = ImageDraw.Draw(gl)
    m = int(S * 0.10)
    dg.polygon([(S * 0.5, m), (S - m, S * 0.24), (S - m, S * 0.62),
                (S * 0.5, S - m), (m, S * 0.62), (m, S * 0.24)],
               fill=body_a + (150,))
    gl = gl.filter(ImageFilter.GaussianBlur(S * 0.10))
    p.alpha_composite(gl)
    # perisai (gradien vertikal)
    mask = Image.new("L", p.size, 0)
    dm = ImageDraw.Draw(mask)
    dm.polygon([(S * 0.5, m), (S - m, S * 0.24), (S - m, S * 0.62),
                (S * 0.5, S - m), (m, S * 0.62), (m, S * 0.24)], fill=255)
    g = Image.new("RGBA", p.size, (0, 0, 0, 0))
    for y in range(S):
        f = y / S
        r = int(body_a[0] + (body_b[0] - body_a[0]) * f)
        gg = int(body_a[1] + (body_b[1] - body_a[1]) * f)
        b = int(body_a[2] + (body_b[2] - body_a[2]) * f)
        ImageDraw.Draw(g).line([(0, y), (S, y)], fill=(r, gg, b, 255))
    p.paste(g, (0, 0), mask)
    d = ImageDraw.Draw(p)
    d.polygon([(S * 0.5, m), (S - m, S * 0.24), (S - m, S * 0.62),
               (S * 0.5, S - m), (m, S * 0.62), (m, S * 0.24)],
              outline=(220, 240, 255, 220), width=max(2, int(S * 0.03)))
    if check:
        d.line([(S * 0.32, S * 0.48), (S * 0.45, S * 0.62), (S * 0.70, S * 0.34)],
               fill=(255, 255, 255, 255), width=max(3, int(S * 0.09)), joint="curve")
    return p


def gen_bars():
    S = 132
    p = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    cols = [(255, 193, 61), (255, 157, 46), (255, 111, 26)]
    xs = [16, 52, 88]
    hs = [46, 72, 98]
    bw = 28
    base = S - 16
    # glow
    gl = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    dgl = ImageDraw.Draw(gl)
    for i in range(3):
        dgl.rounded_rectangle([xs[i], base - hs[i], xs[i] + bw, base], radius=10,
                              fill=cols[i] + (170,))
    p.alpha_composite(gl.filter(ImageFilter.GaussianBlur(9)))
    d = ImageDraw.Draw(p)
    for i in range(3):
        d.rounded_rectangle([xs[i], base - hs[i], xs[i] + bw, base], radius=10,
                            fill=cols[i] + (255,))
        d.rounded_rectangle([xs[i], base - hs[i], xs[i] + bw, base], radius=10,
                            outline=(255, 236, 200, 200), width=2)
    # garis dasar
    d.rounded_rectangle([10, base + 4, S - 10, base + 10], radius=3,
                        fill=(255, 170, 60, 230))
    p.save(os.path.join(OUT, "autoconfig_bars.png"))
    print("autoconfig_bars.png", p.size)


def gen_calendar():
    S = 120
    p = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    # glow
    gl = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(gl).rounded_rectangle([8, 12, S - 8, S - 8], radius=22,
                                         fill=(62, 123, 255, 170))
    p.alpha_composite(gl.filter(ImageFilter.GaussianBlur(8)))
    # badan kalender (gradien biru)
    body = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    db = ImageDraw.Draw(body)
    for y in range(S):
        f = y / S
        db.line([(0, y), (S, y)], fill=(int(62 + 20 * f), int(123 + 30 * f), 255, 255))
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([8, 14, S - 8, S - 8], radius=20, fill=255)
    p.paste(body, (0, 0), mask)
    d = ImageDraw.Draw(p)
    # band atas lebih gelap
    d.rounded_rectangle([8, 14, S - 8, 46], radius=18, fill=(28, 64, 190, 255))
    d.rectangle([8, 34, S - 8, 46], fill=(28, 64, 190, 255))
    # dua ring pengait putih
    d.rounded_rectangle([30, 4, 40, 24], radius=5, fill=(240, 247, 255, 255))
    d.rounded_rectangle([80, 4, 90, 24], radius=5, fill=(240, 247, 255, 255))
    # grid tanggal putih
    for gy in range(3):
        for gx in range(4):
            x0 = 22 + gx * 20
            y0 = 56 + gy * 17
            if gy == 2 and gx > 1:
                continue
            d.rounded_rectangle([x0, y0, x0 + 12, y0 + 9], radius=3,
                                fill=(235, 243, 255, 235))
    p.save(os.path.join(OUT, "autoconfig_calendar.png"))
    print("autoconfig_calendar.png", p.size)


def gen_shieldcheck():
    S = 120
    p = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow_shield(p, (52, 209, 107), (31, 163, 77), check=True)
    p.save(os.path.join(OUT, "autoconfig_shieldcheck.png"))
    print("autoconfig_shieldcheck.png", p.size)


def gen_plane():
    W, H = 240, 150
    p = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    # glow belakang
    gl = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(gl).polygon([(16, 88), (224, 26), (150, 96), (110, 128)],
                               fill=(53, 207, 245, 150))
    p.alpha_composite(gl.filter(ImageFilter.GaussianBlur(14)))
    d = ImageDraw.Draw(p)
    # sayap atas (cyan terang)
    d.polygon([(18, 86), (226, 22), (128, 92)], fill=(120, 226, 255, 255))
    # sayap bawah (biru)
    d.polygon([(18, 86), (128, 92), (104, 132)], fill=(46, 155, 245, 255))
    # lipatan tengah (putih kebiruan)
    d.polygon([(226, 22), (128, 92), (104, 108)], fill=(225, 248, 255, 255))
    # outline tipis
    d.line([(18, 86), (226, 22), (128, 92)], fill=(240, 252, 255, 230), width=3)
    d.line([(18, 86), (104, 132), (128, 92)], fill=(190, 235, 255, 200), width=2)
    p.save(os.path.join(OUT, "autoconfig_plane.png"))
    print("autoconfig_plane.png", p.size)


if __name__ == "__main__":
    gen_bg()
    gen_bars()
    gen_calendar()
    gen_shieldcheck()
    gen_plane()
    print("OK ->", OUT)

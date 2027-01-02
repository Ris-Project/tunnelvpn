#!/usr/bin/env python3
"""Generate aset logo JETunnel (rebrand 2027-01-02).

Output:
  rebrand/icons/logo_jetunnel.png                 ikon launcher + logo app
                                                 (1254x1254, ganti logo_1ftunnel)
  rebrand/icons/ic_stat_jetunnel-{mdpi..xxxhdpi}.png  ikon notifikasi putih
                                                 (24/36/48/72/96, LA — glyph putih)
  rebrand/icons/autoconfig_logo.png               logo halaman Config Gratis
                                                 (512x512 — nama file tetap,
                                                 dibaca via getIdentifier)

Desain: persegi membulat gradien teal->hijau (senada tema asli app), cincin
"terowongan" konsentris, monogram "JE" putih tebal, sapuan jet ke kanan.
Semua digambar (tidak ada aset eksternal) supaya reproducible di CI.
"""
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
OUT = os.path.join(ROOT, "rebrand", "icons")
os.makedirs(OUT, exist_ok=True)

FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
if not os.path.exists(FONT_BOLD):
    # fallback font pertama yang ada
    import glob
    cands = glob.glob("/usr/share/fonts/**/*Bold*.ttf", recursive=True) \
        or glob.glob("/usr/share/fonts/**/*.ttf", recursive=True)
    if not cands:
        print("ERROR: tidak ada font TTF untuk monogram", file=sys.stderr)
        sys.exit(1)
    FONT_BOLD = cands[0]

# palet (tema asli 1FTunnel: teal/hijau)
C_TEAL = (13, 148, 136)    # #0D9488 teal-600
C_GREEN = (34, 197, 94)    # #22C55E green-500
C_TEAL_DK = (4, 47, 46)    # bayangan gelap


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def diagonal_gradient(w, h, c1, c2):
    """Gradien diagonal (kiri-atas -> kanan-bawah)."""
    import numpy as np
    xs = np.linspace(0.0, 1.0, w)[None, :]
    ys = np.linspace(0.0, 1.0, h)[:, None]
    t = np.clip((xs + ys) / 2.0, 0.0, 1.0)
    arr = np.zeros((h, w, 3), dtype=np.uint8)
    for i in range(3):
        arr[..., i] = (c1[i] + (c2[i] - c1[i]) * t).astype(np.uint8)
    return Image.fromarray(arr, "RGB")


def rounded_mask(w, h, radius):
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=radius, fill=255)
    return m


def make_logo(size=1254):
    """Logo utama JETunnel: persegi membulat gradien + cincin + JE + jet."""
    W = H = size
    # --- latar gradien diagonal ---
    base = diagonal_gradient(W, H, C_TEAL, C_GREEN).convert("RGBA")

    # kedalaman: vignette lembut tepi bawah-kanan (gelap teal)
    vg = Image.new("L", (W, H), 0)
    dv = ImageDraw.Draw(vg)
    dv.ellipse([-W * 0.35, -H * 0.35, W * 1.15, H * 1.15], fill=70)
    vg = vg.filter(ImageFilter.GaussianBlur(W * 0.10))
    dark = Image.new("RGBA", (W, H), (3, 44, 40, 255))
    base = Image.composite(dark, base, vg.point(lambda p: p // 3))

    # kilau lembut kiri-atas
    gl = Image.new("L", (W, H), 0)
    dg = ImageDraw.Draw(gl)
    dg.ellipse([-W * 0.25, -H * 0.25, W * 0.55, H * 0.45], fill=46)
    gl = gl.filter(ImageFilter.GaussianBlur(W * 0.08))
    shine = Image.new("RGBA", (W, H), (255, 255, 255, 255))
    base = Image.composite(shine, base, gl.point(lambda p: p // 4))

    d = ImageDraw.Draw(base)
    cx, cy = W * 0.5, H * 0.475

    # --- cincin terowongan (2 konsentris, putih transparan) ---
    for r, wdt, alpha in ((W * 0.335, W * 0.020, 64), (W * 0.415, W * 0.013, 34)):
        ring = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        dr = ImageDraw.Draw(ring)
        dr.ellipse([cx - r, cy - r, cx + r, cy + r],
                   outline=(255, 255, 255, alpha), width=int(wdt))
        base.alpha_composite(ring)

    # --- monogram "JE" putih dengan bayangan lembut ---
    fs = int(H * 0.40)
    font = ImageFont.truetype(FONT_BOLD, fs)
    txt = "JE"
    for _ in range(4):  # fit lebar maks 58%
        bb = d.textbbox((0, 0), txt, font=font)
        if bb[2] - bb[0] <= W * 0.58:
            break
        fs = int(fs * 0.94)
        font = ImageFont.truetype(FONT_BOLD, fs)
    bb = d.textbbox((0, 0), txt, font=font)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    tx, ty = cx - (bb[0] + tw / 2), cy - (bb[1] + th / 2)

    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ds = ImageDraw.Draw(shadow)
    ds.text((tx + W * 0.012, ty + H * 0.014), txt, font=font,
            fill=(3, 39, 36, 110))
    shadow = shadow.filter(ImageFilter.GaussianBlur(W * 0.008))
    base.alpha_composite(shadow)
    d = ImageDraw.Draw(base)
    d.text((tx, ty), txt, font=font, fill=(255, 255, 255, 255))

    # --- sapuan jet: garis melengkung + mata panah ke kanan ---
    sw = int(W * 0.030)  # ketebalan garis
    y0 = H * 0.800
    arrow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    da = ImageDraw.Draw(arrow)
    # kurva sapuan (quadratic bezier manual)
    pts = []
    for i in range(41):
        t = i / 40.0
        x = W * (0.235 + 0.60 * t)
        y = y0 - (H * 0.052) * (t * t)  # naik makin ke kanan
        pts.append((x, y))
    da.line(pts, fill=(255, 255, 255, 255), width=sw, joint="curve")
    # kepala panah di ujung kanan
    ex, ey = pts[-1]
    ah = W * 0.062
    da.polygon([(ex + ah * 0.92, ey - ah * 0.30),
                (ex - ah * 0.28, ey - ah * 0.62),
                (ex - ah * 0.28, ey + ah * 0.02)],
               fill=(255, 255, 255, 255))
    # dua coretan kecepatan di kiri garis
    for k, (sx, sy, ln) in enumerate(((0.150, 0.845, 0.075),
                                      (0.185, 0.760, 0.050))):
        da.line([(W * sx, H * sy), (W * (sx + ln), H * sy)],
                fill=(255, 255, 255, 235 if k == 0 else 190),
                width=int(sw * 0.66))
    base.alpha_composite(arrow)

    # --- masker persegi membulat (radius ~22%) ---
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    out.paste(base, (0, 0), rounded_mask(W, H, int(W * 0.22)))
    return out


def make_stat_glyph(size):
    """Ikon notifikasi (LA): glyph putih 'JE' + panah jet, tanpa latar."""
    W = H = size
    img = Image.new("LA", (W, H), (0, 0))  # hitam penuh-transparan
    # PIL mode LA: L=luminance (putih), A=alpha. Gambar via RGBA lalu konversi.
    rgba = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(rgba)
    fs = int(H * 0.56)
    font = ImageFont.truetype(FONT_BOLD, fs)
    txt = "JE"
    for _ in range(6):
        bb = d.textbbox((0, 0), txt, font=font)
        if bb[2] - bb[0] <= W * 0.80:
            break
        fs = int(fs * 0.92)
        font = ImageFont.truetype(FONT_BOLD, fs)
    bb = d.textbbox((0, 0), txt, font=font)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    cx, cy = W * 0.5, H * 0.42
    d.text((cx - (bb[0] + tw / 2), cy - (bb[1] + th / 2)), txt,
           font=font, fill=(255, 255, 255, 255))
    # panah kecil di bawah monogram
    sw = max(2, int(H * 0.085))
    y0 = H * 0.815
    d.line([(W * 0.18, y0), (W * 0.70, y0)], fill=(255, 255, 255, 255),
           width=sw)
    ah = H * 0.16
    d.polygon([(W * 0.85, y0), (W * 0.66, y0 - ah * 0.55),
               (W * 0.66, y0 + ah * 0.55)], fill=(255, 255, 255, 255))
    # konversi ke LA (luminance=255, alpha dari RGBA)
    la = Image.new("L", (W, H), 0)
    la.putdata([p[3] for p in rgba.getdata()])  # alpha -> luminance putih
    a = rgba.split()[3]
    out = Image.merge("LA", (la, a))
    return out


def main():
    logo = make_logo(1254)
    logo.save(os.path.join(OUT, "logo_jetunnel.png"), optimize=True)
    print("logo_jetunnel.png", logo.size)

    auto = make_logo(512)
    auto.save(os.path.join(OUT, "autoconfig_logo.png"), optimize=True)
    print("autoconfig_logo.png", auto.size)

    for dpi, px in (("mdpi", 24), ("hdpi", 36), ("xhdpi", 48),
                    ("xxhdpi", 72), ("xxxhdpi", 96)):
        g = make_stat_glyph(px)
        g.save(os.path.join(OUT, f"ic_stat_jetunnel-{dpi}.png"), optimize=True)
        print(f"ic_stat_jetunnel-{dpi}.png", g.size, g.mode)


if __name__ == "__main__":
    main()

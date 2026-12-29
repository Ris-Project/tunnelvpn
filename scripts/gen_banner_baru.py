#!/usr/bin/env python3
"""Banner Beranda APTunnel: logo bulat ORBIT lama -> badge logo BARU
(permintaan pemilik 2026-12-30 'banner lama juga ganti' menyusul ganti
ikon aplikasi & bar status).

Sisi kiri banner (badge bulat orbit-A + teks 'APTunnel' di dalamnya)
DITIMPA badge logo baru (globe + monogram AT + gembok + APTUNNEL —
artwork sama dgn ikon launcher) di posisi & ukuran yang sama, plus glow
hijau segar di sekelilingnya supaya sisa glow ring lama tertutup rapi.
Sisi kanan (teks 'APTunnel' + 'Fast • Secure • Reliable' + globe) tetap.

Sumber artwork: rebrand/icons/logo_baru_source.png (dari pemilik).
Output: rebrand/icons/banner_aptunnel.png (ditimpa; versi lama tetap ada
di riwayat git). Deterministik, tanpa random.
"""
import os
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ICONS = os.path.join(os.path.dirname(HERE), "rebrand", "icons")
SRC = os.path.join(ICONS, "logo_baru_source.png")
BANNER = os.path.join(ICONS, "banner_aptunnel.png")

# posisi & ukuran lingkaran lama (diukur dari banner 1225x477)
CX, CY = 250, 232
BADGE = 455          # sisi badge baru (menutup ring lama d=440)
GLOW_R = 262         # radius glow luar (menutup sisa halo ring lama)


def load_badge_square():
    """Badge logo baru persegi (crop tengah, pinggiran badge utuh)."""
    im = Image.open(SRC).convert("RGBA")
    px = im.load()
    W, H = im.size
    mnx, mny, mxx, mxy = W, H, 0, 0
    for y in range(H):
        for x in range(W):
            if max(px[x, y][:3]) > 60:
                mnx = min(mnx, x); mny = min(mny, y)
                mxx = max(mxx, x); mxy = max(mxy, y)
    badge = im.crop((mnx, mny, mxx + 1, mxy + 1))
    side = min(badge.size)
    w, h = badge.size
    left = (w - side) // 2
    top = (h - side) // 2
    return badge.crop((left, top, left + side, top + side))


def rounded_alpha(size, radius_frac=0.19):
    S = size * 4
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * radius_frac), fill=255)
    return m.resize((size, size), Image.LANCZOS)


def main():
    banner = Image.open(BANNER).convert("RGBA")

    # glow hijau lembut di bawah badge (menutup sisa halo ring lama)
    glow = Image.new("RGBA", banner.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([CX - GLOW_R, CY - GLOW_R, CX + GLOW_R, CY + GLOW_R],
               fill=(46, 214, 104, 92))
    glow = glow.filter(ImageFilter.GaussianBlur(22))

    # badge logo baru dgn sudut transparan
    sq = load_badge_square().resize((BADGE, BADGE), Image.LANCZOS)
    mask = rounded_alpha(BADGE)
    badge_out = Image.new("RGBA", (BADGE, BADGE), (0, 0, 0, 0))
    badge_out.paste(sq, (0, 0), mask)

    half = BADGE // 2
    banner.alpha_composite(glow)
    banner.alpha_composite(badge_out, (CX - half, CY - half))
    banner.save(BANNER)
    print("banner_aptunnel.png: badge logo baru di (%d,%d) sisi %dpx" % (CX, CY, BADGE))


if __name__ == "__main__":
    main()

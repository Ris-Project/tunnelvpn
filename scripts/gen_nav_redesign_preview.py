#!/usr/bin/env python3
"""Mockup REDESIGN BOTTOM NAVIGATION BAR APTunnel (SEBELUM vs SESUDAH).

Render statis 3x (1dp = 3px) menyerupai hasil patch rebrand.sh:
  SESUDAH: container pill penuh (margin 16dp, radius 32dp, gradien gelap +
  ring neon + halo), pill indikator neon 56x32dp di belakang ikon terpilih,
  ikon terpilih gelap, label terpilih neon, ikon/label lain pudar.
  SEBELUM: desain lama (radius 30/27dp, solid #0c1a10, stroke lembut).
Ikon digambar sesuai path vector asli APK: rumah (ic_home), kunci (ic_key),
bar menanjak (ic_nav_free), gelembung chat (ic_nav_promo).
"""
from PIL import Image, ImageDraw, ImageFont

S = 3  # 1dp = 3px
W = 360 * S
BG = (13, 23, 16)          # #0d1710 bg app
NEON = (47, 226, 98)       # #2fe262
NEON_SOFT = (76, 232, 127) # #4ce87f
FAINT = (143, 174, 156)    # #8fae9c
DARK = (12, 26, 16)        # #0c1a10

FB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FR = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
f_title = ImageFont.truetype(FB, 42)
f_lbl   = ImageFont.truetype(FB, 34)
f_note  = ImageFont.truetype(FR, 28)

img = Image.new("RGB", (W, 700), BG)
d = ImageDraw.Draw(img)

def rrect(xy, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(xy, radius=r, fill=fill, outline=outline, width=width)

def blend(c1, c2, a):
    """c1 di bawah, c2 alpha a (0..255)."""
    return tuple(round(c1[i] * (255 - a) / 255 + c2[i] * a / 255) for i in range(3))

# ---- ikon (digambar pada kotak 72x72 px = 24dp, origin kiri-atas ikon) ----
def icon_home(x, y, col):
    """Path ic_home: M12,3 3,10v10h6v-6h6v6h6V10z (viewport 24 -> 72px, k=3)."""
    k = 3
    pts = [(x + 12*k, y + 3*k), (x + 3*k, y + 10*k), (x + 3*k, y + 20*k),
           (x + 9*k, y + 20*k), (x + 9*k, y + 14*k), (x + 15*k, y + 14*k),
           (x + 15*k, y + 20*k), (x + 21*k, y + 20*k), (x + 21*k, y + 10*k)]
    d.polygon(pts, fill=col)

def icon_key(x, y, col):
    """ic_key: lingkaran r4 di (7,14) + batang + gerigi (disederhanakan proporsional)."""
    k = 3
    cx, cy = x + 7*k, y + 10*k
    r = 4*k
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=col, width=9)
    sx, sy = x + 10.5*k, y + 13.5*k
    d.rectangle([sx, sy - 5, sx + 11.5*k, sy + 5], fill=col)
    d.rectangle([sx + 8.5*k, sy + 5, sx + 8.5*k + 9, sy + 5 + 9], fill=col)
    d.rectangle([sx + 12.5*k, sy + 5, sx + 12.5*k + 9, sy + 5 + 9], fill=col)

def icon_bars(x, y, col):
    """ic_nav_free: M4,13h4v7h-4z M10,7h4v13h-4z M16,1h4v19h-4z."""
    k = 3
    for bx, by, hh in [(4, 13, 7), (10, 7, 13), (16, 1, 19)]:
        d.rectangle([x + bx*k, y + by*k, x + (bx+4)*k, y + (by+hh)*k], fill=col)

def icon_chat(x, y, col):
    """ic_nav_promo: gelembung chat + garis isi."""
    k = 3
    rrect([x + 2*k, y + 2*k, x + 22*k, y + 18*k], 6, fill=col)
    d.polygon([(x + 2*k + 2, y + 18*k - 6), (x + 2*k + 2, y + 22*k + 2), (x + 8*k, y + 18*k - 6)], fill=col)
    # garis isi (menyerupai teks WA) digambar sebagai 'cutout' warna pill/bar
    bg_line = None

ICONS = [icon_home, icon_key, icon_bars, icon_chat]
LABELS = ["Beranda", "Config", "Config Gratis", "Promo WA"]

def draw_bar(y0, new):
    """Gambar satu bar nav. new=False: desain lama; new=True: redesign."""
    mx = (12 if not new else 16) * S
    h = 64 * S
    r_out = (30 if not new else 32) * S
    x0, x1 = mx, W - mx
    # halo (dua desain sama-sama punya; redesign lebih besar radius)
    rrect([x0, y0, x1, y0 + h], r_out, fill=blend(BG, NEON, 0x26),
          outline=blend(BG, (94, 232, 127), 0x2e), width=5 * S)
    if new:
        # body: gradien vertikal #0e2015 -> #0a130d + ring neon
        body = Image.new("RGB", (x1 - x0 + 1, h + 1))
        bd = ImageDraw.Draw(body)
        for yy in range(h + 1):
            t = yy / h
            bd.line([(0, yy), (x1 - x0, yy)],
                    fill=blend((14, 32, 21), (10, 19, 13), int(t * 255)))
        mask = Image.new("L", body.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, body.width - 1, body.height - 1],
                                               radius=29.5 * S, fill=255)
        img.paste(body, (x0 + 7, y0 + 7), mask)
        rrect([x0 + 7, y0 + 7, x1 - 7, y0 + h - 7], int(29.5 * S), outline=(53, 224, 92), width=4)
    else:
        rrect([x0 + 7, y0 + 7, x1 - 7, y0 + h - 7], 27 * S, fill=DARK,
              outline=NEON_SOFT, width=4)

    iw = (x1 - x0) / 4.0
    icon_cy = y0 + 20 + 36  # pusat area ikon (bar 192px: ikon center ~y+56)
    lbl_cy = y0 + 150
    for i in range(4):
        cx = x0 + iw * (i + 0.5)
        sel = (i == 0)
        if new and sel:
            # pill indikator neon 56x32dp di belakang ikon
            pw, ph = 56 * S, 32 * S
            rrect([cx - pw / 2, icon_cy - ph / 2, cx + pw / 2, icon_cy + ph / 2], ph / 2, fill=NEON)
        col_icon = DARK if (new and sel) else (NEON if sel else FAINT)
        col_lbl = NEON if sel else FAINT
        ix, iy = cx - 36, icon_cy - 36
        ICONS[i](ix, iy, col_icon)
        tw = d.textlength(LABELS[i], font=f_lbl)
        d.text((cx - tw / 2, lbl_cy), LABELS[i], font=f_lbl, fill=col_lbl)

# ---- susun panel ----
d.text((48, 36), "SEBELUM (desain saat ini)", font=f_title, fill=FAINT)
draw_bar(110, new=False)
d.text((48, 370), "SESUDAH (redesign)", font=f_title, fill=NEON)
draw_bar(444, new=True)
d.text((48, 660),
       "Pill indikator neon 56x32dp - container pill penuh margin 16dp - ikon terpilih gelap, label neon",
       font=f_note, fill=(120, 150, 132))
d.text((48, 694),
       "Fungsi, ikon & navigasi 4 tab TIDAK berubah: tiap tab tetap buka halamannya masing-masing",
       font=f_note, fill=(120, 150, 132))

out = "/home/z/projects/draft-b7e370fc-3a55-4288-a561-1b395c1f4143/download/nav-redesign-preview.png"
img.save(out)
print("saved:", out, img.size)

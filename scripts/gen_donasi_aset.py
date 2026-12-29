#!/usr/bin/env python3
"""Ikon tombol bulat DONASI layar 'Config Otomatis' (permintaan pemilik
2026-12-29: 'add tombol bulat Donasi server di sebelah perbarui config').

Menghasilkan PNG di rebrand/icons/ (deterministik, tanpa random):
  - donasi_heart.png : glyph hati putih solid utk FAB Donasi (gradien emas)

NOTE: donasi_qris.png (gambar QRIS merchant gopay RISWAN-CELL, TASIKMALAYA)
TIDAK di-generate — gambar asli dari pemilik disalin manual ke rebrand/icons/.
"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "rebrand", "icons")
os.makedirs(OUT, exist_ok=True)

WHITE = (255, 255, 255, 255)


def gen_heart():
    """Hati putih solid: dua bulatan + segitiga bawah (klasik, tegas di 24dp)."""
    S = 72
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # dua bulatan atas hati (bbox: kiri 8..40, kanan 32..64, y 10..42)
    d.ellipse([8, 10, 40, 42], fill=WHITE)
    d.ellipse([32, 10, 64, 42], fill=WHITE)
    # segitiga bawah: dari tepi luar kiri-kanan ke ujung bawah tengah
    d.polygon([(8, 26), (64, 26), (36, 64)], fill=WHITE)
    # haluskan cekungan tengah atas: bulatan kecil transparan tidak perlu —
    # irisan dua bulatan sudah membentuk cekungan alami
    img.save(os.path.join(OUT, "donasi_heart.png"), optimize=True)


if __name__ == "__main__":
    gen_heart()
    print("donasi_heart.png ->", OUT)

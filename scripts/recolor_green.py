#!/usr/bin/env python3
"""Recolor aset tema APTunnel: biru/cyan neon -> HIJAU neon (permintaan
pemilik 2026-12-28, tampilan sesuai foto Beranda hijau).

Memproses SEMUA PNG di rebrand/icons/ IN-PLACE (deterministik):
  - piksel dengan hue biru/cyan (PIL H 118..190) & saturasi cukup digeser ke
    hue hijau (85) — luminansi & saturasi asli dipertahankan;
  - warna lain (kuning hazard, emas gembok, oranye bars, putih, hijau WA,
    merah) TIDAK disentuh.
Dicommit hasilnya ke repo, jadi CI tidak perlu menjalankan script ini.
"""
import glob
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "rebrand", "icons")

H_LO, H_HI = 118, 190   # rentang hue biru/cyan (PIL H 0-255)
GREEN_H = 85            # hue hijau neon target
S_MIN = 30              # saturasi minimum biar abu/putih tidak tersentuh


def recolor(path):
    img = Image.open(path).convert("RGBA")
    rgba = np.array(img)
    hsv = np.array(img.convert("RGB").convert("HSV"), dtype=np.uint8)
    H, S, V = hsv[..., 0], hsv[..., 1], hsv[..., 2]
    mask = (H >= H_LO) & (H <= H_HI) & (S > S_MIN)
    if not mask.any():
        return 0
    H2 = H.copy()
    H2[mask] = GREEN_H
    out = np.stack([H2, S, V], axis=-1).astype(np.uint8)
    rgb = Image.fromarray(out, mode="HSV").convert("RGB")
    res = np.dstack([np.array(rgb), rgba[..., 3]])
    Image.fromarray(res, "RGBA").save(path, optimize=True)
    return int(mask.sum())


def main():
    total = 0
    for p in sorted(glob.glob(os.path.join(OUT, "*.png"))):
        n = recolor(p)
        name = os.path.basename(p)
        if n:
            print(f"{name}: {n} px biru/cyan -> hijau")
            total += 1
        else:
            print(f"{name}: tidak ada piksel biru/cyan (skip)")
    print(f"selesai: {total} file direcolor")


if __name__ == "__main__":
    main()

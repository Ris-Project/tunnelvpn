#!/usr/bin/env python3
"""Ikon APLIKASI (logo_aptunnel) versi premium AI (permintaan pemilik
2026-12-31: 'icon aplikasi ganti yang bagus').

Sumber: rebrand/icons/logo_baru_source.png — artwork DI-GENERATE (1024x1024,
kanvas gelap charcoal full-bleed, perisai hijau emerald glossy dgn monogram
huruf 'A' + glow neon halus). Di-generate lewat image-generation (z-ai)
dari 3 kandidat, dievaluasi vision model: kandidat perisai+'A' menang
(8.5/10 — bersih tanpa artefak, full-bleed gelap, tetap tajam di 48px;
kandidat kunci+ring neon 6/10 — ramai & kabur kecil; kandidat huruf A
kaca 7.5/10 — kontras rendah + sparkles). Artwork lama karya pemilik tetap
ada di histori git (commit 084c7d6).

Menghasilkan PNG di rebrand/icons/ (deterministik, tanpa random):
  - logo_aptunnel.png            : 512px (drawable-nodpi, dipakai in-app)
  - logo_aptunnel-{d}.png        : 48/72/96/144/192px (mdpi..xxxhdpi) —
    ukuran persis yang divalidasi sanity check workflow build-aptunnel.yml
    (png_dims res/drawable-$d/logo_aptunnel.png)

Perlakuan: kanvas gelap dipertahankan apa adanya (latar gelap memang bagian
desain logo), dipangkas sudut TRANSPARAN radius 22% — bentuk sama persis
dgn badge-badge sebelumnya (radius ~112.7/512) agar gaya ikon konsisten di
launcher di semua gelombang logo.

IKON BAR STATUS (ic_stat_aptunnel-*) TIDAK disentuh — permintaan kali ini
hanya logo icon aplikasi; glyph 'AP' putih utk notifikasi 'Terhubung'
tetap seperti sebelumnya.
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ICONS = os.path.join(os.path.dirname(HERE), "rebrand", "icons")
SRC = os.path.join(ICONS, "logo_baru_source.png")

# radius sudut = 22% sisi (bentuk badge 'AP' lama ~112.7/512 = 22.0%)
RADIUS_FRAC = 0.22
# densitas -> px; HARUS cocok dgn sanity check .github/workflows/build-aptunnel.yml
LAUNCHER = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def rounded_alpha(size, radius_frac):
    """Mask alpha sudut membulat (radius fraksi dari sisi), supersample
    agar tepi halus di semua densitas."""
    S = size * 8
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * radius_frac), fill=255)
    return m.resize((size, size), Image.LANCZOS)


def gen_launcher():
    src = Image.open(SRC).convert("RGBA")
    # 512 utk drawable-nodpi (dipakai in-app), semua dari sumber penuh (bukan
    # hasil downscale berantai) supaya kualitas maksimal di tiap densitas
    targets = {"logo_aptunnel.png": 512}
    for d, s in LAUNCHER.items():
        targets[f"logo_aptunnel-{d}.png"] = s
    for name, size in sorted(targets.items(), key=lambda kv: -kv[1]):
        im = src.resize((size, size), Image.LANCZOS)
        im.putalpha(rounded_alpha(size, RADIUS_FRAC))
        out = os.path.join(ICONS, name)
        im.save(out, optimize=True)
        print(f"  {name}: {size}x{size}")


if __name__ == "__main__":
    print("==> generate ikon launcher dari logo_baru_source.png")
    gen_launcher()
    print("==> selesai. ic_stat_aptunnel-* tidak tersentuh (bukan scope permintaan)")

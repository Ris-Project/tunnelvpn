# DEPRECATED (2027-01-01): latar bg_app/bg_config kini shape XML
# @color/bg_app_color / @color/bg_config_color di rebrand.sh (ikut tema
# terang/gelap) — skrip ini tidak dipakai build lagi, disimpan sebagai
# sejarah tema POLOS.
#!/usr/bin/env python3
"""Latar POLOS APTunnel (permintaan pemilik 2026-12-31 'ganti tampilan polos').

Menghasilkan PNG warna SOLID flat (tanpa pola/glow/watermark) untuk:
  - rebrand/icons/bg_app.png     -> latar seluruh aplikasi (#0F1512)
  - rebrand/icons/bg_config.png  -> latar halaman Config (#0F1512)

Deterministik & tanpa dependensi (PNG ditulis manual: zlib + struct).
Jalankan:  python3 scripts/gen_bg_polos.py
"""
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)

# warna polos gelap (senada palet tema polos di rebrand.sh)
COLOR_BG = (0x0F, 0x15, 0x12)  # #0f1512
W, H = 1080, 2340


def chunk(tag: bytes, data: bytes) -> bytes:
    return (struct.pack(">I", len(data)) + tag + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))


def solid_png(w: int, h: int, rgb) -> bytes:
    row = b"\x00" + bytes(rgb) * w  # filter 0 + piksel
    raw = row * h
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)  # 8-bit RGB
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


def main() -> None:
    png = solid_png(W, H, COLOR_BG)
    for name in ("bg_app", "bg_config"):
        out = os.path.join(ROOT, "rebrand", "icons", name + ".png")
        with open(out, "wb") as f:
            f.write(png)
        print(f"OK: {out} ({os.path.getsize(out)} bytes, {W}x{H} solid "
              f"#{COLOR_BG[0]:02x}{COLOR_BG[1]:02x}{COLOR_BG[2]:02x})")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Sintesis suara PETASAN (firecracker) untuk greeting Tahun Baru APTunnel.

Menghasilkan rebrand/assets/petasan.wav (16-bit mono 22050 Hz, ~4.2 detik):
deretan letusan petasan — crack noise ber-desain deterministik (seed tetap)
+ thump bass kecil + crackle ekor — lalu dikonversi ke OGG Vorbis (kecil)
jika ffmpeg tersedia (petasan.ogg yang dipakai APK; WAV hanya perantara).
"""
import os
import subprocess
import wave

import numpy as np

SR = 22050
DUR = 4.2
OUT_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                       "rebrand", "assets")
os.makedirs(OUT_DIR, exist_ok=True)

rng = np.random.default_rng(20261231)


def env_exp(n, tau):
    t = np.arange(n) / SR
    return np.exp(-t / tau)


def pop(at, amp, crack_tau, boom):
    """Satu letusan petasan: crack noise + ping + thump bass."""
    dur = 0.55
    n = int(dur * SR)
    out = np.zeros(n)
    # crack: noise tajam decay cepat
    crack = rng.standard_normal(n) * env_exp(n, crack_tau)
    # highpass ringan: kurangi low freq dengan selisih sinyal
    hp = crack - np.concatenate([[0.0], crack[:-1]]) * 0.6
    out += hp * 1.5
    # ping: osilator turun (perkusi logam)
    f0 = rng.uniform(500, 1100)
    t = np.arange(n) / SR
    ping = np.sin(2 * np.pi * f0 * t * np.exp(-t * 3.0)) * env_exp(n, 0.06)
    out += ping * 0.6
    # thump bass (boom besar)
    if boom > 0:
        fb = rng.uniform(70, 130)
        thump = np.sin(2 * np.pi * fb * t) * env_exp(n, 0.09)
        out += thump * boom
    i0 = int(at * SR)
    end = min(len(audio), i0 + n)
    audio[i0:end] += out[: end - i0] * amp


total = int(DUR * SR)
audio = np.zeros(total)

# letusan utama: 3 salvo + sebaran petasan
salvo = [0.10, 0.55, 1.05, 1.60, 2.20, 2.85, 3.50]
for i, at in enumerate(salvo):
    pop(at, amp=rng.uniform(0.5, 0.95), crack_tau=rng.uniform(0.03, 0.07),
        boom=rng.uniform(0.4, 0.9))
    # gemetar: 2-4 petasan kecil mengikuti tiap salvo
    for k in range(rng.integers(2, 5)):
        pop(at + rng.uniform(0.05, 0.35), amp=rng.uniform(0.2, 0.45),
            crack_tau=rng.uniform(0.015, 0.03), boom=0.0)

# crackle ekor: retak-retak kecil menyebar di 2/3 akhir
for _ in range(46):
    at = rng.uniform(1.2, DUR - 0.12)
    pop(at, amp=rng.uniform(0.08, 0.22), crack_tau=rng.uniform(0.008, 0.02),
        boom=0.0)

# normalisasi + soft clip lembut
peak = np.max(np.abs(audio))
audio = audio / peak * 0.92
audio = np.tanh(audio * 1.15) / np.tanh(1.15)
audio = audio / np.max(np.abs(audio)) * 0.92

pcm = (audio * 32767).astype(np.int16)
wav_path = os.path.join(OUT_DIR, "petasan.wav")
with wave.open(wav_path, "wb") as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes(pcm.tobytes())
print("petasan.wav:", os.path.getsize(wav_path), "bytes")

ogg_path = os.path.join(OUT_DIR, "petasan.ogg")
try:
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path,
         "-c:a", "libvorbis", "-q:a", "3", ogg_path],
        check=True)
    print("petasan.ogg:", os.path.getsize(ogg_path), "bytes")
    os.remove(wav_path)
    print("petasan.wav dihapus (OGG yang dipakai APK)")
except Exception as e:
    print("ffmpeg gagal, pakai WAV:", e)

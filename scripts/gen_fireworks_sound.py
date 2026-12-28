#!/usr/bin/env python3
"""High-quality fireworks-show sound (60 s) -> WAV (ffmpeg -> OGG).

Per shell: launch WHOOSH (filtered noise sweep) -> rising whistle ->
DEEP boom (sub thump + band-noise burst) -> sparkle crackle tail ->
long fake-reverb tails (EIR-ish multi-tap). Grand finale volley at end.
"""
import math
import random
import struct
import sys
import wave

SR = 44100
DUR = 60.0
random.seed(99)
total = int(DUR * SR)
buf = [0.0] * total

def add(seg, at, gain=1.0):
    s = int(at * SR)
    for i, v in enumerate(seg):
        j = s + i
        if 0 <= j < total:
            buf[j] += v * gain

def whoosh(at, d=1.1):
    """Burst naik: angin + siulan naik (sebelum boom)."""
    n = int(d * SR)
    out = []
    lp = 0.0
    ph = 0.0
    for i in range(n):
        t = i / SR
        x = t / d
        # noise yang makin terbuka (lowpass sweep)
        cutoff = 0.03 + 0.5 * x * x
        lp += cutoff * (random.uniform(-1, 1) - lp)
        # whistle naik
        f = 400 + 1200 * x ** 1.6
        ph += 2 * math.pi * f / SR
        w = math.sin(ph) * 0.10 * math.sin(math.pi * min(1.0, x * 1.15))
        out.append(lp * 0.35 * x * (1 - 0.7 * x) + w * (1 - 0.8 * x))
    add(out, at)

def boom(at, big):
    """Ledakan: sub thump + transient + noise band, decay panjang."""
    d = 2.8 if big else 1.6
    n = int(d * SR)
    out = []
    ph = 0.0
    lp = 0.0
    for i in range(n):
        t = i / SR
        f = (70 if big else 100) * math.exp(-3.5 * t) + 25
        ph += 2 * math.pi * f / SR
        sub = math.sin(ph) * math.exp(-2.4 * t) * (0.9 if big else 0.5)
        # noise burst dengan lowpass yang menutup (boom, bukan kresek)
        lp += (0.6 if t < 0.05 else 0.08) * (random.uniform(-1, 1) - lp)
        nz = lp * math.exp(-6 * t) * 0.8
        if t < 0.008:
            nz += random.uniform(-1, 1) * 0.6
        out.append(sub + nz)
    g = 1.0 if big else 0.55
    add(out, at, g)
    # reverb multi-tap (ruang lebar)
    for dl, gg in ((0.11, 0.30), (0.26, 0.18), (0.45, 0.10),
                   (0.68, 0.06), (0.95, 0.035)):
        add(out, at + dl, g * gg)

def crackle(at, dur=1.8, vol=0.20):
    """Sparkle halus: klik-klik kecil ber-burst (bukan statik terus)."""
    t = 0.0
    while t < dur:
        dens = 0.5 * (1 - t / dur)
        if random.random() < dens:
            ln = random.randint(40, 160)
            seg = []
            for i in range(ln):
                tt = i / SR
                seg.append(random.uniform(-1, 1) * math.exp(-20 * tt))
            add(seg, at + t, vol * (1 - 0.6 * t / dur))
        t += random.uniform(0.006, 0.045)

# ------- susun pertunjukan -------
t = 0.5
while t < 51.5:
    big = random.random() < 0.45
    whoosh(max(0.0, t - 1.0))
    boom(t, big)
    if random.random() < 0.85:
        crackle(t + 0.12, dur=random.uniform(1.0, 2.0),
                vol=0.20 if big else 0.13)
    t += random.uniform(1.6, 3.0)

# grand finale 52-58: voli cepat
t = 52.0
while t < 58.2:
    boom(t, random.random() < 0.6)
    if random.random() < 0.6:
        crackle(t + 0.1, dur=random.uniform(0.6, 1.2), vol=0.16)
    t += random.uniform(0.3, 0.6)

# fade
fade = int(1.8 * SR)
for i in range(total):
    if i > total - fade:
        buf[i] *= (total - i) / fade

pcm = b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 30000)) for v in buf)
w = wave.open(sys.argv[1] if len(sys.argv) > 1 else "/tmp/fw.wav", "wb")
w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
w.writeframes(pcm); w.close()
print("fw wav ok")

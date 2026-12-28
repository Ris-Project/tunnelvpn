#!/usr/bin/env python3
"""Realistic fireworks-show sound (60 s) -> /tmp/fw.wav, then ffmpeg to OGG.

Elements per event, spaced 1.2-2.6 s:
  - launch whistle (rising sine, quiet, doppler-ish)
  - BOOM: pitch-dropping low sine burst + noise transient (deep, thumpy)
  - crackle tail: fine random clicks with fast decay (only for some shells)
Simple fake-reverb via delayed attenuated copies.
"""
import math
import random
import struct
import sys
import wave

SR = 44100
DUR = 60.0
random.seed(1207)
total = int(DUR * SR)
buf = [0.0] * total

def add(seg, at):
    s = int(at * SR)
    for i, v in enumerate(seg):
        if 0 <= s + i < total:
            buf[s + i] += v

def whistle(at):
    d = 0.9
    n = int(d * SR)
    seg = []
    for i in range(n):
        t = i / SR
        f = 500 + 900 * (t / d) ** 1.5
        a = math.sin(2 * math.pi * f * t) * math.sin(math.pi * t / d) * 0.05
        seg.append(a)
    add(seg, at)

def boom(at, big=True):
    d = 2.2 if big else 1.2
    n = int(d * SR)
    seg = []
    f0 = 110 if big else 160
    for i in range(n):
        t = i / SR
        f = f0 * math.exp(-3.0 * t) + 30
        e = math.exp(-2.2 * t)
        s = math.sin(2 * math.pi * f * t) * e * (0.5 if big else 0.28)
        if t < 0.02:  # attack transient
            s += random.uniform(-1, 1) * (1 - t / 0.02) * 0.5
        seg.append(s)
    add(seg, at)
    # reverb tails
    for dl, g in ((0.09, 0.25), (0.23, 0.12), (0.41, 0.06)):
        add([v * g for v in seg], at + dl)

def crackle(at, dur=1.5, vol=0.16):
    t = 0.0
    while t < dur:
        if random.random() < 0.35:
            ln = random.randint(60, 240)
            seg = []
            for i in range(ln):
                tt = i / SR
                e = math.exp(-14 * tt)
                seg.append(random.uniform(-1, 1) * e * vol)
            add(seg, at + t)
        t += random.uniform(0.004, 0.03)

# schedule the show
t = 0.3
while t < 58.0:
    whistle(max(0.0, t - 0.8))
    big = random.random() < 0.45
    boom(t, big)
    if big and random.random() < 0.8:
        crackle(t + 0.15, dur=random.uniform(0.8, 1.6))
    t += random.uniform(1.2, 2.6)

# grand finale: rapid volley 52-58 s
t = 52.0
while t < 58.0:
    boom(t, random.random() < 0.5)
    t += random.uniform(0.25, 0.55)

# fade
fade = int(1.5 * SR)
for i in range(total):
    if i > total - fade:
        buf[i] *= (total - i) / fade

pcm = b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 30000)) for v in buf)
w = wave.open(sys.argv[1] if len(sys.argv) > 1 else "/tmp/fw.wav", "wb")
w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
w.writeframes(pcm); w.close()
print("fw wav ok")

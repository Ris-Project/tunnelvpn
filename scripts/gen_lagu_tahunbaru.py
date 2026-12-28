#!/usr/bin/env python3
"""DJ/EDM New Year track, exactly 60 s -> WAV (ffmpeg -> OGG).

128 BPM, struktur: intro kick+pad (8s) -> build/riser (10s) -> DROP
(20s: kick 4-on-floor, bass saw, lead arp, clap) -> break (6s) ->
drop kedua (12s) -> outro fade. Seed tetap agar reproducible.
"""
import math
import random
import struct
import sys
import wave

SR = 44100
DUR = 60.0
BPM = 128.0
BEAT = 60.0 / BPM          # 0.46875 s
random.seed(1234)
total = int(DUR * SR)
buf = [0.0] * total

def add(seg, at, gain=1.0):
    s = int(at * SR)
    for i, v in enumerate(seg):
        j = s + i
        if 0 <= j < total:
            buf[j] += v * gain

def kick():
    d = 0.32
    n = int(d * SR)
    out = []
    ph = 0.0
    for i in range(n):
        t = i / SR
        f = 45 + 110 * math.exp(-30 * t)
        ph += 2 * math.pi * f / SR
        e = math.exp(-9 * t)
        click = random.uniform(-1, 1) * math.exp(-400 * t) * 0.4
        out.append(math.sin(ph) * e * 1.0 + click)
    return out

def clap():
    d = 0.25
    n = int(d * SR)
    out = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        e = math.exp(-16 * t) * (1 if t < 0.005 or random.random() < 0.9 else 0)
        lp += 0.4 * (random.uniform(-1, 1) * e - lp)
        out.append(lp * 0.5)
    return out

def hat(open_=False):
    d = 0.14 if open_ else 0.045
    n = int(d * SR)
    out = []
    for i in range(n):
        t = i / SR
        e = math.exp(-30 * t)
        v = random.uniform(-1, 1)
        out.append((v - 0.5 * math.sin(2 * math.pi * 8000 * t)) * e * 0.16)
    return out

def saw(freq, dur, vol=1.0, det=0.0):
    n = int(dur * SR)
    out = []
    ph = 0.0
    for i in range(n):
        t = i / SR
        ph += (freq * (1 + det)) / SR
        s = 2.0 * (ph % 1.0) - 1.0
        e = min(1.0, t / 0.01) * math.exp(-2.5 * t / dur * 0.5) * vol
        out.append(s * e * 0.22)
    return out

def pluck(freq, dur, vol=1.0):
    n = int(dur * SR)
    out = []
    for i in range(n):
        t = i / SR
        ph = 2 * math.pi * freq * t
        s = math.sin(ph) + 0.3 * math.sin(2 * ph) + 0.15 * math.sin(3 * ph)
        e = math.exp(-6 * t) * min(1.0, t / 0.004)
        out.append(s * e * vol * 0.28)
    return out

N = {"A2": 110.0, "F2": 87.31, "C3": 130.81, "G2": 98.0,
     "A3": 220.0, "F3": 174.61, "C4": 261.63, "G3": 196.0,
     "A4": 440.0, "E4": 329.63, "C5": 523.25, "G4": 392.0,
     "E5": 659.26, "D5": 587.33, "B4": 493.88, "F4": 349.23, "D4": 293.66}

# chord prog: Am - F - C - G (2 bar each = 8 beats)
PROG = [("A2", "A3", "C4", "E4"), ("F2", "F3", "A3", "C4"),
        ("C3", "G3", "C4", "E4"), ("G2", "G3", "B4", "D5")]
LEAD = ["A4", "C5", "E5", "C5", "A4", "E4", "G4", "A4",
        "A4", "C5", "E5", "D5", "C5", "A4", "G4", "E4"]

bt = 0.0
bar = 0
while bt < DUR - 0.5:
    chord = PROG[(bar // 2) % 4]
    for k in range(4):
        t0 = bt + k * BEAT
        if t0 >= DUR:
            break
        phase = bt / BEAT  # global beat index
        # --- drums ---
        if phase < 15:            # intro: kick tiap beat
            add(kick(), t0)
            if k % 2 == 1:
                add(hat(), t0 + BEAT / 2)
        elif phase < 25:          # build: kick + hat ganda
            add(kick(), t0)
            add(hat(), t0 + BEAT / 2)
            add(hat(), t0)
        elif phase < 43 or phase >= 49:   # DROP
            add(kick(), t0)
            add(hat(open_=k == 3), t0 + BEAT / 2)
            add(hat(), t0)
            add(clap(), t0 + BEAT)  # clap off-beat
        else:                     # break 43-49
            add(hat(), t0)
        # --- bass (drop sections) ---
        if 18 <= phase < 43 or phase >= 49:
            f = N[chord[0]]
            add(saw(f, BEAT * 0.9, vol=1.3), t0)
            add(saw(f * 2, BEAT * 0.45, vol=0.5), t0 + BEAT / 2)
        # --- lead arp (drop) ---
        if 25 <= phase < 43 or phase >= 49:
            idx = int(phase) % 16
            add(pluck(N[LEAD[idx]] * 2, BEAT * 0.7, vol=0.8), t0)
            add(pluck(N[LEAD[(idx + 3) % 16]], BEAT * 0.6, vol=0.35),
                t0 + BEAT / 2)
        # --- pad chords ---
        if 2 <= phase < 25 or 43 <= phase < 49:
            for note in chord[1:]:
                add(saw(N[note], BEAT * 3.4, vol=0.22, det=0.004), t0)
    bt += 4 * BEAT
    bar += 1

# riser noise 15-25s
n = int(10 * SR)
lp = 0.0
for i in range(n):
    t = i / n
    v = random.uniform(-1, 1)
    lp += 0.02 * (v - lp)
    j = int(15 * SR) + i
    if j < total:
        buf[j] += lp * 2.2 * t * t

# sidechain-ish: duck musik tiap kick pada drop (sederhana: dip periodik)
beat_n = int(BEAT * SR)
for phase in range(25, 55):
    start = int(phase * BEAT * SR)
    for i in range(beat_n):
        j = start + i
        if 0 <= j < total:
            t = i / beat_n
            duck = 0.45 + 0.55 * min(1.0, t * 3.0)
            if i < beat_n // 2:
                buf[j] *= duck

# master: soft limit + fade akhir
fade = int(3.0 * SR)
for i in range(total):
    v = math.tanh(buf[i] * 0.85)
    if i > total - fade:
        v *= (total - i) / fade
    buf[i] = v

pcm = b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 31000)) for v in buf)
w = wave.open(sys.argv[1] if len(sys.argv) > 1 else "/tmp/lagu.wav", "wb")
w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
w.writeframes(pcm); w.close()
print("dj wav ok:", len(pcm) / 2 / SR, "s")

#!/usr/bin/env python3
"""Synthesize a 60-second New Year song (melody + soft pad, MP3-free OGG).

Output: rebrand/assets/lagu.ogg (exactly 60.0 s, mono, 44.1 kHz).
Pure-python synthesis, encoded to OGG with ffmpeg.
"""
import math
import random
import struct
import subprocess
import sys
import wave

SR = 44100
DUR = 60.0
random.seed(2027)

def env(t, dur, a=0.01, r=0.15):
    if t < a:
        return t / a
    if t > dur - r:
        return max(0.0, (dur - t) / r)
    return 1.0

def note(freq, dur, vol=0.5, timbre="bell"):
    n = int(dur * SR)
    out = []
    for i in range(n):
        t = i / SR
        ph = 2 * math.pi * freq * t
        if timbre == "bell":
            s = (math.sin(ph) * 0.6 + math.sin(2 * ph) * 0.25 +
                 math.sin(3 * ph) * 0.10 + math.sin(4.2 * ph) * 0.05)
        else:  # soft flute-ish
            s = (math.sin(ph) * 0.8 + math.sin(2 * ph) * 0.15 +
                 math.sin(ph * 1.005) * 0.15)  # slight chorus
        e = env(t, dur, a=0.015, r=min(0.3, dur * 0.4))
        vib = 1.0 + 0.004 * math.sin(2 * math.pi * 5.0 * t)
        out.append(s * e * vol * vib)
    return out

F = {"C4": 261.63, "D4": 293.66, "E4": 329.63, "F4": 349.23, "G4": 392.00,
     "A4": 440.00, "B4": 493.88, "C5": 523.25, "G3": 196.00, "F3": 174.61,
     "E3": 164.81, "C3": 130.81, "A3": 220.0, "D3": 146.83}

# Auld Lang Syne (traditional New Year melody), C major.
# (note, beats) at 0.5 s/beat -> one pass ~= 27 s; played ~2x + outro.
MELODY = [
    ("G4", 1), ("C4", 1), ("C4", 1), ("C4", 1), ("E4", 1), ("D4", 2),
    ("C4", 1), ("D4", 1), ("E4", 2), ("C4", 1), ("C4", 1), ("E4", 1), ("G4", 2),
    ("A4", 3), ("G4", 1), ("E4", 1), ("C4", 2), ("D4", 1), ("C4", 1), ("D4", 2),
    ("C4", 1), ("E4", 1), ("G4", 1), ("A4", 1), ("A4", 2), ("G4", 1), ("E4", 1), ("G4", 2),
    ("F4", 1), ("E4", 1), ("D4", 2), ("C4", 1), ("C4", 1), ("E4", 1), ("G4", 2),
    ("E4", 1), ("D4", 1), ("C4", 3), ("C4", 1), ("E4", 1), ("D4", 1), ("C4", 1), ("C4", 2),
]
CHORDS = [  # one chord per 4 beats
    ("C3", "E3", "G3"), ("C3", "E3", "G3"), ("C3", "E3", "G3"), ("A3", "C4", "E3"),
    ("F3", "A3", "C4"), ("C3", "E3", "G3"), ("F3", "A3", "C4"), ("G3", "B4", "D3"),
]

BEAT = 0.5
total = int(DUR * SR)
buf = [0.0] * total

def add(seg, at):
    s = int(at * SR)
    for i, v in enumerate(seg):
        if 0 <= s + i < total:
            buf[s + i] += v

# melody: repeat until 56 s, then outro chord + bell
t = 2.0
while t < 56.0:
    for n, b in MELODY:
        if t >= 56.0:
            break
        f = F[n]
        d = b * BEAT * 0.94
        add(note(f, d, vol=0.42, timbre="bell"), t)
        add(note(f, d, vol=0.10, timbre="flute"), t + 0.06)  # echo
        t += b * BEAT

# pad chords under everything, every 2 s
tc = 2.0
ci = 0
while tc < 57.0:
    ch = CHORDS[ci % len(CHORDS)]
    for n in ch:
        add(note(F[n], 2.2, vol=0.10, timbre="flute"), tc)
    tc += 2.0
    ci += 1

# finale bells at 57 s
for k, n in enumerate(["C4", "E4", "G4", "C5"]):
    add(note(F[n], 3.0, vol=0.35, timbre="bell"), 57.0 + k * 0.18)

# soft-limit + fade out
fade = int(2.5 * SR)
for i in range(total):
    v = buf[i]
    v = math.tanh(v * 0.9)
    if i > total - fade:
        v *= (total - i) / fade
    buf[i] = v

pcm = b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 32000)) for v in buf)
w = wave.open(sys.argv[1] if len(sys.argv) > 1 else "/tmp/lagu.wav", "wb")
w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
w.writeframes(pcm); w.close()
print("wav ok:", len(pcm) / 2 / SR, "s")

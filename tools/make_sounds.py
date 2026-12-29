#!/usr/bin/env python3
"""Synthesises every sound in the game from scratch (no samples, nothing to license).

Dhol = pitch-swept sine plus a noise slap; tumbi and santoor = plucked-string model; drone = detuned harmonics.
"""
import subprocess, tempfile, wave
from pathlib import Path
import numpy as np

SR = 44100
ROOT = Path(__file__).resolve().parent.parent
rnd = np.random.default_rng(1469)
SA = 146.83  # D
PITCH = {n: 2 ** (s / 12) for n, s in dict(S=0, r=1, R=2, g=3, G=4, m=5, P=7, d=8, D=9, n=10, N=11).items()}
note = lambda n, o=1: SA * PITCH[n] * 2 ** o


def t(d): return np.arange(int(SR * d)) / SR


def pluck(f, d, bright=0.5, damp=0.996):
    n = int(SR * d); p = max(2, int(SR / f)); buf = rnd.uniform(-1, 1, p)
    if bright < 1: buf = bright * buf + (1 - bright) * np.convolve(buf, np.ones(5) / 5, "same")
    out = np.empty(n)
    for i in range(0, n, p):                     # one period at a time
        k = min(p, n - i); out[i:i + k] = buf[:k]
        buf = damp * 0.5 * (buf + np.roll(buf, 1))
    out[-400:] *= np.linspace(1, 0, 400)
    return out / (np.abs(out).max() + 1e-9)


def tumbi(f, d=0.5):
    x = pluck(f, d, 1.0, 0.994); return np.tanh(2.2 * (x + 0.4 * pluck(2 * f, d, 1.0, 0.99))) * 0.6


def dagga(d=0.42, lo=62, hi=150, v=1.0):         # bass side of the dhol
    x = t(d); f = lo + (hi - lo) * np.exp(-x * 32)
    s = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-x * 8.5)
    return v * (s + 0.25 * rnd.normal(size=x.size) * np.exp(-x * 140))


def tilli(d=0.12, v=0.6):                        # treble side
    x = t(d); n = rnd.normal(size=x.size); n = n - np.convolve(n, np.ones(6) / 6, "same")
    return v * (0.8 * n * np.exp(-x * 75) + 0.6 * np.sin(2 * np.pi * 410 * x) * np.exp(-x * 45))


def mix(d, parts):
    out = np.zeros(int(SR * d))
    for at, s, v in parts:
        i = int(at * SR); s = s[:max(0, out.size - i)]; out[i:i + s.size] += v * s
    return out


def room(x, wet=0.16):
    y = x.copy()
    for ms, g in ((31, .5), (47, .38), (71, .27), (103, .18), (149, .1)):
        k = int(SR * ms / 1000); y[k:] += wet * g * 2 * x[:-k]
    return y


def drone(d):
    x = t(d); s = np.zeros(x.size)
    for f, a in ((note("S", 0), 1), (note("P", 0), .5), (note("S", 1), .5)):
        f = round(f * d) / d                     # whole cycles, so the loop has no click
        for h in range(1, 7): s += a / h ** 1.5 * np.sin(2 * np.pi * f * h * x + h) * (0.75 + 0.25 * np.cos(2 * np.pi * x * round(d / 4 + h % 3) / d))
    return s / np.abs(s).max()


S = {}
S["tap"] = mix(.12, [(0, tilli(.1, .5), 1)])
S["tick"] = mix(.09, [(0, np.sin(2 * np.pi * 980 * t(.06)) * np.exp(-t(.06) * 90), .7)])
S["lock"] = room(mix(.9, [(0, dagga(), 1), (.14, dagga(v=.8), 1), (.28, dagga(hi=190), 1), (.28, tilli(), .9), (.28, tumbi(note("S"), .5), .4)]))
S["correct"] = room(mix(1.5, [(0, tumbi(note("S")), .7), (.12, tumbi(note("G")), .7), (.24, tumbi(note("P")), .75), (.36, tumbi(note("S", 2), .9), .9),
                              (0, dagga(), .7), (.24, tilli(), .7), (.36, dagga(), .9), (.36, tilli(), .8)]))
S["wrong"] = room(mix(1.2, [(0, pluck(note("m"), .5, .3), .7), (.26, pluck(note("R"), .9, .3), .7), (.26, dagga(lo=50, hi=80, v=.6), .7)]))
S["lifeline"] = room(mix(1.4, [(i * .055, pluck(note(n, o), .8, .8), .4 + i * .03) for i, (n, o) in enumerate([("S", 1), ("R", 1), ("G", 1), ("P", 1), ("D", 1), ("S", 2), ("R", 2), ("G", 2), ("P", 2)])]), .3)
roll = [(i * .07, tilli(v=.35 + i * .05), 1) for i in range(12)]
S["milestone"] = room(mix(2.4, roll + [(.86, dagga(v=1.1), 1), (.86, tumbi(note("S", 2), 1.2), .8), (.86, tumbi(note("P"), 1.2), .5), (1.1, dagga(v=.7), 1), (1.25, dagga(v=.9), 1), (1.25, tilli(), 1)]))


def chaal(bars, beat):                           # the bhangra "chaal" on dhol, written as offsets in eighths
    p = []
    for b in range(bars):
        o = b * 4 * beat
        for e in (0, 3, 4.5, 6): p.append((o + e * beat / 2, dagga(v=1 if e in (0, 4.5) else .7), .9))
        for e in (0, 1, 2, 3, 4, 5, 6, 7): p.append((o + (e + (.33 if e % 2 else 0)) * beat / 2, tilli(v=.6 if e % 2 == 0 else .4), .8))
    return p


b = 60 / 104
tune = [("S", 2), ("S", 2), ("N", 1), ("S", 2), ("P", 1), ("P", 1), ("G", 1), ("P", 1), ("m", 1), ("m", 1), ("G", 1), ("R", 1), ("S", 1), ("G", 1), ("P", 1), ("S", 2)]
S["win"] = room(mix(4 * 4 * b + 1.2, chaal(4, b) + [(i * b, tumbi(note(*n), .42), .55) for i, n in enumerate(tune)] + [(i * b + b * .66, tumbi(note(*n), .3), .35) for i, n in enumerate(tune)]
                    + [(16 * b, dagga(v=1.2), 1), (16 * b, tumbi(note("S", 2), 1.1), .8)]))
beat = 60 / 72; L = 16 * beat                     # calm bed while thinking: drone, heartbeat, a few santoor notes
bed = [(i * 2 * beat, dagga(v=.55, hi=100), 1) for i in range(8)] + [(i * 2 * beat + beat * .38, dagga(v=.32, hi=90), 1) for i in range(8)]
bed += [((k + .5) * beat, pluck(note(n, o), .8 if k < 15 else .4, .4), .16) for k, n, o in
        [(1, "S", 1), (2, "g", 1), (3, "R", 1), (6, "P", 1), (7, "m", 1), (9, "g", 1), (10, "R", 1), (11, "S", 1), (14, "n", 0)]]
S["think"] = .30 * drone(L) + mix(L, bed) * .8

out = ROOT / "tv/sound"; raw = ROOT / "app/src/main/res/raw"; out.mkdir(exist_ok=True); raw.mkdir(exist_ok=True)
for name, x in S.items():
    x = np.tanh(x / np.abs(x).max() * 1.1); x = x / np.abs(x).max() * (.45 if name == "think" else .5 if name in ("tap", "tick") else .85)
    if name != "think": x[-900:] *= np.linspace(1, 0, 900)
    with tempfile.NamedTemporaryFile(suffix=".wav") as f:
        with wave.open(f.name, "wb") as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", f.name, "-c:a", "libvorbis", "-q:a", "4", str(out / f"{name}.ogg")], check=True)
    (raw / f"{name}.ogg").write_bytes((out / f"{name}.ogg").read_bytes())
    print(f"{name:10} {x.size / SR:5.2f}s rms {np.sqrt((x ** 2).mean()):.3f} seam {abs(x[0] - x[-1]):.3f}")

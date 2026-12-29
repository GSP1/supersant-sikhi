#!/usr/bin/env python3
"""Cuts the 3D-rendered cast out of their plain studio background.

usage: cutout.py sheet.png name:col:row [name:col:row ...]
The sheet is the Canva export, laid out on a 794-unit-wide page with 256x319 cells (see CELL).
Needs: pip install "rembg[cpu]" pillow numpy
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter
from rembg import new_session, remove

ROOT = Path(__file__).resolve().parents[2]
CELL = lambda c, r: (c * 262 + 4, r * 520 + 30, 256, 319)
sheet = Image.open(sys.argv[1]).convert("RGB"); k = sheet.width / 794
session = new_session("isnet-general-use")
masters = ROOT / "art-src"; masters.mkdir(exist_ok=True)

for spec in sys.argv[2:]:
    name, c, r = spec.split(":"); x, y, w, h = CELL(int(c), int(r))
    im = sheet.crop([round(v * k) for v in (x + 1, y + 1, x + w - 1, y + h - 1)])
    bg = np.median(np.asarray(im)[:60].reshape(-1, 3), axis=0)
    a = np.asarray(remove(im, session=session, only_mask=True), np.float32) / 255
    a = np.clip((a - .08) / .84, 0, 1)
    rgb = np.asarray(im, np.float32)
    # The studio is neutral grey, so anything clearly coloured (the cape seen past an elbow) is subject.
    chroma = np.asarray(im.filter(ImageFilter.GaussianBlur(1.5)), np.float32); chroma = chroma.max(-1) - chroma.min(-1)
    a = np.maximum(a, np.clip((chroma - 34) / 30, 0, 1))
    # Soft edge pixels still hold some of the grey studio: take it back out.
    e = a[..., None]; clean = np.where((e > .02) & (e < .98), (rgb - (1 - e) * bg) / np.maximum(e, .15), rgb)
    out = Image.fromarray(np.dstack([np.clip(clean, 0, 255), a * 255]).astype(np.uint8), "RGBA")
    out.resize((1200, round(1200 * out.height / out.width)), Image.LANCZOS).save(masters / f"{name}.png")
    small = out.resize((720, round(720 * out.height / out.width)), Image.LANCZOS)
    for d in (ROOT / "app/src/main/res/drawable-nodpi", ROOT / "tv/img"):
        small.save(d / f"{name}.webp", quality=88, method=6)
    print(name, small.size, (ROOT / f"tv/img/{name}.webp").stat().st_size // 1024, "KB")

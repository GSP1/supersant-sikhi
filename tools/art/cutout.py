#!/usr/bin/env python3
"""Cuts the heroes out of their plain studio pictures, all at one scale, and saves them for the app and the TV page.

usage: cutout.py FOLDER
The folder holds, for veer and noor: NAME_idle_studio.png (hands on hips) and NAME_sheet.png (thinking, happy, shrugging,
side by side), as exported from Canva: see docs/CHARACTERS.md.
Needs: pip install "rembg[cpu]" pillow numpy
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter
from rembg import new_session, remove

ROOT = Path(__file__).resolve().parents[2]
FROM = Path(sys.argv[1])
session = new_session("isnet-general-use")


def cut(im):
    bg = np.median(np.asarray(im)[:60].reshape(-1, 3), axis=0); rgb = np.asarray(im, np.float32)
    a = np.clip((np.asarray(remove(im, session=session, only_mask=True), np.float32) / 255 - .08) / .84, 0, 1)
    # The studio is neutral grey, so anything clearly coloured (the cape seen past an elbow) is part of the figure.
    c = np.asarray(im.filter(ImageFilter.GaussianBlur(1.5)), np.float32); a = np.maximum(a, np.clip((c.max(-1) - c.min(-1) - 34) / 30, 0, 1))
    # Pull the edge in by a hair, or the studio light leaves a pale line on the dark stage.
    m = Image.fromarray((a * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(.7))
    a = np.minimum(a, np.asarray(m, np.float32) / 255); e = a[..., None]
    clean = np.where((e > .02) & (e < .98), (rgb - (1 - e) * bg) / np.maximum(e, .15), rgb)
    return Image.fromarray(np.dstack([np.clip(clean, 0, 255), a * 255]).astype(np.uint8), "RGBA")


def save(im, name):
    im = im.resize((900, 1122), Image.LANCZOS); im.save(ROOT / f"art-src/{name}.png")
    small = np.array(im.resize((720, 898), Image.LANCZOS)); fade = 90
    small[-fade:, :, 3] = small[-fade:, :, 3] * np.linspace(1, 0, fade)[:, None] ** .8  # the picture ends at the knees: let it melt away
    for d in ("app/src/main/res/drawable-nodpi", "tv/img"): Image.fromarray(small).save(ROOT / d / f"{name}.webp", quality=88, method=6)


for who in ("veer", "noor"):
    save(cut(Image.open(FROM / f"{who}_idle_studio.png").convert("RGB")), f"{who}_idle")
    sheet = Image.open(FROM / f"{who}_sheet.png").convert("RGB"); a = np.asarray(sheet, np.float32)
    busy = (np.abs(a - np.median(a[:40].reshape(-1, 3), 0)).max(-1) > 38).sum(0); edges = [0]
    for lo, hi in ((.27, .36), (.62, .69)):  # the empty columns between the three figures
        l, r = int(sheet.width * lo), int(sheet.width * hi); gap = np.flatnonzero(np.convolve(busy[l:r], np.ones(9), "same") == 0)
        assert len(gap), f"{who}: two figures touch"; edges.append(l + int(np.median(gap)))
    edges.append(sheet.width)
    for i, pose in enumerate(("think", "happy", "oops")):
        c = cut(sheet.crop((edges[i], 0, edges[i + 1], sheet.height)))
        cols = np.flatnonzero((np.asarray(c)[..., 3] > 40).sum(0) > 3); wide = round(sheet.height * .802)
        assert cols[-1] - cols[0] < wide, f"{who} {pose} is too wide"
        out = Image.new("RGBA", (wide, sheet.height)); out.paste(c, (wide // 2 - (cols[0] + cols[-1]) // 2, 0)); save(out, f"{who}_{pose}")
    print(who, "done")

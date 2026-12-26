#!/usr/bin/env python3
"""Plag Launcher: makes the mask of the Plag "P" (white shape on a clear background) from the picture of the fireworks icon.
The lava of the welcome screen is drawn inside this shape.

usage: python3 tools/make_logo_mask.py <picture.png>   (from the root of the repository)
"""
import sys
import numpy as np
from PIL import Image
from scipy import ndimage

src = Image.open(sys.argv[1]).convert("RGB")
box = (455, 355, 855, 1060)
crop = src.crop(box)
a = np.asarray(crop).astype(np.float32) / 255.0
lum = a.mean(axis=2)
sat = a.max(axis=2) - a.min(axis=2)
solid = (lum > 0.55) & (sat < 0.35)             # the P is white-lavender, the fireworks are colored
labels, count = ndimage.label(solid)
sizes = ndimage.sum(solid, labels, range(1, count + 1))
keep = np.zeros_like(solid)
for i, s in enumerate(sizes, start=1):
    if s > 8000:                                  # the two big pieces of the P
        keep |= labels == i
print("pieces", int((sizes > 8000).sum()), "of", count)
keep = ndimage.binary_closing(keep, iterations=3)
alpha = ndimage.gaussian_filter(keep.astype(np.float32), 1.2)
alpha = np.clip((alpha - 0.15) / 0.7, 0, 1)
ys, xs = np.where(alpha > 0.05)
pad = 4
l, t, r, b = max(xs.min() - pad, 0), max(ys.min() - pad, 0), min(xs.max() + pad, alpha.shape[1]), min(ys.max() + pad, alpha.shape[0])
alpha = alpha[t:b, l:r]
out = np.zeros(alpha.shape + (4,), np.uint8)
out[..., :3] = 255
out[..., 3] = (alpha * 255).astype(np.uint8)
img = Image.fromarray(out, "RGBA")
img = img.resize((int(img.width * 0.62), int(img.height * 0.62)), Image.LANCZOS)
img.save("ZalithLauncher/src/main/res/drawable-nodpi/plag_logo_mask.png", optimize=True)
print("size", img.size)

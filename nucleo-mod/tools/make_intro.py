#!/usr/bin/env python3
"""Makes the picture sheet of the Plag intro (the loading screen of the mod) from common/intro/plag-intro.mp4.

The game cannot play a video, so the video is turned into one picture with all the frames in a grid. The numbers
below must be the same as in NucleoIntro.java (the self test of the mod checks this).

Needs ffmpeg and Pillow. Run it from anywhere:  python3 nucleo-mod/tools/make_intro.py
"""
import glob
import os
import subprocess
import sys
import tempfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)  # nucleo-mod
SOURCE = os.path.join(ROOT, "common", "intro", "plag-intro.mp4")
OUT = os.path.join(ROOT, "common", "resources", "assets", "plag_nucleo", "textures", "intro", "sheet.png")

FPS = 20
COLS = 4
FRAME_W = 480
FRAME_H = 80
# The part of the 1920 x 1080 video that has the text (the rest is black): x, y, width, height.
CROP = (240, 420, 1440, 240)


def main():
    source = sys.argv[1] if len(sys.argv) > 1 else SOURCE
    with tempfile.TemporaryDirectory() as tmp:
        pattern = os.path.join(tmp, "f_%03d.png")
        vf = "fps=%d,crop=%d:%d:%d:%d,scale=%d:%d:flags=lanczos,format=gray" % (
            FPS, CROP[2], CROP[3], CROP[0], CROP[1], FRAME_W, FRAME_H)
        subprocess.check_call(["ffmpeg", "-v", "error", "-y", "-i", source, "-an", "-vf", vf, pattern])
        frames = sorted(glob.glob(os.path.join(tmp, "f_*.png")))
        rows = (len(frames) + COLS - 1) // COLS
        # White letters whose see-through level is the brightness of the video (RGBA, because the game's texture
        # loader is happiest with four channels), on a sheet that stays under 2048 pixels for weak graphics chips.
        sheet = Image.new("RGBA", (COLS * FRAME_W, rows * FRAME_H), (255, 255, 255, 0))
        for index, path in enumerate(frames):
            frame = Image.open(path).convert("L")
            white = Image.new("RGBA", frame.size, (255, 255, 255, 255))
            white.putalpha(frame)
            sheet.paste(white, ((index % COLS) * FRAME_W, (index // COLS) * FRAME_H))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.save(OUT, optimize=True)
    print("frames=%d fps=%d cols=%d frame=%dx%d sheet=%dx%d bytes=%d" % (
        len(frames), FPS, COLS, FRAME_W, FRAME_H, sheet.size[0], sheet.size[1], os.path.getsize(OUT)))


if __name__ == "__main__":
    main()

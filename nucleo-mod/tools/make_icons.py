#!/usr/bin/env python3
"""Makes the small pictures of the Nucleo mod and the font that writes them beside the names.

What it does (run it again whenever a picture changes):
  1. Takes the pictures of the launchers from nucleo-mod/common/icons/<id>.png (any size, PNG/JPG/WEBP, ideally
     square with a transparent background) and writes the two sizes that the mod uses:
       assets/plag_nucleo/textures/launchers/<id>.png   24 x 24  (title screen panel, loading screen)
       assets/plag_nucleo/textures/font/<id>.png        18 x 18  (beside the names: tab list, chat, name tag)
  2. Draws the three creator badges (crown, shield with star, play button on a circle) with the code below. They are original
     pictures, not the logo of anybody.
  3. Writes assets/plag_nucleo/font/icons.json with one letter of the private-use area for every picture that exists
     (the newer versions of the game).
  4. For Minecraft 1.8.9 (no custom fonts) writes the picture sheet of the game's unicode page E0
     (forge-1.8.9/.../assets/minecraft/textures/font/unicode_page_e0.png): 16 x 16 cells, the letter E000 + n is
     the cell n. The mod tells the font that those letters are 8 pixels wide.

The ids and their order come from NucleoIcons.java (between the ICON-IDS markers), so the letters in the font are
always the same as the ones that the Java code asks for.

Needs Pillow:  python3 nucleo-mod/tools/make_icons.py
"""
import json
import os
import re

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)  # nucleo-mod
SOURCE = os.path.join(ROOT, "common", "icons")
ASSETS = os.path.join(ROOT, "common", "resources", "assets", "plag_nucleo")
JAVA = os.path.join(ROOT, "common", "java", "com", "plag", "nucleo", "NucleoIcons.java")

FORGE_SHEET = os.path.join(ROOT, "forge-1.8.9", "src", "main", "resources", "assets", "minecraft", "textures",
                           "font", "unicode_page_e0.png")
PANEL = 24
FONT = 18
CELL = 16
BADGES = ("badge_plag", "badge_baw", "badge_creator")


def read_ids():
    text = open(JAVA, encoding="utf-8").read()
    block = text.split("// ICON-IDS-BEGIN")[1].split("// ICON-IDS-END")[0]
    return re.findall(r'"([a-z0-9_]+)"', block)


def fit(image, size):
    """Shrinks the picture to fit in size x size, keeps its shape, pads with transparent pixels."""
    image = image.convert("RGBA")
    image.thumbnail((size, size), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.paste(image, ((size - image.size[0]) // 2, (size - image.size[1]) // 2), image)
    return canvas


def badge(which):
    """The badges are drawn big (144 x 144) and shrunk, so the edges are smooth."""
    s = 144
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if which == "badge_plag":  # gold crown on a dark tile
        d.rounded_rectangle((6, 6, s - 6, s - 6), 26, fill=(32, 32, 40, 255), outline=(255, 200, 87, 255), width=7)
        crown = [(26, 100), (20, 52), (48, 74), (72, 40), (96, 74), (124, 52), (118, 100)]
        d.polygon(crown, fill=(255, 200, 87, 255))
        d.rectangle((26, 104, 118, 118), fill=(255, 200, 87, 255))
        for x, y in ((20, 52), (72, 40), (124, 52)):
            d.ellipse((x - 8, y - 8, x + 8, y + 8), fill=(255, 240, 200, 255))
    elif which == "badge_baw":  # shield with a star, orange
        d.polygon([(72, 8), (130, 28), (126, 84), (72, 136), (18, 84), (14, 28)], fill=(232, 116, 42, 255),
                  outline=(255, 226, 170, 255))
        d.line([(72, 8), (130, 28), (126, 84), (72, 136), (18, 84), (14, 28), (72, 8)], fill=(255, 226, 170, 255),
               width=7, joint="curve")
        import math
        cx, cy, r1, r2 = 72, 70, 36, 15
        pts = []
        for i in range(10):
            ang = -math.pi / 2 + i * math.pi / 5
            r = r1 if i % 2 == 0 else r2
            pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
        d.polygon(pts, fill=(255, 255, 255, 255))
    else:  # badge_creator: teal circle with a play triangle
        d.ellipse((8, 8, s - 8, s - 8), fill=(24, 183, 160, 255), outline=(200, 255, 246, 255), width=7)
        d.polygon([(58, 44), (58, 100), (106, 72)], fill=(255, 255, 255, 255))
    return img


def main():
    ids = read_ids()
    for folder in ("textures/launchers", "textures/font", "font"):
        os.makedirs(os.path.join(ASSETS, folder), exist_ok=True)
    made = []
    sheet = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    for ident in ids:
        if ident in BADGES:
            source = badge(ident)
        else:
            source = None
            for ext in ("png", "jpg", "jpeg", "webp"):
                path = os.path.join(SOURCE, "%s.%s" % (ident, ext))
                if os.path.isfile(path):
                    source = Image.open(path)
                    break
        if source is None:
            continue
        fit(source, PANEL).save(os.path.join(ASSETS, "textures", "launchers", ident + ".png"), optimize=True)
        fit(source, FONT).save(os.path.join(ASSETS, "textures", "font", ident + ".png"), optimize=True)
        index = ids.index(ident)
        sheet.paste(fit(source, CELL), ((index % 16) * CELL, (index // 16) * CELL))
        made.append(ident)
    os.makedirs(os.path.dirname(FORGE_SHEET), exist_ok=True)
    sheet.save(FORGE_SHEET, optimize=True)
    providers = []
    for ident in made:
        providers.append({
            "type": "bitmap",
            "file": "plag_nucleo:font/%s.png" % ident,  # relative to assets/plag_nucleo/textures
            "ascent": 8,
            "height": 9,
            "chars": [chr(0xE000 + ids.index(ident))],
        })
    with open(os.path.join(ASSETS, "font", "icons.json"), "w", encoding="ascii") as out:
        json.dump({"providers": providers}, out, indent=1)  # ensure_ascii writes the letters as \uE000
        out.write("\n")
    # a picture that no longer has a source is removed, so the mod falls back to the colored tag
    for folder in ("textures/launchers", "textures/font"):
        path = os.path.join(ASSETS, folder)
        for name in os.listdir(path):
            if name.endswith(".png") and name[:-4] not in made:
                os.remove(os.path.join(path, name))
    missing = [i for i in ids if i not in made]
    print("pictures made: %d; without picture yet: %s" % (len(made), ", ".join(missing) or "none"))


if __name__ == "__main__":
    main()

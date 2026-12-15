#!/usr/bin/env python3
"""AskCtrl's Android launcher icon layers, drawn like the Linux icon (scripts/make-icon.py in AskCtrl-Linux):
a warm-stone speech bubble with a four-pointed spark inside. Android's adaptive icon puts it on the Ctrl tile
(drawable/ic_launcher_tile.xml), so this only draws the object on a transparent 108 dp canvas, inside the 66 dp
safe zone, plus a one-colour (monochrome) version for themed icons.

    python3 -I scripts/make-icon.py app/src/main/res
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

RES = sys.argv[1]
S = 1024  # drawn at this size, then scaled down
DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

# The bubble, in the 108 dp canvas scaled to S (safe zone is 21..87 dp: 0.194..0.806).
BX0, BY0, BX1, BY1 = 0.28, 0.30, 0.72, 0.63


def bubble_mask(dx=0.0, dy=0.0):
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([BX0 * S + dx, BY0 * S + dy, BX1 * S + dx, BY1 * S + dy], radius=0.10 * S, fill=255)
    # The tail, bottom left.
    d.polygon([(0.36 * S + dx, 0.59 * S + dy), (0.47 * S + dx, 0.62 * S + dy), (0.34 * S + dx, 0.72 * S + dy)], fill=255)
    return m


def spark(d, cx, cy, r, w, fill):
    pts = []
    for i in range(8):
        a = i * math.pi / 4 - math.pi / 2
        rr = r if i % 2 == 0 else w
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    d.polygon(pts, fill=fill)


def sparks(d, big, small):
    spark(d, 0.48 * S, 0.465 * S, 0.105 * S, 0.025 * S, big)
    spark(d, 0.60 * S, 0.385 * S, 0.042 * S, 0.011 * S, small)


def draw_object(dark: bool) -> Image.Image:
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shadow.putalpha(bubble_mask(8, 18).point(lambda v: v * (130 if dark else 70) // 255))
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(22)))
    grad = Image.new("RGBA", (S, S))
    gd = ImageDraw.Draw(grad)
    top, bot = (0xF5, 0xF4, 0xF2), (0xD6, 0xD3, 0xD1)
    for y in range(S):
        f = min(1.0, max(0.0, (y - BY0 * S) / ((0.72 - BY0) * S)))
        gd.line([(0, y), (S, y)], fill=tuple(round(top[i] + (bot[i] - top[i]) * f) for i in range(3)) + (255,))
    body = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    body.paste(grad, (0, 0), bubble_mask())
    if not dark:
        # A fine edge so the pale bubble stays visible on the light tile.
        edge = bubble_mask().filter(ImageFilter.MaxFilter(5))
        rim = Image.new("RGBA", (S, S), (0xA8, 0xA2, 0x9E, 255))
        rim.putalpha(edge)
        img.alpha_composite(rim)
    img.alpha_composite(body)
    sparks(ImageDraw.Draw(img), (0x44, 0x40, 0x3C, 255), (0x78, 0x71, 0x6C, 255))
    return img


def draw_mono() -> Image.Image:
    # Themed icons: the launcher tints the alpha. The bubble with the sparks cut out.
    m = bubble_mask()
    sparks(ImageDraw.Draw(m), 0, 0)
    img = Image.new("RGBA", (S, S), (255, 255, 255, 0))
    img.putalpha(m)
    return img


light, dark, mono = draw_object(False), draw_object(True), draw_mono()
for name, px in DENSITIES.items():
    for folder, im, fn in (
        (f"mipmap-{name}", light, "ic_launcher_object.webp"),
        (f"mipmap-night-{name}", dark, "ic_launcher_object.webp"),
        (f"mipmap-{name}", mono, "ic_launcher_object_mono.webp"),
    ):
        os.makedirs(os.path.join(RES, folder), exist_ok=True)
        im.resize((px, px), Image.LANCZOS).save(os.path.join(RES, folder, fn), "WEBP", lossless=True, quality=100)
print("icons written to", RES)

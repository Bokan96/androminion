"""
Makes the black around card pictures transparent and removes the white text at their bottom (illustrator and
copyright), so that only the card itself is left. The pictures keep their size.

    python tools/transparent_card_edges.py <source folder> <target folder> [names...]

The source and the target may be the same folder. Pictures already made transparent are skipped. Without names,
every .webp picture is done. Needs Pillow, numpy and scipy.

How it works, for each picture:
1. The text at the bottom. On an upright card it is in the black strip below the frame: the rows from the bottom up
   that have some black in them. Their grey and white pixels become black, coloured ones (the wooden posts, a coin)
   stay. On a wide card (Events and the like) the text is inside the frame, in a dark bar above its bottom line:
   that bar is filled with its own colour.
2. Dark pixels that are connected to the border of the picture, but only within a narrow band along the border,
   are the black around the card. The band keeps the dark frames of Night cards from being taken as well. In the
   strip at the bottom of an upright card everything dark goes, as the black there is lighter after upscaling.
3. The edge of what is left is softened, so that it doesn't look jagged.
"""
import argparse
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

DARK = 45                    # a pixel with all of red, green and blue below this is black
STRIP_DARK = 70              # the same in the strip at the bottom
SIDE, TOP, BOTTOM = 0.06, 0.035, 0.12   # the bands, as parts of the width and the height


def dark_share(brightness, y, left, right):
    return (brightness[y, left:right] < 60).mean()


def bottom_strip(brightness, h, w):
    """@return the first row of the black strip below the frame of an upright card"""
    left, right = int(w * 0.06), int(w * 0.94)
    y = h - 1
    while y > h * (1 - BOTTOM) and dark_share(brightness, y, left, right) >= 0.12:
        y -= 1
    return y + 1


def hide_text(rgb):
    """Step 1, see above. @return the first row of the strip of an upright card, or the height of a wide one"""
    h, w = rgb.shape[:2]
    brightness = rgb.max(axis=2)
    neutral = (rgb.max(axis=2) - rgb.min(axis=2)) < 45
    if h > w:
        strip = bottom_strip(brightness, h, w)
        light = neutral[strip:] & (brightness[strip:] >= DARK)
        rgb[strip:][light] = 0
        return strip
    left, right = int(w * 0.08), int(w * 0.92)
    # In the lowest rows, those with some dark pixels (but not the black around the card) are the bar with the text
    low = range(int(h * 0.945), h)
    bar = [y for y in low if 0.1 <= dark_share(brightness, y, left, right) <= 0.8]
    if len(bar) < 3:
        return h
    for y in range(min(bar) - 1, max(bar) + 2):
        if y >= h or dark_share(brightness, y, left, right) > 0.8 or dark_share(brightness, y, left, right) < 0.04:
            continue
        # the bar holds nothing but the text: it gets its own colour, from the ornament on the left to the one on the right
        level = np.percentile(brightness[y, left:right], 40)
        rgb[y, int(w * 0.04):int(w * 0.96)] = np.median(rgb[y, left:right][brightness[y, left:right] <= level], axis=0)
    return h


def transparent(image):
    """@return the picture with transparency, or None if it doesn't have the black around it"""
    rgb = np.asarray(image.convert("RGB")).astype(np.int16).copy()
    h, w = rgb.shape[:2]
    strip = hide_text(rgb)
    side, top = int(w * SIDE * (0.6 if w > h else 1)), int(h * TOP)
    band = np.zeros((h, w), bool)
    band[:, :side] = band[:, w - side:] = True
    band[:top, :] = True
    band[strip:, :] = True
    brightness = rgb.max(axis=2)
    dark = brightness < DARK
    dark[strip:] = brightness[strip:] < STRIP_DARK

    # 2. The black connected to the border, within the band
    labels, count = ndimage.label(dark & band)
    border = np.zeros((h, w), bool)
    border[0, :] = border[-1, :] = border[:, 0] = border[:, -1] = True
    touching = np.unique(labels[border & (labels > 0)])
    background = np.isin(labels, touching[touching > 0])
    if background.mean() < 0.005:
        return None

    # Specks left in the strip, not connected to the card
    if strip < h:
        labels, count = ndimage.label(~background & (np.arange(h)[:, None] >= strip))
        if count:
            sizes = ndimage.sum(np.ones((h, w)), labels, range(1, count + 1))
            upper = set(np.unique(labels[strip, :])) - {0}
            background |= np.isin(labels, [i + 1 for i, s in enumerate(sizes) if s < 60 and i + 1 not in upper])

    # 3. Soft edges: pixels next to the card fade with how dark they are
    alpha = np.where(background, 0, 255).astype(np.float32)
    edge = background & ndimage.binary_dilation(~background, iterations=1)
    alpha[edge] = np.clip((brightness[edge] - 8) / (DARK - 8), 0, 1) * 200
    alpha = ndimage.gaussian_filter(alpha, 0.6)
    alpha[~background] = 255

    rgba = np.dstack([rgb.astype(np.uint8), alpha.astype(np.uint8)])
    return Image.fromarray(rgba, "RGBA")


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("source")
    parser.add_argument("target")
    parser.add_argument("names", nargs="*", help="only these pictures, e.g. Village")
    parser.add_argument("--quality", type=int, default=82)
    args = parser.parse_args()
    os.makedirs(args.target, exist_ok=True)
    files = sorted(f for f in os.listdir(args.source) if f.lower().endswith(".webp"))
    if args.names:
        wanted = {n.lower() for n in args.names}
        files = [f for f in files if os.path.splitext(f)[0].lower() in wanted]
    done = skipped = 0
    for name in files:
        image = Image.open(os.path.join(args.source, name))
        if image.mode == "RGBA" and np.asarray(image)[..., 3].min() < 255:
            skipped += 1  # already done
            continue
        result = transparent(image)
        if result is None:
            skipped += 1
            continue
        result.save(os.path.join(args.target, name), "WEBP", quality=args.quality, alpha_quality=90, method=6)
        done += 1
    print("done", done, "skipped", skipped)


if __name__ == "__main__":
    sys.exit(main())

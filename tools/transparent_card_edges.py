"""
Makes the black around card pictures transparent and removes the white text at their bottom (illustrator and
copyright), so that only the card itself is left. The pictures keep their size.

    python tools/transparent_card_edges.py <source folder> <target folder> [names...]

The source and the target may be the same folder. Pictures already made transparent are skipped, and pictures
without black around them are copied as they are. Without names, every .jpg and .webp picture is done; the
results are .webp. Needs Pillow, numpy and scipy (tools/requirements.txt). To redo the pictures, run it from a copy of the untouched ones.

How it works, for each picture:
1. The text at the bottom. On an upright card it is in the black strip below the frame: the rows from the bottom up
   that have some black in them. Their grey and white pixels become black, coloured ones (the wooden posts, a coin)
   stay. On a wide card (Events and the like) the text is inside the frame, in a dark bar above its bottom line:
   that bar is filled with its own colour. Some pictures of wide cards have black below the frame too, such as those
   from saved wiki pages: there that black goes, and the bar keeps its text.
2. Dark pixels that are connected to the border of the picture, but only within a narrow band along the border,
   are the black around the card. The band keeps the dark frames of Night cards from being taken as well. Dark
   pixels that are warm (clearly more red than blue) are the wooden posts at the sides and stay, unless they are
   nearly black; the dark navy around Night cards goes. In the strip at the bottom of an upright card the limit for
   dark is higher, as the black there is lighter after upscaling.
3. The outline of what is left is smoothed: loose specks go, the card keeps a pixel of margin around the posts,
   small notches are filled and the outline is rounded. Wide cards have no posts, there only the specks go, as
   filling the notches would leave dark blobs between their ornaments. Then the edge is softened.
"""
import argparse
import os
import shutil
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image
from scipy import ndimage

DARK = 48                    # a pixel with all of red, green and blue below this is dark (the navy reaches 46)
STRIP_DARK = 70              # the same in the strip at the bottom
BLACK = 10                   # below this a pixel is black, whatever its colour
WARM = 12                    # a dark pixel whose red is this much above its blue is part of a wooden post
SIDE, TOP, BOTTOM = 0.06, 0.035, 0.12   # the bands, as parts of the width and the height
# The smoothing of the outline, see smooth(): margin and notches (in pixels), rounding (blur radius)
UPRIGHT_SMOOTHING = (1, 2, 1.2)
WIDE_SMOOTHING = (0, 0, 1.0)
MIN_PART = 80                # parts of the card smaller than this, not connected to it, are specks


def dark_share(brightness, y, left, right):
    return (brightness[y, left:right] < 60).mean()


def bottom_strip(brightness, h, w):
    """@return the first row of the black strip below the frame of an upright card"""
    left, right = int(w * 0.06), int(w * 0.94)
    y = h - 1
    while y > h * (1 - BOTTOM) and dark_share(brightness, y, left, right) >= 0.12:
        y -= 1
    return y + 1


def black_below(brightness, h, w):
    """@return the first of the black rows below the frame of a wide card, or h if there are none"""
    y = h
    while y > h * (1 - BOTTOM) and (brightness[y - 1, int(w * 0.08):int(w * 0.92)] < DARK).mean() >= 0.98:
        y -= 1
    return y if h - y >= 2 else h


def hide_text(rgb):
    """Step 1, see above. @return the first row of the black strip at the bottom, or the height if there is none"""
    h, w = rgb.shape[:2]
    brightness = rgb.max(axis=2)
    neutral = (rgb.max(axis=2) - rgb.min(axis=2)) < 45
    if h > w:
        strip = bottom_strip(brightness, h, w)
        light = neutral[strip:] & (brightness[strip:] >= DARK)
        rgb[strip:][light] = 0
        return strip
    below = black_below(brightness, h, w)
    if below < h:
        return below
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


def disk(radius):
    y, x = np.ogrid[-radius:radius + 1, -radius:radius + 1]
    return x * x + y * y <= radius * radius + radius


def smooth(rgb, card, band, margin, notches, rounding):
    """Step 3, see above. @param card where the card is, @return the alpha channel"""
    h, w = card.shape
    labels, count = ndimage.label(card)
    if count > 1:
        sizes = ndimage.sum(np.ones((h, w)), labels, range(1, count + 1))
        card = np.isin(labels, [i + 1 for i, s in enumerate(sizes) if s >= MIN_PART])
    if margin:
        bluish = (rgb[..., 2] - rgb[..., 0]) > 15   # not into the navy around Night cards
        card |= ndimage.binary_dilation(card, disk(margin)) & ~bluish
    if notches:
        pad = notches + 1
        card = ndimage.binary_closing(np.pad(card, pad, mode="edge"), disk(notches))[pad:-pad, pad:-pad]
    if rounding:
        # blurred and cut again, only in the band: the rest is the card anyway
        card = np.where(band, ndimage.gaussian_filter(card.astype(np.float32), rounding) >= 0.5, card)
    alpha = ndimage.gaussian_filter(card.astype(np.float32), 0.7) * 255
    alpha[card & ~ndimage.binary_dilation(~card, iterations=1)] = 255
    return np.clip(alpha, 0, 255).astype(np.uint8)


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
    warm = (rgb[..., 0] - rgb[..., 2]) >= WARM
    dark = (brightness < BLACK) | ((brightness < DARK) & ~warm)
    dark[strip:] = ((brightness < BLACK) | ((brightness < STRIP_DARK) & (~warm | (w > h))))[strip:]

    # 2. The black connected to the border, within the band
    labels, count = ndimage.label(dark & band)
    border = np.zeros((h, w), bool)
    border[0, :] = border[-1, :] = border[:, 0] = border[:, -1] = True
    touching = np.unique(labels[border & (labels > 0)])
    background = np.isin(labels, touching[touching > 0])
    if background.mean() < 0.005:
        return None

    alpha = smooth(rgb, ~background, band, *(WIDE_SMOOTHING if w > h else UPRIGHT_SMOOTHING))
    return Image.fromarray(np.dstack([rgb.astype(np.uint8), alpha]), "RGBA")


def convert(name, source, target, quality):
    """One picture. @return whether it was made transparent"""
    with Image.open(os.path.join(source, name)) as image:
        if image.mode == "RGBA" and np.asarray(image)[..., 3].min() < 255:
            return False  # already done
        result = transparent(image)
    if result is None:
        if os.path.abspath(source) != os.path.abspath(target):
            shutil.copyfile(os.path.join(source, name), os.path.join(target, name))  # as it is
        return False
    result.save(os.path.join(target, os.path.splitext(name)[0] + ".webp"), "WEBP", quality=quality, alpha_quality=90, method=6)
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("source")
    parser.add_argument("target")
    parser.add_argument("names", nargs="*", help="only these pictures, e.g. Village")
    parser.add_argument("--quality", type=int, default=82)
    args = parser.parse_args()
    os.makedirs(args.target, exist_ok=True)
    files = sorted(f for f in os.listdir(args.source) if f.lower().endswith((".jpg", ".webp")))
    # Of a card with both, the .webp is taken: when source and target are the same folder, it was made from the .jpg
    done = {os.path.splitext(f)[0].lower() for f in files if f.lower().endswith(".webp")}
    files = [f for f in files if f.lower().endswith(".webp") or os.path.splitext(f)[0].lower() not in done]
    if args.names:
        wanted = {n.lower() for n in args.names}
        files = [f for f in files if os.path.splitext(f)[0].lower() in wanted]
    count = len(files)
    with ProcessPoolExecutor(max(1, min(6, (os.cpu_count() or 2) // 2))) as pool:
        results = list(pool.map(convert, files, [args.source] * count, [args.target] * count, [args.quality] * count,
                                chunksize=8))
    print("done", sum(results), "skipped", count - sum(results))


if __name__ == "__main__":
    sys.exit(main())

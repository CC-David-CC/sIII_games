"""Check the flat title and subtitle against the actual menu sky. Requires Pillow."""
from collections import Counter
from pathlib import Path
from sys import argv

from PIL import Image


def luminance(rgb):
    def linear(c):
        t = c / 255
        return t / 12.92 if t <= 0.04045 else ((t + .055) / 1.055) ** 2.4

    return sum(linear(c) * k for c, k in zip(rgb, (.2126, .7152, .0722)))


def check(path):
    with Image.open(path) as img:
        assert img.size == (720, 1280), path
        rgb = img.convert("RGB")
    for name, y, height in (("title", 54, 50), ("subtitle", 137, 25)):
        # The center rows have solid glyph interiors. Sample the background
        # beside the lettering on each row to account for the sky gradient.
        ratios = []
        for line in range(y, y + height):
            field = rgb.getpixel((80, line))
            row = Counter(rgb.getpixel((x, line)) for x in range(96, 624))
            row.pop(field, None)
            if not row or row.most_common(1)[0][1] < 20:
                continue
            text = row.most_common(1)[0][0]
            lo, hi = sorted(map(luminance, (text, field)))
            ratios.append((hi + .05) / (lo + .05))
        assert len(ratios) >= height * .7, (path, name, "cannot identify lettering")
        print(path.name, name, round(min(ratios), 2))
        if min(ratios) < 4.5:
            raise ValueError(f"Low {name} contrast on {path.name}")


if __name__ == "__main__":
    if len(argv) < 2:
        raise SystemExit("Supply one or more 720 x 1280 course menu captures")
    for filename in argv[1:]:
        check(Path(filename))

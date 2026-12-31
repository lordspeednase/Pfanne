#!/usr/bin/env python3
"""Reads a Pfanne report from a photo of its QR code (Report.kt), or from the code's text.

    pip install zxing-cpp pillow
    tools/protokoll.py foto.jpg
    tools/protokoll.py 'PFANNE1:...'
"""
import sys
import zlib

PREFIX = "PFANNE1:"
DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"
MAX_TEXT = 1_000_000


def base45(text):
    out = bytearray()
    for i in range(0, len(text), 3):
        chunk = text[i:i + 3]
        n = sum(DIGITS.index(c) * 45 ** k for k, c in enumerate(chunk))
        out += n.to_bytes(len(chunk) - 1, "big")
    return bytes(out)


def unpack(code):
    if not code.startswith(PREFIX):
        raise ValueError("not a Pfanne report")
    return zlib.decompressobj().decompress(base45(code[len(PREFIX):]), MAX_TEXT).decode()


def codes(path):
    import zxingcpp
    from PIL import Image, ImageOps
    image = ImageOps.exif_transpose(Image.open(path)).convert("L")
    # A phone's photo of a screen shows its pixel grid: a smaller copy blurs that away.
    for longest in (max(image.size), 3000, 2200, 1600, 1200):
        copy = image.copy()
        copy.thumbnail((longest, longest), Image.LANCZOS)
        found = [r.text for r in zxingcpp.read_barcodes(copy) if r.text.startswith(PREFIX)]
        if found:
            return found
    return []


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    found = [sys.argv[1]] if sys.argv[1].startswith(PREFIX) else codes(sys.argv[1])
    if not found:
        sys.exit("No Pfanne code found in the photo.")
    for code in found:
        print(unpack(code))

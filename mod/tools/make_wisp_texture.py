#!/usr/bin/env python3
"""Draws the Wisp texture (our own design, flat colours). Run from mod/: python tools/make_wisp_texture.py"""
import pathlib
import struct
import zlib

SIZE = 64
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/tinkerwisp/textures/entity/wisp.png"

pixels = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]


def rect(x, y, w, h, colour):
    for j in range(y, y + h):
        for i in range(x, x + w):
            pixels[j][i] = colour


def box(u, v, w, h, d, top, side, bottom):
    """Colours the unfolded faces of a w*h*d cube whose texture starts at (u, v)."""
    rect(u + d, v, w, d, top)
    rect(u + d + w, v, w, d, bottom)
    rect(u, v + d, 2 * (w + d), h, side)


BODY = (150, 232, 228, 255)
BODY_TOP = (188, 245, 240, 255)
BODY_LOW = (112, 204, 210, 255)
EYE = (34, 48, 84, 255)
SHINE = (255, 255, 255, 255)
CHEEK = (255, 158, 170, 255)
GLOW = (180, 250, 255, 46)
WING = (232, 252, 255, 215)
TAIL = (112, 204, 210, 255)

box(0, 0, 8, 8, 8, BODY_TOP, BODY, BODY_LOW)
# The face, on the front of the body: (8, 8) to (16, 16).
for x in (9, 13):
    rect(x, 10, 2, 3, EYE)
    rect(x, 10, 1, 1, SHINE)
rect(8, 13, 1, 1, CHEEK)
rect(15, 13, 1, 1, CHEEK)
rect(11, 14, 2, 1, EYE)
rect(10, 13, 1, 1, EYE)
rect(13, 13, 1, 1, EYE)

box(0, 16, 10, 10, 10, GLOW, GLOW, GLOW)
box(40, 0, 5, 4, 1, WING, WING, WING)
box(40, 8, 2, 2, 3, TAIL, TAIL, TAIL)


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


raw = b"".join(b"\x00" + bytes(c for p in row for c in p) for row in pixels)
png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
       + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
OUT.parent.mkdir(parents=True, exist_ok=True)
OUT.write_bytes(png)
print(OUT, len(png), "bytes")

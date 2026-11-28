#!/usr/bin/env python3
"""Draws the app's launcher tile (banner) and icon as PNGs. No dependencies.

    python3 tools/make_art.py
"""
import os, struct, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT = {  # 5x7 pixel letters
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "X": ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
    "L": ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "Y": ["10001", "10001", "01010", "00100", "00100", "00100", "00100"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "V": ["10001", "10001", "10001", "10001", "10001", "01010", "00100"],
    " ": ["000"] * 7,
}
NAVY, BLUE, GOLD, CREAM, RED = (16, 24, 48), (27, 42, 107), (255, 197, 61), (255, 244, 214), (230, 72, 60)


def canvas(w, h, c):
    return [[c] * w for _ in range(h)]


def rect(img, x0, y0, x1, y1, c, r=0):
    for y in range(max(0, y0), min(len(img), y1)):
        for x in range(max(0, x0), min(len(img[0]), x1)):
            dx = max(x0 + r - x, 0, x - (x1 - 1 - r))
            dy = max(y0 + r - y, 0, y - (y1 - 1 - r))
            if dx * dx + dy * dy <= r * r:
                img[y][x] = c


def text(img, s, x, y, scale, c):
    for ch in s:
        g = FONT[ch]
        for gy, row in enumerate(g):
            for gx, bit in enumerate(row):
                if bit == "1":
                    rect(img, x + gx * scale, y + gy * scale, x + (gx + 1) * scale, y + (gy + 1) * scale, c)
        x += (len(g[0]) + 1) * scale


def width(s, scale):
    return sum((len(FONT[ch][0]) + 1) * scale for ch in s) - scale


def tv(img, x, y, w, h):
    """A little retro TV set: cabinet, screen with colour bars, rabbit-ear antenna."""
    for i in range(h // 4):  # antenna
        rect(img, x + w // 2 - i // 2 - 2, y - i, x + w // 2 - i // 2 + 1, y - i + 2, CREAM)
        rect(img, x + w // 2 + i // 2 - 1, y - i, x + w // 2 + i // 2 + 2, y - i + 2, CREAM)
    rect(img, x, y, x + w, y + h, GOLD, r=max(3, w // 12))
    m = max(3, w // 10)
    rect(img, x + m, y + m, x + w - m, y + h - m, NAVY, r=max(2, w // 20))
    bars = [(235, 235, 235), (240, 220, 40), (40, 210, 220), (40, 200, 60), (220, 40, 200), RED, (40, 60, 220)]
    sx0, sx1, sy0, sy1 = x + m * 2, x + w - m * 2, y + m * 2, y + h - m * 2
    bw = (sx1 - sx0) / len(bars)
    for i, c in enumerate(bars):
        rect(img, int(sx0 + i * bw), sy0, int(sx0 + (i + 1) * bw), sy1, c)


def png(img, path):
    h, w = len(img), len(img[0])
    raw = b"".join(b"\x00" + bytes(v for px in row for v in px) for row in img)
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) \
        + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "wb").write(data)


# Banner 320x180 (Android TV launcher tile)
b = canvas(320, 180, BLUE)
rect(b, 6, 6, 314, 174, NAVY, r=14)
tv(b, 22, 62, 96, 76)
text(b, "OXLEY", 136, 52, 6, CREAM)
text(b, "TV", 136, 108, 6, GOLD)
png(b, os.path.join(ROOT, "app", "res", "drawable-xhdpi", "banner.png"))

# Icon 192x192
i = canvas(192, 192, BLUE)
rect(i, 0, 0, 192, 192, NAVY, r=36)
tv(i, 36, 70, 120, 92)
text(i, "TV", 96 - width("TV", 5) // 2, 18, 5, GOLD)
png(i, os.path.join(ROOT, "app", "res", "drawable-xhdpi", "icon.png"))
print("Wrote app/res/drawable-xhdpi/banner.png and icon.png")

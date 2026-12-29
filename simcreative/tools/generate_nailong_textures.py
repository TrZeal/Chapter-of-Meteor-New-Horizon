"""Repaints all 9 Nailong / Naidou controller textures in authentic Minecraft 1.14+ Jappa soft vanilla style:
- Soft chiseled slate-amethyst masonry (inspired by vanilla deepslate / tuff / lodestone / crying_obsidian)
  with directional top-left warm lighting and cool shadow bevels (ZERO pure-black outer borders).
- Muted brushed champagne-gold trims matching vanilla gold_block / gilded_blackstone softness.
- Soft multi-stop luminous cores (warm amber for Chubby Nailong, soft amethyst for Muscular Nailong,
  gentle jade-emerald for Naidou) with smooth pixel anti-aliasing.

Writes directly to both the modpack repository and the active game instance kubejs/assets/cmnh/textures/block/.
"""
import math
import struct
import zlib
from pathlib import Path

REPO_DIR = Path("/mnt/d/MC/串子服务器/Chapter-of-Meteor-New-Horizon/kubejs/assets/cmnh/textures/block")
INST_DIR = Path("/mnt/d/MC/串子服务器/Chapter Of Meteor：New Horizon/versions/Chapter Of Meteor：New Horizon/kubejs/assets/cmnh/textures/block")

# ── Soft Vanilla Chiseled Slate-Amethyst Masonry Palette ──
S_HI    = (92, 84, 114, 255)
S_LIGHT = (76, 68, 96, 255)
S_MID   = (62, 56, 80, 255)
S_DARK  = (50, 44, 66, 255)
S_DEEP  = (39, 34, 53, 255)

# ── Soft Vanilla Brushed Champagne-Gold Palette ──
G_SHINE  = (248, 236, 184, 255)
G_LIGHT  = (232, 206, 128, 255)
G_MID    = (206, 172, 92, 255)
G_SHADOW = (170, 134, 64, 255)
G_DEEP   = (132, 100, 46, 255)

# ── Soft Core Glow Palettes (deep, mid, bright, core) ──
AMBER  = ((174, 114, 42, 255), (222, 166, 68, 255), (246, 214, 118, 255), (255, 245, 206, 255))
VIOLET = ((108, 66, 166, 255), (154, 102, 214, 255), (204, 158, 246, 255), (244, 228, 255, 255))
JADE   = ((54, 134, 96, 255),  (88, 186, 134, 255), (150, 228, 178, 255), (226, 252, 236, 255))

SOFT_SLATE_16 = [
    "HLLLLMMMMMMLLLLM",
    "LMMDDDDMMLLLLMMD",
    "LMDMMMMMMLLMMDDD",
    "MMMLHHLLLLMMDDDD",
    "MMLHHHLLLLMMMDDM",
    "MLLHHLLMMMMMMMDM",
    "MLLLLMMMMDDDDMMM",
    "LMDDDDMMMDDMMMMM",
    "MMDDDDMMMMLLLLMM",
    "MMMDDMMMLLHHLLMM",
    "LLMMMMMLLHHHLLMD",
    "LLLMMMMMLLHLLMDD",
    "LMMMMDDDDMMMMDDD",
    "LMDDDDDDMMMMMDDD",
    "MMDDDDMMMMMLLLMD",
    "MDMMMMMLLLLMMMDD",
]


class Canvas:
    def __init__(self, w=16, h=16, fill=S_MID):
        self.w = w
        self.h = h
        self.rows = [[fill for _ in range(w)] for _ in range(h)]

    def __setitem__(self, xy, color):
        x, y = xy
        if 0 <= x < self.w and 0 <= y < self.h:
            self.rows[y][x] = color

    def __getitem__(self, xy):
        x, y = xy
        return self.rows[y][x]


def _png_chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)


def write_png(path, canvas):
    raw = bytearray()
    for row in canvas.rows:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))
    ihdr = struct.pack(">IIBBBBB", canvas.w, canvas.h, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + _png_chunk(b"IHDR", ihdr)
        + _png_chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + _png_chunk(b"IEND", b"")
    )
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def save_both(canvas, name):
    write_png(REPO_DIR / f"{name}.png", canvas)
    if INST_DIR.exists():
        write_png(INST_DIR / f"{name}.png", canvas)


def slate_base(seed=0):
    c = Canvas(16, 16, S_MID)
    pal = {"H": S_HI, "L": S_LIGHT, "M": S_MID, "D": S_DARK}
    ox = (seed * 5) % 16
    oy = (seed * 3) % 16
    for y in range(16):
        row = SOFT_SLATE_16[(y + oy) % 16]
        for x in range(16):
            c[x, y] = pal[row[(x + ox) % 16]]
    return c


def bevel(c, hi, lo, inset=0):
    a, b = inset, 15 - inset
    for i in range(a, b + 1):
        c[i, a] = hi
        c[i, b] = lo
    for i in range(a + 1, b):
        c[a, i] = hi
        c[b, i] = lo


def draw_gold_corners(c, inset=1):
    a, b = inset, 15 - inset
    # Soft stepped gold corner brackets (restrained, vanilla-like rather than full solid box)
    for dx, dy in ((0, 0), (1, 0), (0, 1)):
        c[a + dx, a + dy] = G_SHINE if (dx == 0 and dy == 0) else G_LIGHT
        c[b - dx, a + dy] = G_LIGHT if (dx == 0 and dy == 0) else G_MID
        c[a + dx, b - dy] = G_MID
        c[b - dx, b - dy] = G_DEEP if (dx == 0 and dy == 0) else G_SHADOW


def make_front(core_pal, motif, seed):
    deep, mid, bright, core = core_pal
    c = slate_base(seed)
    bevel(c, S_HI, S_DEEP, 0)
    # Restrained gilded stone framing on edges + carved recessed chamber
    for i in range(3, 13):
        c[i, 1] = G_LIGHT if i < 9 else G_MID
        c[i, 14] = G_SHADOW if i > 6 else G_MID
        c[1, i] = G_LIGHT if i < 9 else G_MID
        c[14, i] = G_SHADOW if i > 6 else G_MID
    draw_gold_corners(c, 1)

    # Recessed arcane socket (x=3..12, y=3..12) with soft shadow top-left & catchlight bottom-right
    for y in range(3, 13):
        for x in range(3, 13):
            c[x, y] = S_DEEP if (x in (3, 12) or y in (3, 12)) else S_DARK
    for i in range(3, 13):
        c[i, 12] = S_LIGHT
        c[12, i] = S_LIGHT

    if motif == "sun":
        # Chubby Nailong: soft glowing warm sun orb + 4 tiny amethyst studs
        for y in range(4, 12):
            for x in range(4, 12):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 1.35:
                    c[x, y] = core
                elif d < 2.55:
                    c[x, y] = bright
                elif d < 3.65:
                    c[x, y] = mid
                elif d < 4.4:
                    c[x, y] = deep
        for sx, sy in ((4, 4), (11, 4), (4, 11), (11, 11)):
            c[sx, sy] = VIOLET[2]
        c[6, 6] = core
    elif motif == "star":
        # Muscular Nailong: soft 4-point amethyst authority star + subtle gold side clasps
        for y in range(4, 12):
            for x in range(4, 12):
                dx = abs(x - 7.5)
                dy = abs(y - 7.5)
                d = dx + dy
                if d <= 1.5:
                    c[x, y] = core
                elif d <= 2.9:
                    c[x, y] = bright
                elif d <= 4.3:
                    c[x, y] = mid
                elif d <= 5.2 and (dx < 2.0 or dy < 2.0):
                    c[x, y] = deep
        c[3, 7] = G_LIGHT
        c[3, 8] = G_MID
        c[12, 7] = G_MID
        c[12, 8] = G_SHADOW
    elif motif == "bean":
        # Naidou Core: soft emerald-jade learning chamber + twin subtle gold rails
        for y in range(4, 12):
            for x in range(5, 11):
                d = math.hypot((x - 7.5) * 1.15, (y - 7.5) * 0.85)
                if d < 1.35:
                    c[x, y] = core
                elif d < 2.5:
                    c[x, y] = bright
                elif d < 3.5:
                    c[x, y] = mid
                else:
                    c[x, y] = deep
        for y in range(5, 11):
            c[4, y] = G_LIGHT if y < 8 else G_MID
            c[11, y] = G_MID if y < 8 else G_SHADOW
        c[4, 4] = VIOLET[2]
        c[11, 4] = VIOLET[2]
        c[4, 11] = VIOLET[1]
        c[11, 11] = VIOLET[1]

    # Subtle status indicator bar at bottom center
    c[6, 13] = mid
    c[7, 13] = bright
    c[8, 13] = bright
    c[9, 13] = mid
    return c


def make_top(core_pal, seed):
    deep, mid, bright, core = core_pal
    c = slate_base(seed)
    bevel(c, S_HI, S_DEEP, 0)
    draw_gold_corners(c, 1)
    bevel(c, S_DEEP, S_HI, 3)
    # Soft recessed octagonal gold compass inlay
    for i in range(4, 12):
        c[i, 4] = G_LIGHT if i < 8 else G_MID
        c[i, 11] = G_SHADOW if i > 7 else G_MID
        c[4, i] = G_LIGHT if i < 8 else G_MID
        c[11, i] = G_SHADOW if i > 7 else G_MID
    for y in range(5, 11):
        for x in range(5, 11):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 1.3:
                c[x, y] = core
            elif d < 2.2:
                c[x, y] = bright
            elif d < 3.0:
                c[x, y] = mid
            else:
                c[x, y] = deep
    return c


def make_side():
    c = slate_base(seed=7)
    bevel(c, S_HI, S_DEEP, 0)
    # Soft top/bottom gilded cornice strips
    for x in range(1, 15):
        c[x, 2] = G_LIGHT if x < 9 else G_MID
        c[x, 3] = S_DEEP
        c[x, 12] = S_HI
        c[x, 13] = G_MID if x < 8 else G_SHADOW
    # Recessed vertical pilasters + central gentle amethyst conduit window
    for y in range(5, 11):
        c[4, y] = G_MID
        c[5, y] = S_DEEP
        c[10, y] = S_HI
        c[11, y] = G_SHADOW
        for x in (6, 9):
            c[x, y] = S_DARK
        for x in (7, 8):
            c[x, y] = VIOLET[1] if y in (5, 10) else VIOLET[2]
    c[7, 7] = VIOLET[3]
    c[8, 8] = VIOLET[3]
    return c


def make_back():
    c = slate_base(seed=9)
    bevel(c, S_HI, S_DEEP, 0)
    draw_gold_corners(c, 1)
    bevel(c, S_DEEP, S_HI, 3)
    # Subtle inlaid brass square + soft amethyst center stone
    for i in range(5, 11):
        c[i, 5] = G_MID
        c[i, 10] = G_SHADOW
        c[5, i] = G_MID
        c[10, i] = G_SHADOW
    for y in range(6, 10):
        for x in range(6, 10):
            c[x, y] = S_DEEP
    c[7, 7] = VIOLET[2]
    c[8, 7] = VIOLET[1]
    c[7, 8] = VIOLET[1]
    c[8, 8] = VIOLET[2]
    return c


def make_bottom():
    c = slate_base(seed=11)
    bevel(c, S_LIGHT, S_DEEP, 0)
    draw_gold_corners(c, 1)
    bevel(c, S_DEEP, S_LIGHT, 3)
    for x in (7, 8):
        for y in (6, 7, 8, 9):
            c[x, y] = G_SHADOW if y > 7 else G_MID
    for y in (7, 8):
        for x in (6, 9):
            c[x, y] = G_SHADOW if x > 7 else G_MID
    return c


def main():
    save_both(make_front(AMBER, "sun", 1), "chubby_nailong_front")
    save_both(make_top(AMBER, 2), "chubby_nailong_top")
    save_both(make_front(VIOLET, "star", 3), "muscular_nailong_front")
    save_both(make_top(VIOLET, 4), "muscular_nailong_top")
    save_both(make_front(JADE, "bean", 5), "naidou_front")
    save_both(make_top(JADE, 6), "naidou_top")
    save_both(make_side(), "nailong_arcane_side")
    save_both(make_back(), "nailong_arcane_back")
    save_both(make_bottom(), "nailong_arcane_bottom")
    print("Generated 9 soft vanilla Jappa-style Nailong/Naidou textures (synced to repo + instance).")


if __name__ == "__main__":
    main()

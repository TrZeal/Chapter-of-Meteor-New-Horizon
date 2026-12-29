"""Generates soft vanilla Jappa-style pixel art textures for the Astral Domains (星穹秘境)
blocks, 3D Genshin-style white temple gate, and five-tier Domain Keys in CMNHcore.

Design principles (Minecraft 1.14+ Jappa vanilla aesthetic):
- Soft, low-noise organic shading with gentle hue-shifted value ramps (no harsh pure-black borders,
  no periodic XOR dot grids, no flat high-contrast stripes).
- Seamless 16x16 world-tiled marble & brushed champagne-gold textures for the 3D Domain Gate so
  every architectural surface maintains authentic 16px-per-block Minecraft texel density.
- Dedicated 32x64 (1:2 aspect) sculpted white-quartz door leaf texture whose inner edge forms
  half of a unified Genshin circular rose-star medallion when left & right leaves meet.
- Strictly distinct front/side/back/top/bottom faces for both domain_gate and domain_pylon.
"""
import math
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "simcreative"
BLOCK_DIR = ASSETS / "textures" / "block"
ITEM_DIR = ASSETS / "textures" / "item"
MISC_DIR = ASSETS / "textures" / "misc"

TRANSPARENT = (0, 0, 0, 0)

# ── Soft Vanilla Quartz / Calcite Alabaster Palette (gentle warm ivory ramp, ~16% total contrast) ──
Q_HIGH   = (246, 243, 236, 255)  # soft cream highlight
Q_LIGHT  = (238, 234, 226, 255)  # main warm quartz
Q_MID    = (228, 223, 214, 255)  # gentle body tone
Q_VEIN   = (216, 210, 200, 255)  # soft calcite grain / shading
Q_SHADOW = (199, 193, 184, 255)  # recessed groove shadow
Q_DEEP   = (178, 173, 166, 255)  # deepest carve line (warm stone-grey, NEVER black)

# ── Soft Vanilla Brushed Champagne-Gold Palette (warm hue-shifted, matching vanilla gold_block) ──
G_SHINE  = (249, 238, 188, 255)
G_LIGHT  = (235, 211, 134, 255)
G_MID    = (212, 178, 94, 255)
G_SHADOW = (178, 139, 64, 255)
G_DEEP   = (142, 106, 48, 255)

# ── Soft Vanilla Chiseled Slate-Amethyst Stone Palette (for Pylon; inspired by tuff/deepslate/obsidian) ──
S_HILITE = (88, 80, 110, 255)
S_LIGHT  = (72, 65, 92, 255)
S_MID    = (59, 53, 77, 255)
S_DARK   = (48, 42, 64, 255)
S_DEEP   = (37, 32, 51, 255)

# ── Soft Luminous Crystal Palettes ──
C_DEEP   = (74, 118, 178, 255)
C_MID    = (114, 178, 228, 255)
C_BRIGHT = (174, 224, 248, 255)
C_CORE   = (236, 248, 255, 255)

D_DEEP   = (72, 56, 102, 255)
D_MID    = (106, 84, 146, 255)
D_BRIGHT = (148, 122, 192, 255)
D_CORE   = (204, 186, 232, 255)


class Canvas:
    def __init__(self, w=16, h=16, fill=Q_MID):
        self.w = w
        self.h = h
        self.rows = [[fill for _ in range(w)] for _ in range(h)]

    def load(self):
        return self

    def __setitem__(self, xy, color):
        x, y = xy
        if 0 <= x < self.w and 0 <= y < self.h:
            self.rows[y][x] = color

    def __getitem__(self, xy):
        x, y = xy
        return self.rows[y][x]


def _png_chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)


def write_png_rgba(path, canvas):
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
    path.write_bytes(png)


def save_png(img, directory, name):
    directory.mkdir(parents=True, exist_ok=True)
    write_png_rgba(directory / f"{name}.png", img)


def blend(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (
        int(round(c1[0] + (c2[0] - c1[0]) * t)),
        int(round(c1[1] + (c2[1] - c1[1]) * t)),
        int(round(c1[2] + (c2[2] - c1[2]) * t)),
        int(round(c1[3] + (c2[3] - c1[3]) * t)),
    )


def paint_grid(canvas, rows, palette):
    for y, line in enumerate(rows):
        for x, ch in enumerate(line):
            if ch in palette:
                canvas[x, y] = palette[ch]


# Hand-crafted 16x16 seamless Jappa-style soft alabaster/quartz tile (zero hard edges, organic calcite clouds)
SEAMLESS_MARBLE_16 = [
    "HHLLMMLLHHHLLMMM",
    "HLLLMMVMLHHLLMMV",
    "LLMMMVVMMLLLMMMV",
    "LMVVMMMMMLLLMVMM",
    "LMMLLHHHLLMMVVML",
    "MMLLHHHHLLMMMVLL",
    "MMLHHLLMMLLMMLLH",
    "VMLHLLMMVMLMLLHH",
    "VMMLLMMVVMMMLLHH",
    "MMLLMMVVMMLLLHLL",
    "MLLHHLLMMLLHLLMM",
    "LLHHHLLMMLLLLMVM",
    "LHHLLMMMVMMLLMVV",
    "LLMMMVVVMMMLLMMM",
    "LMMMVVMMLLHHLLMM",
    "HLLMMMMLLHHHLLML",
]

# Hand-crafted 16x16 seamless brushed vanilla champagne-gold tile (creamy, low-contrast)
SEAMLESS_GOLD_16 = [
    "SSLLLLLMMMLLLLLS",
    "SLLLLMMMMMLLLLLL",
    "LLLMMMMDMMMMLLLL",
    "LLMMMDDDDMMMLLLM",
    "LLMMDDDMMMLLLLMM",
    "LMMMMMLLLLSSLLMM",
    "MMMMLLLLLSSSLLMD",
    "MMMLLLLLSSLLMMDD",
    "MMLLLLLLLLMMMDMM",
    "MLLLLLMMMMDDMMMM",
    "LLMMMMMMMMDMMMLL",
    "LLMMMMDMMMMMLLLL",
    "LMMMDDMMMMLLLLLS",
    "MMMDDMMMLLLLLLSS",
    "SMMMMMLLLLLLSSSL",
    "SSLLLLMMMMLLLLSS",
]

# Hand-crafted 16x16 soft vanilla chiseled slate-amethyst stone base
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


def draw_soft_bevel(px, w, h, hi, lo, inset=0):
    """Soft vanilla directional bevel: top/left catches warm light, bottom/right softly shaded."""
    x0, y0 = inset, inset
    x1, y1 = w - 1 - inset, h - 1 - inset
    for x in range(x0, x1 + 1):
        px[x, y0] = hi
        px[x, y1] = lo
    for y in range(y0 + 1, y1):
        px[x0, y] = hi
        px[x1, y] = lo


def make_soft_marble_tile():
    c = Canvas(16, 16, Q_LIGHT)
    pal = {"H": Q_HIGH, "L": Q_LIGHT, "M": Q_MID, "V": Q_VEIN}
    paint_grid(c, SEAMLESS_MARBLE_16, pal)
    return c


def make_soft_gold_tile():
    c = Canvas(16, 16, G_MID)
    pal = {"S": G_SHINE, "L": G_LIGHT, "M": G_MID, "D": G_SHADOW}
    paint_grid(c, SEAMLESS_GOLD_16, pal)
    return c


def make_soft_slate_base(seed=0):
    c = Canvas(16, 16, S_MID)
    pal = {"H": S_HILITE, "L": S_LIGHT, "M": S_MID, "D": S_DARK}
    ox = (seed * 5) % 16
    oy = (seed * 3) % 16
    for y in range(16):
        row = SOFT_SLATE_16[(y + oy) % 16]
        for x in range(16):
            c[x, y] = pal[row[(x + ox) % 16]]
    return c


def make_3d_gate_textures():
    """Generates clean, soft vanilla textures for the 3D Domain Gate renderer."""
    # 1) 16x16 seamless soft ivory-quartz marble (world-tiled in BER at 16px/block -> zero stretching!)
    marble = make_soft_marble_tile()
    save_png(marble, BLOCK_DIR, "domain_gate_marble")

    # 2) 16x16 seamless brushed vanilla champagne gold (for collars, arch ribs, keystone & crown)
    gold = make_soft_gold_tile()
    save_png(gold, BLOCK_DIR, "domain_gate_gold")

    # 3) 24x72 (exact 1:3 aspect matching 0.96w x 2.88h door leaf -> 100% round circular medallion, zero stretching!)
    #    Left door leaf; right leaf mirrors U in BER so both halves meet flush at x=23 to form ONE circular seal.
    door = Canvas(24, 72, Q_LIGHT)
    base_m = make_soft_marble_tile()
    for y in range(72):
        for x in range(24):
            door[x, y] = base_m[x % 16, y % 16]

    # Soft outer stone rail & top/bottom panel bevels (no harsh outlines)
    draw_soft_bevel(door, 24, 72, Q_HIGH, Q_SHADOW, inset=0)
    for y in range(1, 71):
        door[23, y] = Q_SHADOW  # subtle recessed center seam line

    # Recessed inner vertical stone panel (x=3..21, y=4..67)
    for y in range(4, 68):
        for x in range(3, 22):
            door[x, y] = blend(door[x, y], Q_VEIN, 0.35)
    for x in range(3, 22):
        door[x, 4] = Q_SHADOW
        door[x, 5] = Q_VEIN
        door[x, 67] = Q_HIGH
    for y in range(4, 68):
        door[3, y] = Q_SHADOW
        door[4, y] = Q_VEIN
        door[21, y] = Q_HIGH

    # Delicate brushed-gold inner filigree frame (x=5..19, y=7..64)
    for x in range(5, 20):
        door[x, 7] = G_LIGHT if x < 14 else G_MID
        door[x, 64] = G_SHADOW if x > 11 else G_MID
    for y in range(7, 65):
        door[5, y] = G_LIGHT if y < 36 else G_MID
        door[19, y] = G_SHADOW if y > 28 else G_MID
    for cx, cy in ((5, 7), (19, 7), (5, 64), (19, 64)):
        door[cx, cy] = G_SHINE

    # Horizontal cornice bars dividing upper, middle medallion, and lower coffers
    for band_y in (20, 51):
        for x in range(5, 20):
            door[x, band_y - 1] = Q_SHADOW
            door[x, band_y] = G_MID if (x % 2 == 0) else G_LIGHT
            door[x, band_y + 1] = Q_HIGH

    # Upper & lower delicate diamond stone reliefs
    for cy in (13, 58):
        cx = 12
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                d = abs(dx) + abs(dy)
                if 2.0 <= d <= 3.0:
                    door[cx + dx, cy + dy] = Q_SHADOW if dy < 0 else Q_HIGH
                elif d < 1.5:
                    door[cx + dx, cy + dy] = G_LIGHT if dy <= 0 else G_MID

    # Mathematically round Genshin Circular Celestial Medallion centered on seam (mcx=23.5, mcy=35.5)
    # In 24x72 pixels on a 0.96x2.88 block leaf, 1px X == 1px Y in world space -> PERFECT CIRCLE!
    mcx, mcy = 23.5, 35.5
    for y in range(23, 49):
        for x in range(11, 24):
            dx = x - mcx
            dy = y - mcy
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            if 10.6 <= r <= 11.7:
                door[x, y] = Q_SHADOW if dy < 0 else Q_HIGH
            elif 8.9 <= r < 10.6:
                door[x, y] = G_SHINE if (dy < -3 and dx < -2) else (G_LIGHT if dy < 2 else G_SHADOW)
            elif 4.8 <= r < 8.9:
                petal = abs(math.sin(ang * 4.0))
                if petal > 0.86:
                    door[x, y] = G_MID if r < 7.8 else G_LIGHT
                elif 6.5 <= r <= 7.2:
                    door[x, y] = Q_SHADOW
                else:
                    door[x, y] = blend(Q_LIGHT, Q_HIGH, 0.45)
            elif 3.3 <= r < 4.8:
                door[x, y] = G_LIGHT if dy <= 0 else G_MID
            elif r < 3.3:
                if abs(dx) < 1.25 or abs(dy) < 1.25:
                    door[x, y] = G_SHINE if r < 2.0 else G_LIGHT
                else:
                    door[x, y] = Q_HIGH

    # Subtle outer embossed flute
    for y in range(9, 63):
        door[2, y] = Q_VEIN
    save_png(door, BLOCK_DIR, "domain_gate_door")

    # 4) 32x32 soft silky aurora energy curtain (smooth gradient + delicate soft starlight motes)
    curtain = Canvas(32, 32, TRANSPARENT)
    for y in range(32):
        for x in range(32):
            nx = (x - 15.5) / 15.5
            ny = (y - 15.5) / 15.5
            # Seamless vertical waves (periodic in y for smooth scrolling)
            wave1 = 0.5 + 0.5 * math.sin(x * 0.42 + y * (2.0 * math.pi / 32.0))
            wave2 = 0.5 + 0.5 * math.cos(x * 0.25 - y * (4.0 * math.pi / 32.0))
            soft = 0.55 * wave1 + 0.45 * wave2
            edge = max(abs(nx), abs(ny))
            # Soft glowing border + gentle translucent center
            alpha = int(120 + 55 * soft + max(0.0, edge - 0.72) * 260)
            alpha = max(95, min(235, alpha))
            lum = int(222 + 33 * soft)
            curtain[x, y] = (lum, lum, 255, alpha)

    # A few delicate 1px + halo star motes (organic, non-grid)
    stars = [(6, 5), (24, 9), (14, 15), (20, 22), (8, 25), (26, 28), (11, 8), (17, 27)]
    for sx, sy in stars:
        curtain[sx, sy] = (255, 255, 255, 250)
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, ny = (sx + dx) % 32, (sy + dy) % 32
            curtain[nx, ny] = blend(curtain[nx, ny], (255, 255, 255, 230), 0.5)
    save_png(curtain, MISC_DIR, "domain_curtain")


def make_domain_gate_textures():
    """Soft vanilla Jappa 16x16 block/item textures for domain_gate (strictly 5 distinct faces)."""
    base = make_soft_marble_tile()

    # FRONT: soft ivory-quartz temple portal face with pale gold arch & gentle cyan starlight
    img = Canvas(16, 16, Q_LIGHT)
    for y in range(16):
        for x in range(16):
            img[x, y] = base[x, y]
    draw_soft_bevel(img, 16, 16, Q_HIGH, Q_SHADOW, 0)
    # Soft arched doorway recess
    for y in range(3, 14):
        for x in range(4, 12):
            if y == 3 and x in (4, 11):
                continue
            d = math.hypot(x - 7.5, y - 8.2)
            if d < 1.3:
                img[x, y] = C_CORE
            elif d < 2.5:
                img[x, y] = C_BRIGHT
            elif d < 3.8:
                img[x, y] = C_MID
            else:
                img[x, y] = C_DEEP
    # Soft champagne-gold arch molding
    for y in range(4, 14):
        img[3, y] = G_LIGHT if y < 9 else G_MID
        img[12, y] = G_MID if y < 9 else G_SHADOW
    for x in range(5, 11):
        img[x, 2] = G_SHINE if x in (7, 8) else G_LIGHT
        img[x, 14] = Q_SHADOW
    img[4, 3] = G_LIGHT
    img[11, 3] = G_MID
    save_png(img, BLOCK_DIR, "domain_gate_front")

    # SIDE: soft fluted quartz column face with subtle gold collar bands
    img = Canvas(16, 16, Q_LIGHT)
    for y in range(16):
        for x in range(16):
            img[x, y] = base[x, y]
    draw_soft_bevel(img, 16, 16, Q_HIGH, Q_SHADOW, 0)
    for x in range(2, 14):
        img[x, 2] = G_LIGHT
        img[x, 3] = G_MID
        img[x, 12] = G_MID
        img[x, 13] = G_SHADOW
    for y in range(4, 12):
        for x in (4, 7, 10):
            img[x, y] = Q_SHADOW
            img[x + 1, y] = Q_HIGH
    save_png(img, BLOCK_DIR, "domain_gate_side")

    # BACK: soft chiseled quartz relief tablet with central gilded diamond
    img = Canvas(16, 16, Q_LIGHT)
    for y in range(16):
        for x in range(16):
            img[x, y] = base[x, y]
    draw_soft_bevel(img, 16, 16, Q_HIGH, Q_SHADOW, 0)
    draw_soft_bevel(img, 16, 16, Q_SHADOW, Q_HIGH, 2)
    for y in range(5, 11):
        for x in range(5, 11):
            d = abs(x - 7.5) + abs(y - 7.5)
            if 2.0 <= d <= 3.1:
                img[x, y] = G_LIGHT if y < 8 else G_SHADOW
            elif d < 1.5:
                img[x, y] = Q_HIGH
    save_png(img, BLOCK_DIR, "domain_gate_back")

    # TOP: soft quartz temple floor slab with subtle compass inlay
    img = Canvas(16, 16, Q_LIGHT)
    for y in range(16):
        for x in range(16):
            img[x, y] = base[x, y]
    draw_soft_bevel(img, 16, 16, Q_HIGH, Q_SHADOW, 0)
    draw_soft_bevel(img, 16, 16, G_LIGHT, G_SHADOW, 2)
    for i in range(4, 12):
        img[i, 7] = Q_SHADOW
        img[i, 8] = Q_HIGH
        img[7, i] = Q_SHADOW
        img[8, i] = Q_HIGH
    for x in (7, 8):
        for y in (7, 8):
            img[x, y] = C_BRIGHT
    save_png(img, BLOCK_DIR, "domain_gate_top")

    # BOTTOM: recessed pale foundation stone
    img = Canvas(16, 16, Q_MID)
    for y in range(16):
        for x in range(16):
            img[x, y] = blend(base[x, y], Q_VEIN, 0.4)
    draw_soft_bevel(img, 16, 16, Q_LIGHT, Q_DEEP, 0)
    draw_soft_bevel(img, 16, 16, Q_DEEP, Q_LIGHT, 3)
    save_png(img, BLOCK_DIR, "domain_gate_bottom")

    make_3d_gate_textures()


def make_domain_pylon_textures():
    """Soft vanilla chiseled slate-amethyst + brushed gold textures for domain_pylon (dormant & active)."""
    for active, suffix in ((False, ""), (True, "_active")):
        c_deep   = C_DEEP if active else D_DEEP
        c_mid    = C_MID if active else D_MID
        c_bright = C_BRIGHT if active else D_BRIGHT
        c_core   = C_CORE if active else D_CORE

        # FRONT: soft chiseled arcane slate with vertical crystal channel & muted gold trim
        img = make_soft_slate_base(seed=1)
        draw_soft_bevel(img, 16, 16, S_HILITE, S_DEEP, 0)
        draw_soft_bevel(img, 16, 16, G_LIGHT, G_SHADOW, 1)
        for y in range(3, 13):
            img[5, y] = S_DEEP
            img[10, y] = S_HILITE
            for x in range(6, 10):
                img[x, y] = c_deep
        for y in range(4, 12):
            img[7, y] = c_mid
            img[8, y] = c_mid
        for y in range(6, 10):
            img[7, y] = c_bright
            img[8, y] = c_bright
        img[7, 7] = c_core
        img[8, 8] = c_core
        for cx, cy in ((3, 4), (12, 4), (3, 11), (12, 11)):
            img[cx, cy] = G_LIGHT if cy < 8 else G_MID
        save_png(img, BLOCK_DIR, f"domain_pylon_front{suffix}")

        # SIDE: slimmer crystal vent & horizontal stone grooves
        img = make_soft_slate_base(seed=2)
        draw_soft_bevel(img, 16, 16, S_HILITE, S_DEEP, 0)
        for x in range(2, 14):
            img[x, 2] = G_LIGHT
            img[x, 13] = G_SHADOW
        for y in range(4, 12):
            img[6, y] = S_DEEP
            img[9, y] = S_HILITE
            img[7, y] = c_mid if 5 <= y <= 10 else c_deep
            img[8, y] = c_mid if 5 <= y <= 10 else c_deep
        if active:
            img[7, 7] = c_bright
            img[8, 8] = c_bright
        save_png(img, BLOCK_DIR, f"domain_pylon_side{suffix}")

        # BACK: chiseled slate masonry with gentle gilded spine
        img = make_soft_slate_base(seed=3)
        draw_soft_bevel(img, 16, 16, S_HILITE, S_DEEP, 0)
        draw_soft_bevel(img, 16, 16, S_DEEP, S_HILITE, 2)
        for y in range(3, 13):
            img[7, y] = G_MID
            img[8, y] = G_SHADOW
        img[7, 7] = c_mid
        img[8, 8] = c_mid
        save_png(img, BLOCK_DIR, f"domain_pylon_back{suffix}")

        # TOP: soft octagonal emitter lens
        img = make_soft_slate_base(seed=4)
        draw_soft_bevel(img, 16, 16, S_HILITE, S_DEEP, 0)
        draw_soft_bevel(img, 16, 16, G_LIGHT, G_SHADOW, 2)
        for y in range(4, 12):
            for x in range(4, 12):
                d = abs(x - 7.5) + abs(y - 7.5)
                if d <= 1.5:
                    img[x, y] = c_core
                elif d <= 2.8:
                    img[x, y] = c_bright
                elif d <= 4.1:
                    img[x, y] = c_mid
                elif d <= 5.0:
                    img[x, y] = c_deep
        save_png(img, BLOCK_DIR, f"domain_pylon_top{suffix}")

        if not active:
            img = make_soft_slate_base(seed=5)
            draw_soft_bevel(img, 16, 16, S_LIGHT, S_DEEP, 0)
            draw_soft_bevel(img, 16, 16, S_DEEP, S_LIGHT, 3)
            save_png(img, BLOCK_DIR, "domain_pylon_bottom")


def make_domain_key_textures():
    """Soft vanilla-shaded 16x16 ornate keys for Tiers I-V (hue-shifted outlines, no pure black)."""
    tiers = {
        1: ((48, 56, 74, 255), (126, 140, 162, 255), (192, 206, 224, 255), (86, 138, 198, 255), (138, 194, 242, 255), (226, 244, 255, 255)),
        2: ((38, 62, 64, 255), (112, 156, 162, 255), (186, 228, 232, 255), (64, 168, 152, 255), (122, 224, 204, 255), (224, 252, 245, 255)),
        3: ((44, 60, 44, 255), (140, 158, 102, 255), (212, 228, 156, 255), (82, 178, 92, 255), (148, 232, 138, 255), (232, 252, 220, 255)),
        4: ((58, 42, 74, 255), (168, 132, 82, 255), (234, 200, 128, 255), (144, 86, 206, 255), (198, 144, 246, 255), (244, 228, 255, 255)),
        5: ((72, 42, 38, 255), (184, 136, 62, 255), (246, 218, 136, 255), (198, 84, 78, 255), (244, 142, 108, 255), (255, 242, 204, 255)),
    }
    template = [
        "................",
        ".........OOOO...",
        "........OLggLO..",
        ".......OLgBGLOO.",
        ".......OLgGGLOO.",
        "........OLLLLO..",
        ".......OODDOO...",
        "......OODLO.....",
        ".....OODLO......",
        "....OODLO.......",
        "...OODLO........",
        "..OODLOO........",
        ".OODLODO........",
        ".OODO..OO.......",
        "..OO............",
        "................",
    ]
    for tier, (ol, md, ml, gd, gm, gb) in tiers.items():
        img = Canvas(16, 16, TRANSPARENT)
        palette = {"O": ol, "D": md, "L": ml, "g": gd, "G": gm, "B": gb}
        for y, row in enumerate(template):
            for x, ch in enumerate(row):
                if ch in palette:
                    img[x, y] = palette[ch]
        if tier >= 2:
            img[4, 13] = ml
            img[5, 12] = gm
        if tier >= 3:
            img[10, 1] = gb
            img[13, 4] = gb
        if tier >= 4:
            img[8, 6] = gm
            img[9, 6] = gb
            img[6, 11] = ml
        if tier >= 5:
            img[11, 0] = gb
            img[14, 3] = gb
            img[7, 2] = gb
            img[3, 14] = gm
        save_png(img, ITEM_DIR, f"domain_key_{tier}")


# ── Soft Vanilla Chiseled Tuff-Slate & Matte Brass Palette (for Domain Simulator, MC 1.21 Jappa feel) ──
T_HI    = (124, 122, 130, 255)
T_LT    = (106, 104, 114, 255)
T_MID   = (90,  88,  98,  255)
T_DK    = (76,  74,  84,  255)
T_SH    = (62,  60,  70,  255)

B_HI    = (224, 198, 146, 255)
B_LT    = (196, 166, 114, 255)
B_MID   = (166, 136, 88,  255)
B_DK    = (132, 106, 68,  255)

# Soft frosted viewport & pastel amethyst-starlight glow
V_DEEP  = (66,  68,  84,  255)
V_MID   = (82,  86,  104, 255)
V_LT    = (104, 108, 128, 255)

A_DEEP  = (114, 102, 174, 255)
A_MID   = (154, 142, 216, 255)
A_BR    = (198, 194, 244, 255)
A_CORE  = (238, 242, 255, 255)

# Hand-crafted 16x16 organic vanilla tuff/polished-deepslate texture (soft painterly clusters)
SOFT_TUFF_16 = [
    "HLLMMLLMMHLLMMLM",
    "LLMMDMMLLLLMDDMM",
    "LMDDMMLLHLLMDDLM",
    "MMDMLLHHLLMMMMLL",
    "LLMMLLHHLLMDMLLL",
    "LMMLLMMLLMMDDMML",
    "MMDMMLLMMDDDDMML",
    "MDDDMLMMLLMDMMLH",
    "MMDDMLLHLLMMLMHH",
    "LMMMLLHHLLMMLLHL",
    "LLMMLMLLMMMMDDML",
    "LLMMDDDDMMMMDDLM",
    "LMDDDDMMMMLLMMLL",
    "LMMDMLLLHHLLMMDM",
    "MMLLMLHHHLLMMDDM",
    "HLLLMMLLMMMMDMML",
]


def make_soft_tuff_base(seed=0):
    c = Canvas(16, 16, T_MID)
    pal = {"H": T_HI, "L": T_LT, "M": T_MID, "D": T_DK}
    ox = (seed * 5) % 16
    oy = (seed * 3) % 16
    for y in range(16):
        row = SOFT_TUFF_16[(y + oy) % 16]
        for x in range(16):
            c[x, y] = pal[row[(x + ox) % 16]]
    return c


def draw_brass_rivet_corners(c):
    # Subtle matte-brass corner clasps (never a thick rigid full-perimeter box)
    for (x, y), col in [
        ((1, 1), B_HI), ((2, 1), B_LT), ((1, 2), B_LT),
        ((14, 1), B_LT), ((13, 1), B_MID), ((14, 2), B_MID),
        ((1, 14), B_MID), ((2, 14), B_MID), ((1, 13), B_LT),
        ((14, 14), B_DK), ((13, 14), B_DK), ((14, 13), B_MID),
    ]:
        c[x, y] = col


def make_domain_simulator_and_chip_textures():
    """Soft vanilla 1.21 Jappa-style textures for domain_simulator (5 faces + front_active) & domain_memory_chip."""
    # 1) FRONT (idle & active): soft carved tuff housing, frosted recessed chamber & gentle reader bay
    for active, suffix in ((False, ""), (True, "_active")):
        c = make_soft_tuff_base(seed=1)
        draw_soft_bevel(c, 16, 16, T_HI, T_SH, 0)
        draw_brass_rivet_corners(c)

        # Subtle horizontal stone seam & muted brass top/bottom accents
        for x in range(4, 12):
            c[x, 1] = B_LT if x < 9 else B_MID
            c[x, 14] = B_DK if x > 6 else B_MID

        # Recessed soft-frosted viewing chamber (x=3..12, y=3..10)
        for y in range(3, 11):
            for x in range(3, 13):
                c[x, y] = V_DEEP if (y == 3 or x == 3) else (V_LT if (x == 12 or y == 10) else V_MID)
        # Soft directional recess bevel around viewport
        for x in range(3, 13):
            c[x, 2] = T_SH
            c[x, 11] = T_HI if not active else blend(T_HI, A_MID, 0.25)
        for y in range(3, 11):
            c[2, y] = T_SH
            c[13, y] = T_HI

        # Central holographic crystal emblem inside the chamber
        for y in range(4, 10):
            for x in range(4, 12):
                d = math.hypot(x - 7.5, y - 6.5)
                if active:
                    if d < 1.25:
                        c[x, y] = A_CORE
                    elif d < 2.25:
                        c[x, y] = A_BR
                    elif d < 3.25:
                        c[x, y] = A_MID
                    elif d < 4.1:
                        c[x, y] = blend(V_MID, A_DEEP, 0.7)
                else:
                    if d < 1.3:
                        c[x, y] = (146, 136, 174, 255)
                    elif d < 2.5:
                        c[x, y] = (112, 106, 138, 255)
                    elif d < 3.4:
                        c[x, y] = blend(V_MID, (112, 106, 138, 255), 0.45)

        # Delicate brass side clasps flanking viewport
        c[2, 6] = B_LT
        c[2, 7] = B_MID
        c[13, 6] = B_MID
        c[13, 7] = B_DK

        # Lower chip & key slot reader strip (y=12..13)
        for x in range(4, 12):
            c[x, 12] = T_SH
            c[x, 13] = T_DK
        # Subtle status lamps on reader strip
        if active:
            c[5, 12] = A_BR
            c[6, 12] = A_MID
            c[9, 12] = (148, 224, 182, 255)
            c[10, 12] = (108, 192, 148, 255)
        else:
            c[5, 12] = B_MID
            c[6, 12] = B_DK
            c[9, 12] = V_LT
            c[10, 12] = V_MID

        save_png(c, BLOCK_DIR, f"domain_simulator_front{suffix}")

    # 2) SIDE: vanilla Crafter / Chiseled-Tuff inspired recessed ventilation louvers + brass bands
    c = make_soft_tuff_base(seed=2)
    draw_soft_bevel(c, 16, 16, T_HI, T_SH, 0)
    draw_brass_rivet_corners(c)
    for x in range(3, 13):
        c[x, 2] = B_LT if x < 8 else B_MID
        c[x, 13] = B_MID if x < 8 else B_DK
    # 3 soft recessed horizontal louver vents (y=5, 8, 11)
    for vy in (5, 8, 10):
        for x in range(4, 12):
            c[x, vy] = T_SH
            c[x, vy + 1] = T_HI if vy != 10 else T_LT
    for y in range(4, 12):
        c[3, y] = T_SH
        c[12, y] = T_HI
    save_png(c, BLOCK_DIR, "domain_simulator_side")

    # 3) BACK: reinforced chiseled slate backplate with subtle recessed FE energy socket
    c = make_soft_tuff_base(seed=3)
    draw_soft_bevel(c, 16, 16, T_HI, T_SH, 0)
    draw_brass_rivet_corners(c)
    draw_soft_bevel(c, 16, 16, T_SH, T_HI, 3)
    for y in range(5, 11):
        for x in range(5, 11):
            d = math.hypot(x - 7.5, y - 7.5)
            if 2.3 <= d <= 3.3:
                c[x, y] = B_LT if y < 8 else B_DK
            elif d < 2.3:
                c[x, y] = (108, 152, 188, 255) if d > 1.2 else (164, 212, 236, 255)
    save_png(c, BLOCK_DIR, "domain_simulator_back")

    # 4) TOP: soft octagonal astral condenser plate (inspired by vanilla Lodestone / Enchanting Table)
    c = make_soft_tuff_base(seed=4)
    draw_soft_bevel(c, 16, 16, T_HI, T_SH, 0)
    draw_brass_rivet_corners(c)
    draw_soft_bevel(c, 16, 16, T_SH, T_HI, 3)
    for y in range(4, 12):
        for x in range(4, 12):
            d = math.hypot(x - 7.5, y - 7.5)
            if 3.1 <= d <= 4.1:
                c[x, y] = B_LT if (x + y) < 15 else B_MID
            elif 1.6 <= d < 3.1:
                c[x, y] = V_MID if (x + y) % 2 == 0 else V_LT
            elif d < 1.6:
                c[x, y] = A_MID if d > 0.9 else A_BR
    save_png(c, BLOCK_DIR, "domain_simulator_top")

    # 5) BOTTOM: grounded chiseled tuff foundation slab
    c = make_soft_tuff_base(seed=5)
    draw_soft_bevel(c, 16, 16, T_LT, T_SH, 0)
    draw_soft_bevel(c, 16, 16, T_SH, T_LT, 3)
    for cx, cy in ((4, 4), (11, 4), (4, 11), (11, 11)):
        c[cx, cy] = B_DK
    save_png(c, BLOCK_DIR, "domain_simulator_bottom")

    # 6) ITEM: domain_memory_chip (16x16 soft vanilla crystalline memory wafer)
    chip = Canvas(16, 16, TRANSPARENT)
    pal = {
        "O": (70, 70, 86, 255),      # soft cool-slate outline (never pure black)
        "h": (206, 210, 224, 255),   # silver-quartz highlight
        "m": (166, 170, 186, 255),   # brushed silver-slate body
        "d": (124, 128, 146, 255),   # soft metallic shade
        "g": B_LT,                   # matte brass pin highlight
        "b": B_MID,                  # matte brass pin mid
        "k": B_DK,                   # matte brass pin shade
        "c": A_DEEP,                 # amethyst-crystal deep
        "a": A_MID,                  # amethyst-crystal mid
        "l": A_BR,                   # amethyst-crystal bright
        "s": A_CORE,                 # crystal core specular
    }
    chip_grid = [
        "................",
        "....OOOOOOOO....",
        "...OhhhhhhhdO...",
        "..OhmmddddmmdO..",
        "..OhmOcaacOmdO..",
        "..OhmcalsacmdO..",
        "..OhmclssacmdO..",
        "..OhmcalsacmdO..",
        "..OhmOcaacOmdO..",
        "..OhmmddddmmdO..",
        "..OdmggggggddO..",
        "...OddddddddO...",
        "....OgbOgbOO....",
        "....OkkOkkO.....",
        ".....OOOOO......",
        "................",
    ]
    paint_grid(chip, chip_grid, pal)
    save_png(chip, ITEM_DIR, "domain_memory_chip")


def main():
    make_domain_gate_textures()
    make_domain_pylon_textures()
    make_domain_key_textures()
    make_domain_simulator_and_chip_textures()
    print("Generated soft vanilla Jappa-style Astral Domain textures.")


if __name__ == "__main__":
    main()

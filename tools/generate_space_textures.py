#!/usr/bin/env python3
"""
Generate soft vanilla-pixel-style 16x16 controller textures (6 distinct faces + active front)
and non-cube_all 6-face block models for the first 4 v0.2.0 space/stellar multiblocks:
  - cmnh:deep_space_listening_station (L1 深空监听站)
  - cmnh:moon_rabbit_pounding_table   (L2 月兔捣矿台)
  - cmnh:solar_sail_weaving_mill      (M3 星帆织造厂)
  - cmnh:starfire_stellar_furnace     (G1 星火恒星炉)
"""

import json
import os
import struct
import zlib

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(REPO_ROOT, "kubejs", "assets", "cmnh", "textures", "block")
MODEL_DIR = os.path.join(REPO_ROOT, "kubejs", "assets", "cmnh", "models", "block")


def write_png(path: str, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    h = len(pixels)
    w = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter type 0
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(ctype: bytes, data: bytes) -> bytes:
        c = ctype + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)


def clamp(v: int) -> int:
    return max(0, min(255, int(v)))


def shift(c: tuple[int, int, int], d: int) -> tuple[int, int, int, int]:
    return (clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d), 255)


def mix(c1: tuple[int, int, int], c2: tuple[int, int, int], t: float) -> tuple[int, int, int, int]:
    return (
        clamp(c1[0] * (1 - t) + c2[0] * t),
        clamp(c1[1] * (1 - t) + c2[1] * t),
        clamp(c1[2] * (1 - t) + c2[2] * t),
        255,
    )


def make_canvas(base: tuple[int, int, int], seed: int) -> list[list[tuple[int, int, int, int]]]:
    """Soft vanilla-style stone-iron panel with gentle top-left highlight and bottom-right shadow."""
    img = [[(0, 0, 0, 255) for _ in range(16)] for _ in range(16)]
    for y in range(16):
        for x in range(16):
            # Subtle deterministic vanilla pixel noise (-4..+4)
            n = (((x * 37 + y * 73 + seed * 19) ^ (x * 13 - y * 29)) % 9) - 4
            if x == 0 or y == 0:
                d = -22 + n // 2
            elif x == 15 or y == 15:
                d = -30 + n // 2
            elif x == 1 or y == 1:
                d = 12 + n // 2
            elif x == 14 or y == 14:
                d = -12 + n // 2
            else:
                d = n
            img[y][x] = shift(base, d)
    return img


def put_rivets(img, rivet: tuple[int, int, int], coords=((2, 2), (13, 2), (2, 13), (13, 13))):
    for x, y in coords:
        img[y][x] = shift(rivet, 6)


def draw_rect(img, x0, y0, x1, y1, color):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img[y][x] = color


def draw_recessed_box(img, x0, y0, x1, y1, base, fill):
    # Subtle bevel border
    for x in range(x0, x1 + 1):
        img[y0][x] = shift(base, -26)
        img[y1][x] = shift(base, 10)
    for y in range(y0, y1 + 1):
        img[y][x0] = shift(base, -22)
        img[y][x1] = shift(base, 8)
    for y in range(y0 + 1, y1):
        for x in range(x0 + 1, x1):
            img[y][x] = fill


def make_side(base, accent, seed):
    """Side face: soft casing with clean horizontal cooling louvers (never vertical slits)."""
    img = make_canvas(base, seed + 11)
    put_rivets(img, accent)
    # Recessed horizontal cooling grille (x=3..12, y=4..11)
    for y in (4, 6, 8, 10):
        for x in range(3, 13):
            img[y][x] = shift(base, -34)
            img[y + 1][x] = shift(base, 8)
    # Thin horizontal brass/accent trim strip at y=2 and y=13 middle
    for x in range(5, 11):
        img[2][x] = shift(accent, -6)
        img[13][x] = shift(accent, -10)
    return img


def make_back(base, accent, port_glow, seed):
    """Back face: centered conduit interface plate."""
    img = make_canvas(base, seed + 23)
    put_rivets(img, accent)
    draw_recessed_box(img, 4, 4, 11, 11, base, shift(base, -20))
    # Centered dark port socket + subtle connector pins
    draw_rect(img, 6, 6, 9, 9, (34, 38, 44, 255))
    img[7][7] = shift(port_glow, -10)
    img[7][8] = shift(port_glow, -18)
    img[8][7] = shift(port_glow, -18)
    img[8][8] = shift(port_glow, -10)
    # Corner mounting tabs around port
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        img[y][x] = shift(accent, 0)
    return img


def make_top(base, accent, top_plate, seed):
    """Top face: recessed service hatch / emitter mount."""
    img = make_canvas(base, seed + 37)
    put_rivets(img, accent)
    draw_recessed_box(img, 3, 3, 12, 12, base, shift(top_plate, 0))
    # Cross seam lines (soft)
    for i in range(4, 12):
        img[7][i] = shift(top_plate, -14)
        img[8][i] = shift(top_plate, 6)
    draw_rect(img, 6, 6, 9, 9, shift(accent, -4))
    draw_rect(img, 7, 7, 8, 8, shift(top_plate, 12))
    return img


def make_bottom(base, accent, seed):
    """Bottom face: solid mounting baseplate with cross brace."""
    img = make_canvas(shift(base, -8)[:3], seed + 53)
    put_rivets(img, shift(accent, -14)[:3])
    draw_recessed_box(img, 3, 3, 12, 12, shift(base, -8)[:3], shift(base, -18))
    for i in range(4, 12):
        img[i][7] = shift(base, -26)
        img[i][8] = shift(base, -26)
        img[7][i] = shift(base, -26)
        img[8][i] = shift(base, -26)
    return img


def make_front_deep_space(base, accent, active: bool):
    """L1 深空监听站: soft stone-iron + cream dish signal screen, cool cyan active glow."""
    img = make_canvas(base, 101)
    put_rivets(img, accent)
    screen_bg = (24, 34, 42, 255) if not active else (20, 44, 54, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    # Parabolic dish & signal arc inside recessed CRT screen
    dish_col = (190, 198, 204, 255) if not active else (218, 228, 232, 255)
    sig_col = (68, 96, 108, 255) if not active else (96, 214, 226, 255)
    sig_hi = (88, 122, 134, 255) if not active else (158, 240, 246, 255)

    # Dish curve in lower-left of screen
    for x, y in ((4, 7), (5, 8), (6, 8), (7, 8), (8, 7)):
        img[y][x] = dish_col
    img[9][6] = shift(accent, 0)  # tripod foot
    # Feed horn & waves pointing top-right
    img[6][6] = shift(accent, 14)
    img[5][7] = sig_col
    img[4][8] = sig_hi
    img[4][10] = sig_col
    img[5][11] = sig_col
    img[3][10] = sig_hi

    # Lower control strip: data slot + status LED
    draw_rect(img, 3, 12, 8, 13, (40, 44, 50, 255))
    img[12][4] = shift(accent, -6)
    img[12][5] = shift(accent, -6)
    img[12][6] = shift(accent, -6)
    led = (86, 224, 230, 255) if active else (72, 84, 90, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -22)
    return img


def make_front_moon_rabbit(base, accent, active: bool):
    """L2 月兔捣矿台: cream-white & lunar stone casing, recessed rabbit-ear mortar display."""
    img = make_canvas(base, 202)
    put_rivets(img, accent)
    screen_bg = (36, 40, 48, 255) if not active else (26, 46, 54, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    ear_col = (212, 206, 194, 255) if not active else (238, 232, 220, 255)
    mortar_col = (128, 132, 142, 255)
    glow = (78, 108, 118, 255) if not active else (102, 220, 230, 255)

    # Stylized rabbit ears above stone mortar
    for y in (3, 4, 5):
        img[y][5] = ear_col
        img[y][10] = ear_col
    img[6][6] = ear_col
    img[6][9] = ear_col
    # Brass pestle + mortar bowl
    img[5][8] = shift(accent, 14)
    img[6][7] = shift(accent, 10)
    img[7][7] = glow
    img[7][8] = glow
    for x in range(5, 11):
        img[8][x] = mortar_col
    for x in range(6, 10):
        img[9][x] = shift(mortar_col[:3], -18)

    # Lower indicator bar
    draw_rect(img, 3, 12, 8, 13, (56, 58, 64, 255))
    img[12][11] = glow
    img[12][12] = shift(glow[:3], -20)
    return img


def make_front_sail_mill(base, accent, active: bool):
    """M3 星帆织造厂: stone-iron + brass trim, recessed dual-spool blue sail loom screen."""
    img = make_canvas(base, 303)
    put_rivets(img, accent)
    screen_bg = (22, 30, 40, 255) if not active else (18, 40, 56, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    spool = shift(accent, 4)
    sail = (64, 106, 146, 255) if not active else (84, 184, 228, 255)
    sail_hi = (84, 130, 170, 255) if not active else (142, 226, 248, 255)

    # Left & right vertical spools
    for y in range(4, 9):
        img[y][4] = spool
        img[y][11] = spool
    # Stretched solar sail web between spools
    for y in range(5, 8):
        for x in range(5, 11):
            img[y][x] = sail_hi if (x + y) % 2 == 0 else sail
    # Gantry bar across top
    for x in range(4, 12):
        img[3][x] = shift(accent, -10)

    # Bottom slot + cyan LED
    draw_rect(img, 3, 12, 9, 13, (38, 42, 48, 255))
    led = (92, 224, 236, 255) if active else (68, 82, 92, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -22)
    return img


def make_front_stellar_furnace(base, accent, active: bool):
    """G1 星火恒星炉: dark graphite-iron + muted brass, miniature sun core (warm orange ONLY when active)."""
    img = make_canvas(base, 404)
    put_rivets(img, accent)
    screen_bg = (24, 24, 28, 255) if not active else (46, 28, 20, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    ring = shift(accent, -6) if not active else shift(accent, 14)
    # Magnetic containment ring corners
    for x, y in ((5, 3), (10, 3), (4, 4), (11, 4), (4, 8), (11, 8), (5, 9), (10, 9)):
        img[y][x] = ring

    # Central miniature sun
    core_outer = (88, 60, 44, 255) if not active else (218, 126, 52, 255)
    core_mid = (112, 76, 52, 255) if not active else (238, 166, 72, 255)
    core_hot = (128, 92, 64, 255) if not active else (250, 218, 128, 255)
    for y in range(4, 9):
        for x in range(6, 10):
            img[y][x] = core_outer
    for y in range(5, 8):
        for x in range(5, 11):
            img[y][x] = core_outer
    for y in range(5, 8):
        for x in range(6, 10):
            img[y][x] = core_mid
    img[6][7] = core_hot
    img[6][8] = core_hot

    # Bottom heavy intake + thermal orange LED
    draw_rect(img, 3, 12, 9, 13, (30, 32, 36, 255))
    led = (236, 144, 62, 255) if active else (76, 72, 68, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -28)
    return img


def write_model(name: str, front_tex: str, side_tex: str, back_tex: str, top_tex: str, bottom_tex: str) -> None:
    model = {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": f"cmnh:block/{side_tex}",
            "north": f"cmnh:block/{front_tex}",
            "south": f"cmnh:block/{back_tex}",
            "east": f"cmnh:block/{side_tex}",
            "west": f"cmnh:block/{side_tex}",
            "up": f"cmnh:block/{top_tex}",
            "down": f"cmnh:block/{bottom_tex}",
        },
    }
    path = os.path.join(MODEL_DIR, f"{name}.json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(model, f, indent=2)
        f.write("\n")


def main():
    specs = [
        (
            "deep_space_listening_station",
            (136, 140, 146),   # soft stone-iron grey
            (178, 154, 108),   # muted brass
            (168, 172, 176),   # light dish top plate
            (92, 198, 212),    # cool cyan back port
            make_front_deep_space,
            10,
        ),
        (
            "moon_rabbit_pounding_table",
            (184, 180, 172),   # warm cream-stone
            (176, 150, 104),   # muted brass
            (162, 160, 156),   # lunar stone top plate
            (96, 200, 212),    # cool cyan back port
            make_front_moon_rabbit,
            20,
        ),
        (
            "solar_sail_weaving_mill",
            (126, 132, 140),   # cool steel-iron grey
            (188, 146, 94),    # warm brass/gantry trim
            (114, 128, 144),   # blue-slate top plate
            (90, 196, 224),    # cool cyan back port
            make_front_sail_mill,
            30,
        ),
        (
            "starfire_stellar_furnace",
            (86, 90, 98),      # dark graphite-iron
            (174, 136, 86),    # muted brass
            (78, 82, 90),      # graphite top cap
            (220, 132, 62),    # thermal orange back port
            make_front_stellar_furnace,
            40,
        ),
    ]

    for name, base, accent, top_plate, port_glow, front_fn, seed in specs:
        write_png(os.path.join(TEX_DIR, f"{name}_front.png"), front_fn(base, accent, False))
        write_png(os.path.join(TEX_DIR, f"{name}_front_active.png"), front_fn(base, accent, True))
        write_png(os.path.join(TEX_DIR, f"{name}_side.png"), make_side(base, accent, seed))
        write_png(os.path.join(TEX_DIR, f"{name}_back.png"), make_back(base, accent, port_glow, seed))
        write_png(os.path.join(TEX_DIR, f"{name}_top.png"), make_top(base, accent, top_plate, seed))
        write_png(os.path.join(TEX_DIR, f"{name}_bottom.png"), make_bottom(base, accent, seed))

        write_model(
            name,
            f"{name}_front",
            f"{name}_side",
            f"{name}_back",
            f"{name}_top",
            f"{name}_bottom",
        )
        write_model(
            f"{name}_active",
            f"{name}_front_active",
            f"{name}_side",
            f"{name}_back",
            f"{name}_top",
            f"{name}_bottom",
        )
        print(f"Generated 6 textures + 2 block models for cmnh:{name}")


if __name__ == "__main__":
    main()

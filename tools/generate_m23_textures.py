#!/usr/bin/env python3
"""
Generate soft vanilla-pixel-style 16x16 controller textures (6 distinct faces + active front)
and non-cube_all 6-face block models for the 6 M2.3 light/medium multiblocks:
  - cmnh:relic_appraisal_table    (D1 遗物勘验台)
  - cmnh:peach_prefab_workshop    (L3 黄桃预制间)
  - cmnh:heavy_oil_press          (T1 重油压板车间)
  - cmnh:bookwyrm_print_house     (L5 书龙制版房)
  - cmnh:spirit_casting_altar     (W2 万魂熔铸祭坛)
  - cmnh:magnetic_precision_works (D2 磁轨精工坊)
"""

import os
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)

from generate_space_textures import (
    TEX_DIR,
    draw_recessed_box,
    draw_rect,
    make_back,
    make_bottom,
    make_canvas,
    make_side,
    make_top,
    put_rivets,
    shift,
    write_model,
    write_png,
)


def make_front_relic_appraisal(base, accent, active: bool):
    """D1 遗物勘验台: slate-stone casing, recessed twin-crystal appraisal balance display."""
    img = make_canvas(base, 501)
    put_rivets(img, accent)
    screen_bg = (28, 26, 36, 255) if not active else (34, 24, 48, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    c_left = (124, 96, 152, 255) if not active else (178, 128, 224, 255)
    c_right = (92, 128, 146, 255) if not active else (112, 206, 224, 255)
    beam = shift(accent, 4)

    # Left & right appraisal crystals with balance bar between them
    for y in (4, 5, 6, 7):
        img[y][4] = c_left
        img[y][11] = c_right
    img[5][5] = shift(c_left[:3], 18)
    img[6][5] = c_left
    img[5][10] = shift(c_right[:3], 18)
    img[6][10] = c_right
    # Swap arrows / balance scale beam
    for x in range(6, 10):
        img[5][x] = beam
        img[8][x] = shift(beam[:3], -14)
    img[6][7] = shift(beam[:3], 12)
    img[6][8] = shift(beam[:3], 12)
    img[7][7] = shift(beam[:3], -6)
    img[7][8] = shift(beam[:3], -6)

    # Lower card slot + amethyst status LED
    draw_rect(img, 3, 12, 8, 13, (36, 34, 42, 255))
    led = (182, 134, 232, 255) if active else (76, 70, 86, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -26)
    return img


def make_front_peach_prefab(base, accent, active: bool):
    """L3 黄桃预制间: warm stone-iron casing, recessed brick-mold window with peach block."""
    img = make_canvas(base, 502)
    put_rivets(img, accent)
    screen_bg = (34, 32, 30, 255) if not active else (46, 38, 28, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    peach = (192, 152, 92, 255) if not active else (232, 186, 104, 255)
    peach_hi = (212, 174, 114, 255) if not active else (246, 214, 140, 255)
    water = (72, 116, 152, 255) if not active else (92, 168, 224, 255)

    # Top press bar
    for x in range(4, 12):
        img[3][x] = shift(accent, -4)
    img[4][7] = shift(accent, 8)
    img[4][8] = shift(accent, 8)
    # Molded peach prefab block in center
    draw_rect(img, 5, 5, 10, 8, peach)
    img[5][6] = peach_hi
    img[5][7] = peach_hi
    img[6][6] = peach_hi
    # Water feed strip underneath
    for x in range(4, 12):
        img[9][x] = water

    # Lower intake + warm amber LED
    draw_rect(img, 3, 12, 8, 13, (42, 40, 38, 255))
    led = (232, 182, 94, 255) if active else (84, 78, 70, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -26)
    return img


def make_front_heavy_oil_press(base, accent, active: bool):
    """T1 重油压板车间: steel-iron + oxidized copper accent, recessed hydraulic press piston & plate."""
    img = make_canvas(base, 503)
    put_rivets(img, accent)
    screen_bg = (24, 26, 30, 255) if not active else (36, 30, 22, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    piston = (156, 160, 168, 255)
    oil = (82, 68, 52, 255) if not active else (184, 128, 56, 255)
    plate = (118, 126, 136, 255) if not active else (174, 184, 196, 255)

    # Hydraulic piston head descending from top
    draw_rect(img, 6, 3, 9, 5, piston)
    draw_rect(img, 5, 5, 10, 6, shift(piston[:3], -18))
    # Heavy plate & oil cushion
    for x in range(4, 12):
        img[8][x] = plate
        img[9][x] = shift(plate[:3], -22)
    img[7][4] = oil
    img[7][11] = oil
    if active:
        img[7][6] = shift(oil[:3], 24)
        img[7][9] = shift(oil[:3], 24)

    # Lower slot + oil-amber LED
    draw_rect(img, 3, 12, 9, 13, (34, 36, 40, 255))
    led = (224, 152, 68, 255) if active else (74, 72, 68, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -26)
    return img


def make_front_bookwyrm_print(base, accent, active: bool):
    """L5 书龙制版房: dark oak-iron casing, recessed arcane matrix printing plate."""
    img = make_canvas(base, 504)
    put_rivets(img, accent)
    screen_bg = (26, 24, 34, 255) if not active else (30, 26, 52, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    plate = (92, 118, 156, 255) if not active else (112, 178, 232, 255)
    source = (134, 88, 166, 255) if not active else (204, 124, 242, 255)
    xp_col = (104, 146, 86, 255) if not active else (142, 224, 116, 255)

    # Arcane matrix plate with inscribed circuit lines
    draw_rect(img, 4, 4, 11, 8, (42, 46, 62, 255))
    for x in range(5, 11):
        img[5][x] = plate
        img[7][x] = plate
    img[6][5] = source
    img[6][7] = source
    img[6][8] = source
    img[6][10] = source
    # Experience ink droplet bar
    for x in range(5, 11):
        img[9][x] = xp_col

    # Bottom plate output slot + violet-cyan LED
    draw_rect(img, 3, 12, 8, 13, (36, 32, 34, 255))
    led = (196, 128, 240, 255) if active else (78, 68, 86, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -26)
    return img


def make_front_spirit_casting(base, accent, active: bool):
    """W2 万魂熔铸祭坛: polished deepslate + brass trim, recessed spirit crucible."""
    img = make_canvas(base, 505)
    put_rivets(img, accent)
    screen_bg = (24, 22, 30, 255) if not active else (36, 22, 46, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    crucible = (108, 112, 122, 255)
    spirit = (128, 88, 152, 255) if not active else (196, 126, 238, 255)
    spirit_hi = (154, 112, 176, 255) if not active else (232, 184, 252, 255)

    # Spirit flame rising over casting crucible
    img[3][7] = spirit
    img[3][8] = spirit
    img[4][6] = spirit
    img[4][7] = spirit_hi
    img[4][8] = spirit_hi
    img[4][9] = spirit
    img[5][6] = spirit
    img[5][7] = spirit_hi
    img[5][8] = spirit_hi
    img[5][9] = spirit
    # Crucible rim & bowl
    for x in range(4, 12):
        img[7][x] = crucible
    for x in range(5, 11):
        img[8][x] = shift(crucible[:3], -16)
    for x in range(6, 10):
        img[9][x] = shift(crucible[:3], -26)

    # Bottom port + spirit violet LED
    draw_rect(img, 3, 12, 9, 13, (30, 28, 36, 255))
    led = (196, 128, 240, 255) if active else (72, 66, 80, 255)
    img[12][11] = led
    img[12][12] = shift(led[:3], -28)
    return img


def make_front_magnetic_works(base, accent, active: bool):
    """D2 磁轨精工坊: dark steel-slate casing, recessed scarlet/azure magnetic rails + processor."""
    img = make_canvas(base, 506)
    put_rivets(img, accent)
    screen_bg = (22, 26, 32, 255) if not active else (22, 32, 42, 255)
    draw_recessed_box(img, 2, 2, 13, 10, base, screen_bg)

    scarlet = (156, 74, 74, 255) if not active else (226, 94, 88, 255)
    azure = (74, 116, 168, 255) if not active else (92, 178, 240, 255)
    chip = (146, 168, 120, 255) if not active else (174, 224, 140, 255)

    # Left scarlet magnetic rail & right azure magnetic rail
    for y in range(4, 9):
        img[y][4] = scarlet
        img[y][11] = azure
    # Center precision processor unit
    draw_rect(img, 6, 5, 9, 7, (56, 62, 68, 255))
    img[6][7] = chip
    img[6][8] = chip
    # Magnetic flux bridge
    img[6][5] = shift(scarlet[:3], 18) if active else shift(scarlet[:3], -16)
    img[6][10] = shift(azure[:3], 18) if active else shift(azure[:3], -16)
    for x in range(5, 11):
        img[9][x] = shift(accent, -10)

    # Bottom dual-rail LED
    draw_rect(img, 3, 12, 8, 13, (32, 34, 40, 255))
    img[12][10] = scarlet
    img[12][12] = azure
    return img


def main():
    specs = [
        (
            "relic_appraisal_table",
            (112, 114, 124),   # muted slate-deepslate grey
            (172, 148, 104),   # muted brass
            (126, 124, 136),   # quartz-slate top
            (168, 124, 214),   # amethyst back port
            make_front_relic_appraisal,
            50,
        ),
        (
            "peach_prefab_workshop",
            (144, 138, 130),   # warm stone-iron
            (196, 160, 102),   # warm peach-brass
            (166, 152, 128),   # warm prefab top plate
            (218, 174, 96),    # warm peach-gold back port
            make_front_peach_prefab,
            60,
        ),
        (
            "heavy_oil_press",
            (118, 124, 132),   # cool steel-iron
            (176, 136, 96),    # weathered copper-brass
            (108, 116, 124),   # heavy steel top plate
            (208, 144, 68),    # oil-amber back port
            make_front_heavy_oil_press,
            70,
        ),
        (
            "bookwyrm_print_house",
            (108, 96, 90),     # soft dark-oak iron
            (176, 152, 106),   # muted brass
            (118, 108, 102),   # wood-iron top hatch
            (182, 122, 224),   # source-violet back port
            make_front_bookwyrm_print,
            80,
        ),
        (
            "spirit_casting_altar",
            (86, 88, 98),      # polished deepslate
            (174, 146, 98),    # muted altar brass
            (94, 92, 108),     # deepslate-amethyst top
            (184, 118, 228),   # spirit-violet back port
            make_front_spirit_casting,
            90,
        ),
        (
            "magnetic_precision_works",
            (98, 104, 114),    # dark rail steel
            (178, 146, 98),    # muted brass rail trim
            (92, 98, 108),     # precision rail top
            (104, 176, 228),   # magnetic azure back port
            make_front_magnetic_works,
            100,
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

#!/usr/bin/env python3
"""Generate multi-face pixel-art textures, models, blockstates, tags, and lang entries
for the CMNH Early-Game Multi-Route Expansion:
  - cmnh:starfire_primitive_kiln (6 distinct faces + active front)
  - cmnh:glimmer_nursery (6 distinct faces + active front)
  - cmnh:astral_frame (distinct top, bottom, side arcane gilded stone)
  - cmnh:astral_rift_portal (16-frame animated translucent cosmic rift curtain)
  - kubejs:astral_igniter, kubejs:fermented_poop_briquette, kubejs:naiwa_worker_figurine
"""

from __future__ import annotations

import json
import math
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CMNH_ASSETS = ROOT / "kubejs" / "assets" / "cmnh"
KJS_ASSETS = ROOT / "kubejs" / "assets" / "kubejs"


def write_png(path: Path, width: int, height: int, pixels: list[tuple[int, int, int, int]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        row_off = y * width
        for x in range(width):
            r, g, b, a = pixels[row_off + x]
            raw.extend((r & 255, g & 255, b & 255, a & 255))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
    path.write_bytes(png)


def make_canvas(w: int = 16, h: int = 16, bg: tuple[int, int, int, int] = (0, 0, 0, 0)):
    buf = [bg] * (w * h)

    def put(x: int, y: int, c: tuple[int, int, int, int]) -> None:
        if 0 <= x < w and 0 <= y < h:
            buf[y * w + x] = c

    def rect(x0: int, y0: int, x1: int, y1: int, c: tuple[int, int, int, int]) -> None:
        for yy in range(y0, y1 + 1):
            for xx in range(x0, x1 + 1):
                put(xx, yy, c)

    return buf, put, rect


def brick_bg(w: int = 16, h: int = 16):
    c_mortar = (42, 36, 38, 255)
    c_b1 = (116, 56, 46, 255)
    c_b2 = (132, 66, 53, 255)
    c_b3 = (98, 46, 39, 255)
    c_slate = (56, 52, 58, 255)
    buf, put, rect = make_canvas(w, h, c_mortar)
    for y in range(h):
        if y % 4 == 3:
            continue
        row = y // 4
        shift = 0 if row % 2 == 0 else 4
        for x in range(w):
            if (x + shift) % 8 == 7:
                put(x, y, c_mortar)
            else:
                v = ((x * 7 + y * 13) % 5)
                c = c_b2 if v == 0 else (c_b3 if v == 1 else c_b1)
                put(x, y, c)
    # Dark forged slate border
    for i in range(16):
        put(i, 0, c_slate)
        put(i, 15, (38, 35, 40, 255))
        put(0, i, c_slate)
        put(15, i, (38, 35, 40, 255))
    return buf, put, rect


def gen_primitive_kiln_textures() -> None:
    tex_dir = CMNH_ASSETS / "textures" / "block"
    cu_hi = (218, 134, 78, 255)
    cu_mid = (181, 99, 54, 255)
    cu_lo = (128, 65, 36, 255)
    ir_hi = (92, 92, 100, 255)
    ir_mid = (62, 62, 68, 255)
    ir_lo = (34, 33, 38, 255)

    # 1. Front (idle & active)
    for active in (False, True):
        buf, put, rect = brick_bg()
        # Copper corner rivets
        for rx, ry in ((1, 1), (14, 1), (1, 14), (14, 14)):
            put(rx, ry, cu_hi)
        # Copper top arch header
        rect(3, 2, 12, 2, cu_mid)
        rect(4, 1, 11, 1, cu_hi)
        # Cast-iron arched firebox frame
        rect(3, 3, 12, 13, ir_mid)
        rect(4, 4, 11, 12, (20, 18, 22, 255))
        # Bottom copper hearth sill
        rect(2, 13, 13, 13, cu_mid)
        rect(2, 14, 13, 14, cu_lo)
        if active:
            # Glowing starfire embers & golden flame core
            rect(4, 10, 11, 12, (214, 78, 24, 255))
            rect(5, 8, 10, 11, (245, 142, 36, 255))
            rect(6, 6, 9, 10, (255, 214, 82, 255))
            rect(7, 5, 8, 8, (255, 248, 184, 255))
            put(5, 6, (255, 168, 46, 255))
            put(10, 7, (255, 168, 46, 255))
        else:
            # Unlit charcoal & ash bed
            rect(5, 11, 10, 12, (45, 42, 46, 255))
            put(6, 11, (70, 56, 52, 255))
            put(9, 12, (64, 52, 48, 255))
        # Vertical iron grate bars over firebox
        for gx in (5, 7, 8, 10):
            for gy in range(5, 13):
                if gx in (5, 10) or gy >= 11 or not active:
                    if gx in (5, 7, 10):
                        put(gx, gy, ir_lo if active else ir_hi)
        rect(4, 9, 11, 9, ir_mid)
        name = "primitive_kiln_front_active.png" if active else "primitive_kiln_front.png"
        write_png(tex_dir / name, 16, 16, buf)

    # 2. Side (copper-banded firebrick & slate reinforcement)
    buf, put, rect = brick_bg()
    rect(1, 3, 14, 4, cu_mid)
    rect(1, 3, 14, 3, cu_hi)
    rect(1, 11, 14, 12, cu_mid)
    rect(1, 12, 14, 12, cu_lo)
    for rx in (2, 7, 13):
        put(rx, 4, cu_lo)
        put(rx, 11, cu_hi)
    write_png(tex_dir / "primitive_kiln_side.png", 16, 16, buf)

    # 3. Back (recessed cast-iron draft vent louvers)
    buf, put, rect = brick_bg()
    rect(4, 4, 11, 11, ir_mid)
    rect(5, 5, 10, 10, ir_lo)
    for ly in (6, 8, 10):
        rect(5, ly, 10, ly, ir_hi)
    for rx, ry in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(rx, ry, cu_mid)
    write_png(tex_dir / "primitive_kiln_back.png", 16, 16, buf)

    # 4. Top (slate cap + octagonal copper chimney flue)
    buf, put, rect = make_canvas(16, 16, (58, 54, 62, 255))
    rect(1, 1, 14, 14, (72, 67, 76, 255))
    rect(2, 2, 13, 13, (62, 58, 66, 255))
    for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
        put(rx, ry, cu_hi)
    rect(4, 4, 11, 11, cu_mid)
    rect(5, 4, 10, 4, cu_hi)
    rect(4, 5, 4, 10, cu_hi)
    rect(5, 5, 10, 10, (24, 21, 24, 255))
    rect(6, 6, 9, 9, (16, 14, 16, 255))
    put(7, 7, (140, 68, 32, 255))
    write_png(tex_dir / "primitive_kiln_top.png", 16, 16, buf)

    # 5. Bottom (heavy cast-iron hearth baseplate)
    buf, put, rect = make_canvas(16, 16, (36, 34, 39, 255))
    rect(1, 1, 14, 14, (50, 48, 55, 255))
    rect(3, 3, 12, 12, (42, 40, 46, 255))
    for i in range(3, 13, 3):
        rect(3, i, 12, i, (62, 59, 66, 255))
    for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
        put(rx, ry, ir_hi)
    write_png(tex_dir / "primitive_kiln_bottom.png", 16, 16, buf)


def oak_frame_bg():
    oak_dark = (88, 62, 36, 255)
    oak_mid = (132, 96, 56, 255)
    oak_hi = (156, 116, 70, 255)
    cu_mid = (186, 108, 60, 255)
    cu_hi = (224, 146, 86, 255)
    buf, put, rect = make_canvas(16, 16, oak_dark)
    rect(1, 1, 14, 14, oak_mid)
    for y in range(2, 14):
        for x in range(2, 14):
            if (x + y * 3) % 5 == 0:
                put(x, y, oak_hi)
    # Copper corner brackets
    for cx, cy in ((0, 0), (14, 0), (0, 14), (14, 14)):
        rect(cx, cy, cx + 1, cy + 1, cu_mid)
    put(0, 0, cu_hi)
    put(15, 0, cu_hi)
    return buf, put, rect


def gen_glimmer_nursery_textures() -> None:
    tex_dir = CMNH_ASSETS / "textures" / "block"
    cu_mid = (186, 108, 60, 255)
    cu_hi = (224, 146, 86, 255)
    glass_dark = (24, 42, 46, 255)
    glass_lit = (34, 68, 62, 255)

    # 1. Front (idle & active)
    for active in (False, True):
        buf, put, rect = oak_frame_bg()
        rect(2, 2, 13, 11, cu_mid)
        rect(3, 3, 12, 10, glass_lit if active else glass_dark)
        # Soil line inside viewport
        rect(3, 10, 12, 10, (92, 62, 40, 255))
        # Cute pixel sprout inside viewport
        stem_c = (94, 214, 110, 255) if active else (58, 138, 76, 255)
        leaf_hi = (164, 250, 132, 255) if active else (82, 168, 96, 255)
        rect(7, 6, 8, 9, stem_c)
        rect(5, 5, 6, 6, leaf_hi)
        rect(9, 5, 10, 6, leaf_hi)
        put(4, 5, stem_c)
        put(11, 5, stem_c)
        if active:
            # Glimmer pollen sparkles
            put(4, 4, (255, 236, 130, 255))
            put(11, 4, (255, 236, 130, 255))
            put(7, 4, (255, 248, 188, 255))
        # Bottom copper indicator pips
        pip_c = (110, 245, 148, 255) if active else (46, 70, 62, 255)
        amber_c = (255, 210, 92, 255) if active else (74, 58, 44, 255)
        rect(4, 13, 6, 13, pip_c)
        rect(9, 13, 11, 13, amber_c)
        # Glass reflection streak
        put(4, 4, (120, 180, 185, 255) if not active else (255, 236, 130, 255))
        put(5, 3, (100, 155, 162, 255))
        name = "glimmer_nursery_front_active.png" if active else "glimmer_nursery_front.png"
        write_png(tex_dir / name, 16, 16, buf)

    # 2. Side (brass slatted ventilation louvers)
    buf, put, rect = oak_frame_bg()
    rect(3, 3, 12, 12, (74, 52, 30, 255))
    for ly in (4, 6, 8, 10, 12):
        rect(4, ly, 11, ly, cu_hi if ly == 4 else cu_mid)
    write_png(tex_dir / "glimmer_nursery_side.png", 16, 16, buf)

    # 3. Back (irrigation copper coupling valve)
    buf, put, rect = oak_frame_bg()
    rect(5, 5, 10, 10, cu_mid)
    rect(6, 5, 9, 5, cu_hi)
    rect(6, 6, 9, 9, (46, 76, 96, 255))
    rect(7, 7, 8, 8, (88, 168, 214, 255))
    write_png(tex_dir / "glimmer_nursery_back.png", 16, 16, buf)

    # 4. Top (copper-framed 2x2 skylight glass roof)
    buf, put, rect = oak_frame_bg()
    rect(2, 2, 13, 13, cu_mid)
    for gx, gy in ((3, 3), (9, 3), (3, 9), (9, 9)):
        rect(gx, gy, gx + 3, gy + 3, (82, 146, 160, 255))
        put(gx, gy, (162, 224, 232, 255))
        put(gx + 1, gy, (132, 196, 208, 255))
    write_png(tex_dir / "glimmer_nursery_top.png", 16, 16, buf)

    # 5. Bottom (moisture-sealed slate & oak planter base)
    buf, put, rect = make_canvas(16, 16, (52, 46, 44, 255))
    rect(1, 1, 14, 14, (74, 58, 42, 255))
    rect(3, 3, 12, 12, (60, 54, 52, 255))
    for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
        put(rx, ry, cu_mid)
    write_png(tex_dir / "glimmer_nursery_bottom.png", 16, 16, buf)


def gen_astral_portal_textures() -> None:
    tex_dir = CMNH_ASSETS / "textures" / "block"
    st_dark = (28, 18, 44, 255)
    st_mid = (46, 30, 70, 255)
    st_hi = (66, 44, 98, 255)
    au_lo = (158, 112, 42, 255)
    au_mid = (214, 164, 68, 255)
    au_hi = (248, 214, 118, 255)
    am_mid = (168, 92, 236, 255)
    am_hi = (224, 168, 255, 255)

    # 1. Astral Frame Side (deep purple arcane stone + gilded runes + amethyst conduit)
    buf, put, rect = make_canvas(16, 16, st_dark)
    rect(1, 1, 14, 14, st_mid)
    for y in range(2, 14):
        for x in range(2, 14):
            if (x * 5 + y * 3) % 7 == 0:
                put(x, y, st_hi)
    # Gilded vertical side trims & corner filigree
    rect(1, 0, 2, 15, au_mid)
    rect(13, 0, 14, 15, au_lo)
    for cy in (0, 15):
        rect(0, cy, 3, cy, au_hi)
        rect(12, cy, 15, cy, au_hi)
    # Central glowing amethyst conduit
    rect(7, 1, 8, 14, am_mid)
    for y in range(2, 14, 3):
        put(7, y, am_hi)
        put(8, y + 1, am_hi)
        put(6, y, au_mid)
        put(9, y, au_mid)
    write_png(tex_dir / "astral_frame_side.png", 16, 16, buf)

    # 2. Astral Frame Top (gilded octagonal star ring + amethyst core)
    buf, put, rect = make_canvas(16, 16, st_dark)
    rect(1, 1, 14, 14, st_mid)
    rect(2, 2, 13, 13, au_lo)
    rect(3, 3, 12, 12, st_hi)
    for i in (4, 11):
        rect(5, i, 10, i, au_hi)
        rect(i, 5, i, 10, au_mid)
    rect(6, 6, 9, 9, am_mid)
    rect(7, 7, 8, 8, am_hi)
    write_png(tex_dir / "astral_frame_top.png", 16, 16, buf)

    # 3. Astral Frame Bottom (arcane stone plinth with gilded corner anchors)
    buf, put, rect = make_canvas(16, 16, st_dark)
    rect(1, 1, 14, 14, st_mid)
    rect(3, 3, 12, 12, st_dark)
    rect(4, 4, 11, 11, st_mid)
    for cx, cy in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rect(cx, cy, cx + 1, cy + 1, au_mid)
    write_png(tex_dir / "astral_frame_bottom.png", 16, 16, buf)

    # 4. Astral Rift Portal (16x256 16-frame animated translucent cosmic nebula curtain)
    frames: list[tuple[int, int, int, int]] = []
    for f in range(16):
        phase = (f / 16.0) * 2.0 * math.pi
        for y in range(16):
            for x in range(16):
                dx = (x - 7.5) / 7.5
                dy = (y - 7.5) / 7.5
                dist = math.sqrt(dx * dx + dy * dy)
                angle = math.atan2(dy, dx)
                swirl = math.sin(dist * 5.0 - phase + angle * 2.0)
                wave = math.cos(x * 0.6 + phase) * math.sin(y * 0.6 - phase)
                t = 0.5 + 0.3 * swirl + 0.2 * wave
                r = int(max(35, min(230, 78 + 105 * t)))
                g = int(max(18, min(210, 32 + 70 * (t ** 2))))
                b = int(max(95, min(255, 148 + 98 * t)))
                a = int(max(145, min(215, 178 + 30 * swirl)))
                # Twinkling golden starlight motes
                star_seed = ((x * 17 + y * 31) % 29)
                if star_seed in (3, 11, 23):
                    blink = math.sin(phase + star_seed)
                    if blink > 0.55:
                        r, g, b, a = 255, 234, 152, 235
                frames.append((r, g, b, a))
    portal_png = tex_dir / "astral_rift_portal.png"
    write_png(portal_png, 16, 16 * 16, frames)
    (tex_dir / "astral_rift_portal.png.mcmeta").write_text(
        json.dumps({"animation": {"interpolate": True, "frametime": 3}}, indent=2) + "\n",
        encoding="utf-8",
    )


def gen_early_items_textures() -> None:
    item_dir = KJS_ASSETS / "textures" / "item"

    # 1. Astral Igniter (kubejs:astral_igniter) - copper-gold tuning fork wand with amethyst star crystal
    buf, put, rect = make_canvas(16, 16, (0, 0, 0, 0))
    grip_lo = (44, 30, 58, 255)
    grip_hi = (78, 52, 102, 255)
    cu_mid = (196, 120, 62, 255)
    cu_hi = (242, 184, 96, 255)
    am_mid = (174, 92, 244, 255)
    am_hi = (238, 192, 255, 255)
    # Diagonal handle (bottom-left to center)
    for i in range(2, 8):
        put(i, 15 - i, grip_hi)
        put(i + 1, 15 - i, grip_lo)
    put(2, 14, cu_hi)
    # Copper crossguard & tuning prongs
    rect(7, 7, 9, 9, cu_mid)
    put(8, 8, cu_hi)
    for d in range(1, 4):
        put(7 + d, 7 - d + 1, cu_hi)
        put(9, 7 - d, cu_mid)
        put(7 + d, 9 - d, cu_mid)
    # Glowing amethyst star shard at tip (top-right)
    rect(10, 3, 12, 5, am_mid)
    put(11, 4, (255, 246, 196, 255))
    put(11, 2, am_hi)
    put(13, 4, am_hi)
    put(11, 6, am_mid)
    put(9, 4, am_hi)
    put(13, 2, (255, 230, 140, 255))
    write_png(item_dir / "astral_igniter.png", 16, 16, buf)

    # 2. Fermented Poop Briquette (kubejs:fermented_poop_briquette) - compressed dark bio-fuel brick with amber glow veins
    buf, put, rect = make_canvas(16, 16, (0, 0, 0, 0))
    outline = (34, 24, 18, 255)
    top_c = (86, 62, 42, 255)
    front_c = (66, 46, 30, 255)
    side_c = (50, 34, 22, 255)
    glow_mid = (232, 146, 42, 255)
    glow_hi = (255, 216, 98, 255)
    rect(3, 4, 12, 12, outline)
    rect(4, 5, 11, 7, top_c)
    rect(4, 8, 9, 11, front_c)
    rect(10, 7, 11, 11, side_c)
    # Glowing amber biogas veins
    put(5, 6, glow_mid)
    put(6, 6, glow_hi)
    put(7, 7, glow_mid)
    put(6, 9, glow_hi)
    put(7, 9, glow_mid)
    put(8, 10, glow_mid)
    put(10, 8, glow_mid)
    write_png(item_dir / "fermented_poop_briquette.png", 16, 16, buf)

    # 3. Naiwa Worker Figurine (kubejs:naiwa_worker_figurine) - cute 16x16 chibi yellow thinking Naiwa on bronze pedestal
    buf, put, rect = make_canvas(16, 16, (0, 0, 0, 0))
    out_c = (78, 48, 24, 255)
    yl_hi = (255, 232, 106, 255)
    yl_mid = (246, 202, 68, 255)
    yl_sh = (218, 162, 44, 255)
    cream = (255, 246, 206, 255)
    blush = (244, 132, 116, 255)
    eye_c = (36, 28, 30, 255)
    ped_hi = (206, 146, 74, 255)
    ped_lo = (132, 86, 42, 255)

    # Tiny bronze pedestal at bottom (y=13..14)
    rect(4, 13, 11, 14, ped_lo)
    rect(5, 13, 10, 13, ped_hi)

    # Chubby head & body outline
    rect(4, 2, 11, 9, out_c)
    rect(3, 3, 12, 8, out_c)
    rect(5, 9, 10, 12, out_c)

    # Head fill (chibi big round head with two tiny top hair tufts)
    put(7, 1, out_c)
    put(8, 1, out_c)
    put(7, 2, yl_hi)
    put(8, 2, yl_hi)
    rect(4, 3, 11, 8, yl_mid)
    rect(5, 3, 10, 4, yl_hi)
    # Big cute eyes + white sparkle + rosy cheeks
    rect(5, 5, 6, 6, eye_c)
    put(5, 5, (255, 255, 255, 255))
    rect(9, 5, 10, 6, eye_c)
    put(9, 5, (255, 255, 255, 255))
    put(4, 7, blush)
    put(11, 7, blush)
    # Thinking little mouth & hand under chin!
    put(7, 7, out_c)
    rect(6, 9, 9, 12, yl_mid)
    rect(7, 10, 8, 11, cream)
    # Little raised thinking arm resting on chin
    put(5, 10, yl_sh)
    put(6, 9, yl_hi)
    put(6, 8, yl_hi)
    put(10, 10, yl_sh)
    write_png(item_dir / "naiwa_worker_figurine.png", 16, 16, buf)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def gen_models_and_lang() -> None:
    # 1. Six-face distinct block models for MBD2 controllers
    write_json(CMNH_ASSETS / "models" / "block" / "starfire_primitive_kiln.json", {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": "cmnh:block/primitive_kiln_side",
            "north": "cmnh:block/primitive_kiln_front",
            "south": "cmnh:block/primitive_kiln_back",
            "east": "cmnh:block/primitive_kiln_side",
            "west": "cmnh:block/primitive_kiln_side",
            "up": "cmnh:block/primitive_kiln_top",
            "down": "cmnh:block/primitive_kiln_bottom"
        }
    })
    write_json(CMNH_ASSETS / "models" / "block" / "starfire_primitive_kiln_active.json", {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": "cmnh:block/primitive_kiln_side",
            "north": "cmnh:block/primitive_kiln_front_active",
            "south": "cmnh:block/primitive_kiln_back",
            "east": "cmnh:block/primitive_kiln_side",
            "west": "cmnh:block/primitive_kiln_side",
            "up": "cmnh:block/primitive_kiln_top",
            "down": "cmnh:block/primitive_kiln_bottom"
        }
    })

    write_json(CMNH_ASSETS / "models" / "block" / "glimmer_nursery.json", {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": "cmnh:block/glimmer_nursery_side",
            "north": "cmnh:block/glimmer_nursery_front",
            "south": "cmnh:block/glimmer_nursery_back",
            "east": "cmnh:block/glimmer_nursery_side",
            "west": "cmnh:block/glimmer_nursery_side",
            "up": "cmnh:block/glimmer_nursery_top",
            "down": "cmnh:block/glimmer_nursery_bottom"
        }
    })
    write_json(CMNH_ASSETS / "models" / "block" / "glimmer_nursery_active.json", {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": "cmnh:block/glimmer_nursery_side",
            "north": "cmnh:block/glimmer_nursery_front_active",
            "south": "cmnh:block/glimmer_nursery_back",
            "east": "cmnh:block/glimmer_nursery_side",
            "west": "cmnh:block/glimmer_nursery_side",
            "up": "cmnh:block/glimmer_nursery_top",
            "down": "cmnh:block/glimmer_nursery_bottom"
        }
    })

    # 2. Astral Frame & Astral Rift Portal blockstates + models + item models
    write_json(CMNH_ASSETS / "models" / "block" / "astral_frame.json", {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": "cmnh:block/astral_frame_side",
            "north": "cmnh:block/astral_frame_side",
            "south": "cmnh:block/astral_frame_side",
            "east": "cmnh:block/astral_frame_side",
            "west": "cmnh:block/astral_frame_side",
            "up": "cmnh:block/astral_frame_top",
            "down": "cmnh:block/astral_frame_bottom"
        }
    })
    write_json(CMNH_ASSETS / "blockstates" / "astral_frame.json", {
        "variants": {"": {"model": "cmnh:block/astral_frame"}}
    })
    write_json(CMNH_ASSETS / "models" / "item" / "astral_frame.json", {
        "parent": "cmnh:block/astral_frame"
    })

    write_json(CMNH_ASSETS / "models" / "block" / "astral_rift_portal.json", {
        "parent": "minecraft:block/cube_all",
        "render_type": "minecraft:translucent",
        "textures": {
            "all": "cmnh:block/astral_rift_portal"
        }
    })
    write_json(CMNH_ASSETS / "blockstates" / "astral_rift_portal.json", {
        "variants": {"": {"model": "cmnh:block/astral_rift_portal"}}
    })
    write_json(CMNH_ASSETS / "models" / "item" / "astral_rift_portal.json", {
        "parent": "cmnh:block/astral_rift_portal"
    })

    # 3. KubeJS item models
    for item_name in ("astral_igniter", "fermented_poop_briquette", "naiwa_worker_figurine", "starlight_altar_core"):
        write_json(KJS_ASSETS / "models" / "item" / f"{item_name}.json", {
            "parent": "minecraft:item/generated",
            "textures": {
                "layer0": f"kubejs:item/{item_name}"
            }
        })

    # 4. Update cmnh lang files
    cmnh_zh_path = CMNH_ASSETS / "lang" / "zh_cn.json"
    cmnh_zh = json.loads(cmnh_zh_path.read_text("utf-8"))
    cmnh_zh.update({
        "block.cmnh.starfire_primitive_kiln": "星火原始窑控制器",
        "cmnh.starfire_primitive_kiln": "星火原始窑",
        "recipe_type.cmnh.starfire_primitive_kiln": "星火原始窑",
        "block.cmnh.glimmer_nursery": "微光育苗箱控制器",
        "cmnh.glimmer_nursery": "微光育苗箱",
        "recipe_type.cmnh.glimmer_nursery": "微光育苗箱",
        "block.cmnh.astral_frame": "星隙门框",
        "block.cmnh.astral_rift_portal": "星隙裂口",
    })
    write_json(cmnh_zh_path, cmnh_zh)

    cmnh_en_path = CMNH_ASSETS / "lang" / "en_us.json"
    cmnh_en = json.loads(cmnh_en_path.read_text("utf-8"))
    cmnh_en.update({
        "block.cmnh.starfire_primitive_kiln": "Starfire Primitive Kiln Controller",
        "cmnh.starfire_primitive_kiln": "Starfire Primitive Kiln",
        "recipe_type.cmnh.starfire_primitive_kiln": "Starfire Primitive Kiln",
        "block.cmnh.glimmer_nursery": "Glimmer Nursery Controller",
        "cmnh.glimmer_nursery": "Glimmer Nursery",
        "recipe_type.cmnh.glimmer_nursery": "Glimmer Nursery",
        "block.cmnh.astral_frame": "Astral Frame",
        "block.cmnh.astral_rift_portal": "Astral Rift Portal",
    })
    write_json(cmnh_en_path, cmnh_en)

    # 5. Update kubejs lang files
    kjs_zh_path = KJS_ASSETS / "lang" / "zh_cn.json"
    kjs_zh = json.loads(kjs_zh_path.read_text("utf-8"))
    kjs_zh.update({
        "item.kubejs.starlight_altar_core": "星穹祭坛半成品",
        "item.kubejs.astral_igniter": "星火引隙针",
        "item.kubejs.fermented_poop_briquette": "发酵沼气燃料砖",
        "item.kubejs.naiwa_worker_figurine": "打工人奶娃手办",
    })
    write_json(kjs_zh_path, kjs_zh)

    kjs_en_path = KJS_ASSETS / "lang" / "en_us.json"
    kjs_en = json.loads(kjs_en_path.read_text("utf-8"))
    kjs_en.update({
        "item.kubejs.starlight_altar_core": "Starlight Altar Semi-Finished Core",
        "item.kubejs.astral_igniter": "Astral Igniter",
        "item.kubejs.fermented_poop_briquette": "Fermented Biogas Briquette",
        "item.kubejs.naiwa_worker_figurine": "Worker Naiwa Figurine",
    })
    write_json(kjs_en_path, kjs_en)

    # 6. Update mineable/pickaxe.json
    pick_path = ROOT / "kubejs" / "data" / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json"
    pick_data = json.loads(pick_path.read_text("utf-8"))
    vals = pick_data.get("values", [])
    for bid in ("cmnh:starfire_primitive_kiln", "cmnh:glimmer_nursery", "cmnh:astral_frame"):
        if bid not in vals:
            vals.append(bid)
    pick_data["values"] = vals
    write_json(pick_path, pick_data)


if __name__ == "__main__":
    gen_primitive_kiln_textures()
    gen_glimmer_nursery_textures()
    gen_astral_portal_textures()
    gen_early_items_textures()
    gen_models_and_lang()
    print("Generated all early-game multi-face textures, models, blockstates, tags, and lang entries.")

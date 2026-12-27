#!/usr/bin/env python3
"""Generate refined 5-face dark-violet arcane stone textures for cmnh:astral_frame,
empty block model for cmnh:astral_rift_portal (rendered by AstralRiftPortalRenderer),
and seamless 256x256 cosmic nebula light-curtain texture for CurvyMagic (pure stdlib).
"""

from __future__ import annotations

import json
import math
import random
import struct
import zlib
from pathlib import Path

CURVY_ROOT = Path(__file__).resolve().parent.parent
REPO_ROOT = CURVY_ROOT.parent

KJS_CMNH_ASSETS = REPO_ROOT / "kubejs" / "assets" / "cmnh"
KJS_TEX_DIR = KJS_CMNH_ASSETS / "textures" / "block"
KJS_MODEL_BLOCK_DIR = KJS_CMNH_ASSETS / "models" / "block"
KJS_BLOCKSTATE_DIR = KJS_CMNH_ASSETS / "blockstates"

CURVY_MISC_TEX_DIR = (
    CURVY_ROOT / "src" / "main" / "resources" / "assets" / "curvy_magic" / "textures" / "misc"
)

RGBA = tuple[int, int, int, int]


def clamp8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def write_png(path: Path, width: int, height: int, pixels: list[RGBA]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        off = y * width
        for x in range(width):
            r, g, b, a = pixels[off + x]
            raw.extend((r & 255, g & 255, b & 255, a & 255))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )
    path.write_bytes(png)


def make_base_arcane_stone(seed: int, brightness_shift: int = 0) -> list[RGBA]:
    """16x16 seamless-friendly dark-violet arcane stone ashlar base."""
    rng = random.Random(seed)
    px: list[RGBA] = [(0, 0, 0, 255)] * (16 * 16)

    for y in range(16):
        for x in range(16):
            n = rng.randint(-4, 4) + brightness_shift
            r, g, b = 37 + n, 26 + int(n * 0.8), 58 + int(n * 1.1)

            # Clean 1px ashlar mortar bevel so tiled 4x4 portal frames fit seamlessly
            if x == 0 or y == 0:
                if x == 15 or y == 15:
                    r, g, b = 34 + brightness_shift, 24 + brightness_shift, 53 + brightness_shift
                else:
                    r, g, b = 50 + brightness_shift, 36 + brightness_shift, 77 + brightness_shift
            elif x == 15 or y == 15:
                r, g, b = 23 + brightness_shift, 16 + brightness_shift, 37 + brightness_shift
            elif x in (1, 14) or y in (1, 14):
                r, g, b = 42 + n, 30 + int(n * 0.8), 65 + n

            # Recessed inner panel (3..12 x 3..12)
            if 3 <= x <= 12 and 3 <= y <= 12:
                if x == 3 or y == 3:
                    r, g, b = 24 + brightness_shift, 17 + brightness_shift, 39 + brightness_shift
                elif x == 12 or y == 12:
                    r, g, b = 45 + brightness_shift, 32 + brightness_shift, 69 + brightness_shift
                else:
                    r, g, b = 30 + (n // 2), 21 + (n // 2), 48 + (n // 2)

            px[y * 16 + x] = (clamp8(r), clamp8(g), clamp8(b), 255)
    return px


def generate_astral_frame_textures() -> dict[str, list[RGBA]]:
    KJS_TEX_DIR.mkdir(parents=True, exist_ok=True)
    KJS_MODEL_BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    KJS_BLOCKSTATE_DIR.mkdir(parents=True, exist_ok=True)

    gold_hi: RGBA = (206, 168, 86, 255)
    gold_mid: RGBA = (164, 129, 60, 255)
    gold_lo: RGBA = (118, 90, 40, 255)
    amethyst_hi: RGBA = (196, 156, 255, 255)
    amethyst_mid: RGBA = (134, 88, 220, 255)
    amethyst_deep: RGBA = (78, 48, 142, 255)

    # 1. FRONT: Architectural recessed antique-gold corner filigree + subtle starlight keystone (no eyeball!)
    front = make_base_arcane_stone(4101)
    # Antique-gold L-corner brackets at (4,4), (11,4), (4,11), (11,11)
    for sx, sy, c_main, c_arm in [
        (4, 4, gold_hi, gold_mid),
        (11, 4, gold_mid, gold_mid),
        (4, 11, gold_mid, gold_lo),
        (11, 11, gold_lo, gold_lo),
    ]:
        dx = 1 if sx == 4 else -1
        dy = 1 if sy == 4 else -1
        front[sy * 16 + sx] = c_main
        front[sy * 16 + (sx + dx)] = c_arm
        front[sy * 16 + (sx + 2 * dx)] = gold_lo
        front[(sy + dy) * 16 + sx] = c_arm
        front[(sy + 2 * dy) * 16 + sx] = gold_lo
    # Delicate central 4-point starlight-gold diamond keystone (6..9 x 6..9)
    for cx, cy in [(7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)]:
        front[cy * 16 + cx] = amethyst_deep
    front[7 * 16 + 7] = amethyst_mid
    front[8 * 16 + 8] = amethyst_mid
    front[7 * 16 + 8] = gold_mid
    front[8 * 16 + 7] = gold_hi
    write_png(KJS_TEX_DIR / "astral_frame_front.png", 16, 16, front)

    # 2. BACK: Quieter recessed antique-gold corner-clasps around carved dark sourcestone
    back = make_base_arcane_stone(4102, brightness_shift=-2)
    for sx, sy in [(4, 4), (11, 4), (4, 11), (11, 11)]:
        dx = 1 if sx == 4 else -1
        dy = 1 if sy == 4 else -1
        back[sy * 16 + sx] = gold_mid
        back[sy * 16 + (sx + dx)] = gold_lo
        back[(sy + dy) * 16 + sx] = gold_lo
    for x in (7, 8):
        for y in (7, 8):
            back[y * 16 + x] = amethyst_deep
    write_png(KJS_TEX_DIR / "astral_frame_back.png", 16, 16, back)

    # 3. SIDE: Clean carved stone ashlar with 4 tiny antique-gold corner pins
    side = make_base_arcane_stone(4103)
    for sx, sy, col in [
        (4, 4, gold_mid), (11, 4, gold_mid),
        (4, 11, gold_lo), (11, 11, gold_lo),
    ]:
        side[sy * 16 + sx] = col
    for x in range(6, 10):
        side[7 * 16 + x] = (24, 17, 39, 255)
        side[8 * 16 + x] = (46, 33, 72, 255)
    write_png(KJS_TEX_DIR / "astral_frame_side.png", 16, 16, side)

    # 4. TOP: Crown-cut arcane stone with 4 subtle gilded cardinal ticks
    top = make_base_arcane_stone(4104, brightness_shift=2)
    for cx, cy in [(7, 4), (8, 4), (7, 11), (8, 11), (4, 7), (4, 8), (11, 7), (11, 8)]:
        top[cy * 16 + cx] = gold_mid
    for cx, cy in [(4, 4), (11, 4), (4, 11), (11, 11)]:
        top[cy * 16 + cx] = gold_lo
    write_png(KJS_TEX_DIR / "astral_frame_top.png", 16, 16, top)

    # 5. BOTTOM: Grounded deep obsidian-sourcestone base
    bottom = make_base_arcane_stone(4105, brightness_shift=-5)
    for t in range(5, 11):
        bottom[5 * 16 + t] = (20, 14, 33, 255)
        bottom[10 * 16 + t] = (38, 27, 58, 255)
        bottom[t * 16 + 5] = (20, 14, 33, 255)
        bottom[t * 16 + 10] = (38, 27, 58, 255)
    write_png(KJS_TEX_DIR / "astral_frame_bottom.png", 16, 16, bottom)

    for obsolete in ["astral_rift_portal.png", "astral_rift_portal.png.mcmeta"]:
        p = KJS_TEX_DIR / obsolete
        if p.exists():
            p.unlink()

    frame_model = {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": "cmnh:block/astral_frame_front",
            "north": "cmnh:block/astral_frame_front",
            "south": "cmnh:block/astral_frame_back",
            "east": "cmnh:block/astral_frame_side",
            "west": "cmnh:block/astral_frame_side",
            "up": "cmnh:block/astral_frame_top",
            "down": "cmnh:block/astral_frame_bottom",
        },
    }
    (KJS_MODEL_BLOCK_DIR / "astral_frame.json").write_text(
        json.dumps(frame_model, indent=2) + "\n", encoding="utf-8"
    )

    frame_bs = {
        "variants": {
            "facing=north": {"model": "cmnh:block/astral_frame"},
            "facing=east": {"model": "cmnh:block/astral_frame", "y": 90},
            "facing=south": {"model": "cmnh:block/astral_frame", "y": 180},
            "facing=west": {"model": "cmnh:block/astral_frame", "y": 270},
        }
    }
    (KJS_BLOCKSTATE_DIR / "astral_frame.json").write_text(
        json.dumps(frame_bs, indent=2) + "\n", encoding="utf-8"
    )

    portal_model = {
        "textures": {
            "particle": "cmnh:block/astral_frame_front",
        },
        "elements": [],
    }
    (KJS_MODEL_BLOCK_DIR / "astral_rift_portal.json").write_text(
        json.dumps(portal_model, indent=2) + "\n", encoding="utf-8"
    )

    return {"front": front, "side": side}


def generate_seamless_astral_curtain_texture() -> list[RGBA]:
    """256x256 strictly periodic (toroidal) cosmic astral nebula & starfield texture."""
    size = 256
    px: list[RGBA] = [(0, 0, 0, 255)] * (size * size)
    tau = 2.0 * math.pi

    for y in range(size):
        v = (y / size) * tau
        for x in range(size):
            u = (x / size) * tau

            w1 = math.sin(u * 1.0 + v * 1.0 + 0.4 * math.sin(v * 2.0))
            w2 = math.cos(u * 2.0 - v * 1.0 + 0.5 * math.cos(u * 1.0 + v * 2.0))
            w3 = math.sin(u * 3.0 + v * 2.0 - 0.6 * math.sin(u * 2.0 - v * 3.0))
            w4 = math.cos(u * 4.0 - v * 3.0 + 0.35 * math.sin(u * 3.0 + v * 4.0))

            neb = 0.5 + 0.24 * w1 + 0.14 * w2 + 0.08 * w3 + 0.04 * w4
            neb = max(0.0, min(1.0, neb))

            ribbon = abs(math.sin(u * 2.0 + v * 1.0 + 0.85 * math.sin(u - v)))
            filament = pow(max(0.0, 1.0 - ribbon), 4.5)

            cyan_wisp = pow(
                max(0.0, 1.0 - abs(math.cos(u * 1.0 - v * 2.0 + 0.7 * math.sin(u + v)))),
                5.5,
            )

            r = 18 + 68 * pow(neb, 1.25) + 92 * filament + 38 * cyan_wisp
            g = 9 + 28 * pow(neb, 1.45) + 46 * filament + 96 * cyan_wisp
            b = 46 + 118 * pow(neb, 1.05) + 105 * filament + 92 * cyan_wisp

            alpha = 218 + 24 * neb + 12 * max(filament, cyan_wisp)
            px[y * size + x] = (clamp8(r), clamp8(g), clamp8(b), clamp8(alpha))

    rng = random.Random(20261226)
    star_colors = [
        (255, 250, 235),
        (225, 205, 255),
        (175, 238, 255),
        (255, 224, 152),
    ]
    for i in range(135):
        sx = rng.randrange(size)
        sy = rng.randrange(size)
        sc = star_colors[i % len(star_colors)]
        radius = 2 if (i % 5 == 0) else (1 if (i % 2 == 0) else 0)

        def blend_star(xx: int, yy: int, weight: float) -> None:
            wx = xx % size
            wy = yy % size
            idx = wy * size + wx
            cr, cg, cb, ca = px[idx]
            nr = cr + (sc[0] - cr) * weight
            ng = cg + (sc[1] - cg) * weight
            nb = cb + (sc[2] - cb) * weight
            na = max(ca, int(248 * weight))
            px[idx] = (clamp8(nr), clamp8(ng), clamp8(nb), clamp8(na))

        blend_star(sx, sy, 0.95)
        if radius >= 1:
            for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                blend_star(sx + dx, sy + dy, 0.55)
        if radius >= 2:
            for dx, dy in [(-2, 0), (2, 0), (0, -2), (0, 2)]:
                blend_star(sx + dx, sy + dy, 0.25)
            for dx, dy in [(-1, -1), (1, -1), (-1, 1), (1, 1)]:
                blend_star(sx + dx, sy + dy, 0.22)

    write_png(CURVY_MISC_TEX_DIR / "astral_rift_curtain.png", size, size, px)
    return px


if __name__ == "__main__":
    faces = generate_astral_frame_textures()
    curtain = generate_seamless_astral_curtain_texture()
    print("Generated astral_frame 5-face textures and 256x256 astral_rift_curtain.png")

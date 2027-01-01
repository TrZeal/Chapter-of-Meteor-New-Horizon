#!/usr/bin/env python3
"""
Generate deterministic pixel-art assets and frozen design copies for the
v0.2.0 Dimensional Ascension Station & 7 Dimensional Eyes (spec 11.2 / ABBA):

  1. 7 dimensional eye animated 16x256 (16-frame vertical strip) PNGs + .png.mcmeta + item model JSONs:
       simcreative/src/main/resources/assets/cmnh/textures/item/eye_*.png
       simcreative/src/main/resources/assets/cmnh/textures/item/eye_*.png.mcmeta
       simcreative/src/main/resources/assets/cmnh/models/item/eye_*.json
  2. Controller cmnh:dimensional_ascension_station 6-face distinct textures
     (front, front_active, 5-pixel front_emissive, side, back, top, bottom)
     + idle/active 6-face block models (matching the 16-controller 5/15 emissive spec):
       kubejs/assets/cmnh/textures/block/dimensional_ascension_station_*.png
       kubejs/assets/cmnh/models/block/dimensional_ascension_station{,_active}.json
  3. Byte-identical copies of the frozen 11.2 design JSONs into CMNHcore resources:
       simcreative/src/main/resources/assets/cmnh/dimensional_rift_effects.json
       simcreative/src/main/resources/assets/cmnh/dimensional_ascension_blueprint.json

Uses Pillow (PIL.Image) when installed, with a deterministic pure-stdlib RGBA PNG
fallback so the script runs cleanly in any Python 3 environment.
"""

from __future__ import annotations

import hashlib
import json
import math
import os
import shutil
import struct
import zlib
from pathlib import Path

try:
    from PIL import Image  # type: ignore
    HAS_PIL = True
except ImportError:
    HAS_PIL = False

REPO_ROOT = Path(__file__).resolve().parents[1]
WORKSPACE_ROOT = REPO_ROOT.parent
DESIGN_DIR = WORKSPACE_ROOT / "文档" / "v0.2.0-2222-开发设计"

MOD_CMNH_ASSETS = REPO_ROOT / "simcreative" / "src" / "main" / "resources" / "assets" / "cmnh"
EYE_TEX_DIR = MOD_CMNH_ASSETS / "textures" / "item"
EYE_MODEL_DIR = MOD_CMNH_ASSETS / "models" / "item"

KJS_CMNH_ASSETS = REPO_ROOT / "kubejs" / "assets" / "cmnh"
CTRL_TEX_DIR = KJS_CMNH_ASSETS / "textures" / "block"
CTRL_MODEL_DIR = KJS_CMNH_ASSETS / "models" / "block"

RGBA = tuple[int, int, int, int]
RGB = tuple[int, int, int]


def clamp(v: float) -> int:
    return max(0, min(255, int(round(v))))


def hex_rgb(s: str) -> RGB:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))


def mix_rgb(a: RGB, b: RGB, t: float) -> RGB:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] * (1.0 - t) + b[0] * t),
        clamp(a[1] * (1.0 - t) + b[1] * t),
        clamp(a[2] * (1.0 - t) + b[2] * t),
    )


def shift_rgba(c: RGB, d: int) -> RGBA:
    return (clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d), 255)


def rgba(c: RGB, a: int = 255) -> RGBA:
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def write_png(path: Path, pixels: list[list[RGBA]]) -> None:
    h = len(pixels)
    w = len(pixels[0])
    path.parent.mkdir(parents=True, exist_ok=True)
    if HAS_PIL:
        im = Image.new("RGBA", (w, h))
        im.putdata([px for row in pixels for px in row])
        im.save(path, format="PNG", optimize=True)
        return

    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        c = tag + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )
    path.write_bytes(png)


def write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------
# 1. Seven animated 16x256 (16-frame) dimensional eye textures, mcmeta & item models
# ---------------------------------------------------------------------------

EYE_FRAMES = 16
EYE_ANIM_MCMETA = {"animation": {"frametime": 3, "interpolate": True}}

# Primary & edge colors strictly match 11-维度裂缝特效规格.json
EYE_SPECS = [
    {
        "id": "eye_the_nether",
        "pupil": "slit",
        "color": "#ff7337",
        "edge": "#ffd68e",
        "bezel_hi": "#9c7054",
        "bezel_mid": "#5c3f34",
        "bezel_lo": "#38221e",
        "core_dark": "#3b130a",
        "seed": 11,
    },
    {
        "id": "eye_the_end",
        "pupil": "diamond",
        "color": "#c079ff",
        "edge": "#fff3b0",
        "bezel_hi": "#9f94b8",
        "bezel_mid": "#564a72",
        "bezel_lo": "#322648",
        "core_dark": "#230d3c",
        "seed": 23,
    },
    {
        "id": "eye_moon",
        "pupil": "crescent",
        "color": "#75c7ff",
        "edge": "#e5faff",
        "bezel_hi": "#b8cad8",
        "bezel_mid": "#6f8296",
        "bezel_lo": "#3d4c5e",
        "core_dark": "#1b2f52",
        "seed": 37,
    },
    {
        "id": "eye_mars",
        "pupil": "twin_bars",
        "color": "#ff4764",
        "edge": "#ffbd83",
        "bezel_hi": "#b57a5c",
        "bezel_mid": "#6e4238",
        "bezel_lo": "#422320",
        "core_dark": "#45101b",
        "seed": 53,
    },
    {
        "id": "eye_venus",
        "pupil": "corona",
        "color": "#ffa824",
        "edge": "#fffbc2",
        "bezel_hi": "#c9a45c",
        "bezel_mid": "#7e5e2c",
        "bezel_lo": "#4a3316",
        "core_dark": "#5c2708",
        "seed": 71,
    },
    {
        "id": "eye_mercury",
        "pupil": "hexagram",
        "color": "#57f5cd",
        "edge": "#ceffed",
        "bezel_hi": "#9cc4be",
        "bezel_mid": "#547c78",
        "bezel_lo": "#2d4c4b",
        "core_dark": "#0d3832",
        "seed": 89,
    },
    {
        "id": "eye_glacio",
        "pupil": "snowflake",
        "color": "#7391ff",
        "edge": "#69ffef",
        "bezel_hi": "#a6c0de",
        "bezel_mid": "#5b729c",
        "bezel_lo": "#314063",
        "core_dark": "#152052",
        "seed": 107,
    },
]


def draw_eye_orb_frame(spec: dict, frame_idx: int, total_frames: int = EYE_FRAMES) -> list[list[RGBA]]:
    primary = hex_rgb(spec["color"])
    edge = hex_rgb(spec["edge"])
    bezel_hi = hex_rgb(spec["bezel_hi"])
    bezel_mid = hex_rgb(spec["bezel_mid"])
    bezel_lo = hex_rgb(spec["bezel_lo"])
    core_dark = hex_rgb(spec["core_dark"])
    seed = spec["seed"]
    pupil_kind = spec["pupil"]

    phase = (2.0 * math.pi * (frame_idx % total_frames)) / float(total_frames)
    s1 = math.sin(phase)
    c1 = math.cos(phase)
    pulse = 0.5 + 0.5 * s1

    img: list[list[RGBA]] = [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]
    cx, cy = 7.5, 7.5

    # Directional lighting vector from top-left (-0.65, -0.75)
    for y in range(16):
        for x in range(16):
            dx = x - cx
            dy = y - cy
            dist = math.hypot(dx, dy)
            if dist > 6.85:
                continue

            # Deterministic subtle pixel grain
            grain = (((x * 31 + y * 59 + seed * 17) ^ (x * 11 - y * 23)) % 7) - 3
            # Directional factor in [-1, 1], +1 at top-left, -1 at bottom-right
            light = (-0.68 * dx - 0.73 * dy) / max(dist, 1.0)
            ang = math.atan2(dy, dx)

            if dist >= 5.25:
                # Hue-shifted metallic/gem bezel ring with cardinal jewel facets
                on_cardinal = (abs(dx) <= 0.85 or abs(dy) <= 0.85) and dist <= 6.6
                if dist >= 6.25:
                    # Soft outer rim (never pure black)
                    col = mix_rgb(bezel_lo, bezel_mid, 0.35 + 0.40 * max(0.0, light))
                elif light > 0.15:
                    col = mix_rgb(bezel_mid, bezel_hi, min(1.0, light * 0.95))
                else:
                    col = mix_rgb(bezel_mid, bezel_lo, min(1.0, (-light) * 0.85))
                if on_cardinal and dist < 6.35:
                    shimmer = 0.22 + 0.26 * (0.5 + 0.5 * math.cos(ang - phase))
                    col = mix_rgb(col, edge, shimmer)
                img[y][x] = shift_rgba(col, grain)
            else:
                # Spherical crystalline iris with top-left illumination & bottom-right depth
                r_norm = dist / 5.25
                base_col = mix_rgb(primary, edge, max(0.0, (0.55 - r_norm) * 0.35))
                if light > 0.0:
                    col = mix_rgb(base_col, edge, min(0.62, light * 0.45 + (1.0 - r_norm) * 0.18))
                else:
                    col = mix_rgb(base_col, core_dark, min(0.72, (-light) * 0.55 + r_norm * 0.22))

                # Subtle animated crystalline aura per eye archetype
                if pupil_kind == "slit":
                    # Upward flowing fiery lava glow
                    lava_flow = 0.5 + 0.5 * math.sin(dy * 0.85 + phase + 0.4 * math.cos(dx * 0.7))
                    col = mix_rgb(col, edge, 0.18 * lava_flow * (1.0 - 0.35 * r_norm))
                elif pupil_kind == "diamond":
                    # Void starlight ripple
                    star_wave = 0.5 + 0.5 * math.sin(4.0 * ang - phase)
                    col = mix_rgb(col, edge, 0.14 * star_wave * r_norm)
                elif pupil_kind == "crescent":
                    # Silver-blue lunar halo breathing near outer rim
                    if 3.5 <= dist <= 5.2:
                        col = mix_rgb(col, edge, 0.14 + 0.24 * pulse)
                elif pupil_kind == "twin_bars":
                    # Crimson dust sweep across horizontal bands
                    dust_sweep = 0.5 + 0.5 * math.sin(dx * 0.72 - phase + dy * 0.25)
                    col = mix_rgb(col, edge, 0.18 * dust_sweep)
                elif pupil_kind == "corona":
                    # Rotating solar corona shimmer
                    corona_rot = 0.5 + 0.5 * math.cos(4.0 * ang - phase)
                    col = mix_rgb(col, edge, 0.22 * corona_rot * (0.4 + 0.6 * r_norm))
                elif pupil_kind == "hexagram":
                    # Diagonal prism refraction scanline
                    refract = math.exp(-((dx + dy - 4.2 * s1) ** 2) / 3.2)
                    col = mix_rgb(col, edge, 0.28 * refract)
                elif pupil_kind == "snowflake":
                    # Frost crystal radial breathing
                    frost_breathe = (0.5 + 0.5 * math.cos(6.0 * (ang - phase / 6.0))) * (0.45 + 0.55 * pulse)
                    col = mix_rgb(col, edge, 0.22 * frost_breathe * r_norm)

                # Subtle rim bounce on lower-left crescent
                if 3.9 <= dist <= 5.15 and dx < 1.0 and dy > 0.5:
                    col = mix_rgb(col, edge, 0.24 + 0.12 * pulse)
                img[y][x] = shift_rgba(col, grain)

    def put(px: int, py: int, col: RGB, blend: float = 1.0) -> None:
        if 0 <= px < 16 and 0 <= py < 16 and img[py][px][3] > 0:
            if blend >= 0.999:
                img[py][px] = rgba(col)
            else:
                cur = img[py][px][:3]
                img[py][px] = rgba(mix_rgb(cur, col, blend))

    pupil_rim = mix_rgb(primary, edge, 0.82)
    bright_hi = mix_rgb(edge, (255, 255, 255), 0.45)

    # Distinct unmistakable animated pupil motifs (seamless 16-frame loops)
    if pupil_kind == "slit":
        # 熔心之眼: vertical fiery slit subtly dilating/contracting + lava flow highlight
        slit_half = 0.72 + 0.42 * pulse
        for y in range(4, 12):
            y_taper = 1.0 - 0.16 * abs(y - cy)
            eff_half = max(0.35, slit_half * y_taper)
            rim_half = eff_half + 1.05
            flow_glow = 0.5 + 0.5 * math.sin((y - cy) * 0.95 + phase)
            for x in range(5, 11):
                adx = abs(x - cx)
                if adx <= eff_half:
                    put(x, y, mix_rgb(core_dark, primary, 0.18 * (1.0 - y_taper)))
                elif adx <= rim_half:
                    put(x, y, mix_rgb(pupil_rim, bright_hi, 0.35 * flow_glow), 0.76)
        glow_y = 5 + int(round((1.0 - pulse) * 5.0))
        put(7, glow_y, mix_rgb(core_dark, edge, 0.42))
        put(8, max(5, min(10, glow_y)), mix_rgb(core_dark, primary, 0.36))

    elif pupil_kind == "diamond":
        # 寂星之眼: void diamond pupil + 4-way rotating/twinkling starlight tips
        diam_r = 2.05 + 0.25 * s1
        for y in range(4, 12):
            for x in range(4, 12):
                man = abs(x - cx) + abs(y - cy)
                if man <= diam_r:
                    put(x, y, core_dark)
                elif man <= diam_r + 1.0:
                    put(x, y, pupil_rim, 0.85)
        cardinal_groups = [
            ((7, 4), (8, 4)),
            ((11, 7), (11, 8)),
            ((7, 11), (8, 11)),
            ((4, 7), (4, 8)),
        ]
        for idx, pts in enumerate(cardinal_groups):
            twinkle = 0.45 + 0.55 * (0.5 + 0.5 * math.cos(phase - idx * math.pi * 0.5))
            for tx, ty in pts:
                put(tx, ty, mix_rgb(pupil_rim, bright_hi, twinkle), 0.70 + 0.28 * twinkle)
        # Diagonal secondary starlight glints
        diag_pts = ((5, 5), (10, 5), (10, 10), (5, 10))
        for idx, (tx, ty) in enumerate(diag_pts):
            twinkle = 0.5 + 0.5 * math.cos(phase - idx * math.pi * 0.5 - math.pi * 0.25)
            if twinkle > 0.55:
                put(tx, ty, bright_hi, 0.65 * twinkle)

    elif pupil_kind == "crescent":
        # 银弦之眼: waxing/waning lunar phase sweep + silver-blue lunar halo breathing
        bite_cx = 9.05 + 0.90 * s1
        bite_cy = 6.75 - 0.30 * c1
        for y in range(4, 12):
            for x in range(4, 12):
                d_main = math.hypot(x - cx, y - cy)
                d_bite = math.hypot(x - bite_cx, y - bite_cy)
                if d_main <= 3.75:
                    if d_bite <= 2.70:
                        put(x, y, core_dark, 0.92)
                    else:
                        put(x, y, mix_rgb(edge, bright_hi, 0.55 + 0.40 * pulse), 0.95)
        put(10, 6, mix_rgb(core_dark, primary, 0.30 + 0.22 * pulse))

    elif pupil_kind == "twin_bars":
        # 赤砂之眼: twin crimson bands with sweeping sandstorm highlight + scarlet pulse
        for x in range(4, 12):
            sweep = 0.5 + 0.5 * math.sin((x - cx) * 0.85 - phase)
            band_col = mix_rgb(core_dark, primary, 0.16 * sweep)
            put(x, 6, band_col)
            put(x, 9, band_col)
        for x in range(5, 11):
            sweep_top = 0.5 + 0.5 * math.sin((x - cx) * 0.85 - phase)
            sweep_bot = 0.5 + 0.5 * math.sin((x - cx) * 0.85 + phase)
            put(x, 7, mix_rgb(pupil_rim, bright_hi, 0.42 * sweep_top), 0.88)
            put(x, 8, mix_rgb(pupil_rim, bright_hi, 0.42 * sweep_bot), 0.88)
            put(x, 5, pupil_rim, 0.38 + 0.28 * sweep_top)
            put(x, 10, pupil_rim, 0.38 + 0.28 * sweep_bot)
        hi_x = 5 + int(round((0.5 + 0.5 * c1) * 5.0))
        put(hi_x, 7, bright_hi, 0.88)
        put(15 - hi_x, 8, bright_hi, 0.88)

    elif pupil_kind == "corona":
        # 灼冠之眼: rotating golden solar corona outer ring + pulsing flares
        core_r = 1.75 + 0.20 * pulse
        ring_r = 2.95 + 0.25 * pulse
        for y in range(4, 12):
            for x in range(4, 12):
                d = math.hypot(x - cx, y - cy)
                if d <= core_r:
                    put(x, y, core_dark)
                elif core_r < d <= ring_r:
                    ang = math.atan2(y - cy, x - cx)
                    flare = 0.5 + 0.5 * math.cos(4.0 * ang - phase)
                    put(x, y, mix_rgb(edge, bright_hi, 0.50 + 0.48 * flare), 0.92)
        for k in range(8):
            a = phase * 0.5 + (k * math.pi / 4.0)
            rad = 4.15 + 0.45 * math.sin(phase + k * 0.8)
            fx = int(round(cx + math.cos(a) * rad))
            fy = int(round(cy + math.sin(a) * rad))
            put(fx, fy, mix_rgb(edge, bright_hi, 0.40 + 0.50 * pulse), 0.88)

    elif pupil_kind == "hexagram":
        # 曙镜之眼: 6-fold seamless rotating cyan hexagram + prism refraction scan
        for y in range(5, 11):
            for x in range(5, 11):
                if math.hypot(x - cx, y - cy) <= 2.85:
                    put(x, y, core_dark, 0.90)
        rot = phase / 6.0  # 60 deg over 16 frames -> seamless 6-fold loop
        for y in range(3, 13):
            for x in range(3, 13):
                dx = x - cx
                dy = y - cy
                d = math.hypot(dx, dy)
                if d > 4.65:
                    continue
                ang = math.atan2(dy, dx) - rot
                # 6-pointed star polar envelope
                star_r = 2.05 + 2.35 * (0.5 + 0.5 * math.cos(6.0 * ang)) ** 1.6
                if d <= star_r and d >= 1.05:
                    refract = 0.5 + 0.5 * math.sin((dx - dy) * 0.75 - phase)
                    put(x, y, mix_rgb(edge, bright_hi, 0.55 + 0.40 * refract), 0.92)
        put(7, 7, mix_rgb(primary, bright_hi, 0.45 + 0.35 * pulse))
        put(8, 8, mix_rgb(primary, bright_hi, 0.45 + 0.35 * (1.0 - pulse)))

    elif pupil_kind == "snowflake":
        # 霜冕之眼: 6-fold rotating ice-blue crystal snowflake + frost breathing
        for y in range(5, 11):
            for x in range(5, 11):
                if math.hypot(x - cx, y - cy) <= 2.80:
                    put(x, y, core_dark, 0.88)
        rot = phase / 6.0  # 60 deg over 16 frames -> seamless 6-fold loop
        for k in range(6):
            a = rot + (k * math.pi / 3.0)
            ca, sa = math.cos(a), math.sin(a)
            for step in (1.2, 2.1, 3.0, 3.9, 4.55):
                px = int(round(cx + ca * step))
                py = int(round(cy + sa * step))
                col = bright_hi if step <= 3.1 else mix_rgb(edge, bright_hi, 0.35 + 0.45 * pulse)
                put(px, py, col, 0.92)
            # Small crystalline side facets at mid-branch
            for side in (-0.42, 0.42):
                tx = int(round(cx + math.cos(a + side) * 3.35))
                ty = int(round(cy + math.sin(a + side) * 3.35))
                put(tx, ty, edge, 0.62 + 0.28 * pulse)
        put(7, 7, (242, 252, 255))
        put(8, 8, mix_rgb(edge, (255, 255, 255), 0.55 + 0.35 * pulse))

    # Crisp crystal glass specular highlight at top-left (unified 3D glass ball feel)
    glint = 0.72 + 0.22 * pulse
    put(5, 4, (255, 255, 255), glint)
    put(4, 5, bright_hi, 0.62 + 0.14 * pulse)
    put(5, 5, bright_hi, 0.34)

    return img


def draw_eye_orb(spec: dict) -> list[list[RGBA]]:
    return draw_eye_orb_frame(spec, 0, EYE_FRAMES)


def draw_eye_strip(spec: dict, total_frames: int = EYE_FRAMES) -> list[list[RGBA]]:
    strip: list[list[RGBA]] = []
    for frame_idx in range(total_frames):
        strip.extend(draw_eye_orb_frame(spec, frame_idx, total_frames))
    return strip


# ---------------------------------------------------------------------------
# 2. Controller cmnh:dimensional_ascension_station (6 distinct faces + 5px emissive)
# ---------------------------------------------------------------------------

CTRL_BASE: RGB = (76, 82, 92)       # Soft polished deepslate / stone-iron
CTRL_ACCENT: RGB = (162, 122, 86)   # Weathered cut-copper trim
CTRL_SOCKET: RGB = (28, 32, 42)     # Deep recessed eye chamber
CTRL_AMETHYST: RGB = (164, 124, 214)
CTRL_AQUA: RGB = (92, 198, 224)
CTRL_AMBER: RGB = (232, 174, 78)


def make_panel_canvas(base: RGB, seed: int) -> list[list[RGBA]]:
    img: list[list[RGBA]] = [[(0, 0, 0, 255) for _ in range(16)] for _ in range(16)]
    for y in range(16):
        for x in range(16):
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
            img[y][x] = shift_rgba(base, d)
    return img


def draw_rect(img: list[list[RGBA]], x0: int, y0: int, x1: int, y1: int, col: RGBA) -> None:
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img[y][x] = col


def draw_recessed_box(img: list[list[RGBA]], x0: int, y0: int, x1: int, y1: int, base: RGB, fill: RGBA) -> None:
    for x in range(x0, x1 + 1):
        img[y0][x] = shift_rgba(base, -26)
        img[y1][x] = shift_rgba(base, 10)
    for y in range(y0, y1 + 1):
        img[y][x0] = shift_rgba(base, -22)
        img[y][x1] = shift_rgba(base, 8)
    for y in range(y0 + 1, y1):
        for x in range(x0 + 1, x1):
            img[y][x] = fill


def put_rivets(img: list[list[RGBA]], col: RGB, coords=((2, 2), (13, 2), (2, 13), (13, 13))) -> None:
    for rx, ry in coords:
        img[ry][rx] = shift_rgba(col, 6)


def make_ctrl_front(active: bool) -> list[list[RGBA]]:
    """Front face: recessed octagonal eye socket + 3-channel status strip."""
    img = make_panel_canvas(CTRL_BASE, 501)
    put_rivets(img, CTRL_ACCENT)

    chamber_bg = (30, 34, 44, 255) if not active else (36, 40, 56, 255)
    draw_recessed_box(img, 3, 2, 12, 10, CTRL_BASE, chamber_bg)

    # Copper clasps at 4 cardinal socket grips
    clasp = shift_rgba(CTRL_ACCENT, 12 if active else -4)
    for cx, cy in ((7, 2), (8, 2), (7, 10), (8, 10), (3, 6), (12, 6)):
        img[cy][cx] = clasp

    # Octagonal inner eye-socket ring
    ring_col = (94, 100, 114, 255) if not active else (174, 146, 104, 255)
    for rx, ry in (
        (6, 4), (7, 4), (8, 4), (9, 4),
        (5, 5), (10, 5),
        (5, 6), (10, 6),
        (5, 7), (10, 7),
        (6, 8), (7, 8), (8, 8), (9, 8),
    ):
        img[ry][rx] = ring_col

    # Inner cradle
    draw_rect(img, 6, 5, 9, 7, (22, 24, 34, 255) if not active else (58, 52, 74, 255))
    if active:
        img[6][7] = (240, 208, 148, 255)
        img[6][8] = (240, 208, 148, 255)
        img[5][7] = (176, 152, 118, 255)
        img[7][8] = (176, 152, 118, 255)
    else:
        img[6][7] = (46, 52, 64, 255)
        img[6][8] = (40, 46, 58, 255)

    # Lower status bar recess (FE / Mana / Source indicators)
    draw_recessed_box(img, 3, 11, 12, 14, CTRL_BASE, (30, 34, 40, 255))
    if active:
        img[12][4] = shift_rgba(CTRL_AMBER, -40)
        img[12][5] = rgba(CTRL_AMBER)
        img[12][7] = shift_rgba(CTRL_AQUA, -40)
        img[12][8] = rgba(CTRL_AQUA)
        img[12][10] = shift_rgba(CTRL_AMETHYST, -40)
        img[12][11] = rgba(CTRL_AMETHYST)
    else:
        for px in (4, 5, 7, 8, 10, 11):
            img[12][px] = (54, 60, 70, 255)
    return img


def make_ctrl_front_emissive() -> list[list[RGBA]]:
    """Exactly 5 opaque emissive pixels matching the 16-controller 5/15 emissive contract."""
    img: list[list[RGBA]] = [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]
    # 2 eye-socket focal pixels + 3 energy-channel status pixels = exact 5 pixels
    img[6][7] = (240, 208, 148, 255)
    img[6][8] = (240, 208, 148, 255)
    img[12][5] = rgba(CTRL_AMBER)
    img[12][8] = rgba(CTRL_AQUA)
    img[12][11] = rgba(CTRL_AMETHYST)
    return img


def make_ctrl_side() -> list[list[RGBA]]:
    """Side face: horizontal cooling louvers with copper rivets and horizontal trim."""
    img = make_panel_canvas(CTRL_BASE, 511)
    put_rivets(img, CTRL_ACCENT)
    for y in (4, 6, 8, 10):
        for x in range(3, 13):
            img[y][x] = shift_rgba(CTRL_BASE, -34)
            img[y + 1][x] = shift_rgba(CTRL_BASE, 8)
    for x in range(5, 11):
        img[2][x] = shift_rgba(CTRL_ACCENT, -6)
        img[13][x] = shift_rgba(CTRL_ACCENT, -12)
    return img


def make_ctrl_back() -> list[list[RGBA]]:
    """Back face: centered conduit interface socket."""
    img = make_panel_canvas(CTRL_BASE, 523)
    put_rivets(img, CTRL_ACCENT)
    draw_recessed_box(img, 4, 4, 11, 11, CTRL_BASE, shift_rgba(CTRL_BASE, -20))
    draw_rect(img, 6, 6, 9, 9, (30, 34, 40, 255))
    img[7][7] = shift_rgba(CTRL_ACCENT, -8)
    img[7][8] = shift_rgba(CTRL_AQUA, -42)
    img[8][7] = shift_rgba(CTRL_AQUA, -42)
    img[8][8] = shift_rgba(CTRL_ACCENT, -8)
    for cx, cy in ((5, 5), (10, 5), (5, 10), (10, 10)):
        img[cy][cx] = shift_rgba(CTRL_ACCENT, 2)
    return img


def make_ctrl_top() -> list[list[RGBA]]:
    """Top face: recessed altar eye pedestal seat with diagonal alignment channels."""
    img = make_panel_canvas(CTRL_BASE, 537)
    put_rivets(img, CTRL_ACCENT)
    draw_recessed_box(img, 3, 3, 12, 12, CTRL_BASE, shift_rgba(CTRL_BASE, -10))
    # 4 diagonal alignment grooves pointing to central eye cradle
    for d in (4, 5):
        img[d][d] = shift_rgba(CTRL_ACCENT, -8)
        img[d][15 - d] = shift_rgba(CTRL_ACCENT, -8)
        img[15 - d][d] = shift_rgba(CTRL_ACCENT, -8)
        img[15 - d][15 - d] = shift_rgba(CTRL_ACCENT, -8)
    # Recessed eye seat ring
    draw_recessed_box(img, 5, 5, 10, 10, CTRL_BASE, (34, 38, 48, 255))
    for rx, ry in ((7, 5), (8, 5), (7, 10), (8, 10), (5, 7), (5, 8), (10, 7), (10, 8)):
        img[ry][rx] = shift_rgba(CTRL_ACCENT, 8)
    draw_rect(img, 7, 7, 8, 8, (64, 70, 86, 255))
    return img


def make_ctrl_bottom() -> list[list[RGBA]]:
    """Bottom face: matte deepslate baseplate with 8 muted rivets and cross brace."""
    dark_base = (CTRL_BASE[0] - 10, CTRL_BASE[1] - 10, CTRL_BASE[2] - 10)
    matte_rivet = (CTRL_BASE[0] - 24, CTRL_BASE[1] - 22, CTRL_BASE[2] - 20)
    img = make_panel_canvas(dark_base, 553)
    put_rivets(
        img,
        matte_rivet,
        coords=((2, 2), (13, 2), (2, 13), (13, 13), (7, 2), (8, 13), (2, 8), (13, 7)),
    )
    draw_recessed_box(img, 4, 4, 11, 11, dark_base, shift_rgba(dark_base, -12))
    for i in range(5, 11):
        img[i][7] = shift_rgba(dark_base, -22)
        img[i][8] = shift_rgba(dark_base, -22)
        img[7][i] = shift_rgba(dark_base, -22)
        img[8][i] = shift_rgba(dark_base, -22)
    return img


def build_controller_models() -> None:
    name = "dimensional_ascension_station"
    idle_model = {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": f"cmnh:block/{name}_side",
            "north": f"cmnh:block/{name}_front",
            "south": f"cmnh:block/{name}_back",
            "east": f"cmnh:block/{name}_side",
            "west": f"cmnh:block/{name}_side",
            "up": f"cmnh:block/{name}_top",
            "down": f"cmnh:block/{name}_bottom",
        },
    }
    active_model = {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": f"cmnh:block/{name}_side",
            "north": f"cmnh:block/{name}_front_active",
            "south": f"cmnh:block/{name}_back",
            "east": f"cmnh:block/{name}_side",
            "west": f"cmnh:block/{name}_side",
            "up": f"cmnh:block/{name}_top",
            "down": f"cmnh:block/{name}_bottom",
            "emissive": f"cmnh:block/{name}_front_emissive",
        },
        "elements": [
            {
                "from": [0, 0, 0],
                "to": [16, 16, 16],
                "faces": {
                    face: {"uv": [0, 0, 16, 16], "texture": f"#{face}", "cullface": face}
                    for face in ("down", "up", "north", "south", "west", "east")
                },
            },
            {
                "from": [0, 0, -0.01],
                "to": [16, 16, 0],
                "shade": False,
                "light_emission": 5,
                "neoforge_data": {
                    "block_light": 5,
                    "sky_light": 0,
                    "ambient_occlusion": False,
                },
                "faces": {
                    "north": {
                        "uv": [0, 0, 16, 16],
                        "texture": "#emissive",
                        "cullface": "north",
                        "neoforge_data": {
                            "block_light": 5,
                            "sky_light": 0,
                            "ambient_occlusion": False,
                        },
                    }
                },
            },
        ],
    }
    write_json(CTRL_MODEL_DIR / f"{name}.json", idle_model)
    write_json(CTRL_MODEL_DIR / f"{name}_active.json", active_model)


def copy_frozen_specs() -> None:
    pairs = [
        (
            DESIGN_DIR / "11-维度裂缝特效规格.json",
            MOD_CMNH_ASSETS / "dimensional_rift_effects.json",
        ),
        (
            DESIGN_DIR / "11-维度飞升基站蓝图.json",
            MOD_CMNH_ASSETS / "dimensional_ascension_blueprint.json",
        ),
    ]
    for src, dst in pairs:
        if not src.is_file():
            raise FileNotFoundError(f"Missing frozen design spec: {src}")
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(src, dst)
        src_sha = hashlib.sha256(src.read_bytes()).hexdigest()
        dst_sha = hashlib.sha256(dst.read_bytes()).hexdigest()
        if src_sha != dst_sha:
            raise RuntimeError(f"SHA-256 mismatch after copying {src.name}: {dst_sha} != {src_sha}")
        print(f"copied {dst.relative_to(REPO_ROOT)} (sha256={dst_sha[:16]}...)")


def main() -> None:
    # 1. Seven animated 16x256 eyes + .png.mcmeta + item models
    for spec in EYE_SPECS:
        eye_id = spec["id"]
        strip = draw_eye_strip(spec, EYE_FRAMES)
        assert len(strip) == 16 * EYE_FRAMES and len(strip[0]) == 16, (
            f"{eye_id} strip must be 16x{16 * EYE_FRAMES}, got {len(strip[0])}x{len(strip)}"
        )
        frame_hashes = {
            hashlib.sha256(
                bytes(c for row in strip[f * 16 : (f + 1) * 16] for px in row for c in px)
            ).hexdigest()
            for f in range(EYE_FRAMES)
        }
        assert len(frame_hashes) > 1, f"{eye_id} animation frames must not all be identical"
        write_png(EYE_TEX_DIR / f"{eye_id}.png", strip)
        write_json(EYE_TEX_DIR / f"{eye_id}.png.mcmeta", EYE_ANIM_MCMETA)
        write_json(
            EYE_MODEL_DIR / f"{eye_id}.json",
            {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"cmnh:item/{eye_id}"},
            },
        )
    print(
        f"generated {len(EYE_SPECS)} animated 16x{16 * EYE_FRAMES} dimensional eye PNGs + .png.mcmeta + item models "
        f"(backend={'PIL' if HAS_PIL else 'stdlib'})"
    )

    # 2. Controller 6 distinct faces + front_active + 5px front_emissive + models
    name = "dimensional_ascension_station"
    faces = {
        "front": make_ctrl_front(active=False),
        "front_active": make_ctrl_front(active=True),
        "front_emissive": make_ctrl_front_emissive(),
        "side": make_ctrl_side(),
        "back": make_ctrl_back(),
        "top": make_ctrl_top(),
        "bottom": make_ctrl_bottom(),
    }
    for suffix, pixels in faces.items():
        write_png(CTRL_TEX_DIR / f"{name}_{suffix}.png", pixels)

    # Self-verify emissive 5px rule & 6 distinct face rule
    em_opaque = sum(1 for row in faces["front_emissive"] for px in row if px[3] > 0)
    assert em_opaque == 5, f"front_emissive must have exact 5 opaque pixels, got {em_opaque}"
    distinct_hashes = {
        hashlib.sha256(bytes(c for row in faces[k] for px in row for c in px)).hexdigest()
        for k in ("front", "side", "back", "top", "bottom")
    }
    assert len(distinct_hashes) == 5, "controller faces (front/side/back/top/bottom) must all be distinct"
    build_controller_models()
    print(f"generated {name} 7 textures (emissive={em_opaque}px) + 2 block models")

    # 3. Copy frozen 11.2 specs byte-for-byte
    copy_frozen_specs()


if __name__ == "__main__":
    main()

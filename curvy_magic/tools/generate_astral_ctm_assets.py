#!/usr/bin/env python3
"""Generate Athena 5-tile Full-Cube CTM textures and blockstate/model JSONs for cmnh:astral_frame,
and remove retired KubeJS cmnh:astral_rift_portal block assets."""

from __future__ import annotations

import json
import struct
import zlib
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent.parent
CMNH_ASSETS = REPO_ROOT / "kubejs" / "assets" / "cmnh"


def write_png(path: Path, width: int, height: int, pixels: list[tuple[int, int, int, int]]) -> None:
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
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.write_bytes(png)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def base_stone_pixel(x: int, y: int) -> tuple[int, int, int, int]:
    """Tileable deep-violet polished arcane stone with subtle stone grain."""
    # Periodic 16x16 smooth stone shading so adjacent CTM tiles blend with zero seam
    wave = ((x * 3 + y * 5) % 7) - 3
    diag = ((x + y) % 8) - 4
    r = 33 + wave + (diag // 2)
    g = 21 + (wave // 2) + (diag // 3)
    b = 54 + wave + (diag // 2)
    if (x * 7 + y * 11) % 19 == 0:
        r += 4
        g += 3
        b += 7
    elif (x * 13 + y * 5) % 23 == 0:
        r -= 3
        g -= 2
        b -= 5
    return (max(18, min(52, r)), max(12, min(36, g)), max(34, min(78, b)), 255)


def make_empty() -> list[tuple[int, int, int, int]]:
    return [base_stone_pixel(x, y) for y in range(16) for x in range(16)]


# Exact 3px gilded arcane trim palette
C_BEVEL_HI = (172, 128, 40, 255)    # outer top / left bevel
C_BEVEL_LO = (138, 98, 26, 255)     # outer bottom / right bevel
C_GOLD_HI = (242, 200, 82, 255)     # bright auric gold rail (top / left)
C_GOLD_GLINT = (254, 224, 122, 255) # subtle periodic gold specular
C_GOLD_LO = (218, 174, 58, 255)     # warm auric gold rail (bottom / right)
C_VIOLET_HI = (114, 70, 184, 255)   # glowing arcane channel (top / left)
C_VIOLET_LO = (98, 58, 164, 255)    # glowing arcane channel (bottom / right)
C_JEWEL = (154, 102, 232, 255)      # inner 90-degree mitered corner jewel


def apply_top_rail(buf: list[tuple[int, int, int, int]], x0: int = 0, x1: int = 16) -> None:
    for x in range(x0, x1):
        buf[0 * 16 + x] = C_BEVEL_HI
        buf[1 * 16 + x] = C_GOLD_GLINT if (x in (4, 11)) else C_GOLD_HI
        buf[2 * 16 + x] = C_VIOLET_HI


def apply_bottom_rail(buf: list[tuple[int, int, int, int]], x0: int = 0, x1: int = 16) -> None:
    for x in range(x0, x1):
        buf[13 * 16 + x] = C_VIOLET_LO
        buf[14 * 16 + x] = C_GOLD_LO
        buf[15 * 16 + x] = C_BEVEL_LO


def apply_left_rail(buf: list[tuple[int, int, int, int]], y0: int = 0, y1: int = 16) -> None:
    for y in range(y0, y1):
        buf[y * 16 + 0] = C_BEVEL_HI
        buf[y * 16 + 1] = C_GOLD_GLINT if (y in (4, 11)) else C_GOLD_HI
        buf[y * 16 + 2] = C_VIOLET_HI


def apply_right_rail(buf: list[tuple[int, int, int, int]], y0: int = 0, y1: int = 16) -> None:
    for y in range(y0, y1):
        buf[y * 16 + 13] = C_VIOLET_LO
        buf[y * 16 + 14] = C_GOLD_LO
        buf[y * 16 + 15] = C_BEVEL_LO


def make_horizontal() -> list[tuple[int, int, int, int]]:
    buf = make_empty()
    apply_top_rail(buf)
    apply_bottom_rail(buf)
    return buf


def make_vertical() -> list[tuple[int, int, int, int]]:
    buf = make_empty()
    apply_left_rail(buf)
    apply_right_rail(buf)
    return buf


def make_center() -> list[tuple[int, int, int, int]]:
    """Internal concave 90-degree corners where horizontal & vertical rails meet around an opening."""
    buf = make_empty()
    # Top-left concave miter (0..2, 0..2): top edge meets left edge
    buf[0 * 16 + 0] = C_BEVEL_HI
    buf[0 * 16 + 1] = C_GOLD_HI
    buf[1 * 16 + 0] = C_GOLD_HI
    buf[1 * 16 + 1] = C_GOLD_GLINT
    buf[0 * 16 + 2] = C_VIOLET_HI
    buf[2 * 16 + 0] = C_VIOLET_HI
    buf[1 * 16 + 2] = C_VIOLET_HI
    buf[2 * 16 + 1] = C_VIOLET_HI
    buf[2 * 16 + 2] = C_JEWEL

    # Top-right concave miter (13..15, 0..2): top rail from right meets right rail from above
    buf[0 * 16 + 15] = C_BEVEL_LO
    buf[0 * 16 + 14] = C_GOLD_LO
    buf[1 * 16 + 15] = C_BEVEL_HI
    buf[1 * 16 + 14] = C_GOLD_HI
    buf[0 * 16 + 13] = C_VIOLET_LO
    buf[2 * 16 + 15] = C_VIOLET_HI
    buf[1 * 16 + 13] = C_VIOLET_LO
    buf[2 * 16 + 14] = C_VIOLET_HI
    buf[2 * 16 + 13] = C_JEWEL

    # Bottom-left concave miter (0..2, 13..15): bottom rail from left meets left rail from below
    buf[15 * 16 + 0] = C_BEVEL_HI
    buf[14 * 16 + 0] = C_BEVEL_LO
    buf[15 * 16 + 1] = C_GOLD_HI
    buf[14 * 16 + 1] = C_GOLD_LO
    buf[15 * 16 + 2] = C_VIOLET_HI
    buf[13 * 16 + 0] = C_VIOLET_LO
    buf[14 * 16 + 2] = C_VIOLET_LO
    buf[13 * 16 + 1] = C_VIOLET_LO
    buf[13 * 16 + 2] = C_JEWEL

    # Bottom-right concave miter (13..15, 13..15): bottom edge meets right edge
    buf[15 * 16 + 15] = C_BEVEL_LO
    buf[15 * 16 + 14] = C_GOLD_LO
    buf[14 * 16 + 15] = C_GOLD_LO
    buf[14 * 16 + 14] = C_GOLD_LO
    buf[15 * 16 + 13] = C_VIOLET_LO
    buf[13 * 16 + 15] = C_VIOLET_LO
    buf[14 * 16 + 13] = C_VIOLET_LO
    buf[13 * 16 + 14] = C_VIOLET_LO
    buf[13 * 16 + 13] = C_JEWEL
    return buf


def make_particle() -> list[tuple[int, int, int, int]]:
    """Standalone block & convex outer 90-degree corners: 4-sided mitered gilded frame, clean stone interior."""
    buf = make_empty()
    apply_top_rail(buf)
    apply_bottom_rail(buf)
    apply_left_rail(buf, 3, 13)
    apply_right_rail(buf, 3, 13)

    # Clean 4 outer mitered 3x3 corners so horizontal and vertical rails meet seamlessly
    # Top-left (0..2, 0..2)
    buf[0 * 16 + 0] = C_BEVEL_HI
    buf[1 * 16 + 0] = C_BEVEL_HI
    buf[2 * 16 + 0] = C_BEVEL_HI
    buf[1 * 16 + 1] = C_GOLD_GLINT
    buf[2 * 16 + 1] = C_GOLD_HI
    buf[2 * 16 + 2] = C_VIOLET_HI

    # Top-right (13..15, 0..2)
    buf[0 * 16 + 15] = C_BEVEL_HI
    buf[1 * 16 + 15] = C_BEVEL_LO
    buf[2 * 16 + 15] = C_BEVEL_LO
    buf[1 * 16 + 14] = C_GOLD_HI
    buf[2 * 16 + 14] = C_GOLD_LO
    buf[2 * 16 + 13] = C_VIOLET_LO

    # Bottom-left (0..2, 13..15)
    buf[13 * 16 + 0] = C_BEVEL_HI
    buf[14 * 16 + 0] = C_BEVEL_HI
    buf[15 * 16 + 0] = C_BEVEL_LO
    buf[13 * 16 + 1] = C_GOLD_HI
    buf[14 * 16 + 1] = C_GOLD_LO
    buf[13 * 16 + 2] = C_VIOLET_HI

    # Bottom-right (13..15, 13..15)
    buf[13 * 16 + 15] = C_BEVEL_LO
    buf[14 * 16 + 15] = C_BEVEL_LO
    buf[15 * 16 + 15] = C_BEVEL_LO
    buf[13 * 16 + 14] = C_GOLD_LO
    buf[14 * 16 + 14] = C_GOLD_LO
    buf[13 * 16 + 13] = C_VIOLET_LO

    # Subtle outer corner golden rivets at (3,3), (12,3), (3,12), (12,12)
    for rx, ry in ((3, 3), (12, 3), (3, 12), (12, 12)):
        buf[ry * 16 + rx] = C_GOLD_LO
    return buf


def clean_retired_assets() -> None:
    retired = [
        CMNH_ASSETS / "blockstates" / "astral_rift_portal.json",
        CMNH_ASSETS / "models" / "block" / "astral_rift_portal.json",
        CMNH_ASSETS / "models" / "item" / "astral_rift_portal.json",
        CMNH_ASSETS / "textures" / "block" / "astral_frame_front.png",
        CMNH_ASSETS / "textures" / "block" / "astral_frame_back.png",
        CMNH_ASSETS / "textures" / "block" / "astral_frame_side.png",
        CMNH_ASSETS / "textures" / "block" / "astral_frame_top.png",
        CMNH_ASSETS / "textures" / "block" / "astral_frame_bottom.png",
    ]
    for p in retired:
        if p.exists():
            p.unlink()

    for lang_fn in ("zh_cn.json", "en_us.json"):
        lp = CMNH_ASSETS / "lang" / lang_fn
        if lp.is_file():
            data = json.loads(lp.read_text(encoding="utf-8"))
            if "block.cmnh.astral_rift_portal" in data:
                del data["block.cmnh.astral_rift_portal"]
                write_json(lp, data)


def main() -> None:
    clean_retired_assets()

    ctm_dir = CMNH_ASSETS / "textures" / "block" / "astral_frame_ctm"
    write_png(ctm_dir / "empty.png", 16, 16, make_empty())
    write_png(ctm_dir / "horizontal.png", 16, 16, make_horizontal())
    write_png(ctm_dir / "vertical.png", 16, 16, make_vertical())
    write_png(ctm_dir / "center.png", 16, 16, make_center())
    write_png(ctm_dir / "particle.png", 16, 16, make_particle())

    write_json(CMNH_ASSETS / "blockstates" / "astral_frame.json", {
        "variants": {
            "": {
                "model": "cmnh:block/astral_frame"
            }
        },
        "athena:loader": "athena:ctm",
        "ctm_textures": {
            "center": "cmnh:block/astral_frame_ctm/center",
            "empty": "cmnh:block/astral_frame_ctm/empty",
            "horizontal": "cmnh:block/astral_frame_ctm/horizontal",
            "vertical": "cmnh:block/astral_frame_ctm/vertical",
            "particle": "cmnh:block/astral_frame_ctm/particle"
        }
    })

    write_json(CMNH_ASSETS / "models" / "block" / "astral_frame.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {
            "all": "cmnh:block/astral_frame_ctm/particle"
        }
    })

    write_json(CMNH_ASSETS / "models" / "item" / "astral_frame.json", {
        "parent": "cmnh:block/astral_frame"
    })

    print("Generated Athena 5-tile CTM textures & blockstates for cmnh:astral_frame.")


if __name__ == "__main__":
    main()

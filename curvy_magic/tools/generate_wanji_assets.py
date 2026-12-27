#!/usr/bin/env python3
"""Generate clean 6-face identical (cube_all user exception) gilded starlight block texture,
full-cube models, blockstates, loot table, and lang entries for Wanji Starlight Portal."""

from __future__ import annotations

import json
import struct
import zlib
from pathlib import Path

CURVY_ROOT = Path(__file__).resolve().parent.parent
RES = CURVY_ROOT / "src" / "main" / "resources"
ASSETS = RES / "assets" / "curvy_magic"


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


def gen_clean_wanji_anchor_texture() -> None:
    tdir = ASSETS / "textures" / "block"
    # Clean up old 6-face / notch PNGs so JAR stays spotless
    for old_png in (
        "wanji_anchor_front.png",
        "wanji_anchor_back.png",
        "wanji_anchor_side.png",
        "wanji_anchor_top.png",
        "wanji_anchor_bottom.png",
        "wanji_anchor_notch.png",
    ):
        p = tdir / old_png
        if p.exists():
            p.unlink()

    # Refined vanilla-style brushed warm auric-gold casing block (clean, bright, architectural, zero dark eyes/stripes)
    c_edge_dark = (182, 132, 32, 255)
    c_edge_hi = (255, 240, 142, 255)
    c_frame = (232, 186, 52, 255)
    c_in_shadow = (208, 160, 40, 255)
    c_in_hi = (252, 224, 102, 255)

    buf = [(240, 198, 64, 255)] * 256

    def put(x: int, y: int, c: tuple[int, int, int, int]) -> None:
        if 0 <= x < 16 and 0 <= y < 16:
            buf[y * 16 + x] = c

    # Smooth diagonal brushed-gold inner panel gradient (x, y in 2..13)
    for y in range(16):
        for x in range(16):
            diag = x + y
            if diag < 9:
                put(x, y, (250, 218, 88, 255))
            elif diag < 14:
                put(x, y, (244, 206, 72, 255))
            elif diag < 20:
                put(x, y, (236, 192, 58, 255))
            else:
                put(x, y, (224, 176, 46, 255))

    # Outer 1px chamfered gold bevel
    for i in range(16):
        put(i, 0, c_edge_hi)
        put(0, i, c_edge_hi)
        put(i, 15, c_edge_dark)
        put(15, i, c_edge_dark)
    put(0, 15, c_frame)
    put(15, 0, c_frame)

    # Subtle recessed inner border line at 2..13
    for i in range(2, 14):
        put(i, 2, c_in_shadow)
        put(2, i, c_in_shadow)
        put(i, 13, c_in_hi)
        put(13, i, c_in_hi)

    # Neat subtle golden rivets at the 4 corners (3,3), (12,3), (3,12), (12,12)
    for rx, ry in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(rx, ry, c_edge_hi)

    # Soft central diamond specular glint in warm pale gold (no harsh dark pixels!)
    for px, py in ((7, 7), (8, 7), (7, 8)):
        put(px, py, (255, 242, 156, 255))
    put(8, 8, (246, 212, 82, 255))

    write_png(tdir / "wanji_anchor.png", 16, 16, buf)


def gen_models() -> None:
    mdir = ASSETS / "models" / "block"
    # Remove old active L-clamp models
    for p in mdir.glob("wanji_anchor_active_*.json"):
        p.unlink()

    write_json(mdir / "wanji_portal_anchor.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {
            "all": "curvy_magic:block/wanji_anchor"
        }
    })

    variants = {}
    for active in ("false", "true"):
        for ax in ("x", "z"):
            for cr in ("bottom_left", "bottom_right", "top_left", "top_right"):
                for fc in ("north", "east", "south", "west"):
                    variants[f"active={active},axis={ax},corner={cr},facing={fc}"] = {
                        "model": "curvy_magic:block/wanji_portal_anchor"
                    }
    write_json(ASSETS / "blockstates" / "wanji_portal_anchor.json", {"variants": variants})

    write_json(ASSETS / "models" / "item" / "wanji_portal_anchor.json", {
        "parent": "curvy_magic:block/wanji_portal_anchor"
    })

    write_json(mdir / "wanji_portal_curtain.json", {
        "textures": {"particle": "curvy_magic:block/wanji_anchor"}
    })


if __name__ == "__main__":
    gen_clean_wanji_anchor_texture()
    gen_models()
    print("Generated clean 6-face cube_all Wanji Starlight Portal anchor texture and full-cube models.")

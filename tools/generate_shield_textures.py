#!/usr/bin/env python3
"""
Generate soft industrial/arcane-metal 16x16 RGBA item textures, item models,
and a 16x enlarged checkerboard comparison preview sheet for the 4 tiers of
Magic Field Shields (kubejs:magic_field_shield_1..4).

Deterministic & idempotent (pure Python stdlib: zlib + struct).
"""
import json
import os
import struct
import zlib

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(REPO, "kubejs", "assets", "kubejs", "textures", "item")
MODEL_DIR = os.path.join(REPO, "kubejs", "assets", "kubejs", "models", "item")
PREVIEW_PATH = os.path.join(REPO, "simcreative", "docs", "magic_field_shields_preview.png")


class RgbaCanvas:
    def __init__(self, w, h, bg=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.rows = [[bg for _ in range(w)] for _ in range(h)]

    def load(self):
        return self

    def __getitem__(self, xy):
        x, y = xy
        return self.rows[y][x]

    def __setitem__(self, xy, val):
        x, y = xy
        if 0 <= x < self.w and 0 <= y < self.h:
            self.rows[y][x] = val

    def fill_rect(self, x0, y0, x1, y1, col):
        for y in range(max(0, y0), min(self.h, y1 + 1)):
            row = self.rows[y]
            for x in range(max(0, x0), min(self.w, x1 + 1)):
                row[x] = col

    def outline_rect(self, x0, y0, x1, y1, col):
        for x in range(x0, x1 + 1):
            self[x, y0] = col
            self[x, y1] = col
        for y in range(y0, y1 + 1):
            self[x0, y] = col
            self[x1, y] = col

    def composite_scaled(self, src, ox, oy, scale):
        for sy in range(src.h):
            for sx in range(src.w):
                sr, sg, sb, sa = src.rows[sy][sx]
                if sa == 0:
                    continue
                for dy in range(scale):
                    ty = oy + sy * scale + dy
                    if not (0 <= ty < self.h):
                        continue
                    row = self.rows[ty]
                    for dx in range(scale):
                        tx = ox + sx * scale + dx
                        if not (0 <= tx < self.w):
                            continue
                        if sa == 255:
                            row[tx] = (sr, sg, sb, 255)
                        else:
                            dr, dg, db, da = row[tx]
                            af = sa / 255.0
                            row[tx] = (
                                int(round(sr * af + dr * (1.0 - af))),
                                int(round(sg * af + dg * (1.0 - af))),
                                int(round(sb * af + db * (1.0 - af))),
                                max(da, sa),
                            )

    def save(self, path):
        raw = bytearray()
        for y in range(self.h):
            raw.append(0)
            for r, g, b, a in self.rows[y]:
                raw.extend((r, g, b, a))

        def chunk(tag, data):
            c = tag + data
            return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)

        ihdr = struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)
        png = (
            b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
            + chunk(b"IEND", b"")
        )
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(png)


def hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def blend(c1, c2, t):
    return (
        int(round(c1[0] + (c2[0] - c1[0]) * t)),
        int(round(c1[1] + (c2[1] - c1[1]) * t)),
        int(round(c1[2] + (c2[2] - c1[2]) * t)),
        255,
    )


def rgba(rgb, a=255):
    return (rgb[0], rgb[1], rgb[2], a)


TIERS = [
    {
        "tier": 1,
        "id": "magic_field_shield_1",
        "label": "Tier I  #65E5CD",
        "core_hex": "#65e5cd",
        "metal_out": (34, 42, 48),
        "metal_base": (82, 96, 108),
        "metal_hi": (128, 146, 158),
        "metal_lo": (54, 64, 74),
        "rivet": (176, 190, 196),
        "recess": (26, 38, 42),
        "pips": [8],
    },
    {
        "tier": 2,
        "id": "magic_field_shield_2",
        "label": "Tier II #84BEFF",
        "core_hex": "#84beff",
        "metal_out": (32, 40, 56),
        "metal_base": (86, 102, 126),
        "metal_hi": (138, 158, 186),
        "metal_lo": (56, 68, 88),
        "rivet": (192, 206, 224),
        "recess": (24, 34, 52),
        "pips": [6, 10],
    },
    {
        "tier": 3,
        "id": "magic_field_shield_3",
        "label": "Tier III #FF9965",
        "core_hex": "#ff9965",
        "metal_out": (46, 34, 34),
        "metal_base": (106, 82, 74),
        "metal_hi": (156, 124, 108),
        "metal_lo": (72, 54, 48),
        "rivet": (212, 174, 124),
        "recess": (42, 26, 24),
        "pips": [6, 8, 10],
    },
    {
        "tier": 4,
        "id": "magic_field_shield_4",
        "label": "Tier IV #CF9BFF",
        "core_hex": "#cf9bff",
        "metal_out": (36, 28, 48),
        "metal_base": (86, 70, 110),
        "metal_hi": (138, 116, 168),
        "metal_lo": (56, 44, 76),
        "rivet": (218, 188, 134),
        "recess": (30, 20, 46),
        "pips": [5, 7, 9, 11],
    },
]

# Soft rounded industrial-arcane shield silhouette centered on x=8 (width 13: x=2..14, y=1..14)
# Corners (0..1,0..1), (15,0..1), (0..2,14..15), (14..15,14..15) stay cleanly transparent.
SHIELD_ROWS = {
    1:  (4, 12),
    2:  (3, 13),
    3:  (2, 14),
    4:  (2, 14),
    5:  (2, 14),
    6:  (2, 14),
    7:  (2, 14),
    8:  (2, 14),
    9:  (3, 13),
    10: (3, 13),
    11: (4, 12),
    12: (5, 11),
    13: (6, 10),
    14: (7, 9),
}


def draw_shield(spec):
    img = RgbaCanvas(16, 16, (0, 0, 0, 0))
    px = img.load()

    core_rgb = hex_to_rgb(spec["core_hex"])
    core_main = rgba(core_rgb)
    core_hi = blend(core_rgb, (255, 255, 255), 0.52)
    core_peak = blend(core_rgb, (255, 255, 255), 0.78)
    core_mid = blend(core_rgb, spec["recess"], 0.32)
    core_halo = blend(core_rgb, spec["recess"], 0.62)
    pip_col = blend(core_rgb, (255, 255, 255), 0.60)

    out_col = rgba(spec["metal_out"])
    base_col = rgba(spec["metal_base"])
    hi_col = rgba(spec["metal_hi"])
    lo_col = rgba(spec["metal_lo"])
    rivet_col = rgba(spec["rivet"])
    recess_col = rgba(spec["recess"])

    inside = set()
    for y, (x0, x1) in SHIELD_ROWS.items():
        for x in range(x0, x1 + 1):
            inside.add((x, y))

    # 1. Outer silhouette & metallic bevel
    for (x, y) in inside:
        is_border = any((x + dx, y + dy) not in inside for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)))
        if is_border:
            px[x, y] = out_col
        else:
            px[x, y] = base_col

    # 2. Top-left chamfer highlight & bottom-right soft shadow inside the metal rim
    for (x, y) in inside:
        if px[x, y] == out_col:
            continue
        top_edge = (x, y - 1) in inside and px[x, y - 1] == out_col
        left_edge = (x - 1, y) in inside and px[x - 1, y] == out_col
        bot_edge = (x, y + 1) in inside and px[x, y + 1] == out_col
        right_edge = (x + 1, y) in inside and px[x + 1, y] == out_col
        if (top_edge or left_edge) and not (bot_edge or right_edge):
            px[x, y] = hi_col
        elif bot_edge or right_edge:
            px[x, y] = lo_col

    # 3. Matte corner rivets on the armor shoulders & lower bezel
    for rx, ry in ((3, 4), (13, 4), (4, 10), (12, 10)):
        if (rx, ry) in inside:
            px[rx, ry] = rivet_col

    # 4. Recessed dark inner socket housing the crystal core
    recess_rows = {
        4:  (5, 11),
        5:  (4, 12),
        6:  (4, 12),
        7:  (4, 12),
        8:  (4, 12),
        9:  (5, 11),
        10: (5, 11),
        11: (6, 10),
        12: (7, 9),
    }
    for y, (x0, x1) in recess_rows.items():
        for x in range(x0, x1 + 1):
            px[x, y] = recess_col

    # Subtle inner bevel around socket
    for x in range(5, 12):
        px[x, 4] = out_col
    for y in range(5, 9):
        px[4, y] = out_col
        px[12, y] = hi_col
    px[5, 9] = out_col
    px[11, 9] = hi_col
    px[6, 11] = lo_col
    px[10, 11] = hi_col
    px[8, 12] = hi_col

    # 5. Soft glow halo inside recess around crystal
    halo_coords = [
        (8, 5), (7, 5), (9, 5),
        (6, 6), (10, 6),
        (5, 7), (11, 7),
        (6, 8), (10, 8),
        (6, 9), (10, 9),
        (7, 10), (9, 10),
        (8, 11),
    ]
    for hx, hy in halo_coords:
        px[hx, hy] = core_halo

    # 6. Faceted central crystal core (diamond-shield gem)
    # Outer facets
    for cx, cy in ((8, 5), (7, 6), (9, 6), (6, 7), (10, 7), (7, 8), (9, 8), (7, 9), (9, 9), (8, 10)):
        px[cx, cy] = core_mid
    # Bright main crystal body
    for cx, cy in ((8, 6), (7, 7), (8, 7), (9, 7), (8, 8), (8, 9)):
        px[cx, cy] = core_main
    # Upper-left specular facet & center peak highlight
    px[7, 6] = core_hi
    px[8, 6] = core_hi
    px[7, 7] = core_hi
    px[8, 7] = core_peak

    # 7. Crisp tier crest pips along upper metal crown (y=2, dark notch bar y=2..3)
    for x in range(4, 13):
        px[x, 2] = out_col
    for pip_x in spec["pips"]:
        px[pip_x, 2] = pip_col
        # Soft reflection directly below each pip on the inner crown bevel
        px[pip_x, 3] = blend(core_rgb, spec["metal_hi"], 0.45)

    return img


def build_preview_sheet(images):
    scale = 16
    icon_px = 16 * scale  # 256x256 per icon
    pad = 28
    label_h = 34
    header_h = 28
    cols = len(images)
    width = pad + cols * (icon_px + pad)
    height = header_h + icon_px + label_h + pad

    sheet = RgbaCanvas(width, height, (24, 27, 34, 255))

    checker_size = 16
    c_light = (56, 62, 72, 255)
    c_dark = (40, 45, 54, 255)

    for idx, (spec, img) in enumerate(images):
        ox = pad + idx * (icon_px + pad)
        oy = header_h

        for cy in range(0, icon_px, checker_size):
            for cx in range(0, icon_px, checker_size):
                col = c_light if ((cx // checker_size) + (cy // checker_size)) % 2 == 0 else c_dark
                sheet.fill_rect(ox + cx, oy + cy, ox + cx + checker_size - 1, oy + cy + checker_size - 1, col)

        sheet.outline_rect(ox - 1, oy - 1, ox + icon_px, oy + icon_px, (96, 108, 126, 255))
        sheet.composite_scaled(img, ox, oy, scale)

        # Tier color bar + tier pips indicator bar below each icon
        swatch_rgb = hex_to_rgb(spec["core_hex"])
        sheet.fill_rect(ox, oy + icon_px + 10, ox + icon_px - 1, oy + icon_px + 18, rgba(swatch_rgb))
        sheet.outline_rect(ox, oy + icon_px + 10, ox + icon_px - 1, oy + icon_px + 18, (220, 224, 232, 255))
        for p in range(spec["tier"]):
            px0 = ox + p * 18
            sheet.fill_rect(px0, oy + icon_px + 23, px0 + 12, oy + icon_px + 29, rgba(swatch_rgb))

    sheet.save(PREVIEW_PATH)


def main():
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(MODEL_DIR, exist_ok=True)

    rendered = []
    for spec in TIERS:
        name = spec["id"]
        img = draw_shield(spec)
        tex_path = os.path.join(TEX_DIR, f"{name}.png")
        img.save(tex_path)

        model_path = os.path.join(MODEL_DIR, f"{name}.json")
        model = {
            "parent": "minecraft:item/generated",
            "textures": {
                "layer0": f"kubejs:item/{name}"
            }
        }
        with open(model_path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(model, f, indent=2)
            f.write("\n")

        rendered.append((spec, img))

    build_preview_sheet(rendered)
    print(f"Generated {len(rendered)} shield textures, models, and preview: {PREVIEW_PATH}")


if __name__ == "__main__":
    main()

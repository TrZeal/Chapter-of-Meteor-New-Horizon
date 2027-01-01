#!/usr/bin/env python3
"""
Deterministic, idempotent pure-Python (stdlib zlib + struct + math) generator for:
  - 7 crisp 16x16 vanilla-Minecraft hard-edge pixel-art dimension spatial textures:
      simcreative/src/main/resources/assets/cmnh/textures/effect/rift_void_{nether,end,moon,mars,venus,mercury,glacio}.png
  - 5 iconic chunky Minecraft-style 64x48 (4x3 grid of 16x16 faces on an 8x8 super-pixel grid) 3D cube planet textures:
      simcreative/src/main/resources/assets/cmnh/textures/effect/rift_planet_{moon,mars,venus,mercury,glacio}.png
  - 1 exact 1:1:1 isometric Minecraft block comparison preview sheet:
      simcreative/docs/rift_void_and_planets_preview.png

Cube net layout inside each 64x48 planet texture (4 cols x 3 rows of 16x16 faces):
  Col 0..3, Row 0:  [empty] [TOP (1,0)]   [BOTTOM (2,0)] [empty]
  Col 0..3, Row 1:  [NORTH (0,1)] [EAST (1,1)] [SOUTH (2,1)] [WEST (3,1)]
  Col 0..3, Row 2:  reserved padding
"""
import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
EFFECT_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "cmnh", "textures", "effect")
PREVIEW_PATH = os.path.join(ROOT, "docs", "rift_void_and_planets_preview.png")


class RgbaCanvas:
    def __init__(self, w, h, bg=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.rows = [[bg for _ in range(w)] for _ in range(h)]

    def __getitem__(self, xy):
        return self.rows[xy[1]][xy[0]]

    def __setitem__(self, xy, val):
        x, y = xy
        if 0 <= x < self.w and 0 <= y < self.h:
            self.rows[y][x] = val

    def fill_rect(self, x0, y0, x1, y1, col):
        for y in range(max(0, y0), min(self.h, y1 + 1)):
            row = self.rows[y]
            for x in range(max(0, x0), min(self.w, x1 + 1)):
                row[x] = col

    def composite_scaled(self, src, ox, oy, scale, src_rect=None):
        if src_rect is None:
            sx0, sy0, sw, sh = 0, 0, src.w, src.h
        else:
            sx0, sy0, sw, sh = src_rect
        for sy in range(sh):
            for sx in range(sw):
                sr, sg, sb, sa = src.rows[sy0 + sy][sx0 + sx]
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


def hx(s, a=255):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def shade(col, f):
    r, g, b, a = col
    return (min(255, int(round(r * f))), min(255, int(round(g * f))), min(255, int(round(b * f))), a)


# -----------------------------------------------------------------------------
# 1. 7 Crisp 16x16 Vanilla-MC Hard-Edge Void Spatial Textures (3-4 colors, zero blur)
# -----------------------------------------------------------------------------

VOID_GRID_NETHER = [
    "................",
    "..111...........",
    "..121......3....",
    "...........1....",
    "......11........",
    "....3.111.......",
    ".............11.",
    "....1........12.",
    "............111.",
    ".11.............",
    ".121.....3......",
    "..11............",
    ".......111......",
    "..3....121......",
    "...........11...",
    "................",
]

VOID_GRID_END = [
    "................",
    ".....111........",
    ".....121....3...",
    "................",
    ".3......11......",
    "........121.....",
    "..11............",
    "..121.......11..",
    "..11........11..",
    "......3.........",
    "...........111..",
    "....11.....121..",
    "....11..........",
    "........3.......",
    ".11.............",
    "................",
]

VOID_GRID_SPACE_A = [
    "................",
    "...3............",
    "..........11....",
    "..........11....",
    "................",
    "......1.........",
    ".............3..",
    "..11............",
    "................",
    ".........3......",
    "................",
    "....3...........",
    "...........11...",
    "................",
    ".......1........",
    "..............3.",
]

VOID_GRID_SPACE_B = [
    "................",
    "..........3.....",
    "..11............",
    "................",
    "..............1.",
    ".....3..........",
    "................",
    "..........11....",
    "...1............",
    ".............3..",
    "................",
    "......11........",
    "..3.............",
    "................",
    ".........3......",
    "................",
]

VOID_SPECS = [
    ("nether",  VOID_GRID_NETHER,  hx("#7A1A14", 125), hx("#C93A1E", 165), hx("#FF9E3D", 230)),
    ("end",     VOID_GRID_END,     hx("#421C78", 125), hx("#7C44C9", 165), hx("#D9A8FF", 230)),
    ("moon",    VOID_GRID_SPACE_A, hx("#4E6485", 85),  hx("#8EA8C9", 130), hx("#DCEBFF", 220)),
    ("mars",    VOID_GRID_SPACE_B, hx("#7D2E24", 85),  hx("#C95C3E", 130), hx("#FFBCA0", 220)),
    ("venus",   VOID_GRID_SPACE_A, hx("#87531A", 85),  hx("#D99430", 130), hx("#FFE38A", 220)),
    ("mercury", VOID_GRID_SPACE_B, hx("#26606A", 85),  hx("#52A8B0", 130), hx("#B8F4F8", 220)),
    ("glacio",  VOID_GRID_SPACE_A, hx("#24528A", 95),  hx("#5CA4E8", 140), hx("#D8F3FF", 230)),
]


def make_void_tex(name, grid, c1, c2, c3):
    img = RgbaCanvas(16, 16, (0, 0, 0, 0))
    cmap = {"1": c1, "2": c2, "3": c3}
    for y in range(16):
        for x in range(16):
            ch = grid[y][x]
            if ch in cmap:
                img[x, y] = cmap[ch]
    out_path = os.path.join(EFFECT_DIR, f"rift_void_{name}.png")
    img.save(out_path)
    return img, out_path


# -----------------------------------------------------------------------------
# 2. 5 Iconic Chunky Block Planets (64x48 net; each 16x16 face painted as 8x8 2x2 blocks)
# -----------------------------------------------------------------------------

FACE_OFFSETS = {
    "top":    (16, 0),
    "bottom": (32, 0),
    "north":  (0, 16),
    "east":   (16, 16),
    "south":  (32, 16),
    "west":   (48, 16),
}


def paint_8x8_face(img, face, grid8, palette):
    ox, oy = FACE_OFFSETS[face]
    for gy in range(8):
        for gx in range(8):
            col = palette[grid8[gy][gx]]
            img.fill_rect(ox + gx * 2, oy + gy * 2, ox + gx * 2 + 1, oy + gy * 2 + 1, col)


def make_moon():
    pal = {
        ".": hx("#B8BEC8"),
        "h": hx("#D2D7E0"),
        "m": hx("#9198A4"),
        "d": hx("#69707D"),
    }
    faces = {
        "top":    ["..hh....", ".h..mm..", "....mdm.", "....mm..", ".mm.....", ".mdm..h.", ".mm..hh.", "........"],
        "bottom": ["........", "..mm..h.", "..mdm...", "..mm....", ".....mm.", ".h...dm.", ".hh..mm.", "........"],
        "north":  ["..h.....", ".hh..mm.", ".....md.", ".....mm.", ".mm.....", ".mdm..h.", ".mm.....", "........"],
        "east":   [".....h..", ".mm..hh.", ".mdm....", ".mm.....", "....mm..", ".h..mdm.", "....mm..", "........"],
        "south":  ["........", "..mm..h.", "..mdm.h.", "..mm....", ".....mm.", ".h...md.", ".....mm.", "........"],
        "west":   ["....hh..", ".mm.....", ".dm.....", ".mm..h..", "........", "...mm...", "...mdm..", "...mm..."],
    }
    img = RgbaCanvas(64, 48, (0, 0, 0, 0))
    for f, g in faces.items():
        paint_8x8_face(img, f, g, pal)
    out_path = os.path.join(EFFECT_DIR, "rift_planet_moon.png")
    img.save(out_path)
    return img, out_path


def make_mars():
    pal = {
        ".": hx("#BE5434"),
        "l": hx("#DA7B4A"),
        "d": hx("#8C3522"),
        "w": hx("#EEF4F8"),
    }
    faces = {
        "top":    ["........", "..wwww..", ".wwwwww.", ".wwwwww.", ".wwwwww.", ".wwwwww.", "..wwww..", "........"],
        "bottom": ["..dd....", "..wwww..", ".wwwwww.", ".wwwwww.", "..wwww..", ".....ll.", "..ll....", "........"],
        "north":  ["..wwww..", "........", ".ll..dd.", ".ll..dd.", "........", "...dd...", "..ddd.l.", ".....ll."],
        "east":   ["..wwww..", "....ll..", "....ll..", ".dd.....", ".ddd....", "....ll..", "....ll..", "..dd...."],
        "south":  ["..wwww..", "........", "..dd.ll.", ".ddd.ll.", "........", ".ll..dd.", ".ll..dd.", "........"],
        "west":   ["..wwww..", ".ll.....", ".ll..dd.", ".....dd.", "..ll....", "..ll.dd.", ".....dd.", "........"],
    }
    img = RgbaCanvas(64, 48, (0, 0, 0, 0))
    for f, g in faces.items():
        paint_8x8_face(img, f, g, pal)
    out_path = os.path.join(EFFECT_DIR, "rift_planet_mars.png")
    img.save(out_path)
    return img, out_path


def make_venus():
    pal = {
        "y": hx("#F2CC6B"),
        "o": hx("#DE9638"),
        "b": hx("#B46A28"),
        "h": hx("#FCE5A2"),
    }
    top_cap = ["oooooooo", "oyyyyyyo", "oyhhhhyo", "oyhoohyo", "oyhoohyo", "oyhhhhyo", "oyyyyyyo", "oooooooo"]
    bot_cap = ["bbbbbbbb", "boooooob", "boyyyyob", "boyhhoyb", "boyhhoyb", "boyyyyob", "boooooob", "bbbbbbbb"]
    side_a  = ["oooooooo", "yyyyhhyy", "yyyyyyyy", "oooooooo", "bbboobbb", "oooooooo", "yyhhyyyy", "bbbbbbbb"]
    side_b  = ["oooooooo", "hhyyyyyy", "yyyyyyyy", "oooooooo", "bbbbbbbo", "oooooooo", "yyyyyyhh", "bbbbbbbb"]
    faces = {"top": top_cap, "bottom": bot_cap, "north": side_a, "east": side_b, "south": side_a, "west": side_b}
    img = RgbaCanvas(64, 48, (0, 0, 0, 0))
    for f, g in faces.items():
        paint_8x8_face(img, f, g, pal)
    out_path = os.path.join(EFFECT_DIR, "rift_planet_venus.png")
    img.save(out_path)
    return img, out_path


def make_mercury():
    pal = {
        ".": hx("#8498A0"),
        "d": hx("#546872"),
        "l": hx("#AEC8CE"),
        "c": hx("#74BCC2"),
    }
    faces = {
        "top":    ["..ll....", ".l..dd..", "....dd..", ".dd.....", ".dc..ll.", ".....ll.", "...dd...", "........"],
        "bottom": ["........", ".dd..ll.", ".dd.....", ".....dd.", "..l..dc.", "..ll....", "........", "........"],
        "north":  ["........", ".dd..ll.", ".dc..ll.", "........", "....dd..", ".ll.dd..", "........", "..dd...."],
        "east":   ["...ll...", "........", ".dd..dd.", ".dd..dc.", "........", "..ll....", "..ll.dd.", ".....dd."],
        "south":  ["........", "..ll.dd.", "..ll.dd.", ".dd.....", ".dc..ll.", "........", "....dd..", "........"],
        "west":   [".ll.....", "....dd..", "....dc..", ".dd.....", ".dd..ll.", ".....ll.", "..dd....", "........"],
    }
    img = RgbaCanvas(64, 48, (0, 0, 0, 0))
    for f, g in faces.items():
        paint_8x8_face(img, f, g, pal)
    out_path = os.path.join(EFFECT_DIR, "rift_planet_mercury.png")
    img.save(out_path)
    return img, out_path


def make_glacio():
    pal = {
        "b": hx("#5E9FE8"),
        "d": hx("#3B74BE"),
        "i": hx("#96CDF5"),
        "w": hx("#F0F8FF"),
    }
    top_cap = ["wwwwwwww", "wwwwwwww", "wwiwwwww", "wwwwwwww", "wwwwwiww", "wwwwwwww", "wwwwwwww", "wwwwwwww"]
    bot_cap = ["bbwwwwbb", "bwwwwwwb", "wwwwwwww", "wwiwwwww", "wwwwwwww", "bwwwwwwb", "bbwwwwbb", "bbbddbbb"]
    side_a  = ["wwwwwwww", "wwwiwwww", "wwbbwwbb", "bbbbbbbb", "bddbbbib", "bddbbbbb", "bbbbddbb", "bwwwwwbb"]
    side_b  = ["wwwwwwww", "wwwwwiww", "bbwwbbww", "bbbbbbbb", "bbibbbdd", "bbbbbbdd", "bbddbbbb", "bbwwwwwb"]
    faces = {"top": top_cap, "bottom": bot_cap, "north": side_a, "east": side_b, "south": side_a, "west": side_b}
    img = RgbaCanvas(64, 48, (0, 0, 0, 0))
    for f, g in faces.items():
        paint_8x8_face(img, f, g, pal)
    out_path = os.path.join(EFFECT_DIR, "rift_planet_glacio.png")
    img.save(out_path)
    return img, out_path


# -----------------------------------------------------------------------------
# 3. Exact 1:1:1 Isometric Minecraft Block Preview Sheet
# -----------------------------------------------------------------------------

def draw_iso_cube(canvas, planet_img, cx, cy, edge_px=74):
    """Exact 1:1:1 isometric Minecraft block projection (30-deg true iso, zero flattening)."""
    s = edge_px / 2.0
    c30 = math.cos(math.radians(30.0))
    half_w = int(math.ceil(2.0 * c30 * s)) + 2
    half_h = int(math.ceil(2.0 * s)) + 2
    for py in range(cy - half_h, cy + half_h + 1):
        dy = (py - cy) / s
        for px in range(cx - half_w, cx + half_w + 1):
            dx = (px - cx) / (c30 * s)
            x_t = 0.5 * (dx + 2.0 * (dy + 1.0))
            z_t = 0.5 * (2.0 * (dy + 1.0) - dx)
            if -1.0 <= x_t <= 1.0 and -1.0 <= z_t <= 1.0:
                fx = min(15, max(0, int((x_t + 1.0) * 8.0)))
                fy = min(15, max(0, int((z_t + 1.0) * 8.0)))
                canvas[px, py] = planet_img[16 + fx, 0 + fy]
                continue
            x_s = dx + 1.0
            y_s = 0.5 * (x_s + 1.0) - dy
            if -1.0 <= x_s <= 1.0 and -1.0 <= y_s <= 1.0:
                fx = min(15, max(0, int((x_s + 1.0) * 8.0)))
                fy = min(15, max(0, int((1.0 - y_s) * 8.0)))
                canvas[px, py] = shade(planet_img[32 + fx, 16 + fy], 0.88)
                continue
            z_e = 1.0 - dx
            y_e = 0.5 * (1.0 + z_e) - dy
            if -1.0 <= z_e <= 1.0 and -1.0 <= y_e <= 1.0:
                fx = min(15, max(0, int((1.0 - z_e) * 8.0)))
                fy = min(15, max(0, int((1.0 - y_e) * 8.0)))
                canvas[px, py] = shade(planet_img[16 + fx, 16 + fy], 0.72)
                continue


def main():
    void_imgs = []
    for name, grid, c1, c2, c3 in VOID_SPECS:
        img, path = make_void_tex(name, grid, c1, c2, c3)
        void_imgs.append((name, img))
        print(f"generated {os.path.relpath(path, ROOT)} ({img.w}x{img.h})")

    planet_makers = [
        ("moon", make_moon),
        ("mars", make_mars),
        ("venus", make_venus),
        ("mercury", make_mercury),
        ("glacio", make_glacio),
    ]
    planet_imgs = []
    for pname, fn in planet_makers:
        img, path = fn()
        planet_imgs.append((pname, img))
        print(f"generated {os.path.relpath(path, ROOT)} ({img.w}x{img.h})")

    w, h = 1040, 560
    sheet = RgbaCanvas(w, h, (10, 11, 18, 255))

    for idx, (name, vimg) in enumerate(void_imgs):
        bx = 24 + idx * 144
        by = 24
        sheet.fill_rect(bx - 2, by - 2, bx + 129, by + 129, (46, 52, 72, 255))
        sheet.fill_rect(bx, by, bx + 127, by + 127, (4, 6, 14, 255))
        for si in range(18):
            sx = bx + ((si * 37 + idx * 23) % 120) + 4
            sy = by + ((si * 53 + idx * 19) % 120) + 4
            col = (90, 170, 185, 255) if (si % 2 == 0) else (120, 105, 180, 255)
            sheet.fill_rect(sx, sy, sx + 1, sy + 1, col)
        sheet.composite_scaled(vimg, bx, by, 8)

    for idx, (pname, pimg) in enumerate(planet_imgs):
        bx = 34 + idx * 198
        sheet.fill_rect(bx - 8, 174, bx + 178, 534, (16, 18, 30, 255))
        sheet.fill_rect(bx, 182, bx + 170, 354, (5, 7, 16, 255))
        for si in range(16):
            sx = bx + ((si * 41 + idx * 29) % 162) + 4
            sy = 186 + ((si * 59 + idx * 17) % 162)
            sheet.fill_rect(sx, sy, sx + 1, sy + 1, (115, 160, 200, 255))
        draw_iso_cube(sheet, pimg, bx + 85, 268, edge_px=74)
        sheet.fill_rect(bx + 19, 370, bx + 19 + 131, 370 + 69, (40, 44, 62, 255))
        sheet.fill_rect(bx + 21, 372, bx + 21 + 127, 372 + 63, (8, 10, 18, 255))
        sheet.composite_scaled(pimg, bx + 21, 372, 2, src_rect=(0, 0, 64, 32))

    sheet.save(PREVIEW_PATH)
    print(f"generated preview {os.path.relpath(PREVIEW_PATH, ROOT)}")


if __name__ == "__main__":
    main()

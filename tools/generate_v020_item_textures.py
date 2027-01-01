#!/usr/bin/env python3
"""
Generate soft vanilla-style 16x16 item textures and item models for the 12 new
v0.2.0 KubeJS items registered in kubejs/startup_scripts/v020_items.js.
Pure Python stdlib (zlib + struct) — deterministic & idempotent.
"""
import json
import os
import struct
import zlib

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(REPO, "kubejs", "assets", "kubejs", "textures", "item")
MODEL_DIR = os.path.join(REPO, "kubejs", "assets", "kubejs", "models", "item")


def write_png(path, rows):
    h = len(rows)
    w = len(rows[0])
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            r, g, b, a = rows[y][x]
            raw.extend((r, g, b, a))

    def chunk(tag, data):
        c = tag + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)


def make_canvas():
    return [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]


def px(c, x, y, col):
    if 0 <= x < 16 and 0 <= y < 16:
        c[y][x] = col


def rect(c, x0, y0, x1, y1, col):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px(c, x, y, col)


def frame(c, x0, y0, x1, y1, border, fill, hi=None, lo=None):
    rect(c, x0, y0, x1, y1, border)
    if x1 - x0 >= 2 and y1 - y0 >= 2:
        rect(c, x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    if hi:
        for x in range(x0 + 1, x1):
            px(c, x, y0 + 1, hi)
        for y in range(y0 + 1, y1):
            px(c, x0 + 1, y, hi)
    if lo:
        for x in range(x0 + 1, x1):
            px(c, x, y1 - 1, lo)
        for y in range(y0 + 1, y1):
            px(c, x1 - 1, y, lo)


def draw_quantum_circuit():
    c = make_canvas()
    # Soft dark-teal PCB board with golden pins and cyan-violet quantum core
    out = (34, 46, 54, 255)
    pcb = (42, 86, 92, 255)
    pcb_hi = (64, 118, 124, 255)
    pcb_lo = (28, 60, 68, 255)
    gold = (214, 178, 86, 255)
    gold_lo = (164, 128, 52, 255)
    core = (114, 224, 238, 255)
    core_hi = (196, 248, 255, 255)
    core_mid = (72, 162, 198, 255)
    # Pins
    for p in (4, 7, 10, 12):
        px(c, p, 1, gold)
        px(c, p, 14, gold_lo)
        px(c, 1, p, gold)
        px(c, 14, p, gold_lo)
    frame(c, 2, 2, 13, 13, out, pcb, pcb_hi, pcb_lo)
    # Traces
    for i in range(4, 12):
        px(c, i, 4, gold_lo)
        px(c, i, 11, gold_lo)
    # Central chip
    frame(c, 5, 5, 10, 10, (30, 36, 48, 255), core_mid, core, (48, 92, 128, 255))
    rect(c, 7, 7, 8, 8, core_hi)
    return c


def draw_quantum_casing():
    c = make_canvas()
    out = (38, 42, 52, 255)
    shell = (76, 86, 102, 255)
    hi = (116, 128, 146, 255)
    lo = (52, 60, 74, 255)
    glow = (102, 214, 232, 255)
    glow_hi = (188, 244, 252, 255)
    rivet = (176, 152, 92, 255)
    frame(c, 1, 1, 14, 14, out, shell, hi, lo)
    frame(c, 4, 4, 11, 11, lo, (48, 66, 84, 255), glow, (34, 52, 68, 255))
    rect(c, 6, 6, 9, 9, glow)
    rect(c, 7, 7, 8, 8, glow_hi)
    for rx, ry in ((3, 3), (12, 3), (3, 12), (12, 12)):
        px(c, rx, ry, rivet)
    return c


def draw_arcane_printed_matrix():
    c = make_canvas()
    out = (44, 38, 66, 255)
    body = (72, 62, 116, 255)
    hi = (108, 96, 162, 255)
    lo = (50, 44, 84, 255)
    dia = (104, 212, 242, 255)
    xp = (132, 224, 112, 255)
    gold = (224, 188, 94, 255)
    frame(c, 2, 2, 13, 13, out, body, hi, lo)
    # Diamond crystal + XP rune inlays
    for x, y in ((7, 4), (8, 4), (6, 5), (9, 5), (5, 6), (10, 6), (5, 9), (10, 9), (6, 10), (9, 10), (7, 11), (8, 11)):
        px(c, x, y, dia)
    rect(c, 7, 6, 8, 9, xp)
    px(c, 4, 4, gold)
    px(c, 11, 4, gold)
    px(c, 4, 11, gold)
    px(c, 11, 11, gold)
    return c


def draw_ribbed_aluminum_skin():
    c = make_canvas()
    out = (64, 70, 78, 255)
    base = (182, 192, 202, 255)
    hi = (224, 232, 238, 255)
    rib = (132, 144, 156, 255)
    lo = (102, 112, 124, 255)
    frame(c, 2, 1, 13, 14, out, base, hi, lo)
    for y in (4, 7, 10, 12):
        for x in range(4, 12):
            px(c, x, y, rib)
            px(c, x, y - 1, hi)
    for rx, ry in ((3, 2), (12, 2), (3, 13), (12, 13)):
        px(c, rx, ry, lo)
    return c


def draw_star_chart(bg_col, hi_col, lo_col, star_col, accent_col):
    c = make_canvas()
    out = (52, 44, 34, 255)
    paper = (212, 194, 156, 255)
    paper_lo = (168, 148, 112, 255)
    frame(c, 1, 2, 14, 13, out, bg_col, hi_col, lo_col)
    # Scroll edges
    for y in range(2, 14):
        px(c, 1, y, paper)
        px(c, 14, y, paper_lo)
    # Orbital arc & stars
    for x, y in ((4, 9), (5, 7), (7, 6), (9, 6), (11, 8), (12, 10)):
        px(c, x, y, accent_col)
    for x, y in ((5, 5), (10, 5), (8, 9), (6, 11), (11, 10)):
        px(c, x, y, star_col)
    rect(c, 7, 7, 8, 8, star_col)
    return c


def draw_avionics_module():
    c = make_canvas()
    out = (44, 50, 56, 255)
    case = (104, 114, 126, 255)
    hi = (146, 158, 172, 255)
    lo = (70, 78, 88, 255)
    screen = (36, 78, 68, 255)
    trace = (112, 232, 174, 255)
    amber = (228, 174, 78, 255)
    frame(c, 2, 2, 13, 13, out, case, hi, lo)
    frame(c, 4, 4, 11, 9, lo, screen, (54, 112, 96, 255), (24, 52, 44, 255))
    for x, y in ((5, 7), (6, 7), (7, 5), (8, 8), (9, 6), (10, 6)):
        px(c, x, y, trace)
    px(c, 5, 11, amber)
    px(c, 7, 11, trace)
    px(c, 10, 11, amber)
    return c


def draw_stellar_navigation_wafer():
    c = make_canvas()
    out = (38, 46, 62, 255)
    wafer = (76, 94, 128, 255)
    hi = (122, 146, 186, 255)
    lo = (52, 66, 94, 255)
    gold = (224, 190, 96, 255)
    cyan = (126, 226, 242, 255)
    # Octagonal wafer
    for y in range(2, 14):
        for x in range(2, 14):
            dx = abs(x - 7.5)
            dy = abs(y - 7.5)
            if dx + dy <= 8.5:
                col = wafer
                if dx + dy >= 7.5 or x in (2, 13) or y in (2, 13):
                    col = out
                elif y < 5 or x < 5:
                    col = hi
                elif y > 10 or x > 10:
                    col = lo
                px(c, x, y, col)
    for i in range(5, 11):
        px(c, i, 7, gold)
        px(c, 7, i, gold)
    rect(c, 7, 7, 8, 8, cyan)
    return c


def draw_thermal_engine_liner():
    c = make_canvas()
    out = (58, 34, 34, 255)
    iron = (94, 88, 92, 255)
    calo = (196, 78, 72, 255)
    calo_hi = (238, 128, 102, 255)
    calo_lo = (138, 46, 46, 255)
    frame(c, 2, 2, 13, 13, out, iron, (132, 124, 128, 255), (62, 58, 62, 255))
    frame(c, 4, 4, 11, 11, calo_lo, calo, calo_hi, calo_lo)
    rect(c, 6, 6, 9, 9, (48, 34, 38, 255))
    px(c, 7, 7, calo_hi)
    px(c, 8, 8, (248, 198, 112, 255))
    return c


def draw_mercury_focusing_lens():
    c = make_canvas()
    out = (56, 52, 44, 255)
    rim = (198, 162, 86, 255)
    rim_lo = (142, 112, 52, 255)
    glass = (162, 224, 246, 255)
    glass_hi = (232, 250, 255, 255)
    glass_mid = (108, 184, 224, 255)
    for y in range(2, 14):
        for x in range(2, 14):
            d2 = (x - 7.5) ** 2 + (y - 7.5) ** 2
            if d2 <= 34:
                if d2 >= 25:
                    px(c, x, y, out)
                elif d2 >= 18:
                    px(c, x, y, rim if y < 8 else rim_lo)
                elif d2 >= 9:
                    px(c, x, y, glass_mid)
                else:
                    px(c, x, y, glass)
    px(c, 6, 5, glass_hi)
    px(c, 7, 5, glass_hi)
    px(c, 5, 6, glass_hi)
    return c


def draw_calibrated_infinity_circuit():
    c = make_canvas()
    out = (36, 30, 56, 255)
    body = (58, 48, 96, 255)
    hi = (108, 92, 168, 255)
    lo = (38, 32, 68, 255)
    gold = (242, 206, 108, 255)
    prism1 = (118, 238, 252, 255)
    prism2 = (232, 142, 246, 255)
    prism3 = (252, 248, 226, 255)
    for p in (4, 7, 9, 11):
        px(c, p, 1, gold)
        px(c, p, 14, gold)
        px(c, 1, p, gold)
        px(c, 14, p, gold)
    frame(c, 2, 2, 13, 13, out, body, hi, lo)
    frame(c, 4, 4, 11, 11, gold, (46, 38, 82, 255), prism1, prism2)
    rect(c, 6, 6, 9, 9, prism1)
    px(c, 6, 9, prism2)
    px(c, 9, 6, prism2)
    rect(c, 7, 7, 8, 8, prism3)
    return c


ITEMS = {
    "quantum_circuit": draw_quantum_circuit,
    "quantum_casing": draw_quantum_casing,
    "arcane_printed_matrix": draw_arcane_printed_matrix,
    "ribbed_aluminum_skin": draw_ribbed_aluminum_skin,
    "lunar_coordinates": lambda: draw_star_chart((38, 52, 78, 255), (56, 78, 114, 255), (26, 36, 56, 255), (236, 234, 210, 255), (144, 184, 226, 255)),
    "avionics_module": draw_avionics_module,
    "lunar_martian_star_chart": lambda: draw_star_chart((54, 40, 62, 255), (84, 62, 92, 255), (36, 26, 44, 255), (242, 208, 142, 255), (216, 118, 84, 255)),
    "stellar_navigation_wafer": draw_stellar_navigation_wafer,
    "thermal_engine_liner": draw_thermal_engine_liner,
    "mercury_focusing_lens": draw_mercury_focusing_lens,
    "proxima_star_chart": lambda: draw_star_chart((28, 38, 66, 255), (54, 72, 118, 255), (18, 26, 48, 255), (176, 242, 255, 255), (222, 162, 242, 255)),
    "calibrated_infinity_circuit": draw_calibrated_infinity_circuit,
}


def main():
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(MODEL_DIR, exist_ok=True)
    for name, fn in ITEMS.items():
        png_path = os.path.join(TEX_DIR, f"{name}.png")
        write_png(png_path, fn())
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
    print(f"Generated {len(ITEMS)} textures and models.")


if __name__ == "__main__":
    main()

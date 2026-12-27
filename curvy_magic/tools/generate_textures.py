#!/usr/bin/env python3
"""Generate UV-matched Curvy Pipes textures for CurvyMagic (Botania Mana & Ars Nouveau Source)."""

import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "curvy_magic", "textures", "block")


def write_png_rgba(path, w, h, pixels):
    """Write RGBA PNG using only Python stdlib."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(h):
        raw.append(0)  # filter type 0 (None)
        row = pixels[y]
        for x in range(w):
            r, g, b, a = row[x]
            raw.extend((max(0, min(255, int(r))), max(0, min(255, int(g))), max(0, min(255, int(b))), max(0, min(255, int(a)))))

    def chunk(ctype, data):
        crc = zlib.crc32(ctype + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + ctype + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_rgb(c1, c2, t):
    return (
        lerp(c1[0], c2[0], t),
        lerp(c1[1], c2[1], t),
        lerp(c1[2], c2[2], t),
    )


def make_pipe_texture(size, palette, detail_tier):
    """
    Create a Curvy Pipes UV-aligned pipe texture (size x size, 32 or 64).
    UV Layout verified from curvy_pipes-1.21.1-1.15.10.jar:
      - y in [0, 10*s): Outer barrel (y=0*s rim, y=1*s bright bevel, y=2..7*s cylinder wall, y=8*s bevel, y=9*s rim)
      - y in [10*s, 16*s): Inner dark hollow wall gradient
      - y in [16*s, 32*s), x in [0, 16*s): End-cap / joint square face
      - y in [16*s, 32*s), x in [16*s, 32*s): Transparent
    """
    s = size // 32
    rim_dark = palette["rim_dark"]
    rim_light = palette["rim_light"]
    bevel = palette["bevel"]
    body_dark = palette["body_dark"]
    body_mid = palette["body_mid"]
    body_hi = palette["body_hi"]
    cavity_top = palette["cavity_top"]
    cavity_bot = palette["cavity_bot"]
    rune_glow = palette["rune_glow"]

    pixels = [[(0, 0, 0, 0) for _ in range(size)] for _ in range(size)]

    # 1. Outer barrel: y in [0, 10*s)
    for y in range(10 * s):
        yf = y / float(s)  # 0.0 .. 9.x
        for x in range(size):
            u = x / float(size)  # wraps around cylinder circumference
            # Cylindrical specular highlight centered near u = 0.53 (matches curvy_pipes fluid_pipe)
            ang = (u - 0.53) * 2.0 * math.pi
            cyl = 0.5 + 0.5 * math.cos(ang)  # 1.0 at highlight, 0.0 at back
            # Secondary subtle faceted band for crisp pixel-art look
            spec = math.pow(cyl, 2.4)
            # Subtle vertical seam lines (depends on tier)
            seam = False
            if detail_tier >= 2:
                # 4 subtle vertical ribs around circumference
                if x % (size // 4) == 0:
                    seam = True

            if yf < 1.0 or yf >= 9.0:
                # Livingrock / Gold outer collar rim
                c = lerp_rgb(rim_dark, rim_light, 0.25 + 0.75 * cyl)
                if seam:
                    c = lerp_rgb(c, rim_dark, 0.4)
            elif yf < 2.0 or yf >= 8.0:
                # Glowing bevel trim
                if detail_tier == 0:
                    c = lerp_rgb(body_mid, bevel, 0.4 + 0.6 * spec)
                else:
                    c = lerp_rgb(bevel, rune_glow, 0.2 + 0.8 * spec)
                    if seam:
                        c = lerp_rgb(c, rim_dark, 0.35)
            else:
                # Main cylindrical luminous body
                base = lerp_rgb(body_dark, body_mid, 0.2 + 0.8 * cyl)
                c = lerp_rgb(base, body_hi, spec * 0.85)
                # Center arcane core shimmer line for medium/large/huge
                if detail_tier >= 2 and 4.0 <= yf < 6.0:
                    pulse = 0.5 + 0.5 * math.sin(u * 8.0 * math.pi)
                    c = lerp_rgb(c, rune_glow, 0.16 + 0.24 * pulse * cyl)
                if seam:
                    c = lerp_rgb(c, rim_dark, 0.35)
                # Subtle micro-dither for MC texture richness
                if ((x + y) & 1) == 0 and detail_tier >= 1:
                    c = (c[0] * 0.97, c[1] * 0.97, c[2] * 0.97)

            pixels[y][x] = (c[0], c[1], c[2], 255)

    # 2. Inner cavity: y in [10*s, 16*s)
    for y in range(10 * s, 16 * s):
        t = (y - 10 * s) / float(max(1, 6 * s - 1))
        c = lerp_rgb(cavity_top, cavity_bot, t)
        for x in range(size):
            pixels[y][x] = (c[0], c[1], c[2], 255)

    # 3. Joint / end-cap square face: y in [16*s, 32*s), x in [0, 16*s)
    half = 16 * s
    for dy in range(half):
        for dx in range(half):
            # Distance from nearest edge of the joint square (in 16px units)
            ex = min(dx, half - 1 - dx) / float(s)
            ey = min(dy, half - 1 - dy) / float(s)
            edge = min(ex, ey)
            # Distance from center for glowing core
            cx = (dx + 0.5 - half / 2.0) / (half / 2.0)
            cy = (dy + 0.5 - half / 2.0) / (half / 2.0)
            radial = max(0.0, 1.0 - math.sqrt(cx * cx + cy * cy))

            if edge < 1.0:
                # Outer Livingrock / Gold frame
                shade = 0.55 + 0.45 * (1.0 - dy / float(half))
                c = lerp_rgb(rim_dark, rim_light, shade)
            elif edge < 2.0:
                # Bright inner metallic/crystal bevel
                c = lerp_rgb(bevel, rune_glow, 0.35 + 0.4 * (1.0 - dy / float(half)))
            elif edge < 3.0 and detail_tier >= 2:
                # Recessed shadow groove
                c = lerp_rgb(body_dark, body_mid, 0.45)
            else:
                # Glowing Mana / Source gem core
                c = lerp_rgb(body_dark, body_mid, 0.35 + 0.55 * radial)
                c = lerp_rgb(c, body_hi, math.pow(radial, 1.8) * 0.75)
                if radial > 0.65 and detail_tier >= 1:
                    c = lerp_rgb(c, rune_glow, (radial - 0.65) / 0.35 * 0.7)

            pixels[half + dy][dx] = (c[0], c[1], c[2], 255)

    return pixels


def make_fluid_still_texture(palette):
    """16x16 luminous still texture for the Curvy Pipes UI fluid icon."""
    w = h = 16
    pixels = [[(0, 0, 0, 255) for _ in range(w)] for _ in range(h)]
    for y in range(h):
        for x in range(w):
            v1 = math.sin((x / 16.0) * 2.0 * math.pi) * math.cos((y / 16.0) * 2.0 * math.pi)
            v2 = math.sin(((x + y) / 16.0) * 4.0 * math.pi) * 0.5
            t = max(0.0, min(1.0, 0.5 + 0.35 * v1 + 0.2 * v2))
            c = lerp_rgb(palette["body_dark"], palette["body_hi"], t)
            if t > 0.78:
                c = lerp_rgb(c, palette["rune_glow"], (t - 0.78) / 0.22 * 0.8)
            pixels[y][x] = (c[0], c[1], c[2], 255)
    return pixels


MANA_PALETTE = {
    "rim_dark": (150, 143, 128),    # Botania Livingrock shadow
    "rim_light": (228, 222, 208),   # Botania Livingrock highlight
    "bevel": (84, 224, 245),        # Manasteel/Mana rim glow
    "body_dark": (0, 118, 168),     # Deep Mana cyan-blue
    "body_mid": (18, 204, 238),     # Vibrant Botania Mana aqua
    "body_hi": (146, 250, 255),     # Specular aqua sheen
    "rune_glow": (215, 255, 255),   # Bright Mana core highlight
    "cavity_top": (4, 34, 46),
    "cavity_bot": (1, 6, 10),
}

SOURCE_PALETTE = {
    "rim_dark": (146, 104, 28),     # Ars Nouveau antique gold shadow
    "rim_light": (244, 206, 106),   # Ars Nouveau bright gold trim
    "bevel": (226, 120, 255),       # Luminous amethyst trim
    "body_dark": (96, 24, 152),     # Deep Ars violet
    "body_mid": (188, 62, 246),     # Vibrant Ars Nouveau Source magenta-purple
    "body_hi": (245, 164, 255),     # Specular lilac sheen
    "rune_glow": (255, 218, 255),   # Bright Source core highlight
    "cavity_top": (34, 8, 48),
    "cavity_bot": (8, 1, 14),
}


def main():
    specs = [
        ("tiny_mana_pipe.png", 32, MANA_PALETTE, 0),
        ("small_mana_pipe.png", 32, MANA_PALETTE, 1),
        ("mana_pipe.png", 32, MANA_PALETTE, 2),
        ("huge_mana_pipe.png", 64, MANA_PALETTE, 3),
        ("tiny_source_pipe.png", 32, SOURCE_PALETTE, 0),
        ("small_source_pipe.png", 32, SOURCE_PALETTE, 1),
        ("source_pipe.png", 32, SOURCE_PALETTE, 2),
        ("huge_source_pipe.png", 64, SOURCE_PALETTE, 3),
    ]
    for name, sz, pal, tier in specs:
        out = os.path.join(TEX_DIR, name)
        write_png_rgba(out, sz, sz, make_pipe_texture(sz, pal, tier))
        print("Wrote", out, f"({sz}x{sz})")

    write_png_rgba(os.path.join(TEX_DIR, "mana_still.png"), 16, 16, make_fluid_still_texture(MANA_PALETTE))
    write_png_rgba(os.path.join(TEX_DIR, "source_still.png"), 16, 16, make_fluid_still_texture(SOURCE_PALETTE))
    print("Wrote mana_still.png & source_still.png")


if __name__ == "__main__":
    main()

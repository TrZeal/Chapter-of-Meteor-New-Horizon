"""Generate the 16x16 item textures for the Cmnh voltage smithing templates.

Run from the repository root with a Python that has Pillow installed:

    python scripts/generate_voltage_template_textures.py
"""

from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "kubejs/assets/cmnh/textures/item"

# Keep this list in sync with kubejs/startup_scripts/cmnh_voltage_templates.js.
TIER_COLORS = {
    "ulv": (111, 119, 131),
    "lv": (170, 178, 190),
    "mv": (34, 211, 238),
    "hv": (245, 158, 11),
    "ev": (168, 85, 247),
    "iv": (59, 130, 246),
    "luv": (236, 72, 153),
    "zpm": (239, 68, 68),
    "uv": (20, 184, 166),
    "uhv": (185, 28, 28),
    "uev": (34, 197, 94),
    "uiv": (22, 163, 74),
    "uxv": (234, 179, 8),
    "opv": (99, 102, 241),
    "max": (230, 232, 240),
}

BORDER = (31, 25, 20, 255)
PAPER = (201, 166, 107, 255)
PAPER_LIGHT = (224, 194, 139, 255)
PAPER_DARK = (150, 114, 64, 255)
INK = (63, 48, 29, 255)


def mix(color, other, amount):
    return tuple(round(a + (b - a) * amount) for a, b in zip(color, other))


def opaque(rgb, alpha=255):
    return (*rgb[:3], alpha)


def make_texture(accent, is_blank=False):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()

    # A small parchment/metal tablet with clipped corners.
    for y in range(1, 15):
        for x in range(2, 14):
            if (x, y) in ((2, 1), (13, 1), (2, 14), (13, 14)):
                continue
            px[x, y] = BORDER
    for y in range(2, 14):
        for x in range(3, 13):
            px[x, y] = PAPER
    for y in range(2, 14):
        px[3, y] = PAPER_LIGHT
        px[12, y] = PAPER_DARK

    # Voltage-colour band across the top (grey for the blank template).
    highlight = mix(accent, (255, 255, 255), 0.35)
    shadow = mix(accent, (0, 0, 0), 0.35)
    for x in range(4, 12):
        px[x, 2] = opaque(highlight)
        px[x, 3] = opaque(shadow)

    # Central gem/circuit window.
    for y in range(5, 11):
        for x in range(5, 11):
            px[x, y] = INK
    for y in range(6, 10):
        for x in range(6, 10):
            px[x, y] = opaque(accent if not is_blank else (112, 112, 112))
    px[6, 6] = opaque(mix(accent, (255, 255, 255), 0.6))
    px[9, 9] = opaque(mix(accent, (0, 0, 0), 0.45))
    px[8, 7] = opaque(mix(accent, (255, 255, 255), 0.25))
    px[7, 8] = opaque(mix(accent, (255, 255, 255), 0.25))

    # Two rivets and a bottom rule to read as a crafted template.
    px[4, 4] = BORDER
    px[11, 4] = BORDER
    for x in range(5, 11):
        px[x, 12] = PAPER_DARK
    px[4, 11] = PAPER_LIGHT
    px[11, 11] = PAPER_DARK

    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    blank = make_texture((128, 128, 128), is_blank=True)
    blank.save(OUT / "blank_voltage_template.png", optimize=True)
    for tier, accent in TIER_COLORS.items():
        make_texture(accent).save(
            OUT / f"{tier}_smithing_template.png", optimize=True
        )
    print(f"Wrote {len(TIER_COLORS) + 1} textures to {OUT}")


if __name__ == "__main__":
    main()

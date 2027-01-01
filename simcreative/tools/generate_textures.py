"""Generates the 16x16 pixel-art textures for Simulated Creative.

Run with any Python 3 that has Pillow installed:
    python tools/generate_textures.py

The disk sprites start from AE2's item_storage_cell_1k art (in the workspace
asset folder) so the housing, highlights and core silhouette match real ME
storage cells. Only the colored core pixels are replaced with our palettes.
 The authority terminal, IO port, drive and generic casings are AE2's own
 textures. Their grey casings are neutralised and their coloured accents are
 shifted to the addon's green palette with the original pixel layout, alpha
 and shading retained. Nothing is redrawn or resized: those files are only a
 user-requested recolour of AE2's original art.

 The seven creative-related unit items also get Avaritia cosmic masks under
 assets/avaritia/textures/mask/item. The masks cover every coloured pixel of
 the existing unit art (all three shading tones, including the pale highlights),
 so no new item sprite is drawn; Re-Avaritia's own avaritia:cosmic model loader
 animates that band. The same coloured band and its mask use a synchronized
 16-frame breathing light, matching the Authority Cards' frametime and
 interpolation.
"""
import colorsys
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "simcreative"
ITEM_DIR = ASSETS / "textures" / "item"
PART_DIR = ASSETS / "textures" / "part"
BLOCK_DIR = ASSETS / "textures" / "block"
AVARITIA_MASK_DIR = ROOT / "src" / "main" / "resources" / "assets" / "avaritia" / "textures" / "mask" / "item"

TRANSPARENT = (0, 0, 0, 0)
OUTLINE = (11, 16, 24, 255)
PALE_GOLD = (255, 225, 141, 255)


def blank():
    return Image.new("RGBA", (16, 16), TRANSPARENT)


def save(image, directory, name):
    directory.mkdir(parents=True, exist_ok=True)
    image.save(directory / (name + ".png"))


GENERAL_DISKS = {
    1: ((45, 105, 225, 255), (56, 148, 255, 255), (64, 193, 255, 255)),
    2: ((72, 153, 236, 255), (157, 222, 255, 255), (232, 248, 255, 255)),
    3: ((48, 186, 159, 255), (158, 240, 219, 255), (236, 255, 247, 255)),
    4: ((112, 210, 106, 255), (196, 252, 173, 255), (242, 255, 230, 255)),
    5: ((180, 112, 50, 255), (245, 190, 105, 255), (255, 238, 198, 255)),
}

ABILITY_UNIT_COLORS = ((155, 82, 234, 255), (218, 165, 255, 255), (249, 235, 255, 255))

COSMIC_UNIT_NAMES = tuple(f"general_disk_{tier}" for tier in range(1, 6)) + (
    "creative_unit", "ability_unit",
)

# The nine opaque casing, outline and highlight tones shared by every unit
# sprite. Every other opaque colour belongs to the coloured band and therefore
# receives the cosmic layer and the breathing pulse. Do not use a saturation
# cutoff here: the light tones of tiers 2-5 are deliberately near-white.
UNIT_HOUSING_COLORS = frozenset((
    (65, 63, 84), (77, 77, 103), (105, 109, 136), (135, 143, 165),
    (154, 159, 180), (173, 176, 196), (203, 204, 212), (222, 223, 227),
    (242, 242, 242),
))
COSMIC_BREATH_MIN = 0.25
COSMIC_BREATH_MAX = 1.50
# Keep the same cosine timing and endpoints as the Authority Cards, but hold
# the dark phase longer and make the surge to full glow sharper. The cards'
# dark panel and glowing glyph read as a much stronger contrast than a linear
# brightness ramp on a coloured cell band; the power curve gives the seven
# cosmic units that similarly unmistakable breath while keeping frame 0 at
# 25% and frame 8 at 150%.
COSMIC_BREATH_CURVE = 2.4

# AE2's real storage-cell item art lives beside the pack (not inside this addon).
# The three blue tones below are the colored-core pixels in item_storage_cell_1k;
# the rest of the pixel grid (silver housing, highlights, dark outline) is kept.
AE2_ASSET_DIR = ROOT.parents[1] / "素材" / "AE2" / "物品"
AE2_CELL_TEMPLATE = AE2_ASSET_DIR / "item_storage_cell_1k.png"
AE2_CREATIVE_CELL = AE2_ASSET_DIR / "creative_storage_cell.png"
AE2_CORE_TONES = (
    (45, 105, 225, 255),
    (56, 148, 255, 255),
    (64, 193, 255, 255),
)

# AE2 renders its terminal screen with these three tint-indexed white masks.
# The prototype keeps the masks and swaps the Fluix hue for a green palette.
AE2_PART_ASSET_DIR = ROOT.parents[1] / "素材" / "AE2" / "部件"
AE2_BLOCK_ASSET_DIR = ROOT.parents[1] / "素材" / "AE2" / "方块"
AUTHORITY_GREEN_HUE = 125.0 / 360.0
AUTHORITY_GREEN_SATURATION_BOOST = 1.6
GREEN_TINTS = {
    "dark": (71, 158, 78),
    "medium": (93, 205, 102),
    "bright": (163, 227, 168),
}
TERMINAL_SCREEN_TINTS = {
    "authority_terminal_dark": ("terminal_dark.png", GREEN_TINTS["dark"]),
    "authority_terminal_medium": ("terminal_medium.png", GREEN_TINTS["medium"]),
    "authority_terminal_bright": ("terminal_bright.png", GREEN_TINTS["bright"]),
}
TERMINAL_STATUS_TINTS = {
    "authority_terminal_status_on": ("monitor_sides_status_on.png", GREEN_TINTS["bright"]),
    "authority_terminal_status_has_channel": ("monitor_sides_status_has_channel.png", GREEN_TINTS["dark"]),
}
AE2_PART_RECOLORED = {
    "authority_terminal_monitor_sides": "monitor_sides.png",
    "authority_terminal_monitor_back": "monitor_back.png",
    "authority_terminal_monitor_front": "monitor_front.png",
    "authority_terminal_monitor_sides_status": "monitor_sides_status.png",
    "authority_terminal_status_off": "monitor_sides_status_off.png",
}
AE2_BLOCK_RECOLORED = {
    "authority_port_front": "io_port_front.png",
    "authority_port_front_off": "io_port_front_off.png",
    "authority_port_top": "io_port_top.png",
    "authority_port_top_off": "io_port_top_off.png",
    "authority_generic_front": "generics/front.png",
    "authority_generic_back": "generics/back.png",
    "authority_generic_side": "generics/side.png",
    "authority_generic_top": "generics/top.png",
    "authority_generic_bottom": "generics/bottom.png",
}


def disk(colors):
    if not AE2_CELL_TEMPLATE.exists():
        raise FileNotFoundError(
            f"AE2 reference texture not found at {AE2_CELL_TEMPLATE}; "
            "run this generator from the pack's asset workspace."
        )
    source = Image.open(AE2_CELL_TEMPLATE).convert("RGBA")
    if source.size != (16, 16):
        raise ValueError(f"Unexpected AE2 cell texture size: {source.size}")

    recolored = blank()
    tones = dict(zip(AE2_CORE_TONES, colors))
    for y in range(16):
        for x in range(16):
            pixel = source.getpixel((x, y))
            if pixel[3] == 0:
                continue
            recolored.putpixel((x, y), tones.get(pixel, pixel))
    return recolored


def open_ae2_texture(source_path):
    if not source_path.exists():
        raise FileNotFoundError(
            f"AE2 reference texture not found at {source_path}; "
            "run this generator from the pack's asset workspace."
        )
    source = Image.open(source_path).convert("RGBA")
    if source.size != (16, 16):
        raise ValueError(f"Unexpected AE2 texture size: {source.size}")
    return source


def tinted_ae2_texture(name, source_path, tint, output_dir):
    """Keep an AE2 mask pixel-for-pixel, multiplied with an opaque tint."""
    source = open_ae2_texture(source_path)
    result = blank()
    for y in range(16):
        for x in range(16):
            red, green, blue, alpha = source.getpixel((x, y))
            if alpha:
                result.putpixel((x, y), (
                    round(red * tint[0] / 255),
                    round(green * tint[1] / 255),
                    round(blue * tint[2] / 255),
                    alpha,
                ))
    save(result, output_dir, name)
    return result


def cosmic_mask(source):
    """A tileable grey-level mask for Re-Avaritia's avaritia:cosmic loader.

    Every coloured pixel of the original unit art gets the cosmic layer: all
    three shading tones of the band, including the pale highlights and the
    outer left/right lobes. Neutral housing, outline and highlight pixels stay
    black. The mask texture lives in assets/avaritia/textures/mask/item because
    only that namespace is scanned into the block atlas that CosmicBakeModel
    samples.
    """
    mask = Image.new("RGBA", source.size, (0, 0, 0, 255))
    for y in range(source.height):
        for x in range(source.width):
            red, green, blue, alpha = source.getpixel((x, y))
            if alpha == 0 or (red, green, blue) in UNIT_HOUSING_COLORS:
                continue
            mask.putpixel((x, y), (255, 255, 255, 255))
    return mask


def cosmic_breathing_strips(source):
    """Return synchronized 16-frame base and cosmic-mask breathing strips.

    Only pixels that cosmic_mask selects (the whole coloured band) change.
    The pulse uses the Authority Cards' 16-frame cosine timing, shaped by
    ``COSMIC_BREATH_CURVE`` so its dark and bright phases are as pronounced as
    the cards' lamp glow. Frame 0 stays at 25% brightness and frame 8 reaches
    150% for both the base colours and the cosmic mask. The 8-bit texture
    channels saturate at 255, so the part of the peak above 100% is clipped.
    The neutral housing pixels stay identical in every frame.
    """
    mask = cosmic_mask(source)
    base_strip = Image.new("RGBA", (source.width, source.height * CARD_FRAMES), TRANSPARENT)
    mask_strip = Image.new("RGBA", (mask.width, mask.height * CARD_FRAMES), TRANSPARENT)
    for frame in range(CARD_FRAMES):
        pulse = 0.5 - 0.5 * math.cos(2.0 * math.pi * frame / CARD_FRAMES)
        shaped_pulse = pulse ** COSMIC_BREATH_CURVE
        factor = COSMIC_BREATH_MIN + (COSMIC_BREATH_MAX - COSMIC_BREATH_MIN) * shaped_pulse
        base_frame = source.copy()
        mask_frame = mask.copy()
        for y in range(source.height):
            for x in range(source.width):
                level = mask.getpixel((x, y))[0]
                if level == 0:
                    continue
                red, green, blue, alpha = source.getpixel((x, y))
                base_frame.putpixel((x, y), (
                    min(255, round(red * factor)),
                    min(255, round(green * factor)),
                    min(255, round(blue * factor)),
                    alpha,
                ))
                mask_level = min(255, round(level * factor))
                mask_frame.putpixel((x, y), (mask_level, mask_level, mask_level, 255))
        base_strip.paste(base_frame, (0, frame * source.height))
        mask_strip.paste(mask_frame, (0, frame * mask.height))
    return base_strip, mask_strip


def peak_frame(strip):
    """Return the full-brightness frame (frame 8) of a vertical animation strip."""
    frame = CARD_FRAMES // 2
    return strip.crop((0, frame * strip.width, strip.width, (frame + 1) * strip.width))


def authority_recolor(source):
    """Neutral-grey AE2 casing, with only the coloured accents shifted to green.

    AE2's casing pixels are desaturated blue-greys. Keep their brightness as a
    neutral grey. The Fluix/blue/cyan accents are identified by saturation and
    hue, then moved to the mod's green hue while keeping the source value (and
    alpha) so every edge and highlight stays exactly where AE2 painted it.
    """
    result = blank()
    for y in range(16):
        for x in range(16):
            red, green, blue, alpha = source.getpixel((x, y))
            if alpha == 0:
                continue
            hue, saturation, value = colorsys.rgb_to_hsv(red / 255, green / 255, blue / 255)
            hue_degrees = hue * 360.0
            is_accent = saturation >= 0.28 or (
                saturation >= 0.12 and (hue_degrees < 210.0 or hue_degrees > 250.0)
            )
            if is_accent:
                recoloured = colorsys.hsv_to_rgb(
                    AUTHORITY_GREEN_HUE,
                    min(1.0, saturation * AUTHORITY_GREEN_SATURATION_BOOST),
                    value,
                )
                color = tuple(round(channel * 255) for channel in recoloured)
            else:
                luminance = round(0.2126 * red + 0.7152 * green + 0.0722 * blue)
                color = (luminance, luminance, luminance)
            result.putpixel((x, y), (*color, alpha))
    return result


FLIGHT_GLYPH = [
    "#.....",
    "##....",
    "###...",
    ".###..",
    "..###.",
    "...##.",
]
SHIELD_GLYPH = [
    "######",
    "#....#",
    "#....#",
    ".####.",
    ".####.",
    "..##..",
]
APPLE_GLYPH = [
    "...#..",
    "..##..",
    ".####.",
    "######",
    "######",
    ".####.",
]
PICKAXE_GLYPH = [
    ".####.",
    "##..##",
    "#....#",
    "...##.",
    "..##..",
    "..##..",
]
ARMORY_GLYPH = [
    "#....#",
    ".#..#.",
    "..##..",
    "..##..",
    ".#..#.",
    "#....#",
]
PURITY_GLYPH = [
    "..##..",
    ".####.",
    "######",
    "######",
    ".####.",
    "..##..",
]
REVIVAL_GLYPH = [
    ".#..#.",
    "######",
    "######",
    ".####.",
    "..##..",
    "......",
]
INSIGHT_GLYPH = [
    "..##..",
    ".####.",
    "##..##",
    "##..##",
    ".####.",
    "..##..",
]
VOIDSTEP_GLYPH = [
    "##....",
    "##....",
    ".###..",
    "..###.",
    "....##",
    "....##",
]

CARD_FRAMES = 16
MODULE_STYLES = {
    "module_flight": ((30, 108, 138), (12, 37, 52), (122, 220, 245), FLIGHT_GLYPH, (233, 251, 255)),
    "module_invulnerable": ((154, 106, 28), (61, 42, 13), (255, 209, 102), SHIELD_GLYPH, (255, 247, 214)),
    "module_satiety": ((62, 124, 58), (23, 50, 24), (154, 224, 141), APPLE_GLYPH, (245, 255, 204)),
    "module_instant_mine": ((146, 78, 42), (54, 25, 14), (255, 170, 111), PICKAXE_GLYPH, (255, 234, 207)),
    "module_armament": ((75, 92, 130), (23, 31, 52), (170, 195, 235), ARMORY_GLYPH, (237, 246, 255)),
    "module_purity": ((48, 125, 116), (17, 47, 46), (122, 226, 210), PURITY_GLYPH, (226, 255, 248)),
    "module_revival": ((136, 55, 105), (48, 18, 38), (255, 145, 205), REVIVAL_GLYPH, (255, 230, 245)),
    "module_insight": ((62, 108, 112), (19, 41, 45), (133, 230, 219), INSIGHT_GLYPH, (235, 255, 251)),
    "module_voidstep": ((55, 72, 129), (18, 26, 54), (143, 178, 255), VOIDSTEP_GLYPH, (236, 243, 255)),
}


def mix(first, second, amount):
    return tuple(round(first[i] * (1.0 - amount) + second[i] * amount) for i in range(3))


def module(base, deep, light, glyph, glyph_color):
    """One 16x16 animated card strip: the centre lamp and icon breathe in sync."""
    # Keep the lower-right bevel visibly part of the frame without making it as
    # bright as the top-left highlight.
    edge = mix(base, light, 0.40)
    pixels = {
        (5 + col, 5 + row)
        for row, line in enumerate(glyph)
        for col, ch in enumerate(line)
        if ch == "#"
    }
    halo = {
        (x + dx, y + dy)
        for x, y in pixels
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
        if 5 <= x + dx <= 10 and 5 <= y + dy <= 10 and (x + dx, y + dy) not in pixels
    }
    frames = []
    for frame in range(CARD_FRAMES):
        pulse = 0.5 - 0.5 * math.cos(2.0 * math.pi * frame / CARD_FRAMES)
        img = blank()
        draw = ImageDraw.Draw(img)
        draw.rounded_rectangle((1, 1, 14, 14), radius=2, fill=OUTLINE)
        draw.rounded_rectangle((2, 2, 13, 13), radius=2, fill=deep)
        draw.rounded_rectangle((3, 3, 12, 12), radius=1, fill=base)
        draw.line((4, 3, 11, 3), fill=light)
        draw.line((3, 4, 3, 11), fill=light)
        draw.line((4, 12, 11, 12), fill=edge)
        draw.line((12, 4, 12, 11), fill=edge)
        draw.point((3, 4), fill=light)
        draw.point((4, 3), fill=light)

        # Dark lamp window; the glyph and its halo brighten and dim over 16 frames.
        draw.rounded_rectangle((4, 4, 11, 11), radius=1, fill=deep)
        panel = mix((6, 15, 23), light, 0.04 + 0.09 * pulse)
        draw.rectangle((5, 5, 10, 10), fill=(*panel, 255))
        for x, y in halo:
            draw.point((x, y), fill=(*mix(panel, glyph_color, 0.10 + 0.38 * pulse), 255))
        dim = mix(deep, glyph_color, 0.30)
        lit = mix(dim, glyph_color, 0.15 + 0.85 * pulse)
        for x, y in pixels:
            draw.point((x, y), fill=(*lit, 255))
        draw.rounded_rectangle((4, 4, 11, 11), radius=1,
                               outline=(*mix(deep, light, 0.18 + 0.55 * pulse), 255), width=1)
        frames.append(img)
    return frames


def binding_card():
    img = blank()
    draw = ImageDraw.Draw(img)
    ink = (30, 44, 62, 255)
    paper = (232, 218, 182, 255)
    highlight = (250, 241, 215, 255)
    muted = (105, 117, 128, 255)

    draw.rounded_rectangle((1, 2, 14, 13), radius=2, fill=OUTLINE)
    draw.rounded_rectangle((2, 3, 13, 12), radius=1, fill=paper)
    draw.line((3, 3, 12, 3), fill=highlight)
    draw.line((3, 4, 3, 11), fill=highlight)

    # Magnetic stripe.
    draw.rectangle((2, 7, 13, 8), fill=ink)
    draw.line((3, 7, 12, 7), fill=(62, 86, 108, 255))

    # Portrait chip and printed lines.
    draw.rectangle((4, 4, 6, 6), fill=(54, 108, 128, 255))
    draw.point((5, 4), fill=highlight)
    draw.line((8, 4, 11, 4), fill=muted)
    draw.line((8, 5, 10, 5), fill=muted)
    draw.line((4, 10, 9, 10), fill=muted)
    draw.line((4, 11, 8, 11), fill=muted)

    # Gold signing chip.
    draw.rectangle((11, 10, 12, 11), fill=(211, 164, 72, 255))
    draw.point((11, 10), fill=PALE_GOLD)
    return img


def authority_terminal():
    """16x16 opaque portable handheld Authority Terminal: grey metallic shell + emerald glowing screen."""
    pal = {
        ".": TRANSPARENT,
        "O": (18, 22, 26, 255),
        "H": (196, 202, 210, 255),
        "M": (138, 144, 152, 255),
        "D": (86, 92, 100, 255),
        "B": (20, 34, 28, 255),
        "1": (46, 148, 72, 255),
        "2": (82, 212, 106, 255),
        "3": (176, 248, 188, 255),
        "A": (110, 232, 134, 255),
        "K": (48, 54, 60, 255),
        "L": (232, 198, 86, 255),
    }
    grid = [
        "...........O....",
        "..........OAO...",
        "..OOOOOOOOOOO...",
        "..OHHHHHHHHHMO..",
        "..OHBBBBBBBBDO..",
        "..OHB322111BDO..",
        "..OHB222211BDO..",
        "..OHB211111BDO..",
        "..OHBBBBBBBBDO..",
        "..OMMMMMMMMMDO..",
        "..OMKKMKKMALDO..",
        "..OMKKMKKMMMDO..",
        "..OMMMMMMMMMDO..",
        "..ODDDDDDDDDDO..",
        "..OOOOOOOOOOOO..",
        "................",
    ]
    img = blank()
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), pal[ch])
    return img


def make_preview():
    names = list(COSMIC_UNIT_NAMES)
    names += list(MODULE_STYLES)
    names += ["binding_card"]
    docs = ROOT / "docs"
    docs.mkdir(parents=True, exist_ok=True)
    cell = 92
    sheet = Image.new("RGB", (cell * 4, cell * ((len(names) + 3) // 4)), (22, 29, 39))
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        image = Image.open(ITEM_DIR / (name + ".png")).convert("RGBA")
        if name in MODULE_STYLES:
            frame = CARD_FRAMES // 2
            image = image.crop((0, image.width * frame, image.width, image.width * (frame + 1)))
        elif name in COSMIC_UNIT_NAMES:
            image = peak_frame(image)
        image = image.resize((64, 64), Image.Resampling.NEAREST)
        x = (i % 4) * cell + 14
        y = (i // 4) * cell + 6
        sheet.paste(image, (x, y), image)
        short = (name.replace("general_disk_", "general_")
                 .replace("module_invulnerable", "invulnerable").replace("module_", "mod_"))
        draw.text((x, y + 66), short, fill=(225, 232, 240))
    sheet.save(docs / "texture_preview.png")


def make_logo(block):
    logo = Image.new("RGBA", (128, 128), (16, 23, 32, 255))
    border = ImageDraw.Draw(logo)
    border.rectangle((0, 0, 127, 127), outline=(85, 211, 233, 255), width=2)
    border.rectangle((5, 5, 122, 122), outline=(39, 108, 128, 255), width=1)
    enlarged = block.resize((104, 104), Image.Resampling.NEAREST)
    logo.alpha_composite(enlarged, (12, 12))
    return logo


def main():
    cosmic_sources = {}
    for tier, colors in GENERAL_DISKS.items():
        image = disk(colors)
        cosmic_sources[f"general_disk_{tier}"] = image
    ability_image = disk(ABILITY_UNIT_COLORS)
    cosmic_sources["ability_unit"] = ability_image
    cosmic_sources["creative_unit"] = open_ae2_texture(AE2_CREATIVE_CELL)
    for name, image in cosmic_sources.items():
        base_strip, mask_strip = cosmic_breathing_strips(image)
        save(base_strip, ITEM_DIR, name)
        save(mask_strip, AVARITIA_MASK_DIR, f"cmnhcore_{name}_mask")
        for path in (ITEM_DIR / (name + ".png"),
                     AVARITIA_MASK_DIR / f"cmnhcore_{name}_mask.png"):
            (path.parent / (path.name + ".mcmeta")).write_text(
                json.dumps({"animation": {"frametime": 4, "interpolate": True}}, indent=2) + "\n",
                encoding="utf-8",
            )
    for name, style in MODULE_STYLES.items():
        frames = module(*style)
        strip = Image.new("RGBA", (16, 16 * len(frames)), TRANSPARENT)
        for index, frame in enumerate(frames):
            strip.paste(frame, (0, index * 16))
        save(strip, ITEM_DIR, name)
        (ITEM_DIR / (name + ".png.mcmeta")).write_text(
            json.dumps({"animation": {"frametime": 4, "interpolate": True}}, indent=2) + "\n", encoding="utf-8")
    # Preserve player-approved custom binding_card.png if already present
    if not (ITEM_DIR / "binding_card.png").exists():
        save(binding_card(), ITEM_DIR, "binding_card")
    save(authority_terminal(), ITEM_DIR, "authority_terminal")
    save(make_logo(peak_frame(Image.open(ITEM_DIR / "creative_unit.png").convert("RGBA"))),
         ROOT / "src" / "main" / "resources", "simcreative_logo")
    make_preview()
    print("Generated", len(list(ITEM_DIR.glob("*.png"))), "item textures and",
          len(cosmic_sources), "Avaritia cosmic masks.")


if __name__ == "__main__":
    main()

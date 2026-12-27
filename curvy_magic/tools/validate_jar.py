#!/usr/bin/env python3
"""Validate built CurvyMagic JAR, textures, lang files, Mixin targets, and YAML config."""

import glob
import json
import os
import struct
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO = os.path.dirname(ROOT)
JARS = sorted(glob.glob(os.path.join(ROOT, "build", "libs", "CurvyMagic-*.jar")))
assert JARS, "No CurvyMagic-*.jar found under curvy_magic/build/libs/"
JAR_PATH = JARS[-1]

EXPECTED_TEXTURES = {
    "assets/curvy_magic/textures/block/tiny_mana_pipe.png": (32, 32),
    "assets/curvy_magic/textures/block/small_mana_pipe.png": (32, 32),
    "assets/curvy_magic/textures/block/mana_pipe.png": (32, 32),
    "assets/curvy_magic/textures/block/huge_mana_pipe.png": (64, 64),
    "assets/curvy_magic/textures/block/tiny_source_pipe.png": (32, 32),
    "assets/curvy_magic/textures/block/small_source_pipe.png": (32, 32),
    "assets/curvy_magic/textures/block/source_pipe.png": (32, 32),
    "assets/curvy_magic/textures/block/huge_source_pipe.png": (64, 64),
    "assets/curvy_magic/textures/block/mana_still.png": (16, 16),
    "assets/curvy_magic/textures/block/source_still.png": (16, 16),
    "assets/curvy_magic/textures/block/jar_glass.png": (16, 16),
    "assets/curvy_magic/textures/block/jar_wood.png": (16, 16),
    "assets/curvy_magic/textures/block/jar_bookwyrm.png": (16, 16),
    "assets/curvy_magic/textures/block/jar_spirit.png": (16, 16),
    "assets/curvy_magic/textures/gui/side_btn_none.png": (24, 24),
    "assets/curvy_magic/textures/gui/side_btn_in.png": (24, 24),
    "assets/curvy_magic/textures/gui/side_btn_out.png": (24, 24),
    "assets/curvy_magic/textures/gui/side_btn_both.png": (24, 24),
    "assets/curvy_magic/textures/gui/side_btn_util.png": (24, 24),
    "assets/curvy_magic/textures/gui/side_toggle_off.png": (56, 16),
    "assets/curvy_magic/textures/gui/side_toggle_eject_on.png": (56, 16),
    "assets/curvy_magic/textures/gui/side_toggle_pull_on.png": (56, 16),
    "assets/curvy_magic/textures/gui/side_toggle_gh_off.png": (64, 14),
    "assets/curvy_magic/textures/gui/side_toggle_gh_on.png": (64, 14),
    "assets/curvy_magic/textures/gui/side_btn_close.png": (14, 14),
    "assets/curvy_magic/textures/gui/side_tab_btn.png": (24, 24),
    "assets/curvy_magic/textures/gui/side_status_bg.png": (118, 16),
    "assets/curvy_magic/textures/gui/side_matrix_bg.png": (118, 92),
    "assets/curvy_magic/textures/gui/capsule_overlay_shell.png": (36, 28),
    "assets/curvy_magic/textures/gui/capsule_overlay_card.png": (36, 28),
    "assets/curvy_magic/textures/gui/capsule_overlay_jei.png": (36, 28),
    "assets/curvy_magic/textures/gui/bar_sheen_wave.png": (64, 7),
    "assets/curvy_magic/textures/gui/gtl_title_bar.png": (16, 16),
    "assets/curvy_magic/textures/gui/gtl_display.png": (182, 117),
    "assets/curvy_magic/textures/gui/gtl_slot_dark.png": (18, 18),
    "assets/curvy_magic/textures/misc/wanji_portal_banner.png": (531, 200),
    "assets/curvy_magic/textures/misc/astral_rift_curtain.png": (256, 256),
    "assets/curvy_magic/textures/block/wanji_anchor.png": (16, 16),
}

EXPECTED_PIPE_IDS = [
    "tiny_mana_pipe", "small_mana_pipe", "medium_mana_pipe", "large_mana_pipe", "huge_mana_pipe",
    "tiny_source_pipe", "small_source_pipe", "medium_source_pipe", "large_source_pipe", "huge_source_pipe",
]


def main():
    with zipfile.ZipFile(JAR_PATH) as z:
        names = set(z.namelist())

        # 1. neoforge.mods.toml
        assert "META-INF/neoforge.mods.toml" in names, "Missing neoforge.mods.toml"
        mods_toml = z.read("META-INF/neoforge.mods.toml").decode("utf-8")
        assert 'modId="curvy_magic"' in mods_toml
        assert 'version="1.2.21"' in mods_toml, "Expected CurvyMagic version 1.2.21 in neoforge.mods.toml"
        assert 'config="curvy_magic.mixins.json"' in mods_toml

        # 2. Mixin config and compiled classes
        assert "curvy_magic.mixins.json" in names, "Missing curvy_magic.mixins.json"
        mx = json.loads(z.read("curvy_magic.mixins.json").decode("utf-8"))
        pkg = mx["package"].replace(".", "/")
        assert mx.get("plugin") == "com.cmnh.curvymagic.mixin.CurvyMagicMixinPlugin", "Missing mixin plugin"
        assert "SimpleCapabilityTraitTypeMixin" in mx.get("mixins", []), "Missing SimpleCapabilityTraitTypeMixin in mixins"
        assert "SpiritCensusMixin" in mx.get("mixins", []), "Missing SpiritCensusMixin in mixins"
        assert "CreativeSearchDedupMixin" in mx.get("client", []), "Missing CreativeSearchDedupMixin in client mixins"
        assert f"{pkg}/CurvyMagicMixinPlugin.class" in names, "Missing CurvyMagicMixinPlugin.class"
        for cls_name in mx.get("mixins", []) + mx.get("client", []):
            path = f"{pkg}/{cls_name}.class"
            assert path in names, f"Missing compiled mixin class: {path}"

        for req_cls in [
            "com/cmnh/curvymagic/CurvyMagicMod.class",
            "com/cmnh/curvymagic/MagicVirtualFluid.class",
            "com/cmnh/curvymagic/MagicPipeConfig.class",
            "com/cmnh/curvymagic/bridge/MagicBridgeResolver.class",
            "com/cmnh/curvymagic/bridge/BotaniaManaBridge.class",
            "com/cmnh/curvymagic/bridge/ArsSourceBridge.class",
            "com/cmnh/curvymagic/bridge/AlchemicalSourcelinkHelper.class",
            "com/cmnh/curvymagic/bridge/BotaniaBrewHelper.class",
            "com/cmnh/curvymagic/bridge/Mbd2ShapeInfoBridge.class",
            "com/cmnh/curvymagic/bridge/Mbd2HatchRendererBridge.class",
            "com/cmnh/curvymagic/sideconfig/HatchSideConfigManager.class",
            "com/cmnh/curvymagic/sideconfig/Mbd2SideConfigUI.class",
            "com/cmnh/curvymagic/client/AdaptiveHatchRenderer.class",
            "com/cmnh/curvymagic/client/CmnhModernUITheme.class",
            "com/cmnh/curvymagic/client/JadeCenteredProgressStyle.class",
            "com/cmnh/curvymagic/jade/KjsJadeBridge.class",
            "com/cmnh/curvymagic/jade/AltarJadePlugin.class",
            "com/cmnh/curvymagic/bridge/MagicBlockingFluidHandler.class",
            "com/cmnh/curvymagic/bridge/CompositeFluidHandler.class",
            "com/cmnh/curvymagic/bridge/FluidHatchBarHandler.class",
            "com/cmnh/curvymagic/bridge/GreenhouseVisualSync.class",
            "com/cmnh/curvymagic/bridge/GreenhousePlantingManager.class",
            "com/cmnh/curvymagic/bridge/JarredMobEvents.class",
            "com/cmnh/curvymagic/block/JarredMobBlock.class",
            "com/cmnh/curvymagic/block/WanjiCorner.class",
            "com/cmnh/curvymagic/block/WanjiPortalAnchorBlock.class",
            "com/cmnh/curvymagic/block/WanjiPortalAnchorBlockEntity.class",
            "com/cmnh/curvymagic/block/WanjiPortalCurtainBlock.class",
            "com/cmnh/curvymagic/block/WanjiPortalManager.class",
            "com/cmnh/curvymagic/block/AstralRiftCurtainBlock.class",
            "com/cmnh/curvymagic/block/AstralRiftManager.class",
            "com/cmnh/curvymagic/client/WanjiPortalRenderer.class",
            "com/cmnh/curvymagic/client/AstralRiftPortalRenderer.class",
            "com/cmnh/curvymagic/jei/PortalTransformJeiPlugin.class",
            "com/cmnh/curvymagic/nailong/NailongControllerManager.class",
            "com/cmnh/curvymagic/nailong/NailongExportCommand.class",
            "com/cmnh/curvymagic/client/NailongBellyBeamRenderer.class",
            "com/cmnh/curvymagic/client/GreenhouseCropRenderer.class",
            "com/cmnh/curvymagic/client/CurvyMagicClient.class",
        ]:
            assert req_cls in names, f"Missing class: {req_cls}"

        assert "com/cmnh/curvymagic/client/CmnhJadeClientUI.class" not in names, "Obsolete CmnhJadeClientUI.class still present"

        # 2b. Verify strict client-only isolation: no common class outside client/ may reference SDFRectTexture
        for n in names:
            if n.endswith(".class") and not n.startswith("com/cmnh/curvymagic/client/"):
                raw = z.read(n)
                assert b"SDFRectTexture" not in raw, f"Client-only SDFRectTexture leaked into common class: {n}"

        # 2c. Verify medium & large greenhouse controller IDs and planting hatch are wired in sideconfig and adaptive hatch renderer
        for cls_path in [
            "com/cmnh/curvymagic/sideconfig/HatchSideConfigManager.class",
            "com/cmnh/curvymagic/client/AdaptiveHatchRenderer.class",
        ]:
            cls_raw = z.read(cls_path)
            assert b"medium_starlight_greenhouse" in cls_raw, f"Missing medium_starlight_greenhouse in {cls_path}"
            assert b"large_starlight_greenhouse" in cls_raw, f"Missing large_starlight_greenhouse in {cls_path}"
        assert b"planting_hatch" in z.read("com/cmnh/curvymagic/sideconfig/HatchSideConfigManager.class"), \
            "Missing planting_hatch in HatchSideConfigManager.class"
        for tiered_id in [
            b"mv_item_output_hatch", b"hv_item_output_hatch", b"ev_item_output_hatch", b"ev_mana_input_hatch",
            b"input_assembly", b"mv_input_assembly", b"hv_input_assembly", b"ev_input_assembly",
        ]:
            assert tiered_id in z.read("com/cmnh/curvymagic/sideconfig/HatchSideConfigManager.class"), \
                f"Missing {tiered_id!r} in HatchSideConfigManager.class"
        assert b"ManaHatchBridge" not in z.read("com/cmnh/curvymagic/sideconfig/HatchSideConfigManager.class"), \
            "HatchSideConfigManager must not reference ManaHatchBridge (causes <clinit> cycle)"
        assert b"ID_INPUT_ASSEMBLY" in z.read("com/cmnh/curvymagic/bridge/ManaHatchBridge.class"), \
            "Missing ID_INPUT_ASSEMBLY in ManaHatchBridge.class"
        assert b"mana_in" in z.read("com/cmnh/curvymagic/bridge/ManaHatchBridge$ManaHatchReceiver.class"), \
            "Missing mana_in trait resolution in ManaHatchBridge$ManaHatchReceiver.class"
        assert b"essentia_vitae_source" in z.read("com/cmnh/curvymagic/bridge/AlchemicalSourcelinkHelper.class"), \
            "Missing essentia_vitae_source in AlchemicalSourcelinkHelper.class"
        assert b"FarmlandWaterManager" in z.read("com/cmnh/curvymagic/bridge/GreenhouseVisualSync.class"), \
            "Missing FarmlandWaterManager hydration ticket in GreenhouseVisualSync.class"

        # 2d. Verify generic custom MBD2 multiblock export command & Naidou controller bridge literals exist
        export_raw = z.read("com/cmnh/curvymagic/nailong/NailongExportCommand.class")
        for literal in [b"export_mb", b"export_multiblock", b"export_nailong", b"cmnh_exports", b"naidou"]:
            assert literal in export_raw, f"Missing {literal!r} in NailongExportCommand.class"
        nailong_mgr_raw = z.read("com/cmnh/curvymagic/nailong/NailongControllerManager.class")
        for literal in [b"naidou_controller", b"AuthorityPortEngine", b"NAIDOU_TETHERS", b"getNaidouStatus"]:
            assert literal in nailong_mgr_raw, f"Missing {literal!r} in NailongControllerManager.class"

        # 3. Textures and exact dimensions
        for tex_path, (ew, eh) in EXPECTED_TEXTURES.items():
            assert tex_path in names, f"Missing texture: {tex_path}"
            b = z.read(tex_path)
            assert b[:8] == b"\x89PNG\r\n\x1a\n", f"Invalid PNG header: {tex_path}"
            w, h = struct.unpack(">II", b[16:24])
            assert (w, h) == (ew, eh), f"Wrong size for {tex_path}: {(w, h)} != {(ew, eh)}"

        # 4. Localization JSONs
        for lang_path in [
            "assets/curvy_magic/lang/zh_cn.json",
            "assets/curvy_magic/lang/en_us.json",
            "assets/curvy_pipes/lang/zh_cn.json",
            "assets/curvy_pipes/lang/en_us.json",
        ]:
            assert lang_path in names, f"Missing lang file: {lang_path}"
            obj = json.loads(z.read(lang_path).decode("utf-8"))
            if "curvy_pipes" in lang_path:
                for pid in EXPECTED_PIPE_IDS:
                    key = f"item.curvy_pipes.{pid}"
                    assert key in obj and obj[key].strip(), f"Missing {key} in {lang_path}"
            else:
                for key in [
                    "fluid_type.curvy_magic.mana",
                    "fluid_type.curvy_magic.source",
                    "curvy_magic.tooltip.mana_pipe",
                    "curvy_magic.tooltip.source_pipe",
                    "curvy_magic.tooltip.mana_rate",
                    "curvy_magic.tooltip.source_rate",
                    "curvy_magic.message.alchemical_berry_fed",
                    "curvy_magic.message.alchemical_full",
                    "block.curvy_magic.astral_rift_curtain",
                    "curvy_magic.jei.astral_rift",
                    "curvy_magic.jei.wanji_portal",
                ]:
                    assert key in obj and obj[key].strip(), f"Missing {key} in {lang_path}"

        assert "assets/curvy_magic/blockstates/astral_rift_curtain.json" in names, \
            "Missing astral_rift_curtain.json blockstate"

    # 4b. Validate Athena 5-tile CTM assets for cmnh:astral_frame
    cmnh_assets = os.path.join(REPO, "kubejs", "assets", "cmnh")
    af_bs = json.loads(open(os.path.join(cmnh_assets, "blockstates", "astral_frame.json"), encoding="utf-8").read())
    assert af_bs.get("athena:loader") == "athena:ctm", "astral_frame.json missing athena:ctm loader"
    for ctm_key in ("center", "empty", "horizontal", "vertical", "particle"):
        png_p = os.path.join(cmnh_assets, "textures", "block", "astral_frame_ctm", f"{ctm_key}.png")
        assert os.path.isfile(png_p), f"Missing CTM texture: {png_p}"
        b = open(png_p, "rb").read()
        assert b[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", b[16:24]) == (16, 16), f"Bad CTM PNG: {png_p}"

    # 4c. Validate 5-face arcane model & textures for cmnh:naidou_controller (strictly non-cube_all)
    nd_model = json.loads(open(os.path.join(cmnh_assets, "models", "block", "naidou_controller.json"), encoding="utf-8").read())
    nd_tex = nd_model.get("textures", {})
    assert len({nd_tex.get(f) for f in ("north", "south", "east", "up", "down")}) == 5, \
        f"naidou_controller.json must have 5 distinct face textures, got {nd_tex}"
    for tname in ("naidou_front.png", "naidou_top.png", "nailong_arcane_side.png", "nailong_arcane_back.png", "nailong_arcane_bottom.png"):
        tp = os.path.join(cmnh_assets, "textures", "block", tname)
        assert os.path.isfile(tp), f"Missing Naidou texture: {tp}"
        b = open(tp, "rb").read()
        assert b[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", b[16:24]) == (16, 16), f"Bad Naidou PNG: {tp}"

    # 4d. Validate 5-face non-cube_all models & cutout overlays for all 4 tiers of Starlight Input Assembly
    for pfx in ("", "mv_", "hv_", "ev_"):
        ia_model_p = os.path.join(cmnh_assets, "models", "block", f"{pfx}input_assembly.json")
        assert os.path.isfile(ia_model_p), f"Missing Input Assembly model: {ia_model_p}"
        ia_tex = json.loads(open(ia_model_p, encoding="utf-8").read()).get("textures", {})
        assert len({ia_tex.get(f) for f in ("north", "south", "east", "up", "down")}) == 5, \
            f"{pfx}input_assembly.json must have 5 distinct face textures, got {ia_tex}"
        for face_sfx in ("front", "side", "back", "top", "bottom"):
            tp = os.path.join(cmnh_assets, "textures", "block", f"{pfx}input_assembly_{face_sfx}.png")
            assert os.path.isfile(tp), f"Missing Input Assembly texture: {tp}"
            b = open(tp, "rb").read()
            assert b[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", b[16:24]) == (16, 16), f"Bad PNG: {tp}"
        ov_p = os.path.join(cmnh_assets, "textures", "block", "overlay", f"{pfx}input_assembly_overlay.png")
        assert os.path.isfile(ov_p), f"Missing Input Assembly overlay texture: {ov_p}"
        b_ov = open(ov_p, "rb").read()
        assert b_ov[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", b_ov[16:24]) == (16, 16), f"Bad PNG: {ov_p}"

    # 5. Validate config/curvy_pipes.yaml contains all 10 magic pipes & references valid textures
    cfg_path = os.path.join(REPO, "config", "curvy_pipes.yaml")
    assert os.path.exists(cfg_path), f"Missing {cfg_path}"
    cfg_text = open(cfg_path, encoding="utf-8").read()
    for pid in EXPECTED_PIPE_IDS:
        assert f"id: {pid}," in cfg_text, f"Missing {pid} in config/curvy_pipes.yaml"
    for tex in [
        "curvy_magic:block/tiny_mana_pipe",
        "curvy_magic:block/small_mana_pipe",
        "curvy_magic:block/mana_pipe",
        "curvy_magic:block/huge_mana_pipe",
        "curvy_magic:block/tiny_source_pipe",
        "curvy_magic:block/small_source_pipe",
        "curvy_magic:block/source_pipe",
        "curvy_magic:block/huge_source_pipe",
    ]:
        assert tex in cfg_text, f"Missing texture ref {tex} in config/curvy_pipes.yaml"

    # 6. Verify Mixin bytecode targets against curvy-pipes-api.jar
    cp_api = os.path.join(ROOT, "build", "curvy-pipes-api.jar")
    if os.path.exists(cp_api):
        with zipfile.ZipFile(cp_api) as cz:
            assert "cyb0124/curvy_pipes/inv/FluidInv.class" in cz.namelist()
            assert "cyb0124/curvy_pipes/common/CommonHandler.class" in cz.namelist()
            fluid_inv_bytes = cz.read("cyb0124/curvy_pipes/inv/FluidInv.class")
            assert b"resolve" in fluid_inv_bytes
            assert b"(Lnet/minecraft/server/level/ServerLevel;IIIB)Lcyb0124/curvy_pipes/inv/FluidInv;" in fluid_inv_bytes
            assert b"getCapability" in fluid_inv_bytes
            common_bytes = cz.read("cyb0124/curvy_pipes/common/CommonHandler.class")
            assert b"loadConfig" in common_bytes
            assert b"(Ljava/lang/String;)V" in common_bytes

    ars_api = os.path.join(ROOT, "build", "ars-nouveau-api.jar")
    if os.path.exists(ars_api):
        with zipfile.ZipFile(ars_api) as az:
            target_cls = "com/hollingsworth/arsnouveau/common/block/tile/AlchemicalSourcelinkTile.class"
            assert target_cls in az.namelist(), f"Missing {target_cls} in ars-nouveau-api.jar"
            alch_bytes = az.read(target_cls)
            assert b"tick" in alch_bytes
            assert b"findNearbyPotion" in alch_bytes

    print(f"OK: {os.path.basename(JAR_PATH)} passed all JAR, texture, lang, config, and Mixin target checks.")


if __name__ == "__main__":
    main()

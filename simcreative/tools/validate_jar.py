"""Static integrity checks for the built CMNHcore jar."""
import hashlib
import io
import json
import re
import sys
import zipfile
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src" / "main" / "resources"
JAVA = ROOT / "src" / "main" / "java"


def fail(message):
    print("FAIL:", message)
    raise SystemExit(1)


def check(condition, message):
    if not condition:
        fail(message)


def main():
    jars = sorted((ROOT / "build" / "libs").glob("CMNHcore-*.jar"))
    check(len(jars) == 1, f"expected exactly one built jar, found {jars}")
    jar = jars[0]
    with zipfile.ZipFile(jar) as archive:
        bad = archive.testzip()
        check(bad is None, f"corrupt zip entry: {bad}")
        names = set(archive.namelist())
        print(f"jar: {jar.name} ({jar.stat().st_size} bytes, {len(names)} entries)")

        resource_files = sorted(p.relative_to(RES).as_posix() for p in RES.rglob("*") if p.is_file())
        missing = [name for name in resource_files if name not in names]
        check(not missing, f"resources missing from jar: {missing}")
        classes = [name for name in names if name.endswith(".class")]
        check(len(classes) >= 20, f"only {len(classes)} class files in jar")
        check("META-INF/neoforge.mods.toml" in names, "neoforge.mods.toml missing from jar")
        print(f"resources: {len(resource_files)} present, classes: {len(classes)}")

        json_names = sorted(n for n in names if n.endswith(".json") or n.endswith(".mcmeta"))
        parsed = {}
        for name in json_names:
            try:
                parsed[name] = json.loads(archive.read(name).decode("utf-8"))
            except Exception as error:
                fail(f"{name}: {error}")
        print(f"JSON: {len(parsed)} files parsed")

        # Every generated item/block model resolves, including its texture.
        asset_models = [n for n in parsed if n.startswith("assets/simcreative/models/")]
        for model_name in asset_models:
            model = parsed[model_name]
            for key, value in model.get("textures", {}).items():
                if not isinstance(value, str) or value.startswith("#") or ":" not in value:
                    continue
                namespace, path = value.split(":", 1)
                if namespace == "simcreative":
                    texture_name = f"assets/simcreative/textures/{path}.png"
                    check(texture_name in names, f"{model_name}: missing texture {texture_name}")
            parent = model.get("parent")
            if parent and parent.startswith("simcreative:"):
                parent_path = "assets/simcreative/models/" + parent.split(":", 1)[1] + ".json"
                check(parent_path in names, f"{model_name}: missing parent {parent_path}")
        # The seven unit items use our Re-Avaritia-compatible tinted cosmic
        # loader. It bakes and renders the original Avaritia cosmic layer but
        # multiplies the cosmic pass only by a unit-specific shader colour.
        # Both the coloured band of each base item and its cosmic mask are 16-frame
        # breathing strips. Mask sprites must live in Avaritia's namespace because
        # that is the namespace its mask/ directory source stitches into the block
        # atlas. Frame 0 is 25% and frame 8 is 150% brightness; 8-bit channels
        # saturate at 255 above 100%.
        cosmic_units = {
            "creative_unit": {
                "base": "981fb7b086398493942a72d00d3bebd9064a5081828f12c0c90f3689acf35176",
                "mask": "8ff39d2a77cc6ba68c52c3983a3670137e1955b63cad0dee5c72ffee0ba4a3fd",
            },
            "general_disk_1": {
                "base": "1184b316f22734cde44f730da95cf1928d16a646ecac32608ea5b61e0978f71f",
                "mask": "1601a58078f0229bae85314780edcb4ed8f4c3cb4c5755d77256581569109b18",
            },
            "general_disk_2": {
                "base": "9cddad4f2bd04e605822d45f4df4fb14520852da106a11cc5964b72768d92134",
                "mask": "1601a58078f0229bae85314780edcb4ed8f4c3cb4c5755d77256581569109b18",
            },
            "general_disk_3": {
                "base": "1700a917b90b1cc0d1710214c4504ee90a8b12240ce38e2d5f21cce41ecabdd3",
                "mask": "1601a58078f0229bae85314780edcb4ed8f4c3cb4c5755d77256581569109b18",
            },
            "general_disk_4": {
                "base": "aa1af5e53a654012b38c0eeefa560a58f098f4df822ea977f1137fce32ec38de",
                "mask": "1601a58078f0229bae85314780edcb4ed8f4c3cb4c5755d77256581569109b18",
            },
            "general_disk_5": {
                "base": "84408869972aec9da5df478f24c89b1ce0cb0299e89dfac06e6d4f276b5e6cde",
                "mask": "1601a58078f0229bae85314780edcb4ed8f4c3cb4c5755d77256581569109b18",
            },
            "ability_unit": {
                "base": "1b77f26b7a239db9b2fc22c68edcbebee110912447c0974226a4ffd4996e712e",
                "mask": "1601a58078f0229bae85314780edcb4ed8f4c3cb4c5755d77256581569109b18",
            },
        }
        actual_cosmic_masks = {
            n for n in names if n.startswith("assets/avaritia/textures/mask/item/cmnhcore_") and n.endswith(".png")
        }
        check(len(actual_cosmic_masks) == len(cosmic_units),
              f"expected seven Avaritia cosmic masks, found {sorted(actual_cosmic_masks)}")
        breathing_meta = {"animation": {"frametime": 4, "interpolate": True}}
        for unit_name, hashes in cosmic_units.items():
            unit_model = parsed[f"assets/simcreative/models/item/{unit_name}.json"]
            check(unit_model.get("loader") == "simcreative:cosmic_tint",
                  f"{unit_name}: must use the per-unit simcreative:cosmic_tint loader")
            check(unit_model.get("textures", {}).get("layer0") == f"simcreative:item/{unit_name}",
                  f"{unit_name}: cosmic base layer must point at its generated breathing strip")
            cosmic = unit_model.get("cosmic")
            check(isinstance(cosmic, dict) and "mask" in cosmic, f"{unit_name}: missing cosmic.mask")
            mask_ref = cosmic["mask"]
            check(mask_ref == f"avaritia:mask/item/cmnhcore_{unit_name}_mask",
                  f"{unit_name}: unexpected cosmic mask reference {mask_ref!r}")
            mask_path = f"assets/avaritia/textures/{mask_ref.split(':', 1)[1]}.png"
            base_path = f"assets/simcreative/textures/item/{unit_name}.png"
            layer_images = {}
            for layer, path in (("base", base_path), ("mask", mask_path)):
                check(path in names, f"{unit_name}: cosmic {layer} missing from jar: {path}")
                data = archive.read(path)
                actual_hash = hashlib.sha256(data).hexdigest()
                check(actual_hash == hashes[layer],
                      f"{unit_name}: cosmic {layer} breathing strip changed ({actual_hash})")
                width = int.from_bytes(data[16:20], "big")
                height = int.from_bytes(data[20:24], "big")
                check((width, height) == (16, 256),
                      f"{unit_name} {layer}: expected 16-frame 16x256 breathing strip, got {width}x{height}")
                check(parsed.get(path + ".mcmeta") == breathing_meta,
                      f"{unit_name} {layer}: expected interpolated 16-frame breathing metadata")
                image = Image.open(io.BytesIO(data)).convert("RGBA")
                layer_images[layer] = image
                totals = [
                    sum(sum(image.getpixel((x, y))[:3])
                        for y in range(frame * 16, (frame + 1) * 16) for x in range(16))
                    for frame in range(16)
                ]
                check(totals[8] == max(totals) and totals[0] == min(totals),
                      f"{unit_name} {layer}: breathing peak must include frame 8 and trough must be frame 0")
                check(totals[0] < totals[8],
                      f"{unit_name} {layer}: frame 0 must be dimmer than frame 8")
            housing_colors = {
                (65, 63, 84), (77, 77, 103), (105, 109, 136), (135, 143, 165),
                (154, 159, 180), (173, 176, 196), (203, 204, 212), (222, 223, 227),
                (242, 242, 242),
            }
            base_peak = layer_images["base"].crop((0, 128, 16, 144))
            base_trough = layer_images["base"].crop((0, 0, 16, 16))
            base_mid = layer_images["base"].crop((0, 64, 16, 80))
            mask_peak = layer_images["mask"].crop((0, 128, 16, 144))
            mask_trough = layer_images["mask"].crop((0, 0, 16, 16))
            accent_pixels = {
                (x, y) for y in range(16) for x in range(16)
                if base_peak.getpixel((x, y))[3]
                and base_peak.getpixel((x, y))[:3] not in housing_colors
            }
            expected_accent_pixels = 39 if unit_name == "creative_unit" else 34
            check(len(accent_pixels) == expected_accent_pixels,
                  f"{unit_name}: expected all {expected_accent_pixels} coloured-band pixels, found {len(accent_pixels)}")
            masked_peak = {
                (x, y) for y in range(16) for x in range(16)
                if mask_peak.getpixel((x, y))[0]
            }
            check(masked_peak == accent_pixels,
                  f"{unit_name}: cosmic mask must cover every coloured-band pixel (outer lobes and pale highlights included) and no neutral housing pixel")
            check(all(mask_peak.getpixel(p)[0] == 255 for p in accent_pixels),
                  f"{unit_name}: every coloured-band cosmic mask pixel must peak at 150% brightness, clamped to 255")
            peak_total = sum(sum(base_peak.getpixel(p)[:3]) for p in accent_pixels)
            trough_total = sum(sum(base_trough.getpixel(p)[:3]) for p in accent_pixels)
            mid_total = sum(sum(base_mid.getpixel(p)[:3]) for p in accent_pixels)
            mask_trough_total = sum(mask_trough.getpixel(p)[0] for p in accent_pixels)
            check(all(mask_trough.getpixel(p)[0] == 64 for p in accent_pixels)
                  and mask_trough_total == 64 * len(accent_pixels),
                  f"{unit_name}: cosmic mask must be at its 25% floor (64) on frame 0")
            check(trough_total > 0 and peak_total > trough_total,
                  f"{unit_name}: coloured band must be lit at its 25% floor and brighter at its 150% peak")
            check(2 * mid_total < trough_total + peak_total,
                  f"{unit_name}: frame 4 must sit below the linear midpoint so the restrained dark phase and bright peak read as clearly as the card pulse")
            check(all(base_trough.getpixel(p)[3] == base_peak.getpixel(p)[3] for p in accent_pixels),
                  f"{unit_name}: breathing must not change the band's alpha")
            unclipped_channels = [
                (p, c) for p in accent_pixels for c in range(3)
                if base_peak.getpixel(p)[c] < 255
            ]
            check(unclipped_channels and all(
                abs(base_trough.getpixel(p)[c] - round(base_peak.getpixel(p)[c] / 6.0)) <= 1
                for p, c in unclipped_channels
            ), f"{unit_name}: frame 0 base brightness must be 25% of the source (1/6 of the unclipped 150% peak)")
        generator_source = (ROOT / "tools" / "generate_textures.py").read_text(encoding="utf-8")
        check("def cosmic_mask(source):" in generator_source
              and "def cosmic_breathing_strips(source):" in generator_source
              and "UNIT_HOUSING_COLORS = frozenset((" in generator_source
              and "COSMIC_BREATH_MIN = 0.25" in generator_source
              and "COSMIC_BREATH_MAX = 1.50" in generator_source
              and "COSMIC_BREATH_CURVE = 2.4" in generator_source
              and "shaped_pulse = pulse ** COSMIC_BREATH_CURVE" in generator_source
              and "factor = COSMIC_BREATH_MIN + (COSMIC_BREATH_MAX - COSMIC_BREATH_MIN) * shaped_pulse" in generator_source
              and 'AVARITIA_MASK_DIR = ROOT / "src" / "main" / "resources" / "assets" / "avaritia" / "textures" / "mask" / "item"'
              in generator_source,
              "cosmic masks must stay reproducible through tools/generate_textures.py")
        tint_src = (JAVA / "dev" / "simcreative" / "CosmicTintModelLoader.java").read_text(encoding="utf-8")
        client_src = (JAVA / "dev" / "simcreative" / "ClientEvents.java").read_text(encoding="utf-8")
        build_src = (ROOT / "build.ps1").read_text(encoding="utf-8")
        check("extends BaseModelLoader" in tint_src
              and "extends BaseGeometry<CosmicTintGeometry>" in tint_src
              and "super(baseModel);" in tint_src
              and "extends CosmicBakeModel" in tint_src
              and "renderCosmicLayer" in tint_src
              and "RenderSystem.setShaderColor" in tint_src
              and "finally" in tint_src
              and "UNIT_TINTS" in tint_src,
              "cosmic tint loader must resolve the base item parent and wrap Avaritia's cosmic pass with a restored shader colour")
        check("ModelEvent.RegisterGeometryLoaders" in client_src
              and "CosmicTintModelLoader.ID" in client_src
              and '"cosmic_tint"' in tint_src
              and "SimCreativeMod.MODID" in tint_src,
              "ClientEvents must register the simcreative:cosmic_tint geometry loader")
        check("dev/simcreative/CosmicTintModelLoader.class" in names
              and "dev/simcreative/CosmicTintModelLoader$CosmicTintGeometry.class" in names
              and "dev/simcreative/CosmicTintModelLoader$CosmicTintBakedModel.class" in names,
              "compiled cosmic tint loader is missing from the jar")
        check("Re-Avaritia-neoforge" in build_src and "avaritia-api.jar" in build_src,
              "build.ps1 must compile the tinted loader against Re-Avaritia")
        print("cosmic units: seven per-unit simcreative:cosmic_tint models, synchronized 16-frame breathing bands/masks verified")
        for block_id in ("authority_port", "authority_drive"):
            blockstate = parsed[f"assets/simcreative/blockstates/{block_id}.json"]
            for variant in blockstate.get("variants", {}).values():
                model = variant["model"].split(":", 1)
                check(model[0] in ("simcreative", "ae2"),
                      f"blockstate {block_id} references an unexpected model namespace: {model[0]}")
                if model[0] == "simcreative":
                    check(f"assets/simcreative/models/{model[1]}.json" in names,
                          f"blockstate model missing for {block_id}: {model[1]}")
        port_variants = parsed["assets/simcreative/blockstates/authority_port.json"].get("variants", {})
        facing_rotation = {"north": 0, "east": 90, "south": 180, "west": 270}
        expected_port_variants = {
            f"facing={facing},powered={powered}": {
                "model": "simcreative:block/authority_port" if powered == "false" else "simcreative:block/authority_port_on",
                **({"y": rotation} if rotation else {}),
            }
            for facing, rotation in facing_rotation.items()
            for powered in ("false", "true")
        }
        check(port_variants == expected_port_variants,
              "authority_port must map its 4 facings and 2 powered states to its green AE2-derived models")
        check(parsed["assets/simcreative/models/item/authority_port.json"].get("parent") == "simcreative:block/authority_port",
              "authority_port item must use the green AE2-derived io_port model")
        port_model = parsed["assets/simcreative/models/block/authority_port.json"]
        check(port_model == {
            "parent": "ae2:block/io_port",
            "textures": {
                "top": "simcreative:block/authority_port_top_off",
                "particle": "simcreative:block/authority_port_front_off",
                "front": "simcreative:block/authority_port_front_off",
                "back": "simcreative:block/authority_generic_back",
                "bottom": "simcreative:block/authority_generic_bottom",
                "side": "simcreative:block/authority_generic_side",
            },
        }, "authority_port must keep AE2 io_port's geometry/display and override its textures with grey/green AE2-derived art")
        port_on_model = parsed["assets/simcreative/models/block/authority_port_on.json"]
        check(port_on_model == {
            "parent": "ae2:block/spatial_io_port",
            "textures": {
                "particle": "simcreative:block/authority_port_front",
                "top": "simcreative:block/authority_port_top",
                "front": "simcreative:block/authority_port_front",
                "back": "simcreative:block/authority_generic_back",
                "bottom": "simcreative:block/authority_generic_bottom",
                "side": "simcreative:block/authority_generic_side",
            },
        }, "authority_port_on must mirror AE2's io_port_on parent/overrides with grey/green derived textures")
        drive_variants = parsed["assets/simcreative/blockstates/authority_drive.json"].get("variants", {})
        check(set(drive_variants) == {f"facing={d}" for d in ("north", "east", "south", "west")},
              "authority_drive must have four horizontal facing variants")
        check(all(v.get("model") == "ae2:block/simcreative_authority_drive" for v in drive_variants.values()),
              "authority_drive must use the AE2 DriveBakedModel built-in id with the derived chassis")
        check({v.get("y", 0) for v in drive_variants.values()} == {0, 90, 180, 270},
              "authority_drive facing variants must rotate AE2's Drive model")
        check(parsed["assets/simcreative/models/item/authority_drive.json"].get("parent") == "simcreative:block/authority_drive_base",
              "authority_drive item must use the AE2-derived Drive base model")
        expected_port_pngs = {
            "assets/simcreative/textures/block/authority_port_front.png",
            "assets/simcreative/textures/block/authority_port_front_off.png",
            "assets/simcreative/textures/block/authority_port_top.png",
            "assets/simcreative/textures/block/authority_port_top_off.png",
        }
        actual_port_pngs = {
            n for n in names
            if n.startswith("assets/simcreative/textures/block/authority_port") and n.endswith(".png")
        }
        check(actual_port_pngs == expected_port_pngs,
              f"expected only the four AE2-derived green port textures: {sorted(actual_port_pngs)}")
        expected_port_png_hashes = {
            "assets/simcreative/textures/block/authority_port_front.png": "d208eee4c0d5e49b9f92687976dbe7fe173c6d8d1d96a958b5352e0a5507f92b",
            "assets/simcreative/textures/block/authority_port_front_off.png": "26fef8a6e757427868896888f1447e71cc5be58afc13e0088c5011fb63a3593b",
            "assets/simcreative/textures/block/authority_port_top.png": "e554d1030a12fac710991147384eb5fa0c26fc59b621679a81f24c5c52b5644d",
            "assets/simcreative/textures/block/authority_port_top_off.png": "9cb928d6a9f0092d571ddbf388918960def75706003e16de59f03d992eec4142",
        }
        for texture_name, expected_hash in expected_port_png_hashes.items():
            actual_hash = hashlib.sha256(archive.read(texture_name)).hexdigest()
            check(actual_hash == expected_hash,
                  f"{texture_name}: no longer matches the pinned AE2-derived green recolor")
        expected_recoloured_block_pngs = {
            "assets/simcreative/textures/block/authority_port_front.png",
            "assets/simcreative/textures/block/authority_port_front_off.png",
            "assets/simcreative/textures/block/authority_port_top.png",
            "assets/simcreative/textures/block/authority_port_top_off.png",
            "assets/simcreative/textures/block/authority_drive_front.png",
            "assets/simcreative/textures/block/authority_drive_inside.png",
            "assets/simcreative/textures/block/authority_drive_inside_top.png",
            "assets/simcreative/textures/block/authority_drive_inside_bottom.png",
            "assets/simcreative/textures/block/authority_generic_front.png",
            "assets/simcreative/textures/block/authority_generic_back.png",
            "assets/simcreative/textures/block/authority_generic_side.png",
            "assets/simcreative/textures/block/authority_generic_top.png",
            "assets/simcreative/textures/block/authority_generic_bottom.png",
        }
        actual_recoloured_block_pngs = {
            n for n in names
            if n.startswith("assets/simcreative/textures/block/authority_") and n.endswith(".png")
        }
        check(actual_recoloured_block_pngs == expected_recoloured_block_pngs,
              f"unexpected block texture set (only AE2-derived grey/green recolours should ship): "
              f"{sorted(actual_recoloured_block_pngs ^ expected_recoloured_block_pngs)}")
        for texture_name in (
                "authority_drive_front", "authority_drive_inside", "authority_drive_inside_top",
                "authority_drive_inside_bottom", "authority_generic_front", "authority_generic_back",
                "authority_generic_side", "authority_generic_top", "authority_generic_bottom"):
            check(f"assets/simcreative/textures/block/{texture_name}.png" in names,
                  f"missing AE2-derived grey/green drive/generic texture: {texture_name}")
        derived_drive = parsed["assets/simcreative/models/block/authority_drive_base.json"]
        check(derived_drive.get("parent") == "block/block" and len(derived_drive.get("elements", [])) == 14,
              "authority_drive_base must keep AE2 drive_base's geometry (parent block/block, 14 elements)")
        check(derived_drive.get("textures") == {
            "5": "simcreative:block/authority_generic_back",
            "6": "simcreative:block/authority_generic_front",
            "inside": "simcreative:block/authority_drive_inside",
            "side": "simcreative:block/authority_generic_side",
            "bottom": "simcreative:block/authority_generic_bottom",
            "top": "simcreative:block/authority_generic_top",
            "particle": "simcreative:block/authority_drive_front",
            "front": "simcreative:block/authority_drive_front",
            "inside_top": "simcreative:block/authority_drive_inside_top",
            "inside_bottom": "simcreative:block/authority_drive_inside_bottom",
        }, "authority_drive_base must keep AE2's texture mapping keys and use the grey/green derived AE2 textures")
        port_block_src = (JAVA / "dev" / "simcreative" / "AuthorityPortBlock.java").read_text(encoding="utf-8")
        for snippet in (
                "extends AEBaseEntityBlock<AuthorityPortBlockEntity>",
                'BooleanProperty POWERED = BooleanProperty.create("powered")',
                "updateBlockStateFromBlockEntity",
                "currentState.setValue(POWERED, be.isActive())",
        ):
            check(snippet in port_block_src,
                  f"AuthorityPortBlock must mirror AE2 IOPortBlock's powered model state: missing {snippet!r}")
        port_be_src = (JAVA / "dev" / "simcreative" / "AuthorityPortBlockEntity.java").read_text(encoding="utf-8")
        for snippet in (
                "private boolean isActive = false",
                "getMainNode().isOnline()",
                "onMainNodeStateChanged",
                "markForUpdate()",
                "protected void writeToStream(RegistryFriendlyByteBuf data)",
                "protected boolean readFromStream(RegistryFriendlyByteBuf data)",
                "data.writeBoolean(isActive())",
                "boolean active = data.readBoolean()",
        ):
            check(snippet in port_be_src,
                  f"AuthorityPortBlockEntity must mirror AE2 IOPortBlockEntity's streamed online state: missing {snippet!r}")
        for forbidden in ("getUpdatePacket", "getUpdateTag"):
            check(forbidden not in port_be_src,
                  f"AuthorityPortBlockEntity must rely on AEBaseBlockEntity's streamed update packet, not {forbidden}")
        registry_src = (JAVA / "dev" / "simcreative" / "ModRegistry.java").read_text(encoding="utf-8")
        for snippet in (
                "onCommonSetup(FMLCommonSetupEvent event)",
                "modBus.addListener(ModRegistry::onCommonSetup)",
                "PORT_BLOCK.get().setBlockEntity(AuthorityPortBlockEntity.class, PORT_BE.get(), null,",
                "(level, pos, state, be) -> be.serverTick());",
        ):
            check(snippet in registry_src,
                  f"ModRegistry must attach the AEBaseEntityBlock block entity type: missing {snippet!r}")
        generator_src = (ROOT / "tools" / "generate_textures.py").read_text(encoding="utf-8")
        for forbidden in ("AE2_DERIVED_BLOCK_TEXTURES", "ae2_derived_block_texture", "BLOCK_DIR / \"variant\""):
            check(forbidden not in generator_src,
                  f"texture generator contains a retired port-art path: {forbidden!r}")
        for snippet in ("AE2_BLOCK_RECOLORED", "AE2_PART_RECOLORED", "authority_recolor",
                        "AUTHORITY_GREEN_HUE = 125.0 / 360.0",
                        "AUTHORITY_GREEN_SATURATION_BOOST = 1.6"):
            check(snippet in generator_src,
                  f"texture generator must recolour AE2 casing greys + accents: missing {snippet!r}")
        drive_model_src = (JAVA / "dev" / "simcreative" / "AuthorityDriveModel.java").read_text(encoding="utf-8")
        for snippet in (
                "extends DriveModel",
                '"simcreative", "block/authority_drive_base"',
                "new DriveBakedModel(state.getRotation(), base, cellModels, defaultCell)",
        ):
            check(snippet in drive_model_src, f"AuthorityDriveModel no longer wraps AE2's DriveBakedModel: missing {snippet!r}")
        client_src = (JAVA / "dev" / "simcreative" / "ClientEvents.java").read_text(encoding="utf-8")
        check("BuiltInModelHooks.addBuiltInModel(AuthorityDriveModel.ID, new AuthorityDriveModel());" in client_src,
              "ClientEvents must register the AE2-derived drive built-in model during client init")
        terminal_item_model = parsed["assets/simcreative/models/item/authority_terminal.json"]
        check(terminal_item_model == {
            "parent": "ae2:item/display_base",
            "textures": {
                "sides": "simcreative:part/authority_terminal_monitor_sides",
                "back": "simcreative:part/authority_terminal_monitor_back",
                "front_base": "simcreative:part/authority_terminal_monitor_front",
                "front_bright": "ae2:part/terminal_bright",
                "front_medium": "ae2:part/terminal_medium",
                "front_dark": "ae2:part/terminal_dark",
                "front_medium_bright": "ae2:part/monitor_colored",
            },
        }, "authority_terminal item must use AE2's display_base with grey/green housing and AE2's white tinted screen masks")
        expected_terminal_textures = {
            "lightsBright": "simcreative:part/authority_terminal_bright",
            "lightsMedium": "simcreative:part/authority_terminal_medium",
            "lightsDark": "simcreative:part/authority_terminal_dark",
        }
        for suffix in ("on", "off"):
            model_name = f"assets/simcreative/models/part/authority_terminal_{suffix}.json"
            check(model_name in parsed, f"missing authority terminal {suffix} part model")
            terminal_model = parsed[model_name]
            check(terminal_model.get("textures") == expected_terminal_textures,
                  f"{model_name}: must use the three cyan-recoloured AE2 terminal masks")
            check("parent" not in terminal_model,
                  f"{model_name}: must carry AE2 terminal_on/off's complete geometry directly")
            terminal_elements = terminal_model.get("elements", [])
            check(len(terminal_elements) == 3, f"{model_name}: must keep AE2's three screen layers")
            for element in terminal_elements:
                check(element.get("from") == [2, 2, 0] and element.get("to") == [14, 14, 2],
                      f"{model_name}: must keep AE2's terminal screen-layer geometry unchanged")
                faces = element.get("faces", {})
                check(set(faces) == {"north"}, f"{model_name}: screen layer must keep only AE2's north face")
                face = faces["north"]
                check("tintindex" not in face,
                      f"{model_name}: cyan screen masks are pre-tinted, tintindex would tint them twice")
                if suffix == "on":
                    check(face.get("neoforge_data") == {"block_light": 15, "sky_light": 15},
                          f"{model_name}: online screen layers must keep AE2's full-bright lighting")
                else:
                    check("neoforge_data" not in face,
                          f"{model_name}: offline screen layers must keep AE2's unlit appearance")
        authority_part_model_specs = (
            ("base", {
                "sides": "simcreative:part/authority_terminal_monitor_sides",
                "sidesStatus": "simcreative:part/authority_terminal_monitor_sides_status",
                "back": "simcreative:part/authority_terminal_monitor_back",
                "front": "simcreative:part/authority_terminal_monitor_front",
                "particle": "simcreative:part/authority_terminal_monitor_back",
            }, 2, False, False),
            ("status_off", {"indicator": "simcreative:part/authority_terminal_status_off"}, 4, False, False),
            ("status_on", {"indicator": "simcreative:part/authority_terminal_status_on"}, 4, False, True),
            ("status_has_channel", {"indicator": "simcreative:part/authority_terminal_status_has_channel"}, 4, False, True),
        )
        for suffix, expected_textures, expected_elements, _unused, lit in authority_part_model_specs:
            model_name = f"assets/simcreative/models/part/authority_terminal_{suffix}.json"
            check(model_name in parsed, f"missing AE2-derived authority terminal {suffix} model")
            model = parsed[model_name]
            check(model.get("textures") == expected_textures,
                  f"{model_name}: must reference the grey/green derived AE2 textures")
            check("parent" not in model, f"{model_name}: must carry AE2's geometry directly")
            elements = model.get("elements", [])
            check(len(elements) == expected_elements,
                  f"{model_name}: must keep AE2's original element count")
            for element in elements:
                for face in element.get("faces", {}).values():
                    check("tintindex" not in face,
                          f"{model_name}: derived textures are pre-tinted; tintindex would tint twice")
                    if lit:
                        check(face.get("neoforge_data") == {"block_light": 15, "sky_light": 15},
                              f"{model_name}: lit indicators must keep AE2's full-bright lighting")
        expected_terminal_pngs = {
            "assets/simcreative/textures/part/authority_terminal_bright.png",
            "assets/simcreative/textures/part/authority_terminal_medium.png",
            "assets/simcreative/textures/part/authority_terminal_dark.png",
            "assets/simcreative/textures/part/authority_terminal_monitor_sides.png",
            "assets/simcreative/textures/part/authority_terminal_monitor_back.png",
            "assets/simcreative/textures/part/authority_terminal_monitor_front.png",
            "assets/simcreative/textures/part/authority_terminal_monitor_sides_status.png",
            "assets/simcreative/textures/part/authority_terminal_status_off.png",
            "assets/simcreative/textures/part/authority_terminal_status_on.png",
            "assets/simcreative/textures/part/authority_terminal_status_has_channel.png",
        }
        actual_terminal_pngs = {
            n for n in names
            if n.startswith("assets/simcreative/textures/part/") and n.endswith(".png")
        }
        check(actual_terminal_pngs == expected_terminal_pngs,
              f"unexpected AE2 terminal mask texture set: {sorted(actual_terminal_pngs)}")
        terminal_part_src = (JAVA / "dev" / "simcreative" / "AuthorityTerminalPart.java").read_text(encoding="utf-8")
        for snippet in (
                "public class AuthorityTerminalPart extends ItemTerminalPart",
                "public AuthorityTerminalPart(IPartItem<?> item)",
                "InteractionUtil.canWrenchRotate(player.getInventory().getSelected())",
                "return super.onUseWithoutItem(player, pos);",
                "if (isActive()) {",
                "AuthorityService.openCreative(sp);",
                '"message.simcreative.terminal_offline"',
        ):
            check(snippet in terminal_part_src,
                  f"AuthorityTerminalPart no longer extends/wraps AE2's original terminal part as expected: missing {snippet!r}")
        compact_terminal_src = " ".join(terminal_part_src.split())
        for snippet in (
                "part/authority_terminal_base",
                "part/authority_terminal_off",
                "part/authority_terminal_on",
                "part/authority_terminal_status_off",
                "part/authority_terminal_status_on",
                "part/authority_terminal_status_has_channel",
                "new PartModel( AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_OFF, AUTHORITY_STATUS_OFF)",
                "new PartModel( AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_ON, AUTHORITY_STATUS_ON)",
                "new PartModel( AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_ON, AUTHORITY_STATUS_HAS_CHANNEL)",
                "public static List<ResourceLocation> getModelIds()",
                "return List.of(AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_OFF, AUTHORITY_MODEL_ON, AUTHORITY_STATUS_OFF, AUTHORITY_STATUS_ON, AUTHORITY_STATUS_HAS_CHANNEL);",
                "public IPartModel getStaticModels() { return this.selectModel(AUTHORITY_MODELS_OFF, AUTHORITY_MODELS_ON, AUTHORITY_MODELS_HAS_CHANNEL); }",
        ):
            check(snippet in compact_terminal_src,
                  f"AuthorityTerminalPart is missing the grey/green AE2-derived part-model wiring: {snippet!r}")
        for forbidden in ("onUseItemOn", "MEStorageMenu", "MenuOpener", "VoxelShape"):
            check(forbidden not in terminal_part_src,
                  f"AuthorityTerminalPart must reuse AE2's original part behavior, found custom override {forbidden!r}")
        registry_src = (JAVA / "dev" / "simcreative" / "ModRegistry.java").read_text(encoding="utf-8")
        check("new PartItem<>(new Item.Properties(), AuthorityTerminalPart.class, AuthorityTerminalPart::new)" in registry_src,
              "authority_terminal must be registered as an AE2 PartItem for AuthorityTerminalPart")
        check("TERMINAL_BLOCK" not in registry_src and "TERMINAL_BE" not in registry_src,
              "authority_terminal must not be registered as a standalone block or block entity")
        check("event.register(ClientEvents::terminalItemColor, ModRegistry.TERMINAL_ITEM.get())" in client_src,
              "ClientEvents must give the custom part item the green terminal tint")
        for snippet in ("case 1 -> 0xFF479E4E;", "case 2 -> 0xFF5DCD66;",
                        "case 3 -> 0xFFA3E3A8;", "case 4 -> 0xFF80D887;"):
            check(snippet in client_src,
                  f"ClientEvents terminal item color must be the opaque green AE2 tint-index palette: missing {snippet!r}")
        check("StaticItemColor" not in client_src and "AEColor" not in client_src,
              "ClientEvents must keep using its explicit green tint table")
        check("registerBlockColors" not in client_src and "TERMINAL_BLOCK" not in client_src,
              "ClientEvents still registers colors for the removed terminal block")
        jade_source = (JAVA / "dev" / "simcreative" / "JadeCompat.java").read_text(encoding="utf-8")
        check("AuthorityTerminal" not in jade_source,
              "JadeCompat must not add a custom terminal provider; AE2's part Jade integration handles it")
        stale_terminal = [
            n for n in names
            if n in {
                "assets/simcreative/blockstates/authority_terminal.json",
                "assets/simcreative/models/block/authority_terminal.json",
                "data/simcreative/loot_table/blocks/authority_terminal.json",
                "dev/simcreative/AuthorityTerminalBlock.class",
                "dev/simcreative/AuthorityTerminalBlockEntity.class",
            }
            or n.startswith("assets/simcreative/textures/block/authority_terminal")
        ]
        check(not stale_terminal, f"stale standalone terminal assets/classes must not be packaged: {stale_terminal}")
        check("dev/simcreative/AuthorityTerminalPart.class" in names,
              "authority_terminal part class is missing from the jar")
        check("dev/simcreative/JadeCompat.class" in names,
              "optional Jade integration class is missing from the jar")
        print(f"models: {len(asset_models)} resolved with textures")

        # Every registered item should have a name in both language files and a model.
        registry = (JAVA / "dev" / "simcreative" / "ModRegistry.java").read_text(encoding="utf-8")
        item_ids = {i for i in re.findall(r'ITEMS\.register\(\s*"([a-z0-9_]+)"', registry)
                    if not i.endswith("_")}
        for tier in range(1, 6):
            item_ids.add(f"general_disk_{tier}")
        item_ids.update(re.findall(r'module\(\s*"([a-z0-9_]+)"', registry))
        check(item_ids == {
            "ability_unit", "authority_drive", "authority_port", "authority_terminal",
            "binding_card", "creative_unit", "general_disk_1", "general_disk_2",
            "general_disk_3", "general_disk_4", "general_disk_5", "module_flight", "module_invulnerable",
            "module_satiety", "module_instant_mine", "module_armament",
            "module_purity", "module_revival", "module_insight", "module_voidstep",
        }, f"expected the 20 item ids, derived {sorted(item_ids)}")
        disk_data_src = (JAVA / "dev" / "simcreative" / "DiskData.java").read_text(encoding="utf-8")
        check("GENERAL_CAPACITY = {2, 4, 8, 16, 32}" in disk_data_src,
              "General Creation Units must use the five-tier capacities 2/4/8/16/32")
        for snippet in ("record BoundPlayer", '"bound_players"', "boundPlayers(ItemStack stack)",
                        "addBinding(ItemStack stack, String name, UUID uuid)", "boundUuids(",
                        '"bound_uuid"', '"bound_name"'):
            check(snippet in disk_data_src,
                  f"DiskData must support legacy-compatible multi-player binding: missing {snippet!r}")
        for snippet in ("removeLearned(ItemStack stack, String id)",
                        "setLearningProgress(ItemStack stack, String id, int progress)"):
            check(snippet in disk_data_src,
                  f"DiskData is missing activation-reset storage support: {snippet!r}")
        ability_ids = re.findall(r'"([a-z_]+)"', disk_data_src.split("ABILITY_IDS = List.of(", 1)[1].split(");", 1)[0])
        check(ability_ids == ["flight", "invulnerable", "satiety", "instant_mine",
                              "armament", "purity", "revival", "insight", "voidstep"],
              f"unexpected authority ability ids: {ability_ids}")
        for ability in ability_ids:
            card = "module_" + ability
            check(card in item_ids, f"ability {ability!r} has no Authority Card item {card!r}")
            png = f"assets/simcreative/textures/item/{card}.png"
            check(png in names, f"missing animated Authority Card texture: {png}")
            data = archive.read(png)
            width = int.from_bytes(data[16:20], "big")
            height = int.from_bytes(data[20:24], "big")
            check((width, height) == (16, 256),
                  f"{card}: expected a 16-frame 16x256 breathing-light strip, got {width}x{height}")
            check(parsed.get(png + ".mcmeta") == {"animation": {"frametime": 4, "interpolate": True}},
                  f"{card}: expected 16-frame interpolated breathing-light metadata at four ticks per frame")
            image = Image.open(io.BytesIO(data)).convert("RGBA")
            for frame in range(16):
                top = frame * 16
                bottom_edge = image.getpixel((8, top + 12))
                bottom_outside = image.getpixel((8, top + 13))
                right_edge = image.getpixel((12, top + 8))
                right_outside = image.getpixel((13, top + 8))
                check(sum(bottom_edge[:3]) - sum(bottom_outside[:3]) >= 60
                      and sum(right_edge[:3]) - sum(right_outside[:3]) >= 60,
                      f"{card}: frame {frame} is missing a visible lower/right card border")
            if ability == "purity":
                # Peak frame: the lit glyph is much brighter than its halo. Its
                # bounding box must be centred on the 6x6 lamp window (axes 5..10).
                peak = image.crop((0, 7 * 16, 16, 8 * 16))
                glyph = [(x, y) for y in range(5, 11) for x in range(5, 11)
                         if sum(peak.getpixel((x, y))[:3]) >= 600]
                check(glyph, "module_purity: centred glyph was not found in the lamp window")
                min_x = min(p[0] for p in glyph)
                max_x = max(p[0] for p in glyph)
                min_y = min(p[1] for p in glyph)
                max_y = max(p[1] for p in glyph)
                check(min_x + max_x == 15 and min_y + max_y == 15,
                      f"module_purity: glyph bounding box x={min_x}..{max_x}, y={min_y}..{max_y} is off-centre")
        check(all(f"MODULE_{ability.upper()}" in registry for ability in ability_ids),
              "every authority ability needs a registered Authority Card")
        for class_name in ("GameplayConfig", "UnitTierConfig"):
            check(f"dev/simcreative/{class_name}.class" in names,
                  f"gameplay/unit-tier config class missing from jar: {class_name}")
        check("dev/simcreative/PityData.class" in names
              and (JAVA / "dev" / "simcreative" / "PityData.java").exists(),
              "PityData must persist the first-layer activation trigger counters")
        check("dev/simcreative/CategoryConfig.class" not in names,
              "legacy category matcher should have been removed from the jar")
        check(not (JAVA / "dev" / "simcreative" / "CategoryConfig.java").exists(),
              "legacy CategoryConfig.java should have been removed")
        service_src = (JAVA / "dev" / "simcreative" / "AuthorityService.java").read_text(encoding="utf-8")
        check("CategoryConfig" not in service_src and "classifyById" not in service_src,
              "AuthorityService still uses the removed category matcher")
        check("CreativeModeTabRegistry.getSortedCreativeModeTabs()" in service_src,
              "AuthorityService must group items by real creative-mode tabs")
        check("tab.getDisplayItems()" in service_src and "tab.getIconItem()" in service_src,
              "AuthorityService must use the original creative tab contents and icon")
        check("permissions.items().contains(itemId)" in service_src,
              "takeCreativeItem must be validated per recorded item ID")
        check("DiskData.learned(unit)" in service_src
              and "instanceof ModItems.CreativeUnitItem" in service_src
              and "permissions.allItems()" in service_src,
              "AuthorityService must include learned locked items and the all-items Creative Unit")
        screen_src = (JAVA / "dev" / "simcreative" / "SimCreativeScreen.java").read_text(encoding="utf-8")
        check("Component display, String icon" in screen_src
              and "Component.Serializer.fromJson" in screen_src,
              "SimCreativeScreen must render the localized original tab display name")
        for snippet in ("snapshot.lockedItems()", "LOCKED_CELL_COLOR",
                        "tooltip.simcreative.needs_activation"):
            check(snippet in screen_src,
                  f"SimCreativeScreen must show learned items greyed with an activation tooltip: missing {snippet!r}")
        port_be_src = (JAVA / "dev" / "simcreative" / "AuthorityPortBlockEntity.java").read_text(encoding="utf-8")
        check("DiskData.learningProgress(unit, inputId)" in port_be_src
              and "DiskData.learned(unit)" in port_be_src
              and "GameplayConfig.learningRequired()" in port_be_src
              and "GameplayConfig.activationSuccessChance()" in port_be_src
              and "GameplayConfig.activationResetChance()" in port_be_src
              and "GameplayConfig.abilityCardSuccessChance()" in port_be_src
              and "DiskData.removeLearned(unit, inputId)" in port_be_src
              and "DiskData.setLearningProgress(unit, inputId, 0)" in port_be_src
              and "if (entries.contains(itemId)) continue;" in port_be_src
              and "PityData pity = PityData.get(sl);" in port_be_src
              and "GameplayConfig.activationTriggerChance(previousAttempts)" in port_be_src
              and "pity.setAttempts(inputId, 0);" in port_be_src
              and "pity.setAttempts(inputId, nextAttempts);" in port_be_src
              and "LEARNING_REQUIRED = 32" not in port_be_src
              and "ABILITY_CARD_SUCCESS_CHANCE" not in port_be_src
              and "attempt >= 150" not in port_be_src,
              "AuthorityPortBlockEntity must use GameplayConfig for learning and both activation probability "
              "layers, with resettable per-item trigger counters in PityData")
        trigger_check_start = port_be_src.index("PityData pity = PityData.get(sl);")
        trigger_check_end = port_be_src.index("double roll = sl.random.nextDouble();", trigger_check_start)
        trigger_check_src = port_be_src[trigger_check_start:trigger_check_end]
        check("sl.random.nextDouble() >= triggerChance" in trigger_check_src
              and "int nextAttempts = previousAttempts + 1;" in trigger_check_src
              and "pity.setAttempts(inputId, nextAttempts);" in trigger_check_src
              and "message.simcreative.activation_not_triggered" in trigger_check_src
              and "pity.setAttempts(inputId, 0);" in trigger_check_src,
              "pending attempts must first roll the progressive trigger chance, retain pending on a miss, "
              "and reset the trigger counter before the final activation roll")
        ability_roll_start = port_be_src.index(
            "if (abilityCard) {", port_be_src.index("ItemStack unit = items.get(target);"))
        ability_roll_end = port_be_src.index("} else if (DiskData.learned(unit)", ability_roll_start)
        ability_roll_src = port_be_src[ability_roll_start:ability_roll_end]
        check("sl.random.nextFloat() < GameplayConfig.abilityCardSuccessChance()" in ability_roll_src
              and "rollInsertion" not in ability_roll_src
              and "PityData" not in ability_roll_src,
              "ability cards must roll GameplayConfig's flat chance without learning or PityData")
        tick_start = port_be_src.index("public void serverTick() {")
        tick_end = port_be_src.index("private ProcessResult processOne(", tick_start)
        tick_src = port_be_src[tick_start:tick_end]
        check("awaitingActivationInput" not in port_be_src
              and "AwaitingActivationInput" not in port_be_src
              and "public static final int TICKS_PER_SECOND = 20;" in port_be_src
              and "public static final int LEARNING_COMPLETE_PAUSE_TICKS = TICKS_PER_SECOND / 2;"
              in port_be_src
              and "ACTIVATION_ITEMS_PER_SECOND = 20;" in port_be_src
              and "private int activationPauseTicks = 0;" in port_be_src
              and "activationPauseTicks = LEARNING_COMPLETE_PAUSE_TICKS;" in port_be_src
              and "if (activationPauseTicks > 0) {" in tick_src
              and "activationPauseTicks--;" in tick_src
              and "super.setChanged();" in tick_src
              and "ProcessResult result = processOne(sl);" in tick_src
              and "if (result == ProcessResult.ACTIVATION) break;" in tick_src
              and "if (activationPauseTicks > 0) break;" in tick_src
              and 'tag.putInt("ActivationPauseTicks", activationPauseTicks);' in port_be_src
              and 'tag.getInt("ActivationPauseTicks")' in port_be_src
              and 'notifyNearby(sl, "message.simcreative.learned", itemLabel(inputId), required, required);'
              in port_be_src,
              "AuthorityPortBlockEntity must pause for 10 ticks after learning, persist the pause, resume "
              "automatically without editing an input slot, and allow at most one activation attempt per tick")
        gameplay_src = (JAVA / "dev" / "simcreative" / "GameplayConfig.java").read_text(encoding="utf-8")
        for snippet in (
                "public int learning_required = 32",
                "public double activation_trigger_start_percent = 0.01",
                "public double activation_trigger_step_percent = 0.02",
                "public double activation_trigger_max_percent = 5.0",
                "public double activation_success_percent = 30.0",
                "public double activation_reset_percent = 70.0",
                "public double ability_card_success_percent = 50.0",
                "public int binding_cost_experience_levels = 30",
                'cost.type = "ae"', "cost.amount = 100.0",
                'resolve("simulated_creative").resolve("gameplay.json")',
                'c.type.equals("ae")', 'c.type.equals("xp_levels")', 'c.type.equals("me_item")',
                "v.activation_success_percent + v.activation_reset_percent > 100.0",
                "public static double activationTriggerChance(int previousUntriggeredAttempts)",
                "values.activation_trigger_step_percent * Math.max(0, previousUntriggeredAttempts)",
        ):
            check(snippet in gameplay_src,
                f"GameplayConfig does not expose the required configurable activation value: {snippet!r}")
        pity_src = (JAVA / "dev" / "simcreative" / "PityData.java").read_text(encoding="utf-8")
        for snippet in (
                "class PityData extends SavedData",
                "SCHEMA = 3",
                'DATA_NAME = "simcreative_pity"',
                "computeIfAbsent(new SavedData.Factory<>(PityData::new, PityData::load), DATA_NAME)",
                'tag.putInt("schema", SCHEMA)',
                "if (tag.getInt(\"schema\") != SCHEMA) return data;",
                "setDirty();",
        ):
            check(snippet in pity_src,
                  f"PityData is missing persistent first-layer activation state: {snippet!r}")
        for snippet in (
                "networkBindings()", "authorizedGrids(ServerPlayer player)",
                "private static boolean chargeWithdrawal(ServerPlayer player, int units)",
                "private static boolean canPayFromGrid(",
                "energy.extractAEPower(need, Actionable.SIMULATE, PowerMultiplier.ONE)",
                "energy.extractAEPower(need, Actionable.MODULATE, PowerMultiplier.ONE)",
                "storage.getInventory().extract(AEItemKey.of(item), need, Actionable.SIMULATE, source)",
                "funded.getStorageService().getInventory().extract(AEItemKey.of(item),",
                "player.experienceLevel < levels",
                "player.giveExperienceLevels(-levels)",
                "if (!chargeWithdrawal(player, amount)) return;",
                "message.simcreative.cost_not_enough",
                "addBinding(card, name, player.getUUID())",
                "player.experienceLevel < cost",
                "player.giveExperienceLevels(-cost)",
                "message.simcreative.bound",
        ):
            check(snippet in service_src,
                  f"AuthorityService is missing shared binding, XP cost or withdrawal charging: {snippet!r}")
        ability_engine_src = (JAVA / "dev" / "simcreative" / "AbilityEngine.java").read_text(encoding="utf-8")
        for snippet in (
                "REVIVAL_COOLDOWN_TICKS = 6_000L",
                "player.gameMode.destroyBlock(event.getPos())",
                "DataComponents.CHARGED_PROJECTILES",
                "Enchantments.INFINITY",
                "MobEffectCategory.HARMFUL",
                "player.setAirSupply(player.getMaxAirSupply())",
                "event.setCanceled(true)",
                "onLeftClickBlock",
                "onArrowLoose",
                "onUseItemStop",
                "onEntityJoin",
        ):
            check(snippet in ability_engine_src,
                  f"AbilityEngine is missing the 0.8.0 authority implementation: {snippet!r}")
        events_src = (JAVA / "dev" / "simcreative" / "ModEvents.java").read_text(encoding="utf-8")
        for snippet in ("PlayerInteractEvent.LeftClickBlock", "ArrowLooseEvent",
                        "LivingEntityUseItemEvent.Stop", "EntityJoinLevelEvent"):
            check(snippet in events_src, f"ModEvents does not register the 0.8.0 event: {snippet!r}")
        drive_be_src = (JAVA / "dev" / "simcreative" / "AuthorityDriveBlockEntity.java").read_text(encoding="utf-8")
        check("instanceof ModItems.CreativeUnitItem" in drive_be_src,
              "Authority Drive must accept the Creative Unit in its unit slots")
        for snippet in (
                "implements Container, MenuProvider, IChestOrDrive",
                "public IGridNode getActionableNode()",
                "public CellState getCellStatus(int slot)",
                "public boolean isPowered()",
                "public Item getCellItem(int slot)",
                "clientSideCellStates = new CellState[UNIT_SLOTS]",
                "private final Item[] clientSideCellItems = new Item[UNIT_SLOTS]",
                "protected void writeToStream(RegistryFriendlyByteBuf buf)",
                "protected boolean readFromStream(RegistryFriendlyByteBuf buf)",
                "buf.writeInt(packed)",
                "int packed = buf.readInt()",
                "clientSideCellItems[i] = item;",
                "clientSideCellItems[slot]",
                "markForUpdate();",
                "onMainNodeStateChanged(IGridNodeListener.State reason)",
        ):
            check(snippet in drive_be_src,
                  f"AuthorityDriveBlockEntity must feed AE2's CellLedRenderer: missing {snippet!r}")
        for forbidden in ("getUpdatePacket", "getUpdateTag", "sendBlockUpdated("):
            check(forbidden not in drive_be_src,
                  f"AuthorityDriveBlockEntity must use AE2's streamed visual update packet, not {forbidden}")
        renderer_src = (JAVA / "dev" / "simcreative" / "AuthorityDriveRenderer.java").read_text(encoding="utf-8")
        for snippet in (
                "implements BlockEntityRenderer<AuthorityDriveBlockEntity>",
                "CellLedRenderer.RENDER_LAYER",
                "DriveBakedModel.getSlotOrigin(row, column, origin)",
                "CellLedRenderer.renderLed(drive, slot, consumer, pose, partialTick)",
                "BlockOrientation.get(",
                "AuthorityDriveBlock.FACING",
        ):
            check(snippet in renderer_src,
                  f"AuthorityDriveRenderer must mirror AE2's DriveLedBlockEntityRenderer: missing {snippet!r}")
        check("registerBlockEntityRenderer(ModRegistry.DRIVE_BE.get(), AuthorityDriveRenderer::new)" in client_src,
              "ClientEvents must register the drive's AE2 cell LED renderer")
        print("creative tabs: original tab contents, icons and localized names; per-item permissions validated")
        lang_en = parsed["assets/simcreative/lang/en_us.json"]
        lang_zh = parsed["assets/simcreative/lang/zh_cn.json"]
        check(lang_en.keys() == lang_zh.keys(), "en_us and zh_cn keys differ")
        for lang, label in ((lang_en, "en_us"), (lang_zh, "zh_cn")):
            for item_id in sorted(item_ids):
                name_key = "item.simcreative." + item_id
                block_key = "block.simcreative." + item_id
                check((name_key in lang or block_key in lang) and lang.get(name_key, lang.get(block_key)),
                      f"{label}: missing item/block name for {item_id}")
                model_name = f"assets/simcreative/models/item/{item_id}.json"
                check(model_name in names, f"missing item model {model_name}")
        print(f"registry items: {len(item_ids)} have names and models")

        # Every explicit simcreative localization key literal in source must exist.
        used_keys = set()
        key_pattern = re.compile(
            r'"((?:itemGroup|menu|gui|message|commands|ability|block|item|tooltip)\.simcreative(?:\.[a-z0-9_]+)*)"')
        for java_file in JAVA.rglob("*.java"):
            used_keys.update(key_pattern.findall(java_file.read_text(encoding="utf-8")))
        missing_keys = sorted(k for k in used_keys if k not in lang_en)
        check(not missing_keys, f"source keys missing from language files: {missing_keys}")
        for ability in ability_ids:
            key = "ability.simcreative." + ability
            check(key in lang_en and key in lang_zh, f"missing ability name: {key}")
        mod_items_src = (JAVA / "dev" / "simcreative" / "ModItems.java").read_text(encoding="utf-8")
        for ability in ability_ids:
            desc_key = "tooltip.simcreative.authority_card.desc." + ability
            check(desc_key in lang_en and desc_key in lang_zh,
                  f"missing Authority Card description localization: {desc_key}")
        card_usage_key = "tooltip.simcreative.authority_card.usage"
        check(card_usage_key in lang_en and card_usage_key in lang_zh,
              "missing Authority Card usage localization")
        module_start = mod_items_src.index("public static class ModuleItem")
        module_src = mod_items_src[module_start:mod_items_src.index("public static class BindingCardItem")]
        check("appendHoverText" in module_src
              and '"tooltip.simcreative.authority_card.desc." + ability' in module_src
              and "tooltip.simcreative.authority_card.usage" in module_src,
              "Authority Cards must show their effect and usage in the item tooltip")
        check("tooltip.simcreative.authority_card.desc." in mod_items_src.split("private static void addDiskTooltip", 1)[1].split("private static Component abilityName", 1)[0],
              "Creation Authority Units must show the stored ability's description")
        binding_start = mod_items_src.index("public static class BindingCardItem")
        binding_src = mod_items_src[binding_start:]
        check("appendHoverText" in binding_src and "DiskData.boundPlayers(stack)" in binding_src
              and "tooltip.simcreative.binding_card.bound_header" in binding_src
              and "tooltip.simcreative.binding_card.cost" in binding_src
              and "tooltip.simcreative.binding_card.more" in binding_src
              and "GameplayConfig.bindingCostLevels()" in binding_src,
              "binding card tooltip must list every bound player and show the configured XP-level cost")
        general_start = mod_items_src.index("public static class GeneralDiskItem")
        general_src = mod_items_src[general_start:mod_items_src.index("public static class AbilityUnitItem")]
        for snippet in ("getTooltipImage(ItemStack stack)", "AEItemKey.of(item)",
                        "new GenericStack(", "StorageCellTooltipComponent",
                        "AEConfig.instance().getTooltipMaxCellContentShown()",
                        "hasMore, false)"):
            check(snippet in general_src,
                  f"general creation unit must use AE2's storage-cell icon tooltip: missing {snippet!r}")
        check("int pending = DiskData.learned(stack).size();" in mod_items_src
              and "if (pending > 0) return;" in mod_items_src
              and "public static class CreativeUnitItem" in mod_items_src
              and "tooltip.simcreative.creative_unit.desc" in mod_items_src,
              "general unit hover text should leave sample listing to AE2's tooltip component and the Creative Unit needs its description")
        creative_model = parsed["assets/simcreative/models/item/creative_unit.json"]
        check(creative_model.get("parent") == "minecraft:item/generated"
              and creative_model.get("textures") == {"layer0": "simcreative:item/creative_unit"},
              "creative_unit must use its generated breathing strip, derived from AE2's original creative storage cell")
        check('StorageCellModels.registerModel(ModRegistry.CREATIVE_UNIT.get(),' in client_src
              and '"block/drive/cells/creative_cell"' in client_src,
              "creative_unit must reuse AE2's original in-drive creative cell model")
        check('creative_storage_cell.png' in (ROOT / "tools" / "generate_textures.py").read_text(encoding="utf-8"),
              "texture preview must show AE2's original creative storage cell")
        for binding_key in ("tooltip.simcreative.binding_card.bound_header",
                            "tooltip.simcreative.binding_card.unbound",
                            "tooltip.simcreative.binding_card.cost",
                            "tooltip.simcreative.binding_card.more"):
            check(binding_key in lang_en and binding_key in lang_zh,
                  f"missing binding card tooltip localization: {binding_key}")
        for message_key in (
                "message.simcreative.bound", "message.simcreative.already_bound",
                "message.simcreative.bind_need_levels", "message.simcreative.learn_progress",
                "message.simcreative.learned", "message.simcreative.activate_success",
                "message.simcreative.activate_reset", "message.simcreative.activate_failed",
                "message.simcreative.activation_not_triggered",
                "message.simcreative.ability_success", "message.simcreative.ability_failed",
                "message.simcreative.cost_not_enough", "cost.simcreative.xp_levels",
                "commands.simcreative.stats"):
            check(message_key in lang_en and message_key in lang_zh,
                  f"missing 0.9.0 feedback/config localization: {message_key}")
        for disk_tier in range(1, 6):
            item_key = f"item.simcreative.general_disk_{disk_tier}"
            check("创造资源单元" in lang_zh[item_key] and "Creative Resource Unit" in lang_en[item_key],
                  f"{item_key}: must use the new Creative Resource Unit name")
        check(lang_zh["item.simcreative.creative_unit"] == "通用创造单元"
              and lang_en["item.simcreative.creative_unit"] == "General Creative Unit",
              "creative_unit must use the new 通用创造单元 / General Creative Unit name")
        check("%s" in lang_zh["tooltip.simcreative.binding_card.unbound"]
              and "%s" in lang_en["tooltip.simcreative.binding_card.unbound"],
              "unbound binding card tooltip must display the configured XP-level cost")
        for ability in ability_ids:
            key = "tooltip.simcreative.authority_card.desc." + ability
            check(len(lang_zh[key]) <= 30 and len(lang_en[key]) <= 100,
                  f"{key}: 0.9.0 card description should stay concise")
        for new_key in ("tooltip.simcreative.needs_activation",
                        "tooltip.simcreative.creative_unit.desc",
                        "tooltip.simcreative.disk.pending"):
            check(new_key in lang_en and new_key in lang_zh,
                  f"missing new activation/creative-unit localization: {new_key}")
        print(f"language: {len(lang_en)} keys per locale, {len(used_keys)} source literals matched")

        expected_stats = {
            "learned", "activation_success", "activation_reset", "activation_failed",
            "ability_written", "ability_failed", "items_taken", "bindings",
        }
        mod_stats_src = (JAVA / "dev" / "simcreative" / "ModStats.java").read_text(encoding="utf-8")
        for stat_name in expected_stats:
            check(f'stat("{stat_name}")' in mod_stats_src,
                  f"custom player statistic is not registered: {stat_name}")
            for loc, lang in (("zh_cn", lang_zh), ("en_us", lang_en)):
                check(f"stat.simcreative.{stat_name}" in lang,
                      f"missing {loc} statistics-screen translation: stat.simcreative.{stat_name}")
        check("Stats.CUSTOM.get(stat.get())" in mod_stats_src
              and "player.awardStat(" in mod_stats_src,
              "custom statistics must be awarded through vanilla Stats.CUSTOM")
        check("ModStats.register(modBus)" in registry_src,
              "custom statistics DeferredRegister is not attached to the mod event bus")
        port_src = (JAVA / "dev" / "simcreative" / "AuthorityPortBlockEntity.java").read_text(encoding="utf-8")
        for stat_holder in ("LEARNED", "ACTIVATION_SUCCESS", "ACTIVATION_RESET", "ACTIVATION_FAILED",
                            "ABILITY_WRITTEN", "ABILITY_FAILED"):
            check(f"ModStats.{stat_holder}" in port_src,
                  f"authority port does not award statistics: {stat_holder}")
        service_src = (JAVA / "dev" / "simcreative" / "AuthorityService.java").read_text(encoding="utf-8")
        check("ModStats.ITEMS_TAKEN" in service_src and "ModStats.BINDINGS" in service_src,
              "item withdrawal and binding must award their player statistics")
        print(f"statistics: {len(expected_stats)} custom player statistics registered and awarded")

        expected_advancements = {
            "root", "binding_contract", "knowledge_index", "resource_tier_v",
            "seven_authorities", "seal_authority", "full_creative", "master_creator",
        }
        quest_witnesses = {
            "quest/activation_success", "quest/ability_written",
            "quest/terminal_take", "quest/general_creative_crafted",
        }
        advancement_dir = "data/simcreative/advancement/"
        actual_advancements = {
            n[len(advancement_dir):-len(".json")] for n in parsed
            if n.startswith(advancement_dir) and n.endswith(".json")
        }
        check(actual_advancements == expected_advancements | quest_witnesses,
              f"unexpected advancement set: {sorted(actual_advancements)}")
        for name in sorted(expected_advancements):
            advancement = parsed[advancement_dir + name + ".json"]
            display = advancement.get("display", {})
            icon = display.get("icon", {}).get("id")
            check(icon in {f"simcreative:{item_id}" for item_id in item_ids},
                  f"{name}: advancement icon {icon!r} is not a registered item")
            for field in ("title", "description"):
                key = display.get(field, {}).get("translate")
                check(key in lang_en and key in lang_zh,
                      f"{name}: advancement {field} translation missing: {key!r}")
            parent = advancement.get("parent")
            if parent:
                check(parent.startswith("simcreative:"), f"{name}: unexpected advancement parent {parent!r}")
                parent_name = parent.split(":", 1)[1]
                check(parent_name in expected_advancements, f"{name}: unknown parent advancement {parent!r}")
            criteria = advancement.get("criteria", {})
            flattened = {criterion for group in advancement.get("requirements", []) for criterion in group}
            check(criteria and flattened == set(criteria),
                  f"{name}: advancement requirements must cover every criterion")
            for criterion in criteria.values():
                check(criterion.get("trigger") == "minecraft:inventory_changed",
                      f"{name}: advancement should be based on an item acquisition trigger")
            check(advancement.get("sends_telemetry_event") is True,
                  f"{name}: advancement must declare sends_telemetry_event")
        check(parsed[advancement_dir + "root.json"]["display"].get("background", "").startswith("minecraft:"),
              "root advancement must declare a vanilla background")
        check(len(parsed[advancement_dir + "master_creator.json"]["criteria"]) == len(item_ids),
              "master_creator must require every registered item")
        print(f"advancements: {len(expected_advancements)} item-acquisition achievements validated")
        quest_src = (JAVA / "dev" / "simcreative" / "QuestProgress.java").read_text(encoding="utf-8")
        check("PlayerEvent.ItemCraftedEvent" in (JAVA / "dev" / "simcreative" / "ModEvents.java").read_text(encoding="utf-8")
              and "ModRegistry.CREATIVE_UNIT" in quest_src,
              "general creative unit witness must listen to real item crafting")
        check("QuestProgress.activationSucceeded" in port_src
              and "QuestProgress.abilityWritten" in port_src
              and "QuestProgress.terminalItemTaken" in service_src,
              "success and withdrawal witnesses must be called by their real gameplay paths")
        for name in sorted(quest_witnesses):
            advancement = parsed[advancement_dir + name + ".json"]
            display = advancement.get("display", {})
            check(display.get("hidden") is True, f"{name}: quest witness must be hidden")
            check(display.get("icon", {}).get("id") in {f"simcreative:{i}" for i in item_ids},
                  f"{name}: quest witness icon is not a registered item")
            for field in ("title", "description"):
                key = display.get(field, {}).get("translate")
                check(key in lang_en and key in lang_zh, f"{name}: quest witness translation missing")
            check(advancement.get("parent") == "simcreative:root"
                  and advancement.get("criteria") == {"witness": {"trigger": "minecraft:impossible"}},
                  f"{name}: quest witness must be an impossible hidden child of root")
            check(advancement.get("sends_telemetry_event") is False,
                  f"{name}: quest witness should not send telemetry")
        print(f"quest witnesses: {len(quest_witnesses)} hidden gameplay-triggered advancements validated")

        # 0.2.0 removes every craft recipe. Items are now obtained in-world; the mod
        # must not ship a stale jar or datapack copy alongside the built mod.
        recipes = {n: v for n, v in parsed.items() if n.startswith("data/simcreative/recipe/")}
        check(not recipes, f"craft recipes should be removed, found {sorted(recipes)}")
        resource_recipes = [p for p in RES.rglob("*") if p.is_file() and "recipe" in p.relative_to(RES).parts]
        check(not resource_recipes, f"stale recipe files remain in resources: {resource_recipes}")
        print("recipes: none shipped (crafting removed)")

        tag_files = {n: v for n, v in parsed.items() if n.startswith("data/minecraft/tags/block/")}
        check(len(tag_files) == 2, f"expected 2 block tags, found {len(tag_files)}")
        for tag_name, tag in tag_files.items():
            values = tag.get("values", [])
            check(tag.get("replace") is False
                  and set(values) == {"simcreative:authority_port", "simcreative:authority_drive"},
                  f"{tag_name}: malformed block tag")
        for block_id in ("authority_port", "authority_drive"):
            loot = parsed[f"data/simcreative/loot_table/blocks/{block_id}.json"]
            check(loot.get("type") == "minecraft:block", "wrong loot table type")
            serialized_loot = json.dumps(loot)
            check("simcreative:" + block_id in serialized_loot, f"loot table has no {block_id} drop")
        print("tags and block loot table: valid")

        toml = archive.read("META-INF/neoforge.mods.toml").decode("utf-8")
        check('modId="simcreative"' in toml or "modId = 'simcreative'" in toml, "modId missing in TOML")
        check('logoFile="simcreative_logo.png"' in toml, "logoFile missing in TOML")
        check("simcreative_logo.png" in names, "logoFile target missing from jar")
        check(re.search(r'\[\[dependencies\.simcreative\]\]\s*\nmodId="jade"\s*\ntype="optional"', toml) is not None,
              "optional Jade dependency declaration missing in TOML")
        check(re.search(r'\[\[dependencies\.simcreative\]\]\s*\nmodId="avaritia"\s*\ntype="required"', toml) is not None,
              "required Re-Avaritia dependency declaration missing in TOML")
        check('version="0.10.15"' in toml, "TOML version was not bumped to 0.10.15")

        # The drive's binding-card slot is displayed by AE2's own upgrade-slot
        # panel, exactly like the upgrade slots on AE2's IO Port. Do not
        # reintroduce a hand-positioned UPGRADE entry in our screen style.
        drive_screen_src = (JAVA / "dev" / "simcreative" / "AuthorityDriveScreen.java").read_text(encoding="utf-8")
        drive_style = parsed["assets/ae2/screens/simcreative_authority_drive.json"]
        check("new UpgradesPanel(" in drive_screen_src
              and "menu.getSlots(SlotSemantics.UPGRADE)" in drive_screen_src,
              "AuthorityDriveScreen must display its binding-card UPGRADE slot with AE2's UpgradesPanel")
        check("GuiText.CompatibleUpgrades.text()" in drive_screen_src
              and "GuiText.CompatibleUpgrade.text(" in drive_screen_src,
              "AuthorityDriveScreen must use AE2's original compatible-upgrade tooltip text")
        check("UPGRADE" not in drive_style.get("slots", {}),
              "simcreative_authority_drive.json must let AE2's UpgradesPanel position the binding-card slot")
        check("common/common.json" in drive_style.get("includes", []),
              "drive style must include AE2's common widgets/slot layout (upgrades panel anchor)")

        # Jade must mirror AE2's own "AE2 Network State" line, not a custom
        # green/red Online/Offline marker. Keep this as a source-level guard:
        # Jade is optional at runtime, so these classes are checked only for
        # compilation, never loaded when Jade is absent.
        jade_src = (JAVA / "dev" / "simcreative" / "JadeCompat.java").read_text(encoding="utf-8")
        for snippet in (
                "import appeng.integration.modules.igtooltip.GridNodeState;",
                "GridNodeState.fromNode(host.getActionableNode())",
                "data.putByte(TAG_STATE, (byte) state.ordinal())",
                "tooltip.add(state.textComponent().withStyle(ChatFormatting.GRAY))",
                "registration.registerBlockDataProvider(data, AuthorityDriveBlockEntity.class);",
                "registration.registerBlockComponent(component, AuthorityDriveBlock.class);",
        ):
            check(snippet in jade_src, f"JadeCompat no longer mirrors AE2's GridNodeState: missing {snippet!r}")
        for forbidden in ("AuthorityPortBlockEntity.class", "AuthorityPortBlock.class"):
            check(forbidden not in jade_src,
                  "JadeCompat must not re-register the Authority Port; AE2 already supplies its GridNodeState: "
                  f"{forbidden!r}")
        for forbidden in ("message.simcreative.online", "message.simcreative.offline",
                          "ChatFormatting.GREEN", "ChatFormatting.RED", 'putBoolean("online"'):
            check(forbidden not in jade_src, f"JadeCompat contains retired custom status marker {forbidden!r}")
        for lang, label in ((lang_en, "en_us"), (lang_zh, "zh_cn")):
            for retired in ("message.simcreative.online", "message.simcreative.offline"):
                check(retired not in lang, f"{label}: retired custom Jade status key still present: {retired}")
        print("Jade integration: port delegated to AE2's AEBaseBlockEntity provider; drive GridNodeState verified")

        # DeferredHolder.get() throws when called from the mod constructor before
        # registries are bound. 0.4.4-0.4.6 did that through registerDriveCellModels()
        # and crashed at startup; the model table must be filled from common setup.
        client_src = (JAVA / "dev" / "simcreative" / "ClientEvents.java").read_text(encoding="utf-8")
        check("modBus.addListener(ClientEvents::commonSetup)" in client_src,
              "ClientEvents.init must defer disk model registration to common setup")
        check("event.enqueueWork(() -> {" in client_src,
              "model registration is not queued from FMLCommonSetupEvent")
        check("registerDriveCellModels();" in client_src
              and "registerTerminalPartModels();" in client_src,
              "common setup must register both drive-cell and terminal part models")
        check("PartModelsInternal.getModels().addAll(AuthorityTerminalPart.getModelIds());" in client_src,
              "ClientEvents must add the cyan terminal screen models to AE2's part-model table")
        init_body = client_src[client_src.index("public static void init("):
                               client_src.index("private static void commonSetup(")] \
            if "private static void commonSetup(" in client_src else client_src
        check("generalDiskForTier" not in init_body and "registerDriveCellModels();" not in init_body,
              "ClientEvents.init still touches DeferredHolder-based models before common setup")
        print("startup ordering: drive-cell and terminal part models deferred to FMLCommonSetupEvent")

        # GuideME data-driven guide: open with G from any CMNHcore item.
        guide_meta_name = "assets/simcreative/guideme_guides/guide.json"
        check(guide_meta_name in parsed, "GuideME guide metadata is missing")
        guide_meta = parsed[guide_meta_name]
        check(guide_meta.get("default_language") == "zh_cn"
              and guide_meta.get("item_settings", {}).get("display_name", {}).get("text") == "CMNHcore 权能指南",
              "GuideME metadata must name CMNHcore 权能指南 and default to zh_cn")
        guide_dir = "assets/simcreative/guides/simcreative/guide/"
        guide_pages = ("index.md", "blocks.md", "mechanics.md", "cards.md")
        for old_page in ("quick_start.md", "items.md", "port.md", "terminal.md", "faq.md"):
            check((guide_dir + old_page) not in names,
                  f"old verbose GuideME page still present: {old_page}")
        for page in guide_pages:
            page_name = guide_dir + page
            check(page_name in names, f"GuideME page missing from jar: {page_name}")
            page_text = archive.read(page_name).decode("utf-8")
            check(page_text.startswith("---\n") and "\nnavigation:\n" in page_text
                  and "\n  title: " in page_text,
                  f"{page_name}: missing GuideME front matter navigation")
            if page != "index.md":
                check("\n  parent: index.md\n" in page_text,
                      f"{page_name}: subpage must be parented to index.md")
            for linked in re.findall(r"\]\(([a-z_]+\.md)\)", page_text):
                check((guide_dir + linked) in names, f"{page_name}: broken guide page link {linked}")
            for image_id in re.findall(r'<ItemImage id="([^"]+)"', page_text):
                check(image_id.startswith("simcreative:")
                      and image_id.split(":", 1)[1] in item_ids,
                      f"{page_name}: unknown ItemImage id {image_id!r}")
        multi_icon_rows = 0
        for page in guide_pages:
            page_text = archive.read(guide_dir + page).decode("utf-8")
            for line in page_text.splitlines():
                if "<ItemImage " in line:
                    check(line.count("<ItemImage ") >= 2,
                          f"{guide_dir}{page}: guide icons are stacked vertically: {line}")
                    multi_icon_rows += 1
        check(multi_icon_rows >= 8,
              "GuideME rewrite lost the compact multi-icon rows")
        index_page = archive.read(guide_dir + "index.md").decode("utf-8")
        index_front = index_page.split("---", 2)[1]
        check("item_ids:" in index_front, "GuideME index page has no item_ids")
        for item in sorted(item_ids):
            check(f"  - simcreative:{item}" in index_front,
                  f"GuideME index item_ids does not cover {item}")
        check(all(f"simcreative:{item}" in index_front for item in item_ids),
              "GuideME index must list every CMNHcore item")
        print(f"GuideME: metadata plus {len(guide_pages)} concise pages, "
              f"{multi_icon_rows} multi-icon rows, all {len(item_ids)} items indexed")

        # 0.10.3: the observatory trial feature was removed at the user's request.
        # It must not survive in the registry, network protocol, resources or docs.
        stale_entries = [n for n in names if "observatory" in n.lower()]
        check(not stale_entries,
              f"observatory entries must be removed from the jar: {stale_entries}")
        stale_sources = [p.name for p in JAVA.rglob("*.java")
                         if "observatory" in p.read_text(encoding="utf-8").lower()]
        check(not stale_sources,
              f"observatory source files/references must be removed: {stale_sources}")
        for name in ("ModRegistry.java", "ModNetwork.java", "AuthorityService.java",
                     "ClientEvents.java"):
            check("observatory" not in (JAVA / "dev" / "simcreative" / name).read_text(encoding="utf-8").lower(),
                  f"{name}: stale observatory reference")
        for label, lang in (("zh_cn", lang_zh), ("en_us", lang_en)):
            leftover_keys = [key for key in lang if "observatory" in key.lower()]
            check(not leftover_keys,
                  f"{label}: observatory language keys still present: {leftover_keys}")
        master_criteria = parsed[advancement_dir + "master_creator.json"]["criteria"]
        check(all("observatory" not in json.dumps(criterion).lower()
                  for criterion in master_criteria.values()),
              "master_creator still references authority_observatory")
        for entry_name in names:
            if entry_name.endswith((".json", ".toml", ".md")):
                entry_text = archive.read(entry_name).decode("utf-8", "ignore").lower()
                check("observatory" not in entry_text,
                      f"{entry_name}: stale observatory text remains in packaged resources")
        for doc_name in ("README.md", "GUIDE.md", "../../AGENTS.md"):
            doc_path = (ROOT / doc_name).resolve()
            doc_text = doc_path.read_text(encoding="utf-8")
            check("observatory" not in doc_text.lower()
                  and "权能观测终端" not in doc_text and "全能观测台" not in doc_text,
                  f"{doc_path.name}: stale observatory documentation")
        print("observatory trial feature: fully removed from items, network, resources and docs")
        print("TOML: metadata and logo present")

    print("PASS: jar contents are structurally consistent")


if __name__ == "__main__":
    main()

"""Static integrity checks for the standalone CMNHcore 0.19.10 jar (pure Python, zero external deps)."""
import hashlib
import io
import json
import re
import struct
import zipfile
import zlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src" / "main" / "resources"
JAVA = ROOT / "src" / "main" / "java"


def fail(message):
    print("FAIL:", message)
    raise SystemExit(1)


def check(condition, message):
    if not condition:
        fail(message)


def read_png_rgba(data):
    check(data[:8] == b"\x89PNG\r\n\x1a\n", "invalid PNG signature")
    pos = 8
    idat = bytearray()
    plte = None
    trns = None
    w = h = bd = ct = 0
    while pos < len(data):
        ln = struct.unpack(">I", data[pos:pos + 4])[0]
        tag = data[pos + 4:pos + 8]
        chunk = data[pos + 8:pos + 8 + ln]
        pos += 12 + ln
        if tag == b"IHDR":
            w, h, bd, ct, _cm, _fm, im = struct.unpack(">IIBBBBB", chunk)
            check(bd == 8 and im == 0, f"unsupported PNG format bd={bd} ct={ct} im={im}")
        elif tag == b"PLTE":
            plte = [tuple(chunk[i:i + 3]) for i in range(0, len(chunk), 3)]
        elif tag == b"tRNS":
            trns = chunk
        elif tag == b"IDAT":
            idat.extend(chunk)
        elif tag == b"IEND":
            break
    raw = zlib.decompress(bytes(idat))
    bpp = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ct]
    stride = w * bpp
    recon = bytearray(h * stride)
    idx = 0
    for y in range(h):
        ft = raw[idx]
        idx += 1
        ro = y * stride
        for x in range(stride):
            v = raw[idx]
            idx += 1
            a = recon[ro + x - bpp] if x >= bpp else 0
            b = recon[ro - stride + x] if y > 0 else 0
            c = recon[ro - stride + x - bpp] if (y > 0 and x >= bpp) else 0
            if ft == 0:
                rv = v
            elif ft == 1:
                rv = (v + a) & 255
            elif ft == 2:
                rv = (v + b) & 255
            elif ft == 3:
                rv = (v + ((a + b) >> 1)) & 255
            else:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                rv = (v + (a if (pa <= pb and pa <= pc) else (b if pb <= pc else c))) & 255
            recon[ro + x] = rv
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            o = y * stride + x * bpp
            if ct == 6:
                row.append((recon[o], recon[o + 1], recon[o + 2], recon[o + 3]))
            elif ct == 2:
                row.append((recon[o], recon[o + 1], recon[o + 2], 255))
            elif ct == 3:
                ci = recon[o]
                a = trns[ci] if (trns and ci < len(trns)) else 255
                row.append(plte[ci] + (a,))
            elif ct == 0:
                v = recon[o]
                row.append((v, v, v, 255))
            else:
                v = recon[o]
                row.append((v, v, v, recon[o + 1]))
        px.append(row)
    return w, h, px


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
        check(len(classes) >= 18, f"only {len(classes)} class files in jar")
        check("META-INF/neoforge.mods.toml" in names, "neoforge.mods.toml missing from jar")
        print(f"resources: {len(resource_files)} present, classes: {len(classes)}")

        # Strictly zero appeng.* references and zero retired authority_drive / authority_port block entries
        for java_file in JAVA.rglob("*.java"):
            src = java_file.read_text(encoding="utf-8")
            check("appeng." not in src, f"AE2 reference leaked in {java_file.name}")
            check("AuthorityDrive" not in src, f"retired AuthorityDrive leaked in {java_file.name}")
            check("AuthorityPortBlock" not in src, f"retired AuthorityPortBlock leaked in {java_file.name}")
        for cls_name in classes:
            raw = archive.read(cls_name)
            check(b"appeng/" not in raw, f"compiled AE2 reference leaked in {cls_name}")
        check(not any(n.startswith("assets/ae2/") for n in names), "retired assets/ae2/ files remain in jar")
        check(not any("authority_drive" in n for n in names), "retired authority_drive entries remain in jar")
        check(not any("authority_port" in n for n in names), "retired single-block authority_port entries remain in jar")
        check("dev/simcreative/AuthorityPortEngine.class" in names, "AuthorityPortEngine missing from jar")
        print("standalone check: zero appeng.* references, AuthorityPortEngine present, retired blocks absent")

        json_names = sorted(n for n in names if n.endswith(".json") or n.endswith(".mcmeta"))
        parsed = {}
        for name in json_names:
            try:
                parsed[name] = json.loads(archive.read(name).decode("utf-8"))
            except Exception as error:
                fail(f"{name}: {error}")
        print(f"JSON: {len(parsed)} files parsed")

        # Resolve all asset models & textures
        asset_models = [n for n in parsed if n.startswith("assets/simcreative/models/")]
        for model_name in asset_models:
            model = parsed[model_name]
            for value in model.get("textures", {}).values():
                if not isinstance(value, str) or value.startswith("#") or ":" not in value:
                    continue
                namespace, path = value.split(":", 1)
                check(namespace != "ae2", f"{model_name}: unexpected ae2 texture reference {value}")
                if namespace == "simcreative":
                    texture_name = f"assets/simcreative/textures/{path}.png"
                    check(texture_name in names, f"{model_name}: missing texture {texture_name}")
            parent = model.get("parent")
            if parent:
                check(not parent.startswith("ae2:"), f"{model_name}: unexpected ae2 parent {parent}")
                if parent.startswith("simcreative:"):
                    parent_path = "assets/simcreative/models/" + parent.split(":", 1)[1] + ".json"
                    check(parent_path in names, f"{model_name}: missing parent {parent_path}")

        # Seven cosmic breathing units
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
        breathing_meta = {"animation": {"frametime": 4, "interpolate": True}}
        for unit_name, hashes in cosmic_units.items():
            unit_model = parsed[f"assets/simcreative/models/item/{unit_name}.json"]
            check(unit_model.get("loader") == "simcreative:cosmic_tint",
                  f"{unit_name}: must use simcreative:cosmic_tint loader")
            mask_ref = unit_model.get("cosmic", {}).get("mask")
            check(mask_ref == f"avaritia:mask/item/cmnhcore_{unit_name}_mask",
                  f"{unit_name}: unexpected cosmic mask {mask_ref!r}")
            for layer, path in (
                ("base", f"assets/simcreative/textures/item/{unit_name}.png"),
                ("mask", f"assets/avaritia/textures/{mask_ref.split(':', 1)[1]}.png"),
            ):
                check(path in names, f"{unit_name}: missing {path}")
                data = archive.read(path)
                check(hashlib.sha256(data).hexdigest() == hashes[layer], f"{unit_name} {layer}: hash mismatch")
                w, h, _ = read_png_rgba(data)
                check((w, h) == (16, 256), f"{unit_name} {layer}: expected 16x256, got {w}x{h}")
                check(parsed.get(path + ".mcmeta") == breathing_meta, f"{unit_name} {layer}: bad mcmeta")
        check("dev/simcreative/CosmicTintModelLoader.class" in names, "CosmicTintModelLoader missing")
        print("cosmic units: 7 per-unit simcreative:cosmic_tint breathing units verified")

        # Handheld Authority Terminal & standalone DiskTooltipComponent checks
        term_model = parsed["assets/simcreative/models/item/authority_terminal.json"]
        check(term_model == {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "simcreative:item/authority_terminal"},
        }, "authority_terminal must use standalone item/generated model")
        tw, th, _ = read_png_rgba(archive.read("assets/simcreative/textures/item/authority_terminal.png"))
        check((tw, th) == (16, 16), f"authority_terminal.png must be 16x16, got {tw}x{th}")
        check("dev/simcreative/DiskTooltipComponent.class" in names
              and "dev/simcreative/ClientDiskTooltipComponent.class" in names,
              "standalone DiskTooltipComponent classes missing")

        # Registered item set: 19 authority items + 7 Astral Domain blocks/keys = 26 items
        registry = (JAVA / "dev" / "simcreative" / "ModRegistry.java").read_text(encoding="utf-8")
        item_ids = {i for i in re.findall(r'ITEMS\.register\(\s*"([a-z0-9_]+)"', registry)
                    if not i.endswith("_")}
        for tier in range(1, 6):
            item_ids.add(f"general_disk_{tier}")
            item_ids.add(f"domain_key_{tier}")
        item_ids.update(re.findall(r'module\(\s*"([a-z0-9_]+)"', registry))
        authority_items = {
            "ability_unit", "authority_terminal",
            "binding_card", "creative_unit", "general_disk_1", "general_disk_2",
            "general_disk_3", "general_disk_4", "general_disk_5",
            "module_flight", "module_invulnerable", "module_satiety",
            "module_instant_mine", "module_armament", "module_purity",
            "module_revival", "module_insight", "module_voidstep",
            "postdoc_certificate",
        }
        domain_items = {
            "domain_gate", "auto_domain_gate", "domain_bot",
            "domain_pylon", "domain_simulator", "domain_memory_chip",
            "domain_key_1", "domain_key_2", "domain_key_3", "domain_key_4", "domain_key_5",
        }
        expected_items = authority_items | domain_items
        check(item_ids == expected_items, f"expected {len(expected_items)} items, derived {sorted(item_ids)}")

        # Astral Domain multi-face block model & resource checks (strictly never cube_all)
        for block_model in ("domain_gate", "auto_domain_gate", "auto_domain_gate_active",
                            "domain_pylon", "domain_pylon_active",
                            "domain_simulator", "domain_simulator_active"):
            m = parsed[f"assets/simcreative/models/block/{block_model}.json"]
            check(m.get("parent") == "minecraft:block/cube", f"{block_model}: must use minecraft:block/cube, never cube_all")
            tex = m.get("textures", {})
            distinct_faces = {tex.get(f) for f in ("north", "south", "east", "up", "down")}
            check(len(distinct_faces) == 5, f"{block_model}: faces must be distinct (front/back/side/top/bottom), got {tex}")
        check("data/simcreative/dimension_type/domain_arena.json" in parsed, "domain_arena dimension_type missing")
        check("data/simcreative/loot_table/domain_reward.json" in parsed, "domain_reward loot table missing")
        check("data/simcreative/loot_table/blocks/domain_simulator.json" in parsed, "domain_simulator loot table missing")
        check("data/simcreative/loot_table/blocks/auto_domain_gate.json" in parsed, "auto_domain_gate loot table missing")
        for cls in ("DomainBlocks", "DomainKeyItem", "DomainConfig", "DomainDimensionManager",
                    "DomainArenaBuilder", "DomainInstance", "DomainManager", "DomainEventHandler", "DomainCommands",
                    "DomainRewardLootEntry", "DomainLootGenerator", "DomainWaveEngine",
                    "DomainPartyHelper", "DomainLobbyPayload", "DomainLobbyScreen", "DomainIntelScreen", "DomainClientBridge",
                    "DomainCatalogSeeder", "EndlessRecordData", "DomainBlessing",
                    "DomainBlessingPayload", "DomainBlessingScreen",
                    "DomainGateBlockEntity", "DomainGateRenderer",
                    "DomainHostilityBridge",
                    "DomainMemoryChipItem", "DomainSimulatorBlock", "DomainSimulatorBlockEntity",
                    "DomainSimulatorMenu", "DomainSimulatorScreen", "DomainJadePlugin",
                    "DomainBotItem", "AutoDomainGateBlock", "AutoDomainGateBlockEntity",
                    "AutoDomainPayload", "AutoDomainGateScreen", "AutoDomainGateRenderer",
                    "DomainPylonBlockEntity", "DomainPylonRenderer",
                    "DomainProxyBlock", "DomainProxyBlockEntity"):
            check(f"dev/simcreative/domain/{cls}.class" in names, f"missing domain class {cls}")
        for tex_path in ("assets/simcreative/textures/block/domain_gate_marble.png",
                         "assets/simcreative/textures/block/domain_gate_gold.png",
                         "assets/simcreative/textures/block/domain_gate_door.png",
                         "assets/simcreative/textures/misc/domain_curtain.png",
                         "assets/simcreative/textures/item/domain_memory_chip.png",
                         "assets/simcreative/textures/item/domain_bot.png",
                         "assets/simcreative/textures/block/auto_domain_gate_front.png",
                         "assets/simcreative/textures/block/auto_domain_gate_front_active.png"):
            check(tex_path in names, f"missing domain texture {tex_path}")
        for model_id in ("domain_key_1", "domain_key_2", "domain_key_3",
                         "domain_key_4", "domain_key_5", "domain_memory_chip"):
            m3d = parsed[f"assets/simcreative/models/item/{model_id}.json"]
            check(isinstance(m3d.get("elements"), list) and len(m3d["elements"]) > 0,
                  f"{model_id}.json must be a 3D model with non-empty elements")
            check(isinstance(m3d.get("display"), dict) and isinstance(m3d["display"].get("gui"), dict),
                  f"{model_id}.json must define display.gui")
            check(m3d.get("gui_light") == "side",
                  f"{model_id}.json must set gui_light == 'side', got {m3d.get('gui_light')!r}")
            mw, mh, _ = read_png_rgba(archive.read(f"assets/simcreative/textures/item/{model_id}.png"))
            check((mw, mh) == (16, 16), f"{model_id}.png must be 16x16, got {mw}x{mh}")
        bc_w, bc_h, _ = read_png_rgba(archive.read("assets/simcreative/textures/item/binding_card.png"))
        check((bc_w, bc_h) == (16, 16), f"binding_card.png must be 16x16, got {bc_w}x{bc_h}")
        print("astral domains: multi-block 3D gates, Floating Sword, Domain Bot, Simulator, Intel Modal, Jade plugin, 6 3D item models, and 41 domain classes verified")

        # AuthorityService & AuthorityPortEngine external multiblock bridge checks
        service_src = (JAVA / "dev" / "simcreative" / "AuthorityService.java").read_text(encoding="utf-8")
        for snippet in (
            "public record ExternalNodeSnapshot(",
            "public interface ExternalAuthoritySource",
            "public static void registerExternalSource(",
            "public static boolean openCreativeTerminal(",
            "snap.resourceNode()",
            "CreativeModeTabRegistry.getSortedCreativeModeTabs()",
            "ModStats.ITEMS_TAKEN",
            "ModStats.BINDINGS",
        ):
            check(snippet in service_src, f"AuthorityService missing {snippet!r}")

        engine_src = (JAVA / "dev" / "simcreative" / "AuthorityPortEngine.java").read_text(encoding="utf-8")
        for snippet in (
            "public record PortSummary(",
            "public static TickResult serverTick(",
            "public static void sendLearningSummary(",
            "public static PortSummary summarizeUnits(",
            "PityData.get(sl)",
            "GameplayConfig.activationTriggerChance(",
            "QuestProgress.activationSucceeded(",
            "QuestProgress.abilityWritten(",
        ):
            check(snippet in engine_src, f"AuthorityPortEngine missing {snippet!r}")

        # Language files & source keys
        lang_en = parsed["assets/simcreative/lang/en_us.json"]
        lang_zh = parsed["assets/simcreative/lang/zh_cn.json"]
        check(lang_en.keys() == lang_zh.keys(), "en_us and zh_cn keys differ")
        for lang, label in ((lang_en, "en_us"), (lang_zh, "zh_cn")):
            for item_id in sorted(item_ids):
                name_key = "item.simcreative." + item_id
                block_key = "block.simcreative." + item_id
                check((name_key in lang or block_key in lang) and lang.get(name_key, lang.get(block_key)),
                      f"{label}: missing name for {item_id}")
                check(f"assets/simcreative/models/item/{item_id}.json" in names, f"missing item model for {item_id}")
        used_keys = set()
        key_pattern = re.compile(
            r'"((?:itemGroup|menu|gui|message|commands|ability|block|item|tooltip|bossbar|jade)\.simcreative(?:\.[a-z0-9_]+)*)"')
        for java_file in JAVA.rglob("*.java"):
            used_keys.update(key_pattern.findall(java_file.read_text(encoding="utf-8")))
        missing_keys = sorted(k for k in used_keys if k not in lang_en)
        check(not missing_keys, f"source keys missing from language files: {missing_keys}")
        print(f"language: {len(lang_en)} keys per locale, {len(used_keys)} source literals matched")

        # Postdoc certificate PNG check
        pw, ph, _ = read_png_rgba(archive.read("assets/simcreative/textures/item/postdoc_certificate.png"))
        check((pw, ph) == (512, 512), f"postdoc_certificate.png must be 512x512, got {pw}x{ph}")

        # Advancements (master_creator tracks the 19 creation-authority items)
        advancement_dir = "data/simcreative/advancement/"
        master_adv = parsed[advancement_dir + "master_creator.json"]
        master_criteria = master_adv["criteria"]
        check(len(master_criteria) == len(authority_items),
              f"master_creator criteria count {len(master_criteria)} != {len(authority_items)}")
        check(len(master_adv.get("requirements", [])) == len(authority_items),
              "master_creator must require every authority item in separate CNF clauses")
        seven_adv = parsed[advancement_dir + "seven_authorities.json"]
        check(len(seven_adv["criteria"]) == 9 and len(seven_adv.get("requirements", [])) == 9,
              "seven_authorities (Nine Authorities United) must require all 9 Authority Cards")
        tier_v_adv = parsed[advancement_dir + "resource_tier_v.json"]
        check(len(tier_v_adv["criteria"]) == 5 and len(tier_v_adv.get("requirements", [])) == 5,
              "resource_tier_v must require all 5 Creative Resource Units")

        w4_adv = parsed.get(advancement_dir + "quest/w4_team_production.json")
        check(isinstance(w4_adv, dict) and w4_adv.get("criteria", {}).get("witness", {}).get("trigger") == "minecraft:impossible",
              "quest/w4_team_production.json missing or malformed")

        # TOML metadata
        toml = archive.read("META-INF/neoforge.mods.toml").decode("utf-8")
        check('modId="simcreative"' in toml, "modId missing in TOML")
        check('version="0.19.10"' in toml, "TOML version must be 0.19.10")
        check('config="simcreative.mixins.json"' in toml, "simcreative.mixins.json missing from TOML")
        check('config="curvy_magic.mixins.json"' in toml, "curvy_magic.mixins.json missing from TOML")
        check('modId="ae2"' not in toml, "ae2 dependency must be removed from TOML")
        check('modId="avaritia"' in toml, "avaritia dependency missing in TOML")
        check('modId="curvy_pipes"' in toml, "curvy_pipes dependency missing in TOML")

        # Merged Curvy Magic module & mixins verification
        cm_mixin_cfg = parsed.get("curvy_magic.mixins.json")
        check(isinstance(cm_mixin_cfg, dict), "curvy_magic.mixins.json missing from jar")
        check(cm_mixin_cfg.get("plugin") == "com.cmnh.curvymagic.mixin.CurvyMagicMixinPlugin",
              "CurvyMagicMixinPlugin missing in curvy_magic.mixins.json")
        for cm_mx in cm_mixin_cfg.get("mixins", []) + cm_mixin_cfg.get("client", []):
            check(f"com/cmnh/curvymagic/mixin/{cm_mx}.class" in names, f"missing merged CurvyMagic mixin {cm_mx}")
        for cm_cls in (
            "com/cmnh/curvymagic/CurvyMagicMod.class",
            "com/cmnh/curvymagic/client/CurvyMagicClient.class",
            "com/cmnh/curvymagic/bridge/JarredMobEvents.class",
            "com/cmnh/curvymagic/bridge/BackpackPlusHelper.class",
            "com/cmnh/curvymagic/bridge/BackpackPlusStorageBridge.class",
            "com/cmnh/curvymagic/bridge/BackpackPlusSmithingRecipe.class",
            "com/cmnh/curvymagic/bridge/BackpackPlusEvents.class",
            "com/cmnh/curvymagic/bridge/ArtifactInlayBridge.class",
            "com/cmnh/curvymagic/bridge/ArtifactInlayHelper.class",
            "com/cmnh/curvymagic/bridge/ArtifactInlaySmithingRecipe.class",
            "com/cmnh/curvymagic/bridge/ArtifactWithdrawalSmithingRecipe.class",
            "com/cmnh/curvymagic/bridge/ArtifactInlayExtractRecipe.class",
            "com/cmnh/curvymagic/bridge/ArtifactInlayEvents.class",
            "com/cmnh/curvymagic/client/ArtifactSocketTooltipComponent.class",
            "com/cmnh/curvymagic/client/ClientArtifactSocketTooltipComponent.class",
            "com/cmnh/curvymagic/bridge/AlchemicalSourcelinkHelper.class",
            "com/cmnh/curvymagic/bridge/GreenhousePlantingManager.class",
            "com/cmnh/curvymagic/client/MultiblockEffectsSpec.class",
            "com/cmnh/curvymagic/client/MultiblockEffectsRenderer.class",
            "com/cmnh/curvymagic/sideconfig/HatchSideConfigManager.class",
            "com/cmnh/curvymagic/nailong/NailongControllerManager.class",
            "com/cmnh/curvymagic/jei/PortalTransformJeiPlugin.class",
            "com/cmnh/curvymagic/jade/AltarJadePlugin.class",
        ):
            check(cm_cls in names, f"missing merged CurvyMagic class {cm_cls}")
        for cls_name in classes:
            if cls_name.startswith("com/cmnh/curvymagic/") and not cls_name.startswith("com/cmnh/curvymagic/client/"):
                check(b"SDFRectTexture" not in archive.read(cls_name),
                      f"client-only SDFRectTexture leaked into common class {cls_name}")
        bp_w, bp_h, _ = read_png_rgba(archive.read("assets/curvy_magic/textures/item/backpack_plus_smithing_template.png"))
        check((bp_w, bp_h) == (16, 16), f"backpack_plus_smithing_template.png must be 16x16, got {bp_w}x{bp_h}")
        ai_w, ai_h, _ = read_png_rgba(archive.read("assets/curvy_magic/textures/item/artifact_inlay_smithing_template.png"))
        check((ai_w, ai_h) == (16, 16), f"artifact_inlay_smithing_template.png must be 16x16, got {ai_w}x{ai_h}")
        check("assets/curvy_magic/models/item/artifact_inlay_smithing_template.json" in parsed,
              "artifact_inlay_smithing_template item model missing")
        inlay_helper_src = (JAVA / "com" / "cmnh" / "curvymagic" / "bridge" / "ArtifactInlayHelper.java").read_text(encoding="utf-8")
        check("MAX_SOCKETS = 5" in inlay_helper_src and "canSocketArtifact" in inlay_helper_src,
              "ArtifactInlayHelper must support 5-slot full-set inlay with per-slot uniqueness")
        check("assets/curvy_magic/lang/zh_cn.json" in parsed and "assets/curvy_magic/lang/en_us.json" in parsed,
              "curvy_magic lang files missing")
        check("assets/curvy_pipes/lang/zh_cn.json" in parsed and "assets/curvy_pipes/lang/en_us.json" in parsed,
              "curvy_pipes lang files missing")

        # Bundled Arcane Grid Jar-in-Jar verification
        jarjar_meta = parsed.get("META-INF/jarjar/metadata.json")
        check(isinstance(jarjar_meta, dict) and len(jarjar_meta.get("jars", [])) == 1,
              "META-INF/jarjar/metadata.json missing or malformed")
        ag_entry = jarjar_meta["jars"][0]
        ag_path = ag_entry.get("path")
        check(ag_path == "META-INF/jarjar/arcanegrid-1.0.1.jar" and ag_path in names,
              f"bundled Arcane Grid jar missing at {ag_path!r}")
        with zipfile.ZipFile(io.BytesIO(archive.read(ag_path))) as ag_zip:
            check(ag_zip.testzip() is None, "corrupt entry inside bundled arcanegrid jar")
            ag_names = set(ag_zip.namelist())
            for req_ag in (
                "META-INF/neoforge.mods.toml",
                "arcanegrid.mixins.json",
                "top/purpletears/arcanegrid/SpiritCensus.class",
                "top/purpletears/arcanegrid/ArcaneGrid.class",
                "assets/arcanegrid/lang/zh_cn.json",
                "data/arcanegrid/tags/entity_type/controller_spirits.json",
            ):
                check(req_ag in ag_names, f"bundled arcanegrid jar missing {req_ag}")
        print("unified merge check: SimCreative + CurvyMagic + Jar-in-Jar ArcaneGrid verified")

        # Client F3 & TitleScreen visual spoof mixins
        mixin_cfg = parsed.get("simcreative.mixins.json")
        check(isinstance(mixin_cfg, dict), "simcreative.mixins.json missing from jar")
        check(mixin_cfg.get("package") == "dev.simcreative.mixin", "unexpected mixin package")
        check(set(mixin_cfg.get("mixins", [])) == {"PlayerDropMixin", "DomainBlockGuardMixin", "LivingEntityDamageStackMixin"},
              f"unexpected common mixins: {mixin_cfg.get('mixins')}")
        check(set(mixin_cfg.get("client", [])) == {"FontMixin", "BrandingControlMixin", "MinecraftTitleMixin"},
              f"unexpected client mixins: {mixin_cfg.get('client')}")
        for spoof_cls in (
            "dev/simcreative/client/DisplaySpoofHelper.class",
            "dev/simcreative/client/DisplaySpoofClientEvents.class",
            "dev/simcreative/mixin/FontMixin.class",
            "dev/simcreative/mixin/BrandingControlMixin.class",
            "dev/simcreative/mixin/MinecraftTitleMixin.class",
            "dev/simcreative/mixin/PlayerDropMixin.class",
            "dev/simcreative/mixin/DomainBlockGuardMixin.class",
            "dev/simcreative/mixin/LivingEntityDamageStackMixin.class",
        ):
            check(spoof_cls in names, f"missing mixin/spoof class {spoof_cls}")
        # Source static contract checks (presence only; runtime behavior requires live client/server test)
        evt_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainEventHandler.java").read_text(encoding="utf-8")
        check("LivingDropsEvent.class" in evt_src and "PLAYER_DROP_TAG" in evt_src,
              "DomainEventHandler static contract missing LivingDropsEvent / PLAYER_DROP_TAG")
        arena_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainArenaBuilder.java").read_text(encoding="utf-8")
        check('"lofty_chest"' in arena_src and "isForbiddenDomainDropBlock" in arena_src,
              "DomainArenaBuilder static contract missing lofty_chest / isForbiddenDomainDropBlock")
        inst_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainInstance.java").read_text(encoding="utf-8")
        check("lootContainer.setLootTable(REWARD_LOOT_TABLE" in inst_src and "grantDirectClearRewards" not in inst_src,
              "DomainInstance static contract missing Lootr chest table assignment")
        check('getMethod("getInfoUUID").invoke(be)' in inst_src and "returned invalid getInfoUUID()" in inst_src,
              "DomainInstance P2-C static contract missing actual getInfoUUID() reflection call & invalid-UUID error log")
        mgr_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainManager.java").read_text(encoding="utf-8")
        for lootr_stmt in (
            'invokeNoArg(info, "getInfoPos")',
            'invokeNoArg(info, "getInfoDimension")',
            'invokeNoArg(info, "getInfoUUID")',
            'invokeNoArg(be, "getInfoUUID")',
            "resolveExpectedRewardChestUuid(",
            "if (expectedUuid == null) {\n                return false;",
            "if (expectedUuid == null) {\n            return false;",
            "Missing/unresolvable Lootr getInfoUUID()",
        ):
            check(lootr_stmt in mgr_src, f"DomainManager P2-C static contract missing code branch: {lootr_stmt!r}")
        spoof_src = (JAVA / "dev" / "simcreative" / "client" / "DisplaySpoofHelper.java").read_text(encoding="utf-8")
        check('"Forbric"' in spoof_src and '"Classic"' in spoof_src and '"fabric"' in spoof_src and '"modern"' in spoof_src,
              "DisplaySpoofHelper static contract missing display spoof tokens")
        blessing_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainBlessing.java").read_text(encoding="utf-8")
        check("clearDomainEffects" in blessing_src and "PERSISTENT_EFFECTS_TAG" in blessing_src,
              "DomainBlessing static contract missing clearDomainEffects / PERSISTENT_EFFECTS_TAG")
        print("static source contract (mixins & domain hooks): OK [runtime behavior requires live client/server test]")

        # Boss Domains III-V support & 7 newly added Goety/GoetyHostility/Iron's Spells Boss Domains check
        domain_cfg_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainConfig.java").read_text(encoding="utf-8")
        check("BOSS_MIN_TIER = 3" in domain_cfg_src and "normalizeBossDifficulties" in domain_cfg_src,
              "DomainConfig must expose Boss Tiers III-V (BOSS_MIN_TIER = 3)")
        check("List.of(105, 175, 260, 360, 480)" in domain_cfg_src,
              "DomainConfig must use uplifted tier_hostility_levels [105, 175, 260, 360, 480]")
        seeder_src = (JAVA / "dev" / "simcreative" / "domain" / "DomainCatalogSeeder.java").read_text(encoding="utf-8")
        for new_boss in (
            "boss_goety_apostle", "boss_goety_vizier", "boss_goety_redstone_monstrosity",
            "boss_goety_ender_keeper", "boss_goety_wildfire",
            "boss_irons_dead_king", "boss_irons_fire_boss",
        ):
            check(f'"{new_boss}"' in seeder_src, f"DomainCatalogSeeder missing {new_boss}")

        # Domain Gate dedicated intel sub-window keys
        for intel_key in (
            "gui.simcreative.domain.btn_open_intel",
            "gui.simcreative.domain.intel_window_title",
            "gui.simcreative.domain.intel_roster_header",
            "gui.simcreative.domain.intel_stats_header",
            "gui.simcreative.domain.intel_kv_traits",
            "gui.simcreative.domain.intel_kv_aggro",
            "gui.simcreative.domain.intel_kv_loot",
            "gui.simcreative.domain.intel_val_loot",
        ):
            check(intel_key in lang_en and intel_key in lang_zh, f"missing Domain Gate intel key: {intel_key}")

        # GuideME 4-page validation
        guide_dir = "assets/simcreative/guides/simcreative/guide/"
        guide_pages = ("index.md", "blocks.md", "mechanics.md", "cards.md")
        multi_icon_rows = 0
        for page in guide_pages:
            page_text = archive.read(guide_dir + page).decode("utf-8")
            check("权能驱动器" not in page_text, f"{page}: retired 权能驱动器 reference found")
            check("权能端口" not in page_text, f"{page}: retired 权能端口 reference found")
            for image_id in re.findall(r'<ItemImage id="([^"]+)"', page_text):
                check(image_id.startswith("simcreative:") and image_id.split(":", 1)[1] in item_ids,
                      f"{page}: invalid ItemImage id {image_id!r}")
            for line in page_text.splitlines():
                if "<ItemImage " in line:
                    check(line.count("<ItemImage ") >= 2, f"{page}: stacked single icon line: {line}")
                    multi_icon_rows += 1
        check(multi_icon_rows >= 7, f"expected >= 7 multi-icon rows, got {multi_icon_rows}")
        index_front = archive.read(guide_dir + "index.md").decode("utf-8").split("---", 2)[1]
        for item in sorted(item_ids):
            check(f"  - simcreative:{item}" in index_front, f"GuideME index missing simcreative:{item}")
        print(f"GuideME: 4 pages, {multi_icon_rows} multi-icon rows, all {len(item_ids)} items indexed")

        # No stale observatory entries
        check(not any("observatory" in n.lower() for n in names), "stale observatory entry found in jar")
        print("TOML and observatory cleanliness: OK")

        # v0.2.0 Phase 1 static source & jar contract checks (NOT runtime proof — requires live client/server test)
        domain_java_files = list((JAVA / "dev" / "simcreative" / "domain").rglob("*.java"))
        check(len(domain_java_files) > 0, "dev/simcreative/domain/** sources missing")
        for df in domain_java_files:
            check("modern_industrialization" not in df.read_text(encoding="utf-8"),
                  f"retired modern_industrialization reference in domain source {df}")
        for java_file in JAVA.rglob("*.java"):
            jtxt = java_file.read_text(encoding="utf-8")
            check("modern_industrialization" not in jtxt, f"retired modern_industrialization reference in {java_file}")
        check("dev/simcreative/domain/DomainReturnData.class" in names, "DomainReturnData.class missing from jar")
        net_src = (JAVA / "dev" / "simcreative" / "ModNetwork.java").read_text(encoding="utf-8")
        check('event.registrar("4")' in net_src, 'ModNetwork must bump payload protocol registrar to "4"')
        for net_marker in (
            "LOCK_NEEDS_ACTIVATION",
            "LOCK_BANNED",
            "LOCK_TIER_TOO_LOW",
            "LOCK_POLICY_UNAVAILABLE",
            "LockedEntry",
            "TierPolicyPayload",
        ):
            check(net_marker in net_src, f"ModNetwork P2-1/P2-2 static contract missing: {net_marker}")
        branding_src = (JAVA / "dev" / "simcreative" / "mixin" / "BrandingControlMixin.java").read_text(encoding="utf-8")
        check("isTitleScreenActive()" in branding_src, "BrandingControlMixin static contract missing isTitleScreenActive()")
        nailong_src = (JAVA / "com" / "cmnh" / "curvymagic" / "nailong" / "NailongControllerManager.java").read_text(encoding="utf-8")
        for marker in (
            "CHUBBY_ENERGY_CAPACITY = 1_600_000_000L",
            "MUSCULAR_ENERGY_CAPACITY = 360_000_000L",
            "CREATIVE_UNIT_FE_PER_TICK = 40_000_000L",
            "STARTUP_BUFFER_TICKS = 20L",
            "LOW_POWER_WARN_TICKS = 10L",
            "computeDemandFePerTick",
            "paidUnits",
            "simulateExtractEnergy",
            "drainEnergyActual",
        ):
            check(marker in nailong_src, f"NailongControllerManager static contract missing: {marker}")
        ability_src = (JAVA / "dev" / "simcreative" / "AbilityEngine.java").read_text(encoding="utf-8")
        for marker in (
            "MobEffects.SLOW_FALLING",
            "public static void resync(ServerPlayer",
            "public static void resyncFlight(ServerPlayer",
            "NBT_FLIGHT_OWNED",
            "readOwnedFlightBaseline",
        ):
            check(marker in ability_src, f"AbilityEngine static contract missing: {marker}")
        space_src = (JAVA / "com" / "cmnh" / "curvymagic" / "space" / "SpaceMultiblockEngine.java").read_text(encoding="utf-8")
        for marker in (
            "ID_RELIC_APPRAISAL",
            "ID_PEACH_PREFAB",
            "ID_HEAVY_OIL_PRESS",
            "ID_BOOKWYRM_PRINT",
            "ID_SPIRIT_CASTING",
            "ID_MAGNETIC_WORKS",
            "STATUS_LOCK_BROKEN",
            "STATUS_KEEP_RETURN_BLOCKED",
            "NBT_BATCH_ID",
            "NBT_ESCROWED_KEEP",
            "NBT_STAGING",
            "NBT_UNVERIFIED",
            "NBT_UNVERIFIED_FLUIDS",
            "NBT_UNVERIFIED_SOURCE",
            "NBT_UNVERIFIED_MANA",
            "NBT_UNVERIFIED_ENERGY",
            "registerFactoryRecipe(",
            "simulateExtractableEnergy",
            "drainEnergySafe(",
            "consumeInputsTransactional",
            "writeStartStagingWal(",
            "commitStartedJob(",
            "persistJobFaultLock(",
            "safeFillFluidSinglePort(",
            "safeReceiveSourceSinglePort(",
            "MachineKey",
            "OwnerKey",
            "NBT_INSTANCE_ID",
            "NBT_STAGED_INPUTS",
            "NBT_STAGED_KEEP",
            "NBT_STAGED_FLUIDS",
            "SpaceRemovalReceiptData",
            "RemovalAuditRecord",
            "SCOPED_SETTLED_REMOVAL_KEYS",
            "PENDING_FAILED_REMOVALS",
            "PendingFailedKey",
            "trackingId",
            "computeLegacyPayloadSha256(",
            "ID_ASTRAL_MANA_TOWER",
            "STATUS_AWAITING_AUTH",
            "NBT_W4_AUTH",
            "NBT_PENDING_LEDGER",
            "PendingLedgerCompletion",
            "PENDING_FAILED_LEDGER_COMPLETIONS",
            "putPendingLedgerCompletion(",
            "flushPersistedPendingLedgerCompletions(",
            "displayProgressPercent()",
            "displayProgressRatio()",
            "authorizeW4Initiator(",
            "registerAuthorizedFactoryRecipe(",
            "W4ProductionLedger.recordCompletedBatchStrict(",
            "CurvyMagicMod.manaStack(",
            "retryPendingFailedRemovals(",
            "retryPendingFailedRemovalsForServer(",
            "retryAndEvictPendingFailedRemovalsForDimension(",
            "retryAndEvictPendingFailedRemovalsForServer(",
            "settleNonCancelableRemoval(",
            "getComponentsPatch().isEmpty()",
            "computeStatus(",
            "collectPlannedStartSnapshot(",
            "findMatchingOwnerKey(",
            "MultiblockPartSource",
            "PartIdentitySnapshot",
            "PartCapabilityBundle",
            "NBT_PENDING_FE_TICK",
            "NBT_APPLIED_TX_IDS",
            "PENDING_FAULT_JOURNALS",
            "shouldBlockCancelableBreak(",
            "writePendingFeTickWal(",
            "commitFeTickJob(",
            "flushPendingFaultsForChunk(",
            "recordRollbackFaultJournal(",
            "tryFlushFaultJournal(",
            "liveMachineAtBe == partIdentity",
            "PART_CACHE",
            "LAST_IDLE_DIAG",
            "hasAllItemsAndKeep(",
            "isComponentsPatchEmpty()",
            "PendingInputRefundItems",
            "PendingInputRefundFluids",
            "PendingInputRefundSource",
            "repayPendingRefunds(",
            "MachineRemovedEvent",
            "settleRemoval(",
            "WAL persist failed before",
            "stopping cross-slot retry fail-closed",
            "Refusing to auto-drop unverified audit-hold refund",
            "Map<GlobalPos, Integer>",
            "isValidRegisteredItem",
        ):
            check(marker in space_src, f"SpaceMultiblockEngine static contract missing: {marker}")
        check("System.identityHashCode" not in space_src,
              "SpaceMultiblockEngine P1 (0.15.6) must never use System.identityHashCode")
        check("private static final Set<String> SETTLED_REMOVAL_KEYS" not in space_src,
              "SpaceMultiblockEngine P1-1 (0.15.7) must not use process-global SETTLED_REMOVAL_KEYS")
        w4_ledger_src = (JAVA / "com" / "cmnh" / "curvymagic" / "space" / "W4ProductionLedger.java").read_text(encoding="utf-8")
        for marker in ("W4ProductionLedgerData", "QUEST_ID_05_20", "TASK_ID_05_20", "DEFERRED_TEAM_SYNC_QUEUE", "drainDeferredTeamSyncForServer(", "recordCompletedBatchStrict(", "syncPlayerTeamQuest(", "resolveLiveOwnerStrict(", "resolveOwnerWithGuard(", "registerTeamChangeListener("):
            check(marker in w4_ledger_src, f"W4ProductionLedger M2.4 static contract missing: {marker}")
        w4_bridge_src = (JAVA / "com" / "cmnh" / "curvymagic" / "space" / "W4FtbBridge.java").read_text(encoding="utf-8")
        for marker in (
            "FTBTeamsAPI",
            "TeamEvent.PLAYER_CHANGED",
            "ServerQuestFile.INSTANCE",
            "reconcileTeamData(",
            "setFtbQuestsW4TaskCompleted(",
            "resolveLiveFtbTeamStrict(",
            "collectDownstreamQuestsTopo(",
            "invalidateBrokenDownstreamParents(",
            "recoverEligibleDownstreamQuests(",
            "areDependenciesComplete(quest)",
        ):
            check(marker in w4_bridge_src, f"W4FtbBridge M2.4 P0 static contract missing: {marker}")
        hatch_ren_src = (JAVA / "com" / "cmnh" / "curvymagic" / "client" / "AdaptiveHatchRenderer.java").read_text(encoding="utf-8")
        for ctrl_const in (
            "CTRL_RELIC_APPRAISAL",
            "CTRL_PEACH_PREFAB",
            "CTRL_HEAVY_OIL_PRESS",
            "CTRL_BOOKWYRM_PRINT",
            "CTRL_SPIRIT_CASTING",
            "CTRL_MAGNETIC_WORKS",
            "CTRL_ASTRAL_MANA_TOWER",
        ):
            check(ctrl_const in hatch_ren_src, f"AdaptiveHatchRenderer M2.3 static contract missing: {ctrl_const}")
        check("writeJobNoMarkDirty" not in space_src, "SpaceMultiblockEngine must markDirty() on every FE/progress change")
        check("com/cmnh/curvymagic/space/SpaceMultiblockEngine.class" in names, "SpaceMultiblockEngine.class missing from jar")

        # v0.2.0 M2.1 static source & config contract checks (NOT runtime proof — requires live QA verification)
        tier_src = (JAVA / "dev" / "simcreative" / "UnitTierConfig.java").read_text(encoding="utf-8")
        for marker in (
            "HARDCODED_BANNED_ITEMS",
            '"avaritia:infinity_catalyst"',
            '"banned_items"',
            '"banned_tags"',
            '"banned_namespaces"',
            "Required config file is missing",
            "Missing required top-level JSON array 'rules'",
            "Missing required top-level JSON array 'banned_items'",
            "'rules' array cannot be empty",
            "'banned_items' array cannot be empty",
            "tier < MIN_TIER || tier > MAX_TIER",
            "hasForeignData(",
            "checkOrdinarySample(",
            "checkOrdinaryEntry(",
            "isAllowedOnGeneralDisk(",
            "retaining previous valid ordinary-disk policy",
            "validateJsonStrict(",
            "reloadFromPath(",
            "clearServerSnapshot(",
            "toClientPayload(",
            "applyClientSnapshot(",
            "clearClientSnapshot(",
            "checkForClientTooltip(",
        ):
            check(marker in tier_src, f"UnitTierConfig M2.1 static contract missing: {marker}")
        mod_events_src = (JAVA / "dev" / "simcreative" / "ModEvents.java").read_text(encoding="utf-8")
        check("ServerStoppedEvent.class" in mod_events_src and "UnitTierConfig.clearServerSnapshot()" in mod_events_src,
              "ModEvents P2-A static contract missing ServerStoppedEvent clearServerSnapshot()")
        check("Files.writeString(file, DEFAULT_JSON" not in tier_src,
              "UnitTierConfig P1-1 must NOT auto-generate an empty/weak default config when missing")
        for marker in (
            "CatalystSlotState",
            "CONFIRMED_EMPTY",
            "VALID_CATALYST",
            "ABNORMAL",
            "UNAVAILABLE_HANDLER",
            "ACTIVE_TICKS",
            "FAIL_CLOSED_PAUSE_SIG",
            "NBT_REFUND_UNVERIFIED",
            "RefundEntry",
            "ofUnverified(",
            "isUnverified(",
            "encodeRefundEntry(",
            "decodeRefundEntry(",
            "isValidV1Signature(",
            "isBrokenPauseLock(",
            "readPersistedPauseSig(",
            "shouldStayPaused(",
            "executeCatalystCommit(",
            "repayPendingRefunds(",
            "Write-Ahead persist failed before refund repayment",
            "safeExtractOne(",
            "safeInsertBack(",
            "stopping cross-slot retry fail-closed",
            "refusing multi-item refund and halting fail-closed",
            "processCatalystDirect(",
            "inspectCatalystSlot(",
            "UnitTierConfig.checkOrdinarySample(",
            "UnitTierConfig.isDedicatedNonSample(",
            "computeDeterministicSignature(",
            "saveOptional(",
            "appendCanonicalTag(",
            '"SHA-256"',
            "rollbackPair(",
            "liveUnitBeforeWrite",
            "liveUnitAfterWrite",
            "persistState(",
            "Post-commit catalyst feedback failed",
            "message.simcreative.catalyst_activate_success",
            "message.simcreative.catalyst_exhausted_paused",
            "message.simcreative.catalyst_slot_abnormal",
        ):
            check(marker in engine_src, f"AuthorityPortEngine M2.1 static contract missing: {marker}")
        check("Object::toString" not in engine_src, "AuthorityPortEngine P1-4 must not use Object::toString in pause signatures")
        for marker in (
            "UnitTierConfig.checkOrdinaryEntry(",
            "allowedViaCreativeUnit",
            "LOCK_BANNED",
            "LOCK_TIER_TOO_LOW",
            "LOCK_POLICY_UNAVAILABLE",
            "LockedEntry(",
        ):
            check(marker in service_src, f"AuthorityService M2.1 static contract missing: {marker}")
        screen_src = (JAVA / "dev" / "simcreative" / "SimCreativeScreen.java").read_text(encoding="utf-8")
        for marker in (
            "lockedEntries()",
            "lockReasonComponent(",
            "tooltip.simcreative.locked_banned",
            "tooltip.simcreative.locked_tier_too_low",
            "tooltip.simcreative.locked_policy_unavailable",
        ):
            check(marker in screen_src, f"SimCreativeScreen P2-1 static contract missing: {marker}")
        for marker in (
            '"port_catalyst"',
            "NBT_NAIDOU_CATALYST_PAUSE_SIG",
            "NBT_NAIDOU_PENDING_REFUNDS",
            "UNAVAILABLE_HANDLER",
            "MachineRemovedEvent",
            "onMachineRemoved",
            "readNaidouPendingRefunds(",
            "decodeRefundEntry(",
            "encodeRefundEntry(",
            "Refusing to auto-drop unverified audit-hold refund entry",
            "readPersistedPauseSig(",
            "hasPendingRefunds",
            "catalystLockBroken",
            "gui.simcreative.naidou.catalyst_slot",
            "UnitTierConfig.isAllowedOnGeneralDisk(",
        ):
            check(marker in nailong_src, f"NailongControllerManager M2.1 static contract missing: {marker}")
        check("catTrait != null ? catTrait.storage : null" not in nailong_src,
              "NailongControllerManager P1-2 must never pass null for catalyst handler")
        quest_src = (JAVA / "dev" / "simcreative" / "QuestProgress.java").read_text(encoding="utf-8")
        for marker in ("FakePlayer", "isSpectator()", "GENERAL_CREATIVE_CRAFTED"):
            check(marker in quest_src, f"QuestProgress M2.1 static contract missing: {marker}")

        # Strict config schema & negative-case validation mirroring UnitTierConfig.parseStrict
        def validate_unit_tiers_obj(obj):
            if not isinstance(obj, dict):
                raise ValueError("root must be object")
            if not isinstance(obj.get("rules"), list) or len(obj["rules"]) == 0:
                raise ValueError("rules must be non-empty list")
            if not isinstance(obj.get("banned_items"), list) or len(obj["banned_items"]) == 0:
                raise ValueError("banned_items must be non-empty list")
            if "avaritia:infinity_catalyst" not in obj["banned_items"]:
                raise ValueError("banned_items must include avaritia:infinity_catalyst")
            for r in obj["rules"]:
                if not isinstance(r, dict) or not isinstance(r.get("match"), str) or not r["match"].strip():
                    raise ValueError(f"invalid match in {r}")
                mt = r.get("minTier")
                if not isinstance(mt, int) or isinstance(mt, bool) or not (1 <= mt <= 5):
                    raise ValueError(f"invalid minTier (must be 1..5, never 6) in {r}")

        for neg_label, neg_obj in (
            ("empty object {}", {}),
            ("legacy empty rules", {"rules": []}),
            ("missing banned_items", {"rules": [{"match": "ae2:fluix_crystal", "minTier": 2}]}),
            ("empty banned_items", {"banned_items": [], "rules": [{"match": "ae2:fluix_crystal", "minTier": 2}]}),
            ("minTier=6 abuse", {"banned_items": ["avaritia:infinity_catalyst"], "rules": [{"match": "minecraft:bedrock", "minTier": 6}]}),
        ):
            rejected = False
            try:
                validate_unit_tiers_obj(neg_obj)
            except ValueError:
                rejected = True
            check(rejected, f"unit_tiers validator failed to reject negative case: {neg_label}")

        unit_tiers_cfg = ROOT.parent / "config" / "simulated_creative" / "unit_tiers.json"
        check(unit_tiers_cfg.is_file(), f"missing {unit_tiers_cfg}")
        tier_json = json.loads(unit_tiers_cfg.read_text(encoding="utf-8"))
        validate_unit_tiers_obj(tier_json)
        rule_lookup = {r["match"]: r["minTier"] for r in tier_json["rules"]}
        for p23_id, p23_tier in (
            ("neovitae:raw_demonite", 5),
            ("neovitae:raw_demonite_block", 5),
            ("mysticalagriculture:fluix_essence", 2),
            ("mysticalagriculture:compressed_iron_essence", 2),
            ("mysticalagriculture:vibrant_alloy_essence", 3),
            ("mysticalagriculture:crystal_matrix_essence", 5),
        ):
            check(rule_lookup.get(p23_id) == p23_tier,
                  f"unit_tiers.json P2-3 expected {p23_id} at tier {p23_tier}, got {rule_lookup.get(p23_id)}")
        print(
            "v0.2.0 Phase 1 + M2.1 static contract checks: OK "
            "[static source/config/jar check only; live tests still required for Naidou catalyst 3-state/rollback/"
            "NBT pause latch across restart, protocol v3 locked-reason tooltips, strict config rejection on bad reload, "
            "ordinary-disk tier/ban/Creative Unit exemption, P2-C Lootr UUID verification, and 06.12 crafting]"
        )

        # 10.4 Multiblock Aesthetics, Effects & Square Full-Farmland Greenhouse static contracts
        fx_res_path = "assets/cmnh/multiblock_effects.json"
        check(fx_res_path in names, f"missing embedded frozen FX spec {fx_res_path}")
        fx_sha = hashlib.sha256(archive.read(fx_res_path)).hexdigest()
        expected_fx_sha = "bf2f3e2cd797877c30d66f2b11f7a1769a87b7d034b57ed63a82dfdeb03675be"
        check(fx_sha == expected_fx_sha,
              f"embedded {fx_res_path} SHA-256 mismatch: {fx_sha} != {expected_fx_sha}")

        voxel_tex_path = "assets/cmnh/textures/misc/voxel_grid_8x8.png"
        check(voxel_tex_path in names, f"missing embedded rotating cube texture {voxel_tex_path}")
        vg_w, vg_h, _ = read_png_rgba(archive.read(voxel_tex_path))
        check((vg_w, vg_h) == (16, 16), f"voxel_grid_8x8.png must be 16x16, got {vg_w}x{vg_h}")

        crop_renderer_file = JAVA / "com" / "cmnh" / "curvymagic" / "client" / "GreenhouseCropRenderer.java"
        crop_sha = hashlib.sha256(crop_renderer_file.read_bytes()).hexdigest()
        expected_crop_sha = "a07035605b8e73344b214af2b9705ab3333e0da735b83c2b81562a412754c14b"
        check(crop_sha == expected_crop_sha,
              f"GreenhouseCropRenderer.java MUST remain byte-identical! got {crop_sha} != {expected_crop_sha}")

        client_src = (JAVA / "com" / "cmnh" / "curvymagic" / "client" / "CurvyMagicClient.java").read_text(encoding="utf-8")
        check("RegisterRenderBuffersEvent" in client_src and "onRegisterRenderBuffers" in client_src,
              "CurvyMagicClient P0-1 missing RegisterRenderBuffersEvent hook")

        gh_mgr_src = (JAVA / "com" / "cmnh" / "curvymagic" / "bridge" / "GreenhousePlantingManager.java").read_text(encoding="utf-8")
        for gh_marker in (
            "SMALL_SLOT_COUNT = 25",
            "MEDIUM_SLOT_COUNT = 49",
            "LARGE_SLOT_COUNT = 81",
            "LAYOUT_VERSION_SQUARE = 2",
            "KEY_MIGRATION_WAL",
            "KEY_MIGRATION_LOCKED",
            "LEGACY_TO_SQUARE",
            "migrateHatchInventoryIfNeeded(",
            "migrateControllerRunsIfNeeded(",
            "wrapExternalPlantingHandler(",
            "createGuardedPlantingSlot(",
            "isHatchMigrationLocked(",
            "MachineOnLoadEvent",
            "onMachineLoad(",
            "ensureHatchReadyForMutation(",
            "RUNTIME_HATCH_FAILED_LOCKS",
            "RUNTIME_CTRL_FAILED_LOCKS",
            "handlePlantingHatchAutoIO(",
            "executePlantingAutoIO(",
            "validateAndTrackControllerMigration(",
            "formatPlantingBanner(",
            "isWrappedPlantingHandler(",
            "Map<GlobalPos, Set<String>> LAST_LOGGED_FAILURE_REASON",
            "logMigrationFailureOnce(",
            "fallbackDropper",
        ):
            check(gh_marker in gh_mgr_src, f"GreenhousePlantingManager 10.4 contract missing: {gh_marker}")
        check(gh_mgr_src.count("public static void executePlantingAutoIO(") == 1,
              "GreenhousePlantingManager must expose only the single 8-parameter conserving executePlantingAutoIO")

        mixin_cfg = json.loads((ROOT / "src" / "main" / "resources" / "curvy_magic.mixins.json").read_text(encoding="utf-8"))
        check("ItemSlotCapabilityTraitMixin" in mixin_cfg.get("mixins", []),
              "curvy_magic.mixins.json missing ItemSlotCapabilityTraitMixin")
        check("com/cmnh/curvymagic/mixin/ItemSlotCapabilityTraitMixin.class" in names,
              "jar missing ItemSlotCapabilityTraitMixin.class")
        trait_type_mixin = (JAVA / "com" / "cmnh" / "curvymagic" / "mixin" / "SimpleCapabilityTraitTypeMixin.java").read_text(encoding="utf-8")
        check("isWrappedPlantingHandler(" in trait_type_mixin and "!(context instanceof Direction) && !isPlantingHatch" in trait_type_mixin,
              "SimpleCapabilityTraitTypeMixin missing null-side planting hatch wrap")

        mbd2_startup_js = (ROOT.parent / "kubejs" / "startup_scripts" / "mbd2_machines.js").read_text(encoding="utf-8")
        check("plantingTrait.setSlotLimit(1)" in mbd2_startup_js and "plantingTrait.setAllowSameItems(false)" in mbd2_startup_js,
              "mbd2_machines.js plantingTrait must keep slotLimit=1 and setAllowSameItems(false) per MBD2 21.1.3 ItemHandlerWrapper semantics")
        check("unformedLbl.setId('planting_unformed_lbl')" in mbd2_startup_js
              and "bodyRow.setId('planting_body_row')" in mbd2_startup_js
              and "rightCol.setId('planting_right_col')" in mbd2_startup_js,
              "mbd2_machines.js missing two-column planting_hatch_ui layout or planting_unformed_lbl id")

        bridge_src = (JAVA / "com" / "cmnh" / "curvymagic" / "bridge" / "Mbd2ShapeInfoBridge.java").read_text(encoding="utf-8")
        for b_marker in ("requireBlock(", "strictBlock(", "matchWithDisplay(", "padPredicate("):
            check(b_marker in bridge_src, f"Mbd2ShapeInfoBridge 10.4 contract missing: {b_marker}")

        side_ui_src = (JAVA / "com" / "cmnh" / "curvymagic" / "sideconfig" / "Mbd2SideConfigUI.java").read_text(encoding="utf-8")
        for s_marker in ("PLANTING_PANEL_LEFT", "PLANTING_TAB_LEFT", "applyPlantingDrawerVisibility(", "ID_PLANTING_RIGHT_COL"):
            check(s_marker in side_ui_src, f"Mbd2SideConfigUI 0.17.7 contract missing: {s_marker}")
        theme_src = (JAVA / "com" / "cmnh" / "curvymagic" / "client" / "CmnhModernUITheme.java").read_text(encoding="utf-8")
        check("ID_PLANTING_HINT" in theme_src and "normalizeHatchHintLabels(" in theme_src,
              "CmnhModernUITheme 0.17.7 contract missing planting_hatch_ui_hint exclusion")

        hatch_src = (JAVA / "com" / "cmnh" / "curvymagic" / "client" / "AdaptiveHatchRenderer.java").read_text(encoding="utf-8")
        check("resolveShellBlockIdForController(" in hatch_src and "CTRL_PRIMITIVE_KILN" in hatch_src and "CTRL_GLIMMER_NURSERY" in hatch_src,
              "AdaptiveHatchRenderer 10.4 contract missing 16-controller shell mapping")

        # P2-1 check: 16 controller active models have 5-pixel 5/15 emissive overlay & W2 activeLight == 12
        m23_js = (ROOT.parent / "kubejs" / "startup_scripts" / "m23_factory_multiblocks.js").read_text(encoding="utf-8")
        check('"title": "万魂熔铸祭坛",\n        "catalystLabel": "§5样锭",\n        "activeLight": 12,' in m23_js,
              "W2 activeLight must remain 12")
        models_dir = ROOT.parent / "kubejs" / "assets" / "cmnh" / "models" / "block"
        tex_dir = ROOT.parent / "kubejs" / "assets" / "cmnh" / "textures" / "block"
        for ctrl_name in (
            "deep_space_listening_station", "moon_rabbit_pounding_table", "solar_sail_weaving_mill",
            "starfire_stellar_furnace", "relic_appraisal_table", "peach_prefab_workshop",
            "heavy_oil_press", "bookwyrm_print_house", "spirit_casting_altar",
            "magnetic_precision_works", "astral_mana_tower", "starfire_primitive_kiln",
            "glimmer_nursery", "starlight_greenhouse", "medium_starlight_greenhouse",
            "large_starlight_greenhouse",
        ):
            am = json.loads((models_dir / f"{ctrl_name}_active.json").read_text(encoding="utf-8"))
            check(am.get("render_type") == "minecraft:cutout", f"{ctrl_name}_active missing cutout render_type")
            elems = am.get("elements", [])
            check(len(elems) == 2 and elems[1].get("light_emission") == 5,
                  f"{ctrl_name}_active missing 5/15 emissive overlay element")
            nf = elems[1].get("neoforge_data", {})
            check(nf.get("block_light") == 5 and nf.get("ambient_occlusion") is False,
                  f"{ctrl_name}_active missing neoforge_data block_light=5")
            em_rel = am["textures"]["emissive"].split(":", 1)[1].split("/", 1)[1]
            ew, eh, epx = read_png_rgba((tex_dir / f"{em_rel}.png").read_bytes())
            check((ew, eh) == (16, 16), f"{em_rel}.png must be 16x16")
            opaque_pixels = sum(1 for row in epx for p in row if p[3] > 0)
            check(opaque_pixels == 5, f"{em_rel}.png must have exact 5 emissive pixels, got {opaque_pixels}")
        print("10.4 multiblock aesthetics, FX spec SHA-256, 5px emissive models, square greenhouse & CropRenderer lock: OK")

        # 0.18.0 (11.2 / ABBA) Dimensional Ascension Station static contracts, assets & mixins
        m11_mixins = (
            "AdAstraRocketMixin",
            "AdAstraModUtilsMixin",
            "AdAstraPacketsMixin",
            "AdAstraNasaWorkbenchMixin",
            "VanillaPortalGuardMixin",
            "OrbitBelowWorldMixin",
        )
        cm_mixins_list = mixin_cfg.get("mixins", [])
        for mx in m11_mixins:
            check(mx in cm_mixins_list, f"curvy_magic.mixins.json missing 0.18.0 mixin {mx}")
            check(f"com/cmnh/curvymagic/mixin/{mx}.class" in names, f"jar missing 0.18.0 mixin class {mx}")
        plugin_src = (JAVA / "com" / "cmnh" / "curvymagic" / "mixin" / "CurvyMagicMixinPlugin.java").read_text(encoding="utf-8")
        for guarded_mx in ("AdAstraRocketMixin", "AdAstraModUtilsMixin", "AdAstraPacketsMixin", "AdAstraNasaWorkbenchMixin"):
            check(guarded_mx in plugin_src, f"CurvyMagicMixinPlugin missing ad_astra guard for {guarded_mx}")

        for asc_cls in (
            "com/cmnh/curvymagic/ascension/AscensionConstants.class",
            "com/cmnh/curvymagic/ascension/AscensionGeometry.class",
            "com/cmnh/curvymagic/ascension/AscensionLedgerData.class",
            "com/cmnh/curvymagic/ascension/AscensionItems.class",
            "com/cmnh/curvymagic/ascension/AscensionNetwork.class",
            "com/cmnh/curvymagic/ascension/AscensionStationService.class",
            "com/cmnh/curvymagic/ascension/AscensionFlightService.class",
            "com/cmnh/curvymagic/ascension/DimensionGateGuard.class",
            "com/cmnh/curvymagic/ascension/AscensionCommand.class",
            "com/cmnh/curvymagic/client/DimensionalRiftSpec.class",
            "com/cmnh/curvymagic/client/DimensionalRiftRenderer.class",
        ):
            check(asc_cls in names, f"missing 0.18.0 ascension class {asc_cls}")

        eye_names = (
            "eye_the_nether",
            "eye_the_end",
            "eye_moon",
            "eye_mars",
            "eye_venus",
            "eye_mercury",
            "eye_glacio",
        )
        for eye in eye_names:
            eye_png = f"assets/cmnh/textures/item/{eye}.png"
            check(eye_png in names, f"missing 0.18.1 eye texture {eye_png}")
            ew, eh, _ = read_png_rgba(archive.read(eye_png))
            check((ew, eh) == (16, 256), f"{eye_png} must be 16x256 animated strip, got {ew}x{eh}")
            eye_mcmeta_path = f"{eye_png}.mcmeta"
            check(eye_mcmeta_path in parsed, f"missing 0.18.1 eye mcmeta {eye_mcmeta_path}")
            eye_anim = parsed[eye_mcmeta_path].get("animation", {})
            check(
                eye_anim.get("frametime") == 3 and eye_anim.get("interpolate") is True,
                f"{eye_mcmeta_path} must set frametime==3 and interpolate==True, got {parsed[eye_mcmeta_path]}",
            )
            eye_model_path = f"assets/cmnh/models/item/{eye}.json"
            check(eye_model_path in parsed, f"missing 0.18.1 eye model {eye_model_path}")
            eye_model = parsed[eye_model_path]
            check(
                eye_model.get("parent") == "minecraft:item/generated"
                and eye_model.get("textures", {}).get("layer0") == f"cmnh:item/{eye}",
                f"{eye_model_path} malformed: {eye_model}",
            )

        cmnh_lang_en = parsed.get("assets/cmnh/lang/en_us.json")
        cmnh_lang_zh = parsed.get("assets/cmnh/lang/zh_cn.json")
        check(isinstance(cmnh_lang_en, dict) and isinstance(cmnh_lang_zh, dict),
              "assets/cmnh/lang/{en_us,zh_cn}.json missing from jar")
        check(cmnh_lang_en.keys() == cmnh_lang_zh.keys(),
              "assets/cmnh/lang en_us and zh_cn keys differ")
        for req_cmnh_key in (
            "block.cmnh.dimensional_ascension_station",
            "cmnh.dimensional_ascension_station",
            "death.attack.cmnh.dimensional_rift",
            "death.attack.cmnh.dimensional_rift_breach",
            *(f"item.cmnh.{e}" for e in eye_names),
        ):
            check(cmnh_lang_en.get(req_cmnh_key) and cmnh_lang_zh.get(req_cmnh_key),
                  f"assets/cmnh/lang missing non-empty key {req_cmnh_key}")

        # 0.19.0 (11.3 R7) Damage types, tags & RocketShieldRenderer verification
        for dt_path in (
            "data/cmnh/damage_type/dimensional_rift.json",
            "data/cmnh/damage_type/dimensional_rift_breach.json",
        ):
            check(dt_path in parsed, f"missing 0.19.0 damage type {dt_path}")
        for tag_path in (
            "data/minecraft/tags/damage_type/bypasses_armor.json",
            "data/minecraft/tags/damage_type/bypasses_enchantments.json",
            "data/minecraft/tags/damage_type/bypasses_effects.json",
            "data/minecraft/tags/damage_type/bypasses_resistance.json",
        ):
            tag_obj = parsed.get(tag_path)
            check(isinstance(tag_obj, dict)
                  and "cmnh:dimensional_rift" in tag_obj.get("values", [])
                  and "cmnh:dimensional_rift_breach" in tag_obj.get("values", []),
                  f"0.19.0 damage type tag {tag_path} missing required values")
        invul_tag = parsed.get("data/minecraft/tags/damage_type/bypasses_invulnerability.json")
        check(isinstance(invul_tag, dict)
              and invul_tag.get("values") == ["cmnh:dimensional_rift_breach"]
              and "cmnh:dimensional_rift" not in invul_tag.get("values", []),
              f"bypasses_invulnerability.json must contain ONLY cmnh:dimensional_rift_breach, got {invul_tag}")
        check("com/cmnh/curvymagic/client/RocketShieldRenderer.class" in names,
              "missing com/cmnh/curvymagic/client/RocketShieldRenderer.class in jar")

        # 0.19.5 Rift void space overlays (7 x 16x16 crisp RGBA) & 3D block planet nets (5 x 64x48 RGBA)
        for void_key in ("nether", "end", "moon", "mars", "venus", "mercury", "glacio"):
            void_png = f"assets/cmnh/textures/effect/rift_void_{void_key}.png"
            check(void_png in names, f"missing 0.19.5 space overlay texture {void_png}")
            vw, vh, _ = read_png_rgba(archive.read(void_png))
            check((vw, vh) == (16, 16), f"{void_png} must be 16x16 RGBA PNG, got {vw}x{vh}")
        for planet_key in ("moon", "mars", "venus", "mercury", "glacio"):
            planet_png = f"assets/cmnh/textures/effect/rift_planet_{planet_key}.png"
            check(planet_png in names, f"missing 0.19.5 planet texture {planet_png}")
            pw, ph, _ = read_png_rgba(archive.read(planet_png))
            check((pw, ph) == (64, 48), f"{planet_png} must be 64x48 RGBA PNG, got {pw}x{ph}")

        rift_fx_path = "assets/cmnh/dimensional_rift_effects.json"
        check(rift_fx_path in names, f"missing embedded {rift_fx_path}")
        rift_fx_sha = hashlib.sha256(archive.read(rift_fx_path)).hexdigest()
        expected_rift_fx_sha = "4f4fa68eca4c15fc87bcfe12b1b55cc285581ceb0f06a4d9bbf4c7a79322bfcc"
        check(rift_fx_sha == expected_rift_fx_sha,
              f"embedded {rift_fx_path} SHA-256 mismatch: {rift_fx_sha} != {expected_rift_fx_sha}")

        bp_path = "assets/cmnh/dimensional_ascension_blueprint.json"
        check(bp_path in names, f"missing embedded {bp_path}")
        bp_sha = hashlib.sha256(archive.read(bp_path)).hexdigest()
        expected_bp_sha = "8ae04bf6727b061487b05bb345d0821498490e40327a8b801602a0c3d5837f03"
        check(bp_sha == expected_bp_sha,
              f"embedded {bp_path} SHA-256 mismatch: {bp_sha} != {expected_bp_sha}")

        check("CTRL_DIMENSIONAL_ASCENSION" in hatch_src
              and '"dimensional_ascension_station"' in hatch_src
              and "BLK_POLISHED_DEEPSLATE" in hatch_src,
              "AdaptiveHatchRenderer 0.18.0 contract missing cmnh:dimensional_ascension_station mapping")

        das_ctrl = "dimensional_ascension_station"
        for face_suffix in ("front", "front_active", "back", "side", "top", "bottom"):
            das_tex = tex_dir / f"{das_ctrl}_{face_suffix}.png"
            check(das_tex.is_file(), f"missing controller texture {das_tex}")
            dw, dh, _ = read_png_rgba(das_tex.read_bytes())
            check((dw, dh) == (16, 16), f"{das_tex.name} must be 16x16, got {dw}x{dh}")
        das_em_tex = tex_dir / f"{das_ctrl}_front_emissive.png"
        check(das_em_tex.is_file(), f"missing controller emissive texture {das_em_tex}")
        dew, deh, depx = read_png_rgba(das_em_tex.read_bytes())
        check((dew, deh) == (16, 16), f"{das_em_tex.name} must be 16x16, got {dew}x{deh}")
        das_opaque = sum(1 for row in depx for p in row if p[3] > 0)
        check(das_opaque == 5, f"{das_em_tex.name} must have exact 5 emissive pixels, got {das_opaque}")

        das_idle = json.loads((models_dir / f"{das_ctrl}.json").read_text(encoding="utf-8"))
        check(das_idle.get("parent") == "minecraft:block/cube", f"{das_ctrl}.json must use minecraft:block/cube")
        das_active = json.loads((models_dir / f"{das_ctrl}_active.json").read_text(encoding="utf-8"))
        check(das_active.get("render_type") == "minecraft:cutout", f"{das_ctrl}_active missing cutout render_type")
        das_elems = das_active.get("elements", [])
        check(len(das_elems) == 2 and das_elems[1].get("light_emission") == 5,
              f"{das_ctrl}_active missing 5/15 emissive overlay element")
        das_nf = das_elems[1].get("neoforge_data", {})
        check(das_nf.get("block_light") == 5 and das_nf.get("ambient_occlusion") is False,
              f"{das_ctrl}_active missing neoforge_data block_light=5")
        print("0.19.10 (11.3 R7+ & Plan A Multi-Dim L2 / W4 Diag Priority) Ascension mixins, 7 animated 16x256 eyes + mcmeta, 12 crisp rift void(16x16)/planet(64x48) textures, cmnh lang + death msgs, 11.3 damage types/tags, RocketShieldRenderer, blueprint/rift SHA-256, hatch map & station textures: OK")

    print("PASS: jar contents are structurally consistent")


if __name__ == "__main__":
    main()

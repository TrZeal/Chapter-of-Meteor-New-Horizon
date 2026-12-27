"""Static integrity checks for the standalone CMNHcore 0.11.2 jar (pure Python, zero external deps)."""
import hashlib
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

        # Registered item set: exact 19 items (authority_drive and single-block authority_port retired)
        registry = (JAVA / "dev" / "simcreative" / "ModRegistry.java").read_text(encoding="utf-8")
        item_ids = {i for i in re.findall(r'ITEMS\.register\(\s*"([a-z0-9_]+)"', registry)
                    if not i.endswith("_")}
        for tier in range(1, 6):
            item_ids.add(f"general_disk_{tier}")
        item_ids.update(re.findall(r'module\(\s*"([a-z0-9_]+)"', registry))
        expected_items = {
            "ability_unit", "authority_terminal",
            "binding_card", "creative_unit", "general_disk_1", "general_disk_2",
            "general_disk_3", "general_disk_4", "general_disk_5",
            "module_flight", "module_invulnerable", "module_satiety",
            "module_instant_mine", "module_armament", "module_purity",
            "module_revival", "module_insight", "module_voidstep",
            "postdoc_certificate",
        }
        check(item_ids == expected_items, f"expected 19 items, derived {sorted(item_ids)}")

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
            "public static int serverTick(",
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
            r'"((?:itemGroup|menu|gui|message|commands|ability|block|item|tooltip)\.simcreative(?:\.[a-z0-9_]+)*)"')
        for java_file in JAVA.rglob("*.java"):
            used_keys.update(key_pattern.findall(java_file.read_text(encoding="utf-8")))
        missing_keys = sorted(k for k in used_keys if k not in lang_en)
        check(not missing_keys, f"source keys missing from language files: {missing_keys}")
        print(f"language: {len(lang_en)} keys per locale, {len(used_keys)} source literals matched")

        # Postdoc certificate PNG check
        pw, ph, _ = read_png_rgba(archive.read("assets/simcreative/textures/item/postdoc_certificate.png"))
        check((pw, ph) == (512, 512), f"postdoc_certificate.png must be 512x512, got {pw}x{ph}")

        # Advancements
        advancement_dir = "data/simcreative/advancement/"
        master_adv = parsed[advancement_dir + "master_creator.json"]
        master_criteria = master_adv["criteria"]
        check(len(master_criteria) == len(item_ids),
              f"master_creator criteria count {len(master_criteria)} != {len(item_ids)}")
        check(len(master_adv.get("requirements", [])) == len(item_ids),
              "master_creator must require every item in separate CNF clauses")
        seven_adv = parsed[advancement_dir + "seven_authorities.json"]
        check(len(seven_adv["criteria"]) == 9 and len(seven_adv.get("requirements", [])) == 9,
              "seven_authorities (Nine Authorities United) must require all 9 Authority Cards")
        tier_v_adv = parsed[advancement_dir + "resource_tier_v.json"]
        check(len(tier_v_adv["criteria"]) == 5 and len(tier_v_adv.get("requirements", [])) == 5,
              "resource_tier_v must require all 5 Creative Resource Units")

        # TOML metadata
        toml = archive.read("META-INF/neoforge.mods.toml").decode("utf-8")
        check('modId="simcreative"' in toml, "modId missing in TOML")
        check('version="0.11.3"' in toml, "TOML version must be 0.11.3")
        check('modId="ae2"' not in toml, "ae2 dependency must be removed from TOML")
        check('modId="avaritia"' in toml, "avaritia dependency missing in TOML")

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

    print("PASS: jar contents are structurally consistent")


if __name__ == "__main__":
    main()

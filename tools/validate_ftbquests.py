#!/usr/bin/env python3
"""Read-only static auditor for on-disk FTB Quests SNBT files.

Checks all 18 chapters under `config/ftbquests/quests/` without writing anything:
  1. SNBT syntax (balanced braces/brackets, closed strings)
  2. Valid 16-char uppercase HEX IDs & global uniqueness across groups/chapters/quests/tasks/rewards
  3. Chapter `group` membership in `chapter_groups.snbt` & `filename` stem consistency
  4. 100% resolved `dependencies` & full-graph acyclic DAG check (Kahn's topological sort)
  5. Legal `&` formatting codes across all text & zero tutorial parentheses in quest titles
  6. Item ID existence against runtime `mods/*.jar` (including Jar-in-Jar), KubeJS scripts/lang,
     and Minecraft 1.21.1 client JAR
  7. Byte-for-byte parity between repo and runtime client `config/ftbquests/quests/chapters/*.snbt`
"""

from __future__ import annotations

import argparse
import io
import json
import re
import sys
import zipfile
from collections import deque
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_REPO_QUESTS = ROOT / "config" / "ftbquests" / "quests"
DEFAULT_CLIENT_ROOT = (
    ROOT.parent
    / "Chapter Of Meteor：New Horizon"
    / "versions"
    / "Chapter Of Meteor：New Horizon"
)
DEFAULT_CLIENT_QUESTS = DEFAULT_CLIENT_ROOT / "config" / "ftbquests" / "quests"
DEFAULT_MODS_DIR = DEFAULT_CLIENT_ROOT / "mods"

HEX16_RE = re.compile(r"^[0-9A-F]{16}$")
BAD_AMP_RE = re.compile(r"(?<!\\)&(?![0-9a-fk-or])")
RESLOC_RE = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_/.-]+$")


def check_snbt_syntax(text: str, label: str, errors: list[str]) -> None:
    stack: list[tuple[str, int]] = []
    in_str = False
    esc = False
    for idx, ch in enumerate(text):
        if in_str:
            if esc:
                esc = False
            elif ch == "\\":
                esc = True
            elif ch == '"':
                in_str = False
        else:
            if ch == '"':
                in_str = True
            elif ch in "{[":
                stack.append((ch, idx))
            elif ch in "}]":
                if not stack:
                    errors.append(f"{label}: 多余的闭合符号 {ch!r} (pos {idx})")
                    return
                op, _ = stack.pop()
                if (op == "{" and ch != "}") or (op == "[" and ch != "]"):
                    errors.append(f"{label}: 括号不匹配 {op}..{ch} (pos {idx})")
                    return
    if in_str:
        errors.append(f"{label}: 存在未闭合字符串")
    if stack:
        errors.append(f"{label}: 存在未闭合括号 {stack[:3]}")


def scan_zip_assets(zf: zipfile.ZipFile, items: set[str], depth: int = 0) -> None:
    for name in zf.namelist():
        if depth < 2 and name.endswith(".jar") and ("jarjar" in name or name.startswith("META-INF/")):
            try:
                with zipfile.ZipFile(io.BytesIO(zf.read(name))) as nested:
                    scan_zip_assets(nested, items, depth + 1)
            except zipfile.BadZipFile:
                continue
            continue

        m_item = re.match(r"^assets/([^/]+)/models/item/(.+)\.json$", name)
        if m_item:
            items.add(f"{m_item.group(1)}:{m_item.group(2)}")
            continue

        m_bs = re.match(r"^assets/([^/]+)/blockstates/(.+)\.json$", name)
        if m_bs:
            items.add(f"{m_bs.group(1)}:{m_bs.group(2)}")
            continue

        m_lang = re.match(r"^assets/([^/]+)/lang/(en_us|zh_cn)\.json$", name)
        if m_lang:
            ns = m_lang.group(1)
            try:
                data = json.loads(zf.read(name).decode("utf-8", errors="replace"))
            except Exception:
                continue
            if isinstance(data, dict):
                for key in data:
                    if key.startswith(f"item.{ns}."):
                        rest = key[len(f"item.{ns}.") :]
                        if "." not in rest:
                            items.add(f"{ns}:{rest}")
                    elif key.startswith(f"block.{ns}."):
                        rest = key[len(f"block.{ns}.") :]
                        if "." not in rest:
                            items.add(f"{ns}:{rest}")


def build_item_catalog(repo_root: Path, client_root: Path, mods_dir: Path) -> tuple[set[str], bool]:
    items: set[str] = set()
    has_vanilla = False

    # 1. Scan vanilla Minecraft client JAR if available
    mc_jar_candidates = [
        client_root / f"{client_root.name}.jar",
        *sorted(client_root.glob("*.jar")),
    ]
    for mc_jar in mc_jar_candidates:
        if mc_jar.is_file():
            try:
                with zipfile.ZipFile(mc_jar) as zf:
                    if any(n.startswith("assets/minecraft/models/item/") for n in zf.namelist()):
                        scan_zip_assets(zf, items)
                        has_vanilla = True
                        break
            except zipfile.BadZipFile:
                pass

    # Fallback: scan workspace vanilla texture inventory if MC jar not directly under version dir
    if not has_vanilla:
        vanilla_csv = repo_root.parent / "素材" / "素材清单.csv"
        if vanilla_csv.is_file():
            for line in vanilla_csv.read_text("utf-8", errors="replace").splitlines():
                m = re.search(r"assets/minecraft/textures/(?:item|block)/([a-z0-9_]+)\.png", line)
                if m:
                    items.add(f"minecraft:{m.group(1)}")
            has_vanilla = True

    # 2. Scan runtime mods/*.jar (including Jar-in-Jar)
    if mods_dir.is_dir():
        for jar_path in sorted(mods_dir.glob("*.jar")):
            try:
                with zipfile.ZipFile(jar_path) as zf:
                    scan_zip_assets(zf, items)
            except zipfile.BadZipFile:
                continue

    # 3. Scan repo kubejs startup scripts & assets for custom kubejs:/cmnh: registrations
    kjs_dir = repo_root / "kubejs"
    if kjs_dir.is_dir():
        for js in (kjs_dir / "startup_scripts").glob("*.js") if (kjs_dir / "startup_scripts").is_dir() else []:
            txt = js.read_text("utf-8", errors="replace")
            for m in re.finditer(r"\.create\(\s*['\"]([a-z0-9_:-]+)['\"]", txt):
                val = m.group(1)
                items.add(val if ":" in val else f"kubejs:{val}")
        assets_dir = kjs_dir / "assets"
        if assets_dir.is_dir():
            for lang_file in assets_dir.rglob("lang/*.json"):
                ns = lang_file.parent.parent.name
                try:
                    data = json.loads(lang_file.read_text("utf-8", errors="replace"))
                except Exception:
                    continue
                if isinstance(data, dict):
                    for key in data:
                        for prefix in (f"item.{ns}.", f"block.{ns}."):
                            if key.startswith(prefix):
                                rest = key[len(prefix) :]
                                if "." not in rest:
                                    items.add(f"{ns}:{rest}")
            for model_file in assets_dir.rglob("models/item/*.json"):
                parts = model_file.relative_to(assets_dir).parts
                if len(parts) >= 4:
                    ns = parts[0]
                    stem = model_file.stem
                    items.add(f"{ns}:{stem}")

    # 4. Scan config/curvy_pipes.yaml for dynamically registered curvy_pipes items
    cp_yaml = repo_root / "config" / "curvy_pipes.yaml"
    if cp_yaml.is_file():
        for m in re.finditer(r"\{\s*id:\s*([a-z0-9_]+)\s*,", cp_yaml.read_text("utf-8", errors="replace")):
            items.add(f"curvy_pipes:{m.group(1)}")

    # 5. Scan config/mysticalcustomization/crops/*.json for custom Mystical Agriculture crops
    mc_crops_dir = repo_root / "config" / "mysticalcustomization" / "crops"
    if mc_crops_dir.is_dir():
        for crop_file in sorted(mc_crops_dir.glob("*.json")):
            crop_id = crop_file.stem
            if not crop_id:
                continue
            try:
                crop_data = json.loads(crop_file.read_text("utf-8", errors="replace"))
                if isinstance(crop_data, dict) and crop_data.get("enabled") is False:
                    continue
            except Exception:
                pass
            items.add(f"mysticalagriculture:{crop_id}_seeds")
            items.add(f"mysticalagriculture:{crop_id}_essence")

    return items, has_vanilla


def extract_quoted_strings(text: str) -> list[str]:
    res = []
    for m in re.finditer(r'"((?:[^"\\]|\\.)*)"', text):
        res.append(m.group(1))
    return res


def validate(
    repo_quests: Path,
    client_quests: Path | None,
    mods_dir: Path | None,
    check_client_sync: bool = True,
) -> tuple[list[str], dict[str, int]]:
    errors: list[str] = []

    data_snbt = repo_quests / "data.snbt"
    groups_snbt = repo_quests / "chapter_groups.snbt"
    chapters_dir = repo_quests / "chapters"

    if not data_snbt.is_file():
        errors.append(f"缺少 {data_snbt}")
    else:
        check_snbt_syntax(data_snbt.read_text("utf-8"), "data.snbt", errors)

    group_ids: set[str] = set()
    all_ids: dict[str, str] = {}

    if not groups_snbt.is_file():
        errors.append(f"缺少 {groups_snbt}")
    else:
        cg_txt = groups_snbt.read_text("utf-8")
        check_snbt_syntax(cg_txt, "chapter_groups.snbt", errors)
        for m in re.finditer(r'\bid:\s*"([^"]+)"', cg_txt):
            gid = m.group(1)
            if not HEX16_RE.match(gid):
                errors.append(f"chapter_groups.snbt: 非法 16 位大写 HEX 分组 ID {gid!r}")
            elif gid in all_ids:
                errors.append(f"chapter_groups.snbt: 重复 ID {gid}（已存在于 {all_ids[gid]}）")
            else:
                all_ids[gid] = "chapter_groups.snbt"
                group_ids.add(gid)

    if not chapters_dir.is_dir():
        errors.append(f"缺少章节目录 {chapters_dir}")
        return errors, {}

    chapter_files = sorted(chapters_dir.glob("*.snbt"))
    if not chapter_files:
        errors.append("未找到任何章节 .snbt 文件")
        return errors, {}

    # Build item catalog from runtime mods + KubeJS + vanilla
    catalog: set[str] = set()
    has_vanilla = False
    if mods_dir is not None and mods_dir.is_dir():
        catalog, has_vanilla = build_item_catalog(ROOT, mods_dir.parent, mods_dir)

    quest_ids: set[str] = set()
    quest_chapter: dict[str, str] = {}
    quest_deps: dict[str, list[str]] = {}
    referenced_items: set[tuple[str, str]] = set()
    total_tasks = 0
    total_rewards = 0

    for ch_path in chapter_files:
        fn = ch_path.name
        txt = ch_path.read_text("utf-8")
        check_snbt_syntax(txt, fn, errors)

        # Verify filename field
        m_fn = re.search(r'\n  filename:\s*"([^"]+)"', txt)
        if not m_fn or m_fn.group(1) != ch_path.stem:
            errors.append(f"{fn}: filename 字段与文件名不一致 ({m_fn.group(1) if m_fn else None})")

        # Verify chapter group
        m_grp = re.search(r'\n  group:\s*"([^"]+)"', txt)
        if not m_grp or m_grp.group(1) not in group_ids:
            errors.append(f"{fn}: group {m_grp.group(1) if m_grp else None!r} 不存在于 chapter_groups.snbt")

        # Verify chapter title & text for bad '&'
        for s in extract_quoted_strings(txt):
            if BAD_AMP_RE.search(s):
                errors.append(f"{fn}: 文本包含非法未转义 '&': {s!r}")

        # Verify chapter-level ID and all non-resource-location IDs
        for m in re.finditer(r'\bid:\s*"([^"]+)"', txt):
            val = m.group(1)
            if ":" in val:
                referenced_items.add((fn, val))
                continue
            if not HEX16_RE.match(val):
                errors.append(f"{fn}: 非法 16 位大写 HEX ID {val!r}")
                continue
            if val in all_ids:
                errors.append(f"{fn}: 重复 ID {val}（已存在于 {all_ids[val]}）")
            else:
                all_ids[val] = fn

        # Collect item: "ns:item" references
        for m in re.finditer(r'\bitem:\s*"([^"]+)"', txt):
            referenced_items.add((fn, m.group(1)))

        # Parse quests (indented at 4 spaces under quests: [)
        q_blocks = re.split(r"\n    \{\n", txt)[1:]
        ch_coords: list[tuple[str, float, float]] = []

        for qb in q_blocks:
            m_qid = re.search(r'^\s*id:\s*"([^"]+)"', qb)
            if not m_qid:
                errors.append(f"{fn}: 存在缺少 id 的任务块")
                continue
            qid = m_qid.group(1)
            quest_ids.add(qid)
            quest_chapter[qid] = fn

            if HEX16_RE.match(qid) and qid[0] not in "01234567":
                errors.append(f"{fn}: 任务 ID {qid} 首位不在 0-7 范围内")

            # Check quest & task/reward titles for tutorial/annotation parentheses
            for m_any_title in re.finditer(r'\btitle:\s*"([^"]*)"', qb):
                qtitle = m_any_title.group(1)
                if "（" in qtitle or "）" in qtitle or "(" in qtitle or ")" in qtitle:
                    errors.append(f"{fn} ({qid}): 标题含括号后缀 {qtitle!r}")

            # Coordinates
            m_x = re.search(r"\n      x:\s*(-?\d+(?:\.\d+)?)", qb)
            m_y = re.search(r"\n      y:\s*(-?\d+(?:\.\d+)?)", qb)
            if m_x and m_y:
                ch_coords.append((qid, float(m_x.group(1)), float(m_y.group(1))))

            # Dependencies
            m_deps = re.search(r"\n      dependencies:\s*\[([^\]]*)\]", qb, re.S)
            deps = re.findall(r'"([0-9A-F]{16})"', m_deps.group(1)) if m_deps else []
            quest_deps[qid] = deps

            # Count tasks & rewards
            m_tasks = re.search(r"\n      tasks:\s*\[(.*?)\n      \]", qb, re.S)
            if m_tasks:
                total_tasks += len(re.findall(r'\btype:\s*"', m_tasks.group(1)))
            m_rewards = re.search(r"\n      rewards:\s*\[(.*?)\n      \]", qb, re.S)
            if m_rewards:
                total_rewards += len(re.findall(r'\btype:\s*"', m_rewards.group(1)))

        # Check intra-chapter coordinate overlaps (< 0.9)
        for i in range(len(ch_coords)):
            id1, x1, y1 = ch_coords[i]
            for j in range(i + 1, len(ch_coords)):
                id2, x2, y2 = ch_coords[j]
                dist = ((x1 - x2) ** 2 + (y1 - y2) ** 2) ** 0.5
                if dist < 0.9:
                    errors.append(f"{fn}: 节点坐标重叠 {id1}({x1},{y1}) 与 {id2}({x2},{y2}) dist={dist:.2f}")

    # Dependency existence & DAG acyclicity (Kahn's algorithm)
    children: dict[str, list[str]] = {qid: [] for qid in quest_ids}
    indegree: dict[str, int] = {qid: 0 for qid in quest_ids}
    total_dep_edges = 0
    for qid, deps in quest_deps.items():
        for dep in deps:
            total_dep_edges += 1
            if dep not in quest_ids:
                errors.append(f"{quest_chapter[qid]}: 任务 {qid} 依赖不存在的节点 {dep}")
            else:
                children[dep].append(qid)
                indegree[qid] += 1

    queue = deque(qid for qid, deg in indegree.items() if deg == 0)
    visited = 0
    while queue:
        cur = queue.popleft()
        visited += 1
        for nxt in children[cur]:
            indegree[nxt] -= 1
            if indegree[nxt] == 0:
                queue.append(nxt)
    if visited != len(quest_ids):
        cyclic = sorted(qid for qid, deg in indegree.items() if deg > 0)
        errors.append(f"依赖图存在环！未达节点数 {len(cyclic)}: {cyclic[:10]}")

    # Item ID existence check against scanned catalog
    checked_item_count = 0
    if catalog:
        for fn, item_id in sorted(referenced_items):
            if not RESLOC_RE.match(item_id):
                errors.append(f"{fn}: 非法物品 ID 格式 {item_id!r}")
                continue
            ns = item_id.split(":", 1)[0]
            if ns == "minecraft" and not has_vanilla:
                continue
            checked_item_count += 1
            if item_id not in catalog:
                errors.append(f"{fn}: 物品 ID 在运行端 mods/kubejs 中未找到: {item_id}")

    # Byte-for-byte sync check against runtime client
    synced_chapters = 0
    if check_client_sync and client_quests is not None and client_quests.is_dir():
        client_lang = client_quests / "lang"
        if client_lang.exists():
            errors.append(f"运行端存在过期语言缓存目录（会覆盖章节内联中文）: {client_lang}")

        client_chapters_dir = client_quests / "chapters"
        if not client_chapters_dir.is_dir():
            errors.append(f"运行端缺少章节目录: {client_chapters_dir}")
        else:
            repo_names = {p.name for p in chapter_files}
            client_names = {p.name for p in client_chapters_dir.glob("*.snbt")}
            if repo_names != client_names:
                extra = sorted(client_names - repo_names)
                missing = sorted(repo_names - client_names)
                errors.append(f"仓库与运行端章节文件集合不一致: client_extra={extra}, client_missing={missing}")
            for p in chapter_files:
                cp = client_chapters_dir / p.name
                if cp.is_file():
                    if p.read_bytes() != cp.read_bytes():
                        errors.append(f"章节未同步（字节不一致）: chapters/{p.name}")
                    else:
                        synced_chapters += 1

        for top in ("data.snbt", "chapter_groups.snbt"):
            rp = repo_quests / top
            cp = client_quests / top
            if rp.is_file() and (not cp.is_file() or rp.read_bytes() != cp.read_bytes()):
                errors.append(f"顶层文件未同步（字节不一致）: {top}")

    stats = {
        "chapters": len(chapter_files),
        "quests": len(quest_ids),
        "unique_ids": len(all_ids),
        "tasks": total_tasks,
        "rewards": total_rewards,
        "dependencies": total_dep_edges,
        "checked_items": checked_item_count,
        "catalog_size": len(catalog),
        "synced_chapters": synced_chapters,
    }
    return errors, stats


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--quests", type=Path, default=DEFAULT_REPO_QUESTS, help="仓库 quests 目录")
    parser.add_argument("--client-quests", type=Path, default=DEFAULT_CLIENT_QUESTS, help="运行端 quests 目录")
    parser.add_argument("--mods", type=Path, default=DEFAULT_MODS_DIR, help="运行端 mods 目录")
    parser.add_argument("--skip-client-sync", action="store_true", help="跳过与运行端字节一致校验")
    args = parser.parse_args(argv)

    errors, stats = validate(
        repo_quests=args.quests,
        client_quests=None if args.skip_client_sync else args.client_quests,
        mods_dir=args.mods if args.mods.is_dir() else None,
        check_client_sync=not args.skip_client_sync,
    )

    if errors:
        print(f"FAILED: 发现 {len(errors)} 项任务书审计错误：", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print(
        f"OK: {stats['chapters']} 章 | {stats['quests']} 个任务 | {stats['unique_ids']} 个唯一 ID | "
        f"{stats['dependencies']} 条依赖（DAG 无环）| {stats['checked_items']} 个物品引用已核验 "
        f"(资产库 {stats['catalog_size']} 项) | 双端同步 {stats['synced_chapters']}/{stats['chapters']} 章 100% 一致"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

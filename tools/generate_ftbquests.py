#!/usr/bin/env python3
"""Generate the eight-chapter FTB Quests campaign (ATM10-style connected quest graphs).

Quest data lives in ftbq_ch1.py ... ftbq_ch8.py. Layout is produced by the
layered branch/convergence engine in ftbq_core.py: every chapter is one
connected graph with a single root, hubs fan out into parallel branches that
reconverge on the next hub, and optional tips sit beside the quest they explain.

Usage:
    python tools/generate_ftbquests.py
    python tools/generate_ftbquests.py --check
    python tools/generate_ftbquests.py --out <dir>
"""

from __future__ import annotations

import argparse
import re
import shutil
import sys
from pathlib import Path

from ftbq_core import (
    LABEL_OVERRIDES,
    NAMES,
    Float,
    ROOT,
    _used_ids,
    layout_chapter,
    make_id,
    resolve_dependencies,
    snbt,
    write_file,
)
from ftbq_s1 import build_s1
from ftbq_s2 import build_s2
from ftbq_s3 import build_s3
from ftbq_s4 import build_s4
from ftbq_s5 import build_s5
from ftbq_ch10 import build_ch10
from ftbq_ch11_pnc import build_ch11
from ftbq_ch5 import build_ch5
from ftbq_ch7a import build_ch7a
from ftbq_ch7b import build_ch7b
from ftbq_ch7c import build_ch7c

DEFAULT_OUT = ROOT / "config" / "ftbquests" / "quests"

EXPECTED_COUNTS = {
    "s1": 18,
    "s2": 23,
    "s3": 24,
    "s4": 24,
    "s5": 13,
    "ch10": 26,
    "ch11": 14,
    "ch5": 37,
    "ch7a": 13,
    "ch7b": 11,
    "ch7c": 24,
}

# Counts in the in-game display order (order_index 0..10).
DISPLAY_ORDER = [
    "s1", "s2", "s3", "s4", "s5",
    "ch10", "ch11", "ch5",
    "ch7a", "ch7b", "ch7c",
]

# Big chapters (FTB Quests chapter groups): 5 stage-driven main chapters + 6 optional side chapters.
CHAPTER_GROUPS = [
    ("main", "主线任务", ["s1", "s2", "s3", "s4", "s5"]),
    ("tech", "科技支线", ["ch10", "ch11", "ch5"]),
    ("magic", "魔法与探索", ["ch7a", "ch7b", "ch7c"]),
]


def chapter_group_id(code: str) -> str:
    return make_id("chapter_group", code, "root")


def build_chapters() -> list:
    chapters = [
        build_s1(), build_s2(), build_s3(), build_s4(), build_s5(),
        build_ch10(), build_ch11(), build_ch5(),
        build_ch7a(), build_ch7b(), build_ch7c(),
    ]
    by_code = {chapter.code: chapter for chapter in chapters}
    grouped = {}
    for group_code, group_title, codes in CHAPTER_GROUPS:
        for chapter_code in codes:
            if chapter_code in grouped:
                raise AssertionError(f"{chapter_code} appears in two chapter groups")
            grouped[chapter_code] = group_code
    for chapter in chapters:
        if chapter.code not in grouped:
            raise AssertionError(f"{chapter.code} is not assigned to a chapter group")
        chapter.group_code = grouped[chapter.code]
        chapter.group_id = chapter_group_id(chapter.group_code)
    for code, expected in EXPECTED_COUNTS.items():
        actual = len(by_code[code].nodes)
        if actual != expected:
            raise AssertionError(f"{code}: expected {expected} quests, got {actual}")
    resolve_dependencies(chapters)
    for chapter in chapters:
        layout_chapter(chapter)
    used = {node.id for chapter in chapters for node in chapter.nodes}
    if len(used) != sum(len(chapter.nodes) for chapter in chapters):
        raise AssertionError("duplicate quest IDs detected")
    bad_amp = re.compile(r"(?<!\\)&(?![0-9a-fk-or])")
    for chapter in chapters:
        for field_name, text in [("title", chapter.title), *[(f"desc[{i}]", line) for i, line in enumerate(chapter.desc)]]:
            if bad_amp.search(text):
                raise AssertionError(f"{chapter.code}/{field_name}: unescaped '&' in FTBQ text: {text!r}")
        for node in chapter.nodes:
            for field_name, text in [("title", node.title), ("check", node.check or ""), *[(f"desc[{i}]", line) for i, line in enumerate(node.desc)]]:
                if bad_amp.search(text):
                    raise AssertionError(f"{chapter.code}/{node.key}/{field_name}: unescaped '&' in FTBQ text: {text!r}")
            for item_id in node.items:
                if item_id not in NAMES and item_id not in LABEL_OVERRIDES:
                    raise AssertionError(f"{chapter.code}/{node.key}: item {item_id} not present in item catalogue")
    all_nodes = [node for chapter in chapters for node in chapter.nodes]
    by_id = {node.id: node for node in all_nodes}
    roots = [node for node in all_nodes if not node.dep_ids]
    if len(roots) != 1:
        raise AssertionError(f"campaign must have one global root, got {[(n.chapter, n.key) for n in roots]}")
    children = {node.id: [] for node in all_nodes}
    indegree = {node.id: len(node.dep_ids) for node in all_nodes}
    for node in all_nodes:
        for dep in node.dep_ids:
            if dep not in by_id:
                raise AssertionError(f"unresolved dependency {dep} on {node.chapter}/{node.key}")
            children[dep].append(node.id)
    queue = [node.id for node in all_nodes if indegree[node.id] == 0]
    visited = 0
    while queue:
        current = queue.pop()
        visited += 1
        for child in children[current]:
            indegree[child] -= 1
            if indegree[child] == 0:
                queue.append(child)
    if visited != len(all_nodes):
        raise AssertionError(f"campaign is disconnected or cyclic: reached {visited}/{len(all_nodes)}")
    return chapters


def attrs(chapters: list) -> list[dict]:
    rows = []
    for chapter in chapters:
        main = [node for node in chapter.nodes if node.tip_of is None]
        tips = [node for node in chapter.nodes if node.tip_of is not None]
        edges = sum(len([dep for dep in node.dep_ids]) for node in chapter.nodes)
        hubs = sum(1 for node in main if node.size and node.size >= 1.6)
        rows.append(
            {
                "code": chapter.code,
                "filename": chapter.filename,
                "title": chapter.title,
                "order": chapter.order_index,
                "optional": chapter.optional,
                "quests": len(chapter.nodes),
                "main": len(main),
                "tips": len(tips),
                "edges": edges,
                "hubs": hubs,
                "root": main[0].title,
                "x_range": (min(n.x for n in chapter.nodes), max(n.x for n in chapter.nodes)),
                "y_range": (min(n.y for n in chapter.nodes), max(n.y for n in chapter.nodes)),
            }
        )
    return rows


def readme_text(chapters: list) -> str:
    rows = sorted(attrs(chapters), key=lambda row: row["order"])
    total = sum(row["quests"] for row in rows)
    lines = [
        "Generated by `tools/generate_ftbquests.py` inside the Chapter of Meteor: New Horizon repository.",
        "",
        "Do not edit these SNBT files by hand. Edit `tools/ftbq_core.py` and `tools/ftbq_ch*.py`, then re-run the generator.",
        "Quest object IDs are deterministic hashes of chapter/node keys, so wording and layout changes keep player progress.",
        "",
        "Layout: ATM10-style connected quest graphs. Each chapter has one root; tech branches fan out from hubs",
        "and reconverge on later hubs; side tips are optional and attached to the quest they explain.",
        "",
        "Display order and counts:",
    ]
    for row in rows:
        flag = "optional" if row["optional"] else "required"
        lines.append(
            f"- {row['title']} [{row['code']}, {flag}]: {row['quests']} quests "
            f"({row['main']} main + {row['tips']} tips, {row['edges']} dependency links, {row['hubs']} hubs)"
        )
    lines.extend(["", "Big chapters (chapter groups):"])
    for group_code, group_title, codes in CHAPTER_GROUPS:
        names = "、".join(next(row["title"] for row in rows if row["code"] == code) for code in codes)
        lines.append(f"- {group_title} [{group_code}, id {chapter_group_id(group_code)}]: {names}")
    lines.append("")
    lines.append(
        f"Total: {total} quests across {len(rows)} chapters in {len(CHAPTER_GROUPS)} chapter groups "
        f"({sum(1 for row in rows if not row['optional'])} required chapters, "
        f"{sum(1 for row in rows if row['optional'])} optional chapters)."
    )
    return "\n".join(lines) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT, help="output FTB Quests directory")
    parser.add_argument("--check", action="store_true", help="validate without writing")
    args = parser.parse_args()

    chapters = build_chapters()
    rows = sorted(attrs(chapters), key=lambda row: row["order"])
    total = sum(row["quests"] for row in rows)
    summary = ", ".join(f"{row['code']}={row['quests']}" for row in rows)
    print(f"OK: {len(chapters)} chapters, {total} quests, {len(_used_ids)} unique object IDs ({summary})")
    for row in rows:
        print(
            f"  {row['order']} {row['filename']:<28} {row['quests']:>3} quests "
            f"({row['main']}+{row['tips']} tips, {row['edges']} links, {row['hubs']} hubs) "
            f"x[{row['x_range'][0]:.1f},{row['x_range'][1]:.1f}] y[{row['y_range'][0]:.1f},{row['y_range'][1]:.1f}]"
        )
    if args.check:
        return 0

    out: Path = args.out
    if out.exists():
        if not (out / "data.snbt").exists() and any(out.iterdir()):
            raise SystemExit(f"refusing to replace non-FTBQ directory: {out}")
        shutil.rmtree(out)
    out.mkdir(parents=True, exist_ok=True)
    chapters_dir = out / "chapters"
    chapters_dir.mkdir()

    data = {
        "version": 13,
        "default_autoclaim_rewards": "disabled",
        "default_consume_items": False,
        "default_quest_disable_jei": False,
        "default_quest_shape": "circle",
        "default_reward_team": False,
        "detection_delay": 60,
        "disable_gui": False,
        "drop_loot_crates": False,
        "emergency_items_cooldown": 300,
        "grid_scale": Float("0.5d"),
        "icon": {"id": "simcreative:creative_unit"},
        "lock_message": "",
        "pause_game": False,
        "progression_mode": "flexible",
        "show_lock_icons": True,
    }
    write_file(out / "data.snbt", data)
    group_dicts = [
        {"id": chapter_group_id(code), "title": title}
        for code, title, _codes in CHAPTER_GROUPS
    ]
    write_file(out / "chapter_groups.snbt", {"chapter_groups": group_dicts})
    for chapter in chapters:
        write_file(chapters_dir / f"{chapter.filename}.snbt", chapter.to_snbt_dict())
    (out / "README.md").write_text(readme_text(chapters), encoding="utf-8")
    print(f"Wrote {total} quests in {len(chapters)} chapters to {out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

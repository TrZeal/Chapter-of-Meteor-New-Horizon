#!/usr/bin/env python3
"""Core model, layout engine and SNBT writer for the CMNH FTB Quests campaign.

The layout follows All the Mods 10's quest chapters: each chapter is one
connected dependency graph with a single root, tech branches fan out from
hubs and reconverge on the next hub, spacing is dense (1.5-2.5 tiles), hubs
are gear/hexagon tiles and side tips are optional circles attached to the
quest they explain.
"""

from __future__ import annotations

import hashlib
import json
import math
import re
from collections import deque
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ITEM_DB = ROOT / "tools" / "quest_item_names.json"

LABEL_OVERRIDES = {
    "kubejs:alien_music_disc": "外星唱片",
    "cataclysm:music_disc_ancient_remnant": "音乐唱片·远古遗魂",
    "cataclysm:music_disc_ender_guardian": "音乐唱片·末影守卫",
    "cataclysm:music_disc_ignis": "音乐唱片·焰魔",
    "cataclysm:music_disc_maledictus": "音乐唱片·咒翼灵骸",
    "cataclysm:music_disc_netherite_monstrosity": "音乐唱片·下界合金巨兽",
    "cataclysm:music_disc_scylla": "音乐唱片·斯库拉",
    "cataclysm:music_disc_the_harbinger": "音乐唱片·先驱者",
    "cataclysm:music_disc_the_leviathan": "音乐唱片·利维坦",
    "cataclysm:music_disc_the_cataclysmfarer": "音乐唱片·灾变远航者",
    "minecraft:cobblestone": "圆石",
    "minecraft:crafting_table": "工作台",
    "minecraft:copper_bulb": "铜灯",
    "mmcr:starlight_greenhouse_controller": "小型星穹温室控制器",
    "simcreative:grand_infusion_altar": "星穹注魔祭坛",
    "mmcr:item_input_bus_tiny": "微型物品输入总线",
    "mmcr:item_output_bus_tiny": "微型物品输出总线",
    "mmcr:fluid_input_hatch_tiny": "微型流体输入仓",
    "mmcr:energy_input_hatch_tiny": "微型能量输入仓",
    "mmcr:blueprint": "蓝图",
    "mmcr:terminal": "终端",
    "mmcr:parallel_controller_normal": "普通并行器",
    "mysticalagriculture:prosperity_shard": "活化水晶碎片",
    "mysticalagriculture:inferium_essence": "下级精华",
    "mysticalagriculture:prosperity_seed_base": "活化种子基底",
    "mysticalagriculture:infusion_altar": "注魔祭坛",
    "mysticalagriculture:infusion_pedestal": "注魔基座",
    "mysticalagriculture:infusion_crystal": "注魔水晶",
    "mysticalagriculture:master_infusion_crystal": "终极注魔水晶",
    "mysticalagriculture:inferium_farmland": "下级耕地",
    "mysticalagriculture:prudentium_farmland": "初级耕地",
    "mysticalagriculture:tertium_farmland": "中级耕地",
    "mysticalagriculture:imperium_farmland": "高级耕地",
    "mysticalagriculture:supremium_farmland": "终极耕地",
    "mysticalagriculture:prudentium_essence": "初级精华",
    "mysticalagriculture:tertium_essence": "中级精华",
    "mysticalagriculture:imperium_essence": "高级精华",
    "mysticalagriculture:supremium_essence": "终极精华",
    "mysticalagriculture:awakened_supremium_essence": "觉醒精华",
    "mysticalagriculture:inferium_watering_can": "下级精华洒水壶",
    "mysticalagradditions:insanium_farmland": "究极耕地",
    "mysticalagradditions:insanium_essence": "究极精华",
    "mysticalagradditions:awakened_supremium_paxel": "觉醒终极精华全能工具",
    "curvy_pipes:small_item_pipe": "小型物品管道",
    "curvy_pipes:medium_item_pipe": "中型物品管道",
    "curvy_pipes:small_fluid_pipe": "小型流体管道",
    "curvy_pipes:medium_fluid_pipe": "中型流体管道",
    "curvy_pipes:small_energy_pipe": "小型能量管道",
    "curvy_pipes:medium_energy_pipe": "中型能量管道",
    "curvy_pipes:redstone_cable": "弯曲红石线缆",
    "curvy_pipes:small_mana_pipe": "小型魔力管道",
    "curvy_pipes:medium_mana_pipe": "中型魔力管道",
    "curvy_pipes:small_source_pipe": "小型魔源管道",
    "curvy_pipes:medium_source_pipe": "中型魔源管道",
}


def load_names() -> dict[str, str]:
    if ITEM_DB.exists():
        raw = json.loads(ITEM_DB.read_text(encoding="utf-8"))
        return {key: (value.get("zh") or key.split(":", 1)[-1]) for key, value in raw.items()}
    return {}


NAMES = load_names()

_used_ids: dict[str, str] = {}


def make_id(kind: str, *parts: str) -> str:
    """Stable 16-hex-digit FTB Quests object identifier."""
    raw = "cmnh-ftbquests-v1|" + kind + "|" + "|".join(parts)
    # FTB Quests 1.21 parses dependency ID strings with Long.parseLong(hex, 16),
    # which throws for values above Long.MAX_VALUE (first hex digit 8-F) and silently
    # drops the dependency line.  Keep every ID a non-negative signed 64-bit value,
    # matching FTB's own generator (ATM10 IDs all start with 0-7).
    digest = hashlib.sha256(raw.encode("utf-8")).digest()
    value = int.from_bytes(digest[:8], "big") & 0x7FFFFFFFFFFFFFFF
    result = f"{value:016X}"
    if result in _used_ids:
        if _used_ids[result] == raw:
            return result
        raise RuntimeError(f"ID collision: {result} for {raw!r} and {_used_ids[result]!r}")
    _used_ids[result] = raw
    return result


def label(item_id: str) -> str:
    return LABEL_OVERRIDES.get(item_id, NAMES.get(item_id, item_id))


def xp(amount: int) -> dict:
    return {"type": "xp", "xp": amount}


def simple_item(item_id: str, count: int = 1) -> dict:
    return {"type": "item", "item": item_id, "count": count}


def tagged_item(item_id: str, components: dict, count: int = 1) -> dict:
    return {
        "type": "item",
        "item": {"id": item_id, "count": count, "components": components},
        "count": count,
    }


class Float:
    """A double literal for the SNBT writer."""

    def __init__(self, text: str):
        self.text = text


def _clean_mc_wrap(line: str) -> str:
    """Remove ASCII spaces in Chinese quest descriptions.

    Minecraft's StringSplitter prefers breaking lines at ASCII space (0x20)
    and treats any spaceless Chinese clause after a space as a single
    unbreakable word, leaving large ugly blank gaps on the previous line.
    """
    line = line.strip()
    if not line:
        return ""
    line = re.sub(r"^(\d+)\.\s+", r"\1、", line)
    line = line.replace(" - ", "·")
    line = line.replace(" ", "")
    return line


def text_lines(text: str | list[str] | None) -> list[str]:
    if text is None:
        return []
    raw_lines = text if isinstance(text, list) else text.split("\n")
    out: list[str] = []
    for raw in raw_lines:
        cleaned = _clean_mc_wrap(raw)
        if not cleaned:
            if out and out[-1] != "":
                out.append("")
        else:
            out.append(cleaned)
    while out and out[-1] == "":
        out.pop()
    return out


class Node:
    def __init__(
        self,
        chapter: str,
        key: str,
        title: str,
        *,
        desc: str | list[str] | None = None,
        items: list[str] | None = None,
        check: str | None = None,
        advancement: str | None = None,
        icon: str | None = None,
        rewards: list[dict] | None = None,
        xp_reward: int = 10,
        no_xp: bool = False,
        shape: str | None = None,
        size: float | None = None,
        optional: bool = False,
        can_repeat: bool = False,
        deps: list[str] | None = None,
        min_width: int | None = None,
        tip_of: str | None = None,
        pos: tuple[float, float] | None = None,
    ):
        if sum(bool(v) for v in (items, check, advancement)) != 1:
            raise ValueError(f"{chapter}/{key}: exactly one task type must be supplied")
        self.chapter = chapter
        self.key = key
        self.title = title
        self.desc = text_lines(desc)
        self.items = list(items or [])
        self.check = check
        self.advancement = advancement
        self.icon = icon
        self.tip_of = tip_of
        self.rewards = list(rewards or [])
        if not no_xp:
            self.rewards.insert(0, xp(xp_reward))
        if tip_of is not None:
            optional = True
            if shape is None:
                shape = "circle"
            if deps is None:
                deps = [tip_of]
        self.shape = shape
        self.size = size
        self.optional = optional
        self.can_repeat = can_repeat
        self.dep_keys = list(deps or [])
        self.dep_ids: list[str] = []
        self.min_width = min_width
        self.pos = pos
        self.x = float(pos[0]) if pos is not None else 0.0
        self.y = float(pos[1]) if pos is not None else 0.0

    @property
    def id(self) -> str:
        return make_id("quest", self.chapter, self.key)

    def default_desc(self) -> str:
        if self.items:
            return (
                f"取得「{self.title}」即可。FTB Quests 采用“曾经获得过”的累计判定，"
                "不会消耗物品，也不要求把它一直留在背包里。"
            )
        if self.advancement:
            return "这一项由模组的真实玩法事件授予对应进度来确认。"
        return "对照你的实际进度，确认已经完成这件事。"

    def to_snbt_dict(self) -> dict:
        tasks = []
        if self.items:
            for index, item_id in enumerate(self.items):
                tasks.append(
                    {
                        "id": make_id("task", self.chapter, self.key, str(index)),
                        "type": "item",
                        "item": item_id,
                        "title": label(item_id),
                    }
                )
        elif self.check is not None:
            tasks.append(
                {
                    "id": make_id("task", self.chapter, self.key, "check"),
                    "type": "checkmark",
                    "title": self.check,
                }
            )
        else:
            tasks.append(
                {
                    "id": make_id("task", self.chapter, self.key, "advancement"),
                    "type": "advancement",
                    "advancement": self.advancement,
                    "criterion": "witness",
                }
            )
        rewards = []
        for index, reward in enumerate(self.rewards):
            result = dict(reward)
            result["id"] = make_id("reward", self.chapter, self.key, str(index))
            rewards.append(result)
        result = {
            "id": self.id,
            "title": self.title,
            "description": self.desc or [self.default_desc()],
            "icon": {"id": self.icon or (self.items[0] if self.items else "ftbquests:book")},
            "tasks": tasks,
            "rewards": rewards,
        }
        result["x"] = Float(f"{self.x:.2f}")
        result["y"] = Float(f"{self.y:.2f}")
        if self.shape:
            result["shape"] = self.shape
        if self.size is not None:
            result["size"] = Float(f"{self.size:.1f}")
        if self.optional:
            result["optional"] = True
        if self.can_repeat:
            result["can_repeat"] = True
        if self.min_width is not None:
            result["min_width"] = self.min_width
        if self.dep_ids:
            result["dependencies"] = self.dep_ids
        return result


class Chapter:
    def __init__(
        self,
        code: str,
        filename: str,
        title: str,
        icon: str,
        *,
        order_index: int,
        desc: str | None = None,
        optional: bool = False,
        default_shape: str = "rsquare",
        group: str = "",
        fold: bool | None = None,
        bilateral: bool = False,
    ):
        self.code = code
        self.filename = filename
        self.title = title
        self.icon = icon
        self.order_index = order_index
        self.desc = desc
        self.optional = optional
        self.default_shape = default_shape
        self.group_code = group
        self.group_id = ""
        self.fold = fold
        self.bilateral = bilateral
        self.nodes: list[Node] = []
        self.id = make_id("chapter", code, "root")

    def add(self, *nodes: Node) -> None:
        self.nodes.extend(nodes)

    def node_map(self) -> dict[str, Node]:
        return {node.key: node for node in self.nodes}

    def to_snbt_dict(self) -> dict:
        quests = []
        for node in self.nodes:
            quest = node.to_snbt_dict()
            if self.optional:
                quest["optional"] = True
            quests.append(quest)
        return {
            "id": self.id,
            "filename": self.filename,
            "title": self.title,
            "icon": {"id": self.icon},
            "group": self.group_id,
            "order_index": self.order_index,
            "default_quest_shape": self.default_shape,
            "default_hide_dependency_lines": False,
            "progression_mode": "flexible",
            "quest_links": [],
            "quests": quests,
        }


def resolve_dependencies(chapters: list[Chapter]) -> None:
    by_code = {chapter.code: chapter for chapter in chapters}
    for chapter in chapters:
        local = chapter.node_map()
        if len(local) != len(chapter.nodes):
            raise AssertionError(f"{chapter.title}: duplicate quest keys")
        for node in chapter.nodes:
            ids = []
            for dep in node.dep_keys:
                dep = dep.strip()
                if ":" in dep:
                    code, key = dep.split(":", 1)
                    target_chapter = by_code.get(code)
                    if target_chapter is None:
                        raise AssertionError(f"{chapter.code}/{node.key}: unknown chapter ref {dep!r}")
                    target = target_chapter.node_map().get(key)
                    if target is None:
                        raise AssertionError(f"{chapter.code}/{node.key}: unknown cross-chapter quest {dep!r}")
                else:
                    target = local.get(dep)
                    if target is None:
                        raise AssertionError(f"{chapter.code}/{node.key}: unknown dependency {dep!r}")
                if target.id not in ids:
                    ids.append(target.id)
            node.dep_ids = ids


def _size(node: Node) -> float:
    return node.size if node.size else 1.0


def _clearance(a: Node, b: Node) -> float:
    """Minimum vertical centre distance between two nodes (balanced, airy proportions)."""
    return max(1.5, 0.5 * (_size(a) + _size(b)) + 0.4)


def _gap(a: Node, b: Node) -> float:
    return _clearance(a, b)


def _snap(value: float) -> float:
    return math.copysign(math.floor(abs(value) * 4.0 + 0.5) / 4.0, value)


def _snap_up(value: float) -> float:
    return math.ceil(value * 4.0 - 1e-9) / 4.0


def _pava(targets: list[float], gaps: list[float]) -> list[float]:
    """Minimise sum (x_i - target_i)^2 subject to x_i - x_{i-1} >= gaps[i-1]."""
    offsets = [0.0]
    for gap in gaps:
        offsets.append(offsets[-1] + gap)
    blocks: list[list[float]] = []
    for index, target in enumerate(targets):
        shifted = target - offsets[index]
        blocks.append([shifted, 1.0, index, index + 1])
        while len(blocks) >= 2 and blocks[-2][0] / blocks[-2][1] > blocks[-1][0] / blocks[-1][1]:
            last = blocks.pop()
            prev = blocks[-1]
            prev[0] += last[0]
            prev[1] += last[1]
            prev[3] = last[3]
    result = [0.0] * len(targets)
    for total, count, start, end in blocks:
        mean = total / count
        for index in range(int(start), int(end)):
            result[index] = mean + offsets[index]
    return result


def layout_chapter(chapter: Chapter) -> None:
    main = [node for node in chapter.nodes if node.tip_of is None]
    tips = [node for node in chapter.nodes if node.tip_of is not None]
    by_key = {node.key: node for node in chapter.nodes}
    order_index = {node.key: index for index, node in enumerate(main)}

    local_parents: dict[str, list[str]] = {}
    children: dict[str, list[str]] = {node.key: [] for node in main}
    for node in main:
        parents = []
        for dep in node.dep_keys:
            if ":" in dep:
                continue
            if dep not in order_index:
                raise AssertionError(f"{chapter.title}/{node.key}: dependency {dep!r} is not a main quest")
            parents.append(dep)
            children[dep].append(node.key)
        local_parents[node.key] = parents

    roots = [node.key for node in main if not local_parents[node.key]]
    if len(roots) != 1:
        raise AssertionError(f"{chapter.title}: expected exactly one main root, got {roots}")
    root = roots[0]

    rank = {root: 0}
    indegree = {key: len(local_parents[key]) for key in order_index}
    queue = deque([root])
    processed = 0
    while queue:
        current = queue.popleft()
        processed += 1
        for child in children[current]:
            rank[child] = max(rank.get(child, 0), rank[current] + 1)
            indegree[child] -= 1
            if indegree[child] == 0:
                queue.append(child)
    if processed != len(main):
        raise AssertionError(f"{chapter.title}: dependency graph has a cycle or unreachable nodes")

    if all(node.pos is not None for node in chapter.nodes):
        for node in chapter.nodes:
            node.x = float(node.pos[0])
            node.y = float(node.pos[1])
        placed = [(node.x, node.y, _size(node), node.key) for node in chapter.nodes]
        for idx, (ax, ay, asize, ak) in enumerate(placed):
            for bx, by, bsize, bk in placed[idx + 1:]:
                needed = max(1.3, 0.48 * (asize + bsize) + 0.25)
                if math.hypot(bx - ax, by - ay) < needed - 1e-9:
                    raise AssertionError(f"{chapter.title}: overlapping manual nodes {ak}({ax},{ay}) and {bk}({bx},{by})")
        return

    max_rank = max(rank.values())
    layers: list[list[str]] = [[] for _ in range(max_rank + 1)]
    for key in order_index:
        layers[rank[key]].append(key)
    for layer in layers:
        layer.sort(key=lambda key: order_index[key])

    dfsnum: dict[str, int] = {}
    counter = 0

    def visit(key: str) -> None:
        nonlocal counter
        dfsnum[key] = counter
        counter += 1
        for child in sorted(children[key], key=lambda item: order_index[item]):
            visit(child)

    visit(root)
    if len(dfsnum) != len(main):
        raise AssertionError(f"{chapter.title}: dependency graph is disconnected")

    def _pt_to_seg(px: float, py: float, ax: float, ay: float, bx: float, by: float) -> float:
        dx, dy = bx - ax, by - ay
        l2 = dx * dx + dy * dy
        if l2 < 1e-9:
            return math.hypot(px - ax, py - ay)
        t = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / l2))
        return math.hypot(px - (ax + t * dx), py - (ay + t * dy))

    def _seg_cross(p1, p2, p3, p4) -> bool:
        if p1 in (p3, p4) or p2 in (p3, p4):
            return False
        def _ccw(a, b, c):
            return (c[1] - a[1]) * (b[0] - a[0]) - (b[1] - a[1]) * (c[0] - a[0])
        return (_ccw(p1, p2, p3) * _ccw(p1, p2, p4) < -1e-9) and (_ccw(p3, p4, p1) * _ccw(p3, p4, p2) < -1e-9)

    def _layout_band(band_layers: list[list[str]], reverse_x: bool = False) -> tuple[dict[str, tuple[float, float]], float, float, float]:
        """Lay out a contiguous slice of layers with crossing-minimising ordering."""
        band_set = {k for lyr in band_layers for k in lyr}
        y_pos: dict[str, float] = {}
        ordered_layers = [list(lyr) for lyr in band_layers]

        # Build downward child lookup restricted to band
        band_children: dict[str, list[str]] = {k: [] for k in band_set}
        for k in band_set:
            for p in local_parents[k]:
                if p in band_set:
                    band_children[p].append(k)

        for _ in range(8):
            # Forward pass (parents -> children)
            for idx, lyr in enumerate(ordered_layers):
                if idx > 0:
                    def _p_avg(k: str) -> float:
                        ps = [p for p in local_parents[k] if p in y_pos]
                        return sum(y_pos[p] for p in ps) / len(ps) if ps else 0.0
                    lyr.sort(key=lambda k: (_p_avg(k), dfsnum[k]))
                targets = []
                for k in lyr:
                    ps = [p for p in local_parents[k] if p in y_pos]
                    targets.append(sum(y_pos[p] for p in ps) / len(ps) if ps else 0.0)
                gaps = [_gap(by_key[lyr[i - 1]], by_key[lyr[i]]) for i in range(1, len(lyr))]
                placed = _pava(targets, gaps)
                for k, val in zip(lyr, placed):
                    y_pos[k] = val
            # Backward pass (children -> parents) to align converging branches cleanly
            for idx in range(len(ordered_layers) - 2, -1, -1):
                lyr = ordered_layers[idx]
                targets = []
                for k in lyr:
                    cs = [c for c in band_children[k] if c in y_pos]
                    ps = [p for p in local_parents[k] if p in y_pos]
                    refs = cs + ps
                    targets.append(sum(y_pos[r] for r in refs) / len(refs) if refs else y_pos[k])
                order_pairs = sorted(zip(targets, range(len(lyr)), lyr), key=lambda item: (item[0], item[1]))
                ordered_layers[idx] = [item[2] for item in order_pairs]
                lyr = ordered_layers[idx]
                sorted_targets = [item[0] for item in order_pairs]
                gaps = [_gap(by_key[lyr[i - 1]], by_key[lyr[i]]) for i in range(1, len(lyr))]
                placed = _pava(sorted_targets, gaps)
                for k, val in zip(lyr, placed):
                    y_pos[k] = val

        all_y = [y_pos[k] for k in band_set]
        mid_y = (min(all_y) + max(all_y)) / 2.0
        for k in band_set:
            y_pos[k] -= mid_y

        lsizes = [max(_size(by_key[k]) for k in lyr) for lyr in ordered_layers]
        lx = [0.0]
        for i in range(1, len(ordered_layers)):
            raw = max(1.5, 0.45 * (lsizes[i - 1] + lsizes[i]) + 0.55)
            lx.append(lx[-1] + _snap_up(raw))
        width = lx[-1] if lx else 0.0

        coords: dict[str, tuple[float, float]] = {}
        min_y, max_y = 0.0, 0.0
        first = True
        for i, lyr in enumerate(ordered_layers):
            positions = [_snap(y_pos[k]) for k in lyr]
            for j in range(1, len(positions)):
                need = _gap(by_key[lyr[j - 1]], by_key[lyr[j]])
                if positions[j] - positions[j - 1] < need - 1e-9:
                    positions[j] = _snap_up(positions[j - 1] + need)
            cx = (width - lx[i]) if reverse_x else lx[i]
            for k, cy in zip(lyr, positions):
                coords[k] = (float(cx), float(cy))
                r = _size(by_key[k]) * 0.5
                if first:
                    min_y, max_y = cy - r, cy + r
                    first = False
                else:
                    min_y = min(min_y, cy - r)
                    max_y = max(max_y, cy + r)
        return coords, width, min_y, max_y

    # Bilateral ATM10-style hub layout: root at (0,0), half its top-level branches fan LEFT, half fan RIGHT
    if chapter.bilateral and len(children[root]) >= 2:
        root_kids = sorted(children[root], key=lambda k: order_index[k])
        def _subtree(start: str) -> set[str]:
            seen = {start}
            q = deque([start])
            while q:
                cur = q.popleft()
                for nxt in children[cur]:
                    if nxt not in seen:
                        seen.add(nxt)
                        q.append(nxt)
            return seen

        subtrees = [(k, _subtree(k)) for k in root_kids]
        right_set: set[str] = set()
        left_set: set[str] = set()
        rw, lw = 0, 0
        for k, st in subtrees:
            if rw <= lw:
                right_set |= st
                rw += len(st)
            else:
                left_set |= st
                lw += len(st)

        def _side_layers(member_set: set[str]) -> list[list[str]]:
            out = []
            for lyr in layers[1:]:
                part = [k for k in lyr if k in member_set]
                if part:
                    out.append(part)
            return out

        by_key[root].x = 0.0
        by_key[root].y = 0.0
        root_r = _size(by_key[root]) * 0.5
        for side_set, sign in [(right_set, 1.0), (left_set, -1.0)]:
            s_layers = _side_layers(side_set)
            if not s_layers:
                continue
            s_coords, _sw, _smin, _smax = _layout_band(s_layers, reverse_x=False)
            first_max = max(_size(by_key[k]) for k in s_layers[0])
            x_offset = _snap_up(max(1.75, root_r + first_max * 0.5 + 0.85))
            for k, (cx, cy) in s_coords.items():
                by_key[k].x = float(_snap(sign * (cx + x_offset)))
                by_key[k].y = float(cy)
    else:
        flat_coords, flat_w, flat_min_y, flat_max_y = _layout_band(layers, reverse_x=False)
        flat_h = max(1.0, flat_max_y - flat_min_y)

        # Always flow smoothly left-to-right (no sudden U-turn bends) unless fold=True is explicitly requested
        should_fold = bool(chapter.fold)
        best_split = None
        if should_fold and len(layers) >= 6:
            lo = max(2, len(layers) // 2 - 3)
            hi = min(len(layers) - 2, len(layers) // 2 + 3)
            best_score = 1e9
            for cand in range(lo, hi + 1):
                # Require at least one side of the turn to be a clean single-node hub
                if len(layers[cand - 1]) > 1 and len(layers[cand]) > 1:
                    continue
                upper_keys = {k for lyr in layers[:cand] for k in lyr}
                lower_keys = {k for lyr in layers[cand:] for k in lyr}
                long_jumps = 0
                for lk in lower_keys:
                    for p in local_parents[lk]:
                        if p in upper_keys and rank[p] < cand - 1:
                            long_jumps += 1
                balance = abs(cand - len(layers) / 2.0)
                bottleneck = len(layers[cand - 1]) + len(layers[cand])
                score = long_jumps * 6.0 + bottleneck * 1.2 + balance * 0.9
                if score < best_score:
                    best_score = score
                    best_split = cand

        if best_split is not None:
            top_coords, top_w, top_min_y, top_max_y = _layout_band(layers[:best_split], reverse_x=False)
            bot_coords, bot_w, bot_min_y, bot_max_y = _layout_band(layers[best_split:], reverse_x=True)

            # Offset the turn column outward whenever either side of the turn has >1 nodes,
            # turning vertical collinear overlaps into clean diagonal fans (0 piercings!).
            turn_offset = 1.75 if (len(layers[best_split - 1]) > 1 or len(layers[best_split]) > 1) else 0.0
            x_shift = _snap(top_w - bot_w + turn_offset)
            band_gap = 2.0
            y_shift = _snap_up((top_max_y - bot_min_y) + band_gap)
            for k, (cx, cy) in top_coords.items():
                by_key[k].x = cx
                by_key[k].y = cy
            for k, (cx, cy) in bot_coords.items():
                by_key[k].x = float(_snap(cx + x_shift))
                by_key[k].y = float(_snap(cy + y_shift))

            xs = [n.x for n in main]
            ys = [n.y for n in main]
            ox = _snap((min(xs) + max(xs)) / 2.0)
            oy = _snap((min(ys) + max(ys)) / 2.0)
            for n in main:
                n.x = float(_snap(n.x - ox))
                n.y = float(_snap(n.y - oy))
        else:
            xs = [cx for cx, _ in flat_coords.values()]
            ys = [cy for _, cy in flat_coords.values()]
            ox = _snap((min(xs) + max(xs)) / 2.0)
            oy = _snap((min(ys) + max(ys)) / 2.0)
            for k, (cx, cy) in flat_coords.items():
                by_key[k].x = float(_snap(cx - ox))
                by_key[k].y = float(_snap(cy - oy))

    placed_nodes: list[tuple[float, float, float, str]] = [(node.x, node.y, _size(node), node.key) for node in main]
    placed_edges: list[tuple[str, str, tuple[float, float], tuple[float, float]]] = []
    for node in main:
        for p in local_parents[node.key]:
            pn = by_key[p]
            placed_edges.append((p, node.key, (pn.x, pn.y), (node.x, node.y)))

    def is_free(cx: float, cy: float, size: float, anchor: Node, allow_edge_cross: bool = False) -> bool:
        # 1. No overlap with any placed node
        for ox, oy, other, _k in placed_nodes:
            needed = max(1.4, 0.48 * (size + other) + 0.35)
            if math.hypot(cx - ox, cy - oy) < needed - 1e-9:
                return False
        # 2. Tip node itself must not sit on top of any existing edge
        tip_clear = max(0.65, size * 0.55)
        for _u, _v, ep1, ep2 in placed_edges:
            if _pt_to_seg(cx, cy, ep1[0], ep1[1], ep2[0], ep2[1]) < tip_clear:
                return False
        # 3. The new edge (anchor -> tip) must not pierce any other node
        ap = (anchor.x, anchor.y)
        tp = (cx, cy)
        for ox, oy, other, k in placed_nodes:
            if k == anchor.key:
                continue
            if _pt_to_seg(ox, oy, ap[0], ap[1], tp[0], tp[1]) < max(0.6, other * 0.52):
                return False
        if not allow_edge_cross:
            for _u, _v, ep1, ep2 in placed_edges:
                if _seg_cross(ap, tp, ep1, ep2):
                    return False
        return True

    directions = [
        (0, -1), (0, 1), (1, 0), (-1, 0),
        (1, -1), (1, 1), (-1, -1), (-1, 1),
        (0.5, -1), (-0.5, -1), (0.5, 1), (-0.5, 1),
        (1, -0.5), (1, 0.5), (-1, -0.5), (-1, 0.5),
    ]
    for tip in tips:
        anchor = by_key.get(tip.tip_of)
        if anchor is None:
            raise AssertionError(f"{chapter.title}/{tip.key}: unknown tip anchor {tip.tip_of!r}")
        size = _size(tip)
        chosen: tuple[float, float, float] | None = None
        for allow_cross in (False, True):
            for step in range(4, 30):
                radius = step * 0.5
                for index, (ux, uy) in enumerate(directions):
                    norm_len = math.hypot(ux, uy)
                    cx = _snap(anchor.x + (ux / norm_len) * radius)
                    cy = _snap(anchor.y + (uy / norm_len) * radius)
                    if is_free(cx, cy, size, anchor, allow_edge_cross=allow_cross):
                        score = radius + index * 0.05
                        if chosen is None or score < chosen[0]:
                            chosen = (score, cx, cy)
                if chosen is not None:
                    break
            if chosen is not None:
                break
        if chosen is None:
            raise AssertionError(f"{chapter.title}/{tip.key}: no free spot near anchor")
        tip.x = float(chosen[1])
        tip.y = float(chosen[2])
        placed_nodes.append((tip.x, tip.y, size, tip.key))
        placed_edges.append((anchor.key, tip.key, (anchor.x, anchor.y), (tip.x, tip.y)))

    for index, (ax, ay, asize, _ak) in enumerate(placed_nodes):
        for bx, by, bsize, _bk in placed_nodes[index + 1:]:
            needed = max(1.4, 0.48 * (asize + bsize) + 0.35)
            if math.hypot(bx - ax, by - ay) < needed - 1e-9:
                raise AssertionError(f"{chapter.title}: overlapping nodes at ({ax},{ay}) and ({bx},{by})")


def snbt(value, level: int = 0) -> str:
    if isinstance(value, Float):
        return value.text
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, (int, float)):
        return str(value)
    if isinstance(value, str):
        return json.dumps(value, ensure_ascii=False)
    if isinstance(value, list):
        if not value:
            return "[]"
        if all(isinstance(item, (str, int, float, bool, Float)) for item in value):
            return "[" + ", ".join(snbt(item) for item in value) + "]"
        pad = "  " * (level + 1)
        parts = [pad + snbt(item, level + 1) for item in value]
        return "[\n" + ",\n".join(parts) + "\n" + "  " * level + "]"
    if isinstance(value, dict):
        if not value:
            return "{}"
        pad = "  " * (level + 1)
        parts = []
        for key, item in value.items():
            key_text = key if key.replace("_", "").isalnum() and key[:1].isalpha() else json.dumps(key)
            parts.append(f"{pad}{key_text}: {snbt(item, level + 1)}")
        return "{\n" + ",\n".join(parts) + "\n" + "  " * level + "}"
    raise TypeError(type(value))


def write_file(path: Path, value) -> None:
    path.write_text(snbt(value) + "\n", encoding="utf-8")

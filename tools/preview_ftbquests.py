#!/usr/bin/env python3
"""Render the generated FTB Quests chapters as a standalone HTML layout preview."""

from __future__ import annotations

import argparse
import html
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from generate_ftbquests import CHAPTER_GROUPS, build_chapters
from ftbq_core import label


def _node_labels(node) -> list[str]:
    if node.items:
        return [label(item_id) for item_id in node.items]
    return [node.title]


def _wrap_text(text: str, max_width: float, font_size: float) -> list[str]:
    lines: list[str] = []
    current = ""
    current_width = 0.0
    for char in text:
        char_width = font_size * (0.98 if ord(char) > 127 else 0.56)
        if current and current_width + char_width > max_width:
            lines.append(current)
            current = char
            current_width = char_width
        else:
            current += char
            current_width += char_width
    if current:
        lines.append(current)
    return lines or [""]


def _label_layout(labels: list[str], side: float) -> tuple[float, list[str]]:
    font_size = 10.0
    max_width = side - 8.0
    while True:
        lines: list[str] = []
        for label_text in labels:
            lines.extend(_wrap_text(label_text, max_width, font_size))
        line_h = font_size * 1.18
        if len(lines) * line_h <= side - 4.0 or font_size <= 6.5:
            return font_size, lines
        font_size -= 0.5


def render_chapter(chapter) -> str:
    xs = [node.x for node in chapter.nodes]
    ys = [node.y for node in chapter.nodes]
    min_x, max_x = min(xs), max(xs)
    min_y, max_y = min(ys), max(ys)
    span_x = max_x - min_x
    scale = max(64.0, min(96.0, 3000.0 / max(span_x, 1.0)))
    pad = 46.0
    width = span_x * scale + pad * 2 + 70
    height = (max_y - min_y) * scale + pad * 2 + 36

    def px(x: float) -> float:
        return (x - min_x) * scale + pad

    def py(y: float) -> float:
        return (y - min_y) * scale + pad

    by_id = {node.id: node for node in chapter.nodes}
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width:.0f}" height="{height:.0f}" '
        f'viewBox="0 0 {width:.0f} {height:.0f}" class="chapter-svg">',
        '<rect width="100%" height="100%" fill="#f6f7f9"/>',
    ]
    for node in chapter.nodes:
        for dep_id in node.dep_ids:
            parent = by_id.get(dep_id)
            if parent is None:
                continue
            parts.append(
                f'<line x1="{px(parent.x):.1f}" y1="{py(parent.y):.1f}" x2="{px(node.x):.1f}" y2="{py(node.y):.1f}" '
                f'stroke="{"#d9a400" if node.optional else "#9aa4b2"}" stroke-width="{"1.5" if node.optional else "2"}"/>'
            )
    for node in chapter.nodes:
        size = node.size or 1.0
        is_hub = node.shape in ("gear", "hexagon", "octagon") or size >= 1.5
        side = scale * size * 0.94
        if is_hub:
            fill = "#2f6feb"
            stroke = "#123a8c"
            ink = "#ffffff"
        elif node.optional:
            fill = "#fff3cd"
            stroke = "#b8860b"
            ink = "#3d2b00"
        else:
            fill = "#dfe7f3"
            stroke = "#66758a"
            ink = "#1c2430"
        font_size, lines = _label_layout(_node_labels(node), side)
        line_h = font_size * 1.18
        cx, cy = px(node.x), py(node.y)
        x0, y0 = cx - side / 2.0, cy - side / 2.0
        top = cy - (len(lines) - 1) * line_h / 2.0 + font_size * 0.36
        tspans = []
        for index, line in enumerate(lines):
            dy = 0 if index == 0 else line_h
            tspans.append(
                f'<tspan x="{cx:.1f}" dy="{dy:.1f}">{html.escape(line)}</tspan>'
            )
        parts.append(
            f'<g><title>{html.escape(node.title)} | {html.escape(node.key)} | deps={len(node.dep_ids)} '
            f'| optional={node.optional}</title>'
            f'<rect x="{x0:.1f}" y="{y0:.1f}" width="{side:.1f}" height="{side:.1f}" rx="4" '
            f'fill="{fill}" stroke="{stroke}" stroke-width="2"/>'
            f'<text x="{cx:.1f}" y="{top:.1f}" text-anchor="middle" font-family="Microsoft YaHei, sans-serif" '
            f'font-size="{font_size:.1f}" fill="{ink}">{"".join(tspans)}</text></g>'
        )
    parts.append("</svg>")
    return "\n".join(parts)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=Path("quest-layout-preview.html"))
    parser.add_argument("--chapter", default="", help="only render this chapter code (e.g. ch1)")
    args = parser.parse_args()
    chapters = build_chapters()
    owner = {}
    for chapter in chapters:
        for node in chapter.nodes:
            owner[node.id] = (chapter, node)
    if args.chapter:
        chapters = [chapter for chapter in chapters if chapter.code == args.chapter]
        if not chapters:
            raise SystemExit(f"unknown chapter code: {args.chapter}")
    blocks = []
    for group_code, group_title, group_codes in CHAPTER_GROUPS:
        group_chapters = sorted(
            [chapter for chapter in chapters if chapter.code in group_codes],
            key=lambda chapter: chapter.order_index,
        )
        if not group_chapters:
            continue
        group_quests = sum(len(chapter.nodes) for chapter in group_chapters)
        blocks.append(
            f'<section class="group"><h1>{html.escape(group_title)} '
            f'<small>{len(group_chapters)} 章 · {group_quests} 任务</small></h1><div class="strip">'
        )
        for chapter in group_chapters:
            external = []
            for node in chapter.nodes:
                for dep_id in node.dep_ids:
                    other_chapter, other_node = owner[dep_id]
                    if other_chapter.code == chapter.code:
                        continue
                    text = f"{other_node.title}（{other_chapter.title}）"
                    if text not in external:
                        external.append(text)
            extra = f" · 入口前置：{'、'.join(external)}" if external else ""
            blocks.append('<section class="chapter-card">')
            blocks.append(
                f'<h2>{html.escape(chapter.title)} '
                f'<small>({chapter.code}, {len(chapter.nodes)} quests{html.escape(extra)})</small></h2>'
            )
            blocks.append(render_chapter(chapter))
            blocks.append("</section>")
        blocks.append("</div></section>")
    body = "\n".join(blocks)
    page = f"""<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>任务布局预览</title>
<style>html,body{{margin:0;background:#eef1f5;font-family:Microsoft YaHei,sans-serif;color:#1c2430}}
body{{overflow-x:auto}}
.group{{margin:0 0 10px;padding:14px 22px 0;width:max-content}}
.group h1{{margin:0 0 10px;padding:8px 12px;font-size:19px;background:#2f6feb;color:#ffffff;border-radius:8px}}
.group h1 small{{font-weight:400;font-size:12px;color:#dbe6ff;margin-left:8px}}
.strip{{display:flex;flex-direction:column;gap:18px;align-items:flex-start;padding:0 0 14px;width:max-content}}
.chapter-card{{flex:0 0 auto}}
h2{{margin:0 0 8px 4px;font-size:16px}} h2 small{{color:#5a6575;font-weight:400;font-size:12px}}
.chapter-svg{{display:block;border:1px solid #cfd6df;border-radius:10px;background:#ffffff;box-shadow:0 2px 6px rgba(0,0,0,.06)}}
</style></head><body>{body}</body></html>"""
    args.out.write_text(page, encoding="utf-8")
    print(f"Wrote {args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

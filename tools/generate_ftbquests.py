#!/usr/bin/env python3
"""Archived legacy FTB Quests generator (WRITE-PROTECTED).

`config/ftbquests/quests/` has evolved into the 18-chapter single source of truth
maintained directly on disk. All destructive `shutil.rmtree` and file-writing
logic has been permanently removed to prevent accidental overwrites.

Use `python3 tools/validate_ftbquests.py` to audit the on-disk quest files.
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="delegate to tools/validate_ftbquests.py for read-only validation",
    )
    args, _unknown = parser.parse_known_args(argv)

    if args.check:
        if str(TOOLS_DIR) not in sys.path:
            sys.path.insert(0, str(TOOLS_DIR))
        import validate_ftbquests

        print(
            "[INFO] tools/generate_ftbquests.py 已封存，正在委托只读校验器 tools/validate_ftbquests.py ..."
        )
        return validate_ftbquests.main([])

    print(
        "[BLOCKED] tools/generate_ftbquests.py 已封存并永久移除删库/覆写逻辑。\n"
        "原因：盘上 config/ftbquests/quests/ 已演进为 18 章唯一真相源，旧生成器仅覆盖早期 15 章且会破坏手工维护的章节。\n"
        "请直接编辑 config/ftbquests/quests/chapters/*.snbt，并运行只读校验器：\n"
        "    python3 tools/validate_ftbquests.py",
        file=sys.stderr,
    )
    return 1


if __name__ == "__main__":
    raise SystemExit(main())

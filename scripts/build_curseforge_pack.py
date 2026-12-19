#!/usr/bin/env python3
"""Build a CurseForge submission .zip from the repository.

CurseForge modpacks are a ZIP with these top-level entries:
  manifest.json
  overrides/

Mods available on CurseForge are listed by projectID/fileID in manifest.json.
Only mods that are not available on CurseForge from a compatible file are
placed in overrides/mods/.  The repository keeps its normal source layout
(config/, kubejs/, mods/, ...); this script creates the overrides/ layer in the
output archive, mirroring the source layout used by All the Mons.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

from resolve_mods import resolve_jars

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_MANIFEST = ROOT / "manifest.json"
DEFAULT_OUTPUT_DIR = ROOT / "dist"
PACK_ID = "Chapter-of-Meteor-New-Horizon"

OVERRIDE_DIRS = ("config", "defaultconfigs", "kubejs", "local", "resourcepacks")
OVERRIDE_FILES = ("options.txt",)
EXCLUDED_NAMES = {".gitkeep", ".ds_store", "thumbs.db", "desktop.ini", ".env", ".gitignore"}
EXCLUDED_DIR_NAMES = {
    ".git", ".github", ".vscode", ".idea", "__pycache__", "saves", "logs", "crash-reports",
    "screenshots", "cache", ".cache", "caches", "run", "node_modules", "build", "dist",
}
EXCLUDED_SUFFIXES = (".pw.toml", ".log", ".log.gz", ".py", ".pyc", ".ps1", ".tmp", ".bak")


def load_manifest(path: Path) -> dict:
    with path.open("r", encoding="utf-8") as handle:
        return validate_manifest(json.load(handle))


def validate_manifest(manifest: dict) -> dict:
    if not isinstance(manifest, dict):
        raise ValueError("manifest.json 顶层必须是 JSON 对象")
    if manifest.get("manifestType") != "minecraftModpack":
        raise ValueError('manifestType 必须为 "minecraftModpack"')
    if manifest.get("manifestVersion") != 1:
        raise ValueError("manifestVersion 必须为 1")
    if manifest.get("overrides") != "overrides":
        raise ValueError('overrides 必须为 "overrides"')

    for field in ("name", "version", "author"):
        if not isinstance(manifest.get(field), str) or not manifest[field]:
            raise ValueError(f"manifest.json 缺少字符串字段 {field}")

    minecraft = manifest.get("minecraft")
    if not isinstance(minecraft, dict) or minecraft.get("version") != "1.21.1":
        raise ValueError('minecraft.version 必须为 "1.21.1"')
    loaders = minecraft.get("modLoaders")
    if not isinstance(loaders, list) or not loaders:
        raise ValueError("minecraft.modLoaders 不能为空")
    primary = [loader for loader in loaders if isinstance(loader, dict) and loader.get("primary")]
    if len(primary) != 1 or primary[0].get("id") != "neoforge-21.1.268":
        raise ValueError("需要且只能有一个主加载器 neoforge-21.1.268")

    files = manifest.get("files")
    if not isinstance(files, list) or not files:
        raise ValueError("files 必须是非空数组")
    seen_projects = set()
    seen_files = set()
    for entry in files:
        if not isinstance(entry, dict):
            raise ValueError("files 的每个条目必须是对象")
        for key in ("projectID", "fileID"):
            if type(entry.get(key)) is not int or entry[key] <= 0:
                raise ValueError(f"files 条目缺少整数 {key}: {entry!r}")
        if entry.get("required") is not True:
            raise ValueError(f"files 条目的 required 必须为 true: {entry!r}")
        if entry["projectID"] in seen_projects or entry["fileID"] in seen_files:
            raise ValueError(f"files 项目或文件重复: {entry!r}")
        seen_projects.add(entry["projectID"])
        seen_files.add(entry["fileID"])

    return manifest


def excluded(parts) -> bool:
    return (any(part.lower() in EXCLUDED_DIR_NAMES for part in parts[:-1])
            or parts[-1].lower() in EXCLUDED_NAMES
            or parts[-1].lower().endswith(EXCLUDED_SUFFIXES))


def iter_source_files(base: Path):
    """Yield files below a source directory, sorted, without placeholder files."""
    for path in sorted(base.rglob("*")):
        if not path.is_file():
            continue
        relative_parts = path.relative_to(base).parts
        if excluded(relative_parts):
            continue
        if path.is_symlink():
            raise ValueError(f"不支持打包符号链接: {path}")
        yield path


def safe_filename(value: str) -> str:
    return re.sub(r"[^A-Za-z0-9._+-]+", "_", value).strip("._") or "0.0.0"


def build(manifest_path: Path, output_dir: Path, *, root: Path = ROOT,
          packwiz: str | None = None) -> Path:
    manifest = load_manifest(manifest_path)
    version = safe_filename(str(manifest["version"]))
    output_dir.mkdir(parents=True, exist_ok=True)
    output_path = output_dir / f"{PACK_ID}-{version}.zip"

    third_party = resolve_jars(root, manifest, packwiz)
    validate_manifest(manifest)

    for dirname in OVERRIDE_DIRS:
        if not isinstance(dirname, str) or not dirname or "/" in dirname or "\\" in dirname:
            raise ValueError(f"非法的 overrides 目录名: {dirname!r}")
    for filename in OVERRIDE_FILES:
        if not (root / filename).is_file():
            raise FileNotFoundError(f"缺少 overrides 文件: {filename}")

    temp_path = output_path.with_suffix(output_path.suffix + ".tmp")
    try:
        with zipfile.ZipFile(temp_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            archive.writestr(
                "manifest.json",
                json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
            )
            for dirname in OVERRIDE_DIRS:
                base = root / dirname
                if not base.is_dir():
                    continue
                for path in iter_source_files(base):
                    archive.write(path, f"overrides/{dirname}/{path.relative_to(base).as_posix()}")
            for filename in OVERRIDE_FILES:
                archive.write(root / filename, f"overrides/{filename}")
            for path in third_party:
                archive.write(path, f"overrides/mods/{path.name}")
        with zipfile.ZipFile(temp_path) as archive:
            actual = {n for n in archive.namelist() if n.startswith("overrides/mods/")}
            expected = {f"overrides/mods/{jar.name}" for jar in third_party}
            if actual != expected:
                raise ValueError(f"内置 JAR 与打包计划不符: {actual ^ expected}")
        temp_path.replace(output_path)
    finally:
        if temp_path.exists():
            temp_path.unlink()

    return output_path


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build a CurseForge-ready modpack ZIP")
    parser.add_argument("--manifest", type=Path, default=DEFAULT_MANIFEST)
    parser.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT_DIR)
    parser.add_argument("--packwiz", help="packwiz executable for online CurseForge detection")
    args = parser.parse_args(argv)

    try:
        output = build(args.manifest, args.output_dir, packwiz=args.packwiz)
    except (OSError, ValueError) as exc:
        print(f"构建失败: {exc}", file=sys.stderr)
        return 1

    with zipfile.ZipFile(output) as archive:
        names = archive.namelist()
        manifest = json.loads(archive.read("manifest.json").decode("utf-8"))
    digest = hashlib.sha256(output.read_bytes()).hexdigest()
    print(f"已生成 CurseForge 提交包: {output}")
    bundled = sum(n.startswith("overrides/mods/") for n in names)
    print(f"文件条目: {len(manifest['files'])} 个 CurseForge 模组 | 内置: {bundled} 个 | ZIP 条目: {len(names)}")
    print(f"SHA-256: {digest}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

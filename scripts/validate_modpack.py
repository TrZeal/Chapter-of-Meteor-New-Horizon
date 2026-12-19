"""Build and verify a CurseForge client pack using only the Python standard library."""

import argparse
import hashlib
import io
import json
import os
import stat
import tempfile
import tomllib
import zipfile
from pathlib import Path

import build_curseforge_pack as pack

# Cross-platform pairs explicitly recorded in docs/curseforge.md.
CURSEFORGE_IDS = {
    "darkness": (1120802, 5837265),
    "gtceu": (890405, 6792853),
    "ldlib": (626676, 6260254),
    "configuration": (444699, 6779573),
    "ae2": (223794, 7027323),
    "guideme": (1173950, 8420861),
    "jei": (238222, 8792638),
}
# Added in c42ea97 without matching manifest entries. Keep these omissions visible.
PENDING_PROJECTS = {1409659, 1394272, 1395785, 1396966, 1396469}

REQUIRED = {
    "manifest.json",
    "overrides/kubejs/startup_scripts/cmnh_voltage_templates.js",
    "overrides/kubejs/server_scripts/cmnh_voltage_templates.js",
    "overrides/kubejs/assets/cmnh/lang/zh_cn.json",
    "overrides/kubejs/assets/cmnh/lang/en_us.json",
    "overrides/kubejs/assets/cmnh/textures/item/blank_voltage_template.png",
    *(f"overrides/kubejs/assets/cmnh/textures/item/{tier}_smithing_template.png"
      for tier in "ulv lv mv hv ev iv luv zpm uv uhv uev uiv uxv opv max".split()),
    "overrides/kubejs/assets/gtceu/models/block/machine/template/generator_machine.json",
    *(f"overrides/{name}" for name in pack.OVERRIDE_FILES),
    *(f"overrides/mods/{name}" for name in pack.OVERRIDE_MODS),
}


def check_metadata(root: Path, manifest: dict) -> list[str]:
    projects = {entry["projectID"]: entry["fileID"] for entry in manifest["files"]}
    warnings = []
    unmapped = []
    for path in sorted((root / "mods").glob("*.pw.toml")):
        label = f"mods/{path.name}"
        try:
            metadata = tomllib.loads(path.read_text(encoding="utf-8"))
        except tomllib.TOMLDecodeError as error:
            raise ValueError(f"{label}: {error}") from error
        cf = metadata.get("update", {}).get("curseforge")
        if cf is not None:
            project, file = cf.get("project-id"), cf.get("file-id")
            if any(type(value) is not int or value <= 0 for value in (project, file)):
                raise ValueError(f"{label}: CurseForge project-id/file-id 无效")
        elif metadata.get("filename") in pack.OVERRIDE_MODS:
            continue
        elif pair := CURSEFORGE_IDS.get(path.name.removesuffix(".pw.toml")):
            project, file = pair
        else:
            unmapped.append(path.name)
            continue
        if projects.get(project) != file:
            message = f"{label}: CurseForge {project}/{file}，清单 fileID={projects.get(project)}"
            if project in PENDING_PROJECTS and project not in projects:
                warnings.append(message + "，该模组未进入客户端包")
            else:
                raise ValueError(message)
    if unmapped:
        warnings.append("mods/ 下缺少可离线核实的 CurseForge 映射: " + ", ".join(unmapped))
    return warnings


def checksum(path: Path) -> str:
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def allowed_path(name: str) -> bool:
    parts = name.split("/")
    if "\\" in name or ":" in name or any(not p or p in (".", "..") for p in parts):
        return False
    if name in REQUIRED:
        return True
    return (
        len(parts) >= 3 and parts[0] == "overrides" and parts[1] in pack.OVERRIDE_DIRS
        and not name.lower().endswith(".jar")
        and not pack.excluded(parts)
    )


def verify_archive(path: Path, version: str) -> None:
    with zipfile.ZipFile(path) as archive:
        names = set()
        nonempty = set()
        for item in archive.infolist():
            name = item.filename
            if (not allowed_path(name) or name.casefold() in names
                    or stat.S_ISLNK(item.external_attr >> 16) or item.orig_filename != name):
                raise ValueError(f"ZIP 路径非法、重复或不应随包分发: {name!r}")
            names.add(name.casefold())
            if item.file_size:
                nonempty.add(name)
        if missing := REQUIRED - nonempty:
            raise ValueError(f"ZIP 文件缺失或为空: {sorted(missing)}")
        if not any(name.startswith("overrides/config/") for name in nonempty):
            raise ValueError("ZIP 缺少非空配置 overrides/config/")
        bad_file = archive.testzip()
        if bad_file is not None:
            raise ValueError(f"ZIP 校验失败: {bad_file}")
        for filename in pack.OVERRIDE_MODS:
            try:
                with zipfile.ZipFile(io.BytesIO(archive.read(f"overrides/mods/{filename}"))) as jar:
                    if not jar.namelist() or jar.testzip() is not None:
                        raise ValueError(f"内置 JAR 为空或已损坏: {filename}")
            except zipfile.BadZipFile as error:
                raise ValueError(f"内置 JAR 已损坏: {filename}") from error
        manifest = pack.validate_manifest(json.loads(archive.read("manifest.json")))
        if manifest["version"] != version:
            raise ValueError(f"清单版本与预期 {version} 不符")


def verify_assets(directory: Path, version: str, expected: str) -> Path:
    path = directory / f"{pack.PACK_ID}-{version}.zip"
    sidecar = path.with_suffix(".zip.sha256")
    if set(directory.iterdir()) != {path, sidecar} or path.is_symlink() or sidecar.is_symlink():
        raise ValueError(f"产物目录应仅包含 {path.name} 及其 .sha256 文件")
    if checksum(path) != expected or sidecar.read_text("ascii") != f"{expected}  {path.name}\n":
        raise ValueError("SHA-256 校验失败")
    verify_archive(path, version)
    return path


def build_checked(root: Path, output: Path, version: str = "") -> tuple[Path, str]:
    manifest = pack.load_manifest(root / "manifest.json")
    for message in check_metadata(root, manifest):
        print("::warning::" + message.replace("%", "%25").replace("\n", "%0A").replace("\r", "%0D"))
    version = version or manifest["version"]
    manifest["version"] = version
    with tempfile.TemporaryDirectory() as tmp:
        source = Path(tmp) / "manifest.json"
        source.write_text(json.dumps(manifest), encoding="utf-8")
        path = pack.build(source, output, root=root)
    verify_archive(path, version)
    digest = checksum(path)
    path.with_suffix(".zip.sha256").write_text(f"{digest}  {path.name}\n", encoding="ascii", newline="\n")
    return path, digest


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=pack.ROOT)
    parser.add_argument("--output-dir", type=Path, default=pack.DEFAULT_OUTPUT_DIR)
    parser.add_argument("--version", default="")
    args = parser.parse_args()
    archive, sha256 = build_checked(args.root, args.output_dir, args.version)
    print(f"{archive.name} ({archive.stat().st_size} bytes) SHA-256: {sha256}")
    if os.environ.get("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            print(f"digest={sha256}", file=output)

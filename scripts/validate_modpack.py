"""Validate packwiz source files and build/verify Modrinth (.mrpack) + CurseForge (.zip) packs."""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
import re
import shutil
import stat
import subprocess
import tempfile
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_OUTPUT_DIR = ROOT / "dist"
PACK_ID = "Chapter-of-Meteor-New-Horizon"
EXPECTED_MC = "1.21.1"
EXPECTED_NEOFORGE = "21.1.268"

PACK_DIRS = ("config", "defaultconfigs", "kubejs", "local", "mods", "resourcepacks", "shaderpacks")
PACK_FILES = ("options.txt",)
ALLOWED_OVERRIDE_DIRS = set(PACK_DIRS)
FORBIDDEN_TOP_PREFIXES = (
    "server/",
    "simcreative/",
    "curvy_magic/",
    "tools/",
    "docs/",
    "scripts/",
    ".github/",
    ".git/",
    "dist/",
    "website/",
)

REQUIRED_SOURCE_FILES = {
    "kubejs/startup_scripts/alien_music_disc.js",
    "kubejs/startup_scripts/mbd2_machines.js",
    "kubejs/server_scripts/alien_disc_flawless_budding_quartz.js",
    "kubejs/server_scripts/mbd2_machines.js",
    "kubejs/server_scripts/simcreative_progression_recipes.js",
    "kubejs/assets/kubejs/lang/zh_cn.json",
    "kubejs/assets/kubejs/lang/en_us.json",
    "kubejs/assets/cmnh/lang/zh_cn.json",
    "kubejs/assets/cmnh/lang/en_us.json",
    "config/ftbquests/quests/data.snbt",
    "options.txt",
    "resourcepacks/CMNH-汉化补充包-1.21.1.zip",
    "resourcepacks/Minecraft-Mod-Language-Modpack-Converted-1.21.1.zip",
    "shaderpacks/photon_v1.4.zip",
}

REQUIRED_OVERRIDES = {f"overrides/{p}" for p in REQUIRED_SOURCE_FILES}

EXCLUDED_NAMES = {".gitkeep", ".ds_store", "thumbs.db", "desktop.ini", ".env", ".gitignore"}
EXCLUDED_DIR_NAMES = {
    ".git", ".github", ".vscode", ".idea", "__pycache__", "saves", "logs",
    "crash-reports", "screenshots", "cache", ".cache", "caches", "run", "build", "dist",
}
EXCLUDED_SUFFIXES = (".pw.toml", ".log", ".log.gz", ".py", ".pyc", ".ps1", ".bat", ".tmp", ".bak")


def checksum(path: Path, algorithm: str = "sha256") -> str:
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def safe_filename(value: str) -> str:
    return re.sub(r"[^A-Za-z0-9._+-]+", "_", value).strip("._") or "0.0.0"


def excluded(parts: list[str] | tuple[str, ...]) -> bool:
    return (
        any(part.lower() in EXCLUDED_DIR_NAMES for part in parts[:-1])
        or parts[-1].lower() in EXCLUDED_NAMES
        or parts[-1].lower().endswith(EXCLUDED_SUFFIXES)
    )


def load_pack_toml(root: Path) -> dict:
    pack_path = root / "pack.toml"
    if not pack_path.is_file():
        raise ValueError("缺少 pack.toml")
    data = tomllib.loads(pack_path.read_text(encoding="utf-8"))
    if data.get("pack-format") != "packwiz:1.1.0":
        raise ValueError('pack.toml 的 pack-format 必须为 "packwiz:1.1.0"')
    for field in ("name", "author", "version"):
        if not isinstance(data.get(field), str) or not data[field]:
            raise ValueError(f"pack.toml 缺少非空字符串字段 {field}")
    index = data.get("index")
    if not isinstance(index, dict) or index.get("file") != "index.toml":
        raise ValueError('pack.toml 的 [index].file 必须为 "index.toml"')
    versions = data.get("versions")
    if not isinstance(versions, dict):
        raise ValueError("pack.toml 缺少 [versions]")
    if versions.get("minecraft") != EXPECTED_MC:
        raise ValueError(f'pack.toml 的 versions.minecraft 必须为 "{EXPECTED_MC}"')
    if versions.get("neoforge") != EXPECTED_NEOFORGE:
        raise ValueError(f'pack.toml 的 versions.neoforge 必须为 "{EXPECTED_NEOFORGE}"')
    return data


def validate_source(root: Path) -> dict:
    """Validate packwiz source tree offline without needing the packwiz binary."""
    pack_data = load_pack_toml(root)

    index_path = root / "index.toml"
    if not index_path.is_file():
        raise ValueError("缺少 index.toml")
    index_data = tomllib.loads(index_path.read_text(encoding="utf-8"))
    if index_data.get("hash-format") != "sha256":
        raise ValueError('index.toml 的 hash-format 必须为 "sha256"')
    entries = index_data.get("files")
    if not isinstance(entries, list) or not entries:
        raise ValueError("index.toml 必须包含非空 [[files]] 列表")
    for entry in entries:
        rel = entry.get("file", "")
        if not isinstance(rel, str) or not rel:
            raise ValueError(f"index.toml 存在无效 file 条目: {entry!r}")
        if any(rel.startswith(prefix) for prefix in FORBIDDEN_TOP_PREFIXES):
            raise ValueError(f"index.toml 不应包含仓库/服务端文件: {rel}")

    if not (root / ".packwizignore").is_file():
        raise ValueError("缺少 .packwizignore")

    for rel in sorted(REQUIRED_SOURCE_FILES):
        target = root / rel
        if not target.is_file() or target.stat().st_size == 0:
            raise ValueError(f"缺少必需整合包文件或文件为空: {rel}")

    mods_dir = root / "mods"
    if not mods_dir.is_dir():
        raise ValueError("缺少 mods/ 目录")

    pw_files = sorted(mods_dir.glob("*.pw.toml"))
    if not pw_files:
        raise ValueError("mods/ 下没有任何 .pw.toml 元数据")

    seen_cf_projects: dict[int, str] = {}
    seen_filenames: dict[str, str] = {}
    pw_hashes: dict[tuple[str, str], str] = {}

    for pw_path in pw_files:
        label = f"mods/{pw_path.name}"
        try:
            meta = tomllib.loads(pw_path.read_text(encoding="utf-8"))
        except tomllib.TOMLDecodeError as exc:
            raise ValueError(f"{label}: {exc}") from exc
        for field in ("name", "filename"):
            if not isinstance(meta.get(field), str) or not meta[field]:
                raise ValueError(f"{label}: 缺少非空字段 {field}")
        if meta.get("side") not in {"both", "client", "server"}:
            raise ValueError(f"{label}: side 必须为 both/client/server")
        dl = meta.get("download")
        if not isinstance(dl, dict):
            raise ValueError(f"{label}: 缺少 [download]")
        fmt = dl.get("hash-format")
        digest = dl.get("hash")
        if fmt not in {"sha1", "sha256", "sha512"} or not isinstance(digest, str) or not digest:
            raise ValueError(f"{label}: [download] 哈希格式或值无效")
        if not dl.get("url") and dl.get("mode") != "metadata:curseforge":
            raise ValueError(f"{label}: [download] 必须提供 url 或 mode = 'metadata:curseforge'")

        pw_hashes[(fmt, digest.lower())] = pw_path.name
        fn_key = meta["filename"].casefold()
        if fn_key in seen_filenames:
            raise ValueError(f"{label}: filename 与 {seen_filenames[fn_key]} 重复: {meta['filename']}")
        seen_filenames[fn_key] = pw_path.name

        cf = meta.get("update", {}).get("curseforge")
        if cf is not None:
            pid, fid = cf.get("project-id"), cf.get("file-id")
            if any(type(v) is not int or v <= 0 for v in (pid, fid)):
                raise ValueError(f"{label}: CurseForge project-id/file-id 无效")
            if pid in seen_cf_projects:
                raise ValueError(f"{label}: CurseForge project-id {pid} 与 {seen_cf_projects[pid]} 重复")
            seen_cf_projects[pid] = pw_path.name

    for jar_path in sorted(mods_dir.glob("*.jar")):
        if jar_path.is_symlink() or not jar_path.is_file():
            raise ValueError(f"mods/ 只允许普通 JAR 文件: {jar_path.name}")
        if jar_path.name.casefold() in seen_filenames:
            raise ValueError(f"mods/{jar_path.name} 与 {seen_filenames[jar_path.name.casefold()]} 重复")
        for alg in ("sha1", "sha512"):
            h = checksum(jar_path, alg)
            if (alg, h) in pw_hashes:
                raise ValueError(f"mods/{jar_path.name} 与 {pw_hashes[(alg, h)]} 哈希重复")
        try:
            with zipfile.ZipFile(jar_path) as jar:
                if not jar.namelist() or jar.testzip() is not None:
                    raise ValueError(f"内置 JAR 为空或已损坏: mods/{jar_path.name}")
        except zipfile.BadZipFile as exc:
            raise ValueError(f"内置 JAR 已损坏: mods/{jar_path.name}") from exc

    return pack_data


def _allowed_override_path(name: str, allowed_top_files: set[str]) -> bool:
    if name in allowed_top_files:
        return True
    is_dir = name.endswith("/")
    clean = name.rstrip("/")
    parts = clean.split("/")
    if "\\" in name or ":" in name or any(not p or p in (".", "..") for p in parts):
        return False
    if parts[0] not in {"overrides", "client-overrides", "server-overrides"}:
        return False
    if is_dir:
        return len(parts) == 1 or parts[1] in ALLOWED_OVERRIDE_DIRS
    if len(parts) == 2:
        return parts[1] in PACK_FILES
    if len(parts) == 3 and parts[1] == "mods":
        return parts[2].lower().endswith(".jar")
    return (
        len(parts) >= 3
        and parts[1] in ALLOWED_OVERRIDE_DIRS
        and not clean.lower().endswith(".jar")
        and not excluded(parts[1:])
    )


def _check_archive_common(
    path: Path,
    allowed_top_files: set[str],
) -> tuple[zipfile.ZipFile, set[str]]:
    archive = zipfile.ZipFile(path)
    try:
        names: set[str] = set()
        nonempty: set[str] = set()
        for item in archive.infolist():
            name = item.filename
            if (
                not _allowed_override_path(name, allowed_top_files)
                or name.casefold() in names
                or stat.S_ISLNK(item.external_attr >> 16)
                or item.orig_filename != name
            ):
                raise ValueError(f"压缩包路径非法、重复或不应随包分发: {name!r}")
            names.add(name.casefold())
            if not name.endswith("/") and item.file_size:
                nonempty.add(name)
        if missing := REQUIRED_OVERRIDES - nonempty:
            raise ValueError(f"压缩包文件缺失或为空: {sorted(missing)}")
        if not any(n.startswith("overrides/config/") for n in nonempty):
            raise ValueError("压缩包缺少非空配置 overrides/config/")
        bad_file = archive.testzip()
        if bad_file is not None:
            raise ValueError(f"压缩包校验失败: {bad_file}")
        for filename in archive.namelist():
            if not filename.startswith("overrides/mods/") or filename.endswith("/"):
                continue
            try:
                with zipfile.ZipFile(io.BytesIO(archive.read(filename))) as jar:
                    if not jar.namelist() or jar.testzip() is not None:
                        raise ValueError(f"内置 JAR 为空或已损坏: {filename}")
            except zipfile.BadZipFile as exc:
                raise ValueError(f"内置 JAR 已损坏: {filename}") from exc
        return archive, nonempty
    except Exception:
        archive.close()
        raise


def verify_curseforge_zip(path: Path, version: str) -> dict:
    archive, nonempty = _check_archive_common(path, {"manifest.json", "modlist.html"})
    with archive:
        if "manifest.json" not in nonempty:
            raise ValueError("CurseForge ZIP 缺少 manifest.json")
        manifest = json.loads(archive.read("manifest.json"))
    if manifest.get("manifestType") != "minecraftModpack" or manifest.get("manifestVersion") != 1:
        raise ValueError("manifest.json 类型或版本无效")
    if manifest.get("overrides") != "overrides":
        raise ValueError('manifest.json 的 overrides 必须为 "overrides"')
    if manifest.get("version") != version:
        raise ValueError(f"CurseForge 清单版本 {manifest.get('version')!r} 与预期 {version!r} 不符")
    mc = manifest.get("minecraft", {})
    if mc.get("version") != EXPECTED_MC:
        raise ValueError(f"CurseForge 清单 Minecraft 版本无效: {mc.get('version')!r}")
    primary = [l for l in mc.get("modLoaders", []) if isinstance(l, dict) and l.get("primary")]
    if len(primary) != 1 or primary[0].get("id") != f"neoforge-{EXPECTED_NEOFORGE}":
        raise ValueError(f"CurseForge 清单主加载器无效: {primary!r}")
    files = manifest.get("files")
    if not isinstance(files, list) or not files:
        raise ValueError("CurseForge 清单 files 不能为空")
    seen_projects, seen_files = set(), set()
    for entry in files:
        pid, fid = entry.get("projectID"), entry.get("fileID")
        if type(pid) is not int or pid <= 0 or type(fid) is not int or fid <= 0:
            raise ValueError(f"CurseForge 清单条目无效: {entry!r}")
        if pid in seen_projects or fid in seen_files:
            raise ValueError(f"CurseForge 清单项目或文件重复: {entry!r}")
        seen_projects.add(pid)
        seen_files.add(fid)
    return manifest


def verify_mrpack(path: Path, version: str) -> dict:
    archive, nonempty = _check_archive_common(path, {"modrinth.index.json"})
    with archive:
        if "modrinth.index.json" not in nonempty:
            raise ValueError("Modrinth .mrpack 缺少 modrinth.index.json")
        index = json.loads(archive.read("modrinth.index.json"))
    if index.get("formatVersion") != 1 or index.get("game") != "minecraft":
        raise ValueError("modrinth.index.json 格式或游戏标识无效")
    if index.get("versionId") != version:
        raise ValueError(f"Modrinth versionId {index.get('versionId')!r} 与预期 {version!r} 不符")
    deps = index.get("dependencies", {})
    if deps.get("minecraft") != EXPECTED_MC or deps.get("neoforge") != EXPECTED_NEOFORGE:
        raise ValueError(f"Modrinth 依赖版本无效: {deps!r}")
    files = index.get("files")
    if not isinstance(files, list) or not files:
        raise ValueError("modrinth.index.json 的 files 不能为空")
    seen_paths = set()
    for entry in files:
        rel = entry.get("path", "")
        hashes = entry.get("hashes", {})
        downloads = entry.get("downloads", [])
        if not rel or rel in seen_paths or "\\" in rel or ".." in rel.split("/"):
            raise ValueError(f"Modrinth 文件路径无效或重复: {rel!r}")
        if not hashes.get("sha1") or not hashes.get("sha512"):
            raise ValueError(f"Modrinth 文件缺少 sha1/sha512 哈希: {rel!r}")
        if type(entry.get("fileSize")) is not int or entry["fileSize"] <= 0:
            raise ValueError(f"Modrinth 文件大小无效: {rel!r}")
        if not isinstance(downloads, list) or not downloads:
            raise ValueError(f"Modrinth 文件缺少下载链接: {rel!r}")
        seen_paths.add(rel)
    return index


def verify_release_assets(
    directory: Path,
    version: str,
    expected_mrpack_digest: str,
    expected_cf_digest: str,
) -> tuple[Path, Path]:
    safe_ver = safe_filename(version)
    mrpack = directory / f"{PACK_ID}-{safe_ver}.mrpack"
    mrpack_sidecar = directory / f"{mrpack.name}.sha256"
    cf_zip = directory / f"{PACK_ID}-{safe_ver}.zip"
    cf_sidecar = directory / f"{cf_zip.name}.sha256"
    expected_set = {mrpack, mrpack_sidecar, cf_zip, cf_sidecar}
    if set(directory.iterdir()) != expected_set or any(p.is_symlink() for p in expected_set):
        raise ValueError(f"产物目录应仅包含 {mrpack.name}、{cf_zip.name} 及其 .sha256 文件")
    if (
        checksum(mrpack) != expected_mrpack_digest
        or mrpack_sidecar.read_text("ascii") != f"{expected_mrpack_digest}  {mrpack.name}\n"
    ):
        raise ValueError("Modrinth .mrpack SHA-256 校验失败")
    if (
        checksum(cf_zip) != expected_cf_digest
        or cf_sidecar.read_text("ascii") != f"{expected_cf_digest}  {cf_zip.name}\n"
    ):
        raise ValueError("CurseForge .zip SHA-256 校验失败")
    verify_mrpack(mrpack, version)
    verify_curseforge_zip(cf_zip, version)
    return mrpack, cf_zip


def _stage_pack_tree(root: Path, staging: Path, version: str) -> None:
    pack_text = (root / "pack.toml").read_text(encoding="utf-8")
    patched, count = re.subn(
        r'^version\s*=\s*"[^"]*"',
        f'version = {json.dumps(version, ensure_ascii=False)}',
        pack_text,
        count=1,
        flags=re.MULTILINE,
    )
    if count != 1:
        raise ValueError("无法在 pack.toml 中定位 version 字段")
    (staging / "pack.toml").write_text(patched, encoding="utf-8", newline="\n")
    shutil.copy2(root / "index.toml", staging / "index.toml")
    shutil.copy2(root / ".packwizignore", staging / ".packwizignore")
    for fname in PACK_FILES:
        src = root / fname
        if src.is_file():
            shutil.copy2(src, staging / fname)
    for dname in PACK_DIRS:
        src = root / dname
        if src.is_dir():
            shutil.copytree(src, staging / dname)


def _run_packwiz(executable: str, args: list[str], cwd: Path, retries: int = 1) -> None:
    last_error = ""
    for attempt in range(1, retries + 1):
        result = subprocess.run(
            [executable, *args],
            cwd=cwd,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            stdin=subprocess.DEVNULL,
        )
        if result.returncode == 0:
            return
        last_error = (
            f"packwiz {' '.join(args)} 失败 (第 {attempt}/{retries} 次, rc={result.returncode}):\n"
            f"{result.stdout[-1000:]}\n{result.stderr[-1000:]}"
        )
    raise RuntimeError(last_error)


def build_checked(
    root: Path,
    output: Path,
    version: str = "",
    packwiz: str | None = None,
) -> tuple[Path, str, Path, str]:
    pack_data = validate_source(root)
    version = version or str(pack_data["version"])
    if not packwiz:
        raise ValueError("导出整合包需要提供 --packwiz 可执行文件路径")

    safe_ver = safe_filename(version)
    output.mkdir(parents=True, exist_ok=True)
    mrpack_path = output / f"{PACK_ID}-{safe_ver}.mrpack"
    cf_zip_path = output / f"{PACK_ID}-{safe_ver}.zip"

    with tempfile.TemporaryDirectory() as tmp:
        tmp_path = Path(tmp)
        staging = tmp_path / "pack"
        staging.mkdir()
        tmp_mrpack = tmp_path / mrpack_path.name
        tmp_cf_zip = tmp_path / cf_zip_path.name
        _stage_pack_tree(root, staging, version)
        _run_packwiz(packwiz, ["refresh"], staging)
        _run_packwiz(
            packwiz,
            ["modrinth", "export", "--restrictDomains=false", "-o", str(tmp_mrpack)],
            staging,
            retries=3,
        )
        _run_packwiz(
            packwiz,
            ["curseforge", "export", "-o", str(tmp_cf_zip)],
            staging,
            retries=3,
        )
        verify_mrpack(tmp_mrpack, version)
        verify_curseforge_zip(tmp_cf_zip, version)
        shutil.copy2(tmp_mrpack, mrpack_path)
        shutil.copy2(tmp_cf_zip, cf_zip_path)

    mrpack_digest = checksum(mrpack_path)
    cf_digest = checksum(cf_zip_path)
    (output / f"{mrpack_path.name}.sha256").write_text(
        f"{mrpack_digest}  {mrpack_path.name}\n", encoding="ascii", newline="\n"
    )
    (output / f"{cf_zip_path.name}.sha256").write_text(
        f"{cf_digest}  {cf_zip_path.name}\n", encoding="ascii", newline="\n"
    )
    return mrpack_path, mrpack_digest, cf_zip_path, cf_digest


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT_DIR)
    parser.add_argument("--version", default="")
    parser.add_argument("--packwiz", help="packwiz executable to export .mrpack and .zip")
    parser.add_argument("--offline", action="store_true", help="only validate source files offline")
    args = parser.parse_args()

    if args.offline or not args.packwiz:
        pack_data = validate_source(args.root)
        print(f"Packwiz 源校验通过: {pack_data['name']} v{pack_data['version']}")
        return

    mrpack, mr_sha, cf_zip, cf_sha = build_checked(
        args.root, args.output_dir, args.version, args.packwiz
    )
    print(f"{mrpack.name} ({mrpack.stat().st_size} bytes) SHA-256: {mr_sha}")
    print(f"{cf_zip.name} ({cf_zip.stat().st_size} bytes) SHA-256: {cf_sha}")
    if os.environ.get("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as handle:
            print(f"digest={mr_sha}:{cf_sha}", file=handle)
            print(f"mrpack_digest={mr_sha}", file=handle)
            print(f"cf_digest={cf_sha}", file=handle)


if __name__ == "__main__":
    main()

"""Resolve repository JARs into exact CurseForge downloads or bundled files."""

import hashlib
import shutil
import subprocess
import tempfile
import tomllib
from pathlib import Path

# Verified against the official files. Keep these downloads available offline too.
KNOWN_SHA1 = {
    "b3b022a604ef2498d02180bebce08f67969366f6": (1745540, 9848935),  # DungeonConfig
    "c795402c73988ed0c03ce61767f9606aa1d606d8": (238086, 9396059),  # KubeJS
}


def detect(jars: list[Path], executable: str) -> list[dict]:
    # packwiz removes matched JARs, so give it disposable copies only.
    with tempfile.TemporaryDirectory() as directory:
        cwd = Path(directory)
        mods = cwd / "mods"
        mods.mkdir()
        for i, jar in enumerate(jars):
            shutil.copyfile(jar, mods / f"{i}.jar")
        (cwd / "pack.toml").write_text(
            'name = "CMNH"\npack-format = "packwiz:1.1.0"\n[index]\nfile = "index.toml"\n'
            '[versions]\nminecraft = "1.21.1"\nneoforge = "21.1.268"\n', encoding="utf-8")
        (cwd / "index.toml").write_text('hash-format = "sha256"\n', encoding="utf-8")
        try:
            result = subprocess.run(
                [executable, "curseforge", "detect"], cwd=cwd, timeout=90,
                capture_output=True, encoding="utf-8", errors="replace", stdin=subprocess.DEVNULL)
        except (OSError, subprocess.TimeoutExpired) as error:
            print(f"::warning::packwiz 不可用，按离线结果打包: {error}")
            return []
        # Some API failures are reported on stdout with exit code 0.
        if result.returncode or "Detection complete!" not in result.stdout:
            print("::warning::CurseForge 指纹查询未完成，按离线结果打包")
            print(result.stdout[-500:], result.stderr[-500:])
            return []
        records = [tomllib.loads(p.read_text("utf-8")) for p in mods.glob("*.pw.toml")]
        print(f"::notice::CurseForge 在线识别返回 {len(records)} 份元数据，正在核对文件哈希")
        return records


def resolve_jars(root: Path, manifest: dict, packwiz: str | None) -> list[Path]:
    mods = root / "mods"
    jars = sorted(p for p in mods.iterdir() if p.suffix.lower() == ".jar")
    if mods.is_symlink() or any(p.is_symlink() or not p.is_file() for p in jars):
        raise ValueError("mods/ 只允许普通 JAR 文件")
    hashes = {("sha1", h): pair for h, pair in KNOWN_SHA1.items()}
    metadata = [tomllib.loads(p.read_text("utf-8")) for p in mods.glob("*.pw.toml")]
    if packwiz and jars:
        metadata.extend(detect(jars, packwiz))
    for mod in metadata:
        cf = mod.get("update", {}).get("curseforge")
        download = mod.get("download", {})
        if not cf or download.get("hash-format") not in {"sha1", "sha256", "sha512"}:
            continue
        key = (download["hash-format"], download["hash"].lower())
        pair = (cf["project-id"], cf["file-id"])
        if hashes.setdefault(key, pair) != pair:
            raise ValueError(f"同一 JAR 对应多个 CurseForge 文件: {pair} / {hashes[key]}")

    projects = {e["projectID"]: e["fileID"] for e in manifest["files"]}
    bundled = []
    formats = {algorithm for algorithm, _ in hashes}
    for jar in jars:
        digests = {algorithm: hashlib.new(algorithm) for algorithm in formats}
        with jar.open("rb") as stream:
            for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                for digest in digests.values():
                    digest.update(chunk)
        matches = {hashes[key] for alg, digest in digests.items()
                   if (key := (alg, digest.hexdigest())) in hashes}
        if not matches:
            print(f"内置 {jar.name}（无已核实的 CurseForge 匹配）")
            bundled.append(jar)
            continue
        if len(matches) > 1:
            raise ValueError(f"{jar.name}: 多个 CurseForge 匹配 {matches}")
        project, file = matches.pop()
        if project not in projects:
            manifest["files"].append({"projectID": project, "fileID": file,
                                      "required": True, "isLocked": False})
            projects[project] = file
        elif projects[project] != file:
            raise ValueError(f"{jar.name}: 项目 {project} 的文件 {file} 与清单 {projects[project]} 冲突")
        print(f"清单下载 {jar.name} → {project}/{file}")
    if packwiz:
        print(f"::notice::仓库 JAR 共 {len(jars)} 个，清单下载 {len(jars)-len(bundled)} 个，内置 {len(bundled)} 个")
    return bundled

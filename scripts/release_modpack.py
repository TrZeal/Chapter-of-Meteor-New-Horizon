"""Select builds and publish verified GitHub Release assets (.mrpack + CurseForge .zip)."""

import argparse
import base64
import json
import os
import re
import subprocess
from pathlib import Path
from urllib.parse import quote

from validate_modpack import verify_release_assets

NUMBER = r"(?:0|[1-9][0-9]*)"
IDENTIFIER = rf"(?:{NUMBER}|[0-9]*[A-Za-z-][0-9A-Za-z-]*)"
SEMVER = re.compile(
    rf"v?({NUMBER}\.{NUMBER}\.{NUMBER}"
    rf"(?P<pre>-{IDENTIFIER}(?:\.{IDENTIFIER})*)?"
    r"(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?)"
)


def version_info(tag: str) -> tuple[str, bool]:
    match = SEMVER.fullmatch(tag)
    if not match:
        raise ValueError(f"需要 SemVer Tag，例如 v1.2.3 或 v1.2.3-rc.1，收到 {tag!r}")
    return match[1], bool(match["pre"])


def release_tag(event: str, ref: str, requested: str, deleted: bool = False) -> str | None:
    """None skips the build. An empty string means a test build."""
    if event == "push":
        if deleted:
            return None
        if ref.startswith("refs/tags/"):
            tag = ref.removeprefix("refs/tags/")
            return tag if SEMVER.fullmatch(tag) else None
    if event == "workflow_dispatch" and requested:
        version_info(requested)
        return requested
    return ""


def github_get(endpoint: str) -> dict | None:
    result = subprocess.run(
        ["gh", "api", "repos/{owner}/{repo}/" + endpoint],
        capture_output=True, text=True, encoding="utf-8",
    )
    if result.returncode:
        if "(HTTP 404)" in result.stderr:
            return None
        raise RuntimeError(result.stderr.strip())
    return json.loads(result.stdout)


def resolve_tag(tag: str) -> str:
    """Peel a remote tag to its commit, including annotated tags."""
    version_info(tag)
    ref = github_get("git/ref/tags/" + quote(tag, safe=""))
    if not ref:
        raise ValueError(f"远端 Tag 不存在: {tag}")
    obj = ref["object"]
    while obj["type"] == "tag":
        obj = github_get("git/tags/" + obj["sha"])["object"]
    if obj["type"] != "commit" or not re.fullmatch("[0-9a-f]{40}", obj["sha"]):
        raise ValueError(f"Tag 未指向提交: {tag}")
    return obj["sha"]


START = "<!-- cmnh:build:start -->"
END = "<!-- cmnh:build:end -->"
CHANGELOG_PATH = Path(__file__).resolve().parent.parent / "docs" / "整合包更新记录.md"


def changelog_section(version: str, sha: str = "", path: Path = CHANGELOG_PATH) -> str:
    text = ""
    if path.is_file():
        text = path.read_text(encoding="utf-8")
    elif sha:
        try:
            endpoint = f"contents/docs/{quote('整合包更新记录.md', safe='')}?ref={quote(sha, safe='')}"
            data = github_get(endpoint)
            if data and data.get("content"):
                text = base64.b64decode(data["content"]).decode("utf-8")
        except Exception:
            text = ""
    if not text:
        return ""
    pattern = re.compile(
        rf"^## v{re.escape(version)}(?:\b|（|\s).*?(?=^## v|\Z)",
        re.MULTILINE | re.DOTALL,
    )
    match = pattern.search(text)
    return match.group(0).strip() if match else ""


def release_notes(
    body: str,
    version: str,
    sha: str,
    mrpack: Path,
    mrpack_digest: str,
    cf_zip: Path,
    cf_digest: str,
) -> str:
    block = (
        f"{START}\n### Packwiz 客户端构建 {version}\n\n"
        f"- 提交 `{sha}`\n"
        f"- Modrinth 包 `{mrpack.name}`（{mrpack.stat().st_size} 字节）\n"
        f"  - SHA-256 `{mrpack_digest}`\n"
        f"- CurseForge 包 `{cf_zip.name}`（{cf_zip.stat().st_size} 字节）\n"
        f"  - SHA-256 `{cf_digest}`\n{END}"
    )
    if START not in body and END not in body:
        return body + ("\n\n" if body else "") + block
    if body.count(START) != 1 or body.count(END) != 1 or body.index(END) < body.index(START):
        raise ValueError("Release 自动说明标记不成对，请检查后再重发")
    return body.partition(START)[0] + block + body.partition(END)[2]


def publish(
    tag: str,
    sha: str,
    directory: Path,
    mrpack_digest: str,
    cf_digest: str,
) -> None:
    version, prerelease = version_info(tag)
    mrpack, cf_zip = verify_release_assets(directory, version, mrpack_digest, cf_digest)
    if resolve_tag(tag) != sha:
        raise ValueError(f"Tag {tag} 已移动，拒绝发布提交 {sha}")
    existing = github_get("releases/tags/" + quote(tag, safe=""))
    body = (existing or {}).get("body") or changelog_section(version, sha)
    notes = release_notes(body, version, sha, mrpack, mrpack_digest, cf_zip, cf_digest)
    assets = [
        str(mrpack), str(mrpack) + ".sha256",
        str(cf_zip), str(cf_zip) + ".sha256",
    ]
    if existing is None:
        command = ["gh", "release", "create", tag, "--verify-tag", "--target", sha, *assets]
        if prerelease:
            command.append("--prerelease")
    else:
        subprocess.run(["gh", "release", "upload", tag, "--clobber", *assets], check=True)
        command = ["gh", "release", "edit", tag, f"--prerelease={str(prerelease).lower()}"]
    subprocess.run([*command, "--notes-file", "-"], input=notes, encoding="utf-8", check=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("plan", "publish"))
    args = parser.parse_args()
    event = os.environ["GITHUB_EVENT_NAME"]
    tag = release_tag(event, os.environ["GITHUB_REF"], os.getenv("RELEASE_TAG", ""))
    if args.action == "plan":
        if tag is None:
            print("跳过非 SemVer Tag")
            return
        sha = resolve_tag(tag) if tag and event == "workflow_dispatch" else os.environ["GITHUB_SHA"]
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            print("build=true", file=output)
            print(f"tag={tag}", file=output)
            print(f"version={tag.removeprefix('v')}", file=output)
            print(f"sha={sha}", file=output)
    else:
        if not tag:
            raise ValueError("当前事件不能发布")
        if "MRPACK_DIGEST" in os.environ and "CF_DIGEST" in os.environ:
            mrpack_digest = os.environ["MRPACK_DIGEST"]
            cf_digest = os.environ["CF_DIGEST"]
        else:
            raw_digest = os.environ["DIGEST"]
            if ":" not in raw_digest:
                raise ValueError(f"DIGEST 应包含 mrpack:cf 双摘要，收到 {raw_digest!r}")
            mrpack_digest, cf_digest = raw_digest.split(":", 1)
        publish(
            tag,
            os.environ["BUILD_SHA"],
            Path(os.environ["ASSETS"]),
            mrpack_digest,
            cf_digest,
        )


if __name__ == "__main__":
    main()

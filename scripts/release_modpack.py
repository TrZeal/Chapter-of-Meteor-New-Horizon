"""Select builds and publish verified GitHub Release assets."""

import argparse
import json
import os
import re
import subprocess
from pathlib import Path
from urllib.parse import quote

from validate_modpack import verify_assets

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
    result = subprocess.run(["gh", "api", "repos/{owner}/{repo}/" + endpoint],
                            capture_output=True, text=True, encoding="utf-8")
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


def release_notes(body: str, version: str, sha: str, path: Path, digest: str) -> str:
    block = (
        f"{START}\n### CurseForge 客户端 {version}\n\n"
        f"- 提交 `{sha}`\n"
        f"- 文件 `{path.name}`（{path.stat().st_size} 字节）\n"
        f"- SHA-256 `{digest}`\n{END}"
    )
    if START not in body and END not in body:
        return body + ("\n\n" if body else "") + block
    if body.count(START) != 1 or body.count(END) != 1 or body.index(END) < body.index(START):
        raise ValueError("Release 自动说明标记不成对，请检查后再重发")
    return body.partition(START)[0] + block + body.partition(END)[2]


def publish(tag: str, sha: str, directory: Path, digest: str) -> None:
    version, prerelease = version_info(tag)
    path = verify_assets(directory, version, digest)
    if resolve_tag(tag) != sha:
        raise ValueError(f"Tag {tag} 已移动，拒绝发布提交 {sha}")
    existing = github_get("releases/tags/" + quote(tag, safe=""))
    body = (existing or {}).get("body") or ""
    notes = release_notes(body, version, sha, path, digest)
    assets = [str(path), str(path) + ".sha256"]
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
        publish(tag, os.environ["BUILD_SHA"], Path(os.environ["ASSETS"]), os.environ["DIGEST"])


if __name__ == "__main__":
    main()

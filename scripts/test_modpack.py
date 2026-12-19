"""Offline checks for the CurseForge workflow. No Git tags or Releases are created."""

import hashlib
import json
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

import build_curseforge_pack as pack
from validate_modpack import build_checked, check_metadata, verify_assets
from release_modpack import publish, release_tag, resolve_tag, version_info


class EventTests(unittest.TestCase):
    @patch("subprocess.run")
    def test_rebuild_resolves_annotated_tags_and_rejects_missing_tags(self, gh):
        gh.side_effect = [
            subprocess.CompletedProcess([], 0, json.dumps({"object": {"type": "tag", "sha": "a" * 40}})),
            subprocess.CompletedProcess([], 0, json.dumps({"object": {"type": "commit", "sha": "b" * 40}})),
            subprocess.CompletedProcess([], 1, "", "gh: Not Found (HTTP 404)"),
        ]
        self.assertEqual(resolve_tag("v1.2.3"), "b" * 40)
        with self.assertRaisesRegex(ValueError, "v3.0.0"):
            resolve_tag("v3.0.0")

    def test_only_version_push_or_explicit_dispatch_can_publish(self):
        ref = "refs/tags/v1.2.3"
        self.assertEqual(release_tag("push", ref, ""), "v1.2.3")
        self.assertEqual(release_tag("workflow_dispatch", ref, ""), "")
        self.assertEqual(release_tag("workflow_dispatch", ref, "2.0.0-rc.1"), "2.0.0-rc.1")
        self.assertEqual(release_tag("push", "refs/heads/v1.2.3", ""), "")
        self.assertEqual(release_tag("pull_request", ref, "v1.2.3"), "")
        self.assertIsNone(release_tag("push", ref, "", deleted=True))

    def test_semver_and_invalid_input(self):
        self.assertEqual(version_info("v0.1.0+build-01"), ("0.1.0+build-01", False))
        self.assertEqual(version_info("1.2.3-beta.1+foo"), ("1.2.3-beta.1+foo", True))
        self.assertEqual(version_info("v1.2.3-0.01a"), ("1.2.3-0.01a", True))
        for tag in ("V1.2.3", "v01.0.1", "v1.0.1-01", "1.2.3-a..b", "1.2.3+",
                    "latest", "v1.2", "v1.2.3\n", "1.2.3/next", "v1.2.３"):
            with self.subTest(tag=tag):
                self.assertIsNone(release_tag("push", "refs/tags/" + tag, ""))
                with self.assertRaisesRegex(ValueError, "SemVer"):
                    release_tag("workflow_dispatch", "refs/heads/main", tag)


class MetadataTests(unittest.TestCase):
    def test_reports_unmapped_sources_but_blocks_broken_ids(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            mods = root / "mods"
            mods.mkdir()
            (mods / "unknown.pw.toml").write_text('[update.modrinth]\nmod-id="abc"', "utf-8")
            (mods / "ae2.pw.toml").write_text('[update.modrinth]\nmod-id="XxWD5pD3"', "utf-8")
            manifest = {"files": [{"projectID": 223794, "fileID": 7027323}]}
            warnings = check_metadata(root, manifest)
            self.assertTrue(any("unknown.pw.toml" in item for item in warnings))
            self.assertFalse(any("ae2.pw.toml" in item for item in warnings))
            (mods / "bad.pw.toml").write_text(
                "[update.curseforge]\nproject-id=223794\nfile-id=42", "utf-8")
            with self.assertRaisesRegex(ValueError, "bad.pw.toml"):
                check_metadata(root, manifest)


class PackageTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.output = Path(temp.name) / "dist"

    def test_new_jars_are_matched_by_content_and_others_bundled(self):
        root = self.output.parent
        (root / "mods").mkdir()
        (root / "options.txt").write_text("test")
        for name in ("local.jar", "renamed.jar"):
            with zipfile.ZipFile(root / "mods" / name, "w") as jar:
                jar.writestr("data", name)
        matched = root / "mods/renamed.jar"
        digest = hashlib.sha1(matched.read_bytes()).hexdigest()

        def detect(args, *, cwd, **kwargs):
            self.assertNotEqual(cwd, root)
            (cwd / "mods/detected.pw.toml").write_text(
                f'[download]\nhash-format="sha1"\nhash="{digest}"\n'
                '[update.curseforge]\nproject-id=123\nfile-id=456\n')
            return subprocess.CompletedProcess(args, 0, "Detection complete!")

        with patch("subprocess.run", side_effect=detect):
            path = pack.build(pack.DEFAULT_MANIFEST, self.output, root=root, packwiz="packwiz")
        with zipfile.ZipFile(path) as archive:
            self.assertIn("overrides/mods/local.jar", archive.namelist())
            self.assertNotIn("overrides/mods/renamed.jar", archive.namelist())
            entries = json.loads(archive.read("manifest.json"))["files"]
            self.assertEqual([f["fileID"] for f in entries if f["projectID"] == 123], [456])
        self.assertTrue(matched.exists())
        with patch("subprocess.run", side_effect=FileNotFoundError):
            path = pack.build(pack.DEFAULT_MANIFEST, self.output, root=root, packwiz="packwiz")
        with zipfile.ZipFile(path) as archive:
            self.assertIn("overrides/mods/renamed.jar", archive.namelist())

    def test_build_versions_the_zip_without_changing_source(self):
        before = pack.DEFAULT_MANIFEST.read_bytes()
        version = "1.2.3-rc.1+build.2"
        path, digest = build_checked(pack.ROOT, self.output, version)
        self.assertEqual(pack.DEFAULT_MANIFEST.read_bytes(), before)
        self.assertEqual(path.name, f"Chapter-of-Meteor-New-Horizon-{version}.zip")
        self.assertEqual(hashlib.sha256(path.read_bytes()).hexdigest(), digest)
        self.assertEqual(verify_assets(self.output, version, digest), path)
        with zipfile.ZipFile(path) as archive:
            self.assertEqual(json.loads(archive.read("manifest.json"))["version"], version)
            jars = [n for n in archive.namelist() if n.endswith(".jar")]
            self.assertTrue(all(n.startswith("overrides/mods/") for n in jars))
            self.assertEqual(len(jars), len(set(jars)))

    def test_rejects_incomplete_or_unsafe_packages_even_with_matching_checksum(self):
        version = "1.0.0"
        path, _ = build_checked(pack.ROOT, self.output, version)
        with zipfile.ZipFile(path) as archive:
            files = {name: archive.read(name) for name in archive.namelist()}
        for name in ("overrides/options.txt", "overrides/mods/unexpected.txt",
                     "overrides/kubejs/server_scripts/cmnh_voltage_templates.js",
                     "overrides/kubejs/assets/cmnh/lang/zh_cn.json", "overrides/config/../escape",
                     "overrides/config/logs/latest.log", "overrides/config/extra.pw.toml",
                     "overrides/config/cache/file", "overrides/config/C:bad", "server/README.md"):
            with self.subTest(name=name):
                damaged = files.copy()
                if name in damaged:
                    del damaged[name]
                else:
                    damaged[name] = b"unexpected"
                with zipfile.ZipFile(path, "w") as archive:
                    for member, data in damaged.items():
                        archive.writestr(member, data)
                digest = hashlib.sha256(path.read_bytes()).hexdigest()
                path.with_suffix(".zip.sha256").write_text(f"{digest}  {path.name}\n", "ascii")
                with self.assertRaises(ValueError):
                    verify_assets(self.output, version, digest)

    def test_rejects_bad_digest_and_corrupt_zip(self):
        path, digest = build_checked(pack.ROOT, self.output, "1.0.0")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            verify_assets(self.output, "1.0.0", "0" * 64)
        path.with_suffix(".zip.sha256").write_text("wrong", "ascii")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            verify_assets(self.output, "1.0.0", digest)
        path.write_bytes(b"truncated")
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        path.with_suffix(".zip.sha256").write_text(f"{digest}  {path.name}\n", "ascii")
        with self.assertRaises(zipfile.BadZipFile):
            verify_assets(self.output, "1.0.0", digest)

    def test_rejects_corrupted_embedded_jar(self):
        path, _ = build_checked(pack.ROOT, self.output, "1.0.0")
        with zipfile.ZipFile(path) as archive:
            files = {name: archive.read(name) for name in archive.namelist()}
        files["overrides/mods/damaged.jar"] = b"damaged"
        with zipfile.ZipFile(path, "w") as archive:
            for name, data in files.items():
                archive.writestr(name, data)
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        path.with_suffix(".zip.sha256").write_text(f"{digest}  {path.name}\n", "ascii")
        with self.assertRaisesRegex(ValueError, "JAR"):
            verify_assets(self.output, "1.0.0", digest)


class ReleaseTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.output = Path(temp.name)
        self.sha = "e" * 40
        self.remote = subprocess.CompletedProcess([], 0, json.dumps({
            "object": {"type": "commit", "sha": self.sha}
        }))
        self.ok = subprocess.CompletedProcess([], 0, "")

    @patch("subprocess.run")
    def test_first_release_and_repeat_preserve_manual_notes(self, gh):
        tag = "v1.2.3-rc.1"
        path, digest = build_checked(pack.ROOT, self.output, "1.2.3-rc.1")
        gh.side_effect = [self.remote, subprocess.CompletedProcess([], 1, "", "gh: Not Found (HTTP 404)"), self.ok]
        publish(tag, self.sha, self.output, digest)
        create = gh.call_args
        self.assertEqual(create.args[0][:4], ["gh", "release", "create", tag])
        for option in ("--verify-tag", "--prerelease", str(path), str(path) + ".sha256"):
            self.assertIn(option, create.args[0])
        notes = create.kwargs["input"]
        for field in ("1.2.3-rc.1", self.sha, digest, str(path.stat().st_size)):
            self.assertIn(field, notes)

        original = "手写更新日志\n" + notes + "\n补充说明"
        existing = json.dumps({"body": original.replace(digest, "old")})
        gh.side_effect = [self.remote, subprocess.CompletedProcess([], 0, existing), self.ok, self.ok]
        publish(tag, self.sha, self.output, digest)
        upload, edit = gh.call_args_list[-2:]
        self.assertEqual(upload.args[0][:4], ["gh", "release", "upload", tag])
        self.assertIn("--clobber", upload.args[0])
        self.assertEqual(edit.args[0][:4], ["gh", "release", "edit", tag])
        self.assertEqual(edit.kwargs["input"], original)

    @patch("subprocess.run")
    def test_stable_release_appends_to_unmarked_notes(self, gh):
        _, digest = build_checked(pack.ROOT, self.output, "1.2.3")
        gh.side_effect = [self.remote, subprocess.CompletedProcess([], 0, '{"body":"Changes"}'),
                          self.ok, self.ok]
        publish("v1.2.3", self.sha, self.output, digest)
        self.assertIn("--prerelease=false", gh.call_args.args[0])
        self.assertTrue(gh.call_args.kwargs["input"].startswith("Changes\n\n"))

    @patch("subprocess.run")
    def test_bad_digest_or_moved_tag_prevents_publication(self, gh):
        _, digest = build_checked(pack.ROOT, self.output, "1.2.3")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            publish("v1.2.3", self.sha, self.output, "0" * 64)
        gh.assert_not_called()
        gh.side_effect = [self.remote]
        with self.assertRaisesRegex(ValueError, "Tag"):
            publish("v1.2.3", "f" * 40, self.output, digest)

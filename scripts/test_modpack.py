"""Offline checks for the packwiz dual-export workflow. No Git tags or Releases are created."""

import hashlib
import json
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

import validate_modpack as vm
from release_modpack import publish, release_tag, resolve_tag, version_info


def _make_sample_archives(output: Path, version: str) -> tuple[Path, str, Path, str]:
    safe_ver = vm.safe_filename(version)
    mrpack = output / f"{vm.PACK_ID}-{safe_ver}.mrpack"
    cf_zip = output / f"{vm.PACK_ID}-{safe_ver}.zip"

    jar_buf_path = output / "_sample.jar"
    with zipfile.ZipFile(jar_buf_path, "w") as jar:
        jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n")
    jar_bytes = jar_buf_path.read_bytes()
    jar_buf_path.unlink()

    mr_index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": version,
        "name": "星之篇章：新视野",
        "dependencies": {"minecraft": vm.EXPECTED_MC, "neoforge": vm.EXPECTED_NEOFORGE},
        "files": [
            {
                "path": "mods/ae2.jar",
                "hashes": {"sha1": "a" * 40, "sha512": "b" * 128},
                "downloads": ["https://cdn.modrinth.com/data/test/ae2.jar"],
                "fileSize": 12345,
            }
        ],
    }
    cf_manifest = {
        "minecraft": {
            "version": vm.EXPECTED_MC,
            "modLoaders": [{"id": f"neoforge-{vm.EXPECTED_NEOFORGE}", "primary": True}],
        },
        "manifestType": "minecraftModpack",
        "manifestVersion": 1,
        "name": "星之篇章：新视野",
        "version": version,
        "author": "TrZeal",
        "files": [{"projectID": 223794, "fileID": 9676922, "required": True}],
        "overrides": "overrides",
    }

    with zipfile.ZipFile(mrpack, "w") as z:
        z.writestr("modrinth.index.json", json.dumps(mr_index))
        for rel in sorted(vm.REQUIRED_OVERRIDES):
            z.writestr(rel, "ok")
        z.writestr("overrides/mods/CMNHcore-0.11.23.jar", jar_bytes)

    with zipfile.ZipFile(cf_zip, "w") as z:
        z.writestr("manifest.json", json.dumps(cf_manifest))
        z.writestr("modlist.html", "<ul></ul>")
        for rel in sorted(vm.REQUIRED_OVERRIDES):
            z.writestr(rel, "ok")
        z.writestr("overrides/mods/CMNHcore-0.11.23.jar", jar_bytes)

    mr_digest = vm.checksum(mrpack)
    cf_digest = vm.checksum(cf_zip)
    (output / f"{mrpack.name}.sha256").write_text(f"{mr_digest}  {mrpack.name}\n", "ascii")
    (output / f"{cf_zip.name}.sha256").write_text(f"{cf_digest}  {cf_zip.name}\n", "ascii")
    return mrpack, mr_digest, cf_zip, cf_digest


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


class SourceTests(unittest.TestCase):
    def test_repository_packwiz_source_is_valid(self):
        pack_data = vm.validate_source(vm.ROOT)
        self.assertEqual(pack_data["pack-format"], "packwiz:1.1.0")
        self.assertEqual(pack_data["versions"]["minecraft"], vm.EXPECTED_MC)
        self.assertEqual(pack_data["versions"]["neoforge"], vm.EXPECTED_NEOFORGE)

    def test_rejects_server_leak_or_duplicate_mod_jar(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "pack.toml").write_text(
                'name = "Test"\nauthor = "A"\nversion = "1.0.0"\npack-format = "packwiz:1.1.0"\n'
                '[index]\nfile = "index.toml"\nhash-format = "sha256"\n'
                f'[versions]\nminecraft = "{vm.EXPECTED_MC}"\nneoforge = "{vm.EXPECTED_NEOFORGE}"\n',
                "utf-8",
            )
            (root / ".packwizignore").write_text("server/\n", "utf-8")
            (root / "index.toml").write_text(
                'hash-format = "sha256"\n[[files]]\nfile = "server/_start.bat"\nhash = "00"\n',
                "utf-8",
            )
            with self.assertRaisesRegex(ValueError, "server/_start.bat"):
                vm.validate_source(root)

            (root / "index.toml").write_text(
                'hash-format = "sha256"\n[[files]]\nfile = "options.txt"\nhash = "00"\n',
                "utf-8",
            )
            for rel in vm.REQUIRED_SOURCE_FILES:
                p = root / rel
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text("ok", "utf-8")
            (root / "mods").mkdir()
            (root / "mods/ae2.pw.toml").write_text(
                'name = "AE2"\nfilename = "ae2.jar"\nside = "both"\n'
                '[download]\nhash-format = "sha1"\nhash = "abc"\nmode = "metadata:curseforge"\n'
                '[update.curseforge]\nproject-id = 223794\nfile-id = 9676922\n',
                "utf-8",
            )
            with zipfile.ZipFile(root / "mods/ae2.jar", "w") as jar:
                jar.writestr("data", "x")
            with self.assertRaisesRegex(ValueError, "重复"):
                vm.validate_source(root)


class ArchiveTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.output = Path(temp.name)

    def test_valid_dual_assets_pass_verification(self):
        version = "1.2.3-rc.1+build.2"
        mrpack, mr_sha, cf_zip, cf_sha = _make_sample_archives(self.output, version)
        self.assertEqual(
            vm.verify_release_assets(self.output, version, mr_sha, cf_sha),
            (mrpack, cf_zip),
        )

    def test_rejects_unsafe_paths_and_missing_overrides_in_both_formats(self):
        version = "1.0.0"
        mrpack, _, cf_zip, _ = _make_sample_archives(self.output, version)
        for archive_path, verifier in ((mrpack, vm.verify_mrpack), (cf_zip, vm.verify_curseforge_zip)):
            with zipfile.ZipFile(archive_path) as z:
                original = {n: z.read(n) for n in z.namelist()}
            for name in (
                "overrides/options.txt",
                "overrides/mods/unexpected.txt",
                "overrides/kubejs/server_scripts/mbd2_machines.js",
                "overrides/config/../escape",
                "overrides/config/logs/latest.log",
                "overrides/config/extra.pw.toml",
                "server/_start.bat",
            ):
                with self.subTest(archive=archive_path.name, name=name):
                    damaged = original.copy()
                    if name in damaged:
                        del damaged[name]
                    else:
                        damaged[name] = b"unexpected"
                    with zipfile.ZipFile(archive_path, "w") as z:
                        for member, data in damaged.items():
                            z.writestr(member, data)
                    with self.assertRaises(ValueError):
                        verifier(archive_path, version)

    def test_rejects_bad_digest_and_corrupted_embedded_jar(self):
        version = "1.0.0"
        mrpack, mr_sha, cf_zip, cf_sha = _make_sample_archives(self.output, version)
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            vm.verify_release_assets(self.output, version, "0" * 64, cf_sha)
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            vm.verify_release_assets(self.output, version, mr_sha, "0" * 64)

        with zipfile.ZipFile(cf_zip) as z:
            files = {n: z.read(n) for n in z.namelist()}
        files["overrides/mods/damaged.jar"] = b"damaged"
        with zipfile.ZipFile(cf_zip, "w") as z:
            for n, d in files.items():
                z.writestr(n, d)
        new_cf_sha = hashlib.sha256(cf_zip.read_bytes()).hexdigest()
        (self.output / f"{cf_zip.name}.sha256").write_text(f"{new_cf_sha}  {cf_zip.name}\n", "ascii")
        with self.assertRaisesRegex(ValueError, "JAR"):
            vm.verify_release_assets(self.output, version, mr_sha, new_cf_sha)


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
        mrpack, mr_sha, cf_zip, cf_sha = _make_sample_archives(self.output, "1.2.3-rc.1")
        gh.side_effect = [self.remote, subprocess.CompletedProcess([], 1, "", "gh: Not Found (HTTP 404)"), self.ok]
        publish(tag, self.sha, self.output, mr_sha, cf_sha)
        create = gh.call_args
        self.assertEqual(create.args[0][:4], ["gh", "release", "create", tag])
        for opt in (
            "--verify-tag", "--prerelease",
            str(mrpack), str(mrpack) + ".sha256",
            str(cf_zip), str(cf_zip) + ".sha256",
        ):
            self.assertIn(opt, create.args[0])
        notes = create.kwargs["input"]
        for field in ("1.2.3-rc.1", self.sha, mr_sha, cf_sha):
            self.assertIn(field, notes)

        original = "手写更新日志\n" + notes + "\n补充说明"
        existing = json.dumps({"body": original.replace(mr_sha, "old")})
        gh.side_effect = [self.remote, subprocess.CompletedProcess([], 0, existing), self.ok, self.ok]
        publish(tag, self.sha, self.output, mr_sha, cf_sha)
        upload, edit = gh.call_args_list[-2:]
        self.assertEqual(upload.args[0][:4], ["gh", "release", "upload", tag])
        self.assertIn("--clobber", upload.args[0])
        self.assertEqual(edit.args[0][:4], ["gh", "release", "edit", tag])
        self.assertEqual(edit.kwargs["input"], original)

    @patch("subprocess.run")
    def test_bad_digest_or_moved_tag_prevents_publication(self, gh):
        _, mr_sha, _, cf_sha = _make_sample_archives(self.output, "1.2.3")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            publish("v1.2.3", self.sha, self.output, "0" * 64, cf_sha)
        gh.assert_not_called()
        gh.side_effect = [self.remote]
        with self.assertRaisesRegex(ValueError, "Tag"):
            publish("v1.2.3", "f" * 40, self.output, mr_sha, cf_sha)


if __name__ == "__main__":
    unittest.main()

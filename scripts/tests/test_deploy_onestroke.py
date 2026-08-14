import hashlib
import io
import tarfile
import tempfile
import unittest
from pathlib import Path

from scripts.deploy_onestroke import (
    resolve_release_dir,
    validate_checksums,
    validate_frontend_archive,
    validate_release_id,
)


class ReleaseValidationTests(unittest.TestCase):
    def test_release_id_must_be_full_git_sha(self):
        valid = "a" * 40
        self.assertEqual(validate_release_id(valid), valid)

        for invalid in ("main", "../escape", "a" * 39, "g" * 40, "a" * 41):
            with self.subTest(invalid=invalid):
                with self.assertRaisesRegex(ValueError, "40-character Git SHA"):
                    validate_release_id(invalid)

    def test_release_directory_cannot_escape_release_root(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir) / "releases"
            release_id = "b" * 40
            expected = root / release_id
            expected.mkdir(parents=True)

            self.assertEqual(resolve_release_dir(root, release_id), expected.resolve())

    def test_frontend_archive_rejects_path_traversal(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            archive = Path(temp_dir) / "frontend.tar.gz"
            with tarfile.open(archive, "w:gz") as bundle:
                payload = b"unsafe"
                info = tarfile.TarInfo("../outside.txt")
                info.size = len(payload)
                bundle.addfile(info, io.BytesIO(payload))

            with self.assertRaisesRegex(ValueError, "unsafe path"):
                validate_frontend_archive(archive)

    def test_frontend_archive_accepts_vite_dist(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            archive = Path(temp_dir) / "frontend.tar.gz"
            with tarfile.open(archive, "w:gz") as bundle:
                for name, payload in (("index.html", b'<div id="app"></div>'), ("assets/app.js", b"ok")):
                    info = tarfile.TarInfo(name)
                    info.size = len(payload)
                    bundle.addfile(info, io.BytesIO(payload))

            validate_frontend_archive(archive)

    def test_checksum_manifest_must_match_both_artifacts(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            release = Path(temp_dir)
            jar = release / "onestroke-backend.jar"
            frontend = release / "frontend-dist.tar.gz"
            manifest = release / "SHA256SUMS"
            jar.write_bytes(b"jar")
            frontend.write_bytes(b"frontend")

            lines = []
            for artifact in (jar, frontend):
                digest = hashlib.sha256(artifact.read_bytes()).hexdigest()
                lines.append(f"{digest}  {artifact.name}\n")
            manifest.write_text("".join(lines), encoding="utf-8")

            validate_checksums(release)

            jar.write_bytes(b"tampered")
            with self.assertRaisesRegex(ValueError, "checksum mismatch"):
                validate_checksums(release)


if __name__ == "__main__":
    unittest.main()

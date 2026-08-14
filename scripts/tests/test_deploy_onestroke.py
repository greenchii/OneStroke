import hashlib
import io
import tarfile
import tempfile
import unittest
from pathlib import Path
from subprocess import CalledProcessError
from unittest.mock import patch

from scripts.deploy_onestroke import (
    DeploymentConfig,
    resolve_release_dir,
    rollback,
    validate_checksums,
    validate_frontend_archive,
    validate_frontend,
    validate_release_id,
    validate_runtime_invariants,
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

    def test_rollback_restores_artifacts_even_when_service_stop_fails(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            frontend = root / "frontend" / "dist"
            backend_jar = root / "backend" / "onestroke.jar"
            backup = root / "backup"
            frontend.mkdir(parents=True)
            backend_jar.parent.mkdir(parents=True)
            backup.mkdir()
            (frontend / "index.html").write_text("new", encoding="utf-8")
            backend_jar.write_bytes(b"new-jar")
            previous_frontend = backup / "frontend-dist"
            previous_frontend.mkdir()
            (previous_frontend / "index.html").write_text("old", encoding="utf-8")
            (backup / "onestroke-backend.jar").write_bytes(b"old-jar")
            config = DeploymentConfig(
                release_root=root / "releases",
                frontend_dir=frontend,
                backend_jar=backend_jar,
                backup_root=root / "backups",
                environment_file=root / "env",
            )

            commands = []

            def fake_run(*command, **_kwargs):
                commands.append(command)
                if command[1] == "stop":
                    raise CalledProcessError(1, command)

            with patch("scripts.deploy_onestroke.run", side_effect=fake_run), patch(
                "scripts.deploy_onestroke.wait_for_backend"
            ):
                with self.assertRaisesRegex(RuntimeError, "rollback completed with errors"):
                    rollback(config, backup)

            self.assertEqual((frontend / "index.html").read_text(encoding="utf-8"), "old")
            self.assertEqual(backend_jar.read_bytes(), b"old-jar")
            self.assertIn(("systemctl", "restart", config.service_name), commands)

    def test_runtime_invariants_require_non_root_service_and_complete_env(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            env_file = root / "onestroke.env"
            env_file.write_text(
                "\n".join(
                    (
                        "DB_USERNAME=app",
                        "DB_PASSWORD=secret",
                        "JWT_SECRET=secret",
                        "FILE_STORAGE_LOCATION=/opt/onestroke/uploads",
                        "FILE_STORAGE_PUBLIC_BASE_URL=/uploads",
                        "ONESTROKE_MODEL_BASE_URL=https://model.example.com",
                        "ONESTROKE_MODEL_API_KEY=secret",
                    )
                ),
                encoding="utf-8",
            )
            env_file.chmod(0o640)
            config = DeploymentConfig(environment_file=env_file)

            validate_runtime_invariants(
                config,
                lambda property_name: "admin" if property_name == "User" else str(env_file),
            )
            with self.assertRaisesRegex(RuntimeError, "non-root User"):
                validate_runtime_invariants(config, lambda _property_name: "root")

    def test_frontend_health_fetches_entry_assets(self):
        index = b"""
            <html><head><link rel="stylesheet" href="/assets/app.css"></head>
            <body><div id="app"></div><script type="module" src="/assets/app.js"></script></body></html>
        """
        with patch("scripts.deploy_onestroke.http_get", side_effect=[index, b"css", b"js"]) as get:
            validate_frontend()

        requested_urls = [call.args[0] for call in get.call_args_list]
        self.assertEqual(
            requested_urls,
            [
                "http://127.0.0.1/",
                "http://127.0.0.1/assets/app.css",
                "http://127.0.0.1/assets/app.js",
            ],
        )


if __name__ == "__main__":
    unittest.main()

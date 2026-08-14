#!/usr/bin/env python3
"""Atomically deploy a pre-built OneStroke release on the production host."""

from __future__ import annotations

import hashlib
import hmac
import html.parser
import json
import os
import re
import shlex
import shutil
import stat
import subprocess
import sys
import tarfile
import time
import urllib.request
from dataclasses import dataclass
from pathlib import Path, PurePosixPath


RELEASE_ID_PATTERN = re.compile(r"^[0-9a-f]{40}$")
EXPECTED_ARTIFACTS = ("onestroke-backend.jar", "frontend-dist.tar.gz")
REQUIRED_ENVIRONMENT_KEYS = (
    "DB_USERNAME",
    "DB_PASSWORD",
    "JWT_SECRET",
    "FILE_STORAGE_LOCATION",
    "FILE_STORAGE_PUBLIC_BASE_URL",
    "ONESTROKE_MODEL_BASE_URL",
    "ONESTROKE_MODEL_API_KEY",
)


@dataclass(frozen=True)
class DeploymentConfig:
    release_root: Path = Path("/home/admin/onestroke-releases")
    frontend_dir: Path = Path("/opt/onestroke/frontend/dist")
    backend_jar: Path = Path(
        "/opt/onestroke/backend/target/onestroke-backend-0.0.1-SNAPSHOT.jar"
    )
    backup_root: Path = Path("/opt/onestroke/backups")
    environment_file: Path = Path("/etc/onestroke.env")
    service_name: str = "onestroke-backend.service"


def log(message: str) -> None:
    print(f"[onestroke-deploy] {message}", flush=True)


def validate_release_id(release_id: str) -> str:
    if not RELEASE_ID_PATTERN.fullmatch(release_id):
        raise ValueError("release ID must be a lowercase 40-character Git SHA")
    return release_id


def resolve_release_dir(release_root: Path, release_id: str) -> Path:
    validate_release_id(release_id)
    root = release_root.resolve(strict=True)
    release_dir = (root / release_id).resolve(strict=True)
    if release_dir.parent != root:
        raise ValueError("release directory must be a direct child of the release root")
    return release_dir


def validate_frontend_archive(archive_path: Path) -> None:
    found_index = False
    with tarfile.open(archive_path, "r:gz") as archive:
        for member in archive.getmembers():
            path = PurePosixPath(member.name)
            if (
                path.is_absolute()
                or ".." in path.parts
                or "\\" in member.name
                or member.issym()
                or member.islnk()
                or member.isdev()
            ):
                raise ValueError(f"frontend archive contains unsafe path: {member.name}")
            if path == PurePosixPath("index.html"):
                found_index = True
        if not found_index:
            raise ValueError("frontend archive does not contain index.html")


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def validate_checksums(release_dir: Path) -> None:
    manifest_path = release_dir / "SHA256SUMS"
    if not manifest_path.is_file():
        raise ValueError("release is missing SHA256SUMS")

    expected: dict[str, str] = {}
    for line in manifest_path.read_text(encoding="utf-8").splitlines():
        parts = line.split()
        if len(parts) != 2 or not re.fullmatch(r"[0-9a-f]{64}", parts[0]):
            raise ValueError("SHA256SUMS has an invalid line")
        expected[parts[1]] = parts[0]

    if set(expected) != set(EXPECTED_ARTIFACTS):
        raise ValueError("SHA256SUMS must list exactly the backend and frontend artifacts")

    for artifact_name in EXPECTED_ARTIFACTS:
        artifact = release_dir / artifact_name
        if not artifact.is_file():
            raise ValueError(f"release is missing {artifact_name}")
        if not hmac.compare_digest(sha256(artifact), expected[artifact_name]):
            raise ValueError(f"checksum mismatch for {artifact_name}")


def parse_environment_file(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("export "):
            line = line[7:].lstrip()
        if "=" not in line:
            raise ValueError("environment file contains a line without '='")
        key, raw_value = line.split("=", 1)
        key = key.strip()
        if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", key):
            raise ValueError("environment file contains an invalid variable name")
        parsed = shlex.split(raw_value, posix=True)
        if len(parsed) > 1:
            raise ValueError(f"environment variable {key} has an unsupported value")
        values[key] = parsed[0] if parsed else ""
    return values


def run(*command: str, quiet: bool = False) -> None:
    log(f"running {command[0]}")
    subprocess.run(
        command,
        check=True,
        stdout=subprocess.DEVNULL if quiet else None,
        stderr=subprocess.DEVNULL if quiet else None,
    )


def http_get(url: str, headers: dict[str, str] | None = None, timeout: int = 20) -> bytes:
    request = urllib.request.Request(url, headers=headers or {})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        if response.status < 200 or response.status >= 300:
            raise RuntimeError(f"HTTP health check failed with status {response.status}")
        return response.read()


def backend_is_healthy() -> bool:
    try:
        payload = json.loads(http_get("http://127.0.0.1:8080/actuator/health", timeout=5))
        return payload.get("status") == "UP"
    except Exception:
        return False


def wait_for_backend(attempts: int = 45, delay_seconds: int = 2) -> None:
    for _ in range(attempts):
        if backend_is_healthy():
            return
        time.sleep(delay_seconds)
    raise RuntimeError("backend health check did not become UP")


class FrontendAssetParser(html.parser.HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.assets: list[str] = []

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        values = dict(attrs)
        if tag == "script" and values.get("src"):
            self.assets.append(values["src"])
        if tag == "link" and values.get("rel") == "stylesheet" and values.get("href"):
            self.assets.append(values["href"])


def validate_frontend() -> None:
    html = http_get("http://127.0.0.1/", headers={"Host": "onestroke.cn"})
    if b'<div id="app"></div>' not in html:
        raise RuntimeError("Nginx did not serve the expected OneStroke frontend")
    parser = FrontendAssetParser()
    parser.feed(html.decode("utf-8"))
    assets = [asset for asset in parser.assets if asset.startswith("/assets/")]
    if not assets or not any(asset.endswith(".js") for asset in assets):
        raise RuntimeError("frontend index does not reference a built JavaScript asset")
    for asset in assets:
        if not http_get(f"http://127.0.0.1{asset}", headers={"Host": "onestroke.cn"}):
            raise RuntimeError(f"frontend asset is empty: {asset}")


def validate_model(environment_file: Path) -> None:
    values = parse_environment_file(environment_file)
    base_url = values.get("ONESTROKE_MODEL_BASE_URL", "").rstrip("/")
    api_key = values.get("ONESTROKE_MODEL_API_KEY", "")
    if not base_url or not api_key:
        raise RuntimeError("production model URL or API key is not configured")
    http_get(f"{base_url}/healthz")
    http_get(f"{base_url}/course-catalog", headers={"Authorization": f"Bearer {api_key}"})


def read_systemd_property(property_name: str) -> str:
    result = subprocess.run(
        ["systemctl", "show", "onestroke-backend.service", f"--property={property_name}", "--value"],
        check=True,
        capture_output=True,
        text=True,
    )
    return result.stdout.strip()


def validate_runtime_invariants(config: DeploymentConfig, systemd_property=read_systemd_property) -> None:
    environment_file = config.environment_file
    if not environment_file.is_file():
        raise RuntimeError("production environment file is missing")
    if os.name == "posix":
        mode = stat.S_IMODE(environment_file.stat().st_mode)
        if mode & 0o027:
            raise RuntimeError("production environment file permissions must be 0640 or stricter")
        if getattr(os, "geteuid", lambda: 1)() == 0 and environment_file.stat().st_uid != 0:
            raise RuntimeError("production environment file must be owned by root")

    values = parse_environment_file(environment_file)
    missing = [key for key in REQUIRED_ENVIRONMENT_KEYS if not values.get(key)]
    if missing:
        raise RuntimeError("production environment is missing required keys: " + ", ".join(missing))

    service_user = systemd_property("User")
    if not service_user or service_user == "root":
        raise RuntimeError("backend service must declare a non-root User")
    environment_files = systemd_property("EnvironmentFiles")
    if str(environment_file) not in environment_files:
        raise RuntimeError("backend service does not load the production environment file")


def extract_frontend(archive_path: Path, destination: Path) -> None:
    validate_frontend_archive(archive_path)
    destination.mkdir(parents=False)
    with tarfile.open(archive_path, "r:gz") as archive:
        archive.extractall(destination)


def rollback(config: DeploymentConfig, backup_dir: Path) -> None:
    log("deployment failed; restoring previous release")
    errors: list[str] = []
    try:
        run("systemctl", "stop", config.service_name)
    except Exception as error:
        errors.append(f"service stop failed: {error}")

    try:
        previous_frontend = backup_dir / "frontend-dist"
        if previous_frontend.exists():
            if config.frontend_dir.exists():
                failed_frontend = backup_dir / "failed-frontend-dist"
                if failed_frontend.exists():
                    shutil.rmtree(failed_frontend)
                os.replace(config.frontend_dir, failed_frontend)
            os.replace(previous_frontend, config.frontend_dir)
    except Exception as error:
        errors.append(f"frontend restore failed: {error}")

    try:
        previous_jar = backup_dir / "onestroke-backend.jar"
        if previous_jar.exists():
            restore_jar = config.backend_jar.with_name(f".{config.backend_jar.name}.restore")
            shutil.copy2(previous_jar, restore_jar)
            os.replace(restore_jar, config.backend_jar)
    except Exception as error:
        errors.append(f"backend restore failed: {error}")

    try:
        run("systemctl", "restart", config.service_name)
        wait_for_backend()
    except Exception as error:
        errors.append(f"restored backend health failed: {error}")

    if errors:
        raise RuntimeError("rollback completed with errors: " + "; ".join(errors))
    log("previous release restored")


def deploy(release_id: str, config: DeploymentConfig = DeploymentConfig()) -> None:
    release_dir = resolve_release_dir(config.release_root, release_id)
    validate_checksums(release_dir)
    validate_frontend_archive(release_dir / "frontend-dist.tar.gz")
    validate_runtime_invariants(config)
    if not config.frontend_dir.is_dir() or not config.backend_jar.is_file():
        raise RuntimeError("current production frontend or backend is missing")

    config.backup_root.mkdir(parents=True, exist_ok=True)
    backup_dir = config.backup_root / release_id
    if backup_dir.exists():
        raise RuntimeError("backup for this release already exists")
    backup_dir.mkdir(mode=0o750)

    staging_frontend = config.frontend_dir.parent / f".dist-{release_id}"
    staging_jar = config.backend_jar.parent / f".{config.backend_jar.name}-{release_id}"
    if staging_frontend.exists() or staging_jar.exists():
        raise RuntimeError("staging path already exists")

    extract_frontend(release_dir / "frontend-dist.tar.gz", staging_frontend)
    shutil.copy2(release_dir / "onestroke-backend.jar", staging_jar)
    shutil.copy2(config.backend_jar, backup_dir / "onestroke-backend.jar")

    activated = False
    try:
        os.replace(config.frontend_dir, backup_dir / "frontend-dist")
        os.replace(staging_frontend, config.frontend_dir)
        os.replace(staging_jar, config.backend_jar)
        activated = True

        run("systemctl", "restart", config.service_name)
        wait_for_backend()
        run("systemctl", "is-active", "--quiet", config.service_name, quiet=True)
        validate_frontend()
        validate_model(config.environment_file)
    except Exception:
        if activated or (backup_dir / "frontend-dist").exists():
            rollback(config, backup_dir)
        raise
    finally:
        if staging_frontend.exists():
            shutil.rmtree(staging_frontend)
        staging_jar.unlink(missing_ok=True)

    log(f"release {release_id} deployed successfully")


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print("usage: deploy-onestroke <40-character-git-sha>", file=sys.stderr)
        return 2
    release_id = validate_release_id(argv[1])
    if getattr(os, "geteuid", lambda: 1)() != 0:
        raise PermissionError("deploy-onestroke must run as root")

    import fcntl

    with Path("/var/lock/onestroke-deploy.lock").open("w", encoding="utf-8") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError as error:
            raise RuntimeError("another OneStroke deployment is already running") from error
        deploy(release_id)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main(sys.argv))
    except Exception as error:
        log(f"ERROR: {error}")
        raise SystemExit(1) from error

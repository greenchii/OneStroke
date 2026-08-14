#!/usr/bin/env python3
"""Fail a release when a tracked file contains a high-confidence secret."""

from __future__ import annotations

import re
import subprocess
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class Finding:
    path: Path
    reason: str


PRIVATE_KEY_MARKER = "-----BEGIN " + "OPENSSH PRIVATE KEY-----"
TOKEN_PATTERNS = (
    re.compile("sk-" + r"[A-Za-z0-9_-]{20,}"),
    re.compile("ghp_" + r"[A-Za-z0-9]{20,}"),
    re.compile("gho_" + r"[A-Za-z0-9]{20,}"),
    re.compile("github_pat_" + r"[A-Za-z0-9_]{20,}"),
    re.compile("AKIA" + r"[A-Z0-9]{16}"),
)
ASSIGNMENT_PATTERN = re.compile(
    r"(?m)^[ \t]*(?:[A-Z0-9_.-]*?(?:API_KEY|JWT_SECRET|DB_PASSWORD)|"
    r"api-key|jwt-secret|db-password)\s*[:=]\s*[\"']?([^\s\"']+)"
)
ALLOWED_ASSIGNMENT_VALUES = {"", "password", "changeme", "example", "test"}
SELF_PATHS = {
    Path("scripts/check_no_committed_secrets.py"),
    Path("scripts/tests/test_secret_scanner.py"),
}


def find_secret_findings(root: Path, relative_paths: list[Path]) -> list[Finding]:
    findings: list[Finding] = []
    for relative_path in relative_paths:
        if relative_path in SELF_PATHS:
            continue
        path = root / relative_path
        if not path.is_file() or path.stat().st_size > 2 * 1024 * 1024:
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except (UnicodeDecodeError, OSError):
            continue
        if PRIVATE_KEY_MARKER in text:
            findings.append(Finding(relative_path, "private key material"))
            continue
        if any(pattern.search(text) for pattern in TOKEN_PATTERNS):
            findings.append(Finding(relative_path, "token-shaped credential"))
            continue
        for match in ASSIGNMENT_PATTERN.finditer(text):
            value = match.group(1).rstrip(",}")
            if "${" in value or "secrets." in value or value.lower() in ALLOWED_ASSIGNMENT_VALUES:
                continue
            findings.append(Finding(relative_path, "literal credential assignment"))
            break
    return findings


def tracked_paths() -> list[Path]:
    result = subprocess.run(
        ["git", "ls-files", "-z"],
        check=True,
        capture_output=True,
    )
    return [Path(item.decode("utf-8")) for item in result.stdout.split(b"\0") if item]


def main() -> int:
    root = Path(__file__).resolve().parents[1]
    findings = find_secret_findings(root, tracked_paths())
    if findings:
        for finding in findings:
            print(f"{finding.path}: {finding.reason}")
        return 1
    print("No high-confidence secrets found in tracked files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

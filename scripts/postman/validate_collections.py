"""Validate the generated Postman collections against the documented API contract."""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import Iterator


ROOT = Path(__file__).resolve().parents[2]
COLLECTION_DIR = ROOT / "docs" / "backend" / "postman"
CONTROLLER_DIR = (
    ROOT
    / "backend"
    / "src"
    / "main"
    / "java"
    / "com"
    / "onestroke"
    / "onestroke"
    / "controller"
)
POSTMAN_SCHEMA = (
    "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
)

EXPECTED_COLLECTIONS = {
    "用户相关接口.postman_collection.json": 5,
    "首页统计与打卡接口.postman_collection.json": 4,
    "课程接口.postman_collection.json": 3,
    "练字记录接口.postman_collection.json": 4,
    "作品接口.postman_collection.json": 3,
    "交流社区接口.postman_collection.json": 5,
    "消息与聊天接口.postman_collection.json": 6,
    "作业与批改接口.postman_collection.json": 4,
    "周边商城接口.postman_collection.json": 7,
    "文件上传接口.postman_collection.json": 1,
}
EXPECTED_REQUEST_COUNT = 42
EXPECTED_CONTROLLER_COUNT = 17
EXPECTED_PENDING_COUNT = 25
PUBLIC_PATHS = {"/auth/login", "/auth/register"}
REQUIRED_MAPPINGS = {
    ("POST", "/auth/login"),
    ("GET", "/auth/me"),
    ("GET", "/statistics/overview"),
    ("POST", "/checkin"),
    ("GET", "/courses/{id}/lessons"),
    ("PUT", "/practice/records/{id}"),
    ("DELETE", "/works/{id}"),
    ("POST", "/files"),
}

PATH_VARIABLES = {
    "notificationId": "id",
    "courseId": "id",
    "practiceRecordId": "id",
    "workId": "id",
    "postId": "id",
    "conversationId": "id",
    "assignmentId": "id",
    "submissionId": "submissionId",
    "productId": "productId",
}


def normalize_path(raw_url: str) -> str:
    """Return a documented path from a Postman raw URL."""
    path = raw_url.split("?", 1)[0].replace("{{baseUrl}}", "", 1)

    def replace_variable(match: re.Match[str]) -> str:
        variable = match.group(1)
        return "{" + PATH_VARIABLES.get(variable, variable) + "}"

    path = re.sub(r"\{\{([^{}]+)\}\}", replace_variable, path)
    if not path.startswith("/"):
        path = "/" + path
    return path.rstrip("/") or "/"


def iter_requests(items: list[dict]) -> Iterator[dict]:
    """Yield request items, including requests nested in Postman folders."""
    for item in items:
        if isinstance(item.get("request"), dict):
            yield item
        nested = item.get("item")
        if isinstance(nested, list):
            yield from iter_requests(nested)


def request_path(item: dict) -> str:
    url = item["request"].get("url")
    raw_url = url.get("raw") if isinstance(url, dict) else url
    assert isinstance(raw_url, str), f"request {item.get('name')!r} has no raw URL"
    return normalize_path(raw_url)


def request_mapping(item: dict) -> tuple[str, str]:
    method = item["request"].get("method")
    assert isinstance(method, str), f"request {item.get('name')!r} has no method"
    return method.upper(), request_path(item)


def assert_bearer_token(item: dict) -> None:
    auth = item["request"].get("auth")
    assert isinstance(auth, dict), f"request {item.get('name')!r} has no auth"
    assert auth.get("type") == "bearer", (
        f"request {item.get('name')!r} must use bearer auth"
    )
    bearer = auth.get("bearer")
    assert isinstance(bearer, list), f"request {item.get('name')!r} has no bearer token"
    token = next(
        (entry.get("value") for entry in bearer if entry.get("key") == "token"),
        None,
    )
    assert token == "{{token}}", (
        f"request {item.get('name')!r} must use {{{{token}}}}"
    )


def assert_sets_token(item: dict) -> None:
    for event in item.get("event", []):
        if event.get("listen") != "test":
            continue
        script = event.get("script", {}).get("exec", [])
        source = "\n".join(script) if isinstance(script, list) else str(script)
        if re.search(r"pm\.collectionVariables\.set\(\s*['\"]token['\"]", source):
            return
    raise AssertionError(
        f"request {item.get('name')!r} must set collection variable 'token' in tests"
    )


def controller_mappings() -> set[tuple[str, str]]:
    """Extract the current Spring MVC method mappings from controller sources."""
    mappings: set[tuple[str, str]] = set()
    controller_paths = sorted(CONTROLLER_DIR.glob("*.java"))
    assert controller_paths, f"no controllers found in {CONTROLLER_DIR}"

    for path in controller_paths:
        source = path.read_text(encoding="utf-8")
        prefix_match = re.search(r'@RequestMapping\("([^\"]*)"\)', source)
        assert prefix_match, f"controller {path.name} has no class request mapping"
        prefix = prefix_match.group(1)
        if prefix == "/api":
            prefix = ""
        elif prefix.startswith("/api/"):
            prefix = prefix[4:]

        for match in re.finditer(
            r'@(Get|Post|Put|Delete|Patch)Mapping(?:\("([^\"]*)"\))?', source
        ):
            suffix = match.group(2) or ""
            mappings.add((match.group(1).upper(), normalize_path(prefix + suffix)))

    assert len(mappings) == EXPECTED_CONTROLLER_COUNT, (
        f"expected {EXPECTED_CONTROLLER_COUNT} controller mappings, found {len(mappings)}"
    )
    return mappings


def validate() -> None:
    assert COLLECTION_DIR.is_dir(), (
        f"missing Postman output directory: {COLLECTION_DIR.relative_to(ROOT)}"
    )

    expected_filenames = set(EXPECTED_COLLECTIONS)
    discovered_filenames = {
        path.name for path in COLLECTION_DIR.glob("*.postman_collection.json")
    }
    missing_filenames = sorted(expected_filenames - discovered_filenames)
    unexpected_filenames = sorted(discovered_filenames - expected_filenames)
    assert discovered_filenames == expected_filenames, (
        f"expected exactly {len(expected_filenames)} Postman collections; "
        f"missing Postman collections: {missing_filenames}; "
        f"unexpected Postman collections: {unexpected_filenames}"
    )

    all_items: list[dict] = []
    all_mappings: set[tuple[str, str]] = set()

    for filename, expected_count in EXPECTED_COLLECTIONS.items():
        path = COLLECTION_DIR / filename
        assert path.is_file(), f"missing Postman collection: {path.relative_to(ROOT)}"
        collection = json.loads(path.read_text(encoding="utf-8"))
        assert collection.get("info", {}).get("schema") == POSTMAN_SCHEMA, (
            f"{filename} must use Postman Collection v2.1 schema"
        )
        items = collection.get("item")
        assert isinstance(items, list), f"{filename} item must be an array"

        requests = list(iter_requests(items))
        assert len(requests) == expected_count, (
            f"{filename}: expected {expected_count} requests, found {len(requests)}"
        )

        variables = collection.get("variable")
        assert isinstance(variables, list), f"{filename} variable must be an array"
        variable_keys = {entry.get("key") for entry in variables}
        assert {"baseUrl", "token"} <= variable_keys, (
            f"{filename} must define baseUrl and token variables"
        )

        for item in requests:
            mapping = request_mapping(item)
            all_mappings.add(mapping)
            if mapping[1] not in PUBLIC_PATHS:
                assert_bearer_token(item)

        all_items.extend(requests)

    assert len(all_items) == EXPECTED_REQUEST_COUNT, (
        f"expected {EXPECTED_REQUEST_COUNT} requests, found {len(all_items)}"
    )
    assert REQUIRED_MAPPINGS <= all_mappings, (
        f"missing required mappings: {sorted(REQUIRED_MAPPINGS - all_mappings)}"
    )

    current_controller_mappings = controller_mappings()
    assert current_controller_mappings <= all_mappings, (
        "collections do not cover controller mappings: "
        f"{sorted(current_controller_mappings - all_mappings)}"
    )

    pending_items = [
        item for item in all_items if request_mapping(item) not in current_controller_mappings
    ]
    assert len(pending_items) == EXPECTED_PENDING_COUNT, (
        f"expected {EXPECTED_PENDING_COUNT} pending requests, found {len(pending_items)}"
    )
    unmarked_pending = [
        str(item.get("name", ""))
        for item in pending_items
        if "【待实现】" not in str(item.get("name", ""))
    ]
    assert not unmarked_pending, f"pending requests missing marker: {unmarked_pending}"

    public_items = {request_path(item): item for item in all_items if request_path(item) in PUBLIC_PATHS}
    for public_path in PUBLIC_PATHS:
        assert public_path in public_items, f"missing public request: {public_path}"
        assert_sets_token(public_items[public_path])

    print(
        f"Validated {len(EXPECTED_COLLECTIONS)} collections, "
        f"{len(all_items)} requests, and "
        f"{len(current_controller_mappings)} controller mappings."
    )


def main() -> int:
    try:
        validate()
    except (AssertionError, KeyError, TypeError, json.JSONDecodeError) as error:
        print(f"Validation failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

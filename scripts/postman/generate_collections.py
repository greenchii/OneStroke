"""Generate importable Postman collections for the documented API."""

from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any


ROOT = Path(__file__).resolve().parents[2]
OUTPUT_DIR = ROOT / "docs" / "backend" / "postman"
POSTMAN_SCHEMA = (
    "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
)
BASE_URL = "http://localhost:8080/api"
PUBLIC_PATHS = {"/auth/register", "/auth/login"}


def _postman_path(path: str) -> str:
    """Replace documented ``{name}`` path parameters with Postman variables."""
    return re.sub(r"(?<!\{)\{([^{}]+)\}(?!\})", r"{{\1}}", path)


def _query_entries(query: Any) -> list[dict[str, Any]]:
    if query is None:
        return []
    if isinstance(query, dict):
        return [{"key": key, "value": str(value)} for key, value in query.items()]
    return [dict(entry) for entry in query]


def _test_script(
    implemented: bool,
    tests: list[str] | None,
    save: dict[str, str] | None,
) -> list[str]:
    script = [
        'pm.test("响应 Content-Type 为 application/json", function () {',
        '    pm.expect(pm.response.headers.get("Content-Type")).to.include("application/json");',
        "});",
        "let json;",
        'pm.test("响应体是可解析的 JSON", function () {',
        "    json = pm.response.json();",
        "});",
        'pm.test("响应包含 code 和 message", function () {',
        '    pm.expect(json).to.have.property("code");',
        '    pm.expect(json).to.have.property("message");',
        "});",
    ]
    if implemented:
        script.extend(
            [
                'pm.test("2xx 响应的业务 code 为 0", function () {',
                "    if (pm.response.code >= 200 && pm.response.code < 300) {",
                "        pm.expect(json.code).to.eql(0);",
                "    }",
                "});",
            ]
        )
    script.extend(tests or [])
    for save_index, (variable, expression) in enumerate((save or {}).items()):
        if variable == "token" and expression == "json.data.token":
            script.extend(
                [
                    "if (json.code === 0 && json.data && json.data.token) {",
                    f'    pm.collectionVariables.set("{variable}", {expression});',
                    "}",
                ]
            )
        else:
            saved_value = f"savedValue{save_index}"
            script.extend(
                [
                    f"const {saved_value} = (() => {{",
                    f"    try {{ return {expression}; }} catch (_error) {{ return undefined; }}",
                    "})();",
                    (
                        f"if (json.code === 0 && {saved_value} !== undefined "
                        f"&& {saved_value} !== null) {{"
                    ),
                    f'    pm.collectionVariables.set("{variable}", {saved_value});',
                    "}",
                ]
            )
    return script


def build_request(
    name: str,
    method: str,
    path: str,
    implemented: bool,
    body: dict[str, Any] | None = None,
    query: Any = None,
    variables: list[dict[str, Any]] | None = None,
    tests: list[str] | None = None,
    save: dict[str, str] | None = None,
) -> dict[str, Any]:
    """Build one Postman v2.1 request item from a compact request spec."""
    postman_path = _postman_path(path)
    query_entries = _query_entries(query)
    raw_url = "{{baseUrl}}" + postman_path
    if query_entries:
        raw_url += "?" + "&".join(
            f"{entry['key']}={entry.get('value', '')}" for entry in query_entries
        )

    url: dict[str, Any] = {
        "raw": raw_url,
        "host": ["{{baseUrl}}"],
        "path": [part for part in postman_path.split("/") if part],
    }
    if query_entries:
        url["query"] = query_entries
    if variables:
        url["variable"] = variables

    auth: dict[str, Any]
    if path in PUBLIC_PATHS:
        auth = {"type": "noauth"}
    else:
        auth = {
            "type": "bearer",
            "bearer": [{"key": "token", "value": "{{token}}", "type": "string"}],
        }

    request: dict[str, Any] = {
        "method": method.upper(),
        "header": [],
        "auth": auth,
        "url": url,
        "description": (
            "接口已在当前后端实现。"
            if implemented
            else "【待实现】当前后端可能返回 404；接口开发完成后可直接复测。"
        ),
    }
    if body is not None:
        request["header"].append(
            {"key": "Content-Type", "value": "application/json", "type": "text"}
        )
        request["body"] = {
            "mode": "raw",
            "raw": json.dumps(body, ensure_ascii=False, indent=2),
            "options": {"raw": {"language": "json"}},
        }

    return {
        "name": name,
        "event": [
            {
                "listen": "test",
                "script": {
                    "type": "text/javascript",
                    "exec": _test_script(implemented, tests, save),
                },
            }
        ],
        "request": request,
    }


def build_collection(
    name: str,
    requests: list[dict[str, Any]],
    variables: dict[str, Any] | None = None,
) -> dict[str, Any]:
    """Build a Postman v2.1 collection with common variables."""
    collection_variables: dict[str, Any] = {"baseUrl": BASE_URL, "token": ""}
    collection_variables.update(variables or {})
    return {
        "info": {"name": name, "schema": POSTMAN_SCHEMA},
        "item": requests,
        "variable": [
            {"key": key, "value": value, "type": "string"}
            for key, value in collection_variables.items()
        ],
    }


def write_collection(name: str, collection: dict[str, Any]) -> Path:
    """Write a collection as indented UTF-8 JSON and return its path."""
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    path = OUTPUT_DIR / f"{name}.postman_collection.json"
    path.write_text(
        json.dumps(collection, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    return path


def user_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "注册",
            "POST",
            "/auth/register",
            True,
            body={
                "account": "xiaoming",
                "password": "123456",
                "name": "小明同学",
                "phone": "13800000000",
            },
            save={"token": "json.data.token"},
        ),
        build_request(
            "登录",
            "POST",
            "/auth/login",
            True,
            body={"account": "{{account}}", "password": "{{password}}"},
            save={"token": "json.data.token"},
        ),
        build_request("获取当前用户", "GET", "/auth/me", True),
        build_request(
            "更新个人资料【待实现】",
            "PUT",
            "/users/me",
            False,
            body={
                "name": "王小明",
                "grade": "五年级",
                "school": "北京市范例小学",
                "email": "wangming@example.com",
                "notificationEnabled": True,
            },
        ),
        build_request(
            "修改密码【待实现】",
            "PATCH",
            "/users/me/password",
            False,
            body={
                "oldPassword": "{{password}}",
                "newPassword": "654321",
                "confirmPassword": "654321",
            },
        ),
    ]
    return build_collection(
        "用户相关接口",
        requests,
        variables={"account": "demo", "password": "123456"},
    )


COLLECTION_BUILDERS = {"用户相关接口": user_collection}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--only", choices=COLLECTION_BUILDERS)
    args = parser.parse_args()

    selected = [args.only] if args.only else list(COLLECTION_BUILDERS)
    for name in selected:
        path = write_collection(name, COLLECTION_BUILDERS[name]())
        print(path.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

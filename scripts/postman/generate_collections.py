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
DEFAULT_ACCOUNT = "13800000000"
DEFAULT_PASSWORD = "123456"
PUBLIC_PATHS = {"/auth/register", "/auth/login"}

# Response shapes are keyed by the documented method/path contract. Optional
# fields are intentionally omitted: these checks only require documented keys.
RESPONSE_SHAPES: dict[tuple[str, str], tuple[str, tuple[str, ...], tuple[str, ...]]] = {
    ("POST", "/auth/register"): ("object", ("token", "user"), ()),
    ("POST", "/auth/login"): ("object", ("token", "user"), ()),
    ("GET", "/auth/me"): ("object", ("id", "name", "following", "followers", "works"), ()),
    ("PUT", "/users/me"): ("object", ("id", "name"), ()),
    ("PATCH", "/users/me/password"): ("null", (), ()),
    ("GET", "/statistics/overview"): ("object", ("checkinDays", "studyHours", "level", "finished", "exp", "nextExp"), ()),
    ("GET", "/checkin/today"): ("object", ("checked", "days"), ()),
    ("POST", "/checkin"): ("object", ("checked", "days"), ()),
    ("GET", "/checkin/stats"): ("object", ("continuousDays", "totalDays"), ()),
    ("GET", "/courses"): ("array", (), ("id", "title", "glyph", "style", "age", "level", "lessons", "learned", "color", "teacher", "students", "rating", "desc")),
    ("GET", "/courses/{courseId}"): ("object", ("id", "title", "lessons", "reviews", "benefits"), ()),
    ("GET", "/courses/{courseId}/lessons"): ("array", (), ("id", "courseId", "title", "duration", "status", "glyph")),
    ("GET", "/practice/records"): ("array", (), ("id", "title", "date", "course", "image", "summary", "teacherComment")),
    ("POST", "/practice/records"): ("object", ("id", "title", "date", "course", "image", "summary", "teacherComment"), ()),
    ("PUT", "/practice/records/{practiceRecordId}"): ("object", ("id", "title", "date", "course", "image", "summary", "teacherComment"), ()),
    ("GET", "/practice/tips"): ("array", (), ()),
    ("GET", "/works"): ("array", (), ("id", "title", "likes", "image")),
    ("POST", "/works"): ("object", ("id", "title", "likes", "image"), ()),
    ("DELETE", "/works/{workId}"): ("object", ("success", "id"), ()),
    ("GET", "/community/posts"): ("object", ("total", "items"), ()),
    ("POST", "/community/posts"): ("object", ("id", "authorId", "author", "createdAt", "text", "images", "likes", "liked", "comments"), ()),
    ("PUT", "/community/posts/{postId}/like"): ("object", ("liked", "likes"), ()),
    ("GET", "/community/posts/{postId}/comments"): ("object", ("items",), ()),
    ("GET", "/community/topics/hot"): ("array", (), ("id", "name", "heat")),
    ("GET", "/notifications"): ("object", ("unreadCount", "categoryCounts", "total", "items"), ()),
    ("PUT", "/notifications/{notificationId}/read"): ("object", ("updated",), ()),
    ("PUT", "/notifications/read-all"): ("object", ("updated",), ()),
    ("GET", "/users/search"): ("object", ("total", "page", "size", "items"), ()),
    ("POST", "/friend-requests"): ("object", ("id", "message", "status", "user", "createdAt", "updatedAt"), ()),
    ("GET", "/friend-requests"): ("object", ("total", "page", "size", "items"), ()),
    ("PUT", "/friend-requests/{friendRequestId}/accept"): ("object", ("status", "friend", "conversationId"), ()),
    ("PUT", "/friend-requests/{friendRequestId}/reject"): ("object", ("id", "message", "status", "user", "createdAt", "updatedAt"), ()),
    ("GET", "/friends"): ("array", (), ("id", "name", "role", "grade", "school", "avatarText")),
    ("DELETE", "/friends/{friendUserId}"): ("object", ("removed", "friendUserId"), ()),
    ("GET", "/chat/conversations"): ("array", (), ("id", "peerUser", "lastMessage", "lastMessageAt", "unreadCount")),
    ("GET", "/chat/conversations/{conversationId}/messages"): ("object", ("items", "nextBeforeId", "hasMore"), ()),
    ("POST", "/chat/conversations/{conversationId}/messages"): ("object", ("id", "conversationId", "senderId", "clientMessageId", "type", "content", "image", "sentAt", "mine"), ()),
    ("PUT", "/chat/conversations/{conversationId}/read"): ("object", ("lastReadMessageId", "unreadCount"), ()),
    ("GET", "/assignments"): ("array", (), ("id", "title", "requirements", "deadline", "status", "sampleImage", "sampleAuthor", "sampleTip")),
    ("GET", "/assignments/{assignmentId}"): ("object", ("id", "title", "requirements", "deadline", "status", "submissions"), ()),
    ("POST", "/assignments/{assignmentId}/submissions"): ("object", ("submissionId", "assignmentId", "submittedAt", "status"), ()),
    ("GET", "/assignments/submissions/{submissionId}/correction"): ("object", ("submissionId", "studentName", "submittedAt", "image", "aiScore", "annotations", "teacher", "teacherComment"), ()),
    ("GET", "/shop/categories"): ("array", (), ("key", "label", "icon")),
    ("GET", "/shop/banner"): ("object", ("title", "subtitle", "image"), ()),
    ("GET", "/shop/products"): ("array", (), ("id", "name", "category", "price", "image", "featured", "size", "stock")),
    ("GET", "/shop/cart"): ("object", ("totalQuantity", "totalAmount", "items"), ()),
    ("POST", "/shop/cart/items"): ("object", ("totalQuantity", "totalAmount", "items"), ()),
    ("PUT", "/shop/cart/items/{productId}"): ("object", ("totalQuantity", "totalAmount", "items"), ()),
    ("DELETE", "/shop/cart/items/{productId}"): ("object", ("totalQuantity", "totalAmount", "items"), ()),
    ("POST", "/files"): ("object", ("url", "name", "size", "contentType"), ()),
}

NESTED_LIST_SHAPES: dict[
    tuple[str, str],
    dict[str, tuple[tuple[str, ...], dict[str, tuple[str, ...]]]],
] = {
    ("GET", "/community/posts"): {
        "items": (("id", "authorId", "author", "grade", "avatar", "createdAt", "text", "images", "likes", "comments", "shares", "liked"), {})
    },
    ("GET", "/community/posts/{postId}/comments"): {
        "items": (("id", "author", "avatar", "content", "createdAt"), {})
    },
    ("GET", "/notifications"): {
        "items": (("id", "actorUserId", "actorName", "actorAvatarText", "type", "title", "read", "targetType", "targetId", "createdAt"), {})
    },
    ("GET", "/users/search"): {
        "items": (("id", "name", "grade", "school", "avatarText", "role"), {})
    },
    ("GET", "/friend-requests"): {
        "items": (("id", "message", "status", "user", "createdAt", "updatedAt"), {"user": ("id", "name", "role", "avatarText")})
    },
    ("GET", "/chat/conversations/{conversationId}/messages"): {
        "items": (("id", "conversationId", "senderId", "clientMessageId", "type", "content", "image", "sentAt", "mine"), {})
    },
    ("GET", "/shop/cart"): {
        "items": (("productId", "quantity", "product"), {"product": ("id", "name", "price", "image")})
    },
    ("POST", "/shop/cart/items"): {
        "items": (("productId", "quantity", "product"), {"product": ("id", "name", "price", "image")})
    },
    ("PUT", "/shop/cart/items/{productId}"): {
        "items": (("productId", "quantity", "product"), {"product": ("id", "name", "price", "image")})
    },
    ("DELETE", "/shop/cart/items/{productId}"): {
        "items": (("productId", "quantity", "product"), {"product": ("id", "name", "price", "image")})
    },
}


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
    shape: tuple[str, tuple[str, ...], tuple[str, ...]],
    shape_marker: str,
    nested_lists: dict[str, tuple[tuple[str, ...], dict[str, tuple[str, ...]]]],
) -> list[str]:
    script = [
        'pm.test("HTTP 状态码为 2xx", function () {',
        "    pm.expect(pm.response.code).to.be.within(200, 299);",
        "});",
        'pm.test("响应 Content-Type 为 application/json", function () {',
        '    pm.expect(pm.response.headers.get("Content-Type")).to.include("application/json");',
        "});",
        "let json;",
        'pm.test("响应体是可解析的 JSON", function () {',
        "    json = pm.response.json();",
        "});",
        'pm.test("响应符合成功信封", function () {',
        '    pm.expect(json).to.have.property("code");',
        '    pm.expect(json).to.have.property("message");',
        "    pm.expect(json.code).to.eql(0);",
        '    pm.expect(json.message).to.be.a("string");',
        "});",
    ]
    data_type, required_keys, item_required_keys = shape
    script.extend([
        f"// contract-shape: {shape_marker}",
        'pm.test("响应 data 符合接口字段契约", function () {',
    ])
    if data_type == "null":
        script.append("    pm.expect(json.data).to.eql(null);")
    elif data_type == "array":
        script.append('    pm.expect(json.data).to.be.an("array");')
    else:
        script.append('    pm.expect(json.data).to.be.an("object");')
    for key in required_keys:
        script.append(f'    pm.expect(json.data).to.have.property("{key}");')
    if item_required_keys:
        script.extend([
            "    json.data.forEach(function (item) {",
            '        pm.expect(item).to.be.an("object");',
        ])
        for key in item_required_keys:
            script.append(f'        pm.expect(item).to.have.property("{key}");')
        script.extend(["    });"])
    for list_key, (nested_item_keys, nested_objects) in nested_lists.items():
        script.extend([
            f'    pm.expect(json.data.{list_key}).to.be.an("array");',
            f"    json.data.{list_key}.forEach(function (item) {{",
            '        pm.expect(item).to.be.an("object");',
        ])
        for key in nested_item_keys:
            script.append(f'        pm.expect(item).to.have.property("{key}");')
        for object_key, object_keys in nested_objects.items():
            script.append(f'        pm.expect(item.{object_key}).to.be.an("object");')
            for key in object_keys:
                script.append(
                    f'        pm.expect(item.{object_key}).to.have.property("{key}");'
                )
        script.append("    });")
    script.append("});")
    script.extend(tests or [])
    for save_index, (variable, expression) in enumerate((save or {}).items()):
        if variable == "token" and expression == "json.data.token":
            script.extend(
                [
                    "if (json && json.code === 0 && json.data && json.data.token) {",
                    "    if (pm.environment && pm.environment.name) {",
                    '        pm.environment.set("token", json.data.token);',
                    "    }",
                    f'    pm.collectionVariables.set("{variable}", {expression});',
                    "}",
                ]
            )
        elif variable == "conversationId" and expression == "json.data.conversationId":
            script.extend(
                [
                    (
                        "if (json && json.code === 0 && json.data "
                        "&& json.data.conversationId !== undefined "
                        "&& json.data.conversationId !== null) {"
                    ),
                    '    pm.collectionVariables.set("conversationId", json.data.conversationId);',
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
                        f"if (json && json.code === 0 && {saved_value} !== undefined "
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
    formdata: list[dict[str, Any]] | None = None,
    query: Any = None,
    variables: list[dict[str, Any]] | None = None,
    tests: list[str] | None = None,
    save: dict[str, str] | None = None,
) -> dict[str, Any]:
    """Build one Postman v2.1 request item from a compact request spec."""
    method = method.upper()
    shape_key = (method, path)
    assert shape_key in RESPONSE_SHAPES, f"missing response shape for {shape_key}"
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
        "method": method,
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
    elif formdata is not None:
        request["body"] = {"mode": "formdata", "formdata": formdata}

    return {
        "name": name,
        "event": [
            {
                "listen": "test",
                "script": {
                    "type": "text/javascript",
                    "exec": _test_script(
                        implemented, tests, save, RESPONSE_SHAPES[shape_key],
                        f"{method} {path}", NESTED_LIST_SHAPES.get(shape_key, {}),
                    ),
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
    collection_variables: dict[str, Any] = {
        "baseUrl": BASE_URL,
        "token": "",
        "account": DEFAULT_ACCOUNT,
        "password": DEFAULT_PASSWORD,
    }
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


def local_environment() -> dict[str, Any]:
    """Build the shared local Postman environment used across collections."""
    return {
        "name": "OneStroke Local",
        "values": [
            {"key": "baseUrl", "value": BASE_URL, "enabled": True},
            {"key": "token", "value": "", "enabled": True},
        ],
        "_postman_variable_scope": "environment",
    }


def write_environment(environment: dict[str, Any]) -> Path:
    """Write the shared environment without treating it as a collection."""
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    path = OUTPUT_DIR / "OneStroke-Local.postman_environment.json"
    path.write_text(
        json.dumps(environment, ensure_ascii=False, indent=2) + "\n",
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
        variables={"account": DEFAULT_ACCOUNT, "password": DEFAULT_PASSWORD},
    )


def statistics_checkin_collection() -> dict[str, Any]:
    checkin_tests = [
        'pm.test("打卡状态包含 checked 和 days", function () {',
        '    pm.expect(json.data.checked).to.be.a("boolean");',
        '    pm.expect(json.data.days).to.be.a("number");',
        "});",
    ]
    requests = [
        build_request(
            "获取学习概览",
            "GET",
            "/statistics/overview",
            True,
            tests=[
                'pm.test("学习概览字段均为数字", function () {',
                "    const fields = [\"checkinDays\", \"studyHours\", \"level\", \"finished\", \"exp\", \"nextExp\"];",
                "    fields.forEach(function (field) {",
                '        pm.expect(json.data[field]).to.be.a("number");',
                "    });",
                "});",
            ],
        ),
        build_request(
            "获取今日打卡状态",
            "GET",
            "/checkin/today",
            True,
            tests=checkin_tests,
        ),
        build_request(
            "执行打卡",
            "POST",
            "/checkin",
            True,
            body={"note": "完成楷书练习 20 分钟"},
            tests=checkin_tests,
        ),
        build_request(
            "获取打卡统计",
            "GET",
            "/checkin/stats",
            True,
            tests=[
                'pm.test("打卡统计字段均为数字", function () {',
                '    pm.expect(json.data.continuousDays).to.be.a("number");',
                '    pm.expect(json.data.totalDays).to.be.a("number");',
                "});",
            ],
        ),
    ]
    return build_collection("首页统计与打卡接口", requests)


def course_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "课程列表",
            "GET",
            "/courses",
            True,
            query={"keyword": "永字", "style": "楷书", "age": "6-12岁"},
            tests=[
                'pm.test("课程列表 data 为数组", function () {',
                "    pm.expect(json.data).to.be.an(\"array\");",
                "});",
            ],
        ),
        build_request(
            "课程详情",
            "GET",
            "/courses/{courseId}",
            True,
            tests=[
                'pm.test("课程详情 data 为对象", function () {',
                "    pm.expect(json.data).to.be.an(\"object\");",
                "});",
            ],
        ),
        build_request(
            "课程课时列表",
            "GET",
            "/courses/{courseId}/lessons",
            True,
            tests=[
                'pm.test("课程课时 data 为数组", function () {',
                "    pm.expect(json.data).to.be.an(\"array\");",
                "});",
            ],
        ),
    ]
    return build_collection("课程接口", requests, variables={"courseId": "1"})


def practice_collection() -> dict[str, Any]:
    record_body = {
        "title": "永字练习",
        "date": "2026-07-15",
        "course": "楷书 第3课",
        "image": "https://cdn.example.com/practice/1.jpg",
        "summary": "练习永字八法，横要有力度。",
        "teacherComment": "横画进步明显，继续保持。",
    }
    requests = [
        build_request(
            "练字记录列表",
            "GET",
            "/practice/records",
            True,
            tests=[
                'pm.test("练字记录 data 为数组", function () {',
                "    pm.expect(json.data).to.be.an(\"array\");",
                "});",
            ],
        ),
        build_request(
            "新增练字记录",
            "POST",
            "/practice/records",
            True,
            body=record_body,
            tests=[
                'pm.test("新增练字记录返回对象", function () {',
                "    pm.expect(json.data).to.be.an(\"object\");",
                "});",
            ],
            save={"practiceRecordId": "json.data.id"},
        ),
        build_request(
            "更新练字记录",
            "PUT",
            "/practice/records/{practiceRecordId}",
            True,
            body=record_body,
            tests=[
                'pm.test("更新练字记录返回对象", function () {',
                "    pm.expect(json.data).to.be.an(\"object\");",
                "});",
            ],
        ),
        build_request(
            "获取练习提示",
            "GET",
            "/practice/tips",
            True,
            tests=[
                'pm.test("练习提示 data 为数组", function () {',
                "    pm.expect(json.data).to.be.an(\"array\");",
                "});",
            ],
        ),
    ]
    return build_collection(
        "练字记录接口", requests, variables={"practiceRecordId": "1"}
    )


def work_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "我的作品列表",
            "GET",
            "/works",
            True,
            tests=[
                'pm.test("作品列表 data 为数组", function () {',
                "    pm.expect(json.data).to.be.an(\"array\");",
                "});",
            ],
        ),
        build_request(
            "上传作品信息",
            "POST",
            "/works",
            True,
            body={
                "title": "永字八法",
                "image": "https://cdn.example.com/work/1.jpg",
            },
            tests=[
                'pm.test("上传作品返回对象", function () {',
                "    pm.expect(json.data).to.be.an(\"object\");",
                "});",
            ],
            save={"workId": "json.data.id"},
        ),
        build_request(
            "删除作品",
            "DELETE",
            "/works/{workId}",
            True,
        ),
    ]
    return build_collection("作品接口", requests, variables={"workId": "1"})


def community_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "帖子列表【待实现】",
            "GET",
            "/community/posts",
            False,
            query={
                "tab": "square",
                "keyword": "永字",
                "pageNum": "1",
                "pageSize": "10",
            },
        ),
        build_request(
            "发布帖子【待实现】",
            "POST",
            "/community/posts",
            False,
            body={
                "text": "今天练习横画，感觉比以前稳了。",
                "images": ["https://cdn.example.com/post/new.jpg"],
                "topicIds": [1],
            },
        ),
        build_request(
            "点赞或取消点赞【待实现】",
            "PUT",
            "/community/posts/{postId}/like",
            False,
            body={"liked": True},
        ),
        build_request(
            "帖子评论列表【待实现】",
            "GET",
            "/community/posts/{postId}/comments",
            False,
            query={"pageNum": "1", "pageSize": "10"},
        ),
        build_request(
            "热门话题【待实现】",
            "GET",
            "/community/topics/hot",
            False,
        ),
    ]
    return build_collection("交流社区接口", requests, variables={"postId": "1"})


def notification_chat_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "通知列表",
            "GET",
            "/notifications",
            True,
            query={"type": "all", "page": "1", "size": "20"},
        ),
        build_request(
            "标记单条通知已读",
            "PUT",
            "/notifications/{notificationId}/read",
            True,
        ),
        build_request(
            "全部通知已读",
            "PUT",
            "/notifications/read-all",
            True,
        ),
        build_request(
            "搜索用户",
            "GET",
            "/users/search",
            True,
            query={"keyword": "老师", "role": "teacher", "page": "1", "size": "20"},
        ),
        build_request(
            "发送好友申请",
            "POST",
            "/friend-requests",
            True,
            body={"targetUserId": "{{friendUserId}}", "message": "你好，可以加个好友吗？"},
        ),
        build_request(
            "好友申请列表",
            "GET",
            "/friend-requests",
            True,
            query={"type": "received", "status": "pending", "page": "1", "size": "20"},
        ),
        build_request(
            "接受好友申请",
            "PUT",
            "/friend-requests/{friendRequestId}/accept",
            True,
            save={"conversationId": "json.data.conversationId"},
        ),
        build_request(
            "拒绝好友申请",
            "PUT",
            "/friend-requests/{friendRequestId}/reject",
            True,
        ),
        build_request(
            "好友列表",
            "GET",
            "/friends",
            True,
        ),
        build_request(
            "删除好友",
            "DELETE",
            "/friends/{friendUserId}",
            True,
        ),
        build_request(
            "会话列表",
            "GET",
            "/chat/conversations",
            True,
        ),
        build_request(
            "获取会话消息",
            "GET",
            "/chat/conversations/{conversationId}/messages",
            True,
            query={"beforeId": "", "pageSize": "20"},
        ),
        build_request(
            "发送消息",
            "POST",
            "/chat/conversations/{conversationId}/messages",
            True,
            body={
                "clientMessageId": "postman-message-001",
                "type": "text",
                "content": "好的！明天见",
                "image": None,
            },
        ),
        build_request(
            "标记会话已读",
            "PUT",
            "/chat/conversations/{conversationId}/read",
            True,
            body={"lastMessageId": None},
        ),
    ]
    return build_collection(
        "消息与聊天接口",
        requests,
        variables={
            "friendUserId": "2",
            "friendRequestId": "1",
            "conversationId": "1",
            "notificationId": "1",
        },
    )


def assignment_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "作业列表【待实现】",
            "GET",
            "/assignments",
            False,
            query={"status": "pending"},
        ),
        build_request(
            "作业详情【待实现】",
            "GET",
            "/assignments/{assignmentId}",
            False,
        ),
        build_request(
            "提交作业【待实现】",
            "POST",
            "/assignments/{assignmentId}/submissions",
            False,
            body={
                "images": ["https://cdn.example.com/assignment/1.jpg"],
                "note": "颜真卿多宝塔碑临摹",
            },
        ),
        build_request(
            "获取批改详情【待实现】",
            "GET",
            "/assignments/submissions/{submissionId}/correction",
            False,
        ),
    ]
    return build_collection(
        "作业与批改接口",
        requests,
        variables={"assignmentId": "1", "submissionId": "21"},
    )


def shop_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "商品分类列表【待实现】", "GET", "/shop/categories", False
        ),
        build_request("商城横幅【待实现】", "GET", "/shop/banner", False),
        build_request(
            "商品列表【待实现】",
            "GET",
            "/shop/products",
            False,
            query={"category": "all", "featured": "true"},
        ),
        build_request("获取购物车【待实现】", "GET", "/shop/cart", False),
        build_request(
            "加入购物车【待实现】",
            "POST",
            "/shop/cart/items",
            False,
            body={"productId": 1, "quantity": 1},
        ),
        build_request(
            "修改购物车数量【待实现】",
            "PUT",
            "/shop/cart/items/{productId}",
            False,
            body={"quantity": 3},
        ),
        build_request(
            "删除购物车商品【待实现】",
            "DELETE",
            "/shop/cart/items/{productId}",
            False,
        ),
    ]
    return build_collection("周边商城接口", requests, variables={"productId": "1"})


def file_upload_collection() -> dict[str, Any]:
    requests = [
        build_request(
            "上传单个文件",
            "POST",
            "/files",
            True,
            formdata=[
                {"key": "file", "type": "file", "src": []},
                {"key": "scene", "value": "work", "type": "text"},
            ],
        )
    ]
    return build_collection("文件上传接口", requests)


COLLECTION_BUILDERS = {
    "用户相关接口": user_collection,
    "首页统计与打卡接口": statistics_checkin_collection,
    "课程接口": course_collection,
    "练字记录接口": practice_collection,
    "作品接口": work_collection,
    "交流社区接口": community_collection,
    "消息与聊天接口": notification_chat_collection,
    "作业与批改接口": assignment_collection,
    "周边商城接口": shop_collection,
    "文件上传接口": file_upload_collection,
}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--only", choices=COLLECTION_BUILDERS)
    args = parser.parse_args()

    selected = [args.only] if args.only else list(COLLECTION_BUILDERS)
    for name in selected:
        path = write_collection(name, COLLECTION_BUILDERS[name]())
        print(path.relative_to(ROOT))
    if not args.only:
        path = write_environment(local_environment())
        print(path.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

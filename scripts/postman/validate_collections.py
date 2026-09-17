"""Validate the generated Postman collections against the documented API contract."""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import Iterator


ROOT = Path(__file__).resolve().parents[2]
COLLECTION_DIR = ROOT / "docs" / "backend" / "postman"
ENVIRONMENT_PATH = COLLECTION_DIR / "OneStroke-Local.postman_environment.json"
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
BASE_URL = "http://localhost:8080/api"
DEFAULT_ACCOUNT = "13800000000"
DEFAULT_PASSWORD = "123456"

EXPECTED_COLLECTIONS = {
    "用户相关接口.postman_collection.json": 5,
    "首页统计与打卡接口.postman_collection.json": 4,
    "课程接口.postman_collection.json": 3,
    "练字记录接口.postman_collection.json": 4,
    "作品接口.postman_collection.json": 3,
    "交流社区接口.postman_collection.json": 5,
    "消息与聊天接口.postman_collection.json": 14,
    "作业与批改接口.postman_collection.json": 4,
    "周边商城接口.postman_collection.json": 7,
    "文件上传接口.postman_collection.json": 1,
}
EXPECTED_REQUEST_COUNT = 50
EXPECTED_CONTROLLER_COUNT = 32
EXPECTED_PENDING_COUNT = 18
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
    ("GET", "/users/search"),
    ("POST", "/friend-requests"),
    ("GET", "/friend-requests"),
    ("PUT", "/friend-requests/{id}/accept"),
    ("PUT", "/friend-requests/{id}/reject"),
    ("GET", "/friends"),
    ("DELETE", "/friends/{friendUserId}"),
    ("PUT", "/chat/conversations/{id}/read"),
}

PATH_VARIABLES = {
    "notificationId": "id",
    "courseId": "id",
    "practiceRecordId": "id",
    "workId": "id",
    "postId": "id",
    "conversationId": "id",
    "friendRequestId": "id",
    "friendUserId": "friendUserId",
    "assignmentId": "id",
    "submissionId": "submissionId",
    "productId": "productId",
}


def request_spec(
    name: str,
    method: str,
    path: str,
    *,
    query: dict[str, str] | None = None,
    body: dict | None = None,
    formdata: list[dict] | None = None,
) -> dict:
    return {
        "name": name,
        "method": method,
        "path": path,
        "query": query or {},
        "body": body,
        "formdata": formdata,
    }


RECORD_BODY = {
    "title": "永字练习", "date": "2026-07-15", "course": "楷书 第3课",
    "image": "https://cdn.example.com/practice/1.jpg",
    "summary": "练习永字八法，横要有力度。", "teacherComment": "横画进步明显，继续保持。",
}
EXPECTED_REQUESTS: dict[str, list[dict]] = {
    "用户相关接口.postman_collection.json": [
        request_spec("注册", "POST", "/auth/register", body={"account": "xiaoming", "password": "123456", "name": "小明同学", "phone": "13800000000"}),
        request_spec("登录", "POST", "/auth/login", body={"account": "{{account}}", "password": "{{password}}"}),
        request_spec("获取当前用户", "GET", "/auth/me"),
        request_spec("更新个人资料【待实现】", "PUT", "/users/me", body={"name": "王小明", "grade": "五年级", "school": "北京市范例小学", "email": "wangming@example.com", "notificationEnabled": True}),
        request_spec("修改密码【待实现】", "PATCH", "/users/me/password", body={"oldPassword": "{{password}}", "newPassword": "654321", "confirmPassword": "654321"}),
    ],
    "首页统计与打卡接口.postman_collection.json": [
        request_spec("获取学习概览", "GET", "/statistics/overview"),
        request_spec("获取今日打卡状态", "GET", "/checkin/today"),
        request_spec("执行打卡", "POST", "/checkin", body={"note": "完成楷书练习 20 分钟"}),
        request_spec("获取打卡统计", "GET", "/checkin/stats"),
    ],
    "课程接口.postman_collection.json": [
        request_spec("课程列表", "GET", "/courses", query={"keyword": "永字", "style": "楷书", "age": "6-12岁"}),
        request_spec("课程详情", "GET", "/courses/{courseId}"),
        request_spec("课程课时列表", "GET", "/courses/{courseId}/lessons"),
    ],
    "练字记录接口.postman_collection.json": [
        request_spec("练字记录列表", "GET", "/practice/records"),
        request_spec("新增练字记录", "POST", "/practice/records", body=RECORD_BODY),
        request_spec("更新练字记录", "PUT", "/practice/records/{practiceRecordId}", body=RECORD_BODY),
        request_spec("获取练习提示", "GET", "/practice/tips"),
    ],
    "作品接口.postman_collection.json": [
        request_spec("我的作品列表", "GET", "/works"),
        request_spec("上传作品信息", "POST", "/works", body={"title": "永字八法", "image": "https://cdn.example.com/work/1.jpg"}),
        request_spec("删除作品", "DELETE", "/works/{workId}"),
    ],
    "交流社区接口.postman_collection.json": [
        request_spec("帖子列表【待实现】", "GET", "/community/posts", query={"tab": "square", "keyword": "永字", "pageNum": "1", "pageSize": "10"}),
        request_spec("发布帖子【待实现】", "POST", "/community/posts", body={"text": "今天练习横画，感觉比以前稳了。", "images": ["https://cdn.example.com/post/new.jpg"], "topicIds": [1]}),
        request_spec("点赞或取消点赞【待实现】", "PUT", "/community/posts/{postId}/like", body={"liked": True}),
        request_spec("帖子评论列表【待实现】", "GET", "/community/posts/{postId}/comments", query={"pageNum": "1", "pageSize": "10"}),
        request_spec("热门话题【待实现】", "GET", "/community/topics/hot"),
    ],
    "消息与聊天接口.postman_collection.json": [
        request_spec("通知列表", "GET", "/notifications", query={"type": "all", "page": "1", "size": "20"}),
        request_spec("标记单条通知已读", "PUT", "/notifications/{notificationId}/read"),
        request_spec("全部通知已读", "PUT", "/notifications/read-all"),
        request_spec("搜索用户", "GET", "/users/search", query={"keyword": "老师", "role": "teacher", "page": "1", "size": "20"}),
        request_spec("发送好友申请", "POST", "/friend-requests", body={"targetUserId": "{{friendUserId}}", "message": "你好，可以加个好友吗？"}),
        request_spec("好友申请列表", "GET", "/friend-requests", query={"type": "received", "status": "pending", "page": "1", "size": "20"}),
        request_spec("接受好友申请", "PUT", "/friend-requests/{friendRequestId}/accept"),
        request_spec("拒绝好友申请", "PUT", "/friend-requests/{friendRequestId}/reject"),
        request_spec("好友列表", "GET", "/friends"),
        request_spec("删除好友", "DELETE", "/friends/{friendUserId}"),
        request_spec("会话列表", "GET", "/chat/conversations"),
        request_spec("获取会话消息", "GET", "/chat/conversations/{conversationId}/messages", query={"beforeId": "", "pageSize": "20"}),
        request_spec("发送消息", "POST", "/chat/conversations/{conversationId}/messages", body={"clientMessageId": "postman-message-001", "type": "text", "content": "好的！明天见", "image": None}),
        request_spec("标记会话已读", "PUT", "/chat/conversations/{conversationId}/read", body={"lastMessageId": None}),
    ],
    "作业与批改接口.postman_collection.json": [
        request_spec("作业列表【待实现】", "GET", "/assignments", query={"status": "pending"}),
        request_spec("作业详情【待实现】", "GET", "/assignments/{assignmentId}"),
        request_spec("提交作业【待实现】", "POST", "/assignments/{assignmentId}/submissions", body={"images": ["https://cdn.example.com/assignment/1.jpg"], "note": "颜真卿多宝塔碑临摹"}),
        request_spec("获取批改详情【待实现】", "GET", "/assignments/submissions/{submissionId}/correction"),
    ],
    "周边商城接口.postman_collection.json": [
        request_spec("商品分类列表【待实现】", "GET", "/shop/categories"),
        request_spec("商城横幅【待实现】", "GET", "/shop/banner"),
        request_spec("商品列表【待实现】", "GET", "/shop/products", query={"category": "all", "featured": "true"}),
        request_spec("获取购物车【待实现】", "GET", "/shop/cart"),
        request_spec("加入购物车【待实现】", "POST", "/shop/cart/items", body={"productId": 1, "quantity": 1}),
        request_spec("修改购物车数量【待实现】", "PUT", "/shop/cart/items/{productId}", body={"quantity": 3}),
        request_spec("删除购物车商品【待实现】", "DELETE", "/shop/cart/items/{productId}"),
    ],
    "文件上传接口.postman_collection.json": [
        request_spec("上传单个文件", "POST", "/files", formdata=[{"key": "file", "type": "file", "src": []}, {"key": "scene", "value": "work", "type": "text"}]),
    ],
}
EXPECTED_RESOURCE_VARIABLES = {
    "用户相关接口.postman_collection.json": {},
    "首页统计与打卡接口.postman_collection.json": {},
    "课程接口.postman_collection.json": {"courseId": "1"},
    "练字记录接口.postman_collection.json": {"practiceRecordId": "1"},
    "作品接口.postman_collection.json": {"workId": "1"},
    "交流社区接口.postman_collection.json": {"postId": "1"},
    "消息与聊天接口.postman_collection.json": {"friendUserId": "2", "friendRequestId": "1", "conversationId": "1", "notificationId": "1"},
    "作业与批改接口.postman_collection.json": {"assignmentId": "1", "submissionId": "21"},
    "周边商城接口.postman_collection.json": {"productId": "1"},
    "文件上传接口.postman_collection.json": {},
}

EXPECTED_RESPONSE_SHAPES = {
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

EXPECTED_NESTED_LIST_SHAPES = {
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


def normalize_documented_path(path: str) -> str:
    """Normalize a single-brace manifest path like a generated Postman URL."""
    return re.sub(
        r"\{([^{}]+)\}",
        lambda match: "{" + PATH_VARIABLES.get(match.group(1), match.group(1)) + "}",
        path,
    )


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


def assert_sets_environment_token(item: dict) -> None:
    source = test_source(item)
    assert "pm.environment && pm.environment.name" in source, (
        f"request {item.get('name')!r} must guard environment token persistence"
    )
    assert re.search(r"pm\.environment\.set\(\s*['\"]token['\"]", source), (
        f"request {item.get('name')!r} must set environment variable 'token' in tests"
    )


def test_source(item: dict) -> str:
    events = [event for event in item.get("event", []) if event.get("listen") == "test"]
    assert len(events) == 1, f"request {item.get('name')!r} must have exactly one test event"
    script = events[0].get("script", {}).get("exec")
    assert isinstance(script, list), f"request {item.get('name')!r} test script must be an array"
    return "\n".join(script)


def assert_request_contract(filename: str, item: dict, spec: dict) -> None:
    actual = (item.get("name"), *request_mapping(item))
    expected_path = normalize_documented_path(spec["path"])
    expected = (spec["name"], spec["method"], expected_path)
    assert actual == expected, (
        f"{filename}: request manifest mismatch; expected {expected}, found {actual}"
    )

    request = item["request"]
    url = request.get("url")
    assert isinstance(url, dict), f"{filename}: {spec['name']} URL must be an object"
    actual_query = {
        entry.get("key"): entry.get("value") for entry in url.get("query", [])
    }
    assert len(url.get("query", [])) == len(actual_query), (
        f"{filename}: {spec['name']} query contains duplicate keys"
    )
    assert actual_query == spec["query"], (
        f"{filename}: {spec['name']} query mismatch; expected {spec['query']}, "
        f"found {actual_query}"
    )
    expected_raw = "{{baseUrl}}" + re.sub(
        r"\{([^{}]+)\}", r"{{\1}}", spec["path"]
    )
    if spec["query"]:
        expected_raw += "?" + "&".join(
            f"{key}={value}" for key, value in spec["query"].items()
        )
    assert url.get("raw") == expected_raw, (
        f"{filename}: {spec['name']} raw URL mismatch"
    )

    body = request.get("body")
    if spec["body"] is not None:
        assert isinstance(body, dict) and body.get("mode") == "raw", (
            f"{filename}: {spec['name']} must use a raw JSON body"
        )
        assert json.loads(body.get("raw", "")) == spec["body"], (
            f"{filename}: {spec['name']} JSON body mismatch"
        )
        assert body.get("options") == {"raw": {"language": "json"}}, (
            f"{filename}: {spec['name']} must identify the raw body as JSON"
        )
        assert request.get("header") == [
            {"key": "Content-Type", "value": "application/json", "type": "text"}
        ], f"{filename}: {spec['name']} JSON Content-Type header mismatch"
    elif spec["formdata"] is not None:
        assert isinstance(body, dict) and body.get("mode") == "formdata", (
            f"{filename}: {spec['name']} must use multipart formdata"
        )
        assert body.get("formdata") == spec["formdata"], (
            f"{filename}: {spec['name']} formdata mismatch"
        )
        assert request.get("header") == [], (
            f"{filename}: {spec['name']} must not set a manual Content-Type header"
        )
    else:
        assert body is None, f"{filename}: {spec['name']} must not have a request body"

    if spec["path"] in PUBLIC_PATHS:
        assert request.get("auth") == {"type": "noauth"}, (
            f"{filename}: {spec['name']} must use public noauth"
        )
    else:
        assert_bearer_token(item)

    source = test_source(item)
    required_assertions = (
        "pm.expect(pm.response.code).to.be.within(200, 299)",
        'pm.expect(pm.response.headers.get("Content-Type")).to.include("application/json")',
        "json = pm.response.json()",
        "pm.expect(json.code).to.eql(0)",
        'pm.expect(json.message).to.be.a("string")',
        f"// contract-shape: {spec['method']} {spec['path']}",
        'pm.test("响应 data 符合接口字段契约"',
    )
    missing = [marker for marker in required_assertions if marker not in source]
    assert not missing, (
        f"{filename}: {spec['name']} missing assertion semantics: {missing}"
    )
    shape_type, required_keys, item_required_keys = EXPECTED_RESPONSE_SHAPES[
        (spec["method"], spec["path"])
    ]
    if shape_type == "null":
        shape_assertions = ["pm.expect(json.data).to.eql(null)"]
    else:
        shape_assertions = [f'pm.expect(json.data).to.be.an("{shape_type}")']
        shape_assertions.extend(
            f'pm.expect(json.data).to.have.property("{key}")'
            for key in required_keys
        )
        if item_required_keys:
            shape_assertions.append("json.data.forEach(function (item)")
            shape_assertions.extend(
                f'pm.expect(item).to.have.property("{key}")'
                for key in item_required_keys
            )
    missing_shapes = [marker for marker in shape_assertions if marker not in source]
    assert not missing_shapes, (
        f"{filename}: {spec['name']} missing endpoint shape assertions: "
        f"{missing_shapes}"
    )
    if shape_type != "null":
        assert "pm.expect(json.data).to.eql(null)" not in source, (
            f"{filename}: {spec['name']} has a contradictory null data assertion"
        )
    nested_contracts = EXPECTED_NESTED_LIST_SHAPES.get(
        (spec["method"], spec["path"]), {}
    )
    nested_assertions: list[str] = []
    for list_key, (item_keys, nested_objects) in nested_contracts.items():
        nested_assertions.extend([
            f'pm.expect(json.data.{list_key}).to.be.an("array")',
            f"json.data.{list_key}.forEach(function (item)",
        ])
        nested_assertions.extend(
            f'pm.expect(item).to.have.property("{key}")' for key in item_keys
        )
        for object_key, object_keys in nested_objects.items():
            nested_assertions.append(
                f'pm.expect(item.{object_key}).to.be.an("object")'
            )
            nested_assertions.extend(
                f'pm.expect(item.{object_key}).to.have.property("{key}")'
                for key in object_keys
            )
    missing_nested = [marker for marker in nested_assertions if marker not in source]
    assert not missing_nested, (
        f"{filename}: {spec['name']} missing nested item assertions: "
        f"{missing_nested}"
    )


def _strip_java_comments(source: str) -> str:
    """Remove Java line/block comments while preserving quoted strings."""
    result: list[str] = []
    index = 0
    state = "code"
    while index < len(source):
        char = source[index]
        following = source[index + 1] if index + 1 < len(source) else ""
        if state == "code":
            if char == "/" and following == "/":
                state = "line_comment"
                result.extend("  ")
                index += 2
                continue
            if char == "/" and following == "*":
                state = "block_comment"
                result.extend("  ")
                index += 2
                continue
            if char == '"':
                state = "string"
            elif char == "'":
                state = "character"
            result.append(char)
            index += 1
            continue
        if state == "line_comment":
            if char in "\r\n":
                state = "code"
                result.append(char)
            else:
                result.append(" ")
            index += 1
            continue
        if state == "block_comment":
            if char == "*" and following == "/":
                state = "code"
                result.extend("  ")
                index += 2
            else:
                result.append(char if char in "\r\n" else " ")
                index += 1
            continue
        result.append(char)
        if char == "\\" and following:
            result.append(following)
            index += 2
            continue
        if (state == "string" and char == '"') or (
            state == "character" and char == "'"
        ):
            state = "code"
        index += 1
    return "".join(result)


def extract_controller_mappings(source: str) -> set[tuple[str, str]]:
    """Extract mappings from one real, uncommented Spring controller source."""
    source = _strip_java_comments(source)
    class_match = re.search(r"\bclass\s+[A-Za-z_$][\w$]*", source)
    if class_match is None:
        return set()
    class_annotations = source[:class_match.start()]
    if re.search(r"@(?:Rest)?Controller\b", class_annotations) is None:
        return set()

    prefix_matches = list(
        re.finditer(r'@RequestMapping\s*\(\s*"([^\"]*)"\s*\)', class_annotations)
    )
    prefix = prefix_matches[-1].group(1) if prefix_matches else ""
    mappings: set[tuple[str, str]] = set()
    for match in re.finditer(
        r'@(Get|Post|Put|Delete|Patch)Mapping\b(?:\s*\(\s*"([^\"]*)"\s*\))?',
        source[class_match.end():],
    ):
        suffix = match.group(2) or ""
        full_path = prefix + suffix
        if full_path == "/api":
            full_path = ""
        elif full_path.startswith("/api/"):
            full_path = full_path[4:]
        mappings.add((match.group(1).upper(), normalize_path(full_path)))
    return mappings


def controller_mappings() -> set[tuple[str, str]]:
    """Extract mappings from real Spring controller source files."""
    controller_paths = sorted(CONTROLLER_DIR.glob("*.java"))
    assert controller_paths, f"no controllers found in {CONTROLLER_DIR}"
    mappings: set[tuple[str, str]] = set()
    for path in controller_paths:
        mappings.update(extract_controller_mappings(path.read_text(encoding="utf-8")))

    assert len(mappings) == EXPECTED_CONTROLLER_COUNT, (
        f"expected {EXPECTED_CONTROLLER_COUNT} controller mappings, found {len(mappings)}"
    )
    return mappings


def validate() -> None:
    assert COLLECTION_DIR.is_dir(), (
        f"missing Postman output directory: {COLLECTION_DIR.relative_to(ROOT)}"
    )
    assert set(EXPECTED_REQUESTS) == set(EXPECTED_COLLECTIONS), (
        "request manifest collection filenames are incomplete"
    )
    manifest_requests = [
        spec for specs in EXPECTED_REQUESTS.values() for spec in specs
    ]
    assert len(manifest_requests) == EXPECTED_REQUEST_COUNT, (
        f"request manifest must contain exactly {EXPECTED_REQUEST_COUNT} requests"
    )
    manifest_shape_keys = {
        (spec["method"], spec["path"]) for spec in manifest_requests
    }
    assert manifest_shape_keys == set(EXPECTED_RESPONSE_SHAPES), (
        "response-shape manifest must exactly cover the request manifest"
    )
    assert set(EXPECTED_NESTED_LIST_SHAPES) <= manifest_shape_keys, (
        "nested response-shape manifest contains unknown requests"
    )

    assert ENVIRONMENT_PATH.is_file(), (
        f"missing Postman environment: {ENVIRONMENT_PATH.relative_to(ROOT)}"
    )
    environment = json.loads(ENVIRONMENT_PATH.read_text(encoding="utf-8"))
    assert environment == {
        "name": "OneStroke Local",
        "values": [
            {"key": "baseUrl", "value": BASE_URL, "enabled": True},
            {"key": "token", "value": "", "enabled": True},
        ],
        "_postman_variable_scope": "environment",
    }, "OneStroke Local environment contract mismatch"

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
        assert all(entry.get("type") == "string" for entry in variables), (
            f"{filename} collection variables must all be strings"
        )
        variable_values = {entry.get("key"): entry.get("value") for entry in variables}
        assert len(variable_values) == len(variables), (
            f"{filename} collection variables contain duplicate keys"
        )
        expected_variables = {
            "baseUrl": BASE_URL,
            "token": "",
            "account": DEFAULT_ACCOUNT,
            "password": DEFAULT_PASSWORD,
            **EXPECTED_RESOURCE_VARIABLES[filename],
        }
        assert variable_values == expected_variables, (
            f"{filename} variables mismatch; baseUrl and standalone credentials "
            f"must be exact: expected {expected_variables}, found {variable_values}"
        )

        specs = EXPECTED_REQUESTS[filename]
        assert len(specs) == len(requests)
        for item, spec in zip(requests, specs):
            assert_request_contract(filename, item, spec)
            mapping = request_mapping(item)
            all_mappings.add(mapping)

        all_items.extend(requests)

    assert len(all_items) == EXPECTED_REQUEST_COUNT, (
        f"expected {EXPECTED_REQUEST_COUNT} requests, found {len(all_items)}"
    )
    manifest_keys = [
        (item.get("name"), *request_mapping(item)) for item in all_items
    ]
    assert len(manifest_keys) == len(set(manifest_keys)), (
        "request manifest contains duplicate or substituted requests"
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
        assert_sets_environment_token(public_items[public_path])

    print(
        f"Validated {len(EXPECTED_COLLECTIONS)} collections, "
        f"{len(all_items)} requests, "
        f"{len(current_controller_mappings)} implemented controller mappings covered, "
        f"and {len(pending_items)} planned markers."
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

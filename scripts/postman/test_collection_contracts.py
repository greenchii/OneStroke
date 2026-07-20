"""Focused regression tests for the strengthened Postman contract."""

from __future__ import annotations

import copy
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts.postman import generate_collections as generator
from scripts.postman import validate_collections as validator


def script_source(item: dict) -> str:
    event = next(event for event in item["event"] if event["listen"] == "test")
    return "\n".join(event["script"]["exec"])


class StrengthenedContractTests(unittest.TestCase):
    def test_messaging_collection_and_shared_environment_contract(self) -> None:
        collection = generator.notification_chat_collection()
        items = collection["item"]
        self.assertEqual(len(items), 14)
        self.assertEqual(
            [item["name"] for item in items],
            [
                "通知列表",
                "标记单条通知已读",
                "全部通知已读",
                "搜索用户",
                "发送好友申请",
                "好友申请列表",
                "接受好友申请",
                "拒绝好友申请",
                "好友列表",
                "删除好友",
                "会话列表",
                "获取会话消息",
                "发送消息",
                "标记会话已读",
            ],
        )
        self.assertFalse(any("【待实现】" in item["name"] for item in items))

        variables = {
            entry["key"]: entry["value"] for entry in collection["variable"]
        }
        self.assertEqual(variables["friendUserId"], "2")
        self.assertEqual(variables["friendRequestId"], "1")
        self.assertEqual(variables["conversationId"], "1")
        self.assertEqual(variables["notificationId"], "1")

        search = items[3]
        query = {
            entry["key"]: entry["value"]
            for entry in search["request"]["url"]["query"]
        }
        self.assertIn("role", query)

        accept_source = script_source(items[6])
        self.assertIn(
            'pm.collectionVariables.set("conversationId", json.data.conversationId)',
            accept_source,
        )
        send_body = json.loads(items[12]["request"]["body"]["raw"])
        self.assertEqual(send_body["clientMessageId"], "postman-message-001")

        environment = generator.local_environment()
        self.assertEqual(environment["name"], "OneStroke Local")
        self.assertEqual(environment["values"][0]["key"], "baseUrl")
        self.assertEqual(environment["values"][1]["key"], "token")
        self.assertEqual(environment["_postman_variable_scope"], "environment")

    def test_auth_saves_token_to_environment_and_collection(self) -> None:
        for item in generator.user_collection()["item"][:2]:
            source = script_source(item)
            self.assertIn('pm.environment.set("token", json.data.token)', source)
            self.assertIn('pm.collectionVariables.set("token", json.data.token)', source)

    def test_community_posts_enforces_nested_item_fields(self) -> None:
        item = generator.community_collection()["item"][0]
        source = script_source(item)
        self.assertIn("json.data.items.forEach(function (item)", source)
        for key in (
            "id", "authorId", "author", "grade", "avatar", "createdAt",
            "text", "images", "likes", "comments", "shares", "liked",
        ):
            self.assertIn(
                f'pm.expect(item).to.have.property("{key}")', source
            )

    def test_validator_rejects_manual_multipart_content_type(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            for name, builder in generator.COLLECTION_BUILDERS.items():
                document = copy.deepcopy(builder())
                if name == "文件上传接口":
                    document["item"][0]["request"]["header"] = [
                        {"key": "content-type", "value": "multipart/form-data"}
                    ]
                (output / f"{name}.postman_collection.json").write_text(
                    json.dumps(document, ensure_ascii=False), encoding="utf-8"
                )
            with patch.object(validator, "COLLECTION_DIR", output):
                with self.assertRaisesRegex(AssertionError, "Content-Type"):
                    validator.validate()

    def test_validator_rejects_missing_nested_item_assertion(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            for name, builder in generator.COLLECTION_BUILDERS.items():
                document = copy.deepcopy(builder())
                if name == "交流社区接口":
                    script = document["item"][0]["event"][0]["script"]["exec"]
                    script.remove(
                        '        pm.expect(item).to.have.property("shares");'
                    )
                (output / f"{name}.postman_collection.json").write_text(
                    json.dumps(document, ensure_ascii=False), encoding="utf-8"
                )
            with patch.object(validator, "COLLECTION_DIR", output):
                with self.assertRaisesRegex(AssertionError, "nested item assertions"):
                    validator.validate()

    def test_planned_request_rejects_json_4xx_envelope(self) -> None:
        item = generator.build_request(
            "热门话题【待实现】", "GET", "/community/topics/hot", False
        )
        source = script_source(item)
        self.assertIn("pm.expect(pm.response.code).to.be.within(200, 299)", source)
        self.assertIn("pm.expect(json.code).to.eql(0)", source)
        self.assertNotIn("if (pm.response.code >= 200", source)

    def test_variable_save_guards_json_before_reading_code(self) -> None:
        item = generator.build_request(
            "save",
            "POST",
            "/practice/records",
            True,
            save={"token": "json.data.token", "resourceId": "json.data.id"},
        )
        source = script_source(item)
        self.assertNotIn("if (json.code === 0", source)
        self.assertGreaterEqual(source.count("if (json && json.code === 0"), 2)

    def test_validator_rejects_manifest_request_name_substitution(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            for name, builder in generator.COLLECTION_BUILDERS.items():
                document = copy.deepcopy(builder())
                if name == "交流社区接口":
                    document["item"][0]["name"] = "替代请求【待实现】"
                (output / f"{name}.postman_collection.json").write_text(
                    json.dumps(document, ensure_ascii=False), encoding="utf-8"
                )
            with patch.object(validator, "COLLECTION_DIR", output):
                with self.assertRaisesRegex(AssertionError, "request manifest"):
                    validator.validate()

    def test_validator_rejects_wrong_base_url(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            for name, builder in generator.COLLECTION_BUILDERS.items():
                document = copy.deepcopy(builder())
                document["variable"][0]["value"] = "http://localhost:9999/api"
                (output / f"{name}.postman_collection.json").write_text(
                    json.dumps(document, ensure_ascii=False), encoding="utf-8"
                )
            with patch.object(validator, "COLLECTION_DIR", output):
                with self.assertRaisesRegex(AssertionError, "baseUrl"):
                    validator.validate()

    def test_every_collection_has_standalone_credentials(self) -> None:
        for name, builder in generator.COLLECTION_BUILDERS.items():
            variables = {entry["key"]: entry["value"] for entry in builder()["variable"]}
            with self.subTest(collection=name):
                self.assertEqual(variables.get("account"), "13800000000")
                self.assertEqual(variables.get("password"), "123456")

    def test_controller_mapping_extractor_ignores_non_controllers_and_comments(self) -> None:
        self.assertTrue(
            hasattr(validator, "extract_controller_mappings"),
            "validator must expose a pure controller mapping extractor",
        )
        controller_source = r'''
            @RestController
            @RequestMapping("/api/real")
            public class RealController {
                @GetMapping("/items")
                public void list() {}
                // @PostMapping("/commented-line")
                /*
                 * @DeleteMapping("/commented-block")
                 */
            }
        '''
        helper_source = r'''
            public class MappingHelper {
                @GetMapping("/not-a-controller")
                public void helper() {}
            }
        '''
        mvc_controller_source = r'''
            @Controller
            @RequestMapping("/api/mvc")
            public class MvcController {
                @PostMapping("/submit")
                public void submit() {}
            }
        '''
        commented_controller_source = r'''
            // @RestController
            // @RequestMapping("/api/fake")
            public class FakeController {
                /* @GetMapping("/also-fake") */
            }
        '''

        self.assertEqual(
            validator.extract_controller_mappings(controller_source),
            {("GET", "/real/items")},
        )
        self.assertEqual(
            validator.extract_controller_mappings(helper_source), set()
        )
        self.assertEqual(
            validator.extract_controller_mappings(mvc_controller_source),
            {("POST", "/mvc/submit")},
        )
        self.assertEqual(
            validator.extract_controller_mappings(commented_controller_source), set()
        )

    def test_delete_work_uses_documented_success_object_shape(self) -> None:
        item = next(
            item
            for item in generator.work_collection()["item"]
            if item["name"] == "删除作品"
        )
        source = script_source(item)
        self.assertIn('pm.expect(json.data).to.be.an("object")', source)
        self.assertIn('pm.expect(json.data).to.have.property("success")', source)
        self.assertNotIn("data 为空", source)

    def test_file_upload_is_an_implemented_multipart_contract(self) -> None:
        item = generator.file_upload_collection()["item"][0]
        self.assertEqual(item["name"], "上传单个文件")
        self.assertEqual(item["request"]["method"], "POST")
        self.assertEqual(item["request"]["url"]["raw"], "{{baseUrl}}/files")
        self.assertEqual(item["request"]["body"]["mode"], "formdata")
        self.assertEqual(
            item["request"]["description"], "接口已在当前后端实现。"
        )


if __name__ == "__main__":
    unittest.main()

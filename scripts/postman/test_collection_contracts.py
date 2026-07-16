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
                self.assertEqual(variables.get("account"), "demo")
                self.assertEqual(variables.get("password"), "123456")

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


if __name__ == "__main__":
    unittest.main()

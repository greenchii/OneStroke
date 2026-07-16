"""Focused regression tests for the Postman collection contract validator."""

from __future__ import annotations

import json
import importlib.util
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch


MODULE_PATH = Path(__file__).with_name("validate_collections.py")
MODULE_SPEC = importlib.util.spec_from_file_location("validate_collections", MODULE_PATH)
assert MODULE_SPEC is not None and MODULE_SPEC.loader is not None
validate_collections = importlib.util.module_from_spec(MODULE_SPEC)
MODULE_SPEC.loader.exec_module(validate_collections)


class CollectionFilenameValidationTests(unittest.TestCase):
    def test_validate_rejects_an_extra_collection_filename(self) -> None:
        with tempfile.TemporaryDirectory() as temporary_directory:
            collection_dir = Path(temporary_directory)
            collection = {
                "info": {"schema": validate_collections.POSTMAN_SCHEMA},
                "item": [],
                "variable": [
                    {"key": "baseUrl", "value": "http://localhost"},
                    {"key": "token", "value": ""},
                ],
            }
            (collection_dir / "expected.postman_collection.json").write_text(
                json.dumps(collection), encoding="utf-8"
            )
            (collection_dir / "extra.postman_collection.json").write_text(
                json.dumps(collection), encoding="utf-8"
            )

            with (
                patch.object(validate_collections, "COLLECTION_DIR", collection_dir),
                patch.object(
                    validate_collections,
                    "EXPECTED_COLLECTIONS",
                    {"expected.postman_collection.json": 0},
                ),
                patch.object(validate_collections, "EXPECTED_REQUEST_COUNT", 0),
                patch.object(validate_collections, "EXPECTED_PENDING_COUNT", 0),
                patch.object(validate_collections, "PUBLIC_PATHS", set()),
                patch.object(validate_collections, "REQUIRED_MAPPINGS", set()),
                patch.object(validate_collections, "controller_mappings", return_value=set()),
            ):
                with self.assertRaisesRegex(
                    AssertionError, "unexpected Postman collections"
                ):
                    validate_collections.validate()


if __name__ == "__main__":
    unittest.main()

import tempfile
import unittest
from pathlib import Path

from scripts.check_no_committed_secrets import find_secret_findings


class SecretScannerTests(unittest.TestCase):
    def test_detects_private_keys_and_literal_production_credentials(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            (root / "private.txt").write_text(
                "-----BEGIN OPENSSH PRIVATE KEY-----\n",
                encoding="utf-8",
            )
            (root / "application.yml").write_text(
                "api-key: real-production-value-123456\n",
                encoding="utf-8",
            )

            findings = find_secret_findings(root, [Path("private.txt"), Path("application.yml")])

            self.assertEqual({finding.path.name for finding in findings}, {"private.txt", "application.yml"})

    def test_allows_environment_references_and_test_placeholders(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            config = root / "application.yml"
            config.write_text(
                'api-key: "${ONESTROKE_MODEL_API_KEY:}"\npassword: ${DB_PASSWORD:password}\n',
                encoding="utf-8",
            )

            self.assertEqual(find_secret_findings(root, [Path("application.yml")]), [])


if __name__ == "__main__":
    unittest.main()

import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]


class DeploymentFilesTests(unittest.TestCase):
    def test_workflow_is_manual_main_only_and_uses_repository_scripts(self):
        workflow = (ROOT / ".github/workflows/deploy-production.yml").read_text(encoding="utf-8")

        self.assertIn("workflow_dispatch:", workflow)
        self.assertNotIn("push:", workflow)
        self.assertIn("github.ref != 'refs/heads/main'", workflow)
        self.assertIn("python -m unittest discover -s scripts/tests", workflow)
        self.assertIn("sudo /usr/local/sbin/deploy-onestroke", workflow)

    def test_installer_grants_only_the_fixed_deployer_command(self):
        installer = (ROOT / "scripts/install-production-deployer.sh").read_text(encoding="utf-8")

        self.assertIn("/usr/local/sbin/deploy-onestroke", installer)
        self.assertIn("/etc/sudoers.d/onestroke-deploy", installer)
        self.assertNotIn("NOPASSWD: ALL", installer)
        self.assertNotIn("NOPASSWD: /bin/systemctl", installer)


if __name__ == "__main__":
    unittest.main()

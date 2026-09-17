import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]


class DeploymentFilesTests(unittest.TestCase):
    def test_automatic_deployment_workflow_is_absent(self):
        workflow = ROOT / ".github/workflows/deploy-production.yml"

        self.assertFalse(workflow.exists())

    def test_installer_grants_only_the_fixed_deployer_command(self):
        installer = (ROOT / "scripts/install-production-deployer.sh").read_text(encoding="utf-8")

        self.assertIn("/usr/local/sbin/deploy-onestroke", installer)
        self.assertIn("/etc/sudoers.d/onestroke-deploy", installer)
        self.assertNotIn("NOPASSWD: ALL", installer)
        self.assertNotIn("NOPASSWD: /bin/systemctl", installer)


if __name__ == "__main__":
    unittest.main()

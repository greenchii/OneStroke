import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]


class DeploymentFilesTests(unittest.TestCase):
    def test_workflow_deploys_main_pushes_and_supports_manual_reruns(self):
        workflow = (ROOT / ".github/workflows/deploy-production.yml").read_text(encoding="utf-8")

        self.assertIn("workflow_dispatch:", workflow)
        self.assertIn("push:", workflow)
        self.assertIn("branches: [main]", workflow)
        self.assertIn("if: github.ref == 'refs/heads/main'", workflow)
        self.assertIn("python -m unittest discover -s scripts/tests", workflow)
        self.assertIn("python scripts/check_no_committed_secrets.py", workflow)
        self.assertIn("sudo /usr/local/sbin/deploy-onestroke", workflow)
        self.assertIn("actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1", workflow)
        self.assertIn("actions/setup-java@b6effb05e454b25005698d916606bdc6ffcbf961", workflow)
        self.assertIn("actions/setup-node@820762786026740c76f36085b0efc47a31fe5020", workflow)

    def test_installer_grants_only_the_fixed_deployer_command(self):
        installer = (ROOT / "scripts/install-production-deployer.sh").read_text(encoding="utf-8")

        self.assertIn("/usr/local/sbin/deploy-onestroke", installer)
        self.assertIn("/etc/sudoers.d/onestroke-deploy", installer)
        self.assertNotIn("NOPASSWD: ALL", installer)
        self.assertNotIn("NOPASSWD: /bin/systemctl", installer)


if __name__ == "__main__":
    unittest.main()

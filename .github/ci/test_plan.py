import contextlib
import subprocess
import tempfile
import unittest
from pathlib import Path

from plan import diff, plan


class PlanTest(unittest.TestCase):
    def test_initial_release(self):
        self.assertEqual(len(plan(None)["services"]), 9)
        self.assertTrue(plan(None)["vendor"])

    def test_one_module(self):
        self.assertEqual(plan(["order-service/src/Foo.java"]), {
            "services": ["order-service"], "config": False, "vendor": False})

    def test_shared_contracts(self):
        expected = set(plan(None)["services"]) - {"eureka-server", "api-gateway"}
        for module in ("common-web", "service-contracts"):
            self.assertEqual(set(plan([module + "/pom.xml"])["services"]), expected)

    def test_config(self):
        self.assertEqual(plan(["deploy/Caddyfile"]), {
            "services": [], "config": True, "vendor": False})
        self.assertTrue(plan(["deploy/vendor.env"])["vendor"])

    def test_docs_and_parent(self):
        self.assertEqual(plan(["README.md"])["services"], [])
        self.assertEqual(len(plan(["pom.xml"])["services"]), 9)

    def test_compare_after_skipped_and_failed_releases(self):
        # The diff must include both sides of renames and all commits after the last success.
        with tempfile.TemporaryDirectory() as repo:
            def git(*args):
                return subprocess.check_output(["git", "-C", repo, *args], text=True).strip()

            git("init", "--quiet")
            git("config", "user.email", "ci@example.invalid")
            git("config", "user.name", "CI")
            git("config", "commit.gpgsign", "false")
            for name in ("order-service", "cart-service", "catalog-service"):
                Path(repo, name).mkdir()
            Path(repo, "order-service", "A.java").touch()
            git("add", ".")
            git("commit", "-qm", "deployed")
            base = git("rev-parse", "HEAD")
            git("mv", "order-service/A.java", "cart-service/A.java")
            git("commit", "-qm", "failed deployment")
            Path(repo, "catalog-service", "B.java").touch()
            git("add", ".")
            git("commit", "-qm", "new deployment")
            with contextlib.chdir(repo):
                changes = diff(base)
            self.assertEqual(set(plan(changes)["services"]),
                             {"order-service", "cart-service", "catalog-service"})


if __name__ == "__main__":
    unittest.main()

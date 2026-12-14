import unittest

from plan import plan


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


if __name__ == "__main__":
    unittest.main()

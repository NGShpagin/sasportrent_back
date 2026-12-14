"""Plan a release against a successfully deployed revision, including Maven dependants."""
import json
import os
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path


def modules():
    names = [e.text for e in ET.parse("pom.xml").findall("./{*}modules/{*}module")]
    deps = {}
    for name in names:
        pom = ET.parse(f"{name}/pom.xml")
        deps[name] = {node.text for node in pom.findall("./{*}dependencies/{*}dependency/{*}artifactId")}
    return deps


def plan(paths):
    deps = modules()
    apps = [name for name in deps if Path(name, "Dockerfile").exists()]
    changed = set()
    full = paths is None
    config = full
    vendor = full
    for path in paths or []:
        root = path.split("/")[0]
        if root in deps:
            changed.add(root)
        elif path == "deploy/vendor.env":
            vendor = config = True
        elif path == "docker-compose.prod.yml" or root == "deploy":
            config = True
        elif path.startswith(".github/ci/") or path.startswith(".github/workflows/"):
            if path == ".github/ci/Dockerfile":
                full = True
            elif path == ".github/ci/release.sh":
                config = True
        elif root not in ("docs", "scripts") and not path.endswith(".md"):
            full = True
    while True:
        affected = changed | {name for name, edges in deps.items() if edges & changed}
        if affected == changed:
            break
        changed = affected
    return dict(services=[name for name in apps if full or name in changed],
                config=config or full, vendor=vendor)


def diff(base):
    if not base or subprocess.run(["git", "merge-base", "--is-ancestor", base, "HEAD"]).returncode:
        return None
    output = subprocess.check_output(["git", "diff", "--no-renames", "--name-only", "-z", base, "HEAD"])
    return os.fsdecode(output).split("\0")[:-1]


if __name__ == "__main__":
    base = os.environ.get("BASE", "")
    result = plan(diff(base))
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        print("base=" + base, file=out)
        for key, value in result.items():
            print(f"{key}={json.dumps(value, separators=(',', ':'))}", file=out)
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as summary:
        print("### Backend release", file=summary)
        print("Base:", base or "full build", file=summary)
        print("\nImages:", ", ".join(result["services"]) or "none", file=summary)
        print("\nReconcile stack:", result["config"], "· Mirror vendor images:", result["vendor"], file=summary)

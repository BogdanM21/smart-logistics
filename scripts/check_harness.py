#!/usr/bin/env python3
"""Small, dependency-free preparation checks; not a complete secret scanner."""
import hashlib
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
REQUIRED = (
    "AGENTS.md",
    "ACCEPTANCE_CRITERIA.md",
    "SMART_LOGISTICS_SYSTEM_DESIGN_v1.1.md",
)


def check(root=ROOT):
    errors = []
    for name in REQUIRED:
        if not (root / name).is_file() or not (root / name).stat().st_size:
            errors.append(f"Missing/empty artifact: {name}")
    baseline = root / "docs/BASELINE_SHA256.json"
    if not baseline.is_file():
        errors.append("Missing baseline manifest")
    else:
        for name, expected in json.loads(baseline.read_text())["immutable"].items():
            path = root / name
            if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != expected:
                errors.append(f"Immutable input changed: {name}")

    app = (root / "src/main/resources/application.yaml").read_text()
    for pattern, label in (
        (r"open-in-view:\s*false", "OSIV must stay disabled"),
        (r"ddl-auto:\s*validate", "Hibernate must validate the schema"),
        (r"flyway:\s*\n\s+enabled:\s*true", "Flyway must stay enabled"),
    ):
        if not re.search(pattern, app):
            errors.append(label)
    # Scan code/config only. Never print the matched secret or whole line.
    paths = list((root / "src").rglob("*"))
    paths += [root / "pom.xml", root / "compose.yaml"]
    paths += list((root / ".github").rglob("*.yml"))
    signatures = (
        r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----",
        r"\bAKIA[0-9A-Z]{16}\b",
        r"\bgh[pousr]_[A-Za-z0-9]{30,}\b",
        r"(?im)^\s*(?:password|spring\.datasource\.password)\s*[:=]\s*[\"']?(?!\$\{)([A-Za-z0-9][^\s\"']{3,})",
    )
    for path in paths:
        if path.is_file() and path.suffix in {".java", ".yaml", ".yml", ".xml", ".properties", ".sql"}:
            data = path.read_text(encoding="utf-8")
            if any(re.search(pattern, data) for pattern in signatures):
                errors.append(f"Possible secret; inspect privately: {path.relative_to(root)}")
    return errors


if __name__ == "__main__":
    problems = check()
    for problem in problems:
        print("FAIL:", problem)
    if not problems:
        print("PASS: required artifacts, immutable inputs, schema config, basic code/config secret patterns")
        print("LIMIT: static checks do not establish Java compilation, DB integrity or clean Git history")
    sys.exit(bool(problems))

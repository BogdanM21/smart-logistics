#!/usr/bin/env python3
"""Run an explicit fast/full gate; retain results without credentials."""
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

sys.dont_write_bytecode = True
from check_harness import ROOT, check
from check_structure import check as check_structure
from check_remediation import check as check_remediation

mode = sys.argv[1] if len(sys.argv) == 2 else ""
if mode not in {"fast", "full"}:
    sys.exit("Usage: python3 scripts/quality_gate.py fast|full")
result = {"mode": mode, "started_at_utc": datetime.now(timezone.utc).isoformat(),
          "status": "BLOCKED", "tests": None, "checks": []}
out = ROOT / "target/harness"
out.mkdir(parents=True, exist_ok=True)


def finish(code, status, reason):
    result.update(status=status, reason=reason, exit_code=code,
                  ended_at_utc=datetime.now(timezone.utc).isoformat())
    (out / f"{mode}.json").write_text(json.dumps(result, indent=2) + "\n")
    print(f"{status}: {reason}", flush=True)
    raise SystemExit(code)


problems = check()
if problems:
    for problem in problems:
        print(problem)
    finish(1, "FAIL", "Static harness checks failed")
result["checks"].append("static harness checks passed")
structure_errors, source_count, table_count, _ = check_structure()
if structure_errors:
    for problem in structure_errors:
        print(problem)
    finish(1, "FAIL", "Source/schema structure checks failed")
result["checks"].append(f"source structure passed: {source_count} Java sources, {table_count} tables (not compilation)")

remediation_errors = check_remediation()
if remediation_errors:
    for problem in remediation_errors: print(problem)
    finish(1,"FAIL","Remediation preservation/scenario checks failed")
result["checks"].append("C01-C07/R01 source guardrails passed")
guardrail_tests = subprocess.run([sys.executable,str(ROOT/"scripts/test_remediation_checks.py")],cwd=ROOT)
if guardrail_tests.returncode:
    finish(1,"FAIL","Python remediation guardrail regressions failed")
result["checks"].append("6 Python remediation guardrail regression tests passed")
java_home = os.environ.get("JAVA_HOME")
tools = {}
for name in ("java", "javac"):
    suffix = ".exe" if os.name == "nt" else ""
    executable = str(Path(java_home) / "bin" / (name + suffix)) if java_home else shutil.which(name)
    if not executable or not Path(executable).is_file():
        finish(2, "BLOCKED", f"JDK 21 required: {name} not found")
    version = subprocess.run([executable, "-version"], capture_output=True, text=True)
    pattern = r'\bversion\s+"21(?:[.\-+]|\")' if name == "java" else r'^javac\s+21(?:[.\-+\s]|$)'
    if version.returncode or not re.search(pattern, version.stdout + version.stderr, re.MULTILINE):
        finish(2, "BLOCKED", f"JDK 21 required: {name} has a different/unknown version")
    tools[name] = executable
result["checks"].append("java and javac report version 21")

env = os.environ.copy()
env["JAVA_HOME"] = str(Path(tools["java"]).resolve().parents[1])
env["PATH"] = str(Path(env["JAVA_HOME"]) / "bin") + os.pathsep + env.get("PATH", "")
args = ["-B", "-ntp", "clean", "verify"]
if mode == "fast":
    args.insert(2, "-Dtest=*Test,!*IntegrationTest,!ApiRegressionTest,!SmartLogisticsApplicationTests")
else:
    url = env.get("SPRING_DATASOURCE_URL", "jdbc:mysql://localhost:3306/smart_logistics_test")
    # Existing ApiRegressionTest also asserts this exact database name.
    if not re.fullmatch(r"jdbc:mysql://[^/\s]+/smart_logistics_test(?:\?[^\s]*)?", url):
        finish(2, "BLOCKED", "Full gate only allows database smart_logistics_test")
    if env.get("SPRING_DATASOURCE_USERNAME", "smart_logistics_test_user") != "smart_logistics_test_user":
        finish(2,"BLOCKED","Full gate requires the dedicated smart_logistics_test_user")
    if not (env.get("TEST_DB_PASSWORD") or env.get("SPRING_DATASOURCE_PASSWORD")):
        finish(2,"BLOCKED","Set TEST_DB_PASSWORD or the dedicated user's SPRING_DATASOURCE_PASSWORD privately")
    env["SPRING_DATASOURCE_URL"] = url
    env["SPRING_PROFILES_ACTIVE"] = "test"
    args.insert(2, "-Dspring.profiles.active=test")

if os.name == "nt":
    command = ["cmd", "/c", str(ROOT / "mvnw.cmd"), *args]
else:
    command = ["bash", str(ROOT / "mvnw"), *args]
result["command"] = ["mvnw", *args]
print("Running:", " ".join(result["command"]), flush=True)
run = subprocess.run(command, cwd=ROOT, env=env)
# Maven clean removes target; recreate the evidence destination afterwards.
out.mkdir(parents=True, exist_ok=True)
counts = dict(tests=0, failures=0, errors=0, skipped=0)
started_epoch = datetime.fromisoformat(result["started_at_utc"]).timestamp()
reports = [p for p in (ROOT / "target/surefire-reports").glob("TEST-*.xml") if p.stat().st_mtime >= started_epoch]
for path in reports:
    suite = ET.parse(path).getroot()
    for key in counts:
        counts[key] += int(suite.get(key, "0"))
result["tests"] = counts if reports else None
if run.returncode:
    finish(run.returncode, "FAIL", "Maven verify did not complete successfully; inspect its output")
minimum_tests = 38 if mode == "fast" else 90
executed = {case.get("classname",suite.get("name",""))+"#"+case.get("name","")
            for path in reports for suite in [ET.parse(path).getroot()] for case in suite.iter("testcase") if case.find("skipped") is None}
matrix = json.loads((ROOT/"docs/AC_TEST_MATRIX.json").read_text())["required"]
required = set(case for group in matrix.values() for case in group)
if mode == "fast":
    required = {case for case in required if not case.split("#")[0].endswith(("IntegrationTest","ApiRegressionTest","SmartLogisticsApplicationTests"))}
missing = sorted(required-executed)
result["missingCriticalScenarios"] = missing
result["executedScenarios"] = sorted(executed)
if missing:
    finish(1,"FAIL","Required named remediation scenarios were not executed")
if not reports or counts["tests"] < minimum_tests or any(counts[key] for key in ("failures", "errors", "skipped")):
    finish(1, "FAIL", "Expected executed, unskipped tests with zero failures/errors")
finish(0, "PASS", "Fast checks passed (no DB evidence)" if mode == "fast" else "Full verify passed")

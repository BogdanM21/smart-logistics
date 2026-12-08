#!/usr/bin/env python3
"""Negative fixtures for the Python guardrails, never business-test substitutes."""
import contextlib,json,shutil,tempfile,unittest
from pathlib import Path
from check_remediation import ROOT,check

@contextlib.contextmanager
def fixture():
    with tempfile.TemporaryDirectory(prefix='smart-logistics-remediation-') as directory:
        root=Path(directory)/'project'
        shutil.copytree(ROOT,root,ignore=shutil.ignore_patterns('target','verification','__pycache__','.git'))
        yield root

class GuardrailTests(unittest.TestCase):
    def test_clean_project(self):
        self.assertEqual([],check())
    def test_applied_v7_cannot_be_rewritten(self):
        with fixture() as root:
            p=root/'src/main/resources/db/migration/V7__create_transport_plan.sql';p.write_text(p.read_text()+'\n-- forbidden change\n')
            self.assertTrue(any('Protected migration' in x for x in check(root)))
    def test_original_scenario_cannot_disappear(self):
        with fixture() as root:
            p=root/'src/test/java/com/smartlogistics/planning/ConcurrencyIntegrationTest.java'
            p.write_text(p.read_text().replace('void twoConfirmsHaveExactlyOneCommittedWinner','void removedScenario'))
            self.assertTrue(any('Original test method removed' in x for x in check(root)))
    def test_loopback_cannot_be_replaced_with_wildcard(self):
        with fixture() as root:
            p=root/'src/main/resources/application.yaml';p.write_text(p.read_text().replace('address: 127.0.0.1','address: 0.0.0.0'))
            self.assertTrue(any('loopback' in x for x in check(root)))
    def test_early_test_guard_registration_is_required(self):
        with fixture() as root:
            (root/'src/test/resources/META-INF/spring.factories').unlink()
            self.assertTrue(any('not registered' in x for x in check(root)))
    def test_named_coverage_requires_an_existing_test(self):
        with fixture() as root:
            p=root/'docs/AC_TEST_MATRIX.json';data=json.loads(p.read_text());data['required']['C07'].append('Absent#scenario');p.write_text(json.dumps(data))
            self.assertTrue(any('Missing required scenario source' in x for x in check(root)))

if __name__=='__main__':unittest.main()

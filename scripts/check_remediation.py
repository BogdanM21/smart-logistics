#!/usr/bin/env python3
"""Preservation and executable-evidence guardrails for C01-C07/R01; not a runtime verifier."""
from pathlib import Path
import hashlib,json,re,sys
ROOT=Path(__file__).resolve().parents[1]

def check(root=ROOT):
    errors=[]
    baseline=json.loads((root/'docs/REMEDIATION_BASELINE.json').read_text())
    for name,digest in {**baseline['immutable'],**baseline['mapping_sources']}.items():
        path=root/name
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest()!=digest:errors.append('Protected migration/spec/entity/engine changed: '+name)
    for name,methods in baseline['original_test_methods'].items():
        if not (root/name).is_file():errors.append('Original test source removed: '+name);continue
        source=(root/name).read_text()
        for method in methods:
            if not re.search(r'@Test\s+(?:public\s+)?void\s+'+method+r'\(',source):errors.append('Original test method removed: '+method)
        if re.search(r'@(?:Disabled|Ignore)\b',source):errors.append('Disabled original test: '+name)
    config=(root/'src/main/resources/application.yaml').read_text()
    if not re.search(r'(?m)^  address: 127\.0\.0\.1$',config):errors.append('Default HTTP loopback binding missing')
    if 'accept-float-as-int: false' not in config:errors.append('Strict integral JSON policy missing')
    for resource,processor in [('src/main/resources/META-INF/spring.factories','LocalOnlyEnvironmentPostProcessor'),('src/test/resources/META-INF/spring.factories','TestDatabaseSafetyPostProcessor')]:
        if not (root/resource).is_file() or processor not in (root/resource).read_text():errors.append('Early safety processor not registered: '+processor)
    support=(root/'src/test/java/com/smartlogistics/planning/IntegrationSupport.java').read_text()
    if 'TestDates.next' not in support or 'AtomicInteger DATE' in support:errors.append('Persistent test-date allocation missing')
    for path in (root/'src/main/java').rglob('*Controller.java'):
        source=path.read_text()
        for match in re.finditer(r'@PathVariable(?:\([^)]*\))?\s+(?:@Positive\s+)?Long\s+\w+',source):
            if '@Positive' not in match.group():errors.append('Unvalidated path ID: '+path.name)
    concurrency=(root/'src/test/java/com/smartlogistics/planning/ConcurrencyIntegrationTest.java').read_text()
    if 'secondStarted' in concurrency or 'attempted.countDown' in concurrency:errors.append('Weak concurrency start signal restored')
    probe=(root/'src/test/java/com/smartlogistics/testsupport/LockRace.java').read_text()
    if 'performance_schema.data_lock_waits' not in probe or 'secondInLockQuery' not in probe:errors.append('Actual DB wait evidence missing')
    present=set()
    for path in (root/'src/test/java').rglob('*.java'):
        s=path.read_text();package=re.search(r'package\s+([\w.]+);',s);cls=(package.group(1)+'.' if package else '')+path.stem
        present.update(cls+'#'+method for method in re.findall(r'@Test\s+(?:public\s+)?void\s+(\w+)\(',s))
    matrix=json.loads((root/'docs/AC_TEST_MATRIX.json').read_text())['required']
    for finding in ('C01','C02','C03','C04','C05','C06','C07','R01'):
        if not matrix.get(finding):errors.append('Missing named scenarios: '+finding)
        for case in matrix.get(finding,[]):
            if case not in present:errors.append('Missing required scenario source: '+case)
    return errors

if __name__=='__main__':
    errors=check()
    for error in errors:print('FAIL:',error)
    if not errors:print('PASS: C01-C07/R01 guardrails, named scenario sources, original tests and all applied migrations/entities/engine')
    print('LIMIT: closure still requires the named Java/MySQL scenarios and repeat-run evidence')
    sys.exit(bool(errors))

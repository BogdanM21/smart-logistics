#!/usr/bin/env python3
"""Two independent full JVM runs plus a class rerun; preserves sanitized summaries outside Maven clean."""
from pathlib import Path
from datetime import datetime,timezone
import json,subprocess,sys,os,time
import xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
output=ROOT/'verification';output.mkdir(exist_ok=True)
receipt=output/('repeat-'+datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%SZ')+'.json')
result={'status':'INCOMPLETE','runs':[],'note':'Synthetic tests commit data only to the dedicated test schema; no cleanup of user data'}
def save():receipt.write_text(json.dumps(result,indent=2)+'\n')
for run in (1,2):
    gate_started=time.time()
    outcome=subprocess.run([sys.executable,str(ROOT/'scripts/quality_gate.py'),'full'],cwd=ROOT)
    path=ROOT/'target/harness/full.json'
    summary=json.loads(path.read_text()) if path.exists() and path.stat().st_mtime>=gate_started else {'status':'FAIL','reason':'No fresh gate receipt'}
    result['runs'].append(summary);save()
    if outcome.returncode:
        result['status']='FAIL';save();sys.exit(outcome.returncode)
command=['cmd','/c',str(ROOT/'mvnw.cmd')] if os.name=='nt' else ['bash',str(ROOT/'mvnw')]
started=time.time()
completed=subprocess.run(command+['-B','-ntp','-Dspring.profiles.active=test','-Dtest=LogisticsIntegrationTest','test'],cwd=ROOT)
path=ROOT/'target/surefire-reports/TEST-com.smartlogistics.planning.LogisticsIntegrationTest.xml'
valid=completed.returncode==0 and path.exists() and path.stat().st_mtime>=started
if valid:
    suite=ET.parse(path).getroot();counts={key:int(suite.get(key,'0')) for key in ('tests','errors','failures','skipped')}
    valid=counts['tests']>=7 and not any(counts[key] for key in ('errors','failures','skipped'))
else:counts=None
result['classRerun']={'class':'LogisticsIntegrationTest','exit_code':completed.returncode,'counts':counts}
result['status']='PASS' if valid else 'FAIL';save()
print(result['status']+': two full JVM runs and isolated class repeat; receipt '+str(receipt))
sys.exit(0 if valid else 1)

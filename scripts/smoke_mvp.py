#!/usr/bin/env python3
"""Exercise the real running API with synthetic data. Does not simulate responses."""
import argparse
from decimal import Decimal
import json
import urllib.request
import urllib.error
import uuid

parser=argparse.ArgumentParser()
parser.add_argument('--base-url',default='http://127.0.0.1:8080')
parser.add_argument('--date',required=True,help='Unused ISO planning date YYYY-MM-DD; leaves synthetic records in the database')
args=parser.parse_args()
from datetime import date
date.fromisoformat(args.date)
base=args.base_url.rstrip('/')+'/api/v1'
prefix=uuid.uuid4().hex[:8]
def call(method,path,body=None):
    payload=None if body is None else json.dumps(body).encode()
    request=urllib.request.Request(base+path,data=payload,method=method,headers={'Content-Type':'application/json'})
    try:
        with urllib.request.urlopen(request,timeout=30) as response:return json.load(response)
    except urllib.error.HTTPError as error:
        raise RuntimeError(f'{method} {path}: HTTP {error.code}; inspect server logs privately') from None

locations=call('GET','/locations')
depot=next(item['id'] for item in locations if item['code']=='DEPOT')
node={'D':depot}
for code in ('A','B','C'):
    node[code]=call('POST','/locations',{'code':prefix+code,'name':'Synthetic '+code})['id']
network=call('POST','/networks',{'depotLocationId':depot})['id']
edges=[]
for a,b,km in [('D','A',10),('A','B',4),('D','B',20),('D','C',8),('B','C',6)]:
    for source,target in [(a,b),(b,a)]:
        edges.append({'fromLocationId':node[source],'toLocationId':node[target],'distanceM':km*1000,'durationS':km*120})
call('PUT',f'/networks/{network}/graph',{'locationIds':list(node.values()),'edges':edges})
call('POST',f'/networks/{network}/publish')
day=call('POST','/planning-days',{'serviceDate':args.date,'networkVersionId':network})['id']
for i,capacity,fixed in [(1,1000000,1000),(2,600000,1200)]:
    vehicle=call('POST','/vehicles',{'registration':prefix+'V'+str(i),'capacityG':capacity,'fixedCost':fixed,'costPerKm':10})['id']
    revision=call('GET',f'/planning-days/{day}')['inputRevision']
    call('PUT',f'/planning-days/{day}/vehicles/{vehicle}',{'capacityG':capacity,'fixedCost':fixed,'costPerKm':10,'maxRouteDurationS':28800,'expectedInputRevision':revision})
for code,weight,priority in [('A',600000,'HIGH'),('B',400000,'NORMAL'),('C',500000,'LOW')]:
    call('POST','/shipments',{'reference':prefix+code,'dayId':day,'destinationLocationId':node[code],'weightG':weight,'priority':priority})
draft=call('POST',f'/planning-days/{day}/plans')
assert draft['distanceM']==44000 and Decimal(str(draft['totalCost']))==Decimal('2640.00'), 'Reference oracle mismatch'
plan=call('POST',f'/plans/{draft["id"]}/confirm',{'acceptPartial':False})
for route in plan['routes']:
    call('POST',f'/routes/{route["id"]}/start')
    for stop in route['stops']:call('POST',f'/routes/{route["id"]}/stops/{stop["id"]}/deliver')
    call('POST',f'/routes/{route["id"]}/complete',{'returnToDepotConfirmed':True})
final=call('GET',f'/plans/{plan["id"]}')
assert final['status']=='COMPLETED' and call('GET',f'/planning-days/{day}')['state']=='CLOSED'
print(json.dumps({'planId':final['id'],'status':final['status'],'distanceM':final['distanceM'],'totalCost':final['totalCost'],'currency':'RSD'}))

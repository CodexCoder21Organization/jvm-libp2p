import pathlib, sys, json, xml.etree.ElementTree as ET
folder = pathlib.Path(sys.argv[1])
cases = []
for path in sorted(folder.glob('test/TEST-*.xml')):
    root = ET.parse(path).getroot()
    for case in root.findall('testcase'):
        failures = case.findall('failure') + case.findall('error')
        cases.append({'class':case.get('classname'),'name':case.get('name'),'time':case.get('time'), 'status':'FAIL' if failures else ('SKIP' if case.find('skipped') is not None else 'PASS'), 'failures':[dict(f.attrib, text=f.text) for f in failures], 'retry_records':len(case.findall('rerunFailure'))+len(case.findall('flakyFailure'))})
(folder/'census.json').write_text(json.dumps(cases,indent=2))
for c in cases:
    print(c['status'], c['class'], c['name'], 'time='+c['time'], 'retries='+str(c['retry_records']))
    for f in c['failures']: print(f['type'], '\n'.join(f.get('text','').splitlines()[:8]))
print('TOTAL',len(cases),'PASS',sum(c['status']=='PASS' for c in cases),'FAIL',sum(c['status']=='FAIL' for c in cases),'SKIP',sum(c['status']=='SKIP' for c in cases))

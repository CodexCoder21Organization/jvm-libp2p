from pathlib import Path
import xml.etree.ElementTree as ET
for phase in sorted(Path('evidence').iterdir()):
 files=list((phase/'xml').glob('TEST-*.xml'))
 if not files: continue
 lines=[]
 for f in files:
  root=ET.parse(f).getroot()
  for t in root.findall('testcase'):
   outcome='FAIL' if t.find('failure') is not None else ('ERROR' if t.find('error') is not None else ('SKIP' if t.find('skipped') is not None else 'PASS'))
   lines.append(f"{outcome} {t.attrib['classname']}.{t.attrib['name']} {t.attrib['time']}s")
   for failure in list(t):
    if failure.tag in ['error','failure']: lines.append(failure.text or failure.attrib.get('message',''))
  for tag in ['rerunFailure','flakyFailure','rerunError','flakyError']:
   assert not root.findall('.//'+tag),tag
 (phase/'first-attempt.txt').write_text('\n'.join(lines)+'\n')
 print(phase.name, '\n'.join(x for x in lines if x.startswith(('PASS','FAIL','ERROR','SKIP'))))

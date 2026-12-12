from pathlib import Path
import subprocess, time, json, zipfile,hashlib
from datetime import datetime,timezone
base=Path('/tmp/c114-evidence/final')
cp=(base/'test-classpath.txt').read_text()
old=next(x for x in cp.split(':') if '/tech.pegasys/noise-java/' in x and x.endswith('.jar'))
fork='/tmp/c114-noise-fork.jar'
for f in [old,fork]:
 with zipfile.ZipFile(f) as z:
  print(f, hashlib.sha256(z.read('com/southernstorm/noise/protocol/ChaChaPolyCipherState.class')).hexdigest(),flush=True)
# Each process has five 64 MiB warmups and five measured 64 MiB transfers.
# Conditions are reversed in the second block to expose order and ambient-load effects.
orders=[('original','noise'),('fork','noise'),('plain','plain'),('plain','plain'),('fork','noise'),('original','noise')]
results=[]
for index,(label,mode) in enumerate(orders):
 classpath=cp if label!='fork' else cp.replace(old,fork)
 path=base/f'host-{index}-{label}.csv'
 with path.open('w') as out:
  start=time.monotonic()
  started_utc=datetime.now(timezone.utc).isoformat()
  try:
   r=subprocess.run(['java','-cp',classpath,'TransportMeasurement',mode],stdout=out,stderr=subprocess.STDOUT,timeout=240)
   code=r.returncode
  except subprocess.TimeoutExpired: code=124
  results.append({'index':index,'label':label,'code':code,'elapsed':time.monotonic()-start,'started_utc':started_utc,'finished_utc':datetime.now(timezone.utc).isoformat()})
 (base/'host-status.json').write_text(json.dumps(results,indent=2))
 print(results[-1],flush=True)
 if code!=0:
  print(path.read_text()[-10000:],flush=True)
  raise SystemExit(code)

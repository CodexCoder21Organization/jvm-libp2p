from pathlib import Path
import subprocess,json,time
base=Path('/tmp/c114-evidence/bulk');cp=(base/'test-classpath.txt').read_text()
old=next(p for p in cp.split(':') if '/tech.pegasys/noise-java/' in p and p.endswith('.jar'))
rows=[]
for label,mode in [('original','noise'),('fork','noise'),('plain','plain')]:
 active=cp.replace(old,'/tmp/c114-noise-fork.jar') if label=='fork' else cp
 with (base/f'profile-{label}.csv').open('w') as out:
  begin=time.monotonic()
  result=subprocess.run(['java','-XX:FlightRecorderOptions=stackdepth=128','-cp',active,'TransportMeasurement',mode,str(base/f'host-{label}.jfr')],stdout=out,stderr=subprocess.STDOUT,timeout=180)
 rows.append({'label':label,'code':result.returncode,'seconds':time.monotonic()-begin})
 (base/'profile-status.json').write_text(json.dumps(rows,indent=2))
 if result.returncode: raise SystemExit(result.returncode)

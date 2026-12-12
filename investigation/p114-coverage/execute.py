from pathlib import Path
import subprocess, sys, time, json
root=Path.cwd(); val=root/'validation'
mode=sys.argv[1]; count=int(sys.argv[2]) if len(sys.argv)>2 else 1
parts=[]
if mode in ['stackless','silent']: parts+=[str(val/(mode+'-asm'))]
parts += [str(val/'diagnostic-classes'),str(val/'reset-classes'),(val/'classpath.txt').read_text().strip()]
for attempt in range(1,count+1):
 cmd=['java','-Xmx128m','-cp',':'.join(parts),'org.junit.platform.console.ConsoleLauncher','execute','--disable-banner','--details=summary','--fail-if-no-tests','--reports-dir='+str(val/(mode+'-run-results')/str(attempt)),'--select-class','io.libp2p.mux.yamux.YamuxResetDiagnosticsTcpTest']
 start=time.monotonic()
 with (val/(mode+'-run-'+str(attempt)+'.log')).open('w') as f: r=subprocess.run(cmd,stdout=f,stderr=subprocess.STDOUT,timeout=180)
 print(json.dumps({'mode':mode,'attempt':attempt,'exit_code':r.returncode,'seconds':round(time.monotonic()-start,2)}),flush=True)
 if mode not in ['stackless','silent'] and r.returncode: raise SystemExit(r.returncode)

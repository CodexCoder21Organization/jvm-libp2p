from pathlib import Path
import json,resource,subprocess,sys,time
before=resource.getrusage(resource.RUSAGE_CHILDREN)
start=time.monotonic()
result=subprocess.run([sys.executable,sys.argv[1]],timeout=300)
after=resource.getrusage(resource.RUSAGE_CHILDREN)
summary={'exitCode':result.returncode,'userCpuSeconds':after.ru_utime-before.ru_utime,'systemCpuSeconds':after.ru_stime-before.ru_stime,'elapsedSeconds':time.monotonic()-start}
summary['cpuSeconds']=summary['userCpuSeconds']+summary['systemCpuSeconds']
Path(sys.argv[2]).write_text(json.dumps(summary,indent=2)+'\n')
print(json.dumps(summary))
sys.exit(result.returncode)

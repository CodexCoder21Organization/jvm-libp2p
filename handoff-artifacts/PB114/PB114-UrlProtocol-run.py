import subprocess,os,signal,time,json,datetime,sys
from pathlib import Path
repo=Path('/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/PB114/workspace/UrlProtocol')
out=Path('/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/out')
mode=sys.argv[1]
if mode=='targeted':
 command=['scripts/test.bash','--test','testGossipSubstreamsClosedAfterHandling','--test','testCompletedOneShotReplyClosesWithoutWaitingForHalfClose','--test','testProductionHostsCompleteRpcRoundTripUnderYamux','--test','testProductionConfiguredHostsNegotiateFlowControlledMuxer','--log',str(out/'PB114-UrlProtocol-targeted.xml')]
 seconds=900
elif mode=='full':
 command=['flock','/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/fullsuite.lock','scripts/test.bash','--test','.','--log',str(out/'PB114-UrlProtocol-full.xml')]
 seconds=2400
else:raise SystemExit('unknown mode')
absolute=datetime.datetime(2026,12,12,17,3,tzinfo=datetime.timezone.utc).timestamp()
seconds=max(1,min(seconds,absolute-time.time()))
start=time.time()
with (out/('PB114-UrlProtocol-'+mode+'.console.log')).open('w') as log:
 p=subprocess.Popen(command,cwd=repo,stdout=log,stderr=subprocess.STDOUT,start_new_session=True)
 (out/('PB114-UrlProtocol-'+mode+'.pid')).write_text(str(p.pid)+'\n')
 print(json.dumps({'mode':mode,'pid':p.pid,'command':command,'hard_limit_seconds':seconds}),flush=True)
 stopped=False
 try:rc=p.wait(timeout=seconds)
 except subprocess.TimeoutExpired:
  stopped=True
  os.killpg(p.pid,signal.SIGTERM)
  try:rc=p.wait(timeout=5)
  except subprocess.TimeoutExpired:
   os.killpg(p.pid,signal.SIGKILL);rc=p.wait(timeout=5)
 try:
  os.killpg(p.pid,signal.SIGTERM)
  time.sleep(0.5)
  try:os.killpg(p.pid,signal.SIGKILL)
  except ProcessLookupError:pass
 except ProcessLookupError:pass
 result={'mode':mode,'pid':p.pid,'exit_code':rc,'stopped_at_deadline':stopped,'elapsed_seconds':round(time.time()-start,2),'head':subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip(),'command':command}
 (out/('PB114-UrlProtocol-'+mode+'.result.json')).write_text(json.dumps(result,indent=2)+'\n')
 print(json.dumps(result),flush=True)

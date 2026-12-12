from pathlib import Path
import subprocess,datetime,signal,os,json,time
out=Path(__file__).resolve().parent;lane=out.parent/'PB114b';lock=out.parent/'fullsuite.lock';cache=out/'PB114b-test-cache'
items=[('UrlProtocol','UrlProtocol-fresh','2026-12-12T18:12:00+00:00'),('UrlResolver','UrlResolver','2026-12-12T18:28:00+00:00')]
results=[]
for name,folder,cut in items:
 deadline=min(datetime.datetime.fromisoformat(cut).timestamp(),time.time()+2400)
 if deadline<=time.time():
  results.append({'repository':name,'started':False,'reason':'Overall task execution budget reached'});continue
 repo=lane/'workspace'/folder;head=subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip();start=datetime.datetime.now(datetime.timezone.utc).isoformat();xml=out/f'PB114b-{name}-full.xml';log=out/f'PB114b-{name}-full.log'
 command=['flock',str(lock),'scripts/test.bash','--test','.','--log',str(xml),'--shared-cache-root',str(cache)]
 print('START',name,head,start,'hard phase deadline',cut,flush=True)
 with log.open('w') as f:
  child=subprocess.Popen(command,cwd=repo,stdout=f,stderr=subprocess.STDOUT,start_new_session=True)
  (out/f'PB114b-{name}-full-process.json').write_text(json.dumps({'pid':child.pid,'process_group':child.pid,'head':head,'start':start,'deadline':cut,'command':command},indent=2)+'\n')
  stopped=False
  try:code=child.wait(timeout=max(1,deadline-time.time()))
  except subprocess.TimeoutExpired:
   stopped=True
   try:os.killpg(child.pid,signal.SIGTERM)
   except ProcessLookupError:pass
   try:code=child.wait(timeout=10)
   except subprocess.TimeoutExpired:
    try:os.killpg(child.pid,signal.SIGKILL)
    except ProcessLookupError:pass
    code=child.wait(timeout=5)
 result={'repository':name,'started':True,'head':head,'start':start,'end':datetime.datetime.now(datetime.timezone.utc).isoformat(),'exit_code':code,'stopped_for_overall_task_budget':stopped,'xml_exists':xml.exists()};results.append(result)
 (out/'PB114b-full-suite-results.json').write_text(json.dumps(results,indent=2)+'\n');print('END',json.dumps(result),flush=True)
print('All bounded full-suite attempts terminal',flush=True)

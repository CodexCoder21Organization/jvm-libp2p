import subprocess,json,urllib.request,urllib.error,pathlib,concurrent.futures,time
out=pathlib.Path(__file__).parent
repos=json.loads((out/'PB114-all-repos.json').read_text())
token=subprocess.check_output(['gh','auth','token'],text=True).strip()
results=[]
start=time.monotonic()
def scan(repo):
 files=['build.kts']
 if repo['language'] not in ['Kotlin','Shell',None]: files+=['build.gradle','build.gradle.kts','pom.xml']
 if repo['language']=='Kotlin' and any(w in repo['name'].lower() for w in ['libp','netty','gui','android']): files+=['build.gradle.kts','build.gradle']
 rows=[]
 for f in files:
  if time.monotonic()-start>300: return rows+[{'repo':repo['name'],'file':f,'error':'scan deadline'}]
  u=f"https://raw.githubusercontent.com/{repo['full_name']}/{repo['default_branch']}/{f}"
  req=urllib.request.Request(u,headers={'Authorization':f'Bearer {token}'})
  try:
   with urllib.request.urlopen(req,timeout=20) as r: data=r.read().decode()
  except urllib.error.HTTPError as e:
   if e.code!=404: rows.append({'repo':repo['name'],'file':f,'error':str(e.code)})
   continue
  except Exception as e: rows.append({'repo':repo['name'],'file':f,'error':str(e)});continue
  if 'jvm-libp2p' in data or 'foundation.url:' in data:
   dest=out/'PB114-scan'/repo['name']/f;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_text(data)
   lines=[{'line':i,'text':s.strip()} for i,s in enumerate(data.splitlines(),1) if 'jvm-libp2p' in s and not s.lstrip().startswith('//')]
   rows.append({'repo':repo['name'],'file':f,'libp2p_lines':lines,'has_url_dependency':'foundation.url:' in data,'url':u})
 return rows
with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
 for i,rows in enumerate(pool.map(scan,repos),1):
  results+=rows
  if i%100==0: print('Scanned',i,flush=True)
(out/'PB114-pin-scan.json').write_text(json.dumps(results,indent=2))
for r in results:
 if r.get('libp2p_lines'): print(json.dumps(r))
print('Scan complete',len(repos),'repos; errors',sum('error' in r for r in results),flush=True)

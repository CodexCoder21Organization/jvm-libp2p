import os,json,urllib.request,urllib.parse,urllib.error,pathlib,concurrent.futures
out=pathlib.Path(__file__).parent
repos=json.loads((out/'PB114-all-repos.json').read_text());byname={r['name']:r for r in repos}
results=json.loads((out/'PB114-pin-scan.json').read_text())
token=os.environ.get('GH_TOKEN') or os.environ.get('GITHUB_TOKEN')
headers={'Authorization':'Bearer '+token,'Accept':'application/vnd.github+json'}
jobs={(r['repo'],r['file']) for r in results if 'error'in r}
for page in [1,2]:
 q='org:CodexCoder21Organization "community.kotlin.libp2p" filename:build.kts'
 req=urllib.request.Request('https://api.github.com/search/code?'+urllib.parse.urlencode({'q':q,'per_page':100,'page':page}),headers=headers)
 try:
  with urllib.request.urlopen(req,timeout=30) as r:x=json.load(r)
  for i in x['items']:jobs.add((i['repository']['name'],i['path']))
 except Exception as e:print('Index search error:',str(e),flush=True)
def get(job):
 name,f=job;repo=byname[name];u=f"https://raw.githubusercontent.com/{repo['full_name']}/{repo['default_branch']}/{f}"
 try:
  with urllib.request.urlopen(urllib.request.Request(u,headers=headers),timeout=20) as r:data=r.read().decode()
 except urllib.error.HTTPError as e:return {'repo':name,'file':f,**({} if e.code==404 else {'error':str(e.code)})}
 except Exception as e:return {'repo':name,'file':f,'error':str(e)}
 dest=out/'PB114-scan'/name/f;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_text(data)
 lines=[{'line':i,'text':s.strip()} for i,s in enumerate(data.splitlines(),1) if 'jvm-libp2p' in s and not s.lstrip().startswith('//')]
 return {'repo':name,'file':f,'libp2p_lines':lines,'has_url_dependency':'foundation.url:' in data,'url':u}
new=[]
with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
 for r in pool.map(get,sorted(jobs)):new.append(r)
replace={(r['repo'],r['file']) for r in new};results=[r for r in results if (r['repo'],r['file'])not in replace]+new
(out/'PB114-pin-scan.json').write_text(json.dumps(results,indent=2))
direct=[];transitive=[]
for r in results:
 if any(('MavenPrebuilt' in s['text']or'implementation('in s['text'])and ('"community.kotlin.libp2p:jvm-libp2p:'in s['text']or'"io.libp2p:jvm-libp2p:'in s['text'])for s in r.get('libp2p_lines',[])):direct.append(r)
 elif r.get('has_url_dependency'):transitive.append(r)
direct_names={r['repo']for r in direct}
transitive=[r for r in transitive if r['repo']not in direct_names]
with (out/'PB114-consumer-inventory.md').open('w')as f:
 f.write('# PB114 consumer inventory\n\nFresh default-branch root build files across773 repositories, supplemented with indexed nested build files. Does not establish absence of test-only pins in arbitrary nested files.\n\n## Direct pins\n\n')
 for r in sorted(direct,key=lambda x:(x['repo'],x['file'])):
  repo=byname[r['repo']];url=f"https://github.com/{repo['full_name']}/blob/{repo['default_branch']}/{r['file']}"
  f.write(f"- [{r['repo']} — {r['file']}]({url})\n")
  for s in r['libp2p_lines']:
   if 'MavenPrebuilt'in s['text']or'implementation('in s['text']:f.write(f"  - Line{s['line']}: `{s['text']}`\n")
 f.write('\n## URL consumers without a direct pin in scanned build files\n\n')
 for r in sorted(transitive,key=lambda x:(x['repo'],x['file'])):f.write(f"- https://github.com/CodexCoder21Organization/{r['repo']} ({r['file']})\n")
 f.write('\n## Requests still unresolved\n\n')
 for r in results:
  if 'error'in r:f.write(f"- {r['repo']} {r['file']}: {r['error']}\n")
print('Direct repos',len(direct_names),'direct files',len(direct),'URL-only repos',len({r['repo']for r in transitive}),'errors',sum('error'in r for r in results),flush=True)

import pathlib,subprocess,json
out=pathlib.Path(__file__).parent
for name in ['UrlProtocol','UrlResolver']:
 repo=out.parent/'PB114/workspace'/name
 base=subprocess.check_output(['git','merge-base','HEAD','origin/main'],cwd=repo,text=True).strip()
 diff=subprocess.check_output(['git','diff','--no-ext-diff','--unified=0',base,'HEAD','--','*.kts'],cwd=repo,text=True)
 path=None;removed=[];added=[];checked=0;exceptions=[]
 runtime={'tests/testProductionHostsCompleteRpcRoundTripUnderYamux.kts','tests/testProductionConfiguredHostsNegotiateFlowControlledMuxer.kts'}
 def check():
  global checked
  if not removed and not added:return
  expected=[]
  for line in removed:
   for n in range(1,58):
    line=line.replace(f'community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-{n}"','community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58"')
    if path in runtime:line=line.replace(f'1.3.0-codexcoder21-snapshot-{n}"','1.3.0-codexcoder21-snapshot-58"').replace(f'1.3.0-codexcoder21-snapshot-{n}.jar','1.3.0-codexcoder21-snapshot-58.jar').replace(f'expected the pinned 1.3.0-codexcoder21-snapshot-{n} fork.','expected the pinned 1.3.0-codexcoder21-snapshot-58 fork.')
   line=line.replace('io.libp2p:jvm-libp2p:1.2.2-RELEASE"','community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58"')
   expected.append(line)
  if expected!=added:exceptions.append({'path':path,'removed':removed[:],'added':added[:]})
  checked+=1
 for line in diff.splitlines():
  if line.startswith('diff --git '):
   check();removed=[];added=[];path=line.split(' b/',1)[1]
  elif line.startswith('@@'):
   check();removed=[];added=[]
  elif line.startswith('---')or line.startswith('+++'):continue
  elif line.startswith('-'):removed.append(line[1:])
  elif line.startswith('+'):added.append(line[1:])
 check()
 result={'repository':name,'base':base,'checked_hunks':checked,'all_hunks_are_allowed_pin_or_exact_runtime_version_changes':not exceptions,'exceptions':exceptions}
 (out/f'PB114-{name}-patch-proof.json').write_text(json.dumps(result,indent=2));print(json.dumps(result),flush=True)

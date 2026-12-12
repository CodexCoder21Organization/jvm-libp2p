from pathlib import Path
import subprocess,json
out=Path(__file__).resolve().parent
for name,folder in [('UrlProtocol','UrlProtocol-fresh'),('UrlResolver','UrlResolver')]:
 repo=out.parent/'PB114b/workspace'/folder
 base=subprocess.check_output(['git','merge-base','HEAD','origin/main'],cwd=repo,text=True).strip()
 paths=subprocess.check_output(['git','diff','--name-only',base,'--','*.kts'],cwd=repo,text=True).splitlines()
 p=subprocess.Popen(['git','cat-file','--batch'],cwd=repo,stdin=subprocess.PIPE,stdout=subprocess.PIPE)
 errors=[];count=0
 runtime={'tests/testProductionHostsCompleteRpcRoundTripUnderYamux.kts','tests/testProductionConfiguredHostsNegotiateFlowControlledMuxer.kts'}
 try:
  for f in paths:
   p.stdin.write(f'{base}:{f}\n'.encode());p.stdin.flush();h=p.stdout.readline().split();assert h[1]==b'blob',h
   old=p.stdout.read(int(h[2]));assert p.stdout.read(1)==b'\n';expected=old
   for n in range(1,58):
    prefix=f'community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-{n}"'.encode()
    expected=expected.replace(prefix,b'community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58"')
    if f in runtime:
     for suffix in ['"','.jar',' fork.']:
      expected=expected.replace(f'1.3.0-codexcoder21-snapshot-{n}{suffix}'.encode(),f'1.3.0-codexcoder21-snapshot-58{suffix}'.encode())
   expected=expected.replace(b'io.libp2p:jvm-libp2p:1.2.2-RELEASE"',b'community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58"')
   if expected!=(repo/f).read_bytes():errors.append(f)
   else:count+=1
 finally:p.stdin.close();p.wait(timeout=10)
 result={'repository':name,'base':base,'entire_files_compared':count,'exceptions':errors,'meaning':'Only exact dependency coordinates and two native runtime filename guards differ; full original assertion/test contents preserved.'}
 (out/f'PB114b-{name}-audit.json').write_text(json.dumps(result,indent=2)+'\n');print(json.dumps(result),flush=True)
 assert not errors

from pathlib import Path
import subprocess,json
out=Path(__file__).parent
for name in ['UrlProtocol']:
 repo=out.parent/'PB114/workspace'/name
 base=subprocess.check_output(['git','merge-base','HEAD','origin/main'],cwd=repo,text=True).strip()
 paths=subprocess.check_output(['git','diff','--name-only',base,'HEAD'],cwd=repo,text=True).splitlines()
 proc=subprocess.Popen(['git','cat-file','--batch'],cwd=repo,stdin=subprocess.PIPE,stdout=subprocess.PIPE)
 mismatches=[];count=0;other=[]
 try:
  for path in paths:
   if not path.endswith('.kts') or path=='build.kts':other.append(path);continue
   proc.stdin.write(f'{base}:{path}\n'.encode());proc.stdin.flush()
   header=proc.stdout.readline().split();assert header[1]==b'blob',header
   old=proc.stdout.read(int(header[2]));assert proc.stdout.read(1)==b'\n'
   new=(repo/path).read_bytes();expected=old
   prefix=b'community.kotlin.libp2p:jvm-libp2p:'
   cursor=0
   while True:
    start=old.find(prefix,cursor)
    if start<0:break
    stop=old.find(b'"',start)
    if stop<0:break
    coordinate=old[start:stop]
    expected=expected.replace(coordinate,b'community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58')
    cursor=stop+1
   expected=expected.replace(b'io.libp2p:jvm-libp2p:1.2.2-RELEASE"',b'community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58"')
   if expected==new:count+=1
   else:mismatches.append(path)
 finally:
  proc.stdin.close();proc.wait(timeout=10)
 result={'base':base,'changed':len(paths),'test_files_matching_literal_coordinate_replacement':count,'exceptions_to_read':mismatches,'non_test_changes':other}
 (out/f'PB114-{name}-independent-coordinate-proof.json').write_text(json.dumps(result,indent=2));print(name,json.dumps(result),flush=True)

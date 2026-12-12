import pathlib,subprocess,hashlib,urllib.request,zipfile,xml.etree.ElementTree as ET,json
out=pathlib.Path(__file__).parent
repo=out.parent/'PB114/workspace/jvm-libp2p'
version='1.3.0-codexcoder21-snapshot-58'
source='5cccc7a3ec01939e4e96759a0542bc24d22e685e'
assert subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip()==source
assert subprocess.run(['git','diff','--quiet'],cwd=repo).returncode==0
stage=out/'PB114-publication'
base=f'https://kotlin.directory/community/kotlin/libp2p/jvm-libp2p/{version}/jvm-libp2p-{version}'
files={}
for ext in ['pom','jar']:
 with urllib.request.urlopen(f'{base}.{ext}',timeout=30) as r:
  assert r.status==200
  data=r.read()
 p=out/f'PB114-downloaded-{version}.{ext}';p.write_bytes(data)
 local=(stage/f'jvm-libp2p-{version}.{ext}').read_bytes()
 assert local==data,f'Published {ext} differs from local artifact'
 files[ext]={'url':f'{base}.{ext}','bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()}
root=ET.fromstring((out/f'PB114-downloaded-{version}.pom').read_bytes());ns={'m':'http://maven.apache.org/POM/4.0.0'}
assert root.findtext('m:groupId',namespaces=ns)=='community.kotlin.libp2p'
assert root.findtext('m:artifactId',namespaces=ns)=='jvm-libp2p'
assert root.findtext('m:version',namespaces=ns)==version
assert len(root.findall('m:dependencies/m:dependency',ns))>0
classes={}
with zipfile.ZipFile(out/f'PB114-downloaded-{version}.jar')as jar:
 for name in ['io/libp2p/mux/yamux/YamuxHandler.class','io/libp2p/mux/yamux/YamuxHandler$YamuxStreamHandler.class']:
  data=jar.read(name);local=(repo/'libp2p/build/classes/kotlin/main'/name).read_bytes()
  assert data==local,f'{name} differs from local build'
  classes[name]={'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest(),'matches_local_build':True}
receipt={'coordinate':f'community.kotlin.libp2p:jvm-libp2p:{version}','source':source,'files':files,'classes':classes,'dependencies':len(root.findall('m:dependencies/m:dependency',ns))}
(out/'PB114-release-verification.json').write_text(json.dumps(receipt,indent=2))
print(json.dumps(receipt,indent=2))

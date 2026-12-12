from pathlib import Path
import subprocess
cache=Path('/home/christian/.gradle/caches/modules-2/files-2.1')
parts=[]
for group,name in [('org.jetbrains.kotlin','kotlin-compiler-embeddable'),('org.jetbrains.kotlin','kotlin-stdlib'),('org.jetbrains.kotlin','kotlin-script-runtime'),('org.jetbrains.kotlin','kotlin-reflect'),('org.jetbrains.intellij.deps','trove4j'),('org.jetbrains','annotations')]:
 jars=sorted((cache/group/name).glob('*/*/*.jar'))
 if jars: parts.append(str(jars[-1]))
cp=Path('evidence/public-test-classpath.txt').read_text().strip()
sources=['workspace/jvm-libp2p/libp2p/src/test/kotlin/io/libp2p/mux/yamux/'+n+'.kt' for n in ['YamuxClosePendingPingTcpTest','YamuxClosePendingWriteTcpTest']]
sources.append('workspace/jvm-libp2p/libp2p/src/test/kotlin/io/libp2p/mux/yamux/YamuxOrderlyStreamCloseTest.kt')
Path('evidence/public-test-classes').mkdir(exist_ok=True)
subprocess.run(['java','-Xmx512m','-cp',':'.join(parts),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','11','-language-version','1.6','-Werror','-classpath',cp,'-d','evidence/public-test-classes',*sources],check=True,timeout=600)

from pathlib import Path
import shutil, subprocess, sys, time
root=Path.cwd()
repo=root/'workspace/jvm-libp2p'
val=root/'validation'
mode=sys.argv[1]
cp=str(val/'reset-classes')+':'+(val/'classpath.txt').read_text().strip()
cache=Path('/home/christian/.gradle/caches/modules-2/files-2.1')
compiler=[]
for group,name,version in [('org.jetbrains.kotlin','kotlin-compiler-embeddable','1.9.25'),('org.jetbrains.kotlin','kotlin-stdlib','1.9.25'),('org.jetbrains.kotlin','kotlin-script-runtime','1.9.25'),('org.jetbrains.kotlin','kotlin-reflect',None),('org.jetbrains.intellij.deps','trove4j',None),('org.jetbrains','annotations',None)]:
    jars=sorted((cache/group/name).glob((version or '*')+'/*/*.jar'))
    if not jars: raise SystemExit('Missing compiler dependency '+name)
    compiler.append(str(jars[-1]))
classes=val/(mode+'-classes')
classes.mkdir(exist_ok=True)
shutil.copy(repo/'libp2p/src/test/resources/log4j2-test.xml', classes/'log4j2-test.xml')
source=repo/'libp2p/src/main/kotlin'
test=repo/'libp2p/src/test/kotlin/io/libp2p/mux/yamux'
names=['YamuxResetDiagnosticsTcpTest']
if mode=='focused': names+=['YamuxClosePendingPingTcpTest','YamuxClosePendingWriteTcpTest','YamuxConcurrentClosePendingWriteTcpTest','YamuxOrderlyStreamCloseTest']
yamux=source/'io/libp2p/mux/yamux/YamuxHandler.kt'
if mode in ('stackless','silent'):
    text=yamux.read_text()
    action='if (cause is java.io.IOException) cause.stackTrace = emptyArray()' if mode=='stackless' else 'if (cause is java.io.IOException) return'
    change='''    @Suppress("DEPRECATION")
    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        ACTION
        super.exceptionCaught(ctx, cause)
    }

'''.replace('ACTION',action)
    text=text.replace('    protected open val capacityResetSupported:',change+'    protected open val capacityResetSupported:')
    yamux=val/mode/'YamuxHandler.kt'
    yamux.parent.mkdir(exist_ok=True)
    yamux.write_text(text)
sources=[test/(n+'.kt') for n in names] if mode in ('diagnostic','focused') else [yamux]+[test/(n+'.kt') for n in names]
args=['java','-Xmx512m','-cp',':'.join(compiler),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','11','-language-version','1.6','-Werror','-module-name','libp2p','-Xfriend-paths='+cp.split(':')[0],'-classpath',cp,'-d',str(classes)]
started=time.monotonic()
subprocess.run(args+list(map(str,sources)),check=True,timeout=240)
print(mode,'compilation seconds',round(time.monotonic()-started,3),flush=True)
attempts=10 if mode=='focused' else 1
for attempt in range(1,attempts+1):
    junit=['java','-Xmx128m','-cp',str(classes)+':'+cp,'org.junit.platform.console.ConsoleLauncher','execute','--disable-banner','--details=tree','--fail-if-no-tests','--reports-dir='+str(val/(mode+'-results')/str(attempt))]
    for n in names: junit+=['--select-class','io.libp2p.mux.yamux.'+n]
    subprocess.run(junit,check=True,timeout=180)
print(mode,'total seconds',round(time.monotonic()-started,3),flush=True)

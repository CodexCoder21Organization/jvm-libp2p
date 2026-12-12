from pathlib import Path
import subprocess, sys
cp="evidence/patched-classes:evidence/public-test-classes:"+Path("evidence/public-test-classpath.txt").read_text().strip()
args=["java","-Xmx128m","-cp",cp,"org.junit.platform.console.ConsoleLauncher","execute","--disable-banner","--details=tree","--fail-if-no-tests","--reports-dir=evidence/patched-public-junit"]
for name in ["YamuxOrderlyStreamCloseTest","YamuxClosePendingWriteTcpTest","YamuxClosePendingPingTcpTest"]:
 args += ["--select-class", "io.libp2p.mux.yamux."+name]
subprocess.run(args,check=True,timeout=300)

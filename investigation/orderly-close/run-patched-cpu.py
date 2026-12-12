from pathlib import Path
import subprocess,sys
cp='evidence/patched-classes:evidence/public-test-classes:'+Path('evidence/public-test-classpath.txt').read_text().strip()
subprocess.run(['java','-Xmx128m','-cp',cp,'io.libp2p.mux.yamux.YamuxOrderlyStreamCloseTest'],check=True,timeout=600)

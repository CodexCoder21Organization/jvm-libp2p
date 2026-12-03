#!/bin/bash
set -u
cd /tmp/claude-501/-code/dba5e12a-8c8c-488b-8e83-6bf2b9a3885b/scratchpad/lanes/Q216/jvm-libp2p || exit 1
trap 'cp ../Ping.fixed.kt libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt' EXIT
fresh() { git fetch origin && git merge --no-edit origin/develop; }
copy_results() { mkdir -p "../$1-results"; cp libp2p/build/test-results/test/TEST-*.xml "../$1-results/"; python3 /tmp/claude-501/-code/dba5e12a-8c8c-488b-8e83-6bf2b9a3885b/scratchpad/keep/Q210/summarize-tests.py "../$1-results" > "../$1-census.txt"; }
fresh > ../green-rebase.log 2>&1 || exit 2
git rev-parse HEAD > ../green-head.txt
git diff HEAD > ../green-source.patch
timeout --kill-after=10s 1200 ./gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :libp2p:test --tests '*Ping*' --tests io.libp2p.core.HostTestJava.ping --tests io.libp2p.transport.quic.QuicServerTestJava.pingJava --tests io.libp2p.transport.quic.QuicServerTestJava.tlsAndQuicInSameHostPing :libp2p:spotlessCheck :libp2p:detekt > ../green.log 2>&1
rc=$?; echo "$rc" > ../green.exit
copy_results green
if test "$rc" -ne 0; then exit "$rc"; fi
cp ../Ping.before.kt libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt
fresh > ../red-control-rebase.log 2>&1 || exit 2
timeout --kill-after=10s 1200 ./gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :libp2p:test --tests io.libp2p.core.PingResponderSizeTest > ../red-control.log 2>&1
rc=$?; echo "$rc" > ../red-control.exit
copy_results red-control
cp ../Ping.fixed.kt libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt
if test "$rc" -eq 0; then exit 3; fi
cmp ../Ping.fixed.kt libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt || exit 4
git rev-parse HEAD > ../restored-head.txt
cmp ../green-head.txt ../restored-head.txt || exit 5
git diff HEAD > ../restored-source.patch
cmp ../green-source.patch ../restored-source.patch || exit 5
echo 'Restored source exactly matches the green run' > ../restored-proof.txt
exit 0

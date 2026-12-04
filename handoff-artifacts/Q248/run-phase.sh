#!/bin/bash
set -eu
phase=$1
shift
cd /tmp/claude-501/-code/dba5e12a-8c8c-488b-8e83-6bf2b9a3885b/scratchpad/lanes/Q248/jvm-libp2p
git fetch origin
git rebase --rebase-merges origin/develop
mkdir -p "../evidence/$phase"
case "$phase" in
  message-red)
    python3 - <<'EDIT'
from pathlib import Path
p = Path('libp2p/src/main/kotlin/io/libp2p/core/Libp2pException.kt')
s = p.read_text()
assert 'constructor() : this("Connection is closed")' in s
p.write_text(s.replace('constructor() : this("Connection is closed")', 'constructor() : this("Changed close message for test control")'))
EDIT
    ;;
  old-red)
    git show e4e5d148^:libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt > libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt
    ;;
esac
trap 'git restore libp2p/src/main/kotlin/io/libp2p/core/Libp2pException.kt libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt' EXIT
git diff > "../evidence/$phase/source.patch"
set +e
./gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :libp2p:test --rerun "$@" > "../evidence/$phase/gradle.log" 2>&1
rc=$?
set -e
printf '%s\n' "$rc" > "../evidence/$phase/exit"
cp -a libp2p/build/test-results/test "../evidence/$phase/xml"
tail -20 "../evidence/$phase/gradle.log"
exit "$rc"

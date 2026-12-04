#!/bin/bash
set -u
cd /tmp/claude-501/-code/dba5e12a-8c8c-488b-8e83-6bf2b9a3885b/scratchpad/lanes/Q234/jvm-libp2p || exit 2
phase=$1
shift
mkdir -p "../evidence/$phase"
dirty=0
if ! git diff --quiet; then
  git stash push -m Q234-pre-build -- libp2p/src/main/kotlin/io/libp2p/protocol/Ping.kt || exit 2
  dirty=1
fi
git fetch origin && git rebase --rebase-merges origin/develop || exit 2
if [ "$dirty" = 1 ]; then git stash pop || exit 2; fi
git rev-parse HEAD > "../evidence/$phase/head.txt"
git diff > "../evidence/$phase/source.patch"
date -u > "../evidence/$phase/start.txt"
./gradlew --stacktrace --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process "$@" > "../$phase.log" 2>&1
result=$?
printf '%s\n' "$result" > "../evidence/$phase/exit.txt"
cp -a libp2p/build/test-results/test "../evidence/$phase/" 2>/dev/null
date -u > "../evidence/$phase/end.txt"
printf 'PHASE %s EXIT %s\n' "$phase" "$result"
exit "$result"

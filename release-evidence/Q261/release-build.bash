#!/usr/bin/env bash
set -euo pipefail
LANE=/tmp/claude-501/-code/dba5e12a-8c8c-488b-8e83-6bf2b9a3885b/scratchpad/lanes/Q261
date -u +'%Y-%m-%dT%H:%M:%SZ slot acquired'
cd "$LANE/jvm-libp2p"
git fetch origin
git rebase origin/develop
test "$(git rev-parse HEAD)" = 5bf81561e35642cf37863fb0f735bc5338c40cc9
test -z "$(git status --porcelain)"
java -version
timeout --kill-after=30s 1800s ./gradlew --no-daemon --max-workers=1 \
  -Pkotlin.compiler.execution.strategy=in-process \
  -Dmaven.repo.local="$LANE/m2" \
  :libp2p:publishToMavenLocal -PmavenArtifactId=jvm-libp2p --stacktrace
date -u +'%Y-%m-%dT%H:%M:%SZ build finished'

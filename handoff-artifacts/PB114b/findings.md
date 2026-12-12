# PB114b findings
Started 2026-12-12 17:10 UTC; hard deadline 18:35 UTC.

## Plan
- [in progress] Read required guidance, previous evidence, fork build/publish method; diagnose compiler build.
- [ ] Build exact 5cccc7a3, probe next unused version, publish and verify POM/JAR/class bytes.
- [ ] Rebase prepared UrlProtocol and UrlResolver branches, verify pins, run 3–6 stream/RPC tests per consumer and record XML attempts.
- [ ] Push checkpoints and final branches; full-suite runs under shared flock (40-minute bounds), open two PRs, preserve evidence and stop owned processes.

## Reading and decisions
Read in full: PHILOSOPHY.md (99 lines).
Read in full: architecture/TESTING.md (1086 lines).
Read in full: CODE_REVIEW.md (240 lines).
Fresh depth-1 clone: workspace/DocumentationRepository.
PHILOSOPHY section Fix Bugs Upstream, Never Patch Around Them Downstream governs release of the merged upstream fix; no downstream workaround.
TESTING sections Cross-Repository Integration Testing and No Production Services in Tests govern choosing existing real, isolated close/RPC tests.
CODE_REVIEW sections Weakening an Existing Test and Unmeasured Performance Claims govern pin-only consumer diffs and no unmeasured production performance claim.
Explicit brief overrides general full-suite-before-push and CI-monitoring rules: full suite from pushed head, no check polling; at most 8 gh invocations.
No model delegation requested by this task; no delegates started.
Inventory reference only: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence/handoff-artifacts/PB114 . Other direct consumers remain untouched.

## Observed from previous attempt
Three bounded builds ended in compileKotlin without producing a main JAR. JDK11 reported Could not connect to Kotlin compile daemon, then selected its existing fallback. These are build failures, not red regression tests; consumer XML attempt counts were zero.

## Checkpoint 17:16 UTC
- Read in full: jvm-libp2p README.md (587 lines), FORK.md (138 lines).
- Fresh exact producer HEAD and origin/develop both 5cccc7a3ec01939e4e96759a0542bc24d22e685e. Source branch checkpoint pushed: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114b-publish .
- Re-probed snapshots 57/58/59/60: HTTP 200/404/404/404. Chosen candidate remains snapshot-58.
- FORK.md says to land a version bump on develop before publication. Explicit brief requires unchanged commit and prohibits merge, so external version-only init script overrides project/publication version; no tracked build edits.
- Gradle main JAR/POM build uses JDK11, --no-daemon, command-line -Pkotlin.compiler.execution.strategy=in-process, original repository JVM settings; outer 20-minute process deadline. Log PB114b-gradle.log. Build session 15574.
- Previous log ends in compileKotlin after daemon connection failure and existing fallback; no source compiler error or proven machine resource diagnosis. No thread/heap dumps read or printed.
- Fresh consumer clones still transferring history (~700 MB each). No consumer code touched.
- gh calls this session: 0 explicit.

# PB114b findings
Started 2026-12-12 17:10 UTC; hard deadline 18:35 UTC.

## Plan
- [x] Read required guidance, previous evidence, fork build/publish method; diagnose compiler build.
- [x] Build exact 5cccc7a3, probe next unused version, publish and verify POM/JAR/class bytes.
- [in progress] Rebase prepared UrlProtocol and UrlResolver branches, verify pins, run 3–6 stream/RPC tests per consumer and record XML attempts.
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

## Progress 17:24 UTC
- Local in-process compiler reached :libp2p:compileKotlin with no daemon connection error. Still no main JAR at this checkpoint.
- Authorized temporary runner branch pushed at https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/gha-pb114b ; workflow explicitly checks out exact source 5cccc7a3 and builds JAR/POM using the external version-only script, JDK11 and in-process compilation. Run https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/49002805971 . Hard job deadline 20 minutes.
- The inherited generic push workflow also started; cancellation accepted (HTTP202) for https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/49002805927 to avoid an unrelated full native build.
- First gh run lookup failed: HTTP403 API rate limit exceeded. One rate_limit read reported core remaining0/reset17:22:02 UTC; GraphQL still had quota. Subsequent cancellation accepted after reset. gh calls used3 (run list, rate_limit, credential retrieval without printing its value).
- report-challenge skill read for this API/clone friction; its mandatory automatic enqueue/merge contradicts explicit no-merge/no-enqueue constraint, so record evidence here without running that mutating CLI.
- Full-history UrlResolver clone failed after ~2GB transfer: RPC failed; curl55 Send failure: Connection reset by peer; fetch-pack unexpected disconnect; fatal early EOF; invalid index-pack output. No source checkout was produced. Stopped the original full-history UrlProtocol clone at its exact owned process tree; fresh shallow clones have 4-minute outer deadlines. This changes clone history depth only, not source or tests.

## Review correction
Observed source diff: the merged fix does NOT make ConnectionClosedException stackless; it delays constructing the ordinary exception until a pending writer needs it. Both prepared README additions incorrectly said stackless. Corrected those sentences to the pending-writer condition. This is prose only (CODE_REVIEW, Unmeasured Performance Claims and Written Justifications Deserve Extra Scrutiny); no test/assertion change is needed for this wording correction.

## Local build result 17:27 UTC
Observed: in-process build session ended143 before its 20-minute outer deadline, with log ending at :libp2p:compileKotlin and no compiler error or main class output. Exit143 is termination by SIGTERM; no source compile error was reported. Cause of the signal is not established. No heap/GC setting was changed. The separately authorized GitHub publication-artifact build remains the next path; do not repeat an unchanged local build blindly.

## Runner staging correction 17:28 UTC
- Downloaded build log once: runner compilation and :libp2p:jar succeeded in1m33s at17:19. Staging failed with `cp: cannot stat libp2p/build/libs/jvm-libp2p-1.3.0-codexcoder21-snapshot-58.jar: No such file or directory`; output archive uses its Gradle module name rather than Maven artifactId.
- Temporary workflow now requires exactly one built main JAR and copies it to canonical Maven filename. Also removes only the inherited generic workflow from this temporary branch, preventing an extra unrelated full native run on its push. Source still explicitly checked out at5cccc7a3; no release source or test change.
- Log excerpt accidentally included routine JAVA_HOME path values; no credential values appeared. Further log excerpts filter environment sections. No thread or heap dump was read/printed.

## Consumer validation preparation
- Fresh shallow checkouts succeeded, both rebased on current origin/main without conflict. UrlProtocol main b42ccc43e32debbb825fa53734f5e124fdac4132; UrlResolver main f28421f71c938330d7274d13ad17d098d185ca9a.
- Whole-file byte audit against main passes4015 UrlProtocol Kotlin scripts/build files and3210 UrlResolver files. Only exact libp2p coordinates and the two UrlProtocol expected runtime version guards differ. This is not a claim of manually reading thousands of unchanged test bodies.
- Selected full test files read: UrlProtocol testGossipSubstreamsClosedAfterHandling, testCompletedOneShotReplyClosesWithoutWaitingForHalfClose, testProductionHostsCompleteRpcRoundTripUnderYamux; UrlResolver testOneShotHandlerErrorThroughProductionResolver, testPersistentRpcConnectionClosePreventsFurtherCalls, testPersistentRpcResolverCloseReleasesEveryInFlightCallOnSystemClock.
- Coverage pass: selected tests exercise complete one-shot response and close error reporting, gossip EOF, Yamux round-trip, forwarded handler result, explicit persistent close, six in-flight calls released at resolver close. These are integration compatibility tests; upstream regressions already merged with5cccc7a3 guard exception construction. No invented red baseline claimed for a dependency-only update.
- Separate adversarial diff pass: no test behavior, constraint, limit, payload or assertion was changed; exact runtime guard strength is retained. Frozen doNotUpgrade fixtures and transport32 variant remain unchanged. Corrected inaccurate README prose in own commits63ddc2e (UrlProtocol) ande1a892db (UrlResolver); these commits have required attribution trailers.
- Consumer README overview/build/runtime-dependency sections read; no claim to a full manual read of their combined10289 lines. Source release README and all three required guidance documents were read in full.
- Both pinned runner --help preparations completed exit0, no tests run by --help. Targeted XML remains pending publication.

## Publication milestone 17:32 UTC
- Runner artifact built by https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/49003934319 downloaded successfully. source-commit.txt equals5cccc7a3ec01939e4e96759a0542bc24d22e685e. POM coordinates exactly community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58, with27 dependencies.
- Main JAR SHA2565bd636d2c7c97056fa8893016726d5f0a4418214b9d43495c65753d06b4d5b1f.
- javap confirms YamuxHandler$YamuxStreamHandler.dispose reads pendingWrite and jumps over ConnectionClosedException construction when null (ifnull47, new21); onLocalClose also checks pendingWrite first (ifnull46, new27). This is the requested new-code-path alternative to comparison with a local build that did not finish.
- Re-probed snapshot58 POM immediately before upload:404. Staged exactly main.jar and POM, excluding source record and Gradle module metadata, per FORK.md step4; using documented publisher0.0.6 HTTP method. Explicit task already authorizes this publish.
- Download friction: urllib carried the GitHub authorization header into the redirected storage request, causing HTTP401. Fetching the302 location without that header succeeds. No credential values or temporary storage URL printed. Durable improvement: use origin-scoped authorization on artifact redirects.

## PUBLISHED AND VERIFIED 17:33 UTC
Published community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58 by FORK.md step4 CLI0.0.6; process exit0.
Downloaded public .jar and .pom each return HTTP200 and are byte-identical to the exact-source runner artifacts. JAR SHA2565bd636d2c7c97056fa8893016726d5f0a4418214b9d43495c65753d06b4d5b1f; POM SHA256a84495ee97084c6771988ec8259f894e9058d8a64edca51b706900bb14c14583. All7 YamuxHandler-related class byte arrays match. Main YamuxHandler.class SHA25667339ed35ab4942ef40f4434cb6e0724d8009e0f482508961a9f09969f60cd7a; changed YamuxStreamHandler class SHA25624aced3739d98ca6bf9df74a8ff192fa38f136502a58b218fb81cd960ba6a366. Bytecode independently demonstrates the new conditional construction path.
Temporary remote wip/gha-pb114b branch deletion succeeded. Workflow source is preserved only as release evidence in out/PB114b-temporary-publication-workflow.yml. No producer source/test/JVM setting modified; no merge/enqueue/deploy.
Public files:
https://kotlin.directory/community/kotlin/libp2p/jvm-libp2p/1.3.0-codexcoder21-snapshot-58/jvm-libp2p-1.3.0-codexcoder21-snapshot-58.jar
https://kotlin.directory/community/kotlin/libp2p/jvm-libp2p/1.3.0-codexcoder21-snapshot-58/jvm-libp2p-1.3.0-codexcoder21-snapshot-58.pom

## Target startup diagnosis 17:42 UTC
- Initial targeted commands spent several minutes after the local/remote race notice without XML or test execution. A20-second JFR CPU recording (not a thread/heap dump) sampled SharedCacheRootKt.sharedCacheBytes/measureSharedCache/prepareSharedCacheAdmission and filesystem directory walking. No completed network read events were captured.
- Changing test behavior, resource budgets or production code is unnecessary for this run: runner --help documents --shared-cache-root as a bounded cache root retaining the default10GiB global/4GiB per-repository budgets. Restart both targeted commands with a fresh task-specific bounded root; no --cache-location (which would remove budgets), no size flag, no heap/GC change.
- Interrupted the exact owned timeout trees1914591/1914584. Initial startup attempts produced no test XML; zero red/green test attempts, not a claimed test failure. This is a measured harness-startup change, not a blind retry of a failing test.
- Ecosystem friction recorded here because report-challenge CLI would enqueue/merge contrary to the brief: shared-cache admission recursively scans cache history before starting selected tests. Durable owner-side improvement should maintain bounded cache accounting incrementally rather than recounting all stored files at each admission.

## Progress 17:45 UTC
Fresh bounded-root target runs are progressing: task cache has9351 small files/15.7MB, recent buildscript metadata updates within2seconds, and both Java processes use CPU while preparing scripts. No XML yet, and no test assertion failure reported. Earlier remote-side connection-close notices are infrastructure notices from the build race, not consumer test failures. Default local/remote mode remains unchanged.

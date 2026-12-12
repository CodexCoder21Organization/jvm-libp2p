# PB114 UrlResolver findings

## Plan
- [done] Read required source guidance and repository README in full.
- [in progress] Enumerate direct dependency pins and choose existing real isolated stream/RPC-close scenarios.
- [ ] Bump active direct pins and README version prose, checkpoint to wip branch.
- [ ] Verify targeted tests and review complete changed files.
- [ ] Push non-wip PR branch, run one full suite under shared flock with 40-minute bound, open PR and record XML attempts.

Read in full: PHILOSOPHY.md (99 lines).
Read in full: architecture/TESTING.md (1086 lines).
Read in full: CODE_REVIEW.md (240 lines).
Read in full: UrlResolver README.md (3808 lines).
No AGENTS.md found in repository.

## Design and test choices
- PHILOSOPHY.md, “Fix Bugs Upstream, Never Patch Around Them Downstream”: this item changes direct dependency selection to consume the parent's fixed published artifact, with no local mitigation.
- TESTING.md, “Cross-Repository Integration Testing” and “No Production Services in Tests”: choose existing tests using real native transport and isolated local nodes.
- CODE_REVIEW.md, “Weakening an Existing Test”: preserve test sources, assertions, iterations, budgets and payloads unchanged.
- User's specific full-suite-from-pushed-head rule overrides the general pre-push full-suite gate; targeted tests run first.
- No production deployment, merge, enqueue or artifact publish in this item.

## 16:10 UTC checkpoint
Observed: direct snapshot-57 annotations occur in 3,163 test scripts, in addition to build.kts and README. Updated all exact snapshot-57 coordinates to snapshot-58; the transformation checks that substituting the new coordinate back yields each original file exactly. No test body changed. README also names the orderly-close fix.
Older snapshot-53/54 annotations remain under review for whether they are active pins or compatibility fixtures. Investigation snapshot-25 remains historical.
Review limitation: a full manual reread of 3,163 unchanged test bodies is not feasible within the 80-minute brief; the mechanical before/after proof verifies the entire file bytes except the coordinate. Full required guidance and README were read manually. Parent was told before edits and directed proceeding with this exact coordinate-only update.
Active snapshot-53/54 annotations are ordinary current-source tests, including legacy wire-format scenarios against current resolver code rather than old libp2p compatibility tests. Updated these annotations to snapshot-58 as well; left their protocol and all other dependency pins intact. No production class or test body changes.

## Targeted test selection
Chosen native scenarios (existing test bodies read in full):
- testOneShotHandlerErrorThroughProductionResolver: three isolated real resolvers plus relay path; exercises one-shot handler outcome and stream teardown.
- testPersistentRpcConnectionClosePreventsFurtherCalls: isolated real server/client; a completed RPC, orderly connection close, and refusal after close.
- testPersistentRpcResolverCloseReleasesEveryInFlightCallOnSystemClock: real native transport with six concurrent pending RPCs; shutdown must release all callers and reject later use.
These validate compatibility on the new artifact; they do not measure production CPU improvement. No invented red baseline: the library bug and upstream regression are already fixed in the requested source commit; this item is a dependency update.

## 16:18 UTC checkpoint
Committed and pushed https://github.com/CodexCoder21Organization/UrlResolver/commit/eac9ac7d1eb38b903602f0be0ac227a3743fba40 to https://github.com/CodexCoder21Organization/UrlResolver/tree/wip/pb114-stackless-close . Parent's consolidated REST check found no existing PR for the intended non-wip branch at 16:13:54 UTC.

## Dedicated review passes
Test-comprehensiveness pass: the chosen existing scenarios cover a production one-shot relay RPC, a completed persistent RPC followed by orderly close, and resolver shutdown with six native pending calls. All nodes are local/isolated. This verifies integration compatibility; stack construction itself is the upstream library regression, and no production CPU reduction is claimed here (CODE_REVIEW.md, “Unmeasured Performance Claims”). No test body or constraint was changed (CODE_REVIEW.md, “Weakening an Existing Test”).
Adversarial pass: independently compared every changed file's entire old/new contents after normalizing only the exact libp2p coordinate and the one README addition. All 3,211 comparisons pass, including 3,209 test scripts. This proves no unrelated source/assertion/budget change. README current dependency prose matches build.kts. Existing older annotations are ordinary current-source tests rather than an intentional libp2p compatibility matrix. The pinned UrlProtocol version remains unchanged, and this direct libp2p dependency selects snapshot-58 over its transitive snapshot-54. No behavioral implementation change was added locally, per PHILOSOPHY.md “Fix Bugs Upstream, Never Patch Around Them Downstream.”
Review limitation remains explicit: the 3,209 complete test bodies and 5,351-line build.kts were not manually read in full. The selected targeted scenarios were read in full. A full-file byte comparison is evidence for this mechanical coordinate-only diff, not a claim of a complete manual suite review.

## 16:19 UTC
Rebased current origin/main and pushed final branch https://github.com/CodexCoder21Organization/UrlResolver/tree/pb114-stackless-close at eac9ac7d1eb38b903602f0be0ac227a3743fba40. The wip checkpoint remains at that same commit. Working tree clean; no build artifacts committed.
Runner preparation: `timeout --kill-after=15s 5m scripts/test.bash --help` completed exit 0. This only bootstrapped the repository's pinned runner and verified its invocation; it ran zero tests and produced no test XML.
Parent reports the initial Gradle publication build reached its 25-minute deadline without a main JAR; a main-JAR/POM-only build is active. Snapshot-58 is not published yet, so dependent targeted/full test execution remains pending. No credentials are missing in this consumer item.

## Waiting checkpoint, 16:24 UTC
Parent requested ending this delegated turn until the publication is verified, then will resume this same item. No owned background process remains. Remaining: targeted tests, one full-suite attempt under the shared flock, XML attempt counts, fresh rebase and PR creation (one gh call reserved). Deadline remains 17:05 UTC for this delegated item; overall parent deadline 17:08 UTC.
Plan state: coordinate enumeration/bump/checkpoint/review proof complete; targeted tests/full-suite/PR pending the unpublished artifact.

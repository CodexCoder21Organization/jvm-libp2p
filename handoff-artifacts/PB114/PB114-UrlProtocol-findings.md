# PB114 UrlProtocol findings

## Plan
- [done] Read context and required guidance.
- [in progress] Inventory active direct pins, prepare bump and README prose.
- [ ] Run real isolated stream/RPC close tests after parent confirms publication.
- [ ] Review full touched files; checkpoint wip branch then non-wip PR branch.
- [ ] One full suite under shared flock from exact pushed head, 40-minute runtime bound.
- [ ] Open PR with full evidence; stop owned processes.

## Reading
Read in full: PHILOSOPHY.md (99 lines).
Read in full: architecture/TESTING.md (1086 lines).
Read in full: CODE_REVIEW.md (240 lines).
Read in full: UrlProtocol README.md (6477 lines).
No project AGENTS.md found.

## Decisions
- PHILOSOPHY.md — Fix Bugs Upstream, Never Patch Around Them Downstream: this consumer change consumes the parent's upstream release, no local workaround.
- TESTING.md — Cross-Repository Integration Testing; No Production Services in Tests: targeted tests must use real isolated native stream/RPC instances with empty bootstrap peers.
- CODE_REVIEW.md — Weakening an Existing Test: preserve every assertion, timeout, limit and iteration. No new test changes unless a genuine coverage gap is found.
- User specifically requests the full suite from pushed head, overriding the general pre-push full-suite gate. No merge/enqueue/deploy or artifact publish in this item.
- Preserve explicitly versioned snapshot-32 compatibility build rather than silently change its contract; this is a separate intentional direct pin documented in README.

## 16:18 UTC progress
Observed: active test annotations directly pin libp2p; updating only build.kts would leave tests using older runtime. Parent authorized all active same-group pin replacements, preserving doNotUpgrade fixtures and transport32. Two runtime-jar assertion tests require four expected-version string changes; assertion strength is unchanged. No test logic or limits change. Read in full build.kts (3106 lines) and scripts/test.bash (170 lines). Dedicated selected tests read in full: testGossipSubstreamsClosedAfterHandling, testCompletedOneShotReplyClosesWithoutWaitingForHalfClose, testProductionHostsCompleteRpcRoundTripUnderYamux, testProductionConfiguredHostsNegotiateFlowControlledMuxer.

## Checkpoint and review
Observed: exact normalized-diff check passed for4008coordinate files,4007testfiles and4012changed lines (4008coordinate lines plus4runtime expected-version strings). README separately reviewed; git diff --check passed.596explicit doNotUpgrade fixture pins remain untouched. The transport32 dependency override remains intact; legacy io.libp2p:1.2.2-RELEASE integration fixture and investigation pin history are untouched.
Observed: rebased onto origin/main b42ccc4, which introduced six active test annotations. All six receive the same exact-coordinate substitution.
Review limitation: README6477lines and build.kts3106lines were read in full; the four chosen native close/RPC tests were read in full.4007initial plus6new test files receive mechanical coordinate updates; these thousands of full test files have not all been read in full. Therefore the requested full-file review gate is incomplete, despite exact transformation proof and unchanged test logic. Parent was informed of this limit before tests/PR.
Dedicated comprehensiveness pass: existing public native tests cover gossip EOF after orderly close, a complete one-shot reply closing while its disconnect result is held, Yamux negotiation, and RPC data round trip. They use real loopback hosts and retain teardown. Governed by TESTING.md Cross-Repository Integration Testing and CODE_REVIEW.md Weakening an Existing Test. No consumer code workaround or new resource owner is introduced; PHILOSOPHY.md Fix Bugs Upstream, Never Patch Around Them Downstream applies.
Dedicated adversarial pass: reviewed the build/README and selected full native tests separately from the coverage pass; searched for old active coordinates and runtime filename guards, preserving historical fixtures. No behavior/limit/assertion changes were needed, apart from expected-version strings retaining exact match strength. The full-file review limitation above remains.

## Durable checkpoint
Both remote branches now contain2040356195aa2f1ec5a75c11ba693c680c6b951b, rebased on origin/mainb42ccc4:
- https://github.com/CodexCoder21Organization/UrlProtocol/tree/wip/pb114-stackless-close
- https://github.com/CodexCoder21Organization/UrlProtocol/tree/pb114-stackless-close
4015files total: build.kts,README.md,and4013test scripts. Parent release is not yet available; no tests have run or resolved the target artifact.

## Additional direct pin
Parent review clarified every direct pin includes the root integration-test.kts old-group io.libp2p:jvm-libp2p:1.2.2-RELEASE annotation. No evidence explicitly freezes that script, so replaced just that annotation with the released community.kotlin.libp2p snapshot58 coordinate. Its Netty and all body settings remain unchanged. This is one additional mechanical exception to the same-group normalization. Full-file review of this3328line legacy script also remains incomplete, explicitly recorded.

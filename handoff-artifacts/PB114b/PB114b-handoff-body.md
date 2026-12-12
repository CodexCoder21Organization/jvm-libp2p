# Handoff: Finish validation of the two snapshot-58 consumer PRs

Written 2026-12-12 18:28 UTC.

**RE-VERIFY: This is a write-time snapshot. Recheck the two PR states and heads through GitHub without polling CI checks, public Maven file hashes, remote branches with git ls-remote, and the latest findings linked below. Targeted attempts have ended without XML. Final findings and the uploaded final report carry the bounded full-suite outcomes.**

## Design decisions in force

Current user request, 2026-12-12: “Publish jvm-libp2p develop 5cccc7a3, then open the two prepared consumer PRs.” The publication and PR creation are complete; consumer validation remains unverified.

“Do not touch the other ~160 repositories that pin jvm-libp2p; list them only by reference to the previous inventory.” This resolves the old fleet scope question: only UrlProtocol and UrlResolver are authorized here. The other repositories are not a continuation queue.

“Do not print thread or heap dumps. Plain wording in notes.”

“Never raise timeouts or size limits, reduce iterations or payloads, weaken/skip/delete assertions, use reflection or mocks, change GC or heap settings. Never merge, enqueue or deploy; publishing is allowed only for step 1. Never read /proc/<pid>/environ or print environment variable values. No pkill -f / pgrep -f.”

“At most 8 gh calls; never poll checks.” This session has used five gh calls. PR state reads used REST without requesting CI checks. The original 85-minute session limit expires by 18:34 UTC; this is a session bound, not a future test timeout.

The user requested no skills-directory reads. This environment's required skill instructions took precedence where they conflicted; that conflict is recorded in the findings. No approval or new restriction is inferred from it.

Checked against PHILOSOPHY.md (99 lines), architecture/TESTING.md (1086 lines), and CODE_REVIEW.md (240 lines), read in full in this session on 2026-12-12. Relevant sections: Fix Bugs Upstream, Never Patch Around Them Downstream; Cross-Repository Integration Testing; No Production Services in Tests; Weakening an Existing Test; Unmeasured Performance Claims. Preserve all test contracts and fix any demonstrated tool defect at its owning repository, never in a consumer.

## Mission summary

The user supplied production CPU profiles attributing 8–10% of I/O-thread samples to constructing unused exceptions on orderly one-shot stream close. https://github.com/CodexCoder21Organization/jvm-libp2p/pull/114 merged the fix as https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5cccc7a3ec01939e4e96759a0542bc24d22e685e. The fix constructs the ordinary close exception only when a pending writer needs it; it does not make that exception stackless. No production performance change has been measured by this release session and no service was deployed.

## What was found and done

1. Fresh source checkout matched the exact requested commit. Previous logs ended in compileKotlin before a main JAR existed; the prior JDK11 attempt reported a Kotlin daemon connection failure. A new local in-process build ended143 in compileKotlin with no compiler error; the signal's source is not established. Do not describe this as a red regression test or a proven host-capacity problem.
2. A temporary GitHub runner workflow checked out exactly 5cccc7a3, used JDK11 and in-process Kotlin compilation with original heap/GC settings, and overrode only the release version through an external init script. Build https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/49003934319 produced main JAR and full dependency POM. A first staging attempt expected the Maven name where Gradle used its module name; fixed staging requires exactly one main JAR and renames that file. The temporary remote branch wip/gha-pb114b was deleted after download. Its complete workflow is preserved in evidence, not in consumer PRs.
3. Snapshot-58 was re-probed unused immediately before publishing. The documented FORK.md publisher0.0.6 HTTP method succeeded. Public JAR and POM both return200 and are byte-identical to the exact-source build. The POM contains27 dependencies. All7 YamuxHandler-related class byte arrays match. javap verifies that dispose/onLocalClose check pendingWrite before new ConnectionClosedException and that default wrappers pass null without constructing one. This is the brief's permitted new-code-path verification alternative to a local build comparison.
4. Both prepared consumer branches were rebased, their production/active test pins select snapshot-58, and the two README additions were corrected to describe delayed construction accurately. Literal whole-file comparison passes4015 UrlProtocol and3210 UrlResolver Kotlin scripts/build files with no unrelated body changes. The two existing native runtime guards keep exact version matching. Explicit doNotUpgrade compatibility fixtures and the Protocol transport32 variant are unchanged. The selected six full test files were read; thousands of unchanged test bodies were not manually reread, so the broader manual full-file review requirement remains a stated limitation.
5. Both PRs were opened as drafts because no consumer test XML has completed. UrlResolver main then advanced to c499874e187047c7da999c2ecb433d6c6bc6a627, changing one existing test. Rebasing its PR branch gives d0336b14a858804c8693c32bac31d5612701bd7f; the whole-file comparison against new main still passes. The focused test checkout is aligned to that exact head.
6. Default local/remote target runs spent startup time measuring shared-cache contents and preparing the repository test registry. A20-second JFR CPU recording sampled SharedCacheRootKt.sharedCacheBytes/measureSharedCache. A fresh bounded cache root kept default10GiB global and4GiB per-repository budgets and progressed into metadata preparation. Another CPU recording showed WorkspaceKt.contentFingerprint/findAllTestFiles even for explicit file selectors, refuting the hypothesis that file selection avoids whole-workspace preparation. No thread or heap dump was printed. These samples locate work; they do not prove every underlying cause of the delay.
7. Fresh sparse clones select production inputs and the exact same3 targeted scenarios each; test files are byte-identical to the complete pushed source. This limits discovery to the requested targeted set without changing a test. The first focused Protocol run reached compiler/bootstrap artifacts then ended124 at its10-minute outer bound without XML. The warmed final Protocol invocation and rebased Resolver invocation also ended124 at their10-minute outer bounds without result XML. Startup/setup/outer-budget failures are not red assertion attempts. No result is called green without XML.
8. Full-suite commands use the complete pushed checkouts and the required shared flock. Protocol was observed waiting for the lock and stopped after10m58s at18:12 with no suite output or XML recorded. Resolver was observed waiting for the same lock through18:21; its phase stopped at18:28. No full-suite output or XML has been recorded. The overall85-minute budget required earlier stopping than the40-minute per-run ceiling. Do not count lock waiting as suite execution.
9. GitHub's shared REST quota initially returned403; its reset passed and normal operations resumed. Artifact download initially forwarded an origin authorization header to redirected storage and received401; downloading the302 location without that header succeeded. No values or temporary storage URL are in these notes. report-challenge was not invoked because it automatically enqueues/merges, contrary to the explicit brief; evidence is preserved on the release-evidence branch instead.

## Relevant PRs / refs

| Repo | Branch | Remote head SHA | PR | Contents / state |
|---|---|---|---|---|
| jvm-libp2p | [ wip/pb114-publish-snapshot58 ](https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-publish-snapshot58) | `5cccc7a3ec01939e4e96759a0542bc24d22e685e` | no PR | Exact merged release source; validation pending where applicable |
| jvm-libp2p | [ wip/pb114-release-evidence ](https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence) | `00c7867acab8c29362a83f0526fc053481981aa4` | no PR | Release/inventory evidence only; validation pending where applicable |
| jvm-libp2p | [ wip/pb114b-publish ](https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114b-publish) | `5cccc7a3ec01939e4e96759a0542bc24d22e685e` | no PR | Exact merged release source; validation pending where applicable |
| jvm-libp2p | [ wip/pb114b-release-evidence ](https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114b-release-evidence) | `7b68f35297546fa7d10f35848d079bb49bab8c42` | no PR | Release/inventory evidence only; validation pending where applicable |
| UrlProtocol | [ pb114-stackless-close ](https://github.com/CodexCoder21Organization/UrlProtocol/tree/pb114-stackless-close) | `63ddc2e7675a2dadccb5b47c01924a462700dc74` | https://github.com/CodexCoder21Organization/UrlProtocol/pull/1454 | Current consumer pin change; validation pending where applicable |
| UrlProtocol | [ wip/pb114-stackless-close ](https://github.com/CodexCoder21Organization/UrlProtocol/tree/wip/pb114-stackless-close) | `703c73c4aa0eaac4d1e9c9b5f68796780441f0c1` | no PR | Earlier consumer checkpoint, superseded by current PR; validation pending where applicable |
| UrlProtocol | [ wip/pb114b-stackless-close ](https://github.com/CodexCoder21Organization/UrlProtocol/tree/wip/pb114b-stackless-close) | `63ddc2e7675a2dadccb5b47c01924a462700dc74` | no PR | Current consumer pin change; validation pending where applicable |
| UrlResolver | [ pb114-stackless-close ](https://github.com/CodexCoder21Organization/UrlResolver/tree/pb114-stackless-close) | `d0336b14a858804c8693c32bac31d5612701bd7f` | https://github.com/CodexCoder21Organization/UrlResolver/pull/2155 | Current consumer pin change; validation pending where applicable |
| UrlResolver | [ wip/pb114-stackless-close ](https://github.com/CodexCoder21Organization/UrlResolver/tree/wip/pb114-stackless-close) | `eac9ac7d1eb38b903602f0be0ac227a3743fba40` | no PR | Earlier consumer checkpoint, superseded by current PR; validation pending where applicable |
| UrlResolver | [ wip/pb114b-stackless-close ](https://github.com/CodexCoder21Organization/UrlResolver/tree/wip/pb114b-stackless-close) | `d0336b14a858804c8693c32bac31d5612701bd7f` | no PR | Current consumer pin change; validation pending where applicable |

Current PRs remain OPEN DRAFT; targeted XML-recorded attempts are0 green/0 red/0 total, with execution and assertion outcomes unverified:
- https://github.com/CodexCoder21Organization/UrlProtocol/pull/1454
- https://github.com/CodexCoder21Organization/UrlResolver/pull/2155

Published artifact: `community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58`, built from5cccc7a3ec01939e4e96759a0542bc24d22e685e, already merged to develop. The source version field still says57; an external version-only init script sets58, as the exact-source/no-merge brief requires. No unpublished implementation change is live. No deployment occurred.

JAR: https://kotlin.directory/community/kotlin/libp2p/jvm-libp2p/1.3.0-codexcoder21-snapshot-58/jvm-libp2p-1.3.0-codexcoder21-snapshot-58.jar — SHA256 `5bd636d2c7c97056fa8893016726d5f0a4418214b9d43495c65753d06b4d5b1f`.
POM: https://kotlin.directory/community/kotlin/libp2p/jvm-libp2p/1.3.0-codexcoder21-snapshot-58/jvm-libp2p-1.3.0-codexcoder21-snapshot-58.pom — SHA256 `a84495ee97084c6771988ec8259f894e9058d8a64edca51b706900bb14c14583`.

Latest release/test evidence: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114b-release-evidence/handoff-artifacts/PB114b . Read PB114b-findings.md and final XML-count summaries first. Original other-consumer inventory is referenced only here: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence/handoff-artifacts/PB114 .

Build JARs, dependency caches, raw process recordings and credentials are deliberately omitted from Git. Public artifact URLs plus hashes and selected CPU-method summaries preserve the relevant proof. The temporary workflow branch is deleted; its final source commit was https://github.com/CodexCoder21Organization/jvm-libp2p/commit/d6107141f68ab6384d75ba2a2872613c6fb42d15 and its complete workflow is in evidence.

## Next steps

1. Re-verify current state first, especially later final findings, PR heads/draft state and XML attempt counts. Do not republish58; it is verified already.
2. Complete the six selected real native scenarios against the exact PR heads. Protocol: testGossipSubstreamsClosedAfterHandling, testCompletedOneShotReplyClosesWithoutWaitingForHalfClose, testProductionHostsCompleteRpcRoundTripUnderYamux. Resolver: testOneShotHandlerErrorThroughProductionResolver, testPersistentRpcConnectionClosePreventsFurtherCalls, testPersistentRpcResolverCloseReleasesEveryInFlightCallOnSystemClock. Their existing assertions/resources/teardown stay intact. Report red and green attempts from XML, not from process exits.
3. If startup still prevents execution, investigate the measured cache-accounting/fingerprinting path in the owning build tool with a deterministic reproducer; do not raise budgets, loosen tests, blame host capacity or patch either consumer around it. The current CPU observations are evidence of where time was sampled, not a completed root-cause proof.
4. Attempt each complete suite from its pushed head under the shared lock, with at most40minutes per run and the task's overall bound. Record lock acquisition separately from test execution. A missing XML is unavailable evidence, never all green. Address real assertion failures test-first at their owning layer.
5. Resolve the explicit full-file manual review limitation; mechanical whole-file pin comparison is useful but was not reported as a manual reread of every unchanged test body. Keep PR validation sections accurate. Mark drafts ready only when their actual evidence supports it. Never merge/enqueue/deploy or poll checks, and do not touch other inventory repositories.

## Operational details

Session findings: `/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/out/PB114b-findings.md`.
Complete checkouts: `lanes/PB114b/workspace/UrlProtocol-fresh` and `lanes/PB114b/workspace/UrlResolver`; focused sparse checkouts have -targeted suffix. Focused command: scripts/test.bash --test ./tests/<name>.kts (repeat for the3 scenarios) --shared-cache-root <fresh bounded task root> --log <XML>. No mode, budget, heap or GC flags were added. Full command adds the exact shared flock from the brief and --test . in the complete checkout.

Use native Coursier when launching the published Handoff CLI to avoid Java-bootstrap startup. Service health/get succeeded in this session. Update this existing handoff, preserve the scope restriction, upload the final report, and release the PB114b claim on stopping.

## Final validation state

The two selected-target invocations on focused checkouts ended124 without XML. No assertion pass or failure is claimed. Both complete-suite commands were bounded under the required shared lock and the overall task window; no suite output or XML was recorded. See the final full-suite JSON and PR bodies for exact elapsed command times and lock observations. Broader manual full-file review remains incomplete. Publication and PR creation are complete; consumer validation is not. No merge, enqueue, deployment or change to another consumer was performed.

Final complete-suite command durations: Protocol10m58s and Resolver15m59s; both process groups ended18:28 or earlier, with no output/XML. Final targeted commands each ended124. No owned Java process remained in the task checkout/cache roots after target cleanup.

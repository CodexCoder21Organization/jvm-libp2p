The user asked to “Publish jvm-libp2p develop 5cccc7a3, then open the two prepared consumer PRs.” Production CPU profiles on 2026-12-12 attributed 8–10% of I/O-thread samples to constructing an unused exception and stack trace during orderly one-shot stream close. This consumes the fix in https://github.com/CodexCoder21Organization/jvm-libp2p/pull/114, merged as https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5cccc7a3ec01939e4e96759a0542bc24d22e685e.

Pin the current production dependency and active test annotations to `community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58`. The library constructs a close cause only when a pending write needs it. Keep explicit `doNotUpgrade` compatibility fixtures and the transport32 build unchanged; preserve all assertions, payloads, iterations, and limits. Correct the prepared README description of that close condition.

Publication verification: the public JAR and POM download with HTTP 200 and match the exact-source runner build byte for byte. The JAR SHA-256 is `5bd636d2c7c97056fa8893016726d5f0a4418214b9d43495c65753d06b4d5b1f`. All seven YamuxHandler-related classes match; bytecode checks show pendingWrite is tested before constructing the close exception. Build: https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/49003934319.

Validation:
- Targeted native scenarios: `testGossipSubstreamsClosedAfterHandling`, `testCompletedOneShotReplyClosesWithoutWaitingForHalfClose`, `testProductionHostsCompleteRpcRoundTripUnderYamux`. Results pending: complete-checkout startup has not produced test XML. CPU recordings show workspace fingerprinting before selected-test execution. Fresh sparse checkouts at this same commit contain the production inputs and the same three byte-identical test files for targeted execution.
- The bounded full-suite attempt uses the complete pushed checkout and the required shared flock. The per-run ceiling is 40 minutes; the overall 85-minute task deadline may end an attempt earlier. Results will be recorded here.
- Whole-file comparison against main confirms 4,015 Kotlin files differ only in exact dependency coordinates and two existing runtime-version guards. No test body or constraint changed. The three selected test files were read in full; thousands of unchanged test bodies were not manually reread.
- No production CPU improvement is claimed from these compatibility tests. CI is the final check; no check polling, merge, enqueue, or deploy was performed.

Release and test evidence: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114b-release-evidence/handoff-artifacts/PB114b . The other direct consumers are listed only in the previous inventory at https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence/handoff-artifacts/PB114 and are unchanged.

🤖 Generated with [Claude Code](https://claude.com/claude-code)

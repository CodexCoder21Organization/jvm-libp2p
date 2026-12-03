# Q216 responder-size proof

Source PR: https://github.com/CodexCoder21Organization/jvm-libp2p/pull/90 . Verified source head: https://github.com/CodexCoder21Organization/jvm-libp2p/commit/73970d0309e5dc54c3aade5e5ce2b8d2ad913ac1 . Handoff: url://handoff/handoffs/hf-2026-10-28-resolve-the-largeping-buffer-failure-before-approving-the-combined-netty-libp2p-release .

The source correction installs reply framing only for initiating streams. Responders echo incoming bytes independently of their own configured request size. README states that custom request sizes extend the standard 32-byte payload. Existing tests are unchanged by this correction.

Both original histories are preserved by the reconciled baseline at https://github.com/CodexCoder21Organization/jvm-libp2p/commit/59ae2445f79f837ead2c942db30ac753bc18a38f . The source commit's patch is byte-identical to green-source.patch, captured before the successful native run. This evidence branch carries the records and correction patch; use the source PR branch for the application code.

One local slot hold, exactly two Gradle invocations:

1. Corrected source: 73/73 native first-attempt passes; zero failures, errors, skips or retry records. Six new size pairs, ten pending-write repetitions, both original native CI failures and other named Ping cases all pass. Spotless and Detekt pass. Exit 0, 11m 43s.
2. Remove only the responder role guard: 6/6 assertion failures, zero errors, skips or retries. Every failure contains TimeoutException at the controller.ping().get wait (PingResponderSizeTest.kt:41). Exit 1, 7m 50s. Entire raw stacks are in red-control/ and red-control.log.
3. Restore source, with no additional test invocation: HEAD and complete working diff compare byte-for-byte with the green snapshot. Slot wrapper exits 0 and releases its hold.

Raw runner XML: green/ and red-control/. Individual first-attempt records: green-census.txt and red-control-census.txt. Full logs: green.log and red-control.log. Commands and bounds: run-experiments.sh. Separate test/code review passes and documents read: review.md. Findings and chronology: findings.md.

The six-pair baseline from Q210 was also red 6/6 without retries (Q210-red-census.txt). Do not describe its 204801-byte request as above-window coverage: Yamux's default window is 256 KiB. No timeout, assertion, payload, repetition, dependency, public API or fixture was changed by Q216. No full-repository/Android run is claimed; the orchestrator owns required bld-build, independent final review, merge and authorized manual publication/consumer adoption. No publication, release or deployment was performed.

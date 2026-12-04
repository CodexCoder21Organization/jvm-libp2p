The requested review follow-up found that a Ping caller could receive its reply, end writing, and leave both child-stream endpoints open. This update resolves that EOF handling before final review of the combined Netty/libp2p release; the release motivation remains in url://handoff/handoffs/hf-2026-10-28-resolve-the-largeping-buffer-failure-before-approving-the-combined-netty-libp2p-release.

The responder now calls `Stream.closeWrite()` on peer write EOF. The existing mux drains accepted replies before sending EOF, so a held reply is preserved and the parent connection and siblings stay usable. The README states that behavior. Tests and product changes are separate commits: https://github.com/CodexCoder21Organization/jvm-libp2p/commit/aa32e705183a65a072a58d5123fcd5ba0ad9ca71 and https://github.com/CodexCoder21Organization/jvm-libp2p/commit/e4e5d1482a5d815bcc29fcb853757a1cc1ac3572 .

F1's proposed fixed responder framing conflicts with the existing custom-size extension: the unchanged 32-byte-responder/31-byte-request test must complete before another byte is sent. There is no size negotiation. Responders therefore keep echoing received bytes independently of their configured size; complete-reply framing stays on initiators. New tests cover responder deliveries of 1+31 and 17+47 bytes, a final seven-byte request fragment followed by EOF, exact echoed bytes, both endpoint close futures, released buffers and a sibling ping. F1's fixed-assembly premise is refuted, rather than claimed as implemented.

Local verification was performed in one machine-slot hold, with results read from Gradle's per-test XML:

| Run | First executed attempt |
| --- | --- |
| Unchanged PR product source plus new tests | 4/4 `AssertionError` failures at the public child close wait; zero errors, skips or retry records |
| Fixed source and broad named gate | 81/81 passes; zero failures, errors, skips or retry records; Spotless and Detekt pass |
| Remove only EOF callback | 4/4 `AssertionError` failures again at the same close waits; zero errors, skips or retry records |
| Restore fix | Tracked diff empty; restored HEAD and Ping source are byte-identical to the 81-pass green run; no redundant rerun claimed |

An earlier attempt stopped in test compilation because Kotlin could not choose between AssertJ `allSatisfy` overloads. Adding an explicit `Consumer` type preserved both assertions; no test executed in that attempt, and it is not counted as red evidence.

The green gate selected all `*Ping*` tests, `HostTestJava.ping`, `QuicServerTestJava.pingJava`, `QuicServerTestJava.tlsAndQuicInSameHostPing`, `BufferedHalfCloseTest` and `ReadmeHalfCloseCallbackTest`, plus Spotless and Detekt. Existing iteration counts, payloads, assertions and waits are unchanged. The shared Yamux/Mplex cases include replies larger than the receive window. New Ping EOF cases use real loopback TCP/TLS/Yamux hosts and force a parent write completion to remain pending; they do not claim a Ping-specific above-window or stalled-reader soak.

Raw XML, logs, source snapshots, commands, censuses and review records: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/Q234-ping-evidence/handoff-artifacts/Q234 . The evidence-only branch is not a product merge candidate. Earlier size-correction evidence remains at https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/Q216-ping-size-evidence/handoff-artifacts/Q216 . The borrowed-buffer ownership repair from https://github.com/CodexCoder21Organization/jvm-libp2p/pull/99 remains preserved.

This release prepares `community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-55` with published `io.netty:netty-transport:4.2.10.3-codexcoder21-auto-read` from merged https://github.com/CodexCoder21Organization/netty/pull/7, upstream tcnative 2.0.77 ARM64 support, and R8/D8 8.1.56. Other Netty modules retain upstream 4.2.10.Final. This follow-up changes no dependency version. Historical native release records remain at https://github.com/CodexCoder21Organization/netty/tree/wip/q047-netty-libp2p-release-evidence-20261201/release-evidence/run3 and https://github.com/CodexCoder21Organization/netty/tree/wip/J91-release-evidence/release-evidence/J91 .

No full-repository or Android local run is claimed for this follow-up; required `bld-build` is the full native gate. The orchestrator owns final review and landing. No merge, enqueue, publication, release or deploy was performed. Snapshot-55 POM/JAR returned HTTP 404 on 2026-12-03. After approved merge, recheck an unused immutable coordinate, build and stage the main JAR/POM through the documented manual release flow, publish only with authorization, verify resolution, then refresh consumer mediation/bootstrap proofs and open consumer pin PRs. Netty .3 is already merged and published and needs no republication.

Required native `bld-build` passed on the exact verified head at 2026-12-04 02:42:31 UTC: https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/47248354304/job/144757311049 .

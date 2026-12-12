On 2026-12-12, the shared ContainerNursery host 198.199.106.165 (about 27 services) reached load ~106 on 8 CPUs and CPU pressure 97%, and the AiCli fleet console missed its startup deadline and returned HTTP 503. The supplied 30-second production CPU profiles of the AiCli manager, webshot and webcron showed `RpcServerMessageHandler.closeStreamQuietly → MuxChannel.doClose → YamuxStreamHandler.onLocalClose → ConnectionClosedException → Throwable.fillInStackTrace` taking 8.3%, 10.2% and 10.5% of their libp2p I/O-thread samples. This PR addresses that close-path cost at its source.

### Change and ownership

`YamuxStreamHandler.onLocalClose` and `dispose` eagerly evaluated a default exception argument even when no pending writer could receive it. They now construct the normal close cause only when a pending writer exists. Reset frames, buffer disposal, and explicit frame-write/overflow/capacity failure causes retain their existing paths. No public exception class, API, dependency, or production transport setting changes.

The deployed UrlProtocol artifacts pin libp2p snapshot-52 (0.0.1482) or snapshot-53 (0.0.1489/0.0.1490). Their `io.libp2p` package chain belongs to this fork. Published snapshot-57 and current `develop` still contain the eager `onLocalClose$default` construction; history and open-PR checks found no existing fix. This repository's default branch is `develop`; it has no `main` branch.

### CPU measurement

The identical complete public-API test workload ran once per version under JDK 21 with `-Xmx128m`: ten repetitions of 1,000 real one-shot request/reply/close streams across four loopback TCP/Yamux peers, plus three pending-write and two pending-Ping close cases. Both runs passed all 15 cases, with zero failures, errors or skips. The one-shot scenario uses libp2p's real plaintext binding to focus on mux work; the failure cases use real Noise. Tests use explicit local peers and ephemeral ports.

| Whole-process measurement | Original snapshot-57 | Modified Yamux source |
| --- | ---: | ---: |
| User CPU seconds | 40.754949 | 39.507821 |
| System CPU seconds | 3.974921 | 3.964541 |
| Total CPU seconds | **44.729870** | **43.472362** |
| Wall seconds | 81.921780 | 79.379148 |

Observed total CPU is 1.257508 seconds (2.81%) lower in this single paired run. The Linux `resource.getrusage(RUSAGE_CHILDREN)` measurement includes JVM startup, setup, cleanup and JIT; it is not a steady-state estimate or a prediction of production-wide savings. The same runtime classpath and test classes were used, with the modified compiled Yamux class first on the after classpath. No collector flags changed.

The larger manual driver (2,000 warm-up streams and five 20,000-stream samples) did **not** complete a measured sample before its unchanged worker-future deadline on either version. Its failed attempts remain in the evidence; no missing timing is presented as a result. Resolving that workload and obtaining stronger performance evidence remain open draft-review conditions.

### Tests and validation still needed

Tests were written before implementation and assert public behavior: exact replies, clean close futures/callbacks at both endpoints, repeated close, parent reuse, no protocol errors, pending-write failure and buffer release, reentrant close, and pending/closed Ping `ConnectionClosedException` semantics with full messages. They intentionally preserve behavior and pass on the original implementation; no assertion counts stack construction, allocations, or CPU time. The performance reproduction comes from the supplied production profiles and separate CPU measurements, not an invented functional failure.

Changed source and tests compile with Kotlin 1.9.25, language 1.6, JVM target 11 and warnings as errors. Final direct targeted runs: **15/15 original and 15/15 modified**. The modified one-shot scenario passed ten consecutive repetitions.

One native full-suite/static-check attempt ran under the shared `flock`, with an owned isolated Kubo node and a 40-minute maximum. It exited after about 25 minutes **before tests** with `Gradle build daemon disappeared unexpectedly`; it had also reported `Could not connect to Kotlin compile daemon` and used its built-in fallback. Native tests and static checks are therefore **not verified**. The full-suite attempt was not repeated, no test limits were increased or iterations reduced, and CI checks have not been polled. Keep this PR in draft until native verification and the remaining measurement questions are resolved.

Read in full: PHILOSOPHY.md (99 lines), architecture/TESTING.md (1086), playbooks/SLOW_SERVICES.md (73), CODE_REVIEW.md (240), and playbooks/FIX_DID_NOT_HOLD.md (54). Separate test-comprehensiveness and adversarial review passes are recorded in the findings. Choices follow [Behavior or Implementation Detail?](https://github.com/CodexCoder21Organization/DocumentationRepository/blob/main/architecture/TESTING.md#behavior-or-implementation-detail), [Measure Performance, Never Speculate About It](https://github.com/CodexCoder21Organization/DocumentationRepository/blob/main/PHILOSOPHY.md#measure-performance-never-speculate-about-it), and [Verify the Fix Like Any Other Bug](https://github.com/CodexCoder21Organization/DocumentationRepository/blob/main/playbooks/SLOW_SERVICES.md#verify-the-fix-like-any-other-bug).

[Findings, complete logs and reproduction scripts](https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/stackless-orderly-close-evidence/investigation/orderly-close). The evidence branch is separate from this code diff. No production access, merge, enqueue, publication or deployment was performed.

🤖 Generated with [Claude Code](https://claude.com/claude-code)

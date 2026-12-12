# C114 Noise transport throughput

Start: 2026-12-12 11:53 UTC. Hard task deadline: 13:18 UTC (85 minutes).

Read in full: PHILOSOPHY.md (99 lines); architecture/TESTING.md (1086 lines); CODE_REVIEW.md (240 lines), from a fresh shallow DocumentationRepository clone. Read D2143-findings.md (66 lines) and N2143-findings.md in full. Fork README and FORK.md read before code work.

## Plan
- [completed] Read required documents and prior measurements; locate exact consumer version.
- [in progress] Measure raw legacy cipher versus JDK cipher, interleaved, and real TCP + Noise + Yamux public-host throughput and CPU/MB.
- [pending] Quantify framing, copies and allocation costs using runtime observations plus explicit source accounting.
- [pending] If improvement is large, prove old/new compatibility including nonce and rekey boundaries before implementation; otherwise report the measurements without a PR.
- [pending] Conditional fix branch, targeted verification, dedicated test and code review, one bounded locked full Gradle suite, PR without merging/publishing/deploying.

## Design basis and constraints
PHILOSOPHY 'Measure Performance, Never Speculate About It': profile and same-machine paired measurements precede a fix. 'Avoid Special Cases, Optimize the General Case': no loopback-only path. TESTING 'Test Verdicts Must Be Hardware-Independent' and 'Behavior or Implementation Detail?': a constant-factor cipher speed difference cannot honestly be expressed as an algorithmic-work-count correctness assertion. If no stronger contract discriminator exists, compatibility assertions plus measurements will be used as the brief permits. CODE_REVIEW 'Unmeasured Performance Claims', 'Tests Must Only Exercise the Public API' and 'Weakening an Existing Test' govern evidence and review.

No timeout, payload, iteration, assertion, size limit, GC or heap changes. No reflection or mocks. No merge, enqueue, publish or deploy. At most eight gh calls; no check polling. Repository discovery script made one gh credential lookup; GitHub discovery API returned HTTP 403. Supplied URLs cloned directly via git HTTPS successfully. No background monitors or delegated agents started.

OBSERVED: UrlResolver main build.kts explicitly pins community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-57. jvm-libp2p default branch is develop, head 34149af31664530831e4ef719c0356ebce6c930f (snapshot-57); origin/main does not exist. Before builds/PR, fetch and rebase origin/develop, the actual default branch. This is the repository-specific interpretation of the brief's 'main'. Unrelated yamux PR is not touched.

OBSERVED: This is a Gradle repository and scripts/test.bash does not exist. The requested locked full-suite command must invoke the existing Gradle test tasks with the same lock and 40-minute deadline instead. No fabricated test runner or changed time limit is needed.

OBSERVED: NoiseXXCodec copies each outbound buffer to a new array, encrypts in-place, wraps it; inbound copies to a new array, decrypts in-place, wraps it. Cipher comes from noise-java 22.1.0; its factory unconditionally constructs pure-Java ChaChaPolyCipherState. HandshakeState exposes no cipher-factory injection or split-key export. A pre-existing remote branch build/adopt-noise-fork-snapshot56 names community.kotlin.noise:noise-java:22.1.0-codexcoder21-1; checking that fork before choosing any integration change. These are source/API observations, not measured throughput conclusions.

11:57 UTC OBSERVED first checkpoint pushed at https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/c114-noise-throughput ; commit https://github.com/CodexCoder21Organization/jvm-libp2p/commit/4244df2d . Includes the standalone raw-cipher measurement harness and initial findings, within five minutes. No product code change. WIP is the explicit evidence checkpoint exception to full-suite-before-push; final product work will receive the requested full-suite attempt.

OBSERVED: Existing noise-java fork main at 2fa334ba2be13156e2202dc0330e1de99e23fc47 already implements a JCE ChaChaPoly CipherState, merged in https://github.com/CodexCoder21Organization/noise-java/pull/2 . Contrary to its stale README, the coordinate 22.1.0-codexcoder21-1 returns HTTP 200 for both POM and JAR. A replacement would be a dependency adoption, not a new cipher implementation or publication. Measurements remain the gate.

12:01 UTC OBSERVED: first raw default-JIT fork samples (five, order alternated per round, 64 MiB plaintext each, 64 KiB blocks, encryption plus decryption) median portable 52.154 MB/s and 13.615 CPU ms/MB; direct JDK 130.895 MB/s and 5.654 CPU ms/MB; selected fork 143.774 MB/s and 5.726 CPU ms/MB. Ratio on CPU cost is 2.38x for portable versus selected. Original artifact's portable and selected are identical implementations (median CPU 14.377 and 13.160); their difference measures run/JIT variation rather than a different cipher. Process runtime is Temurin 21.0.13+9, SunJCE. These are payload MB (decimal), with encrypt+decrypt combined; each sample therefore processes 128 MiB through cipher operations.

OBSERVED: existing limited-JIT test-runner settings were also measured as a separate runtime control, not as changed build/test flags: portable median 50.152 CPU ms/MB, direct JDK 20.283, fork 21.129 (2.37x). No GC or heap options were supplied to either diagnostic process. Default-JIT selected allocates about 84,717 bytes per payload MB versus zero steady-state packet allocations from portable; direct JDK about 84,028. CPU is current-thread CPU time, allocation is ThreadMXBean's public measurement, no reflection. Full raw rows will be preserved with evidence.

OBSERVED: open-PR listing confirms only the unrelated Yamux change plus other existing work; no open adoption PR exists. gh network read count is one (plus prior discovery credential lookup). No status polls made. Raw cipher improvement is below the brief's suggested 3x gate; the full public-host measurement remains necessary before deciding whether to propose adoption.

Read in full: playbooks/SLOW_SERVICES.md (73 lines), especially 'Fix 2: Profile the Running Service and Remove the Cost'. Additional friction recorded here: report-challenge skill's CLI automatically merges its report, which conflicts with the task's explicit never-merge/no-enqueue instruction; do not invoke it. Status-report's session Cron tools are unavailable; updates are delivered in the active turn and at 20-minute checkpoints without adding an external scheduled task.

12:02 UTC OBSERVED: native Gradle baseline test-class compilation completed in 4m15s. Measurement-only Kotlin source compiled with a temporary Gradle init script in 52s. One initial init-script invocation failed before running any tests because project() was used against Gradle rather than rootProject; corrected locally. It is not a red behavior test or XML attempt. No source build settings changed.

The public-host diagnostic sends exactly 64 MiB per sample in 512 writes of 128 KiB, validates every received byte and length, and awaits a single final reply. A full 64 MiB warmup precedes five measured samples in each process. There are six serial process conditions in order original Noise / fork Noise / plaintext control / plaintext control / fork Noise / original Noise. The source, host/mux config, data, write pattern and JVM flags are identical between Noise conditions; only the resolved Noise JAR path differs. Hosts listen only on loopback port zero and stop in finally. Every future and process has a deadline. This is measurement code, not a machine-speed regression test. CPU is process CPU time (both endpoints, including I/O/JIT/GC threads); the raw cipher CPU was current-thread CPU, so those measures must not be conflated.

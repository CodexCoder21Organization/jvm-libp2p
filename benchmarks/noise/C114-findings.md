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

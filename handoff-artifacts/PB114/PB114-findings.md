# PB114 findings

Started 2026-12-12 15:48 UTC. Hard deadline 17:08 UTC.

## Plan
- [x] Read required guidance and fork release instructions; verify exact source and unused version.
- [!] NOT COMPLETE: Build, publish, and download/compare the artifact from commit 5cccc7a3ec01939e4e96759a0542bc24d22e685e.
- [x] Discover at least162 direct-pin repositories and record transitive consumers.
- [!] NOT COMPLETE: Two branches prepared; bump each remaining direct consumer, checkpoint to wip branches, run targeted tests, review and open non-wip PRs.
- [!] NOT STARTED: Run full suites under the requested shared flock with 40-minute execution deadlines; record XML attempts, PR evidence, and cleanup.

## Reading
Read in full: PHILOSOPHY.md (99 lines).
Read in full: architecture/TESTING.md (1086 lines).
Read in full: CODE_REVIEW.md (240 lines).
Source: fresh depth-1 clone of https://github.com/CodexCoder21Organization/DocumentationRepository.

## Decisions and constraints
- PHILOSOPHY: Fix Bugs Upstream, Never Patch Around Them Downstream governs publishing the already-merged fix and changing only direct pins.
- TESTING: Cross-Repository Integration Testing and No Production Services in Tests govern selecting real isolated stream/RPC integration tests.
- CODE_REVIEW: Weakening an Existing Test and Unmeasured Performance Claims govern preserving every test constraint and reporting artifact evidence without claiming production improvements not measured here.
- User explicitly authorizes only the jvm-libp2p publish, no merge, enqueue, or deployment. User's specific full-suite-from-pushed-head instruction overrides the general pre-push full-suite gate; target tests precede checkpoint push and the exact pushed head receives one full run.
- At most 8 gh calls, never poll checks. Repository search used one internal gh auth token call; no secrets printed.
- Publish skill confirmation is already covered by the user's explicit publishing request (developer authorization rule).

## Observed
- Fresh develop clone resolves exactly to 5cccc7a3ec01939e4e96759a0542bc24d22e685e.
- Repository discovery searched 773 organization repositories and located jvm-libp2p, UrlProtocol and UrlResolver.
- Read in full: jvm-libp2p README.md (587 lines), FORK.md (138 lines).
- POM probes: snapshot-54,55,57 return HTTP 200; 56,58 through 65 return HTTP 404. Next version after 57 is 58, confirmed unused.
- FORK.md step 2 says “Bump the version ... and land it on develop via a PR.” The brief requires publishing exactly 5cccc7a3 and forbids merging. Resolve in favor of the brief: unchanged source checkout, external Gradle init script only changes project/publication version to snapshot-58. Build and upload still use FORK.md steps 3–5.
- No session cron/loop tool is available; status cadence is tracked in this active turn rather than creating an external scheduled task.

## Checkpoint 16:02 UTC
- Exact upstream source checkpoint: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-publish-snapshot58 (unchanged 5cccc7a3).
- Publisher Gradle build is running with a 25-minute hard deadline; build log PB114-gradle-publish.log.
- gh calls now 5 including one unsupported old-gh search command and one token lookup for private raw-file discovery. Two consumer agents each reserved one call to create a PR; one additional gh call remains.
- Old gh lacks `search code` (`unknown flag: --limit`); API search worked but first 100 of 9488 mentions are largely historical/transitive. A fresh default-branch build-file sweep across all 773 repos is running with a 6-minute hard deadline.
- report-challenge skill read; its CLI automatically enqueues and merges, contrary to the explicit brief. Record friction here without invoking that mutating workflow.

## Course-changing discovery 16:09 UTC
Observed: default-branch root-build sweep found active direct jvm-libp2p declarations in at least 157 repositories (158 matches minus the producer's publishing URL). This includes direct upstream io.libp2p pins as well as organization-fork pins. The inventory is PB114-pin-scan.json; 44 requests need a second pass after the scan deadline / two TLS errors. GitHub namespace code search independently reports120 matching build files, including nested server/build.kts.
Inferred: opening and independently validating157+ PRs with serialized full suites cannot fit this brief's80-minute window. This is not a transitive-only fleet: the listed build files explicitly name libp2p coordinates. Asked the user whether to prioritize published artifact+UrlProtocol/UrlResolver or publication+fleet inventory. Continue already authorized publication and the two known consumer items while awaiting reply; do not mark fleet work done.
Observed: UrlProtocol has thousands of test-only direct annotations, UrlResolver about3300. Consumer workers are updating active test annotations along with production pins so targeted/full runs use the newly published artifact; explicitly frozen compatibility fixtures remain unchanged.

## Progress 16:11 UTC
- Publication build has progressed to compileKotlin and Dokka. Generated POM has exactly community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58 with the full transitive dependency list.
- Two thread dumps show different executing Gradle setup/resolution stacks: evidence of progress, not a proven deadlock. No JVM settings changed.
- Independent pin inventory includes both old io.libp2p coordinates and fork coordinates. A second-pass scan resolves deadline/TLS misses and includes indexed nested build files. Scope question remains pending.
- No new behavior is being implemented: regression tests already merged in 5cccc7a3 are the upstream behavior guards; consumer test annotation pin changes exercise the released assembly.

## Inventory completion
Second-pass default-branch scan: 162 direct-pin repositories /162 build files,20 URL-only consumers in scanned files,0 unresolved requests. Detailed evidence follows; arbitrary test-only/nested files not indexed may contain additional pins, so162 is a confirmed lower bound rather than an unsupported exhaustive claim. No transitive-only consumer was changed.
# PB114 consumer inventory

Fresh default-branch root build files across773 repositories, supplemented with indexed nested build files. Does not establish absence of test-only pins in arbitrary nested files.

## Direct pins

- [AForce2 — build.kts](https://github.com/CodexCoder21Organization/AForce2/blob/main/build.kts)
  - Line101: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9", false),`
- [AForce2GameCli — build.kts](https://github.com/CodexCoder21Organization/AForce2GameCli/blob/main/build.kts)
  - Line57: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [AForce2GameServiceServer — build.kts](https://github.com/CodexCoder21Organization/AForce2GameServiceServer/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [AiCliHostSupervisorDaemonServiceServer — build.kts](https://github.com/CodexCoder21Organization/AiCliHostSupervisorDaemonServiceServer/blob/main/build.kts)
  - Line45: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-52"),`
- [AiCliHostSupervisorDaemonWui — build.kts](https://github.com/CodexCoder21Organization/AiCliHostSupervisorDaemonWui/blob/main/build.kts)
  - Line61: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [AiCliSupervisorManagerServiceServer — build.kts](https://github.com/CodexCoder21Organization/AiCliSupervisorManagerServiceServer/blob/main/build.kts)
  - Line112: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:$libp2pVersion"),`
- [AiCliSupervisorManagerWui — build.kts](https://github.com/CodexCoder21Organization/AiCliSupervisorManagerWui/blob/main/build.kts)
  - Line109: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:$libp2pVersion"),`
  - Line559: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:$libp2pVersion"),`
- [BlobstoreCli — build.kts](https://github.com/CodexCoder21Organization/BlobstoreCli/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [BlobstoreHealthCheck — build.kts](https://github.com/CodexCoder21Organization/BlobstoreHealthCheck/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [BlobstoreServiceServer — build.kts](https://github.com/CodexCoder21Organization/BlobstoreServiceServer/blob/main/build.kts)
  - Line41: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [BuildTestCli — build.kts](https://github.com/CodexCoder21Organization/BuildTestCli/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [BuildTestEmbedded — build.kts](https://github.com/CodexCoder21Organization/BuildTestEmbedded/blob/main/build.kts)
  - Line84: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-52"),`
- [BuildTestRunner — build.kts](https://github.com/CodexCoder21Organization/BuildTestRunner/blob/main/build.kts)
  - Line36: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [BuildTestRunnerAgentCli — build.kts](https://github.com/CodexCoder21Organization/BuildTestRunnerAgentCli/blob/main/build.kts)
  - Line37: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [BuildTestRunnerAgentServiceServer — build.kts](https://github.com/CodexCoder21Organization/BuildTestRunnerAgentServiceServer/blob/main/build.kts)
  - Line39: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [BuildTestServerService — build.kts](https://github.com/CodexCoder21Organization/BuildTestServerService/blob/main/build.kts)
  - Line521: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-32"),`
- [BuildTestWui — build.kts](https://github.com/CodexCoder21Organization/BuildTestWui/blob/main/build.kts)
  - Line234: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [CivitDownloaderCli — build.kts](https://github.com/CodexCoder21Organization/CivitDownloaderCli/blob/main/build.kts)
  - Line38: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [CivitDownloaderHealthCheck — build.kts](https://github.com/CodexCoder21Organization/CivitDownloaderHealthCheck/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [CivitDownloaderServiceServer — build.kts](https://github.com/CodexCoder21Organization/CivitDownloaderServiceServer/blob/main/build.kts)
  - Line29: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [CloudRunCli — build.kts](https://github.com/CodexCoder21Organization/CloudRunCli/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [CloudRunServiceServer — build.kts](https://github.com/CodexCoder21Organization/CloudRunServiceServer/blob/main/build.kts)
  - Line22: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [CockroachDbCli — build.kts](https://github.com/CodexCoder21Organization/CockroachDbCli/blob/main/build.kts)
  - Line37: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [CockroachDbHealthCheck — build.kts](https://github.com/CodexCoder21Organization/CockroachDbHealthCheck/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [CockroachDbServiceServer — build.kts](https://github.com/CodexCoder21Organization/CockroachDbServiceServer/blob/main/build.kts)
  - Line44: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [ContainerNursery — build.kts](https://github.com/CodexCoder21Organization/ContainerNursery/blob/main/build.kts)
  - Line369: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [DaytonaSandboxCli — build.kts](https://github.com/CodexCoder21Organization/DaytonaSandboxCli/blob/main/build.kts)
  - Line29: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DaytonaSandboxServiceServer — build.kts](https://github.com/CodexCoder21Organization/DaytonaSandboxServiceServer/blob/main/build.kts)
  - Line20: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [DependabotCli — build.kts](https://github.com/CodexCoder21Organization/DependabotCli/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DependabotRefreshCallback — build.kts](https://github.com/CodexCoder21Organization/DependabotRefreshCallback/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DependabotServerService — build.kts](https://github.com/CodexCoder21Organization/DependabotServerService/blob/main/build.kts)
  - Line34: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [DependabotWui — build.kts](https://github.com/CodexCoder21Organization/DependabotWui/blob/main/build.kts)
  - Line46: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [DigitalOceanDropletCli — build.kts](https://github.com/CodexCoder21Organization/DigitalOceanDropletCli/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DigitalOceanDropletServiceServer — build.kts](https://github.com/CodexCoder21Organization/DigitalOceanDropletServiceServer/blob/main/build.kts)
  - Line79: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-32"),`
- [DockerBuildImageServiceCli — build.kts](https://github.com/CodexCoder21Organization/DockerBuildImageServiceCli/blob/main/build.kts)
  - Line27: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DockerBuildImageServiceHealthCheck — build.kts](https://github.com/CodexCoder21Organization/DockerBuildImageServiceHealthCheck/blob/main/build.kts)
  - Line46: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DockerBuildImageServiceServer — build.kts](https://github.com/CodexCoder21Organization/DockerBuildImageServiceServer/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [DockerBuildImageServiceWui — build.kts](https://github.com/CodexCoder21Organization/DockerBuildImageServiceWui/blob/main/build.kts)
  - Line62: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [DockerRunCli — build.kts](https://github.com/CodexCoder21Organization/DockerRunCli/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [DockerRunHealthCheck — build.kts](https://github.com/CodexCoder21Organization/DockerRunHealthCheck/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [DockerRunServerService — build.kts](https://github.com/CodexCoder21Organization/DockerRunServerService/blob/main/build.kts)
  - Line23: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [DummyModelServiceServer — build.kts](https://github.com/CodexCoder21Organization/DummyModelServiceServer/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [EvergreenServiceServer — build.kts](https://github.com/CodexCoder21Organization/EvergreenServiceServer/blob/main/build.kts)
  - Line29: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [ExternalBrainWui — server/build.kts](https://github.com/CodexCoder21Organization/ExternalBrainWui/blob/main/server/build.kts)
  - Line53: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54", resolveTransitiveDependencies = false),`
- [FileRelationalFilesystemServiceServer — build.kts](https://github.com/CodexCoder21Organization/FileRelationalFilesystemServiceServer/blob/main/build.kts)
  - Line42: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [FiledropCli — build.kts](https://github.com/CodexCoder21Organization/FiledropCli/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [FiledropServiceServer — build.kts](https://github.com/CodexCoder21Organization/FiledropServiceServer/blob/main/build.kts)
  - Line37: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-53"),`
- [FiledropWui — build.kts](https://github.com/CodexCoder21Organization/FiledropWui/blob/main/build.kts)
  - Line49: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [GitHubMarkdownService — build.kts](https://github.com/CodexCoder21Organization/GitHubMarkdownService/blob/main/build.kts)
  - Line18: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [GitProjectAutoUpgraderCli — build.kts](https://github.com/CodexCoder21Organization/GitProjectAutoUpgraderCli/blob/main/build.kts)
  - Line45: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [GitProjectAutoUpgraderEmbedded — build.kts](https://github.com/CodexCoder21Organization/GitProjectAutoUpgraderEmbedded/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [GitProjectHealthRefreshCallback — build.kts](https://github.com/CodexCoder21Organization/GitProjectHealthRefreshCallback/blob/main/build.kts)
  - Line26: `MavenPrebuilt("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [GitProjectHealthServiceCli — build.kts](https://github.com/CodexCoder21Organization/GitProjectHealthServiceCli/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [GitProjectHealthServiceServer — build.kts](https://github.com/CodexCoder21Organization/GitProjectHealthServiceServer/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-53"),`
- [GitProjectHealthServiceWui — build.kts](https://github.com/CodexCoder21Organization/GitProjectHealthServiceWui/blob/main/build.kts)
  - Line50: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-53"),`
- [GithubProxyCli — build.kts](https://github.com/CodexCoder21Organization/GithubProxyCli/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-18"),`
- [GithubProxyServerService — build.kts](https://github.com/CodexCoder21Organization/GithubProxyServerService/blob/main/build.kts)
  - Line41: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-52"),`
- [GithubProxyWui — build.kts](https://github.com/CodexCoder21Organization/GithubProxyWui/blob/main/build.kts)
  - Line57: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [GithubWatchmanCli — build.kts](https://github.com/CodexCoder21Organization/GithubWatchmanCli/blob/main/build.kts)
  - Line19: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [GithubWatchmanIntegrationServer — build.kts](https://github.com/CodexCoder21Organization/GithubWatchmanIntegrationServer/blob/main/build.kts)
  - Line44: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-52"),`
- [GithubWatchmanServiceServer — build.kts](https://github.com/CodexCoder21Organization/GithubWatchmanServiceServer/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-52"),`
- [GithubWatchmanWui — build.kts](https://github.com/CodexCoder21Organization/GithubWatchmanWui/blob/main/build.kts)
  - Line36: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [GrokImageModelServiceServer — build.kts](https://github.com/CodexCoder21Organization/GrokImageModelServiceServer/blob/main/build.kts)
  - Line29: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [HandoffCli — build.kts](https://github.com/CodexCoder21Organization/HandoffCli/blob/main/build.kts)
  - Line43: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [HandoffGitMirrorHealthCheck — build.kts](https://github.com/CodexCoder21Organization/HandoffGitMirrorHealthCheck/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [HandoffServiceServer — build.kts](https://github.com/CodexCoder21Organization/HandoffServiceServer/blob/main/build.kts)
  - Line55: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [HandoffWui — build.kts](https://github.com/CodexCoder21Organization/HandoffWui/blob/main/build.kts)
  - Line125: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-52"),`
  - Line418: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-27"),`
  - Line446: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-41"),`
  - Line570: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-41"),`
- [HardwareControlFabricApi — build.kts](https://github.com/CodexCoder21Organization/HardwareControlFabricApi/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [HardwareControlFabricDaemon — build.kts](https://github.com/CodexCoder21Organization/HardwareControlFabricDaemon/blob/main/build.kts)
  - Line113: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-57"),`
- [HardwareControlFabricServiceServer — build.kts](https://github.com/CodexCoder21Organization/HardwareControlFabricServiceServer/blob/main/build.kts)
  - Line21: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [HardwareControlFabricWui — build.kts](https://github.com/CodexCoder21Organization/HardwareControlFabricWui/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [HardwareControlFabricWuiHealthCheck — build.kts](https://github.com/CodexCoder21Organization/HardwareControlFabricWuiHealthCheck/blob/main/build.kts)
  - Line21: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [HelloWorldCLI — build.kts](https://github.com/CodexCoder21Organization/HelloWorldCLI/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [HelloWorldHealthCheck — build.kts](https://github.com/CodexCoder21Organization/HelloWorldHealthCheck/blob/add-health-check/build.kts)
  - Line50: `MavenPrebuilt("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [KTestServiceCli — build.kts](https://github.com/CodexCoder21Organization/KTestServiceCli/blob/main/build.kts)
  - Line37: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [KTestServiceServer — build.kts](https://github.com/CodexCoder21Organization/KTestServiceServer/blob/main/build.kts)
  - Line37: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [KTestServiceWui — build.kts](https://github.com/CodexCoder21Organization/KTestServiceWui/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [KompileRemoteBuildServiceServer — build.kts](https://github.com/CodexCoder21Organization/KompileRemoteBuildServiceServer/blob/main/build.kts)
  - Line42: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-57"),`
- [KompileRemoteBuildWui — build.kts](https://github.com/CodexCoder21Organization/KompileRemoteBuildWui/blob/main/build.kts)
  - Line43: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [LambdaServer — build.kts](https://github.com/CodexCoder21Organization/LambdaServer/blob/main/build.kts)
  - Line136: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [LambdaServerApiClientImplementation — build.kts](https://github.com/CodexCoder21Organization/LambdaServerApiClientImplementation/blob/main/build.kts)
  - Line44: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [LambdaServerCli — build.kts](https://github.com/CodexCoder21Organization/LambdaServerCli/blob/main/build.kts)
  - Line21: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [LambdaServerWui — build.kts](https://github.com/CodexCoder21Organization/LambdaServerWui/blob/main/build.kts)
  - Line40: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [LambdaStore — build.kts](https://github.com/CodexCoder21Organization/LambdaStore/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [LambdaStoreApiClientImplementation — build.kts](https://github.com/CodexCoder21Organization/LambdaStoreApiClientImplementation/blob/main/build.kts)
  - Line25: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [LayoutServiceServer — build.kts](https://github.com/CodexCoder21Organization/LayoutServiceServer/blob/main/build.kts)
  - Line21: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [Libp2pRelayService — build.gradle.kts](https://github.com/CodexCoder21Organization/Libp2pRelayService/blob/main/build.gradle.kts)
  - Line35: `implementation("io.libp2p:jvm-libp2p:1.2.2-RELEASE")`
- [LosslessCutServiceServer — build.kts](https://github.com/CodexCoder21Organization/LosslessCutServiceServer/blob/master/build.kts)
  - Line36: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [LosslessCutWui — build.kts](https://github.com/CodexCoder21Organization/LosslessCutWui/blob/master/build.kts)
  - Line51: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [MutableMarkdownCli — build.kts](https://github.com/CodexCoder21Organization/MutableMarkdownCli/blob/main/build.kts)
  - Line36: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [MutableMarkdownServiceServer — build.kts](https://github.com/CodexCoder21Organization/MutableMarkdownServiceServer/blob/main/build.kts)
  - Line22: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [MyLittleAgiServiceServer — build.kts](https://github.com/CodexCoder21Organization/MyLittleAgiServiceServer/blob/main/build.kts)
  - Line19: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [MyLittleAgiWui — build.kts](https://github.com/CodexCoder21Organization/MyLittleAgiWui/blob/main/build.kts)
  - Line35: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [NamecheapProxyCli — build.kts](https://github.com/CodexCoder21Organization/NamecheapProxyCli/blob/main/build.kts)
  - Line27: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [NamecheapProxyHealthCheck — build.kts](https://github.com/CodexCoder21Organization/NamecheapProxyHealthCheck/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [NamecheapProxyServerService — build.kts](https://github.com/CodexCoder21Organization/NamecheapProxyServerService/blob/main/build.kts)
  - Line45: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [NetLabCLI — build.kts](https://github.com/CodexCoder21Organization/NetLabCLI/blob/main/build.kts)
  - Line53: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [NetLabManagerHealthCheck — build.kts](https://github.com/CodexCoder21Organization/NetLabManagerHealthCheck/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [NetLabManagerServer — build.kts](https://github.com/CodexCoder21Organization/NetLabManagerServer/blob/main/build.kts)
  - Line44: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [NetLabTestHarness — build.kts](https://github.com/CodexCoder21Organization/NetLabTestHarness/blob/main/build.kts)
  - Line147: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-6"),`
- [NetLabWorkerServer — build.kts](https://github.com/CodexCoder21Organization/NetLabWorkerServer/blob/main/build.kts)
  - Line41: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
  - Line42: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [NetlabRelayTestApp — build.kts](https://github.com/CodexCoder21Organization/NetlabRelayTestApp/blob/master/build.kts)
  - Line19: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-5"),`
- [PerformanceTestServerService — build.kts](https://github.com/CodexCoder21Organization/PerformanceTestServerService/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-53"),`
- [PerformanceTestWui — build.kts](https://github.com/CodexCoder21Organization/PerformanceTestWui/blob/main/build.kts)
  - Line32: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-41"),`
- [PhotoGenerationManagerCli — build.kts](https://github.com/CodexCoder21Organization/PhotoGenerationManagerCli/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [PhotoGenerationManagerServiceServer — build.kts](https://github.com/CodexCoder21Organization/PhotoGenerationManagerServiceServer/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [PhotoGenerationManagerWui — build.kts](https://github.com/CodexCoder21Organization/PhotoGenerationManagerWui/blob/main/build.kts)
  - Line43: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [PrDashboardRefreshCallback — build.kts](https://github.com/CodexCoder21Organization/PrDashboardRefreshCallback/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [PrDashboardServiceCli — build.kts](https://github.com/CodexCoder21Organization/PrDashboardServiceCli/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [PrDashboardServiceServer — build.kts](https://github.com/CodexCoder21Organization/PrDashboardServiceServer/blob/main/build.kts)
  - Line34: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [PrDashboardServiceWui — build.kts](https://github.com/CodexCoder21Organization/PrDashboardServiceWui/blob/main/build.kts)
  - Line45: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [ProductionHealthServiceCli — build.kts](https://github.com/CodexCoder21Organization/ProductionHealthServiceCli/blob/main/build.kts)
  - Line44: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [ProductionHealthServiceServer — build.kts](https://github.com/CodexCoder21Organization/ProductionHealthServiceServer/blob/main/build.kts)
  - Line90: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [ProductionHealthServiceWui — build.kts](https://github.com/CodexCoder21Organization/ProductionHealthServiceWui/blob/main/build.kts)
  - Line54: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [RealtimeClockServerService — build.kts](https://github.com/CodexCoder21Organization/RealtimeClockServerService/blob/main/build.kts)
  - Line16: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [ScreenshotTestServerService — build.kts](https://github.com/CodexCoder21Organization/ScreenshotTestServerService/blob/main/build.kts)
  - Line48: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-27"),`
- [ScreenshotTestWui — build.kts](https://github.com/CodexCoder21Organization/ScreenshotTestWui/blob/main/build.kts)
  - Line63: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-57"),`
- [SearchableBucketCli — build.kts](https://github.com/CodexCoder21Organization/SearchableBucketCli/blob/main/build.kts)
  - Line47: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [SearchableBucketHealthCheck — build.kts](https://github.com/CodexCoder21Organization/SearchableBucketHealthCheck/blob/main/build.kts)
  - Line34: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [SearchableBucketServiceServer — build.kts](https://github.com/CodexCoder21Organization/SearchableBucketServiceServer/blob/main/build.kts)
  - Line34: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [ServiceAtlasServiceServer — build.kts](https://github.com/CodexCoder21Organization/ServiceAtlasServiceServer/blob/main/build.kts)
  - Line43: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [ServiceAtlasWui — build.kts](https://github.com/CodexCoder21Organization/ServiceAtlasWui/blob/main/build.kts)
  - Line64: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-19"),`
- [SimpleDemoCLI — build.kts](https://github.com/CodexCoder21Organization/SimpleDemoCLI/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [SimpleDemoCliHealthCheck — build.kts](https://github.com/CodexCoder21Organization/SimpleDemoCliHealthCheck/blob/main/build.kts)
  - Line31: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [SimpleFileSystemHealthCheck — build.kts](https://github.com/CodexCoder21Organization/SimpleFileSystemHealthCheck/blob/main/build.kts)
  - Line40: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [SimpleFileSystemServiceCli — build.kts](https://github.com/CodexCoder21Organization/SimpleFileSystemServiceCli/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [SimpleFileSystemServiceServer — build.kts](https://github.com/CodexCoder21Organization/SimpleFileSystemServiceServer/blob/main/build.kts)
  - Line36: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [SnipdDownloaderCli — build.kts](https://github.com/CodexCoder21Organization/SnipdDownloaderCli/blob/main/build.kts)
  - Line24: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [SnipdDownloaderServiceServer — build.kts](https://github.com/CodexCoder21Organization/SnipdDownloaderServiceServer/blob/main/build.kts)
  - Line22: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [SnipdDownloaderWui — build.kts](https://github.com/CodexCoder21Organization/SnipdDownloaderWui/blob/main/build.kts)
  - Line41: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [StreamDemoCli — build.kts](https://github.com/CodexCoder21Organization/StreamDemoCli/blob/main/build.kts)
  - Line26: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [StreamDemoServerService — build.kts](https://github.com/CodexCoder21Organization/StreamDemoServerService/blob/add-streamdemo-server/build.kts)
  - Line19: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [TemplateCli — build.kts](https://github.com/CodexCoder21Organization/TemplateCli/blob/main/build.kts)
  - Line45: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-27"),`
- [TemplateServiceServer — build.kts](https://github.com/CodexCoder21Organization/TemplateServiceServer/blob/main/build.kts)
  - Line18: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-27"),`
- [TinySiteCli — build.kts](https://github.com/CodexCoder21Organization/TinySiteCli/blob/main/build.kts)
  - Line37: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-32"),`
- [TinySiteWui — build.kts](https://github.com/CodexCoder21Organization/TinySiteWui/blob/main/build.kts)
  - Line47: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [TodoAppGraphModeWui — server/build.kts](https://github.com/CodexCoder21Organization/TodoAppGraphModeWui/blob/main/server/build.kts)
  - Line34: `MavenPrebuilt("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [TodoGraphAppApiServer — build.kts](https://github.com/CodexCoder21Organization/TodoGraphAppApiServer/blob/main/build.kts)
  - Line17: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [TodoListCLI — build.kts](https://github.com/CodexCoder21Organization/TodoListCLI/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [TodoListCliHealthCheck — build.kts](https://github.com/CodexCoder21Organization/TodoListCliHealthCheck/blob/main/build.kts)
  - Line34: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [UrlHelloWorldService — build.kts](https://github.com/CodexCoder21Organization/UrlHelloWorldService/blob/main/build.kts)
  - Line23: `MavenPrebuilt2("foundation.url:resolver:0.0.600"), // fleet dep refresh: relay reply-forwarding awaited-reply drop fix (#329) + jvm-libp2p snapshot-9 (#330)`
  - Line30: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [UrlNetworkHealthCli — build.kts](https://github.com/CodexCoder21Organization/UrlNetworkHealthCli/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [UrlNetworkHealthEmbedded — build.kts](https://github.com/CodexCoder21Organization/UrlNetworkHealthEmbedded/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [UrlProtocol — build.kts](https://github.com/CodexCoder21Organization/UrlProtocol/blob/main/build.kts)
  - Line58: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54"),`
- [UrlResolver — build.kts](https://github.com/CodexCoder21Organization/UrlResolver/blob/main/build.kts)
  - Line464: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-57"),`
- [UrlResolverTestApp — build.kts](https://github.com/CodexCoder21Organization/UrlResolverTestApp/blob/main/build.kts)
  - Line53: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [UrlSimpleDemoService — build.kts](https://github.com/CodexCoder21Organization/UrlSimpleDemoService/blob/main/build.kts)
  - Line21: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-9"),`
- [W3CoinHubServiceServer — build.kts](https://github.com/CodexCoder21Organization/W3CoinHubServiceServer/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [W3WalletInstallerWebsite — build.kts](https://github.com/CodexCoder21Organization/W3WalletInstallerWebsite/blob/main/build.kts)
  - Line40: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-25"),`
- [W3WalletJvmServerSideCoinCollectorDemo — build.kts](https://github.com/CodexCoder21Organization/W3WalletJvmServerSideCoinCollectorDemo/blob/main/build.kts)
  - Line80: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-10"),`
- [W3WalletPmsServiceServer — build.kts](https://github.com/CodexCoder21Organization/W3WalletPmsServiceServer/blob/main/build.kts)
  - Line28: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [WebCronApiServer — build.kts](https://github.com/CodexCoder21Organization/WebCronApiServer/blob/main/build.kts)
  - Line56: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-57"),`
- [WebCronCli — build.kts](https://github.com/CodexCoder21Organization/WebCronCli/blob/main/build.kts)
  - Line36: `MavenPrebuilt2("io.libp2p:jvm-libp2p:1.2.2-RELEASE"),`
- [WebCronWui — build.kts](https://github.com/CodexCoder21Organization/WebCronWui/blob/main/build.kts)
  - Line50: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [WebshotServerService — build.kts](https://github.com/CodexCoder21Organization/WebshotServerService/blob/main/build.kts)
  - Line44: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-53"),`
- [XaiProxyCli — build.kts](https://github.com/CodexCoder21Organization/XaiProxyCli/blob/main/build.kts)
  - Line39: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [XaiProxyServerService — build.kts](https://github.com/CodexCoder21Organization/XaiProxyServerService/blob/main/build.kts)
  - Line33: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-26"),`
- [demo-url-http-frontend-proxy — build.kts](https://github.com/CodexCoder21Organization/demo-url-http-frontend-proxy/blob/main/build.kts)
  - Line24: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [kompile-cli — build.kts](https://github.com/CodexCoder21Organization/kompile-cli/blob/main/build.kts)
  - Line302: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-32"),`
- [kotlin-build-ci — build.kts](https://github.com/CodexCoder21Organization/kotlin-build-ci/blob/main/build.kts)
  - Line191: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-53"),`
- [simple-demo-url-http-frontend-proxy — build.kts](https://github.com/CodexCoder21Organization/simple-demo-url-http-frontend-proxy/blob/main/build.kts)
  - Line21: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-4"),`
- [url-network-health — build.kts](https://github.com/CodexCoder21Organization/url-network-health/blob/main/build.kts)
  - Line52: `MavenPrebuilt2("community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-18"),`

## URL consumers without a direct pin in scanned build files

- https://github.com/CodexCoder21Organization/AiCliSupervisorManagerEmbedded (build.kts)
- https://github.com/CodexCoder21Organization/AlgebraicEffectsV1-runtime (build.kts)
- https://github.com/CodexCoder21Organization/CockroachDbWui (build.kts)
- https://github.com/CodexCoder21Organization/ContainerNurseryProductionRemoteRestartCli (build.kts)
- https://github.com/CodexCoder21Organization/CqrsObservableExample (build.kts)
- https://github.com/CodexCoder21Organization/DigitalOceanDropletWui (build.kts)
- https://github.com/CodexCoder21Organization/FileRelationalFilesystemCli (build.kts)
- https://github.com/CodexCoder21Organization/FileRelationalFilesystemExplorerGui (build.kts)
- https://github.com/CodexCoder21Organization/FileRelationalFilesystemExplorerWui (build.kts)
- https://github.com/CodexCoder21Organization/FiledropEmbedded (build.kts)
- https://github.com/CodexCoder21Organization/HandoffEmbedded (build.kts)
- https://github.com/CodexCoder21Organization/HardwareControlFabricEmbedded (build.kts)
- https://github.com/CodexCoder21Organization/KompileRemoteBuildEmbedded (build.kts)
- https://github.com/CodexCoder21Organization/LambdaServerHealthCheck (build.kts)
- https://github.com/CodexCoder21Organization/NamecheapProxyWui (build.kts)
- https://github.com/CodexCoder21Organization/SearchableBucketWui (build.kts)
- https://github.com/CodexCoder21Organization/SimpleFileSystemServiceWui (build.kts)
- https://github.com/CodexCoder21Organization/TodoListServiceServer (build.kts)
- https://github.com/CodexCoder21Organization/UrlServiceBridgeStub (build.kts)
- https://github.com/CodexCoder21Organization/WebshotEmbedded (build.kts)

## Requests still unresolved


## Progress 16:14 UTC
- Public POM probes for every snapshot1–58:1–55 and57 return200;56 and58 return404; no probe errors. Evidence PB114-version-probes.json.
- Remote source checkpoint SHA verified against git ls-remote:5cccc7a3ec01939e4e96759a0542bc24d22e685e.
- Fresh REST all-state PR query found no existing PR for pb114-stackless-close in either consumer, avoiding pushes to previously merged PRs.
- Complete inventory copied into this findings file, including20 URL-only consumers left unchanged. This remains a lower bound for arbitrary nested/test-only pins.
- Consumer scope question unanswered. Work continues on publication and two existing consumer items; the remaining160 direct-pin repositories are outstanding, not marked complete or treated as transitive.

## Build deadline 16:18 UTC
The documented publishToMavenLocal command ended124 at its25-minute outer execution deadline. Generated POM and sources exist; no main JAR yet, so nothing was uploaded. It was executing compileKotlin and Dokka when stopped. Two owned workers outlived Gradle's shutdown; sent TERM to exact known PIDs1880195/1880232. No timeout/heap/GC/test constraint raised.
Next attempt builds only :libp2p:jar and :libp2p:generatePomFileForMavenJavaPublication, the two files FORK.md stages for HTTP publishing. This omits ancillary source/Javadoc packaging, not tests or assertions; same exact source commit and external version-only init script. Fresh20-minute outer deadline. If this cannot finish, report publication incomplete rather than substitute an old artifact.
- UrlResolver checkpoint: https://github.com/CodexCoder21Organization/UrlResolver/tree/wip/pb114-stackless-close at https://github.com/CodexCoder21Organization/UrlResolver/commit/eac9ac7d1eb38b903602f0be0ac227a3743fba40 .

## Durable evidence checkpoint 16:20 UTC
- Inventory and release preparation: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence at https://github.com/CodexCoder21Organization/jvm-libp2p/commit/2829f3a7a278662930dcd76bdc8fba20bb5b8d45 . This evidence-only branch includes handoff-artifacts/PB114 and is not the publication source. Producer build checkout stays exactly5cccc7a3 with no tracked edits.
- UrlResolver final branch https://github.com/CodexCoder21Organization/UrlResolver/tree/pb114-stackless-close at eac9ac7d1eb38b903602f0be0ac227a3743fba40.
- UrlProtocol final branch https://github.com/CodexCoder21Organization/UrlProtocol/tree/pb114-stackless-close at2040356195aa2f1ec5a75c11ba693c680c6b951b (fresh main rebase included six added test pins).
- Handoff CLI health returned OK/exit0. Handoff skill and canonical handoffs/README.md (98lines) read in full in case the unresolved fleet scope needs transfer.
- Exact stopped worker PIDs1880195 and1880232 confirmed exited. No lingering workers from the timed-out first build.

## Handoff checkpoint 16:28 UTC
Created via create-handoff skill: url://handoff/handoffs/hf-2026-12-12-finish-jvm-libp2p-publication-and-direct-consumer-pin-prs
WUI: https://www.handoff.wasmserver.com/handoffs/hf-2026-12-12-finish-jvm-libp2p-publication-and-direct-consumer-pin-prs
The handoff records the full mission,162 direct-pin inventory, two prepared branches, exact source/version preparation and explicit uncompleted review/testing/fleet items. It will be updated with publication and test outcomes before the deadline.

## Publication blocked 16:42 UTC
- The smaller main-JAR/POM Gradle attempt also reached its20-minute outer deadline and ended137 after forced cleanup. It remained in :libp2p:compileKotlin; zero main Kotlin class files were generated, and no main JAR exists. No artifact was uploaded.
- The first attempt ended124 at25minutes; the second ended137 at20minutes. These are build attempts, not red regression-test runs: no test executed and no XML attempt evidence exists.
- Compiler dump shows Kotlin source analysis. Local cgroup counter has17 accumulated OOM kills, but no before/after baseline ties any kill to this task; do not state it as the proven cause. No heap/GC/limit/timeout settings were changed.
- Consumer test attempts: UrlProtocol0, UrlResolver0. Full-suite attempts0; no test was skipped or relaxed. Tests could not resolve the requested new artifact because publication did not complete.
- Consumer PRs: none. The prepared branches remain pushed; opening a supposedly verified pin PR against an unpublished artifact would misstate readiness.
- Both full manual changed-file reviews remain incomplete. Parent's independent whole-file replacement check passed all3209 UrlResolver test files; the UrlProtocol parent pass hit its3-minute deadline. Workers' mechanical checks passed, with the manual review limitation retained.
- Handoff create succeeded, but subsequent2-minute claim and status-report commands ended137 without output. The handoff exists but those claim/report updates are unconfirmed. Stop build workers, then update the handoff with this final state.

## Final documented-runtime experiment 16:44 UTC
The fork's FORK.md native verification uses JDK11. The two local build attempts used JDK21. With24minutes still available under the original deadline, try the canonical JDK11 runtime for the same exact-source main-JAR/POM Gradle command. This is a build-runtime experiment, not a proven diagnosis. No heap/GC/test settings change; a fresh shorter16-minute outer deadline leaves time to publish/verify if it finishes. JDK download/setup has its own3-minute deadline. Do not claim publication if this attempt also fails.
- Canonical-runtime experiment started16:45 with Temurin11.0.33.1 and the existing project JVM settings. Main-JAR/POM Gradle command has16-minute outer deadline, ending17:01, within the original17:08 task limit. Producer HEAD remains5cccc7a3.

## Independent diff audit 16:47 UTC
The parent independently checked every changed Kotlin-script hunk against exact allowed literal substitutions. UrlResolver3212hunks passed. UrlProtocol4017hunks contain only direct-coordinate substitutions and four exact expected-version/diagnostic literals in the two native runtime-JAR tests; the initial audit flagged those two diagnostic sentences for manual inspection, which confirmed that the original assertion and full descriptive message remain equally strict. No test-body logic, limits, payloads, iterations, assertions or error semantics changed. This is a complete diff audit, not a claim to have manually read every unchanged test body.

## Diff verification complete 16:48 UTC
Both independent patch audits pass: UrlProtocol4017hunks and UrlResolver3212hunks are exclusively the intended direct-coordinate substitutions and four exact runtime-version/diagnostic strings in the two UrlProtocol native gate tests. All original assertion operators and test constraints remain unchanged. Parent proof JSON files contain no exceptions.
The outer build deadlines are agent-selected process budgets, not compiler assertion failures. No source compilation error has been reported; the two JDK21 attempts were interrupted before class generation. Do not describe them as failing regression tests or as a proven compiler defect.

## JDK11 compiler-tool error 16:53 UTC
The canonical-runtime attempt reported `java.lang.RuntimeException: Could not connect to Kotlin compile daemon`. Gradle selected its existing `Compile without Kotlin daemon` path automatically; no build file or JVM option was changed to enable this. The complete stack trace follows (both log occurrences are preserved in PB114-gradle-jdk11.log). This is not a regression-test failure and its cause has not been proven.

```text
e: Daemon compilation failed: Could not connect to Kotlin compile daemon
java.lang.RuntimeException: Could not connect to Kotlin compile daemon
	at org.jetbrains.kotlin.compilerRunner.GradleKotlinCompilerWork.compileWithDaemon(GradleKotlinCompilerWork.kt:218)
	at org.jetbrains.kotlin.compilerRunner.GradleKotlinCompilerWork.compileWithDaemonOrFallbackImpl(GradleKotlinCompilerWork.kt:175)
	at org.jetbrains.kotlin.compilerRunner.GradleKotlinCompilerWork.run(GradleKotlinCompilerWork.kt:135)
	at org.jetbrains.kotlin.compilerRunner.GradleCompilerRunnerWithWorkers$GradleKotlinCompilerWorkAction.execute(GradleCompilerRunnerWithWorkers.kt:73)
	at org.gradle.workers.internal.DefaultWorkerServer.execute(DefaultWorkerServer.java:63)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1$1.create(NoIsolationWorkerFactory.java:66)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1$1.create(NoIsolationWorkerFactory.java:62)
	at org.gradle.internal.classloader.ClassLoaderUtils.executeInClassloader(ClassLoaderUtils.java:100)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1.lambda$execute$0(NoIsolationWorkerFactory.java:62)
	at org.gradle.workers.internal.AbstractWorker$1.call(AbstractWorker.java:44)
	at org.gradle.workers.internal.AbstractWorker$1.call(AbstractWorker.java:41)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$CallableBuildOperationWorker.execute(DefaultBuildOperationRunner.java:210)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$CallableBuildOperationWorker.execute(DefaultBuildOperationRunner.java:205)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$2.execute(DefaultBuildOperationRunner.java:67)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$2.execute(DefaultBuildOperationRunner.java:60)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.execute(DefaultBuildOperationRunner.java:167)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.execute(DefaultBuildOperationRunner.java:60)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.call(DefaultBuildOperationRunner.java:54)
	at org.gradle.workers.internal.AbstractWorker.executeWrappedInBuildOperation(AbstractWorker.java:41)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1.execute(NoIsolationWorkerFactory.java:59)
	at org.gradle.workers.internal.DefaultWorkerExecutor.lambda$submitWork$0(DefaultWorkerExecutor.java:174)
	at java.base/java.util.concurrent.FutureTask.run(FutureTask.java:264)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.runExecution(DefaultConditionalExecutionQueue.java:194)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.access$700(DefaultConditionalExecutionQueue.java:127)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner$1.run(DefaultConditionalExecutionQueue.java:169)
	at org.gradle.internal.Factories$1.create(Factories.java:31)
	at org.gradle.internal.work.DefaultWorkerLeaseService.withLocks(DefaultWorkerLeaseService.java:263)
	at org.gradle.internal.work.DefaultWorkerLeaseService.runAsWorkerThread(DefaultWorkerLeaseService.java:127)
	at org.gradle.internal.work.DefaultWorkerLeaseService.runAsWorkerThread(DefaultWorkerLeaseService.java:132)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.runBatch(DefaultConditionalExecutionQueue.java:164)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.run(DefaultConditionalExecutionQueue.java:133)
	at java.base/java.util.concurrent.Executors$RunnableAdapter.call(Executors.java:515)
	at java.base/java.util.concurrent.FutureTask.run(FutureTask.java:264)
	at org.gradle.internal.concurrent.ExecutorPolicy$CatchAndRecordFailures.onExecute(ExecutorPolicy.java:64)
	at org.gradle.internal.concurrent.AbstractManagedExecutor$1.run(AbstractManagedExecutor.java:48)
	at java.base/java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1128)
	at java.base/java.util.concurrent.ThreadPoolExecutor$Worker.run(ThreadPoolExecutor.java:628)
	at java.base/java.lang.Thread.run(Thread.java:829)

```
- Native Coursier2.1.27 downloaded and verified in out/PB114-cs. Existing coursier/cs launchers are Java bootstrap executables; native launcher avoids that extra startup while preserving application JVM defaults.

## Final outcome 17:02 UTC — NOT COMPLETE
Published version: NONE. Snapshot58 is an unused candidate, not a released artifact.

The final JDK11 build ended137 at its16-minute outer process deadline, after the daemon-connect error and Gradle's existing non-daemon compilation path. No main JAR was produced. Build attempts:3 total (exit124,137,137). These are compiler/build attempts, not regression-test attempt counts. No upload was attempted and no credential failure was observed. Download/class verification could not run.

Consumer PRs: NONE. Prepared branches are committed and pushed:
- https://github.com/CodexCoder21Organization/UrlProtocol/tree/pb114-stackless-close at https://github.com/CodexCoder21Organization/UrlProtocol/commit/703c73c4aa0eaac4d1e9c9b5f68796780441f0c1 ; matching wip branch also pushed.
- https://github.com/CodexCoder21Organization/UrlResolver/tree/pb114-stackless-close at https://github.com/CodexCoder21Organization/UrlResolver/commit/eac9ac7d1eb38b903602f0be0ac227a3743fba40 ; matching wip branch also pushed.

Test results:0 runs for each consumer,0 full-suite runs; no PB114 test XML exists. Therefore XML red/green attempt counts are unavailable, not “all green.” Publication was the prerequisite for resolving the new test annotations. No test assertion, iteration, payload, timeout, size limit, heap or GC setting was weakened. No merge, enqueue or deployment occurred. Explicit gh calls:5; workers used0.

## Brief audit
- Fresh exact-source clone, required full reading, existing-version probes: DONE with the source/ref and POM probe evidence above.
- Build/publish/verify next version: NOT DONE; three bounded attempts ended before a main artifact existed. No published version or class comparison is claimed.
- Every direct-pin repository PR: NOT DONE. At least162 direct repositories identified; two branches prepared,160 other repositories untouched. This was surfaced early with a scope/time question; it was not silently reduced to two repositories. The original80-minute window is insufficient for the discovered fleet plus serialized full-suite checks.
- Consumer targeted/full tests and XML counts: NOT DONE;0 runs, no XML. No red or green test result is fabricated from build exits.
- Full manual review of every changed test file: NOT DONE; precise independent diff audits passed, but the distinct full-file manual requirement remains unmet.
- Findings/inventory and remote checkpoints: DONE. Handoff body and final report are being updated through the central service.

Next continuation must re-verify source and current published versions, diagnose/finish the bounded build without changing protected test/JVM constraints, then verify the published artifact before testing/opening the prepared consumer PRs. Rebase consumers on current origin/main before further builds or PR creation. Resolve the remaining fleet scope/time with the user. Do not blindly retry CI or publish an old artifact as this fix.

Final handoff body update succeeded. Final blocked-report upload and release were not confirmed before cleanup at the task deadline; use the final report preserved with the evidence. No status-upload success is claimed.

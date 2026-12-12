# Handoff: Finish the jvm-libp2p orderly-close publication and direct consumer pin PRs

Written 2026-12-12, while the publication build is running.

**RE-VERIFY: This is a write-time snapshot. Recheck published POM URLs, `git ls-remote` branch heads, PR state via GitHub, and the latest findings before acting. The original task has an 80-minute deadline ending 2026-12-12 17:08 UTC.**

## Design decisions in force

Original request: “Publish jvm-libp2p with the stackless orderly-close fix and open the consumer pin bumps.” The user requires publication from exactly `5cccc7a3ec01939e4e96759a0542bc24d22e685e`, verification of downloaded POM/JAR and class bytes, and one tested PR per direct consumer. “Do not bump transitive consumers beyond the direct pins; list them in the findings instead.”

“Never merge, enqueue or deploy; publishing is allowed only for step 1 of this brief.” Preserve all test limits, iterations, payloads, assertions, heap and GC settings; no reflection or mocks. Targeted tests first. One full-suite attempt per consumer from its pushed head, under the shared flock, stopped after at most 40 minutes; overall task deadline still applies. Never poll CI checks. At most eight gh calls across the task. Five have been used; the two consumer workers each reserve one for PR creation.

Checked against PHILOSOPHY.md (99 lines), architecture/TESTING.md (1086 lines), and CODE_REVIEW.md (240 lines), all read in full on 2026-12-12. Preserve upstream fixes at their owning layer, real isolated integration tests, and original test constraints. This session did not change library implementation code.

## Mission and findings

The user supplied production CPU profiles showing orderly one-shot stream close exception construction consuming 8–10% of libp2p I/O samples. The fix was merged in https://github.com/CodexCoder21Organization/jvm-libp2p/pull/114 as https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5cccc7a3ec01939e4e96759a0542bc24d22e685e . It creates a close cause only for pending writers instead of constructing one on every drained close. No production improvement has been measured by this session, and no deployment is authorized.

1. Fresh jvm-libp2p develop clone is exactly the fixed commit and has no tracked edits. README.md (587 lines) and FORK.md (138 lines) were read in full. The docs normally say to land a version bump first; that conflicts with the exact-source/no-merge brief. An external Gradle init script changes only project/publication version to snapshot-58, leaving the source commit untouched.
2. Every snapshot POM URL from 1–58 was probed: 1–55 and57 exist;56 and58 were unused. The last snapshot-58 probe at16:20 was404. Recheck before publishing; never overwrite an existing version.
3. The documented publishToMavenLocal command hit its25-minute outer deadline before producing a main JAR, while Kotlin compilation and Dokka were running. It uploaded nothing. Its two remaining owned workers were explicitly stopped and confirmed exited. A new20-minute command builds only `:libp2p:jar :libp2p:generatePomFileForMavenJavaPublication`, avoiding ancillary Javadoc/source packaging while producing exactly the two files the publishing step stages. This command started16:18 and must stop by16:38. Logs are outside the checkout.
4. The public publishing CLI0.0.6 is warmed and its help succeeds. No credential failure has been observed. Stage only main JAR and full dependency POM, then use the documented CLI HTTP upload. Do not publish Gradle .module metadata. A prepared download/hash/class comparison script exists locally; preserve it in the next evidence checkpoint.
5. A fresh default-branch root-build sweep across773 organization repos, supplemented by indexed nested build files, found162 explicit direct-pin repositories and20 URL consumers without a direct pin in scanned build files. No requests remain unresolved. Arbitrary nested/test-only pins may add more, so162 is a confirmed lower bound. The inventory is linked below. These are real direct declarations, not merely transitive users.
6. The fleet is much larger than the two starting repositories. The user was asked whether to prioritize publication plus UrlProtocol/UrlResolver or publication plus inventory; no reply has arrived. The original “every direct pin” requirement has not been silently dropped: the remaining160 repositories are still outstanding, and their tested PRs cannot all fit this task's remaining time under one full-suite lock.
7. UrlResolver and UrlProtocol pin changes are pushed on final branches. Workers read their entire README/build files and selected native stream/RPC tests. Literal/full-file normalization proofs establish that test-body logic is unchanged except explicit runtime-version assertions. The required manual full-file review across thousands of changed test files has NOT been completed; this is an explicit limitation, not a completed review claim. Neither consumer has run a test or opened a PR yet because snapshot-58 is not published.

## Relevant PRs / refs

No consumer PR exists at this snapshot. All-state REST PR queries for both final head branches returned empty at16:13.

| Repo | Branch | Verified remote SHA | PR | Contents / state |
|---|---|---|---|---|
| jvm-libp2p | https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-publish-snapshot58 |5cccc7a3ec01939e4e96759a0542bc24d22e685e|none|Exact unchanged publication source; build incomplete|
| jvm-libp2p | https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence |2829f3a7a278662930dcd76bdc8fba20bb5b8d45|none|Inventory, probes, findings, version init script; evidence only, not publication source|
| UrlResolver | https://github.com/CodexCoder21Organization/UrlResolver/tree/wip/pb114-stackless-close |eac9ac7d1eb38b903602f0be0ac227a3743fba40|none|Checkpoint;3211 changed files,3209 test annotations; no tests run|
| UrlResolver | https://github.com/CodexCoder21Organization/UrlResolver/tree/pb114-stackless-close |eac9ac7d1eb38b903602f0be0ac227a3743fba40|none|Final PR branch, same checkpoint|
| UrlProtocol | https://github.com/CodexCoder21Organization/UrlProtocol/tree/wip/pb114-stackless-close |2040356195aa2f1ec5a75c11ba693c680c6b951b|none|Earlier checkpoint before root legacy annotation migration|
| UrlProtocol | https://github.com/CodexCoder21Organization/UrlProtocol/tree/pb114-stackless-close |703c73c4aa0eaac4d1e9c9b5f68796780441f0c1|none|4016 changed files including README,4013 test pins, build pin, root integration pin and4 expected-version strings;596 explicit compatibility fixtures and transport32 preserved; no tests run|

Published or deployed by this effort: none at this snapshot. The fix itself is merged to develop; the release number is set externally because the merged source still declares snapshot-57.

Inventory: https://github.com/CodexCoder21Organization/jvm-libp2p/blob/wip/pb114-release-evidence/handoff-artifacts/PB114/PB114-consumer-inventory.md . Probe evidence and findings are beside it. Build outputs, downloaded JARs and caches are deliberately not committed.

## Next steps

1. Re-verify current state first. Read this task's latest findings and any later handoff update; a newer published artifact/PR takes precedence over this snapshot.
2. Finish the exact-source main artifact build within its existing deadline, or report publication incomplete. If58 remains unused, stage its main JAR and generated dependency POM only and publish with `coursier launch community.kotlin.maven.artifact.publishing:community-kotlin-maven-artifact-publishing:0.0.6 -r https://kotlin.directory -- --artifact-dir <absolute-stage> --api-url https://api.kotlin.directory/upload --force`. If the API requires credentials that are missing, stop and identify the missing credential without printing any secret.
3. Download POM/JAR with successful HTTP status, compare whole-file hashes with staged files, and compare both `YamuxHandler.class` and `YamuxHandler$YamuxStreamHandler.class` with the local build of5cccc7a3. Only then tell consumer workers to run their prepared targeted real native tests.
4. Run each consumer's full-suite attempt from its pushed head using the exact shared flock command in the original brief. Track lock acquisition and process trees, respect both40-minute and overall deadlines, and stop owned processes. Count red and green attempts from the XML `attempt-history` entries; a final green must not hide earlier failures. The XML helper is PB114-count-xml.py in the local out directory.
5. Open one PR per completed consumer on non-wip branches; why paragraph comes first, with the upstream PR and full commit links. Report actual tests and incomplete checks honestly. Commit messages retain the required Claude coauthor trailer; PR bodies end with the required Claude Code footer. Never merge/enqueue/deploy or poll checks.
6. Resolve the outstanding fleet scope/time with the user. Continue the direct-pin queue only within newly authorized time; do not label160 unprocessed repositories complete or transitive. Test older upstream-to-fork migrations carefully rather than assuming they are simple version substitutions.
7. Update this handoff and remote evidence with final publication receipt, PR URLs, actual XML counts, all branch heads and any remaining work before stopping.

## Local operational details

Workspace root: `/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/PB114/workspace/`. Findings and logs: sibling `lanes/out/PB114*`. Required findings path ends in `lanes/out/PB114-findings.md`.

Shared full-suite lock: `/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/fullsuite.lock`.

Old installed gh lacks `gh search code`; the REST code-search endpoint works. For additional read-only API calls, use the already configured token only in process memory and never print its value. The report-challenge CLI automatically merges its report PR; it was deliberately not run because this brief forbids merging.

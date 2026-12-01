# L36 report — LANDABLE

Date: 2026-12-01, 14:18 UTC. Agent: fable-2411-L36.

Request: Process the assigned open handoff as a queue item and bring exactly one nearest piece to an open, green pull request; the supervisor owns all merges and handoff completion.

Handoff: url://handoff/handoffs/hf-2026-12-01-land-the-remaining-red-pr-fixes-in-urlresolver-urlprotocol-and-containernursery-and-roll-urlprotocol-0-0-1493-out-to-filedrop-and-its-storage-server

Decision: WORK remains in the overall handoff. The 00:45 UTC snapshot is stale; most listed ready fixes already landed. This lane selected the smallest remaining piece and leaves it LANDABLE for supervisor review.

## Selected pull request

https://github.com/CodexCoder21Organization/jvm-libp2p/pull/110

- State: OPEN, non-draft, CLEAN; not in the merge queue and no recent queue events or unexplained session activity.
- Head: 62a0683a3c40e172e179b8a6bd52114ce74307dd.
- Branch: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/release/publibp2p-snapshot-54-20261130
- Default branch is **develop**, head edfd674c3809ad36afdfcdac33ea7c97b2bfab10, exactly this PR commit's parent. Fetch/rebase was a no-op; push returned Everything up-to-date; git ls-remote matched both local refs.
- Required check is **bld-build: SUCCESS**, from classic protection on develop (rules endpoint returns []). Exact-head run https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/46424124978 completed successfully at **run_attempt 1**. Other six reported checks also SUCCESS. No check was rerun or waited on.

This release record sets the build version to already-published snapshot-54. FORK.md records the same coordinate so source and release documentation agree. There is no runtime code or test change.

I updated the PR description to open with the handoff's original request, link the handoff and add independently checked evidence. No new source commit was needed. The ordinary gh pr edit command failed on its deprecated projectCards query; REST PATCH with a JSON body file succeeded.

## Verification and review

The entire diff is two version-string changes, snapshot-49 to snapshot-54 in build.gradle and FORK.md. Read README.md and both touched files whole; no AGENTS.md exists. Read supplied CODE_REVIEW.md, PHILOSOPHY.md, TESTING.md and CI_SYSTEMIC_FAILURES.md in full. Separate test-comprehensiveness and code-review passes found no issues; the findings file names the applied principles. Supervisor independent/final review is still required.

Downloaded the published POM and JAR. POM coordinates are community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-54 with 27 dependencies. JAR SHA-256 is 3d978f112a37a8a24cb0ab53b3b612c5840e5fd7ae7eaf1c7a359b44f7b3018d, matching the publisher's prior record. Both overflow exception classes are present under io/libp2p/mux/.

Tests/assertions edited: none. Changed tests: none. No new behavior required red/green/revert runs or timing repetitions. No shared contract changed, so no new full local suite was needed. No build/test process was started; prior author's 192/192 Yamux result is historical, not a fresh lane result. The exact-head CI attempt record was independently checked.

## Live triage

- MERGED https://github.com/CodexCoder21Organization/ContainerNursery/pull/1256 at 2026-12-01T01:02:51Z; PR head 3399b74117b2ae77215c6e0373029f26d42a4acb.
- MERGED https://github.com/CodexCoder21Organization/ContainerNursery/pull/1258 at 2026-12-01T02:04:58Z; PR head cb6b09fbe1720c7c18a820cd2ccd97d2a9e37bed.
- MERGED https://github.com/CodexCoder21Organization/ContainerNursery/pull/1134 at 2026-12-01T02:13:48Z; PR head 7d5a5b70f1112f28bc6ab7a454758514c04c4f22.
- MERGED https://github.com/CodexCoder21Organization/ContainerNursery/pull/1188 at 2026-12-01T04:39:23Z; PR head 08b5e618d53b7dbf195021e75d1cfdd88fe88790.
- MERGED https://github.com/CodexCoder21Organization/UrlResolver/pull/1881 at 2026-12-01T04:26:08Z; PR head 4fe3aaff590c36968e47bd1fb581b00932279fae.
- MERGED https://github.com/CodexCoder21Organization/UrlResolver/pull/1923 at 2026-12-01T01:46:10Z; PR head 085d879b19f88f18801e5874eb472dbe329e999e.
- MERGED https://github.com/CodexCoder21Organization/UrlProtocol/pull/1328 at 2026-12-01T01:38:41Z; PR head bec2826626322cfa91fd77ed746f63314d8b4a97.
- MERGED https://github.com/CodexCoder21Organization/FiledropServiceServer/pull/53 at 2026-12-01T01:15:50Z; PR head d73f91309d76bfb30d4dceca590d9a8940f4b8a6.
- MERGED https://github.com/CodexCoder21Organization/WebshotRunner/pull/7 at 2026-12-01T01:30:42Z; PR head 6649354f92eefd5f3f73637d95e36866574b8048.
- MERGED https://github.com/CodexCoder21Organization/KompileRemoteBuildServiceServer/pull/61 at 2026-12-01T01:15:16Z; PR head 28ae221644de7e66d46ae64bc1eec33eafc79aa5.

The storage bump also merged as https://github.com/CodexCoder21Organization/SimpleFileSystemServiceServer/pull/58. Current server build directly pins resolver 0.0.1401/protocol 0.0.1493. Storage deployment evidence is https://github.com/CodexCoder21Organization/SimpleFileSystemServiceServer/pull/59; it records successful deployment and continuing upload failures, so the performance mission is not complete.

https://github.com/CodexCoder21Organization/ContainerNursery/pull/1197 was closed as superseded by the merged memory-first response implementation: https://github.com/CodexCoder21Organization/ContainerNursery/pull/1197#issuecomment-7301765273. The comment preserves eight unported cleanup scenarios and points to https://github.com/CodexCoder21Organization/ContainerNursery/pull/1263 for salvaged review findings. No reopening or closing action was taken.

Recent unexplained work excludes these from this lane:
- https://github.com/CodexCoder21Organization/ContainerNursery/pull/1205 head 941329fc776394806a1342fff3649c090eaf2f26, committed 12:03:42 UTC.
- https://github.com/CodexCoder21Organization/FiledropServiceServer/pull/51 head c002b3ea2b8192b57847afae8f3455875d836530, committed 11:29:04 UTC; comment https://github.com/CodexCoder21Organization/FiledropServiceServer/pull/51#issuecomment-7310065497.
- https://github.com/CodexCoder21Organization/directory.kotlin.www.server/pull/39 head cfe9fb7020439b905846f5fb00ba2b29cd7f04a6, committed 11:48:15 UTC; comment https://github.com/CodexCoder21Organization/directory.kotlin.www.server/pull/39#issuecomment-7310303807.

https://github.com/CodexCoder21Organization/UrlProtocol/pull/1216 remains a large draft at 30cb693be03c646f6b7795b5a1c652dc8a457818 with known unfinished behavior; test-only salvage already landed separately. It is not a quick rebase candidate.

## Evidence and operations

Evidence branch: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/L36-evidence-20261201 . This branch is a work record and must not merge. Its final head is recorded below after the last evidence push.

Initial Handoff claims/get calls failed with StacklessClosedChannelException, direct reads of 0/4 bytes, and relay ForwardedStreamingBytecodeResponse errors. WUI returned 503. One-minute-delayed retries and the dated GitHub mirror supplied the document; the claim eventually succeeded. Reports returned no rows. The report-challenge CLI was not invoked because it automatically enqueues/merges, expressly prohibited for this lane. The errors and workaround are retained in findings for supervisor follow-up.

No agents, builds, CI watchers or production processes were started. No merge, enqueue, approval, PR closure, deployment, restart, artifact publication, handoff completion or claim release occurred. No test timeout, iteration, assertion or fixture was changed.

Delegated work: none.
Holds audit: recent external changes are excluded by the lane's explicit three-hour rule; supervisor merges are reserved.
Landing gates: selected PR has a successful required check; supervisor independent/final review and merge remain.
Owner direction captured: all current lane prohibitions are retained in findings; no new direction arrived.

## Remaining, in order

1. Supervisor final review and merge of https://github.com/CodexCoder21Organization/jvm-libp2p/pull/110; 2. Coordinate recent external work on https://github.com/CodexCoder21Organization/ContainerNursery/pull/1205; 3. Split/qualify the remaining https://github.com/CodexCoder21Organization/UrlProtocol/pull/1216 draft; 4. Coordinate externally active https://github.com/CodexCoder21Organization/FiledropServiceServer/pull/51 and https://github.com/CodexCoder21Organization/directory.kotlin.www.server/pull/39; 5. Triage eight unported cleanup scenarios from closed https://github.com/CodexCoder21Organization/ContainerNursery/pull/1197 and UrlResolver depth-error follow-ups; 6. Verify final deployed versions and unresolved upload failures using existing deployment evidence (supervisor only); 7. Resolve the old kotlin.directory host-access investigation if still current.

Next steps: supervisor reviews and lands the selected release record, then assigns the next remaining piece while preserving ownership of active PRs.

Transferable lessons: Read the actual default branch and classic protection as well as rulesets; an empty ruleset response does not establish that no check is required. Check a release record against downloaded artifact bytes and current branch ancestry before rebuilding or republishing anything.

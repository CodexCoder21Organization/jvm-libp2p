On 2026-12-12 production CPU profiles of three services on the saturated ContainerNursery host showed `RpcServerMessageHandler.closeStreamQuietly → MuxChannel.doClose → YamuxStreamHandler.onLocalClose → ConnectionClosedException → Throwable.fillInStackTrace` taking 8–10% of libp2p I/O thread samples: every orderly close of a one-shot stream built an exception with a full stack trace. https://github.com/CodexCoder21Organization/jvm-libp2p/pull/114 fixed that and merged to develop as https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5cccc7a3ec01939e4e96759a0542bc24d22e685e. A merge is not a publish (there is no auto-publish), so the fix reaches no service until a new version is published and pinned.

This consumes `community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58` in the production build and all active same-group test annotations. It also aligns the root integration script from the upstream io.libp2p group to the fork, updates the README, and updates four expected-version strings in two native tests. The 596 explicit `doNotUpgrade` fixtures and the snapshot-32 compatibility build keep their existing pins.

The large diff is mechanical: 4,013 test files change their direct coordinate, with no test behavior or limits changed. An exact normalized comparison checks every non-documentation changed line; the only exceptions are four expected-version strings, whose exact-match assertion remains intact.

Review: read PHILOSOPHY.md (99 lines), architecture/TESTING.md (1,086 lines), and CODE_REVIEW.md (240 lines) in full. Read the complete README, build script, and four targeted native tests. Full-file review of all 4,013 mechanically touched tests/ scripts and the root integration script is incomplete within the task deadline; this limitation is recorded explicitly.

VALIDATION_PENDING

No merge, enqueue, or deploy is performed.

🤖 Generated with [Claude Code](https://claude.com/claude-code)

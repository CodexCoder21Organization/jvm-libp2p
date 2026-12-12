On 2026-12-12 production CPU profiles of three services on the saturated ContainerNursery host showed `RpcServerMessageHandler.closeStreamQuietly → MuxChannel.doClose → YamuxStreamHandler.onLocalClose → ConnectionClosedException → Throwable.fillInStackTrace` taking 8–10% of libp2p I/O thread samples: every orderly close of a one-shot stream built an exception with a full stack trace. https://github.com/CodexCoder21Organization/jvm-libp2p/pull/114 fixed that and merged to develop as https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5cccc7a3ec01939e4e96759a0542bc24d22e685e. A merge is not a publish; this PR consumes the newly published `community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58` release containing that fix.

Updates UrlResolver's direct production pin and direct test annotations to snapshot-58. The pinned UrlProtocol artifact and all other dependencies retain their versions. The README identifies the stackless orderly-close behavior. A full-file comparison confirms that every test change replaces only its libp2p coordinate; test bodies, assertions, payloads, iterations and execution limits are unchanged.

Validation results will be inserted before this PR is opened.

🤖 Generated with [Claude Code](https://claude.com/claude-code)

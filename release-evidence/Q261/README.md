# Snapshot-55 staging evidence

Requested by lane Q261 after https://github.com/CodexCoder21Organization/jvm-libp2p/pull/90 merged. Source: https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5bf81561e35642cf37863fb0f735bc5338c40cc9 .

This branch contains release evidence only. No application, dependency, test, or build configuration is changed. No pull request is needed to apply these notes. The release build source remains the merged develop commit, not this evidence commit.

The build passed in 54 seconds (15 tasks executed). Stage directory: /tmp/claude-501/-code/dba5e12a-8c8c-488b-8e83-6bf2b9a3885b/scratchpad/lanes/Q261/stage/ . It contains only the main JAR and POM, as required by FORK.md. SHA256SUMS records their hashes; stage-verification.json records coordinates and required dependency versions. local-maven-artifacts.json additionally records the sources/Javadoc/module outputs kept outside the upload stage.

The JARs and generated module metadata are intentionally not committed: they are build outputs. To recreate them, check out the exact merged source commit and run the release-build.bash invocation through the shared slot; do not build from this evidence commit. Archive hashes record this particular build's bytes; a later build may have different archive timestamps.

The exact publisher 0.0.6 invocation is publish-command.txt and also the requested scratchpad/out/Q261-publish-command.txt. It was written but never run. The orchestrator owns publication, downloaded-byte hash verification, published-artifact resolution, consumer mediation/bootstrap proofs, and consumer pin pull requests.

Consumer adoption requires UrlProtocol's direct and test libp2p/Netty pins to adopt the combined read policy; UrlResolver's direct and test pins plus its explicitly assembled native runtime must select the combined transport and tcnative 2.0.77.Final. Bootstrap and peer-exchange proofs must use real isolated nodes and the published artifact rather than the older local-artifact proof branch.

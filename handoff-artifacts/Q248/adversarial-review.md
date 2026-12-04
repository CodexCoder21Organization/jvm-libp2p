Q248 separate code review pass

Read in full: CODE_REVIEW.md, PHILOSOPHY.md, TESTING.md, both supplied playbooks, both changed test files. Review scoped to Q248's two test changes; earlier release code review remains Q244's work.

No blocking code finding.
- Non-exhaustive red flags: no new production path, timeout/resource increase, fallback, retry, skipped test, regex, reflection, mock or widened visibility.
- Buffer ownership: peer releases each inbound ByteBuf in finally. Outbound Unpooled payload goes to real stream write ownership. Byte accumulator is local to one test and accessed on peer executor, then through the completed EOF future. No caller mutates the payload after handing it to the write.
- Callback ordering: observer precedes production adapter in the pipeline; fireUserEventTriggered returns after production callback, so completion marker cannot falsely pass a blocking handler. Explicit later executor task verifies return. Existing sibling ping runs while the large stream is paused.
- No accidental shared fixture: all host/protocol state is allocated per method. Sibling initialization cannot replace already-completed first-stream observations. Siblings stay open until host cleanup.
- Exactness: received bytes are snapshotted at remote EOF, so early EOF loses the comparison and missing EOF fails the bounded assertion. Full close futures must settle before host shutdown, so finally cannot manufacture the test's child-close success.
- Test edits do not relax prior assertions; B2 adds only full text. Public close error mutation failed specifically at that addition. B1 old-source control failed at missing responder EOF after the event-loop/sibling checks had completed.
- Unbounded/variable input on touched path is the responder echo: test crosses the real receive window three times plus 37 while withholding reads. This is window-credit coverage, not a claim of flat-heap soak. Existing input/buffer bounds are not changed.

No additional product defect demonstrated; no product change made. README already states this contract and remains accurate. No general release readiness, publication or deployment claim is made.

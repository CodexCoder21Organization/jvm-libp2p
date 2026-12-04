Q248 test review

Read in full: supplied CODE_REVIEW.md (232 lines), PHILOSOPHY.md (93 lines), architecture/TESTING.md (1064 lines), CI_SYSTEMIC_FAILURES.md and FIX_DID_NOT_HOLD.md. Read both changed test files in full, plus Ping, protocol adapter/handler, Stream API/Netty implementation, and mux close path.

No blocking test finding in this scoped change.
- Error and Warning Assertions: exact type stays; full cause message is added. Message mutation control is pending.
- Public API / real dependencies: hosts negotiate Ping over actual loopback TCP, ECDSA TLS and Yamux. Test peer intentionally speaks the protocol without the fixed-size initiator decoder. Production responder methods are unchanged and inherited.
- Hermetic isolation: test owns both hosts, port 0, handlers, futures and byte accumulator; both hosts stop in nested finally. No shared fixture, external endpoint, environment input, sleep or reflection.
- Variable-size inputs: echo bytes are 3*262144+37, forcing real window-credit delay while reads are paused. EOF can reach the responder because its inbound reads remain enabled. Zero peer-delivered bytes is checked on the peer executor before resume. Complete bytes are compared at EOF, not inferred from a write future.
- Event loop: EOF observer returns only after propagating to production PingResponder. A later task on that responder executor and an existing sibling ping complete while reads remain paused.
- Lifecycle: both child close futures settle before finally. Existing sibling works before, during and after closure; a new sibling is also usable and parent remains open.
- Existing-test strength: only adds hasMessage; no old assertion, iteration, payload or wait is changed.

Scope is exactly B1/B2, not a new general soak or a review of the whole release. Required native check remains the full repository gate. No README change is needed: existing README already promises drain-before-EOF and parent/sibling survival.

Final evidence follow-up: message control failed 1/1 on the added hasMessage assertion; old Ping source failed 1/1 at missing peer EOF after resume; restored broad gate passed82/82, including both changed cases. XML has no skips/errors/retry records. Both product controls were restored. Spotless/Detekt passed. No review finding remains open.

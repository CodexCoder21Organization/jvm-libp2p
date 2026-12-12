from pathlib import Path
import json,datetime,urllib.request
out=Path(__file__).resolve().parent
xml=list(out.glob('PB114b-*.xml'))
if xml:raise SystemExit('Result XML exists; parse actual attempts before finalizing: '+', '.join(p.name for p in xml))
results={x['repository']:x for x in json.loads((out/'PB114b-full-suite-results.json').read_text())}
scenarios={'UrlProtocol':['testGossipSubstreamsClosedAfterHandling','testCompletedOneShotReplyClosesWithoutWaitingForHalfClose','testProductionHostsCompleteRpcRoundTripUnderYamux'],'UrlResolver':['testOneShotHandlerErrorThroughProductionResolver','testPersistentRpcConnectionClosePreventsFurtherCalls','testPersistentRpcResolverCloseReleasesEveryInFlightCallOnSystemClock']}
counts={'UrlProtocol':4015,'UrlResolver':3210};token=(out/'.PB114b-github-token').read_text()
for repo,num in [('UrlProtocol',1454),('UrlResolver',2155)]:
 result=results[repo];elapsed=(datetime.datetime.fromisoformat(result['end'])-datetime.datetime.fromisoformat(result['start'])).total_seconds();duration=f'{int(elapsed)//60}m {int(elapsed)%60}s'
 body='''The user asked to “Publish jvm-libp2p develop 5cccc7a3, then open the two prepared consumer PRs.” Their production CPU profiles on 2026-12-12 attributed 8–10% of I/O-thread samples to constructing an unused exception and stack trace during orderly one-shot stream close. This consumes the fix in https://github.com/CodexCoder21Organization/jvm-libp2p/pull/114, merged as https://github.com/CodexCoder21Organization/jvm-libp2p/commit/5cccc7a3ec01939e4e96759a0542bc24d22e685e.

Pin production and active test annotations to `community.kotlin.libp2p:jvm-libp2p:1.3.0-codexcoder21-snapshot-58`. The library constructs a close cause only when a pending write needs it. Explicit compatibility fixtures retain their versions, and all test bodies, assertions, iterations, payloads and limits remain intact. The README describes that pending-writer condition.

Publication proof: public JAR and POM downloads return HTTP 200 and match the exact-source runner artifacts byte for byte. Main JAR SHA-256: `5bd636d2c7c97056fa8893016726d5f0a4418214b9d43495c65753d06b4d5b1f`. All seven YamuxHandler-related classes match; bytecode confirms the pending-write check precedes exception construction and default close wrappers pass null. Build: https://github.com/CodexCoder21Organization/jvm-libp2p/actions/runs/49003934319.

Validation is incomplete; this PR remains a draft:
'''
 body+='- Selected native scenarios: '+', '.join('`'+n+'`' for n in scenarios[repo])+'.\n'
 body+='- Targeted attempts ended during runner preparation/compilation without producing result XML. XML-recorded attempts: **0 green, 0 red, 0 total**; this is missing evidence, not a passing test result. Execution and assertion outcomes are unverified. Setup and outer-budget exits are recorded separately in the findings.\n'
 body+=f'- The full-suite command used the complete pushed head `{result["head"]}` under the required shared flock. Its elapsed command time was **{duration}**, with lock waiting observed and **no suite output or XML recorded**. It stopped under the overall 85-minute task budget before the 40-minute per-run ceiling; suite execution is unverified.\n'
 body+=f'- A whole-file comparison against the rebased main confirms {counts[repo]:,} Kotlin scripts/build files differ only in the intended dependency coordinates'+(' and two existing runtime-version guards' if repo=='UrlProtocol' else '')+'. The selected test files were read in full; thousands of unchanged test bodies were not manually reread.\n'
 body+='- Startup CPU recordings sampled shared-cache accounting and workspace fingerprinting. A fresh bounded cache root retained the default size budgets. Focused sparse checkouts at the same pushed heads contained production inputs and the same three byte-identical selected test files. Neither approach yielded test-result XML within the bounded attempts; no test was weakened.\n'
 body+='- CI checks were not polled. No production performance improvement is claimed from this validation, and no merge, enqueue or deployment occurred.\n\n'
 body+='Release, startup and attempt evidence: https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114b-release-evidence/handoff-artifacts/PB114b . Remaining validation: https://www.handoff.wasmserver.com/handoffs/hf-2026-12-12-finish-jvm-libp2p-publication-and-direct-consumer-pin-prs . Other direct consumers are unchanged and listed only by reference to the previous inventory at https://github.com/CodexCoder21Organization/jvm-libp2p/tree/wip/pb114-release-evidence/handoff-artifacts/PB114 .\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)\n'
 (out/f'PB114b-{repo}-pr.md').write_text(body)
 url=f'https://api.github.com/repos/CodexCoder21Organization/{repo}/pulls/{num}'
 req=urllib.request.Request(url,data=json.dumps({'body':body}).encode(),headers={'Authorization':'Bearer '+token,'Accept':'application/vnd.github+json','Content-Type':'application/json'},method='PATCH')
 with urllib.request.urlopen(req,timeout=20) as r:d=json.load(r)
 print(d['html_url'],'body updated; state',d['state'],'draft',d['draft'],flush=True)

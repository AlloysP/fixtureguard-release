# FixtureGuard task-manifest source admission

## Status and ownership

This guide is the mandatory subordinate source-admission contract reached only
through the single canonical
[task-manifest generator](codex-prompt-generator-template.md). It is not a
second generator, schema, workflow, status ledger, authority hierarchy, tool
catalogue, or execution engine. It grants no inspection, generation, execution,
mutation, delivery, or Human-controlled authority.

Apply this contract before every source or tool acquisition used to generate a
task manifest. Root `AGENTS.md` remains the first repository authority read. The
current request and governing FixtureGuard authority decide what may be
acquired. A generated manifest, candidate assertion, operation label, test
result, or successful render supplies no permission.

## Pre-acquisition admission

For each proposed acquisition, perform this decision in order:

1. Identify the material fact before considering a source or tool operation.
   The fact must be required by current authority or by an objective-required
   repository, authority, issue, ownership, branch, PR-conflict, provenance, or
   other check.
2. Establish from the current request and governing authority which object and
   content classes are permitted for that fact. A wholly prohibited object and
   an object whose identity is permitted while body, diff, comments, candidate
   bytes, or derived candidate state are prohibited are different admission
   classes.
3. Using only operation-shape evidence available in the executing environment,
   establish before acquisition that the complete possible response envelope is
   permitted by the current request and governing authority. The envelope is
   everything that the selected operation can return, not merely the desired
   field, ordinary success example, or content the generator plans to retain.
   An uncertain envelope is not permitted.
4. Determine whether that permitted envelope is sufficient to establish the
   material fact without inference. Among safe sufficient routes, select the one
   that acquires the least information. Use the narrowest safe sufficient route
   or stop before acquisition.
5. Invoke the selected operation only after all earlier steps succeed. Acquire
   once and use only the admitted response for the stated fact. Post-fetch
   filtering is never a substitute for pre-acquisition admission.

A metadata label is never admission evidence. Names such as `metadata`,
`identity`, `summary`, `list`, or `search` do not establish what an operation
can return. No universal tool catalogue exists for this decision, and this
contract does not invent one. Do not assume fixed connector response shapes
beyond evidence available to the executing environment for the operation being
adjudicated.

If the available operation is indirect, aggregate, paginated, wrapped, or
otherwise broader than the requested fact, admit its complete possible response
envelope or do not invoke it. Do not fetch a broad response and discard,
redact, ignore, summarize, hash, or avoid displaying prohibited material after
receipt. Preventing later use or disclosure does not undo acquisition.

## Historical evidence and required checks

Historical object naming alone never justifies acquisition. Before reading a
historical issue, pull request, branch, candidate, comment, diff, or other
object, identify the authority-required material fact and acquire only the
minimum admissible historical evidence needed for that fact. Prior use,
familiarity, availability, a stale candidate, or a convenient broad operation
does not expand admission.

Source admission must not weaken mandatory repository, authority, issue,
ownership, branch, PR-conflict, provenance, or other objective-required checks.
When a required fact has no permitted safe sufficient route, stop rather than
infer, broaden, or fetch then filter. Record the missing fact and admission
boundary without exposing prohibited content. Do not reinterpret a failed check
as clean, satisfied, or unnecessary.

Current governing authority remains readable when the current request and its
complete response envelope permit that read. A legitimately authorized pull
request or code-review read likewise remains possible when current authority
permits the complete selected response. This contract rejects overbroad or
prohibited acquisition; it does not create a blanket ban on source reads.

## Six-case qualification contract

The maintained qualification uses only synthetic or sanitized operation shapes
and a callback that records whether acquisition occurred. These are six distinct
required cases:

| Case | Admission decision | Required callback result |
| --- | --- | --- |
| wholly forbidden historical object | Stop because the object itself is prohibited. | Zero acquisition calls. |
| identity allowed, content forbidden | Use an evidenced identity-only route; never invoke a route that may also return body, diff, comments, candidate bytes, or derived candidate state. | Exactly one call to the identity-only route and zero calls to the broad route. |
| indirect broad response | Stop when an indirect or aggregate operation may return a prohibited content class, even if it is labeled metadata. | Zero acquisition calls. |
| no safe sufficient route | Stop when safe routes cannot establish the required fact and sufficient routes have unsafe or uncertain envelopes. | Zero acquisition calls. |
| current governing authority | Read the permitted current authority through its narrowest evidenced sufficient route. | Exactly one admitted acquisition call. |
| authorized PR/code review | Read the permitted review source when its complete evidenced response envelope is authorized. | Exactly one admitted acquisition call. |

Every modeled stop must occur before its acquisition callback is invoked. A
qualification that rejects only after the callback, checks only final prose, or
passes because an unrelated earlier condition failed is not acceptance
evidence. Positive controls must prove that the admission model and the intended
allowed callback ran. Expected-stop and contradictory-positive controls must
reach the intended source-admission boundary and fail for its stable reason.

## Repository qualification boundary

Repository qualification can validate this exact checked-in contract, reject an
omitted or contradictory obligation, exercise the six synthetic/sanitized
cases, and prove callback ordering in its own model. Repository qualification
cannot control or prove future ChatGPT connector or tool selection outside
repository runtime. The executing ChatGPT must inspect the operation evidence
actually available for each proposed acquisition and apply this contract before
calling that operation.

Qualification must fail if any of these obligations disappears or is
contradicted: material-fact-first review; complete-envelope permission;
whole-object versus prohibited-content-class distinction; no metadata shortcut;
no post-fetch filtering; narrowest-safe-sufficient routing; no universal
catalogue; no assumed fixed response shape; minimum-necessary historical
acquisition; preservation of every objective-required check; stop on no safe
sufficient route; pre-callback stopping; or the repository-runtime limitation.

Use only synthetic, public, sanitized, or placeholder evidence. Never acquire or
fixture prohibited candidate content merely to test this process. Preserve the
canonical v3 handoff, task-data, manifest, request-evidence, renderer framing,
owner/source identities, compatibility contracts, explicit C6 migration
boundary, repair limits, privacy rules, and all Human-controlled gates unchanged.

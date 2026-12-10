# FixtureGuard Human Validation Queue

This small durable queue records only verified project gaps that available
automated evidence cannot resolve and that genuinely require Human information,
approval, or judgment. It is subordinate process evidence, not repository
authority, a general backlog, a release checklist, or a readiness or GA ledger.
An entry never authorizes implementation, mutation, merge, release, publication,
or another Human-controlled action.

## Admission and deduplication

Before adding an entry, revalidate current authority and repository evidence.
Add it only when the unresolved fact is material, automation cannot establish
it, and a named Human owner can supply the missing information or decision.
Do not add work that an agent can complete from admitted evidence. Deduplicate
by `gap-id`; update the existing entry when the same underlying Human gap
recurs, even if its wording or evidence pointers change.

Each `gap-id` is exactly the ASCII prefix `HVQ-` followed by exactly four ASCII
decimal digits; `HVQ-0001` is a valid grammar example. An entry contains
exactly:

- `gap-id`: stable identity;
- `state`: `pending`, `resolved`, or `withdrawn` as a whole token;
- `human-owner`: the accountable role or public repository identity;
- `human-only-gap`: the missing information, approval, or judgment;
- `automation-limit`: why admitted automated evidence cannot resolve it;
- `safe-evidence`: repository-relative paths or public repository references;
- `opened-on`: evidence date in `YYYY-MM-DD` form;
- `revalidated-on`: latest evidence date in `YYYY-MM-DD` form; and
- `resolution`: empty while pending, otherwise a privacy-safe disposition and
  its public or repository-relative evidence pointer.

Use only public, synthetic, sanitized, category-level, or placeholder evidence.
Never record secrets, credentials, raw or normalized matches, fixture or control
content, snippets, private absolute paths, private identifiers, sensitive causes
or logs, or reconstructable derivatives.

## Lifecycle

Revalidate every pending entry before relying on it and whenever its owner,
authority, or cited evidence changes. Mark an entry `resolved` only when its
Human-supplied disposition and evidence are available; mark it `withdrawn` when
fresh evidence shows the Human gap no longer exists. Retain stable identity and
the privacy-safe disposition so the same gap is not silently reintroduced.
Queue state does not establish product completion, readiness, release, or GA.

## Entries

No Human-only gap is currently recorded.

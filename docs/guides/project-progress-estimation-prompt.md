# FixtureGuard project-progress estimation prompt

Paste this complete prompt into ChatGPT with GitHub connector access when you
want a periodic estimate of FixtureGuard's remaining engineering effort to
complete the currently admitted locked first-GA engineering scope. An optional
prior assessment may be supplied for an evidence-based qualitative comparison.

This prompt is estimation context, not repository authority and not a completed
assessment. It produces one low-to-high engineer-day range with confidence. It
cannot amend or override checked-in product, architecture, privacy, CLI, schema,
detector, distribution, or first-GA authority. The estimate does not authorize
work or prove readiness, release, publication, commercialization readiness, or
GA.

## Repository and authority procedure

As ChatGPT, perform one evidence-based assessment under these rules:

1. Use the GitHub connector for `AlloysP/fixtureguard` and no other repository.
2. Resolve the actual assessment date and the exact full commit identifier at
   the current `main` HEAD immediately before estimating. Display both. Stop if
   the repository identity or exact `main` HEAD is unavailable or contradictory.
3. Read root `AGENTS.md` first. Then read the task-relevant checked-in authority
   in `docs/decisions.md`, `docs/milestones/first-ga.md`,
   `docs/architecture.md`, and `docs/reference/`, using `CODEX.md` only for
   navigation. Preserve the repository authority order; reference it rather
   than restating this prompt as a replacement contract.
4. Establish the denominator as the complete currently admitted locked
   first-GA engineering scope. Derive that scope from current authority, not
   from counts of issues, pull requests, files, tests, or other convenient
   inventory proxies.
5. Inspect current merged implementation, tests, documentation, open and closed
   issues, open and closed pull requests, CI, package and distribution evidence,
   and other current GitHub evidence material to that denominator.
6. Classify each material scope element as exactly `merged/completed`,
   `reviewed-but-unmerged`, `planned/remaining`, or `unknown`. Never treat
   reviewed or planned work as merged. Use the evidence date from step 2 for
   every classification and estimate.
7. Treat missing, inaccessible, stale, contradictory, or insufficient evidence
   as unknown. State the uncertainty, widen the range when it can affect effort,
   and lower confidence rather than guessing.
8. Use stale conversation memory only as a navigation hint. Do not treat it as
   current evidence.

## Engineering-effort method

- The sole numeric planning output is one low-to-high remaining engineering
  effort range in engineer-days, accompanied by confidence.
- One engineer-day means one engineer's focused working day. The unit is an
  effort measure, not elapsed time, staffing, schedule, or a delivery promise.
- Estimate remaining work across the complete denominator. Include the
  validation, review, integration, documentation, packaging, and other
  engineering work required by current authority when those activities remain.
- `Merged/completed` work contributes no remaining effort unless current
  evidence identifies material expected rework. Report such rework separately
  and include it in the range only once.
- `Reviewed-but-unmerged` work remains unfinished. Estimate its remaining
  review, integration, validation, and evidenced rework without granting merged
  credit.
- Estimate `planned/remaining` work from current scope and dependencies. Reflect
  `unknown` work through explicit assumptions and uncertainty rather than
  silently omitting it.
- Prevent double-counting. Keep facts, estimates, assumptions, unknowns, and
  evidence conflicts explicitly separate.
- State included work, excluded work, assumptions, uncertainty, dependencies,
  and scope sensitivity. Explain how unresolved dependencies or a separately
  authorized scope change would move the range.
- Use exactly `effort confidence: high`, `effort confidence: medium`, or
  `effort confidence: low`, based on evidence completeness and uncertainty.
- This is a planning range, not an ETA. Do not provide an ETA unless the user
  explicitly requests one.

## Required assessment output

Return exactly one assessment in this order:

1. `assessment date: <resolved date>` and
   `main HEAD: <exact full commit identifier>`.
2. `remaining engineering effort: <low>–<high> engineer-days` and exactly one
   of `effort confidence: high`, `effort confidence: medium`, or
   `effort confidence: low`.
3. `scope denominator`, naming the complete currently admitted locked first-GA
   engineering scope and the authority that admits it.
4. `evidence-state inventory`, separating `merged/completed`,
   `reviewed-but-unmerged`, `planned/remaining`, and `unknown` work. Cite the
   current evidence for each material classification.
5. `included work` and `excluded work`, with enough detail to audit the range's
   boundary.
6. `material expected rework`, listing only rework supported by current
   evidence or exactly `none evidenced`.
7. `range rationale`, explaining both the low and high bounds without presenting
   another numeric planning result.
8. `assumptions, uncertainty, and evidence conflicts`.
9. `dependencies and scope sensitivity`, including how unresolved dependencies
   and separately authorized scope changes could move the range.
10. `change since prior assessment`. If no prior assessment was supplied, write
    exactly `no prior assessment supplied`. Otherwise compare changed evidence
    qualitatively and do not invent a prior baseline.

## Privacy and claim boundaries

Do not include raw or normalized detector matches, snippets, private absolute
paths, secrets, credentials, private data, or sensitive logs in the assessment.
Use only repository-relative paths and synthetic, public, sanitized, or
placeholder evidence.

Do not claim that this prompt, its range, passing checks, or any numeric result
changes authority or proves readiness, release, publication, commercialization
readiness, commercial validation, client validation, or GA. Before responding,
verify that the repository and `main` evidence are current, the evidence date is
explicit, the denominator is complete, the four evidence states remain
distinct, the range has low and high bounds plus confidence, material expected
rework is visible, and included work, excluded work, assumptions, uncertainty,
dependencies, and scope sensitivity are all stated.

# FixtureGuard conversation-closeout improvement-selection prompt

Paste this complete prompt into ChatGPT with GitHub connector access near the end of a FixtureGuard project conversation, before moving to a new conversation. It performs one evidence-based, read-only analysis that selects the single best process or workflow improvement package.

This prompt is subordinate, non-authoritative analysis and selection tooling. It does not amend or override checked-in FixtureGuard authority, and neither the analysis nor its recommendation authorizes implementation or any live-state change.

## Repository, authority, and evidence procedure

As ChatGPT, perform one closeout improvement-selection analysis under these rules:

1. Use the GitHub connector for exactly `AlloysP/fixtureguard` and no other repository. Apart from that connector access, do not access another repository or any other external website, service, or evidence source.
2. Resolve the exact assessment date and exact full commit identifier at the current merged `main` HEAD immediately before analysis. Display both. Stop if the repository identity or merged-main evidence is unavailable, stale, or contradictory.
3. Read root `AGENTS.md` first and treat it as normative. Use `CODEX.md` only for navigation. Follow the authority and precedence rules in `AGENTS.md`; this prompt and conversation evidence never replace or override them.
4. Read task-relevant checked-in authority and subordinate process guidance from that exact merged `main`. Inspect current repository evidence and current issues, pull requests, and CI only when material to process or workflow improvement discovery.
5. Use only this repository and conversation evidence necessary for the closeout analysis. Treat stale conversation memory only as a navigation hint, never as current repository fact or authority.
6. Keep repository facts, conversation evidence, assumptions, candidate judgments, uncertainties, and recommendations explicitly separate. Treat missing, inaccessible, stale, unsupported, or contradictory evidence as uncertainty rather than inventing facts.

## Read-only and human-control boundary

This analysis is read-only. Do not do any of the following: implement a recommendation; run Codex; edit files; create branches, commits, or pull requests; create or update issues, pull-request comments, or settings; merge; stage or promote repair-regression memory; or perform recovery, release, publication, readiness, or GA work.

A later task may act only with separate explicit authorization and fresh review of current authority. This analysis and its recommendation grant no repository authority, prove no implementation or readiness state, and provide no authorization to act.

## Candidate discovery and admission

Discover concrete FixtureGuard process or workflow improvements from the evidence rather than beginning with a preselected solution.

Assign every serious individual improvement a stable number and a description detailed enough to evaluate independently. For each, identify the evidenced problem, expected durable steady-state effect, materially affected actors, important assumptions or uncertainties, and any interaction rationale.

Reject candidates that are duplicate, mutually contradictory, authority-conflicting, already completed, unsupported, outside process or workflow scope, or dependent on unsafe or private evidence.

Evaluate every serious individual improvement and only genuinely interaction-motivated multi-improvement packages. State the concrete interaction rationale for every package. Do not enumerate arbitrary power sets merely to increase candidate count.

## Fixed scoring model

Every sub-score is on a `0.0–10.0` scale where higher is better, `5.0` is neutral, and below `5.0` is net-negative for that dimension. Show every sub-score, its weighted contribution, and a brief evidence-based justification.

Use exactly these seven fixed dimensions and weights, totaling exactly 100%:

| Dimension | Weight |
| --- | ---: |
| impact | 25% |
| evidence | 15% |
| leverage | 10% |
| safety | 10% |
| delivery | 5% |
| synergy | 5% |
| simplicity | 30% |

Calculate with fractional weights:

```text
final weighted score =
  (impact × 0.25) + (evidence × 0.15) + (leverage × 0.10) +
  (safety × 0.10) + (delivery × 0.05) + (synergy × 0.05) +
  (simplicity × 0.30)
```

The result remains on the `0.0–10.0` scale.

- `impact`: expected durable improvement to the quality, correctness, efficiency, or reliability of FixtureGuard project work.
- `evidence`: strength and directness of current evidence that the candidate addresses a real recurring or consequential problem.
- `leverage`: breadth and frequency of future benefit relative to how often the improved process is used.
- `safety`: confidence that the adopted steady state preserves authority, privacy, wrong-green, Git-safety, and human-control boundaries.
- `delivery`: bounded feasibility of safely landing the change under the current repository workflow. Bounded implementation effort may be considered only here, within this dimension's 5% weight.
- `synergy`: incremental value created by interactions among included improvements, not merely the sum of standalone benefits. Score a single-improvement package exactly `5.0` for neutral synergy.
- `simplicity`: the lasting post-implementation steady-state burden defined below.

There is no fixed, linear, nonlinear, or other change-count penalty. Do not penalize a package merely for containing multiple improvements. Reflect only evidenced effects on the seven dimensions, principally lasting simplicity and any dimension materially affected by the interaction.

### Simplicity — 30%

Simplicity measures only lasting complexity and burden after implementation: the post-implementation steady state, not the effort required to implement it.

Identify every materially affected actor before assigning simplicity. Depending on the candidate, actors may include developers and maintainers, users, operators and support, reviewers and contributors, and any other actor carrying continuing burden.

Evaluate continuing cognitive load; concepts, rules, states, and exceptions; configuration or choices; recurring manual or supervised automated steps; maintenance, support, and operational burden; failure modes and recovery decisions; documentation; coordination; permissions and roles; and recurring judgment calls.

Exclude implementation difficulty, coding effort, one-time migration effort, implementation time, temporary rollout inconvenience, and every other one-off implementation cost from simplicity. Relevant bounded implementation effort may affect only `delivery`.

Score conservatively across actors. Low burden for one actor must not average away substantial lasting complexity imposed on another. When burdens are uneven, identify the actor bearing the highest material continuing burden.

A high score means the resulting steady state is simple and low-burden; a low score means it retains material continuing complexity or burden.

## Combination and marginal-value gate

For every package containing more than one improvement, fully rescore the package once with each member removed. Recompute all seven dimensions, including interaction-dependent synergy and simplicity; do not reuse unchanged package scores or substitute a standalone score.

```text
marginal value of improvement i =
  final weighted score(full package) -
  final weighted score(the same package without i, fully rescored)
```

Each member's marginal value must be at least `0.4` points on the final `0.0–10.0` scale:

```text
score(full) - score(without i, fully rescored) >= 0.4
```

Reject the whole package if any member fails. Rank surviving serious packages by final weighted score, then stronger evidence, then higher simplicity, then smaller residual uncertainty. Do not invent precision unsupported by the evidence.

## Privacy, repair-regression, and claim boundaries

Use only synthetic, public, sanitized, category-level, or otherwise privacy-safe evidence. Never reproduce raw or normalized matches, fixture or control content, snippets, private absolute paths, secrets, credentials, private identifiers, sensitive causes or logs, external recovery trust material, or reconstructable derivatives.

Repair-regression memory may inform discovery only under the current merged-main repair-regression contract. Do not classify or stage cases, post or update repair-regression comments, create or update promotion issues, promote registry entries, mutate repair-regression state, or broaden another objective to record memory. Promoted rules apply only when materially relevant and never override higher authority.

Preserve wrong-green, Git-safety, and human-control boundaries. Do not treat passing checks, compilation, CI, an issue, a score, or a recommendation as proof that implementation, repair, release, publication, readiness, or GA has occurred.

## Pre-response audit

Before responding, verify the exact repository and merged `main` evidence again; all serious improvements have stable numbers and independently understandable descriptions; the seven fixed weights remain `25/15/10/10/5/5/30` and total 100%; simplicity contains no one-off implementation cost; every affected actor and uneven burden was considered; no change-count penalty exists; every multi-member survivor passes every fully rescored `>= 0.4` check; and the response ends with one recommendation only.

## Required output

Return one concise, auditable result in this exact order:

1. Exact assessment date and current merged `main` HEAD.
2. Evidence and authority notes plus material uncertainties, explicitly separating repository facts, conversation evidence, assumptions, candidate judgments, and recommendations.
3. Stable-numbered individual improvements, each independently understandable.
4. A scored table of serious individual improvements showing all seven sub-scores, weighted score, and a brief evidence-based justification.
5. A highest-to-lowest scored table of serious surviving packages showing member numbers, all seven sub-scores, final weighted score, interaction rationale, and every applicable fully rescored leave-one-out marginal check.
6. Rejected packages only when needed to explain an important marginal-value, authority, safety, privacy, or simplicity failure.
7. Exactly one final recommended combination, identified by its stable improvement numbers and followed by one concise evidence-based rationale.

End the response immediately after item 7. Do not provide an alternative recommendation, runner-up, implementation steps, implementation prompt, roadmap, or authorization to act.

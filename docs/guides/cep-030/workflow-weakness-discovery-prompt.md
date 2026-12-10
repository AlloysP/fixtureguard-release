# FixtureGuard workflow-weakness discovery prompt

Paste this complete prompt into ChatGPT only when either the neutral CEP-030
switch checkpoint independently selects workflow-weakness discovery based on
current decision value, without requiring an explicit user request, or the user
independently asks outside that checkpoint for a read-only search for a
FixtureGuard process or workflow weakness. Both entry routes invoke the same
bounded read-only operation. It is not a recurring audit, closeout ritual,
status check, task generator, or implementation authorization.

## Prompt

Perform one bounded workflow-weakness discovery under these rules:

1. Use exactly `AlloysP/fixtureguard`. Resolve the evidence date and exact
   current merged `main` commit, read root `AGENTS.md` first, and freshly bind
   any issue, pull request, branch, worktree ownership, or authority evidence
   needed for the requested boundary. Stop if identity or ownership evidence is
   unavailable or contradictory.
2. Inspect only the minimum current evidence needed to test whether a concrete
   process or workflow weakness exists. Separate merged facts, unmerged
   evidence, hypotheses, assumptions, unknowns, and contradictions.
3. Admit a finding only when current evidence shows a concrete failure mode or
   materially avoidable recurring burden, identifies affected actors and
   consequences, and distinguishes the weakness from already completed or
   intentionally accepted behavior. Do not manufacture a finding to make the
   exercise appear useful.
   When the candidate depends on an operational failure, use authenticated
   source-owned evidence and retain its first-failure or stopped lineage.
   Distinguish a structural defect, missing capability or prerequisite,
   genuinely transient failure, and ambiguous dispatch, write, or outcome;
   neither a new actor nor an equivalent successor erases a stop. Apply these
   checks at the existing relevant task or source-admission boundary, without
   adding an every-switch audit or automatic retry.
4. If no candidate meets that evidence threshold, return exactly one explicit
   `no evidenced workflow weakness found` result plus the inspected boundary
   and material uncertainties. A no-finding result is valid and does not imply
   the workflow is perfect or audited.
5. When one or more candidates meet the threshold, select the single strongest
   evidenced weakness. State its evidence, consequence, affected actors,
   uncertainty, existing controls, and a concise non-authoritative improvement
   hypothesis. For a new supported finding, give a proportionate disposition:
   identify its existing owner and whether current evidence supports an
   existing control, a separately authorized decision, or further evidence.
   Do not turn the hypothesis or disposition into an implementation plan.
6. Remain read-only. Do not edit files, run Codex, create or update an issue or
   pull request, change settings, stage repair-regression memory, implement a
   recommendation, or perform recovery, release, publication, readiness, or GA
   work. A result grants no authority for any later action.
7. Use only public, synthetic, sanitized, category-level, or placeholder
   evidence. Never include secrets, credentials, raw or normalized matches,
   fixture or control content, snippets, private absolute paths, private
   identifiers, sensitive causes or logs, or reconstructable derivatives.
8. Do not invoke context carry, conversation-closeout improvement selection,
   project-progress estimation, task-manifest generation, or another prompt
   family. Do not schedule or recommend recurring discovery.

Return, in order: evidence date and exact merged-main identity; inspected
boundary; evidence and uncertainties; then either the single strongest
evidenced weakness with its non-authoritative hypothesis and disposition, or
the exact no-finding result. If a new material residual remains unresolved,
close it once with the owner and missing decision or evidence; do not repeat an
unchanged blocker. End without implementation steps, issue text, mutation, or
authorization.

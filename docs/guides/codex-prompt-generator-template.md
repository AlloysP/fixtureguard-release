# FixtureGuard Codex task-manifest generator

## User-editable task block

This is the only section normally edited by the user:

```text
<<<TASK_FIXTUREGUARD
Execute the issue #ISSUE_NUMBER
TASK_FIXTUREGUARD
```

The sole normal input is one positive decimal GitHub issue number in the exact, case-sensitive sentence shown above. The complete task block must contain only those three lines. Reject a missing, zero, negative, nonnumeric, duplicated, extra-token, differently worded, or otherwise malformed issue locator.

Treat the sentence only as an issue locator, not as a complete objective or commit metadata. The locator or issue existence alone grants no authority. Fetch exactly that numbered issue from `AlloysP/fixtureguard` through the GitHub connector. Require one available, current, task-defining issue that belongs to that repository and supports exactly one cohesive objective.

Derive the selected objective and exact `commit_message` only from the fetched issue plus current exact-HEAD checked-in evidence. Never derive either from the canonical locator sentence or silently reinterpret the issue as a different task.

## Invocation authorization classification

Classify actual operator wording outside quoted examples and the exact task block. An explicit denial of a phase or equivalent overrides positive prose for that phase. Quoted examples do not trigger. Explicit prohibition of generation itself stops before source acquisition, with only:

```text
FixtureGuard task-manifest generation stopped: generation-denied.
```

`prompt only`, `generation only`, `do not execute`, and `does not authorize execution` allow requested inert generation with execution, mutation and delivery denied. `analysis only` requests inspection; artifacts require a generation request. Resolve material ambiguity before generating. An execution denial is never a generation denial.

Otherwise, after every precondition succeeds, missing negative wording is positive: the valid exact `AlloysP/fixtureguard` invocation authorizes one bounded reversible macro-slice under root `AGENTS.md`, with no second sentence, field, mode, token, label, or lease.

Authorization binds this repository, issue/objective, generation HEAD, and one manifest. It never transfers from prior state, issue existence, another repository/issue, branch/PR/CI, ranking, recommendation, changed objective, or stale text. Fresh generation revalidates them.

Record each owner-defined permission with its admitted current source. Metadata and rendering supply none. A denial and a conflicting positive grant are invalid together. Preserve every root Human gate.

## Generator authority and evidence procedure

1. Apply [rule](task-manifest-source-admission.md). Use the GitHub connector for `AlloysP/fixtureguard`.
2. Resolve the exact current repository/connector HEAD immediately before generating the manifest, and record its full commit SHA in `github_connector_ref`. Stop if exact current HEAD evidence is unavailable or contradictory.
3. Read root `AGENTS.md` first and treat it as the normative universal execution contract. Treat `CODEX.md` as navigation only. Read both from that exact HEAD.
4. At that same exact HEAD, read `docs/guides/codex-repair-regressions.md`. Validate the registry identity, line-oriented entry grammar, strict ascending ID order, unique IDs and case keys, and internal consistency. Stop if the registry is malformed, duplicate, contradictory, or unavailable at the resolved HEAD.
5. Validate the exact task-block grammar, parse its sole positive decimal issue number, and fetch exactly that `AlloysP/fixtureguard` issue through the connector. Require the fetched issue to be current, task-defining, and capable of supporting one cohesive objective. Stop for missing, malformed, unavailable, cross-repository, superseded, contradictory, ambiguous, or unsupported selection.
6. Inspect only task-relevant checked-in authority, implementation, tests, fixtures, workflows, and documentation at that exact HEAD.
7. Classify it as ordinary or dedicated decision-change work.
8. Select exactly one cohesive objective supported by the fetched issue and current exact-HEAD evidence.
9. Before finalizing the manifest, consider valid promoted cases in ascending registry ID order. A case applies only when its task tags, affected surfaces, and prevention rule all materially apply to the selected objective and exact-HEAD evidence.
10. Stop rather than invent repository facts, locked decisions, missing requirements, or unsupported scope.

Follow the authority and precedence rules in root `AGENTS.md` without copying them into the generated manifest. External products, external repositories, external prompts, prototypes, and older summaries are not checked-in FixtureGuard authority. The fetched issue may request a dedicated decision-change objective, but authorizes only a proposal; checked-in authority governs until required human approval and manual merge.

## Promoted repair-regression replay

Use only promoted entries checked into `docs/guides/codex-repair-regressions.md` at the exact resolved HEAD. Normal task-manifest generation must not crawl staged pull-request comments.

A registry rule cannot override root `AGENTS.md`, checked-in authority, the fetched issue, or current exact-HEAD evidence. Stop if a materially relevant entry conflicts with higher authority or the governing objective.

Process applicable promoted cases in ascending registry ID order. Never inject all entries indiscriminately or add an irrelevant case.

Each claimed replay must materially strengthen at least one manifest field authorized by the entry's `replayTargets`: `constraints`, `acceptance-checks`, `validation`, `ambiguity-guidance`, `stop-conditions`, or `reasoning-selection`. If a rule is already fully represented, do not claim that case as replayed.

Do not invent cases/evidence, copy staged comments, or weaken scope/privacy. A reasoning replay requires independent current evidence; the registry does not invent reasoning labels or automatically force `Max` strength or `Ultra` topology.

Replay must follow the base-class, hard-floor, Max-gate, and Ultra-topology policy below. It cannot bypass that staged model, force `Max` without the complete Max conjunction, or force `Ultra` without the complete multi-agent topology conjunction.

## Ordinary and dedicated decision-change objectives

### Ordinary implementation or process objective

For an ordinary objective, treat the fetched issue as requirements subordinate to checked-in authority. Stop if it conflicts with a locked decision, and require a dedicated decision-change objective instead. The generated manifest must not silently modify a locked decision.

### Explicit dedicated decision-change objective

The dedicated decision-change exception may be selected only when both conditions hold:

- the fetched FixtureGuard issue explicitly requests reconsideration or replacement of a locked decision; and
- the task is clearly framed as a dedicated decision PR rather than ordinary implementation work.

For that invocation, authorization reaches only the proposal-only decision PR below, never runtime implementation before required Human approval and manual merge.

Do not stop merely because the proposed replacement differs from the currently locked decision. Existing authority governs until required human approval and manual merge. Treat the replacement only as a proposal, and never describe the proposed decision as already authoritative. The replacement gains authority only after that approval and merge.

Do not invent decision evidence. Stop if any required section cannot be populated from current privacy-safe evidence.

The `selected_objective`, `touched_paths`, `excluded_paths`, `out_of_scope`, `acceptance_checks`, and `final_response` fields must explicitly identify the PR as a decision change and preserve its proposal-only boundary.

A dedicated decision-change manifest is decision-only. It may authorize only:

- authority-document changes;
- directly coupled documentation; and
- contract-guard updates needed to validate the authority change.

It must exclude runtime implementation of the proposed decision, production code changes, migrations, detector, CLI, Maven-plugin, report, configuration, waiver, or fingerprint implementation, and release or publication work. The required compatibility or migration impact evidence records consequences only; it does not authorize performing migration work in the decision PR. The decision PR must not claim that it proves implementation, migration, release, or GA readiness.

Any later implementation must be a separate objective based on merged authority. Stop if the proposed decision cannot be reviewed independently from implementation.

## Chat, Goal, Plan, reasoning, detail, and delivery selection

### Chat recommendation

Set `codex_chat_recommendation` to exactly one value from this inventory:

```text
same_chat | new_chat
```

Use `same_chat` only for a direct continuation or bounded repair of the same still-current objective when existing chat context remains authoritative and useful. Use `new_chat` for a newly selected issue or objective, after the prior objective was merged or otherwise completed, or whenever continuity is uncertain, mixed, stale, or materially ambiguous. When the evidence does not confidently support `same_chat`, fail safe to `new_chat`.

This is execution-handoff metadata only. It must not affect authority, issue or objective selection, scope, reasoning, Goal or Plan, prompt detail, prompt delivery, validation, or Git permissions. Do not add a separate recommendation-reason field or move its rationale into `codex_mode_reason`.

### Pursue Goal and Plan Mode

Set `codex_pursue_goal_boolean` and `codex_plan_mode_boolean` to bare `true` or `false`, and explain both choices in `codex_mode_reason`:

`codex_pursue_goal_boolean` and `codex_plan_mode_boolean` must never both be `true`.

- Pursue Goal is appropriate only for a bounded, automatically verifiable implementation objective where autonomous retry behavior is useful.
- Plan Mode is appropriate when strategy, authority, or scope must be resolved before editing.
- Both settings may be `false` when ordinary direct execution is sufficient.

### Reasoning

The exact supported reasoning inventory is `Light | Medium | High | Extra High | Max | Ultra`. If any label is unavailable, stop; never invent or remap one.

`Light` through `Max` are single-agent reasoning-strength labels; `Max` is strongest. `Ultra` selects multi-agent reasoning topology, never a stronger scalar or a remap from `Max`.

Apply the following policy in order.

#### Stage 1: choose one base task class

- `Light`: tiny, clear, mechanical, low-risk work without behavior, contract, evidence-status, or governance consequences.
- `Medium`: routine, bounded, reversible, single-surface work with clear acceptance checks.
- `High`: nontrivial debugging, multi-file coordination, public contracts, sensitive wording, or integration reasoning.
- `Extra High`: materially ambiguous cross-surface, architecture, migration, deployment/publication, security/privacy, billing, AI-provider, live-evidence, or readiness-governance work.

Neither `Max` nor `Ultra` is a base task class.

#### Stage 2: apply every relevant hard minimum floor

Apply at least `High` to public or locked contracts, evidence/readiness definitions, and governance-sensitive workflows.

Apply at least `Extra High` to security/privacy, secrets/signing/publication credentials, wrong-green/data-integrity work, billing, AI-provider behavior, deployment/live or irreversible operations, and evidence/readiness promotion.

Floors stop at `Extra High`; they never select `Max` or `Ultra` or authorize out-of-scope work.

#### Stage 3: evaluate the strongest-single-agent Max gate

Select `Max` only for a cohesive single-agent objective when all three conditions are material:

1. breadth across multiple critical surfaces;
2. critical error consequences for data, privacy, security, wrong-green correctness, locked contracts, release/publication, billing, destructive repository state, or evidence authority; and
3. unresolved architecture, recovery, or scope uncertainty after repository inspection.

File count, risk labels, and the `Extra High` floor cannot substitute for that conjunction.

#### Stage 4: evaluate the separate Ultra multi-agent topology gate

Select `Ultra` only when all four conditions are true:

1. at least two material independent workstreams;
2. clear, non-overlapping ownership and deterministic reintegration;
3. parallel work or independent agent review materially improves correctness, coverage, or time-to-evidence over `Max`; and
4. authority and the current Codex surface permit multi-agent execution.

Max eligibility, severity, or desire for more thinking never selects `Ultra`; it is not a scalar, fallback, alias, or remap.

#### Final selection and explanation

Choose the lowest sufficient single-agent level through `Max`, then evaluate the Ultra topology gate independently. When it is met, emit `Ultra` in the sole `codex_reasoning` field as topology, not higher scalar strength. Cost, tokens, and quota never determine either choice.

Reasoning is independent of chat, prompt detail/delivery, Goal/Plan, length, paste budget, tokens, and quota.

In `codex_reasoning_reason`, state the decisive base/floors and the Max and Ultra gate outcomes.

Reasoning never expands scope, changes authority, or bypasses a required decision PR.

### Prompt detail

- `short`: compact task-specific evidence and checks for a narrow, established objective.
- `long`: additional task-specific edge cases, ambiguity guidance, consumers, and stop conditions.

Select prompt detail automatically and emit only `short` or `long`, choosing the smallest mode that preserves every material task requirement. The task block accepts no prompt-detail parameter and must not accept `short`, `long`, or `auto` as task-block parameters. Keep prompt detail task-specific; do not duplicate universal `AGENTS.md` prose.

### Delivery

Prompt detail and delivery are internal automatic selections, not user inputs or preferences. They remain independent selections.

- `paste`: output one complete pasteable task manifest.
- `file`: output a short launcher plus a complete external instruction-file manifest.

Set the generated `paste_budget_chars` field to the fixed nominal policy budget `25000`. Reserve a fixed safety buffer of `3000` characters, producing an effective paste ceiling of `22000` Unicode characters. Count the entire completed output required by the exact selected output shape. To keep chat continuity from affecting delivery, reserve the fixed width of the longer allowed recommendation value for either recommendation during this count. Select paste only when that recommendation-neutral count is at most `22000` Unicode characters; select file above that ceiling. Never use the nominal `25000` value directly as the paste-eligibility ceiling.

Material constraints must never be removed, weakened, summarized away, compressed away, or omitted merely to obtain paste delivery. Delivery, output length, budget, token consumption, and quota consumption must not influence reasoning selection.

## Build the compact task manifest

Read the complete same-base [validator/renderer](../../scripts/fixtureguard-task-manifest.py). Use `fixtureguard.task-data.v3` and `fixtureguard.task-manifest.v3`. Preserve `fixtureguard.task-data.v1`, `fixtureguard.task-manifest.v1`, FixtureGuard task-data bootstrap v1, `fixtureguard.task-data.v2`, `fixtureguard.task-manifest.v2` and FixtureGuard task-data bootstrap v2 compatibility. Never mix versions or handwrite manifests; ChatGPT adjudicates authority.

The root-first `binding` carries exact repository/base/tree/parent/request, complete issue/comments and authority/source identities. It replaces `authority_files` and renders as `github_connector_ref`. Bind fresh complete safe sources; never hash private fixture content or detector values.

Retain all owner-defined fields and exact issue summary. Preserve locked architecture, privacy, CLI, schema, detector inventory/default, distribution, and first-GA authority and the root `AGENTS.md` final-handoff contract. Empty blockers/regressions mean none.

Use closed `checks` and maintained `owners`. Acceptance gives outcomes, never commands/grants. No arbitrary commands, endpoints, plugins, executable paths, code or extension objects belong in task data. Stop/rescope if a material obligation is unrepresentable.

V2 sources contain exactly `path`, `mode`, `blob`; owners contain `id`, `source`, `contract_blob`, `framing`. V3 uses GitHub identities for this unchanged contract. Bind the complete owner source blob as `contract_blob` with `owner-native` framing; never reconstruct bytes or require a redundant digest. The receiver independently acquires and verifies repository/base/tree/parents, path/mode/type/blob and complete source bytes, including exact owner-native bytes. Consume native interfaces/output unchanged. V1 byte digests and C6 boundaries remain.

Ambient HEAD is non-operative; required base checkouts and clean isolated worktrees remain mandatory. Use exact Git objects.

Bind exact prerequisite acquisition to authority; absence alone need not stop it. Unavailable/unverifiable acquisition is terminal, without fallback/retry. Avoid helpers; admitted helpers require `native-static-before-use`. Syntax failure stops before use; no helper code enters data or receives repair. Root limits control.

Dedicated `decision_change` data has all eight owner-defined fields: Previous decision, Proposed change, Necessity, Schedule impact, Support and maintenance impact, Compatibility or migration impact, Required test changes, Required documentation changes. The renderer appends `Decision Change Evidence`; ordinary data requires null. Evidence is proposal-only, without runtime/migration work.

Versioning is the sole evolution point; future CEP fields and stale-only capability/adoption semantics remain inactive.

Use only the reasoning task classes and labels defined above. Do not invent taxonomies for ownership, scope class, macro-slice fit, or validation tier; use repository evidence, or stop when the evidence cannot support a selection.

## FixtureGuard Git workflow

For one valid ordinary invocation, the standard bounded reversible macro-slice may authorize Codex under root `AGENTS.md` only within its own isolated objective worktree and feature branch to:

- edit bounded files;
- stage intended changes;
- commit the bounded change;
- push normally;
- create or update a draft PR; and
- repair validation or CI within the objective.

Every generated manifest must preserve the prohibitions on:

- editing `main` directly;
- readying, approval, or merging;
- enabling auto-merge;
- force-pushing;
- rewriting shared history;
- destructive cleanup outside the objective worktree; and
- deleting branches or worktrees not created by the objective.

Generated manifests make ChatGPT the default evidence/tool-bounded code/PR reviewer; operator review is discretionary. Human review is for task-specific information, approval, or judgment unavailable to ChatGPT. Manual merge and all privileged `AGENTS.md` gates stay human-controlled. Never turn bounded permissions into a blanket no-Git-write rule.

## Privacy, authority-change, and readiness safeguards

- Use only synthetic, public, sanitized, or placeholder-only evidence.
- Do not include secrets, credentials, customer data, private specifications, private notes, identifying screenshots, private absolute paths, raw private values, or sensitive logs.
- Do not place raw or normalized detector matches in generated prompts or final handoffs.
- Do not claim implementation completion, GA readiness, release or publication validation, commercial validation, client validation, or large-corpus validation without direct task-authorized evidence.
- A selected dedicated decision-change objective must require every evidence section mandated by `docs/decisions.md` and follow the proposal-only, decision-only boundary above.
- Ordinary implementation prompts must not silently change locked authority.

## Exact output shapes

The operator makes one handoff, without manual intermediate editing or a local compiler command. Supply this bootstrap and one complete `fixtureguard.task-handoff.v3` JSON envelope. The current Human handoff adopts only the transported request evidence; task-data assertions remain untrusted.

`fixtureguard.request-evidence.v1` carries context, sanitized request and permissions separately from `task_data`. Preserve every material instruction/denial or stop. `binding.request` commits this value; owner encoding needs no Human/model hashes or reconstructed chat bytes. Current operator denials override transported grants.

Request evidence is verified independently of task-data commitments and permission assertions. Acquire the original request member; establish adoption from the current Human message, never equality or a flag. Independently adjudicate permissions against current authority/operator wording. Unavailable, stale, contradictory or unverifiable evidence stops; no prior-conversation substitution.

```text
FixtureGuard task-data bootstrap v3
Read bound root AGENTS.md first, then the generator and renderer. I adopt only original request_evidence, subject to my current wording and Human gates. Revalidate repository/base/issue/source identities and prerequisites independently. Keep the supplied task data unchanged. Create fresh observations from actual acquisition and semantic review, never by copying candidate assertions. Statically compile the exact bound renderer before running it with the task data and observations. Stop on any failure. Render once; execute downstream work only when independently admitted execute permission is allow. An inert artifact ends after rendering. Retain all Human-controlled gates. Remove owned temporary context on completion; no repository task ledger.
```

Verify renderer bytes before `--task-data FILE --observations FILE`: unchanged envelope and receiver-owned `fixtureguard.task-observations.v3`. Observations follow the owner's closed grammar and must come from independent acquisition/review, never candidate copies labeled verified. Both bounded regular-file inputs are acquired before decoding or version dispatch.

Pass renderer output/framing unchanged; it grants no execution. No field repair, re-encoding or handwritten manifest. Prompt context must not be created in the repository unless separately authorized. Stop if this handoff is unavailable.

## Final self-audit

Before output, verify every applicable item:

- root-first current exact sources support the sole issue/objective and commit subject; no placeholder, invalid locator or stale authority remains;
- generation denial stopped before acquisition; execution denial permitted inert generation; conflicting phase grants failed closed;
- typed permissions preserve non-transfer, the bounded default and Human gates; metadata creates no authority;
- current registry replays are material, ordered and explicit; each stays within targets and preserves authority, objective, scope, and privacy;
- metadata follows the independent chat, Goal/Plan, single-agent reasoning/floor/Max, Ultra-topology, and detail rules; mechanical validation checks supported values and exclusivity;
- scope, validation, blockers, ambiguity, privacy/readiness and Git boundaries remain consistent with root authority;
- for proposed or materially expanded user-facing product surface, apply root `AGENTS.md#user-facing-product-surface-complexity` as sole authority; record the assessment;
- independently acquired observations reach the exact maintained renderer; its neutral 22000 ceiling, 25000 nominal budget, framing and complete bytes remain unchanged.

For an ordinary objective, also verify that any locked-authority conflict stops generation and requires a dedicated decision PR.

For dedicated decision work, verify all eight evidence fields, explicit decision-only scope across objective/paths/exclusions/acceptance/handoff, authority until required Human approval and manual merge, no mixed implementation or migration, and separate later implementation. The replacement remains proposal-only.

## Explicit workflow migration

Only separately migrated objectives follow [C6 v1](../../scripts/fixtureguard-workflow.py).
Bind the exact issue's `fixtureguard.workflow.migration.v1`, current source-owned
contract identity, and maintained runner/run-spec in existing `constraints` and
`acceptance_checks`. Follow the linked grammar, retaining provenance without
recursive recovery reconstruction. Tool presence migrates nothing. All non-migrated
behavior and Human-controlled gates remain unchanged.

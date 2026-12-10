# Codex navigation

Work in this repository starts with [AGENTS.md](AGENTS.md). It is the normative
workflow contract; this file is navigation only.

Project-wide mutable implementation, recovery, validation, blocker, release,
and readiness facts live only in the non-authoritative
[current-status summary](docs/current-status.md). That summary is evidence-backed
and subordinate; it never overrides authority or authenticates a commit.

1. Confirm `AlloysP/fixtureguard`, the approved origin, authentication, a clean
   intended base, and an isolated non-`main` worktree.
2. Read the governing objective and every task-relevant authority file in full.
3. Keep the diff bounded, preserve privacy and wrong-green boundaries, run all
   required positive and expected-red checks, and inspect the staged diff.
4. Ready an eligible pull request or execute its normal merge only under D012's
   separate explicit Human authorization for that exact operation, PR, base,
   HEAD, and scope after all prerequisites are satisfied. Never approve a
   pull request, enable auto-merge, merge without that grant, force-push,
   rewrite shared history, edit `main`, mutate repository settings, or
   disturb worktrees you did not create.

## Authority and contract map

- [Decisions](docs/decisions.md) record adopted product and governance
  authority.
- [First-GA milestone](docs/milestones/first-ga.md) owns the normative cut line
  and gates.
- [Architecture](docs/architecture.md) owns module responsibilities and
  dependency direction.
- [Scan](docs/reference/scan-contract.md),
  [configuration](docs/reference/configuration-v1.md),
  [waiver](docs/reference/waiver-file-v1.md),
  [public contracts](docs/reference/public-contracts.md),
  [privacy and fingerprints](docs/reference/privacy-and-fingerprints.md),
  [JSON](docs/reference/report-schema-v1.md),
  [text](docs/reference/text-report-v1.md),
  [SARIF](docs/reference/sarif-report-v1.md),
  [CLI](docs/reference/cli.md), and
  [Maven](docs/reference/maven-plugin.md) references own their exact public
  contracts.

If coequal authority files conflict, stop and request rescoping. Do not infer
authority from status prose, implementation, tests, guards, CI, an issue, or a
candidate-local assertion.

## Process guides

### Task-manifest generator

Use the [FixtureGuard Codex prompt generator](docs/guides/codex-prompt-generator-template.md) as a ChatGPT-side task-manifest generator that turns a small task block and current repository evidence into a bounded Codex manifest. `AGENTS.md` remains normative; generated manifests provide task-specific evidence and do not replace universal repository rules.

Under its Simple bounded default, a valid exact-repository/current-HEAD/current-issue invocation without actual same-request non-execution wording is itself one-shot authorization for one ordinary reversible macro-slice; no second permission sentence is required. Explicit negative wording wins, authorization is non-transferable, decision changes stay proposal-only, and every `AGENTS.md` Human-controlled gate stays unchanged.

### Repair-regression memory

The [repair-regression memory guide](docs/guides/codex-repair-regression-memory.md) defines the review and promotion process, and the [promoted repair-regression registry](docs/guides/codex-repair-regressions.md) is subordinate process guidance rather than product authority. Task-manifest generation selectively replays only materially relevant promoted cases. Review-time staging is activated by external ChatGPT project instructions, not repository runtime automation.

### Project-progress estimation

Use the [FixtureGuard project-progress estimation prompt](docs/guides/project-progress-estimation-prompt.md) as a periodic ChatGPT-side remaining-engineering-effort estimation aid. It returns one evidence-based low-to-high engineer-day range with confidence against the complete currently admitted locked first-GA engineering scope. The guide neither replaces repository authority nor proves GA or commercialization readiness.

### CEP-030 conversation tools

Use the [CEP-030 conversation-tool locator](docs/guides/cep-030/README.md)
only at a genuine main-conversation switch. Its checkpoint selects exactly one
of trajectory analysis, workflow-weakness discovery, both as independent
operations, or neither, based on current decision value. The
[workflow-weakness discovery prompt](docs/guides/cep-030/workflow-weakness-discovery-prompt.md)
also remains separately invocable by explicit user request outside that
checkpoint.

The [context-carry prompt](docs/guides/cep-030/context-carry-prompt.md) remains
separate CEP-023 evidence transport, used independently only when minimum
continuation context is unavailable at the destination. It is not a checkpoint
outcome or an alias for trajectory analysis. Conversation-closeout improvement
selection remains a separate tool invoked only when the user separately
requests it. None of these read-only aids grants authority or invokes another
prompt family.

### Human validation queue

Use the [Human Validation Queue](docs/guides/human-validation-queue.md) only for a
verified gap that cannot be resolved by available automated evidence and
genuinely requires Human information, approval, or judgment. It is not a
readiness, release, or GA ledger.

### First-GA operator playbook

Use the [first-GA operator playbook](docs/guides/first-ga-operator-playbook.md)
only as subordinate stage-local handoff guidance for D024–D030. Its evidence
rows, local qualification, and verification results authorize no source
nomination, cleanup, hosted mutation, credential use, publication, audit
`PASS`, readiness, release, or GA transition.

### Conversation-closeout improvement selection

Use the [FixtureGuard conversation-closeout improvement-selection prompt](docs/guides/conversation-closeout-improvement-selection-prompt.md) as ChatGPT-side closeout analysis and selection tooling. `AGENTS.md` remains normative, and the guide's single recommendation does not authorize implementation or provide repository authority.

## Common local validation

```text
[Local] bash -n mvnw
[Local] bash -n scripts/docs-check.sh
[Local] bash -n scripts/package-check.sh
[Local] bash -n scripts/privacy-check.sh
[Local] test -x mvnw
[Local] test -x scripts/docs-check.sh
[Local] test -x scripts/package-check.sh
[Local] test -x scripts/privacy-check.sh
[Local] ./scripts/docs-check.sh
[Local] ./scripts/privacy-check.sh
[Local] ./mvnw --version
[Local] ./mvnw -B -ntp -pl fixtureguard-core -Dtest=DocumentationConfigReportSchemaConsistencyEvidenceTest test
[Local] ./mvnw -B -ntp verify
[Local] ./scripts/package-check.sh
[Local] ./scripts/first-ga-candidate-check-test.sh
[Local] ./scripts/first-ga-candidate-check.sh
[Local] ./scripts/first-ga-local-readiness-test.sh
[Local] ./scripts/first-ga-local-readiness.sh
[Local] git diff --check
```

The governing objective may require additional focused or negative checks.
Passing validation is evidence only for the exact tested state and is never
release, publication, external-validation, audit, readiness, or GA authority.

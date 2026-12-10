# FixtureGuard promoted repair-regression registry

Registry identity: `fixtureguard.repair-regression.registry.v1`

Promoted entry count: 9

ChatGPT is the default code and pull-request reviewer for repair-regression
promotions and performs every such review that authoritative evidence and
available tools permit. Operator code and pull-request review is discretionary.
Human review is requested only for specific information, approval, or judgment
unavailable to ChatGPT. Every repair-regression promotion remains a separate
bounded pull request whose integration follows D012's separate operation-specific
authorization. Staged comments and unmerged proposals do not belong here.

The registry is subordinate process guidance. It never overrides root `AGENTS.md`, checked-in authority, the governing objective, or current repository evidence.

## Entry grammar

Entries use this exact line-oriented Markdown grammar:

```text
## RR-NNNN — <concise title>
- case-key: <unique lowercase ASCII kebab-case key>
- cause: <one fixtureguard.repair-regression.v1 cause token>
- task-tags: <nonempty, duplicate-free, lexically sorted lowercase ASCII kebab-case values separated by comma-space>
- affected-surfaces: <nonempty, duplicate-free, lexically sorted lowercase ASCII kebab-case categories separated by comma-space>
- source-prs: <nonempty, duplicate-free, numerically sorted #N references separated by comma-space>
- prevention-rule: <concise privacy-safe general rule>
- replay-targets: <nonempty, duplicate-free, lexically sorted replay-target tokens separated by comma-space>
- promotion-reason: <immediate eligibility or repeated-case evidence>
- privacy-review: <safe evidence classification>
```

Identifiers are unique and appear in strict ascending `RR-NNNN` order. Case keys are unique. The source pull requests are privacy-reviewed repository references, not copied repair logs.

Every entry must exclude raw or normalized matches, fixture content, snippets, private absolute paths, secrets, credentials, private identifiers, sensitive causes, sensitive logs, and identifying material. Promotion records only safe normalized process evidence.

## RR-0001 — Authority implementation-status drift
- case-key: authority-implementation-status-drift
- cause: authority-inconsistency
- task-tags: decision-change, implementation-status, multi-document-authority
- affected-surfaces: authority-documents, milestone-status, static-documentation-guard
- source-prs: #42
- prevention-rule: reconcile current implementation-status statements across every affected authority document and coupled guard; do not validate only the newly added decision section
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate authority contradiction
- privacy-review: safe non-sensitive repository process evidence only

## RR-0002 — Threat-model evidence-family omission
- case-key: threat-model-evidence-family-omission
- cause: privacy-or-wrong-green
- task-tags: decision-change, privacy-boundary, threat-model, wrong-green
- affected-surfaces: authority-documents, documentation-guard, privacy-contract, wrong-green-contract
- source-prs: #61
- prevention-rule: reconcile every evidenced unobservable event family across the selected threat model and its coupled guard before claiming retained fail-closed coverage
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate wrong-green eligibility
- privacy-review: safe non-sensitive repository process evidence only

## RR-0003 — Direct-nomination phase replacement gap
- case-key: direct-nomination-phase-replacement-gap
- cause: privacy-or-wrong-green
- task-tags: control-isolation, race-safety, selection, wrong-green
- affected-surfaces: fixture-selection, identity-revalidation, wrong-green-contract
- source-prs: #65
- prevention-rule: carry and revalidate each direct nomination's identity and state across validation and collection so a stable replacement cannot be loaded or downgraded to transitive exclusion.
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate wrong-green eligibility
- privacy-review: safe non-sensitive repository process evidence only

## RR-0004 — Merged decision retains proposal status
- case-key: merged-decision-retains-proposal-status
- cause: authority-inconsistency
- task-tags: decision-change, post-merge-status
- affected-surfaces: authority-documents, documentation-guard
- source-prs: #79
- prevention-rule: write decision-PR repository content for its post-merge adopted state while keeping proposal-only lifecycle wording in PR metadata, and validate that merged main contains no stale unmerged-proposal status
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate authority contradiction
- privacy-review: safe non-sensitive repository process evidence only

## RR-0005 — Shallow-checkout base-object assumption
- case-key: shallow-checkout-base-object-assumption
- cause: validation-gap
- task-tags: ci, documentation-guard, shallow-checkout
- affected-surfaces: continuous-integration, documentation-guard, objective-scope-validation
- source-prs: #110, #113
- prevention-rule: when a contract guard depends on a locked base commit, validate full-history diffs and shallow checkouts by binding raw current-commit parent metadata to the exact locked base without treating missing history as success
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: repeated-case evidence across distinct pull requests #110 and #113
- privacy-review: safe non-sensitive repository process evidence only

## RR-0006 — Mixed shallow state accepted as full history
- case-key: shallow-full-history-envelope-wrong-green
- cause: privacy-or-wrong-green
- task-tags: candidate-validation, provenance-validation
- affected-surfaces: documentation-guard, provenance-validation
- source-prs: #142
- prevention-rule: require an explicit non-shallow repository state before accepting a full-history provenance envelope and reject shallow states that retain the locked base object
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate wrong-green eligibility
- privacy-review: safe non-sensitive repository process evidence only

## RR-0007 — Contradictory positive claims accepted by guard
- case-key: prohibition-guard-contradictory-positive-gap
- cause: privacy-or-wrong-green
- task-tags: documentation-guard, process-contract, wrong-green
- affected-surfaces: documentation-guard, process-guidance, wrong-green-contract
- source-prs: #162
- prevention-rule: when a static guard requires prohibition wording, also reject contradictory positive permission or authority claims and validate representative conflicting-positive expected-red cases
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate wrong-green eligibility
- privacy-review: safe non-sensitive repository process evidence only

## RR-0008 — Short status token boundary gap
- case-key: short-status-token-boundary-gap
- cause: privacy-or-wrong-green
- task-tags: documentation-guard, regex-boundary, wrong-green
- affected-surfaces: documentation-guard, wrong-green-contract
- source-prs: #173
- prevention-rule: when normalized prose guards match short status tokens, preserve leading and trailing whole-token boundaries and validate prefix-collision nonmatches plus initial- and later-sentence prohibited positive claims
- replay-targets: acceptance-checks, validation
- promotion-reason: immediate wrong-green eligibility
- privacy-review: safe non-sensitive repository process evidence only

## RR-0009 — Non-strict required-check equivalence gap
- case-key: non-strict-required-check-equivalence-gap
- cause: privacy-or-wrong-green
- task-tags: ci, post-merge-validation, required-status-checks, wrong-green
- affected-surfaces: continuous-integration, repository-integration, wrong-green-contract
- source-prs: #197
- prevention-rule: before removing post-merge validation as redundant, verify that the required pre-merge gate enforces latest-base equivalence; otherwise retain materially distinct post-merge validation or stop for an explicitly authorized integration-policy change
- replay-targets: acceptance-checks, constraints, validation
- promotion-reason: immediate wrong-green eligibility
- privacy-review: safe non-sensitive repository process evidence only

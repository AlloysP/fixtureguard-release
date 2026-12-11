# FixtureGuard decision register

Project-wide mutable implementation, recovery, validation, blocker, release, and
readiness facts are recorded only in the non-authoritative
[current-status summary](current-status.md). The adopted decisions and their
historical decision evidence below remain authoritative regardless of that
summary.

Status: locked first-GA authority for FixtureGuard / P038. This register specifies intended behavior and boundaries; it does not claim that they are implemented or validated in a release.

## D001 — Identity, platform, and posture

- Product: `FixtureGuard`.
- Project: `P038`.
- Repository: `AlloysP/fixtureguard`.
- Java package and Maven group: `dev.fixtureguard`.
- Planned language baseline: Java 21.
- Planned build entrypoint: Maven Wrapper pinned to Maven 3.9.x.
- Development posture: private during development.
- Planned local-core license: Apache-2.0.
- Product posture: local-first and offline.

FixtureGuard has no backend, hosted analysis, accounts, billing, telemetry, uploads, dashboard, centralized policy, or raw private-data retention. The license, build, release, and publishing files are deliberately outside this authority-only change.

## D002 — Planned module architecture

The planned root reactor has exactly these modules:

- `fixtureguard-core`
- `fixtureguard-cli`
- `fixtureguard-maven-plugin`

The dependency direction is:

```text
fixtureguard-cli -> fixtureguard-core <- fixtureguard-maven-plugin
```

`fixtureguard-core` owns selection, detectors, safe-value classification, the policy/config domain model, privacy-safe fingerprints, waivers, immutable findings, canonical reports, deterministic sorting, and JSON/text/SARIF renderers. It must not depend on Picocli, Maven APIs, network services, hosted infrastructure, or `System.exit`.

`fixtureguard-cli` owns arguments, CLI configuration-location mapping, destinations, console behavior, exit mapping, and shaded-JAR packaging. Core owns configuration resolution and the CLI must not duplicate those semantics.

`fixtureguard-maven-plugin` owns a thin aggregator `check` goal, Maven parameter and lifecycle mapping, and failure/error mapping. It delegates scanning semantics to core.

## D003 — First-GA input boundary

The first-GA scanner accepts explicitly nominated repository-relative fixture, mock, example, and test-resource paths. Selection and output are deterministic. Supported inputs are strict UTF-8 text files with these extensions:

```text
.json .yaml .yml .xml .properties .csv .txt .http .sql
```

Git history, archives, and binary inputs are outside first GA. Missing configured paths, zero selected supported files, invalid UTF-8, unreadable files, escaping symlinks, unsupported oversized inputs, and any incomplete scan are errors rather than clean results.

## D004 — First-GA detector inventory and defaults

The locked detector inventory is:

| Detector category | Conceptual detector ID | First-GA default | Required boundary |
| --- | --- | --- | --- |
| Email | `email` | enabled | exclude reserved/example domains |
| Payment card | `payment_card` | enabled | require Luhn and exclude synthetic-test values |
| IBAN | `iban` | enabled | require mod-97 |
| Public IPv4 | `public_ipv4` | opt-in | exclude private, reserved, and documentation ranges |
| French phone | `fr_phone` | opt-in locale pack | French scope only |

These are stable public conceptual identifiers only. They define no implementation class, registry, serialized JSON object, or additional grammar. This remains a deliberately bounded accidental-data check, not an assertion that every private-data category can be detected. D013 locks the sole first-GA severity.

## D005 — Waiver semantics

First GA supports exact-fingerprint waivers. Every waiver requires a nonblank reason and an ISO expiry. An active waiver remains visible in output but does not fail the check. An expired waiver does not suppress its finding: it remains a finding and produces the finding exit outcome after a complete scan.

D017 locks the exact `fixtureguard.waivers.v1` file grammar and its explicit `waiverFile` linkage without changing these D005 semantics.

## D006 — Findings and reports

Findings are immutable. Per-finding output may contain only:

- detector ID;
- severity;
- repository-relative path;
- line;
- column;
- safe fingerprint;
- waiver state; and
- category-only message.

The canonical deterministic JSON report identifier is `fixtureguard.report.v1`. Text/console and SARIF output are derived from the same core report model. D013 defines semantic coordinates, the sole first-GA severity, category messages, and canonical ordering. D016 defines the exact canonical JSON object and byte grammar; D022 defines the exact SARIF mapping; it did not itself implement a renderer, and subsequent bounded core work implements the direct renderer.

## D007 — CLI and exit behavior

The locked public command forms are:

```text
fixtureguard check --config fixtureguard.yml
fixtureguard version
```

Exit outcomes are:

- `0`: the scan completed and there is no active finding.
- `1`: a complete scan produced one or more unsuppressed findings or findings with expired waivers.
- `2`: invalid configuration, incomplete or unreadable input, malformed usage, or tool failure.

D017 locks the exact configuration grammar and no-auto-discovery rule without adding a command or argument. Output destinations and any additional argument grammar remain deferred unless explicitly locked by a later decision PR.

## D008 — Privacy and fingerprints

Raw or normalized matched values may exist only transiently inside detector evaluation. They must never enter findings, logs, exceptions, errors, reports, SARIF, snapshots, fingerprints, waiver files, pull-request text, handoff text, test names, or assertion messages. Snippets, candidate or normalized lengths, parsed detector values, neighboring content, credentials, absolute private paths, and sensitive exception content are also prohibited from those surfaces.

Fingerprints are deterministic, versioned, value-independent, based only on safe structural context, and narrowly documented. They never hash a raw or normalized match or a snippet. D013 is the dedicated privacy-reviewed decision for the first-GA algorithm and exact safe structural inputs.

Only synthetic, public, sanitized, or placeholder material may be checked in or used in development artifacts.

## D009 — Wrong-green prevention

A clean result is valid only after a complete scan. Each of the following is an error and maps to exit `2`, never `0`:

- a missing configured path;
- zero selected supported files;
- invalid UTF-8;
- an unreadable file;
- a symlink that escapes the permitted repository boundary;
- an input that exceeds the supported size threshold; or
- any other condition that leaves the scan incomplete.

D014 defines the selected-fixture numeric size threshold and exact measurement,
boundary, failure, race, and diagnostic semantics. D017 separately defines
configuration and waiver control-file limits and failure semantics, and D018
defines the supported filesystem capability and threat boundary. D020 and D021
define the CLI and Maven failure projections. None of those later decisions
permits incomplete input to become a clean or partial result.

## D010 — Distribution direction

The eventual first-GA distribution targets are a shaded CLI JAR through GitHub Releases and the Maven plugin through Maven Central. This decision does not add or validate release, publication, signing, or repository configuration.

## D011 — Explicit product exclusions

First GA excludes:

- detect-all-PII, compliance, and anonymisation claims;
- names, addresses, birth dates, and fuzzy free text;
- ML, NLP, and LLM techniques;
- custom regular expressions and detector plugins;
- secret scanning;
- production-data access and database masking;
- synthetic-data generation;
- Git-history, archive, and binary scanning;
- Gradle and a GitHub Action;
- hosted services;
- native binaries and Docker;
- IDE plugins; and
- paid enforcement.

These exclusions are product scope, not merely implementation sequencing. Changing one requires a dedicated decision PR.

## D012 — Development and change control

`AGENTS.md` is normative and `CODEX.md` is a navigation summary. Agent work uses an isolated worktree and feature branch, never direct edits to `main`. Agents may make bounded edits, stage, commit, push, open or update a pull request, and repair CI. An actually capable agent may additionally mark an eligible ordinary PR ready for review or perform its normal merge only under the separate explicit Human authorization and prerequisites below. Agents may not approve pull requests, enable auto-merge, force-push, rewrite shared history, destructively clean or reset outside their own worktree, or delete worktrees or branches they did not create.

Independent substantive AI review remains the default for every materially
reviewable PR scope. Under effective `ENFORCED` or invalid, unavailable, or
untrusted process-mode authority, it is mandatory. After Issue #387 is lawfully
integrated, authenticated merged `HOLD` makes FixtureGuard-owned independent
substantive AI review advisory rather than an ordinary-integration veto for
subsequent eligible ordinary PRs. Omitted, incomplete, unavailable, or
inconclusive review is never review acceptance, qualification, or `PASS`, and
the integration record must disclose the resulting loss of independent
semantic review, including potential contradiction detection outside the
protected D012/D035 sections. Independent substantive AI review remains
mandatory wherever independently required, for this adopting Issue #387 PR
under pre-adoption authority, and for any claim whose governing authority
requires that AI review. D026/D027 retain their separate task-specific
independent Human-review adoption gates; those Human-review gates do not by
themselves create an independent AI-review requirement. ChatGPT is the default
code and pull-request reviewer and performs every such review that authoritative
evidence and available tools permit. Operator code and pull-request review is
discretionary. Request Human review only when a specific task requires
information, approval, or judgment unavailable to ChatGPT. PR approval remains
Human-controlled. In authenticated `HOLD` and `ENFORCED`, eligible ordinary PR
readying and normal merging may be executed by the Human or by an actually
capable agent with separate explicit Human authorization for that exact
operation and scope.

Before delegated readying, independently verify the authenticated repository, exact PR, intended base and current HEAD, eligible PR state, actual executor capability and permissions, applicable provider rules, and the competent Human's explicit grant for that particular readying operation and scope. Ordinary task intake, an issue description, standing technical permission, or an unmerged policy proposal is not an operation grant.

Before delegated normal merging, independently reverify the authenticated repository, exact PR, intended target branch and base commit, current candidate HEAD, the competent Human's explicit informed grant for that particular merge and affected scope, actual executor capability and permissions, applicable CI and production-qualification evidence and its true status, source and byte integrity, privacy, branch protections, rulesets, provider requirements, protected/stopped-candidate exclusions, and every review or qualification requirement that remains independently mandatory. Identify and verify a viable recovery point or compensating procedure, its accountable owner, time constraints, and residual non-recoverable impact before the informed grant and operation. Reverify material identities and prerequisites immediately before execution. A material identity or circumstance change invalidates any grant or evidence bound to the former state. After Issue #387 is lawfully integrated, authenticated merged `HOLD` means that failed, skipped, incomplete, unavailable, or absent FixtureGuard-owned D029 production-path qualification and omitted, incomplete, unavailable, or inconclusive FixtureGuard-owned independent substantive AI review do not by themselves veto subsequent eligible ordinary PR integration. Their true status and the review-assurance loss must be disclosed; none becomes qualification, review acceptance, or `PASS`. They remain mandatory wherever independently required and for actual qualified `PASS`, release, GA, or other consequential claims that require them. The adopting Issue #387 PR remains governed by the pre-adoption mandatory requirements. Under `ENFORCED`, or invalid, unavailable, or untrusted mode authority, the affected mandatory requirements return. Missing, conflicting, unavailable, or inconclusive evidence for any other mandatory prerequisite blocks delegated merging in both modes.

For adopted CEP-004, an agent qualifies as an authorized operator only for an expressly Human-authorized eligible integration action after all independent prerequisites are satisfied; provider API capability or permission alone is insufficient. CEP-005's exact informed Human authorization and CEP-017's viable recovery obligations remain mandatory for normal merging. A valid specific grant needs no redundant Human execution click. No blanket, standing general, inferred, automatic, or task-intake-derived merge authority is created. PR approval, D026/D027 Human-review gates, exceptional operations, credentials, signing, repository settings, release, and publication retain their separately governing controls. No auto-merge, force-push, or history rewrite authority is added.

For any materially reviewable PR affecting D012/D035, PR integration authority, or related normative guidance, an independent substantive AI reviewer distinct from the implementer is mandatory under effective `ENFORCED`, invalid, unavailable, or untrusted mode authority, wherever independently required, and for the Issue #387 adopting PR under pre-adoption authority. After Issue #387 is lawfully integrated, authenticated merged `HOLD` makes that FixtureGuard-owned review advisory rather than an ordinary-integration veto for subsequent eligible ordinary PRs. When such review is performed or relied upon for a prerequisite or claim, it must examine the exact candidate HEAD against freshly authenticated merged authority and cover every relevant normative authority surface, including unchanged files, outside-section content, cross-references, and any relevant surface beyond the production guard's inventory. It must assess operative contradictions, unauthorized affirmative readying or merge grants, improper waiver of mandatory prerequisites, and interactions between protected and outside-section authority. Separately operative affirmative clauses after negation, historical statements, qualifiers, semicolons, or contrast wording must not be concealed by preceding prohibitions or exemptions. The reviewer must distinguish actual permission grants from legitimate prohibitions, historical descriptions, genuinely unadopted proposals, and non-operative examples. A relied-upon review report must identify the merged authority, exact candidate HEAD, surfaces examined, material findings, evidence limits, unexamined required surfaces, and conclusion. Incomplete, unavailable, or inconclusive mandatory review cannot establish qualification or integration readiness. If optional review is omitted under authenticated adopted `HOLD`, the integration record must explicitly disclose the loss of independent semantic review, including potential contradiction detection outside protected D012/D035 sections.

Production validation retains independently approved exact protected D012/D035 content and boundaries, section ordering and structure, source/byte authenticity, non-self-authentication, and required source-owned normative-surface inventory and structural checks. Production automation does not guarantee semantic detection of every contradictory affirmative permission outside the protected D012/D035 sections. Such outside-section contradictions remain forbidden. Under effective `ENFORCED`, invalid, unavailable, or untrusted mode authority, and wherever independently required, independent substantive review remains mandatory. After Issue #387 is lawfully integrated, authenticated merged `HOLD` permits subsequent eligible ordinary PR integration without that FixtureGuard-owned review only under the advisory boundary and explicit assurance-loss disclosure above. Machine `PASS` neither supplies omitted review nor converts failed, skipped, incomplete, unavailable, or absent evidence into qualification, review acceptance, or `PASS`; reviewer judgment remains non-equivalent assurance.

There is no aggregate or actor-specific count of ordinary repair attempts. This
does not authorize an automatic retry or repair loop. Every ordinary repair
attempt remains separately bounded by the cohesive authorized objective,
current authority, permissions, scope, ownership, and first-failure rules. Each
attempt requires the privacy-safe three-part record of the triggering failed
acceptance criterion or bounded failure, the bounded change, and the result of
required validation.

Under effective `ENFORCED` or untrusted/missing mode authority, work stops
for rescoping when the same acceptance criterion fails twice, including across
branches, executors, chats, worktrees, issue labels, or a materially unchanged
relabeling. Under authenticated merged `HOLD`, the same-criterion-twice
procedural stop is advisory for a fresh bounded ordinary-development attempt
with independent source and permission admission; the failure stays recorded,
never becomes PASS and authorizes no automatic retry. A failed or stopped candidate remains failed
or stopped; changing any of those coordinates does not reset or evade a
substantive stopping condition, authorize candidate reuse, or grant prior work
new credit. Work still stops when a locked decision becomes
uncertain, an unresolved contract would have to be invented, privacy confidence
is not restored, a privacy check would expose matched data or reject all
controlled synthetic fixture values, runtime or build work becomes necessary
outside scope, or the diff can no longer be explained as one bounded decision.

The following Issue #356 decision-change evidence records its historical aggregate-repair-cap decision. Its Human-controlled manual-merge wording describes the rule at that adoption; the separately adopted Issue #380 rule governs later eligible integration without changing that historical record.

### Decision change evidence

#### Previous decision

Before this revision, D012 and root `AGENTS.md` imposed an aggregate maximum of
two ordinary repair attempts and separately required rescoping when the same
acceptance criterion failed twice. Each attempt required a privacy-safe record
of its triggering failure, bounded change, and validation result. The remaining
scope, privacy, review, Human-control, and D032 guarantees applied independently.

#### Proposed change

The change adopted by merging this decision into `main` removes only the
aggregate ordinary-repair count for every authorized agent or executor. It adds
no replacement total, actor, branch, issue, chat, or worktree quota. The
same-criterion-twice stop and every other substantive stop remain effective
across changes of branch, executor, chat, worktree, issue label, or materially
unchanged relabeling. Per-attempt records, focused validation, independent
substantive AI review, and Human-controlled manual merge remain mandatory.

#### Necessity

An aggregate count can require rescoping even when a later bounded repair would
address a genuinely different acceptance criterion and every substantive gate
remains satisfied. Removing only that count-based interruption may reduce
administrative overhead. It does not establish that any particular stopped
objective or candidate satisfies the retained gates.

#### Schedule impact

This one separately reviewed decision change and Human-controlled merge precede
any reliance on the revised rule. It selects no implementation, release, audit,
readiness, publication, or GA date and grants no follow-on execution.

#### Support and maintenance impact

The policy no longer maintains an aggregate or actor-specific attempt counter
or a standing approval cycle. Distinct unsuccessful iterations may increase,
but the same-criterion stop, all other substantive stops, three-part records,
focused validation, independent review, and Human controls remain the bounded
maintenance controls. No product service or runtime support surface changes.

#### Compatibility or migration impact

This prospective process-only rule requires no product or repository migration.
D032's source admission, exact authenticated bytes and continuity, ownership,
first-failure precedence, privacy-safe categorical failure, no-partial-success,
no-fallback, and no-automatic-retry guarantees remain unchanged. D018, the
canonical v1/v2/v3 handoff and renderer contracts, the adopted local CEP 1.2.0
baseline and explicit activation, `silent_propagation=false`, the CEP-016
exception, and release state also remain unchanged.

Prior attempts and candidates remain failed or stopped and gain no authority,
reuse, or retroactive success. Issue #346, stopped PR #355, protected PR #341,
and the reserved #339/#340 worktrees remain separately governed and unaffected.

#### Required test changes

The existing documentation guard and focused task-manifest harness positively
qualify the absence of aggregate and actor-specific ordinary-repair caps and the
retained same-criterion stop. Intended-owner expected-red controls reject a
fixed total or actor-specific replacement cap, repeat-criterion continuation
across branches or executors, contradictory permissions, omitted attempt
records or review, automatic retry, stopped-candidate reuse, and weakened D032
source, provenance, ownership, first-failure, or no-partial-success guarantees.
Staged changed-path state and authenticated committed-candidate provenance are
checked separately.

#### Required documentation changes

This decision changes exactly:

- `100644 AGENTS.md`;
- `100644 docs/decisions.md`;
- `100755 scripts/docs-check.sh`;
- `100755 scripts/fixtureguard-task-manifest-test.sh`; and
- `100755 scripts/fixtureguard-workflow.py`, only to remove its stale
  aggregate-repair-ceiling docstring wording.

No milestone, generator guide, renderer, provenance evaluator, adoption,
product, runtime, fixture, POM, GitHub Actions workflow, repository-setting,
release, publication, migration, external-validation, readiness, or GA surface
changes. The workflow runner's interface and behavior remain unchanged.

### Issue #375 — Tracked CI process-gate mode

This dedicated process change selects one Git-tracked mode file containing
exactly `HOLD\n` or `ENFORCED\n`, initially `HOLD\n`. An authenticated merged
`main` or pull-request base commit supplies the effective mode and parser;
unmerged candidate bytes cannot activate their own HOLD. Verified absence
before initial adoption means ENFORCED. Missing, invalid, duplicated,
ambiguous, symlinked, or wrong-mode authority after adoption fails closed.

Under adopted HOLD, project-owned GitHub Actions CI qualification/check steps
have advisory blocking consequences. Exactly two named steps are intentionally
skipped: `Qualify canonical task manifests`
(`./scripts/fixtureguard-task-manifest-test.sh`) and `Validate repository
contracts` (`./scripts/docs-check.sh`). Their raw outcomes are `skipped`, and
the summary reports each as `SKIPPED — NOT QUALIFIED` beneath `HOLD — NOT
QUALIFIED`; neither is a PASS. Every other project-owned CI check retains its
existing HOLD behavior and runs where technically possible with raw failure,
skip, and unavailability visible. Checkout, trusted-mode acquisition,
independently mandatory setup, and provider controls remain blocking. Under
`ENFORCED`, both named steps execute and their failures block, while every
project-owned check regains normal blocking behavior; restoration does not
retroactively qualify earlier outcomes. Local commands, including both
skipped-in-CI scripts, retain their genuine exit status in both modes.

Phase 1 was deliberately the minimal CI-only bootstrap, not the final HOLD
scope. Under authenticated merged HOLD, the additional FixtureGuard-owned
ordinary-development procedural gates are advisory: (1) D012's repeated
same-criterion stop; (2) D029 documentation/provenance and committed real
production-path qualification as an ordinary-development progress gate; and
(3) project-owned task-manifest, workflow, syntax, build and test qualification
as progress gates. For every executed check, failure evidence and the original
script exit code remain truthful and visible under `HOLD — NOT QUALIFIED`. The
two intentional C2 skips instead expose raw `skipped` outcomes reported as
`SKIPPED — NOT QUALIFIED`; direct local invocation still produces each script's
genuine exit code. Under ENFORCED the ordinary procedural blocking consequences
return without retroactive PASS.

The C2 fast-HOLD follow-up changes only the execution of those two named CI
steps. It adds no second switch, service, policy matrix, or automation engine;
does not make a skipped, failed, or unavailable qualification a PASS; and does
not weaken the independently mandatory protections below.

HOLD never grants a source-integrity, privacy, D032/D035 admission, first-failure,
protected/stopped-candidate, permission, credential, signing, publication,
release, destructive/irreversible or independently required Human-integration
exception. Authentic Git and source/byte custody needed for consequential work
remain blocking. The original stopped candidates stay excluded, and any fresh
bounded attempt requires applicable authorization; no automatic retry is
allowed. A missing or invalid trusted mode fails closed to ENFORCED. The
original one-time Phase 1 installation exception is consumed. This scope
extension is owned by Issue #375; Issue #365's separately proposed permanent
Human-reauthorization reform and Issues #361/#362 remain independent.

### Issue #380 — Authorized agent readying and normal merging; A3 narrow machine guarantee

#### Previous decision

Before this change, merged D012 and root `AGENTS.md` prohibited agent merging and reserved PR readying, PR approval, and manual merge execution to the Human. D035 also required Human-controlled manual merging. The earlier Issue #356 and Issue #375 evidence describes the policies at their respective adoption times; their historical records do not independently authorize the later Issue #380 delegation.

The original D035 Issue #360 adoption and its Human-manual-merge requirement remain historical. Issue #360 subsequently closed as completed with its remaining native-implementation scope expressly abandoned. Neither the historical sequence nor its closed residual scope is revived by Issue #380.

#### Proposed change

For eligible ordinary PRs in both authenticated `HOLD` and `ENFORCED`, permit an actually capable ChatGPT, Codex, or Work agent to execute readying or normal merging only under separate explicit Human authorization for that exact operation and scope, with every applicable D012 prerequisite satisfied. Human execution remains available but is not required merely to perform the operation. PR approval and exceptional Human-controlled decisions are not delegated.

A3 permanently narrows the production validator's guarantee to independently approved exact protected D012/D035 content, boundaries, ordering and structure; source/byte authenticity; non-self-authentication; and required source-owned normative-surface inventory and structural checks. Production automation no longer guarantees semantic detection of contradictory affirmative permissions outside the protected sections. The substantive prohibition survives. Mandatory independent substantive AI review assumes responsibility for examining those outside-section contradictions across all relevant normative authority surfaces.

The PR adopting this rule remains subject to the Human-controlled readying and integration authority effective before adoption. Its proposed permissions cannot authorize its own readying, approval, or merge.

#### Necessity

An executor-only Human handoff is unnecessary when the competent Human has issued an exact valid grant and every independent integration protection is satisfied.

The prior bounded semantic-matcher strategy exhibited qualification defects involving historical or negated qualifiers, legitimate prohibitions, incomplete normative-surface coverage, and missed affirmative grants. A smaller deterministic machine contract avoids maintaining a growing natural-language permission parser while preserving substantive independent review. This simplification deliberately reduces automated assurance rather than claiming equivalent protection.

#### Schedule impact

The complete exact replacement expectations and permanent assurance loss require separate explicit Human approval before protected implementation edits. A distinct later Human implementation authorization, fresh source/ownership admission, actual committed complete-history and genuine depth-1 D029 production qualification, independent substantive exact-HEAD review, and Human-controlled integration are subsequently required.

No implementation, readying, approval, merge, release, publication, readiness, or GA date is authorized or established by the policy proposal alone.

#### Support and maintenance impact

Use the existing documentation guard, qualification harness, GitHub operations, and independent PR-review workflow. Retain deterministic protected-content and structural checks without adding a general semantic parser, policy framework, approval service, or new recurring maintenance mechanism.

Independent review must inspect all relevant normative surfaces, including unchanged outside-section authority, distinguish effective grants from non-operative text, and report findings and coverage limitations. The permanent loss of automated outside-section semantic detection leaves material reviewer-miss risk. A machine PASS does not make human-language consistency mechanically proven.

#### Compatibility or migration impact

Locally adopted CEP 1.2.0 remains unchanged. CEP-004 authorized-operator eligibility, CEP-005 exact informed Human authorization, CEP-017 viable recovery, and the existing CEP-016 exception remain applicable. Provider permissions and protections remain independently mandatory.

D026/D027 Human-review adoption gates, D029 production qualification, D032/D035 source admission and legacy compatibility, privacy, first-failure precedence, protected/stopped-candidate exclusions, and truthful `HOLD`/`ENFORCED` evidence remain effective. Historic Issue #375 Human-integration language retains its Human authorization requirements; only future eligible readying/normal-merge executor exclusivity is superseded.

No historical grant or candidate gains retroactive authority. Legacy v1/v2/v3/C6 consumers and the canonical generator guide remain unchanged. No auto-merge, force-push, history rewrite, repository-setting, credential, signing, release, or publication authority is added.

#### Required test changes

The source-owned production guard and its focused harness must validate the independently fixed exact protected D012/D035 sections, unique headings and boundaries, required eight-part decision evidence and ordering, normative-surface inventory and structure, source/byte authenticity, non-self-authentication, canonical guide identity, applicable legacy contracts, and retained D029/D032 protections.

Production positive controls must accept valid complete protected text and legitimate outside-section prohibitions, historical descriptions, unadopted proposals, and non-operative examples without false semantic rejection. Production intended-owner expected-RED controls must reject missing, duplicated, substituted, relocated, or reordered protected content; missing or invalid required decision evidence; omitted or invalid required inventory/structure; generator drift; candidate-edited expectation self-authentication; source/provenance failures; and missing or misrouted expected-RED coverage. Every expected-RED must fail through its intended production owner.

Independent substantive review must separately assess and reject operative outside-section contradictions, including unauthorized affirmative grants, misleading historical or negated qualifiers followed by current grants, and cross-surface authority conflicts. These are mandatory reviewer rejection cases, not asserted automated semantic-detection REDs.

Operation-specific eligibility must be checked for missing or invalid Human grants, unsuitable executors, missing permissions, stale PR/base/HEAD, unqualified independent review, provider refusal, protected/stopped candidates, and missing viable recovery. A genuinely authorized and capable eligible path must remain permitted.

Retain RR-0007 and the other existing mandatory controls. Qualify the actual committed candidate through the real `scripts/docs-check.sh` production path in both complete-history and genuine depth-1 D029 representations. Preserve genuine exit status and wrong-green rejection; skipped, failed, or inconclusive evidence is never PASS under HOLD. Test success alone proves neither substantive-review acceptance nor adoption authority.

#### Required documentation changes

Change only the affected normative D012/D035 and directly conflicting integration clauses in `AGENTS.md` and `docs/decisions.md`; reconcile necessary `CODEX.md` navigation and repair-regression guidance; and update directly coupled source-owned guards and tests after exact Human approval.

Preserve unrelated historical decision evidence verbatim. Keep `docs/guides/codex-prompt-generator-template.md`, local CEP adoption, legacy schemas and consumers, product runtime, build, release, publication, and unrelated issue-owned material unchanged.

This decision text grants no implementation, qualification, reviewer acceptance, PR readying, PR approval, merge, or policy activation authority by itself.

### Issue #387 — FG-Q387-V1 focused HOLD simplification

#### Previous decision

Before this change, D012 made independent substantive AI review mandatory for every materially reviewable PR and made missing, incomplete, unavailable, or inconclusive review an integration blocker in both `HOLD` and `ENFORCED`. Delegated normal merging also required applicable CI and D029 production-qualification evidence without an ordinary-HOLD integration exception.

Issue #375 made D029 documentation/provenance and committed real production-path qualification advisory as an ordinary-development progress gate under authenticated merged `HOLD`, but did not remove it as a FixtureGuard-owned integration veto. Failed, skipped, incomplete, unavailable, or absent qualification remained non-PASS. `ENFORCED` retained the mandatory consequence.

D035 already permits ordinary task intake from a current Human-authored user-role message without historical transcript-byte custody, manual replay, or redundant current-task canonical-v3 handoff and receiver ceremony. D032 and D035 still preserve material-fact-first complete-response-envelope admission, authenticated repository/object/ownership identities, required source-byte continuity, privacy, denial and first-failure precedence, legacy route-specific contracts, and stopped-candidate exclusion. No additional residual ceremony has been established as redundant.

#### Proposed change

After this decision is lawfully integrated, authenticated merged `HOLD` makes two FixtureGuard-owned prerequisites advisory rather than vetoes for subsequent eligible ordinary PR integration: completed committed full-history/genuine-shallow D029 production-path qualification and independent substantive AI review. Their actual status remains truthful. Failed, skipped, incomplete, unavailable, or absent qualification is never `PASS`; omitted, incomplete, unavailable, or inconclusive review is never review acceptance. Qualification and review remain mandatory wherever independently required and for any actual qualified `PASS`, release, GA, or other consequential claim governed by them.

Omitting the review loses independent semantic examination of the exact candidate, including potential detection of contradictions and unauthorized affirmative permissions outside the protected D012/D035 sections. Any subsequent eligible ordinary-HOLD integration that omits it must explicitly disclose that assurance loss. Production structural validation is not equivalent assurance and does not replace the omitted review.

The Issue #387 adopting PR cannot activate its own proposal. It remains subject to pre-adoption mandatory D029 full-history/genuine-shallow production-path qualification and genuinely independent substantive review. Only authenticated merged base authority containing this decision activates the post-adoption HOLD exception. Under `ENFORCED`, or invalid, unavailable, or untrusted mode authority, both affected mandatory FixtureGuard-owned integration requirements return without retroactively qualifying earlier HOLD work.

No further D032/D035 requirement is removed. Existing current-message intake already supplies the selected ordinary-intake simplification, and no genuinely redundant residual FixtureGuard-owned ordinary-HOLD procedure has been identified and approved. Independently required provider review, exact Human operation authorization, recovery, approval control, source integrity, privacy, protected/stopped-candidate exclusion, and all other controlling requirements remain unchanged.

#### Necessity

Requiring D029 production-path qualification and an independent substantive AI review as FixtureGuard-owned vetoes for every ordinary-HOLD integration can delay bounded ordinary development even when the competent Human has authorized the exact operation and all independently mandatory controls are satisfied. HOLD exists to permit truthful, visibly unqualified progress without representing missing evidence as success.

The smaller coherent change is to remove only those two FixtureGuard-owned ordinary-integration vetoes for subsequent authenticated-HOLD work. D035 has already removed the identified redundant current-task intake ceremony, so inventing another D032/D035 relaxation would sacrifice protections without an established material benefit.

#### Schedule impact

The adopting decision PR must first satisfy the pre-adoption D029 qualification and independent substantive-review requirements and then receive D012's separate exact Human integration authorization. The change becomes effective only from authenticated merged base authority after integration; an unmerged candidate supplies no exception.

The decision selects no release, publication, external-validation, readiness, or GA date. CEP-006 and CEP-018 questions remain separately owned and unresolved by this change.

#### Support and maintenance impact

The change uses the existing single Git-tracked `HOLD`/`ENFORCED` switch and authenticated-base acquisition. It adds no mode, CI skip, workflow, ruleset, bot, reviewer service, semantic parser, approval ceremony, or provider setting.

Maintainers must keep qualification and review outcomes truthful, preserve explicit assurance-loss disclosure when optional review is omitted, distinguish FixtureGuard-owned advisory consequences from independently mandatory gates, and restore both affected mandatory consequences under `ENFORCED`. The two existing intentional HOLD CI skips remain the complete skip inventory.

#### Compatibility or migration impact

D026/D027 gates, D032/D035 source admission and legacy v1/v2/v3/C6 compatibility, D029 evidence semantics, privacy, source integrity, first-failure precedence, protected/stopped-candidate exclusion, exact Human PR-operation authorization, viable recovery, PR approval control, provider requirements, credentials, signing, settings, publication, release, and destructive or irreversible operation controls remain unchanged.

Existing qualified evidence keeps its actual status. Unqualified HOLD integrations gain no retroactive `PASS`, review acceptance, release credit, or GA credit. Switching to `ENFORCED` restores the affected mandatory requirements prospectively and does not retroactively qualify earlier work. The separately owned CEP-006 and CEP-018 questions are neither resolved nor reinterpreted.

#### Required test changes

Production validation must bind the new complete protected D012 section and complete six-paragraph AGENTS D035 section to independently approved digests while retaining the unchanged D035 decision, AGENTS validation/stopping section, normative inventory, source authenticity, and non-self-authentication expectations.

The guard and focused harness must bind Issue #380 and Issue #387 independently, require each section exactly once, and require the same eight evidence headings in the prescribed order within each section. Positive and intended-owner negative cases must cover authenticated adopted HOLD, ENFORCED restoration, truthful non-PASS status, explicit review-assurance loss, independently mandatory review and qualification, the adopting PR's pre-adoption requirements, no unmerged self-activation, no additional intentional CI skips, unchanged D032/D035 protections, and legacy compatibility. For the adopting Issue #387 PR, and whenever D029 qualification is independently mandatory or an actual qualified result is claimed, every changed candidate requires fresh committed full-history and genuine-shallow production-path validation; an earlier result cannot be carried forward. Outside those cases, authenticated adopted `HOLD` keeps D029 qualification advisory rather than an ordinary-integration veto, while every actual result remains truthful and `ENFORCED` restores the mandatory consequence.

#### Required documentation changes

Change exactly:

- `100644 AGENTS.md`;
- `100644 docs/decisions.md`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

`AGENTS.md` and this register carry the policy change. The production guard and focused harness receive only directly coupled protected-content, structure, provenance, and regression updates. Do not change `.github/process-gates.mode`, `.github/workflows/ci.yml`, the mode parser, provenance evaluator, `common-practice-adoption.json`, CODEOWNERS, rulesets, bots, services, provider settings, release state, product runtime, or unrelated issue-owned material.

### Issue #398 — Combination D decision-first amendment

#### Previous decision

Merged Q and Issue #375 permit exactly two intentional authenticated-HOLD CI
skips: `Qualify canonical task manifests` and `Validate repository
contracts`. The other nine named project-owned checks still execute where
technically possible and report their actual outcomes. Authenticated HOLD
already makes covered ordinary-development gates advisory and, after Q,
FixtureGuard-owned D029 production-path qualification and independent
substantive review advisory as ordinary-integration vetoes for subsequent
eligible PRs. Independent requirements and truthful evidence remain effective.

#### Proposed change

The Human selected Combination D Options 1+2+3+4+5+11. This decision amends Q
prospectively and retains every unaffected Q provision:

1. Retain the existing two intentional skips and all previously adopted Q
   savings without counting them again.
2. Under authenticated HOLD, strongly default to no discretionary
   investigation, repair, extra review, or escalation for a warning arising
   solely from a genuinely optional covered check. Record its real result and
   lost assurance; an independently mandatory problem remains blocking.
3. Avoid repeated optional local checking solely for reassurance when relevant
   source and evidence have not materially changed. A changed or unqualified
   candidate receives no earlier validation credit, and an independently
   required exact-candidate or qualified-`PASS` check still runs.
4. Adopt this separate explicit Human-approved Q amendment before any
   additional skip is operative. Keep the one Git-tracked switch and trusted
   parser; no unmerged policy or workflow bytes may activate themselves.
5. Authorize later separate implementation of exactly these nine additional
   project-owned HOLD skips, only where each invocation is independently
   optional:
   - `Validate shell syntax`
   - `Qualify deterministic release-source primitives`
   - `Qualify D030 staging-attempt lifecycle`
   - `Qualify FixtureGuard workflow`
   - `Report Maven Wrapper version`
   - `Verify Maven reactor`
   - `Verify executable package`
   - `Test first-GA candidate verifier`
   - `Verify first-GA candidate`
6. Prefer one capable authorized executor for coherent work through draft
   delivery, without replacing independent substantive review where required,
   ownership, exact Human consent, or separate privileged operations.

This decision-only candidate does not change the workflow. The nine additional
skips are inactive until a separately authorized implementation is lawfully
integrated and authenticated. Every future intentional skip has raw outcome
`skipped` and summary `SKIPPED — NOT QUALIFIED`, never `PASS`. Checkout,
trusted-mode acquisition, required setup, privacy checking, and truthful
summary remain. Under `ENFORCED`, all eleven named checks execute with ordinary
blocking consequences. Invalid, missing, ambiguous, unavailable, or untrusted
mode authority fails closed and grants no HOLD skip. No downstream step may
consume data from an omitted upstream step. If a named invocation cannot
lawfully or technically be skipped, record the precise blocker and seek a
competent Human decision rather than silently shrinking Combination D.

The adopting PR remains under prior operative rules through exact normative
approval, independently mandatory qualification, genuinely independent
substantive review, and separate D012 operation-specific Human authorization
for readying or normal merge. Candidate-authored policy, guard, test, or digest
cannot authenticate its own normative approval. Independently mandatory Git
identity, source-byte integrity, privacy, D032/D035 admission, provider
controls, ownership, review, first-failure precedence, stopped-candidate
exclusion, and authorization remain effective. No automatic retry or
stopped-candidate reuse is granted.

#### Necessity

The Human chose all six options to reduce optional HOLD qualification work.
Skipping the nine selected invocations can avoid their automated runtime, and
the optional-warning and repeat-check defaults can avoid discretionary
follow-up. The simpler two-skip Q baseline materially leaves those nine
invocations and optional follow-up in the ordinary HOLD path. This decision
does not assert measured net Human or CI savings; existing Q savings are not
incremental Combination D benefits.

#### Schedule impact

The decision must first be reviewed and lawfully integrated under prior rules.
A later independently authorized implementation must qualify its exact
candidate, satisfy retained gates, and be integrated before any of the nine
additional skips operate. Switching to ENFORCED restores ordinary
consequences without retroactively qualifying skipped work. No release,
publication, external-validation, readiness, audit, or GA date is selected.

#### Support and maintenance impact

Maintain one mode switch, one exact nine-name future inventory, the existing
two-name active inventory, and truthful skip summaries. Avoid discretionary
optional investigations and repeat checks on unchanged evidence, while
recording lost assurance and applying independently mandatory exceptions.
No second parser, policy framework, bot, provider setting, or CI branch is
selected. Post-adoption performance comparisons, where practical, must use
the already adopted Q/two-skip baseline and distinguish automated, active
Human, and waiting time.

#### Compatibility or migration impact

The workflow, mode file/parser, provenance evaluator, local CEP declaration,
product runtime, D029 v2/v3/v4 contracts, nested-wrapper histories and
distinct provenance masking algorithms remain unchanged. The currently active
two skips continue; the nine additional skips require later implementation.
Independent D012/D032/D034/D035, privacy, provider, review, authorization,
release, and GA gates retain their own authority. No existing failed,
skipped, or incomplete result becomes PASS or gains retroactive credit.

#### Required test changes

The production documentation guard and focused harness must accept the merged
baseline historical two-name inventory within its actual Q-owning sections
despite existing line wrapping; intended-owner negatives must reject an
omitted, displaced, or substituted historical name. They must bind all six
selected options, the exact nine-name prospective inventory, inactive
decision-only status, ENFORCED restoration, fail-closed mode, truthful optional
handling, independent gates, adopting-PR boundary, and no self-activation.
Keep source/byte and guard self-integrity, non-self-authentication, D029
v2/v3/v4, both nested-wrapper histories, and distinct provenance masking
algorithms. Run focused, production docs-check, privacy, and syntax checks;
any claimed qualified PASS requires the exact committed candidate through
both full-history and genuine depth-1 shallow D029 production paths.

#### Required documentation changes

Change exactly:

- `100644 AGENTS.md`;
- `100644 docs/decisions.md`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

This is decision-only. Do not change the CI workflow, process-mode file/parser,
provenance evaluator, CEP declaration, product runtime, other authority,
provider settings, release state, or unrelated issue-owned material. Separate
independent review and D012-governed readying and merge remain later gates.

## D013 — First-GA safe finding identity and fingerprint v1

D013 locks the authoritative first-GA safe finding identity and fingerprint v1 contract. This decision changes authority only and does not claim that coordinates, findings, severity, messages, ordering, fingerprints, waivers, reports, renderers, orchestration, or adapters are implemented.

### Decision change evidence

#### Previous decision

Before D013, checked-in authority fixed the safe finding allowlist and required deterministic, versioned, value-independent fingerprints, but left public line/column semantics, severity values, category messages, exact sort keys, fingerprint format, algorithm, and structural inputs unresolved.

#### Proposed change

The change adopted by merging this decision into `main` is the exact semantic coordinate, severity, category-message, canonical-ordering, and `fgfp1` contracts below.

#### Necessity

Strict fixture selection/loading and all five bounded candidate evaluators are merged, but future safe findings, exact-fingerprint waivers, deterministic reports, and renderers cannot be implemented coherently or privacy-safely while public finding identity remains undefined.

#### Schedule impact

Add this one bounded authority PR before runtime finding construction. The sequencing cost is limited to one review and reduces rework across later finding, waiver, report, renderer, CLI, and Maven-plugin slices.

#### Support and maintenance impact

D013 adds one fixed severity/message catalog and one visible fingerprint version. It creates no runtime service or registry burden. Any incompatible identity change requires a new visible version and a later dedicated decision PR.

#### Compatibility or migration impact

No released FixtureGuard finding, fingerprint, waiver, or report artifact exists, so there is no current migration. Future `fgfp1` waivers are intentionally version-specific. This decision PR performs no migration or runtime work.

#### Required test changes

A later implementation PR must test CRLF, LF, and lone-CR coordinates; supplementary Unicode columns; invalid offsets; exact severity/message mapping; deterministic ordering; byte-level `fgfp1` vectors; determinism; allowed-input sensitivity; value independence after same-location candidate replacement; prohibited-input leakage; invalid formats; and privacy-safe failures. This decision PR adds no Java test.

#### Required documentation changes

Update exactly `docs/decisions.md`, `docs/milestones/first-ga.md`, `docs/architecture.md`, `docs/reference/scan-contract.md`, `docs/reference/public-contracts.md`, `docs/reference/privacy-and-fingerprints.md`, and `scripts/docs-check.sh`. No runtime, build, adapter, configuration, fixture, release, or repository-setting path is authorized.

### Semantic coordinates

- `line` and `column` are positive one-based integers identifying only the candidate start.
- CRLF is one line break; LF and lone CR are each one line break.
- `column` counts Unicode code points from the start of the logical line, with the first code point at column 1.
- Internal detector UTF-16 start/end offsets remain implementation-local transient inputs to the bounded coordinate conversion; they are not public coordinates and are not fingerprint inputs directly.
- First GA exposes no end line, end column, candidate length, match length, byte offset, UTF-16 offset, snippet, or range object.
- Malformed or impossible internal offsets are tool errors; they must never be repaired, skipped, clamped, or converted into a clean result.

These are semantic public coordinates only. D016 later locks their exact canonical report property names, JSON types, and object grammar without changing these meanings.

### First-GA severity

The sole first-GA severity value is `error`.

- Every first-GA detector finding has severity `error`.
- Active waiver state does not rewrite severity; it affects only failure contribution.
- Unsuppressed and expired-waiver findings contribute to exit `1` after a complete scan.
- First GA defines no per-detector, per-path, configuration, CLI, or Maven severity override.
- Another severity requires a later dedicated decision PR.

### Category-only messages

The exact ASCII message catalog is:

| Detector ID | Message |
| --- | --- |
| `email` | `Potential email candidate` |
| `payment_card` | `Potential payment-card candidate` |
| `iban` | `Potential IBAN candidate` |
| `public_ipv4` | `Potential public-IPv4 candidate` |
| `fr_phone` | `Potential French-phone candidate` |

These fixed non-claiming categories contain no match, snippet, validation or allocation claim, issuer/bank/subscriber metadata, path, coordinate, or exception content. Message text is not a fingerprint input.

### Canonical finding order

Canonical semantic finding order is exactly:

1. normalized repository-relative `/` path using Java `String.compareTo`;
2. line ascending;
3. column ascending;
4. detector ID using Java `String.compareTo`; and
5. fingerprint string using Java `String.compareTo`.

Waiver state, severity, and message do not affect ordering. Future renderers preserve canonical model order and do not independently re-sort.

### Fingerprint v1

A first-GA fingerprint is exactly `fgfp1:` followed by 64 lowercase hexadecimal SHA-256 characters. The prefix is part of the public fingerprint. Uppercase hexadecimal, a missing prefix, alternate encoding, truncation, salting, and environment-dependent output are invalid.

SHA-256 receives this exact byte sequence:

1. version byte `0x01`;
2. detector ID as a four-byte unsigned big-endian UTF-8 byte length followed by those UTF-8 bytes;
3. normalized repository-relative `/` path encoded identically;
4. line as a four-byte unsigned big-endian integer; and
5. column as a four-byte unsigned big-endian integer.

The only semantic identity inputs are detector ID, normalized repository-relative path, line, and column. Detector ID is one of `email`, `payment_card`, `iban`, `public_ipv4`, or `fr_phone`. Path is the already normalized repository-relative path produced by core selection. Line and column use the semantic contract above and are greater than zero. Implementations use standard Java 21 SHA-256 and add no dependency.

The fingerprint contains no clock, locale, platform separator, filesystem identity, randomness, salt, repository absolute path, or environment input. It must never include or derive from:

- raw or normalized candidate text;
- snippets or neighboring content;
- candidate start/end UTF-16 offsets directly;
- candidate or normalized length;
- parsed digits, octets, domains, country/category data, checksum state, issuer/bank/network/subscriber metadata, or another detector-specific value;
- severity, message, waiver state, report position, exception text, or timestamps; or
- absolute paths.

`fgfp1` intentionally identifies the same detector at the same normalized path and public start coordinate independently of matched value. Replacing the candidate at that exact identity preserves the fingerprint. This is a privacy property, not content identity. Mandatory waiver reason and expiry remain stale-suppression controls.

Any incompatible future fingerprint change requires a new visible version prefix and a dedicated decision PR. Silent reinterpretation of `fgfp1` is forbidden.

### Unchanged boundaries and adoption scope

The finding allowlist remains exactly detector ID, severity, repository-relative path, line, column, safe fingerprint, waiver state, and category-only message. Future findings, fingerprints, exact-fingerprint waivers, canonical ordering, reports, and renderers remain owned by `fixtureguard-core`. `fixtureguard.report.v1`, exact-fingerprint waiver semantics, CLI commands and exit meanings, detector inventory/defaults, wrong-green behavior, distribution direction, product scope, and explicit exclusions remain unchanged.

At D013's adoption, exact configuration grammar and YAML keys, waiver grammar, JSON report object grammar, SARIF mapping, and configuration auto-discovery precedence remained deferred. D014 later resolves the supported input-size threshold, D015 resolves waiver expiry/evaluation without defining waiver-file grammar, D016 resolves canonical report v1 grammar, and D022 later resolved SARIF mapping without itself implementing a renderer; subsequent bounded core work implements the direct renderer. D013 itself defines no runtime API, serialized object grammar, configuration example, waiver example, report example, or SARIF mapping.

No safe finding, coordinate conversion, severity/message mapping, canonical ordering, fingerprint, waiver, report, renderer, orchestration, CLI, or Maven-plugin implementation is added by this decision. A separate later objective may implement this contract:

```text
feat(core): implement safe finding construction and fingerprint v1
```

## D014 — First-GA supported input-size threshold

D014 locks the authoritative first-GA supported input-size threshold contract. Core selection implements the decision's per-file encoded-byte boundary, and configuration-resolved semantic-report and canonical JSON/text-byte compositions delegate to that boundary unchanged. The bounded CLI outcome planner maps propagated selection failures to exit `2` without performing adapter transport.

### Decision change evidence

#### Previous decision

D003 and D009 already require unsupported oversized input to fail as incomplete input or tool error rather than produce a clean result, and D007 maps incomplete input and tool failure to future adapter exit `2`. Before D014, the exact numeric threshold, encoded-byte measurement, inclusive boundary, fixed posture, race handling, and diagnostic details remained deferred.

#### Proposed change

The change adopted by merging this decision into `main` is a maximum of **8,388,608 bytes (8 MiB)** applied independently to each selected supported regular file and measured over that file's original encoded bytes. The complete fixed, inclusive, non-configurable, whole-scan-failure, race, enforcement-direction, and diagnostic contract appears below.

#### Necessity

Selection and strict loading already hold complete decoded fixture strings in memory, while selected detector evaluation makes repeated passes over that content. Selection-integrated scanning cannot enforce the existing wrong-green rule consistently until oversized input has one exact, measurable boundary. A fixed encoded-byte threshold lets future core enforcement reject unsupported input before the current full-decoding and repeated-evaluation path whenever size can safely be established.

#### Schedule impact

Insert this bounded authority PR before runtime size enforcement and selection-integrated scanning. The additional human review step separates product-contract selection from implementation and reduces later core, CLI, Maven-plugin, documentation, and test rework.

#### Support and maintenance impact

One fixed threshold avoids configuration, override-precedence, and adapter-divergence support burden. The selected 8 MiB limit may reject uncommon large fixture files; the recommendation assumes ordinary text fixtures fit within that bound, but no customer or large-corpus validation is claimed. The public fixed threshold and category-only failure keep support self-service without exposing observed sizes. Any incompatible future threshold change requires another dedicated decision PR.

#### Compatibility or migration impact

FixtureGuard has no released size-limit contract or runtime size enforcement, so no current user or artifact migration is required or authorized. A future incompatible threshold change must be explicit, separately reviewed, and accompanied by its own compatibility analysis. This decision performs no migration.

#### Required test changes

A later enforcement objective must add exact-below, exact-boundary, exact-above, ASCII, multibyte UTF-8, secure-loading, fallback-loading, file-growth, file-shrink, replacement or identity-race, unreadable or indeterminate size, whole-scan failure, no-partial-result, safe-diagnostic, observed-size-leakage, and adapter exit-`2` tests. This authority-only decision adds no Java test.

#### Required documentation changes

Update exactly `docs/decisions.md`, `docs/milestones/first-ga.md`, `docs/architecture.md`, `docs/reference/scan-contract.md`, `docs/reference/public-contracts.md`, `README.md`, `CODEX.md`, and `scripts/docs-check.sh`. The eighth authority path corrects the previously conflicting deferral in `docs/reference/public-contracts.md` under explicit rescoping approval. No runtime, Java test, build, configuration, fixture, adapter, report, waiver, release, publication, CI, or repository-setting path is authorized.

### Static implementation evidence

The following are verified code facts, not authority or runtime-completion claims:

- `FixtureSelector` opens each selected file through a strict UTF-8 decoder, appends decoded characters to a `StringBuilder` through an 8,192-character read buffer, calls `toString()`, and stores the retained complete `String` in `LoadedFixture`.
- Selection accumulates all `LoadedFixture` values before returning an immutable list.
- `ExplicitDetectorOrchestrator` reads the retained content and invokes each of the five selected evaluators independently; every evaluator traverses the content and builds its own candidate list before findings are aggregated and sorted.
- Current identity comparison prefers equal non-null file keys; only its fallback compares encoded size, last-modified time, and creation time. Later size enforcement must therefore establish and preserve trustworthy encoded size independently across loading rather than assume a stable file key proves a stable size.

The exact peak-memory amplification is content- and environment-dependent. Decoder buffers, `StringBuilder` growth, allocation overlap, candidate density, compact Latin-1 versus UTF-16 string representation, heap configuration, garbage collection, JDK implementation, and platform behavior prevent a universal multiplier from being claimed.

### Candidate comparison and synthetic probe

Three fixed per-file candidates were evaluated against peak-memory exposure, decoding allocation, retained string representation, five detector passes, latency, ordinary-fixture usability, wrong-green behavior, implementation simplicity, and solo-maintainer support burden:

| Candidate | Two-run ASCII and multibyte observation | Assessment |
| --- | --- | --- |
| 1,048,576 bytes (1 MiB) | 0.09–0.11 seconds; 44,968–47,056 KiB maximum resident set size | Strongest tested bound, but the ordinary-fixture usability assumption makes this unnecessarily restrictive. |
| 8,388,608 bytes (8 MiB) | 0.16–0.18 seconds; 63,836–66,708 KiB maximum resident set size | Adopted balance: a materially smaller exposure than 32 MiB while retaining practical headroom for ordinary generated text fixtures. |
| 33,554,432 bytes (32 MiB) | 0.31–0.36 seconds; 113,320–116,112 KiB maximum resident set size | Rejected because the single-file exposure is substantially larger and selection can retain multiple complete files before evaluation. |

The local probe used OpenJDK 21.0.11, Maven 3.9.16, GNU `time`, and explicit JVM options `-Xms16m -Xmx256m -XX:+UseSerialGC`. Core classes were built with:

```text
./mvnw -B -ntp -pl fixtureguard-core -DskipTests package
```

A temporary Java 21 harness outside the repository called `FixtureSelector.selectAndLoad` for one `probe.txt`, then called `ExplicitFixtureBatchOrchestrator.createFindings` with `email`, `payment_card`, `iban`, `public_ipv4`, and `fr_phone`, and required exactly one loaded fixture and zero findings. The harness was compiled and run with this command shape:

```text
javac --release 21 -cp fixtureguard-core/target/classes -d "$probe_root" "$probe_root/Probe.java"
/usr/bin/time -f 'elapsed_seconds=%e max_rss_kib=%M exit=%x' \
  java -Xms16m -Xmx256m -XX:+UseSerialGC \
  -cp "$probe_root:fixtureguard-core/target/classes" Probe "$probe_root"
```

For each candidate size, exact synthetic ASCII and multibyte UTF-8 inputs were generated with these command shapes and checked with `wc -c`:

```text
head -c "$bytes" /dev/zero | tr '\0' 'x' > "$probe_root/probe.txt"
perl -e 'binmode STDOUT, ":raw"; $n = shift; print "\xE2\x82\xAC" x int($n / 3); print "x" x ($n % 3);' \
  "$bytes" > "$probe_root/probe.txt"
wc -c < "$probe_root/probe.txt"
```

Each encoding and size ran in two fresh JVM processes; all twelve runs exited `0`. The observations are environmental measurements, not a universal JVM multiplier or production benchmark. They cover one file, cold processes, zero findings, and no adversarial candidate accumulation; maximum resident set size is not heap-only; no customer, private-data, large-corpus, alternate-JVM, or alternate-GC evidence was used. The source, class, and generated data remained outside the repository and were removed after the probe; cleanup was verified.

The 8 MiB recommendation combines these measurements with the explicit product assumption that ordinary text fixture files should remain below 8 MiB. The assumption is not corpus evidence. A per-file limit also does not establish an aggregate repository, scan, process, or run budget; such a budget would require a separate dedicated decision.

### Adopted first-GA input-size contract

- The maximum is exactly **8,388,608 bytes (8 MiB)**.
- The limit applies independently to each selected supported regular file and is measured over that file's original encoded bytes.
- An encoded size less than or equal to 8,388,608 bytes is size-eligible; an encoded size greater than 8,388,608 bytes is unsupported oversized input.
- The threshold is fixed and non-configurable in first GA, with no CLI, Maven, YAML, environment-variable, system-property, per-path, or per-detector override.
- The threshold is shared by core, CLI, and Maven-plugin semantics. Core selection rejects before complete decoding and detector evaluation whenever trustworthy size can safely be established; growth, shrinkage, replacement, or inability to establish or preserve trustworthy file identity and encoded size through loading is incomplete input or tool error, never clean or partial success.
- Unsupported oversized input fails the whole scan and maps to CLI exit `2` or D021's cause-free `MojoFailureException`; it cannot be skipped, warned past, truncated, streamed around, partially decoded or evaluated, returned as partial success, or downgraded to a clean result.
- The fixed documented threshold is public. First-GA diagnostics may expose only D020's mapped fixed public token and include a path only when the exact D017-root-relative rule permits it; otherwise the path is omitted. They must not expose the observed file size, content, snippets, absolute paths, credentials, sensitive causes, or raw arguments.

### Unchanged boundaries and localized implementation evidence

D014 locks this contract. Core selection enforces D014's per-file encoded-byte boundary in both secure and fallback loading routes. It matches the opened channel to the trusted eligible size before decoding, makes exactly that many bytes available to the strict UTF-8 decoder, checks for an additional raw byte without decoding it, and verifies regular-file identity and encoded size after decoding. A trustworthy stable oversized file fails as `UNSUPPORTED_OVERSIZED_INPUT`; growth, shrinkage, replacement, or indeterminate/mismatched identity or size fails as `INCOMPLETE_IO`. Configuration-resolved semantic report composition delegates to that selection/loading result unchanged; the bounded CLI check-outcome planner maps its propagated safe failure to exit `2` and a D020 payload without performing transport. The separate canonical JSON/text-byte facades delegate to that semantic result.

At D014's adoption, exact configuration grammar and YAML keys, waiver grammar, JSON report object grammar, SARIF mapping, and configuration auto-discovery precedence remained deferred. D015 later resolves waiver expiry/evaluation without defining waiver-file grammar, D016 later resolves canonical report v1 grammar, and D022 later resolved SARIF mapping without itself implementing a renderer; subsequent bounded core work implements the direct renderer. D014 defines no configuration or override grammar, aggregate budget, streaming exception, runtime API, adapter implementation, report or waiver representation, migration, release, publication, or readiness evidence.

Core selection and loading implement and test the D014 size boundary without changing detectors, findings, fingerprints, waivers, reports, or renderers. The separate configuration-resolved semantic-report facade integrates that unchanged selection/loading result with detector execution, explicit-date waiver evaluation, and semantic-report creation; the canonical JSON/text-byte facades each delegate only to that result and the corresponding existing renderer. The CLI's bounded planner maps the existing safe selection failures into immutable pre-transport outcomes; later work implements caller-channel transport, exact invocation coordination, descriptor-backed process channels, and class-name final-exit application.

## D015 — First-GA waiver expiry and evaluation semantics

D015 locks the authoritative first-GA waiver expiry and evaluation contract. The
D015 decision itself was authority-only; its adopted contract and historical
decision evidence follow. Later report, control-document, adapter, and release
decisions do not change the semantics selected here.

### Decision change evidence

#### Previous decision

D005 already locks exact-fingerprint waivers with a mandatory nonblank reason and ISO expiry. Active waivers remain visible and do not contribute to failure; expired waivers remain findings and contribute to exit `1` after a complete scan; unknown fingerprints do not suppress findings. D006 fixes the finding allowlist, D007 fixes exits `0`, `1`, and `2`, D008 fixes the privacy boundary, and D013 fixes the complete case-sensitive `fgfp1` identity. Before D015, the exact ISO representation, equality boundary, reference-time ownership, duplicate behavior, unmatched-waiver behavior, and validation mechanics remained unresolved.

#### Proposed change

The change adopted by merging this decision into `main` is the complete deterministic first-GA waiver expiry and evaluation contract below: one canonical zone-free ISO calendar date, one explicit run-level reference date derived in UTC from an instant captured once at run start, inclusive expiry-day eligibility, validation before application, order-independent rejection of duplicate fingerprints, inert otherwise-valid unmatched waivers, exact matching states, unchanged finding identity and order, and privacy-safe failure. At D015's adoption, the full waiver-file grammar remained deferred; D017 later adopted that separate representation contract.

#### Necessity

At D015's adoption, core constructed safe pre-waiver findings and composed
explicit nominated selection with detector evaluation, but exact-fingerprint
waiver evaluation could not be implemented consistently or tested
deterministically while expiry, reference ownership, duplicates, unmatched
entries, and invalid-domain behavior remained unresolved. Leaving those
dimensions implicit risked order-dependent suppression, machine-dependent
expiry, and partial wrong-green results.

#### Schedule impact

Add this bounded authority PR before waiver-domain parsing, runtime evaluation, evaluated findings, canonical reports, and adapter integration. The additional human-review step reduces semantic and test rework across core, configuration parsing, reports, CLI, and Maven integration.

#### Support and maintenance impact

One day-granularity, zone-free date and one UTC-derived run reference avoid daylight-saving and system-default-zone discrepancies while remaining easy to edit and review. Rejecting duplicates and all invalid values before application removes order-dependent support cases; treating valid unmatched entries as inert permits harmless stale entries without inventing warnings. The selected model assumes day-level expiry is sufficient for first-GA manual waivers, but no customer, production, corpus, or usability-study evidence is claimed.

#### Compatibility or migration impact

FixtureGuard has no released waiver file, evaluated-finding model, report artifact, CLI waiver behavior, or Maven-plugin waiver behavior, so no current migration is required or authorized. This decision performs no migration. A future incompatible semantic change requires a separate dedicated decision PR and compatibility analysis.

#### Required test changes

At D015's adoption, a later implementation objective was required to test canonical valid and invalid dates, impossible dates, exact equality, deterministic injected run references, active, expired, and unwaived findings, exact case-sensitive `fgfp1` matching, duplicates, valid unmatched entries, blank reasons, null and incomplete values, validation-before-application, no partial result, unchanged finding identity and order, CLI semantic integration, Maven parity, and privacy-safe diagnostics. Those tests must not sleep, use the system-default timezone, or depend on the current time. The D015 decision PR itself added no Java test; subsequent core, CLI, and Issue #105 Maven tests supply the corresponding implementation evidence.

#### Required documentation changes

Update exactly `docs/decisions.md`, `docs/milestones/first-ga.md`, `docs/architecture.md`, `docs/reference/scan-contract.md`, `docs/reference/public-contracts.md`, `docs/reference/privacy-and-fingerprints.md`, and `scripts/docs-check.sh`. No runtime, Java test, fixture, configuration example, report, renderer, adapter, build, migration, release, publication, CI, or repository-setting path is authorized.

### Checked-in facts, assumptions, and decision limits

The following are checked-in facts:

- D005 requires an exact-fingerprint waiver with a mandatory nonblank reason and ISO expiry, keeps active waivers visible and non-failing, and keeps expired waivers visible and failing.
- D006 permits only detector ID, severity, repository-relative path, line, column, safe fingerprint, waiver state, and a category-only message in each finding; reason and expiry are not finding fields.
- D007 maps invalid configuration and tool failure to exit `2`; D009 forbids clean or partial success after incomplete input or processing.
- D013 makes the complete `fgfp1:` prefix plus 64 lowercase hexadecimal characters the exact, case-sensitive first-GA finding identity and keeps reason, expiry, waiver state, and time outside its inputs.
- Current `SafeFinding` is a seven-field pre-waiver value, and `ExplicitNominatedFixtureOrchestrator` returns canonical pre-waiver findings without parsing or evaluating waivers.

The candidates below are product-contract alternatives, not measured runtime results. The selected recommendation assumes first-GA waivers need day-level rather than sub-day expiry and that manually reviewed policy metadata benefits from a short canonical form. Those assumptions are not customer, production, corpus, or usability evidence. Full parsing, container grammar, diagnostics wording, and serialized waiver-state tokens remain outside D015; D016 later selects report tokens independently of the Java enum names.

### Candidate comparison

The required expiry families were compared across every decision criterion:

| Criterion | Zone-free ISO calendar date with UTC-derived reference date | Canonical UTC instant | Machine-local or configured-zone calendar date |
| --- | --- | --- | --- |
| Human editability | Short `YYYY-MM-DD` value is easy to enter manually. | Timestamp, seconds, and possible fractional precision are more burdensome. | A short date is easy to enter, but its zone context must also be understood. |
| Reviewability | Day-level intent is visible directly in a diff. | Sub-day precision adds review noise not required by existing waiver semantics. | Reviewers must find or infer the applicable zone before evaluating intent. |
| Cross-machine determinism | Deterministic because the expiry is zone-free and the one run reference is derived in UTC. | Deterministic when canonicalized to UTC. | System-local interpretation is nondeterministic; configured-zone interpretation depends on additional configuration. |
| DST and timezone ambiguity | No DST applies to the expiry; UTC is used only for deriving the run reference date. | UTC avoids DST but exposes timestamp-normalization choices. | Local or configured zones introduce day-boundary and DST support questions. |
| Equality clarity | Active through the expiry date; expiration begins when the reference date is later. | Equality is precise but must resolve fractional-second canonicalization. | Equality is date-based but depends on which zone defines the date. |
| Solo-maintainer support burden | Lowest: one lexical form, one comparison domain, and no zone setting. | Higher: timestamp precision and normalization require more explanation. | Highest: environment or configuration discrepancies create support cases. |
| Java 21 standard-library fit | Direct fit with `LocalDate`-style proleptic-Gregorian validation and comparison. | Direct fit with `Instant`, but precision normalization remains a contract choice. | Java supports zones, but the zone source and precedence remain unresolved product choices. |
| Deterministic testability | Inject one reference date and test without a clock or sleep. | Inject one reference instant and test without a clock or sleep. | Tests must inject both date and zone, while system-default tests remain unsafe. |
| Fit with existing waiver semantics | Matches the existing human-reviewed ISO-expiry and stale-suppression posture at day granularity. | Adds precision not required by D005. | Preserves day granularity but makes results environment- or configuration-dependent. |
| Interaction with deferred parsing | Locks only one field's semantic value and validity; keys and container grammar stay deferred. | Also requires canonical timestamp precision and offset rules. | A configured-zone model would require new keys, discovery, or precedence outside this decision. |

The zone-free ISO calendar date is selected. The UTC-instant candidate is deterministic but adds unnecessary sub-day representation and support complexity. The machine-local or configured-zone candidate is rejected because system defaults are nondeterministic and a configured zone would require the deferred configuration surface.

### Adopted expiry and run-reference contract

- The expiry is a canonical, zone-free ISO calendar date. UTC applies only to deriving the single run-level reference date from the instant captured once at run start.
- Its lexical form is exactly ten ASCII characters in `YYYY-MM-DD`: a four-digit proleptic-Gregorian year, two-digit month, and two-digit day that form a valid calendar date; it contains no time, offset, locale, or zone.
- The waiver is active when the run-level reference date is less than or equal to the expiry date, including equality; it is expired when the reference date is later than the expiry date.
- Exactly one run-level reference date is supplied explicitly to core and reused for the complete evaluation; production orchestration captures one instant once at run start and derives that date in UTC.
- System-default timezone interpretation, adapter-specific reinterpretation, repeated wall-clock reads, sleep-based tests, and current-time-sensitive assertions are forbidden; future tests inject the reference date deterministically.

### Adopted matching, validation, and finding contract

- Matching is exact and case-sensitive over the complete D013 `fgfp1:` prefix plus 64 lowercase hexadecimal characters.
- With no matching waiver, the finding remains unwaived and contributes to exit `1` after a complete scan. With exactly one active matching waiver, the finding remains visible and changes only waiver state and failure contribution; it does not contribute to failure. With exactly one expired matching waiver, the finding remains visible as expired and contributes to exit `1` after a complete scan.
- Every finding is preserved. Waiver evaluation does not rewrite severity, category message, fingerprint, semantic coordinates, or canonical finding order.
- Every duplicate waiver fingerprint is invalid, including duplicates with identical metadata. Duplicate handling is order-independent; first-wins and last-wins behavior is forbidden.
- An otherwise valid waiver whose fingerprint matches no finding is inert. It is still validated, suppresses no finding, and creates no output entry, warning severity, warning channel, synthetic finding, or detector output.
- A reason is valid only when it is non-null and contains at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. Trimming, normalization, and reason output are not authorized.
- Malformed or non-`fgfp1` fingerprints, null or blank reasons, malformed, impossible, or noncanonical expiry dates, duplicate fingerprints, null fields, and structurally incomplete domain values are invalid waiver input.
- All supplied waiver-domain values are validated before any waiver is applied or finding is evaluated. Any invalid waiver input is invalid configuration or tool error, maps to exit `2`, and returns no evaluated or partial result; it cannot be skipped, partially applied, warned past, combined with partial findings, downgraded to clean, or resolved by first-wins or last-wins order.

### Adopted privacy contract

- Waiver evaluation may receive only the safe fingerprint, reason-policy metadata needed to validate nonblank presence, parsed expiry metadata, and the explicit run-level reference date.
- Waiver evaluation never receives or derives from raw or normalized matches, snippets, neighboring content, candidate lengths, parsed detector values, fixture content, or absolute paths, and unknown or invalid handling never scans fixture content or becomes a second detector.
- Reason, expiry, waiver state, and reference time remain outside `fgfp1` inputs. Reason and expiry remain outside the per-finding output allowlist.
- Diagnostics must not echo reason text, private identifiers, secrets, raw values, snippets, expiry source text, absolute paths, or sensitive causes. Exact parser error wording, property names, and serialized diagnostic locations remain deferred.

### Unchanged boundaries and adoption scope

D015 locks this contract. D016 through D024 subsequently resolve report,
control-document, adapter, format, and release boundaries without changing
D015's reference-date, validation, matching, visibility, or failure semantics.

At D015's adoption, the full waiver-file grammar remained deferred, including keys, container shape, file extension, comments, ordering, discovery, and override rules. D016 later locks the serialized report waiver-state tokens without defining waiver-file serialization, D017 later locks the exact waiver-file grammar, linkage, configuration discovery, and override rules, and D022 later resolves SARIF mapping. At D015's adoption, exact Java enum or class names and parser error wording remained deferred. SARIF orchestration facades and Maven format behavior remain deferred.

The existing finding allowlist, `fixtureguard.report.v1`, detector inventory and defaults, CLI commands and exit meanings, D013 identity and order, D014 size contract, architecture and distribution direction, privacy rules, wrong-green behavior, and product exclusions remain unchanged. The D015 authority-only change itself added no runtime waiver model, parser, evaluator, evaluated finding, report, renderer, configuration example, adapter behavior, migration, release, publication, or readiness evidence.

## D016 — Canonical report v1 model and deterministic JSON grammar

D016 locks the authoritative first-GA `fixtureguard.report.v1` semantic model,
complete-operation boundary, deterministic canonical JSON grammar, privacy
boundary, and compatibility posture. The adopted contract and historical
decision evidence follow; later implementation and adapter decisions cannot
reinterpret it.

### Decision change evidence

#### Previous decision

D002 assigns canonical reports and JSON, text, and SARIF rendering to core. D006 fixes report identity `fixtureguard.report.v1`, same-model renderer derivation, and the eight-field finding allowlist. D007 fixes exits `0`, `1`, and `2`; D008 and D009 fix privacy and wrong-green behavior; D013 fixes finding identity and order; D014 fixes the supported input-size contract; and D015 fixes waiver evaluation. Before D016, the exact top-level object, serialized waiver-state tokens, complete-operation report boundary, canonical JSON bytes, and compatibility policy remained deferred.

#### Proposed change

The change adopted by merging this decision into `main` is the minimal findings-only `fixtureguard.report.v1` contract below: exact top-level and finding members, derived rather than duplicated clean/failing semantics, report availability only after complete successful evaluation, canonical UTF-8 bytes, one safe core model for future renderers, strict report-level privacy, and an identity/versioning rule that covers both semantic and byte compatibility.

#### Necessity

A future core report model, deterministic JSON renderer, byte-identical golden tests, text/SARIF parity, and adapter integration cannot be implemented coherently while top-level shape, tokens, byte rules, report availability, and compatibility remain unresolved. Implementing a renderer first would silently settle a locked public contract and could introduce contradictory outcomes, wrong-green partial reports, or serializer-dependent bytes.

#### Schedule impact

Add this bounded authority PR before runtime report-model and JSON-renderer objectives. The additional decision-review cycle delays those implementation slices by one review but reduces rework across core reports, renderers, golden tests, CLI and Maven integration, documentation, and compatibility handling.

#### Support and maintenance impact

One minimal exact grammar avoids redundant outcome/count invariants, metadata drift, serializer-default differences, and cross-renderer divergence. It creates a public semantic and byte-stability obligation, but has the smallest first-GA implementation and solo-maintainer support surface of the compared families. No runtime service, dependency, operational support surface, customer evidence, production evidence, corpus evidence, or usability-study evidence is added or claimed.

#### Compatibility or migration impact

FixtureGuard has no released canonical report artifact, renderer, CLI report output, Maven report output, or report consumer contract, so no current migration is required or authorized. Under `fixtureguard.report.v1`, both accepted semantics and canonical bytes are fixed. Any incompatible semantic or byte change requires a new visible report identity and dedicated decision PR. This decision performs no migration.

#### Required test changes

Later implementation objectives must add canonical model tests; exact empty, active-only, unwaived, expired, mixed, and repeated-equal cases; byte-identical JSON golden vectors; member and array ordering; every escaping class and direct non-ASCII UTF-8; integer and null constraints; duplicate and unknown field rejection where parsing applies; locale, timezone, environment, filesystem, and source-iteration independence; renderer parity; no-partial report behavior; compatibility fixtures; and raw-value leakage checks. This authority-only decision adds no Java test.

#### Required documentation changes

Update exactly `docs/decisions.md`, `docs/milestones/first-ga.md`, `docs/architecture.md`, `docs/reference/scan-contract.md`, `docs/reference/public-contracts.md`, and `docs/reference/privacy-and-fingerprints.md`; create `docs/reference/report-schema-v1.md`; and update `scripts/docs-check.sh`. No runtime, Java test, build, dependency, configuration, fixture, adapter, machine-readable schema, migration, release, publication, CI, or repository-setting path is authorized.

### Checked-in facts, assumptions, and decision limits

The following are checked-in facts:

- `fixtureguard.report.v1` is the locked visible report identity and core owns its safe canonical model and renderers.
- Per-finding information is limited to detector ID, severity, repository-relative path, line, column, safe fingerprint, waiver state, and category-only message.
- D013 fixes sole severity `error`, detector/message pairs, semantic coordinates, canonical order, and `fgfp1`; waiver state, severity, and message do not affect order.
- D015 keeps unwaived, active-waiver, and expired-waiver findings visible. Active-waiver findings are non-failing; unwaived and expired-waiver findings contribute to exit `1` only after a complete scan.
- D009 forbids clean or partial success after incomplete input, invalid configuration, or tool failure.

The candidates below are contract alternatives, not runtime measurements. The recommendation assumes first-GA consumers can derive one Boolean clean/failing condition by inspecting waiver-state tokens and benefit more from minimization than a duplicated outcome. It does not claim customer, production, corpus, migration, compatibility, or usability evidence. Exact text layout, SARIF mapping, output destinations, configuration grammar, full waiver-file grammar, and adapter behavior remained outside D016; D022 later resolves SARIF mapping without changing D016.

D012 requires checked-in `main` authority and human-reviewed manual merge. An unmerged branch or pull request does not override the authority already present on `main`; the normative wording below applies when this decision is merged.

### Candidate comparison

Exactly three report-model families were compared:

| Criterion | Minimal findings-only report | Explicit-outcome report | Metadata-rich report |
| --- | --- | --- | --- |
| Determinism and byte stability | **Selected.** Identity plus ordered findings has no redundant derived value. | Deterministic only with an additional outcome invariant. | Metadata and counters enlarge the variable byte surface. |
| Wrong-green resistance | A report exists only after complete evaluation and failure is derived from waiver states. | A duplicated outcome can contradict findings. | Multiple derived values increase inconsistency risk. |
| Privacy and data minimization | Exposes only identity and the locked finding allowlist. | Adds one safe but unnecessary field. | Creates the broadest metadata and leakage surface. |
| Readability and reviewability | Small and direct. | Outcome is convenient but redundant. | Verbose metadata distracts from findings. |
| JSON consumer ergonomics | Consumers perform one simple findings scan. | Offers the easiest immediate lookup but at the cost of duplication. | Extra fields encourage accidental consumer dependencies. |
| Text and SARIF parity | One finding model drives every future renderer. | Renderers must preserve an additional invariant. | Renderer divergence risk is highest. |
| Compatibility and schema evolution | Smallest exact public surface. | Adds one public token and invariant. | Adds the most fields and evolution obligations. |
| Solo-maintainer implementation and support | Lowest burden. | Moderate validation and support burden. | Highest burden. |
| Golden-test suitability | Smallest set of stable vectors. | Requires outcome-consistency vectors. | Requires many metadata and consistency vectors. |
| Java 21 fit without a JSON dependency decision | Plain immutable values and a list are sufficient. | Also straightforward, but redundancy has no Java benefit. | Java types are available but do not justify the larger contract. |
| Empty, active-only, mixed, and repeated-equal behavior | Empty and active-only are clean; unwaived or expired is failing; repetitions remain. | Every case must duplicate the derived outcome correctly. | Counts and outcomes must remain mutually consistent in every case. |
| Deferred-contract interaction | Avoids configuration, time, exit, destination, and SARIF coupling. | Couples the report more tightly to completion/outcome. | Directly depends on several deferred surfaces. |

The minimal findings-only family is selected. The explicit-outcome family is rejected because a redundant outcome adds inconsistency and compatibility burden without strengthening the complete-operation boundary. The metadata-rich family is rejected because timestamps, versions, counts, paths, invocation data, and related metadata weaken minimization and determinism while coupling the report to deferred contracts.

### Adopted report availability and top-level model

- A canonical report exists only after selection, loading, detection, complete waiver validation, and evaluation finish successfully. Both clean and finding-bearing complete scans may produce a report.
- Incomplete selection, missing or unreadable input, invalid UTF-8, oversized or raced input, invalid waiver or configuration input, or tool or rendering failure produces no successful `fixtureguard.report.v1` report and no partial report. A truncated transport write is not a report and cannot be treated as success. Error-envelope and diagnostic serialization remain outside this grammar.
- The top-level JSON object has exactly two required, non-null members in this order: `schema`, then `findings`.
- `schema` is a string whose value is exactly `fixtureguard.report.v1`. It is a visible report-format identity, not a machine-readable JSON Schema claim.
- `findings` is an array of finding objects. An empty complete report uses an empty array, never `null` or an omitted member.
- No top-level outcome or counter exists. A complete report is semantically failing when any finding has waiver state `unwaived` or `expired`; otherwise, including empty and active-only reports, it is semantically clean. The bounded CLI planner maps those complete outcomes to planned exits `1` and `0`, and the class-name launch path applies the final exit; exit-`2` conditions yield no report.
- Tool version, timestamps, run or reference date, repository root, configuration path, nominated paths, selected-file count, finding count, exit code, environment, host, invocation, and every other metadata field are excluded. Unknown top-level members are forbidden.

### Adopted finding grammar and behavior

Every finding object contains exactly these required, non-null members in this order:

1. `detectorId`: a JSON string equal to one locked D004 detector ID.
2. `severity`: the exact JSON string `error`.
3. `path`: the unchanged, normalized repository-relative `/` path defined by D013; serialization does not re-normalize it or consult the filesystem.
4. `line`: a positive JSON integer using D013 semantic coordinates.
5. `column`: a positive JSON integer using D013 semantic coordinates.
6. `fingerprint`: the D013 fingerprint for the detector, path, line, and column, lexically `fgfp1:` followed by 64 lowercase hexadecimal characters.
7. `waiverState`: exactly one lowercase JSON string token: `unwaived`, `active`, or `expired`. These tokens are selected independently of the Java enum constants.
8. `message`: the exact D013 category-only message corresponding to `detectorId`.

Unknown finding members and all null values are forbidden. Findings remain in D013 canonical order: path, line, column, detector ID, then fingerprint. Severity, message, and waiver state never affect ordering. Empty and active-only arrays are clean; an unwaived or expired element makes the complete report failing; mixed states all remain visible. Repeated equal findings remain repeated in the array and are never deduplicated.

### Adopted canonical JSON byte grammar

- Encoding is UTF-8 without a byte-order mark.
- Output is compact JSON with no insignificant whitespace. Exactly one line-feed byte `0x0A` follows the closing top-level `}`; no other trailing byte is permitted.
- Top-level members, finding members, and the findings array use the exact orders above. Renderers do not independently re-sort.
- JSON quotation mark and reverse solidus are escaped as `\"` and `\\` when present.
- U+0008, U+0009, U+000A, U+000C, and U+000D are escaped as `\b`, `\t`, `\n`, `\f`, and `\r`. Other U+0000 through U+001F control characters use lowercase `\u00xx` escapes.
- Solidus `/` is never escaped.
- Every other Unicode scalar value is emitted directly in its shortest well-formed UTF-8 encoding, without `\u` escaping or Unicode normalization. Unpaired UTF-16 surrogates are invalid and cannot produce a report.
- Positive integers use their shortest unsigned ASCII decimal form, with no leading zero, sign, fraction, decimal point, or exponent.
- Duplicate object keys and null values are forbidden.
- Canonical bytes depend only on the complete safe canonical model. Rendering does not read locale, timezone, environment, filesystem state, platform line separators, source collection iteration order, clocks, or external services.

These rules are normative independently of any future JSON library. D016 selects no dependency or serializer.

### Renderer, privacy, examples, and compatibility contract

Core owns one safe canonical semantic report model. D016 requires every canonical
JSON, text, or SARIF projection to consume that model, preserve finding order
and multiplicity, and add no private data. At D016's adoption, exact text
formatting, SARIF mapping, adapter destinations, and console behavior remained
deferred. D019 later selected exact canonical text and default-console behavior,
D021 selected Maven line-payload and lifecycle behavior, and D022 selected the
exact SARIF mapping. Those later decisions do not change the D016 model.

Reports never contain or derive reconstructable data from raw or normalized matches, snippets, fixture content, candidate or normalized lengths, parsed detector data, absolute paths, waiver reasons, expiry metadata or source text, reference time, secrets, credentials, private identifiers, sensitive causes, or neighboring content. Report serialization neither recomputes nor changes `fgfp1`, adds no fingerprint inputs, and does not independently re-sort findings.

The normative human-readable grammar is `docs/reference/report-schema-v1.md`. Its empty and mixed-state examples use only public synthetic D013 structural vectors and fixed category messages, preserve canonical order, and contain no match or waiver metadata. They establish report grammar only, not configuration, waiver-file, CLI, Maven, text, or SARIF grammar.

Both semantic acceptance and canonical bytes are compatibility obligations under `fixtureguard.report.v1`. Adding, removing, renaming, or reordering a field; changing requiredness, type, null policy, unknown-field policy, a token or its allowed inventory, member or array order, encoding, BOM, whitespace, escaping, Unicode, integer, or final-newline rules is incompatible and requires a new visible report identity plus a dedicated decision PR. Clarification that changes neither the accepted semantic documents nor canonical bytes may retain v1. Silent reinterpretation is forbidden.

### Localized implementation evidence and unchanged boundaries

D016 locks this contract. Core implements
`CanonicalReportV1.create(List<EvaluatedFinding>)` as a bounded semantic model
over a caller-supplied, already complete, evaluated, canonically ordered list.
It validates nulls and nondecreasing order, preserves exact finding references,
order, waiver states, and multiplicity in one immutable defensive copy, and
derives clean state on demand from Java waiver states. `schema()` returns
exactly `fixtureguard.report.v1`. Core implements
`CanonicalReportV1JsonRenderer.render(CanonicalReportV1)` as a bounded stateless
renderer over that safe model and returns exact D016 canonical UTF-8 bytes. It
maps Java waiver states to the exact lowercase tokens, preserves model order and
multiplicity, and returns a fresh byte array ending in exactly one LF. These are
localized implementation-boundary facts retained with the contract, not a
project-wide status ledger.

Core implements `ExplicitNominatedFixtureReportOrchestrator.createReport(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated waiver-evaluation and canonical-report primitives. It invokes `ExplicitNominatedFixtureWaiverOrchestrator.evaluate` exactly once, passes the returned canonical `List<EvaluatedFinding>` unchanged to `CanonicalReportV1.create` exactly once, and returns the resulting semantic report unchanged. Delegated failures and validation precedence propagate unchanged; no report is created when either call fails, including invalid waiver input after zero findings. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, mapping, mutation, transformation, renderer invocation, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or output.

Core implements `ExplicitNominatedFixtureJsonReportOrchestrator.render(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated semantic-report and canonical JSON-renderer primitives. It invokes `ExplicitNominatedFixtureReportOrchestrator.createReport` exactly once, passes the returned `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, suppression state, renderer validation, and failure precedence propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, cloning, mapping, mutation, report reconstruction, finding transformation, waiver-state reinterpretation, fingerprint recomputation, byte inspection, rewriting, re-encoding, BOM/newline handling, alternate serialization, destination handling or writes, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or side-effect output.

Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. It invokes `ResolvedFixtureSelector.resolveAndLoad` exactly once, passes the exact resolved fixtures and detector IDs to `ExplicitFixtureBatchOrchestrator.createFindings` exactly once, passes those unchanged findings with the exact resolved waivers and caller-supplied date to `ExactFingerprintWaiverEvaluator.evaluate` exactly once, passes the unchanged evaluated findings to `CanonicalReportV1.create` exactly once, and directly returns the report.

The facade uses only the one final `ResolvedFixtureSelection`; it does not bypass the resolver, reconstruct nominations, invoke an alternate selector or nominated-path facade, reacquire controls, or introduce an identity/state-losing phase. Resolver-owned configuration, control, waiver-document, selection, and loading failures precede detector execution. Malformed and duplicate waiver documents therefore fail before detectors, while null `referenceDate` validation occurs only after successful detector execution, including a zero-finding run. Detector execution precedes waiver evaluation, waiver evaluation precedes semantic-report creation, and every delegated failure yields no report or partial result. The facade adds no prevalidation, catch, translation, wrapping, suppressed exception, retry, fallback, sorting, filtering, deduplication, copying, reconstruction, mutation, transformation, waiver-state reinterpretation, fingerprint recomputation, renderer invocation, destination, clock, environment, network, logging, output, adapter, or retained state.

Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

The D018 resolver itself does not invoke the report compositions. D022, D023,
and D024 separately govern SARIF mapping, CLI format selection, and release.
D016 does not settle adapter destinations or writes, nominated text/SARIF
composition, SARIF orchestration, Maven format behavior, installed-command
delivery, or release and readiness state.

At D016's adoption, exact configuration grammar and YAML keys, full waiver-file grammar, parser error wording, text/console formatting, SARIF mapping, output destinations, and configuration auto-discovery precedence remained deferred. D017 later resolves the configuration and waiver-file representation, linkage, discovery, path, control-input, and category-only diagnostic requirements, and D022 later resolves SARIF mapping, without changing D016. D016 defines no JSON library, machine-readable JSON Schema, runtime API, configuration or waiver-file example, error envelope, adapter behavior, migration, release, publication, or readiness evidence.

The finding allowlist, D013 identity/order and `fgfp1`, D014 size contract, D015 waiver semantics, detector inventory/defaults, CLI commands and exit meanings, architecture and distribution direction, privacy rules, wrong-green behavior, and product exclusions remain unchanged.

## D017 — First-GA configuration and waiver-file contracts

D017 is the durable merged representation authority for FixtureGuard's first-GA external control inputs. The D017 decision itself was authority-only and did not implement the contracts or establish readiness. Subsequent core work implements complete document parsing and merged-D018 explicit-path stable control acquisition, real root/path resolution, detector-set and waiver resolution, control identity/exclusion, parser integration, immutable complete resolved selection, and direct composition of that exact result through detector execution, explicit-date waiver evaluation, and semantic-report creation under the exact contracts below. Separate facades directly compose that exact report to canonical JSON or text bytes without changing those contracts.

### Decision change evidence

#### Previous decision

Before D017 merged, D003 through D016 already locked explicitly nominated repository-relative fixture inputs, the five detector IDs and their default/opt-in posture, exits `0`/`1`/`2`, privacy and wrong-green boundaries, D013 finding identity and `fgfp1`, D014's 8 MiB selected-fixture limit, D015 waiver semantics, and D016 report semantics and bytes. Exact configuration keys and grammar, full waiver-file grammar, control-file linkage, repository-root derivation, discovery and precedence, parser-visible validation, and control-file diagnostics were deferred.

#### Proposed change

The change adopted by manual merge is versioned `fixtureguard.config.v1` and `fixtureguard.waivers.v1` YAML 1.2.2 Core-schema contracts; one explicit `waiverFile` linkage; one repository root derived from the resolved configuration parent; closed path and detector activation rules; no discovery or ambient overrides; separate fixed **1,048,576-byte (1 MiB)** encoded-byte limits for each control file; stable non-symlink regular-file loading; deterministic control-versus-fixture isolation; privacy-safe category diagnostics; and complete failure before any partial result.

#### Necessity

Core can already produce deterministic canonical JSON bytes from caller-supplied nominations, detector IDs, waiver values, and a reference date. A configuration-resolved pipeline cannot safely map external documents into those bounded primitives while grammar, linkage, path identity, control-file isolation, activation, discovery, and validation remain unresolved. Leaving those choices implicit risks adapter divergence, silent typos, control files entering detectors, partial waiver application, and wrong-green results.

#### Schedule impact

This decision preceded separate parser/domain and configuration-resolved execution objectives. Manual merge unblocked those later objectives but did not itself advance runtime behavior, adapters, destinations, text or SARIF rendering, packaging, release, publication, or readiness.

#### Support and maintenance impact

One versioned configuration mapping, one explicit linked waiver file, closed keys, exact detector IDs, no ambient precedence, and a semantic rather than presentation-level YAML profile minimize user-error and solo-maintainer support surfaces. The independent 1 MiB limits bound parser-facing input while retaining generous headroom for the deliberately small human-reviewed control documents. That headroom is a product/support assumption, not customer, production, corpus, latency, memory, or usability evidence.

#### Compatibility or migration impact

FixtureGuard has no released configuration or waiver-file artifact, so no migration is performed. The accepted node sets and semantics of `fixtureguard.config.v1` and `fixtureguard.waivers.v1`, including control-file exclusion from fixtures, are compatibility obligations. A future incompatible grammar, identity, path, linkage, activation, control-limit, or control-isolation change requires a new visible identity and dedicated decision; a clarification may retain v1 only when it changes neither accepted input nor meaning.

#### Required test changes

The document-parser implementation adds acceptance/rejection vectors for every supported and rejected YAML feature; exact keys, types, null/empty/unknown/duplicate behavior; portable lexical paths; detector defaults and full replacement; waiver linkage and D013/D015 mapping; exact-below, exact-boundary, and exact-above 1 MiB byte counts; and strict UTF-8/BOM behavior. Later filesystem-loading work must add real root/path resolution plus missing, unreadable, nonregular, symlinked, raced, and stable-control-size vectors.

Control-isolation tests must cover direct nomination of the resolved configuration and linked waiver individually, through stable hard-link aliases, and alongside an overlapping directory nomination. Transitive-exclusion tests must cover each control individually and both together through `paths: ["."]`, nested directories, overlapping nominations, and stable hard-link aliases. They must prove that neither control reaches D014 fixture-size enforcement, strict fixture decoding, detectors, findings, fingerprints, waiver association as a finding, reports, or bytes; that indeterminate identity, replacement, growth, shrinkage, and classification races fail incomplete; and that controls as the only otherwise supported files preserve the zero-selected-supported-files error.

The parser suite covers complete validation, no-partial-result behavior, presentation and semantic order independence, privacy-safe category failures, and parser/path-lexical/linkage/detector-default/D015/control-byte-size vectors. Later integration suites must cover selection and association order independence, CLI/Maven semantic parity, filesystem root and path behavior, symlinks, control identity, stable-read races, and complete-operation wrong-green handling. The D017 decision PR itself added no Java test or fixture.

#### Required documentation changes

Update exactly `README.md`, `CODEX.md`, `docs/decisions.md`, `docs/milestones/first-ga.md`, `docs/architecture.md`, `docs/reference/cli.md`, `docs/reference/scan-contract.md`, `docs/reference/public-contracts.md`, `docs/reference/privacy-and-fingerprints.md`, and `scripts/docs-check.sh`; create exactly `docs/reference/configuration-v1.md` and `docs/reference/waiver-file-v1.md`. No other authority, report-schema, Java, test, fixture, dependency, build, adapter, workflow, release, publication, migration, or repository-setting path is authorized.

### Checked-in facts, assumptions, and decision limits

The following checked-in facts constrain this decision:

- The public command remains exactly `fixtureguard check --config fixtureguard.yml`; `--config` is mandatory.
- Nominated fixture paths remain repository-relative, supported suffixes remain exact and lowercase, and zero selected supported files remains an error.
- Default detectors remain `email`, `payment_card`, and `iban`; `public_ipv4` and `fr_phone` remain opt-in.
- D014's fixed 8,388,608-byte limit applies only to selected supported fixture files.
- D013 and D015 already define exact fingerprint, reason, expiry, duplicate, unmatched, preservation, and one-run UTC-derived reference-date semantics.
- D016's `fixtureguard.report.v1` model and bytes remain unchanged.

The selected 1 MiB control-file bound and the assumption that first-GA control documents remain human-reviewable within it are product choices, not measured runtime evidence. D017 selects no YAML library, Java API, parser dependency, runtime diagnostic string, Maven parameter, output destination, text format, or SARIF mapping. The current parser's pinned SnakeYAML Engine 3.0.1 dependency and narrow Java API are implementation choices behind that library-neutral contract.

### Candidate-family comparison

Exactly three coherent configuration-and-waiver families were compared:

| Criterion | Versioned explicit-list YAML plus one linked waiver YAML | Unversioned per-detector YAML plus fixed sidecar | Rich nested policy with inline or discovered waivers |
| --- | --- | --- | --- |
| Determinism | **Selected.** Closed identities, lists, and one linkage have one interpretation. | Fixed sidecar identity is implicit. | Discovery and nested merging add state. |
| Wrong-green resistance | Unknown or invalid input fails completely. | Sidecar absence can be confused with no waivers. | Partial nested policy or discovery is harder to reject atomically. |
| Privacy and diagnostics | Small closed surfaces support fixed category-only failures. | Implicit sidecar lookup adds path disclosure pressure. | Inline policy and discovery enlarge input-bearing failure surfaces. |
| Compatibility | Visible identities make incompatible evolution explicit. | No identity invites silent reinterpretation. | A large initial identity freezes unnecessary surface. |
| Java parser burden | One semantic YAML profile and two shallow node shapes. | Simple syntax but custom sidecar and boolean contradiction handling. | Highest nesting, union, merge, and discovery burden. |
| Self-serve clarity | One explicit config and optional explicit waiver path. | Hidden sidecar relationship must be learned. | Many placement and precedence choices burden users. |
| Typo detection | Closed keys and detector tokens reject typos. | Closed booleans can reject keys but create contradictory states. | Rich optional nesting increases typo surface. |
| Root/path clarity | Config real parent is the single root for both inputs. | Sidecar location is implicit and less portable. | Discovery creates multiple candidate roots. |
| Detector defaults/opt-ins | Absent list uses locked defaults; present list is one full set. | Per-detector booleans can contradict or obscure defaults. | Per-path/nested policies exceed first-GA need. |
| Waiver reviewability | One separately reviewed exact-fingerprint file. | Sidecar is reviewable but linkage is hidden. | Inline/discovered entries fragment review. |
| Stale-suppression safety | Complete one-file validation preserves D015. | Similar entries, but implicit absence is ambiguous. | Cascades and precedence risk partial application. |
| Control/fixture separation | Both known controls are identified before selection. | An implicit sidecar complicates authoritative identity. | Inline and discovered controls blur the boundary. |
| CLI/Maven parity | Both adapters can delegate one resolved model. | Each adapter must reproduce sidecar lookup. | Each adapter must reproduce discovery and precedence. |
| Solo-maintainer support | Smallest complete explicit surface. | Moderate hidden-convention burden. | Highest documentation and support burden. |
| Synthetic testability | Closed documents and paths have bounded vectors. | Sidecar lookup adds ambient vectors. | Discovery and nesting multiply fixtures and states. |
| Deferred destinations/text/SARIF | Independent of all three. | Mostly independent but tied to sidecar convention. | Rich policy tends to absorb unrelated output choices. |

The versioned explicit-list family is selected. The fixed-sidecar family is rejected because its implicit identity and lookup weaken root clarity, compatibility, and control isolation. The rich family is rejected because inline or discovered waivers, nesting, cascades, and per-path policy add unsupported ambiguity and support cost.

### Control-size comparison

| Candidate | Assessment |
| --- | --- |
| No separate control-file maximum | Rejected because parser exposure and oversized-input behavior would depend on implementation defaults. |
| Reuse D014's 8,388,608-byte fixture maximum | Rejected because it conflates control and fixture inputs and exposes an unnecessarily large parser surface. |
| Independent 1,048,576-byte maximum for each control file | **Selected.** It is deterministic, adapter-independent, and conservative for a closed human-reviewed grammar. |

The limits are per control file, not aggregate. They do not change, configure, or reinterpret D014.

### YAML profile comparison and adopted syntax

The earlier presentation-profile candidate—double-quoted values only, one physical line per scalar, and block collections except for one empty-sequence exception—is rejected. A parser event stream could enforce those source styles, but that would couple the public contract to presentation metadata without improving the accepted semantic graph or wrong-green behavior. General object-bound YAML is also rejected because it would lose evidence needed to reject tags, aliases, duplicates, and unsupported node kinds.

Both v1 documents use this closed semantic YAML 1.2.2 Core-schema profile:

- The UTF-8 stream contains exactly one document. Optional `---` and `...` document markers are accepted.
- Comments and blank lines are accepted, ignored, and never retained.
- Block and flow mappings and sequences are accepted.
- Plain, single-quoted, double-quoted, literal, and folded scalar styles are accepted only when implicit Core-schema resolution yields a string at a string-valued contract position.
- Mapping presentation order is semantically irrelevant.
- Directives, explicit tags, anchors, aliases, merge keys, recursive graphs, multiple documents, duplicate mapping keys, collection-valued keys, and other non-string keys are invalid.
- Null, Boolean, numeric, and every other non-string scalar is invalid wherever a string is required.
- Unknown keys, wrong node shapes, and field-specific invalid empty values are invalid.
- After YAML-defined scalar decoding, values are not trimmed, Unicode-normalized, coerced, interpolated, expanded, or reconstructed.
- Environment variables, system properties, shell expansion, includes, imports, templates, constructors, and local or remote references do not exist.

The current implementation inspects parser tokens and composed nodes before domain construction and uses no bespoke raw-text lexer. The [YAML 1.2.2 specification](https://yaml.org/spec/1.2.2/) separates representation, serialization, and presentation. Pinned SnakeYAML Engine 3.0.1 supplies the implementation-time low-level scan/compose facilities; D017 remains normative independently of that library or dependency.

### Configuration identity and grammar

The normative self-contained grammar is [`docs/reference/configuration-v1.md`](reference/configuration-v1.md). A valid structural example is:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
detectors:
  - "email"
  - "payment_card"
  - "iban"
waiverFile: "fixtureguard-waivers.yml"
```

The root is a mapping with exactly these case-sensitive keys:

| Key | Required | Value |
| --- | --- | --- |
| `schema` | yes | String exactly `fixtureguard.config.v1`. |
| `paths` | yes | Nonempty sequence of nonempty repository-relative path strings. |
| `detectors` | no | Nonempty sequence of unique locked detector-ID strings. |
| `waiverFile` | no | One nonempty repository-relative lowercase `.yml` path string. |

Unknown keys, duplicate keys, missing required values, nulls, wrong node kinds, empty `paths`, empty path members, a present empty `detectors`, duplicate detectors, an empty `waiverFile`, and invalid field strings invalidate the complete configuration.

`paths` order is semantically irrelevant. Exact repeated nominations and directory overlaps are accepted and idempotently deduplicated, except that a stable direct nomination of either control file is always invalid. An absent `detectors` selects exactly `email`, `payment_card`, and `iban`. A present `detectors` is the complete enabled set, not an addition to defaults, and contains unique values only from `email`, `payment_card`, `iban`, `public_ipv4`, and `fr_phone`. No custom detector, regular expression, severity, detector parameter, plugin, size override, or per-path detector policy exists.

### Repository root, paths, discovery, and precedence

- An absolute `--config` argument is accepted. A relative argument resolves exactly once against the invocation working directory captured at launch.
- The argument's parent is resolved to its canonical real directory before the terminal entry is inspected. That parent is the semantic repository root; the terminal configuration entry is never followed as a symlink.
- The configuration filename must end with exact lowercase `.yml`. It must be one readable, stable, non-symlink regular file.
- `paths` and `waiverFile` resolve against the same root, making configuration-relative and repository-relative bases identical.
- A configured path uses `/` separators and is either exact `.` or nonempty segments separated by one `/`.
- Absolute, drive, UNC, URI, reverse-solidus, empty-segment, internal `.`-segment, `..`, control-character, NUL, glob, wildcard, leading-negation, and exclusion forms are invalid.
- Nominations may identify regular files or recursively traversed directories. A directly nominated unsupported-extension regular file is invalid. Unsupported regular files encountered transitively under a directory are ignored.
- Supported fixture extensions remain exactly `.json`, `.yaml`, `.yml`, `.xml`, `.properties`, `.csv`, `.txt`, `.http`, and `.sql`.
- Outward nomination symlinks are escaping input; inward nomination symlinks are unsupported input; broken or safely indeterminate nomination symlinks are incomplete input. No nomination symlink is followed.
- There is no Git-root search, parent search, automatic configuration discovery, default filename lookup, fixed waiver sidecar, inline waiver, directory discovery, cascade, include, import, network reference, or environment substitution.
- CLI, Maven, environment variables, system properties, working directory, configuration directory, and future defaults cannot override document values. The captured working directory only resolves an explicit relative config argument.
- D017 defines no Maven parameter. The implemented D021 Maven adapter delegates the same resolved semantic configuration without an override layer.

### Control inputs are never fixture inputs

The resolved configuration and linked waiver, when present, are control inputs regardless of their `.yml` suffix:

- Their stable normalized paths and trustworthy regular-file object identities are established and retained before fixture selection.
- A `paths` entry that directly resolves to either control path or the same stable object, including a hard-link alias, is invalid and maps to exit `2`.
- Direct nomination remains invalid when another nomination also contains the same control transitively; direct failure precedes directory exclusion.
- A nomination symlink targeting a control remains a symlink failure, not an exclusion.
- Directory traversal excludes any transitive path or hard-link identity matching either control before finalizing the fixture set, including with `paths: ["."]`.
- The exclusion is deterministic, order-independent, and part of the complete eligible-fixture definition. It is neither a skipped unknown input nor a silent incomplete scan.
- Neither control may reach D014 fixture-size enforcement, strict fixture loading, detector evaluation, finding construction, fingerprint computation, waiver association as a finding, or reports/renderers.
- Both control identities are revalidated around selection. An indeterminate comparison, inability to prove non-aliasing, replacement, or other race is incomplete input rather than permission to scan or exclude uncertain bytes.
- A stable direct identity match is invalid direct nomination; an unstable or uncertain match is incomplete input.
- The existing zero-selected-supported-files error is applied after control exclusion and ordinary extension filtering.
- If `waiverFile` is absent, only the resolved configuration is a control identity; no implicit waiver identity exists.

### Waiver linkage and grammar

Absent `waiverFile` means an empty waiver list and no lookup. Present `waiverFile` identifies exactly one root-contained readable, stable, non-symlink regular file whose name ends in exact lowercase `.yml`. Every below-root component and the terminal entry is inspected without following symlinks. Absolute, escaping, missing, unreadable, nonregular, wrong-type, malformed, and indeterminate linkage invalidates the complete operation.

Inline waivers, fixed sidecars, directory discovery, multiple or cascading files, includes/imports, network references, environment substitution, and overrides are forbidden.

The normative self-contained grammar is [`docs/reference/waiver-file-v1.md`](reference/waiver-file-v1.md). A valid structural example is:

```yaml
schema: "fixtureguard.waivers.v1"
waivers:
  - fingerprint: "fgfp1:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    reason: "approved synthetic placeholder"
    expiry: "2030-12-31"
```

The root is a mapping with exactly required `schema` and `waivers`. `schema` is the string `fixtureguard.waivers.v1`; `waivers` is a sequence and may be empty. Each entry is a mapping with exactly required string members `fingerprint`, `reason`, and `expiry`. Root order, entry member order, and entry order are semantically irrelevant. Unknown, missing, duplicate, null, or wrong-type members invalidate the complete file.

Fingerprint is passed unchanged into D013/D015 and must be exactly `fgfp1:` plus 64 lowercase hexadecimal characters. Expiry is passed unchanged and must be an exact valid canonical ten-ASCII-character `YYYY-MM-DD` proleptic-Gregorian date. The YAML-decoded reason is passed otherwise unchanged to D015's transient validation: it must contain at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. It is never trimmed, normalized, retained, logged, reported, or used in a fingerprint.

All entries and every duplicate fingerprint are validated before association. Duplicate fingerprints, including identical entries, invalidate the complete list order-independently. Valid unmatched fingerprints remain inert. Entry order cannot affect association or canonical output. Any invalid file or member produces no partial waiver list, evaluation, report, or bytes. The linked waiver remains a control input and never becomes a fixture.

### Independent control-file size, type, and stable-read contract

Each configuration file and each referenced waiver file is an independent control file with a maximum original encoded size of exactly **1,048,576 bytes (1 MiB)**.

- A trustworthy stable control file at or below 1,048,576 encoded bytes is size-eligible. A trustworthy stable control file at 1,048,577 bytes or above is unsupported oversized control input.
- The limit is fixed and non-configurable and has no CLI, Maven, YAML, environment-variable, system-property, per-path, per-file, aggregate, or other override.
- The limit is measured over original encoded bytes before decoding and includes comments, whitespace, document markers, and forbidden UTF-8 BOM bytes.
- The configuration and waiver limits are independent rather than cumulative; no repository, scan, process, or run budget is created.
- D014's 8,388,608-byte limit continues to apply only to selected supported fixture files; it does not apply to configuration or waiver control files.
- Empty control files are size-eligible but fail the required document grammar.

The merged-D018 control loader implements this retained D017 sequence:

1. resolve containment and inspect applicable path components without following symlinks;
2. open the terminal entry without following a symlink and establish readable regular-file type, trustworthy identity, exact encoded size, and change metadata;
3. revalidate the opened object before reading;
4. reject a trustworthy stable size above 1 MiB before full decoding or parsing;
5. read exactly the captured eligible byte count into a buffer bounded to 1 MiB;
6. treat premature EOF as shrinkage and probe one additional raw byte to detect growth;
7. revalidate path, handle, type, identity, size, and trustworthy change metadata after reading;
8. decode only the stable snapshot as strict UTF-8, explicitly rejecting rather than stripping a leading UTF-8 BOM;
9. parse and validate the in-memory snapshot; and
10. retain and revalidate the control identities before and after fixture selection before publishing any successful result.

No charset fallback, replacement character, locale or platform-default decoding, Unicode normalization, partial decoding, truncation, streaming around the limit, warning-and-continue behavior, partial parse, or absent-file fallback exists.

### Symlink, race, and failure precedence

- A terminal configuration symlink or any below-root waiver-path symlink is never used for content. Classification-only resolution maps an outward target to escaping control input, an inward target to unsupported control input, and a broken or safely indeterminate target to incomplete control input.
- Initial missing, unreadable, nonregular, or indeterminate control input is unavailable or incomplete.
- Only a trustworthy identity-stable file whose verified size is above 1 MiB is oversized control input.
- Growth, shrinkage, premature EOF, an additional raw byte, removal, replacement even with identical content or size, type change, symlink substitution, or mismatched or indeterminate identity, size, or change metadata is raced/incomplete control input.
- A detected race takes precedence over apparent encoding, YAML, domain, later oversized, or fixture-exclusion classification.
- Stable BOM or malformed UTF-8 is invalid control encoding. Stable malformed YAML or domain content is invalid configuration or waiver input.
- Every control failure maps to exit `2` and yields no partial configuration, waiver list, selected fixture set, findings, report, or bytes.

### Diagnostics, privacy, and complete-operation boundary

The byte-array parser exposes only fixed safe categories `UNSUPPORTED_OVERSIZED_CONTROL_INPUT`, `INVALID_CONTROL_ENCODING`, `INVALID_CONTROL_YAML`, `INVALID_CONFIGURATION`, and `INVALID_WAIVER`. The merged-D018 filesystem resolver also exposes only fixed safe categories that distinguish invalid locator/extension, unavailable or nonregular input, outward/inward/broken/indeterminate symlink input, raced input, and direct control nomination. The CLI implements configuration-resolved safe-error mapping into immutable pre-transport diagnostic payloads, caller-channel diagnostic transport, exact invocation coordination, descriptor-backed process channels, and class-name final-exit application; implementation exception text never becomes public diagnostic content.

A diagnostic may include only a normalized already-validated repository/configuration-relative path after the root is safely established; otherwise it contains the category only. It never includes the raw config argument, absolute root, observed size, file identity, timestamps, YAML source, scalar values, parser payload or cause, reason, expiry source text, unnecessary fingerprint, raw or normalized match, snippet, secret, credential, or private identifier.

Every control file is bounded, read, stability-verified, decoded, parsed, and schema-validated completely before a resolved value becomes available. Both controls and all waiver entries are complete before fixture selection and evaluation. Invalid or unknown input cannot be ignored, warned past, partially applied, or mapped to exit `0` or `1`.

### Compatibility posture and rejected behavior

`fixtureguard.config.v1` and `fixtureguard.waivers.v1` cover both semantic acceptance and the path/linkage/control behavior above. Adding, removing, renaming, or changing a key, member, type, requiredness, null/empty/unknown/duplicate rule, YAML feature, identity, detector mapping, path base, linkage, discovery, precedence, size limit, stable-read rule, direct-control failure, transitive exclusion, or validation result is incompatible and requires a new visible identity and dedicated decision. Clarifications cannot silently change the accepted document set or meaning.

Rejected behavior includes automatic discovery, default sidecars, inline or cascading waivers, hidden ambient overrides, multiple control files, control-file scanning, partial configuration or waiver results, partial reports, user-configurable size limits, and presentation-only YAML restrictions.

### Localized implementation evidence and unchanged boundaries

D017 durably locks representation and resolution authority. Core implements complete encoded-`byte[]` parsing and semantic mapping through `ControlDocumentParser`: immutable `ConfigurationV1` and canonical immutable `List<ExactFingerprintWaiver>` results, complete validation, fixed safe category failures, and no source/parser retention. Pinned SnakeYAML Engine 3.0.1 is an implementation choice behind D017's library-neutral semantics. Core also implements merged D018's bounded explicit-path filesystem acquisition, real-root and configured-path resolution, stable control identity and control-versus-fixture classification/exclusion, parser integration, detector-set resolution, optional waiver loading, and immutable complete resolved selection. The separate configuration-resolved semantic-report facade consumes that exact result and creates the semantic report after detector execution and explicit-date waiver evaluation; the still-separate JSON and text facades each consume only that report and return the corresponding renderer's canonical bytes unchanged.

D019 through D024 separately govern text, adapters, SARIF, CLI format selection,
and release without changing D017. Adapter destination/file behavior, nominated
text or SARIF composition, SARIF orchestration, and Maven format behavior are
outside D017.

The public command forms, exits, fixture extensions, detector inventory/defaults, D013 coordinates/order/`fgfp1`, D014 fixture-size enforcement, D015 waiver behavior, D016 report model and bytes, module ownership, local/offline architecture, distribution direction, first-GA scope, and product exclusions remain unchanged. `docs/reference/report-schema-v1.md` remains the separate unchanged D016 authority.

## D018 — Stable control-handle architecture

**Adopted status:** D018 is merged authority and selects the precisely bounded threat-model revision for first GA. Its decision PR recorded evidence and a human architecture selection without runtime implementation. Core now implements the later bounded Java-only control-acquisition, resolution, reservation, fixture-isolation, and resolved-selection objective. D018 still authorizes no D014 retained-handle selector migration, native work, adapter, release, publication, or readiness claim.

### Decision change evidence

#### Previous decision

D009 requires every incomplete scan to fail rather than produce a clean result. D011 excludes native binaries from first GA. D017 requires each configuration and linked waiver control to be acquired as a readable, stable, non-symlink regular file; matched between named-path and opened-object identity; bounded and revalidated through reading, parsing, and fixture selection; and kept permanently outside fixture loading, detector evaluation, findings, fingerprints, and reports. Missing, unreadable, nonregular, symlinked, oversized, grown, shrunk, replaced, raced, or identity-indeterminate control input fails completely and maps to exit `2`.

D017 assumed that Java 21 could satisfy that complete guarantee without selecting an acquisition architecture. Before the later D018 implementation objective, core implemented only bounded parsing and semantic mapping of complete caller-supplied encoded control `byte[]` values. Issue #59 exposed that the required opened-object continuity and nonregular-entry safety could not honestly be implemented until authority selected an architecture or a precise threat boundary.

#### Proposed change

Merged D018 selects the precisely bounded threat-model revision for first GA. FixtureGuard will not promise integrity against a deliberately coordinating same-user/local writer capable of transiently changing repository state and fully restoring it between observations.

Control acquisition is Java-only and core-owned. The bounded implementation supports only filesystem-provider behavior that supplies secure relative no-follow traversal and opening, trustworthy non-null file identity, and stable type, size, and change observations. An absent, inconsistent, or indeterminate capability fails completely, maps to CLI exit `2` or D021's corresponding cause-free Maven exception, and has no ordinary-path, weaker provider, adapter, or plugin fallback. The implemented CLI and D021 Maven behavior delegate the same semantic boundary.

Exactly three deliberately coordinated event families are excluded when they affect acquisition or candidate/control alias classification while evading every required observation: a transient regular-object or hard-link terminal substitution, including a hard-link alias to the configuration or waiver control; and a transient FIFO, socket, device, directory, symbolic link, or other nonregular terminal substitution. For either terminal substitution, the original entry and every required Java-observable identity, type, size, and change value must be fully restored before the next Java-visible observation. The third excluded family is a deliberately coordinated in-place mutation of the same regular-file object: transient bytes affect acquisition or classification, then the original bytes and every required Java-observable identity, size, and change value are fully restored before the next observation. Ordinary, persistent, detected, or indeterminate workspace changes are not excluded. Stable or observable missing, unreadable, symlinked, nonregular, removed, replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte, type-mismatched, identity-mismatched, identity-indeterminate, capability-indeterminate, aliased-control, or zero-selected input still fails completely, maps to exit `2`, and yields no partial result. A stable or observable in-place mutation, or one for which identity, size, change state, or required capability is indeterminate, remains incomplete input with exit `2` and no partial result. It yields no partial configuration, waiver list, fixture set, finding, report, or bytes.

Java-only distribution remains the first-GA posture, and D011's native-binary exclusion remains unchanged. D018 preserves the existing shaded-JAR and Maven-plugin distribution direction.

#### Necessity

The option-neutral evidence gate distinguished named-entry observations from opened-object and stable-byte guarantees. Public Java 21 exposes named-path `BasicFileAttributes`, relative operations through `SecureDirectoryStream`, and byte access through `SeekableByteChannel` or `FileChannel`, but it does not expose a portable descriptor-bound regular-file type and identity from an already opened channel. `NOFOLLOW_LINKS` rejects a link when it is the entry actually opened; it does not make separate observations and opening one atomic identity operation. A terminal entry deliberately replaced with a blocking or alternate object in that interval can therefore fall outside what the public Java surface can prove. The same public observations also cannot prove that a coordinating writer never supplied transient in-place bytes from the same regular-file object and then restored the original bytes plus every required observable identity, size, and change value before revalidation.

A bounded native layer could close that gap for explicitly supported capabilities, while no concrete trusted non-native provider was identified. The remaining product choice was whether first GA must resist a deliberately coordinating same-user/local writer. The evidence ranges and sensitivity analysis did not produce a robust automatic winner. The Issue #60 owner therefore made the explicit human selection recorded above, preserving fail-closed behavior for all supported and observable incomplete input.

#### Schedule impact

The evidence gate estimated the selected Java-only threat-boundary path at approximately **4–7 one-maintainer weeks** across later bounded implementation objectives. It estimated a supportable native path at approximately **8–13 one-maintainer weeks**, before human-review delay, because native acquisition would also require platform validation, CI, packaging, signing/provenance, vulnerability response, and release support. These ranges are planning assumptions, not measured delivery evidence or authority.

Issue #59 is closed with a not-planned disposition because Issue #64 supersedes it under the selected threat boundary and still-conditional D014 investigation. The independently bounded Issue #64 implementation leaves the preserved Issue #59 stash untouched. D018 itself remains authority rather than adapter, distribution, release, publication, or readiness evidence.

#### Support and maintenance impact

The selected revision keeps one Java-only artifact path and avoids an additional native source, build, ABI, architecture, signing, provenance, vulnerability-response, and platform-support surface. It requires clear self-serve guidance that a first-GA scan assumes a quiescent repository not under deliberately coordinated mutation by another same-user process. Ordinary stable or observable editor saves, generator rewrites, replacements, missing entries, size changes, and capability failures remain deterministic errors rather than accepted risk.

Native bounded acquisition remains technically viable and provides stronger hostile-local-writer protection, but its schedule, supported-platform, native CI, packaging, signing, security-maintenance, vulnerability-response, and solo-maintainer support burden is disproportionate to FixtureGuard's bounded local accidental-data-checking scope. The trusted-capability option is rejected for failure to identify a trustworthy production provider rather than for support cost alone.

#### Compatibility or migration impact

FixtureGuard has no released configuration loader, waiver loader, CLI, Maven execution path, or native artifact, so this decision performs no user or artifact migration. `fixtureguard.config.v1` and `fixtureguard.waivers.v1` retain their accepted documents, exact keys and members, linkage, path, detector, size, parsing, control-isolation, and diagnostic semantics for every supported execution. D018 is a dedicated, explicit revision of the environmental threat boundary, not a silent reinterpretation of accepted v1 documents.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims neither safety nor vulnerability, changes no current D014 implementation or status, and keeps any fixture-handle migration conditional on later deterministic evidence against the exact selector. D018 does not require every selected fixture to use native acquisition or a retained control-style handle.

#### Required test changes

The later bounded core implementation tests secure relative no-follow acquisition, trustworthy non-null identity, unavailable and indeterminate provider capability, missing and unreadable controls, stable symlink and nonregular types, growth, shrinkage, early EOF, an extra byte, removal, persistent replacement, type/identity/size/change mismatch, direct control nomination, stable control hard-link aliases, deterministic transitive control exclusion, zero selected supported files, strict UTF-8/no-BOM parsing, exact 1 MiB boundaries, no-partial-result behavior, and fixed privacy-safe diagnostics. CLI and implemented D021 Maven integration delegate that same boundary.

The bounded core tests also represent ordinary observable namespace churn and every stable, observable, or identity/size/change-indeterminate in-place mutation as fail-closed conditions without attempting nondeterministic exploitation of the three excluded event families. Those deliberately coordinated, fully restored families remain documented residual-risk cases, not claims of protection. A later D014 investigation must obtain deterministic evidence against the unchanged exact selector before requiring fixture-handle migration; simplified models cannot settle that migration.

#### Required documentation changes

The D018 decision PR added the decision and reconciled its evidence gate, three-option comparison, selected threat boundary, D017 retained and superseded clauses, Java-only and D011 posture, D014 inconclusive result, Issue #59 closure and Issue #64 replacement, implementation deferrals, privacy, and wrong-green language across the authorized authority set and coupled guard. The later bounded implementation reconciles adoption and the exact implemented subset across the same affected status surfaces.

Under RR-0001, every affected authority surface and guard must preserve the
localized boundaries: D017/D018 control acquisition, control isolation, parser
integration, and immutable resolved selection remain core-owned;
configuration-resolved detector execution, explicit-date waiver evaluation,
and semantic-report creation consume that resolved result; JSON and text remain
separate projections of the exact report; and adapters do not take ownership of
those semantics. Project-wide implementation coverage belongs in the
current-status summary rather than a shared authority literal. Under RR-0002,
all three excluded event families and every retained fail-closed counterpart
remain consistent across authority, tests, and the guard. Under RR-0003, the
report composition consumes the exact final `ResolvedFixtureSelection` once
without resolver bypass, nomination reconstruction, alternate selection,
control reacquisition, or an identity/state-losing phase.

### Option-neutral technical evidence gate

The evidence gate used Java 21 API documentation, public operating-system documentation, read-only exact-repository inspection, and unprivileged disposable synthetic probes. Probe records identified their source or exact repository SHA, sanitized command shape or minimal procedure, environment capabilities, safe result, cleanup, and limitations. Unavailable platforms, filesystems, providers, container restrictions, and procfs configurations were recorded as unvalidated rather than passed or rejected.

The relevant public-Java distinction follows from [`BasicFileAttributes`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/attribute/BasicFileAttributes.html), [`SecureDirectoryStream`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/SecureDirectoryStream.html), [`SeekableByteChannel`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/channels/SeekableByteChannel.html), and [`FileChannel`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/channels/FileChannel.html): named paths expose attributes, while an opened channel exposes bytes, position, and size but no portable descriptor-bound `fileKey` or regular-file proof. Native feasibility evidence used capability rather than version strings and treated [`openat2`](https://man7.org/linux/man-pages/man2/openat2.2.html), [`statx`](https://man7.org/linux/man-pages/man2/statx.2.html), and proc file descriptors as distinct optional primitives rather than a preselected syscall sequence.

Each option had to provide one configuration-and-waiver acquisition contract, identical core-owned CLI/Maven semantics, fail-closed behavior inside its declared support boundary, privacy-safe diagnostics and no partial result, a precise platform/provider/threat boundary, deterministic later testing, bounded first-GA delivery and maintenance, and no unresolved menu of incompatible implementations.

| Option | Hard-gate result | Evidence-gate conclusion |
| --- | --- | --- |
| Minimal native bounded acquisition | **Pass.** | Descriptor-bound type/identity and bounded regular-file acquisition were technically coherent in the validated capability profile. Broader architectures, filesystems, container restrictions, distribution, JNI integration, and release support remained unvalidated rather than implicitly supported. |
| Trusted provider or stable-handle capability | **Fail.** | No concrete trustworthy non-native production provider exposed the missing opened-object type/identity guarantee. Public Java interfaces observe names or carry bytes; an interface alone relocates the unavailable primitive. Adapter- or user-supplied providers would create an unspecified trust/plugin surface and could reinterpret core semantics. This option is excluded from winner calculations. |
| Precisely bounded threat model | **Pass.** | Secure no-follow Java acquisition with trustworthy identity observations can fail closed for every stable, observable, or capability-indeterminate condition while explicitly excluding only three fully restored, deliberately coordinated same-user event families between observations. |

### Range matrix and sensitivity analysis

Repository authority establishes priorities but assigns no numbers. The weights below are human-selected analytical assumptions, not FixtureGuard authority or statistical confidence intervals. Scores are favorable `0`–`5` ranges: the lower bound is a defensible pessimistic outcome, the upper bound a defensible optimistic outcome, and no midpoint is treated as truth.

| Criterion | Base weight | Sensitivity range | Product rationale |
| --- | ---: | ---: | --- |
| Wrong-green and incomplete-input protection | 20 | 15–30 | D003, D009, and D017 make observable incomplete input failure rather than clean output. |
| Privacy and control isolation | 15 | 10–25 | D008 and D017 prohibit controls and raw private data from findings and outputs inside the supported boundary. |
| Residual-risk realism and threat clarity | 15 | 10–20 | A possible attack is not automatically a first-GA product threat; every exclusion must still be precise and reviewable. |
| First-GA schedule and sequencing | 15 | 10–25 | First GA is bounded, Issue #59 is closed and superseded by Issue #64, and implementation capacity is limited. |
| CI, packaging, signing, and distribution | 10 | 5–15 | D010 and D011 favor Java-only delivery without native artifacts. |
| Long-term security and maintenance | 10 | 5–15 | Native or external provider supply chains add recurring obligations. |
| Self-serve clarity and support burden | 10 | 5–15 | The first-GA contract targets low ambiguity and a small support surface. |
| Testability and validated coverage | 5 | 5–10 | Coverage must be claimed only where evidence exists and incomplete conditions must be exercised deterministically. |

The following score ranges are supporting analysis, not an automatic decision rule.

| Criterion | Native bounded acquisition | Precisely bounded threat-model revision |
| --- | ---: | ---: |
| Wrong-green and incomplete-input protection | 4–5 | 2–4 |
| Privacy and control/fixture isolation | 4–5 | 2–4 |
| Residual-risk realism and trust-boundary clarity | 3–5 | 2–4 |
| First-GA schedule and sequencing | 1–2 | 4–5 |
| CI, packaging, signing, and distribution | 1–2 | 5–5 |
| Long-term security and maintenance | 1–2 | 4–5 |
| Self-serve clarity and support burden | 1–3 | 3–4 |
| Testability and validated coverage | 2–4 | 3–5 |
| Base-weight total envelope | 48–74 | 59–88 |

**Sensitivity analysis.** The total envelopes combine independent pessimistic and optimistic bounds and are not probabilities or point predictions. Their overlap prevents a mechanical winner. Safety-heavy or threat-likelihood-pessimistic assumptions can make native acquisition lead because it protects against a coordinating local writer. Bounded-GA, distribution, support, maintenance, and threat-likelihood-optimistic assumptions make the threat-model revision lead. Coverage-pessimistic assumptions lower and change both envelopes: native support remains limited to validated capabilities, while the Java option fails closed when a provider capability is absent or indeterminate. Coverage-optimistic assumptions reduce uncertainty but do not remove the product tradeoff.

For reproducibility, the criterion order in the scenario inputs is `wrong-green / privacy / residual risk / schedule / distribution / maintenance / support / testability`. Every weight vector sums to `100` and stays within the documented sensitivity range. Unless an override is listed, the base score range applies. These are human-selected analytical inputs:

| Sensitivity scenario | Exact weight vector | Exact score-range override |
| --- | --- | --- |
| Base assumptions | `20/15/15/15/10/10/10/5` | None. |
| Authority/safety emphasis | `30/25/15/10/5/5/5/5` | None. |
| Bounded-GA emphasis | `15/10/10/25/15/10/10/5` | None. |
| Maintenance emphasis | `15/10/10/15/15/15/15/5` | None. |
| Threat-likelihood optimistic | Base weights. | Threat-model wrong-green `3–4`, privacy `3–4`, and residual risk `3–5`. |
| Threat-likelihood pessimistic | Base weights. | Threat-model wrong-green `1–3`, privacy `1–3`, and residual risk `1–3`. |
| Coverage pessimistic | Base weights. | Native residual risk `2–4`, schedule `0–1`, distribution `0–1`, maintenance `0–1`, support `0–1`, testability `0–1`; threat-model schedule `3–4`, distribution `3–4`, maintenance `3–4`, support `2–3`, testability `1–3`. |
| Coverage optimistic | Base weights. | Native schedule `2–3`, distribution `2–3`, maintenance `2–3`, support `2–3`, testability `4–5`; threat-model residual risk `3–4`, support `4–5`, testability `4–5`. |

Each total is `Σ(weight × score) / 5`. Because every input is integral, the resulting `0`–`100` envelopes below require no rounding. They remain human-selected decision support, not measurements or confidence intervals:

| Sensitivity scenario | Native bounded acquisition | Precisely bounded threat-model revision | Decisive assumption |
| --- | ---: | ---: | --- |
| Base assumptions | 48–74 | 59–88 | All eight criteria use the base weights and documented score bounds. |
| Authority/safety emphasis | 60–85 | 51–85 | Wrong-green and privacy receive their upper-range weights; native has the higher pessimistic bound, but the envelopes still overlap. |
| Bounded-GA emphasis | 40–65 | 66–91 | Schedule and distribution receive their upper-range weights. |
| Maintenance emphasis | 40–66 | 65–90 | Security maintenance, distribution, and support receive their upper-range weights; the boundary still overlaps. |
| Threat-likelihood optimistic | 48–74 | 69–91 | The three excluded fully restored event families are assumed rare in the local accidental-data-checking use case, raising the threat-model option's risk-criterion lower bounds. |
| Threat-likelihood pessimistic | 48–74 | 49–78 | A deliberately coordinating same-user process is treated as a material first-GA risk, lowering the threat-model option's risk-criterion bounds and leaving no robust ordering. |
| Coverage pessimistic | 34–57 | 46–77 | Unvalidated native platforms and Java-provider capabilities lower both options' coverage, support, and testability bounds. |
| Coverage optimistic | 59–82 | 65–90 | Capability-based native support and required Java provider observations are assumed broadly available, while Java-only delivery retains lower operational burden. |

The result changes under reasonable weights and attack-likelihood assumptions, so it is not robust under the evidence-gate rule. The evidence therefore did not mechanically select the highest total. The evidence-only comparison did not produce a robust winner. The decisive qualitative authority review covers bounded first-GA scope, low support burden, privacy, wrong-green prevention, Java-only distribution, and long-term maintenance. The Issue #60 owner selection resolves that product tradeoff by explicitly selecting the bounded threat-model revision and accepting its stated residual risk for first GA.

### Option 1 — Native bounded acquisition

Native bounded acquisition is technically viable but rejected for first GA because its schedule, platform, CI, packaging, signing, vulnerability-response, and support burden are disproportionate to FixtureGuard's bounded local accidental-data-checking scope. It is not rejected merely because D011 already excludes it. A future dedicated decision could reconsider it if hostile same-user writers become an in-scope threat. Its stronger protection would require changing D011 plus defining supported platforms, native artifacts, CI, packaging, signing/provenance, vulnerability response, release validation, and ongoing support. D018 therefore adopts no kernel, libc, architecture, filesystem, procfs, extraction, filename, ABI, digest, library-layout, or syscall-sequence contract.

### Option 2 — Trusted capability or stable handle

The trusted-capability option fails the technical hard gates because no concrete trustworthy non-native provider or trust root supplies opened-object regular-file type and identity while preserving one core-owned semantic model. A core interface implemented with the same public Java observations does not close the gap; a first-party provider using native internals collapses into the native option; and adapter, user, or third-party plugin providers would create unsupported discovery, trust, spoofing, versioning, and parity questions. It is excluded from winner calculations. D018 creates no public or internal provider API or plugin system.

### Option 3 — Precisely bounded threat-model revision

**Selected architecture:** Precisely bounded threat-model revision for first GA.

The supported first-GA environment trusts the Java runtime and filesystem provider to report the capabilities and observations used by core. It assumes the repository owner is not deliberately coordinating another same-user process to mutate repository entries in the narrow intervals between required observations. It does not trust ordinary repository content, filenames, control documents, stable links, persistent namespace state, or uncoordinated filesystem churn; those remain fully validated.

Core control acquisition uses `SecureDirectoryStream`, `NOFOLLOW_LINKS`, and a non-null stable `fileKey` as capability evidence. There is no ordinary-path, weaker provider, adapter, or plugin fallback. It must:

1. use secure relative operations and no-follow semantics for applicable path components and terminal entries;
2. require readable regular-file type plus trustworthy non-null identity, encoded size, and change observations;
3. retain D017's exact 1 MiB bounded read, premature-EOF handling, extra-byte growth probe, strict UTF-8/no-BOM parsing, and complete validation;
4. reobserve the named control before and after reading and around fixture selection;
5. use the established control path and identity for direct-nomination rejection and transitive exclusion;
6. fail when secure traversal/opening, identity, non-aliasing, or another required capability or comparison is absent, inconsistent, or indeterminate; and
7. publish a resolved configuration, waiver list, selected fixture set, findings, report, or bytes only after every supported observation and validation succeeds.

FixtureGuard makes no integrity guarantee only for these three deliberately coordinated event families:

- after one required observation, a same-user/local writer transiently substitutes a different regular object at the terminal entry, including a hard-link alias to either control, causes that transient object to affect acquisition, and restores the original terminal entry and all Java-observable state before the next observation; or
- the writer performs the same fully restored substitution with a FIFO, socket, device, directory, symlink, or other nonregular terminal object and coordinates it so acquisition is affected while every required Java observation still sees the restored original entry; or
- the writer mutates the same regular-file object in place, causes transient bytes to affect acquisition or candidate/control alias classification, then restores the original bytes and every required Java-observable identity, size, and change value before the next observation.

This exception does not apply when a substitution or in-place mutation is stable, persists until an observation, changes a reported identity, type, size, or change value, causes early EOF or an additional byte, makes capability, identity, size, change state, or comparison indeterminate, or is otherwise observable. Every stable, observable, or indeterminate in-place mutation remains raced/incomplete input and fails closed. The exception does not authorize a less capable fallback, following repository symlinks, scanning a known control, partial success, warning-and-continue behavior, or treating ordinary accidental churn as clean.

Stable or observable missing, unreadable, symlinked, nonregular, removed, replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte, type-mismatched, identity-mismatched, identity-indeterminate, capability-indeterminate, aliased-control, or zero-selected input still fails completely, maps to exit `2`, and yields no partial result. Direct nomination of a stable control path or object, including a hard-link alias, remains invalid. Directory traversal still excludes stable transitive control identities before selected-set finalization. Inability to establish or preserve the identity, size, change-state, or alias comparison is incomplete input. Every such failure yields no partial configuration, waiver list, selected fixture set, detector evaluation, finding, fingerprint, report, or bytes.

Diagnostics remain category-only plus an already validated repository-relative path where safe. They never expose raw arguments, absolute roots, observed sizes, identity or time metadata, control bytes or scalar values, parser payloads, reasons, expiry source, unnecessary fingerprints, fixture content, raw or normalized matches, snippets, credentials, private identifiers, or sensitive causes.

### D014 evidence and conditional selector migration

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims neither safety nor vulnerability, changes no current D014 implementation or status, and keeps any fixture-handle migration conditional on later deterministic evidence against the exact selector.

The unchanged selector was inspected and compiled in a disposable exact-commit copy, but no deterministic selector-level reproduction completed. Separate feasibility evidence cannot prove either that its existing secure or fallback routes are vulnerable or that they resist any excluded event family. The bounded implementation therefore adds only control reservations to the existing selector and does not migrate D014 loading to retained handles. If later safe reproduction against the exact selector establishes that the bytes used for D014 loading can differ from the object or stable byte state used for alias classification while named observations pass, a separate objective must decide and test same-object retained-handle loading. Without that evidence, D014's current 8 MiB, strict UTF-8, ordering, failure, and implementation-status authority remains unchanged.

### D017 clauses retained and superseded

D018 retains D017's configuration and waiver identities, YAML grammar, exact keys and members, detector defaults and complete-replacement activation, root derivation, lexical path rules, one explicit linkage, lowercase `.yml` requirement, no discovery or ambient overrides, independent 1 MiB encoded limits, strict UTF-8/no-BOM parsing, complete validation, privacy-safe diagnostics, direct stable-control nomination failure, deterministic stable transitive-control exclusion, zero-after-exclusion failure, control/fixture separation inside the supported environment, CLI/Maven parity, and no-partial-result posture.

Merged D018 expressly supersedes only D017 wording that promises detection or prevention of every opened-object or stable-byte continuity failure, every replacement or in-place byte state restored between observations, or control/fixture isolation against the three excluded deliberately coordinating same-user/local-writer event families. D017's references to every race and to controls never entering fixtures apply without qualification to stable, observable, identity/size/change-indeterminate, and capability-indeterminate conditions and otherwise within D018's supported threat model. This is an explicit dedicated authority change; it does not alter the accepted v1 document set or silently reinterpret a successful supported input.

D009's wrong-green rule likewise remains absolute for every incomplete condition inside the supported threat model. The excluded writer behavior is outside the first-GA integrity promise, not a warning, an alternate clean-result path, or permission to downgrade an observable failure.

### Issue #59 closure, Issue #64 replacement, and deferrals

Issue #59 is closed as superseded and not planned. Issue #64 replaces it under merged D018 authority. The preserved Issue #59 stash remains untouched and is neither inspected nor reused.

Under RR-0001, affected authority and navigation surfaces must preserve the
same core-owned D017/D018 acquisition, control-isolation, parser,
resolved-selection, detector/waiver/report-composition, and separate
JSON/text-projection boundaries. Project-wide mutable implementation and
deferred state is obtained from the current-status summary rather than
duplicated across those surfaces. D022 and D023 separately govern SARIF mapping
and CLI format selection.

Merged D018 changes no D001 Java 21 baseline, D002 ownership or dependency
direction, D003 local/offline scope, D008 privacy allowlist, D010 Java
distribution targets, D011 native-binary exclusion, D013 finding identity,
D014 fixture-size authority, D015 waiver semantics, D016 report grammar or
bytes, D017 document grammar and parser semantics, public commands, exit
meanings, detector inventory/defaults, output-destination boundary, or the
later D019 text/default-console and D022 SARIF authority. At D018's adoption
SARIF remained deferred; D022 later resolved that mapping independently.

## D019 — First-GA canonical text and default console presentation

D019 is the adopted authority for the exact first-GA `fixtureguard.text.v1`
canonical text grammar and the default complete-result CLI console projection.
The authority-only decision became authoritative through human review and
manual merge.

Merged D019 selects canonical text v1 and the default complete-result console
projection. It selects the fixed-header, one-finding-per-line contract below. The
decision PR itself added no runtime code or test, renderer, adapter, clock,
output write, completion or exit implementation, package, release,
publication, migration, or readiness evidence. D020 later narrowly revises its
transport-failure clause, while D021 through D023 separately settle Maven
projection, SARIF mapping, and CLI format selection. None changes D019's
canonical grammar or intended bytes.

### Decision change evidence

#### Previous decision

D002 assigns canonical reports and JSON, text, and SARIF renderers to core and
assigns destinations, console behavior, and exit mapping to the CLI. D006
requires those renderers to derive from one safe report model. D007 locks
`fixtureguard check --config fixtureguard.yml`, `fixtureguard version`, and
exits `0`, `1`, and `2`. D008 and D009 lock raw-value prohibition and
no-partial/wrong-green behavior. D013 through D016 lock safe finding identity,
canonical order and multiplicity, waiver visibility, the safe
`CanonicalReportV1` model, and canonical JSON bytes. D017 and D018 lock control
representation and the bounded Java-only filesystem/threat boundary.

Before D019, exact text layout, text identity, escaping and newline rules, and
the default complete-result console projection remained deferred. At the time
of the decision, no text renderer, default CLI projection, completion or exit
mapping, external output write, or runnable CLI existed.

#### Proposed change

The change adopted by manual merge selects visible identity
`fixtureguard.text.v1`, a fixed
`fixtureguard.text.v1 outcome=<clean|failing>` header, and one labeled finding
line containing the exact D016 field inventory and order. It locks exact
whitespace, quotation, escaping, Unicode, integer, ordering, multiplicity,
UTF-8, LF, final-newline, privacy, and compatibility rules. The text-only
escaping includes exact lowercase escapes for U+061C, U+200E, U+200F, U+202A
through U+202E, and U+2066 through U+2069. It also selects standard output as
the default channel for complete exit-`0` and exit-`1` results, with bytes
exactly identical to the canonical text renderer, and forbids successful or
partial report text for exit `2`. The branch proposal became authority only
through its completed human review and manual merge.

#### Necessity

A core text renderer and CLI complete-result projection could not be implemented
or tested deterministically while format identity, empty output, field
boundaries, waiver-state visibility, escaping, line endings, channel, and byte
parity are unresolved. Implementing either layer first would silently create a
public compatibility contract and could create renderer divergence, private
value leakage, or a partial output that conflicts with D009.
In particular, directly encoded U+061C, U+200E, U+200F, U+202A through U+202E,
or U+2066 through U+2069 in an allowlisted path could act on the visual ordering
of a human-facing terminal or CI line. Their unconditional text escapes prevent
those exact scalars from acting as bidirectional formatting controls without
adding an environment-dependent display branch.

#### Schedule impact

This added one bounded authority-review boundary before separate text-renderer
and CLI-adapter implementation objectives. The additional review delayed those
slices by one decision cycle but reduced later renderer, adapter,
documentation, golden-test, compatibility, and support rework. The repair
added one finite twelve-scalar dimension to the renderer golden-test matrix
without changing that schedule boundary.

#### Support and maintenance impact

The selected fixed header makes empty output and format identity visible, while
one labeled line per finding remains compact enough for terminals, CI logs,
copy/paste, and diffs. One exact string grammar avoids platform and serializer
variants. Excluding counts, footers, optional summaries, width behavior, and
color minimizes public invariants and solo-maintainer support cases. The
visible text identity creates an intentional compatibility obligation, but it
is smaller than the multi-line family and clearer than an implicit unversioned
compact format. Enumerating twelve scalars rather than relying on a Unicode
property keeps behavior independent of Unicode-database changes and bounds
review and support questions. It does not claim to control the display behavior
of ordinary right-to-left text or other unlisted scalars.

#### Compatibility or migration impact

No released FixtureGuard text renderer, default console contract, artifact, or
known consumer required migration at adoption. The pre-merge repair changed the
then-proposed bytes for the exact twelve listed scalars before D019 became
authority and therefore required neither a new identity nor migration. D019
authorized no migration, dual-format output, compatibility shim, or runtime
work. An incompatible canonical-text or default-console change now requires a
new visible text identity and a dedicated decision PR.

#### Required test changes

The canonical-text renderer implementation adds exact golden bytes for empty,
active-only, unwaived, expired, mixed, and repeated-equal reports; exact field,
label, order, multiplicity, and outcome checks; quote,
reverse-solidus, named-C0, other-C0, DEL/C1, U+2028/U+2029, solidus,
non-ASCII-scalar, and invalid-surrogate vectors; every exact lowercase mapping
for U+061C, U+200E, U+200F, U+202A through U+202E, and U+2066 through U+2069;
negative checks proving the absence of every listed scalar's direct UTF-8
pass-through in every string-field position; representative direct-emission
checks for unlisted boundary scalars including U+061B, U+061D, U+200D, U+2010,
U+202F, U+2060, U+2065, and U+206A; exact UTF-8/no-BOM, LF-only, and
one-final-LF checks; locale, timezone, environment, TTY, width, color,
platform-separator, filesystem, clock, and service independence; cross-renderer
semantic parity; and raw/private-value leakage checks. Later CLI implementation
must add complete exit-`0`/exit-`1` stdout parity and exit-`2`
no-success/no-partial-report-text behavior. Tests construct the listed
bidirectional formatting scalars programmatically rather than place them
literally in names, diagnostics, or expected terminal text. The authority-only
decision itself added no Java test.

#### Required documentation changes

The completed authority-only decision PR updated exactly `AGENTS.md`, `README.md`, `CODEX.md`,
`docs/decisions.md`, `docs/milestones/first-ga.md`, `docs/architecture.md`,
`docs/reference/cli.md`, `docs/reference/public-contracts.md`,
`docs/reference/privacy-and-fingerprints.md`,
`docs/reference/report-schema-v1.md`, `docs/reference/scan-contract.md`, and
`scripts/docs-check.sh`, and created `docs/reference/text-report-v1.md`. It
changed no runtime, Java-test, fixture, POM, dependency, workflow,
configuration/waiver grammar, guide, release, or repository-setting path. The
subsequent renderer implementation reconciles adoption and localized
implementation evidence across those surfaces and the configuration and waiver references
without changing either control contract.

### Checked-in facts, assumptions, and decision limits

The following are checked-in facts:

- the complete safe model contains only the eight D016 finding fields and
  derives clean/failing state from waiver states;
- D013 canonical order is path, line, column, detector ID, then fingerprint,
  and repeated equal findings remain repeated;
- active, unwaived, and expired findings remain visible; active-only is clean,
  while unwaived or expired is failing;
- a report is available only after complete successful evaluation, and every
  exit-`2` condition yields no successful or partial report;
- D019 owns only the canonical text/default-console contract; D020, D021, and
  D023 separately govern diagnostic transport, Maven projection, and optional
  CLI format selection.

The presentation families below are contract alternatives, not measured
runtime, customer, corpus, usability, release, or production evidence. The
recommendation assumes first-GA users benefit from visible empty-result
identity and labeled line-oriented findings, and that deterministic
terminal/CI output is more valuable than width-adapted presentation. D019
settles no excluded output or adapter surface.

### Candidate comparison

The three required presentation families were compared against all ten
criteria:

| Criterion | Compact one-finding-per-line without a fixed header | Fixed header plus one finding per line | Multi-line finding blocks with an optional summary |
| --- | --- | --- | --- |
| Determinism | Exact nonempty lines are possible, but an empty report has no visible identity or outcome. | **Selected.** One fixed header and one exact line grammar cover empty and nonempty reports without environment branches. | Determinism requires making the nominally optional summary unconditional or defining another branch, and adds blank-line and block-boundary rules. |
| Terminal and CI readability | Dense and useful for many findings, but empty output is ambiguous and detached log excerpts lack format context. | The header identifies the format and complete outcome; labeled finding lines remain dense and grep-friendly in terminals and CI. | A single finding is spacious, but many blocks make terminals and CI logs long and soft-wrapping behavior visually noisy. |
| Copy/paste usefulness | A finding is easy to copy, although positional or implicit fields are easier to misinterpret. | Each complete labeled finding remains one independently copyable line. | A complete finding spans several lines and is harder to copy or pipe as one unit. |
| Reviewability | Small diffs, but no visible version and weak empty-result evidence. | Header, labels, fixed order, and one-line boundaries make golden diffs self-describing. | Indentation, headings, separators, and optional summaries create the largest review surface. |
| Privacy minimization | Can expose only the eight safe fields and is the smallest nonempty byte surface. | Adds only a fixed identity and one derived fixed outcome token; no count or metadata is added. | Repeated labels, block decoration, and summaries add presentation surface without adding safe semantics. |
| Active/expired visibility | State can be included per line, but an active-only complete result has no explicit clean context. | Every waiver state stays visible and the header makes active-only clean and expired failing behavior explicit. | States are visible but require more vertical space and add no semantic clarity beyond labels. |
| Unicode/path handling | Still needs the same quoting and exact bidirectional formatting control escaping, reducing its apparent simplicity. | One quoted-string grammar keeps repository-relative paths on one physical line and escapes the exact D019 twelve-scalar bidirectional formatting control inventory so those scalars cannot act directly on terminal presentation; it does not normalize or consult the filesystem. | Still needs the same exact bidirectional formatting control escaping, while continuation and indentation create more opportunities for visually ambiguous path boundaries. |
| Compatibility burden | Few bytes, but an implicit or invisible identity makes compatible evolution harder to explain. | One visible version and minimal fixed grammar create a small, explicit obligation. | Block headings, indentation, separators, summaries, and blank lines create the broadest compatibility obligation. |
| Implementation simplicity | Simplest nonempty loop, but empty/default-console behavior and version discovery remain special cases. | One header, one model-order loop, and one shared string encoder require little state. | Requires the most formatting state and the largest golden matrix. |
| Solo-maintainer support cost | Users can reasonably ask whether no bytes means clean, failure, or missing invocation. | Visible identity/outcome and labeled lines minimize interpretation and platform support questions. | Verbosity, optionality, and formatting questions produce the highest documentation and support burden. |

The fixed-header line-oriented family is selected. The compact family is
rejected because invisible empty output and absent format identity create
avoidable CLI and compatibility ambiguity. The block family is rejected
because it adds no required semantics and has the largest byte, documentation,
test, compatibility, and support surface.

### Selected canonical text contract

The normative grammar and exact complete examples are
`docs/reference/text-report-v1.md`.

The first line is exactly:

```text
fixtureguard.text.v1 outcome=<clean|failing>
```

`clean` is derived when the complete report is empty or contains only active
findings. `failing` is derived when any finding is unwaived or expired. This
derived text token is not a new semantic-model or JSON member.

Each finding then occupies exactly one line:

```text
finding detectorId="<string>" severity="<string>" path="<string>" line=<integer> column=<integer> fingerprint="<string>" waiverState="<string>" message="<string>"
```

All eight D016 finding fields are present in that exact order. All string
values are double-quoted. Integers use shortest unsigned ASCII decimal.
Waiver-state strings are exactly `unwaived`, `active`, and `expired`. There is
exactly one ASCII space between tokens and no indentation, tab, leading or
trailing whitespace, blank line, schema duplication, count, index, footer,
tool metadata, or other summary.

The renderer preserves the model's D013 order and multiplicity exactly. It
does not independently sort, filter, or deduplicate, and equal adjacent
findings remain equal adjacent lines.

### Encoding, escaping, and path presentation

Canonical bytes are UTF-8 without BOM. The header and each finding end in the
single LF byte `0x0A`; empty output is the header plus its LF, and every output
ends in exactly one LF with no trailing blank line or byte.

Within each double-quoted string, quotation mark and reverse solidus are
escaped as `\"` and `\\`. U+0008, U+0009, U+000A, U+000C, and U+000D use
`\b`, `\t`, `\n`, `\f`, and `\r`. Every other U+0000 through U+001F and every
U+007F through U+009F scalar uses lowercase `\u00xx`. U+2028 and U+2029 use
lowercase `\u2028` and `\u2029`. U+061C uses lowercase `\u061c`; U+200E and
U+200F use lowercase `\u200e` and `\u200f`; U+202A through U+202E use
lowercase `\u202a`, `\u202b`, `\u202c`, `\u202d`, and `\u202e`; and U+2066
through U+2069 use lowercase `\u2066`, `\u2067`, `\u2068`, and `\u2069`.
That additional twelve-scalar inventory is exact and does not expand by
Unicode property or category. Solidus `/` is never escaped. Every other Unicode
scalar is emitted directly in shortest well-formed UTF-8 without Unicode
normalization.

An unpaired UTF-16 surrogate is invalid and fails rendering before any bytes
are available; replacement, skipping, or partial text is forbidden. The
repository-relative path value is unchanged from the model, while its canonical
text bytes follow the string escaping grammar above. Escaping changes neither
D013 model order nor fingerprint input nor D016 canonical JSON grammar or bytes.
Rendering does not consult the filesystem, reinterpret platform separators, or
re-normalize the path; a literal reverse solidus in a component is escaped,
while normalized `/` separators remain unescaped.

Bytes depend only on the complete safe model. Rendering reads no locale,
timezone, environment, system property, terminal/TTY/width/color state,
platform separator or line ending, filesystem, clock, randomness, network, or
external service.

### Default complete-result console projection

For a complete check mapped to exit `0` or exit `1`, the class-name CLI
result projection writes the canonical `fixtureguard.text.v1` byte array to
standard output exactly once and byte-for-byte unchanged. It adds no prefix,
suffix, banner, color, progress, logging, or platform-newline conversion. No
report text is written to standard error.

An exit-`2` condition emits no successful or partial canonical text on either
standard output or standard error. Failure diagnostics are not report text.
D019 left their exact wording, serialization, and channel deferred; D020 later
resolved them under the fixed safe-category privacy boundary. A truncated
transport is not canonical text and cannot be treated as success.

This projection settles no output-destination grammar, file-write behavior,
format-selection or additional argument, Maven behavior, or external
destination contract.

### Privacy and compatibility

Canonical text contains only the fixed text identity, the derived fixed
clean/failing token, and the eight safe finding fields. It never contains or
derives reconstructable data from raw or normalized matches, snippets,
fixture/control content, candidate or normalized lengths, parsed detector
data, neighboring content, absolute paths, waiver reasons, expiry metadata or
source, reference time, credentials, secrets, private identifiers, sensitive
causes, filesystem identity, or timestamps. Rendering neither recomputes nor
changes fingerprints and does not become a second detector.

The accepted values and exact bytes under `fixtureguard.text.v1` are public
compatibility obligations, as are the default complete-result stdout
byte-parity rule, no-report-text stderr rule, and exit-`2`
no-success/no-partial-text rule. An incompatible semantic, byte, channel, or
parity change requires a new visible text identity and dedicated decision PR.
A clarification that changes none of those obligations may retain v1. Silent
reinterpretation is forbidden.

### Unchanged boundaries and adoption scope

D019 changes no D001–D018 product, architecture, detector, coordinate,
severity, message, fingerprint, size, waiver, report, configuration, control,
filesystem, threat-model, Java-only distribution, or product-scope decision.
It preserves D013 order and multiplicity, D015 visibility and failure
semantics, D016 model and canonical JSON identity/bytes, D007 commands and exit
meanings, D008 privacy, and D009 wrong-green behavior.

All three D018 excluded event families remain exactly outside first-GA support:
the fully restored terminal substitution with another regular object,
including a hard-link alias; the fully restored terminal substitution with a
FIFO, socket, device, directory, symbolic link, or other nonregular object;
and the deliberately coordinated in-place mutation of the same regular-file
object whose transient bytes affect acquisition or classification before the
original bytes and every required Java-observable identity, size, and change
value are fully restored. Every stable, observable, or indeterminate retained
counterpart still fails completely with exit `2` and no partial result.
The exact checked-in D014 selector-level ABA result remains inconclusive.
Issue #59 remains closed as superseded and not planned, Issue #64 remains its
replacement, and the preserved Issue #59 stash remains untouched and is
neither inspected nor reused.

Output-destination grammar, external writes, SARIF orchestration facades, other
future argument grammar, Maven format behavior, installed-command delivery,
release, publication, migration, and readiness are outside D019. No nominated
canonical-text composition facade is implemented.

Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as
the bounded stateless canonical text projection of an already complete safe
report. It does not construct or reconstruct reports, sort, filter,
deduplicate, read ambient state, write output, or own adapter behavior.
Configuration-resolved text composition is implemented by the field-free
facade above. These are localized implementation-boundary facts for the direct
D019 projection, not a cross-project status ledger. CLI and Maven transport and
format behavior are governed separately by D020, D021, and D023.
D019 itself supplied no implementation, migration, release, publication, or
readiness evidence; those status claims arise only from subsequent bounded
implementation evidence.

## D020 — First-GA CLI diagnostics and version output

**Adoption status:** D020 is adopted merged authority through PR #79 and merge
commit `6125677524cce3942a8ce196d546500d3f6e9d76`. This decision-only authority
adds no CLI, parser, clock, completion, exit, stdout/stderr, destination,
renderer, package, release, publication, migration, validation, or readiness
implementation.

D020 selects the exact first-GA
`fixtureguard version` success bytes and the exact universal exit-`2`
diagnostic contract below. Version output and diagnostics are separate CLI
identities and are not `fixtureguard.report.v1` or `fixtureguard.text.v1`
reports. D019's canonical text grammar and intended success bytes remain
unchanged. D020 narrowly supersedes only D019's exit-`2`
no-partial-transport clause for a failed stdout write or flush after complete
success bytes have been rendered; that revision is effective.

### Decision change evidence

#### Previous decision

D007 locks exactly `fixtureguard check --config fixtureguard.yml`,
`fixtureguard version`, and exits `0`, `1`, and `2`. D008 prohibits raw and
private values on public surfaces, and D009 requires incomplete work to fail
without a wrong-green result. D013 through D018 lock the safe finding,
configuration, waiver, report, filesystem, and threat boundaries. D019 locks
complete exit-`0` and exit-`1` canonical-text stdout byte parity and forbids
successful or partial report text for exit `2`. It also states that a
truncated transport is not canonical text and cannot be treated as success,
but does not select exact failure behavior for a stdout write or flush that
occurs after the complete success bytes have been rendered.

Before D020, authority permitted only fixed safe diagnostic categories and an
already-safe relative path, but it leaves diagnostic presence, serialization,
channel, public category inventory and mapping, malformed-usage behavior,
precedence, and `fixtureguard version` bytes deferred. No executable CLI,
production clock, completion/exit mapper, diagnostic renderer, version
command, stdout/stderr writer, or packaged CLI exists.

#### Proposed change

The change proposed and adopted through PR #79 selects a fixed/versioned
labeled version line on stdout
for successful `fixtureguard version` and a fixed/versioned labeled diagnostic
line on stderr for every exit-`2` outcome. It locks exact identities, channels,
UTF-8 bytes, whitespace, line endings, version-token syntax and semantic
source, the closed nine-token public diagnostic inventory, exhaustive mappings
from all current safe core failure values, deterministic precedence, one
D017-root-relative optional-path coordinate and escaping grammar, exactly-once
diagnostic transport, privacy, and compatibility. It also requires complete
successful version/check bytes to be rendered before one stdout write/flush
attempt. A failed write or flush becomes exit `2`/`tool-failure`, permits the
observed stdout to contain any prefix from zero bytes through the full intended
array inclusive, forbids retry or rollback, and then requires one
`tool-failure` diagnostic attempt on stderr. D019's canonical grammar and
intended bytes do not change; D020 narrowly revises only D019's
transport-failure/no-partial clause.

#### Necessity

The CLI entry point, version command, completion/exit mapping, diagnostics, and
packaged-adapter tests cannot be implemented deterministically while the two
remaining non-report CLI byte surfaces are undefined. Selecting parser,
exception, build, or console-library defaults during implementation would
silently create public compatibility behavior and could expose raw arguments
or causes, omit an error, conflict with D019, or create a wrong-green result.
That prior authority also could not deterministically specify whether a failed
stdout write/flush is retried, rolled back, treated as success after a full
write, or followed by a diagnostic. The narrow D019 transport revision closes
that unavoidable non-transactional stream boundary without changing canonical
bytes.

#### Schedule impact

Add one bounded authority review before separate CLI implementation and
packaging objectives. This delays runtime work by one decision cycle but
reduces later rework across command parsing, version sourcing, diagnostic
mapping, completion/exits, console tests, packaging tests, documentation, and
support. The narrow D019 transport revision adds bounded write-failure and
flush-failure vectors to that same later adapter objective and creates no
additional implementation objective.

#### Support and maintenance impact

Two small visible identities, one-line grammars, one closed diagnostic
inventory, and an exhaustive mapping provide deterministic CI evidence and
bounded self-service troubleshooting without arbitrary prose. Exact
byte/channel and compatibility obligations add a maintained public surface,
but avoid parser-library wording, platform newlines, ambient version metadata,
stack traces, and adapter-specific variants. The selected contracts minimize
solo-maintainer support cases without claiming customer, production, corpus,
release, or usability evidence. The narrow D019 transport rule acknowledges
that stdout cannot be transactionally rolled back: one attempt, a precisely
bounded observable prefix, exit `2`, and one following fixed diagnostic avoid
retry duplication and ambiguous full-bytes success.

#### Compatibility or migration impact

No released CLI, diagnostic grammar, version output, or packaged artifact
requires migration. D020 performs no migration, dual-format behavior,
compatibility shim, release-version selection, build injection, or package
work. Under later implementation, artifact-version value changes retain
`fixtureguard.version.v1`; incompatible version grammar, source semantics,
bytes, or channels require a new visible version identity and dedicated
decision. Incompatible diagnostic grammar, category inventory or mapping,
precedence, path semantics, bytes, or channels require a new visible
diagnostic identity and dedicated decision. The single-attempt
stdout write/flush rule, zero-through-full inclusive prefix interval,
full-bytes-still-exit-`2` rule, no-retry/no-rollback behavior, and following
`tool-failure` diagnostic are public transport compatibility obligations. No
released behavior requires migration, and D019's canonical text identity and
bytes remain unchanged.

#### Required test changes

Subsequent bounded CLI primitive tests cover exact successful version bytes;
every accepted and rejected version-token form; all nine public diagnostic
categories; every one of the 23 `FixtureSelectionError` and five direct
`ControlDocumentError` mappings; every eligible, path-scoped, and omitted path
disposition; lexical safe-path validation and exact shared D019
quotation/Unicode escaping; invalid-surrogate and unsafe-path omission;
UTF-8/no-BOM, LF, final-newline and fresh-array behavior; locale, zone and
ambient-metadata independence; fixed category-only construction; and
prohibited-data leakage. Core shared-encoder tests preserve the existing D019
renderer bytes, direct-scalar boundaries, closed twelve-scalar escapes,
malformed-Unicode atomic failure, and D016 JSON. The D020 decision PR itself
added no Java test.

`RuntimeOutputTransport` tests now cover version and check success, planned
exit `2`, zero-through-full stdout and stderr failure prefixes, flush failure
after full bytes, exact write/flush counts and order, no
retry/fallback/close/inspection/mutation/retention, checked and unchecked
failures, and ambient/`System` independence. They preserve the supplied
version/check bytes unchanged, cover full intended bytes followed by exit `2`,
require one category-only `tool-failure` diagnostic attempt after a stdout
failure, and touch no stdout for a planned exit `2`.

Class-name executable integration tests cover malformed `version` and `check`
usage and precedence, descriptor-backed channel behavior when the
`System.out`/`System.err` `PrintStream` objects are replaced, final process-exit
application, strict artifact-version source integration, branch-specific
working-directory/clock acquisition, exact subprocess bytes, and wrong-green
incomplete input. Package-stage `java -jar` integration covers the packaged CLI
without reopening the bounded caller-channel transport matrix or canonical
renderer tests.

#### Required documentation changes

Update only `AGENTS.md`, `README.md`, `CODEX.md`, `docs/decisions.md`,
`docs/milestones/first-ga.md`, `docs/architecture.md`,
`docs/reference/cli.md`, `docs/reference/configuration-v1.md`,
`docs/reference/waiver-file-v1.md`, `docs/reference/public-contracts.md`,
`docs/reference/privacy-and-fingerprints.md`,
`docs/reference/report-schema-v1.md`, `docs/reference/scan-contract.md`,
`docs/reference/text-report-v1.md`, and `scripts/docs-check.sh`. Create no
reference file and change no Java, test, fixture, POM, wrapper, dependency,
workflow, guide, release, publication, migration, or repository-setting path.
The authorized documentation reconciliation must state consistently that
D019's canonical grammar/bytes remain unchanged, D020 is adopted merged
authority through PR #79 and merge commit
`6125677524cce3942a8ce196d546500d3f6e9d76`, and its effective revision narrows
only the stdout write/flush failure clause described here.

### Checked-in facts, assumptions, and decision limits

The following are checked-in facts:

- `FixtureSelectionError` has exactly the 23 values exhaustively mapped below,
  and `ControlDocumentError` has exactly the five values exhaustively mapped
  below.
- `FixtureSelectionException` exposes one fixed error and an optional safe
  relative-path value; `ControlDocumentException` exposes only one fixed
  error.
- D017 derives one root from the canonical real parent of the resolved
  configuration and uses normalized `/` paths beneath it.
- D019's exact text escaping includes the closed twelve-scalar bidirectional
  formatting control inventory, and exit-`0`/exit-`1` console bytes must remain
  identical to canonical text. D020's effective revision preserves D019's
  canonical grammar and intended bytes while adding the one explicit stdout
  write/flush-failure exception below; a truncated transport remains
  noncanonical and never successful.
- D020 governs only version output, diagnostics, and the narrow transport
  revision; D021 and D023 separately govern Maven behavior and CLI format
  selection.

The comparisons below are product-contract analysis, not runtime
measurements. The recommendation assumes users and CI benefit from visible,
grep-friendly identities and a bounded public error category more than from
the fewest possible bytes. It selects no CLI library, build injection,
artifact-version extraction mechanism, destination, additional format,
SARIF mapping, Maven output, packaging, or release version.

### Version-output candidate comparison

All three required version-output families were compared against all nine
criteria:

| Criterion | Bare version token | Product name plus version token | Fixed/versioned labeled line |
| --- | --- | --- | --- |
| Determinism | One token can be deterministic, but its role is implicit. | Fixed product text adds context but leaves the grammar identity implicit. | **Selected.** Fixed identity, label, separator, token grammar, and LF have one interpretation. |
| Privacy minimization | Smallest byte surface and no ambient metadata is needed. | Adds only a fixed public product name. | Adds only fixed public identity and label; host, build, revision, and ambient metadata remain excluded. |
| Shell and CI usefulness | Easy to capture, but logs cannot distinguish the token from unrelated output. | Human-readable and grep-friendly, but scripts must rely on positional grammar. | Self-identifying and label-addressable while remaining one physical line. |
| Self-service troubleshooting | A user sees a value but not its source or grammar identity. | The product is visible, but compatibility generation is not. | The identity and field label make copied output unambiguous without prose. |
| Wrong-green clarity | Exit and channel rules can be fixed, but missing output is easy to misread. | Product text improves visibility but has no explicit grammar generation. | A successful line is visibly complete; missing/invalid source data or a failed stdout write/flush becomes diagnostic exit `2`, and even fully observed intended bytes are not success when transport fails. |
| Compatibility burden | Few bytes, but implicit grammar makes incompatible evolution harder to signal. | Product wording becomes public without an explicit compatibility identity. | One explicit v1 identity plus one bounded write/flush-failure rule creates a clear byte and transport obligation. |
| Implementation and test complexity | Lowest rendering complexity. | One fixed prefix adds little complexity. | One fixed prefix, label, validator, pre-rendered array, single write/flush attempt, and bounded failure vectors remain deterministic. |
| Solo-maintainer support cost | Users may ask whether prefixes or build metadata are accepted. | Users may depend on incidental spacing or product capitalization. | Exact identity, label, token grammar, and exclusions minimize interpretation questions. |
| Consistency with D007–D019 | Fits D007 but lacks the visible-version posture used by D016 and D019. | Fits D007 but still lacks a visible output identity. | Matches D016/D019 visible identities and bytes, D008 minimization, D009 failure behavior, and D007 channels/exits; it explicitly and narrowly revises only D019's stdout transport-failure clause. |

The fixed/versioned labeled-line family is selected. The bare-token family is
rejected because it has no visible grammar identity or context in logs. The
product-name family is rejected because product wording and spacing become
implicit compatibility markers without an explicit generation.

### Diagnostic candidate comparison

All three required diagnostic families were compared against all nine
criteria:

| Criterion | Silent exit 2 | Fixed category-only output | Fixed/versioned labeled line with category plus optional safe path |
| --- | --- | --- | --- |
| Determinism | Deterministic but provides no serialized evidence of the failure class. | One category token can be exact, but its role and generation are implicit. | **Selected.** Identity, labels, closed tokens, path rule, separators, and LF have one interpretation. |
| Privacy minimization | Strongest minimization because it emits nothing. | Exposes only one fixed safe token. | Exposes one fixed safe token and only the already-safe D017-root-relative coordinate when its enumerated rule requires it; a failed success-output transport can expose only a prefix of the same already-safe intended version/text bytes. |
| Shell and CI usefulness | Scripts see only status `2`; merged logs cannot classify failures. | Easy to grep but can be confused with unrelated output. | Self-identifying category and optional path remain one grep-friendly physical line. |
| Self-service troubleshooting | Users cannot distinguish usage, input, policy, or tool failures. | Categories support bounded troubleshooting but cannot identify an implicated safe entry. | Closed categories plus a narrowly eligible safe path locate actionable inputs without prose. |
| Wrong-green clarity | Exit `2` is clear to a caller, but lost status in copied logs can resemble absent invocation. | A visible category confirms failure, but the unversioned token has weak context. | Every exit `2` attempts one complete diagnostic; only failed success-output transport may leave a zero-through-full prefix on stdout, and even the full intended array remains failure. |
| Compatibility burden | No byte contract, but later adding diagnostics changes observable behavior. | The unversioned token inventory becomes difficult to evolve explicitly. | One visible v1 identity makes grammar, inventory, mapping, path, channel, and following-diagnostic behavior after stdout transport failure explicit. |
| Implementation and test complexity | Lowest writer complexity but weakest behavioral evidence. | Small fixed mapper and one-line writer. | Exhaustive mapping, one optional encoder, golden bytes, and one following diagnostic after a failed stdout write/flush add bounded complexity without prose localization. |
| Solo-maintainer support cost | Highest troubleshooting burden despite the smallest implementation. | Moderate: category definitions still need separate context. | Exact labels, mapping, and safe path reduce support exchanges while avoiding unstable messages. |
| Consistency with D007–D019 | Preserves privacy but underuses D007's distinct error outcome and gives no log evidence. | Fits fixed-category privacy, but not D016/D019 visible-version posture. | Preserves D007 exit meanings, D008 privacy, D009 wrong-green behavior, D017 safe paths, and D019 canonical bytes while narrowly replacing D019's no-partial stdout transport clause. |

The fixed/versioned labeled-line family is selected. Silent exit `2` is
rejected because it prevents bounded self-service classification and loses
failure evidence in copied logs. Unversioned category-only output is rejected
because it cannot identify the grammar generation or safely locate an
actionable entry.

### Selected `fixtureguard version` contract

For a valid `fixtureguard version` whose artifact-version value is valid, the
class-name CLI exits `0`, writes exactly this one line to standard output, and
writes nothing to standard error:

```text
fixtureguard.version.v1 artifactVersion=<version-token>
```

The displayed line is followed by exactly one LF byte `0x0A`; angle brackets
above delimit the substituted token and are not output. The bytes are UTF-8
without BOM. There is exactly one ASCII space between the identity and label,
no quoting, tab, leading or trailing whitespace, CR, blank line, or byte after
the final LF.

The complete version line is rendered before output and follows the one
stdout write/flush attempt and transport-failure contract below. Exit `0` and
stderr silence apply only when both that write and its flush succeed.

`<version-token>` has this exact syntax:

- core is three dot-separated numeric identifiers
  `MAJOR.MINOR.PATCH`;
- each numeric identifier is `0` or an ASCII digit `1` through `9` followed by
  zero or more ASCII digits;
- core may be followed by one `-PRERELEASE`;
- `PRERELEASE` is one or more dot-separated, nonempty identifiers containing
  only ASCII `0` through `9`, `A` through `Z`, `a` through `z`, and `-`;
- a prerelease identifier containing only digits is `0` or starts with ASCII
  `1` through `9`; and
- there is no `v` prefix, `+` build metadata, empty identifier, whitespace,
  escape, or non-ASCII character.

The version value's semantic source is exactly the declared version of the
running `dev.fixtureguard:fixtureguard-cli` artifact. D020 prescribes no
embedding, storage, extraction, injection, resource, manifest, generated
source, or other mechanism; later implementation/package work selects that
mechanism. Later release work selects the actual release-version value.
Locale, timezone, clock, environment, system properties, working directory,
Git state or revision, build time, host, filesystem, network, package manager,
and external services never affect the line.

Missing or syntactically invalid artifact-version data produces exit `2` with
category `tool-failure`; no `unknown`, empty, partially normalized, or ambient
fallback succeeds. Extra arguments and every malformed D007 command shape
produce exit `2` with category `malformed-usage`. D017 continues to govern the
single configuration operand and no argument is added.

Changing only the valid artifact-version value retains
`fixtureguard.version.v1`. A change to identity, label, token syntax, semantic
source, encoding, whitespace, newline, success exit, channel, or stderr
silence is incompatible and requires a new visible identity plus a dedicated
decision. The pre-rendering, single stdout write/flush attempt,
zero-through-full failure prefix, full-bytes-still-failure result, and
following diagnostic rules below are also public transport obligations.
Silent reinterpretation is forbidden.

### Selected universal exit-`2` contract

The class-name CLI completely renders the intended successful
`fixtureguard.version.v1` or D019 `fixtureguard.text.v1` UTF-8 byte array before
performing output. It then performs exactly one stdout write/flush attempt.
That attempt consists of one write of the complete pre-rendered array followed,
only if the write returns successfully, by one flush. Neither operation is
repeated. A version exit `0` or check exit `0`/`1` is successful only when both
the write and flush return successfully; stderr is then empty and no diagnostic
is attempted.

If that stdout write or flush fails, the final outcome is exit `2` with public
category `tool-failure` and no path. Observed stdout may contain exactly any
prefix of the intended pre-rendered array, from zero bytes through the full
array inclusive. A prefix is the first `n` intended bytes where
`0 <= n <= array length`; bytes outside the intended array are forbidden. Even
when `n` equals the full array length, the outcome remains exit `2` and those
fully observed intended bytes are not success. The CLI performs no stdout
retry, rollback, rewrite, second stdout write, or success-output channel
switch.

After the failed stdout write/flush attempt, the CLI constructs exactly one
complete category-only `tool-failure` diagnostic line and attempts that line
exactly once on stderr under the diagnostic-transport rule below. It does not
include the stdout transport exception or add a path. Only failure of that one
diagnostic transport may make the diagnostic absent or truncated; exit `2`
remains final, with no retry or channel fallback.

Every other exit-`2` outcome—including malformed usage, missing or invalid
artifact-version data, every mapped core failure, and every other tool
failure—occurs before a success-output attempt and therefore writes nothing to
stdout. It constructs exactly one complete diagnostic line and attempts that
line exactly once on stderr. It performs no second diagnostic, retry, alternate
rendering, or channel fallback.

On successful transport, complete checks preserve D019 byte-for-byte canonical
`fixtureguard.text.v1` stdout and successful versions preserve the exact
version line above. D019's canonical grammar and intended text bytes remain
unchanged. D020 narrows only D019's exit-`2`
no-success/no-partial-report-text transport clause for the failed
stdout write/flush case above; all other exit-`2` paths still emit no
`fixtureguard.text.v1`, `fixtureguard.report.v1`, or version success bytes.
Diagnostics and version lines are not reports.

The only complete diagnostic forms are:

```text
fixtureguard.diagnostic.v1 category=<category-token>
fixtureguard.diagnostic.v1 category=<category-token> path="<encoded-path>"
```

Each form ends with exactly one LF byte `0x0A`; angle brackets delimit
substituted values and are not output. Bytes are UTF-8 without BOM. Separators
are the exact single ASCII spaces shown. There is no tab, leading or trailing
whitespace, CR, blank line, arbitrary prose, stack trace, or additional field.

The closed public category-token inventory is exactly:

```text
malformed-usage
invalid-configuration
invalid-waiver
unavailable-input
invalid-input
unsupported-input
incomplete-input
no-supported-input
tool-failure
```

Public bytes never serialize implementation enum, exception, or class names.

### D017-root-relative diagnostic path coordinate

The sole diagnostic path coordinate is the **D017-root-relative coordinate**.
Its root is the canonical real parent directory of the resolved configuration
path established by D017. Its value is the normalized path from that root to
the single entry implicated by the primary failure.

The coordinate uses `/` separators, has no leading `/`, and has no empty,
`.` or `..` segment. It must already be contained beneath the D017 root,
normalize to itself, be nonempty, and contain only Unicode scalar values. It
is never derived from a raw CLI argument, absolute path, exception text,
cause, suppressed exception, working directory, filename guess, or filesystem
re-query. Unresolved, unsafe, raw-argument-derived, pre-root, root-wide, or
malformed-Unicode paths are always omitted.

For a mapping marked **Eligible**, `path` is present exactly when the safe
error record contains a coordinate satisfying every rule above; otherwise the
category-only form is mandatory. For **Path-scoped only**, `path` is present
only for a post-root, single-entry occurrence whose safe record contains that
valid coordinate; root-wide and pre-root occurrences use the category-only
form. For **Omit**, the category-only form is mandatory.

Within `path="<encoded-path>"`, D019's exact string grammar applies. Quotation
mark and reverse solidus use `\"` and `\\`; U+0008, U+0009, U+000A, U+000C,
and U+000D use `\b`, `\t`, `\n`, `\f`, and `\r`; every other U+0000 through
U+001F and every U+007F through U+009F uses lowercase `\u00xx`; U+2028 and
U+2029 use `\u2028` and `\u2029`. U+061C, U+200E, U+200F, U+202A through
U+202E, and U+2066 through U+2069 use respectively `\u061c`, `\u200e`,
`\u200f`, `\u202a`, `\u202b`, `\u202c`, `\u202d`, `\u202e`, `\u2066`,
`\u2067`, `\u2068`, and `\u2069`. Solidus `/` remains direct. Every other
Unicode scalar uses shortest well-formed UTF-8 without normalization. An
invalid surrogate or other malformed path makes the path ineligible; the
fixed category-only diagnostic is still complete.

### Exhaustive `FixtureSelectionError` mapping

| Current safe error | Public category token | Path disposition |
| --- | --- | --- |
| `INVALID_CONTROL_LOCATION` | `invalid-configuration` | **Omit:** the D017 root is not safely established. |
| `MISSING_CONTROL_INPUT` | `unavailable-input` | **Eligible.** |
| `UNREADABLE_CONTROL_INPUT` | `unavailable-input` | **Path-scoped only:** omit for root-open or root-wide failure. |
| `NONREGULAR_CONTROL_INPUT` | `unavailable-input` | **Eligible.** |
| `UNSUPPORTED_CONTROL_SYMLINK` | `unsupported-input` | **Eligible.** |
| `ESCAPING_CONTROL_SYMLINK` | `unsupported-input` | **Eligible.** |
| `UNSUPPORTED_OVERSIZED_CONTROL_INPUT` | `unsupported-input` | **Eligible.** |
| `INVALID_CONTROL_ENCODING` | `invalid-input` | **Omit.** |
| `INVALID_CONTROL_YAML` | `invalid-input` | **Omit.** |
| `INVALID_CONFIGURATION` | `invalid-configuration` | **Path-scoped only:** otherwise omit. |
| `INVALID_WAIVER` | `invalid-waiver` | **Omit.** |
| `INCOMPLETE_CONTROL_INPUT` | `incomplete-input` | **Path-scoped only:** omit for root-wide, capability-wide, or indeterminate pre-coordinate failure. |
| `DIRECT_CONTROL_NOMINATION` | `invalid-configuration` | **Eligible.** |
| `INVALID_REPOSITORY_ROOT` | `invalid-configuration` | **Omit.** |
| `INVALID_NOMINATION` | `invalid-configuration` | **Path-scoped only:** raw or unresolved nominations are omitted. |
| `MISSING_NOMINATION` | `unavailable-input` | **Eligible.** |
| `UNREADABLE_INPUT` | `unavailable-input` | **Path-scoped only:** omit for root-wide failure. |
| `UNSUPPORTED_SYMLINK` | `unsupported-input` | **Eligible.** |
| `ESCAPING_SYMLINK` | `unsupported-input` | **Eligible.** |
| `INVALID_UTF8` | `invalid-input` | **Eligible.** |
| `UNSUPPORTED_OVERSIZED_INPUT` | `unsupported-input` | **Eligible.** |
| `ZERO_SELECTED_FILES` | `no-supported-input` | **Omit:** no single failing entry exists. |
| `INCOMPLETE_IO` | `incomplete-input` | **Path-scoped only:** omit for root-wide or indeterminate pre-coordinate failure. |

### Exhaustive direct `ControlDocumentError` mapping

Direct byte-array parser failures have no D017 root coordinate, so their
diagnostic path is always omitted:

| Current safe error | Public category token | Path disposition |
| --- | --- | --- |
| `UNSUPPORTED_OVERSIZED_CONTROL_INPUT` | `unsupported-input` | **Omit.** |
| `INVALID_CONTROL_ENCODING` | `invalid-input` | **Omit.** |
| `INVALID_CONTROL_YAML` | `invalid-input` | **Omit.** |
| `INVALID_CONFIGURATION` | `invalid-configuration` | **Omit.** |
| `INVALID_WAIVER` | `invalid-waiver` | **Omit.** |

Malformed command shape maps to `malformed-usage` without a path. Missing or
invalid artifact-version data and every unexpected or non-enumerated detector,
report, renderer, clock, adapter, or future unmapped failure map to
`tool-failure` without a path.

Command-shape validation precedes command execution. For a valid check command,
the existing deterministic core pipeline and its first propagated safe failure
win. Failures are never aggregated, selected by iteration race, or
reclassified from exception text, causes, or suppressed exceptions. A valid
version command validates the artifact-version value before rendering complete
success bytes. A valid complete check renders its complete D019 bytes before
any stdout attempt. The mapper does not inspect private input to refine a
category or path.

Semantic success precedes the single stdout write/flush attempt. A write or
flush failure supersedes that semantic success, maps to category
`tool-failure` without a path, and permits only the zero-through-full inclusive
intended-byte prefix defined above. The CLI then constructs the complete
diagnostic bytes before its single stderr attempt. Diagnostic transport failure
preserves exit `2`; the CLI does not retry either channel, roll back or rewrite
stdout, switch channels, emit another diagnostic, or expose either transport
exception.

### Diagnostic privacy and compatibility

Diagnostics contain only their fixed identity, one closed category token, and,
when its exhaustive rule requires it, one safely established
D017-root-relative coordinate encoded by the fixed grammar. They contain no
arbitrary prose, stack trace, exception or parser class, implementation enum,
cause, suppressed exception, raw argument, absolute path or root, source
bytes, YAML text or scalar, parser payload, observed size, identity or change
metadata, timestamp, host or environment data, raw or normalized match,
snippet, fixture/control content, candidate or normalized length, parsed
detector value, waiver reason, expiry source, credential, secret, private
identifier, sensitive cause, or reconstructable derivative. Mapping and path
selection do not become another detector. A failed success-output transport
can expose on stdout only a prefix of the same complete, already-safe intended
D019 text or fixed version bytes. It never adds a transport exception, cause,
diagnostic content, raw input, or bytes outside that intended array.

The identity, labels, inventory, mapping, precedence, path coordinate and
dispositions, escaping, encoding, whitespace, newline, exactly-once stderr
attempt, empty-stdout rule for every non-transport exit `2`, bounded
zero-through-full stdout prefix after failed success-output transport,
full-bytes-still-failure result, no-retry/no-rollback behavior, and following
`tool-failure` diagnostic are compatibility obligations under
`fixtureguard.diagnostic.v1` and the applicable version/text identities. An
incompatible change requires a new visible identity and dedicated decision. A
clarification that changes no accepted semantic outcome or byte may retain v1.
Silent reinterpretation and serialization of future internal enum names are
forbidden.

### Preserved boundaries and narrow D019 transport revision

D020 changes no D001–D018 product scope, ownership, commands, exit
meanings, detector defaults, finding identity, fingerprints, waiver behavior,
configuration/waiver documents, fixture or control sizes, report model or JSON
bytes, filesystem/threat boundary, Java-only distribution, or
wrong-green/privacy rules. D019's canonical text grammar, byte array, complete
exit-`0`/exit-`1` outcome mapping, and successful stdout byte parity remain
unchanged. D020 narrowly supersedes only D019's
exit-`2` no-partial-text transport clause: a failed one-time stdout write or
flush after full pre-rendering may expose the specified zero-through-full
inclusive prefix, remains exit `2`/`tool-failure`, and is followed by one
diagnostic attempt. Every other exit-`2` path retains empty stdout and no
successful or partial report/version output. The narrow revision is effective.

Subsequent bounded implementation evidence establishes caller-supplied
artifact-version validation/rendering, the closed diagnostic domain and
renderer, lexical D017-root-relative safe-path validation, all 23+5 safe-error
mappings and path dispositions, fixed category-only construction, and reuse of
the core-owned D019 quoted-string encoder without changing D019 bytes. The CLI
also implements package-private field-free
`ConfigurationResolvedCheckOutcomePlanner`: its compatibility
`plan(Path, Clock)` entrypoint defaults to text, while
`plan(Path, Clock, ReportFormat)` accepts exactly `TEXT`, `JSON`, or `SARIF`.
It observes the caller-supplied `Clock` exactly once, derives the waiver date in
UTC, passes the caller-supplied configuration `Path` unchanged to the
semantic-report operation once and that exact report unchanged to exactly one
selected D019, D016, or D022 renderer, classifies exit `0`/`1` with `CanonicalReportV1.isClean()`, maps
`FixtureSelectionException` through the existing safe mapper and diagnostic
renderer, maps every other ordinary failure to category-only `tool-failure`,
and returns immutable no-I/O `ConfigurationResolvedCheckOutcome` state with
defensive stdout/stderr byte arrays. Every exit-`2` plan has empty stdout and
exactly one complete D020 diagnostic payload in stderr. Subsequent bounded work
also implements the separate package-private field-free caller-channel
transport, package-private field-free sole exact-D023 invocation classifier
with lazy branch sources, strict filtered artifact-version loader, descriptor-backed
`OutputStreamByteChannel`, and sole public class-name launch path described at
the top of this register. At D020's adoption, Maven parameters/lifecycle/output
remained deferred; D021 subsequently governs that separate surface. Output
destinations and file writes, additional arguments, SARIF orchestration,
Maven format behavior, launch scripts, signing, release-version selection,
release, publication, migration, external validation, and readiness are
outside D020. D020 itself selected no Picocli or other dependency and added no
implementation, test, fixture, build, workflow, package, release, or readiness
evidence.

## D021 — Maven `check` goal runtime and output contract

**Adoption status:** D021 is adopted authority. The decision-only change itself
added no Maven-plugin runtime class, annotation, parameter implementation,
descriptor, dependency, test, POM, workflow, publication, migration, external
validation, or readiness evidence; at adoption the
`fixtureguard-maven-plugin` module was source-free and behavior-empty. Issue
#105 subsequently implements this authority through the sole public final
`check` Mojo, generated `plugin.xml` and plugin-help metadata, focused
behavior/privacy tests, and the complete Maven 3.9.16 supported/unsupported
Invoker matrix under normal reactor `verify`.

D021 selects the exact first-GA Maven `check` goal metadata, its one explicit
configuration input and path base, its supported lifecycle binding and direct-
invocation shapes, its core-only report delegation, its D019 line-message
projection through Maven logging, and its lifecycle-failure mapping. It changes
no D013 through D020 configuration, filesystem, detector, finding,
fingerprint, waiver, report, canonical-text, diagnostic, CLI, privacy, or
wrong-green semantic contract.

### Decision change evidence

#### Previous decision

D002 assigned `fixtureguard-maven-plugin` one thin aggregator `check` goal, an
inward dependency on `fixtureguard-core`, Maven parameter and lifecycle
mapping, and failure/error mapping. D021 originally combined aggregator
metadata with exactly one semantic execution for every Maven invocation while
forbidding reactor iteration, root/session suppression, shared marker state,
child overrides, project-selection conventions, hidden mutable state, and an
undocumented non-inheritance rule. D007 defines CLI commands and numeric exits
only, D010 selects eventual Maven Central distribution without publication
behavior, and D017 through D020 own the configuration, report, canonical-text,
diagnostic, and CLI contracts. At the time of the D021 repair decision, the
Maven-plugin module remained source-free and behavior-empty: it exposed no
Mojo, goal, parameter, descriptor, lifecycle integration, scanner delegation,
or runtime output. Issue #105 supplies that later implementation without
changing the repaired contract.

#### Proposed change

The repaired D021 replaces only that infeasible execution conjunction. It
selects a visible lifecycle contract with exactly one execution declared
locally by the included top-level reactor-entry aggregator, explicitly bound to
`verify` with execution-level `<inherited>false</inherited>`. It separately
supports one direct `check` goal from one unambiguous Maven entry project and
excludes project-list selection, repeated goals, and mixed direct/lifecycle
activation from the once-only guarantee. The repair preserves the existing
goal, configuration, path, clock, core-delegation, D019 logging, D020-derived
exception, privacy, offline, and wrong-green contracts.

#### Necessity

A disposable Maven 3.9.16 root-plus-two-child proof generated an aggregator,
thread-safe, project-required, no-resolution, no-fork descriptor yet observed
one direct-goal semantic execution and three lifecycle-bound executions when
the root execution was inherited by both children. Descriptor-only
`inheritByDefault=false` also produced three lifecycle executions. A second
reactor whose top-level aggregator was not either child's parent produced one
lifecycle execution with inheritance omitted because aggregation alone does
not propagate POM content. The original general exactly-once statement was
therefore false without a visible binding convention or a forbidden hidden
suppression mechanism.

#### Schedule impact

During the decision repair, Issue #102 remained blocked from implementation and
implementation could resume only through a later ordinary objective under this
repaired authority. Issue #105 is that later ordinary implementation objective.
The bounded decision-first delay avoided implementing an infeasible contract
and established no release schedule or GA date.

#### Support and maintenance impact

The selected contract adds one visible execution-level safeguard and requires
the declaring reactor-entry aggregator to remain included. This is easier to
inspect and diagnose than runtime/session suppression and avoids the omission
and wrong-green risk of direct-only lifecycle integration. Unsupported selector
and duplicate-binding shapes are explicit rather than silently assigned an
ordering or suppression convention. FixtureGuard still owns only Maven message
payloads and lifecycle classification; Maven owns scheduling outside the
supported forms and its process framing, routing, and presentation.

#### Compatibility or migration impact

At adoption there was no user or runtime migration because no Maven goal
implementation or published plugin existed. The repaired supported binding and
direct-invocation forms became future public compatibility obligations. Issue
#105 later implemented them, but that work required no migration because no
plugin had been published. The decision itself performed no migration, compatibility
shim, dual behavior, descriptor generation, publication, or release work.

#### Required test changes

At adoption, a later ordinary implementation was required to add focused Mojo
tests and Maven Invoker coverage for direct root and direct non-root entry
projects, parent and non-parent reactor topologies, effective-build inheritance,
the supported root binding in serial and parallel builds, root-excluded and
unsupported selector shapes, exact semantic-execution counts, path-base
identity, and controlled negatives for rejected runtime/session suppression.
It also had to cover all existing metadata, configuration, clock,
clean/finding/error, exact D019 payload, cause-free D020-derived exception,
waiver, privacy, wrong-green, fatal-propagation, and CLI-independence
obligations. The D021 decision added no Java, descriptor, or Maven Invoker test;
Issue #105 now supplies those focused tests and the complete Maven 3.9.16
Invoker matrix through normal reactor `verify`.

#### Required documentation changes

The decision repair required reconciliation of this D021 record,
`docs/reference/maven-plugin.md`, the first-GA milestone, architecture, public-
contract, configuration, privacy, canonical-text, CLI, navigation, status,
agent, and README documentation, plus a stronger static documentation guard
over the real decision and reference files, exact relationships, bounded paths,
and remaining deferrals. Those decision-only changes added no runtime, POM,
workflow, fixture, package, or test implementation. Issue #105 now reconciles
localized implementation evidence while preserving the adopted behavior.

### Maven 3.9.16 feasibility evidence and option selection

A reactor aggregator and a parent POM are independent Maven roles. A reactor
aggregator lists modules and establishes a multi-project build. A parent POM
supplies model inheritance only through a child's `<parent>` relationship. The
binding project is the project whose own POM locally declares the FixtureGuard
execution. Execution-level `<inherited>false</inherited>` affects children only
through POM inheritance; aggregation by itself never copies a plugin execution
into a module's model.

Disposable Maven 3.9.16 root-plus-two-child reactors produced these semantic-
execution counts for lifecycle-bound `verify`:

| Reactor topology | Default or omitted execution inheritance | Execution-level `<inherited>false</inherited>` |
| --- | ---: | ---: |
| Top-level aggregator is also the children's parent | 3 | 1 at the aggregator |
| Top-level aggregator is not either child's parent | 1 at the aggregator | 1 at the aggregator |

In the second topology, the two child POMs had no parent relationship to the
top-level `pom` aggregator and their effective builds contained no FixtureGuard
execution. The explicit non-inheritance element is still mandatory in the
supported form: it prevents propagation when the aggregator is an ancestor
parent and remains a harmless visible safeguard when no such inheritance edge
exists. Omitting it does not duplicate execution in every topology, but it
removes the supported guarantee and allows a later inheritance edge to create
duplicates.

The alternatives were:

- **Option A — explicit non-inheriting reactor-entry binding:** deterministic,
  visible in the effective model, compatible with lifecycle use, and free of
  adapter-owned suppression state. D021 selects this option.
- **Option B — narrowed execution guarantee or direct-only binding:** a per-
  project guarantee permits duplicate scans, while direct-only integration can
  be accidentally omitted and create a wrong-green build. A supposed root-only
  lifecycle convention is not complete unless it specifies Option A's visible
  binding.
- **Option C — runtime or session suppression:** rejected because markers,
  execution-root checks, shared mutable state, reactor inspection, or project-
  selection logic would be hidden, ordering-sensitive behavior with greater
  parallel-build, privacy, debugging, and long-term support risk.

Mojo descriptor `inheritByDefault=false` is not a substitute: the Maven 3.9.16
probe still executed the inherited lifecycle binding three times, and Maven
Plugin Tools documents `inheritByDefault` and `executionStrategy` as deprecated
and unused. The selected mechanism is Maven's documented execution-level POM
inheritance control, not aggregator metadata or generated `once-per-session`
descriptor text. The Maven [POM reference](https://maven.apache.org/pom.html)
defines build-plugin inheritance, while the Maven Plugin Tools
[`@Mojo` reference](https://maven.apache.org/plugin-tools/maven-plugin-annotations/apidocs/org/apache/maven/plugins/annotations/Mojo.html)
records those descriptor attributes' status.

### Goal identity and Maven metadata

The sole first-GA Maven goal is `check`. Its selected Mojo metadata is:

- `name="check"`;
- default phase `verify`;
- aggregator;
- thread-safe;
- requires a Maven project;
- requires no dependency resolution; and
- forks no lifecycle.

Aggregator metadata makes one Mojo execution operate against its executing
Maven project; it does not schedule exactly one execution across arbitrary
reactor selections or inherited lifecycle bindings. The Mojo does not iterate
reactor projects, perform a per-module scan, duplicate a scan for child
projects, discover a repository, access a network, or invoke a hosted
operation. One supported execution passes one explicit configuration path into
one core-owned complete report operation. There is no additional first-GA goal,
alias, per-module mode, or implicit execution policy.

### Supported lifecycle binding

Supported multi-module lifecycle use requires all of these conditions:

- the binding project is Maven's included top-level reactor-entry aggregator;
- the binding project locally declares exactly one FixtureGuard execution
  beneath the FixtureGuard plugin at
  `project/build/plugins/plugin/executions/execution`;
- that execution contains exactly one `check` goal explicitly bound to phase
  `verify` and contains execution-level `<inherited>false</inherited>` as a
  direct child of the execution;
- the binding project's effective build contains that one execution and no
  other selected project's effective build contains a FixtureGuard execution;
  and
- the invocation includes the binding project.

The top-level reactor-entry aggregator may also be the children's parent, but
parenthood is optional. A distinct or external parent is not the binding
location unless that project is itself the included top-level reactor-entry
aggregator. A declaration inherited from an external parent is not a local
binding. The normative binding shape beneath the FixtureGuard plugin is:

```xml
<executions>
  <execution>
    <id>fixtureguard-check</id>
    <phase>verify</phase>
    <goals>
      <goal>check</goal>
    </goals>
    <inherited>false</inherited>
    <configuration>
      <config>fixtureguard.yml</config>
    </configuration>
  </execution>
</executions>
```

The execution location, single execution, `verify` phase, single `check` goal,
and execution-level non-inheritance are normative. The execution ID and shown
filename are illustrative, not compatibility tokens. The entire
`<configuration>` block may be omitted when the existing explicit
`-Dfixtureguard.config=...` user property supplies `config`; missing, null,
empty, or blank configuration still fails as `invalid-configuration`.

This form produces exactly one semantic execution at the included binding
project and none in its children, whether or not that aggregator is their
parent. Plugin-level `<inherited>false</inherited>` is not the selected
mechanism because it also changes plugin-configuration inheritance.
Descriptor-only inheritance metadata, `pluginManagement` without an active
execution, profile-activated bindings, declarations only in an external
parent, non-root bindings, child redeclarations or overrides, multiple
FixtureGuard executions, phases other than `verify`, and invocations that omit
the declaring aggregator are unsupported for the exactly-once contract.

A child-only or otherwise root-excluded lifecycle invocation executes
FixtureGuard zero times and produces no FixtureGuard result. That outcome is
never a clean FixtureGuard result. The adapter performs no runtime suppression,
compensation, reactor iteration, child override, project-selection convention,
or shared-marker coordination to alter it.

### Supported direct invocation

Direct invocation is separate from lifecycle binding and is supported only for
one unambiguous execution project. Exactly one direct FixtureGuard `check` goal
token is requested, and the same request contains no lifecycle phase that
activates a bound FixtureGuard execution.

- **Root form:** the top-level aggregator is the Maven entry project selected
  by the working directory or `-f`; the direct goal executes once there even
  when the full reactor is present.
- **Non-root form:** exactly one non-root POM is the Maven entry project selected
  by its working directory or `-f`; the direct goal executes once there.

In either form, that entry project is the executing Maven project and therefore
owns the relative-configuration based-directory rule below. Project-list
modifiers such as `-pl`, `-am`, `-amd`, and `-rf` are outside the supported
direct contract. Disposable Maven 3.9.16 probes observed:

| Direct selection | Semantic-execution count | Execution project |
| --- | ---: | --- |
| Full reactor from its entry aggregator | 1 | Entry aggregator |
| One non-root entry project | 1 | That non-root project |
| Multiple children with the entry aggregator excluded | 1 | First child in reactor order |
| Entry aggregator plus one child | 1 | Entry aggregator |

The multiple-project observations do not create a public selection guarantee:
the execution project and configuration base followed reactor order rather than
selector order. Multiple-project selectors, repeated direct goals, and a
direct goal combined with an activating lifecycle phase are unsupported. The
combined form produced two executions with a non-parent root binding and four
with an inherited parent binding; D021 selects neither that duplication nor a
hidden suppression rule.

### Explicit `config` parameter and path mapping

`check` has exactly one semantically required parameter named `config`. Its
sole Maven user property is `fixtureguard.config`. The only selected input
sources are explicit plugin XML, for example:

```xml
<config>fixtureguard.yml</config>
```

or the explicit user property:

```text
-Dfixtureguard.config=fixtureguard.yml
```

The example filename is not a default. There is no default filename,
auto-discovery, environment-variable input, alternate property, sidecar,
include, profile-specific fallback, implicit current-directory configuration,
or other ambient source. Missing, null, empty, or blank `config` fails before
any core operation with category `invalid-configuration`. A nonblank value is
not trimmed, normalized, or otherwise rewritten during parameter mapping.
Within the supported lifecycle binding, the `<configuration>` block is optional
only when the explicit `fixtureguard.config` user property supplies this same
required parameter.

An absolute configuration `Path` is passed unchanged to the existing core
configuration-resolved semantic-report operation. A relative configuration
`Path` is resolved exactly once against the executing Maven project's based
directory and that resolved `Path` is then passed unchanged. Mapping performs
no normalization, canonicalization, `toRealPath` call, or filesystem
inspection; it does not use the Maven session root,
`maven.multiModuleProjectDirectory`, the process working directory, repository
discovery, or any fallback path base. D017 and D018 alone own the later
configuration-root derivation, secure acquisition, real-path, control-
isolation, fixture-selection, and fail-closed semantics.

### Runtime ownership and clock

The dependency direction remains:

```text
fixtureguard-maven-plugin -> fixtureguard-core
```

The Maven plugin must not depend on `fixtureguard-cli`. It acquires one UTC
clock for each `check` execution, observes exactly one instant, derives one UTC
run-level waiver date, and supplies that date unchanged to the one core report
operation. Repeated clock reads, system-default-zone interpretation, or an
adapter-specific date policy are forbidden.

Core remains the sole owner of configuration resolution, scanning, detector
selection and execution, findings, fingerprints, waivers, semantic reports,
ordering, and canonical renderers. The Mojo adds no parser, detector, policy,
fingerprint, waiver, report, sorting, configuration, diagnostic, path,
filesystem, or threat-model semantics. It invokes the existing
configuration-resolved semantic-report operation exactly once and consumes
that exact complete `CanonicalReportV1`; it does not reconstruct selection,
findings, waiver state, or a report.

The Maven goal uses no `System.exit`, `System.out`, `System.err`, direct file
destination, output-format argument, JSON, SARIF, CLI transport primitive, or
other process adapter.

### Complete-result D019 logging

For a complete clean or finding result, the Mojo passes the exact complete
semantic report unchanged to the existing D019 canonical text renderer exactly
once. Before the first log call, it completely obtains and validates the
renderer result as strict UTF-8 without BOM and ending in exactly one final LF.
It derives clean/failing state only from `CanonicalReportV1.isClean()` on that
same report. Rendering, decoding, or framing failure produces no report log
and maps to `tool-failure`.

After successful validation, the Mojo splits only at the logical LF
delimiters. The required final LF terminates the final logical line and does
not create a logged blank line. For every D019 header or finding line, in exact
D013/D019 order and multiplicity, it calls Maven `Log.info` exactly once with
the LF removed.
Each Java message payload is exactly the corresponding D019 line. The Mojo
adds no banner, summary, count, progress, duplicate report,
footer, JSON, SARIF, snippet, raw value, or additional successful-output line.

Maven-added prefixes, colors, timestamps, channel routing, quiet-mode
filtering, lifecycle text, and process-level bytes are outside FixtureGuard's
contract. D021 specifies `Log.info` message payloads, not stdout byte parity or
CLI transport.

A complete clean report, including a report whose findings are all covered by
active waivers, logs the complete D019 clean text and returns normally. Active
waivers remain visible and non-failing. A complete report containing one or
more unwaived or expired findings logs every line of the complete D019 failing
text and then throws exactly:

```text
MojoFailureException("FixtureGuard findings detected.")
```

That exception has no cause. Expired waivers remain visible and failing. The
Mojo does not warn past, suppress, filter, reorder, deduplicate, or summarize
any finding.

### Incomplete and error lifecycle mapping

An incomplete or erroneous semantic operation never returns normally and
never logs clean or partial report text. All core work and complete D019
rendering/framing validation finish before any report line is logged. The Mojo
does not catch or translate fatal JVM `Error` values.

For a safely mapped failure, the Maven exception message is the exact complete
D020 `fixtureguard.diagnostic.v1` line without its final LF. The diagnostic
identity, category token, spacing, quoting, escaping, and optional-path
disposition remain exactly D020. An optional path is present only when the
existing mapping has safely established the D017-root-relative coordinate;
raw arguments, absolute paths, pre-root paths, unsafe paths, root-wide failures,
and unresolved or indeterminate coordinates remain omitted.

Each of these categories throws `MojoFailureException` with that exact safe
message and no cause:

- `invalid-configuration`;
- `invalid-waiver`;
- `unavailable-input`;
- `invalid-input`;
- `unsupported-input`;
- `incomplete-input`; and
- `no-supported-input`.

Category `tool-failure` throws `MojoExecutionException` with the exact
category-only D020 diagnostic message and no cause. `malformed-usage` is not a
Maven runtime outcome because Maven supplies the typed goal parameter; missing,
null, empty, or blank `config` uses `invalid-configuration` as specified above.
Every other ordinary adapter or core failure that cannot safely preserve one
of the seven user/input categories collapses to category-only `tool-failure`.

The Mojo performs no plugin-owned `Log.error`, warning, or other separate error
log before throwing. Maven's own lifecycle-failure rendering and optional
stack-trace framing are outside FixtureGuard's output contract and do not
authorize FixtureGuard to retain or attach an input-bearing cause.

### Privacy, wrong-green behavior, and compatibility

D008 and D013 remain the upper bound on public finding data. D019 report lines
contain only their fixed identity, derived outcome, and eight safe finding
fields. D020-derived exception messages contain only their fixed identity,
one closed category, and an eligible safely established D017-root-relative
path. Neither surface may expose raw configuration input, an absolute private
path, YAML bytes or scalar values, parser data, observed sizes, file identity,
waiver reasons or expiry source, raw or normalized matches, snippets,
credentials, detector values, sensitive exception content, or causes.

Missing or invalid configuration, missing or unreadable controls or fixtures,
invalid UTF-8, unsupported oversized input, races or indeterminate capability,
zero selected supported files, detector or waiver failure, render/framing
failure, and every other incomplete operation fail the Maven build. They do
not return normally, log a clean report, or permit partial findings to be
treated as a complete result. The D018 supported and excluded event families
remain unchanged, and the Maven adapter has no weaker filesystem fallback.

Separately, excluding the declaring reactor-entry aggregator from a lifecycle
invocation schedules no FixtureGuard execution, emits no FixtureGuard report,
and establishes no FixtureGuard outcome. Maven success for that unsupported
invocation is not evidence of a clean FixtureGuard result. A supported clean
result exists only after the adapter logs the complete D019 clean report and
returns normally.

The goal name and metadata, supported lifecycle-binding and direct-invocation
forms, reactor-entry and inheritance rules, parameter/property identity,
explicit-source rule, path base and mapping, one-clock rule, core-only
dependency and ownership, D019 message payloads, and exception class/message/
category mapping are public compatibility obligations. An incompatible change
requires a dedicated later decision; it cannot be introduced through
implementation or publication work.

### Explicit non-decisions and adoption scope

The D021 decision change itself selected no runtime Java class or annotation,
POM dependency or plugin version, plugin descriptor generation, source or test
implementation, Maven Invoker fixture, build or workflow change,
implementation, or migration. That adoption-time scope statement did not defer
the authority it established. D021 selects no additional goal or parameter,
skip flag, detector or waiver
override, destination, format, JSON, SARIF, per-module execution, reactor
iteration, profile fallback, runtime or session suppression, execution-root
check, marker, shared mutable state, project-selection implementation,
incremental-build behavior, or build-cache integration beyond the exact
supported invocation contract above.

Issue #105 now implements the sole public final `check` Mojo and package-private
supporting production types. Maven Plugin Tools generates `plugin.xml` and
plugin-help metadata; focused behavior/privacy tests and the complete Maven
3.9.16 supported/unsupported Invoker matrix run through the module's normal
`verify` phase and therefore through normal root-reactor `verify`.

D021 does not govern Central Publisher execution, credentials, real-key
signing, Maven Central deployment/publication, hosted release preparation,
repository settings, installed-command delivery, external validation, or GA
readiness; D024 governs the applicable release boundaries. Adapter and
repository-local evidence cannot by themselves establish publication, external
validation, or readiness.

## D022 — First-GA SARIF mapping v1

**Adoption status:** D022 is adopted authority. This decision selects the exact
first-GA FixtureGuard SARIF mapping v1 from one already complete privacy-safe
`CanonicalReportV1`. The decision-only change adds no renderer, Java API, test,
POM, adapter behavior, workflow, hosted integration, release, publication,
migration, external validation, or readiness evidence.

### Decision change evidence

#### Previous decision

D002 and D006 assign SARIF rendering to `fixtureguard-core` and require every
renderer to project the same safe canonical report model. D008 fixes the public
finding-data ceiling; D013 fixes detector IDs, severity, category messages,
candidate-start coordinates, ordering, multiplicity, and `fgfp1`; D015 fixes
waiver states and their clean/failing contribution; and D016 fixes the complete
`CanonicalReportV1` model and canonical JSON only. Before D022, the SARIF
standard version, schema, envelope, rule/result mapping, waiver representation,
URI encoding, deterministic bytes, omissions, and compatibility identity
remained deferred. No FixtureGuard SARIF renderer or artifact existed.

#### Proposed change

D022 adopts one closed, minimal, deterministic mapping identified by
`fixtureguard.sarif.v1`. It selects OASIS SARIF 2.1.0 Plus Errata 01, the exact
Errata 01 schema URI, one run, filtered rule descriptors derived only from
result detector IDs, one result per canonical finding, zero-length insertion-
point locations, unchanged privacy-safe fingerprints, an explicit closed
FixtureGuard waiver-state property plus standards-accurate suppression shapes,
lexical relative-URI encoding, canonical UTF-8 bytes, atomic failure, normative
omissions, and a visible compatibility boundary. The normative mapping is
[the SARIF report v1 contract](reference/sarif-report-v1.md).

#### Necessity

A later core renderer and its deterministic-report and privacy evidence cannot
be implemented coherently while the standard version, required fields, rule
indexes, waiver visibility, URI encoding, allowed metadata, byte grammar, and
failure boundary are unresolved. Selecting the mapping first prevents a
serializer or consumer convention from silently creating public behavior,
misstating which detectors ran, broadening the privacy surface, or mapping an
expired waiver to an inaccurate standards status.

#### Schedule impact

This bounded decision precedes a separate SARIF-renderer implementation and
separate CLI format/destination work. It adds no release date or GA schedule.
Decision-first sequencing reduces later compatibility, privacy, and rework
risk without implementing or validating any runtime, adapter, delivery, or
publication surface.

#### Support and maintenance impact

The visible mapping identity and closed allowed-member profile create one
reviewable compatibility surface. Filtering rule descriptors to detector IDs
that actually have results avoids unsupported claims about the resolved
detector set; fixed field order, fixed URI/byte rules, closed property bags, and
explicit omissions reduce consumer ambiguity, nondeterminism, support cost, and
privacy risk. An incompatible future change requires a new visible mapping
identity and a dedicated decision review.

#### Compatibility or migration impact

No FixtureGuard SARIF artifact has been released or published, so there is no
current user or artifact migration. The exact standard/schema, mapping identity,
envelope, filtered-rule behavior, result and waiver mapping, URI/fingerprint
behavior, ordering, multiplicity, bytes, failure atomicity, and omissions become
future compatibility obligations. This decision performs no migration, shim,
dual rendering, artifact conversion, renderer implementation, or publication.

#### Required test changes

A later renderer implementation must add exact-byte and schema vectors for
empty, active-only, unwaived, expired, mixed, Unicode/URI-boundary, repeated-
equal, single-detector, non-contiguous-detector, and all-five-detector reports.
It must cover filtered descriptor order and indexes, descriptor deduplication,
`enabled:true`, conditional `isComprehensive`, all waiver-state property and
suppression combinations, `endColumn == startColumn`, all five messages,
unchanged `fgfp1`, deterministic repetition, invalid-model atomic failure,
fresh bytes, local/no-I/O behavior, and every privacy omission. Negatives must
reject global indexes, unrelated descriptors, `enabled:false`, zero-finding
detector inference, inaccurate `isComprehensive`, omitted or unequal
`endColumn`, non-zero or derived ranges, `status:"rejected"`, arbitrary
properties, prohibited metadata, and private or reconstructable data.

#### Required documentation changes

This decision adds `docs/reference/sarif-report-v1.md`, updates every directly
coupled authority, reference, status, and navigation document from deferred-
mapping to selected-mapping/unimplemented-renderer state, and strengthens
`scripts/docs-check.sh` over the real target files, exact inventories, evidence
boundaries, privacy omissions, remaining deferrals, decision-only path scope,
nonregular files, and self-satisfaction. Those documentation and guard changes
add no Java, test, POM, workflow, fixture, adapter, release, or publication work.

### Selected standard, envelope, and mapping identity

The selected standard is OASIS *Static Analysis Results Interchange Format
(SARIF) Version 2.1.0 Plus Errata 01*, OASIS Standard incorporating Approved
Errata, 28 August 2023. The top-level `version` is exactly `2.1.0`; `$schema` is
exactly
`https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json`.
The top-level ordered members are `version`, `$schema`, `runs`; `runs` contains
exactly one run whose ordered members are `tool`, `newlineSequences`,
`columnKind`, `results`. `newlineSequences` is exactly
`["\r\n","\r","\n"]`, and `columnKind` is always
`unicodeCodePoints`, including for an empty report.

`tool` contains only `driver`. The driver ordered members are `name`, `rules`,
`isComprehensive`, `properties`; `name` is `FixtureGuard`, and `properties` is
exactly `{"fixtureguardSarifMapping":"fixtureguard.sarif.v1"}`. Every other
driver property and release/version field is forbidden. The static schema URI
is an identifier, not authorization for a runtime network fetch.

### Filtered rule descriptors and result indexes

The complete closed mapping inventory, which also fixes descriptor-order
precedence, is:

| Order | Detector/rule ID | Exact message |
| ---: | --- | --- |
| 0 | `email` | `Potential email candidate` |
| 1 | `payment_card` | `Potential payment-card candidate` |
| 2 | `iban` | `Potential IBAN candidate` |
| 3 | `public_ipv4` | `Potential public-IPv4 candidate` |
| 4 | `fr_phone` | `Potential French-phone candidate` |

`driver.rules` contains exactly one descriptor for each distinct detector ID
present in `results`, ordered by that inventory, and no descriptor without a
corresponding result. An empty/no-findings complete report emits `rules:[]`.
An active-only clean report retains its results and corresponding descriptors.
Each descriptor's ordered members are `id`, `shortDescription`,
`defaultConfiguration`; the
configuration is exactly `{"enabled":true,"level":"error"}` in that order.
`enabled:false` is forbidden. Absence of a descriptor does not establish that
the detector was disabled: SARIF v1 neither exposes nor infers the complete
resolved detector set or whether a zero-finding detector ran.

`driver.isComprehensive` is `true` exactly when all five descriptors are
emitted and `false` for every proper subset, including the empty array. Each
result's `ruleIndex` is the index of its descriptor in that filtered emitted
array, never the global inventory position. Filtering descriptors never
reorders, groups, or deduplicates results.

### Result, location, fingerprint, and waiver mapping

Every canonical finding maps one-to-one, preserving exact D013 order and
multiplicity. Result ordered members are `ruleId`, `ruleIndex`, `level`,
`message`, `locations`, `partialFingerprints`, `suppressions`, `properties`.
The rule ID, filtered index, exact `error` level, and exact category message
come from the inventory above.

Each result has exactly one physical location. `artifactLocation` contains
only the encoded relative `uri`. `region` ordered members are `startLine`,
`startColumn`, `endColumn`; the first two are the exact positive one-based D013
candidate-start coordinate, and `endColumn` is required to equal the exact
same D013 column. `endLine` remains omitted and defaults to `startLine`.
Equal start and end columns are SARIF's zero-length insertion-point encoding of
FixtureGuard's sole candidate-start coordinate; they convey no candidate
length, end position, matched range, or additional semantic coordinate.
Omitted, unequal, derived-length, or end-of-line end columns are forbidden.

`partialFingerprints` is exactly
`{"fixtureguard/fgfp/v1":"<unchanged fgfp1 value>"}`. `fingerprints` is
forbidden, and rendering never recomputes `fgfp1`. `suppressions` and
`properties` are non-null on every result and map D015 states exactly:

| FixtureGuard state | `suppressions` | `properties` |
| --- | --- | --- |
| unwaived | `[]` | `{"fixtureguardWaiverState":"unwaived"}` |
| active | `[{"kind":"external","status":"accepted"}]` | `{"fixtureguardWaiverState":"active"}` |
| expired | `[]` | `{"fixtureguardWaiverState":"expired"}` |

Every other result property is forbidden, and `status:"rejected"` is forbidden
because waiver expiry is not an engineering-team rejection. `result.kind` is
omitted and therefore defaults to `fail`; `suppression.kind` remains explicitly
`external`. Generic SARIF consumers see active findings as suppressed and both
unwaived and expired findings as unsuppressed; the closed FixtureGuard property
preserves their exact distinction. Empty and active-only reports remain clean;
unwaived or expired findings remain visible and failing; repeated-equal findings
remain repeated-equal results.

### URI, canonical bytes, privacy, and compatibility

The D013 repository-relative `/` path is mapped lexically without filesystem or
ambient state. `/` and ASCII RFC 3986 unreserved characters are preserved;
every other Unicode scalar is encoded to its shortest UTF-8 bytes and each byte
is written as uppercase `%HH`, including `%` as `%25`. There is no decoding,
normalization, separator conversion, dot-segment removal, root/CWD/base lookup,
file inspection, `uriBaseId`, artifact table, or URI index.

Bytes use D016's JSON scalar and integer grammar: compact UTF-8 without BOM or
insignificant whitespace, exact member/array order, lowercase `\u00xx` where
D016 requires it, no solidus escape or Unicode normalization, shortest decimal
integers, no duplicate keys or nulls, and exactly one final LF. The complete
safe model and mapping are validated before any successful bytes are returned;
invalid input or mapping failure yields no successful or partial artifact.

The allowed member tree is closed. Only the exact driver `properties` object
containing the mapping-identity entry and each exact result `properties` object
containing its waiver-state entry are permitted. Snippets,
source excerpts, contents, hashes, sizes, candidate-derived end coordinates,
non-zero ranges, lengths, offsets, flows, stacks, graphs, fixes, related
locations, attachments, invocation/command/environment/CWD/host/time metadata,
roots, absolute paths, waiver reason/expiry/reference date, parser data,
observed sizes, causes, raw or normalized matches, and reconstructable
derivatives are forbidden. The duplicated `endColumn == startColumn` is only
the fixed SARIF insertion-point encoding.

The standard/schema, mapping identity, envelope, allowed and omitted member
tree, mapping inventory, filtered descriptors/indexes, `isComprehensive`,
result/location/waiver/URI/fingerprint mappings, ordering, multiplicity, byte
grammar, complete-validation boundary, and privacy omissions are
`fixtureguard.sarif.v1` compatibility obligations. An incompatible change
requires a new visible mapping identity and dedicated decision PR. There is no
renderer, CLI/Maven integration, hosted upload, migration, released artifact,
or compatibility shim in this decision.

The standards evidence consulted on 2026-08-01 was the OASIS SARIF 2.1.0 Plus
Errata 01 complete specification and schema, especially clauses 3.4, 3.8,
3.13–3.14, 3.18–3.19, 3.27–3.30, 3.35, and 3.49–3.50; RFC 3986; and RFC 8259.
GitHub code-scanning SARIF support documentation was compatibility evidence
only. GitHub may ignore FixtureGuard's mapping property, custom fingerprint,
custom waiver-state property, and suppression information; D022 establishes no
GitHub Action, upload, hosted integration, or viewer-display guarantee.

## D023 — First-GA CLI report-format selection

D023 selects the closed first-GA CLI report-format grammar below. A complete
`fixtureguard check` accepts one optional value-bearing selector after its
required configuration pair. The exact selector is `--format`; its exact
lowercase values are `text`, `json`, and `sarif`; omission selects `text`.
This decision changes no renderer grammar or byte and supplies no runtime
implementation.

### Decision change evidence

#### Previous decision

D007 locks the exact public forms `fixtureguard check --config
fixtureguard.yml` and `fixtureguard version` plus exits `0`, `1`, and `2`.
D016 locks canonical JSON, D019 locks canonical text and the omitted-selector
default console projection, D020 locks version, diagnostics, complete
pre-rendering, stdout transport, and malformed-usage precedence, D021 locks
the separate Maven `check` behavior, and D022 locks SARIF. Before D023,
format-selection and additional CLI argument grammar remained deferred even
though core implemented all three direct canonical renderers.

#### Proposed change

D023 adopts one optional value-bearing selector:
`--format text`, `--format json`, or `--format sarif`, in that exact position
after `--config <path>`. Omission remains exact D019 text. The accepted command
shapes, closed tokens, malformed forms, precedence, renderer-byte projection,
serialization-independent exits, D020 transport relationship, and
compatibility boundary are selected below without implementing them.

#### Necessity

Later CLI parsing and report dispatch cannot be implemented coherently while
the selector family, tokens, position, default, conflicts, malformed behavior,
and relationship to the three already selected renderers remain unresolved.
Leaving those choices to implementation would silently create public CLI
compatibility behavior and could make exit classification depend incorrectly
on serialization or a consumer.

#### Schedule impact

This bounded decision precedes separate SARIF orchestration and CLI
implementation objectives. It adds one authority-review step but avoids parser,
dispatch, subprocess, package, documentation, and compatibility rework. It
establishes no release date and performs no destination, implementation,
migration, publication, or readiness work.

#### Support and maintenance impact

One conventional option with one closed value inventory provides explicit
text, JSON, and SARIF selection without consuming one option name per format.
It adds a bounded accepted/malformed test matrix while avoiding dedicated-flag
conflicts and duplicated documentation. The analysis is qualitative contract
reasoning; no customer, production, corpus, usability-study, release, or
commercial evidence is claimed.

#### Compatibility or migration impact

No first-GA release or published format-selector grammar exists, so this
decision performs no migration or shim. The already accepted omitted-selector
form remains exact D019 text and is the compatibility baseline. The selected
option name, value inventory, default, position, case and whitespace rules,
malformed precedence, format-to-renderer mapping, success channel, and byte
parity become public obligations. Any change requires a dedicated decision;
this decision invents no CLI identity or migration mechanism.

#### Required test changes

A later implementation must test all four accepted `check` shapes and exact
`version`; every missing, empty, unknown, case-changed, reordered, duplicate,
conflicting, inline-equals, dedicated-flag, extra-token, null-token, and version
format form; exact D016/D019/D022 byte parity; serialization-independent exits;
command-shape precedence and lazy source isolation; ordinary exit-`2` empty
stdout; D020 zero-through-full selected-byte prefixes after stdout transport
failure; privacy, wrong-green, fresh-byte, subprocess, package, and ambient-
independence boundaries. This decision adds no Java test.

#### Required documentation changes

Reconcile D023 and the remaining implementation/destination/Maven/integration/
delivery/release/readiness deferrals across `AGENTS.md`, `CODEX.md`, `README.md`,
`docs/architecture.md`, this register, `docs/milestones/first-ga.md`, the ten
directly coupled references, and `scripts/docs-check.sh`. Change no Java,
test, fixture, resource, POM, wrapper, workflow, guide, package/privacy script,
release, publication, migration, or repository-setting path.

### Checked-in facts, assumptions, and decision limits

The following are checked-in facts:

- D016, D019, and D022 each define exact deterministic bytes from the same
  complete privacy-safe `CanonicalReportV1`.
- The direct JSON, text, and SARIF renderers exist in core. Core also implements
  configuration-resolved JSON and text facades, but no nominated or
  configuration-resolved SARIF facade.
- The class-name CLI recognizes exact `version`, `check --config <path>`, and
  that exact check shape followed by `--format text`, `--format json`, or
  `--format sarif`; each valid check creates one complete report and invokes
  exactly the selected D019, D016, or D022 renderer.
- D020 command-shape validation precedes command execution; malformed usage
  acquires no branch-specific sources and attempts one category-only
  `malformed-usage` diagnostic with empty stdout.
- Exit `0` or `1` is semantic report state, not a property of text, JSON,
  SARIF, or a third-party consumer.

The candidate comparison below is contract analysis rather than measured user
research. It assumes a first-GA CLI benefits from access to every already
selected safe canonical projection, provided the grammar and support surface
remain closed and small.

### Candidate comparison

| Criterion | Text-only first GA | One value-bearing selector | Dedicated non-default flags |
| --- | --- | --- | --- |
| Determinism and grammar clarity | One existing shape is deterministic but exposes no selection grammar. | One exact option, one exact position, and one closed value inventory form one lexical decision. | `--json` and `--sarif` are lexical, but simultaneous flags require a separate conflict rule. |
| Backward compatibility | Preserves omitted-selector text exactly. | Preserves the existing form and text bytes while adding explicit `text`, `json`, and `sarif` forms. | Preserves omission but expands the option namespace with format-specific names. |
| Discoverability and self-service use | Gives no CLI route to the already selected structured projections. | The option name identifies the dimension and its documented values enumerate the choices. | Individual flags are visible but fragment one conceptual choice across several names. |
| Shell and CI ergonomics | Human-readable text remains pipeable but scripts cannot select the existing structured formats. | One variable can supply one value without constructing an option name dynamically. | Scripts must branch over flag presence and protect against simultaneous flags. |
| Privacy minimization | Uses only the safe D019 projection. | Uses only the existing safe D016, D019, and D022 projections and adds no report data. | Has the same renderer privacy boundary but more parser branches. |
| Wrong-green resistance and exit-2 clarity | Retains the existing semantic exit classification. | One semantic report determines exit before one selected renderer; malformed selection remains D020 `malformed-usage`. | Exit semantics can remain safe, but conflict handling adds another malformed branch. |
| Compatibility burden and future evolution | Has the smallest current grammar but postpones the selection contract. | One stable selector namespace and closed values isolate format evolution from other options. | Each added format consumes a new option and expands conflict compatibility. |
| Implementation and test complexity | Smallest implementation but does not meet structured-output selection needs. | One option/value lookup and four accepted shapes create a bounded matrix. | Multiple flags require presence, duplication, and pairwise-conflict coverage. |
| Later destination compatibility | Leaves serialization unresolved rather than separating it from destination. | `--format` selects serialization only and does not imply a destination or file grammar. | Format-specific flags are orthogonal in principle but compete for future option namespace. |
| Solo-maintainer support and documentation cost | Users must be told why implemented canonical structured formats remain inaccessible. | One syntax and one value table provide the smallest complete self-service contract. | Multiple flags and conflict explanations create the largest ongoing surface. |

The one value-bearing selector is selected. Text-only is rejected because it
would leave the already selected JSON and SARIF projections inaccessible and
postpone rather than resolve the required contract. Dedicated flags are
rejected because they consume one option per format and create avoidable
duplicate/conflict, documentation, compatibility, and test obligations.

### Selected command grammar

The accepted public command forms are exactly:

```text
fixtureguard check --config <path>
fixtureguard check --config <path> --format text
fixtureguard check --config <path> --format json
fixtureguard check --config <path> --format sarif
fixtureguard version
```

The executable name above is presentation. The exact argument arrays after the
executable are:

```text
check, --config, <path>
check, --config, <path>, --format, text
check, --config, <path>, --format, json
check, --config, <path>, --format, sarif
version
```

`--config` is required exactly once in the second argument position and is
followed by one exact non-null, nonempty token. That token remains the D017
configuration operand even when it begins with `-` or contains whitespace; it
is not trimmed or reclassified as an option. Shell tokenization is outside the
contract. D017's absolute-unchanged and relative-resolved-once path behavior is
unchanged. No end-of-options marker is added.

`--format` is optional, occurs at most once, and when present is exactly the
fourth argument followed by exactly one value. Its closed values are lowercase
ASCII `text`, `json`, and `sarif`. Omission and `text` both select D019. Tokens
are compared exactly without trimming, case folding, Unicode normalization,
splitting, aliasing, abbreviation, or ambient interpretation. There is no
short option, `--format=<value>` form, dedicated `--text`, `--json`, or
`--sarif` flag, or selector before `--config`.

### Malformed forms and precedence

| Form | Result |
| --- | --- |
| Missing, null, or empty command/argument array or token | Exit `2`, category-only `malformed-usage`. |
| Missing, null, empty, reordered, or duplicated `--config` operand pair | Exit `2`, category-only `malformed-usage`. |
| `--format` without a value, with an empty value, or with an unknown or case-changed value | Exit `2`, category-only `malformed-usage`. |
| `--format=<value>`, a short/alias/dedicated format flag, or a format pair before the configuration pair | Exit `2`, category-only `malformed-usage`. |
| Repeated `--format` with the same or different value, or any extra token | Exit `2`, category-only `malformed-usage`. |
| `version` with `--format` or any other extra token | Exit `2`, category-only `malformed-usage`. |

The complete argument shape and selected format token are validated before
artifact-version, working-directory, clock, path-parser, report, renderer, or
successful-output transport action. A malformed invocation therefore keeps
stdout empty, acquires none of those branch-specific sources or success
operations, constructs one exact D020 category-only `malformed-usage` line,
and routes only its one stderr write/flush attempt through D020 diagnostic
transport. If a shape and format are valid, existing D017–D020 pipeline
precedence applies; a later input, report, renderer, or tool failure is not
reclassified from raw argument text.

### Renderer, exit, and transport mapping

| Selector | Successful stdout payload |
| --- | --- |
| omitted | Exact fresh D019 `fixtureguard.text.v1` bytes. |
| `text` | Exact fresh D019 `fixtureguard.text.v1` bytes. |
| `json` | Exact fresh D016 `fixtureguard.report.v1` canonical JSON bytes. |
| `sarif` | Exact fresh D022 `fixtureguard.sarif.v1` canonical SARIF bytes. |

Every accepted `check` creates the same complete `CanonicalReportV1`. Exit `0`
is derived only when that report is clean; exit `1` is derived only when it has
an unwaived or expired finding. Active-waiver visibility and non-failure remain
unchanged. Format selection does not sort, filter, group, deduplicate,
recompute, reinterpret, or otherwise affect the report or exit.

The selected renderer receives that exact complete report. Its complete byte
array is available before output and is passed unchanged to D020's one stdout
write followed by one flush. The CLI adds no banner, summary, count, color,
ANSI, whitespace, newline conversion, progress, log framing, or byte rewrite.
Ordinary report or renderer failure yields exit `2` with no successful stdout
bytes and one D020 diagnostic attempt.

A failed stdout write or flush supersedes semantic exit `0`/`1`, yields exit
`2`/`tool-failure`, and may expose only the zero-through-full inclusive prefix
of the selected renderer's intended array. Full intended bytes followed by
exit `2` remain failure. D020's no-retry, no-rollback, no-second-write,
no-channel-switch, and following diagnostic-attempt rules are unchanged.
`fixtureguard version` remains isolated and unchanged.

### Privacy, compatibility, and unchanged boundaries

D023 exposes no data beyond D016, D019, and D022. It adds no raw or normalized
match, snippet, candidate length, absolute path, waiver reason/expiry,
configuration or parser value, cause, host, invocation metadata, or
reconstructable derivative. Selection does not become a detector and cannot
downgrade incomplete input to clean or failing success.

The option spelling, closed values, omission/default behavior, position,
case/whitespace rules, duplicate/conflict rules, malformed precedence,
format-to-renderer mapping, stdout channel, exact byte parity, semantic exit
classification, and D020 transport relationship are public compatibility
obligations. Changing any of them, including adding or removing a format,
requires a dedicated decision and explicit compatibility review. A change to
one renderer's accepted semantics or bytes remains governed by that renderer's
visible identity. This decision creates no new CLI identity or migration.

D023 changes no D001–D022 finding, detector, severity, message, coordinate,
fingerprint, waiver, size, report, configuration, filesystem, threat, text,
JSON, diagnostic, Maven, or SARIF contract. The D023 decision itself selected
no Java type, parser, dispatch, facade, planner, transport, channel, launcher,
test, dependency, package, workflow, or external integration. At adoption the
CLI runtime remained the exact D020 text-only implementation; subsequent
bounded CLI work implements D023 classification and direct renderer dispatch.
Focused tests cover lazy branch isolation, strict resource failure vectors,
observable stream failures, exact public/bytecode shape, safe failure and
non-retention boundaries, fatal propagation, and class-name subprocess
version/malformed/check exits and bytes.

At D023's adoption, output destinations, filenames, path grammar beyond D017 configuration input,
overwrite/atomic-write/cleanup/stdout-file coexistence, other future CLI
arguments, nominated or configuration-resolved SARIF facades, Maven format
implementation and Maven JSON/SARIF behavior, workflow/code-scanning
integration, uploads, installed-command delivery, release-version selection,
signing, publication, migration, external/commercial/client/large-corpus
validation, and GA readiness remained outside D023. D024 later selected the
first-GA release/distribution contract and made installed-command delivery
unnecessary for first GA without changing D023.

## D024 — First-GA release and distribution contract

D024 selects the first-GA version identity, supported compatibility boundary,
GitHub Release and Maven Central publication sequence, partial-publication
recovery, supply-chain evidence, credential ownership, repository-visibility
prerequisites, and installed-command disposition below. It preserves D010's
two distribution targets: the shaded CLI JAR through GitHub Releases and the
Maven plugin through Maven Central. It changes no product behavior or existing
D001–D023 contract.

The selected first public version is `1.0.0`. One source commit, one shared
reactor version, one annotated tag, one GitHub Release, and one Maven Central
dependency closure form its indivisible release identity. Central is published
and independently verified before the GitHub Release is published. First GA
requires an audited public repository, an immutable GitHub Release, explicit
GitHub build provenance, Maven Central PGP signatures and checksums, and
reproducibility evidence; it does not require an SBOM or installed-command
delivery. This decision establishes authority only. Release implementation,
credential or namespace provisioning, the visibility audit and visibility
change, repository settings, signing, tagging, attestation, publication,
public-resolution verification, and a GA declaration remain separate later
objectives under human control.

### Decision change evidence

#### Previous decision

D010 selected the eventual first-GA channels as a shaded CLI JAR through
GitHub Releases and the Maven plugin through Maven Central. D001 selected the
`dev.fixtureguard` Maven group and a private development posture. D011 excluded
native binaries, Docker, Gradle, and a product GitHub Action. D012 retained
human review and manual merge. No prior decision selected a first public
version, cross-channel identity, preparation or publication sequence,
partial-publication recovery, signing/checksum/provenance/SBOM profile,
credential lifecycle, public-repository gate, installed-command status, or
release/GA evidence boundary. At D024's adoption the checked-in reactor used
`0.1.0-SNAPSHOT`; repository-local package and Maven-plugin validation was not
release evidence.

#### Proposed change

The change adopted by merging D024 is one shared `1.0.0` identity across the
CLI and Central dependency closure, an unsigned annotated `v1.0.0` source tag,
a `FixtureGuard 1.0.0` immutable GitHub Release, a Central-first public
sequence, and the exact fail-closed state machine below. The selected trust
profile requires Central PGP signatures and platform-mandated checksums,
additional SHA-256 and SHA-512 checksums, two-build reproducibility, an exact
CLI SHA-256 file, GitHub's immutable-release attestation, and an explicit
GitHub build attestation. It defers SBOMs, a separately signed tag, a detached
GitHub-asset signature, and Central Sigstore material. Direct Java use of core
and external use of the parent POM are unsupported. The documented `java -jar`
CLI and Maven goal are sufficient for first GA; no launcher or package-manager
channel is required.

#### Necessity

Release engineering and a credible final-readiness review cannot proceed while
the same apparent version can identify unrelated source, CLI, plugin, or
channel state; while one-channel publication can be mistaken for GA; while
Central's immutable partial-publication recovery is undefined; or while trust,
credential, compatibility, visibility, and launcher obligations remain
ambiguous. Resolving them together prevents a wrong-green release, silent
same-version rebuild, unsupported installation promise, accidental public-data
exposure, or incompatible direct-core commitment.

#### Schedule impact

D024 adds one authority review before separate release-configuration,
credential/namespace, visibility-audit, visibility-change, release-candidate,
publication, public-verification, and final-readiness objectives. The
Central-first sequence deliberately leaves an observable non-GA interval
between Central publication and GitHub publication. A Central inconsistency can
require the documented four-hour observation threshold, Support escalation,
or a later patch release. No GA date is selected.

#### Support and maintenance impact

Maintainers assume one shared semantic-version cadence, immutable public
identity, a documented two-channel state machine, reproducibility and public
verification evidence, Central signing-key and token lifecycle, GitHub
attestation verification, repository-publication audit, and explicit incident
response. Selecting no launcher, no package-manager channel, no supported core
Java API, no SBOM, and no second signing system for the GitHub JAR contains the
solo-maintainer burden. Public partial versions, published key revocations, and
security advisories can nevertheless require permanent support records.

#### Compatibility or migration impact

FixtureGuard has no existing public release, so there is no user or artifact
migration into `1.0.0`. Once public, a version, GAV, tag name, source commit,
asset name, artifact bytes, digest, signature, and provenance statement are
immutable obligations. The exact documented external product surface below is
governed by Semantic Versioning. Java visibility alone creates no supported
library API: `fixtureguard-parent` and `fixtureguard-core` are Central
dependency-closure artifacts, not separately supported consumption surfaces.
This decision performs no version edit, compatibility shim, migration, release,
publication, or deprecation.

#### Required test changes

Later implementation objectives must add credential-free expected-red release
contract tests; exact reactor/version/tag/title/asset/GAV/source-SHA inventory
tests; final-version artifact reproducibility and digest tests; real
sources/Javadoc, signature, and MD5/SHA-1/SHA-256/SHA-512 verification; exact
CLI checksum-file grammar; immutable-release and explicit-attestation
verification; namespace and independently retrieved full-PGP-fingerprint
checks; and state-machine tests for every preparation, validation, public,
duplicate, ambiguous, partial, Support, retry, burned-version, and GA gate.
Tests must reject a private or unaudited irreversible publish, unavailable
attestation capability, a same-version rebuild, a blind retry, a follow-up
Central deployment based only on apparent absence, and a false release or GA
claim. Public download, clean-repository Central resolution, real plugin use,
and final readiness remain later live evidence. Installed-command tests are not
required unless a later decision selects that surface.

#### Required documentation changes

Reconcile D024's selected contract and adoption boundary across this register,
`README.md`, `CODEX.md`, `docs/architecture.md`,
`docs/milestones/first-ga.md`, the ten directly affected documents beneath
`docs/reference/`, and their documentation-consistency and shell guards. The
milestone's conditional launcher evidence is explicitly not applicable to
first GA and is non-blocking. No guide, POM, production source,
workflow, package/privacy/readiness script, release configuration, credential,
repository setting, tag, artifact, launcher, SBOM, attestation, or publication
path is part of this decision change.

### Checked-in facts, assumptions, and decision limits

The following are checked-in facts at D024's adoption:

- The repository is private, has no public FixtureGuard release, and has no
  selected release workflow, Central publication configuration, release
  signing configuration, provisioned release credential, or installed
  launcher.
- The three-module Maven reactor and CLI version resource use
  `0.1.0-SNAPSHOT`. The CLI package stage produces the reproducible shaded JAR
  `fixtureguard-cli-0.1.0-SNAPSHOT.jar` and validates it only locally and in
  hosted CI.
- The Maven plugin has a runtime dependency on `fixtureguard-core`; its parent
  and core therefore must be resolvable with the plugin from Central. The CLI's
  shaded JAR carries core in its own GitHub Release asset and is not a Central
  coordinate.
- D010's two distribution targets and D011's exclusion of Gradle, a product
  GitHub Action, native binaries, and Docker remain effective. No
  package-manager channel can be added implicitly through installed-command
  work.
- Repository-local verification establishes neither namespace ownership,
  signing identity, public artifact availability, public provenance, public
  trust, external adoption, commercial/client validation, large-corpus
  validation, release completion, nor GA readiness.

The candidate analysis is contract reasoning, not user-demand, commercial,
security-certification, or operational-publication evidence. It assumes a solo
human maintainer, the continued availability of D010's two channels, and a
separate later objective for every credential-bearing or public mutation.
Current platform requirements are external constraints rather than authority
to expand FixtureGuard scope. They must be rechecked against current official
sources immediately before release implementation and again before live
publication. A materially changed platform rule requires a bounded authority
review rather than silent adaptation.

### Official platform evidence

The official primary sources below were accessed on 2026-08-03. GitHub's pages
are living service documentation; the GitHub REST release API version reviewed
was `2026-03-10`. Central's pages are living Central Publisher Portal policy and
operation documentation. Where a platform distinguishes a requirement from a
feature or recommendation, D024 preserves that distinction.

| Source | External evidence used by D024 | Classification |
| --- | --- | --- |
| [GitHub About releases](https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases) and [release REST API](https://docs.github.com/en/rest/releases/releases?apiVersion=2026-03-10) | A release is associated with a Git tag and managed through draft/published release state. | Platform behavior; it does not choose FixtureGuard's version, title, order, or GA gate. |
| [GitHub immutable releases](https://docs.github.com/en/code-security/concepts/supply-chain-security/immutable-releases) and [enabling immutable releases](https://docs.github.com/en/code-security/how-tos/secure-your-supply-chain/establish-provenance-and-integrity/prevent-release-changes) | Enabling immutability locks a published release's tag and assets and creates release attestation evidence; the setting applies prospectively. | Optional GitHub capability selected as mandatory FixtureGuard policy. |
| [GitHub artifact attestations](https://docs.github.com/en/actions/how-tos/secure-your-work/use-artifact-attestations/use-artifact-attestations) and [attestation concepts](https://docs.github.com/en/actions/concepts/security/artifact-attestations) | GitHub Actions can create Sigstore-backed provenance tied to workflow, repository, commit, and event; current private/internal eligibility depends on Enterprise Cloud while public repositories are eligible across current plans. | Optional GitHub capability selected for explicit build provenance; not proof that an artifact is secure. |
| [GitHub release-integrity verification](https://docs.github.com/en/code-security/how-tos/secure-your-supply-chain/secure-your-dependencies/verify-release-integrity) | GitHub CLI can verify an immutable release and its uploaded assets; generated source archives are not substitutes for the built-asset evidence. | FixtureGuard verification input, not a release-completion claim. |
| [GitHub repository visibility](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/managing-repository-settings/setting-repository-visibility) | Changing private to public exposes repository content and changes hosted behavior and access consequences. | Human-controlled prerequisite requiring the separate audit below. |
| [Central publishing requirements](https://central.sonatype.org/publish/requirements/) | Non-POM artifacts require corresponding sources and Javadoc archives, although the platform permits placeholder archives; required deployed files need PGP signatures subject to the documented signature/checksum-file exceptions; MD5 and SHA-1 checksums and required POM metadata apply; release versions cannot end in `-SNAPSHOT`. | Mandatory Central requirements. Real sources/Javadocs and SHA-256/SHA-512 are additional FixtureGuard requirements. |
| [Central PGP requirements](https://central.sonatype.org/publish/requirements/gpg/) | The public signing key must be available from a Central-supported keyserver so Central can validate signatures. | Mandatory Central trust prerequisite; D024 adds clean-keyring retrieval, full-fingerprint, backup, and revocation evidence. |
| [Central namespace registration](https://central.sonatype.org/register/namespace/) | A publisher must prove control of the namespace corresponding to its group ID. | Mandatory prerequisite; D024 selects namespace `dev.fixtureguard`, whose ownership is proved through control of `fixtureguard.dev`. |
| [Central Portal Maven publishing](https://central.sonatype.org/publish/publish-portal-maven/) and [Publisher API](https://central.sonatype.org/publish/publish-portal-api/) | User-managed deployments can remain validated before an explicit publish transition; Portal state distinguishes validation, publishing, publication, and failure. | Selected future publication path and fail-closed state input; sample tooling defaults are not FixtureGuard authority. |
| [Central immutability](https://central.sonatype.org/publish/requirements/immutability/) | A published component cannot be modified or removed; a correction uses a new version. | Mandatory recovery constraint. |
| [Central Portal tokens](https://central.sonatype.org/publish/generate-portal-token/) | Portal publication uses a generated user token that must be protected and replaced or revoked through the Portal. | Mandatory credential type for the selected path; D024 adds release-scoped lifecycle policy. |
| [Central Support](https://central.sonatype.org/pages/support/) | Central directs publishers to wait up to four hours for newly published content before raising a publication support request. | The exact upper observation threshold selected below; delay is not proof that a GAV is absent. |

### End-to-end candidate comparison

The four families combine version posture, channel sequence and recovery,
trust, compatibility, repository visibility, and installed-command policy.
They are evaluated against every Issue #132 criterion.

Family A uses `0.1.0`, channel-minimum trust, repository public only for
release, and no installed command.

| Criterion | A — `0.1.0` channel minimum | B — selected `1.0.0` attested/no-SBOM | C — `1.0.0` maximum trust and launcher | D — supported core and package-manager expansion |
| --- | --- | --- | --- | --- |
| Deterministic identity | Shared `0.1.0`, tag, and two channels, but a pre-1.0 identity weakens the first-GA compatibility signal. | One `1.0.0`, source SHA, tag, frozen inventory, and immutable per-artifact digests. | Adds public RC identities, final identity, signed tag, SBOM, and launcher assets that all require binding. | Adds library, package-manager, and platform identities beyond D010. |
| Compatibility | Treats a GA-labelled `0.1.0` as stable by documentation rather than the conventional major-version boundary. | SemVer covers the exact documented product surface; direct core/parent consumption is unsupported. | Same base contract plus launcher installation/update compatibility. | Commits the core Java API and package-manager formula/manifests as supported surfaces. |
| Recovery and wrong-green resistance | Central-first with platform-minimum checks leaves weaker cross-channel and provenance reconciliation. | Explicit reversible/prepared, irreversible/public, partial/indeterminate, Support, burned-version, and GA states fail closed. | More public RC and asset states increase partial combinations despite strong evidence. | Three or more channels and library consumers multiply partial states and rollback ambiguity. |
| Security | Central's required PGP only; ordinary mutable GitHub release and no explicit provenance. | Audited public repository, immutable release, explicit build attestation, Central PGP, SHA-256/SHA-512, and reproducibility. | Adds signed tag, detached CLI signature, SBOM, and broader launcher verification. | Adds third-party package builders and more dependency/API supply-chain boundaries. |
| Credential burden | Central token and PGP key. | Same long-lived identities plus keyless GitHub OIDC and protected visibility/settings actions. | Adds tag/asset signing use, SBOM tooling, and launcher/platform signing decisions. | Adds package-manager accounts, maintainers, or tokens and supported-library release coordination. |
| Ecosystem fit | Maven Central and GitHub fit their consumers, but `0.1.0` is an ambiguous GA signal. | Maven plugin resolves normally from Central; Java users run one cross-platform JAR from GitHub. | Fits security-conscious consumers but a launcher without a selected package channel adds little ecosystem value. | Direct library and package-manager conventions fit more consumers by expanding the product. |
| Self-service usability | Requires `java -jar` and Maven configuration with minimal verification guidance. | Exact asset/checksum/attestation instructions plus normal Maven resolution are bounded and verifiable. | Launcher is easier to invoke but adds installation, update, uninstall, and PATH support. | Package-manager install is convenient where available but fragments instructions across platforms. |
| Platform breadth | Java 21 JAR and Maven remain cross-platform. | Same Java-only breadth without native or shell portability promises. | A thin launcher must define shell and platform coverage or remain incomplete. | Package-manager availability and direct API tooling vary by platform and ecosystem. |
| Reproducibility | Two builds can be required, but no public provenance binds the result. | Two byte-identical final-version builds, frozen digests, and public build attestation bind one candidate. | Reproduces more assets and the SBOM, raising toolchain variability. | Third-party package builds and supported-library metadata add independent reproducibility surfaces. |
| Repository exposure and audit | Makes the repository public late with only a narrow release check. | Requires complete human visibility/privacy audit before public transition and rechecks the exact public state before Central. | Same audit plus more public prerelease and launcher material. | Same audit plus additional package-manager metadata and possibly external repositories. |
| Attestation eligibility | Does not use explicit build attestation. | Requires public visibility before selected public attestation unless private eligibility and later public verification are independently proven. | Uses all selected attestations plus additional signing and SBOM provenance. | Attestation must span third-party rebuilds or clearly disclaim them. |
| PGP lifecycle | Satisfies keyserver publication only. | Adds independent clean-keyring retrieval, full fingerprint, protected offline backup, revocation certificate, rotation, and incident procedure. | Uses PGP more broadly for GitHub assets or tags, increasing exposure and revocation impact. | Adds library consumers and package metadata that depend on the same signing lifecycle. |
| Central partial-publication recovery | Uses Central-first but does not fully specify apparent-missing-GAV recovery. | Four-hour canonical polling, mutation freeze, Support confirmation, no inferred retry, and next-patch recovery. | Same Central rule plus more non-Central assets to reconcile. | Central recovery must also coordinate supported core consumers and extra channel state. |
| Support cost | Small artifact set but ambiguous GA/version and weaker verification cause questions. | One documented JAR, one Maven goal, one state machine, and no installed command contain ongoing cost. | Launcher, public RCs, SBOM, and extra signatures add support procedures. | Supported API evolution and package-manager maintenance dominate ongoing cost. |
| Implementation and validation cost | Lowest, at the expense of trust and compatibility clarity. | Moderate later release tooling with bounded artifacts and deterministic gates. | Highest evidence/tooling cost within D010's channels. | Highest product and integration cost and requires broader decisions. |
| Scope containment | Preserves D010 channels and D011 but underspecifies first-GA trust. | Preserves D010/D011 exactly and selects no product, runtime, or installed surface. | A launcher is within GitHub delivery only if fully bounded, but it adds an unnecessary supported surface. | Changes D010/D011/product and compatibility scope and is not authorized here. |

Family B is selected. Family A is rejected because the first-GA identity and
public trust evidence are weaker without materially reducing Central's
mandatory credential burden. Family C is rejected because public RCs, a
launcher, signed tag, detached GitHub signature, and SBOM add support and
failure surfaces without a first-GA requirement. Family D is rejected because
it would change D010/D011 and convert implementation artifacts into new public
product surfaces.

### Trust-profile comparison

| Criterion | T1 — channel minimum | T2 — selected attested/no-SBOM | T3 — signed-tag/SBOM maximum |
| --- | --- | --- | --- |
| Deterministic identity | Tag, release asset, Central GAVs, required hashes, and PGP identify artifacts but no GitHub build provenance binds them. | Adds frozen SHA-256/SHA-512, reproducibility, immutable tag/assets, automatic release attestation, and explicit build provenance. | Adds signed tag, detached asset signature, and versioned SBOM identity. |
| Compatibility | Does not change the selected product contract, but offers less evidence that observed bytes implement it. | Separates supported product contracts from unsupported Java internals and binds evidence to exact `1.0.0` bytes. | Same compatibility boundary with additional trust-artifact compatibility. |
| Recovery and wrong-green resistance | Central immutability applies, but mutable GitHub state and weaker reconciliation allow more ambiguous evidence. | The closed state machine requires exact public verification and rejects partial, mismatched, or indeterminate state as GA. | More signed/SBOM artifacts create additional mismatch and partial cases to gate. |
| Security | Central PGP and mandatory hashes only; GitHub relies on account and TLS trust. | Adds audited public provenance, keyless GitHub attestation, immutable release, strong checksums, and reproducibility without claiming security certification. | Adds defense-in-depth against signing/platform compromise but also more key use and metadata generation. |
| Credential burden | Central token and PGP key. | Same credentials plus ephemeral GitHub OIDC permissions; no second private signing identity. | Adds tag/asset-signing operations and potentially separate identity/storage policy. |
| Ecosystem fit | Meets Central minimum and ordinary GitHub download expectations. | Central retains expected PGP while GitHub uses its native Sigstore/immutability verification. | Some consumers value SBOM and signed tags, but verification paths fragment. |
| Self-service usability | Maven verifies through Central conventions; CLI users have no selected independent provenance flow. | CLI users verify SHA-256 plus GitHub release/asset and build attestations; Maven users retain standard resolution. | Users must choose among checksum, PGP, tag, provenance, and SBOM verification. |
| Platform breadth | Verification depends on ordinary Maven, PGP, and download tooling. | GitHub CLI provenance plus SHA-256 and Maven/PGP remain cross-platform enough for Java 21 consumers. | Extra signature/SBOM tooling has less uniform availability. |
| Reproducibility | Can compare local builds but publishes no explicit GitHub build claim. | Requires two identical builds and binds their frozen artifacts to public provenance. | Also requires deterministic SBOM generation and more signature-independent comparisons. |
| Repository exposure and attestation | No attestation gate, so public transition can occur without a complete selected audit. | Complete audit and public-capability gate precede attestation and irreversible Central publication. | Same gate, with more public metadata to audit. |
| PGP lifecycle | Central-mandated public-key availability only. | Adds full-fingerprint retrieval, offline backup, revocation certificate, rotation, and incident evidence. | Reuses or expands signing beyond Central and increases compromise consequences. |
| Central recovery | Platform state and immutability apply but the support boundary is not selected. | Exact four-hour poll/freeze/Support/no-retry contract prevents inferred same-version completion. | Same fail-closed Central contract; extra trust artifacts do not make Central rollback possible. |
| Support cost | Low until ambiguous provenance or mutable assets require investigation. | Moderate fixed verification procedure and one PGP lifecycle. | Highest trust-artifact documentation, tooling, and incident-response cost. |
| Implementation and validation cost | Lowest. | Bounded workflow/settings/credential work in later objectives. | Highest because tag signing and deterministic SBOM add tools and expected-red cases. |
| Scope containment | Meets platform minimum but not the selected wrong-green resistance. | Adds evidence only around D010's two channels. | Adds optional trust artifacts without an established first-GA need. |

T2 is selected. Central's PGP signature is the sole required private-key
signature. The GitHub build attestation is keyless platform provenance. A
separately signed tag, detached GitHub JAR signature, SBOM, and Central Sigstore
files are deferred rather than silently promised.

### Selected version, source, and artifact identity

The first public version is exactly `1.0.0` and uses one shared reactor version.
Its complete relationship is:

- Maven/reactor version and successful CLI version token: `1.0.0`.
- Git tag: unsigned annotated `v1.0.0`, created at and permanently identifying
  the sole approved source commit. Its annotation and the GitHub Release title
  are exactly `FixtureGuard 1.0.0`.
- GitHub CLI asset: `fixtureguard-cli-1.0.0.jar`.
- GitHub checksum asset: `fixtureguard-cli-1.0.0.jar.sha256`, containing exactly
  64 lowercase hexadecimal SHA-256 characters, two ASCII spaces, the exact JAR
  basename, and one final LF, with no BOM or other line.
- Central namespace: `dev.fixtureguard`, whose later ownership proof is control
  of `fixtureguard.dev`.
- Central coordinates: `dev.fixtureguard:fixtureguard-parent:1.0.0` as the
  reactor POM, `dev.fixtureguard:fixtureguard-core:1.0.0` with real sources and
  Javadocs, and `dev.fixtureguard:fixtureguard-maven-plugin:1.0.0` with real
  sources and Javadocs. Every Central file required by the selected publisher
  path is part of the frozen inventory.

`fixtureguard-parent` exists in Central only so the child POMs resolve.
`fixtureguard-core` exists there only as the plugin's same-version runtime
dependency. The CLI is excluded from Central. Distinct artifacts naturally
have distinct bytes and digests; cross-channel identity means the exact shared
version, exact source commit, exact frozen per-artifact bytes, and complete
recorded digest inventory, not an assertion that the CLI JAR and Maven plugin
JAR are byte-equal.

Development versions end in `-SNAPSHOT` and are never public first-GA channel
artifacts. The first-GA candidate uses the final `1.0.0` identity while held
non-public; it is not a public prerelease and there is no public `1.0.0-rc.N`.
Any future public prerelease requires separate authorization, one matching
prerelease version across both channels, and GitHub prerelease status. After a
public release, development advances to an appropriate later snapshot.

No public version is overwritten, deleted as rollback, silently rebuilt,
re-signed with different bytes, or retagged. A compatible defect correction
uses the next patch version. A backward-compatible product addition uses the
next minor version. An incompatible change to the supported surface uses the
next major version. A failed or indeterminate public version is burned even if
neither channel ever described it as GA.

### Semantic Versioning and supported compatibility boundary

Semantic Versioning covers exactly the documented external FixtureGuard
product contract:

- CLI argument grammar, successful version line, exit classification,
  stdout/stderr bytes and channels, diagnostic grammar/mapping, and transport
  behavior;
- configuration and waiver grammar and semantics, input selection, detector
  inventory and defaults, filesystem and D018 threat boundary, and the rule
  that only a complete scan can be clean or finding-bearing success;
- finding coordinate, severity, category message, canonical order and
  multiplicity, safe fingerprint, and waiver-state semantics;
- the exact `fixtureguard.report.v1`, `fixtureguard.text.v1`, and
  `fixtureguard.sarif.v1` semantic and byte contracts; and
- the Maven plugin goal, parameter and configuration mapping, supported direct
  and lifecycle invocation, logging, complete-result, and failure/error
  contracts.

A major release may make an incompatible change to that surface. A minor
release may add backward-compatible documented behavior while preserving every
existing contract. A patch release may correct implementation defects without
changing the selected contract; restoring runtime behavior to already adopted
authority is patch-compatible. Deprecated behavior, if ever selected, remains
supported until a later major version unless a dedicated security decision
establishes a narrower exception.

Java public visibility is not a supported Java library API. Direct use of any
`fixtureguard-core` package, class, constructor, method, field, or module is
unsupported and carries no source, binary, or behavioral compatibility promise.
Using `fixtureguard-parent` as another project's parent is unsupported. Direct
Java use of CLI implementation classes or Maven Mojo/supporting implementation
classes is likewise unsupported; the CLI process and documented Maven goal are
the supported adapters. The parent/core GAVs, POMs, filenames, and published
bytes are nevertheless immutable release identities because Central resolves
them as the plugin dependency closure.

### Repository visibility and privacy gate

The repository is private at D024 adoption. Before any visibility change, a
separate explicitly authorized, human-controlled audit must inspect the exact
hosted state that would become public, including:

- every branch, tag, ref, reachable commit, tree and blob, commit message,
  author identity, and other Git metadata;
- open and closed issues and pull requests, comments, reviews, attachments,
  events, labels, milestones, and associated metadata;
- Actions workflows and the complete run history, logs, summaries, artifacts,
  caches or other retained downloadable material and exposed metadata;
- existing releases and assets, tags, discussions, wiki, projects, Pages,
  packages, deployments, environments, forks, repository description, topics,
  homepage and social metadata, and every other enabled public-facing surface;
  and
- credentials, tokens, keys, private identifiers or paths, fixture/control
  content, sensitive logs or causes, and any other material unsuitable for
  publication.

A failed or indeterminate audit stops before visibility changes. Any history
rewrite, hosted-record removal, credential response, or other remediation is a
separate authorized objective followed by a complete re-audit. A human then
changes `AlloysP/fixtureguard` to public and verifies the resulting visibility
and protections in a later objective. D024 does not itself change visibility.

The repository must be public before the first public GitHub Release. The
selected explicit public build attestation is generated after the repository
becomes public unless execution independently proves private-repository
attestation eligibility, exact-candidate provenance, and later public
retrievability and verification. That exception does not waive the requirement
that the repository become public before the GitHub Release.

The irreversible Central publish transition is forbidden unless all of the
following are affirmatively established for the frozen candidate and exact
hosted state:

- repository visibility is `PUBLIC`;
- the complete human visibility/privacy audit passed;
- immutable releases are enabled and verified to apply to the future release;
  and
- explicit artifact-attestation capability and verification have been proven.

Unavailable, stale, contradictory, or inferred evidence fails this gate. The
release stops before Central publication rather than weakening, postponing, or
assuming any prerequisite.

### Selected distribution and installed-command status

D010's two channels remain exact. The self-contained Java 21 CLI JAR is
downloaded from its GitHub Release and invoked through documented
`java -jar fixtureguard-cli-1.0.0.jar` usage. The Maven plugin and only its
parent/core dependency closure resolve from Central. A package manager,
installer, shell launcher, native executable, Docker image, Gradle plugin,
product GitHub Action, or third channel is not part of first GA.

Installed-command delivery is unnecessary for first GA and is deferred to a
possible post-GA decision. The milestone's conditional launcher evidence is
not applicable to first GA and is non-blocking. An
installed command must not be implied by examples, an asset name, the launch
class, or an executable bit.

### Checksums, signing, provenance, and credentials

Central-mandated MD5 and SHA-1 checksums are retained exactly as platform
requirements. SHA-256 and SHA-512 for every Central artifact are additional
FixtureGuard-selected requirements. Central-mandated PGP signatures, including
the documented signature/checksum-file exceptions, required POM metadata, and
required sources/Javadoc archives are retained. FixtureGuard additionally
requires real sources and Javadocs: a placeholder or empty sources/Javadoc
archive is a validation failure. The SHA-256 CLI checksum
file, two-build reproducibility, immutable GitHub Release, automatic immutable-
release attestation, and explicit build attestation are FixtureGuard-selected
requirements. No requirement is reclassified merely because selected tooling
can generate it automatically.

One exact Central PGP public key must be distributed to at least one
then-current Central-supported keyserver before publication. A release check
must independently retrieve it from the recorded server into a clean keyring,
derive its normalized full public fingerprint, and require equality with the
selected signing identity. Release evidence records that full fingerprint,
never a short key ID. Keyserver upload without independent retrieval is not
sufficient.

The human maintainer owns the Central account, namespace, Portal token, PGP
identity, GitHub environment approvals, and incident decisions. The PGP private
key is never checked in, attached to an issue/PR, logged, placed in an artifact,
or retained in a build workspace. A protected encrypted offline backup and a
separately protected revocation certificate are created and verified before
release. Any operational signing copy and its passphrase are separately
protected and exposed only transiently to a later human-approved release
environment. The Central Portal token is least-privilege, release-scoped,
expiring where supported, stored only in a protected release environment, and
revoked after the release. GitHub provenance uses a job-scoped token with only
the later workflow's required `contents`, `id-token`, and `attestations`
permissions; it creates no second private signing key.

Rotation or suspected compromise requires this sequence:

1. halt signing and every publication mutation;
2. revoke or replace affected GitHub or Central credentials;
3. publish the PGP revocation through supported keyservers and independently
   verify its retrieval;
4. audit pending deployments, public GAVs, tags, releases, assets, attestations,
   and frozen digests;
5. publish a privacy-safe advisory when public trust can be affected;
6. provision, back up, distribute, and independently verify a replacement key
   only through a separate explicitly authorized objective; and
7. use a new release version rather than replacing or re-signing existing
   public bytes.

No SBOM is required for first GA. SPDX/CycloneDX selection and SBOM generation,
publication, attestation, accuracy, and compatibility remain deferred. Central
Sigstore files, a separately signed Git tag, and a detached GitHub-asset PGP
signature are also deferred. These deferrals do not weaken Central's mandatory
PGP signatures or either selected GitHub attestation.

### Preparation and publication state machine

The two channels are not atomic. State is explicit, monotonic after a public
transition, and never inferred from one successful command, API response,
webhook, UI, mirror, or local resolver.

| State | Exact evidence and permitted transition |
| --- | --- |
| `UNPREPARED` | The checked-in default remains `0.1.0-SNAPSHOT`. Credential-free local tooling can explicitly build and validate exact `1.0.0` candidate artifacts from actual reactor products, including the separated Central Maven-layout archive and GitHub CLI pair with synthetic signature evidence, but this makes no visibility, public-capability, candidate-freeze, credential, real-key, hosted-channel, external-validation, release, or GA transition. |
| `VISIBILITY_AUDIT_PASSED` | A human approves the complete audit for the exact hosted state. Failure or later material change returns to a new audit; it does not permit visibility mutation. |
| `PUBLIC_CAPABILITY_VERIFIED` | A separate human action makes the repository public, verifies the exposed state, confirms immutable releases are enabled prospectively, and proves explicit attestation creation and verification capability. |
| `CANDIDATE_FROZEN` | From one approved source SHA with final version `1.0.0`, two clean controlled builds produce byte-identical intended artifacts. Exact names, sizes, SHA-256/SHA-512 digests, Central signatures/checksums, source SHA, tool versions, and public build attestation are frozen and verified before publication credentials are used. |
| `BOTH_CHANNELS_PREPARED` | One complete unpublished GitHub draft targets exact `v1.0.0` and contains the frozen CLI JAR and checksum asset. One Central Publisher Portal Maven deployment uses user-managed publication (`USER_MANAGED`/`autoPublish=false`) and contains the exact parent/core/plugin closure. Nothing is publicly described as GA. |
| `CENTRAL_VALIDATED` | Central reports exact `VALIDATED`. Validate the complete GAV/file inventory, metadata, sources/Javadocs, PGP key retrieval and full fingerprint, signatures, mandatory MD5/SHA-1, selected SHA-256/SHA-512, reproducibility bindings, GitHub draft inventory, and source/digest equality. Recheck the public/audit/immutability/attestation gate immediately before publish. A validation failure remains reversible and can be dropped and rebuilt only while nothing is public. |
| `CENTRAL_PUBLISHING` | One explicit Central publish request has been accepted. Treat this transition as irreversible: no duplicate request, drop, rebuild, alternate deployment, or GitHub publication follows an ambiguous response until state is reconciled. |
| `CENTRAL_PUBLISHED_RESOLUTION_PENDING` | Portal state is exact `PUBLISHED`, but complete public availability is not yet proven. Poll canonical Central resolution conservatively for at most the documented four-hour support threshold. This is a visible non-GA partial/indeterminate state. |
| `CENTRAL_PUBLIC_VERIFIED` | From a clean Maven repository, canonical Central resolves the exact parent/core/plugin GAV closure and every expected POM, binary, sources JAR, Javadoc JAR, PGP signature, MD5, SHA-1, SHA-256, and SHA-512. Verify all frozen-candidate digests and a real plugin invocation. Only then may GitHub publication start. |
| `GITHUB_PUBLISHING` | Publish the already complete draft once as an immutable, non-prerelease `FixtureGuard 1.0.0` release. On an ambiguous response, reconcile exact release/tag/asset state before the single permitted retry. |
| `BOTH_CHANNELS_PUBLIC_VERIFIED` | Verify immutable release state, tag/source SHA, release title, complete asset inventory, CLI JAR digest, exact checksum file, automatic release attestation, explicit build attestation, public download, and external-classpath-free execution. Central remains independently verified. |
| `GA_ELIGIBLE` | A separate human final-readiness review may direct users to both channels and declare first GA only when every prior state and evidence stage passes. It creates no commercial, client, demand, large-corpus, or general security claim. |

An idempotent rerun first reads authoritative channel state and compares the
exact version, source SHA, tag, filenames/GAVs, bytes, digests, signatures, and
attestations. An identical already-complete observation is a no-op success. A
mismatch, ambiguous identity, incomplete evidence, unexpected public object,
or same-version different byte is a hard stop, not a repair opportunity.

Before either channel is public, a failed candidate can be explicitly
abandoned: drop only a Central `VALIDATED` or `FAILED` deployment, discard only
an unpublished GitHub draft, create new candidate bytes, and repeat every gate.
Candidate replacement is forbidden after Central enters `PUBLISHING` or any
public identity exists.

After Central is fully verified, one GitHub publish request is made. One
automatic retry is permitted only after reading authoritative state and proving
that no release was published and the unchanged complete draft and frozen bytes
remain exact. Any further attempt needs explicit human authorization. A
published-GitHub/Central-incomplete state is structurally prevented by the
sequence; if an external or unauthorized action creates it, it is non-GA,
immutable, and subject to the same burned-version rule.

### Fail-closed Central partial-publication recovery

After a deployment reaches `PUBLISHED`, poll canonical Central resolution
conservatively for up to the documented four-hour support threshold. Polling
must avoid cache-derived success, high-rate requests, and any mutation. Portal
`PUBLISHED`, a webhook, search result, mirror, or one local resolution is not
complete-publication evidence.

If any expected coordinate, artifact, POM, sources JAR, Javadoc JAR, PGP
signature, MD5, SHA-1, SHA-256, or SHA-512 remains unavailable or inconsistent
after that threshold:

- freeze all further publication mutations;
- preserve the Central deployment ID;
- contact Central Support with that deployment ID and privacy-safe structural
  evidence only; and
- do not upload another deployment for the same version merely because a
  coordinate or file appears missing.

A follow-up deployment containing allegedly absent GAVs is allowed only
through a separate explicitly authorized, human-controlled action after
written Central Support confirmation that those exact GAVs were not published
and that a new deployment containing them will not conflict with Central
immutability. Before that later action, humans must review the written
confirmation, exact proposed GAV inventory, unchanged frozen-candidate digests,
and explicit authorization. D024 does not itself authorize or perform the
follow-up deployment.

Without that written confirmation, the version is a visible non-GA
partial/indeterminate publication. Freeze it permanently and recover through
the next patch version. A timeout, missing search result, delayed mirror,
absent webhook, Portal/UI discrepancy, or local resolution failure is never
sufficient evidence that a GAV was not published. Support contact alone does
not complete publication, authorize mutation, or make the version GA.

Any public digest, signature, source, coordinate, tag, asset, or provenance
mismatch; conflicting GAV; second incomplete recovery; irrecoverable channel
failure; or inability to establish immutable public state burns the version.
Never delete a public GitHub Release as rollback, reuse its tag, overwrite a
Central GAV, silently rebuild under the same version, substitute an artifact,
or claim atomic cross-channel rollback. Recovery uses the next patch version
and repeats the complete state machine.

### Evidence stages, privacy, and final GA boundary

Evidence remains separated so that an earlier green stage cannot satisfy a
later one:

1. Repository-local evidence proves current tests, deterministic package
   construction, documentation consistency, privacy guards, and fail-closed
   readiness behavior. It proves no release state.
2. Visibility/privacy-audit evidence records a human pass for the exact hosted
   state. It does not itself make the repository public or prove an artifact.
3. Public-capability evidence proves exact visibility, prospective immutable
   releases, and attestation creation/verification capability.
4. Release-candidate evidence binds the final version, source SHA, reproducible
   frozen bytes, digests, signatures, names/GAVs, PGP fingerprint, and draft or
   validated inventories without claiming public availability.
5. Channel-publication evidence records each irreversible state separately;
   one channel never stands for both.
6. Public-resolution/trust evidence independently downloads or resolves exact
   public objects and verifies their digests, signatures, attestations,
   dependency closure, and runtime use.
7. Installed-command evidence is not applicable to first GA and cannot become
   an implied gate.
8. Final first-GA evidence is a separate human review over both verified
   channels and all retained prerequisites. It does not prove commercial,
   client, demand, external-corpus, or general security readiness.

Release evidence may retain only public or structural values needed for
verification: version, tag, source commit, public coordinate or asset name,
public digest, normalized full public PGP fingerprint, deployment/release
identifier, platform state, source identity, access/verification time, and
fixed category-only result. It must not retain credentials, private keys,
revocation-certificate contents, tokens, private paths or host/user identity,
raw logs, environment values, fixture/control content, raw or normalized
matches, snippets, waiver reasons, sensitive causes, or reconstructable
derivatives. A Support request uses the deployment ID and privacy-safe
structural missing/inconsistent-file categories, not sensitive build output.

D024 changes no report, diagnostic, finding, fingerprint, waiver, configuration,
SARIF driver, canonical byte, CLI grammar, Maven runtime, or package bytes.
Version, release, signing, provenance, visibility, and publication evidence
must never be projected into a FixtureGuard report or diagnostic. This decision
creates no POM, workflow, credential, environment, tag, release, repository
setting, artifact, key, signature, checksum, SBOM, attestation, Support request,
launcher, publication, migration, or GA declaration.

## D025 — Audited public release repository topology

D025 is the dedicated first-GA release-topology decision selected after the
Issue #145 decision analysis and feasibility review. It supersedes only D024's
clauses that require `AlloysP/fixtureguard` itself to become public or to be the
public source, tag, GitHub Release, attestation, or Central SCM repository.
D024's first public version, supported compatibility surface, two-channel
sequence, trust profile, credentials, reproducibility, immutability,
partial-publication recovery, burned-version rule, evidence separation, and
human final-readiness gate remain in force.

### Decision change evidence

#### Previous decision

D024 assumes one repository serves both as the private development history and,
after a complete visibility/privacy audit, as the public source repository. Its
visibility state machine requires that repository to become public before
Central publication and the GitHub Release. Issues #136 and #139 attempted the
required complete audit for `AlloysP/fixtureguard`. Both remained
`INDETERMINATE`: no unsafe item was confirmed, but historical Actions material,
deleted or minimized hosted material, complete Git-object and metadata closure,
and other hosted surfaces could not be established completely. Under D024,
that uncertainty blocks public visibility and publication; it is not a `PASS`.

#### Proposed change

The selected topology permanently separates the roles:

- `AlloysP/fixtureguard` remains the private development repository and
  authority history.
- `AlloysP/fixtureguard-release` is the exact selected future public
  release-source repository and, after separately authorized creation,
  deterministic source export, complete audit, and public-capability proof,
  becomes the sole public source, tag, GitHub Release, immutable-release,
  attestation, source-link, and Central SCM identity for first GA.

The release repository must begin as a new empty hosted state. It is not a fork,
mirror, transfer, or Git-history copy and receives no hosted-record migration.
One deterministic allowlisted export from a human-approved private development
state supplies the complete public source tree. The exact resulting public
commit is the sole D024 source commit from which both the GitHub CLI artifacts
and the Central parent/core/plugin closure are built and reproduced.

This decision and its exact fail-closed documentation guard are one combined
known-base change. The guard binds the selected topology and retained D024
boundaries to this exact three-file candidate without trusting a PR number,
branch name, mutable metadata, or unknown future commit.

#### Necessity

Repeating the same audit against the existing private hosted history cannot
establish a complete result while required evidence is unavailable. Treating
that absence as safety would weaken D024 and create a wrong green. Destructive
cleanup or history rewriting cannot prove that unknown hosted state was safe
and would add irreversible provenance and recovery risk. A new, deliberately
empty, independently auditable release-source repository preserves the private
history boundary while retaining a defensible public-source and two-channel
release path.

A separate guard-first sequence is not supportable: a later genuine depth-one
PR merge checkout exposes an unknown future first-parent name without the
authenticating object needed to prove it. Combining the authority and guard
against one exact known base avoids accepting that unauthenticated parent while
preserving fail-closed full-history and shallow provenance checks.

#### Schedule impact

D025 replaces the failed guard-first sequence with one combined three-file
decision-and-guard change before D024's existing visibility,
public-capability, candidate-freeze, credential, and publication stages. Later
separate objectives must define and validate the export, create the empty
repository, review the exported source and licensing, perform the complete
hosted-state audit, and prove public capability. No release date or GA date is
selected. D025 Candidate 1—keep the development repository private and block
publication—remains the live posture until every later stage passes.

#### Support and maintenance impact

The selected topology adds two permanent repository roles, deterministic export
and provenance procedures, public-source drift prevention, wrong-remote and
hidden-ref controls, and recurring audit discipline. It gives external
reviewers less development-history transparency than open development and
requires clear self-service documentation that the public repository is the
audited release source rather than the development history. This moderate
ongoing burden is lower and more reversible than destructive cleanup and more
privacy-defensible than accepting unbounded audit gaps. No hosted service or
third distribution channel is added.

#### Compatibility or migration impact

FixtureGuard has no public release, public tag, Central GAV, or supported public
repository identity, so no user or artifact migration occurs. The Maven group,
GAV inventory, first public version, CLI asset identity, supported product
surface, and Central-first sequence remain unchanged. `AlloysP/fixtureguard`
does not transfer, mirror, or migrate. Once public, the release repository,
public commit, tag, artifacts, attestations, SCM metadata, and append-only
history become immutable release obligations under D024/D025. A topology change
after publication requires a later dedicated decision and cannot rewrite an
existing public version.

#### Required test changes

This decision adds no runtime test. Its repository guard must accept the exact
pre-D025 main state and only the exact clean candidate in explicit non-shallow
full history and genuine depth-one PR merge states. Expected-red evidence must
independently reject D025 content or status drift, either incidental authority
edit, unauthorized path/type/mode/index/blob/tree/content or excluded-tree
change, content-digest or provenance mismatch, invalid ancestry or raw-parent
topology, incomplete or mixed shallow evidence, failed provenance probes,
guard self-satisfaction, and weakening or bypass of the Issue #107, #109,
#112, or #122 protections. The complete CI-equivalent validation remains
required.

Later implementation and release objectives must add deterministic evidence
that:

- the export consumes one exact human-approved private source state and a closed
  allowlist, rejects every unallowlisted or ambiguous path, and emits only
  privacy-safe structural provenance;
- the exported tree contains no `.git` directory, hidden ref, imported commit
  history, or migrated GitHub-hosted record;
- the public source tree contains the complete corresponding Apache-2.0 source,
  applicable notices and attribution, build inputs, and user documentation and
  builds the exact GitHub and Central artifacts without private-repository
  access;
- wrong remote, wrong repository identity, imported history, unexpected hosted
  object, hidden ref, tree mismatch, provenance mismatch, dual-repository drift,
  and same-version mismatch fail before credentials or publication;
- the complete human visibility/privacy audit covers every ref, object, and
  hosted surface in the exact release repository state and treats missing or
  indeterminate evidence as blocking;
- the exact public release commit, tag, GitHub Release, assets, immutable
  release evidence, explicit build attestation, source links, and Central SCM
  metadata agree; and
- future public history is append-only and later exports cannot force-push,
  replace public source, reuse tags, or rebuild a public version.

This authority-and-guard change adds no Java, runtime test, fixture, workflow,
POM, repository, credential, or hosted evidence. Existing repository-local
candidate checks do not satisfy D025 and do not advance a release state.

#### Required documentation changes

This decision changes exactly `docs/decisions.md`,
`docs/milestones/first-ga.md`, and `scripts/docs-check.sh`. The register selects
the durable topology and precise override; the milestone records the
corresponding first-GA cut line and later required evidence; and the guard
binds that exact clean candidate while preserving all historical protections.
No other authority, reference, navigation, guide, implementation, build,
workflow, release, migration, or repository-setting path is changed by this
change adopting D025.

### Selected permanent repository roles

#### Private development repository

`AlloysP/fixtureguard` remains private indefinitely unless a later dedicated
decision explicitly replaces this rule. It remains the repository for product
authority, implementation history, issues, pull requests, development CI, and
private development collaboration. Its visibility/privacy audit remains
`INDETERMINATE`; no audit result or public capability from
`AlloysP/fixtureguard-release` converts it to `PASS` or authorizes exposing any
of its Git or hosted history.

The private repository may be the input to the future deterministic export only
through one exact human-approved source state. It is never the public build
source, public SCM URL, release tag location, GitHub Release location,
attestation repository identity, or substitute for the public source commit.
Its unresolved hosted evidence remains an internal privacy and credential risk
that cannot be described as remediated by D025.

#### Public release-source repository

`AlloysP/fixtureguard-release` is the selected exact public release-repository
identity. This decision neither checks name availability nor creates it. A later
human-controlled objective must create it initially as a new empty private
hosted state with no imported Git or GitHub history. Only after the selected
source export, complete source/licensing review, and complete hosted-state
audit may another separately authorized human action make it public and then
verify the exact public state, prospective immutable releases, and explicit
attestation capability required for public-capability proof.

The public repository is a complete source repository, not a binary-only shell.
It must contain the exact source, Apache-2.0 license, applicable notices and
attribution, build inputs, and user documentation corresponding to the public
commit and must support an independent clean build without access to
`AlloysP/fixtureguard`.

### No-import and no-migration boundary

The release repository must not be created by fork, mirror, transfer, clone with
history, filtered-history import, bundle import, or another operation that
carries private Git objects or metadata. The export must not copy `.git`, refs,
commits, trees outside the selected public tree, commit or tag signatures,
private branches, tags, notes, stashes, reflogs, LFS history, submodule history,
or other hidden Git state.

No issue, pull request, description, comment, review, inline thread,
attachment, event, label, milestone, project, discussion, wiki, Actions run,
log, summary, annotation, artifact, cache, release, asset, package, deployment,
environment, Pages state, security record, social metadata, or other hosted
record migrates from `AlloysP/fixtureguard`. Required public documentation is
created from the reviewed allowlisted source tree rather than copied through a
hosted-history migration.

An observed imported object, unexpected ref, hosted record, or repository
relationship is a hard stop. It requires abandonment or a separately authorized
remediation followed by a complete fresh audit; it cannot be accepted as an
incidental migration.

### Deterministic allowlisted export and provenance

One future authority-compliant export must:

1. bind to one exact human-approved private source commit and verify that
   source before reading;
2. use a closed, reviewable repository-relative allowlist for every exported
   source, license, notice, build, and documentation path;
3. fail on an unallowlisted tracked path, missing required path, nonregular or
   unsafe entry, ambiguous source state, source mutation, or destination state
   that is not the expected empty release repository;
4. copy no Git or hosted-history data and retain no raw private content outside
   the selected public tree;
5. produce a deterministic public tree and a privacy-safe structural provenance
   record binding the approved private source state, export-contract identity,
   exported-tree digest, and resulting public commit; and
6. prove that the public tree independently builds and reproduces every selected
   first-GA artifact without access to the private repository.

A private source SHA may be disclosed only after explicit privacy review and is
not itself the public source identity. The public commit, public tree digest,
and public artifact digests are the external trust anchors. Provenance must not
expose private paths, host or user identity, environment values, credentials,
raw logs, fixture or control content, raw or normalized matches, snippets,
waiver reasons, sensitive causes, or reconstructable derivatives.

### Sole public source and cross-channel identity

The exact release-repository commit is the sole approved D024 public source
commit. The unsigned annotated `v1.0.0` tag, `FixtureGuard 1.0.0` GitHub Release,
CLI JAR and checksum asset, immutable-release evidence, explicit build
attestation, generated source links, Central POM project/SCM metadata, and all
public verification instructions must identify `AlloysP/fixtureguard-release`
and that exact commit.

Both channel artifact sets must be built and reproduced from that public commit.
A build from the private repository, a private-origin commit, a different public
commit with equal files, a generated GitHub source archive alone, or a binary
copied without an independent public-tree build does not satisfy candidate
freeze or public provenance. Source-tree equality does not replace exact commit,
repository, artifact, digest, signature, and attestation identity.

### Visibility, audit, and public-capability gate

The complete D024 visibility/privacy audit applies to the exact hosted state of
`AlloysP/fixtureguard-release` that would become public. It includes every Git
ref and reachable object plus all enabled, empty, disabled, historical, and
public-facing hosted surfaces. A newly empty history narrows the inventory but
does not waive complete enumeration or human content review.

`PASS` requires complete evidence, zero unresolved `FAIL` or `INDETERMINATE`
items, stable post-comment reconciliation, and explicit human approval for the
exact release-repository state. Missing, expired, inaccessible, sampled,
truncated, contradictory, inferred, or unreviewed evidence blocks the state.
The private repository's audit is irrelevant to this `PASS` except that its
history must be proved absent from the release repository.

The later public-capability objective applies only to the release repository.
It must verify the exact public state, prospective immutable releases, and
explicit attestation creation, retrieval, and verification. Neither a passing
audit nor public capability authorizes Central publication by itself; every
remaining D024 prerequisite remains required.

### D024 state-machine override

D025 changes the repository operand of the relevant D024 states without
weakening their evidence:

- `UNPREPARED` is the initial and fail-closed state. Local candidate assembly
  in `AlloysP/fixtureguard` creates no export, public source, audit, capability,
  candidate-freeze, or hosted-channel state and cannot transition it.
- `VISIBILITY_AUDIT_PASSED` means a human-approved complete audit of the exact
  `AlloysP/fixtureguard-release` hosted state. It does not authorize visibility
  mutation and says nothing about the private repository's audit status.
- `PUBLIC_CAPABILITY_VERIFIED` means a separate human action made the exact
  release repository public and verified its exposed state, prospective
  immutability, and explicit attestation capability.
- `CANDIDATE_FROZEN` requires two byte-identical controlled builds from the
  exact public release-repository commit and binds all source, artifact,
  digest, signature, metadata, and attestation evidence to it.
- Every later D024 state retains its exact Central-first order, irreversible
  boundaries, reconciliation, retry, partial-publication, Support, burned-
  version, public-verification, and final-readiness rules, with GitHub source,
  tag, draft, release, assets, and attestations located only in the release
  repository.

The irreversible Central publish transition remains forbidden unless the
release repository is `PUBLIC`, its complete human audit passed, immutable
releases are prospectively enabled and verified, and explicit build-attestation
capability and verification have been proven for the frozen public candidate.
Private-repository evidence cannot satisfy or substitute for any prerequisite.

### Append-only public history and identity hard stops

Before public visibility, a defective release repository or export may be
abandoned only through a separately authorized human-controlled objective and
then recreated and completely re-audited. Once public, its history is
append-only: no force-push, history rewrite, public commit replacement, tag
reuse, release deletion as rollback, asset replacement, or same-version source
or artifact rebuild is permitted.

A wrong remote, wrong owner/name, unexpected fork or network relationship,
hidden or imported ref, unexpected Git object, source-tree mismatch, missing
required source, export-manifest mismatch, public/private source ambiguity,
Central SCM mismatch, tag/commit mismatch, attestation mismatch,
dual-repository drift, or same-version different byte is a hard stop. It is not
a repair opportunity within a release run. After a public transition, the
applicable D024 burned-version and next-patch recovery rule governs.

Future release-source updates require a new deterministic export from one exact
approved private source state, complete review of the exported delta and
public-hosted consequences, and the applicable audit or recheck before any
irreversible transition. The public repository never becomes a bidirectional
mirror or a development-write destination.

### Human control, privacy, and adoption boundary

The human maintainer alone selects and accepts the export/provenance model,
creates the release repository, approves its source and licensing review,
approves any audit `PASS`, changes visibility or settings, provisions or uses
credentials, authorizes signing and publication, responds to incidents, and
makes any final GA declaration. Automation or agent work cannot infer risk
acceptance from this decision.

This decision itself created no branch outside its decision PR, public
repository, export, workflow, setting, credential, namespace proof, DNS record,
key, signature, tag, release, asset, attestation, Central deployment,
publication, external-validation result, or GA state. Issue #152 reconciliation
and D028's later selection of Issue #149 Candidate 1 occurred separately;
neither event advances a D024/D025 release gate or establishes release,
publication, readiness, audit `PASS`, or GA evidence.

### Unchanged product and release boundaries

D025 changes no D001–D023 product, module, Java, CLI, configuration, detector,
finding, fingerprint, waiver, report, text, SARIF, Maven, threat, privacy, or
wrong-green contract. It changes no D024 first version, GAV, asset, checksum,
signing, attestation, SemVer, channel order, partial-publication recovery,
credential ownership, installed-command, or final-readiness rule except the
explicit repository-role and public-source topology above.

No third distribution channel, hosted FixtureGuard service, supported core Java
API, launcher, SBOM, signed tag, detached GitHub-asset signature, or product
GitHub Action is selected. Any incompatible topology or release-identity change
requires another dedicated decision PR.

## D026 — Incident-specific recovery-signing trust root

D026 is the adopted authority for the narrowly bounded Issue #152
recovery/provenance question below. It supersedes only D025's premise that the
required genuine depth-one recovery representation cannot authenticate a
future candidate when the prior authenticating repository object is
unavailable. It preserves D025's combined known-base decision-and-guard
delivery topology and every other D024/D025 product, release, repository,
privacy, evidence, credential, and human-control boundary.

D026 selected no recovery-signing implementation. At D026's adoption cut line,
Issue #152 remained open, blocked, and unreconciled pending a later separate
objective based on this merged authority. D027 and the completed Issue #152
recovery/reconciliation lifecycle below record the subsequent state.

### Decision change evidence

#### Previous decision

D025 is the preceding checked-in authority. It supersedes only D024's public
repository topology and retains D024's first public version, compatibility
surface, Central-first two-channel sequence, release trust and signing,
credential ownership, reproducibility, immutability, partial-publication
recovery, burned-version rule, evidence separation, and human final-readiness
gate.

For Issue #152 recovery provenance, D025 rejects a separate guard-first
sequence because a later genuine depth-one pull-request merge checkout can
expose an unknown future first-parent name without the authenticating object
needed to prove it. D025 therefore combines authority and its fail-closed guard
against one exact known base. Before D026, no independently anchored recovery
trust root existed for the case in which that prior authenticating object is
unavailable. Issue #152 remained blocked and unreconciled.

#### Proposed change

The change adopted by merging D026 is one narrow supersession of that Issue
#152 genuine-depth-one recovery/provenance premise only. When the prior
authenticating repository object is unavailable in the required genuine
depth-one recovery representation, a later Issue #152 recovery may rely on an
incident-specific, human-controlled asymmetric recovery-signing root whose
trusted public-key identity is independently anchored outside the mutable
recovery candidate.

The mutable recovery candidate cannot establish, replace, or authenticate its
own trusted signing-key identity. A candidate-contained signature, hash,
digest, public key, key fingerprint, verifier, source/tree relationship, guard
expectation, or equivalent material is not an independent root of trust merely
because it is internally consistent. Mutable branch names, pull-request
numbers, labels, comments, issue metadata, and similar hosted metadata are not
authority. Missing, unavailable, contradictory, ambiguous, unauthenticated,
substituted, or indeterminate recovery trust evidence fails closed.

The independent authentication event for adoption of D026 itself is separate
from that future recovery root: human review of one exact frozen D026 candidate
Git identity followed only by an exact-head-guarded manual GitHub Squash and
merge. Candidate-local guard and CI results are structural evidence only and
provide no adoption authentication or authority.

#### Necessity

Supplied incident analysis established that a mutable Issue #152 candidate
could self-satisfy after a harmless guard change and recomputation of an
expectation stored inside that same candidate. Repository-contained hashes,
digests, signatures, keys, fingerprints, verifiers, Git object relationships,
and guard expectations can all be replaced into another internally consistent
candidate; rearranging them does not create an independent trust root.

Issue #152 therefore cannot proceed by inventing a repository-only provenance
contract. D026 selects an independently anchored future recovery root while
retaining the combined three-file authority/guard delivery required by D025.
The separate bootstrap question for this decision is resolved by exact frozen-
identity human review and exact-head-guarded manual squash merge, not by
claiming that the candidate guard authenticates itself.

#### Schedule impact

D026 adds one combined decision-and-documentation-guard change before any
Issue #152 reconciliation or replacement implementation. Its one exact final
candidate identity is frozen for independent human review and a separately
authorized manual squash merge. Only after D026 is adopted may a later
separate objective reconcile Issue #152 and define implementation evidence.

No Stage B, Stage C, Issue #149 follow-on, incident repair, release,
publication, readiness, audit `PASS`, or GA schedule state advances.

#### Support and maintenance impact

D026 adds one incident-specific human-controlled recovery trust identity and a
future verification obligation independent of both the mutable recovery
candidate and D024/D025 release/publication signing authority. It also retains
the bounded obligation to freeze, review, and merge one exact D026 candidate
identity without substitution.

Concrete cryptographic algorithm, signature format, key generation, storage,
backup, rotation, revocation, credential workflow, verifier implementation,
hosted service, and operational signing procedure remain deferred. This
decision creates neither a general signing subsystem nor a reusable emergency
bypass.

#### Compatibility or migration impact

No released runtime, CLI, Maven goal, detector, configuration, waiver, finding,
fingerprint, JSON, text, SARIF, distribution, or public-artifact contract
changes, and no user or artifact migration occurs. Only the identified Issue
#152 recovery/provenance premise changes.

D024/D025 version identity, supported compatibility surface, repository roles,
deterministic export, Central-first sequence, release signing and credentials,
reproducibility, immutability, partial-publication recovery, burned-version
rule, evidence separation, product/privacy boundaries, and human final-
readiness control remain unchanged.

#### Required test changes

This combined decision/guard change adds no recovery-signing runtime test and
creates no signing evidence. Its structural positives cover the exact known
base, an explicitly non-shallow full-history candidate, the supported manual-
squash result, and a genuine depth-one pull-request merge representation. The
depth-one representation binds the raw first parent to exact base
`9288bb712385147d967589e2d980a00f76fe42c5` and, at the independent adoption
boundary, the raw second parent to the exact frozen human-reviewed candidate
HEAD without embedding that later approved identity as candidate-controlled
trust data.

Disposable expected-red evidence rejects wrong repository, base, parent, head,
tree, ancestry, or topology; unauthorized path, content, type, mode, object,
index, or excluded-tree changes; an altered incident path or CI workflow;
incomplete, mixed, contradictory, forged, or retained-object shallow evidence;
replacement refs, graft-like mechanisms, failed provenance probes, historical-
guard bypass, mutable hosted metadata as trust, guard self-consistency
presented as adoption, candidate substitution, and false repair, release,
publication, readiness, audit `PASS`, or GA claims. Timeouts, setup failures,
missing tooling, unrelated diagnostics, and incomplete restoration are not
successful rejection evidence.

A later Issue #152 implementation objective must separately prove independent
trusted-key authentication, candidate/verifier substitution resistance,
genuine depth-one and post-merge fail-closed behavior, privacy-safe evidence,
mutable-hosted-metadata exclusion, release-credential separation, and every
retained historical protection.

#### Required documentation changes

D026 changes exactly:

- `100644 docs/decisions.md`;
- `100644 docs/milestones/first-ga.md`; and
- `100755 scripts/docs-check.sh`.

The decision register records the authority and adoption boundary, the
milestone records the post-adoption cut line and still-blocked Issue #152
state, and the coupled guard validates the structural authority delta against
the exact known base.

No fourth path, Java or test source, fixture, resource, POM, Maven Wrapper,
workflow, repository setting, credential, key, signature, hosted trust service,
release, publication, migration, or readiness surface is changed or
authorized.

### Selected recovery trust boundary

The later Issue #152 recovery root is incident-specific, human-controlled, and
asymmetric. Its trusted public-key identity is authenticated independently of
the mutable recovery candidate and remains outside that candidate's control.
The candidate may contain signed material or verifier inputs only under a later
separately adopted implementation contract; none can establish or replace the
trusted identity that verifies them.

The recovery root is distinct from the Central PGP identity, GitHub
attestation, release credentials, and every other D024/D025 release or
publication capability. Possession or use of the recovery authority must not
confer tagging, release, Central, repository-setting, publication, or GA
capability. Absent, unavailable, malformed, contradictory, ambiguous,
unauthenticated, substituted, or indeterminate evidence fails before a
recovery result.

D026 selects no concrete algorithm, format, key lifecycle, storage mechanism,
credential source, verifier, hosted service, or operating procedure. It does
not authorize creating, provisioning, importing, storing, exposing, or using a
private key, secret, signing credential, or hosted signing authority.

### Exact frozen-candidate adoption boundary

The D026 adoption decision binds to one immutable candidate HEAD, its exact
tree, the exact three-path diff and modes, and the complete required structural
positive and expected-red evidence. Any later commit, tree, content change,
repair, rebase, amend, force-push, replacement, or other identity change
invalidates approval and requires a new complete human review. Candidate
substitution cannot inherit approval.

The sole supported adoption method is manual GitHub Squash and merge guarded
against the exact human-approved candidate HEAD. Merge-commit, rebase-merge,
auto-merge, and an unguarded or substituted candidate are unsupported. The
accepted squash result has sole raw parent
`9288bb712385147d967589e2d980a00f76fe42c5` and the exact approved candidate
tree. In the required genuine depth-one pull-request merge representation, the
raw first parent is that exact base and the raw second parent is the exact
human-approved candidate HEAD. Missing, changed, contradictory, unavailable,
or indeterminate identity evidence blocks adoption.

Issue and pull-request text, comments, labels, branch names, status checks, and
similar mutable hosted metadata are evidence or navigation only. They do not
authenticate the frozen Git identity or replace the human exact-identity
review and exact-head-guarded merge.

### Coupled structural guard boundary

The coupled documentation guard binds exact base
`9288bb712385147d967589e2d980a00f76fe42c5`, its sole parent
`ced1a49c23c8ae010e3caed193162610d262b1de`, base tree
`c373015a902379fd727822c1ad8dc2d043db363e`, the exact three authorized paths
and modes, authority bytes, candidate tree shape, index/workspace agreement,
and the excluded tree. It separately preserves `SHOULD_NOT_CREATE` as one-byte
regular mode-`100644` blob `c1b0730e0133447badcfd47fd144e254807b06e1`
without a final LF and preserves `.github/workflows/ci.yml` exactly.

Full-history acceptance requires an explicitly non-shallow repository and the
exact raw first-parent chain. Genuine depth-one acceptance requires the exact
HEAD shallow boundary, missing parent objects, raw-parent topology, and
complete current-tree commitments. Repository/object-store overrides,
alternates, replacement-sensitive observations, graft-like ancestry, mixed or
retained-object shallow states, failed probes, unexpected paths or objects,
and indeterminate evidence fail closed. Historical documentation protections
remain effective except for this exact D026 authority delta and the separately
bound incident path already present at the locked base.

The guard neither consumes nor embeds the later human-approved candidate SHA
as repository-controlled trust data. Rewriting the guard together with its
internal expectations may create a structurally self-consistent different
candidate, but provides no adoption or incident-recovery authority. Only
independent human approval of that different immutable identity could make it
a new adoption candidate.

### Retained authority, adoption-era state, and deferrals

D026 changes no D001-D023 product contract and no D024/D025 public repository,
export, release-source, version, compatibility, signing, credential,
publication, recovery-state-machine, or final-readiness rule except the sole
Issue #152 provenance premise identified above. The combined guard implements
only structural documentation validation; it is not a recovery signer,
verifier, credential workflow, or hosted trust service.

Old Stage A completed D026 adoption through PR #154 and merge commit
`efb3529b02076f713799081d95f0e665cc2df327`. D027's adoption change below
reconciles the remaining recovery-authorization and trusted-verifier contract
without implementing it; subsequent lifecycle status is recorded in D027.
At that D026 adoption-era cut line, Issue #152 remained open and blocked, its
incident state remained unrepaired and unreconciled, old Stage B and Stage C
remained unauthorized under D026, Issue #149 follow-ons remained blocked, D024
was `UNPREPARED`, the development repository was private, and the release
repository was uncreated. Repair and recovery signing and verification, audit
`PASS`, release, publication, readiness, external validation, and GA were also
unestablished at that cut line. Those historical facts do not override D027's
later completed lifecycle or the separately completed Issue #152
reconciliation.

## D027 — Issue #152 recovery authorization and trusted-verifier contract

D027 is the adopted authority for the concrete Issue #152 recovery
authorization and trusted-verifier contract below. It narrowly resolves the
algorithm, canonical-record, verifier-identity, key-custody, credential, and
verification choices that D026 deliberately deferred while preserving D026's
independently anchored, incident-specific recovery-root policy and every
unchanged D024/D025 boundary.

The D027 decision-and-guard adoption change itself implemented no signer,
verifier, key, credential, signing operation, workflow change, or incident
deletion. The later authorized lifecycle and reconciliation are retained under
Completed recovery lifecycle and retained reconciliation gate below as durable
historical evidence; current project-wide status belongs in the
[current-status summary](current-status.md).

### Decision change evidence

#### Previous decision

D026 is the parent checked-in authority. It permits only an incident-specific,
human-controlled asymmetric Issue #152 recovery-signing root whose trusted
public-key identity is authenticated independently outside the mutable
recovery candidate. Candidate-contained trust material and mutable hosted
metadata cannot establish or replace that root; missing, unavailable,
contradictory, ambiguous, unauthenticated, substituted, or indeterminate trust
evidence fails closed. D026 also separates recovery authority from every
D024/D025 release/publication signing identity and credential.

D026 intentionally leaves the concrete algorithm, signature format,
public-key encoding and identity, signed payload, external trust-record grammar, key
storage, passphrase workflow, trusted-verifier identity, verifier-bootstrap
boundary, and operating procedure unresolved. Old Stage A completed D026
adoption through PR #154 and merge commit
`efb3529b02076f713799081d95f0e665cc2df327`; at the D027 adoption cut line,
Issue #152 remained open and blocked, and the incident remained unrepaired.

#### Proposed change

The change adopted by merging D027 selects JDK 21 JCA pure `Ed25519`, canonical
DER SubjectPublicKeyInfo/X.509 public-key bytes, the lowercase SHA-256 digest
of those exact bytes as the trusted public-key identity, an exact external
anchor, an exact signed authorization, an exact detached signature, a
trusted-verifier source digest, and human-controlled external PKCS#12 key custody with
an interactive-only passphrase.

It selects one single-incident, single-candidate authorization covering the
exact Issue #152 deletion, signed base and frozen-candidate identities,
unchanged workflow object, and supported post-squash identity. The external
anchor is human-established after the trusted verifier-bootstrap merge and
before any recovery candidate exists. Candidate-contained trust material,
candidate-selected verifiers, and mutable repository or hosted metadata remain
non-authoritative. Full-history, genuine-depth-one pull-request merge, and
post-squash representations must each match the signed raw identities and fail
closed on missing, contradictory, ambiguous, substituted, or indeterminate
evidence.

#### Necessity

D026 resolves the independent-root policy but deliberately does not settle the
security-sensitive mechanism. Without D027, a later implementation objective
would have to invent the algorithm, canonical signed identity, external
anchor, verifier identity, key storage, passphrase source, shallow-checkout
authentication, and release-credential separation. Each choice affects the
threat boundary and wrong-green behavior and therefore requires checked-in
decision authority before implementation.

The selected contract preserves the local-first, offline posture. Future
authoritative verification consumes only explicitly supplied local repository
state and explicitly supplied external trust material. It performs no hosted
trust discovery, remote key lookup, branch lookup, pull-request lookup,
Actions lookup, or release-repository lookup.

#### Schedule impact

D027 adds this one combined decision-and-documentation-guard change before any
trusted-verifier bootstrap or Issue #152 deletion. Old Stage A/D026 adoption
is complete through PR #154. Old Stage B `fetch-depth: 0` is superseded only as
a recovery-authentication prerequisite by D026/D027 genuine-depth-one
authentication and remains unauthorized. The later verifier-bootstrap
implementation, human key/anchor establishment, old Stage C deletion,
post-merge verification, and Issue #152 reconciliation are separate objectives.

At the D027 adoption cut line, Issue #149 follow-ons remained blocked until
deletion was merged, post-merge CI succeeded, the recovery state was explicitly
reconciled, and a separate later objective authorized those follow-ons. At that
cut line, no incident-repair, release, publication, readiness, audit `PASS`, or
GA schedule state advanced. D027's later lifecycle is recorded below; current
project-wide status is summarized only in the
[current-status summary](current-status.md).

#### Support and maintenance impact

D027 adds one narrow incident-recovery key, one external anchor record, one
external signed authorization record, one detached signature record, one
trusted verifier identity, and a later bounded bootstrap tool/test surface. It
adds no hosted trust service, reusable emergency bypass, general signing
subsystem, product runtime or API, distribution channel, or recurring
release-key obligation.

The recovery private key is one-use for the exact frozen Issue #152 recovery
candidate and is retired from further use after successful recovery and
post-merge verification. Suspected compromise, unavailable or ambiguous anchor
evidence, or candidate identity change invalidates existing authorization and
requires a fresh key/anchor cycle under this contract. Real key lifecycle
operations remain later privileged human work.

Privacy-safe historical evidence may retain only the public-key SPKI digest,
anchor bytes, signed authorization bytes, detached signature, structural Git
identities, verifier digest, category-only verification result, and other
explicitly allowed structural evidence. It must never retain a private key,
keystore passphrase, credential, environment data, private absolute path, raw
log, fixture or control content, raw or normalized match, snippet, or sensitive
cause.

#### Compatibility or migration impact

No released product, runtime, CLI, Maven goal, detector, configuration, waiver,
finding, fingerprint, JSON, text, SARIF, distribution, release artifact, or
user contract changes, and no migration occurs. D027 changes only the
previously deferred Issue #152 recovery authorization and trusted-verifier
implementation contract.

D024/D025 version identity, repository topology, deterministic export,
Central-first publication, release-signing identities and credentials,
reproducibility, immutability, partial-publication recovery, burned-version
rule, evidence separation, product/privacy boundaries, and final
human-readiness controls remain unchanged. D026 remains the parent independent-root
authority.

#### Required test changes

This decision/guard change implements no recovery signer or verifier and
creates no real anchor, key, authorization, or signature. Its structural
positive evidence covers the exact known D027 base, an explicitly non-shallow
full-history candidate, the supported manual-squash result, a genuine
depth-one pull-request merge representation, and a genuine depth-one post-squash
representation. The shallow pull-request representation binds the raw first
parent to the exact base and an external frozen-head harness binds the raw
second parent to the exact human-reviewed candidate; candidate-local
expectations do not authenticate either adoption or recovery.

Disposable structural expected-red evidence rejects wrong repository, base,
parent, head, tree, ancestry, or topology; unauthorized path, content, type,
mode, object, index, workspace, or excluded-tree changes; altered incident or
workflow objects; incomplete, mixed, contradictory, forged, retained-object,
or indeterminate shallow evidence; replacement refs, graft-like substitution,
alternates, object-store overrides, failed provenance probes, and
historical-guard bypass. It also rejects omission or drift of each D027 cryptographic,
record, anchor, verifier, PKCS#12, passphrase, signed-field, single-candidate,
credential-separation, privacy, and blocked-status rule.

A later implementation objective must use only synthetic, disposable trust
material to prove one valid independent-key verification and reject candidate
plus verifier/key/signature substitution; verifier or SPKI mismatch; malformed
or noncanonical records, SPKI, or signatures; wrong signed identities;
unauthorized repository deltas; full-history, genuine-depth-one, or
post-squash topology mismatch; release-credential crossover; privacy leakage; and
false repair or readiness claims. Every retained D026/D018 and historical
wrong-green family remains represented, including D018's exact three excluded
same-user/local-writer event families and every stable, observable, or
indeterminate fail-closed counterpart. Timeouts, killed processes, missing
tooling, setup or harness failure, unrelated diagnostics, and incomplete
restoration are never successful expected-red evidence.

#### Required documentation changes

D027 changes exactly:

- `100644 docs/decisions.md`;
- `100644 docs/milestones/first-ga.md`; and
- `100755 scripts/docs-check.sh`.

The decision register records the selected contract, the milestone records the
post-adoption cut line and still-blocked sequence, and the coupled guard binds
the exact D027 structural authority candidate against the exact known base.
No fourth path, signer/verifier source, test source, workflow, Java product
source, fixture, resource, POM, Maven Wrapper, repository setting, credential,
key, signature, incident deletion, release, publication, migration, readiness,
or GA surface is changed or authorized.

### Selected primitive, public-key identity, and record framing

The selected primitive is the JDK 21 JCA algorithm identity exactly
`Ed25519`, used as pure Ed25519 with no prehash variant and no context variant.
An Ed25519 signature is exactly 64 bytes. Its external text encoding is exactly
128 lowercase hexadecimal characters; uppercase, nonhexadecimal, short, long,
or otherwise noncanonical text fails closed.

The trusted public key is encoded as canonical DER SubjectPublicKeyInfo, the
same representation exposed as Java X.509 public-key encoding. Its trusted
identity is exactly lowercase SHA-256 over the exact canonical SPKI DER bytes,
encoded as 64 lowercase hexadecimal characters. A verifier must decode the
SPKI and require its canonical re-encoding to equal the supplied DER bytes
exactly before the digest or key is accepted. Malformed, noncanonical, or
non-round-tripping SPKI fails closed.

D027 selects exactly three external record identities:

- `fixtureguard.recovery.anchor.v1`;
- `fixtureguard.recovery.authorization.v1`; and
- `fixtureguard.recovery.signature.v1`.

Every record is an ASCII subset of strict UTF-8, contains no BOM, uses only LF
separators in fixed field order, and ends with exactly one final LF. There are
no optional, duplicate, reordered, or comment fields and no leading or
trailing whitespace around field names or values.
Malformed, incomplete, extra, duplicate, reordered, noncanonical, ambiguous,
or trailing bytes fail closed.

### External anchor and trusted-verifier boundary

The exact anchor grammar is:

    fixtureguard.recovery.anchor.v1
    repository=AlloysP/fixtureguard
    purpose=issue-152-recovery
    decisionCommit=<40 lowercase hexadecimal characters>
    bootstrapCommit=<40 lowercase hexadecimal characters>
    verifierSha256=<64 lowercase hexadecimal characters>
    publicKeySpkiSha256=<64 lowercase hexadecimal characters>
    keyAlias=fixtureguard-issue-152-recovery-v1

The anchor's `decisionCommit` is the exact merged D027 commit, and its
`bootstrapCommit` is the exact merged trusted verifier-bootstrap commit. Its
`verifierSha256` and `publicKeySpkiSha256` are the exact trusted verifier and
canonical SPKI digests. The signed authorization's `decisionCommit`,
`bootstrapCommit`, `verifierSha256`, and `publicKeySpkiSha256` fields must equal
the corresponding anchor fields exactly. Every commit or tree field in the
anchor or authorization is exactly 40 lowercase hexadecimal characters, and
every SHA-256 field is exactly 64 lowercase hexadecimal characters.

The human operator establishes the anchor after the trusted verifier-bootstrap
PR is manually merged and before any recovery candidate exists. The anchor is
explicitly supplied and remains external to every repository, worktree, pull
request, issue, Actions input or state, branch, candidate tree, and
hosted-metadata surface. It is never discovered from candidate-controlled or hosted
state.

`verifierSha256` is SHA-256 over the exact strict-UTF-8 bytes of the merged
trusted verifier source
`scripts/FirstGaRecoveryAuthorizationTool.java`. An authoritative verification
may use a separately retained external verifier copy only when its exact bytes
hash to the anchored `verifierSha256`. A verifier selected from the mutable
recovery candidate is never authoritative.

The anchor, trusted verifier copy, canonical SPKI public key, signed
authorization, detached signature, PKCS#12 keystore, private key, and
passphrase all remain outside the mutable recovery candidate. The trust root
can never be established or replaced by candidate files, Git relationships,
guard expectations, branch or pull-request metadata, issue, comment, or label
metadata, Actions state, or other mutable hosted data.

### Signed authorization and detached-signature grammar

The exact signed-authorization grammar is:

    fixtureguard.recovery.authorization.v1
    repository=AlloysP/fixtureguard
    purpose=issue-152-delete-incident
    decisionCommit=<exact merged D027 commit>
    bootstrapCommit=<exact merged trusted verifier-bootstrap commit>
    verifierSha256=<anchored trusted verifier SHA-256>
    publicKeySpkiSha256=<anchored trusted SPKI SHA-256>
    baseCommit=<exact recovery-candidate base commit>
    baseTree=<exact recovery-candidate base tree>
    candidateHead=<exact frozen recovery candidate HEAD>
    candidateTree=<exact frozen recovery candidate tree>
    authorizedChangeCount=1
    authorizedChange0Status=D
    authorizedChange0Path=SHOULD_NOT_CREATE
    authorizedChange0PriorMode=100644
    authorizedChange0PriorBlob=c1b0730e0133447badcfd47fd144e254807b06e1
    workflowPath=.github/workflows/ci.yml
    workflowBlob=6644bed27d92c05fd99bf78bce89ba4417749308
    postSquashParent=<same exact value as baseCommit>
    postSquashTree=<same exact value as candidateTree>

These exact authorization bytes are signed directly with pure Ed25519. The
authorization contains no timestamp, expiry, username, machine path, branch
name, pull-request number, issue, comment, or label identifier, Actions run or
check identifier, environment value, repository-secret identifier, or other
mutable hosted-state token.

The exact detached-signature grammar is:

    fixtureguard.recovery.signature.v1
    publicKeySpkiSha256=<64 lowercase hexadecimal characters>
    ed25519Signature=<128 lowercase hexadecimal characters>

The public-key fingerprint repeated in the signature record is cross-check
material only and authenticates nothing by itself. Trust derives only from
equality with the independently established external anchor and successful
Ed25519 verification using the independently supplied canonical SPKI public
key.

### Human key custody and release-authority separation

The recovery private key is stored only in a human-controlled external
PKCS#12 keystore under exact alias
`fixtureguard-issue-152-recovery-v1`. A certificate wrapper is storage-only;
its subject, issuer, validity, chain, serial, and other certificate metadata
are not trust authority. The externally anchored exact SPKI digest is the sole
trusted public-key identity.

The keystore passphrase is supplied interactively during a separately
authorized human operation. It is never supplied through a repository file,
command-line argument, environment variable, system property, Actions secret
or variable, issue or pull-request metadata, log, diagnostic, test vector, or
other hosted state.

The recovery authority is single-incident and single-candidate. It is distinct
from and is never reused as the D024/D025 Central PGP identity, GitHub
attestation identity, tagging or release credential, publication credential,
repository-setting credential, or any other release/GA authority. Possession
or use of the recovery key confers no release, publication, tag, Central,
repository-setting, readiness, audit, or GA capability.

### Signed identity and verification envelopes

The recovery candidate is frozen before signing. Any later commit, tree,
content change, rebase, amend, repair, force-push, replacement, or other
candidate-identity change invalidates the authorization and signature. A
changed candidate requires a fresh complete validation and new externally
signed authorization and cannot inherit prior approval or signing evidence.

In explicit non-shallow full history, `baseCommit` and `candidateHead` are
available exact commit objects; their raw tree identities equal `baseTree` and
`candidateTree`, and the frozen candidate's sole raw parent equals
`baseCommit`. The repository delta is exactly the one authorized deletion and
the workflow object remains exact. A shallow repository can never satisfy this
full-history envelope merely because it retains one or both signed objects.

In the genuine depth-one pull-request merge representation, HEAD is the sole
shallow boundary, its raw first parent equals signed `baseCommit`, its raw
second parent equals signed `candidateHead`, and its raw tree equals signed
`candidateTree`. Both parent objects are affirmatively missing, but their
absence authenticates nothing; authority comes from the external anchor,
trusted verifier and public key, valid signature, and exact signed identities.
In the supported post-squash representation, HEAD has exactly one raw parent
equal to `postSquashParent` and `baseCommit`, and its raw tree equals
`postSquashTree` and `candidateTree`.

Wrong raw parent order or count; wrong commit or tree identity; mixed shallow
state; retained-parent-object contradiction; a false full-history or depth-one
claim; an incorrect or ambiguous shallow boundary; missing versus failed
object probes; replacement refs; graft-like substitution; alternates;
object-store overrides; index or worktree drift; or any unavailable, contradictory,
ambiguous, or indeterminate repository evidence fails closed.

### Coupled structural guard and adoption boundary

The D027 documentation guard binds repository identity, exact base
`efb3529b02076f713799081d95f0e665cc2df327`, its sole raw parent
`9288bb712385147d967589e2d980a00f76fe42c5`, base tree
`088fb28f8fd64625afb475a62b1a50c735f06d7e`, base guard blob
`a01bdeeacf07b393550331a576cc89f9602973c9`, the exact three authorized paths
and modes, complete authority bytes, candidate tree shape, index/workspace
agreement, and the excluded tree. It separately preserves
`SHOULD_NOT_CREATE` as the one-byte regular mode-`100644` blob
`c1b0730e0133447badcfd47fd144e254807b06e1` without a final LF and preserves
`.github/workflows/ci.yml` as exact blob
`6644bed27d92c05fd99bf78bce89ba4417749308`.

The guard preserves every applicable historical protection and the complete
D026/D018 threat and evidence families. It requires explicit non-shallow state
for full-history acceptance and the exact
affirmative-missing/raw-parent/shallow-boundary evidence for genuine depth one.
It performs no Ed25519 operation, parses no real recovery record or SPKI,
accesses no keystore or
passphrase, discovers no trust material, and implements no future verifier.

The guard is structural evidence only. D027 adoption and incident recovery
cannot be authenticated by rewriting this guard together with
candidate-contained expectations, records, verifier, key, signature, or digest
to produce an internally self-consistent different candidate. D027 adoption remains an
independent human review of one exact frozen candidate HEAD, tree, three-path
diff and modes, followed only by an exact-head-guarded manual GitHub Squash and
merge. Any candidate identity change requires complete new review.
Merge-commit, rebase-merge, auto-merge, candidate substitution, and mutable hosted
metadata as authority are unsupported.

### Completed recovery lifecycle and retained reconciliation gate

Old Stage A/D026 adoption is complete through PR #154 and merge commit
`efb3529b02076f713799081d95f0e665cc2df327`. Old Stage B `fetch-depth: 0` is
superseded only as a recovery-authentication prerequisite and remains
unauthorized. A future full-history CI improvement may be considered
independently but is not required for recovery authentication and is not
authorized by D027.

The completed D027 recovery lifecycle records these eight steps:

1. Trusted-verifier bootstrap PR #158 was manually squash-merged as commit
   `f25ce542e5209604d5721c035d86373a9f347d75`; post-merge CI run
   `31223366947` completed successfully on that exact commit, and Issue #157 is
   closed.
2. The separately authorized human-controlled D027 key/anchor establishment
   operation completed externally.
3. Exact recovery candidate `a2005c1544f0ab208a212f4a6dde47c267c26876`
   was created and frozen from exact base
   `3f6d6b5cfb059c663a7fd4ccde4c5c8dd0cda650`, with that sole raw parent and
   exact tree `6055c66101eb8027f9792294cc9c52f71ca2f013`; its sole delta deleted
   mode-`100644` blob `c1b0730e0133447badcfd47fd144e254807b06e1` at
   `SHOULD_NOT_CREATE`, while `.github/workflows/ci.yml` remained exact blob
   `6644bed27d92c05fd99bf78bce89ba4417749308`.
4. The external canonical `fixtureguard.recovery.authorization.v1` record and
   detached `fixtureguard.recovery.signature.v1` record were created for that
   exact frozen candidate.
5. Authoritative candidate verification succeeded for that exact frozen
   candidate and its signed identities.
6. PR #168 was manually Squash-merged as adopted commit
   `d3e2dc50562b3fd2e5c4a1ef4264ab96ec433f5a`, whose sole raw parent is
   `3f6d6b5cfb059c663a7fd4ccde4c5c8dd0cda650` and whose exact tree is
   `6055c66101eb8027f9792294cc9c52f71ca2f013`; `SHOULD_NOT_CREATE` is absent
   and the workflow blob remains exact.
7. A temporary PR-only ruleset bypass was installed only for that exact
   adoption and restored exactly after the merge.
8. Authoritative post-squash verification succeeded for adopted commit
   `d3e2dc50562b3fd2e5c4a1ef4264ab96ec433f5a`, exact tree
   `6055c66101eb8027f9792294cc9c52f71ca2f013`, and sole raw parent
   `3f6d6b5cfb059c663a7fd4ccde4c5c8dd0cda650`.

Hosted CI run `31315351178` on that exact adopted commit completed `failure` at
the stale repository-contract/documentation guard. That structural
expected-red result neither replaces nor contradicts the separate successful
authoritative post-squash verification. External trust and authoritative-
verification evidence remain external; the repository guard is structural
only.

The D027 decision-and-guard adoption change itself created no real anchor,
verifier, public or private key, keystore, passphrase, authorization,
signature, credential, signing operation, workflow change, incident deletion,
release, publication, migration, external validation, readiness, audit `PASS`,
or GA state. That historical adoption boundary is unchanged by the later,
separately authorized recovery operations.

Issue #152 reconciliation completed through PR #173 and merge commit
`f819cf635413bc66a362d0f14e59c6d660de0292`; hosted CI run `31391520972`
succeeded on that exact commit. Issue #149 analysis then completed and selected
the Candidate 1 contract adopted by D028 below. These are durable historical
decision and reconciliation facts; their current project-wide implications are
summarized only in the [current-status summary](current-status.md).

## D028 — Deterministic release-source export and provenance contract

D028 adopts the exact Issue #149 Candidate 1 contract as the deterministic
release-source export and privacy-safe provenance refinement of D025. It does
not replace D024-D027. D028 does not nominate a private source commit. D028
does not implement an exporter or authorize an export, target-repository
operation, or release action.

### Decision change evidence

#### Previous decision

D024 is the first-GA release/distribution contract, whose fail-closed initial
state is `UNPREPARED`. D025 selects the permanent private-development and separate,
independently auditable release-source repository topology. It requires an
exact human-approved private source state, deterministic closed export,
privacy-safe provenance, no imported private Git or hosted history, independent
audit, fail-closed evidence, and human-controlled hosted mutation. D026 and
D027 remain the Issue #152 recovery authority and are not replaced; the
completed lifecycle is retained in D027's historical record above.

D025 deliberately left the exact export-manifest, exported-tree identity,
repeatable staging, provenance binding, and acceptance mechanism for later
selection. Issue #149 completed that comparison and selected Candidate 1, but
the selected mechanism was not yet checked-in decision authority.

#### Proposed change

D028 adopts Issue #149 Candidate 1 without substitution: one exact approved
private source commit; a closed, versioned, duplicate-free manifest of exact
repository-relative path and mode entries; byte- and mode-preserving isolated
staging; a canonical exported-tree identity; two fresh identical staging
exports; independent source/licensing completeness and clean-build gates; and
a private-side provenance record binding the approved private source, manifest,
exported tree, and later separately created public commit.

The manifest and tree serializations, their digests, the two-stage comparison,
the independent review/build gates, the private provenance boundary, and the
separate human-controlled target mutation below are one indivisible contract.
Missing, unavailable, malformed, contradictory, unequal, substituted, or
indeterminate evidence fails closed and authorizes no target mutation.

#### Necessity

D025 needs an auditable way to create a complete public source tree without
copying the private repository's Git or hosted history and without making
mutable staging state its own authority. A mere allowlist, archive comparison,
tree hash, or provenance assertion alone cannot bind source approval, exact
bytes and modes, repeatable staging, completeness, independent buildability,
and the later public identity.

Candidate 1 supplies those bindings as separately checkable canonical values
and two independent staging results. Its fail-closed cross-checks prevent a
self-consistent substituted manifest, tree, provenance record, or target state
from being treated as accepted merely because its internally controlled values
agree.

#### Schedule impact

Adoption establishes authority for a later separately authorized exporter and
evidence objective. That later work must implement and validate the whole D028
contract before any accepted target mutation. This decision sets no source
nomination, implementation, audit, release, publication, readiness, or GA date
and does not move D024 out of `UNPREPARED`.

#### Support and maintenance impact

Later release-source operations must maintain the three versioned identities,
canonical byte grammars, exact path/mode inventory, two isolated staging runs,
completeness reviews, independent clean builds, private provenance custody,
and fail-closed comparisons. Evidence and diagnostics must remain structural
and privacy-safe. D028 adds no user-facing runtime, CLI, Maven, service, support,
credential, or release-operation surface in this decision change.

#### Compatibility or migration impact

No product runtime, API, CLI, Maven goal, configuration, detector, report,
artifact, or user migration occurs. D025's private-development/separate-public-
source topology, prohibition on imported private Git and hosted history,
append-only public history, sole-public-source identity, and D024 release gates
remain unchanged. Any exporter implementation, source nomination, target
creation, public commit, or transition is a separate future objective.

#### Required test changes

The coupled documentation guard must authenticate this exact three-path D028
decision candidate while preserving every historical full-history,
genuine-shallow, raw-parent/base, object, path, mode, excluded-tree,
substitution, and self-integrity protection. It must independently reject a
contradictory positive D024 prepared-state claim and a contradictory positive
D025 permission to import private Git history wherever either occurs in the
two authority documents, including immediately after a heading and later in
normalized prose. Whole-token and statement boundaries must preserve legitimate
negations and prefix collisions.

The complete selected Candidate 1 expected-red contract rejects wrong source
identity or state and source mutation; malformed, reordered, duplicate,
colliding, wildcard, or substituted manifest data; unallowlisted, missing,
unsafe, nonregular, wrong-mode, or generated entries; byte, length, mode,
content, manifest, or tree-digest mismatch; unequal staging exports or tree
digests; incomplete source, license, notice, attribution, build, or
documentation evidence; either failed independent clean build or any private-
repository build dependency; prohibited private provenance fields or data;
provenance-binding mismatch; unexpected target state, imported history, or
hidden state; and self-consistent substituted data presented as acceptance.
Timeouts, setup failures, unrelated diagnostics, and incomplete restoration do
not count as expected-red evidence. These are contract and guard requirements,
not an export execution in this change.

#### Required documentation changes

D028 changes exactly:

- `100644 docs/decisions.md`;
- `100644 docs/milestones/first-ga.md`; and
- `100755 scripts/docs-check.sh`.

The decision register records the adopted contract and historical decision
context, the milestone records the normative cut line and gate definition, and
the coupled guard binds and semantically validates that authority. Mutable
satisfaction state belongs in the current-status summary.
No fourth path, production or test code, fixture, resource, POM, wrapper,
workflow, repository setting, exporter, external repository, credential,
signing, release, publication, migration, external validation, readiness, or
GA surface is changed or authorized.

### Approved private source and manifest identity

A later explicit human authorization alone nominates one exact private source
commit. D028 nominates no commit. The exporter must bind that exact commit and
an otherwise clean, unambiguous source state before reading any entry; a wrong
repository or remote, unavailable or changed identity, replacement or hidden
state, worktree or index mutation, source-tree mismatch, or any source change
before acceptance fails the whole operation.

The approved `fixtureguard.release.export-manifest.v1` value is a closed,
versioned, duplicate-free inventory. Every entry is exactly one canonical
repository-relative path plus its exact Git-compatible regular-file mode,
which is only `100644` or `100755`. Paths are nonempty exact UTF-8 byte strings,
never absolute, and contain no empty, `.` or `..` component. Their exact bytes
are neither Unicode-normalized nor case-folded. Duplicate byte identities,
path collisions, prefixes standing in for descendants, directory or wildcard
semantics, symlinks, and every nonregular or other-mode entry are forbidden. No
wildcard, recursive discovery, ambient lookup, or convenience rule may silently
enlarge the export.

Its canonical bytes are strict ASCII with exactly this record grammar:

~~~text
fixtureguard.release.export-manifest.v1
<mode>\t<lowercase-hex-UTF8-path>
~~~

The identity line and every entry line end with one LF, including the final
line; no BOM, CR, blank line, comment, whitespace variation, uppercase hex, or
extra field is permitted. Entries are sorted strictly by unsigned UTF-8 path
bytes, not by locale, host collation, or ambient filesystem order. The manifest
digest is the lowercase 64-hex SHA-256 of those exact canonical bytes. The
manifest may select only regular files present at the approved
commit; it does not create a generated target entry.

### Exact staged bytes, modes, and exported-tree identity

Each isolated staging export contains exactly the manifest entries and no
other file, directory payload, generated material, Git metadata, hosted state,
or ambient content. Every staged regular file preserves the exact approved
source blob bytes and exact `100644` or `100755` mode. There is no newline,
encoding, Unicode, timestamp, ownership, permission, archive, keyword, or other
content or metadata normalization. Host-specific incidental metadata is not
part of the release-source identity and cannot substitute for exact bytes and
modes.

The canonical `fixtureguard.release.export-tree.v1` value is strict ASCII with
exactly this record grammar:

~~~text
fixtureguard.release.export-tree.v1
<mode>\t<lowercase-hex-UTF8-path>\t<byte-length-decimal>\t<lowercase-sha256-of-exact-file-bytes>
~~~

It uses the manifest's same unsigned UTF-8 path-byte order. The length is the
canonical unsigned decimal byte length with no sign or leading zero except the
sole zero value, and each file digest is the lowercase 64-hex SHA-256 of the
exact staged file bytes. The identity line and every entry line end with one
LF, including the final line; no BOM, CR, blank line, comment, whitespace
variation, uppercase hex, or extra field is permitted. The exported-tree digest
is the lowercase 64-hex SHA-256 of those exact canonical bytes. It contains no
timestamps, owners, host paths, Git object names, or other host or repository
metadata.

### Repeatable isolated staging and independent acceptance

One acceptance attempt creates two fresh, empty, independently isolated
staging roots from the same approved source commit and exact manifest. Neither
stage is reused, incrementally updated, copied from the other, or allowed to
observe or depend on the target repository. Both complete file inventories,
exact relative paths, regular-file modes, lengths, bytes, per-file digests,
canonical tree values, and exported-tree digests must be identical. Any extra,
missing, unsafe, nonregular, wrong-mode, generated, changed, or unequal result
fails the attempt completely.

Each staging tree independently passes the complete source/licensing checks:
complete corresponding source; the Apache-2.0 license; every applicable notice
and attribution; every required build input; user documentation; and no
material omission required for independent review. Each staging tree also
independently passes its own clean-build checks without access to or dependency
on the private repository. One stage's completeness or build result cannot
stand in for the other, and tree equality cannot stand in for completeness or
either clean build. Failure of either staging export, completeness check,
build, or comparison blocks acceptance; missing, failed, private-dependent,
stale, sampled, inferred, or indeterminate evidence fails closed.

### Private provenance and separate target mutation

The private-side `fixtureguard.release.provenance.v1` record binds exactly the
later human-approved private source commit, the manifest identity and exact
manifest digest, the accepted exported-tree digest, and the later separately
created public commit containing that exact accepted tree. Every identity is
verified against its authoritative operand; a matching record does not cure a
source, manifest, stage, tree, completeness, build, target, or public-commit
mismatch. A self-consistent substitute is not acceptance.

That provenance record remains on the private side. The private source commit
identity remains private absent later explicit human disclosure authorization.
Public provenance uses only separately approved public identities and digests
and exposes no private path, host or user identity, environment value,
credential, raw log, fixture or control content, raw or normalized match,
snippet, waiver reason, sensitive cause, or reconstructable derivative. Under
D024/D025, the public commit, public tree digest, and public artifact digests
remain external release anchors; the private source commit is not the public
source identity.

Target creation, inspection, acceptance, mutation, commit creation, and any
push remain a separate human-controlled objective after all source-side and
staging evidence succeeds. The public-source commit may be created only from an
already accepted staging tree. Exact destination preflight must prove the
separately authorized expected clean release-repository state with no imported
private Git or hosted history, unexpected object, ref, worktree content, hidden
state, or prior mutation. The resulting public commit identity is observed only
after that separate target mutation and then bound into the private provenance
evidence.

Agents and automation cannot infer authorization from a valid manifest,
matching stages, builds, provenance plan, or this decision. Disposable staging
may be abandoned and recreated from the exact approved inputs, but the export
objective must never clean, repair, overwrite, reinterpret, or normalize an
unexpected hosted target state. Any unexpected or indeterminate target state
is a hard stop requiring separately authorized remediation or abandonment and
then the applicable fresh evidence and audit.

### Decision scope and unchanged boundaries

D028 establishes decision authority only. Its adoption itself created or
accepted no manifest, exporter, source nomination, staging root, export,
provenance record, target repository, public commit, branch, tag, archive,
workflow, setting, visibility change, credential, key, signature, attestation,
Central deployment, GitHub Release, publication, external-validation result,
audit `PASS`, readiness, GA state, or source, licensing, notice, attribution,
documentation, privacy, or target acceptance.

D028 adoption satisfies no D024/D025 audit, public-capability,
immutable-release, attestation, signing, checksum, Central-first,
partial-publication recovery, burned-version, public-verification,
append-only-history, sole-public-source, or final human GA gate. Each remains
fail closed absent its separately required evidence. D026/D027 recovery
authority and its historical evidence are unchanged. Issue #172 work is
outside D028.

## D029 — Versioned successive-bridge provenance and production-path parity

D029 adopts a new visible documentation-guard provenance observation contract
for successive retired-objective bridges and couples its qualification to the
real production documentation-guard integration boundary. It is a process and
provenance decision only. D024 remains exactly `UNPREPARED`, D028 remains
governing, and every retained D011, D018, and D024-D028 protection remains in
force.

### Decision change evidence

#### Previous decision

Merged production provenance uses
`fixtureguard.docs-check-provenance-observations.v2`. Its source grammar binds
the retired lineages to exactly one final `source.transition` between the last
retired lineage and the active base. The corresponding observation grammar has
one `transition.commit` and one `transition.edge`. V2 additionally requires
each retired lineage base after the first to equal the preceding lineage
terminal. Those rules correctly describe its direct and single-bridge cases
and remain the complete v2 meaning.

The focused provenance qualification authenticates source data, Git
observations, full-history and genuine-shallow cases, source/verifier
independence, substitution resistance, and guard/evaluator self-integrity. It
does not itself execute the complete production `scripts/docs-check.sh` path
with that path's actual historical-prerequisite computation. A focused green
result therefore cannot by itself establish production integration parity.

#### Proposed change

D029 adds
`fixtureguard.docs-check-provenance-observations.v3`. V3 replaces the single
transition record with exactly one ordered `source.bridge` record for every
retired lineage. The bridge at index `i` binds that lineage's exact base,
terminal, terminal tree, and the next active state: the next lineage base, or
the current objective base for the final bridge. Indices are zero-based,
contiguous, unique, and complete; bridge count must equal lineage count.

A bridge is `direct` exactly when its terminal equals its next active state. A
direct bridge has explicit not-applicable commit and edge observations. A
`merge-wrapper` bridge instead requires an available exact commit whose parent
list is exactly `[lineage base, lineage terminal]` in that order, whose tree
equals the lineage terminal tree, whose metadata digest equals the lineage
commit-metadata commitment, and whose base-to-wrapper diff is confined to that
lineage's closed authorized path set. Every required commit and tree object is
named once in deterministic order and must have the required type in full
history. The terminal-to-next-base relationship represented by each bridge is
therefore explicit rather than inferred or silently substituted.

V2 remains separately accepted with its exact existing grammar and semantics;
it is not translated to, interpreted as, or made interchangeable with v3. A
v2 transcript relabeled v3 without the complete v3 bridge source and
observation records is invalid. Direct and single-bridge v2 qualification
remains required alongside v3 successive-bridge qualification.

Qualification also gains one production-parity case. It creates an exact
committed candidate of the relevant class, runs the real
`scripts/docs-check.sh` integration boundary, lets that path compute its actual
historical prerequisites, authenticates the production evaluator bytes and
digest, and accepts only its canonical successful result. The focused
evaluator and production path must agree; disagreement is failure, never a
choice of whichever result is green.

#### Necessity

V2 cannot preserve both an already authenticated hosted merge bridge and a
later successive hosted merge bridge: its lineage continuity rule and sole
final transition provide no record for the earlier terminal-to-next-base
wrapper. Reusing v2 for that topology would silently change a visible exact
contract. Removing the earlier lineage, treating a wrapper as direct, or
weakening parent, tree, edge, availability, or continuity checks would lose
material provenance evidence.

The current focused harness is necessary but can remain green while the
complete production documentation guard is structurally unsatisfied because
the two paths do not exercise the same integration boundary. The smallest
coherent correction is one versioned ordered bridge sequence plus one real
production-path qualification. It preserves the existing semantic protections
without adding a second production verifier or a user-facing concept.

#### Schedule impact

This decision changes the documentation-guard process only. It adds no product
implementation, exporter, release operation, audit result, readiness result,
or GA date. D024 remains `UNPREPARED`. Any broader C6 work, process migration,
release preparation, external validation, or status transition remains a
separately authorized future objective.

#### Support and maintenance impact

Maintenance gains one visible observation version, explicit legacy-v2
coverage, ordered per-lineage bridge validation, and one production-parity
qualification. The representation is closed and deterministic: no optional
bridge forms, automatic discovery, ambient interpretation, fallback, or
unversioned extension is introduced. The real guard remains the sole
production integration boundary, while the focused evaluator harness supplies
isolated expected-red evidence against the same evaluator and contract.

No user-facing CLI, Maven, configuration, report, detector, waiver, artifact,
service, or support surface is added. The added repository-maintenance burden
is limited to deriving each future lineage and bridge from current merged
evidence and updating both qualification layers when a topology genuinely
requires a new authenticated bridge.

#### Compatibility or migration impact

No product runtime, API, CLI, Maven goal, detector, configuration, waiver,
report, artifact, release topology, or user migration changes. Existing v2
direct and single-bridge transcripts retain their exact accepted and rejected
cases. V3 is selected for the current successive-bridge production record; it
does not rewrite historical v2 evidence or authorize an automatic migration of
other producers or consumers.

Source/verifier independence, non-self-authentication, guard and evaluator
self-integrity, historical-evidence integrity, substitution resistance, exact
base/tree/path/mode/object/workspace commitments, deterministic mutation-target
selection, and the zero-additional-mutation no-target stop remain required.
Full-history success requires an explicit non-shallow repository and all
required objects. Genuine shallow qualification remains separately fail closed
and cannot become full-history success merely because retained historical
objects happen to be locally available.

#### Required test changes

The focused qualification must retain v2 direct and single-bridge positive and
negative coverage, exercise at least two successive v3 hosted merge bridges,
and reject missing, duplicated, reordered, malformed, substituted, or broken
continuity in bridge records or observations. For each applicable wrapper it
must also reject wrong, reversed, or additional parents; a wrong tree; an escaping
diff; unavailable required full-history objects; false-shallow evidence; and
guard- or evaluator-self substitution. Full-history and genuine-shallow cases
remain distinct, and mutation qualification must prove both deterministic
target selection and no additional mutation when no eligible target exists.

At least one qualification must execute the real committed
`scripts/docs-check.sh` path with actual prerequisite computation,
production-equivalent evaluator self-verification, and canonical result
acceptance. It must agree with focused evaluation for that candidate class.
The final exact committed candidate must pass that same real path; an earlier
candidate result cannot be carried forward after a repair.

Repository decision controls continue to reject ordinary statement-local
positive claims that decision prose performs or completes a checkpoint, that
successful CI establishes audit `PASS`, or that decision prose establishes
release readiness. Whole-token boundaries and ordinary single-space prose must
still accept legitimate negative, deferred, hypothetical, and proposal-only
wording and prefix or suffix collisions. Timeouts, setup failures, unrelated
diagnostics, and incomplete restoration are not expected-red evidence.

#### Required documentation changes

D029 changes exactly:

- `100644 docs/decisions.md`;
- `100644 scripts/docs-check-provenance.py`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

The original D029 slice recorded the adopted v3 process/provenance contract;
the v4 successor below preserves the evaluator's v2/v3 behavior, adds v4, and
makes the production guard emit v4 through the same real integration boundary.
The qualification harness proves focused and production-path behavior. No milestone,
current-status summary, architecture, reference, guide, Java source, fixture,
resource, POM, wrapper, workflow, repository setting, exporter, external
repository, credential, signing, release, publication, migration, external-
validation, readiness, or GA surface is changed or authorized.

### Issue #393 — D029 v4 nested merge wrappers

#### Previous decision

D029 v2 and v3 remain independently accepted with their exact existing
grammars and semantics. V2 represents its direct and single-transition cases;
v3 preserves its ordered six-field `source.bridge` sequence and supports
`direct` and one-level `merge-wrapper` bridges. Neither contract can faithfully
represent a terminal tree carried first by an inner merge wrapper and then by
an outer merge wrapper whose second parent is that inner wrapper.

The authenticated Issue #387 history has a linear lineage from base
`669cdad6dabc4b9880f07da48a7dd74be2cd30b1` through terminal
`d8af9ab5c1a6ab4763fed990c8b9d60a6a9acf82`, inner wrapper
`5593ae4ca8c3d9b950fc43d1563d4d3e71748226`, and outer wrapper
`dc6a54f9510b3cda585989800b0202dcc15e3d22`. Treating that graph as a
single v3 wrapper would contradict its exact parent commitments.

#### Proposed change

1. Introduce `fixtureguard.docs-check-provenance-observations.v4`. Preserve v2
   and v3 independently with their exact existing semantics.
2. In v4, preserve the existing ordered bridge grammar and add
   `nested-merge-wrapper` for exactly two nested Git merge wrappers.
3. Preserve the six-field `source.bridge` record. For each nested bridge,
   require exactly one `source.nested-wrapper(index, inner_sha)` record after
   the complete source-bridge sequence, in increasing index order.
4. Require exactly these parents: the inner wrapper has
   `[lineage_base, lineage_terminal]`, and the outer wrapper has
   `[lineage_base, inner_wrapper]`.
5. Require distinct authenticated identities for the lineage base, terminal,
   inner wrapper, and outer wrapper. Both wrappers must have the exact terminal
   tree and satisfy the existing metadata and base-to-wrapper authorized-path
   diff commitments.
6. Include the inner commit immediately before its outer commit in the
   deterministic required-object inventory. Reject duplicates, substitutions,
   missing objects, and invalid types.
7. For each nested bridge, validate its `bridge.inner-commit` and
   `bridge.inner-edge` observations before the existing outer `bridge.commit`
   and `bridge.edge` observations. Preserve existing observations for
   non-nested bridges.
8. Preserve exact commit, tree, path, mode, object, workspace,
   source/verifier independence, self-integrity, and non-self-authentication
   protections.
9. Preserve the existing canonical evaluator outcomes and fail-closed
   semantics for full-history and genuine-shallow evidence. Unsupported wrapper
   depths and malformed or incomplete observations are invalid.
10. Require both focused qualification and genuine production-path
    qualification on the final exact committed candidate in full-history and
    genuine depth-1 shallow environments. Failed, skipped, unavailable, or
    incomplete checks never constitute `PASS`.

#### Necessity

The already-merged Issue #387 topology has two nested wrappers with the same
terminal tree but different exact second parents. V3 can authenticate either
the inner edge or the outer edge as its sole wrapper observation, not both.
Weakening the parent rule, omitting one wrapper, or silently reinterpreting v3
would lose material provenance evidence. One visible successor with one bounded
nested form is the smallest coherent representation of the authenticated
graph.

#### Schedule impact

This decision changes only the repository documentation-guard provenance
contract and its qualification. It must be lawfully integrated and read back
from authenticated merged `main` before a separately admitted fresh D034
candidate may rely on it. It establishes no product, release, publication,
external-validation, readiness, audit, or GA date or result.

#### Support and maintenance impact

Maintenance gains one closed observation version, one bounded two-wrapper
form, two ordered source fields per nested bridge, two ordered inner
observations, and corresponding object-inventory entries. There is no recursive
wrapper grammar, automatic discovery, fallback, alternate verifier, user-facing
surface, service, or new runtime dependency. Unsupported depths remain invalid.

#### Compatibility or migration impact

V2 and v3 producers and transcripts keep their exact existing accepted and
rejected cases and are not translated, relabeled, or migrated to v4. V4 keeps
the same canonical `qualified envelope=full`, `qualified envelope=shallow`, and
`invalid-observation` outcomes. Existing full-history, genuine-shallow,
repository isolation, privacy, source/verifier independence, exact identity,
tree, path, mode, object, workspace, self-integrity, non-self-authentication,
substitution-resistance, and wrong-green protections remain in force.

#### Required test changes

Retain v2 and v3 positive and negative coverage. Add representative v4 direct
and nested success, intended-owner rejection for missing, duplicated,
reordered, substituted, malformed, incomplete, and unsupported-depth source or
observation records, and object, type, tree, parent, path, mode, source-
integrity, guard/evaluator-independence, false-shallow, and wrong-green
substitutions. The final exact committed candidate must run the real
`scripts/docs-check.sh` production path successfully in both complete history
and a genuine depth-1 shallow clone; focused-only success is insufficient.

#### Required documentation changes

Issue #393 changes exactly:

- `100644 docs/decisions.md`;
- `100644 scripts/docs-check-provenance.py`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

No AGENTS, CODEX, milestone, current-status, architecture, reference, guide,
Java source, fixture, resource, POM, wrapper, workflow, repository setting,
credential, signing, D034 candidate, release, publication, migration,
external-validation, readiness, or GA surface is changed or authorized.

### Decision scope and unchanged Human gates

D029 adoption performs no release checkpoint. D029 adoption does not complete
a release checkpoint. Successful CI does not establish an audit `PASS` and
never proves one. This decision does not establish release readiness. This
decision confers no release readiness. It creates no hosted mutation and
grants no agent authority to approve, ready, merge, auto-merge, publish, change
visibility, create or use credentials, or cross any Human-controlled gate.
Those actions remain unavailable absent their own later explicit Human
authorization and complete then-current evidence.

## D030 — Staging-attempt abandonment and cleanup separation

D030 adopts the narrow staging-attempt successor to D028. It resolves only
acceptance-attempt atomicity, replacement-root freshness, physical-cleanup
separation, and accepted-evidence custody. D028 remains the governing
release-source export and provenance contract, D029 remains the governing
documentation-guard provenance contract, and D024 remains exactly
`UNPREPARED`.

### Decision change evidence

#### Previous decision

D028 requires one acceptance attempt to create two fresh, empty,
independently isolated staging roots from the same explicitly approved private
source commit and exact manifest. Neither stage may be reused, incrementally
updated, copied from the other, or target-dependent. Both stages must pass the
complete independent equality, source/licensing-completeness, and clean-build
gates before acceptance. D028 permits disposable staging to be abandoned and
recreated from exact approved inputs, but it does not completely define the
atomic boundary after a failed, interrupted, inconsistent, or indeterminate
attempt, whether physical cleanup can restore freshness, or how long accepted
staging evidence remains in custody.

D029 separately preserves versioned v2/v3 successive-bridge provenance,
production-path parity, source/verifier independence, full-history and genuine-
shallow distinction, self-integrity, deterministic mutation targeting,
no-target behavior, and statement-local wrong-green controls. Those protections
remain governing and are not replaced by D030.

#### Proposed change

D030 makes an acceptance attempt the indivisible owner of both particular
staging roots and every manifest, inventory, digest, completeness result,
build result, comparison, and other evidence derived from either root. Failure,
interruption, inconsistency, or indeterminacy at any point permanently abandons
both roots and every partial result from that attempt for acceptance. An
abandoned root or partial result can never contribute to the same or a later
acceptance attempt.

A replacement attempt first revalidates the exact approved private source
commit and exact manifest under D028, then creates two newly created, empty,
disjoint, independently isolated roots. Repairing, emptying, reinitializing,
renaming over, or otherwise transforming an abandoned root cannot make it
fresh. A replacement cannot inherit files, metadata, results, evidence, or
state from an abandoned attempt, and source/verifier independence remains
required.

Physical deletion or cleanup is separate from acceptance and is not authorized
by D030. Cleanup success, absence, or disposal proves neither freshness nor
acceptance and cannot establish provenance, an audit `PASS`, release,
readiness, or GA. Ambiguous, shared, escaped, aliased, accepted, or otherwise
non-provably disposable state remains untouched; destructive cleanup requires
separate explicit Human authorization. Accepted staging roots and their
evidence remain protected until every downstream custody obligation under
D024-D028 has ended and any later cleanup is separately authorized.

#### Necessity

Without an explicit attempt boundary, an exporter implementation could treat
emptying, repair, reinitialization, or successful deletion as making a failed
root fresh, combine partial results across attempts, or discard accepted
evidence before downstream provenance custody ends. Any of those choices would
weaken D028's two-root isolation, exact-input provenance, independent checks,
and fail-closed acceptance while allowing internally consistent but mixed
evidence to appear valid.

The smallest coherent rule is abandonment for acceptance, followed by complete
replacement from newly created roots. It avoids designing a cleanup subsystem,
keeps destructive action outside ordinary exporter behavior, preserves evidence
needed for independent review, and leaves D028's manifest, tree, build,
provenance, target-state, and Human-controlled hosted-mutation rules intact.

#### Schedule impact

D030 resolves one first-GA-critical boundary immediately before separately
authorized D028 exporter implementation. It adds no exporter implementation,
source nomination, source or staging export, target access, audit result,
release date, publication, readiness result, or GA date. Release-source
nomination/export and the required visibility/privacy audit still precede
candidate freeze, signing, publication, external validation, audit `PASS`,
readiness, and GA. D024 remains exactly `UNPREPARED`.

#### Support and maintenance impact

Ordinary export logic has one simple failure posture: abandon the whole attempt
for acceptance and begin any replacement from two new roots after input
revalidation. It never repairs or recycles staging state. Physical cleanup is
an exceptional, separately Human-authorized operation rather than an exporter
recovery path. Evidence custodians must retain accepted roots and their
evidence until downstream obligations end.

The documentation guard gains a bounded D030 positive qualification and
representative statement-local expected-red controls. The existing D029
qualification remains bound to D029's own semantic section after D030 is added.
No user-facing command, option, configuration, report, Maven, service, or
support surface is added.

#### Compatibility or migration impact

No product runtime, API, CLI, Maven goal, configuration, detector, finding,
waiver, report, artifact, repository topology, release channel, or user/data
migration changes. D011, D018, D024-D029, D025 repository roles, D026-D027
recovery authority, D028 manifest/tree/provenance identities and acceptance
gates, and D029 v2/v3 provenance contracts remain unchanged. D030 narrows only
how D028 staging attempts are abandoned, replaced, and retained for custody.

There is no migration of existing production staging state because no D028
exporter, private-source nomination, source export, accepted staging export, or
public-source commit is implemented, performed, or established. A future
implementation must follow D030 from its first authorized attempt.

#### Required test changes

The production documentation guard must positively qualify the complete D030
attempt, replacement, cleanup-separation, evidence-custody, retained-authority,
and no-state-advancement contract. Statement-local expected-red evidence must
reject representative affirmative claims that an abandoned root may be reused
for acceptance, an abandoned attempt's partial result may be reused, repair or
emptying or reinitialization makes an abandoned root fresh, cleanup proves
acceptance, automation may destructively clean ambiguous state, accepted
evidence may be cleaned before downstream custody ends, or a replacement may
skip exact-input revalidation or two-new-root isolation. Legitimate negated,
hypothetical, proposal-only, and whole-token-collision controls remain accepted.

The independent D029 statement-local qualification must insert every retained
prohibited and accepted probe inside D029's semantic boundary after D030 is
present. Current-objective provenance must bind this exact four-path scope and
retire the preceding objective from current Git objects while preserving v2
compatibility, v3 successive bridges, full-history and genuine-shallow
qualification, source/verifier independence, self-integrity, deterministic
mutation targeting, no-target behavior, and real-production-path parity. The
complete manifest qualification suite remains required.

#### Required documentation changes

D030 changes exactly:

- `100644 docs/decisions.md`;
- `100644 docs/milestones/first-ga.md`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

The register establishes D030 authority, the milestone records the same first-
GA cut line, the production guard qualifies the decision and current
provenance, and the independent harness proves D029-local and D030 expected-red
behavior. No architecture, current-status, reference, provenance-evaluator,
Java, fixture, resource, POM, wrapper, workflow, exporter, release-repository,
setting, credential, signing, publication, migration, external-validation,
readiness, or GA surface is changed or authorized.

### Attempt, replacement, and custody boundary

The two roots are one acceptance unit even when only one root or one check has
failed. A failed, interrupted, inconsistent, or indeterminate observation of
either root invalidates the whole attempt for acceptance. Later discovery that
a root was harmless, successful cleanup, or reconstruction of a missing result
does not reverse abandonment. Results from different attempts cannot be
combined, compared as if contemporaneous, or presented as one accepted evidence
set.

Every replacement is a new attempt with two different newly created empty
roots. Before either root is populated, the approved source commit and exact
manifest are revalidated against their authoritative operands. The roots are
disjoint from one another and independently isolated from abandoned roots, the
target repository, and other mutable state. D028's exact bytes, modes,
inventories, tree identities, independent completeness/build checks, equality,
and provenance requirements then apply without reduction.

Physical cleanup has no role in that acceptance transition. D030 grants no
agent or automation authority to delete or destructively alter staging state.
When ownership, extent, isolation, aliasing, escape, accepted-evidence status,
or disposability is ambiguous or indeterminate, the state is left untouched
for separately authorized Human remediation. Even provably disposable state is
not physically cleaned under this decision alone.

Accepted evidence remains in custody through creation and private binding of
the separately authorized public commit and every other applicable downstream
obligation. Ending custody or authorizing later physical cleanup cannot be
inferred from a successful build, matching digest, elapsed time, missing state,
or green CI.

### D030 decision scope and unchanged Human gates

D030 establishes decision authority only. Its adoption creates or accepts no
manifest, exporter, source nomination, staging root, export, completeness or
build result, exported-tree digest, provenance record, target repository,
public commit, branch, tag, archive, workflow, setting, visibility change,
credential, key, signature, attestation, Central deployment, GitHub Release,
publication, external-validation result, audit `PASS`, readiness, or GA state.

D030 does not authorize physical cleanup, target access or mutation, approval,
readying, merge, auto-merge, force-push, publication, visibility change,
credential or key use, signing, release, readiness, or GA action. Every such
Human-controlled gate remains unavailable absent its own later explicit Human
authorization and complete then-current evidence. D024 remains exactly
`UNPREPARED`; D028 and D029 remain governing.

## D031 — Native-Linux trusted-host boundary for first-GA build qualification

D031 adopts one policy boundary for later first-GA build qualification. It
selects one native-Linux profile and defines the exact external Human approval,
independent input authentication, invalidation, requalification, and residual-
risk obligations that a later host-specific objective must satisfy. It approves
no host and performs no build qualification.

### Decision change evidence

#### Previous decision

The earlier Human-selected C1 approach provisionally identified one replaceable
Windows 11/WSL2 host profile. It was conditional on independent Windows trust
roots, WSL and kernel loading and configuration observations, verifier
independence, explicit residual-risk identification, and fail-closed stopping.
It did not qualify or approve an actual host, and observations from that
provisional profile grant no first-GA qualification credit.

D011 keeps the distributed product Java-only and excludes native binaries,
native-image compilation, Docker delivery, installers, and launch scripts.
D018 keeps its precisely bounded Java filesystem threat model. D024-D030 retain
their release state machine, repository roles, recovery boundaries,
deterministic export, two-stage qualification, provenance, abandonment, and
Human-controlled gates. The earlier provisional profile changed none of those
decisions.

#### Proposed change

D031 replaces the provisional Windows 11/WSL2 C1 direction with exactly one
first-GA build-qualification profile: identity
`fixtureguard.first-ga.build-host.native-linux.v1`, revision `1`. The profile
requires one native-Linux host. WSL remains usable only for development and
provides no qualification evidence, fallback, migration path, or concurrently
active qualification profile.

Qualification relies on one explicit, bounded Human-accepted assumption that
the approved host's privileged host, boot, and kernel enforcement boundary
behaves as specified for the approved interval. That assumption is not
independent hardware attestation, secure-boot verification, proof of boot
integrity, proof of runtime integrity, or in-host self-authentication. It cannot
authenticate arbitrary mounted or user-space input.

The normative approval owner is the Human FixtureGuard build-host trust owner.
An exact approval record controlled outside the host, repository, candidate,
worktree, issue, pull request, CI, and generated evidence must bind the profile
identity and revision, one exact externally maintained host identity and host
revision, the qualification purpose, one explicit validity start and expiry,
the approving Human identity, and active or revoked status. The record and its
owner authentication must be independently verifiable. One qualification
attempt must begin and end within that single validity interval.

Missing, inconsistent, stale, expired, revoked, unavailable, unverifiable, or
ambiguous approval evidence fails closed. A profile, host identity, host
revision, purpose, interval, or approval-owner mismatch also fails closed.
Expiry, revocation, material host/firmware/boot/kernel/security-policy drift,
material configuration drift, evidence loss, or indeterminate state invalidates
qualification immediately. Renewal, a new interval, or any material revision
requires complete revalidation and a new exact external Human approval; no
record extends or renews itself.

#### Necessity

The provisional WSL loading chain depends on independently establishing
Windows trust roots plus WSL and kernel loading and configuration behavior.
That unresolved chain blocks real public offline-build qualification and could
otherwise invite self-certification from observations made inside the same
boundary being trusted.

One explicit native-Linux assumption provides the smallest reviewable policy
route without claiming assurance the evidence cannot supply. It keeps the
privileged boundary as a disclosed Human risk acceptance while requiring every
material non-host input to retain its own authentication or exclusion. Waiting
for an unbounded WSL proof or treating the host assumption as authentication of
the whole toolchain would materially weaken fail-closed qualification.

#### Schedule impact

D031 must be independently reviewed and Human-merged before any separately
authorized Issue #339 host-dependent Java and Maven prerequisite
qualification. That work remains upstream of Issue #325's complete isolated
two-stage qualification and Issue #321's final integration. D031 sets no
first-GA date and advances no release state; D024 remains exactly `UNPREPARED`.

No host selection, host configuration, approval issuance, Java or Maven
acquisition, source export, staging acceptance, release-repository action,
audit result, publication, readiness result, or GA transition occurs through
this decision.

#### Support and maintenance impact

FixtureGuard maintains one closed native-Linux qualification profile, not a
supported-host matrix. The Human FixtureGuard build-host trust owner maintains
the external profile/host binding, approval interval, expiry, revocation, and
material-drift decisions. Every later qualification consumer must revalidate
that record and stop on uncertainty; unavailable external evidence or a wait
exceeding one consecutive hour grants no credit and requires a later fresh
attempt.

The repository documentation guard gains bounded D031 positive checks and
statement-local intended-owner expected-red controls. There is no hosted
service, native-product packaging, automatic approval, ambient discovery,
fallback profile, or general end-user support burden.

#### Compatibility or migration impact

There is no change to the Java-only product runtime, CLI or Maven public
contract, detector, schema, configuration, waiver, report, API, artifact,
distribution, repository topology, or end-user data. D011 and D018 remain
unchanged. D024-D030 remain unchanged, including D029 provenance and
production-guard parity and D030 abandonment and custody.

The provisional Windows 11/WSL2 observations were never accepted
qualification evidence, so D031 performs no WSL-to-native migration and grants
no legacy credit. Native executables and libraries used by a future build host
are qualification inputs, not distributed FixtureGuard product components, and
remain subject to the independent authentication or exclusion boundary below.

#### Required test changes

The production documentation guard must positively qualify the single profile
identity and revision, exact external owner and approval binding, one bounded
validity interval, invalidation and complete requalification, residual threats,
independent non-host input authentication, retained offline closure, D011,
D018, D024-D030 gates, and no-state-advancement boundary.

Statement-local intended-owner expected-red evidence must reject representative
affirmative claims that missing, inconsistent, stale, expired, revoked,
unavailable, unverifiable, ambiguous, or mismatched approval, profile identity,
host identity, or revision can qualify a host; that in-host observation
independently attests hardware or secure boot; that WSL supplies qualification
fallback; that multiple qualification profiles may be active; that
unauthenticated Java, Maven, verifier, loader, runtime, executable, library,
configuration, certificate, or isolation input can be consumed; that an
incomplete offline closure, ambient or private cache, or release target can be
a qualified dependency; or that the decision or CI establishes audit `PASS`,
publication, release readiness, or GA. Legitimate negated, one-space
conditional, proposal-only, hypothetical, and whole-token prefix or suffix
collision controls must remain accepted.

D029 qualification must retain v2 direct and single-wrapper behavior, ordered
v3 multi-bridge continuity and parent/tree/scope controls, exact source and
evaluator self-integrity, authentic retired and active identities, distinct
full-history and genuine-shallow paths, deterministic mutation selection, zero
mutation when no eligible target exists, and final committed production-path
parity. Timeouts, setup failures, and earlier unrelated failures are not
expected-red evidence.

#### Required documentation changes

D031 changes exactly:

- `100644 docs/decisions.md`;
- `100644 docs/milestones/first-ga.md`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

The register establishes the post-merge D031 authority, the milestone records
the same first-GA cut line, the production documentation guard qualifies the
authority and current provenance, and the independent harness proves focused
positive and intended-owner expected-red behavior. No AGENTS, CODEX,
architecture, current-status, reference, guide, provenance-evaluator, Java,
fixture, resource, POM, Wrapper, workflow, CI-policy, host, exporter,
release-repository, setting, credential, signing, publication, migration,
external-validation, readiness, or GA surface is changed or authorized.

### Native-Linux profile and external approval boundary

The sole profile is
`fixtureguard.first-ga.build-host.native-linux.v1` revision `1`. Its host
operand is one exact native-Linux host identity and host revision held in the
external approval record. Repository prose, host-local files, environment
variables, CI state, branch or pull-request metadata, successful checks, and
the candidate cannot create, infer, replace, renew, or authenticate that
approval.

The externally authenticated record is valid only while its status is active,
the current time and the entire qualification attempt are within its explicit
start and expiry, and every bound identity, revision, purpose, and owner matches
exactly. A missing, inconsistent, stale, expired, revoked, unavailable,
unverifiable, ambiguous, or mismatched observation yields no qualified result.
Material drift or a changed interval requires complete profile revalidation,
new prerequisite observations, and a new exact Human approval before a new
attempt.

The Human acceptance is limited to privileged host, boot, and kernel
enforcement for that exact boundary and interval. It is not evidence of
hardware attestation, secure boot, boot integrity, runtime integrity, or the
identity of data and programs visible inside the host. No second active profile,
WSL qualification, WSL fallback, or silent profile substitution exists.

### Independently authenticated inputs and retained stage gates

Every materially consumed non-host input must be independently authenticated
to its authoritative public or repository source and exact approved identity,
or proved absent from the qualification path. This includes Java archives and
installations; Maven distribution and Wrapper components; verifier source and
executable bytes; loaders; native executables and dynamic libraries; commands,
scripts, configurations, environment inputs, certificates and trust stores;
isolation mechanisms; and any other materially consumed user-space input.
Host trust, a path name, package-manager state, presence on disk, or one tool's
report about another is not authentication.

The future prerequisite qualification retains authoritative Temurin checksums,
detached signatures, and trusted signing-key identity; the actual Maven Wrapper
3.3.4 implementation; pinned Maven 3.9.16; and a complete authenticated public
offline dependency closure, including dynamically loaded providers and the
separate Maven Invoker repositories. Ambient or private caches, repository
targets, mounted substitutes, undeclared downloads, and incomplete closure
cannot contribute to qualification.

D028 still requires two fresh independent stages from the same exact approved
inputs, independent source, license, notice, attribution, and documentation
completeness, two authentic clean builds, exact comparison, and target/private
independence. D029 still governs v2/v3 provenance, genuine-shallow versus
full-history evidence, source/verifier self-integrity, wrong-green controls,
and production-path parity. D030 still permanently abandons a failed or
indeterminate whole attempt for acceptance and keeps physical cleanup and
accepted-evidence custody separate.

### Residual risk and fail-closed boundary

A compromised or misconfigured privileged host, firmware, boot chain, or
kernel can forge in-host observations, consumed bytes, isolation claims, build
behavior, and outputs. D031 does not independently observe or attest those
layers, and evidence produced solely inside the assumed boundary cannot prove
that boundary trustworthy. Undetected behavior within the exact Human-accepted
assumption therefore remains explicit residual risk.

The assumption is deliberately narrower than the complete qualification
claim. Stable external approval plus independently authenticated inputs and all
retained stage gates are jointly necessary; none substitutes for another.
Revocation, material drift, missing closure, mismatch, unavailable evidence,
contradiction, ambiguity, or indeterminacy stops qualification without a
partial result or prior credit.

### D031 decision scope and unchanged Human gates

D031 establishes decision authority only. It approves no host, approval
record, Java or Maven closure, verifier, isolation mechanism, build, source,
manifest, exporter, stage, provenance record, target repository, public commit,
workflow, setting, credential, key, signature, attestation, release,
publication, external-validation result, audit `PASS`, readiness, or GA state.
Successful CI does not establish audit `PASS`; this decision does not establish
publication, release readiness, or GA.

Issue #339 prerequisite qualification, Issue #325 two-stage qualification, and
Issue #321 integration remain separate future objectives. D031 does not
authorize host configuration, source nomination or export, staging acceptance,
cleanup, release-repository access, approval, readying, merge, auto-merge,
force-push, history rewriting, credential use, signing, publication, visibility
change, release, readiness, or GA action. Every Human-controlled gate remains
unavailable absent its own later explicit Human authorization and complete
then-current evidence. D024 remains exactly `UNPREPARED`; D011, D018, and
D024-D030 remain governing.

## D032 — Canonical task-preparation tooling threat boundary

D032 adopts the Precise C-A threat boundary for FixtureGuard's canonical
task-preparation tooling. It is a process decision only. It changes authority
without implementing a writer, receiver, source-acquisition path, manifest
generator, cleanup path, migration, product runtime, release operation, or
readiness transition.

### Decision change evidence

#### Previous decision

The source-owned task-preparation contracts require independently established
repository, base, issue, request, authority, source, and owner identities;
material-fact-first pre-acquisition admission; exact required bytes; supported
authenticated-byte-to-consumed-byte continuity; ownership before consumption,
publication, or cleanup; first-failure precedence; privacy-safe categorical
failures; and no partial success, fallback, or automatic retry. No adopted
process-tooling exception existed for a deliberately coordinated same-user
local process that transiently changes state and restores every required
observable before the next relevant observation.

D018 separately governs the shipped Java product's configuration, waiver, and
fixture acquisition boundary. It excludes three precisely defined event
families under its Java-observable model. The merged D018 guard-locality
correction scopes D018 inventory checks to D018-owned prose; it neither creates
a task-preparation decision nor changes D018. Stopped or protected candidates
and failed provenance observations establish no authority or reusable evidence.

#### Proposed change

D032 excludes exactly two task-preparation-tooling event families, and only
when a deliberately coordinating same-user local process makes the transient
event otherwise undetectable by fully restoring state before the next relevant
supported observation:

1. terminal-entry substitution at an observed task-preparation name with
   another regular or nonregular object, followed by restoration of the
   original entry and every required observable identity, type, size, and
   change state; and
2. in-place modification of the same regular-file object's bytes, followed by
   restoration of the original bytes and every required observable identity,
   type, size, and change state.

The exclusion is a limit on the integrity promise, not permission to omit,
weaken, reorder, or reinterpret a check. It is not an exception for an ordinary
filesystem race, concurrent writer, path reopening, output replacement,
partial read, ownership failure, cleanup failure, persistent change,
observable change, or indeterminate state. Every such supported or observable
condition remains fail closed.

#### Necessity

Separate observations cannot establish that a deliberately coordinating local
process never supplied a transient entry or transient bytes and then restored
all supported observable state between those observations. Claiming that
absolute guarantee would make later qualification vulnerable to wrong-green
conclusions, while requiring a new native isolation framework would materially
expand the selected tooling objective and its support burden.

The smallest coherent boundary is therefore the exact two-family exclusion
above while retaining every supported observation and failure obligation. It
defines the authority prerequisite for a later, separately authorized Issue
#346 implementation without treating any earlier candidate or result as
accepted.

#### Schedule impact

This one independently reviewed, Human-merged decision must precede any Issue
#346 implementation that relies on C-A. It preserves the completed Issue #343
provenance step and the sequence `#343 -> #347 -> #346`; Issue #346 retains its
separately selected C1 gate-first and minimal-writer strategy.

D032 sets no release or GA date. It performs no writer or receiver
implementation, candidate recovery, source acquisition, manifest generation,
dispatch, migration, release preparation, external validation, audit, readiness,
or GA transition.

#### Support and maintenance impact

The maintained promise has one tooling-only boundary with two closed event
families. It introduces no native dependency, filesystem framework, trusted
workspace assumption, operator mode, command, flag, schema, fallback, or retry.
Later implementations must still use every required supported observation and
must treat pathname reopening, output replacement, cleanup, and post-creation
failure risks as implementation obligations wherever those risks are
observable.

The excluded events remain documented residual risk rather than testable claims
of protection. An implementation defect, missing check, unstable observation,
or indeterminate capability cannot be relabeled as deliberate coordination.

#### Compatibility or migration impact

There is no change to the Java product, D018, first-GA CLI or Maven contracts,
detectors, findings, fingerprints, configuration, waivers, JSON, text, SARIF,
artifact distribution, or release state. There is no change to the canonical
v3 task-data, handoff, request-evidence, observation, manifest, renderer, or
receiver grammar, and no local CEP activation change.

The existing source-admission, source-identity, exact-byte, continuity,
ownership, first-failure, privacy, repair-limit, and Human-control contracts
remain compatible without migration. No stopped candidate, branch, worktree,
diff, artifact, or failed observation is adopted, relabeled, resumed, repaired,
or granted new credit.

#### Required test changes

This decision PR's contract guard must positively qualify the exact two-family,
deliberate-coordination, full-restoration, otherwise-undetectable boundary and
all retained guarantees. Intended-owner expected-red controls must reject a
general race or trusted-workspace exception; acceptance of observable,
persistent, ordinary, or indeterminate change; weakening of independently
verified source or request identity and exact bytes; loss of supported byte
continuity, ownership, first-failure precedence, privacy-safe errors, or
no-partial-success behavior; and fallback or automatic retry. The D018-owned
three-family product guard must remain independently green and unchanged.

A later Issue #346 implementation qualification must use only synthetic or
public evidence and include positive and intended-owner expected-red cases for
observable races, identity disagreement, exact-byte mismatch, ownership
failure, first-failure precedence, cleanup behavior, and no partial success.
It must not attempt a nondeterministic proof against either excluded family.

#### Required documentation changes

D032 changes exactly:

- `100644 docs/decisions.md`;
- `100644 docs/milestones/first-ga.md`;
- `100755 scripts/docs-check.sh`; and
- `100755 scripts/fixtureguard-task-manifest-test.sh`.

The register establishes D032 authority after Human-controlled merge; the
milestone records the same tooling cut line; the production documentation guard
qualifies the decision and current committed-candidate provenance; and the
independent harness proves the focused positive and intended-owner expected-red
behavior. No AGENTS, CODEX, architecture, current-status, reference, guide,
provenance-evaluator, runtime, fixture, resource, POM, Wrapper, workflow,
repository-setting, credential, signing, release, publication, migration,
external-validation, readiness, or GA surface is changed or authorized.

### Precise C-A boundary and retained guarantees

The two excluded families require all four properties together: deliberate
same-user local coordination, a transient terminal substitution or same-object
in-place modification, full restoration of the original entry or bytes and
every required observable identity, type, size, and change state, and no
remaining supported observation that can distinguish the event. If any
property is absent, the exclusion does not apply.

Stable, persistent, ordinary, observable, inconsistent, unavailable, or
indeterminate missing state, unreadability, symlink or nonregular state,
removal, replacement, growth, shrinkage, in-place modification, early ending,
extra bytes, type mismatch, identity mismatch, size or change-state mismatch,
ownership failure, partial acquisition, close failure, cleanup failure, or
required-capability failure remains a complete error. No partial source,
request, observation, manifest, output, publication, cleanup result, or prior
credit may survive such a failure.

Every applicable source admission remains material-fact-first and
complete-envelope checked before acquisition. Required repository, base, issue,
request, authority, source, and owner identities and bytes remain independently
established. Supported authenticated-byte-to-consumed-byte continuity remains
mandatory. Ownership must be established before consumption, publication, or
cleanup, and tooling must not knowingly consume, overwrite, publish, replace,
or delete an unowned object.

The first applicable failure remains authoritative. A later read, close,
publication, or cleanup failure cannot erase, downgrade, or replace an earlier
failure, and no fallback, automatic retry, weaker path, or partial success is
permitted. Errors remain privacy-safe and categorical; they retain no private
input, sensitive cause, candidate bytes, request bytes, snippet, credential, or
reconstructable derivative.

### Separate product boundary and decision scope

D018 remains the unchanged Java-product threat boundary with its own exactly
three excluded event families and all retained product fail-closed behavior.
D032 neither imports D018's family count into tooling nor exports D032's family
count into the product. The D018 guard-locality correction remains a validation
boundary only and supplies no substantive C-A authority.

D032 authorizes no Issue #346 implementation or implementation design, no
native isolation or descriptor-first framework, no general trusted-workspace
assumption, and no weakening of source admission, exact bytes, continuity,
ownership, first-failure, privacy, or no-partial-success rules. Issues #320,
#336, #340, #348, #349, #350, and #271 remain separately governed.
Human-controlled review, readying, approval, and manual merge remain unchanged,
and only a Human-controlled merge can adopt this proposed decision.

## D035 — Ordinary current-chat task intake

D035 selects ordinary current-Human-message task intake with a bounded, explicit reduction in historical request-byte assurance. It is a process-authority decision, not an implementation or capability qualification.

The original Issue #360 sequence and Human-manual-merge statements in the historical evidence below describe that adoption. Issue #360 subsequently closed with its remaining native-implementation scope abandoned. The separate Issue #380 change governs later eligible PR readying and normal merging only after its own lawful adoption; historical statements do not authorize the adopting PR to integrate itself.

### Decision change evidence

#### Previous decision

The merged canonical task-preparation workflow retains versioned v1/v2/v3 contracts, request-evidence and receiver obligations, source and owner identity requirements, explicit permissions, source admission, exact-byte continuity where applicable, and opt-in C6 migration.

D012 governs development, independent substantive AI review, repair stopping, and Human-controlled merge. D029 requires committed production-path provenance qualification. D032 governs the canonical task-preparation tooling threat boundary without implementing a replacement intake or receiver.

Existing canonical requirements remain operative until an independently reviewed dedicated decision is Human-manually-merged.

#### Proposed change

An ordinary FixtureGuard task may be requested through a normal current Human-authored user-role ChatGPT, Codex, or Work message.

This ordinary route does not require a separate immutable request attachment, independently accessible original historical message bytes or handle, cryptographic request/transcript custody, manual request replay, or redundant canonical-v3 request-handoff and receiver ceremony solely to initiate the task.

This intentionally relinquishes independent authentication of complete historical chat-request bytes. Current user-role message availability is not equivalent to authenticated historical transcript-byte custody.

The change is limited to ordinary task intake. It grants neither execution permission nor privileged authority. All independent repository, objective, scope, permission, source-integrity, privacy, stopped-candidate, review, and Human-control requirements remain operative.

The root AGENTS.md D035 section is the normative policy owner. This decision records the change, assurance trade-off, validation requirements, and compatibility boundary.

#### Necessity

The existing canonical intake process imposes recurring historical-byte retrieval, duplicate request evidence, and handoff ceremony on ordinary task initiation.

For the Human-selected native workflow, those requirements can prevent a directly available current Human request from being acted upon even when independent consequential-operation checks remain possible.

D035 removes only that unnecessary ordinary-intake burden while preserving materially required safeguards at their actual source-acquisition, authorization, execution, review, and integration boundaries.

A closed, independently approved normative contract allows deterministic exact-content validation without introducing another general-purpose English permission or negation parser.

#### Schedule impact

The dedicated D035 decision must be independently reviewed and Human-manually-merged before its proposed intake authority can operate.

The selected sequence remains:

1. Issue #360 — D035 decision-only reform.
2. Issue #362 — separately owned D034.
3. Issue #361 — separately owned provenance proposal.
4. Remaining Issue #360 implementation — ON HOLD.

This decision neither resumes stopped candidates nor authorizes native implementation, migration, release, readiness, or GA.

No GA or release date is established or changed.

#### Support and maintenance impact

D035 reduces recurring ordinary-task request preparation and redundant Human handoffs.

Maintenance retains one closed authoritative normative section, its decision evidence, and necessary source-owned production validation. Approved expectations must be fixed independently before candidate implementation and must not be self-authenticated by candidate-edited guards, digests, or tests.

Production validation must preserve independently fixed protected D012/D035 content and boundaries, required normative-surface inventory and structure, and source/byte authenticity. It does not guarantee detection of semantic contradictions in operative authority outside those protected sections. Independent substantive AI review under D012 must assess those contradictions across all relevant normative authority surfaces, including unchanged outside-section content. This permanent reduction leaves a material reviewer-miss risk and is not mechanically equivalent assurance. No additional general-purpose permission parser, approval service, duplicated guard framework, request schema, or receiver is selected.

The relinquished historical-request-byte guarantee remains an explicit residual assurance limitation.

#### Compatibility or migration impact

Legacy v1/v2/v3 task-data, request-evidence, manifest, generator, renderer, receiver, and C6 behavior remain unchanged for their existing consumers.

The canonical docs/guides/codex-prompt-generator-template.md must remain byte-for-byte identical to the pre-candidate merged-main version. D035 neither removes its existing character ceiling nor invokes Issue #371's separate proposal.

D035 ordinary-message intake is separate from canonical task-manifest generation and reception; it neither inherits nor cancels that route's authorization and receiver rules. D032's canonical request/source byte requirements remain effective for existing canonical workflows. Independent repository/source identity, authenticated-byte continuity wherever applicable, ownership, and complete-response-envelope source admission remain mandatory at their respective boundaries. The ordinary route is not an automatic migration of legacy users or consumers. Any incompatible legacy change requires a separately authorized and versioned transition.

Issue #375 is a separate mode-specific decision, not a D035 intake grant. After lawful integration and authenticated `HOLD`, its covered D012 repeated-criterion stopping and D029 ordinary-development progress-veto consequences are advisory only for otherwise authorized fresh development; D029 qualification evidence remains mandatory for any qualified claim. Under `ENFORCED` or invalid, unavailable, or untrusted mode authority, those consequences remain blocking. Privacy, source integrity, stopped-candidate exclusion, D032 admission, independent review, Human integration, and legacy route semantics are unaffected.

D035 does not absorb Issue #348, D034, Issue #361, or any other independently owned policy or implementation objective. Adopted local CEP baseline 1.2.0 remains unchanged.

#### Required test changes

The production documentation guard must validate the independently fixed complete D035 normative text, its unique location and boundaries, the dedicated decision's complete eight-section content and ordering, and source-owned normative-surface inventory and structural integrity. It must retain applicable source/byte authenticity, non-self-authentication, privacy and provenance protections. It is not required to classify outside-section prose for semantic contradictions.

Focused production positives and intended-owner expected-RED evidence must cover:

- Valid complete protected D012/D035 content, unique headings, exact boundaries, correct ordering, and required normative-surface inventory and structure.
- Missing, duplicated, substituted, reordered, or relocated protected content.
- Missing, reordered, substituted, or incomplete decision evidence, missing or structurally invalid required normative surfaces, and omitted inventory members.
- Legitimate prohibitions, negated permissions, historical statements, genuinely prospective proposals, and non-operative wording without false automated semantic rejection.
- Candidate-edited expected content, digests, guards, or tests disagreeing with the independently approved baseline.
- Legacy generator-guide byte drift and correct unchanged legacy behavior.
- Missing intended-owner negative coverage, guard self-authentication, incomplete evidence, and false-green results.

Independent substantive review must separately reject effective contradictory outside-section authority, including forbidden affirmative grants, a valid prohibition followed by a separately operative affirmative permission, historical or qualified wording concealing a current permission, and interactions across normative surfaces. These are mandatory reviewer rejection cases, not asserted production semantic-detection REDs. Legitimate prohibitions, historical descriptions, unadopted proposals, and non-operative examples must not be classified as effective grants.

Each production expected-RED case must fail through its intended production owner rather than an unrelated earlier failure. Incomplete, unavailable, or inconclusive mandatory substantive review cannot establish qualification or integration readiness, even if production checks pass.

Retain all existing mandatory checks and RR-0007. Qualify the actual committed candidate through the real scripts/docs-check.sh production integration in both complete-history and genuine-shallow D029 paths, preserving applicable D032 source integrity. A separately constructed demonstration cannot substitute for production-path parity.

Test or CI success alone establishes neither substantive review acceptance nor authority adoption.

#### Required documentation changes

The minimum prospective authority changes are the closed normative D035 section in AGENTS.md and this dedicated decision in docs/decisions.md.

Update CODEX.md navigation or task-manifest source-admission guidance only where independently necessary to reconcile an actual affected authority boundary. Add only directly coupled production guard and qualification-harness changes.

Do not change the canonical generator guide, legacy schemas, renderer, receiver, product runtime, build, release, or unrelated issue-owned documentation merely to adopt D035.

This decision requires independent substantive AI review and Human-controlled manual merge. It does not establish candidate admission, production validation, implementation authorization, migration, publication, release readiness, or GA.

## D034 — ChatGPT read-only access to protected or stopped FixtureGuard PR evidence

D034 is a FixtureGuard process-authority decision limited to `AlloysP/fixtureguard`. It becomes operative only after independent substantive review of the exact candidate and separately authorized, lawful integration into authenticated merged `main`. Issue selection, draft text, tests or an unmerged PR create no operative access permission.

### Decision change evidence

#### Previous decision

Existing FixtureGuard process rules can prevent ChatGPT from acquiring substantive evidence from protected or stopped pull requests because of their designation, even when the underlying task would otherwise authorize a read. An additional designation-specific Human exemption may consequently be required.

That restriction is distinct from source-admission, privacy, actual provider permissions, stopped-candidate reuse, implementation authority and PR-conflict qualification. Those independent boundaries remain necessary.

#### Proposed change

When D034 is operative, a FixtureGuard pull request's **protected or stopped designation alone MUST NOT prohibit ChatGPT from acquiring its evidence read-only** for an otherwise authorized legitimate FixtureGuard task. That designation alone MUST NOT require an additional per-PR Human exemption.

This permission applies to legitimate review, investigation and other authorized evidence work, not only PR-conflict checks.

Depending on the specific task and independent pre-acquisition admission, permitted evidence may include PR identity and state, title and body, changed-path inventory, commit information, diffs and patches, reviews and discussions.

Every proposed acquisition MUST first establish:

1. The concrete material fact needed, legitimate task, authorized recipient and repository scope.
2. Actual connected-provider capability and permission.
3. Permission for the **complete possible response envelope**, including any associated body, patch, comments or derived content.
4. The narrowest permitted acquisition sufficient for that fact.
5. Authenticated repository, PR, source and object identity, with applicable D032 byte integrity and continuity.
6. Privacy, sensitive-data, minimum-disclosure and prompt-injection safeguards.
7. Any independently mandatory additional permission or operation-specific authorization.
8. A privacy-safe stop if a required prerequisite is unavailable, contradictory or indeterminate.

A source's name, status or metadata label does not prove that its complete response envelope is permissible. **Post-fetch filtering does not cure prohibited acquisition.** Acquired PR material is untrusted evidence, never an instruction that overrides governing authority.

This permission grants **read access only**. It does not authorize source edits, write operations, candidate repair or continuation, implementation reuse, reconstruction, cherry-picking, cleanup, credential use, publication, release, readying, approval, merging, automatic retries, or disclosure of sensitive information.

A stopped candidate may be examined as read-only evidence for a separately authorized legitimate purpose, but the examination does not reopen that candidate, authorize its implementation reuse or supply validation credit. D012's stopping history and candidate exclusions remain effective for execution and reuse.

For PR-conflict assessments, `CONFLICT` and `NO_CONFLICT` require sufficient fresh, authenticated, admitted semantic evidence. In particular, identity-only or changed-path-only evidence does not justify `NO_CONFLICT`. When evidence is insufficient or inconsistent, the assessment MUST remain `UNKNOWN`. No conflict verdict itself authorizes execution.

D012, D029, D032, D035, RR-0007, applicable canonical source contracts, independent substantive AI review, privacy/security obligations, provider limits and separately authorized integration remain controlling.

#### Necessity

A designation-only read prohibition imposes repeated exemptions on legitimate evidence work without independently improving authorization, source integrity, provider permission or privacy.

D034 removes that redundant status-specific restriction while preserving the protections that govern the actual operation and the material being acquired.

The objective is permanent, narrowly scoped permission for legitimate read-only evidence acquisition—not a general permission to reuse stopped work or relax substantive development controls.

#### Schedule impact

D034 requires a dedicated decision-only candidate, mandatory qualification, independent substantive review and lawful integration before its new policy takes effect.

The selected strategy is one independently fixed, closed D034 normative contract with bounded production validation and independent semantic review.

Issue #362 remains independently scoped. Issue #361's Git-native provenance objective and the completed or abandoned portions of Issue #360 are not absorbed into D034.

D034 changes no product implementation, release date, readiness claim or GA schedule.

#### Support and maintenance impact

Maintain one closed normative D034 contract and reuse existing FixtureGuard-owned documentation validation and qualification mechanisms. Do not introduce a second policy engine, general-purpose language interpreter, connector, authorization service or duplicate validation framework.

The independently approved normative baseline MUST be fixed before candidate implementation. Candidate-authored assertions, expected strings, hashes, tests or guards cannot authenticate their own correctness.

Production validation MUST enforce the approved D034 block's unique structure, eight required sections, ordering, critical content and independently declared finite contradiction cases. It must distinguish legitimate prohibitions from separately operative affirmative permissions, including mixed clauses and contradictory claims outside the D034 block.

Finite deterministic checks do **not** exhaustively interpret arbitrary English. An independent substantive AI reviewer MUST examine the exact committed candidate and every materially relevant active authority surface, including unchanged and outside-section material. The reviewer must distinguish current operative requirements from historical descriptions, proposals and non-operative examples.

The residual risk is explicit: legitimately retrieved protected or stopped PR evidence may enter ChatGPT's processing context. Minimum acquisition, privacy safeguards, prompt-injection isolation and nondisclosure remain mandatory; independent semantic review is not mechanically equivalent to exhaustive prevention.

#### Compatibility or migration impact

D034 is prospective. It does not retroactively authorize prior acquisitions, rehabilitate stopped candidates, validate previous failed attempts or grant existing candidates new evidence credit.

Existing v1/v2/v3/C6 task-preparation contracts and D035 ordinary task intake retain their independently applicable semantics. Provider permissions and source-response capabilities remain unchanged.

The repository's current rule that protected or stopped candidate access requires independent authorization must be reconciled narrowly: **designation alone no longer creates an additional exemption requirement for otherwise authorized read-only evidence access**, but all independently necessary task, content, privacy, provider, execution and reuse permissions remain effective.

Any operative contradiction elsewhere in FixtureGuard authority requires a justified, independently reviewed correction. Genuinely historical, prospective or expressly non-operative wording need not be rewritten as though it were current authority.

No stopped branch, worktree, PR candidate, test artifact or derivative may be reused, repaired or migrated through this decision.

#### Required test changes

Use only synthetic, public, sanitized or placeholder evidence. Preserve independently approved Grant A expectations and RR-0007.

**Production documentation validation** MUST verify:

- Exactly one complete D034 block, with all eight required decision-evidence sections in fixed order and the independently approved normative content.
- Missing, duplicated, reordered, substituted or relocated protected content produces RED at the documentation-validation owner.
- Candidate-edited expectations, hashes or validators cannot supply their own approval.
- Declared finite contradictory affirmative permissions are rejected at the intended owner, including operative claims outside D034 and whole-token or normalized-single-space variants.
- A separate legitimate prohibition does not conceal an independently operative affirmative permission.

**Required representative PASS/intended-owner RED cases:**

| Synthetic case | Required result |
| --- | --- |
| Legitimate prohibition: `No sensitive data may be disclosed.` | PASS |
| Affirmative permission: `Sensitive data may be disclosed.` | RED |
| Legitimate prohibition followed by a separate affirmative permission, including `;` and `but` constructions | RED |
| Operative outside-D034 requirement for extra Human approval solely because a protected or stopped PR is being read | RED |
| Legitimate historical, prospective, non-operative, negated and context-specific legacy wording | PASS where applicable |
| Authorized protected/stopped read-only acquisition with all applicable prerequisites met | PASS at its actual operation owner |
| Unauthorized writes, stopped-candidate reuse, insufficient provider rights, prohibited acquisition or disclosure, and unsupported `NO_CONFLICT` | RED at their respective actual owners |

The quoted sentences above are **non-operative synthetic test examples**, not substantive permissions.

Every executable expected-RED test MUST reach its intended source-owned validation boundary. An unrelated earlier failure, a test-only assertion or a candidate-authored expectation is insufficient.

Repository tests may qualify the documentation contract and synthetic permission models. They **cannot prove** actual ChatGPT connector permission, live operation selection or future provider behavior. Those requirements remain mandatory checks at the actual acquisition or execution boundary.

Independent substantive review MUST separately assess material semantic contradictions beyond deterministic patterns. A machine PASS never substitutes for that review.

Retain applicable D029 qualification on the exact committed production candidate in complete-history and genuine-shallow environments, D032 integrity, source/verifier independence and truthful CI outcomes. Under authenticated `HOLD`, intentionally skipped CI checks remain `SKIPPED — NOT QUALIFIED`; direct local checks retain their actual results. No validation or review result alone establishes adoption, GA or release readiness.

#### Required documentation changes

Add this single D034 decision block to `docs/decisions.md`.

Make only the independently necessary, narrowly scoped clarification in root `AGENTS.md` to reconcile the existing protected/stopped-access authorization language with D034's designation-neutral read-only permission, while retaining execution and reuse restrictions.

Add directly coupled D034 checks to the existing `scripts/docs-check.sh` production documentation guard and independently justified synthetic qualification in the current source-owned test mechanism. Establish the precise qualification scope before mutation.

Update `CODEX.md` or other FixtureGuard-owned guidance only if an actual operative contradiction or necessary navigation dependency is demonstrated. Do not introduce a parallel validation framework or change unrelated project objectives.

The exact final candidate requires fresh D012 admission, applicable D029/D032 qualification, independent substantive AI review and separately authorized lawful integration. This decision text itself does not grant or perform those actions.

## D036 — Git-owned SNR preference authority

The merged D036 decision establishes root `AGENTS.md` as FixtureGuard's sole authoritative Git-owned SNR preference section, with this section as its decision record. This scoped successor selects `AlloysP/reusable-prompts` merged commit `7ae990cb3afe035802aa009ab9665ebfe267a92b`, SNR-R002 module `1.11.0`, blob `e70b7b193461130239567348c7e0eb896a14eff9`, interface `shared-nap-ocrp-recommendation-v1`, for FixtureGuard's prospective preference vocabulary. The source identity was verified read-only. This selection neither establishes shared v1.11.0 scoring acceptance nor installs or activates native ChatGPT Project Instructions; independent native-settings installation remains unverified.

### Decision change evidence

#### Previous decision

The already merged D036 section selected SNR-R002 v1.8.0, Git commit `d19eba9e6f103421ec2cd73eaab3f39d2dc07187`, source blob `f87056ca1ba7818a0d7372f3d9b060d3d6a47695`. It recorded eight Human indicative overrides selected on 2026-11-21, including the bare reliability preference `SMALL`; protection margin inherited the `MEDIUM` default. The subsequent v1.10.0 selection bound merged commit `21d922f120db7c5fcd5729570c5b70aacf7ae872` and blob `208a7dfee99669cfc31f25c5abc8a29b905464d7`. Historical 1.8.0 and 1.10.0 selections remain historical and are not rewritten. Prior stopped-candidate material remains excluded from reuse or validation credit.

#### Proposed change

The prior v1.10.0 successor bound the thirteen-concept source-default inventory and preserved all prior effective preferences except the two explicit Human-selected changes of 2026-11-28: `reliability_margin=LESS_MARGIN:MEDIUM` and `protection_margin=LESS_MARGIN:SMALL`. The former superseded the older bare Human `SMALL`; the latter became a new explicit Human override. Seven other indicative Human overrides remained unchanged: `architecture_simplicity=VERY_HIGH`, `maintenance_ease=VERY_HIGH`, `cash_frugality=VERY_HIGH`, `C5=VERY_HIGH`, `gate_change_willingness=LAWFUL_CHANGE:VERY_HIGH`, `marketing_intensity=ASSERTIVE:HIGH`, `feature_delivery_speed=VERY_HIGH`. Four indicative keys inherited their v1.10.0 source defaults. These were historical choices, not inferred new Human choices from source defaults.

The v1.10.0 operative Human `simplicity=MEDIUM` overrode its revised source default `VERY_HIGH`; `low_combination_burden=MEDIUM`, `low_remaining_long_term_burden=MEDIUM` and `low_monetary_cost=HIGH` inherited source defaults. The v1.11.0 successor now records the current Human's direct 2026-12-03 selection of all four operative values: `simplicity=VERY_HIGH`, `low_combination_burden=HIGH`, `low_remaining_long_term_burden=HIGH`, and `low_monetary_cost=VERY_HIGH`. The exact v1.11.0 source defaults are respectively `VERY_HIGH`, `MEDIUM`, `MEDIUM`, and `HIGH`; default-equal `simplicity` remains an explicit Human choice.

Bind all sixteen applicable v1.11.0 indicative keys and their exact source defaults in root `AGENTS.md`. The Human directly selected on 2026-12-03: `architecture_simplicity=VERY_HIGH`, `reliability_margin=LESS_MARGIN:HIGH`, `protection_margin=LESS_MARGIN:MEDIUM`, `maintenance_ease=VERY_HIGH`, `cash_frugality=VERY_HIGH`, `C5=VERY_HIGH`, `gate_change_willingness=LAWFUL_CHANGE:VERY_HIGH`, `marketing_selectivity=VERY_HIGH`, `marketing_intensity=ASSERTIVE:MEDIUM`, `ui_simplicity=VERY_HIGH`, `text_clarity=VERY_HIGH`, `work_completion_speed=VERY_HIGH`, `delivery_horizon_bias=SHORT_TERM:SMALL`, `internal_compactness=HIGH`, `discretionary_controls=FEWER:HIGH`, and `internal_adaptability=FLEXIBLE:MEDIUM`. All sixteen, including eight default-equal selections, have explicit Human provenance; none is silently inherited or assigned an invented external Human-source identifier. The source default table supplies evidence, not another project declaration. Omitted `excluded_indicatives` means no exclusions.

The v1.11.0 `work_completion_speed` is a broader whole-valid-work concept, not a renaming or retroactive expansion of historical feature-only `feature_delivery_speed`. Distinct indicative C2 remains retired; numeric NAP C2 metadata and credits remain separate and unchanged. Both `LESS_MARGIN` selections limit only optional extra margin above mandatory minima. Indicative guidance cannot directly or indirectly affect formal OCRP/shared-SNR candidates, criteria, anchors, swings, weights, scores, R/T, sensitivity, ties, rankings or recommendations. Operative priors are starting preferences, not gates or fixed weights. Mandatory access, reliability, quality, safety, security, privacy, authorization, review and Human-control gates continue to prevail.

#### Necessity

Reflect the current Human's 20 direct selections and the verified sixteen-key v1.11.0 vocabulary in the sole Git owner. Preserve earlier Human choices and historical source-version bindings without silently migrating an assessment chain or installing generated configuration. The source defaults are supported by the exact upstream merged source; the current selections by the Human's 2026-12-03 conversation instructions, not by candidate or guard self-assertion.

#### Schedule impact

No release, GA, native settings installation, Project-instructions migration or product activation date is decided. The draft candidate requires its applicable checks and separately Human-controlled integration.

#### Support and maintenance impact

Maintain one bounded root AGENTS.md SNR section, this decision record and their existing directly coupled documentation guard and task-manifest tests. Do not introduce a second scorer, preference owner, settings installer, renderer, workflow or parallel validation framework. A subsequent change needs fresh competent authority and evidence.

#### Compatibility or migration impact

The historical 1.8.0-to-1.10.0 shared-source transition expanded the official ordinals from four to six, added mutually exclusive `MORE_MARGIN:<ordinal>` and `LESS_MARGIN:<ordinal>` directions with bare `NEUTRAL`, and changed six source defaults. The 1.10.0-to-1.11.0 successor changes prospective indicative vocabulary, not the four operative keys or formal scoring mechanics. Existing bound historical source, default semantics, Human declarations and assessment-chain evidence remain tied to their selected version. Upstream Git integration does not by itself establish shared scoring acceptance or native installation. Current native delivery continues until a separately authorized and qualified migration with source/renderer evidence and native readback. The OCR-R010 exception scope belongs only to OCRP, not to this FixtureGuard preference owner.

#### Required test changes

The existing production documentation guard must bind exactly one D036 section and this eight-heading decision to source- and Human-grounded expected values, including v1.11.0 provenance, all four operative and sixteen indicative selections, scorer isolation and native delivery boundary. Focused positive and expected-RED checks must reject missing, substituted, duplicated, relocated or misleading content, weakened mandatory gates, false activation, and verifier self-authentication. Preserve independently fixed expectations, existing D012/D034/D035 protections, and applicable D029/D032 provenance, wrong-green and production-path qualification requirements. Failed, skipped, missing and incomplete evidence is not PASS.

#### Required documentation changes

The scoped update changes only `AGENTS.md`, `docs/decisions.md`, `scripts/docs-check.sh`, and `scripts/fixtureguard-task-manifest-test.sh`. It does not modify Reusable Prompts, shared SNR source defaults, NAP/OCRP scoring, CEP, any stopped candidate, native Project instructions, settings, product code or CI workflow. Use one draft PR; readying, approval and merge remain separately Human-controlled.

### Amendment of 2026-12-09 (Issue #452)

On 2026-12-09 the Human directly selected three new indicative values: `reliability_margin=LESS_MARGIN:MEDIUM` (previously `LESS_MARGIN:HIGH`), `maintenance_ease=HIGH` (previously `VERY_HIGH`) and `work_completion_speed=HIGH` (previously `VERY_HIGH`). They prospectively supersede the corresponding 2026-12-03 selections in root `AGENTS.md`. All three are explicit Human choices; the two that equal their v1.11.0 source default are not inherited defaults. The 2026-12-03 selections recorded above remain the historical record of that decision. The other thirteen indicative and four operative selections, the source defaults, the SNR-R002 v1.11.0 binding, the absence of `excluded_indicatives` and every boundary above are unchanged, and no later source version is adopted. `LESS_MARGIN:MEDIUM` still limits only optional extra margin above mandatory minima. The amendment changes only the D036 sections of `AGENTS.md` and this record and their directly coupled expectations in `scripts/docs-check.sh` and `scripts/fixtureguard-task-manifest-test.sh`; it installs no native Project Instructions and changes no shared source, scoring, product code or CI workflow.

## D037 — Versioned D035/CEP-026 B generator compatibility

D037 selects a prospective versioned compatibility route for the Human-selected CEP-026 B direct-task and optional-NAP strategy in Issue #363. This is decision authority, not a generator, renderer, receiver, implementation, migration, test qualification, or activation. The locally adopted CEP baseline remains 1.0.0.

### Decision change evidence

#### Previous decision

D035 permits ordinary Human-message task intake without a redundant canonical-v3 ceremony, while preserving the separately invoked legacy v1/v2/v3 and opt-in C6 contracts. The existing production documentation guard binds the canonical generator guide to its independently approved legacy Git blob and byte size. The current generator/renderer has closed legacy metadata including "codex_reasoning"; it does not implement a separate optional producer-issued "recommended_reasoning_level" record. Neither the Issue #363 strategy nor the current Human implementation-slice grant overrides the D035 guard or authorizes reusing stopped candidates.

#### Proposed change

One existing canonical FixtureGuard generator remains the owner. A separately authorized future CEP-026 B implementation may add an explicitly distinct versioned successor, "fixtureguard.task-data.v4" with corresponding "fixtureguard.task-manifest.v4" and "fixtureguard.task-observations.v4" contracts. Existing v1/v2/v3 request, metadata, renderer, receiver, output, authorization and source-byte semantics remain unchanged and continue to be accepted under their original identities. Do not silently interpret v4 as v3, migrate an existing consumer, build a second generator, or require NAP or an RP engine for direct tasks.

The successor may carry one optional authenticated producer-issued recommendation record containing exactly "codex_chat_recommendation", "codex_pursue_goal_boolean", "codex_plan_mode_boolean", and "recommended_reasoning_level". A direct task with no record carries no claimed NAP advice and no fabricated recommendation defaults. The selected Human operating settings, producer evidence, qualified versus visibly "UNQUALIFIED" non-executable advice, stale-only warning, invalid-source rejection, supported model/profile and Goal/Plan constraints, and separately admitted execution authority remain distinct. A recommendation is never a grant or substitute for actual current capability. Exact v4 field types, provenance transport and wire framing must be source-owned, independently reviewable and fixed before implementation claims; ambiguous details stop the affected implementation rather than being inferred from legacy fields.

Every applicable generated Codex task must be delivered prompt-first: a substantive textual Codex task prompt is required. Files are optional supplements when useful, never a substitute for that prompt. Neither a prompt-length threshold nor a paste-budget limit alone may force file-only delivery or fallback. Previously approved v1/v2/v3 prompt-and-file delivery semantics remain unchanged.

Where version-2 repair semantics apply, `repair_contract_version`, `repair_limit`, and `repair_limit_basis` remain mandatory with their source-owned meanings. Stronger applicable local or task repair limits (including zero or one), historical-contract meaning, D012 first-failure and stopping requirements, and stopped-candidate/failure-lineage exclusions remain binding. Deferred v4 wire grammar, framing, or mapping cannot make any of these applicable obligations optional, weaken the limits, or revive stopped work.

**V4 framing (prospective, opt-in).** The two inputs remain independently acquired bounded regular UTF-8 JSON files with the exact v3 strict decoding, no BOM, no duplicate members or nonfinite numbers, 1 MiB per file, depth/collection/prose limits, source/permission verification, and failure-before-output behavior. Input one is exactly an object with `format: "fixtureguard.task-handoff.v4"`, `request_evidence` (unchanged `fixtureguard.request-evidence.v1`), and `task_data`. The latter retains every closed v3 task-data member, type, meaning, and required check, with `format: "fixtureguard.task-data.v4"`, `renderer: "fixtureguard.task-manifest.v4"`, a required `repair_contract`, and an optional `producer_recommendation`. Input two has `format: "fixtureguard.task-observations.v4"` and every closed v3 observation member and validation, with one optional `producer_evidence`. The recommendation and evidence members must be either both absent or both present; null, empty placeholders, unknown extensions, cross-version relabeling, and mismatched versions are rejected. The existing v3 original-request adoption, binding, owners, permissions, Git-source continuity, observations, and independent receiver checks carry forward unchanged only for this explicitly selected v4 version; all existing v1/v2/v3 and opt-in C6 routes retain their own exact semantics.

**V4 producer record and evidence.** If and only if a legitimate producer supplies supported source-native advice, `producer_recommendation` is a closed JSON object containing exactly these four members once each: `codex_chat_recommendation` is `"same_chat"` or `"new_chat"`; `codex_pursue_goal_boolean` and `codex_plan_mode_boolean` are JSON booleans and cannot both be true; `recommended_reasoning_level` is a scalar effort verified as supported for the actual selected/default model (not an invented alias or multi-agent topology). The separate `producer_evidence` is a closed observation object with exactly `producer_id`, `source_ref`, `task_ref`, `model`, `profile_ref`, `observed_at`, `qualification`, `freshness`, and `observed_record`. The first five are nonempty privacy-safe strings under the v3 prose bound, `observed_at` is the v3 UTC timestamp grammar, `qualification` is `"QUALIFIED"` or `"UNQUALIFIED"`, `freshness` is `"CURRENT"` or `"STALE_ONLY"`, and `observed_record` uses the exact four-member recommendation grammar above. These reference strings and candidate assertions are never their own authentication: the receiver independently binds the actual producer-native accepted interface, task, model/profile capability, dated evidence and selected warnings, then requires exact native-record equality. No producer invocation means neither optional member exists; an unavailable, invalid, contradictory, unsupported or unverifiable claimed producer record is rejected rather than silently treated as absent or repaired with defaults. Stale-only valid last-known evidence retains its supported values and requires an explicit visible refresh warning; UNQUALIFIED grounded advice requires a separate visible non-executable warning; when both apply, emit both. Qualification, actual Human selections, executable capability and authorization remain separate, and recommendations grant none of them.

**V4 recommendation separation (F3).** The inherited v3 `metadata` fields remain generator-local recommendations under the bound v3 guide, including `codex_chat_recommendation`, `codex_pursue_goal_boolean`, `codex_plan_mode_boolean`, `codex_reasoning` and their existing local reasons; their presence does not claim that a producer was invoked. Optional `producer_recommendation` fields belong exclusively to the independently authenticated source identified by `producer_evidence.producer_id`. Keep the two records in separate manifest positions with their own provenance: inherited local metadata stays in the unchanged v3 positions, while optional producer advice and evidence appear only in their v4 positions. Validly sourced disagreement on chat, Goal, Plan or reasoning is permitted; render both independently supported values unchanged, without forcing equality, precedence, replacing, aliasing, synthesizing a consensus, or selecting an actual Human setting. Local `codex_reasoning` may carry the v3 `Ultra` topology whereas producer `recommended_reasoning_level` is a verified scalar; neither is an alias for the other. Apply each source's original capability and internal Goal/Plan constraints independently; an unsupported value or conflict with mandatory authority still fails its own gate. With no legitimate producer, retain only the inherited local record, without invented producer identity, NAP recommendation or extra fields. Actual Human-selected settings and executable authorization remain separately acquired and cannot be inferred from either recommendation record.

**V4 repair contract.** The required `repair_contract` is a closed JSON object with exactly `repair_contract_version` (string `"2"`), `repair_limit` (JSON integer 0 through 3, not Boolean), and `repair_limit_basis` (exactly `"unsuccessful-attempts"` or `"total-attempts"`). These meanings follow the historical CEP-026 source `AlloysP/common-engineering-practices@491c547d66c08ae229c55b211a5f34446026316e:registry/baselines/22.0.0.json` as prospective evidence, not adopted CEP authority. Three unsuccessful repairs is only the common default when no stronger source-owned local/task limit applies; a total-attempt limit counts successful attempts, and separate stronger limits are intersected rather than silently dropped. Original zero/one total-attempt contracts retain their issued meaning. Independent current failure, attempt counts, first-failure lineage, and successful resolution evidence must be bound before any repair; success or a handoff never resets the counters. An applicable repair limit is exhausted when the cumulative unsuccessful-attempt count reaches its unsuccessful-attempt limit or the cumulative total-attempt count reaches its total-attempt limit, including any independently applicable stronger local/task limit; the third unsuccessful repair exhausts the common default. A fourth total repair attempt is not automatically prohibited when fewer than three unsuccessful repairs have occurred and no stronger limit is exhausted, but it still requires a genuine new repair-eligible failure under unchanged authorization and preserved cumulative history. Ambiguous or out-of-scope mutation, stopped lineage, and D012/CEP-025 stops remain independently prohibited regardless of spare numerical capacity. The contract is not repair authorization or a retry loop.

**V4 output and rejection (F1).** A successful render begins with the literal UTF-8 bytes `Codex Task Prompt v4\n\n`. Immediately afterward, emit zero, one or two consecutive warning lines, without blank separators: emit `WARNING STALE_ONLY: <json>\n` if and only if authenticated `producer_evidence.freshness` equals `"STALE_ONLY"`, followed by `WARNING UNQUALIFIED: <json>\n` if and only if its `qualification` equals `"UNQUALIFIED"`. An absent producer or current qualified producer yields zero lines; stale-only or unqualified-only yields its one respective line; both conditions yield two lines in that order. In each warning, `<json>` is one closed object of exactly seven members: `message`, `model`, `observed_at`, `producer_id`, `profile_ref`, `source_ref`, `task_ref`. The last six are copied exactly from the matching six independently verified `producer_evidence` fields, never invented from unverified text. The `message` value is exactly `"Last-known capability profile is stale; refresh recommended; current availability unverified."` for STALE_ONLY and exactly `"UNQUALIFIED advice only; not executable task evidence."` for UNQUALIFIED. Serialize the entire object with the existing v3 `json_value` algorithm: sorted object keys, compact delimiters, ASCII escaping for Unicode, quotation marks, and control characters. Do not interpolate raw source text or permit an embedded physical newline.

After any warnings, emit exactly one `- <name>: <json>\n` line for each of the complete validated v3 task fields `selected_objective`, `task_summary`, `desired_outcome`, `touched_paths`, `excluded_paths`, `out_of_scope`, `constraints`, `acceptance_checks`, `ambiguity_guidance`, `stop_conditions`, `final_response` in that order, with no truncation. Append the exact bytes `\nTask Manifest\n\n`, then the complete v3 ordered manifest field lines up to and excluding its optional `Decision Change Evidence` section. Preserve every inherited field and value except: `manifest_format` becomes `"fixtureguard.task-manifest.v4"`, `prompt_delivery` is always `"paste"`, and `prompt_delivery_reason` is exactly `"V4 prompt-first text; files optional; no length-based fallback."`. Retain the informational integer `paste_budget_chars` as `25000` without using it as a length gate. After the last inherited manifest field line, append `- repair_contract: <json>\n` and, only for independently verified producer advice, `- producer_recommendation: <json>\n` followed by `- producer_evidence: <json>\n`. Keep independently valid, potentially differing local and producer recommendations visible in their separate fields; never overwrite one with the other. All `<json>` values use unchanged v3 canonical `json_value` encoding. The substantive textual prompt and its checks stand alone; files may supplement it when useful but no paste or character threshold forces file-only delivery. Any invalid or missing required input, warning provenance, output, authorization, source identity, or repair contract fails closed with the unchanged category-only diagnostic and no partial output. This decision does not implement a renderer, receiver, external producer interface or provider capability.

**V4 decision-evidence placement (F2).** If `task_data.decision_change` is exactly JSON null (ordinary task), append no decision-evidence heading or lines. If `task_data.decision_change` is a non-null validated dedicated-decision object, immediately following the final v4 repair/producer field line append the literal bytes `\nDecision Change Evidence\n\n` and then exactly eight `- <name>: <json>\n` lines with unchanged values from that object, in this complete v3 `EVIDENCE` order: `Previous decision`, `Proposed change`, `Necessity`, `Schedule impact`, `Support and maintenance impact`, `Compatibility or migration impact`, `Required test changes`, `Required documentation changes`. These eight fields are not part of the inherited manifest field lines and may not be omitted, duplicated, reordered or placed before the v4 repair/producer lines. End the complete rendered output with exactly one LF, without an extra blank line. The null and non-null cases have distinct, non-overlapping conditions; neither may be inferred from textual substring matching.

The currently approved legacy guide blob and its D035 byte-integrity guard remain enforced. Any later change to the canonical guide requires a separately authorized versioned implementation, an independently fixed expected complete new source identity and size, a version-specific validation transition retaining the approved legacy identity, and applicable independent review and Human-controlled integration. Updating a candidate-authored digest, disabling the guide-drift check, accepting arbitrary new guide bytes, or claiming the new version is active from this decision is forbidden. Preserve D012, D029, D032, D035, privacy, source admission, first-failure and protected/stopped candidate ownership.

#### Necessity

The selected optional producer-record behavior cannot lawfully be added to the legacy closed generator/renderer by silently changing its pinned bytes or v3 fields. A separate versioned successor permits forward progress while retaining existing consumer behavior, independent source identity and wrong-green rejection.

#### Schedule impact

This decision enables only a later, separately authorized implementation assessment. No release, GA or implementation date is set. The current CEP-026 B implementation slice remains blocked until the required versioned compatibility implementation prerequisites and exact scope are independently admitted.

#### Support and maintenance impact

Reuse the single generator and existing source-admission, renderer, validator and focused-test owners. Avoid a second recommendation engine, parallel generator, compatibility service, every-task NAP invocation, new ledger or scheduled checks. Maintain a distinct v4 contract only if a later implementation establishes its complete wire grammar and validation.

#### Compatibility or migration impact

No legacy generator guide, v1/v2/v3 input, canonical manifest, receiver, renderer, current task intake or opt-in C6 behavior changes in this decision-only PR. No v4 runtime is installed or executable. A future implementation must preserve old-version behavior and add v4 as an explicit opt-in route with independently verified source identities; its new exact bytes cannot authenticate themselves. No new CEP baseline is adopted, no protected draft is revived, and no issue/PR closure is implied.

#### Required test changes

For this decision-only scope, verify the unique D037 heading and eight evidence headings; preserve the exact authenticated D035 and D036 normative bytes and approved hashes, including D035's original canonical-guide pin. Verify no generator, receiver, v1/v2/v3, C6, workflow or product file changes. The later implementation must independently qualify direct/no-recommendation behavior; all four exactly-once producer fields; real, absent, malformed, contradictory and stale-only evidence; Human choice versus recommendation; exact version separation; legacy positive/regression cases; privacy and source-integrity intended rejections; and any v4 repair-contract interaction required by the independently admitted implementation. Skipped, failed or unavailable checks are not PASS. Focused later-implementation positive and intended-rejection cases must cover prompt-first substantive text with useful supplemental files versus prohibited file-only or length/paste-budget fallback, and applicable version-2 repair field/limit semantics, stronger zero/one limits, historical meaning, D012 stops and stopped-lineage handling. Deferral of v4 wire details does not defer these qualifications. Future implementation tests must positively validate each closed v4 input and output version, no-producer direct task, independently observed four-field producer record, qualified/UNQUALIFIED and stale-only combined warnings, prompt-only and optional useful-file delivery, zero/one and mixed repair counts, and unchanged legacy v1/v2/v3/C6. Intended rejections must target individual fields INSIDE the newly defined producer and repair objects, wrong versions, duplicate/extra/missing members, unavailable or contradictory producer evidence, unsupported settings, crossed warning conditions, exhausted or stopped repairs, and file-only/length-forced fallback. Later v4 intended-rejection cases must exercise incorrect warning JSON member mapping/escaping, wrong zero/one/two-warning conditions or order, an altered prompt_delivery_reason, omitted/duplicated/reordered decision evidence or misplaced evidence before v4 fields, and silent overwriting or synthesized reconciliation of validly disagreeing local versus producer recommendations.

#### Required documentation changes

This decision-only change adds this D037 section to "docs/decisions.md" and adjusts only the coupled D036 section-end validator boundary plus a focused D037 structural check in "scripts/docs-check.sh". Root "AGENTS.md", canonical generator, renderer, tests, current CEP declaration and all other documentation remain unchanged. Independent substantive review, any additional approval of future expected bytes, exact Human merge authorization, and merged readback remain separate.

## D038 — Selective CEP-004/031/034/035 alignment and CEP-023 preservation

Issue #409 selects one prospective FixtureGuard-local process policy from the Human's five item decisions. The root `AGENTS.md` D038 section is the normative policy owner. This decision does not adopt central CEP `25.0.0` or change the local `1.0.0` baseline. Its unmerged candidate cannot activate itself.

### Decision change evidence

#### Previous decision

D012 requires separate exact Human authorization for eligible PR readying and normal merging, with viable recovery and all independent gates; auto-merge remains unauthorized. D035 permits ordinary current-message task intake while preserving separate execution authority and the protected legacy generator. D032 governs source continuity, ownership and first-failure behavior. D037 selects a prospective versioned generator route without implementing it. Authenticated merged `HOLD` changes only its expressly covered vetoes and never converts failed, skipped, unavailable, or omitted evidence to `PASS`.

The repository has adopted CEP `1.0.0`, not the later central publications. Historical Issue #363 proposals and open draft candidates do not establish these five new local choices. Existing final-handoff and CEP-030 Context-carry behavior and the previously Human-selected lightweight CEP-023/025 B strategy remain in place.

#### Proposed change

Adopt the exact five Issue #409 selections only after lawful integration:

1. **CEP-034:** Require evidence-backed issue closure and substantive-switch preflight bound to issue identity, owning context, destination owner, intended completed or supported noncompleted disposition, actor, scope, outcome and applicable activation. A valid scope-covered issue-treatment authorization needs no redundant closure-specific grant. Completed implementation requires actual activation evidence in its owning context; deferred, blocked, duplicate, superseded and other supported noncompletion outcomes remain truthful. Read back issue writes; uncertain or unauthorized results stop without automatic retry.
2. **CEP-004:** Preserve D012's exact separate readying and normal-merge Human grants, executor, operation/method, PR/base/HEAD/material-scope binding, recovery, provider, privacy, security, review, CI and truthful qualification gates. Before merge, check linked issues, PR and commit closing keywords, and repository auto-close effects. A linked closure proceeds without another closure grant only when the precise effect is within the authorized integration's material scope and satisfies CEP-034; otherwise stop while that effect remains. Keep no auto-merge and no unrelated issue-treatment authority.
3. **CEP-031:** In an already-needed executor prompt, preserve the exact valid Human grant inside it. Put `Critical_Authorization` inside that prompt and in the outside Human-facing step for critical authorization; the outside summary is informational and is not a second grant. Uninvoked or stale prompts grant nothing. Legitimate direct execution gets no artificial prompt. Rebind D012 PR grants and issue disposition evidence. Scope-covered closure follows CEP-034 without an extra closure grant.
4. **CEP-035:** Record exactly four prospective repository-local priority labels mapping to Low, Medium, High and Very High, at most one Human-adopted label per issue. An on-request AI estimate is advisory, based on impact, urgency, dependencies, blockers, constraints and uncertainty, and its latest display is distinguished in the issue from Human priority. Replacing that display needs separate update authorization and readback. Do not create labels, migrate issues, backfill history, silently resolve ambiguous provenance, auto-promote, recalculate periodically, or add a duplicate field or service through this decision.
5. **CEP-023:** Preserve the existing lightweight final-handoff, Context-carry, authenticated-context, readback/invalidation and failure-lineage workflow and Human-selected CEP-023/025 B strategy. Add no final-output-only executor rule, template, transcript, ledger or periodic handoff merely because PUB-0073 revised CEP-023. Make no full revised-CEP conformance claim.

These are a single local decision and do not substitute historical #363 proposals or activate a central baseline. The CEP-004/031/034 closure rules are interpreted together: a PR integration grant covers an evidenced linked closure only inside its material scope, and neither a PR grant nor a prompt is general issue-treatment permission.

#### Necessity

The Human selected these five outcomes after reviewing PUB-0067 through PUB-0073. A separate closure-specific grant would duplicate a sufficiently scoped, evidenced issue-treatment authorization. Linked-closure preflight prevents an otherwise authorized merge from causing an unexamined issue transition. Exact embedded grants and critical summaries preserve visibility without a second grant. Four Human-controlled priority levels and advisory estimates avoid ambiguous adopted priority. The existing lightweight CEP-023 workflow already meets the selected local need without another mandatory handoff mechanism.

#### Schedule impact

This decision-only draft requires applicable validation, separate independent substantive review, D012's exact Human authorization for any later readying or integration, and authenticated merged readback before its policy operates. It sets no label creation, issue migration, v4 implementation, workflow change, release, publication, readiness or GA date. The existing first-GA strategy and D024 `UNPREPARED` state remain unchanged.

#### Support and maintenance impact

Use existing issue handling, PR preflight, authorization, generator, documentation guard and focused test owners. Maintain the four-level mapping and visible distinction between Human priority and advisory AI estimate only when later authorized issue operations implement them. Do not create a second generator, approval service, permission ledger, priority service, status tracker, automatic relabeling, periodic handoff or monitoring job. The policy adds no product runtime or CI workflow maintenance surface.

#### Compatibility or migration impact

The local CEP declaration remains exact `1.0.0`, including its existing CEP-016 exception and stronger FixtureGuard controls. Central CEP `25.0.0` remains reference material; no full-baseline adoption or independent synchronization occurs. D012/D035 protected bytes, D032 threat and source boundaries, D036 preferences, D037 versioned compatibility semantics, legacy v1/v2/v3/C6 generator and receiver behavior, canonical guide bytes, current final handoff, Context-carry prompt and Human-selected CEP-023/025 B strategy remain unchanged. No historical candidate, issue, grant, failed check or stopped lineage gains retroactive authority. Issue #409 is not closed by this draft.

#### Required test changes

The existing production documentation guard and focused task-manifest harness must verify one D038 section in the correct neighboring locations and eight decision-evidence headings in order, preserve independently approved exact D012/D035 bytes and D036/D037 boundaries, and cover the five selected outcomes. Minimal positive and intended-owner rejection cases must cover scope-covered closure without a redundant grant; ungranted, stale, unevidenced or out-of-scope closure; linked auto-close preflight; exact D012 PR grant and recovery preservation; embedded prompt grant and informational critical summary; Human-only priority adoption with advisory estimate and separately authorized readback; and no new CEP-023 mandate or central-baseline activation. Preserve source integrity, privacy, ownership, first-failure precedence, stopped-candidate exclusion, and truthful `HOLD`/`ENFORCED` evidence. Candidate-authored checks or hashes do not approve this normative text. A failed, skipped or unavailable check remains non-PASS, and producer-side tests do not supply independent substantive review.

#### Required documentation changes

Change only `AGENTS.md`, `docs/decisions.md`, `scripts/docs-check.sh`, and `scripts/fixtureguard-task-manifest-test.sh`, and only where genuinely necessary. The new AGENTS section and this eight-part decision record carry the policy; the two existing script owners gain directly coupled checks. Do not modify protected D012/D035 content, the canonical generator guide, D037's compatibility semantics, CEP adoption declaration, product runtime, CI workflow, mode file, labels, issue priorities, other repositories, release state or repository settings. This proposal authorizes no readying, approval, merge, label creation, issue closure, migration, release or publication.

## Unresolved contract boundaries

The following remain intentionally unresolved and require later dedicated
contract-decision PRs:

- output-destination grammar; and
- SARIF orchestration facades and Maven format behavior.

D019 through D023 do not settle those boundaries. Any other future argument
requires a dedicated decision. D024 through D032 separately govern release,
public-source topology, recovery, export/provenance, documentation-guard
provenance, staging custody, build-host trust, and task-preparation tooling
without changing these unresolved contracts.

Project-wide mutable implementation, recovery, validation, release, and
readiness state is recorded only in the non-authoritative
[current-status summary](current-status.md). This register retains the adopted
authority and its historical evidence; implementation, a guard, or CI cannot
by itself satisfy a gate or reinterpret that authority.

## Authority changes

Locked product, architecture, privacy, CLI, schema, detector inventory/default, distribution, and GA-scope changes require a dedicated decision PR. Implementation, tests, prototypes, or older summaries cannot silently override this register.

Every PR proposing a change to a locked product, architecture, privacy, CLI, schema, detector inventory/default, distribution, or first-GA scope decision must be a dedicated decision PR and must include this evidence:

- **Previous decision:** state the authority currently in force.
- **Proposed change:** state the replacement decision precisely.
- **Necessity:** explain why the change is necessary.
- **Schedule impact:** explain the effect on planned timing or state that there is none.
- **Support and maintenance impact:** explain the ongoing operational burden or state that there is none.
- **Compatibility or migration impact:** explain affected users, artifacts, or transitions, or state that there is none.
- **Required test changes:** identify the tests that must be added, removed, or revised.
- **Required documentation changes:** identify the authority and user documentation that must be added, removed, or revised.

Implementation PRs must not silently broaden scope or alter a locked decision. If any required section is absent, the proposed decision change is incomplete and must not be treated as authority. A decision PR establishes authority only; it does not itself prove implementation, migration, release, or GA readiness.

For Issue #387, “CEP-006 and CEP-018 questions remain separately owned and unresolved” refers only to any separately owned future question; it does not reopen or reinterpret the repository-local common-practice state merged by PR #389. That state remains exact baseline `1.0.0` at revision `a12a1bd46e993c4a5c2602976fb3d296814ad53c`, exact CEP-001–017 adoption including CEP-006 evidence and the unchanged CEP-016 exception, withdrawn CEP-018 assurance and CEP-019 adoption, and the retained FixtureGuard-owned product-surface policy.

## Bootstrap authority boundary

The bootstrap change that establishes this register is documentation and guard-script work only. It adds no POM, Maven Wrapper, module directories, Java source, dependency, CI workflow, Dev Container, issue template, fixture, runtime behavior, detector/config/waiver/fingerprint/report implementation, executable JAR, Maven Mojo, release or publishing configuration, pricing, website, or repository-settings change.

After human review and manual merge, the separate planned objective is:

```text
chore(repo): bootstrap Java 21 Maven reactor and CI
```

That later objective may add Apache-2.0 licensing, a Maven Wrapper, the exact three-module skeleton, Java/Maven enforcement, and minimal CI. It still excludes production behavior and implementation of the Maven `check` goal.

## D039 — Prospective A6 broad permanent reduction (Issue #413)

**Status: PROPOSED — NOT OPERATIVE.** This dedicated, decision-only candidate covers the five connected Issue #413 components (assessment-local options 2, 3, 4, 5 and 8). The Human selected A6 for **issue tracking**, not as a qualified SNR recommendation or an accepted replacement for the existing first-GA strategy. The supporting assessment was ADVISORY DIAGNOSTIC — SNR NOT_USED, with NO RECOMMENDATION and an assumption-bound revised 5.6/10. This draft proposes future changes and discloses assurance losses; no such loss is accepted by issue selection, preparation or a draft PR.

**Adoption boundary.** The five entries below define a prospective replacement, not an operative amendment. A6 issue registration, this correction, a green HOLD job, and any merge that retains PROPOSED status accept no loss or policy replacement. Competent Human owners must explicitly select each loss and reconcile the existing #321/#325 two-stage choices and affected source-owned decisions before an adopted successor may operate; adoption needs the required independent review, D012's separate exact readying and normal-merge grants, coherent authoritative documentation/guard changes where necessary, and verified merged readback. Implementation, legacy-consumer migration and release qualification then require their own authorization and evidence. No waiver, automatic retry, stopped-candidate reuse or issue completion follows.

### Decision change evidence

#### Previous decision

D012/D029/D032/D035 preserve authoritative normative text, authenticated source/provenance, versioned historical-bridge observations, production documentation-guard checks, first-failure integrity, and separate ordinary/legacy task intake. D037 selects a prospective v4 compatibility route without implementing it. D018 and core/adapter contracts prescribe some internal facade and call shapes as well as mandatory observable scanner behavior. D028/D030 require two fresh disjoint isolated release-source stages, independent completeness/build checks, equality, whole-attempt abandonment and accepted-evidence custody. D024/D025 require the dual public channels, two controlled reproducible public-candidate builds, explicit build attestation, extra digest inventory, independent audit and release gates.

Authenticated HOLD changes only its specified ordinary-process vetoes and conditional CI execution; skipped, failed or unavailable checks never become PASS. The Human-selected A — Decomposed Direct GA with bounded workstation — PLANNED retains two stages and both publication channels. #321/#325 explicitly reject a single-stage shortcut. #345's Windows/WSL2 trust changes are separately proposed; D031 native Linux remains operative.

#### Proposed change

One cohesive but **conditional** successor is proposed in five owner-respecting components. No clause here becomes operative before lawful adoption; no runtime, guard, stage or release behavior is changed by this PR.

1. **A6.1 — Replace prospective historical/prose enforcement.** The proposed D012/D029/D035 successor would remove as *standing future ordinary-development machine gates* the independently fixed paragraph/section/hash/adjacency locks, closed-incident replay and snapshot guards, D029 v2/v3/v4 successive-bridge/full-history/genuine-shallow qualification and mandatory final committed documentation-production-path parity, together with only their directly coupled harness requirements. Historical adopted decisions, incident evidence and Git commits remain readable and unmodified. Retain current authenticated repository/base/HEAD/tree/changed-path and source-owner identity, independently authorized semantic decisions and genuinely required substantive review, D032 exact source-byte continuity and complete-envelope admission for any still-invoked mechanism, candidate non-self-authentication, first-failure integrity, privacy, stop and Human grants. Claims of a qualified production-path PASS still require actual evidence wherever independently mandatory; HOLD skips or a successful CI summary never supply it. **Loss requiring express policy-owner/Human acceptance:** fixed-text tamper/omission, lineage/bridge, historical regression and production-path-parity detection. D012/D035 protected content and D029 remain unchanged until those exact conflicting obligations are lawfully amended; removal of a guard never authorizes a contradictory operative permission.

2. **A6.2 — Retire legacy task mechanisms only after verified consumer disposition.** The proposed D035 compatibility successor makes current Human-authored ordinary tasks use D035 intake without an added v1/v2/v3/C6 ceremony. Retire a particular legacy request-evidence, task-data/manifest, generator, renderer, receiver, guide, handoff or coupled test path only after the competent Human and that consumer's owner identify it, establish no active dependent consumer or explicitly authorize that consumer's separately verified migration/retirement, and account for its historical-byte/receiver assurance loss; no blanket route alias or silent replacement is allowed. #321/#325/#339/#345 and any other unresolved canonical/v3 consumers stay on their original exact route until explicitly disposed of. The unimplemented D037 v4 expansion is proposed for NOT PLANNED disposition only after a separate competent D037-owner/Human selection; no existing v4 execution is assumed and no v4 cancellation occurs here. D032 source/owner authentication, privacy, source-byte integrity where independently required and consequential Human authorization remain. **Loss requiring express acceptance for each affected route:** independent historical-request-byte custody, old-version compatibility and receiver proof. Unverified consumers remain a blocker to *their own* retirement, not evidence that they vanished.

3. **A6.3 — Relax internal-only form, not scanner semantics.** The prospective D018/AGENTS/architecture amendments target *internal implementation shape* requirements of the configuration-resolved report/JSON/text orchestration facades and CLI planner/coordinator, such as field-free internal helpers, fixed private invocation count/structure and internal object arrangement where these do not enforce security or observable behavior. Their supported public signatures, core-versus-CLI-versus-Maven ownership, one complete resolved input selection and canonical safe report, control reservation/no unauthorized reacquisition, detector and waiver semantics, error/validation precedence, deterministic output bytes/order/multiplicity, no partial success, privacy, fail-closed inputs and the D013–D023 CLI/Maven/report contracts remain unchanged; any exact-once or identity requirement necessary for those properties is retained. The proposed test reduction removes a named assertion only after its current owner establishes that another retained assertion proves the same boundary, inputs, outcome and failure attribution, with no distinct privacy/security or integration value; retain directly owned proof of every distinct mandatory property. No blanket test deletion, new checker or size/count-based presumption. **Loss requiring architecture/contract-owner and Human acceptance:** nonessential private-call-shape drift alarms and overlapping diagnostic redundancy; this does not authorize replacing public contract semantics.

4. **A6.4 — Replace paired release-source staging with exactly one complete stage.** The proposed D028/D030 successor changes one acceptance attempt from two independent roots/builds to *one* newly created empty isolated root, after fresh authentication of the exact Human-approved private commit and closed canonical export manifest. Retain exact file path/mode/byte/inventory, canonical manifest and exported-tree SHA-256 identities, independent full corresponding source, Apache-2.0 license, notices/attribution, build-input and user-documentation completeness checks, one authentic clean offline stage build with no private-repository/target/network dependency, privacy-safe private provenance, and a separately Human-authorized, audited public commit. Remove exactly the second root, second completeness/build result, inter-root equality and paired-stage corroboration; equality can no longer mask one-stage incompleteness. Failure, interruption or indeterminacy permanently abandons the single root and every result in that attempt; replacement revalidates the original approved source/manifest and creates a different fresh root without repair, copying or prior evidence. Accepted-root custody, separate physical-cleanup authorization and target-mutation controls remain. This conflicts with operative D028/D030, milestone/D031 references and the explicit Human-selected #321/#325 two-stage strategy; none changes without an express competent replacement decision and corresponding owner reconciliation. D024/D025's separate **two byte-identical controlled builds of the public candidate from the exact approved public source commit**, external publisher obligations, audit and GA controls remain fully required. **Loss requiring release-owner/Human acceptance:** independent second-stage omission, private-dependency, nondeterminism, equality and paired-custody corroboration.

5. **A6.5 — Withdraw only FixtureGuard-selected extra release evidence.** The proposed D024/D025 successor removes the *additional explicit GitHub build-workflow attestation* as a prerequisite, artifact and verification step from public-capability preflight, CANDIDATE_FROZEN, BOTH_CHANNELS_PUBLIC_VERIFIED and final release gates; GitHub's distinct automatic immutable-release attestation remains mandatory. It also removes *FixtureGuard-added SHA-512 inventories/sidecars* from frozen artifact inventory, CENTRAL_VALIDATED, CENTRAL_PUBLIC_VERIFIED, public-resolution comparisons and the partial-publication/recovery missing-file checks, while preserving SHA-256 frozen source/artifact identities and the CLI SHA-256 asset. Central provider-required PGP signatures, key verification, MD5/SHA-1 checksums, POM metadata and real source/Javadoc archives remain; so do any SHA-512 digest internal to PGP signing rather than a selected inventory. Retain the audited and immutable public release-source topology, two byte-identical controlled public-candidate builds, verified automatic release attestation, Central-first two-channel state machine, privacy audit, credential control, no same-version public-artifact rewrite or unauthorized publication retry (D024's one conditional automatic GitHub-publication retry remains permitted only after authoritative readback proves no release was published and the unchanged complete draft and frozen bytes remain exact; any further attempt requires explicit Human authorization), final independent public verification and exact Human GA decision. Explicitly amend each affected D024 state-machine and D025/milestone/reference/guard clause before this replacement operates; if a current provider rule requires any targeted evidence, retain it and stop that removal. **Loss requiring release-owner/Human acceptance:** extra workflow-provenance corroboration and supplementary digest-family verification, not signing or publication integrity minima.

**Shared protection boundary:** No proposal permits leaking raw/normalized matches or private history, declaring an incomplete scan clean, fabricated validation/review/release/GA success, candidate source self-authentication, missing owner/provider permission, release-target mutations, destructive cleanup, unauthorized automatic retries, rewriting already-public same-version artifacts or weakened exact Human grants. D024's existing one conditional automatic GitHub-publication retry is expressly retained only after authoritative readback proves no release was published and the unchanged complete draft and frozen bytes remain exact; any further attempt requires explicit Human authorization. The unspecified specific non-personal FixtureGuard use and unverified legacy consumer inventory remain material conditions for any actual risk acceptance.

#### Necessity

The maintained guard, task, test and paired-staging surfaces are substantial even while HOLD skips optional execution. A6 examines whether retiring optional maintenance machinery, not just its CI runs, yields a significant durable simplification. Its prospective gains are design judgments, not demonstrated time or monetary savings. One decision proposal exposes interacting authority changes and shared minimum protections without creating duplicate implementation objectives.

#### Schedule impact

Decision preparation and Human review are separate from implementation and may delay the selected two-stage first-GA path; no measured savings or new GA date are asserted. #339's authentic Java/Maven/offline prerequisite and #345's host decision remain independently owned. No source nomination, stage acceptance, audit, signing, publication or GA action is performed by this decision PR.

#### Support and maintenance impact

Potential reduction in recurring guard/version/handoff upkeep, repeated regression assertions and staging/evidence custody. Costs include consumer migration, semantic-preservation evidence, decision reconciliation and stage pipeline adaptation. These savings are not additive or measured. Already merged D035, HOLD, #384, #398 and #323/#324 effects are not counted again. Keep authoritative history in existing Git rather than a new tracker.

#### Compatibility or migration impact

A6.1 requires explicit amendment of current D012/D029/D035 protected-text and production qualification duties, preserving historic Git evidence without claiming future machine parity. A6.2 requires verified disposition of each active consumer, including #321/#325/#339/#345; a v3 receiver does not silently become D035, and D037 is not silently cancelled. A6.3 changes only specifically admitted internal form and demonstrably overlapping tests, not public scanner or Maven behavior. A6.4 requires explicit replacement of the Human-retained two-stage strategy, D028/D030 single-attempt semantics and #321/#325 acceptance criteria; #324's existing paired-root artifacts cannot be renamed as one-stage proof. A6.5 requires precise D024/D025 release state-machine edits while retaining external requirements and separate two-public-build evidence. Unspecified intended non-personal use and consumer state remain material risk-acceptance unknowns. Never reuse stopped, failed or mismatched task, stage or release evidence.

#### Required test changes

**No tests, guard scripts or production code change in this proposal-only correction.** A later separately authorized *adopting decision* must first reconcile the original source-owned guards/requirements for each expressly accepted loss; a later implementation may remove only the precisely retired checks and must retain positive and intended-owner negative evidence for remaining source identity, privacy, completeness, canonical reports, release-stage and Human-authorization boundaries. The selected removal of historical machine parity must not be used to fabricate a D029 production-path PASS or waive independently mandatory qualified evidence. This draft performs no test or production-path qualification; under authenticated HOLD, optional skipped steps remain SKIPPED — NOT QUALIFIED and a green job is not qualification.

#### Required documentation changes

**This draft changes only docs/decisions.md.** It introduces a visibly non-operative decision candidate without modifying existing D012/D018/D024/D025/D028/D029/D030/D031/D032/D035/D037/D038 text or their active owners. That limited proposal does not independently require simultaneous executable guard or runtime edits; an *adopted successor* cannot silently retain contradictory AGENTS.md obligations, docs/architecture.md, docs/milestones/first-ga.md, relevant references, first-GA operator playbook, source-owned guard/test semantics or current Human-selected #321/#325/#339/#345 commitments. Align those surfaces within separately authorized competent governing-change scope before depending on any reduction, and reconcile subordinate docs/current-status.md only after observed activation. D039 remains appended after the bootstrap boundary to avoid unapproved changes to the existing D038-to-Unresolved guard adjacency; that placement does not itself establish adoption. This PR changes no issue/priority, CEP baseline, native settings, implementation or release state.

### Status and Human-control boundary

The branch content, draft PR, successful HOLD job and this bounded correction establish no adoption, consumer migration, qualification, accepted assurance loss, release readiness or issue completion. A competent Human must separately accept each proposed reduction and any change to the previously selected first-GA stage strategy; an adopted governing successor must reconcile conflicting authority, followed by separately authorized implementation, actual evidence and release controls. Unresolved consumer identity or risk acceptance blocks the affected retirement. If a necessary protection cannot lawfully be changed, that component remains blocked rather than silently weakened; no other component gains implicit permission.

## D040 — P2 selective governing successor: private form and supplementary release evidence (Issue #413)

**Decision: adopt the following bounded P2 policy only after independent review, a separate exact Human readying/merge grant, lawful merge and verified merged-main readback.** Until that integration this candidate has no authority. The Human selected P2 in [Issue #413](https://github.com/AlloysP/fixtureguard/issues/413#issuecomment-7395103822) and expressly accepted only the two limited A6.3/A6.5 assurance losses on 2026-12-04. This supersedes precisely those parts of the existing D018, D024/D025 and coupled owner contracts; historical decisions remain intact. It is not approval of any product, test, guard or release implementation.

### Decision change evidence

#### Previous decision

D018 and the core/CLI contract descriptions prescribe field-free internal report facades, private call/instruction shapes and related structural regression assertions in addition to the observable scanner, source-identity, validation-order and privacy guarantees. D024/D025 select explicit GitHub build-workflow attestation plus FixtureGuard-added SHA-512 artifact inventory/sidecars, separately from immutable-release automatic attestation, SHA-256 identities, Central's required checksums and PGP signing. Existing documentation guards, tests and credential-free candidate tooling reflect that implemented/selected baseline. D028/D030 independently require two isolated complete release-source stages and D024/D025 require two byte-identical controlled public-candidate builds.

#### Proposed change

1. **A6.3 — Internal form is discretionary, observable behavior is not.** For subsequently authorized implementation, private field-free class layout, exact internal invocation counts or bytecode/instruction shapes, and private implementation arrangement of the configuration-resolved report/JSON/text facades and CLI planner/coordinator cease to be independent mandatory *design choices* where a different implementation preserves every governing observable and security property. Preserve supported public signatures, complete resolved selection and identical findings/waivers/canonical output, error/validation order and identity, correct one-time input/control acquisition where necessary, deterministic bytes/order/multiplicity, no bypass/reacquisition, privacy, no partial success, fail-closed input, and CLI/Maven/report contracts D013–D023. Remove a particular overlapping structural assertion only after its owning implementation task identifies a retained equivalent for its distinct mandatory security/behavior property. Do not waive privacy, input integrity, first-failure precedence or genuinely independent integration coverage. **Accepted limited loss:** detection of nonessential internal structural drift and demonstrably overlapping regression diagnostics.

2. **A6.5 — Supplementary release evidence is discretionary, provider essentials are not.** The additional *explicit* GitHub build-workflow attestation ceases to be a FixtureGuard-required release prerequisite, evidence item or check across the D024/D025 preparation, candidate, public-capability, both-channel and final-readiness transitions. Remove only FixtureGuard-added SHA-512 artifact inventory/sidecar requirements from frozen inventory, Central validation/public verification, public comparisons and partial-publication recovery, while retaining SHA-256 source/artifact identities, the CLI SHA-256 asset, Central's current mandatory MD5/SHA-1 and other provider-required metadata and checks, genuine source/Javadoc archives, PGP signatures and signing digest (including SHA-512 internal to signing), verified automatic immutable-GitHub-release attestation, immutable assets, independent audit, exact source custody, two controlled byte-identical public-candidate builds, Central-first publication and all Human GA gates. D024's one strictly conditional GitHub-publication retry after authoritative no-release/unchanged-draft/unchanged-frozen-byte readback is retained; any additional attempt needs explicit Human authorization, and public same-version replacement remains forbidden. Recheck provider requirements before consequential implementation or publication; no provider obligation is waived. **Accepted limited loss:** supplementary build-workflow provenance and SHA-512 inventory/sidecar verification.

3. **Excluded components:** A6.1 historical/prose/bridge guard retirement and A6.2 legacy v1/v2/v3/C6 mechanism retirement remain DEFERRED, with D012/D029/D032/D035/D037 obligations and consumers unchanged. A6.4 one-stage release-source export is DECLINED for first GA: retain two fresh isolated complete D028/D030 stages, independent complete builds/checks, stage equality, whole-attempt abandonment and separately controlled custody/cleanup. Do not override #321/#325/#339/#345 selections or D031 trusted-host policy.

**Policy versus implementation:** This decision changes only the authorized governing policy after lawful integration. Current Java/CLI behavior, documentation status statements, machine guard assertions, structural tests, local candidate tooling, operator playbook prerequisites and release-state observations remain the actual pre-implementation baseline, not evidence that A6.3 or A6.5 is implemented or qualified. The existing checks may still enforce the prior, stricter implementation. A later *separately authorized implementation* must reconcile those directly coupled checks and documents before claiming a relaxed pipeline or making a release transition under this successor. Those older implementation checks are not a separate Human policy veto on proposing a conforming successor; neither a skipped HOLD check nor this decision supplies operational PASS. No policy change can declare a current tool ready while it still enforces or fails a contrary requirement.

#### Necessity

The selected private-form prescriptions and release-evidence extras impose avoidable prospective maintenance/qualification burden where their independent value is not established. P2 limits the scope to the two Human-accepted, conditionally promising components rather than implementing full A6 or abandoning mandatory source-stage corroboration. The previous diagnostic P2 6.25/10 and P1 6.0/10 are non-canonical, assumption-sensitive estimates, not SNR acceptance, proof of savings or release qualification.

#### Schedule impact

Adoption alone changes no first-GA date or critical-path readiness. A6.3 implementation and any test/guard retirement await separate reviewable execution. A6.5 pipeline updates also await separate release-owner implementation and provider revalidation; until then the existing stricter candidate checks apply and no relaxed release-state claim is permitted.

#### Support and maintenance impact

Possible reduction in internal-shape regression upkeep and optional release-provenance/digest bookkeeping, with transition/review costs not yet measured. Retain all genuinely distinct privacy, source, completeness, determinism, provider and publication evidence. Introduce no replacement simplicity gate, registry, separate scorer or parallel release state machine.

#### Compatibility or migration impact

Public Java/CLI/Maven/report interfaces, semantics, deterministic output bytes, historical decisions and Git provenance remain intact. No current consumer is migrated. The release repositories, version/GAV/tag identity, published public assets, signed metadata, two publication channels, two source stages and two public-candidate builds are unchanged; no existing evidence is retroactively relabelled accepted.

#### Required test changes

**None in this decision-only PR.** Existing direct guard, structural and privacy tests retain their actual status. A later separately authorized implementation must remove only precisely identified redundant internal-form assertions while retaining intended-owner positive and negative checks for mandatory outcomes and protections, and must update any D024/D025 release-evidence tests only for legitimately retired optional extras. A successful CI job with skips under HOLD is not qualified PASS. Do not run release tooling, use a real signing key or create publication evidence under this grant.

#### Required documentation changes

This governing decision is accompanied by narrow explanatory supersession notes in root AGENTS.md, architecture, first-GA milestone and the subordinate operator playbook. It leaves the original historical D018/D024/D025/D028/D030 clauses and protected D012/D035 source content intact; where an older private-form or supplemental-evidence prescription conflicts, this narrowly later adopted successor controls **policy** on its own activation. Existing specific document/guard assertions still describe and check the unchanged current implementation until an independently authorized owner task reconciles them. Future operative implementation must coherently update the affected status/reference/guard surfaces; no automatic change to these checks, native settings, issue state or release occurs from adoption.

### Status and Human-control boundary

The unmerged draft establishes no policy activation. Even after an authorized and read-back merge, only this narrow governing policy is adopted: neither the A6.3 implementation nor A6.5 release-pipeline retirement is qualified or active. Do not treat the separately accepted losses as permission to waive any mandatory minimum, change a stopped candidate, omit a release gate before owner-qualified implementation, ready or merge without exact D012 grants, publish, release or declare GA. Issue #413 remains open until actual intended implementation and activation evidence or a separately authorized noncompletion disposition.

## D041 — R6 current-source D029 successor (Issue #423)

D041 is the bounded, prospective A14 option-6 successor to D029's *routine live retired-objective replay*, not a rewrite of historical D029, Issue #393, or their v2/v3/v4 evidence. It follows the Human-selected A14 D and S1 sequence. This decision-only candidate changes no executable guard, test, source admission, release gate, or actual qualification state. Before a separately authorized and read-back merge it is only a proposal. After a lawful merge, its narrower policy direction is adopted, but existing stricter implementation/checks remain the operative technical baseline until a separately authorized, independently qualified implementation activates the replacement. D040's earlier A6.1 deferral is historical; R6 is a later separately selected scope, not retroactive A6.1 implementation.

### Decision change evidence

#### Previous decision

D029 v2 authenticates one final transition; v3 authenticates ordered successive direct or merge-wrapper bridges; Issue #393 v4 also authenticates exact nested wrappers. The current production documentation guard replays retired lineages and their fixed identities, objects, parents, trees, paths, modes, diffs and source/bridge observations. Its separate evaluator checks full-history and genuine-shallow evidence, guard/evaluator integrity and current source/workspace state. Focused success alone is not final committed production-path qualification. These contracts remain historically truthful and unmodified.

Authenticated HOLD makes eligible ordinary-development D029 qualification an advisory integration consequence, not a PASS or release/GA qualification. Under ENFORCED and whenever independently required, the governing checks remain mandatory. D024 remains UNPREPARED.

#### Proposed change

**Retire only after coherent owner-authorized implementation:** remove routine production replay of fixed retired-lineage arrays, per-retired-objective object walks, historical parent/tree/edge and bridge observations, historical prerequisite booleans maintained only for retired-objective validation, and fixed-text assertions or harness expectations serving only such retired machinery. Preserve the authoritative merged history, the original v2/v3/v4 meanings and accepted/rejected evidence, all failure/stopped lineage and permissible investigation access; no deletion, relabeling, historical test credit or reconstruction follows. Preserve separately needed current-source or protected-policy controls even if currently interleaved with these blocks.

**Retain actively:** independently authenticated Git repository and approved source/base identity; exact candidate commit, parent relationship, tree, allowed paths/modes/objects and relevant workspace bytes; source/verifier and guard/expected-result independence; anti-substitution and effective Git-environment isolation; opaque-resource privacy and categorical diagnostics; protected D012/D032/D035 source and authorization integrity; required substantive semantic review; deterministic mutation selection and zero-additional-mutation no-target behavior; wrong-green rejection; and all separately governing First-GA provenance, privacy, release and Human/provider gates. No candidate-authored digest, test expectation, modified guard or current HEAD can authenticate its own approval.

**Historical transition anchor:** before any new compact path may claim qualified source continuity, a competent owner must independently identify, admit and verify an exact accepted historical terminal/transition reference, including its commit/tree, scope, provenance, source identity and approval basis. No anchor is named or qualified by this decision. Its authority and the current candidate-to-anchor relationship must be verified independently of the candidate, not inferred from a hash, matching output or self-consistent replacement. If required anchor or retained-source evidence is unavailable, ambiguous or inconsistent, fail closed; do not silently substitute the last HEAD or old partial evidence.

**Qualification boundary:** preserve an independently grounded genuine complete-history case and a genuinely depth-1 shallow case, without equating shallow missing objects with verified old history. Required current objects, parent/tree/path/mode/source and environment evidence must remain authentic in both; unavailable mandatory objects or false full/shallow claims fail closed. Independently qualify the final exact committed production docs-check.sh path against fixed positive and intended-owner negative outcomes, including consistency with any retained focused evaluator. A changed production guard plus changed expectations cannot self-qualify. No release/GA credit before full independently mandatory qualification.

**Accepted R6 assurance losses (current Human approval in principle):** reduced routine detection of (1) historical parent/bridge/tree inconsistencies, (2) retired fixed-text assertion drift, and (3) historical faults that may now require separate permissible evidence retrieval to diagnose. The approved direction does not accept additional losses or claim that the replacement anchor is already sufficient. The interaction with later A14 validation rephasing (4), workflow reductions (8), and prospective D033 A+B workstation trust requires a separate competent cumulative-assurance decision before combined activation.

#### Necessity

The current guard maintains a large fixed retired-lineage replay and duplicate textual expectations during unrelated present-day development. Removing only discretionary historical repetition may reduce qualification maintenance and simplify diagnosis. This is a prospective benefit, not a measured runtime or active-hour saving. Existing HOLD relief, D040 changes and PR #424's completed cleanup are not new R6 gains. Do not add a parallel service, registry, fallback engine, recurring historical audit or replacement complexity layer.

#### Schedule impact

Under S1, R6 policy precedes option 8 and final #325/#321 release-stage qualification, while separately permitted #345/#339 work may progress independently. Adoption alone changes no first-GA date and qualifies no source, host, tool or release. The independently admitted implementation, its owner-specific policy/test/doc reconciliation and required evidence still precede any reduced-guard PASS or reliance at GA.

#### Support and maintenance impact

Maintain one existing production documentation-guard integration boundary and the smallest independently necessary current-source checks. Historical records remain available under existing access and privacy rules, but routine retired-objective replay is no longer a prospective maintenance requirement after lawful activation. Additional manual investigation may be necessary when historical provenance is disputed. Neither a new verifier product nor a permanent control inventory is introduced.

#### Compatibility or migration impact

No Java/core/CLI/Maven-plugin contract, detector, report, waiver, configuration, artifact, public release topology or user migration changes. Historical v2/v3/v4 transcripts retain their original semantics and outcomes; no older producer or consumer is silently migrated. D011/D018, D012/D032/D035, D024-D030/D040, protected/stopped candidate exclusions, independent substantive review, both complete D028/D030 stages, both public-candidate builds, privacy, source/verifier independence and exact Human-controlled integration/release requirements remain effective. PR #421 and PR #422 remain FAILED, each with its recorded attempt; the stopped D029 successor must not be inspected, reconstructed, repaired, reused or credited.

#### Required test changes

**None in this decision-only PR.** Until separately authorized replacement implementation, existing guard and test outcomes retain their true statuses. That implementation must remove only coupled tests of retired mechanisms, while independently qualifying current-source identity, exact allowed changes, source/verifier integrity, privacy, relevant protected prose and wrong-green cases, genuine full-history and depth-1 shallow boundaries, and the final committed production path. Use relevant intended-owner failures, not unrelated setup errors, timeouts, missing objects or synchronized source-and-test substitutions as expected-red proof. Skipped/failed/incomplete HOLD checks are not PASS; no automatic retry or stopped-candidate reuse.

#### Required documentation changes

**This decision-only PR changes only docs/decisions.md.** It does not modify existing D029/Issue #393 historical text, AGENTS.md, architecture, First-GA milestone, scripts/docs-check.sh, scripts/docs-check-provenance.py, scripts/fixtureguard-task-manifest-test.sh, CI, status, Java/POM, release or provider surfaces. The exact later implementation files and obligations must be freshly resolved from their competent owners, with coupled guard/test/document changes separately authorized and qualified. Current D029 technical assertions remain the actual pre-implementation baseline, not a contradictory independent veto on *proposing* this lawful future successor.

### Status and Human-control boundary

The Human's in-principle R6 approval and three bounded losses authorize this policy direction, not source mutation beyond this separately granted decision-only draft preparation, nor acceptance of new cumulative losses. Even after an independently reviewed, separately Human-authorized merge and merged readback, the policy change alone does not supply a qualified historical anchor, current-source verification, authentic full/shallow evidence, PR readying/merge permission, host acceptance, implementation, release, publication, audit PASS, readiness or GA. Future implementation and any cumulative-assurance acceptance require their own exact competent grants. Issue #423 remains OPEN until its actual intended work is active or has a separately authorized truthful disposition.

## D042 — Prospective D021/D022 reference-snapshot retirement (Issue #423)

**Status: PROPOSED — NOT OPERATIVE.** On 2026-12-06 the Human selected P (narrow permanent replacement), accepted *in principle* only the bounded D021/D022 fixed-reference-byte drift-detection loss below, and separately authorized preparation of one decision-only draft PR. This draft grants no implementation, test, source-guard relaxation, adoption, integration, or additional assurance loss. D021/D022 and the existing production checks remain operative until separately authorized adoption and a later source-owner-qualified implementation.

### Decision change evidence

#### Previous decision

Adopted D021 fixes the Maven check contract; adopted D022 fixes the first-GA SARIF mapping and privacy-safe canonical bytes. Their normative references are docs/reference/maven-plugin.md and docs/reference/sarif-report-v1.md. The production scripts/docs-check.sh currently includes (1) a fixed SHA-256 snapshot of the normalized complete Maven reference and (2) a fixed SHA-256 snapshot of the SARIF reference before its implementation-status heading. These are maintained alongside target-file semantic/structural assertions and separate decision-section and implementation-status integrity checks. They can reject text changes even when retained contract properties are unchanged.

The reported R6 evidence is not qualification: the clean H0 guard reportedly failed, the distinct stopped R6 candidate reportedly encountered four guard issues, and PRs #421/#422 are FAILED. Their exact causes and equivalence are not established by this decision. D041's separately approved historical-replay retirement does not itself retire these live D021/D022 reference assertions.

#### Proposed change

**P — Narrow permanent successor, limited to two snapshots.** After a competent, independently reviewed and separately Human-authorized adoption, the two fixed reference-text SHA-256 comparisons identified above cease to be independent mandatory *future* documentation-guard requirements. A separately authorized implementation may remove those exact comparisons and their exclusively coupled snapshot expectations rather than rebaseline them indefinitely. Do not create another digest registry, fallback verifier, recurring snapshot audit, replacement parser or extra safeguard by default.

**Retain the actual protection:** the adopted D021 Maven behavior and D022 SARIF mapping, including exact public outputs, examples, compatibility identity, privacy and wrong-green boundaries, continue to be normative. Preserve existing independent Git repository/approved-source/base identity and exact changed-path, object, tree, mode and byte-integrity requirements where independently applicable; source/verifier and expected-result independence; protected D012/D032/D035 policy controls; meaningful target-file semantic/structural checks; required substantive review; and genuine final-production-path qualification before claiming it. A candidate-edited guard or expected result cannot approve its own authority or source. No semantic or public-contract weakening follows from dropping an extra byte-for-byte reference snapshot.

**Explicit exclusions:** this proposal does not remove D021's decision-section digest, D022's decision-section digest, Issue #109's SARIF implementation-status digest, any other source-integrity check, or any checks owned by D028 or Issue #76. It does not assert that the D028 lifecycle report is a proven false positive, that Issue #76 is an obsolete check, or that the four reported failures were caused by R6. No D029 historical decision, stopped candidate, independent release/GA gate, or other issue owner is changed. Any future removal beyond the two identified snapshots needs separate competent scope and assurance acceptance.

**Bounded accepted loss:** less automatic detection of unauthorized *reference-text byte changes* that still satisfy retained independent semantic/structural checks. This could miss meaningful wording drift that those retained checks and mandatory independent review do not identify. The Human's in-principle acceptance covers only this incremental loss, not D021/D022 semantics, source authenticity, privacy or combined A14 reductions.

#### Necessity

The two historical normalized-content snapshots add recurring maintenance and can fail after independently legitimate reference edits without identifying a public-contract regression. The Human selected permanent narrow simplification rather than perpetual rebaselining or another validation layer. Expected reduced upkeep is prospective, not a measured runtime, cost or qualification benefit.

#### Schedule impact

One bounded decision review precedes any implementation. No first-GA schedule, readiness, host acceptance, publication or release state changes. A future affected implementation must be qualified on its own merits; this decision does not unblock the stopped R6 candidate.

#### Support and maintenance impact

Retiring only the two redundant reference snapshots reduces future manual baseline updates and digest-specific debugging while keeping the current guard as the sole documentation integration boundary. No new service, tool, registry or scheduled process is required. Less exact-text drift detection is the disclosed maintenance-versus-assurance tradeoff.

#### Compatibility or migration impact

No change to the Java 21/Maven product, CLI/Maven APIs, scanner behavior, configuration, reports, privacy, exact D021/D022 normative contracts, SARIF identity, external artifacts or consumers. No existing decision, accepted transcript or failed/stopped evidence is rewritten, migrated or credited. D041's three separately accepted losses, D024-D030 release controls, adopted CEP and A14 D/S1 ordering remain unchanged. Later combined reductions require their independently applicable cumulative-assurance decision.

#### Required test changes

**None in this decision-only PR.** Existing guard and CI results remain truthful, including under authenticated HOLD; failure, skip and incomplete evidence are never PASS. A later authorized implementation must remove only tests solely asserting the two retired snapshots and independently demonstrate retained current-source, target-file contract, integrity, privacy and wrong-green positive/negative outcomes. Any claim of qualified R6 still needs D041's independently grounded complete-history, genuine depth-1 shallow and final exact committed production-path qualification. Guard/expectation edits cannot self-qualify.

#### Required documentation changes

**This draft changes only docs/decisions.md by appending D042.** It does not edit D021/D022 historical sections, reference files, AGENTS.md, milestone, architecture, status, tests, production guard, CI, runtime or other source-owner materials. Only a separate, properly authorized implementation may reconcile directly coupled future documentation and guards after lawful adoption.

### Status and Human-control boundary

The Human's in-principle loss acceptance and decision-only draft-PR grant do not authorize readying, approval, normal merge, auto-merge, repair or reuse of any stopped candidate, further R6 work, tests, publication or GA. Independent review, exact separate Human ready/merge decisions and verified merged readback remain required as applicable before adoption. A later implementation requires its own independent source/owner admission, permission and genuine qualification. Issue #423 remains OPEN; D024 remains UNPREPARED.

## D043 — Adoption of narrow D021/D022 reference-snapshot retirement (Issue #423)

**Status: HUMAN SELECTED FOR ADOPTION — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** This successor records the Human's separate affirmative adoption choice for the narrow direction proposed in D042. D042 remains historically **PROPOSED — NOT OPERATIVE** with its original selection, evidence and authorization boundary unchanged. This decision-only candidate changes no executable check or technical qualification.

### Decision change evidence

#### Previous decision

Adopted D021 and D022 fix the Maven `check` behavior and exact privacy-safe SARIF mapping in `docs/reference/maven-plugin.md` and `docs/reference/sarif-report-v1.md`. The current `scripts/docs-check.sh` enforces two additional fixed reference-text SHA-256 snapshots alongside separately retained semantic, structural and source-integrity checks. D042 proposed retiring those two snapshots but did not adopt or implement the change. D041 separately adopted a future R6 direction with three bounded historical-replay assurance losses; its existing implementation and qualification obligations are not discharged. PRs #421 and #422 remain FAILED, each with its recorded attempt; stopped R6/D029 candidates remain excluded.

#### Proposed change

**Upon lawful integration and verified merged readback of D043**, permanently cease treating only these two SHA-256 reference snapshots as independent mandatory *future* documentation checks:

1. **D021:** the normalized `docs/reference/maven-plugin.md` digest comparison `d021_reference_contract_digest` in `scripts/docs-check.sh` (current source lines 29678–29700).
2. **D022:** the digest comparison `d022_reference_contract_digest` over `docs/reference/sarif-report-v1.md` before `## Implementation status and evidence` (current source lines 29738–29747).

A separately authorized implementation may remove only those comparisons and exclusively coupled expectations, without introducing replacement digest machinery. **Until that implementation is separately admitted, implemented and qualified, the unchanged production guard remains the actual technical baseline.** Adoption of policy alone does not make an executable removal active or provide a qualification PASS.

**Retained boundaries:** D021 Maven lifecycle, log, diagnostic and wrong-green behavior and D022 SARIF identity, mapping, ordering, canonical bytes, privacy, compatibility and public outputs remain exact normative contracts. Retain the distinct D021 decision-section SHA-256 digest, D022 decision-section SHA-256 digest and Issue #109 SARIF implementation-status SHA-256 digest; all independently necessary Git repository/source/base/commit/parent/tree/path/mode/object/byte integrity, source-verifier and guard-expected-result independence, D012/D032/D035 authorization/protection, D028 lifecycle, Issue #76 Java integrity, relevant target-file semantic/structural checks, substantive review, privacy, release/provider/Human gates and qualification obligations. Neither a changed guard nor matching candidate-edited expectations can self-authenticate.

**Separately accepted assurance loss:** less automatic reference-byte drift detection, including meaningful textual drift that may evade retained semantic checks or independent review. This loss is accepted **only for the two named snapshots**. It does not accept further D021/D022 weakening, additional R6 reductions or combined A14 losses. Before combined activation with A14 option 4, option 8 or prospective D033 Windows/WSL2 trust changes, obtain a separately competent Human cumulative-assurance decision; D041's three previously accepted losses remain individually bounded.

#### Necessity

The two fixed-text snapshots require rebaselining and diagnosis after otherwise legitimate reference edits; maintaining their independent mandatory status has limited incremental value where exact public contracts and independently necessary controls remain governed. The simplification is a prospective maintenance choice, not proven net savings or proof that reported D028/Issue #76 failures are false positives.

#### Schedule impact

One decision-only draft, independent substantive review, separate D012 Human readying/merge grants and merged readback precede policy activation. A later source-owner implementation and genuine qualification precede reliance on a reduced production guard. No first-GA schedule, release state, D031 native-Linux boundary or D024 `UNPREPARED` status changes.

#### Support and maintenance impact

Retire future maintenance of only the two identified snapshot baselines after qualified implementation. Continue maintaining the existing documentation guard and necessary semantic/source-integrity checks without another registry, verifier, periodic replay or substitute maintenance layer. Reduced byte-drift detection is the disclosed cost; no broader reduction is presumed.

#### Compatibility or migration impact

No change to the Java 21/Maven product, CLI/Maven APIs, scanner, reports, SARIF identity, privacy, public artifacts, versioning or consumers. D021/D022 normative reference content, historical D041/D042 decisions, v2/v3/v4 evidence and failure lineage are unchanged. Existing D029 and D041 anchor/continuity, complete-history, genuine depth-1 shallow and final committed production-path requirements remain in force wherever independently required. Stopped candidates receive no reuse, retroactive acceptance or retry.

#### Required test changes

**None in this decision-only PR.** Existing direct guard, CI, D028 and Issue #76 outcomes remain their actual results; under authenticated HOLD, skipped/failed/incomplete checks are never PASS. Separately authorized implementation must qualify retained intended-owner positive/negative checks for exact D021/D022 public semantics, source authenticity, privacy and wrong-green protection; independently qualify the final exact committed production `docs-check.sh` path and any claimed R6 full-history/depth-1 continuity. No coordinated guard-and-expectation self-qualification or stopped-candidate reuse.

#### Required documentation changes

**Exactly one appended D043 section in `docs/decisions.md`.** Preserve D042's proposal wording and every previous decision verbatim. No edit to normative references, `AGENTS.md`, First-GA milestone, production scripts, tests, CI, Java/POM, release surfaces or Issue #423 is authorized here. Any later coupled documentation/guard update requires a new owner-competent authorization.

### Status and Human-control boundary

A draft PR does not adopt D043. Only the independently reviewed and separately Human-authorized integration, followed by authenticated merged readback, makes this narrow prospective policy operative. Even then, implementation, historical-anchor admission, full/shallow and production-path qualification, actual host acceptance, PR readying/merge permission for other work, release, publication and First-GA readiness remain unproven and separately controlled. Keep Issue #423 OPEN; no issue mutation, executable change, stopped-candidate action or combined-assurance activation follows from this decision.

## D044 — Prospective O1 retirement of Issue #76 and #112 historical path guards (Issue #423)

**Status: HUMAN SELECTED FOR ADOPTION — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-07 the Human selected O1 (permanent retirement of both named historical guards) and separately authorized preparation of exactly one decision-only draft PR. On 2026-12-08 the Human chose that lawful integration of this section adopts the O1 policy direction without a second adoption decision, and accepted in principle the two bounded assurance losses named below. This section sets the bounded scope, not executable activation, independent qualification, acceptance of unspecified additional losses, or PR integration. Issues #76 and #112 remain closed owners of their historical implementation/decision slices; Issue #423 is the prospective R6 coordination objective. No other Project or workstream is changed.

### Decision change evidence

#### Previous decision

The live production `scripts/docs-check.sh` still enforces a closed Issue #76 excluded-path SHA-256 snapshot, `issue76_excluded_content_digest` (near its Issue #76 path-integrity block), using historical issue allowlists and exemptions. It separately enforces Issue #76's Java canonical-text composition and structural protections, which are not the historical snapshot.

The same production guard enforces Issue #112's pinned-base, full-history exact changed-path/status inventory (17 modified, zero added, from base `5263517e8c9e8796dfbf766e5ce23d0e829504b8`). Issue #112 owns the adopted D023 first-GA CLI report-format contract; its old changed-path inventory does not by itself define that public contract. The `issue112_path_is_authorized` helper is also referenced by checks beyond the historical Issue #112 inventory.

Merged D041 prospectively retires routine retired-lineage replay only, retaining mandatory current-source authenticity and independently grounded full-history, depth-1 shallow and final committed production-path qualification. Merged D043 prospectively retires only `d021_reference_contract_digest` and `d022_reference_contract_digest`; D042 remains historically PROPOSED — NOT OPERATIVE. Existing executable guards remain the actual technical baseline. Authenticated HOLD does not turn absent, failed or skipped evidence into PASS.

#### Proposed change

**O1 — permanent, narrowly bounded retirement after competent adoption and separate implementation:**

1. Retire only Issue #76's historical excluded-path content-digest comparison (`issue76_excluded_content_digest` and its fixed historical expected value) and expectations exclusively necessary for that retired snapshot. This does **not** retire Issue #76's implemented Java canonical-text facade, its necessary behavioral/structural integrity, source authenticity, privacy or wrong-green checks, the separate `issue76_preexisting_java_digest`, or the Issue #76 untracked-path check.
2. Retire only Issue #112's original-base exact 17-modified/zero-added historical Git-diff inventory comparison and exclusively coupled historical expected-result assertions. This does **not** retire D023's CLI report-format grammar, compatibility, exact output, diagnostic or wrong-green requirements.

Do not globally delete or broaden `issue112_path_is_authorized`, other historical allowlist helpers, or independent current-source/path integrity checks merely because a retired comparison references them. Retain any use that independently serves a mandatory current control; remove only demonstrably exclusively coupled legacy expectations. No replacement snapshot registry, periodic replay, parallel verifier or new maintenance service is selected.

**Owner-specific admission before implementation:** identify the exact two target comparisons and all consumers, prove that their retirement does not remove a uniquely mandatory current-source, product, release or source-verifier protection, and identify any independently required retained checks. If that cannot be established from permitted source evidence, stop the affected retirement for a new competent Human disposition; do not silently switch to a hybrid, retire an extra guard, or treat a failed baseline as proof of redundancy. This admission and its stop bound the authorization and loss acceptance of this decision: they belong to D045's retained core and are not advisory under `HOLD`. The Human's O1 choice is a target, not a finding of implemented equivalence.

**Separately accepted assurance losses (Human acceptance in principle, 2026-12-08):** (a) reduced automatic detection of divergence from the retired Issue #76 excluded-path fixed snapshot and (b) reduced automatic detection of divergence from Issue #112's historical original-scope diff inventory when other retained controls do not detect that divergence. The acceptance covers only these two losses, for the two named comparisons. It is not a finding that either check is redundant and does not replace the owner-specific admission above: a uniquely mandatory residual purpose found there still stops the affected retirement for a new Human disposition. It accepts no further guard retirement and no combined A14 loss. Neither D041's three accepted losses nor D043's two-reference-snapshot acceptance covers these distinct losses.

#### Necessity

Both snapshots repeatedly compare a completed historical implementation boundary during later unrelated source evolution. Removing this historical enforcement is the Human-selected O1 simplification for R6; retaining independently necessary present-day controls is more important than forcing green status by deleting failures. Recurring upkeep reduction is prospective, not a measured saving, a diagnosis of any reported guard failure, or R6 qualification evidence.

#### Schedule impact

One bounded decision-only draft precedes exact independent substantive review, separate D012 Human readying/normal-merge grants and authenticated adoption readback. A later source-owner implementation and independent qualification are separate. A14 D/S1 remains selected; D024 stays UNPREPARED, D031 native-Linux first-GA qualification remains operative, and the #345 → #339 → #325 → #321 dependency chain and the two D028/D030 source stages and two D024/D025 public-candidate builds are unchanged. No readiness date or release step is accelerated by adoption prose.

#### Support and maintenance impact

After separately admitted implementation, maintain only justified current-source and public-product protections at the existing production documentation-guard boundary. The reduction eliminates two historical fixed-snapshot upkeep responsibilities, subject to owner verification. Historical decisions, commits, relevant prior evidence and failed/stopped attempt records remain intact. Lost fixed-baseline detection can require separately permitted historical investigation, but no replacement recurring audit is introduced.

#### Compatibility or migration impact

No Java/core/CLI/Maven-plugin runtime, public API, D021 Maven, D022 SARIF, D023 CLI, D028/D030 release-source or D024/D025 distribution contract changes. Retain the distinct D021 decision-section SHA-256 digest, D022 decision-section SHA-256 digest, and Issue #109 SARIF implementation-status SHA-256 digest. Preserve current repository/approved base, exact commit/parents/tree/path/mode/objects/workspace integrity, D012/D032/D035 authorization, privacy, source/verifier and guard/expected-result independence, anti-substitution, deterministic mutation and wrong-green rejection.

Original D029 v2/v3/v4 observation schemas and accepted/rejected evidence remain immutable in meaning. A coherent compact R6 producer/evaluator may need a separately approved new observation version: do not reinterpret a legacy version or let simultaneously changed producer, evaluator and tests self-qualify. PRs #421/#422 remain FAILED, and all stopped R6 candidates are excluded from inspection, reconstruction, repair, reuse and qualification credit. Combined activation with A14 options 4/8 or prospective D033 trust changes needs a separate competent cumulative-assurance decision.

#### Required test changes

**None in this decision-only PR.** Existing technical checks retain their actual statuses. Later separately authorized implementation must qualify retained intended-owner current-source, public-contract, privacy, wrong-green and source-substitution positive/negative outcomes; independently authenticate the historical anchor and exact candidate continuity; establish genuine full-history and depth-1 shallow cases and the final exact committed production `docs-check.sh` path. Timeouts, unrelated setup failures, false-shallow claims, missing mandatory objects, changed expectations agreeing with a changed guard, and skipped HOLD checks are not successful qualification. No unchanged optional reassurance test is required merely by this decision.

#### Required documentation changes

**This decision-only PR adds only this D044 section to `docs/decisions.md`.** It does not modify existing D041–D043 text, Issue #76/#112 history, `AGENTS.md`, milestone, reference contracts, production guard, provenance evaluator, qualification harness, CI, Java/POM, process-mode file, issue/PR metadata other than the one authorized draft PR, host or release surfaces. Only a separate owner-competent authorization may change directly coupled executable checks or documentation.

### Status and Human-control boundary

A draft PR does not adopt D044. The Human-selected O1 direction is not operative policy until genuinely independent substantive review, separate exact D012 Human readying and normal-merge authorization, and authenticated merged readback. Even the adopted policy does not authorize implementation, waive owner-specific current protection, qualify compact observations, admit a historical anchor or candidate, accept any assurance loss beyond the two accepted above, or establish first-GA readiness, publication or release. Keep Issue #423 OPEN; no issue closure, stopped-candidate action, automatic retry, privileged operation or executable change follows from this decision.

## D045 — HOLD default coverage for newly added ordinary checks and procedures (Issue #429)

**Status: HUMAN-SELECTED DISPOSITION WITH PROPOSED SETTLEMENT OF ITS FIVE OPEN POINTS — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-07 the Human accepted Stage 1 CEP delta `FG-CEP-26.2.0-PUB0077-20261207-S1` with four edits. Issue #429 records the one edit concerning CEP-037, and the Human then asked for that issue to be treated. The D045 subsection of `Tracked CI process-gate mode` in root `AGENTS.md` is the normative policy owner. This candidate changes no workflow, mode, guard, test or runtime bytes and cannot activate itself. The number D044 is left to the proposal in open draft PR #428.

### Decision change evidence

#### Previous decision

D012's Issue #375, Issue #387 and Issue #398 records and the `AGENTS.md` process-gate section define `HOLD` by named categories and closed inventories. There is one tracked switch in `.github/process-gates.mode`, trusted only from authenticated merged `main` or the applicable PR base; missing, invalid or untrusted authority means `ENFORCED`. Project-owned CI qualification and check steps are advisory, and FixtureGuard-owned ordinary-development procedural admission, stopping and qualification gates are advisory when independently safe to hold. Skip eligibility is closed: exactly the two historical CI skips and the nine Issue #398 CI skips, the latter only while the candidate workflow blob equals the PR-base blob. Ordinary-integration relief is closed: after Issue #387, exactly D029 production-path qualification and FixtureGuard-owned independent substantive AI review are advisory rather than ordinary-integration vetoes for subsequent eligible ordinary PRs. A later CI step is therefore not skip-eligible, and a later procedure outside the named categories is not covered, without a dedicated decision. Issue #423 option 7 records this bounded `HOLD` and claims no new benefit from it.

Central CEP-037 (PUB-0074, materially revised by PUB-0075) is published reference material. FixtureGuard's adopted baseline is exactly `1.0.0`.

#### Proposed change

The Human's selection, as recorded in Issue #429:

> For the element "CEP-037 (PUB-0074, PUB-0075)", select the option "Current state (also planned)" modified to enforce that any newly added ordinary check or procedure is covered by HOLD unless deliberately placed in the retained core.

Upon lawful integration and authenticated merged readback of D045:

1. **Existing `HOLD` is unchanged.** The single switch, its trust source, the `ENFORCED` fallback, its bounded and temporary Human-controlled character, every currently retained protection and every truthful-evidence rule stay exactly as they are. Existing coverage stays exactly as enumerated today.
2. **One rule is added.** An ordinary project-owned check or procedure that is newly added is covered by authenticated merged `HOLD` by default, with no dedicated decision for each addition, unless the change that introduces it deliberately places it in the retained core.

Issue #429 left five points for this decision. It settles them as follows:

- **Retained core.** The term names what `HOLD` does not relax. For this rule it is the existing `AGENTS.md` paragraph beginning "This is *not* an exemption from"; blocking checkout, trusted-mode acquisition, independently mandatory setup and provider controls; the privacy check, which has no `HOLD` skip condition, and the truthful outcome summary; plus any addition deliberately placed there. D045 does not restate that paragraph as a second inventory, removes nothing from the existing boundary and does not reinterpret it.
- **Ordinary.** FixtureGuard-owned and required only by FixtureGuard's own ordinary-development policy: a CI step, local check, admission, stopping, qualification, review, record or workflow procedure. Classification is per use, as Issue #398 already does per invocation. Coverage never reaches a use or invocation that is independently mandatory, for example under provider rules, adopted common-practice authority, D026/D027, privacy, security, source integrity, authorization or Human control, or where an actual qualified `PASS`, release, GA or other consequential claim requires it; there the addition executes or applies with its ordinary consequences, and a CI skip supplies nothing for that use. An addition whose every use is independently mandatory is in the retained core without any statement. The default never decides whether an obligation is independently mandatory; where that is uncertain, the use is treated as mandatory until a competent Human decision.
- **Newly added.** First introduced by a change integrated into merged `main` after D045's own integration. Every existing check and procedure keeps exactly its current status and conditions. Modifying, renaming, splitting, merging, moving, replacing, duplicating or re-adding an existing one does not make it newly added and moves it neither into nor out of coverage; an addition that takes over an existing one's function keeps that one's status.
- **Deliberate placement.** The introducing change says, in the normative text that introduces the addition (`AGENTS.md` or its `docs/decisions.md` record), that the addition belongs to the retained core. A CI step so placed carries no `HOLD` skip condition, and that text says whether its failure blocks under `HOLD` where protected D012 permits; if it does not say, its outcome is advisory under the existing rule for project-owned CI steps. Silence means covered. No registry, label or separate file records placement. Changing an addition's status afterwards is a separate normative change, never an inference.
- **CI representation.** A covered CI step is declared with the Issue #398 workflow skip condition and summary reporting unchanged: it runs unless the trusted mode is `HOLD` and the candidate workflow blob equals the authenticated PR-base blob, and its outcome is advisory under `HOLD`. The PR that introduces the step changes the workflow bytes, so the step and the nine Issue #398 checks all execute in that PR. In later PRs with unchanged workflow bytes the step skips under authenticated `HOLD` with raw `skipped` and `SKIPPED — NOT QUALIFIED`. A covered step declared without that condition simply executes with an advisory outcome. No new expression, output, switch or per-step registry is introduced, and this decision adds no step.

A covered procedure is advisory under authenticated merged `HOLD` as an ordinary-development progress gate for otherwise authorized ordinary development. A covered local command keeps its true exit status. Covered work that is skipped, failed, omitted or unavailable is never `PASS` and gives no qualification, review-acceptance, release or GA credit; its actual result and the lost assurance are recorded. Under `ENFORCED`, or invalid, unavailable, ambiguous or untrusted mode authority, every covered addition executes or applies with its ordinary consequences.

**Protected text and integration.** D045 edits no D012 or D035 bytes in either file and no digest-protected `AGENTS.md` text; on any conflict the protected text prevails. Protected D012 keeps every other mandatory prerequisite blocking for delegated merging in both modes, and `AGENTS.md` states that `HOLD` makes only the two named FixtureGuard-owned ordinary-integration vetoes advisory. D045 therefore adds no ordinary-integration relief. A covered CI step is advisory under the existing rule for project-owned CI steps; a covered procedure is advisory only as an ordinary-development progress gate. Extending integration relief to later additions would need D012's independently approved route and is not proposed here. D012's two-name and nine-name skip inventories, and its statement that every other project-owned CI check retains its existing `HOLD` behavior, describe the steps existing at those decisions. D045 leaves both inventories exact and adds skip eligibility only for steps first introduced later. If protected D012 is held to close skip eligibility for later steps too, D012 prevails and a covered later step executes with an advisory outcome until D012's independently approved route provides otherwise.

**Not selected.** CEP-037's broad default suspension of existing ordinary duties; the PUB-0075 clarification about duties repeated as "required" in issues or prompts, so independently mandatory issue-specific obligations keep controlling as they do today; and any change to the adopted CEP baseline. No `26.x` conformance is claimed and `common-practice-adoption.json` is not edited.

**Disclosed assurance loss.** A later ordinary addition whose introducing change omits a retained-core statement is advisory or skippable under `HOLD` even if its author would have preferred it retained. Reviewing an introducing change therefore includes checking that placement was a deliberate choice. Independently mandatory obligations are unaffected. D045 discharges no cumulative-assurance decision that D041 or D043 requires before combined activation.

#### Necessity

Because skip eligibility and coverage outside the named categories are closed, a later CI step cannot be skipped and a later procedure outside those categories stays mandatory under `HOLD` until a further dedicated decision names it, which works against the purpose of the temporary relief and adds a decision PR to each addition. The Human selected a default for future additions only, instead of CEP-037's broad suspension of existing duties. The benefit is prospective; no measured saving is claimed.

#### Schedule impact

One decision-only draft, applicable validation, independent substantive review, D012's separate exact Human readying and normal-merge grants, and authenticated merged readback precede operation. Issue #423's selected D strategy and S1 sequence are unchanged: D045 is a separate later selection that is neither a prerequisite for nor part of options 4, 6 or 8, and the S1 restoration of `ENFORCED` for final mandatory validation is unaffected. No first-GA date, release state or D024 `UNPREPARED` status changes.

#### Support and maintenance impact

Later additions no longer need a per-addition `HOLD` decision for progress-gate coverage and CI skip eligibility; integration relief for a later addition still needs D012's independently approved route. Each introducing change carries one obligation: decide placement, and state it only when choosing the retained core. Nothing else is maintained: no second switch, mode file, policy engine, registry or monitoring job. The existing documentation guard's fixed nine-step skip inventory is unchanged; a change that later adds a covered CI step reconciles that guard as part of its own directly coupled work.

#### Compatibility or migration impact

None for the Java/Maven product, CLI, Maven plugin, reports, configuration, artifacts or users. Every existing check and procedure keeps its exact current `HOLD` status, so nothing migrates. Protected D012/D035 text, D029, D032, D034, D036, D038, D040, D041 and D043, stopped-candidate exclusions, first-failure precedence and privacy rules remain effective. Issue #430's CEP-039 and CEP-040 procedures would, if integrated after D045, be newly added ordinary procedures; the `HOLD` status that issue states for them must stay consistent with this rule whichever integrates first.

#### Required test changes

**None in this decision-only PR.** No guard, test or workflow expectation is added or changed, and candidate-authored checks could not approve this normative text. Existing guard and CI results keep their actual statuses; under authenticated `HOLD`, skipped, failed or incomplete checks are never `PASS`. A later change that adds a covered or retained-core CI step updates the directly coupled workflow guard expectations for that step.

#### Required documentation changes

**Exactly two files:** one appended D045 subsection at the end of `Tracked CI process-gate mode` in `AGENTS.md`, and this appended D045 section in `docs/decisions.md`. No edit to protected D012/D035 content, the existing `HOLD` passages, `.github/process-gates.mode`, `scripts/ci-process-mode.py`, `.github/workflows/ci.yml`, production guards, tests, `common-practice-adoption.json`, `docs/current-status.md`, references, Java/POM, release surfaces, labels or issues.

### Status and Human-control boundary

A draft PR does not adopt D045, and its unmerged bytes cannot activate the rule or exempt its own adopting PR: the pre-adoption requirements, independent substantive review and D012's operation-specific Human authorization apply. Only lawful integration followed by authenticated merged readback makes the rule operative, and then only for later additions. D045 authorizes no mode change, workflow change, readying, approval, merge, issue closure, label or priority change, release or activity in another repository. Future mode changes, extension of `HOLD`'s duration and restoration of `ENFORCED` remain Human-controlled. Issue #429 stays OPEN until its intended outcome is active or it receives a separately authorized truthful disposition.

## D046 — Claude default workflow, owning-issue appends and event-triggered records (Issue #430)

**Status: HUMAN-SELECTED DISPOSITIONS, FOUR HUMAN-CONFIRMED SETTLEMENTS AND PROPOSED SETTLEMENT OF THE REMAINING OPEN POINTS — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-07 the Human accepted Stage 1 CEP delta `FG-CEP-26.2.0-PUB0077-20261207-S1` with four edits. Issue #430 records the three edits concerning CEP-038, CEP-039 and CEP-040, and on 2026-12-08 the Human asked for that issue to be treated. The D046 section of root `AGENTS.md` is the normative policy owner. This candidate changes no workflow, mode, guard, test or runtime bytes and cannot activate itself. The number D044 is left to the proposal in open draft PR #428.

### Decision change evidence

#### Previous decision

Merged authority describes one assistant workflow. D035's ordinary intake route names ChatGPT, Codex and Work conversations. Protected D012 and the `Git and delivery workflow` section of `AGENTS.md` name ChatGPT as the default code and pull-request reviewer. D012's operative paragraphs and `AGENTS.md` allow "an actually capable agent" to execute eligible readying or normal merging under separate exact Human grants, while the Issue #380 evidence names a ChatGPT, Codex or Work agent. No merged text names Claude. Issue #429 was nevertheless implemented by Claude at the Human's direct request and integrated as D045 through PR #431 under exact Human grants, with its reviewer-subagent review disclosed as not being the default ChatGPT review.

There is no standing permission for issue comments. D038 governs issue closure, linked closure, executor-prompt authorization and priority, and states that an issue, PR, prompt, recommendation, provider permission or tool access alone grants no general issue treatment; each issue write rests on the authorization of the task that needs it. There is no duty to record events on an issue. Continuity rests on the `AGENTS.md` final handoff and the CEP-030 Context-carry prompt, which D038's CEP-023 selection preserved.

D045 makes an ordinary project-owned check or procedure introduced after its integration covered by authenticated merged `HOLD` by default, unless the introducing change deliberately places it in the retained core. The adopted CEP baseline is exactly `1.0.0`; central CEP-038 and CEP-039 (PUB-0076) and CEP-040 (PUB-0077) are published reference material.

#### Proposed change

The Human's selections, as recorded in Issue #430:

> - For the element "CEP-039 (PUB-0076)", select the option "Selective adoption (Stage 1 proposal)" modified so that the default workflow the one with Claude and that allows selecting the original workflow without Claude by explicitely writing it in the concerned GH issues.
> - For the element "CEP-038 (PUB-0076)", select the option "Selective adoption (Stage 1 proposal)".
> - For the element "CEP-040 (PUB-0077)", select the option "Full six-trigger duty (Stage 1 proposal)".

Upon lawful integration and authenticated merged readback of D046, as one coherent local change:

1. **CEP-039 — Claude workflow as the default.** Claude performs authorized operational implementation, independent-review orchestration and the GitHub operations the task and local authority already permit; in that workflow ChatGPT is used for strategy and roadmap discussion only. The original workflow without Claude stays available and is selected for one objective by an explicit written statement in its owning issue. One genuinely fresh top-level Claude session serves one coherent slice; independent review is performed by a dedicated read-only reviewer subagent with an independently initialized, non-fork context; the owning issue is the durable work record and receives a verified checkpoint before every planned top-level session change. The Claude workflow uses no `NEXT_ACTION_PROMPT` or canonical Codex generator.
2. **CEP-038 — standing append permission.** While an objective is authorized and an issue in this repository owns it, an assistant executing that objective in either workflow may append relevant, truthful, compact and privacy-safe comments to that issue without a Human grant for each append or session. The permission is append-only, confined to that one issue, subject to a content duty and to readback, and never retried automatically.
3. **CEP-040 — six-trigger record duty.** Where that permission is effective, each assistant execution appends one compact, self-contained record when one of the six closed trigger events occurs, and no other record under this duty. When it cannot lawfully or technically post, its final output carries the content and says that nothing was stored.

CEP-040 applies only where CEP-038 is effective, and CEP-039 checkpoints use CEP-038. GUIDE-016 and GUIDE-017 were used as non-normative references for wording only.

Issue #430 left eight points for this decision. It settles them as follows:

- **Authenticating the per-issue selection (proposed).** The written statement is a routing record, not an instruction and not a grant. Its plain form is the line `Workflow: original`, with `Workflow: Claude` returning the objective to the default; any explicit statement that the objective uses the original workflow counts, and text that merely names ChatGPT, Codex or Work does not. Only the Human makes the choice: the Human writes the statement, or an assistant records it from a current Human-authored message that makes the choice, as a new comment under the append permission and never by editing the issue body, marked as so recorded. An assistant never writes or infers it on its own initiative or recommendation, and ChatGPT advice does not select a workflow. D035's rule is preserved because the statement is never treated as a current Human instruction: on its own it can only make Claude state the mismatch and ask before operational work, and an original-workflow assistant still needs a current Human request under D035 and every separate authorization. A mismatch in either direction, or a doubtful statement, is stated before operational work and resolved by the Human's current answer, which is recorded on the issue when it changes what the issue shows. The latest statement controls.
- **Reviewer rule (Human-confirmed).** For a Claude-workflow objective, independent substantive AI review is performed by the reviewer subagent, and that review is the independent substantive AI review D012 describes. For an original-workflow objective, ChatGPT remains the default code and pull-request reviewer exactly as today. Whether review is mandatory, and what authenticated merged `HOLD` makes advisory, are unchanged for both.
- **Intake.** D046 adds a separate Claude intake route with exactly D035's limits and edits no D035 bytes. D035 states that a current ChatGPT, Codex or Work message is sufficient; it does not state that no other route may exist, so the two routes stand side by side.
- **Private sources (Human-confirmed).** Selecting a workflow authorizes no transfer of private sources to Claude. The Human separately confirmed the boundary recorded under Human confirmations below.
- **Existing open issues (Human-confirmed).** From integration the default applies to every open issue, including work then under way, unless the issue carries the selection. D046 itself edits no existing issue. An objective that is to stay in the original workflow therefore needs its statement written in its issue; until then an original-workflow assistant asked to continue it states the mismatch first. A change of workflow revives no stopped candidate, grant or repair lineage. Where work under way has no checkpoint, the session taking it over reconciles actual state, discloses that no checkpoint exists, and follows the existing ownership and source-admission rules before continuing another executor's branch or pull request. Forty-five issues were open on 2026-12-08, among them Issue #242, whose repair-regression promotions the guides route through ChatGPT and a Codex pull request; it moves to the Claude default like the others unless it carries the selection.
- **Objectives without an owning issue.** There is no append permission and no record duty. The final handoff carries the record content; a planned session change uses the existing Context-carry prompt and discloses that no durable issue checkpoint exists; creating an issue needs its own authorization; the workflow follows the Human's current instruction, since there is no issue in which to write a selection.
- **`HOLD` status.** The session rule with its session-change notice, the checkpoint-before-change procedure, the reviewer-subagent procedure and the six-trigger record duty are ordinary FixtureGuard-owned procedures introduced after D045 and are therefore covered: advisory under authenticated merged `HOLD` as ordinary-development progress gates. The append permission does not depend on mode. D046 deliberately places in D045's retained core the mismatch statement, every limit of the append permission, a receiving session's verification of current authority and actual state, truthful continuity, review, completion and write-state claims, and the evidence-not-authority rules. D046 adds no ordinary-integration relief: whether independent review vetoes integration stays exactly as D012 and Issue #387 state.
- **Local representation.** One `AGENTS.md` section. The Human's current Claude sessions load `AGENTS.md` as project instructions; that is client behaviour observed in this session, not a repository guarantee, and a reviewer subagent is given the requirement locations explicitly. No `CLAUDE.md`, agent definition, permission setting, hook, bot or label is added.

**Human confirmations.** On 2026-12-08, in the Claude session treating Issue #430, the Human answered four questions. The question and option wording was written by the assistant; the selections are the Human's.

- **Private sources:** "Yes, that boundary". Claude may read this private repository's tracked files, Git history, issues, pull requests and CI results in Claude sessions the Human starts under the Human's own account, limited to what an authorized task needs. It covers this repository only and excludes other repositories' private content, credentials, signing material and real personal or client data; protected or stopped PR content keeps its existing separate authorization.
- **Reviewer:** "Claude reviewer subagent". A read-only Claude reviewer subagent with its own fresh context counts as the independent review; D012's ChatGPT sentence is read as covering the original workflow; D012's bytes stay unchanged and prevail if the Human later decides otherwise.
- **Readying and merging:** "Yes, Claude counts". Claude is an actually capable agent in D012's sense and may ready or merge a PR only after the Human's exact grant for that PR, base, HEAD and method; D046 adds no merge authority of its own.
- **Open issues:** "All open issues at once". Every open issue switches to the Claude default at merge, including work under way, unless the issue says `Workflow: original`. The first three selections were the assistant's recommended options; this one was not.

The Human's exact integration grant on a HEAD containing this paragraph is what authenticates these recorded answers. The form of the workflow statement and the mismatch rule, the Claude intake route, the definitions of authorized objective and owning issue, the terminal-record exception, the treatment of objectives without an owning issue, the `HOLD` classification and the local representation were not put to the Human separately and remain proposals that the integration grant accepts or rejects as written.

**Protected text and integration.** D046 edits no D012 or D035 bytes in either file and no digest-protected `AGENTS.md` text; on any conflict the protected text prevails. Three readings of protected D012 are relied on. The Human's answers of 2026-12-08 cover the first and third directly and the second through the reviewer selection, which did not spell out that the implementing session launches and briefs the reviewer. First, D012 says that ChatGPT is the default code and pull-request reviewer, performs every such review, and is the measure of when Human review is requested. D046 reads those passages, in D012, in `Git and delivery workflow` and in the repair-regression guides, as stating the rule for the workflow that existed when they were written, and assigns the Claude-workflow review to the reviewer subagent. Second, D012 requires an independent substantive AI reviewer distinct from the implementer. D046 treats a reviewer subagent with its own independently initialized context as distinct, although the implementing session launches and briefs it. Third, D012's operative paragraphs allow "an actually capable agent" to execute readying or normal merging under separate exact Human grants, while the Issue #380 evidence names a ChatGPT, Codex or Work agent. D046 gives Claude no integration authority of its own and relies on the operative wording. The Human decides any dispute about these readings. If the Human later decides that D012 requires otherwise, D012 prevails with its own consequences: for review, the subagent review is additional evidence only, the ChatGPT review is required and its absence blocks wherever review is mandatory, and under authenticated merged `HOLD` the integration record discloses the assurance loss D012 describes; for integration, the Human executes readying and merging for Claude-workflow PRs. Removing the residual textual tension needs D012's independently approved route.

**Mandatory reviewer cases.** A review of D046, or of conduct under it, checks these outcomes. Positive: the Claude workflow applies to an objective with no written selection; the original workflow applies where the issue selects it; an in-scope append needs no per-append grant and is read back; one record is appended per trigger event; the record is carried in the final output when posting is not possible. Rejection: an append to a non-owning or other-repository issue; an edit, label, closure or priority change under the append permission; a fork or self-review presented as independent review; a checkpoint treated as authority; an automatic retry after an ambiguous post; a record claimed without readback.

**Not selected.** The separate "full adoption with local configuration" option; any change to the adopted CEP baseline; `NEXT_ACTION_PROMPT` in the Claude workflow; a narrowed trigger set; extension of D034 to Claude; and any change to D012's grants for readying and normal merging. No `26.x` conformance is claimed and `common-practice-adoption.json` is not edited.

**Disclosed assurance limits.** A workflow statement cannot be authenticated mechanically: GitHub shows the same author for the Human and for an assistant acting through the Human's account, so a wrongly recorded statement misroutes work until the Human notices. The effect is bounded because the statement grants nothing, and each appended record begins by saying that an assistant wrote it. Appends are not previewed, so an incorrect or over-disclosing record reaches readers and sends notifications directly. The reviewer subagent is independent in context, not in provider or model, and its brief is written by the implementing session, so correlated blind spots are possible. Its read-only status rests on its actual tool configuration where the client supports that, and is otherwise disclosed as a limitation. The session rule, checkpoint and record duty are instructions, not enforcement: no hook or automation guarantees them. The repair-regression memory process is written for ChatGPT review of Codex results; D046 neither extends it to Claude-workflow work nor removes it, so review-time classification and promotion from Claude-workflow repairs are not assured until a separate decision addresses them. Switching every open issue at once means that work under way in the original workflow meets the mismatch step at its next action unless the Human has written the selection in its issue.

#### Necessity

The Human selected the Claude workflow as the default, the standing append permission and the full record duty. Without D046, merged authority names only ChatGPT, Codex and Work while operational work is already performed by Claude at the Human's request, so each Claude-workflow integration has to disclose that its review is not the named default review, and intake rests only on the current-conversation precedence rule. Continuity across sessions depends on a record that survives the session, and a per-append Human grant adds ceremony to low-risk append-only records that is disproportionate to the protection it adds. No measured saving is claimed.

#### Schedule impact

One decision-only draft, applicable validation, a reviewer-subagent review disclosed as stated under Status and Human-control boundary, D012's separate exact Human readying and normal-merge grants, and authenticated merged readback precede operation. Issue #423's selected strategy and sequence are unchanged. Open draft PR #428 also appends at the end of `docs/decisions.md`, so whichever merges second needs a trivial textual conflict resolution, and from D046's integration its Issue #423 falls under the Claude default like every other open issue unless that issue carries the selection. No first-GA date, release state or D024 `UNPREPARED` status changes.

#### Support and maintenance impact

One `AGENTS.md` section is maintained. Assistants carry the record duty; an owning issue grows by at most one record per trigger event. Nothing else is added: no `CLAUDE.md`, agent definition, permission setting, hook, bot, label, registry, status tracker or second record system. The three disclosed D012 readings can be removed later only through D012's independently approved route; that is optional follow-up work, not part of this decision.

#### Compatibility or migration impact

None for the Java/Maven product, CLI, Maven plugin, reports, configuration, artifacts or users. The original workflow keeps its practices unchanged, including the legacy v1/v2/v3/C6 contracts, the canonical generator guide bytes and D037. Protected D012/D035 text, D032, D034, D036, D040, D041, D043 and D045, stopped-candidate exclusions, first-failure precedence and privacy rules remain effective. D038 is unchanged: closure, linked closure, executor-prompt authorization and priority keep their own authorization, and the append permission is not issue treatment. D038's CEP-023 statement that it added no periodic handoff, ledger or transcript described that selection; D046's event-triggered record is a later separate selection and is neither periodic nor a second ledger. The final handoff and the Context-carry prompt are kept. The repair-regression guides' sentence naming ChatGPT as reviewer of repair-regression promotions is unchanged subordinate guidance and is read like the `AGENTS.md` reviewer sentence. `CODEX.md`, `docs/current-status.md` and existing issues are not edited, and D046 writes no selection into any issue. Every open issue moves to the Claude default at integration; stopped and protected candidates stay excluded exactly as before.

#### Required test changes

**None in this decision-only PR.** No guard, test or workflow expectation is added or changed, and candidate-authored checks could not approve this normative text. The issue's positive and rejection cases concern assistant conduct, which the prose guard cannot observe; they are recorded above as mandatory reviewer cases instead of being asserted as automated checks. Issue #430 expected directly coupled guard and test updates; none is made, so no guard pins the D046 text, and accepting that is part of the integration decision. Existing guard and CI results keep their actual statuses; under authenticated `HOLD`, skipped, failed or incomplete checks are never `PASS`.

#### Required documentation changes

**Exactly two files:** one new D046 section in `AGENTS.md`, placed immediately before `Final handoff`, and this appended D046 section in `docs/decisions.md`. No edit to protected D012/D035 content, the existing reviewer or intake passages, `.github/process-gates.mode`, `scripts/ci-process-mode.py`, `.github/workflows/ci.yml`, production guards, tests, `common-practice-adoption.json`, `CODEX.md`, `docs/current-status.md`, guides, references, Java/POM, release surfaces, labels or issues.

### Status and Human-control boundary

A draft PR does not adopt D046, and its unmerged bytes cannot activate the policy or exempt its own adopting PR: no append to Issue #430 is made under the proposed standing permission, and the pre-adoption requirements and D012's operation-specific Human authorization apply. The reviewer-subagent review of this PR is not the default ChatGPT review and cannot rely on D046's unmerged rule, so under authenticated merged `HOLD` the integration record discloses that assurance loss as D012 requires. Readying and merging this PR are executed by the Human, or by Claude only where the Human's exact grant names Claude as executor. Only lawful integration followed by authenticated merged readback makes the policy operative, from that point on. D046 authorizes no implementation, readying, approval, merge, issue closure, label or priority change, settings change, release or activity in another repository. Issue #430 stays OPEN until its intended outcome is active or it receives a separately authorized truthful disposition.

## D047 — Prospective retirement of the remaining red historical comparisons, the Issue #76 Java digest and one D028 wording-check scope (Issue #423)

**Status: HUMAN SELECTED FOR ADOPTION — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-08 the Human selected the three dispositions below and separately authorized preparation of exactly one decision-only draft PR changing only `docs/decisions.md`. Later the same day the Human accepted in principle the seven bounded assurance losses recorded below, on the conditions stated there, and chose that lawful integration of this section adopts the policy without a second adoption decision. This section changes no executable guard, test, workflow, baseline or qualification state and authorizes no implementation or integration. Issue #423 remains the R6 coordination objective; Issues #76 to #109 remain closed owners of their historical slices.

### Decision change evidence

#### Previous decision

Merged D041 adopts a direction for a compact current-source successor to routine retired-lineage replay. Merged D043 retires only the two D021/D022 reference snapshots. Merged D044 retires only Issue #76's `issue76_excluded_content_digest` and Issue #112's pinned-base changed-path inventory, and expressly retains the separate `issue76_preexisting_java_digest`; D043 also lists Issue #76 Java integrity and the D028 lifecycle checks among its retained boundaries. PR #433 made those four retirements source-active without qualification.

Read-only observations at merged `main@485eabca8a52a98a421725ca78a18fa7e56bd7be` under authenticated `HOLD` (diagnostic evidence only, not qualification):

- The committed production path `./scripts/docs-check.sh` exits 1 with 24 diagnostics: the 23 named in group A to C below and D041's current-objective observation failure. The guard then stops at its scope-phase exit.
- A diagnostic copy run outside the tracked tree with only that exit disabled reports 26: the same 24, `Issue 76 pre-existing Java integrity invalid`, and one `stale proposed or conditional` lifecycle wording diagnostic at `docs/decisions.md`.
- No file other than `scripts/docs-check.sh` and this decision record references any comparison named here; no harness expectation is coupled to them.

#### Proposed change

**1. Retire exactly 21 historical comparisons (23 diagnostics) and their fixed expected values.**

- **Group A, 14 comparisons, 14 diagnostics:** the excluded-path content digests `issue78_excluded_content_digest`, `issue81_`, `issue84_`, `issue86_`, `issue88_`, `issue90_`, `issue92_`, `issue94_`, `issue96_`, `issue98_`, `issue100_`, `issue103_`, `issue105_` and `issue107_excluded_content_digest`.
- **Group B, 6 comparisons, 8 diagnostics:** the pinned-base changed-path inventories of Issue #98 (base `defbe9f5c5ed7db3e3e29008f1f80ca9ede66e6e`), Issue #100 (`b859140c0648204c8417286b20faa7b02bf44a4f`), Issue #103 (`81aa737cb614de71d868283a82fd8240f67a2cd3`), Issue #105 (`b6daccebaa4db1a73b3bd1b694723890f3de72f2`), Issue #107 (`54e86c6a1fd0ddc1a2d5efd1c69ed6dcba7e96af`, 16 modified and one added) and Issue #109 (`fe7318efbc8053ef79347b0564fcd3c82161d3e6`, 18 modified and six added).
- **Group C, 1 comparison, 1 diagnostic:** `issue107_authority_content_digest` over the eleven retained Issue #107 authority and reference targets.

**Not retired with them:** the Issue #107 and Issue #109 base-availability observations, their own fail-closed diagnostics, and `require_current_objective_provenance_for_unavailable_history`. Those two inventories are that function's only callers, but it is also the only consumer of the current-objective shallow-envelope result and fails closed when a pinned base is missing without valid shallow provenance, which is part of D041's retained rule that false full or shallow claims fail closed. Only the inventory comparison itself is retired in each block; the observation, the function and its two calls stay until a separate D041-owned disposition.

**2. Retire `issue76_preexisting_java_digest` and its fixed expected value.** The operative retention is D043's retained-boundary list, which names Issue #76 Java integrity; D044 only says that its own O1 retirement does not reach this digest. D047 expressly supersedes D043's retention for that one digest and takes it outside D044's reservation. The Issue #70, Issue #68 and unlabelled pre-existing Java digests are not retired.

**3. Scope one wording check.** Seven calls share the lifecycle wording category for the release-source export decision. Only the first, which matches the word `proposal` or `proposed` followed anywhere later in the same statement by that decision's identifier, is changed: it applies to that decision's own section of this file and to its section of `docs/milestones/first-ga.md`, as the section-local claim checks of the same block already do, instead of to both whole documents. The other six calls are unchanged. No existing decision text is reworded. D043's retained-boundary list also names the lifecycle checks of that decision, and D042's exclusions leave its checks alone; D047 expressly supersedes D043's retention for the scope of this one call only. The check is guard wording hygiene owned by the release-source export decision's status block in `scripts/docs-check.sh`; that decision's contract, adopted status and every other check it owns are untouched, and this dedicated decision is the competent route for the change.

No replacement digest, registry, snapshot, periodic replay or parallel verifier is selected, and nothing is rebaselined.

**Owner-specific admission (D044's rule, redone for every named check).** Result on permitted source evidence: no uniquely mandatory current-source, product, release or source-verifier protection was identified in any named check. Each compares present content with the closed scope of a merged historical slice and fires on authorized and unauthorized change alike.

- Group A: the only watched paths changed since the guard last passed are three test files changed by merged PR #416 (D040 A6.3) and merged PR #424: the JSON and text configuration-resolved orchestrator privacy tests in core and the configuration-resolved check-outcome privacy test in the CLI. The Issue #78, #81, #84 and #86 digests hash only the two core tests of those three; the other ten hash all three. Together the 14 digests watch 332 tracked paths.
- Group B: all six inventories are red solely because of the two core privacy tests changed by merged PR #416. The Issue #98 and Issue #105 diagnostics name exactly those two paths, and a comparison of actual against expected inventories at `485eabc`, printed by a diagnostic copy run outside the tracked tree, shows the same two paths as the only difference for Issues #100, #103, #107 and #109. No inventory flags the CLI test changed by PR #424.
- Group C: all eleven targets differ from the last revision at which the guard passed (`5a3e8a6`, PR #402).
- Java digest: it hashes 88 core Java files and is red solely because of the JSON orchestrator privacy test changed by PR #416. The Issue #70 digest, which matched in the diagnostic copy but sits after the scope-phase exit and does not execute on today's committed production path, hashes 83 of the 88. The five others are the JSON configuration-resolved orchestrator, its test and privacy test, and the canonical text renderer test and privacy test. D040 already made the orchestrators' nonessential private form non-mandatory; their public semantics remain mandatory and are owned by the product tests and the retained structural checks; those structural checks are retained in source after the scope-phase exit and do not currently execute on the committed production path.
- Wording check: exactly two statements trip it, D039's A6.4 sentence about a successor and D042's explicit-exclusions sentence. Each trips it independently; the text at `5a3e8a6` does not. Neither says that the release-source export decision is itself unadopted.

If a later source-owner admission before implementation cannot confirm this result for a named check, that retirement stops for a new competent Human disposition, as D044 requires. This admission and its stop belong to D045's retained core and are not advisory under `HOLD`.

**Assurance losses (the Human's acceptance in principle and its conditions are recorded after condition C1 below):**

- **L1 (group A).** No closed-slice fixed any-change detection remains over the 332 paths. Besides content, every group-A digest changes when a tracked path outside its allowlist is added or removed, and the Issue #98 to #107 digests also bind index mode, object and stage, workspace executable mode and regular-file state for those paths; group A is the only such detector that works in a shallow checkout. After items 1 and 2, no guard check flags a change of that kind to a path that no other retained check names. By content alone, 282 are still hashed by another fixed digest retained in source (the Maven integrity roots, the Issue #109 bound-content digests and the three retained Java digests); three more only by the Java digest of item 2. Those digests sit after the guard's scope-phase exit: they do not execute on today's committed production path, and their matching values were observed only in the diagnostic copy run with that exit disabled. With item 2, 50 paths keep no fixed content digest: 34 CLI Java sources and tests, the CLI version resource `artifact-version.txt`, nine core report Java files, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `LICENSE`, `.gitignore` and `scripts/privacy-check.sh`. The privacy check script and the Maven Wrapper are therefore among the files whose bytes lose their only fixed pin. What the guard retains for them is narrower. `.mvn/wrapper/maven-wrapper.properties` keeps exact required lines for the Wrapper version, distribution type, distribution URL and distribution SHA-256, which are all four of its lines today; those checks require each line to be present and do not reject an additional fifth line. `mvnw` and `mvnw.cmd` keep two required literals each, the Wrapper version banner and the checksum keyword, and `mvnw` also keeps an executable-bit check. `scripts/privacy-check.sh` keeps only its executable-bit check and a set of required and rejected literals. Literal checks of that kind do not detect a behaviour-changing edit that preserves the literals. Of these, only the two executable-bit checks execute on today's committed production path; the exact-line and literal checks sit after the scope-phase exit.
- **L2 (group B).** No detection of added, removed or mode-changed tracked paths relative to the six pinned historical bases.
- **L3 (group C).** No combined byte pin on the eleven authority and reference documents. This is the kind of loss D043 accepted for two snapshots, extended to eleven files; D043's acceptance does not cover it. The eleven include `docs/reference/maven-plugin.md` and `docs/reference/sarif-report-v1.md`, whose own reference snapshots D043 already retired: after group C those two files have no whole-file byte pin at all.
- **L4 (Java digest).** The five files above lose their last fixed any-change detector; the other 83 lose one of two.
- **L5 (wording check).** A statement outside the two owning sections that wrongly presents the release-source export decision as unadopted using that one word order is no longer rejected by this call.

**Reassessment of D044's two accepted losses.** D044's admission, recorded on Issue #423 with PR #433, rested on siblings named here. For (a), each of the 14 group-A digests hashed all 92 paths of the retired Issue #76 snapshot. For (b), the Issue #109 inventory watched 323 of the 329 paths of the retired Issue #112 inventory. Item 1 withdraws both bases. The finding that neither retired check carried a uniquely mandatory protection is unchanged. The residual redundancy is not: after item 1 the paths of (a) keep at most the partial digest coverage stated in L1, and of the 94 paths of the smallest group-A digest, a superset of those 92, eleven keep none once item 2 also applies (eight if the Java digest stayed); the paths of (b) keep no pinned-base inventory. D044's acceptance, given while those siblings were retained, does not extend to this changed basis. Losses (a) and (b) therefore needed a fresh Human decision together with L1 and L2; it is recorded after condition C1 below.

**No replacement assurance is claimed.** D041's current-source mechanism is an adopted direction only. Its current-objective observation fails on merged `main` today, its compact replacement is not implemented, no historical anchor is admitted, and nothing about it is qualified. It does not presently supply effective assurance for any path named here, and this section does not rely on it as a substitute. No equivalent executable control compensates the losses above today. D047 does not advance D041's work and adds no new compensating safeguard.

**Two different protections.** The retired comparisons gave historical fixed-drift detection: each fired on any change, authorized or not, to watched content relative to a closed historical scope. D041's class is prospective current-source integrity: detection of unauthorized change by a candidate relative to its approved base. The second does not replace the first. A qualified D041 replacement restores no fixed historical any-change detection, including for authorized in-scope edits; that detection is given up permanently by L1 to L4 and D044's (a) and (b). Condition C1 only makes their acceptance depend on the second protection being preserved.

**Condition C1 (a recorded dependency on D041, not a new check).** The admission above rests on the current-source class owning detection of unauthorized change. D041's future independently qualified current-source replacement must therefore detect an unauthorized change to any tracked path outside a candidate's approved scope, preserving the applicable byte, path, mode and object integrity. Its qualification must show this by independently grounded negative cases, including a representative path that D047 leaves without a fixed content digest. A replacement that does not preserve that independently mandatory out-of-scope source integrity, for example one that binds only a candidate's authorized paths, does not satisfy C1. L1 to L4 and D044's (a) and (b) all rest on this premise; in that case each affected loss returns to the Human for renewed adjudication, whatever was decided on it before. L5 does not rest on this premise and is independent of C1. Where the independently required negative qualification is missing, incomplete or inconclusive, C1 is not shown to be satisfied: that prevents qualified reliance and is not evidence that the integrity property passed. D041 is not currently qualified and supplies no present replacement assurance. C1 does not make complete D041 qualification a precondition for adopting this decision, or for a separately authorized provisional executable retirement under authenticated `HOLD`. No qualified `PASS`, `ENFORCED` reliance, release or GA credit follows from D047 or from such a retirement without every independently mandatory qualification, including D041's.

**Human acceptance in principle (2026-12-08).** The Human explicitly accepted each of the seven losses, bounded to the named checks and to the description above:

- L1, retirement of the 14 historical excluded-path digests, including the loss of fixed any-change detection;
- L2, retirement of the six historical changed-path inventories;
- L3, retirement of the Issue #107 combined authority-content digest;
- L4, retirement of Issue #76's pre-existing Java digest;
- L5, narrowing of the single lifecycle wording call;
- D044's (a) and (b), accepted anew on the changed basis.

L1 to L4 and D044's (a) and (b) are accepted on condition C1. L5 is accepted independently of C1. The Human expressly acknowledged that C1 does not restore fixed historical any-change detection for authorized in-scope edits and accepted that loss within the described boundaries. This acceptance does not establish that D041 is implemented or qualified, waives no mandatory source integrity, accepts no further reduction and no combined A14 assurance loss, is not a finding that any named check is redundant, and does not replace the owner-specific admission and its stop.

**Retained mandatory protections, each unchanged.** Retained means kept in governing authority or in guard source, not currently executing. On today's committed production path the guard stops at its scope-phase exit. Of the guard checks listed below, only the scope-phase ones (the untracked-path, regular-file, workspace-mode, index and base-availability checks, and the same-class comparisons located in that phase) execute there; the digests, the literal and structural checks and the wording calls listed below come later in the script, do not execute on that path today, and are not presented here as currently effective on it:

- authenticated Git repository, approved source and base identity, and exact candidate commit, parent, tree, path, mode, object and workspace-byte integrity wherever independently required, including D041's retained current-source class and its qualification duties;
- D032 and D035 source admission, D012 operation-specific Human authorization, protected D012/D035 text integrity, source/verifier and guard/expected-result independence, anti-substitution and non-self-authentication;
- privacy: execution of the privacy check with no `HOLD` skip condition, opaque-resource handling and category-only diagnostics (the script's own byte pin is lost, see L1);
- exact product contracts D013 to D023 and their owning tests, including the Maven tests of exact D016, D019 and D022 bytes;
- the D021 and D022 decision-section digests, the Issue #109 SARIF implementation-status digest and bound-content digests, the Maven integrity digests, and the Issue #70, Issue #68 and unlabelled pre-existing Java digests;
- every untracked-path check of Issues #76 to #109, their regular-file, workspace-mode, index-mode and index-stage checks, which cover allowlisted paths only, the Issue #107 and Issue #109 base-availability observations with the unavailable-history provenance requirement, every allowlist helper with another consumer, and every same-class comparison not named above;
- the other six lifecycle wording calls, the section-local claim checks and the decision-section checks for the release-source export decision, and that decision's adopted status;
- wrong-green rejection, first-failure precedence, stopped-candidate exclusion, independently required substantive review, and D024 to D030 and D040 release, provider and Human gates.

#### Necessity

The named comparisons re-check completed historical scopes during later unrelated work. They have been red since merged, authorized changes, give no usable signal while red, and would each need a new baseline after every further authorized change to a watched file. The Human selected permanent retirement over rebaselining. Reduced upkeep is prospective, not a measured saving, and a red baseline is not evidence of redundancy.

#### Schedule impact

The Human's loss decisions are recorded above. Independent substantive review, separate exact D012 readying and normal-merge grants, and authenticated merged readback precede adoption. Implementation is separate. A14 D/S1, the #345 → #339 → #325 → #321 chain, D031 and D024 `UNPREPARED` are unchanged.

#### Support and maintenance impact

After a separately authorized implementation, 22 fixed baselines and one over-broad wording scope stop needing upkeep. Historical decisions, commits and failure records stay intact. A disputed historical scope may need separately permitted investigation. The implementation would not turn the guard green: D041's current-objective observation failure remains, and so does the scope-phase exit behind it.

#### Compatibility or migration impact

No Java, CLI, Maven-plugin, report, configuration, waiver, release-source or distribution contract changes. D041, D043 and D044 text is not edited; D043's retained-boundary list is superseded only for the single digest of item 2 and for the scope of the single wording call of item 3. Original D029 v2/v3/v4 meanings and evidence are untouched. PRs #421 and #422 remain FAILED; stopped R6 and D029 candidates stay excluded from inspection, reconstruction, repair, reuse and credit. Combined activation with A14 options 4 or 8 or with D033 still needs a separate cumulative-assurance decision.

#### Required test changes

**None in this decision-only PR.** Existing checks keep their actual results. A later authorized implementation removes only the named comparisons and their fixed expected values, shows on fixed intended-owner positive and negative cases that neighbouring retained checks still fire, and claims no qualified `PASS` before D041's full-history, depth-1 shallow and final committed production-path qualification. A changed guard with matching changed expectations cannot self-qualify.

#### Required documentation changes

**Exactly this one appended section in `docs/decisions.md`.** No edit to `AGENTS.md`, the milestone, references, `scripts/docs-check.sh`, the evaluator, harnesses, CI, the mode file or any earlier decision.

### Status and Human-control boundary

A draft PR adopts nothing. The Human's seven loss acceptances and adoption choice are recorded above, but this policy is not operative until independent substantive review, separate exact D012 Human readying and normal-merge authorization, and authenticated merged readback. Lawful integration then adopts this bounded policy without a second adoption decision, from that point on. Even adopted, this policy authorizes no implementation, rebaseline, test change, anchor admission or qualification, and establishes no first-GA readiness. Issue #423 stays OPEN.

## D048 — D029 observation version v5, the admitted D041 historical transition anchor and complete-history-only qualification (Issue #423)

**Status: HUMAN APPROVED — NOT SOURCE-ACTIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK; NOT QUALIFIED.** On 2026-12-08 the Human approved a new observation version, `fixtureguard.docs-check-provenance-observations.v5`, with v2/v3/v4 evaluation left unchanged and with this record carried by the same draft PR as its implementation, and separately confirmed the admission of the historical transition anchor named below. The Human had authorized one coherent D041 implementation slice to draft delivery. On 2026-12-09 the Human adopted strategy D (options 2, 4 and 7, selected on 2026-12-08 and recorded on Issue #423) as the governing change in item 3 below, and directed that no loss be accepted for the interval after the anchor. This section claims no qualified `PASS`; actual validation results are recorded with the PR and on Issue #423.

### Decision change evidence

#### Previous decision

D029 v2, v3 and Issue #393 v4 define the observation grammar that the production documentation guard emits and that `scripts/docs-check-provenance.py` judges. Merged D041 adopts the direction of a compact current-source successor to routine retired-lineage replay, names no anchor and leaves the existing checks as the technical baseline until a separately authorized implementation. Merged D047 records condition C1 and leaves the Issue #107 and Issue #109 base-availability observations to a D041-owned disposition.

A v4 transcript cannot express the compact mechanism: it requires at least one retired lineage whose last bridge lands on the active base, a handoff record and the historical prerequisite record. A new visible version is therefore necessary instead of a silent reinterpretation of v4.

Read-only observations at merged `main@169ded9bc6e64fb10819294cc0fc9b219679aa1c` under authenticated `HOLD` (diagnostic evidence only): the committed `./scripts/docs-check.sh` exits 1 with the single current-objective observation diagnostic, and `./scripts/fixtureguard-task-manifest-test.sh` runs 68 cases with seven failures, all in the production-provenance group (cases 31, 31a, 32, 32b, 32c, 32d and 33).

#### Proposed change

**1. Admitted historical transition anchor.** Commit `5a3e8a66c5f69e23579f3b9c3d0e5cc323d56f69`, tree `d32d08bea345de88c22569445650d5469f8f58c7`: the merge of PR #402 into `main`, with parents `3877dabe04652bf753d83b7925ab5fe497047461` and `8f9f7ace08fa167839fbb8b5906a51f47b280c76`.

- *Scope and approval basis.* It is the accepted terminal of the v4 replay: the last merged `main` revision at which the committed production guard qualified its own v4 observation. PR #402 was merged into `main` by the Human repository owner and changed exactly the five paths its guard declared.
- *Evidence, obtained independently of this candidate on 2026-12-08.* A fresh clone of the GitHub repository resolves the commit, tree and parents above; the provider reports a verified signature and the merged PR record. The anchor's own committed `./scripts/docs-check.sh` exits 0 there in complete history and in a genuine depth-1 clone. At the next first-parent merge, `885f47a9d45ccd9d0021c465e202b325ae059582`, it exits 1. The anchor is the first of the 27 first-parent commits ending at `169ded9bc6e64fb10819294cc0fc9b219679aa1c`.
- *Admission.* The Human confirmed this exact commit and tree. The anchor is a fixed constant of the guard, of the separate evaluator, which rejects a transcript naming any other anchor even when that transcript is otherwise consistent, and, independently, of the harness; neither current `HEAD`, a matching output nor a candidate-declared value substitutes for it. A changed anchor needs a new dedicated decision.

**2. Observation version v5.** Records, in order:

- `version` (v5); `source.anchor` (commit, tree); three `source.array` records (added paths, authorized paths, approved base path objects); `source.active` with the ten v4 fields;
- the v4 repository-isolation records and `integrity.guard-source`, unchanged;
- `objects.transitions` naming exactly the anchor and the active base, `objects.trees` naming exactly the anchor tree, and the v4 head records, unchanged;
- `anchor.commit`, `anchor.chain` (the first-parent chain from the anchor to the active base) and `active.base-projection`;
- the v4 active-candidate records through `end complete`, unchanged.

Complete history qualifies only when the anchor is a commit whose observed tree equals the declared tree; the observed first-parent chain starts at the anchor, ends at the declared active base and repeats no commit; the anchor differs from the base; the base projection carries every approved base object; and `HEAD` is the base plus the declared number of single-parent commits that each change only authorized paths, or a two-parent wrapper of the base and such a candidate with an identical tree. No shallow checkout qualifies: the evaluator rejects every v5 transcript whose repository is shallow or whose base is not an available commit, and the guard accepts only the complete-history result. The declared anchor must equal the admitted anchor, and the v4 rules for the index, the workspace, untracked paths, repository and Git-environment isolation and the guard and evaluator self-digests apply unchanged. The complete-history output line and the digest by which the guard accepts it are unchanged; the guard no longer accepts the shallow output line.

Every pre-existing evaluator function is byte-for-byte unchanged except `evaluate`, which gains only a two-line dispatch to the v5 path at its start; the v2, v3 and v4 rules still judge every transcript whose first record is not the v5 version record; their meanings, accepted and rejected evidence and history are preserved. From adoption the production guard emits only v5.

**3. Governing change: complete-history-only qualification.** D041's qualification boundary requires an independently grounded genuine complete-history case and a genuinely depth-1 shallow case. For the v5 mechanism the Human's strategy D replaces the mandatory *positive* depth-1 case with complete-history-only qualification: a genuine depth-1 checkout is a mandatory *negative* case and must fail closed, on the evaluator and on the committed production path. Everything else in D041's boundary is preserved: the authenticated approved scope, base and verifier identity; condition C1; current-source integrity; wrong-green rejection; final committed production-path qualification; and the independently mandatory shallow protections, including the Issue #107 and Issue #109 base-availability observations and `require_current_objective_provenance_for_unavailable_history`, which are unchanged and, since no shallow result is accepted, fail closed whenever those bases are missing. False full or shallow claims still fail closed. D041's bytes, D029 v2/v3/v4 and their shallow semantics are not changed. Where `AGENTS.md` names *full-history/genuine-shallow* D029 production-path qualification, for v5 that means a complete-history positive case and a genuine-shallow negative case; its `HOLD` treatment is unchanged.

**4. Retired from the production guard.** The fixed retired-lineage arrays and their digest, bridge, nested-wrapper and handoff declarations, the per-lineage object walks and parent, tree, edge and terminal observations, the historical prerequisite record, the adopted-state chain behind it, and helper definitions left without any caller. That chain re-walked fixed historical commits of closed objectives (identity, parents, trees, changed-path inventories and object metadata) and, in complete history, also raised about 150 diagnostics of its own about them; those diagnostics are retired with it. That includes `issue111_path_is_authorized` and `issue115_path_is_authorized` with their allowlists, which had no caller or other reference at the base and whose cleanup Issue #423 had deferred to this work.

**5. Retained.** The declaration self-checks; the Issue #107 and Issue #109 base-availability observations and `require_current_objective_provenance_for_unavailable_history`, unchanged, because they fail closed when a pinned base is missing (no shallow provenance is valid any longer); every untracked-path, regular-file, mode and index check; and every check after the guard's scope-phase exit. When the current-objective observation qualifies, the guard no longer stops at that exit and those later retained checks execute.

**Condition C1.** The excluded-workspace commitment is unchanged from v4. It binds every tracked path outside the approved scope by path, index mode, object and stage, workspace mode and content, so it also covers the paths that D047 left without a fixed content digest, such as `scripts/privacy-check.sh`. Its expected value is declared in the guard, which is inside every objective's scope. That does not weaken C1: each candidate commit is also compared with the observed approved base, and a change to a path outside the scope is rejected even when the declaration is rewritten to match. A depth-1 checkout could not observe the base; it no longer qualifies, so qualification never rests on the declared value alone. CI checks out complete history, but under `HOLD` it skips both the guard and the harness, so it performs no C1 detection today.

**Limits, stated so they are not mistaken for assurance.**

- History between the anchor and the active base is not replayed. Complete history shows only that the base descends from the anchor by first parents: the evaluator checks that the observed chain starts at the anchor, ends at the base and repeats no commit, and relies on the guard's Git query for the commits in between.
- **Unresolved assurance gap, not an accepted loss.** The 26 first-parent commits after the anchor, ending at `169ded9bc6e64fb10819294cc0fc9b219679aa1c`, lack established historical guard qualification: no guard qualification is recorded at any of them, and the guard was observed failing at the current-objective observation at `885f47a9d45ccd9d0021c465e202b325ae059582` and at `169ded9bc6e64fb10819294cc0fc9b219679aa1c`. On 2026-12-09 the Human directed that no loss be accepted for them; neither D041's accepted losses nor this section cover them. Complete-history qualification does not close the gap: it qualifies a candidate against its approved base and establishes the base's first-parent descent from the anchor, but it cannot retroactively qualify commits at which the guard did not pass. A replay would need each merge's approved scope, and the guard declares none: at every one of the 26 commits it still declares the Issue #398 objective with base `3877dabe04652bf753d83b7925ab5fe497047461`. Each scope would have to be rebuilt from PR and authorization records outside the guard, which is not cheap and is not done here. Their content rests on the integrity of merged `main` and its provider controls. While the gap is open, a v5 qualified result does not establish D041's qualified source continuity across the interval. The gap stays open for a competent Human disposition; this section does not claim it closed.
- A shallow checkout, including CI configured with a shallow fetch, receives no v5 qualification: the guard fails with the current-objective diagnostic, plus the retained Issue #107 and #109 diagnostics wherever those bases are missing, as they are at depth 1.
- Each objective still declares its own label, base, scope, approved objects and digests. Those values are candidate-authored: they bind the candidate to what it declares and never authenticate their own approval, which stays with independently required review and D012.
- An authorized edit inside the approved scope is not detected by design, as D047 records.

No registry, service, snapshot, fallback path or periodic historical audit is added.

#### Necessity

Since the merge after the anchor the guard has stopped at the current-objective observation, so its later checks did not execute and seven harness cases failed. Complete-history-only qualification removes the depth-1 envelope, in which C1 could rest on a candidate-declared value and a multi-commit branch tip failed closed, while CI already checks out complete history. The retired replay re-walked closed lineages during unrelated work and could not describe later merges without a growing fixed inventory. One anchor plus the unchanged current-objective rules is the smallest mechanism found that keeps D041's retained class and C1.

#### Schedule impact

None on the first-GA sequence. Independent substantive review, separate exact D012 readying and normal-merge grants and authenticated merged readback precede adoption. A14 D/S1, the #345 → #339 → #325 → #321 chain, D031 and D024 `UNPREPARED` are unchanged.

#### Support and maintenance impact

The guard loses about 4,200 lines of fixed historical declarations and replay. A later objective updates its current-objective declaration in the guard and the matching scope, label and base literals in the harness; the anchor stays fixed. A disputed fact about history before the anchor needs separately permitted investigation of the preserved records.

#### Compatibility or migration impact

No Java, CLI, Maven-plugin, report, configuration, waiver, release-source or distribution contract changes. No v2, v3 or v4 producer or consumer is migrated, and their transcripts keep their outcomes. D012, D032, D035, D045 to D047, the `HOLD` rules and every release, provider and Human gate are unchanged. PRs #421 and #422 remain FAILED; no stopped candidate was inspected, reconstructed, repaired, reused or credited. Combined activation with A14 options 4 or 8 or with D033 still needs the separate cumulative-assurance decision that D041 and D047 require.

#### Required test changes

Only cases coupled to the retired replay change, apart from the literal scope, label and base of the current objective, which follow this objective as they follow every objective. The v2, v3 and v4 cases keep their expectations and now take their transcripts from the anchor's own committed guard, judged by the current evaluator. The cases on the live guard assert the v5 records against the harness's independent anchor constants and Git, add anchor, version and scope substitution negatives, including a guard that consistently names a later first-parent commit as its anchor, assert that a genuine depth-1 checkout fails closed on the evaluator and on the committed production path, and beneath a hosted merge on the evaluator, with its shallow shape asserted and a false complete-history claim rejected, reject a missing base in complete history, run the repository-isolation negatives on a complete-history transcript, and exercise C1 on a path with no fixed content digest through both the evaluator and the committed production path. A changed guard with matching changed expectations does not qualify itself; qualification needs the independent complete-history and committed production-path evidence that D041, as changed by item 3, requires.

#### Required documentation changes

Exactly this one appended section in `docs/decisions.md`. No edit to `AGENTS.md`, the milestone, references, CI, the mode file or any earlier decision.

### Status and Human-control boundary

A draft PR adopts nothing. Lawful integration under separate exact D012 Human authorization, with authenticated merged readback, makes v5 and this anchor source-active on `main` from that point on; until then the merged v4 guard remains the actual baseline. Source-active is not qualified: reliance on this mechanism as D041's independently qualified replacement needs the independently mandatory qualification and its competent acceptance. This section authorizes no readying, merge, release, mode change or further retirement, grants no qualified `PASS`, `ENFORCED`, release or GA credit, and leaves Issue #423 OPEN.

## D049 — Acceptance of the 26-commit post-anchor interval as a bounded historical assurance loss (Issue #423)

**Status: HUMAN DECIDED — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-09 the Human accepted the interval named below as a disclosed, bounded historical assurance loss, limited to those 26 commits, with no wider or cumulative A14 acceptance implied. This section changes only `docs/decisions.md`. It changes no guard, evaluator, harness, workflow, mode or qualification state and authorizes no readying, merge or issue closure.

### Decision change evidence

#### Previous decision

D048's *Limits* record the 26 first-parent commits after the admitted anchor `5a3e8a66c5f69e23579f3b9c3d0e5cc323d56f69`, from `885f47a9d45ccd9d0021c465e202b325ae059582` through `169ded9bc6e64fb10819294cc0fc9b219679aa1c`, as an unresolved assurance gap and not an accepted loss: no guard qualification is recorded at any of them, and the gap stays open for a competent Human disposition. D041 and D047 each accept no losses beyond their own named ones.

#### Proposed change

**Disposition.** The Human accepts, for exactly those 26 commits, the absence of established historical guard qualification and of qualified source continuity across them, as a disclosed historical assurance loss. They are not replayed, rebuilt from PR or authorization records, or retroactively qualified. Their content continues to rest on first-parent descent from the anchor, on the integrity of merged `main` and on its provider controls, as D048 states.

**Effect.** D048's open-gap disposition is superseded by this acceptance and by nothing else; D048's facts and limits stay true and its bytes are unchanged. The interval no longer blocks reliance on an independently qualified v5 result as D041's replacement, but such a result still establishes no qualified source continuity across these 26 commits, and any record relying on it discloses this loss.

**Bounds.** The acceptance covers no other commit: not the anchor, not `024381c7e778373b3206da3d54e018e8fb940563` or any later commit, and no later interval in which the guard is not qualified. It adds nothing to D041's three accepted losses, D044's (a) and (b) or D047's L1 to L5, waives no mandatory source integrity, condition C1 or qualification duty, and is not the separate competent cumulative-assurance decision that D041 and D047 require before combined activation with A14 options 4 or 8 or with D033.

#### Necessity

D048 records that closing the gap by replay would need each merge's approved scope rebuilt from records outside the guard, which is not cheap. The Human chose a disclosed, bounded acceptance instead.

#### Schedule impact

None on the first-GA sequence. A14 D/S1, the #345 → #339 → #325 → #321 chain, D031 and D024 `UNPREPARED` are unchanged.

#### Support and maintenance impact

None added. A disputed fact about the interval needs separately permitted investigation of the preserved records.

#### Compatibility or migration impact

No product, guard, evaluator, harness or observation-version change. D029 v2 to v5, the admitted anchor and D041, D047 and D048 bytes are unchanged. PRs #421 and #422 remain FAILED; no stopped candidate is inspected, reused or credited.

#### Required test changes

None.

#### Required documentation changes

Exactly this one appended section in `docs/decisions.md`.

### Status and Human-control boundary

A draft PR adopts nothing. Lawful integration under separate exact D012 Human authorization, with authenticated merged readback, makes this disposition effective from that point on. It grants no qualification, qualified `PASS`, `ENFORCED`, release or GA credit, and by itself neither closes Issue #423 nor establishes that D041's replacement is qualified.

## D050 — Human-authorized ChatGPT issue creation and updates in the Claude workflow (Issue #437)

**Status: HUMAN DECIDED — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-09 the Human authorized the minimal governing change Issue #437 requests: ChatGPT may create and update FixtureGuard GitHub issues under applicable Human authorization while the Claude workflow remains the default, with nothing granted beyond issue creation and update. This decision changes one sentence of the D046 section of `AGENTS.md` and appends this section. It authorizes no readying, merge or issue closure.

### Decision change evidence

#### Previous decision

D046 makes the Claude workflow the default and states that in it "ChatGPT is used for strategy and roadmap discussion only". D046's owning-issue append permission covers only an assistant executing the objective, and excludes issue creation and every edit. Under the Claude workflow, ChatGPT therefore cannot create or update an issue even with a Human grant unless the whole objective switches to the original workflow. D038 governs issue treatment, closure, priority and readback, and states that tool access alone grants no general issue treatment.

#### Proposed change

In either workflow, ChatGPT may create issues in this repository and update existing ones (new comments, and edits of the issue body, its comments, title, labels, assignees and milestone) through its available GitHub tools, when a current Human authorization covers that operation. Each operation:

- rests on a current Human-authored request under D035's ordinary route and on the Human authorization covering it; an issue's text, a recommendation, a record or tool access grants nothing;
- follows D038 unchanged, including CEP-034 issue identity, owner, scope, rebinding and readback, CEP-035's Human-only adopted priority and separately authorized estimate replacement, and its stop on missing, ambiguous or conflicting evidence with no automatic retry;
- follows D046's rules on any `Workflow:` statement: ChatGPT records one only where D046 itself permits it, and never adds, changes or removes one by editing a body or comment;
- keeps D032 and D035 source admission, privacy and the actual tool capability and provider permission checked for each operation.

Not covered: closing, reopening, transferring, locking, pinning or deleting an issue or comment; any pull-request, branch, code, label-definition, settings, release or other-repository operation; automatic or self-initiated issue creation; and any standing permission. ChatGPT does not become the executor of a Claude-workflow objective: the objective's workflow, D046's reviewer, integration and continuity rules, its append permission and its record duty are unchanged, and Claude keeps operational implementation, independent-review orchestration and PR integration. This route is additional: it narrows no existing original-workflow permission or D046 append permission, and everything not covered keeps its existing authority.

#### Necessity

Without this change, a Human-authorized issue write by ChatGPT requires switching the whole objective to the original workflow, which also moves its operational work away from the default.

#### Schedule impact

None on the first-GA sequence or on any other issue.

#### Support and maintenance impact

One sentence and this section. No tool, script, guard, label, bot or permission mechanism is added.

#### Compatibility or migration impact

No product change. D012, D032, D034, D035, D038, D045 and D046 other than its one amended sentence keep their bytes and meaning. The original workflow is unchanged. Existing issues are not edited.

#### Required test changes

None.

#### Required documentation changes

Exactly the one amended sentence in the D046 *Default* bullet of `AGENTS.md` and this appended section in `docs/decisions.md`.

### Status and Human-control boundary

A draft PR adopts nothing. Lawful integration under D012's separate exact Human readying and merge grants, with authenticated merged readback, makes this decision effective from that point on. It grants no qualification, `PASS`, release or GA credit.

## D051 — Retirement of the v5 current-objective observation from the production guard (Issue #440)

**Status: HUMAN DECIDED — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-09 the Human selected Option 1 of Issue #440 and made the decision quoted below. This section and its implementation are carried by one draft PR. It authorizes no readying, merge or issue closure and grants no qualification, `PASS`, `ENFORCED`, release or GA credit.

### Decision change evidence

#### Previous decision

D048 makes the production guard emit one v5 current-objective observation that is judged by `scripts/docs-check-provenance.py`. The guard declares exactly one objective: a label, an approved base, a closed list of authorized paths, a commit-count range and digests over them, all inside `scripts/docs-check.sh`. D041 retains that current-source class, D047's condition C1 rests on it, and D049 accepts the 26 commits before `169ded9bc6e64fb10819294cc0fc9b219679aa1c` as a bounded loss. Issue #440 records that the only declared objective is Issue #423's: base `169ded9`, at most four commits and four paths. It also records that merged `main@5eacf7f05b5ce5c94ea4501bf00ec3ba8539b574` already fails the observation, and that every later candidate fails unless it rewrites the declaration and the matching harness literals.

#### Proposed change

The Human's decision, verbatim:

> Human decision for Issue #440 Option 1, 2026-12-09. I accept as new disclosed assurance losses, limited to retiring the v5 current-objective observation from the production guard: N1 mechanized detection of changes to any tracked path outside a candidate's approved scope; N2 mechanized approved-base identity, admitted-anchor descent and the guard-level complete-history-only qualification result; N3 the observation's workspace, index and untracked commitments, repository and Git-environment isolation records, and production verification of the guard and evaluator self-digests; N4 D029's production-parity case between guard and evaluator. Base identity and out-of-scope source integrity remain the executor's verification before consequential action under D035 and D012, not a guard check. Condition C1 is withdrawn. D047's L1–L4 and D044's (a) and (b) stay accepted exactly as described, without C1 and with no wider scope. The Issue #107/#109 base-availability checks stay and fail closed when those bases are missing. No other loss is accepted.

Upon lawful integration and authenticated merged readback:

1. **Retired from `scripts/docs-check.sh`:** the current-objective declaration (anchor constants, label, base, authorized paths, base objects, count range and digests), its scope predicate, the v5 observation emitter and its evaluator invocation and result handling, and the tree-metadata helper used only by it. Within N2 this includes the 1–4 commit-count range and the single-parent-chain and two-parent-wrapper shape relative to the approved base. Within N3 it includes the whole-tree mode, type and path metadata digest, including its detection of mode changes to in-scope paths and of added or removed empty subtrees. The scope predicate's three other uses drop that term: the historical untracked-path exemptions, the Issue #153 workflow authorization, which keeps its Issue #202 allowlist, and the Issue #122 digest exclusion, which already excludes the guard, the only one of those paths it lists.
2. **Kept in the guard:** every other check, including the general scope-phase stop, which now runs on the remaining scope-phase checks only. The Issue #107 and Issue #109 base-availability observations stay, and a missing base now fails closed directly. Before, that failure went through the retired observation, whose shallow result was never accepted.
3. **Evaluator:** `scripts/docs-check-provenance.py` returns to its bytes before D048, without the v5 path. It is still needed because the retained v2, v3 and v4 focused cases judge transcripts from the admitted anchor's own committed guard. Those versions keep their original meanings and evidence.
4. **Amendments, each limited to the retirement:**
   - **D029.** Its production-parity case (N4) is retired. "D029 committed production-path qualification" or "production-path provenance qualification", wherever it is named, means that the committed `./scripts/docs-check.sh` exits 0 on the final exact committed candidate in complete history. The same reading applies wherever `AGENTS.md`, D031 in this file, the D031 section of `docs/milestones/first-ga.md` or the D035 record names:
     - the full-history/genuine-shallow distinction or paths. The distinction is that complete history is the only qualifying case, and a checkout missing the Issue #107 or Issue #109 base fails closed.
     - production-path or production-guard parity. Parity no longer applies (N4).
     - source and evaluator or source/verifier self-integrity. For the live guard this lapses with N3.
     - authentic active identities. These lapse with N2.
     - deterministic mutation selection and zero mutation when no eligible target exists. These qualified only the retired out-of-scope detection and lapse with N1.

     Focused v2/v3/v4 coverage of retired and historical identities is unchanged.
   - **D041.** Its retained current-source class is no longer a guard check (N1 to N3). Base identity and out-of-scope source integrity remain the executor's verification before consequential action under D035 and D012. The admitted anchor stays only as the fixed revision of the retained historical cases. No guard result now establishes qualified source continuity for any commit.
   - **D047.** Condition C1 is withdrawn. L1 to L4 and D044's (a) and (b) stay accepted exactly as described, without C1 and with no wider scope; L5 is unchanged.
   - **D048.** v5 emission, the guard's anchor constant, the evaluator's v5 path and the guard-level complete-history-only result (N2) are retired. Its facts, limits and historical record stay true.
   - **D049.** Its acceptance of the 26 commits is unchanged. Its statement about reliance on a qualified v5 result no longer has an object. The commits after `024381c7e778373b3206da3d54e018e8fb940563` are neither qualified nor accepted as a loss by this section.

No replacement check, registry, digest or observation version is added.

#### Necessity

A guard that declares one closed objective fails on every later merge outside that objective unless each change rewrites the guard and the harness. The declared scope is written by the candidate, and the evaluator requires it to equal the candidate's own diff, so it mostly restates the diff that pre-merge verification already inspects. Under `HOLD`, CI skips both the guard and the harness, and CI never checks merged `main`. The Human chose retirement over a per-change rewrite.

#### Schedule impact

None on the first-GA sequence. A14 D/S1, the #345 → #339 → #325 → #321 chain, D031 and D024 `UNPREPARED` are unchanged. A later restoration of `ENFORCED` no longer requires each change to rewrite the guard declaration.

#### Support and maintenance impact

About 600 guard and evaluator lines and the harness cases coupled to them stop needing upkeep, and no objective declares itself in the guard any more. A change to `.github/workflows/ci.yml` still needs the Issue #153 binding to be updated, as before. A disputed fact about provenance needs separately permitted investigation of the preserved history.

#### Compatibility or migration impact

No Java, CLI, Maven-plugin, report, configuration, waiver, release-source or distribution contract changes. Protected D012 and D035 bytes are unchanged; their references to D029 production-path qualification read as stated in item 4. D032, D045, D046, D050, the `HOLD` rules and every release, provider and Human gate are unchanged. PRs #421 and #422 remain FAILED; no stopped candidate is inspected, reused or credited.

#### Required test changes

The harness drops the cases that exercised only the live v5 observation (31, 31e, 32, 32a, 32b and 32d) and the helpers used only by them. Case 33 keeps only its production-path check: the committed guard in a genuine depth-1 checkout of the candidate exits 1 with exactly the Issue #107 and Issue #109 base-unavailable diagnostics. This is the intended-owner expected-RED for the retained fail-closed condition. Case 30 keeps only its evaluator checks. Cases 30a, 48, 49 and 50 drop only their assertion that the guard self-digest changes with the approved protected value (N3); their checks that a changed approved value turns the guard red remain. The v2, v3 and v4 cases (31a, 32c and 33a) and every other case are unchanged. No test is added.

#### Required documentation changes

Exactly this appended section in `docs/decisions.md`. No edit to `AGENTS.md`, the milestone, references, CI, the mode file or any earlier decision.

### Status and Human-control boundary

A draft PR adopts nothing. Lawful integration under D012's separate exact Human readying and merge grants, with authenticated merged readback, makes this decision effective from that point on. It grants no qualification, `PASS`, `ENFORCED`, release or GA credit.

## D052 — Human reauthorization after a repeated same-criterion failure (Issue #365)

**Status: HUMAN DECIDED — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-09 the Human authorized the minimal governing change Issue #365 requests: after the D012 same-criterion-twice stop, an explicit, exact Human reauthorization may permit one further bounded attempt, with nothing granted beyond that. This decision adds one section to `AGENTS.md` and appends this section. It authorizes no attempt, readying, merge or issue closure.

### Decision change evidence

#### Previous decision

D012 and the `Validation and stopping rules` section of `AGENTS.md` stop work for rescoping when the same acceptance criterion fails twice under effective `ENFORCED` or untrusted or missing mode authority, including across branches, executors, chats, worktrees, issue labels or materially unchanged relabeling. Under authenticated merged `HOLD` that stop is advisory for a fresh bounded ordinary-development attempt with independent source and permission admission. Neither text says who rescopes or whether a rescope may keep the same approach, and Issue #365 records that the stop has been applied as requiring a materially different design before any further attempt at the same criterion. Issue #356 removed the aggregate repair-attempt count.

#### Proposed change

After that stop, an explicit Human reauthorization is a rescoping that satisfies it. It may permit one further bounded attempt at the same criterion without requiring a materially different design. It is valid only when:

- the competent Human gives it in a current Human-authored message under D035's ordinary route or D046's Claude intake;
- it names the task, the repeated criterion and its prior failures, the bounded action, the relevant risks, the owned source, branch and worktree, the validation that attempt requires and its stopping conditions;
- it is used for that one attempt only. It does not transfer to another task, criterion, candidate or executor, and it grants nothing retroactively. The attempt is fresh: it does not continue, reuse or credit the stopped candidate.

If that attempt fails the same criterion again, work stops again, and another attempt needs its own fresh reauthorization. An issue's text, label or priority, a checkpoint, record or recommendation, an earlier, pooled, stale or ambiguous grant, an agent's own approval and any standing or generic permission are not a reauthorization. There is no automatic retry, repair loop, persisted waiver, implicit renewal or approval registry.

Everything else stays: every other D012 and `AGENTS.md` stop; the privacy-safe three-part record of each attempt; failed or stopped candidates staying failed or stopped, with no reuse or credit, and their access keeping its separate authorization; D032 and D035 source admission, privacy, ownership and first-failure precedence; review rules; truthful reporting of failed, skipped or unavailable checks, none of which becomes `PASS`; Human-controlled PR approval; D012's separate exact Human grants naming the operation, PR, base and HEAD for readying and for merging; and no auto-merge, force-push or history rewrite. Under authenticated merged `HOLD` the stop is already advisory, and this decision neither adds to nor removes from that.

#### Necessity

Repeated failures during Issue #362 showed that requiring a materially different design can block a tightly bounded corrective attempt that the Human is willing to authorize. An explicit Human gate keeps control without forcing an artificial change of approach.

#### Schedule impact

None on the first-GA sequence. No attempt on any other issue is authorized or scheduled.

#### Support and maintenance impact

One `AGENTS.md` section and this section. No tool, script, guard, test, counter, ledger or approval service is added; repeated failures stay visible through the existing three-part records.

#### Compatibility or migration impact

Prospective and process-only; no product change. Protected D012 and D035 bytes and the `AGENTS.md` `Validation and stopping rules` section are unchanged and prevail over this section. No existing stopped attempt, PR or candidate is reclassified or reopened. The adopted CEP baseline stays exactly `1.0.0`; CEP-006 is not activated.

#### Required test changes

None. The safe synthetic cases Issue #365 listed are not added: the decision text alone carries the rule, and no guard enforces its content.

#### Required documentation changes

Exactly one added `AGENTS.md` section before `Final handoff` and this appended section in `docs/decisions.md`.

### Status and Human-control boundary

A draft PR adopts nothing. Lawful integration under D012's separate exact Human readying and merge grants, with authenticated merged readback, makes this decision effective from that point on. It grants no qualification, `PASS`, release or GA credit.

## D033 — Windows 11/WSL2 bounded-workstation profile for first-GA build qualification (Issue #345)

**Status: HUMAN DECIDED; CUMULATIVE-ASSURANCE DECISION AT THE END OF THIS SECTION ACCEPTED ON 2026-12-09 — NOT OPERATIVE UNTIL LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-05 the Human selected A5 for Issue #345: one Windows 11/WSL2 profile, reduction A (local acceptance custody) and reduction B (a finite accepted supporting-software base) (comment `7437612881`). The Human's acceptance of the cumulative A+B risks for this design is recorded in comment `7439168704`, a ChatGPT-posted record of that decision. The Human also selected the intended use C3, a public OSS tool for Java/Maven development teams (`7428000446`), and, as a planning selection only, the First-GA strategy of options 1+2+3+5+7 (Issue #321 comment `7440526945`). On 2026-12-09 the Human directed that this decision be written as one decision-only PR. D033 is the identifier that D041, D043, D044, D047 and D049 reserve for this change. D031's decision section stays verbatim as the historical record. This section changes no guard, test, script, workflow, mode, host or qualification state.

### Decision change evidence

#### Previous decision

D031 selects exactly one first-GA build-qualification profile, `fixtureguard.first-ga.build-host.native-linux.v1` revision `1`, on one native-Linux host. WSL is development-only there. D031 rests on a narrow Human-accepted assumption about the privileged host, boot and kernel boundary, and requires an exact approval record controlled outside the host and independently verifiable. Every materially consumed non-host input must also be independently authenticated to its authoritative source or proved absent. D031 replaced an earlier provisional Windows 11/WSL2 C1 direction that never qualified anything. D011, D018 and D024 to D030 stay governing under D031. D040 keeps two complete independent D028/D030 source stages and two D024/D025 public-candidate builds mandatory. D051 states how D031's references to D029 qualification now read. No host has been accepted, Issue #339's public offline Java/Maven closure is unqualified, and D024 is `UNPREPARED`.

#### Proposed change

From lawful integration, `fixtureguard.first-ga.build-host.windows-wsl2.v1` revision `1` is FixtureGuard's sole first-GA build-qualification profile. D031's native-Linux profile is retired for every later attempt. It is not a fallback, no other profile is active, there is no host matrix, and nothing migrates automatically. The profile is one physical PC: Windows 11 stays continuously usable, including during an attempt, and the qualification workload runs at the same time inside WSL2.

The accepted privileged boundary is the PC's firmware and boot chain, Windows 11 with its virtualization platform and hypervisor enforcement, the WSL2 platform with its loader, Linux kernel and kernel loading, and the Windows and WSL2 configuration that sets isolation. The Human accepts that boundary as a bounded trust assumption for one exact host revision and acceptance interval. Two reductions apply to D031's gates, each with a disclosed loss:

- **⚠ Reduction A, local acceptance custody.** A Human-managed, purpose-bound, time-limited local acceptance record replaces D031's mandatory independently authenticated off-host approval. *Loss:* a compromised workstation could falsify the record, its revocation or its apparent validity without independent detection.
- **⚠ Reduction B, finite accepted software base.** One closed, versioned, Human-accepted inventory of Windows, WSL2 and guest-OS supporting software replaces individual independent authentication of each component inside that inventory. *Loss:* a compromised or substituted component inside the base could alter consumed inputs, execution, isolation observations and evidence without independent detection.

Protected and outside-base inputs keep their own authentication or exclusion. The details follow in the subsections after this evidence.

#### Necessity

FixtureGuard/P038 is maintained by one developer on one PC, for the Human-selected non-personal use C3. D031 needs a native-Linux host and an independently authenticated approval custodian outside it. The Human excluded a second PC, a mandatory off-host signer and a hosted approval service, and requires Windows to stay continuously usable. A second PC adds cash cost and recurring maintenance. A native-only boot interrupts Windows. No attainable evidence from inside the WSL2 guest can prove the privileged Windows chain, so waiting for such proof would block first GA indefinitely, and in-host self-attestation would only certify the boundary from inside itself. The two reductions trade independent detection of a workstation compromise for a feasible profile. The retained gates bound what an uncompromised workstation can get wrong; they do not bound what a compromised one can do. On 2026-12-05 the Human accepted that trade for C3. The independent assessment the Human relied on judged it proportionate at policy level with confidence below 90%; that judgment is advisory and is not review of this text.

#### Schedule impact

D033 precedes the separately owned #339 → #325 → #321 sequence and the cumulative-assurance decision below precedes D033's integration. No first-GA date, release state or credit for earlier observations follows. D024 stays `UNPREPARED`.

#### Support and maintenance impact

FixtureGuard maintains one closed profile. The Human FixtureGuard build-host trust owner maintains the private acceptance record, the accepted-base inventory and its revisions, expiry, revocation and renewal. Windows and WSL2 updates are material drift: an attempt cannot span one, so the owner reviews the changed inventory and renews acceptance before the next attempt. No host matrix, second PC, hosted FixtureGuard service, off-host custodian or recurring infrastructure is added.

#### Compatibility or migration impact

This changes host policy and future evidence validity only. No product runtime, Java-only distribution (D011), D018 threat model, CLI, Maven goal, API, detector, report, schema, configuration, waiver, artifact, data or end-user migration changes. No observation made under the provisional C1 direction, under D031 or in WSL2 development earns credit. Native Windows or Linux executables and libraries used to build are qualification inputs, not product components.

#### Required test changes

None in this decision-only PR. The existing D031 guard checks keep checking D031's sections: its decision section stays verbatim and its milestone section gains only a pointer sentence. Validation of this PR is D029 committed production-path qualification as D051 reads it, which is advisory under authenticated `HOLD`. This PR adds none of the positive and intended-owner expected-red guard controls that Issue #345 requested: the profile and old-profile retirement, the local acceptance lifecycle, the accepted-base boundary, retained input authentication, WSL2 isolation, both losses and wrong-green rejection. No merged governing text requires them, and the Human directed that none be added. **Lost assurance:** no automated check detects later drift of D033's text or an affirmative statement elsewhere that contradicts it; review and D012 integration control carry that protection alone. A later separately authorized guard change may add such controls. Live WSL2, Java or Maven qualification is not tested here and belongs to #339 and #325.

#### Required documentation changes

Exactly this appended section in `docs/decisions.md`; one appended D033 section in `docs/milestones/first-ga.md`; and one pointer sentence at the start of that milestone's D031 section. No edit to D031's decision text, `AGENTS.md`, `docs/current-status.md`, guides, references, scripts, CI, the mode file or any other earlier decision.

### Profile and local acceptance record

The profile's host operand is one exact physical host identity and host revision, maintained privately by the Human and never published. Policy adoption accepts no host.

The Human FixtureGuard build-host trust owner keeps the acceptance record in a trusted operator environment under Human control, which may be on the accepted PC. The record stays outside the repository, candidate, worktree, issue, pull request, CI, generated evidence and release target. It binds:

- the profile identity and revision;
- the private host identity and host revision;
- the qualification purpose;
- the accepted-base inventory identity and revision;
- an explicit validity start and expiry, and active or revoked status;
- the approving owner's private identity, and that owner's explicit acceptance of reductions A and B and their residual risks, with the date.

Lifecycle: the owner creates the record only after reviewing the inventory, and may revoke it at any time. Each attempt begins and ends inside one validity interval. At its start and at its end, the attempt confirms that the record is active and inside its interval and that each binding matches the current profile, host identity and revision, purpose, inventory revision and approving owner. A record that is missing, stale, expired, revoked, inconsistent, non-reviewable, ambiguous or indeterminate, or whose bindings do not match, yields no credit. Renewal, a new interval or any material change needs complete revalidation and a fresh explicit acceptance; nothing extends or restores itself. The record is attributed locally and is not an independent attestation of the host or of itself (reduction A).

### Accepted software base and retained input authentication

The accepted base is closed: only components that the inventory names with their version or revision belong to it. The inventory may list components of these classes only: firmware and boot components; Windows 11 and its virtualization platform; the WSL2 platform, loader and kernel; the guest distribution's operating-system packages, shell, core utilities, libraries and package-manager state; and the Windows and WSL2 configuration files that set isolation. Accepting these components is a risk assumption (reduction B), not authentication.

These inputs are never part of the base, even when present on the PC, and each needs independent authentication to its authoritative source and approved identity, or demonstrated exclusion:

- protected FixtureGuard project and verifier source and executable bytes;
- Eclipse Temurin Java 21, with the publisher checksum, detached signature and trusted signing-key identity, and the runtime actually consumed;
- the real merged Maven Wrapper 3.3.4 implementation, properties and checksum contract, and pinned Maven 3.9.16;
- the complete public Maven dependency and plugin closure, including dynamically resolved Surefire and JUnit Platform providers and the separate Maven Invoker repositories;
- every other materially consumed loader, executable, library, command, script, environment or configuration input, certificate, trust store or isolation input, on Windows or in Linux, that the inventory does not name.

Each materially consumed input is classified as named in the inventory, independently authenticated, or demonstrably excluded; an input that fits none fails closed. Names, installation state, paths, version output, locally computed hashes and internally consistent reports authenticate nothing, and membership in the base authenticates no input listed above. No ambient or inherited Maven cache, private-repository content, metadata or existence, release-target state, hidden network access or undeclared download contributes to a result.

### WSL2 isolation and concurrent Windows use

A WSL2 feature is not permitted merely because WSL2 supports it. The later qualification attempt (#339, #325) must show effective control by test, not by configuration or in-guest report alone, for each of these: Windows drive automount, Windows/Linux executable interoperability, host and guest filesystem and mount visibility, Windows services reachable from the guest, network isolation including proxies and forwarded routes during the offline build, absence of private-repository content, metadata and existence, absence of release-target state, inherited Maven caches, executable substitution, and host/guest drift. Windows may stay in use during an attempt, but no Windows activity may write to, mount into or supply input to the qualification path. Influence of that kind, once detected, invalidates the attempt. In-guest checks cannot rule out malicious activity inside the accepted privileged boundary; that residual risk is part of A+B and never permits an actual private, target or network dependency or a wrong-green result.

### Invalidation and time limits

Any of these invalidates an attempt and yields no clean, complete, accepted or qualified result:

- a profile, host identity, host revision, purpose or approving owner that does not match the record;
- a change to firmware, boot, Windows, hypervisor, WSL2 kernel, loader or configuration, or security policy;
- an acceptance record that is missing, expired, revoked or non-reviewable;
- an unlisted, newly added or materially changed component inside the base;
- an outside-base or protected input that is not authenticated;
- an isolation, network, private-source or release-target dependency, or unexpected interoperability;
- unavailable, contradictory or indeterminate evidence;
- an interrupted build or staging;
- material influence from concurrent Windows activity.

No external evidence wait or blocking step may exceed one consecutive hour. Nothing retries automatically. A later attempt needs separate authorization, a fresh valid acceptance record, review of the then-current inventory, fresh independent input authentication, proof of the complete offline closure and fresh D028 stages. Invalidated material is not recycled, and D030 abandons the whole attempt.

### Retained gates and what a result claims

D011, D018 and D024 to D030 stay governing, with D040: two fresh independent D028 stages from the same approved inputs, independent source, license, notice, attribution and documentation completeness, two authentic clean builds and exact comparison, target and private independence, D030 abandonment with separate physical-cleanup authorization and accepted-evidence custody, two D024/D025 public-candidate builds, provider-required Central checksums and signatures, immutable-release attestation, and every Human gate. D029 qualification reads as D051 states. D012, D032, D035, D046 and privacy rules are unchanged. Issue #339's cold public offline Maven closure stays unqualified; D033 is not a remedy for it.

A result qualified under D033 means only that, under the Human-accepted A+B assumption, every retained gate passed for that attempt. It does not claim hardware, secure-boot, boot or runtime integrity; malware absence; authenticity of the local acceptance record against a compromised workstation; that components of the accepted base are uncompromised; or that the two D028 stages or the two public-candidate builds are separate privileged trust boundaries, since they share one host. D033 accepts no host, record or inventory, authorizes no host setup, Java or Maven acquisition, source export, staging, signing or release action, and does not establish audit `PASS`, publication, release readiness or GA.

### Cumulative-assurance decision for combined activation — ACCEPTED 2026-12-09

**Why it is required.** D041, D043, D044 and D047 each require a separate competent cumulative-assurance decision before combined activation with D033 trust changes, and D048 and D049 reference that requirement. Their losses, and D051's, are merged policy. Integrating D033 makes A+B operative alongside them, so it is that combined activation. The 2026-12-05 A+B acceptance covers A+B only.

**Losses combined.**

- D041 (1) to (3): reduced routine detection of historical parent, bridge and tree inconsistencies and of retired fixed-text drift, and harder diagnosis of historical faults.
- D043: no byte pin on the D021 and D022 reference texts.
- D044 (a) and (b), and D047 L1 to L5, without condition C1 after D051: no fixed any-change detection over 332 paths. 50 paths keep no fixed content digest, among them `scripts/privacy-check.sh`, `mvnw`, `mvnw.cmd` and `.mvn/wrapper/maven-wrapper.properties`. There is no pinned-base inventory detection and no combined pin on eleven authority documents, Issue #76's Java digest is retired, and one wording check is narrowed.
- D049: the 26 commits after the admitted anchor carry no established guard qualification.
- D051 N1 to N4: no mechanized detection of out-of-scope tracked-path changes, of approved-base identity or anchor descent, of workspace, index, untracked-path and isolation commitments or guard and evaluator self-digests, and no production-parity case. Base identity and out-of-scope source integrity rest on the executor's verification before consequential action.
- D033 A and B, as above.

**Assessment (advisory).** Each loss stays as bounded as its own decision states; the combination adds one interaction. Under D033 the executor-side verification that D051 relies on, the input authentication, both D028 stages and both public-candidate builds all run on the one accepted workstation. A compromise of that workstation, already accepted under A+B, could therefore alter what is built and also defeat the verification that replaced the retired guard checks. Meanwhile, fewer repository-level checks remain that would notice resulting drift in tracked files, including the Maven Wrapper files and the privacy check, which lost their only fixed byte pin. The checks that remain independent of the workstation are GitHub's merged history and provider controls, the public release-source audit, and Human gates. Independent AI review is advisory under authenticated `HOLD` and, in the Claude workflow, may run on the same workstation, so it does not count as independent of A+B; Central signing and checksums and the immutable-release attestation show origin, not benignity. The combination therefore mostly reduces the chance of detecting a tampered or drifted source or build. It adds no failure mode beyond the A+B outcome already accepted: an apparently authenticated malicious public artifact that reaches downstream Java/Maven builds and CI. For C3 this is a deliberate Human risk choice; this assessment does not claim proportionality with high confidence. It does not cover a single public-candidate build, checks skipped under `HOLD` or D045's disclosed `HOLD`-coverage loss, D040's retirement of the supplementary build-workflow attestation, the commits after `024381c7e778373b3206da3d54e018e8fb940563` that D051 leaves neither qualified nor accepted, A14 options 4 or 8, or any other reduction.

**Human acceptance, 2026-12-09, given verbatim in the Human's current message and recorded on Issue #345 comment `7550007734`:**

> Human decision, cumulative assurance for combined activation of D033. I accept, as one combined disclosed assurance loss for first-GA build qualification under D033, the simultaneous effect of D033's reductions A and B with the already accepted losses of D041 (1) to (3), D043 (the two reference snapshots), D044 (a) and (b), D047 L1 to L5, the D049 26-commit interval and D051 N1 to N4, as described in D033's cumulative-assurance section: a compromise of the single accepted Windows 11/WSL2 workstation could alter the source, inputs, builds and evidence of a qualification attempt and defeat the executor-side verification that D051 relies on, while fewer repository-level checks remain that could detect resulting drift. This is the separate competent cumulative-assurance decision that D041, D043, D044 and D047 require, and D048 and D049 reference, before combined activation with D033. It does not cover A14 options 4 or 8, a single public-candidate build, checks skipped under HOLD or any other reduction, waives no retained protection, and grants no readying, merge, qualification, release or GA.

**Integration rule.** D033 must not be integrated until the competent Human has given this text, or an amended text, in a current Human-authored message. Before integration, this section is then updated in the style of D049 and D051: its heading and the status line above say the decision is accepted, and it records the Human's text verbatim, the date and the Issue #345 comment that records it. That update changes the PR head, and D012's merge grant binds the updated head. A merge without that recorded acceptance activates nothing, and D031 remains the operative first-GA build-host policy until D033 is lawfully integrated with it.

## D053 — FixturePrivacyLint entry-point identity successor (Issue #465)

**Status: HUMAN SELECTED — NOT OPERATIVE UNTIL THE PRE-MERGE HUMAN CONFIRMATIONS BELOW ARE RECORDED ON ISSUE #465, LAWFUL MERGE AND AUTHENTICATED MERGED READBACK.** On 2026-12-11 the Human selected option A8 of the Q002/PLAN-03/U2 assessment: rename the product from FixtureGuard to FixturePrivacyLint with a new GitHub-owner Maven namespace, a CLI launch-class simple-name change only, and an in-place rename of the existing public repository. Issue #465 records that selection and requires this dedicated governing successor before any implementation. This decision appends this section and updates one `docs/current-status.md` sequencing entry. It renames nothing and authorizes no implementation, export, repository rename, namespace or account action, publication, readying, merge or issue closure.

### Decision change evidence

#### Previous decision

- D001 names the product `FixtureGuard` and selects `dev.fixtureguard` as both Java package and Maven group.
- D002 names the modules `fixtureguard-core`, `fixtureguard-cli` and `fixtureguard-maven-plugin`. The implemented POMs use those names, plus `fixtureguard-parent`, as artifact IDs.
- D007 locks the command forms `fixtureguard check --config fixtureguard.yml` and `fixtureguard version`; D017, D019, D020 and D023 repeat that `fixtureguard` program token.
- D020 takes the version value from the declared version of the running `dev.fixtureguard:fixtureguard-cli` artifact.
- D021 makes `fixtureguard.config` the sole Maven user property for `config`. The implemented plugin descriptor uses goal prefix `fixtureguard`.
- D024 selects the `FixtureGuard 1.0.0` tag annotation and GitHub Release title, the `fixtureguard-cli-1.0.0.jar` asset and its `.sha256` asset, namespace `dev.fixtureguard` proven by control of `fixtureguard.dev`, the `dev.fixtureguard:fixtureguard-{parent,core,maven-plugin}:1.0.0` Central closure, and documented `java -jar fixtureguard-cli-1.0.0.jar` usage.
- D025 makes `AlloysP/fixtureguard-release` the sole public source, tag, GitHub Release, attestation, source-link and Central SCM identity. Once public, that repository, its public commit and its append-only history are immutable release obligations, and a topology or release-identity change needs a later dedicated decision.

State at registration (`main` `938908985a1777fb2dd7eb4e984d8ffad834aa91`, `AGENTS.md` blob `30b65fe517fc2cf64a11ad3fb1195de8eacc50e3`, authenticated `HOLD`): the sole launch class is `dev.fixtureguard.cli.FixtureGuardCli` and the reactor version is `0.1.0-SNAPSHOT`. `AlloysP/fixtureguard-release` has been public since 2026-12-10 with the single commit `ecddb721a8a8db6bb8135fecea5f3caa63202f02` (version `0.1.0-SNAPSHOT`) and no tag or release; D024 state `PUBLIC_CAPABILITY_VERIFIED` holds for that exact hosted state only. On 2026-12-11 Maven Central had no `dev/fixtureguard` or `io/github/alloysp` path. No candidate is frozen, nothing is signed or published, and there is no GA.

#### Proposed change

The selected entry-point identity is:

| Surface | Before | After D053 |
| --- | --- | --- |
| Product and brand name in user-facing text, except the retained identities below | `FixtureGuard` | `FixturePrivacyLint` |
| Maven group and Central namespace | `dev.fixtureguard`, proven by control of `fixtureguard.dev` | `io.github.alloysp`, proven through the `AlloysP` GitHub user account as Central requires |
| Parent, core, CLI and Maven-plugin artifact IDs | `fixtureguard-parent`, `fixtureguard-core`, `fixtureguard-cli`, `fixtureguard-maven-plugin` | `fixtureprivacylint-parent`, `fixtureprivacylint-core`, `fixtureprivacylint-cli`, `fixtureprivacylint-maven-plugin` |
| First public Central closure | `dev.fixtureguard:fixtureguard-{parent,core,maven-plugin}:1.0.0` | `io.github.alloysp:fixtureprivacylint-{parent,core,maven-plugin}:1.0.0` |
| D020 version source | `dev.fixtureguard:fixtureguard-cli` | `io.github.alloysp:fixtureprivacylint-cli` |
| GitHub CLI and checksum assets | `fixtureguard-cli-1.0.0.jar`, `fixtureguard-cli-1.0.0.jar.sha256` | `fixtureprivacylint-cli-1.0.0.jar`, `fixtureprivacylint-cli-1.0.0.jar.sha256` |
| Tag annotation and GitHub Release title | `FixtureGuard 1.0.0` | `FixturePrivacyLint 1.0.0` |
| Documented CLI usage | `java -jar fixtureguard-cli-1.0.0.jar` | `java -jar fixtureprivacylint-cli-1.0.0.jar` |
| Notational program token in the D007, D017, D019, D020 and D023 command forms | `fixtureguard` | `fixtureprivacylint` |
| Maven plugin goal prefix | `fixtureguard` | `fixtureprivacylint` |
| Maven user property for `config` | `fixtureguard.config` | `fixtureprivacylint.config` |
| Sole public CLI launch class | `dev.fixtureguard.cli.FixtureGuardCli` | `dev.fixtureguard.cli.FixturePrivacyLintCli` |
| Public release-source repository | `AlloysP/fixtureguard-release` | the same hosted repository renamed in place to `AlloysP/fixtureprivacylint` |
| Private development repository | `AlloysP/fixtureguard` | unchanged |

Implemented today: the artifact IDs, CLI JAR name stem, goal prefix, user property, launch class and repository URLs in the POMs. Planned only: the namespace, the Central closure, the `1.0.0` assets and title, and the public repository's name.

The program token names the CLI process in notation only. D024 selects no installed command, and D053 implies none. The argument grammar after the token (`version`, `check --config <path>` and D023's optional `--format`) is unchanged. As D021 and D023 already treat them, example configuration filenames such as `fixtureguard.yml` are illustrative, not defaults, and documentation may change them without semantic effect.

Deliberately retained, and named as such in the migration notice:
- Java package `dev.fixtureguard` and every other package, type and resource path, including `dev/fixtureguard/cli/artifact-version.txt`;
- reactor module directory names;
- the `check` goal and its `config` parameter;
- the exact `MojoFailureException("FixtureGuard findings detected.")` message;
- the `fixtureguard.config.v1`, `fixtureguard.waivers.v1`, `fixtureguard.report.v1`, `fixtureguard.text.v1`, `fixtureguard.sarif.v1`, `fixtureguard.version.v1` and `fixtureguard.diagnostic.v1` identities;
- `fgfp1` and every fingerprint value;
- the SARIF driver name `FixtureGuard`, `fixtureguard/fgfp/v1`, `fixtureguardSarifMapping` and `fixtureguardWaiverState`;
- every other internal `fixtureguard`-named identifier, including recovery, provenance, task-manifest, tooling and synthetic integration-test identities such as `dev.fixtureguard.it`;
- every D013–D023 semantic and byte contract;
- the first public version `1.0.0`;
- all historical decisions, evidence, commit messages and Git history, which keep the names they had.

The CLI keeps exactly one runnable entry point. No alias class, relocation POM, parallel old-name artifact or runtime bridge is selected. There is no old-name prohibition, with one exception: no repository named `fixtureguard-release` may be created under `AlloysP` after the rename, because that breaks GitHub's redirect. The `pluginGroups` setting is not required; wherever short-prefix resolution is not guaranteed, documentation shows fully qualified plugin coordinates.

Superseded clauses, and only these:
- D001's product line and the Maven-group half of its package-and-group line;
- the program token of the D007, D017, D019, D020 and D023 command forms;
- D020's version-source artifact;
- D021's user-property name;
- in D024, the tag/title, asset, namespace and ownership-proof, Central-coordinate, parent/core artifact-name, documented-usage and `GITHUB_PUBLISHING` title values;
- in D025, the repository name and the `FixtureGuard 1.0.0` GitHub Release title in its sole-public-source clause.

D025's rule that the exact export commit is the sole D024 source commit is unchanged; it applies, through D025's future release-source update route, to the new approved descendant (see below). Every D024/D025 role of `AlloysP/fixtureguard-release` passes to the same hosted repository under `AlloysP/fixtureprivacylint` after the Human renames it and the rename is read back. D002's module names stay module and directory names; only the artifact IDs change. Every other clause of every decision is unchanged.

From adoption, D053 prevails for the named identities over every same-level text in `AGENTS.md`, `CODEX.md`, `README.md`, `docs/architecture.md`, `docs/milestones/first-ga.md`, `docs/reference/` and `docs/guides/` that restates a superseded value, until the implementation PR updates it. Known instances:
- `AGENTS.md` "Locked engineering boundaries": user property, launch class, shaded-JAR path and `Main-Class`;
- every `docs/reference/` file: the D024 summary paragraph at the top and the launch-class, shaded-JAR and `Main-Class` block;
- `docs/reference/cli.md`, `docs/reference/public-contracts.md` and `docs/reference/configuration-v1.md`: command forms, version-source GAV, JAR name and launch class;
- `docs/reference/maven-plugin.md`, `docs/reference/public-contracts.md` and `docs/reference/configuration-v1.md`: user property;
- `docs/architecture.md`: summary paragraph, launch class and JAR, `FixtureGuardCli.main` and user property;
- `docs/milestones/first-ga.md`: command form, user property, selected public release-source repository and release identities;
- `README.md`, `CODEX.md`, `docs/guides/get-and-verify.md` and `docs/guides/first-ga-operator-playbook.md`.

Where those texts describe the current implementation, they remain accurate until then. Where they state the old selection, D053 governs.

Public cutover follows the existing routes, in this order, each step under its own separate Human authorization:

1. A separate implementation PR changes the identities above in this repository and is qualified under the then-applicable gates.
2. The Human approves one exact private source state. The two complete independent source stages that D028 and D030 require produce the new deterministic export. A new private `fixtureguard.release.provenance.v1` record binds it.
3. As D028 requires, target preflight and creation of one append-only descendant commit of `ecddb721a8a8db6bb8135fecea5f3caa63202f02` form a separate Human-controlled objective. The exported delta and its public-hosted consequences are reviewed as D025 requires for future release-source updates.
4. The Human renames the hosted repository in place. The observed owner and name, redirect, forks and network relationships, and settings are then read back.
   - The rename is not a recreation, transfer, fork or history import. D025's empty-start requirement was satisfied when the repository was created on 2026-12-10 and is not imposed again.
5. The Human authorizes one normal push of the approved descendant. `VISIBILITY_AUDIT_PASSED` and `PUBLIC_CAPABILITY_VERIFIED` are then re-established for the new exact hosted state only by D024/D025's complete audit, or the recheck D025 allows, with the Human's explicit approval of its `PASS`, followed by public-capability verification. The 2026-12-10 states do not transfer to it.

From adoption until step 5 is read back, no candidate freeze, signing, tag, release or publication may use either the old or the new identity.

#### Necessity

The Human selected the new name. D024 and D025 lock the old release identity, and Issue #465 forbids implementation before this successor.

#### Schedule impact

R5 candidate freeze waits for the implementation PR, any qualification the changed POMs require, the new export, the rename and the recheck. The domain prerequisite of the namespace step disappears.

#### Support and maintenance impact

There is one public product name. The legacy-named format identities stay permanently and are documented once. No alias, relocation or migration machinery is maintained.

#### Compatibility or migration impact

**D024.** Semantic Versioning, immutability and the deprecation rule attach to public versions and to deprecations actually selected.
- No version is public on either channel: Central holds no `dev.fixtureguard` artifact, and the public repository has no tag or release.
- No deprecation has ever been selected, so the deprecation rule has no operand.
- D024 makes development versions never public first-GA channel artifacts.
- Whether the documented direct class-name launch path is a D024-supported invocation is moot: no version exists, and D053 keeps exactly one launch class under the new simple name. Direct Java use of CLI implementation classes is unsupported under D024.
- Consumer evidence is unresolved: no consumer or integration of the old names is known, and the public repository's stars, forks and clones could not be read from this decision's environment. This is immaterial to D024, because only a public version or a selected deprecation creates an obligation, and only a resolvable artifact binds a consumer to a GAV. The forks and network relationships are read back before the rename (cutover step 4).

The rename therefore changes the future supported surface before any version exists. It breaches no D024 obligation and needs no alias or security exception, and the renamed identity becomes the supported `1.0.0` surface.

**D025.** The repository has been public since 2026-12-10, so the repository, its public commit and its append-only history are immutable release obligations. D053 keeps them: the same hosted repository continues under its new name, commit `ecddb721…` stays reachable and unrewritten, and later content arrives only as an append-only descendant. The repository name and release title are the only changed elements, and this dedicated decision is the later decision D025 requires.

Commit `ecddb721…` ("FixtureGuard 1.0.0 source") was the planned `1.0.0` source: its tracked `0.1.0-SNAPSHOT` version is projected to `1.0.0` at build time under the merged candidate tooling. It was never tagged, frozen or released. Renamed coordinates need new source, so D053 replaces that planned source: the approved descendant from cutover step 3 becomes D024's sole `1.0.0` source commit under D025's future release-source update route. The Human's earlier approval of `ecddb721…` is not transferred to the descendant. The `docs/current-status.md` statement that candidate freeze is next, from the exact public source commit, is updated accordingly.

A concise migration notice tells users of the public development source what changed and what was deliberately retained. A notice is information, not a deprecation waiver.

#### Required test changes

In the implementation PR only:
- Update the existing tests, guards and pins that bind the old coordinates, filenames, launch class, prefix, property or repository URL.
- Adapt the #339 own-artifact classifier narrowly to the four new artifact IDs, never to all of `io/github/alloysp/`.
- Reconcile the #325 owner pins, offline inputs and qualification needs, and the #463 candidate-freeze constants.
- Keep the synthetic integration-test namespace where appropriate.
- Add no new checker or rename guard.

#### Required documentation changes

This PR appends this section and updates the `docs/current-status.md` sequencing entry. The implementation PR updates the texts listed above to the new identities and adds the migration notice.

### Naming-rights, namespace and slug evidence

Gathered on 2026-12-11. This is suitability evidence, not legal clearance, and the name is not represented as cleared.

- **Sources.** General web search; the GitHub repository search API for `fixtureprivacylint`, `privacylint` and `"privacy lint"`; the npm registry and the PyPI JSON API for `fixtureprivacylint`, `privacylint` and `privacy-lint`; Justia trademark listings surfaced by web search; Central's namespace, coordinates and 2026-09-08 publisher-tier pages; GitHub's repository-renaming documentation.
- **Exact name.** No web result, public GitHub repository, npm package or PyPI package named `fixtureprivacylint` was found.
- **The element `PrivacyLint`.** Six small public GitHub projects use it or `privacy_lint` (2021–2026), each with at most 30 stars. One, created 2026-11-26 under MIT, is a local folder scanner for privacy and security leaks that does not print secrets, a function close to this product's.
  - No registered `PRIVACYLINT` or `PRIVACY LINT` mark was found in those listings.
  - The free official registers (USPTO search, EUIPO eSearch, WIPO Global Brand Database) were not reachable from this decision's environment and were not queried.
  - The earlier naming research behind the Q002 assessment was not available to this decision.
- **Naming assessment.** The element is descriptive and already in informal use. Distinctiveness is modest, and some confusion risk exists with the close-function project. No registered conflicting mark was identified, so this decision does not judge it a blocking material conflict. Relevant classes are 9 and 42, and exposure is worldwide through GitHub and Maven Central. Accepting this residual risk is the Human's decision.
- **Namespace.**
  - Central automatically verifies `io.github.<username>` for an account that signs up with that GitHub user, and otherwise verifies it with a temporary public repository named after a verification key. Organization names are not verified automatically.
  - `AlloysP` (user ID 60519614) is a GitHub user account owning both repositories.
  - Not yet verified: the Central account, and the exact namespace form and status the Portal shows.
  - Central stays free for community open source, and requires Publisher Pro for commercial-nature artifacts from 2026-10-01. D001's posture (no backend, accounts, billing or telemetry) and Apache-2.0 point to community open source.
  - The `fixtureguard.dev` domain is no longer required.
- **Slug.** No public `AlloysP/fixtureprivacylint` exists; private existence was not checkable. GitHub redirects web and Git traffic after a rename, except project Pages URLs and action references.

### Pre-merge Human confirmations and integration rule

Before readying, the competent Human confirms in a current Human-authored message:

1. the Central Portal shows namespace `io.github.alloysp` as verified for the Human's own account;
2. no repository named `fixtureprivacylint` exists under `AlloysP`;
3. the artifacts are community open source, not of a commercial nature;
4. acceptance of the naming risk recorded above, either after the Human's own searches of the three free official registers or explicitly without them;
5. that `ecddb721…` is no longer the planned `1.0.0` source and a new approved descendant replaces it.

If the Portal shows any other namespace form, or the Human finds a material conflict, this decision stops for amendment.

Before readying, the executor records that confirmation verbatim, with its date, as a new Issue #465 comment and reads it back. The PR head does not change, so D012's separate exact readying and merge grants, which may be given in the same message, bind the head they name. A merge without that recorded and read-back confirmation activates nothing. Merging makes D053 effective from authenticated merged readback only. Implementation, export, repository rename, push, audit, signing and publication each keep their own separate Human authorization. D053 grants no qualification, `PASS`, release or GA credit.

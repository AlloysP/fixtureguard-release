# Current project status

This is the sole canonical checked-in summary of FixtureGuard's project-wide
mutable status. It is non-authoritative and subordinate to `AGENTS.md`, adopted
decisions, the normative [first-GA milestone](milestones/first-ga.md),
[architecture](architecture.md), task-relevant [reference contracts](reference/),
and the governing objective. Implementation, tests, guards, and CI are evidence;
they do not create authority or override those sources.

Every statement below must remain privacy-safe and evidence-backed. If this
summary contradicts superior authority or direct evidence, the contradiction is
a fail-closed reconciliation defect: stop, preserve the higher authority, and
repair this summary through a bounded objective. This document never
authenticates its containing commit as the authoritative repository head and
never turns local or hosted validation into release, publication, audit,
readiness, or GA evidence.

## Implemented capabilities

- Core implements the bounded D013-D019 resolved-selection, detection,
  waiver-evaluation, semantic-report, and canonical JSON/text operations, plus
  the direct D022 SARIF renderer.
- The CLI implements the exact D023 text/JSON/SARIF selector, D020 diagnostic and
  transport behavior, direct class-name execution, and the reproducible shaded
  JAR. The Maven module implements D021's sole text-only `check` goal and its
  supported/unsupported Invoker matrix.
- Repository-local tooling implements only D024's credential-free, non-live
  candidate assembly and validation slice from real reactor products. It uses
  transient synthetic signing material and performs no hosted or credentialed
  release action.
- Issue #323 implements D028's deterministic manifest/tree identities, exact
  approved-source byte and mode preservation, bounded private provenance
  construction, and an independent read-only verifier. Focused qualification
  uses only synthetic source repositories and establishes this component only.
- Issue #324 implements the bounded D030 staging-attempt lifecycle owner for
  paired fresh roots, permanent abandonment and replacement, lifecycle-local
  evidence, and accepted-evidence custody. It consumes Issue #323's interfaces,
  performs no stage-acceptance decision, and authorizes no physical cleanup.
- Issue #339 implements the D033 public Java/Maven prerequisite owner:
  authenticated Temurin, Maven, and Maven Wrapper inputs, cold and offline
  builds against the committed closure, isolation probes, and expected-red
  controls. Issue #325 implements the D028/D030 isolated two-stage
  qualification owner over the Issue #323, #324, and #339 owners: per-stage
  export, completeness, clean builds, equality, expected-red controls, and
  accepted custody. Each has one recorded qualified D033 result on its merged
  tree, limited to its own scope and disclosed assurance losses.
- Issue #321 implements the D028 private provenance binding of a kept accepted
  Issue #325 attempt to a separately created public commit whose complete tree
  equals the accepted tree, with its own expected-red controls. Its evidence
  stays on the private side.

## Deferred capabilities

- Output destinations and file writes, nominated or configuration-resolved
  SARIF facades, Maven report formats, other CLI arguments, launch scripts, and
  installed-command delivery remain unimplemented.
- No release-target preflight, public-source commit creation, or push
  operation is implemented; these remain a separate Human-controlled objective.
  Production private-source nomination, source export, accepted staging export,
  and public-source commit remain unperformed or unestablished. Live release/channel
  preparation, real signing, publication, migration, and external commercial,
  client, or large-corpus validation remain unperformed.

## Recovery and lifecycle state

- The D027 Issue #152 recovery lifecycle and the subsequent reconciliation are
  complete. The adopted recovery commit is
  `d3e2dc50562b3fd2e5c4a1ef4264ab96ec433f5a`; reconciliation completed through
  PR #173 and commit `f819cf635413bc66a362d0f14e59c6d660de0292`, with hosted
  CI run `31391520972` successful on that reconciliation commit. External trust
  and authoritative verification evidence remain external; repository guards
  remain structural only.
- D028 is adopted authority. Issue #148 completed only the D025
  release-repository creation prerequisite. Its bounded creation-time evidence
  recorded private visibility, a genuinely empty repository, and no imported
  Git or hosted history within that operation's evidence scope. The later
  complete visibility/privacy audit was not performed.

## Repository-local validation and process evidence

- The repository contains focused documentation/configuration/report consistency,
  privacy, package, candidate, recovery, Maven, and local-readiness checks. A pass
  is evidence only for the exact tested state and cannot authenticate another
  commit or satisfy a release gate.
- `common-practice-adoption.json` records repository-local adoption of
  common-practice baseline `1.0.0` and the closed CEP-001 through CEP-017
  inventory. CEP-006 is repository-local evidence grounded in the superior
  ordinary-repair authority in `AGENTS.md`; CEP-016 remains the bounded backup
  exception.
- FixtureGuard has withdrawn its repository-local CEP-018 assurance claim. The
  CI workflow retains its sole `verify` job for pull requests and has no
  ordinary push-to-`main` full trigger. Under `HOLD`, project-owned checks are
  advisory. The historical two intentional skips remain `Qualify canonical
  task manifests` and `Validate repository contracts`. The nine Issue #398
  checks skip only when authenticated `HOLD` comes from the PR base and the
  candidate workflow blob equals that base workflow blob; the implementing PR
  runs all nine. Every skipped result is unqualified and supplies no D029,
  release, or GA credit.
- The root `AGENTS.md` user-facing product-surface complexity policy and its
  single subordinate conditional task checkpoint remain FixtureGuard-owned
  policy without a repository-local CEP-019 adoption claim.

## Current blockers and sequencing

- D024 remains `UNPREPARED`. The development repository remains private. Issue
  #148 completed only the D025 release-repository creation prerequisite. The
  later complete visibility/privacy audit remains unperformed, and no audit
  `PASS` is established.
- Any later release work must follow the adopted D024-D028 state, visibility,
  provenance, trust, and human-authorization gates in order. In particular,
  release-source nomination/export and the required visibility/privacy audit
  precede candidate freeze, signing, publication, external validation, audit
  `PASS`, readiness, and GA.

## Release, publication, and readiness state

The checked-in default reactor, artifacts, and ordinary `fixtureguard version`
output remain `0.1.0-SNAPSHOT`; an explicit local candidate invocation may
project exact `1.0.0` without changing tracked files or refs. No visibility
audit, public-capability transition, candidate freeze, real credential or key,
tag, hosted release or asset upload, attestation, Central deployment or
publication, external validation, audit `PASS`, release declaration, readiness,
or GA transition is established. Repository creation does not establish
release, publication, audit, readiness, or GA status. Repository-local or
hosted-CI success likewise does not establish those states.

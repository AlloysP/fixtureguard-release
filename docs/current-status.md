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
- The Issue #140 candidate tool implements only D024's credential-free, non-live
  candidate assembly and validation slice from real reactor products. That tool
  uses transient synthetic signing material and performs no hosted or
  credentialed release action.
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
- Issue #463 implements the D024/D025 candidate-freeze tooling owner. Its build
  step authenticates its inputs, compares the complete candidate-build closure
  with committed pins, and compares two offline sandboxed builds of an exact
  public source commit byte for byte into an unsigned inventory. Its signing
  step is started by no other step and is for the Human key custodian to run
  with the Human's own GnuPG. Its verify-and-seal step uses the public key and
  no private key material. The tooling never generates, imports, exports,
  reads, or stores a private key or passphrase; its tests use only transient
  synthetic keys. No candidate-build D033 attempt, real-key signature, or
  frozen candidate exists, and the tooling establishes no D024 transition.
- Issue #465 implements D053's entry-point identity in this repository: Maven
  group `io.github.alloysp`, artifacts `fixtureprivacylint-parent`, `-core`,
  `-cli` and `-maven-plugin`, plugin prefix `fixtureprivacylint`, user
  property `fixtureprivacylint.config`, launch class
  `dev.fixtureguard.cli.FixturePrivacyLintCli`, and POM and SCM URLs for
  `AlloysP/fixtureprivacylint`. The retained legacy identities and all output
  bytes are unchanged. The public repository is not yet renamed. It moves
  the Issue #339 owner's reactor-artifact path and expected-red control
  project name to the new identity and updates the Issue #325 owner's pins to
  match, so the recorded D033 results
  for those owners do not cover the changed owners until a new D033 attempt.

## Deferred capabilities

- Output destinations and file writes, nominated or configuration-resolved
  SARIF facades, Maven report formats, other CLI arguments, launch scripts, and
  installed-command delivery remain unimplemented.
- No release-target preflight, public-source commit creation, or push
  tooling is implemented; each such operation remains a separate
  Human-controlled action.
  Live release/channel preparation, real signing, publication, migration, and
  external commercial, client, or large-corpus validation remain unperformed.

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
  Git or hosted history within that operation's evidence scope. A new empty
  private `AlloysP/fixtureguard-release`, created by the Human on 2026-12-10,
  replaced that first repository as the release repository.
- Under separate Human grants, Issue #457 performed the production
  private-source nomination and its accepted two-stage export, and Issue #458
  performed the release-target preflight, the public-source commit
  `ecddb721a8a8db6bb8135fecea5f3caa63202f02` with tree
  `30deda8c70b27a4b05be2ea438eb010702445986`, its private D028 provenance
  binding, and one push to the new release repository. Each claims one
  qualified D033 result limited to its own scope and disclosed assurance
  losses; the evidence and the private source identity stay on the private
  side.
- Issue #454 performed the D024/D025 visibility/privacy audit of the exact
  hosted state of `AlloysP/fixtureguard-release` whose only ref is
  `refs/heads/main` at that public-source commit, with the method, findings
  and limits of observation stated in its audit record. On 2026-12-10 the
  Human approved audit `PASS` for the hosted state of
  `AlloysP/fixtureguard-release` at commit
  `ecddb721a8a8db6bb8135fecea5f3caa63202f02`; Issue #454 record 7584218831
  holds the audit and record 7584295754 holds that decision.
- Under the Human's separate grant for that exact audited state, Issue #460
  performed the D024/D025 public-capability step. On 2026-12-10 at 13:23:29
  UTC one visibility change made `AlloysP/fixtureguard-release` public; Issue
  #460 record 7587434575 holds the pre-action state and record 7587565610 holds
  the change and its readback. The readback found the repository public and
  the audited state otherwise unchanged: only ref `refs/heads/main` at commit
  `ecddb721a8a8db6bb8135fecea5f3caa63202f02`, one commit, 491 files, no tag
  or release, Actions disabled, the `protect-main` ruleset active, and
  immutable releases enabled with no existing release. No explicit
  build-attestation capability was proven: D040 (A6.5) retired it as a
  prerequisite of this state, although the historical D024 and D025 text
  still names it. No automatic release attestation exists before publication.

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

- The D024 release state is `PUBLIC_CAPABILITY_VERIFIED` for the exact
  release-repository state read back on 2026-12-10 and for no other state.
  The development repository remains private. This state authorizes no later
  step. A hosted state that differs from the one read back is not covered by
  it and needs the applicable audit or recheck before any irreversible
  transition.
- D053 (Issue #465) selects FixturePrivacyLint as the successor product
  identity, and this repository implements it. Before any candidate freeze, a
  new D033 attempt of the changed Issue #325 and #339 owners, a new approved
  export appended as a descendant of the current public commit, the in-place
  repository rename and push, and the applicable audit or recheck must be
  completed and read back.
  Candidate freeze then needs two byte-identical controlled builds from that
  new public source commit, the Human's approval of that source and of the
  frozen inventory, and the Human's separate authorization of real-key access
  and signing, among the other D024/D025 prerequisites.
- Any later release work must follow the adopted D024-D028 state, visibility,
  provenance, trust, and human-authorization gates in order. In particular,
  release-source nomination/export and the required visibility/privacy audit
  precede candidate freeze, signing, publication, external validation, audit
  `PASS`, readiness, and GA.

## Release, publication, and readiness state

The checked-in default reactor, artifacts, and ordinary `fixtureprivacylint version`
output remain `0.1.0-SNAPSHOT`; an explicit local candidate invocation may
project exact `1.0.0` without changing tracked files or refs. The transitions
to `VISIBILITY_AUDIT_PASSED` and to `PUBLIC_CAPABILITY_VERIFIED` recorded
above are the only established D024 transitions. No candidate freeze, real
credential or key, tag, hosted release or asset upload, attestation, Central
deployment or publication, external validation, release declaration, readiness,
or GA transition is established. Repository creation does not establish
release, publication, audit, readiness, or GA status. Repository-local or
hosted-CI success likewise does not establish those states.

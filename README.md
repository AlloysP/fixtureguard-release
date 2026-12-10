# FixtureGuard

FixtureGuard (project P038) is a local-first, offline checker for accidental private
data in explicitly nominated test fixtures, mocks, examples, and test
resources. The public release-source repository is
`AlloysP/fixtureguard-release`: use it for source, release downloads, and
release issues. `AlloysP/fixtureguard` is the private development repository;
it is not a public source, SCM, or download location. The Java package and
Maven group are `dev.fixtureguard`.

The sole project-wide summary of mutable implementation, recovery, validation,
blocker, release, and readiness facts is the non-authoritative
[current project status](docs/current-status.md). Product authority remains in
the decisions, milestone, architecture, and reference contracts linked below.

## Product boundary

FixtureGuard is not a detect-all-PII, compliance, anonymisation,
secret-scanning, production-data, masking, synthetic-data, or hosted-policy
product. The normative inclusion and exclusion cut line is the
[first-GA milestone](docs/milestones/first-ga.md). The
[scan contract](docs/reference/scan-contract.md),
[configuration](docs/reference/configuration-v1.md),
[waiver](docs/reference/waiver-file-v1.md),
[public output](docs/reference/public-contracts.md),
[JSON](docs/reference/report-schema-v1.md),
[text](docs/reference/text-report-v1.md),
[SARIF](docs/reference/sarif-report-v1.md),
[CLI](docs/reference/cli.md), and
[Maven](docs/reference/maven-plugin.md) references own their exact public
contracts.

Incomplete input is never clean. Raw or normalized matched values remain
transient detector inputs and never enter findings, fingerprints, reports,
diagnostics, logs, tests, or release evidence.

## Locked command surface

The selected public command forms are exactly:

```text
fixtureguard check --config fixtureguard.yml
fixtureguard check --config fixtureguard.yml --format text
fixtureguard check --config fixtureguard.yml --format json
fixtureguard check --config fixtureguard.yml --format sarif
fixtureguard version
```

The optional `--format` pair appears only after `--config <path>`, occurs at
most once, and accepts only exact case-sensitive `text`, `json`, or `sarif`.
Omission selects text. The repository does not provide an installed
`fixtureguard` launcher. See the [CLI contract](docs/reference/cli.md) for exact
grammar, exits, bytes, diagnostics, transport, and adapter boundaries.

## Maven `check` goal contract

D021 selects one thread-safe aggregator goal, `check`, with default phase
`verify`, one required Maven project, no dependency resolution, and no lifecycle
fork. Supported lifecycle use binds exactly one non-inherited execution in the
included top-level reactor-entry aggregator; supported direct use invokes
exactly one goal against one entry POM. The only semantic parameter is `config`
with user property `fixtureguard.config`. Maven remains canonical-text-only and
depends on core, never the CLI. The complete supported and unsupported shapes,
logging, and failure mapping are in the
[Maven plugin contract](docs/reference/maven-plugin.md).

## Get and verify FixtureGuard 1.0.0

FixtureGuard `1.0.0` uses two channels: the CLI JAR in the `FixtureGuard 1.0.0`
GitHub Release of `AlloysP/fixtureguard-release`, and the Maven plugin
`dev.fixtureguard:fixtureguard-maven-plugin:1.0.0` on Maven Central. The
[get-and-verify guide](docs/guides/get-and-verify.md) covers downloading the
CLI JAR and its SHA-256 file, verifying the immutable release, running it with
Java 21, the Maven plugin coordinates, and rebuilding `1.0.0` from the tagged
source.

## Build and local validation

The Java 21 reactor uses the checked-in Apache Maven Wrapper. The Wrapper pins
Maven 3.9.16. Its module dependency direction is:

```text
fixtureguard-core
fixtureguard-cli              -> fixtureguard-core
fixtureguard-maven-plugin     -> fixtureguard-core
```

Core's sole production dependency is SnakeYAML Engine 3.0.1, an internal
implementation choice behind the library-neutral D017 control-document
contract. For current implemented and deferred capabilities, consult only the
[current status](docs/current-status.md).

Common repository-local validation commands are:

```text
./mvnw --version
./mvnw -B -ntp -pl fixtureguard-core -Dtest=DocumentationConfigReportSchemaConsistencyEvidenceTest test
./mvnw -B -ntp verify
./scripts/docs-check.sh
./scripts/privacy-check.sh
./scripts/package-check.sh
./scripts/first-ga-candidate-check-test.sh
./scripts/first-ga-candidate-check.sh
./scripts/first-ga-local-readiness-test.sh
./scripts/first-ga-local-readiness.sh
```

Three of these need the private development repository and do not run in a
clone of the public release repository: `./scripts/docs-check.sh` needs its
history, and `./scripts/first-ga-candidate-check.sh` and
`./scripts/first-ga-local-readiness.sh` need its remote identity; to rebuild
from a public clone, follow the
[get-and-verify guide](docs/guides/get-and-verify.md#rebuild-from-source).

These commands produce evidence only for the exact tested state. They do not
establish release, publication, external validation, audit, readiness, or GA.

## Authority map

- [AGENTS.md](AGENTS.md) is the normative workflow for Codex and other agents.
- [Decisions](docs/decisions.md) record adopted product and governance
  authority.
- [First-GA milestone](docs/milestones/first-ga.md) owns the normative cut line
  and gates.
- [Architecture](docs/architecture.md) owns module responsibilities and
  dependency direction.
- [Reference contracts](docs/reference/) own exact public behavior.
- [Current project status](docs/current-status.md) is the sole canonical,
  non-authoritative project-wide mutable-status summary.
- [CODEX.md](CODEX.md) is navigation only and does not replace `AGENTS.md`.

Locked product, architecture, privacy, CLI, schema, detector/default,
distribution, or GA-scope changes require a dedicated decision PR and human
review.

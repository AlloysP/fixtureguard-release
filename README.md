# FixturePrivacyLint

FixturePrivacyLint (project P038) is a local-first, offline checker for accidental private
data in explicitly nominated test fixtures, mocks, examples, and test
resources. The public release-source repository is
`AlloysP/fixtureguard-release`, which D053 renames in place to
`AlloysP/fixtureprivacylint` before release; after the rename, use
`AlloysP/fixtureprivacylint` for source, release downloads, and release
issues. `AlloysP/fixtureguard` is the private development repository;
it is not a public source, SCM, or download location. The Maven group is
`io.github.alloysp`; the Java package remains `dev.fixtureguard`.

The sole project-wide summary of mutable implementation, recovery, validation,
blocker, release, and readiness facts is the non-authoritative
[current project status](docs/current-status.md). Product authority remains in
the decisions, milestone, architecture, and reference contracts linked below.

## Migration from FixtureGuard

D053 renamed the product from FixtureGuard to FixturePrivacyLint before any
public version. These entry points changed; nothing under the new names is
published yet:

- Maven namespace and coordinates: `dev.fixtureguard:fixtureguard-{parent,core,cli,maven-plugin}`
  became `io.github.alloysp:fixtureprivacylint-{parent,core,cli,maven-plugin}`.
- Maven plugin prefix and property: `fixtureguard` and `fixtureguard.config`
  became `fixtureprivacylint` and `fixtureprivacylint.config`. Short-prefix
  resolution is not guaranteed; use the full plugin coordinates.
- CLI: the JAR `fixtureguard-cli-<version>.jar` became
  `fixtureprivacylint-cli-<version>.jar`, the launch class
  `dev.fixtureguard.cli.FixtureGuardCli` became
  `dev.fixtureguard.cli.FixturePrivacyLintCli`, and the command token
  `fixtureguard` became `fixtureprivacylint`.
- Planned release: the GitHub Release title `FixtureGuard 1.0.0` became
  `FixturePrivacyLint 1.0.0`, with planned assets
  `fixtureprivacylint-cli-1.0.0.jar` and
  `fixtureprivacylint-cli-1.0.0.jar.sha256`.
- Public repository: `AlloysP/fixtureguard-release` will be renamed in place
  to `AlloysP/fixtureprivacylint`.

These identities are deliberately kept: the Java package `dev.fixtureguard` and
every other package, type, and resource path; the reactor module directory
names; the `check` goal and its `config` parameter; the Maven message
`FixtureGuard findings detected.`; the `fixtureguard.config.v1`,
`fixtureguard.waivers.v1`, `fixtureguard.report.v1`, `fixtureguard.text.v1`,
`fixtureguard.sarif.v1`, `fixtureguard.version.v1`, and
`fixtureguard.diagnostic.v1` identities; `fgfp1` and every fingerprint value;
the SARIF driver name `FixtureGuard`, `fixtureguard/fgfp/v1`,
`fixtureguardSarifMapping`, and `fixtureguardWaiverState`; and every other
internal `fixtureguard` identifier; the first public version `1.0.0`; and the
names in historical decisions, evidence, and Git history. CLI output, D019
Maven log messages, and report bytes are unchanged.

There is no alias, old-name artifact, relocation, or compatibility bridge for
the old names.

## Product boundary

FixturePrivacyLint is not a detect-all-PII, compliance, anonymisation,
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
fixtureprivacylint check --config fixtureguard.yml
fixtureprivacylint check --config fixtureguard.yml --format text
fixtureprivacylint check --config fixtureguard.yml --format json
fixtureprivacylint check --config fixtureguard.yml --format sarif
fixtureprivacylint version
```

The optional `--format` pair appears only after `--config <path>`, occurs at
most once, and accepts only exact case-sensitive `text`, `json`, or `sarif`.
Omission selects text. The repository does not provide an installed
`fixtureprivacylint` launcher. See the [CLI contract](docs/reference/cli.md) for exact
grammar, exits, bytes, diagnostics, transport, and adapter boundaries.

## Maven `check` goal contract

D021 selects one thread-safe aggregator goal, `check`, with default phase
`verify`, one required Maven project, no dependency resolution, and no lifecycle
fork. Supported lifecycle use binds exactly one non-inherited execution in the
included top-level reactor-entry aggregator; supported direct use invokes
exactly one goal against one entry POM. The only semantic parameter is `config`
with user property `fixtureprivacylint.config`. Maven remains canonical-text-only and
depends on core, never the CLI. The complete supported and unsupported shapes,
logging, and failure mapping are in the
[Maven plugin contract](docs/reference/maven-plugin.md).

## Get and verify FixturePrivacyLint 1.0.0

FixturePrivacyLint `1.0.0` uses two channels: the CLI JAR in the `FixturePrivacyLint 1.0.0`
GitHub Release of `AlloysP/fixtureprivacylint`, and the Maven plugin
`io.github.alloysp:fixtureprivacylint-maven-plugin:1.0.0` on Maven Central. The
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

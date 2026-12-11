# Maven plugin contract

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects a CLI-only report-format grammar and changes no D021 Maven behavior. Maven remains D019 text-only and has no `format` parameter, JSON projection, or SARIF projection. The CLI implements D023 classification and direct renderer dispatch. Nominated and configuration-resolved SARIF facades, destinations and file writes, Maven formats, other future arguments, workflows and code-scanning integration, installed-command delivery, release and publication, migration, external validation, and GA readiness remain deferred or unimplemented.

D021 selects the first-GA Maven `check` goal runtime and output contract. This
reference is the normative human-readable Maven adapter contract. It changes no
D017 through D020 core configuration, filesystem, report, canonical-text,
diagnostic, CLI, privacy, or wrong-green semantics.

D022 separately selects the exact [SARIF report v1 mapping](sarif-report-v1.md)
from the same complete safe report. It adds no Maven parameter, format,
destination, renderer, logging, exception, lifecycle, or integration behavior;
the Maven goal continues to use only the D019 projection selected by D021.

Issue #105 implements this contract through the sole public final
`FixtureGuardCheckMojo`, with all supporting production types package-private.
Maven Plugin Tools generates `META-INF/maven/plugin.xml` and plugin-help
metadata from that implementation. Focused behavior and privacy tests plus the
complete Maven 3.9.16 supported/unsupported Invoker matrix run through the
Maven module's normal `verify` phase and therefore through normal root-reactor
`verify`. This repository-local implementation and validation evidence is not
release, publication, external-validation, or GA-readiness evidence.

## Goal identity and metadata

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
reactor selections or inherited lifecycle bindings. The Mojo performs no
reactor-project iteration, per-module duplicate scan, repository discovery,
network access, or hosted operation. One supported execution performs one
configuration-resolved FixturePrivacyLint check. There is no other first-GA goal,
alias, per-module mode, or implicit execution.

## Maven roles and feasibility evidence

A reactor aggregator and a parent POM are independent Maven roles:

- the **reactor-entry aggregator** is the Maven entry project whose `pom`
  packaging lists modules and establishes the multi-project build;
- a **parent POM** supplies model inheritance only through a child's
  `<parent>` relationship; and
- the **binding project** is the project whose own POM locally declares the
  FixturePrivacyLint execution.

Execution-level `<inherited>false</inherited>` affects children only through
POM inheritance. Aggregation by itself never copies a plugin execution into a
module's model. Disposable Maven 3.9.16 root-plus-two-child reactors produced:

| Reactor topology | Default or omitted execution inheritance | Execution-level `<inherited>false</inherited>` |
| --- | ---: | ---: |
| Top-level aggregator is also the children's parent | 3 | 1 at the aggregator |
| Top-level aggregator is not either child's parent | 1 at the aggregator | 1 at the aggregator |

In the second topology, neither standalone child named the top-level `pom`
aggregator as its parent, so neither child effective build contained the
FixturePrivacyLint execution. Execution-level non-inheritance remains mandatory: it
prevents propagation when the aggregator is an ancestor parent and is a
harmless visible safeguard when no inheritance edge exists. Omitting it does
not duplicate execution in every topology, but removes the supported guarantee
and permits a later inheritance edge to create duplicates.

D021 selects explicit non-inheriting reactor-entry binding (Option A). A
narrower per-project or direct-only guarantee (Option B) either permits
duplicate scans or adds omission and wrong-green risk. Runtime/session
suppression (Option C) would require hidden, ordering-sensitive markers,
execution-root checks, shared state, reactor inspection, or project selection
with greater parallel-build, privacy, debugging, and support risk.
Descriptor-only `inheritByDefault=false` is not a substitute: the Maven 3.9.16
parent-inheritance probe still executed three times, and Maven Plugin Tools
documents `inheritByDefault` and `executionStrategy` as deprecated and unused.
The Maven [POM reference](https://maven.apache.org/pom.html) defines build-plugin
inheritance, while the Maven Plugin Tools
[`@Mojo` reference](https://maven.apache.org/plugin-tools/maven-plugin-annotations/apidocs/org/apache/maven/plugins/annotations/Mojo.html)
records those descriptor attributes' status.

## Supported lifecycle binding

Supported multi-module lifecycle use requires all of these conditions:

- the binding project is Maven's included top-level reactor-entry aggregator;
- the binding project locally declares exactly one FixturePrivacyLint execution
  beneath the FixturePrivacyLint plugin at
  `project/build/plugins/plugin/executions/execution`;
- that execution contains exactly one `check` goal explicitly bound to phase
  `verify` and contains execution-level `<inherited>false</inherited>` as a
  direct child of the execution;
- the binding project's effective build contains that one execution and no
  other selected project's effective build contains a FixturePrivacyLint execution;
  and
- the invocation includes the binding project.

The reactor-entry aggregator may also be the children's parent, but parenthood
is optional. A distinct or external parent is not the binding location unless
that project is itself the included top-level reactor-entry aggregator. A
declaration inherited from an external parent is not a local binding.

The normative binding shape beneath the FixturePrivacyLint plugin is:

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
`-Dfixtureprivacylint.config=...` user property supplies `config`; missing, null,
empty, or blank configuration still fails as `invalid-configuration`.

This form produces exactly one semantic execution at the included binding
project and none in its children, whether or not that aggregator is their
parent. The following are unsupported for the exactly-once contract:

- plugin-level or descriptor-only non-inheritance;
- `pluginManagement` without an active execution or a profile-activated
  binding;
- a declaration only in an external parent, a non-root binding, a child
  redeclaration or override, or multiple FixturePrivacyLint executions;
- a phase other than `verify`; and
- any lifecycle invocation that omits the declaring aggregator.

Plugin-level `<inherited>false</inherited>` is not selected because it also
changes plugin-configuration inheritance. A child-only or otherwise root-
excluded lifecycle invocation executes FixturePrivacyLint zero times and produces no
FixturePrivacyLint result. That outcome is never a clean FixturePrivacyLint result. The
adapter performs no runtime suppression, compensation, reactor iteration,
child override, project-selection convention, or shared-marker coordination.

## Supported direct invocation

Direct invocation is separate from lifecycle binding and is supported only for
one unambiguous execution project. Exactly one direct FixturePrivacyLint `check` goal
token is requested, and the same request contains no lifecycle phase that
activates a bound FixturePrivacyLint execution.

- **Root form:** the top-level aggregator is the Maven entry project selected
  by the working directory or `-f`; the direct goal executes once there even
  when the full reactor is present.
- **Non-root form:** exactly one non-root POM is the Maven entry project selected
  by its working directory or `-f`; the direct goal executes once there.

In either supported form, the entry project is the executing Maven project and
therefore owns the relative-configuration based-directory rule below. Project-
list modifiers such as `-pl`, `-am`, `-amd`, and `-rf` are outside the
supported direct contract. Disposable Maven 3.9.16 probes observed:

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

## Explicit configuration parameter

The goal has exactly one semantically required parameter named `config`. Its
sole Maven user property is `fixtureprivacylint.config`. The selected explicit forms
are plugin XML such as:

```xml
<config>fixtureguard.yml</config>
```

or:

```text
-Dfixtureprivacylint.config=fixtureguard.yml
```

The shown filename is only an explicit example. It is not a default. The Maven
adapter selects no default filename, auto-discovery, environment-variable
input, alternate property, sidecar, include, profile-specific fallback,
implicit current-directory configuration, or other ambient source. Missing,
null, empty, or blank `config` fails before any core operation as category
`invalid-configuration`. A supplied nonblank value is not trimmed, normalized,
or otherwise rewritten during parameter mapping.
Within the supported lifecycle binding, the `<configuration>` block is optional
only when the explicit `fixtureprivacylint.config` user property supplies this same
required parameter.

### Configuration path base

An absolute configuration `Path` is passed unchanged to the existing core
configuration-resolved semantic-report operation. A relative configuration
`Path` is resolved exactly once against the executing Maven project's based
directory, and that resolved `Path` is then passed unchanged.

Parameter mapping performs no normalization, canonicalization, `toRealPath`
call, or filesystem inspection. It does not use the Maven session root,
`maven.multiModuleProjectDirectory`, the process working directory, repository
discovery, or a fallback base. D017 and D018 remain the sole authority for the
subsequent canonical real-parent configuration-root derivation, secure control
acquisition and revalidation, configured-path resolution, control isolation,
fixture selection, and fail-closed filesystem behavior.

## Runtime ownership and clock

The dependency direction is exactly:

```text
fixtureguard-maven-plugin -> fixtureguard-core
```

The plugin must not depend on `fixtureguard-cli`. The Maven adapter acquires one
UTC clock for each execution, observes exactly one instant, derives one UTC
run-level waiver date, and supplies that date unchanged to the core report
operation. It neither repeatedly reads a clock nor applies the system default
timezone or a Maven-specific date interpretation.

Core remains the sole owner of configuration resolution, scanning, detector
selection and execution, findings, fingerprints, waivers, semantic reports,
ordering, and canonical renderers. The Mojo adds no parser, detector, policy,
fingerprint, waiver, report, sorting, configuration, diagnostic, path,
filesystem, or threat-model semantics. It invokes the existing configuration-
resolved semantic-report operation exactly once and consumes that exact
complete `CanonicalReportV1`, without reconstructing selection, findings,
waiver state, or a report.

The goal uses no `System.exit`, `System.out`, `System.err`, direct file
destination, output-format argument, JSON, SARIF, CLI output planner, CLI
transport primitive, or other process adapter.

## Complete-result logging

A complete clean or finding result is rendered from the same exact semantic
report by the existing D019 canonical text renderer exactly once. Before the
first log call, the adapter completely obtains and validates the renderer
result as strict UTF-8 without BOM and ending in exactly one final LF. It
derives clean/failing state only from `CanonicalReportV1.isClean()` on that
same report. A semantic-report, render, decode, or framing failure emits no
report line and uses the error mapping below.

After validation, the adapter splits only at logical LF delimiters. The final
LF terminates the final logical line and does not create a logged blank line.
For the D019 header and each D019 finding line, in exact D013/D019 order and
multiplicity, the adapter calls Maven `Log.info` exactly once with the LF
removed.
Each Java message payload is exactly the corresponding D019 line.

Maven-added prefixes, colors, timestamps, channel routing, quiet-mode
filtering, lifecycle text, and process-level bytes are outside FixturePrivacyLint's
contract. This is a message-payload contract, not stdout byte parity or reuse
of D020's CLI transport. The adapter emits no banner, summary, count, progress,
duplicate report, footer, JSON, SARIF, snippet, raw value, or additional
successful-output line.

### Clean result

A complete report is clean when it has no finding that is unwaived or expired.
The adapter logs the complete D019 clean text and returns normally. Findings
covered by active waivers remain visible in exact report order and do not fail
the build.

### Finding result

A complete report with at least one unwaived or expired finding is failing.
The adapter logs every line of the complete D019 failing text and then throws:

```text
MojoFailureException("FixtureGuard findings detected.")
```

The message is exactly `FixtureGuard findings detected.` and the exception has
no cause. Expired waivers remain visible and failing. The adapter does not
filter, reorder, deduplicate, summarize, or warn past a finding.

## Incomplete and error mapping

An incomplete scan never returns normally and never logs clean or partial
report text. Core report creation and complete D019 rendering/framing
validation finish before any report line is logged. The adapter performs no
separate plugin-owned error or warning log before throwing. Maven's lifecycle
failure presentation and optional stack-trace framing are outside
FixturePrivacyLint's contract. Fatal JVM `Error` values are not caught or translated.

For a safely mapped failure, the exception message is the exact complete D020
diagnostic line without its final LF:

```text
fixtureguard.diagnostic.v1 category=<category-token>
fixtureguard.diagnostic.v1 category=<category-token> path="<encoded-path>"
```

The angle-bracket placeholders above are replaced and are not output. The
identity, ASCII spacing, category token, D019-derived quoted-string escaping,
and optional-path disposition are exactly D020. A path is present only when
the existing mapping has safely established the D017-root-relative coordinate.
Raw arguments, absolute paths, pre-root paths, unsafe paths, root-wide failures,
and unresolved or indeterminate coordinates are omitted.

Each of these categories throws `MojoFailureException` with the exact safe
diagnostic message and no cause:

- `invalid-configuration`;
- `invalid-waiver`;
- `unavailable-input`;
- `invalid-input`;
- `unsupported-input`;
- `incomplete-input`; and
- `no-supported-input`.

Category `tool-failure` throws `MojoExecutionException` with exactly this
category-only message and no cause:

```text
fixtureguard.diagnostic.v1 category=tool-failure
```

`malformed-usage` is not a Maven runtime outcome because Maven supplies the
typed goal parameter. Missing, null, empty, or blank `config` uses
`invalid-configuration`. Every other ordinary adapter or core failure that
cannot safely retain one of the seven user/input categories collapses to
category-only `tool-failure`. No exception retains or exposes a cause.

## Privacy and wrong-green behavior

D019 lines contain only the fixed text identity, derived outcome, and the eight
safe finding fields. D020-derived exception messages contain only the fixed
diagnostic identity, one closed category, and an eligible safely established
D017-root-relative path. Maven framing does not enlarge those FixturePrivacyLint
payloads.

Report lines, exception messages, adapter logs, tests, and documentation must
not expose raw configuration input, absolute private paths, YAML bytes or
scalar values, parser data, observed sizes, file identity, waiver reasons or
expiry source, raw or normalized matches, snippets, credentials, detector
values, sensitive exception content, or causes. Only synthetic, public,
sanitized, or placeholder evidence may be checked in.

Missing or invalid configuration, missing or unreadable controls or fixtures,
invalid UTF-8, unsupported oversized inputs, races or indeterminate capability,
zero selected supported files, detector or waiver failure, render/framing
failure, and every other incomplete operation fail the Maven build. They never
return normally, log a clean report, warn past the condition, or use partial
findings as a complete result. The D018 threat boundary and its exactly three
excluded event families remain unchanged; no Maven or ordinary-path fallback
weakens the supported fail-closed behavior.

Separately, excluding the declaring reactor-entry aggregator from a lifecycle
invocation schedules no FixturePrivacyLint execution, emits no FixturePrivacyLint report,
and establishes no FixturePrivacyLint outcome. Maven success for that unsupported
invocation is not evidence of a clean FixturePrivacyLint result. A supported clean
result exists only after the adapter logs the complete D019 clean report and
returns normally.

## Compatibility

The goal identity and metadata, supported lifecycle-binding and direct-
invocation forms, reactor-entry and inheritance rules, parameter/property
identity, explicit input sources, path-base and pass-through rules, one-clock
UTC behavior, core-only dependency and ownership, D019 message payloads, and
exception class/message/category mapping are public compatibility obligations.
An incompatible change requires a dedicated decision and a deliberate
compatibility review; an implementation, build, test, descriptor, or
publication change cannot silently alter them.

There is no current migration because the implemented Maven goal has not been
released or published. D021 performs no migration or compatibility shim.

## Implementation evidence and remaining deferrals

The D021 decision change itself selected no runtime Java class or annotation,
POM dependency or plugin version, generated descriptor, implementation test,
Maven Invoker fixture, build change, workflow change, or migration. That is an
adoption-time scope statement, not the current implementation status.

Issue #105 now implements the sole public final `check` Mojo, parameter and
project injection, core-only delegation, D019 logging, D020-derived failure
mapping, and generated `plugin.xml` plus plugin-help metadata. Focused behavior
and privacy tests cover metadata, configuration and path identity, the UTC
clock, clean/finding/error outcomes, exact log framing and order, no partial
result, cause-free exceptions, waiver states, fatal propagation, wrong-green
cases, and CLI/system-output independence. The complete Maven 3.9.16 Invoker
matrix covers direct root and non-root entry projects, parent and non-parent
reactor topologies, effective-build inheritance, supported serial and parallel
root bindings, root-excluded and unsupported selector shapes, exact semantic-
execution counts, both explicit configuration forms, and rejected suppression
substitutes. Maven Invoker is bound to the module's normal `verify`, so normal
root-reactor `verify` runs this evidence.

Additional goals or parameters, skip flags, detector or waiver overrides,
destinations, formats, JSON or SARIF rendering, per-module execution, reactor iteration,
profile fallback, runtime or session suppression, execution-root checks,
markers, shared mutable state, project-selection implementation, incremental-
build behavior, and build-cache integration beyond the selected supported
invocation contract remain deferred or unimplemented.
D024 selects the shared `1.0.0` Central identity and the required metadata,
signing, checksums, provenance, and publication state machine. Only its
credential-free, non-live local candidate-assembly and validation slice is
implemented; live plugin execution, credentials, real-key signing, hosted
release/channel preparation, repository settings, installed-command delivery,
external/commercial/client/large-corpus validation, and GA readiness remain
deferred or unimplemented.

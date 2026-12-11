# Public contracts

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects the exact optional value-bearing CLI report-format grammar and binds `text`, `json`, and `sarif` to unchanged D019, D016, and D022 bytes. The complete safe report and semantic exit remain independent of projection. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations, Maven formats, and other future arguments remain unimplemented.

The CLI implements package-private field-free
`ConfigurationResolvedCheckOutcomePlanner` and immutable
`ConfigurationResolvedCheckOutcome` as a bounded no-I/O planning slice. The
compatibility `plan(Path, Clock)` entrypoint defaults to text, while
`plan(Path, Clock, ReportFormat)` accepts exactly `TEXT`, `JSON`, or `SARIF`.
The planner observes the caller-supplied `Clock` exactly once, derives the run
date in UTC, passes the caller-supplied configuration `Path` unchanged to the
configuration-resolved semantic-report operation once, passes that exact report
unchanged to exactly one selected D019, D016, or D022 renderer, classifies exit `0`/`1` with
`CanonicalReportV1.isClean()`, maps `FixtureSelectionException` through the
existing D020 mapper and diagnostic renderer, maps every other ordinary failure
to category-only `tool-failure`, and returns defensive stdout/stderr payload
bytes. Every exit-`2` plan has empty stdout and exactly one complete D020
diagnostic payload in stderr.

Separately, the CLI implements package-private field-free
`RuntimeOutputTransport` over caller-supplied `ByteChannel` collaborators. It
transports unchanged already-rendered version bytes or an existing immutable
`ConfigurationResolvedCheckOutcome` unchanged. A successful version or check performs
exactly one stdout write with the supplied payload followed by exactly one
flush and returns version exit `0` or the planned check exit `0`/`1` only
after both write and flush return. A stdout write or
flush failure returns exit `2` and makes exactly one attempt to write then
flush one category-only `tool-failure` diagnostic on stderr; a planned exit
`2` touches no stdout and attempts its exact planned stderr bytes unchanged
once. A diagnostic write or flush failure
remains exit `2`. The primitive performs no retry, rollback, rewrite, second
write, channel fallback or switch, close, command/argument/configuration
parsing, supplied version/check payload rendering or semantic inspection, byte
mutation or retention,
exception inspection or retention, does not bind `System.out`, `System.err`, or
`System.exit`, and performs no process-exit application, destination/file
handling, or other executable
wiring, and retains no payload, outcome, channel, exception, or cause.

Separately, the CLI implements package-private field-free
`CallerSuppliedInvocationCoordinator` as the sole classifier for one argument
array, lazy branch-specific ambient-input sources, and stdout/stderr
`ByteChannel` collaborators. It classifies only the exact non-null shapes
`version`, `check --config <path>`, and that check shape followed by exactly
`--format text`, `--format json`, or `--format sarif` without trimming, case
folding, token splitting, aliases, discovery, or ambient reinterpretation. Every other shape
acquires no artifact version, working directory, clock, path, planner,
renderer, or success output and routes one existing category-only
`malformed-usage` diagnostic through `RuntimeOutputTransport`.

Exact `version` acquires the artifact version exactly once from the sole
Maven-filtered classpath resource
`dev/fixtureguard/cli/artifact-version.txt`, uses strict UTF-8 and exact
one-token-plus-final-LF framing with no fallback, passes the exact token to
`VersionOutputV1Renderer` once, and transports those exact bytes once without
acquiring a working directory or clock. The declared current token is
`0.1.0-SNAPSHOT`. Missing, duplicate, unreadable, malformed, or otherwise
unavailable resource data becomes one category-only `tool-failure` attempt.

Each exact check acquires no artifact version. It obtains
`Path.of("").toAbsolutePath()` exactly once and `Clock.systemUTC()` exactly
once, constructs the sole operand as a Java `Path` without filesystem access,
passes an absolute operand unchanged or resolves a relative operand exactly
once against that exact working-directory object, passes the resulting path,
exact clock, and selected `ReportFormat` to the planner once, and transports
the exact outcome once. There is no normalization,
real-path conversion, canonicalization, repository discovery, filesystem
inspection, environment lookup, system-property lookup, or alternate path
source. The existing planner remains the sole instant observation and UTC-date
derivation point.

The package-private `OutputStreamByteChannel` delegates one supplied-array
write and one explicit flush without copy, retry, switch, or close. The sole
public launch class, `dev.fixtureguard.cli.FixturePrivacyLintCli`, is final, exposes
only `public static void main(String[] arguments)`, binds standard process
channels with `FileOutputStream(FileDescriptor.out)` and
`FileOutputStream(FileDescriptor.err)` rather than the suppressing
`System.out` or `System.err` `PrintStream` objects, obtains one final integer
from the coordinator, and applies it through exactly one `System.exit(int)`.
Ordinary source or adapter failures retain no private input and collapse to the
existing category-only `tool-failure`; fatal `Error` values and exit
application failure are not caught or translated. This establishes exact D020
process behavior for direct class-name execution and for the package-stage
executable described next. It does not establish an installed command.

Maven package now replaces the CLI's primary artifact with the self-contained,
reproducible shaded JAR at
`fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar`. Its exact sole
`Main-Class` is `dev.fixtureguard.cli.FixturePrivacyLintCli`.
`scripts/package-check.sh` proves two independent clean package builds are
byte-identical, inspects the dependency closure and archive safety, and runs
exact external-classpath-free `java -jar` vectors for version, malformed-usage,
omitted/text/JSON/SARIF clean and failing checks, and unavailable-input from
outside the repository. CI runs that check after full reactor verification. This is local
and CI package-stage evidence only and changes no D017-D020 runtime semantics.

No nominated canonical-text or SARIF composition facade is implemented. The
CLI implements the exact D023 report-format grammar and directly dispatches
one complete report to one selected renderer through unchanged D020 transport.
External destinations and file writes, other future
arguments, Maven formats, launch scripts, installed-command delivery,
live release/channel preparation, real-key signing, GitHub Releases, publication, migration,
external validation including commercial/client and large-corpus validation,
and GA readiness remain deferred or unimplemented.
D022 selects the exact first-GA mapping in [the SARIF report v1
contract](sarif-report-v1.md) from the same complete safe report without
implementing a renderer or adapter surface.

The D021 Maven adapter is implemented by the sole public final
`FixtureGuardCheckMojo` for goal `check`; it depends inward on core and not on
CLI. Maven Plugin Tools generates `plugin.xml` and `plugin-help.xml` metadata,
focused metadata, behavior, and privacy tests cover the adapter boundary, and
the complete real Maven 3.9.16 supported/unsupported Invoker matrix is
integrated into normal reactor `verify`.

This reference consolidates the planned first-GA semantic surface. D016 locks the canonical report's serialized JSON grammar, and core implements its bounded caller-supplied Java semantic model, canonical JSON renderer, direct nominated-evaluation-to-semantic-report composition, direct nominated-semantic-report-to-canonical-JSON-byte composition, and direct configuration-resolved semantic-report-to-canonical-JSON-byte composition. D017 locks the configuration and waiver-file contracts, and core implements parsing plus merged-D018 explicit-path stable control acquisition, real root/path resolution, detector-set and waiver resolution, control identity/exclusion, parser integration, and immutable complete resolved selection. Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. Merged D019 selects canonical text v1 and the default complete-result console projection. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report and separately implements direct configuration-resolved semantic-report-to-canonical-text-byte composition. D021 selects the Maven `check` goal runtime and message-payload contract, and the Maven module implements it through core-only delegation. D022 selects the SARIF mapping from the same complete report. The CLI implements single-instant UTC derivation, format-aware no-I/O outcome planning, caller-channel transport, exact D023 invocation coordination and direct one-report/one-selected-renderer dispatch, strict artifact-version sourcing, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application; no nominated canonical-text or SARIF composition facade is implemented. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain deferred or unimplemented. D013 defines the resolved safe-finding identity contract in the sections below.

## CLI surface

```text
fixtureprivacylint check --config fixtureguard.yml
fixtureprivacylint check --config fixtureguard.yml --format text
fixtureprivacylint check --config fixtureguard.yml --format json
fixtureprivacylint check --config fixtureguard.yml --format sarif
fixtureprivacylint version
```

- Exit `0`: complete scan with no active finding.
- Exit `1`: complete scan with an unsuppressed or expired-waiver finding.
- Exit `2`: invalid configuration, incomplete or unreadable input, malformed usage, or tool failure.

Under merged D019 and D023, a complete exit-`0` or exit-`1` planned result carries the selected exact D019, D016, or D022 bytes unchanged for stdout; omission remains D019 text, and exit `2` carries no successful or partial report text or other selected report bytes. The format-aware bounded planner is implemented without I/O, caller-channel transport consumes its outcome unchanged, the exact invocation coordinator dispatches that outcome, and the class-name launch path binds descriptor-backed channels and applies the final exit.

D020 is adopted merged authority through PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`. Successful `fixtureprivacylint version` uses the `fixtureguard.version.v1` line identity. D020 requires successful version or complete-check bytes to be pre-rendered before exactly one combined stdout write/flush attempt. A write or flush failure becomes exit `2` with `tool-failure`; observed stdout may be any prefix, including zero or the full bytes, and full bytes followed by exit `2` are not success. There is no retry, rollback, rewrite, second write, or channel switch; the CLI then attempts exactly one `tool-failure` stderr diagnostic under the diagnostic-transport rule. Every other exit-`2` outcome keeps stdout empty and attempts exactly one complete `fixtureguard.diagnostic.v1` line. This narrowly revises D019's transport-failure/no-partial clause; D019 canonical grammar and bytes remain unchanged, and the revision is effective. The closed public categories are `malformed-usage`, `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, `no-supported-input`, and `tool-failure`. Its optional path is only a safely established D017-root-relative coordinate; unresolved, unsafe, raw-argument-derived, pre-root, root-wide, or malformed-Unicode paths are omitted. Diagnostic/exit-`2` stderr grammar plus version text are selected authority.

D020 itself added no implementation. Subsequent bounded work implements the format-aware no-I/O outcome planner, caller-channel transport, exact D023 invocation coordinator and direct renderer dispatch, strict artifact-version sourcing, branch-specific working-directory and clock acquisition, descriptor-backed process channels, and class-name `main` with final exit application. D022 later selected SARIF mapping without implementing it; subsequent bounded core work implements the direct renderer. D023 selected the exact CLI format grammar without runtime implementation; subsequent bounded CLI work implements its parser and direct one-report/one-selected-renderer dispatch. Destination/file writes, SARIF orchestration facades, other future arguments, Maven formats, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and readiness evidence remain absent.

## Maven adapter surface

D021 selects one first-GA Maven goal, `check`, with default phase `verify`,
thread safety, a required Maven project, no dependency resolution, and no
lifecycle fork. It performs no reactor-project iteration, per-module duplicate
scan, repository discovery, network access, or hosted operation.

Supported lifecycle use declares exactly one local execution under the
FixturePrivacyLint plugin in the included top-level reactor-entry aggregator's own
`build/plugins`, with exactly goal `check`, phase `verify`, and execution-level
`<inherited>false</inherited>`. The reactor aggregator may also be the children's
parent, but need not be: aggregation establishes the reactor, POM parenthood
supplies model inheritance, and execution-level non-inheritance affects children
only through that inheritance. The supported effective build schedules one
FixturePrivacyLint execution in the declaring aggregator and none in another selected
project. Excluding that aggregator, including in a child-only lifecycle
invocation, schedules zero FixturePrivacyLint executions and produces no FixturePrivacyLint
result; it is never a clean FixturePrivacyLint result.

Supported direct use supplies exactly one direct `check` goal against exactly
one entry POM selected through the working directory or `-f`, without a
lifecycle phase that also activates a FixturePrivacyLint binding. That entry POM may
be the top-level aggregator or one non-root project. Project-list modifiers,
repeated or mixed direct goals, non-root or multiple lifecycle bindings, child
redeclarations, `pluginManagement`-only declarations, profiles, plugin-level or
descriptor-only inheritance controls, and runtime/session suppression are
unsupported.

The sole required parameter is `config`, with user property
`fixtureprivacylint.config`, accepted only through explicit plugin XML or that
property. The execution's configuration block may be omitted when the property
supplies the required value. Example execution IDs and filenames are
illustrative, not compatibility tokens. Missing, null, empty, or blank input
becomes safe `invalid-configuration` before core execution; no default,
discovery, environment input, alternate property, sidecar, include, profile
fallback, or implicit current-directory configuration exists.

An absolute Maven configuration `Path` passes unchanged. A relative one resolves
exactly once against the executing Maven project's based directory and then
passes unchanged. Mapping performs no normalization, canonicalization,
`toRealPath`, filesystem inspection, session-root or
`maven.multiModuleProjectDirectory` substitution, process-working-directory
fallback, or repository discovery. Each execution acquires one UTC clock while
preserving core's single-instant UTC-date semantics.

The plugin depends only on core and never on CLI. Core remains sole owner of
configuration resolution, scanning, detectors, findings, fingerprints, waivers,
reports, ordering, and canonical renderers. For a complete result, the adapter
renders the same semantic report through D019 once, validates strict UTF-8 and
one final LF before logging, and invokes Maven `Log.info` exactly once per
logical line in order with the LF removed. FixturePrivacyLint contracts the line
payloads only; Maven owns framing and process bytes. The adapter adds no banner,
summary, count, progress, duplicate report, destination, format, JSON, SARIF,
raw value, CLI transport, or direct process output.

Clean and active-only results log completely and return. Unwaived or expired
findings log every line and then throw cause-free
`MojoFailureException("FixtureGuard findings detected.")`. Error outcomes log
no clean or partial report. The exact safe D020 diagnostic line without final LF
is the exception message: the seven configuration/input categories use
cause-free `MojoFailureException`, while `tool-failure` uses cause-free
`MojoExecutionException`. `malformed-usage` is not a Maven outcome. There is no
plugin-owned error log and fatal JVM `Error` is not caught.

The normative surface is [the Maven plugin contract](maven-plugin.md). The
module implements that surface through the sole public final
`FixtureGuardCheckMojo`, package-private execution and diagnostic helpers, an
inward dependency on core only, generated `plugin.xml` and `plugin-help.xml`
metadata, and focused behavior and privacy tests. The complete real Maven
3.9.16 supported/unsupported Invoker matrix is integrated into normal reactor
`verify`. Migration, release, publication, external validation including
commercial/client and large-corpus validation, and readiness evidence remain
absent.

## Configuration contract

The public explicit filename shown by the command is `fixtureguard.yml`. Configuration nominates repository-relative scan paths and controls detector enablement and default semantics. Malformed or unknown configuration is invalid and must never produce a clean result.

D017 locks exact configuration identity `fixtureguard.config.v1` with case-sensitive top-level keys `schema`, `paths`, optional `detectors`, and optional `waiverFile`; the self-contained human-readable grammar is [configuration v1](configuration-v1.md). The explicit `--config` argument is mandatory, and no default-name search or configuration discovery exists. A relative argument resolves once against the captured invocation working directory; an absolute argument is accepted. The real parent of the resolved configuration file is the semantic repository and configuration root. The terminal configuration entry must be a readable, stable, non-symlink regular file with an exact lowercase `.yml` suffix.

`paths` is a required nonempty sequence of repository-root-relative nominations. `detectors` is an optional nonempty sequence: when absent it selects exactly `email`, `payment_card`, and `iban`; when present it completely replaces that default and contains unique values chosen only from those three plus opt-in `public_ipv4` and `fr_phone`. `waiverFile`, when present, is one nonempty repository-root-relative lowercase `.yml` path. Unknown, missing-required, duplicate, null, empty, wrong-shaped, or wrong-typed input invalidates the complete configuration and maps to CLI exit `2` or D021's corresponding cause-free Maven exception; it cannot produce a clean or partial result.

Configuration and waiver inputs use the closed YAML 1.2.2 Core-schema semantic profile defined by D017. It accepts one document, optional document markers, comments, blank lines, flow or block collections, and all standard scalar presentation styles when the resulting implicit node has the required string type. It rejects directives, explicit tags, anchors, aliases, merge keys, recursive graphs, multiple documents, duplicate mapping keys, non-string mapping keys, non-string nodes in string slots, unknown keys, and wrong shapes. It performs no trimming, normalization, coercion, interpolation, expansion, charset fallback, include, import, template, constructor, environment, system-property, local-reference, or remote-reference processing. Output-destination grammar remains deferred.

There is no configuration or waiver auto-discovery, sidecar lookup, inline waiver, cascade, override, or hidden ambient input. CLI, the D021 Maven adapter, environment variables, arbitrary system properties, working directory, configuration directory, and defaults cannot override document values. The CLI working directory participates only in resolving its explicit relative configuration argument; the executing Maven project's based directory participates only in resolving D021's explicit relative `config` parameter. Both adapters map to this one resolved semantic contract without inventing configuration values.

The explicit configuration file and optional linked waiver file are control inputs and contractually ineligible as fixtures inside D018's supported threat boundary. A `paths` entry that directly identifies either control's normalized path or stable regular-file object, including a hard-link alias, is invalid and maps to CLI exit `2` or D021's corresponding cause-free Maven exception; this direct-error rule wins even when another directory nomination contains the same control transitively. Directory traversal, including `paths: ["."]`, excludes either stable control path or stable object identity deterministically before finalizing the fixture set. Indeterminate identity, replacement, or an observable classification race is incomplete input, not permission to scan or exclude uncertain bytes. Inside that boundary, controls never reach D014 fixture loading, strict fixture decoding, detectors, findings, fingerprints, waiver association as a finding, or reports. If no supported fixture remains after the exclusions and ordinary suffix filtering, the existing zero-selected-supported-files error still maps to the same CLI/Maven failure split.

Each control file has an independent inclusive maximum of exactly **1,048,576 encoded bytes (1 MiB)**. The original bytes, including whitespace, comments, document markers, and a forbidden BOM, are counted before decoding. A stable 1,048,576-byte control is size-eligible; a stable 1,048,577-byte control is oversized. The loader contract requires no-follow regular-file opening, stable path and object identity, type, size, and trustworthy change-metadata checks before and after a bounded exact-length read, a one-byte growth probe, strict UTF-8 decoding without BOM, and stability checks through fixture selection. Growth, shrinkage, premature EOF, an extra byte, removal, replacement, type or symlink substitution, or indeterminate or mismatched identity, size, or change metadata is raced or incomplete input. Every control failure maps to CLI exit `2` or D021's corresponding cause-free Maven exception with no resolved configuration, waiver list, scan result, report, or bytes. D020 permits diagnostics to expose only a fixed safe category and, when its exhaustive eligibility and omission rules allow, the sole D017-root-relative coordinate—never the observed size, raw argument, absolute root, identity metadata, parser payload, scalar value, waiver reason, expiry source, fingerprint, content, snippet, secret, credential, or sensitive cause.

`ControlDocumentParser.parseConfigurationV1(byte[])` and
`parseWaiverFileV1(byte[])` implement the complete-byte document boundary only.
They enforce the inclusive 1 MiB limit, strict UTF-8 without BOM, the closed
YAML graph, and complete domain validation before returning immutable
`ConfigurationV1` or a fingerprint-canonical immutable
`List<ExactFingerprintWaiver>`. Failures expose only
`UNSUPPORTED_OVERSIZED_CONTROL_INPUT`, `INVALID_CONTROL_ENCODING`,
`INVALID_CONTROL_YAML`, `INVALID_CONFIGURATION`, or `INVALID_WAIVER` and retain
no source or parser state. Pinned SnakeYAML Engine 3.0.1 is an internal
implementation choice; D017's public contract remains library-neutral.

## D018 control-acquisition threat boundary

Merged D018 selects the precisely bounded threat-model revision for first GA without changing either D017 document grammar, control-file limit, path/linkage rule, direct-control failure, transitive exclusion, privacy rule, or no-partial-result contract.

FixturePrivacyLint will not promise integrity against a deliberately coordinating same-user/local writer capable of transiently changing and fully restoring repository state between observations. Exactly three event families are outside first-GA support: (1) a fully restored terminal directory-entry swap to another regular object, including a hard-link alias to the configuration or waiver control, and (2) a fully restored terminal directory-entry swap to a FIFO, socket, device, directory, symbolic link, or other nonregular object. For each terminal family, the substitute exists only between observations and the original entry and all Java-observable identity, type, size, and change state are restored before the next observation. The third excluded family is a deliberately coordinated in-place mutation of the same regular-file object: transient bytes affect acquisition or classification, then the original bytes and every required Java-observable identity, size, and change value are fully restored before the next observation. Stable, persistent, or otherwise observable change is not excluded. A stable or observable in-place mutation, or one for which identity, size, change state, or required capability is indeterminate, remains incomplete input with CLI exit `2` or D021's corresponding cause-free Maven exception and no partial result.

Stable or observable missing, unreadable, symlinked, nonregular, removed, replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte, type-mismatched, identity-mismatched, identity-indeterminate, capability-indeterminate, aliased-control, or zero-selected input still fails completely, maps to CLI exit `2` or D021's corresponding cause-free Maven failure outcome, and yields no partial result. The Java-only loader uses secure no-follow relative-directory operations and stable non-null file identity for comparisons; absent or indeterminate capability is an incomplete-input failure, not permission to use an ordinary-path, weaker provider, adapter, or plugin fallback. Neither the implemented CLI nor the implemented D021 Maven adapter may supply a different acquisition or threat policy.

Native bounded acquisition is technically viable but rejected for first GA because its schedule, platform, CI, packaging, signing, vulnerability-response, and support burdens are disproportionate to FixturePrivacyLint's bounded local accidental-data-checking scope. Trusted capability is rejected on technical hard gates because no concrete trustworthy non-native provider or trust root supplies the required opened-object type and identity, bounded special-file acquisition, lifecycle, and CLI/Maven parity guarantees. Merged D018 preserves Java-only distribution and D011's native-binary exclusion.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims neither safety nor vulnerability, changes no current D014 implementation or status, and keeps any fixture-handle migration conditional on later deterministic evidence against the exact selector. Issue #59 is closed as superseded and not planned. Issue #64 replaces it under merged D018 authority. The preserved Issue #59 stash remains untouched and is neither inspected nor reused. Core implements the bounded control loader and reservation integration, and neither the package-stage executable nor the implemented D021 Maven adapter changes that selector; no retained-handle selector migration, release, or readiness behavior is implemented.

## Finding allowlist

A finding is immutable. Its public information is limited to these semantic fields:

- detector ID;
- severity;
- repository-relative path;
- line;
- column;
- safe fingerprint;
- waiver state; and
- category-only message.

This list is an upper bound, not a JSON property-name, type, indexing, or object-grammar definition. Raw or normalized matches, snippets, absolute private paths, and sensitive exception content are outside the public model.

## Semantic coordinates

- `line` and `column` are positive one-based integers identifying only the candidate start.
- CRLF is one line break; LF and lone CR are each one line break.
- `column` counts Unicode code points from the start of the logical line, with the first code point at column 1.
- Internal detector UTF-16 start/end offsets remain implementation-local transient inputs to the bounded coordinate conversion; they are not public coordinates and are not fingerprint inputs directly.
- First GA exposes no end line, end column, candidate length, match length, byte offset, UTF-16 offset, snippet, or range object.
- Malformed or impossible internal offsets are tool errors; they must never be repaired, skipped, clamped, or converted into a clean result.

These are semantic meanings, not JSON property names, numeric types, serialized fields, SARIF locations, or an implementation API.

## Severity and category messages

The sole first-GA severity value is `error`. Every first-GA detector finding has that severity. Active waiver state does not rewrite severity; it affects only failure contribution. Unsuppressed and expired-waiver findings contribute to CLI exit `1` and under D021 remain failing and cause the cause-free findings `MojoFailureException` after the complete D019 log.

First GA defines no per-detector, per-path, configuration, CLI, or Maven severity override. Another severity requires a later dedicated decision PR.

The exact ASCII category-only messages are:

| Detector ID | Message |
| --- | --- |
| `email` | `Potential email candidate` |
| `payment_card` | `Potential payment-card candidate` |
| `iban` | `Potential IBAN candidate` |
| `public_ipv4` | `Potential public-IPv4 candidate` |
| `fr_phone` | `Potential French-phone candidate` |

Messages are fixed non-claiming categories. They contain no raw or normalized match, snippet, validation or allocation claim, issuer/bank/subscriber metadata, path, coordinate, or exception content. Message text is not a fingerprint input.

## Waiver contract

A waiver is exact-fingerprint only and requires a nonblank reason plus a canonical ISO expiry. D015 locks this contract. Core implements the bounded Java domain/evaluation primitive, its direct nominated composition through the canonical semantic report model and its D016 canonical JSON bytes, D017 waiver-document parsing, D018 optional waiver acquisition into the immutable resolved-selection result, configuration-resolved evaluation of those exact waivers against resolved findings with one supplied date, direct D019 canonical text rendering of an already complete safe report, and separate configuration-resolved composition through that renderer. The CLI implements the format-aware no-I/O outcome planner, caller-channel transport, exact D023 invocation coordinator and direct renderer dispatch, strict version source, branch-specific ambient inputs, descriptor-backed channels, and class-name final-exit application; no nominated canonical-text or SARIF composition exists. The implemented D021 adapter keeps active waivers visible and non-failing and keeps unwaived and expired findings visible and failing. D022 maps active to accepted external suppression and maps unwaived and expired to unsuppressed results with an exact closed FixtureGuard waiver-state property. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain deferred or unimplemented.

The expiry is a canonical, zone-free ISO calendar date. UTC applies only to deriving the single run-level reference date from the instant captured once at run start.

Its lexical form is exactly ten ASCII characters in `YYYY-MM-DD`: a four-digit proleptic-Gregorian year, two-digit month, and two-digit day that form a valid calendar date; it contains no time, offset, locale, or zone. The waiver is active when the run-level reference date is less than or equal to the expiry date, including equality; it is expired when the reference date is later than the expiry date.

Exactly one run-level reference date is supplied explicitly to core and reused for the complete evaluation; production orchestration captures one instant once at run start and derives that date in UTC. System-default timezone interpretation, adapter-specific reinterpretation, repeated wall-clock reads, sleep-based tests, and current-time-sensitive assertions are forbidden; future tests inject the reference date deterministically.

Matching is exact and case-sensitive over the complete D013 `fgfp1:` prefix plus 64 lowercase hexadecimal characters. With no matching waiver, the finding remains unwaived, contributes to CLI exit `1`, and under D021 remains failing and causes the cause-free findings `MojoFailureException` after the complete D019 log. With exactly one active matching waiver, the finding remains visible and changes only waiver state and failure contribution; it does not contribute to failure. With exactly one expired matching waiver, the finding remains visible as expired, contributes to CLI exit `1`, and has the same D021 failing lifecycle. Active waivers remain visible in reports but do not fail the check. Expired waivers no longer suppress their finding.

Every duplicate waiver fingerprint is invalid, including duplicates with identical metadata. Duplicate handling is order-independent; first-wins and last-wins behavior is forbidden. An otherwise valid waiver whose fingerprint matches no finding is inert. It is still validated, suppresses no finding, and creates no output entry, warning severity, warning channel, synthetic finding, or detector output. Unknown fingerprints do not suppress findings.

A reason is valid only when it is non-null and contains at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. Trimming, normalization, and reason output are not authorized. Malformed or non-`fgfp1` fingerprints, null or blank reasons, malformed, impossible, or noncanonical expiry dates, duplicate fingerprints, null fields, and structurally incomplete domain values are invalid waiver input.

All supplied waiver-domain values are validated before any waiver is applied or finding is evaluated. Any invalid waiver input is invalid configuration or tool error, maps to CLI exit `2` or D021's corresponding cause-free Maven failure or execution exception, and returns no evaluated or partial result; it cannot be skipped, partially applied, warned past, combined with partial findings, downgraded to clean, or resolved by first-wins or last-wins order.

Every finding is preserved. Waiver evaluation does not rewrite severity, category message, fingerprint, semantic coordinates, or canonical finding order. The bounded Java API defines `ExactFingerprintWaiver`, `EvaluatedFinding`, `ExactFingerprintWaiverEvaluator`, and Java-only enum constants `UNWAIVED`, `ACTIVE`, and `EXPIRED`; those constants do not define serialized waiver-state tokens.

Waiver evaluation receives only the safe fingerprint and policy metadata: reason-policy metadata needed to validate nonblank presence, parsed expiry metadata, and the explicit run-level reference date. It never receives or derives from raw or normalized matches, snippets, neighboring content, candidate lengths, parsed detector values, fixture content, or absolute paths, and unknown or invalid handling never scans fixture content or becomes a second detector. Waiver files never contain raw or normalized values, snippets, secrets, or private identifiers.

Reason, expiry, waiver state, and reference time remain outside `fgfp1` inputs. Reason and expiry remain outside the per-finding output allowlist. Diagnostics must not echo reason text, private identifiers, secrets, raw values, snippets, expiry source text, absolute paths, or sensitive causes.

`ExactFingerprintWaiver.create(String, String, String)` validates the exact fingerprint, validates the reason transiently without retaining it, parses the canonical zone-free expiry to `LocalDate`, and retains only fingerprint and parsed expiry. `ExactFingerprintWaiverEvaluator.evaluate(List<SafeFinding>, List<ExactFingerprintWaiver>, LocalDate)` accepts one explicit caller-supplied reference date, validates complete inputs and duplicates before association, preserves every finding, treats valid unmatched waivers as inert, delegates canonical ordering only to `SafeFinding`, and returns an immutable evaluated list. It reads no current time, clock, zone, file, environment, or external service and emits no output.

D017 locks exact waiver-file identity `fixtureguard.waivers.v1`. The linked file is one readable, stable, non-symlink regular lowercase `.yml` control under the same repository/configuration root; absence of `waiverFile` supplies an empty waiver list and performs no lookup. The exact root keys are required `schema` and `waivers`. `waivers` is a required sequence, which may be empty, and each entry contains exactly required string members `fingerprint`, `reason`, and `expiry`. Root, member, and entry order is insignificant; duplicate fingerprints, including identical entries, and any unknown, missing, duplicate-key, null, empty-invalid, wrong-shaped, wrong-typed, or otherwise invalid value invalidate the complete file before association. The complete human-readable grammar is [waiver-file v1](waiver-file-v1.md).

The decoded fingerprint maps unchanged to D013, the decoded reason is checked transiently under D015 without trimming, normalization, retention, output, logging, or fingerprint use, and the decoded expiry maps unchanged to D015's canonical date domain. Valid unmatched fingerprints remain inert. There is no inline waiver, fixed sidecar, directory discovery, cascade, include, network reference, environment substitution, partial list, first-wins, or last-wins behavior. D016 separately locks report serialization and its waiver-state tokens; the waiver-file grammar adds no report field or output contract.

## Report contract

D016 locks this contract. Core implements `CanonicalReportV1.create(List<EvaluatedFinding>)` as a bounded semantic model over a caller-supplied, already complete, evaluated, canonically ordered list. It validates nulls and nondecreasing order, preserves exact finding references, order, waiver states, and multiplicity in one immutable defensive copy, and derives clean state on demand from Java waiver states. `schema()` returns exactly `fixtureguard.report.v1`. Core implements `CanonicalReportV1JsonRenderer.render(CanonicalReportV1)` as a bounded stateless renderer over the existing safe semantic report model and returns the exact deterministic D016 canonical UTF-8 bytes. The renderer maps Java waiver states to the exact lowercase tokens, preserves model order and multiplicity, and returns a fresh byte array ending in exactly one LF. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless D019 projection of that same safe model. Configuration-resolved semantic-report creation, its separate direct canonical-JSON-byte and canonical-text-byte compositions, CLI no-I/O completion/exit/payload planning, caller-channel transport, exact invocation coordination, class-name process behavior, and D021 Maven line-payload integration are implemented. D022 selects the SARIF mapping. Nominated canonical-text or SARIF composition, destination/file behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain unimplemented. The canonical deterministic JSON report identifier is `fixtureguard.report.v1`. The normative JSON grammar is [the canonical report v1 reference](report-schema-v1.md), and the normative SARIF mapping is [the SARIF report v1 reference](sarif-report-v1.md).

Core implements `ExplicitNominatedFixtureReportOrchestrator.createReport(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated waiver-evaluation and canonical-report primitives. It invokes `ExplicitNominatedFixtureWaiverOrchestrator.evaluate` exactly once, passes the returned canonical `List<EvaluatedFinding>` unchanged to `CanonicalReportV1.create` exactly once, and returns the resulting semantic report unchanged. Delegated failures and validation precedence propagate unchanged; no report is created when either call fails, including invalid waiver input after zero findings. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, mapping, mutation, transformation, renderer invocation, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or output.

Core implements `ExplicitNominatedFixtureJsonReportOrchestrator.render(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated semantic-report and canonical JSON-renderer primitives. It invokes `ExplicitNominatedFixtureReportOrchestrator.createReport` exactly once, passes the returned `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, suppression state, renderer validation, and failure precedence propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, cloning, mapping, mutation, report reconstruction, finding transformation, waiver-state reinterpretation, fingerprint recomputation, byte inspection, rewriting, re-encoding, BOM/newline handling, alternate serialization, destination handling or writes, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or side-effect output.

The D018 resolver does not itself invoke the report pipeline. The separate configuration-resolved semantic-report facade consumes its exact final result and returns the semantic report without invoking a renderer. The still-separate JSON and text facades each consume only that exact report.

The configuration-resolved facade invokes `ResolvedFixtureSelector.resolveAndLoad` exactly once, `ExplicitFixtureBatchOrchestrator.createFindings` exactly once over the exact resolved fixtures and detector IDs, `ExactFingerprintWaiverEvaluator.evaluate` exactly once over the unchanged findings and exact resolved waivers with the caller-supplied date, and `CanonicalReportV1.create` exactly once over the unchanged evaluated findings, then directly returns the report. It performs no resolver bypass, nomination reconstruction, alternate selection, control reacquisition, or identity/state-losing phase.

Resolver-owned configuration and waiver-document validation precedes detector execution. Malformed and duplicate waiver documents therefore fail before detectors. Detector execution precedes null `referenceDate` validation even when it yields zero findings; waiver evaluation precedes report creation. Every failure yields no report or partial result. No production/report-failure injection seam is added.

Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

The bounded Java API is exactly:

```java
public final class CanonicalReportV1 {
    public static CanonicalReportV1 create(List<EvaluatedFinding> findings);
    public String schema();
    public List<EvaluatedFinding> findings();
    public boolean isClean();
}
```

The constructor is private. The model retains only the immutable findings list, accepts equal adjacent findings, performs no sorting or repair, and stores no outcome or count. `isClean()` is a Java convenience derived from `EvaluatedFinding.WaiverState`; it does not add a top-level JSON member. This API defines no serializer, parser, lowercase token mapping, CLI, Maven, configuration, completion, or adapter contract.

The bounded renderer API is exactly:

```java
public final class CanonicalReportV1JsonRenderer {
    public static byte[] render(CanonicalReportV1 report);
}
```

The renderer constructor is private. It has no fields or nested types, is stateless, and uses only the Java standard library.

A canonical report exists only after selection, loading, detection, complete waiver validation, and evaluation finish successfully. Missing or unreadable input, invalid UTF-8, oversized or raced input, invalid waiver or configuration input, and tool or rendering failure yield no successful `fixtureguard.report.v1` report and no partial report. Error envelopes and diagnostics remain outside this grammar.

The top-level object contains exactly these required, non-null members in order:

1. `schema`: string exactly `fixtureguard.report.v1`;
2. `findings`: array of canonical evaluated-finding objects, using `[]` when a complete report is empty.

Unknown top-level fields are forbidden. No outcome or counter is serialized. Exit code, tool version, timestamp, run/reference date, repository root, configuration path, nominated paths, selected-file count, environment, host, invocation, and other metadata do not exist. Clean/failing semantics are derived: empty and active-only complete reports are clean; any `unwaived` or `expired` finding makes the complete report failing.

Every finding contains exactly these required, non-null members in order:

1. `detectorId`: one locked detector ID;
2. `severity`: exact token `error`;
3. `path`: the unchanged D013 normalized repository-relative `/` path;
4. `line`: positive JSON integer;
5. `column`: positive JSON integer;
6. `fingerprint`: the corresponding D013 value, lexically `fgfp1:` plus 64 lowercase hexadecimal characters;
7. `waiverState`: exact lowercase token `unwaived`, `active`, or `expired`;
8. `message`: the exact D013 message paired with the detector.

The serialized waiver-state tokens are selected independently of Java enum spelling. Unknown finding fields and null values are forbidden. D013 canonical semantic finding order remains exactly:

1. normalized repository-relative `/` path using Java `String.compareTo`;
2. line ascending;
3. column ascending;
4. detector ID using Java `String.compareTo`; and
5. fingerprint string using Java `String.compareTo`.

Waiver state, severity, and message do not affect ordering. Future renderers preserve canonical model order and do not independently re-sort. Repeated equal findings remain repeated and are not deduplicated.

Canonical JSON is UTF-8 without BOM, compact, and contains no insignificant whitespace. It preserves the exact top-level, finding-member, and array orders above and ends in exactly one LF. Quote and reverse solidus, named controls, other U+0000–U+001F controls, solidus, non-ASCII scalar values, unpaired surrogates, and positive integers follow D016's exact escaping and lexical rules. Duplicate keys and nulls are forbidden. Bytes depend only on the complete safe model, never locale, timezone, environment, filesystem reads, platform line separators, source iteration order, clocks, or external services.

The implemented canonical JSON and D019 text renderers, the configuration-resolved JSON and text facades, and the implemented direct D022 SARIF renderer are projections of the same core-owned canonical report model, which contains only safe data. Core implements one shared stateless D019 quoted-string encoder used by the canonical text renderer and bounded CLI diagnostic renderer without changing canonical text or JSON bytes. No renderer or facade may independently re-sort, deduplicate, or introduce raw/private data. No nominated canonical-text or SARIF composition is implemented; the separate CLI caller-channel transport performs no composition or rendering. D020 resolves only diagnostics and version text; D022 resolves SARIF mapping; D023 binds its three exact tokens to those unchanged projections, and the CLI implements that selection through direct renderer dispatch. Output destinations, SARIF orchestration facades, Maven formats, and other future adapter arguments remain deferred.

### Canonical text v1 and default console projection

The merged canonical text grammar is [canonical text v1](text-report-v1.md). It selects a fixed first line of `fixtureguard.text.v1 outcome=clean` or `fixtureguard.text.v1 outcome=failing`, followed by one fixed-label line per finding. It preserves the exact D013 order and multiplicity, keeps `unwaived`, `active`, and `expired` findings visible, and derives the outcome from the existing `CanonicalReportV1` without adding counts or another summary.

The reference fixes UTF-8 encoding, quotation, the retained existing escape rules, the additional exact escapes in D019's closed twelve-scalar bidirectional formatting control inventory, direct handling of every otherwise-unescaped scalar, invalid-surrogate rejection, LF line endings, and the final newline. The added text-only escapes change neither D013 path identity/order/fingerprints nor D016 canonical JSON grammar or bytes. Canonical text bytes depend only on the complete safe model and never on locale, zone, environment, terminal or TTY state, width, color, platform separators, filesystem reads, clocks, or services.

Core implements the bounded stateless projection of one already complete safe report to those exact bytes and the separate configuration-resolved composition of that report through the same renderer. A complete exit-`0` or exit-`1` CLI check writes those bytes unchanged to stdout under either direct class-name or package-stage `java -jar` launch. D020's stdout transport-failure exception narrowly revises D019's no-partial transport clause while leaving D019 canonical grammar and bytes unchanged; the revision is effective. D020 also selects failure-diagnostic serialization and stderr grammar. The caller-channel transport implements only the bounded write/flush rule; the outer launch path supplies descriptor-backed channels and final exit application. The implemented D021 adapter separately reuses these canonical lines as Maven `Log.info` message payloads, not as Maven process-byte parity. No nominated canonical-text composition facade, output destination or file write, or installed-command delivery is implemented.

Both semantic acceptance and canonical bytes are compatibility obligations under `fixtureguard.report.v1`. Adding, removing, renaming, or reordering a field; changing requiredness, type, null or unknown-field policy, a token or its allowed inventory, member or array order, encoding, BOM, whitespace, escaping, Unicode handling, integer form, or final newline is incompatible and requires a new visible report identity plus a dedicated decision PR. Clarifications that change neither accepted documents nor canonical bytes may retain v1.

## Fingerprint v1 contract

A first-GA fingerprint is exactly `fgfp1:` followed by 64 lowercase hexadecimal SHA-256 characters. The `fgfp1:` prefix is part of the public fingerprint. Uppercase hexadecimal, a missing prefix, alternate encoding, truncation, salting, or environment-dependent output is invalid.

The SHA-256 digest input is the D013 canonical byte sequence: version byte `0x01`; a four-byte unsigned big-endian UTF-8 byte length and UTF-8 bytes for detector ID; the normalized repository-relative `/` path encoded identically; then line and column as four-byte unsigned big-endian integers.

The only semantic identity inputs are detector ID, normalized repository-relative path, line, and column. Detector ID is one of `email`, `payment_card`, `iban`, `public_ipv4`, or `fr_phone`; path is the already normalized path produced by core selection; and line/column are greater than zero under the semantic coordinate contract.

The fingerprint is deterministic, versioned, value-independent, and based only on that safe structural context. It never hashes or otherwise derives from raw or normalized candidate text, snippets, neighboring content, internal UTF-16 offsets directly, candidate or normalized length, parsed detector values or metadata, severity, message, waiver state, report position, exception text, timestamps, absolute paths, clocks, locale, platform separators, filesystem identity, randomness, salt, or environment state.

`fgfp1` intentionally identifies the same detector at the same normalized path and public start coordinate independently of matched value. Replacing the candidate at that exact identity preserves the fingerprint. This is a privacy property, not content identity; waiver reason and expiry remain stale-suppression controls.

The bounded implementation uses standard Java 21 SHA-256 and adds no dependency. An incompatible future change requires a new visible version prefix and a dedicated decision PR. Silent reinterpretation of `fgfp1` is forbidden.

## Bounded explicit composition status

Core implements `ExplicitNominatedFixtureOrchestrator.createFindings(Path, List<Path>, Set<String>)` as a field-free facade for caller-supplied detector IDs. It completes one `FixtureSelector.selectAndLoad` call before making one `ExplicitFixtureBatchOrchestrator.createFindings` call and returns the existing immutable canonical safe pre-waiver findings unchanged. Selection failures therefore precede detector-set validation, repeated and overlapping nominations remain selector-deduplicated, and the facade retains no input-bearing state. Separately, the D018 resolver computes the canonical configuration detector set and waiver list but does not pass them to this older caller-supplied facade; `ConfigurationResolvedReportOrchestrator` consumes the resolver result directly.

This callable primitive changes no finding, fingerprint, waiver, report, renderer, configuration, completion, exit, or adapter semantic contract. Callers supply detector IDs explicitly; the facade chooses no defaults or activation policy and produces no serialized report.

Core also implements `ExplicitNominatedFixtureWaiverOrchestrator.evaluate(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free facade that directly composes the nominated pre-waiver finding primitive with the exact-fingerprint evaluator. The nominated call completes first; only its unchanged `List<SafeFinding>` is passed to the evaluator, whose immutable canonical `List<EvaluatedFinding>` is returned unchanged.

Selection, loading, and detector failures therefore precede waiver-list, waiver-member, duplicate, and reference-date validation. Successful zero-finding creation still invokes the evaluator. The facade adds no prevalidation, catch, retry, exception translation, filtering, deduplication, sorting, copying, mapping, finding transformation, clock, UTC derivation, configuration, parsing, defaults, policy, report, renderer, completion, exit mapping, or adapter semantics. No delegated failure becomes an empty, partial, or clean result.

The direct facade changes no D013, D014, or D015 semantic contract. It is a caller-supplied Java composition surface only; it does not define a configuration key, waiver-file or report grammar, serialized state token, command, exit implementation, or adapter API.

## Supported input-size contract

The first-GA maximum is **8,388,608 bytes (8 MiB)**. The limit applies independently to each selected supported regular file and is measured over that file's original encoded bytes. An encoded size less than or equal to 8,388,608 bytes is size-eligible; an encoded size greater than 8,388,608 bytes is unsupported oversized input.

This D014 threshold applies only to selected supported fixture files. Inside D018's supported threat model, the configuration and linked waiver are control inputs, are excluded before selected-fixture-set finalization, and never reach this D014 loading boundary; they instead use D017's separate independent inclusive 1,048,576-byte encoded limits.

The threshold is fixed and non-configurable in first GA, with no CLI, Maven, YAML, environment-variable, system-property, per-path, or per-detector override. Core selection rejects before complete decoding and detector evaluation whenever trustworthy size can safely be established; growth, shrinkage, replacement, or inability to establish or preserve trustworthy file identity and encoded size through loading is incomplete input or tool error.

Unsupported oversized input fails the whole scan and maps to CLI exit `2` or D021's cause-free `MojoFailureException`; it cannot be skipped, warned past, truncated, streamed around, partially decoded or evaluated, returned as partial success, or downgraded to a clean result. First-GA diagnostics may expose only D020's mapped fixed public token and include a path only when its exact D017-root-relative rule permits it; otherwise the path is omitted. They must not expose the observed file size, content, snippets, absolute paths, credentials, sensitive causes, or raw arguments.

D014 locks this contract. Core selection enforces D014's per-file encoded-byte boundary in both secure and fallback loading routes. It matches the opened channel to the trusted eligible size before decoding, makes exactly that many bytes available to the strict UTF-8 decoder, checks for an additional raw byte without decoding it, and verifies regular-file identity and encoded size after decoding. A trustworthy stable oversized file fails as `UNSUPPORTED_OVERSIZED_INPUT`; growth, shrinkage, replacement, or indeterminate/mismatched identity or size fails as `INCOMPLETE_IO`. Configuration-resolved semantic report composition delegates to that selection/loading boundary unchanged; the class-name process adapter maps its safe failure through D020 and applies the resulting exit.

## Deferred contract decisions

Later dedicated contract-decision PRs must establish:

- output-destination grammar;
- SARIF orchestration-facade contracts;
- any other future argument grammar; and
- any Maven format behavior.

D020 establishes failure-diagnostic/exit-`2` stderr grammar and `fixtureprivacylint version` text as adopted authority. The CLI implements artifact-version validation/rendering and strict filtered resource sourcing, the closed diagnostic domain and renderer, lexical D017-root-relative safe-path validation, all 23+5 mappings and path dispositions, fixed category-only construction, the no-I/O semantic completion/exit/payload planner, caller-channel transport, exact invocation coordination, descriptor-backed process channels, and class-name final-exit application.

D013 resolves semantic coordinates, the sole first-GA severity, category messages, canonical ordering, and `fgfp1`; core selection enforces D014's supported fixture-input threshold; D015's domain/evaluation semantics are implemented in a bounded caller-supplied Java primitive; D016 resolves the canonical report model, serialized waiver-state tokens, deterministic JSON bytes, and compatibility posture, and its bounded caller-supplied Java semantic model, canonical JSON renderer, and direct compositions are implemented. D017 locks the first configuration and waiver-file identities and representation, merged D018 locks the capability/threat boundary, merged D019 resolves canonical text/default-console formatting, D020 resolves CLI version and diagnostic behavior, D021 resolves Maven `check` goal parameter, path, lifecycle, and line-payload behavior, D022 resolves SARIF mapping, and D023 resolves CLI report-format selection. Core implements parsing, control location/loading/revalidation, real root/path resolution, control identity/exclusion, detector-set and waiver resolution, parser integration, immutable resolved fixture selection, direct composition of that exact result through detector execution, explicit-date waiver evaluation, and semantic-report creation, separate direct projections of that exact report to canonical JSON and D019 canonical text bytes, and the shared D019 quoted-string encoder. The CLI implements D020 version/diagnostic construction and strict version sourcing, safe-path validation, exhaustive mapping, category-only factories, single-instant UTC derivation, immutable format-aware no-I/O outcome planning, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, descriptor-backed process channels, and class-name final-exit application. The Maven adapter implements D021 through core-only delegation, generated plugin metadata, focused tests, and the real Maven 3.9.16 Invoker matrix. No nominated canonical-text or SARIF composition facade exists. External destination handling and file writes, SARIF orchestration facades, other future arguments, Maven formats, installed-command delivery, installed-command launch, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain unimplemented. These bounded slices remain no evidence for those unimplemented layers.

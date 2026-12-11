# Privacy and fingerprint contract

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects only the report-format projection among unchanged D019, D016, and D022 projections of the same complete privacy-safe report. `--format` cannot introduce raw or normalized values, snippets, absolute paths, sensitive causes, new fingerprint inputs, waiver details, or wrong-green behavior. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations, Maven formats, and other future arguments remain unimplemented.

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
diagnostic payload in stderr. The result retains only exit code and defensive payload bytes; it
retains no report, finding, path, exception, cause, clock, or collaborator.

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
D022 selects the exact privacy-bounded [SARIF report v1 mapping](sarif-report-v1.md)
from `CanonicalReportV1`; it does not add a renderer, data source, adapter, or
hosted surface.

The D021 Maven adapter is implemented by the sole public final
`FixtureGuardCheckMojo` for goal `check`; it depends inward on core and not on
CLI. Maven Plugin Tools generates `plugin.xml` and `plugin-help.xml` metadata,
focused metadata, behavior, and privacy tests cover the adapter boundary, and
the complete real Maven 3.9.16 supported/unsupported Invoker matrix is
integrated into normal reactor `verify`.

Privacy is an architectural invariant for FixturePrivacyLint / P038, not a renderer option. D013 defines the resolved `fgfp1` contract below, and core implements it in one bounded pre-waiver finding primitive. D016 locks the canonical report privacy and serialized JSON boundary; the bounded semantic model, canonical JSON renderer, and direct caller-supplied compositions now exist. D017 defines privacy-minimized control documents, and core implements parsing plus merged-D018 explicit-path stable control acquisition, real root/path resolution, detector-set and waiver resolution, control identity/exclusion, parser integration, and immutable complete resolved selection. Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. Merged D019 selects canonical text v1 and the default complete-result console projection under the same privacy allowlist. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report.

Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

No nominated canonical-text composition facade is implemented. Single-instant UTC derivation, format-aware no-I/O outcome planning, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, strict artifact-version sourcing, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application described above are implemented. D021 selects Maven `check` goal privacy, wrong-green, D019 message-payload, and cause-free D020-derived exception boundaries, and the implemented Maven adapter preserves those boundaries through core-only delegation. D022 selected SARIF mapping without implementing it; subsequent bounded core work implements the direct renderer. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain deferred or unimplemented.

D020 is adopted merged authority through PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`. It selects the `fixtureguard.version.v1` success line. D020 requires successful version or complete-check bytes to be pre-rendered before exactly one combined stdout write/flush attempt. A write or flush failure becomes exit `2` with `tool-failure`; observed stdout may be any prefix, including zero or the full bytes, and full bytes followed by exit `2` are not success. There is no retry, rollback, rewrite, second write, or channel switch; the CLI then attempts exactly one `tool-failure` stderr diagnostic under the diagnostic-transport rule. Every other exit-`2` outcome keeps stdout empty and attempts exactly one complete `fixtureguard.diagnostic.v1` stderr line. This narrowly revises D019's transport-failure/no-partial clause; D019 canonical grammar and bytes remain unchanged, and the revision is effective. The public categories are closed to `malformed-usage`, `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, `no-supported-input`, and `tool-failure`. An optional path is only a safely established D017-root-relative coordinate; unresolved, unsafe, raw-argument-derived, pre-root, root-wide, and malformed-Unicode paths are omitted. Diagnostic/exit-`2` stderr grammar and version text are selected authority.

Merged D018 selects the precisely bounded threat-model revision for first GA. It
preserves Java-only distribution and D011's native-binary exclusion. The bounded
core implementation supplies no migration, release, or readiness evidence.

## Data lifecycle

Raw or normalized matched values may exist only transiently inside detector evaluation. They must never enter:

- findings;
- logs;
- exceptions or errors;
- JSON, text, console, or SARIF reports;
- snapshots;
- fingerprints;
- waiver files;
- pull-request text;
- handoff text;
- test names; or
- assertion messages.

Snippets, candidate or normalized lengths, parsed detector values, neighboring content, credentials, absolute private paths, and sensitive exception content are prohibited from those surfaces as well. Development material must be synthetic, public, sanitized, or placeholder content.

## Safe finding boundary

Per-finding output is limited to:

- detector ID;
- severity;
- repository-relative path;
- line;
- column;
- safe fingerprint;
- waiver state; and
- category-only message.

This is an allowlist. A renderer, adapter, test helper, diagnostic, or future integration may not add matched content or a derivation that reveals it.

## Configuration and waiver control-input boundary

D017 locks exact identities `fixtureguard.config.v1` and `fixtureguard.waivers.v1`; the self-contained grammars are [configuration v1](configuration-v1.md) and [waiver-file v1](waiver-file-v1.md). Both explicit control files must be readable, stable, non-symlink regular files with exact lowercase `.yml` terminal names. Each has its own inclusive **1,048,576 encoded-byte (1 MiB)** maximum, enforced against the stable original byte snapshot before strict UTF-8 decoding. The UTF-8 BOM is rejected, and there is no fallback charset, replacement, truncation, partial decode, partial parse, or size override. This boundary is independent of D014's **8,388,608-byte (8 MiB)** limit for each selected fixture.

Within the supported first-GA threat model, the core loader establishes and
revalidate trustworthy no-follow path observations, regular-file identity,
type, encoded size, and change metadata around a bounded exact-length read and
through fixture selection. It supports only a provider supplying secure
relative no-follow traversal and opening, trustworthy non-null identity, and
stable type, size, and change observations. An absent, inconsistent, or
indeterminate capability fails as incomplete input with no weaker fallback.
Observable growth, shrinkage, premature EOF, an extra raw byte, removal,
replacement even with equal bytes or size, type change, symlink substitution,
or indeterminate or mismatched identity, size, or change metadata is raced or
incomplete input. An observed race takes precedence over apparent encoding,
YAML, domain, later oversized, or control-exclusion classification. A stable
oversized input, malformed UTF-8, BOM, malformed YAML, invalid domain value,
missing or unreadable control, and every stable, observable, or
capability-indeterminate failure map to CLI exit `2` or D021's corresponding cause-free Maven exception with no resolved
configuration, waiver list, scan result, report, or bytes.

FixturePrivacyLint will not promise integrity against a deliberately coordinating
same-user/local writer capable of transiently changing and fully restoring
repository state between observations. Exactly three event families are
outside first-GA support: (1) a fully restored terminal directory-entry swap to
another regular object, including a hard-link alias to the configuration or
waiver control, and (2) a fully restored
terminal directory-entry swap to a FIFO, socket, device, directory, symlink, or
other nonregular object. For each terminal family, the substitute exists only
between observations and the original entry and all Java-observable identity,
type, size, and change state are restored before the next observation. The
third excluded family is a deliberately coordinated in-place mutation of the
same regular-file object: transient bytes affect acquisition or classification,
then the original bytes and every required Java-observable identity, size, and
change value are fully restored before the next observation. This exclusion
covers control acquisition and candidate/control alias classification. It does
not authorize a control as a fixture, a weaker fallback, or a successful result
from any condition the implementation observes.
A stable or observable in-place mutation, or one for which identity, size,
change state, or required capability is indeterminate, remains incomplete input
with CLI exit `2` or D021's corresponding cause-free Maven exception and no
partial result.

Configuration and linked waiver files remain control inputs and ineligible
fixtures. Within the supported threat model, direct nomination of either
normalized control path or stable object, including a hard-link alias, is
invalid configuration and maps to CLI exit `2` or D021's corresponding cause-free Maven exception. A direct nomination wins
even if another directory nomination also contains that control. Directory
traversal, including `paths: ["."]`, excludes either control path or stable
object identity before finalizing the fixture set. The exclusion is
deterministic contract behavior, not a skipped input or incomplete scan; an
indeterminate identity, capability failure, or observed classification race is
incomplete input instead. Neither control may reach D014 fixture loading,
fixture decoding, detector evaluation, finding construction, fingerprint
computation, waiver association as a finding, or any report or renderer. If
exclusions leave no supported fixture, the existing
zero-selected-supported-files failure remains in force.

Stable or observable missing, unreadable, symlinked, nonregular, removed,
replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte,
type-mismatched, identity-mismatched, identity-indeterminate,
capability-indeterminate, aliased-control, or zero-selected input still fails
completely, maps to CLI exit `2` or D021's corresponding cause-free Maven exception, and yields no partial result.

The byte-array parser exposes only fixed category values
`UNSUPPORTED_OVERSIZED_CONTROL_INPUT`, `INVALID_CONTROL_ENCODING`,
`INVALID_CONTROL_YAML`, `INVALID_CONFIGURATION`, and `INVALID_WAIVER`. Its
exceptions contain no path or input-bearing cause. These are internal enum
values, not D020 public tokens. A direct parser failure always omits a
diagnostic path. Under D020, a filesystem failure includes a path only
when its exhaustive mapping requires a safely established D017-root-relative
coordinate; every unresolved, unsafe, raw-argument-derived, pre-root,
root-wide, or malformed-Unicode path is omitted. Neither form may expose the raw configuration argument,
absolute root, observed size, identity or timestamp metadata, YAML fragment,
scalar value, parser payload or cause, waiver reason, expiry source text,
unnecessary fingerprint, secret, credential, raw or normalized match, snippet,
or other sensitive cause. Fixed safe diagnostics must not turn validation into
a second detector or suppress an incomplete-input error.

The bounded threat-model exclusion is not diagnostic data. Diagnostics do not
reveal which observation differed, any substitute identity or type, timing, or
other filesystem evidence. Under D020, an observable failure uses its
mapped public token and includes the D017-root-relative coordinate only when the
normative eligibility rule requires it; otherwise `path` is omitted.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims
neither safety nor vulnerability, changes no current D014 implementation or
status, and keeps any fixture-handle migration conditional on later
deterministic evidence against the exact selector. Issue #59 is closed as
superseded and not planned. Issue #64 replaces it under merged D018 authority.
The preserved Issue #59 stash remains untouched and is neither inspected nor
reused.

## Maven adapter privacy and wrong-green boundary

D021 selects the Maven adapter contract in [the Maven plugin
reference](maven-plugin.md) without enlarging any safe-data allowlist. The Mojo
depends only on core and adds no scanner, detector, finding, fingerprint,
waiver, report, ordering, or rendering semantics. Supported lifecycle use has
exactly one executing project: the included top-level reactor-entry aggregator
whose own `build/plugins` contains the one `verify`/`check` execution with
execution-level `<inherited>false</inherited>`. The aggregator may, but need not,
be the children's parent; the non-inheritance element affects only POM
inheritance, not aggregation. Supported direct use has exactly one entry POM
selected through the working directory or `-f` and exactly one direct `check`
goal. Project-list, repeated, mixed direct-plus-bound, non-root or multiple
lifecycle-binding, child-redeclaration, plugin-level or descriptor-only
inheritance, and runtime/session-suppression shapes are unsupported.

A child-only or other root-excluded lifecycle invocation executes FixturePrivacyLint
zero times and produces no FixturePrivacyLint result. Maven success for such an
invocation is never a clean FixturePrivacyLint result, and the adapter may not conceal
the absence through runtime suppression or compensation. When the goal does
execute, it may receive only one explicit `config` parameter and one
executing-project based-directory mapping input. An absolute configuration path
passes unchanged; a relative path resolves exactly once against that based
directory. Raw parameter text, the based directory, an absolute path, a
pre-root or unresolved coordinate, filesystem evidence, and an exception-derived
path are never output data.

A complete result is rendered once through D019 and fully validated before any
logging. Each Maven `Log.info` payload equals exactly one safe canonical D019
line with the logical LF removed, in unchanged order and multiplicity. The
adapter adds no banner, count, summary, progress, duplicate report, snippet,
raw value, JSON, SARIF, or plugin-owned error log. Maven framing, timestamps,
colors, routing, quiet filtering, and process bytes are outside FixturePrivacyLint's
contract and must not be misrepresented as canonical report bytes.

Clean and active-only complete reports log fully and return. A complete report
with an unwaived or expired finding logs fully and then throws cause-free
`MojoFailureException("FixtureGuard findings detected.")`. Every incomplete or
error outcome logs no clean or partial report text and throws a cause-free Maven
exception whose message is only the exact safe D020 diagnostic line without its
final LF. The seven input/configuration categories use
`MojoFailureException`; `tool-failure` uses `MojoExecutionException`.
`malformed-usage` is not a Maven outcome. No exception cause, stack trace,
separate error log, or caught fatal JVM `Error` may create a private-data or
wrong-green escape.

The Maven module implements this boundary through the sole public final
`FixtureGuardCheckMojo`, which delegates inward to core and never to CLI.
Generated `plugin.xml` and `plugin-help.xml` metadata, focused behavior and
privacy tests, and the complete real Maven 3.9.16 supported/unsupported Invoker
matrix integrated into normal reactor `verify` provide implementation evidence;
they provide no publication, external-validation, or readiness evidence.

## Fingerprint invariants

Every fingerprint must be:

- deterministic for its defined safe inputs;
- explicitly versioned;
- value-independent;
- based only on safe structural context; and
- narrowly documented so its inputs and privacy reasoning can be reviewed.

A fingerprint must never hash, encode, truncate, transform, or otherwise derive from a raw or normalized match or a snippet. Hashing private content does not make it safe.

## Bounded implementation status

Core implements safe pre-waiver finding construction through `SafeFindingFactory` and the package-private stateless `FingerprintV1` utility. The factory uses already decoded fixture content only transiently to derive D013 candidate-start coordinates and retains no fixture, content, candidate, offset, or length. `SafeFinding` contains exactly detector ID, severity, repository-relative path, line, column, fingerprint, and category-only message; waiver state is deliberately absent from this pre-waiver model.

Core also implements `ExplicitDetectorOrchestrator` as a stateless bridge from one already loaded fixture and one nonempty explicit detector-ID set to safe pre-waiver findings. It validates the complete set before dispatch, invokes only the selected existing evaluators, and passes only each candidate start to `SafeFindingFactory`. Candidate ends, lengths, text, parsed values, and complete-content copies do not cross the boundary. The method-local result is not deduplicated, is naturally sorted, and is returned as an immutable copy; the utility retains no fixture, content, candidate, offset, set, path, or result state.

Core additionally implements `ExplicitFixtureBatchOrchestrator` as a field-free aggregation layer over a caller-supplied nonempty list of already loaded fixtures. It validates the complete fixture list before delegation, invokes the existing single-fixture bridge once per supplied entry, preserves all delegated findings and repeated entries without deduplication, then naturally sorts and immutably copies the aggregate. It does not inspect fixture content or paths and retains no fixture list, fixture, detector set, delegated result, aggregate result, or other input-bearing state.

Core implements `ExplicitNominatedFixtureOrchestrator.createFindings(Path, List<Path>, Set<String>)` as a field-free facade for caller-supplied detector IDs. It completes one `FixtureSelector.selectAndLoad` call before making one `ExplicitFixtureBatchOrchestrator.createFindings` call and returns the existing immutable canonical safe pre-waiver findings unchanged. Selection failures therefore precede detector-set validation, repeated and overlapping nominations remain selector-deduplicated, and the facade retains no input-bearing state. Separately, the D018 resolver computes the canonical configuration detector set and waiver list but does not pass them to this older caller-supplied facade; `ConfigurationResolvedReportOrchestrator` consumes the resolver result directly.

The facade itself does not inspect fixture content or paths, change findings or fingerprints, or retain repository roots, nominations, loaded fixtures, detector sets, findings, exceptions, or intermediate state.

Core also implements the separate field-free `ExactFingerprintWaiverEvaluator` over caller-supplied safe findings, validated waiver domain values, and one explicit `LocalDate`. `ExactFingerprintWaiver` validates the reason transiently and discards it, retaining exactly the safe fingerprint and parsed zone-free expiry. `EvaluatedFinding` retains exactly the existing `SafeFinding` and one Java waiver state, so its eight semantic accessors remain within the finding allowlist. The evaluator validates every list, member, reference date, and duplicate before association; uses only safe fingerprints, parsed expiries, and the explicit date; returns immutable canonical results; reads no clock, zone, fixture content, file, environment, or external service; and emits no output.

Core additionally implements `ExplicitNominatedFixtureWaiverOrchestrator.evaluate(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free direct facade between those existing boundaries. It passes the nominated facade's unchanged safe-finding list to the evaluator and returns the evaluator's unchanged eight-field result. It has no fields or nested types, retains no root, nomination, detector set, fixture, content, candidate, finding, waiver, reference date, exception, or result, and emits no output. It reads no data beyond its arguments and introduces no input-bearing diagnostic, clock, UTC derivation, configuration, parser, report, renderer, completion, exit, or adapter surface.

Because the nominated call occurs first, selection, loading, and detector failures precede evaluator validation without being caught, translated, or augmented. Successful zero-finding creation still reaches the evaluator. Waiver validation failure returns no result. The facade performs no prevalidation, retry, filtering, deduplication, sorting, copying, mapping, or transformation that could weaken privacy or wrong-green behavior.

The configuration-resolved semantic-report facade passes only the resolver's exact loaded fixtures and detector IDs to the detector batch; the resulting safe findings, exact resolved waiver values, and caller-supplied date to the evaluator; and the unchanged evaluated findings to the semantic-report model. It retains no state, recomputes no fingerprint, transforms no finding, inspects no raw candidate, invokes no renderer, emits no output, and introduces no input-bearing exception surface. The separate JSON and text facades each receive only that exact safe report, pass it unchanged to the respective renderer, directly return the fresh canonical bytes, and retain no report, byte array, exception, or input-bearing state. Resolver-stage control and waiver-document validation precedes detectors, while null-date validation follows detector execution even for zero findings. Every delegated failure yields no report or partial result and no bytes.

Focused tests enforce the existing fingerprint/finding/waiver/report privacy boundaries and D017 parser retention rules. D018 tests additionally cover capability-gated acquisition, fixed safe failures, transient control bytes and identity/change observations, immutable resolved results, control reservation/exclusion, no weaker fallback, and absence of input-bearing state or output. Configuration-resolved semantic-report tests cover the direct safe flow and no-result failure boundary; configuration-resolved JSON tests additionally inspect successful bytes, exceptions, causes, suppressed exceptions, stdout, and stderr for controlled canaries without exposing them in test names or assertion messages. D019 text-renderer and shared-encoder tests cover exact safe bytes, every string position reachable through production models, the closed twelve-scalar escape inventory, representative unlisted scalars, invalid-surrogate atomic failure, fixed diagnostics, absence of causes and suppressed exceptions, fresh results, stdout, stderr, ambient independence, and retained-state absence. Configuration-resolved text tests compare exact D019 bytes with explicit semantic-report-plus-renderer composition, preserve D016 JSON and `fgfp1`, exercise fresh-array independence and ambient-state invariance, and inspect successful bytes, delegated failure messages, causes, suppressed exceptions, stdout, and stderr for controlled canaries without exposing them in test names or assertion messages. Bounded CLI construction/planner tests cover version validation/rendering, both diagnostic forms, all nine categories, every 23+5 mapping and path disposition, lexical safe-path omission, shared D019 escaping, fixed category-only factories, rejected-input non-retention, single clock observation, UTC derivation, one complete report per valid D023 check, exact selected-renderer call counts with zero unselected-renderer calls, safe failure mapping, immutable defensive payload bytes, no retained state, and planner no-I/O behavior. `RuntimeOutputTransport` tests additionally cover version/check success, planned exit `2`, zero-through-full stdout and stderr failure prefixes, flush failure after full bytes, exact write/flush counts and order, no retry/fallback/close/inspection/mutation/retention, checked and unchecked failures, and ambient/`System` independence. Coordinator tests cover every exact D023 shape and malformed near miss, malformed/tool-failure routing, branch isolation, relative-once and absolute-unchanged path handling, exact format/planner/transport dispatch, fatal-error propagation, and input/collaborator/failure non-retention. CLI adapter tests add strict filtered-resource framing and privacy, one-write/one-flush channel delegation, launch-class shape and fatal-error propagation, replaced-`PrintStream` isolation, exact text/JSON/SARIF subprocess bytes and exits, and incomplete-input wrong-green prevention. Maven adapter tests cover metadata, behavior, diagnostics, logging, wrong-green results, privacy and retained-state boundaries; the complete real Maven 3.9.16 supported and unsupported Invoker matrix covers supported and unsupported direct and lifecycle shapes. D022 recorded required future SARIF-renderer evidence; subsequent focused behavior, privacy, and offline-schema tests supply that direct-renderer evidence. No nominated canonical-text or SARIF composition exists. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain deferred or unimplemented.

## `fgfp1` format

A first-GA fingerprint is exactly `fgfp1:` followed by 64 lowercase hexadecimal SHA-256 characters. The prefix is part of the public fingerprint. Uppercase hexadecimal, a missing prefix, alternate encoding, truncation, salting, and environment-dependent output are invalid.

The bounded stateless implementation uses standard Java 21 SHA-256 and adds no dependency.

## Canonical digest bytes

SHA-256 receives exactly this byte sequence:

1. version byte `0x01`;
2. detector ID as a four-byte unsigned big-endian UTF-8 byte length followed by those UTF-8 bytes;
3. normalized repository-relative `/` path encoded identically;
4. line as a four-byte unsigned big-endian integer; and
5. column as a four-byte unsigned big-endian integer.

The only semantic identity inputs are detector ID, normalized repository-relative path, line, and column.

- Detector ID is one of `email`, `payment_card`, `iban`, `public_ipv4`, or `fr_phone`.
- Path is the already normalized repository-relative path produced by core selection.
- `line` and `column` are positive one-based integers identifying only the candidate start.
- CRLF is one line break; LF and lone CR are each one line break.
- `column` counts Unicode code points from the start of the logical line, with the first code point at column 1.
- Internal detector UTF-16 start/end offsets remain implementation-local transient inputs to the bounded coordinate conversion; they are not public coordinates and are not fingerprint inputs directly.
- Malformed or impossible internal offsets are tool errors; they must never be repaired, skipped, clamped, or converted into a clean result.

First GA exposes no end line, end column, candidate length, match length, byte offset, UTF-16 offset, snippet, or range object.

## Prohibited fingerprint inputs

The fingerprint must never include or derive from:

- raw or normalized candidate text;
- snippets or neighboring content;
- candidate start/end UTF-16 offsets directly;
- candidate or normalized length;
- parsed digits, octets, domains, country/category data, checksum state, issuer/bank/network/subscriber metadata, or another detector-specific value;
- severity;
- message;
- waiver state;
- report position;
- exception text;
- timestamps;
- absolute paths;
- clocks, locale, platform separators, filesystem identity, randomness, salt, or environment state.

The canonical byte stream contains only the approved identity fields. It does not add a hidden content check, length discriminator, repository identity, or environment discriminator.

## Value-independent identity limitation

`fgfp1` intentionally identifies the same detector at the same normalized path and public start coordinate independently of matched value. Replacing the candidate at that exact identity preserves the fingerprint. This is a privacy property, not content identity and not a collision-resistance claim about the excluded match. Mandatory waiver reason and expiry remain stale-suppression controls.

No match, snippet, length, parsed value, severity, message, waiver state, time, or environment input may be added to distinguish same-location replacements.

## Versioning

Any incompatible future fingerprint change requires a new visible version prefix and a dedicated privacy-reviewed decision PR. Silent reinterpretation of `fgfp1` is forbidden. Future versions may not weaken the value-independent or raw-value privacy boundary.

## Waivers and reports

Waivers refer only to a safe exact fingerprint and their required policy metadata; they never contain raw or normalized matches or snippets. D015 locks this contract. Core implements the bounded caller-supplied Java domain/evaluation primitive, its direct caller-supplied compositions, D017 waiver-document parsing, D018 optional waiver acquisition into the immutable resolved-selection result, configuration-resolved evaluation of those exact waivers against resolved safe findings with one caller-supplied date, direct D019 canonical text rendering of an already complete safe report, and configuration-resolved composition of that report into exact D019 bytes. The CLI implements single-instant UTC derivation, format-aware no-I/O outcome planning, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, strict version sourcing, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application, but no nominated canonical-text or SARIF composition. The implemented D021 adapter preserves every waiver state in the logged complete D019 report: active remains visible and non-failing, while unwaived and expired remain failing. D022 maps active to an accepted external SARIF suppression and maps unwaived and expired to unsuppressed results distinguished by the exact closed `fixtureguardWaiverState` property. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain deferred or unimplemented.

The expiry is a canonical, zone-free ISO calendar date. UTC applies only to deriving the single run-level reference date from the instant captured once at run start.

Its lexical form is exactly ten ASCII characters in `YYYY-MM-DD`: a four-digit proleptic-Gregorian year, two-digit month, and two-digit day that form a valid calendar date; it contains no time, offset, locale, or zone. The waiver is active when the run-level reference date is less than or equal to the expiry date, including equality; it is expired when the reference date is later than the expiry date.

Exactly one run-level reference date is supplied explicitly to core and reused for the complete evaluation; production orchestration captures one instant once at run start and derives that date in UTC. System-default timezone interpretation, adapter-specific reinterpretation, repeated wall-clock reads, sleep-based tests, and current-time-sensitive assertions are forbidden; future tests inject the reference date deterministically.

Matching is exact and case-sensitive over the complete D013 `fgfp1:` prefix plus 64 lowercase hexadecimal characters. With no matching waiver, the finding remains unwaived, contributes to CLI exit `1`, and under D021 remains failing and causes the cause-free findings `MojoFailureException` after the complete D019 log. With exactly one active matching waiver, the finding remains visible and changes only waiver state and failure contribution; it does not contribute to failure. With exactly one expired matching waiver, the finding remains visible as expired, contributes to CLI exit `1`, and has the same D021 failing lifecycle. Active waivers remain visible but non-failing, and expired waivers remain findings.

Every duplicate waiver fingerprint is invalid, including duplicates with identical metadata. Duplicate handling is order-independent; first-wins and last-wins behavior is forbidden. An otherwise valid waiver whose fingerprint matches no finding is inert. It is still validated, suppresses no finding, and creates no output entry, warning severity, warning channel, synthetic finding, or detector output.

A reason is valid only when it is non-null and contains at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. Trimming, normalization, and reason output are not authorized. Malformed or non-`fgfp1` fingerprints, null or blank reasons, malformed, impossible, or noncanonical expiry dates, duplicate fingerprints, null fields, and structurally incomplete domain values are invalid waiver input.

All supplied waiver-domain values are validated before any waiver is applied or finding is evaluated. Any invalid waiver input is invalid configuration or tool error, maps to CLI exit `2` or D021's corresponding cause-free Maven failure or execution exception, and returns no evaluated or partial result; it cannot be skipped, partially applied, warned past, combined with partial findings, downgraded to clean, or resolved by first-wins or last-wins order.

Every finding is preserved. Waiver evaluation does not rewrite severity, category message, fingerprint, semantic coordinates, or canonical finding order. Reason, expiry, waiver state, and reference time remain outside `fgfp1` inputs. Reason and expiry remain outside the per-finding output allowlist.

Waiver evaluation may receive only the safe fingerprint, reason-policy metadata needed to validate nonblank presence, parsed expiry metadata, and the explicit run-level reference date. It never receives or derives from raw or normalized matches, snippets, neighboring content, candidate lengths, parsed detector values, fixture content, or absolute paths, and unknown or invalid handling never scans fixture content or becomes a second detector.

Diagnostics must not echo reason text, private identifiers, secrets, raw values, snippets, expiry source text, absolute paths, or sensitive causes. Sanitized failure categories must not carry input-bearing causes.

The Java-only waiver state remains outside `fgfp1` and does not define a serialized token. Reason and original expiry source are never retained; parsed expiry and the explicit reference date never enter `EvaluatedFinding`. Evaluator diagnostics remain fixed and carry no supplied values, causes, or suppressed exceptions.

D017 locks exact waiver-file identity `fixtureguard.waivers.v1`, exact root keys `schema` and `waivers`, and exact entry string members `fingerprint`, `reason`, and `expiry`. The D018 resolver maps the optional linked control into the existing D013 and D015 domains, validates every entry and duplicate before publishing a fingerprint-canonical immutable list, keeps unmatched valid fingerprints as domain values, and retains neither reason nor expiry source. Absence of `waiverFile` supplies an immutable empty list without lookup; presence links exactly one root-contained lowercase `.yml` control file. Inline waivers, sidecar or directory discovery, cascades, includes, network references, environment substitution, and ambient overrides do not exist. D016 separately locks the report's serialized waiver-state tokens and canonical JSON grammar; the control grammar adds no report field.

The implemented canonical JSON and D019 text renderers and the implemented direct D022 SARIF renderer all consume the same safe core report model. D022 closed the SARIF mapping and privacy omissions without implementing a renderer; subsequent bounded core work implements the direct renderer. A different output format does not relax the finding allowlist. The configuration-resolved text facade composes only the existing safe report with the existing renderer. Core's shared D019 quoted-string encoder is reused by the bounded CLI diagnostic renderer only for an already validated D017-root-relative path; it authorizes no new data source. No nominated canonical-text composition exists; the class-name default-console process path is implemented.

## Canonical report privacy boundary

D016 locks the `fixtureguard.report.v1` contract. Core implements `CanonicalReportV1.create(List<EvaluatedFinding>)` as a bounded semantic model over a caller-supplied, already complete, evaluated, canonically ordered list. It validates nulls and nondecreasing order, preserves exact finding references, order, waiver states, and multiplicity in one immutable defensive copy, and derives clean state on demand from Java waiver states. `schema()` returns exactly `fixtureguard.report.v1`. Core implements `CanonicalReportV1JsonRenderer.render(CanonicalReportV1)` as a bounded stateless renderer over the existing safe semantic report model and returns the exact deterministic D016 canonical UTF-8 bytes. The renderer maps Java waiver states to the exact lowercase tokens, preserves model order and multiplicity, and returns a fresh byte array ending in exactly one LF. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless D019 projection of that same safe model. Configuration-resolved semantic-report creation, its separate direct canonical-JSON- and canonical-text-byte compositions, CLI no-I/O completion/exit/payload planning, caller-channel transport, exact invocation coordination, class-name process behavior, and D021 Maven line-payload integration are implemented. D022 selects the SARIF mapping from that model. Nominated canonical-text or SARIF composition, destination/file behavior, installed-command delivery, release, publication, migration, external validation including commercial/client and large-corpus validation, and GA readiness remain unimplemented. The normative JSON grammar and safe examples are in [the canonical report v1 reference](report-schema-v1.md); text grammar and examples are in [the canonical text v1 reference](text-report-v1.md), and SARIF mapping is in [the SARIF report v1 reference](sarif-report-v1.md).

Core implements `ExplicitNominatedFixtureReportOrchestrator.createReport(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated waiver-evaluation and canonical-report primitives. It invokes `ExplicitNominatedFixtureWaiverOrchestrator.evaluate` exactly once, passes the returned canonical `List<EvaluatedFinding>` unchanged to `CanonicalReportV1.create` exactly once, and returns the resulting semantic report unchanged. Delegated failures and validation precedence propagate unchanged; no report is created when either call fails, including invalid waiver input after zero findings. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, mapping, mutation, transformation, renderer invocation, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or output.

Core implements `ExplicitNominatedFixtureJsonReportOrchestrator.render(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated semantic-report and canonical JSON-renderer primitives. It invokes `ExplicitNominatedFixtureReportOrchestrator.createReport` exactly once, passes the returned `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, suppression state, renderer validation, and failure precedence propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, cloning, mapping, mutation, report reconstruction, finding transformation, waiver-state reinterpretation, fingerprint recomputation, byte inspection, rewriting, re-encoding, BOM/newline handling, alternate serialization, destination handling or writes, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or side-effect output.

The D018 resolver does not itself invoke the report pipeline. The separate configuration-resolved semantic-report facade consumes its exact final result, follows the detector/evaluator/model safe-data boundaries above, and directly returns the semantic report without invoking a renderer. The still-separate JSON and text facades each receive only that report, pass it unchanged to the respective renderer, and directly return the renderer's fresh canonical bytes unchanged.

The model retains exactly one instance field: the immutable list of existing safe `EvaluatedFinding` values. It receives no raw or normalized matches, snippets, fixture or neighboring content, candidate offsets or lengths, parsed detector data, waiver reasons, expiry source or metadata, reference time, absolute paths, credentials, private identifiers, or sensitive causes. It stores no outcome, count, metadata, path, clock, environment, serializer, logger, throwable, cache, or mutable collection; reads no filesystem, clock, timezone, locale, environment, randomness, network, or external service; and emits no output.

Each implemented renderer receives only `CanonicalReportV1`, retains no report, finding, string, byte array, or exception state, and writes or logs nowhere. Null input uses the fixed diagnostic `report is required`. The JSON and text renderers use `report contains invalid Unicode` for malformed model strings, while the SARIF renderer uses `report is invalid` for every other ordinary invalid model or mapping; none carries report data or a sensitive cause. Rendering preserves each supplied `fgfp1` byte-for-byte and never recomputes a fingerprint or accesses private input.

The minimal top-level model contains only required non-null `schema` then `findings`. It serializes no outcome, counters, tool version, timestamp, run/reference date, repository root, configuration path, nominations, selected-file count, exit code, environment, host, invocation, or other metadata. Unknown fields and nulls are forbidden.

Every finding contains exactly required non-null `detectorId`, `severity`, `path`, `line`, `column`, `fingerprint`, `waiverState`, and `message`, in that order. Report waiver-state tokens are exactly `unwaived`, `active`, and `expired`. Those fields remain inside the existing allowlist. Findings preserve D013 order and multiplicity; serialization does not independently re-sort, deduplicate, recompute a fingerprint, or add a fingerprint input.

Report data never contains or derives reconstructable data from raw or normalized matches, snippets, fixture content, candidate or normalized lengths, parsed detector values, neighboring content, absolute paths, waiver reasons, expiry metadata or source text, reference time, secrets, credentials, private identifiers, or sensitive causes. Canonical JSON escaping and direct non-ASCII UTF-8 encode only already-approved safe model strings; they do not authorize a new data source.

A canonical report exists only after selection, loading, detection, complete waiver validation, and evaluation finish successfully. Incomplete input, invalid configuration or waiver input, and tool or rendering failure yield no successful or partial report. Sanitization never converts those failures to a clean or finding-bearing report.

The empty and mixed-state examples use only the three existing public synthetic D013 structural vectors, normalized repository-relative paths, and fixed category messages. They contain no match, snippet, reason, expiry, reference time, absolute path, or private identifier and establish report grammar only, not configuration, waiver-file, CLI, Maven, text, or SARIF grammar.

Both semantic acceptance and canonical bytes are versioned privacy surfaces. A field, token, allowed inventory, type, null/unknown policy, member/array order, encoding, escaping, whitespace, BOM, or final-newline change requires a new visible report identity and a dedicated decision PR; silent expansion of the report surface is forbidden.

Merged D019's canonical text projection consumes only the same eight safe finding fields. Its exact quoting and escaping keep quotation marks, reverse solidus, controls, and line-breaking characters inside one canonical physical finding line, so a safe path or other allowlisted string cannot create an extra record, label, banner, or diagnostic. The closed twelve-scalar bidirectional formatting control inventory is exactly U+061C, U+200E, U+200F, U+202A through U+202E, and U+2066 through U+2069; it is emitted as lowercase hexadecimal escapes rather than direct UTF-8, so those scalars cannot act directly as formatting controls on that line. The shared core encoder preserves those exact bytes for canonical text and the bounded CLI diagnostic path. Every otherwise directly encoded scalar still represents only already-approved safe model data; no new source, rejection, normalization, redaction, path-order input, fingerprint input, or D016 JSON rule is authorized.

The planned stdout payload for complete exit `0` and exit `1` is byte-identical to canonical text and therefore cannot add a banner, progress message, log line, private field, or alternate escaping. The no-I/O outcome planner now constructs that payload. D020's effective stdout transport exception may expose any prefix of pre-rendered canonical text, including the full bytes, but exit `2` remains failure and the bytes are not a successful report; D019 canonical grammar and bytes remain unchanged. D020 selects failure-diagnostic content and stderr grammar.

Core implements the shared stateless D019 quoted-string encoder, the bounded canonical text renderer over an already complete safe report, and the separate configuration-resolved text facade over the existing semantic-report operation. The CLI implements bounded D020 output construction, the no-I/O outcome planner, caller-channel transport, exact invocation coordination, strict version sourcing, branch-specific ambient inputs, descriptor-backed channels, and class-name process behavior, and uses that encoder for validated diagnostic paths. No nominated text-composition facade is implemented.

## Failure safety

Privacy-safe failure must not become a wrong green. Runtime and tool errors must never echo input contents, absolute private locations, credentials, or sensitive exception messages. Under D020, a diagnostic path is limited to the safely established D017-root-relative coordinate described above; otherwise it is omitted. Raw arguments, unresolved or pre-root paths, exception-derived paths, and filesystem re-query results are never diagnostic data.

Under D021, those same safe failures never return normally from Maven and never
log clean or partial report text. Cause-free `MojoFailureException` represents
the selected configuration/input categories; cause-free
`MojoExecutionException` represents `tool-failure`. Sanitizing the message or
omitting an ineligible path never permits success, warning-only continuation,
or a partial report.

Missing configured paths, zero selected supported files after deterministic
control exclusion, invalid UTF-8 or BOM, unreadable files, control or fixture
symlinks, unsupported oversized control or fixture input, indeterminate
identity or capability, and every stable or observable replacement, growth,
shrinkage, race, or incomplete scan remain errors. The three deliberately
coordinated, fully restored event families are outside the supported
threat model; they are not permission to suppress any observed failure.
Sanitizing an error is required; suppressing it is not.

## Review gate

Before merging work that touches detection, findings, fingerprints, waivers, rendering, diagnostics, tests, or adapters, reviewers must verify:

- raw and normalized matches remain detector-local and transient;
- only allowlisted finding data crosses boundaries;
- fingerprints are value-independent and use only approved safe context;
- logs, errors, exceptions, fixtures, snapshots, names, assertions, and PR text contain only synthetic, public, sanitized, or placeholder material;
- inside D018's supported threat model, configuration and waiver controls remain outside fixture loading, detection, findings, fingerprints, waiver association as findings, and reports;
- direct control nominations fail, transitive controls are excluded only after stable classification, and every stable, observable, identity-indeterminate, or capability-indeterminate classification failure fails incomplete;
- the three deliberately coordinated, fully restored same-user event families are documented exactly and are not misrepresented as detected, clean, or supported;
- independent 1 MiB control limits are enforced before decoding without weakening D014's independent 8 MiB fixture limit;
- the shared core quoted-string encoder and canonical text renderer preserve the exact safe-field allowlist, D013 order and multiplicity, the closed twelve-scalar bidirectional formatting control inventory, exact lowercase mappings, and negative checks proving absence of direct UTF-8 pass-through for every listed scalar, while the implemented class-name and packaged-JAR default-console paths remain byte-identical; D020's effective narrow stdout-transport exception preserves exit `2` failure even for a full observed byte prefix;
- the configuration-resolved text facade passes only the exact complete safe report to that renderer, returns its fresh bytes unchanged, preserves delegated failure diagnostics and no-byte behavior, retains no input or result state, and emits no stdout, stderr, log, or destination output;
- every diagnostic path under D020 is a safely established D017-root-relative coordinate, uses the shared D019 encoder only after lexical validation, and every unresolved, unsafe, raw-argument-derived, pre-root, root-wide, or malformed-Unicode path is omitted; and
- the implemented D021 Maven adapter depends only on core, validates the complete D019 frame before logging, emits only exact ordered `Log.info` line payloads, preserves active/unwaived/expired behavior, maps failures to the exact cause-free exception class and safe D020-derived message, emits no separate error log or partial report, catches no fatal `Error`, and adds no CLI or process-output dependency; and
- privacy handling preserves every incomplete-scan error.

Passing the repository privacy guard is necessary but cannot prove runtime privacy, detector quality, GA readiness, or corpus-wide safety.

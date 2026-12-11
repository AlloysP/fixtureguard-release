# Canonical report v1 grammar

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects exact CLI `--format json` as a request for these unchanged D016 bytes; omission or `text` selects D019 and `sarif` selects D022. The selector never changes the complete `CanonicalReportV1`, its order, multiplicity, waiver states, fingerprints, or clean/failing result. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations, Maven formats, and other future arguments remain unimplemented.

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
arguments, Maven formats, launch scripts, installed-command delivery, live release/channel preparation, real-key signing,
GitHub Releases, publication, migration, external validation including
commercial/client and large-corpus validation, and GA readiness remain
deferred or unimplemented.
D022 selects the separate exact [SARIF report v1 mapping](sarif-report-v1.md)
from this same safe semantic model without changing D016 JSON or implementing
a SARIF renderer.

This reference is the normative human-readable grammar for D016 canonical JSON under `fixtureguard.report.v1`. D016 locks this contract. Core implements `CanonicalReportV1.create(List<EvaluatedFinding>)` as a bounded semantic model over a caller-supplied, already complete, evaluated, canonically ordered list. It validates nulls and nondecreasing order, preserves exact finding references, order, waiver states, and multiplicity in one immutable defensive copy, and derives clean state on demand from Java waiver states. `schema()` returns exactly `fixtureguard.report.v1`. Core implements `CanonicalReportV1JsonRenderer.render(CanonicalReportV1)` as a bounded stateless renderer over the existing safe semantic report model and returns the exact deterministic D016 canonical UTF-8 bytes. The renderer maps Java waiver states to the exact lowercase tokens, preserves model order and multiplicity, and returns a fresh byte array ending in exactly one LF. Core implements `ExplicitNominatedFixtureReportOrchestrator.createReport(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated waiver-evaluation and canonical-report primitives. It invokes `ExplicitNominatedFixtureWaiverOrchestrator.evaluate` exactly once, passes the returned canonical `List<EvaluatedFinding>` unchanged to `CanonicalReportV1.create` exactly once, and returns the resulting semantic report unchanged. Delegated failures and validation precedence propagate unchanged; no report is created when either call fails, including invalid waiver input after zero findings. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, mapping, mutation, transformation, renderer invocation, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or output. Core implements `ExplicitNominatedFixtureJsonReportOrchestrator.render(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated semantic-report and canonical JSON-renderer primitives. It invokes `ExplicitNominatedFixtureReportOrchestrator.createReport` exactly once, passes the returned `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, suppression state, renderer validation, and failure precedence propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, cloning, mapping, mutation, report reconstruction, finding transformation, waiver-state reinterpretation, fingerprint recomputation, byte inspection, rewriting, re-encoding, BOM/newline handling, alternate serialization, destination handling or writes, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or side-effect output. Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. It performs exactly one resolver call, one detector-batch call over exactly the resolved fixtures and detector IDs, one waiver-evaluator call over the unchanged findings and exact resolved waivers with the caller-supplied date, and one `CanonicalReportV1.create` call over the unchanged evaluated findings, then directly returns the report. Resolver-stage validation precedes detectors, detector execution precedes null-date validation even for zero findings, waiver evaluation precedes report creation, and every failure yields no report or partial result. Merged D019 separately selects canonical text v1 and the default complete-result console projection. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report and separately implements configuration-resolved composition through that renderer. The CLI's single-instant UTC derivation, format-aware no-I/O outcome planner, caller-channel transport, exact D023 invocation coordinator and direct renderer dispatch, strict version source, branch-specific ambient inputs, descriptor-backed channels, and class-name final-exit application are implemented, but no nominated canonical-text or SARIF composition facade exists. D022 selects the separate SARIF mapping. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation, and GA readiness remain deferred or unimplemented.

Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

## Report availability

A canonical report exists only after selection, loading, detection, complete waiver validation, and evaluation finish successfully. A complete scan may produce a clean report or a finding-bearing report. Incomplete selection, missing or unreadable input, invalid UTF-8, oversized or raced input, invalid waiver or configuration input, or tool or rendering failure produces no successful `fixtureguard.report.v1` report and no partial report.

A truncated transport write is not a report and cannot be treated as success. Error envelopes, adapter diagnostics, and failure serialization are outside this grammar.

## Top-level model

The top-level value is one JSON object containing exactly two required, non-null members in this order:

| Order | Key | Type | Contract |
| --- | --- | --- | --- |
| 1 | `schema` | string | Exactly `fixtureguard.report.v1`. This is a visible report-format identity, not a machine-readable JSON Schema claim. |
| 2 | `findings` | array | Canonically ordered finding objects. A complete report with no findings uses `[]`. |

Unknown top-level members are forbidden. No top-level outcome or counter exists. Tool version, timestamps, run or reference date, repository root, configuration path, nominated paths, selected-file count, finding count, exit code, environment, host, invocation, and every other metadata field are excluded.

Clean/failing semantics are derived after a complete operation:

- an empty report is clean;
- a report containing only `active` findings is clean;
- any `unwaived` or `expired` finding makes the complete report failing; and
- the no-I/O CLI planner maps complete clean and failing outcomes to planned exits `0` and `1`; exit-`2` conditions yield no report, and the class-name launch path applies the final exit.

## Finding object

Every element of `findings` is an object containing exactly these required, non-null members in order:

| Order | Key | Type | Contract |
| --- | --- | --- | --- |
| 1 | `detectorId` | string | One locked D004 detector ID: `email`, `payment_card`, `iban`, `public_ipv4`, or `fr_phone`. |
| 2 | `severity` | string | Exactly `error`. |
| 3 | `path` | string | The unchanged D013 normalized repository-relative `/` path. Serialization does not re-normalize it or consult the filesystem. |
| 4 | `line` | positive integer | D013 one-based candidate-start line. |
| 5 | `column` | positive integer | D013 one-based Unicode-code-point candidate-start column. |
| 6 | `fingerprint` | string | The D013 fingerprint for the detector, path, line, and column: `fgfp1:` followed by exactly 64 lowercase hexadecimal characters. |
| 7 | `waiverState` | string | Exactly `unwaived`, `active`, or `expired`. These serialized tokens are independent of Java enum spelling. |
| 8 | `message` | string | The exact D013 category-only message corresponding to `detectorId`. |

Unknown finding members and every null value are forbidden. The detector/message pairs remain:

| Detector ID | Message |
| --- | --- |
| `email` | `Potential email candidate` |
| `payment_card` | `Potential payment-card candidate` |
| `iban` | `Potential IBAN candidate` |
| `public_ipv4` | `Potential public-IPv4 candidate` |
| `fr_phone` | `Potential French-phone candidate` |

Findings remain in D013 canonical order: path using Java `String.compareTo`, line, column, detector ID using Java `String.compareTo`, then fingerprint using Java `String.compareTo`. Severity, message, and waiver state do not affect ordering. Renderers preserve model order and never independently re-sort. Repeated equal findings remain repeated and adjacent; no report layer deduplicates them. Unwaived, active, and expired findings all remain visible.

## Canonical JSON bytes

Canonical output obeys every rule below; no rule is delegated to a JSON-library default:

- Encode as UTF-8 without a byte-order mark.
- Use compact JSON with no insignificant whitespace.
- Emit top-level members, finding members, and the findings array in the exact orders above.
- Emit exactly one line-feed byte `0x0A` after the closing top-level `}` and no other trailing byte.
- Escape JSON quotation mark and reverse solidus as `\"` and `\\` when present.
- Escape U+0008, U+0009, U+000A, U+000C, and U+000D as `\b`, `\t`, `\n`, `\f`, and `\r`.
- Escape every other U+0000 through U+001F control character as lowercase `\u00xx`.
- Never escape solidus `/`.
- Emit every other Unicode scalar value directly using its shortest well-formed UTF-8 encoding, without `\u` escaping or Unicode normalization. An unpaired UTF-16 surrogate is invalid and cannot produce a report.
- Emit a positive integer in its shortest unsigned ASCII decimal form, with no leading zero, sign, fraction, decimal point, or exponent.
- Never emit a duplicate object key or a null value.
- Derive bytes only from the complete safe canonical model. Rendering reads no locale, timezone, environment, filesystem state, platform line separator, source collection iteration order, clock, or external service.

## Canonical examples

The empty complete report is exactly this compact JSON followed by one LF byte:

```json
{"schema":"fixtureguard.report.v1","findings":[]}
```

This mixed-state example uses only the three existing public synthetic D013 structural vectors and fixed category messages. Its array is in D013 canonical order, all three states remain visible, and the compact JSON is followed by one LF byte:

```json
{"schema":"fixtureguard.report.v1","findings":[{"detectorId":"public_ipv4","severity":"error","path":"a/b.txt","line":2,"column":3,"fingerprint":"fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403","waiverState":"active","message":"Potential public-IPv4 candidate"},{"detectorId":"email","severity":"error","path":"fixtures/example.json","line":1,"column":1,"fingerprint":"fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea","waiverState":"unwaived","message":"Potential email candidate"},{"detectorId":"fr_phone","severity":"error","path":"fixtures/échantillon.txt","line":17,"column":9,"fingerprint":"fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed","waiverState":"expired","message":"Potential French-phone candidate"}]}
```

The first example is clean. A complete report containing only active-waiver findings is also clean while preserving those findings. The mixed example is failing because it contains unwaived and expired findings. Repeating any equal finding object preserves every repeated array element and does not change canonical sorting.

These examples establish D016 canonical JSON grammar only. They establish no configuration, waiver-file, CLI, Maven, canonical-text/default-console, or SARIF grammar and contain no raw or normalized match, snippet, reason, expiry, reference time, absolute path, or other private value. Canonical text is defined separately in [the canonical text v1 reference](text-report-v1.md). D019's closed twelve-scalar bidirectional formatting control inventory is text-only: it does not reject or alter the safe model value and does not change D016's treatment of those twelve scalars or its canonical bytes.

## Renderer and privacy boundary

Core owns one safe canonical semantic model. The implemented canonical JSON and D019 text renderers, the configuration-resolved JSON and text facades, and the implemented direct D022 SARIF renderer consume the same model, preserve finding order and multiplicity, and cannot add raw or private data. No nominated canonical-text or SARIF composition is implemented; the separate CLI caller-channel transport performs no report composition or rendering. D020 is adopted merged authority through PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`. It selects `fixtureguard.version.v1` and `fixtureguard.diagnostic.v1`. It requires successful version or complete-check bytes to be pre-rendered before exactly one combined stdout write/flush attempt. A write or flush failure becomes exit `2` with `tool-failure`; observed stdout may be any prefix, including zero or the full bytes, and full bytes followed by exit `2` are not success. There is no retry, rollback, rewrite, second write, or channel switch; the CLI then attempts exactly one `tool-failure` stderr diagnostic under the diagnostic-transport rule. Every other exit-`2` outcome keeps stdout empty and attempts exactly one complete diagnostic line. This narrowly revises D019's transport-failure/no-partial clause; D019 canonical grammar and bytes remain unchanged, and the revision is effective. Its closed categories are `malformed-usage`, `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, `no-supported-input`, and `tool-failure`, and its optional path is only a safely established D017-root-relative coordinate. Unresolved, unsafe, raw-argument-derived, and pre-root paths are omitted. Diagnostics and version text are selected authority. D022 resolves SARIF mapping; D023 selects `--format json` as these exact D016 bytes and binds the other values to unchanged D019/D022 bytes. The configuration-resolved text facade changes neither D013 order or multiplicity, D015 waiver visibility or failure semantics, D016 JSON behavior or bytes, D018 control isolation or threat boundaries, nor D019 text grammar or bytes. D020 changes no report field, identity, canonical byte, escaping rule, availability gate, or privacy allowlist. Subsequent bounded CLI work implements the format-aware no-I/O outcome planner, caller-channel transport, exact D023 invocation coordinator and direct renderer dispatch, strict version source, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application. Destination/file writes, SARIF orchestration facades, other future arguments, Maven formats, installed-command delivery, release, publication, migration, external validation, and readiness evidence remain absent.

A report never contains or derives reconstructable data from raw or normalized matches, snippets, fixture content, candidate or normalized lengths, parsed detector data, neighboring content, absolute paths, waiver reasons, expiry metadata or source text, reference time, secrets, credentials, private identifiers, or sensitive causes. Serialization neither recomputes nor changes `fgfp1`, adds no fingerprint inputs, and does not independently re-sort findings.

## Compatibility and versioning

Both semantic acceptance and canonical bytes are public compatibility obligations under `fixtureguard.report.v1`.

Adding, removing, renaming, or reordering a field; changing requiredness, type, null policy, unknown-field policy, a token or its allowed inventory, member or array order, encoding, BOM, whitespace, escaping, Unicode handling, integer form, or final-newline behavior is incompatible. Any such change requires a new visible report identity and a dedicated decision PR. Clarification that changes neither accepted semantic documents nor canonical bytes may retain v1. Silent reinterpretation is forbidden.

No released report artifact or consumer contract currently requires migration. This D016 authority defines no migration, JSON dependency, machine-readable JSON Schema, runtime API, configuration or waiver-file grammar, adapter behavior, release, publication, or readiness evidence. The D019 authority likewise authorized no migration; its direct core renderer was implemented only by a later bounded objective.

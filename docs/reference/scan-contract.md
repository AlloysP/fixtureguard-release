# Scan contract

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects only the successful serialization after one complete scan: every valid format derives exit `0`/`1` from the same `CanonicalReportV1`, and every incomplete scan remains exit `2` with no successful bytes. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations, Maven formats, and other future arguments remain unimplemented.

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
D022 selects the exact first-GA mapping in [the SARIF report v1
contract](sarif-report-v1.md) without changing scan selection, completion, or
runtime implementation.

This reference defines first-GA scan completion and selection semantics. Merged D017 durably locks the external configuration and waiver-file representation. Core implements D017 parsing plus merged-D018 explicit-path stable control acquisition, root/path resolution, detector-set and waiver resolution, control reservation, fixture isolation, and immutable resolved selection. Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output. Merged D019 selects canonical text v1 and the default complete-result console projection. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

Single-instant UTC derivation, format-aware no-I/O outcome planning, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, strict version sourcing, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application described above are implemented. No nominated canonical-text or SARIF composition facade exists. D022 selected SARIF mapping without implementing it; subsequent bounded core work implements the direct renderer. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation, and GA readiness remain deferred or unimplemented.

Merged D018 selects the precisely bounded threat-model revision for first GA. It
preserves Java-only distribution and D011's native-binary exclusion. The bounded
core implementation supplies no D014 retained-handle selector migration,
release, or readiness evidence. The two separate configuration-resolved facades
change neither D014 loading nor D018 acquisition.

## Implementation status

Core implements deterministic selection, D014 per-file encoded-byte enforcement, and strict in-memory UTF-8 loading for explicitly nominated repository-relative files and directories. It selects the supported formats, deduplicates overlapping nominations, orders normalized repository-relative `/` paths deterministically, and fails without a partial result when selection or loading is oversized, raced, or otherwise incomplete. Loaded content is retained only in memory for later core evaluation and is not logged or reported by this slice.

Separately, `ControlDocumentParser` parses one complete caller-supplied encoded
configuration or waiver `byte[]`, enforces D017's inclusive 1 MiB, strict
UTF-8-without-BOM, YAML, and complete-domain boundary, and returns immutable
`ConfigurationV1` or a canonical immutable `List<ExactFingerprintWaiver>`.
Failures expose fixed safe categories only and retain no source or parser state.
Pinned SnakeYAML Engine 3.0.1 is an implementation choice behind D017's
library-neutral semantics.

Core also accepts one explicit configuration `Path`, derives its canonical
real-parent root, requires capability-gated Java-only stable no-follow
configuration and optional-waiver acquisition, integrates the complete parsers,
resolves the canonical detector set, reserves and revalidates both controls
around selection, and returns an immutable complete value containing only the
detector IDs, waiver-domain values, and selected loaded fixtures.

The separate configuration-resolved facade invokes that resolver exactly once,
passes its exact final fixtures and detector IDs to the existing detector batch,
passes the unchanged safe findings with its exact waiver values and the
caller-supplied date to the existing evaluator, creates one semantic report, and
directly returns it. It performs no resolver bypass, nomination reconstruction,
alternate selection, control reacquisition, or identity/state-losing phase.

The separate configuration-resolved JSON and text facades each invoke only that
semantic-report facade and the respective existing canonical renderer. Neither
invokes or reconstructs the resolver, selection, detector, waiver, or
report-model stages.

For this internal implementation, supported suffix matching is exact and lowercase, and symlinks are not followed: an outward-resolving link fails as escaping, an inward-resolving link fails as unsupported, and a broken or safely indeterminate link fails as incomplete input. These are current implementation choices, not new public configuration, serialization, or report-ordering contracts.

Core also contains one internal `email` candidate evaluator. It uses the Issue #9 bounded ASCII dot-atom/LDH grammar, filters the locked reserved/example-domain families case-insensitively, and returns only immutable numeric UTF-16 offsets in encounter order. Raw and normalized candidate data remains transient during evaluation. This internal grammar and offset representation do not define public finding coordinates, report fields, configuration, an accuracy guarantee, complete RFC mailbox coverage, or internationalized-email support.

Core also contains one internal `payment_card` candidate evaluator. It accepts only contiguous ASCII digits or 2–6 groups of 3–6 digits separated consistently by one ASCII space or one ASCII hyphen, requires 13–19 normalized digits and Luhn, excludes the fixed internal set of 12 reviewed public synthetic references, and returns only immutable numeric UTF-16 offsets in encounter order. Candidate digits and comparison state remain transient. This internal grammar and offset representation do not establish payment validity, infer issuer, network, BIN, IIN, or account range, or define public finding coordinates, report fields, configuration, or an accuracy guarantee.

Core also contains one internal `iban` candidate evaluator. It accepts a bounded ASCII letter/digit structure either contiguously or in standard print form with single ASCII spaces after each four normalized characters, requires 15–34 normalized characters, validates streaming mod-97 over the original span, and returns only immutable numeric UTF-16 offsets in encounter order. Raw and normalized characters and checksum state remain transient. This internal grammar and offset representation do not validate assigned countries, country-specific lengths or BBAN structures, bank accounts, banks, branches, payment reachability, or define public finding coordinates, indexing, severity, fingerprints, report fields, configuration, country coverage, complete IBAN coverage, or an accuracy guarantee.

Core also contains one internal `public_ipv4` candidate evaluator. It accepts exactly four conservative ASCII dotted-decimal octets, rejects larger identifier, CIDR, and IPv6-like envelopes, and classifies the packed primitive through a reviewed implementation-time offline snapshot that excludes non-global special-purpose, multicast, reserved/future-use, and documentation space while preserving most-specific globally reachable exceptions. It returns only immutable numeric UTF-16 offsets in encounter order; raw text, octets, packed values, and comparison state remain transient. This internal grammar and snapshot do not establish routing, reachability, allocation, ownership, country, reputation, complete IPv4 coverage, or an accuracy guarantee, and they define no public finding coordinates, indexing, severity, fingerprints, report fields, or configuration.

Core also contains one internal `fr_phone` candidate evaluator. It accepts only the bounded conservative ASCII national, `+33`, and `0033` grammar with exact contiguous or consistently separated grouping and classifies category eligibility through a reviewed implementation-time offline France snapshot. It excludes `08` service/value-added numbers, short service numbers, unaccepted `070` through `072` space, and extended `0700` M2M forms. It returns only immutable numeric UTF-16 offsets in encounter order; raw candidate text, normalized digits, category digits, and comparison state remain transient. This internal grammar and snapshot do not establish allocation, subscriber identity, validity, activity, reachability, ownership, carrier, tariff, portability, geography, complete French-number coverage, or an accuracy guarantee, and they define no public finding coordinates, indexing, severity, fingerprints, report fields, configuration, or locale-pack activation.

Core additionally implements a bounded callable pre-waiver `SafeFinding` primitive. Given one already selected `LoadedFixture`, a locked detector ID, and a detector-local candidate-start UTF-16 offset, it validates the offset, derives D013 public start coordinates over the original decoded string, applies sole severity `error` and the fixed category-only message, compares findings canonically, and computes value-independent `fgfp1`. It invokes no detector, retains no fixture content or offset, and contains no waiver state.

Core also implements bounded explicit single-fixture orchestration through `ExplicitDetectorOrchestrator.createFindings(LoadedFixture, Set<String>)`. A nonempty caller-supplied set of locked detector IDs is fully validated before fixed-order dispatch. Each selected existing evaluator runs once, every candidate start is passed to `SafeFindingFactory`, and the complete result is naturally sorted and returned immutably without candidate deduplication or retained input-bearing state. No unselected evaluator runs. Explicitly selecting `public_ipv4` or `fr_phone` establishes neither a default nor activation policy.

Core additionally implements bounded batch aggregation through `ExplicitFixtureBatchOrchestrator.createFindings(List<LoadedFixture>, Set<String>)`. It validates the complete nonempty caller-supplied fixture list before delegation, delegates every supplied entry exactly once to the existing single-fixture orchestrator, concatenates every result without deduplication, naturally sorts the full aggregate, and returns an immutable copy. Repeated fixture entries contribute repeatedly. Detector-set validation and all per-fixture detector-to-finding behavior remain delegated unchanged, and the batch utility reads neither fixture content nor fixture paths.

Core implements `ExplicitNominatedFixtureOrchestrator.createFindings(Path, List<Path>, Set<String>)` as a field-free facade for caller-supplied detector IDs. It completes one `FixtureSelector.selectAndLoad` call before making one `ExplicitFixtureBatchOrchestrator.createFindings` call and returns the existing immutable canonical safe pre-waiver findings unchanged. Selection failures therefore precede detector-set validation, repeated and overlapping nominations remain selector-deduplicated, and the facade retains no input-bearing state. Separately, the D018 resolver computes the canonical configuration detector set and waiver list but does not pass them to this older caller-supplied facade; `ConfigurationResolvedReportOrchestrator` consumes the resolver result directly.

This composition implements only explicit nominated-path-to-safe-pre-waiver-finding orchestration. It does not resolve detector defaults or policy, configuration location or discovery, invoke or integrate the control parser, integrate waivers into a scan, establish semantic-report availability, render canonical text or SARIF, determine completion, map exits, or implement either adapter. Merged D019 selects canonical text/default-console semantics without changing this primitive. The `public_ipv4` and `fr_phone` concepts remain opt-in; the separate configuration-resolved facade invokes either only when the resolved full-replacement set contains it. The normative boundaries below remain unchanged, including the locked size contract and its wrong-green requirement.

Core also implements `ExplicitNominatedFixtureWaiverOrchestrator.evaluate(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free direct composition of the existing nominated-finding facade and waiver evaluator. It creates the complete safe pre-waiver finding list first, then evaluates that unchanged list and returns the existing immutable canonical evaluated list unchanged. This remains caller-supplied bounded orchestration, not configuration-resolved, default-selected, completion-aware, report-producing, adapter-facing, or complete scanning.

## First-GA supported input-size contract

The first-GA maximum is **8,388,608 bytes (8 MiB)**. The limit applies independently to each selected supported regular file and is measured over that file's original encoded bytes. It does not apply per nomination, directory, detector, loaded-fixture list, aggregate repository, scan, process, or run. An encoded size less than or equal to 8,388,608 bytes is size-eligible; an encoded size greater than 8,388,608 bytes is unsupported oversized input.

The threshold is fixed and non-configurable in first GA, with no CLI, Maven, YAML, environment-variable, system-property, per-path, or per-detector override. Core selection rejects before complete decoding and detector evaluation whenever trustworthy size can safely be established; growth, shrinkage, replacement, or inability to establish or preserve trustworthy file identity and encoded size through loading is incomplete input or tool error.

Unsupported oversized input fails the whole scan and maps to adapter exit `2`; it cannot be skipped, warned past, truncated, streamed around, partially decoded or evaluated, returned as partial success, or downgraded to a clean result. First-GA diagnostics may expose only D020's mapped fixed public token and include a path only when the exact D017-root-relative rule permits it; otherwise the path is omitted. They must not expose the observed file size, content, snippets, absolute paths, credentials, sensitive causes, or raw arguments. The fixed documented threshold is public.

D014 locks this contract. Core selection enforces D014's per-file encoded-byte boundary in both secure and fallback loading routes. It matches the opened channel to the trusted eligible size before decoding, makes exactly that many bytes available to the strict UTF-8 decoder, checks for an additional raw byte without decoding it, and verifies regular-file identity and encoded size after decoding. A trustworthy stable oversized file fails as `UNSUPPORTED_OVERSIZED_INPUT`; growth, shrinkage, replacement, or indeterminate/mismatched identity or size fails as `INCOMPLETE_IO`. Configuration-resolved semantic report composition delegates to that selection/loading boundary unchanged; the class-name process adapter maps its safe failure through D020 and applies the resulting exit. The separate canonical-byte facade delegates to that semantic result.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims
neither safety nor vulnerability, changes no current D014 implementation or
status, and keeps any fixture-handle migration conditional on later
deterministic evidence against the exact selector. Until that evidence exists,
D018 neither requires nor authorizes migrating D014 selection/loading to a
retained control-acquisition handle.

## Configuration, waiver, and control-input selection

D017's complete external grammars are [configuration v1](configuration-v1.md) and [waiver-file v1](waiver-file-v1.md). Configuration identity is `fixtureguard.config.v1`; its exact keys are `schema`, `paths`, optional `detectors`, and optional `waiverFile`. Waiver identity is `fixtureguard.waivers.v1`; its exact root keys are `schema` and `waivers`, and each waiver has exactly `fingerprint`, `reason`, and `expiry`.

The resolved configuration's canonical real parent is the repository root. `paths` and `waiverFile` resolve from that one root. No auto-discovery, sidecar, inline waiver, cascade, include, network reference, interpolation, or ambient override exists. Absent detectors use the three locked defaults; a present unique nonempty list is the complete enabled set.

Each configuration and linked waiver is an independent strict-UTF-8-without-BOM YAML control file with a fixed inclusive **1,048,576-byte (1 MiB)** original-encoded-byte limit. Each must be a readable, stable, non-symlink regular file whose name ends in exact lowercase `.yml`. The core loader establishes and preserves trustworthy type, identity, size, and change metadata; reads exactly the eligible byte count; probes for one extra byte; rejects BOM; and revalidates before and after fixture selection. Stable oversized, missing, unreadable, nonregular, outward/inward/broken/indeterminate symlink, grown, shrunk, replaced, encoding-invalid, malformed, or raced control input produces no partial result and maps to exit `2`. D014 remains the separate 8 MiB selected-fixture contract.

Java-only acquisition supports only a filesystem provider that supplies
secure relative no-follow traversal and opening, trustworthy non-null identity,
and stable type, size, and change observations. An absent, inconsistent, or
indeterminate capability fails as incomplete input, with no weaker path-based
or adapter-specific fallback.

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
with exit `2` and no partial result.

Within the supported threat model, controls never enter the fixture set:

- Direct nomination of either stable control path or the same file object, including a hard-link alias, is invalid.
- Direct failure takes precedence if the same control is also contained by a directory nomination.
- A nomination symlink targeting a control remains a symlink error and is not followed.
- A transitive control path or object encountered under a nominated directory, including `paths: ["."]`, is excluded deterministically before selected-set finalization.
- Indeterminate path/object comparison, inability to establish non-aliasing, capability failure, stable or observable replacement, or another observed classification race is incomplete input rather than an exclusion or scan.
- The existing zero-selected-supported-files error runs after control exclusion and ordinary suffix filtering.
- Neither control reaches D014 fixture loading, strict fixture decoding, detectors, findings, fingerprints, waiver association as a finding, or reports.

This documented exclusion defines fixture eligibility and is not a skipped unknown input or silent incomplete scan. Core implements filesystem configuration location, stable control loading/revalidation, real root/path resolution, control identity and exclusion, parser integration, detector-set resolution, selected-fixture loading, detector execution from that exact set, explicit-date waiver evaluation, semantic-report creation, and separate direct projection of that exact report to canonical bytes. The CLI implements caller-channel transport, exact invocation coordination, descriptor-backed process channels, and class-name final-exit application.

Stable or observable missing, unreadable, symlinked, nonregular, removed,
replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte,
type-mismatched, identity-mismatched, identity-indeterminate,
capability-indeterminate, aliased-control, or zero-selected input still fails
completely, maps to exit `2`, and yields no partial result. The three fully restored event
families are outside support; every stable, observable, or indeterminate case
retains the D003/D009/D017 wrong-green boundary.

## Nominated input boundary

Scanning is limited to explicitly nominated repository-relative paths for fixtures, mocks, examples, and test resources. It is local-first and offline. Production-data access, Git-history scanning, archive scanning, and binary scanning are excluded.

D017 locks the nominated path representation, directory traversal, exact lowercase extension behavior, symlink behavior, control exclusions, and no-auto-discovery rule. Core implements runtime configuration location/resolution, stable control loading, identity/exclusion, parser integration, immutable resolved selection, direct detector/waiver/semantic-report composition from that exact result, and separate projection of that report to canonical bytes; the CLI implements transport and class-name final-exit application.

## Supported text formats

Selected input must be strict UTF-8 and use one of these supported extensions:

```text
.json .yaml .yml .xml .properties .csv .txt .http .sql
```

Selection, scan results, and output ordering are deterministic. D013 defines canonical finding order as normalized repository-relative `/` path, line, column, detector ID, then fingerprint; the bounded pre-waiver model implements that comparison. This ordering statement adds no renderer behavior beyond the separately selected report contracts.

## Detector boundary

| Detector category | Conceptual detector ID | Default | Required exclusion or validation |
| --- | --- | --- | --- |
| Email | `email` | enabled | reserved/example domains are excluded |
| Payment card | `payment_card` | enabled | Luhn is required; synthetic-test values are excluded |
| IBAN | `iban` | enabled | mod-97 is required |
| Public IPv4 | `public_ipv4` | opt-in | private, reserved, and documentation ranges are excluded |
| French phone | `fr_phone` | opt-in locale pack | locale is limited to France |

These are stable public conceptual identifiers only. They define no implementation class, registry, serialized JSON object, or additional grammar. Under D013, every first-GA finding has sole severity `error`; this inventory still defines no detailed range lists or accuracy guarantees. Names, addresses, birth dates, fuzzy free text, ML/NLP/LLM analysis, custom regular expressions or detector plugins, and secret scanning are outside first GA.

The internal email, payment-card, IBAN, public-IPv4, and French-phone evaluators implement only their bounded candidate grammars and required exclusion, validation, or offline-classification rules. The explicit single-fixture orchestrator remains their only detector-to-finding bridge; the batch primitive only delegates to that bridge and aggregates its safe findings. Neither utility is a runtime registry client, default-policy or locale-pack activation layer, configuration resolver, or complete scanner pipeline.

## Semantic public start coordinates

D013 defines these first-GA semantic public start coordinates:

- `line` and `column` are positive one-based integers identifying only the candidate start.
- CRLF is one line break; LF and lone CR are each one line break.
- `column` counts Unicode code points from the start of the logical line, with the first code point at column 1.
- Internal detector UTF-16 start/end offsets remain implementation-local transient inputs to the bounded coordinate conversion; they are not public coordinates and are not fingerprint inputs directly.
- First GA exposes no end line, end column, candidate length, match length, byte offset, UTF-16 offset, snippet, or range object.
- Malformed or impossible internal offsets are tool errors; they must never be repaired, skipped, clamped, or converted into a clean result.

The bounded core factory implements these semantic coordinates without defining JSON properties, serialized types, report objects, or SARIF locations. The explicit single-fixture orchestrator connects caller-selected candidate evaluation to that factory, the batch primitive aggregates only those already-safe results, and the nominated facade composes complete selection/loading with that batch boundary for caller-supplied detector IDs. None constitutes configuration-resolved or complete scanning or invokes the canonical report model.

## Waiver validation and evaluation boundary

D015 locks this contract. Core implements `ExactFingerprintWaiverEvaluator.evaluate(List<SafeFinding>, List<ExactFingerprintWaiver>, LocalDate)` as a separate bounded domain/evaluation primitive over caller-supplied safe values and one explicit reference date, the report facades directly compose nominated evaluation into the canonical semantic report and its D016 canonical JSON bytes, the D018 resolver constructs the complete canonical immutable waiver list from the optional linked control, and the configuration-resolved facade applies that exact list to resolved findings with the caller-supplied date. Core also implements the direct D019 canonical text renderer over an already complete safe report and the configuration-resolved composition of that report into exact D019 bytes. The CLI's single-instant UTC derivation, format-aware no-I/O outcome planner, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, strict version source, branch-specific ambient inputs, descriptor-backed channels, and class-name final-exit application are implemented, but no nominated canonical-text or SARIF composition exists. D022 selected SARIF mapping without implementing it; subsequent bounded core work implements the direct renderer. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation, and GA readiness remain deferred or unimplemented.

The expiry is a canonical, zone-free ISO calendar date. UTC applies only to deriving the single run-level reference date from the instant captured once at run start.

Its lexical form is exactly ten ASCII characters in `YYYY-MM-DD`: a four-digit proleptic-Gregorian year, two-digit month, and two-digit day that form a valid calendar date; it contains no time, offset, locale, or zone. The waiver is active when the run-level reference date is less than or equal to the expiry date, including equality; it is expired when the reference date is later than the expiry date.

Exactly one run-level reference date is supplied explicitly to core and reused for the complete evaluation; production orchestration captures one instant once at run start and derives that date in UTC. System-default timezone interpretation, adapter-specific reinterpretation, repeated wall-clock reads, sleep-based tests, and current-time-sensitive assertions are forbidden; future tests inject the reference date deterministically.

Matching is exact and case-sensitive over the complete D013 `fgfp1:` prefix plus 64 lowercase hexadecimal characters. With no matching waiver, the finding remains unwaived and contributes to exit `1` after a complete scan. With exactly one active matching waiver, the finding remains visible and changes only waiver state and failure contribution; it does not contribute to failure. With exactly one expired matching waiver, the finding remains visible as expired and contributes to exit `1` after a complete scan.

Every duplicate waiver fingerprint is invalid, including duplicates with identical metadata. Duplicate handling is order-independent; first-wins and last-wins behavior is forbidden. An otherwise valid waiver whose fingerprint matches no finding is inert. It is still validated, suppresses no finding, and creates no output entry, warning severity, warning channel, synthetic finding, or detector output.

A reason is valid only when it is non-null and contains at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. Trimming, normalization, and reason output are not authorized. Malformed or non-`fgfp1` fingerprints, null or blank reasons, malformed, impossible, or noncanonical expiry dates, duplicate fingerprints, null fields, and structurally incomplete domain values are invalid waiver input.

All supplied waiver-domain values are validated before any waiver is applied or finding is evaluated. Any invalid waiver input is invalid configuration or tool error, maps to exit `2`, and returns no evaluated or partial result; it cannot be skipped, partially applied, warned past, combined with partial findings, downgraded to clean, or resolved by first-wins or last-wins order.

Every finding is preserved. Waiver evaluation does not rewrite severity, category message, fingerprint, semantic coordinates, or canonical finding order. Reason, expiry, waiver state, and reference time remain outside `fgfp1` inputs. Reason and expiry remain outside the per-finding output allowlist.

Waiver evaluation may receive only the safe fingerprint, reason-policy metadata needed to validate nonblank presence, parsed expiry metadata, and the explicit run-level reference date. It never receives or derives from raw or normalized matches, snippets, neighboring content, candidate lengths, parsed detector values, fixture content, or absolute paths, and unknown or invalid handling never scans fixture content or becomes a second detector. Diagnostics must not echo reason text, private identifiers, secrets, raw values, snippets, expiry source text, absolute paths, or sensitive causes.

The bounded evaluator validates the findings list, waiver list, explicit reference date, every member, and all duplicate fingerprints before any association or evaluated-finding construction. Invalid input yields no result; repeated equal findings are preserved; valid unmatched waivers add no output; and all successful output is naturally sorted only by the existing `SafeFinding` order and returned immutably. The Java API states are not serialized token definitions.

The direct nominated waiver facade invokes `ExplicitNominatedFixtureOrchestrator.createFindings` before `ExactFingerprintWaiverEvaluator.evaluate`, exactly once each. Selection, loading, and detector failures therefore precede evaluator validation. After successful finding creation, including an empty finding list, the existing evaluator still owns waiver-list, member, duplicate, and reference-date validation and exact diagnostics. The facade performs no prevalidation, catch, retry, translation, sorting, filtering, deduplication, copying, or transformation; no failure becomes an empty, partial, or clean result.

The direct nominated facade retains no state and adds no input-bearing surface or diagnostic. It introduces no clock, UTC derivation, configuration, parsing, default or activation policy, report, renderer, completion, exit mapping, adapter, release, publication, or readiness behavior. The separate D018 resolver implements waiver-file loading and parser integration, and `ConfigurationResolvedReportOrchestrator` consumes its exact result; the CLI implements no-I/O completion/outcome planning, caller-channel transport, branch-specific clock selection, descriptor-backed process channels, and class-name final-exit application.

D017 locks the full waiver-file grammar, linkage, discovery, and override rules. The D018 resolver implements filesystem linkage/loading and complete YAML/domain mapping with fixed safe category failures. Merged D019 selects canonical text/default-console formatting, and core implements the direct renderer over an already complete safe report plus the separate configuration-resolved text facade; no nominated text-composition is implemented. The CLI implements caller-channel transport, exact D023 invocation coordination and direct one-report/one-selected-renderer dispatch, descriptor-backed process channels, and the class-name launch path. D020 resolves failure-diagnostic/exit-`2` stderr grammar and version text. D022 resolves SARIF mapping, and D023 resolves the CLI report-format grammar. Output destinations, SARIF orchestration facades, other future arguments, and Maven formats remain deferred. D016 separately locks the report's serialized waiver-state tokens and canonical JSON grammar; those tokens do not define waiver-file serialization.

## Canonical report completion boundary

D016 locks the canonical `fixtureguard.report.v1` model and deterministic JSON grammar. Core implements `CanonicalReportV1.create(List<EvaluatedFinding>)` as a bounded semantic model over a caller-supplied, already complete, evaluated, canonically ordered list. It validates nulls and nondecreasing order, preserves exact finding references, order, waiver states, and multiplicity in one immutable defensive copy, and derives clean state on demand from Java waiver states. `schema()` returns exactly `fixtureguard.report.v1`. Core implements `CanonicalReportV1JsonRenderer.render(CanonicalReportV1)` as a bounded stateless renderer over the existing safe semantic report model and returns the exact deterministic D016 canonical UTF-8 bytes. The renderer maps Java waiver states to the exact lowercase tokens, preserves model order and multiplicity, and returns a fresh byte array ending in exactly one LF. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless D019 projection of that same safe model. Configuration-resolved semantic-report creation, its separate direct canonical-JSON- and canonical-text-byte compositions, CLI format-aware no-I/O completion/exit/payload planning, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, and class-name process behavior are implemented. Nominated canonical-text or SARIF composition, destination/file behavior, Maven format behavior, installed-command delivery, release, publication, migration, and GA readiness remain unimplemented.

Core implements `ExplicitNominatedFixtureReportOrchestrator.createReport(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated waiver-evaluation and canonical-report primitives. It invokes `ExplicitNominatedFixtureWaiverOrchestrator.evaluate` exactly once, passes the returned canonical `List<EvaluatedFinding>` unchanged to `CanonicalReportV1.create` exactly once, and returns the resulting semantic report unchanged. Delegated failures and validation precedence propagate unchanged; no report is created when either call fails, including invalid waiver input after zero findings. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, mapping, mutation, transformation, renderer invocation, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or output.

Core implements `ExplicitNominatedFixtureJsonReportOrchestrator.render(Path, List<Path>, Set<String>, List<ExactFingerprintWaiver>, LocalDate)` as a field-free caller-supplied facade over the existing nominated semantic-report and canonical JSON-renderer primitives. It invokes `ExplicitNominatedFixtureReportOrchestrator.createReport` exactly once, passes the returned `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, suppression state, renderer validation, and failure precedence propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, retry, fallback, sorting, filtering, deduplication, copying, cloning, mapping, mutation, report reconstruction, finding transformation, waiver-state reinterpretation, fingerprint recomputation, byte inspection, rewriting, re-encoding, BOM/newline handling, alternate serialization, destination handling or writes, configuration/default resolution, clock/UTC derivation, completion/report-availability orchestration, exit mapping, adapter behavior, retained state, or side-effect output.

The D018 resolver itself does not invoke the report pipeline. `ConfigurationResolvedReportOrchestrator` consumes the exact final `ResolvedFixtureSelection`, invokes the detector batch over exactly its fixtures and detector IDs, evaluates the unchanged findings against exactly its waivers and the caller-supplied date, creates the semantic report, and directly returns it without invoking a renderer. The separate configuration-resolved JSON and text facades each consume only that report and return the respective existing renderer's bytes unchanged. Resolver-stage configuration and waiver-document validation precedes detectors, so malformed and duplicate waiver documents fail before detector execution. Detector execution precedes null-date validation even for zero findings; waiver evaluation precedes report creation. Every failure yields no report or partial result.

The caller, not `CanonicalReportV1`, establishes that evaluation is complete. The model validates only the supplied list, its members, and adjacent canonical order; it performs no selection, loading, detection, waiver evaluation, completeness check, availability orchestration, serialization, or output.

The renderer consumes only that caller-supplied safe model; it does not perform selection, loading, detection, waiver evaluation, completeness checks, report-availability orchestration, destination writes, or adapter output.

A report becomes available only after complete configuration and waiver loading/validation, deterministic control exclusion, fixture selection/loading, detection, validation of every waiver-domain value, and evaluation all finish successfully. Clean and finding-bearing complete scans may produce reports. Missing or unreadable input, direct control nomination, zero selected supported files after exclusions, invalid UTF-8, escaping symlinks, oversized or raced input, indeterminate control identity, invalid configuration or waiver input, or tool or rendering failure produces no successful `fixtureguard.report.v1` report and no partial report. A truncated transport write is not a report or success; error envelopes and diagnostics are outside the report grammar.

The selected model contains exactly required non-null top-level `schema` then `findings`. It serializes no outcome or counter: an empty or active-only complete report is clean, while any `unwaived` or `expired` finding makes the complete report failing. Findings remain visible in D013 order and repeated equal findings remain repeated.

Finding members are exactly required non-null `detectorId`, `severity`, `path`, `line`, `column`, `fingerprint`, `waiverState`, and `message`, in order. Severity is `error`; serialized waiver-state tokens are `unwaived`, `active`, and `expired`. Unknown fields, nulls, metadata, re-sorting, and deduplication are forbidden.

Canonical bytes are compact UTF-8 without BOM or insignificant whitespace, preserve exact member and array order, apply the D016 escaping, Unicode, and shortest-positive-integer rules, forbid duplicate keys and nulls, and end in exactly one LF. The normative grammar is [the canonical report v1 reference](report-schema-v1.md).

Merged D019 projects that same complete safe model through the fixed-header, one-finding-per-line grammar in [the canonical text v1 reference](text-report-v1.md). Its first line is `fixtureguard.text.v1 outcome=clean` or `fixtureguard.text.v1 outcome=failing`; the following fixed-label finding lines preserve exact D013 order and multiplicity. Path values retain their D013 semantic identity, order, and fingerprint inputs, while canonical text applies the reference's closed twelve-scalar bidirectional formatting control inventory; D016 JSON remains unchanged. Core implements the direct renderer of an already complete safe report and the configuration-resolved facade that returns that renderer's exact bytes. The no-I/O CLI planner carries those exact canonical text bytes as the planned stdout payload for a complete exit-`0` or exit-`1` check, and the separate caller-channel transport consumes that outcome unchanged.

Except for D020's failed success-output transport case, every exit-`2` condition above yields no successful or partial report text. D020 is adopted merged authority through PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`. Successful `fixtureprivacylint version` uses `fixtureguard.version.v1`. D020 requires successful version or complete-check bytes to be pre-rendered before exactly one combined stdout write/flush attempt. A write or flush failure becomes exit `2` with `tool-failure`; observed stdout may be any prefix, including zero or the full bytes, and full bytes followed by exit `2` are not success. There is no retry, rollback, rewrite, second write, or channel switch; the CLI then attempts exactly one `tool-failure` stderr diagnostic under the diagnostic-transport rule. Every other exit `2` keeps stdout empty and attempts exactly one complete `fixtureguard.diagnostic.v1` line. This narrowly revises D019's transport-failure/no-partial clause; D019 canonical grammar and bytes remain unchanged, and the revision is effective. Its categories are closed to `malformed-usage`, `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, `no-supported-input`, and `tool-failure`. An optional path uses only a safely established D017-root-relative coordinate; unresolved, unsafe, raw-argument-derived, pre-root, root-wide, and malformed-Unicode paths are omitted. Diagnostic/exit-`2` stderr grammar and version text are selected authority.

D020 itself supplied no implementation. Subsequent bounded work implements the format-aware no-I/O outcome planner, caller-channel transport, exact D023 invocation coordinator and direct renderer dispatch, strict version source, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application above, but no nominated text- or SARIF-composition facade. D022 later selected SARIF mapping without implementing it; subsequent bounded core work implements the direct renderer. D023 selected the format grammar without runtime implementation; subsequent bounded CLI work implements its parser and direct dispatch. Destination/file writes, SARIF orchestration facades, other future arguments, Maven formats, installed-command delivery, release, publication, migration, external validation, and readiness evidence remain absent.

## Complete-scan requirement

A scan is complete only when every selected supported input has been safely processed. Each condition below is an error, never a clean result:

- missing configured paths;
- zero selected supported files;
- invalid UTF-8;
- unreadable files;
- escaping symlinks;
- unsupported oversized inputs;
- invalid waiver input; and
- any incomplete scan.

For D018 control acquisition, “incomplete” includes every stable or observable
failure and every unavailable, inconsistent, or indeterminate required provider
capability. The deliberately coordinated, fully restored same-user
substitutions defined above are outside the supported first-GA threat model;
they are not a clean-result exception for any condition FixturePrivacyLint observes.

Core selection implements the D014 size boundary for nominated supported files, and the explicit nominated facade completes every selection/loading step before batch detector delegation. The direct nominated waiver facade then preserves that complete-finding boundary before waiver evaluation, the report facade creates the semantic report only after the unchanged evaluation succeeds, and the JSON-report facade invokes the renderer only after report creation succeeds. Separately, the configuration-resolved facade performs one resolved selection, one batch detector operation, one waiver evaluation with the caller-supplied date, and one semantic-report creation in that order. Every resolver, selection, or detector failure prevents waiver evaluation and report creation; every evaluator or report-model failure returns no report. Its JSON and text facades each invoke only that complete operation and then the respective renderer; every earlier failure therefore also prevents rendering and yields no bytes. The canonical text renderer, implemented configuration-resolved text facade, no-I/O CLI outcome planner, caller-channel transport, and class-name default-console path preserve that same gate; a future nominated composition facade must preserve it as well. Unsupported or partially processed input cannot be silently skipped.

Focused configuration-resolved text tests compare exact facade bytes with the
explicit semantic-report-plus-text-renderer operation for clean, waiver-state,
detector-activation, order/multiplicity, and Unicode paths; require repeated
calls to remain deterministic and return independent fresh arrays; and compare
configuration/control/selection/loading/waiver/date failures with the semantic
report facade. Privacy and behavioral tests check unchanged fixed diagnostics,
causes, and suppression state, no bytes or partial text after failure, silence,
no retained data, and byte-for-byte composition equivalence. Retained reflection
and bytecode checks cover facade API/state shape and forbidden ambient
dependencies; the exact private call-shape bytecode test was retired under D040.
These tests preserve the D009 complete-scan gate and do not expand D018's
supported threat boundary.

After a complete scan, no active finding maps to CLI exit `0`; an unsuppressed or expired-waiver finding maps to exit `1`. In the canonical report, that complete outcome is derived from `waiverState`: empty and active-only arrays are clean, while `unwaived` or `expired` is failing. Every condition that prevents completion, including waiver-domain validation failure before application, maps to exit `2` and yields no report, even if other inputs produced findings. The bounded evaluator returns no evaluated or partial findings for invalid caller-supplied domain input; the implemented configuration-resolved pipeline, CLI mapping and planning, and D021 Maven adapter preserve that complete-scan boundary.

Issue #59 is closed as superseded and not planned. Issue #64 replaces it under
merged D018 authority. The preserved Issue #59 stash remains untouched and is
neither inspected nor reused.

## Match-data boundary

Raw or normalized matched values exist only transiently inside detector evaluation. The internal email, payment-card, IBAN, public-IPv4, and French-phone evaluators release only primitive numeric start/end offsets, which remain internal and are not public coordinates. The bounded core factory uses the start offset transiently to derive semantic line and column directly over the original string; the UTF-16 offset itself is not a direct `fgfp1` input and is not retained. The batch layer receives only `LoadedFixture` references, an explicit detector set, and safe delegated findings; it does not inspect fixture content, fixture paths, candidates, offsets, or parsed values and retains no input or result state. The nominated facade passes the selector's `List<LoadedFixture>` and caller-supplied detector set directly to that batch layer, returns its safe result unchanged, and retains no input-bearing state. The configuration-resolved facade likewise passes only the exact resolved loaded-fixture list and detector set to that batch boundary. The separate waiver evaluator receives only `SafeFinding` references, validated waiver fingerprints with parsed expiries, and the explicit reference date; it exposes only the eight-field evaluated-finding allowlist and retains no fixture or content-bearing state. Selection, findings, errors, reports, fingerprints, waivers, and adapters receive no matched value, normalized value, parsed detector value, input reference, length, neighboring content, or snippet.

The direct nominated waiver facade passes only the existing immutable safe-finding list between the nominated and waiver boundaries and returns only the existing immutable eight-field evaluated result. The report facade passes that evaluated list unchanged into `CanonicalReportV1.create` and returns the semantic report unchanged. The JSON-report facade passes that report unchanged to `CanonicalReportV1JsonRenderer.render` and directly returns the renderer's fresh canonical bytes unchanged. The configuration-resolved semantic-report facade passes the resolver's exact fixture, detector, and waiver values through the same safe detector/evaluator/model boundaries, retains no state, recomputes no fingerprint, transforms no finding, invokes no renderer, and emits no output. Its JSON and text facades each receive only that exact safe report, pass it unchanged to the respective renderer, directly return the fresh bytes, and likewise retain no state or input-bearing exception. These facades retain no root, nomination, detector, fixture, content, candidate, finding, waiver, date, report, byte array, exception, or result state and perform no destination write or side-effect output.

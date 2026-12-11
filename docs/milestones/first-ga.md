# First-GA milestone

Project-wide mutable implementation, recovery, validation, blocker, release, and
readiness facts are recorded only in the non-authoritative
[current-status summary](../current-status.md). The gates and cut line below
remain normative and do not derive authority from that summary.

This document is the normative product cut line for the planned first generally available FixturePrivacyLint / P038 release. It records intended scope; it is not a claim of implementation, GA readiness, release or publication, commercial validation, client validation, or large-corpus validation.

**D040 P2 A6.5 implementation cut:** D040 retires only nonessential A6.3 private-form prescriptions and A6.5 supplementary explicit build-workflow attestation/SHA-512 sidecars as future policy. This A6.5 candidate updates local release tooling and directly coupled checks and guidance; it does not qualify or advance a release state. First-GA scope, scanner guarantees, D028/D030's two complete independent source stages, D024/D025's two byte-identical public-candidate builds, Central-required checksums and PGP signing, SHA-256 identities, automatic immutable-release attestation verified after GitHub publication, D024 conditional publication retry and Human/audit gates remain. The current D024 state is recorded only in the [current-status summary](../current-status.md); it advances only when separately authorized, genuine release-stage evidence satisfies the applicable gates.

## Included

### Inputs and scan behavior

- Explicitly nominated repository-relative fixture, mock, example, and test-resource paths.
- Deterministic scanning with strict UTF-8 decoding.
- Supported text extensions: `.json`, `.yaml`, `.yml`, `.xml`, `.properties`, `.csv`, `.txt`, `.http`, and `.sql`.
- Wrong-green prevention: a missing configured path, zero selected supported files, invalid UTF-8, an unreadable file, an escaping symlink, unsupported oversized input, or any incomplete scan is an error rather than a clean result.

### Supported input-size contract

The first-GA maximum is **8,388,608 bytes (8 MiB)**. The limit applies independently to each selected supported regular file and is measured over that file's original encoded bytes. An encoded size less than or equal to 8,388,608 bytes is size-eligible; an encoded size greater than 8,388,608 bytes is unsupported oversized input.

The threshold is fixed and non-configurable in first GA, with no CLI, Maven, YAML, environment-variable, system-property, per-path, or per-detector override. Core selection rejects before complete decoding and detector evaluation whenever trustworthy size can safely be established; growth, shrinkage, replacement, or inability to establish or preserve trustworthy file identity and encoded size through loading is incomplete input or tool error.

Unsupported oversized input fails the whole scan and maps to CLI exit `2` or D021's cause-free `MojoFailureException`; it cannot be skipped, warned past, truncated, streamed around, partially decoded or evaluated, returned as partial success, or downgraded to a clean result. First-GA diagnostics may expose only D020's mapped fixed public token and include a path only when the exact D017-root-relative rule permits it; otherwise the path is omitted. They must not expose the observed file size, content, snippets, absolute paths, credentials, sensitive causes, or raw arguments.

D014 locks this contract. Selection must enforce the per-file encoded-byte
boundary in every supported loading route: match the opened channel to the
trusted eligible size before decoding, expose exactly that many bytes to the
strict UTF-8 decoder, check for an additional raw byte without decoding it, and
reverify regular-file identity and encoded size after decoding. A trustworthy
stable oversized file is `UNSUPPORTED_OVERSIZED_INPUT`; growth, shrinkage,
replacement, or indeterminate or mismatched identity or size is
`INCOMPLETE_IO`. Every semantic-report and adapter projection delegates to this
selection/loading boundary unchanged.

### Configuration and waiver control inputs

D017 durably locks exact versioned semantic YAML contracts. The contracts are in the [configuration v1 reference](../reference/configuration-v1.md) and [waiver-file v1 reference](../reference/waiver-file-v1.md). Configuration identity is `fixtureguard.config.v1` with exact keys `schema`, `paths`, optional `detectors`, and optional `waiverFile`; waiver identity is `fixtureguard.waivers.v1` with exact root keys `schema` and `waivers` and exact entry members `fingerprint`, `reason`, and `expiry`.

The explicit configuration's canonical real parent is the repository root. There is no auto-discovery or ambient override. Absent `detectors` selects `email`, `payment_card`, and `iban`; a present nonempty unique list is the full enabled set and may contain the two opt-in IDs. Optional `waiverFile` links one root-relative lowercase `.yml` control file; absence means an empty waiver list and no lookup.

Each configuration and linked waiver independently has a fixed inclusive **1,048,576-byte (1 MiB)** original-encoded-byte limit. Both must be readable, stable, non-symlink regular lowercase `.yml` files decoded as strict UTF-8 without BOM. Oversized, missing, unreadable, nonregular, outward/inward/broken/indeterminate symlink, grown, shrunk, replaced, malformed, or raced control input maps to CLI exit `2` or D021's corresponding cause-free Maven exception with no partial result. The observed size and input-bearing parser data are never diagnostic data. D014's separate 8 MiB selected-fixture boundary is unchanged.

Inside D018's supported threat model, both documents are controls, never fixtures. Direct nomination of either stable path or object is invalid; a transitive encounter through a nominated directory, including `paths: ["."]`, is excluded deterministically before the selected fixture set is finalized. Indeterminate or raced identity fails as incomplete input. The existing zero-selected-supported-files error applies after exclusion. Inside that boundary, no control reaches fixture loading, detectors, findings, fingerprints, waiver association as a finding, or reports.

D017 and merged D018 select complete encoded-`byte[]` control parsing and one
explicit-configuration-path resolution boundary. Resolution derives the
canonical real-parent root, performs capability-gated Java-only stable
no-follow acquisition for the configuration and optional waiver, integrates
complete parsing, resolves the detector set, reserves and revalidates control
identities around fixture selection, and returns one immutable complete result
containing only detector IDs, waiver-domain values, and selected loaded
fixtures.

The selected `ConfigurationResolvedReportOrchestrator.createReport(Path,
LocalDate)` contract is a field-free facade over that exact resolved selection,
the loaded-fixture detector batch, exact-fingerprint waiver evaluation, and the
semantic-report primitives. It resolves once, invokes the detector batch once
over exactly the resolved fixtures and detector IDs, evaluates the unchanged
findings once against exactly the resolved waivers and caller-supplied date,
creates the semantic report once, and directly returns it. It consumes only the
one final `ResolvedFixtureSelection`, with no resolver bypass, nomination
reconstruction, alternate selection, control reacquisition, or an
identity/state-losing phase. Resolver-stage failures precede detector
execution; null-date validation follows successful detector execution even for
zero findings; every failure yields no report or partial result.

The separate configuration-resolved JSON and text contracts each invoke that
semantic-report operation exactly once, pass its exact `CanonicalReportV1`
unchanged to the selected D016 or D019 renderer exactly once, and return the
fresh canonical bytes unchanged. They add no prevalidation, recovery,
lower-level selection, reconstruction, transformation, byte rewriting,
alternate serialization, ambient input, destination handling, adapter
behavior, retained state, logging, or side-effect output.

D019 selects canonical text v1 and the default complete-result console
projection; D021 selects the Maven `check` goal runtime and message-payload
contract; D022 selects the direct SARIF mapping; and D023 selects CLI report
format grammar. Those selections do not alter D014 loading or D018 acquisition
and do not settle any unselected destination, installed-command, publication,
or readiness behavior.

### D018 control-acquisition threat boundary

Merged D018 selects the precisely bounded threat-model revision for first GA without changing the D017 grammars, limits, path/linkage rules, control isolation inside the supported threat model, or complete-failure posture for every stable, observable, or capability-indeterminate condition.

FixturePrivacyLint will not promise integrity against a deliberately coordinating same-user/local writer capable of transiently changing repository state and fully restoring it between observations. Exactly three event families are outside first-GA support: (1) a fully restored terminal directory-entry substitution at a control or fixture-candidate name with another regular object, including a hard-link alias; and (2) the same fully restored terminal substitution with a FIFO, socket, device, directory, symbolic link, or other nonregular object. The third excluded family is a deliberately coordinated in-place mutation of the same regular-file object: transient bytes affect acquisition or classification, then the original bytes and every required Java-observable identity, size, and change value are fully restored before the next observation. In either terminal substitution family, the substitute exists only between observations and the original entry is restored before the next observation. Persistent or otherwise observable edits, rewrites, replacements, growth, shrinkage, aliases, special-file entries, and in-place mutations are not excluded.

Stable or observable missing, unreadable, symlinked, nonregular, removed, replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte, type-mismatched, identity-mismatched, identity-indeterminate, capability-indeterminate, aliased-control, or zero-selected input still fails completely, maps to CLI exit `2` or D021's corresponding cause-free Maven exception, and yields no partial result. A stable or observable in-place mutation, or one for which identity, size, change state, or required capability is indeterminate, remains incomplete input with the same CLI/Maven failure split and no partial result. The Java-only implementation requires sufficient secure relative-directory and stable non-null file-identity capability for both controls and fails closed when that capability is absent or indeterminate; there is no ordinary-path, weaker provider, adapter, or plugin fallback.

Native bounded acquisition is technically viable but rejected for first GA because its schedule, platform, CI, packaging, signing, vulnerability-response, and support burdens are disproportionate to FixturePrivacyLint's bounded local accidental-data-checking scope. Trusted capability is rejected on technical hard gates because no concrete trustworthy non-native provider or trust root supplies the required opened-object type and identity, bounded special-file acquisition, lifecycle, and CLI/Maven parity guarantees. Java-only distribution and D011's native-binary exclusion remain unchanged.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims
neither safety nor vulnerability and changes no D014 selector contract. Any
fixture-handle migration remains conditional on later deterministic evidence
against the exact selector and a separately authorized change. Issue #59 is
superseded by Issue #64; its preserved stash is outside this milestone and must
remain untouched. Higher-layer report or adapter contracts cannot change D014
loading or D018 acquisition.

### Detector inventory and defaults

- Email detection (`email`) is enabled by default and excludes reserved/example domains.
- Payment-card detection (`payment_card`) is enabled by default, requires Luhn, and excludes synthetic-test values.
- IBAN detection (`iban`) is enabled by default and requires mod-97.
- Public IPv4 detection (`public_ipv4`) is opt-in and excludes private, reserved, and documentation ranges.
- French phone detection (`fr_phone`) is an opt-in locale pack.

### Waivers and output

- Exact-fingerprint waivers with a mandatory nonblank reason and canonical ISO expiry.
- The expiry is a canonical, zone-free ISO calendar date. UTC applies only to deriving the single run-level reference date from the instant captured once at run start.
- Its lexical form is exactly ten ASCII characters in `YYYY-MM-DD`: a four-digit proleptic-Gregorian year, two-digit month, and two-digit day that form a valid calendar date; it contains no time, offset, locale, or zone.
- The waiver is active when the run-level reference date is less than or equal to the expiry date, including equality; it is expired when the reference date is later than the expiry date.
- Exactly one run-level reference date is supplied explicitly to core and reused for the complete evaluation; production orchestration captures one instant once at run start and derives that date in UTC.
- System-default timezone interpretation, adapter-specific reinterpretation, repeated wall-clock reads, sleep-based tests, and current-time-sensitive assertions are forbidden; tests inject the reference date deterministically.
- Matching is exact and case-sensitive over the complete D013 `fgfp1:` prefix plus 64 lowercase hexadecimal characters.
- With no matching waiver, the finding remains unwaived, contributes to CLI exit `1`, and under D021 remains failing and causes the cause-free findings `MojoFailureException` after the complete D019 log. With exactly one active matching waiver, the finding remains visible and changes only waiver state and failure contribution; it does not contribute to failure. With exactly one expired matching waiver, the finding remains visible as expired, contributes to CLI exit `1`, and has the same D021 failing lifecycle.
- Every duplicate waiver fingerprint is invalid, including duplicates with identical metadata. Duplicate handling is order-independent; first-wins and last-wins behavior is forbidden.
- An otherwise valid waiver whose fingerprint matches no finding is inert. It is still validated, suppresses no finding, and creates no output entry, warning severity, warning channel, synthetic finding, or detector output.
- A reason is valid only when it is non-null and contains at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. Trimming, normalization, and reason output are not authorized.
- Malformed or non-`fgfp1` fingerprints, null or blank reasons, malformed, impossible, or noncanonical expiry dates, duplicate fingerprints, null fields, and structurally incomplete domain values are invalid waiver input.
- All supplied waiver-domain values are validated before any waiver is applied or finding is evaluated. Any invalid waiver input is invalid configuration or tool error, maps to CLI exit `2` or D021's corresponding cause-free Maven failure or execution exception, and returns no evaluated or partial result; it cannot be skipped, partially applied, warned past, combined with partial findings, downgraded to clean, or resolved by first-wins or last-wins order.
- Every finding is preserved. Waiver evaluation does not rewrite severity, category message, fingerprint, semantic coordinates, or canonical finding order.
- Reason, expiry, waiver state, and reference time remain outside `fgfp1` inputs. Reason and expiry remain outside the per-finding output allowlist.
- Waiver evaluation may receive only the safe fingerprint, reason-policy metadata needed to validate nonblank presence, parsed expiry metadata, and the explicit run-level reference date; it never receives fixture content, raw or normalized matches, snippets, neighboring content, candidate lengths, parsed detector values, or absolute paths. Unknown or invalid handling never scans fixture content or becomes a second detector.
- Diagnostics must not echo reason text, private identifiers, secrets, raw values, snippets, expiry source text, absolute paths, or sensitive causes.
- Immutable, deterministically sorted evaluated findings exposing only detector ID, severity, repository-relative path, line, column, safe fingerprint, waiver state, and a category-only message.

D015 locks this contract. Core owns bounded caller-supplied waiver domain
validation, evaluated findings, exact-fingerprint evaluation, and the nominated
and configuration-resolved compositions that consume those domain values. D017
separately locks the complete waiver-file grammar, `waiverFile` linkage,
complete encoded-byte parsing boundary, and no-auto-discovery and no-override
rules; parser type names, categories, and library choices are not compatibility
terms. D016 locks the serialized report waiver-state tokens without changing
the waiver-file grammar.

Merged D019 selects canonical text and default-console formatting, D020 selects
failure-diagnostic/exit-`2` stderr grammar and version text, D021 selects Maven
`check` parameter, lifecycle, and output-payload mapping, D022 selects the exact
active, unwaived, and expired SARIF mapping, and D023 selects CLI report-format
grammar. The CLI owns no-I/O outcome planning, exact invocation classification,
selected-renderer dispatch, and transport; the Maven adapter owns D021's
single-instant UTC-date and D019 projection boundary. Neither adapter may
duplicate or reinterpret core waiver or report semantics.

### Canonical report v1

D016 locks the canonical `fixtureguard.report.v1` semantic model and
deterministic JSON grammar. `CanonicalReportV1.create(List<EvaluatedFinding>)`
accepts one caller-supplied, already complete, evaluated, canonically ordered
list; validates nulls and nondecreasing order; preserves exact finding
references, order, waiver states, and multiplicity in one immutable defensive
copy; and derives clean state from waiver states. `schema()` returns exactly
`fixtureguard.report.v1`. `CanonicalReportV1JsonRenderer.render` is the bounded
stateless projection to exact D016 canonical UTF-8 bytes, maps the exact
lowercase waiver-state tokens, preserves model order and multiplicity, and
returns a fresh array ending in exactly one LF. The D019 text renderer is a
separate bounded stateless projection of that same safe model.

The selected `ExplicitNominatedFixtureReportOrchestrator.createReport`
contract is a field-free caller-supplied facade over nominated waiver
evaluation and canonical report creation. It invokes evaluation exactly once,
passes the returned canonical `List<EvaluatedFinding>` unchanged to
`CanonicalReportV1.create` exactly once, and directly returns that report.
Delegated failures and validation precedence propagate unchanged, including
invalid waiver input after zero findings; no report is created when either
operation fails. The facade adds no prevalidation, recovery, sorting,
filtering, deduplication, mapping, transformation, rendering, ambient input,
adapter behavior, retained state, or output.

The selected `ExplicitNominatedFixtureJsonReportOrchestrator.render` contract
invokes that semantic-report facade exactly once, passes its exact
`CanonicalReportV1` unchanged to the D016 renderer exactly once, and directly
returns the renderer's fresh canonical bytes unchanged. Report-creation failure
prevents renderer invocation and renderer failure yields no bytes. The facade
adds no prevalidation, recovery, report or finding transformation, byte
inspection or rewriting, alternate serialization, destination handling,
ambient input, adapter behavior, retained state, or side-effect output.

The D018 resolver does not invoke the report pipeline. The separate
configuration-resolved semantic-report facade consumes its exact final result,
invokes the resolved detectors, evaluates the resolved waivers with the
caller-supplied date, and returns the report without invoking a renderer. The
separate JSON and text facades each consume only that exact report and return
the corresponding renderer's canonical bytes unchanged.

- A report exists only after selection, loading, detection, complete waiver validation, and evaluation finish successfully. Incomplete input, invalid configuration or waiver input, and tool or rendering failure yield no successful or partial report.
- The top-level object contains exactly required non-null `schema` then `findings`. `schema` is exactly `fixtureguard.report.v1`; `findings` is the canonical evaluated-finding array and is `[]` for an empty complete report. Unknown fields are forbidden.
- No outcome or counter is serialized. Empty and active-only reports are clean; any `unwaived` or `expired` finding makes the complete report failing. Repeated equal findings remain repeated.
- Finding members are exactly required non-null `detectorId`, `severity`, `path`, `line`, `column`, `fingerprint`, `waiverState`, and `message`, in that order. Serialized waiver-state tokens are exactly `unwaived`, `active`, and `expired`; severity is exactly `error`.
- Canonical bytes are compact UTF-8 without BOM or insignificant whitespace, preserve D013 array order, use exact member order and escaping rules, end in exactly one LF, forbid duplicate keys and null, and are independent of locale, timezone, environment, filesystem reads, platform line separators, and source iteration order.
- Tool/version/time, roots, configuration and nominated paths, counts, exit code, host, environment, invocation, and other metadata are excluded. The report contains no raw or normalized match, snippet, fixture content, candidate length, parsed detector data, absolute path, waiver reason, expiry metadata, reference time, secret, private identifier, sensitive cause, or reconstructable derivative.
- Every selected D016 JSON, D019 text, and D022 SARIF projection consumes the same safe core model without re-sorting or adding private data. D022 selects the closed SARIF mapping and privacy omissions. D023 CLI dispatch passes the report directly to one selected renderer, its transport performs no composition or rendering, and D021 Maven behavior remains D019 text only.
- Any semantic field, token, type, requiredness, null/unknown policy, member/array order, encoding, escaping, whitespace, BOM, or final-newline change requires a new visible report identity and dedicated decision PR.

The normative human-readable grammar and safe empty and mixed-state examples are in [the canonical report v1 reference](../reference/report-schema-v1.md). Those examples establish no configuration, waiver-file, CLI, Maven, text, or SARIF grammar.

### Canonical text v1 and default console projection

Merged D019 selects the exact fixed-header, one-finding-per-line grammar in [the canonical text v1 reference](../reference/text-report-v1.md). The header is exactly `fixtureguard.text.v1 outcome=clean` for an empty or active-only complete report and `fixtureguard.text.v1 outcome=failing` when any unwaived or expired finding is present. Every following fixed-label line represents one visible finding in unchanged D013 order and multiplicity.

Canonical text is deterministic UTF-8 with the exact quoting, escaping, Unicode, LF, and final-newline rules in that reference. Its closed twelve-scalar bidirectional formatting control inventory is U+061C, U+200E, U+200F, U+202A through U+202E, and U+2066 through U+2069; the grammar emits exact lowercase hexadecimal `\u` forms rather than direct UTF-8 for those scalars, so they cannot act directly on the human-facing line. It derives only from the existing safe `CanonicalReportV1`, adds no count or summary beyond the header outcome, and remains independent of locale, timezone, environment, terminal or TTY state, width, color, platform separators, filesystem reads, clocks, and services. This text-only rule changes neither D013 path identity/order/fingerprints nor D016 JSON.

The D019 renderer is the bounded stateless projection of one already complete
safe report to these exact canonical bytes. The separate
configuration-resolved text composition passes the exact report through that
renderer once and returns its bytes unchanged. A complete exit-`0` or exit-`1`
class-name CLI check writes those bytes unchanged to stdout by default. An
exit-`2` condition yields no successful or partial report text.

D020 is adopted merged authority through PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`. Successful `fixtureprivacylint version` uses `fixtureguard.version.v1`. D020 requires successful version or complete-check bytes to be pre-rendered before exactly one combined stdout write/flush attempt. A write or flush failure becomes exit `2` with `tool-failure`; observed stdout may be any prefix, including zero or the full bytes, and full bytes followed by exit `2` are not success. There is no retry, rollback, rewrite, second write, or channel switch; the CLI then attempts exactly one `tool-failure` stderr diagnostic under the diagnostic-transport rule. Every other exit-`2` outcome keeps stdout empty and attempts exactly one complete `fixtureguard.diagnostic.v1` stderr line. This narrowly revises D019's transport-failure/no-partial clause; D019 canonical grammar and bytes remain unchanged, and the revision is effective. Its closed categories are `malformed-usage`, `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, `no-supported-input`, and `tool-failure`. Its optional path is only a safely established D017-root-relative coordinate; unresolved, unsafe, raw-argument-derived, and pre-root paths are omitted. Diagnostic/exit-`2` stderr grammar plus version text are selected authority.

D019 requires one shared stateless quoted-string encoding behavior without
changing canonical text or D016 JSON bytes. D020 allocates artifact-version,
diagnostic, safe-path, error-mapping, outcome-planning, transport, and process
boundaries to the CLI while keeping the D021 Maven adapter independent of the
CLI. Both adapters must preserve the same safe D019/D020 payload semantics.
D020 establishes authority rather than implementation, validation, release, or
readiness evidence.

### Maven `check` goal

D021 selects the sole first-GA Maven goal and its exact public contract in [the Maven plugin reference](../reference/maven-plugin.md). `check` is a thread-safe aggregator with default phase `verify`, requires a Maven project, requires no dependency resolution, and forks no lifecycle. It performs no reactor-project iteration, per-module duplicate scan, discovery, network, or hosted operation.

Supported lifecycle use declares exactly one local FixturePrivacyLint execution in the included top-level reactor-entry aggregator's own `build/plugins`, with exactly goal `check`, phase `verify`, and execution-level `<inherited>false</inherited>`. The reactor aggregator and a parent POM are separate roles: the declaring aggregator may also parent the children, but need not, and execution-level non-inheritance affects children only through POM inheritance. The supported effective build contains one FixturePrivacyLint execution in the declaring aggregator and none in another selected project. A child-only or other root-excluded lifecycle invocation executes FixturePrivacyLint zero times and produces no FixturePrivacyLint result; it is never a clean FixturePrivacyLint result.

Supported direct use supplies exactly one direct `check` goal against exactly one entry POM selected through the working directory or `-f`, without a lifecycle phase that activates a bound FixturePrivacyLint execution. That entry POM may be the top-level aggregator or one non-root project. Project-list modifiers, repeated or mixed direct goals, non-root or multiple lifecycle bindings, child redeclarations, plugin-level or descriptor-only inheritance controls, and runtime/session suppression remain unsupported. The execution ID and configuration filename shown in examples are illustrative. The execution configuration may be omitted when the existing `-Dfixtureprivacylint.config=...` property supplies the required value.

Its sole required parameter is `config` with user property `fixtureprivacylint.config`, supplied explicitly through plugin XML or `-Dfixtureprivacylint.config=...`. Missing, null, empty, or blank input becomes `invalid-configuration` before core execution. An absolute path passes unchanged; a relative path resolves exactly once against the executing Maven project's based directory and then passes unchanged. There is no default filename, auto-discovery, alternate source, normalization, canonicalization, `toRealPath`, mapping-time filesystem access, Maven-session-root substitution, or process-working-directory fallback. The adapter acquires one UTC clock per execution and preserves the existing core-owned single-instant UTC-date semantics.

The plugin depends only on core, never CLI. Core remains sole owner of configuration resolution, selection, detection, safe findings, fingerprints, waivers, canonical reports, ordering, and renderers. For a complete result, the adapter validates the D019 strict-UTF-8/final-LF frame and invokes Maven `Log.info` exactly once per canonical line, in order, with only the logical LF removed. Maven owns process framing; FixturePrivacyLint contracts the message payloads only. Clean returns after the complete text. Unwaived or expired findings log the complete report and then throw cause-free `MojoFailureException("FixtureGuard findings detected.")`; active waivers remain visible and non-failing.

Incomplete or error outcomes never return normally and never log clean or partial report text. The safe D020 diagnostic line without its final LF is the exception message. `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, and `no-supported-input` map to cause-free `MojoFailureException`; `tool-failure` maps to cause-free `MojoExecutionException`. `malformed-usage` is not a Maven outcome. The adapter emits no plugin-owned error log and does not catch fatal JVM `Error`.

The D021 decision and this milestone supply authority rather than completion
evidence. Satisfaction of the goal, metadata, focused-test, Invoker-matrix, and
reactor-verification requirements belongs only in the
[current-status summary](../current-status.md).

### Safe finding identity

D013 resolves and locks the first-GA semantic coordinates, sole severity, category messages, canonical finding order, and `fgfp1` fingerprint contract.
Core owns safe-finding construction, coordinate conversion, canonical ordering,
fingerprints, waiver evaluation, semantic reports, and renderer primitives. The
CLI and Maven adapters consume those exact safe core values under D019-D023 and
must not duplicate, reinterpret, or enrich them. D022 selects SARIF over the
same safe model.

- `line` and `column` are positive one-based integers identifying only the candidate start.
- CRLF is one line break; LF and lone CR are each one line break.
- `column` counts Unicode code points from the start of the logical line, with the first code point at column 1.
- Internal detector UTF-16 start/end offsets remain implementation-local transient inputs to the bounded coordinate conversion; they are not public coordinates and are not fingerprint inputs directly.
- First GA exposes no end line, end column, candidate length, match length, byte offset, UTF-16 offset, snippet, or range object.
- Malformed or impossible internal offsets are tool errors; they must never be repaired, skipped, clamped, or converted into a clean result.
- The sole first-GA severity value is `error`, with no per-detector, per-path, configuration, CLI, or Maven override. Active waiver state does not rewrite severity; unsuppressed and expired-waiver findings contribute to CLI exit `1` and under D021 remain failing and cause the cause-free findings `MojoFailureException` after the complete D019 log.

The exact ASCII category messages are:

| Detector ID | Message |
| --- | --- |
| `email` | `Potential email candidate` |
| `payment_card` | `Potential payment-card candidate` |
| `iban` | `Potential IBAN candidate` |
| `public_ipv4` | `Potential public-IPv4 candidate` |
| `fr_phone` | `Potential French-phone candidate` |

Canonical finding order is normalized repository-relative `/` path using Java `String.compareTo`, then line, column, detector ID using Java `String.compareTo`, and fingerprint string using Java `String.compareTo`. Waiver state, severity, and message do not affect ordering.

A first-GA fingerprint is exactly `fgfp1:` followed by 64 lowercase hexadecimal SHA-256 characters. Its only semantic identity inputs are detector ID, normalized repository-relative path, line, and column using the D013 canonical byte encoding. It is deliberately independent of matched value and length.

### Delivery direction

- First-GA publication of the package-stage shaded CLI JAR through GitHub Releases at shared first-public version `1.0.0`.
- First-GA publication of the Maven plugin and its parent/core dependency closure through Central at that same version.
- Java 21 and a Maven Wrapper pinned to Maven 3.9.x.
- A private-during-development posture, a separate human visibility/privacy audit before public visibility, and an Apache-2.0 local core.

D024's authoritative release contract selects shared first-public version `1.0.0`,
Central-first publication, exact channel inventories, fail-closed visibility,
identity, signing, provenance, and recovery gates, no first-GA SBOM, and no
installed-command requirement. Credential-free repository-local candidate
assembly is evidence only and cannot advance that state machine. Current D024
state is recorded only in the [current-status summary](../current-status.md).

## Explicitly excluded

The following are outside first GA:

- detect-all-PII, compliance, and anonymisation claims;
- names, addresses, birth dates, and fuzzy free text;
- ML, NLP, and LLM techniques;
- custom regular expressions and detector plugins;
- secret scanning;
- production-data access;
- database masking;
- synthetic-data generation;
- Git-history, archive, and binary scanning;
- Gradle and a GitHub Action;
- hosted services;
- native binaries;
- Docker;
- IDE plugins; and
- paid enforcement.

No backend, hosted analysis, accounts, billing, telemetry, uploads, dashboard, centralized policy, or raw private-data retention is part of the product posture.

## Public boundary required for first GA

The exact D023 public CLI forms, format values, exits, renderer projections, and D020 transport relationship are in [the CLI contract](../reference/cli.md), and the selected Maven goal, parameter, D019-only line payload, and lifecycle mappings are in [the Maven plugin contract](../reference/maven-plugin.md). The exact external control grammars are the [configuration v1 reference](../reference/configuration-v1.md) and [waiver-file v1 reference](../reference/waiver-file-v1.md). The scan-completeness boundary is locked in [the scan contract](../reference/scan-contract.md). Findings, waivers, and renderers share [the public contracts](../reference/public-contracts.md), canonical text v1 is specified in [its dedicated reference](../reference/text-report-v1.md), and [the privacy and fingerprint contract](../reference/privacy-and-fingerprints.md) constrains every implementation and artifact.

## Contract ownership and unselected scope

D013-D023 and their linked reference documents own the selected safe-finding,
loading, waiver, report, configuration, threat-boundary, text, diagnostic, Maven,
SARIF, and CLI-format contracts. Their implementation and validation
satisfaction state belongs only in the
[current-status summary](../current-status.md). Canonical JSON examples settle
only D016 report grammar, canonical text examples settle only D019 text grammar,
and SARIF examples settle only D022 mapping grammar; D023 selects which existing
projection a valid CLI check requests.

No first-GA behavior is selected for output destinations or file writes,
nominated or configuration-resolved SARIF facades, Maven report-format
selection, additional CLI arguments, launch scripts, or installed-command
delivery. Adding any such behavior requires a dedicated decision change; it
cannot be inferred from an example, an implementation, local validation, or
this milestone's readiness evidence.

## First-GA repository-local readiness checklist

This authority set is only a prerequisite. A future first-GA candidate requires
all of this repository-local evidence. The bullets define required evidence;
their satisfaction state belongs only in the non-authoritative
[current-status summary](../current-status.md).

- Positive fixtures per detector.
- Negative fixtures per detector.
- Boundary fixtures per detector.
- Reserved-value fixtures per detector.
- Malformed fixtures per detector.
- A golden corpus using only synthetic, public, or sanitized data.
- Path selection and exclusion tests.
- Configuration and waiver parser acceptance/rejection, 1 MiB boundary, stable-read, direct-control-nomination, transitive-control-exclusion, identity-race, and zero-after-exclusion tests.
- Wrong-green tests covering every incomplete-scan error.
- Waiver tests covering active, expired, invalid, and unknown-fingerprint behavior.
- Public-coordinate tests covering CRLF, LF, lone CR, supplementary Unicode columns, and invalid internal offsets.
- Exact severity and category-message mapping tests.
- Byte-level `fgfp1` vectors, determinism, allowed-input sensitivity, same-location value-independence, invalid-format, and leakage tests.
- Canonical-text renderer tests cover exact empty, active-only, unwaived, expired, mixed, repeated-equal, escaping, Unicode, LF/final-newline bytes; each exact lowercase escape and absence of direct UTF-8 for U+061C, U+200E, U+200F, U+202A through U+202E, and U+2066 through U+2069; representative unlisted boundary-scalar direct emission; invalid-surrogate atomic failure; fresh arrays; model order/multiplicity; D016 parity; and privacy/no-output behavior.
- Deterministic-report tests across the remaining renderers and adapter projections, including SARIF, default-console byte parity, and exit-`2` no-report-text vectors.
- Raw-value leakage checks across reports, logs, errors, and test failure messages.
- Class-name CLI exit-code tests cover `0`, `1`, and `2`.
- Caller-supplied `fixtureguard.version.v1` validation/rendering tests cover exact bytes, fresh arrays, accepted/rejected token classes, artifact-version absence/invalidity, ambient-metadata independence, and fixed safe failure without retaining the rejected value.
- Bounded `fixtureguard.diagnostic.v1` tests cover all nine categories, both exact byte forms, fresh arrays, every 23+5 mapping and path disposition, D017-root-relative lexical inclusion/omission, exact shared D019 escaping/Unicode, malformed-surrogate omission, category-only factories, and leakage boundaries.
- Class-name runnable CLI integration tests cover channel silence, malformed argument shapes, branch precedence, suppression of replaced `System.out`/`System.err` `PrintStream` objects through descriptor-backed channels, final process-exit application, strict artifact-version resource integration, branch-specific working-directory/clock acquisition, and exact subprocess bytes.
- Package-stage `java -jar` integration tests cover executable shaded-JAR and exact `Main-Class` metadata.
- Installed-launcher integration tests are not applicable to first GA under
  D024 and are non-blocking unless a later decision selects installed-command
  delivery.
- `RuntimeOutputTransport` tests cover version/check success, planned exit `2`, zero-through-full stdout and stderr failure prefixes, flush failure after full bytes, exact write/flush counts and order, no retry/fallback/close/inspection/mutation/retention, checked and unchecked failures, and ambient/`System` independence.
- Focused Mojo and Maven Invoker tests for the D021 goal metadata; direct root and sole non-root entry-POM invocations; parent and non-parent reactor topologies; execution-level inheritance and effective-build shape; included-root serial and parallel lifecycle count `1`; root-excluded lifecycle count `0` and no result; unsupported project-list, repeated, mixed, non-root, multiple, plugin-level, descriptor-only, and runtime-suppression shapes; XML/property input; relative/absolute path identity; UTC clock; exact D019 log payloads and order; clean/finding/error lifecycle mapping; cause-free exception class/message; no partial report; fatal propagation; privacy; wrong-green behavior; and absence of CLI or process-output dependencies. The complete Maven 3.9.16 Invoker matrix runs through normal reactor `verify`.
- Packaged shaded-JAR reproducibility, archive, dependency-closure, metadata, and runtime tests.
- Documentation/config/report-schema consistency checks.
- Full Maven verification.
- `scripts/privacy-check.sh` passes.
- `scripts/docs-check.sh` passes.
- `scripts/first-ga-local-readiness.sh` passes.

<!-- fixtureguard.first-ga-local-readiness.static-evidence.v1=complete -->

The repository-local runner executes the documentation, privacy, Maven-reactor,
package, and cleanliness prerequisites in a fixed fail-closed order. The static
marker above is a localized machine-readable gate input, not a project-wide
status ledger. The runner returns the fixed local-only
`fixtureguard.local-readiness.v1 outcome=local-prerequisites-complete` result
only on an exact clean head after every fixed prerequisite succeeds. D024 makes
installed-command delivery unnecessary for first GA. Current pass results
belong only in the [current-status summary](../current-status.md) and remain
execution evidence rather than authority or durable completion claims.

Repository-local verification is not GA readiness, release, publication, migration, external validation, commercial validation, client validation, or large-corpus validation. Compilation by itself is not completion evidence.

## D025 audited public release-source topology

D025 supersedes only D024's assumption that `AlloysP/fixtureguard` itself must
become the public source and GitHub Release repository. The selected permanent
repository roles are:

- `AlloysP/fixtureguard` is the private development repository and authority
  history. At the D025 adoption cut line, its Issues #136 and #139
  visibility/privacy evidence was `INDETERMINATE`; no audit or evidence from
  another repository can convert its audit to `PASS`, authorize its visibility
  change, or make its hosted history a public release input.
- `AlloysP/fixtureprivacylint` is the selected public release-source
  repository. It is the hosted repository created as a new empty hosted state
  named `AlloysP/fixtureguard-release` under separate human authorization,
  which D053 renames in place before release. It must receive only a deterministic allowlisted
  source export, pass its own complete human visibility/privacy audit, and
  become the sole public source, tag, GitHub Release, immutable-release,
  attestation, source-link, and Central SCM identity for first GA.

The release repository must not be a fork, mirror, transfer, or Git-history
copy. No `.git` history, issue, pull request, comment, review, attachment,
Actions history, tag, release, project, wiki, package, deployment, environment,
or other hosted record may migrate from the private development repository.
The release-source export must fail on an unallowlisted path, ambiguous source state,
wrong remote, imported or hidden ref, source-tree mismatch, provenance
mismatch, dual-repository drift, or same-version mismatch. It must contain the
complete corresponding Apache-2.0 source, applicable notices and attribution,
build inputs, and user documentation needed for independent review and a clean
build without access to the private repository.

The exact public release-repository commit is the sole D024 public source
commit for both the GitHub CLI artifacts and the Central parent/core/plugin
closure. The exact tag, GitHub Release, automatic immutable-release attestation (generated only on publication),
release assets, source links, and Central SCM metadata must identify that
repository and commit. A private development SHA may be retained only as
privacy-reviewed structural provenance; it is not an alternative public build
source or a substitute for the public commit.

D024's complete audit, public-capability, immutable-release, post-publication automatic-attestation verification,
Central-first publication, reproducibility, signing, checksum, partial-
publication recovery, burned-version, public-verification, and final human
GA-review gates remain fail closed. `VISIBILITY_AUDIT_PASSED` and
`PUBLIC_CAPABILITY_VERIFIED` apply only to the exact release repository state.
`CANDIDATE_FROZEN` must be built and reproduced from the exact public
release-repository commit. Missing, unavailable, stale, contradictory,
inferred, or private-development evidence cannot satisfy those states.

Once public, release-repository history is append-only. No force-push,
history replacement, tag reuse, public source replacement, or same-version
rebuild is permitted. A later export or hosted-state change requires the
specified deterministic checks and the applicable complete audit or recheck
before another irreversible transition.

This authority change itself creates no repository, export, workflow, branch,
tag, release, setting, credential, signature, attestation, Central deployment,
publication, or GA state. D028 below adopts exact Issue #149 Candidate 1 as the
mandatory release-source export and provenance contract; neither decision can
advance a D024/D025 release gate merely by being adopted. Current satisfaction
state belongs only in the [current-status summary](../current-status.md).
Repository creation, export acceptance, privacy-risk acceptance, visibility,
settings, credentials, signing, publication, and any audit `PASS` or GA
declaration remain human controlled.

The following first-GA evidence is additionally required:

- `AlloysP/fixtureguard-release` is created as a new empty private hosted
  state under separate human authorization, without imported history or
  hosted records. D053 renames that same hosted repository in place to
  `AlloysP/fixtureprivacylint` before release and does not impose this
  requirement again.
- A D028-compliant deterministic allowlisted exporter and privacy-safe
  provenance implementation proves that the release-source tree is complete
  and independently buildable without private-repository access.
- The exact release-source tree, license, notices, attribution, build
  inputs, and user documentation pass review.
- A complete human visibility/privacy audit passes for the exact release
  repository hosted state, including empty or disabled surfaces and final
  reconciliation.
- Public-capability evidence proves the exact release repository
  visibility and prospective immutable-release capability; automatic release-attestation
  creation and verification occur only after GitHub publication.
- The exact public commit, tag, GitHub Release, assets and post-publication automatic release attestation,
  source links, and Central SCM metadata all identify the same release
  repository and exact public commit, and the private development repository
  remains outside the public release identity.

Earlier D024 wording in this milestone that refers generically to "the
repository" is historical authority and, for release topology only, now means
the selected release repository under D025. D025 left the D024 product,
runtime, two-channel, trust, recovery, and human-control boundaries unchanged;
D026 below now narrowly supersedes only D025's Issue #152 genuine-depth-one
recovery/provenance premise.

## D026 incident-specific recovery-signing trust root

D026 adopts one narrow authority change for the blocked Issue #152 recovery
path. When the prior authenticating repository object is unavailable in the
required genuine depth-one representation, a later recovery may use an
incident-specific, human-controlled asymmetric recovery-signing root whose
trusted public-key identity is independently anchored outside the mutable
recovery candidate. Candidate-contained signatures, hashes, digests, keys,
fingerprints, verifiers, Git relationships, and guard expectations cannot
establish or replace that identity. Mutable branches, pull requests, issues,
comments, labels, and similar hosted metadata remain non-authoritative.

That recovery root is distinct from D024/D025 release/publication signing and
credentials and confers no release or publication capability. Missing,
unavailable, contradictory, ambiguous, unauthenticated, substituted, or
indeterminate evidence fails closed. D026 selects no algorithm, signature
format, key lifecycle, storage, credential workflow, verifier, hosted service,
or signing procedure and authorizes no key, secret, credential, or signing
operation.

D026's own adoption boundary is independent human review of one exact frozen
candidate HEAD, tree, three-path diff and modes, and complete structural
evidence, followed only by an exact-head-guarded manual GitHub Squash and
merge. Any candidate identity change invalidates approval. Merge-commit,
rebase-merge, auto-merge, candidate substitution, and mutable hosted metadata
as trust are unsupported. The coupled guard and CI validate structure only;
their internal consistency provides no authentication of adoption or incident
recovery.

The D026 adoption event established decision authority only. Old Stage A had
completed through PR #154 and merge commit
`efb3529b02076f713799081d95f0e665cc2df327`; D027 below later selected the
remaining recovery-authorization and trusted-verifier contract. At the D026
adoption-era cut line, Issue #152 was open and blocked, its incident state was
unrepaired and unreconciled, `SHOULD_NOT_CREATE` was the exact one-byte regular
file at the locked base, `.github/workflows/ci.yml` was unchanged, old Stage B
and Stage C were unauthorized under D026, and Issue #149 follow-ons were
blocked. Those historical facts do not override D027's later authority.
Current lifecycle and reconciliation state belongs only in the
[current-status summary](../current-status.md).

All other D024/D025 version, compatibility, repository-topology, Central-first,
release-trust/signing/credential, reproducibility, immutability, partial-
publication recovery, burned-version, evidence-separation, product/privacy,
and human-control rules remain unchanged. At the D026 adoption-era cut line,
recovery-candidate signing, verification, incident repair, audit `PASS`,
release, publication, readiness, migration, external validation, and GA were
unestablished.

## D027 Issue #152 recovery authorization and trusted-verifier contract

D027 adopts the concrete mechanism beneath D026's independently anchored
incident-specific recovery root. The selected primitive is JDK 21 JCA pure
`Ed25519`, with no prehash or context variant. The public key uses canonical
DER SubjectPublicKeyInfo/Java X.509 encoding, and its sole trusted identity is
lowercase SHA-256 over those exact canonical bytes. Signatures are exactly 64
bytes and their external form is exactly 128 lowercase hexadecimal characters.

D027 selects exactly three strict external canonical records:
`fixtureguard.recovery.anchor.v1`,
`fixtureguard.recovery.authorization.v1`, and
`fixtureguard.recovery.signature.v1`. Each is an ASCII subset of strict UTF-8
with no BOM, fixed field order, LF only, exactly one final LF, no optional,
duplicate, reordered, comment, or whitespace-extra fields, and fail-closed
malformed, extra, trailing, noncanonical, or ambiguous bytes. The authorization
binds the exact merged D027 and verifier-bootstrap commits, anchored verifier
and SPKI digests, exact recovery base commit/tree and frozen candidate
HEAD/tree, the sole deletion of mode-`100644` blob
`c1b0730e0133447badcfd47fd144e254807b06e1` at `SHOULD_NOT_CREATE`, unchanged
workflow blob `6644bed27d92c05fd99bf78bce89ba4417749308`, and the exact post-squash parent
and tree.

The human operator establishes the external anchor after the trusted
verifier-bootstrap merge and before any recovery candidate exists. It is explicitly
supplied and external to every repository, worktree, pull request, issue,
Actions state, branch, candidate, and hosted-metadata surface. Its
`verifierSha256` authenticates the exact strict-UTF-8 bytes of the merged
`scripts/FirstGaRecoveryAuthorizationTool.java`; only an external verifier copy
whose exact bytes match that digest is authoritative. A candidate-selected
verifier, candidate-contained key, signature, fingerprint, digest, Git
relationship, guard expectation, or mutable hosted token cannot authenticate
the root.

The human-controlled external PKCS#12 keystore uses exact alias
`fixtureguard-issue-152-recovery-v1`. Certificate metadata is storage-only;
the anchored SPKI digest is the sole trusted public-key identity. The
passphrase is interactive only and never appears in a repository, command-line
argument, environment variable, system property, Actions secret or variable,
hosted metadata, log, diagnostic, or test vector. The key is single-incident,
single-candidate, and separate from every D024/D025 Central PGP, GitHub
attestation, tagging, release, publication, repository-setting, readiness,
audit, or GA credential; it confers none of those capabilities.

D027 recovery and reconciliation satisfaction state is recorded only in the
[current-status summary](../current-status.md). The normative verification
boundary below remains unchanged; recovery authentication never derives from
status or CI.

### Structural verification boundary

Structural verification distinguishes explicit non-shallow full history, genuine
depth-one pull-request merge, and post-squash representations. The signed base,
raw parent order and count, frozen candidate, and tree identities must match.
Missing parent objects in genuine depth one authenticate nothing; mixed or
retained-object shallow state, wrong topology, unavailable probes, index or
worktree drift, or contradictory, ambiguous, substituted, or indeterminate
evidence fails closed. Any candidate identity change invalidates the one
authorization and signature and requires new complete validation and external
signing.

The D027 guard is structural only. It binds exact base
`efb3529b02076f713799081d95f0e665cc2df327`, parent
`9288bb712385147d967589e2d980a00f76fe42c5`, tree
`088fb28f8fd64625afb475a62b1a50c735f06d7e`, the exact three-path decision
scope, unchanged incident and workflow objects, explicit full-history state,
and genuine-depth-one/post-squash topology while retaining all D026/D018 and
historical protections. D027 adoption is not authenticated and the incident is
not repaired by candidate self-consistency or green CI. Adoption still requires
independent human review of the exact frozen candidate and exact-head-guarded
manual GitHub Squash and merge; merge-commit, rebase-merge, auto-merge, and
candidate substitution remain unsupported.

## D028 deterministic release-source export and provenance contract

D028 adopts exact Issue #149 Candidate 1 as D025's deterministic
release-source export and privacy-safe provenance refinement. A later explicit
human authorization alone nominates one exact private source commit; D028
nominates none. The selected contract consists of all of these inseparable
requirements:

- `fixtureguard.release.export-manifest.v1` is a closed, versioned,
  duplicate-free inventory of exact canonical repository-relative UTF-8 paths
  and exact modes, sorted by unsigned UTF-8 path bytes. Only regular
  `100644` and `100755` entries are permitted. Empty, absolute, unsafe,
  colliding, wildcard, directory, symlink, nonregular, other-mode, generated,
  and unallowlisted entries fail closed. No wildcard, recursive discovery,
  ambient lookup, or convenience rule may silently enlarge the export.
- Its canonical strict-ASCII bytes begin with exact identity line
  `fixtureguard.release.export-manifest.v1`, followed by one exact
  `<mode>\t<lowercase-hex-UTF8-path>` record per entry. Every line, including
  the final line, has one LF. There is no BOM, CR, blank line, comment,
  whitespace variation, uppercase hex, or extra field. The lowercase 64-hex
  SHA-256 of those exact bytes is the manifest digest.
- Both exports preserve every approved source file's exact bytes and exact
  `100644` or `100755` mode without newline, encoding, Unicode, timestamp,
  ownership, permission, archive, keyword, or other normalization.
- `fixtureguard.release.export-tree.v1` is strict ASCII beginning with its
  exact identity line, followed in manifest path order by
  `<mode>\t<lowercase-hex-UTF8-path>\t<byte-length-decimal>\t<lowercase-sha256-of-exact-file-bytes>`.
  Every line, including the final line, has one LF. Length is canonical
  unsigned decimal and each digest is lowercase 64-hex SHA-256 of exact file
  bytes. The lowercase 64-hex SHA-256 of the complete canonical value is the
  exported-tree digest; timestamps, owners, host paths, Git object names, and
  other host or repository metadata are excluded.
- One acceptance attempt creates two fresh, empty, independently isolated
  staging roots from the same approved source commit and manifest. Neither is
  reused, updated, copied from the other, or target-dependent. Their complete
  inventories, paths, modes, lengths, bytes, file digests, canonical tree
  values, and exported-tree digests must be identical.
- Each fresh stage independently passes complete source/licensing checks:
  complete corresponding source, the Apache-2.0 license, every applicable
  notice and attribution, every required build input, user documentation, and
  no material omission. Each stage independently passes its own clean-build
  checks without access to or dependency on the private repository. Failure of
  either staging export, completeness check, build, or comparison blocks
  acceptance; equality cannot substitute for completeness or either clean
  build.
- The private-side `fixtureguard.release.provenance.v1` record binds the later
  approved private source commit, manifest identity and digest, accepted
  exported-tree digest, and later separately created public commit containing
  that exact tree. It cannot cure a mismatch or authenticate a self-consistent
  substitute. The private source SHA remains private absent a later explicit
  human disclosure authorization. Public provenance uses only separately
  approved public identities and digests and exposes no private path, host or
  user identity, environment value, credential, raw log, fixture or control
  content, raw or normalized match, snippet, waiver reason, sensitive cause, or
  reconstructable derivative.
- Target creation, inspection, acceptance, mutation, commit creation, and push
  remain a separate human-controlled objective after all source/staging gates.
  The public commit may be created only from an accepted staging tree after
  exact destination preflight proves the separately authorized expected clean
  state, with no imported private Git or hosted history, unexpected object,
  ref, worktree content, hidden state, or prior mutation. Its identity is then
  observed and privately bound. Disposable staging may be abandoned and
  recreated, but unexpected hosted target state is never cleaned, repaired,
  overwritten, reinterpreted, or normalized inside the export objective;
  unexpected or indeterminate state is a hard stop requiring separate
  remediation or abandonment and fresh evidence and audit.

The coupled guard retains all D024-D027/D025 provenance, privacy, recovery,
history, shallow, substitution, wrong-green, and self-integrity protections.
It also independently rejects contradictory positive D024 prepared-state and
D025 imported-private-history permission claims throughout both authority
documents, including heading-adjacent and later normalized prose, while
respecting statement boundaries, whole-token prefix collisions, and legitimate
negations.

The complete Candidate 1 expected-red contract covers wrong or mutated source
identity/state; malformed, reordered, duplicate, colliding, wildcard, or
substituted manifests; invalid entries; every byte, length, mode, content,
manifest, or tree mismatch; unequal stages; incomplete source, license, notice,
attribution, build, or documentation evidence; either failed or private-
dependent build; prohibited provenance data or binding mismatch; unexpected
target/imported-history/hidden state; and self-consistent substitution.
Unrelated errors, timeouts, setup failures, and incomplete restoration do not
count as evidence.

D028 establishes authority only. Its adoption cannot nominate a private source.
It cannot create or accept a manifest, exporter, stage, export, provenance
record, target repository, public commit, workflow, setting, visibility change,
credential, key, signature, attestation, release, publication, migration,
external validation, audit `PASS`, readiness, or GA state. Current state belongs only in
the [current-status summary](../current-status.md). Every unchanged D024/D025
gate remains fail closed, and Issue #172 is outside this decision.

## D030 staging-attempt abandonment and cleanup separation

D030 resolves D028's staging-attempt atomicity boundary without implementing
the exporter. One acceptance attempt owns both particular fresh staging roots
and all evidence derived from them. A failure, interruption, inconsistency, or
indeterminacy permanently abandons both roots and every partial result from the
attempt for acceptance; no root or result from that attempt can contribute to a
later acceptance.

Every replacement attempt must first revalidate the exact Human-approved
private source commit and exact D028 manifest, then create two newly created,
empty, disjoint, independently isolated roots. Repairing, emptying,
reinitializing, renaming over, or otherwise transforming an abandoned root does
not restore freshness. Replacement roots inherit no files, metadata, results,
evidence, or state from an abandoned attempt. D028's exact bytes and modes,
complete inventories, canonical tree identities, independent source/licensing
and clean-build checks, equality, private provenance, target preflight, and
source/verifier-independence requirements remain unchanged.

Physical deletion or cleanup is separate from acceptance and D030 authorizes
none. Cleanup success, absence, or disposal proves neither freshness nor
acceptance, provenance, audit `PASS`, release, readiness, or GA. Ambiguous,
shared, escaped, aliased, accepted, or otherwise non-provably disposable state
remains untouched. Destructive cleanup requires separate explicit Human
authorization. Accepted staging roots and evidence remain in custody until all
downstream D024-D028 obligations end and any later cleanup is separately
authorized.

D030 establishes authority only. It creates or accepts no manifest, exporter,
source nomination, staging root, export, completeness or build result,
exported-tree digest, provenance record, target repository, public commit,
workflow, setting, visibility change, credential, signature, attestation,
publication, external-validation result, audit `PASS`, readiness, or GA state.
Release-source nomination/export and the complete visibility/privacy audit
still precede candidate freeze, signing, publication, external validation,
audit `PASS`, readiness, and GA. D024 remains exactly `UNPREPARED`; D028 and
D029 remain governing, and every Human-controlled gate remains unchanged.

## D031 native-Linux trusted-host boundary for first-GA build qualification

From its lawful integration, D033 below supersedes this profile for every later
attempt; this section remains the record of D031.

D031 selects exactly one first-GA build-qualification profile,
`fixtureguard.first-ga.build-host.native-linux.v1` revision `1`, for one exact
native-Linux host. It replaces the never-qualified provisional Windows
11/WSL2 C1 direction. WSL remains development-only and supplies no
qualification evidence, fallback, migration path, or second active profile.

The normative Human FixtureGuard build-host trust owner must control an exact
approval record outside the host, repository, candidate, worktree, issue, pull
request, CI, and generated evidence. The independently verifiable record binds
the profile identity and revision, exact externally maintained host identity
and host revision, qualification purpose, one explicit validity start and
expiry, approving Human identity, and active or revoked status. One attempt
must begin and end inside that interval. Missing, inconsistent, stale, expired,
revoked, unavailable, unverifiable, ambiguous, or mismatched approval fails
closed. Material host, firmware, boot, kernel, security-policy, configuration,
or evidence drift invalidates qualification; renewal or any material revision
requires complete revalidation and a new exact external Human approval.

The approval accepts only the bounded assumption that privileged host, boot,
and kernel enforcement behaves as specified for that host revision and
interval. It is not independent hardware attestation, secure-boot verification,
proof of boot or runtime integrity, or in-host self-authentication. Compromise
or misconfiguration of that boundary can forge in-host observations, consumed
bytes, isolation claims, build behavior, and outputs; that epistemic limit is
explicit residual risk and grants no qualification credit by itself.

Every materially consumed Java, Maven, Wrapper, verifier, loader, native
executable, dynamic library, command, configuration, environment input,
certificate, trust store, isolation mechanism, or other user-space input must
be independently authenticated to its exact authoritative source and identity,
or proved absent. The profile retains authoritative Temurin checksums, detached
signatures, and signing-key identity; actual Maven Wrapper 3.3.4; pinned Maven
3.9.16; and the complete authenticated public offline dependency closure,
including dynamic providers and separate Maven Invoker repositories. Ambient
or private caches, release targets, mounted substitutes, undeclared downloads,
and incomplete closure cannot qualify.

D011's Java-only product boundary and D018's runtime threat model remain
unchanged. D024-D030 remain governing, including D028's two fresh independent
stages, independent source/licensing completeness, two authentic clean builds,
exact comparison and target/private independence; D029's v2/v3 provenance,
full/genuine-shallow distinction, self-integrity, wrong-green and
production-path parity; and D030's permanent whole-attempt abandonment,
separate cleanup, and accepted-evidence custody.

D031 approves no real host or approval record and completes none of Issues
#339, #325, or #321. It performs no host configuration, Java/Maven acquisition,
source export, staging acceptance, release-repository action, audit, publication,
readiness, or GA transition. D024 remains exactly `UNPREPARED`; successful CI
does not establish audit `PASS`, publication, release readiness, or GA, and
every Human-controlled gate remains unchanged.

## D032 canonical task-preparation tooling threat boundary

D032 selects the Precise C-A boundary for canonical task-preparation tooling.
Exactly two deliberately coordinated same-user local event families are outside
the tooling integrity promise only when fully restored before the next relevant
supported observation and otherwise undetectable: terminal-entry substitution
with another regular or nonregular object, and in-place byte modification of the
same regular-file object. The original entry or bytes and every required
observable identity, type, size, and change state must all be restored.

This is not a general race, concurrent-writer, path-reopening, output
replacement, partial-read, ownership, cleanup, observable-state, or trusted
workspace exception. Every stable, persistent, ordinary, observable,
inconsistent, unavailable, or indeterminate change remains fail closed.
Required source and request identity and exact bytes, material-fact-first
complete-envelope source admission, supported
authenticated-byte-to-consumed-byte continuity, ownership before
consumption/publication/cleanup, first-failure precedence, privacy-safe
categorical errors, no partial success, and no fallback or automatic retry
remain mandatory.

D018 remains the separate unchanged Java-product threat boundary with exactly
three excluded event families. D032 changes no product runtime, first-GA public
contract, v3 task-data/handoff/request/observation/manifest grammar, renderer,
receiver, distribution, release state, or local CEP activation. It implements
no writer, receiver, acquisition path, manifest generator, cleanup path, native
framework, migration, release action, or readiness transition.

Issue #346 remains a separate later implementation objective under its selected
C1 gate-first and minimal-writer strategy, after Human-controlled adoption of
D032. Its qualification must use synthetic or public positive and
intended-owner expected-red evidence for observable races, identity disagreement,
exact-byte mismatch, ownership failure, first-failure precedence, cleanup, and
no partial success. Stopped or protected candidates and failed observations
gain no authority or reusable credit. Issues #320, #336, #340, #348, #349,
#350, and #271 remain separately governed; no audit `PASS`, release readiness,
or GA claim is established.

## D033 Windows 11/WSL2 bounded-workstation build qualification

From its lawful integration, which also requires the Human cumulative-assurance
acceptance proposed in D033 to be accepted and recorded there and on Issue #345,
D033 replaces D031's native-Linux profile with
exactly one first-GA build-qualification profile,
`fixtureguard.first-ga.build-host.windows-wsl2.v1` revision `1`: one physical
PC on which Windows 11 stays continuously usable while the qualification
workload runs in WSL2. No other profile is active and native Linux is not a
fallback. Until then D031 remains operative.

The Human FixtureGuard build-host trust owner keeps a private, purpose-bound,
time-limited local acceptance record binding the profile, the private host
identity and revision, the purpose, the accepted-base inventory revision, the
validity interval, active or revoked status and the explicit acceptance of both
reductions. One attempt begins and ends inside one valid interval; a missing,
expired, revoked, non-matching or indeterminate record yields no credit, and
renewal or material drift requires complete revalidation and fresh acceptance.

Two assurance reductions are accepted: (A) local acceptance custody instead of
independently authenticated off-host approval, so a compromised workstation
could falsify the record undetected; and (B) a closed, versioned, Human-accepted
Windows, WSL2 and guest-OS software base instead of authenticating each included
component, so a compromised in-base component could alter inputs, execution,
isolation observations and evidence undetected. Protected project and verifier
sources, Temurin Java 21, the real Maven Wrapper 3.3.4, Maven 3.9.16, the
complete public offline dependency closure and every material input outside the
inventory still need independent authentication or demonstrated exclusion.
WSL2 isolation from Windows drives, interoperability, services, network,
private-repository and release-target state, inherited caches and executable
substitution must be shown effective by test in later #339 and #325 work.

D011, D018, D024-D030 and D040 remain governing, including two independent
D028 stages and two public-candidate builds; D029 qualification reads as D051
states. D033 accepts no real host, record or inventory and completes none of
Issues #339, #325 or #321. D024 remains exactly `UNPREPARED`, and every
Human-controlled gate remains unchanged.

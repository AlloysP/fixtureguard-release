# Canonical text report v1 grammar

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects the report format while preserving these exact D019 bytes as both the omitted-selector default and explicit `--format text` projection. It selects `--format json` and `--format sarif` only as requests for unchanged D016 and D022 bytes. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations, Maven formats, and other future arguments remain unimplemented.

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
diagnostic payload in stderr. This planning reuses the exact canonical text bytes below and performs
no I/O.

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
D022 selects the separate exact [SARIF report v1 mapping](sarif-report-v1.md)
from the same complete safe report without changing D019 text grammar or
implementing a SARIF renderer.

The D021 Maven adapter is implemented by the sole public final
`FixtureGuardCheckMojo` for goal `check`; it depends inward on core and not on
CLI. Maven Plugin Tools generates `plugin.xml` and `plugin-help.xml` metadata,
focused metadata, behavior, and privacy tests cover the adapter boundary, and
the complete real Maven 3.9.16 supported/unsupported Invoker matrix is
integrated into normal reactor `verify`.

This reference is the normative human-readable grammar for
`fixtureguard.text.v1`. Merged D019 selects canonical text v1 and the default
complete-result console projection.

Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as
the bounded stateless canonical text projection of an already complete safe
report.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

The class-name `fixtureguard-cli` process path implements the default complete
exit-`0` and exit-`1` command integration. No nominated text-composition facade
is implemented; the separate caller-channel transport above performs no report
composition or success-payload rendering.

## Normative grammar

### Availability and outcome

Canonical text exists only for a complete successful report operation. The
header outcome is derived from the complete `CanonicalReportV1`:

- `clean` means the report is empty or every finding has waiver state `active`;
- `failing` means at least one finding has waiver state `unwaived` or `expired`.

The outcome is presentation derived from the existing model. It is not a new
`CanonicalReportV1` member, does not change D016 JSON, and is not independently
supplied or stored.

Incomplete selection or loading, invalid configuration or waiver input, invalid
UTF-8, unsupported oversized or raced input, detector or waiver-evaluation
failure, invalid text-renderer input, an unpaired UTF-16 surrogate, rendering
failure, and every other exit-`2` condition yield no successful or partial
canonical text.

### Exact line grammar

The first line is exactly one of:

```text
fixtureguard.text.v1 outcome=clean
fixtureguard.text.v1 outcome=failing
```

Each finding then occupies exactly one line with this field inventory, label
spelling, and order:

```text
finding detectorId="<string>" severity="<string>" path="<string>" line=<integer> column=<integer> fingerprint="<string>" waiverState="<string>" message="<string>"
```

There is exactly one ASCII space between adjacent tokens and exactly one ASCII
equals sign between each label and value. There is no indentation, tab,
leading or trailing whitespace, blank line, finding index, count, footer, tool
version, timestamp, invocation data, or other summary.

The text identity `fixtureguard.text.v1` is visible exactly once in the header.
The fixed `fixtureguard.report.v1` model identity is deliberately not
duplicated. This text grammar defines no machine-readable schema.

### Finding fields

Every finding line contains all eight D016 fields:

| Order | Label | Text value |
| --- | --- | --- |
| 1 | `detectorId` | A double-quoted string containing one locked detector ID. |
| 2 | `severity` | The exact double-quoted string `"error"`. |
| 3 | `path` | The unchanged double-quoted D013 normalized repository-relative `/` path. |
| 4 | `line` | The positive D013 line in shortest unsigned ASCII decimal. |
| 5 | `column` | The positive D013 column in shortest unsigned ASCII decimal. |
| 6 | `fingerprint` | The double-quoted D013 `fgfp1:` fingerprint. |
| 7 | `waiverState` | Exactly `"unwaived"`, `"active"`, or `"expired"`. |
| 8 | `message` | The double-quoted D013 category-only message paired with the detector. |

Positive integers contain no leading zero, sign, fraction, decimal point, or
exponent. All string fields, including tokens whose current values are ASCII,
use the same quotation and escaping grammar below.

The detector/message pairs remain exactly:

| Detector ID | Message |
| --- | --- |
| `email` | `Potential email candidate` |
| `payment_card` | `Potential payment-card candidate` |
| `iban` | `Potential IBAN candidate` |
| `public_ipv4` | `Potential public-IPv4 candidate` |
| `fr_phone` | `Potential French-phone candidate` |

Findings are emitted in the existing D013 canonical model order: normalized
repository-relative path using Java `String.compareTo`, line, column, detector
ID using Java `String.compareTo`, then fingerprint using Java
`String.compareTo`. The text renderer does not independently sort, filter, or
deduplicate. Equal adjacent findings remain equal adjacent lines, preserving
exact multiplicity. Severity, message, and waiver state do not affect order.

Active, unwaived, and expired findings all remain visible. An active finding
does not make the complete outcome failing. An unwaived or expired finding does.

### String, path, and Unicode grammar

Every string begins and ends with ASCII quotation mark. Between those
delimiters:

- quotation mark `"` is escaped as `\"`;
- reverse solidus `\` is escaped as `\\`;
- U+0008, U+0009, U+000A, U+000C, and U+000D are escaped as `\b`, `\t`, `\n`,
  `\f`, and `\r`;
- every other U+0000 through U+001F scalar is escaped as lowercase `\u00xx`;
- every U+007F through U+009F scalar is escaped as lowercase `\u00xx`;
- U+2028 and U+2029 are escaped as lowercase `\u2028` and `\u2029`;
- U+061C is escaped as lowercase `\u061c`;
- U+200E and U+200F are escaped as lowercase `\u200e` and `\u200f`;
- U+202A through U+202E are escaped as lowercase `\u202a`, `\u202b`,
  `\u202c`, `\u202d`, and `\u202e`;
- U+2066 through U+2069 are escaped as lowercase `\u2066`, `\u2067`,
  `\u2068`, and `\u2069`;
- solidus `/` is never escaped; and
- every other Unicode scalar value is emitted directly in its shortest
  well-formed UTF-8 encoding.

The U+061C, U+200E, U+200F, U+202A through U+202E, and U+2066 through
U+2069 rules form the exact twelve-scalar bidirectional formatting control
inventory. It is closed and does not expand by Unicode property or category. No
other Unicode scalar value is escaped because of bidirectional presentation.
These scalars therefore cannot pass through as direct UTF-8 and act as
bidirectional formatting controls on a human-facing canonical line. This is not
a claim about the display behavior of ordinary right-to-left text or other
unlisted scalars.

No Unicode normalization occurs. Uppercase hexadecimal escapes, unnecessary
escapes, alternate escape spellings, and UTF-8 replacement are not canonical.
An unpaired UTF-16 surrogate is invalid and fails the complete render before
any bytes are made available; it is never replaced, skipped, or emitted as a
partial result.

The `path` value is the unchanged normalized repository-relative `/` path
already held by the safe model; its canonical text bytes follow the string
escaping grammar above. Escaping does not change path acceptance, D013 model
order, or fingerprint input, and it does not change D016 canonical JSON
grammar or bytes. Rendering does not consult the filesystem, reinterpret a
platform separator, or re-normalize the path. A literal reverse solidus within
a path component follows the `\\` rule; normalized separators remain unescaped
`/`.

### Encoding and boundaries

- Encoding is UTF-8 without a byte-order mark.
- Physical line endings are the single line-feed byte `0x0A`, never CRLF,
  lone CR, or the platform line separator.
- The header and every finding line end in exactly one LF.
- Empty reports contain only the header and its LF.
- The complete output ends in exactly one LF and contains no trailing blank
  line or other trailing byte.
- Canonical bytes depend only on the complete safe `CanonicalReportV1`.

Rendering reads no locale, timezone, environment variable, system property,
terminal or TTY state, terminal width, color capability, platform separator,
filesystem state, clock, randomness, network, or external service. It performs
no width adaptation, wrapping, paging, color/ANSI output, interaction,
progress, or logging.

### Exact complete outputs

Each fenced block below represents exactly its displayed content followed by
one LF byte. The fences are not output.

#### Empty

```text
fixtureguard.text.v1 outcome=clean
```

#### Active-only

```text
fixtureguard.text.v1 outcome=clean
finding detectorId="public_ipv4" severity="error" path="a/b.txt" line=2 column=3 fingerprint="fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403" waiverState="active" message="Potential public-IPv4 candidate"
```

#### Unwaived

```text
fixtureguard.text.v1 outcome=failing
finding detectorId="email" severity="error" path="fixtures/example.json" line=1 column=1 fingerprint="fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea" waiverState="unwaived" message="Potential email candidate"
```

#### Expired

```text
fixtureguard.text.v1 outcome=failing
finding detectorId="fr_phone" severity="error" path="fixtures/échantillon.txt" line=17 column=9 fingerprint="fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed" waiverState="expired" message="Potential French-phone candidate"
```

#### Mixed

```text
fixtureguard.text.v1 outcome=failing
finding detectorId="public_ipv4" severity="error" path="a/b.txt" line=2 column=3 fingerprint="fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403" waiverState="active" message="Potential public-IPv4 candidate"
finding detectorId="email" severity="error" path="fixtures/example.json" line=1 column=1 fingerprint="fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea" waiverState="unwaived" message="Potential email candidate"
finding detectorId="fr_phone" severity="error" path="fixtures/échantillon.txt" line=17 column=9 fingerprint="fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed" waiverState="expired" message="Potential French-phone candidate"
```

#### Repeated equal

```text
fixtureguard.text.v1 outcome=failing
finding detectorId="email" severity="error" path="fixtures/example.json" line=1 column=1 fingerprint="fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea" waiverState="unwaived" message="Potential email candidate"
finding detectorId="email" severity="error" path="fixtures/example.json" line=1 column=1 fingerprint="fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea" waiverState="unwaived" message="Potential email candidate"
```

These are the existing public synthetic D013 structural vectors and fixed
category messages. They contain no matched value, snippet, fixture/control
content, waiver reason, expiry, reference time, absolute path, credential,
private identifier, or sensitive cause. They establish no configuration,
waiver-file, destination, diagnostic, SARIF, Maven, packaging, or release
grammar.

### Default complete-result console projection

For a complete check that maps to exit `0` or exit `1`, the class-name CLI
result projection writes the canonical `fixtureguard.text.v1` byte array to
standard output exactly once, byte-for-byte unchanged. It adds no prefix,
suffix, banner, color, progress, log line, platform newline conversion, or
other result bytes. No report text is written to standard error.

Except for D020's adopted stdout transport exception below, an exit-`2`
condition emits no successful or partial `fixtureguard.text.v1` text on
standard output or standard error. D020 failure diagnostics are not report
text; their exact wording, serialization, and channel are defined in the CLI
contract. A truncated transport is not canonical text and cannot be treated as
success.

D020 is adopted merged authority through PR #79 and merge commit
`6125677524cce3942a8ce196d546500d3f6e9d76`. It requires successful version or
complete-check bytes to be pre-rendered before exactly one combined stdout
write/flush attempt. A write or flush
failure becomes exit `2` with `tool-failure`; observed stdout may be any prefix,
including zero or the full bytes, and full bytes followed by exit `2` are not
success. There is no retry, rollback, rewrite, second write, or channel switch;
the CLI then attempts exactly one `tool-failure` stderr diagnostic under the
diagnostic-transport rule. Every other exit-`2` outcome keeps stdout empty.
This narrowly revises D019's transport-failure/no-partial clause; D019
canonical grammar and bytes remain unchanged, and the revision is effective.

This default projection settles no output-destination grammar, file-write
behavior, format-selection argument, additional CLI argument, Maven behavior,
or external write contract.

### Maven `Log.info` line projection

D021 selects the first-GA Maven `check` goal projection in [the Maven plugin
reference](maven-plugin.md). For every complete clean or finding result, the
adapter renders the same complete semantic `CanonicalReportV1` through the
D019 renderer exactly once. Before any line is logged, it validates the whole
returned byte array as strict UTF-8 with exactly one final LF. It splits only at
logical LF delimiters, discards the trailing empty split element, and invokes
Maven `Log.info` exactly once for each line in unchanged order, with the LF
removed. Each message payload is exactly the corresponding D019 line.

D021 separately selects Maven's use of the same canonical text as line
payloads rather than CLI-equivalent process bytes.

This projection applies only when Maven schedules the goal under D021's
supported invocation contract. Supported lifecycle use declares one local
`verify`/`check` execution with execution-level
`<inherited>false</inherited>` in the included top-level reactor-entry
aggregator. The aggregator need not also be the children's parent;
non-inheritance affects children only through POM inheritance. Supported direct
use supplies one direct `check` goal against one entry POM selected through the
working directory or `-f`. A child-only or other root-excluded lifecycle
invocation executes FixturePrivacyLint zero times, logs no D019 payload, and produces
no FixturePrivacyLint result; Maven success in that shape is never a clean
FixturePrivacyLint result. Project-list, repeated, mixed direct-plus-bound, non-root
or multiple lifecycle-binding, child-redeclaration, plugin-level or
descriptor-only inheritance, and runtime/session-suppression shapes are outside
the supported contract.

This is message-payload parity, not process-byte parity. Maven owns prefixes,
colors, timestamps, routing, quiet filtering, and process bytes. FixturePrivacyLint
adds no banner, count, summary, progress, duplicate report, JSON, SARIF,
snippet, raw value, or extra success line.

A clean or active-only complete report logs every line and returns normally. A
complete report with any unwaived or expired finding logs every line and then
throws cause-free `MojoFailureException("FixtureGuard findings detected.")`.
Incomplete and error outcomes never return normally and never log clean or
partial D019 text. Their cause-free Maven exception uses the exact safe D020
diagnostic line without its final LF; the plugin emits no separate error log.
D020's CLI stdout transport-failure exception does not apply to Maven logging
and does not change D019 grammar or bytes.

### Privacy boundary

Canonical text contains only:

- the fixed `fixtureguard.text.v1` identity;
- the derived fixed `clean` or `failing` outcome token; and
- each finding's detector ID, severity, repository-relative path, line,
  column, safe fingerprint, waiver state, and category-only message.

It never contains or derives reconstructable data from raw or normalized
matches, snippets, fixture or control content, candidate or normalized
lengths, parsed detector data, neighboring content, absolute paths, waiver
reasons, expiry metadata or source text, reference time, credentials, secrets,
private identifiers, sensitive causes, filesystem identities, or timestamps.
Rendering does not recompute or change a fingerprint and does not turn privacy
validation into a second detector.

### Compatibility

The accepted values and exact canonical bytes under `fixtureguard.text.v1`,
including identity, outcome tokens, line grammar, field inventory and order,
quotation, escaping, Unicode handling, integer form, whitespace, ordering,
multiplicity, encoding, line endings, and final LF, are public compatibility
obligations. The default complete-result stdout channel, byte-parity rule,
no-report-text stderr rule, and exit-`2` no-success/no-partial-text rule are
also compatibility obligations.

Any incompatible change to those obligations requires a new visible text
identity and a dedicated decision PR. A clarification that changes neither
accepted values, canonical bytes, default channel/parity, nor exit-`2`
no-report behavior may retain v1. Silent reinterpretation is forbidden.

No released text renderer, CLI console contract, artifact, or known consumer
requires migration. The pre-merge repair changed the then-proposed text bytes
for the exact twelve-scalar inventory before D019 became authority; it required
no new identity or migration. D019 authorized no migration or compatibility
shim.

The canonical text renderer tests cover exact complete bytes and escaping,
malformed-Unicode fixed failures, safe-field privacy, silence, fresh arrays and
no retained state, and preservation of D016 canonical JSON. They exercise each
of the twelve exact lowercase escape mappings and the absence of each scalar's
direct UTF-8 bytes in every production-reachable string-field position. They
retain the separate U+2028/U+2029 rules and direct emission for representative
unlisted scalars at the inventory boundaries, including U+061B, U+061D,
U+200D, U+2010, U+202F, U+2060, U+2065, and U+206A. Test inputs construct the
scalars programmatically rather than placing literal bidirectional formatting
controls in names, diagnostics, or expected terminal text.

## Implementation status and deferrals

The bounded core `CanonicalTextV1StringEncoder.encodeQuoted(String)` is the
shared stateless implementation of this reference's exact quoted-string
grammar. The canonical text renderer uses it and returns fresh exact bytes from
only the supplied complete safe model. It retains no state, performs no retry,
fallback, sorting, filtering, deduplication, reconstruction, output, or ambient
read, and preserves its complete model-string preflight plus fixed
renderer-specific malformed-UTF-16 failure before bytes are returned. The separate
configuration-resolved text facade is also implemented and returns that
renderer byte array unchanged after the existing complete semantic-report
operation succeeds. No nominated canonical-text composition facade or
installed-command launcher is implemented. The class-name and packaged-JAR
default-console paths use the separate caller-channel transport, which performs
no report composition or canonical-text rendering.

Configuration-resolved text tests compare the facade's bytes with explicit
`ConfigurationResolvedReportOrchestrator` plus
`CanonicalReportV1TextRenderer` composition. They cover exact empty and mixed
D019 outputs; active-only, unwaived, expired, unmatched, and mixed waiver
states; default and explicit opt-in detector sets; D013 order and multiplicity;
quotation, direct Unicode, and every listed bidirectional-control escape through
a repository-relative path; repeated determinism; and fresh-array mutation
independence. They also prove D016 JSON remains unchanged. Delegated
configuration/control/selection/loading/waiver/date failures are compared for
the same exception type, fixed message, relative-path category, cause, and
suppression state, with no returned or partial text, stdout, or stderr. Privacy
tests check successful bytes and failures for controlled canaries, silence,
ambient-state independence, and retained-state absence without exposing those
inputs in test names or assertion messages. Retained reflection tests check
facade API/state shape, and bytecode checks reject forbidden ambient dependencies.
The exact private call-shape bytecode test was retired under D040; behavioral
tests still compare canonical bytes and delegated failure equivalence with
semantic-report-plus-renderer composition.

Shared-encoder tests cover every short and hexadecimal control escape, U+2028
and U+2029, all twelve bidirectional controls, representative direct boundary
scalars, supplementary Unicode, absence of normalization, fixed safe
malformed-Unicode failures, silence, ambient independence, and retained-state
absence. Existing canonical renderer tests remain byte-identical. The bounded
CLI diagnostic renderer consumes the same encoder only for an already validated
D017-root-relative path; this reuse changes no D019 byte, model, order,
multiplicity, fingerprint, or D016 JSON rule.

The CLI also implements artifact-version validation and fresh-byte rendering,
the strict filtered artifact-version resource source, the closed diagnostic
domain, exhaustive 23+5 safe-error mapping, lexical safe-path validation, fixed
category-only construction, the no-I/O outcome planner, caller-channel
transport, exact invocation coordinator with branch-specific inputs,
descriptor-backed process channels, and the class-name `main` with final exit
application.

D020 also selects successful `fixtureprivacylint version` identity
`fixtureguard.version.v1` and exactly one complete
`fixtureguard.diagnostic.v1` stderr attempt for every exit `2`, subject to its
diagnostic-transport rule. Every exit `2` other than the stdout transport
exception above keeps stdout empty. Its closed categories are
`malformed-usage`, `invalid-configuration`, `invalid-waiver`,
`unavailable-input`, `invalid-input`, `unsupported-input`,
`incomplete-input`, `no-supported-input`, and `tool-failure`; its optional path
is only a safely established D017-root-relative coordinate. Unresolved, unsafe,
raw-argument-derived, pre-root, root-wide, and malformed-Unicode paths are
omitted. Diagnostic/exit-`2` stderr grammar and version text are selected
authority. D020 narrowly revises only D019's transport-failure/no-partial
clause; D019 canonical grammar and bytes remain unchanged, and the revision is
effective.

`RuntimeOutputTransport` tests cover version/check success, planned exit `2`,
each observed stdout and stderr failure prefix from zero through the full bytes,
flush failure after full bytes, exact write/flush counts and order, full bytes
not being success, no retry/fallback/close/inspection/mutation/retention,
checked and unchecked failures, the one category-only `tool-failure`
diagnostic attempt, and ambient/`System` independence.

Planner tests cover the single caller-supplied clock observation, UTC boundary,
unchanged path, one exact semantic report per valid D023 check, exactly one
selected D019/D016/D022 renderer and zero unselected renderers, clean/failing
classification, safe mapped diagnostics, unexpected `tool-failure`, defensive
payload arrays, exit-`2` empty planned stdout, and no I/O.

Coordinator tests cover all exact D023 command shapes and malformed near misses,
version/check branch isolation, relative-once and absolute-unchanged path
handling, exact format/planner/transport dispatch, failure privacy and input/state
non-retention, and fatal-error propagation.

External destination handling and file writes, SARIF orchestration facades,
Maven format behavior,
installed-command delivery, live release/channel preparation, real-key signing, GitHub
Releases, publication, migration, external validation including
commercial/client and large-corpus validation, and GA readiness remain deferred
or unimplemented.
Output-destination grammar, SARIF orchestration facades, Maven formats, and
other future arguments remain deferred. D021 selects the
Maven line-payload contract, and the module implements it through the sole
public final `FixtureGuardCheckMojo`, generated `plugin.xml` and
`plugin-help.xml` metadata, focused behavior and privacy tests, and the complete
real Maven 3.9.16 supported/unsupported Invoker matrix integrated into normal
reactor `verify`. The adapter depends on core and not CLI. This evidence supplies
no publication, external-validation, or readiness claim.

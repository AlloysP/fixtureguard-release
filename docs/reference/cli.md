# CLI contract

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. The CLI implements D023 `--format sarif` through direct invocation of that renderer. Nominated and configuration-resolved SARIF facades, Maven SARIF behavior, destinations and file writes, workflows and code-scanning integration, installed-command delivery, release and publication, migration, external validation, and GA readiness remain deferred or unimplemented.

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
CLI implements the closed optional D023 `--format` grammar below by dispatching
one complete report directly to one selected renderer through unchanged D020
transport. External destinations and file writes, other future arguments,
SARIF orchestration facades, Maven format behavior, launch scripts, installed-command delivery,
live release/channel preparation, real-key signing, GitHub Releases, publication, migration,
external validation including commercial/client and large-corpus validation,
and GA readiness remain deferred or unimplemented.
D022 selects the exact first-GA mapping in [the SARIF report v1
contract](sarif-report-v1.md); it adds no CLI argument, destination, renderer,
transport, or exit behavior.

The D021 Maven adapter is implemented by the sole public final
`FixtureGuardCheckMojo` for goal `check`; it depends inward on core and not on
CLI. Maven Plugin Tools generates `plugin.xml` and `plugin-help.xml` metadata,
focused metadata, behavior, and privacy tests cover the adapter boundary, and
the complete real Maven 3.9.16 supported/unsupported Invoker matrix is
integrated into normal reactor `verify`.

This reference locks the planned first-GA command and exit surface. Merged D019 selects canonical text v1 and the default complete-result console projection. D020 is adopted merged authority through PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`; it selects the exact `fixtureprivacylint version` success line and universal exit-`2` diagnostic contract below, including one narrowly bounded revision of D019's stdout transport-failure clause. D019's canonical grammar and intended bytes do not change, and the narrow revision is effective.

Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report and separately implements configuration-resolved composition through that renderer. The CLI implements the bounded D020 diagnostic renderer, no-I/O completion/exit/payload planner, caller-`ByteChannel` transport, exact classifier with lazy branch sources, strict filtered artifact-version loader, descriptor-backed process channels, and class-name runnable launch path above. No nominated canonical-text composition facade exists.

## Commands

The selected first-GA public command forms are exactly:

```text
fixtureprivacylint check --config fixtureguard.yml
fixtureprivacylint check --config fixtureguard.yml --format text
fixtureprivacylint check --config fixtureguard.yml --format json
fixtureprivacylint check --config fixtureguard.yml --format sarif
fixtureprivacylint version
```

The public explicit filename shown by the `--config` command is `fixtureguard.yml`, and `--config` remains mandatory under the locked command shape. Merged D017 locks relative/absolute configuration-argument resolution, repository-root derivation from the resolved configuration's canonical real parent, and no default lookup or auto-discovery. The exact `fixtureguard.config.v1` document grammar is the [configuration v1 contract](configuration-v1.md); its optional `waiverFile` links one exact `fixtureguard.waivers.v1` document under the [waiver-file v1 contract](waiver-file-v1.md). Merged D019 selects the exact [canonical text v1](text-report-v1.md) and default complete-result projection.

D020 selects the version and diagnostic contracts below as adopted authority.
D021 separately selects the Maven `check` goal's parameter, lifecycle, D019
line-payload, and D020-derived exception mapping in [the Maven plugin
contract](maven-plugin.md). D022 selected SARIF mapping without implementing
it; subsequent bounded core work implements the direct renderer. The CLI
implements the exact optional D023 format grammar below and directly dispatches
one report to one selected renderer.
Output-destination grammar, file writes, other future arguments, SARIF
orchestration facades, and Maven format behavior remain deferred.

The terminal configuration and optional linked waiver names must end in exact lowercase `.yml`. Each must be a readable, stable, non-symlink regular control file. Each independently has a fixed inclusive **1,048,576-byte (1 MiB)** original-encoded-byte limit, is decoded as strict UTF-8 without BOM, and is completely validated before use. This control boundary is independent from D014's fixed 8 MiB limit for selected fixture files.

There is no CLI, Maven, environment, system-property, working-directory, configuration-directory, or default override of document values. The working directory only resolves the CLI's explicit relative config argument. D017 adds no adapter surface; D021 separately selects one required Maven `config` parameter with user property `fixtureprivacylint.config`, which supplies only the one explicit configuration location and cannot override document values.

## Report-format selection

D023 selects one optional value-bearing format selector. This section is the
normative human-readable CLI grammar. The runtime implements all four exact
check shapes and directly dispatches one complete `CanonicalReportV1` to
exactly one selected D019, D016, or D022 renderer. It adds no SARIF facade.

The accepted argument arrays after the executable are exactly:

| Argument array | Selected projection |
| --- | --- |
| `check`, `--config`, `<path>` | D019 canonical text. |
| `check`, `--config`, `<path>`, `--format`, `text` | D019 canonical text. |
| `check`, `--config`, `<path>`, `--format`, `json` | D016 canonical JSON. |
| `check`, `--config`, `<path>`, `--format`, `sarif` | D022 canonical SARIF. |
| `version` | Existing D020 version output; format selection is unavailable. |

`--config` is exact, required once, and occupies the second argument position.
Its following operand is one exact non-null, nonempty token. The token is not
trimmed or reclassified when it contains whitespace or begins with `-`; shell
tokenization is outside this contract. There is no end-of-options marker.
D017's absolute-unchanged and relative-resolved-once mapping remains exact.

`--format` is exact, optional, and may occur only once after the complete
`--config <path>` pair. When present it is followed by exactly one of the
case-sensitive lowercase ASCII values `text`, `json`, and `sarif`. Omission is
allowed and selects `text`. The CLI performs no trimming, case folding,
Unicode normalization, token splitting, aliasing, abbreviation, or ambient
interpretation. There is no short option, `--format=<value>` form, dedicated
`--text`, `--json`, or `--sarif` flag, or selector before `--config`.

The malformed matrix is closed:

| Malformed class | Required outcome |
| --- | --- |
| Null, empty, or missing argument array, command, option, operand, or required value | Exit `2`; empty stdout; one category-only D020 `malformed-usage` diagnostic attempt. |
| Missing, reordered, or duplicated `--config` pair | The same malformed-usage outcome. |
| Missing, empty, unknown, case-changed, or whitespace-changed format value | The same malformed-usage outcome. |
| `--format=<value>`, a short/alias/dedicated format flag, or format pair before configuration | The same malformed-usage outcome. |
| Repeated selectors with equal or different values, or any extra argument | The same malformed-usage outcome. |
| Any format argument or extra token on `version` | The same malformed-usage outcome. |

Complete shape and format validation precedes artifact-version,
working-directory, clock, path-parser, report, renderer, and successful-output
transport action. A malformed invocation acquires none of those
branch-specific sources or success operations and uses only D020's existing
diagnostic transport for its one `malformed-usage` attempt. Once a shape and
format token are valid, existing D017–D020 failure precedence applies without
inspection of raw argument text.

Every valid check produces the same one complete `CanonicalReportV1`. Exit `0`
or `1` is derived only from that report's clean/failing semantics and is
independent of serialization and consumer behavior. The selected renderer
receives that exact report and returns its exact fresh canonical bytes:

| Selection | Exact successful stdout bytes |
| --- | --- |
| omitted or `text` | D019 `fixtureguard.text.v1`. |
| `json` | D016 `fixtureguard.report.v1` canonical JSON. |
| `sarif` | D022 `fixtureguard.sarif.v1` canonical SARIF. |

The CLI adds no banner, summary, count, color, ANSI, whitespace, platform
newline, progress, log framing, or byte rewrite. Complete selected bytes are
available before D020's one stdout write and flush attempt. A report or
renderer failure yields ordinary exit `2` with no successful stdout. A stdout
write or flush failure may expose only the zero-through-full prefix of the
selected intended array, remains exit `2`/`tool-failure`, and is followed by
the existing one diagnostic attempt. No retry, rollback, second write, or
channel switch is added.

The option spelling, closed values, omission/default rule, position,
case/whitespace rules, duplicates/conflicts, malformed precedence,
format-to-renderer mapping, stdout channel, exact byte parity,
serialization-independent exits, and D020 transport relationship are public
compatibility obligations. A change, including addition or removal of a
format, requires a dedicated decision and compatibility review. No new CLI
identity or migration mechanism is selected.

## Version output

**Adoption status:** This section states the exact adopted D020 contract. It
specifies public bytes only; the bounded implementation status is recorded
separately above and below.

For a valid `fixtureprivacylint version` whose artifact-version value is valid, the
class-name CLI exits `0`, writes exactly this one line to standard output, and
writes nothing to standard error:

```text
fixtureguard.version.v1 artifactVersion=<version-token>
```

The displayed line is followed by exactly one LF byte `0x0A`. Angle brackets
above delimit the substituted token and are not output. The bytes are UTF-8
without BOM. There is exactly one ASCII space between the identity and label,
no quoting, tab, leading or trailing whitespace, CR, blank line, or byte after
the final LF.

The complete version line is rendered before output and follows the one
stdout write/flush attempt and transport-failure contract below. Exit `0` and
stderr silence apply only when both that write and its flush succeed.

`<version-token>` has this exact syntax:

- core is three dot-separated numeric identifiers
  `MAJOR.MINOR.PATCH`;
- each numeric identifier is `0` or an ASCII digit `1` through `9` followed by
  zero or more ASCII digits;
- core may be followed by one `-PRERELEASE`;
- `PRERELEASE` is one or more dot-separated, nonempty identifiers containing
  only ASCII `0` through `9`, `A` through `Z`, `a` through `z`, and `-`;
- a prerelease identifier containing only digits is `0` or starts with ASCII
  `1` through `9`; and
- there is no `v` prefix, `+` build metadata, empty identifier, whitespace,
  escape, or non-ASCII character.

The version value's semantic source is exactly the declared version of the
running `io.github.alloysp:fixtureprivacylint-cli` artifact. D020 prescribes no
embedding, storage, extraction, injection, resource, manifest, generated
source, or other mechanism. The class-name implementation uses the sole
Maven-filtered classpath resource `dev/fixtureguard/cli/artifact-version.txt`
with strict UTF-8 and exact token-plus-LF framing. D024 selects `1.0.0` as the
first-public token. The checked-in default build and ordinary
`fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; the explicit credential-free candidate
invocation projects exact `1.0.0` into the candidate CLI artifact and version
output without changing tracked files or refs. This is local non-live candidate
evidence only.
Locale, timezone, clock, environment, system properties, working directory,
Git state or revision, build time, host, filesystem, network, package manager,
and external services never affect the line.

Missing or syntactically invalid artifact-version data produces exit `2` with
category `tool-failure`; no `unknown`, empty, partially normalized, or ambient
fallback succeeds. Extra arguments and every malformed D007 command shape
produce exit `2` with category `malformed-usage`. D017 continues to govern the
single configuration operand and no argument is added. D023 later adds the
optional report-format pair only to valid `check`; `version` remains unchanged.

Changing only the valid artifact-version value retains
`fixtureguard.version.v1`. A change to identity, label, token syntax, semantic
source, encoding, whitespace, newline, success exit, channel, or stderr
silence is incompatible and requires a new visible identity plus a dedicated
decision. The pre-rendering, single stdout write/flush attempt,
zero-through-full failure prefix, full-bytes-still-failure result, and
following diagnostic rules below are also public transport obligations.
Silent reinterpretation is forbidden.

## Exit codes

| Code | Contract |
| --- | --- |
| `0` | The scan completed and has no active finding. |
| `1` | A complete scan has one or more unsuppressed findings or findings whose waivers have expired. |
| `2` | Configuration is invalid; usage is malformed; an input is incomplete or unreadable; or the tool fails. |

An active waiver remains visible but non-failing. An expired waiver leaves the item as a finding. Incomplete scan state is always an error and cannot be downgraded to `0` or `1`.

## Default complete-result console projection

For a complete class-name `fixtureprivacylint check`, exit `0` and exit `1` use stdout and write exactly the canonical text v1 bytes defined in [the canonical text reference](text-report-v1.md). Those bytes already contain lowercase hexadecimal escapes instead of direct UTF-8 for the reference's closed twelve-scalar bidirectional formatting control inventory; the CLI must not decode, replace, or otherwise reintroduce those controls. There is no CLI-added banner, summary, whitespace, color, ANSI sequence, progress text, log text, or platform-dependent rewrite. The first line is exactly `fixtureguard.text.v1 outcome=clean` or `fixtureguard.text.v1 outcome=failing`, followed by the canonical fixed-label finding lines in unchanged D013 order and multiplicity.

D023 preserves that paragraph for an omitted selector and explicit `--format
text`. Its `json` and `sarif` selections use exact D016 and D022 bytes under
the same stdout and semantic-exit rules; they do not alter D019 text.

D019 established that exit `2` yields no successful or partial report text and that a truncated transport is not canonical text or success. D020 defines a separate diagnostic identity and grammar below without changing canonical text or treating a diagnostic as report text. It narrowly supersedes only D019's stdout transport-failure clause: a failed one-time write or flush after complete success bytes are rendered may expose the exact bounded prefix defined below, remains exit `2`, and is followed by one diagnostic attempt. This narrow revision is effective.

Core implements the bounded stateless canonical text renderer over an already complete safe report and the separate configuration-resolved text facade over that exact report. The CLI implements the bounded caller-channel transport, exact invocation coordinator, descriptor-backed process channels, and class-name `main` with final exit application above. No nominated canonical-text composition facade is implemented.

## Universal exit-2 diagnostic behavior

**Adoption status:** This section states the exact adopted D020 contract. It
specifies public bytes and mappings only; the bounded implementation status is
recorded separately above and below.

The class-name CLI completely renders the intended successful `fixtureguard.version.v1` or D019 `fixtureguard.text.v1` UTF-8 byte array before performing output. It then performs exactly one stdout write/flush attempt. That attempt consists of one write of the complete pre-rendered array followed, only if the write returns successfully, by one flush. Neither operation is repeated. A version exit `0` or check exit `0`/`1` is successful only when both the write and flush return successfully; stderr is then empty and no diagnostic is attempted.

D023 preserves this D020 transport grammar and extends the successful check
payload choice to the exact D016, D019, or D022 array selected by the valid
format token. It adds no write, flush, retry, or channel behavior.

If that stdout write or flush fails, the final outcome is exit `2` with public
category `tool-failure` and no path. Observed stdout may contain exactly any
prefix of the intended pre-rendered array, from zero bytes through the full
array inclusive. A prefix is the first `n` intended bytes where
`0 <= n <= array length`; bytes outside the intended array are forbidden. Even
when `n` equals the full array length, the outcome remains exit `2` and those
fully observed intended bytes are not success. The CLI performs no stdout
retry, rollback, rewrite, second stdout write, or success-output channel
switch.

After the failed stdout write/flush attempt, the CLI constructs exactly one
complete category-only `tool-failure` diagnostic line and attempts that line
exactly once on stderr under the diagnostic-transport rule below. It does not
include the stdout transport exception or add a path. Only failure of that one
diagnostic transport may make the diagnostic absent or truncated; exit `2`
remains final, with no retry or channel fallback.

Every other exit-`2` outcome—including malformed usage, missing or invalid
artifact-version data, every mapped core failure, and every other tool
failure—occurs before a success-output attempt and therefore writes nothing to
stdout. It constructs exactly one complete diagnostic line and attempts that
line exactly once on stderr. It performs no second diagnostic, retry, alternate
rendering, or channel fallback.

On successful transport, complete checks preserve D019 byte-for-byte canonical
`fixtureguard.text.v1` stdout and successful versions preserve the exact
version line above. D019's canonical grammar and intended text bytes remain
unchanged. D020 narrows only D019's exit-`2`
no-success/no-partial-report-text transport clause for the failed
stdout write/flush case above; all other exit-`2` paths still emit no
`fixtureguard.text.v1`, `fixtureguard.report.v1`, or version success bytes.
Diagnostics and version lines are not reports.

### Diagnostic byte grammar

The only complete diagnostic forms are:

```text
fixtureguard.diagnostic.v1 category=<category-token>
fixtureguard.diagnostic.v1 category=<category-token> path="<encoded-path>"
```

Each form ends with exactly one LF byte `0x0A`. Angle brackets delimit
substituted values and are not output. Bytes are UTF-8 without BOM. Separators
are the exact single ASCII spaces shown. There is no tab, leading or trailing
whitespace, CR, blank line, arbitrary prose, stack trace, or additional field.

The closed public category-token inventory is exactly:

```text
malformed-usage
invalid-configuration
invalid-waiver
unavailable-input
invalid-input
unsupported-input
incomplete-input
no-supported-input
tool-failure
```

Public bytes never serialize implementation enum, exception, or class names.

### D017-root-relative diagnostic path coordinate

The sole diagnostic path coordinate is the **D017-root-relative coordinate**.
Its root is the canonical real parent directory of the resolved configuration
path established by D017. Its value is the normalized path from that root to
the single entry implicated by the primary failure.

The coordinate uses `/` separators, has no leading `/`, and has no empty,
`.` or `..` segment. It must already be contained beneath the D017 root,
normalize to itself, be nonempty, and contain only Unicode scalar values. It
is never derived from a raw CLI argument, absolute path, exception text,
cause, suppressed exception, working directory, filename guess, or filesystem
re-query. Unresolved, unsafe, raw-argument-derived, pre-root, root-wide, or
malformed-Unicode paths are always omitted.

For a mapping marked **Eligible**, `path` is present exactly when the safe
error record contains a coordinate satisfying every rule above; otherwise the
category-only form is mandatory. For **Path-scoped only**, `path` is present
only for a post-root, single-entry occurrence whose safe record contains that
valid coordinate; root-wide and pre-root occurrences use the category-only
form. For **Omit**, the category-only form is mandatory.

Within `path="<encoded-path>"`, D019's exact string grammar applies. Quotation
mark and reverse solidus use `\"` and `\\`; U+0008, U+0009, U+000A, U+000C,
and U+000D use `\b`, `\t`, `\n`, `\f`, and `\r`; every other U+0000 through
U+001F and every U+007F through U+009F uses lowercase `\u00xx`; U+2028 and
U+2029 use `\u2028` and `\u2029`. U+061C, U+200E, U+200F, U+202A through
U+202E, and U+2066 through U+2069 use respectively `\u061c`, `\u200e`,
`\u200f`, `\u202a`, `\u202b`, `\u202c`, `\u202d`, `\u202e`, `\u2066`,
`\u2067`, `\u2068`, and `\u2069`. Solidus `/` remains direct. Every other
Unicode scalar uses shortest well-formed UTF-8 without normalization. An
invalid surrogate or other malformed path makes the path ineligible; the
fixed category-only diagnostic is still complete.

### Exhaustive `FixtureSelectionError` mapping

| Current safe error | Public category token | Path disposition |
| --- | --- | --- |
| `INVALID_CONTROL_LOCATION` | `invalid-configuration` | **Omit:** the D017 root is not safely established. |
| `MISSING_CONTROL_INPUT` | `unavailable-input` | **Eligible.** |
| `UNREADABLE_CONTROL_INPUT` | `unavailable-input` | **Path-scoped only:** omit for root-open or root-wide failure. |
| `NONREGULAR_CONTROL_INPUT` | `unavailable-input` | **Eligible.** |
| `UNSUPPORTED_CONTROL_SYMLINK` | `unsupported-input` | **Eligible.** |
| `ESCAPING_CONTROL_SYMLINK` | `unsupported-input` | **Eligible.** |
| `UNSUPPORTED_OVERSIZED_CONTROL_INPUT` | `unsupported-input` | **Eligible.** |
| `INVALID_CONTROL_ENCODING` | `invalid-input` | **Omit.** |
| `INVALID_CONTROL_YAML` | `invalid-input` | **Omit.** |
| `INVALID_CONFIGURATION` | `invalid-configuration` | **Path-scoped only:** otherwise omit. |
| `INVALID_WAIVER` | `invalid-waiver` | **Omit.** |
| `INCOMPLETE_CONTROL_INPUT` | `incomplete-input` | **Path-scoped only:** omit for root-wide, capability-wide, or indeterminate pre-coordinate failure. |
| `DIRECT_CONTROL_NOMINATION` | `invalid-configuration` | **Eligible.** |
| `INVALID_REPOSITORY_ROOT` | `invalid-configuration` | **Omit.** |
| `INVALID_NOMINATION` | `invalid-configuration` | **Path-scoped only:** raw or unresolved nominations are omitted. |
| `MISSING_NOMINATION` | `unavailable-input` | **Eligible.** |
| `UNREADABLE_INPUT` | `unavailable-input` | **Path-scoped only:** omit for root-wide failure. |
| `UNSUPPORTED_SYMLINK` | `unsupported-input` | **Eligible.** |
| `ESCAPING_SYMLINK` | `unsupported-input` | **Eligible.** |
| `INVALID_UTF8` | `invalid-input` | **Eligible.** |
| `UNSUPPORTED_OVERSIZED_INPUT` | `unsupported-input` | **Eligible.** |
| `ZERO_SELECTED_FILES` | `no-supported-input` | **Omit:** no single failing entry exists. |
| `INCOMPLETE_IO` | `incomplete-input` | **Path-scoped only:** omit for root-wide or indeterminate pre-coordinate failure. |

### Exhaustive direct `ControlDocumentError` mapping

Direct byte-array parser failures have no D017 root coordinate, so their
diagnostic path is always omitted:

| Current safe error | Public category token | Path disposition |
| --- | --- | --- |
| `UNSUPPORTED_OVERSIZED_CONTROL_INPUT` | `unsupported-input` | **Omit.** |
| `INVALID_CONTROL_ENCODING` | `invalid-input` | **Omit.** |
| `INVALID_CONTROL_YAML` | `invalid-input` | **Omit.** |
| `INVALID_CONFIGURATION` | `invalid-configuration` | **Omit.** |
| `INVALID_WAIVER` | `invalid-waiver` | **Omit.** |

Malformed command shape maps to `malformed-usage` without a path. Missing or
invalid artifact-version data and every unexpected or non-enumerated detector,
report, renderer, clock, adapter, or future unmapped failure map to
`tool-failure` without a path.

### Precedence and diagnostic transport

Command-shape validation precedes command execution. For a valid check command,
the existing deterministic core pipeline and its first propagated safe failure
win. Failures are never aggregated, selected by iteration race, or
reclassified from exception text, causes, or suppressed exceptions. A valid
version command validates the artifact-version value before rendering complete
success bytes. A valid complete check renders its complete selected D016,
D019, or D022 bytes before any stdout attempt. The mapper does not inspect
private input to refine a category or path.

Semantic success precedes the single stdout write/flush attempt. A write or
flush failure supersedes that semantic success, maps to category
`tool-failure` without a path, and permits only the zero-through-full inclusive
intended-byte prefix defined above. The CLI then constructs the complete
diagnostic bytes before its single stderr attempt. Diagnostic transport failure
preserves exit `2`; the CLI does not retry either channel, roll back or rewrite
stdout, switch channels, emit another diagnostic, or expose either transport
exception.

### Diagnostic privacy and compatibility

Diagnostics contain only their fixed identity, one closed category token, and,
when its exhaustive rule requires it, one safely established
D017-root-relative coordinate encoded by the fixed grammar. They contain no
arbitrary prose, stack trace, exception or parser class, implementation enum,
cause, suppressed exception, raw argument, absolute path or root, source
bytes, YAML text or scalar, parser payload, observed size, identity or change
metadata, timestamp, host or environment data, raw or normalized match,
snippet, fixture/control content, candidate or normalized length, parsed
detector value, waiver reason, expiry source, credential, secret, private
identifier, sensitive cause, or reconstructable derivative. Mapping and path
selection do not become another detector. A failed success-output transport
can expose on stdout only a prefix of the same complete, already-safe intended
D016, D019, or D022 check bytes or fixed version bytes. It never adds a transport exception, cause,
diagnostic content, raw input, or bytes outside that intended array.

The identity, labels, inventory, mapping, precedence, path coordinate and
dispositions, escaping, encoding, whitespace, newline, exactly-once stderr
attempt, empty-stdout rule for every non-transport exit `2`, bounded
zero-through-full stdout prefix after failed success-output transport,
full-bytes-still-failure result, no-retry/no-rollback behavior, and following
`tool-failure` diagnostic are compatibility obligations under
`fixtureguard.diagnostic.v1` and the applicable version/report identities. An
incompatible change requires a new visible identity and dedicated decision. A
clarification that changes no accepted semantic outcome or byte may retain v1.
Silent reinterpretation and serialization of future internal enum names are
forbidden.

### Implementation tests and remaining deferrals

The bounded CLI primitives test exact successful version bytes; every accepted
and rejected version-token form; all nine public diagnostic categories; every
one of the 23 `FixtureSelectionError` and five direct `ControlDocumentError`
mappings; every eligible, path-scoped, and omitted path disposition; lexical
safe-path validation and exact shared D019 quotation/Unicode escaping;
invalid-surrogate and unsafe-path omission; UTF-8/no-BOM, LF, final-newline and
fresh-array behavior; locale, zone and ambient-metadata independence; fixed
category-only construction; and prohibited-data leakage. Core shared-encoder
tests preserve the existing D019 renderer bytes, direct-scalar boundaries,
closed twelve-scalar escapes, malformed-Unicode atomic failure, and D016 JSON.

Configuration-resolved outcome-planner tests cover the single caller-supplied
clock observation and exact UTC-boundary date, unchanged configuration path,
one semantic-report call, exact report identity into one selected renderer,
zero unselected-renderer calls, clean/failing `CanonicalReportV1.isClean()` classification, all safe
`FixtureSelectionException` mappings, unexpected-failure `tool-failure`,
exit-`2` empty planned stdout and exact diagnostic stderr, defensive result
arrays, rejected-input non-retention, no ambient-state dependence, and no I/O.

`RuntimeOutputTransport` tests now cover version and check success, planned
exit `2`, zero-through-full stdout and stderr failure prefixes, flush failure
after full bytes, exact write/flush counts and order, no
retry/fallback/close/inspection/mutation/retention, checked and unchecked
failures, and ambient/`System` independence. They preserve the supplied
version/check payload bytes unchanged, cover full intended bytes followed by
exit `2`, require one category-only `tool-failure` diagnostic attempt after a
stdout failure, and touch no stdout for a planned exit `2`.

Direct class-name integration tests cover every accepted D023 shape, the
complete malformed `version` and `check` matrix and precedence, exact selected
D019/D016/D022 bytes, descriptor-backed channel behavior when the
`System.out`/`System.err` `PrintStream` objects are replaced, final process-exit
application, strict artifact-version resource integration, branch-specific
working-directory/clock acquisition, exact successful and failure bytes, and
wrong-green incomplete-input behavior. The repository package check adds the
external-classpath-free `java -jar` package-stage vectors without reopening the
bounded caller-channel transport matrix or canonical renderer tests.

D020 selects no runtime CLI/parser entry point, clock or UTC derivation,
completion/exit implementation, stdout/stderr write implementation, output
destination or file write, format selection or additional argument, SARIF,
Maven-adapter implementation, artifact-version embedding/extraction mechanism,
packaging, release-version value, signing, release, publication, migration,
external validation, or readiness evidence. The implemented Maven adapter is
governed separately by D021.

D023 itself selected the optional `--format` grammar and exact renderer/transport
relationships without supplying implementation. Subsequent bounded CLI work
implements its parser, format-aware planner, direct renderer dispatch, launcher,
subprocess, and package behavior. It changes no D020 transport or Maven format.

## Wrong-green mapping

Missing configured paths, invalid configuration or waiver documents, missing/unreadable/nonregular/symlinked/oversized/raced controls, direct nomination of a resolved configuration or waiver control, indeterminate control identity, zero selected supported files after deterministic transitive control exclusion, invalid UTF-8, unreadable fixtures, escaping symlinks, unsupported oversized fixture inputs, and every other incomplete scan map to error exit `2`, never to a clean result.

Inside D018's supported threat model, configuration and waiver files are controls, never fixtures. A direct nomination of either stable control path/object is invalid. A transitive encounter under a nominated directory, including `paths: ["."]`, is excluded before fixture-set finalization. Inside that boundary, neither control reaches fixture loading, detector evaluation, findings, fingerprints, waiver association as a finding, or reports. Identity uncertainty or a race is an incomplete-input error rather than permission to scan.

## D018 acquisition and exit boundary

Merged D018 selects the precisely bounded threat-model revision for first GA. Core implements its bounded Java-only explicit-path acquisition, resolution, control-isolation, and resolved-selection semantics; the implemented CLI and D021 Maven behavior share them. D011's native-binary exclusion remains unchanged.

FixturePrivacyLint will not promise integrity against a deliberately coordinating same-user/local writer capable of transiently changing repository state and fully restoring it between observations. Exactly three event families are outside first-GA support: (1) a fully restored terminal directory-entry substitution at a control or fixture-candidate name with another regular object, including a hard-link alias; and (2) the same fully restored terminal substitution with a FIFO, socket, device, directory, symbolic link, or other nonregular object. The third excluded family is a deliberately coordinated in-place mutation of the same regular-file object: transient bytes affect acquisition or classification, then the original bytes and every required Java-observable identity, size, and change value are fully restored before the next observation. In either terminal substitution family, the substitute exists only between observations and the original entry is restored before the next observation. Stable, persistent, or otherwise observable change remains inside the fail-closed contract.

Stable or observable missing, unreadable, symlinked, nonregular, removed, replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte, type-mismatched, identity-mismatched, identity-indeterminate, capability-indeterminate, aliased-control, or zero-selected input still fails completely, maps to CLI exit `2` or the corresponding D021 Maven failure/exception outcome, and yields no partial result. A stable or observable in-place mutation, or one for which identity, size, change state, or required capability is indeterminate, remains incomplete input with no partial result. Missing or indeterminate secure relative no-follow traversal/opening capability or stable non-null file-identity capability also fails closed; the implemented CLI and D021 Maven behavior cannot choose an ordinary-path, weaker provider, adapter, or plugin fallback or reinterpret the threat boundary.

Native bounded acquisition is technically viable but rejected for first GA because its schedule, platform, CI, packaging, signing, vulnerability-response, and support burdens are disproportionate to FixturePrivacyLint's bounded local accidental-data-checking scope. Trusted capability is rejected on technical hard gates because no concrete trustworthy non-native provider or trust root supplies the required guarantees.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims neither safety nor vulnerability, changes no current D014 implementation or status, and keeps any fixture-handle migration conditional on later deterministic evidence against the exact selector. Issue #59 is closed as superseded and not planned. Issue #64 replaces it under merged D018 authority. The preserved Issue #59 stash remains untouched and is neither inspected nor reused. Core implements the bounded control loader, the CLI implements the class-name process adapter, and the D021 Maven adapter delegates to that core boundary; installed-command delivery, release, and readiness remain unimplemented.

## Maven plugin mapping

D021 selects one thin first-GA Maven aggregator goal, `check`. Its goal name is `check`, its default phase is `verify`, it is thread-safe, it requires a Maven project, it requires no dependency resolution, and it forks no lifecycle. It does not iterate reactor projects, perform per-module duplicate scans, discover a repository, use the network, or invoke a hosted operation.

For supported lifecycle use, the binding project whose own POM declares the execution must be the included top-level reactor-entry aggregator. Exactly one local execution appears under that project's FixturePrivacyLint plugin in `build/plugins`, with exactly goal `check`, phase `verify`, and execution-level `<inherited>false</inherited>`. The reactor aggregator may also be the children's parent, but need not be: aggregation establishes the reactor, POM parenthood supplies model inheritance, and execution-level non-inheritance affects children only through that inheritance. The supported effective build schedules one FixturePrivacyLint execution in the binding aggregator and none in another selected project. A child-only or other root-excluded lifecycle invocation schedules zero FixturePrivacyLint executions and produces no FixturePrivacyLint result; it is never a clean FixturePrivacyLint result.

Supported direct use supplies exactly one direct `check` goal against exactly one entry POM selected through the working directory or `-f`, and includes no lifecycle phase that also activates a FixturePrivacyLint execution. The entry POM may be the top-level aggregator or one non-root project. Project-list modifiers such as `-pl`, `-am`, `-amd`, and `-rf`, repeated direct goals, mixed direct-plus-bound requests, non-root lifecycle bindings, multiple or child-redeclared bindings, `pluginManagement`-only declarations, profiles, plugin-level or descriptor-only inheritance controls, and runtime/session suppression are unsupported.

The sole semantically required Maven parameter is `config` with user property `fixtureprivacylint.config`. It is accepted only when supplied explicitly through plugin XML, such as `<config>fixtureguard.yml</config>`, or through `-Dfixtureprivacylint.config=fixtureguard.yml`. The execution's configuration block may be omitted when that property supplies the required value. An example execution ID and `fixtureguard.yml` filename are illustrative, not compatibility tokens. Missing, null, empty, or blank input maps to safe `invalid-configuration` before core execution. There is no default filename, auto-discovery, environment input, alternate property, sidecar, include, profile fallback, or implicit current-directory configuration.

An absolute configuration `Path` passes unchanged to core. A relative `Path` resolves exactly once against the executing Maven project's based directory and then passes unchanged. The adapter does not normalize, canonicalize, call `toRealPath`, inspect the filesystem while mapping, use the Maven session root or `maven.multiModuleProjectDirectory`, fall back to the process working directory, or perform repository discovery. It selects one UTC clock per execution while preserving the existing core-owned single-instant UTC-date semantics.

The Maven plugin depends inward only on `fixtureguard-core` and never on `fixtureguard-cli`. Core remains sole owner of configuration resolution, scanning, detector behavior, safe findings, fingerprints, waivers, reports, ordering, and canonical rendering. The Mojo adds no duplicate semantics and uses no CLI transport primitive, `System.exit`, `System.out`, `System.err`, destination, format argument, JSON projection, or SARIF projection.

For each complete clean or finding result, the adapter renders the same complete semantic report through D019 once. It validates the complete byte array as strict UTF-8 ending in exactly one final LF before logging, splits only at logical LF delimiters, discards the trailing empty split element, and calls Maven `Log.info` exactly once per line in order with the LF removed. Each message payload equals that exact D019 line. Maven framing, prefixes, colors, timestamps, routing, quiet filtering, and process bytes are outside FixturePrivacyLint's contract. The adapter adds no banner, summary, count, progress, duplicate report, JSON, SARIF, snippet, raw value, or extra success line.

A clean report logs completely and returns normally. A complete report containing any unwaived or expired finding logs every D019 line and then throws cause-free `MojoFailureException("FixtureGuard findings detected.")`; active waivers remain visible and non-failing. Incomplete and error outcomes never return normally and never log clean or partial report text.

For an input or tool error, the Maven exception message is the exact safe D020 diagnostic line without its final LF, retaining only D020's eligible D017-root-relative optional path. `invalid-configuration`, `invalid-waiver`, `unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`, and `no-supported-input` map to cause-free `MojoFailureException`; `tool-failure` maps to cause-free `MojoExecutionException`. `malformed-usage` is not a Maven outcome, and missing or blank `config` uses `invalid-configuration`. The plugin emits no separate error log before throwing and catches no fatal JVM `Error`.

The complete public adapter contract is [the Maven plugin reference](maven-plugin.md). The `fixtureguard-maven-plugin` module implements it through the sole public final `FixtureGuardCheckMojo`, package-private execution and diagnostic helpers, generated `plugin.xml` and `plugin-help.xml` metadata, focused behavior and privacy tests, and the complete real Maven 3.9.16 supported/unsupported Invoker matrix integrated into normal reactor `verify`. The module depends inward on core and not on CLI. This implementation supplies no migration, release, publication, external-validation, or readiness evidence.

## Ownership and privacy

The CLI owns arguments, CLI configuration-location mapping, destinations, console behavior, process exit mapping, and package-stage shaded-JAR packaging. Core owns configuration resolution, scan, detector, waiver, fingerprint, finding, sorting, and renderer semantics; the CLI must not duplicate them.

Complete exit-`0` and exit-`1` selected report bytes contain only the existing
D016, D019, or D022 safe projections. D020 permits a failure diagnostic to
expose only its fixed identity, one closed category, and the D017-root-relative
coordinate required by the exhaustive mapping above; it selects stderr as the
sole diagnostic channel. Every exit `2` keeps stdout empty except a failed
stdout write/flush after complete safe success bytes were rendered, which may
expose only the specified zero-through-full prefix of those intended selected
report or version bytes and never makes the outcome successful. Raw
configuration arguments, observed control sizes, identity metadata, YAML
source or scalar values, parser payloads, waiver reasons, expiry source text,
raw or normalized matches, snippets, credentials, absolute private paths, and
sensitive exception content must never appear.

The D021 Maven adapter reuses only those already-safe complete D019 lines and D020 diagnostic lines. `Log.info` message payloads and cause-free Maven exception messages may contain no other data. Incomplete outcomes expose no clean or partial report; no Maven framing is treated as FixturePrivacyLint report bytes, and no plugin-owned error log or exception cause may reveal an input-bearing value.

D017 is durable representation authority, and merged D018 is the acquisition/threat authority. `ControlDocumentParser` remains only the category-safe complete-byte conversion, while the separate core resolver accepts one explicit configuration `Path`, inspects its suffix, acquires and revalidates both controls, derives the canonical real-parent root, resolves configured paths, establishes control identity/exclusion, and returns the immutable resolved-selection value.

Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. It consumes the one final `ResolvedFixtureSelection`, executes exactly the resolved detector IDs over exactly the resolved loaded fixtures, evaluates the resulting safe findings against exactly the resolved waivers with the caller-supplied date, creates one semantic `CanonicalReportV1`, and directly returns it without invoking a renderer.

Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

The CLI implements artifact-version validation/rendering and strict filtered
resource sourcing, the closed diagnostic domain and renderer, lexical
D017-root-relative safe-path validation, every 23+5 mapping and path
disposition, fixed category-only construction, the no-I/O
configuration-resolved outcome planner, caller-`ByteChannel` transport, exact
invocation coordinator with lazy branch inputs, descriptor-backed process
channels, and the class-name `FixturePrivacyLintCli.main` path with final exit
application. Its diagnostic renderer reuses core's shared D019 quoted-string
encoder. Merged D019 selects text/default-console semantics, and core
implements the direct text renderer, shared quoted-string encoder, and
configuration-resolved text composition over an already complete safe report.
D020 selects version/diagnostic semantics, and its narrow D019 stdout
transport-failure revision is effective; D019's canonical grammar and intended
bytes remain unchanged. D021 selects Maven runtime and output-payload authority,
and the Maven module implements that adapter contract while
retaining the inward core-only dependency and CLI separation. D022 selected
SARIF mapping without implementing it; subsequent bounded core work implements
the direct renderer. D023 selects the optional `--format` grammar, and the
runtime implements all four exact check shapes through one-report/one-selected-
renderer dispatch. No nominated canonical-text composition or SARIF
orchestration facade exists. External destination handling and file writes,
other future arguments, SARIF orchestration facades, Maven format behavior,
installed-command delivery, installed-command launch,
live release/channel preparation, real-key signing, release, publication, migration, external
validation including commercial/client and large-corpus validation, and GA
readiness remain deferred or unimplemented.

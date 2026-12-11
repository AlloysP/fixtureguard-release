# Configuration v1 grammar

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects `--format text|json|sarif` only after the exact `--config <path>` pair; the selector cannot alter, discover, override, trim, or reinterpret any D017 configuration value or path. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations and file writes, Maven formats, other future arguments, workflows and code-scanning integration, installed-command delivery, release and publication, migration, external validation, and GA readiness remain deferred or unimplemented.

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
contract](sarif-report-v1.md) without changing configuration grammar,
selection, or discovery. Core implements its direct renderer, and the CLI's
`--format sarif` branch invokes that renderer without a SARIF facade.

The D021 Maven adapter is implemented by the sole public final
`FixtureGuardCheckMojo` for goal `check`; it depends inward on core and not on
CLI. Maven Plugin Tools generates `plugin.xml` and `plugin-help.xml` metadata,
focused metadata, behavior, and privacy tests cover the adapter boundary, and
the complete real Maven 3.9.16 supported/unsupported Invoker matrix is
integrated into normal reactor `verify`.

This reference is the normative human-readable grammar for
`fixtureguard.config.v1`. Merged D017 durably selects this first-GA contract.
The contract defines configuration representation, control-file loading,
repository-root derivation, nominated paths, detector activation, optional
waiver-file linkage, discovery, precedence, and failure behavior independently
of any parser library or Java API. Core implements complete encoded-document
parsing plus merged-D018 explicit-path control acquisition, root/path resolution,
control reservation, fixture isolation, and immutable resolved selection.
Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives.
Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output.
Merged D019 adopts [canonical text v1](text-report-v1.md) and the default complete-result console projection. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report.
Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.
No nominated canonical-text composition facade is implemented. The separate CLI caller-channel transport above performs no configuration parsing, resolution, report creation, or rendering. This status changes no configuration grammar, path, discovery, resolution, or failure contract below.
This reference establishes no release, publication, or readiness evidence.

Merged D018 selects the precisely bounded threat-model revision for first GA. It
preserves Java-only distribution and D011's native-binary exclusion and changes
no configuration document accepted by the grammar below. The bounded core
resolver itself supplies no detector/report execution; the separate semantic-report
facade consumes its exact final result, while the JSON and text facades each
consume only that report, without changing D018 or establishing readiness.

The public check form remains:

```text
fixtureprivacylint check --config fixtureguard.yml
```

`fixtureguard.yml` is the documented explicit filename, not a discovered
default or required complete basename. The explicit configuration path's
terminal filename component must end with the exact lowercase suffix `.yml`.
The suffix gates control-file eligibility; the exact `schema` value independently
identifies the configuration contract and version.

## Control-document boundary

The explicit configuration and its optional linked waiver file are control
documents, not selected fixture inputs. Both use the same bounded, stable
control-file loading rules before their separate YAML and domain validation.
Each control path's terminal filename component must end with exact lowercase
`.yml`; `.yaml`, uppercase variants, and every other terminal suffix are invalid
before filesystem reading. A suffix failure is invalid configuration or invalid
waiver linkage, maps to CLI exit `2` or D021's corresponding cause-free Maven exception, and yields no report or bytes.

### Encoding and size

Each control document independently has a fixed maximum of **1,048,576 encoded
bytes (1 MiB)**:

- a trustworthy stable size less than or equal to 1,048,576 bytes is
  size-eligible;
- a trustworthy stable size greater than 1,048,576 bytes is unsupported
  oversized control input;
- the limit is measured over the original encoded bytes before decoding and
  includes comments, whitespace, document markers, and any byte-order mark;
- there is no combined configuration-plus-waiver budget; and
- the limit has no CLI, Maven, YAML, environment-variable, system-property,
  per-file, or other override.

The control-document limit is separate from D014. D014's fixed 8 MiB limit
applies independently to each selected supported fixture file and is not
configurable here. An empty control file is size-eligible but fails the document
grammar.

Both control documents must be strict UTF-8 without a byte-order mark. Invalid
UTF-8 and any byte-order mark are invalid control input. Decoding never replaces,
skips, or repairs malformed bytes.

### Stable no-follow read

The core loader establishes one bounded stable byte snapshot before decoding
or parsing inside the supported first-GA threat model. The required checks are
public-Java observations around channel acquisition and a bounded read; they do
not claim atomic descriptor-bound identity or immunity from an actor that can
coordinate namespace mutation between those observations:

The acquisition path supports only a filesystem provider that supplies
secure relative no-follow traversal and opening, trustworthy non-null identity,
and stable type, size, and change observations. An absent, inconsistent, or
indeterminate capability fails as incomplete control input, with no weaker
path-based or adapter-specific fallback.

1. Inspect the named entry without following its final symbolic link. Require a
   readable regular file and capture trustworthy entry identity, type, and
   encoded size plus trustworthy change metadata.
2. Open the entry for reading without following a symbolic link, then repeat the
   available no-follow named-entry identity, regular-file type, encoded-size,
   and change-metadata observations before reading. If the provider cannot
   perform a required no-follow operation or cannot supply trustworthy identity
   evidence, capability is indeterminate and loading fails closed.
3. Reject a trustworthy stable size above 1 MiB before decoding or parsing.
4. For an eligible size, read exactly the captured number of bytes into a buffer
   whose capacity is at most 1 MiB.
5. End-of-file before that count is a shrink race and incomplete control input.
   After that count, probe one additional raw byte; a returned byte is a growth
   race and incomplete control input.
6. Revalidate the opened channel position and size plus the named entry's
   no-follow path, identity, regular-file type, size, and change metadata. Any
   mismatch, unavailable observation, or indeterminate comparison fails closed.
7. Strictly decode only that stable in-memory snapshot, validate this YAML
   profile and the complete domain document, then revalidate the entry once more
   before accepting the domain value. Retain the stable control identity and
   revalidate it before and after fixture selection before publishing a
   successful result.

Initial absence, unreadability, or wrong type is unavailable control input. An
initial terminal configuration symbolic link is never used for content:
classification-only resolution maps an outward target to escaping control
input, an inward target to unsupported symbolic-link input, and a broken or
safely indeterminate target to incomplete control input. Every below-root
component and the terminal entry of a linked waiver path uses the same
outward/inward/broken/indeterminate mapping and is never followed. Removal,
growth, shrinkage, replacement, type change, or symbolic-link substitution
after initial inspection is raced or incomplete control input whenever it is
stable or observable, including when an observed replacement has the same bytes
or encoded size. When a provider cannot establish trustworthy no-follow
identity, type, and size, loading fails closed as incomplete control input.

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
applies to configuration and waiver acquisition and to candidate/control alias
classification. It does not authorize scanning a control, following a symlink,
accepting a nonregular object, falling back after capability failure, or
returning a result from any condition the implementation observes.
A stable or observable in-place mutation, or one for which identity, size,
change state, or required capability is indeterminate, remains incomplete input
with CLI exit `2` or D021's corresponding cause-free Maven exception and no
partial result.

If invalid UTF-8, a byte-order mark, malformed YAML, or an invalid domain value
is encountered, stability is rechecked before that category is returned. A
stable or observable race takes precedence over an apparent encoding, syntax,
domain, later oversized, or fixture-exclusion classification. Nothing parses
directly from a changing filesystem stream.

## Closed YAML 1.2.2 semantic profile

Configuration v1 is one YAML 1.2.2 document interpreted with the YAML 1.2.2 Core
schema. Acceptance depends on the composed node graph and decoded scalar values,
not on presentation style:

- exactly one document is required;
- optional `---` and `...` document markers are accepted;
- block and flow mappings and sequences are accepted;
- plain, single-quoted, double-quoted, literal block, and folded block scalar
  styles are accepted when the scalar resolves implicitly to a string node
  where this contract requires a string;
- comments and blank lines are accepted, semantically inert, and never retained
  or reproduced; and
- mapping and sequence presentation style does not affect meaning.

The following are invalid:

- an empty stream or more than one document;
- YAML or tag directives;
- explicit tags;
- anchors, aliases, merge keys, or recursive node graphs;
- a non-string or complex mapping key;
- a duplicate mapping key after scalar decoding;
- a null, Boolean, integer, floating-point, or other non-string scalar where a
  string is required; and
- a mapping or sequence where the exact domain grammar requires another node
  kind.

No environment-variable, system-property, shell, command, include, import,
template, interpolation, custom constructor, or remote-reference behavior
exists. A decoded string such as `${FIXTURE_PATH}` remains those literal
characters and is never substituted.

Implementations must validate the parsed node graph before binding it to domain
values. Last-key-wins, first-key-wins, implicit object construction, ignored
unknown keys, and parser-specific scalar reinterpretation are forbidden.

## Top-level mapping

The document root is one mapping containing only these exact, case-sensitive
keys:

| Key | Required | YAML node and value | Contract |
| --- | --- | --- | --- |
| `schema` | yes | string | Exactly `fixtureguard.config.v1`. This is a visible configuration identity, not a machine-readable schema claim. |
| `paths` | yes | nonempty sequence of strings | Explicit repository-relative fixture nominations. |
| `detectors` | no | nonempty sequence of strings | Complete enabled-detector set. Absence selects the locked defaults. |
| `waiverFile` | no | nonempty string | One explicitly linked repository-relative path whose terminal filename component has the exact lowercase `.yml` suffix. Absence means an empty waiver list. |

Unknown top-level keys and duplicate keys are invalid. Every required key must be
present exactly once. Null values are invalid. An empty scalar is invalid for
every key. `paths: []` and a present `detectors: []` are invalid. Top-level
mapping order is irrelevant.

No configuration member exists for repository root, output destination,
severity, text formatting, SARIF, report schema, reference date or time,
timezone, size limit, per-path detector policy, detector parameter, custom
detector, regular expression, plugin, network service, credential, or private
data.

## Repository root and explicit configuration resolution

The CLI resolves a relative `--config` argument once against the invocation
working directory captured at launch. An absolute argument is accepted for
lookup but must never be reproduced in diagnostics, reports, logs, snapshots,
or other output.

The resolved configuration path's terminal filename component must end with
exact lowercase `.yml` before the entry is read. The resolved entry must then
pass the stable no-follow control read. Its canonical real parent directory is
the semantic repository root. The explicit configuration entry itself may not
be a symbolic link. Ancestor filesystem aliases used to reach its parent are
resolved while deriving the canonical real parent; there is no Git, VCS,
marker-file, parent-directory, or workspace-root search.

Because the configuration's real parent is the repository root, configured
`paths` and `waiverFile` values are both repository-relative and
configuration-relative to the same directory. A configuration stored in a
subdirectory therefore makes that subdirectory the root; configuration v1 has
no separate root override.

Exactly one resolved configuration is used. First GA performs no automatic
discovery, default-filename lookup, parent traversal, nearest-file search,
cascading configuration, include, merge, or fallback.

The implemented CLI and D021 Maven adapter each supply one explicit
configuration location through their separately owned
argument or parameter mapping. They may not override or merge `paths`,
`detectors`, `waiverFile`,
detector defaults, path semantics, control limits, or any other configuration
value. Environment variables, process locale, timezone, current directory,
arbitrary Maven properties, and defaults provide no semantic override. After an
adapter resolves the one explicit location, both adapters use this same
configuration and core-domain contract.

D021 selects the Maven adapter's sole semantically required parameter as
`config`, with user property `fixtureprivacylint.config`. It is accepted only from
explicit plugin XML such as `<config>fixtureguard.yml</config>` or from
`-Dfixtureprivacylint.config=fixtureguard.yml`. A supported lifecycle execution's
`<configuration><config>...</config></configuration>` block may be omitted when
that property supplies the required value; the shown filename is illustrative,
not a selected default. Missing, null, empty, or blank input maps to
`invalid-configuration` before core execution. There is no default filename,
automatic discovery, environment input, alternate property, sidecar, include,
profile fallback, or implicit current-directory configuration.

The supported lifecycle shape has one executing project: the included
top-level reactor-entry aggregator whose own `build/plugins` declares the
non-inheriting FixturePrivacyLint execution. That aggregator need not also be the
children's parent; execution-level `<inherited>false</inherited>` affects only
POM inheritance, not reactor aggregation. Supported direct use likewise has one
executing project: the sole entry POM selected through the working directory or
`-f`. Project-list selection, repeated or mixed direct requests, non-root or
multiple lifecycle bindings, and child redeclarations are unsupported. A
child-only or other root-excluded lifecycle invocation executes FixturePrivacyLint
zero times, performs no configuration mapping, and produces no FixturePrivacyLint
result; it is never a clean FixturePrivacyLint result.

An absolute Maven configuration `Path` passes unchanged. A relative one
resolves exactly once against the executing Maven project's based directory and
then passes unchanged. The adapter performs no normalization, canonicalization,
`toRealPath`, filesystem inspection during mapping, Maven session-root or
`maven.multiModuleProjectDirectory` substitution, process-working-directory
fallback, or repository discovery. The executing-project based directory is an
adapter lookup base only and contributes no configuration document value. The
complete adapter contract is [the Maven plugin reference](maven-plugin.md).

## Configured path grammar

Every member of `paths` and the `waiverFile` value uses a portable decoded
repository-relative `/` path.

A valid configured path is either:

- exactly `.`; or
- one or more nonempty segments separated by exactly one `/`.

For a multi-segment or single-segment non-root path:

- no segment may be `.` or `..`;
- the string may not begin or end with `/` or contain `//`;
- absolute, drive-qualified, URI-like, and network-share forms are invalid;
- reverse solidus `\`, colon `:`, NUL, and Unicode control characters are
  invalid;
- `*`, `?`, `[`, `]`, `{`, and `}` are invalid rather than glob or wildcard
  operators; and
- a leading `!` is invalid rather than a negation operator.

The decoded string is not trimmed, case-folded, Unicode-normalized, expanded, or
interpolated. Filesystem resolution uses the exact decoded characters. Exact `.`
is valid only as a `paths` nomination; it is invalid for `waiverFile`, which
must identify one file below or directly in the root and whose terminal filename
component ends with exact lowercase `.yml`.

Configured paths are lexically normalized and containment-checked against the
canonical repository root before filesystem access. Any absolute form, parent
traversal, escape, or indeterminate containment is invalid configuration.

## Nominated fixture paths

`paths` is an explicit nomination sequence, not a glob, exclusion, or search
expression.

- The sequence must contain at least one path.
- Sequence order is semantically irrelevant.
- Exact repeated nominations and overlapping file/directory nominations are
  accepted idempotently.
- Selected files are deduplicated by normalized repository-relative `/` path and
  retain the existing deterministic path order.
- A nomination may identify one supported regular file or one directory.
- A directory is traversed recursively.
- A directly nominated regular file must have one exact supported lowercase
  suffix:

  ```text
  .json .yaml .yml .xml .properties .csv .txt .http .sql
  ```

- A directly nominated regular file with another suffix is invalid nominated
  input. Unsupported regular files encountered only through recursive directory
  traversal are ignored.
- Missing, unreadable, wrong-type, escaped, raced, or otherwise incomplete
  nominations invalidate the complete run even when another nomination is
  usable.
- Symbolic links are never followed. An outward-resolving link is escaping, an
  inward-resolving link is unsupported, and a broken or safely indeterminate
  link is incomplete input.
- Non-regular, non-directory entries encountered during selection are
  incomplete input rather than silently skipped.

Every selected supported fixture remains subject to strict UTF-8 loading and
D014's fixed per-file 8 MiB boundary. Unsupported suffixes encountered
transitively are the only ordinary entries ignored by extension. The control
terminal rule does not change the supported fixture inventory: `.yaml` and
`.yml` both remain supported lowercase fixture suffixes.

### Configuration and waiver control isolation

The stable resolved configuration entry and, when linked, the stable resolved
waiver entry are protected control identities and remain contractually
ineligible as fixture inputs. Within the supported threat model:

- directly nominating either control path, or another path resolving to the same
  stable file identity, is invalid nominated input;
- direct nomination remains invalid when a different directory nomination also
  contains that control transitively; the direct error takes precedence over
  directory exclusion;
- when a nominated directory transitively contains either control, that exact
  control entry and any same-identity alias are excluded from fixture selection;
- similarly named files and unrelated files with the same suffix are not
  excluded;
- control exclusion occurs before the zero-selected check; and
- if exclusions leave no selected supported fixture, the run fails with zero
  selected supported files.

Control identity must remain trustworthy from each control's stable read through
selection inside the supported threat model. Stable or observable replacement,
removal, hard-link or symbolic-link substitution, identity ambiguity, or any
other observed race that could cause a control to enter fixture evaluation is
incomplete input. Capability-indeterminate comparison also fails closed. The
three fully restored same-user event families defined in
[Stable no-follow read](#stable-no-follow-read) are outside support; their
exclusion does not change the contract definition that controls are ineligible
fixtures.

For example, nominating `.` may be valid while the configuration and linked
waiver entries are excluded transitively. Nominating `fixtureguard.yml`
directly when it is the active configuration is invalid. If `.` contains no
other selected supported fixture after control exclusion, the result is the
existing zero-selected error.

## Detector activation

The locked detector inventory is:

| Detector ID | First-GA activation |
| --- | --- |
| `email` | default |
| `payment_card` | default |
| `iban` | default |
| `public_ipv4` | opt-in |
| `fr_phone` | opt-in |

When `detectors` is absent, the enabled set is exactly `email`,
`payment_card`, and `iban`.

When `detectors` is present, it is the complete enabled set rather than an
addition to or subtraction from the defaults:

- it must be nonempty;
- every member must be a string exactly equal to one locked detector ID;
- comparison is case-sensitive;
- duplicate IDs are invalid, including adjacent duplicates; and
- sequence order is irrelevant and is canonicalized to the locked detector
  inventory order before evaluation.

Thus selecting `public_ipv4` or `fr_phone` requires listing it explicitly.
Listing only one opt-in detector enables only that detector. To retain the three
defaults while adding an opt-in, the configuration lists all four IDs.

Unknown, null, empty, duplicate, or structurally invalid detector configuration
invalidates the complete configuration. No first-GA configuration surface
exists for custom detectors or regular expressions, detector parameters,
severities, per-path policies, locale expansion beyond the locked `fr_phone`
concept, or D014 overrides.

## Optional waiver-file linkage

Absent `waiverFile` means the empty waiver-domain list and performs no
waiver-file lookup. A present `waiverFile`:

- is one nonempty configured-path string;
- has a terminal filename component ending with exact lowercase `.yml`;
- resolves against the canonical repository root;
- must remain contained within that root;
- must identify one readable, stable regular file;
- rejects every symbolic-link component and a symbolic-link final entry;
- uses the same independent 1 MiB stable control-read boundary; and
- must contain the separately versioned `fixtureguard.waivers.v1` document
  defined by [the waiver-file v1 reference](waiver-file-v1.md).

A missing, unreadable, escaping, wrong-type, oversized, raced, malformed, or
wrong-identity waiver file invalidates the complete input. No partial or empty
fallback applies when the key is present.

Only one waiver file is supported. Inline waiver entries, a fixed sidecar,
directory or parent discovery, cascading files, includes, imports, network
references, environment substitution, and adapter-specific waiver overrides are
invalid. The exact waiver basename is not fixed, but its terminal suffix must be
lowercase `.yml`. That suffix gates linked-control eligibility; the waiver
document's exact `schema` value independently controls its identity and version.

## Complete validation and no-partial-result behavior

D015 requires production orchestration to capture one instant once at run start
and derive one UTC reference date. The implemented CLI preserves that rule, and
D021 requires the Maven adapter to acquire one UTC clock per execution while
preserving the same core-owned single-instant UTC-date semantics. That internal
clock step is not configuration, discovery, precedence, or an ambient override.
It does not change this deterministic external-input order:

1. resolve and stably read the explicit configuration;
2. validate the complete YAML profile, schema, key inventory, values, detector
   set, and configured-path syntax;
3. when linked, resolve, stably read, and completely validate the waiver
   document and every waiver entry, including duplicate fingerprints;
4. establish the protected stable control identities;
5. resolve, select, exclude controls from, and completely load every nominated
   fixture;
6. evaluate the selected detectors, apply the already locked D015 waiver
   semantics, build the safe canonical report model, and render only after every
   earlier phase succeeds.

No later phase starts from a partial value. Configuration failure precedes
waiver loading; linked-waiver failure precedes nomination selection; nomination
failure precedes detector evaluation. This wider external-input order does not
change the validation order or behavior of the existing bounded caller-supplied
Java facades when they are invoked directly.

Stable or observable missing, unreadable, symlinked, nonregular, removed,
replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte,
type-mismatched, identity-mismatched, identity-indeterminate,
capability-indeterminate, aliased-control, or zero-selected input still fails
completely, maps to CLI exit `2` or D021's corresponding cause-free Maven exception, and yields no partial result.

Any malformed, unknown, null, duplicate, contradictory, missing, unreadable,
oversized, raced, escaping, or otherwise incomplete external input invalidates
the complete operation. It maps to CLI exit `2` or D021's cause-free
`MojoFailureException` under the exact safe category mapping and produces no
partial configuration, waiver list, selected-fixture list, findings, report,
report bytes, or report log. It cannot be warned past, ignored, repaired,
defaulted after a present invalid value, downgraded to CLI exit `0` or `1`,
returned normally by Maven, or represented as a clean report. An ordinary
adapter failure mapped to `tool-failure` instead uses cause-free
`MojoExecutionException`; it is never a clean result.

## Valid examples

This minimal configuration uses the three locked default detectors and no
waiver file:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
```

This configuration explicitly retains the defaults, adds the public-IPv4
opt-in, and links one waiver file:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "src/test/resources"
  - "examples"
detectors:
  - "email"
  - "payment_card"
  - "iban"
  - "public_ipv4"
waiverFile: "fixtureguard-waivers.yml"
```

The examples use the recommended block-and-quoted presentation, but equivalent
flow collections or other YAML string-scalar presentations are accepted when
their composed node graph and decoded values satisfy this contract. Comments do
not affect meaning.

This root nomination is valid when at least one other supported fixture remains
after the active configuration and linked waiver controls are excluded:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "."
waiverFile: "fixtureguard-waivers.yml"
```

All examples contain only public structural tokens and repository-relative
placeholder paths. They establish grammar and semantics only.

## Invalid examples by category

These fragments are deliberately synthetic and non-sensitive.

An unknown key is invalid:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
mode: "strict"
```

A duplicate key is invalid rather than last-wins:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
paths:
  - "examples"
```

Null and implicit non-string values are invalid:

```yaml
schema: "fixtureguard.config.v1"
paths: null
```

Empty required nominations and an empty present detector set are invalid:

```yaml
schema: "fixtureguard.config.v1"
paths: []
detectors: []
```

Unknown and duplicate detector IDs invalidate the complete configuration:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
detectors:
  - "email"
  - "email"
  - "placeholder_detector"
```

Absolute, parent-traversing, and wildcard nominations are invalid:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "/placeholder/fixtures"
  - "../fixtures"
  - "fixtures/*.json"
```

No substitution occurs; this nominates a literal invalid or missing path rather
than consulting the environment:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "${FIXTURE_PATH}"
```

Directly nominating the active configuration is invalid control input:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtureguard.yml"
```

A present empty waiver link is invalid rather than equivalent to absence:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
waiverFile: ""
```

The control suffix is exact and case-sensitive. An explicit configuration
terminal such as `fixtureguard.yaml` or `fixtureguard.YML` is invalid before
control-file reading. A linked waiver terminal with another suffix is likewise
invalid:

```yaml
schema: "fixtureguard.config.v1"
paths:
  - "fixtures"
waiverFile: "fixtureguard-waivers.yaml"
```

Anchors and aliases are invalid regardless of the shape produced by expansion:

```yaml
schema: "fixtureguard.config.v1"
paths: &fixture_paths
  - "fixtures"
detectors: *fixture_paths
```

Every invalid category yields no partial domain value, scan, report, or bytes.

## Diagnostics and privacy

Current D017 authority permits only fixed safe diagnostic categories and no
input-bearing content.

D020 is adopted merged authority through PR #79 and merge commit
`6125677524cce3942a8ce196d546500d3f6e9d76`. It selects
`fixtureguard.diagnostic.v1` with the closed public category
tokens `malformed-usage`, `invalid-configuration`, `invalid-waiver`,
`unavailable-input`, `invalid-input`, `unsupported-input`,
`incomplete-input`, `no-supported-input`, and `tool-failure`. D020 requires
successful version or complete-check bytes to be pre-rendered before exactly one
combined stdout write/flush attempt. A write or flush failure becomes exit `2`
with `tool-failure`; observed stdout may be any prefix, including zero or the
full bytes, and full bytes followed by exit `2` are not success. There is no
retry, rollback, rewrite, second write, or channel switch; the CLI then attempts
exactly one `tool-failure` stderr diagnostic under the diagnostic-transport
rule. Every other exit-`2` outcome keeps stdout empty and attempts exactly one
complete diagnostic line. This narrowly revises D019's
transport-failure/no-partial clause; D019 canonical grammar and bytes remain
unchanged, and the revision is effective. Diagnostic/exit-`2` stderr grammar
and version text are selected authority.

Those public tokens are distinct from the existing internal
`ControlDocumentError` and `FixtureSelectionError` enum constants. A direct
byte-array `ControlDocumentError` has no D017 filesystem root coordinate and
therefore always omits `path`. D020 maps
`UNSUPPORTED_OVERSIZED_CONTROL_INPUT` to `unsupported-input`;
`INVALID_CONTROL_ENCODING` and `INVALID_CONTROL_YAML` to `invalid-input`;
`INVALID_CONFIGURATION` to `invalid-configuration`; and `INVALID_WAIVER` to
`invalid-waiver`. These internal names are mapping evidence only and are never
serialized.

The sole diagnostic path coordinate is normalized from the canonical
real parent of the resolved configuration path established by D017 to one
implicated entry below that root. It uses `/`, has no leading `/` and no empty,
`.` or `..` segment, and may appear only after containment and normalization are
already safely established. Unresolved, unsafe, raw-argument-derived, pre-root,
root-wide, and malformed-Unicode paths are always omitted. An absolute
configuration argument, working-directory-derived path, exception-derived path,
or filesystem re-query result is never emitted.

Diagnostics, exceptions, logs, snapshots, reports, examples, pull-request text,
and handoffs must not echo or retain:

- YAML fragments, unknown key text, scalar values, comments, or parser payloads;
- an observed control or fixture size, filesystem identity, or sensitive cause;
- an absolute root or private path;
- waiver reason or expiry source text;
- a fingerprint when it is unnecessary to identify the fixed failure category;
- a secret, credential, private identifier, raw or normalized detector match,
  snippet, neighboring content, or candidate data.

Parser line/column excerpts and cause chaining that may retain input are not
public diagnostics. Invalid-input handling never scans a control document for
PII, attempts to classify its scalar values, or becomes a second detector.
Configuration and waiver authors remain prohibited from placing raw or
normalized matches, snippets, secrets, credentials, or private identifiers in
control files, including comments and waiver reasons.

The bounded threat-model exclusion is not diagnostic data. Diagnostics do not
reveal which observation differed, any substitute identity or type, timing, or
other filesystem evidence. Under D020, an observable failure uses its
mapped public token and includes the D017-root-relative coordinate only when the
normative eligibility rule requires it; otherwise `path` is omitted.

D021 reuses the exact safe D020 diagnostic line without its final LF as the
Maven exception message. `invalid-configuration`, `invalid-waiver`,
`unavailable-input`, `invalid-input`, `unsupported-input`, `incomplete-input`,
and `no-supported-input` map to cause-free `MojoFailureException`;
`tool-failure` maps to cause-free `MojoExecutionException`. `malformed-usage`
is not a Maven outcome, and missing or blank `config` uses
`invalid-configuration`. No plugin-owned error log or exception cause may expose
the rejected parameter, absolute path, configuration content, parser state, or
other private input.

## Compatibility and versioning

The `fixtureguard.config.v1` identity covers accepted document structure and
semantics, including:

- YAML semantic-profile acceptance;
- key names, types, requiredness, null/empty/unknown/duplicate policy;
- detector absence, replacement-list, default, and opt-in behavior;
- repository-root and configured-path semantics;
- the exact lowercase `.yml` terminal requirement for configuration and linked
  waiver controls;
- nomination recursion, deduplication, extension, symbolic-link, and
  control-isolation behavior;
- waiver linkage;
- discovery, precedence, and ambient-input rules;
- the fixed 1 MiB stable control-read boundary; and
- complete-validation and wrong-green behavior.

Adding, removing, or renaming a key; changing its type or requiredness; accepting
an unknown or duplicate key; changing a default or list meaning; changing root,
path, discovery, precedence, control isolation, size, or no-partial semantics;
or otherwise changing the set or interpretation of accepted documents is
incompatible. It requires a new visible configuration identity and a dedicated
decision PR. A clarification that changes neither accepted documents nor their
meaning may retain v1. Silent reinterpretation is forbidden.

The linked waiver document has its own independent
`fixtureguard.waivers.v1` identity and compatibility boundary. Configuration v1
does not version D013 fingerprints, D014 fixture sizes, D015 waiver evaluation,
or D016 reports and bytes. Their existing identities and decisions remain
unchanged.

No released configuration or waiver artifact requires migration, and this
decision performs no migration.

Merged D018 supersedes only
D017's promise that every fully restored between-observation directory-entry
substitution or same-object in-place byte mutation can be detected. It retains
the `fixtureguard.config.v1` identity because it changes no accepted YAML
document, key, value, path, linkage, detector, size, encoding, diagnostic-data,
or ordinary fail-closed behavior. Every stable, observable, or
capability-indeterminate incomplete-input condition remains invalid. This narrow
authority change cannot be used to reinterpret another v1 input.

## Implementation status and exclusions

This document defines a first-GA external contract; implementation status does
not change its accepted documents or compatibility boundary.

Core implements `ControlDocumentParser.parseConfigurationV1(byte[])` for one
complete caller-supplied encoded document. It enforces the inclusive 1 MiB
boundary before strict UTF-8 decoding, rejects BOM, validates the complete
closed YAML 1.2.2 Core graph and configuration domain, applies exact detector
defaults/full replacement, canonicalizes paths and detector IDs, and returns
immutable `ConfigurationV1`. It publishes no partial value.

The shared parser uses pinned SnakeYAML Engine 3.0.1 internally, but D017 remains
library-neutral. Failure exposes only fixed `ControlDocumentError` categories:
`UNSUPPORTED_OVERSIZED_CONTROL_INPUT`, `INVALID_CONTROL_ENCODING`,
`INVALID_CONTROL_YAML`, `INVALID_CONFIGURATION`, and `INVALID_WAIVER`. The
configuration entry point uses the applicable categories and retains no source
bytes or text, parser tokens/nodes/marks, scalar values, parser exception,
cause, or suppressed input-bearing exception.

Core implements one bounded entry from an explicit configuration `Path`. It
validates the terminal suffix, derives the canonical real-parent repository root,
performs capability-gated stable no-follow acquisition and complete parsing,
resolves the canonical detector-ID set and optional waiver list, reserves and
revalidates protected control identities around selection, applies direct-control
rejection and stable transitive exclusion through the existing selector, and
returns one immutable complete resolved-selection value.

The separate configuration-resolved report facade invokes that resolver exactly
once, passes exactly its selected loaded fixtures and detector IDs to the existing
detector batch, passes the unchanged safe findings with exactly its waiver values
and the caller-supplied date to the existing evaluator, creates one semantic
`CanonicalReportV1`, and directly returns it. It neither reconstructs nominations
nor selects again, so the direct nomination's validated identity/state cannot be
lost or downgraded to transitive exclusion.

Resolver-owned configuration and waiver-document validation completes before
detector execution. Malformed and duplicate waiver documents therefore fail in
resolved selection before detectors. Detector execution completes before the
evaluator validates the caller-supplied reference date, including when detectors
produce zero findings; waiver evaluation completes before semantic-report
creation. Every failure yields no report or partial result.

Core additionally implements the configuration-resolved canonical-text
composition described above. No nominated canonical-text composition facade is
implemented. The CLI's single-instant UTC derivation, no-I/O outcome planning,
caller-channel transport, exact invocation coordination, strict artifact-version
sourcing, branch-specific ambient inputs, descriptor-backed process channels,
and class-name final-exit application are implemented as described above. The
coordinator implements all exact D023 check shapes and selects one direct
renderer over the one complete report. External destination handling and file
writes, SARIF orchestration facades, Maven format behavior,
installed-command delivery, installed-command launch, release, publication,
migration, external validation including commercial/client and large-corpus
validation, and GA readiness remain deferred or unimplemented.

D020 also selects successful `fixtureprivacylint version` identity
`fixtureguard.version.v1`. The decision itself added no implementation.
Subsequent bounded work implements the no-I/O outcome planner, caller-channel
transport, exact-shape classification and dispatch, strict artifact-version
sourcing, branch-specific working-directory and clock acquisition,
descriptor-backed process channels, and class-name `main` with final exit
application. D023 later selected the exact format grammar, and subsequent
bounded CLI work implements its parser and direct renderer dispatch.
Destination/file writes, SARIF orchestration facades, other
future arguments, Maven formats, installed-command delivery, installed-command launch, release,
publication, migration, external validation including commercial/client and
large-corpus validation, and readiness evidence remain absent.

The Maven plugin module implements D021's `check` goal parameter, path-base,
UTC-clock, core-delegation, D019 line-payload, and lifecycle-failure contract
through the sole public final `FixtureGuardCheckMojo`. Generated `plugin.xml`
and `plugin-help.xml` metadata, focused behavior and privacy tests, and the
complete real Maven 3.9.16 supported/unsupported Invoker matrix integrated into
normal reactor `verify` provide implementation evidence. The module depends on
core, not CLI, and provides no migration, release, publication,
external-validation, or readiness evidence.

Core's existing bounded detector, safe-finding, waiver-domain/evaluation,
canonical semantic-report, and canonical JSON primitives remain exactly as
documented. The resolved-selection value itself contains selected loaded fixtures
and invokes no later stage; the field-free semantic-report facade consumes it
directly to create the semantic report and itself adds no runtime adapter, report
field or byte, destination, release action, or readiness claim. The separate JSON
and text facades each consume only that exact report and return the respective
existing renderer's fresh canonical bytes without adding a destination, write,
adapter, release action, or readiness claim.

Focused configuration-resolved text tests compare the facade byte-for-byte with
explicit semantic-report-plus-text-renderer composition across empty and
finding-bearing reports, detector defaults and full replacement, waiver linkage
and all waiver states, canonical order and multiplicity, Unicode and the D019
bidirectional-control escapes, repeated calls, and fresh-array mutation
independence. Behavior and privacy tests also compare delegated
configuration/control/selection/loading/waiver/date failures with the semantic
report facade, require unchanged fixed diagnostics, causes, and suppression
state, prove silence and no retained data. Retained reflection tests check
facade API/state shape, and bytecode checks reject forbidden ambient dependencies.
The exact private call-shape bytecode test was retired under D040; behavioral
tests still check byte-for-byte composition and delegated failure equivalence.
This evidence changes no D017 input, path, linkage, or failure rule.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims
neither safety nor vulnerability, changes no current D014 implementation or
status, and keeps any fixture-handle migration conditional on later
deterministic evidence against the exact selector. Issue #59 is closed as
superseded and not planned. Issue #64 replaces it under merged D018 authority.
The preserved Issue #59 stash remains untouched and is neither inspected nor
reused.

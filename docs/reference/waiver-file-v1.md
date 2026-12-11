# Waiver file v1 contract

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

Core implements public final field-free `CanonicalReportV1SarifRenderer` as the sole direct D022 projection of one already complete privacy-safe `CanonicalReportV1`. Its public static `render(CanonicalReportV1)` method performs complete preflight before constructing output, returns fresh exact D022 bytes, retains no state, performs no I/O or ambient lookup, and adds no production dependency. D023 selects only the report projection: `--format` cannot change waiver parsing, linkage, expiry evaluation, visibility, or clean/failing semantics. The CLI implements D023 parsing and direct one-report/one-selected-renderer dispatch without a SARIF facade. Destinations and file writes, Maven formats, other future arguments, workflows and code-scanning integration, installed-command delivery, release and publication, migration, external validation, and GA readiness remain deferred or unimplemented.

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
D022 selects the exact first-GA waiver projection in [the SARIF report v1
contract](sarif-report-v1.md) without changing waiver-file grammar, linkage,
expiry, or evaluation. Core implements its direct renderer, and the CLI's
`--format sarif` branch invokes that renderer without a SARIF facade.

This document is the normative human-readable contract for `fixtureguard.waivers.v1`. Merged D017 and this reference durably define the first-GA waiver-file grammar and linkage semantics. Core implements complete encoded-document parsing plus merged-D018 explicit-path configuration and optional-waiver acquisition, linkage resolution, control reservation, fixture isolation, and immutable resolved selection. Core implements `ConfigurationResolvedReportOrchestrator.createReport(Path, LocalDate)` as a field-free facade over the existing resolved-selection, loaded-fixture detector-batch, exact-fingerprint waiver-evaluation, and semantic-report primitives. Core implements `ConfigurationResolvedJsonReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical JSON-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1JsonRenderer.render` exactly once, and directly returns the renderer's fresh D016 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or transformation, byte copying, cloning, inspection, rewriting, or re-encoding, alternate serialization, clock or UTC derivation, destination handling or writes, completion or exit mapping, adapter behavior, retained state, logging, or side-effect output. Merged D019 adopts [canonical text v1](text-report-v1.md) and the default complete-result console projection. Core implements `CanonicalReportV1TextRenderer.render(CanonicalReportV1)` as the bounded stateless canonical text projection of an already complete safe report.

Core implements `ConfigurationResolvedTextReportOrchestrator.render(Path, LocalDate)` as a field-free facade over the existing configuration-resolved semantic-report and canonical text-renderer primitives. It invokes `ConfigurationResolvedReportOrchestrator.createReport` exactly once, passes that exact `CanonicalReportV1` unchanged to `CanonicalReportV1TextRenderer.render` exactly once, and directly returns the renderer's fresh D019 canonical UTF-8 byte array unchanged. Delegated validation order, failures, diagnostics, causes, and suppression state propagate unchanged; report-creation failure prevents renderer invocation, and renderer failure yields no bytes. The facade adds no prevalidation, catch, translation, wrapping, suppression, retry, fallback, lower-level resolver, selector, detector, waiver, or report-model call, report reconstruction or finding transformation, sorting, filtering, deduplication, byte copying, cloning, inspection, rewriting, or re-encoding, BOM/newline handling, alternate serialization, clock or UTC derivation, completion or exit mapping, destination handling or writes, adapter behavior, retained state, logging, stdout, stderr, or other side effect.

The CLI's single-instant UTC derivation, format-aware no-I/O outcome planning, caller-channel transport, exact D023 invocation coordination and direct renderer dispatch, strict artifact-version sourcing, branch-specific ambient inputs, descriptor-backed process channels, and class-name final-exit application are implemented as described above. No nominated canonical-text or SARIF composition facade exists. This status changes no waiver grammar, linkage, evaluation, or failure contract below. D022 selected SARIF mapping without implementing it; subsequent bounded core work implements the direct renderer. External destination handling and file writes, SARIF orchestration facades, Maven format behavior, installed-command delivery, release, publication, migration, external validation, and GA readiness remain deferred or unimplemented.

Merged D018 selects the precisely bounded threat-model revision for first GA. It
preserves Java-only distribution and D011's native-binary exclusion and changes
no waiver document accepted by the grammar below. The bounded core
resolver itself supplies no detector/report execution; the semantic-report facade
consumes its exact final result, while the JSON and text facades each consume
only that report, without changing D018 or establishing readiness.

The file is a local, offline control document. It maps only into the existing D013 safe fingerprint and D015 waiver domain. It never contains a raw or normalized detector match, snippet, fixture content, secret, credential, private identifier, private absolute path, or reconstructable private value.

## Configuration linkage

The optional `waiverFile` member of [`fixtureguard.config.v1`](configuration-v1.md) is the only first-GA waiver-file linkage.

- The explicit configuration terminal filename and the linked waiver terminal filename must each end in the exact lowercase suffix `.yml`. The suffix `.yaml`, a mixed- or uppercase suffix, and every other suffix are invalid.
- When `waiverFile` is absent, the resolved waiver list is empty and no waiver-file lookup occurs.
- When present, `waiverFile` is one nonempty string naming exactly one repository-root-relative path whose suffix is exactly lowercase `.yml`.
- The configuration-v1 repository-root, normalization, containment, and path-validation rules apply before the file is opened.
- An absolute path, an escaping or non-normal path, an empty path, a directory, a glob, a wildcard, a negation, a non-`.yml` suffix, or more than one waiver-file reference is invalid.
- A referenced file that is missing, unreadable, non-regular, symbolic, oversized, unstable, invalidly encoded, malformed, or semantically invalid makes the complete resolved input invalid. It is never treated as an absent or empty waiver file.
- Inline waivers, directory discovery, cascading waiver files, automatic sidecars, includes, imports, environment substitution, system-property substitution, shell expansion, templates, and local or remote references from the waiver file do not exist in v1.

## Encoding and semantic YAML profile

The waiver file uses strict UTF-8 without a byte-order mark and the YAML 1.2.2 Core schema under this semantic profile:

- The stream contains exactly one YAML document. The explicit document-start marker `---` and document-end marker `...` are independently optional.
- YAML directives are invalid.
- Blank lines and comments are accepted and ignored semantically. The privacy boundary applies to comments as well as data nodes.
- Block and flow mappings and sequences are accepted.
- Mapping keys must be implicit YAML strings. Non-string and complex keys are invalid.
- String-valued slots accept every scalar style that resolves implicitly to a YAML string under the YAML 1.2.2 Core schema, including plain, single-quoted, double-quoted, literal block, and folded block scalars.
- A scalar that resolves to null, Boolean, integer, floating-point, or another non-string Core-schema value is invalid in a string-valued slot. Quoting a value may make it a string, but does not bypass the field-specific lexical rules below.
- Explicit tags, custom types, anchors, aliases, merge keys, recursive structures, and duplicate mapping keys are invalid.
- Duplicate keys are detected by their decoded string value and are invalid even when their scalar spellings differ.
- After YAML decoding, string values are never trimmed, normalized, coerced, interpolated, expanded, or case-folded.
- Environment variables, system properties, shell evaluation, templates, includes, imports, network retrieval, and implementation-specific object construction do not exist.

Scalar style, collection style, mapping order, comments, blank lines, and optional document markers do not change the accepted semantic value. This profile defines accepted YAML semantics, not canonical YAML bytes.

## Root document

The document root is one non-null mapping with exactly these two required, case-sensitive keys:

| Key | YAML value | Contract |
| --- | --- | --- |
| `schema` | string | Exactly `fixtureguard.waivers.v1`. |
| `waivers` | sequence | Zero or more waiver-entry mappings. An empty sequence is valid. |

Both keys are required. Unknown keys, duplicate keys, null values, a non-mapping root, or a non-sequence `waivers` value are invalid. Root-key order is semantically irrelevant.

The visible `schema` value identifies both the accepted document semantics and the linkage, validation, privacy, and compatibility rules in this reference. It is not a machine-readable JSON Schema claim and does not authorize another waiver-file identity.

## Waiver entry

Every `waivers` element is one non-null mapping with exactly these three required, case-sensitive keys:

| Key | YAML value | Contract |
| --- | --- | --- |
| `fingerprint` | string | Exactly one D013 fingerprint: `fgfp1:` followed by 64 lowercase hexadecimal characters. |
| `reason` | string | Passed unchanged after YAML decoding to the D015 transient nonblank-reason validation. |
| `expiry` | string | Exactly one canonical D015 zone-free ISO calendar date in valid ASCII `YYYY-MM-DD` form. |

Unknown keys, missing keys, duplicate keys, null values, a non-mapping entry, or a non-string member are invalid. Entry-member order is semantically irrelevant.

The fingerprint match is exact and case-sensitive over the complete `fgfp1:` value. Uppercase hexadecimal, a missing or different prefix, alternate encoding, whitespace, truncation, or any length other than 64 lowercase hexadecimal characters after the prefix is invalid.

After YAML decoding, `reason` is valid only when it contains at least one Unicode code point for which Java 21 `Character.isWhitespace` is false. It is not trimmed, normalized, case-folded, retained, logged, reported, serialized, or used as a fingerprint input. YAML syntax processing is not reason normalization: the exact decoded string is passed to the existing D015 validation and then discarded.

The `expiry` value is exactly ten ASCII characters: a four-digit proleptic-Gregorian year, hyphen, two-digit month, hyphen, and two-digit day forming a valid calendar date. It has no time, offset, locale, or zone. Its parsed value maps to the existing D015 `LocalDate` domain; the original source string is not retained after validation.

## D013 and D015 mapping

The complete decoded document is structurally and lexically validated before any waiver is associated with a finding.

1. Validate the stream, encoding, YAML profile, root mapping, identity, and exact root-key inventory.
2. Validate every entry shape and exact member inventory.
3. Validate every complete D013 fingerprint, decoded D015 reason, and D015 expiry.
4. Reject every duplicate fingerprint across the complete sequence, including entries with identical reason and expiry.
5. Only after all validation succeeds, expose the complete collection as caller-supplied `ExactFingerprintWaiver` domain values for association.

Duplicate-fingerprint rejection is order-independent; first-wins and last-wins behavior are forbidden. Entry order does not alter matching, association, finding identity, or D013 canonical finding/report order.

An otherwise valid fingerprint that matches no finding is valid and inert. It is fully validated, suppresses no finding, creates no output entry, warning, synthetic finding, or detector result, and does not make the document invalid.

Every finding remains visible. An active match changes only waiver state and failure contribution; an expired match remains visible and failing after a complete scan. Waiver processing never rewrites detector ID, severity, path, line, column, fingerprint, message, or canonical order.

Any invalid file, entry, member, duplicate, or D015 domain value invalidates the complete waiver input. No partial waiver list, partial association, evaluated finding, clean result, report, or canonical bytes may be returned. Invalid input therefore yields no partial domain value or downstream result.

## Control-document size and stable read

The configuration file and optional waiver file are separate control documents, not selected supported fixture inputs governed by D014.

- Each control document independently has a maximum original encoded size of exactly **1,048,576 bytes (1 MiB)**.
- A control document whose original encoded size is less than or equal to 1,048,576 bytes is size-eligible. A document greater than 1,048,576 bytes is unsupported oversized control input.
- The limit is fixed and non-configurable. No CLI, Maven, YAML, environment-variable, system-property, per-file, or other override exists.
- The two limits are independent rather than cumulative and establish no aggregate repository, scan, process, or run budget.
- This contract neither changes nor overrides D014's fixed 8,388,608-byte limit for each selected supported fixture file.
- Size is measured over the original encoded bytes before UTF-8 decoding or YAML processing. A forbidden byte-order mark still counts toward the encoded size before it is rejected.
- A stable oversized control document is invalid, maps to exit `2`, and yields no resolved configuration, waiver list, scan result, report, or bytes. It cannot be truncated, partially parsed, warned past, streamed around, or treated as absent.

After path normalization and containment validation, every linked-waiver path
component below the authorized repository root and the terminal file must be
inspected without following symbolic links. No such link is used for content.
Classification-only resolution maps an outward target to escaping control
input, an inward target to unsupported symbolic-link input, and a broken or
safely indeterminate target to incomplete control input. A terminal
configuration symbolic link uses the same mapping. No fallback content
behavior is accepted.

The core reader establishes one bounded stable byte snapshot inside the
supported first-GA threat model. The acquisition path supports only a
filesystem provider that supplies secure relative no-follow traversal and
opening, trustworthy non-null identity, and stable type, size, and change
observations. An absent, inconsistent, or indeterminate capability fails as
incomplete control input, with no weaker path-based or adapter-specific
fallback:

1. Inspect the named entry without following a final symbolic link, require a readable regular file, and capture trustworthy entry identity, type, encoded size, and change metadata.
2. Open without following a symbolic link and repeat the available no-follow named-entry identity, type, size, and change-metadata observations before reading.
3. Reject a trustworthy stable size above 1,048,576 bytes before decoding or parsing.
4. For an eligible size, read exactly the captured byte count into a buffer whose capacity is at most 1 MiB.
5. Treat end-of-file before that count as shrinkage, then probe one additional raw byte without decoding it; an additional byte is growth.
6. Revalidate the opened channel position and size and the named entry's trustworthy no-follow type, identity, encoded size, and change metadata after the bounded read.
7. Strictly decode and completely validate only the stable in-memory snapshot, then revalidate the named entry once more before accepting the domain value.
8. Retain each established control identity and revalidate it before and after fixture selection before publishing any successful result.

An initially eligible file that observably grows, shrinks, ends prematurely,
supplies an additional byte, is removed, is observably replaced even with
identical content or size, changes type or identity, undergoes symbolic-link
substitution, or cannot preserve trustworthy identity, size, and change
metadata is incomplete control-file input, even if a later observation is
oversized.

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
with exit `2` and no partial result.

Path syntax, containment, symbolic-link, and regular-file validation precede size classification. Only a trustworthy identity-stable regular file whose verified size is above 1 MiB is oversized control input. A detected race takes precedence over an apparent encoding, YAML, domain, or later oversized failure. Stable-read and identity validation precede UTF-8 decoding, YAML processing, domain construction, and any scan. Raced or partially read bytes are never decoded or parsed.

## Control-file isolation from fixture selection

The resolved configuration file and linked waiver file are control inputs only. Their normalized paths and stable regular-file identities are reserved before configuration-resolved fixture selection.

- The configuration and waiver files must have distinct normalized repository-relative paths and distinct stable regular-file identities. Using the same path, aliases of the same identity, or hard links to one identity is invalid.
- A direct fixture nomination whose normalized path or stable regular-file identity is a reserved control input is invalid. Direct nomination is not silently excluded or treated as an ordinary duplicate.
- Direct failure remains controlling when another nomination also contains the same control transitively. A nomination symlink targeting a control remains a symlink failure, not an exclusion.
- When a nominated directory transitively contains a reserved control path or identity, that exact control file and any hard-link identity alias are excluded before fixture loading and detector evaluation while all other eligible descendants remain subject to the ordinary selection contract. Similarly named files and unrelated `.yml` files are not excluded.
- Control exclusion is identity-aware, not path-string-only. An inability to establish or preserve the identities used for exclusion, capability-indeterminate comparison, or a stable or observable replacement of a control file between stable read and selection is incomplete input and fails the whole operation.
- Control exclusion occurs before the existing zero-selected-supported-files check. If no supported fixture remains after exclusion and ordinary selection, the existing zero-selected whole-scan error applies and maps to exit `2`.
- When `waiverFile` is absent, only the resolved configuration is reserved; no implicit waiver path or identity exists.
- Within the supported threat model, a control path, raw control bytes, YAML node, comment, parser state, or parser cause never enters fixture loading, detector evaluation, a finding, `fgfp1`, a report, or a renderer.
- Only the completely validated configuration domain and D015 waiver-domain values may cross into existing core semantics. Reason text crosses only transiently for the required nonblank validation and is then discarded.

No isolation failure may be downgraded to a warning, ignored nomination, empty waiver list, clean result, partial result, report, or bytes.

Within the supported threat model, control identity remains trustworthy through
selection and no control is an eligible fixture. The three fully restored
same-user event families defined above are outside support; their
exclusion changes neither the control/fixture classification nor the failure of
every stable, observable, or capability-indeterminate alias condition.

Stable or observable missing, unreadable, symlinked, nonregular, removed,
replaced, grown, shrunk, in-place-mutated, early-ending, extra-byte,
type-mismatched, identity-mismatched, identity-indeterminate,
capability-indeterminate, aliased-control, or zero-selected input still fails
completely, maps to exit `2`, and yields no partial result.

## Valid examples

This nonempty block-style document is valid and uses only a public synthetic D013 fingerprint and placeholder policy metadata:

```yaml
schema: fixtureguard.waivers.v1
waivers:
  - fingerprint: "fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea"
    reason: "reviewed public placeholder"
    expiry: "2030-04-30"
```

This empty flow-style document is also valid; the optional document markers have no semantic effect:

```yaml
---
{schema: "fixtureguard.waivers.v1", waivers: []}
...
```

These examples define accepted semantics, not canonical YAML serialization or byte output. Equivalent accepted scalar and collection styles produce the same domain values. They establish no configuration key beyond the `waiverFile` linkage, report grammar, output destination, text/console format, SARIF mapping, CLI implementation, or Maven parameter.

## Invalid examples by category

The following safe fragments illustrate invalid categories without defining runtime diagnostic wording:

| Category | Safe example or condition | Reason |
| --- | --- | --- |
| Wrong identity | `schema: "fixtureguard.waivers.v2"` | The identity is not exactly `fixtureguard.waivers.v1`. |
| Missing root member | A root containing only `schema` | `waivers` is required even when empty. |
| Unknown root member | `extra: "unsupported"` | The root key inventory is closed. |
| Wrong root shape | `waivers: {}` | `waivers` must be a sequence. |
| Non-string member | `reason: true` | The Core-schema value is Boolean, not string. |
| Explicit tag | `reason: !!str "placeholder"` | Explicit tags are forbidden even when they denote strings. |
| Anchor or alias | `reason: &shared "placeholder"` | Anchors and aliases are forbidden. |
| Duplicate mapping key | Two `expiry` keys in one entry | Duplicate decoded keys are invalid. |
| Malformed fingerprint | `fingerprint: "fgfp1:not-a-valid-fingerprint"` | The D013 lexical contract is not met. |
| Blank reason | `reason: " \t"` | The decoded value contains no non-whitespace code point. |
| Invalid expiry | `expiry: "2030-02-30"` | The value is not a valid calendar date. |
| Duplicate fingerprint | Two entries use the same valid fingerprint | Complete-file duplicate rejection is order-independent. |
| Multiple documents | A second `---` document follows the first | Exactly one YAML document is accepted. |
| Unsupported control path | A direct nomination names a control file | Direct control-file nomination is invalid. |
| Unstable control input | The opened waiver file changes during reading | No partial or raced control input is accepted. |

Malformed syntax, a directive, a byte-order mark, invalid UTF-8, an unknown key, a missing or null member, a wrong node kind, an escaping path, a symbolic link, an identity collision, and an oversized file are likewise invalid complete input.

## Diagnostics and privacy

The byte-array parser uses the fixed safe categories
`UNSUPPORTED_OVERSIZED_CONTROL_INPUT`, `INVALID_CONTROL_ENCODING`,
`INVALID_CONTROL_YAML`, `INVALID_CONFIGURATION`, and `INVALID_WAIVER`, with
waiver parsing returning the applicable category only. The filesystem resolver
additionally distinguishes these failure families with fixed safe categories:

- invalid control locator or extension;
- unavailable or non-regular control input;
- outward, inward, broken, or safely indeterminate symbolic control input;
- oversized control input;
- raced or otherwise incomplete control input;
- a forbidden byte-order mark or malformed UTF-8;
- malformed YAML or a disallowed YAML feature;
- invalid schema identity or waiver domain;
- configuration/waiver identity collision; and
- direct nomination of a reserved control input.

The parser and filesystem categories are implementation enums rather than a
D017 compatibility token inventory. D020 is adopted merged authority through
PR #79 and merge commit `6125677524cce3942a8ce196d546500d3f6e9d76`. Its
distinct closed public inventory
is `malformed-usage`, `invalid-configuration`, `invalid-waiver`,
`unavailable-input`, `invalid-input`, `unsupported-input`,
`incomplete-input`, `no-supported-input`, and `tool-failure`. It maps the five
direct `ControlDocumentError` values exhaustively:
`UNSUPPORTED_OVERSIZED_CONTROL_INPUT` to `unsupported-input`;
`INVALID_CONTROL_ENCODING` and `INVALID_CONTROL_YAML` to `invalid-input`;
`INVALID_CONFIGURATION` to `invalid-configuration`; and `INVALID_WAIVER` to
`invalid-waiver`. The internal names are never serialized.

A direct byte-array parser failure has no D017 filesystem root coordinate, so
its diagnostic always omits `path`. For a filesystem-resolver failure,
the sole possible coordinate is normalized from the canonical real parent of
the resolved configuration path established by D017 to one implicated entry
below that root. It uses `/`, has no leading `/` and no empty, `.` or `..`
segment, and appears only after safe containment and normalization. Unresolved,
unsafe, raw-argument-derived, pre-root, root-wide, and malformed-Unicode paths
are always omitted. Diagnostic/exit-`2` stderr grammar and version text are
selected authority.

A diagnostic, exception, log, snapshot, test name, assertion message, pull-request text, or handoff must not echo or retain YAML fragments, scalar values, comments, fingerprint values when unnecessary, reason text, expiry source text, raw or normalized detector matches, snippets, fixture content, observed file size, file identity, timestamps, parser payloads, absolute paths, secrets, credentials, private identifiers, sensitive causes, suppressed exceptions, or reconstructable derivatives.

Privacy-safe failure remains failure. Sanitization never converts malformed, invalid, missing, unreadable, symbolic, oversized, raced, colliding, or directly nominated control input into a warning, empty list, clean result, exit `0` or `1`, report, or bytes.

The bounded threat-model exclusion is not diagnostic data. Diagnostics do not
reveal which observation differed, any substitute identity or type, timing, or
other filesystem evidence. Under D020, an observable failure uses its
mapped public token and includes the D017-root-relative coordinate only when the
normative eligibility rule requires it; otherwise `path` is omitted.

## Compatibility and implementation status

The visible `fixtureguard.waivers.v1` identity covers:

- the strict UTF-8 and no-BOM rule;
- the semantic YAML 1.2.2 Core profile and one-document rule;
- the exact root and entry keys, shapes, requiredness, types, null, duplicate, and unknown-key policies;
- the D013 fingerprint and D015 reason, expiry, duplicate, unmatched, association, and no-partial-result semantics;
- the `waiverFile` linkage, exact lowercase `.yml` locator rule, one-file rule, and absence behavior;
- the 1 MiB independent control-document limit and stable non-symbolic read;
- control-file path and identity separation from fixture selection;
- diagnostic and privacy boundaries; and
- local, offline, non-interpolating behavior.

Adding, removing, or renaming a member; changing identity, requiredness, type, null handling, unknown-key handling, duplicate behavior, YAML feature acceptance, encoding, BOM, document count, fingerprint/reason/expiry rules, linkage, size limit, stable-read behavior, isolation, diagnostic data boundary, or offline posture is incompatible. It requires a new visible waiver-file identity and a dedicated decision PR. A clarification that changes no accepted semantic document or behavior may retain v1. Silent reinterpretation is forbidden.

No released waiver-file artifact exists, so this decision performs no migration.

Merged D018 supersedes only
D017's promise that every fully restored between-observation directory-entry
substitution or same-object in-place byte mutation can be detected. It retains
the `fixtureguard.waivers.v1` identity because it changes no accepted YAML
document, member, value, linkage, size, encoding, diagnostic-data, or ordinary
fail-closed behavior. Every stable, observable, or capability-indeterminate
incomplete-input condition remains invalid. This narrow authority change cannot
be used to reinterpret another v1 input.

Core implements `ControlDocumentParser.parseWaiverFileV1(byte[])` for one
complete caller-supplied encoded document. It enforces the inclusive 1 MiB
boundary before strict UTF-8 decoding, rejects BOM, validates the complete
closed YAML 1.2.2 Core graph and waiver domain, delegates fingerprint/reason/
expiry construction to existing D015 `ExactFingerprintWaiver` validation,
rejects duplicate fingerprints before publication, and returns a
fingerprint-canonical immutable `List<ExactFingerprintWaiver>`. Reason and
expiry source text remain transient and no partial list is published.

Pinned SnakeYAML Engine 3.0.1 is an internal parser dependency behind D017's
library-neutral contract. Neither successful results nor failures retain or
expose source bytes or text, parser tokens/nodes/marks, scalar values, reason,
expiry source, parser exception, cause, or suppressed input-bearing exception.

Core locates the optional linked waiver from the canonical configuration root,
performs the stable capability-gated no-follow read and revalidation, parses the
complete document, reserves and revalidates its identity around fixture
selection, and returns the immutable waiver-domain list as part of one complete
resolved-selection value. The resolver itself performs no waiver association;
the separate configuration-resolved facade passes that exact list, unchanged
safe detector findings, and the caller-supplied date to the existing evaluator
after detector execution, then creates the semantic report.

Malformed and duplicate waiver documents fail during resolved selection before
detectors. The resolver publishes only completely validated immutable waiver
values, so no post-detector malformed- or duplicate-waiver-domain scenario is
introduced. Null `referenceDate` validation follows successful detector
execution, including a zero-finding run. Waiver evaluation precedes
semantic-report creation, and every failure yields no report or partial result.

The semantic-report facade consumes only the final `ResolvedFixtureSelection`; it
performs no resolver bypass, nomination reconstruction, alternate selection,
control reacquisition, or identity/state-losing phase. The separate JSON and
text facades each consume only that exact semantic report and never access or
reconstruct the resolved selection.

Core additionally implements the configuration-resolved canonical-text
composition described above. No nominated canonical-text composition facade is
implemented. Single-instant UTC derivation, no-I/O outcome planning,
caller-channel transport, exact invocation coordination, strict
artifact-version sourcing, branch-specific ambient inputs, descriptor-backed
process channels, and class-name final-exit application are also implemented.
External destination handling and file writes, SARIF orchestration facades,
Maven format behavior, installed-command delivery, release,
publication, migration, external validation, and GA readiness remain deferred
or unimplemented.

D020 also selects successful `fixtureprivacylint version` identity
`fixtureguard.version.v1`. It requires successful version or complete-check
bytes to be pre-rendered before exactly one combined stdout write/flush attempt.
A write or flush failure becomes exit `2` with `tool-failure`; observed stdout
may be any prefix, including zero or the full bytes, and full bytes followed by
exit `2` are not success. There is no retry, rollback, rewrite, second write, or
channel switch; the CLI then attempts exactly one `tool-failure` stderr
diagnostic under the diagnostic-transport rule. Every other exit-`2` outcome
keeps stdout empty and attempts exactly one complete
`fixtureguard.diagnostic.v1` line. This narrowly revises D019's
transport-failure/no-partial clause; D019 canonical grammar and bytes remain
unchanged, and the revision is effective. D020 itself added no implementation.
Subsequent bounded work implements the no-I/O outcome planner, caller-channel
transport, exact invocation coordinator, strict artifact-version sourcing,
branch-specific ambient inputs, descriptor-backed process channels, and
class-name final-exit application. D023 later selected the exact format grammar,
and subsequent bounded CLI work implements its parser and direct renderer dispatch
without changing waiver semantics. Destination/file writes, SARIF orchestration
facades, other future arguments, Maven formats,
installed-command packaging, live release/channel preparation, real-key signing, GitHub
Releases, publication, migration, external validation, and readiness evidence
remain absent.

Focused configuration-resolved text tests cover absent, active, expired,
mixed, duplicate, and unmatched waiver paths; preserve every visible D015
waiver state and D013 finding identity/order; compare exact D019 bytes with
explicit semantic-report-plus-renderer composition; and prove deterministic
fresh-array independence. Failure and privacy tests compare malformed and
duplicate waiver, control, selection/loading, and reference-date failures with
the semantic-report facade, require unchanged fixed diagnostics, causes, and
suppression state, and prove no bytes, output, retained state, reason, expiry
source, control content, or other input-bearing data escapes. This evidence
changes no D017 waiver grammar, linkage, validation order, or no-partial rule.

The exact checked-in D014 selector-level ABA result is inconclusive: D018 claims
neither safety nor vulnerability, changes no current D014 implementation or
status, and keeps any fixture-handle migration conditional on later
deterministic evidence against the exact selector. Issue #59 is closed as
superseded and not planned. Issue #64 replaces it under merged D018 authority.
The preserved Issue #59 stash remains untouched and is neither inspected nor
reused.

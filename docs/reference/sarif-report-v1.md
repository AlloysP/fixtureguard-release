# FixtureGuard SARIF mapping v1

D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice: shared first-public `1.0.0`; Semantic Versioning covers only the documented external product contract—CLI grammar, version output, exits, stdout/stderr, diagnostics, and transport; configuration, waiver, input-selection, detector/default, filesystem/threat, and complete-scan behavior; safe-finding coordinate, severity, message, ordering, fingerprint, and waiver-state semantics; exact JSON/text/SARIF identities, schemas, semantics, and bytes; and Maven-plugin goal, parameter, lifecycle, logging, and failure behavior. `fixtureprivacylint-parent` and `fixtureprivacylint-core` are Central dependency-closure artifacts only, so external parent use and direct core Java consumption are unsupported. The checked-in default reactor and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`; one explicit candidate invocation projects exact `1.0.0` across the reactor and CLI without changing tracked files or refs, builds actual reactor products twice from one source commit, assembles and validates the exact parent/core/Maven-plugin Maven Repository Layout archive independently of the non-executed Central Publisher Maven plugin, and assembles only the local CLI JAR/SHA-256 pair for GitHub. The Central archive contains real core/plugin binary, sources, and Javadoc JARs plus the required hashes and transient synthetic signatures; reproducible unsigned payloads, signature binding, temporary private-material confinement, and cleanup are verified locally. Synthetic signing proves neither a real release identity nor Central acceptance or publication capability. Publication is Central-first and fail-closed behind a human visibility/privacy audit, a public release repository and prospectively enabled immutable releases. The automatic immutable-release attestation is created at GitHub publication and independently verified before both-channel public verification. The Central namespace is `io.github.alloysp`, with ownership proven through the `AlloysP` GitHub account; MD5 and SHA-1 are Central-mandated, SHA-256 artifact sidecars and source/artifact identities remain FixturePrivacyLint-required, supplementary SHA-512 artifact sidecars are retired, and the real PGP lifecycle requires a public key independently retrievable from a Central-supported keyserver, full fingerprint, protected offline backup and revocation certificate, and an explicit rotation/revocation procedure. A Portal `PUBLISHED` state is only resolution-pending and is insufficient evidence of complete Central publication; unresolved or inconsistent canonical content after four hours freezes mutations and requires Central Support; no same-version follow-up occurs without written Support confirmation and separate human authorization, otherwise recovery uses the next patch. Release evidence never enters findings, fingerprints, reports, SARIF driver metadata, diagnostics, or canonical bytes. D024 selects no SBOM and makes installed-command delivery unnecessary for first GA. The development repository remains private, and the current D024 state is recorded only in the [current-status summary](../current-status.md). That slice implements or performs no visibility audit, public-capability or candidate-freeze transition, real credential/key/signing identity, tag, hosted draft/release or asset upload, attestation, Central deployment/upload/remote validation/drop/publication, Support contact, repository-setting action, external validation, release declaration, or GA transition.

## Authority, scope, and standards basis

D022 selects the normative first-GA mapping from one already complete,
privacy-safe `CanonicalReportV1` to FixtureGuard SARIF mapping v1. The visible
FixtureGuard mapping identity is exactly `fixtureguard.sarif.v1`. This identity
is independent of the SARIF specification version, the canonical
`fixtureguard.report.v1` identity, and any FixturePrivacyLint release version.

This reference selects [Static Analysis Results Interchange Format (SARIF)
Version 2.1.0 Plus Errata 01, OASIS Standard incorporating Approved Errata, 28
August 2023](https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/sarif-v2.1.0-errata01-os-complete.html),
especially sections 3.4, 3.8, 3.13-3.14, 3.18-3.19, 3.27-3.30, 3.35, and
3.49-3.50. The exact schema identifier is the official [SARIF 2.1.0 Errata 01
JSON Schema](https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json).
URI conversion follows [RFC 3986, Uniform Resource Identifier (URI): Generic
Syntax](https://www.rfc-editor.org/rfc/rfc3986.html), sections 2.1, 2.3, and
3.3. JSON and UTF-8 framing follow [RFC 8259, The JavaScript Object Notation
(JSON) Data Interchange Format](https://www.rfc-editor.org/rfc/rfc8259.html),
sections 7 and 8.1, as narrowed by D016. These primary sources were accessed on
2026-08-01. The schema URI is a static document identifier; a future renderer
does not fetch it or otherwise use the network.

Official GitHub documentation for [SARIF support for code
scanning](https://docs.github.com/en/enterprise-cloud@latest/code-security/reference/code-scanning/sarif-files/sarif-support),
accessed on 2026-08-01, is compatibility evidence only. GitHub behavior does
not override this contract. GitHub or another generic consumer may ignore the
FixtureGuard mapping property, the custom partial-fingerprint key, the custom
waiver-state property, or suppression information. This mapping creates no
GitHub Action, upload, hosted-analysis, display, ingestion, or code-scanning
integration promise.

D022 is authority for the mapping only. It implements no renderer or facade,
selects no Java API or exception text, and changes no CLI format or destination,
Maven behavior, file write, transport, workflow, distribution, release,
publication, migration, external validation, or readiness behavior. A later
separate implementation must remain in `fixtureguard-core` and consume only the
existing complete safe report.

## Exact document envelope

The top-level value is one JSON object containing exactly these required,
non-null members in order:

| Order | Member | Exact contract |
| --- | --- | --- |
| 1 | `version` | String, exactly `2.1.0`. |
| 2 | `$schema` | String, exactly `https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json`. |
| 3 | `runs` | Array containing exactly one run object. |

The sole run object contains exactly these required, non-null members in order:

| Order | Member | Exact contract |
| --- | --- | --- |
| 1 | `tool` | Object containing exactly one member, `driver`. |
| 2 | `newlineSequences` | Array exactly `["\r\n","\r","\n"]`, in that order. |
| 3 | `columnKind` | String, exactly `unicodeCodePoints`. |
| 4 | `results` | Array containing the one-to-one result projection in unchanged D013 finding order and multiplicity. |

`newlineSequences` states the three D013 logical newline forms, with the
two-scalar CRLF sequence before either one-scalar form. `columnKind` is present
even when `results` is empty and records D013's Unicode-code-point column
semantics.

The `tool` object contains only `driver`. The driver object contains exactly
these required, non-null members in order:

| Order | Member | Exact contract |
| --- | --- | --- |
| 1 | `name` | String, exactly `FixtureGuard`. |
| 2 | `rules` | The filtered descriptor array defined below. |
| 3 | `isComprehensive` | Boolean, `true` exactly when all five descriptors are emitted and `false` otherwise. |
| 4 | `properties` | Object containing exactly `"fixtureguardSarifMapping":"fixtureguard.sarif.v1"`. |

The driver has no `version`, `semanticVersion`, `fullName`, release or download
metadata, organization, information URI, GUID, language, translation, or other
metadata. `contents` is omitted, retaining SARIF's localized/non-localized
default. D024 selects shared first-public version `1.0.0`, but release identity
remains outside this mapping. The driver `properties`
object is the only driver property bag and contains no other entry.

## Filtered rule descriptors

The complete closed rule-mapping inventory and its fixed descriptor-order
precedence are:

| Precedence | Rule ID | Exact `shortDescription.text` |
| ---: | --- | --- |
| 0 | `email` | `Potential email candidate` |
| 1 | `payment_card` | `Potential payment-card candidate` |
| 2 | `iban` | `Potential IBAN candidate` |
| 3 | `public_ipv4` | `Potential public-IPv4 candidate` |
| 4 | `fr_phone` | `Potential French-phone candidate` |

The precedence values above are inventory positions, not fixed result
`ruleIndex` values. `tool.driver.rules` is derived only from detector IDs in
the complete report's findings, which map one-to-one to results without
changing D013 finding order or multiplicity:

1. Determine the distinct detector IDs present in `results` without changing
   result order or multiplicity.
2. Walk the five-entry inventory in the fixed order above and emit one
   descriptor exactly when that detector ID is present.
3. Emit no duplicate descriptor and no descriptor without a corresponding
   result.
4. Set `isComprehensive` to `true` exactly when all five descriptors were
   emitted; set it to `false` for every proper subset.

A complete empty report has no findings or results, so it emits `rules:[]` and
`isComprehensive:false`. An active-waiver-only report remains clean but has
results and therefore emits the corresponding descriptors. The mapping never
emits `enabled:false`. Absence of a
descriptor cannot establish that its detector was disabled: it may have run
and produced zero findings. FixtureGuard SARIF mapping v1 does not expose or
infer the complete resolved detector set or whether any zero-finding detector
ran.

Every emitted descriptor contains exactly these required, non-null members in
order:

| Order | Member | Exact contract |
| --- | --- | --- |
| 1 | `id` | The exact detector ID. |
| 2 | `shortDescription` | Object containing exactly `text`, whose value is the fixed category message above. |
| 3 | `defaultConfiguration` | Object containing exactly `enabled:true` then `level:"error"`, in that order. |

Rule names, full descriptions, help text or URIs, message dictionaries, tags,
property bags, GUIDs, deprecated IDs or names, relationships, ranks, parameters,
and every other reporting-descriptor or configuration member are forbidden.
The sole emitted level is `error`; no second severity or override is selected.

The following cases are normative:

| Distinct result detector IDs | Emitted `rules` IDs | Result index lookup | `isComprehensive` |
| --- | --- | --- | --- |
| none | `[]` | none | `false` |
| `fr_phone`, `email` | `email`, `fr_phone` | `email` -> `0`; `fr_phone` -> `1` | `false` |
| `email`, `payment_card`, `iban`, `public_ipv4`, `fr_phone` | all five in inventory order | `0`, `1`, `2`, `3`, `4` respectively | `true` |

First-result occurrence does not determine descriptor order. Every result's
`ruleIndex` is the zero-based position of its descriptor in this filtered
emitted array, not the descriptor's position in the complete inventory. All
results with the same detector ID use the same filtered index. Descriptor
derivation never reorders results.

## Result mapping

Every complete `CanonicalReportV1` finding maps to exactly one result. Every
result contains exactly these required, non-null members in order:

| Order | Member | Exact contract |
| --- | --- | --- |
| 1 | `ruleId` | The finding's unchanged detector ID. |
| 2 | `ruleIndex` | The nonnegative index of that detector's descriptor in the filtered emitted `rules` array. |
| 3 | `level` | String, exactly `error`. |
| 4 | `message` | Object containing exactly `text`, whose value is the detector's exact category-only message. |
| 5 | `locations` | Array containing exactly one physical location as defined below. |
| 6 | `partialFingerprints` | Object containing exactly the fixed key `fixtureguard/fgfp/v1` and the unchanged D013 `fgfp1` value. |
| 7 | `suppressions` | Non-null array determined exactly by waiver state below. |
| 8 | `properties` | Object containing exactly the closed FixtureGuard waiver-state property below. |

`result.kind` is omitted and therefore defaults to `"fail"`.

The `locations` array contains exactly one object with exactly one member,
`physicalLocation`. That object contains exactly `artifactLocation` then
`region`, in that order. `artifactLocation` contains exactly one member, `uri`,
whose value is the lexical repository-relative URI defined below. `region`
contains exactly these positive-integer members in order:

| Order | Member | Exact contract |
| --- | --- | --- |
| 1 | `startLine` | The exact D013 one-based candidate-start line. |
| 2 | `startColumn` | The exact D013 one-based Unicode-code-point candidate-start column. |
| 3 | `endColumn` | Required and exactly equal to that same D013 `column`. |

`endLine` is omitted and therefore defaults to `startLine`. Equal
`startColumn` and `endColumn` are SARIF's zero-length insertion-point
representation of FixturePrivacyLint's sole candidate-start coordinate. The repeated
column conveys no candidate length, end position, matched range, or additional
semantic coordinate. An omitted, different, derived-length, or end-of-line
`endColumn` is forbidden. A non-zero region and every candidate-derived end
coordinate are forbidden.

`partialFingerprints` contains exactly this single entry:

```json
{"fixtureguard/fgfp/v1":"fgfp1:<64 lowercase hexadecimal characters>"}
```

The value is the finding's existing D013 fingerprint unchanged. The mapping
does not hash, recompute, normalize, inspect, or otherwise reinterpret it.
`fingerprints` is forbidden. The selected key describes FixturePrivacyLint's
versioned structural partial identity; it creates no claim that a generic
consumer recognizes that key.

Waiver state has this exact two-part projection:

| `CanonicalReportV1` state | Exact `suppressions` | Exact `properties` |
| --- | --- | --- |
| `unwaived` | `[]` | `{"fixtureguardWaiverState":"unwaived"}` |
| `active` | `[{"kind":"external","status":"accepted"}]` | `{"fixtureguardWaiverState":"active"}` |
| `expired` | `[]` | `{"fixtureguardWaiverState":"expired"}` |

`suppression.kind` remains explicitly `"external"`. `status:"rejected"` is
forbidden: FixturePrivacyLint expiry means that a previously defined waiver is no
longer active because its expiry passed, not that an engineering team rejected
a suppression request. Suppression justification, GUID, location, and every
other suppression member are forbidden.

The result `properties` object is required on every result and contains exactly
one `fixtureguardWaiverState` member with one of the three values above. Every
other result property is forbidden. Generic SARIF consumers see active findings
as accepted external suppressions and both unwaived and expired findings as
unsuppressed. The exact FixturePrivacyLint distinction between unwaived and expired
remains available through the closed waiver-state property.

## Repository-relative URI mapping

`artifactLocation.uri` is derived purely lexically from the unchanged D013
normalized repository-relative `/` path:

- Preserve `/` and only the ASCII RFC 3986 unreserved characters `A-Z`, `a-z`,
  `0-9`, `-`, `.`, `_`, and `~`.
- For every other Unicode scalar, encode its shortest well-formed UTF-8 byte
  sequence and emit each byte as `%HH` with uppercase hexadecimal digits.
- Encode a literal `%` as `%25`. Encode, among other values, space, control and
  bidirectional-formatting scalars, non-ASCII scalars, `?`, `#`, `:`, reverse
  solidus, and URI sub-delimiters.

For example, the safe D013 path `fixtures/échantillon.txt` becomes exactly
`fixtures/%C3%A9chantillon.txt`.

The mapping performs no URI decoding or re-encoding, Unicode normalization,
path normalization, case folding, slash conversion, dot-segment removal,
filesystem access, root or working-directory lookup, canonicalization, base-URI
resolution, environment lookup, or host consultation. It emits no absolute
path, repository root, `uriBaseId`, artifact table, artifact index, root, or
base URI. An invalid Unicode scalar sequence cannot produce bytes. Result order
continues to use the original D013 path and is never recalculated from the
encoded URI.

## Outcome, order, and multiplicity

SARIF results preserve the complete report's exact D013 order and multiplicity.
The mapping performs no re-sort, filtering, grouping, deduplication, alternate
selection, finding reconstruction, or fingerprint recomputation. Repeated
equal findings produce repeated equal result objects and share their one rule
descriptor.

| Complete report | SARIF visibility and suppression | FixturePrivacyLint outcome |
| --- | --- | --- |
| Empty | `rules:[]`, `isComprehensive:false`, `results:[]` | clean |
| Active-only | Every result visible with accepted external suppression and waiver state `active` | clean |
| Contains unwaived | Every result visible; unwaived results are unsuppressed and carry waiver state `unwaived` | failing |
| Contains expired | Every result visible; expired results are unsuppressed and carry waiver state `expired` | failing |
| Mixed | Every state remains visible through its exact projection | failing when any unwaived or expired result exists |
| Repeated-equal | Every equal result remains repeated; descriptors remain distinct by detector only | unchanged from the states present |

No top-level or run-level FixturePrivacyLint outcome, finding count, exit code,
resolved detector inventory, or zero-finding detector metadata is emitted.
`CanonicalReportV1.schema()` is not copied or confused with SARIF's `$schema`.
`CanonicalReportV1.isClean()` is not serialized; clean/failing behavior remains
derived from the unchanged complete report semantics above. Visibility means
presence in the SARIF artifact and makes no third-party viewer-display promise.

## Canonical UTF-8 bytes and atomic failure

Successful FixtureGuard SARIF mapping v1 bytes obey every rule below; none is
delegated to a JSON-library default:

- Encode as UTF-8 without a byte-order mark.
- Use compact JSON with no insignificant whitespace.
- Emit every object member and array in the exact orders defined by this
  reference. Preserve result order and multiplicity; derive rules only by the
  fixed filtered-inventory procedure.
- Emit exactly one line-feed byte `0x0A` after the closing top-level `}` and no
  other trailing byte.
- Escape JSON quotation mark and reverse solidus as `\"` and `\\`.
- Escape U+0008, U+0009, U+000A, U+000C, and U+000D as `\b`, `\t`, `\n`,
  `\f`, and `\r`.
- Escape every other U+0000 through U+001F control scalar as lowercase
  `\u00xx`.
- Never escape solidus `/`.
- Emit every other Unicode scalar using its shortest well-formed UTF-8
  encoding, without `\u` escaping or Unicode normalization. An unpaired UTF-16
  surrogate is invalid.
- Emit each nonnegative or positive integer in its shortest unsigned ASCII
  decimal form as applicable, with no leading zero, sign, fraction, decimal
  point, or exponent.
- Never emit a duplicate object key, null value, alternate member, alternate
  property, or alternate token spelling.
- Read no locale, timezone, clock, environment, filesystem state, platform line
  separator, source collection iteration order, network service, or other
  ambient input.

The complete safe model and every mapping invariant are validated before any
successful byte array is returned. A null or invalid semantic report, malformed
Unicode, unknown detector or message pair, invalid severity, coordinate,
fingerprint, waiver state, canonical order, descriptor mapping, or other
mapping failure produces no successful or partial SARIF bytes. A later renderer
returns a fresh byte array, retains no input or output state, performs no I/O,
and does not catch or translate failures into another document. D022 selects no
renderer class name, method signature, exception message, adapter, destination,
or transport behavior.

## Canonical examples

The empty complete report is exactly this compact JSON followed by one LF byte:

```json
{"version":"2.1.0","$schema":"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json","runs":[{"tool":{"driver":{"name":"FixtureGuard","rules":[],"isComprehensive":false,"properties":{"fixtureguardSarifMapping":"fixtureguard.sarif.v1"}}},"newlineSequences":["\r\n","\r","\n"],"columnKind":"unicodeCodePoints","results":[]}]}
```

The following mixed-state example uses only the three existing public
synthetic D013 structural vectors and fixed category messages. Its filtered
rules are `email`, `public_ipv4`, and `fr_phone`, so their filtered indexes are
`0`, `1`, and `2`. Findings remain in D013 result order rather than descriptor
order. Each region is the fixed zero-length insertion point, and all three
waiver states use their exact property and suppression projections. The compact
JSON is followed by one LF byte:

```json
{"version":"2.1.0","$schema":"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json","runs":[{"tool":{"driver":{"name":"FixtureGuard","rules":[{"id":"email","shortDescription":{"text":"Potential email candidate"},"defaultConfiguration":{"enabled":true,"level":"error"}},{"id":"public_ipv4","shortDescription":{"text":"Potential public-IPv4 candidate"},"defaultConfiguration":{"enabled":true,"level":"error"}},{"id":"fr_phone","shortDescription":{"text":"Potential French-phone candidate"},"defaultConfiguration":{"enabled":true,"level":"error"}}],"isComprehensive":false,"properties":{"fixtureguardSarifMapping":"fixtureguard.sarif.v1"}}},"newlineSequences":["\r\n","\r","\n"],"columnKind":"unicodeCodePoints","results":[{"ruleId":"public_ipv4","ruleIndex":1,"level":"error","message":{"text":"Potential public-IPv4 candidate"},"locations":[{"physicalLocation":{"artifactLocation":{"uri":"a/b.txt"},"region":{"startLine":2,"startColumn":3,"endColumn":3}}}],"partialFingerprints":{"fixtureguard/fgfp/v1":"fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403"},"suppressions":[{"kind":"external","status":"accepted"}],"properties":{"fixtureguardWaiverState":"active"}},{"ruleId":"email","ruleIndex":0,"level":"error","message":{"text":"Potential email candidate"},"locations":[{"physicalLocation":{"artifactLocation":{"uri":"fixtures/example.json"},"region":{"startLine":1,"startColumn":1,"endColumn":1}}}],"partialFingerprints":{"fixtureguard/fgfp/v1":"fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea"},"suppressions":[],"properties":{"fixtureguardWaiverState":"unwaived"}},{"ruleId":"fr_phone","ruleIndex":2,"level":"error","message":{"text":"Potential French-phone candidate"},"locations":[{"physicalLocation":{"artifactLocation":{"uri":"fixtures/%C3%A9chantillon.txt"},"region":{"startLine":17,"startColumn":9,"endColumn":9}}}],"partialFingerprints":{"fixtureguard/fgfp/v1":"fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed"},"suppressions":[],"properties":{"fixtureguardWaiverState":"expired"}}]}]}
```

An all-five result set emits all five descriptors in inventory order, uses
filtered indexes `0` through `4`, and sets `isComprehensive:true`. A repeated
finding adds another identical result object without adding another descriptor.

The examples contain no raw or normalized match, snippet, candidate length,
parsed value, neighboring content, reason, expiry, reference date, absolute
path, root, private identifier, secret, or sensitive cause. They establish only
the D022 SARIF mapping grammar and do not establish renderer implementation,
configuration, waiver-file, CLI, Maven, destination, transport, workflow,
release, publication, migration, external validation, or readiness behavior.

## Closed profile and normative omissions

The objects and members enumerated above form the complete allowed SARIF
profile. Every unlisted member is forbidden even when the OASIS schema permits
it. The only permitted property bags are the driver `properties` object,
containing exactly `fixtureguardSarifMapping`, and each result `properties`
object, containing exactly `fixtureguardWaiverState`. No other property bag or
custom member may act as an escape hatch for additional data.

The following surfaces are normatively omitted or forbidden:

- raw or normalized matched values, snippets, source excerpts, neighboring
  content, fixture content, parsed detector values, candidate lengths, and any
  reconstructable derivative;
- artifact contents, hashes, sizes, encodings, roles, MIME types, dates,
  timestamps, descriptions, source languages, and artifact tables or indexes;
- candidate-derived end coordinates and all non-zero ranges; `endLine`, length,
  byte offset, UTF-16 offset, character offset, context regions, and logical
  locations; the duplicated `endColumn == startColumn` is permitted only as the
  fixed SARIF insertion-point encoding and is not a second semantic coordinate;
- code flows, thread flows, stacks, graphs or graph traversals, fixes,
  attachments, related locations, web requests or responses, and work-item or
  provenance links;
- absolute paths, repository roots, URI base IDs, base URIs, process working
  directories, path normalization, filesystem identity, and private filesystem
  metadata;
- resolved detector selection, configuration overrides, zero-finding detector
  enablement, and every attempt to infer detector execution from absent
  findings;
- command lines, arguments, environment variables, process or account data,
  clocks, timestamps, host or machine data, invocations, execution notifications,
  automation details, baselines, version-control metadata, and hosted-service
  metadata;
- waiver reason, expiry, expiry source, reference date, suppression
  justification, parser data, observed sizes, exception content, causes,
  credentials, secrets, and private identifiers;
- `result.kind`, which remains omitted with the standard `"fail"` default;
  `status:"rejected"`; every suppression other than the exact active-waiver
  object; and every waiver-state representation other than the required result
  property;
- tool or release version, semantic version, download or information URI,
  organization, localization data, GUIDs, tags, arbitrary properties, counts,
  summaries, outcome fields, exit mappings, diagnostics, and alternate report
  identities.

This is a local, offline serialization contract. It performs no upload, schema
fetch, network lookup, hosted analysis, telemetry, account, billing, backend,
GitHub code-scanning, or other external-service operation.

## Compatibility and versioning

A consumer recognizes FixtureGuard SARIF mapping v1 only from the exact SARIF
`version`, exact `$schema` URI, and exact
`tool.driver.properties.fixtureguardSarifMapping` value. All of the following
are first-GA compatibility obligations under `fixtureguard.sarif.v1`:

- the one-run envelope, exact allowed object/member tree, requiredness, types,
  null prohibition, constants, and every normative omission;
- the five-entry mapping inventory, fixed filtering precedence, descriptor
  deduplication, filtered indexes, `enabled:true`, conditional
  `isComprehensive`, and prohibition on detector-set inference;
- exact rule IDs, level, category messages, result/member order, and preservation
  of D013 result order and multiplicity;
- the relative-URI conversion, one-location shape, and zero-length insertion
  point with required `endColumn == startColumn` and omitted `endLine`;
- the `fixtureguard/fgfp/v1` key and unchanged `fgfp1` value;
- the required three-value `fixtureguardWaiverState` property, non-null
  suppression arrays, accepted external active suppression, unsuppressed
  unwaived and expired results, and prohibition on rejected status;
- compact UTF-8 bytes, exact member and array order, escaping, integer grammar,
  no BOM or insignificant whitespace, exactly one final LF, complete-model
  validation, atomic failure, and privacy boundary.

Adding, removing, renaming, reordering, or changing any selected member,
constant, requiredness, type, token, property, rule, index, mapping, array,
encoding, URI rule, fingerprint rule, waiver projection, coordinate encoding,
omission, validation result, or canonical byte is incompatible. Changing the
SARIF standard/schema selection or silently reinterpreting the mapping identity
is also incompatible. Such a change requires a new visible FixtureGuard mapping
identity and a dedicated decision PR.

Implementation structure may change under the same identity only when accepted
complete models, exact bytes, failures, local/offline behavior, and privacy
semantics remain identical. No FixturePrivacyLint SARIF artifact has been released or
published, so this decision performs and authorizes no migration, compatibility
shim, conversion, or artifact rewrite.

## Implementation status and evidence

D022 selects the exact SARIF mapping above. Core implements public final
field-free `CanonicalReportV1SarifRenderer` as
the sole direct projection of one already complete privacy-safe
`CanonicalReportV1`. Its one public static `render(CanonicalReportV1)` method
performs complete model and mapping preflight before constructing output,
returns a fresh exact D022 byte array, retains no input or output state,
performs no I/O or ambient lookup, and adds no production dependency. Null
input fails with the fixed cause-free `NullPointerException` message
`report is required`; every other ordinary invalid model or mapping fails with
the fixed cause-free `IllegalArgumentException` message `report is invalid`.
Fatal JVM `Error` values are not caught.

Focused behavior tests cover the exact empty and mixed canonical examples;
active-only, unwaived, expired, mixed, and repeated-equal reports; all five
detector mappings; single, repeated, non-contiguous, and all-five result
detector sets; fixed descriptor ordering; descriptor deduplication; filtered
indexes; emitted `enabled:true`; empty-report rules; conditional
`isComprehensive`; result order and multiplicity; zero-length insertion points;
exact waiver property/suppression pairs; lexical URI encoding; canonical JSON
scalars and member order; deterministic repetition; atomic failure; and fresh
array independence. Privacy and bytecode tests cover complete preflight, fixed
cause-free diagnostics, malformed models, no retained state, no filesystem,
network, clock, locale, timezone, output-channel, CLI, or Maven access, and the
absence of raw, normalized, snippet, length, control-file, waiver-reason,
expiry, parser, host, invocation, private-path, sensitive-cause, and other
reconstructable data.

The exact official OASIS SARIF 2.1.0 Errata 01 schema bytes are vendored through
the deterministic lossless gzip test resource
`fixtureguard-core/src/test/resources/sarif/sarif-schema-2.1.0.json.gz`.
The compressed transport is 14400 bytes with SHA-256
`59350101c3de475885ba75170de3e36468d03192ddfd776a232352e572658317`;
JDK decompression yields the exact unmodified 112768-byte OASIS component with
SHA-256
`c3b4bb2d6093897483348925aaa73af03b3e3f4bd4ca38cef26dcb4212a2682e`.
Its source is the schema URI selected above and it was accessed on 2026-08-01.
`fixtureguard-core/src/test/resources/sarif/PROVENANCE.md` records that source,
the official OASIS manifest, checksums,
vendoring statement, copyright, and OASIS IPR-policy link.
`CanonicalReportV1SarifSchemaTest` validates representative empty, mixed, and
all-five outputs against that local resource without fetching a schema or
using the network. The pinned Apache-2.0
`com.networknt:json-schema-validator:3.0.6` dependency is test-scope only;
normal dependency and package evidence proves it is absent from the production
and shaded runtime closure.

No nominated or configuration-resolved SARIF facade or Maven SARIF behavior is
implemented. D023 selects exact CLI `--format sarif` as a request for these
unchanged bytes, and the CLI implements D023 parsing and direct renderer dispatch
by passing its one complete report directly to `CanonicalReportV1SarifRenderer`
without a SARIF facade. No
destination or file-write behavior, workflow or
code-scanning integration, installed-command delivery, release or publication,
migration, external validation, or GA-readiness behavior is implemented. Schema
validation is local compatibility evidence only and creates no hosted
FixtureGuard integration.

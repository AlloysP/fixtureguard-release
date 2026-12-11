#!/usr/bin/env bash

set +x
set +v
set -Eeuo pipefail
IFS=$'\n\t'
export LANG=C
export LC_ALL=C
export TZ=UTC
umask 077

temporary_root=""
repository_root=""
primary_artifact=""
restore_artifact=""
diagnostic_emitted=0
privacy_marker=""
privacy_inventory=""

emit_failure() {
  local category="$1"
  local public_path="$2"

  case "$category" in
    environment-failure | build-failure | artifact-failure | \
      reproducibility-failure | archive-failure | runtime-contract-failure | \
      tool-failure)
      ;;
    *)
      category="tool-failure"
      ;;
  esac

  case "$public_path" in
    scripts/package-check.sh | pom.xml | fixtureguard-cli/pom.xml | LICENSE | \
      fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar)
      ;;
    *)
      public_path="scripts/package-check.sh"
      ;;
  esac

  diagnostic_emitted=1
  printf \
    'fixtureguard.package-check.v1 category=%s path="%s"\n' \
    "$category" \
    "$public_path" >&2
}

fail() {
  emit_failure "$1" "$2"
  exit 1
}

handle_unexpected_error() {
  local status=$?

  if ((diagnostic_emitted == 0)); then
    emit_failure "tool-failure" "scripts/package-check.sh"
  fi
  exit "$status"
}

cleanup() {
  local status=$?
  local cleanup_failed=0

  trap - ERR EXIT HUP INT TERM

  if [[ -n "$restore_artifact" &&
        -f "$restore_artifact" &&
        ! -L "$restore_artifact" &&
        -n "$primary_artifact" ]]; then
    mkdir -p -- "${primary_artifact%/*}" >/dev/null 2>&1 || true
    cp -- "$restore_artifact" "$primary_artifact" >/dev/null 2>&1 || true
  fi

  if [[ -n "$temporary_root" &&
        "$temporary_root" == /* &&
        "$temporary_root" != "/" &&
        "$temporary_root" != "$repository_root" &&
        "$temporary_root" != "$repository_root/"* &&
        -d "$temporary_root" ]]; then
    if ! rm -rf -- "$temporary_root" >/dev/null 2>&1; then
      cleanup_failed=1
    fi
  fi

  if ((cleanup_failed != 0 && status == 0)); then
    emit_failure "environment-failure" "scripts/package-check.sh"
    status=1
  fi

  exit "$status"
}

trap cleanup EXIT
trap handle_unexpected_error ERR
trap 'fail "tool-failure" "scripts/package-check.sh"' HUP INT TERM

script_source="${BASH_SOURCE[0]}"
script_parent="${script_source%/*}"
if [[ "$script_parent" == "$script_source" ]]; then
  script_parent="."
fi

if ! script_directory="$(
  CDPATH= cd -- "$script_parent" 2>/dev/null
  pwd -P
)"; then
  fail "environment-failure" "scripts/package-check.sh"
fi

if ! repository_root="$(
  CDPATH= cd -- "$script_directory/.." 2>/dev/null
  pwd -P
)"; then
  fail "environment-failure" "scripts/package-check.sh"
fi

if [[ ! -f "$repository_root/pom.xml" ||
      ! -f "$repository_root/fixtureguard-cli/pom.xml" ||
      ! -f "$repository_root/LICENSE" ||
      ! -x "$repository_root/mvnw" ]]; then
  fail "environment-failure" "scripts/package-check.sh"
fi

for required_command in cmp cp env java mktemp mkdir python3 rm; do
  if ! command -v "$required_command" >/dev/null 2>&1; then
    fail "environment-failure" "scripts/package-check.sh"
  fi
done

primary_artifact="$repository_root/fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"

if ! temporary_root="$(mktemp -d 2>/dev/null)"; then
  fail "environment-failure" "scripts/package-check.sh"
fi
case "$temporary_root" in
  /*)
    ;;
  *)
    fail "environment-failure" "scripts/package-check.sh"
    ;;
esac
if [[ "$temporary_root" == "/" ||
      "$temporary_root" == "$repository_root" ||
      "$temporary_root" == "$repository_root/"* ]]; then
  fail "environment-failure" "scripts/package-check.sh"
fi

printf -v privacy_marker \
  '%s-%s-%s-%s' \
  'runtime' \
  'privacy' \
  'evidence' \
  "$((126 * 37))"
privacy_inventory="$temporary_root/privacy-inventory"
if ! {
  printf '%s' "$privacy_marker" >"$privacy_inventory"
} 2>/dev/null; then
  fail "environment-failure" "scripts/package-check.sh"
fi

assert_privacy_absent() {
  if ! python3 - "$privacy_inventory" "$@" >/dev/null 2>&1 <<'PY'
import sys
from pathlib import Path


inventory = Path(sys.argv[1]).read_bytes()
if not inventory or len(sys.argv) < 3:
    raise SystemExit(1)
for argument in sys.argv[2:]:
    candidate = Path(argument)
    if not candidate.is_file() or inventory in candidate.read_bytes():
        raise SystemExit(1)
PY
  then
    return 1
  fi
}

privacy_positive_control="$temporary_root/privacy-positive-control"
if ! cp -- "$privacy_inventory" "$privacy_positive_control" >/dev/null 2>&1; then
  fail "environment-failure" "scripts/package-check.sh"
fi
if assert_privacy_absent "$privacy_positive_control"; then
  fail "runtime-contract-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi
if ! rm -- "$privacy_positive_control" >/dev/null 2>&1; then
  fail "environment-failure" "scripts/package-check.sh"
fi

prior_artifact="$temporary_root/prior-primary.jar"
if [[ -f "$primary_artifact" && ! -L "$primary_artifact" ]]; then
  if ! cp -- "$primary_artifact" "$prior_artifact" >/dev/null 2>&1; then
    fail "environment-failure" \
      "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
  fi
  restore_artifact="$prior_artifact"
fi

run_clean_package() {
  local build_log="$1"

  if ! {
    (
      CDPATH= cd -- "$repository_root" &&
        env \
          -u CLASSPATH \
          -u JAVA_TOOL_OPTIONS \
          -u JDK_JAVA_OPTIONS \
          -u MAVEN_ARGS \
          -u MAVEN_OPTS \
          -u _JAVA_OPTIONS \
          ./mvnw \
            -B \
            -ntp \
            -pl fixtureguard-core,fixtureguard-cli \
            -am \
            -DskipTests \
            clean \
            package
    ) >"$build_log" 2>&1
  } 2>/dev/null; then
    fail "build-failure" "pom.xml"
  fi

  if [[ ! -f "$primary_artifact" ||
        -L "$primary_artifact" ||
        ! -s "$primary_artifact" ]]; then
    fail "artifact-failure" \
      "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
  fi
}

first_artifact="$temporary_root/first-primary.jar"
second_artifact="$temporary_root/second-primary.jar"

run_clean_package "$temporary_root/first-build.log"
if ! cp -- "$primary_artifact" "$first_artifact" >/dev/null 2>&1; then
  fail "artifact-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi
restore_artifact="$first_artifact"

run_clean_package "$temporary_root/second-build.log"
if ! cp -- "$primary_artifact" "$second_artifact" >/dev/null 2>&1; then
  fail "artifact-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi
restore_artifact="$second_artifact"

if ! cmp -s -- "$first_artifact" "$second_artifact"; then
  fail "reproducibility-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

if ! python3 - "$first_artifact" "$second_artifact" \
  >"$temporary_root/hash-check.log" 2>&1 <<'PY'
import hashlib
import hmac
import sys


def digest(path):
    result = hashlib.sha256()
    with open(path, "rb") as source:
        while True:
            chunk = source.read(1024 * 1024)
            if not chunk:
                return result.digest()
            result.update(chunk)


if not hmac.compare_digest(digest(sys.argv[1]), digest(sys.argv[2])):
    raise SystemExit(1)
PY
then
  fail "reproducibility-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

if ! python3 - "$second_artifact" "$repository_root" \
  >"$temporary_root/archive-check.log" 2>&1 <<'PY'
import getpass
import os
import re
import socket
import stat
import sys
from collections import Counter
from pathlib import Path
from zipfile import BadZipFile, ZIP_DEFLATED, ZipFile


def reject():
    raise SystemExit(1)


artifact = Path(sys.argv[1])
repository = Path(sys.argv[2])

approved_timestamps = {
    # ZIP's DOS timestamp stores the fixed 00:15:41Z project time at
    # two-second precision.
    (2026, 7, 31, 0, 15, 40),
    # These are the closed, reproducible source-entry timestamps in the
    # pinned SnakeYAML Engine 3.0.1 runtime JAR.
    (2025, 11, 13, 20, 37, 8),
    (2025, 11, 13, 20, 37, 22),
    (2025, 11, 13, 20, 37, 30),
}

allowed_maven_metadata = {
    "META-INF/maven/io.github.alloysp/fixtureprivacylint-cli/pom.xml",
    "META-INF/maven/io.github.alloysp/fixtureprivacylint-cli/pom.properties",
    "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.xml",
    "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.properties",
    "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.xml",
    "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.properties",
}

try:
    with ZipFile(artifact, "r") as archive:
        if archive.comment != b"" or archive.testzip() is not None:
            reject()

        entries = archive.infolist()
        names = [entry.filename for entry in entries]
        if not entries or any(count != 1 for count in Counter(names).values()):
            reject()

        contents = {}
        file_names = []
        directory_names = []

        for entry in entries:
            name = entry.filename
            if (
                not name
                or "\x00" in name
                or "\\" in name
                or name.startswith("/")
                or re.match(r"^[A-Za-z]:", name)
                or any(ord(character) < 0x20 or ord(character) == 0x7F for character in name)
            ):
                reject()
            try:
                name.encode("ascii")
            except UnicodeEncodeError:
                reject()

            components = name[:-1].split("/") if name.endswith("/") else name.split("/")
            if not components or any(component in {"", ".", ".."} for component in components):
                reject()
            if entry.date_time not in approved_timestamps:
                reject()
            if entry.comment != b"" or entry.compress_type != ZIP_DEFLATED:
                reject()
            if entry.flag_bits & 0x1:
                reject()
            if entry.external_attr:
                mode = entry.external_attr >> 16
                if mode and stat.S_ISLNK(mode):
                    reject()
            if entry.extra not in {b"", b"\xfe\xca\x00\x00"}:
                reject()
            if entry.extra == b"\xfe\xca\x00\x00" and name != "META-INF/MANIFEST.MF":
                reject()

            lowered = name.lower()
            uppered = name.upper()
            base = name.rsplit("/", 1)[-1]
            if (
                "dependency-reduced-pom" in lowered
                or lowered.endswith((".java", ".kt", ".kts", ".groovy", ".scala", ".jar"))
                or re.search(r"(?:^|/)(?:test|tests|test-fixtures?)(?:/|$)", lowered)
                or re.search(r"(?:Test|Tests|IT)(?:\$[^/]*)?\.class$", base)
                or re.search(r"(?:^|/)module-info\.class$", name, re.IGNORECASE)
                or uppered == "META-INF/INDEX.LIST"
                or (
                    uppered.startswith("META-INF/")
                    and (
                        uppered.rsplit("/", 1)[-1].endswith(
                            (".SF", ".DSA", ".RSA", ".EC")
                        )
                        or uppered.rsplit("/", 1)[-1].startswith("SIG-")
                    )
                )
            ):
                reject()

            if entry.is_dir():
                if not name.endswith("/") or entry.file_size != 0:
                    reject()
                directory_names.append(name)
                continue
            if name.endswith("/") or entry.file_size == 0:
                reject()

            data = archive.read(entry)
            if len(data) != entry.file_size:
                reject()
            contents[name] = data
            file_names.append(name)

            if name in {
                "META-INF/MANIFEST.MF",
                "META-INF/LICENSE",
                "dev/fixtureguard/cli/artifact-version.txt",
            }:
                continue
            if name in allowed_maven_metadata:
                continue
            if re.fullmatch(r"dev/fixtureguard/cli/(?:[^/]+/)*[^/]+\.class", name):
                continue
            if re.fullmatch(r"dev/fixtureguard/core/(?:[^/]+/)*[^/]+\.class", name):
                continue
            if re.fullmatch(r"org/snakeyaml/engine/(?:[^/]+/)*[^/]+\.class", name):
                continue
            if re.fullmatch(
                r"META-INF/services/[A-Za-z_$][A-Za-z0-9_$]*(?:\.[A-Za-z_$][A-Za-z0-9_$]*)*",
                name,
            ):
                try:
                    service_text = data.decode("utf-8", "strict")
                except UnicodeDecodeError:
                    reject()
                if "\r" in service_text or "\x00" in service_text:
                    reject()
                continue
            reject()

        if any(
            not any(file_name.startswith(directory_name) for file_name in file_names)
            for directory_name in directory_names
        ):
            reject()

        manifest_names = [name for name in names if name == "META-INF/MANIFEST.MF"]
        if len(manifest_names) != 1:
            reject()
        manifest = contents["META-INF/MANIFEST.MF"]
        if not manifest.endswith(b"\r\n\r\n"):
            reject()
        physical_lines = manifest.split(b"\r\n")
        if physical_lines[-2:] != [b"", b""]:
            reject()
        physical_lines = physical_lines[:-2]
        if b"" in physical_lines:
            reject()

        logical_lines = []
        for line in physical_lines:
            if b"\r" in line or b"\n" in line:
                reject()
            if line.startswith(b" "):
                if not logical_lines:
                    reject()
                logical_lines[-1] += line[1:]
            else:
                logical_lines.append(line)

        attributes = []
        for line in logical_lines:
            if b": " not in line:
                reject()
            key, value = line.split(b": ", 1)
            try:
                key_text = key.decode("ascii", "strict")
                value_text = value.decode("ascii", "strict")
            except UnicodeDecodeError:
                reject()
            attributes.append((key_text, value_text))

        expected_attributes = [
            ("Manifest-Version", "1.0"),
            ("Created-By", "Maven JAR Plugin 3.5.0"),
            ("Java-Version", "21"),
            ("Build-Jdk-Spec", "21"),
            ("Main-Class", "dev.fixtureguard.cli.FixturePrivacyLintCli"),
        ]
        if attributes != expected_attributes:
            reject()
        if sum(key.lower() == "main-class" for key, _ in attributes) != 1:
            reject()
        if any(key.lower() == "class-path" for key, _ in attributes):
            reject()

        if names.count("dev/fixtureguard/cli/FixturePrivacyLintCli.class") != 1:
            reject()
        if names.count("dev/fixtureguard/cli/artifact-version.txt") != 1:
            reject()
        if contents["dev/fixtureguard/cli/artifact-version.txt"] != b"0.1.0-SNAPSHOT\n":
            reject()
        if "dev/fixtureguard/core/report/CanonicalReportV1.class" not in contents:
            reject()
        if "dev/fixtureguard/core/report/CanonicalReportV1TextRenderer.class" not in contents:
            reject()
        if "dev/fixtureguard/core/report/CanonicalReportV1JsonRenderer.class" not in contents:
            reject()
        if "dev/fixtureguard/core/report/CanonicalReportV1SarifRenderer.class" not in contents:
            reject()
        if "org/snakeyaml/engine/v2/api/Load.class" not in contents:
            reject()

        license_names = [
            name
            for name in names
            if name.upper().startswith("META-INF/LICENSE")
        ]
        notice_names = [
            name
            for name in names
            if name.upper().startswith("META-INF/NOTICE")
        ]
        if license_names != ["META-INF/LICENSE"] or notice_names:
            reject()
        if contents["META-INF/LICENSE"] != (repository / "LICENSE").read_bytes():
            reject()

        combined = b"\x00".join(
            name.encode("ascii") + b"\x00" + contents[name]
            for name in file_names
        )
        forbidden_patterns = [
            rb"/home/",
            rb"/Users/",
            rb"/private/(?:var|tmp|home)/",
            rb"/workspace/",
            rb"[A-Za-z]:\\(?:Users|Documents and Settings)\\",
            rb"file:/",
            rb"\.git(?:/|\\)",
            rb"(?<![0-9A-Fa-f])[0-9A-Fa-f]{40}(?![0-9A-Fa-f])",
            rb"(?i)(?:build[-_. ]?(?:host|user|time)|built-by|"
            rb"user\.(?:name|home)|git\.(?:commit|revision))\s*[:=]",
            rb"(?<![0-9])\d{4}-\d{2}-\d{2}[T ][0-2]\d:[0-5]\d:[0-6]\d",
        ]
        if any(re.search(pattern, combined) for pattern in forbidden_patterns):
            reject()

        ambient_paths = {
            str(repository),
            os.getcwd(),
        }
        for key in (
            "HOME",
            "PWD",
            "OLDPWD",
            "GITHUB_WORKSPACE",
            "RUNNER_TEMP",
            "RUNNER_TOOL_CACHE",
        ):
            value = os.environ.get(key)
            if value:
                ambient_paths.add(value)
        for value in ambient_paths:
            encoded = value.encode("utf-8", "surrogateescape")
            if len(encoded) >= 4 and encoded in combined:
                reject()

        ambient_users = {getpass.getuser()}
        for key in ("USER", "LOGNAME", "USERNAME"):
            value = os.environ.get(key)
            if value:
                ambient_users.add(value)
        for value in ambient_users:
            username = value.encode("utf-8", "surrogateescape")
            if username and any(
                marker in combined
                for marker in (
                    b"/" + username + b"/",
                    b"\\" + username + b"\\",
                    b"Built-By: " + username,
                    b"Build-User: " + username,
                )
            ):
                reject()

        ambient_hosts = {socket.gethostname()}
        environment_hostname = os.environ.get("HOSTNAME")
        if environment_hostname:
            ambient_hosts.add(environment_hostname)
        for value in ambient_hosts:
            hostname = value.encode("utf-8", "surrogateescape")
            if (
                len(hostname) >= 8
                and hostname.lower() != b"localhost"
                and hostname in combined
            ):
                reject()
except (BadZipFile, KeyError, OSError, ValueError):
    reject()
PY
then
  fail "archive-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

runtime_directory="$temporary_root/runtime"
runtime_artifact="$runtime_directory/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
if ! mkdir -p -- "$runtime_directory/fixtures" >/dev/null 2>&1; then
  fail "environment-failure" "scripts/package-check.sh"
fi
if ! cp -- "$second_artifact" "$runtime_artifact" >/dev/null 2>&1; then
  fail "artifact-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

if ! python3 - "$runtime_directory" \
  >"$temporary_root/runtime-layout-check.log" 2>&1 <<'PY'
import sys
from pathlib import Path


directory = Path(sys.argv[1])
jars = sorted(path.name for path in directory.iterdir() if path.suffix == ".jar")
if jars != ["fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"]:
    raise SystemExit(1)
PY
then
  fail "artifact-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

write_literal() {
  local destination="$1"
  local value="$2"

  if ! {
    printf '%s' "$value" >"$destination"
  } 2>/dev/null; then
    fail "environment-failure" "scripts/package-check.sh"
  fi
}

empty_output="$temporary_root/expected-empty"
expected_version="$temporary_root/expected-version"
expected_malformed="$temporary_root/expected-malformed"
expected_clean_text="$temporary_root/expected-clean-text"
expected_clean_json="$temporary_root/expected-clean-json"
expected_clean_sarif="$temporary_root/expected-clean-sarif"
expected_failing_text="$temporary_root/expected-failing-text"
expected_failing_json="$temporary_root/expected-failing-json"
expected_failing_sarif="$temporary_root/expected-failing-sarif"
expected_unavailable="$temporary_root/expected-unavailable"
expected_invalid_configuration="$temporary_root/expected-invalid-configuration"
expected_invalid_waiver="$temporary_root/expected-invalid-waiver"
expected_invalid_input="$temporary_root/expected-invalid-input"

write_literal "$empty_output" ""
write_literal \
  "$expected_version" \
  $'fixtureguard.version.v1 artifactVersion=0.1.0-SNAPSHOT\n'
write_literal \
  "$expected_malformed" \
  $'fixtureguard.diagnostic.v1 category=malformed-usage\n'
write_literal \
  "$expected_clean_text" \
  $'fixtureguard.text.v1 outcome=clean\n'
write_literal \
  "$expected_clean_json" \
  $'{"schema":"fixtureguard.report.v1","findings":[]}\n'
write_literal \
  "$expected_clean_sarif" \
  $'{"version":"2.1.0","$schema":"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json","runs":[{"tool":{"driver":{"name":"FixtureGuard","rules":[],"isComprehensive":false,"properties":{"fixtureguardSarifMapping":"fixtureguard.sarif.v1"}}},"newlineSequences":["\\r\\n","\\r","\\n"],"columnKind":"unicodeCodePoints","results":[]}]}\n'
write_literal \
  "$expected_failing_text" \
  $'fixtureguard.text.v1 outcome=failing\nfinding detectorId="email" severity="error" path="fixtures/input.txt" line=1 column=1 fingerprint="fgfp1:b2307c00d806fbc6b0ffd588ffe05899bd9bcba09f493175e35b8624101313e3" waiverState="unwaived" message="Potential email candidate"\n'
write_literal \
  "$expected_failing_json" \
  $'{"schema":"fixtureguard.report.v1","findings":[{"detectorId":"email","severity":"error","path":"fixtures/input.txt","line":1,"column":1,"fingerprint":"fgfp1:b2307c00d806fbc6b0ffd588ffe05899bd9bcba09f493175e35b8624101313e3","waiverState":"unwaived","message":"Potential email candidate"}]}\n'
write_literal \
  "$expected_failing_sarif" \
  $'{"version":"2.1.0","$schema":"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/schemas/sarif-schema-2.1.0.json","runs":[{"tool":{"driver":{"name":"FixtureGuard","rules":[{"id":"email","shortDescription":{"text":"Potential email candidate"},"defaultConfiguration":{"enabled":true,"level":"error"}}],"isComprehensive":false,"properties":{"fixtureguardSarifMapping":"fixtureguard.sarif.v1"}}},"newlineSequences":["\\r\\n","\\r","\\n"],"columnKind":"unicodeCodePoints","results":[{"ruleId":"email","ruleIndex":0,"level":"error","message":{"text":"Potential email candidate"},"locations":[{"physicalLocation":{"artifactLocation":{"uri":"fixtures/input.txt"},"region":{"startLine":1,"startColumn":1,"endColumn":1}}}],"partialFingerprints":{"fixtureguard/fgfp/v1":"fgfp1:b2307c00d806fbc6b0ffd588ffe05899bd9bcba09f493175e35b8624101313e3"},"suppressions":[],"properties":{"fixtureguardWaiverState":"unwaived"}}]}]}\n'
write_literal \
  "$expected_unavailable" \
  $'fixtureguard.diagnostic.v1 category=unavailable-input path="missing.yml"\n'
write_literal \
  "$expected_invalid_configuration" \
  $'fixtureguard.diagnostic.v1 category=invalid-configuration\n'
write_literal \
  "$expected_invalid_waiver" \
  $'fixtureguard.diagnostic.v1 category=invalid-waiver\n'
write_literal \
  "$expected_invalid_input" \
  $'fixtureguard.diagnostic.v1 category=invalid-input\n'

write_literal \
  "$runtime_directory/fixtureguard-clean.yml" \
  $'schema: fixtureguard.config.v1\npaths: ["fixtures/clean.txt"]\ndetectors: [email]\n'
write_literal \
  "$runtime_directory/fixtureguard-failing.yml" \
  $'schema: fixtureguard.config.v1\npaths: ["fixtures/input.txt"]\ndetectors: [email]\n'
write_literal \
  "$runtime_directory/fixtureguard-waiver.yml" \
  $'schema: fixtureguard.config.v1\npaths: ["fixtures/clean.txt"]\ndetectors: [email]\nwaiverFile: "waiver.yml"\n'
write_literal \
  "$runtime_directory/fixtures/clean.txt" \
  $'synthetic placeholder\n'

if ! {
  printf '%s@fixture.dev\n' "$privacy_marker" \
    >"$runtime_directory/fixtures/input.txt"
} 2>"$temporary_root/synthetic-input.log"; then
  fail "environment-failure" "scripts/package-check.sh"
fi

if ! {
  printf \
    'schema: fixtureguard.config.v1\npaths: ["fixtures/clean.txt"]\ndetectors: [email]\naccess_token: "%s"\n' \
    "$privacy_marker" \
    >"$runtime_directory/fixtureguard-invalid.yml"
} 2>"$temporary_root/synthetic-invalid-configuration.log"; then
  fail "environment-failure" "scripts/package-check.sh"
fi

if ! {
  printf \
    'schema: fixtureguard.waivers.v1\nwaivers:\n  - fingerprint: "fgfp1:%s"\n    reason: "%s"\n    expiry: "%s"\n' \
    "$(printf '0%.0s' {1..64})" \
    "$privacy_marker" \
    "$privacy_marker" \
    >"$runtime_directory/waiver.yml"
} 2>"$temporary_root/synthetic-invalid-waiver.log"; then
  fail "environment-failure" "scripts/package-check.sh"
fi

if ! {
  printf \
    'schema: fixtureguard.config.v1\npaths: ["fixtures/clean.txt"\n%s\n' \
    "$privacy_marker" \
    >"$runtime_directory/fixtureguard-invalid-input.yml"
} 2>"$temporary_root/synthetic-invalid-input.log"; then
  fail "environment-failure" "scripts/package-check.sh"
fi

run_vector() {
  local expected_exit="$1"
  local expected_stdout="$2"
  local expected_stderr="$3"
  local vector_name="$4"
  local actual_stdout="$temporary_root/${vector_name}.stdout"
  local actual_stderr="$temporary_root/${vector_name}.stderr"
  local actual_exit
  shift 4

  if {
    (
      CDPATH= cd -- "$runtime_directory" &&
        env \
          -u CLASSPATH \
          -u JAVA_TOOL_OPTIONS \
          -u JDK_JAVA_OPTIONS \
          -u _JAVA_OPTIONS \
          java \
            -jar \
            fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar \
            "$@"
    ) >"$actual_stdout" 2>"$actual_stderr"
  } 2>/dev/null; then
    actual_exit=0
  else
    actual_exit=$?
  fi

  if [[ "$actual_exit" -ne "$expected_exit" ]] ||
    ! cmp -s -- "$actual_stdout" "$expected_stdout" ||
    ! cmp -s -- "$actual_stderr" "$expected_stderr"; then
    fail "runtime-contract-failure" \
      "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
  fi
}

run_vector 0 "$expected_version" "$empty_output" "version" version
run_vector \
  2 \
  "$empty_output" \
  "$expected_malformed" \
  "malformed-format" \
  check \
  --config \
  fixtureguard-clean.yml \
  --format \
  JSON
run_vector \
  2 \
  "$empty_output" \
  "$expected_malformed" \
  "malformed-canary" \
  check \
  --config \
  "/$privacy_marker" \
  --format \
  JSON
run_vector \
  0 \
  "$expected_clean_text" \
  "$empty_output" \
  "clean-omitted" \
  check \
  --config \
  fixtureguard-clean.yml
run_vector \
  0 \
  "$expected_clean_text" \
  "$empty_output" \
  "clean-text" \
  check \
  --config \
  fixtureguard-clean.yml \
  --format \
  text
run_vector \
  0 \
  "$expected_clean_json" \
  "$empty_output" \
  "clean-json" \
  check \
  --config \
  fixtureguard-clean.yml \
  --format \
  json
run_vector \
  0 \
  "$expected_clean_sarif" \
  "$empty_output" \
  "clean-sarif" \
  check \
  --config \
  fixtureguard-clean.yml \
  --format \
  sarif
run_vector \
  1 \
  "$expected_failing_text" \
  "$empty_output" \
  "failing-omitted" \
  check \
  --config \
  fixtureguard-failing.yml
run_vector \
  1 \
  "$expected_failing_text" \
  "$empty_output" \
  "failing-text" \
  check \
  --config \
  fixtureguard-failing.yml \
  --format \
  text
run_vector \
  1 \
  "$expected_failing_json" \
  "$empty_output" \
  "failing-json" \
  check \
  --config \
  fixtureguard-failing.yml \
  --format \
  json
run_vector \
  1 \
  "$expected_failing_sarif" \
  "$empty_output" \
  "failing-sarif" \
  check \
  --config \
  fixtureguard-failing.yml \
  --format \
  sarif
run_vector \
  2 \
  "$empty_output" \
  "$expected_unavailable" \
  "unavailable" \
  check \
  --config \
  missing.yml \
  --format \
  sarif
run_vector \
  2 \
  "$empty_output" \
  "$expected_invalid_configuration" \
  "invalid-configuration" \
  check \
  --config \
  fixtureguard-invalid.yml \
  --format \
  json
run_vector \
  2 \
  "$empty_output" \
  "$expected_invalid_waiver" \
  "invalid-waiver" \
  check \
  --config \
  fixtureguard-waiver.yml \
  --format \
  text
run_vector \
  2 \
  "$empty_output" \
  "$expected_invalid_input" \
  "invalid-input" \
  check \
  --config \
  fixtureguard-invalid-input.yml \
  --format \
  sarif

if ! assert_privacy_absent \
  "$temporary_root"/*.stdout \
  "$temporary_root"/*.stderr \
  "$temporary_root"/*.log; then
  fail "runtime-contract-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

if ! cp -- "$second_artifact" "$primary_artifact" >/dev/null 2>&1; then
  fail "artifact-failure" \
    "fixtureguard-cli/target/fixtureprivacylint-cli-0.1.0-SNAPSHOT.jar"
fi

if ! rm -rf -- "$temporary_root" >/dev/null 2>&1; then
  fail "environment-failure" "scripts/package-check.sh"
fi
temporary_root=""

printf 'fixtureguard.package-check.v1 outcome=pass\n'

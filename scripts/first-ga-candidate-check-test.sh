#!/usr/bin/env bash

set +x
set +v
set -Eeuo pipefail
IFS=$'\n\t'
export LANG=C
export LC_ALL=C
export TZ=UTC
export GIT_CONFIG_GLOBAL=/dev/null
export GIT_CONFIG_NOSYSTEM=1
umask 077

readonly runner_source=${1:-scripts/first-ga-candidate-check.sh}
readonly git_command_guard=scripts/first-ga-git-command-guard.py

fail() {
  printf 'first-ga-candidate-check-test: FAIL: %s\n' "$1" >&2
  exit 1
}

exact_output() {
  python3 - "$1" "$2" <<'PY'
import sys
from pathlib import Path

expected = sys.argv[2].encode("ascii") + b"\n"
raise SystemExit(0 if Path(sys.argv[1]).read_bytes() == expected else 1)
PY
}

if [[ -L $runner_source || ! -f $runner_source ]]; then
  fail 'runner source unavailable'
fi
if [[ -L $git_command_guard || ! -f $git_command_guard ]]; then
  fail 'Git command guard unavailable'
fi
if ! test_root=$(mktemp -d "${TMPDIR:-/tmp}/fixtureguard-first-ga-candidate-test.XXXXXXXX"); then
  fail 'temporary root unavailable'
fi
case "$test_root" in
  /*)
    ;;
  *)
    fail 'temporary root is not absolute'
    ;;
esac
if [[ $(stat -c '%a' -- "$test_root" 2>/dev/null) != 700 ]]; then
  fail 'temporary root mode invalid'
fi

cleanup() {
  local status=$?
  trap - EXIT HUP INT TERM
  if [[ -d $test_root && ! -L $test_root ]]; then
    for home in "$test_root"/*/sign-home "$test_root"/*/verify-home; do
      if [[ -d $home && ! -L $home ]]; then
        gpgconf --homedir "$home" --kill all >/dev/null 2>&1 || true
      fi
    done
    chmod -R u+rwX -- "$test_root" >/dev/null 2>&1 || true
    rm -rf -- "$test_root" >/dev/null 2>&1 || true
  fi
  exit "$status"
}
trap cleanup EXIT HUP INT TERM

validator="$test_root/validator.py"
if ! awk '
  /^# FIXTUREGUARD_CANDIDATE_PYTHON_BEGIN$/ { inside=1; next }
  /^# FIXTUREGUARD_CANDIDATE_PYTHON_END$/ { inside=0; found=1; next }
  inside { print }
  END { if (!found) exit 1 }
' "$runner_source" >"$validator"; then
  fail 'embedded validator extraction failed'
fi
chmod 600 -- "$validator"
if ! python3 -m py_compile "$validator" >/dev/null 2>&1; then
  fail 'embedded validator syntax invalid'
fi

artifact_result="$test_root/artifact-result"
if ! python3 - "$validator" "$test_root/artifact-tests" >"$artifact_result" 2>"$test_root/artifact-errors" <<'PY'
import hashlib
import os
import re
import shutil
import stat
import subprocess
import sys
import tempfile
import warnings
import zipfile
from pathlib import Path

validator = Path(sys.argv[1])
root = Path(sys.argv[2])
root.mkdir(mode=0o700)
VERSION = "1.0.0"
GROUP = "io.github.alloysp"
PREFIX = "io/github/alloysp"
BASE = (
    f"{PREFIX}/fixtureprivacylint-parent/{VERSION}/fixtureprivacylint-parent-{VERSION}.pom",
    f"{PREFIX}/fixtureprivacylint-core/{VERSION}/fixtureprivacylint-core-{VERSION}.pom",
    f"{PREFIX}/fixtureprivacylint-core/{VERSION}/fixtureprivacylint-core-{VERSION}.jar",
    f"{PREFIX}/fixtureprivacylint-core/{VERSION}/fixtureprivacylint-core-{VERSION}-sources.jar",
    f"{PREFIX}/fixtureprivacylint-core/{VERSION}/fixtureprivacylint-core-{VERSION}-javadoc.jar",
    f"{PREFIX}/fixtureprivacylint-maven-plugin/{VERSION}/fixtureprivacylint-maven-plugin-{VERSION}.pom",
    f"{PREFIX}/fixtureprivacylint-maven-plugin/{VERSION}/fixtureprivacylint-maven-plugin-{VERSION}.jar",
    f"{PREFIX}/fixtureprivacylint-maven-plugin/{VERSION}/fixtureprivacylint-maven-plugin-{VERSION}-sources.jar",
    f"{PREFIX}/fixtureprivacylint-maven-plugin/{VERSION}/fixtureprivacylint-maven-plugin-{VERSION}-javadoc.jar",
)
positives = 0
expected_red = 0
wrong_green = 0
wrong_green_labels = []


def run(mode, *arguments):
    return subprocess.run(
        [sys.executable, str(validator), mode, *(str(value) for value in arguments)],
        stdin=subprocess.DEVNULL,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        check=False,
    ).returncode


def positive(label, mode, *arguments):
    global positives
    if run(mode, *arguments) != 0:
        raise RuntimeError("positive failed: " + label)
    positives += 1


def red(label, mode, *arguments):
    global expected_red, wrong_green
    expected_red += 1
    if run(mode, *arguments) == 0:
        wrong_green += 1
        wrong_green_labels.append(label)


def write_zip(path, files, *, compression=zipfile.ZIP_STORED, timestamp=(2026, 7, 31, 0, 15, 40)):
    path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(path, "w", compression=compression) as archive:
        for name in sorted(files):
            data = files[name]
            info = zipfile.ZipInfo(name, timestamp)
            info.create_system = 3
            info.compress_type = compression
            info.external_attr = (stat.S_IFREG | 0o644) << 16
            archive.writestr(info, data)


metadata = """
  <name>{name}</name>
  <description>Java 21 build for the local-first FixturePrivacyLint checker.</description>
  <url>https://github.com/AlloysP/fixtureprivacylint</url>
  <licenses><license><name>Apache License, Version 2.0</name><url>https://www.apache.org/licenses/LICENSE-2.0.txt</url><distribution>repo</distribution></license></licenses>
  <developers><developer><id>AlloysP</id><name>AlloysP</name><url>https://github.com/AlloysP</url></developer></developers>
  <scm><connection>scm:git:https://github.com/AlloysP/fixtureprivacylint.git</connection><developerConnection>scm:git:ssh://git@github.com/AlloysP/fixtureprivacylint.git</developerConnection><url>https://github.com/AlloysP/fixtureprivacylint</url></scm>
"""


def pom(artifact, packaging, dependencies="", parent=False):
    parent_xml = ""
    if parent:
        parent_xml = f"<parent><groupId>{GROUP}</groupId><artifactId>fixtureprivacylint-parent</artifactId><version>{VERSION}</version></parent>"
    return (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<project xmlns="http://maven.apache.org/POM/4.0.0">'
        '<modelVersion>4.0.0</modelVersion>'
        + parent_xml
        + f'<groupId>{GROUP}</groupId><artifactId>{artifact}</artifactId><version>{VERSION}</version>'
        + f'<packaging>{packaging}</packaging>'
        + metadata.format(name={
            "fixtureprivacylint-parent": "FixturePrivacyLint Parent",
            "fixtureprivacylint-core": "FixturePrivacyLint Core",
            "fixtureprivacylint-maven-plugin": "FixturePrivacyLint Maven Plugin",
            "fixtureprivacylint-cli": "FixturePrivacyLint CLI",
        }[artifact])
        + dependencies
        + '</project>\n'
    ).encode("utf-8")


core_dependencies = """
<dependencies><dependency><groupId>org.snakeyaml</groupId><artifactId>snakeyaml-engine</artifactId><version>3.0.1</version><scope>compile</scope></dependency></dependencies>
"""
plugin_dependencies = """
<dependencies>
<dependency><groupId>io.github.alloysp</groupId><artifactId>fixtureprivacylint-core</artifactId><version>1.0.0</version><scope>compile</scope></dependency>
<dependency><groupId>org.apache.maven</groupId><artifactId>maven-plugin-api</artifactId><version>3.9.16</version><scope>provided</scope></dependency>
<dependency><groupId>org.apache.maven</groupId><artifactId>maven-core</artifactId><version>3.9.16</version><scope>provided</scope></dependency>
<dependency><groupId>org.apache.maven.plugin-tools</groupId><artifactId>maven-plugin-annotations</artifactId><version>3.15.2</version><scope>provided</scope></dependency>
</dependencies>
"""


def properties(artifact):
    return f"artifactId={artifact}\ngroupId={GROUP}\nversion={VERSION}\n".encode("ascii")


snake_pom = b"""<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion><groupId>org.snakeyaml</groupId><artifactId>snakeyaml-engine</artifactId><version>3.0.1</version></project>
"""
snake_properties = b"artifactId=snakeyaml-engine\ngroupId=org.snakeyaml\nversion=3.0.1\n"


def create_fixture(destination):
    source = destination / "source"
    build = destination / "build"
    core_java = source / "fixtureguard-core/src/main/java/dev/fixtureguard/core/report/CanonicalReportV1.java"
    plugin_java = source / "fixtureguard-maven-plugin/src/main/java/dev/fixtureguard/maven/FixtureGuardCheckMojo.java"
    core_java.parent.mkdir(parents=True)
    plugin_java.parent.mkdir(parents=True)
    (source / "LICENSE").write_bytes(b"Apache License synthetic fixture\n")
    core_java.write_text("package dev.fixtureguard.core.report; public final class CanonicalReportV1 {}\n", "utf-8")
    plugin_java.write_text("package dev.fixtureguard.maven; public final class FixtureGuardCheckMojo {}\n", "utf-8")
    (build / "target").mkdir(parents=True)
    (build / "fixtureguard-core/target").mkdir(parents=True)
    (build / "fixtureguard-maven-plugin/target").mkdir(parents=True)
    (build / "fixtureguard-cli/target").mkdir(parents=True)
    (build / "target/flattened-pom.xml").write_bytes(pom("fixtureprivacylint-parent", "pom"))
    core_pom = pom("fixtureprivacylint-core", "jar", core_dependencies, parent=True)
    plugin_pom = pom("fixtureprivacylint-maven-plugin", "maven-plugin", plugin_dependencies, parent=True)
    cli_dependencies = "<dependencies><dependency><groupId>io.github.alloysp</groupId><artifactId>fixtureprivacylint-core</artifactId><version>1.0.0</version><scope>compile</scope></dependency></dependencies>"
    cli_pom = pom("fixtureprivacylint-cli", "jar", cli_dependencies, parent=True)
    (build / "fixtureguard-core/target/flattened-pom.xml").write_bytes(core_pom)
    (build / "fixtureguard-maven-plugin/target/flattened-pom.xml").write_bytes(plugin_pom)
    (build / "fixtureguard-cli/target/flattened-pom.xml").write_bytes(cli_pom)
    manifest = b"Manifest-Version: 1.0\r\nCreated-By: synthetic\r\n\r\n"
    write_zip(build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}.jar", {
        "META-INF/MANIFEST.MF": manifest,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.xml": core_pom,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.properties": properties("fixtureprivacylint-core"),
        "dev/fixtureguard/core/report/CanonicalReportV1.class": b"synthetic-core-class",
    })
    descriptor = b"""<plugin><groupId>io.github.alloysp</groupId><artifactId>fixtureprivacylint-maven-plugin</artifactId><version>1.0.0</version><mojos><mojo><goal>check</goal><parameters><parameter><name>config</name><type>java.lang.String</type><required>false</required><editable>true</editable><description/></parameter><parameter><name>project</name><type>org.apache.maven.project.MavenProject</type><required>true</required><editable>false</editable><description/></parameter></parameters><configuration><config implementation="java.lang.String">${fixtureprivacylint.config}</config><project implementation="org.apache.maven.project.MavenProject" default-value="${project}"/></configuration></mojo></mojos><dependencies><dependency><groupId>io.github.alloysp</groupId><artifactId>fixtureprivacylint-core</artifactId><type>jar</type><version>1.0.0</version></dependency><dependency><groupId>org.snakeyaml</groupId><artifactId>snakeyaml-engine</artifactId><type>jar</type><version>3.0.1</version></dependency></dependencies></plugin>"""
    write_zip(build / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}.jar", {
        "META-INF/MANIFEST.MF": manifest,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-maven-plugin/pom.xml": plugin_pom,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-maven-plugin/pom.properties": properties("fixtureprivacylint-maven-plugin"),
        "META-INF/maven/plugin.xml": descriptor,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-maven-plugin/plugin-help.xml": b"<plugin><groupId>io.github.alloysp</groupId><artifactId>fixtureprivacylint-maven-plugin</artifactId><version>1.0.0</version></plugin>",
        "dev/fixtureguard/maven/FixtureGuardCheckMojo.class": b"synthetic-plugin-class",
    })
    cli_manifest = (
        b"Manifest-Version: 1.0\r\n"
        b"Created-By: Maven JAR Plugin 3.5.0\r\n"
        b"Java-Version: 21\r\n"
        b"Build-Jdk-Spec: 21\r\n"
        b"Main-Class: dev.fixtureguard.cli.FixturePrivacyLintCli\r\n\r\n"
    )
    write_zip(build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar", {
        "META-INF/MANIFEST.MF": cli_manifest,
        "META-INF/LICENSE": (source / "LICENSE").read_bytes(),
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-cli/pom.xml": cli_pom,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-cli/pom.properties": properties("fixtureprivacylint-cli"),
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.xml": core_pom,
        "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.properties": properties("fixtureprivacylint-core"),
        "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.xml": snake_pom,
        "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.properties": snake_properties,
        "dev/fixtureguard/cli/FixturePrivacyLintCli.class": b"synthetic-cli-class",
        "dev/fixtureguard/cli/artifact-version.txt": b"1.0.0\n",
        "dev/fixtureguard/core/report/CanonicalReportV1.class": b"synthetic-report-class",
        "dev/fixtureguard/core/report/CanonicalReportV1TextRenderer.class": b"synthetic-text-class",
        "dev/fixtureguard/core/report/CanonicalReportV1JsonRenderer.class": b"synthetic-json-class",
        "dev/fixtureguard/core/report/CanonicalReportV1SarifRenderer.class": b"synthetic-sarif-class",
        "org/snakeyaml/engine/v2/api/Load.class": b"synthetic-snakeyaml-class",
    })
    dependency = destination / "dependency.jar"
    write_zip(dependency, {
        "META-INF/MANIFEST.MF": manifest,
        "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.xml": snake_pom,
        "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.properties": snake_properties,
        "org/snakeyaml/engine/v2/api/Load.class": b"synthetic-snakeyaml-class",
    })
    write_zip(build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-sources.jar", {
        "META-INF/MANIFEST.MF": manifest,
        "dev/fixtureguard/core/report/CanonicalReportV1.java": core_java.read_bytes(),
    })
    write_zip(build / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}-sources.jar", {
        "META-INF/MANIFEST.MF": manifest,
        "dev/fixtureguard/maven/FixtureGuardCheckMojo.java": plugin_java.read_bytes(),
    })
    common_docs = {
        "META-INF/MANIFEST.MF": manifest,
        "index.html": b"<!-- Generated by javadoc (21) -->" + b"x" * 9000,
        "element-list": b"dev.fixtureguard\n",
    }
    for index in range(7):
        common_docs[f"synthetic-{index}.html"] = b"<!-- Generated by javadoc (21) -->" + b"y" * 7000
    core_docs = dict(common_docs)
    core_docs["dev/fixtureguard/core/report/CanonicalReportV1.html"] = (
        b'<!-- Generated by javadoc (21) --><input type="text" id="search-input" placeholder="Search">'
        + b"c" * 7000
    )
    plugin_docs = dict(common_docs)
    plugin_docs["dev/fixtureguard/maven/FixtureGuardCheckMojo.html"] = (
        b'<!-- Generated by javadoc (21) --><input type="text" id="search-input" placeholder="Search">'
        + b"p" * 7000
    )
    write_zip(build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-javadoc.jar", core_docs)
    write_zip(build / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}-javadoc.jar", plugin_docs)
    return source, build, dependency


fixture_one = root / "fixture-one"
fixture_two = root / "fixture-two"
source_one, build_one, dependency_one = create_fixture(fixture_one)
source_two, build_two, dependency_two = create_fixture(fixture_two)
layout_one = root / "layout-one"
layout_two = root / "layout-two"
github_one = root / "github-one"
github_two = root / "github-two"
for path in (layout_one, layout_two, github_one, github_two):
    path.mkdir()
positive("prepare-one", "prepare", build_one, source_one, dependency_one, layout_one, github_one)
positive("prepare-two", "prepare", build_two, source_two, dependency_two, layout_two, github_two)
for layout in (layout_one, layout_two):
    for relative in BASE:
        Path(str(layout / relative) + ".asc").write_bytes(b"synthetic-signature\n")
archive_one = root / "central-one.zip"
archive_two = root / "central-two.zip"
positive("finish-one", "finish", layout_one, github_one, archive_one)
positive("finish-two", "finish", layout_two, github_two, archive_two)
positive("compare", "compare", layout_one, github_one, layout_two, github_two)
positive("archive", "verify-archive", layout_one, archive_one)
privacy_case = root / "privacy-oracle"
privacy_case.mkdir()
privacy_marker = privacy_case / "privacy-marker"
privacy_passphrase = privacy_case / "passphrase"
privacy_clean = privacy_case / "clean-output"
privacy_leaked = privacy_case / "leaked-output"
privacy_marker.write_bytes(b"synthetic-private-marker-closed-oracle")
privacy_passphrase.write_bytes(b"synthetic-private-passphrase-closed-oracle")
privacy_clean.write_bytes(b"synthetic public output\n")
privacy_leaked.write_bytes(b"prefix:" + privacy_passphrase.read_bytes() + b":suffix")
positive("privacy-clean", "privacy", privacy_marker, privacy_passphrase, privacy_clean)
red("privacy-secret-injected", "privacy", privacy_marker, privacy_passphrase, privacy_leaked)


def mutated_fixture(label, mutator):
    case = root / ("prepare-red-" + label)
    shutil.copytree(fixture_one, case)
    mutator(case / "source", case / "build")
    layout = case / "layout"
    github = case / "github"
    layout.mkdir()
    github.mkdir()
    red(label, "prepare", case / "build", case / "source", case / "dependency.jar", layout, github)


mutated_fixture("missing-parent-pom", lambda source, build: (build / "target/flattened-pom.xml").unlink())
mutated_fixture("wrong-version", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    (build / "target/flattened-pom.xml").read_bytes().replace(b"1.0.0", b"2.0.0")
))
mutated_fixture("snapshot-version", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    (build / "target/flattened-pom.xml").read_bytes().replace(b"1.0.0", b"1.0.0-SNAPSHOT")
))
mutated_fixture("unresolved-version", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    (build / "target/flattened-pom.xml").read_bytes().replace(b"1.0.0", b"${revision}")
))
mutated_fixture("duplicate-version", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    (build / "target/flattened-pom.xml").read_bytes().replace(b"</version>", b"</version><version>1.0.0</version>", 1)
))
mutated_fixture("wrong-gav", lambda source, build: (build / "fixtureguard-core/target/flattened-pom.xml").write_bytes(
    (build / "fixtureguard-core/target/flattened-pom.xml").read_bytes().replace(b"fixtureprivacylint-core", b"fixtureguard-other")
))
mutated_fixture("cli-central-pom", lambda source, build: (build / "fixtureguard-core/target/flattened-pom.xml").write_bytes(
    (build / "fixtureguard-core/target/flattened-pom.xml").read_bytes().replace(b"FixturePrivacyLint Core", b"fixtureprivacylint-cli")
))
mutated_fixture("missing-developer", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    re.sub(rb"<developers>.*?</developers>", b"", (build / "target/flattened-pom.xml").read_bytes(), flags=re.S)
))
mutated_fixture("developer-email", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    (build / "target/flattened-pom.xml").read_bytes().replace(b"</developer>", b"<email>synthetic@example.invalid</email></developer>")
))
mutated_fixture("wrong-scm", lambda source, build: (build / "target/flattened-pom.xml").write_bytes(
    (build / "target/flattened-pom.xml").read_bytes().replace(b"AlloysP/fixtureprivacylint", b"example/other")
))
mutated_fixture("wrong-core-dependency", lambda source, build: (build / "fixtureguard-core/target/flattened-pom.xml").write_bytes(
    (build / "fixtureguard-core/target/flattened-pom.xml").read_bytes().replace(b"3.0.1", b"3.0.2")
))
mutated_fixture("missing-source", lambda source, build: (source / "fixtureguard-core/src/main/java/dev/fixtureguard/core/report/CanonicalReportV1.java").unlink())
mutated_fixture("mismatched-source", lambda source, build: (source / "fixtureguard-core/src/main/java/dev/fixtureguard/core/report/CanonicalReportV1.java").write_text("different\n", "utf-8"))


def add_source_descriptor(source, build):
    jar = build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-sources.jar"
    with zipfile.ZipFile(jar, "a") as archive:
        archive.writestr("META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.xml", b"synthetic")


mutated_fixture("source-maven-descriptor", add_source_descriptor)
mutated_fixture("empty-javadoc", lambda source, build: write_zip(
    build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-javadoc.jar", {"README": b"placeholder"}
))
mutated_fixture("placeholder-javadoc", lambda source, build: write_zip(
    build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-javadoc.jar",
    {"index.html": b"placeholder", "element-list": b"placeholder", "dev/fixtureguard/core/report/CanonicalReportV1.html": b"placeholder"}
))


def remove_zip_entry(path, entry):
    with zipfile.ZipFile(path, "r") as archive:
        files = {info.filename: archive.read(info) for info in archive.infolist() if not info.is_dir() and info.filename != entry}
    write_zip(path, files)


mutated_fixture("missing-core-class", lambda source, build: remove_zip_entry(
    build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}.jar", "dev/fixtureguard/core/report/CanonicalReportV1.class"
))


def rewrite_zip_entry(path, entry, data):
    with zipfile.ZipFile(path, "r") as archive:
        files = {info.filename: archive.read(info) for info in archive.infolist() if not info.is_dir()}
    files[entry] = data
    write_zip(path, files)


mutated_fixture("wrong-pom-properties", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}.jar",
    "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.properties", b"version=2.0.0\n"
))
def add_unauthorized_plugin_expression(source, build):
    path = build / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}.jar"
    with zipfile.ZipFile(path, "r") as archive:
        descriptor = archive.read("META-INF/maven/plugin.xml")
    rewrite_zip_entry(
        path,
        "META-INF/maven/plugin.xml",
        descriptor.replace(b"</plugin>", b"<unexpected>${unauthorized}</unexpected></plugin>", 1),
    )


mutated_fixture("wrong-plugin-descriptor", add_unauthorized_plugin_expression)


def mix_plugin_root_version(source, build):
    path = build / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}.jar"
    with zipfile.ZipFile(path, "r") as archive:
        descriptor = archive.read("META-INF/maven/plugin.xml")
    rewrite_zip_entry(
        path,
        "META-INF/maven/plugin.xml",
        descriptor.replace(b"<version>1.0.0</version>", b"<version>0.1.0-SNAPSHOT</version>", 1),
    )


mutated_fixture("mixed-plugin-root-version", mix_plugin_root_version)
mutated_fixture("wrong-cli-version", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "dev/fixtureguard/cli/artifact-version.txt", b"2.0.0\n"
))
mutated_fixture("wrong-cli-embedded-core-version", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "META-INF/maven/io.github.alloysp/fixtureprivacylint-core/pom.properties", b"artifactId=fixtureprivacylint-core\ngroupId=io.github.alloysp\nversion=0.1.0-SNAPSHOT\n"
))
mutated_fixture("wrong-cli-manifest", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "META-INF/MANIFEST.MF", b"Manifest-Version: 1.0\r\n\r\n"
))
mutated_fixture("missing-snakeyaml-load", lambda source, build: remove_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "org/snakeyaml/engine/v2/api/Load.class",
))
mutated_fixture("wrong-snakeyaml-metadata", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.properties",
    b"artifactId=snakeyaml-engine\ngroupId=org.snakeyaml\nversion=3.0.2\n",
))
mutated_fixture("foreign-cli-class", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "org/example/Foreign.class",
    b"synthetic-foreign-class",
))
mutated_fixture("nested-cli-artifact", lambda source, build: rewrite_zip_entry(
    build / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar",
    "nested/synthetic.jar",
    b"synthetic-nested-artifact",
))


def finish_case(label, mutate):
    case = root / ("finish-red-" + label)
    layout = case / "layout"
    github = case / "github"
    shutil.copytree(layout_one, layout)
    shutil.copytree(github_one, github)
    mutate(layout, github)
    red(label, "finish", layout, github, case / "central.zip")


finish_case("missing-payload", lambda layout, github: (layout / BASE[2]).unlink())
finish_case("extra-central-file", lambda layout, github: (layout / "extra.txt").write_text("extra", "ascii"))
finish_case("missing-signature", lambda layout, github: Path(str(layout / BASE[0]) + ".asc").unlink())
finish_case("extra-signature", lambda layout, github: (layout / "extra.asc").write_text("extra", "ascii"))
finish_case("missing-checksum", lambda layout, github: Path(str(layout / BASE[0]) + ".sha1").unlink())
finish_case("extra-checksum", lambda layout, github: Path(str(layout / BASE[0]) + ".sha384").write_text("0" * 96, "ascii"))
finish_case("extra-sha512-sidecar", lambda layout, github: Path(str(layout / BASE[0]) + ".sha512").write_text("0" * 128, "ascii"))
finish_case("mismatched-checksum", lambda layout, github: Path(str(layout / BASE[0]) + ".sha256").write_text("0" * 64, "ascii"))
finish_case("bad-cli-checksum-grammar", lambda layout, github: (github / f"fixtureprivacylint-cli-{VERSION}.jar.sha256").write_text("0" * 64 + " " + f"fixtureprivacylint-cli-{VERSION}.jar\n", "ascii"))
finish_case("extra-github-file", lambda layout, github: (github / "extra.txt").write_text("extra", "ascii"))
finish_case("private-key-marker", lambda layout, github: Path(str(layout / BASE[0]) + ".asc").write_text('-----BEGIN PGP PRIV' 'ATE KEY BLOCK-----\n', "ascii"))


def altered_archive(label, entries, compression=zipfile.ZIP_STORED, timestamp=(1980, 1, 1, 0, 0, 0), duplicate=None):
    path = root / ("archive-red-" + label + ".zip")
    with warnings.catch_warnings():
        warnings.simplefilter("ignore")
        with zipfile.ZipFile(path, "w", compression=compression) as archive:
            for name, data in entries:
                info = zipfile.ZipInfo(name, timestamp)
                info.create_system = 3
                info.compress_type = compression
                info.external_attr = (stat.S_IFREG | 0o644) << 16
                archive.writestr(info, data)
            if duplicate is not None:
                info = zipfile.ZipInfo(duplicate, timestamp)
                info.create_system = 3
                info.external_attr = (stat.S_IFREG | 0o644) << 16
                archive.writestr(info, b"duplicate")
    red(label, "verify-archive", layout_one, path)


with zipfile.ZipFile(archive_one, "r") as archive:
    valid_entries = [(info.filename, archive.read(info)) for info in archive.infolist()]
altered_archive("archive-extra-entry", valid_entries + [("extra.txt", b"extra")])
altered_archive("archive-unsafe-entry", valid_entries + [("../escape", b"escape")])
altered_archive("archive-duplicate-entry", valid_entries, duplicate=valid_entries[0][0])
altered_archive("archive-compressed", valid_entries, compression=zipfile.ZIP_DEFLATED)
altered_archive("archive-wrong-timestamp", valid_entries, timestamp=(2026, 1, 1, 0, 0, 0))


def compare_case(label, mutate):
    case = root / ("compare-red-" + label)
    first_layout = case / "first-layout"
    second_layout = case / "second-layout"
    first_github = case / "first-github"
    second_github = case / "second-github"
    shutil.copytree(layout_one, first_layout)
    shutil.copytree(layout_two, second_layout)
    shutil.copytree(github_one, first_github)
    shutil.copytree(github_two, second_github)
    mutate(second_layout, second_github)
    red(label, "compare", first_layout, first_github, second_layout, second_github)


compare_case("nonreproducible-payload", lambda layout, github: (layout / BASE[2]).write_bytes(b"different"))
compare_case("nonreproducible-checksum", lambda layout, github: Path(str(layout / BASE[0]) + ".sha256").write_text("0" * 64, "ascii"))
compare_case("nonreproducible-cli", lambda layout, github: (github / f"fixtureprivacylint-cli-{VERSION}.jar").write_bytes(b"different"))
compare_case("nonreproducible-cli-checksum", lambda layout, github: (github / f"fixtureprivacylint-cli-{VERSION}.jar.sha256").write_bytes(b"different"))

print(f"positives={positives} expected_red={expected_red} wrong_green={wrong_green}")
if wrong_green:
    print("wrong-green=" + ",".join(wrong_green_labels), file=sys.stderr)
    raise SystemExit(1)
PY
then
  artifact_failure_label=$(sed -n 's/^RuntimeError: positive failed: \([a-z0-9-]*\)$/\1/p' "$test_root/artifact-errors" | tail -n 1)
  if [[ -n $artifact_failure_label ]]; then
    fail "artifact positive failed: $artifact_failure_label"
  fi
  artifact_wrong_green=$(sed -n 's/^wrong-green=\([a-z0-9,-]*\)$/\1/p' "$test_root/artifact-errors" | tail -n 1)
  if [[ -n $artifact_wrong_green ]]; then
    fail "artifact wrong green: $artifact_wrong_green"
  fi
  fail 'artifact expected-red matrix failed'
fi

if ! artifact_counts=$(<"$artifact_result") ||
   [[ ! $artifact_counts =~ ^positives=([0-9]+)\ expected_red=([0-9]+)\ wrong_green=0$ ]]; then
  fail 'artifact expected-red counts unavailable'
fi
positives=${BASH_REMATCH[1]}
expected_red=${BASH_REMATCH[2]}
wrong_green=0
wrong_green_labels=()

run_git_guard_fixture() {
  local path=$1
  local total=$2
  local hardened=$3
  local weak=$4
  local archive=$5
  local tag=$6
  shift 6
  python3 "$git_command_guard" fixture \
    --expected-total "$total" \
    --expected-hardened "$hardened" \
    --expected-weak "$weak" \
    --expected-archive "$archive" \
    --expected-tag "$tag" \
    "$@" \
    "$path"
}

git_guard_positive() {
  local label=$1
  local total=$2
  local hardened=$3
  local weak=$4
  local archive=$5
  local tag=$6
  shift 6
  local path="$git_guard_fixture_root/positive-$label.sh"
  local output="$git_guard_fixture_root/positive-$label.out"
  local errors="$git_guard_fixture_root/positive-$label.err"
  if ! run_git_guard_fixture "$path" "$total" "$hardened" "$weak" \
       "$archive" "$tag" "$@" >"$output" 2>"$errors"; then
    fail "Git command guard positive failed: $label"
  fi
  if [[ -s $errors ]] ||
     ! exact_output "$output" \
       "fixtureguard.git-command-guard.v1 total=$total hardened=$hardened weak=$weak archive=$archive tag=$tag"; then
    fail "Git command guard positive output invalid: $label"
  fi
  positives=$((positives + 1))
}

git_guard_expected_red() {
  local label=$1
  local path="$git_guard_fixture_root/red-$label.sh"
  local output="$git_guard_fixture_root/red-$label.out"
  local errors="$git_guard_fixture_root/red-$label.err"
  local total=0
  local hardened=0
  local weak=0
  local archive=0
  local tag=0
  local -a extra_arguments=()
  local status
  case "$label" in
    extra-hardened-archive)
      total=1
      hardened=1
      archive=1
      ;;
    extra-hardened-tag)
      total=1
      hardened=1
      tag=1
      ;;
    self-remove-real-retain-literal|self-comment-satisfaction|self-heredoc-satisfaction|decoy-hide-weak|test-copy-satisfaction)
      total=1
      hardened=1
      archive=1
      ;;
    parser-wrong-version|parser-malformed-json|parser-malformed-json-schema|parser-timeout|parser-oversize-ast)
      extra_arguments=(
        --test-parser
        "$git_guard_fixture_root/parser-$label"
      )
      ;;
  esac
  set +e
  run_git_guard_fixture "$path" "$total" "$hardened" "$weak" \
    "$archive" "$tag" "${extra_arguments[@]}" >"$output" 2>"$errors"
  status=$?
  set -e
  expected_red=$((expected_red + 1))
  if ((status == 0)); then
    wrong_green=$((wrong_green + 1))
    wrong_green_labels+=("git-$label")
  elif [[ -s $errors ]] ||
       ! exact_output "$output" \
         'fixtureguard.git-command-guard.v1 error=invalid-policy'; then
    fail "Git command guard expected-red output invalid: $label"
  fi
}

source_policy() {
  local path=$1
  if [[ -L $path || ! -f $path ]]; then
    return 1
  fi
  local exact_build_command_count
  exact_build_command_count=$(grep -Fxc -- '        package' "$path" || true)
  [[ $exact_build_command_count == 1 ]] || return 1
  [[ $(grep -Fc -- 'env -i \' "$path" || true) == 2 ]] || return 1
  grep -Fq -- 'exec 3>&2 4>&1' "$path" || return 1
  grep -Fq -- 'exec >/dev/null 2>/dev/null' "$path" || return 1
  grep -Fq -- 'export GIT_ATTR_NOSYSTEM=1' "$path" || return 1
  grep -Eq -- 'rev-parse --git-path info/attributes([[:space:]]|$)' "$path" || return 1
  grep -Fq -- '--passphrase-file "$private_root/passphrase"' "$path" || return 1
  [[ $(grep -Fc -- '--no-auto-key-retrieve' "$path" || true) == 3 ]] || return 1
  grep -Fq -- '--status-fd 1' "$path" || return 1
  grep -Fq -- 'gpgconf --homedir "$home" --kill all' "$path" || return 1
  grep -Fq -- "trap handle_exit EXIT" "$path" || return 1
  grep -Fq -- 'tree_manifest_one_before="$temporary_root/tree-manifest-one-before"' "$path" || return 1
  grep -Fq -- 'cmp -s -- "$tree_manifest_one_before" "$tree_manifest_one_after"' "$path" || return 1
  grep -Fq -- 'cmp -s -- "$archive_two" "$promotion_stage/central/fixtureguard-central-1.0.0.zip"' "$path" || return 1
  grep -Fq -- 'if ! run_artifact_python privacy \' "$path" || return 1
  grep -Fq -- '"$private_root/privacy-marker" "$private_root/passphrase" \' "$path" || return 1
  grep -Fq -- 'refs_promoted="$temporary_root/refs-promoted"' "$path" || return 1
  grep -Fq -- 'actual_directories != {"wrapper"}' "$path" || return 1
  if grep -Eiq -- \
    '^[[:space:]]*(curl|wget|scp|rsync|ssh|gh)[[:space:]]|git[[:space:]]+(add|commit|fetch|pull|push|rebase|reset|restore|clean|stash|branch|worktree|tag|update-ref|checkout|switch|merge|rm|mv)|[[:space:]]deploy([[:space:]]|$)|[[:space:]]publish([[:space:]]|$)' \
    "$path"; then
    return 1
  fi
}

if ! source_policy "$runner_source"; then
  fail 'real-production-inventory positive failed'
fi
git_guard_production_output="$test_root/git-command-guard-production.out"
git_guard_production_errors="$test_root/git-command-guard-production.err"
if ! python3 "$git_command_guard" production \
     >"$git_guard_production_output" 2>"$git_guard_production_errors"; then
  fail 'real-production-inventory positive failed'
fi
if [[ -s $git_guard_production_errors ]] ||
   ! exact_output "$git_guard_production_output" \
     'fixtureguard.git-command-guard.v1 total=3 hardened=3 weak=0 archive=2 tag=1'; then
  fail 'real-production-inventory positive output invalid'
fi
positives=$((positives + 1))

git_guard_fixture_root="$test_root/git-command-guard-fixtures"
if ! mkdir -m 700 -- "$git_guard_fixture_root"; then
  fail 'Git command guard fixture root unavailable'
fi
if ! python3 - "$git_guard_fixture_root" <<'PY'
import os
import re
import sys
from pathlib import Path


root = Path(sys.argv[1])
positive_sources = {
    "direct-continued-hardened-archive": r'''
git --no-replace-objects \
  -c core.attributesFile=/dev/null archive HEAD
''',
    "hardened-tag-command-substitution": r'''
tag_value="$(git --no-replace-objects -c core.attributesFile=/dev/null tag --list v1.0.0)"
''',
    "hardened-archive-nested-dollar": r'''
archive_value="$(printf '%s' "$(git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD)")"
''',
    "hardened-tag-nested-backticks": r'''
tag_value=`printf '%s' \`git --no-replace-objects -c core.attributesFile=/dev/null tag --list v1.0.0\``
''',
    "hardened-substitution-unquoted-heredoc": r'''
cat <<UNQUOTED
$(git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD)
UNQUOTED
''',
    "decoy-corpus": r'''
# git archive HEAD
archive_marker='git archive HEAD'
tag_marker="git tag --list v1.0.0"
printf '%s\n' 'git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD'
cat <<UNQUOTED
git archive HEAD
UNQUOTED
cat <<'QUOTED'
$(git tag --list v1.0.0)
QUOTED
''',
    "empty-source": "",
}

red_sources = {
    "weak-direct-archive": "git archive HEAD\n",
    "weak-direct-tag": "git tag --list v1.0.0\n",
    "archive-missing-no-replace": "git -c core.attributesFile=/dev/null archive HEAD\n",
    "archive-missing-attributes": "git --no-replace-objects archive HEAD\n",
    "tag-missing-no-replace": "git -c core.attributesFile=/dev/null tag --list v1.0.0\n",
    "tag-missing-attributes": "git --no-replace-objects tag --list v1.0.0\n",
    "reordered-hardening": "git -c core.attributesFile=/dev/null --no-replace-objects archive HEAD\n",
    "extra-hardened-archive": (
        "git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD\n" * 2
    ),
    "extra-hardened-tag": (
        "git --no-replace-objects -c core.attributesFile=/dev/null tag --list v1.0.0\n" * 2
    ),
    "function-git-archive": r'''
git() {
  command git archive HEAD
}
git status
''',
    "function-git-tag": r'''
git() {
  command git tag --list v1.0.0
}
git status
''',
    "function-git-passthrough": r'''
git() {
  command git "$@"
}
git archive HEAD
''',
    "wrapper-one-hop": r'''
archive_wrapper() {
  git archive HEAD
}
archive_wrapper
''',
    "wrapper-nested": r'''
inner_wrapper() {
  git tag --list v1.0.0
}
outer_wrapper() {
  inner_wrapper
}
outer_wrapper
''',
    "wrapper-hardened-unsupported": r'''
hardened_wrapper() {
  git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD
}
hardened_wrapper
''',
    "wrapper-recursive": r'''
recursive_wrapper() {
  recursive_wrapper
  git archive HEAD
}
recursive_wrapper
''',
    "wrapper-redefined": r'''
wrapper() {
  git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD
}
wrapper() {
  git archive HEAD
}
wrapper
''',
    "nested-dollar-weak": 'value="$(git archive HEAD)"\n',
    "double-nested-dollar-weak": 'value="$(printf \'%s\' "$(git tag --list v1.0.0)")"\n',
    "backtick-weak": "value=`git archive HEAD`\n",
    "nested-backtick-weak": 'value=`printf \'%s\' \\`git tag --list v1.0.0\\``\n',
    "mixed-substitution-weak": 'value="$(printf \'%s\' `git archive HEAD`)"\n',
    "unquoted-heredoc-substitution-weak": r'''
cat <<UNQUOTED
$(git archive HEAD)
UNQUOTED
''',
    "env-s-separated": "env -S 'git archive HEAD'\n",
    "env-s-combined": "env '-S git archive HEAD'\n",
    "env-s-attached": "env -Sgit archive HEAD\n",
    "env-split-separated": "env --split-string 'git tag --list v1.0.0'\n",
    "env-split-equals": "env --split-string='git archive HEAD'\n",
    "env-split-dynamic": r'''
split_command='git tag --list v1.0.0'
env -S "$split_command"
''',
    "env-i-array-command-injection": r'''
command_words=(git archive HEAD)
env -i "${command_words[@]}"
''',
    "builtin-exec": "builtin exec git archive HEAD\n",
    "command-exec": "command exec git tag --list v1.0.0\n",
    "exec-command": "exec command git archive HEAD\n",
    "builtin-command": "builtin command git tag --list v1.0.0\n",
    "time-git": "time git archive HEAD\n",
    "coproc-git": "coproc git tag --list v1.0.0\n",
    "continued-split-git": "g\\\nit archive HEAD\n",
    "quoted-assembled-archive": 'git ar"chive" HEAD\n',
    "escaped-assembled-archive": r"git a\rc\hi\ve HEAD" + "\n",
    "variable-command-head": r'''
tool=git
"$tool" archive HEAD
''',
    "variable-git-subcommand": r'''
subcommand=tag
git "$subcommand" --list v1.0.0
''',
    "dynamic-git-options": r'''
options=--no-replace-objects
git "$options" archive HEAD
''',
    "eval-construction": "eval 'git archive HEAD'\n",
    "source-construction": "source ./synthetic-archive-helper.sh\n",
    "dot-construction": ". ./synthetic-tag-helper.sh\n",
    "alias-construction": r'''
shopt -s expand_aliases
alias git='command git'
git archive HEAD
''',
    "bash-c-construction": "bash -c 'git tag --list v1.0.0'\n",
    "sh-c-construction": "sh -c 'git archive HEAD'\n",
    "shell-stdin-construction": "printf '%s\\n' 'git tag --list v1.0.0' | bash\n",
    "path-qualified-git": "/usr/bin/git archive HEAD\n",
    "syntax-unterminated-quote": "value='unterminated\n",
    "syntax-unterminated-substitution": 'value="$(git archive HEAD\n',
    "syntax-unterminated-heredoc": "cat <<UNTERMINATED\nbody\n",
    "parser-wrong-version": "",
    "parser-malformed-json": "",
    "parser-malformed-json-schema": "",
    "parser-timeout": "",
    "parser-oversize-source": "",
    "parser-oversize-ast": "",
    "self-remove-real-retain-literal": (
        "candidate='git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD'\n"
    ),
    "self-comment-satisfaction": (
        "# git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD\n"
    ),
    "self-heredoc-satisfaction": r'''
cat <<'LITERAL'
git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD
LITERAL
''',
    "decoy-hide-weak": r'''
candidate='git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD'
git archive HEAD
''',
    "test-copy-satisfaction": r'''
expected_command=(
  'git --no-replace-objects -c core.attributesFile=/dev/null archive HEAD'
)
''',
}

if len(positive_sources) != 7 or len(red_sources) != 64:
    raise SystemExit(1)
if set(positive_sources) & set(red_sources):
    raise SystemExit(1)
for prefix, sources in (("positive", positive_sources), ("red", red_sources)):
    for label, source in sources.items():
        if re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)*", label) is None:
            raise SystemExit(1)
        path = root / f"{prefix}-{label}.sh"
        path.write_text("#!/usr/bin/env bash\n" + source.lstrip("\n"), "utf-8")
        os.chmod(path, 0o600)

(root / "positive-empty-source.sh").write_bytes(b"")
(root / "positive-parser-exact-bound-ast.sh").write_bytes(b"")
(root / "red-parser-oversize-ast.sh").write_bytes(b"")
oversize_source = root / "red-parser-oversize-source.sh"
oversize_source.write_bytes(b"#" * ((2 * 1024 * 1024) + 1))
os.chmod(oversize_source, 0o600)

nonregular_target = root / "nonregular-target.sh"
nonregular_target.write_text("#!/usr/bin/env bash\n", "utf-8")
os.chmod(nonregular_target, 0o600)
(root / "red-nonregular-symlink-input.sh").symlink_to(nonregular_target.name)

parser_sources = {
    "parser-malformed-json": """#!/usr/bin/env bash
if [[ ${1-} == --version && $# == 1 ]]; then
  printf '%s\\n' 'v3.13.1'
  exit 0
fi
printf '%s\\n' '['
""",
    "parser-wrong-version": """#!/usr/bin/env bash
if [[ ${1-} == --version && $# == 1 ]]; then
  printf '%s\\n' 'v3.13.0'
  exit 0
fi
printf '%s\\n' '{}'
""",
    "parser-malformed-json-schema": """#!/usr/bin/env bash
if [[ ${1-} == --version && $# == 1 ]]; then
  printf '%s\\n' 'v3.13.1'
  exit 0
fi
printf '%s\\n' '{}'
""",
    "parser-timeout": """#!/usr/bin/env bash
if [[ ${1-} == --version && $# == 1 ]]; then
  printf '%s\\n' 'v3.13.1'
  exit 0
fi
exec sleep 30
""",
}
# Both payloads are otherwise valid empty-File ASTs. Only the extra byte
# distinguishes the output-cap expected red from the exact-bound positive.
for label, output_size in (
    ("parser-exact-bound-ast", 70_254_592),
    ("parser-oversize-ast", 70_254_593),
):
    parser_sources[label] = f'''#!/usr/bin/env python3
import sys

if sys.argv[1:] == ["--version"]:
    sys.stdout.buffer.write(b"v3.13.1\\n")
    raise SystemExit(0)
prefix = b'{{"Type":"File"}}'
sys.stdout.buffer.write(prefix)
remaining = {output_size} - len(prefix)
padding = b" " * (64 * 1024)
while remaining:
    count = min(remaining, len(padding))
    sys.stdout.buffer.write(padding[:count])
    remaining -= count
'''
for label, source in parser_sources.items():
    parser = root / f"parser-{label}"
    parser.write_text(source, "utf-8")
    os.chmod(parser, 0o700)
PY
then
  fail 'Git command guard fixture creation failed'
fi

git_guard_positive_expectations=(
  'direct-continued-hardened-archive:1:1:0:1:0'
  'hardened-tag-command-substitution:1:1:0:0:1'
  'hardened-archive-nested-dollar:1:1:0:1:0'
  'hardened-tag-nested-backticks:1:1:0:0:1'
  'hardened-substitution-unquoted-heredoc:1:1:0:1:0'
  'decoy-corpus:0:0:0:0:0'
  'empty-source:0:0:0:0:0'
)
for expectation in "${git_guard_positive_expectations[@]}"; do
  IFS=: read -r label total hardened weak archive tag <<<"$expectation"
  git_guard_positive "$label" "$total" "$hardened" "$weak" "$archive" "$tag"
done

git_guard_positive parser-exact-bound-ast 0 0 0 0 0 \
  --test-parser "$git_guard_fixture_root/parser-parser-exact-bound-ast"

git_guard_expected_red_labels=(
  weak-direct-archive
  weak-direct-tag
  archive-missing-no-replace
  archive-missing-attributes
  tag-missing-no-replace
  tag-missing-attributes
  reordered-hardening
  extra-hardened-archive
  extra-hardened-tag
  function-git-archive
  function-git-tag
  function-git-passthrough
  wrapper-one-hop
  wrapper-nested
  wrapper-hardened-unsupported
  wrapper-recursive
  wrapper-redefined
  nested-dollar-weak
  double-nested-dollar-weak
  backtick-weak
  nested-backtick-weak
  mixed-substitution-weak
  unquoted-heredoc-substitution-weak
  env-s-separated
  env-s-combined
  env-s-attached
  env-split-separated
  env-split-equals
  env-split-dynamic
  env-i-array-command-injection
  builtin-exec
  command-exec
  exec-command
  builtin-command
  time-git
  coproc-git
  continued-split-git
  quoted-assembled-archive
  escaped-assembled-archive
  variable-command-head
  variable-git-subcommand
  dynamic-git-options
  eval-construction
  source-construction
  dot-construction
  alias-construction
  bash-c-construction
  sh-c-construction
  shell-stdin-construction
  path-qualified-git
  syntax-unterminated-quote
  syntax-unterminated-substitution
  syntax-unterminated-heredoc
  parser-wrong-version
  parser-malformed-json
  parser-malformed-json-schema
  parser-timeout
  parser-oversize-source
  parser-oversize-ast
  nonregular-symlink-input
  self-remove-real-retain-literal
  self-comment-satisfaction
  self-heredoc-satisfaction
  decoy-hide-weak
  test-copy-satisfaction
)
if ((${#git_guard_expected_red_labels[@]} != 65)); then
  fail 'Git command guard expected-red inventory invalid'
fi
for label in "${git_guard_expected_red_labels[@]}"; do
  git_guard_expected_red "$label"
done

source_mutations=(
  'package|deploy'
  'env -i|env'
  '--no-auto-key-retrieve|--auto-key-retrieve'
  'trap handle_exit EXIT|trap - EXIT'
  'git --no-replace-objects for-each-ref|git update-ref'
  'rev-parse --git-path info/attributes|rev-parse --git-path info/attributes-disabled'
  'tree-manifest-one-before|tree-manifest-disabled'
  'cmp -s -- "$archive_two"|true # disabled promotion comparison'
  'exec >/dev/null 2>/dev/null|exec >/dev/null'
  '"$private_root/privacy-marker" "$private_root/passphrase"|"$private_root/privacy-marker" "$private_root/public-key.asc"'
  'refs_promoted="$temporary_root/refs-promoted"|refs_promoted="$refs_before"'
  'actual_directories != {"wrapper"}|actual_directories == {"wrapper"}'
)
mutation_index=0
for mutation in "${source_mutations[@]}"; do
  from=${mutation%%|*}
  to=${mutation#*|}
  mutated="$test_root/source-mutation-$mutation_index"
  cp -- "$runner_source" "$mutated"
  python3 - "$mutated" "$from" "$to" <<'PY'
import sys
from pathlib import Path

path = Path(sys.argv[1])
data = path.read_text("utf-8")
if sys.argv[2] not in data:
    raise SystemExit(1)
path.write_text(data.replace(sys.argv[2], sys.argv[3], 1), "utf-8")
PY
  expected_red=$((expected_red + 1))
  if source_policy "$mutated"; then
    wrong_green=$((wrong_green + 1))
    wrong_green_labels+=("source-$mutation_index")
  fi
  mutation_index=$((mutation_index + 1))
done

gpg_root="$test_root/gpg-test"
mkdir -m 700 -- "$gpg_root" "$gpg_root/sign-home" "$gpg_root/verify-home"
python3 - "$gpg_root" <<'PY'
import os
import secrets
import sys
from pathlib import Path

root = Path(sys.argv[1])
passphrase = secrets.token_urlsafe(32)
(root / "passphrase").write_text(passphrase, "ascii")
(root / "params").write_text(
    "Key-Type: RSA\nKey-Length: 2048\nKey-Usage: sign\n"
    "Name-Real: FixtureGuard Synthetic Test\n"
    "Name-Email: fixtureguard-test@example.invalid\n"
    "Expire-Date: 1d\n"
    f"Passphrase: {passphrase}\n%commit\n",
    "ascii",
)
(root / "payload").write_text("synthetic payload\n", "ascii")
(root / "different").write_text("different payload\n", "ascii")
for name in ("passphrase", "params", "payload", "different"):
    os.chmod(root / name, 0o600)
PY
if ! gpg --batch --homedir "$gpg_root/sign-home" --no-auto-key-retrieve \
  --pinentry-mode loopback --generate-key "$gpg_root/params" >/dev/null 2>&1; then
  fail 'synthetic GPG key generation failed'
fi
fingerprint=$(gpg --batch --homedir "$gpg_root/sign-home" --with-colons --list-secret-keys 2>/dev/null | awk -F: '$1 == "fpr" {print $10}')
if [[ ! $fingerprint =~ ^[0-9A-F]{40}$ ]]; then
  fail 'synthetic GPG fingerprint invalid'
fi
gpg --batch --homedir "$gpg_root/sign-home" --armor --export "$fingerprint" >"$gpg_root/public.asc" 2>/dev/null
gpg --batch --homedir "$gpg_root/verify-home" --import "$gpg_root/public.asc" >/dev/null 2>&1
gpg --batch --homedir "$gpg_root/sign-home" --no-auto-key-retrieve --pinentry-mode loopback \
  --passphrase-file "$gpg_root/passphrase" --local-user "$fingerprint!" --armor --detach-sign \
  --output "$gpg_root/payload.asc" -- "$gpg_root/payload" >/dev/null 2>&1
if ! gpg --batch --homedir "$gpg_root/verify-home" --no-auto-key-retrieve \
  --verify "$gpg_root/payload.asc" "$gpg_root/payload" >/dev/null 2>&1; then
  fail 'synthetic signature positive failed'
fi
positives=$((positives + 1))
expected_red=$((expected_red + 1))
if gpg --batch --homedir "$gpg_root/verify-home" --no-auto-key-retrieve \
  --verify "$gpg_root/payload.asc" "$gpg_root/different" >/dev/null 2>&1; then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('different-payload-signature')
fi
python3 - "$gpg_root/payload.asc" "$gpg_root/corrupt.asc" <<'PY'
import sys
from pathlib import Path

data = bytearray(Path(sys.argv[1]).read_bytes())
if len(data) < 64:
    raise SystemExit(1)
data[len(data) // 2] ^= 1
Path(sys.argv[2]).write_bytes(data)
PY
expected_red=$((expected_red + 1))
if gpg --batch --homedir "$gpg_root/verify-home" --no-auto-key-retrieve \
  --verify "$gpg_root/corrupt.asc" "$gpg_root/payload" >/dev/null 2>&1; then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('corrupt-signature')
fi
gpgconf --homedir "$gpg_root/sign-home" --kill all >/dev/null 2>&1 || true
gpgconf --homedir "$gpg_root/verify-home" --kill all >/dev/null 2>&1 || true
chmod -R u+rwX -- "$gpg_root"
rm -rf -- "$gpg_root"

cleanup_repository="$test_root/cleanup-repository"
cleanup_tmp="$test_root/cleanup-controlled-tmp"
mkdir -p -- \
  "$cleanup_repository/scripts" \
  "$cleanup_repository/.mvn/wrapper" \
  "$cleanup_repository/fixtureguard-core/src/main/java" \
  "$cleanup_repository/fixtureguard-cli/src/main/resources/dev/fixtureguard/cli" \
  "$cleanup_repository/fixtureguard-maven-plugin/src/main/java" \
  "$cleanup_tmp"
cp -- "$runner_source" "$cleanup_repository/scripts/first-ga-candidate-check.sh"
cp -- .mvn/wrapper/maven-wrapper.properties \
  "$cleanup_repository/.mvn/wrapper/maven-wrapper.properties"
cp -- pom.xml "$cleanup_repository/pom.xml"
cp -- fixtureguard-core/pom.xml "$cleanup_repository/fixtureguard-core/pom.xml"
cp -- fixtureguard-cli/pom.xml "$cleanup_repository/fixtureguard-cli/pom.xml"
cp -- fixtureguard-maven-plugin/pom.xml "$cleanup_repository/fixtureguard-maven-plugin/pom.xml"
cp -- LICENSE "$cleanup_repository/LICENSE"
cp -- .gitignore "$cleanup_repository/.gitignore"
cp -- fixtureguard-cli/src/main/resources/dev/fixtureguard/cli/artifact-version.txt \
  "$cleanup_repository/fixtureguard-cli/src/main/resources/dev/fixtureguard/cli/artifact-version.txt"
printf '%s\n' 'synthetic source' >"$cleanup_repository/fixtureguard-core/src/main/java/Synthetic.java"
printf '%s\n' 'synthetic source' >"$cleanup_repository/fixtureguard-maven-plugin/src/main/java/Synthetic.java"
printf '%s\n' \
  '#!/usr/bin/env bash' \
  'printf "%s\n" "synthetic native stdout must remain suppressed"' \
  'printf "%s\n" "synthetic native stderr must remain suppressed" >&2' \
  'exit 71' >"$cleanup_repository/mvnw"
chmod 755 -- "$cleanup_repository/mvnw" "$cleanup_repository/scripts/first-ga-candidate-check.sh"
git -C "$cleanup_repository" init -q --template=
git -C "$cleanup_repository" config user.name 'FixtureGuard Synthetic Test'
git -C "$cleanup_repository" config user.email 'fixtureguard-synthetic@example.invalid'
git -C "$cleanup_repository" config commit.gpgSign false
git -C "$cleanup_repository" config core.hooksPath /dev/null
git -C "$cleanup_repository" remote add origin https://github.com/AlloysP/fixtureguard
git -C "$cleanup_repository" add -- .
git -C "$cleanup_repository" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
  commit -q -m 'synthetic candidate cleanup fixture'
mkdir -p -- "$cleanup_repository/target/first-ga-candidate"
printf '%s\n' 'synthetic stale candidate output' \
  >"$cleanup_repository/target/first-ga-candidate/stale-output"
cleanup_output="$test_root/cleanup-output"
set +e
TMPDIR="$cleanup_tmp" \
  "$cleanup_repository/scripts/first-ga-candidate-check.sh" >"$cleanup_output" 2>&1
cleanup_status=$?
set -e
expected_red=$((expected_red + 1))
if ((cleanup_status == 0)); then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('build-failure-cleanup')
fi
if ! exact_output "$cleanup_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=build-one'; then
  fail 'cleanup failure diagnostic was not fixed and closed'
fi
if find "$cleanup_tmp" -mindepth 1 -print -quit | grep -q .; then
  fail 'temporary data remained after candidate failure'
fi
if [[ -e $cleanup_repository/target/first-ga-candidate ||
      -L $cleanup_repository/target/first-ga-candidate ]]; then
  fail 'stale candidate output survived a failed rerun'
fi
positives=$((positives + 1))

assert_accepted_origin_reaches_build_one() {
  local label=$1
  local origin=$2
  local output="$test_root/origin-$label-output"
  local status

  git -C "$cleanup_repository" remote set-url origin "$origin"
  set +e
  TMPDIR="$cleanup_tmp" \
    "$cleanup_repository/scripts/first-ga-candidate-check.sh" >"$output" 2>&1
  status=$?
  set -e
  if ((status == 0)) ||
     ! exact_output "$output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=build-one'; then
    fail "accepted $label origin did not reach the controlled build stage"
  fi
  if find "$cleanup_tmp" -mindepth 1 -print -quit | grep -q .; then
    fail "temporary data remained after accepted $label origin check"
  fi
}

assert_accepted_origin_reaches_build_one \
  'https-dot-git' 'https://github.com/AlloysP/fixtureguard.git'
assert_accepted_origin_reaches_build_one \
  'ssh-scp' 'git@github.com:AlloysP/fixtureguard.git'

git -C "$cleanup_repository" remote set-url origin \
  'https://github.com/AlloysP/fixtureguard/'
lookalike_origin_output="$test_root/origin-lookalike-output"
set +e
TMPDIR="$cleanup_tmp" \
  "$cleanup_repository/scripts/first-ga-candidate-check.sh" \
  >"$lookalike_origin_output" 2>&1
lookalike_origin_status=$?
set -e
if ((lookalike_origin_status == 0)) ||
   ! exact_output "$lookalike_origin_output" \
     'fixtureguard.first-ga-candidate.v1 outcome=error stage=repository'; then
  fail 'non-exact lookalike origin did not fail repository validation'
fi
git -C "$cleanup_repository" remote set-url origin \
  'https://github.com/AlloysP/fixtureguard'

stale_path_output="$test_root/stale-path-output"
set +e
PATH="$test_root/nonexistent-path-entry:$PATH" \
  TMPDIR="$cleanup_tmp" \
  "$cleanup_repository/scripts/first-ga-candidate-check.sh" >"$stale_path_output" 2>&1
stale_path_status=$?
set -e
if ((stale_path_status == 0)) ||
   ! exact_output "$stale_path_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=build-one'; then
  fail 'an absolute stale PATH entry changed candidate classification'
fi
if find "$cleanup_tmp" -mindepth 1 -print -quit | grep -q .; then
  fail 'temporary data remained after stale-PATH candidate failure'
fi
positives=$((positives + 1))

printf '%s\n' 'synthetic dirty state' >>"$cleanup_repository/LICENSE"
dirty_tracked_output="$test_root/dirty-tracked-output"
set +e
TMPDIR="$cleanup_tmp" \
  "$cleanup_repository/scripts/first-ga-candidate-check.sh" >"$dirty_tracked_output" 2>&1
dirty_tracked_status=$?
set -e
expected_red=$((expected_red + 1))
if ((dirty_tracked_status == 0)); then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('dirty-tracked')
fi
if ! exact_output "$dirty_tracked_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=worktree'; then
  fail 'dirty tracked state did not emit the fixed diagnostic'
fi
git -C "$cleanup_repository" show HEAD:LICENSE >"$cleanup_repository/LICENSE"

printf '%s\n' 'synthetic untracked state' >"$cleanup_repository/untracked.txt"
dirty_untracked_output="$test_root/dirty-untracked-output"
set +e
TMPDIR="$cleanup_tmp" \
  "$cleanup_repository/scripts/first-ga-candidate-check.sh" >"$dirty_untracked_output" 2>&1
dirty_untracked_status=$?
set -e
expected_red=$((expected_red + 1))
if ((dirty_untracked_status == 0)); then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('dirty-untracked')
fi
if ! exact_output "$dirty_untracked_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=worktree'; then
  fail 'dirty untracked state did not emit the fixed diagnostic'
fi
rm -- "$cleanup_repository/untracked.txt"

configuration_mutations=(
  '<build><plugins><plugin><groupId>org.sonatype.central</groupId><artifactId>central-publishing-maven-plugin</artifactId><configuration><autoPublish>true</autoPublish></configuration></plugin></plugins></build>'
  '<properties><fixtureguardSyntheticCredential>${env.FIXTUREGUARD_SYNTHETIC_TOKEN}</fixtureguardSyntheticCredential></properties>'
  '<properties><fixtureguardSyntheticEndpoint>https://central.sonatype.com/api/v1/publisher/upload</fixtureguardSyntheticEndpoint></properties>'
  '<build><plugins><plugin><executions><execution><goals><goal>drop</goal></goals></execution></executions></plugin></plugins></build>'
  '<build><plugins><plugin><executions><execution><goals><goal>publish</goal></goals></execution></executions></plugin></plugins></build>'
  '<properties><remoteValidation>true</remoteValidation></properties>'
)
configuration_index=0
for insertion in "${configuration_mutations[@]}"; do
  configuration_repository="$test_root/configuration-repository-$configuration_index"
  configuration_tmp="$test_root/configuration-tmp-$configuration_index"
  cp -a -- "$cleanup_repository" "$configuration_repository"
  mkdir -- "$configuration_tmp"
  python3 - "$configuration_repository/pom.xml" "$insertion" <<'PY'
import sys
from pathlib import Path

path = Path(sys.argv[1])
data = path.read_text("utf-8")
if "</project>" not in data:
    raise SystemExit(1)
path.write_text(data.replace("</project>", sys.argv[2] + "\n</project>", 1), "utf-8")
PY
  git -C "$configuration_repository" add -- pom.xml
  git -C "$configuration_repository" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
    commit -q -m 'synthetic live-boundary mutation'
  configuration_output="$test_root/configuration-output-$configuration_index"
  set +e
  TMPDIR="$configuration_tmp" \
    "$configuration_repository/scripts/first-ga-candidate-check.sh" >"$configuration_output" 2>&1
  configuration_status=$?
  set -e
  expected_red=$((expected_red + 1))
  if ((configuration_status == 0)); then
    wrong_green=$((wrong_green + 1))
    wrong_green_labels+=("configuration-$configuration_index")
  fi
  if ! exact_output "$configuration_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=configuration'; then
    fail 'live-boundary configuration did not emit the fixed diagnostic'
  fi
  if find "$configuration_tmp" -mindepth 1 -print -quit | grep -q .; then
    fail 'temporary data remained after live-boundary configuration rejection'
  fi
  configuration_index=$((configuration_index + 1))
done

maven_injection_kinds=(maven-config extensions symlink)
maven_injection_index=0
for injection_kind in "${maven_injection_kinds[@]}"; do
  injection_repository="$test_root/maven-injection-repository-$maven_injection_index"
  injection_tmp="$test_root/maven-injection-tmp-$maven_injection_index"
  cp -a -- "$cleanup_repository" "$injection_repository"
  mkdir -- "$injection_tmp"
  case "$injection_kind" in
    maven-config)
      printf '%s\n' '-Dfixtureguard.syntheticInjection=true' >"$injection_repository/.mvn/maven.config"
      ;;
    extensions)
      printf '%s\n' \
        '<extensions><extension><groupId>org.sonatype.central</groupId><artifactId>central-publishing-maven-plugin</artifactId><version>0.11.0</version></extension></extensions>' \
        >"$injection_repository/.mvn/extensions.xml"
      ;;
    symlink)
      ln -s -- ../LICENSE "$injection_repository/.mvn/maven.config"
      ;;
    *)
      fail 'unknown Maven injection fixture'
      ;;
  esac
  git -C "$injection_repository" add -- .mvn
  git -C "$injection_repository" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
    commit -q -m 'synthetic Maven injection mutation'
  injection_output="$test_root/maven-injection-output-$maven_injection_index"
  set +e
  TMPDIR="$injection_tmp" \
    "$injection_repository/scripts/first-ga-candidate-check.sh" >"$injection_output" 2>&1
  injection_status=$?
  set -e
  expected_red=$((expected_red + 1))
  if ((injection_status == 0)); then
    wrong_green=$((wrong_green + 1))
    wrong_green_labels+=("maven-injection-$maven_injection_index")
  fi
  if ! exact_output "$injection_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=configuration'; then
    fail 'Maven injection surface did not emit the fixed diagnostic'
  fi
  if find "$injection_tmp" -mindepth 1 -print -quit | grep -q .; then
    fail 'temporary data remained after Maven injection rejection'
  fi
  maven_injection_index=$((maven_injection_index + 1))
done

source_mutation_repository="$test_root/build-source-mutation-repository"
source_mutation_tmp="$test_root/build-source-mutation-tmp"
cp -a -- "$cleanup_repository" "$source_mutation_repository"
mkdir -- "$source_mutation_tmp"
printf '%s\n' \
  '#!/usr/bin/env bash' \
  'set -eu' \
  'printf "%s\n" "synthetic build mutation" >>fixtureguard-core/src/main/java/Synthetic.java' \
  'exit 0' >"$source_mutation_repository/mvnw"
chmod 755 -- "$source_mutation_repository/mvnw"
git -C "$source_mutation_repository" add -- mvnw
git -C "$source_mutation_repository" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
  commit -q -m 'synthetic successful build source mutation'
source_mutation_output="$test_root/build-source-mutation-output"
set +e
TMPDIR="$source_mutation_tmp" \
  "$source_mutation_repository/scripts/first-ga-candidate-check.sh" >"$source_mutation_output" 2>&1
source_mutation_status=$?
set -e
expected_red=$((expected_red + 1))
if ((source_mutation_status == 0)); then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('successful-build-source-mutation')
fi
if ! exact_output "$source_mutation_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=source'; then
  fail 'successful build-time source mutation did not emit the fixed diagnostic'
fi
if find "$source_mutation_tmp" -mindepth 1 -print -quit | grep -q .; then
  fail 'temporary data remained after build-time source mutation'
fi

attribute_repository="$test_root/local-attribute-repository"
attribute_tmp="$test_root/local-attribute-tmp"
cp -a -- "$cleanup_repository" "$attribute_repository"
mkdir -- "$attribute_tmp"
attribute_metadata_path=''
if ! attribute_metadata_path=$(git -C "$attribute_repository" --no-replace-objects \
       rev-parse --path-format=absolute --git-path info/attributes 2>/dev/null) ||
   [[ $attribute_metadata_path != /* ]]; then
  fail 'repository-local archive attribute metadata path unavailable'
fi
attribute_metadata_parent=${attribute_metadata_path%/*}
if [[ $attribute_metadata_parent == "$attribute_metadata_path" ]] ||
   ! mkdir -p -- "$attribute_metadata_parent" ||
   [[ -L $attribute_metadata_parent || ! -d $attribute_metadata_parent ]]; then
  fail 'repository-local archive attribute metadata parent unavailable'
fi
if ! printf '%s\n' '* export-ignore' >"$attribute_metadata_path" ||
   [[ -L $attribute_metadata_path || ! -f $attribute_metadata_path ]] ||
   ! grep -Fxq -- '* export-ignore' "$attribute_metadata_path"; then
  fail 'repository-local archive attribute fixture setup failed'
fi
attribute_metadata_path_after=''
attribute_observation=''
if ! attribute_metadata_path_after=$(git -C "$attribute_repository" --no-replace-objects \
       rev-parse --path-format=absolute --git-path info/attributes 2>/dev/null) ||
   [[ $attribute_metadata_path_after != "$attribute_metadata_path" ]] ||
   ! attribute_observation=$(git -C "$attribute_repository" --no-replace-objects \
       check-attr export-ignore -- LICENSE 2>/dev/null) ||
   [[ $attribute_observation != 'LICENSE: export-ignore: set' ]]; then
  fail 'repository-local archive attribute fixture was not independently established'
fi
attribute_output="$test_root/local-attribute-output"
set +e
TMPDIR="$attribute_tmp" \
  "$attribute_repository/scripts/first-ga-candidate-check.sh" >"$attribute_output" 2>&1
attribute_status=$?
set -e
expected_red=$((expected_red + 1))
if ((attribute_status == 0)); then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('repository-local-archive-attributes')
fi
if ! exact_output "$attribute_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=source'; then
  fail 'repository-local archive attributes did not emit the fixed diagnostic'
fi
if find "$attribute_tmp" -mindepth 1 -print -quit | grep -q .; then
  fail 'temporary data remained after archive-attribute rejection'
fi

signal_repository="$test_root/signal-repository"
signal_tmp="$test_root/signal-controlled-tmp"
cp -a -- "$cleanup_repository" "$signal_repository"
mkdir -- "$signal_tmp"
printf '%s\n' \
  '#!/usr/bin/env bash' \
  'set -eu' \
  ': >"${TMPDIR:?}/fixtureguard-signal-ready"' \
  'sleep 5' \
  'exit 71' >"$signal_repository/mvnw"
chmod 755 -- "$signal_repository/mvnw"
git -C "$signal_repository" add -- mvnw
git -C "$signal_repository" -c commit.gpgSign=false -c core.hooksPath=/dev/null \
  commit -q -m 'synthetic signal cleanup fixture'
signal_output="$test_root/signal-output"
set +e
TMPDIR="$signal_tmp" \
  "$signal_repository/scripts/first-ga-candidate-check.sh" >"$signal_output" 2>&1 &
signal_runner_pid=$!
signal_ready=0
for ((signal_attempt = 0; signal_attempt < 100; signal_attempt++)); do
  if find "$signal_tmp" -type f -name fixtureguard-signal-ready -print -quit | grep -q .; then
    signal_ready=1
    break
  fi
  if ! kill -0 "$signal_runner_pid" 2>/dev/null; then
    break
  fi
  sleep 0.1
done
if ((signal_ready == 0)); then
  wait "$signal_runner_pid"
  signal_status=$?
  set -e
  fail "top-level signal fixture did not become ready (status $signal_status)"
fi
kill -TERM "$signal_runner_pid"
wait "$signal_runner_pid"
signal_status=$?
set -e
expected_red=$((expected_red + 1))
if ((signal_status == 0)); then
  wrong_green=$((wrong_green + 1))
  wrong_green_labels+=('signal')
fi
if ! exact_output "$signal_output" 'fixtureguard.first-ga-candidate.v1 outcome=error stage=tool'; then
  fail 'signal did not emit the fixed closed diagnostic'
fi
if find "$signal_tmp" -mindepth 1 -print -quit | grep -q .; then
  fail 'temporary data remained after signal'
fi
positives=$((positives + 1))

if ((wrong_green != 0)); then
  fail "expected-red cases passed: ${wrong_green_labels[*]}"
fi
if ((positives != 20 || expected_red != 142)); then
  fail 'expected-red or positive coverage count invalid'
fi

printf '%s\n' 'first-ga-candidate-check-test: PASS positives=20 expected-red=142 wrong-greens=0'

#!/usr/bin/env bash

set +x
set +v
set -Eeuo pipefail
IFS=$'\n\t'
export LANG=C
export LC_ALL=C
export TZ=UTC
export GIT_ATTR_NOSYSTEM=1
umask 077

exec 3>&2 4>&1
exec >/dev/null 2>/dev/null

readonly outcome_prefix='fixtureguard.first-ga-candidate.v1'
readonly candidate_version='1.0.0'
readonly output_relative='target/first-ga-candidate'

repository_root=''
temporary_root=''
private_root=''
diagnostic_emitted=0
cleanup_complete=0
candidate_output=''
candidate_output_safe=0
promotion_stage=''

emit_failure() {
  local stage=${1-}
  case "$stage" in
    invocation | repository | worktree | tools | source | configuration | \
      build-one | build-two | signing | assemble-one | assemble-two | \
      reproducibility | artifact | cleanup)
      ;;
    *)
      stage='tool'
      ;;
  esac
  diagnostic_emitted=1
  printf '%s outcome=error stage=%s\n' "$outcome_prefix" "$stage" >&3 || true
}

fail() {
  emit_failure "$1"
  exit 1
}

safe_remove_temporary_root() {
  local cleanup_status=0

  if [[ -n $private_root && -d $private_root && ! -L $private_root ]]; then
    if command -v gpgconf >/dev/null 2>&1; then
      for home in "$private_root/sign-home" "$private_root/verify-home"; do
        if [[ -d $home && ! -L $home ]]; then
          gpgconf --homedir "$home" --kill all >/dev/null 2>&1 || cleanup_status=1
        fi
      done
    fi
  fi

  if [[ -n $temporary_root ]]; then
    case "$temporary_root" in
      /*)
        ;;
      *)
        cleanup_status=1
        ;;
    esac
    if [[ $temporary_root == / ||
          ( -n $repository_root && $temporary_root == "$repository_root" ) ||
          ( -n $repository_root && $temporary_root == "$repository_root/"* ) ]]; then
      cleanup_status=1
    elif [[ -e $temporary_root || -L $temporary_root ]]; then
      chmod -R u+rwX -- "$temporary_root" >/dev/null 2>&1 || cleanup_status=1
      rm -rf -- "$temporary_root" >/dev/null 2>&1 || cleanup_status=1
    fi
  fi

  if [[ -n $temporary_root && ( -e $temporary_root || -L $temporary_root ) ]]; then
    cleanup_status=1
  fi
  return "$cleanup_status"
}

handle_exit() {
  local status=$?
  trap - ERR EXIT HUP INT TERM
  if [[ -n $promotion_stage && ( -e $promotion_stage || -L $promotion_stage ) ]]; then
    case "$promotion_stage" in
      "$repository_root/target/.first-ga-candidate-stage")
        chmod -R u+rwX -- "$promotion_stage" >/dev/null 2>&1 || true
        rm -rf -- "$promotion_stage" >/dev/null 2>&1 || true
        ;;
    esac
  fi
  if ((cleanup_complete == 0)); then
    if ! safe_remove_temporary_root; then
      if ((status == 0)); then
        emit_failure cleanup
        status=1
      fi
    fi
  fi
  if ((status != 0 && candidate_output_safe != 0)) &&
     [[ $candidate_output == "$repository_root/$output_relative" &&
        $candidate_output != / &&
        ( -e $candidate_output || -L $candidate_output ) ]]; then
    chmod -R u+rwX -- "$candidate_output" >/dev/null 2>&1 || true
    rm -rf -- "$candidate_output" >/dev/null 2>&1 || true
  fi
  if ((status != 0 && diagnostic_emitted == 0)); then
    emit_failure tool
  fi
  exit "$status"
}

trap handle_exit EXIT
trap 'exit 1' HUP INT TERM

if (($# != 0)); then
  fail invocation
fi

script_source=${BASH_SOURCE[0]-}
if [[ -z $script_source || -L $script_source || ! -f $script_source ]]; then
  fail repository
fi
if ! script_directory=$(CDPATH= cd -- "$(dirname -- "$script_source")" 2>/dev/null && pwd -P); then
  fail repository
fi
if ! repository_root=$(CDPATH= cd -- "$script_directory/.." 2>/dev/null && pwd -P); then
  fail repository
fi
if ! cd -- "$repository_root" 2>/dev/null; then
  fail repository
fi
if ! resolved_root=$(git rev-parse --show-toplevel 2>/dev/null) ||
   [[ $resolved_root != "$repository_root" ]]; then
  fail repository
fi
candidate_output="$repository_root/$output_relative"
initial_target_root="$repository_root/target"
if [[ -e $initial_target_root || -L $initial_target_root ]]; then
  if [[ -L $initial_target_root || ! -d $initial_target_root ]] ||
     ! initial_resolved_target=$(CDPATH= cd -- "$initial_target_root" 2>/dev/null && pwd -P) ||
     [[ $initial_resolved_target != "$initial_target_root" ]]; then
    fail artifact
  fi
  candidate_output_safe=1
fi
if ! origin_url=$(git config --get remote.origin.url 2>/dev/null); then
  fail repository
fi
case "$origin_url" in
  https://github.com/AlloysP/fixtureguard | \
    https://github.com/AlloysP/fixtureguard.git | \
    git@github.com:AlloysP/fixtureguard.git)
    ;;
  *)
    fail repository
    ;;
esac
if ! head_before=$(git --no-replace-objects rev-parse --verify 'HEAD^{commit}' 2>/dev/null) ||
   [[ ! $head_before =~ ^[0-9a-f]{40}$ ]]; then
  fail repository
fi
if ! info_attributes_path=$(git --no-replace-objects rev-parse --git-path info/attributes 2>/dev/null) ||
   [[ -z $info_attributes_path ]] ||
   [[ -e $info_attributes_path || -L $info_attributes_path ]] ||
   [[ -n $(git ls-files -- '.gitattributes' '*/.gitattributes' 2>/dev/null) ]]; then
  fail source
fi

require_clean_worktree() {
  if ! git diff --cached --quiet -- 2>/dev/null ||
     ! git diff --quiet -- 2>/dev/null; then
    return 1
  fi
  local untracked
  if ! untracked=$(git ls-files --others --exclude-standard 2>/dev/null) ||
     [[ -n $untracked ]]; then
    return 1
  fi
}

if ! require_clean_worktree; then
  fail worktree
fi

for path in \
  pom.xml \
  fixtureguard-core/pom.xml \
  fixtureguard-cli/pom.xml \
  fixtureguard-maven-plugin/pom.xml \
  fixtureguard-core/src/main/java \
  fixtureguard-maven-plugin/src/main/java \
  fixtureguard-cli/src/main/resources/dev/fixtureguard/cli/artifact-version.txt \
  LICENSE \
  mvnw; do
  if [[ -L $path || ! -e $path ]]; then
    fail repository
  fi
done
if [[ ! -x mvnw ]]; then
  fail repository
fi

for required_command in \
  awk bash chmod cmp cp dirname env find git gpg gpgconf java mkdir mktemp mv \
  python3 rm stat tar; do
  if ! command -v "$required_command" >/dev/null 2>&1; then
    fail tools
  fi
done

validated_path=${PATH-}
if [[ -z $validated_path || $validated_path == *$'\n'* || $validated_path == *$'\r'* ]]; then
  fail tools
fi
path_ifs=$IFS
IFS=:
read -r -a path_components <<<"$validated_path"
IFS=$path_ifs
for path_component in "${path_components[@]}"; do
  if [[ -z $path_component || $path_component != /* ]]; then
    fail tools
  fi
done
validated_java_home=${JAVA_HOME-}
if [[ -n $validated_java_home &&
      ( $validated_java_home != /* || ! -d $validated_java_home ||
        ! -x $validated_java_home/bin/java || ! -x $validated_java_home/bin/javac ) ]]; then
  fail tools
fi

temporary_parent_input=${TMPDIR:-/tmp}
if [[ ! -d $temporary_parent_input || -L $temporary_parent_input ]] ||
   ! temporary_parent=$(CDPATH= cd -- "$temporary_parent_input" 2>/dev/null && pwd -P); then
  fail tools
fi
if [[ $temporary_parent == "$repository_root" || $temporary_parent == "$repository_root/"* ]]; then
  fail tools
fi
if ! temporary_root=$(mktemp -d "$temporary_parent/fixtureguard-first-ga-candidate.XXXXXXXX" 2>/dev/null); then
  fail tools
fi
if [[ ! $temporary_root == /* || $temporary_root == / ||
      $temporary_root == "$repository_root" || $temporary_root == "$repository_root/"* ]]; then
  fail tools
fi
if [[ $(stat -c '%a' -- "$temporary_root" 2>/dev/null) != 700 ]]; then
  fail tools
fi
private_root="$temporary_root/private"
if ! mkdir -m 700 -- "$private_root" "$private_root/sign-home" "$private_root/verify-home"; then
  fail tools
fi
for private_directory in "$private_root" "$private_root/sign-home" "$private_root/verify-home"; do
  if [[ -L $private_directory || $(stat -c '%a' -- "$private_directory" 2>/dev/null) != 700 ]]; then
    fail tools
  fi
done

refs_before="$temporary_root/refs-before"
if ! git --no-replace-objects for-each-ref --format='%(refname)%00%(objectname)%00%(objecttype)' \
  >"$refs_before" 2>/dev/null; then
  fail repository
fi

if ! python3 - "$repository_root" >"$temporary_root/static.log" 2>&1 <<'PY'
import os
import stat
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(sys.argv[1])
maven_directory = root / ".mvn"
if maven_directory.is_symlink() or not maven_directory.is_dir():
    raise SystemExit(1)
actual_directories = set()
actual_files = set()
for directory, directory_names, file_names in os.walk(maven_directory, followlinks=False):
    directory_path = Path(directory)
    if directory_path.is_symlink():
        raise SystemExit(1)
    for name in directory_names + file_names:
        path = directory_path / name
        relative = path.relative_to(maven_directory).as_posix()
        mode = os.lstat(path).st_mode
        if stat.S_ISDIR(mode):
            actual_directories.add(relative)
        elif stat.S_ISREG(mode) and not mode & 0o111:
            actual_files.add(relative)
        else:
            raise SystemExit(1)
if actual_directories != {"wrapper"} or actual_files != {"wrapper/maven-wrapper.properties"}:
    raise SystemExit(1)

paths = [
    root / "pom.xml",
    root / "fixtureguard-core/pom.xml",
    root / "fixtureguard-cli/pom.xml",
    root / "fixtureguard-maven-plugin/pom.xml",
]
for path in paths:
    data = path.read_bytes()
    if len(data) > 256 * 1024 or b"<!DOCTYPE" in data or b"<!ENTITY" in data:
        raise SystemExit(1)
    lowered = data.lower()
    forbidden = (
        b"org.sonatype.central",
        b"central-publishing-maven-plugin",
        b"central.sonatype.com",
        b"autopublish",
        b"distributionmanagement",
        b"<servers",
        b"<server>",
        b"<username>",
        b"<password>",
        b"<token>",
        b"${env.",
        b"publishingserverid",
        b"publisherapi",
        b"portal-api",
        b"deploymentname",
        b"deploymentid",
        b"remotevalidation",
        b"validatepublishedcomponent",
        b"<goal>deploy</goal>",
        b"<goal>upload</goal>",
        b"<goal>publish</goal>",
        b"<goal>drop</goal>",
    )
    if any(value in lowered for value in forbidden):
        raise SystemExit(1)
    ET.fromstring(data)

parent = paths[0].read_text("utf-8")
required = (
    "<version>${revision}</version>",
    "<revision>0.1.0-SNAPSHOT</revision>",
    "<id>first-ga-candidate</id>",
    "<regex>1\\.0\\.0</regex>",
    "<artifactId>flatten-maven-plugin</artifactId>",
    "<flattenMode>ossrh</flattenMode>",
    "<flattenedPomFilename>flattened-pom.xml</flattenedPomFilename>",
)
if any(value not in parent for value in required):
    raise SystemExit(1)
for path in paths[1:]:
    if "<version>${revision}</version>" not in path.read_text("utf-8"):
        raise SystemExit(1)
PY
then
  fail configuration
fi

export_one="$temporary_root/source-one.tar"
export_two="$temporary_root/source-two.tar"
build_one="$temporary_root/build-one"
build_two="$temporary_root/build-two"
if ! mkdir -m 700 -- "$build_one" "$build_two"; then
  fail source
fi
if ! git --no-replace-objects -c core.attributesFile=/dev/null archive --format=tar "$head_before" \
  >"$export_one" 2>"$temporary_root/archive-one.log" ||
   ! git --no-replace-objects -c core.attributesFile=/dev/null archive --format=tar "$head_before" \
  >"$export_two" 2>"$temporary_root/archive-two.log"; then
  fail source
fi
for archive in "$export_one" "$export_two"; do
  if ! archive_sha=$(git get-tar-commit-id <"$archive" 2>/dev/null) ||
     [[ $archive_sha != "$head_before" ]]; then
    fail source
  fi
done
if ! tar -xf "$export_one" -C "$build_one" 2>"$temporary_root/extract-one.log" ||
   ! tar -xf "$export_two" -C "$build_two" 2>"$temporary_root/extract-two.log"; then
  fail source
fi
if [[ ! -x $build_one/mvnw || ! -x $build_two/mvnw ]]; then
  fail source
fi

write_tree_manifest() {
  local build_root=$1
  local manifest_path=$2
  python3 - "$build_root" "$manifest_path" <<'PY'
import hashlib
import os
import stat
import sys
from pathlib import Path

root = Path(sys.argv[1])
output = Path(sys.argv[2])
excluded = {
    "target",
    "fixtureguard-core/target",
    "fixtureguard-cli/target",
    "fixtureguard-maven-plugin/target",
}


def is_excluded(relative):
    return any(relative == value or relative.startswith(value + "/") for value in excluded)


records = []
for directory, names, files in os.walk(root, topdown=True, followlinks=False):
    current = Path(directory)
    relative_directory = current.relative_to(root).as_posix()
    if relative_directory == ".":
        relative_directory = ""
    names[:] = sorted(
        name for name in names
        if not is_excluded("/".join(value for value in (relative_directory, name) if value))
    )
    for name in sorted(names + files):
        path = current / name
        relative = path.relative_to(root).as_posix()
        if is_excluded(relative):
            continue
        metadata = path.lstat()
        mode = stat.S_IMODE(metadata.st_mode)
        if stat.S_ISREG(metadata.st_mode):
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            kind = "file"
            value = digest
        elif stat.S_ISDIR(metadata.st_mode):
            kind = "directory"
            value = "-"
        elif stat.S_ISLNK(metadata.st_mode):
            kind = "symlink"
            value = os.readlink(path)
        else:
            raise SystemExit(1)
        records.append((relative, kind, f"{mode:04o}", value))
with output.open("wb") as stream:
    for record in sorted(records):
        for field in record:
            encoded = field.encode("utf-8", "surrogateescape")
            if b"\x00" in encoded:
                raise SystemExit(1)
            stream.write(encoded + b"\x00")
PY
}

tree_manifest_one_before="$temporary_root/tree-manifest-one-before"
tree_manifest_two_before="$temporary_root/tree-manifest-two-before"
if ! write_tree_manifest "$build_one" "$tree_manifest_one_before" ||
   ! write_tree_manifest "$build_two" "$tree_manifest_two_before"; then
  fail source
fi

maven_user_home="$temporary_root/maven-user"
if ! mkdir -m 700 -- \
  "$maven_user_home" \
  "$temporary_root/home-one" "$temporary_root/home-two" \
  "$temporary_root/maven-repository-one" "$temporary_root/maven-repository-two" \
  "$temporary_root/tmp-one" "$temporary_root/tmp-two"; then
  fail tools
fi

run_candidate_build() {
  local build_root=$1
  local home_root=$2
  local local_repository=$3
  local temporary_directory=$4
  local log_path=$5

  (
    CDPATH= cd -- "$build_root"
    clean_environment=(
      "HOME=$home_root"
      'LANG=C'
      'LC_ALL=C'
      "MAVEN_USER_HOME=$maven_user_home"
      "PATH=$validated_path"
      "TMPDIR=$temporary_directory"
      'TZ=UTC'
    )
    if [[ -n $validated_java_home ]]; then
      clean_environment+=("JAVA_HOME=$validated_java_home")
    fi
    env -i \
      "${clean_environment[@]}" \
      ./mvnw \
        -B \
        -ntp \
        -Pfirst-ga-candidate \
        -Drevision=1.0.0 \
        -DskipTests \
        -Dmaven.repo.local="$local_repository" \
        clean \
        package
  ) >"$log_path" 2>&1
}

if ! run_candidate_build \
  "$build_one" "$temporary_root/home-one" "$temporary_root/maven-repository-one" \
  "$temporary_root/tmp-one" "$temporary_root/build-one.log"; then
  fail build-one
fi
if ! run_candidate_build \
  "$build_two" "$temporary_root/home-two" "$temporary_root/maven-repository-two" \
  "$temporary_root/tmp-two" "$temporary_root/build-two.log"; then
  fail build-two
fi

tree_manifest_one_after="$temporary_root/tree-manifest-one-after"
tree_manifest_two_after="$temporary_root/tree-manifest-two-after"
if ! write_tree_manifest "$build_one" "$tree_manifest_one_after" ||
   ! write_tree_manifest "$build_two" "$tree_manifest_two_after" ||
   ! cmp -s -- "$tree_manifest_one_before" "$tree_manifest_one_after" ||
   ! cmp -s -- "$tree_manifest_two_before" "$tree_manifest_two_after"; then
  fail source
fi

if ! python3 - "$temporary_root/build-one.log" "$temporary_root/build-two.log" \
  >"$temporary_root/plugin-absence.log" 2>&1 <<'PY'
import sys
from pathlib import Path

for name in sys.argv[1:]:
    data = Path(name).read_bytes().lower()
    if b"central-publishing-maven-plugin" in data or b"org.sonatype.central" in data:
        raise SystemExit(1)
PY
then
  fail configuration
fi

layout_one="$temporary_root/layout-one"
layout_two="$temporary_root/layout-two"
github_one="$temporary_root/github-one"
github_two="$temporary_root/github-two"
if ! mkdir -m 700 -- "$layout_one" "$layout_two" "$github_one" "$github_two"; then
  fail tools
fi

run_artifact_python() {
  python3 - "$@" <<'PY'
# FIXTUREGUARD_CANDIDATE_PYTHON_BEGIN
import hashlib
import os
import re
import shutil
import stat
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile
from collections import Counter
from pathlib import Path, PurePosixPath

VERSION = "1.0.0"
GROUP = "io.github.alloysp"
PREFIX = "io/github/alloysp"
DESCRIPTION = "Java 21 build for the local-first FixturePrivacyLint checker."
PROJECT_URL = "https://github.com/AlloysP/fixtureprivacylint"
LICENSE = ("Apache License, Version 2.0", "https://www.apache.org/licenses/LICENSE-2.0.txt", "repo")
DEVELOPER = ("AlloysP", "AlloysP", "https://github.com/AlloysP")
SCM = (
    "scm:git:https://github.com/AlloysP/fixtureprivacylint.git",
    "scm:git:ssh://git@github.com/AlloysP/fixtureprivacylint.git",
    PROJECT_URL,
)
HASHES = ("md5", "sha1", "sha256")
BASE_PAYLOADS = (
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
EXPECTED_LAYOUT = frozenset(
    list(BASE_PAYLOADS)
    + [name + ".asc" for name in BASE_PAYLOADS]
    + [name + "." + algorithm for name in BASE_PAYLOADS for algorithm in HASHES]
)
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def reject():
    raise SystemExit(1)


def regular_file(path, *, nonempty=True, limit=None):
    if path.is_symlink() or not path.is_file():
        reject()
    size = path.stat().st_size
    if nonempty and size == 0:
        reject()
    if limit is not None and size > limit:
        reject()
    return path


def safe_zip(path):
    regular_file(path, limit=128 * 1024 * 1024)
    try:
        archive = zipfile.ZipFile(path, "r")
    except (OSError, zipfile.BadZipFile):
        reject()
    with archive:
        if archive.comment != b"" or archive.testzip() is not None:
            reject()
        entries = archive.infolist()
        names = [entry.filename for entry in entries]
        if not entries or any(count != 1 for count in Counter(names).values()):
            reject()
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
            if entry.flag_bits & 0x1 or entry.comment != b"":
                reject()
            mode = entry.external_attr >> 16
            if entry.is_dir():
                if not name.endswith("/") or entry.file_size != 0 or (mode and not stat.S_ISDIR(mode)):
                    reject()
            elif name.endswith("/") or entry.file_size == 0 or (mode and not stat.S_ISREG(mode)):
                reject()
        return names, {entry.filename: archive.read(entry) for entry in entries if not entry.is_dir()}


def direct_text(root, name, required=True):
    nodes = root.findall("m:" + name, NS)
    if not nodes:
        if required:
            reject()
        return None
    if len(nodes) != 1:
        reject()
    node = nodes[0]
    text = node.text or ""
    if not text or text != text.strip():
        reject()
    return text


def validate_pom(path, artifact, packaging, dependencies):
    data = regular_file(path, limit=256 * 1024).read_bytes()
    if b"<!DOCTYPE" in data or b"<!ENTITY" in data or b"${" in data or b"SNAPSHOT" in data:
        reject()
    lowered = data.lower()
    if any(value in lowered for value in (
        b"fixtureprivacylint-cli", b"org.sonatype.central", b"central-publishing-maven-plugin",
        b"distributionmanagement", b"<repositories", b"<pluginrepositories",
    )):
        reject()
    try:
        root = ET.fromstring(data)
    except ET.ParseError:
        reject()
    if root.tag != "{" + NS["m"] + "}project":
        reject()
    if direct_text(root, "groupId") != GROUP or direct_text(root, "artifactId") != artifact:
        reject()
    actual_packaging = direct_text(root, "packaging", required=False) or "jar"
    if direct_text(root, "version") != VERSION or actual_packaging != packaging:
        reject()
    expected_name = {
        "fixtureprivacylint-parent": "FixturePrivacyLint Parent",
        "fixtureprivacylint-core": "FixturePrivacyLint Core",
        "fixtureprivacylint-maven-plugin": "FixturePrivacyLint Maven Plugin",
    }[artifact]
    if direct_text(root, "name") != expected_name or direct_text(root, "description") != DESCRIPTION:
        reject()
    if direct_text(root, "url") != PROJECT_URL:
        reject()
    licenses = root.findall("m:licenses/m:license", NS)
    if len(licenses) != 1 or tuple(direct_text(licenses[0], value) for value in ("name", "url", "distribution")) != LICENSE:
        reject()
    developers = root.findall("m:developers/m:developer", NS)
    if len(developers) != 1 or tuple(direct_text(developers[0], value) for value in ("id", "name", "url")) != DEVELOPER:
        reject()
    if developers[0].find("m:email", NS) is not None:
        reject()
    scm = root.find("m:scm", NS)
    if scm is None or tuple(direct_text(scm, value) for value in ("connection", "developerConnection", "url")) != SCM:
        reject()
    if artifact == "fixtureprivacylint-parent":
        if root.find("m:parent", NS) is not None:
            reject()
    else:
        parent = root.find("m:parent", NS)
        if parent is None or tuple(direct_text(parent, value) for value in ("groupId", "artifactId", "version")) != (
            GROUP, "fixtureprivacylint-parent", VERSION
        ):
            reject()
        if parent.find("m:relativePath", NS) is not None:
            reject()
    actual_dependencies = []
    for dependency in root.findall("m:dependencies/m:dependency", NS):
        actual_dependencies.append((
            direct_text(dependency, "groupId"),
            direct_text(dependency, "artifactId"),
            direct_text(dependency, "version"),
            direct_text(dependency, "scope", required=False) or "compile",
        ))
    if tuple(actual_dependencies) != tuple(dependencies):
        reject()


def validate_cli_pom(path):
    data = regular_file(path, limit=256 * 1024).read_bytes()
    if b"<!DOCTYPE" in data or b"<!ENTITY" in data or b"${" in data or b"SNAPSHOT" in data:
        reject()
    try:
        root = ET.fromstring(data)
    except ET.ParseError:
        reject()
    if direct_text(root, "groupId") != GROUP or direct_text(root, "artifactId") != "fixtureprivacylint-cli":
        reject()
    if direct_text(root, "version") != VERSION or (direct_text(root, "packaging", required=False) or "jar") != "jar":
        reject()
    parent = root.find("m:parent", NS)
    if parent is None or tuple(direct_text(parent, value) for value in ("groupId", "artifactId", "version")) != (
        GROUP, "fixtureprivacylint-parent", VERSION
    ):
        reject()
    dependencies = root.findall("m:dependencies/m:dependency", NS)
    if len(dependencies) != 1 or tuple(direct_text(dependencies[0], value) for value in ("groupId", "artifactId", "version")) != (
        GROUP, "fixtureprivacylint-core", VERSION
    ):
        reject()


def validate_sources(path, source_root, module):
    names, contents = safe_zip(path)
    source_directory = source_root / module / "src/main/java"
    expected = {}
    for source in sorted(source_directory.rglob("*.java")):
        if source.is_symlink() or not source.is_file():
            reject()
        relative = source.relative_to(source_directory).as_posix()
        expected[relative] = source.read_bytes()
    if not expected:
        reject()
    java_contents = {name: data for name, data in contents.items() if name.endswith(".java")}
    if java_contents != expected:
        reject()
    if any(name.startswith("META-INF/maven/") for name in names):
        reject()
    allowed_files = set(expected) | {"META-INF/MANIFEST.MF"}
    if set(contents) != allowed_files:
        reject()


def validate_javadocs(path, required_page):
    names, contents = safe_zip(path)
    required = {"META-INF/MANIFEST.MF", "index.html", "element-list", required_page}
    if not required.issubset(contents):
        reject()
    if len([name for name in contents if name.endswith(".html")]) < 8:
        reject()
    if sum(len(value) for value in contents.values()) < 50_000:
        reject()
    page = contents[required_page]
    if b"Generated by javadoc" not in page:
        reject()


def validate_binary(
    path,
    artifact,
    expected_pom,
    embedded_core_pom=None,
    source_root=None,
    dependency_jar=None,
):
    names, contents = safe_zip(path)
    required = {
        "fixtureprivacylint-core": "dev/fixtureguard/core/report/CanonicalReportV1.class",
        "fixtureprivacylint-maven-plugin": "dev/fixtureguard/maven/FixtureGuardCheckMojo.class",
        "fixtureprivacylint-cli": "dev/fixtureguard/cli/FixturePrivacyLintCli.class",
    }[artifact]
    if required not in contents:
        reject()
    properties = f"META-INF/maven/{GROUP}/{artifact}/pom.properties"
    if properties not in contents:
        reject()
    expected_properties = f"artifactId={artifact}\ngroupId={GROUP}\nversion={VERSION}\n".encode("ascii")
    if contents[properties] != expected_properties:
        reject()
    embedded_pom = f"META-INF/maven/{GROUP}/{artifact}/pom.xml"
    if contents.get(embedded_pom) != regular_file(expected_pom, limit=256 * 1024).read_bytes():
        reject()
    if artifact == "fixtureprivacylint-maven-plugin":
        descriptor = contents.get("META-INF/maven/plugin.xml")
        if descriptor is None:
            reject()
        try:
            descriptor_root = ET.fromstring(descriptor)
        except ET.ParseError:
            reject()
        if descriptor_root.tag != "plugin" or b"SNAPSHOT" in descriptor:
            reject()
        descriptor_gav = tuple(descriptor_root.findtext(value) for value in ("groupId", "artifactId", "version"))
        if descriptor_gav != (GROUP, "fixtureprivacylint-maven-plugin", VERSION):
            reject()
        descriptor_dependencies = tuple(
            tuple(dependency.findtext(value) for value in ("groupId", "artifactId", "type", "version"))
            for dependency in descriptor_root.findall("dependencies/dependency")
        )
        if descriptor_dependencies != (
            (GROUP, "fixtureprivacylint-core", "jar", VERSION),
            ("org.snakeyaml", "snakeyaml-engine", "jar", "3.0.1"),
        ):
            reject()
        mojo_containers = descriptor_root.findall("mojos")
        mojos = descriptor_root.findall("mojos/mojo")
        if len(mojo_containers) != 1 or len(mojos) != 1:
            reject()
        mojo = mojos[0]
        if mojo.findtext("goal") != "check":
            reject()
        parameter_containers = mojo.findall("parameters")
        parameters = mojo.findall("parameters/parameter")
        parameter_metadata = (
            ("config", "java.lang.String", "false", "true"),
            ("project", "org.apache.maven.project.MavenProject", "true", "false"),
        )
        if len(parameter_containers) != 1 or len(parameters) != len(parameter_metadata):
            reject()
        for parameter, expected in zip(parameters, parameter_metadata):
            if parameter.attrib or [child.tag for child in parameter] != [
                "name", "type", "required", "editable", "description",
            ]:
                reject()
            if tuple(parameter.findtext(value) for value in ("name", "type", "required", "editable")) != expected:
                reject()
            description = parameter.find("description")
            if (
                description is None
                or description.attrib
                or list(description)
                or (description.text is not None and description.text.strip())
            ):
                reject()
        configurations = mojo.findall("configuration")
        if len(configurations) != 1:
            reject()
        configuration = configurations[0]
        configuration_children = list(configuration)
        if configuration.attrib or [child.tag for child in configuration_children] != ["config", "project"]:
            reject()
        config_parameter, project_parameter = configuration_children
        if (
            config_parameter.attrib != {"implementation": "java.lang.String"}
            or list(config_parameter)
            or config_parameter.text != "${fixtureprivacylint.config}"
            or project_parameter.attrib != {
                "implementation": "org.apache.maven.project.MavenProject",
                "default-value": "${project}",
            }
            or list(project_parameter)
            or (project_parameter.text is not None and project_parameter.text.strip())
        ):
            reject()
        actual_expressions = []
        for element in descriptor_root.iter():
            if element.text is not None and "${" in element.text:
                actual_expressions.append((element, "text", None, element.text))
            if element.tail is not None and "${" in element.tail:
                actual_expressions.append((element, "tail", None, element.tail))
            for attribute, value in element.attrib.items():
                if "${" in value:
                    actual_expressions.append((element, "attribute", attribute, value))
        expected_expressions = [
            (config_parameter, "text", None, "${fixtureprivacylint.config}"),
            (project_parameter, "attribute", "default-value", "${project}"),
        ]
        if actual_expressions != expected_expressions:
            reject()
        help_descriptor = contents.get(f"META-INF/maven/{GROUP}/fixtureprivacylint-maven-plugin/plugin-help.xml")
        if help_descriptor is None:
            reject()
        try:
            help_root = ET.fromstring(help_descriptor)
        except ET.ParseError:
            reject()
        if (
            help_root.findtext("groupId") != GROUP
            or help_root.findtext("artifactId") != "fixtureprivacylint-maven-plugin"
            or help_root.findtext("version") != VERSION
        ):
            reject()
    if artifact == "fixtureprivacylint-cli":
        if source_root is None or dependency_jar is None:
            reject()
        if contents.get("dev/fixtureguard/cli/artifact-version.txt") != b"1.0.0\n":
            reject()
        expected_manifest = (
            b"Manifest-Version: 1.0\r\n"
            b"Created-By: Maven JAR Plugin 3.5.0\r\n"
            b"Java-Version: 21\r\n"
            b"Build-Jdk-Spec: 21\r\n"
            b"Main-Class: dev.fixtureguard.cli.FixturePrivacyLintCli\r\n\r\n"
        )
        if contents.get("META-INF/MANIFEST.MF") != expected_manifest:
            reject()
        core_properties = contents.get(f"META-INF/maven/{GROUP}/fixtureprivacylint-core/pom.properties")
        expected_core_properties = f"artifactId=fixtureprivacylint-core\ngroupId={GROUP}\nversion={VERSION}\n".encode("ascii")
        if core_properties != expected_core_properties or embedded_core_pom is None:
            reject()
        if contents.get(f"META-INF/maven/{GROUP}/fixtureprivacylint-core/pom.xml") != regular_file(
            embedded_core_pom, limit=256 * 1024
        ).read_bytes():
            reject()
        required_classes = {
            "dev/fixtureguard/cli/FixturePrivacyLintCli.class",
            "dev/fixtureguard/core/report/CanonicalReportV1.class",
            "dev/fixtureguard/core/report/CanonicalReportV1TextRenderer.class",
            "dev/fixtureguard/core/report/CanonicalReportV1JsonRenderer.class",
            "dev/fixtureguard/core/report/CanonicalReportV1SarifRenderer.class",
            "org/snakeyaml/engine/v2/api/Load.class",
        }
        if not required_classes.issubset(contents):
            reject()
        snake_metadata = {
            "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.xml",
            "META-INF/maven/org.snakeyaml/snakeyaml-engine/pom.properties",
        }
        _, dependency_contents = safe_zip(dependency_jar)
        if "org/snakeyaml/engine/v2/api/Load.class" not in dependency_contents:
            reject()
        for name in snake_metadata:
            if name not in dependency_contents or contents.get(name) != dependency_contents[name]:
                reject()
        expected_metadata = {
            f"META-INF/maven/{GROUP}/fixtureprivacylint-cli/pom.xml",
            f"META-INF/maven/{GROUP}/fixtureprivacylint-cli/pom.properties",
            f"META-INF/maven/{GROUP}/fixtureprivacylint-core/pom.xml",
            f"META-INF/maven/{GROUP}/fixtureprivacylint-core/pom.properties",
        } | snake_metadata
        actual_metadata = {name for name in contents if name.startswith("META-INF/maven/")}
        if actual_metadata != expected_metadata:
            reject()
        license_names = sorted(name for name in contents if name.upper().startswith("META-INF/LICENSE"))
        notice_names = [name for name in contents if name.upper().startswith("META-INF/NOTICE")]
        if license_names != ["META-INF/LICENSE"] or notice_names:
            reject()
        if contents["META-INF/LICENSE"] != regular_file(source_root / "LICENSE", limit=256 * 1024).read_bytes():
            reject()
        for name, data in contents.items():
            if name.startswith(f"META-INF/maven/{GROUP}/") and (b"${" in data or b"0.1.0-SNAPSHOT" in data):
                reject()
            lowered = name.lower()
            uppered = name.upper()
            base = name.rsplit("/", 1)[-1]
            if (
                "dependency-reduced-pom" in lowered
                or lowered.endswith((".java", ".kt", ".kts", ".groovy", ".scala", ".jar"))
                or re.search(r"(?:^|/)(?:test|tests|test-fixtures?)(?:/|$)", lowered)
                or re.search(r"(?:Test|Tests|IT)(?:\$[^/]*)?[.]class$", base)
                or re.search(r"(?:^|/)module-info[.]class$", name, re.IGNORECASE)
                or uppered == "META-INF/INDEX.LIST"
                or (
                    uppered.startswith("META-INF/")
                    and (
                        uppered.rsplit("/", 1)[-1].endswith((".SF", ".DSA", ".RSA", ".EC"))
                        or uppered.rsplit("/", 1)[-1].startswith("SIG-")
                    )
                )
            ):
                reject()
            if name in {
                "META-INF/MANIFEST.MF",
                "META-INF/LICENSE",
                "dev/fixtureguard/cli/artifact-version.txt",
            } or name in expected_metadata:
                continue
            if re.fullmatch(r"dev/fixtureguard/cli/(?:[^/]+/)*[^/]+[.]class", name):
                continue
            if re.fullmatch(r"dev/fixtureguard/core/(?:[^/]+/)*[^/]+[.]class", name):
                continue
            if re.fullmatch(r"org/snakeyaml/engine/(?:[^/]+/)*[^/]+[.]class", name):
                continue
            if re.fullmatch(
                r"META-INF/services/[A-Za-z_$][A-Za-z0-9_$]*(?:[.][A-Za-z_$][A-Za-z0-9_$]*)*",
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


def destination(layout, relative):
    path = layout.joinpath(*PurePosixPath(relative).parts)
    path.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
    return path


def prepare(build_root, source_root, dependency_jar, layout, github):
    if any(path.exists() for path in (layout, github)):
        if any(path.is_symlink() or not path.is_dir() or any(path.iterdir()) for path in (layout, github)):
            reject()
    expected_inputs = {
        BASE_PAYLOADS[0]: build_root / "target/flattened-pom.xml",
        BASE_PAYLOADS[1]: build_root / "fixtureguard-core/target/flattened-pom.xml",
        BASE_PAYLOADS[2]: build_root / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}.jar",
        BASE_PAYLOADS[3]: build_root / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-sources.jar",
        BASE_PAYLOADS[4]: build_root / f"fixtureguard-core/target/fixtureprivacylint-core-{VERSION}-javadoc.jar",
        BASE_PAYLOADS[5]: build_root / "fixtureguard-maven-plugin/target/flattened-pom.xml",
        BASE_PAYLOADS[6]: build_root / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}.jar",
        BASE_PAYLOADS[7]: build_root / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}-sources.jar",
        BASE_PAYLOADS[8]: build_root / f"fixtureguard-maven-plugin/target/fixtureprivacylint-maven-plugin-{VERSION}-javadoc.jar",
    }
    for relative, source in expected_inputs.items():
        regular_file(source)
        target = destination(layout, relative)
        shutil.copyfile(source, target)
        os.chmod(target, 0o600)
    cli_source = regular_file(build_root / f"fixtureguard-cli/target/fixtureprivacylint-cli-{VERSION}.jar")
    cli_pom = regular_file(build_root / "fixtureguard-cli/target/flattened-pom.xml")
    cli_target = github / f"fixtureprivacylint-cli-{VERSION}.jar"
    shutil.copyfile(cli_source, cli_target)
    os.chmod(cli_target, 0o600)

    validate_pom(layout / BASE_PAYLOADS[0], "fixtureprivacylint-parent", "pom", ())
    validate_pom(layout / BASE_PAYLOADS[1], "fixtureprivacylint-core", "jar", (
        ("org.snakeyaml", "snakeyaml-engine", "3.0.1", "compile"),
    ))
    validate_pom(layout / BASE_PAYLOADS[5], "fixtureprivacylint-maven-plugin", "maven-plugin", (
        (GROUP, "fixtureprivacylint-core", VERSION, "compile"),
        ("org.apache.maven", "maven-plugin-api", "3.9.16", "provided"),
        ("org.apache.maven", "maven-core", "3.9.16", "provided"),
        ("org.apache.maven.plugin-tools", "maven-plugin-annotations", "3.15.2", "provided"),
    ))
    validate_cli_pom(cli_pom)
    validate_binary(layout / BASE_PAYLOADS[2], "fixtureprivacylint-core", layout / BASE_PAYLOADS[1])
    validate_binary(layout / BASE_PAYLOADS[6], "fixtureprivacylint-maven-plugin", layout / BASE_PAYLOADS[5])
    validate_binary(
        cli_target,
        "fixtureprivacylint-cli",
        cli_pom,
        layout / BASE_PAYLOADS[1],
        source_root,
        dependency_jar,
    )
    validate_sources(layout / BASE_PAYLOADS[3], source_root, "fixtureguard-core")
    validate_sources(layout / BASE_PAYLOADS[7], source_root, "fixtureguard-maven-plugin")
    validate_javadocs(layout / BASE_PAYLOADS[4], "dev/fixtureguard/core/report/CanonicalReportV1.html")
    validate_javadocs(layout / BASE_PAYLOADS[8], "dev/fixtureguard/maven/FixtureGuardCheckMojo.html")

    for relative in BASE_PAYLOADS:
        payload = layout / relative
        data = payload.read_bytes()
        for algorithm in HASHES:
            checksum = hashlib.new(algorithm, data).hexdigest().encode("ascii")
            checksum_path = Path(str(payload) + "." + algorithm)
            checksum_path.write_bytes(checksum)
            os.chmod(checksum_path, 0o600)
    cli_data = cli_target.read_bytes()
    cli_checksum = github / f"fixtureprivacylint-cli-{VERSION}.jar.sha256"
    cli_checksum.write_bytes(
        hashlib.sha256(cli_data).hexdigest().encode("ascii")
        + b"  " + cli_target.name.encode("ascii") + b"\n"
    )
    os.chmod(cli_checksum, 0o600)


def layout_files(layout):
    result = set()
    for path in layout.rglob("*"):
        if path.is_symlink():
            reject()
        if path.is_file():
            result.add(path.relative_to(layout).as_posix())
        elif not path.is_dir():
            reject()
    return result


def validate_checksums(layout):
    for relative in BASE_PAYLOADS:
        payload = regular_file(layout / relative)
        data = payload.read_bytes()
        regular_file(Path(str(payload) + ".asc"), limit=1024 * 1024)
        for algorithm in HASHES:
            checksum_path = regular_file(Path(str(payload) + "." + algorithm), limit=256)
            expected = hashlib.new(algorithm, data).hexdigest().encode("ascii")
            if checksum_path.read_bytes() != expected:
                reject()


def validate_github(github):
    jar = regular_file(github / f"fixtureprivacylint-cli-{VERSION}.jar")
    checksum = regular_file(github / f"fixtureprivacylint-cli-{VERSION}.jar.sha256", limit=256)
    actual = {path.name for path in github.iterdir() if path.is_file() and not path.is_symlink()}
    expected = {jar.name, checksum.name}
    if actual != expected or any(path.is_symlink() or not path.is_file() for path in github.iterdir()):
        reject()
    line = checksum.read_bytes()
    expected_line = hashlib.sha256(jar.read_bytes()).hexdigest().encode("ascii") + b"  " + jar.name.encode("ascii") + b"\n"
    if line != expected_line or not re.fullmatch(rb"[0-9a-f]{64}  fixtureprivacylint-cli-1[.]0[.]0[.]jar\n", line):
        reject()


def write_archive(layout, output):
    names = sorted(EXPECTED_LAYOUT)
    output.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_STORED, allowZip64=False) as archive:
        archive.comment = b""
        for name in names:
            data = regular_file(layout / name).read_bytes()
            info = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.compress_type = zipfile.ZIP_STORED
            info.external_attr = (stat.S_IFREG | 0o644) << 16
            info.extra = b""
            info.comment = b""
            archive.writestr(info, data)
    os.chmod(output, 0o600)


def validate_archive(path, layout):
    names, contents = safe_zip(path)
    if names != sorted(EXPECTED_LAYOUT) or set(contents) != EXPECTED_LAYOUT:
        reject()
    with zipfile.ZipFile(path, "r") as archive:
        for entry in archive.infolist():
            if (
                entry.date_time != (1980, 1, 1, 0, 0, 0)
                or entry.compress_type != zipfile.ZIP_STORED
                or entry.extra != b""
                or entry.comment != b""
                or entry.create_system != 3
                or (entry.external_attr >> 16) != (stat.S_IFREG | 0o644)
            ):
                reject()
    for name, data in contents.items():
        if data != (layout / name).read_bytes():
            reject()
    combined = b"\x00".join(contents.values())
    if b'-----BEGIN PGP PRI' b'VATE KEY BLOCK-----' in combined:
        reject()


def finish(layout, github, output):
    if layout_files(layout) != EXPECTED_LAYOUT:
        reject()
    validate_checksums(layout)
    validate_github(github)
    write_archive(layout, output)
    duplicate = output.with_name(output.name + ".duplicate")
    write_archive(layout, duplicate)
    if output.read_bytes() != duplicate.read_bytes():
        reject()
    duplicate.unlink()
    validate_archive(output, layout)


def compare(layout_one, github_one, layout_two, github_two):
    unsigned = sorted(name for name in EXPECTED_LAYOUT if not name.endswith(".asc"))
    if len(unsigned) != 36:
        reject()
    for name in unsigned:
        if (layout_one / name).read_bytes() != (layout_two / name).read_bytes():
            reject()
    github_names = (f"fixtureprivacylint-cli-{VERSION}.jar", f"fixtureprivacylint-cli-{VERSION}.jar.sha256")
    for name in github_names:
        if (github_one / name).read_bytes() != (github_two / name).read_bytes():
            reject()
    if len(unsigned) + len(github_names) != 38:
        reject()


def validate_privacy(secret_paths, output_paths):
    private_values = tuple(regular_file(path, limit=256 * 1024).read_bytes() for path in secret_paths)
    if any(not value for value in private_values):
        reject()
    for path in output_paths:
        if path.is_symlink():
            reject()
        candidates = [path] if path.is_file() else [item for item in path.rglob("*") if item.is_file()]
        if not path.is_file() and not path.is_dir():
            reject()
        for candidate in candidates:
            if candidate.is_symlink():
                reject()
            data = candidate.read_bytes()
            if any(private_value in data for private_value in private_values):
                reject()
            if b'-----BEGIN PGP PRI' b'VATE KEY BLOCK-----' in data:
                reject()


mode = sys.argv[1]
arguments = [Path(value) for value in sys.argv[2:]]
if mode == "prepare" and len(arguments) == 5:
    prepare(*arguments)
elif mode == "finish" and len(arguments) == 3:
    finish(*arguments)
elif mode == "compare" and len(arguments) == 4:
    compare(*arguments)
elif mode == "verify-archive" and len(arguments) == 2:
    validate_archive(arguments[1], arguments[0])
elif mode == "privacy" and len(arguments) >= 3:
    validate_privacy(arguments[:2], arguments[2:])
else:
    reject()
# FIXTUREGUARD_CANDIDATE_PYTHON_END
PY
}

if ! run_artifact_python prepare \
  "$build_one" "$build_one" \
  "$temporary_root/maven-repository-one/org/snakeyaml/snakeyaml-engine/3.0.1/snakeyaml-engine-3.0.1.jar" \
  "$layout_one" "$github_one" \
  >"$temporary_root/prepare-one.log" 2>&1; then
  fail assemble-one
fi
if ! run_artifact_python prepare \
  "$build_two" "$build_two" \
  "$temporary_root/maven-repository-two/org/snakeyaml/snakeyaml-engine/3.0.1/snakeyaml-engine-3.0.1.jar" \
  "$layout_two" "$github_two" \
  >"$temporary_root/prepare-two.log" 2>&1; then
  fail assemble-two
fi

if ! python3 - "$private_root" >"$temporary_root/key-material.log" 2>&1 <<'PY'
import os
import secrets
import sys
from pathlib import Path

root = Path(sys.argv[1])
passphrase = secrets.token_urlsafe(48)
marker = "fixtureguard-synthetic-private-" + secrets.token_hex(32)
(root / "passphrase").write_text(passphrase, encoding="ascii")
(root / "privacy-marker").write_text(marker, encoding="ascii")
(root / "key-parameters").write_text(
    "Key-Type: RSA\n"
    "Key-Length: 3072\n"
    "Key-Usage: sign\n"
    "Name-Real: FixtureGuard Synthetic Candidate\n"
    "Name-Email: fixtureguard-candidate@example.invalid\n"
    "Expire-Date: 1d\n"
    f"Passphrase: {passphrase}\n"
    "%commit\n",
    encoding="ascii",
)
for name in ("passphrase", "privacy-marker", "key-parameters"):
    os.chmod(root / name, 0o600)
PY
then
  fail signing
fi
for secret_file in "$private_root/passphrase" "$private_root/privacy-marker" "$private_root/key-parameters"; do
  if [[ -L $secret_file || $(stat -c '%a' -- "$secret_file" 2>/dev/null) != 600 ]]; then
    fail signing
  fi
done

if ! gpg \
  --batch \
  --homedir "$private_root/sign-home" \
  --no-auto-key-retrieve \
  --pinentry-mode loopback \
  --generate-key "$private_root/key-parameters" \
  >"$temporary_root/gpg-generate.log" 2>&1; then
  fail signing
fi
if ! fingerprint=$(
  gpg --batch --homedir "$private_root/sign-home" --with-colons --list-secret-keys 2>/dev/null |
    awk -F: '$1 == "fpr" { print $10 }'
); then
  fail signing
fi
if [[ ! $fingerprint =~ ^[0-9A-F]{40}$ || $fingerprint == *$'\n'* ]]; then
  fail signing
fi
if ! gpg --batch --homedir "$private_root/sign-home" --armor --export "$fingerprint" \
  >"$private_root/public-key.asc" 2>"$temporary_root/gpg-export.log"; then
  fail signing
fi
chmod 600 -- "$private_root/public-key.asc"
if ! gpg --batch --homedir "$private_root/verify-home" --import "$private_root/public-key.asc" \
  >"$temporary_root/gpg-import.log" 2>&1; then
  fail signing
fi

base_payloads=(
  'io/github/alloysp/fixtureprivacylint-parent/1.0.0/fixtureprivacylint-parent-1.0.0.pom'
  'io/github/alloysp/fixtureprivacylint-core/1.0.0/fixtureprivacylint-core-1.0.0.pom'
  'io/github/alloysp/fixtureprivacylint-core/1.0.0/fixtureprivacylint-core-1.0.0.jar'
  'io/github/alloysp/fixtureprivacylint-core/1.0.0/fixtureprivacylint-core-1.0.0-sources.jar'
  'io/github/alloysp/fixtureprivacylint-core/1.0.0/fixtureprivacylint-core-1.0.0-javadoc.jar'
  'io/github/alloysp/fixtureprivacylint-maven-plugin/1.0.0/fixtureprivacylint-maven-plugin-1.0.0.pom'
  'io/github/alloysp/fixtureprivacylint-maven-plugin/1.0.0/fixtureprivacylint-maven-plugin-1.0.0.jar'
  'io/github/alloysp/fixtureprivacylint-maven-plugin/1.0.0/fixtureprivacylint-maven-plugin-1.0.0-sources.jar'
  'io/github/alloysp/fixtureprivacylint-maven-plugin/1.0.0/fixtureprivacylint-maven-plugin-1.0.0-javadoc.jar'
)

signature_count=0
for layout in "$layout_one" "$layout_two"; do
  for relative in "${base_payloads[@]}"; do
    payload="$layout/$relative"
    signature="$payload.asc"
    if ! gpg \
      --batch \
      --homedir "$private_root/sign-home" \
      --no-auto-key-retrieve \
      --pinentry-mode loopback \
      --passphrase-file "$private_root/passphrase" \
      --local-user "$fingerprint!" \
      --digest-algo SHA512 \
      --armor \
      --detach-sign \
      --output "$signature" \
      -- "$payload" \
      >"$temporary_root/gpg-sign.log" 2>&1; then
      fail signing
    fi
    chmod 600 -- "$signature"
    status_path="$temporary_root/gpg-status-$signature_count"
    if ! gpg \
      --batch \
      --homedir "$private_root/verify-home" \
      --no-auto-key-retrieve \
      --status-fd 1 \
      --verify "$signature" "$payload" \
      >"$status_path" 2>"$temporary_root/gpg-verify.log"; then
      fail signing
    fi
    if ! python3 - "$status_path" "$fingerprint" >/dev/null 2>&1 <<'PY'
import sys
from pathlib import Path

lines = Path(sys.argv[1]).read_text("utf-8", errors="strict").splitlines()
fingerprint = sys.argv[2]
valid = [line for line in lines if line.startswith("[GNUPG:] VALIDSIG ")]
if len(valid) != 1 or valid[0].split()[2] != fingerprint:
    raise SystemExit(1)
if any(token in "\n".join(lines) for token in (" BADSIG ", " ERRSIG ", " NO_PUBKEY ", " EXPKEYSIG ", " REVKEYSIG ")):
    raise SystemExit(1)
PY
    then
      fail signing
    fi
    signature_count=$((signature_count + 1))
  done
done
if ((signature_count != 18)); then
  fail signing
fi

archive_one="$temporary_root/fixtureguard-central-one.zip"
archive_two="$temporary_root/fixtureguard-central-two.zip"
if ! run_artifact_python finish "$layout_one" "$github_one" "$archive_one" \
  >"$temporary_root/finish-one.log" 2>&1; then
  fail assemble-one
fi
if ! run_artifact_python finish "$layout_two" "$github_two" "$archive_two" \
  >"$temporary_root/finish-two.log" 2>&1; then
  fail assemble-two
fi
if ! run_artifact_python compare "$layout_one" "$github_one" "$layout_two" "$github_two" \
  >"$temporary_root/compare.log" 2>&1; then
  fail reproducibility
fi

expected_version="$temporary_root/expected-version"
printf '%s\n' 'fixtureguard.version.v1 artifactVersion=1.0.0' >"$expected_version"
for index in one two; do
  if [[ $index == one ]]; then
    cli_jar="$github_one/fixtureprivacylint-cli-1.0.0.jar"
  else
    cli_jar="$github_two/fixtureprivacylint-cli-1.0.0.jar"
  fi
  stdout_path="$temporary_root/version-$index.stdout"
  stderr_path="$temporary_root/version-$index.stderr"
  set +e
  (
    CDPATH= cd -- "$temporary_root"
    runtime_environment=(
      'LANG=C'
      'LC_ALL=C'
      "PATH=$validated_path"
      'TZ=UTC'
    )
    if [[ -n $validated_java_home ]]; then
      runtime_environment+=("JAVA_HOME=$validated_java_home")
    fi
    env -i \
      "${runtime_environment[@]}" \
      java -jar "$cli_jar" version
  ) >"$stdout_path" 2>"$stderr_path"
  version_status=$?
  set -e
  if ((version_status != 0)) || [[ -s $stderr_path ]] || ! cmp -s -- "$expected_version" "$stdout_path"; then
    fail artifact
  fi
done

if ! run_artifact_python privacy \
  "$private_root/privacy-marker" "$private_root/passphrase" \
  "$archive_one" "$archive_two" "$github_one" "$github_two" \
  >"$temporary_root/privacy-output.log" 2>&1; then
  fail artifact
fi

refs_after="$temporary_root/refs-after"
if ! git --no-replace-objects for-each-ref --format='%(refname)%00%(objectname)%00%(objecttype)' \
  >"$refs_after" 2>/dev/null ||
   ! cmp -s -- "$refs_before" "$refs_after"; then
  fail source
fi
if ! head_after=$(git --no-replace-objects rev-parse --verify 'HEAD^{commit}' 2>/dev/null) ||
   [[ $head_after != "$head_before" ]] ||
   ! require_clean_worktree; then
  fail worktree
fi

target_root="$repository_root/target"
if [[ -L $target_root || ( -e $target_root && ! -d $target_root ) ]]; then
  fail artifact
fi
if [[ ! -d $target_root ]] && ! mkdir -- "$target_root"; then
  fail artifact
fi
if [[ -L $target_root ]] ||
   ! resolved_target_root=$(CDPATH= cd -- "$target_root" 2>/dev/null && pwd -P) ||
   [[ $resolved_target_root != "$target_root" ]]; then
  fail artifact
fi
candidate_output_safe=1
promotion_stage="$target_root/.first-ga-candidate-stage"
if [[ -L $candidate_output || ( -e $candidate_output && ! -d $candidate_output ) ||
      -e $promotion_stage || -L $promotion_stage ]]; then
  fail artifact
fi
if ! mkdir -m 700 -- "$promotion_stage" "$promotion_stage/central" "$promotion_stage/github"; then
  fail artifact
fi
if ! cp -- "$archive_two" "$promotion_stage/central/fixtureguard-central-1.0.0.zip" ||
   ! cp -- "$github_two/fixtureprivacylint-cli-1.0.0.jar" "$promotion_stage/github/fixtureprivacylint-cli-1.0.0.jar" ||
   ! cp -- "$github_two/fixtureprivacylint-cli-1.0.0.jar.sha256" "$promotion_stage/github/fixtureprivacylint-cli-1.0.0.jar.sha256"; then
  fail artifact
fi
if ! chmod 755 -- "$promotion_stage" "$promotion_stage/central" "$promotion_stage/github" ||
   ! chmod 644 -- \
      "$promotion_stage/central/fixtureguard-central-1.0.0.zip" \
      "$promotion_stage/github/fixtureprivacylint-cli-1.0.0.jar" \
      "$promotion_stage/github/fixtureprivacylint-cli-1.0.0.jar.sha256"; then
  fail artifact
fi
if ! cmp -s -- "$archive_two" "$promotion_stage/central/fixtureguard-central-1.0.0.zip" ||
   ! cmp -s -- "$github_two/fixtureprivacylint-cli-1.0.0.jar" "$promotion_stage/github/fixtureprivacylint-cli-1.0.0.jar" ||
   ! cmp -s -- "$github_two/fixtureprivacylint-cli-1.0.0.jar.sha256" "$promotion_stage/github/fixtureprivacylint-cli-1.0.0.jar.sha256"; then
  fail artifact
fi
if [[ -d $candidate_output ]] && ! rm -rf -- "$candidate_output"; then
  fail artifact
fi
if ! mv -- "$promotion_stage" "$candidate_output"; then
  fail artifact
fi
promotion_stage=''

refs_promoted="$temporary_root/refs-promoted"
if ! git --no-replace-objects for-each-ref --format='%(refname)%00%(objectname)%00%(objecttype)' \
  >"$refs_promoted" 2>/dev/null ||
   ! cmp -s -- "$refs_before" "$refs_promoted" ||
   ! promoted_head=$(git --no-replace-objects rev-parse --verify 'HEAD^{commit}' 2>/dev/null) ||
   [[ $promoted_head != "$head_before" ]] ||
   ! require_clean_worktree; then
  fail source
fi

if ! safe_remove_temporary_root; then
  fail cleanup
fi
cleanup_complete=1

printf '%s outcome=local-candidate-validated sourceSha=%s centralFiles=45 githubFiles=2 reproducibleUnsigned=38 signaturesVerified=18\n' \
  "$outcome_prefix" "$head_before" >&4

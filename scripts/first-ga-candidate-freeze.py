#!/usr/bin/env python3
r"""Issue #463 owner: first-GA candidate freeze from the exact public release commit (playbook row R5).

Run from the root of a clean clone of this repository at one exact merged commit:

    python3 -I -B scripts/first-ga-candidate-freeze.py build <tooling-commit> <public-clone> \
        <public-commit> <public-tree> <public-file-count> <new-attempt-directory>
    python3 -I -B scripts/first-ga-candidate-freeze.py check <unsigned-directory> \
        <unsigned-inventory> <unsigned-inventory-sha256>
    python3 -I -B scripts/first-ga-candidate-freeze.py sign <unsigned-directory> \
        <unsigned-inventory> <unsigned-inventory-sha256> <full-fingerprint> <new-signature-directory>
    python3 -I -B scripts/first-ga-candidate-freeze.py seal <unsigned-directory> \
        <unsigned-inventory> <unsigned-inventory-sha256> <signature-directory> <full-fingerprint> \
        <keyserver> <new-output-directory>

Every operand is required; nothing has a default.

build   Runs inside the dedicated D033 qualification distribution. It binds this tooling to the given
        commit; verifies the supplied local clone of the public release repository (remote, refs,
        commit, tree, file count, object closure, absence of the tooling commit); authenticates Temurin,
        Maven and the Maven Wrapper with the merged #339 owner's primitives; populates the candidate
        closure with one networked strict-checksum build and requires it to equal the committed pins
        exactly; checks isolation by effect; builds two separate exports of the commit offline in
        sandboxes at version 1.0.0; validates both product sets with the candidate tool's validator;
        writes the MD5, SHA-1 and SHA-256 files and the CLI checksum asset; compares the 36 Central and
        2 GitHub unsigned files byte for byte; runs the expected-red controls; re-verifies every input;
        and only then writes the unsigned set and its deterministic inventory, with one last control on
        the kept set.
check   Compares a copy of the unsigned set with the unsigned inventory. Public data only.
sign    Run only by the Human key custodian, outside any build workspace. It checks every payload
        against the unsigned inventory and then runs the custodian's own `gpg` with its normal
        passphrase prompt. This tooling never generates, imports, exports, reads or stores a private key
        or a passphrase. It refuses operands that lie inside a build attempt directory.
seal    Public data only. It fetches the public key from the recorded keyserver into an explicit
        temporary keyring, requires full-fingerprint equality, verifies the nine signatures against that
        keyring only, refuses subkey signatures, runs its expected-red controls, assembles the 45-file
        Central bundle and the GitHub pair with every digest rechecked, and writes the final inventory.
        It refuses operands that lie inside a build attempt directory.

Any failure stops the step. Nothing is retried, cleaned or reused, and no blocking step waits longer
than one hour. Evidence holds outcomes, counts, public identities and digests only. Exit 0 means every
check of that step passed; it is never by itself a qualified D033 result, a candidate freeze or a
release state, which also need the Human acceptance-record checks, approvals and the other retained
gates.
"""

from __future__ import annotations

import hashlib
import importlib.util
import io
import json
import os
import re
import shutil
import signal
import socket
import stat
import subprocess
import sys
import sysconfig
import time
import zipfile
from pathlib import Path

sys.dont_write_bytecode = True  # the tooling clone must stay clean

PINS_SCHEMA = "fixtureguard.first-ga.candidate-freeze.pins.v1"
EVIDENCE_SCHEMA = "fixtureguard.first-ga.candidate-freeze.evidence.v1"
UNSIGNED_SCHEMA = "fixtureguard.first-ga.candidate-freeze.unsigned-inventory.v1"
FROZEN_SCHEMA = "fixtureguard.first-ga.candidate-freeze.frozen-inventory.v1"
HERE = Path(__file__).resolve()
REPOSITORY = HERE.parents[1]
PINS_PATH = HERE.with_suffix(".json")
PREREQUISITES = "first-ga-java-maven-prerequisites.py"
CANDIDATE_TOOL = "first-ga-candidate-check.sh"
TOOLING_FILES = (
    "scripts/first-ga-candidate-freeze.py",
    "scripts/first-ga-candidate-freeze.json",
    "scripts/first-ga-java-maven-prerequisites.py",
    "scripts/first-ga-java-maven-prerequisites.json",
    "scripts/first-ga-candidate-check.sh",
)
VALIDATOR_BEGIN = "# FIXTUREGUARD_CANDIDATE_PYTHON_BEGIN"
VALIDATOR_END = "# FIXTUREGUARD_CANDIDATE_PYTHON_END"

VERSION = "1.0.0"
GROUP = "io.github.alloysp"
PREFIX = "io/github/alloysp"
PAYLOADS = (
    ("fixtureprivacylint-parent", "", "pom"),
    ("fixtureprivacylint-core", "", "pom"),
    ("fixtureprivacylint-core", "", "jar"),
    ("fixtureprivacylint-core", "sources", "jar"),
    ("fixtureprivacylint-core", "javadoc", "jar"),
    ("fixtureprivacylint-maven-plugin", "", "pom"),
    ("fixtureprivacylint-maven-plugin", "", "jar"),
    ("fixtureprivacylint-maven-plugin", "sources", "jar"),
    ("fixtureprivacylint-maven-plugin", "javadoc", "jar"),
)
HASHES = ("md5", "sha1", "sha256")
CLI_JAR = f"fixtureprivacylint-cli-{VERSION}.jar"
GITHUB_NAMES = (CLI_JAR, CLI_JAR + ".sha256")
BUNDLE_NAME = f"fixtureguard-central-{VERSION}.zip"
VERSION_LINE = f"fixtureguard.version.v1 artifactVersion={VERSION}\n".encode("ascii")
CANDIDATE_ARGUMENTS = ["-Pfirst-ga-candidate", f"-Drevision={VERSION}", "-DskipTests"]
TARGETS = frozenset({"target", "fixtureguard-core/target", "fixtureguard-cli/target",
                     "fixtureguard-maven-plugin/target"})
DEPENDENCY_JAR = "org/snakeyaml/snakeyaml-engine/3.0.1/snakeyaml-engine-3.0.1.jar"
CONTROL_ARTIFACT = "org/apache/maven/plugins/maven-source-plugin/3.4.0/maven-source-plugin-3.4.0.jar"
ALLOWED_REFS = {"refs/heads/main": "", "refs/remotes/origin/main": "",
                "refs/remotes/origin/HEAD": "refs/remotes/origin/main"}
ALLOWED_CONFIG = {
    "core.repositoryformatversion": "0",
    "core.filemode": None,
    "core.bare": None,
    "core.logallrefupdates": None,
    "core.ignorecase": None,
    "core.symlinks": None,
    "remote.origin.fetch": "+refs/heads/*:refs/remotes/origin/*",
    "branch.main.remote": "origin",
    "branch.main.merge": "refs/heads/main",
}
PRIVATE_KEY_MARKER = b"-----BEGIN PGP PRI" b"VATE KEY BLOCK-----"
# One armored block: no armor header line, nothing before or after it.
SIGNATURE_FORM = re.compile(rb"-----BEGIN PGP SIGNATURE-----\n\n(?:[A-Za-z0-9+/=]{1,76}\n)+-----END PGP SIGNATURE-----\n")
BAD_SIGNATURE_STATUS = frozenset({"BADSIG", "ERRSIG", "EXPSIG", "EXPKEYSIG", "REVKEYSIG", "NO_PUBKEY",
                                  "KEYREVOKED", "KEYEXPIRED"})
HEX40 = re.compile(r"[0-9a-f]{40}")
HEX64 = re.compile(r"[0-9a-f]{64}")
FINGERPRINT = re.compile(r"[0-9A-F]{40}")


def load(filename: str):
    specification = importlib.util.spec_from_file_location(filename[:-3].replace("-", "_"),
                                                           HERE.with_name(filename))
    module = importlib.util.module_from_spec(specification)
    specification.loader.exec_module(module)
    return module


P = load(PREREQUISITES)  # the merged #339 owner, loaded unmodified
Fail = P.Fail
require = P.require
ONE_HOUR = P.ONE_HOUR


class Interrupted(BaseException):
    """A termination signal; the step fails closed."""


def interrupt(signum, frame):
    raise Interrupted()


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def blob_id(data: bytes) -> str:
    return hashlib.sha1(b"blob %d\0" % len(data) + data).hexdigest()


def read_regular(path: Path, category: str, limit: int = 256 * 1024 * 1024) -> bytes:
    try:
        named = path.lstat()
        require(stat.S_ISREG(named.st_mode) and named.st_size <= limit, category)
        return path.read_bytes()
    except OSError:
        raise Fail(category) from None


def canonical(value) -> bytes:
    return (json.dumps(value, indent=1, sort_keys=True, ensure_ascii=True) + "\n").encode("ascii")


def payload_rows() -> list[dict]:
    rows = []
    for artifact, classifier, extension in PAYLOADS:
        name = f"{artifact}-{VERSION}" + (f"-{classifier}" if classifier else "") + f".{extension}"
        rows.append({"path": f"{PREFIX}/{artifact}/{VERSION}/{name}", "gav": f"{GROUP}:{artifact}:{VERSION}",
                     "classifier": classifier, "extension": extension})
    return rows


PAYLOAD_PATHS = tuple(row["path"] for row in payload_rows())
CHECKSUM_PATHS = tuple(f"{path}.{algorithm}" for path in PAYLOAD_PATHS for algorithm in HASHES)
SIGNATURE_PATHS = tuple(path + ".asc" for path in PAYLOAD_PATHS)


def load_pins() -> dict:
    pins = json.loads(read_regular(PINS_PATH, "pins").decode("utf-8"))
    require(isinstance(pins, dict) and pins.get("schema") == PINS_SCHEMA, "pins")
    closure = pins.get("closure", {}).get("main")
    require(isinstance(closure, list) and closure and closure == sorted(closure), "pins")
    require(all(isinstance(e, list) and len(e) == 3 and HEX40.fullmatch(e[1]) and HEX64.fullmatch(e[2])
                for e in closure) and len({e[0] for e in closure}) == len(closure), "pins")
    require(isinstance(pins.get("keyservers"), list) and pins["keyservers"]
            and all(re.fullmatch(r"[a-z0-9.-]+", host) for host in pins["keyservers"]), "pins")
    for name in ("source", "tooling"):
        require(re.fullmatch(r"https://github\.com/AlloysP/[a-z-]+\.git", pins.get(name, {}).get("remote", ""))
                is not None, "pins")
    return pins


def tooling_digests() -> dict:
    return {name: sha256(read_regular(REPOSITORY / name, "tooling-changed")) for name in TOOLING_FILES}


def validator_source() -> bytes:
    lines = read_regular(HERE.with_name(CANDIDATE_TOOL), "validator").decode("utf-8").split("\n")
    require(lines.count(VALIDATOR_BEGIN) == 1 and lines.count(VALIDATOR_END) == 1, "validator")
    begin, end = lines.index(VALIDATOR_BEGIN), lines.index(VALIDATOR_END)
    require(begin < end, "validator")
    return ("\n".join(lines[begin + 1:end]) + "\n").encode("utf-8")


def run_validator(work: Path, category: str, *arguments: str) -> None:
    """Run the candidate tool's unmodified artifact validator, extracted through its markers."""
    validator = work / "validator.py"
    if not validator.exists():
        validator.write_bytes(validator_source())
    require(read_regular(validator, "validator") == validator_source(), "validator")
    result = P.run([sys.executable, "-I", "-B", str(validator), *arguments], category, env=P.tool_env(work))
    require(result.returncode == 0, category)


# ----------------------------------------------------------------------------- git and the public source


def git(work: Path, repository: Path, *arguments: str, category: str = "source-unavailable",
        data: bytes | None = None) -> bytes:
    environment = dict(P.tool_env(work), GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                       GIT_NO_REPLACE_OBJECTS="1", GIT_NO_LAZY_FETCH="1", GIT_TERMINAL_PROMPT="0",
                       GIT_OPTIONAL_LOCKS="0", LC_ALL="C", GIT_AUTHOR_NAME="FixtureGuard Control",
                       GIT_AUTHOR_EMAIL="control@example.invalid", GIT_COMMITTER_NAME="FixtureGuard Control",
                       GIT_COMMITTER_EMAIL="control@example.invalid", GIT_AUTHOR_DATE="2000-01-01T00:00:00Z",
                       GIT_COMMITTER_DATE="2000-01-01T00:00:00Z")
    try:
        result = subprocess.run(["git", "--no-replace-objects", "-C", os.fspath(repository), *arguments],
                                env=environment, input=data, stdin=None if data is not None else subprocess.DEVNULL,
                                capture_output=True, timeout=ONE_HOUR)
    except (OSError, subprocess.SubprocessError):
        raise Fail(category) from None
    require(result.returncode == 0, category)
    return result.stdout


def text(output: bytes) -> str:
    return output.decode("utf-8", "replace").strip()


def git_config(work: Path, repository: Path, category: str) -> dict:
    entries = {}
    for row in git(work, repository, "config", "--local", "--list", "-z", category=category).split(b"\0")[:-1]:
        key, _, value = row.partition(b"\n")
        entries.setdefault(key.decode("utf-8", "replace").lower(), []).append(value.decode("utf-8", "replace"))
    return entries


def tree_entries(work: Path, clone: Path, commit: str) -> list[tuple[str, str, bytes]]:
    rows = []
    for row in git(work, clone, "ls-tree", "-r", "-z", "--full-tree", commit).split(b"\0")[:-1]:
        meta, _, path = row.partition(b"\t")
        fields = meta.decode("ascii", "replace").split(" ")
        require(len(fields) == 3 and fields[0] in ("100644", "100755") and fields[1] == "blob"
                and HEX40.fullmatch(fields[2]) is not None, "source-entry")
        parts = path.split(b"/")
        require(bool(path) and all(part not in (b"", b".", b"..") and part.lower() != b".git" for part in parts)
                and b"\\" not in path and all(32 <= byte < 127 for byte in path), "source-entry")
        rows.append((fields[0], fields[2], path))
    return rows


def verify_source(work: Path, clone: Path, commit: str, tree: str, files: int, remote: str,
                  tooling_commit: str) -> None:
    """The supplied clone's refs and object database hold exactly the expected public commit (D025 identity
    stops). The remote is the clone's own configuration; the binding to the public repository is the commit."""
    require(clone.is_dir() and not clone.is_symlink(), "source-unavailable")
    # A development clone, or any repository holding the private tooling commit, is never a public source.
    try:
        git(work, clone, "cat-file", "-e", tooling_commit + "^{commit}", category="absent")
        private = True
    except Fail:
        private = False
    require(not private, "source-private-history")
    config = git_config(work, clone, "source-unavailable")
    require(text(git(work, clone, "remote")).split() == ["origin"], "source-remote")
    require(config.get("remote.origin.url") == [remote], "source-remote")
    for key, values in config.items():
        if key == "remote.origin.url":
            continue
        require(key in ALLOWED_CONFIG and len(values) == 1
                and ALLOWED_CONFIG[key] in (None, values[0]), "source-config")
    common = Path(text(git(work, clone, "rev-parse", "--path-format=absolute", "--git-common-dir")))
    require(not (common / "objects" / "info" / "alternates").exists()
            and text(git(work, clone, "rev-parse", "--is-shallow-repository")) == "false", "source-objects")
    refs = {}
    listing = git(work, clone, "for-each-ref", "--format=%(refname)%00%(objectname)%00%(objecttype)%00%(symref)")
    for row in listing.decode("utf-8", "replace").splitlines():
        fields = row.split("\0")
        require(len(fields) == 4 and fields[0] in ALLOWED_REFS and ALLOWED_REFS[fields[0]] == fields[3]
                and fields[2] == "commit", "source-refs")
        refs[fields[0]] = fields[1]
    require("refs/heads/main" in refs, "source-refs")
    require(text(git(work, clone, "symbolic-ref", "-q", "HEAD", category="source-refs")) == "refs/heads/main",
            "source-refs")
    require(all(value == commit for value in refs.values()), "source-commit")
    raw = git(work, clone, "cat-file", "commit", commit, category="source-commit")
    require(hashlib.sha1(b"commit %d\0" % len(raw) + raw).hexdigest() == commit, "source-commit")
    require(raw.split(b"\n", 1)[0] == b"tree " + tree.encode("ascii"), "source-tree")
    require(text(git(work, clone, "rev-parse", commit + "^{tree}")) == tree, "source-tree")
    present = set(text(git(work, clone, "cat-file", "--batch-all-objects", "--batch-check=%(objectname)")).split())
    reachable = set(text(git(work, clone, "rev-list", "--objects", "--no-object-names", commit)).split())
    require(present == reachable, "source-objects")
    require(len(tree_entries(work, clone, commit)) == files, "source-files")
    if config.get("core.bare") != ["true"]:
        status = git(work, clone, "status", "--porcelain=v1", "--untracked-files=all", "--ignored")
        require(status == b"", "source-dirty")


def disk_tree_id(root: Path, skip: frozenset = frozenset()) -> str:
    """The Git tree identity of a directory, recomputed from its bytes and modes."""

    def tree(directory: Path, prefix: str) -> bytes:
        entries = []
        for name in os.listdir(directory):
            relative = prefix + name
            if relative in skip:
                continue
            path = directory / name
            mode = path.lstat().st_mode
            encoded = name.encode("utf-8", "surrogateescape")
            if stat.S_ISDIR(mode):
                entries.append((encoded + b"/", b"40000", encoded, tree(path, relative + "/")))
            elif stat.S_ISREG(mode):
                data = path.read_bytes()
                entries.append((encoded, b"100755" if mode & 0o100 else b"100644", encoded,
                                hashlib.sha1(b"blob %d\0" % len(data) + data).digest()))
            else:
                raise Fail("source-entry")
        require(bool(entries), "source-entry")  # Git holds no empty directory
        body = b"".join(mode + b" " + name + b"\0" + identity for _, mode, name, identity in sorted(entries))
        return hashlib.sha1(b"tree %d\0" % len(body) + body).digest()

    try:
        return tree(root, "").hex()
    except OSError:
        raise Fail("source-entry") from None


def export(work: Path, clone: Path, commit: str, tree: str, destination: Path) -> None:
    """Write a plain export of the commit: raw blob bytes and modes, no Git metadata, no filters."""
    entries = tree_entries(work, clone, commit)
    identities = sorted({identity for _, identity, _ in entries})
    stream = git(work, clone, "cat-file", "--batch", data=("\n".join(identities) + "\n").encode("ascii"))
    blobs, position = {}, 0
    for identity in identities:
        end = stream.find(b"\n", position)
        header = stream[position:end].split(b" ") if end >= 0 else []
        require(len(header) == 3 and header[0] == identity.encode("ascii") and header[1] == b"blob"
                and header[2].isdigit(), "source-objects")
        size = int(header[2])
        content = stream[end + 1:end + 1 + size]
        require(len(content) == size and stream[end + 1 + size:end + 2 + size] == b"\n"
                and blob_id(content) == identity, "source-objects")
        blobs[identity] = content
        position = end + 2 + size
    require(position == len(stream), "source-objects")
    destination.mkdir(mode=0o700)
    for mode, identity, path in entries:
        target = destination / os.fsdecode(path)
        target.parent.mkdir(parents=True, exist_ok=True)
        descriptor = os.open(target, os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW, 0o600)
        with os.fdopen(descriptor, "wb") as handle:
            handle.write(blobs[identity])
        target.chmod(0o755 if mode == "100755" else 0o644)
    require(disk_tree_id(destination) == tree, "source-tree")


# ----------------------------------------------------------------------------- unsigned set and inventories


def expected_files(inventory: dict) -> dict:
    central = inventory["central"]["payloads"] + inventory["central"]["checksums"]
    files = {"central/" + row["path"]: (row["size"], row["sha256"]) for row in central}
    files.update({"github/" + row["name"]: (row["size"], row["sha256"]) for row in inventory["github"]})
    return files


def listing(root: Path, category: str) -> set:
    names = set()
    try:
        for current, directories, files in os.walk(root, onerror=P.walk_error):
            for name in directories + files:
                path = Path(current, name)
                mode = path.lstat().st_mode
                require(stat.S_ISDIR(mode) or stat.S_ISREG(mode), category)
                if stat.S_ISREG(mode):
                    names.add(path.relative_to(root).as_posix())
    except OSError:
        raise Fail(category) from None
    return names


def parse_unsigned(data: bytes, digest: str) -> dict:
    require(HEX64.fullmatch(digest) is not None and sha256(data) == digest, "inventory-digest")
    try:
        inventory = json.loads(data.decode("ascii"))
    except ValueError:
        raise Fail("inventory-form") from None
    require(isinstance(inventory, dict) and canonical(inventory) == data, "inventory-form")
    require(set(inventory) == {"schema", "version", "source", "tooling", "tools", "central", "github"}
            and inventory["schema"] == UNSIGNED_SCHEMA and inventory["version"] == VERSION, "inventory-form")

    def rows(value, keys: tuple, names: tuple, name_key: str) -> None:
        require(isinstance(value, list) and [row.get(name_key) if isinstance(row, dict) else None
                                             for row in value] == list(names), "inventory-form")
        for row in value:
            require(set(row) == set(keys) and isinstance(row["size"], int) and row["size"] > 0
                    and isinstance(row["sha256"], str) and HEX64.fullmatch(row["sha256"]) is not None,
                    "inventory-form")

    central = inventory["central"]
    require(isinstance(central, dict) and set(central) == {"payloads", "checksums"}, "inventory-form")
    rows(central["payloads"], ("path", "gav", "classifier", "extension", "size", "sha256"), PAYLOAD_PATHS, "path")
    rows(central["checksums"], ("path", "size", "sha256"), CHECKSUM_PATHS, "path")
    rows(inventory["github"], ("name", "size", "sha256"), GITHUB_NAMES, "name")
    require([{key: row[key] for key in ("path", "gav", "classifier", "extension")}
             for row in central["payloads"]] == payload_rows(), "inventory-form")
    tooling = inventory["tooling"]
    require(isinstance(tooling, dict) and isinstance(tooling.get("files"), dict), "inventory-form")
    return inventory


def verify_unsigned(directory: Path, inventory: dict) -> None:
    """The directory holds exactly the 38 inventoried unsigned files with their sizes and digests."""
    expected = expected_files(inventory)
    require(directory.is_dir() and not directory.is_symlink() and listing(directory, "unsigned-set") == set(expected),
            "unsigned-set")
    content = {}
    for name, (size, digest) in expected.items():
        data = read_regular(directory / name, "payload-mismatch")
        require(len(data) == size and sha256(data) == digest, "payload-mismatch")
        content[name] = data
    for path in PAYLOAD_PATHS:
        for algorithm in HASHES:
            require(content[f"central/{path}.{algorithm}"]
                    == hashlib.new(algorithm, content["central/" + path]).hexdigest().encode("ascii"),
                    "payload-mismatch")
    require(content["github/" + GITHUB_NAMES[1]]
            == sha256(content["github/" + CLI_JAR]).encode("ascii") + b"  " + CLI_JAR.encode("ascii") + b"\n",
            "payload-mismatch")


def same_tooling(inventory: dict) -> None:
    """Later steps run the same owner, pins and validator bytes as the build that wrote the inventory."""
    require(inventory["tooling"]["files"] == tooling_digests(), "tooling-mismatch")


def load_unsigned(directory: Path, inventory_file: Path, digest: str) -> tuple[dict, bytes]:
    data = read_regular(inventory_file, "inventory-digest", 1024 * 1024)
    inventory = parse_unsigned(data, digest)
    same_tooling(inventory)
    verify_unsigned(directory, inventory)
    return inventory, data


def records(root: Path, names: tuple, key: str, prefix: str = "") -> list[dict]:
    rows = []
    for name in names:
        data = read_regular(root / name, "payload-mismatch")
        require(bool(data), "payload-mismatch")
        rows.append({key: prefix + name if prefix else name, "size": len(data), "sha256": sha256(data)})
    return rows


def unsigned_inventory(layout: Path, github: Path, source: dict, tooling: dict, tools: dict) -> dict:
    payloads = []
    for row, record in zip(payload_rows(), records(layout, PAYLOAD_PATHS, "path")):
        payloads.append(dict(row, size=record["size"], sha256=record["sha256"]))
    return {"schema": UNSIGNED_SCHEMA, "version": VERSION, "source": source, "tooling": tooling, "tools": tools,
            "central": {"payloads": payloads, "checksums": records(layout, CHECKSUM_PATHS, "path")},
            "github": records(github, GITHUB_NAMES, "name")}


def compare_builds(work: Path, first: tuple[Path, Path], second: tuple[Path, Path]) -> None:
    """Both product sets hold exactly the 36 Central and 2 GitHub unsigned files, byte for byte equal."""
    names = set(PAYLOAD_PATHS + CHECKSUM_PATHS)
    for layout, github in (first, second):
        require(listing(layout, "builds-differ") == names and listing(github, "builds-differ") == set(GITHUB_NAMES),
                "builds-differ")
    for root_one, root_two, group in ((first[0], second[0], sorted(names)), (first[1], second[1], GITHUB_NAMES)):
        for name in group:
            require(read_regular(root_one / name, "builds-differ") == read_regular(root_two / name, "builds-differ"),
                    "builds-differ")
    run_validator(work, "builds-differ", "compare", str(first[0]), str(first[1]), str(second[0]), str(second[1]))


def copy_exact(source: Path, target: Path, category: str) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    data = read_regular(source, category)
    descriptor = os.open(target, os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW, 0o644)
    with os.fdopen(descriptor, "wb") as handle:
        handle.write(data)
    require(read_regular(target, category) == data, category)


def new_directory(path: Path, reuse: str) -> Path:
    require(path.is_absolute(), "preconditions")
    require(not path.exists() and not path.is_symlink(), reuse)
    require(path.parent.is_dir() and path.parent.resolve(strict=True) == path.parent, "preconditions")
    path.mkdir(mode=0o700)
    return path


def outside_attempt(*paths: Path) -> None:
    """Signing and sealing refuse operands inside a build attempt directory (D024: no key in a build workspace).
    Only the operands are checked; keeping the key's environment apart from any build is the custodian's part."""
    for path in paths:
        resolved = path.resolve()
        for directory in (resolved, *resolved.parents):
            require(not ((directory / "build-a").exists() and (directory / "closure").exists()), "build-workspace")


def changed_copy_control(emit, name: str, unsigned: Path, inventory: dict, copy: Path) -> None:
    """A copy of the unsigned set passes the unsigned check; with one payload byte changed it is refused."""
    for entry in expected_files(inventory):
        copy_exact(unsigned / entry, copy / entry, "control-setup")
    verify_unsigned(copy, inventory)
    victim = copy / "central" / PAYLOAD_PATHS[2]
    data = bytearray(read_regular(victim, "control-setup"))
    data[len(data) // 2] ^= 0x01
    victim.write_bytes(bytes(data))
    expect_red(emit, name, "unsigned-check", "payload-mismatch", lambda: verify_unsigned(copy, inventory))


def expect_red(emit, name: str, owner: str, category: str, action, check=None) -> None:
    """Pass only if the intended owner refuses with the intended category and the discriminator holds."""
    try:
        action()
        ok = False
    except Fail as failure:
        ok = failure.category == category and (check is None or bool(check()))
    emit(f"control {name} {'expected-red' if ok else 'WRONG'} owner={owner} category={category}")
    require(ok, "control-" + name.split("-", 1)[0])


# ----------------------------------------------------------------------------- build step


class Build:
    """One candidate-build run: every result derives from one new attempt directory."""

    def __init__(self, tooling_commit: str, clone: Path, commit: str, tree: str, files: int, attempt: Path, emit):
        self.tooling_commit, self.clone, self.commit, self.tree, self.files = tooling_commit, clone, commit, tree, files
        self.work, self.emit = attempt, emit
        self.step = "start"
        self.pins = load_pins()
        self.manifest = P.load_manifest()
        self.closure = {"closure": {"main": self.pins["closure"]["main"]}}
        self.remote = self.pins["source"]["remote"]
        self.builds: dict[str, Path] = {}

    # -- inputs

    def tooling(self) -> None:
        work = self.work
        require(text(git(work, REPOSITORY, "rev-parse", "--verify", "HEAD^{commit}", category="tooling-commit"))
                == self.tooling_commit, "tooling-commit")
        config = git_config(work, REPOSITORY, "tooling-remote")
        require(config.get("remote.origin.url") == [self.pins["tooling"]["remote"]], "tooling-remote")
        require(not any(key.startswith(("credential", "http.", "url.")) or "extraheader" in key for key in config),
                "tooling-credentials")
        for name in TOOLING_FILES:
            recorded = text(git(work, REPOSITORY, "rev-parse", "--verify", f"{self.tooling_commit}:{name}",
                                category="tooling-changed"))
            require(blob_id(read_regular(REPOSITORY / name, "tooling-changed")) == recorded, "tooling-changed")
        require(git(work, REPOSITORY, "status", "--porcelain=v1", "--untracked-files=all",
                    category="tooling-dirty") == b"", "tooling-dirty")

    def source(self) -> None:
        verify_source(self.work, self.clone, self.commit, self.tree, self.files, self.remote, self.tooling_commit)

    def export(self, destination: Path) -> None:
        export(self.work, self.clone, self.commit, self.tree, destination)

    def isolation(self) -> list[str]:
        names = P.distro_isolation(self.work / "source", self.work)
        home = Path.home().resolve()
        for path in (REPOSITORY, self.clone, self.work):
            require(not path.is_relative_to(home), "distro-credentials-and-clones")
        return names

    def authenticate(self) -> None:
        manifest, files, work = self.manifest, self.files_downloaded, self.work
        P.authenticate_temurin(manifest["temurin"], files, work)
        P.authenticate_maven(manifest["maven"], manifest["wrapper"], files, work)
        P.authenticate_wrapper(manifest["maven"], manifest["wrapper"], files, work / "source", work)

    def acquire(self) -> None:
        self.files_downloaded = P.acquire(self.manifest, self.work)
        try:
            central = socket.getaddrinfo("repo.maven.apache.org", 443, socket.AF_INET)
        except OSError:
            raise Fail("acquisition") from None
        self.addresses = {"central": sorted({entry[4][0] for entry in central})}

    # -- builds

    def cold_build(self) -> None:
        """One networked strict-checksum build populates the closure; its products are never used."""
        work = self.work
        src, main, muh, home = work / "cold-src", work / "cold-main", work / "cold-muh", work / "cold-home"
        self.export(src)
        for directory in (main, muh, home):
            directory.mkdir(mode=0o700)
        env = dict(P.SANDBOX_ENV, MAVEN_ARGS="--strict-checksums")
        mounts = [("ro", self.jdk, "/fg/jdk"), ("rw", src, "/fg/src"), ("rw", main, "/fg/main"),
                  ("rw", muh, "/fg/muh"), ("rw", home, "/fg/home")]
        code = P.sandbox(work, mounts, ["./mvnw", "-B", "-ntp", "--strict-checksums", "-Dmaven.repo.local=/fg/main",
                                        *CANDIDATE_ARGUMENTS, "clean", "package"],
                         network=True, env=env, log=work / "logs" / "cold-build.log")
        require(code == 0, "cold-build")
        require(not any(home.iterdir()), "cold-build-home")
        P.maven_runtime_identity(self.files_downloaded, self.manifest["maven"], muh)
        self.cold_main, self.muh = main, muh

    def compare_closure(self) -> None:
        pins = {entry[0]: (entry[1], entry[2]) for entry in self.pins["closure"]["main"]}
        require(P.classify(self.cold_main, None) == pins, "closure-mismatch")
        P.materialize_closure(self.closure, "main", self.cold_main, self.work / "closure" / "main")

    def offline_build(self, root: Path, *, network: bool = False, omit: str | None = None) -> tuple[int, dict]:
        """A fresh export and repository; isolation probed by effect; then the real offline candidate build."""
        root.mkdir(mode=0o700)
        src, repository, home, unused, probe = (root / "src", root / "repository", root / "home", root / "inv",
                                                root / "probe.py")
        self.export(src)
        for directory in (home, unused):
            directory.mkdir(mode=0o700)
        P.materialize_closure(self.closure, "main", self.work / "closure" / "main", repository, omit=omit)
        probe.write_text(P.PROBE, encoding="ascii")
        env = dict(P.SANDBOX_ENV, MAVEN_ARGS="--offline")
        maven = ["-B", "-ntp", "-o", "-Dmaven.repo.local=/fg/main", *CANDIDATE_ARGUMENTS, "clean", "package"]
        # /fg/inv is the #339 probe's fixed Invoker mount; this build stops at `package` and gets it empty.
        mounts = [("ro", self.jdk, "/fg/jdk"), ("ro", self.muh, "/fg/muh"), ("rw", repository, "/fg/main"),
                  ("ro", unused, "/fg/inv"), ("rw", home, "/fg/home"), ("rw", src, "/fg/src"),
                  ("ro", probe, "/fg/probe.py")]
        etc = ["group", "passwd"] + (["ld.so.cache"] if Path("/etc/ld.so.cache").exists() else [])
        allowed = ["/", "/tmp", "/etc/passwd", "/etc/group", "/etc/ld.so.cache", "/proc", "/dev", "/usr/bin",
                   "/usr/lib/x86_64-linux-gnu", "/usr/lib64", "/usr/lib/locale", sysconfig.get_paths()["stdlib"]]
        allowed += [target for _, _, target in mounts]
        spec = {"central": self.addresses["central"], "outside": self.addresses["outside"], "env": env, "etc": etc,
                "mounts": allowed, "maven": maven}
        code = P.sandbox(self.work, mounts, ["/usr/bin/python3", "-I", "-S", "/fg/probe.py",
                                             json.dumps(spec, sort_keys=True)],
                         network=network, env=env, log=root / "build.log")
        with (root / "build.log").open("rb") as handle:  # the probe result is the first line, before Maven starts
            first = handle.readline().decode("ascii", errors="replace")
        marker = "fixtureguard-isolation "
        try:
            isolation = json.loads(first[len(marker):]) if first.startswith(marker) else {}
        except ValueError:
            isolation = {}
        return code, isolation if isinstance(isolation, dict) else {}

    def accept_build(self, root: Path, code: int, isolation: dict) -> None:
        require(len(isolation) == 7 and all(value is True for value in isolation.values()), "isolation-sandbox")
        log = read_regular(root / "build.log", "offline-build").lower()
        require(code == 0 and b"build success" in log, "offline-build")
        require(b"central-publishing-maven-plugin" not in log and b"org.sonatype.central" not in log,
                "offline-build")
        require(not any((root / "home").iterdir()) and not any((root / "inv").iterdir()), "offline-build")
        require(disk_tree_id(root / "src", TARGETS) == self.tree, "source-changed")

    def validate(self, root: Path) -> None:
        """Validate one product set, write its checksum files and run its CLI with the authenticated JDK."""
        layout, github = root / "layout", root / "github"
        layout.mkdir(mode=0o700)
        github.mkdir(mode=0o700)
        run_validator(self.work, "artifact-validation", "prepare", str(root / "src"), str(root / "src"),
                      str(root / "repository" / DEPENDENCY_JAR), str(layout), str(github))
        require(listing(layout, "artifact-validation") == set(PAYLOAD_PATHS + CHECKSUM_PATHS)
                and listing(github, "artifact-validation") == set(GITHUB_NAMES), "artifact-validation")
        log = root / "version.log"
        code = P.sandbox(self.work, [("ro", self.jdk, "/fg/jdk"), ("ro", github, "/fg/src")],
                         ["/fg/jdk/bin/java", "-jar", "/fg/src/" + CLI_JAR, "version"], network=False,
                         env=dict(P.SANDBOX_ENV), log=log)
        require(code == 0 and read_regular(log, "artifact-version") == VERSION_LINE, "artifact-version")

    # -- controls

    def controls(self) -> int:
        root = self.work / "controls"
        root.mkdir(mode=0o700)
        count = self.source_controls(root) + self.comparison_control(root) + self.sandbox_controls(root)
        expect_red(self.emit, "K11-attempt-directory-reuse", "preconditions", "attempt-reuse",
                   lambda: new_directory(self.work, "attempt-reuse"))
        return count + 1

    def source_controls(self, root: Path) -> int:
        work, emit = self.work, self.emit

        def clone(name: str) -> Path:
            """A fresh local copy of the verified public clone that passes before it is changed."""
            path = root / name
            git(work, root, "clone", "--quiet", "--no-hardlinks", os.fspath(self.clone), os.fspath(path),
                category="control-setup")
            git(work, path, "config", "remote.origin.url", self.remote, category="control-setup")
            verify_source(work, path, self.commit, self.tree, self.files, self.remote, self.tooling_commit)
            return path

        def source(path: Path, commit: str | None = None, tree: str | None = None) -> None:
            verify_source(work, path, commit or self.commit, tree or self.tree, self.files, self.remote,
                          self.tooling_commit)

        expect_red(emit, "K1-development-clone-as-source", "source", "source-private-history",
                   lambda: source(REPOSITORY))
        subject = clone("K2-wrong-remote")
        git(work, subject, "config", "remote.origin.url", self.pins["tooling"]["remote"], category="control-setup")
        expect_red(emit, "K2-wrong-remote", "source", "source-remote", lambda: source(subject))
        for name, ref in (("K3-extra-ref", "refs/heads/extra"), ("K4-hidden-ref", "refs/hidden/control")):
            subject = clone(name)
            git(work, subject, "update-ref", ref, self.commit, category="control-setup")
            expect_red(emit, name, "source", "source-refs", lambda subject=subject: source(subject))
        subject = clone("K5-different-commit-equal-tree")
        other = text(git(work, subject, "commit-tree", self.tree, "-m", "control", category="control-setup"))
        require(HEX40.fullmatch(other) is not None and other != self.commit
                and text(git(work, subject, "rev-parse", other + "^{tree}")) == self.tree, "control-setup")
        git(work, subject, "update-ref", "refs/heads/main", other, category="control-setup")
        expect_red(emit, "K5-different-commit-equal-tree", "source", "source-commit", lambda: source(subject))
        wrong = self.tree[:-1] + ("0" if self.tree[-1] != "0" else "1")
        expect_red(emit, "K6-tree-mismatch", "source", "source-tree", lambda: source(self.clone, tree=wrong))

        changed = root / "K7-changed-export"
        self.export(changed)
        victim = changed / "pom.xml"
        victim.write_bytes(victim.read_bytes() + b"\n")
        expect_red(emit, "K7-changed-export", "export", "source-tree",
                   lambda: require(disk_tree_id(changed) == self.tree, "source-tree"))
        return 7

    def comparison_control(self, root: Path) -> int:
        """K8: a copy of build a with one byte changed is refused by the comparison that accepted a against b."""
        work, emit = self.work, self.emit
        first = (self.builds["a"] / "layout", self.builds["a"] / "github")
        copy = root / "K8-differing-builds"
        shutil.copytree(first[0], copy / "layout")
        shutil.copytree(first[1], copy / "github")
        victim = copy / "layout" / PAYLOAD_PATHS[2]
        data = bytearray(victim.read_bytes())
        data[len(data) // 2] ^= 0x01
        victim.write_bytes(bytes(data))
        expect_red(emit, "K8-differing-builds", "comparison", "builds-differ",
                   lambda: compare_builds(work, first, (copy / "layout", copy / "github")))
        return 1

    def sandbox_controls(self, root: Path) -> int:
        emit, state = self.emit, {}

        # K9: an offline build that needs one artifact from the network fails under verified isolation.

        def needs_network() -> None:
            state["root"] = root / "K9-offline-build-needs-network"
            state["code"], state["isolation"] = self.offline_build(state["root"], omit=CONTROL_ARTIFACT)
            self.accept_build(state["root"], state["code"], state["isolation"])

        def resolver_named() -> bool:
            log = (state["root"] / "build.log").read_text(encoding="utf-8", errors="replace")
            return (state["code"] not in (0, P.PROBE_EXIT) and len(state["isolation"]) == 7
                    and all(value is True for value in state["isolation"].values())
                    and any(line.startswith("[ERROR]") and "maven-source-plugin" in line for line in log.splitlines()))

        expect_red(emit, "K9-offline-build-needs-network", "offline-build", "offline-build", needs_network,
                   resolver_named)

        # K10: a sandbox that can reach the network is refused by the probe before Maven starts.
        def network_visible() -> None:
            state["root"] = root / "K10-network-visible-to-sandbox"
            state["code"], state["isolation"] = self.offline_build(state["root"], network=True)
            self.accept_build(state["root"], state["code"], state["isolation"])

        expect_red(emit, "K10-network-visible-to-sandbox", "isolation", "isolation-sandbox", network_visible,
                   lambda: state["code"] == P.PROBE_EXIT and state["isolation"].get("network") is False
                   and not (state["root"] / "src" / "target").exists())
        return 2

    # -- flow

    def run(self) -> None:
        emit, work = self.emit, self.work

        def step(name: str) -> None:
            self.step = name

        step("tooling")
        self.tooling()
        digests = tooling_digests()
        validator = sha256(validator_source())
        emit(f"step tooling pass commit={self.tooling_commit} owner-sha256={digests[TOOLING_FILES[0]]} "
             f"pins-sha256={digests[TOOLING_FILES[1]]} validator-sha256={validator}")

        step("source")
        self.source()
        self.export(work / "source")
        emit(f"step source pass commit={self.commit} tree={self.tree} files={self.files}")

        step("isolation")
        self.isolation()
        emit("step isolation pass phase=start")

        step("acquisition")
        (work / "logs").mkdir()
        self.acquire()
        emit("step acquisition pass")

        step("authentication")
        self.authenticate()
        self.jdk = P.extract_temurin(self.manifest["temurin"], self.files_downloaded["temurin-archive"], work)
        jdk_digest = P.tree_digest(self.jdk)
        downloads = {name: P.sha256_file(path) for name, path in self.files_downloaded.items()}
        emit(f"step authentication pass temurin-sha256={self.manifest['temurin']['sha256']} "
             f"maven-sha256={self.manifest['maven']['sha256']} wrapper-sha256={self.manifest['wrapper']['sha256']}")

        step("cold-build")
        self.cold_build()
        muh_digest = P.tree_digest(self.muh)
        emit("step cold-build pass")

        step("closure-comparison")
        self.compare_closure()
        closure_digest = sha256(json.dumps(self.pins["closure"], sort_keys=True).encode())
        emit(f"step closure-comparison pass files={len(self.pins['closure']['main'])} "
             f"closure-sha256={closure_digest}")

        step("isolation")
        for name in self.isolation():
            emit(f"isolation distro-{name} pass")
        self.addresses["outside"] = P.outside_addresses(work)

        for label in "ab":
            step(f"build-{label}")
            root = work / f"build-{label}"
            code, isolation = self.offline_build(root)
            for name in sorted(isolation):
                emit(f"isolation build-{label} sandbox-{name} {'pass' if isolation[name] is True else 'FAIL'}")
            self.accept_build(root, code, isolation)
            self.builds[label] = root
            emit(f"step build-{label} pass")
        for label in "ab":
            step(f"validation-{label}")
            self.validate(self.builds[label])
            emit(f"step validation-{label} pass")

        step("comparison")
        sets = [(self.builds[label] / "layout", self.builds[label] / "github") for label in "ab"]
        compare_builds(work, sets[0], sets[1])
        emit(f"step comparison pass central={len(PAYLOAD_PATHS) + len(CHECKSUM_PATHS)} github={len(GITHUB_NAMES)}")

        step("controls")
        emit(f"step controls pass count={self.controls()}")

        step("reverification")
        require(all(P.sha256_file(path) == downloads[name] for name, path in self.files_downloaded.items()),
                "reverify-downloads")
        self.authenticate()
        require(P.tree_digest(self.jdk) == jdk_digest, "reverify-jdk")
        require(P.tree_digest(self.muh) == muh_digest, "reverify-maven-runtime")
        P.maven_runtime_identity(self.files_downloaded, self.manifest["maven"], self.muh)
        P.verify_closure_copy(self.closure, "main", work / "closure" / "main")
        require(disk_tree_id(work / "source") == self.tree, "reverify-source")
        for label in "ab":
            require(disk_tree_id(self.builds[label] / "src", TARGETS) == self.tree, "reverify-source")
        self.source()
        self.tooling()
        require(load_pins() == self.pins and P.load_manifest() == self.manifest and tooling_digests() == digests
                and sha256(validator_source()) == validator, "reverify-tooling")
        self.isolation()
        compare_builds(work, sets[0], sets[1])
        emit("step reverification pass")

        step("inventory")
        manifest = self.manifest
        inventory = unsigned_inventory(
            sets[0][0], sets[0][1],
            {"repository": self.remote, "commit": self.commit, "tree": self.tree, "files": self.files},
            {"repository": self.pins["tooling"]["remote"], "commit": self.tooling_commit, "files": digests,
             "validator_sha256": validator},
            {"temurin": {"release": manifest["temurin"]["release"], "sha256": manifest["temurin"]["sha256"]},
             "maven": {"version": manifest["maven"]["version"], "sha256": manifest["maven"]["sha256"]},
             "maven_wrapper": {"version": manifest["wrapper"]["version"], "sha256": manifest["wrapper"]["sha256"]},
             "closure": {"files": len(self.pins["closure"]["main"]), "sha256": closure_digest}})
        unsigned = work / "unsigned"
        for name in expected_files(inventory):
            kind, _, relative = name.partition("/")
            copy_exact((sets[0][0] if kind == "central" else sets[0][1]) / relative, unsigned / name,
                       "payload-mismatch")
        data = canonical(inventory)
        verify_unsigned(unsigned, parse_unsigned(data, sha256(data)))
        for layout, github in sets:  # the kept set equals both builds
            compare_builds(work, (unsigned / "central", unsigned / "github"), (layout, github))
        # K12: the check that `check` and `sign` apply before signing refuses a changed payload.
        changed_copy_control(emit, "K12-payload-changed-before-signing", unsigned, inventory,
                             work / "controls" / "K12-payload-changed-before-signing")
        descriptor = os.open(work / "unsigned-inventory.json", os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW,
                             0o644)
        with os.fdopen(descriptor, "wb") as handle:
            handle.write(data)
        emit(f"step inventory pass unsigned-inventory-sha256={sha256(data)}")


def build_preconditions(argv: list[str]) -> tuple:
    tooling_commit, clone, commit, tree, files, attempt = (argv[0], Path(argv[1]), argv[2], argv[3], argv[4],
                                                           Path(argv[5]))
    require(all(HEX40.fullmatch(value) is not None for value in (tooling_commit, commit, tree))
            and re.fullmatch(r"[1-9][0-9]{0,5}", files) is not None, "preconditions")
    for tool in ("bwrap", "curl", "git", "gpg", "tar", "unzip", "python3"):
        require(shutil.which(tool, path="/usr/bin") is not None, "preconditions")
    require(clone.is_absolute() and clone.is_dir() and clone.resolve(strict=True) == clone, "preconditions")
    # Every host path the sandboxes bind lies under /usr or /etc; neither clone may be in them.
    for path in (REPOSITORY, clone):
        require(not any(path.is_relative_to(system) for system in (Path("/usr"), Path("/etc"))), "preconditions")
    require(not clone.is_relative_to(REPOSITORY) and not REPOSITORY.is_relative_to(clone), "preconditions")
    require(attempt.is_absolute() and not any(
        attempt.is_relative_to(path) or path.is_relative_to(attempt) for path in (REPOSITORY, clone)),
        "preconditions")
    return tooling_commit, clone, commit, tree, int(files), new_directory(attempt, "attempt-reuse")


def step_build(argv: list[str], emit, state: dict) -> None:
    operands = build_preconditions(argv)
    state["work"] = operands[-1]
    build = Build(*operands, emit)
    state["owner"] = build
    build.run()


# ----------------------------------------------------------------------------- check, sign, seal


def step_check(argv: list[str], emit, state: dict) -> None:
    require(HEX64.fullmatch(argv[2]) is not None, "preconditions")
    inventory, _ = load_unsigned(Path(argv[0]), Path(argv[1]), argv[2])
    emit(f"step check pass unsigned-inventory-sha256={argv[2]} files={len(expected_files(inventory))}")


def signature_status(base: list[str], environment: dict | None, signature: Path, payload: Path,
                     fingerprint: str) -> None:
    """One good signature over the payload, made by the primary key with that full fingerprint."""
    data = read_regular(signature, "signature-form", 64 * 1024)
    require(SIGNATURE_FORM.fullmatch(data) is not None, "signature-form")
    result = P.run(base + ["--batch", "--no-tty", "--status-fd", "1", "--verify", str(signature), str(payload)],
                   "signature-invalid", env=environment)
    status = [line.split()[1:] for line in result.stdout.decode("utf-8", "replace").splitlines()
              if line.startswith("[GNUPG:] ")]
    names = [fields[0] for fields in status if fields]
    valid = [fields[1:] for fields in status if fields and fields[0] == "VALIDSIG"]
    require(result.returncode == 0 and not BAD_SIGNATURE_STATUS.intersection(names)
            and names.count("GOODSIG") == 1 and len(valid) == 1 and len(valid[0]) == 10, "signature-invalid")
    require(valid[0][9].upper() == fingerprint, "signature-fingerprint")
    require(valid[0][0].upper() == fingerprint, "signature-subkey")
    require(valid[0][7] == "10" and valid[0][8] == "00", "signature-form")  # SHA-512, binary document


def step_sign(argv: list[str], emit, state: dict) -> None:
    unsigned, inventory_file, digest, fingerprint, output = (Path(argv[0]), Path(argv[1]), argv[2], argv[3],
                                                             Path(argv[4]))
    require(HEX64.fullmatch(digest) is not None and FINGERPRINT.fullmatch(fingerprint) is not None,
            "preconditions")
    gpg = shutil.which("gpg")
    require(gpg is not None, "preconditions")
    outside_attempt(unsigned, inventory_file, output)
    inventory, _ = load_unsigned(unsigned, inventory_file, digest)
    expected = {row["path"]: row["sha256"] for row in inventory["central"]["payloads"]}
    require(not output.is_relative_to(unsigned.resolve()), "preconditions")
    new_directory(output, "output-reuse")
    emit(f"step payload-check pass unsigned-inventory-sha256={digest} payloads={len(expected)}")
    state["step"] = "signing"
    for path in PAYLOAD_PATHS:
        payload, signature = unsigned / "central" / path, output / (path + ".asc")
        require(sha256(read_regular(payload, "payload-mismatch")) == expected[path], "payload-mismatch")
        signature.parent.mkdir(parents=True, exist_ok=True)
        # The custodian's own gpg, environment, agent and passphrase prompt; this tool passes no key material.
        try:
            code = subprocess.run([gpg, "--local-user", fingerprint + "!", "--digest-algo", "SHA512",
                                   "--no-emit-version", "--no-comments", "--armor", "--detach-sign",
                                   "--output", str(signature), "--", str(payload)],
                                  timeout=ONE_HOUR).returncode
        except (OSError, subprocess.SubprocessError):
            raise Fail("signing") from None
        require(code == 0, "signing")
        signature_status([gpg], None, signature, payload, fingerprint)
        require(sha256(read_regular(payload, "payload-mismatch")) == expected[path], "payload-mismatch")
        emit(f"signature {path}.asc sha256={sha256(read_regular(signature, 'signature-form'))}")
    require(listing(output, "signing") == set(SIGNATURE_PATHS), "signing")
    verify_unsigned(unsigned, inventory)
    emit(f"step signing pass signatures={len(SIGNATURE_PATHS)} fingerprint={fingerprint}")


def fetch_key(host: str, fingerprint: str, destination: Path, work: Path) -> None:
    try:
        P.fetch(f"https://{host}/pks/lookup?op=get&options=mr&search=0x{fingerprint}", destination, work)
    except Fail:
        raise Fail("key-retrieval") from None


def step_seal(argv: list[str], emit, state: dict) -> None:
    unsigned, inventory_file, digest, signatures, fingerprint, keyserver, output = (
        Path(argv[0]), Path(argv[1]), argv[2], Path(argv[3]), argv[4], argv[5], Path(argv[6]))
    require(HEX64.fullmatch(digest) is not None and FINGERPRINT.fullmatch(fingerprint) is not None,
            "preconditions")
    require(all(shutil.which(tool, path="/usr/bin") is not None for tool in ("curl", "gpg")), "preconditions")
    pins = load_pins()
    require(keyserver in pins["keyservers"], "keyserver-unsupported")
    outside_attempt(unsigned, inventory_file, signatures, output)
    inventory, inventory_bytes = load_unsigned(unsigned, inventory_file, digest)
    require(signatures.is_dir() and not signatures.is_symlink()
            and listing(signatures, "signature-set") == set(SIGNATURE_PATHS), "signature-set")
    for path in (unsigned, signatures):
        require(not output.is_relative_to(path.resolve()), "preconditions")
    work = state["work"] = new_directory(output, "output-reuse")
    emit(f"step unsigned-check pass unsigned-inventory-sha256={digest}")

    state["step"] = "key-retrieval"
    keyfile = work / "signing-key.asc"
    fetch_key(keyserver, fingerprint, keyfile, work)
    retrieved = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())
    key = read_regular(keyfile, "key-retrieval", 4 * 1024 * 1024)
    require(PRIVATE_KEY_MARKER not in key, "key-identity")
    require(P.key_fingerprints(work, keyfile, "key-identity") == [fingerprint], "key-identity")
    shown = P.run(["gpg", "--batch", "--no-tty", "--no-autostart", "--with-colons", "--show-keys", str(keyfile)],
                  "key-identity", env=P.tool_env(work))
    primary = [line.split(":") for line in shown.stdout.decode("ascii", "replace").splitlines()
               if line.startswith("pub:")]
    require(shown.returncode == 0 and len(primary) == 1 and len(primary[0]) > 11 and "s" in primary[0][11],
            "key-identity")
    keyring = work / "keyring"
    keyring.mkdir(mode=0o700)
    base = ["gpg", "--no-autostart", "--homedir", str(keyring)]
    environment = P.tool_env(work)
    require(P.run(base + ["--batch", "--no-tty", "--import", str(keyfile)], "key-identity",
                  env=environment).returncode == 0, "key-identity")
    emit(f"step key-retrieval pass keyserver={keyserver} fingerprint={fingerprint} retrieved={retrieved} "
         f"key-sha256={sha256(key)}")

    state["step"] = "signature-verification"
    for path in PAYLOAD_PATHS:
        signature_status(base, environment, signatures / (path + ".asc"), unsigned / "central" / path, fingerprint)
    emit(f"step signature-verification pass signatures={len(SIGNATURE_PATHS)}")

    state["step"] = "controls"
    first = PAYLOAD_PATHS[0]
    changed = work / "control-changed-payload"
    changed.write_bytes(read_regular(unsigned / "central" / first, "payload-mismatch") + b"\n")
    expect_red(emit, "S1-changed-payload", "signature-verification", "signature-invalid",
               lambda: signature_status(base, environment, signatures / (first + ".asc"), changed, fingerprint))
    other = fingerprint[:-1] + ("0" if fingerprint[-1] != "0" else "1")
    expect_red(emit, "S2-wrong-fingerprint", "signature-verification", "signature-fingerprint",
               lambda: signature_status(base, environment, signatures / (first + ".asc"),
                                        unsigned / "central" / first, other))
    emit("step controls pass count=2")

    state["step"] = "assembly"
    layout, github, bundle = work / "central-layout", work / "github", work / "central" / BUNDLE_NAME
    for name in expected_files(inventory):
        kind, _, relative = name.partition("/")
        copy_exact(unsigned / name, (layout if kind == "central" else github) / relative, "payload-mismatch")
    for path in SIGNATURE_PATHS:
        copy_exact(signatures / path, layout / path, "signature-set")
    run_validator(work, "assembly", "finish", str(layout), str(github), str(bundle))
    run_validator(work, "assembly", "verify-archive", str(layout), str(bundle))
    verify_unsigned(unsigned, inventory)
    expected = expected_files(inventory)
    bundle_bytes = read_regular(bundle, "assembly")  # read once: the checked bytes are the inventoried bytes
    try:
        with zipfile.ZipFile(io.BytesIO(bundle_bytes)) as archive:
            names = archive.namelist()
            content = {name: archive.read(name) for name in names}
    except (OSError, zipfile.BadZipFile):
        raise Fail("assembly") from None
    require(names == sorted(PAYLOAD_PATHS + CHECKSUM_PATHS + SIGNATURE_PATHS) and len(names) == 45, "assembly")
    signature_rows = []
    for name in names:
        if name in SIGNATURE_PATHS:
            data = read_regular(signatures / name, "signature-set", 64 * 1024)
            require(content[name] == data, "assembly")
            signature_rows.append({"path": name, "size": len(data), "sha256": sha256(data)})
        else:
            require((len(content[name]), sha256(content[name])) == expected["central/" + name], "assembly")
    for name in GITHUB_NAMES:
        data = read_regular(github / name, "assembly")
        require((len(data), sha256(data)) == expected["github/" + name], "assembly")
    for path in PAYLOAD_PATHS:  # the sealed bytes still carry the verified signatures
        signature_status(base, environment, layout / (path + ".asc"), layout / path, fingerprint)
    require(read_regular(bundle, "assembly") == bundle_bytes, "assembly")
    frozen = {"schema": FROZEN_SCHEMA, "unsigned": inventory, "unsigned_inventory_sha256": sha256(inventory_bytes),
              "signatures": signature_rows,
              "bundle": {"name": BUNDLE_NAME, "files": len(names), "size": len(bundle_bytes),
                         "sha256": sha256(bundle_bytes)},
              "signing": {"fingerprint": fingerprint, "keyserver": keyserver}}
    data = canonical(frozen)
    descriptor = os.open(work / "frozen-inventory.json", os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW, 0o644)
    with os.fdopen(descriptor, "wb") as handle:
        handle.write(data)
    emit(f"step assembly pass central-files={len(names)} github-files={len(GITHUB_NAMES)} "
         f"bundle-sha256={sha256(bundle_bytes)}")
    emit(f"step inventory pass frozen-inventory-sha256={sha256(data)}")


# ----------------------------------------------------------------------------- main

STEPS = {"build": (step_build, 6), "check": (step_check, 3), "sign": (step_sign, 5), "seal": (step_seal, 7)}
USAGE = """usage: first-ga-candidate-freeze.py build <tooling-commit> <public-clone> <public-commit> <public-tree>
           <public-file-count> <new-attempt-directory>
       first-ga-candidate-freeze.py check <unsigned-directory> <unsigned-inventory> <unsigned-inventory-sha256>
       first-ga-candidate-freeze.py sign <unsigned-directory> <unsigned-inventory> <unsigned-inventory-sha256>
           <full-fingerprint> <new-signature-directory>
       first-ga-candidate-freeze.py seal <unsigned-directory> <unsigned-inventory> <unsigned-inventory-sha256>
           <signature-directory> <full-fingerprint> <keyserver> <new-output-directory>
"""


def main(argv: list[str]) -> int:
    if len(argv) < 2 or argv[1] not in STEPS or len(argv) != STEPS[argv[1]][1] + 2:
        sys.stderr.write(USAGE)
        return 2
    for number in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(number, interrupt)
    name, lines, state = argv[1], [EVIDENCE_SCHEMA + " " + argv[1]], {"step": "preconditions"}

    def emit(line: str) -> None:
        lines.append(line)
        sys.stdout.write(line + "\n")
        sys.stdout.flush()

    def current() -> str:
        owner = state.get("owner")
        return owner.step if owner is not None else state["step"]

    sys.stdout.write(lines[0] + "\n")
    sys.stdout.flush()
    try:
        require(sys.version_info >= (3, 10) and sys.flags.isolated and sys.dont_write_bytecode, "preconditions")
        STEPS[name][0](argv[2:], emit, state)
        emit("result complete")
        code = 0
    except Fail as failure:
        emit(f"result failed step={current()} category={failure.category}")
        code = 1
    except (KeyboardInterrupt, Interrupted):
        emit(f"result failed step={current()} category=interrupted")
        code = 1
    except BaseException:  # never print input-bearing details
        emit(f"result failed step={current()} category=tool-error")
        code = 1
    try:
        work = state.get("work")
        if work is not None and work.is_dir():
            with (work / "evidence.txt").open("x", encoding="ascii") as handle:
                handle.write("\n".join(lines) + "\n")
    except Exception:  # stdout already holds the evidence
        code = 1
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv))

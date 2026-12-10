#!/usr/bin/env python3
"""D028 in-memory identity primitives over an explicitly approved Git snapshot.

These values supply the deterministic component of later acceptance work. The
provenance tuple is a construction value, not a newly selected wire grammar.
"""

import hashlib
import os
from pathlib import Path
import re
import subprocess
from typing import NamedTuple


MANIFEST = b"fixtureguard.release.export-manifest.v1\n"
TREE = b"fixtureguard.release.export-tree.v1\n"
PROVENANCE = "fixtureguard.release.provenance.v1"
ORIGIN = b"https://github.com/AlloysP/fixtureguard.git\n"
_CATEGORIES = frozenset(("invalid-manifest", "invalid-source", "manifest-mismatch",
                         "source-mismatch", "source-unavailable", "tool-failure"))


class ExportRejected(Exception):
    """A fixed structural category; input bytes never enter diagnostics."""


class ExportValue(NamedTuple):
    source_commit: str
    manifest: bytes
    files: tuple
    tree: bytes
    manifest_digest: str
    tree_digest: str


def _require(condition, category):
    if not condition:
        raise ExportRejected(category)


def _identity(value, length, category):
    _require(type(value) is str and
             re.fullmatch(r"[0-9a-f]{" + str(length) + r"}", value) is not None,
             category)


def parse_manifest(raw):
    """Validate exact canonical bytes, retaining path bytes without normalization."""
    _require(type(raw) is bytes and raw.startswith(MANIFEST) and raw.endswith(b"\n"),
             "invalid-manifest")
    entries = []
    names = set()
    previous = None
    for line in raw[len(MANIFEST):-1].split(b"\n") if raw != MANIFEST else ():
        match = re.fullmatch(rb"(100644|100755)\t([0-9a-f]+)", line)
        _require(match is not None and len(match[2]) % 2 == 0, "invalid-manifest")
        path = bytes.fromhex(match[2].decode("ascii"))
        valid_encoding = True
        try:
            path.decode("utf-8", "strict")
        except UnicodeError:
            valid_encoding = False
        _require(valid_encoding, "invalid-manifest")
        parts = path.split(b"/")
        _require(path and not path.startswith((b"/", b"\\"))
                 and not re.match(rb"[A-Za-z]:", path)
                 and not any(part in (b"", b".", b"..", b".git") for part in parts)
                 and not any(char in path for char in b"\0\\*?[]"), "invalid-manifest")
        _require(previous is None or previous < path, "invalid-manifest")
        _require(not any(b"/".join(parts[:i]) in names for i in range(1, len(parts))),
                 "invalid-manifest")
        entries.append((match[1].decode("ascii"), path))
        names.add(path)
        previous = path
    return tuple(entries)


def _git(repository, *arguments):
    environment = {key: value for key, value in os.environ.items()
                   if not key.startswith("GIT_")}
    environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                       GIT_NO_REPLACE_OBJECTS="1", GIT_NO_LAZY_FETCH="1",
                       GIT_TERMINAL_PROMPT="0", GIT_OPTIONAL_LOCKS="0", LC_ALL="C")
    try:
        result = subprocess.run(
            ["git", "--no-replace-objects", "-c", "core.fsmonitor=false",
             "-c", "core.fileMode=true",
             "-C", os.fspath(repository), *arguments], env=environment,
            stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL, timeout=30, check=False)
    except (OSError, ValueError, subprocess.SubprocessError):
        raise ExportRejected("source-unavailable") from None
    _require(result.returncode == 0, "source-unavailable")
    return result.stdout


def _source_state(repository, approved_commit):
    _require(_git(repository, "config", "--local", "--no-includes", "--get-all",
                  "remote.origin.url") == ORIGIN, "invalid-source")
    _require(_git(repository, "rev-parse", "--show-object-format") == b"sha1\n"
             and _git(repository, "rev-parse", "HEAD") == approved_commit.encode() + b"\n",
             "invalid-source")
    _require(_git(repository, "rev-parse", "--show-toplevel").rstrip(b"\n")
             == os.fsencode(repository.resolve()), "invalid-source")
    _require(not _git(repository, "status", "--porcelain=v1", "-z",
                      "--untracked-files=all", "--ignored=matching"), "invalid-source")
    _require(all(row.startswith(b"H ") for row in
                 _git(repository, "ls-files", "-v", "-z").split(b"\0")[:-1]),
             "invalid-source")
    _require(not _git(repository, "for-each-ref", "refs/replace"), "invalid-source")
    for name in ("info/grafts", "objects/info/alternates"):
        operand = _git(repository, "rev-parse", "--git-path", name).rstrip(b"\n")
        location = Path(os.fsdecode(operand))
        if not location.is_absolute():
            location = repository / location
        _require(not location.exists() and not location.is_symlink(), "invalid-source")
    raw = _git(repository, "cat-file", "commit", approved_commit)
    actual = hashlib.sha1(b"commit " + str(len(raw)).encode() + b"\0" + raw).hexdigest()
    _require(actual == approved_commit, "invalid-source")
    return raw


def _construct_export(repository, approved_commit, manifest, approved_manifest_digest):
    _identity(approved_commit, 40, "invalid-source")
    _identity(approved_manifest_digest, 64, "invalid-manifest")
    entries = parse_manifest(manifest)
    _require(hashlib.sha256(manifest).hexdigest() == approved_manifest_digest,
             "manifest-mismatch")
    _require(isinstance(repository, Path) and not repository.is_symlink(), "invalid-source")
    before = _source_state(repository, approved_commit)
    inventory = {}
    for row in _git(repository, "ls-tree", "-r", "-z", "--full-tree", approved_commit).split(b"\0")[:-1]:
        metadata, path = row.split(b"\t", 1)
        mode, kind, object_id = metadata.split(b" ")
        inventory[path] = (mode, kind, object_id)
    files = []
    lines = [TREE]
    for mode, path in entries:
        _require(path in inventory, "source-mismatch")
        source_mode, kind, object_id = inventory[path]
        _require(source_mode == mode.encode() and kind == b"blob", "source-mismatch")
        content = _git(repository, "cat-file", "blob", object_id.decode("ascii"))
        _require(hashlib.sha1(b"blob " + str(len(content)).encode() + b"\0" + content).hexdigest()
                 == object_id.decode("ascii"), "source-mismatch")
        files.append((mode, path, content))
        lines.append(mode.encode() + b"\t" + path.hex().encode() + b"\t"
                     + str(len(content)).encode() + b"\t"
                     + hashlib.sha256(content).hexdigest().encode() + b"\n")
    _require(_source_state(repository, approved_commit) == before, "invalid-source")
    tree = b"".join(lines)
    return ExportValue(approved_commit, manifest, tuple(files), tree,
                       approved_manifest_digest, hashlib.sha256(tree).hexdigest())


def construct_export(repository, approved_commit, manifest, approved_manifest_digest):
    """Return exact selected values; ordinary failures expose only fixed categories."""
    category = "tool-failure"
    try:
        return _construct_export(repository, approved_commit, manifest, approved_manifest_digest)
    except ExportRejected as error:
        if (len(error.args) == 1 and type(error.args[0]) is str
                and error.args[0] in _CATEGORIES):
            category = error.args[0]
    except OSError:
        category = "source-unavailable"
    except Exception:
        pass
    # Raise after leaving every handler so no input-bearing context is retained.
    raise ExportRejected(category)


def construct_provenance(source_commit, manifest_digest, exported_tree_digest, public_commit):
    """Construct only the closed private-side identity bindings selected by D028."""
    for value, length in ((source_commit, 40), (manifest_digest, 64),
                          (exported_tree_digest, 64), (public_commit, 40)):
        _identity(value, length, "invalid-provenance")
    return (PROVENANCE, source_commit, MANIFEST[:-1].decode("ascii"),
            manifest_digest, exported_tree_digest, public_commit)

#!/usr/bin/env python3
"""Independent read-only D028 component verification against approved operands.

This implementation walks raw authenticated Git trees rather than consuming the
exporter's source inventory, parser, identities, or construction helpers.
"""

import hashlib
import os
from pathlib import Path
import re
import subprocess


_FAILURES = frozenset(("invalid-manifest", "invalid-tree", "invalid-source",
                      "manifest-mismatch", "inventory-mismatch", "tree-mismatch",
                      "source-mismatch", "source-unavailable", "tool-failure"))


class VerificationRejected(Exception):
    """Only a fixed structural category can escape this verifier."""


def _check(condition, category):
    if not condition:
        raise VerificationRejected(category)


def _hex(value, width, category):
    _check(type(value) is str and len(value) == width
           and all(char in "0123456789abcdef" for char in value), category)


def _path(encoded, previous, seen, category):
    _check(encoded and len(encoded) % 2 == 0
           and all(char in b"0123456789abcdef" for char in encoded), category)
    value = bytes.fromhex(encoded.decode("ascii"))
    valid_encoding = True
    try:
        value.decode("utf-8", "strict")
    except UnicodeError:
        valid_encoding = False
    _check(valid_encoding, category)
    components = value.split(b"/")
    _check(value and value[:1] not in (b"/", b"\\")
           and not re.match(rb"[A-Za-z]:", value)
           and not set(value).intersection(b"\0\\*?[]")
           and all(component not in (b"", b".", b"..", b".git")
                   for component in components), category)
    _check(previous is None or value > previous, category)
    _check(all(b"/".join(components[:index]) not in seen
               for index in range(1, len(components))), category)
    return value


def _records(raw, identity, tree=False):
    category = "invalid-tree" if tree else "invalid-manifest"
    _check(type(raw) is bytes and raw.startswith(identity + b"\n")
           and raw[-1:] == b"\n", category)
    records = []
    previous = None
    seen = set()
    for line in raw.split(b"\n")[1:-1]:
        fields = line.split(b"\t")
        _check(len(fields) == (4 if tree else 2)
               and fields[0] in (b"100644", b"100755"), category)
        path = _path(fields[1], previous, seen, category)
        if tree:
            _check(re.fullmatch(rb"0|[1-9][0-9]*", fields[2]) is not None, category)
            _check(len(fields[3]) == 64
                   and all(char in b"0123456789abcdef" for char in fields[3]), category)
            records.append((fields[0].decode("ascii"), path,
                            fields[2], fields[3]))
        else:
            records.append((fields[0].decode("ascii"), path))
        previous = path
        seen.add(path)
    return tuple(records)


def _read(repository, *arguments):
    environment = dict(os.environ)
    for key in tuple(environment):
        if key.startswith("GIT_"):
            del environment[key]
    environment.update(GIT_NO_REPLACE_OBJECTS="1", GIT_CONFIG_NOSYSTEM="1",
                       GIT_CONFIG_GLOBAL=os.devnull, GIT_NO_LAZY_FETCH="1",
                       GIT_TERMINAL_PROMPT="0", GIT_OPTIONAL_LOCKS="0", LC_ALL="C")
    try:
        completed = subprocess.run(
            ["git", "--no-replace-objects", "-c", "core.fsmonitor=false",
             "-c", "core.fileMode=true",
             "-C", os.fspath(repository), *arguments], env=environment,
            stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL, check=False, timeout=30)
    except (OSError, ValueError, subprocess.SubprocessError):
        raise VerificationRejected("source-unavailable") from None
    _check(completed.returncode == 0, "source-unavailable")
    return completed.stdout


def _object(repository, kind, identity):
    content = _read(repository, "cat-file", kind, identity)
    prefix = kind.encode("ascii") + b" " + str(len(content)).encode("ascii") + b"\0"
    _check(hashlib.sha1(prefix + content).hexdigest() == identity, "invalid-source")
    return content


def _snapshot(repository, approved_commit):
    _check(isinstance(repository, Path) and not repository.is_symlink(), "invalid-source")
    _check(_read(repository, "rev-parse", "--show-object-format") == b"sha1\n",
           "invalid-source")
    _check(_read(repository, "rev-parse", "HEAD") == approved_commit.encode() + b"\n",
           "invalid-source")
    _check(_read(repository, "config", "--local", "--no-includes", "--get-all",
                 "remote.origin.url") == b"https://github.com/AlloysP/fixtureguard.git\n",
           "invalid-source")
    _check(_read(repository, "rev-parse", "--show-toplevel").rstrip(b"\n")
           == os.fsencode(repository.resolve()), "invalid-source")
    _check(_read(repository, "status", "--porcelain=v1", "-z", "--ignored=matching",
                 "--untracked-files=all") == b"", "invalid-source")
    _check(all(entry[:2] == b"H " for entry in
               _read(repository, "ls-files", "-v", "-z").split(b"\0")[:-1]),
           "invalid-source")
    _check(_read(repository, "for-each-ref", "refs/replace") == b"", "invalid-source")
    for hidden in ("info/grafts", "objects/info/alternates"):
        location = Path(os.fsdecode(_read(repository, "rev-parse", "--git-path", hidden).rstrip(b"\n")))
        if not location.is_absolute():
            location = repository / location
        _check(not location.exists() and not location.is_symlink(), "invalid-source")
    raw = _object(repository, "commit", approved_commit)
    first, separator, _ = raw.partition(b"\n")
    _check(separator and re.fullmatch(rb"tree [0-9a-f]{40}", first) is not None,
           "invalid-source")
    return first[5:].decode("ascii")


def _approved_file(repository, root_tree, path, required_mode):
    tree = root_tree
    parts = path.split(b"/")
    for index, part in enumerate(parts):
        content = _object(repository, "tree", tree)
        offset = 0
        found = None
        names = set()
        while offset < len(content):
            space = content.find(b" ", offset)
            end = content.find(b"\0", space + 1)
            _check(space > offset and end > space and end + 21 <= len(content), "invalid-source")
            mode, name = content[offset:space], content[space + 1:end]
            _check(name not in names, "invalid-source")
            names.add(name)
            object_id = content[end + 1:end + 21].hex()
            if name == part:
                found = (mode, object_id)
            offset = end + 21
        _check(found is not None, "source-mismatch")
        mode, object_id = found
        if index == len(parts) - 1:
            _check(mode == required_mode.encode("ascii"), "source-mismatch")
            return _object(repository, "blob", object_id)
        _check(mode == b"40000", "source-mismatch")
        tree = object_id
    raise VerificationRejected("source-mismatch")


def _verify_export(repository, approved_commit, approved_manifest, approved_manifest_digest,
                   *, source_commit, manifest, files, tree, manifest_digest, tree_digest):
    _hex(approved_commit, 40, "invalid-source")
    _hex(approved_manifest_digest, 64, "invalid-manifest")
    approved = _records(approved_manifest, b"fixtureguard.release.export-manifest.v1")
    _check(hashlib.sha256(approved_manifest).hexdigest() == approved_manifest_digest,
           "manifest-mismatch")
    root_tree = _snapshot(repository, approved_commit)
    _hex(source_commit, 40, "source-mismatch")
    _check(source_commit == approved_commit, "source-mismatch")
    _records(manifest, b"fixtureguard.release.export-manifest.v1")
    _hex(manifest_digest, 64, "manifest-mismatch")
    _check(manifest == approved_manifest and manifest_digest == approved_manifest_digest,
           "manifest-mismatch")
    actual_tree = _records(tree, b"fixtureguard.release.export-tree.v1", tree=True)
    _check(type(files) is tuple and len(files) == len(approved)
           and all(type(file) is tuple and len(file) == 3
                   and type(file[0]) is str and type(file[1]) is bytes
                   and type(file[2]) is bytes for file in files), "inventory-mismatch")
    _check(tuple((file[0], file[1]) for file in files) == approved, "inventory-mismatch")
    _check(tuple((row[0], row[1]) for row in actual_tree) == approved, "tree-mismatch")
    independently_built = [b"fixtureguard.release.export-tree.v1\n"]
    for (mode, path, content), row in zip(files, actual_tree):
        _check(row[2] == str(len(content)).encode("ascii")
               and row[3] == hashlib.sha256(content).hexdigest().encode("ascii"), "tree-mismatch")
        _check(content == _approved_file(repository, root_tree, path, mode), "source-mismatch")
        independently_built.append(b"\t".join((mode.encode("ascii"), path.hex().encode("ascii"),
                                             str(len(content)).encode("ascii"),
                                             hashlib.sha256(content).hexdigest().encode("ascii"))) + b"\n")
    _hex(tree_digest, 64, "tree-mismatch")
    _check(tree == b"".join(independently_built)
           and hashlib.sha256(tree).hexdigest() == tree_digest, "tree-mismatch")
    _check(_snapshot(repository, approved_commit) == root_tree, "invalid-source")


def verify_export(repository, approved_commit, approved_manifest, approved_manifest_digest,
                  *, source_commit, manifest, files, tree, manifest_digest, tree_digest):
    """Verify this slice only, without exposing source-bearing ordinary failures."""
    failure = "tool-failure"
    try:
        return _verify_export(repository, approved_commit, approved_manifest, approved_manifest_digest,
                              source_commit=source_commit, manifest=manifest, files=files, tree=tree,
                              manifest_digest=manifest_digest, tree_digest=tree_digest)
    except VerificationRejected as error:
        if (len(error.args) == 1 and type(error.args[0]) is str
                and error.args[0] in _FAILURES):
            failure = error.args[0]
    except OSError:
        failure = "source-unavailable"
    except Exception:
        pass
    raise VerificationRejected(failure)


def verify_provenance(record, source_commit, manifest_digest, exported_tree_digest, public_commit):
    """Check only the six closed construction fields against independent operands."""
    for value, width in ((source_commit, 40), (manifest_digest, 64),
                         (exported_tree_digest, 64), (public_commit, 40)):
        _hex(value, width, "invalid-provenance")
    _check(type(record) is tuple and len(record) == 6
           and all(type(value) is str for value in record), "invalid-provenance")
    expected = ("fixtureguard.release.provenance.v1", source_commit,
                "fixtureguard.release.export-manifest.v1", manifest_digest,
                exported_tree_digest, public_commit)
    _check(record == expected, "provenance-mismatch")

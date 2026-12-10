#!/usr/bin/env bash
set -euo pipefail
script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
python3 - "$script_dir" <<'PY'
"""The sole qualification-ledger producer for the bounded D028 component."""
import ast
import hashlib
import importlib.util
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from unittest import mock

sys.dont_write_bytecode = True
SCRIPTS = Path(sys.argv[1])
LEDGER_IDENTITY = "fixtureguard.release-source.tests.v1"
CASES = (
    ("positive", "canonical-manifest"),
    ("positive", "exact-source-bytes-and-modes"),
    ("positive", "canonical-tree"),
    ("positive", "deterministic-repeat"),
    ("positive", "independent-source-verification"),
    ("positive", "closed-provenance"),
    ("positive", "empty-identity-component"),
    ("positive", "lexical-path-identity"),
    ("positive", "verifier-read-only"),
    ("expected-red", "manifest-framing"),
    ("expected-red", "manifest-records"),
    ("expected-red", "manifest-order-and-duplicates"),
    ("expected-red", "manifest-path-encoding"),
    ("expected-red", "manifest-unsafe-paths"),
    ("expected-red", "manifest-prefix-collisions"),
    ("expected-red", "manifest-approval-mismatch"),
    ("expected-red", "source-identity-and-origin"),
    ("expected-red", "source-unavailable-observations"),
    ("expected-red", "source-workspace-and-index"),
    ("expected-red", "source-replacement-and-hidden-state"),
    ("expected-red", "source-missing-entry"),
    ("expected-red", "source-nonregular-entry"),
    ("expected-red", "source-mode"),
    ("expected-red", "source-observable-mutation"),
    ("expected-red", "candidate-source-identity"),
    ("expected-red", "candidate-source-identity-preflight"),
    ("expected-red", "candidate-manifest-identity-preflight"),
    ("expected-red", "candidate-substituted-manifest"),
    ("expected-red", "candidate-file-inventory"),
    ("expected-red", "candidate-file-mode"),
    ("expected-red", "candidate-self-consistent-wrong-bytes"),
    ("expected-red", "candidate-tree-framing"),
    ("expected-red", "candidate-tree-order-and-duplicates"),
    ("expected-red", "candidate-tree-records"),
    ("expected-red", "candidate-tree-length"),
    ("expected-red", "candidate-tree-file-digest"),
    ("expected-red", "candidate-tree-identity"),
    ("expected-red", "provenance-record-shape"),
    ("expected-red", "provenance-field-grammar"),
    ("expected-red", "provenance-source-binding"),
    ("expected-red", "provenance-manifest-binding"),
    ("expected-red", "provenance-tree-binding"),
    ("expected-red", "provenance-public-binding"),
    ("expected-red", "wrong-green-unrelated-category"),
)


def require(condition):
    if not condition:
        raise AssertionError("qualification-failure")


def module(name):
    spec = importlib.util.spec_from_file_location(name, SCRIPTS / (name + ".py"))
    value = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(value)
    return value


try:
    exporter = module("first-ga-release-source-export")
    verifier = module("first-ga-release-source-verify")
except Exception:
    sys.stderr.write(LEDGER_IDENTITY + " error=qualification-failure\n")
    sys.exit(1)
records = []


def done(kind, name):
    records.append((kind, name))
    require(records == list(CASES[:len(records)]))


def is_red(action, exception, category):
    try:
        action()
    except exception as error:
        return (str(error) == category and error.__cause__ is None
                and error.__context__ is None)
    except Exception:
        return False
    return False


def red(action, exception, category):
    require(is_red(action, exception, category))


def manifest(entries):
    return b"fixtureguard.release.export-manifest.v1\n" + b"".join(
        mode.encode() + b"\t" + path.hex().encode() + b"\n" for mode, path in entries)


def tree(files):
    return b"fixtureguard.release.export-tree.v1\n" + b"".join(
        b"\t".join((mode.encode(), path.hex().encode(), str(len(data)).encode(),
                    hashlib.sha256(data).hexdigest().encode())) + b"\n"
        for mode, path, data in files)


class Source:
    def __enter__(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="fixtureguard-release-source-test-")
        self.root = Path(self.temporary.name)
        self.environment = {key: value for key, value in os.environ.items()
                            if not key.startswith("GIT_")}
        self.environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                                GIT_AUTHOR_NAME="Synthetic", GIT_COMMITTER_NAME="Synthetic",
                                GIT_AUTHOR_EMAIL="synthetic@example.invalid",
                                GIT_COMMITTER_EMAIL="synthetic@example.invalid",
                                GIT_AUTHOR_DATE="2026-01-01T00:00:00Z",
                                GIT_COMMITTER_DATE="2026-01-01T00:00:00Z")
        self.git("init", "--quiet", "--initial-branch=main")
        self.git("config", "remote.origin.url", "https://github.com/AlloysP/fixtureguard.git")
        self.payloads = {
            b"README.md": ("100644", b"Synthetic source.\n"),
            b"bin/runner": ("100755", b"\x00\xfe\nSynthetic binary.\r\n"),
            b"empty": ("100644", b""),
            b"source/Case.txt": ("100644", b"Synthetic upper.\n"),
            b"source/case.txt": ("100644", b"Synthetic lower.\n"),
            "source/caf\u00e9.txt".encode(): ("100644", b"Synthetic composed.\n"),
            "source/cafe\u0301.txt".encode(): ("100644", b"Synthetic decomposed.\n"),
            b"source/tab\tline\nname": ("100644", b"Synthetic encoded coordinate.\n"),
        }
        for path, (mode, data) in self.payloads.items():
            target = self.root / path.decode()
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            target.chmod(0o755 if mode == "100755" else 0o644)
        (self.root / "link").symlink_to("README.md")
        self.git("add", "--all")
        self.git("commit", "--quiet", "--no-gpg-sign", "-m", "Synthetic source")
        self.commit = self.git("rev-parse", "HEAD").decode().strip()
        self.expected_files = tuple((mode, path, data) for path, (mode, data)
                                    in sorted(self.payloads.items()))
        self.entries = tuple((mode, path) for mode, path, _data in self.expected_files)
        self.manifest = manifest(self.entries)
        self.digest = hashlib.sha256(self.manifest).hexdigest()
        return self

    def git(self, *arguments):
        result = subprocess.run(["git", "-c", "core.hooksPath=" + os.devnull,
                                 "-C", str(self.root), *arguments],
                                env=self.environment, stdin=subprocess.DEVNULL,
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
        require(result.returncode == 0)
        return result.stdout

    def build(self, raw=None):
        raw = self.manifest if raw is None else raw
        return exporter.construct_export(self.root, self.commit, raw,
                                          hashlib.sha256(raw).hexdigest())

    def verify(self, value):
        verifier.verify_export(self.root, self.commit, self.manifest, self.digest,
                               **value._asdict())

    def __exit__(self, *_):
        self.temporary.cleanup()


def qualification():
    with Source() as source:
        value = source.build()
        require(exporter.parse_manifest(source.manifest) == source.entries)
        done("positive", "canonical-manifest")
        require(value.files == source.expected_files)
        done("positive", "exact-source-bytes-and-modes")
        require(value.tree == tree(source.expected_files)
                and value.tree_digest == hashlib.sha256(value.tree).hexdigest()
                and value.manifest_digest == source.digest)
        source.verify(value)
        done("positive", "canonical-tree")
        require(source.build() == value)
        done("positive", "deterministic-repeat")
        original_parser = exporter.parse_manifest
        original_git = exporter._git
        def disabled(*_arguments):
            raise AssertionError("disabled-construction")
        exporter.parse_manifest = exporter._git = disabled
        try:
            source.verify(value)
        finally:
            exporter.parse_manifest, exporter._git = original_parser, original_git
        imports = [name for node in ast.walk(ast.parse(
            (SCRIPTS / "first-ga-release-source-verify.py").read_text()))
                   if isinstance(node, (ast.Import, ast.ImportFrom))
                   for name in ([node.module] if isinstance(node, ast.ImportFrom)
                                else [alias.name for alias in node.names])]
        require(set(imports) == {"hashlib", "os", "pathlib", "re", "subprocess"})
        done("positive", "independent-source-verification")
        public = "2" * 40
        provenance = exporter.construct_provenance(source.commit, source.digest, value.tree_digest, public)
        require(provenance == ("fixtureguard.release.provenance.v1", source.commit,
                               "fixtureguard.release.export-manifest.v1", source.digest,
                               value.tree_digest, public))
        verifier.verify_provenance(provenance, source.commit, source.digest, value.tree_digest, public)
        done("positive", "closed-provenance")
        empty = source.build(manifest(()))
        verifier.verify_export(source.root, source.commit, empty.manifest, empty.manifest_digest,
                               **empty._asdict())
        require(empty.files == () and empty.tree == b"fixtureguard.release.export-tree.v1\n")
        done("positive", "empty-identity-component")
        require(len(set(path for _mode, path, _data in value.files)) == len(source.payloads))
        require(tuple(path for _mode, path, _data in value.files) == tuple(sorted(source.payloads)))
        done("positive", "lexical-path-identity")
        before = source.git("status", "--porcelain=v1", "-z", "--untracked-files=all")
        before_index = (source.root / ".git/index").read_bytes()
        source.verify(value)
        require(source.git("status", "--porcelain=v1", "-z", "--untracked-files=all") == before
                and (source.root / ".git/index").read_bytes() == before_index)
        done("positive", "verifier-read-only")

        def bad_manifest(values, name):
            for raw in values:
                source.verify(value)
                red(lambda: exporter.parse_manifest(raw), exporter.ExportRejected, "invalid-manifest")
                red(lambda: verifier.verify_export(source.root, source.commit, raw,
                    hashlib.sha256(raw).hexdigest(), **value._asdict()),
                    verifier.VerificationRejected, "invalid-manifest")
            done("expected-red", name)

        first_line = source.manifest.splitlines(keepends=True)[1]
        bad_manifest((b"\xef\xbb\xbf" + source.manifest, source.manifest[:-1],
                      source.manifest.replace(b"\n", b"\r\n"), source.manifest + b"\n",
                      source.manifest.replace(b".v1", b".v2", 1)), "manifest-framing")
        bad_manifest((manifest((("100600", b"README.md"),)),
                      b"fixtureguard.release.export-manifest.v1\n100644 524541444d452e6d64\n",
                      source.manifest + b"# synthetic comment\n",
                      source.manifest.replace(first_line, first_line[:-1] + b"\textra\n", 1)),
                     "manifest-records")
        bad_manifest((manifest(tuple(reversed(source.entries))), manifest(source.entries + source.entries[:1])),
                     "manifest-order-and-duplicates")
        bad_manifest((b"fixtureguard.release.export-manifest.v1\n100644\tff\n",
                      b"fixtureguard.release.export-manifest.v1\n100644\tA0\n",
                      b"fixtureguard.release.export-manifest.v1\n100644\t1\n",
                      b"fixtureguard.release.export-manifest.v1\n100644\t\n"), "manifest-path-encoding")
        bad_manifest(tuple(manifest((("100644", path),)) for path in
                           (b"/outside", b"C:/outside", b"../outside", b"a//b", b"a/./b",
                            b".git/config", b"a\0b", b"a\\b", b"a*", b"a?", b"a[bc]")),
                     "manifest-unsafe-paths")
        bad_manifest((manifest((("100644", b"a"), ("100644", b"a-"), ("100644", b"a/b"))),),
                     "manifest-prefix-collisions")
        red(lambda: exporter.construct_export(source.root, source.commit, source.manifest, "0" * 64),
            exporter.ExportRejected, "manifest-mismatch")
        red(lambda: verifier.verify_export(source.root, source.commit, source.manifest, "0" * 64,
            **value._asdict()), verifier.VerificationRejected, "manifest-mismatch")
        done("expected-red", "manifest-approval-mismatch")

        def both_source_red():
            red(source.build, exporter.ExportRejected, "invalid-source")
            red(lambda: source.verify(value), verifier.VerificationRejected, "invalid-source")

        source.git("config", "remote.origin.url", "https://example.invalid/synthetic.git")
        both_source_red()
        source.git("config", "remote.origin.url", "https://github.com/AlloysP/fixtureguard.git")
        red(lambda: exporter.construct_export(source.root, "3" * 40, source.manifest, source.digest),
            exporter.ExportRejected, "invalid-source")
        red(lambda: verifier.verify_export(source.root, "3" * 40, source.manifest, source.digest,
            **value._asdict()), verifier.VerificationRejected, "invalid-source")
        source.verify(value)
        done("expected-red", "source-identity-and-origin")
        for operation in ("is_symlink", "resolve", "exists"):
            source.verify(value)
            with mock.patch.object(Path, operation, side_effect=OSError("synthetic-placeholder")):
                red(source.build, exporter.ExportRejected, "source-unavailable")
                red(lambda: source.verify(value), verifier.VerificationRejected, "source-unavailable")
            source.verify(value)
        for problem, category in ((OSError("synthetic-placeholder"), "source-unavailable"),
                                  (subprocess.TimeoutExpired("synthetic-placeholder", 1), "source-unavailable"),
                                  (RuntimeError("synthetic-placeholder"), "tool-failure")):
            with mock.patch.object(subprocess, "run", side_effect=problem):
                red(source.build, exporter.ExportRejected, category)
                red(lambda: source.verify(value), verifier.VerificationRejected, category)
            source.verify(value)
        done("expected-red", "source-unavailable-observations")
        target = source.root / "README.md"
        original = target.read_bytes()
        target.write_bytes(b"Synthetic mutation.\n")
        both_source_red()
        source.git("add", "README.md")
        both_source_red()
        target.write_bytes(original)
        source.git("add", "README.md")
        untracked = source.root / "synthetic-extra"
        untracked.write_bytes(b"Synthetic extra.\n")
        both_source_red()
        untracked.unlink()
        source.git("update-index", "--assume-unchanged", "README.md")
        both_source_red()
        source.git("update-index", "--no-assume-unchanged", "README.md")
        source.git("config", "core.fileMode", "false")
        target.chmod(0o755)
        both_source_red()
        target.chmod(0o644)
        source.git("config", "core.fileMode", "true")
        source.verify(value)
        done("expected-red", "source-workspace-and-index")
        source.git("update-ref", "refs/replace/" + source.commit, source.commit)
        both_source_red()
        source.git("update-ref", "-d", "refs/replace/" + source.commit)
        graft = source.root / ".git/info/grafts"
        graft.write_text(source.commit + "\n")
        both_source_red()
        graft.unlink()
        source.verify(value)
        done("expected-red", "source-replacement-and-hidden-state")
        for name, raw in (
                ("source-missing-entry", manifest((("100644", b"absent"),))),
                ("source-nonregular-entry", manifest((("100644", b"link"),))),
                ("source-mode", manifest((("100755", b"README.md"),)))):
            red(lambda: source.build(raw), exporter.ExportRejected, "source-mismatch")
            candidate_files = tuple((mode, path, b"Synthetic.")
                                    for mode, path in exporter.parse_manifest(raw))
            candidate_tree = tree(candidate_files)
            red(lambda: verifier.verify_export(source.root, source.commit, raw,
                hashlib.sha256(raw).hexdigest(), source_commit=source.commit, manifest=raw,
                files=candidate_files, tree=candidate_tree,
                manifest_digest=hashlib.sha256(raw).hexdigest(),
                tree_digest=hashlib.sha256(candidate_tree).hexdigest()),
                verifier.VerificationRejected, "source-mismatch")
            source.verify(value)
            done("expected-red", name)
        def mutate_during_read(module, method):
            original_method = getattr(module, method)
            def operation(repository, *arguments):
                result = original_method(repository, *arguments)
                if arguments[:2] == ("cat-file", "blob"):
                    target.write_bytes(b"Synthetic observable mutation.\n")
                return result
            setattr(module, method, operation)
            try:
                red(source.build if module is exporter else lambda: source.verify(value),
                    exporter.ExportRejected if module is exporter else verifier.VerificationRejected,
                    "invalid-source")
            finally:
                setattr(module, method, original_method)
                target.write_bytes(original)
        mutate_during_read(exporter, "_git")
        mutate_during_read(verifier, "_read")
        source.verify(value)
        done("expected-red", "source-observable-mutation")

        def candidate_red(name, candidate, category):
            source.verify(value)
            red(lambda: source.verify(candidate), verifier.VerificationRejected, category)
            source.verify(value)
            done("expected-red", name)
        candidate_red("candidate-source-identity", value._replace(source_commit="3" * 40), "source-mismatch")
        class EqualIdentity:
            def __init__(self):
                self.compared = False

            def __eq__(self, _other):
                self.compared = True
                return True

        class StringIdentity(str):
            pass

        def identity_rejected(field, identity, category, approved_commit=source.commit,
                              approved_digest=source.digest):
            def verify(candidate):
                verifier.verify_export(source.root, approved_commit, source.manifest, approved_digest,
                                       **candidate._asdict())
            # The same earlier operands must accept the valid value. An earlier
            # failure, even with the expected category, cannot qualify the red.
            try:
                verify(value)
            except Exception:
                return False
            rejected = is_red(lambda: verify(value._replace(**{field: identity})),
                              verifier.VerificationRejected, category)
            verify(value)
            return rejected

        wrong_digest = ("0" if source.digest[0] != "0" else "1") + source.digest[1:]
        for field, width, category, name in (
                ("source_commit", 40, "source-mismatch", "candidate-source-identity-preflight"),
                ("manifest_digest", 64, "manifest-mismatch", "candidate-manifest-identity-preflight")):
            original_identity = getattr(value, field)
            probe = EqualIdentity()
            for malformed in (None, False, 0, original_identity.encode("ascii"),
                              StringIdentity(original_identity), probe, "",
                              original_identity[:-1], original_identity + "0", "A" * width,
                              "g" * width, original_identity + "\n", " " + original_identity,
                              "\uff10" * width):
                require(identity_rejected(field, malformed, category))
            require(not probe.compared)
            require(not identity_rejected(field, original_identity, category))
            require(not identity_rejected(field, probe, category, approved_commit="not-an-identity"))
            require(not identity_rejected(field, probe, category, approved_digest=wrong_digest))
            require(not probe.compared)
            done("expected-red", name)
        candidate_red("candidate-substituted-manifest", source.build(manifest(source.entries[:1])),
                      "manifest-mismatch")
        candidate_red("candidate-file-inventory", value._replace(files=value.files + value.files[:1]),
                      "inventory-mismatch")
        modified_files = (("100755", value.files[0][1], value.files[0][2]),) + value.files[1:]
        candidate_red("candidate-file-mode", value._replace(files=modified_files), "inventory-mismatch")
        changed = ((value.files[0][0], value.files[0][1], b"Synthetic substitute.\n"),) + value.files[1:]
        changed_tree = tree(changed)
        candidate_red("candidate-self-consistent-wrong-bytes", value._replace(files=changed, tree=changed_tree,
                      tree_digest=hashlib.sha256(changed_tree).hexdigest()), "source-mismatch")
        candidate_red("candidate-tree-framing", value._replace(tree=value.tree[:-1]), "invalid-tree")
        rows = value.tree.splitlines(keepends=True)
        for raw in (rows[0] + b"".join(reversed(rows[1:])), value.tree + rows[1]):
            source.verify(value)
            red(lambda: source.verify(value._replace(tree=raw)), verifier.VerificationRejected, "invalid-tree")
        done("expected-red", "candidate-tree-order-and-duplicates")
        candidate_red("candidate-tree-records", value._replace(tree=value.tree.replace(b"100644", b"100600", 1)),
                      "invalid-tree")
        fields = rows[1].rstrip(b"\n").split(b"\t")
        fields[2] = b"999"
        raw = rows[0] + b"\t".join(fields) + b"\n" + b"".join(rows[2:])
        candidate_red("candidate-tree-length", value._replace(tree=raw, tree_digest=hashlib.sha256(raw).hexdigest()),
                      "tree-mismatch")
        fields = rows[1].rstrip(b"\n").split(b"\t")
        fields[3] = b"0" * 64
        raw = rows[0] + b"\t".join(fields) + b"\n" + b"".join(rows[2:])
        candidate_red("candidate-tree-file-digest", value._replace(tree=raw, tree_digest=hashlib.sha256(raw).hexdigest()),
                      "tree-mismatch")
        candidate_red("candidate-tree-identity", value._replace(tree_digest="0" * 64), "tree-mismatch")

        def check_provenance(record):
            verifier.verify_provenance(record, source.commit, source.digest, value.tree_digest, public)
        for bad in (provenance + ("synthetic-extra-field",), list(provenance), provenance[:-1]):
            red(lambda: check_provenance(bad), verifier.VerificationRejected, "invalid-provenance")
        done("expected-red", "provenance-record-shape")
        for bad in (None, "not-an-identity", "A" * 40):
            red(lambda: exporter.construct_provenance(bad, source.digest, value.tree_digest, public),
                exporter.ExportRejected, "invalid-provenance")
        done("expected-red", "provenance-field-grammar")
        for name, index, replacement in (
                ("provenance-source-binding", 1, "3" * 40),
                ("provenance-manifest-binding", 3, "3" * 64),
                ("provenance-tree-binding", 4, "3" * 64),
                ("provenance-public-binding", 5, "3" * 40)):
            check_provenance(provenance)
            changed = list(provenance)
            changed[index] = replacement
            red(lambda: check_provenance(tuple(changed)), verifier.VerificationRejected, "provenance-mismatch")
            done("expected-red", name)
        require(not is_red(lambda: source.verify(value._replace(manifest_digest="0" * 64)),
                           verifier.VerificationRejected, "tree-mismatch"))
        require(not is_red(lambda: source.verify(value), verifier.VerificationRejected, "tree-mismatch"))
        done("expected-red", "wrong-green-unrelated-category")
    require(records == list(CASES))
    return (LEDGER_IDENTITY + "\n" + "".join(kind + "\t" + name + "\tqualified\n"
                                            for kind, name in records)).encode("ascii")


try:
    output = qualification()
except Exception:
    sys.stderr.write(LEDGER_IDENTITY + " error=qualification-failure\n")
    sys.exit(1)
sys.stdout.buffer.write(output)
PY

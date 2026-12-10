#!/usr/bin/env python3
r"""Issue #321 owner: D028 private provenance binding of a kept accepted #325 attempt to a public commit.

Run from the root of the same clean clone of the approved commit that ran the
merged #325 owner, after the separate step that created the public commit:

    python3 -I -B scripts/first-ga-release-provenance.py <approved-commit> <manifest-file> \
        <manifest-sha256> <accepted-attempt-directory> <public-repository> <public-commit> \
        <new-output-directory>

The attempt directory is the one the #325 owner created and accepted. The
public repository is a separate local Git repository holding the public commit;
it must not be inside the clone or the attempt directory. As one run, the owner:
1. revalidates the commit and manifest with the merged #323 exporter and
   verifier;
2. requires the kept #325 evidence to equal, byte for byte, the evidence that
   the merged #325 owner prints for exactly these operands with
   `result complete`, and re-reads both kept stages without following links to
   equal the revalidated export;
3. requires that the public repository does not hold the approved commit, and
   that the complete tree of the public commit, read as hash-checked raw
   objects, equals the accepted tree: same paths, modes and bytes, and no
   extra, missing, empty-directory, link or submodule entry;
4. binds the six D028 provenance fields with the #323 constructor and checks
   them with the #323 verifier against independent operands;
5. runs its expected-red controls in fresh directories, each paired with a
   passing run that differs only by the fault, then re-checks the custody and
   the public tree.

It reads and never writes the clone, the attempt and the public repository.
Nothing is deleted. It prints deterministic evidence holding outcomes, counts,
identities and digests only, and keeps a copy in the output directory. That
directory also holds the controls' fresh copies of the accepted stages, of the
public repository and, for two controls, of the private commit object, so it
stays on the private side. Exit 0 means every step passed; it is never by itself
a qualified D033 result.
"""

from __future__ import annotations

import hashlib
import importlib.util
import os
import re
import stat
import subprocess
import sys
import zlib
from pathlib import Path

sys.dont_write_bytecode = True  # the approved clone must stay clean for the #323 source-state checks

EVIDENCE_SCHEMA = "fixtureguard.first-ga.release-provenance-binding.evidence.v1"
DIRECTORY = os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW | os.O_CLOEXEC
FILE = os.O_RDONLY | os.O_NOFOLLOW | os.O_CLOEXEC
STAGE_OWNER = b"scripts/first-ga-release-stage-qualification.py"
STAGE_DEPENDENCIES = ("source-export", "source-verify", "staging-attempt")
# What the merged #325 owner prints for its controls and how many lifecycle evidence tokens it records.
STAGE_CONTROLS = (
    ("K1-incomplete-source", "completeness-a", "incomplete-source"),
    ("K2-missing-license", "completeness-a", "incomplete-license"),
    ("K3-missing-notice", "completeness-a", "incomplete-notice"),
    ("K4-missing-build-input", "completeness-a", "incomplete-build-input"),
    ("K5-missing-documentation", "completeness-a", "incomplete-documentation"),
    ("K6-failed-clean-build", "build-a", "build-failed"),
    ("K7-private-metadata", "prebuild-a", "private-metadata"),
    ("K8-non-fresh-root", "begin", "root-not-fresh"),
    ("K9-extra-file", "verify-a", "inventory-mismatch"),
    ("K10-unequal-stages", "equality", "stages-unequal"),
    ("K11-equality-before-builds", "equality", "comparison-misuse"),
    ("K12-acceptance-without-builds", "final-check", "acceptance-incomplete"),
)
STAGE_EVIDENCE_TOKENS = 15
CLASSES = ("license", "notice", "build-input", "documentation", "source")
SYNTHETIC = {"GIT_AUTHOR_NAME": "FixtureGuard synthetic control", "GIT_AUTHOR_EMAIL": "control@example.invalid",
             "GIT_AUTHOR_DATE": "2000-01-01T00:00:00Z", "GIT_COMMITTER_NAME": "FixtureGuard synthetic control",
             "GIT_COMMITTER_EMAIL": "control@example.invalid", "GIT_COMMITTER_DATE": "2000-01-01T00:00:00Z"}
EXTRA = b"extra\n"
CATEGORY = re.compile(r"[a-z][a-z-]{0,40}")


class Fail(Exception):
    """A fail-closed outcome carrying only a public category."""

    def __init__(self, category: str):
        super().__init__(category)
        self.category = category


def require(condition: bool, category: str) -> None:
    if not condition:
        raise Fail(category)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def load(filename: str):
    location = Path(__file__).resolve().with_name(filename)
    specification = importlib.util.spec_from_file_location(filename[:-3].replace("-", "_"), location)
    module = importlib.util.module_from_spec(specification)
    specification.loader.exec_module(module)
    return module


def git(repository: Path, *arguments: str, data: bytes | None = None, extra: dict | None = None,
        quiet: bool = False) -> tuple[int, bytes]:
    """Run Git without ambient configuration; `quiet` turns any diagnostic into an unavailable result."""
    environment = {key: value for key, value in os.environ.items() if not key.startswith("GIT_")}
    environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull, GIT_NO_REPLACE_OBJECTS="1",
                       GIT_NO_LAZY_FETCH="1", GIT_TERMINAL_PROMPT="0", GIT_OPTIONAL_LOCKS="0", LC_ALL="C")
    environment.update(extra or {})
    try:
        result = subprocess.run(["git", "--no-replace-objects", "-c", "core.fsmonitor=false",
                                 "-C", os.fspath(repository), *arguments], env=environment, input=data,
                                stdin=None if data is not None else subprocess.DEVNULL, capture_output=True,
                                timeout=60)
    except (OSError, subprocess.SubprocessError):
        raise Fail("public-unavailable") from None
    require(not quiet or not result.stderr, "public-unavailable")
    return result.returncode, result.stdout


def read_object(repository: Path, kind: str, identity: str) -> bytes:
    """Read one raw object and require that its content hashes to its identity."""
    code, content = git(repository, "cat-file", kind, identity)
    require(code == 0, "public-unavailable")
    require(hashlib.sha1(kind.encode() + b" " + str(len(content)).encode() + b"\0" + content).hexdigest() == identity,
            "public-object-invalid")
    return content


def read_regular(directory: int, name: str) -> bytes:
    require(stat.S_ISREG(os.stat(name, dir_fd=directory, follow_symlinks=False).st_mode), "custody-evidence-mismatch")
    handle = os.open(name, FILE, dir_fd=directory)
    try:
        opened = os.fstat(handle)
        require(stat.S_ISREG(opened.st_mode), "custody-evidence-mismatch")
        chunks = []
        while chunk := os.read(handle, 1 << 20):
            chunks.append(chunk)
        content = b"".join(chunks)
        require(len(content) == os.fstat(handle).st_size, "custody-changed")
    finally:
        os.close(handle)
    return content


# ----------------------------------------------------------------------------- one binding run


class Binding:
    """One provenance binding over fixed operands; each step records its name before it acts."""

    def __init__(self, owner: "Owner", attempt: Path, public: Path, public_commit: str,
                 commit: str | None = None, manifest: bytes | None = None):
        self.owner, self.attempt, self.public, self.public_commit = owner, attempt, public, public_commit
        self.commit = commit or owner.commit
        self.manifest = manifest or owner.manifest
        self.digest = sha256(self.manifest)
        self.export = owner.export if commit is None and manifest is None else None
        self.public_root = None
        self.public_tree_digest = None
        self.record = None
        self.passed: list[str] = []

    def _step(self, name: str, action):
        self.owner.step = name
        detail = action()
        self.passed.append(name)
        return detail

    def revalidate(self) -> str:
        def action():
            owner = self.owner
            export = owner.call(owner.exporter.construct_export, owner.repository, self.commit, self.manifest,
                                self.digest)
            owner.call(owner.verifier.verify_export, owner.repository, self.commit, self.manifest, self.digest,
                       **export._asdict())
            self.export = export
            return f"files={len(export.files)} tree-sha256={export.tree_digest}"
        return self._step("revalidate", action)

    def expected_stage_evidence(self) -> bytes:
        """The exact evidence the merged #325 owner prints for these operands when every step passed."""
        qualification, export = self.owner.qualification, self.export
        content = {path: data for _, path, data in export.files}
        require(STAGE_OWNER in content and all(b"scripts/first-ga-release-" + name.encode() + b".py" in content
                                               for name in STAGE_DEPENDENCIES), "custody-evidence-mismatch")
        tree, files = export.tree_digest, len(export.files)
        classes = {name: 0 for name in CLASSES}
        for path in content:
            classes[qualification.classify(path)] += 1
        counted = " ".join(f"{name}={classes[name]}" for name in CLASSES)
        lines = [qualification.EVIDENCE_SCHEMA, f"owner-sha256 {sha256(content[STAGE_OWNER])}"]
        lines += [f"dependency-sha256 {name} {sha256(content[b'scripts/first-ga-release-' + name.encode() + b'.py'])}"
                  for name in STAGE_DEPENDENCIES]
        entries = self.manifest.count(b"\n") - 1
        lines += [f"approved-commit {self.commit}", f"manifest-sha256 {self.digest} entries={entries}",
                  "step begin pass"]
        for label in "ab":
            lines += [f"step export-{label} pass tree-sha256={tree}", f"step populate-{label} pass",
                      f"step verify-{label} pass files={files} tree-sha256={tree}"]
        lines += [f"step completeness-{label} pass {counted}" for label in "ab"]
        for label in "ab":
            lines += [f"step prebuild-{label} pass",
                      f"step build-{label} pass evidence-sha256={qualification.BUILD_EVIDENCE_SHA256}"]
        lines += [f"step equality pass tree-sha256={tree}", "step final-check pass"]
        lines += [f"control {name} expected-red owner={owner} category={category}"
                  for name, owner, category in STAGE_CONTROLS]
        lines += [f"step controls pass count={len(STAGE_CONTROLS)}",
                  f"step accept pass state=accepted-custody evidence={STAGE_EVIDENCE_TOKENS}", "result complete"]
        return ("\n".join(lines) + "\n").encode("ascii")

    def custody_evidence(self) -> str:
        def action():
            attempt = os.open(self.attempt, DIRECTORY)
            try:
                evidence = read_regular(attempt, "evidence.txt")
            finally:
                os.close(attempt)
            require(evidence.endswith(b"\nresult complete\n"), "attempt-not-accepted")
            require(evidence == self.expected_stage_evidence(), "custody-evidence-mismatch")
            count = evidence.count(b"\n")
            return f"evidence-sha256={sha256(evidence)} lines={count}"
        return self._step("custody-evidence", action)

    def custody_stage(self, label: str) -> str:
        def action():
            opened = []
            try:
                for name in (os.fspath(self.attempt), "positive", f"stage-{label}"):
                    opened.append(os.open(name, DIRECTORY, dir_fd=opened[-1] if opened else None))
                files = self.owner.call(self.owner.qualification.read_stage, opened[-1])
            finally:
                for descriptor in reversed(opened):
                    os.close(descriptor)
            require(files == self.export.files, "stage-mismatch")
            tree = self.owner.qualification.tree_bytes(files)
            require(tree == self.export.tree, "stage-mismatch")
            return f"files={len(files)} tree-sha256={sha256(tree)}"
        return self._step(f"custody-stage-{label}", action)

    def public_commit_check(self) -> None:
        def action():
            require(re.fullmatch(r"[0-9a-f]{40}", self.public_commit) is not None, "public-unavailable")
            require(self.public_commit != self.commit, "public-is-private")
            code, form = git(self.public, "rev-parse", "--show-object-format", "--absolute-git-dir")
            location = Path(os.fsdecode(form.split(b"\n")[1])) if form.count(b"\n") == 2 else None
            require(code == 0 and form.startswith(b"sha1\n") and location is not None
                    and location.is_relative_to(self.public), "public-unavailable")  # no enclosing repository
            # Git reports an object in an unreadable pack as missing, silently: require a self-contained,
            # completely readable pack store before trusting an absence.
            store = location / "objects"
            require(not os.path.lexists(store / "info" / "alternates"), "public-unavailable")
            try:
                for entry in os.scandir(store / "pack") if (store / "pack").is_dir() else ():
                    os.close(os.open(entry.path, os.O_RDONLY | os.O_NOFOLLOW | os.O_CLOEXEC))
            except OSError:
                raise Fail("public-unavailable") from None
            code, held = git(self.public, "cat-file", "--batch-check", data=self.commit.encode() + b"\n", quiet=True)
            require(code == 0 and held in (self.commit.encode() + b" missing\n",
                                           self.commit.encode() + b" commit " + held.rsplit(b" ", 1)[-1]),
                    "public-unavailable")
            require(held.endswith(b" missing\n"), "public-is-private")
            raw = read_object(self.public, "commit", self.public_commit)
            header = raw.split(b"\n\n", 1)[0].split(b"\n")
            require(re.fullmatch(rb"tree [0-9a-f]{40}", header[0]) is not None, "public-object-invalid")
            require(self.commit.encode() not in raw, "public-is-private")  # the private identity stays private
            self.public_root = header[0][5:].decode("ascii")
        self._step("public-commit", action)

    def public_tree(self) -> str:
        def action():
            files = []

            def walk(identity: str, prefix: bytes) -> None:
                content = read_object(self.public, "tree", identity)
                require(content or not prefix, "public-tree-mismatch")  # an empty directory is an extra entry
                offset = 0
                while offset < len(content):
                    space = content.find(b" ", offset)
                    end = content.find(b"\0", space + 1)
                    require(offset < space < end and end + 21 <= len(content), "public-object-invalid")
                    mode, name = content[offset:space], content[space + 1:end]
                    child = content[end + 1:end + 21].hex()
                    offset = end + 21
                    require(name not in (b".", b"..", b".git") and b"/" not in name, "public-tree-entry")
                    if mode == b"40000":
                        walk(child, prefix + name + b"/")
                    elif mode in (b"100644", b"100755"):
                        files.append((mode.decode("ascii"), prefix + name, read_object(self.public, "blob", child)))
                    else:  # links, submodules and every other mode
                        raise Fail("public-tree-entry")

            walk(self.public_root, b"")
            files = tuple(sorted(files, key=lambda file: file[1]))
            require(files == self.export.files, "public-tree-mismatch")
            tree = self.owner.qualification.tree_bytes(files)
            require(tree == self.export.tree, "public-tree-mismatch")
            self.public_tree_digest = sha256(tree)
            return f"files={len(files)} tree-sha256={self.public_tree_digest}"
        return self._step("public-tree", action)

    def provenance(self, public_commit: str | None = None) -> None:
        """Bind the six fields; `public_commit` only lets a control name another public commit."""
        def action():
            owner = self.owner
            record = owner.call(owner.exporter.construct_provenance, self.commit, self.digest,
                                self.export.tree_digest, public_commit or self.public_commit)
            owner.call(owner.verifier.verify_provenance, record, self.commit, self.digest, self.public_tree_digest,
                       self.public_commit)
            self.record = record
        self._step("provenance", action)

    def all_steps(self, record) -> None:
        record("revalidate", self.revalidate())
        record("custody-evidence", self.custody_evidence())
        for label in "ab":
            record(f"custody-stage-{label}", self.custody_stage(label))
        self.public_commit_check()
        record("public-commit", None)
        record("public-tree", self.public_tree())
        self.provenance()
        record("provenance", None)


# ----------------------------------------------------------------------------- owner


class Owner:
    def __init__(self, commit: str, manifest: bytes, attempt: Path, public: Path, public_commit: str,
                 output: Path, emit):
        self.repository = Path(__file__).resolve().parents[1]
        self.commit, self.manifest, self.attempt, self.public = commit, manifest, attempt, public
        self.public_commit, self.output, self.emit = public_commit, output, emit
        self.step = "start"
        self.export = None
        self.exporter = load("first-ga-release-source-export.py")
        self.verifier = load("first-ga-release-source-verify.py")
        self.qualification = load("first-ga-release-stage-qualification.py")
        self.rejections = (self.exporter.ExportRejected, self.verifier.VerificationRejected, self.qualification.Fail)

    def call(self, function, *arguments, **keywords):
        """Pass a merged owner's fixed public category through unchanged."""
        try:
            return function(*arguments, **keywords)
        except self.rejections as error:
            category = error.args[0] if len(error.args) == 1 and isinstance(error.args[0], str) else ""
            raise Fail(category if CATEGORY.fullmatch(category) else "tool-error") from None

    def bind(self) -> None:
        emit = self.emit
        here = Path(__file__).resolve()
        emit(f"owner-sha256 {sha256(here.read_bytes())}")
        for name in ("source-export", "source-verify", "stage-qualification"):
            emit(f"dependency-sha256 {name} {sha256(here.with_name(f'first-ga-release-{name}.py').read_bytes())}")
        emit(f"approved-commit {self.commit}")
        entries = self.manifest.count(b"\n") - 1
        emit(f"manifest-sha256 {sha256(self.manifest)} entries={entries}")
        emit(f"public-commit {self.public_commit}")

        def record(name: str, detail: str | None) -> None:
            emit(f"step {name} pass" + (f" {detail}" if detail else ""))

        positive = Binding(self, self.attempt, self.public, self.public_commit)
        positive.all_steps(record)
        self.export = positive.export

        self.step = "controls"
        record("controls", f"count={self.controls(positive)}")

        self.step = "final-recheck"
        final = Binding(self, self.attempt, self.public, self.public_commit)
        final.custody_evidence()
        for label in "ab":
            final.custody_stage(label)
        final.public_commit_check()
        final.public_tree()
        self.step = "final-recheck"
        record("final-recheck", None)
        emit("binding " + " ".join(positive.record))

    # ------------------------------------------------------------------------- expected-red controls

    def controls(self, positive: Binding) -> int:
        root = self.output / "controls"
        root.mkdir(mode=0o700)
        lines = []
        export = self.export
        index = next(i for i, file in enumerate(export.files) if file[2])
        mode, path, content = export.files[index]
        changed = bytes([content[0] ^ 0x01]) + content[1:]
        plain = next(file for file in export.files if file[0] == "100644")

        def judge(subject: Binding, owner: str, category: str, passed: list[str], actions) -> bool:
            """Red only if the intended step fails with the intended category after exactly the expected
            earlier steps passed."""
            try:
                actions()
                return False
            except Fail as failure:
                return self.step == owner and failure.category == category and subject.passed == passed

        def expect(name: str, owner: str, category: str, subject: Binding, passed: list[str], actions) -> None:
            ok = judge(subject, owner, category, passed, actions)
            line = f"control {name} {'expected-red' if ok else 'WRONG'} owner={owner} category={category}"
            ok = ok and re.fullmatch(r"control [A-Z][0-9]-[a-z-]+ expected-red owner=[a-z-]+ category=[a-z-]+",
                                     line) is not None
            lines.append(name)
            self.emit(line)
            self.step = "controls"
            require(ok, "control-" + name.split("-", 1)[0])

        def directory(name: str) -> Path:
            base = root / name
            base.mkdir(mode=0o700)
            return base

        def write_attempt(base: Path, evidence: bytes, files: tuple) -> Path:
            """A fresh copy of the accepted custody layout, written without following links."""
            self.step = "controls"
            attempt = base / "attempt"
            (attempt / "positive").mkdir(mode=0o700, parents=True)
            (attempt / "evidence.txt").write_bytes(evidence)
            for label in "ab":
                stage = attempt / "positive" / f"stage-{label}"
                stage.mkdir(mode=0o700)
                descriptor = os.open(stage, DIRECTORY)
                try:
                    self.qualification.write_stage(descriptor, files)
                finally:
                    os.close(descriptor)
            return attempt

        def change_first_byte(stage: Path) -> None:
            handle = os.open(stage / os.fsdecode(path), os.O_WRONLY | os.O_NOFOLLOW | os.O_CLOEXEC)
            try:
                os.pwrite(handle, changed[:1], 0)
            finally:
                os.close(handle)

        def public_copy(base: Path) -> Path:
            """A fresh local copy of the public repository, its loose objects copied, not linked."""
            self.step = "controls"
            copy = base / "public"
            code, _ = git(base, "clone", "--quiet", "--no-checkout", "--no-hardlinks", "--local",
                          os.fspath(self.public), os.fspath(copy))
            require(code == 0, "control-setup")
            return copy

        def public_variant(repository: Path, edits: list[tuple[str, ...]]) -> str:
            """A commit whose tree is the public tree with index edits applied, made with plain Git plumbing."""
            self.step = "controls"
            environment = dict(SYNTHETIC, GIT_INDEX_FILE=os.fspath(repository.parent / "control-index"))
            code, _ = git(repository, "read-tree", positive.public_root, extra=environment)
            require(code == 0, "control-setup")
            for edit in edits:
                code, _ = git(repository, "update-index", *edit, extra=environment)
                require(code == 0, "control-setup")
            code, tree = git(repository, "write-tree", extra=environment)
            require(code == 0, "control-setup")
            code, commit = git(repository, "commit-tree", tree.decode().strip(), "-m", "control",
                               data=b"", extra=environment)
            require(code == 0, "control-setup")
            return commit.decode().strip()

        def blob(repository: Path, data: bytes) -> str:
            code, identity = git(repository, "hash-object", "-w", "--stdin", data=data)
            require(code == 0, "control-setup")
            return identity.decode().strip()

        def public_steps(subject: Binding) -> None:
            subject.public_commit_check()
            subject.public_tree()

        # P1-P6: a public tree that is not the accepted tree. Each pair: the copied repository with the
        # accepted public commit passes; a variant commit in the same copy is rejected by the public-tree owner.
        variants = (
            ("P1-public-extra-file", "public-tree-mismatch",
             lambda copy: [("--add", "--cacheinfo", f"100644,{blob(copy, EXTRA)},fixtureguard-control-extra.txt")]),
            ("P2-public-changed-byte", "public-tree-mismatch",
             lambda copy: [("--cacheinfo", f"{mode},{blob(copy, changed)},{os.fsdecode(path)}")]),
            ("P3-public-changed-mode", "public-tree-mismatch",
             lambda copy: [("--cacheinfo", f"100755,{blob(copy, plain[2])},{os.fsdecode(plain[1])}")]),
            ("P4-public-missing-file", "public-tree-mismatch",
             lambda copy: [("--force-remove", os.fsdecode(path))]),
            ("P5-public-link-entry", "public-tree-entry",
             lambda copy: [("--add", "--cacheinfo", f"120000,{blob(copy, b'README.md')},fixtureguard-control-link")]),
            ("P6-public-submodule-entry", "public-tree-entry",
             lambda copy: [("--add", "--cacheinfo", f"160000,{self.public_commit},fixtureguard-control-submodule")]),
        )
        for name, category, edits in variants:
            copy = public_copy(directory(name))
            paired = Binding(self, self.attempt, copy, self.public_commit)
            public_steps(paired)
            subject = Binding(self, self.attempt, copy, public_variant(copy, edits(copy)))
            expect(name, "public-tree", category, subject, ["public-commit"],
                   lambda subject=subject: public_steps(subject))

        # P7: the "public" commit is the approved private commit itself, present in the public copy.
        # P8: the public commit is right, but the public repository holds the approved private commit.
        for name in ("P7-public-is-private-commit", "P8-public-holds-private-commit"):
            copy = public_copy(directory(name))
            public_steps(Binding(self, self.attempt, copy, self.public_commit))
            self.step = "controls"
            code, raw = git(self.repository, "cat-file", "commit", self.commit)
            require(code == 0, "control-setup")
            code, identity = git(copy, "hash-object", "-t", "commit", "-w", "--stdin", data=raw)
            require(code == 0 and identity.decode().strip() == self.commit, "control-setup")
            subject = Binding(self, self.attempt, copy, self.commit if name.startswith("P7") else self.public_commit)
            expect(name, "public-commit", "public-is-private", subject, [],
                   lambda subject=subject: public_steps(subject))

        # P9: an object whose content does not match its identity. The copy's loose blob for one accepted path is
        # replaced by a same-type object with other content; Git returns it, the hash check rejects it.
        # Whatever the storage, every object of the copy is made loose first, so the passing run and the faulted
        # run differ only by the fault: its packs are moved aside, then unpacked.
        copy = public_copy(directory("P9-public-object-mismatch"))
        aside = copy.parent / "packs"
        aside.mkdir(mode=0o700)
        packs = copy / ".git" / "objects" / "pack"
        for entry in sorted(packs.iterdir()) if packs.is_dir() else ():
            entry.rename(aside / entry.name)
        for pack in sorted(aside.glob("*.pack")):
            code, _ = git(copy, "unpack-objects", "-q", data=pack.read_bytes())
            require(code == 0, "control-setup")
        public_steps(Binding(self, self.attempt, copy, self.public_commit))
        self.step = "controls"
        code, listing = git(copy, "ls-tree", "--full-tree", positive.public_root, "--", os.fsdecode(path))
        require(code == 0 and listing.count(b"\n") == 1, "control-setup")
        identity = listing.split(b"\t", 1)[0].split(b" ")[2].decode("ascii")
        loose = copy / ".git" / "objects" / identity[:2] / identity[2:]
        require(loose.is_file() and not loose.is_symlink(), "control-setup")
        os.chmod(loose, 0o600)
        loose.write_bytes(zlib.compress(b"blob " + str(len(changed)).encode() + b"\0" + changed))
        subject = Binding(self, self.attempt, copy, self.public_commit)
        expect("P9-public-object-mismatch", "public-tree", "public-object-invalid", subject, ["public-commit"],
               lambda: public_steps(subject))

        # C1-C3: custody. Each pair: a fresh copy of the accepted custody passes, then the fault is applied to it.
        evidence = positive.expected_stage_evidence()

        def custody_steps(subject: Binding) -> None:
            subject.custody_evidence()
            for label in "ab":
                subject.custody_stage(label)

        # C1: stages and evidence substituted together, self-consistently: one changed byte in both stages and the
        # evidence regenerated for the changed tree. Rejected because the expected evidence derives from the source.
        base = directory("C1-substituted-custody")
        copied = write_attempt(base, evidence, export.files)
        custody_steps(Binding(self, copied, self.public, self.public_commit))
        self.step = "controls"
        for label in "ab":
            change_first_byte(copied / "positive" / f"stage-{label}")
        substitute = Binding(self, copied, self.public, self.public_commit)
        files = export.files[:index] + ((mode, path, changed),) + export.files[index + 1:]
        tree = self.qualification.tree_bytes(files)
        substitute.export = export._replace(files=files, tree=tree, tree_digest=sha256(tree))
        (copied / "evidence.txt").write_bytes(substitute.expected_stage_evidence())
        subject = Binding(self, copied, self.public, self.public_commit)
        expect("C1-substituted-custody", "custody-evidence", "custody-evidence-mismatch", subject, [],
               lambda: custody_steps(subject))

        # C2: the evidence of an abandoned attempt, stopped at its stage-b build.
        base = directory("C2-abandoned-attempt")
        copied = write_attempt(base, evidence, export.files)
        custody_steps(Binding(self, copied, self.public, self.public_commit))
        self.step = "controls"
        kept = evidence.split(b"\nstep build-b pass", 1)[0]
        (copied / "evidence.txt").write_bytes(kept + b"\nresult failed step=build-b category=build-failed\n")
        subject = Binding(self, copied, self.public, self.public_commit)
        expect("C2-abandoned-attempt", "custody-evidence", "attempt-not-accepted", subject, [],
               lambda: custody_steps(subject))

        # C3: one changed byte in the kept stage-b.
        base = directory("C3-changed-stage-byte")
        copied = write_attempt(base, evidence, export.files)
        custody_steps(Binding(self, copied, self.public, self.public_commit))
        self.step = "controls"
        change_first_byte(copied / "positive" / "stage-b")
        subject = Binding(self, copied, self.public, self.public_commit)
        expect("C3-changed-stage-byte", "custody-stage-b", "stage-mismatch", subject,
               ["custody-evidence", "custody-stage-a"], lambda: custody_steps(subject))

        # B1: a provenance value naming another public commit. Paired with the positive provenance step.
        subject = Binding(self, self.attempt, self.public, self.public_commit)
        other = self.public_commit[:-1] + ("0" if self.public_commit[-1] != "0" else "1")

        def actions():
            public_steps(subject)
            subject.provenance(public_commit=other)

        expect("B1-provenance-other-public", "provenance", "provenance-mismatch", subject,
               ["public-commit", "public-tree"], actions)

        # B2-B3: wrong operands at binding level. Paired with the positive run, which differs only by the operand.
        wrong = self.commit[:-1] + ("0" if self.commit[-1] != "0" else "1")
        subject = Binding(self, self.attempt, self.public, self.public_commit, commit=wrong)
        expect("B2-wrong-source-commit", "revalidate", "invalid-source", subject, [], subject.revalidate)
        entries = self.exporter.parse_manifest(self.manifest)
        smaller = self.qualification.manifest_bytes([entry for entry in entries if entry[1] != b"README.md"])
        require(len(smaller) < len(self.manifest), "control-setup")
        subject = Binding(self, self.attempt, self.public, self.public_commit, manifest=smaller)

        def actions():
            subject.revalidate()
            subject.custody_evidence()

        expect("B3-wrong-manifest", "custody-evidence", "custody-evidence-mismatch", subject, ["revalidate"], actions)

        # W1: wrong-green. The B1 fault judged against an unrelated category, and a passing run judged as a
        # failure, must both be refused by the same judge every control uses.
        unrelated = Binding(self, self.attempt, self.public, self.public_commit)

        def faulted():
            public_steps(unrelated)
            unrelated.provenance(public_commit=other)

        refused = not judge(unrelated, "provenance", "public-tree-mismatch", ["public-commit", "public-tree"],
                            faulted)
        passing = Binding(self, self.attempt, self.public, self.public_commit)
        refused = refused and not judge(passing, "public-tree", "public-tree-mismatch", ["public-commit"],
                                        lambda: public_steps(passing))
        self.step = "controls"
        line = f"control W1-wrong-green-unrelated-category {'refused' if refused else 'WRONG'}"
        lines.append("W1")
        self.emit(line)
        require(refused, "control-W1")
        return len(lines)


# ----------------------------------------------------------------------------- main


def preconditions(argv: list[str]) -> tuple[str, bytes, Path, Path, str, Path]:
    require(sys.version_info >= (3, 10) and sys.flags.isolated, "preconditions")
    commit, manifest_file, digest = argv[1], Path(argv[2]), argv[3]
    attempt, public, public_commit, output = Path(argv[4]), Path(argv[5]), argv[6], Path(argv[7])
    require(all(re.fullmatch(r"[0-9a-f]{40}", value) is not None for value in (commit, public_commit))
            and re.fullmatch(r"[0-9a-f]{64}", digest) is not None, "preconditions")
    repository = Path(__file__).resolve().parents[1]
    for directory in (attempt, public):
        require(directory.is_absolute() and directory.is_dir() and not directory.is_symlink()
                and directory.resolve(strict=True) == directory, "preconditions")
    require(output.is_absolute() and not output.exists() and not output.is_symlink(), "preconditions")
    require(output.parent.is_dir() and output.parent.resolve(strict=True) == output.parent, "preconditions")
    places = (repository, attempt, public, output)
    require(not any(first.is_relative_to(second) for i, first in enumerate(places)
                    for j, second in enumerate(places) if i != j), "preconditions")
    require(not manifest_file.resolve().is_relative_to(repository), "preconditions")
    manifest = manifest_file.read_bytes()
    require(sha256(manifest) == digest, "manifest-mismatch")
    output.mkdir(mode=0o700)
    return commit, manifest, attempt, public, public_commit, output


def main(argv: list[str]) -> int:
    if len(argv) != 8:
        sys.stderr.write("usage: first-ga-release-provenance.py <approved-commit> <manifest-file> <manifest-sha256> "
                         "<accepted-attempt-directory> <public-repository> <public-commit> <new-output-directory>\n")
        return 2
    lines = [EVIDENCE_SCHEMA]

    def emit(line: str) -> None:
        lines.append(line)
        sys.stdout.write(line + "\n")
        sys.stdout.flush()

    sys.stdout.write(EVIDENCE_SCHEMA + "\n")
    owner = None
    output = None
    try:
        commit, manifest, attempt, public, public_commit, output = preconditions(argv)
        owner = Owner(commit, manifest, attempt, public, public_commit, output, emit)
        owner.bind()
        emit("result complete")
        code = 0
    except Fail as failure:
        emit(f"result failed step={owner.step if owner else 'preconditions'} category={failure.category}")
        code = 1
    except BaseException:  # never print input-bearing details
        emit(f"result failed step={owner.step if owner else 'preconditions'} category=tool-error")
        code = 1
    try:
        if output is not None and output.is_dir():
            (output / "evidence.txt").write_text("\n".join(lines) + "\n", encoding="ascii")
    except Exception:  # never print input-bearing details; stdout already holds the evidence
        code = 1
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv))

#!/usr/bin/env python3
r"""Issue #325 owner: D028 isolated two-stage qualification over the merged #323, #324 and #339 owners.

Run from the root of a clean clone of the approved commit that lies outside the
user home, inside the dedicated D033 qualification distribution:

    python3 -I -B scripts/first-ga-release-stage-qualification.py \
        <approved-commit> <manifest-file> <manifest-sha256> <new-attempt-directory>

The new attempt directory must be canonical and outside the clone. For the
#325 qualification the manifest is the full tracked tree of the commit, for
example:

    git ls-tree -r -z --full-tree <commit> | python3 -I -c 'import sys
    rows = sorted(r.split(b"\t", 1)[::-1] for r in sys.stdin.buffer.read().split(b"\0")[:-1])
    sys.stdout.buffer.write(b"fixtureguard.release.export-manifest.v1\n" + b"".join(
        m.split(b" ")[0] + b"\t" + p.hex().encode() + b"\n" for p, m in rows))'

As one D030 attempt, the owner:
1. lets the #324 lifecycle revalidate the commit and manifest and create two
   fresh roots;
2. for each stage separately, constructs a fresh #323 export, writes it through
   its own descriptor bound to the lifecycle root, reads it back and verifies
   the values read from disk with the #323 verifier;
3. checks each stage's completeness: no tracked path omitted, the pinned
   Apache-2.0 LICENSE, the committed notice classification, the required build
   inputs and documentation;
4. builds each stage with the merged #339 owner run from that stage, requiring
   its exact complete pinned evidence, with private-metadata and content
   re-reads before and after;
5. compares the two built stages;
6. checks that every step passed, runs the expected-red controls in fresh
   directories, and only then hands the evidence to the lifecycle for accepted
   custody.

Any failure abandons the attempt. Nothing is deleted. It prints deterministic
evidence holding outcomes, counts and digests only. Exit 0 means every step
passed; it is never by itself a qualified D033 result, which also needs the
Human START/END record checks, review of the exact candidate and the other
retained gates.
"""

from __future__ import annotations

import hashlib
import importlib.util
import os
import re
import stat
import subprocess
import sys
from pathlib import Path

sys.dont_write_bytecode = True  # the approved clone must stay clean for the #323 source-state checks

EVIDENCE_SCHEMA = "fixtureguard.first-ga.release-stage-qualification.evidence.v1"
MANIFEST_IDENTITY = b"fixtureguard.release.export-manifest.v1\n"
TREE_IDENTITY = b"fixtureguard.release.export-tree.v1\n"
ONE_HOUR = 3600
DIRECTORY = os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW | os.O_CLOEXEC

BUILD_OWNER = b"scripts/first-ga-java-maven-prerequisites.py"
BUILD_MANIFEST = b"scripts/first-ga-java-maven-prerequisites.json"
SARIF_SCHEMA = b"fixtureguard-core/src/test/resources/sarif/sarif-schema-2.1.0.json.gz"
SARIF_NOTICE = b"fixtureguard-core/src/test/resources/sarif/PROVENANCE.md"
# Exact committed bytes. LICENSE is the Apache License 2.0 text.
PINNED = {
    b"LICENSE": "c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4",
    SARIF_SCHEMA: "59350101c3de475885ba75170de3e36468d03192ddfd776a232352e572658317",
    SARIF_NOTICE: "db31454be3737a0367f44bd0dd1b98ccaac13635a2852ced5bd5d7c170100730",
    BUILD_OWNER: "24304438142bf6502ebe3bb3cfe4ac9c3c1fd41b5e57b4ff04d6df349af236a0",
    BUILD_MANIFEST: "199df0311ee383885fef00b05e1e714759ce89120b3d1d64526b8a0243530c4d",
}
# The #339 owner's complete evidence is deterministic: it holds only pinned public values.
BUILD_EVIDENCE_SHA256 = "f4708723ee721017cab008eb669f9f7592a3f2b0dc7a39d0a65dc02b7503fe52"
BUILD_EVIDENCE_LINES = 32
ASF_HEADER = (
    "Licensed to the Apache Software Foundation (ASF) under one",
    "or more contributor license agreements.  See the NOTICE file",
    "distributed with this work for additional information",
    "regarding copyright ownership.  The ASF licenses this file",
    "to you under the Apache License, Version 2.0 (the",
    "\"License\"); you may not use this file except in compliance",
    "with the License.  You may obtain a copy of the License at",
    "",
    "   http://www.apache.org/licenses/LICENSE-2.0",
    "",
    "Unless required by applicable law or agreed to in writing,",
    "software distributed under the License is distributed on an",
    "\"AS IS\" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY",
    "KIND, either express or implied.  See the License for the",
    "specific language governing permissions and limitations",
    "under the License.",
)
NOTICE_HEADERS = {b"mvnw": "#", b"mvnw.cmd": "@REM"}
NOTICES = frozenset(NOTICE_HEADERS) | {SARIF_SCHEMA, SARIF_NOTICE}
REQUIRED = (b"LICENSE", b"README.md", b"mvnw", b"mvnw.cmd", SARIF_SCHEMA, SARIF_NOTICE, b"pom.xml",
            b".mvn/wrapper/maven-wrapper.properties", BUILD_OWNER, BUILD_MANIFEST)
CONTROL_SOURCE_PREFIX = b"fixtureguard-core/src/main/java/"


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


def classify(path: bytes) -> str:
    """The committed completeness classes, in precedence order."""
    if path == b"LICENSE":
        return "license"
    if path in NOTICES:
        return "notice"
    if path.rsplit(b"/", 1)[-1] == b"pom.xml" or path.startswith(b".mvn/") or path in (BUILD_OWNER, BUILD_MANIFEST):
        return "build-input"
    if path.startswith(b"docs/") or (b"/" not in path and path.endswith(b".md")):
        return "documentation"
    return "source"


def asf_header(prefix: str) -> bytes:
    return "".join(prefix + (" " + line if line else "") + "\n" for line in ASF_HEADER).encode("ascii")


def manifest_bytes(entries: list[tuple[str, bytes]]) -> bytes:
    return MANIFEST_IDENTITY + b"".join(mode.encode() + b"\t" + path.hex().encode() + b"\n" for mode, path in entries)


def tree_bytes(files: tuple) -> bytes:
    return TREE_IDENTITY + b"".join(
        mode.encode() + b"\t" + path.hex().encode() + b"\t" + str(len(content)).encode() + b"\t"
        + sha256(content).encode() + b"\n" for mode, path, content in files)


def git(repository: Path, *arguments: str) -> bytes:
    environment = {key: value for key, value in os.environ.items() if not key.startswith("GIT_")}
    environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull, GIT_NO_REPLACE_OBJECTS="1",
                       GIT_NO_LAZY_FETCH="1", GIT_TERMINAL_PROMPT="0", GIT_OPTIONAL_LOCKS="0", LC_ALL="C")
    try:
        result = subprocess.run(["git", "--no-replace-objects", "-C", os.fspath(repository), *arguments],
                                env=environment, stdin=subprocess.DEVNULL, capture_output=True, timeout=60)
    except (OSError, subprocess.SubprocessError):
        raise Fail("source-unavailable") from None
    require(result.returncode == 0, "source-unavailable")
    return result.stdout


def load(filename: str):
    location = Path(__file__).resolve().with_name(filename)
    specification = importlib.util.spec_from_file_location(filename[:-3].replace("-", "_"), location)
    module = importlib.util.module_from_spec(specification)
    specification.loader.exec_module(module)
    return module


# ----------------------------------------------------------------------------- stage I/O through descriptors


def write_stage(root: int, files: tuple) -> None:
    """Create every file below `root` without following any link; each must be new."""
    for mode, path, content in files:
        parts = path.split(b"/")
        opened = []
        try:
            current = root
            for part in parts[:-1]:
                try:
                    os.mkdir(part, 0o755, dir_fd=current)
                except FileExistsError:
                    pass
                current = os.open(part, DIRECTORY, dir_fd=current)
                opened.append(current)
            handle = os.open(parts[-1], os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW | os.O_CLOEXEC,
                             0o600, dir_fd=current)
            try:
                view = memoryview(content)
                while view:
                    view = view[os.write(handle, view):]
                os.fchmod(handle, 0o755 if mode == "100755" else 0o644)
            finally:
                os.close(handle)
        finally:
            for descriptor in reversed(opened):
                os.close(descriptor)


def names(directory: int) -> list[bytes]:
    return sorted(os.fsencode(name) for name in os.listdir(directory))


def scan_private_metadata(directory: int) -> None:
    """Reject any Git metadata entry anywhere in the stage, before anything else is judged."""
    entries = names(directory)
    require(b".git" not in entries, "private-metadata")
    for name in entries:
        if stat.S_ISDIR(os.stat(name, dir_fd=directory, follow_symlinks=False).st_mode):
            child = os.open(name, DIRECTORY, dir_fd=directory)
            try:
                scan_private_metadata(child)
            finally:
                os.close(child)


def read_stage(root: int) -> tuple:
    """Return the complete stage content as sorted (mode, path, bytes), failing on anything else."""
    scan_private_metadata(root)
    files = []

    def walk(directory: int, prefix: bytes) -> int:
        count = 0
        for name in names(directory):
            path = prefix + name
            named = os.stat(name, dir_fd=directory, follow_symlinks=False)
            if stat.S_ISDIR(named.st_mode):
                child = os.open(name, DIRECTORY, dir_fd=directory)
                try:
                    opened = os.fstat(child)
                    require((opened.st_dev, opened.st_ino) == (named.st_dev, named.st_ino), "stage-changed")
                    below = walk(child, path + b"/")
                finally:
                    os.close(child)
                require(below > 0, "stage-extra-entry")
                count += below
            elif stat.S_ISREG(named.st_mode):
                permissions = stat.S_IMODE(named.st_mode)
                require(permissions in (0o644, 0o755), "stage-mode")
                handle = os.open(name, os.O_RDONLY | os.O_NOFOLLOW | os.O_CLOEXEC, dir_fd=directory)
                try:
                    opened = os.fstat(handle)
                    require((opened.st_dev, opened.st_ino) == (named.st_dev, named.st_ino)
                            and stat.S_ISREG(opened.st_mode), "stage-changed")
                    chunks = []
                    while chunk := os.read(handle, 1 << 20):
                        chunks.append(chunk)
                    content = b"".join(chunks)
                    require(len(content) == os.fstat(handle).st_size, "stage-changed")
                finally:
                    os.close(handle)
                files.append(("100755" if permissions == 0o755 else "100644", path, content))
                count += 1
            else:
                raise Fail("stage-entry-type")
        return count

    walk(root, b"")
    return tuple(sorted(files, key=lambda file: file[1]))


def stages_equal(first: tuple, second: tuple) -> None:
    """The equality owner: complete inventories, modes, bytes and canonical trees."""
    require(first == second and tree_bytes(first) == tree_bytes(second), "stages-unequal")


def run_build_owner(stage: Path, work: Path) -> tuple[int, bytes, bytes]:
    """Run the merged #339 owner from the stage root, exactly as its usage states."""
    try:
        result = subprocess.run(["/usr/bin/python3", "-I", BUILD_OWNER.decode(), os.fspath(work)], cwd=stage,
                                stdin=subprocess.DEVNULL, capture_output=True, timeout=ONE_HOUR)
    except (OSError, subprocess.SubprocessError):
        raise Fail("build-failed") from None
    return result.returncode, result.stdout, result.stderr


# ----------------------------------------------------------------------------- attempt


class Stage:
    def __init__(self, label: str, path: Path, descriptor: int, identity: tuple[int, int]):
        self.label, self.path, self.descriptor, self.identity = label, path, descriptor, identity
        self.export = None
        self.files = None
        self.build = None
        self.done = set()


class Attempt:
    """One D030 attempt: two lifecycle roots and every result derived from them."""

    def __init__(self, owner: "Owner", base: Path, manifest: bytes, digest: str):
        self.owner, self.base, self.manifest, self.digest = owner, base, manifest, digest
        self.handle = None
        self.stages: list[Stage] = []
        self.tokens = []
        self.passed: list[str] = []
        self.compared = False

    def _step(self, name: str, action) -> str | None:
        self.owner.step = name
        try:
            detail = action()
            if self.handle is not None:
                self.tokens.append(self.owner.call(self.owner.lifecycle.record_evidence, self.handle))
        except BaseException:
            self.abandon()
            raise
        self.passed.append(name)
        return detail

    def abandon(self) -> None:
        try:
            if self.handle is not None and self.owner.lifecycle.state(self.handle) == "active":
                self.owner.lifecycle.abandon_attempt(self.handle)
        except Exception:
            pass

    def _bound(self, stage: Stage) -> None:
        opened, named = os.fstat(stage.descriptor), stage.path.lstat()
        require(stat.S_ISDIR(opened.st_mode) and not stat.S_ISLNK(named.st_mode)
                and (opened.st_dev, opened.st_ino) == stage.identity == (named.st_dev, named.st_ino), "root-binding")
        self.owner.call(self.owner.lifecycle.roots_for, self.handle)

    def _stage(self, index: int, needs: str | None) -> Stage:
        require(self.handle is not None and index < len(self.stages), "sequence")
        stage = self.stages[index]
        require(needs is None or needs in stage.done, "sequence")
        return stage

    def begin(self, roots: tuple[Path, Path] | None = None) -> str | None:
        def action():
            first, second = roots or (self.base / "stage-a", self.base / "stage-b")
            lifecycle = self.owner.lifecycle
            self.handle = self.owner.call(lifecycle.begin_attempt, self.owner.repository, self.owner.commit,
                                          self.manifest, self.digest, first, second)
            for label, path in zip("ab", self.owner.call(lifecycle.roots_for, self.handle)):
                descriptor = os.open(path, DIRECTORY)
                opened = os.fstat(descriptor)
                self.stages.append(Stage(label, path, descriptor, (opened.st_dev, opened.st_ino)))
            require(len(self.stages) == 2 and self.stages[0].identity != self.stages[1].identity, "root-binding")
            for stage in self.stages:
                self._bound(stage)
        return self._step("begin", action)

    def export(self, index: int) -> str:
        stage = self._stage(index, None)

        def action():
            stage.export = self.owner.call(self.owner.exporter.construct_export, self.owner.repository,
                                           self.owner.commit, self.manifest, self.digest)
            stage.done.add("export")
            return f"tree-sha256={stage.export.tree_digest}"
        return self._step(f"export-{stage.label}", action)

    def populate(self, index: int) -> None:
        stage = self._stage(index, "export")

        def action():
            self._bound(stage)
            require(not names(stage.descriptor), "root-not-fresh")
            write_stage(stage.descriptor, stage.export.files)
            stage.done.add("populate")
        self._step(f"populate-{stage.label}", action)

    def verify(self, index: int) -> str:
        stage = self._stage(index, "populate")

        def action():
            self._bound(stage)
            files = read_stage(stage.descriptor)
            tree = tree_bytes(files)
            self.owner.call(self.owner.verifier.verify_export, self.owner.repository, self.owner.commit,
                            self.manifest, self.digest, source_commit=self.owner.commit, manifest=self.manifest,
                            files=files, tree=tree, manifest_digest=self.digest, tree_digest=sha256(tree))
            require(sha256(tree) == stage.export.tree_digest, "tree-mismatch")
            stage.files = files
            stage.done.add("verify")
            return f"files={len(files)} tree-sha256={sha256(tree)}"
        return self._step(f"verify-{stage.label}", action)

    def completeness(self, index: int) -> str:
        stage = self._stage(index, "verify")

        def action():
            content = {path: data for _, path, data in stage.files}
            tracked = [row.split(b"\t", 1)[1] for row in
                       git(self.owner.repository, "ls-tree", "-r", "-z", "--full-tree", self.owner.commit)
                       .split(b"\0")[:-1]]
            missing = sorted(set(tracked).union(REQUIRED).difference(content))
            if missing:
                raise Fail(f"incomplete-{classify(missing[0])}")
            require(set(content) <= set(tracked), "inventory-mismatch")
            require(sha256(content[b"LICENSE"]) == PINNED[b"LICENSE"], "license-mismatch")
            require(all(sha256(content[path]) == PINNED[path] for path in (SARIF_SCHEMA, SARIF_NOTICE)),
                    "notice-mismatch")
            require(all(asf_header(prefix) in content[path] for path, prefix in NOTICE_HEADERS.items()),
                    "notice-mismatch")
            stage.done.add("completeness")
            classes = {}
            for path in content:
                classes[classify(path)] = classes.get(classify(path), 0) + 1
            return " ".join(f"{name}={classes.get(name, 0)}"
                            for name in ("license", "notice", "build-input", "documentation", "source"))
        return self._step(f"completeness-{stage.label}", action)

    def _recheck(self, stage: Stage) -> None:
        self._bound(stage)
        require(read_stage(stage.descriptor) == stage.files, "stage-changed")
        self._bound(stage)

    def prebuild(self, index: int) -> None:
        stage = self._stage(index, "completeness")

        def action():
            self._recheck(stage)
            content = {path: data for _, path, data in stage.files}
            require(all(sha256(content[path]) == PINNED[path] for path in (BUILD_OWNER, BUILD_MANIFEST)),
                    "build-owner-mismatch")
            stage.done.add("prebuild")
        self._step(f"prebuild-{stage.label}", action)

    def build(self, index: int) -> str:
        stage = self._stage(index, "prebuild")

        def action():
            work = self.base / f"work-{stage.label}"
            stage.build = run_build_owner(stage.path, work)
            code, out, err = stage.build
            evidence = work / "evidence.txt"
            require(code == 0 and not err and sha256(out) == BUILD_EVIDENCE_SHA256
                    and out.count(b"\n") == BUILD_EVIDENCE_LINES
                    and evidence.is_file() and evidence.read_bytes() == out, "build-failed")
            self._recheck(stage)
            stage.done.add("build")
            return f"evidence-sha256={sha256(out)}"
        return self._step(f"build-{stage.label}", action)

    def equality(self) -> str:
        def action():
            require(self.handle is not None and len(self.stages) == 2
                    and all("build" in stage.done for stage in self.stages), "comparison-misuse")
            first, second = self.stages
            for stage in self.stages:
                self._recheck(stage)
            require(first.identity != second.identity, "stages-unequal")
            stages_equal(first.files, second.files)
            require(first.export.tree_digest == second.export.tree_digest == sha256(tree_bytes(first.files)),
                    "stages-unequal")
            self.compared = True
            return f"tree-sha256={sha256(tree_bytes(first.files))}"
        return self._step("equality", action)

    def final_check(self) -> None:
        steps = ("export", "populate", "verify", "completeness", "prebuild", "build")

        def action():
            require(self.handle is not None and len(self.stages) == 2 and self.compared
                    and all(set(steps) <= stage.done for stage in self.stages), "acceptance-incomplete")
            for stage in self.stages:
                self._recheck(stage)
        self._step("final-check", action)

    def accept(self) -> str:
        self.owner.step = "accept"
        try:
            require(self.passed[-1:] == ["final-check"], "acceptance-incomplete")
            for stage in self.stages:  # the controls ran after the final check
                self._recheck(stage)
            self.owner.call(self.owner.lifecycle.accept_attempt, self.handle, tuple(self.tokens))
            state = self.owner.lifecycle.state(self.handle)
            require(state == "accepted-custody", "acceptance-incomplete")
        except BaseException:
            self.abandon()
            raise
        return f"state={state} evidence={len(self.tokens)}"


# ----------------------------------------------------------------------------- owner


class Owner:
    def __init__(self, commit: str, manifest: bytes, digest: str, attempt: Path, emit):
        self.repository = Path(__file__).resolve().parents[1]
        self.commit, self.manifest, self.digest, self.attempt, self.emit = commit, manifest, digest, attempt, emit
        self.step = "start"
        self.exporter = load("first-ga-release-source-export.py")
        self.verifier = load("first-ga-release-source-verify.py")
        lifecycle = load("first-ga-release-staging-attempt.py")
        self.lifecycle = lifecycle.StagingAttemptLifecycle()
        self.rejections = (self.exporter.ExportRejected, self.verifier.VerificationRejected,
                           lifecycle.StagingAttemptRejected)

    def call(self, function, *arguments, **keywords):
        """Pass a merged owner's fixed public category through unchanged."""
        try:
            return function(*arguments, **keywords)
        except self.rejections as error:
            category = error.args[0] if len(error.args) == 1 and isinstance(error.args[0], str) else ""
            raise Fail(category if re.fullmatch(r"[a-z][a-z-]{0,40}", category) else "tool-error") from None

    def qualify(self) -> None:
        emit = self.emit
        here = Path(__file__).resolve()
        emit(f"owner-sha256 {sha256(here.read_bytes())}")
        for name in ("source-export", "source-verify", "staging-attempt"):
            emit(f"dependency-sha256 {name} {sha256(here.with_name(f'first-ga-release-{name}.py').read_bytes())}")
        entries = self.manifest.count(b"\n") - 1
        emit(f"approved-commit {self.commit}")
        emit(f"manifest-sha256 {self.digest} entries={entries}")

        positive = Attempt(self, self.attempt / "positive", self.manifest, self.digest)
        positive.base.mkdir(mode=0o700)

        def record(name: str, detail: str | None) -> None:
            emit(f"step {name} pass" + (f" {detail}" if detail else ""))

        try:
            self.positive_flow(positive, record)
        except BaseException:
            positive.abandon()  # D030: any failure, including a failed control, abandons the whole attempt
            raise

    def positive_flow(self, positive: Attempt, record) -> None:
        record("begin", positive.begin())
        for index in (0, 1):
            record(f"export-{'ab'[index]}", positive.export(index))
            positive.populate(index)
            record(f"populate-{'ab'[index]}", None)
            record(f"verify-{'ab'[index]}", positive.verify(index))
        for index in (0, 1):
            record(f"completeness-{'ab'[index]}", positive.completeness(index))
        for index in (0, 1):
            positive.prebuild(index)
            record(f"prebuild-{'ab'[index]}", None)
            record(f"build-{'ab'[index]}", positive.build(index))
        record("equality", positive.equality())
        positive.final_check()
        record("final-check", None)

        self.step = "controls"
        record("controls", f"count={self.controls(positive)}")

        record("accept", positive.accept())

    # ------------------------------------------------------------------------- expected-red controls

    def controls(self, positive: Attempt) -> int:
        root = self.attempt / "controls"
        root.mkdir(mode=0o700)
        entries = self.exporter.parse_manifest(self.manifest)
        lines = []

        def attempt(name: str, manifest: bytes | None = None) -> Attempt:
            base = root / name
            base.mkdir(mode=0o700)
            manifest = manifest or self.manifest
            return Attempt(self, base, manifest, sha256(manifest))

        def omitting(path: bytes) -> bytes:
            require(any(entry[1] == path for entry in entries), "control-setup")
            return manifest_bytes([entry for entry in entries if entry[1] != path])

        def through(subject: Attempt, last: str, index: int = 0) -> None:
            """Run one stage of `subject` through the positive steps up to and including `last`."""
            order = ["export", "populate", "verify", "completeness", "prebuild"]
            if index == 0:
                subject.begin()
            for step in order[:order.index(last) + 1]:
                getattr(subject, step)(index)

        def expect(name: str, owner: str, category: str, subject: Attempt | None, passed: list[str], actions,
                   check=None) -> None:
            """Pass only if the intended step fails with the intended category after exactly the expected
            earlier steps passed, and the extra discriminator, when given, holds."""
            try:
                actions()
                ok = False
            except Fail as failure:
                ok = (self.step == owner and failure.category == category
                      and (subject.passed if subject else []) == passed and (check is None or check()))
            lines.append(name)
            self.emit(f"control {name} {'expected-red' if ok else 'WRONG'} owner={owner} category={category}")
            self.step = "controls"
            require(ok, "control-" + name.split("-", 1)[0])

        verified = ["begin", "export-a", "populate-a", "verify-a"]
        complete = verified + ["completeness-a"]

        # K1-K5: one manifest omission each, rejected by the completeness owner.
        source = next(path for _, path in entries
                      if path.startswith(CONTROL_SOURCE_PREFIX) and path.endswith(b".java"))
        for name, path, category in (("K1-incomplete-source", source, "incomplete-source"),
                                     ("K2-missing-license", b"LICENSE", "incomplete-license"),
                                     ("K3-missing-notice", b"mvnw", "incomplete-notice"),
                                     ("K4-missing-build-input", b"pom.xml", "incomplete-build-input"),
                                     ("K5-missing-documentation", b"README.md", "incomplete-documentation")):
            subject = attempt(name, omitting(path))

            def actions(subject=subject):
                through(subject, "verify")
                subject.completeness(0)

            expect(name, "completeness-a", category, subject, verified, actions)

        # K6: a failed clean build. One source file is broken after the pre-build checks; the #339 owner must
        # stop at its cold build with the compiler naming that file. Paired with the passing stage-a build.
        subject = attempt("K6-failed-clean-build")
        expected = b"".join(positive.stages[0].build[1].splitlines(keepends=True)[:8]) \
            + b"result failed step=cold-build category=cold-build\n"

        def actions():
            through(subject, "prebuild")
            handle = os.open(subject.stages[0].path / os.fsdecode(source), os.O_WRONLY | os.O_APPEND | os.O_NOFOLLOW)
            try:
                os.write(handle, b"\n#fixtureguard-control-broken-source\n")
            finally:
                os.close(handle)
            subject.build(0)

        def compiler_named() -> bool:
            code, out, err = subject.stages[0].build
            log = subject.base / "work-a" / "logs" / "cold-build.log"
            marker = b"[ERROR] /fg/src/" + source + b":["
            return (code == 1 and out == expected and not err and log.is_file()
                    and any(line.startswith(marker) for line in log.read_bytes().splitlines()))

        expect("K6-failed-clean-build", "build-a", "build-failed", subject, complete + ["prebuild-a"], actions,
               compiler_named)

        # K7: Git metadata of the private repository in the build input, rejected before the owner runs.
        subject = attempt("K7-private-metadata")

        def actions():
            through(subject, "completeness")
            handle = os.open(".git", os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW, 0o644,
                             dir_fd=subject.stages[0].descriptor)
            try:
                os.write(handle, b"gitdir: " + os.fsencode(self.repository / ".git") + b"\n")
            finally:
                os.close(handle)
            subject.prebuild(0)

        expect("K7-private-metadata", "prebuild-a", "private-metadata", subject, complete, actions,
               lambda: subject.stages[0].build is None and not (subject.base / "work-a").exists())

        # K8: a root that already exists with content (target state) is not fresh.
        subject = attempt("K8-non-fresh-root")
        (subject.base / "stage-a").mkdir(mode=0o700)
        (subject.base / "stage-a" / "fixtureguard-control-target.txt").write_bytes(b"target\n")
        expect("K8-non-fresh-root", "begin", "root-not-fresh", subject, [], subject.begin,
               lambda: subject.handle is None)

        # K9: an extra file in a populated stage, rejected by the verifier of the values read from disk.
        subject = attempt("K9-extra-file")

        def actions():
            through(subject, "populate")
            handle = os.open("fixtureguard-control-extra.txt", os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW,
                             0o644, dir_fd=subject.stages[0].descriptor)
            try:
                os.fchmod(handle, 0o644)
                os.write(handle, b"extra\n")
            finally:
                os.close(handle)
            subject.verify(0)

        expect("K9-extra-file", "verify-a", "inventory-mismatch", subject, verified[:-1], actions)

        # K10: unequal stages. A fresh copy of the built stage-a content with one byte changed, read back through
        # its own descriptor, is rejected by the equality owner that accepted stage-a against stage-b.
        copy = root / "K10-unequal-stages"
        copy.mkdir(mode=0o700)
        changed = list(positive.stages[0].files)
        index = next(i for i, file in enumerate(changed) if file[2])
        mode, path, content = changed[index]
        changed[index] = (mode, path, bytes([content[0] ^ 0x01]) + content[1:])
        descriptor = os.open(copy, DIRECTORY)
        try:
            write_stage(descriptor, tuple(changed))
            other = read_stage(descriptor)
        finally:
            os.close(descriptor)

        def actions():
            self.step = "equality"
            stages_equal(positive.stages[0].files, other)

        expect("K10-unequal-stages", "equality", "stages-unequal", None, [], actions)

        # K11-K12: comparison misuse. Equality before the builds, and acceptance without the builds.
        both = complete + ["export-b", "populate-b", "verify-b", "completeness-b"]
        for name, owner, category, method in (("K11-equality-before-builds", "equality", "comparison-misuse",
                                               "equality"),
                                              ("K12-acceptance-without-builds", "final-check",
                                               "acceptance-incomplete", "final_check")):
            subject = attempt(name)

            def actions(subject=subject, method=method):
                through(subject, "completeness", 0)
                through(subject, "completeness", 1)
                getattr(subject, method)()

            expect(name, owner, category, subject, both, actions,
                   lambda subject=subject: self.lifecycle.state(subject.handle) == "abandoned")
        return len(lines)


# ----------------------------------------------------------------------------- main


def preconditions(argv: list[str]) -> tuple[str, bytes, str, Path]:
    require(sys.version_info >= (3, 10) and sys.flags.isolated, "preconditions")
    commit, manifest_file, digest, attempt = argv[1], Path(argv[2]), argv[3], Path(argv[4])
    require(re.fullmatch(r"[0-9a-f]{40}", commit) is not None and re.fullmatch(r"[0-9a-f]{64}", digest) is not None,
            "preconditions")
    repository = Path(__file__).resolve().parents[1]
    require(not repository.is_relative_to(Path.home().resolve()), "preconditions")
    # Every host path the #339 sandboxes bind lies under /usr or /etc; the clone must be in none of them.
    require(not any(repository.is_relative_to(system) for system in (Path("/usr"), Path("/etc"))), "preconditions")
    for key in git(repository, "config", "--local", "--name-only", "--list").decode("utf-8", "replace").split():
        require(not key.lower().startswith(("credential", "http.", "url.")) and "extraheader" not in key.lower(),
                "clone-credentials")
    require(attempt.is_absolute() and not attempt.exists() and not attempt.is_symlink(), "preconditions")
    require(attempt.parent.is_dir() and attempt.parent.resolve(strict=True) == attempt.parent, "preconditions")
    require(not attempt.is_relative_to(repository) and not repository.is_relative_to(attempt), "preconditions")
    require(not manifest_file.resolve().is_relative_to(repository), "preconditions")
    require(Path("/usr/bin/python3").is_file(), "preconditions")
    manifest = manifest_file.read_bytes()
    require(sha256(manifest) == digest, "manifest-mismatch")
    attempt.mkdir(mode=0o700)
    return commit, manifest, digest, attempt


def main(argv: list[str]) -> int:
    if len(argv) != 5:
        sys.stderr.write("usage: first-ga-release-stage-qualification.py "
                         "<approved-commit> <manifest-file> <manifest-sha256> <new-attempt-directory>\n")
        return 2
    lines = [EVIDENCE_SCHEMA]

    def emit(line: str) -> None:
        lines.append(line)
        sys.stdout.write(line + "\n")
        sys.stdout.flush()

    sys.stdout.write(EVIDENCE_SCHEMA + "\n")
    owner = None
    attempt = None
    try:
        commit, manifest, digest, attempt = preconditions(argv)
        owner = Owner(commit, manifest, digest, attempt, emit)
        owner.qualify()
        emit("result complete")
        code = 0
    except Fail as failure:
        emit(f"result failed step={owner.step if owner else 'preconditions'} category={failure.category}")
        code = 1
    except BaseException:  # never print input-bearing details
        emit(f"result failed step={owner.step if owner else 'preconditions'} category=tool-error")
        code = 1
    try:
        if attempt is not None and attempt.is_dir():
            (attempt / "evidence.txt").write_text("\n".join(lines) + "\n", encoding="ascii")
    except Exception:  # never print input-bearing details; stdout already holds the evidence
        code = 1
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv))

#!/usr/bin/env bash
set -euo pipefail
script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
python3 - "$script_dir" <<'PY'
"""Sole qualification-ledger producer for the bounded D030 lifecycle owner."""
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
LEDGER_IDENTITY = "fixtureguard.release-staging-attempt.tests.v1"
CASES = (
    ("positive", "fresh-pair-owned"),
    ("positive", "lifecycle-local-evidence"),
    ("positive", "abandonment-permanent"),
    ("positive", "replacement-revalidation-before-roots"),
    ("positive", "accepted-evidence-custody"),
    ("positive", "no-cleanup-surface"),
    ("expected-red", "reused-root"),
    ("expected-red", "overlapping-roots"),
    ("expected-red", "inherited-root"),
    ("expected-red", "rehabilitated-root"),
    ("expected-red", "stale-root-identity"),
    ("expected-red", "partially-retained-evidence"),
    ("expected-red", "cleanup-confused-state"),
    ("expected-red", "mixed-attempt-evidence"),
    ("expected-red", "interrupted-root-creation"),
    ("expected-red", "input-revalidation-before-roots"),
    ("expected-red", "replacement-before-abandonment"),
    ("expected-red", "abandoned-evidence-reuse"),
    ("expected-red", "wrong-green-unrelated-category"),
)


def require(condition):
    if not condition:
        raise AssertionError("qualification-failure")


def module(filename, name):
    specification = importlib.util.spec_from_file_location(name, SCRIPTS / filename)
    value = importlib.util.module_from_spec(specification)
    sys.modules[name] = value
    specification.loader.exec_module(value)
    return value


try:
    lifecycle = module(
        "first-ga-release-staging-attempt.py",
        "fixtureguard_release_staging_attempt")
except Exception:
    sys.stderr.write(LEDGER_IDENTITY + " error=qualification-failure\n")
    sys.exit(1)

records = []


def done(kind, name):
    records.append((kind, name))
    require(records == list(CASES[:len(records)]))


def is_red(action, category):
    try:
        action()
    except lifecycle.StagingAttemptRejected as error:
        return (str(error) == category and error.__cause__ is None
                and error.__context__ is None)
    except Exception:
        return False
    return False


def red(action, category):
    require(is_red(action, category))


class Source:
    def __enter__(self):
        self.temporary = tempfile.TemporaryDirectory(
            prefix="fixtureguard-release-staging-source-test-")
        self.root = Path(self.temporary.name) / "repository"
        self.root.mkdir()
        self.environment = {
            key: value for key, value in os.environ.items()
            if not key.startswith("GIT_")
        }
        self.environment.update(
            GIT_CONFIG_NOSYSTEM="1",
            GIT_CONFIG_GLOBAL=os.devnull,
            GIT_AUTHOR_NAME="Synthetic",
            GIT_COMMITTER_NAME="Synthetic",
            GIT_AUTHOR_EMAIL="synthetic@example.invalid",
            GIT_COMMITTER_EMAIL="synthetic@example.invalid",
            GIT_AUTHOR_DATE="2026-01-01T00:00:00Z",
            GIT_COMMITTER_DATE="2026-01-01T00:00:00Z",
        )
        self.git("init", "--quiet", "--initial-branch=main")
        self.git("config", "remote.origin.url",
                 "https://github.com/AlloysP/fixtureguard.git")
        self.root.joinpath("LICENSE").write_bytes(b"Synthetic public license.\n")
        self.root.joinpath("pom.xml").write_bytes(b"<project/>\n")
        self.git("add", "--", "LICENSE", "pom.xml")
        self.git("commit", "--quiet", "--no-gpg-sign", "-m",
                 "Synthetic approved source")
        self.commit = self.git("rev-parse", "HEAD").decode().strip()
        self.manifest = (
            b"fixtureguard.release.export-manifest.v1\n"
            b"100644\t4c4943454e5345\n"
            b"100644\t706f6d2e786d6c\n"
        )
        self.digest = hashlib.sha256(self.manifest).hexdigest()
        return self

    def git(self, *arguments):
        result = subprocess.run(
            ["git", "-c", "core.hooksPath=" + os.devnull,
             "-C", str(self.root), *arguments],
            env=self.environment, stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE, stderr=subprocess.PIPE,
            check=False, timeout=30)
        require(result.returncode == 0)
        return result.stdout

    def begin(self, owner, roots):
        return owner.begin_attempt(
            self.root, self.commit, self.manifest, self.digest,
            roots[0], roots[1])

    def replace(self, owner, prior, roots):
        return owner.replace_attempt(
            prior, self.root, self.commit, self.manifest, self.digest,
            roots[0], roots[1])

    def __exit__(self, *_):
        self.temporary.cleanup()


def pair(home, name):
    return home / (name + "-a"), home / (name + "-b")


def valid_control(source, home, name):
    owner = lifecycle.StagingAttemptLifecycle()
    handle = source.begin(owner, pair(home, name))
    require(len(owner.roots_for(handle)) == 2)
    return owner, handle


def qualification():
    with Source() as source, tempfile.TemporaryDirectory(
            prefix="fixtureguard-release-staging-attempt-test-") as directory:
        home = Path(directory)

        owner, attempt = valid_control(source, home, "positive")
        roots = owner.roots_for(attempt)
        require(roots == pair(home, "positive"))
        require(all(root.is_dir() and not any(root.iterdir()) for root in roots))
        done("positive", "fresh-pair-owned")

        first_evidence = owner.record_evidence(attempt)
        second_evidence = owner.record_evidence(attempt)
        require(first_evidence is not second_evidence)
        require(owner.state(attempt) == "active")
        done("positive", "lifecycle-local-evidence")

        abandoned_owner, abandoned = valid_control(source, home, "abandoned")
        abandoned_evidence = abandoned_owner.record_evidence(abandoned)
        abandoned_owner.abandon_attempt(abandoned)
        require(abandoned_owner.state(abandoned) == "abandoned")
        red(lambda: abandoned_owner.accept_attempt(
            abandoned, (abandoned_evidence,)), "attempt-state")
        red(lambda: abandoned_owner.roots_for(abandoned), "attempt-state")
        done("positive", "abandonment-permanent")

        events = []
        real_revalidate = lifecycle._revalidate_inputs
        real_mkdir = lifecycle.os.mkdir

        def observed_revalidation(*arguments):
            events.append("revalidate")
            return real_revalidate(*arguments)

        def observed_mkdir(*arguments):
            events.append("mkdir")
            return real_mkdir(*arguments)

        with mock.patch.object(
                lifecycle, "_revalidate_inputs", side_effect=observed_revalidation), \
                mock.patch.object(lifecycle.os, "mkdir", side_effect=observed_mkdir):
            replacement = source.replace(
                abandoned_owner, abandoned, pair(home, "replacement"))
        require(events == ["revalidate", "mkdir", "mkdir"])
        replacement_evidence = abandoned_owner.record_evidence(replacement)
        require(replacement_evidence is not abandoned_evidence)
        done("positive", "replacement-revalidation-before-roots")

        owner.accept_attempt(attempt, (first_evidence, second_evidence))
        require(owner.state(attempt) == "accepted-custody")
        require(owner.custody_evidence(attempt) == (
            first_evidence, second_evidence))
        red(lambda: owner.abandon_attempt(attempt), "attempt-state")
        require(owner.custody_evidence(attempt) == (
            first_evidence, second_evidence))
        done("positive", "accepted-evidence-custody")

        production = (SCRIPTS / "first-ga-release-staging-attempt.py").read_text()
        require(all(token not in production for token in (
            ".rmdir(", ".unlink(", "rmtree(", "remove(", "cleanup(")))
        require(all(not hasattr(owner, name) for name in (
            "cleanup", "delete", "dispose", "release_custody")))
        done("positive", "no-cleanup-surface")

        reused_owner, reused_control = valid_control(source, home, "reused-control")
        reused_owner.abandon_attempt(reused_control)
        reused = home / "reused-existing"
        reused.mkdir()
        red(lambda: source.begin(
            reused_owner, (reused, home / "reused-fresh")), "root-not-fresh")
        done("expected-red", "reused-root")

        overlap_owner, overlap_control = valid_control(
            source, home, "overlap-control")
        overlap_owner.abandon_attempt(overlap_control)
        overlap = home / "overlap"
        red(lambda: source.begin(overlap_owner, (overlap, overlap)), "root-overlap")
        done("expected-red", "overlapping-roots")

        inherited_owner, inherited = valid_control(source, home, "inherited")
        inherited_roots = inherited_owner.roots_for(inherited)
        inherited_owner.abandon_attempt(inherited)
        red(lambda: source.begin(inherited_owner, (
            inherited_roots[0] / "child", home / "inherited-fresh")),
            "root-not-isolated")
        done("expected-red", "inherited-root")

        rehabilitated_owner, rehabilitated = valid_control(
            source, home, "rehabilitated")
        rehabilitated_roots = rehabilitated_owner.roots_for(rehabilitated)
        rehabilitated_owner.abandon_attempt(rehabilitated)
        for root in rehabilitated_roots:
            os.rmdir(root)
            os.mkdir(root)
        red(lambda: source.begin(
            rehabilitated_owner, rehabilitated_roots), "root-not-fresh")
        done("expected-red", "rehabilitated-root")

        stale_owner, stale = valid_control(source, home, "stale")
        stale_root = stale_owner.roots_for(stale)[0]
        os.rmdir(stale_root)
        os.mkdir(stale_root)
        red(lambda: stale_owner.record_evidence(stale), "root-state-changed")
        require(stale_owner.state(stale) == "abandoned")
        done("expected-red", "stale-root-identity")

        partial_owner, partial = valid_control(source, home, "partial")
        partial_one = partial_owner.record_evidence(partial)
        partial_owner.record_evidence(partial)
        red(lambda: partial_owner.accept_attempt(
            partial, (partial_one,)), "evidence-incomplete")
        require(partial_owner.state(partial) == "abandoned")
        done("expected-red", "partially-retained-evidence")

        cleanup_owner, cleanup = valid_control(source, home, "cleanup-confused")
        cleanup_evidence = cleanup_owner.record_evidence(cleanup)
        os.rmdir(cleanup_owner.roots_for(cleanup)[1])
        red(lambda: cleanup_owner.accept_attempt(
            cleanup, (cleanup_evidence,)), "root-state-changed")
        require(cleanup_owner.state(cleanup) == "abandoned")
        done("expected-red", "cleanup-confused-state")

        mixed_owner, mixed_prior = valid_control(source, home, "mixed-prior")
        prior_evidence = mixed_owner.record_evidence(mixed_prior)
        mixed_owner.abandon_attempt(mixed_prior)
        mixed_current = source.replace(
            mixed_owner, mixed_prior, pair(home, "mixed-current"))
        current_evidence = mixed_owner.record_evidence(mixed_current)
        red(lambda: mixed_owner.accept_attempt(
            mixed_current, (prior_evidence,)), "evidence-invalid")
        require(current_evidence is not prior_evidence)
        done("expected-red", "mixed-attempt-evidence")

        interrupted_owner = lifecycle.StagingAttemptLifecycle()
        interrupted_roots = pair(home, "interrupted")
        calls = 0

        def interrupt_second(path, mode):
            nonlocal calls
            calls += 1
            if calls == 2:
                raise InterruptedError
            return real_mkdir(path, mode)

        with mock.patch.object(lifecycle.os, "mkdir", side_effect=interrupt_second):
            red(lambda: source.begin(
                interrupted_owner, interrupted_roots), "root-creation-failed")
        red(lambda: source.begin(
            interrupted_owner, interrupted_roots), "root-not-fresh")
        done("expected-red", "interrupted-root-creation")

        revalidation_owner = lifecycle.StagingAttemptLifecycle()
        revalidation_roots = pair(home, "revalidation")
        red(lambda: revalidation_owner.begin_attempt(
            source.root, source.commit, source.manifest, "0" * 64,
            revalidation_roots[0], revalidation_roots[1]),
            "input-revalidation")
        require(not any(root.exists() for root in revalidation_roots))
        revalidated = source.begin(revalidation_owner, revalidation_roots)
        require(revalidation_owner.state(revalidated) == "active")
        done("expected-red", "input-revalidation-before-roots")

        early_owner, early = valid_control(source, home, "replacement-early")
        early_roots = pair(home, "replacement-forbidden")
        red(lambda: source.replace(
            early_owner, early, early_roots), "attempt-state")
        require(not any(root.exists() for root in early_roots))
        early_owner.abandon_attempt(early)
        done("expected-red", "replacement-before-abandonment")

        evidence_owner, evidence_attempt = valid_control(
            source, home, "evidence-abandoned")
        evidence_owner.record_evidence(evidence_attempt)
        evidence_owner.abandon_attempt(evidence_attempt)
        red(lambda: evidence_owner.record_evidence(
            evidence_attempt), "attempt-state")
        done("expected-red", "abandoned-evidence-reuse")

        wrong_green_owner, wrong_green_control = valid_control(
            source, home, "wrong-green-control")
        wrong_green_owner.abandon_attempt(wrong_green_control)
        wrong_green = home / "wrong-green"
        require(not is_red(lambda: source.begin(
            wrong_green_owner, (wrong_green, wrong_green)), "root-not-fresh"))
        red(lambda: source.begin(
            wrong_green_owner, (wrong_green, wrong_green)), "root-overlap")
        done("expected-red", "wrong-green-unrelated-category")

    require(records == list(CASES))
    return (LEDGER_IDENTITY + "\n" + "".join(
        kind + "\t" + name + "\tqualified\n" for kind, name in records)
    ).encode("ascii")


try:
    output = qualification()
except Exception:
    sys.stderr.write(LEDGER_IDENTITY + " error=qualification-failure\n")
    sys.exit(1)
sys.stdout.buffer.write(output)
PY

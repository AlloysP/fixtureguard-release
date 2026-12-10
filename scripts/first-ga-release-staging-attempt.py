#!/usr/bin/env python3
"""D030 staging-attempt lifecycle over the existing D028 identity primitives.

This component creates and owns fresh root pairs and opaque lifecycle evidence.
It neither populates a stage nor decides D028 completeness, build, or equality.
"""

import importlib.util
import os
from pathlib import Path
import stat


_CATEGORIES = frozenset((
    "attempt-state",
    "evidence-incomplete",
    "evidence-invalid",
    "input-revalidation",
    "root-creation-failed",
    "root-not-fresh",
    "root-not-isolated",
    "root-overlap",
    "root-state-changed",
    "tool-failure",
))


class StagingAttemptRejected(Exception):
    """A fixed lifecycle category; paths and input values never escape."""


class AttemptHandle:
    """Opaque capability for one lifecycle-owned staging attempt."""

    __slots__ = ("_owner", "_ordinal")

    def __init__(self, owner, ordinal):
        self._owner = owner
        self._ordinal = ordinal


class EvidenceHandle:
    """Opaque lifecycle-local evidence with no caller data or path content."""

    __slots__ = ("_owner", "_attempt", "_ordinal")

    def __init__(self, owner, attempt, ordinal):
        self._owner = owner
        self._attempt = attempt
        self._ordinal = ordinal


class _RootIdentity:
    """An open directory capability that prevents terminal identity reuse."""

    __slots__ = ("path", "descriptor", "device", "inode")

    def __init__(self, path, descriptor, device, inode):
        self.path = path
        self.descriptor = descriptor
        self.device = device
        self.inode = inode

    def __del__(self):
        descriptor = getattr(self, "descriptor", None)
        if descriptor is not None:
            try:
                os.close(descriptor)
            except OSError:
                pass
            self.descriptor = None


def _reject(category):
    if category not in _CATEGORIES:
        category = "tool-failure"
    raise StagingAttemptRejected(category) from None


def _load_dependency(filename, name):
    location = Path(__file__).with_name(filename)
    specification = importlib.util.spec_from_file_location(name, location)
    if specification is None or specification.loader is None:
        raise RuntimeError
    module = importlib.util.module_from_spec(specification)
    specification.loader.exec_module(module)
    return module


def _revalidate_inputs(repository, source_commit, manifest, manifest_digest):
    """Consume both merged #323 interfaces and retain none of their values."""
    failed = False
    try:
        exporter = _load_dependency(
            "first-ga-release-source-export.py", "fixtureguard_release_source_export")
        verifier = _load_dependency(
            "first-ga-release-source-verify.py", "fixtureguard_release_source_verify")
        value = exporter.construct_export(
            repository, source_commit, manifest, manifest_digest)
        verifier.verify_export(
            repository, source_commit, manifest, manifest_digest,
            **value._asdict())
    except Exception:
        failed = True
    if failed:
        _reject("input-revalidation")


def _nominated_root(value):
    if not isinstance(value, Path) or not value.is_absolute() or not value.name:
        _reject("root-not-isolated")
    unavailable = False
    try:
        parent = value.parent
        attributes = parent.lstat()
        resolved = parent.resolve(strict=True)
    except Exception:
        unavailable = True
    if unavailable:
        _reject("root-not-isolated")
    if (not stat.S_ISDIR(attributes.st_mode) or stat.S_ISLNK(attributes.st_mode)
            or resolved != parent or resolved / value.name != value):
        _reject("root-not-isolated")
    unavailable = False
    try:
        value.lstat()
    except FileNotFoundError:
        return value
    except Exception:
        unavailable = True
    if unavailable:
        _reject("root-not-fresh")
    _reject("root-not-fresh")


def _inside(candidate, container):
    try:
        candidate.relative_to(container)
        return True
    except ValueError:
        return False


def _created_root(path):
    descriptor = None
    unavailable = False
    try:
        flags = os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW | os.O_CLOEXEC
        descriptor = os.open(path, flags)
        opened_attributes = os.fstat(descriptor)
        named_attributes = path.lstat()
        with os.scandir(descriptor) as entries:
            empty = next(entries, None) is None
    except Exception:
        unavailable = True
    if unavailable or (
            not stat.S_ISDIR(opened_attributes.st_mode)
            or stat.S_ISLNK(named_attributes.st_mode)
            or opened_attributes.st_dev != named_attributes.st_dev
            or opened_attributes.st_ino != named_attributes.st_ino
            or not empty):
        if descriptor is not None:
            try:
                os.close(descriptor)
            except OSError:
                pass
        _reject("root-state-changed")
    return _RootIdentity(
        path, descriptor, opened_attributes.st_dev, opened_attributes.st_ino)


class StagingAttemptLifecycle:
    """Own D030 attempts, abandonment, replacement, and accepted custody."""

    def __init__(self):
        self._owner = object()
        self._next_attempt = 0
        self._attempts = {}
        self._used_roots = set()

    def _record(self, handle):
        if (type(handle) is not AttemptHandle or handle._owner is not self._owner
                or handle._ordinal not in self._attempts):
            _reject("attempt-state")
        return self._attempts[handle._ordinal]

    def _validate_roots(self, record):
        observed = []
        for root in record["roots"]:
            unavailable = False
            try:
                opened_attributes = os.fstat(root.descriptor)
                named_attributes = root.path.lstat()
            except Exception:
                unavailable = True
            if unavailable:
                self._abandon(record)
                _reject("root-state-changed")
            if (not stat.S_ISDIR(opened_attributes.st_mode)
                    or stat.S_ISLNK(named_attributes.st_mode)
                    or opened_attributes.st_dev != root.device
                    or opened_attributes.st_ino != root.inode
                    or named_attributes.st_dev != root.device
                    or named_attributes.st_ino != root.inode):
                self._abandon(record)
                _reject("root-state-changed")
            observed.append((root.device, root.inode))
        if len(observed) != 2 or observed[0] == observed[1]:
            self._abandon(record)
            _reject("root-state-changed")

    @staticmethod
    def _abandon(record):
        if record["state"] in ("active", "accepted-custody"):
            record["state"] = "abandoned"
            record["custody"] = ()

    def begin_attempt(
            self, repository, source_commit, manifest, manifest_digest,
            first_root, second_root):
        """Revalidate exact D028 inputs, then create exactly two fresh roots."""
        first = _nominated_root(first_root)
        second = _nominated_root(second_root)
        if first == second or _inside(first, second) or _inside(second, first):
            _reject("root-overlap")
        if first in self._used_roots or second in self._used_roots:
            _reject("root-not-fresh")
        if any(_inside(first, used) or _inside(used, first)
               or _inside(second, used) or _inside(used, second)
               for used in self._used_roots):
            _reject("root-not-isolated")

        _revalidate_inputs(repository, source_commit, manifest, manifest_digest)

        ordinal = self._next_attempt
        self._next_attempt += 1
        handle = AttemptHandle(self._owner, ordinal)
        record = {
            "state": "abandoned",
            "roots": (),
            "evidence": [],
            "custody": (),
        }
        self._attempts[ordinal] = record
        self._used_roots.update((first, second))
        category = None
        try:
            os.mkdir(first, 0o700)
            first_identity = _created_root(first)
            os.mkdir(second, 0o700)
            second_identity = _created_root(second)
            if ((first_identity.device, first_identity.inode)
                    == (second_identity.device, second_identity.inode)):
                _reject("root-overlap")
            record["roots"] = (first_identity, second_identity)
            record["state"] = "active"
        except StagingAttemptRejected as error:
            category = str(error)
        except OSError:
            category = "root-creation-failed"
        except Exception:
            category = "tool-failure"
        if category is not None:
            _reject(category)
        return handle

    def replace_attempt(
            self, abandoned, repository, source_commit, manifest, manifest_digest,
            first_root, second_root):
        """Begin a new attempt only after the prior one is permanently abandoned."""
        prior = self._record(abandoned)
        if prior["state"] != "abandoned":
            _reject("attempt-state")
        return self.begin_attempt(
            repository, source_commit, manifest, manifest_digest,
            first_root, second_root)

    def roots_for(self, handle):
        """Return owned roots only while active or retained in accepted custody."""
        record = self._record(handle)
        if record["state"] not in ("active", "accepted-custody"):
            _reject("attempt-state")
        self._validate_roots(record)
        return tuple(identity.path for identity in record["roots"])

    def record_evidence(self, handle):
        """Create one opaque evidence capability local to an active attempt."""
        record = self._record(handle)
        if record["state"] != "active":
            _reject("attempt-state")
        self._validate_roots(record)
        token = EvidenceHandle(
            self._owner, handle._ordinal, len(record["evidence"]))
        record["evidence"].append(token)
        return token

    def accept_attempt(self, handle, evidence):
        """Retain complete caller-selected evidence; decide no D028 acceptance gate."""
        record = self._record(handle)
        if record["state"] != "active":
            _reject("attempt-state")
        self._validate_roots(record)
        if type(evidence) is not tuple or not evidence:
            self._abandon(record)
            _reject("evidence-incomplete")
        expected = record["evidence"]
        if len(evidence) != len(expected):
            self._abandon(record)
            _reject("evidence-incomplete")
        if any(actual is not required for actual, required in zip(evidence, expected)):
            self._abandon(record)
            _reject("evidence-invalid")
        if any(type(token) is not EvidenceHandle
               or token._owner is not self._owner
               or token._attempt != handle._ordinal
               or token._ordinal != ordinal
               for ordinal, token in enumerate(evidence)):
            self._abandon(record)
            _reject("evidence-invalid")
        record["custody"] = tuple(evidence)
        record["state"] = "accepted-custody"

    def abandon_attempt(self, handle):
        """Permanently invalidate an active attempt without touching either root."""
        record = self._record(handle)
        if record["state"] == "accepted-custody":
            _reject("attempt-state")
        self._abandon(record)

    def state(self, handle):
        """Return only the closed lifecycle state, never paths or evidence content."""
        return self._record(handle)["state"]

    def custody_evidence(self, handle):
        """Return retained opaque identities only for an accepted-custody attempt."""
        record = self._record(handle)
        if record["state"] != "accepted-custody":
            _reject("attempt-state")
        self._validate_roots(record)
        return tuple(record["custody"])

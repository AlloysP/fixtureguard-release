#!/usr/bin/env python3
"""Read the process mode only from an authenticated PR-base Git commit."""

import os
import re
import subprocess
import sys


def git(*arguments):
    environment = os.environ.copy()
    environment["GIT_NO_LAZY_FETCH"] = "1"
    environment["GIT_NO_REPLACE_OBJECTS"] = "1"
    return subprocess.run(
        ["git", *arguments],
        check=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.DEVNULL,
        env=environment,
    ).stdout


def entry(tree, name):
    records = git("ls-tree", "-z", tree).split(b"\0")
    if records.pop() != b"":
        raise ValueError
    matches = []
    for record in records:
        metadata, path = record.split(b"\t", 1)
        if path == name:
            matches.append(metadata.split(b" "))
    if len(matches) != 1 or len(matches[0]) != 3:
        raise ValueError
    mode, kind, object_id = matches[0]
    if not re.fullmatch(rb"[0-9a-f]{40}", object_id):
        raise ValueError
    return mode, kind, object_id.decode("ascii")


def trusted_mode(base):
    if not re.fullmatch(r"[0-9a-f]{40}", base):
        raise ValueError
    if git("rev-parse", "--is-shallow-repository") != b"false\n":
        raise ValueError
    if git("cat-file", "-t", base) != b"commit\n":
        raise ValueError

    mode, kind, github_tree = entry(base, b".github")
    if (mode, kind) != (b"040000", b"tree"):
        raise ValueError
    mode, kind, scripts_tree = entry(base, b"scripts")
    if (mode, kind) != (b"040000", b"tree"):
        raise ValueError
    mode, kind, mode_blob = entry(github_tree, b"process-gates.mode")
    if (mode, kind) != (b"100644", b"blob"):
        raise ValueError
    mode, kind, _ = entry(scripts_tree, b"ci-process-mode.py")
    if (mode, kind) != (b"100644", b"blob"):
        raise ValueError

    if git("cat-file", "-s", mode_blob) not in (b"5\n", b"9\n"):
        raise ValueError
    value = git("cat-file", "blob", mode_blob)
    if value == b"HOLD\n":
        return "HOLD"
    if value == b"ENFORCED\n":
        return "ENFORCED"
    raise ValueError


def main():
    try:
        if len(sys.argv) != 2:
            raise ValueError
        print(trusted_mode(sys.argv[1]))
    except (OSError, ValueError, subprocess.CalledProcessError):
        print("process-mode: invalid trusted authority", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

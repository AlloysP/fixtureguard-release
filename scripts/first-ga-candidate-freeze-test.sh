#!/usr/bin/env bash
# Issue #463: credential-free test of scripts/first-ga-candidate-freeze.py.
#
# It uses synthetic repositories, synthetic product sets and synthetic keys in temporary GnuPG homes
# only. It uses no network, runs no Maven build and touches no real key. It covers the owner's source,
# export, comparison, inventory, check, sign and seal functions and their expected-red controls.
# It does not cover the build step's orchestration: the tooling binding's success path, acquisition,
# authentication, the cold build, the closure comparison, the offline sandboxed builds, artifact
# validation, the two sandbox controls (K9, K10) and re-verification need the network, the
# authenticated JDK and the closure, and run only inside the owner's own build step.
# A pass is evidence for the exact tested state only; it is no D033 attempt and no qualified result.

set +x
set +v
set -Eeuo pipefail
IFS=$'\n\t'
export LANG=C
export LC_ALL=C
export TZ=UTC
umask 077

readonly owner=${1:-scripts/first-ga-candidate-freeze.py}

fail() {
  printf 'first-ga-candidate-freeze-test: FAIL: %s\n' "$1" >&2
  exit 1
}

if [[ -L $owner || ! -f $owner ]]; then
  fail 'owner unavailable'
fi
for tool in git gpg gpgconf python3; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    fail 'tool unavailable'
  fi
done
if ! test_root=$(mktemp -d "${TMPDIR:-/tmp}/fixtureguard-candidate-freeze-test.XXXXXXXX"); then
  fail 'temporary root unavailable'
fi

cleanup() {
  local status=$?
  trap - EXIT HUP INT TERM
  if [[ -d $test_root && ! -L $test_root ]]; then
    for home in "$test_root"/gnupg-*; do
      if [[ -d $home && ! -L $home ]]; then
        gpgconf --homedir "$home" --kill all >/dev/null 2>&1 || true
      fi
    done
    rm -rf -- "$test_root" >/dev/null 2>&1 || true
  fi
  exit "$status"
}
trap cleanup EXIT HUP INT TERM

if ! result=$(python3 -I -B - "$owner" "$test_root" 2>/dev/null <<'PY'
import hashlib
import importlib.util
import json
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

sys.dont_write_bytecode = True
owner, root = Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve()
specification = importlib.util.spec_from_file_location("candidate_freeze", owner)
F = importlib.util.module_from_spec(specification)
specification.loader.exec_module(F)
P, Fail = F.P, F.Fail
progress = {"label": "start", "cases": 0, "controls": 0}


def case(label):
    progress["label"] = label
    progress["cases"] += 1


def check(condition):
    if not condition:
        raise AssertionError


def red(category, action):
    """The action must be refused with exactly this category."""
    try:
        action()
    except Fail as failure:
        check(failure.category == category)
        progress["controls"] += 1
        return
    raise AssertionError


def write(path, data, mode=0o644):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    path.chmod(mode)


def cli(*arguments, environment=None):
    result = subprocess.run([sys.executable, "-I", "-B", str(owner), *[str(value) for value in arguments]],
                            capture_output=True, env=environment, stdin=subprocess.DEVNULL, timeout=600)
    return result.returncode, result.stdout.decode("ascii").splitlines()


def main():
    work = root / "work"
    work.mkdir(mode=0o700)

    def git(repository, *arguments):
        return F.text(F.git(work, repository, *arguments, category="test-git"))

    # ------------------------------------------------------------------ pins and reused owners
    case("pins")
    pins = F.load_pins()
    paths = [entry[0] for entry in pins["closure"]["main"]]
    check(F.DEPENDENCY_JAR in paths and F.CONTROL_ARTIFACT in paths)
    check(pins["keyservers"] == ["keyserver.ubuntu.com", "keys.openpgp.org", "pgp.mit.edu"])
    check(pins["source"]["remote"] != pins["tooling"]["remote"])
    check((len(F.PAYLOAD_PATHS), len(F.CHECKSUM_PATHS), len(F.SIGNATURE_PATHS)) == (9, 27, 9))
    check(set(P.load_manifest()) >= {"temurin", "maven", "wrapper"})
    check(b"def prepare(" in F.validator_source() and b"def finish(" in F.validator_source())
    remote = pins["source"]["remote"]

    # ------------------------------------------------------------------ synthetic repositories
    case("source-positive")

    def repository(name, files):
        path = root / name
        git(root, "init", "--quiet", "--initial-branch=main", str(path))
        for relative, (data, mode) in files.items():
            write(path / relative, data, mode)
        git(path, "add", "-A")
        git(path, "commit", "--quiet", "-m", "synthetic " + name)
        return path

    def cloned(name, origin, url=remote):
        path = root / name
        git(root, "clone", "--quiet", "--no-hardlinks", str(origin), str(path))
        git(path, "config", "remote.origin.url", url)
        return path

    public_files = {"pom.xml": (b"<project/>\n", 0o644), "mvnw": (b"#!/bin/sh\n", 0o755),
                    "docs/guide.md": (b"synthetic guide\n", 0o644)}
    origin = repository("public-origin", public_files)
    development = repository("development", {"private.txt": (b"synthetic development history\n", 0o644)})
    tooling_repository, F.REPOSITORY = F.REPOSITORY, development  # K1 offers the owner's own repository
    tooling_commit = git(development, "rev-parse", "HEAD")
    clone = cloned("public-clone", origin)
    commit, tree = git(clone, "rev-parse", "HEAD"), git(clone, "rev-parse", "HEAD^{tree}")

    def source(path=clone, commit=commit, tree=tree, files=3, url=remote):
        F.verify_source(work, path, commit, tree, files, url, tooling_commit)

    source()
    exported = root / "export"
    F.export(work, clone, commit, tree, exported)
    check(F.listing(exported, "test") == set(public_files) and F.disk_tree_id(exported) == tree)
    check(all((exported / name).read_bytes() == data and (exported / name).stat().st_mode & 0o777 == mode
              for name, (data, mode) in public_files.items()))
    check(not (exported / ".git").exists())

    case("source-controls")
    build = F.Build.__new__(F.Build)
    lines = []
    build.tooling_commit, build.clone, build.commit, build.tree, build.files = tooling_commit, clone, commit, tree, 3
    build.work, build.emit, build.pins, build.remote, build.builds = work, lines.append, pins, remote, {}
    controls = root / "controls"
    controls.mkdir()
    check(build.source_controls(controls) == 7)
    F.REPOSITORY = tooling_repository
    check(lines == [
        "control K1-development-clone-as-source expected-red owner=source category=source-private-history",
        "control K2-wrong-remote expected-red owner=source category=source-remote",
        "control K3-extra-ref expected-red owner=source category=source-refs",
        "control K4-hidden-ref expected-red owner=source category=source-refs",
        "control K5-different-commit-equal-tree expected-red owner=source category=source-commit",
        "control K6-tree-mismatch expected-red owner=source category=source-tree",
        "control K7-changed-export expected-red owner=export category=source-tree",
    ])
    progress["controls"] += 7

    case("source-further-refusals")
    red("source-private-history", lambda: source(cloned("development-renamed", development)))
    red("source-files", lambda: source(files=4))
    subject = cloned("tagged", origin)
    git(subject, "tag", "v1.0.0")
    red("source-refs", lambda: source(subject))
    subject = cloned("untracked", origin)
    write(subject / "extra.txt", b"extra\n")
    red("source-dirty", lambda: source(subject))
    subject = cloned("unreachable-object", origin)
    F.git(work, subject, "hash-object", "-w", "--stdin", category="test-git", data=b"unexpected object\n")
    red("source-objects", lambda: source(subject))
    subject = cloned("hook-path", origin)
    git(subject, "config", "core.hooksPath", "hooks")
    red("source-config", lambda: source(subject))
    subject = cloned("credential-helper", origin)
    git(subject, "config", "credential.helper", "store")
    red("source-config", lambda: source(subject))
    red("source-unavailable", lambda: source(root / "absent"))
    changed = root / "export-mode"
    F.export(work, clone, commit, tree, changed)
    (changed / "pom.xml").chmod(0o755)
    check(F.disk_tree_id(changed) != tree)
    red("source-tree", lambda: F.export(work, clone, commit, tree[:-1] + ("0" if tree[-1] != "0" else "1"),
                                        root / "export-wrong-tree"))

    case("control-wrong-green")
    red("control-X1", lambda: F.expect_red(lines.append, "X1-passing-action", "test", "any", lambda: None))
    red("control-X2", lambda: F.expect_red(lines.append, "X2-other-category", "test", "any",
                                           lambda: F.require(False, "other")))
    check(lines[-2].split()[2] == "WRONG" and lines[-1].split()[2] == "WRONG")

    # ------------------------------------------------------------------ product sets and comparison
    case("comparison")

    def product_set(name):
        base = root / name
        for index, path in enumerate(F.PAYLOAD_PATHS):
            data = f"synthetic payload {index} {path}\n".encode("ascii") * 8
            write(base / "layout" / path, data)
            for algorithm in F.HASHES:
                write(base / "layout" / f"{path}.{algorithm}", hashlib.new(algorithm, data).hexdigest().encode("ascii"))
        jar = b"synthetic command-line archive\n" * 8
        write(base / "github" / F.CLI_JAR, jar)
        write(base / "github" / F.GITHUB_NAMES[1],
              hashlib.sha256(jar).hexdigest().encode("ascii") + b"  " + F.CLI_JAR.encode("ascii") + b"\n")
        return base / "layout", base / "github"

    first, second = product_set("build-a"), product_set("build-b")
    F.compare_builds(work, first, second)
    build.builds = {"a": root / "build-a"}
    lines.clear()
    check(build.comparison_control(controls) == 1 and lines == [
        "control K8-differing-builds expected-red owner=comparison category=builds-differ"])
    progress["controls"] += 1
    extra = product_set("build-extra")
    write(extra[0] / "unexpected.txt", b"extra\n")
    red("builds-differ", lambda: F.compare_builds(work, first, extra))
    missing = product_set("build-missing")
    (missing[0] / F.CHECKSUM_PATHS[0]).unlink()
    red("builds-differ", lambda: F.compare_builds(work, first, missing))
    asset = product_set("build-asset")
    write(asset[1] / F.CLI_JAR, b"another synthetic archive\n")
    red("builds-differ", lambda: F.compare_builds(work, first, asset))

    # ------------------------------------------------------------------ unsigned inventory and check step
    case("inventory")
    manifest = P.load_manifest()
    parts = (
        {"repository": remote, "commit": commit, "tree": tree, "files": 3},
        {"repository": pins["tooling"]["remote"], "commit": tooling_commit, "files": F.tooling_digests(),
         "validator_sha256": F.sha256(F.validator_source())},
        {"temurin": {"release": manifest["temurin"]["release"], "sha256": manifest["temurin"]["sha256"]}})
    inventory = F.unsigned_inventory(*first, *parts)
    data = F.canonical(inventory)
    check(F.canonical(F.unsigned_inventory(*second, *parts)) == data)
    digest = F.sha256(data)
    check(F.parse_unsigned(data, digest) == inventory and len(F.expected_files(inventory)) == 38)

    def unsigned_copy(name, content=data):
        base = root / name
        shutil.copytree(first[0], base / "unsigned" / "central")
        shutil.copytree(first[1], base / "unsigned" / "github")
        write(base / "unsigned-inventory.json", content)
        return base / "unsigned", base / "unsigned-inventory.json"

    unsigned, inventory_file = unsigned_copy("kept")
    check(cli("check", unsigned, inventory_file, digest) == (0, [
        F.EVIDENCE_SCHEMA + " check", f"step check pass unsigned-inventory-sha256={digest} files=38",
        "result complete"]))

    lines.clear()
    F.changed_copy_control(lines.append, "K12-payload-changed-before-signing", unsigned, inventory,
                           root / "K12-payload-changed-before-signing")
    check(lines == ["control K12-payload-changed-before-signing expected-red owner=unsigned-check "
                    "category=payload-mismatch"])
    progress["controls"] += 1

    def refused(category, *arguments, environment=None, step="preconditions"):
        code, output = cli(*arguments, environment=environment)
        check(code == 1 and output[-1] == f"result failed step={step} category={category}")
        progress["controls"] += 1

    case("check-refusals")
    refused("inventory-digest", "check", unsigned, inventory_file, digest[:-1] + ("0" if digest[-1] != "0" else "1"))
    subject, subject_inventory = unsigned_copy("check-changed-payload")
    write(subject / "central" / F.PAYLOAD_PATHS[4], b"changed after the inventory\n")
    refused("payload-mismatch", "check", subject, subject_inventory, digest)
    subject, subject_inventory = unsigned_copy("check-extra-file")
    write(subject / "central" / "unexpected.txt", b"extra\n")
    refused("unsigned-set", "check", subject, subject_inventory, digest)
    compact = json.dumps(inventory, sort_keys=True).encode("ascii")
    subject, subject_inventory = unsigned_copy("check-not-canonical", compact)
    refused("inventory-form", "check", subject, subject_inventory, F.sha256(compact))
    other_tooling = json.loads(data)
    other_tooling["tooling"]["files"][F.TOOLING_FILES[0]] = "0" * 64
    subject, subject_inventory = unsigned_copy("check-other-tooling", F.canonical(other_tooling))
    refused("tooling-mismatch", "check", subject, subject_inventory, F.sha256(F.canonical(other_tooling)))
    inconsistent = product_set("build-inconsistent")
    write(inconsistent[0] / F.CHECKSUM_PATHS[1], b"0" * 40)
    stale = F.canonical(F.unsigned_inventory(*inconsistent, *parts))
    base = root / "check-inconsistent"
    shutil.copytree(inconsistent[0], base / "unsigned" / "central")
    shutil.copytree(inconsistent[1], base / "unsigned" / "github")
    write(base / "unsigned-inventory.json", stale)
    refused("payload-mismatch", "check", base / "unsigned", base / "unsigned-inventory.json", F.sha256(stale))

    # ------------------------------------------------------------------ synthetic keys
    case("synthetic-keys")
    home = root / "home"
    home.mkdir(mode=0o700)

    def environment(gnupg):
        return {"PATH": os.environ.get("PATH", "/usr/bin"), "HOME": str(home), "GNUPGHOME": str(gnupg),
                "LANG": "C", "LC_ALL": "C"}

    def gpg(gnupg, *arguments):
        result = subprocess.run(["gpg", "--batch", "--no-tty", "--pinentry-mode", "loopback", "--passphrase", "",
                                 *arguments], env=environment(gnupg), capture_output=True,
                                stdin=subprocess.DEVNULL, timeout=600)
        check(result.returncode == 0)
        return result.stdout

    def fingerprints(gnupg):
        rows = [line.split(":") for line in gpg(gnupg, "--with-colons", "--list-keys").decode("ascii").splitlines()]
        return [row[9] for row in rows if row[0] == "fpr"]

    def new_key(name, subkey=False):
        gnupg = root / f"gnupg-{name}"
        gnupg.mkdir(mode=0o700)
        gpg(gnupg, "--quick-generate-key", f"FixtureGuard Synthetic {name} <{name}@example.invalid>", "ed25519",
            "sign,cert" if subkey else "sign", "1d")
        if subkey:
            gpg(gnupg, "--quick-add-key", fingerprints(gnupg)[0], "ed25519", "sign", "1d")
        prints = fingerprints(gnupg)
        check(len(prints) == (2 if subkey else 1))
        return gnupg, prints, gpg(gnupg, "--armor", "--export", prints[0])

    primary_home, (primary,), primary_key = new_key("primary")
    other_home, (other,), other_key = new_key("other")
    sub_home, (sub_primary, sub_signing), sub_key = new_key("subkey", subkey=True)
    check(len({primary, other, sub_primary, sub_signing}) == 4)
    check(all(F.PRIVATE_KEY_MARKER not in key for key in (primary_key, other_key, sub_key)))

    # ------------------------------------------------------------------ sign step
    case("sign")

    def sign(name, gnupg, fingerprint, source_set=None):
        signatures = root / name
        code, output = cli("sign", *(source_set or (unsigned, inventory_file)), digest, fingerprint, signatures,
                           environment=environment(gnupg))
        return code, output, signatures

    code, output, signatures = sign("signatures", primary_home, primary)
    check(code == 0 and output[-2:] == [f"step signing pass signatures=9 fingerprint={primary}", "result complete"])
    check(output[1] == f"step payload-check pass unsigned-inventory-sha256={digest} payloads=9")
    check(F.listing(signatures, "test") == set(F.SIGNATURE_PATHS))
    check(all(F.SIGNATURE_FORM.fullmatch((signatures / path).read_bytes()) for path in F.SIGNATURE_PATHS))
    check(not any(primary in line and "sha256=" not in line and "fingerprint=" not in line for line in output))
    # A key with a signing subkey: the step forces the primary key.
    code, output, forced = sign("signatures-forced-primary", sub_home, sub_primary)
    check(code == 0 and output[-1] == "result complete")

    case("sign-refusals")
    subject, subject_inventory = unsigned_copy("sign-changed-payload")
    victim = subject / "central" / F.PAYLOAD_PATHS[2]
    changed = bytearray(victim.read_bytes())
    changed[0] ^= 0x01
    victim.write_bytes(bytes(changed))
    code, output, absent = sign("signatures-changed-payload", primary_home, primary, (subject, subject_inventory))
    check(code == 1 and output[-1] == "result failed step=preconditions category=payload-mismatch"
          and not absent.exists())
    progress["controls"] += 1
    code, output, absent = sign("signatures", primary_home, primary)
    check(code == 1 and output[-1] == "result failed step=preconditions category=output-reuse")
    progress["controls"] += 1
    code, output, absent = sign("signatures-short-fingerprint", primary_home, primary[-16:])
    check(code == 1 and output[-1] == "result failed step=preconditions category=preconditions"
          and not absent.exists())
    progress["controls"] += 1
    workspace, workspace_inventory = unsigned_copy("workspace")
    for name in ("build-a", "closure"):
        (root / "workspace" / name).mkdir()
    code, output, absent = sign("workspace/signatures", primary_home, primary, (workspace, workspace_inventory))
    check(code == 1 and output[-1] == "result failed step=preconditions category=build-workspace"
          and not absent.exists())
    progress["controls"] += 1
    result = subprocess.run([sys.executable, "-B", str(owner), "check", str(unsigned), str(inventory_file), digest],
                            capture_output=True, stdin=subprocess.DEVNULL, timeout=600)
    check(result.returncode == 1 and result.stdout.decode("ascii").splitlines()[-1]
          == "result failed step=preconditions category=preconditions")
    progress["controls"] += 1
    code, output, partial = sign("signatures-absent-key", other_home, primary)
    check(code == 1 and output[-1] == "result failed step=signing category=signing"
          and not any(path.suffix == ".asc" and path.stat().st_size for path in partial.rglob("*")))
    progress["controls"] += 1

    # ------------------------------------------------------------------ seal step
    case("seal")

    def seal(name, signature_directory, fingerprint, key, keyserver="keyserver.ubuntu.com"):
        F.fetch_key = lambda host, wanted, destination, directory: destination.write_bytes(key)
        output, state = [], {"step": "preconditions"}
        F.step_seal([str(unsigned), str(inventory_file), digest, str(signature_directory), fingerprint, keyserver,
                     str(root / name)], output.append, state)
        return output, root / name

    output, sealed = seal("sealed", signatures, primary, primary_key)
    check(output[0] == f"step unsigned-check pass unsigned-inventory-sha256={digest}")
    check(output[1].startswith(f"step key-retrieval pass keyserver=keyserver.ubuntu.com fingerprint={primary} "))
    check(output[2:6] == [
        "step signature-verification pass signatures=9",
        "control S1-changed-payload expected-red owner=signature-verification category=signature-invalid",
        "control S2-wrong-fingerprint expected-red owner=signature-verification category=signature-fingerprint",
        "step controls pass count=2"])
    progress["controls"] += 2
    frozen_bytes = (sealed / "frozen-inventory.json").read_bytes()
    frozen = json.loads(frozen_bytes)
    check(F.canonical(frozen) == frozen_bytes and frozen["schema"] == F.FROZEN_SCHEMA)
    check(frozen["unsigned"] == inventory and frozen["unsigned_inventory_sha256"] == digest)
    check(frozen["signing"] == {"fingerprint": primary, "keyserver": "keyserver.ubuntu.com"})
    check([row["path"] for row in frozen["signatures"]] == sorted(F.SIGNATURE_PATHS))
    check(all(F.sha256((signatures / row["path"]).read_bytes()) == row["sha256"] for row in frozen["signatures"]))
    bundle = (sealed / "central" / F.BUNDLE_NAME).read_bytes()
    check(frozen["bundle"] == {"name": F.BUNDLE_NAME, "files": 45, "size": len(bundle), "sha256": F.sha256(bundle)})
    with zipfile.ZipFile(sealed / "central" / F.BUNDLE_NAME) as archive:
        names = archive.namelist()
        check(len(names) == 45 and names == sorted(F.PAYLOAD_PATHS + F.CHECKSUM_PATHS + F.SIGNATURE_PATHS))
        check(all(archive.read(path) == (first[0] / path).read_bytes() for path in F.PAYLOAD_PATHS))
    check(all((sealed / "github" / name).read_bytes() == (first[1] / name).read_bytes() for name in F.GITHUB_NAMES))
    check(output[-1] == f"step inventory pass frozen-inventory-sha256={F.sha256(frozen_bytes)}")
    check(output[-2].endswith(f"bundle-sha256={F.sha256(bundle)}"))
    check(F.PRIVATE_KEY_MARKER not in b"".join(path.read_bytes() for path in sealed.rglob("*") if path.is_file()))

    case("seal-refusals")
    code, output, by_other = sign("signatures-other-key", other_home, other)
    check(code == 0)
    red("signature-invalid", lambda: seal("sealed-other-signer", by_other, primary, primary_key))
    red("key-identity", lambda: seal("sealed-other-key", by_other, primary, other_key))
    by_subkey = root / "signatures-subkey"
    for path in F.PAYLOAD_PATHS:
        (by_subkey / path).parent.mkdir(parents=True, exist_ok=True)
        gpg(sub_home, "--local-user", sub_signing + "!", "--digest-algo", "SHA512", "--armor", "--detach-sign",
            "--output", str(by_subkey / (path + ".asc")), "--", str(unsigned / "central" / path))
    red("signature-subkey", lambda: seal("sealed-subkey", by_subkey, sub_primary, sub_key))
    seal("sealed-forced-primary", forced, sub_primary, sub_key)
    red("keyserver-unsupported", lambda: seal("sealed-keyserver", signatures, primary, primary_key, "example.invalid"))
    check(not (root / "sealed-keyserver").exists())
    red("output-reuse", lambda: seal("sealed", signatures, primary, primary_key))
    incomplete = root / "signatures-incomplete"
    shutil.copytree(signatures, incomplete)
    (incomplete / F.SIGNATURE_PATHS[8]).unlink()
    red("signature-set", lambda: seal("sealed-incomplete", incomplete, primary, primary_key))
    swapped = root / "signatures-swapped"
    shutil.copytree(signatures, swapped)
    shutil.copyfile(signatures / F.SIGNATURE_PATHS[1], swapped / F.SIGNATURE_PATHS[0])
    red("signature-invalid", lambda: seal("sealed-swapped", swapped, primary, primary_key))
    red("key-identity", lambda: seal("sealed-empty-key", signatures, primary, b"not a key\n"))
    for name, change in (("trailing", lambda data: data + b"appended\n"),
                         ("header", lambda data: data.replace(b"\n\n", b"\nComment: added\n\n", 1)),
                         ("doubled", lambda data: data + data)):
        altered = root / f"signatures-{name}"
        shutil.copytree(signatures, altered)
        target = altered / F.SIGNATURE_PATHS[3]
        target.write_bytes(change(target.read_bytes()))
        red("signature-form", lambda altered=altered, name=name: seal(f"sealed-{name}", altered, primary, primary_key))
    inside = root / "workspace" / "signatures-inside"
    shutil.copytree(signatures, inside)
    red("build-workspace", lambda: seal("sealed-inside", inside, primary, primary_key))
    check(not (root / "sealed-inside").exists())
    for name in ("sealed-other-signer", "sealed-subkey", "sealed-swapped"):
        check(not (root / name / "frozen-inventory.json").exists() and not (root / name / "central").exists())

    # ------------------------------------------------------------------ attempt directory and fail-closed build
    case("build-refusals")
    existing = root / "attempt"
    existing.mkdir()
    write(existing / "kept.txt", b"earlier attempt\n")
    red("attempt-reuse", lambda: F.new_directory(existing, "attempt-reuse"))
    # Without the build tools the command line stops earlier, at `preconditions`; the result line says which.
    tools = all(shutil.which(tool, path="/usr/bin") for tool in ("bwrap", "curl", "git", "gpg", "tar", "unzip",
                                                                  "python3"))
    progress["build-cli"] = "exact" if tools else "preconditions-only"
    code, output = cli("build", tooling_commit, clone, commit, tree, 3, existing)
    check(code == 1 and output[-1] == ("result failed step=preconditions category=attempt-reuse" if tools else
                                       "result failed step=preconditions category=preconditions"))
    check(sorted(path.name for path in existing.iterdir()) == ["kept.txt"])
    progress["controls"] += 1
    # The tooling binding: this tree is not the synthetic development commit, so a new attempt stops there.
    attempt = root / "attempt-new"
    code, output = cli("build", tooling_commit, clone, commit, tree, 3, attempt)
    check(code == 1 and output[-1] == ("result failed step=tooling category=tooling-commit" if tools else
                                       "result failed step=preconditions category=preconditions"))
    check(not (attempt / "unsigned-inventory.json").exists() and not (attempt / "unsigned").exists())
    progress["controls"] += 1
    code, output = cli("build", tooling_commit, clone, commit)
    check(code == 2 and not output)


try:
    main()
except BaseException:
    sys.stdout.write(progress["label"] + "\n")
    sys.exit(1)
sys.stdout.write(f"cases={progress['cases']} controls={progress['controls']} build-cli={progress['build-cli']}\n")
PY
); then
  fail "${result:-harness}"
fi

printf 'first-ga-candidate-freeze-test: PASS %s\n' "$result"

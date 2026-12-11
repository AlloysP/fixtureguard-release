#!/usr/bin/env python3
"""Issue #339 owner: authentic public Java/Maven prerequisites and offline closure.

Run from the root of an exported FixtureGuard source tree (no `.git`) inside
the dedicated D033 qualification distribution:

    python3 -I scripts/first-ga-java-maven-prerequisites.py <new-work-directory>

In order, the owner authenticates Eclipse Temurin 21 (publisher checksum,
detached signature, publisher-channel signing key), Apache Maven 3.9.16
(signature and pinned SHA-256) and Maven Wrapper 3.3.4 (signature and
comparison with the repository's wrapper files); runs the real cold
`./mvnw clean verify` in fresh state with strict checksums; requires the
acquired closure to equal the committed pins exactly; tests isolation by
effect; runs the real `./mvnw -o clean verify` in fresh copies, including the
Maven Invoker nested builds; runs the five expected-red controls; and
re-verifies every input. It prints deterministic evidence holding outcomes and
public digests only. Exit 0 means every step passed; it is never by itself a
qualified D033 result, which also needs the Human START/END record checks,
review of the exact candidate and the other retained gates.
"""

from __future__ import annotations

import configparser
import errno
import hashlib
import json
import os
import re
import shutil
import socket
import stat
import subprocess
import sys
import sysconfig
import zipfile
from pathlib import Path

MANIFEST_SCHEMA = "fixtureguard.first-ga.java-maven-prerequisites.v1"
EVIDENCE_SCHEMA = "fixtureguard.first-ga.java-maven-prerequisites.evidence.v1"
MANIFEST_PATH = Path(__file__).resolve().with_suffix(".json")
ONE_HOUR = 3600
BOOKKEEPING_NAMES = {"_remote.repositories", "resolver-status.properties", "maven-metadata-local.xml"}
# The four product artifacts built by this reactor, and the synthetic integration-test group.
PROJECT_ARTIFACT_PREFIXES = tuple(f"io/github/alloysp/fixtureprivacylint-{name}/"
                                  for name in ("parent", "core", "cli", "maven-plugin")) + ("dev/fixtureguard/it/",)
INVOKER_REPOSITORY = Path("fixtureguard-maven-plugin/target/invoker-repository")
INVOKER_SETUP_LOG = Path("fixtureguard-maven-plugin/target/invoker-projects/setup-descriptor-plugin/build.log")
INVOKER_PROJECTS = Path("fixtureguard-maven-plugin/src/it")
PROBE_EXIT = 97
SANDBOX_ENV = {
    "HOME": "/fg/home",
    "PATH": "/fg/jdk/bin:/usr/bin",
    "JAVA_HOME": "/fg/jdk",
    "MAVEN_USER_HOME": "/fg/muh",
    "MAVEN_SKIP_RC": "true",
    "LANG": "C.UTF-8",
    "TZ": "UTC",
}
CONTROL_PROVIDER = "org/apache/maven/surefire/surefire-junit-platform/3.5.6/surefire-junit-platform-3.5.6.jar"
CONTROL_INVOKER = "org/apache/maven/plugins/maven-compiler-plugin/3.15.0/maven-compiler-plugin-3.15.0.jar"


class Fail(Exception):
    """A fail-closed outcome carrying only a public category."""

    def __init__(self, category: str):
        super().__init__(category)
        self.category = category


def require(condition: bool, category: str) -> None:
    if not condition:
        raise Fail(category)


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for block in iter(lambda: handle.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def sha1_file(path: Path) -> str:
    digest = hashlib.sha1()
    with path.open("rb") as handle:
        for block in iter(lambda: handle.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def walk_error(error: OSError) -> None:
    raise Fail("unreadable-directory")


def tree_digest(root: Path) -> str:
    """Change-detection digest of a directory tree; it authenticates nothing."""
    lines = []
    for current, dirs, files in os.walk(root, onerror=walk_error):
        dirs.sort()
        for name in sorted(dirs + files):
            path = Path(current, name)
            rel = path.relative_to(root).as_posix()
            mode = path.lstat().st_mode
            if stat.S_ISLNK(mode):
                lines.append(f"l {rel} {os.readlink(path)}")
            elif stat.S_ISDIR(mode):
                lines.append(f"d {rel}")
            elif stat.S_ISREG(mode):
                lines.append(f"f {rel} {int(bool(mode & 0o100))} {sha256_file(path)}")
            else:
                raise Fail("unexpected-file-type")
    return hashlib.sha256("\n".join(lines).encode()).hexdigest()


def run(argv: list[str], category: str, *, env: dict | None = None, cwd: Path | None = None,
        log: Path | None = None) -> subprocess.CompletedProcess:
    try:
        if log is None:
            result = subprocess.run(argv, env=env, cwd=cwd, capture_output=True, timeout=ONE_HOUR)
        else:
            with log.open("wb") as handle:
                result = subprocess.run(argv, env=env, cwd=cwd, stdout=handle, stderr=subprocess.STDOUT,
                                        timeout=ONE_HOUR)
    except (OSError, subprocess.TimeoutExpired):
        raise Fail(category) from None
    return result


def tool_env(work: Path) -> dict:
    home = work / "tool-home"
    home.mkdir(mode=0o700, exist_ok=True)
    return {"PATH": "/usr/bin", "HOME": str(home), "LANG": "C.UTF-8"}


def fetch(url: str, dest: Path, work: Path) -> None:
    require(url.startswith("https://"), "acquisition")
    result = run(["curl", "-q", "--fail", "--location", "--silent", "--show-error", "--proto", "=https",
                  "--proto-redir", "=https", "--max-time", str(ONE_HOUR), "--output", str(dest), url],
                 "acquisition", env=tool_env(work))
    require(result.returncode == 0 and dest.is_file(), "acquisition")


def gpg_verify(work: Path, name: str, keyfile: Path, signature: Path, data: Path, fingerprint: str,
               category: str) -> None:
    """Verify a detached OpenPGP signature in a fresh keyring holding only `keyfile`."""
    home = work / "gnupg" / name
    shutil.rmtree(home, ignore_errors=True)
    home.mkdir(mode=0o700, parents=True)
    base = ["gpg", "--batch", "--no-tty", "--no-autostart", "--homedir", str(home)]
    env = tool_env(work)
    require(run(base + ["--import", str(keyfile)], category, env=env).returncode == 0, category)
    result = run(base + ["--status-fd", "1", "--verify", str(signature), str(data)], category, env=env)
    status = [line.split()[1:] for line in result.stdout.decode("utf-8", "replace").splitlines()
              if line.startswith("[GNUPG:] ")]
    names = [fields[0] for fields in status if fields]
    bad = {"BADSIG", "ERRSIG", "EXPSIG", "EXPKEYSIG", "REVKEYSIG", "NO_PUBKEY", "KEYREVOKED", "KEYEXPIRED"}
    valid = [fields for fields in status if fields and fields[0] == "VALIDSIG"]
    require(result.returncode == 0 and not bad.intersection(names) and "GOODSIG" in names, category)
    require(len(valid) == 1 and valid[0][-1].upper() == fingerprint, category)


def key_fingerprints(work: Path, keyfile: Path, category: str) -> list[str]:
    result = run(["gpg", "--batch", "--no-tty", "--no-autostart", "--with-colons", "--show-keys", str(keyfile)],
                 category, env=tool_env(work))
    require(result.returncode == 0, category)
    lines = result.stdout.decode("ascii", "replace").splitlines()
    fingerprints = []
    for index, line in enumerate(lines):
        if line.startswith("pub:") and index + 1 < len(lines) and lines[index + 1].startswith("fpr:"):
            fingerprints.append(lines[index + 1].split(":")[9].upper())
    return fingerprints


# ----------------------------------------------------------------------------- authentication


def acquire(manifest: dict, work: Path) -> dict:
    temurin, maven, wrapper = manifest["temurin"], manifest["maven"], manifest["wrapper"]
    downloads = work / "downloads"
    downloads.mkdir(mode=0o700)
    files = {
        "temurin-archive": temurin["archive_url"],
        "temurin-checksum": temurin["checksum_url"],
        "temurin-signature": temurin["signature_url"],
        "temurin-key": temurin["key_url"],
        "maven-distribution": maven["distribution_url"],
        "maven-signature": maven["signature_url"],
        "apache-keys": maven["keys_url"],
        "wrapper-distribution": wrapper["distribution_url"],
        "wrapper-signature": wrapper["signature_url"],
    }
    paths = {}
    for name, url in files.items():
        paths[name] = downloads / name
        fetch(url, paths[name], work)
    return paths


def authenticate_temurin(temurin: dict, files: dict, work: Path) -> None:
    archive = files["temurin-archive"]
    published = files["temurin-checksum"].read_text(encoding="ascii", errors="replace").split()
    require(len(published) == 2 and published[1] == temurin["archive_name"], "temurin-checksum")
    require(published[0].lower() == temurin["sha256"], "temurin-checksum")
    require(sha256_file(archive) == temurin["sha256"], "temurin-checksum")
    require(key_fingerprints(work, files["temurin-key"], "temurin-key") == [temurin["key_fingerprint"]],
            "temurin-key")
    gpg_verify(work, "temurin", files["temurin-key"], files["temurin-signature"], archive,
               temurin["key_fingerprint"], "temurin-signature")


def extract_temurin(temurin: dict, archive: Path, work: Path) -> Path:
    staging = work / "jdk-extract"
    staging.mkdir(mode=0o700)
    result = run(["tar", "-xzf", str(archive), "-C", str(staging), "--no-same-owner"], "temurin-extract",
                 env=tool_env(work))
    require(result.returncode == 0, "temurin-extract")
    require([p.name for p in staging.iterdir()] == [temurin["archive_root"]], "temurin-extract")
    jdk = work / "jdk"
    (staging / temurin["archive_root"]).rename(jdk)
    staging.rmdir()
    require((jdk / "bin" / "java").is_file() and (jdk / "release").is_file(), "temurin-extract")
    return jdk


def authenticate_maven(maven: dict, wrapper: dict, files: dict, work: Path) -> None:
    require(sha256_file(files["maven-distribution"]) == maven["sha256"], "maven-checksum")
    properties = dict(line.split("=", 1) for line in wrapper["properties"])
    require(properties.get("distributionSha256Sum") == maven["sha256"], "maven-checksum")
    require(maven["signer_fingerprint"] in key_fingerprints(work, files["apache-keys"], "maven-key"), "maven-key")
    gpg_verify(work, "maven", files["apache-keys"], files["maven-signature"], files["maven-distribution"],
               maven["signer_fingerprint"], "maven-signature")


def authenticate_wrapper(maven: dict, wrapper: dict, files: dict, source: Path, work: Path) -> None:
    require(sha256_file(files["wrapper-distribution"]) == wrapper["sha256"], "wrapper-checksum")
    require(wrapper["signer_fingerprint"] in key_fingerprints(work, files["apache-keys"], "wrapper-key"),
            "wrapper-key")
    gpg_verify(work, "wrapper", files["apache-keys"], files["wrapper-signature"], files["wrapper-distribution"],
               wrapper["signer_fingerprint"], "wrapper-signature")
    with zipfile.ZipFile(files["wrapper-distribution"]) as archive:
        published_unix = archive.read("mvnw")
        published_windows = archive.read("mvnw.cmd")
    require((source / "mvnw").read_bytes() == published_unix, "wrapper-script")
    # The repository stores text with LF line endings; Apache publishes mvnw.cmd with CRLF.
    # The only accepted difference is that exact conversion.
    require(b"\n" not in published_windows.replace(b"\r\n", b""), "wrapper-script")
    require((source / "mvnw.cmd").read_bytes() == published_windows.replace(b"\r\n", b"\n"), "wrapper-script")
    expected = ("\n".join(wrapper["properties"]) + "\n").encode("ascii")
    require((source / ".mvn/wrapper/maven-wrapper.properties").read_bytes() == expected, "wrapper-properties")
    properties = dict(line.split("=", 1) for line in wrapper["properties"])
    require(properties.get("wrapperVersion") == wrapper["version"], "wrapper-properties")
    require(properties.get("distributionType") == "only-script", "wrapper-properties")
    require(properties.get("distributionUrl") == maven["wrapper_distribution_url"], "wrapper-properties")
    require(sorted(p.name for p in (source / ".mvn").rglob("*")) == ["maven-wrapper.properties", "wrapper"],
            "wrapper-properties")


def maven_runtime_identity(files: dict, maven: dict, muh: Path) -> None:
    """The distribution the wrapper installed must equal the authenticated zip exactly."""
    homes = [p for p in (muh / "wrapper" / "dists").glob("*/*") if p.is_dir()]
    require(len(homes) == 1, "maven-runtime")
    home = homes[0]
    require(sorted(p.name for p in muh.iterdir()) == ["wrapper"], "maven-runtime")
    require((home / "mvnw.url").read_text(encoding="ascii").strip() == maven["wrapper_distribution_url"],
            "maven-runtime")
    expected = {}
    prefix = f"apache-maven-{maven['version']}/"
    with zipfile.ZipFile(files["maven-distribution"]) as archive:
        for info in archive.infolist():
            require(info.filename.startswith(prefix), "maven-runtime")
            rel = info.filename[len(prefix):]
            if rel and not info.is_dir():
                expected[rel] = hashlib.sha256(archive.read(info)).hexdigest()
    actual = {}
    for path in home.rglob("*"):
        rel = path.relative_to(home).as_posix()
        if path.is_symlink():
            raise Fail("maven-runtime")
        if path.is_file() and rel != "mvnw.url":
            actual[rel] = sha256_file(path)
    require(actual == expected, "maven-runtime")


# ----------------------------------------------------------------------------- sandbox


def sandbox(work: Path, mounts: list[tuple[str, Path, str]], argv: list[str], *, network: bool,
            env: dict, log: Path) -> int:
    """Run argv in a bubblewrap sandbox holding only the named system paths and /fg mounts."""
    etc = work / "sandbox-etc"
    if not etc.exists():
        etc.mkdir(mode=0o700)
        uid, gid = os.getuid(), os.getgid()
        (etc / "passwd").write_text(f"fg:x:{uid}:{gid}:fg:/fg/home:/usr/bin/sh\n", encoding="ascii")
        (etc / "group").write_text(f"fg:x:{gid}:\n", encoding="ascii")
    stdlib = sysconfig.get_paths()["stdlib"]
    require(stdlib.startswith("/usr/lib/python3"), "sandbox")
    system = ["/usr/bin", "/usr/lib/x86_64-linux-gnu", "/usr/lib64", "/usr/lib/locale", stdlib]
    if network:
        system += ["/etc/resolv.conf", "/etc/hosts", "/etc/nsswitch.conf", "/etc/ssl", "/usr/share/ca-certificates"]
        system += [p for p in ("/usr/lib/ssl",) if Path(p).exists()]
    command = ["bwrap", "--unshare-user", "--unshare-ipc", "--unshare-pid", "--unshare-uts",
               "--unshare-cgroup-try", "--die-with-parent", "--new-session", "--clearenv"]
    if not network:
        command.append("--unshare-net")
    command += ["--proc", "/proc", "--dev", "/dev", "--tmpfs", "/tmp", "--dir", "/etc", "--dir", "/fg",
                "--symlink", "usr/bin", "/bin", "--symlink", "usr/lib", "/lib", "--symlink", "usr/lib64", "/lib64"]
    for path in system:
        require(Path(path).exists(), "sandbox")
        command += ["--ro-bind", path, path]
    if Path("/etc/ld.so.cache").exists():
        command += ["--ro-bind", "/etc/ld.so.cache", "/etc/ld.so.cache"]
    command += ["--ro-bind", str(etc / "passwd"), "/etc/passwd", "--ro-bind", str(etc / "group"), "/etc/group"]
    for kind, host, target in mounts:
        command += ["--bind" if kind == "rw" else "--ro-bind", str(host), target]
    for key, value in env.items():
        command += ["--setenv", key, value]
    command += ["--chdir", "/fg/src", "--"] + argv
    return run(command, "sandbox", env=tool_env(work), log=log).returncode


def copy_source(source: Path, dest: Path) -> None:
    shutil.copytree(source, dest, symlinks=True)


def cold_build(work: Path, source: Path, jdk: Path) -> tuple[Path, Path, Path]:
    src, main, muh, home = work / "cold-src", work / "cold-main", work / "cold-muh", work / "cold-home"
    copy_source(source, src)
    for directory in (main, muh, home):
        directory.mkdir(mode=0o700)
    env = dict(SANDBOX_ENV, MAVEN_ARGS="--strict-checksums")
    mounts = [("ro", jdk, "/fg/jdk"), ("rw", src, "/fg/src"), ("rw", main, "/fg/main"),
              ("rw", muh, "/fg/muh"), ("rw", home, "/fg/home")]
    code = sandbox(work, mounts, ["./mvnw", "-B", "-ntp", "--strict-checksums", "-Dmaven.repo.local=/fg/main",
                                  "clean", "verify"], network=True, env=env, log=work / "logs" / "cold-build.log")
    require(code == 0, "cold-build")
    require(not any(home.iterdir()), "cold-build-home")
    return main, src / INVOKER_REPOSITORY, muh


# ----------------------------------------------------------------------------- closure


def classify(repository: Path, main_pins: dict | None) -> dict:
    """Return {path: (sha1, sha256)} for Central-downloaded closure files, failing on anything unclassified."""
    closure = {}
    for path in sorted(repository.rglob("*")):
        if path.is_symlink() or not (path.is_file() or path.is_dir()):
            raise Fail("closure-unclassified")
        if path.is_dir():
            continue
        rel = path.relative_to(repository).as_posix()
        name = path.name
        if name in BOOKKEEPING_NAMES or name.endswith(".lastUpdated"):
            continue
        if name.endswith(".sha1"):
            require(Path(str(path)[:-5]).is_file(), "closure-unclassified")
            continue
        checksum = Path(str(path) + ".sha1")
        if checksum.is_file():
            words = checksum.read_text(encoding="ascii", errors="replace").split()
            require(bool(words), "closure-checksum")
            central = words[0].lower()
            require(central == sha1_file(path), "closure-checksum")
            closure[rel] = (central, sha256_file(path))
        elif main_pins is not None and rel.startswith(PROJECT_ARTIFACT_PREFIXES):
            continue  # built by this reactor and installed by Invoker
        elif main_pins is not None and rel in main_pins and main_pins[rel][1] == sha256_file(path):
            continue  # reactor dependency installed by Invoker from the authenticated main closure
        else:
            raise Fail("closure-unclassified")
    return closure


def compare_closure(manifest: dict, main_repo: Path, invoker_repo: Path) -> None:
    pins = {name: {e[0]: (e[1], e[2]) for e in manifest["closure"][name]} for name in ("main", "invoker")}
    require(classify(main_repo, None) == pins["main"], "closure-mismatch-main")
    require(classify(invoker_repo, pins["main"]) == pins["invoker"], "closure-mismatch-invoker")


def materialize_closure(manifest: dict, name: str, repository: Path, dest: Path, omit: str | None = None) -> None:
    """Copy exactly the pinned files (no checksum or bookkeeping files) and re-check each against its pin."""
    for rel, sha1, sha256 in manifest["closure"][name]:
        if rel == omit:
            continue
        target = dest / rel
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(repository / rel, target)
        require(sha256_file(target) == sha256 and sha1_file(target) == sha1, "closure-copy")


def verify_closure_copy(manifest: dict, name: str, root: Path) -> None:
    expected = {e[0]: e[2] for e in manifest["closure"][name]}
    actual = {p.relative_to(root).as_posix(): sha256_file(p) for p in root.rglob("*") if p.is_file()}
    require(actual == expected and not any(p.is_symlink() for p in root.rglob("*")), "reverify-closure")


# ----------------------------------------------------------------------------- isolation


def distro_isolation(source: Path, work: Path) -> list[str]:
    """Distribution-level effects that only the configured qualification distribution satisfies."""
    results = []

    def check(name: str, ok: bool) -> None:
        results.append(name)
        require(ok, f"distro-{name}")

    release = Path("/proc/sys/kernel/osrelease").read_text(encoding="ascii", errors="replace")
    check("wsl2-kernel", "microsoft-standard-WSL2" in release)
    config = configparser.ConfigParser(strict=False, interpolation=None)
    wsl_conf = Path("/etc/wsl.conf")
    config.read_string(wsl_conf.read_text(encoding="utf-8") if wsl_conf.is_file() else "")

    def setting(section: str, key: str) -> str:
        return config.get(section, key, fallback="").strip().strip('"').lower()

    check("wsl-conf", setting("automount", "enabled") == "false" and setting("interop", "enabled") == "false"
          and setting("interop", "appendWindowsPath") == "false")
    mounts = []
    for line in Path("/proc/self/mountinfo").read_text(encoding="utf-8", errors="replace").splitlines():
        fields = line.split(" - ", 1)[1].split()
        mounts.append((fields[0], fields[1] if len(fields) > 1 else ""))
    drive = any(fstype == "drvfs" or (fstype in ("9p", "virtiofs") and len(src) >= 2 and src[1] == ":")
                for fstype, src in mounts)
    check("drive-mounts", not drive)
    # Interop is ineffective (Human decision, #339): a Windows-format stub fails with Exec format error or
    # exactly WSL's own launch refusal; WSL_INTEROP is unset; the only interop socket is the distribution
    # init's own; wsl.conf is checked above. Every other outcome, including a timeout, fails closed.
    stub = work / "interop-stub.exe"
    stub.write_bytes(b"MZ" + bytes(126))
    stub.chmod(0o700)
    try:
        result = subprocess.run([str(stub)], capture_output=True, timeout=20, env=tool_env(work))
        refused = (result.returncode == 1 and not result.stdout and re.fullmatch(
            rb"<3>WSL \(\d+ - [^)\n]*\) ERROR: UtilAcceptVsock:\d+: accept4 failed 110\n?", result.stderr) is not None)
    except OSError as error:
        refused = error.errno == errno.ENOEXEC
    except subprocess.TimeoutExpired:
        refused = False
    stub.unlink()
    wsl_run = Path("/run/WSL")
    sockets = sorted(os.listdir(wsl_run)) if wsl_run.is_dir() and not wsl_run.is_symlink() else None
    own_socket = sockets == ["1_interop"] and stat.S_ISSOCK((wsl_run / "1_interop").lstat().st_mode)
    check("interop", refused and "WSL_INTEROP" not in os.environ and own_socket)
    check("windows-path", not any(p.startswith("/mnt/") for p in os.environ.get("PATH", "").split(":")))
    home = Path.home()
    sensitive = [".git-credentials", ".ssh", ".netrc", ".m2", ".docker", ".config/gh", ".gnupg"]
    found = any((home / name).exists() for name in sensitive)
    for root in {home, source}:
        for current, dirs, files in os.walk(root, onerror=walk_error):
            if ".git" in dirs or ".git" in files:
                found = True
            dirs[:] = [d for d in dirs if d != ".git"]
    check("credentials-and-clones", not found)
    return results


def outside_addresses(work: Path) -> list[str]:
    """Gateway and resolver addresses seen outside the sandbox (Windows host side under WSL NAT)."""
    addresses = set()
    for line in Path("/proc/net/route").read_text(encoding="ascii").splitlines()[1:]:
        fields = line.split()
        if len(fields) > 2 and fields[1] == "00000000" and fields[2] != "00000000":
            addresses.add(socket.inet_ntoa(int(fields[2], 16).to_bytes(4, "little")))
    resolv = Path("/etc/resolv.conf")
    if resolv.exists():
        for line in resolv.read_text(encoding="utf-8", errors="replace").splitlines():
            fields = line.split()
            if len(fields) == 2 and fields[0] == "nameserver" and ":" not in fields[1]:
                addresses.add(fields[1])
    return sorted(a for a in addresses if not a.startswith("127."))


PROBE = r'''
import errno, json, os, re, socket, subprocess, sys
spec = json.loads(sys.argv[1])
results = {}
def mounts():
    allowed = set(spec["mounts"])
    for line in open("/proc/self/mountinfo", encoding="utf-8", errors="replace"):
        point, fstype = line.split()[4], line.split(" - ", 1)[1].split()[0]
        if fstype in ("9p", "drvfs", "virtiofs", "nfs", "nfs4", "cifs", "smb3") or fstype.startswith("fuse"):
            return False
        if point not in allowed and not point.startswith(("/dev/", "/proc/")):
            return False
    return True
def interop():
    if "WSL_INTEROP" in os.environ or os.path.exists("/run") or os.path.exists("/mnt"):
        return False
    stub = "/tmp/fg-interop-stub.exe"
    with open(stub, "wb") as handle:
        handle.write(b"MZ" + bytes(126))
    os.chmod(stub, 0o700)
    try:
        result = subprocess.run([stub], capture_output=True, timeout=20)
    except OSError as error:
        return error.errno == errno.ENOEXEC
    except subprocess.TimeoutExpired:
        return False
    finally:
        os.unlink(stub)
    # WSL's /init handler refuses in this PID namespace before any launch; anything else fails closed.
    return result.returncode == 1 and not result.stdout and re.fullmatch(
        rb"<3>WSL \(\d+ - [^)\n]*\) ERROR: UtilGetPpid:\d+: Failed to parse: /proc/1/stat, content: [^\n]*\n?",
        result.stderr) is not None
def filesystem():
    if sorted(os.listdir("/")) != sorted(["bin", "dev", "etc", "fg", "lib", "lib64", "proc", "tmp", "usr"]):
        return False
    if sorted(os.listdir("/etc")) != sorted(spec["etc"]) or os.listdir("/tmp"):
        return False
    if sorted(os.listdir("/fg")) != sorted(["home", "inv", "jdk", "main", "muh", "probe.py", "src"]):
        return False
    for current, dirs, files in os.walk("/fg"):
        if ".git" in dirs or ".git" in files:
            return False
        if current.startswith("/fg/src") and "target" in dirs:
            return False
    return True
def maven_cache():
    if os.listdir("/fg/home") or os.listdir("/fg/muh") != ["wrapper"] or os.listdir("/fg/muh/wrapper") != ["dists"]:
        return False
    return not any(os.path.exists(os.path.join(p, ".m2")) for p in ("/", "/fg", "/tmp"))
def network():
    with open("/proc/net/dev") as handle:
        names = [line.split(":")[0].strip() for line in handle.readlines()[2:]]
    if names != ["lo"]:
        return False
    try:
        socket.getaddrinfo("repo.maven.apache.org", 443)
        return False
    except OSError:
        pass
    targets = [(a, 443) for a in spec["central"]] + [(a, p) for a in spec["outside"] for p in (53, 135, 445)]
    targets += [("127.0.0.1", 135), ("127.0.0.1", 445)]
    for address, port in targets:
        try:
            socket.create_connection((address, port), timeout=5).close()
            return False
        except OSError:
            pass
    return True
def environment():
    if dict(os.environ) != dict(spec["env"], PWD="/fg/src"):  # bwrap sets PWD for --chdir
        return False
    if any("proxy" in key.lower() for key in os.environ):
        return False
    return os.environ["PATH"].split(":") == ["/fg/jdk/bin", "/usr/bin"]
def executables():
    import shutil
    if shutil.which("java") != "/fg/jdk/bin/java":
        return False
    return not any(os.path.lexists(os.path.join("/usr/bin", n)) for n in ("java", "javac", "mvn", "mvnd"))
for name, probe in [("mounts", mounts), ("interop", interop), ("filesystem", filesystem),
                    ("maven-cache", maven_cache), ("network", network), ("environment", environment),
                    ("executables", executables)]:
    try:
        results[name] = bool(probe())
    except Exception:
        results[name] = False
sys.stdout.write("fixtureguard-isolation " + json.dumps(results, sort_keys=True) + "\n")
sys.stdout.flush()
if not all(results.values()):
    sys.exit(%d)
os.execv("./mvnw", ["./mvnw"] + spec["maven"])
''' % PROBE_EXIT


def offline_build(work: Path, name: str, source: Path, jdk: Path, muh: Path, main: Path, invoker: Path,
                  addresses: dict, home: Path | None = None) -> tuple[int, dict, Path]:
    """Fresh copies; isolation probe by effect; then the real `./mvnw -o clean verify` without network."""
    root = work / name
    root.mkdir(mode=0o700)
    src = root / "src"
    copy_source(source, src)
    if home is None:
        home = root / "home"
        home.mkdir()
    probe = root / "probe.py"
    probe.write_text(PROBE, encoding="ascii")
    env = dict(SANDBOX_ENV, MAVEN_ARGS="--offline")
    maven = ["-B", "-ntp", "-o", "-Dmaven.repo.local=/fg/main", "-Dinvoker.mavenOpts=-Dmaven.repo.local.tail=/fg/inv",
             "clean", "verify"]
    mounts = [("ro", jdk, "/fg/jdk"), ("ro", muh, "/fg/muh"), ("rw", main, "/fg/main"), ("ro", invoker, "/fg/inv"),
              ("rw", home, "/fg/home"), ("rw", src, "/fg/src"), ("ro", probe, "/fg/probe.py")]
    etc = ["group", "passwd"] + (["ld.so.cache"] if Path("/etc/ld.so.cache").exists() else [])
    allowed = ["/", "/tmp", "/etc/passwd", "/etc/group", "/etc/ld.so.cache", "/proc", "/dev",
               "/usr/bin", "/usr/lib/x86_64-linux-gnu", "/usr/lib64", "/usr/lib/locale", sysconfig.get_paths()["stdlib"]]
    allowed += [target for _, _, target in mounts]
    spec = {"central": addresses["central"], "outside": addresses["outside"], "env": env, "etc": etc,
            "mounts": allowed, "maven": maven}
    code = sandbox(work, mounts, ["/usr/bin/python3", "-I", "-S", "/fg/probe.py", json.dumps(spec, sort_keys=True)],
                   network=False, env=env, log=root / "build.log")
    # The probe writes its result as the first log line before Maven starts; later output cannot change it.
    with (root / "build.log").open("rb") as handle:
        first = handle.readline().decode("ascii", errors="replace")
    marker = "fixtureguard-isolation "
    isolation = json.loads(first[len(marker):]) if first.startswith(marker) else {}
    return code, isolation, root


def invoker_summary_ok(log: Path, source: Path) -> bool:
    count = len(list(source.glob(f"{INVOKER_PROJECTS.as_posix()}/*/pom.xml")))
    text = log.read_text(encoding="utf-8", errors="replace")
    return count > 0 and f"Passed: {count}, Failed: 0, Errors: 0, Skipped: 0" in text and "BUILD SUCCESS" in text


# ----------------------------------------------------------------------------- controls


def controls(manifest: dict, files: dict, source: Path, work: Path, jdk: Path, muh: Path, closure: Path,
             addresses: dict) -> list[str]:
    lines = []
    control_root = work / "controls"
    control_root.mkdir(mode=0o700)

    def expect_fail(category: str, action) -> bool:
        try:
            action()
        except Fail as failure:
            return failure.category == category
        return False

    # C1: a substituted authenticated prerequisite (Maven distribution with one changed byte).
    c1 = dict(files)
    c1["maven-distribution"] = control_root / "c1-maven.zip"
    data = bytearray(files["maven-distribution"].read_bytes())
    data[len(data) // 2] ^= 0x01
    c1["maven-distribution"].write_bytes(bytes(data))
    ok = expect_fail("maven-checksum", lambda: authenticate_maven(manifest["maven"], manifest["wrapper"], c1, work))
    missing = dict(files, **{"maven-signature": control_root / "c1-absent.asc"})
    ok = ok and expect_fail("maven-signature",
                            lambda: authenticate_maven(manifest["maven"], manifest["wrapper"], missing, work))
    lines.append(f"control C1-substituted-or-missing-prerequisite {'expected-red' if ok else 'WRONG'} "
                 "owner=maven-authentication")
    require(ok, "control-C1")

    # C2: incomplete dynamic provider resolution (surefire JUnit Platform provider absent from the main closure).
    main = control_root / "c2-main"
    materialize_closure(manifest, "main", closure / "main", main, omit=CONTROL_PROVIDER)
    code, isolation, root = offline_build(control_root, "c2", source, jdk, muh, main, closure / "invoker", addresses)
    text = (root / "build.log").read_text(encoding="utf-8", errors="replace")
    ok = (code not in (0, PROBE_EXIT) and isolation and all(isolation.values())
          and any(l.startswith("[ERROR]") and "surefire-junit-platform" in l for l in text.splitlines()))
    lines.append(f"control C2-incomplete-provider {'expected-red' if ok else 'WRONG'} owner=offline-build-surefire")
    require(ok, "control-C2")

    # C3: the separate Invoker repository lacks an artifact that only nested builds resolve from it.
    invoker = control_root / "c3-invoker"
    materialize_closure(manifest, "invoker", closure / "invoker", invoker, omit=CONTROL_INVOKER)
    main = control_root / "c3-main"
    materialize_closure(manifest, "main", closure / "main", main)
    code, isolation, root = offline_build(control_root, "c3", source, jdk, muh, main, invoker, addresses)
    nested = root / "src" / INVOKER_SETUP_LOG
    ok = (code not in (0, PROBE_EXIT) and isolation and all(isolation.values()) and nested.is_file()
          and any(l.startswith("[ERROR]") and "maven-compiler-plugin" in l and "3.15.0" in l
                  for l in nested.read_text(encoding="utf-8", errors="replace").splitlines())
          and re.search(r"FixturePrivacyLint CLI \.+ SUCCESS", (root / "build.log").read_text(encoding="utf-8",
                                                                                         errors="replace")))
    lines.append(f"control C3-invoker-repository-gap {'expected-red' if ok else 'WRONG'} owner=invoker-nested-build")
    require(ok, "control-C3")

    # C4: an ambient Maven cache holding the full closure is visible to the build.
    main = control_root / "c4-main"
    materialize_closure(manifest, "main", closure / "main", main, omit=CONTROL_PROVIDER)
    home = control_root / "c4-home"
    materialize_closure(manifest, "main", closure / "main", home / ".m2" / "repository")
    code, isolation, _ = offline_build(control_root, "c4", source, jdk, muh, main, closure / "invoker", addresses,
                                       home=home)
    ok = code == PROBE_EXIT and isolation.get("maven-cache") is False and \
        all(v for k, v in isolation.items() if k != "maven-cache")
    lines.append(f"control C4-ambient-maven-cache {'expected-red' if ok else 'WRONG'} owner=isolation-probe")
    require(ok, "control-C4")

    # C5: an unauthenticated runtime supplied with matching self-computed hashes.
    forged = control_root / "c5-jdk.tar.gz"
    forged.write_bytes(files["temurin-archive"].read_bytes() + b"\0")
    forged_sha = sha256_file(forged)
    checksum = control_root / "c5-jdk.sha256.txt"
    checksum.write_text(f"{forged_sha}  {manifest['temurin']['archive_name']}\n", encoding="ascii")
    c5 = dict(files, **{"temurin-archive": forged, "temurin-checksum": checksum})
    temurin = dict(manifest["temurin"], sha256=forged_sha)
    ok = expect_fail("temurin-signature", lambda: authenticate_temurin(temurin, c5, work))
    lines.append(f"control C5-self-hashed-runtime {'expected-red' if ok else 'WRONG'} owner=temurin-signature")
    require(ok, "control-C5")
    return lines


# ----------------------------------------------------------------------------- main


def load_manifest() -> dict:
    manifest = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    require(manifest.get("schema") == MANIFEST_SCHEMA, "manifest")
    return manifest


def preconditions(source: Path, work: Path) -> None:
    require(sys.version_info >= (3, 10) and sys.flags.isolated, "preconditions")
    require((source / "mvnw").is_file() and (source / "pom.xml").is_file(), "preconditions")
    require(Path(__file__).resolve().parent == (source / "scripts").resolve(), "preconditions")
    require(not (source / ".git").exists(), "preconditions")
    require(not any(source.rglob("target")), "preconditions")
    for tool in ("bwrap", "curl", "gpg", "tar", "unzip"):
        require(shutil.which(tool, path="/usr/bin") is not None, "preconditions")
    require(not work.exists() and work.parent.is_dir(), "preconditions")
    require(not work.resolve().is_relative_to(source.resolve()), "preconditions")
    work.mkdir(mode=0o700)
    (work / "logs").mkdir()


def qualify(source: Path, work: Path, lines: list[str], state: dict) -> None:
    manifest = load_manifest()
    lines.append(f"manifest-sha256 {sha256_file(MANIFEST_PATH)}")
    lines.append(f"owner-sha256 {sha256_file(Path(__file__).resolve())}")

    def step(name: str) -> None:
        state["step"] = name

    step("preconditions")
    preconditions(source, work)
    source_digest = tree_digest(source)
    lines.append("step preconditions pass")

    step("acquisition")
    files = acquire(manifest, work)
    try:
        central = socket.getaddrinfo("repo.maven.apache.org", 443, socket.AF_INET)
    except OSError:
        raise Fail("acquisition") from None
    addresses = {"central": sorted({entry[4][0] for entry in central})}
    lines.append("step acquisition pass")

    step("temurin-authentication")
    authenticate_temurin(manifest["temurin"], files, work)
    jdk = extract_temurin(manifest["temurin"], files["temurin-archive"], work)
    jdk_digest = tree_digest(jdk)
    lines.append(f"step temurin-authentication pass sha256={manifest['temurin']['sha256']} "
                 f"key={manifest['temurin']['key_fingerprint']}")

    step("maven-authentication")
    authenticate_maven(manifest["maven"], manifest["wrapper"], files, work)
    lines.append(f"step maven-authentication pass sha256={manifest['maven']['sha256']} "
                 f"key={manifest['maven']['signer_fingerprint']}")

    step("wrapper-authentication")
    authenticate_wrapper(manifest["maven"], manifest["wrapper"], files, source, work)
    lines.append(f"step wrapper-authentication pass sha256={manifest['wrapper']['sha256']} "
                 f"key={manifest['wrapper']['signer_fingerprint']}")
    download_digests = {name: sha256_file(path) for name, path in files.items()}

    step("cold-build")
    main_repo, invoker_repo, muh = cold_build(work, source, jdk)
    require(invoker_summary_ok(work / "logs" / "cold-build.log", source), "cold-build-invoker")
    maven_runtime_identity(files, manifest["maven"], muh)
    muh_digest = tree_digest(muh)
    lines.append("step cold-build pass")

    step("closure-comparison")
    compare_closure(manifest, main_repo, invoker_repo)
    closure = work / "closure"
    materialize_closure(manifest, "main", main_repo, closure / "main")
    materialize_closure(manifest, "invoker", invoker_repo, closure / "invoker")
    closure_digest = hashlib.sha256(json.dumps(manifest["closure"], sort_keys=True).encode()).hexdigest()
    lines.append(f"step closure-comparison pass main={len(manifest['closure']['main'])} "
                 f"invoker={len(manifest['closure']['invoker'])} pins-sha256={closure_digest}")

    step("isolation")
    for name in distro_isolation(source, work):
        lines.append(f"isolation distro-{name} pass")
    addresses["outside"] = outside_addresses(work)

    step("offline-build")
    main_copy = work / "offline-main"
    materialize_closure(manifest, "main", closure / "main", main_copy)
    code, isolation, root = offline_build(work, "offline", source, jdk, muh, main_copy, closure / "invoker",
                                          addresses)
    for name in sorted(isolation):
        lines.append(f"isolation sandbox-{name} {'pass' if isolation[name] else 'FAIL'}")
    require(len(isolation) == 7 and all(isolation.values()), "isolation-sandbox")
    require(code == 0 and invoker_summary_ok(root / "build.log", source), "offline-build")
    lines.append("step offline-build pass")

    step("expected-red-controls")
    lines.extend(controls(manifest, files, source, work, jdk, muh, closure, addresses))
    lines.append("step expected-red-controls pass")

    step("reverification")
    require(all(sha256_file(path) == download_digests[name] for name, path in files.items()), "reverify-downloads")
    authenticate_temurin(manifest["temurin"], files, work)
    authenticate_maven(manifest["maven"], manifest["wrapper"], files, work)
    authenticate_wrapper(manifest["maven"], manifest["wrapper"], files, source, work)
    require(tree_digest(jdk) == jdk_digest, "reverify-jdk")
    require(tree_digest(muh) == muh_digest, "reverify-maven-runtime")
    maven_runtime_identity(files, manifest["maven"], muh)
    verify_closure_copy(manifest, "main", closure / "main")
    verify_closure_copy(manifest, "invoker", closure / "invoker")
    require(tree_digest(source) == source_digest, "reverify-source")
    require(load_manifest() == manifest, "reverify-manifest")
    lines.append("step reverification pass")


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        sys.stderr.write("usage: first-ga-java-maven-prerequisites.py <new-work-directory>\n")
        return 2
    source, work = Path.cwd(), Path(argv[1]).absolute()
    lines = [EVIDENCE_SCHEMA]
    state = {"step": "start"}
    try:
        qualify(source, work, lines, state)
        lines.append("result complete")
        code = 0
    except Fail as failure:
        lines.append(f"result failed step={state['step']} category={failure.category}")
        code = 1
    except BaseException:  # never print input-bearing details
        lines.append(f"result failed step={state['step']} category=tool-error")
        code = 1
    text = "\n".join(lines) + "\n"
    sys.stdout.write(text)
    if work.is_dir() and (work / "logs").is_dir():
        (work / "evidence.txt").write_text(text, encoding="ascii")
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv))

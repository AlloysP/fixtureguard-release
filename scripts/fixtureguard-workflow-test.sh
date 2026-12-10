#!/usr/bin/env bash
set -euo pipefail
script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
python3 - "$script_dir/fixtureguard-workflow.py" <<'PY'
"""Independent interface examples: synthetic Git objects and REST wire records.

Expected categories and required permissions are specified here as test cases,
not calculated by a second implementation of the production validators.
"""
import base64
import copy
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.dont_write_bytecode = True
TOOL_PATH = Path(sys.argv.pop()).resolve()
module_spec = importlib.util.spec_from_file_location("workflow", TOOL_PATH)
wf = importlib.util.module_from_spec(module_spec)
sys.modules[module_spec.name] = wf
module_spec.loader.exec_module(wf)
REPO = {"name": "AlloysP/fixtureguard", "id": 1305693250}
API = "https://api.github.com/repos/AlloysP/fixtureguard"
STAMP = "2026-01-01T00:00:00Z"


def packed(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":")).encode()


def hashed(raw):
    return hashlib.sha256(raw).hexdigest()


def git(cwd, *args):
    return subprocess.run([shutil.which("git"), "-C", str(cwd), *args],
                          check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                          env={**os.environ, "GIT_CONFIG_NOSYSTEM": "1",
                               "GIT_CONFIG_GLOBAL": os.devnull}).stdout


class Wire:
    """Transport double only: returns supplied records without adjudicating them."""
    def __init__(self, responses):
        self.responses = responses
        self.calls = []

    def api(self, endpoint, cwd):
        self.calls.append((endpoint, cwd))
        response = self.responses[endpoint]
        if isinstance(response, Exception):
            raise response
        return copy.deepcopy(response)


class Qualification(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.owner = tempfile.TemporaryDirectory(prefix="fixtureguard-workflow-test-")
        cls.root = Path(cls.owner.name)
        cls.repo = cls.root / "source"
        cls.repo.mkdir()
        git(cls.repo, "init", "--initial-branch=main")
        git(cls.repo, "config", "user.name", "Synthetic Example")
        git(cls.repo, "config", "user.email", "fixture@example.invalid")
        git(cls.repo, "remote", "add", "origin", "https://github.com/AlloysP/fixtureguard.git")
        (cls.repo / "AGENTS.md").write_bytes(b"Synthetic policy. No product authority.\n")
        (cls.repo / "sample.txt").write_bytes(b"Synthetic observation.\n")
        git(cls.repo, "add", "AGENTS.md", "sample.txt")
        git(cls.repo, "commit", "-m", "Synthetic workflow fixture")
        cls.base = git(cls.repo, "rev-parse", "HEAD").decode().strip()
        cls.bin = cls.root / "bin"
        cls.bin.mkdir()
        cls.gh = cls.bin / "gh"
        # This executable is a synthetic REST wire server, not another runner.
        cls.gh.write_text('''#!/usr/bin/env python3
import json, os, sys
from pathlib import Path
root = Path(__file__).parent
if sys.argv[1:] == ["--version"]:
    print("gh version 2.0.0 (synthetic)")
    raise SystemExit(0)
prefix = ["api", "--hostname", "github.com", "--method", "GET", "--include",
          "-H", "Accept: application/vnd.github+json",
          "-H", "X-GitHub-Api-Version: 2022-11-28"]
if sys.argv[1:-1] != prefix:
    raise SystemExit(91)
endpoint = sys.argv[-1]
with (root / "calls.jsonl").open("a") as trace:
    trace.write(json.dumps([endpoint, os.getcwd()]) + "\\n")
responses = json.loads((root / "responses.json").read_text())
if endpoint not in responses:
    raise SystemExit(92)
raw = json.dumps(responses[endpoint], separators=(",", ":")).encode()
sys.stdout.buffer.write(b"HTTP/2.0 200 OK\\r\\nContent-Type: application/json; charset=utf-8\\r\\nContent-Length: "
                        + str(len(raw)).encode() + b"\\r\\n\\r\\n" + raw)
''')
        cls.gh.chmod(0o755)

    @classmethod
    def tearDownClass(cls):
        cls.owner.cleanup()

    def blob(self, path):
        raw = (self.repo / path).read_bytes()
        return {"kind": "git-blob", "repository": REPO, "commit": self.base,
                "path": path, "mode": "100644", "size": len(raw),
                "blob": git(self.repo, "rev-parse", self.base + ":" + path).decode().strip(),
                "sha256": hashed(raw)}

    def comment(self, number=81001, body="Synthetic body: π\n"):
        identity = {"id": number, "updated_at": STAMP, "body_sha256": hashed(body.encode())}
        ref = {"kind": "comment", "repository": REPO, "issue": {"number": 9001, "id": 90001},
               "comment": identity}
        obj = {"id": number, "url": API + "/issues/comments/" + str(number),
               "issue_url": API + "/issues/9001", "updated_at": STAMP, "body": body}
        return ref, obj

    def issue(self, body="Synthetic objective.\n", count=1):
        obj = {"id": 90001, "number": 9001, "url": API + "/issues/9001", "body": body,
               "title": "Synthetic objective", "state": "open", "updated_at": STAMP,
               "comments": count}
        ref = {"kind": "issue", "repository": REPO, "number": 9001, "id": 90001,
               "updated_at": STAMP, "body_sha256": hashed(body.encode()),
               "title_sha256": hashed(obj["title"].encode()), "state": "open", "comments": count}
        return ref, obj

    def setUp(self):
        git_path = Path(shutil.which("git")).resolve()
        self.spec = {
            "format": "fixtureguard.workflow.run.v1", "tool_sha256": hashed(TOOL_PATH.read_bytes()),
            "repository": REPO, "base": self.base, "checkout": str(self.repo),
            "root_policy": self.blob("AGENTS.md"), "objective": self.issue()[0],
            "contract": {}, "executables": {
                "git": {"path": str(git_path), "sha256": hashed(git_path.read_bytes())},
                "gh": {"path": str(self.gh), "sha256": hashed(self.gh.read_bytes())}},
            "transient_parent": str(self.root), "run_id": "synthetic", "phase": "acquire",
        }
        subjects = [
            ("source-read", "allow"), ("owned-state", "allow"), ("github-write", "deny"),
            ("repository-write", "deny"), ("protected-state", "deny"), ("shell", "deny"),
            ("retry", "deny"), ("human-gates", "deny"), ("readiness", "deny"),
            ("root-first", "require"), ("exact-identities", "require"),
            ("independent-observations", "require"), ("successful-cleanup", "require"),
        ]
        self.contract = {
            "format": "fixtureguard.workflow.contract.v1", "authority": "subordinate",
            "repository": REPO, "objective": {"number": 9001, "id": 90001}, "base": self.base,
            "tool_sha256": self.spec["tool_sha256"], "run_id": "synthetic",
            "policies": [self.spec["root_policy"]],
            "clauses": [{"id": name, "subject": name, "effect": effect} for name, effect in subjects],
            "supersession": [
                {"prior": "successful-cleanup", "action": "survive", "current": ["successful-cleanup"]},
                {"prior": "old-read", "action": "replace", "current": ["source-read"]},
            ],
            "introduced": [name for name, _ in subjects if name not in {"successful-cleanup", "source-read"}],
            "observations": [{"id": "positive", "source": self.blob("sample.txt"), "expect": "acquired"},
                             {"id": "independent", "source": self.blob("sample.txt"), "expect": "acquired"}],
            "phases": ["acquire", "admitted", "observed", "cleaned", "complete"],
        }
        self.prior = {
            "successful-cleanup": {"id": "successful-cleanup", "subject": "successful-cleanup", "effect": "require"},
            "old-read": {"id": "old-read", "subject": "source-read", "effect": "allow"},
        }
        self.publish()

    def publish(self):
        payload = packed(self.contract)
        outer = {"format": "fixtureguard.workflow.staged-comment.v1", "repository": REPO,
                 "issue_id": 90001, "comment_id": 81000, "record_id": "contract",
                 "payload_size": len(payload), "payload_sha256": hashed(payload),
                 "payload_base64": base64.b64encode(payload).decode()}
        self.contract_ref, self.contract_obj = self.comment(81000, packed(outer).decode())
        self.contract_ref.update(kind="staged-comment", record_id="contract",
                                 payload_size=len(payload), payload_sha256=hashed(payload))
        self.spec["contract"] = self.contract_ref
        self.migration = {"format": "fixtureguard.workflow.migration.v1",
                          "authority": "separately-authorized-task-migration",
                          "contract": self.contract_ref, "history": [{
                              "id": "prior", "role": "recovery", "source": self.comment(80000)[0],
                              "clauses": list(self.prior.values())}]}
        body = ("Synthetic objective.\n```fixtureguard-workflow-migration-v1\n"
                + packed(self.migration).decode() + "\n```\n")
        self.spec["objective"], self.issue_obj = self.issue(body)
        self.responses = {"repos/AlloysP/fixtureguard": {"id": 1305693250, "full_name": "AlloysP/fixtureguard", "default_branch": "main"},
                          "repos/AlloysP/fixtureguard/git/ref/heads/main": {"ref": "refs/heads/main", "object": {"type": "commit", "sha": self.base}},
                          "repos/AlloysP/fixtureguard/issues/9001": self.issue_obj,
                          "repos/AlloysP/fixtureguard/issues/comments/81000": self.contract_obj}
        (self.bin / "responses.json").write_bytes(packed(self.responses))
        (self.bin / "calls.jsonl").write_bytes(b"")

    def reject(self, reason, operation):
        with self.assertRaises(wf.Rejection) as caught:
            operation()
        self.assertEqual(str(caught.exception), reason)

    def validate(self, contract=None):
        return wf.operative_contract(packed(contract or self.contract), self.spec, self.prior)

    def cli(self, *arguments):
        return subprocess.run([sys.executable, str(TOOL_PATH), *arguments],
                              stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)

    def run_file(self):
        path = self.root / "run.json"
        path.write_bytes(packed(self.spec))
        return self.cli("--run-spec", str(path))

    def test_01_positive_real_cli_and_independent_observation_state(self):
        result = self.run_file()
        self.assertEqual((result.returncode, result.stderr), (0, b""))
        self.assertEqual(result.stdout, b'{"format":"fixtureguard.workflow.v1","phase":"complete","observations":2}\n')
        self.assertFalse((self.root / "fixtureguard-workflow-synthetic").exists())
        # Observe distinct state at the real process boundary, not only an enum.
        process = wf.Process(self.spec)
        seen = []
        original = process.git
        def record(args, cwd):
            if Path(cwd).name.startswith("observation-"):
                seen.append(cwd)
            return original(args, cwd)
        with patch.object(wf, "Process", return_value=process), patch.object(process, "git", side_effect=record):
            self.assertEqual(wf.execute(self.spec)["phase"], "complete")
        self.assertEqual({Path(item).name for item in seen}, {"observation-00", "observation-01"})

    def test_02_closed_run_spec_and_exact_run_path(self):
        wf.run_spec(self.spec)
        for field in ("run_id", "objective", "contract", "executables", "base"):
            value = copy.deepcopy(self.spec)
            del value[field]
            self.reject("invalid-spec", lambda: wf.run_spec(value))
        for field, value in (("argv", ["git", "status"]), ("command", "git status"),
                             ("endpoint", "alternate"), ("complete", True), ("override", True)):
            bad = {**self.spec, field: value}
            self.reject("invalid-spec", lambda: wf.run_spec(bad))
        for raw in (b'{"base":1,"base":2}', b'{"x":{"id":1,"id":1}}', b'{"x":NaN}', b'\xef\xbb\xbf{}'):
            self.reject("invalid-spec", lambda: wf.decode_json(raw))
        for args in ((), ("--run-spec",), ("--run-spec", "x", "--run-spec", "x"),
                     ("--run-spec=x",), ("--command", "git status")):
            result = self.cli(*args)
            self.assertEqual((result.returncode, result.stdout, result.stderr),
                             (2, b"", b"fixtureguard.workflow.v1: invalid-invocation\n"))
        duplicate = copy.deepcopy(self.contract)
        duplicate["observations"][1]["id"] = "positive"
        self.reject("invalid-contract", lambda: self.validate(duplicate))

    def test_03_identity_class_and_git_completeness(self):
        process = wf.Process(self.spec)
        source = self.blob("sample.txt")
        self.assertEqual(wf.Sources(process, self.base, self.repo).acquire(source).body,
                         b"Synthetic observation.\n")
        for field, value, reason in (("repository", {"name": "example/elsewhere", "id": 1}, "source-identity"),
                                     ("path", "absent.txt", "source-identity"),
                                     ("blob", "a" * 40, "source-identity"),
                                     ("size", 1, "source-incomplete"),
                                     ("sha256", "a" * 64, "source-stale"),
                                     ("commit", "a" * 40, "source-stale"),
                                     ("kind", "search-hit", "source-class")):
            changed = {**source, field: value}
            self.reject(reason, lambda: wf.Sources(process, self.base, self.repo).acquire(changed))
        changed = {**self.spec, "root_policy": self.spec["objective"]}
        self.reject("source-class", lambda: wf.run_spec(changed))

    def test_04_issue_and_comment_body_are_not_envelopes(self):
        ref, obj = self.issue()
        comment, comment_obj = self.comment()
        wire = Wire({"repos/AlloysP/fixtureguard/issues/9001": (obj, {}),
                     "repos/AlloysP/fixtureguard/issues/comments/81001": (comment_obj, {})})
        self.assertEqual(wf.Sources(wire, self.base, self.repo).acquire(ref).body, obj["body"].encode())
        self.assertEqual(wf.Sources(wire, self.base, self.repo).acquire(comment).body, "Synthetic body: π\n".encode())
        for key, value, reason in (("id", 90002, "source-identity"), ("number", 9002, "source-identity"),
                                   ("url", API + "/issues/9002", "source-identity"),
                                   ("body", packed(obj).decode(), "source-stale"),
                                   ("updated_at", "2026-01-02T00:00:00Z", "source-stale")):
            changed = Wire({"repos/AlloysP/fixtureguard/issues/9001": ({**obj, key: value}, {})})
            self.reject(reason, lambda: wf.Sources(changed, self.base, self.repo).acquire(ref))
        missing = dict(obj)
        del missing["body"]
        changed = Wire({"repos/AlloysP/fixtureguard/issues/9001": (missing, {})})
        self.reject("source-incomplete", lambda: wf.Sources(changed, self.base, self.repo).acquire(ref))
        bad = {**comment_obj, "issue_url": API + "/issues/9002"}
        wire.responses["repos/AlloysP/fixtureguard/issues/comments/81001"] = (bad, {})
        self.reject("source-identity", lambda: wf.Sources(wire, self.base, self.repo).acquire(comment))

    def collection(self):
        issue, obj = self.issue(count=101)
        pairs = [self.comment(82000 + i, "Synthetic %d" % i) for i in range(101)]
        ref = {"kind": "comments", "repository": REPO, "issue": issue,
               "records": [pair[0]["comment"] for pair in pairs]}
        prefix = "repos/AlloysP/fixtureguard/issues/9001/comments?per_page=100&page="
        responses = {"repos/AlloysP/fixtureguard/issues/9001": (obj, {}),
                     prefix + "1": ([pair[1] for pair in pairs[:100]],
                                     {b"link": ("<" + API + '/issues/9001/comments?per_page=100&page=2>; rel="next"').encode()}),
                     prefix + "2": ([pairs[-1][1]], {}), prefix + "3": ([], {})}
        return ref, prefix, responses

    def test_05_complete_same_resource_continuation_and_terminal_page(self):
        ref, prefix, responses = self.collection()
        wire = Wire(responses)
        result = wf.Sources(wire, self.base, self.repo).acquire(ref)
        self.assertEqual((len(result), result[-1]), (101, b"Synthetic 100"))
        self.assertEqual([endpoint for endpoint, _ in wire.calls][-3:],
                         [prefix + "1", prefix + "2", prefix + "3"])
        numeric = "https://api.github.com/repositories/1305693250/issues/9001/comments?per_page=100&page="
        numeric_responses = copy.deepcopy(responses)
        numeric_responses[prefix + "1"] = (responses[prefix + "1"][0],
            {b"link": ('<' + numeric + '2>; rel="next"').encode()})
        numeric_responses[prefix + "3"] = ([], {b"link": (
            '<' + numeric + '2>; rel="prev", <' + numeric + '2>; rel="last", <'
            + numeric + '1>; rel="first"').encode()})
        numeric_wire = Wire(numeric_responses)
        self.assertEqual(len(wf.Sources(numeric_wire, self.base, self.repo).acquire(ref)), 101)
        self.assertEqual([endpoint for endpoint, _ in numeric_wire.calls][-3:],
                         [prefix + "1", prefix + "2", prefix + "3"])
        for page, replacement, reason in (
            ("1", (responses[prefix + "1"][0][:-1], responses[prefix + "1"][1]), "source-incomplete"),
            ("1", (responses[prefix + "1"][0], {}), "source-continuation"),
            ("2", ([responses[prefix + "1"][0][0]], {}), "source-identity"),
            ("3", ([responses[prefix + "2"][0][0]], {}), "source-incomplete"),
        ):
            wire = Wire({**responses, prefix + page: replacement})
            self.reject(reason, lambda: wf.Sources(wire, self.base, self.repo).acquire(ref))
        for url in (API + "/issues/9002/comments?per_page=100&page=2",
                    API + "/issues/9001/comments?per_page=100&page=3",
                    "https://api.github.com/repositories/1305693251/issues/9001/comments?per_page=100&page=2",
                    "https://example.invalid/substitute"):
            wire = Wire({**responses, prefix + "1": (responses[prefix + "1"][0],
                         {b"link": ('<' + url + '>; rel="next"').encode()})})
            self.reject("source-continuation", lambda: wf.Sources(wire, self.base, self.repo).acquire(ref))
        duplicate = copy.deepcopy(ref)
        duplicate["records"][1] = duplicate["records"][0]
        self.reject("invalid-spec", lambda: wf.source_spec(duplicate, self.base))

    def test_06_failure_consumes_acquisition_without_fallback(self):
        ref, prefix, responses = self.collection()
        wire = Wire({**responses, prefix + "2": wf.Rejection("source-unavailable")})
        acquisition = wf.Sources(wire, self.base, self.repo)
        self.reject("source-unavailable", lambda: acquisition.acquire(ref))
        self.assertEqual(len(wire.calls), 3)
        self.reject("acquisition-consumed", lambda: acquisition.acquire(ref))
        self.assertEqual(len(wire.calls), 3)

    def test_07_staged_identity_lengths_frame_and_payload(self):
        def read(ref, obj):
            wire = Wire({"repos/AlloysP/fixtureguard/issues/9001": (self.issue_obj, {}),
                         "repos/AlloysP/fixtureguard/issues/comments/81000": (obj, {})})
            return wf.Sources(wire, self.base, self.repo).acquire(ref)
        self.assertEqual(read(self.contract_ref, self.contract_obj).body, packed(self.contract))
        # Bind each modified outer body first; stronger framing still must reject it.
        for key, value, reason in (("comment_id", 81001, "source-identity"),
                                   ("issue_id", 90002, "source-identity"),
                                   ("record_id", "different", "source-identity"),
                                   ("payload_size", 1, "source-incomplete"),
                                   ("payload_sha256", "a" * 64, "source-stale"),
                                   ("payload_base64", "!", "source-framing"),
                                   ("wrapper", "presentation", "source-framing")):
            outer = json.loads(self.contract_obj["body"])
            outer[key] = value
            obj = {**self.contract_obj, "body": packed(outer).decode()}
            ref = copy.deepcopy(self.contract_ref)
            ref["comment"]["body_sha256"] = hashed(obj["body"].encode())
            self.reject(reason, lambda: read(ref, obj))

    def test_08_fixed_non_shell_argv_and_executable_identity(self):
        process = wf.Process(self.spec)
        result = process.git(["-c", "workflow.synthetic=literal value", "config", "--get", "workflow.synthetic"], self.repo)
        self.assertEqual(result, b"literal value\n")
        self.reject("process-argv", lambda: process.call("git", "-c workflow.synthetic=value", self.repo))
        self.reject("process-argv", lambda: process.call("sh", ["-c", "true"], self.repo))
        bad = copy.deepcopy(self.spec)
        bad["executables"]["git"]["sha256"] = "a" * 64
        self.reject("unsupported-capability", lambda: wf.Process(bad).qualify())
        with patch.object(wf.subprocess, "run") as launch:
            launch.return_value = subprocess.CompletedProcess([], 0, b"ok", b"")
            process.call("git", ["--version"], self.repo)
            args, kwargs = launch.call_args
            self.assertEqual(args[0], [self.spec["executables"]["git"]["path"], "--version"])
            self.assertIs(kwargs["shell"], False)
            self.assertEqual(kwargs["cwd"], self.repo)

    def test_09_explicit_migration_and_stale_contract(self):
        prior = wf.migration_from(self.issue_obj["body"].encode(), self.spec)
        self.assertEqual(prior, self.prior)
        self.reject("not-migrated", lambda: wf.migration_from(b"Tool presence is not migration.\n", self.spec))
        self.reject("not-migrated", lambda: wf.migration_from((self.issue_obj["body"] * 2).encode(), self.spec))
        changed = copy.deepcopy(self.spec)
        changed["contract"]["record_id"] = "stale"
        self.reject("stale-contract", lambda: wf.migration_from(self.issue_obj["body"].encode(), changed))
        for key, value in (("base", "a" * 40), ("run_id", "other"), ("tool_sha256", "a" * 64)):
            changed = {**self.contract, key: value}
            self.reject("stale-contract", lambda: self.validate(changed))
        bad = copy.deepcopy(self.spec)
        bad["tool_sha256"] = "a" * 64
        self.reject("stale-tool", lambda: wf.execute(bad))

    def test_10_supersession_survival_and_rr0007_positive_conflicts(self):
        self.validate()
        missing = {**self.contract, "supersession": self.contract["supersession"][:-1]}
        self.reject("incomplete-supersession", lambda: self.validate(missing))
        missing = copy.deepcopy(self.contract)
        missing["supersession"][0]["current"] = ["absent"]
        self.reject("missing-obligation", lambda: self.validate(missing))
        for subject in ("github-write", "repository-write", "protected-state", "shell", "retry", "human-gates", "readiness"):
            bad = copy.deepcopy(self.contract)
            bad["clauses"].append({"id": "conflicting-positive", "subject": subject, "effect": "allow"})
            self.reject("authority-conflict", lambda: self.validate(bad))
        bad = {**self.contract, "authority": "superior"}
        self.reject("authority-conflict", lambda: self.validate(bad))
        bad = copy.deepcopy(self.contract)
        bad["clauses"][0]["subject"] = "source-reader"
        self.reject("invalid-contract", lambda: self.validate(bad))

    def test_11_owned_creation_cleanup_and_cleanup_failure(self):
        outside = self.root / "unowned-sentinel"
        outside.write_bytes(b"Synthetic unowned state.\n")
        owned = wf.OwnedState(self.root, "cleanup-test")
        owned.create()
        self.assertEqual(owned.path.stat().st_mode & 0o777, 0o700)
        owned.observation(0).joinpath("link").symlink_to(outside)
        owned.cleanup()
        self.assertTrue(outside.exists())
        self.assertFalse(owned.path.exists())
        owned.create()
        other = wf.OwnedState(self.root, "cleanup-test")
        self.reject("state-conflict", other.create)
        other.cleanup()
        self.assertTrue(owned.path.exists())
        with patch.object(wf.shutil, "rmtree", side_effect=OSError("synthetic")):
            self.reject("cleanup-failure", owned.cleanup)
        owned.cleanup()
        with patch.object(wf.OwnedState, "cleanup", side_effect=wf.Rejection("cleanup-failure")):
            self.reject("cleanup-failure", lambda: wf.execute(self.spec))
        # The test owns this entire temporary root; production never retries.
        shutil.rmtree(self.root / "fixtureguard-workflow-synthetic")

    def test_12_phases_wrong_green_and_failure_cleanup(self):
        phase = wf.Phase()
        self.reject("illegal-phase", lambda: phase.advance("complete"))
        for value in ("admitted", "observed", "cleaned", "complete"):
            phase.advance(value)
        self.reject("illegal-phase", lambda: phase.advance("complete"))
        bad = {**self.contract, "phases": ["acquire", "complete"]}
        self.reject("illegal-phase", lambda: self.validate(bad))
        self.contract["observations"][0]["source"]["sha256"] = "a" * 64
        self.contract["observations"][0]["expect"] = "source-stale"
        self.publish()
        self.assertEqual(wf.execute(self.spec)["phase"], "complete")
        self.contract["observations"][0]["expect"] = "source-incomplete"
        self.publish()
        result = self.run_file()
        self.assertEqual((result.returncode, result.stdout, result.stderr),
                         (2, b"", b"fixtureguard.workflow.v1: unexpected-observation\n"))
        self.assertFalse((self.root / "fixtureguard-workflow-synthetic").exists())

    def test_13_api_framing_rejects_partial_wrapped_and_duplicate_records(self):
        process = wf.Process(self.spec)
        def response(raw):
            with patch.object(process, "call", return_value=raw):
                return process.api("repos/AlloysP/fixtureguard", self.repo)
        self.assertEqual(response(b'HTTP/2.0 200 OK\r\nContent-Type: application/json\r\n\r\n{"id":1}')[0], {"id": 1})
        for raw, reason in (
            (b'HTTP/2.0 206 Partial\r\nContent-Type: application/json\r\n\r\n{}', "source-framing"),
            (b'HTTP/2.0 200 OK\r\nContent-Type: application/json\r\nContent-Length: 99\r\n\r\n{}', "source-incomplete"),
            (b'HTTP/2.0 200 OK\r\nContent-Type: application/json\r\n\r\n{"id":1,"id":2}', "source-framing"),
            (b'presentation wrapper\n{}', "source-framing"),
            (b'\r\n\r\n{}', "source-framing"),
        ):
            self.reject(reason, lambda: response(raw))

    def test_14_actual_generator_guard_positive_and_conflicting_claims(self):
        guide = TOOL_PATH.parent.parent / "docs/guides/codex-prompt-generator-template.md"
        guard = TOOL_PATH.parent.joinpath("docs-check.sh").read_text()
        block = guard.split("# C6 generator structure BEGIN", 1)[1].split("# C6 generator structure END", 1)[0]
        program = block.split("<<'PY_C6'\n", 1)[1].split("\nPY_C6\n", 1)[0]
        original = guide.read_text()
        path = self.root / "guide.md"
        def probe(text):
            path.write_text(text)
            return subprocess.run([sys.executable, "-", str(path)], input=program.encode(),
                                  stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
        positive = probe(original)
        self.assertEqual((positive.returncode, positive.stdout, positive.stderr),
                         (0, b"fixtureguard.workflow.guide.v1: qualified\n", b""))
        for claim in ("The runner can migrate existing objectives.",
                      "Tool presence permits migration.", "C6 may override policy.",
                      "The workflow can mutate sources.", "The runner authorizes merge.",
                      "The runner exists. Existing objectives are automatically migrated by the workflow."):
            changed = original.replace("## Explicit workflow migration", claim + "\n\n## Explicit workflow migration")
            red = probe(changed)
            self.assertEqual((red.returncode, red.stdout, red.stderr),
                             (1, b"", b"fixtureguard.workflow.guide.v1: conflicting-permission\n"))
        for claim in ("The workflow cannot override policy.", "Runnerish can migrate examples.",
                      "The runner may not mutate sources.", "C6ish can bypass examples."):
            changed = original.replace("## Explicit workflow migration", claim + "\n\n## Explicit workflow migration")
            self.assertEqual(probe(changed).returncode, 0)
        red = probe(original.replace("Tool presence migrates nothing.", "Tool presence migrates everything."))
        self.assertEqual(red.stderr, b"fixtureguard.workflow.guide.v1: structure\n")

    def test_15_non_migrated_generator_contract_is_preserved(self):
        text = TOOL_PATH.parent.parent.joinpath("docs/guides/codex-prompt-generator-template.md").read_text()
        self.assertIn("<<<TASK_FIXTUREGUARD\nExecute the issue #ISSUE_NUMBER\nTASK_FIXTUREGUARD", text)
        # Issue #316 owns this reasoning-contract section's vocabulary and
        # topology update; independent task-manifest qualification covers the
        # renderer acceptance and semantic claims.
        for start, end, expected in (
            ("## Chat, Goal, Plan, reasoning, detail, and delivery selection", "## Build the compact",
             "fac1c6c8182c8bb3b3d364cf607d3bdfff19fda7215654d764b5219117db7d2b"),
        ):
            self.assertEqual(hashed(text.split(start, 1)[1].split(end, 1)[0].encode()), expected)
        self.assertIn("An execution denial is never a generation denial.", text)
        self.assertIn("An inert artifact ends after rendering.", text)
        self.assertIn("fixtureguard.task-data.v1", text)

    def test_16_root_first_capability_preflight_and_cleanup_identity(self):
        process = wf.Process(self.spec)
        calls = []
        original_git, original_api = process.git, process.api
        def git_record(args, cwd):
            calls.append(("git", args))
            return original_git(args, cwd)
        def api_record(endpoint, cwd):
            calls.append(("api", endpoint))
            return original_api(endpoint, cwd)
        with patch.object(wf, "Process", return_value=process), patch.object(process, "git", side_effect=git_record), patch.object(process, "api", side_effect=api_record):
            wf.execute(self.spec)
        root = next(i for i, entry in enumerate(calls) if entry == ("git", ["cat-file", "blob", self.spec["root_policy"]["blob"]]))
        objective = next(i for i, entry in enumerate(calls) if entry == ("api", "repos/AlloysP/fixtureguard/issues/9001"))
        self.assertLess(root, objective)
        bad = copy.deepcopy(self.spec)
        bad["executables"]["gh"]["sha256"] = "a" * 64
        with patch.object(wf.Process, "api") as api:
            self.reject("unsupported-capability", lambda: wf.execute(bad))
            api.assert_not_called()
        owned = wf.OwnedState(self.root, "identity-test")
        owned.create()
        displaced = self.root / "test-owned-displaced"
        owned.path.rename(displaced)
        owned.path.mkdir()
        self.reject("cleanup-failure", owned.cleanup)
        self.assertTrue(displaced.exists())
        self.assertTrue(owned.path.exists())
        # Test-owned synthetic state only, without retrying production cleanup.
        shutil.rmtree(displaced)
        owned.path.rmdir()


if __name__ == "__main__":
    unittest.main(verbosity=2)
PY

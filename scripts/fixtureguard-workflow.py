#!/usr/bin/env python3
"""FixtureGuard's opt-in, read-only C6 observation runner. Standard library only.

The sole CLI is --run-spec <absolute regular JSON file>. The owning generator
documents the closed v1 records. No command, endpoint, plugin, or override is
accepted from run data. Diagnostics deliberately contain no source content.

C6 V1 INTERFACE (process tooling, no product/runtime contract)

Use only after a separate task explicitly migrates a read-only source-observation
workflow and reviews its complete obligation inventory under root AGENTS.md and
the governing objective. This implementation migrates no objective. In particular
it neither resumes/migrates #268 nor adopts/implements #270. Tool availability,
an issue title, or a previous runner cannot supply migration or execution authority.
The generator's existing authorization, manifest, reasoning/delivery and Human
gates continue to apply. Never reinterpret an unrepresentable obligation: stop
and rescope migration. This is not a general command runner or mutation broker.

The sole process form is an argv pair: --run-spec <absolute JSON file>. All JSON
objects have exactly the fields checked below; duplicate members, unknown fields,
NaN, BOMs, invalid UTF-8, nonregular input and ambiguous paths fail closed. There
is no implicit default, alternate source, environment override, command/argv field,
shell, plugin, discovery or retry. Sizes are encoded bytes, hashes lowercase hex;
Git identities are SHA-1 object IDs and content commitments are SHA-256. Tokens
match [a-z][a-z0-9-]{0,63}; numbers are JSON integers, never booleans. Top-level
JSON and each decoded body are bounded to 1 MiB; collections to 256 comments;
policies to 16, historical records to 32, clauses to 64, observations to 32.

RUN, fixtureguard.workflow.run.v1:
  format, tool_sha256, repository {name,id}, base (full merged-main commit),
  checkout (explicit clean repository root at base), root_policy (git-blob for
  AGENTS.md), objective (exact open issue), contract (staged-comment on that issue),
  executables {git:{path,sha256},gh:{path,sha256}}, transient_parent (outside the
  source checkout), run_id, phase (exactly acquire).
The file references the contract; it cannot redefine its scope or observations.
It belongs to the invocation, not to a checked-in objective/context/status ledger.
Bind executable paths/hashes from the admitted environment, and tool_sha256 to the
exact reviewed maintained tool. Qualify Python 3.11+, Git, gh and required local
operations before source semantics. The authenticated gh context only supplies
read-only GitHub transport; it grants no further authority. Unsupported capabilities
are terminal. The CLI does not try another executable or endpoint after failure.

SOURCE REFERENCES (all have kind and exact repository {name,id}):
  git-blob: commit,path,mode,blob,size,sha256. One literal tracked regular path
    at base, mode 100644/100755, exact tree entry, raw blob size, Git object hash
    and content hash must agree. No raw/ambient ref or working-file substitution.
  issue: number,id,updated_at,body_sha256,title_sha256,state,comments. Exact REST
    issue object (not a PR), URL/IDs, complete decoded body/title and state are
    bound independently of outer API metadata. Null body is not empty content.
  comment: issue:{number,id}, comment:{id,updated_at,body_sha256}. First bind the
    exact parent issue; acquire the individual comment endpoint once and verify
    both resource URLs, ID, timestamp and complete decoded body.
  comments: issue:<issue reference>, records:[{id,updated_at,body_sha256},...].
    Bind the issue/count, then all fixed 100-item pages in order; require the
    exact sorted, unique inventory and cardinality, same-resource sequential Link
    continuation, and an empty terminal continuation. Link URLs may use the exact
    bound repository name or numeric repository ID; requests always keep the
    original name-based endpoint. No URL normalization or cross-resource splicing.
    The result is a tuple of bodies, never a fabricated single authoritative body.
  staged-comment: the comment fields plus record_id,payload_size,payload_sha256.
    Its entire decoded comment body must be one closed JSON staging record:
    format=fixtureguard.workflow.staged-comment.v1, repository, issue_id,
    comment_id, record_id, payload_size, payload_sha256, payload_base64. Require
    exact identities, strict canonical base64, decoded length and SHA-256. The
    payload is authoritative content; neither the HTTP/API envelope nor the
    staging envelope substitutes for it. No substring/offset/presentation handle.
All acquisition instances are consumed even on failure. Only collection pagination
continues the same acquisition. Successful end-of-run freshness reads are new
independent observations; they never repair a failed acquisition. Search/fetch
wrappers and unspecified stronger owning source contracts are unsupported.

MIGRATION, fixtureguard.workflow.migration.v1:
The exact issue body ends with exactly one fenced block whose opening line is
```fixtureguard-workflow-migration-v1 and whose closing line is ``` plus LF.
Inside is one JSON record: format, authority=separately-authorized-task-migration,
contract:<exact staged source reference>, history:[{id,role,source,clauses}].
Roles are historical or recovery. Each source is an exact auditable reference;
historical Git commits may precede base and are never acquired by ordinary runs.
Each clause is {id,subject,effect}. Migration review must establish that this
inventory contains EVERY prior operational obligation, including surviving ones,
and that superior policy/issue text agrees. Software cannot infer omitted prose
obligations or Human authorization. Missing or contradictory authority stops
migration; historical issues/comments are preserved, never rewritten or crawled
recursively by this runner. A later separately authorized migration updates the
owning issue/contract; it does not create a second authority hierarchy.

OPERATIVE CONTRACT, fixtureguard.workflow.contract.v1:
The staged payload is one JSON object: format, authority=subordinate, repository,
objective:{number,id}, base, tool_sha256, run_id, policies:[git-blob,...], clauses,
supersession, introduced, observations, phases. Current run identities must equal
the referenced run specification. Policies begin with the exact root_policy;
additional policy paths are unique and acquired at base. Source identity checks
do not adjudicate natural-language policy: superior authority always controls.
RULES below is the closed obligation inventory. Every subject must have its exact
effect; a second conflicting positive permission fails even if all denials remain.
Clause IDs are unique. supersession entries are {prior,action,current:[clause IDs]}:
every prior clause appears once; survive preserves its ID and complete semantics;
replace names new same-subject current clauses. No implicit retirement. introduced
lists exactly current clauses not reached through supersession. History and
recovery stay in the source-owned migration record; the operative payload holds
the complete current contract. A stable source edit invalidates its pinned digest.

Each observation is {id,source,expect}; IDs are unique and expect is acquired or
one exact SOURCE_ERRORS category below. Arbitrary nonzero exits are not evidence.
phases must be [acquire,admitted,observed,cleaned,complete]. Admission acquires root
policy first, validates all run/contract/source structure and complete supersession,
and exposes no mutation phase. Each observation has a fresh acquirer and separate
mode-0700 working directory, with no shared observation cache or output. An
invocation owns only transient_parent/fixtureguard-workflow-<run_id>, created
exclusively after its cleanup owner is fixed. Existing state is never adopted.
Cleanup checks the root identity and removes only that owned tree, on success or
failure; cleanup failure prevents completion. No automatic repair follows failure.
The external task still owns D012's same-criterion and every other stopping rule;
this stateless tool neither grants another attempt nor claims durable replay
prevention across separate invocations.

OUTPUT: exit 0 only after exact expected observations, repository/issue/contract
freshness and successful cleanup, with one JSON line {format:fixtureguard.workflow.v1,
phase:complete,observations:N}. Exit 2 has no result and one category-only stderr
line. These are local workflow observations, never audit PASS, publication,
release, readiness or GA evidence. No source bodies, argv, paths or causes print.
The focused test owns independent positive and stable expected-red wire examples;
it is not a second semantic oracle. Any future migration requiring additional
actions or stronger acquisition rules needs separate scope and qualification.
"""

import base64
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import stat
import subprocess
import sys
from dataclasses import dataclass


TOOL = "fixtureguard.workflow.v1"
RUN = "fixtureguard.workflow.run.v1"
CONTRACT = "fixtureguard.workflow.contract.v1"
MIGRATION = "fixtureguard.workflow.migration.v1"
STAGED = "fixtureguard.workflow.staged-comment.v1"
REPOSITORY = {"name": "AlloysP/fixtureguard", "id": 1305693250}
API = "https://api.github.com/repos/AlloysP/fixtureguard"
LIMIT = 1_048_576
SOURCE_ERRORS = frozenset({
    "source-unavailable", "source-identity", "source-incomplete",
    "source-framing", "source-stale", "source-class", "source-continuation",
})
RULES = {
    "source-read": "allow", "owned-state": "allow",
    "github-write": "deny", "repository-write": "deny",
    "protected-state": "deny", "shell": "deny", "retry": "deny",
    "human-gates": "deny", "readiness": "deny",
    "root-first": "require", "exact-identities": "require",
    "independent-observations": "require", "successful-cleanup": "require",
}
PHASES = ["acquire", "admitted", "observed", "cleaned", "complete"]
MARKER = "```fixtureguard-workflow-migration-v1\n"


class Rejection(Exception):
    """Only a stable, input-independent category may cross the CLI boundary."""


def require(condition, reason):
    if not condition:
        raise Rejection(reason)


def fields(value, names, reason="invalid-spec"):
    require(type(value) is dict and set(value) == set(names.split()), reason)


def token(value, reason="invalid-spec"):
    require(type(value) is str and re.fullmatch(r"[a-z][a-z0-9-]{0,63}", value), reason)


def digest(value, length=64, reason="invalid-spec"):
    require(type(value) is str and re.fullmatch(r"[0-9a-f]{%d}" % length, value)
            and value != "0" * length, reason)


def integer(value, low=1, high=2**63 - 1, reason="invalid-spec"):
    require(type(value) is int and low <= value <= high, reason)


def sequence(value, low=0, high=64, reason="invalid-spec"):
    require(type(value) is list and low <= len(value) <= high, reason)


def unique(values, reason="invalid-spec"):
    require(len(values) == len(set(values)), reason)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def encoded(value, reason="source-framing"):
    require(type(value) is str, reason)
    try:
        result = value.encode("utf-8", errors="strict")
    except UnicodeError:
        raise Rejection(reason) from None
    require(len(result) <= LIMIT, reason)
    return result


def decode_json(raw, reason="invalid-spec"):
    def pairs(items):
        result = {}
        for key, value in items:
            require(key not in result, reason)
            result[key] = value
        return result

    require(type(raw) is bytes and 0 < len(raw) <= LIMIT, reason)
    require(not raw.startswith(b"\xef\xbb\xbf"), reason)
    try:
        return json.loads(raw.decode("utf-8", errors="strict"),
                          object_pairs_hook=pairs,
                          parse_constant=lambda _: require(False, reason))
    except (ValueError, UnicodeError, RecursionError):
        raise Rejection(reason) from None


def absolute(value):
    require(type(value) is str and "\x00" not in value, "invalid-spec")
    path = Path(value)
    require(path.is_absolute() and str(path) == value
            and path.resolve() == path, "invalid-spec")
    return path


def relative(value):
    require(type(value) is str and re.fullmatch(r"[A-Za-z0-9_.\-/]{1,240}", value)
            and all(part not in {"", ".", "..", ".git"} for part in value.split("/")),
            "invalid-spec")


def regular_bytes(path, limit=LIMIT):
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    try:
        before = os.fstat(fd)
        require(stat.S_ISREG(before.st_mode) and before.st_size <= limit,
                "unavailable-input")
        with os.fdopen(fd, "rb", closefd=False) as stream:
            raw = stream.read(limit + 1)
        after = os.fstat(fd)
        observations = lambda info: (info.st_dev, info.st_ino, info.st_mode,
                                     info.st_size, info.st_mtime_ns, info.st_ctime_ns)
        require(observations(before) == observations(after) and len(raw) == before.st_size,
                "unavailable-input")
        return raw
    finally:
        os.close(fd)


def parent_identity(value):
    fields(value, "number id")
    integer(value["number"])
    integer(value["id"])


def timestamp(value):
    require(type(value) is str and re.fullmatch(
        r"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z", value),
        "invalid-spec")


def comment_identity(value):
    fields(value, "id updated_at body_sha256")
    integer(value["id"])
    timestamp(value["updated_at"])
    digest(value["body_sha256"])


def source_spec(source, base, historical=False):
    require(type(source) is dict, "invalid-spec")
    kind = source.get("kind")
    require(type(kind) is str, "source-class")
    common = "kind repository "
    if kind == "git-blob":
        fields(source, common + "commit path mode blob size sha256")
        digest(source["commit"], 40)
        require(historical or source["commit"] == base, "source-stale")
        relative(source["path"])
        require(type(source["mode"]) is str and source["mode"] in {"100644", "100755"}, "invalid-spec")
        digest(source["blob"], 40)
        integer(source["size"], 0, LIMIT)
        digest(source["sha256"])
    elif kind == "issue":
        fields(source, common + "number id updated_at body_sha256 title_sha256 state comments")
        parent_identity({key: source[key] for key in ("number", "id")})
        timestamp(source["updated_at"])
        digest(source["body_sha256"])
        digest(source["title_sha256"])
        require(type(source["state"]) is str and source["state"] in {"open", "closed"}, "invalid-spec")
        integer(source["comments"], 0, 256)
    elif kind in {"comment", "staged-comment"}:
        fields(source, common + "issue comment" +
               (" record_id payload_size payload_sha256" if kind == "staged-comment" else ""))
        parent_identity(source["issue"])
        comment_identity(source["comment"])
        if kind == "staged-comment":
            token(source["record_id"])
            integer(source["payload_size"], 1, LIMIT)
            digest(source["payload_sha256"])
    elif kind == "comments":
        fields(source, common + "issue records")
        source_spec(source["issue"], base, historical)
        require(source["issue"]["kind"] == "issue", "source-class")
        sequence(source["records"], 0, 256)
        for record in source["records"]:
            comment_identity(record)
        ids = [record["id"] for record in source["records"]]
        unique(ids)
        require(ids == sorted(ids) and len(ids) == source["issue"]["comments"],
                "source-incomplete")
    else:
        raise Rejection("source-class")
    require(source["repository"] == REPOSITORY, "source-identity")


def run_spec(spec):
    fields(spec, "format tool_sha256 repository base checkout root_policy objective contract "
           "executables transient_parent run_id phase")
    require(spec["format"] == RUN, "invalid-spec")
    require(spec["repository"] == REPOSITORY, "source-identity")
    digest(spec["base"], 40)
    digest(spec["tool_sha256"])
    token(spec["run_id"])
    require(spec["phase"] == PHASES[0], "illegal-phase")
    for name in ("checkout", "transient_parent"):
        absolute(spec[name])
    require(not absolute(spec["transient_parent"]).is_relative_to(absolute(spec["checkout"])),
            "scope-expansion")
    fields(spec["executables"], "git gh")
    for name, executable in spec["executables"].items():
        fields(executable, "path sha256")
        require(absolute(executable["path"]).name == name, "unsupported-capability")
        digest(executable["sha256"])
    for name, kind in (("root_policy", "git-blob"), ("objective", "issue"),
                       ("contract", "staged-comment")):
        source_spec(spec[name], spec["base"])
        require(spec[name]["kind"] == kind, "source-class")
    require(spec["root_policy"]["path"] == "AGENTS.md", "source-identity")
    require(spec["objective"]["state"] == "open", "source-stale")
    require(spec["contract"]["issue"] == {
        key: spec["objective"][key] for key in ("number", "id")}, "source-identity")


class Process:
    """All callers supply argv lists; executable selection is closed to git/gh."""

    def __init__(self, spec):
        self.executables = spec["executables"]
        self.checkout = spec["checkout"]
        self.env = {key: os.environ[key] for key in (
            "HOME", "GH_CONFIG_DIR", "GH_TOKEN", "GITHUB_TOKEN", "SYSTEMROOT"
        ) if key in os.environ}
        self.env.update({
            "PATH": os.defpath, "LC_ALL": "C", "GIT_CONFIG_NOSYSTEM": "1",
            "GIT_CONFIG_GLOBAL": os.devnull, "GIT_NO_REPLACE_OBJECTS": "1",
            "GIT_NO_LAZY_FETCH": "1", "GIT_OPTIONAL_LOCKS": "0",
            "GIT_TERMINAL_PROMPT": "0", "GH_PROMPT_DISABLED": "1",
            "GH_NO_UPDATE_NOTIFIER": "1", "GH_NO_EXTENSION_UPDATE_NOTIFIER": "1",
            "GH_PAGER": "", "NO_COLOR": "1",
        })

    def call(self, program, arguments, cwd, reason="source-unavailable"):
        require(program in {"git", "gh"} and type(arguments) is list
                and all(type(arg) is str and "\x00" not in arg for arg in arguments),
                "process-argv")
        executable = self.executables[program]
        path = absolute(executable["path"])
        require(os.access(path, os.X_OK)
                and sha(regular_bytes(path, 64 * LIMIT)) == executable["sha256"],
                "unsupported-capability")
        try:
            completed = subprocess.run(
                [str(path), *arguments], shell=False, cwd=cwd, env=self.env,
                stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                stderr=subprocess.PIPE, timeout=30, check=False,
            )
        except (OSError, subprocess.TimeoutExpired):
            raise Rejection(reason) from None
        require(completed.returncode == 0, reason)
        require(len(completed.stdout) <= 8 * LIMIT, "source-incomplete")
        return completed.stdout

    def git(self, arguments, cwd):
        # Configuration arguments are argv, not shell interpretation. These
        # fixed settings suppress hooks, external diffs and pathspec magic.
        return self.call("git", ["--no-replace-objects", "--literal-pathspecs",
                                "-c", "core.hooksPath=" + os.devnull,
                                "-c", "core.fsmonitor=false", "-C", self.checkout,
                                *arguments], cwd)

    def qualify(self):
        for name, prefix in (("git", b"git version "), ("gh", b"gh version ")):
            require(self.call(name, ["--version"], self.checkout,
                              "unsupported-capability").startswith(prefix),
                    "unsupported-capability")
        require(sys.version_info >= (3, 11) and hasattr(os, "O_NOFOLLOW")
                and shutil.rmtree.avoids_symlink_attacks, "unsupported-capability")
        require(self.git(["rev-parse", "--is-shallow-repository"], self.checkout) == b"false\n",
                "unsupported-capability")

    def api(self, endpoint, cwd):
        # Endpoints are built by typed acquisition methods, never run input.
        raw = self.call("gh", ["api", "--hostname", "github.com", "--method", "GET",
                               "--include", "-H", "Accept: application/vnd.github+json",
                               "-H", "X-GitHub-Api-Version: 2022-11-28", endpoint], cwd)
        header, separator, body = raw.partition(b"\r\n\r\n")
        if not separator:
            header, separator, body = raw.partition(b"\n\n")
        require(separator and header.splitlines() and re.fullmatch(rb"HTTP/[0-9.]+ 200(?: [^\r\n]*)?",
                                          header.splitlines()[0]), "source-framing")
        headers = {}
        for line in header.splitlines()[1:]:
            name, colon, value = line.partition(b":")
            require(colon and name.lower() not in headers, "source-framing")
            headers[name.lower()] = value.strip()
        require(headers.get(b"content-type", b"").split(b";")[0] == b"application/json",
                "source-framing")
        if b"content-length" in headers:
            require(headers[b"content-length"] == str(len(body)).encode(), "source-incomplete")
        return decode_json(body, "source-framing"), headers


@dataclass(frozen=True)
class Content:
    kind: str
    body: bytes


class Sources:
    """One acquisition attempt per instance; failures cannot be retried here."""

    def __init__(self, process, base, cwd):
        self.process, self.base, self.cwd = process, base, cwd
        self.used = False

    def api(self, suffix):
        return self.process.api("repos/AlloysP/fixtureguard/" + suffix, self.cwd)

    def parent(self, parent):
        obj, headers = self.api("issues/" + str(parent["number"]))
        require(b"link" not in headers, "source-framing")
        self.issue_object(obj, parent)
        return obj

    @staticmethod
    def issue_object(obj, expected):
        require(type(obj) is dict and "pull_request" not in obj
                and type(obj.get("id")) is int and type(obj.get("number")) is int
                and obj.get("id") == expected["id"]
                and obj.get("number") == expected["number"]
                and obj.get("url") == API + "/issues/" + str(expected["number"]),
                "source-identity")

    def issue(self, source):
        obj = self.parent(source)
        require(all(key in obj for key in ("body", "title", "state", "updated_at", "comments")),
                "source-incomplete")
        raw = encoded(obj["body"])
        require(type(obj["comments"]) is int and obj["comments"] == source["comments"]
                and obj["state"] == source["state"]
                and obj["updated_at"] == source["updated_at"]
                and sha(raw) == source["body_sha256"]
                and sha(encoded(obj["title"])) == source["title_sha256"], "source-stale")
        return raw

    @staticmethod
    def comment(obj, identity, parent):
        require(type(obj) is dict and type(obj.get("id")) is int
                and obj.get("id") == identity["id"]
                and obj.get("url") == API + "/issues/comments/" + str(identity["id"])
                and obj.get("issue_url") == API + "/issues/" + str(parent["number"]),
                "source-identity")
        require("body" in obj and "updated_at" in obj, "source-incomplete")
        raw = encoded(obj["body"])
        require(obj["updated_at"] == identity["updated_at"]
                and sha(raw) == identity["body_sha256"], "source-stale")
        return raw

    def individual_comment(self, source):
        self.parent(source["issue"])
        obj, headers = self.api("issues/comments/" + str(source["comment"]["id"]))
        require(b"link" not in headers, "source-framing")
        return self.comment(obj, source["comment"], source["issue"])

    def staged_comment(self, source):
        outer = decode_json(self.individual_comment(source), "source-framing")
        fields(outer, "format repository issue_id comment_id record_id payload_size "
               "payload_sha256 payload_base64", "source-framing")
        require(outer["format"] == STAGED and outer["repository"] == REPOSITORY
                and type(outer["issue_id"]) is int
                and outer["issue_id"] == source["issue"]["id"]
                and type(outer["comment_id"]) is int
                and outer["comment_id"] == source["comment"]["id"]
                and outer["record_id"] == source["record_id"], "source-identity")
        require(type(outer["payload_base64"]) is str, "source-framing")
        try:
            raw = base64.b64decode(outer["payload_base64"], validate=True)
        except (ValueError, UnicodeError):
            raise Rejection("source-framing") from None
        require(base64.b64encode(raw).decode("ascii") == outer["payload_base64"],
                "source-framing")
        require(type(outer["payload_size"]) is int
                and len(raw) == outer["payload_size"] == source["payload_size"],
                "source-incomplete")
        require(sha(raw) == outer["payload_sha256"] == source["payload_sha256"], "source-stale")
        return raw

    @staticmethod
    def page_urls(number, page):
        # GitHub emits repository-ID Link URLs even for name-based requests.
        # Both exact forms name the already bound resource. We only check the
        # link; it never supplies a request endpoint or repairs a failed request.
        suffix = "/issues/%d/comments?per_page=100&page=%d" % (number, page)
        return {(API + suffix).encode(),
                ("https://api.github.com/repositories/" + str(REPOSITORY["id"]) + suffix).encode()}

    def comments(self, source):
        self.issue(source["issue"])
        records, bodies = source["records"], []
        number = source["issue"]["number"]
        pages = max(1, (len(records) + 99) // 100)
        for page in range(1, pages + 1):
            suffix = "issues/%d/comments?per_page=100&page=%d" % (number, page)
            items, headers = self.api(suffix)
            require(type(items) is list, "source-framing")
            wanted = records[(page - 1) * 100:page * 100]
            require(len(items) == len(wanted), "source-incomplete")
            links = {}
            if b"link" in headers:
                for item in headers[b"link"].split(b", "):
                    match = re.fullmatch(rb'<([^<>]+)>; rel="(next|last|first|prev)"', item)
                    require(match and match[2] not in links, "source-continuation")
                    links[match[2]] = match[1]
            allowed = {b"first": 1, b"prev": page - 1, b"next": page + 1, b"last": pages}
            for rel, url in links.items():
                require(1 <= allowed[rel] <= pages and url in self.page_urls(number, allowed[rel]),
                        "source-continuation")
            require((b"next" in links) == (page < pages), "source-continuation")
            for obj, identity in zip(items, wanted):
                bodies.append(self.comment(obj, identity, source["issue"]))
        # A terminal empty continuation closes exact-multiple and zero cases.
        # It is the same resource, same fixed representation, next page only.
        items, headers = self.api("issues/%d/comments?per_page=100&page=%d" % (number, pages + 1))
        require(items == [], "source-incomplete")
        if b"link" in headers:
            seen = set()
            for item in headers[b"link"].split(b", "):
                match = re.fullmatch(rb'<([^<>]+)>; rel="(first|prev|last)"', item)
                require(match and match[2] not in seen, "source-continuation")
                seen.add(match[2])
                target = 1 if match[2] == b"first" else pages
                require(match[1] in self.page_urls(number, target), "source-continuation")
        return tuple(bodies)

    def git_blob(self, source):
        tree = self.process.git(["ls-tree", "-z", "--full-tree", source["commit"],
                                 "--", source["path"]], self.cwd)
        expected = (source["mode"] + " blob " + source["blob"] + "\t" + source["path"] + "\0").encode()
        require(tree == expected, "source-identity")
        size = self.process.git(["cat-file", "-s", source["blob"]], self.cwd)
        require(size == str(source["size"]).encode() + b"\n", "source-incomplete")
        raw = self.process.git(["cat-file", "blob", source["blob"]], self.cwd)
        require(len(raw) == source["size"], "source-incomplete")
        git_id = hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()
        require(git_id == source["blob"] and sha(raw) == source["sha256"], "source-stale")
        return raw

    def acquire(self, source):
        require(not self.used, "acquisition-consumed")
        self.used = True
        source_spec(source, self.base)
        kind = source["kind"]
        if kind == "comments":
            # Collections deliberately do not pretend to be one decoded body.
            return self.comments(source)
        method = {"git-blob": self.git_blob, "issue": self.issue,
                  "comment": self.individual_comment, "staged-comment": self.staged_comment}[kind]
        return Content(kind, method(source))


def migration_from(body, spec):
    raw = body.decode("utf-8", errors="strict")
    require(raw.count(MARKER) == 1 and raw.endswith("\n```\n"), "not-migrated")
    payload = raw.split(MARKER, 1)[1][:-5]
    migration = decode_json(encoded(payload), "invalid-contract")
    fields(migration, "format authority contract history", "invalid-contract")
    require(migration["format"] == MIGRATION
            and migration["authority"] == "separately-authorized-task-migration",
            "not-migrated")
    require(migration["contract"] == spec["contract"], "stale-contract")
    sequence(migration["history"], 0, 32, "invalid-contract")
    history_ids, prior = [], {}
    for record in migration["history"]:
        fields(record, "id role source clauses", "invalid-contract")
        token(record["id"], "invalid-contract")
        history_ids.append(record["id"])
        require(type(record["role"]) is str and record["role"] in {"historical", "recovery"}, "invalid-contract")
        source_spec(record["source"], spec["base"], historical=True)
        sequence(record["clauses"], 0, 64, "invalid-contract")
        for clause in record["clauses"]:
            clause_spec(clause)
            require(clause["id"] not in prior, "authority-conflict")
            prior[clause["id"]] = clause
    unique(history_ids, "invalid-contract")
    return prior


def clause_spec(clause):
    fields(clause, "id subject effect", "invalid-contract")
    token(clause["id"], "invalid-contract")
    require(type(clause["subject"]) is str and clause["subject"] in RULES
            and type(clause["effect"]) is str and clause["effect"] in {"allow", "deny", "require"}, "invalid-contract")


def operative_contract(raw, spec, prior):
    contract = decode_json(raw, "invalid-contract")
    fields(contract, "format authority repository objective base tool_sha256 run_id policies "
           "clauses supersession introduced observations phases", "invalid-contract")
    require(contract["format"] == CONTRACT and contract["authority"] == "subordinate",
            "authority-conflict")
    for key in ("repository", "base", "tool_sha256", "run_id"):
        require(contract[key] == spec[key], "stale-contract")
    require(contract["objective"] == {key: spec["objective"][key] for key in ("number", "id")},
            "stale-contract")
    require(contract["phases"] == PHASES, "illegal-phase")
    sequence(contract["policies"], 1, 16, "invalid-contract")
    require(contract["policies"][0] == spec["root_policy"], "authority-conflict")
    for policy in contract["policies"]:
        source_spec(policy, spec["base"])
        require(policy["kind"] == "git-blob", "source-class")
    unique([policy["path"] for policy in contract["policies"]], "authority-conflict")
    sequence(contract["clauses"], len(RULES), 64, "invalid-contract")
    current, subjects = {}, {}
    for clause in contract["clauses"]:
        clause_spec(clause)
        require(clause["id"] not in current, "authority-conflict")
        current[clause["id"]] = clause
        subject, effect = clause["subject"], clause["effect"]
        require(subject not in subjects or subjects[subject] == effect, "authority-conflict")
        subjects[subject] = effect
    # Positive permissions fail even when every required denial remains present.
    require(subjects == RULES, "authority-conflict")
    sequence(contract["supersession"], 0, 64, "invalid-contract")
    seen, covered = set(), set()
    for entry in contract["supersession"]:
        fields(entry, "prior action current", "invalid-contract")
        token(entry["prior"], "invalid-contract")
        require(entry["prior"] in prior and entry["prior"] not in seen, "incomplete-supersession")
        seen.add(entry["prior"])
        sequence(entry["current"], 1, 64, "invalid-contract")
        for item in entry["current"]:
            token(item, "invalid-contract")
        unique(entry["current"], "incomplete-supersession")
        require(set(entry["current"]) <= current.keys(), "missing-obligation")
        if entry["action"] == "survive":
            require(entry["current"] == [entry["prior"]]
                    and current[entry["prior"]] == prior[entry["prior"]], "missing-obligation")
        else:
            require(entry["action"] == "replace", "incomplete-supersession")
            require(entry["prior"] not in entry["current"] and all(
                current[item]["subject"] == prior[entry["prior"]]["subject"]
                for item in entry["current"]), "incomplete-supersession")
        covered.update(entry["current"])
    require(seen == prior.keys(), "incomplete-supersession")
    sequence(contract["introduced"], 0, 64, "invalid-contract")
    for item in contract["introduced"]:
        token(item, "invalid-contract")
    unique(contract["introduced"], "incomplete-supersession")
    require(set(contract["introduced"]) == current.keys() - covered, "incomplete-supersession")
    sequence(contract["observations"], 1, 32, "invalid-contract")
    ids = []
    for observation in contract["observations"]:
        fields(observation, "id source expect", "invalid-contract")
        token(observation["id"], "invalid-contract")
        ids.append(observation["id"])
        source_spec(observation["source"], spec["base"])
        require(type(observation["expect"]) is str
                and observation["expect"] in SOURCE_ERRORS | {"acquired"}, "invalid-contract")
    unique(ids, "invalid-contract")
    return contract


class OwnedState:
    def __init__(self, parent, run_id):
        # The single prospective root and cleanup owner are fixed before mkdir.
        self.path = parent / ("fixtureguard-workflow-" + run_id)
        self.identity = None

    def create(self):
        try:
            self.path.mkdir(mode=0o700)
        except FileExistsError:
            raise Rejection("state-conflict") from None
        info = self.path.lstat()
        self.identity = (info.st_dev, info.st_ino)
        require(stat.S_IMODE(info.st_mode) == 0o700, "unsupported-capability")

    def observation(self, index):
        path = self.path / ("observation-%02d" % index)
        path.mkdir(mode=0o700)
        return path

    def cleanup(self):
        if self.identity is None:
            return
        try:
            info = self.path.lstat()
            require(stat.S_ISDIR(info.st_mode) and (info.st_dev, info.st_ino) == self.identity,
                    "cleanup-failure")
            shutil.rmtree(self.path)
            require(not os.path.lexists(self.path), "cleanup-failure")
        except OSError:
            raise Rejection("cleanup-failure") from None
        self.identity = None


class Phase:
    def __init__(self):
        self.value = PHASES[0]

    def advance(self, target):
        index = PHASES.index(self.value)
        require(index + 1 < len(PHASES) and PHASES[index + 1] == target, "illegal-phase")
        self.value = target


def bind_repository(process, spec):
    cwd = spec["checkout"]
    require(process.git(["rev-parse", "--show-toplevel"], cwd) == os.fsencode(cwd) + b"\n",
            "source-identity")
    require(process.git(["rev-parse", "--verify", "HEAD^{commit}"], cwd) == spec["base"].encode() + b"\n",
            "source-stale")
    require(process.git(["remote", "get-url", "origin"], cwd) ==
            b"https://github.com/AlloysP/fixtureguard.git\n", "source-identity")
    require(process.git(["status", "--porcelain=v1", "--untracked-files=all"], cwd) == b"",
            "source-stale")
    repo, _ = process.api("repos/AlloysP/fixtureguard", cwd)
    require(type(repo) is dict and type(repo.get("id")) is int
            and repo.get("id") == REPOSITORY["id"] and repo.get("full_name") == REPOSITORY["name"]
            and repo.get("default_branch") == "main", "source-identity")
    ref, _ = process.api("repos/AlloysP/fixtureguard/git/ref/heads/main", cwd)
    require(type(ref) is dict and ref.get("ref") == "refs/heads/main"
            and type(ref.get("object")) is dict and ref["object"].get("type") == "commit"
            and ref["object"].get("sha") == spec["base"], "source-stale")


def execute(spec):
    run_spec(spec)
    require(sha(regular_bytes(Path(__file__).resolve())) == spec["tool_sha256"], "stale-tool")
    process = Process(spec)
    process.qualify()
    bind_repository(process, spec)

    def acquire(source, cwd):
        return Sources(process, spec["base"], cwd).acquire(source)

    # Root policy content is acquired before any issue or task content.
    acquire(spec["root_policy"], spec["checkout"])
    objective = acquire(spec["objective"], spec["checkout"])
    prior = migration_from(objective.body, spec)
    raw = acquire(spec["contract"], spec["checkout"])
    contract = operative_contract(raw.body, spec, prior)
    for policy in contract["policies"][1:]:
        acquire(policy, spec["checkout"])
    phase = Phase()
    phase.advance("admitted")
    owned = OwnedState(absolute(spec["transient_parent"]), spec["run_id"])
    try:
        owned.create()
        for index, observation in enumerate(contract["observations"]):
            cwd = owned.observation(index)
            outcome = "acquired"
            try:
                acquire(observation["source"], cwd)
            except Rejection as failure:
                require(str(failure) in SOURCE_ERRORS, str(failure))
                outcome = str(failure)
            require(outcome == observation["expect"], "unexpected-observation")
        phase.advance("observed")
        # Fresh successful observations invalidate drift; no failed acquisition
        # is retried or repaired, and no earlier result supplies these reads.
        bind_repository(process, spec)
        acquire(spec["root_policy"], spec["checkout"])
        acquire(spec["objective"], spec["checkout"])
        acquire(spec["contract"], spec["checkout"])
    finally:
        owned.cleanup()
    phase.advance("cleaned")
    phase.advance("complete")
    return {"format": TOOL, "phase": phase.value, "observations": len(contract["observations"])}


def main(arguments):
    try:
        require(len(arguments) == 2 and arguments[0] == "--run-spec", "invalid-invocation")
        spec = decode_json(regular_bytes(absolute(arguments[1])))
        result = execute(spec)
        sys.stdout.write(json.dumps(result, separators=(",", ":")) + "\n")
        return 0
    except Rejection as failure:
        sys.stderr.write(TOOL + ": " + str(failure) + "\n")
        return 2
    except Exception:
        sys.stderr.write(TOOL + ": unavailable-input\n")
        return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

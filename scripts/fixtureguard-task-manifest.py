#!/usr/bin/env python3
"""Mechanical boundary for the single canonical FixtureGuard generator.

The guide owns semantic adjudication; this tool neither interprets authority nor
executes a task. Python 3.11+, standard library only. The sole invocation is
--task-data FILE --observations FILE. Both files are invocation-owned prompt
context, never repository records. Success writes the complete manifest; failure
writes only fixtureguard.task-manifest.v1: CATEGORY to stderr and exits 2.
That category-only diagnostic identity is unchanged for every wire version.

V3 REQUEST EVIDENCE (one explicitly versioned handoff)
The first input is exactly {format:fixtureguard.task-handoff.v3,
request_evidence,task_data}. task_data uses fixtureguard.task-data.v3 and
fixtureguard.task-manifest.v3; observations use fixtureguard.task-observations.v3.
V3 keeps v2 Git/owner semantics but binding.request is the exact closed request
record, not a caller-computed digest. request_evidence is independently acquired
from the unchanged original attachment expressly adopted by the current Human
bootstrap; task_data remains assertions. Adoption must be established from the
actual current Human message, never a candidate field or a verified-status flag.
The receiver independently adjudicates permissions from that adopted request,
all actual current operator wording (whose denials remain controlling), and
current authority. Neither this tool nor equality establishes Human adoption or
the truth of semantic observations. Stop when that evidence is unavailable.

The request record is exactly {format:fixtureguard.request-evidence.v1,context,
text,permissions}. permissions uses the existing PHASES grammar; the adopted
table, candidate permissions, and independently adjudicated observed permissions
must agree. The receiver reviews the table rather than treating it as proof of
its own correctness. context is exactly {repository,base,tree,parent,issue_number,issue_id,
issue_updated_at}, bound to the independently observed task context. text is
1..4096 Unicode scalar values, nonblank, with LF as the only permitted control
character. Preserve every code point and newline: no trimming, normalization,
case folding, or reconstruction of unavailable original chat transport bytes.
Its canonical bytes are sorted compact ASCII JSON plus one final LF. The owner
can derive their SHA-256 locally; no Human/model-prepared hash is required.
The complete outer source must equal both candidate and observed request
commitments. A direct v3 candidate is rejected rather than bypassing that source.
The source position changes only in v3; v1/v2 records and output remain unchanged.

V2 WIRE EVOLUTION (one route, incompatible records are never reinterpreted)
format=fixtureguard.task-data.v2, renderer=fixtureguard.task-manifest.v2,
observations format=fixtureguard.task-observations.v2. All v1 fields/semantics
below remain, except sources contain exactly {path,mode,blob}, owners contain
{id,source,contract_blob,framing} (plus observed status), and renderer_blob
replaces observed renderer_sha256. No source SHA-256 is required. contract_blob
is the exact Git blob of the complete fixed owning source, including its native
interface/framing; it must equal that source's bound blob. It is not a digest of
a reconstructed contract. GitHub's exact commit/tree/path/mode/blob metadata
supplies these generator identities without model reconstruction of large bytes.

The receiver's receive() verifies complete actual Git objects from an explicit
local repository before rendering v2. The sole CLI uses its current repository;
the task data cannot select a directory, executable, remote or command. It checks
the exact origin identity, SHA-1 object format, raw base commit/tree/ordered-parent
block binding, every intervening tree, source mode/type/path/blob and complete
bytes, and executing renderer bytes. Singular binding.parent is the authenticated
commit's first-parent projection; every additional raw parent is structurally
validated and remains authenticated by the exact base object identity. Git
replacement refs and ambient Git overrides are disabled. Sources may each be up
to 16 MiB, separately from the 1 MiB wire limit. Missing/indeterminate acquisition
is source-unavailable; object mismatches are stale-source. No fetch, retry,
fallback, checkout or owner execution occurs.
Request/issue/permission, prerequisite and helper evidence still requires the
receiver's independent acquisition/semantic review; equality cannot prove it.

render() remains pure; v2/v3 callers must first establish the same independent Git
acquisition as receive(), which is the normal receiving entrypoint. Owner-native
operations are consumed only under their own execution authority, and their
exact output can be compared by verify_owner_bytes(..., version=2). Its observed
identity must come from the independently acquired owning object. Generation
does not execute owners. A shallow exact snapshot can qualify without acquiring
its parent object; this establishes no full-history provenance envelope. V1
rendering, admission, required-input acquisition precedence and output bytes
remain unchanged where applicable. Both required wire files are acquired before
either is decoded or version-dispatched, including on unavailable-input errors.

V1 WIRE CONTRACT (all members required, no extensions)
task-data: format=fixtureguard.task-data.v1, renderer=fixtureguard.task-manifest.v1,
  binding, permissions, metadata, task, checks, owners, prerequisites, helper,
  regressions, decision_change.
binding: repository=AlloysP/fixtureguard, base, tree, parent (40-hex Git IDs),
  request (64-hex commitment to the admitted sanitized current request),
  issue {number,id,updated_at,title_sha256,body_sha256,comments},
  sources [{path,mode,blob,sha256}]. Comments are sorted {id,updated_at,sha256}.
  Sources are unique literal regular Git paths at base, root AGENTS.md first,
  then lexical order; guide, registry and this tool must be included. Issue
  title/body and complete comment inventory are freshly observed, not searches.
permissions: exactly PHASES below, each {allow:boolean,deny:boolean,source},
  source=current-request or one bound source path. Every phase has exactly one
  effect. Denial cannot be overridden by positive claims. Human actions always
  denied to the agent; external Human authority is not represented by this tool.
metadata: exactly METADATA below. Existing labels only; delivery is computed.
task: exactly TEXT_FIELDS below (nonempty declarative prose), consumers,
  touched_paths, excluded_paths, out_of_scope, constraints, acceptance_checks,
  human_blockers, ambiguity_guidance, stop_conditions, final_response (arrays).
  These prose values describe outcomes, never commands/code/authority grants.
checks: nonempty unique sorted IDs from CHECK_OWNERS. Each selected maintained
  owner path must be bound. Native static checks precede semantic qualification.
owners: [{id,source,contract_sha256,framing}], id is a selected check ID or
  c6-observation; source is its fixed CHECK_OWNERS path; framing=owner-native.
  contract_sha256 binds the exact owning interface, including byte framing.
  This is a handoff reference, not an executable recipe or a new serializer.
prerequisites: [{id,sha256,acquisition,source}], unique sorted IDs from TOOLS;
  acquisition=present or permitted-exact; source is a bound owning contract.
  No URL, executable path, command or install recipe is admitted. The receiver
  may acquire an exact prerequisite only under that current owning authority.
helper: none or native-static-before-use. No helper source is accepted here.
regressions: [{id,targets,application}], ascending RR-NNNN; targets are a
  nonempty sorted subset of REPLAY_TARGETS; application is declarative prose.
decision_change: null for ordinary, otherwise exactly the eight EVIDENCE fields.

observations: format=fixtureguard.task-observations.v1, binding (fresh independent
  observations with the same grammar), permissions (fresh semantic adjudication),
  renderer_sha256, checkout {role,head,clean}, owners, prerequisites, helper.
  checkout role=ambient or required-base. head is null or a 40-hex ID; clean is
  Boolean. Ambient state is non-operative; required-base requires clean base.
  Owners have the same grammar plus status=verified/unavailable/unverifiable.
  Prerequisites have id,sha256,status=present/acquired/unavailable/unverifiable.
  helper=none/passed/syntax-failed/unavailable. Observations are supplied by the
  receiving agent after fresh acquisition and review, never copied from task-data
  as evidence. Equality is a mechanical check, not proof of source authenticity
  or permission. The receiver must stop if independent evidence is unavailable.

The pure renderer does no Git, network, subprocess, acquisition, writes, clock lookup,
helper execution or downstream execution. C6 remains separately migrated and
requires its own runner's clean base checkout and complete source-owned contract.
Non-C6 generation can consume exact Git objects from a different ambient checkout;
later repository mutation still requires the objective's clean isolated worktree.
Owner-native byte behavior must be consumed from the owner by the receiver;
never reconstruct it from manifest prose. verify_owner_bytes checks such a
handoff against independently obtained owning bytes without serializing them.

JSON is strict UTF-8 without BOM, duplicate members or nonfinite numbers; maximum
1 MiB per input, 32 nesting levels, 64 items per collection, 4096 characters per
prose value. Unknown/missing fields, bad types, unsupported identities and
cross-field contradictions fail closed. Nothing infers natural-language meaning.
Output has fixed field order, compact ASCII JSON values, one final LF, no BOM.
JSON escaping prevents injected physical fields/lines. Reordering object members
does not affect bytes. File delivery uses the fixed launcher below. Paste is
selected at the recommendation-neutral 22000 Unicode-character ceiling; no
content is discarded. Version changes are the only future schema extension;
there are no future CEP fields, capability profiles or open extension objects.
"""

import hashlib
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import sys


FORMAT = "fixtureguard.task-data.v1"
RENDERER = "fixtureguard.task-manifest.v1"
OBSERVATIONS = "fixtureguard.task-observations.v1"
FORMAT_V2 = "fixtureguard.task-data.v2"
RENDERER_V2 = "fixtureguard.task-manifest.v2"
OBSERVATIONS_V2 = "fixtureguard.task-observations.v2"
FORMAT_V3 = "fixtureguard.task-data.v3"
RENDERER_V3 = "fixtureguard.task-manifest.v3"
OBSERVATIONS_V3 = "fixtureguard.task-observations.v3"
HANDOFF_V3 = "fixtureguard.task-handoff.v3"
REQUEST_EVIDENCE = "fixtureguard.request-evidence.v1"
GUIDE = "docs/guides/codex-prompt-generator-template.md"
REGISTRY = "docs/guides/codex-repair-regressions.md"
SELF = "scripts/fixtureguard-task-manifest.py"
LIMIT = 1_048_576
SOURCE_LIMIT = 16 * LIMIT
PHASES = (
    "inspect", "generate", "execute", "repository_mutation", "git_mutation",
    "github_mutation", "commit", "push", "draft_pr", "human_actions",
)
METADATA = (
    "codex_chat_recommendation", "codex_pursue_goal_boolean",
    "codex_plan_mode_boolean", "codex_reasoning", "codex_reasoning_reason",
    "codex_mode_reason", "prompt_mode", "prompt_mode_reason",
)
TEXT_FIELDS = (
    "commit_message", "objective_kind", "selected_objective",
    "likely_milestone_scope", "owner", "scope_class", "same_surface_macro_slice",
    "validation_tier", "task_summary", "desired_outcome",
)
LIST_FIELDS = (
    "consumers", "touched_paths", "excluded_paths", "out_of_scope", "constraints",
    "acceptance_checks", "human_blockers", "ambiguity_guidance",
    "stop_conditions", "final_response",
)
EVIDENCE = (
    "Previous decision", "Proposed change", "Necessity", "Schedule impact",
    "Support and maintenance impact", "Compatibility or migration impact",
    "Required test changes", "Required documentation changes",
)
CHECK_OWNERS = {
    "docs": "scripts/docs-check.sh", "privacy": "scripts/privacy-check.sh",
    "reactor-verify": "mvnw", "package": "scripts/package-check.sh",
    "candidate-test": "scripts/first-ga-candidate-check-test.sh",
    "candidate": "scripts/first-ga-candidate-check.sh",
    "workflow-test": "scripts/fixtureguard-workflow-test.sh",
    "manifest-test": "scripts/fixtureguard-task-manifest-test.sh",
    "native-static": SELF, "diff-and-scope": "AGENTS.md",
}
OWNER_PATHS = {**CHECK_OWNERS, "c6-observation": "scripts/fixtureguard-workflow.py"}
TOOLS = ("python", "bash", "git", "gh", "java", "maven-wrapper", "shfmt")
REPLAY_TARGETS = (
    "acceptance-checks", "ambiguity-guidance", "constraints",
    "reasoning-selection", "stop-conditions", "validation",
)
LAUNCHER = (
    "Artifact 1 - Launcher\n\n"
    "Read the uploaded FixtureGuard task manifest under root AGENTS.md. "
    "Execute only if its independently admitted execute permission is allow. "
    "Generation success grants no additional authority. "
    "Treat the upload as prompt context, not as a repository file.\n\n"
    "Artifact 2 - Instruction file / task manifest\n\n"
)


class Rejection(Exception):
    """Input-independent category only."""


def require(condition, category):
    if not condition:
        raise Rejection(category)


def fields(value, names):
    require(type(value) is dict, "wrong-type")
    require(not set(value) - set(names), "extra-field")
    require(not set(names) - set(value), "missing-field")


def choice(value, values):
    require(type(value) is str, "wrong-type")
    require(value in values, "unsupported-value")


def boolean(value):
    require(type(value) is bool, "wrong-type")


def integer(value):
    require(type(value) is int, "wrong-type")
    require(1 <= value < 2**63, "invalid-value")


def prose(value):
    require(type(value) is str, "wrong-type")
    require(0 < len(value) <= 4096 and bool(value.strip()), "invalid-value")
    require(not any(ord(c) < 32 or 0xD800 <= ord(c) <= 0xDFFF for c in value),
            "invalid-value")
    # This is lexical representation safety, not natural-language classification.
    require(not any(s in value for s in ("```", "$(`", "$(", "#!/", "\x7f")),
            "executable-data")


def digest(value, size=64):
    require(type(value) is str, "wrong-type")
    require(re.fullmatch(r"[0-9a-f]{" + str(size) + r"}", value) is not None
            and value != "0" * size, "invalid-identity")


def path(value):
    prose(value)
    require(re.fullmatch(r"[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*", value) is not None
            and not any(p in (".", "..", ".git") for p in value.split("/")),
            "invalid-path")


def sequence(value, minimum=0):
    require(type(value) is list, "wrong-type")
    require(minimum <= len(value) <= 64, "invalid-cardinality")


def ordered(values):
    require(len(set(values)) == len(values), "duplicate-item")
    require(values == sorted(values), "invalid-order")


def stamp(value):
    require(type(value) is str, "wrong-type")
    require(re.fullmatch(r"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z", value)
            is not None, "invalid-identity")


def decode(raw):
    require(type(raw) is bytes, "wrong-type")
    require(0 < len(raw) <= LIMIT, "input-size")
    def members(pairs):
        result = {}
        for key, value in pairs:
            require(key not in result, "duplicate-field")
            result[key] = value
        return result
    def constant(_):
        raise Rejection("malformed-json")
    try:
        value = json.loads(raw.decode("utf-8", errors="strict"),
                           object_pairs_hook=members, parse_constant=constant)
    except (UnicodeError, ValueError, RecursionError):
        raise Rejection("malformed-json") from None
    def depth(item, level):
        require(level <= 32, "input-depth")
        if type(item) is dict:
            for child in item.values():
                depth(child, level + 1)
        elif type(item) is list:
            for child in item:
                depth(child, level + 1)
    depth(value, 0)
    return value


def binding(value, version=1):
    fields(value, ("repository", "base", "tree", "parent", "request", "issue", "sources"))
    choice(value["repository"], ("AlloysP/fixtureguard",))
    for name in ("base", "tree", "parent"):
        digest(value[name], 40)
    if version == 3:
        request_record(value["request"])
    else:
        digest(value["request"])
    issue = value["issue"]
    fields(issue, ("number", "id", "updated_at", "title_sha256", "body_sha256", "comments"))
    integer(issue["number"])
    integer(issue["id"])
    stamp(issue["updated_at"])
    digest(issue["title_sha256"])
    digest(issue["body_sha256"])
    sequence(issue["comments"])
    for comment in issue["comments"]:
        fields(comment, ("id", "updated_at", "sha256"))
        integer(comment["id"])
        stamp(comment["updated_at"])
        digest(comment["sha256"])
    ordered([c["id"] for c in issue["comments"]])
    sequence(value["sources"], 4)
    for source in value["sources"]:
        fields(source, ("path", "mode", "blob") + (("sha256",) if version == 1 else ()))
        path(source["path"])
        choice(source["mode"], ("100644", "100755"))
        digest(source["blob"], 40)
        if version == 1:
            digest(source["sha256"])
    paths = [s["path"] for s in value["sources"]]
    require(paths[0] == "AGENTS.md", "root-first")
    require(len(set(paths)) == len(paths), "duplicate-item")
    ordered(paths[1:])
    require({GUIDE, REGISTRY, SELF} <= set(paths), "missing-source")
    return set(paths)


def request_record(value):
    """Validate exact adopted content, never infer its authority or meaning."""
    require(value is not None, "request-unavailable")
    fields(value, ("format", "context", "text", "permissions"))
    choice(value["format"], (REQUEST_EVIDENCE,))
    context = value["context"]
    fields(context, ("repository", "base", "tree", "parent", "issue_number",
                     "issue_id", "issue_updated_at"))
    choice(context["repository"], ("AlloysP/fixtureguard",))
    for name in ("base", "tree", "parent"):
        digest(context[name], 40)
    for name in ("issue_number", "issue_id"):
        integer(context[name])
    stamp(context["issue_updated_at"])
    content = value["text"]
    require(type(content) is str, "wrong-type")
    require(0 < len(content) <= 4096 and bool(content.strip()), "request-framing")
    require(not any((ord(char) < 32 and char != "\n") or 127 <= ord(char) <= 159
                    or 0xD800 <= ord(char) <= 0xDFFF for char in content),
            "request-framing")
    fields(value["permissions"], PHASES)
    sources = set()
    for fact in value["permissions"].values():
        fields(fact, ("allow", "deny", "source"))
        if fact["source"] != "current-request":
            path(fact["source"])
            sources.add(fact["source"])
    permissions(value["permissions"], sources)
    return value


def request_bytes(value):
    """Closed canonical request commitment; JSON spelling is not source text."""
    request_record(value)
    return (json_value(value) + "\n").encode("ascii")


def request_identity(value):
    """Compute locally, without requiring a Human-provided digest."""
    return hashlib.sha256(request_bytes(value)).hexdigest()


def handoff_candidate(value):
    """Keep the adopted source distinct from candidate and observed assertions."""
    if type(value) is dict and value.get("format") == FORMAT_V3:
        raise Rejection("request-unavailable")
    if type(value) is dict and value.get("format") == HANDOFF_V3:
        require("request_evidence" in value, "request-unavailable")
        fields(value, ("format", "request_evidence", "task_data"))
        request_record(value["request_evidence"])
        candidate = value["task_data"]
        require(type(candidate) is dict, "wrong-type")
        choice(candidate.get("format"), (FORMAT_V3,))
        return candidate, value["request_evidence"]
    return value, None


def verify_request_binding(source, value):
    """Compare each commitment to the independently adopted outer source."""
    require(request_bytes(source) == request_bytes(value["request"]),
            "request-identity")
    issue = value["issue"]
    context = {name: value[name] for name in ("repository", "base", "tree", "parent")}
    context.update(issue_number=issue["number"], issue_id=issue["id"],
                   issue_updated_at=issue["updated_at"])
    require(source["context"] == context, "request-identity")


def permissions(value, sources):
    fields(value, PHASES)
    for phase in PHASES:
        fact = value[phase]
        fields(fact, ("allow", "deny", "source"))
        boolean(fact["allow"])
        boolean(fact["deny"])
        choice(fact["source"], sources | {"current-request"})
        require(fact["allow"] != fact["deny"], "phase-contradiction")
    allowed = {p for p in PHASES if value[p]["allow"]}
    require("human_actions" not in allowed, "human-controlled")
    require(not allowed.intersection(PHASES[3:9]) or "execute" in allowed,
            "phase-dependency")
    for child, parents in {
        "generate": ("inspect",), "execute": ("inspect", "generate"),
        "commit": ("repository_mutation", "git_mutation"),
        "push": ("git_mutation", "github_mutation", "commit"),
        "draft_pr": ("github_mutation", "push"),
    }.items():
        require(child not in allowed or set(parents) <= allowed, "phase-dependency")
    return allowed


def owner_specs(values, sources, observed=False, version=1):
    sequence(values)
    identity = "contract_sha256" if version == 1 else "contract_blob"
    for owner in values:
        fields(owner, ("id", "source", identity, "framing")
               + (("status",) if observed else ()))
        choice(owner["id"], OWNER_PATHS)
        choice(owner["source"], sources)
        require(owner["source"] == OWNER_PATHS[owner["id"]], "owner-identity")
        digest(owner[identity], 64 if version == 1 else 40)
        choice(owner["framing"], ("owner-native", "reconstructed"))
        require(owner["framing"] == "owner-native", "owner-framing")
        if observed:
            choice(owner["status"], ("verified", "unavailable", "unverifiable"))
            require(owner["status"] == "verified", "owner-unavailable")
    ordered([o["id"] for o in values])


def verify_owner_bytes(expected_identity, observed_identity, owning_bytes, supplied_bytes, *, version=1):
    """Compare exact owner output; caller obtains it from the bound owner itself.

    No serializer, normalization, digest substitute or callback execution here.
    This receiver-side handoff check grants no task execution authority.
    """
    require(type(version) is int and version in (1, 2, 3), "unsupported-value")
    digest(expected_identity, 64 if version == 1 else 40)
    digest(observed_identity, 64 if version == 1 else 40)
    require(expected_identity == observed_identity, "owner-identity")
    require(type(owning_bytes) is bytes and type(supplied_bytes) is bytes,
            "wrong-type")
    require(owning_bytes == supplied_bytes, "owner-framing")


def validate(data, observed, renderer_sha256):
    data, request_source = handoff_candidate(data)
    fields(data, ("format", "renderer", "binding", "permissions", "metadata", "task",
                  "checks", "owners", "prerequisites", "helper", "regressions", "decision_change"))
    choice(data["format"], (FORMAT, FORMAT_V2, FORMAT_V3))
    version = {FORMAT: 1, FORMAT_V2: 2, FORMAT_V3: 3}[data["format"]]
    choice(data["renderer"], ({1: RENDERER, 2: RENDERER_V2, 3: RENDERER_V3}[version],))
    sources = binding(data["binding"], version)
    if version == 3:
        verify_request_binding(request_source, data["binding"])
    allowed = permissions(data["permissions"], sources)
    if version == 3:
        permissions(request_source["permissions"], sources)
        require(data["permissions"] == request_source["permissions"], "authority-mismatch")
    require("generate" in allowed, "generation-denied")
    renderer_field = "renderer_sha256" if version == 1 else "renderer_blob"
    fields(observed, ("format", "binding", "permissions", renderer_field, "checkout",
                      "owners", "prerequisites", "helper"))
    choice(observed["format"], ({1: OBSERVATIONS, 2: OBSERVATIONS_V2,
                                 3: OBSERVATIONS_V3}[version],))
    binding(observed["binding"], version)
    if version == 3:
        verify_request_binding(request_source, observed["binding"])
    require(data["binding"] == observed["binding"], "stale-source")
    permissions(observed["permissions"], sources)
    if version == 3:
        require(observed["permissions"] == request_source["permissions"], "authority-mismatch")
    require(data["permissions"] == observed["permissions"], "authority-mismatch")
    digest(renderer_sha256, 64 if version == 1 else 40)
    digest(observed[renderer_field], 64 if version == 1 else 40)
    renderer_source = next(s for s in data["binding"]["sources"] if s["path"] == SELF)
    require(renderer_source["sha256" if version == 1 else "blob"]
            == observed[renderer_field] == renderer_sha256,
            "renderer-identity")
    checkout = observed["checkout"]
    fields(checkout, ("role", "head", "clean"))
    choice(checkout["role"], ("ambient", "required-base"))
    if checkout["head"] is not None:
        digest(checkout["head"], 40)
    boolean(checkout["clean"])
    if checkout["role"] == "required-base":
        require(checkout["head"] == data["binding"]["base"] and checkout["clean"],
                "checkout-at-base")

    metadata = data["metadata"]
    fields(metadata, METADATA)
    choice(metadata["codex_chat_recommendation"], ("same_chat", "new_chat"))
    for name in ("codex_pursue_goal_boolean", "codex_plan_mode_boolean"):
        boolean(metadata[name])
    require(not (metadata["codex_pursue_goal_boolean"] and metadata["codex_plan_mode_boolean"]),
            "goal-plan-conflict")
    choice(metadata["codex_reasoning"],
           ("Light", "Medium", "High", "Extra High", "Max", "Ultra"))
    choice(metadata["prompt_mode"], ("short", "long"))
    for name in ("codex_reasoning_reason", "codex_mode_reason", "prompt_mode_reason"):
        prose(metadata[name])
    task = data["task"]
    fields(task, TEXT_FIELDS + LIST_FIELDS)
    for name in TEXT_FIELDS:
        prose(task[name])
    choice(task["objective_kind"], ("ordinary", "dedicated decision change"))
    for name in LIST_FIELDS:
        sequence(task[name], 0 if name in ("human_blockers", "touched_paths", "excluded_paths") else 1)
        for item in task[name]:
            (path if name in ("touched_paths", "excluded_paths") else prose)(item)
        require(len(set(task[name])) == len(task[name]), "duplicate-item")
    for name in ("touched_paths", "excluded_paths"):
        ordered(task[name])
    for changed in task["touched_paths"]:
        require(not any(changed == excluded or changed.startswith(excluded + "/")
                        or excluded.startswith(changed + "/") for excluded in task["excluded_paths"]),
                "scope-conflict")
    require("repository_mutation" not in allowed or bool(task["touched_paths"]), "scope-conflict")
    require(not task["human_blockers"] or "execute" not in allowed, "human-blocker")
    sequence(data["checks"], 1)
    for check in data["checks"]:
        choice(check, CHECK_OWNERS)
        require(CHECK_OWNERS[check] in sources, "missing-source")
    ordered(data["checks"])
    owner_specs(data["owners"], sources, version=version)
    owner_specs(observed["owners"], sources, observed=True, version=version)
    require([{k: v for k, v in o.items() if k != "status"} for o in observed["owners"]]
            == data["owners"], "owner-identity")
    require(set(data["checks"]) <= {o["id"] for o in data["owners"]}, "missing-owner")
    if version >= 2:
        objects = {source["path"]: source["blob"] for source in data["binding"]["sources"]}
        for owner in data["owners"]:
            require(owner["contract_blob"] == objects[owner["source"]], "owner-identity")
    if any(o["id"] == "c6-observation" for o in data["owners"]):
        require(checkout["role"] == "required-base", "checkout-at-base")

    sequence(data["prerequisites"])
    sequence(observed["prerequisites"])
    for item in data["prerequisites"]:
        fields(item, ("id", "sha256", "acquisition", "source"))
        choice(item["id"], TOOLS)
        digest(item["sha256"])
        choice(item["acquisition"], ("present", "permitted-exact"))
        choice(item["source"], sources)
    for item in observed["prerequisites"]:
        fields(item, ("id", "sha256", "status"))
        choice(item["id"], TOOLS)
        digest(item["sha256"])
        choice(item["status"], ("present", "acquired", "unavailable", "unverifiable"))
    ordered([p["id"] for p in data["prerequisites"]])
    ordered([p["id"] for p in observed["prerequisites"]])
    require(len(data["prerequisites"]) == len(observed["prerequisites"]), "prerequisite-unavailable")
    for expected, actual in zip(data["prerequisites"], observed["prerequisites"]):
        require(actual["status"] in ("present", "acquired"), "prerequisite-unavailable")
        require(expected["id"] == actual["id"] and expected["sha256"] == actual["sha256"],
                "prerequisite-identity")
        require(actual["status"] != "acquired" or expected["acquisition"] == "permitted-exact",
                "acquisition-denied")
    choice(data["helper"], ("none", "native-static-before-use"))
    choice(observed["helper"], ("none", "passed", "syntax-failed", "unavailable"))
    require(observed["helper"] != "syntax-failed", "helper-syntax")
    require(observed["helper"] == ("none" if data["helper"] == "none" else "passed"), "helper-unavailable")
    sequence(data["regressions"])
    for regression in data["regressions"]:
        fields(regression, ("id", "targets", "application"))
        require(type(regression["id"]) is str, "wrong-type")
        require(re.fullmatch(r"RR-[0-9]{4}", regression["id"]) is not None, "invalid-value")
        sequence(regression["targets"], 1)
        for target in regression["targets"]:
            choice(target, REPLAY_TARGETS)
        ordered(regression["targets"])
        prose(regression["application"])
    ordered([r["id"] for r in data["regressions"]])
    if task["objective_kind"] == "ordinary":
        require(data["decision_change"] is None, "decision-boundary")
    else:
        fields(data["decision_change"], EVIDENCE)
        for value in data["decision_change"].values():
            prose(value)
    return data


def json_value(value):
    return json.dumps(value, ensure_ascii=True, sort_keys=True, separators=(",", ":"), allow_nan=False)


def manifest(data, delivery):
    task = data["task"]
    values = [("manifest_format", data.get("renderer", RENDERER)), ("permissions", data["permissions"]),
              ("commit_message", task["commit_message"])]
    values.extend((name, data["metadata"][name]) for name in METADATA)
    values.extend((("prompt_delivery", delivery),
                   ("prompt_delivery_reason", "Recommendation-neutral 22000-character ceiling; no content omitted."),
                   ("paste_budget_chars", 25000), ("repo", data["binding"]["repository"]),
                   ("github_connector_ref", data["binding"])))
    values.extend((name, task[name]) for name in TEXT_FIELDS if name != "commit_message")
    values.extend((name, task[name]) for name in LIST_FIELDS)
    values.extend((("validation_contracts", data["checks"]), ("owner_contracts", data["owners"]),
                   ("prerequisites", data["prerequisites"]), ("helper_gate", data["helper"]),
                   ("repair_regressions_replayed", [r["id"] for r in data["regressions"]]),
                   ("repair_regression_application", data["regressions"])))
    text = "Task Manifest\n\n" + "".join("- " + name + ": " + json_value(value) + "\n" for name, value in values)
    if data["decision_change"] is not None:
        text += "\nDecision Change Evidence\n\n"
        text += "".join("- " + name + ": " + json_value(data["decision_change"][name]) + "\n" for name in EVIDENCE)
    return text


def render_validated(data):
    paste = manifest(data, "paste")
    neutral_size = len(paste) + len("same_chat") - len(data["metadata"]["codex_chat_recommendation"])
    text = paste if neutral_size <= 22000 else LAUNCHER + manifest(data, "file")
    return text.encode("ascii")


def render(task_bytes, observation_bytes, renderer_sha256):
    """Pure projection; observations must have been independently established."""
    return render_validated(validate(decode(task_bytes), decode(observation_bytes), renderer_sha256))


def git_object_identity(kind, raw):
    require(kind in ("blob", "tree", "commit") and type(raw) is bytes, "wrong-type")
    return hashlib.sha1(kind.encode("ascii") + b" " + str(len(raw)).encode("ascii")
                        + b"\0" + raw).hexdigest()


def git_blob_identity(raw):
    return git_object_identity("blob", raw)


def git_read(repository_dir, arguments, limit=SOURCE_LIMIT):
    """Private fixed-argv receiver operations; no task-data command transport."""
    environment = {key: value for key, value in os.environ.items()
                   if not key.startswith("GIT_")}
    environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                       GIT_TERMINAL_PROMPT="0", GIT_NO_LAZY_FETCH="1",
                       GIT_NO_REPLACE_OBJECTS="1", LC_ALL="C")
    try:
        result = subprocess.run(
            ["git", "--no-replace-objects", "-C", os.fspath(repository_dir), *arguments],
            stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
            env=environment, timeout=30, check=False)
    except (OSError, ValueError, subprocess.SubprocessError):
        raise Rejection("source-unavailable") from None
    require(result.returncode == 0 and len(result.stdout) <= limit, "source-unavailable")
    return result.stdout


def git_object_bytes(repository_dir, object_id, kind):
    require(git_read(repository_dir, ["cat-file", "-t", object_id], 32)
            == kind.encode("ascii") + b"\n", "stale-source")
    size = git_read(repository_dir, ["cat-file", "-s", object_id], 32)
    require(re.fullmatch(rb"(?:0|[1-9][0-9]*)\n", size) is not None,
            "source-unavailable")
    require(int(size) <= SOURCE_LIMIT, "source-unavailable")
    raw = git_read(repository_dir, ["cat-file", kind, object_id])
    require(len(raw) == int(size) and git_object_identity(kind, raw) == object_id,
            "stale-source")
    return raw


def tree_entries(raw):
    """Read exact Git tree bytes, without workspace paths or replacement refs."""
    entries = {}
    offset = 0
    while offset < len(raw):
        space = raw.find(b" ", offset)
        nul = raw.find(b"\0", space + 1)
        require(space > offset and nul > space + 1 and nul + 21 <= len(raw),
                "stale-source")
        mode, name = raw[offset:space], raw[space + 1:nul]
        require(name not in entries and b"/" not in name and name not in (b".", b".."),
                "stale-source")
        entries[name] = (mode, raw[nul + 1:nul + 21].hex())
        offset = nul + 21
    return entries


def commit_tree_and_parents(raw):
    """Parse one authenticated non-root commit's complete ordered parent block."""
    header, separator, _ = raw.partition(b"\n\n")
    lines = header.split(b"\n")
    require(bool(separator) and len(lines) >= 3
            and re.fullmatch(rb"tree [0-9a-f]{40}", lines[0]) is not None,
            "stale-source")
    parents = []
    offset = 1
    while offset < len(lines):
        line = lines[offset]
        if re.fullmatch(rb"parent [0-9a-f]{40}", line) is not None:
            parents.append(line[7:].decode("ascii"))
            offset += 1
            continue
        require(re.match(rb"parent(?:[ \t]|$)", line) is None,
                "stale-source")
        break
    require(parents, "stale-source")
    for line in lines[offset:]:
        require(re.match(rb"(?:tree|parent)(?:[ \t]|$)", line) is None,
                "stale-source")
    return lines[0][5:].decode("ascii"), parents


def verify_git_sources(expected, repository_dir, *, version=2):
    """Independently acquire a v2/v3 exact snapshot, never an ancestry assertion.

    The explicit receiver repository may have another ambient HEAD. A shallow
    repository can supply all required objects; the raw base commit must still
    bind its complete ordered parent block and first-parent projection. Missing
    parent history is neither traversed nor reported as complete history. No
    fetch, fallback or source substitution.
    """
    require(type(version) is int and version in (2, 3), "unsupported-value")
    binding(expected, version)
    origin = git_read(repository_dir, ["config", "--local", "--no-includes",
                                       "--get-all", "remote.origin.url"], 256)
    require(origin in (
        b"https://github.com/AlloysP/fixtureguard.git\n",
        b"https://github.com/AlloysP/fixtureguard\n",
        b"git@github.com:AlloysP/fixtureguard.git\n",
        b"ssh://git@github.com/AlloysP/fixtureguard.git\n",
    ), "stale-source")
    require(git_read(repository_dir, ["rev-parse", "--show-object-format"], 32)
            == b"sha1\n", "source-unavailable")
    commit = git_object_bytes(repository_dir, expected["base"], "commit")
    tree, parents = commit_tree_and_parents(commit)
    require(tree == expected["tree"] and parents[0] == expected["parent"],
            "stale-source")
    trees = {}
    acquired = {}
    for source in expected["sources"]:
        tree_id = expected["tree"]
        parts = source["path"].encode("ascii").split(b"/")
        for index, part in enumerate(parts):
            if tree_id not in trees:
                trees[tree_id] = tree_entries(git_object_bytes(repository_dir, tree_id, "tree"))
            require(part in trees[tree_id], "stale-source")
            mode, object_id = trees[tree_id][part]
            if index < len(parts) - 1:
                require(mode == b"40000", "stale-source")
                tree_id = object_id
            else:
                require(mode == source["mode"].encode("ascii")
                        and object_id == source["blob"], "stale-source")
                acquired[source["path"]] = git_object_bytes(repository_dir, object_id, "blob")
    return acquired


def receive(task_bytes, observation_bytes, repository_dir, renderer_bytes):
    """One receiving boundary; pure rendering follows exact v2/v3 Git acquisition.

    Request/issue/permission and prerequisite observations remain independently
    acquired and adjudicated by the receiver under the guide. Git acquisition
    verifies actual objects even when both supplied records assert the same lie.
    Owner bindings identify their complete source, including native interfaces;
    later authorized operations must consume those interfaces unchanged.
    """
    data, observed = decode(task_bytes), decode(observation_bytes)
    git_version = type(data) is dict and data.get("format") in (FORMAT_V2, HANDOFF_V3)
    identity = git_blob_identity(renderer_bytes) if git_version else hashlib.sha256(renderer_bytes).hexdigest()
    data = validate(data, observed, identity)
    if git_version:
        version = 3 if data["format"] == FORMAT_V3 else 2
        acquired = verify_git_sources(observed["binding"], repository_dir, version=version)
        require(acquired[SELF] == renderer_bytes, "renderer-identity")
        # Contract identities are already checked against these exact acquired
        # source objects. No owner is executed merely to render a task artifact.
    return render_validated(data)


def regular_bytes(filename):
    try:
        source = Path(filename)
        require(stat.S_ISREG(source.lstat().st_mode), "unavailable-input")
        with source.open("rb") as stream:
            raw = stream.read(LIMIT + 1)
        require(len(raw) <= LIMIT, "input-size")
        return raw
    except OSError:
        raise Rejection("unavailable-input") from None


def main(arguments):
    try:
        require(len(arguments) == 4 and arguments[0] == "--task-data"
                and arguments[2] == "--observations", "malformed-usage")
        # Both required bounded files are acquired before decoding/version
        # dispatch. Preserve the v1 unavailable/oversize/nonregular precedence.
        task_bytes = regular_bytes(arguments[1])
        observation_bytes = regular_bytes(arguments[3])
        output = receive(task_bytes, observation_bytes, Path("."), Path(__file__).read_bytes())
        sys.stdout.buffer.write(output)
        sys.stdout.buffer.flush()
        return 0
    except Rejection as failure:
        category = str(failure)
    except Exception:
        category = "tool-failure"
    sys.stderr.write(RENDERER + ": " + category + "\n")
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

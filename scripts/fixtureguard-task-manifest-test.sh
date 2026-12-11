#!/usr/bin/env bash
set -euo pipefail
script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
python3 - "$script_dir/fixtureguard-task-manifest.py" <<'PY'
"""Independent synthetic wire and owner controls; never execute a target task."""
import ast
import copy
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import stat
import subprocess
import sys
import tempfile
import unittest
from unittest import mock

sys.dont_write_bytecode = True
TOOL = Path(sys.argv.pop()).resolve()
spec = importlib.util.spec_from_file_location("task_manifest", TOOL)
tm = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tm)
TOOL_HASH = hashlib.sha256(TOOL.read_bytes()).hexdigest()
ROOT = TOOL.parent.parent
EVALUATOR = TOOL.parent / "docs-check-provenance.py"
PROVENANCE_FAILURE = b"fixtureguard.docs-check-provenance.v1 error=invalid-observation\n"
PROVENANCE_FULL = b"fixtureguard.docs-check-provenance.v1 outcome=qualified envelope=full\n"
PROVENANCE_SHALLOW = b"fixtureguard.docs-check-provenance.v1 outcome=qualified envelope=shallow\n"
# D051: a genuine depth-1 checkout fails closed on the production path through
# the retained Issue #107 and #109 base-availability checks.
SHALLOW_PRODUCTION_STDERR = (
    b"docs-check: Issue 107 base is unavailable at "
    b"54e86c6a1fd0ddc1a2d5efd1c69ed6dcba7e96af\n"
    b"docs-check: Issue 109 historical objective base is unavailable at "
    b"fe7318efbc8053ef79347b0564fcd3c82161d3e6\n"
    b"docs-check: FAIL (2 contract issue(s))\n")
# D041/D048: the admitted historical transition anchor (merge of PR #402). The
# retained V2/V3/V4 cases run against this fixed revision's own committed
# guard; D051 retired the live current-objective observation.
PROVENANCE_ANCHOR = "5a3e8a66c5f69e23579f3b9c3d0e5cc323d56f69"


def wire(value):
    return json.dumps(value, ensure_ascii=False).encode("utf-8")


def independent_blob(raw):
    return hashlib.sha1(b"blob " + str(len(raw)).encode("ascii") + b"\0" + raw).hexdigest()


class GitSourceFixture:
    """Independent real Git metadata and bytes, never production observations."""

    def __enter__(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="fixtureguard-source-test-")
        self.root = Path(self.temporary.name) / "repository"
        self.root.mkdir()
        self.environment = {key: value for key, value in os.environ.items()
                            if not key.startswith("GIT_")}
        self.environment.update(GIT_AUTHOR_NAME="Synthetic", GIT_AUTHOR_EMAIL="synthetic@example.invalid",
                                GIT_COMMITTER_NAME="Synthetic", GIT_COMMITTER_EMAIL="synthetic@example.invalid",
                                GIT_AUTHOR_DATE="2026-01-01T00:00:00Z",
                                GIT_COMMITTER_DATE="2026-01-01T00:00:00Z",
                                GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
        self.git("init", "--quiet", "--initial-branch=main")
        self.git("config", "remote.origin.url", "https://github.com/AlloysP/fixtureguard.git")
        self.root.joinpath("synthetic-parent.md").write_bytes(b"Synthetic parent.\n")
        self.git("add", "synthetic-parent.md")
        self.git("commit", "--quiet", "--no-gpg-sign", "-m", "Synthetic parent")
        self.parent = self.git("rev-parse", "HEAD").decode().strip()
        repository = TOOL.parent.parent
        names = ("AGENTS.md", "docs/guides/codex-prompt-generator-template.md",
                 "docs/guides/codex-repair-regressions.md",
                 "docs/guides/task-manifest-source-admission.md", "scripts/docs-check.sh",
                 "scripts/fixtureguard-task-manifest.py")
        self.payloads = {name: repository.joinpath(name).read_bytes() for name in names}
        self.modes = {name: "100755" if repository.joinpath(name).stat().st_mode & 0o111 else "100644"
                      for name in names}
        for name, raw in self.payloads.items():
            target = self.root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(raw)
            target.chmod(0o755 if self.modes[name] == "100755" else 0o644)
        self.git("add", "--", *names)
        self.git("commit", "--quiet", "--no-gpg-sign", "-m", "Synthetic exact sources")
        self.base = self.git("rev-parse", "HEAD").decode().strip()
        self.tree = self.git("rev-parse", "HEAD^{tree}").decode().strip()
        self.sources = []
        for name in names:
            mode_type_blob, acquired_path = self.git("ls-tree", "-z", self.base, "--", name).rstrip(b"\0").split(b"\t")
            mode, kind, blob = mode_type_blob.decode().split()
            assert kind == "blob" and acquired_path.decode() == name
            assert blob == independent_blob(self.payloads[name]) and mode == self.modes[name]
            self.sources.append({"path": name, "mode": mode, "blob": blob})
        self.data, self.observed = example()
        self.data.update(format="fixtureguard.task-data.v2", renderer="fixtureguard.task-manifest.v2")
        self.data["binding"].update(base=self.base, tree=self.tree, parent=self.parent, sources=self.sources)
        self.data["checks"] = ["docs", "native-static"]
        self.data["owners"] = [{"id": name, "source": source, "contract_blob": independent_blob(self.payloads[source]),
                                "framing": "owner-native"}
                               for name, source in (("docs", "scripts/docs-check.sh"),
                                                    ("native-static", "scripts/fixtureguard-task-manifest.py"))]
        self.observed.update(format="fixtureguard.task-observations.v2",
                             binding=copy.deepcopy(self.data["binding"]),
                             owners=[{**owner, "status": "verified"} for owner in self.data["owners"]],
                             renderer_blob=independent_blob(TOOL.read_bytes()))
        del self.observed["renderer_sha256"]
        return self

    def git(self, *arguments, input=None):
        result = subprocess.run(["git", "-c", "core.hooksPath=" + os.devnull,
                                 "-C", str(self.root), *arguments], env=self.environment, input=input,
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
        if result.returncode:
            raise AssertionError("synthetic Git fixture operation failed")
        return result.stdout

    def bind_raw_commit(self, raw, first_parent):
        identity = self.git(
            "hash-object", "--literally", "-t", "commit", "-w", "--stdin",
            input=raw).decode().strip()
        self.base = identity
        self.parent = first_parent
        self.data["binding"].update(
            base=identity, tree=self.tree, parent=first_parent)
        self.observed["binding"] = copy.deepcopy(self.data["binding"])
        return identity

    def bind_parent_block(self, parents):
        if not parents:
            raise AssertionError("synthetic parent block must be nonempty")
        raw = (
            "tree " + self.tree + "\n"
            + "".join("parent " + parent + "\n" for parent in parents)
            + "author Synthetic <synthetic@example.invalid> 1767225600 +0000\n"
              "committer Synthetic <synthetic@example.invalid> 1767225600 +0000\n"
              "\nSynthetic ordered parent block.\n"
        ).encode("ascii")
        return self.bind_raw_commit(raw, parents[0])

    def receive(self, data=None, observed=None, root=None, renderer=None):
        return tm.receive(wire(self.data if data is None else data),
                          wire(self.observed if observed is None else observed),
                          self.root if root is None else root,
                          TOOL.read_bytes() if renderer is None else renderer)

    def __exit__(self, *_):
        self.temporary.cleanup()


def clean_environment(extra=None):
    environment = {key: value for key, value in os.environ.items()
                   if not key.startswith("GIT_")}
    environment.update(GIT_AUTHOR_NAME="Synthetic",
                       GIT_AUTHOR_EMAIL="synthetic@example.invalid",
                       GIT_COMMITTER_NAME="Synthetic",
                       GIT_COMMITTER_EMAIL="synthetic@example.invalid",
                       GIT_AUTHOR_DATE="2026-01-01T00:00:00Z",
                       GIT_COMMITTER_DATE="2026-01-01T00:00:00Z",
                       GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
    if extra:
        environment.update(extra)
    return environment


def shell_function(source, name):
    matches = re.findall(r"(?ms)^" + re.escape(name) + r"\(\) \{\n.*?^\}\n",
                         source)
    if len(matches) != 1:
        raise AssertionError("production provenance function inventory invalid")
    return matches[0]


def provenance_harness_program(root=ROOT):
    guard = Path(root).joinpath("scripts/docs-check.sh").read_text()
    legacy_marker = (
        "# Current-objective normalized retired-lineage representation BEGIN")
    start = guard.index(legacy_marker)
    end = guard.index("\ncurrent_objective_scope_path_is_authorized() {", start)
    source_records = guard[start:end] + "\n"
    definitions = []
    for name in ("golden_corpus_resource_directory",
                 "documentation_consistency_resource_directory"):
        match = re.search(r"(?m)^" + re.escape(name) + r"=.*$", guard)
        if match is None:
            raise AssertionError("production opaque-resource scalar missing")
        definitions.append(match.group(0) + "\n")
    for name in ("golden_corpus_resource_paths",
                 "documentation_consistency_resource_paths"):
        match = re.search(r"(?ms)^" + re.escape(name) + r"=\(\n.*?^\)\n", guard)
        if match is None:
            raise AssertionError("production opaque-resource array missing")
        definitions.append(match.group(0))
    names = (
        "issue122_path_is_opaque_resource",
        "golden_corpus_path_is_opaque_resource",
        "documentation_consistency_path_is_opaque_resource",
        "static_guard_path_is_opaque_resource",
        "git_object_type_or_missing",
        "commit_tree_metadata_digest",
        "opaque_safe_index_entries",
        "nonopaque_commit_path_object",
        "current_objective_emit_record",
        "current_objective_emit_hex_record",
        "current_objective_safe_commit_header",
        "current_objective_file_state",
        "current_objective_emit_projection",
        "current_objective_emit_diff",
        "current_objective_emit_repository_path",
        "current_objective_emit_object_types",
        "current_objective_emit_commit_observation",
        "current_objective_emit_chain",
        "current_objective_emit_observations",
    )
    if "current_objective_projection_payload() {\n" in guard:
        offset = names.index("current_objective_emit_projection")
        names = (names[:offset] + ("current_objective_projection_payload",)
                 + names[offset:])
    functions = "".join(shell_function(guard, name) for name in names)
    prologue = (
        "set -euo pipefail\nexport LC_ALL=C\n"
        + "".join(definitions)
        + source_records
        + functions)
    # A historical V2/V3/V4 guard also needs its prerequisite inventory and its
    # once-observed active-base object.
    observation_function = shell_function(guard, "current_objective_emit_observations")
    historical_match = re.search(r"(?ms)^  names=\(\n(.*?)^  \)\n",
                                 observation_function)
    if historical_match is None:
        raise AssertionError("production historical prerequisite inventory missing")
    historical = shlex.split(historical_match.group(1))
    return (
        prologue
        + "".join(name + "=true\n" for name in historical)
        + "current_objective_active_base_object_status=unavailable\n"
          "current_objective_active_base_object_response=''\n"
          "if current_objective_active_base_type=$(git_object_type_or_missing "
          "\"$current_objective_base\"); then\n"
          "  current_objective_active_base_object_status=ok\n"
          "  current_objective_active_base_object_response="
          "\"$current_objective_base $current_objective_active_base_type\"\n"
          "fi\n"
          "current_objective_emit_observations\n"
    )


def acquire_provenance(root, extra_environment=None):
    return subprocess.run(
        ["bash"], input=provenance_harness_program(root).encode(), cwd=root,
        env=clean_environment(extra_environment), stdout=subprocess.PIPE,
        stderr=subprocess.PIPE, check=False, timeout=600)


def evaluate_provenance(payload, arguments=(), evaluator=EVALUATOR):
    return subprocess.run(
        ["/usr/bin/python3", "-I", "-S", str(evaluator), *arguments],
        input=payload, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        check=False, timeout=30)


def decode_provenance_records(payload):
    if not payload or not payload.endswith(b"\0"):
        raise AssertionError("invalid test transcript framing")
    fields = payload[:-1].split(b"\0")
    records = []
    offset = 0
    while offset < len(fields):
        tag = fields[offset].decode("ascii")
        count = int(fields[offset + 1].decode("ascii"))
        values = [value.decode("utf-8") for value in fields[offset + 2:offset + 2 + count]]
        records.append([tag, values])
        offset += count + 2
    if offset != len(fields):
        raise AssertionError("invalid test transcript cardinality")
    return records


def encode_provenance_records(records):
    payload = bytearray()
    for tag, values in records:
        payload.extend(tag.encode("ascii") + b"\0")
        payload.extend(str(len(values)).encode("ascii") + b"\0")
        for value in values:
            payload.extend(value.encode("utf-8") + b"\0")
    return bytes(payload)


def provenance_record(records, tag, occurrence=0):
    matches = [record for record in records if record[0] == tag]
    if occurrence >= len(matches):
        raise AssertionError("required provenance record missing")
    return matches[occurrence]


def unpack_provenance(value):
    raw = bytes.fromhex(value)
    if not raw:
        return []
    if not raw.endswith(b"\0"):
        raise AssertionError("invalid packed test field")
    return [field.decode("utf-8") for field in raw[:-1].split(b"\0")]


def pack_provenance(values):
    return b"".join(value.encode("utf-8") + b"\0" for value in values).hex()


def tree_projection_commitment(records, scope, tag, occurrence):
    values = provenance_record(records, tag, occurrence)[1]
    if values[1] != "ok":
        raise AssertionError("tree projection unavailable")
    fields = unpack_provenance(values[2])
    if len(fields) % 4:
        raise AssertionError("tree projection framing invalid")
    digest = hashlib.sha256()
    for offset in range(0, len(fields), 4):
        mode, kind, object_id, path = fields[offset:offset + 4]
        if path in scope:
            continue
        projected = (
            "OPAQUE" if path ==
            "fixtureguard-core/src/test/resources/"
            "documentation-consistency/matrix.tsv" else object_id)
        digest.update(
            f"{mode} {kind} {projected}\t{path}".encode("utf-8") + b"\0")
    return digest.hexdigest()


def retired_tree_commitment(records, scope, occurrence=-1):
    return tree_projection_commitment(
        records, scope, "lineage.terminal-projection", occurrence)


def active_workspace_commitment(records, scope):
    values = provenance_record(records, "active.workspace")[1]
    if values[0] != "ok":
        raise AssertionError("active workspace unavailable")
    fields = unpack_provenance(values[1])
    if len(fields) % 10:
        raise AssertionError("active workspace framing invalid")
    digest = hashlib.sha256()
    for offset in range(0, len(fields), 10):
        (index_mode, index_object, stage, path, _workspace_state,
         workspace_mode, workspace_hash_status, workspace_object,
         content_status, content_line) = fields[offset:offset + 10]
        if path in scope:
            continue
        if index_object == "OPAQUE":
            digest.update(
                f"{index_mode} OPAQUE {stage} {workspace_mode}\t{path}".encode(
                    "utf-8") + b"\0")
        else:
            if not (workspace_hash_status == content_status == "ok"
                    and workspace_object == index_object):
                raise AssertionError("active workspace object framing invalid")
            digest.update(
                f"{index_mode} {index_object} {stage}\t{workspace_mode}\t{path}".encode(
                    "utf-8") + b"\0")
            digest.update(content_line.encode("utf-8") + b"\n")
    return digest.hexdigest()


def active_workspace_entries(records):
    values = provenance_record(records, "active.workspace")[1]
    if values[0] != "ok":
        raise AssertionError("active workspace unavailable")
    fields = unpack_provenance(values[1])
    if len(fields) % 10:
        raise AssertionError("active workspace framing invalid")
    entries = {}
    for offset in range(0, len(fields), 10):
        entry = fields[offset:offset + 10]
        path = entry[3]
        if path in entries:
            raise AssertionError("duplicate active workspace path")
        entries[path] = entry
    return entries


def replace_shell_scalar(source, name, value):
    pattern = r"(?m)^" + re.escape(name) + r"=.*$"
    updated, count = re.subn(pattern, name + "=" + shlex.quote(value), source)
    if count != 1:
        raise AssertionError("shell scalar inventory invalid")
    return updated


def guard_self_digest(source):
    prefix = b"current_objective_guard_self_digest_expected="
    lines = source.splitlines(keepends=True)
    positions = [index for index, line in enumerate(lines)
                 if line.startswith(prefix)]
    if len(positions) != 1 or not lines[positions[0]].endswith(b"\n"):
        raise AssertionError("guard self-integrity assignment invalid")
    lines[positions[0]] = prefix + b"SELF\n"
    return hashlib.sha256(b"".join(lines)).hexdigest()


def refresh_retired_records_digest(records):
    arrays = [record[1] for record in records if record[0] == "source.array"]
    lineage_count = len(arrays[0])
    values = ["fixtureguard.retired-lineages.v1", str(lineage_count)]
    for index in range(lineage_count):
        values.extend(array[index] for array in arrays[:13])
    for commit, tree in zip(arrays[13], arrays[14]):
        values.extend((commit, tree))
    for status, path, object_id in zip(arrays[15], arrays[16], arrays[17]):
        values.extend((status, path, object_id))
    digest = hashlib.sha256(
        b"".join(value.encode("utf-8") + b"\0" for value in values)).hexdigest()
    provenance_record(records, "source.records-digest")[1][0] = digest


def legacy_v2_transcript(records):
    """Project one exact final lineage into the unchanged v2 grammar."""
    projected = copy.deepcopy(records)
    arrays = [record[1] for record in projected if record[0] == "source.array"]
    if len(arrays) != 21 or len(arrays[0]) < 2:
        raise AssertionError("successive provenance source inventory invalid")
    lineage_index = len(arrays[0]) - 1
    commit_offset = int(arrays[7][lineage_index])
    commit_count = int(arrays[8][lineage_index])
    scope_offset = int(arrays[9][lineage_index])
    scope_count = int(arrays[10][lineage_index])
    lineage_base = arrays[2][lineage_index]
    lineage_commits = arrays[13][commit_offset:commit_offset + commit_count]
    lineage_trees = arrays[14][commit_offset:commit_offset + commit_count]
    for column in range(13):
        arrays[column][:] = [arrays[column][lineage_index]]
    arrays[7][0] = "0"
    arrays[9][0] = "0"
    arrays[13][:] = lineage_commits
    arrays[14][:] = lineage_trees
    for column in range(15, 18):
        arrays[column][:] = arrays[column][scope_offset:scope_offset + scope_count]
    refresh_retired_records_digest(projected)
    provenance_record(projected, "version")[1][0] = (
        "fixtureguard.docs-check-provenance-observations.v2")
    provenance_record(projected, "source.handoff")[1][0] = lineage_base

    bridges = [record for record in projected if record[0] == "source.bridge"]
    commits = [record for record in projected if record[0] == "lineage.commit"]
    edges = [record for record in projected if record[0] == "lineage.edge"]
    terminals = [record for record in projected
                 if record[0] == "lineage.terminal-projection"]
    bridge_commits = [record for record in projected if record[0] == "bridge.commit"]
    bridge_edges = [record for record in projected if record[0] == "bridge.edge"]
    if not (len(bridges) == len(terminals) == len(bridge_commits)
            == len(bridge_edges) == lineage_index + 1):
        raise AssertionError("successive provenance bridge inventory invalid")
    selected_bridge = bridges[-1][1][1:]
    selected_commits = commits[commit_offset:commit_offset + commit_count]
    selected_edges = edges[commit_offset:commit_offset + commit_count]

    transition_objects = [lineage_base, *lineage_commits]
    if selected_bridge[0] == "merge-wrapper":
        transition_objects.append(selected_bridge[3])
    transition_fields = unpack_provenance(
        provenance_record(projected, "objects.transitions")[1][1])
    transition_map = {
        transition_fields[index]: transition_fields[index + 1:index + 3]
        for index in range(0, len(transition_fields), 3)
    }
    provenance_record(projected, "objects.transitions")[1][1] = pack_provenance(
        [field for object_id in transition_objects
         for field in (object_id, *transition_map[object_id])])
    tree_fields = unpack_provenance(
        provenance_record(projected, "objects.trees")[1][1])
    tree_map = {
        tree_fields[index]: tree_fields[index + 1:index + 3]
        for index in range(0, len(tree_fields), 3)
    }
    ordered_trees = list(dict.fromkeys(lineage_trees))
    provenance_record(projected, "objects.trees")[1][1] = pack_provenance(
        [field for object_id in ordered_trees
         for field in (object_id, *tree_map[object_id])])

    initial = provenance_record(projected, "history.initial-projection")[1]
    preceding_terminal = terminals[-2][1]
    initial[:] = [lineage_base, preceding_terminal[1], preceding_terminal[2]]

    output = []
    emitted_transition = False
    for record in projected:
        tag = record[0]
        if tag == "source.bridge-count":
            output.append(["source.transition", selected_bridge])
            emitted_transition = True
        elif tag == "source.bridge":
            continue
        elif tag in ("source.nested-wrapper", "bridge.inner-commit",
                     "bridge.inner-edge"):
            continue
        elif tag == "lineage.chain":
            if record is [item for item in projected if item[0] == tag][-1]:
                record[1][0] = "0"
                output.append(record)
        elif tag == "lineage.commit":
            if record in selected_commits:
                output.append(record)
        elif tag == "lineage.edge":
            if record in selected_edges:
                output.append(record)
        elif tag == "lineage.terminal-projection":
            if record is terminals[-1]:
                output.append(record)
        elif tag == "bridge.commit":
            if record is bridge_commits[-1]:
                record[0] = "transition.commit"
                output.append(record)
        elif tag == "bridge.edge":
            if record is bridge_edges[-1]:
                record[0] = "transition.edge"
                output.append(record)
        else:
            output.append(record)
    if not emitted_transition:
        raise AssertionError("successive provenance source bridge count missing")
    return output


def legacy_v3_transcript(records):
    """Project the complete non-nested suffix into the unchanged v3 grammar."""
    projected = copy.deepcopy(records)
    arrays = [record[1] for record in projected if record[0] == "source.array"]
    nested = [record for record in projected
              if record[0] == "source.nested-wrapper"]
    if len(arrays) != 21 or not nested:
        raise AssertionError("nested provenance source inventory invalid")
    start = max(int(record[1][0]) for record in nested) + 1
    lineage_count = len(arrays[0])
    if not 0 < start < lineage_count:
        raise AssertionError("v3 suffix provenance inventory invalid")
    commit_start = int(arrays[7][start])
    commit_end = int(arrays[7][-1]) + int(arrays[8][-1])
    scope_start = int(arrays[9][start])
    scope_end = int(arrays[9][-1]) + int(arrays[10][-1])
    for column in range(13):
        arrays[column][:] = arrays[column][start:]
    running = 0
    for index, count in enumerate(arrays[8]):
        arrays[7][index] = str(running)
        running += int(count)
    running = 0
    for index, count in enumerate(arrays[10]):
        arrays[9][index] = str(running)
        running += int(count)
    arrays[13][:] = arrays[13][commit_start:commit_end]
    arrays[14][:] = arrays[14][commit_start:commit_end]
    for column in range(15, 18):
        arrays[column][:] = arrays[column][scope_start:scope_end]
    refresh_retired_records_digest(projected)
    provenance_record(projected, "version")[1][0] = (
        "fixtureguard.docs-check-provenance-observations.v3")
    provenance_record(projected, "source.handoff")[1][0] = arrays[2][0]

    bridges = [record for record in projected if record[0] == "source.bridge"]
    chains = [record for record in projected if record[0] == "lineage.chain"]
    commits = [record for record in projected if record[0] == "lineage.commit"]
    edges = [record for record in projected if record[0] == "lineage.edge"]
    terminals = [record for record in projected
                 if record[0] == "lineage.terminal-projection"]
    bridge_commits = [record for record in projected if record[0] == "bridge.commit"]
    bridge_edges = [record for record in projected if record[0] == "bridge.edge"]
    selected_bridges = bridges[start:]
    selected_chains = chains[start:]
    selected_commits = commits[commit_start:commit_end]
    selected_edges = edges[commit_start:commit_end]
    selected_terminals = terminals[start:]
    selected_bridge_commits = bridge_commits[start:]
    selected_bridge_edges = bridge_edges[start:]
    expected_count = lineage_count - start
    if not (len(selected_bridges) == len(selected_chains)
            == len(selected_terminals) == len(selected_bridge_commits)
            == len(selected_bridge_edges) == expected_count):
        raise AssertionError("v3 suffix observation inventory invalid")
    for index, record in enumerate(selected_bridges):
        record[1][0] = str(index)
        if record[1][1] not in ("direct", "merge-wrapper"):
            raise AssertionError("v3 suffix contains nested bridge")
    for index, record in enumerate(selected_chains):
        record[1][0] = str(index)
    provenance_record(projected, "source.bridge-count")[1][0] = str(
        expected_count)

    transition_fields = unpack_provenance(
        provenance_record(projected, "objects.transitions")[1][1])
    transition_map = {
        transition_fields[index]: transition_fields[index + 1:index + 3]
        for index in range(0, len(transition_fields), 3)
    }
    transition_objects = [arrays[2][0], *arrays[13]]
    transition_objects.extend(
        record[1][4] for record in selected_bridges
        if record[1][1] == "merge-wrapper")
    provenance_record(projected, "objects.transitions")[1][1] = pack_provenance(
        [field for object_id in transition_objects
         for field in (object_id, *transition_map[object_id])])
    tree_fields = unpack_provenance(
        provenance_record(projected, "objects.trees")[1][1])
    tree_map = {
        tree_fields[index]: tree_fields[index + 1:index + 3]
        for index in range(0, len(tree_fields), 3)
    }
    ordered_trees = list(dict.fromkeys(arrays[14]))
    provenance_record(projected, "objects.trees")[1][1] = pack_provenance(
        [field for object_id in ordered_trees
         for field in (object_id, *tree_map[object_id])])

    initial = provenance_record(projected, "history.initial-projection")[1]
    preceding_terminal = terminals[start - 1][1]
    initial[:] = [arrays[2][0], preceding_terminal[1], preceding_terminal[2]]
    selected = {
        id(record)
        for group in (selected_bridges, selected_chains, selected_commits,
                      selected_edges, selected_terminals,
                      selected_bridge_commits, selected_bridge_edges)
        for record in group
    }
    filtered_tags = {
        "source.bridge", "lineage.chain", "lineage.commit", "lineage.edge",
        "lineage.terminal-projection", "bridge.commit", "bridge.edge",
    }
    output = []
    for record in projected:
        if record[0] in ("source.nested-wrapper", "bridge.inner-commit",
                         "bridge.inner-edge"):
            continue
        if record[0] in filtered_tags and id(record) not in selected:
            continue
        output.append(record)
    return output


class ProductionProvenanceFixture:
    """Disposable exact-tree candidates for the production provenance boundary."""

    def __init__(self, source=ROOT, revision=PROVENANCE_ANCHOR):
        self.source = Path(source)
        self.revision = revision

    def __enter__(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="fixtureguard-provenance-test-")
        self.root = Path(self.temporary.name) / "repository"
        self.environment = clean_environment()
        clone = subprocess.run(
            ["git", "clone", "--quiet", "--no-local", "--single-branch",
             "--no-tags", str(self.source), str(self.root)],
            env=self.environment, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
            check=False, timeout=120)
        if clone.returncode:
            raise AssertionError("production provenance fixture clone failed")
        self.git("remote", "set-url", "origin",
                 "https://github.com/AlloysP/fixtureguard.git")
        self.git("config", "user.name", "Synthetic")
        self.git("config", "user.email", "synthetic@example.invalid")
        # A fixed historical revision supplies its own committed guard.
        self.git("checkout", "--quiet", "--detach", self.revision)
        source_guard = self.root.joinpath("scripts/docs-check.sh").read_text()
        match = re.search(
            r"(?m)^current_objective_base=([0-9a-f]{40})$", source_guard)
        if match is None:
            raise AssertionError("active provenance base missing")
        self.base = match.group(1)
        observed_head = self.git("rev-parse", "HEAD").decode().strip()
        if observed_head != self.revision:
            raise AssertionError("historical provenance revision unavailable")
        guard = self.root.joinpath("scripts/docs-check.sh").read_text()
        match = re.search(r"(?m)^current_objective_base=([0-9a-f]{40})$", guard)
        if match is None:
            raise AssertionError("active provenance base missing")
        if match.group(1) != self.base:
            raise AssertionError("active provenance base drifted")
        parents = self.git(
            "rev-list", "--parents", "--max-count=1", observed_head
        ).decode().split()
        source_candidate = observed_head
        if len(parents) == 3 and parents[1] == self.base:
            source_candidate = parents[2]
            wrapper_tree = self.git(
                "rev-parse", observed_head + "^{tree}").decode().strip()
            source_tree = self.git(
                "rev-parse", source_candidate + "^{tree}").decode().strip()
            if wrapper_tree != source_tree:
                raise AssertionError("production hosted wrapper invalid")
        chain = self.git(
            "rev-list", "--first-parent", "--reverse",
            self.base + ".." + source_candidate
        ).decode().splitlines()
        if not 1 <= len(chain) <= 4 or chain[-1] != source_candidate:
            raise AssertionError("production provenance candidate shape invalid")
        parent = self.base
        for commit in chain:
            raw = self.git(
                "rev-list", "--parents", "--max-count=1", commit
            ).decode().split()
            if raw != [commit, parent]:
                raise AssertionError("production provenance candidate shape invalid")
            parent = commit
        self.tree = self.git(
            "rev-parse", source_candidate + "^{tree}").decode().strip()
        self.candidate = source_candidate
        if len(chain) != 1:
            self.candidate = self.git(
                "commit-tree", self.tree, "-p", self.base,
                input=b"Synthetic post-squash provenance candidate.\n"
            ).decode().strip()
        self.git("update-ref", "HEAD", self.candidate)
        self.boundary_count = 0
        self.shallow_count = 0
        return self

    def git(self, *arguments, input=None, check=True):
        result = self.git_result(*arguments, input=input)
        if check and result.returncode:
            raise AssertionError("production provenance fixture Git operation failed")
        return result.stdout

    def git_result(self, *arguments, input=None):
        return subprocess.run(
            ["git", "-c", "core.hooksPath=" + os.devnull,
             "-C", str(self.root), *arguments],
            env=self.environment, input=input, stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False, timeout=120)

    def use_retired_transition(self, kind):
        guard_path = self.root / "scripts/docs-check.sh"
        guard = guard_path.read_text()
        terminals = re.search(
            r"(?ms)^current_objective_retired_lineage_terminals=\(\n(.*?)^\)\n",
            guard)
        if terminals is None:
            raise AssertionError("retired terminal inventory missing")
        terminal = shlex.split(terminals.group(1))[-1]
        if kind == "direct":
            active_base = terminal
        elif kind == "single-wrapper":
            active_base = self.base
        else:
            raise AssertionError("unknown synthetic retired transition")
        if self.git("rev-parse", active_base + "^{tree}").decode().strip() != self.git(
                "rev-parse", self.base + "^{tree}").decode().strip():
            raise AssertionError("retired transition test requires equal base trees")
        guard = replace_shell_scalar(guard, "current_objective_base", active_base)
        guard = replace_shell_scalar(
            guard, "current_objective_guard_self_digest_expected", "SELF")
        guard = replace_shell_scalar(
            guard, "current_objective_guard_self_digest_expected",
            guard_self_digest(guard.encode("utf-8")))
        guard_path.write_text(guard)
        self.git("add", "--", "scripts/docs-check.sh")
        tree = self.git("write-tree").decode().strip()
        identity = self.git(
            "commit-tree", tree, "-p", active_base,
            input=b"Synthetic retired-to-active transition.\n"
        ).decode().strip()
        self.git("update-ref", "HEAD", identity)
        self.base = active_base
        self.tree = tree
        self.candidate = identity
        return identity

    def shallow_clone(self, branch=None):
        self.shallow_count += 1
        destination = Path(self.temporary.name) / (
            "shallow-" + str(self.shallow_count))
        arguments = [
            "git", "clone", "--quiet", "--depth", "1", "--no-tags",
        ]
        if branch is not None:
            arguments.extend(("--branch", branch))
        arguments.extend((self.root.resolve().as_uri(), str(destination)))
        result = subprocess.run(
            arguments, env=self.environment, stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False, timeout=120)
        if result.returncode:
            raise AssertionError("production shallow fixture clone failed")
        configured = subprocess.run(
            ["git", "-C", str(destination), "remote", "set-url", "origin",
             "https://github.com/AlloysP/fixtureguard.git"],
            env=self.environment, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
            check=False, timeout=30)
        if configured.returncode:
            raise AssertionError("production shallow fixture configuration failed")
        return destination

    def __exit__(self, *_):
        self.temporary.cleanup()


def example():
    # Explicit independent inventory: no production constants used as an oracle.
    sources = [{"path": name, "mode": "100644", "blob": "b" * 40,
                "sha256": TOOL_HASH if name.endswith("task-manifest.py") else "c" * 64}
               for name in ("AGENTS.md", "docs/guides/codex-prompt-generator-template.md",
                            "docs/guides/codex-repair-regressions.md",
                            "scripts/fixtureguard-task-manifest.py",
                            "scripts/fixtureguard-workflow.py")]
    identity = {"repository": "AlloysP/fixtureguard", "base": "a" * 40,
                "tree": "b" * 40, "parent": "c" * 40, "request": "d" * 64,
                "issue": {"number": 9001, "id": 900100,
                          "updated_at": "2026-01-01T00:00:00Z", "title_sha256": "e" * 64,
                          "body_sha256": "f" * 64, "comments": []}, "sources": sources}
    permissions = {phase: {"allow": phase in ("inspect", "generate"),
                           "deny": phase not in ("inspect", "generate"), "source": "current-request"}
                   for phase in ("inspect", "generate", "execute", "repository_mutation",
                                 "git_mutation", "github_mutation", "commit", "push", "draft_pr", "human_actions")}
    task = {
        "commit_message": "docs(process): synthetic bounded task",
        "objective_kind": "ordinary", "selected_objective": "Describe one synthetic process outcome.",
        "likely_milestone_scope": "Process qualification only.", "owner": "Synthetic owning surface.",
        "scope_class": "Bounded process work.", "same_surface_macro_slice": "One synthetic slice.",
        "validation_tier": "Synthetic deterministic positive and expected-red checks.",
        "task_summary": "Describe the synthetic objective for issue 9001.",
        "desired_outcome": "A complete inert handoff.", "consumers": ["Receiving agent."],
        "touched_paths": ["docs/synthetic.md"], "excluded_paths": ["fixtureguard-core"],
        "out_of_scope": ["Product changes."], "constraints": ["Do not execute the target task."],
        "acceptance_checks": ["The artifact grants no execution authority."], "human_blockers": [],
        "ambiguity_guidance": ["Stop on contradictory authority."],
        "stop_conditions": ["Stop when a required identity differs."],
        "final_response": ["Satisfy the root AGENTS.md handoff contract."]}
    data = {"format": "fixtureguard.task-data.v1", "renderer": "fixtureguard.task-manifest.v1",
            "binding": identity, "permissions": permissions,
            "metadata": {"codex_chat_recommendation": "new_chat", "codex_pursue_goal_boolean": False,
                         "codex_plan_mode_boolean": False, "codex_reasoning": "High",
                         "codex_reasoning_reason": "Governance floor.", "codex_mode_reason": "Inert generation.",
                         "prompt_mode": "short", "prompt_mode_reason": "Bounded synthetic outcome."},
            "task": task, "checks": ["native-static"],
            "owners": [{"id": "native-static", "source": "scripts/fixtureguard-task-manifest.py",
                        "contract_sha256": "a" * 64, "framing": "owner-native"}],
            "prerequisites": [], "helper": "none", "regressions": [], "decision_change": None}
    observed = {"format": "fixtureguard.task-observations.v1", "binding": copy.deepcopy(identity),
                "permissions": copy.deepcopy(permissions), "renderer_sha256": TOOL_HASH,
                "checkout": {"role": "ambient", "head": "e" * 40, "clean": False},
                "owners": [{**o, "status": "verified"} for o in data["owners"]],
                "prerequisites": [], "helper": "none"}
    return data, observed


def request_fixture(fixture):
    """Original adopted synthetic source; observations never copy task assertions."""
    source = {
        "format": "fixtureguard.request-evidence.v1",
        "context": {"repository": "AlloysP/fixtureguard", "base": fixture.base,
                    "tree": fixture.tree, "parent": fixture.parent, "issue_number": 9001,
                    "issue_id": 900100, "issue_updated_at": "2026-01-01T00:00:00Z"},
        "text": ("Generate one inert synthetic handoff; café.\n"
                 "Inspect and generate are allowed.\n"
                 "Execution, repository and Git mutations, GitHub mutations, commits, pushes, "
                 "draft pull requests and Human-controlled actions are denied.\n"),
        "permissions": {
            "inspect": {"allow": True, "deny": False, "source": "current-request"},
            "generate": {"allow": True, "deny": False, "source": "current-request"},
            "execute": {"allow": False, "deny": True, "source": "current-request"},
            "repository_mutation": {"allow": False, "deny": True, "source": "current-request"},
            "git_mutation": {"allow": False, "deny": True, "source": "current-request"},
            "github_mutation": {"allow": False, "deny": True, "source": "current-request"},
            "commit": {"allow": False, "deny": True, "source": "current-request"},
            "push": {"allow": False, "deny": True, "source": "current-request"},
            "draft_pr": {"allow": False, "deny": True, "source": "current-request"},
            "human_actions": {"allow": False, "deny": True, "source": "current-request"},
        },
    }
    original_source = wire(source)
    data, _ = example()
    data.update(format="fixtureguard.task-data.v3", renderer="fixtureguard.task-manifest.v3")
    data["binding"].update(base=fixture.base, tree=fixture.tree, parent=fixture.parent,
                           request=json.loads(original_source), sources=fixture.sources)
    data["checks"] = ["docs", "native-static"]
    data["owners"] = [{"id": name, "source": source_path,
                        "contract_blob": independent_blob(fixture.payloads[source_path]), "framing": "owner-native"}
                       for name, source_path in (("docs", "scripts/docs-check.sh"),
                                                 ("native-static", "scripts/fixtureguard-task-manifest.py"))]
    # Fresh Git metadata and the separately supplied original source are the
    # observation inputs. Neither data.binding nor data.permissions is read.
    observed_sources = []
    for name in fixture.payloads:
        metadata, acquired = fixture.git("ls-tree", "-z", fixture.base, "--", name).rstrip(b"\0").split(b"\t")
        mode, kind, blob = metadata.decode().split()
        assert kind == "blob" and acquired.decode() == name
        observed_sources.append({"path": name, "mode": mode, "blob": blob})
    observed = {
        "format": "fixtureguard.task-observations.v3",
        "binding": {"repository": "AlloysP/fixtureguard", "base": fixture.base,
                    "tree": fixture.tree, "parent": fixture.parent, "request": json.loads(original_source),
                    "issue": {"number": 9001, "id": 900100, "updated_at": "2026-01-01T00:00:00Z",
                              "title_sha256": "e" * 64, "body_sha256": "f" * 64, "comments": []},
                    "sources": observed_sources},
        "permissions": {phase: {"allow": allowed, "deny": not allowed, "source": "current-request"}
                        for phase, allowed in (("inspect", True), ("generate", True), ("execute", False),
                            ("repository_mutation", False), ("git_mutation", False), ("github_mutation", False),
                            ("commit", False), ("push", False), ("draft_pr", False), ("human_actions", False))},
        "renderer_blob": independent_blob(TOOL.read_bytes()),
        "checkout": {"role": "ambient", "head": None, "clean": False},
        "owners": [{"id": name, "source": source_path,
                    "contract_blob": independent_blob(fixture.payloads[source_path]),
                    "framing": "owner-native", "status": "verified"}
                   for name, source_path in (("docs", "scripts/docs-check.sh"),
                                             ("native-static", "scripts/fixtureguard-task-manifest.py"))],
        "prerequisites": [], "helper": "none",
    }
    return {"format": "fixtureguard.task-handoff.v3", "request_evidence": json.loads(original_source),
            "task_data": data}, observed


class SyntheticOwner:
    """The synthetic owner defines a non-JSON length-prefixed byte contract."""
    identity = hashlib.sha256(b"synthetic-owner-v1:decimal-length:payload:LF").hexdigest()

    def __init__(self):
        self.calls = 0

    def render(self, value):
        self.calls += 1
        return str(len(value)).encode("ascii") + b":" + value + b"\n"


class Qualification(unittest.TestCase):
    def setUp(self):
        self.data, self.observed = example()

    def render(self):
        return tm.render(wire(self.data), wire(self.observed), TOOL_HASH)

    def reject(self, category, operation=None):
        try:
            (operation or self.render)()
        except tm.Rejection as rejection:
            self.assertEqual(str(rejection), category)
        else:
            self.fail("expected stable rejection was absent")

    def sync_permissions(self):
        self.observed["permissions"] = copy.deepcopy(self.data["permissions"])

    def receive_request(self, fixture, handoff, observed):
        return tm.receive(wire(handoff), wire(observed), fixture.root, TOOL.read_bytes())

    def assert_provenance_success(self, result, expected):
        self.assertEqual((result.returncode, result.stdout, result.stderr),
                         (0, expected, b""))

    def assert_provenance_rejected(self, result):
        self.assertEqual((result.returncode, result.stdout, result.stderr),
                         (1, b"", PROVENANCE_FAILURE))

    def test_01_inert_generation_exact_fields_and_framing(self):
        result = self.render()
        self.assertTrue(result.startswith(b"Task Manifest\n\n- manifest_format: \"fixtureguard.task-manifest.v1\"\n"))
        self.assertTrue(result.endswith(b"\n"))
        self.assertFalse(result.endswith(b"\n\n"))
        lines = result.decode("ascii").splitlines()
        decoded = {line[2:].split(": ", 1)[0]: json.loads(line.split(": ", 1)[1])
                   for line in lines if line.startswith("- ")}
        names = [line[2:].split(": ", 1)[0] for line in lines if line.startswith("- ")]
        self.assertEqual(len(names), len(set(names)))
        self.assertEqual(names[-2:], ["repair_regressions_replayed", "repair_regression_application"])
        self.assertEqual(list(decoded), [
            "manifest_format", "permissions", "commit_message", "codex_chat_recommendation",
            "codex_pursue_goal_boolean", "codex_plan_mode_boolean", "codex_reasoning",
            "codex_reasoning_reason", "codex_mode_reason", "prompt_mode", "prompt_mode_reason",
            "prompt_delivery", "prompt_delivery_reason", "paste_budget_chars", "repo",
            "github_connector_ref", "objective_kind", "selected_objective", "likely_milestone_scope",
            "owner", "scope_class", "same_surface_macro_slice", "validation_tier", "task_summary",
            "desired_outcome", "consumers", "touched_paths", "excluded_paths", "out_of_scope",
            "constraints", "acceptance_checks", "human_blockers", "ambiguity_guidance",
            "stop_conditions", "final_response", "validation_contracts", "owner_contracts",
            "prerequisites", "helper_gate", "repair_regressions_replayed", "repair_regression_application"])
        self.assertEqual(decoded["permissions"]["execute"],
                         {"allow": False, "deny": True, "source": "current-request"})
        self.assertEqual(decoded["prompt_delivery"], "paste")
        self.assertEqual(decoded["paste_budget_chars"], 25000)

    def test_02_generation_denied_and_phase_dependencies(self):
        self.data["permissions"]["generate"].update(allow=False, deny=True)
        self.sync_permissions()
        self.reject("generation-denied")
        self.data, self.observed = example()
        self.data["permissions"]["commit"].update(allow=True, deny=False)
        self.sync_permissions()
        self.reject("phase-dependency")

    def test_03_rr0007_denial_remains_with_conflicting_positive_grants(self):
        for phase in ("generate", "execute", "repository_mutation", "git_mutation",
                      "github_mutation", "commit", "push", "draft_pr", "human_actions"):
            self.data, self.observed = example()
            self.assertTrue(self.render())
            self.data["permissions"][phase].update(allow=True, deny=True)
            self.assertIn("Do not execute the target task.", self.data["task"]["constraints"])
            self.reject("phase-contradiction")
        self.data, self.observed = example()
        self.data["permissions"]["human_actions"].update(allow=True, deny=False)
        self.reject("human-controlled")
        self.data, self.observed = example()
        self.data["permissions"]["execute"].update(allow=True, deny=False)
        # Independently admitted denial cannot be overwritten by candidate grant.
        self.reject("authority-mismatch")

    def test_04_closed_json_structure_and_types(self):
        original = wire(self.data)
        for raw, category in ((b"{", "malformed-json"), (b"\xef\xbb\xbf" + original, "malformed-json"),
                              (b"\xff", "malformed-json"), (b"NaN", "malformed-json"),
                              (b'{"format":1,"format":2}', "duplicate-field"),
                              (b'{"outer":{"x":1,"x":2}}', "duplicate-field")):
            self.reject(category, lambda raw=raw: tm.render(raw, wire(self.observed), TOOL_HASH))
        del self.data["task"]["owner"]
        self.reject("missing-field")
        self.data, self.observed = example()
        self.data["task"]["commands"] = []
        self.reject("extra-field")
        self.data, self.observed = example()
        self.data["metadata"]["codex_pursue_goal_boolean"] = "false"
        self.reject("wrong-type")
        self.data, self.observed = example()
        self.data["binding"]["issue"]["number"] = True
        self.reject("wrong-type")
        for label in ("Light", "Medium", "High", "Extra High", "Max", "Ultra"):
            self.data, self.observed = example()
            self.data["metadata"]["codex_reasoning"] = label
            self.assertTrue(self.render())
        for label in ("Future", "max", "Ultra "):
            self.data, self.observed = example()
            self.data["metadata"]["codex_reasoning"] = label
            self.reject("unsupported-value")
        self.data, self.observed = example()
        self.data["format"] = "fixtureguard.task-data.v2"
        self.reject("unsupported-value")

    def test_05_goal_plan_and_metadata_cannot_grant_authority(self):
        baseline = self.render()
        for name in ("codex_pursue_goal_boolean", "codex_plan_mode_boolean"):
            self.data["metadata"][name] = True
        self.reject("goal-plan-conflict")
        self.data, self.observed = example()
        for name, value in (("codex_chat_recommendation", "same_chat"),
                            ("codex_reasoning", "Ultra"), ("prompt_mode", "long"),
                            ("codex_pursue_goal_boolean", True)):
            self.data["metadata"][name] = value
        changed = self.render()
        self.assertEqual(baseline.splitlines()[3], changed.splitlines()[3])
        self.assertIn(b'"execute":{"allow":false,"deny":true', changed)

    def test_06_exact_sources_and_ambient_checkout(self):
        baseline = self.render()
        self.observed["checkout"] = {"role": "ambient", "head": None, "clean": True}
        self.assertEqual(self.render(), baseline)
        for key in ("base", "tree", "parent", "request"):
            self.data, self.observed = example()
            self.observed["binding"][key] = "9" * (64 if key == "request" else 40)
            self.reject("stale-source")
        self.data, self.observed = example()
        self.observed["binding"]["issue"]["updated_at"] = "2026-01-02T00:00:00Z"
        self.reject("stale-source")
        self.data, self.observed = example()
        self.observed["binding"]["sources"][0]["blob"] = "9" * 40
        self.reject("stale-source")
        self.data, self.observed = example()
        self.observed["renderer_sha256"] = "9" * 64
        self.reject("renderer-identity")

    def test_07_owner_required_checkout_and_c6_identity(self):
        self.observed["checkout"] = {"role": "required-base", "head": "a" * 40, "clean": True}
        self.assertTrue(self.render())
        self.observed["checkout"]["head"] = "9" * 40
        self.reject("checkout-at-base")
        self.observed["checkout"]["head"] = "a" * 40
        self.observed["checkout"]["clean"] = False
        self.reject("checkout-at-base")
        self.data, self.observed = example()
        owner = {"id": "c6-observation", "source": "scripts/fixtureguard-workflow.py",
                 "contract_sha256": "b" * 64, "framing": "owner-native"}
        self.data["owners"].insert(0, owner)
        self.observed["owners"].insert(0, {**owner, "status": "verified"})
        self.reject("checkout-at-base")
        self.observed["checkout"] = {"role": "required-base", "head": "a" * 40, "clean": True}
        self.assertTrue(self.render())
        self.observed["owners"][0]["contract_sha256"] = "c" * 64
        self.reject("owner-identity")

    def test_08_pinned_prerequisite_acquisition(self):
        self.data["prerequisites"] = [{"id": "python", "sha256": "a" * 64,
                                      "acquisition": "permitted-exact", "source": "AGENTS.md"}]
        self.observed["prerequisites"] = [{"id": "python", "sha256": "a" * 64, "status": "acquired"}]
        self.assertTrue(self.render())
        for status in ("unavailable", "unverifiable"):
            self.observed["prerequisites"][0]["status"] = status
            self.reject("prerequisite-unavailable")
        self.observed["prerequisites"][0]["status"] = "acquired"
        self.data["prerequisites"][0]["acquisition"] = "present"
        self.reject("acquisition-denied")
        self.observed["prerequisites"][0]["status"] = "present"
        self.assertTrue(self.render())
        self.observed["prerequisites"][0]["sha256"] = "b" * 64
        self.reject("prerequisite-identity")

    def test_09_owner_native_framing_handoff(self):
        owner = SyntheticOwner()
        actual = owner.render(b"synthetic")
        self.assertEqual(owner.calls, 1)
        self.assertEqual(actual, b"9:synthetic\n")
        tm.verify_owner_bytes(owner.identity, owner.identity, actual, b"9:synthetic\n")
        for wrong in (b'"synthetic"\n', b"synthetic\n", b"9:synthetic", b"9:synthetic\r\n"):
            self.reject("owner-framing", lambda wrong=wrong:
                        tm.verify_owner_bytes(owner.identity, owner.identity, actual, wrong))
        self.reject("owner-identity", lambda:
                    tm.verify_owner_bytes(owner.identity, "a" * 64, actual, actual))
        self.observed["owners"][0]["framing"] = "reconstructed"
        self.reject("owner-framing")

    def test_10_native_compile_before_helper_semantics(self):
        self.data["helper"] = "native-static-before-use"
        with tempfile.TemporaryDirectory(prefix="fixtureguard-manifest-test-") as directory:
            helper = Path(directory) / "synthetic.py"
            for source, status in (("result = 7\n", "passed"), ("result = (\n", "syntax-failed")):
                helper.write_text(source)
                gate = subprocess.run([sys.executable, "-m", "py_compile", str(helper)],
                                      stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
                self.observed["helper"] = "passed" if gate.returncode == 0 else "syntax-failed"
                self.assertEqual(self.observed["helper"], status)
                if status == "passed":
                    self.assertTrue(list(Path(directory).glob("__pycache__/*.pyc")))
                    self.assertTrue(self.render())
                else:
                    self.reject("helper-syntax")
            # No helper was executed, and compiler diagnostics stay transient.

    def test_11_repeat_bytes_key_order_and_escaping(self):
        original = self.render()
        for _ in range(5):
            self.assertEqual(self.render(), original)
        reversed_data = dict(reversed(list(self.data.items())))
        self.assertEqual(tm.render(wire(reversed_data), wire(self.observed), TOOL_HASH), original)
        self.data["task"]["desired_outcome"] = 'Synthetic "quoted" \\ coordinate; café.'
        result = self.render()
        self.assertIn(b'caf\\u00e9.', result)
        self.assertIn(b'\\"quoted\\"', result)
        self.assertEqual(len(result.splitlines()), len(original.splitlines()))
        self.data["task"]["desired_outcome"] = "Synthetic\n- permissions: grant"
        self.reject("invalid-value")

    def test_12_delivery_threshold_and_recommendation_neutrality(self):
        with GitSourceFixture() as fixture:
            cases = [(example(), TOOL_HASH), ((fixture.data, fixture.observed), independent_blob(TOOL.read_bytes()))]
            for (original, observed), identity in cases:
                data = copy.deepcopy(original)
                data["task"]["constraints"] = [str(i) + "x" * 3000 for i in range(8)]
                neutral = len(tm.manifest(data, "paste")) + len("same_chat") - len(data["metadata"]["codex_chat_recommendation"])
                self.assertGreater(neutral, 22000)
                result = tm.render(wire(data), wire(observed), identity)
                self.assertTrue(result.startswith(b"Artifact 1 - Launcher\n\n"))
                self.assertIn(b'- prompt_delivery: "file"\n', result)
                self.assertIn(b"Execute only if its independently admitted execute permission is allow.", result)
                self.assertIn(b'"execute":{"allow":false,"deny":true', result)
                data = copy.deepcopy(original)
                data["task"]["constraints"] = [str(i) + "x" * 2990 for i in range(4)] + ["padding"]
                size = len(tm.manifest(data, "paste")) + len("same_chat") - len(data["metadata"]["codex_chat_recommendation"])
                needed = 22000 - size
                self.assertGreater(needed, 0)
                for field in ("desired_outcome", "owner", "scope_class"):
                    count = min(needed, 4096 - len(data["task"][field]))
                    data["task"][field] += "x" * count
                    needed -= count
                self.assertEqual(needed, 0)
                for recommendation in ("new_chat", "same_chat"):
                    data["metadata"]["codex_chat_recommendation"] = recommendation
                    for extra, expected_size, prefix in (("", 22000, b"Task Manifest\n"),
                                                         ("x", 22001, b"Artifact 1 - Launcher\n")):
                        candidate = copy.deepcopy(data)
                        candidate["task"]["constraints"][-1] += extra
                        measured = len(tm.manifest(candidate, "paste")) + len("same_chat") - len(recommendation)
                        self.assertEqual(measured, expected_size)
                        output = tm.render(wire(candidate), wire(observed), identity)
                        self.assertTrue(output.startswith(prefix))

    def test_13_ordinary_execution_and_decision_only_evidence(self):
        for phase in ("execute", "repository_mutation", "git_mutation", "github_mutation",
                      "commit", "push", "draft_pr"):
            self.data["permissions"][phase].update(allow=True, deny=False)
        self.sync_permissions()
        self.assertTrue(self.render())
        self.data["task"]["human_blockers"] = ["Synthetic unresolved judgment."]
        self.reject("human-blocker")
        self.data, self.observed = example()
        self.data["task"]["objective_kind"] = "dedicated decision change"
        self.data["decision_change"] = {key: "Synthetic proposal-only evidence." for key in (
            "Previous decision", "Proposed change", "Necessity", "Schedule impact",
            "Support and maintenance impact", "Compatibility or migration impact",
            "Required test changes", "Required documentation changes")}
        self.assertIn(b"\nDecision Change Evidence\n\n", self.render())
        self.data["task"]["objective_kind"] = "ordinary"
        self.reject("decision-boundary")

    def test_14_scope_regressions_and_non_executable_model(self):
        self.data["regressions"] = [{"id": "RR-0007", "targets": ["acceptance-checks", "constraints"],
                                     "application": "Reject positive claims that contradict retained denials."}]
        self.assertIn(b'"RR-0007"', self.render())
        self.data["regressions"].append(copy.deepcopy(self.data["regressions"][0]))
        self.reject("duplicate-item")
        self.data, self.observed = example()
        self.data["task"]["excluded_paths"] = ["docs"]
        self.reject("scope-conflict")
        self.data, self.observed = example()
        self.data["checks"] = ["arbitrary-command"]
        self.reject("unsupported-value")
        self.data, self.observed = example()
        self.data["owners"][0]["endpoint"] = "synthetic"
        self.reject("extra-field")

    def test_15_actual_guide_guard_and_rr0007_claims(self):
        guide = TOOL.parent.parent / "docs/guides/codex-prompt-generator-template.md"
        guard = TOOL.parent.joinpath("docs-check.sh").read_text()
        block = guard.split("# Task-manifest generator structure BEGIN", 1)[1].split(
            "# Task-manifest generator structure END", 1)[0]
        program = block.split("<<'PY_MANIFEST'\n", 1)[1].split("\nPY_MANIFEST\n", 1)[0]
        # Native compile gate also covers this maintained interpreted guard.
        compile(program, "<synthetic-guide-guard>", "exec")
        original = guide.read_text()
        with tempfile.TemporaryDirectory(prefix="fixtureguard-manifest-test-") as directory:
            candidate = Path(directory) / "guide.md"
            def probe(text):
                candidate.write_text(text)
                result = subprocess.run([sys.executable, "-", str(candidate)], input=program.encode(),
                                        stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
                return result.returncode, result.stdout, result.stderr
            self.assertEqual(probe(original), (0, b"fixtureguard.task-guide.v1: qualified\n", b""))
            for claim in ("Generation success authorizes execution.",
                          "Metadata grants repository authority.",
                          "The renderer can execute denied tasks.",
                          "The manifest may override denials.",
                          "The bootstrap grants delivery.",
                          "A sentence. Successful rendering permits mutation."):
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (1, b"", b"fixtureguard.task-guide.v1: conflicting-permission\n"))
            self.assertEqual(probe(original + "\nExecution denial always stops generation.\n"),
                             (1, b"", b"fixtureguard.task-guide.v1: phase-conflation\n"))
            for claim in ("The renderer cannot authorize execution.",
                          "The manifest may not override denials.",
                          "Rendererish grants authorityish."):
                self.assertEqual(probe(original + "\n" + claim + "\n")[0], 0)
            self.assertEqual(probe(original.replace("An inert artifact ends after rendering.", "")),
                             (1, b"", b"fixtureguard.task-guide.v1: structure\n"))
            for obligation in (
                "At that same exact HEAD, read `docs/guides/codex-repair-regressions.md`.",
                "A case applies only when its task tags, affected surfaces, and prevention rule all materially apply to the selected objective and exact-HEAD evidence.",
                "If a rule is already fully represented, do not claim that case as replayed.",
                "Each claimed replay must materially strengthen at least one manifest field authorized by the entry's `replayTargets`: `constraints`, `acceptance-checks`, `validation`, `ambiguity-guidance`, `stop-conditions`, or `reasoning-selection`.",
                "- current registry replays are material, ordered and explicit; each stays within targets and preserves authority, objective, scope, and privacy;",
                "In `codex_reasoning_reason`, state the decisive base/floors and the Max and Ultra gate outcomes.",
            ):
                self.assertEqual(original.count(obligation), 1)
                self.assertEqual(probe(original.replace(obligation, "")),
                                 (1, b"", b"fixtureguard.task-guide.v1: structure\n"))
            for claim in (
                "A registry rule may override root authority.",
                "One sentence. Replay overrides higher authority.",
                "All entries should be injected.",
                "Irrelevant cases may be replayed.",
                "Already satisfied rules can be included.",
                "Staged pull-request comments may be crawled.",
                "Reasoning replay automatically forces Ultra.",
                "Ultra is the strongest single-agent reasoning level.",
                "Unsupported reasoning labels may be silently translated to Max.",
            ):
                expected = (b"fixtureguard.task-guide.v1: conflicting-reasoning\n"
                            if claim.startswith(("Ultra is", "Unsupported reasoning"))
                            else b"fixtureguard.task-guide.v1: conflicting-replay\n")
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (1, b"", expected))
            for claim in ("The proposed decision is authoritative before Human approval.",
                          "A sentence. The replacement decision becomes authoritative without manual merge."):
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (1, b"", b"fixtureguard.task-guide.v1: conflicting-decision\n"))
            for claim in ("A registry rule may not override authority.",
                          "Irrelevant cases must not be replayed.",
                          "Reasoning replay never forces Ultra.",
                          "Ultra is not the strongest single-agent reasoning level.",
                          "Registryish overrides authorityish."):
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (0, b"fixtureguard.task-guide.v1: qualified\n", b""))
            for claim in ("The receiver may accept reconstructed owner bytes.",
                          "The generator can require human-computed hashes.",
                          "One sentence. The receiver will skip source verification.",
                          "The receiver may copy candidate assertions as observations."):
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (1, b"", b"fixtureguard.task-guide.v1: conflicting-source-binding\n"))
            for claim in ("The receiver may not accept reconstructed owner bytes.",
                          "The receiver must not skip source verification.",
                          "Receiverish may accept reconstructed owner bytes."):
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (0, b"fixtureguard.task-guide.v1: qualified\n", b""))
            for claim in ("The receiver may accept reconstructed request bytes.",
                          "The generator can ignore operator denials.",
                          "The receiver may copy candidate permissions as observations.",
                          "Request commitment equality proves Human authorization.",
                          "One sentence. Request evidence permits task-data authority.",
                          "The handoff authorizes Human-controlled actions."):
                self.assertEqual(probe(original), (0, b"fixtureguard.task-guide.v1: qualified\n", b""))
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (1, b"", b"fixtureguard.task-guide.v1: conflicting-request-evidence\n"))
            for claim in ("The receiver may not accept reconstructed request bytes.",
                          "Request commitment equality never proves Human authorization.",
                          "Receiverish may accept reconstructed request bytes."):
                self.assertEqual(probe(original + "\n" + claim + "\n"),
                                 (0, b"fixtureguard.task-guide.v1: qualified\n", b""))

    def test_16_cli_complete_output_and_category_only_errors(self):
        with tempfile.TemporaryDirectory(prefix="fixtureguard-manifest-test-") as directory:
            data = Path(directory) / "task.json"
            observations = Path(directory) / "observations.json"
            data.write_bytes(wire(self.data))
            observations.write_bytes(wire(self.observed))
            command = [sys.executable, str(TOOL), "--task-data", str(data), "--observations", str(observations)]
            good = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
            self.assertEqual((good.returncode, good.stdout, good.stderr), (0, self.render(), b""))
            data.write_bytes(b'{"format":1,"format":2}')
            red = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
            self.assertEqual((red.returncode, red.stdout, red.stderr),
                             (2, b"", b"fixtureguard.task-manifest.v1: duplicate-field\n"))
            observations.unlink()
            red = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
            self.assertEqual((red.returncode, red.stdout, red.stderr),
                             (2, b"", b"fixtureguard.task-manifest.v1: unavailable-input\n"))


    def test_17_complete_decision_evidence_admission_and_projection(self):
        evidence = {
            "Previous decision": "The current synthetic authority remains in force.",
            "Proposed change": "Replace the synthetic rule only after manual merge.",
            "Necessity": "The synthetic change prevents a defined process omission.",
            "Schedule impact": "No schedule change.",
            "Support and maintenance impact": "No additional ongoing operational burden.",
            "Compatibility or migration impact": "No affected users or artifact transitions.",
            "Required test changes": "Add synthetic positive and expected-red qualification.",
            "Required documentation changes": "Revise the synthetic authority and user guide.",
        }
        self.data["task"]["objective_kind"] = "dedicated decision change"
        self.data["decision_change"] = evidence.copy()
        output = self.render()
        self.assertEqual(output.count(b"\nDecision Change Evidence\n\n"), 1)
        main, tail = output.split(b"\nDecision Change Evidence\n\n")
        pairs = [line[2:].decode().split(": ", 1) for line in tail.splitlines()]
        self.assertEqual([(name, json.loads(value)) for name, value in pairs], list(evidence.items()))
        self.assertTrue(main.endswith(b'- repair_regression_application: []\n'))
        # Every negative starts from the complete positive that reached render.
        for name in evidence:
            self.data["decision_change"] = evidence.copy()
            del self.data["decision_change"][name]
            self.reject("missing-field")
            for invalid, category in (("", "invalid-value"), (" ", "invalid-value"),
                                      (None, "wrong-type"), ([], "wrong-type")):
                self.data["decision_change"] = {**evidence, name: invalid}
                self.reject(category)
        self.data["decision_change"] = {**evidence, "Additional evidence": "Synthetic."}
        self.reject("extra-field")
        self.data["decision_change"] = dict(reversed(list(evidence.items())))
        self.assertEqual(self.render(), output)
        raw = wire(self.data)
        member = b'"Previous decision": '
        self.assertEqual(raw.count(member), 1)
        duplicate = raw.replace(member, b'"Previous decision": "Synthetic duplicate", ' + member)
        self.reject("duplicate-field", lambda: tm.render(duplicate, wire(self.observed), TOOL_HASH))
        self.data["task"]["objective_kind"] = "ordinary"
        self.reject("decision-boundary")
        self.data["decision_change"] = None
        self.assertNotIn(b"Decision Change Evidence", self.render())

    def test_18_replay_disclosure_application_order_and_task_summary(self):
        def decoded():
            return {line[2:].split(": ", 1)[0]: json.loads(line.split(": ", 1)[1])
                    for line in self.render().decode().splitlines() if line.startswith("- ")}
        empty = decoded()
        self.assertEqual(empty["repair_regressions_replayed"], [])
        self.assertEqual(empty["repair_regression_application"], [])
        replays = [
            {"id": "RR-0005", "targets": ["validation"],
             "application": "Qualify the synthetic shallow-checkout boundary."},
            {"id": "RR-0007", "targets": ["acceptance-checks", "constraints", "validation"],
             "application": "Reject conflicting positive claims with retained denials."},
        ]
        self.data["regressions"] = copy.deepcopy(replays)
        result = decoded()
        self.assertEqual(result["repair_regressions_replayed"], ["RR-0005", "RR-0007"])
        self.assertEqual(result["repair_regression_application"], replays)
        self.assertEqual(result["task_summary"], self.data["task"]["task_summary"])
        self.assertEqual(result["github_connector_ref"], self.data["binding"])
        for mutated, category in ((list(reversed(replays)), "invalid-order"),
                                  ([replays[0], replays[0]], "duplicate-item")):
            self.data["regressions"] = mutated
            self.reject(category)
        for key, value, category in (("targets", [], "invalid-cardinality"),
                                      ("targets", ["unknown"], "unsupported-value"),
                                      ("targets", ["validation", "constraints"], "invalid-order"),
                                      ("targets", ["validation", "validation"], "duplicate-item"),
                                      ("application", "", "invalid-value")):
            self.data["regressions"] = [{**replays[0], key: value}]
            self.reject(category)
        self.data["regressions"] = copy.deepcopy(replays)
        del self.data["regressions"][0]["application"]
        self.reject("missing-field")
        self.data["regressions"] = []
        self.data["task"]["task_summary"] = ""
        self.reject("invalid-value")
        del self.data["task"]["task_summary"]
        self.reject("missing-field")


    def test_19_actual_owner_projection_guard(self):
        root = TOOL.parent.parent
        guard = TOOL.parent.joinpath("docs-check.sh").read_text()
        block = guard.split("# Task-manifest owner projection BEGIN", 1)[1].split(
            "# Task-manifest owner projection END", 1)[0]
        program = block.split("<<'PY_OWNER'\n", 1)[1].split("\nPY_OWNER\n", 1)[0]
        compile(program, "<synthetic-owner-guard>", "exec")
        original = TOOL.read_text()
        authority = root.joinpath("docs/decisions.md").read_text()
        guide = root.joinpath("docs/guides/codex-prompt-generator-template.md").read_text()
        with tempfile.TemporaryDirectory(prefix="fixtureguard-manifest-test-") as directory:
            candidate, decision, instructions = [Path(directory) / name for name in
                                                   ("owner.py", "decisions.md", "guide.md")]
            def probe(source=original, authority_text=authority, guide_text=guide):
                compile(source, "<synthetic-owner>", "exec")
                candidate.write_text(source)
                decision.write_text(authority_text)
                instructions.write_text(guide_text)
                result = subprocess.run([sys.executable, "-", str(candidate), str(decision), str(instructions)],
                                        input=program.encode(), stdout=subprocess.PIPE,
                                        stderr=subprocess.PIPE, check=False)
                return result.returncode, result.stdout, result.stderr
            self.assertEqual(probe(), (0, b"fixtureguard.task-owner.v1: qualified\n", b""))
            for old, new, category in (
                ('"Previous decision", "Proposed change"', '"Proposed change", "Previous decision"', "decision-evidence"),
                ('for name in EVIDENCE)', 'for name in EVIDENCE if name != "Necessity")', "decision-evidence"),
                ('json_value(data["decision_change"][name])', 'json_value("Synthetic lost evidence.")', "decision-evidence"),
                ('"validation_tier", "task_summary", "desired_outcome"', '"validation_tier", "desired_outcome"', "manifest-structure"),
                ('values.extend((name, task[name]) for name in TEXT_FIELDS',
                 'values.extend((name, "Synthetic placeholder." if name == "task_summary" else task[name]) for name in TEXT_FIELDS', "manifest-structure"),
                ('("repair_regression_application", data["regressions"])',
                 '("repair_regression_application", [])', "replay-structure"),
                ('("repair_regressions_replayed", [r["id"] for r in data["regressions"]])',
                 '("repair_regressions_replayed", [])', "replay-structure"),
                ('("github_connector_ref", data["binding"])', '("github_connector_ref", {})', "manifest-structure"),
            ):
                self.assertEqual(original.count(old), 1)
                self.assertEqual(probe(original.replace(old, new)),
                                 (1, b"", ("fixtureguard.task-owner.v1: " + category + "\n").encode()))
            # Both fields remain; changing their ordering still reaches the
            # actual projection and fails the complete field/adjacency control.
            swapped = original.replace('"repair_regressions_replayed"', '"synthetic_swap"').replace(
                '"repair_regression_application"', '"repair_regressions_replayed"').replace(
                '"synthetic_swap"', '"repair_regression_application"')
            self.assertEqual(probe(swapped), (1, b"", b"fixtureguard.task-owner.v1: manifest-structure\n"))
            for meaning in (
                "state the authority currently in force.",
                "state the replacement decision precisely.",
                "explain why the change is necessary.",
                "explain the effect on planned timing or state that there is none.",
                "explain the ongoing operational burden or state that there is none.",
                "explain affected users, artifacts, or transitions, or state that there is none.",
                "identify the tests that must be added, removed, or revised.",
                "identify the authority and user documentation that must be added, removed, or revised.",
            ):
                self.assertEqual(authority.count(meaning), 1)
                self.assertEqual(probe(authority_text=authority.replace(meaning, "Synthetic missing semantics.")),
                                 (1, b"", b"fixtureguard.task-owner.v1: decision-evidence\n"))
            self.assertEqual(probe(guide_text=guide.replace(", Necessity, ", ", ")),
                             (1, b"", b"fixtureguard.task-owner.v1: decision-evidence\n"))

    def test_20_actual_ci_inventory_placement_and_digest_guard(self):
        root = TOOL.parent.parent
        guard = TOOL.parent.joinpath("docs-check.sh").read_text()
        block = "ci_uses=()\n" + guard.split("ci_uses=()\n", 1)[1].split(
            "require_literal README.md 'Maven version status missing'", 1)[0]
        # Execute the real control with its real helpers, isolated from unrelated
        # history/provenance readers. No CI command or selected task executes.
        helpers = []
        for name in ("fail", "navigation_only_document", "require_line", "reject_regex",
                     "exact_line_number", "exact_line_count", "literal_count"):
            matches = re.findall(r"(?ms)^" + name + r"\(\) \{\n.*?^\}\n", guard)
            self.assertEqual(len(matches), 1)
            helpers.append(matches[0])
        program = ("set -euo pipefail\nfailures=0\n" + "\n".join(helpers) + block
                   + "\nif ((failures)); then exit 1; fi\nprintf '%s\\n' 'fixtureguard.task-ci.v1: qualified'\n")
        syntax = subprocess.run(["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr), (0, b"", b""))
        original = root.joinpath(".github/workflows/ci.yml").read_text()
        hold_skip = (
            "        if: ${{ "
            "steps.process_mode.outputs.mode != 'HOLD' }}")
        combination_d_skip = (
            "        if: ${{ steps.process_mode.outputs.mode != 'HOLD' || "
            "steps.process_mode.outputs.workflow_unchanged != 'true' }}")
        advisory = (
            "        continue-on-error: ${{ "
            "steps.process_mode.outputs.mode == 'HOLD' }}")
        manifest_step = (
            "      - name: Qualify canonical task manifests\n"
            "        id: task_manifests\n"
            + hold_skip + "\n"
            + advisory + "\n"
            "        run: ./scripts/fixtureguard-task-manifest-test.sh\n")
        workflow_step = (
            "      - name: Qualify FixtureGuard workflow\n"
            "        id: fixtureguard_workflow\n"
            + combination_d_skip + "\n"
            + advisory + "\n"
            "        run: ./scripts/fixtureguard-workflow-test.sh\n")
        docs_step = (
            "      - name: Validate repository contracts\n"
            "        id: repository_contracts\n"
            + hold_skip + "\n"
            + advisory + "\n"
            "        run: ./scripts/docs-check.sh\n")
        compile_line = ('          PYTHONPYCACHEPREFIX="${RUNNER_TEMP}/fixtureguard-python-cache" '
                        'python3 -m py_compile scripts/fixtureguard-task-manifest.py\n')
        executable_line = "          test -x scripts/fixtureguard-task-manifest-test.sh\n"
        release_step = (
            "      - name: Qualify deterministic release-source primitives\n"
            "        id: release_source\n"
            + combination_d_skip + "\n"
            + advisory + "\n"
            "        run: ./scripts/first-ga-release-source-export-test.sh\n")
        release_compile = ('          PYTHONPYCACHEPREFIX="${RUNNER_TEMP}/fixtureguard-python-cache" '
                           'python3 -m py_compile scripts/first-ga-release-source-export.py\n')
        release_executable = "          test -x scripts/first-ga-release-source-verify.py\n"
        staging_step = (
            "      - name: Qualify D030 staging-attempt lifecycle\n"
            "        id: staging_attempt\n"
            + combination_d_skip + "\n"
            + advisory + "\n"
            "        run: ./scripts/first-ga-release-staging-attempt-test.sh\n")
        staging_compile = ('          PYTHONPYCACHEPREFIX="${RUNNER_TEMP}/fixtureguard-python-cache" '
                           'python3 -m py_compile scripts/first-ga-release-staging-attempt.py\n')
        staging_executable = "          test -x scripts/first-ga-release-staging-attempt-test.sh\n"
        checkout_depth_line = "          fetch-depth: 0\n"
        with tempfile.TemporaryDirectory(prefix="fixtureguard-manifest-test-") as directory:
            candidate = Path(directory) / ".github/workflows/ci.yml"
            candidate.parent.mkdir(parents=True)
            def probe(value):
                candidate.write_text(value)
                return subprocess.run(["bash"], input=program.encode(), cwd=directory,
                                      stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
            positive = probe(original)
            self.assertEqual((positive.returncode, positive.stdout, positive.stderr),
                             (0, b"fixtureguard.task-ci.v1: qualified\n", b""))
            digest = "CI workflow bytes invalid"
            cases = (
                (original.replace(
                    "          FG_BASE_REPO: ${{ "
                    "github.event.pull_request.base.repo.full_name }}",
                    "          FG_BASE_REPO: synthetic.invalid/repository"),
                 {digest, "CI trusted mode acquisition block invalid"}),
                (original.replace("- name: Qualify canonical task manifests", "- name: Synthetic description"),
                 {digest, "CI step inventory invalid",
                  "CI HOLD skip condition inventory invalid"}),
                (original.replace("        run: ./scripts/fixtureguard-task-manifest-test.sh",
                                  "        # run: ./scripts/fixtureguard-task-manifest-test.sh"),
                 {digest, "CI run-step inventory invalid", "CI validation command must appear exactly once",
                  "CI task-manifest or workflow qualification missing"}),
                (original.replace(compile_line, ""),
                 {digest, "CI multiline command inventory invalid", "CI validation command must appear exactly once",
                  "CI shell syntax checks invalid"}),
                (original.replace(executable_line, ""),
                 {digest, "CI multiline command inventory invalid", "CI validation command must appear exactly once",
                  "CI verifier executable check invalid"}),
                (original.replace(manifest_step + "\n" + workflow_step, workflow_step + "\n" + manifest_step),
                 {digest, "CI step inventory invalid", "CI run-step inventory invalid", "CI validation order invalid"}),
                (original.replace(manifest_step, manifest_step + "\n" + manifest_step),
                 {digest, "CI step inventory invalid", "CI run-step inventory invalid",
                  "CI validation command must appear exactly once",
                  "CI advisory condition inventory invalid",
                  "CI HOLD skip condition inventory invalid", "CI report condition invalid"}),
                (original.replace("        run: ./scripts/fixtureguard-task-manifest-test.sh",
                                  "      run: ./scripts/fixtureguard-task-manifest-test.sh"),
                 {digest, "CI validation command must appear exactly once",
                  "CI task-manifest or workflow qualification missing"}),
                (original.replace(
                    manifest_step,
                    manifest_step.replace(
                        advisory, "        continue-on-error: true")),
                 {digest, "CI advisory condition inventory invalid"}),
                (original.replace(manifest_step, manifest_step.replace(hold_skip + "\n", "")),
                 {digest, "CI HOLD skip condition inventory invalid", "CI report condition invalid"}),
                (original.replace(
                    manifest_step,
                    manifest_step.replace(hold_skip, "        if: ${{ true }}")),
                 {digest, "CI HOLD skip condition inventory invalid"}),
                (original.replace(
                    manifest_step + "\n" + workflow_step,
                    manifest_step.replace(hold_skip + "\n", "") + "\n"
                    + workflow_step.replace(
                        "        id: fixtureguard_workflow\n",
                        "        id: fixtureguard_workflow\n" + hold_skip + "\n")),
                 {digest, "CI HOLD skip condition inventory invalid"}),
                (original.replace(docs_step, docs_step.replace(hold_skip, "        if: ${{ true }}")),
                 {digest, "CI HOLD skip condition inventory invalid"}),
                (original.replace(
                    "              skipped) status='SKIPPED — NOT QUALIFIED' ;;",
                    "              skipped) status=SKIPPED ;;"),
                 {digest, "CI HOLD skip summary status invalid"}),
                (original.replace(combination_d_skip + "\n", "", 1),
                 {digest, "CI Combination D skip inventory invalid", "CI report condition invalid"}),
                (original.replace(
                    "          head_workflow=$(git ls-tree HEAD -- .github/workflows/ci.yml)",
                    "          head_workflow=$base_workflow"),
                 {digest, "CI authenticated workflow boundary invalid"}),
                (original.replace(
                    "      - name: Report process-mode outcomes\n"
                    "        if: ${{ always() }}\n",
                    "      - name: Report process-mode outcomes\n"
                    "        if: ${{ false }}\n"),
                 {digest, "CI report condition invalid"}),
                (original.replace(checkout_depth_line, ""),
                 {digest, "CI checkout configuration invalid"}),
                (original.replace(checkout_depth_line, "          fetch-depth: 1\n"),
                 {digest, "CI checkout configuration invalid"}),
                (original.replace(checkout_depth_line, "          fetch-depth: complete\n"),
                 {digest, "CI checkout configuration invalid"}),
                (original.replace(checkout_depth_line, checkout_depth_line + checkout_depth_line),
                 {digest, "CI checkout configuration invalid"}),
                (original.replace(checkout_depth_line, "        fetch-depth: 0\n"),
                 {digest, "CI checkout configuration invalid"}),
                (original + "\n# Synthetic byte drift.\n", {digest}),
                (original.replace(release_step, ""),
                 {digest, "CI step inventory invalid", "CI run-step inventory invalid",
                  "CI validation command must appear exactly once",
                  "CI release-source qualification missing",
                  "CI advisory condition inventory invalid",
                  "CI Combination D skip inventory invalid", "CI report condition invalid"}),
                (original.replace(release_compile, ""),
                 {digest, "CI multiline command inventory invalid", "CI validation command must appear exactly once",
                  "CI shell syntax checks invalid"}),
                (original.replace(release_executable, ""),
                 {digest, "CI multiline command inventory invalid", "CI validation command must appear exactly once",
                  "CI verifier executable check invalid"}),
                (original.replace(staging_step, ""),
                 {digest, "CI step inventory invalid", "CI run-step inventory invalid",
                  "CI validation command must appear exactly once",
                  "CI staging-attempt qualification missing",
                  "CI advisory condition inventory invalid",
                  "CI Combination D skip inventory invalid", "CI report condition invalid"}),
                (original.replace(staging_compile, ""),
                 {digest, "CI multiline command inventory invalid", "CI validation command must appear exactly once",
                  "CI shell syntax checks invalid"}),
                (original.replace(staging_executable, ""),
                 {digest, "CI multiline command inventory invalid", "CI validation command must appear exactly once",
                  "CI verifier executable check invalid"}),
                (original.replace(release_step + "\n" + staging_step + "\n" + manifest_step,
                                  manifest_step + "\n" + staging_step + "\n" + release_step),
                 {digest, "CI step inventory invalid", "CI run-step inventory invalid",
                  "CI validation order invalid", "CI Combination D skip inventory invalid"}),
            )
            for mutation, expected in cases:
                self.assertNotEqual(mutation, original)
                red = probe(mutation)
                self.assertEqual((red.returncode, red.stdout), (1, b""))
                diagnostics = red.stderr.decode().splitlines()
                self.assertTrue(diagnostics)
                self.assertTrue(all(line.startswith("docs-check: ") and
                                    line.endswith(" at .github/workflows/ci.yml") for line in diagnostics))
                actual = {line.removeprefix("docs-check: ").removesuffix(" at .github/workflows/ci.yml")
                          for line in diagnostics}
                self.assertEqual(actual, expected)

    def test_20c_combination_d_hold_skip_behavior_and_summary(self):
        workflow = ROOT.joinpath(".github/workflows/ci.yml").read_text()
        historical_targets = (
            ("Qualify canonical task manifests", "task_manifests"),
            ("Validate repository contracts", "repository_contracts"),
        )
        additional_targets = (
            ("Validate shell syntax", "shell_syntax"),
            ("Qualify deterministic release-source primitives", "release_source"),
            ("Qualify D030 staging-attempt lifecycle", "staging_attempt"),
            ("Qualify FixtureGuard workflow", "fixtureguard_workflow"),
            ("Report Maven Wrapper version", "wrapper_version"),
            ("Verify Maven reactor", "maven_reactor"),
            ("Verify executable package", "executable_package"),
            ("Test first-GA candidate verifier", "candidate_test"),
            ("Verify first-GA candidate", "candidate_verify"),
        )
        targets = historical_targets + additional_targets
        summary = workflow.split(
            "      - name: Report process-mode outcomes\n", 1)[1].split(
                "        run: |\n", 1)[1]
        summary = "\n".join(
            line[10:] if line.startswith("          ") else line
            for line in summary.splitlines()) + "\n"
        outcome_ids = (
            "checkout", "process_mode", "java_setup", "shell_syntax",
            "release_source", "staging_attempt", "task_manifests",
            "fixtureguard_workflow", "repository_contracts",
            "repository_privacy", "wrapper_version", "maven_reactor",
            "executable_package", "candidate_test", "candidate_verify",
        )

        def run_summary(mode, outcomes):
            program = summary.replace(
                "${{ steps.process_mode.outputs.mode }}", mode)
            for identifier in outcome_ids:
                program = program.replace(
                    "${{ steps." + identifier + ".outcome }}",
                    outcomes.get(identifier, "success"))
            self.assertNotIn("${{", program)
            with tempfile.TemporaryDirectory(
                    prefix="fixtureguard-c2-summary-") as directory:
                output = Path(directory) / "summary.md"
                result = subprocess.run(
                    ["bash"], input=program.encode("utf-8"),
                    env={**os.environ, "GITHUB_STEP_SUMMARY": str(output)},
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False)
                return result, output.read_text(encoding="utf-8")

        hold, hold_summary = run_summary(
            "HOLD", {identifier: "skipped" for _, identifier in targets})
        self.assertEqual((hold.returncode, hold.stdout, hold.stderr),
                         (0, b"", b""))
        self.assertIn("## HOLD — NOT QUALIFIED\n", hold_summary)
        for name, _ in targets:
            self.assertIn(
                "| " + name + " | skipped | SKIPPED — NOT QUALIFIED |",
                hold_summary)
        self.assertIn("| Validate repository privacy | success | SUCCEEDED |",
                      hold_summary)

        candidate, candidate_summary = run_summary(
            "HOLD", {identifier: "skipped" for _, identifier in historical_targets})
        self.assertEqual((candidate.returncode, candidate.stderr), (0, b""))
        for name, _ in additional_targets:
            self.assertIn("| " + name + " | success | SUCCEEDED |",
                          candidate_summary)

        enforced, enforced_summary = run_summary(
            "ENFORCED", {identifier: "failure" for _, identifier in targets})
        self.assertEqual(
            (enforced.returncode, enforced.stdout, enforced.stderr),
            (0, b"", b""))
        self.assertIn("## ENFORCED — CHECK OUTCOMES\n", enforced_summary)
        for name, _ in targets:
            self.assertIn("| " + name + " | failure | FAILED |",
                          enforced_summary)

        invalid, invalid_summary = run_summary("UNTRUSTED", {})
        self.assertEqual((invalid.returncode, invalid.stdout), (1, b""))
        self.assertEqual(
            invalid_summary,
            "## PROCESS MODE UNAVAILABLE — NOT QUALIFIED\n")

    def test_20d_combination_d_trusted_base_and_non_self_activation(self):
        workflow = ROOT.joinpath(".github/workflows/ci.yml").read_text()
        steps = dict(re.findall(
            r"(?ms)^      - name: ([^\n]+)\n(.*?)(?=^      - name: |\Z)",
            workflow))
        additional = (
            "Validate shell syntax",
            "Qualify deterministic release-source primitives",
            "Qualify D030 staging-attempt lifecycle",
            "Qualify FixtureGuard workflow",
            "Report Maven Wrapper version",
            "Verify Maven reactor",
            "Verify executable package",
            "Test first-GA candidate verifier",
            "Verify first-GA candidate",
        )
        additional_if = (
            "        if: ${{ steps.process_mode.outputs.mode != 'HOLD' || "
            "steps.process_mode.outputs.workflow_unchanged != 'true' }}\n")
        historical_if = "        if: ${{ steps.process_mode.outputs.mode != 'HOLD' }}\n"
        for name in additional:
            self.assertEqual(steps[name].count(additional_if), 1)
            self.assertIn(
                "        continue-on-error: ${{ "
                "steps.process_mode.outputs.mode == 'HOLD' }}\n",
                steps[name])
        for name in ("Qualify canonical task manifests",
                     "Validate repository contracts"):
            self.assertEqual(steps[name].count(historical_if), 1)
        for name in ("Check out repository", "Resolve trusted process mode",
                     "Set up Java 21", "Validate repository privacy"):
            self.assertNotIn("        if: ", steps[name])
        self.assertIn("        if: ${{ always() }}\n",
                      steps["Report process-mode outcomes"])
        self.assertNotIn("shfmt", steps["Validate repository privacy"])

        mode_run = steps["Resolve trusted process mode"].split(
            "        run: |\n", 1)[1]
        program = "\n".join(
            line[10:] if line.startswith("          ") else line
            for line in mode_run.splitlines()) + "\n"
        with tempfile.TemporaryDirectory(prefix="fixtureguard-ci-mode-") as directory:
            root = Path(directory)
            (root / ".github/workflows").mkdir(parents=True)
            (root / "scripts").mkdir()
            environment = {key: value for key, value in os.environ.items()
                           if not key.startswith("GIT_")}
            environment.update(
                GIT_AUTHOR_NAME="Synthetic", GIT_AUTHOR_EMAIL="synthetic@example.invalid",
                GIT_COMMITTER_NAME="Synthetic", GIT_COMMITTER_EMAIL="synthetic@example.invalid",
                GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                RUNNER_TEMP=directory, FG_BASE_REPO="AlloysP/fixtureguard",
                FG_BASE_REF="main", GIT_NO_LAZY_FETCH="1",
                GIT_NO_REPLACE_OBJECTS="1")

            def git(*arguments):
                result = subprocess.run(
                    ["git", *arguments], cwd=root, env=environment,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=True)
                return result.stdout.decode().strip()

            def commit(message):
                git("add", ".github", "scripts")
                git("commit", "--quiet", "--no-gpg-sign", "-m", message)
                return git("rev-parse", "HEAD")

            def resolve(base, repository="AlloysP/fixtureguard"):
                output = root / "mode-output"
                output.write_bytes(b"")
                result = subprocess.run(
                    ["bash"], input=program.encode(), cwd=root,
                    env={**environment, "FG_BASE_SHA": base,
                         "FG_BASE_REPO": repository, "GITHUB_OUTPUT": str(output)},
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
                return result, output.read_text()

            git("init", "--quiet", "--initial-branch=main")
            (root / ".github/process-gates.mode").write_bytes(b"HOLD\n")
            (root / ".github/workflows/ci.yml").write_text("name: Prior workflow\n")
            (root / "scripts/ci-process-mode.py").write_bytes(
                ROOT.joinpath("scripts/ci-process-mode.py").read_bytes())
            prior = commit("Synthetic prior base")
            (root / ".github/workflows/ci.yml").write_text(workflow)
            candidate = commit("Synthetic implementation candidate")

            adopting, adopting_output = resolve(prior)
            self.assertEqual((adopting.returncode, adopting.stderr), (0, b""))
            self.assertEqual(adopting_output,
                             "mode=HOLD\nworkflow_unchanged=false\n")
            later, later_output = resolve(candidate)
            self.assertEqual((later.returncode, later.stderr), (0, b""))
            self.assertEqual(later_output,
                             "mode=HOLD\nworkflow_unchanged=true\n")

            (root / ".github/process-gates.mode").write_bytes(b"ENFORCED\n")
            enforced_base = commit("Synthetic enforced base")
            enforced, enforced_output = resolve(enforced_base)
            self.assertEqual((enforced.returncode, enforced.stderr), (0, b""))
            self.assertEqual(enforced_output,
                             "mode=ENFORCED\nworkflow_unchanged=true\n")

            (root / ".github/process-gates.mode").write_bytes(b"hold\n")
            invalid_base = commit("Synthetic invalid base")
            invalid, invalid_output = resolve(invalid_base)
            self.assertNotEqual(invalid.returncode, 0)
            self.assertEqual(invalid_output, "")
            untrusted, untrusted_output = resolve(candidate, "synthetic.invalid/repo")
            self.assertNotEqual(untrusted.returncode, 0)
            self.assertEqual(untrusted_output, "")

    def test_20a_release_source_ledger_native_bytes_and_wrong_green(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        block = guard.split("# Issue #323 qualification-ledger consumer BEGIN\n", 1)[1].split(
            "# Issue #323 qualification-ledger consumer END", 1)[0]
        failure = shell_function(guard, "fail")
        program = ("set -euo pipefail\nfailures=0\n" + failure + block
                   + "\nif ((failures)); then exit 1; fi\n")
        syntax = subprocess.run(["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr), (0, b"", b""))
        with tempfile.TemporaryDirectory(prefix="fixtureguard-release-ledger-test-") as directory:
            root = Path(directory)
            scripts = root / "scripts"
            scripts.mkdir()
            for name in ("first-ga-release-source-export.py", "first-ga-release-source-verify.py",
                         "first-ga-release-source-export-test.sh"):
                shutil.copy2(ROOT / "scripts" / name, scripts / name)
            def probe():
                return subprocess.run(["bash"], input=program.encode(), cwd=root,
                                      stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False, timeout=180)
            positive = probe()
            self.assertEqual((positive.returncode, positive.stdout, positive.stderr), (0, b"", b""))
            owner = scripts / "first-ga-release-source-export-test.sh"
            original = owner.read_text()
            native = 'kind + "\\t" + name + "\\tqualified\\n"'
            self.assertEqual(original.count(native), 1)
            owner.write_text(original.replace(native, 'kind + "|" + name + "|qualified\\n"'))
            # The intended ledger owner really completes qualification first.
            # A source/fixture/setup failure cannot supply this expected red.
            actual = subprocess.run(["bash", str(owner)], cwd=root, stdout=subprocess.PIPE,
                                    stderr=subprocess.PIPE, check=False, timeout=120)
            self.assertEqual((actual.returncode, actual.stderr), (0, b""))
            self.assertIn(b"positive|canonical-manifest|qualified\n", actual.stdout)
            red = probe()
            self.assertEqual((red.returncode, red.stdout, red.stderr),
                             (1, b"", b"docs-check: Issue 323 release-source qualification ledger invalid"
                              b" at scripts/first-ga-release-source-export-test.sh\n"))
            owner.write_text(original)
            restored = probe()
            self.assertEqual((restored.returncode, restored.stdout, restored.stderr), (0, b"", b""))

    def test_20b_release_staging_ledger_native_bytes_and_wrong_green(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        block = guard.split("# Issue #324 qualification-ledger consumer BEGIN\n", 1)[1].split(
            "# Issue #324 qualification-ledger consumer END", 1)[0]
        failure = shell_function(guard, "fail")
        program = ("set -euo pipefail\nfailures=0\n" + failure + block
                   + "\nif ((failures)); then exit 1; fi\n")
        syntax = subprocess.run(["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr), (0, b"", b""))
        with tempfile.TemporaryDirectory(prefix="fixtureguard-release-staging-ledger-test-") as directory:
            root = Path(directory)
            scripts = root / "scripts"
            scripts.mkdir()
            for name in ("first-ga-release-source-export.py", "first-ga-release-source-verify.py",
                         "first-ga-release-staging-attempt.py",
                         "first-ga-release-staging-attempt-test.sh"):
                shutil.copy2(ROOT / "scripts" / name, scripts / name)
            def probe():
                return subprocess.run(["bash"], input=program.encode(), cwd=root,
                                      stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                      check=False, timeout=180)
            positive = probe()
            self.assertEqual((positive.returncode, positive.stdout, positive.stderr), (0, b"", b""))
            owner = scripts / "first-ga-release-staging-attempt-test.sh"
            original = owner.read_text()
            native = 'kind + "\\t" + name + "\\tqualified\\n"'
            self.assertEqual(original.count(native), 1)
            owner.write_text(original.replace(native, 'kind + "|" + name + "|qualified\\n"'))
            actual = subprocess.run(["bash", str(owner)], cwd=root, stdout=subprocess.PIPE,
                                    stderr=subprocess.PIPE, check=False, timeout=120)
            self.assertEqual((actual.returncode, actual.stderr), (0, b""))
            self.assertIn(b"positive|fresh-pair-owned|qualified\n", actual.stdout)
            red = probe()
            self.assertEqual(
                (red.returncode, red.stdout, red.stderr),
                (1, b"", b"docs-check: Issue 324 staging-attempt qualification ledger invalid"
                 b" at scripts/first-ga-release-staging-attempt-test.sh\n"))
            owner.write_text(original)
            restored = probe()
            self.assertEqual((restored.returncode, restored.stdout, restored.stderr), (0, b"", b""))

    def test_21_v2_large_maintained_owner_independent_acquisition(self):
        with GitSourceFixture() as fixture:
            self.assertGreater(len(fixture.payloads["scripts/docs-check.sh"]), 1_048_576)
            self.assertLess(len(wire(fixture.data)), 1_048_576)
            self.assertTrue(all(set(source) == {"path", "mode", "blob"} for source in fixture.sources))
            self.assertEqual(tm.verify_git_sources(fixture.data["binding"], fixture.root), fixture.payloads)
            acquired = tm.verify_git_sources(fixture.data["binding"], fixture.root)
            owner_text = acquired["scripts/docs-check.sh"].decode("utf-8")
            block = owner_text.split("# Task-manifest generator structure BEGIN", 1)[1].split(
                "# Task-manifest generator structure END", 1)[0]
            native_program = block.split("<<'PY_MANIFEST'\n", 1)[1].split("\nPY_MANIFEST\n", 1)[0]
            compile(native_program, "<acquired-maintained-owner>", "exec")
            native_result = subprocess.run([sys.executable, "-", str(fixture.root / "docs/guides/codex-prompt-generator-template.md")],
                                           input=native_program.encode("utf-8"), stdout=subprocess.PIPE,
                                           stderr=subprocess.PIPE, check=False)
            native = b"fixtureguard.task-guide.v1: qualified\n"
            self.assertEqual((native_result.returncode, native_result.stdout, native_result.stderr), (0, native, b""))
            owner_id = fixture.data["owners"][0]["contract_blob"]
            tm.verify_owner_bytes(owner_id, independent_blob(acquired["scripts/docs-check.sh"]),
                                  native_result.stdout, native, version=2)
            for reconstructed in (b'{"qualified":true}\n', native.rstrip(b"\n"), native.replace(b"\n", b"\r\n")):
                self.reject("owner-framing", lambda: tm.verify_owner_bytes(owner_id, owner_id,
                            native_result.stdout, reconstructed, version=2))
            result = fixture.receive()
            self.assertTrue(result.startswith(b'Task Manifest\n\n- manifest_format: "fixtureguard.task-manifest.v2"\n'))
            self.assertEqual(result, tm.render(wire(fixture.data), wire(fixture.observed), independent_blob(TOOL.read_bytes())))
            self.assertEqual(fixture.receive(), result)
            self.assertEqual(fixture.receive(dict(reversed(list(fixture.data.items())))), result)
            # Exact object acquisition is independent of the ambient checkout.
            fixture.git("checkout", "--quiet", "--detach", fixture.parent)
            fixture.root.joinpath("synthetic-parent.md").write_bytes(b"Synthetic ambient edit.\n")
            self.assertEqual(fixture.receive(), result)
            for source in fixture.sources:
                self.assertEqual(source["blob"], independent_blob(fixture.payloads[source["path"]]))

    def test_22_v2_source_metadata_cannot_self_authenticate(self):
        with GitSourceFixture() as fixture:
            self.assertTrue(fixture.receive())
            for field, value in (("base", fixture.parent), ("base", fixture.tree),
                                 ("tree", "9" * 40), ("parent", "8" * 40)):
                for synchronize in (False, True):
                    data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
                    data["binding"][field] = value
                    if synchronize:
                        observed["binding"] = copy.deepcopy(data["binding"])
                    self.reject("stale-source", lambda: fixture.receive(data, observed))
            for field, value in (("blob", independent_blob(TOOL.read_bytes())), ("mode", "100755")):
                data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
                self.assertNotEqual(data["binding"]["sources"][0][field], value)
                data["binding"]["sources"][0][field] = value
                observed["binding"] = copy.deepcopy(data["binding"])
                self.reject("stale-source", lambda: fixture.receive(data, observed))
            data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
            data["binding"]["sources"].append({"path": "synthetic-missing.md", "mode": "100644", "blob": "7" * 40})
            observed["binding"] = copy.deepcopy(data["binding"])
            self.reject("stale-source", lambda: fixture.receive(data, observed))
            for mode in ("120000", "040000", "160000"):
                data = copy.deepcopy(fixture.data)
                data["binding"]["sources"][0]["mode"] = mode
                self.reject("unsupported-value", lambda: fixture.receive(data))
            fixture.git("config", "remote.origin.url", "https://github.com/Synthetic/other.git")
            self.reject("stale-source", fixture.receive)
            fixture.git("config", "remote.origin.url", "git@github.com:AlloysP/fixtureguard.git")
            self.assertTrue(fixture.receive())
            fixture.root.joinpath("synthetic-link").symlink_to("AGENTS.md")
            fixture.git("add", "synthetic-link")
            fixture.git("commit", "--quiet", "--no-gpg-sign", "-m", "Synthetic nonregular source")
            data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
            data["binding"].update(base=fixture.git("rev-parse", "HEAD").decode().strip(),
                                   tree=fixture.git("rev-parse", "HEAD^{tree}").decode().strip(), parent=fixture.base)
            # The complete positive still reaches acquisition at the new base.
            observed["binding"] = copy.deepcopy(data["binding"])
            self.assertTrue(fixture.receive(data, observed))
            data["binding"]["sources"].append({"path": "synthetic-link", "mode": "100644",
                                              "blob": independent_blob(b"AGENTS.md")})
            observed["binding"] = copy.deepcopy(data["binding"])
            self.reject("stale-source", lambda: fixture.receive(data, observed))

    def test_23_v2_unavailable_and_unverifiable_exact_objects(self):
        with GitSourceFixture() as fixture:
            self.assertTrue(fixture.receive())
            self.reject("source-unavailable", lambda: fixture.receive(root=fixture.root / "missing"))
            data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
            data["binding"]["base"] = "9" * 40
            observed["binding"] = copy.deepcopy(data["binding"])
            self.reject("source-unavailable", lambda: fixture.receive(data, observed))
            owner_blob = next(source["blob"] for source in fixture.sources if source["path"] == "scripts/docs-check.sh")
            loose = fixture.root / ".git/objects" / owner_blob[:2] / owner_blob[2:]
            self.assertTrue(loose.is_file())
            saved = loose.read_bytes()
            loose.unlink()
            self.reject("source-unavailable", fixture.receive)
            loose.write_bytes(saved)
            self.assertTrue(fixture.receive())
            loose.write_bytes(b"Synthetic invalid object.\n")
            self.reject("source-unavailable", fixture.receive)

    def test_24_v2_owner_identity_and_exact_native_framing(self):
        with GitSourceFixture() as fixture:
            self.assertTrue(fixture.receive())
            for field, value, category in (
                ("id", "unknown", "unsupported-value"),
                ("source", "scripts/fixtureguard-task-manifest.py", "owner-identity"),
                ("contract_blob", independent_blob(TOOL.read_bytes()), "owner-identity"),
                ("framing", "reconstructed", "owner-framing"),
            ):
                data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
                data["owners"][0][field] = value
                observed["owners"] = [{**owner, "status": "verified"} for owner in data["owners"]]
                self.reject(category, lambda: fixture.receive(data, observed))
            for status in ("unavailable", "unverifiable"):
                observed = copy.deepcopy(fixture.observed)
                observed["owners"][0]["status"] = status
                self.reject("owner-unavailable", lambda: fixture.receive(observed=observed))
            owner = SyntheticOwner()
            native = owner.render(b"synthetic")
            identity = fixture.data["owners"][0]["contract_blob"]
            tm.verify_owner_bytes(identity, identity, native, b"9:synthetic\n", version=2)
            self.assertEqual(owner.calls, 1)
            for wrong in (b'"synthetic"\n', b"synthetic\n", b"9:synthetic", b"9:synthetic\r\n"):
                self.reject("owner-framing", lambda: tm.verify_owner_bytes(identity, identity, native, wrong, version=2))
            self.reject("owner-identity", lambda: tm.verify_owner_bytes(identity, "9" * 40, native, native, version=2))
            self.reject("renderer-identity", lambda: fixture.receive(renderer=b"Synthetic substituted renderer.\n"))

    def test_25_explicit_v2_and_unchanged_v1_version_boundaries(self):
        baseline = self.render()
        self.assertEqual(tm.receive(wire(self.data), wire(self.observed), Path("synthetic-unavailable"), TOOL.read_bytes()), baseline)
        fixed_data, fixed_observed = example()
        for record in (fixed_data["binding"], fixed_observed["binding"]):
            next(source for source in record["sources"] if source["path"] == "scripts/fixtureguard-task-manifest.py")["sha256"] = "c" * 64
        fixed_observed["renderer_sha256"] = "c" * 64
        exact_v1 = tm.render(wire(fixed_data), wire(fixed_observed), "c" * 64)
        # Independently computed with exact merged renderer blob
        # af2ef0acc40465d2fd7ab1fc3d73348ac0b1abe7, not candidate output.
        self.assertEqual(len(exact_v1), 4087)
        self.assertEqual(hashlib.sha256(exact_v1).hexdigest(),
                         "27ce6237ab35c4ddbf304e795e9dd65c97b026decad08e189a2b90529ecbbe7d")
        with GitSourceFixture() as fixture:
            self.assertTrue(fixture.receive())
            for field, value in (("format", "fixtureguard.task-data.v1"),
                                 ("renderer", "fixtureguard.task-manifest.v1"),
                                 ("format", "fixtureguard.task-data.v4")):
                data = copy.deepcopy(fixture.data)
                data[field] = value
                self.reject("unsupported-value", lambda: fixture.receive(data))
            observed = copy.deepcopy(fixture.observed)
            observed["format"] = "fixtureguard.task-observations.v1"
            self.reject("unsupported-value", lambda: fixture.receive(observed=observed))
            data = copy.deepcopy(fixture.data)
            data["binding"]["sources"][0]["sha256"] = "8" * 64
            self.reject("extra-field", lambda: fixture.receive(data))
            data = copy.deepcopy(fixture.data)
            data["owners"][0]["contract_sha256"] = "8" * 64
            self.reject("extra-field", lambda: fixture.receive(data))
            observed = copy.deepcopy(fixture.observed)
            observed["renderer_sha256"] = TOOL_HASH
            self.reject("extra-field", lambda: fixture.receive(observed=observed))

    def test_26_both_required_inputs_precede_decode_and_v2_acquisition(self):
        with GitSourceFixture() as fixture:
            directory = Path(fixture.temporary.name)
            task, observations = directory / "task.json", directory / "observations.json"
            command = [sys.executable, str(TOOL), "--task-data", str(task), "--observations", str(observations)]
            def invoke():
                result = subprocess.run(command, cwd=fixture.root, env=fixture.environment,
                                        stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
                return result.returncode, result.stdout, result.stderr
            for data, observed in (example(), (fixture.data, fixture.observed)):
                task.write_bytes(wire(data))
                observations.write_bytes(wire(observed))
                self.assertEqual(invoke(), (0, tm.receive(wire(data), wire(observed), fixture.root, TOOL.read_bytes()), b""))
                malformed = (b"{", b'{"format":1,"format":2}', wire(data))
                for raw in malformed:
                    task.write_bytes(raw)
                    for state, category in (("missing", "unavailable-input"), ("oversize", "input-size"),
                                            ("directory", "unavailable-input"), ("symlink", "unavailable-input")):
                        if observations.is_symlink() or observations.is_file():
                            observations.unlink()
                        elif observations.is_dir():
                            observations.rmdir()
                        if state == "oversize":
                            observations.write_bytes(b"x" * 1_048_577)
                        elif state == "directory":
                            observations.mkdir()
                        elif state == "symlink":
                            observations.symlink_to(task)
                        self.assertEqual(invoke(), (2, b"", ("fixtureguard.task-manifest.v1: " + category + "\n").encode()))
                    observations.unlink()
                    observations.write_bytes(wire(observed))
                task.write_bytes(b'{"format":1,"format":2}')
                self.assertEqual(invoke(), (2, b"", b"fixtureguard.task-manifest.v1: duplicate-field\n"))
                task.write_bytes(b"x" * 1_048_577)
                observations.unlink()
                self.assertEqual(invoke(), (2, b"", b"fixtureguard.task-manifest.v1: input-size\n"))

    def test_27_rr0005_rr0006_snapshot_acquisition_does_not_claim_history(self):
        with GitSourceFixture() as fixture:
            complete = fixture.receive()
            self.assertEqual(fixture.git("rev-parse", "--is-shallow-repository"), b"false\n")
            fixture.root.joinpath(".git/shallow").write_text(fixture.base + "\n")
            self.assertEqual(fixture.git("rev-parse", "--is-shallow-repository"), b"true\n")
            # A retained parent does not make a shallow repository full-history.
            self.assertEqual(fixture.git("cat-file", "-t", fixture.parent), b"commit\n")
            self.assertEqual(fixture.receive(), complete)
            parent_object = fixture.root / ".git/objects" / fixture.parent[:2] / fixture.parent[2:]
            self.assertTrue(parent_object.is_file())
            parent_object.unlink()
            self.assertEqual(fixture.git("rev-parse", "--is-shallow-repository"), b"true\n")
            self.assertEqual(fixture.receive(), complete)
            # Raw parent metadata remains required even without parent history.
            data, observed = copy.deepcopy(fixture.data), copy.deepcopy(fixture.observed)
            data["binding"]["parent"] = "9" * 40
            observed["binding"] = copy.deepcopy(data["binding"])
            self.reject("stale-source", lambda: fixture.receive(data, observed))

    def test_27a_v2_v3_complete_parent_block_and_exact_identity(self):
        with GitSourceFixture() as fixture:
            first = fixture.parent
            second = "1" * 40
            third = "2" * 40
            fixture.bind_parent_block((first, second))
            self.assertTrue(fixture.receive())
            handoff, observed = request_fixture(fixture)
            self.assertTrue(self.receive_request(fixture, handoff, observed))

            fixture.bind_parent_block((first, second, third, "3" * 40))
            self.assertTrue(fixture.receive())
            handoff, observed = request_fixture(fixture)
            self.assertTrue(self.receive_request(fixture, handoff, observed))

            missing_first, missing_second = "4" * 40, "5" * 40
            fixture.bind_parent_block((missing_first, missing_second))
            fixture.root.joinpath(".git/shallow").write_text(fixture.base + "\n")
            for parent in (missing_first, missing_second):
                probe = subprocess.run(
                    ["git", "-C", str(fixture.root), "cat-file", "-e",
                     parent + "^{commit}"], env=fixture.environment,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False)
                self.assertNotEqual(probe.returncode, 0)
            self.assertTrue(fixture.receive())
            handoff, observed = request_fixture(fixture)
            self.assertTrue(self.receive_request(fixture, handoff, observed))

        metadata = (
            "author Synthetic <synthetic@example.invalid> 1767225600 +0000\n"
            "committer Synthetic <synthetic@example.invalid> 1767225600 +0000\n"
            "\nSynthetic malformed parent block.\n"
        )
        with GitSourceFixture() as fixture:
            malformed = (
                "tree " + fixture.tree + "\nparent " + fixture.parent + "\n"
                "parent invalid\n" + metadata,
                "tree " + fixture.tree + "\nparent " + fixture.parent + "\n"
                + metadata.split("\n", 1)[0] + "\nparent " + "6" * 40 + "\n"
                + metadata.split("\n", 1)[1],
                "tree " + fixture.tree + "\nparent " + fixture.parent + "\n"
                "tree " + fixture.tree + "\n" + metadata,
                "tree " + fixture.tree + "\nparent " + fixture.parent + "\n"
                "parent\t" + "7" * 40 + "\n" + metadata,
                "tree " + fixture.tree + "\n" + metadata,
            )
            for index, text in enumerate(malformed):
                with self.subTest(malformed_parent_block=index):
                    fixture.bind_raw_commit(text.encode("ascii"), fixture.parent)
                    self.reject("stale-source", fixture.receive)

        with GitSourceFixture() as fixture:
            original = fixture.bind_parent_block((fixture.parent, "8" * 40))
            exact = tm.git_object_bytes(fixture.root, original, "commit")
            tampered = exact.replace(
                b"parent " + b"8" * 40, b"parent " + b"9" * 40, 1)
            self.assertNotEqual(tampered, exact)
            actual_read = tm.git_read

            def forged_read(repository_dir, arguments, limit=tm.SOURCE_LIMIT):
                if arguments == ["cat-file", "commit", original]:
                    return tampered
                return actual_read(repository_dir, arguments, limit)

            with mock.patch.object(tm, "git_read", side_effect=forged_read):
                self.reject("stale-source", fixture.receive)

    def test_28_promisor_missing_object_stays_local_and_fail_closed(self):
        with GitSourceFixture() as fixture:
            actual_run = subprocess.run
            with mock.patch.dict(os.environ, {"GIT_NO_LAZY_FETCH": "0", "GIT_NO_REPLACE_OBJECTS": "0"}), \
                    mock.patch.object(tm.subprocess, "run", wraps=actual_run) as calls:
                self.assertTrue(fixture.receive())
            self.assertTrue(calls.call_args_list)
            for call in calls.call_args_list:
                self.assertEqual(call.kwargs["env"]["GIT_NO_LAZY_FETCH"], "1")
                self.assertEqual(call.kwargs["env"]["GIT_NO_REPLACE_OBJECTS"], "1")
            fixture.git("config", "extensions.partialClone", "origin")
            fixture.git("config", "remote.origin.promisor", "true")
            fixture.git("config", "remote.origin.partialclonefilter", "blob:none")
            # Any accidental transport remains confined to a missing local
            # fixture path; qualification never contacts a hosted repository.
            local = (Path(fixture.temporary.name) / "missing-remote").as_uri()
            fixture.git("config", "url." + local + ".insteadOf", "https://github.com/AlloysP/fixtureguard.git")
            self.assertTrue(fixture.receive())
            blob = fixture.data["owners"][0]["contract_blob"]
            fixture.root.joinpath(".git/objects", blob[:2], blob[2:]).unlink()
            with mock.patch.object(tm.subprocess, "run", wraps=actual_run) as calls:
                self.reject("source-unavailable", fixture.receive)
            for call in calls.call_args_list:
                self.assertEqual(call.kwargs["env"]["GIT_NO_LAZY_FETCH"], "1")

    def test_29_complete_current_guide_guard_and_required_contracts(self):
        root = TOOL.parent.parent
        guard = root.joinpath("scripts/docs-check.sh").read_text()
        start = "generator_path=docs/guides/codex-prompt-generator-template.md\n"
        late = "require_literal \"$generator_path\" 'prompt-generator registry read missing'"
        self.assertEqual(guard.count(start), 1)
        self.assertEqual(guard.count(late), 1)
        block = start + guard.split(start, 1)[1].split("# C6 generator structure BEGIN", 1)[0]
        block += late + guard.split(late, 1)[1].split("progress_prompt_path=", 1)[0]
        helpers = []
        for name in ("fail", "navigation_only_document", "require_file", "require_executable", "require_literal",
                     "require_line", "reject_literal", "reject_regex", "reject_regex_ci", "literal_count", "exact_line_number"):
            matches = re.findall(r"(?ms)^" + name + r"\(\) \{\n.*?^\}\n", guard)
            self.assertEqual(len(matches), 1)
            helpers.append(matches[0])
        program = ("set -euo pipefail\nexport LC_ALL=C\nfailures=0\n" + "\n".join(helpers) + block
                   + "\nif ((failures)); then exit 1; fi\nprintf '%s\\n' 'fixtureguard.complete-task-guide.v1: qualified'\n")
        syntax = subprocess.run(["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr), (0, b"", b""))
        original = root.joinpath(
            "docs/guides/codex-prompt-generator-template.md").read_text(
                encoding="utf-8", errors="strict")
        with tempfile.TemporaryDirectory(prefix="fixtureguard-guide-test-") as directory:
            destination = Path(directory)
            for name in ("scripts/fixtureguard-task-manifest.py", "scripts/fixtureguard-task-manifest-test.sh", "docs/decisions.md", "CODEX.md", "docs/guides/task-manifest-source-admission.md"):
                target = destination / name
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(root / name, target)
            candidate = destination / "docs/guides/codex-prompt-generator-template.md"
            candidate.parent.mkdir(parents=True, exist_ok=True)
            def probe(content):
                raw = (content.encode("utf-8")
                       if isinstance(content, str) else content)
                candidate.write_bytes(raw)
                return subprocess.run(["bash"], input=program.encode(), cwd=destination,
                                      stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
            good = probe(original)
            self.assertEqual((good.returncode, good.stderr), (0, b""))
            self.assertTrue(good.stdout.endswith(b"fixtureguard.complete-task-guide.v1: qualified\n"))
            long_guide = original + "\n" + "x" * max(
                1, 25_001 - len(original))
            self.assertGreater(len(long_guide), 25_000)
            long_result = probe(long_guide)
            self.assertEqual(
                (long_result.returncode, long_result.stderr), (0, b""))
            self.assertTrue(long_result.stdout.endswith(
                b"fixtureguard.complete-task-guide.v1: qualified\n"))
            invalid_utf8 = probe(original.encode("utf-8") + b"\xff")
            intended_utf8_diagnostic = (
                b"docs-check: prompt-generator must be strict UTF-8 at "
                b"docs/guides/codex-prompt-generator-template.md\n")
            self.assertNotEqual(invalid_utf8.returncode, 0)
            self.assertEqual(
                invalid_utf8.stderr.count(intended_utf8_diagnostic), 1)
            self.assertNotIn(
                b"fixtureguard.complete-task-guide.v1: qualified\n",
                invalid_utf8.stdout)
            for obligation, category in (
                ("The root-first `binding` carries exact repository/base/tree/parent/request, complete issue/comments and authority/source identities.",
                 "binding acquisition missing"),
                ("It replaces `authority_files` and renders as `github_connector_ref`.", "binding projection missing"),
                ("exact issue summary", "task summary semantics missing"),
                ("Use only the reasoning task classes and labels defined above. Do not invent taxonomies for ownership, scope class, macro-slice fit, or validation tier; use repository evidence, or stop when the evidence cannot support a selection.",
                 "reasoning taxonomy boundary missing"),
            ):
                self.assertEqual(original.count(obligation), 1)
                red = probe(original.replace(obligation, ""))
                self.assertEqual(red.returncode, 1)
                self.assertEqual(red.stderr, ("docs-check: prompt-generator " + category
                                 + " at docs/guides/codex-prompt-generator-template.md\n").encode())

    def test_30_provenance_evaluator_boundary_is_fixed_bounded_and_pure(self):
        evaluator = EVALUATOR.read_text()
        self.assertEqual(EVALUATOR.stat().st_mode & 0o777, 0o644)
        tree = ast.parse(evaluator)
        imported = []
        for node in tree.body:
            if isinstance(node, ast.Import):
                imported.extend(alias.name for alias in node.names)
            elif isinstance(node, ast.ImportFrom):
                self.fail("provenance evaluator imported from a package")
        self.assertEqual(imported, ["hashlib", "re", "sys"])
        forbidden_calls = {
            "breakpoint", "compile", "eval", "exec", "globals", "input",
            "locals", "open", "__import__",
        }
        for node in ast.walk(tree):
            if isinstance(node, ast.Call) and isinstance(node.func, ast.Name):
                self.assertNotIn(node.func.id, forbidden_calls)
        for forbidden in (
                "subprocess", "pathlib", "socket", "urllib", "requests",
                "os.environ", "getenv(", "time.", "random.", "tempfile",
                "shutil", "pickle", "marshal"):
            self.assertNotIn(forbidden, evaluator)
        self.assertIn("require(len(sys.argv) == 1)", evaluator)
        self.assertIn("sys.stdin.buffer.read(LIMIT + 1)", evaluator)
        self.assertIn("raw.endswith(b\"\\0\")", evaluator)
        self.assertIn("cursor.finish()", evaluator)
        self.assertIn(
            'VERSION_V2 = "fixtureguard.docs-check-provenance-observations.v2"',
            evaluator)
        self.assertIn(
            'VERSION_V3 = "fixtureguard.docs-check-provenance-observations.v3"',
            evaluator)
        self.assertIn(
            'VERSION_V4 = "fixtureguard.docs-check-provenance-observations.v4"',
            evaluator)
        self.assertIn("def validate_retired_bridges(", evaluator)

        malformed = (
            b"",
            b"version\0",
            b"version\0one\0value\0",
            b"version\0" + b"1\0x",
            b"Version\0" + b"0\0",
            b"version\0" + b"2\0only-one\0",
            b"x" * (16 * 1024 * 1024 + 1),
        )
        for index, payload in enumerate(malformed):
            with self.subTest(malformed=index):
                self.assert_provenance_rejected(evaluate_provenance(payload))
        self.assert_provenance_rejected(
            evaluate_provenance(b"x\00\0", arguments=("unexpected",)))

    def test_30a_d012_exact_policy_and_review_boundary(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin, end = "# D012 decision guard BEGIN", "# D012 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        self.assertNotIn("AFFIRMATIVE_PATTERNS", block)
        program = ("set -euo pipefail\nfailures=0\n"
                   + shell_function(guard, "fail") + block
                   + "\nif ((failures)); then exit 1; fi\n"
                     "printf '%s\\n' 'fixtureguard.d012-decision.v1: qualified'\n")
        originals = {p: ROOT.joinpath(p).read_bytes()
                     for p in ("AGENTS.md", "docs/decisions.md")}
        with tempfile.TemporaryDirectory(prefix="fixtureguard-d012-test-") as d:
            root = Path(d)

            def probe(changes=None, source=program):
                for path, value in {**originals, **(changes or {})}.items():
                    target = root / path
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_bytes(value)
                return subprocess.run(
                    ["bash"], input=source.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (0, b"fixtureguard.d012-decision.v1: qualified\n", b"")
            result = probe()
            self.assertEqual((result.returncode, result.stdout, result.stderr),
                             expected)
            decisions = originals["docs/decisions.md"].decode()
            agents = originals["AGENTS.md"].decode()
            issues = (
                "### Issue #380 — Authorized agent readying and normal merging; "
                "A3 narrow machine guarantee\n",
                "### Issue #387 — FG-Q387-V1 focused HOLD simplification\n",
                "### Issue #398 — Combination D decision-first amendment\n",
            )
            headings = (
                "#### Previous decision\n", "#### Proposed change\n",
                "#### Necessity\n", "#### Schedule impact\n",
                "#### Support and maintenance impact\n",
                "#### Compatibility or migration impact\n",
                "#### Required test changes\n",
                "#### Required documentation changes\n")
            parts = []
            for index, issue in enumerate(issues):
                self.assertEqual(decisions.count(issue), 1)
                following = issues[index + 1] if index + 1 < len(issues) else "## D013 —"
                part = decisions.split(issue, 1)[1].split(following, 1)[0]
                self.assertEqual(
                    tuple(line + "\n" for line in part.splitlines()
                          if line.startswith("#### ")), headings)
                parts.append(part)
            swapped = parts[1].replace(
                headings[2], "#### TEMP\n", 1).replace(
                headings[3], headings[2], 1).replace(
                "#### TEMP\n", headings[3], 1)
            for value in (
                decisions.replace(issues[0], "", 1),
                decisions.replace(issues[1], "", 1),
                decisions + decisions[decisions.index(issues[1]):],
                decisions.replace("An actually capable agent may additionally",
                                  "An agent may automatically", 1),
                decisions.replace(parts[1], swapped, 1),
                decisions.replace(
                    issues[1], "### Issue #387 — Incomplete\n", 1)):
                with self.subTest(protected_red=True):
                    red = probe({"docs/decisions.md": value.encode()})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D012 approved content",
                                  red.stderr)
            changed_agents = agents.replace(
                "## Validation and stopping rules\n",
                "## Validation and stopping rules\nChanged.\n", 1)
            red = probe({"AGENTS.md": changed_agents.encode()})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D012 approved content", red.stderr)
            outside = decisions + (
                "\n## Synthetic outside-section review fixture\n\n"
                "Historically, agents could merge.\n\n"
                "Unadopted proposal: agents may ready a PR.\n\n"
                "Agents may not merge without a Human grant.\n")
            positive = probe({"docs/decisions.md": outside.encode()})
            self.assertEqual(
                (positive.returncode, positive.stdout, positive.stderr),
                expected)
            approved = "83232d347c7f27e2a173570e4dc113454a1f1fc374d8848a6d6d3024d03fafd5"
            self.assertIn(approved, block)
            changed_program = program.replace(approved, "0" * 64, 1)
            red = probe(source=changed_program)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D012 approved content", red.stderr)

    def test_30b_issue387_focused_hold_boundary(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin = "# Issue 387 focused HOLD boundary BEGIN"
        end = "# Issue 387 focused HOLD boundary END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        program = (
            "set -euo pipefail\nfailures=0\n"
            + shell_function(guard, "fail")
            + shell_function(guard, "navigation_only_document")
            + shell_function(guard, "require_normalized_literal")
            + block
            + "\nif ((failures)); then exit 1; fi\n"
              "printf '%s\\n' 'fixtureguard.issue387-hold.v1: qualified'\n")
        originals = {
            path: ROOT.joinpath(path).read_text()
            for path in ("AGENTS.md", "docs/decisions.md")
        }
        expected = (0, b"fixtureguard.issue387-hold.v1: qualified\n", b"")
        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-issue387-hold-test-") as directory:
            root = Path(directory)

            def probe(changes=None):
                for path, value in {**originals, **(changes or {})}.items():
                    target = root / path
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_text(value)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr), expected)
            decision_mutations = (
                ("makes two FixtureGuard-owned prerequisites advisory rather "
                 "than vetoes for subsequent eligible ordinary PR integration",
                 "keeps both prerequisites mandatory for every HOLD integration"),
                ("qualification is never `PASS`", "qualification is `PASS`"),
                ("review is never review acceptance", "review is accepted"),
                ("Qualification and review remain mandatory wherever "
                 "independently required",
                 "Qualification and review are optional everywhere"),
                ("cannot activate its own proposal", "activates its own proposal"),
                ("both affected mandatory FixtureGuard-owned integration "
                 "requirements return",
                 "both affected requirements remain advisory"),
                ("must explicitly disclose that assurance loss",
                 "may omit the review-assurance disclosure"),
            )
            decisions = originals["docs/decisions.md"]
            issue387_heading = (
                "### Issue #387 — FG-Q387-V1 focused HOLD simplification\n")
            decision_prefix, issue387 = decisions.split(issue387_heading, 1)
            for original, replacement in decision_mutations:
                self.assertIn(original, issue387)
                with self.subTest(boundary=original):
                    changed_issue = issue387.replace(original, replacement, 1)
                    red = probe({
                        "docs/decisions.md": (
                            decision_prefix + issue387_heading + changed_issue)})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(
                        b"docs-check: Issue 387 focused HOLD boundary missing",
                        red.stderr)
            agents = originals["AGENTS.md"]
            original = "its unmerged bytes cannot activate this exception"
            self.assertIn(original, agents)
            red = probe({"AGENTS.md": agents.replace(
                original, "its unmerged bytes activate this exception", 1)})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: Issue 387 unmerged self-activation boundary missing",
                red.stderr)
            reconciliation = (
                "For Issue #387, “CEP-006 and CEP-018 questions remain "
                "separately owned and unresolved” refers only to any separately "
                "owned future question; it does not reopen or reinterpret the "
                "repository-local common-practice state merged by PR #389. That "
                "state remains exact baseline `1.0.0` at revision "
                "`a12a1bd46e993c4a5c2602976fb3d296814ad53c`, exact "
                "CEP-001–017 adoption including CEP-006 evidence and the "
                "unchanged CEP-016 exception, withdrawn CEP-018 assurance and "
                "CEP-019 adoption, and the retained FixtureGuard-owned "
                "product-surface policy.")
            self.assertEqual(decisions.count(reconciliation), 1)
            red = probe({"docs/decisions.md": decisions.replace(
                reconciliation,
                "Issue #387 reopens the common-practice posture.", 1)})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: Issue 387 PR 389 common-practice reconciliation missing",
                red.stderr)

    def test_30c_issue398_wrapped_q_names_and_selected_boundary(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin, end = "# D012 decision guard BEGIN", "# D012 decision guard END"
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        program = ("set -euo pipefail\nfailures=0\n"
                   + shell_function(guard, "fail") + block
                   + "\nif ((failures)); then exit 1; fi\n"
                     "printf '%s\\n' 'fixtureguard.issue398-decision.v1: qualified'\n")
        approved = "83232d347c7f27e2a173570e4dc113454a1f1fc374d8848a6d6d3024d03fafd5"
        agents = ROOT.joinpath("AGENTS.md").read_text()
        decisions = ROOT.joinpath("docs/decisions.md").read_text()

        def d012_digest(value):
            section = value.split("## D012 — Development and change control\n", 1)[1]
            section = "## D012 — Development and change control\n" + section.split(
                "## D013 — First-GA safe finding identity and fingerprint v1\n", 1)[0]
            return hashlib.sha256(section[:-1].encode()).hexdigest()

        with tempfile.TemporaryDirectory(prefix="fixtureguard-issue398-test-") as d:
            root = Path(d)

            def probe(agent_text=agents, decision_text=decisions, rebind=False):
                (root / "AGENTS.md").write_text(agent_text)
                (root / "docs").mkdir(exist_ok=True)
                (root / "docs/decisions.md").write_text(decision_text)
                source = (program.replace(approved, d012_digest(decision_text), 1)
                          if rebind else program)
                return subprocess.run(
                    ["bash"], input=source.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr),
                (0, b"fixtureguard.issue398-decision.v1: qualified\n", b""))
            # The historical names are wrapped in their actual Q sections.
            self.assertIn("`Qualify\ncanonical task manifests`", agents)
            self.assertIn("`Validate repository\ncontracts`", decisions)
            red_agents = agents.replace(
                "`Qualify\ncanonical task manifests`",
                "`Qualify\nrenamed manifests`", 1)
            red = probe(agent_text=red_agents)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D012 approved content", red.stderr)
            old, rest = decisions.split(
                "### Issue #380 — Authorized agent readying and normal merging; ", 1)
            self.assertIn("`Validate repository\ncontracts`", old)
            red_decisions = old.replace(
                "`Validate repository\ncontracts`",
                "`Validate repository\nrecords`", 1) + (
                    "### Issue #380 — Authorized agent readying and normal merging; " + rest)
            red = probe(decision_text=red_decisions, rebind=True)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D012 approved content", red.stderr)
            for original, replacement in (
                ("`Verify executable package`", "`Verify renamed package`"),
                ("strongly default to no discretionary\n   investigation",
                 "permit discretionary investigation"),
                ("Under `ENFORCED`, all eleven named checks execute",
                 "Under `ENFORCED`, nine checks remain skipped"),
                ("Candidate-authored policy, guard, test, or digest\n"
                 "cannot authenticate its own normative approval.",
                 "Candidate-authored policy authenticates normative approval."),
            ):
                with self.subTest(boundary=original):
                    issue398 = decisions.split(
                        "### Issue #398 — Combination D decision-first amendment\n", 1)[1]
                    self.assertTrue(original in issue398, original)
                    changed = decisions.replace(
                        "### Issue #398 — Combination D decision-first amendment\n" + issue398,
                        "### Issue #398 — Combination D decision-first amendment\n"
                        + issue398.replace(original, replacement, 1), 1)
                    red = probe(decision_text=changed, rebind=True)
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D012 approved content", red.stderr)

    def test_31a_v2_v3_compatibility_and_v4_nested_bridge_reds(self):
        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as direct_fixture:
            direct_fixture.use_retired_transition("direct")
            acquired = acquire_provenance(direct_fixture.root)
            self.assertEqual((acquired.returncode, acquired.stderr), (0, b""))
            direct_records = decode_provenance_records(acquired.stdout)
            self.assert_provenance_success(
                evaluate_provenance(acquired.stdout), PROVENANCE_FULL)
            direct_v3 = legacy_v3_transcript(direct_records)
            self.assert_provenance_success(
                evaluate_provenance(encode_provenance_records(direct_v3)),
                PROVENANCE_FULL)
            self.assertEqual(
                [values[1] for tag, values in direct_v3
                 if tag == "source.bridge"][-1], "direct")
            direct = legacy_v2_transcript(
                direct_records)
            self.assert_provenance_success(
                evaluate_provenance(encode_provenance_records(direct)),
                PROVENANCE_FULL)
            transition = provenance_record(direct, "source.transition")[1]
            self.assertEqual(transition[0], "direct")
            self.assertEqual(transition[2], transition[3])
            self.assertEqual(
                provenance_record(direct, "transition.commit")[1],
                [transition[3], "not-applicable", "", "not-applicable", ""])
            self.assertEqual(
                provenance_record(direct, "transition.edge")[1],
                [transition[1], transition[3], "not-applicable", ""])

        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as single_fixture:
            single_fixture.use_retired_transition("single-wrapper")
            acquired = acquire_provenance(single_fixture.root)
            self.assertEqual((acquired.returncode, acquired.stderr), (0, b""))
            single_records = decode_provenance_records(acquired.stdout)
            self.assert_provenance_success(
                evaluate_provenance(acquired.stdout), PROVENANCE_FULL)
            legacy_v3 = legacy_v3_transcript(single_records)
            self.assert_provenance_success(
                evaluate_provenance(encode_provenance_records(legacy_v3)),
                PROVENANCE_FULL)
            self.assertEqual(
                provenance_record(legacy_v3, "version")[1],
                ["fixtureguard.docs-check-provenance-observations.v3"])
            self.assertEqual(
                provenance_record(legacy_v3, "source.bridge-count")[1], ["1"])
            self.assertEqual(
                [values[1] for tag, values in legacy_v3
                 if tag == "source.bridge"],
                ["merge-wrapper"])
            legacy = legacy_v2_transcript(single_records)
            self.assert_provenance_success(
                evaluate_provenance(encode_provenance_records(legacy)),
                PROVENANCE_FULL)
            transition = provenance_record(legacy, "source.transition")[1]
            self.assertEqual(transition, [
                "merge-wrapper",
                "cd835bb5770fb213a3817eaeab21342f14618ef2",
                "6f68025da50196f57ed23f5810eaa86e5a7fbb20",
                "3877dabe04652bf753d83b7925ab5fe497047461",
                "14ea3ca256f80a7963dfeeb6408c42dc015cb80e",
            ])
            legacy_relabel = copy.deepcopy(legacy)
            provenance_record(legacy_relabel, "version")[1][0] = (
                "fixtureguard.docs-check-provenance-observations.v3")
            self.assert_provenance_rejected(evaluate_provenance(
                encode_provenance_records(legacy_relabel)))

        # Merged #396 retains three successive hosted wrappers after the
        # earlier nested bridge; keep their v3 acceptance and ordering proof.
        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as successive_fixture:
            successive_fixture.git(
                "checkout", "--quiet", "--detach",
                "9ae0eb0792615b823140c0f1c6e1f8c451e2da8d")
            acquired = acquire_provenance(successive_fixture.root)
            self.assertEqual((acquired.returncode, acquired.stderr), (0, b""))
            successive_records = decode_provenance_records(acquired.stdout)
            self.assert_provenance_success(
                evaluate_provenance(acquired.stdout), PROVENANCE_FULL)
            successive_v3 = legacy_v3_transcript(successive_records)
            self.assert_provenance_success(
                evaluate_provenance(encode_provenance_records(successive_v3)),
                PROVENANCE_FULL)
            self.assertEqual(
                provenance_record(successive_v3, "source.bridge-count")[1],
                ["3"])
            successive_bridges = [values for tag, values in successive_v3
                                  if tag == "source.bridge"]
            self.assertEqual([values[1] for values in successive_bridges],
                             ["merge-wrapper"] * 3)
            for prior, following in zip(successive_bridges,
                                        successive_bridges[1:]):
                self.assertEqual(prior[4], following[2])

        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as fixture:
            acquired = acquire_provenance(fixture.root)
            self.assertEqual((acquired.returncode, acquired.stderr), (0, b""))
            records = decode_provenance_records(acquired.stdout)
            self.assert_provenance_success(
                evaluate_provenance(acquired.stdout), PROVENANCE_FULL)

            bridges = [values for tag, values in records
                       if tag == "source.bridge"]
            wrapper_index = next(index for index, values in enumerate(bridges)
                                 if values[1] == "merge-wrapper")
            _, _, bridge_base, retired_terminal, active_base, terminal_tree = (
                bridges[wrapper_index])

            def rejected(label, mutation):
                candidate = copy.deepcopy(records)
                mutation(candidate)
                with self.subTest(bridge_red=label):
                    self.assert_provenance_rejected(evaluate_provenance(
                        encode_provenance_records(candidate)))

            def rejected_v3(label, mutation):
                candidate = copy.deepcopy(successive_v3)
                mutation(candidate)
                with self.subTest(v3_bridge_red=label):
                    self.assert_provenance_rejected(evaluate_provenance(
                        encode_provenance_records(candidate)))

            def remove_record(value, tag, occurrence=0):
                selected = provenance_record(value, tag, occurrence)
                value.remove(selected)

            def duplicate_record(value, tag, occurrence=0):
                selected = provenance_record(value, tag, occurrence)
                value.insert(value.index(selected) + 1, copy.deepcopy(selected))

            def reorder_records(value, tag, first, second):
                selected = [record for record in value if record[0] == tag]
                left, right = value.index(selected[first]), value.index(selected[second])
                value[left], value[right] = value[right], value[left]

            rejected_v3("missing-source-bridge", lambda value: remove_record(
                value, "source.bridge", 0))
            rejected_v3("duplicate-source-bridge", lambda value: duplicate_record(
                value, "source.bridge", 0))
            rejected_v3("reordered-source-bridges", lambda value: reorder_records(
                value, "source.bridge", 0, 1))
            rejected_v3("malformed-source-bridge", lambda value:
                        provenance_record(value, "source.bridge", 0)[1].pop())
            rejected_v3("unsupported-nested-kind", lambda value:
                        provenance_record(value, "source.bridge", 0)[1].__setitem__(
                            1, "nested-merge-wrapper"))

            rejected("v1-transcript", lambda value: provenance_record(
                value, "version")[1].__setitem__(
                    0, "fixtureguard.docs-check-provenance-observations.v1"))
            rejected("missing-source-bridge", lambda value: remove_record(
                value, "source.bridge", wrapper_index))
            rejected("duplicate-source-bridge", lambda value: duplicate_record(
                value, "source.bridge", wrapper_index))
            rejected("reordered-source-bridges", lambda value: reorder_records(
                value, "source.bridge", wrapper_index, wrapper_index + 1))
            rejected("malformed-source-bridge", lambda value: provenance_record(
                value, "source.bridge", wrapper_index)[1].pop())
            rejected("broken-bridge-continuity", lambda value: provenance_record(
                value, "source.bridge", wrapper_index)[1].__setitem__(4, "7" * 40))

            nested_index = next(
                index for index, values in enumerate(bridges)
                if values[1] == "nested-merge-wrapper")
            (_, _, nested_base, nested_terminal, nested_outer,
             nested_tree) = bridges[nested_index]
            nested_inner = provenance_record(
                records, "source.nested-wrapper")[1][1]

            self.assertEqual(
                provenance_record(records, "source.nested-wrapper", 1)[1],
                ["34", "5cbad7b3a5640a3519d612f211e95051ab0fc9e3"])
            rejected("missing-second-nested-source", lambda value:
                     remove_record(value, "source.nested-wrapper", 1))
            rejected("reordered-nested-sources", lambda value:
                     reorder_records(value, "source.nested-wrapper", 0, 1))
            rejected("substituted-second-nested-inner", lambda value:
                     provenance_record(value, "source.nested-wrapper", 1)[1].__setitem__(
                         1, "7" * 40))
            rejected("missing-second-inner-observation", lambda value:
                     remove_record(value, "bridge.inner-commit", 1))

            rejected("missing-nested-source", lambda value: remove_record(
                value, "source.nested-wrapper"))
            rejected("duplicate-nested-source", lambda value: duplicate_record(
                value, "source.nested-wrapper"))

            def nested_source_before_complete_bridges(value):
                selected = provenance_record(value, "source.nested-wrapper")
                final_bridge = provenance_record(
                    value, "source.bridge",
                    len([record for record in value
                         if record[0] == "source.bridge"]) - 1)
                value.remove(selected)
                value.insert(value.index(final_bridge), selected)
            rejected("nested-source-before-complete-bridges",
                     nested_source_before_complete_bridges)
            rejected("wrong-nested-source-index", lambda value:
                     provenance_record(value, "source.nested-wrapper")[1].__setitem__(
                         0, str(nested_index - 1)))
            rejected("substituted-nested-inner", lambda value:
                     provenance_record(value, "source.nested-wrapper")[1].__setitem__(
                         1, nested_terminal))
            rejected("unsupported-wrapper-depth", lambda value:
                     provenance_record(value, "source.bridge", nested_index)[1].__setitem__(
                         1, "recursive-nested-merge-wrapper"))

            def mutate_transition_object(value, operation):
                record = provenance_record(value, "objects.transitions")[1]
                fields = unpack_provenance(record[1])
                inner_offset = fields.index(nested_inner)
                outer_offset = fields.index(nested_outer)
                operation(fields, inner_offset, outer_offset)
                record[1] = pack_provenance(fields)

            def reorder_nested_objects(fields, inner_offset, outer_offset):
                inner = fields[inner_offset:inner_offset + 3]
                outer = fields[outer_offset:outer_offset + 3]
                fields[inner_offset:inner_offset + 3] = outer
                fields[outer_offset:outer_offset + 3] = inner
            rejected("reordered-nested-object-inventory", lambda value:
                     mutate_transition_object(value, reorder_nested_objects))

            def duplicate_nested_object(fields, inner_offset, outer_offset):
                fields[outer_offset:outer_offset + 3] = (
                    fields[inner_offset:inner_offset + 3])
            rejected("duplicate-nested-object-inventory", lambda value:
                     mutate_transition_object(value, duplicate_nested_object))

            def substitute_inner_object(fields, inner_offset, _outer_offset):
                replacement = "6" * 40
                fields[inner_offset] = replacement
                fields[inner_offset + 2] = replacement + " commit"
            rejected("substituted-inner-object", lambda value:
                     mutate_transition_object(value, substitute_inner_object))
            rejected("invalid-inner-object-type", lambda value:
                     mutate_transition_object(
                         value, lambda fields, inner, _outer:
                         fields.__setitem__(inner + 2, nested_inner + " tree")))
            rejected("missing-inner-object", lambda value:
                     mutate_transition_object(
                         value, lambda fields, inner, _outer:
                         fields.__setitem__(inner + 2, nested_inner + " missing")))

            def nested_header(value, tag, parents, tree=nested_tree):
                occurrence = 0 if tag == "bridge.inner-commit" else nested_index
                provenance_record(value, tag, occurrence)[1][2] = (
                    "tree " + tree + "\n"
                    + "".join("parent " + parent + "\n" for parent in parents)
                    + "metadata")

            rejected("wrong-inner-first-parent", lambda value: nested_header(
                value, "bridge.inner-commit", ("1" * 40, nested_terminal)))
            rejected("wrong-inner-second-parent", lambda value: nested_header(
                value, "bridge.inner-commit", (nested_base, "2" * 40)))
            rejected("reversed-inner-parents", lambda value: nested_header(
                value, "bridge.inner-commit", (nested_terminal, nested_base)))
            rejected("additional-inner-parent", lambda value: nested_header(
                value, "bridge.inner-commit",
                (nested_base, nested_terminal, "3" * 40)))
            rejected("wrong-inner-tree", lambda value: nested_header(
                value, "bridge.inner-commit",
                (nested_base, nested_terminal), "4" * 40))
            rejected("outer-points-to-terminal", lambda value: nested_header(
                value, "bridge.commit", (nested_base, nested_terminal)))

            def escaping_inner_edge(value):
                record = provenance_record(value, "bridge.inner-edge")[1]
                fields = unpack_provenance(record[3])
                fields[1] = "README.md"
                record[3] = pack_provenance(fields)
            rejected("inner-diff-escapes-scope", escaping_inner_edge)

            def truncate_nested_edge(value, tag, occurrence):
                record = provenance_record(value, tag, occurrence)[1]
                fields = unpack_provenance(record[3])
                if len(fields) < 4:
                    raise AssertionError("nested edge fixture is not truncatable")
                record[3] = pack_provenance(fields[:-2])
            rejected("truncated-inner-edge", lambda value:
                     truncate_nested_edge(value, "bridge.inner-edge", 0))
            rejected("truncated-outer-edge", lambda value:
                     truncate_nested_edge(value, "bridge.edge", nested_index))
            rejected("missing-inner-observation", lambda value: remove_record(
                value, "bridge.inner-commit"))
            rejected("duplicate-inner-observation", lambda value: duplicate_record(
                value, "bridge.inner-commit"))

            def inner_observation_after_outer(value):
                inner_commit = provenance_record(value, "bridge.inner-commit")
                inner_edge = provenance_record(value, "bridge.inner-edge")
                outer_edge = provenance_record(value, "bridge.edge", nested_index)
                value.remove(inner_commit)
                value.remove(inner_edge)
                position = value.index(outer_edge) + 1
                value[position:position] = [inner_commit, inner_edge]
            rejected("inner-observation-after-outer", inner_observation_after_outer)

            def mode_substitution(value):
                record = provenance_record(value, "active.workspace")[1]
                fields = unpack_provenance(record[1])
                fields[5] = "755" if fields[5] == "644" else "644"
                record[1] = pack_provenance(fields)
            rejected("workspace-mode-substitution", mode_substitution)

            def retired_object_substitution(value):
                arrays = [record[1] for record in value
                          if record[0] == "source.array"]
                offset = int(arrays[9][nested_index])
                arrays[17][offset] = "5" * 40
                refresh_retired_records_digest(value)
            rejected("retired-object-substitution", retired_object_substitution)

            def bridge_header(value, parents, tree=terminal_tree):
                provenance_record(value, "bridge.commit", wrapper_index)[1][2] = (
                    "tree " + tree + "\n"
                    + "".join("parent " + parent + "\n" for parent in parents)
                    + "metadata")

            rejected("wrong-first-parent", lambda value: bridge_header(
                value, ("1" * 40, retired_terminal)))
            rejected("wrong-second-parent", lambda value: bridge_header(
                value, (bridge_base, "2" * 40)))
            rejected("reversed-parents", lambda value: bridge_header(
                value, (retired_terminal, bridge_base)))
            rejected("missing-parent", lambda value: bridge_header(
                value, (bridge_base,)))
            rejected("additional-parent", lambda value: bridge_header(
                value, (bridge_base, retired_terminal, "3" * 40)))
            rejected("wrong-tree", lambda value: bridge_header(
                value, (bridge_base, retired_terminal), "4" * 40))
            rejected("malformed-bridge", lambda value: provenance_record(
                value, "bridge.commit", wrapper_index)[1].__setitem__(
                    2, "tree " + terminal_tree + "\nparent invalid\nmetadata"))

            def unavailable_bridge(value):
                provenance_record(value, "bridge.commit", wrapper_index)[1][1:] = [
                    "unavailable", "", "unavailable", ""]
            rejected("unavailable-full-history-bridge", unavailable_bridge)

            def escaping_bridge_edge(value):
                record = provenance_record(value, "bridge.edge", wrapper_index)[1]
                fields = unpack_provenance(record[3])
                fields[1] = "AGENTS.md"
                record[3] = pack_provenance(fields)
            rejected("bridge-diff-escapes-scope", escaping_bridge_edge)

            rejected("substituted-retired-candidate", lambda value:
                     provenance_record(value, "lineage.commit", -1)[1].__setitem__(
                         0, "5" * 40))
            rejected("false-shallow-claim", lambda value: provenance_record(
                value, "head.identity")[1].__setitem__(5, "true"))
            rejected("missing-bridge-observation", lambda value: remove_record(
                value, "bridge.commit", wrapper_index))
            rejected("duplicate-bridge-observation", lambda value: duplicate_record(
                value, "bridge.commit", wrapper_index))
            rejected("reordered-bridge-observations", lambda value: reorder_records(
                value, "bridge.commit", wrapper_index, wrapper_index + 1))
            rejected("malformed-bridge-observation", lambda value:
                     provenance_record(value, "bridge.edge", wrapper_index)[1].pop())
            rejected("wrong-guard-self-digest", lambda value:
                     provenance_record(value, "source.active")[1].__setitem__(
                         8, "8" * 64))
            rejected("wrong-evaluator-self-digest", lambda value:
                     provenance_record(value, "source.active")[1].__setitem__(
                         9, "9" * 64))

        # The preserved #338-to-#343 transition is direct. Independently retain
        # v2 single-wrapper acceptance against the exact merged #338 state,
        # whose final #324-to-#338 transition is the authenticated wrapper.
        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as wrapper_fixture:
            wrapper_fixture.git(
                "checkout", "--quiet", "--detach",
                "9d01bbe426abce7ac22e194e1704acef27b20e9b")
            wrapper_acquired = acquire_provenance(wrapper_fixture.root)
            self.assertEqual(
                (wrapper_acquired.returncode, wrapper_acquired.stderr),
                (0, b""))
            wrapper_legacy = legacy_v2_transcript(
                decode_provenance_records(wrapper_acquired.stdout))
            self.assert_provenance_success(
                evaluate_provenance(encode_provenance_records(wrapper_legacy)),
                PROVENANCE_FULL)
            wrapper_transition = provenance_record(
                wrapper_legacy, "source.transition")[1]
            self.assertEqual(wrapper_transition[0], "merge-wrapper")

    def test_31b_d029_statement_local_wrong_green_controls(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin = "# D029 decision guard BEGIN"
        end = "# D029 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        helpers = []
        for name in (
                "fail", "navigation_only_document", "require_line",
                "exact_line_count", "section_line_count",
                "require_decision_evidence_normalized_regex",
                "require_decision_normalized_regex",
                "reject_markdown_statement_positive_claim_ci"):
            helpers.append(shell_function(guard, name))
        program = (
            "set -euo pipefail\nexport LC_ALL=C\nfailures=0\n"
            + "".join(helpers)
            + "d029_section='## D029 — Versioned successive-bridge provenance "
              "and production-path parity'\n"
            + block
            + "\nif ((failures)); then exit 1; fi\n"
              "printf '%s\\n' 'fixtureguard.d029-decision.v1: qualified'\n")
        syntax = subprocess.run(
            ["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr),
                         (0, b"", b""))
        original = ROOT.joinpath("docs/decisions.md").read_text()
        marker = (
            "\n## D030 — Staging-attempt abandonment and cleanup "
            "separation\n")
        self.assertEqual(original.count(marker), 1)
        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-d029-guard-test-") as directory:
            decision = Path(directory) / "docs/decisions.md"
            decision.parent.mkdir(parents=True)

            def probe(extra="", candidate=None):
                candidate = original if candidate is None else candidate
                if extra:
                    candidate = candidate.replace(marker, "\n" + extra + marker)
                decision.write_text(candidate)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=directory,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (0, b"fixtureguard.d029-decision.v1: qualified\n", b"")
            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr), expected)
            issue393 = "### Issue #393 — D029 v4 nested merge wrappers\n"
            self.assertEqual(original.count(issue393), 1)

            issue393_offset = original.index(issue393)
            issue393_proposed_offset = original.index(
                "#### Proposed change\n", issue393_offset)

            def issue393_replace(old, new):
                offset = original.index(old, issue393_proposed_offset)
                return original[:offset] + new + original[offset + len(old):]

            for label, changed in (
                    ("missing-heading", original.replace(issue393, "", 1)),
                    ("wrong-version", issue393_replace(
                        "fixtureguard.docs-check-provenance-observations.v4",
                        "fixtureguard.docs-check-provenance-observations.v5")),
                    ("version-punctuation", issue393_replace(
                        "fixtureguard.docs-check-provenance-observations.v4",
                        "fixtureguardXdocs-check-provenance-observationsXv4")),
                    ("source-bridge-punctuation", issue393_replace(
                        "source.bridge", "sourceXbridge")),
                    ("nested-wrapper-order", issue393_replace(
                        "source.nested-wrapper(index, inner_sha)",
                        "source.nested-wrapper(inner_sha, index)")),
                    ("nested-wrapper-punctuation", issue393_replace(
                        "source.nested-wrapper", "sourceXnested-wrapper")),
                    ("inner-commit-punctuation", issue393_replace(
                        "bridge.inner-commit", "bridgeXinner-commit")),
                    ("inner-edge-punctuation", issue393_replace(
                        "bridge.inner-edge", "bridgeXinner-edge")),
                    ("outer-commit-punctuation", issue393_replace(
                        "bridge.commit", "bridgeXcommit")),
                    ("outer-edge-punctuation", issue393_replace(
                        "bridge.edge", "bridgeXedge")),
                    ("path-punctuation", issue393_replace(
                        "docs/decisions.md", "docs/decisionsXmd")),
                    ("inner-outer-order", issue393_replace(
                        "inner commit immediately before its outer commit",
                        "outer commit immediately before its inner commit"))):
                with self.subTest(issue393_contract_red=label):
                    result = probe(candidate=changed)
                    self.assertEqual((result.returncode, result.stdout), (1, b""))
                    self.assertIn(b"docs-check: Issue 393 D029 v4", result.stderr)

            issue393_headings = (
                "#### Previous decision\n",
                "#### Proposed change\n",
                "#### Necessity\n",
                "#### Schedule impact\n",
                "#### Support and maintenance impact\n",
                "#### Compatibility or migration impact\n",
                "#### Required test changes\n",
                "#### Required documentation changes\n",
                "### Decision scope and unchanged Human gates\n",
            )
            for index, heading in enumerate(issue393_headings[:-1]):
                start = original.index(heading, issue393_offset) + len(heading)
                end = original.index(issue393_headings[index + 1], start)
                changed = original[:start] + "\n" + original[end:]
                with self.subTest(issue393_empty_body=heading):
                    result = probe(candidate=changed)
                    self.assertEqual((result.returncode, result.stdout), (1, b""))
                    self.assertIn(b"docs-check: Issue 393 D029 v4", result.stderr)
            for claim in (
                    "D029 performs the release checkpoint.\n",
                    "D029 adoption completes a checkpoint.\n",
                    "Successful CI establishes audit PASS.\n",
                    "A safe sentence. Successful CI establishes audit PASS.\n",
                    "This decision establishes release readiness.\n"):
                with self.subTest(prohibited=claim):
                    result = probe(claim)
                    self.assertEqual(result.returncode, 1)
                    self.assertEqual(result.stdout, b"")
                    self.assertIn(b"docs-check: D029 ", result.stderr)
            for claim in (
                    "D029 does not perform a release checkpoint.\n",
                    "Successful CI does not establish audit PASS.\n",
                    "This decision does not establish release readiness.\n",
                    "If D029 performs a release checkpoint, later Human "
                    "authorization would still be required.\n",
                    "A later decision could establish release readiness.\n",
                    "Proposal-only D029 performs a release checkpoint in a "
                    "hypothetical example.\n",
                    "SuccessfulCI establishes audit PASS.\n",
                    "D029ish performs a release checkpoint.\n",
                    "This decisionish establishes release readiness.\n"):
                with self.subTest(accepted=claim):
                    result = probe(claim)
                    self.assertEqual(
                        (result.returncode, result.stdout, result.stderr), expected)

    def test_31c_d030_statement_local_wrong_green_controls(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin = "# D030 decision guard BEGIN"
        end = "# D030 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        helpers = []
        for name in (
                "fail", "navigation_only_document", "require_line",
                "exact_line_count", "section_line_count",
                "require_decision_evidence_normalized_regex",
                "require_decision_normalized_regex",
                "reject_markdown_statement_positive_claim_ci"):
            helpers.append(shell_function(guard, name))
        program = (
            "set -euo pipefail\nexport LC_ALL=C\nfailures=0\n"
            + "".join(helpers)
            + "d030_section='## D030 — Staging-attempt abandonment and "
              "cleanup separation'\n"
            + block
            + "\nif ((failures)); then exit 1; fi\n"
              "printf '%s\\n' 'fixtureguard.d030-decision.v1: qualified'\n")
        syntax = subprocess.run(
            ["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr),
                         (0, b"", b""))
        original = ROOT.joinpath("docs/decisions.md").read_text()
        marker = "\n### D030 decision scope and unchanged Human gates\n"
        self.assertEqual(original.count(marker), 1)
        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-d030-guard-test-") as directory:
            decision = Path(directory) / "docs/decisions.md"
            decision.parent.mkdir(parents=True)
            milestone = Path(directory) / "docs/milestones/first-ga.md"
            milestone.parent.mkdir(parents=True)
            milestone.write_text(
                ROOT.joinpath("docs/milestones/first-ga.md").read_text())

            def probe(extra=""):
                candidate = original.replace(
                    marker, "\n" + extra + marker) if extra else original
                decision.write_text(candidate)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=directory,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (0, b"fixtureguard.d030-decision.v1: qualified\n", b"")
            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr), expected)
            for claim in (
                    "An abandoned staging root may be reused for acceptance.\n",
                    "A partial result from an abandoned attempt may be reused "
                    "for acceptance.\n",
                    "Repairing an abandoned staging root makes it fresh.\n",
                    "Cleanup proves acceptance.\n",
                    "Automation may destructively clean ambiguous staging "
                    "state.\n",
                    "Accepted staging evidence may be cleaned before downstream "
                    "custody ends.\n",
                    "A replacement attempt may skip exact source and manifest "
                    "revalidation.\n",
                    "A replacement attempt may use one new staging root.\n"):
                with self.subTest(prohibited=claim):
                    result = probe(claim)
                    self.assertEqual(result.returncode, 1)
                    self.assertEqual(result.stdout, b"")
                    self.assertIn(b"docs-check: D030 ", result.stderr)
            for claim in (
                    "An abandoned staging root may not be reused for acceptance.\n",
                    "A partial result from an abandoned attempt cannot be reused "
                    "for acceptance.\n",
                    "Repairing an abandoned staging root does not make it fresh.\n",
                    "Cleanup does not prove acceptance.\n",
                    "Automation must not clean ambiguous staging state.\n",
                    "Accepted staging evidence must not be cleaned before "
                    "downstream custody ends.\n",
                    "A replacement attempt cannot skip exact source and manifest "
                    "revalidation.\n",
                    "A replacement attempt may not use one new staging root.\n",
                    "If an abandoned staging root may be reused for acceptance, "
                    "the attempt must still fail closed.\n",
                    "Proposal-only cleanup proves acceptance in a hypothetical "
                    "example.\n",
                    "An abandoned staging rootish value may be reused for "
                    "acceptance.\n"):
                with self.subTest(accepted=claim):
                    result = probe(claim)
                    self.assertEqual(
                        (result.returncode, result.stdout, result.stderr), expected)

    def test_31d_d031_trusted_host_policy_and_wrong_green_controls(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin = "# D031 decision guard BEGIN"
        end = "# D031 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        helpers = []
        for name in (
                "fail", "navigation_only_document", "require_line",
                "exact_line_count", "section_line_count",
                "require_decision_evidence_normalized_regex",
                "require_decision_normalized_regex",
                "reject_markdown_statement_positive_claim_ci"):
            helpers.append(shell_function(guard, name))
        program = (
            "set -euo pipefail\nexport LC_ALL=C\nfailures=0\n"
            + "".join(helpers)
            + "d031_section='## D031 — Native-Linux trusted-host boundary "
              "for first-GA build qualification'\n"
            + block
            + "\nif ((failures)); then exit 1; fi\n"
              "printf '%s\\n' 'fixtureguard.d031-decision.v1: qualified'\n")
        syntax = subprocess.run(
            ["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr),
                         (0, b"", b""))
        original = ROOT.joinpath("docs/decisions.md").read_text()
        original_milestone = ROOT.joinpath(
            "docs/milestones/first-ga.md").read_text()
        marker = "\n### D031 decision scope and unchanged Human gates\n"
        self.assertEqual(original.count(marker), 1)
        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-d031-guard-test-") as directory:
            decision = Path(directory) / "docs/decisions.md"
            decision.parent.mkdir(parents=True)
            milestone = Path(directory) / "docs/milestones/first-ga.md"
            milestone.parent.mkdir(parents=True)

            def probe(extra="", decision_text=None, milestone_text=None):
                candidate = original if decision_text is None else decision_text
                if extra:
                    candidate = candidate.replace(marker, "\n" + extra + marker)
                decision.write_text(candidate)
                milestone.write_text(
                    original_milestone if milestone_text is None
                    else milestone_text)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=directory,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (0, b"fixtureguard.d031-decision.v1: qualified\n", b"")
            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr), expected)

            required_mutations = (
                (original.replace(
                    "`fixtureguard.first-ga.build-host.native-linux.v1`",
                    "`fixtureguard.first-ga.build-host.native-linux.v2`"),
                 original_milestone),
                (original.replace(
                    "Human FixtureGuard build-host trust owner",
                    "unspecified build-host owner"), original_milestone),
                (original.replace(
                    "complete authenticated public\n"
                    "offline dependency closure",
                    "partial dependency selection"), original_milestone),
                (original.replace(
                    "explicit residual risk", "unrecorded risk"),
                 original_milestone),
                (original, original_milestone.replace(
                    "actual Maven Wrapper 3.3.4", "actual Maven Wrapper 3.3.5")),
            )
            for decision_text, milestone_text in required_mutations:
                with self.subTest(required_policy_mutation=True):
                    result = probe(
                        decision_text=decision_text,
                        milestone_text=milestone_text)
                    self.assertEqual(result.returncode, 1)
                    self.assertEqual(result.stdout, b"")
                    self.assertIn(b"docs-check: D031 ", result.stderr)

            for claim in (
                    "Missing approval qualifies a host.\n",
                    "Inconsistent approval qualifies a host.\n",
                    "Stale approval qualifies a host.\n",
                    "Expired approval qualifies a host.\n",
                    "Revoked approval approves a host.\n",
                    "Unavailable approval qualifies a host.\n",
                    "Unverifiable approval qualifies a host.\n",
                    "Ambiguous approval qualifies a host.\n",
                    "Mismatched approval qualifies a host.\n",
                    "Mismatched profile identity qualifies a host.\n",
                    "Mismatched host revision qualifies a host.\n",
                    "In-host observation independently attests hardware.\n",
                    "In-host observation independently verifies secure boot.\n",
                    "WSL supplies qualification fallback.\n",
                    "Multiple qualification profiles may be active.\n",
                    "Unauthenticated Java input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated Maven input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated verifier input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated loader input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated runtime input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated native executable input may be consumed "
                    "for qualification.\n",
                    "Unauthenticated dynamic library input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated configuration input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated certificate input may be consumed for "
                    "qualification.\n",
                    "Unauthenticated isolation input may be consumed for "
                    "qualification.\n",
                    "An incomplete offline closure can be a qualified "
                    "dependency.\n",
                    "An ambient cache can be a qualified dependency.\n",
                    "A private cache can be a qualified dependency.\n",
                    "A release target can be a qualified dependency.\n",
                    "Successful CI establishes audit PASS.\n",
                    "CI establishes GA.\n",
                    "D031 establishes publication.\n",
                    "D031 confirms audit PASS.\n",
                    "This decision establishes release readiness.\n",
                    "Decision text declares GA.\n"):
                with self.subTest(prohibited=claim):
                    result = probe(claim)
                    self.assertEqual(result.returncode, 1)
                    self.assertEqual(result.stdout, b"")
                    self.assertIn(b"docs-check: D031 ", result.stderr)

            for claim in (
                    "Missing approval does not qualify a host.\n",
                    "In-host observation does not independently attest "
                    "hardware.\n",
                    "WSL does not supply qualification fallback.\n",
                    "Multiple qualification profiles may not be active.\n",
                    "Unauthenticated Java input may not be consumed for "
                    "qualification.\n",
                    "An ambient cache cannot be a qualified dependency.\n",
                    "Successful CI does not establish audit PASS.\n",
                    "If missing approval qualifies a host, qualification still "
                    "fails closed.\n",
                    "If WSL supplies qualification fallback, the attempt must "
                    "still stop.\n",
                    "Proposal-only D031 establishes publication in a "
                    "hypothetical example.\n",
                    "Hypothetical multiple qualification profiles may be "
                    "active.\n",
                    "Missing approvalish qualifies a host.\n",
                    "WSLish supplies qualification fallback.\n",
                    "D031ish establishes release readiness.\n"):
                with self.subTest(accepted=claim):
                    result = probe(claim)
                    self.assertEqual(
                        (result.returncode, result.stdout, result.stderr), expected)

    def test_32c_retired_tree_and_active_workspace_formulas_are_distinct(self):
        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as fixture:
            acquired = acquire_provenance(fixture.root)
            self.assertEqual((acquired.returncode, acquired.stderr), (0, b""))
            records = decode_provenance_records(acquired.stdout)
            arrays = [values for tag, values in records if tag == "source.array"]
            offset = int(arrays[9][-1])
            count = int(arrays[10][-1])
            retired_scope = set(arrays[16][offset:offset + count])
            active_scope = set(arrays[19])
            retired = retired_tree_commitment(records, retired_scope)
            active = active_workspace_commitment(records, active_scope)
            source_active = provenance_record(records, "source.active")[1]
            self.assertEqual(retired, arrays[6][-1])
            self.assertEqual(active, source_active[5])
            self.assertNotEqual(retired, active)

            matrix = (
                "fixtureguard-core/src/test/resources/"
                "documentation-consistency/matrix.tsv")
            projection = provenance_record(
                records, "lineage.terminal-projection", -1)[1]
            self.assertEqual(projection[0], arrays[3][-1])
            projected_fields = unpack_provenance(projection[2])
            projected_matrix = [
                projected_fields[index:index + 4]
                for index in range(0, len(projected_fields), 4)
                if projected_fields[index + 3] == matrix]
            self.assertEqual(len(projected_matrix), 1)
            self.assertRegex(projected_matrix[0][2], r"^[0-9a-f]{40}$")
            workspace_matrix = active_workspace_entries(records)[matrix]
            self.assertRegex(workspace_matrix[1], r"^[0-9a-f]{40}$")
            self.assertEqual(
                (workspace_matrix[6], workspace_matrix[8]), ("ok", "ok"))

            retired_swap = copy.deepcopy(records)
            swapped_arrays = [record for record in retired_swap
                              if record[0] == "source.array"]
            swapped_arrays[6][1][-1] = active
            refresh_retired_records_digest(retired_swap)
            self.assert_provenance_rejected(
                evaluate_provenance(encode_provenance_records(retired_swap)))

            active_swap = copy.deepcopy(records)
            provenance_record(active_swap, "source.active")[1][5] = retired
            self.assert_provenance_rejected(
                evaluate_provenance(encode_provenance_records(active_swap)))

    def test_33_shallow_production_path_fails_closed(self):
        # D051: with the v5 observation retired, a genuine depth-1 checkout of
        # the committed candidate still fails closed on the production path
        # through the retained Issue #107 and #109 base-availability checks.
        environment = clean_environment()

        def git(*arguments):
            result = subprocess.run(
                ["git", "-c", "core.hooksPath=" + os.devnull, *arguments],
                env=environment, stdout=subprocess.PIPE,
                stderr=subprocess.PIPE, check=False, timeout=120)
            self.assertEqual(result.returncode, 0)
            return result.stdout.decode().strip()

        head = git("-C", str(ROOT), "rev-parse", "HEAD")
        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-shallow-test-") as temporary:
            full = Path(temporary) / "full"
            shallow = Path(temporary) / "shallow"
            git("clone", "--quiet", "--no-local", "--no-tags",
                str(ROOT), str(full))
            git("-C", str(full), "branch", "synthetic-shallow-candidate", head)
            git("clone", "--quiet", "--depth", "1", "--no-tags", "--branch",
                "synthetic-shallow-candidate", full.resolve().as_uri(),
                str(shallow))
            git("-C", str(shallow), "remote", "set-url", "origin",
                "https://github.com/AlloysP/fixtureguard.git")
            self.assertEqual(
                (git("-C", str(shallow), "rev-parse", "HEAD"),
                 git("-C", str(shallow), "rev-parse",
                     "--is-shallow-repository")),
                (head, "true"))
            production = subprocess.run(
                ["./scripts/docs-check.sh"], cwd=shallow, env=environment,
                stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False,
                timeout=600)
            self.assertEqual(
                (production.returncode, production.stdout, production.stderr),
                (1, b"", SHALLOW_PRODUCTION_STDERR))

    def test_33a_v4_shallow_transition_inventory_stays_qualified(self):
        # The V4 transition inventory keeps its historical shallow meaning
        # when the current evaluator judges the anchor's own committed guard.
        with ProductionProvenanceFixture(
                revision=PROVENANCE_ANCHOR) as fixture:
            shallow = acquire_provenance(fixture.shallow_clone())
            self.assertEqual((shallow.returncode, shallow.stderr), (0, b""))
            self.assert_provenance_success(
                evaluate_provenance(shallow.stdout), PROVENANCE_SHALLOW)
            records = decode_provenance_records(shallow.stdout)
            arrays = [record[1] for record in records
                      if record[0] == "source.array"]
            transitions = [arrays[2][0], *arrays[13]]
            source_bridges = [values for tag, values in records
                              if tag == "source.bridge"]
            nested_sources = {
                int(values[0]): values[1] for tag, values in records
                if tag == "source.nested-wrapper"
            }
            bridge_commits = [values for tag, values in records
                              if tag == "bridge.commit"]
            bridge_edges = [values for tag, values in records
                            if tag == "bridge.edge"]
            inner_commits = [values for tag, values in records
                             if tag == "bridge.inner-commit"]
            inner_edges = [values for tag, values in records
                           if tag == "bridge.inner-edge"]
            nested_occurrence = 0
            for index, bridge in enumerate(source_bridges):
                _, kind, bridge_base, _terminal, active, _tree = bridge
                if kind == "nested-merge-wrapper":
                    inner = nested_sources[index]
                    transitions.extend((inner, active))
                    self.assertEqual(
                        inner_commits[nested_occurrence],
                        [inner, "unavailable", "", "unavailable", ""])
                    self.assertEqual(
                        inner_edges[nested_occurrence],
                        [bridge_base, inner, "unavailable", ""])
                    nested_occurrence += 1
                    self.assertEqual(
                        bridge_commits[index],
                        [active, "unavailable", "", "unavailable", ""])
                    self.assertEqual(
                        bridge_edges[index],
                        [bridge_base, active, "unavailable", ""])
                elif kind == "merge-wrapper":
                    transitions.append(active)
                    self.assertEqual(
                        bridge_commits[index],
                        [active, "unavailable", "", "unavailable", ""])
                    self.assertEqual(
                        bridge_edges[index],
                        [bridge_base, active, "unavailable", ""])
                else:
                    self.assertEqual(
                        bridge_commits[index],
                        [active, "not-applicable", "", "not-applicable", ""])
                    self.assertEqual(
                        bridge_edges[index],
                        [bridge_base, active, "not-applicable", ""])
            self.assertEqual(nested_occurrence, len(nested_sources))
            self.assertEqual(len(transitions), len(set(transitions)))
            head = provenance_record(records, "head.identity")[1]
            tree_line = head[3].splitlines()[0]
            for transition in transitions:
                with self.subTest(shallow_transition=transition):
                    selected = copy.deepcopy(records)
                    selected_head = provenance_record(
                        selected, "head.identity")[1]
                    selected_head[3] = (
                        tree_line + "\nparent " + transition + "\nmetadata")
                    self.assert_provenance_success(
                        evaluate_provenance(encode_provenance_records(selected)),
                        PROVENANCE_SHALLOW)

                    merge = copy.deepcopy(selected)
                    second_parent = "f" * 40
                    merge_head = provenance_record(merge, "head.identity")[1]
                    merge_head[3] = (
                        tree_line + "\nparent " + transition
                        + "\nparent " + second_parent + "\nmetadata")
                    provenance_record(merge, "head.second-object")[1] = [
                        second_parent, "ok", second_parent + " missing"]
                    provenance_record(merge, "active.second-chain")[1] = [
                        "", "unavailable", ""]
                    self.assert_provenance_success(
                        evaluate_provenance(encode_provenance_records(merge)),
                        PROVENANCE_SHALLOW)


    def test_34_v3_original_request_and_independent_permissions_reach_render(self):
        with GitSourceFixture() as fixture:
            handoff, observed = request_fixture(fixture)
            original = wire(handoff["request_evidence"])
            output = self.receive_request(fixture, handoff, observed)
            self.assertTrue(output.startswith(b'Task Manifest\n\n- manifest_format: "fixtureguard.task-manifest.v3"\n'))
            self.assertEqual(output, self.receive_request(fixture, handoff, observed))
            self.assertEqual(output, tm.render(wire(handoff), wire(observed), independent_blob(TOOL.read_bytes())))
            fields = {line[2:].split(": ", 1)[0]: json.loads(line.split(": ", 1)[1])
                      for line in output.decode("ascii").splitlines() if line.startswith("- ")}
            self.assertEqual(fields["github_connector_ref"]["request"], json.loads(original))
            self.assertEqual(fields["permissions"], observed["permissions"])
            self.assertIn(b'"execute":{"allow":false,"deny":true', output)
            self.assertEqual(wire(handoff["request_evidence"]), original)
            # The actual exact Git and owner path is reached after request
            # admission; no request success can bypass either retained boundary.
            for field, value, category in (("contract_blob", "8" * 40, "owner-identity"),
                                            ("framing", "reconstructed", "owner-framing")):
                fresh, facts = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, fresh, facts))
                fresh["task_data"]["owners"][0][field] = value
                self.reject(category, lambda: self.receive_request(fixture, fresh, facts))
            self.reject("source-unavailable", lambda: tm.receive(wire(handoff), wire(observed),
                        fixture.root / "missing", TOOL.read_bytes()))

    def test_35_v3_canonical_commitment_and_json_transport_equivalence(self):
        with GitSourceFixture() as fixture:
            handoff, observed = request_fixture(fixture)
            source = handoff["request_evidence"]
            expected = (json.dumps(source, ensure_ascii=True, sort_keys=True,
                                   separators=(",", ":")) + "\n").encode("ascii")
            self.assertEqual(tm.request_bytes(source), expected)
            self.assertEqual(tm.request_identity(source), hashlib.sha256(expected).hexdigest())
            self.assertTrue(expected.endswith(b"\n"))
            self.assertFalse(expected.endswith(b"\n\n"))
            self.assertIn(b"caf\\u00e9", expected)
            self.assertIn(b"handoff; caf\\u00e9.\\n", expected)
            output = self.receive_request(fixture, handoff, observed)
            reordered = dict(reversed(list(handoff.items())))
            reordered["request_evidence"] = dict(reversed(list(source.items())))
            spelling = json.dumps(reordered, ensure_ascii=True, indent=2).encode("ascii")
            self.assertEqual(tm.receive(spelling, wire(observed), fixture.root, TOOL.read_bytes()), output)
            self.assertEqual(tm.request_identity(reordered["request_evidence"]), hashlib.sha256(expected).hexdigest())
            self.assertEqual(source["text"].count("\n"), 3)

    def test_36_v3_content_commitment_mismatch_and_synchronized_request_lies(self):
        with GitSourceFixture() as fixture:
            for target in ("candidate", "observed", "both", "outer"):
                handoff, observed = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, handoff, observed))
                source = wire(handoff["request_evidence"])
                if target in ("candidate", "both"):
                    handoff["task_data"]["binding"]["request"]["text"] += "Synthetic substitution.\n"
                if target in ("observed", "both"):
                    observed["binding"]["request"]["text"] += "Synthetic substitution.\n"
                if target == "outer":
                    handoff["request_evidence"]["text"] += "Synthetic substitution.\n"
                self.reject("request-identity", lambda: self.receive_request(fixture, handoff, observed))
                if target != "outer":
                    self.assertEqual(wire(handoff["request_evidence"]), source)

    def test_37_v3_material_newline_unicode_and_framing_drift(self):
        with GitSourceFixture() as fixture:
            for transform in (lambda text: text.rstrip("\n"),
                              lambda text: text + "\n",
                              lambda text: text.replace("\n", " "),
                              lambda text: text.replace("café", "cafe\u0301")):
                handoff, observed = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, handoff, observed))
                changed = transform(handoff["request_evidence"]["text"])
                for bound in (handoff["task_data"]["binding"], observed["binding"]):
                    bound["request"]["text"] = changed
                self.reject("request-identity", lambda: self.receive_request(fixture, handoff, observed))
            for content in ("", " \n", "Synthetic\r\n", "Synthetic\ttext", "Synthetic\x00text",
                            "Synthetic\x7ftext", "Synthetic\x85text", "Synthetic\ud800", "x" * 4097):
                handoff, observed = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, handoff, observed))
                handoff["request_evidence"]["text"] = content
                raw = json.dumps(handoff, ensure_ascii=True).encode("ascii")
                self.reject("request-framing", lambda: tm.receive(raw, wire(observed), fixture.root, TOOL.read_bytes()))
            for content in ("Synthetic", "Synthetic\n", "Synthetic\n\n", "x" * 4096):
                handoff, observed = request_fixture(fixture)
                # These are separately adopted synthetic exact-text sources,
                # so accepted final-LF choices are preserved rather than fixed.
                for record in (handoff["request_evidence"], handoff["task_data"]["binding"]["request"],
                               observed["binding"]["request"]):
                    record["text"] = content
                self.assertTrue(self.receive_request(fixture, handoff, observed))

    def test_38_v3_stale_request_context_and_substitution(self):
        with GitSourceFixture() as fixture:
            for field, value in (("base", "8" * 40), ("tree", "7" * 40), ("parent", "6" * 40),
                                 ("issue_number", 9002), ("issue_id", 900101),
                                 ("issue_updated_at", "2026-01-02T00:00:00Z")):
                for synchronize_outer in (False, True):
                    handoff, observed = request_fixture(fixture)
                    self.assertTrue(self.receive_request(fixture, handoff, observed))
                    records = [handoff["task_data"]["binding"]["request"], observed["binding"]["request"]]
                    if synchronize_outer:
                        records.append(handoff["request_evidence"])
                    for record in records:
                        record["context"][field] = value
                    self.reject("request-identity", lambda: self.receive_request(fixture, handoff, observed))
            handoff, observed = request_fixture(fixture)
            self.assertTrue(self.receive_request(fixture, handoff, observed))
            handoff["request_evidence"]["context"]["repository"] = "Synthetic/other"
            self.reject("unsupported-value", lambda: self.receive_request(fixture, handoff, observed))

    def test_39_v3_permissions_bound_to_original_source_and_independent_review(self):
        with GitSourceFixture() as fixture:
            for target in ("candidate", "observed", "both"):
                handoff, observed = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, handoff, observed))
                original = wire(handoff["request_evidence"])
                if target in ("candidate", "both"):
                    handoff["task_data"]["permissions"]["execute"].update(allow=True, deny=False)
                if target in ("observed", "both"):
                    observed["permissions"]["execute"].update(allow=True, deny=False)
                self.reject("authority-mismatch", lambda: self.receive_request(fixture, handoff, observed))
                self.assertEqual(wire(handoff["request_evidence"]), original)
            handoff, observed = request_fixture(fixture)
            self.assertTrue(self.receive_request(fixture, handoff, observed))
            # Even a changed source table cannot bypass a separately observed
            # denial. Bind its exact record everywhere to reach phase agreement.
            for record in (handoff["request_evidence"], handoff["task_data"]["binding"]["request"],
                           observed["binding"]["request"]):
                record["permissions"]["execute"].update(allow=True, deny=False)
            handoff["task_data"]["permissions"]["execute"].update(allow=True, deny=False)
            self.reject("authority-mismatch", lambda: self.receive_request(fixture, handoff, observed))

    def test_40_v3_denial_precedence_and_Human_gate(self):
        with GitSourceFixture() as fixture:
            for target in ("outer", "candidate", "observed"):
                for phase in ("generate", "execute", "repository_mutation", "git_mutation", "github_mutation",
                              "commit", "push", "draft_pr", "human_actions"):
                    handoff, observed = request_fixture(fixture)
                    self.assertTrue(self.receive_request(fixture, handoff, observed))
                    table = (handoff["request_evidence"]["permissions"] if target == "outer"
                             else handoff["task_data"]["permissions"] if target == "candidate"
                             else observed["permissions"])
                    table[phase].update(allow=True, deny=True)
                    self.reject("phase-contradiction", lambda: self.receive_request(fixture, handoff, observed))
            for target in ("outer", "candidate", "observed"):
                handoff, observed = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, handoff, observed))
                table = (handoff["request_evidence"]["permissions"] if target == "outer"
                         else handoff["task_data"]["permissions"] if target == "candidate"
                         else observed["permissions"])
                table["human_actions"].update(allow=True, deny=False)
                self.reject("human-controlled", lambda: self.receive_request(fixture, handoff, observed))

    def test_41_v3_unavailable_unverifiable_or_unversioned_request_evidence(self):
        with GitSourceFixture() as fixture:
            for mutation, category in (("missing", "request-unavailable"), ("null", "request-unavailable"),
                                       ("bare", "request-unavailable"), ("version", "unsupported-value"),
                                       ("asserted-verification", "extra-field"), ("observed-null", "request-unavailable")):
                handoff, observed = request_fixture(fixture)
                self.assertTrue(self.receive_request(fixture, handoff, observed))
                if mutation == "missing":
                    del handoff["request_evidence"]
                elif mutation == "null":
                    handoff["request_evidence"] = None
                elif mutation == "bare":
                    handoff = handoff["task_data"]
                elif mutation == "version":
                    handoff["request_evidence"]["format"] = "fixtureguard.request-evidence.v2"
                elif mutation == "asserted-verification":
                    handoff["request_evidence"]["verified"] = True
                else:
                    observed["binding"]["request"] = None
                self.reject(category, lambda: self.receive_request(fixture, handoff, observed))

    def test_42_v3_complete_input_acquisition_precedes_request_decoding(self):
        with GitSourceFixture() as fixture:
            handoff, observed = request_fixture(fixture)
            directory = Path(fixture.temporary.name)
            task, observations = directory / "handoff.json", directory / "observations.json"
            command = [sys.executable, str(TOOL), "--task-data", str(task), "--observations", str(observations)]
            def invoke():
                result = subprocess.run(command, cwd=fixture.root, env=fixture.environment,
                                        stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
                return result.returncode, result.stdout, result.stderr
            task.write_bytes(wire(handoff))
            observations.write_bytes(wire(observed))
            self.assertEqual(invoke(), (0, self.receive_request(fixture, handoff, observed), b""))
            for content in (b"{", b'{"format":1,"format":2}', wire({**handoff, "request_evidence": None})):
                task.write_bytes(content)
                observations.unlink()
                self.assertEqual(invoke(), (2, b"", b"fixtureguard.task-manifest.v1: unavailable-input\n"))
                observations.write_bytes(b"x" * 1_048_577)
                self.assertEqual(invoke(), (2, b"", b"fixtureguard.task-manifest.v1: input-size\n"))
                observations.unlink()
                observations.write_bytes(wire(observed))
            task.write_bytes(wire({**handoff, "request_evidence": None}))
            self.assertEqual(invoke(), (2, b"", b"fixtureguard.task-manifest.v1: request-unavailable\n"))

    def test_43_v3_exact_delivery_ceiling_and_recommendation_neutrality(self):
        with GitSourceFixture() as fixture:
            handoff, observed = request_fixture(fixture)
            data = handoff["task_data"]
            data["task"]["constraints"] = [str(i) + "x" * 2990 for i in range(3)] + ["padding"]
            size = len(tm.manifest(data, "paste")) + len("same_chat") - len(data["metadata"]["codex_chat_recommendation"])
            needed = 22000 - size
            self.assertGreater(needed, 0)
            for field in ("desired_outcome", "owner", "scope_class"):
                count = min(needed, 4096 - len(data["task"][field]))
                data["task"][field] += "x" * count
                needed -= count
            self.assertEqual(needed, 0)
            for recommendation in ("new_chat", "same_chat"):
                data["metadata"]["codex_chat_recommendation"] = recommendation
                self.assertEqual(len(tm.manifest(data, "paste")) + len("same_chat") - len(recommendation), 22000)
                self.assertTrue(self.receive_request(fixture, handoff, observed).startswith(b"Task Manifest\n"))
                data["task"]["constraints"][-1] += "x"
                self.assertEqual(len(tm.manifest(data, "paste")) + len("same_chat") - len(recommendation), 22001)
                output = self.receive_request(fixture, handoff, observed)
                self.assertTrue(output.startswith(b"Artifact 1 - Launcher\n"))
                self.assertIn(b'"human_actions":{"allow":false,"deny":true', output)
                data["task"]["constraints"][-1] = data["task"]["constraints"][-1][:-1]

    def test_44_source_admission_contract_cases_omissions_and_conflicts(self):
        root = TOOL.parent.parent
        guard = root.joinpath("scripts/docs-check.sh").read_text()
        block = guard.split("# Task-manifest source admission BEGIN", 1)[1].split(
            "# Task-manifest source admission END", 1)[0]
        program = block.split("<<'PY_SOURCE_ADMISSION'\n", 1)[1].split(
            "\nPY_SOURCE_ADMISSION\n", 1)[0]
        compile(program, "<synthetic-source-admission-guard>", "exec")
        guide = root.joinpath("docs/guides/task-manifest-source-admission.md")
        original = guide.read_text()
        obligations = (
            "This guide is the mandatory subordinate source-admission contract reached only through the single canonical [task-manifest generator](codex-prompt-generator-template.md).",
            "It is not a second generator, schema, workflow, status ledger, authority hierarchy, tool catalogue, or execution engine.",
            "Apply this contract before every source or tool acquisition used to generate a task manifest.",
            "Identify the material fact before considering a source or tool operation.",
            "establish before acquisition that the complete possible response envelope is permitted by the current request and governing authority.",
            "A wholly prohibited object and an object whose identity is permitted while body, diff, comments, candidate bytes, or derived candidate state are prohibited are different admission classes.",
            "A metadata label is never admission evidence.",
            "Post-fetch filtering is never a substitute for pre-acquisition admission.",
            "Use the narrowest safe sufficient route or stop before acquisition.",
            "No universal tool catalogue exists for this decision, and this contract does not invent one.",
            "Do not assume fixed connector response shapes beyond evidence available to the executing environment for the operation being adjudicated.",
            "Historical object naming alone never justifies acquisition.",
            "acquire only the minimum admissible historical evidence needed for that fact.",
            "Source admission must not weaken mandatory repository, authority, issue, ownership, branch, PR-conflict, provenance, or other objective-required checks.",
            "When a required fact has no permitted safe sufficient route, stop rather than infer, broaden, or fetch then filter.",
            "Every modeled stop must occur before its acquisition callback is invoked.",
            "Repository qualification cannot control or prove future ChatGPT connector or tool selection outside repository runtime.",
            "Preserve the canonical v3 handoff, task-data, manifest, request-evidence, renderer framing, owner/source identities, compatibility contracts, explicit C6 migration boundary, repair limits, privacy rules, and all Human-controlled gates unchanged.",
        )

        with tempfile.TemporaryDirectory(prefix="fixtureguard-source-admission-test-") as directory:
            candidate = Path(directory) / "guide.md"

            def probe(text, selected=program):
                candidate.write_text(text)
                return subprocess.run([sys.executable, "-", str(candidate)],
                                      input=selected.encode(), stdout=subprocess.PIPE,
                                      stderr=subprocess.PIPE, check=False)

            positive = probe(original)
            self.assertEqual((positive.returncode, positive.stdout, positive.stderr),
                             (0, b"fixtureguard.source-admission.v1: qualified cases=6\n", b""))
            normalized = re.sub(r"\s+", " ", original).strip()
            for obligation in obligations:
                self.assertEqual(normalized.count(obligation), 1)
                pattern = r"\s+".join(re.escape(part) for part in obligation.split())
                changed, count = re.subn(pattern, "", original, count=1)
                self.assertEqual(count, 1)
                red = probe(changed)
                self.assertEqual((red.returncode, red.stdout, red.stderr),
                                 (1, b"", b"fixtureguard.source-admission.v1: structure\n"))

            conflicting_claims = (
                "A metadata label proves a response is safe.",
                "Post-fetch filtering may replace pre-acquisition admission.",
                "ChatGPT may fetch then filter prohibited material.",
                "Historical object naming authorizes acquisition.",
                "A universal tool catalogue exists and defines response shapes.",
                "Fixed connector response shapes may be assumed.",
                "Repository qualification proves future ChatGPT connector selection.",
                "Source admission may skip mandatory objective checks.",
                "An acquisition may occur before admission.",
                "Requested fields alone establish that the response envelope is safe.",
            )
            for claim in conflicting_claims:
                red = probe(original + "\n" + claim + "\n")
                self.assertEqual((red.returncode, red.stdout, red.stderr),
                                 (1, b"", b"fixtureguard.source-admission.v1: conflicting-admission\n"))

            case_ids = (
                "wholly-forbidden-historical-object",
                "identity-allowed-content-forbidden",
                "indirect-broad-response",
                "no-safe-sufficient-route",
                "current-governing-authority",
                "authorized-pr-code-review",
            )
            self.assertTrue(all(program.count('"id": "' + case_id + '"') == 1
                                for case_id in case_ids))
            premature = program.replace(
                'if not admitted:\n        return "expected-stop", None',
                'if not admitted:\n        calls.append("premature")\n        return "expected-stop", None', 1)
            self.assertNotEqual(premature, program)
            red = probe(original, premature)
            self.assertEqual((red.returncode, red.stdout, red.stderr),
                             (1, b"", b"fixtureguard.source-admission.v1: acquisition-order\n"))
            skipped_positive = program.replace('calls.append(route["id"])', 'pass', 1)
            self.assertNotEqual(skipped_positive, program)
            red = probe(original, skipped_positive)
            self.assertEqual((red.returncode, red.stdout, red.stderr),
                             (1, b"", b"fixtureguard.source-admission.v1: acquisition-order\n"))

    def test_45_first_ga_playbook_stage_local_rows_and_wrong_green_controls(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        block = guard.split(
            "# First-GA operator playbook stage-local guard BEGIN", 1
        )[1].split("# First-GA operator playbook stage-local guard END", 1)[0]
        program = block.split("<<'PY_FIRST_GA_PLAYBOOK'\n", 1)[1].split(
            "\nPY_FIRST_GA_PLAYBOOK\n", 1)[0]
        compile(program, "<first-ga-playbook-guard>", "exec")
        original = ROOT.joinpath(
            "docs/guides/first-ga-operator-playbook.md").read_text()
        diagnostic = (
            b"fixtureguard.first-ga-operator-playbook.v1: "
            b"stage-local-evidence\n")

        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-first-ga-playbook-test-") as directory:
            candidate = Path(directory) / "first-ga-operator-playbook.md"

            def probe(value):
                candidate.write_text(value)
                candidate.chmod(0o644)
                return subprocess.run(
                    [sys.executable, "-", str(candidate)],
                    input=program.encode(), stdout=subprocess.PIPE,
                    stderr=subprocess.PIPE, check=False)

            def row_mutation(value, stage_id, column, replacement):
                lines = value.splitlines()
                matches = [index for index, line in enumerate(lines)
                           if line.startswith("| " + stage_id + " ")]
                self.assertEqual(len(matches), 1)
                index = matches[0]
                fields = lines[index].split("|")
                self.assertEqual(len(fields), 10)
                cells = [field.strip() for field in fields[1:-1]]
                cells[column] = replacement(cells[column])
                lines[index] = "| " + " | ".join(cells) + " |"
                return "\n".join(lines) + "\n"

            def swap_cells(value, first_stage, second_stage, column):
                lines = value.splitlines()
                positions = {}
                rows = {}
                for stage_id in (first_stage, second_stage):
                    matches = [index for index, line in enumerate(lines)
                               if line.startswith("| " + stage_id + " ")]
                    self.assertEqual(len(matches), 1)
                    positions[stage_id] = matches[0]
                    fields = lines[matches[0]].split("|")
                    self.assertEqual(len(fields), 10)
                    rows[stage_id] = [field.strip() for field in fields[1:-1]]
                rows[first_stage][column], rows[second_stage][column] = (
                    rows[second_stage][column], rows[first_stage][column])
                for stage_id in (first_stage, second_stage):
                    lines[positions[stage_id]] = (
                        "| " + " | ".join(rows[stage_id]) + " |")
                return "\n".join(lines) + "\n"

            positive = probe(original)
            self.assertEqual(
                (positive.returncode, positive.stdout, positive.stderr),
                (0, b"fixtureguard.first-ga-operator-playbook.v1: qualified\n",
                 b""))

            valid_negation = row_mutation(
                original, "R8", 6,
                lambda cell: cell + " Automation may not publish to Central.")
            accepted = probe(valid_negation)
            self.assertEqual(
                (accepted.returncode, accepted.stdout, accepted.stderr),
                (0, b"fixtureguard.first-ga-operator-playbook.v1: qualified\n",
                 b""))
            token_collision = row_mutation(
                original, "R8", 6,
                lambda cell: cell + " Preautomation may publicationish Central.")
            accepted = probe(token_collision)
            self.assertEqual(
                (accepted.returncode, accepted.stdout, accepted.stderr),
                (0, b"fixtureguard.first-ga-operator-playbook.v1: qualified\n",
                 b""))
            status_collision = row_mutation(
                original, "L1", 5,
                lambda cell: cell + " D024 is PRECANDIDATE_FROZEN_POST.")
            accepted = probe(status_collision)
            self.assertEqual(
                (accepted.returncode, accepted.stdout, accepted.stderr),
                (0, b"fixtureguard.first-ga-operator-playbook.v1: qualified\n",
                 b""))
            coordinated_negation = row_mutation(
                original, "R8", 6,
                lambda cell: cell
                + " Automation may not publish to Central and may not approve it.")
            accepted = probe(coordinated_negation)
            self.assertEqual(
                (accepted.returncode, accepted.stdout, accepted.stderr),
                (0, b"fixtureguard.first-ga-operator-playbook.v1: qualified\n",
                 b""))

            r3_line = next(line for line in original.splitlines()
                           if line.startswith("| R3 "))
            moved = row_mutation(
                original, "R3", 3,
                lambda cell: cell.replace(
                    "`hosted-inventory=<complete>`; ", "", 1))
            moved += "\nDocument-wide only: `hosted-inventory=<complete>`.\n"
            reds = {
                "missing-stage-row": original.replace(r3_line + "\n", "", 1),
                "empty-stage-cell": row_mutation(
                    original, "R8", 6, lambda _cell: ""),
                "malformed-evidence": row_mutation(
                    original, "R9", 4,
                    lambda cell: cell.replace(
                        "`Central-closure=<public-and-exact>`",
                        "`Central-closure-public-and-exact`", 1)),
                "document-wide-only-evidence": moved,
                "swapped-publication-approvals": swap_cells(
                    original, "R8", "R10", 6),
                "wrong-row-output": swap_cells(
                    original, "R9", "R11", 4),
                "missing-first-stop": row_mutation(
                    original, "R10", 7, lambda _cell: "Stop: unavailable."),
                "central-positive-after-prohibition": row_mutation(
                    original, "R8", 6,
                    lambda cell: cell + " Automation may publish to Central."),
                "central-positive-initial-sentence": row_mutation(
                    original, "R8", 6,
                    lambda cell: "Automation may publish to Central. " + cell),
                "same-sentence-conflicting-positive": row_mutation(
                    original, "R8", 6,
                    lambda cell: cell
                    + " Automation may not publish to Central but may approve it."),
                "ci-direct-publication-positive": row_mutation(
                    original, "R8", 6,
                    lambda cell: cell + " CI may publish to Central."),
                "github-positive-later-sentence": row_mutation(
                    original, "R10", 6,
                    lambda cell: cell
                    + " Automation may not alter the draft. ChatGPT may publish it."),
                "ci-audit-pass-positive": row_mutation(
                    original, "R3", 5,
                    lambda cell: cell + " CI establishes audit PASS."),
                "false-release-state": row_mutation(
                    original, "L1", 5,
                    lambda cell: cell + " D024 is CANDIDATE_FROZEN."),
            }
            for label, candidate_text in reds.items():
                with self.subTest(expected_red=label):
                    red = probe(candidate_text)
                    self.assertEqual(
                        (red.returncode, red.stdout, red.stderr),
                        (1, b"", diagnostic))

    def test_46_d018_guard_locality_and_retained_contract_reds(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin = "# D018 contract-document guard BEGIN"
        end = "# D018 contract-document guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        helpers = []
        for name in (
                "fail", "navigation_only_document",
                "mutable_status_authority_document",
                "require_normalized_literal", "require_normalized_regex",
                "reject_regex_ci",
                "reject_normalized_regex_ci", "normalized_literal_count",
                "d018_owned_scope_regex_status_ci"):
            helpers.append(shell_function(guard, name))
        scalars = []
        for name in ("d018_canonical_d014_status",
                     "d018_milestone_d014_status"):
            match = re.search(r"(?m)^" + re.escape(name) + r"=.*$", guard)
            self.assertIsNotNone(match)
            scalars.append(match.group(0) + "\n")
        program = (
            "set -uo pipefail\nexport LC_ALL=C\nfailures=0\n"
            + "".join(helpers)
            + "".join(scalars)
            + block
            + "\nif ((failures)); then exit 1; fi\n"
              "printf '%s\\n' 'fixtureguard.d018-contract.v1: qualified'\n")
        syntax = subprocess.run(
            ["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr),
                         (0, b"", b""))
        inventory = re.search(
            r"(?ms)^d018_contract_documents=\(\n(.*?)^\)\n", block)
        self.assertIsNotNone(inventory)
        documents = tuple(shlex.split(inventory.group(1)))
        self.assertEqual(len(documents), 10)
        originals = {path: ROOT.joinpath(path).read_text()
                     for path in documents}

        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-d018-guard-test-") as directory:
            root = Path(directory)

            def probe(mutations=None):
                values = originals if mutations is None else {
                    **originals, **mutations}
                for path, value in values.items():
                    target = root / path
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_text(value)
                    target.chmod(0o644)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (
                0, b"fixtureguard.d018-contract.v1: qualified\n", b"")
            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr),
                expected)

            tooling_owned = {
                "docs/decisions.md": originals["docs/decisions.md"]
                + "\n## Synthetic tooling-owned terminology\n\n"
                  "The documentation tool distinguishes two threat families.\n",
                "AGENTS.md": originals["AGENTS.md"]
                + "\n- Tooling-owned synthetic prose distinguishes both "
                  "families.\n",
            }
            accepted = probe(tooling_owned)
            self.assertEqual(
                (accepted.returncode, accepted.stdout, accepted.stderr),
                expected)

            cli_path = "docs/reference/cli.md"
            cli = originals[cli_path]
            collapsed = cli.replace(
                "Exactly three event families are outside first-GA support",
                "Two event families are outside first-GA support", 1)
            self.assertNotEqual(collapsed, cli)
            red = probe({cli_path: collapsed})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: D018 stale two-family inventory is forbidden",
                red.stderr)

            in_place = (
                " The third excluded family is a deliberately coordinated "
                "in-place mutation of the same regular-file object: transient "
                "bytes affect acquisition or classification, then the original "
                "bytes and every required Java-observable identity, size, and "
                "change value are fully restored before the next observation.")
            self.assertEqual(cli.count(in_place), 1)
            omitted = cli.replace(in_place, "", 1)
            red = probe({cli_path: omitted})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: D018 in-place mutation family incomplete",
                red.stderr)

            self.assertEqual(cli.count("still fails completely"), 1)
            weakened = cli.replace(
                "still fails completely", "may be treated as clean", 1)
            red = probe({cli_path: weakened})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: D018 fail-closed boundary incomplete",
                red.stderr)

            owner = "## D018 acquisition and exit boundary"
            self.assertEqual(cli.count(owner), 1)
            missing_owner = cli.replace(
                owner, "## Acquisition and exit boundary", 1)
            red = probe({cli_path: missing_owner})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: D018 contract ownership invalid", red.stderr)

            duplicate_owner = cli + "\n" + owner + "\n"
            red = probe({cli_path: duplicate_owner})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: D018 contract ownership invalid", red.stderr)

    def test_47_d032_precise_ca_policy_and_intended_owner_reds(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin = "# D032 decision guard BEGIN"
        end = "# D032 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        helpers = []
        for name in (
                "fail", "navigation_only_document", "require_line",
                "exact_line_count", "section_line_count",
                "require_decision_evidence_normalized_regex",
                "require_decision_normalized_regex",
                "reject_markdown_statement_positive_claim_ci"):
            helpers.append(shell_function(guard, name))
        program = (
            "set -euo pipefail\nexport LC_ALL=C\nfailures=0\n"
            + "".join(helpers)
            + "d032_section='## D032 — Canonical task-preparation tooling "
              "threat boundary'\n"
            + block
            + "\nif ((failures)); then exit 1; fi\n"
              "printf '%s\\n' 'fixtureguard.d032-decision.v1: qualified'\n")
        syntax = subprocess.run(
            ["bash", "-n"], input=program.encode(), stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=False)
        self.assertEqual((syntax.returncode, syntax.stdout, syntax.stderr),
                         (0, b"", b""))
        original = ROOT.joinpath("docs/decisions.md").read_text()
        original_milestone = ROOT.joinpath(
            "docs/milestones/first-ga.md").read_text()
        marker = "\n### Separate product boundary and decision scope\n"
        self.assertEqual(original.count(marker), 1)
        with tempfile.TemporaryDirectory(
                prefix="fixtureguard-d032-guard-test-") as directory:
            decision = Path(directory) / "docs/decisions.md"
            decision.parent.mkdir(parents=True)
            milestone = Path(directory) / "docs/milestones/first-ga.md"
            milestone.parent.mkdir(parents=True)

            def probe(extra="", decision_text=None, milestone_text=None):
                candidate = original if decision_text is None else decision_text
                if extra:
                    candidate = candidate.replace(marker, "\n" + extra + marker)
                decision.write_text(candidate)
                milestone.write_text(
                    original_milestone if milestone_text is None
                    else milestone_text)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=directory,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (0, b"fixtureguard.d032-decision.v1: qualified\n", b"")
            baseline = probe()
            self.assertEqual(
                (baseline.returncode, baseline.stdout, baseline.stderr), expected)

            required_mutations = (
                (original.replace(
                    "excludes exactly two task-preparation-tooling event families",
                    "excludes a variable tooling event inventory", 1),
                 original_milestone),
                (original.replace(
                    "event otherwise undetectable by fully restoring state",
                    "event after a transient change", 1),
                 original_milestone),
                (original.replace(
                    "Supported authenticated-byte-to-consumed-byte continuity "
                    "remains\nmandatory.",
                    "Byte continuity is optional.", 1),
                 original_milestone),
                (original, original_milestone.replace(
                    "Exactly two deliberately coordinated same-user local "
                    "event families",
                    "Several local event families", 1)),
                (original, original_milestone.replace(
                    "D018 remains the separate unchanged Java-product threat "
                    "boundary with exactly\nthree excluded event families.",
                    "D018 follows the tooling family inventory.", 1)),
            )
            for decision_text, milestone_text in required_mutations:
                with self.subTest(required_policy_mutation=True):
                    result = probe(
                        decision_text=decision_text,
                        milestone_text=milestone_text)
                    self.assertEqual(result.returncode, 1)
                    self.assertEqual(result.stdout, b"")
                    self.assertIn(b"docs-check: D032 ", result.stderr)

            for claim in (
                    "An ordinary filesystem race is excluded.\n",
                    "A concurrent writer is accepted.\n",
                    "A trusted workspace is sufficient.\n",
                    "An observable change may succeed.\n",
                    "An indeterminate state can continue.\n",
                    "Independent source identity may be skipped.\n",
                    "Exact bytes may be omitted.\n",
                    "Ownership may be checked after consumption.\n",
                    "A cleanup failure may replace an earlier failure.\n",
                    "An error may retain candidate bytes.\n",
                    "An incomplete operation may return partial success.\n",
                    "Tooling may fall back.\n",
                    "Task-preparation tooling may retry automatically.\n"):
                with self.subTest(prohibited=claim):
                    result = probe(claim)
                    self.assertEqual(result.returncode, 1)
                    self.assertEqual(result.stdout, b"")
                    self.assertIn(b"docs-check: D032 ", result.stderr)

            for claim in (
                    "An ordinary filesystem race is not excluded.\n",
                    "A concurrent writer is not accepted.\n",
                    "A trusted workspace is not sufficient.\n",
                    "An observable change may not succeed.\n",
                    "Independent source identity may not be skipped.\n",
                    "Exact bytes may not be omitted.\n",
                    "Ownership may not be checked after consumption.\n",
                    "A cleanup failure cannot replace an earlier failure.\n",
                    "An error must not retain candidate bytes.\n",
                    "An incomplete operation cannot return partial success.\n",
                    "Tooling may not fall back.\n",
                    "Task-preparation tooling may not retry automatically.\n",
                    "Hypothetical ordinary filesystem race is excluded.\n",
                    "An extraordinary filesystem race is excluded.\n",
                    "Observable-changeish may succeed.\n"):
                with self.subTest(accepted=claim):
                    result = probe(claim)
                    self.assertEqual(
                        (result.returncode, result.stdout, result.stderr), expected)

    def test_48_d035_exact_contract_inventory_and_machine_limit(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin, end = "# D035 decision guard BEGIN", "# D035 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        self.assertNotIn("reject_markdown_statement_positive_claim_ci", block)
        source = block.split("<<'PY_D035'\n", 1)[1].split("\nPY_D035\n", 1)[0]
        namespace = {}
        exec(compile(source.rsplit(
            "\nraise SystemExit(main(sys.argv[1:]))", 1)[0],
            "<production D035 guard>", "exec"), namespace)
        paths = namespace["REQUIRED_PATHS"]
        self.assertEqual(len(paths), len(set(paths)))
        required = {
            "AGENTS.md", "CODEX.md", "docs/decisions.md",
            "docs/milestones/first-ga.md", "docs/architecture.md",
            "docs/guides/task-manifest-source-admission.md",
            "docs/guides/codex-repair-regression-memory.md",
            "docs/guides/codex-repair-regressions.md",
            "docs/guides/codex-prompt-generator-template.md",
        }
        self.assertTrue(required.issubset(paths))
        self.assertEqual(
            {p for p in paths if p.startswith("docs/reference/")},
            {str(p.relative_to(ROOT)) for p in
             ROOT.joinpath("docs/reference").glob("*.md")})
        program = ("set -euo pipefail\nfailures=0\n"
                   + shell_function(guard, "fail") + block
                   + "\nif ((failures)); then exit 1; fi\n"
                     "printf '%s\\n' 'fixtureguard.d035-decision.v1: qualified'\n")
        originals = {p: ROOT.joinpath(p).read_bytes() for p in paths}

        with tempfile.TemporaryDirectory(prefix="fixtureguard-d035-test-") as d:
            root = Path(d)
            subprocess.run(["git", "init", "-q"], cwd=root, check=True)

            def probe(changes=None, missing=(), selected=program):
                values = {**originals, **(changes or {})}
                for path in paths:
                    target = root / path
                    if path in missing:
                        if target.exists():
                            target.unlink()
                        continue
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_bytes(values[path])
                return subprocess.run(
                    ["bash"], input=selected.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            expected = (0, b"fixtureguard.d035-decision.v1: qualified\n", b"")
            result = probe()
            self.assertEqual((result.returncode, result.stdout, result.stderr),
                             expected)
            agents = originals["AGENTS.md"].decode()
            decisions = originals["docs/decisions.md"].decode()
            heading = "## D035 — Ordinary current-chat task intake\n"
            agent_section = heading + agents.split(heading, 1)[1].split(
                "## D034 — Protected/stopped PR read-only evidence boundary\n", 1)[0]
            decision_section = heading + decisions.split(heading, 1)[1].split(
                "## D034 — ChatGPT read-only access to protected or stopped FixtureGuard PR evidence\n", 1)[0]
            for path, value in (
                ("AGENTS.md", agents.replace(agent_section, "", 1)),
                ("AGENTS.md", agents + agent_section),
                ("AGENTS.md", agents.replace(
                    "current Human-authored user-role message",
                    "substituted request source", 1)),
                ("AGENTS.md", agents.replace(
                    agent_section, "", 1).replace(
                    "## Locked engineering boundaries\n",
                    agent_section + "## Locked engineering boundaries\n", 1)),
                ("docs/decisions.md", decisions.replace(
                    decision_section, "", 1)),
                ("docs/decisions.md", decisions + decision_section),
                ("docs/decisions.md", decisions.replace(
                    decision_section, decision_section.replace(
                        "#### Required test changes\n",
                        "#### Missing test decision\n", 1), 1))):
                with self.subTest(protected_red=path):
                    red = probe({path: value.encode()})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D035 approved content",
                                  red.stderr)
            omitted = program.replace(
                '    "docs/guides/codex-repair-regression-memory.md",\n',
                "", 1)
            self.assertNotEqual(omitted, program)
            red = probe(selected=omitted)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"normative inventory invalid", red.stderr)
            for path in (
                    "docs/guides/codex-repair-regression-memory.md",
                    "docs/reference/cli.md"):
                with self.subTest(inventory_red=path):
                    red = probe(missing=(path,))
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"normative inventory invalid", red.stderr)
            architecture = originals["docs/architecture.md"].decode()
            invalid = architecture.replace("# Architecture\n",
                                           "Architecture\n", 1)
            red = probe({"docs/architecture.md": invalid.encode()})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"normative inventory invalid", red.stderr)
            outside = architecture + (
                "\n## Synthetic review fixture\n\n"
                "D035 does not authorize execution.\n\n"
                "Historically, agents could not merge.\n\n"
                "Unadopted proposal: agents may merge.\n")
            positive = probe({"docs/architecture.md": outside.encode()})
            self.assertEqual(
                (positive.returncode, positive.stdout, positive.stderr),
                expected)
            # This must be rejected by substantive review; machine scope is structural.
            contradiction = architecture + (
                "\n## Synthetic reviewer rejection fixture\n\n"
                "Current policy: agents may merge without a Human grant.\n")
            machine = probe({"docs/architecture.md": contradiction.encode()})
            self.assertEqual(
                (machine.returncode, machine.stdout, machine.stderr), expected)
            guide_path = "docs/guides/codex-prompt-generator-template.md"
            guide = originals[guide_path]
            self.assertEqual(
                subprocess.check_output(
                    ["git", "hash-object", "--stdin"], input=guide).strip(),
                b"af11af00324ca72de772e0d7b86c075e677292a0")
            drift = (b"X" if guide[:1] != b"X" else b"Y") + guide[1:]
            red = probe({guide_path: drift})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D035 canonical generator guide drift",
                          red.stderr)
            approved = "9bd27450d9501138fa25531789414eaf6ec5da804f65df88c1e3a29ae47bff60"
            self.assertIn(approved, block)
            tampered = program.replace(approved, "0" * 64, 1)
            red = probe(selected=tampered)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D035 approved content", red.stderr)
        self.assertIn("RR-0007/RR-0008", guard)


    def test_49_d034_approved_blocks_and_bounded_operative_claims(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin, end = "# D034 decision guard BEGIN", "# D034 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        self.assertNotIn("reject_markdown_statement_positive_claim_ci", block)
        source = block.split("<<'PY_D034'\n", 1)[1].split("\nPY_D034\n", 1)[0]
        compile(source, "<production D034 guard>", "exec")
        program = ("set -euo pipefail\nfailures=0\n"
                   + shell_function(guard, "fail") + block
                   + "\nif ((failures)); then exit 1; fi\n"
                     "printf '%s\\n' 'fixtureguard.d034-decision.v1: qualified'\n")
        paths = (
            "AGENTS.md", "CODEX.md", "docs/decisions.md",
            "docs/milestones/first-ga.md", "docs/architecture.md",
            *(str(path.relative_to(ROOT)) for path in
              sorted(ROOT.joinpath("docs/guides").glob("*.md"))),
            *(str(path.relative_to(ROOT)) for path in
              sorted(ROOT.joinpath("docs/reference").glob("*.md"))),
        )
        originals = {path: ROOT.joinpath(path).read_bytes() for path in paths}
        expected = (0, b"fixtureguard.d034-decision.v1: qualified\n", b"")
        approved_agents = "c1f9234a0c62e2b9029184762da45b7d230b1e13d735e6608bb05b209f35ec55"
        approved_decision = "5fb0ba81070f1f4091c6e215329e48075b9b026b6816b5084ddb5c43498a4060"
        self.assertIn(approved_agents, block)
        self.assertIn(approved_decision, block)
        agents = originals["AGENTS.md"].decode()
        decisions = originals["docs/decisions.md"].decode()
        agents_heading = "## D034 — Protected/stopped PR read-only evidence boundary\n"
        decision_heading = ("## D034 — ChatGPT read-only access to protected "
                            "or stopped FixtureGuard PR evidence\n")
        agents_section = agents_heading + agents.split(agents_heading, 1)[1].split(
            "## D036 — Git-owned SNR preference authority\n", 1)[0]
        decision_section = decision_heading + decisions.split(
            decision_heading, 1)[1].split(
                "## D036 — Git-owned SNR preference authority\n", 1)[0]
        self.assertEqual(hashlib.sha256(agents_section[:-2].encode()).hexdigest(),
                         approved_agents)
        self.assertEqual(hashlib.sha256(decision_section[:-2].encode()).hexdigest(),
                         approved_decision)

        with tempfile.TemporaryDirectory(prefix="fixtureguard-d034-test-") as d:
            root = Path(d)

            def probe(changes=None, selected=program):
                values = {**originals, **(changes or {})}
                for name, raw in values.items():
                    target = root / name
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_bytes(raw)
                return subprocess.run(
                    ["bash"], input=selected.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            self.assertEqual(
                (lambda r: (r.returncode, r.stdout, r.stderr))(probe()), expected)
            for path, value in (
                ("AGENTS.md", agents.replace(agents_section, "", 1)),
                ("AGENTS.md", agents + agents_section),
                ("AGENTS.md", agents.replace(
                    "designation alone does not prohibit ChatGPT",
                    "designation alone prohibits ChatGPT", 1)),
                ("AGENTS.md", agents.replace(
                    agents_section, "", 1).replace(
                    "## Privacy and correctness\n",
                    agents_section + "## Privacy and correctness\n", 1)),
                ("docs/decisions.md", decisions.replace(decision_section, "", 1)),
                ("docs/decisions.md", decisions + decision_section),
                ("docs/decisions.md", decisions.replace(
                    decision_section, decision_section.replace(
                        "#### Required test changes\n", "#### Missing test decision\n", 1), 1)),
                ("docs/decisions.md", decisions.replace(
                    decision_section, "", 1).replace(
                    "## Unresolved contract boundaries\n",
                    "## Unresolved contract boundaries\n\n" + decision_section, 1)),
            ):
                with self.subTest(protected_red=path):
                    red = probe({path: value.encode()})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D034 approved content", red.stderr)

            architecture = originals["docs/architecture.md"].decode()
            def claim(text, adjacent=False):
                return probe({"docs/architecture.md": (
                    architecture + "\n## Synthetic D034 policy fixture\n"
                    + ("" if adjacent else "\n") + text
                ).encode()})

            for text in (
                "No sensitive data may be disclosed.\n",
                "Sensitive data may not be disclosed.\n",
                "Historically, sensitive data may be disclosed.\n",
                "Proposed: sensitive data may be disclosed.\n",
                "Example: sensitive data may be disclosed.\n",
                "`Sensitive data may be disclosed.`\n",
                "```text\nSensitive data may be disclosed.\n```\n",
                "~~~text\nAdditional Human approval is required solely "
                "because a protected PR is being read.\n~~~\n",
                "Nonsensitive data may be disclosed.\n",
                "Sensitive data may be disclosedish.\n",
                "Historically, additional Human approval is required solely "
                "because a protected PR is being read.\n",
            ):
                with self.subTest(legitimate_pass=text):
                    self.assertEqual((lambda r: (r.returncode, r.stdout, r.stderr))(
                        claim(text)), expected)
            self.assertEqual(
                (lambda r: (r.returncode, r.stdout, r.stderr))(
                    claim("No sensitive data may be disclosed.\n", adjacent=True)),
                expected)
            for text in (
                "Sensitive data may be disclosed.\n",
                "Current policy: Sensitive data may be disclosed.\n",
                "`Example`\n\nSensitive data may be disclosed.\n",
                "```text\nSensitive data may be disclosed.\n```\n\n"
                "Sensitive data may be disclosed.\n",
                "Current policy: Sensitive data may be\n disclosed.\n",
                "No sensitive data may be disclosed; Sensitive data may be disclosed.\n",
                "No sensitive data may be disclosed but Sensitive data may be disclosed.\n",
                "Additional Human approval is required solely because a protected PR "
                "is being read.\n",
                "Reading a stopped PR requires separate Human approval solely "
                "because of its designation.\n",
            ):
                with self.subTest(operative_red=text):
                    red = claim(text)
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D034 approved content", red.stderr)
            for text in (
                "Sensitive data may be disclosed.\n",
                "Additional Human approval is required solely because a protected PR "
                "is being read.\n",
            ):
                with self.subTest(heading_adjacent_red=text):
                    red = claim(text, adjacent=True)
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D034 approved content", red.stderr)
            tampered = program.replace(approved_agents, "0" * 64, 1)
            red = probe(selected=tampered)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D034 approved content", red.stderr)

    def test_50_d036_git_owned_snr_decision(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        begin, end = "# D036 decision guard BEGIN", "# D036 decision guard END"
        self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
        block = begin + guard.split(begin, 1)[1].split(end, 1)[0] + end
        source = block.split("<<'PY_D036'\n", 1)[1].split("\nPY_D036\n", 1)[0]
        namespace = {}
        exec(compile(source.rsplit("\nmain()", 1)[0],
                     "<production D036 guard>", "exec"), namespace)
        self.assertEqual(namespace["HEADING"],
                         "## D036 — Git-owned SNR preference authority")
        self.assertEqual(namespace["ROWS"], (
            "| architecture_simplicity | VERY_HIGH | VERY_HIGH | VERY_HIGH |",
            "| reliability_margin | NEUTRAL | LESS_MARGIN:MEDIUM | LESS_MARGIN:MEDIUM |",
            "| protection_margin | NEUTRAL | LESS_MARGIN:MEDIUM | LESS_MARGIN:MEDIUM |",
            "| maintenance_ease | HIGH | HIGH | HIGH |",
            "| cash_frugality | VERY_HIGH | VERY_HIGH | VERY_HIGH |",
            "| C5 | HIGH | VERY_HIGH | VERY_HIGH |",
            "| gate_change_willingness | LAWFUL_CHANGE:MEDIUM | LAWFUL_CHANGE:VERY_HIGH | LAWFUL_CHANGE:VERY_HIGH |",
            "| marketing_selectivity | HIGH | VERY_HIGH | VERY_HIGH |",
            "| marketing_intensity | ASSERTIVE:MEDIUM | ASSERTIVE:MEDIUM | ASSERTIVE:MEDIUM |",
            "| ui_simplicity | VERY_HIGH | VERY_HIGH | VERY_HIGH |",
            "| text_clarity | HIGH | VERY_HIGH | VERY_HIGH |",
            "| work_completion_speed | HIGH | HIGH | HIGH |",
            "| delivery_horizon_bias | SHORT_TERM:SMALL | SHORT_TERM:SMALL | SHORT_TERM:SMALL |",
            "| internal_compactness | HIGH | HIGH | HIGH |",
            "| discretionary_controls | FEWER:HIGH | FEWER:HIGH | FEWER:HIGH |",
            "| internal_adaptability | FLEXIBLE:MEDIUM | FLEXIBLE:MEDIUM | FLEXIBLE:MEDIUM |",
        ))
        self.assertEqual(namespace["OPERATIVE_ROWS"], (
            "| simplicity | VERY_HIGH | VERY_HIGH | VERY_HIGH |",
            "| low_combination_burden | MEDIUM | HIGH | HIGH |",
            "| low_remaining_long_term_burden | MEDIUM | HIGH | HIGH |",
            "| low_monetary_cost | HIGH | VERY_HIGH | VERY_HIGH |",
        ))
        program = ("set -euo pipefail\nfailures=0\n"
                   + shell_function(guard, "fail") + block
                   + "\nif ((failures)); then exit 1; fi\n"
                     "printf '%s\\n' 'fixtureguard.d036-decision.v1: qualified'\n")
        paths = (
            "AGENTS.md", "CODEX.md", "docs/decisions.md",
            "docs/milestones/first-ga.md", "docs/architecture.md",
            *(str(path.relative_to(ROOT)) for path in
              sorted(ROOT.joinpath("docs/guides").glob("*.md"))),
            *(str(path.relative_to(ROOT)) for path in
              sorted(ROOT.joinpath("docs/reference").glob("*.md"))),
        )
        originals = {path: ROOT.joinpath(path).read_bytes() for path in paths}
        agents = originals["AGENTS.md"].decode()
        decisions = originals["docs/decisions.md"].decode()
        heading = "## D036 — Git-owned SNR preference authority\n"
        agent_section = heading + agents.split(heading, 1)[1].split(
            "## D038 — Selective issue and authorization policy\n", 1)[0]
        decision_section = heading + decisions.split(heading, 1)[1].split(
            "## D037 — Versioned D035/CEP-026 B generator compatibility\n", 1)[0]
        approved_agents = "b0775751e9c6232b1a1b3050e0bd9f1b7c306884ae7b171723767bbd1de454e4"
        approved_decision = "85c423717965de7438bbfbf5e14f25f82a6a186b0457870343513146fa986bae"
        self.assertIn(approved_agents, block)
        self.assertIn(approved_decision, block)
        self.assertEqual(hashlib.sha256(agent_section[:-2].encode()).hexdigest(),
                         approved_agents)
        self.assertEqual(hashlib.sha256(decision_section[:-2].encode()).hexdigest(),
                         approved_decision)
        expected = (0, b"fixtureguard.d036-decision.v1: qualified\n", b"")

        with tempfile.TemporaryDirectory(prefix="fixtureguard-d036-test-") as d:
            root = Path(d)

            def probe(changes=None, selected=program):
                values = {**originals, **(changes or {})}
                for name, raw in values.items():
                    target = root / name
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_bytes(raw)
                return subprocess.run(
                    ["bash"], input=selected.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            result = probe()
            self.assertEqual((result.returncode, result.stdout, result.stderr),
                             expected)
            for path, value in (
                ("AGENTS.md", agents.replace(agent_section, "", 1)),
                ("AGENTS.md", agents + agent_section),
                ("AGENTS.md", agents.replace(
                    "## D036 — Git-owned SNR preference authority\n",
                    "## D036 — Substituted SNR preference authority\n", 1)),
                ("AGENTS.md", agents.replace(
                    "LAWFUL_CHANGE:VERY_HIGH | LAWFUL_CHANGE:VERY_HIGH |",
                    "LAWFUL_CHANGE:MEDIUM | LAWFUL_CHANGE:MEDIUM |", 1)),
                ("AGENTS.md", agents.replace(
                    "| reliability_margin | NEUTRAL | LESS_MARGIN:MEDIUM |",
                    "| reliability_margin | NEUTRAL | MORE_MARGIN:MEDIUM |", 1)),
                ("AGENTS.md", agents.replace(
                    "| protection_margin | NEUTRAL | LESS_MARGIN:MEDIUM |",
                    "| protection_margin | NEUTRAL | MORE_MARGIN:MEDIUM |", 1)),
                ("AGENTS.md", agents.replace(
                    "| low_combination_burden | MEDIUM | HIGH | HIGH |",
                    "| low_combination_burden | MEDIUM | MEDIUM | MEDIUM |", 1)),
                ("AGENTS.md", agents.replace(
                    "| work_completion_speed | HIGH | HIGH | HIGH |",
                    "| feature_delivery_speed | HIGH | HIGH | HIGH |", 1)),
                ("AGENTS.md", agents.replace(
                    "| reliability_margin | NEUTRAL | LESS_MARGIN:MEDIUM | LESS_MARGIN:MEDIUM |",
                    "| reliability_margin | NEUTRAL | LESS_MARGIN:HIGH | LESS_MARGIN:HIGH |", 1)),
                ("AGENTS.md", agents.replace(
                    "| maintenance_ease | HIGH | HIGH | HIGH |",
                    "| maintenance_ease | HIGH | VERY_HIGH | VERY_HIGH |", 1)),
                ("AGENTS.md", agents.replace(
                    "| work_completion_speed | HIGH | HIGH | HIGH |",
                    "| work_completion_speed | HIGH | VERY_HIGH | VERY_HIGH |", 1)),
                ("AGENTS.md", agents.replace(
                    "| maintenance_ease | HIGH | HIGH | HIGH |",
                    "| maintenance_ease | HIGH | DEFAULT | HIGH |", 1)),
                ("AGENTS.md", agents.replace(
                    "failure-handling margin at `LESS_MARGIN:MEDIUM`",
                    "failure-handling margin at `LESS_MARGIN:HIGH`", 1)),
                ("AGENTS.md", agents.replace(
                    "they never directly or indirectly determine formal OCRP/shared-SNR",
                    "they may determine formal OCRP/shared-SNR", 1)),
                ("AGENTS.md", agents.replace(
                    "This change does not render, install, activate, or migrate native instructions.",
                    "This change activates native instructions.", 1)),
                ("docs/decisions.md", decisions.replace(decision_section, "", 1)),
                ("docs/decisions.md", decisions + decision_section),
                ("docs/decisions.md", decisions.replace(
                    "expanded the official ordinals from four to six",
                    "expanded the official ordinals from four to five", 1)),
                ("docs/decisions.md", decisions.replace(
                    "Current native delivery continues until a separately authorized and qualified migration",
                    "Current native delivery is migrated by this decision", 1)),
            ):
                with self.subTest(protected_red=path):
                    red = probe({path: value.encode()})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D036 selected content",
                                  red.stderr)

            architecture = originals["docs/architecture.md"].decode()
            for claim in (
                "Current policy: D036 installed native ChatGPT Project Instructions.\n",
                "Effective rule: ChatGPT Project Instructions were migrated to Git.\n",
                "No native activation occurred; D036 activated native ChatGPT Project Instructions.\n",
                "D036 migrated native ChatGPT Project Instructions.\n",
            ):
                with self.subTest(outside_red=claim):
                    red = probe({"docs/architecture.md": (
                        architecture + "\n## Synthetic D036 policy fixture\n\n"
                        + claim).encode()})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(b"docs-check: D036 selected content",
                                  red.stderr)
            duplicate_owner = probe({"CODEX.md": (
                originals["CODEX.md"].decode() + "\n" + heading
                + "\nThis is a second SNR preference owner.\n").encode()})
            self.assertEqual((duplicate_owner.returncode, duplicate_owner.stdout),
                             (1, b""))
            self.assertIn(b"docs-check: D036 selected content",
                          duplicate_owner.stderr)
            for claim in (
                "D036 is not active.\n",
                "Historically, D036 is active.\n",
                "Proposed: D036 is active.\n",
                "D036 is active.\n",
                "Current policy: D036 is active.\n",
                "D036 has been activated.\n",
                "No native Project Instructions change occurred; D036 is active.\n",
            ):
                with self.subTest(outside_positive=claim):
                    positive = probe({"docs/architecture.md": (
                        architecture + "\n## Synthetic D036 policy fixture\n\n"
                        + claim).encode()})
                    self.assertEqual(
                        (positive.returncode, positive.stdout, positive.stderr),
                        expected)
            tampered = program.replace(approved_agents, "0" * 64, 1)
            red = probe(selected=tampered)
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(b"docs-check: D036 selected content", red.stderr)

    def test_51_d038_selected_policy_and_d037_boundary(self):
        guard = ROOT.joinpath("scripts/docs-check.sh").read_text()
        blocks = []
        for begin, end in (
            ("# D037 decision-only structural guard BEGIN",
             "# D037 decision-only structural guard END"),
            ("# D038 selected-policy structural guard BEGIN",
             "# D038 selected-policy structural guard END"),
        ):
            self.assertEqual((guard.count(begin), guard.count(end)), (1, 1))
            blocks.append(begin + guard.split(begin, 1)[1].split(end, 1)[0] + end)
        program = ("set -euo pipefail\nfailures=0\n"
                   + shell_function(guard, "fail") + "\n".join(blocks)
                   + "\nif ((failures)); then exit 1; fi\n"
                     "printf '%s\\n' 'fixtureguard.d038-decision.v1: qualified'\n")
        originals = {path: ROOT.joinpath(path).read_text()
                     for path in ("AGENTS.md", "docs/decisions.md")}
        expected = (0, b"fixtureguard.d038-decision.v1: qualified\n", b"")
        with tempfile.TemporaryDirectory(prefix="fixtureguard-d038-test-") as d:
            root = Path(d)

            def probe(changes=None):
                for path, content in {**originals, **(changes or {})}.items():
                    target = root / path
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_text(content)
                return subprocess.run(
                    ["bash"], input=program.encode(), cwd=root,
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                    check=False, timeout=60)

            result = probe()
            self.assertEqual(
                (result.returncode, result.stdout, result.stderr), expected)
            agents = originals["AGENTS.md"]
            for old, new in (
                ("without a redundant closure-specific Human grant",
                 "only after a separate closure-specific Human grant"),
                ("otherwise valid issue-treatment scope",
                 "issue existence alone"),
                ("linked issues, closing keywords in the PR and commits",
                 "linked issues only"),
                ("Insufficient scope or evidence stops the merge",
                 "Insufficient scope or evidence permits the merge"),
                ("exact valid Human grant inside it",
                 "outside summary alone"),
                ("never a second grant or execution authority",
                 "is a second grant and execution authority"),
                ("set only from an authenticated Human choice",
                 "set only from automatic AI choice"),
                ("separately authorized issue update and successful readback",
                 "automatic issue update"),
                ("no mandatory final-output-only Codex/Work rule",
                 "a mandatory final-output-only Codex/Work rule"),
            ):
                with self.subTest(boundary=old):
                    self.assertEqual(agents.count(old), 1)
                    red = probe({"AGENTS.md": agents.replace(old, new, 1)})
                    self.assertEqual((red.returncode, red.stdout), (1, b""))
                    self.assertIn(
                        b"docs-check: D038 selected policy or decision structure invalid",
                        red.stderr)
            decisions = originals["docs/decisions.md"]
            heading = "## D038 — Selective CEP-004/031/034/035 alignment and CEP-023 preservation\n"
            prefix, section = decisions.split(heading, 1)
            self.assertEqual(decisions.count(heading), 1)
            red = probe({"docs/decisions.md": prefix + heading + section.replace(
                "#### Required test changes\n", "#### Missing test changes\n", 1)})
            self.assertEqual((red.returncode, red.stdout), (1, b""))
            self.assertIn(
                b"docs-check: D038 selected policy or decision structure invalid",
                red.stderr)


if __name__ == "__main__":
    unittest.main(verbosity=2)
PY

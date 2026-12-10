#!/usr/bin/env python3
"""Pure semantic evaluator for docs-check provenance observations."""

import hashlib
import re
import sys


VERSION_V2 = "fixtureguard.docs-check-provenance-observations.v2"
VERSION_V3 = "fixtureguard.docs-check-provenance-observations.v3"
VERSION_V4 = "fixtureguard.docs-check-provenance-observations.v4"
SUCCESS = "fixtureguard.docs-check-provenance.v1 outcome=qualified envelope="
FAILURE = "fixtureguard.docs-check-provenance.v1 error=invalid-observation\n"
LIMIT = 16 * 1024 * 1024
MAX_RECORDS = 200_000
MAX_FIELDS = 1_000_000
SHA1 = re.compile(r"[0-9a-f]{40}")
SHA256 = re.compile(r"[0-9a-f]{64}")
PATH = re.compile(r"[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*")
LINEAGE_ID = re.compile(r"[a-z0-9]+(?:-[a-z0-9]+)*")
TAG = re.compile(r"[a-z][a-z0-9.-]*")
MODE = re.compile(r"[0-7]{6}")
INDEX_MODE = re.compile(r"100(?:644|755)")
HISTORICAL_NAMES = (
    "adopted_objective_state_valid",
    "issue132_adopted_state_valid",
    "issue134_adopted_state_valid",
    "issue137_adopted_state_valid",
    "issue141_adopted_state_valid",
    "issue143_adopted_state_valid",
    "issue147_adopted_state_valid",
    "issue153_locked_base_state_valid",
    "issue153_adopted_state_valid",
    "issue155_adopted_state_valid",
    "issue157_adopted_state_valid",
    "issue159_adopted_state_valid",
    "issue160_adopted_state_valid",
    "issue163_adopted_state_valid",
    "recovery_adopted_state_valid",
    "issue171_adopted_state_valid",
    "issue174_adopted_state_valid",
    "issue176_adopted_state_valid",
    "issue177_adopted_state_valid",
    "issue180_adopted_state_valid",
    "issue170_adopted_state_valid",
    "issue189_adopted_state_valid",
    "issue198_adopted_state_valid",
    "issue202_adopted_state_valid",
    "issue271_adopted_state_valid",
    "issue274_adopted_state_valid",
)
ALLOWED_ORIGINS = {
    "https://github.com/AlloysP/fixtureguard",
    "https://github.com/AlloysP/fixtureguard.git",
    "git@github.com:AlloysP/fixtureguard.git",
}


class InvalidObservation(Exception):
    """Input-independent failure."""


def require(condition):
    if not condition:
        raise InvalidObservation


def integer(value, minimum=0, maximum=MAX_FIELDS):
    require(re.fullmatch(r"(?:0|[1-9][0-9]*)", value) is not None)
    number = int(value)
    require(minimum <= number <= maximum)
    return number


def sha1(value):
    require(SHA1.fullmatch(value) is not None)
    return value


def sha256(value):
    require(SHA256.fullmatch(value) is not None)
    return value


def safe_path(value):
    require(PATH.fullmatch(value) is not None)
    require(all(part not in (".", "..", ".git") for part in value.split("/")))
    return value


def sequence_digest(values):
    digest = hashlib.sha256()
    for value in values:
        digest.update(value.encode("utf-8"))
        digest.update(b"\0")
    return digest.hexdigest()


def decode_safe(encoded):
    try:
        value = encoded.decode("utf-8", "strict")
    except UnicodeError:
        raise InvalidObservation from None
    require(not any((ord(char) < 32 and char not in "\n\t")
                    or 127 <= ord(char) <= 159
                    or 0xD800 <= ord(char) <= 0xDFFF
                    for char in value))
    return value


def decode_hex(value):
    require(len(value) <= LIMIT * 2 and len(value) % 2 == 0)
    require(re.fullmatch(r"[0-9a-f]*", value) is not None)
    return bytes.fromhex(value)


def unpack(value):
    raw = decode_hex(value)
    if not raw:
        return []
    require(raw.endswith(b"\0"))
    return [decode_safe(field) for field in raw[:-1].split(b"\0")]


def object_digest(paths, objects):
    digest = hashlib.sha256()
    for path, object_id in zip(paths, objects):
        digest.update(path.encode("utf-8"))
        digest.update(b"\t")
        digest.update(object_id.encode("ascii"))
        digest.update(b"\0")
    return digest.hexdigest()


def decode_records():
    require(len(sys.argv) == 1)
    raw = sys.stdin.buffer.read(LIMIT + 1)
    require(0 < len(raw) <= LIMIT and raw.endswith(b"\0"))
    parts = raw[:-1].split(b"\0")
    records = []
    offset = 0
    fields_seen = 0
    while offset < len(parts):
        require(len(records) < MAX_RECORDS and offset + 2 <= len(parts))
        try:
            tag = parts[offset].decode("ascii")
            count_text = parts[offset + 1].decode("ascii")
        except UnicodeError:
            raise InvalidObservation from None
        require(TAG.fullmatch(tag) is not None)
        count = integer(count_text, 0, MAX_FIELDS)
        offset += 2
        require(offset + count <= len(parts))
        values = []
        for encoded in parts[offset:offset + count]:
            values.append(decode_safe(encoded))
        fields_seen += count
        require(fields_seen <= MAX_FIELDS)
        records.append((tag, values))
        offset += count
    return records


class Cursor:
    def __init__(self, records):
        self.records = records
        self.offset = 0

    def expect(self, tag, count=None):
        require(self.offset < len(self.records))
        actual_tag, values = self.records[self.offset]
        require(actual_tag == tag and (count is None or len(values) == count))
        self.offset += 1
        return values

    def finish(self):
        require(self.offset == len(self.records))


def parse_header(status, text):
    require(status == "ok")
    lines = text.split("\n")
    require(lines and SHA1.fullmatch(lines[0][5:]) is not None
            and lines[0] == "tree " + lines[0][5:])
    tree = lines[0][5:]
    parents = []
    metadata_started = False
    for line in lines[1:]:
        if line.startswith("tree") and (line == "tree" or line[4:5].isspace()):
            raise InvalidObservation
        if line.startswith("parent") and (line == "parent" or line[6:7].isspace()):
            require(not metadata_started and line.startswith("parent ")
                    and SHA1.fullmatch(line[7:]) is not None)
            parents.append(line[7:])
        else:
            require(line == "metadata")
            metadata_started = True
    require(metadata_started)
    return tree, parents


def parse_object_fields(values):
    require(len(values) == 2 and values[0] == "ok")
    values = unpack(values[1])
    require(len(values) % 3 == 0)
    result = {}
    for offset in range(0, len(values), 3):
        identity, status, response = values[offset:offset + 3]
        sha1(identity)
        require(identity not in result)
        if status == "ok":
            pieces = response.split(" ")
            require(len(pieces) == 2 and pieces[0] == identity
                    and pieces[1] in ("blob", "commit", "missing", "tag", "tree"))
            result[identity] = pieces[1]
        else:
            require(status == "unavailable" and response == "")
            result[identity] = None
    return result


def parse_projection(values, expected_commit=None):
    require(len(values) == 3)
    commit, status, payload = values
    sha1(commit)
    if expected_commit is not None:
        require(commit == expected_commit)
    if status != "ok":
        require(status == "unavailable" and payload == "")
        return None
    values = unpack(payload)
    require(len(values) % 4 == 0)
    entries = []
    seen = set()
    for offset in range(0, len(values), 4):
        mode, kind, object_id, path = values[offset:offset + 4]
        require(MODE.fullmatch(mode) is not None)
        require(kind in ("blob", "commit"))
        require(object_id == "OPAQUE" or SHA1.fullmatch(object_id) is not None)
        require(path and "\n" not in path and "\t" not in path and path not in seen)
        seen.add(path)
        entries.append((mode, kind, object_id, path))
    require([entry[3].encode("utf-8") for entry in entries]
            == sorted(entry[3].encode("utf-8") for entry in entries))
    return entries


def projection_map(entries):
    require(entries is not None)
    return {entry[3]: entry for entry in entries}


def excluded_tree_digest(entries, scope):
    digest = hashlib.sha256()
    for mode, kind, object_id, path in entries:
        if path not in scope:
            projected = ("OPAQUE" if path ==
                         "fixtureguard-core/src/test/resources/"
                         "documentation-consistency/matrix.tsv" else object_id)
            digest.update(f"{mode} {kind} {projected}\t{path}".encode("utf-8"))
            digest.update(b"\0")
    return digest.hexdigest()


def parse_diff(values, expected_parent, expected_commit, scope,
               expected_values=None):
    require(len(values) == 4)
    parent, commit, status, payload = values
    require(parent == expected_parent and commit == expected_commit)
    sha1(parent)
    sha1(commit)
    require(status == "ok")
    values = unpack(payload)
    require(len(values) >= 2 and len(values) % 2 == 0)
    seen = set()
    for offset in range(0, len(values), 2):
        change, path = values[offset:offset + 2]
        require(change in ("A", "M") and path in scope and path not in seen)
        seen.add(path)
    if expected_values is not None:
        require(values == expected_values)


def validate_source(cursor):
    version_values = cursor.expect("version", 1)
    require(version_values[0] in (VERSION_V2, VERSION_V3, VERSION_V4))
    version = version_values[0]
    arrays = [cursor.expect("source.array") for _ in range(21)]
    lineage_ids = arrays[0]
    lineage_count = len(lineage_ids)
    require(1 <= lineage_count <= 64)
    source_columns = (
        lineage_ids,
        *arrays[1:13],
    )
    require(all(len(column) == lineage_count for column in source_columns))
    lineages = []
    for index, values in enumerate(zip(*source_columns)):
        (lineage_id, label, base, terminal, terminal_tree, tree_digest,
         excluded_digest, commit_offset, commit_count, scope_offset, scope_count,
         paths_digest, objects_digest) = values
        require(LINEAGE_ID.fullmatch(lineage_id) is not None and label.strip())
        lineages.append({
            "id": lineage_id, "label": label, "base": sha1(base),
            "terminal": sha1(terminal), "terminal_tree": sha1(terminal_tree),
            "tree_digest": sha256(tree_digest),
            "excluded_digest": sha256(excluded_digest),
            "commit_offset": integer(commit_offset),
            "commit_count": integer(commit_count, 1),
            "scope_offset": integer(scope_offset),
            "scope_count": integer(scope_count, 1),
            "paths_digest": sha256(paths_digest),
            "objects_digest": sha256(objects_digest),
        })
        if version == VERSION_V2:
            require(index == 0 or base == lineages[index - 1]["terminal"])
    commits = [sha1(value) for value in arrays[13]]
    commit_trees = [sha1(value) for value in arrays[14]]
    statuses = arrays[15]
    paths = [safe_path(value) for value in arrays[16]]
    objects = arrays[17]
    require(len(commits) == len(commit_trees)
            and len(statuses) == len(paths) == len(objects))
    for status, object_id in zip(statuses, objects):
        require(status in ("A", "M"))
        require((status == "A" and object_id == "ABSENT")
                or (status == "M" and SHA1.fullmatch(object_id) is not None))
    expected_commit_offset = 0
    expected_scope_offset = 0
    lineage_ids = set()
    commits_seen = set()
    record_values = ["fixtureguard.retired-lineages.v1", str(lineage_count)]
    for lineage in lineages:
        require(lineage["id"] not in lineage_ids)
        lineage_ids.add(lineage["id"])
        require(lineage["commit_offset"] == expected_commit_offset
                and lineage["scope_offset"] == expected_scope_offset)
        commit_end = expected_commit_offset + lineage["commit_count"]
        scope_end = expected_scope_offset + lineage["scope_count"]
        require(commit_end <= len(commits) and scope_end <= len(paths))
        lineage_commits = commits[expected_commit_offset:commit_end]
        lineage_trees = commit_trees[expected_commit_offset:commit_end]
        lineage_paths = paths[expected_scope_offset:scope_end]
        lineage_objects = objects[expected_scope_offset:scope_end]
        require(len(set(lineage_paths)) == len(lineage_paths))
        require(lineage_commits[-1] == lineage["terminal"]
                and lineage_trees[-1] == lineage["terminal_tree"])
        for commit in lineage_commits:
            require(commit not in commits_seen)
            commits_seen.add(commit)
        require(sequence_digest(lineage_paths) == lineage["paths_digest"])
        require(object_digest(lineage_paths, lineage_objects) == lineage["objects_digest"])
        record_values.extend([
            lineage["id"], lineage["label"], lineage["base"], lineage["terminal"],
            lineage["terminal_tree"], lineage["tree_digest"], lineage["excluded_digest"],
            str(lineage["commit_offset"]), str(lineage["commit_count"]),
            str(lineage["scope_offset"]), str(lineage["scope_count"]),
            lineage["paths_digest"], lineage["objects_digest"],
        ])
        lineage["commits"] = lineage_commits
        lineage["trees"] = lineage_trees
        lineage["statuses"] = statuses[expected_scope_offset:scope_end]
        lineage["paths"] = lineage_paths
        lineage["objects"] = lineage_objects
        expected_commit_offset = commit_end
        expected_scope_offset = scope_end
    require(expected_commit_offset == len(commits)
            and expected_scope_offset == len(paths))
    for commit, tree in zip(commits, commit_trees):
        record_values.extend([commit, tree])
    for status, path, object_id in zip(statuses, paths, objects):
        record_values.extend([status, path, object_id])
    records_digest = sha256(cursor.expect("source.records-digest", 1)[0])
    require(sequence_digest(record_values) == records_digest)
    active_values = cursor.expect("source.active", 10)
    active = {
        "label": active_values[0],
        "base": sha1(active_values[1]),
        "paths_digest": sha256(active_values[2]),
        "objects_digest": sha256(active_values[3]),
        "tree_digest": sha256(active_values[4]),
        "excluded_digest": sha256(active_values[5]),
        "minimum": integer(active_values[6], 1, 64),
        "maximum": integer(active_values[7], 1, 64),
        "guard_digest": sha256(active_values[8]),
        "evaluator_digest": sha256(active_values[9]),
    }
    require(active["label"].strip() and active["minimum"] <= active["maximum"])
    added = [safe_path(value) for value in arrays[18]]
    active_paths = [safe_path(value) for value in arrays[19]]
    active_objects = arrays[20]
    require(active_paths and len(active_paths) == len(active_objects)
            and len(set(active_paths)) == len(active_paths)
            and len(set(added)) == len(added) and set(added) <= set(active_paths))
    for path, object_id in zip(active_paths, active_objects):
        require((path in added and object_id == "ABSENT")
                or (path not in added and SHA1.fullmatch(object_id) is not None))
    require(sequence_digest(active_paths) == active["paths_digest"])
    require(object_digest(active_paths, active_objects) == active["objects_digest"])
    active["added"] = set(added)
    active["paths"] = active_paths
    active["objects"] = dict(zip(active_paths, active_objects))
    handoff = sha1(cursor.expect("source.handoff", 1)[0])
    require(lineages[0]["base"] == handoff)
    bridges = []
    if version == VERSION_V2:
        bridge_values = cursor.expect("source.transition", 5)
        bridge_records = [(lineage_count - 1, bridge_values)]
    else:
        bridge_count = integer(cursor.expect("source.bridge-count", 1)[0], 1, 64)
        require(bridge_count == lineage_count)
        bridge_records = []
        for index in range(bridge_count):
            values = cursor.expect("source.bridge", 6)
            require(integer(values[0]) == index)
            bridge_records.append((index, values[1:]))
    for index, bridge_values in bridge_records:
        lineage = lineages[index]
        expected_active = (lineages[index + 1]["base"]
                           if index + 1 < lineage_count else active["base"])
        bridge = {
            "index": index,
            "kind": bridge_values[0],
            "base": sha1(bridge_values[1]),
            "terminal": sha1(bridge_values[2]),
            "active": sha1(bridge_values[3]),
            "tree": sha1(bridge_values[4]),
            "tree_digest": lineage["tree_digest"],
            "paths": set(lineage["paths"]),
            "diff": [field for pair in zip(lineage["statuses"],
                                             lineage["paths"])
                     for field in pair],
        }
        require(bridge["base"] == lineage["base"]
                and bridge["terminal"] == lineage["terminal"]
                and bridge["active"] == expected_active
                and bridge["tree"] == lineage["terminal_tree"])
        if lineage["terminal"] == expected_active:
            require(bridge["kind"] == "direct")
        else:
            allowed = (("merge-wrapper", "nested-merge-wrapper")
                       if version == VERSION_V4 else ("merge-wrapper",))
            require(bridge["kind"] in allowed
                    and len({bridge["base"], bridge["terminal"],
                             bridge["active"]}) == 3)
        bridge["inner"] = None
        bridges.append(bridge)
    if version == VERSION_V4:
        for bridge in bridges:
            if bridge["kind"] != "nested-merge-wrapper":
                continue
            values = cursor.expect("source.nested-wrapper", 2)
            require(integer(values[0]) == bridge["index"])
            inner = sha1(values[1])
            require(len({bridge["base"], bridge["terminal"], inner,
                         bridge["active"]}) == 4)
            bridge["inner"] = inner
    return version, lineages, commits, commit_trees, active, bridges


def validate_repository(cursor, active):
    environment = cursor.expect("repo.environment")
    require(environment == ["observed"])
    origin = cursor.expect("repo.origin", 2)
    origin_text = decode_safe(decode_hex(origin[1]))
    require(origin[0] == "ok" and origin_text.endswith("\n")
            and origin_text[:-1] in ALLOWED_ORIGINS)
    config = cursor.expect("repo.config", 2)
    require(config[0] == "ok")
    config_text = decode_safe(decode_hex(config[1]))
    require(config_text.endswith("\n"))
    for name in config_text[:-1].split("\n"):
        require(name)
        lowered = name.lower()
        require(not (lowered.startswith("extensions.")
                     or lowered.startswith("include.")
                     or lowered.startswith("includeif.")
                     or (lowered.startswith("remote.") and lowered.endswith(".promisor"))
                     or lowered in ("core.sparsecheckout", "core.sparsecheckoutcone",
                                    "index.sparse")))
    expected_path_names = ("alternates", "http-alternates", "grafts", "sparse", "pack")
    for expected_name in expected_path_names:
        name, status, state = cursor.expect("repo.path", 3)
        require(name == expected_name and status == "ok")
        if name == "pack":
            require(state in ("missing", "directory"))
        else:
            require(state == "missing")
    replace = cursor.expect("repo.replace", 2)
    require(replace[0] == "ok" and decode_hex(replace[1]) == b"")
    promisor = cursor.expect("repo.promisor", 1)
    require(promisor == [""])
    flags = cursor.expect("repo.index-flags", 2)
    require(flags[0] == "ok")
    require(all(value.startswith("H ") for value in unpack(flags[1])))
    guard_source = decode_hex(cursor.expect("integrity.guard-source", 1)[0])
    require(guard_source.endswith(b"\n"))
    prefix = b"current_objective_guard_self_digest_expected="
    lines = guard_source.splitlines(keepends=True)
    assignments = [index for index, line in enumerate(lines)
                   if line.startswith(prefix)]
    require(len(assignments) == 1)
    index = assignments[0]
    value = lines[index][len(prefix):-1]
    require(SHA256.fullmatch(value.decode("ascii", "strict")) is not None)
    lines[index] = prefix + b"SELF\n"
    require(hashlib.sha256(b"".join(lines)).hexdigest() == active["guard_digest"])


def parse_head(cursor, active):
    values = cursor.expect("head.identity", 6)
    head_status, head, header_status, header_text, shallow_status, shallow = values
    require(head_status == "ok")
    sha1(head)
    tree, parents = parse_header(header_status, header_text)
    require(shallow_status == "ok" and shallow in ("true", "false"))
    walk_status, walk = cursor.expect("head.walk", 2)
    shallow_file = cursor.expect("head.shallow-file", 3)
    shallow_path_status, shallow_state, shallow_payload = shallow_file
    require(shallow_path_status == "ok")
    shallow_bytes = decode_hex(shallow_payload)
    if shallow_state == "regular":
        require(not shallow_bytes or shallow_bytes.endswith(b"\n"))
        shallow_text = decode_safe(shallow_bytes)
        shallow_lines = shallow_text[:-1].split("\n") if shallow_text else []
    else:
        require(shallow_bytes == b"")
        shallow_lines = []
    tree_digest = cursor.expect("head.tree-digest", 2)
    require(tree_digest == ["ok", active["tree_digest"]])
    second = cursor.expect("head.second-object", 3)
    second_type = None
    if len(parents) == 2:
        require(second[0] == parents[1] and second[1] == "ok")
        pieces = second[2].split(" ")
        require(pieces[0] == parents[1] and len(pieces) == 2)
        second_type = pieces[1]
    else:
        require(second == ["", "not-applicable", ""])
    return {
        "id": head, "tree": tree, "parents": parents, "shallow": shallow,
        "walk_status": walk_status, "walk": walk,
        "shallow_state": shallow_state, "shallow_lines": shallow_lines,
        "second_type": second_type,
    }


def validate_historical(cursor):
    values = cursor.expect("historical")
    require(len(values) == len(HISTORICAL_NAMES) * 2)
    observed_names = tuple(values[0::2])
    require(observed_names == HISTORICAL_NAMES)
    return all(value == "true" for value in values[1::2])


def validate_retired(cursor, lineages, transition_types, tree_types, require_full):
    initial = parse_projection(cursor.expect("history.initial-projection"),
                               lineages[0]["base"])
    if require_full:
        require(initial is not None)
    base_projection = initial
    for index, lineage in enumerate(lineages):
        chain = cursor.expect("lineage.chain")
        require(len(chain) == 3 and integer(chain[0]) == index)
        status = chain[1]
        chain_values = chain[2].splitlines() if chain[2] else []
        if require_full:
            require(status == "ok" and chain_values == lineage["commits"])
            require(transition_types.get(lineage["base"]) == "commit")
        else:
            require(status == "unavailable" and not chain_values)
        expected_parent = lineage["base"]
        for commit_index, (commit, expected_tree) in enumerate(
                zip(lineage["commits"], lineage["trees"])):
            observation = cursor.expect("lineage.commit", 5)
            (header_commit, header_status, header_text,
             digest_status, digest) = observation
            require(header_commit == commit)
            if require_full:
                require(transition_types.get(commit) == "commit"
                        and tree_types.get(expected_tree) == "tree")
                tree, parents = parse_header(header_status, header_text)
                require(parents == [expected_parent] and tree == expected_tree)
                require(digest_status == "ok" and digest == lineage["tree_digest"])
                parse_diff(cursor.expect("lineage.edge"), expected_parent, commit,
                           set(lineage["paths"]))
            else:
                require(header_status == "unavailable" and header_text == "")
                require(digest_status == "unavailable" and digest == "")
                edge = cursor.expect("lineage.edge", 4)
                require(edge == [expected_parent, commit, "unavailable", ""])
            expected_parent = commit
        terminal_projection = parse_projection(
            cursor.expect("lineage.terminal-projection"), lineage["terminal"])
        if require_full:
            require(expected_parent == lineage["terminal"]
                    and base_projection is not None and terminal_projection is not None)
            base_map = projection_map(base_projection)
            terminal_map = projection_map(terminal_projection)
            for status, path, expected_object in zip(
                    lineage["statuses"], lineage["paths"], lineage["objects"]):
                if status == "A":
                    require(path not in base_map)
                else:
                    require(path in base_map and base_map[path][2] == expected_object)
                require(path in terminal_map and terminal_map[path][2] != "OPAQUE")
                require(status != "M" or terminal_map[path][2] != expected_object)
            require(excluded_tree_digest(terminal_projection, set(lineage["paths"]))
                    == lineage["excluded_digest"])
        else:
            require(terminal_projection is None)
        base_projection = terminal_projection
    return base_projection


def validate_retired_bridges(cursor, version, bridges, transition_types,
                             tree_types, require_full):
    commit_tag = "transition.commit" if version == VERSION_V2 else "bridge.commit"
    edge_tag = "transition.edge" if version == VERSION_V2 else "bridge.edge"
    for bridge in bridges:
        if bridge["kind"] == "nested-merge-wrapper":
            inner_commit = cursor.expect("bridge.inner-commit", 5)
            inner_edge = cursor.expect("bridge.inner-edge", 4)
            require(inner_commit[0] == bridge["inner"])
            if require_full:
                require(transition_types.get(bridge["inner"]) == "commit"
                        and tree_types.get(bridge["tree"]) == "tree")
                tree, parents = parse_header(inner_commit[1], inner_commit[2])
                require(tree == bridge["tree"]
                        and parents == [bridge["base"], bridge["terminal"]]
                        and inner_commit[3] == "ok"
                        and inner_commit[4] == bridge["tree_digest"])
                parse_diff(inner_edge, bridge["base"], bridge["inner"],
                           bridge["paths"], bridge["diff"])
            else:
                require(inner_commit[1:] ==
                        ["unavailable", "", "unavailable", ""])
                require(inner_edge == [bridge["base"], bridge["inner"],
                                       "unavailable", ""])
        commit = cursor.expect(commit_tag, 5)
        edge = cursor.expect(edge_tag, 4)
        if bridge["kind"] == "direct":
            require(commit == [bridge["active"], "not-applicable", "",
                           "not-applicable", ""])
            require(edge == [bridge["base"], bridge["active"],
                             "not-applicable", ""])
            continue
        require(commit[0] == bridge["active"])
        if require_full:
            require(transition_types.get(bridge["active"]) == "commit"
                    and tree_types.get(bridge["tree"]) == "tree")
            tree, parents = parse_header(commit[1], commit[2])
            expected_second = (bridge["inner"]
                               if bridge["kind"] == "nested-merge-wrapper"
                               else bridge["terminal"])
            require(tree == bridge["tree"]
                    and parents == [bridge["base"], expected_second]
                    and commit[3] == "ok"
                    and commit[4] == bridge["tree_digest"])
            parse_diff(edge, bridge["base"], bridge["active"],
                       bridge["paths"],
                       bridge["diff"] if bridge["kind"] ==
                       "nested-merge-wrapper" else None)
        else:
            require(commit[1:] == ["unavailable", "", "unavailable", ""])
            require(edge == [bridge["base"], bridge["active"],
                             "unavailable", ""])


def parse_chain_record(values):
    require(len(values) == 3 and values[0] == ""
            and values[1] in ("ok", "unavailable", "not-applicable"))
    status = values[1]
    commits = values[2].splitlines() if values[2] else []
    if status == "ok":
        for commit in commits:
            sha1(commit)
    else:
        require(not commits)
    return status, commits


def validate_edge_sequence(cursor, tag, count):
    edges = []
    for _ in range(count):
        values = cursor.expect(tag)
        require(len(values) >= 4)
        edges.append(values)
    return edges


def validate_active_chain(commits, target, base, observations, edges, scope,
                          minimum, maximum, tree_digest):
    require(minimum <= len(commits) <= maximum and commits[-1] == target)
    require(len(edges) == len(commits))
    expected_parent = base
    for commit, edge in zip(commits, edges):
        require(commit in observations)
        tree, parents, digest = observations[commit]
        require(parents == [expected_parent] and digest == tree_digest)
        parse_diff(edge, expected_parent, commit, scope)
        expected_parent = commit
    require(expected_parent == target)
    return observations[target][0]


def validate_workspace(values, head_projection, active):
    require(len(values) == 2)
    status, payload = values
    require(status == "ok")
    values = unpack(payload)
    require(len(values) % 10 == 0)
    entries = []
    seen = set()
    for offset in range(0, len(values), 10):
        (index_mode, index_object, stage, path, workspace_state, workspace_mode,
         workspace_hash_status, workspace_object,
         content_status, content_line) = values[offset:offset + 10]
        require(INDEX_MODE.fullmatch(index_mode) is not None
                and stage == "0" and path not in seen)
        seen.add(path)
        require(index_object == "OPAQUE" or SHA1.fullmatch(index_object) is not None)
        require(workspace_state == "regular" and workspace_mode in ("644", "755"))
        require(workspace_mode == ("755" if index_mode == "100755" else "644"))
        if index_object == "OPAQUE":
            require(content_status == "not-read" and content_line == ""
                    and workspace_hash_status == "not-read"
                    and workspace_object == "")
        else:
            require(content_status == "ok" and workspace_hash_status == "ok"
                    and workspace_object == index_object)
            require(re.fullmatch(r"[0-9a-f]{64}  .*", content_line) is not None)
            require(content_line[66:] == path)
        entries.append((index_mode, index_object, stage, path, workspace_mode,
                        workspace_hash_status, workspace_object,
                        content_status, content_line))
    head_map = projection_map(head_projection)
    require(set(head_map) == seen)
    for index_mode, index_object, _, path, _, _, _, _, _ in entries:
        head_entry = head_map[path]
        require(head_entry[0] == index_mode and head_entry[1] == "blob"
                and head_entry[2] == index_object)
    evaluator_entries = [entry for entry in entries
                         if entry[3] == "scripts/docs-check-provenance.py"]
    require(len(evaluator_entries) == 1
            and evaluator_entries[0][0] == "100644"
            and evaluator_entries[0][4] == "644"
            and evaluator_entries[0][8].startswith(active["evaluator_digest"] + "  "))
    digest = hashlib.sha256()
    for (index_mode, index_object, stage, path, workspace_mode,
         workspace_hash_status, workspace_object,
         content_status, content_line) in entries:
        if path in active["paths"]:
            continue
        if index_object == "OPAQUE":
            digest.update(f"{index_mode} OPAQUE {stage} {workspace_mode}\t{path}".encode("utf-8"))
            digest.update(b"\0")
        else:
            require(workspace_hash_status == "ok" and workspace_object == index_object
                    and content_status == "ok")
            digest.update(f"{index_mode} {index_object} {stage}\t{workspace_mode}\t{path}".encode("utf-8"))
            digest.update(b"\0")
            digest.update(content_line.encode("utf-8"))
            digest.update(b"\n")
    require(digest.hexdigest() == active["excluded_digest"])


def evaluate(records):
    cursor = Cursor(records)
    version, lineages, commits, commit_trees, active, bridges = validate_source(cursor)
    validate_repository(cursor, active)
    transition_types = parse_object_fields(cursor.expect("objects.transitions"))
    tree_types = parse_object_fields(cursor.expect("objects.trees"))
    expected_transitions = [lineages[0]["base"], *commits]
    for bridge in bridges:
        if bridge["kind"] == "nested-merge-wrapper":
            expected_transitions.extend((bridge["inner"], bridge["active"]))
        elif bridge["kind"] == "merge-wrapper":
            expected_transitions.append(bridge["active"])
    require(len(expected_transitions) == len(set(expected_transitions)))
    require(list(transition_types) == expected_transitions)
    require(list(tree_types) == list(dict.fromkeys(commit_trees)))
    head = parse_head(cursor, active)
    historical_valid = validate_historical(cursor)
    base_type = transition_types.get(active["base"])
    full_possible = head["shallow"] == "false" and base_type == "commit"
    shallow_possible = head["shallow"] == "true" and base_type == "missing"
    base_projection = validate_retired(
        cursor, lineages, transition_types, tree_types, full_possible)
    validate_retired_bridges(
        cursor, version, bridges, transition_types, tree_types, full_possible)
    head_chain_status, head_chain = parse_chain_record(
        cursor.expect("active.head-chain"))
    second_chain_status, second_chain = parse_chain_record(
        cursor.expect("active.second-chain"))
    observations = {
        head["id"]: (head["tree"], head["parents"], active["tree_digest"])
    }
    commit_count = integer(cursor.expect("active.commit-count", 1)[0])
    for _ in range(commit_count):
        commit, header_status, header_text, digest_status, digest = cursor.expect(
            "active.commit", 5)
        sha1(commit)
        require(commit not in observations)
        tree, parents = parse_header(header_status, header_text)
        require(digest_status == "ok" and SHA256.fullmatch(digest) is not None)
        observations[commit] = (tree, parents, digest)
    expected_observations = set(head_chain + second_chain)
    expected_observations.discard(head["id"])
    require(set(observations) == expected_observations | {head["id"]})
    head_edges = validate_edge_sequence(
        cursor, "active.head-edge", len(head_chain))
    second_edges = validate_edge_sequence(
        cursor, "active.second-edge", len(second_chain))
    head_projection = parse_projection(cursor.expect("active.head-projection"), head["id"])
    require(head_projection is not None)
    untracked = cursor.expect("active.untracked", 2)
    require(untracked[0] == "ok" and unpack(untracked[1]) == [])
    workspace = cursor.expect("active.workspace")
    require(cursor.expect("end", 1) == ["complete"])
    cursor.finish()

    head_map = projection_map(head_projection)
    base_map = projection_map(base_projection) if base_projection is not None else {}
    for path in active["paths"]:
        expected_object = active["objects"][path]
        if path in active["added"]:
            if full_possible:
                require(path not in base_map)
        elif full_possible:
            require(path in base_map and base_map[path][2] == expected_object)
        require(path in head_map and head_map[path][2] != "OPAQUE")
        require(path in active["added"] or head_map[path][2] != expected_object)
    validate_workspace(workspace, head_projection, active)

    full = False
    if full_possible:
        require(historical_valid and base_projection is not None)
        require(all(transition_types[value] == "commit" for value in expected_transitions))
        require(all(tree_types[value] == "tree" for value in tree_types))
        require(head_chain_status == "ok")
        direct = False
        if head_chain:
            try:
                validate_active_chain(
                    head_chain, head["id"], active["base"], observations,
                    head_edges, set(active["paths"]), active["minimum"],
                    active["maximum"], active["tree_digest"])
                direct = len(head["parents"]) == 1
            except InvalidObservation:
                direct = False
        wrapper = False
        if (len(head["parents"]) == 2 and head["parents"][0] == active["base"]
                and head["second_type"] == "commit"
                and second_chain_status == "ok" and second_chain):
            candidate = head["parents"][1]
            require(candidate in observations and observations[candidate][0] == head["tree"])
            validate_active_chain(
                second_chain, candidate, active["base"], observations,
                second_edges, set(active["paths"]), active["minimum"],
                active["maximum"], active["tree_digest"])
            wrapper = True
            require(head_chain == [head["id"]])
        if direct:
            require(second_chain_status == "not-applicable" and not second_chain
                    and not second_edges)
        if wrapper:
            require(len(head_edges) == len(head_chain))
            for commit, edge in zip(head_chain, head_edges):
                parse_diff(edge, active["base"], commit, set(active["paths"]))
        require(direct or wrapper)
        full = True
    shallow = False
    if shallow_possible:
        require(all(transition_types[value] == "missing" for value in expected_transitions))
        require(head["walk_status"] == "ok" and head["walk"] == head["id"])
        require(head["shallow_state"] == "regular"
                and head["shallow_lines"] == [head["id"]])
        require(len(head["parents"]) in (1, 2)
                and head["parents"][0] in expected_transitions)
        if len(head["parents"]) == 2:
            require(head["parents"][1] != head["parents"][0]
                    and head["parents"][1] != "0" * 40
                    and head["second_type"] == "missing")
        else:
            require(head["second_type"] is None)
        require(head_chain_status == "unavailable"
                and second_chain_status in ("unavailable", "not-applicable")
                and not head_edges and not second_edges)
        shallow = True
    require(full != shallow)
    return "full" if full else "shallow"


def main():
    try:
        envelope = evaluate(decode_records())
        sys.stdout.write(SUCCESS + envelope + "\n")
        sys.stdout.flush()
        return 0
    except InvalidObservation:
        sys.stderr.write(FAILURE)
        return 1
    except Exception:
        sys.stderr.write(FAILURE)
        return 1


if __name__ == "__main__":
    sys.exit(main())

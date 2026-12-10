#!/usr/bin/env python3

"""Fail-closed structural guard for first-GA archive and tag command sites."""

from __future__ import annotations

import hashlib
import json
import os
import pathlib
import platform
import re
import selectors
import shutil
import stat
import subprocess
import sys
import time
from dataclasses import dataclass, field
from typing import Any, Iterable


SHFMT_VERSION = b"v3.13.1\n"
SHFMT_DIGESTS = {
    "x86_64": "fb096c5d1ac6beabbdbaa2874d025badb03ee07929f0c9ff67563ce8c75398b1",
    "aarch64": "32d92acaa5cd8abb29fc49dac123dc412442d5713967819d8af2c29f1b3857c7",
}
SOURCE_LIMIT = 2 * 1024 * 1024
AST_LIMIT = 67 * 1024 * 1024
PARSER_LIMIT_SECONDS = 10.0
PARSER_BINARY_LIMIT = 16 * 1024 * 1024
PARSER_DIAGNOSTIC_LIMIT = 64 * 1024
AST_CONTAINER_LIMIT = 1_000_000
FIXTURE_COUNT_LIMIT = 1_000

SUCCESS_PREFIX = "fixtureguard.git-command-guard.v1"
FAILURE_LINE = f"{SUCCESS_PREFIX} error=invalid-policy"
HARDENED_PREFIX = (
    "git",
    "--no-replace-objects",
    "-c",
    "core.attributesFile=/dev/null",
)

_ASSIGNMENT_PREFIX = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*=")
_ALLOWED_AST_TYPES = frozenset(
    {
        "ArithmCmd",
        "ArithmExp",
        "BinaryArithm",
        "BinaryCmd",
        "BinaryTest",
        "Block",
        "CallExpr",
        "CaseClause",
        "CmdSubst",
        "CStyleLoop",
        "DblQuoted",
        "DeclClause",
        "File",
        "ForClause",
        "FuncDecl",
        "IfClause",
        "Lit",
        "ParamExp",
        "ParenArithm",
        "ParenTest",
        "ProcSubst",
        "SglQuoted",
        "Subshell",
        "TestClause",
        "UnaryArithm",
        "UnaryTest",
        "WhileClause",
        "Word",
        "WordIter",
    }
)
_UNSUPPORTED_COMMANDS = frozenset(
    {
        ".",
        "alias",
        "builtin",
        "chroot",
        "eval",
        "nice",
        "nohup",
        "setsid",
        "sh",
        "source",
        "stdbuf",
        "sudo",
        "time",
        "timeout",
        "unalias",
        "watch",
    }
)


class GuardFailure(Exception):
    """An intentionally detail-free policy failure."""


@dataclass(frozen=True)
class Site:
    kind: str
    hardened: bool
    call: dict[str, Any]
    in_function: bool


@dataclass
class Inventory:
    total: int = 0
    hardened: int = 0
    weak: int = 0
    archive: int = 0
    tag: int = 0
    sites: list[Site] = field(default_factory=list)

    def add(self, site: Site) -> None:
        self.total += 1
        self.archive += site.kind == "archive"
        self.tag += site.kind == "tag"
        self.hardened += site.hardened
        self.weak += not site.hardened
        self.sites.append(site)

    def merge(self, other: "Inventory") -> None:
        self.total += other.total
        self.hardened += other.hardened
        self.weak += other.weak
        self.archive += other.archive
        self.tag += other.tag
        self.sites.extend(other.sites)

    def values(self) -> tuple[int, int, int, int, int]:
        return self.total, self.hardened, self.weak, self.archive, self.tag

    def render(self) -> str:
        return (
            f"{SUCCESS_PREFIX} total={self.total} hardened={self.hardened} "
            f"weak={self.weak} archive={self.archive} tag={self.tag}"
        )


def _stable_signature(value: os.stat_result) -> tuple[int, ...]:
    return (
        value.st_dev,
        value.st_ino,
        value.st_mode,
        value.st_size,
        value.st_mtime_ns,
        value.st_ctime_ns,
    )


def _read_regular_file(path: pathlib.Path, limit: int) -> bytes:
    absolute = pathlib.Path(os.path.abspath(os.fspath(path)))
    before = os.lstat(absolute)
    if not stat.S_ISREG(before.st_mode) or before.st_size > limit:
        raise GuardFailure
    flags = os.O_RDONLY | getattr(os, "O_CLOEXEC", 0) | getattr(os, "O_NOFOLLOW", 0)
    descriptor = os.open(absolute, flags)
    try:
        opened = os.fstat(descriptor)
        if (
            not stat.S_ISREG(opened.st_mode)
            or _stable_signature(opened) != _stable_signature(before)
            or opened.st_size > limit
        ):
            raise GuardFailure
        chunks: list[bytes] = []
        remaining = limit + 1
        while remaining:
            chunk = os.read(descriptor, min(64 * 1024, remaining))
            if not chunk:
                break
            chunks.append(chunk)
            remaining -= len(chunk)
        data = b"".join(chunks)
        if len(data) > limit or len(data) != opened.st_size:
            raise GuardFailure
        after_open = os.fstat(descriptor)
    finally:
        os.close(descriptor)
    after_path = os.lstat(absolute)
    if (
        _stable_signature(after_open) != _stable_signature(opened)
        or _stable_signature(after_path) != _stable_signature(before)
    ):
        raise GuardFailure
    try:
        data.decode("utf-8", "strict")
    except UnicodeDecodeError as error:
        raise GuardFailure from error
    return data


class ShfmtParser:
    def __init__(self, test_path: pathlib.Path | None = None) -> None:
        if test_path is None:
            selected = shutil.which("shfmt")
            if selected is None or not os.path.isabs(selected):
                raise GuardFailure
            path = pathlib.Path(selected)
            require_release_digest = True
        else:
            path = pathlib.Path(os.path.abspath(os.fspath(test_path)))
            require_release_digest = False

        before = os.lstat(path)
        if (
            not stat.S_ISREG(before.st_mode)
            or before.st_size <= 0
            or before.st_size > PARSER_BINARY_LIMIT
            or before.st_mode & 0o111 == 0
        ):
            raise GuardFailure
        flags = os.O_RDONLY | getattr(os, "O_CLOEXEC", 0) | getattr(os, "O_NOFOLLOW", 0)
        self._descriptor = os.open(path, flags)
        try:
            opened = os.fstat(self._descriptor)
            if (
                not stat.S_ISREG(opened.st_mode)
                or _stable_signature(opened) != _stable_signature(before)
            ):
                raise GuardFailure
            self._signature = _stable_signature(opened)
            digest = hashlib.sha256()
            while True:
                chunk = os.read(self._descriptor, 64 * 1024)
                if not chunk:
                    break
                digest.update(chunk)
            if os.fstat(self._descriptor).st_size != before.st_size:
                raise GuardFailure
            os.lseek(self._descriptor, 0, os.SEEK_SET)
            if require_release_digest:
                machine = platform.machine().lower()
                normalized = {"amd64": "x86_64", "arm64": "aarch64"}.get(machine, machine)
                expected = SHFMT_DIGESTS.get(normalized)
                if expected is None or digest.hexdigest() != expected:
                    raise GuardFailure
            status, output, diagnostic = self._run(
                ("--version",), b"", 64, 1024
            )
            if status != 0 or output != SHFMT_VERSION or diagnostic:
                raise GuardFailure
        except BaseException:
            os.close(self._descriptor)
            raise

    def close(self) -> None:
        descriptor = getattr(self, "_descriptor", -1)
        if descriptor >= 0:
            self._descriptor = -1
            os.close(descriptor)

    def __enter__(self) -> "ShfmtParser":
        return self

    def __exit__(self, *unused: object) -> None:
        self.close()

    def parse(self, source: bytes) -> dict[str, Any]:
        if self._descriptor < 0 or _stable_signature(os.fstat(self._descriptor)) != self._signature:
            raise GuardFailure
        status, output, diagnostic = self._run(
            ("--language-dialect", "bash", "--to-json"),
            source,
            AST_LIMIT,
            PARSER_DIAGNOSTIC_LIMIT,
        )
        if status != 0 or diagnostic:
            raise GuardFailure
        try:
            text = output.decode("utf-8", "strict")
            parsed = json.loads(text)
        except (UnicodeDecodeError, json.JSONDecodeError) as error:
            raise GuardFailure from error
        if not isinstance(parsed, dict):
            raise GuardFailure
        return parsed

    def _run(
        self,
        arguments: tuple[str, ...],
        source: bytes,
        output_limit: int,
        diagnostic_limit: int,
    ) -> tuple[int, bytes, bytes]:
        executable = f"/proc/self/fd/{self._descriptor}"
        process = subprocess.Popen(
            (executable, *arguments),
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            close_fds=True,
            pass_fds=(self._descriptor,),
        )
        if process.stdin is None or process.stdout is None or process.stderr is None:
            process.kill()
            process.wait()
            raise GuardFailure

        selector = selectors.DefaultSelector()
        input_view = memoryview(source)
        input_offset = 0
        output = bytearray()
        diagnostic = bytearray()
        deadline = time.monotonic() + PARSER_LIMIT_SECONDS
        streams = (process.stdin, process.stdout, process.stderr)
        try:
            for stream in streams:
                os.set_blocking(stream.fileno(), False)
            if input_view:
                selector.register(process.stdin, selectors.EVENT_WRITE, "input")
            else:
                process.stdin.close()
            selector.register(process.stdout, selectors.EVENT_READ, "output")
            selector.register(process.stderr, selectors.EVENT_READ, "diagnostic")

            while selector.get_map():
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    raise GuardFailure
                events = selector.select(min(remaining, 0.25))
                if not events:
                    continue
                for key, unused_mask in events:
                    stream = key.fileobj
                    kind = key.data
                    if kind == "input":
                        try:
                            written = os.write(stream.fileno(), input_view[input_offset:])
                        except BlockingIOError:
                            continue
                        except BrokenPipeError:
                            written = 0
                            input_offset = len(input_view)
                        else:
                            input_offset += written
                        if input_offset == len(input_view) or written == 0:
                            selector.unregister(stream)
                            stream.close()
                        continue

                    try:
                        chunk = os.read(stream.fileno(), 64 * 1024)
                    except BlockingIOError:
                        continue
                    if not chunk:
                        selector.unregister(stream)
                        stream.close()
                        continue
                    target = output if kind == "output" else diagnostic
                    limit = output_limit if kind == "output" else diagnostic_limit
                    target.extend(chunk)
                    if len(target) > limit:
                        raise GuardFailure

            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise GuardFailure
            status = process.wait(timeout=remaining)
        except BaseException:
            process.kill()
            process.wait()
            raise
        finally:
            selector.close()
            input_view.release()
            for stream in streams:
                if not stream.closed:
                    stream.close()
        if _stable_signature(os.fstat(self._descriptor)) != self._signature:
            raise GuardFailure
        return status, bytes(output), bytes(diagnostic)


def _static_parts(parts: object) -> str | None:
    if not isinstance(parts, list):
        return None
    value: list[str] = []
    for part in parts:
        if not isinstance(part, dict):
            return None
        part_type = part.get("Type")
        if part_type == "Lit":
            literal = part.get("Value")
            if not isinstance(literal, str):
                return None
            value.append(literal)
        elif part_type == "SglQuoted":
            literal = part.get("Value", "")
            if not isinstance(literal, str):
                return None
            value.append(literal)
        elif part_type == "DblQuoted":
            nested = _static_parts(part.get("Parts", []))
            if nested is None:
                return None
            value.append(nested)
        else:
            return None
    return "".join(value)


def _static_word(word: object) -> str | None:
    if not isinstance(word, dict):
        return None
    return _static_parts(word.get("Parts"))


def _has_unsupported_unquoted_backslash_assembly(word: object) -> bool:
    if not isinstance(word, dict):
        return False
    parts = word.get("Parts")
    if not isinstance(parts, list):
        return False
    return any(
        isinstance(part, dict)
        and part.get("Type") == "Lit"
        and isinstance(part.get("Value"), str)
        and "\\" in part["Value"]
        for part in parts
    )


def _is_quoted_parameter(word: object, name: str, index: str | None = None) -> bool:
    if not isinstance(word, dict):
        return False
    parts = word.get("Parts")
    if not isinstance(parts, list) or len(parts) != 1:
        return False
    quoted = parts[0]
    if not isinstance(quoted, dict) or quoted.get("Type") != "DblQuoted":
        return False
    quoted_parts = quoted.get("Parts")
    if not isinstance(quoted_parts, list) or len(quoted_parts) != 1:
        return False
    expansion = quoted_parts[0]
    if not isinstance(expansion, dict) or expansion.get("Type") != "ParamExp":
        return False
    parameter = expansion.get("Param")
    if not isinstance(parameter, dict) or parameter.get("Value") != name:
        return False
    if any(key in expansion for key in ("Exp", "Repl", "Length", "Excl")):
        return False
    actual_index = expansion.get("Index")
    if index is None:
        return actual_index is None
    return _static_word(actual_index) == index


def _is_single_quoted_literal(word: object, value: str) -> bool:
    if not isinstance(word, dict):
        return False
    parts = word.get("Parts")
    return (
        isinstance(parts, list)
        and len(parts) == 1
        and isinstance(parts[0], dict)
        and parts[0].get("Type") == "SglQuoted"
        and parts[0].get("Value", "") == value
    )


def _validate_ast_schema(
    root: dict[str, Any], allow_empty_file: bool
) -> tuple[dict[str, dict[str, Any]], dict[str, list[dict[str, Any]]]]:
    empty_file = root == {"Type": "File"}
    if empty_file:
        if not allow_empty_file:
            raise GuardFailure
    elif set(root) != {"Type", "Pos", "End", "Stmts"} or root.get("Type") != "File":
        raise GuardFailure
    elif not isinstance(root.get("Stmts"), list):
        raise GuardFailure

    functions: dict[str, dict[str, Any]] = {}
    arrays: dict[str, list[dict[str, Any]]] = {}
    stack: list[object] = [root]
    containers = 0
    while stack:
        value = stack.pop()
        if isinstance(value, list):
            containers += 1
            stack.extend(value)
            continue
        if not isinstance(value, dict):
            continue
        containers += 1
        if containers > AST_CONTAINER_LIMIT:
            raise GuardFailure
        node_type = value.get("Type")
        if node_type is not None:
            if not isinstance(node_type, str) or node_type not in _ALLOWED_AST_TYPES:
                raise GuardFailure
            if node_type == "File" and value is not root:
                raise GuardFailure
            if node_type == "CallExpr":
                arguments = value.get("Args", [])
                assignments = value.get("Assigns", [])
                if not isinstance(arguments, list) or not isinstance(assignments, list):
                    raise GuardFailure
                for assignment in assignments:
                    if not isinstance(assignment, dict):
                        raise GuardFailure
                    name_node = assignment.get("Name")
                    if not isinstance(name_node, dict) or not isinstance(name_node.get("Value"), str):
                        raise GuardFailure
                    name = name_node["Value"]
                    arrays.setdefault(name, []).append(assignment)
            elif node_type == "FuncDecl":
                name_node = value.get("Name")
                if not isinstance(name_node, dict) or not isinstance(name_node.get("Value"), str):
                    raise GuardFailure
                name = name_node["Value"]
                if not name or name in functions or not isinstance(value.get("Body"), dict):
                    raise GuardFailure
                functions[name] = value
            elif node_type == "Lit":
                if not isinstance(value.get("Value"), str):
                    raise GuardFailure
            elif node_type == "SglQuoted":
                if "Value" in value and not isinstance(value["Value"], str):
                    raise GuardFailure
            elif node_type in {"DblQuoted", "Word"}:
                if not isinstance(value.get("Parts", []), list):
                    raise GuardFailure
            elif node_type == "ParamExp":
                parameter = value.get("Param")
                if not isinstance(parameter, dict) or not isinstance(parameter.get("Value"), str):
                    raise GuardFailure
            elif node_type == "BinaryCmd":
                if not isinstance(value.get("Op"), int) or not isinstance(value.get("X"), dict) or not isinstance(value.get("Y"), dict):
                    raise GuardFailure
        stack.extend(value.values())
    return functions, arrays


def _word_has_assignment_prefix(word: object) -> bool:
    if not isinstance(word, dict):
        return False
    pending: list[object] = list(word.get("Parts", [])) if isinstance(word.get("Parts"), list) else []
    prefix: list[str] = []
    saw_dynamic = False
    while pending:
        part = pending.pop(0)
        if not isinstance(part, dict):
            return False
        node_type = part.get("Type")
        if node_type in {"Lit", "SglQuoted"}:
            literal = part.get("Value", "")
            if not isinstance(literal, str):
                return False
            if not saw_dynamic:
                prefix.append(literal)
        elif node_type == "DblQuoted":
            nested = part.get("Parts", [])
            if not isinstance(nested, list):
                return False
            pending[0:0] = nested
        elif node_type == "ParamExp":
            saw_dynamic = True
        else:
            return False
    return _ASSIGNMENT_PREFIX.match("".join(prefix)) is not None


def _validate_environment_array(assignments: list[dict[str, Any]]) -> None:
    base_count = 0
    element_count = 0
    for assignment in assignments:
        array = assignment.get("Array")
        if not isinstance(array, dict) or not isinstance(array.get("Elems"), list):
            raise GuardFailure
        if not assignment.get("Append", False):
            base_count += 1
        for element in array["Elems"]:
            if not isinstance(element, dict) or not _word_has_assignment_prefix(element.get("Value")):
                raise GuardFailure
            element_count += 1
    if base_count != 1 or element_count == 0:
        raise GuardFailure


class PolicyAnalyzer:
    def __init__(self, role: str) -> None:
        self.role = role
        self.inventory = Inventory()
        self.function_names: set[str] = set()
        self.call_graph: dict[str, set[str]] = {}
        self.environment_calls = 0
        self.docs_c_exception = 0

    def analyze(self, root: dict[str, Any]) -> Inventory:
        functions, arrays = _validate_ast_schema(root, self.role == "fixture")
        self.function_names = set(functions)
        if "git" in self.function_names:
            raise GuardFailure

        stack: list[tuple[object, str | None]] = [(root, None)]
        while stack:
            value, current_function = stack.pop()
            if isinstance(value, list):
                stack.extend((item, current_function) for item in value)
                continue
            if not isinstance(value, dict):
                continue
            node_type = value.get("Type")
            descendant_function = current_function
            if node_type == "FuncDecl":
                descendant_function = value["Name"]["Value"]
                self.call_graph.setdefault(descendant_function, set())
            if node_type == "CallExpr" and value.get("Args"):
                self._analyze_call(value, current_function, arrays)
            stack.extend((item, descendant_function) for item in value.values())

        self._reject_recursive_functions()
        if self.inventory.weak or any(site.in_function for site in self.inventory.sites):
            raise GuardFailure
        if self.role == "candidate":
            if self.environment_calls != 2 or self.docs_c_exception != 0:
                raise GuardFailure
            _validate_candidate_templates(root, self.inventory.sites)
        elif self.role == "docs":
            if self.environment_calls != 0 or self.docs_c_exception != 1:
                raise GuardFailure
            _validate_docs_template(root, self.inventory.sites)
        elif self.role != "fixture":
            raise GuardFailure
        return self.inventory

    def _analyze_call(
        self,
        call: dict[str, Any],
        current_function: str | None,
        arrays: dict[str, list[dict[str, Any]]],
    ) -> None:
        arguments = call["Args"]
        if _has_unsupported_unquoted_backslash_assembly(arguments[0]):
            raise GuardFailure
        head = _static_word(arguments[0])
        if head is None or not head:
            raise GuardFailure
        if current_function is not None and head in self.function_names:
            self.call_graph.setdefault(current_function, set()).add(head)

        if head == "git":
            self._analyze_git(call, current_function is not None)
            return
        if head.endswith("/git") or head == "git.exe" or head.endswith("/git.exe"):
            raise GuardFailure
        if head in _UNSUPPORTED_COMMANDS:
            raise GuardFailure
        if head == "command":
            if len(arguments) != 3 or _static_word(arguments[1]) not in {"-v", "-V"}:
                raise GuardFailure
            return
        if head == "exec":
            if len(arguments) != 1:
                raise GuardFailure
            return
        if head == "env":
            self._validate_env_call(arguments, arrays)
            return
        if head == "bash":
            if (
                self.role != "docs"
                or len(arguments) != 3
                or _static_word(arguments[1]) != "-n"
                or _static_word(arguments[2]) is None
            ):
                raise GuardFailure
            return
        if head == "find":
            static_arguments = [_static_word(word) for word in arguments[1:]]
            if any(value in {"-exec", "-execdir", "-ok", "-okdir"} for value in static_arguments):
                raise GuardFailure
            return
        if head == "xargs":
            static_arguments = [_static_word(word) for word in arguments[1:]]
            if any(value is None for value in static_arguments):
                raise GuardFailure
            if any(value == "git" or (value and value.endswith("/git")) for value in static_arguments):
                raise GuardFailure

    def _validate_env_call(
        self,
        arguments: list[dict[str, Any]],
        arrays: dict[str, list[dict[str, Any]]],
    ) -> None:
        if self.role != "candidate" or len(arguments) < 4 or _static_word(arguments[1]) != "-i":
            raise GuardFailure
        command = _static_word(arguments[3])
        allowed = {
            "clean_environment": "./mvnw",
            "runtime_environment": "java",
        }
        matched_name = next(
            (name for name in allowed if _is_quoted_parameter(arguments[2], name, "@")),
            None,
        )
        if matched_name is None or command != allowed[matched_name]:
            raise GuardFailure
        assignments = arrays.get(matched_name)
        if assignments is None:
            raise GuardFailure
        _validate_environment_array(assignments)
        self.environment_calls += 1

    def _analyze_git(self, call: dict[str, Any], in_function: bool) -> None:
        arguments = call["Args"]
        values = [_static_word(word) for word in arguments]
        backslash_assembly = [
            _has_unsupported_unquoted_backslash_assembly(word) for word in arguments
        ]
        if self.role == "docs" and _is_exact_docs_c_invocation(arguments):
            self.docs_c_exception += 1
            return

        index = 1
        while index < len(arguments):
            if backslash_assembly[index]:
                raise GuardFailure
            token = values[index]
            if token is None:
                raise GuardFailure
            if token == "--no-replace-objects":
                index += 1
                continue
            if token == "-c":
                if (
                    index + 1 >= len(arguments)
                    or values[index + 1] is None
                    or backslash_assembly[index + 1]
                ):
                    raise GuardFailure
                index += 2
                continue
            if token.startswith("-"):
                raise GuardFailure
            break
        if index >= len(arguments) or values[index] is None or values[index] == "":
            raise GuardFailure
        if backslash_assembly[index]:
            raise GuardFailure
        subcommand = values[index]
        if subcommand not in {"archive", "tag"}:
            return
        hardened = tuple(values[:index]) == HARDENED_PREFIX
        self.inventory.add(Site(subcommand, hardened, call, in_function))

    def _reject_recursive_functions(self) -> None:
        pending: set[str] = set()
        complete: set[str] = set()

        def visit(start: str) -> None:
            work: list[tuple[str, bool]] = [(start, False)]
            while work:
                name, leaving = work.pop()
                if leaving:
                    pending.remove(name)
                    complete.add(name)
                    continue
                if name in complete:
                    continue
                if name in pending:
                    raise GuardFailure
                pending.add(name)
                work.append((name, True))
                for target in self.call_graph.get(name, ()):
                    if target in pending:
                        raise GuardFailure
                    if target not in complete:
                        work.append((target, False))

        for function in self.function_names:
            if function not in complete:
                visit(function)


def _is_exact_docs_c_invocation(arguments: list[dict[str, Any]]) -> bool:
    return (
        len(arguments) == 5
        and _static_word(arguments[0]) == "git"
        and _static_word(arguments[1]) == "-C"
        and _is_quoted_parameter(arguments[2], "script_dir")
        and _static_word(arguments[3]) == "rev-parse"
        and _static_word(arguments[4]) == "--show-toplevel"
    )


def _validate_candidate_templates(root: dict[str, Any], sites: list[Site]) -> None:
    if len(sites) != 2 or any(site.kind != "archive" for site in sites):
        raise GuardFailure
    calls = {id(site.call) for site in sites}
    for site in sites:
        arguments = site.call.get("Args", [])
        if (
            len(arguments) != 7
            or tuple(_static_word(word) for word in arguments[:6])
            != (*HARDENED_PREFIX, "archive", "--format=tar")
            or not _is_quoted_parameter(arguments[6], "head_before")
        ):
            raise GuardFailure

    paired = 0
    stack: list[object] = [root]
    while stack:
        value = stack.pop()
        if isinstance(value, list):
            stack.extend(value)
            continue
        if not isinstance(value, dict):
            continue
        if value.get("Type") == "IfClause":
            condition = value.get("Cond")
            if isinstance(condition, list) and len(condition) == 1 and isinstance(condition[0], dict):
                binary = condition[0].get("Cmd")
                if isinstance(binary, dict) and binary.get("Type") == "BinaryCmd" and binary.get("Op") == 12:
                    left = binary.get("X")
                    right = binary.get("Y")
                    if (
                        isinstance(left, dict)
                        and isinstance(right, dict)
                        and left.get("Negated") is True
                        and right.get("Negated") is True
                        and isinstance(left.get("Cmd"), dict)
                        and isinstance(right.get("Cmd"), dict)
                        and {id(left["Cmd"]), id(right["Cmd"])} == calls
                    ):
                        paired += 1
        stack.extend(value.values())
    if paired != 1:
        raise GuardFailure


def _contains_identity(root: object, identity: int) -> bool:
    stack = [root]
    while stack:
        value = stack.pop()
        if id(value) == identity:
            return True
        if isinstance(value, dict):
            stack.extend(value.values())
        elif isinstance(value, list):
            stack.extend(value)
    return False


def _validate_docs_template(root: dict[str, Any], sites: list[Site]) -> None:
    if len(sites) != 1 or sites[0].kind != "tag":
        raise GuardFailure
    call = sites[0].call
    arguments = call.get("Args", [])
    if (
        len(arguments) != 7
        or tuple(_static_word(word) for word in arguments[:6])
        != (*HARDENED_PREFIX, "tag", "--list")
        or not _is_single_quoted_literal(arguments[6], "v1.0.0")
    ):
        raise GuardFailure

    assignments = 0
    stack: list[object] = [root]
    while stack:
        value = stack.pop()
        if isinstance(value, list):
            stack.extend(value)
            continue
        if not isinstance(value, dict):
            continue
        if value.get("Type") == "CallExpr":
            for assignment in value.get("Assigns", []):
                if (
                    isinstance(assignment, dict)
                    and isinstance(assignment.get("Name"), dict)
                    and assignment["Name"].get("Value") == "candidate_release_tag"
                    and _contains_identity(assignment, id(call))
                ):
                    assignments += 1
        stack.extend(value.values())
    if assignments != 1:
        raise GuardFailure


def _fixed_production_paths() -> tuple[pathlib.Path, pathlib.Path]:
    helper = pathlib.Path(os.path.abspath(__file__))
    helper_status = os.lstat(helper)
    if (
        helper.name != "first-ga-git-command-guard.py"
        or helper.parent.name != "scripts"
        or not stat.S_ISREG(helper_status.st_mode)
    ):
        raise GuardFailure
    root = helper.parent.parent
    return root / "scripts/first-ga-candidate-check.sh", root / "scripts/docs-check.sh"


def _parse_count(value: str) -> int:
    if not value or not value.isascii() or not value.isdigit():
        raise GuardFailure
    parsed = int(value, 10)
    if parsed > FIXTURE_COUNT_LIMIT:
        raise GuardFailure
    return parsed


def _parse_fixture_arguments(arguments: list[str]) -> tuple[tuple[int, int, int, int, int], pathlib.Path | None, list[pathlib.Path]]:
    flags = (
        "--expected-total",
        "--expected-hardened",
        "--expected-weak",
        "--expected-archive",
        "--expected-tag",
    )
    if len(arguments) < 11:
        raise GuardFailure
    values: list[int] = []
    offset = 0
    for flag in flags:
        if offset + 1 >= len(arguments) or arguments[offset] != flag:
            raise GuardFailure
        values.append(_parse_count(arguments[offset + 1]))
        offset += 2
    test_parser: pathlib.Path | None = None
    if offset < len(arguments) and arguments[offset] == "--test-parser":
        if offset + 1 >= len(arguments):
            raise GuardFailure
        test_parser = pathlib.Path(arguments[offset + 1])
        offset += 2
    paths = [pathlib.Path(value) for value in arguments[offset:]]
    if not paths:
        raise GuardFailure
    normalized = [os.path.abspath(os.fspath(path)) for path in paths]
    if len(set(normalized)) != len(normalized):
        raise GuardFailure
    expected = tuple(values)
    if expected[0] != expected[1] + expected[2] or expected[0] != expected[3] + expected[4]:
        raise GuardFailure
    return expected, test_parser, paths


def _analyze_sources(
    parser: ShfmtParser,
    sources: Iterable[tuple[pathlib.Path, str]],
) -> Inventory:
    result = Inventory()
    for path, role in sources:
        source = _read_regular_file(path, SOURCE_LIMIT)
        syntax_tree = parser.parse(source)
        result.merge(PolicyAnalyzer(role).analyze(syntax_tree))
    return result


def _run_main(arguments: list[str]) -> str:
    if arguments == ["production"]:
        candidate, docs = _fixed_production_paths()
        with ShfmtParser() as parser:
            inventory = _analyze_sources(parser, ((candidate, "candidate"), (docs, "docs")))
        if inventory.values() != (3, 3, 0, 2, 1):
            raise GuardFailure
        return inventory.render()

    if not arguments or arguments[0] != "fixture":
        raise GuardFailure
    expected, test_parser, paths = _parse_fixture_arguments(arguments[1:])
    with ShfmtParser(test_parser) as parser:
        inventory = _analyze_sources(parser, ((path, "fixture") for path in paths))
    if inventory.values() != expected:
        raise GuardFailure
    return inventory.render()


def main() -> int:
    try:
        line = _run_main(sys.argv[1:])
    except Exception:
        line = FAILURE_LINE
        status = 1
    else:
        status = 0
    try:
        sys.stdout.write(line + "\n")
        sys.stdout.flush()
    except Exception:
        return 1
    return status


if __name__ == "__main__":
    raise SystemExit(main())

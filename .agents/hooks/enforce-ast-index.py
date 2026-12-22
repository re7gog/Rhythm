#!/usr/bin/env python3
"""PreToolUse hook enforcing mandatory ast-index usage over raw grep/rg/find.

Contract (Antigravity hooks.json):
- Reads camelCase JSON payload from stdin.
- Writes strict protojson PreToolUse result on stdout and exits 0.
- To block: {"decision": "deny", "reason": "..."}
- To allow: {"decision": "allow"}
"""

import json
import os
import re
import shlex
import sys
from typing import List, Optional

FALLBACK_MARKER = "# ast-index-fallback"

BLOCKED_TOOLS = {
    "grep_search",
    "find_by_name",
    "grep",
    "glob",
}

BLOCKED_SEARCH_BINS = {
    "grep",
    "egrep",
    "fgrep",
    "rg",
    "ripgrep",
    "ag",
    "ack",
    "sift",
    "pt",
}

ENV_ASSIGN_RE = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*=.*$")


def emit(decision: str, reason: Optional[str] = None) -> None:
    payload = {"decision": decision}
    if reason:
        payload["reason"] = reason
    sys.stdout.write(json.dumps(payload, ensure_ascii=False) + "\n")
    sys.exit(0)


def split_top_level(cmd: str, delimiters: List[str]) -> List[str]:
    """Split shell command by delimiters outside single/double quotes and escapes."""
    parts: List[str] = []
    buf: List[str] = []
    quote: Optional[str] = None
    i = 0
    n = len(cmd)

    while i < n:
        ch = cmd[i]
        if quote:
            buf.append(ch)
            if ch == "\\" and quote == '"' and i + 1 < n:
                i += 1
                buf.append(cmd[i])
            elif ch == quote:
                quote = None
            i += 1
            continue

        if ch in ("'", '"'):
            quote = ch
            buf.append(ch)
            i += 1
            continue

        if ch == "\\" and i + 1 < n:
            buf.append(ch)
            buf.append(cmd[i + 1])
            i += 2
            continue

        matched = None
        for delim in delimiters:
            if cmd.startswith(delim, i):
                matched = delim
                break
        if matched is not None:
            part = "".join(buf).strip()
            if part:
                parts.append(part)
            buf = []
            i += len(matched)
            continue

        buf.append(ch)
        i += 1

    tail = "".join(buf).strip()
    if tail:
        parts.append(tail)
    return parts


def tokenize(segment: str) -> List[str]:
    try:
        return shlex.split(segment, comments=True)
    except ValueError:
        return segment.split()


def strip_prefixes(tokens: List[str]) -> List[str]:
    """Skip leading env assignments and wrapper binaries like env/command/time."""
    idx = 0
    while idx < len(tokens):
        tok = tokens[idx]
        if ENV_ASSIGN_RE.match(tok):
            idx += 1
            continue
        base = os.path.basename(tok)
        if base in ("env", "command", "time", "nohup"):
            idx += 1
            while idx < len(tokens) and (tokens[idx].startswith("-") or ENV_ASSIGN_RE.match(tokens[idx])):
                idx += 1
            continue
        break
    return tokens[idx:]


def check_command(cmd: str) -> Optional[str]:
    """Return a violation description if command bypasses ast-index, else None."""
    if FALLBACK_MARKER in cmd:
        return None

    statements = split_top_level(cmd, ["&&", "||", ";", "\n"])
    for stmt in statements:
        pipeline = split_top_level(stmt, ["|"])
        if not pipeline:
            continue

        # Inspect first command in the pipeline (standalone search commands)
        first_tokens = strip_prefixes(tokenize(pipeline[0]))
        if first_tokens:
            first_bin = os.path.basename(first_tokens[0])

            if first_bin in BLOCKED_SEARCH_BINS:
                return f"Direct `{first_bin}` code search is blocked."

            if first_bin == "git":
                # Find git subcommand skipping global git flags
                sub_idx = 1
                while sub_idx < len(first_tokens) and first_tokens[sub_idx].startswith("-"):
                    if first_tokens[sub_idx] in ("-C", "-c", "--git-dir", "--work-tree"):
                        sub_idx += 2
                    else:
                        sub_idx += 1
                if sub_idx < len(first_tokens) and first_tokens[sub_idx] == "grep":
                    return "Direct `git grep` code search is blocked."

            if first_bin == "find":
                return "Direct `find` file search is blocked."

        # Inspect later pipeline stages for `xargs grep` / `xargs rg`
        for stage in pipeline[1:]:
            stage_tokens = strip_prefixes(tokenize(stage))
            if not stage_tokens:
                continue
            stage_bin = os.path.basename(stage_tokens[0])
            if stage_bin == "xargs":
                for tok in stage_tokens[1:]:
                    if tok.startswith("-"):
                        continue
                    if os.path.basename(tok) in BLOCKED_SEARCH_BINS:
                        return f"`xargs {os.path.basename(tok)}` code search is blocked."
                    break

    return None


def main() -> None:
    try:
        raw = sys.stdin.read()
        if not raw.strip():
            emit("allow")
        payload = json.loads(raw)
    except Exception:
        emit("allow")

    tool_call = payload.get("toolCall") or {}
    tool_name = (tool_call.get("name") or "").lower()
    args = tool_call.get("args") or {}

    guidance = (
        "Use `ast-index` first via `run_command`: "
        "`ast-index explore \"<query>\"`, `ast-index search \"<name>\" --with-content`, "
        "`ast-index symbol/class/usages/refs/implementations \"<Name>\"`, "
        "`ast-index file \"<pattern>\"`, `ast-index outline \"<path>\"`, or `ast-index map`. "
        "Only if `ast-index` returned empty results or you need regex/string-literal/comment search, "
        f"run a fallback command ending with `{FALLBACK_MARKER}`."
    )

    if tool_name in BLOCKED_TOOLS:
        emit("deny", f"Tool `{tool_name}` is blocked in favor of `ast-index`. {guidance}")

    if tool_name == "run_command":
        cmd = (
            args.get("CommandLine")
            or args.get("commandLine")
            or args.get("command")
            or ""
        )
        violation = check_command(cmd)
        if violation:
            emit("deny", f"{violation} {guidance}")

    emit("allow")


if __name__ == "__main__":
    main()

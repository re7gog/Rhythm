#!/usr/bin/env sh
# PostToolUse hook: incrementally refresh ast-index after file edits.
# Must emit valid JSON ({}) on stdout and exit 0.

cat >/dev/null 2>&1 || true

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/../.." && pwd)

if command -v ast-index >/dev/null 2>&1; then
  (cd "$REPO_ROOT" && ast-index update >/dev/null 2>&1) || true
fi

printf '{}\n'
exit 0

#!/usr/bin/env sh
# SessionStart hook: ensure ast-index is initialized and up to date,
# and remind the agent of the mandatory ast-index search policy.

cat >/dev/null 2>&1 || true

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/../.." && pwd)

if command -v ast-index >/dev/null 2>&1; then
  (
    cd "$REPO_ROOT"
    if ast-index stats >/dev/null 2>&1; then
      ast-index update >/dev/null 2>&1 || true
    else
      ast-index rebuild >/dev/null 2>&1 || true
    fi
  )
  cat <<'EOF'
{"injectSteps":[{"systemMessage":{"systemMessage":"Mandatory code search policy: `ast-index` is initialized and enforced by workspace hooks. Always use `ast-index` (`explore`, `search`, `symbol`, `class`, `usages`, `refs`, `implementations`, `file`, `outline`, `map`) FIRST instead of grep/rg/find. Only use `# ast-index-fallback` if `ast-index` returns empty results or for regex/string-literal/comment queries."}}]}
EOF
else
  cat <<'EOF'
{"injectSteps":[{"systemMessage":{"systemMessage":"Warning: `ast-index` CLI was not found on PATH. Install it via `brew tap defendend/ast-index && brew install ast-index` and run `ast-index rebuild` in the repository root."}}]}
EOF
fi

exit 0

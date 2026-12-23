#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Fetches the Firefox source at the commit in upstream.lock into work/src, and applies patches/*.patch in order.
# Only the folders in tools/sources.txt are fetched (about 700 MB on disk instead of several GB), and no history.
# Safe to run again: files are put back to upstream's before the patches are applied.
# CHANGES MADE BY HAND IN work/src ARE LOST: write them into a patch first (tools/regen.sh).
#   tools/fetch.sh            fetch and patch
#   tools/fetch.sh --check    only say whether every patch applies; the files in work/src are left as they are
#   tools/fetch.sh --plain    fetch, without the patches
set -euo pipefail
. "$(dirname "$0")/common.sh"
export GIT_TERMINAL_PROMPT=0       # public repository: a wrong address fails at once instead of asking
MODE="${1:-}"
url=$(locked url) commit=$(locked commit)
if [ ! -d "$SRC/.git" ]; then
    mkdir -p "$SRC"
    git init -q "$SRC"
    g config extensions.partialClone origin
    g config remote.origin.promisor true
    g config remote.origin.partialclonefilter blob:none
fi
g config remote.origin.url "$url"
if ! g rev-parse -q --verify "refs/pinned/$commit" >/dev/null; then
    echo "fetching ${commit:0:12} from $url"
    ok=""
    for try in 1 2 3; do
        if g fetch -q --no-tags --depth=1 --filter=blob:none origin "$commit:refs/pinned/$commit"; then ok=1; break; fi
        echo "fetch failed (try $try of 3)" >&2
        [ "$try" = 3 ] || sleep $((try * 10))
    done
    [ -n "$ok" ] || { echo "can't fetch from $url" >&2; exit 1; }
fi
if [ "$MODE" = --check ]; then
    idx=$(mktemp); trap 'rm -f "$idx" "$idx.lock"' EXIT
    export GIT_INDEX_FILE=$idx
    g read-tree "$commit"
    apply() { g apply --cached --whitespace=nowarn "$1"; }
else
    grep -v '^#' "$HERE/tools/sources.txt" | g sparse-checkout set --cone --stdin
    g checkout -q -f "$commit"
    g clean -q -fd      # what the patches added; what upstream's .gitignore names stays
    apply() { g apply --whitespace=nowarn "$1"; }
fi
[ "$MODE" = --plain ] && { echo "upstream $(locked version) is ready in $SRC, without patches"; exit 0; }
for p in "$HERE"/patches/*.patch; do
    [ -f "$p" ] || continue
    if ! apply "$p"; then
        echo "DOES NOT APPLY: patches/$(basename "$p") on ${commit:0:12}" >&2
        exit 1
    fi
    echo "applied: patches/$(basename "$p")"
done
[ "$MODE" = --check ] && echo "every patch applies" || echo "Firefox $(locked version) with the patches is ready in $SRC"

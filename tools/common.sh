# SPDX-License-Identifier: MPL-2.0
# Read by the other scripts: where things are, and what upstream.lock says.
# In a hook git names the repository it works for (GIT_DIR in a worktree), and `git -C` obeys: without this line the hook's
# fetch.sh writes Firefox's address into our own repository.
unset $(git rev-parse --local-env-vars)
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LOCK="${LOCK:-$HERE/upstream.lock}"
# The source, the build folder and the result: about 9 GB. Put it elsewhere with BROWSER_WORK=/some/folder.
WORK="${BROWSER_WORK:-$HERE/work}"
SRC="$WORK/src"
OBJ="$WORK/obj"
locked() {   # locked <name> [file]: the value of one line of upstream.lock
    local v
    v=$(awk -v n="$1" '$1 == n { print $2 }' "${2:-$LOCK}")
    [ -n "$v" ] || { echo "no line '$1' in ${2:-$LOCK}" >&2; return 1; }
    echo "$v"
}
g() { git -C "$SRC" -c advice.detachedHead=false "$@"; }

#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Writes one patch again from the files in work/src:  tools/regen.sh 0004-about-page.patch
# Run tools/fetch.sh, change the files, then write the patch the change belongs to; a new file name makes a new patch.
# The patch becomes the difference between upstream with the patches before it and work/src with the later ones taken off.
set -euo pipefail
. "$(dirname "$0")/common.sh"
patch=${1:?patch file name, e.g. 0004-about-page.patch}
[ "${patch%.patch}" != "$patch" ] && [ "$(basename "$patch")" = "$patch" ] || { echo "not a patch file name: $patch" >&2; exit 1; }
index_before=$(mktemp) index_now=$(mktemp)
trap 'rm -f "$index_before" "$index_now"' EXIT
commit=$(locked commit)
export GIT_INDEX_FILE="$index_before"
g read-tree "$commit"
after=()
for p in "$HERE"/patches/*.patch; do
    [ -f "$p" ] || continue
    b=$(basename "$p")
    [ "$b" = "$patch" ] && continue
    if [[ "$b" < "$patch" ]]; then g apply --cached --whitespace=nowarn "$p"; else after=("$p" "${after[@]}"); fi
done
# --missing-ok: without it git downloads every file of Firefox that the sparse checkout left out
before=$(g write-tree --missing-ok)
# A copy of the sparse checkout's own index, so that folders that were not fetched don't count as removed.
cp "$SRC/.git/index" "$index_now"
export GIT_INDEX_FILE="$index_now"
g add -A -- mobile
for p in "${after[@]}"; do
    g apply --cached -R --whitespace=nowarn "$p" || { echo "can't take $(basename "$p") off: write that patch first" >&2; exit 1; }
done
now=$(g write-tree --missing-ok)
unset GIT_INDEX_FILE
[ "$before" != "$now" ] || { echo "nothing in $SRC for $patch" >&2; exit 1; }
g diff "$before" "$now" > "$HERE/patches/$patch"
echo "wrote patches/$patch ($(grep -c '^diff --git' "$HERE/patches/$patch") files)"

#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Which release comes next, from upstream.lock, the tags and the commits (Conventional Commits, as in our other apps).
#   v162.0.2       our first release made from Firefox 162.0.2
#   v162.0.2-2     the second one: a change of our own, with Mozilla's version unchanged
# Mozilla's number leads so that everyone sees which security corrections are in it. Says version= and tag= (in
# $GITHUB_OUTPUT too); both are empty when nothing calls for a release: Mozilla's version already has one, and since then
# no commit is a feat, fix, perf or revert, or breaks something (!). Needs the whole history with its tags.
set -euo pipefail
. "$(dirname "$0")/common.sh"
say() { echo "$1"; if [ -n "${GITHUB_OUTPUT:-}" ]; then echo "$1" >> "$GITHUB_OUTPUT"; fi; }
mozilla=$(locked version) last=0 last_tag=""
for tag in $(git -C "$HERE" tag --list "v$mozilla" "v$mozilla-*"); do
    n=${tag#"v$mozilla"}; n=${n#-}; n=${n:-1}
    [[ "$n" =~ ^[0-9]+$ ]] || continue
    if [ "$n" -gt "$last" ]; then last=$n last_tag=$tag; fi
done
if [ "$last" = 0 ]; then
    version=$mozilla
elif git -C "$HERE" log --format=%s "$last_tag..HEAD" | grep -qE '^((feat|fix|perf|revert)(\([^)]*\))?!?|[a-z]+(\([^)]*\))?!): '; then
    version=$mozilla-$((last + 1))
else
    version=""
fi
say "version=$version"
say "tag=${version:+v$version}"

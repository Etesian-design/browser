#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Looks for a newer release of Firefox for Android and, when every patch applies to it, writes it into upstream.lock.
# Nothing is built, committed or pushed here.
#   tools/upstream.sh                the release Mozilla says is current
#   tools/upstream.sh 162.0.1        this release
#   tools/upstream.sh --print 162.0  only print the lines for upstream.lock
# Says what it found as key=value lines (in $GITHUB_OUTPUT too): state=current, state=waiting (the source is there, the
# engine is not published yet), state=moved, or state=stopped with a reason. Fails when it can't tell (no network).
set -euo pipefail
. "$(dirname "$0")/common.sh"
MAVEN=https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview-omni
say() { echo "$1"; if [ -n "${GITHUB_OUTPUT:-}" ]; then echo "$1" >> "$GITHUB_OUTPUT"; fi; }
get() { curl -fsSL --retry 3 --max-time 60 "$@"; }
PRINT=""; [ "${1:-}" = --print ] && { PRINT=1; shift; }

version=${1:-$(get https://product-details.mozilla.org/1.0/mobile_versions.json | python3 -c 'import json,sys; print(json.load(sys.stdin)["version"])')}
[[ "$version" =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || { echo "not a release number: $version" >&2; exit 1; }
[ -n "$PRINT" ] || [ "$version" != "$(locked version)" ] || { say state=current; exit 0; }
tag=FIREFOX-ANDROID_${version//./_}_RELEASE
url=$(locked url)
commit=$(git ls-remote "$url" "refs/tags/$tag" "refs/tags/$tag^{}" | tail -1 | cut -f1)
[ -n "$commit" ] || { say state=waiting; echo "no tag $tag yet"; exit 0; }

# The engine of this very source: Mozilla's builds name the Mercurial commit they were made from.
# (Desktop has tags of its own, FIREFOX_..., which can be another commit: 162.0 was.)
hg=$(get "https://lando.moz.tools/api/git2hg/firefox/$commit" | python3 -c 'import json,sys; print(json.load(sys.stdin)["hg_hash"])')
major=${version%%.*} engine=""
for v in $(get "$MAVEN/maven-metadata.xml" | grep -oE "<version>$major\.[0-9.]+" | cut -d">" -f2 | sort -rV); do
    if get "$MAVEN/$v/geckoview-omni-$v.pom" | grep -q "<tag>$hg</tag>"; then engine=$v; break; fi
done
if [ -z "$engine" ]; then
    # It has always been there on the day of the release, and the source is a few days older than that (162.0.2: three).
    # When it is still missing after a week, somebody must know.
    old=$(mktemp -d); trap 'find "$old" -xdev -depth -delete' EXIT
    git -c advice.detachedHead=false clone -q --bare --depth=1 --filter=tree:0 --branch "$tag" "$url" "$old/git"
    if [ $(($(date +%s) - $(git -C "$old/git" log -1 --format=%ct))) -gt $((7 * 86400)) ]; then
        say state=stopped; say "reason=there is no ready engine for Firefox $version on maven.mozilla.org, although its source is more than a week old"; exit 0
    fi
    say state=waiting; echo "no engine built from $tag (${hg:0:12}) on maven.mozilla.org yet"; exit 0
fi
if [ -n "$PRINT" ]; then printf 'version %s\ntag %s\ncommit %s\nengine %s\n' "$version" "$tag" "$commit" "$engine"; exit 0; fi

new=$(mktemp); trap 'rm -f "$new"' EXIT
sed -e "s/^\(version  *\).*/\1$version/" -e "s/^\(tag  *\).*/\1$tag/" -e "s/^\(commit  *\).*/\1$commit/" \
    -e "s/^\(engine  *\).*/\1$engine/" "$LOCK" > "$new"
if ! log=$(LOCK=$new "$HERE/tools/fetch.sh" --check 2>&1); then
    echo "$log" >&2
    failed=$(sed -n 's/^DOES NOT APPLY: \([^ ]*\) .*/\1/p' <<< "$log")
    [ -n "$failed" ] || exit 1
    say state=stopped; say "reason=$failed does not apply to Firefox $version"; exit 0
fi
cat "$new" > "$LOCK"
say state=moved; say "version=$version"

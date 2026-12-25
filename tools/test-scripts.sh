#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Tests of the scripts that the workflows decide with: upstream.sh, next-release.sh, release-notes.sh and
# upstream-issue.sh. With a small upstream made here, and curl and gh that answer from files. No network.
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
T=$(mktemp -d); trap 'find "$T" -xdev -depth -delete' EXIT
unset GITHUB_OUTPUT BROWSER_WORK LOCK $(git rev-parse --local-env-vars)
export GIT_CONFIG_GLOBAL=/dev/null GIT_AUTHOR_NAME=t GIT_AUTHOR_EMAIL=t@example.org GIT_COMMITTER_NAME=t GIT_COMMITTER_EMAIL=t@example.org
U="$T/up"; R="$T/repo"; fails=0
check() { if [ "$2" = "$3" ]; then echo "ok    $1"; else echo "FAIL  $1: expected '$3', got '$2'"; fails=1; fi; }
u() { git -C "$U" "$@"; }
r() { git -C "$R" "$@"; }
value() { sed -n "s/^$1=//p" <<< "$out"; }
pin() { awk -v n="$1" '$1 == n { print $2 }' "$R/upstream.lock"; }

# Mozilla: its list of current versions, the Mercurial name of a commit, and the engines.
mkdir -p "$T/bin" "$T/web"
cat > "$T/bin/curl" <<'C'
#!/bin/bash
for url; do :; done
case "$url" in
    */mobile_versions.json) [ -f "$WEB/current" ] || exit 22; echo "{\"version\": \"$(cat "$WEB/current")\"}";;
    */git2hg/*) echo "{\"hg_hash\": \"hg-${url##*/}\"}";;
    */maven-metadata.xml) tr ' ' '\n' < "$WEB/engines" | sed 's/.*/<version>&<\/version>/' | tr -d '\n';;
    *.pom) v=${url%/*}; echo "<scm><tag>$(cat "$WEB/engine-${v##*/}")</tag></scm>";;
    *) exit 22;;
esac
C
cat > "$T/bin/gh" <<'G'
#!/bin/bash
if [ "$1 $2" = "issue list" ]; then cat "$ISSUE" 2>/dev/null || true; else echo "$2" >> "$ASKED"; fi
G
chmod +x "$T/bin/curl" "$T/bin/gh"
export PATH="$T/bin:$PATH" WEB="$T/web" ISSUE="$T/issue" ASKED="$T/asked"

FILE=mobile/android/fenix/Main.kt
# release <version> <middle line of the file> [age in days]
release() {
    mkdir -p "$(dirname "$U/$FILE")"; printf 'one\ntwo\n%s\nfour\nfive\n' "$2" > "$U/$FILE"; echo "$1" > "$U/version"
    u add -A; GIT_COMMITTER_DATE="@$(($(date +%s) - ${3:-0} * 86400)) +0000" u commit -qm "$1"
    u tag "FIREFOX-ANDROID_${1//./_}_RELEASE"; echo "$1" > "$WEB/current"
}
engine() { printf ' %s' "$1" >> "$WEB/engines"; echo "hg-$(u rev-parse HEAD)" > "$WEB/engine-$1"; }

git init -q -b line "$U"; u config uploadpack.allowAnySHA1InWant true; u config uploadpack.allowFilter true
printf '10.0.1' > "$WEB/engines"; echo hg-other > "$WEB/engine-10.0.1"
release 20.0 three; engine 20.0.111
git init -q -b main "$R"; mkdir -p "$R/tools" "$R/patches"
cp "$HERE"/tools/{common,fetch,upstream,next-release,release-notes}.sh "$HERE/tools/sources.txt" "$R/tools/"
printf '# a comment\nurl      %s\nversion  20.0\ntag      FIREFOX-ANDROID_20_0_RELEASE\ncommit   %s\nengine   20.0.111\n' "file://$U" "$(u rev-parse HEAD)" > "$R/upstream.lock"
sed -i 's/three/patched/' "$U/$FILE"; u diff > "$R/patches/0001-look.patch"; u checkout -q -- .
echo work/ > "$R/.gitignore"; r add -A; r commit -qm "chore: pin"
run() { out=$(cd "$T" && "$R/tools/upstream.sh" "$@" 2>/dev/null) || out="exit=$?"; }
next() { out=$("$R/tools/next-release.sh"); value tag; }

run; check "nothing new" "$(value state)" current
r remote add origin https://example.org/ours.git
GIT_DIR="$R/.git" "$R/tools/fetch.sh" --check >/dev/null 2>&1 || true
check "in a hook, our repository keeps its address" "$(r config remote.origin.url)" https://example.org/ours.git
check "the first release has Mozilla's number" "$(next)" v20.0
r tag v20.0
check "and is made once" "$(next)" ""
r commit -q --allow-empty -m "docs: words"
check "words release nothing" "$(next)" ""
r commit -q --allow-empty -m "fix(look): a switch is blue"
check "a change of our own is the second" "$(next)" v20.0-2
check "and is in the notes" "$("$R/tools/release-notes.sh" 20.0-2 | tail -1)" "- a switch is blue"
r tag v20.0-2; r commit -q --allow-empty -m "refactor!: all new"
check "the third comes after it" "$(next)" v20.0-3

release 20.0.1 three
run; check "no engine yet: wait" "$(value state)" waiting
check "and nothing moves" "$(pin version)" 20.0
engine 20.0.222
run; check "with the engine it is taken" "$(value state) $(value version)" "moved 20.0.1"
check "with all four lines" "$(pin version) $(pin tag) $(pin commit) $(pin engine)" "20.0.1 FIREFOX-ANDROID_20_0_1_RELEASE $(u rev-parse HEAD) 20.0.222"
r commit -qam "fix(upstream): firefox 20.0.1"
check "its first release has its number" "$(next)" v20.0.1
check "and Mozilla's notes only" "$("$R/tools/release-notes.sh" 20.0.1 | grep -c upstream || true)" 0

release 20.0.2 other; engine 20.0.333
run; check "a change under a patch stops" "$(value state)" stopped
check "and names the patch" "$(value reason)" "patches/0001-look.patch does not apply to Firefox 20.0.2"
check "nothing is changed" "$(r status --porcelain)" ""
release 20.0.3 three 8
run; check "an engine that is a week late stops" "$(value state)" stopped
echo 20.0.4 > "$WEB/current"
run; check "no tag yet: wait" "$(value state)" waiting
mv "$WEB/current" "$WEB/gone"
run; check "no answer from Mozilla is a failure, not a state" "${out%%=*}" exit

issue() { : > "$ASKED"; "$HERE/tools/upstream-issue.sh" "$@"; xargs < "$ASKED"; }
A="patches/0001-look.patch does not apply to Firefox 20.0.2"
check "nothing open, nothing to close" "$(issue close)" ""
check "the first failure opens an issue" "$(issue open "$A" http://run)" create
echo "7 There is a newer Firefox for Android, but $A." > "$ISSUE"
check "the same one again says nothing" "$(issue open "$A" http://run)" ""
check "another one changes it" "$(issue open "the build or its checks fail with Firefox 20.0.3" http://run)" edit
check "it is known which release it is about" "$(issue told "Firefox 20.0.2" | xargs) $(issue told "Firefox 20.0.21" | xargs)" "told=true told=false"
check "and taking it closes it" "$(issue close)" close
[ "$fails" = 0 ] && echo "all passed" || exit 1

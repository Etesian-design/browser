#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# The notes of a release, for GitHub and the Etesian Store: tools/release-notes.sh <version>
set -euo pipefail
. "$(dirname "$0")/common.sh"
version=${1:?version} mozilla=$(locked version)
echo "Based on Firefox for Android $mozilla. [What Mozilla changed](https://www.firefox.com/firefox/android/$mozilla/releasenotes/)"
last=$(git -C "$HERE" describe --tags --abbrev=0 --match 'v[0-9]*' 2>/dev/null || true)
own=$(git -C "$HERE" log --format=%s ${last:+"$last..HEAD"} | grep -E '^(feat|fix|perf|revert)(\([^)]*\))?!?: ' | grep -v '^fix(upstream)' |
    sed -E 's/^[a-z]+(\([^)]*\))?!?: /- /' || true)
if [ -n "$last" ] && [ -n "$own" ]; then printf '\nWhat we changed:\n\n%s\n' "$own"; fi

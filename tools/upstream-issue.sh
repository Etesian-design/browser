#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# The one issue that says a newer Firefox can't be taken. Needs gh with GH_TOKEN and GH_REPO.
#   tools/upstream-issue.sh open "reason" run-address    opens it, or writes a new reason into the open one
#   tools/upstream-issue.sh told "Firefox 163.0"         told=true when the open one is about this release
#   tools/upstream-issue.sh close                        closes it if it is open
set -euo pipefail
TITLE="A newer Firefox can't be taken"
found=$(gh issue list --state open --limit 200 --json number,title,body --jq "[.[] | select(.title == \"$TITLE\")][0] // empty | \"\(.number) \(.body)\"")
number=${found%% *}
case "${1:-}" in
    open)
        reason=${2:?reason}
        body="There is a newer Firefox for Android, but $reason.

Nothing was released, so **the app lacks the security corrections of that release**. To take it: run
\`tools/upstream.sh\`, and if a patch doesn't apply, put the new lines into \`upstream.lock\` by hand
(\`tools/upstream.sh --print\`), run \`tools/fetch.sh\` and correct the patch it stops at (README, \"Changing the app\").

First tried: ${3:?run address}

This issue closes itself when the release has been taken."
        # The look is made every two hours: an issue that already says this is left alone.
        if [ -z "$number" ]; then gh issue create --title "$TITLE" --body "$body"
        elif [[ "$found" != *"but $reason."* ]]; then gh issue edit "$number" --body "$body"; fi;;
    told) if [[ "$found" == *" ${2:?release}."* ]]; then echo told=true; else echo told=false; fi;;
    close)
        [ -z "$number" ] || gh issue close "$number" --comment "The newest Firefox has been taken.";;
    *) echo "open, told or close" >&2; exit 1;;
esac

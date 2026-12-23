#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Fails when a finished APK would clash with an installed Firefox or still carries its name: tools/check-apk.sh <apk>...
set -euo pipefail
. "$(dirname "$0")/common.sh"
bt=$(ls -d "${ANDROID_HOME:?}"/build-tools/* | sort -V | tail -1)
prop() { sed -n "s/^$1=//p" "$HERE/brand/brand.properties"; }
id=$(prop id) label=$(prop label) name=$(prop name) scheme=$(prop scheme) bad=0
wrong() { echo "WRONG: $1" >&2; bad=1; }
for apk in "$@"; do
    echo "== $(basename "$apk"), $(stat -c %s "$apk") bytes"
    badging=$("$bt/aapt2" dump badging "$apk")
    grep -E "^(package|minSdk|targetSdk|native-code)" <<< "$badging"
    grep -q "^package: name='$id'" <<< "$badging" || wrong "the app id is not $id"
    other=$(grep -oE "^application-label[^:]*:'.*'" <<< "$badging" | grep -v ":'$label'$" || true)
    [ -z "$other" ] || wrong "other labels: $other"
    tree=$("$bt/aapt2" dump xmltree --file AndroidManifest.xml "$apk")
    ! grep -q sharedUserId <<< "$tree" || wrong "it has a shared user id"
    ! grep -qi "com.adjust\|AD_ID\|\"fenix\"" <<< "$tree" || wrong "Adjust, the advertising id or Firefox's link scheme is there"
    grep -q "\"$scheme\"" <<< "$tree" || wrong "its own link scheme is not there"
    # Names that only one app on the phone can own: providers, and permissions that the app defines.
    owned=$(awk '/E: /{kind=$2} kind=="provider" && /:authorities\(/ || kind=="permission" && /:name\(/' <<< "$tree" |
        grep -oE '\)="[^"]+"' | cut -d'"' -f2 | tr ';' '\n' | sort -u)
    foreign=$(grep -v "^$id" <<< "$owned" || true)
    [ -z "$foreign" ] || wrong "names that another app may own: $foreign"
    "$bt/apksigner" verify --print-certs "$apk" | grep "certificate DN"
    # The licences of the libraries, which their authors ask us to show; upstream's placeholder has 126 bytes.
    file=$("$bt/aapt2" dump resources "$apk" | grep -A1 " raw/third_party_licenses$" | grep -o "res/[^ ]*" || true)
    [ "$(unzip -p "$apk" "$file" | wc -c)" -gt 10000 ] || wrong "the libraries' licences are not in it"
    # Texts, in all languages, that still say Firefox although brand/texts.txt doesn't keep them.
    keep=$(grep -vE '^(#|$)' "$HERE/brand/texts.txt" | sed 's/\*/.*/' | paste -sd'|')
    left=$("$bt/aapt2" dump resources "$apk" |
        awk '/^ *resource /{n=$3} /Firefox/{sub("(string|array)/","",n); print n}' | sort -u | grep -vxE "$keep|etesian_about_.*|about_content" || true)
    [ -z "$left" ] || wrong "texts that say Firefox: $(tr '\n' ' ' <<< "$left")"
done
[ "$bad" = 0 ] && echo "$name: nothing wrong found"
exit "$bad"

#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Writes an APK again with its libraries uncompressed, for a ROM: tools/rom-apk.sh <in.apk> <out>
# Android unpacks the libraries of an app that somebody installs, but takes those of an app that comes with the phone
# straight from the APK, where they must lie uncompressed and on a page boundary. Everything else stays as it is. The
# result is about twice as large and has no valid signature: tools/sign.sh signs it.
set -euo pipefail
in=$(realpath "${1:?in.apk}") out=$(realpath -m "${2:?out}")
bt=$(ls -d "${ANDROID_HOME:?}"/build-tools/* | sort -V | tail -1)
tmp=$(mktemp -d); trap 'find "$tmp" -depth -delete' EXIT
cp "$in" "$tmp/all.apk"
(cd "$tmp"; unzip -q all.apk 'lib/*'; zip -q -d all.apk 'lib/*'; zip -q -0 -X -D -r all.apk lib)
"$bt/zipalign" -f -P 16 4 "$tmp/all.apk" "$out"
"$bt/zipalign" -c -P 16 4 "$out" >/dev/null
! unzip -v "$out" 'lib/*' | awk '/\.so$/ && $2 != "Stored"' | grep . || { echo "a library is still compressed" >&2; exit 1; }
# Nothing lost and nothing changed: every file has the checksum it had.
sums() { unzip -v "$1" | awk 'NF == 8 && $7 ~ /^[0-9a-f]{8}$/ {print $7, $8}' | LC_ALL=C sort; }
[ "$(sums "$in")" = "$(sums "$out")" ] || { echo "the files in $(basename "$out") are not those of $(basename "$in")" >&2; exit 1; }

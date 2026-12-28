#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Signs the APKs of work/apk (built with -PdisableDebugSigning) into release/, each with its SHA-256 file:
#   KS_PASS=... tools/sign.sh <version> <keystore.p12>     release/EtesianBrowser-<version>-arm64.apk and -x86_64.apk
# The names tell the two apart for the Etesian Store, which takes the one for the phone's processor. Beside them, for the
# Etesian ROM, the same two with uncompressed libraries (tools/rom-apk.sh): EtesianBrowser-<version>-arm64-rom.zip and
# -x86_64-rom.zip. They are APKs too, but not called so, or app installers would ask people which of the two to take.
set -euo pipefail
. "$(dirname "$0")/common.sh"
version=${1:?version} keystore=${2:?keystore}
: "${KS_PASS:?}"
bt=$(ls -d "${ANDROID_HOME:?}"/build-tools/* | sort -V | tail -1)
mkdir -p "$HERE/release"
# sign <in> <out>
sign() {
    "$bt/apksigner" sign --v4-signing-enabled false --ks "$keystore" --ks-pass env:KS_PASS --out "$2" "$1"
    "$bt/apksigner" verify "$2"
    # Every Etesian app must carry the app key, or updates are refused. The signer is printed (it is public, in every
    # APK) so that a failed check says what it found.
    signer=$("$bt/apksigner" verify --print-certs "$2" | grep -v "^WARNING")
    echo "$signer"
    grep -q "certificate DN: .*CN=Etesian\(,\|$\)" <<< "$signer" || { echo "the signer is not the Etesian app key (CN=Etesian)" >&2; exit 1; }
    (cd "$HERE/release" && sha256sum "$(basename "$2")" > "$(basename "$2").sha256")
}
for pair in arm64-v8a:arm64 x86_64:x86_64; do
    in=("$WORK/apk"/app-"${pair%%:*}"-release*.apk) out="$HERE/release/EtesianBrowser-$version-${pair##*:}.apk"
    { [ "${#in[@]}" = 1 ] && [ -f "${in[0]}" ]; } || { echo "not one APK for ${pair%%:*}: ${in[*]}" >&2; exit 1; }
    sign "${in[0]}" "$out"
    rom="${out%.apk}-rom.zip"
    "$HERE/tools/rom-apk.sh" "${in[0]}" "$WORK/rom.apk"
    sign "$WORK/rom.apk" "$rom"
    rm -f "$WORK/rom.apk"
done

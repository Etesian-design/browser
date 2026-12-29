#!/bin/bash
# SPDX-License-Identifier: MPL-2.0
# Builds the release APKs from work/src (run tools/fetch.sh first) into work/apk, one for each processor.
#   tools/build.sh                         signed with this computer's debug key (~/.android/debug.keystore)
#   tools/build.sh --plain                 Firefox as Mozilla has it, without our name (after tools/fetch.sh --plain)
#   tools/build.sh -PdisableDebugSigning   not signed, for the release workflow
# Further arguments go to Gradle. Needs JDK 25 (as Mozilla does), Python 3 and ANDROID_HOME with the platform and build
# tools upstream asks for; no NDK, no Rust, no C++: the engine is Mozilla's own ready build.
set -euo pipefail
. "$(dirname "$0")/common.sh"
: "${ANDROID_HOME:?}"
PLAIN=""
[ "${1:-}" = --plain ] && { PLAIN=1; shift; }
java=$("${JAVA_HOME:+$JAVA_HOME/bin/}java" -version 2>&1 | sed -n 's/.* version "\([0-9]*\).*/\1/p')
[ "${java:-0}" -ge 25 ] || { echo "JDK 25 or newer is needed, this is ${java:-none}" >&2; exit 1; }
version=$(locked version) engine=$(locked engine)
python3 "$HERE/tools/configure.py" "$SRC" "$OBJ" "$version" "$engine"
brand=()
if [ -z "$PLAIN" ]; then
    python3 "$HERE/tools/brand.py" "$SRC" "$OBJ/brand"
    export BROWSER_BRAND="$HERE/brand/brand.properties" BROWSER_BRANDING="$OBJ/brand"
    brand=(--init-script "$HERE/brand/brand.gradle")
fi
cd "$SRC/mobile/android/fenix"
# The app calls itself what its release is called (162.0.2-3): app stores tell from that whether it is the newest.
# Upstream's settings for a machine with 16 GB, with a smaller heap so that the Kotlin compiler fits beside it.
"$SRC/gradlew" --no-daemon --max-workers="${WORKERS:-4}" \
    -Dorg.gradle.jvmargs="-Xmx${HEAP:-6g} -XX:MaxMetaspaceSize=2g -XX:+UseParallelGC -XX:ReservedCodeCacheSize=512m" \
    -Pkotlin.compiler.execution.strategy=in-process \
    "${brand[@]}" -PversionName="${BROWSER_VERSION:-$version}" "$@" :app:assembleRelease
mkdir -p "$WORK/apk"
cp "$OBJ"/gradle/build/mobile/android/fenix/app/outputs/apk/release/*.apk "$WORK/apk/"
ls -l "$WORK/apk"

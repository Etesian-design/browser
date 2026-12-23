#!/usr/bin/env python3
# SPDX-License-Identifier: MPL-2.0
"""Writes the small "object folder" that Firefox's Gradle build reads: tools/configure.py <src> <obj> <version> <engine>

Mozilla makes it with `mach configure`, which wants the whole source and a full native toolchain. The app alone, with
the ready engine, needs only what is written here, and all of it comes from the pinned source:
- config.status.json   the build settings (Mozilla's own names)
- buildid.h            the engine's build number, which is how upstream's build picks the engine from maven.mozilla.org
- CrashReport.kt       made by Mozilla's toolkit/crashreporter/annotations/generate.py
- the site fixes       made by Mozilla's browser/extensions/webcompat/codegen.py
- python/              a Python environment with Mozilla's glean_parser, from the source's third_party/python
- mach                 answers the one question that Gradle asks Mozilla's build tool: where this folder is
"""
import importlib.util
import json
import os
import re
import subprocess
import sys
from pathlib import Path

VENDORED = ["attrs", "click", "glean_parser", "jinja2", "jsonschema", "markupsafe/src", "platformdirs", "pyrsistent",
            "pyyaml/lib", "six"]


def python_paths(src):
    return [str(src / "third_party/python" / p) for p in VENDORED] + [
        str(src / "python/mozbuild"), str(src / "testing/mozbase/mozfile")]


def write(path, text):
    """Leaves a file alone when nothing changes, so that Gradle keeps what it built from it."""
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists() or path.read_text() != text:
        path.write_text(text)


def load(path):
    spec = importlib.util.spec_from_file_location(path.stem + "_upstream", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def value(path, pattern):
    found = re.search(pattern, path.read_text())
    if not found:
        sys.exit(f"{path} no longer says what tools/configure.py looks for: {pattern}")
    return found.group(1)


def settings(src, obj, version):
    sdk = src / "build/moz.configure/android-sdk.configure"
    components = src / "mobile/android/android-components/.config.yml"
    return {
        "MOZ_BUILD_APP": "mobile/android",
        "MOZ_APP_VERSION": version,
        "MOZ_UPDATE_CHANNEL": "release",
        # All three processors in one engine package, "geckoview-omni", as Mozilla's release has it. MOZILLA_OFFICIAL
        # stays unset: this is not Mozilla's build.
        "MOZ_ANDROID_FAT_AAR_ARCHITECTURES": ["armeabi-v7a", "arm64-v8a", "x86_64"],
        "ANDROID_SDK_ROOT": os.environ["ANDROID_HOME"],
        "ANDROID_BUILD_TOOLS_VERSION": value(sdk, r'build_tools_version = "([^"]+)"'),
        "ANDROID_COMPILE_SDK_MAJOR": value(components, r"compileSdkMajorVersion: (\d+)"),
        "ANDROID_COMPILE_SDK_MINOR": value(components, r"compileSdkMinorVersion: (\d+)"),
        "ANDROID_TARGET_SDK": value(components, r"targetSdkVersion: (\d+)"),
        "MOZ_ANDROID_MIN_SDK_VERSION": value(components, r"minSdkVersion: (\d+)"),
        # No native code is compiled here, so no NDK is needed; this is only a name.
        "ANDROID_NDK_MAJOR_VERSION": "r29",
        "ANDROID_NDK_MINOR_VERSION": "0",
        "GRADLE_GLEAN_PARSER_VENV": str(obj / "python"),
        "GRADLE_MAVEN_REPOSITORIES": [
            "https://maven.mozilla.org/maven2/",
            "https://maven.google.com/",
            "https://repo.maven.apache.org/maven2/",
            "https://plugins.gradle.org/m2/",
        ],
    }


def main():
    src, obj = (Path(a).resolve() for a in sys.argv[1:3])
    version, engine = sys.argv[3:5]
    build_id = engine.rpartition(".")[2]
    if not re.fullmatch(r"\d{14}", build_id) or engine.split(".")[0] != version.split(".")[0]:
        sys.exit(f"the engine {engine} is not one for {version}")
    in_tree = (src / "mobile/android/version.txt").read_text().strip()
    if in_tree != version:
        sys.exit(f"the source is {in_tree}, upstream.lock says {version}")

    write(obj / "config.status.json", json.dumps(
        {"topsrcdir": str(src), "topobjdir": str(obj), "defines": {}, "substs": settings(src, obj, version)},
        indent=1, sort_keys=True))
    write(obj / "buildid.h", f"#define MOZ_BUILDID {build_id}\n")

    env = obj / "python"
    if not (env / "bin/python").exists():
        subprocess.run([sys.executable, "-m", "venv", "--without-pip", str(env)], check=True)
    site = next(env.glob("lib/python*/site-packages"))
    write(site / "upstream.pth", "\n".join(python_paths(src)) + "\n")
    sys.path[:0] = python_paths(src)

    annotations = src / "toolkit/crashreporter/annotations"
    crash = obj / "mobile/android/android-components/components/lib/crash/src/main/java/mozilla/components/lib/crash/service/CrashReport.kt"
    crash.parent.mkdir(parents=True, exist_ok=True)
    with open(obj / "validated.yaml", "w") as out:
        load(annotations / "load.py").main(out)
    with open(crash, "w") as out:
        load(annotations / "generate.py").main(out, str(obj / "validated.yaml"))

    extension = src / "browser/extensions/webcompat"
    listed = {}
    exec((extension / "preprocessed_intervention_files.mozbuild").read_text(), listed)
    generated = obj / "mobile/android/webcompat_addon_generated_files"
    (generated / "injections/generated").mkdir(parents=True, exist_ok=True)
    for old in (generated / "injections/generated").iterdir():
        old.unlink()
    with open(generated / "run.js", "w") as out:
        load(extension / "codegen.py").generate_run_js_and_files(
            out, str(extension / "run.js"), str(extension / "data/interventions"),
            *listed["preprocessed_intervention_files"])

    mach = src / "mach"
    write(mach, "#!/bin/sh\n# Written by Etesian Browser's tools/configure.py in place of Mozilla's build tool.\n"
                f"[ \"$1\" = environment ] || {{ echo \"mach $1 is not available in this build\" >&2; exit 1; }}\n"
                f"echo '{json.dumps({'topobjdir': str(obj)})}'\n")
    print(f"build settings for Firefox {version} with the engine {engine} are ready in {obj}")


main()

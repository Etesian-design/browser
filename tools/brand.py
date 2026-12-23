#!/usr/bin/env python3
# SPDX-License-Identifier: MPL-2.0
"""Makes the app's own names and pictures from brand/ and the fetched source: tools/brand.py <src> <out>

Writes <out>/res and <out>/AndroidManifest.xml, which brand/brand.gradle puts in the place of upstream's release branding
(mobile/android/fenix/app/src/release). Android lets these win over the resources of the same name in the app and its
libraries, so no file of upstream is changed, and texts and pictures that upstream adds later are covered too.
"""
import fnmatch
import re
import shutil
import sys
from pathlib import Path
from xml.sax.saxutils import escape

HERE = Path(__file__).resolve().parent.parent
BRAND = HERE / "brand"
ANDROID = "http://schemas.android.com/apk/res/android"
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Written by tools/brand.py -->\n'
EMPTY = (HEAD + f'<vector xmlns:android="{ANDROID}" android:width="1dp" android:height="1dp" '
         'android:viewportWidth="1" android:viewportHeight="1">\n'
         '    <path android:fillColor="#00000000" android:pathData="M0,0h1v1h-1z" />\n</vector>\n')
# The same for an animation (Lottie).
STILL = '{"v":"5.7.0","fr":1,"ip":0,"op":1,"w":1,"h":1,"ddd":0,"assets":[],"layers":[]}\n'
LOOKS_LIKE_A_LOGO = re.compile(r"(^|_)(fox|kit|firefox)(_|$)")
STRING = re.compile(r'<string\s+([^>]*?)name="([^"]+)"([^>]*)>(.*?)</string>', re.S)


def read_list(path):
    return [line.split() for line in path.read_text().splitlines() if line.strip() and not line.startswith("#")]


def read_lines(path, sep):
    return dict(tuple(p.strip() for p in line.split(sep, 1)) for line in path.read_text().splitlines()
                if line.strip() and not line.startswith("#"))


def resource_folders(src):
    mobile = src / "mobile/android"
    folders = [mobile / "fenix/app/src/main/res", mobile / "fenix/app/longfox/src/main/res"]
    return folders + sorted((mobile / "android-components/components").glob("*/*/src/main/res"))


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def pictures(src, out):
    lists = read_list(BRAND / "images.txt")
    keep = {name for kind, name in lists if kind == "keep"}
    empty = [name for kind, name in lists if kind == "empty"]
    own = {p.stem for p in (BRAND / "res").glob("drawable*/*")}
    used, count = set(), 0
    for folder in resource_folders(src):
        for file in [*folder.glob("drawable*/*"), *folder.glob("raw*/*.json")]:
            name = file.name.split(".")[0]
            animation = file.suffix == ".json"
            matching = [p for p in empty if fnmatch.fnmatchcase(name, p)]
            used.update(matching)
            if name in keep or not (matching or name in own or LOOKS_LIKE_A_LOGO.search(name)):
                continue
            # The same folder name: a picture for one screen density wins over a general one, also over ours.
            target = out / "res" / file.parent.name / f"{name}{'.json' if animation else '.xml'}"
            if target.exists():
                continue
            ours = next((BRAND / "res").glob(f"drawable*/{name}.xml"), None)
            write(target, STILL if animation else ours.read_text() if ours else EMPTY)
            count += 1
    for pattern in set(empty) - used:
        print(f"brand/images.txt: nothing in upstream is called {pattern} any more", file=sys.stderr)
    return count


def texts(src, out, props, about):
    keep = [line[0] for line in read_list(BRAND / "texts.txt")]
    found = {}
    for folder in resource_folders(src):
        for file in folder.glob("values*/*.xml"):
            for before, name, after, text in STRING.findall(file.read_text(encoding="utf-8")):
                if "Firefox" not in text or any(fnmatch.fnmatchcase(name, k) for k in keep):
                    continue
                attributes = re.sub(r'\s*tools:\w+="[^"]*"', "", f" {before}{after}").rstrip()
                found.setdefault(file.parent.name, {})[name] = (attributes, text.replace("Firefox", props["name"]))
    # What is said about the app itself is ours in every language, until it is translated.
    for language in {f.parent.name for f in (src / "mobile/android/fenix/app/src/main/res").glob("values*/strings.xml")}:
        found.setdefault(language, {})["about_content"] = ("", about)
    values = found.setdefault("values", {})
    values["app_name"] = (' translatable="false"', props["label"])
    values["firefox"] = (' translatable="false"', props["name"])
    for language, strings in found.items():
        body = "".join(f'    <string name="{name}"{attributes}>{text}</string>\n'
                       for name, (attributes, text) in sorted(strings.items()))
        write(out / "res" / language / "brand_strings.xml",
              HEAD + f'<resources xmlns:xliff="urn:oasis:names:tc:xliff:document:1.2">\n{body}</resources>\n')
    return sum(map(len, found.values())), len(found)


def android_text(text):
    return escape(text).replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")


def about_page(out, props, lock):
    """The words of the About page: what the app is, what it is based on, and changes.txt."""
    version, tag = lock["version"], lock["tag"]
    name = props["name"]
    based = (f"{name} {version}-{lock['revision']}, based on Firefox for Android {version} and Mozilla's GeckoView engine."
             f"\n\n{name} is not officially associated with Mozilla or its products. "
             "Mozilla doesn't make, support or endorse it.")
    changed, missing = [], []
    for line in (HERE / "changes.txt").read_text().splitlines():
        if line.strip() and not line.startswith("#"):
            kind, text = (p.strip() for p in line.split("|", 1))
            (missing if kind == "missing" else changed).append("• " + text)
    changes = ("What we change:\n" + "\n".join(changed) +
               "\n\nWhat works less well than in Firefox:\n" + "\n".join(missing))
    strings = {
        "etesian_about_changes": changes,
        "etesian_about_our_source": f"Source code of {name}",
        "etesian_about_our_source_url": props["source"],
        "etesian_about_upstream_source": f"Mozilla's source code of Firefox {version}",
        "etesian_about_upstream_source_url": f"{lock['url']}/tree/{tag}",
    }
    body = "".join(f'    <string name="{k}" translatable="false">{android_text(v)}</string>\n' for k, v in strings.items())
    write(out / "res/values/etesian_about.xml", HEAD + f"<resources>\n{body}</resources>\n")
    return android_text(based)


def shortcuts(src, out, props):
    text = (src / "mobile/android/fenix/app/src/main/res/xml/shortcuts.xml").read_text()
    changed = re.sub(r'android:targetPackage="[^"]*"', f'android:targetPackage="{props["id"]}"', text)
    write(out / "res/xml/shortcuts.xml", changed)


def manifest(src, out):
    upstream = (src / "mobile/android/fenix/app/src/main/AndroidManifest.xml").read_text()
    icons = [name for name in re.findall(r'<activity-alias\s+android:name="\$\{applicationId\}\.(\w+)"', upstream)
             if name != "App"]
    lines = "\n".join(f'        <activity-alias android:name="${{applicationId}}.{n}" android:targetActivity="org.mozilla.fenix.HomeActivity" tools:node="remove" />' for n in icons)
    text = (BRAND / "AndroidManifest.xml").read_text()
    if not icons or "        <!-- ICONS -->" not in text:
        sys.exit("tools/brand.py no longer finds the launcher icons in upstream's manifest")
    write(out / "AndroidManifest.xml", text.replace("        <!-- ICONS -->", lines))


def main():
    src, out = (Path(a).resolve() for a in sys.argv[1:3])
    props = read_lines(BRAND / "brand.properties", "=")
    lock = read_lines(HERE / "upstream.lock", " ")
    if out.exists():
        shutil.rmtree(out)
    shutil.copytree(BRAND / "res", out / "res")
    blank = pictures(src, out)
    count, languages = texts(src, out, props, about_page(out, props, lock))
    shortcuts(src, out, props)
    manifest(src, out)
    print(f"names and pictures: {count} texts in {languages} languages, {blank} pictures")


main()

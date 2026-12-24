#!/usr/bin/env python3
# SPDX-License-Identifier: MPL-2.0
"""Makes the app's own names, pictures and colours from brand/ and the fetched source: tools/brand.py <src> <out>

Writes <out>/res, <out>/assets and <out>/AndroidManifest.xml, which brand/brand.gradle puts in the place of upstream's release branding
(mobile/android/fenix/app/src/release). Android lets these win over the resources of the same name in the app and its
libraries, so no file of upstream is changed, and texts and pictures that upstream adds later are covered too.
<out>/kotlin is our own code, a folder for each of upstream's modules that brand.gradle adds it to.
"""
import fnmatch
import os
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


NAMES = BRAND / "res/values/etesian_names.xml"
ENGLISH = ("values", "values-en-rGB", "values-en-rCA")
ACCOUNT = "preferences_account_default_name_2"
SIGN_IN = ("preferences_sign_in_description", "browser_menu_sign_in_caption_3")


def texts(src, out, props, about):
    keep = [line[0] for line in read_list(BRAND / "texts.txt")]
    ours = {name for _, name, _, _ in STRING.findall(NAMES.read_text())}
    found, account = {}, {}
    for folder in resource_folders(src):
        for file in folder.glob("values*/*.xml"):
            for before, name, after, text in STRING.findall(file.read_text(encoding="utf-8")):
                if name in (ACCOUNT, *SIGN_IN):
                    account.setdefault(file.parent.name, {})[name] = text
                if file.parent.name in ENGLISH and name in ours:
                    continue
                if "Firefox" not in text or any(fnmatch.fnmatchcase(name, k) for k in keep):
                    continue
                attributes = re.sub(r'\s*tools:\w+="[^"]*"', "", f" {before}{after}").rstrip()
                found.setdefault(file.parent.name, {})[name] = (attributes, text.replace("Firefox", props["name"]))
    # The rows to sign in say whose service that is, in Mozilla's own words for each language.
    for language, words in account.items():
        whose = words.get(ACCOUNT) or account["values"][ACCOUNT]
        for row in SIGN_IN:
            if row in words:
                found.setdefault(language, {})[row] = ("", f"{whose}. {words[row]}")
    for row in SIGN_IN:
        if row not in account["values"]:
            print(f"tools/brand.py: nothing in upstream is called {row} any more", file=sys.stderr)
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
    """The words of the About page. What we change is in the README, where the page has a link to."""
    source = props["source"]
    # tools/next-release.sh gives the number of a release, e.g. 162.0.2-2; other builds have Mozilla's only.
    strings = {
        "etesian_about_version": os.environ.get("BROWSER_VERSION") or lock["version"],
        "etesian_about_changes": "What we change",
        "etesian_about_changes_url": f"{source}#what-we-change",
        "etesian_about_source": "Source code",
        "etesian_about_source_url": f"{source}#source-code",
        "etesian_about_privacy_url": f"{source}/blob/main/PRIVACY.md",
        "etesian_about_licences": "Licences",
    }
    licences = ["Firefox and the GeckoView engine", "The other libraries in the app"]
    body = "".join(f'    <string name="{k}" translatable="false">{android_text(v)}</string>\n' for k, v in strings.items())
    body += '    <string-array name="etesian_about_licences" translatable="false">\n'
    body += "".join(f"        <item>{android_text(v)}</item>\n" for v in licences) + "    </string-array>\n"
    write(out / "res/values/etesian_about.xml", HEAD + f"<resources>\n{body}</resources>\n")
    return android_text(f"Based on Firefox {lock['version']} and Mozilla's GeckoView engine. "
                        "Not made or endorsed by Mozilla.")


def english(src, out):
    """Our wording of upstream's texts, also where upstream has the same text again for Britain or Canada."""
    ours = NAMES.read_text()
    names = {name for _, name, _, _ in STRING.findall(ours)}
    upstream = "".join(f.read_text() for folder in resource_folders(src) for f in folder.glob("values/strings.xml"))
    for name in sorted(names - {n for _, n, _, _ in STRING.findall(upstream)}):
        sys.exit(f"brand/res/values/etesian_names.xml: nothing in upstream is called {name} any more")
    for language in ENGLISH[1:]:
        write(out / "res" / language / "etesian_names.xml", ours)


def error_pages(src, out):
    """Upstream's style sheet of the error pages with ours after it."""
    name = "low_and_medium_risk_error_style.css"
    theirs = (src / "mobile/android/fenix/app/src/main/assets" / name).read_text()
    write(out / "assets" / name, theirs + "\n" + (BRAND / "assets/error_pages.css").read_text())


def shortcuts(src, out, props):
    text = (src / "mobile/android/fenix/app/src/main/res/xml/shortcuts.xml").read_text()
    changed = re.sub(r'android:targetPackage="[^"]*"', f'android:targetPackage="{props["id"]}"', text)
    write(out / "res/xml/shortcuts.xml", changed)


def colours(src, out):
    """brand/colors.txt as Android resources and as Kotlin; a role that upstream dropped or renamed stops the build."""
    lines = read_list(BRAND / "colors.txt")
    themes = {"values": (1, "fx_mobile_"), "values-night": (2, "fx_mobile_"), "private": (3, "fx_mobile_private_")}
    renamed = {"primary_inverse": "inversePrimary", "surface_inverse": "inverseSurface",
               "on_surface_inverse": "inverseOnSurface"}
    camel = {line[0]: renamed.get(line[0]) or re.sub(r"_(\w)", lambda m: m[1].upper(), line[0]) for line in lines}
    palette = (src / "mobile/android/android-components/components/compose/base/src/main/java/mozilla/components"
                     "/compose/base/theme/AcornColors.kt").read_text()
    # AcornColors has the roles that Material's own ColorScheme lacks.
    extra = set(re.findall(r"^    (\w+): Color,$", palette.split("class AcornColors(")[1].split(")")[0], re.M))
    known = (src / "mobile/android/fenix/app/src/main/res/values/colors.xml").read_text()
    table = dict.fromkeys(themes, "")
    for theme, (column, prefix) in themes.items():
        for line in lines:
            if f'name="{prefix}{line[0]}"' in known:
                table[theme] += f'    <color name="{prefix}{line[0]}">{line[column]}</color>\n'
            elif camel[line[0]] not in extra:
                sys.exit(f"brand/colors.txt: upstream has no colour {prefix}{line[0]} any more")
    write(out / "res/values/etesian_colors.xml",
          HEAD + f"<resources>\n{table['values']}{table['private']}</resources>\n")
    write(out / "res/values-night/etesian_colors.xml", HEAD + f"<resources>\n{table['values-night']}</resources>\n")
    body = ""
    for column, theme in ((1, "Light"), (2, "Dark"), (3, "Private")):
        for receiver, mine in (("ColorScheme", False), ("AcornColors", True)):
            pairs = "".join(f"        {camel[line[0]]} = Color(0xFF{line[column][1:]}),\n"
                            for line in lines if (camel[line[0]] in extra) == mine)
            body += f"\ninternal fun {receiver}.etesian{theme}() =\n    copy(\n{pairs}    )\n"
    write(out / "kotlin/compose-base/EtesianColors.kt",
          "// Written by tools/brand.py from brand/colors.txt\n"
          "package mozilla.components.compose.base.theme\n\n"
          "import androidx.compose.material3.ColorScheme\nimport androidx.compose.ui.graphics.Color\n" + body)
    return len(lines)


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
    shutil.copytree(BRAND / "kotlin", out / "kotlin")
    blank = pictures(src, out)
    count, languages = texts(src, out, props, about_page(out, props, lock))
    english(src, out)
    error_pages(src, out)
    shortcuts(src, out, props)
    roles = colours(src, out)
    manifest(src, out)
    print(f"names and looks: {count} texts in {languages} languages, {blank} pictures, {roles} colours")


main()

#!/usr/bin/env python3
# SPDX-License-Identifier: MPL-2.0
"""Fails when what we tell people is no longer what we do: tools/check-docs.py [--write]

Every patch needs a line in changes.txt, every line there needs its patch, and the lists in README.md (where the About
page has a link to) and the versions in NOTICE must be the ones made from changes.txt and upstream.lock. --write puts
them in.
"""
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent


def lines(path, sep):
    return [tuple(p.strip() for p in line.split(sep, 1)) for line in (HERE / path).read_text().splitlines()
            if line.strip() and not line.startswith("#")]


def main():
    wrong = []
    changes = lines("changes.txt", "|")
    lock = dict(lines("upstream.lock", " "))
    patches = {p.name for p in (HERE / "patches").glob("*.patch")}
    named = {kind for kind, _ in changes} - {"brand", "missing"}
    wrong += [f"changes.txt says nothing about patches/{p}" for p in sorted(patches - named)]
    wrong += [f"changes.txt names patches/{p}, which is not there" for p in sorted(named - patches)]
    source = f"{lock['url']}/tree/{lock['tag']}"
    engine = f"https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview-omni/{lock['engine']}/"
    blocks = {
        "README.md": {
            "changes": "\n".join(f"- {text}" for kind, text in changes if kind != "missing"),
            "missing": "\n".join(f"- {text}" for kind, text in changes if kind == "missing"),
            "version": f"This version is based on Firefox for Android {lock['version']} ([Mozilla's source]({source})).",
        },
        "NOTICE": {"version": f"Firefox for Android {lock['version']}: {source}\nGeckoView {lock['engine']}: {engine}"},
    }
    for name, parts in blocks.items():
        path = HERE / name
        text = path.read_text()
        for part, body in parts.items():
            pattern = re.compile(rf"(<!-- {part} -->\n).*?(<!-- /{part} -->)", re.S)
            if not pattern.search(text):
                wrong.append(f"{name} has no place for '{part}'")
                continue
            new = pattern.sub(lambda m: m[1] + body + "\n" + m[2], text)
            if new != text and "--write" not in sys.argv:
                wrong.append(f"'{part}' in {name} is not up to date: run tools/check-docs.py --write")
            text = new
        if "--write" in sys.argv:
            path.write_text(text)
    print("\n".join(wrong) or "changes.txt, README.md and NOTICE agree with the patches")
    return bool(wrong)


sys.exit(main())

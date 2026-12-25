#!/usr/bin/env python3
# SPDX-License-Identifier: MPL-2.0
"""Tests the keyboard shortcuts with a real (virtual) keyboard: tools/test-keys.py [emulator-5554]

Only on an emulator, with the app installed and past its first question. It closes every tab.
"""
import http.server
import json
import re
import subprocess
import sys
import threading
import time

SERIAL = sys.argv[1] if len(sys.argv) > 1 else "emulator-5554"
if not SERIAL.startswith("emulator-"):
    sys.exit("only on an emulator: the test closes every tab")
APP = "com.bompotis.etesian.browser"
KEYS = {"Ctrl": 29, "Shift": 42, "Tab": 15, "T": 20, "W": 17, "L": 38, "R": 19, "F": 33, "A": 30, "X": 45}
seen, failed = [], []


class Page(http.server.BaseHTTPRequestHandler):
    """Every page has a field, and tells which keys it gets."""

    def do_GET(self):
        seen.append(self.path)
        page = f"<title>{self.path}</title><input autofocus value=field><script>" \
            "addEventListener('keydown', e => fetch('/key/' + e.key))</script>"
        self.send_response(200)
        self.send_header("Content-Type", "text/html")
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(page.encode())

    def log_message(self, *_):
        pass


def adb(*args):
    return subprocess.run(["adb", "-s", SERIAL, *args], capture_output=True, text=True, check=False).stdout


def send(**command):
    keyboard.stdin.write(json.dumps({"id": 1, **command}) + "\n")
    keyboard.stdin.flush()


def press(*names, hold=0.05):
    seen.clear()
    for down, keys in ((1, names), (0, names[::-1])):
        for name in keys:
            send(command="inject", events=[1, KEYS[name], down, 0, 0, 0])
        time.sleep(hold if down else 1.5)


def screen():
    """(kind of tabs, how many, page), "find", or the text in the open address field."""
    xml = adb("exec-out", "uiautomator dump /dev/tty")
    if "find_in_page_query_text" in xml:
        return "find"
    field = re.search(r'text="([^"]*)" resource-id="ADDRESSBAR_SEARCH_BOX"', xml)
    if field:
        return field[1]
    tabs = re.search(r"(Non-private|Private) Tabs Open: (\d+)", xml)
    page = re.search(r"localhost:\d+/(\w+)\. ", xml)
    return (tabs[1], int(tabs[2]), page and page[1]) if tabs else None


def check(what, expected):
    for _ in range(4):
        found = screen()
        if found == expected:
            break
        time.sleep(1)
    print("ok   " if found == expected else "FAIL ", what, "" if found == expected else f"{found}, not {expected}")
    if found != expected:
        failed.append(what)


def tab(name):
    adb("shell", f"am start -a android.intent.action.VIEW -d http://localhost:{port}/{name} {APP}")
    time.sleep(3)


server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Page)
port = server.server_port
threading.Thread(target=server.serve_forever, daemon=True).start()
adb("reverse", f"tcp:{port}", f"tcp:{port}")
keyboard = subprocess.Popen(["adb", "-s", SERIAL, "shell", "uinput", "-"], stdin=subprocess.PIPE,
                            stdout=subprocess.DEVNULL, text=True)
send(command="register", name="Test keyboard", vid=0x18D1, pid=0x2C42, bus="usb",
     configuration=[{"type": 100, "data": [1]}, {"type": 101, "data": list(KEYS.values())}])
time.sleep(2)
adb("logcat", "-b", "crash", "-c")

tab("start")
while (now := screen()) and now[1] and now[2]:
    press("Ctrl", "W")
if not now:
    sys.exit("something is in front of the page: close it and start again")
for name in "abc":
    tab(name)
KIND = "Non-private"
check("three tabs", (KIND, 3, "c"))
press("Ctrl", "Tab")
check("Ctrl+Tab goes round", (KIND, 3, "a"))
press("Ctrl", "Shift", "Tab")
check("Ctrl+Shift+Tab goes back", (KIND, 3, "c"))
press("Ctrl", "Tab", hold=1.5)
check("a held Ctrl+Tab moves once", (KIND, 3, "a"))
press("Ctrl", "R")
if "/a" not in seen or "/key/r" in seen:
    failed.append("reload")
    print("FAIL  Ctrl+R loads the page again:", seen)
press("Ctrl", "F")
check("Ctrl+F opens find in page", "find")
press("Ctrl", "L")
check("Ctrl+L opens the address", f"http://localhost:{port}/a")
press("X")
check("with its text selected", "x")
press("Ctrl", "Tab")
check("Ctrl+Tab leaves the address field", (KIND, 3, "b"))
press("Ctrl", "T", hold=1.5)
check("a held Ctrl+T opens an empty address field", "")
press("Ctrl", "Shift", "Tab")
check("and no row of tabs", (KIND, 3, "c"))
press("Ctrl", "W", hold=1.5)
now = screen()
check("a held Ctrl+W closes one tab", (KIND, 2, now[2] if now else None))
press("Ctrl", "W")
press("Ctrl", "W")
check("the last tab leads to the start page", (KIND, 0, None))
press("Ctrl", "W")
press("Ctrl", "Tab")
check("where there is nothing to close", (KIND, 0, None))
if APP in adb("logcat", "-b", "crash", "-d"):
    failed.append("crash")
    print("FAIL  the app crashed")

keyboard.terminate()
adb("reverse", "--remove", f"tcp:{port}")
sys.exit(1 if failed else 0)

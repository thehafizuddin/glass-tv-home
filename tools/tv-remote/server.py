#!/usr/bin/env python3
"""Web remote for Glass TV: Quran on/off, next/previous surah, pick a surah, and the TV's remote keys.

It runs on a computer that can reach the TV over adb (TV_HOST). It listens on one address only
(--bind), so open it from a device on that private network. There is no login: whoever can reach
the address can control the TV. Only the commands listed below are sent to the TV.

  TV_HOST=100.68.102.40:5555 python3 tools/tv-remote/server.py --bind 100.104.89.33 --port 8765
"""
import argparse
import json
import os
import re
import subprocess
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
ZIKIR_SOURCE = REPO / "launcher/app/src/main/java/com/gathin/tvhome/ZikirPlayer.java"
STATUS_FILE = "/sdcard/Android/data/com.gathin.tvhome/files/quran-status.txt"
PACKAGE = "com.gathin.tvhome"

KEYS = {
    "up": "KEYCODE_DPAD_UP",
    "down": "KEYCODE_DPAD_DOWN",
    "left": "KEYCODE_DPAD_LEFT",
    "right": "KEYCODE_DPAD_RIGHT",
    "ok": "KEYCODE_DPAD_CENTER",
    "back": "KEYCODE_BACK",
    "home": "KEYCODE_HOME",
}
QURAN_ACTIONS = {
    "toggle": "com.gathin.tvhome.QURAN_TOGGLE",
    "next": "com.gathin.tvhome.QURAN_NEXT",
    "prev": "com.gathin.tvhome.QURAN_PREV",
    "select": "com.gathin.tvhome.QURAN_SELECT",
}

TV = os.environ.get("TV_HOST", "100.68.102.40:5555")
ADB_LOCK = threading.Lock()


def load_names():
    """Surah names, read from the launcher source so the two lists never drift apart."""
    text = ZIKIR_SOURCE.read_text(encoding="utf-8")
    block = text.split("NAMES = {", 1)[1].split("};", 1)[0]
    return re.findall(r'"([^"]+)"', block)


NAMES = load_names()


def adb(*args, timeout=25):
    """Runs one adb command for the TV. Returns (ok, output)."""
    with ADB_LOCK:
        try:
            done = subprocess.run(["adb", "-s", TV, *args], capture_output=True, text=True, timeout=timeout)
            out = (done.stdout + done.stderr).strip()
            return done.returncode == 0, out
        except subprocess.TimeoutExpired:
            return False, "The TV did not answer in time."


def tv_shell(*args):
    ok, out = adb("shell", *args)
    if not ok and ("offline" in out or "no devices" in out or "unauthorized" in out or "failed" in out):
        subprocess.run(["adb", "connect", TV], capture_output=True, text=True, timeout=15)
        ok, out = adb("shell", *args)
    return ok, out


def read_status():
    ok, out = tv_shell("cat", STATUS_FILE)
    if not ok:
        return {"ok": False, "error": "The TV is not reachable right now. Try again in a moment."}
    values = {}
    for line in out.splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            values[k.strip()] = v.strip()
    try:
        surah = int(values.get("surah", "0"))
    except ValueError:
        surah = 0
    return {
        "ok": True,
        "on": values.get("on") == "1",
        "surah": surah,
        "name": values.get("name", NAMES[0] if 0 <= surah < len(NAMES) else ""),
    }


class Handler(BaseHTTPRequestHandler):
    server_version = "GlassTVRemote/1.0"

    def log_message(self, fmt, *args):
        pass

    def send_json(self, code, data):
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def read_body(self):
        length = int(self.headers.get("Content-Length") or 0)
        if length <= 0 or length > 4096:
            return {}
        try:
            return json.loads(self.rfile.read(length).decode("utf-8"))
        except (ValueError, UnicodeDecodeError):
            return {}

    def do_GET(self):
        if self.path in ("/", "/index.html"):
            body = (HERE / "index.html").read_bytes()
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        elif self.path == "/api/status":
            self.send_json(200, read_status())
        elif self.path == "/api/surahs":
            self.send_json(200, {"names": NAMES})
        else:
            self.send_json(404, {"ok": False, "error": "Not found."})

    def do_POST(self):
        data = self.read_body()
        if self.path == "/api/key":
            key = KEYS.get(str(data.get("key", "")))
            if not key:
                return self.send_json(400, {"ok": False, "error": "Unknown button."})
            ok, out = tv_shell("input", "keyevent", key)
            return self.send_json(200 if ok else 502, {"ok": ok, "error": "" if ok else out})
        if self.path == "/api/quran":
            action = str(data.get("action", ""))
            if action not in QURAN_ACTIONS:
                return self.send_json(400, {"ok": False, "error": "Unknown Quran command."})
            args = ["am", "broadcast", "-a", QURAN_ACTIONS[action], "-p", PACKAGE]
            if action == "select":
                try:
                    index = int(data.get("index"))
                except (TypeError, ValueError):
                    return self.send_json(400, {"ok": False, "error": "Pick a surah first."})
                if not 0 <= index < len(NAMES):
                    return self.send_json(400, {"ok": False, "error": "Unknown surah."})
                args += ["--ei", "index", str(index)]
            ok, out = tv_shell(*args)
            if ok:
                # Give the TV a moment to write its status, then send the new state back.
                time.sleep(0.8)
            return self.send_json(200 if ok else 502, {"ok": ok, "error": "" if ok else out, "status": read_status()})
        self.send_json(404, {"ok": False, "error": "Not found."})


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--bind", required=True, help="address to listen on, e.g. the Tailscale IP of this computer")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    httpd = ThreadingHTTPServer((args.bind, args.port), Handler)
    print(f"Glass TV remote on http://{args.bind}:{args.port} (TV {TV})", flush=True)
    httpd.serve_forever()


if __name__ == "__main__":
    main()

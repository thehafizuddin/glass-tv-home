#!/usr/bin/env python3
"""Web remote for Glass TV: Quran on/off, next/previous surah, pick a surah, and the TV's remote keys.

It runs on a computer that can reach the TV over adb (TV_HOST). It listens on one address only
(--bind). With --user and --password-file, the page shows a login form and every command needs a
signed session cookie. The password is read from that file, never from the code. Repeat the pair for
more accounts. The cookie is Secure: people must open the page over https. Only the commands listed below are sent to the TV. With --icons-dir, app buttons show the
logos in that folder (<package>.png). The logos belong to other companies, so keep them outside the repo.

  TV_HOST=100.68.102.40:5555 python3 tools/tv-remote/server.py --bind 100.104.89.33 --port 8765 \
      --user you@example.com --password-file /path/outside/repo/remote-password.txt \
      --icons-dir /path/outside/repo/tv-app-icons
"""
import argparse
import hashlib
import hmac
import json
import os
import re
import secrets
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
    "volup": "KEYCODE_VOLUME_UP",
    "voldown": "KEYCODE_VOLUME_DOWN",
    "mute": "KEYCODE_VOLUME_MUTE",
}
QURAN_ACTIONS = {
    "toggle": "com.gathin.tvhome.QURAN_TOGGLE",
    "next": "com.gathin.tvhome.QURAN_NEXT",
    "prev": "com.gathin.tvhome.QURAN_PREV",
    "select": "com.gathin.tvhome.QURAN_SELECT",
}

TV = os.environ.get("TV_HOST", "100.68.102.40:5555")
ADB_LOCK = threading.Lock()
# Set by main(): [(username digest, password digest)]. Empty means the server runs without a login.
ACCOUNTS = []
SESSION_COOKIE = "tv_session"
SESSION_SECONDS = 24 * 60 * 60
# New on every start, so a restart (for example after a password change) signs everybody out.
SESSION_KEY = secrets.token_bytes(32)
FAILED_LOGIN_DELAY = 1.0  # seconds; logins are checked one at a time, so this limits password guessing
LOGIN_LOCK = threading.Lock()
_signed_out = {}  # session id -> expiry, for sessions ended before their time
_signed_out_lock = threading.Lock()


def digest(text):
    """Fixed-length form of a login value, so a comparison does not show its length."""
    return hashlib.sha256(text.encode("utf-8", "surrogatepass")).digest()


def add_account(user, password):
    ACCOUNTS.append((digest(user), digest(password)))


def check_login(user, password):
    """True when both values belong to one account. Every account is compared, in constant time."""
    user, password = digest(user), digest(password)
    found = False
    for good_user, good_password in ACCOUNTS:
        found |= hmac.compare_digest(user, good_user) & hmac.compare_digest(password, good_password)
    return found


def sign(text):
    return hmac.new(SESSION_KEY, text.encode("utf-8"), hashlib.sha256).hexdigest()


def new_session():
    body = f"{int(time.time()) + SESSION_SECONDS}.{secrets.token_hex(16)}"
    return f"{body}.{sign(body)}"


def read_session(value):
    """(session id, expiry) of a valid session, or None when it is forged, expired or signed out."""
    body, _, signature = value.rpartition(".")
    if not hmac.compare_digest(signature.encode("utf-8"), sign(body).encode("utf-8")):
        return None
    expiry, _, session_id = body.partition(".")
    if int(expiry) <= time.time() or session_id in _signed_out:
        return None
    return session_id, int(expiry)


def end_session(session):
    session_id, expiry = session
    now = time.time()
    with _signed_out_lock:
        for old in [k for k, v in _signed_out.items() if v <= now]:
            del _signed_out[old]
        _signed_out[session_id] = expiry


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


# Friendly names for apps the TV has. Anything not listed here shows its package name.
APP_LABELS = {
    "com.netflix.ninja": "Netflix",
    "com.google.android.youtube.tv": "YouTube",
    "com.google.android.youtube.tvmusic": "YouTube Music",
    "com.android.vending": "Play Store",
    "com.iqiyi.i18n.tv": "iQIYI",
    "com.stremio.one": "Stremio",
    "in.startv.hotstar.dplus.tv": "Hotstar",
    "net.flystream.tv": "FlyStream",
    "appnovatica.tv": "OTT Navigator",
    "com.aliftech.tvmalaysia": "TV Malaysia",
    "com.tailscale.ipn": "Tailscale",
    "com.mitv.gallery": "Gallery",
    "com.mitv.tvhome.mitvplus": "Mi Plus",
    "com.mitv.tvhome.atv": "Mi Home",
    "com.xiaomi.mitv.mediaexplorer": "Media Explorer",
    "com.xiaomi.mitv.smartshare": "Screen mirror",
}
# The only apps whose logo is served. A request is matched against this list; it never becomes a file path.
ICON_PACKAGES = (
    "appnovatica.tv",
    "com.google.android.youtube.tv",
    "com.google.android.youtube.tvmusic",
    "com.mitv.gallery",
    "com.mitv.tvhome.atv",
    "com.mitv.tvhome.mitvplus",
    "com.netflix.ninja",
    "com.xiaomi.mitv.mediaexplorer",
    "com.xiaomi.mitv.smartshare",
    "in.startv.hotstar.dplus.tv",
)
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
# Filled by main() from --icons-dir: {"/icons/<package>.png": PNG bytes}. Empty means names only.
ICONS = {}
# The page's own home screen icon. Phones may ask for it without the session cookie, so it needs no login.
# These exact addresses are the only ones; a request never becomes a file path.
HOME_ICONS = {
    "/apple-touch-icon.png": HERE / "apple-touch-icon-180.png",
    "/apple-touch-icon-1024.png": HERE / "apple-touch-icon-1024.png",
}
APPS_TTL = 600  # seconds to keep the app list before asking the TV again
_apps_cache = {"at": 0.0, "apps": []}


def load_icons(folder):
    """Reads the logos of the listed apps once. Missing files and files that are not PNG are skipped."""
    icons = {}
    for package in ICON_PACKAGES:
        try:
            data = (Path(folder) / f"{package}.png").read_bytes()
        except OSError:
            continue
        if data.startswith(PNG_MAGIC):
            icons[f"/icons/{package}.png"] = data
    return icons


def with_icon(app):
    """The app as the page sees it, with the address of its logo, or "" when there is none."""
    url = f"/icons/{app['package']}.png"
    return {**app, "icon": url if url in ICONS else ""}


def list_apps(force=False):
    """Apps the TV can open from its launcher, as {package, name, component}. Cached for a few minutes."""
    if not force and _apps_cache["apps"] and time.time() - _apps_cache["at"] < APPS_TTL:
        return _apps_cache["apps"]
    ok, out = tv_shell("cmd", "package", "query-activities", "--brief",
                       "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER")
    if not ok:
        return _apps_cache["apps"]
    seen, apps = set(), []
    for line in out.splitlines():
        s = line.strip()
        if not s or " " in s or "/" not in s or "=" in s or s.endswith(":"):
            continue
        pkg, _, act = s.partition("/")
        if pkg in seen or pkg == PACKAGE or not act:
            continue
        seen.add(pkg)
        apps.append({"package": pkg, "name": APP_LABELS.get(pkg, pkg), "component": s})
    apps.sort(key=lambda a: a["name"].lower())
    _apps_cache.update(at=time.time(), apps=apps)
    return apps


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

    def send_json(self, code, data, headers=None):
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        for name, value in (headers or {}).items():
            self.send_header(name, value)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def session(self):
        for part in (self.headers.get("Cookie") or "").split(";"):
            name, _, value = part.strip().partition("=")
            if name == SESSION_COOKIE:
                found = read_session(value)
                if found:
                    return found
        return None

    def is_allowed(self):
        return not ACCOUNTS or self.session() is not None

    def deny(self):
        self.send_json(401, {"ok": False, "error": "Login needed."})

    def send_page(self):
        """index.html in one of three views: login, signed-in, or open (a server without a login)."""
        view = "open" if not ACCOUNTS else "signed-in" if self.session() else "login"
        html = (HERE / "index.html").read_text(encoding="utf-8")
        body = html.replace('data-view="open"', f'data-view="{view}"', 1).encode("utf-8")
        self.send_response(401 if view == "login" else 200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Frame-Options", "DENY")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def send_png(self, body):
        self.send_response(200)
        self.send_header("Content-Type", "image/png")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Cache-Control", "private, max-age=86400")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def cookie_header(self, value, seconds):
        return {"Set-Cookie": f"{SESSION_COOKIE}={value}; Max-Age={seconds}; Path=/; HttpOnly; Secure; SameSite=Lax"}

    def login(self, data):
        user, password = data.get("username"), data.get("password")
        with LOGIN_LOCK:
            ok = isinstance(user, str) and isinstance(password, str) and check_login(user, password)
            if not ok:
                time.sleep(FAILED_LOGIN_DELAY)
        if not ok:
            return self.send_json(401, {"ok": False, "error": "Wrong username or password."})
        self.send_json(200, {"ok": True}, self.cookie_header(new_session(), SESSION_SECONDS))

    def logout(self):
        session = self.session()
        if session:
            end_session(session)
        self.send_json(200, {"ok": True}, self.cookie_header("", 0))

    def read_body(self):
        length = int(self.headers.get("Content-Length") or 0)
        if length <= 0 or length > 4096:
            return {}
        try:
            data = json.loads(self.rfile.read(length).decode("utf-8"))
        except (ValueError, UnicodeDecodeError):
            return {}
        return data if isinstance(data, dict) else {}

    def do_GET(self):
        if self.path in ("/", "/index.html"):
            return self.send_page()
        if self.path in HOME_ICONS:
            return self.send_png(HOME_ICONS[self.path].read_bytes())
        if not self.is_allowed():
            return self.deny()
        if self.path == "/api/status":
            self.send_json(200, read_status())
        elif self.path == "/api/surahs":
            self.send_json(200, {"names": NAMES})
        elif self.path == "/api/apps":
            apps = [with_icon(a) for a in list_apps()]
            self.send_json(200, {"ok": bool(apps), "apps": apps, "error": "" if apps else "The TV's app list is not available right now."})
        elif self.path in ICONS:
            self.send_png(ICONS[self.path])
        else:
            self.send_json(404, {"ok": False, "error": "Not found."})

    def do_POST(self):
        data = self.read_body()
        if self.path == "/api/login":
            return self.login(data)
        if self.path == "/api/logout":
            return self.logout()
        if not self.is_allowed():
            return self.deny()
        if self.path == "/api/key":
            key = KEYS.get(str(data.get("key", "")))
            if not key:
                return self.send_json(400, {"ok": False, "error": "Unknown button."})
            ok, out = tv_shell("input", "keyevent", key)
            return self.send_json(200 if ok else 502, {"ok": ok, "error": "" if ok else out})
        if self.path == "/api/launch":
            package = str(data.get("package", ""))
            app = next((a for a in list_apps() if a["package"] == package), None)
            if not app:
                return self.send_json(400, {"ok": False, "error": "That app is not on the TV."})
            ok, out = tv_shell("am", "start", "-n", app["component"])
            if ok and "Error" in out:
                ok = False
            return self.send_json(200 if ok else 502, {"ok": ok, "error": "" if ok else "Could not open " + app["name"] + "."})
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
    parser.add_argument("--user", action="append", default=[],
                        help="username for the login (needs --password-file); repeat the pair for more accounts")
    parser.add_argument("--password-file", action="append", default=[],
                        help="file holding the login password (keep it outside the repo)")
    parser.add_argument("--icons-dir", help="folder with app logos named <package>.png (keep it outside the repo)")
    args = parser.parse_args()
    if args.icons_dir:
        ICONS.update(load_icons(args.icons_dir))
    if len(args.user) != len(args.password_file):
        parser.error("give one --password-file for each --user")
    for user, password_file in zip(args.user, args.password_file):
        password = Path(password_file).read_text(encoding="utf-8").strip()
        if not user or not password:
            parser.error("a username or a password file is empty")
        add_account(user, password)
    httpd = ThreadingHTTPServer((args.bind, args.port), Handler)
    login = "with login" if ACCOUNTS else "WITHOUT login"
    print(f"Glass TV remote on http://{args.bind}:{args.port} (TV {TV}, {login})", flush=True)
    httpd.serve_forever()


if __name__ == "__main__":
    main()

"""The TV remote's login: accounts, session cookie and logout. No TV is contacted; the passwords are made up."""
import http.client
import importlib.util
import json
import struct
import threading
import unittest
from http.server import ThreadingHTTPServer
from pathlib import Path
from unittest import mock

SERVER = Path(__file__).resolve().parents[1] / "tools/tv-remote/server.py"
spec = importlib.util.spec_from_file_location("tv_remote_server", SERVER)
remote = importlib.util.module_from_spec(spec)
spec.loader.exec_module(remote)

OWNER = ("owner@example.com", "made-up-owner-pass")
ADMIN = ("superadmin", "made-up-admin-pass")


class LoginTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.patches = [
            mock.patch.object(remote, "ACCOUNTS", []),
            mock.patch.object(remote, "FAILED_LOGIN_DELAY", 0),
            mock.patch.object(remote, "adb", side_effect=AssertionError("a login test must not reach the TV")),
        ]
        for patch in cls.patches:
            patch.start()
        remote.add_account(*OWNER)
        remote.add_account(*ADMIN)
        cls.httpd = ThreadingHTTPServer(("127.0.0.1", 0), remote.Handler)
        threading.Thread(target=cls.httpd.serve_forever, daemon=True).start()

    @classmethod
    def tearDownClass(cls):
        cls.httpd.shutdown()
        cls.httpd.server_close()
        for patch in cls.patches:
            patch.stop()

    def ask(self, method, path, body=None, cookie=None, headers=None):
        conn = http.client.HTTPConnection("127.0.0.1", self.httpd.server_port, timeout=5)
        headers = dict(headers or {})
        if cookie:
            headers["Cookie"] = cookie
        conn.request(method, path, None if body is None else json.dumps(body), headers)
        response = conn.getresponse()
        data = response.read()
        if response.getheader("Content-Type") != "image/png":
            data = data.decode("utf-8")
        conn.close()
        return response, data

    def login(self, user, password):
        response, _ = self.ask("POST", "/api/login", {"username": user, "password": password})
        return response.status, response.getheader("Set-Cookie")

    def sign_in(self, account):
        status, cookie = self.login(*account)
        self.assertEqual(status, 200)
        return cookie.split(";")[0]

    def test_without_a_session(self):
        response, page = self.ask("GET", "/")
        self.assertEqual(response.status, 401)
        self.assertIsNone(response.getheader("WWW-Authenticate"), "the browser must not show its own popup")
        self.assertIn('data-view="login"', page)
        for method, path in (("GET", "/api/status"), ("GET", "/api/surahs"), ("GET", "/api/apps"),
                             ("GET", "/icons/com.netflix.ninja.png"), ("POST", "/api/key"),
                             ("POST", "/api/launch"), ("POST", "/api/quran")):
            self.assertEqual(self.ask(method, path, {} if method == "POST" else None)[0].status, 401, path)

    def test_both_accounts_sign_in(self):
        for account in (OWNER, ADMIN):
            with self.subTest(user=account[0]):
                status, cookie = self.login(*account)
                self.assertEqual(status, 200)
                for flag in ("HttpOnly", "Secure", "SameSite=Lax", "Path=/", f"Max-Age={remote.SESSION_SECONDS}"):
                    self.assertIn(flag, cookie)
                response, page = self.ask("GET", "/", cookie=cookie.split(";")[0])
                self.assertEqual(response.status, 200)
                self.assertIn('data-view="signed-in"', page)
                self.assertEqual(self.ask("GET", "/api/surahs", cookie=cookie.split(";")[0])[0].status, 200)

    def test_wrong_logins_fail(self):
        for user, password in ((OWNER[0], "wrong"), (ADMIN[0], "wrong"), (OWNER[0], ADMIN[1]), (ADMIN[0], OWNER[1]),
                               ("nobody", OWNER[1]), ("", ""), (None, None), (ADMIN[0], ["x"])):
            with self.subTest(user=user):
                self.assertEqual(self.login(user, password), (401, None))

    def test_logout_ends_the_session(self):
        cookie = self.sign_in(OWNER)
        other = self.sign_in(ADMIN)
        response, _ = self.ask("POST", "/api/logout", {}, cookie=cookie)
        self.assertEqual(response.status, 200)
        self.assertIn("Max-Age=0", response.getheader("Set-Cookie"))
        self.assertEqual(self.ask("GET", "/api/surahs", cookie=cookie)[0].status, 401, "a kept copy must not work")
        self.assertEqual(self.ask("GET", "/api/surahs", cookie=other)[0].status, 200)

    def test_home_screen_icons(self):
        for path, size in (("/apple-touch-icon.png", 180), ("/apple-touch-icon-1024.png", 1024)):
            with self.subTest(path=path):
                response, data = self.ask("GET", path)
                self.assertEqual((response.status, response.getheader("Content-Type")), (200, "image/png"))
                self.assertEqual(data[:8], remote.PNG_MAGIC)
                self.assertEqual(struct.unpack(">II", data[16:24]), (size, size))
        cookie = self.sign_in(OWNER)
        for path in ("/apple-touch-icon-180.png", "/apple-touch-icon-512.png", "/apple-touch-icon.png/../server.py",
                     "/apple-touch-icon.png/..%2fserver.py", "/../tv-remote/server.py", "//etc/passwd", "/server.py"):
            with self.subTest(path=path):
                self.assertEqual(self.ask("GET", path)[0].status, 401, "nothing else is open without a login")
                self.assertEqual(self.ask("GET", path, cookie=cookie)[0].status, 404)

    def test_changed_and_expired_sessions_fail(self):
        cookie = self.sign_in(OWNER)
        name, value = cookie.split("=", 1)
        expiry, session_id, signature = value.split(".")
        for bad in ("", "x", "..", f"{int(expiry) + 999}.{session_id}.{signature}", f"{expiry}.{session_id}.é"):
            self.assertEqual(self.ask("GET", "/api/surahs", headers={"Cookie": f"{name}={bad}".encode("utf-8")})[0].status, 401, bad)
        with mock.patch.object(remote.time, "time", return_value=int(expiry) + 1):
            self.assertIsNone(remote.read_session(value))


if __name__ == "__main__":
    unittest.main()

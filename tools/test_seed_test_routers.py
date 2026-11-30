import contextlib
import io
import json
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import seed_test_routers as seeder


class FakeApi(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_POST(self):
        token = self.headers.get("Authorization")
        size = int(self.headers["Content-Length"])
        payload = json.loads(self.rfile.read(size))
        if token == "Bearer redirect-test":
            self.send_response(302)
            self.send_header("Location", "http://127.0.0.1:1/should-not-follow")
            self.end_headers()
            return
        if token != "Bearer admin-test":
            status = 403
        elif payload["hostname"].endswith("0002.local"):
            status = 409
        else:
            status = 201
        self.send_response(status)
        self.end_headers()
        self.wfile.write(b"{}")


class SeederTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = ThreadingHTTPServer(("127.0.0.1", 0), FakeApi)
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.endpoint = seeder.local_api_endpoint(f"http://127.0.0.1:{cls.server.server_port}")

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join()

    def test_unique_and_contract_compatible_samples(self):
        devices = [seeder.device_for(n) for n in range(1, 10001)]
        self.assertEqual(len({d["hostname"] for d in devices}), 10000)
        self.assertEqual(len({d["managementIp"] for d in devices}), 10000)
        self.assertEqual(devices[0]["vendor"], "CISCO_IOS_XE")
        self.assertEqual(devices[254]["managementIp"], "10.250.1.1")

    def test_success_and_conflict_are_counted(self):
        with contextlib.redirect_stdout(io.StringIO()):
            result = seeder.seed(self.endpoint, "admin-test", 1, 3)
        self.assertEqual(result, seeder.SeedResult(created=2, conflicts=1))

    def test_forbidden_stops_immediately(self):
        result = seeder.seed(self.endpoint, "operator-test", 1, 3)
        self.assertEqual(result.created, 0)
        self.assertIn("403", result.failure)

    def test_redirect_is_not_followed(self):
        result = seeder.seed(self.endpoint, "redirect-test", 1, 1)
        self.assertEqual(result.created, 0)
        self.assertIn("302", result.failure)

    def test_rejects_nonlocal_or_credential_urls(self):
        for url in ["https://example.com", "http://localhost.evil.test", "http://user:password@localhost:8080", "http://localhost:8080/api"]:
            with self.subTest(url=url), self.assertRaises(ValueError):
                seeder.local_api_endpoint(url)

    def test_invalid_range_is_rejected(self):
        with self.assertRaises(ValueError): seeder.validate_plan(10000, 2)
        with self.assertRaises(ValueError): seeder.validate_plan(1, 1001)

if __name__ == "__main__":
    unittest.main()

import tempfile
import unittest
import uuid
from pathlib import Path
import server

class ServerTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        server.DB = Path(self.temp.name) / "test.db"
        self.issue = dict(id=str(uuid.uuid4()), title="Test", description="Details",
                          priority="Medium", status="Open", createdAt=1, version=0,
                          deleted=False, mutationId=str(uuid.uuid4()))
    def tearDown(self):
        self.temp.cleanup()
    def test_crud_conflict_and_idempotency(self):
        code, first = server.save(self.issue["id"], self.issue)
        self.assertEqual(code, 200)
        self.assertEqual(server.save(self.issue["id"], self.issue)[1], first)
        updated = dict(first, title="Updated", mutationId=str(uuid.uuid4()))
        code, second = server.save(updated["id"], updated)
        self.assertEqual(second["version"], 2)
        stale = dict(first, title="Stale", mutationId=str(uuid.uuid4()))
        self.assertEqual(server.save(stale["id"], stale)[0], 409)
        deleted = dict(second, deleted=True, mutationId=str(uuid.uuid4()))
        self.assertTrue(server.save(deleted["id"], deleted)[1]["deleted"])
        with server.connect() as db:
            self.assertEqual(db.execute("SELECT count(*) FROM issues").fetchone()[0], 1)
    def test_rest_endpoints(self):
        import json
        import threading
        from urllib.request import Request, urlopen
        from urllib.error import HTTPError
        http = server.HTTPServer(("127.0.0.1", 0), server.Handler)
        thread = threading.Thread(target=http.serve_forever, daemon=True)
        thread.start()
        base = "http://127.0.0.1:" + str(http.server_port)
        def put(value):
            request = Request(base + "/issues/" + value["id"],
                              data=json.dumps(value).encode(), method="PUT",
                              headers={"Content-Type": "application/json"})
            with urlopen(request, timeout=5) as response:
                return json.load(response)
        try:
            saved = put(self.issue)
            self.assertEqual(saved["version"], 1)
            with urlopen(base + "/issues", timeout=5) as response:
                self.assertEqual(json.load(response)[0]["title"], "Test")
            stale = dict(self.issue, mutationId=str(uuid.uuid4()))
            with self.assertRaises(HTTPError) as conflict:
                put(stale)
            self.assertEqual(conflict.exception.code, 409)
            invalid = dict(saved, title="", mutationId=str(uuid.uuid4()))
            with self.assertRaises(HTTPError) as validation:
                put(invalid)
            self.assertEqual(validation.exception.code, 422)
        finally:
            http.shutdown()
            http.server_close()
            thread.join()
    def test_length_limits(self):
        self.issue["title"] = "a" * 121
        with self.assertRaises(ValueError):
            server.save(self.issue["id"], self.issue)
        self.issue["title"] = "a" * 120
        self.issue["description"] = "a" * 4001
        with self.assertRaises(ValueError):
            server.save(self.issue["id"], self.issue)
        self.issue["description"] = "a" * 4000
        self.assertEqual(server.save(self.issue["id"], self.issue)[0], 200)

    def test_invalid_input(self):
        self.issue["title"] = "   "
        with self.assertRaises(ValueError):
            server.save(self.issue["id"], self.issue)

if __name__ == "__main__":
    unittest.main()

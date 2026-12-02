"""Local educational REST server. No third-party dependencies."""
import json
import sqlite3
import uuid
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path

DB = Path(__file__).with_name("issues.db")

from contextlib import contextmanager

@contextmanager
def connect():
    db = sqlite3.connect(DB)
    try:
        db.execute("CREATE TABLE IF NOT EXISTS issues (id TEXT PRIMARY KEY, data TEXT NOT NULL)")
        db.execute("CREATE TABLE IF NOT EXISTS mutations (id TEXT PRIMARY KEY, data TEXT NOT NULL)")
        with db:
            yield db
    finally:
        db.close()

def save(identifier, value):
    if str(uuid.UUID(identifier)) != identifier or value.get("id") != identifier:
        raise ValueError("Invalid UUID")
    if not isinstance(value.get("title"), str) or not value["title"].strip():
        raise ValueError("Title is required")
    if not isinstance(value.get("description"), str):
        raise ValueError("Description must be text")
    if len(value["title"]) > 120 or len(value["description"]) > 4000:
        raise ValueError("Title or description too long")
    if value.get("priority") not in ("Low", "Medium", "High") or value.get("status") not in ("Open", "In progress", "Closed"):
        raise ValueError("Invalid priority or status")
    if type(value.get("version")) is not int or value["version"] < 0 or type(value.get("createdAt")) is not int or type(value.get("deleted")) is not bool:
        raise ValueError("Invalid version, date or deletion flag")
    token = str(uuid.UUID(value["mutationId"]))
    with connect() as db:
        db.execute("BEGIN IMMEDIATE")
        replay = db.execute("SELECT data FROM mutations WHERE id=?", (token,)).fetchone()
        if replay:
            return 200, json.loads(replay[0])
        row = db.execute("SELECT data FROM issues WHERE id=?", (identifier,)).fetchone()
        old = json.loads(row[0]) if row else None
        if value["version"] != (old["version"] if old else 0):
            return 409, {"error": "Version conflict"}
        result = {key: value[key] for key in ("id", "title", "description", "priority", "status", "createdAt", "deleted", "mutationId")}
        result.update(version=value["version"] + 1, syncState="Synchronized", revision=0)
        encoded = json.dumps(result)
        db.execute("INSERT OR REPLACE INTO issues VALUES (?,?)", (identifier, encoded))
        db.execute("INSERT INTO mutations VALUES (?,?)", (token, encoded))
        return 200, result

class Handler(BaseHTTPRequestHandler):
    def respond(self, code, data):
        body = json.dumps(data).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path != "/issues":
            return self.respond(404, {"error": "Not found"})
        with connect() as db:
            self.respond(200, [json.loads(row[0]) for row in db.execute("SELECT data FROM issues")])

    def do_PUT(self):
        if not self.path.startswith("/issues/"):
            return self.respond(404, {"error": "Not found"})
        try:
            length = int(self.headers.get("Content-Length", 0))
            if length < 1 or length > 65536:
                raise ValueError("Invalid request size")
            value = json.loads(self.rfile.read(length))
            code, data = save(self.path.removeprefix("/issues/"), value)
            self.respond(code, data)
        except (ValueError, KeyError, TypeError, AttributeError):
            self.respond(422, {"error": "Invalid issue"})
        except sqlite3.Error:
            self.respond(503, {"error": "Database unavailable"})

if __name__ == "__main__":
    print("Bug Tracker listening on port 8000", flush=True)
    HTTPServer(("127.0.0.1", 8000), Handler).serve_forever()

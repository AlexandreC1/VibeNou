import json
import subprocess
import time
import urllib.error
import urllib.request
import uuid

SERVER = "http://127.0.0.1:8080"
AROUND = "http://127.0.0.1:2526"


def call(path, body=None, token=None, method=None, raw=None):
    data = raw if raw is not None else None if body is None else json.dumps(body).encode()
    headers = {"Content-Type": "application/octet-stream" if raw is not None else "application/json"} if data is not None else {}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(f"{SERVER}/v1{path}", data, headers, method=method or ("POST" if data is not None else "GET"))
    try:
        with urllib.request.urlopen(request, timeout=20) as reply:
            return reply.status, json.loads(reply.read() or b"{}")
    except urllib.error.HTTPError as error:
        return error.code, {}


def around(what):
    return json.loads(urllib.request.urlopen(f"{AROUND}/{what}", timeout=20).read())


def mailed(email, after=0):
    for _ in range(40):
        codes = [one["code"] for one in around("letters") if one["to"] == email]
        if len(codes) > after:
            return codes[-1]
        time.sleep(0.5)
    raise RuntimeError(f"no letter for {email}")


def sql(query):
    done = subprocess.run(["docker", "exec", "lab-db", "psql", "-U", "postgres", "-p", "5546", "vibenou", "-Atc", query], capture_output=True, text=True)
    if done.returncode:
        raise RuntimeError(done.stderr)
    return done.stdout.strip()


def fetch(link):
    request = urllib.request.Request(link.replace("10.0.2.2", "127.0.0.1"), headers={"Host": link.split("/")[2]})
    return urllib.request.urlopen(request, timeout=20).read()


class Member:
    def __init__(self, name, gender, seeking, lives, interests, hidden=False):
        self.name = name
        self.email = f"{name.lower()}@example.com"
        made = call("/auth/join", {"email": self.email, "password": "lakay2026"})[1]
        self.id, self.token = made["id"], made["token"]
        self.ask("/auth/code", {})
        assert self.ask("/auth/confirm", {"code": mailed(self.email)})[0] == 200
        assert self.ask("/me/profile", {
            "name": name, "born": "1993-01-15", "gender": gender, "seeking": seeking, "from": "Okap", "livesIn": lives, "interests": interests,
            "moments": [{"prompt": "MySunday", "answer": "Yon bas konpa ki pran tan l."}], "photoHidden": hidden,
        }, "PUT")[0] == 200

    def ask(self, path, body=None, method=None):
        return call(path, body, self.token, method)

    def messages(self, other):
        status, found = self.ask(f"/chats/{other}/messages")
        return status, [one["text"] for one in found.get("lines", [])]

    def say(self, other, words):
        return self.ask(f"/chats/{other}/messages", {"id": str(uuid.uuid4()), "text": words})[0]

    def block(self, other):
        return self.ask(f"/blocks/{other}", {"name": "x"}, "PUT")[0]

    def unblock(self, other):
        return self.ask(f"/blocks/{other}", method="DELETE")[0]

    def photo(self, other):
        photo = self.ask(f"/members/{other}")[1].get("photo", {})
        return photo.get("state"), len(fetch(photo["card"])) if "card" in photo else 0

import base64
import json
import time
import urllib.error
import urllib.request

HOST = "http://127.0.0.1"
AUTH = f"{HOST}:9099"
ROOT = "projects/demo-vibenou/databases/(default)/documents"
DATA = f"{HOST}:8080/v1"


def text(value):
    return {"stringValue": value}


def number(value):
    return {"integerValue": str(value)}


def flag(value):
    return {"booleanValue": value}


def many(values):
    return {"arrayValue": {"values": values}}


def fields(values):
    return {"mapValue": {"fields": values}}


def call(url, body=None, token="owner", form=False):
    data = None if body is None else (body.encode() if form else json.dumps(body).encode())
    kind = "application/x-www-form-urlencoded" if form else "application/json"
    headers = {"Content-Type": kind}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(url, data, headers)
    try:
        with urllib.request.urlopen(request, timeout=20) as reply:
            return reply.status, json.loads(reply.read() or b"{}")
    except urllib.error.HTTPError as error:
        return error.code, {}


def confirm_newest(email):
    codes = call(f"{AUTH}/emulator/v1/projects/demo-vibenou/oobCodes")[1]["oobCodes"]
    call([c for c in codes if c["requestType"] == "VERIFY_EMAIL" and c["email"] == email][-1]["oobLink"])


class Member:
    def __init__(self, name, gender, seeking, lives, interests, hidden=False):
        self.name = name
        self.email = f"{name.lower()}@example.com"
        self.password = "lakay2026"
        accounts = f"{AUTH}/identitytoolkit.googleapis.com/v1/accounts"
        made = call(f"{accounts}:signUp?key=lab", {"email": self.email, "password": self.password, "returnSecureToken": True}, None)[1]
        self.id, self.token = made["localId"], made["idToken"]
        call(f"{accounts}:sendOobCode?key=lab", {"requestType": "VERIFY_EMAIL", "idToken": self.token}, None)
        confirm_newest(self.email)
        form = f"grant_type=refresh_token&refresh_token={made['refreshToken']}"
        self.token = call(f"{AUTH}/securetoken.googleapis.com/v1/token?key=lab", form, None, form=True)[1]["id_token"]
        likes = many([text(one) for one in interests])
        account = {
            "uid": text(self.id), "email": text(self.email), "name": text(name), "age": number(33), "bio": text(""),
            "gender": text(gender), "preferredGender": text(seeking), "interests": likes,
        }
        card = {
            "name": text(name), "age": number(33), "from": text("Okap"), "livesIn": text(lives), "interests": likes,
            "moments": many([fields({"prompt": text("MySunday"), "answer": text("Yon bas konpa ki pran tan l.")})]),
            "photoHidden": flag(hidden), "hasPhoto": flag(False),
        }
        assert self.commit(
            self.write(f"users/{self.id}", account, ["createdAt", "lastActive"]),
            self.write(f"profiles/{self.id}", card, ["updatedAt"]),
        ) == 200

    def write(self, path, values, now=(), only=None, add=None):
        write = {"update": {"name": f"{ROOT}/{path}", "fields": values}}
        changes = [{"fieldPath": one, "setToServerValue": "REQUEST_TIME"} for one in now]
        changes += [{"fieldPath": key, "increment": number(value)} for key, value in (add or {}).items()]
        if changes:
            write["updateTransforms"] = changes
        if only is not None:
            write["updateMask"] = {"fieldPaths": only}
        return write

    def commit(self, *writes):
        return call(f"{DATA}/{ROOT}:commit", {"writes": list(writes)}, self.token)[0]

    def get(self, path):
        return call(f"{DATA}/{ROOT}/{path}", token=self.token)

    def room(self, other):
        return "chatRooms/" + "_".join(sorted([self.id, other]))

    def messages(self, other):
        status, found = self.get(f"{self.room(other)}/messages?pageSize=100")
        rows = sorted(found.get("documents", []), key=lambda one: one["fields"]["timestamp"]["timestampValue"])
        return status, [one["fields"]["message"]["stringValue"] for one in rows]

    def say(self, other, words, answer=False):
        head = {"lastMessage": text(words), "lastSender": text(self.id)}
        if answer:
            head["answered"] = flag(True)
        room = self.room(other)
        body = {"senderId": text(self.id), "receiverId": text(other), "message": text(words), "isRead": flag(False)}
        return self.commit(
            self.write(room, head, ["lastMessageTime"], list(head), {f"unreadCount.`{other}`": 1}),
            self.write(f"{room}/messages/t{time.time_ns()}", body, ["timestamp"]),
        )

    def block(self, other):
        return self.commit(
            self.write(f"users/{self.id}/blockedUsers/{other}", {"reason": text("block"), "name": text("x")}, ["blockedAt"]),
            self.write(self.room(other), {"closedBy": text(self.id)}, only=["closedBy"]),
        )

    def unblock(self, other):
        return self.commit(
            {"delete": f"{ROOT}/users/{self.id}/blockedUsers/{other}"},
            self.write(self.room(other), {}, only=["closedBy"]),
        )

    def photo(self, other):
        status, found = self.get(f"profiles/{other}/photo/current")
        return status, len(base64.b64decode(found.get("fields", {}).get("image", {}).get("bytesValue", "")))

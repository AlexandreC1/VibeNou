import base64
import io
import json
import re
import subprocess
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

MODE, APK, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
APP = f"com.vibenou.vibenou.{MODE}"
DATA = "http://127.0.0.1:8080/v1/projects/demo-vibenou/databases/(default)/documents"
OUT.mkdir(parents=True, exist_ok=True)
log = open(OUT / "log.txt", "w")


def adb(*args, check=True):
    done = subprocess.run(["adb", *args], capture_output=True, check=False)
    if check and done.returncode:
        raise RuntimeError(f"adb {args}: {done.stderr.decode()}")
    return done.stdout


def sh(command, check=False):
    return adb("shell", command, check=check).decode(errors="replace")


def say(text):
    print(text, flush=True)
    log.write(text + "\n")
    log.flush()


def shot(name):
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))
    say(f"shot {name}")
    describe()


def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/ui.xml")
        raw = adb("exec-out", "cat", "/sdcard/ui.xml", check=False)
        if raw.startswith(b"<?xml"):
            return list(ET.fromstring(raw.decode()).iter("node"))
        time.sleep(1)
    return []


def describe():
    density = int(re.findall(r"\d+", sh("wm density"))[-1]) / 160
    for node in nodes():
        words = node.get("text") or node.get("content-desc")
        if words:
            x1, y1, x2, y2 = (round(int(v) / density) for v in re.findall(r"-?\d+", node.get("bounds")))
            say(f"    {x1:>4} {y1:>4} {x2 - x1:>4}x{y2 - y1:<4} {words}")


def find(text, last=False, partial=False):
    hits = []
    for node in nodes():
        for key in ("text", "content-desc"):
            value = node.get(key) or ""
            if value == text or (partial and text in value):
                x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", node.get("bounds")))
                if x2 > x1 and y2 > y1:
                    hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
                break
    return (hits[-1] if last else hits[0]) if hits else None


def tap(text, wait=1.2, **how):
    for _ in range(8):
        at = find(text, **how)
        if at:
            sh(f"input tap {at[0]} {at[1]}")
            time.sleep(wait)
            return
        time.sleep(1)
    shot(f"missing-{re.sub('[^a-zA-Z]', '', text)}")
    raise RuntimeError(f"not on screen: {text}")


def expect(text, **how):
    for _ in range(12):
        if find(text, **how):
            say(f"ok {text}")
            return
        time.sleep(1)
    shot(f"missing-{re.sub('[^a-zA-Z]', '', text)}")
    raise RuntimeError(f"not on screen: {text}")


def launch(clear=True):
    if clear:
        sh(f"pm clear {APP}")
    sh(f"am start -W -n {APP}/com.vibenou.app.MainActivity")
    time.sleep(3)


def swipe_up(amount=0.45):
    size = re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]
    w, h = int(size[0]), int(size[1])
    sh(f"input swipe {w // 2} {int(h * .72)} {w // 2} {int(h * (.72 - amount))} 420")
    time.sleep(1.2)


def swipe_down():
    size = re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]
    w, h = int(size[0]), int(size[1])
    for _ in range(2):
        sh(f"input swipe {w // 2} {int(h * .3)} {w // 2} {int(h * .75)} 300")
        time.sleep(0.8)


def online():
    for _ in range(60):
        if "VALIDATED" in sh("dumpsys connectivity | grep -E 'NetworkAgentInfo.*VALIDATED' | head -1"):
            say("ok online")
            return
        time.sleep(1)
    raise RuntimeError("phone has no internet")


def demo():
    sh("settings put global sysui_demo_allowed 1")
    base = "am broadcast -a com.android.systemui.demo -e command"
    sh(f"{base} enter")
    sh(f"{base} clock -e hhmm 1830")
    sh(f"{base} battery -e level 100 -e plugged false")
    sh(f"{base} network -e wifi show -e level 4")
    sh(f"{base} notifications -e visible false")


def setup():
    adb("install", "-r", APK)
    sh("settings put secure show_ime_with_hard_keyboard 1")
    demo()
    online()


def type_in(field, text, **how):
    tap(field, **how)
    sh("input text " + "'" + text.replace(" ", "%s") + "'")
    time.sleep(0.8)


def finish():
    say(sh(f"dumpsys meminfo {APP} | grep -E 'TOTAL PSS|TOTAL:'"))
    crashes = sh("logcat -d -b crash").strip()
    crashed = sorted(set(re.findall(r"(?:Cmdline|Process): ([\w.:]+)", crashes)))
    say(f"crash log: {', '.join(crashed) or crashes or 'empty'}")
    if any(name.startswith(APP) for name in crashed) or (crashes and not crashed):
        raise RuntimeError(f"the app crashed\n{crashes[:6000]}")


def big_photo():
    from PIL import Image
    source = Image.open(Path(__file__).parent.parent / "android/src/main/res/drawable-nodpi/photo_window.webp").convert("RGB")
    grain = Image.effect_noise((3024, 4032), 40).convert("RGB")
    upright = Image.blend(source.resize((3024, 4032)), grain, 0.12)
    exif = Image.Exif()
    exif[0x0112] = 6
    exif[0x010F] = "TestCamera"
    exif.get_ifd(0x8825).update({1: "N", 2: (18.0, 14.0, 5.0), 3: "W", 4: (72.0, 32.0, 6.0)})
    path = OUT / "camera.jpg"
    upright.rotate(90, expand=True).save(path, quality=93, exif=exif)
    say(f"camera photo {path.stat().st_size} bytes")
    adb("push", str(path), "/sdcard/Pictures/camera.jpg")
    path.unlink()
    sh("content call --uri content://media --method scan_volume --arg external_primary")
    time.sleep(3)


def ask(url):
    request = urllib.request.Request(url, headers={"Authorization": "Bearer owner"})
    return urllib.request.urlopen(request, timeout=20).read()


def answers(name):
    tap("Non ou")
    for text in (name, "17", "Okay", "Miyami"):
        sh(f"input text {text}")
        time.sleep(0.6)
        if text == "Miyami":
            shot("31-typing")
        sh("input keyevent 66")
        time.sleep(0.8)
    expect("Fòk ou gen 18 an pou w sèvi ak VibeNou.")
    shot("31-too-young")
    tap("Laj ou")
    sh("input keyevent 123 67 67")
    sh("input text 31")
    time.sleep(0.8)
    shot("32-about")
    tap("Kontinye")
    tap("Yon fi")
    tap("Gason")
    shot("33-seeking")
    tap("Kontinye")
    tap("Konpa")
    tap("Danse")
    shot("34-interests")
    tap("Kontinye")
    tap("Dimanch mwen")
    type_in("Dimanch mwen", "Soup joumou, apre sa plaj.", last=True)
    shot("35-words")
    tap("Kontinye")


def choose_photo():
    tap("Chwazi yon foto", wait=4)
    shot("36-picker")
    tap(" taken on ", partial=True, wait=4)
    expect("Chanje foto a")
    shot("37-photo")


def same(what, got, wanted):
    if got != wanted:
        raise RuntimeError(f"{what}: got {got}, wanted {wanted}")
    say(f"ok {what}")


def eventually(what, check, wanted):
    for _ in range(20):
        got = check()
        if got == wanted:
            break
        time.sleep(1.5)
    same(what, got, wanted)


def lab():
    from member import Member, call, confirm_newest
    ralph = Member("Ralph", "male", "female", "Miyami", ["Konpa", "Dance"])
    Member("Eddy", "male", "male", "Miyami", ["Konpa", "Dance"])
    big_photo()
    launch()
    tap("Kreye yon kont")
    shot("30-account")
    type_in("Imèl", "nadia@example.com")
    type_in("Modpas", "lakay2026")
    tap("Kreye yon kont", last=True, wait=3)
    answers("Nadia")
    choose_photo()
    offline()
    tap("Anrejistre", wait=3)
    expect("Pa gen koneksyon. Anyen pa pèdi, eseye ankò.")
    shot("38-offline")
    back_online()
    tap("Anrejistre", wait=3)
    expect("Gade imèl ou")
    tap("Mwen konfime l", wait=2)
    expect("Imèl la poko konfime. Louvri lyen an, epi eseye ankò.")
    tap("M ap fè sa pita", wait=3)
    expect("Konfime imèl ou pou w wè moun.")
    shot("39-unconfirmed")
    tap("Konfime imèl ou", wait=2)
    confirm_newest("nadia@example.com")
    tap("Mwen konfime l", wait=4)
    expect("Ekri Ralph")
    expect("1 sou 1 jodi a")
    expect("Nou tou de renmen konpa ak danse")
    shot("40-real-person")
    people = call(f"{DATA}/users")[1]["documents"]
    nadia = [one["name"].rsplit("/", 1)[1] for one in people if one["fields"]["name"]["stringValue"] == "Nadia"][0]

    tap("Reponn sa a")
    time.sleep(1.5)
    sh("input text 'Bonjou%sRalph'")
    time.sleep(1)
    tap("Voye", wait=3)
    expect("Li pati.")
    expect("W ap ka ekri ankò lè Ralph reponn.")
    tap("Fèmen")
    tap("Gade mesaj la", wait=3)
    expect("Bonjou Ralph")
    expect("W ap ka ekri ankò lè Ralph reponn.")
    shot("41-first-message")
    same("the other person got it once", ralph.messages(nadia), (200, ["Bonjou Ralph"]))
    same("he cannot see her hidden photo", ralph.photo(nadia)[0], 403)
    same("he answers", ralph.say(nadia, "Bonjou Nadia, sak pase", answer=True), 200)
    expect("Bonjou Nadia, sak pase")
    expect("Mesaj ou")
    shot("42-answer")
    tap("Montre l", wait=2)
    expect("Ralph ka wè foto ou.")
    status, size = ralph.photo(nadia)
    same("now he can", (status, size > 5000), (200, True))
    tap("Kache l", wait=2)
    expect("Ralph pa wè foto ou.")
    same("and taken back, he cannot", ralph.photo(nadia)[0], 403)

    offline()
    type_in("Mesaj ou", "Map vini demen")
    tap("Voye", wait=3)
    expect("Ap tann koneksyon")
    shot("43-waiting")
    sh(f"am force-stop {APP}")
    back_online()
    launch(clear=False)
    time.sleep(4)
    eventually("sent once after a restart", lambda: ralph.messages(nadia)[1][-1:], ["Map vini demen"])
    same("no copy", ralph.messages(nadia)[1].count("Map vini demen"), 1)
    same("he writes while she is elsewhere", ralph.say(nadia, "M ap tann ou"), 200)
    for _ in range(20):
        if find("moun ekri w", partial=True):
            break
        time.sleep(1.5)
    expect("1 moun ekri w")
    tap("Mesaj", last=True)
    expect("M ap tann ou")
    shot("44-messages")
    tap("M ap tann ou", wait=3)

    tap("Plis chwa")
    shot("45-menu")
    tap("Siyale Ralph")
    shot("46-report")
    swipe_up()
    tap("Bloke moun sa a tou")
    tap("Voye rapò a", wait=2)
    expect("Chwazi sa k pase a.")
    swipe_down()
    tap("Se yon fo pwofil")
    swipe_up()
    tap("Voye rapò a", wait=3)
    expect("Mèsi. Rapò a rive.")
    tap("Fèmen")
    report = call(f"{DATA}/reports")[1]["documents"][0]["fields"]
    same("the report names the problem", report["category"]["stringValue"], "fake")
    same("the report carries the chat", len(report["messages"]["arrayValue"]["values"]), 4)

    same("he blocks her", ralph.block(nadia), 200)
    expect("Moun sa a pa disponib ankò.")
    shot("47-gone")
    tap("Retounen")
    expect("Ou poko ekri pèsonn.")
    same("he unblocks her", ralph.unblock(nadia), 200)
    sh(f"am force-stop {APP}")
    launch(clear=False)
    tap("Mesaj", last=True, wait=3)
    tap("M ap tann ou", wait=3)
    tap("Plis chwa")
    tap("Bloke Ralph")
    shot("48-block")
    tap("Bloke", wait=3)
    expect("Ou poko ekri pèsonn.")
    same("he can no longer write", ralph.say(nadia, "Alo"), 403)
    same("or read the old chat", ralph.messages(nadia)[0], 403)
    same("or open her profile", ralph.get(f"profiles/{nadia}")[0], 403)
    tap("Pwofil mwen", last=True)
    swipe_up()
    expect("Moun ou bloke")
    shot("49-blocked")
    tap("Debloke", wait=3)
    tap("Mesaj", last=True)
    expect("M ap tann ou")

    tap("Pwofil mwen", last=True)
    swipe_down()
    swipe_down()
    expect("Nadia, 31 an")
    shot("50-my-profile")
    tap("Sa m renmen")
    tap("Kwizin")
    tap("Anrejistre", wait=3)
    expect("konpa, danse, kwizin")
    check_stored(nadia)

    Member("Lola", "female", "female", "Miyami", ["Konpa"])
    swipe_up()
    swipe_up()
    swipe_up()
    tap("Dekonekte", wait=2)
    type_in("Imèl", "lola@example.com")
    type_in("Modpas", "lakay2026")
    sh("input keyevent 66")
    time.sleep(4)
    tap("Jodi a", last=True)
    expect("Pa gen moun nouvo jodi a.")
    shot("51-empty-day")


def offline():
    sh("svc wifi disable; svc data disable")
    time.sleep(3)


def back_online():
    sh("svc wifi enable; svc data enable")
    online()


def check_stored(user):
    from PIL import Image
    fields = json.loads(ask(f"{DATA}/profiles/{user}"))["fields"]
    wanted = {"name", "age", "from", "livesIn", "interests", "moments", "photoHidden", "hasPhoto", "updatedAt"}
    same("others can read only the profile", set(fields), wanted)
    picture = json.loads(ask(f"{DATA}/profiles/{user}/photo/current"))["fields"]
    for name in ("image", "small"):
        raw = base64.b64decode(picture[name]["bytesValue"])
        image = Image.open(io.BytesIO(raw))
        assert not image.getexif(), "photo still carries camera details"
        assert image.height >= image.width, "photo lies on its side"
        say(f"ok {name}: {len(raw)} bytes, {image.width}x{image.height}, no camera or location details")


def preview():
    launch()
    shot("01-signin")

    tap("Imèl")
    sh("input text nobody@example.com")
    time.sleep(1)
    shot("02-signin-typing")
    tap("Modpas")
    sh("input text wrongpassword")
    time.sleep(1)
    shot("03-signin-password")
    sh("input keyevent 66")
    time.sleep(4)
    expect("Imèl la oswa modpas la pa bon.")
    texts = [n.get("text") for n in nodes() if n.get("text")]
    say(f"after wrong password: {texts}")
    shot("04-signin-refused")

    launch()
    tap("Kreyòl")
    shot("05-language")
    tap("Français", wait=1.5)
    expect("Mot de passe")
    tap("Français")
    tap("Kreyòl", last=True, wait=1.5)
    sh("dumpsys gfxinfo %s reset" % APP)
    tap("Gade san kont", wait=2)
    expect("Ekri Nadège")
    shot("06-nadege")
    swipe_up()
    shot("07-nadege-words")
    tap("Reponn sa a")
    time.sleep(1.5)
    sh("input text 'Manman%sm%smenm%sjan!'")
    time.sleep(1)
    shot("08-write")
    tap("Voye", wait=2)
    shot("09-sent")
    tap("Fèmen")
    names = ["Ralph", "Mirlande", "Stanley", "Widlyne"]
    for number, name in enumerate(names, 10):
        tap("Pase", wait=1.4)
        expect(f"Ekri {name}")
        shot(f"{number}-{name.lower()}")
    tap("Pase", wait=1.4)
    expect("Se tout pou jodi a.")
    expect("Ou ekri Nadège")
    shot("15-done")
    say(sh(f"dumpsys gfxinfo {APP}")[:1800])
    sh("input keyevent 4")
    time.sleep(1.5)
    expect("Ekri Widlyne")
    tap("Mesaj")
    expect("Ou: Manman m menm jan!")
    shot("16-messages")
    tap("Pwofil mwen", last=True)
    expect("Kiyès ki wè foto m")
    tap("Tout moun mwen parèt devan yo")
    shot("17-my-profile")
    sh(f"am force-stop {APP}")
    launch(clear=False)
    tap("Gade san kont", wait=2)
    tap("Pase", wait=1.4)
    tap("Ou ka kache pa w tou")
    expect("Kiyès ki wè foto m")
    say("ok photo choice kept after restart")

    sh("wm size 720x1520")
    sh("wm density 320")
    time.sleep(2)
    launch()
    shot("20-small-signin")
    tap("Gade san kont", wait=3)
    shot("21-small-today")
    sh("settings put system font_scale 2.0")
    time.sleep(2)
    launch()
    shot("22-small-large-text-signin")
    swipe_up()
    swipe_up()
    swipe_up()
    tap("Gade san kont", wait=3)
    expect("Ekri Nadège")
    expect("Pase")
    shot("23-small-large-text-today")
    swipe_up()
    shot("24-small-large-text-words")
    sh("settings put system font_scale 1.0")
    sh("wm size reset")
    sh("wm density reset")
    launch()
    tap("Kreye yon kont")
    expect("Vèsyon tès", partial=True)
    shot("30-account")
    type_in("Imèl", "nadia@example.com")
    type_in("Modpas", "lakay2026")
    tap("Kreye yon kont", last=True, wait=3)
    answers("Nadia")
    tap("Anrejistre", wait=3)
    expect("Ekri Nadège")
    tap("Pwofil mwen", last=True)
    expect("Nadia, 31 an")
    shot("38-my-profile")


try:
    setup()
    {"preview": preview, "lab": lab}[MODE]()
    finish()
finally:
    (OUT / "logcat.txt").write_text(sh("logcat -d -t 1500 *:W"))
    log.close()

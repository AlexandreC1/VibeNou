import base64
import hashlib
import hmac
import io
import re
import struct
import subprocess
import sys
import time
import uuid
import xml.etree.ElementTree as ET
from pathlib import Path

MODE, APK, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
APP = f"com.vibenou.vibenou.{MODE}"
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


def answers(name):
    tap("Mwen rele")
    for text in (name, "12032012", "Okay", "Miyami"):
        sh(f"input text {text}")
        time.sleep(0.6)
        if text == "Miyami":
            shot("31-typing")
        sh("input keyevent 66")
        time.sleep(0.8)
    expect("Fòk ou gen 18 an pou w sèvi ak VibeNou.")
    shot("31-too-young")
    tap("Mwen fèt")
    sh("input keyevent 123 67 67 67 67 67 67 67 67")
    sh("input text 12031995")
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
    from member import Member, mailed, sql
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
    type_in("Kòd ki nan imèl la", "000000")
    tap("Konfime", wait=2)
    expect("Kòd la pa bon, oswa li fini. Tcheke l, oswa mande yon lòt.")
    tap("M ap fè sa pita", wait=3)
    expect("Konfime imèl ou pou w wè moun.")
    shot("39-unconfirmed")
    tap("Konfime imèl ou", wait=2)
    type_in("Kòd ki nan imèl la", mailed("nadia@example.com"))
    shot("39-code")
    tap("Konfime", wait=4)
    expect("Ekri Ralph")
    expect("1 sou 1 jodi a")
    expect("Nou tou de renmen konpa ak danse")
    shot("40-real-person")
    nadia = sql("select id from app.members where email = 'nadia@example.com'")

    reach("Reponn sa a")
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
    same("he cannot see her hidden photo", ralph.photo(nadia)[0], "hidden")
    same("he answers", ralph.say(nadia, "Bonjou Nadia, sak pase"), 200)
    expect("Bonjou Nadia, sak pase")
    expect("Mesaj ou")
    shot("42-answer")
    tap("Montre l", wait=2)
    expect("Ralph ka wè foto ou.")
    status, size = ralph.photo(nadia)
    same("now he can", (status, size > 5000), ("open", True))
    tap("Kache l", wait=2)
    expect("Ralph pa wè foto ou.")
    same("and taken back, he cannot", ralph.photo(nadia)[0], "hidden")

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
    same("the report names the problem and carries the chat", sql("select harm, jsonb_array_length(lines) from app.reports"), "fake|4")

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
    same("or read the old chat", ralph.messages(nadia), (200, []))
    same("or open her profile", ralph.ask(f"/members/{nadia}")[0], 404)
    tap("Pwofil mwen", last=True)
    reach("Moun ou bloke")
    reach("Debloke")
    shot("49-blocked")
    tap("Debloke", wait=3)
    tap("Mesaj", last=True)
    expect("M ap tann ou")

    tap("Pwofil mwen", last=True)
    swipe_down()
    swipe_down()
    expect("Nadia, 31 an")
    shot("50-my-profile")
    reach("Sa m renmen")
    tap("Sa m renmen")
    tap("Kwizin")
    tap("Anrejistre", wait=3)
    reach("konpa, danse, kwizin")
    check_stored()
    alerts(ralph, nadia)
    spare = second_step(ralph, nadia)
    leave(ralph, nadia, spare)

    Member("Lola", "female", "female", "Miyami", ["Konpa"])
    type_in("Imèl", "lola@example.com")
    type_in("Modpas", "lakay2026")
    sh("input keyevent 66")
    time.sleep(4)
    tap("Jodi a", last=True)
    expect("Pa gen moun nouvo jodi a.")
    shot("51-empty-day")


def reach(text, **how):
    for _ in range(7):
        if find(text, **how):
            time.sleep(0.5)
            return
        swipe_up(0.3)
    expect(text, **how)


def knock(ralph, nadia, words):
    from member import around
    before = len(around("knocks"))
    same("he writes while her app is closed", ralph.say(nadia, words), 200)
    eventually("the server sends one alert", lambda: len(around("knocks")) - before, 1)
    same("the alert carries no name and no words", around("knocks")[-1]["data"], {"to": nadia, "chat": ralph.id})
    sh(f"am broadcast -n {APP}/com.vibenou.app.KnockReceiver -a com.vibenou.lab.KNOCK --es to {nadia} --es chat {ralph.id}")
    time.sleep(3)


def phones(nadia):
    from member import sql
    return sql(f"select count(*) from app.devices where member_id = '{nadia}'")


def posted():
    found = sh("dumpsys notification --noredact")
    mine = [part for part in found.split("NotificationRecord(") if part.startswith("0x") and f"pkg={APP} " in part.split("\n")[0]]
    return "\n".join(re.findall(r"android\.(?:title|text)=.*", "\n".join(mine)))


def lock_screen(name):
    sh("input keyevent 224")
    time.sleep(2)
    shot(name)
    return " | ".join(node.get("text") or "" for node in nodes())


def unlock():
    sh("locksettings clear --old 1234")
    sh("input keyevent 224")
    sh("wm dismiss-keyguard")
    time.sleep(2)


def lock():
    sh("input keyevent 3")
    time.sleep(1)
    sh("locksettings set-pin 1234")
    sh("input keyevent 223")
    time.sleep(2)


def alerts(ralph, nadia):
    tap("Mesaj", last=True)
    expect("Vle konnen lè yo ekri w?")
    shot("52-ask-alerts")
    tap("Pèmèt notifikasyon", wait=2)
    shot("52-phone-asks")
    tap("Allow", wait=2)
    if find("Vle konnen lè yo ekri w?"):
        raise RuntimeError("still asks after a yes")
    eventually("her phone is registered", lambda: phones(nadia), "1")

    lock()
    knock(ralph, nadia, "Ou domi deja")
    say(posted())
    same("the phone shows only that there is a message",
         ("Ou gen yon nouvo mesaj" in posted(), "Ralph" in posted(), "domi" in posted()), (True, False, False))
    seen = lock_screen("53-lock-screen")
    same("same on the locked screen", ("Ou gen yon nouvo mesaj" in seen, "Ralph" in seen, "domi" in seen), (True, False, False))
    unlock()

    launch(clear=False)
    same("opening the app clears it", posted(), "")
    tap("Pwofil mwen", last=True)
    reach("Diskrè")
    tap("Diskrè")
    shot("54-alert-choices")
    tap("Ak non an ak mesaj la")
    tap("Fèmen")
    expect("Ak non an ak mesaj la")
    sh("settings put secure lock_screen_allow_private_notifications 0")
    lock()
    knock(ralph, nadia, "Demen a 4è")
    same("with her choice, the name and the words", ("Ralph ekri w" in posted(), "Demen a 4è" in posted()), (True, True))
    seen = lock_screen("55-lock-screen-private")
    same("a phone that hides private things still hides them", ("Ralph" in seen, "Demen" in seen), (False, False))
    unlock()
    sh("cmd statusbar expand-notifications")
    time.sleep(2)
    shot("56-open-phone")
    tap("Ralph ekri w", wait=4)
    expect("Mesaj ou")
    expect("Demen a 4è")
    shot("57-from-alert")
    tap("Retounen")


def code_for(secret):
    key = base64.b32decode(secret)
    digest = hmac.new(key, struct.pack(">Q", int(time.time()) // 30), hashlib.sha1).digest()
    start = digest[19] & 15
    return f"{(struct.unpack('>I', digest[start:start + 4])[0] & 0x7FFFFFFF) % 10 ** 6:06d}"


def second_step(ralph, nadia):
    tap("Pwofil mwen", last=True)
    reach("Koneksyon an de etap")
    tap("Koneksyon an de etap")
    type_in("Mete modpas ou ankò", "lakay2026")
    shot("60-two-steps")
    tap("Kòmanse", wait=3)
    expect("Kle ou")
    tap("Louvri app kòd la")
    expect("Nou pa jwenn okenn app kòd", partial=True)
    shot("61-key")
    parts = [node.get("text") for node in nodes() if re.fullmatch("[A-Z2-7]{4}", node.get("text") or "")]
    secret = "".join(parts)
    same("the whole key is on screen", len(secret), 32)
    from member import sql
    same("the key is kept sealed", secret in sql(f"select encode(secret, 'escape') from app.locks where member_id = '{nadia}'"), False)
    type_in("Kòd la", code_for(secret))
    tap("Limen l", wait=3)
    expect("Sere kòd sekou sa yo")
    shot("62-spare-codes")
    spare = [node.get("text") for node in nodes() if re.fullmatch("[a-z0-9]{5}-[a-z0-9]{5}", node.get("text") or "")]
    same("eight spare codes", len(set(spare)), 8)
    tap("Mwen sere yo", wait=2)
    reach("Li limen")
    shot("63-on")

    reach("Dekonekte")
    tap("Dekonekte", wait=3)
    eventually("signing out stops alerts on this phone", lambda: phones(nadia), "0")
    type_in("Imèl", "nadia@example.com")
    type_in("Modpas", "lakay2026")
    sh("input keyevent 66")
    time.sleep(3)
    expect("Mete kòd ou a")
    sh(f"am force-stop {APP}")
    launch(clear=False)
    expect("Modpas")
    say("ok closing the app does not skip the code")
    type_in("Imèl", "nadia@example.com")
    type_in("Modpas", "lakay2026")
    sh("input keyevent 66")
    time.sleep(3)
    type_in("Kòd la", "000000")
    tap("Antre", wait=3)
    expect("Kòd la pa bon. Ou rete 4 esè.")
    shot("64-code")
    tap("Kòd la")
    sh("input keyevent 123 67 67 67 67 67 67")
    sh(f"input text {spare[0]}")
    time.sleep(0.8)
    tap("Antre", wait=5)
    expect("Mesaj")
    say("ok a spare code signs her in")
    return spare


def leave(ralph, nadia, spare):
    from member import sql
    tap("Pwofil mwen", last=True)
    reach("Efase kont mwen")
    tap("Efase kont mwen")
    expect("Sa k ap rete")
    shot("65-delete")
    reach("Mete modpas ou ankò")
    type_in("Mete modpas ou ankò", "lakay2026")
    sh("input keyevent 66")
    time.sleep(1)
    sh(f"input text {spare[1]}")
    time.sleep(0.8)
    texts = [node.get("text") for node in nodes()]
    same("the keyboard moves on to the code", ("•" * 9 in texts, spare[1] in texts), (True, True))
    shot("66-delete-ready")
    tap("Efase kont mwen", wait=5)
    expect("Kont ou efase.")
    shot("67-deleted")
    gone = [sql(f"select count(*) from app.{table} where member_id = '{nadia}'") for table in ("profiles", "sessions", "locks", "devices")]
    same("nothing of hers is left", gone, ["0"] * 4)
    same("he no longer sees the chat", ralph.messages(nadia), (200, []))
    same("he can no longer open her profile", ralph.ask(f"/members/{nadia}")[0], 404)
    same("he can still report her", ralph.ask(f"/reports/{uuid.uuid4()}", {"about": nadia, "harm": "fake", "words": "Fo pwofil", "withChat": True}, "PUT")[0], 200)
    same("with her name, her email and the chat", sql("select about_name, about_email, jsonb_array_length(lines) > 0 from app.reports order by at desc limit 1"), "Nadia|nadia@example.com|t")
    type_in("Imèl", "nadia@example.com")
    type_in("Modpas", "lakay2026")
    sh("input keyevent 66")
    expect("Imèl la oswa modpas la pa bon.")
    launch()


def offline():
    sh("svc wifi disable; svc data disable")
    time.sleep(3)


def back_online():
    sh("svc wifi enable; svc data enable")
    online()


def check_stored():
    from PIL import Image
    from member import call, fetch
    session = call("/auth/sign-in", {"email": "nadia@example.com", "password": "lakay2026"})[1]
    photo = call("/me", token=session["token"])[1]["photo"]
    for name in ("card", "small"):
        raw = fetch(photo[name])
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
    reach("Reponn sa a")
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
    reach("Tout moun mwen parèt devan yo")
    tap("Tout moun mwen parèt devan yo")
    shot("17-my-profile")
    sh(f"am force-stop {APP}")
    launch(clear=False)
    tap("Gade san kont", wait=2)
    tap("Pase", wait=1.4)
    reach("Ou ka kache pa w tou")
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
    reach("Efase kont mwen")
    tap("Efase kont mwen")
    expect("Vèsyon tès: kont sa a sou telefòn sa a sèlman", partial=True)
    type_in("Mete modpas ou ankò", "lakay2026")
    tap("Efase kont mwen", wait=3)
    expect("Kont ou efase.")


try:
    setup()
    {"preview": preview, "lab": lab}[MODE]()
    finish()
finally:
    (OUT / "logcat.txt").write_text(sh("logcat -d -t 1500 *:W"))
    log.close()

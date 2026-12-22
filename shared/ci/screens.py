"""Opens the debug app on the CI emulator and takes a picture of each screen (test data only)."""
import re, subprocess, sys, time, os, xml.etree.ElementTree as ET
OUT = "screens"; os.makedirs(OUT, exist_ok=True)
PKG = subprocess.run("adb shell pm list packages | grep ironcue", shell=True, capture_output=True, text=True).stdout.strip().split(":")[-1]
n = 0


def sh(c): return subprocess.run(["adb", "shell", c], capture_output=True, text=True).stdout
sh("settings put global hide_error_dialogs 1")  # the emulator's own home app sometimes freezes and its pop-up covers ours


def shot(name, wait=1.2):
    global n
    time.sleep(wait); n += 1
    with open(f"{OUT}/{n:02d}-{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/u.xml")
        try: return list(ET.fromstring(sh("cat /sdcard/u.xml")).iter("node"))
        except ET.ParseError: time.sleep(1)
    return []


def tap(text, exact=True, last=False, scroll=0):
    for k in range(scroll + 1):
        hit = [x for x in nodes() if any((v == text if exact else text in v) for v in (x.get("text", ""), x.get("content-desc", "")))]
        if hit:
            a = list(map(int, re.findall(r"\d+", hit[-1 if last else 0].get("bounds"))))
            sh(f"input tap {(a[0] + a[2]) // 2} {(a[1] + a[3]) // 2}"); time.sleep(1.2); return True
        if k < scroll: sh("input swipe 540 1700 540 800 300"); time.sleep(0.8)
    print("NOT FOUND:", text); return False


def down(): sh("input swipe 540 1700 540 700 350")
def back(): sh("input keyevent 4"); time.sleep(1)


def reset():
    """A clean start from Home, whatever page or sheet was open."""
    sh(f"am force-stop {PKG}"); start(); time.sleep(7)


def page(name, more=0, wait=2):
    """A page and what's further down."""
    shot(name, wait)
    for i in range(more): down(); shot(f"{name}-{i + 2}")


def start(): sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1")


dark = len(sys.argv) < 2 or sys.argv[1] != "light"
sh("cmd uimode night " + ("yes" if dark else "no")); sh("settings put global window_animation_scale 1")
sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
start()
for i in range(4): shot("splash", 0.25)
shot("signin", 6)
tap("Continue with Google"); shot("consent", 3)
tap("I've read the health", exact=False); tap("Agree and continue", scroll=2)
shot("backup-choice", 2); tap("No, keep them on this phone")
shot("setup1"); tap("Build muscle"); shot("setup1-picked"); tap("Continue")
tap("At a gym"); shot("setup2"); tap("Continue"); tap("Some experience"); tap("No", scroll=2); shot("setup3"); tap("See my first workout")
shot("after-setup", 4)
tap("Not now"); tap("Maybe later")
shot("home-first", 2)
exec(open(os.path.join(os.path.dirname(__file__), "tour.py")).read())

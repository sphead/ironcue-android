import urllib.request
def alive():
    """The emulator sometimes dies on GitHub: start it again (the app keeps its data)."""
    if subprocess.run("adb get-state", shell=True, capture_output=True, text=True).stdout.strip() == "device": return
    print("EMULATOR DIED, starting it again")
    subprocess.run("pkill -9 -f qemu-system; rm -f ~/.android/avd/test.avd/*.lock", shell=True)
    subprocess.Popen("$ANDROID_HOME/emulator/emulator -port 5554 -avd test -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -no-snapshot -feature -Vulkan -memory 4096 >/dev/null 2>&1", shell=True)
    for _ in range(60):
        time.sleep(4)
        if sh("getprop sys.boot_completed").strip() == "1": break
    sh("settings put global hide_error_dialogs 1"); time.sleep(8)
def group(name, fn):
    print("==", name); alive()
    try: reset(); fn()
    except Exception as e: print("GROUP FAILED", name, e)
def settings(row): tap("You", last=True); tap("Settings"); tap(row, scroll=2)
def samples():
    settings("Account"); page("account", 1); tap("Add sample workouts", scroll=2); time.sleep(5); tap("Pro (testing)", scroll=1)
def workout():
    tap("Train", last=True); page("train", 1); tap("Start workout", scroll=1); shot("checklist", 2)
    tap("Show one set at a time"); shot("one-set", 1); tap("Exercise options"); shot("options"); tap("Swap exercise"); shot("swap"); tap("Cancel")
    tap("Log set", scroll=2); shot("rest", 1); tap("Finish"); shot("finish"); tap("Finish and save"); page("done", 2, 4); tap("Done"); shot("moment-1", 2); tap("Close"); tap("Continue"); shot("moment-2")
def today():
    tap("See the full plan", scroll=2); page("today", 1); tap("Adjust today", exact=False); shot("adjust"); tap("Avoid an area"); tap("Knee"); shot("avoid"); back()
def programs():
    tap("Train", last=True); tap("Programs", scroll=1); page("programs", 1); tap("Find my program", scroll=6); tap("Get stronger"); shot("quiz-1"); tap("Next"); shot("quiz-2"); tap("Next"); tap("Next"); tap("Next"); shot("quiz-5"); tap("See ", exact=False, last=True); page("program", 2)
    tap("Start my plan"); time.sleep(2); reset(); tap("See the full plan", scroll=2); tap("Adjust today", exact=False); tap("Do a different day"); shot("pick-day")
def routines():
    tap("Train", last=True); tap("Routines", exact=False, scroll=1); shot("routines"); tap("New routine", exact=False); shot("routine-new"); tap("Add exercise", exact=False); page("picker", 1); tap("Add ", exact=False); shot("picker-one"); tap("Add to workout"); sh("input tap 540 640"); sh("input text Push"); back(); shot("routine-edit"); tap("Save"); shot("routines-2")
    tap("Train", last=True); tap("Exercises", scroll=1); shot("exercises"); tap("+ Own"); shot("own")
def plates(): settings("Plates"); shot("plates"); tap("More weight"); shot("plates-2")
def progress():
    tap("Progress", last=True); page("progress", 2); tap("History"); page("history", 1); tap("Lifts", scroll=0); page("lifts", 2); tap("Records wall", scroll=3); page("records", 1)
def badges(): tap("You", last=True); page("you", 1); tap("See all", scroll=2); page("badges", 4)
def strength(): tap("Progress", last=True); tap("Lifts"); tap("Strength chart", scroll=5); page("strength", 3)
def goals(): tap("Progress", last=True); tap("Goals and monthly recap", scroll=4); page("goals", 1); tap("+ Add goal", scroll=1); page("goal-new", 1); tap("Save goal", scroll=2); shot("goals-2")
def balance(): tap("Progress", last=True); tap("Muscle balance", scroll=4); page("balance", 1); tap("Your week in review", scroll=2); page("review", 1)
def body3d(): tap("Progress", last=True); tap("Recovery", exact=False, scroll=3); page("recovery", 1); reset(); tap("Progress", last=True); tap("Month", exact=False, scroll=3); page("month", 1)
def past(): tap("Progress", last=True); tap("History"); down(); tap("sets", exact=False, scroll=1); page("workout", 1); tap("×", exact=False); shot("edit-set")
def exercise(): tap("Progress", last=True); tap("Lifts"); tap("Barbell Bench Press", scroll=2); page("exercise", 3, 3)
def look(): settings("Look and units"); page("look", 1)
def health(): settings("Health"); shot("health")
def data(): settings("Your data"); page("data", 1); tap("Delete account and all data", scroll=1); shot("delete")
def helps(): settings("Help and legal"); shot("help")
def training(): settings("Training"); page("training", 1)
def notify(): settings("Notifications"); page("notify", 1)
def privacy(): settings("Privacy"); page("privacy", 1); tap("Blocked and muted", scroll=1); shot("blocked")
def bodylog(): tap("Progress", last=True); tap("Body", scroll=4); shot("body")
def pro(): settings("Pro"); page("pro", 1)
def ask(): tap("See the full plan", scroll=2); tap("More options"); tap("Ask the coach"); shot("ask")
def mine(): settings("Settings"); reset(); tap("You", last=True); tap("Settings"); shot("settings"); down(); shot("settings-2")
def solo(): tap("Community", last=True); page("community-solo", 2, 4)
def crew():
    urllib.request.urlopen("http://localhost:8787/test/full").read(); reset()
    tap("Community", last=True); page("community", 4, 5); tap("Boards", scroll=0)
def friends(): tap("Community", last=True); time.sleep(3); tap("Friends", exact=False); page("friends", 1, 3)
def compete(): tap("Community", last=True); time.sleep(3); tap("Compete"); page("compete", 2, 3)
def boards(): tap("Community", last=True); time.sleep(3); tap("Boards"); page("boards", 1, 3)
def together(): tap("Community", last=True); time.sleep(3); tap("Train together", exact=False); page("together", 1, 3)
def search(): tap("Community", last=True); time.sleep(3); tap("Search"); shot("search", 3)
def bell(): tap("Community", last=True); time.sleep(3); tap("Notifications", exact=False); shot("bell", 3)
def person(): tap("Community", last=True); time.sleep(3); tap("Following"); page("feed", 2, 3); tap("Maya", exact=False); page("person", 1, 3)
def editme(): tap("You", last=True); tap("Edit profile", scroll=1); page("edit-profile", 1, 3)
def invite(): settings("Invite friends"); shot("invite", 3)
steps = [samples, workout, today, programs, routines, plates, progress, badges, strength, goals, balance, body3d, past, exercise, look, health, data, helps, training, notify, privacy, bodylog, pro, ask, mine, solo, crew, friends, compete, boards, together, search, bell, person, editme, invite]
part = int(os.environ.get("PART", "0"))
solo_steps, crew_steps = steps[1:steps.index(crew)], steps[steps.index(crew) + 1:]
group("samples", samples)
for f in solo_steps[part::3]: group(f.__name__, f)
urllib.request.urlopen("http://localhost:8787/test/full").read()
for f in ([crew] + crew_steps)[part::3]: group(f.__name__, f)
if part: sys.exit()
sh("cmd uimode night no")
def light():
    for t in ("Home", "Train", "Progress", "Community", "You"): tap(t, last=True); shot("light-" + t.lower(), 3)
    settings("Your data"); shot("light-data")
def lightb(): tap("You", last=True); tap("See all", scroll=2); page("light-badges", 1)
group("light", light); group("lightb", lightb)
print(subprocess.run("adb logcat -d -b crash | grep -v ' I ' | tail -60", shell=True, capture_output=True, text=True).stdout)

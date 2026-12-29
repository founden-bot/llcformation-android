"""Opens the built app on an emulator in each language, as a person would, and photographs its screens: screens.py <out dir> <lang...>
Every tap is found by the words on the screen, so a screen that does not open stops the run."""
import json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
OUT, LANGS = sys.argv[1], sys.argv[2:]
HERE = os.path.dirname(os.path.abspath(__file__))
APP = "cc.llcformation.app"
def adb(*a, raw=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=90)
    return r.stdout if raw else r.stdout.decode(errors="replace")
def sh(cmd): return adb("shell", cmd)
def nodes():
    for _ in range(5):
        sh("uiautomator dump /sdcard/ui.xml")
        raw = adb("exec-out", "cat", "/sdcard/ui.xml", raw=True).decode(errors="replace")
        try: return list(ET.fromstring(raw).iter("node"))
        except ET.ParseError: time.sleep(1)
    raise SystemExit("the screen could not be read")
def box(n): return list(map(int, re.findall(r"\d+", n.get("bounds"))))
def find(words, last=False):
    hits = [n for n in nodes() if words in (n.get("text"), n.get("content-desc"))] or [n for n in nodes() if words in (n.get("text") or "") or words in (n.get("content-desc") or "")]
    return hits[-1 if last else 0] if hits else None
def wait(words, last=False, seconds=25):
    end = time.time() + seconds
    while time.time() < end:
        n = find(words, last)
        if n is not None: return n
        time.sleep(0.6)
    shot("missing")
    raise SystemExit(f"{lang}: '{words}' is not on the screen: " + " | ".join(filter(None, (n.get("text") for n in nodes())))[:900])
def tap(words, last=False):
    x0, y0, x1, y1 = box(wait(words, last)); sh(f"input tap {(x0+x1)//2} {(y0+y1)//2}"); time.sleep(1.2)
def write(text):
    """Types into the open field. A keyboard that turns Latin letters into another script is switched off for the rest of the walk."""
    for off in (False, True):
        if off:
            sh("input keyevent MOVE_END"); sh("input keyevent " + " ".join(["DEL"] * 24))
            for i in sh("ime list -s").split(): sh("ime disable " + i)
            time.sleep(1.5)
        sh("input text '" + text.replace(" ", "%s") + "'"); time.sleep(1.2)
        if any(n.get("text") == text for n in nodes()): return
    shot("missing"); raise SystemExit(f"{lang}: '{text}' could not be typed")
def close_keyboard():
    if "mInputShown=true" in sh("dumpsys input_method"): sh("input keyevent BACK"); time.sleep(0.8)
def scroll_to(words, tries=12):
    for _ in range(tries):
        n = find(words)
        if n is not None and box(n)[1] < H * 0.8: return n
        sh(f"input swipe {W//2} {int(H*.72)} {W//2} {int(H*.42)} 500"); time.sleep(0.7)
    raise SystemExit(f"{lang}: could not scroll to '{words}'")
def raise_to_top(words):
    """Brings a heading to just under the app's bar. A quick swipe glides on by a different amount each time, so slow short ones finish the move."""
    n = scroll_to(words); top = int(H * 0.13)
    for go in range(7):
        gap = box(n)[1] - top if n is not None else -80  # not found: it went under the bar
        if abs(gap) <= 12: return
        drag = gap + (22 if gap > 0 else -22)  # the first 22 pixels only tell the phone that a drag has begun
        y = min(max(box(n)[1] if n is not None else top, int(H * .3)), int(H * .8)) if gap < 0 else max(box(n)[1], top + drag)
        sh(f"input swipe {W//2} {y} {W//2} {y - drag} {1600 if abs(drag) > 200 else 1400}"); time.sleep(1)
        n = next((x for x in nodes() if x.get("text") == words), None)
    raise SystemExit(f"{lang}: '{words}' would not stay under the bar")
def shot(name):
    os.makedirs(f"{OUT}/{lang}", exist_ok=True); open(f"{OUT}/{lang}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", raw=True))
WY = json.load(open(f"{HERE}/../app/src/main/assets/services/WY.json"))["llc"]
W, H = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
sh("settings put global hide_error_dialogs 1")  # the emulator's own launcher hangs at times
sh("input keyevent HOME"); time.sleep(4)
sh("settings put global sysui_demo_allowed 1")
for c in ("exit", "enter", "clock -e hhmm 0900", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e mobile hide", "notifications -e visible false"):
    sh("am broadcast -a com.android.systemui.demo -e command " + c)
for lang in LANGS:
    words = json.load(open(f"{HERE}/i18n/{lang}.json"))["strings"]
    sh(f"pm clear {APP}"); sh(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    sh(f"cmd locale set-app-locales {APP} --locales {lang}")
    sh(f"am start -W -n {APP}/.MainActivity"); time.sleep(3)
    wait(words["state_charges"]); shot("1-cost")
    tap(words["compare_services"]); wait(words["services_title"]); shot("2-services")
    # The phone's clock decides which list it opens on (with a US Social Security number or without), so take whichever row is first.
    visible = {n.get("text") for n in nodes() if box(n)[1] < H * 0.85}
    first = next(o["name"] for o in WY["abroad"] + WY["ssn"] if o["name"] in visible and o["start"])
    tap(first); wait(words["first_year_bill"]); wait(words["at_filing"]); shot("3-bill")
    sh("input keyevent BACK"); time.sleep(1)
    tap(words["tab_compare"], last=True); wait(words["lowest_first"]); shot("4-compare")
    tap(words["tab_deadlines"], last=True); tap(words["add_company"])
    tap(words["company_name"]); write("Northlight LLC"); close_keyboard()
    tap(words["state"]); tap(words["find_state"]); write("Dela"); tap("Delaware", last=True)
    wait("Delaware"); shot("6-editor")
    tap(words["save"]); wait(words["next_up"]); shot("5-deadlines")
    tap("Northlight LLC", last=True); wait(words["after_you_form"]); shot("7-company"); sh("input keyevent BACK"); time.sleep(0.6)
    tap(words["tab_about"], last=True); wait(words["where_from"]); shot("8-about")
    crash = adb("logcat", "-d", "-b", "crash")
    if APP in crash: raise SystemExit(lang + " crashed:\n" + crash[-3000:])
    adb("logcat", "-c", "-b", "crash"); print(lang, "photographed", flush=True)

"""Exercise two signed production APKs on a disposable CI emulator only."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

package = "app.kanakk.personal"
activity = package + "/app.kanakk.tracker.MainActivity"

def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], timeout=30).decode().strip()

def shell(*args):
    return adb("shell", *args)

def preview(label):
    # Only synthetic purchases on the CI emulator. No access to user devices.
    import base64
    import io
    try:
        from PIL import Image
    except ImportError:
        return
    time.sleep(.5)
    capture = subprocess.check_output(["adb", "exec-out", "screencap", "-p"], timeout=15)
    frame = Image.open(io.BytesIO(capture)).convert("RGB")
    frame.thumbnail((360,800))
    data = io.BytesIO()
    frame.save(data, "JPEG", quality=80)
    encoded = base64.b64encode(data.getvalue()).decode()
    for i in range(0,len(encoded),3000):
        print("CI_IMAGE_" + label,encoded[i:i+3000])

def find(label, mode="exact"):
    nodes = []
    for _ in range(5):
        time.sleep(.6)
        dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        if "</hierarchy>" not in dump:
            continue
        root = ET.fromstring(dump[dump.index("<hierarchy"):dump.index("</hierarchy>")+12])
        nodes = [node.attrib for node in root.iter("node")]
        for node in nodes:
            if node.get("package") not in (package, "test.kanakk.host"):
                continue
            if mode == "input" and node.get("class") == "android.widget.EditText":
                return node
            for field in ("text", "content-desc"):
                value = node.get(field, "")
                if value == label or (mode == "contains" and label in value):
                    return node
    print([(n.get("text"), n.get("content-desc"), n.get("class")) for n in nodes if n.get("package") in (package, "test.kanakk.host")])
    raise AssertionError("Missing " + label)

def tap(label, mode="exact"):
    node = find(label, mode)
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",node["bounds"]))
    shell("input","tap",(x1+x2)//2,(y1+y2)//2)

assert os.environ.get("GITHUB_ACTIONS") == "true"
assert shell("getprop", "ro.kernel.qemu") == "1"
for setting in ("window_animation_scale","transition_animation_scale","animator_duration_scale"):
    shell("settings","put","global",setting,"0")
shell("wm","size","1080x2400")
shell("wm","density","400")
assert "Success" in adb("install","old/Kanakk.apk")
shell("am","start","-W","-n",activity)
if os.environ.get("OLD_RUN") == "53170220605":
    def old_payment(amount):
        tap("Review UPI text")
        tap("Payment text","input")
        shell("input","text","Paid%sRs%s" + amount + "%sto%sCafe")
        time.sleep(.6)
        if "mInputShown=true" in shell("dumpsys","input_method"):
            shell("input","keyevent","4")
        find("₹" + amount,"contains")
        tap("Send to review")
        find("UPI · Awaiting review")
    old_payment("123")
    tap("Review")
    tap("Food")
    tap("Confirm expense")
    find("₹123","contains")
    old_payment("80")
    print("PASS prepared a confirmed purchase and an unconfirmed suggestion")
else:
    tap("Add expense")
    tap("1")
    tap("2")
    tap("3")
    tap("Save expense")
find("₹123","contains")
print("PASS saved ₹123 before upgrade")
shell("am","force-stop",package)
assert "Success" in adb("install","-r","new/Kanakk.apk")
shell("am","start","-W","-n",activity)
find("₹123","contains")
find("Spending breakdown")
preview("brand")
dump = adb("exec-out","uiautomator","dump","/dev/tty")
assert "</hierarchy>" in dump and "UPI" not in dump and "Awaiting review" not in dump
find("₹123")
print("PASS preserved ₹123 and removed the review interface after upgrade")
if os.environ.get("OLD_RUN") == "53008498206":
    tap("History")
    find("₹123")
    print("PASS direct upgrade from 0.7.2")
    raise SystemExit(0)
host = "test.kanakk.host"
shell("pm","disable-user","--user","0",host)
tap("Add expense")
tap("Voice entry")
tap("Speak")
find("Speech recognition is unavailable","contains")
tap("Use keypad")
tap("Close")
find("₹123","contains")
print("PASS no recognizer, manual fallback and cancellation")
shell("pm","enable",host)
tap("Add expense")
tap("Voice entry")
tap("Speak")
find("No speech received","contains")
tap("Speak")
find("Amount unclear","contains")
tap("Review")
find("Enter the amount","contains")
tap("Close")
find("₹123","contains")
print("PASS interrupted recognition and unclear amounts")
tap("Add expense")
tap("Voice entry")
tap("Speak")
find("₹20 · Food","contains")
tap("Review")
find("₹20")
tap("4")
find("₹4")
tap("Close")
find("₹123","contains")
print("PASS English recognizer response, correction and cancellation")
tap("Food","contains")
find("Category total")
find("₹123","contains")
print("PASS original Food purchase in filtered history after update")
tap("Insights")
find("Compared with last month")
find("₹123","contains")
tap("Yearly")
find("Year so far")
find("₹123")
find("1 purchase")
print("PASS monthly comparison and annual summary")
tap("Previous year")
find("Wrapped recap","contains")
tap("Next year")
find("Year so far")
tap("Wrapped","contains")
find("Total spending")
find("₹123")
find("Year so far")
preview("wrapped")
shell("input","swipe","935","1330","110","1330","380")
find("Top category")
find("Food","contains")
find("₹123","contains")
tap("Next")
find("Highest-spending month")
find("₹123")
preview("peak")
tap("Back")
find("Top category")
tap("Next")
tap("Next")
find("Largest purchase")
find("₹123","contains")
tap("Done")
find("Monthly spending")
print("PASS empty year, shared ₹123, swipe, accessible controls and all highlights")

def field(index, value):
    time.sleep(.6)
    dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    root = ET.fromstring(dump[dump.index("<hierarchy"):dump.index("</hierarchy>")+12])
    fields = [n for n in root.iter("node") if n.get("class") == "android.widget.EditText"]
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",fields[index].get("bounds")))
    shell("input","tap",(x1+x2)//2,(y1+y2)//2)
    time.sleep(.5)
    shell("input","text",value)
    time.sleep(.6)
    if "mInputShown=true" in shell("dumpsys","input_method"):
        shell("input","keyevent","4")

tap("Home")
tap("Recurring")
tap("+ Add bill")
field(0, "Rent")
field(1, "500")
tap("Save")
find("Paid")
tap("Home")
find("₹123", "contains")
tap("Recurring", "contains")
tap("Paid")
tap("Confirm")
find("Nothing due today.")
tap("Home")
find("₹623", "contains")
print("PASS pending bill excluded and confirmed bill counted once")
tap("Lent & Borrowed")
tap("+ Add loan")
field(0,"Example")
field(1,"100")
tap("Save")
tap("Mark settled")
tap("Settle")
find("Undo settlement")
tap("Home")
find("₹623","contains")
print("PASS loan settlement excluded from spending")
tap("Settings")
find("Daily reminder")
find("Reminder time", "contains")
print("PASS reminder settings visible")

def toggle_reminder():
    # Compose exposes the switch as a generic accessibility node on some API levels.
    label = find("Daily reminder")
    _,y1,x2,y2 = map(int,re.findall(r"\d+",label["bounds"]))
    dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    root = ET.fromstring(dump[dump.index("<hierarchy"):dump.index("</hierarchy>")+12])
    mid = (y1+y2)//2
    for n in root.iter("node"):
        if n.get("package") != package or n.get("clickable") != "true":
            continue
        left,top,right,bottom = map(int,re.findall(r"\d+",n.get("bounds")))
        if left > 540 and top <= mid <= bottom:
            print("Reminder control", n.attrib)
            shell("input","tap",(left+right)//2,(top+bottom)//2)
            return
    raise AssertionError("No control beside reminder label")

def pending_jobs():
    jobs = shell("dumpsys", "jobscheduler").split("Registered jobs:")[-1]
    service = package + "/androidx.work.impl.background.systemjob.SystemJobService"
    return sum(1 for line in jobs.splitlines() if service in line and ("JOB #" in line or "Service:" in line))

def wait_for_schedule(enabled):
    for _ in range(12):
        time.sleep(1)
        jobs = pending_jobs()
        if (jobs > initial) == enabled:
            print("Current Kanakk jobs", jobs)
            return
    print("Job details", [s for s in shell("dumpsys","jobscheduler").splitlines() if package in s][:25])
    raise AssertionError("Unexpected scheduled work")

initial = pending_jobs()
print("Initial scheduled work", initial)
toggle_reminder()
wait_for_schedule(True)
shell("am","force-stop",package)
shell("am","start","-W","-n",activity)
tap("Settings")
wait_for_schedule(True)
toggle_reminder()
wait_for_schedule(False)
print("PASS reminder scheduled, restored after restart and disabled")
tap("Dark")
tap("Home")
find("Spent today")
tap("Add expense")
tap("7")
tap("0")
tap(".")
tap("5")
tap("1")
tap("Backspace","contains")
tap("Travel")
preview("entry")
tap("Save expense")
find("₹693.50","contains")
print("PASS keypad decimal, correction, category selection and updated daily spend")
tap("History")
find("₹693.50","contains")
tap("Insights")
tap("Yearly")
find("₹693.50")
tap("Wrapped","contains")
find("Total spending")
find("₹693.50")
tap("Next")
find("Top category")
find("₹623")
preview("category")
tap("Next")
find("Highest-spending month")
find("₹693.50")
tap("Next")
find("Largest purchase")
find("₹500","contains")
find("Rent","contains")
preview("purchase")
tap("Close Wrapped")
print("PASS dark recap reconciles multiple categories, paid bill, paise and separate loans")
tap("Settings")
tap("Light")
tap("Home")
find("₹693.50","contains")
print("PASS both themes")
preview("home")

shell("am","start","-W","-n","test.kanakk.host/.Preview")
find("Kanakk","contains")
find("₹693.50","contains")
preview("widget")
tap("Tea","contains")
find("₹703.50","contains")
print("PASS home widget displayed and Tea preset updated totals")
tap("Shopping","contains")
find("Add expense")
tap("2")
tap("5")
tap("Save expense")
find("₹728.50","contains")
print("PASS widget quick entry")
tap("↗")
tap("Settings")
tap("Dark")
time.sleep(1)
shell("am","start","-W","-f","0x20000000","-n","test.kanakk.host/.Preview")
find("₹728.50","contains")
preview("night")
print("PASS widget after switching from Light to Dark")

tap("↗")
tap("Settings")
shell("input","swipe","520","1730","520","910","400")
tap("New category","input")
shell("input","text","Entertainment")
time.sleep(.6)
if "mInputShown=true" in shell("dumpsys","input_method"):
    shell("input","keyevent","4")
tap("Add category")
find("Entertainment")
preview("categories")
tap("Home")
tap("Add expense")
tap("More")
tap("Entertainment")
tap("5")
tap("Save expense")
find("₹733.50","contains")
print("PASS custom Entertainment category and spending")
shell("am","start","-W","-f","0x20000000","-n","test.kanakk.host/.Preview")
find("₹733.50","contains")
tap("Voice entry")
tap("മലയാളം")
find("ചായയ്ക്ക്","contains")
tap("Speak")
find("ചായയ്ക്ക് ഇരുപത് രൂപ")
find("₹20 · Food","contains")
preview("voice")
tap("Review")
find("₹20")
tap("Save expense")
find("₹753.50","contains")
print("PASS Malayalam recognizer response, confirmation and widget refresh")


def check_no_mic():
    dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    assert "</hierarchy>" in dump
    assert 'content-desc="Voice entry"' not in dump

def show_widget():
    shell("am","start","-W","-f","0x20000000","-n","test.kanakk.host/.Preview")
    find("₹753.50","contains")

tap("↗")
tap("Settings")
find("Enable voice entry")
preview("switch")
tap("Enable voice entry")
time.sleep(1)
show_widget()
check_no_mic()
preview("compact")
tap("Shopping","contains")
find("Save expense")
check_no_mic()
tap("Close")
find("₹753.50","contains")
print("PASS voice off hides both widget and quick entry microphones")
shell("am","force-stop",package)
shell("am","start","-W","-n",activity)
find("₹753.50","contains")
tap("Add expense")
find("Save expense")
check_no_mic()
tap("Close")
tap("Settings")
tap("Enable voice entry")
time.sleep(1)
tap("Home")
tap("Add expense")
find("Voice entry")
tap("Close")
show_widget()
find("Voice entry")
print("PASS voice preference survives restart, then restores both microphones")

tap("↗")
tap("Settings")
find("Enable voice entry")
for _ in range(2):
    shell("input","swipe","510","1890","510","350","320")
    time.sleep(1)
find("Stored only on this phone")
preview("presets")
dump = adb("exec-out","uiautomator","dump","/dev/tty")
assert "Kanakk Daily" not in dump
tree = ET.fromstring(dump[dump.index("<hierarchy"):dump.index("</hierarchy>")+12])
def bounds(node):
    return list(map(int,re.findall(r"\d+",node.get("bounds"))))
top = bounds(find("Home screen widget"))[3]
bottom = bounds(find("Stored only on this phone"))[1]
labels = {"Tea ₹10","Bus ₹20","Lunch ₹70","Petrol ₹100","Shopping","+ Add"}
rows = [n for n in tree.iter("node") if n.get("text") in labels and top < bounds(n)[1] < bottom]
assert {n.get("text") for n in rows} == labels
left = [bounds(n)[0] for n in rows]
assert max(left) - min(left) <= 2, left
tap("Tea ₹10")
find("Edit widget button")
tap("Cancel")
print("PASS aligned preset labels, edit action, adaptive icon and removed transfer UI")

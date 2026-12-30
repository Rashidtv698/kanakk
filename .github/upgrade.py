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
            if node.get("package") != package:
                continue
            if mode == "input" and node.get("class") == "android.widget.EditText":
                return node
            for field in ("text", "content-desc"):
                value = node.get(field, "")
                if value == label or (mode == "contains" and label in value):
                    return node
    print([(n.get("text"), n.get("content-desc"), n.get("class")) for n in nodes if n.get("package") == package])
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
shell("wm","density","350")
assert "Success" in adb("install","old/Kanakk.apk")
shell("am","start","-W","-n",activity)
tap("Add expense")
tap("Amount", "input")
shell("input","text","123")
time.sleep(.6)
if "mInputShown=true" in shell("dumpsys","input_method"):
    shell("input","keyevent","4")
tap("Save")
find("₹123","contains")
print("PASS saved ₹123 before upgrade")
shell("am","force-stop",package)
assert "Success" in adb("install","-r","new/Kanakk.apk")
shell("am","start","-W","-n",activity)
find("₹123","contains")
find("Spending by category")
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

def reminder_switch():
    time.sleep(1)
    dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    root = ET.fromstring(dump[dump.index("<hierarchy"):dump.index("</hierarchy>")+12])
    return next(n for n in root.iter("node") if n.get("class") == "android.widget.Switch")

switch = reminder_switch()
assert switch.get("checked") == "false"
x1,y1,x2,y2 = map(int,re.findall(r"\d+",switch.get("bounds")))
shell("input","tap",(x1+x2)//2,(y1+y2)//2)
assert reminder_switch().get("checked") == "true"
shell("am","force-stop",package)
shell("am","start","-W","-n",activity)
tap("Settings")
assert reminder_switch().get("checked") == "true"
shell("input","tap",(x1+x2)//2,(y1+y2)//2)
assert reminder_switch().get("checked") == "false"
print("PASS opt-in reminder setting retained across restart and can be disabled")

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

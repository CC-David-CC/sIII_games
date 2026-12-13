"""Run only in an unpaused .tour copy, after saving in game. Restarts the cartridge."""
import hashlib
import subprocess
import sys
import time
import zlib

variant = sys.argv[1]
assert variant in ("yellow", "crystal")
package = f"com.ksu.cartridge.{variant}.tour"

def adb(*args):
    return subprocess.check_output(["adb", *args])

def keys(sequence):
    focus = adb("shell","dumpsys","window","windows")
    assert any(package.encode() in row for row in focus.splitlines() if b"mCurrentFocus" in row)
    output = adb("shell","am","instrument","-w","-e","keys",sequence,"com.ksu.carttouch/.Touch")
    assert b"PASS" in output, output
    time.sleep(.5)

def battery():
    data = adb("exec-out","run-as",package,"cat","files/battery")
    start = int.from_bytes(data[:2],"big")+10
    payload = data[start:]
    assert zlib.crc32(payload) == int.from_bytes(data[start-4:start],"big")
    assert len(payload) == (32776 if variant == "crystal" else 32768)
    print(variant, hashlib.sha256(data).hexdigest(), "RTC", payload[32768:].hex() or "none")
    return data

keys("m")
before = battery()
keys("t,y,700")
# Reset writes a fresh resume and battery image before the first instruction.
# Read that transaction before pausing again. During boot the game legitimately
# changes SRAM (e.g. byte zero in Crystal), which a pause would flush.
after = battery()
assert before == after, "Restart lost cartridge data"
print("PASS battery persisted through confirmed restart")

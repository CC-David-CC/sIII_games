"""Exercise the visible mute control and verify the persisted value on disposable builds."""
import json
import time
from checks.persist import preferences

# Portrait pixel coordinates on the authorized 720 by 1280 display.
# A shared pair at the bottom of most opening screens holds Effects and Music.
DOOR = {
    40: [(602, 67)], 41: [(360, 740), (156, 360), (618, 60)],
    42: [(606, 60), (210, 878)], 43: [(520, 1040)],
    44: [(644, 72)], 45: [(644, 72)], 46: [(64, 78)], 47: [(68, 70)],
    48: [(644, 72)], 49: [(640, 48)], 50: [(644, 72)],
}
CONTROL = {
    17: (360, 1180), 35: (360, 1180), 38: (360, 1180), 40: (188, 1080),
    41: (200, 728), 42: (210, 452), 43: (192, 548), 44: (202, 940),
    45: (202, 926), 46: (190, 1078), 47: (210, 1080), 48: (210, 832),
    49: (170, 920), 50: (360, 848),
}


def check_sound(n, app, shell, out):
    if not app.endswith(".tour"):
        raise RuntimeError("Only isolated apps")
    base = "com.ksu.phonegames.game42" if n == 43 else app[:-5]
    def focus():
        if app + "/" not in shell("dumpsys window windows |grep mCurrentFocus"):
            raise RuntimeError("Unexpected window")
    def tap(x, y):
        focus()
        shell("input", "tap", str(x), str(y))
        time.sleep(.4)
    if "Status: ok" not in shell("am","start","-W","-n",app+"/"+base+".MainActivity"):
        raise RuntimeError("Failed to start")
    time.sleep(1.3)
    for xy in DOOR.get(n, []):
        tap(*xy)
    key = "sound" if n == 41 else "mute" if n in (42, 43) else "effects"
    expected = ["true", "false"] if key == "mute" else ["false", "true"]
    payload = []
    for _ in expected:
        tap(*CONTROL.get(n, (184, 1190)))
        choices = [data[key][1] for data in preferences(shell, app).values() if key in data]
        payload.append(choices)
    shell("input","keyevent","HOME")
    passed = payload == [[e] for e in expected]
    row = dict(app=app, key=key, observed=payload, expected=expected, passed=passed)
    (out/"sound.json").write_text(json.dumps(row,indent=2)+"\n")
    return passed

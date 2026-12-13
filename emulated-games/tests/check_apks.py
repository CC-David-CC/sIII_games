"""Check each variant before installation and optionally match the device byte for byte."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import zipfile

root = Path(__file__).resolve().parents[1]
sdk = Path(os.environ.get("ANDROID_HOME", Path.home() / "Android/Sdk"))
tools = sdk / "build-tools/35.0.0"
parser = argparse.ArgumentParser()
parser.add_argument("--tour", action="store_true")
parser.add_argument("--phone", action="store_true")
args = parser.parse_args()
users = set()
for line in (root / "cartridges.tsv").read_text().splitlines():
    variant, folder, title, digest, color, controls, battery = line.split("\t")
    pkg = "com.ksu.cartridge." + variant + (".tour" if args.tour else "")
    apk = root / f"app/build/outputs/apk/{variant}/debug/app-{variant}-debug.apk"
    sha = hashlib.sha256(apk.read_bytes()).hexdigest()
    meta = subprocess.check_output([tools / "aapt", "dump", "badging", apk], text=True)
    assert f"package: name='{pkg}'" in meta and "launchable-activity: name='com.ksu.cartridge.Play'" in meta
    assert "uses-permission:" not in meta
    subprocess.run([tools / "apksigner", "verify", apk], check=True)
    with zipfile.ZipFile(apk) as z:
        assets = sorted(x for x in z.namelist() if x.startswith("assets/"))
        assert assets == ["assets/ASTRA.txt", "assets/GPL-2.0.txt", "assets/game.gbc"]
        note = z.read(assets[0])
        assert note == (root / "app/src" / variant / "ASTRA.txt").read_bytes()
        assert note == (root / "originals" / folder / "ASTRA.txt").read_bytes()
        assert digest.encode() in note and b"legally own" in note
        if variant not in ("yellow","crystal"):
            assert b"https://archive.org/" in note
        game = z.read(assets[2])
        assert hashlib.sha256(game).hexdigest() == digest
        assert (game[0x147] in (3,6,16,19,27)) == (battery == "yes")
        source, = [p for p in (root / "originals" / folder).glob("*.gb*") if p.suffix in (".gbc",".gb")]
        assert game == source.read_bytes()
        so = z.read("lib/armeabi-v7a/libcartridge.so")
        assert so == (root / "build/libs/armeabi-v7a/libcartridge.so").read_bytes()
        interface = (root / "app/src/main/java/com/ksu/cartridge/Core.java").read_text()
        for method in re.findall(r"native \S+ (\w+)\(", interface):
            assert b"Java_com_ksu_cartridge_Core_" + method.encode() + b"\0" in so
    if args.phone:
        remote = subprocess.check_output(["adb","shell","pm","path",pkg],text=True).strip()
        assert remote.startswith("package:/")
        actual = subprocess.check_output(["adb","shell","sha256sum",remote[8:]],text=True)
        assert actual.startswith(sha)
        info = subprocess.check_output(["adb","shell","dumpsys","package",pkg],text=True)
        uid = re.search(r"userId=(\d+)",info).group(1)
        assert uid not in users
        users.add(uid)
        print("Installed hash matched, Android UID", uid)
    print(pkg, len(game), sha)

"""Run from gles2-games with python3 -m unittest checks.test_playtest."""

import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import playtest


class InventoryTests(unittest.TestCase):
    """Simulate ADB responses. These checks never contact the phone."""

    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.out = Path(temp.name)
        self.baseline = self.out / "Build-manifest.csv"
        self.baseline.write_text(
            "Package,Signer SHA-256,APK SHA-256\nold,key,original\n"
        )
        self.rows = [
            {
                "pkg": "old",
                "folder": "01-old",
                "sha": "original",
                "cert": "key",
                "activity": "Main",
            },
            {
                "pkg": "added",
                "folder": "44-added",
                "sha": "candidate",
                "cert": "key",
                "activity": "Main",
            },
        ]
        self.device = {"old": "original"}
        self.installs = []
        self.focus = None

    def command(self, *args):
        self.assertEqual(args[:3], ("adb", "-s", "test"))
        if args[3] == "install":
            self.installs.append(args[4:])
            self.device["added"] = "candidate"
            return "Success"
        self.assertEqual(args[3], "shell")
        op = args[4]
        if op == "getprop":
            return "SPH-L710" if args[5].endswith("model") else "7.1.2"
        if op == "pm":
            return "\n".join(f"package:/apps/{k}.apk={k}" for k in self.device)
        if op == "sha256sum":
            return "\n".join(self.device[Path(p).stem] + "  " + p for p in args[5:])
        if op == "am":
            self.focus = args[-1]
            return "Status: ok"
        if op == "dumpsys":
            return self.focus
        if op == "pidof":
            return "123"
        self.assertEqual(args[4:], ("input", "keyevent", "HOME"))
        return ""

    def update(self, allow):
        with (
            patch.object(playtest, "run", self.command),
            patch("time.sleep"),
            patch("builtins.print"),
        ):
            playtest.upgrade(self.out, self.rows, "test", self.baseline, allow)

    def test_expansion_leaves_prior_games_closed(self):
        self.baseline.write_text(
            "Package,Signer SHA-256,APK SHA-256,Verified launch,Input SHA-256\nold,key,original,yes,source\n"
        )
        self.rows[0]["inputs"] = "source"
        with (
            patch.object(playtest, "run", self.command),
            patch("time.sleep"),
            patch("builtins.print"),
        ):
            playtest.upgrade(self.out, self.rows, "test", self.baseline, True, True)
            prior, added = json.loads((self.out / "installed.json").read_text())
            self.assertTrue(prior["prior"])
            self.assertNotIn("prior", added)
            self.rows[0]["sha"] = "newer"
            with self.assertRaises(RuntimeError):
                playtest.upgrade(self.out, self.rows, "test", self.baseline, True, True)
            self.assertEqual(len(self.installs), 1)

    def test_add_and_retry(self):
        self.update(True)
        self.update(True)
        self.assertEqual(self.installs, [(self.out / "apks" / "44-added.apk",)])
        self.assertEqual(len(json.loads((self.out / "installed.json").read_text())), 2)

    def test_preflight(self):
        with self.assertRaises(RuntimeError):
            self.update(False)
        self.device["added"] = "other"
        with self.assertRaises(RuntimeError):
            self.update(True)
        del self.device["added"]
        self.rows[1]["cert"] = "foreign"
        with self.assertRaises(RuntimeError):
            self.update(True)
        self.rows[1]["cert"] = "key"
        self.device["old"] = "changed"
        with self.assertRaises(RuntimeError):
            self.update(True)
        self.assertEqual(self.installs, [])

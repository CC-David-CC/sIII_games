"""Run from gles2-games with python3 -m unittest checks.test_playtest."""

import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import playtest


class BuildIdTests(unittest.TestCase):
    def test_local_candidate(self):
        first = dict(pkg="one", sha="apk1", cert="owner", inputs="source1")
        second = dict(pkg="two", sha="apk2", cert="owner", inputs="source2")
        label = playtest.build_id("abcd123", [first, second])
        self.assertRegex(label, r"^abcd123-[0-9a-f]{12}$")
        self.assertEqual(label, playtest.build_id("abcd123", [second, first]))
        for key in first:
            with self.subTest(key=key):
                changed = {**first, key: "changed"}
                self.assertNotEqual(label, playtest.build_id("abcd123", [changed, second]))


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


class GuideTests(unittest.TestCase):
    def setUp(self):
        d = tempfile.TemporaryDirectory()
        self.addCleanup(d.cleanup)
        self.audit = Path(d.name) / "handoff.csv"
        self.games = [dict(pkg=f"app{i}", label=f"Game {i:02}", sha=str(i), status="Passed")
                      for i in range(1, 52)]

    def fill(self, excluded=()):
        self.audit.write_text("Package,APK SHA-256,Handoff\n" + "".join(
            f"app{i},{i}," + ("Review" if i in excluded else "Passed") + "\n"
            for i in range(1, 52)))

    def test_schedule(self):
        self.fill()
        guide = playtest.player_guide(self.games, "demo", self.audit)
        self.assertIn("Day 13   Game 49  /  Game 50  /  Game 51", guide)
        self.assertEqual(guide.count("Game "), 51)
        self.assertNotIn("@", guide)
        self.fill([3, 9, 35])
        guide = playtest.player_guide(self.games, "demo", self.audit)
        self.assertNotIn("Game 03", guide)
        self.assertNotIn("Day 13", guide)
        self.assertEqual(guide.count("Game "), 48)

    def test_no_assumed_approval(self):
        self.assertIn("Owner copy only", playtest.player_guide(self.games, "demo", self.audit))
        self.fill()
        self.games[6]["sha"] = "unreviewed"
        with self.assertRaises(RuntimeError):
            playtest.player_guide(self.games, "demo", self.audit)
        self.games[6].update(sha="7", status="Blocked")
        with self.assertRaises(RuntimeError):
            playtest.player_guide(self.games, "demo", self.audit)


class PersistenceTests(unittest.TestCase):
    def test_type_and_privacy(self):
        from checks.persist import fields, preferences
        data = fields('<map><int name="x" value="5"/><string name="m">c&amp;d</string>'
                      '<string name="page">'+'x'*181+'</string></map>')
        self.assertEqual(data['x'], ['int', '5'])
        self.assertEqual(data['m'], ['string', 'c&d'])
        self.assertEqual(data['page'][1]['bytes'], 181)
        with self.assertRaises(ValueError):
            preferences(lambda *_: self.fail('No device request allowed'),
                        'com.ksu.phonegames.pocket_band')

    def test_mixed_keeps_hitches(self):
        import gzip
        from checks.mixed import describe
        with tempfile.TemporaryDirectory() as temp:
            trace = Path(temp)
            (trace/'instrument.txt').write_text(
                'INSTRUMENTATION_STATUS: arcadeBoundary=1000000000 menu\n'
                'INSTRUMENTATION_STATUS: arcadeBoundary=2000000000 song1\n'
                'INSTRUMENTATION_STATUS: arcadeBoundary=4000000000 result\n'
                'OK (1 test)\n')
            with gzip.open(trace/'rings.jsonl.gz', 'wt') as f:
                frames = [1_000_000_000+i*16_666_667 for i in range(182) if i not in range(85,95)]
                for k in range(0,110,40):
                    readings = [f"{v-1} {v} {v-2}" for v in frames[k:k+105]]
                    f.write(json.dumps(dict(host_s=k/60,ring='16666667\n'+'\n'.join(readings)))+'\n')
            answer = describe(trace)
            self.assertEqual(answer['active_s'], 2)
            self.assertEqual(answer['over100'], 1)
            self.assertGreater(answer['gap_ms']['max'], 180)
            self.assertLess(answer['min_1s'], 52)

    def test_animated_screen_boundaries_keep_hitches(self):
        from checks.mixed import animation_windows

        ms = 1_000_000
        # A 200 ms mid-song hitch, then a 180 ms transition to the
        # result. A further 2 s on the static result is intentionally idle.
        times = [t * ms for t in (80, 100, 120, 320, 340, 520, 2520)]
        polls = [{"ring": "\n".join(f"{t-5} {t} {t-1}" for t in times)}]
        states = [(90*ms, "PLAY"), (350*ms, "RESULT")]
        result = animation_windows(17, states, polls, times)
        self.assertEqual(result["over100"], 2)
        self.assertEqual(result["gap_ms"]["max"], 200)
        self.assertAlmostEqual(result["seconds"], .420)
        self.assertIsNone(result["min_1s"])
        with self.assertRaises(RuntimeError):
            animation_windows(17, states[:1], polls, times)

    def test_board_to_read_keeps_all_moving_frames(self):
        from checks.mixed import animation_windows

        ms = 1_000_000
        frames = [t * ms for t in range(100, 2201, 20)]
        polls = [{"ring": "\n".join(f"{t-5} {t} {t-1}" for t in frames)}]
        states = [(90*ms, "BOARD"), (850*ms, "READ"), (2090*ms, "HINT")]
        result = animation_windows(33, states, polls, frames)
        self.assertEqual(len(result["spans"]), 1)
        self.assertEqual(result["count"], 100)
        self.assertEqual(result["min_1s"], 50)


class CheckpointTests(unittest.TestCase):
    def setUp(self):
        from checks.save_guard import GameSave, sha
        private = tempfile.TemporaryDirectory()
        self.addCleanup(private.cleanup)
        self.game = GameSave('phone', 'com.ksu.phonegames.example.tour', private.name)
        self.files = {'shared_prefs/state.xml': b'<save/>', 'databases/s.db': bytes(range(256))}
        self.game.manifest = lambda: {n: sha(data) for n, data in self.files.items()}
        self.game.closed = lambda: None
        self.game.shell = lambda cmd: self.files[cmd.removeprefix('cat ')]
        self.assertEqual(self.game.checkpoint('old', 'new'), 2)

    def test_no_overwrite_on_conflict(self):
        self.files = {'shared_prefs/state.xml': b'<other/>'}
        with patch.object(self.game, 'restore_missing') as write, self.assertRaises(RuntimeError):
            self.game.verify(restore=True)
        write.assert_not_called()

    def test_recover_missing(self):
        original = self.files.copy()
        self.files.clear()
        with self.assertRaises(RuntimeError):
            self.game.verify()
        def restore(name, digest):
            self.files[name] = (self.game.directory / digest).read_bytes()
        self.game.restore_missing = restore
        self.assertEqual(self.game.verify(restore=True), 2)
        self.assertEqual(self.files, original)
        self.assertEqual(self.game.verify(restore=True), 0)

    def test_reject_torn_snapshot_and_unsafe_names(self):
        from checks.save_guard import valid_name
        for name in ['shared_prefs/../state', '/files/s', 'files/.', 'files/a;rm', 'cache/log']:
            self.assertFalse(valid_name(name))
        self.files.clear()
        for blob in self.game.directory.glob('?' * 64):
            blob.write_bytes(b'broken')
        with self.assertRaises(RuntimeError):
            self.game.verify(restore=True)

    def test_resume_requires_same_device_version_and_index(self):
        from checks.save_guard import GameSave
        root = self.game.directory.parent
        other = GameSave('other-phone', self.game.package, root)
        with self.assertRaises(RuntimeError):
            other.resume('old', 'new', self.game.index_hash)
        guard = GameSave('phone', self.game.package, root)
        with self.assertRaises(RuntimeError):
            guard.resume('old', 'wrong', self.game.index_hash)
        with self.assertRaises(RuntimeError):
            guard.resume('old', 'new', 'tampered')
        guard.resume('old', 'new', self.game.index_hash)
        guard.manifest = self.game.manifest
        self.assertEqual(guard.verify(), 0)

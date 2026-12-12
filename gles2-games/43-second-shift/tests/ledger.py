#!/usr/bin/env python3
"""Exercise the exact Android migrations and event INSERT contract on desktop SQLite."""
from concurrent.futures import ThreadPoolExecutor
import os
from pathlib import Path
import sqlite3
import subprocess
from tempfile import TemporaryDirectory
from threading import Barrier
import unittest

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets/city"


def connect(path):
    db = sqlite3.connect(path, isolation_level=None)
    db.execute("PRAGMA foreign_keys=ON")
    return db


def migrate(db, target):
    for version in range(db.execute("PRAGMA user_version").fetchone()[0] + 1, target + 1):
        db.execute("BEGIN")
        for sql in (ASSETS / f"{version}.sql").read_text().strip().split("\n\n"):
            db.execute(sql)
        db.execute(f"PRAGMA user_version={version}")
        db.commit()


def emit(db, seq, kind, actor, subject, detail="Quay", call=1, save=1, tick=30):
    db.execute("INSERT INTO event VALUES(?,?,?,?,?,?,?,?,?)",
               (save, seq, tick, 0, kind, call, actor, subject, detail))


class Ledger(unittest.TestCase):
    def setUp(self):
        directory = TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.path = Path(directory.name) / "city.db"
        self.db = connect(self.path)
        migrate(self.db, 1)
        for save in (1, 2):
            self.db.execute("INSERT INTO city(save,snapshot) VALUES(?,x'01')", (save,))
            self.db.executemany("INSERT INTO person VALUES(?,?,?,'Porter')",
                                [(save, i, str(i)) for i in range(64)])
            self.db.executemany("INSERT INTO duty VALUES(?,?,?)",
                                [(save, 1, 'officer'), (save, 2, 'officer'), (save, 3, 'desk'),
                                 (save, 26, 'review'), (save, 28, 'clerk')])
            self.db.executemany("INSERT INTO unit VALUES(?,?,?)", [(save, 1, 1), (save, 2, 2)])
            self.db.executemany("INSERT INTO vehicle VALUES(?,?)", [(save, 1), (save, 3)])
        self.add(1, "SOURCE", 6, 3, "Bridge")
        migrate(self.db, 3)
        self.assertEqual(self.rows("SELECT source FROM call"), [(1,)])

    def tearDown(self):
        self.assertEqual(self.rows("PRAGMA integrity_check"), [("ok",)])
        self.assertEqual(self.rows("PRAGMA foreign_key_check"), [])
        self.db.close()

    def rows(self, query):
        return self.db.execute(query).fetchall()

    def add(self, *args, **kwargs):
        emit(self.db, *args, **kwargs)

    def deny(self, *args, **kwargs):
        before = self.rows("SELECT count(*) FROM event")
        with self.assertRaises(sqlite3.IntegrityError):
            self.add(*args, **kwargs)
        self.assertEqual(before, self.rows("SELECT count(*) FROM event"))

    def test_callbacks(self):
        self.add(2, "SOURCE", 6, 3, "Bridge")
        self.add(3, "CALLER", 5, 3)
        self.add(3, "CALLER", 5, 3)
        self.add(4, "CORRECT", 3, 5)
        self.add(5, "CALLER", 5, 3, "One lane blocked")
        self.deny(6, "RECEIPT", 1, 3, tick=29)
        self.add(6, "RECEIPT", 1, 3)
        self.deny(7, "ASSIGN", 3, 1, save=2)
        self.deny(8, "HANDOFF", 6, 3)
        self.assertEqual(self.rows("SELECT seq,detail FROM event WHERE kind IN ('SOURCE','CORRECT') ORDER BY tick,seq"),
                         [(1, "Bridge"), (4, "Quay")])
        self.assertEqual(self.rows("SELECT speaker,desk FROM caller ORDER BY seq"), [(6, 3), (5, 3), (5, 3)])
        self.assertEqual(self.rows("SELECT recipient,sent FROM receipt"), [(1, 4)])
        self.assertEqual(self.rows("SELECT count(*) FROM call"), [(1,)])

    def test_contention(self):
        self.add(2, "SOURCE", 4, 3, call=2)
        start = Barrier(2)

        def race(call):
            db = connect(self.path)
            try:
                start.wait()
                emit(db, 2 + call, "ASSIGN", 3, 1, call=call)
                return call
            except sqlite3.IntegrityError:
                return 0
            finally:
                db.close()

        with ThreadPoolExecutor(2) as pool:
            winners = [i for i in pool.map(race, (1, 2)) if i]
        self.assertEqual(len(winners), 1)
        call = winners[0]
        self.assertEqual(self.rows("SELECT incident FROM event WHERE kind='ASSIGN'"), [(call,)])
        self.deny(5, "ARRIVE", 1, 1, call=call)
        self.deny(6, "ACK", 2, 1, call=call)
        self.deny(7, "CLOSE", 3, 1, call=call)
        self.add(8, "ASSIGN", 3, 2, call=call)
        self.add(9, "CLEAR", 3, 2, call=call)
        self.add(10, "ACK", 1, 1, call=call)
        self.add(11, "ARRIVE", 1, 1, call=call)
        self.add(12, "CLEAR", 1, 1, call=call)
        self.add(13, "CLOSE", 3, 1, call=call)
        self.deny(14, "CLOSE", 3, 1, call=call)
        self.deny(15, "CORRECT", 3, 1, call=call)
        self.add(16, "ASSIGN", 3, 1, call=3-call)
        self.add(17, "ACK", 1, 1, call=3-call)
        self.add(18, "CLEAR", 1, 1, call=3-call)

    def test_records(self):
        self.add(2, "DRAFT", 1, 0)
        self.deny(3, "DRAFT", 2, 0)
        self.deny(4, "SUBMIT", 2, 1)
        self.deny(5, "PUBLISH", 28, 1)
        self.add(6, "PARTY", 1, -1, "Unknown rider")
        self.add(7, "PROPERTY", 1, 3, "Van")
        self.add(8, "SUBMIT", 1, 1)
        self.deny(9, "SUBMIT", 1, 1)
        self.deny(10, "APPROVE", 3, 2)
        self.add(11, "RETURN", 26, 2)
        self.add(12, "SUBMIT", 1, 3)
        self.add(13, "APPROVE", 26, 4)
        self.add(14, "PUBLISH", 28, 5, "Lane clear")
        self.add(15, "SUPPLEMENT", 1, 5)
        self.deny(16, "PUBLISH", 28, 5)
        self.add(17, "DRAFT", 1, 0, call=-1)
        self.assertEqual(self.rows("SELECT revision,public_text FROM bulletin"), [(5, "Lane clear")])
        self.assertEqual(self.rows("SELECT source FROM report JOIN call ON report.save=call.save "
                                   "AND report.incident=call.id"), [(1,)])

    def test_service(self):
        self.add(2, "SERVICE", 25, 3)
        self.add(3, "CLOSE", 3, 1)
        self.deny(4, "REPAIRED", 2, 3)
        with self.assertRaises(sqlite3.IntegrityError):
            self.db.execute("INSERT INTO occupancy VALUES(1,3,0,4)")
        self.deny(5, "REPAIRED", 25, 3)
        self.add(5, "REPAIRED", 25, 3, tick=3630)
        self.db.execute("INSERT INTO occupancy VALUES(1,3,0,4)")
        with self.assertRaises(sqlite3.IntegrityError):
            self.db.execute("INSERT INTO occupancy VALUES(1,1,0,4)")

    def test_simulator(self):
        # A separate save receives only production events. Replay is never seeded with a call.
        root = ASSETS.parents[4]
        with TemporaryDirectory() as classes:
            sources = sorted((root / "app/src/main/java").rglob("*.java"))
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", classes,
                            *sources, "tests/sql/SimLog.java"], cwd=root, check=True)
            stream = subprocess.check_output([
                "java", "-cp", classes, "com.ksu.phonegames.game42.SimLog"
            ], cwd=root, text=True)
        self.db.execute("BEGIN")
        for seq, line in enumerate(stream.splitlines(), 1):
            tick, shift, kind, call, actor, subject, text = line.split("\t", 6)
            self.db.execute("INSERT INTO event VALUES(?,?,?,?,?,?,?,?,?)",
                            (2, seq, tick, shift, kind, call, actor, subject, text))
        self.db.commit()
        self.assertEqual(self.rows("SELECT count(*) FROM receipt WHERE sent IS NULL"), [(0,)])
        self.assertEqual(self.rows("SELECT count(*) FROM release WHERE save=2 AND report=1"), [(1,)])
        self.assertGreaterEqual(self.rows("SELECT count(*) FROM caller WHERE save=2 AND incident=1")[0][0], 2)
        print("Simulator commitments", self.rows(
            "SELECT tick,kind FROM event WHERE save=2 AND incident=1 ORDER BY seq"))

    def test_campaign(self):
        root = ASSETS.parents[4]
        with TemporaryDirectory() as classes:
            sources = sorted((root / "app/src/main/java").rglob("*.java"))
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", classes,
                            *sources, "tests/StreetChecks.java", "tests/Trip.java"], cwd=root, check=True)
            facts = Path(classes) / "facts.tsv"
            subprocess.run(["java", "-ea", "-cp", classes, "com.ksu.phonegames.game42.Trip",
                            facts], cwd=root, check=True, stdout=subprocess.DEVNULL)
            self.db.executemany("INSERT OR IGNORE INTO vehicle VALUES(2,?)", [(i,) for i in range(24)])
            events = facts.read_text().splitlines()
            self.db.execute("BEGIN")
            for seq, line in enumerate(events, 1):
                self.db.execute("INSERT INTO event VALUES(?,?,?,?,?,?,?,?,?)",
                                (2, seq, *line.split("\t", 6)))
            self.db.commit()
        self.assertEqual(self.rows("SELECT count(*) FROM service WHERE save=2 AND completed IS NOT NULL"), [(1,)])
        self.assertGreaterEqual(self.rows("SELECT count(*) FROM release WHERE save=2")[0][0], 3)
        print(len(events), "events from all twelve shifts accepted")

    def test_process_death(self):
        # Exit without ROLLBACK, Python teardown, or close. Cut at every write, then after COMMIT.
        ops = [
            lambda db: db.execute("INSERT INTO occupancy VALUES(1,3,0,4)"),
            lambda db: emit(db, 2, "ASSIGN", 3, 1),
            lambda db: emit(db, 3, "CORRECT", 3, 5),
            lambda db: emit(db, 4, "DRAFT", 1, 0),
            lambda db: emit(db, 5, "SUBMIT", 1, 1),
            lambda db: emit(db, 6, "APPROVE", 26, 2),
            lambda db: emit(db, 7, "PUBLISH", 28, 3),
            lambda db: db.execute("UPDATE city SET snapshot=x'02',generation=2 WHERE save=1"),
            lambda db: db.execute("INSERT INTO policy_pair VALUES(1,2,x'1234')"),
            lambda db: db.commit()
        ]
        for cut in range(1, len(ops)+1):
            self.db.close()
            child = os.fork()
            if not child:
                try:
                    db = connect(self.path)
                    db.execute("BEGIN IMMEDIATE")
                    for op in ops[:cut]:
                        op(db)
                    os._exit(0)
                except Exception:
                    os._exit(1)
            self.assertEqual(os.waitpid(child, 0)[1], 0)
            self.db = connect(self.path)
            saved = int(cut == len(ops))
            self.assertEqual(self.rows("SELECT snapshot,generation FROM city WHERE save=1"),
                             [(bytes([1+saved]), 2*saved)])
            for table in ("assignment", "occupancy", "release", "policy_pair"):
                self.assertEqual(self.rows(f"SELECT count(*) FROM {table}"), [(saved,)])
            self.assertEqual(self.rows("SELECT count(*) FROM event"), [(1+6*saved,)])


if __name__ == "__main__":
    print("Host SQLite", sqlite3.sqlite_version, flush=True)
    unittest.main(verbosity=2)

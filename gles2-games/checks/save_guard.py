"""Private, byte-checked checkpoints for in-place S III game updates.

Take these only after checking the old APK against the trusted inventory.
The game must stay closed until verify() succeeds. Never overwrite conflicts.
"""
import hashlib
import json
import re
import shlex
import subprocess
from pathlib import Path


def check(ok, message):
    if not ok:
        raise RuntimeError(message)


def valid_name(name):
    return (re.fullmatch(r"(?:shared_prefs|databases|files|no_backup)(?:/[a-zA-Z0-9_.-]+)+", name)
            and not {".", ".."}.intersection(name.split("/")))


def sha(data):
    return hashlib.sha256(data).hexdigest()


def private_write(path, data):
    with path.open("xb") as out:
        path.chmod(0o600)
        out.write(data)


class GameSave:
    def __init__(self, serial, package, root):
        check(re.fullmatch(r"com\.ksu\.phonegames\.[a-z0-9_]+(?:\.tour)?", package),
              "Invalid game package")
        self.package = package
        self.adb = ["adb", "-s", serial]
        self.directory = Path(root) / package

    def closed(self):
        pid = subprocess.check_output(
            [*self.adb, "shell", f"pidof {self.package} || true"], timeout=15)
        check(not pid.strip(), "Game must be closed for upgrade " + self.package)

    def shell(self, cmd, data=b""):
        return subprocess.check_output(
            [*self.adb, "shell", "-T", "run-as", self.package, "sh", "-c",
             shlex.quote("set -e; " + cmd)], input=data, timeout=90)

    def manifest(self):
        self.closed()
        entries = self.shell(
            'for dir in shared_prefs files databases no_backup; do '
            '  if [ -L "$dir" ]; then exit 1; fi; '
            '  if [ -d "$dir" ]; then find "$dir" \\( -type f -o -type l \\) -print; fi; '
            'done')
        names = entries.decode().splitlines()
        check(len(names) == len(set(names)) and all(map(valid_name, names)),
              "Unexpected save path " + self.package)
        files = {}
        for offset in range(0, len(names), 32):
            group = names[offset:offset + 32]
            rows = self.shell(
                "for f in " + " ".join(group) + '; do test ! -L "$f"; sha256sum "$f"; done')
            for row in rows.decode().splitlines():
                digest, name = row.split()
                check(name in group and re.fullmatch("[a-f0-9]{64}", digest),
                      "Invalid device digest")
                files[name] = digest
        check(set(files) == set(names), "Incomplete save listing " + self.package)
        return files

    def checkpoint(self, old, new):
        base = self.directory.parent
        base.mkdir(mode=0o700, parents=True, exist_ok=True)
        check(not base.is_symlink() and base.stat().st_mode & 0o077 == 0,
              "Choose a private checkpoint directory with mode 0700")
        self.directory.mkdir(mode=0o700)
        files = self.manifest()
        for name, digest in files.items():
            dest = self.directory / digest
            if not dest.exists():
                for _ in range(3):
                    data = self.shell("cat " + name)
                    if sha(data) == digest:
                        private_write(dest, data)
                        break
            check(dest.exists() and sha(dest.read_bytes()) == digest,
                  "Incomplete checkpoint " + self.package)
        check(files == self.manifest(), "Save changed while checkpointing " + self.package)
        index = dict(package=self.package, serial=self.adb[-1], before=old, after=new, files=files)
        private_write(self.directory / "index.json", json.dumps(index, sort_keys=True).encode())
        self.index_hash = sha((self.directory / "index.json").read_bytes())
        return len(files)

    def resume(self, old, new, index_hash):
        """Reopen after a host interruption using the trusted upgrade log."""
        data = (self.directory / "index.json").read_bytes()
        check(sha(data) == index_hash, "Wrong checkpoint hash")
        index = json.loads(data)
        check(index["package"] == self.package and index["serial"] == self.adb[-1]
              and index["before"] == old and index["after"] == new, "Wrong game or version")
        check(all(valid_name(name) and re.fullmatch("[a-f0-9]{64}", h)
                  for name, h in index["files"].items()), "Invalid save index")
        self.index_hash = index_hash

    def verify(self, restore=False):
        raw = (self.directory / "index.json").read_bytes()
        check(sha(raw) == self.index_hash, "Checkpoint manifest changed")
        expected = json.loads(raw)["files"]
        current = self.manifest()
        missing = sorted(expected.keys() - current.keys())
        check(all(current[k] == expected[k] for k in expected.keys() & current.keys()),
              "Existing save conflict, keep game closed " + self.package)
        check(not missing or (restore and not current.keys() - expected.keys()),
              "Save set changed, keep game closed " + self.package)
        for name in missing:
            check(valid_name(name) and sha((self.directory / expected[name]).read_bytes()) == expected[name],
                  "Damaged checkpoint " + self.package)
        for name in missing:
            self.closed()
            self.restore_missing(name, expected[name])
        if missing:
            self.verify()
        return len(missing)

    def restore_missing(self, name, digest):
        data = (self.directory / digest).read_bytes()
        check(valid_name(name) and sha(data) == digest, "Unsafe recovery")
        parents = [p.as_posix() for p in Path(name).parents if str(p) != "."]
        # The target S III denies hard links under run-as. Stage in the
        # same directory and use toybox's no-clobber move on the closed app.
        self.shell(
            "umask 077; "
            + "".join(f"test ! -L {p}; mkdir -p {p}; " for p in reversed(parents))
            + f'tmp={parents[0]}/.siii-save-$$; '
            'set -C; cat >"$tmp"; '
            'trap \'rm -f "$tmp"\' EXIT; '
            'sum=$(sha256sum "$tmp"); '
            f'test "${{sum%% *}}" = {digest}; '
            f'test ! -e {name}; test ! -L {name}; mv -n "$tmp" {name}; test ! -e "$tmp"', data)

# SPDX-License-Identifier: GPL-2.0-only
"""Validate the user-supplied cartridge and stage only this variant's bytes."""
from pathlib import Path
import gzip
import hashlib
import sys

source, dest = map(Path, sys.argv[1:3])
files = list(source.glob("*.gb")) + list(source.glob("*.gbc"))
if not files:
    files = list(source.glob("*.gbc.gz"))
if len(files) != 1:
    sys.exit(f"Expected one cartridge in {source}")
p = files[0]
with (gzip.open if p.suffix == ".gz" else open)(p, "rb") as f:
    b = f.read(2097153)
if (hashlib.sha256(b).hexdigest() != sys.argv[3] or
        len(b) != 32768 << b[0x148] or (sum(b[0x134:0x14e])+25) % 256 or
        (sum(b[:0x14e])+sum(b[0x150:])) % 65536 != int.from_bytes(b[0x14e:0x150], "big")):
    sys.exit(f"Bad digest, size or cartridge checksum for {p}")
dest.mkdir(parents=True, exist_ok=True)
(dest / "game.gbc").write_bytes(b)

notice = Path(sys.argv[4]).read_bytes()
if not all(x in notice for x in [sys.argv[3].encode(), b"Astra", b"legally own"]):
    sys.exit("Incorrect cartridge notice")
(dest / "ASTRA.txt").write_bytes(notice)

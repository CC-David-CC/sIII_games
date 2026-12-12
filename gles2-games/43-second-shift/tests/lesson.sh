#!/bin/bash
# End-to-end opt-in export and rollback in the isolated debug installation.
set -eu
pkg=com.ksu.phonegames.secondshift.tour
out=${1:?choose a temporary directory}
mkdir -p "$out"
tap(){ adb shell input tap "$(($1*2))" "$(($2*2))"; sleep .48; }
launch(){
    adb shell am start -W -n "$pkg/com.ksu.phonegames.game42.MainActivity" >/dev/null
    sleep 2
}
check(){
    sleep 2
    adb shell am force-stop "$pkg"
    adb exec-out run-as "$pkg" cat databases/harbor.db > "$out/$1.db"
    python3 - "$out/$1.db" "$2" <<'PY'
import sqlite3,sys
d=sqlite3.connect(sys.argv[1])
t,s,g=d.execute("select tick,shift,generation from city where save=1").fetchone()
print('tick', t, 'shift',s,'generation',g,'events',d.execute('select count(*) from event').fetchone()[0])
assert g==int(sys.argv[2])
assert not list(d.execute("pragma foreign_key_check"))
assert d.execute("pragma integrity_check").fetchone()==('ok',)
PY
}
adb shell pm clear "$pkg"
launch
tap 175 414
sleep 9
tap 328 42
tap 88 466
tap 315 65
tap 300 601
tap 238 514
tap 82 407
adb exec-out run-as "$pkg" cat files/lesson.tsv > "$out/lesson.tsv"
head -1 "$out/lesson.tsv"
test "$(wc -l < "$out/lesson.tsv")" -gt 2
check before 1
python3 trainer/train.py --reuse --lesson "$out/lesson.tsv" > "$out/scores.txt"
grep -E 'n=30|lesson actor' "$out/scores.txt"
adb shell -T run-as "$pkg" sh -c "'cat > files/update.nn'" <build/policies/update.nn
adb exec-out run-as "$pkg" cat files/update.nn | cmp build/policies/update.nn -
for mode in adopt rollback;do
    launch
    tap 245 516
    tap 260 411
    if [ "$mode" = rollback ];then tap 260 411;fi
    tap 161 566
    tap 161 570
    tap 161 423
    if [ "$mode" = adopt ];then check adopt 2;else check rollback 1;fi
done
python3 - "$out" <<'PY'
import hashlib, sqlite3, sys
from pathlib import Path
digests = set()
for name in ['before','adopt','rollback']:
    with sqlite3.connect(Path(sys.argv[1]) / (name + '.db')) as db:
        rows = sorted(map(repr, db.execute('select * from event')))
        assert rows
        digest = hashlib.sha256(repr(rows).encode()).hexdigest()
        print(name, 'event rows SHA-256', digest)
        digests.add(digest)
assert len(digests) == 1, "policy update changed the event history"
PY

# Word Trail verification

From this directory with JDK 17, Python 3 and an unlocked S III

```sh
python3 tests/layouts.py
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/word_trail/Trail.java tests/TrailTest.java
java -cp "$out" com.ksu.phonegames.word_trail.TrailTest
python3 ../verify_tour.py 10 --output /tmp/word-test
```

The layout script reproduces the boards and searches for routes through adjacent letters. Each hexadecimal digit in a route gives a row-major cell index. The Java suite checks all 36 words at 29 drag offsets plus edge, repeated and jumping input. The phone test sends normal touch samples along memorized routes through the visible boards. It includes fast and cancelled strokes, backtracking, a jump after a valid prefix, a duplicate, a pause and a guided practice round.

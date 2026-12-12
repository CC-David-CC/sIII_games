# Flick Curling verification

From this game's directory with JDK 17 and the local Android SDK installed, run the model checks and build the regular game.

```sh
mkdir -p app/build/ice
javac -d app/build/ice app/src/main/java/com/ksu/phonegames/flick_curling/Sheet.java tests/SheetTest.java
java -cp app/build/ice com.ksu.phonegames.flick_curling.SheetTest
./gradlew --offline :app:assembleDebug
```

For the isolated automated touch tour on a connected unlocked 720 × 1280 S III, choose a fresh evidence folder.

```sh
python3 ../verify_tour.py 16 --offline --output "$(mktemp -d)"
```

IceTour uses the ordinary visible buttons, drags, and accessibility descriptions. The tour plays all six drills, a short delivery and retry, canceled and upward gestures, a pause in motion and one full shared match. It checks the blank first end, Red's takeout and win in the second, a tied match after Blue wins the third, and a clean rematch. Hardware rendering statistics are logged per delivery, excluding time paused.

For a human check, select Practice. Pull down from the red stone to preview a draw. Release when the dotted line ends over center. Move back to the starting point before release to cancel. Try bending around the guard in the second drill, then clearing Blue with a stronger straight pull in the third. Check for repeatable distance records after relaunch. Pass the phone for a full two-player match. Confirm the next turn waits until all impacts have resolved and that both players agree with the score from the final stone positions.

# Checking Last Train Home

Run these commands from the game directory with JDK 17 and the Android SDK configured.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/last_train_home/Casebook.java tests/CasebookTest.java
java -cp build/model com.ksu.phonegames.last_train_home.CasebookTest
./gradlew --offline :app:assembleDebug
```

For an unlocked 720 × 1280 S III, use a fresh output directory.

```sh
python3 ../verify_tour.py 33 --offline --output build/phone-run
```

ExpressTour sends ordinary touchscreen presses in the isolated .tour package. It visits every evidence file, turns the pages, tries unsupported links and a wrong accusation, uses a hint in the second mystery, pauses, returns to the menu with evidence pinned, resumes, and submits proof in all three mysteries. The tour knows the answers. Use the results for input, layout and state checks. A first-time reader needs to assess the difficulty and duration.

To regenerate the six sound effects and original instrumental loop, run `python3 tests/audio.py`.

Immediately after a fresh three-case tour, run
`python3 tests/endings.py --serial "$ANDROID_SERIAL" --output "$(mktemp -d)/alternate"`
from this game directory. It reopens the three completed cases, uses Replay,
solves the links without hints, chooses the opposite outcome and verifies
both endings and the star after a cold launch. It checks the isolated
package and APK fingerprint before any input.

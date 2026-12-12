# Galaxy S III arcade

Forty-three independent portrait Android games for a Samsung Galaxy S III SPH-L710 running Android 7.1.2. Pick a game from the [catalog](gles2-games/README.md), see [what was tested on the phone](gles2-games/PROGRESS.md) or try [playing together](gles2-games/FAMILY.md).

<p>
<img width="23%" src="gles2-games/31-kart-time-trial/evidence/kart2hairpin.png" alt="Kart Time Trial hairpin">
<img width="23%" src="gles2-games/17-beat-lanes/evidence/chord.png" alt="Beat Lanes chord">
<img width="23%" src="gles2-games/19-pocket-pet/evidence/wish1.png" alt="Willow waiting to catch the yarn">
<img width="23%" src="gles2-games/33-last-train-home/evidence/menu.png" alt="Last Train Home mysteries">
</p>

## Games 41–43

In [Game 41 · The Fourth Keeper](gles2-games/41-the-fourth-keeper/tests/ROOMS.md), record a walk to a locked shutter, rewind and open it for your earlier self. In [Game 42](gles2-games/42-game-42/tests/DRIVER.md), take the bridge or the service lane to the water tower, explore the waterfront or try six driving events.

In [Game 43 · Second Shift](gles2-games/43-second-shift/tests/CITY.md), take the ferry shift as a courier, officer or dispatcher. Follow the same van from an eyewitness account to a corrected bulletin. The game shares driving code with Game 42 and installs independently.

## Games for playing together

<p>
<img width="23%" src="gles2-games/34-whistle-woods/evidence/ride11.png" alt="Railway passengers in Whistle Woods">
<img width="23%" src="gles2-games/35-otter-rapids/evidence/river5.png" alt="Otter Rapids at night">
<img width="23%" src="gles2-games/36-parking-picnic/evidence/lot15.png" alt="Parking Picnic puzzle">
<img width="23%" src="gles2-games/40-firefly-choir/evidence/pond.png" alt="Four musical fireflies">
</p>

Start with a tune in Firefly Choir or a one-move puzzle in Whistle Woods. For a little more challenge, follow the band in Parade Pals, catch the mice in Moon Bounce or build a working contraption in Tinker Treehouse. The [family guide](gles2-games/FAMILY.md) covers all seven additions.

## Play one game

Keep the numbered projects and their sibling `core` library together. With JDK 17, Android SDK 36, platform tools and an authorized USB device, run the following from the repository root.

```sh
cd gles2-games/33-last-train-home
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open Last Train Home from the app drawer. The games run independently and keep their progress on the phone. Updating with the same application ID and signing key preserves Android app data. A conflicting key will prevent the update.

## Verify a change

The [model suite](gles2-games/MODELS.md) runs on a computer. Each game’s `tests/README.md` describes its own checks. Device tests drive a separate build with a `.tour` suffix and may take control of the screen for several minutes. Save any work on the phone before running one.

```sh
cd gles2-games
python3 check_models.py 17 31 33
python3 verify_tour.py 33 --fresh --output "$(mktemp -d)"
```

Rebuild without `-PtourTest` before installing a regular APK. The tests can demonstrate that a route works with ordinary input. Read the tracker for limits on human playtesting and performance measurements.

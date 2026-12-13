# Galaxy S III arcade

Fifty-one independent portrait Android games for a Samsung Galaxy S III SPH-L710 running Android 7.1.2. Pick a game from the [catalog](gles2-games/README.md), see [what was tested on the phone](gles2-games/PROGRESS.md) or try [playing together](gles2-games/FAMILY.md).

The [Astra catalog](emulated-games/APPS.md) adds 49 independent emulator test apps. The repository contains Android frontend source, per-app configuration and selected Galaxy S III screenshots. All 49 ROMs are missing from the checkout by design. No game APKs are included.

See the [latest S III test results](gles2-games/checks/showcase/README.md) and [two-week playtest guide](gles2-games/checks/README.md) for current builds, phone captures and open checks.

<p>
<img width="23%" src="gles2-games/31-kart-time-trial/evidence/kart2hairpin.png" alt="Kart Time Trial hairpin">
<img width="23%" src="gles2-games/17-beat-lanes/evidence/chord.png" alt="Beat Lanes chord">
<img width="23%" src="gles2-games/checks/showcase/19.png" alt="Willow wearing a new bow">
<img width="23%" src="gles2-games/checks/showcase/33.png" alt="Vera Pike gives a statement in Last Train Home">
</p>

## Games 41–43

<p>
<img width="23%" src="gles2-games/checks/showcase/41.png" alt="Four keepers at the lens">
<img width="23%" src="gles2-games/checks/showcase/42.png" alt="Waterfront and bridge in Game 42">
<img width="23%" src="gles2-games/checks/showcase/43.png" alt="Harbor patrol in Second Shift">
<img width="23%" src="gles2-games/checks/showcase/extended/won-12.png" alt="The lit coast at First Light">
</p>

In [Game 41 · The Fourth Keeper](gles2-games/41-the-fourth-keeper/tests/ROOMS.md), record a walk to a locked shutter, rewind and open it for your earlier self. In [Game 42](gles2-games/42-game-42/tests/DRIVER.md), take the bridge or the service lane to the water tower, explore the waterfront or try six driving events.

In [Game 43 · Second Shift](gles2-games/43-second-shift/tests/CITY.md), take the ferry shift as a courier, officer or dispatcher. Follow the same van from an eyewitness account to a corrected bulletin. The game shares driving code with Game 42 and installs independently.

## Games for playing together

<p>
<img width="23%" src="gles2-games/checks/showcase/34.png" alt="Railway passengers in Whistle Woods">
<img width="23%" src="gles2-games/checks/showcase/35.png" alt="Otter Rapids at night">
<img width="23%" src="gles2-games/checks/showcase/36.png" alt="Parking Picnic puzzle">
<img width="23%" src="gles2-games/checks/showcase/40.png" alt="Four musical fireflies">
</p>

Start with a tune in Firefly Choir or a one-move puzzle in Whistle Woods. For a little more challenge, follow the band in Parade Pals, catch the mice in Moon Bounce or build a working contraption in Tinker Treehouse. The [family guide](gles2-games/FAMILY.md) covers 14 games to try together.

## Games 44–50

<p>
<img width="23%" src="gles2-games/checks/showcase/44.png" alt="Shape Harbor">
<img width="23%" src="gles2-games/checks/showcase/46.png" alt="Paint Puddle">
<img width="23%" src="gles2-games/checks/showcase/48.png" alt="Button Buggy">
<img width="23%" src="gles2-games/checks/showcase/50.png" alt="The Lantern Map">
</p>

Match shapes, discover animal calls, mix paint, share a picnic, build a buggy, record a tune or choose an ending in a picture book. [Find a first activity](gles2-games/FAMILY.md#picture-play-and-making-things) for players from about two to twelve. The suggested ages are estimates for playing together.

## Game 51 · Sudoku

[Sudoku](gles2-games/51-sudoku/GOALS.txt) has 270 puzzles. Start with 0–5 in Mini, try 0–9 in Decimal or use 0–9 and A–F in Hex. Zoom enlarges one box. Each puzzle keeps its own progress. [View the phone capture](gles2-games/checks/showcase/51.png).

## Live wallpaper

[Keeper’s Harbor](live-wallpaper/README.md) adds a lighthouse at dusk, passing boats and drifting clouds to the home screen. It installs separately from all 51 games.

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

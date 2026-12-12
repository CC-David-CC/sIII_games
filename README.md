# Galaxy S III arcade

Independent portrait Android games for a Samsung Galaxy S III SPH-L710 running Android 7.1.2. Pick a game from the [catalog](gles2-games/README.md), see [what was tested on the phone](gles2-games/PROGRESS.md) or try [playing together](gles2-games/FAMILY.md).

<p>
<img width="23%" src="gles2-games/31-kart-time-trial/evidence/kart2hairpin.png" alt="Kart Time Trial hairpin">
<img width="23%" src="gles2-games/17-beat-lanes/evidence/chord.png" alt="Beat Lanes chord">
<img width="23%" src="gles2-games/19-pocket-pet/evidence/wish1.png" alt="Willow waiting to catch the yarn">
<img width="23%" src="gles2-games/33-last-train-home/evidence/menu.png" alt="Last Train Home mysteries">
</p>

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

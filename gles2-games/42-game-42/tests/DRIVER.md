# Driving, medals and device tests

The first launch starts in the garage. Follow the five prompts or tap Skip. Revisit the lesson from Pause → First drive. Free Drive has no timer.

- Start steering anywhere in the steering area. The horizontal distance from the first touch sets the angle. Lift to center. The pedal thumb can slide between acceleration, braking and H for the handbrake. Brake to a stop and tap the gear selector to switch between D and R. At speeds above about 1 km/h a tap is rejected. Brake always slows the car.
- Hold Look back for a rear view. Reverse also brings the camera around. Pause → Settings changes steering side and sensitivity, sound and ghost visibility. The app remembers those choices and the selected vehicle.
- Tap Map for an overview with north up. The mint pointer is your car. Elevated roads are orange, the tower is white and the current objective is yellow. A bearing hint suggests a route. Only driving through the correct gate and level advances a timed event. Other legal roads remain open.
- Recover returns to a recent clear position. Recovery, a clock stall that discards simulation time during a run, and entering inspection turn a timed attempt into practice. Select Restart to try again. In Freeze & inspect, drag to orbit, tap Tick +1 to step, and cycle Data for motion, wheel support, contacts and timing.
- Try Stop Line first. Use the distance marks, begin braking well before the gold box and stop with all four corners inside for a second. On Thread the Yard, continue past the last gate and the bay heading west, stop, then back into the bay. In Cross Town, ascend Sail Bridge and descend by Express, or find another pairing. Two crossings of the same branch will not finish it.

## Targets and ghosts

[Reference recordings](../evidence/tapes/reference.csv) are clean, simulated control runs. [Medals](../app/src/main/java/com/ksu/phonegames/game42/Medals.java) multiplies each vehicle's clean event time by 1.08 for gold, 1.27 for silver and 1.65 for bronze, then rounds up to the next whole second. Contact penalties count toward the total. The [18 results](../evidence/medals.csv) demonstrate achievability with ordinary analog inputs under host simulation. Subjective difficulty on a touchscreen still needs human playtesting.

A faster valid time replaces only that event and car's previous best. The time, gate splits and ghost save together in private preferences. Each ghost records six quantized pose components at 10 Hz. After 4,096 samples the recorder halves the sample rate and reuses its buffer. Version, event, model, time and checksum checks discard incompatible ghosts. The display interpolates poses and sends them to a separate translucent batch. A ghost cannot affect contacts, trigger a gate or influence traffic.

From this directory, regenerate the medal report with JDK 17.

```sh
mkdir -p build/driver
javac -d build/driver app/src/main/java/com/ksu/phonegames/game42/*.java tests/*.java
java -ea -cp build/driver com.ksu.phonegames.game42.GhostTest > build/driver/medals.csv
diff -u evidence/medals.csv build/driver/medals.csv
```

## Isolated phone tests

Use one unlocked phone in portrait. Set ANDROID_SERIAL when several devices are attached. Each test starts by clearing only the isolated .tour save. Use a new directory for every call. Run the survey described in [README](README.md) separately.

```sh
tests/device.sh build
tests/device.sh touch build/touch
tests/device.sh campaign build/campaign
tests/device.sh high build/road road 47 3
tests/device.sh high build/finished finished 47 3
tests/device.sh bench build/qualification finished 900 120
```

- **touch** injects touchscreen events through Android instrumentation. It exercises the lesson, independent pointer ownership, cancellation, pause, settings, orbit, views, a pedal-only Stop Line finish, retry, interrupted attempts, background and return. It then force-stops the isolated app and starts a second test to check saved records and vehicle selection. The touch driver reads speed and distance to adjust its pedal. No recorded tape is used in this test.
- **campaign** taps menus and plays all six compact input recordings against the live simulation. It checks the event, finish time and scoring validity. **smoke** plays only Stop Line.
- **high** measures the High Road recording in one of road, wire, collision or finished views. **bench** drives the [continuous workload](WORLD.md) using the production input callback, with eight active traffic cars. The command accepts measurement seconds, warmup seconds and an optional quality label after the view. Raw traces and analysis go under the output directory's perf folder. Inspect the reported pacing verdict, timing coverage, position trace and event flags before claiming qualification.
- Automated runs do not establish human steering comfort. For a short human check, choose the van, drive north to the tower and descend the switchbacks. Miss the service turn on purpose. Find the underpass, reverse out of the loading pocket and park by the quay. Then try Low Road twice in the coupe. Check whether the bearing is readable before committing to a turn and whether you can catch a slide with both thumbs down.

# Paddle Duel verification

From the game directory, run with JDK 17.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/paddle_duel/Match.java tests/MatchTest.java
java -cp "$out" com.ksu.phonegames.paddle_duel.MatchTest
```

The simulation checks centered and angled returns, a late attempt behind the paddle, single goal accounting, and 1,000 serve projections. It plays 40 matches per opponent with 200–322 ms between controller updates, alternating the targeted edge of the paddle with ±6 units of error. This is an automated feasibility test with access to the projected landing mark.

Face returns also check the AIM marker against the reflected ball path. The host replays 500 Nico matches with a perfectly repeating left-right edge drill, including a sequence that previously ran past 160 seconds. It also checks 500 seeds per rival with one decision per incoming ball. These drills cover the aiming strategy separately from the Android input and rendering.

On an unlocked S III with a 720 × 1280 portrait screen, run the isolated touch tour.

```sh
./gradlew -PtourTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.ksu.phonegames.paddle_duel.tour.test/android.test.InstrumentationTestRunner
adb logcat -d -s Arcade:I Duel:I DuelTour:I
```

The Android tests use accessibility labels corresponding to the yellow landing mark and match results. A drag moves the paddle along the lower touch strip. The tour plays edge shots against Rio, attacks the sideline against Nico and banks against Cleo. Each match keeps the original 160-second limit. The cup test intends to lose the middle match in order to exercise all three. The other tests play a practice loss and a match against each opponent. Scores and test captures stay in the test app.

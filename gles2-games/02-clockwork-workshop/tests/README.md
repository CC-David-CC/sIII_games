# Clockwork Workshop checks

Use JDK 17 in this game directory.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/clockwork_workshop/Shop.java tests/ShopTest.java
java -cp "$out" com.ksu.phonegames.clockwork_workshop.ShopTest
```

The test checks all five commissions by hand, insufficient stock, fractional production, upgrade rates and duplicate delivery. For real touchscreen checks, start with a fresh isolated test app on the unlocked S III. Execute in order. Each test starts a new process so the next can verify restoration.

```sh
./gradlew -PtourTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
for test in Purchase Orders Production
do
  adb shell am instrument -w -e class "com.ksu.phonegames.clockwork_workshop.WorkshopTour#test$test" com.ksu.phonegames.clockwork_workshop.tour.test/android.test.InstrumentationTestRunner
done
```

Purchase starts with zero gears. Orders expects a running first-tier press and buys upgrades through the visible controls. Production uses the completed save to select the first trial and time a new press without screenshot capture.

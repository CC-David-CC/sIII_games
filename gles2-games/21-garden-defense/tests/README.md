# Garden Defense verification

Run from this directory with JDK 17 and a configured Android SDK.

```sh
mkdir -p app/build/garden
javac -d app/build/garden app/src/main/java/com/ksu/phonegames/garden_defense/Garden.java tests/GardenTest.java
java -cp app/build/garden com.ksu.phonegames.garden_defense.GardenTest
./gradlew --offline :app:assembleDebug
```

With an unlocked 720 × 1280 S III attached, run the isolated touchscreen test.

```sh
python3 ../verify_tour.py 21 --offline --output "$(mktemp -d)"
```

GardenTour checks a path tap, a range preview, a purchase and refund, accelerated speed, pause and resume, rain, an undefended loss, retry, an unaffordable purchase and all twelve waves. It uses public controls for each perfect defense and checks the last garden's record in the menu. The test build has a separate application ID.

For a human check, tap a plus near the bend, switch between Fast and Long and compare coverage. Buy a Fast spray. Plant a second spray with the remaining water, then start the wave. Inspect both sprays while beetles pass, try slowing the runners with Rain, and try refunding and rebuilding on the second trail. Try each garden at normal speed before comparing accelerated play.

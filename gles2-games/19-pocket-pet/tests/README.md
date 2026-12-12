# Willow’s window

Run from the Pocket Pet directory with JDK 17.

```sh
javac -d build/pet app/src/main/java/com/ksu/phonegames/pocket_pet/Pet.java tests/PetTest.java
java -cp build/pet com.ksu.phonegames.pocket_pet.PetTest
./gradlew --offline :app:assembleDebug
python3 ../verify_tour.py 19 --offline --output "$(mktemp -d)"
```

The JVM checks all six days with 0–200 ms simulated catch delay and restores every action mid-animation. The phone test reads visible cues, tries early bedtime and an incorrect treat, then plays through six days with a relaunch during sleep. It checks the album and room selection. The new game starts fresh and leaves prototype preferences alone.

For human testing, check whether Willow's pose and prompt make the next wish clear, how easy it feels to tap the moving yarn in time and whether the album encourages a perfect replay. Check pause during a leap and return after a few minutes to confirm the routine waits.

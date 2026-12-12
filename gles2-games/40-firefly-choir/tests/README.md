# Firefly Choir

Run from this folder with JDK 17. For the phone run use the portrait S III.

```sh
javac -d build/notes app/src/main/java/com/ksu/phonegames/firefly_choir/Choir.java tests/ChoirTest.java
java -cp build/notes com.ksu.phonegames.firefly_choir.ChoirTest
python3 ../verify_tour.py 40 --fresh --offline --output "$(mktemp -d)"
```

The JVM checks the recording limit, both playback speeds, helpful mistakes and all 30 challenges. The phone test makes a tune, pauses playback, hands it to a second player, deliberately chooses a different note, recovers, then plays the echo and pattern books. It knows every answer.

For a shared first session, let a child experiment with one or two singers. Repeat a short tune together, then let the child be the leader. Try muted play to see whether the shapes and animation alone make sense. Older players can take turns making a melody and handing the phone over to copy it. There is no timer. First-time comprehension and audio balance need human feedback.

# Space Shooter checks

From this directory with JDK 17 and the unlocked S III

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/top_down_space_shooter/Orbit.java tests/OrbitTest.java
java -cp "$out" com.ksu.phonegames.top_down_space_shooter.OrbitTest
python3 ../verify_tour.py 14 --output /tmp/sector-run
```

The host suite checks an idle loss, pursuit without steering, a lethal hit arriving alongside a final clear, pool cleanup and continuous horizontal sweeps at 17 rates. The collision fixture deliberately places the two pulses and is separate from full-run feasibility checks. The device tour uses only the visible buttons and a continuous drag across the control strip. It lets aimed pulses exhaust the three lives, retries, pauses and starts the campaign.

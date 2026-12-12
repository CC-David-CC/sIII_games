# City and workload checks

## Street survey

The garage is the origin. Coordinates are in metres. East is +X, south is +Z and up is +Y. A car at zero yaw faces north.

[WorldTest](WorldTest.java) measures [the street links](../app/src/main/java/com/ksu/phonegames/game42/Routes.java) once each, summing three-dimensional chord lengths between survey stations. A junction has at least three incident ends. A breadth-first search from the garage must reach every node. The two levels of Sail Bridge share a position on the map and remain separate in the graph. The open apron, parking aisles and secondary lane paths add no mileage.

[Host measurements](../evidence/world.txt) give **5.116 km**, 55 links, 36 nodes, 32 junctions and 20 independent cycles. The cycle count is links minus nodes plus one for a connected network. Three easy loops to try are the perimeter, the market blocks around the garage and the tower circuit. Entering Heights from the garage by Sail Bridge takes 251 m to the junction near the tower. The lower Express ramp takes 341 m, avoiding the long western hairpins. Continuing under the bridge to those hairpins takes 903 m in total. The east coast route takes 864 m.

The audit places the 5.18 m by 2.00 m van on every link at intervals of at most 20 cm. It samples the curved driving routes again with lateral offsets of 0 and ±2 m. Every placement must have wheel support and a clear body. The height comparison includes banking at the offset positions. A grade of 0.26 occurs on the short back face of the jump. [SupportTest](SupportTest.java) exercises a moving takeoff and landing.

The same audit checks event and traffic spawn clearance, gate direction and deck, full van containment in event bays, approaches to the parking rows, and packed render coordinates against the production road vertices and eight collider corners. [RecordEvents](RecordEvents.java) drives and replays the six events with all three vehicles. [Reference times](../evidence/tapes/reference.csv) are simulated times. A reference pilot cannot establish whether the touch controls feel good.

## Repeated workload

[Workload](Workload.java) reads the production simulation through the input callback. It starts in the garage with the compact and eight traffic vehicles using seed 42. A route follower samples progress every nine ticks and sends steering, pedal, handbrake and gear commands. It adjusts return speed to allow for traffic waits. No reset or repositioning occurs between laps. The first 120 seconds cover the bridge, tower, west coast and approach to the waterfront.

| Seconds within each lap | Driving task |
| --- | --- |
| 0–60 | Start near (−155, 105) heading east. Stop at (181, 105) and turn back via the apron. |
| 60–120 | Cross the market district and slow near (5, −53) among the eight traffic vehicles. |
| 120–180 | Cross the upper span heading north, crest the hill, descend the hairpins and take the jump at (148, −105). |
| 180–240 | Return beside the jump, pass the pillars under the bridge, reverse in the tunnel and exit through the alley at X = 42. |
| 240–300 | Graze passing traffic, scrape the ferry wall, use the handbrake to turn south and return to the waterfront start. |

[Host coverage](../evidence/workload-host.csv) uses consecutive 3,600-tick windows after warmup. Speeds are signed longitudinal metres per second. Maximum brake is measured above 10 m/s. Queue ticks require a yielding driver below 2 m/s. Side and scrape counts use contacts with a normal within 30° of the car's lateral axis. A scrape additionally requires speed above 2 m/s. Handbrake ticks require yaw rate above 0.4 rad/s in magnitude. The second window of lap two also recorded incidental side contact. These host checks leave physical frame rate, temperature, input latency and on-device coverage to the phone run.

Run from the game directory with JDK 17. Passing a file argument to WorkloadTest saves and replays the complete control stream, checking state digests and the final state.

```sh
set -e
mkdir -p build/audit
pkg=com.ksu.phonegames.game42
javac -encoding UTF-8 -d build/audit app/src/main/java/com/ksu/phonegames/game42/*.java tests/*.java
java -ea -cp build/audit "$pkg.WorldTest"
java -ea -cp build/audit "$pkg.RecordEvents" build/audit/tapes
java -ea -cp build/audit "$pkg.WorkloadTest" build/audit/workload.g42
```

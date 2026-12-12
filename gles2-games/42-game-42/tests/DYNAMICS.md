# Driving model and host measurements

Run these commands from the Game 42 directory with JDK 17. Assertions are required.

```sh
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/game42/*.java tests/*.java
for suite in HandlingTest ImpactTest SupportTest AudioTest ClockTest CameraTest ScoringTest TrafficTest StressTest RecordEvents
do
    java -ea -cp build/check com.ksu.phonegames.game42.$suite || exit 1
done
```

[Handling CSV](../evidence/handling.csv) has one row per vehicle. [Other results](../evidence/dynamics.txt) have one test name followed by comma-separated key=value fields per line. [Event times](../evidence/tapes/reference.csv) cover all 18 vehicle and event combinations. Results here are from the host JVM. Phone audio, touch comfort and frame pacing need device tests.

## Handling

| Model | 0–60 km/h, s | Dry stop, m | Damp, m | Loose, m | Turn diameter, m | Top, km/h | Reverse, km/h |
|---|---:|---:|---:|---:|---:|---:|---:|
| 0 Compact | 4.13 | 16.53 | 18.07 | 23.60 | 11.34 | 122.66 | 24.18 |
| 1 Coupe | 3.20 | 13.72 | 16.95 | 22.27 | 10.43 | 142.83 | 27.80 |
| 2 Van | 5.37 | 17.83 | 19.57 | 25.59 | 14.67 | 109.52 | 20.58 |

[HandlingTest](HandlingTest.java) uses the Quay apron for acceleration, dry braking from 60 km/h, 60–40 km/h coast-down, reverse, six alternating gates, and both turning circles. The outer front wheel trace at 1.5 m/s includes 22 cm of tread. Equal drag and rolling deceleration give all three cars the same 168.61 m coast distance. The top-speed, constant steering, sliding and surface comparisons use large flat fixtures to isolate the variables. The split stop puts two wheels on the loose shoulder. All three cars pull toward the higher grip side. The compact can stop inside the 25 m gate spacing at 60 km/h on asphalt, but nearly consumes it on the shoulder.

[Car](../app/src/main/java/com/ksu/phonegames/game42/Car.java) uses meters, seconds, kilograms and radians. X points east, Y up and Z south. Heading zero faces north. Positive steering turns right. The frame origin lies at nominal pavement height beneath the center of mass. Front and rear axles sit half a wheelbase from that origin. World velocities carry lateral momentum through a turn. Tire forces and their lever arms change yaw using rectangular inertia. The steering rack limits rate and reduces lock with speed. With zero steering command its target is always zero. The car never queries a route or next gate.

Each tire has 18 cm droop, 11.5 cm bump travel, spring preload and damping relative to the local road normal. Longitudinal and lateral acceleration bias pitch and roll. Wheel loads follow that motion and set individual friction circles. A tire with no support provides no force. A hard landing solves inward normal velocity at the bump stops and projects excess travel out. This was added after deep drops overwhelmed the springs. [SupportTest](SupportTest.java) covers 24 drops, curb travel, the live kicker, roof clearance, edge departure and twelve passes over or beneath Sail Bridge.

The initial rear-drive setup could spin under sustained medium throttle. Limiting coupe torque as rear lateral speed exceeds 1.75 m/s keeps its peak side speed at 3.02 m/s in a 3 s bend starting at 16 m/s, with 74% steering and 64% throttle. Full throttle still produces 6.01 m/s of side speed. Lifting off tightens the line on all models. In a separate 0.30 s handbrake test the coupe retained 4.30 m/s of lateral speed without correction and 0.25 m/s after countersteering.

## Contacts and limits

[Contact](../app/src/main/java/com/ksu/phonegames/game42/Contact.java) tests horizontal oriented rectangles plus vertical intervals. Pitch and roll affect tires and rendering. Wall and car contacts approximate the body as an upright prism. The road query picks reachable support at each wheel. The underside of a deck is a separate solid. World IDs follow insertion order. Other cars use the negative of their one-based array position.

At 60 ticks/s the solver queries up to 256 nearby solids per body, then chooses enough shared substeps for 8 cm of predicted corner motion including translation, yaw and vertical motion. New impulses can change that estimate during the tick. Separation axes give a face or corner contact with normal impulse, up to 7.5% restitution above 2 m/s closing speed and friction capped at 21% of normal impulse. Overlap correction changes positions only. The skin is 0.15 mm. A 32-substep cap or residual above 8 mm on the twelfth solver pass increments the exhaustion counter. [ImpactTest](ImpactTest.java) fails on exhaustion, wall intrusion over 2 mm or pinch overlap over 4 mm. All 2,460 thin barrier trials at 48 m/s passed, including reverse, glancing and downhill approaches. Peak wall overlap was 0.389 mm. Opposing cars close at 96 m/s in a separate test.

[StressTest](StressTest.java) drove seeds 0–99 for 60 s each with eight other vehicles. The player covered 22.26 km. Across all cars the peak measured overlap was 0.224 mm against a 12 mm failure threshold. No solver exhaustion occurred. Supply a single seed to rerun one drive. On failure the first ordinary input stream goes to `build/failures/stress-SEED.g42`. [TrafficTest](TrafficTest.java) holds a lane for 46 s, builds a queue of at least two for over 16 s and checks that drivers pass the obstruction after release. A separate garage test checks three minutes of unattended traffic on seeds 42 and 64. Pass 100 as its argument to run seeds 0–99.

## Timing, scoring and feedback

[ClockTest](ClockTest.java) compares the production state digest on each of 1,200 ticks under 60, 30, 20 and irregular presentation schedules. The digest rounds positions, velocities and angles to 0.0001 of each unit. A two-second stall discards 112 ticks and invalidates the score. Pausing resets the time origin. [ScoringTest](ScoringTest.java) probes ordered swept crossings, deck identity, recovery, containment, reverse entry, repeated branches and deliberate replay divergence. [RecordEvents](RecordEvents.java) drives and replays the complete events.

[CameraTest](CameraTest.java) reconstructs the 78° vertical field of view and 18 cm near plane at 16:9. It tests all four corners, edge midpoints and center at four times per tick. During look-back, two clear camera arms could still interpolate through an angled post. A second sweep now tests the path between eye positions. When blocked, the camera uses the safe eye and continues blending orientation. The view follows the engaged reverse gear even when briefly rolling forward downhill.

[AudioTest](AudioTest.java) measures the 22.05 kHz mono synthesizer before Android playback. The compact tone rises from 32 Hz at idle to 104 Hz at 6 m/s under power. Paired renders verify a 14-tick impact gate. Slip, loose surface, damp pavement and scrape levels come from contact state. Android audio focus and track lifetime remain separate from the simulation.

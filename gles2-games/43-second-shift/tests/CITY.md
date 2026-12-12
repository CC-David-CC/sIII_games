# Second Shift • city model and play guide

Run `python3 check_models.py 43 -v` from `gles2-games` with JDK 17. The CityChecks entry point reads `app/src/main/assets/city.nn`. The optional `python3 tests/ledger.py` from this directory exercises the Android migrations on host SQLite, including a 90 second uninterrupted simulated incident with one save/reload. Neither command supplies evidence about display pacing or human input.

## Getting started

Move the left circle forward to walk to the compact. Release, tap Enter and wait for the door. Hold the accelerator for about 3.3 seconds, then brake. The first stop is at the intersection 42 m ahead. Tap Act when stopped inside the 13 m delivery zone. The arrow gives a straight-line bearing. The east street at x = 28 leads under Sail Bridge and the center ramp goes over it.

Enter changes to Ride beside an occupied car. Ask the driver to stop, then tap Exit. An occupied seat stays occupied if a door cannot clear the surroundings. A different role takes over the existing resident, wherever they currently are. The alternate-role preview starts at the shift opening with separate inference counters and lesson history. Returning discards the preview.

## Jobs and consequences

An incomplete End Shift leaves a missed-job bit in the save. Completion after 180 s pays half. Damage reduces score. A review or repair can extend into another job. The city continues after the twelfth job, cycling the list while retaining its people, vehicles, memories, records and score.

| Shift | Ordinary goal | Alternate or carryover |
|---|---|---|
| Ferry keys | Deliver a part by the crossing. | Skip it and Dev must cover a late ferry, delaying the next pickup. |
| An old friend | Park within 3 m of Dev, tap Act, wait for boarding and drive to East Quay. | Leaving during boarding cancels the transfer. Try again when stopped. Dev remembers the ride. |
| Under Sail | Check the lower entrance and provide a statement. | Skipping the visit withholds the follow-up request. |
| Two lines | Work the desk, assign Unit 1, then clarify Lower Quay. | A resolved case can be reviewed. The second unit finishes its separate ferry call. |
| Port rush | Deliver to the depot at (78, −50). | Ferry workers cross the quay. A late, clean delivery still earns points. |
| Change cars | Tap Act to hail a driver, exit your car, walk to the marked ride, board as a passenger and ride at least 1.5 s. Request a stop and change to another car for West Quay. | A short ride can be retried. The compact stays where you left it. |
| On duty | Acknowledge the call, respond downstairs and tap Act to arrive, clear and file. | If a report is already filed, inspect the site for partial credit. |
| A quiet stop | Follow the florist. Use Act inside 32 m to request a stop. | Close the distance to settle it, or allow the follow to time out. |
| In print | Review a submission, return it for a deck correction and approve the revision. | Add a supplement to an existing approved report. Its old bulletin remains pinned. |
| Out of service | Park near the garage. Act to book a 75-credit repair. After 60 s meet Dev and enter that car again. | Leave to explore while it is unavailable. The job survives a restart. |
| Night parcel | Deliver high on Sail at (0, −250). | A stop directly below the marker fails the elevation check. |
| Another morning | Change roles and return to the ferry. | Preview the opening as someone else and compare the outcome with the continuing city. |

## Production boundaries

* `City.step()` advances 1/60 s. `Car.step`, `Contact`, `World`, `Routes` and `Controls` come from Game 42. Drivers and pedestrians are distinct from 24 cars. Cars have a driver and a passenger seat. Doors commit after 18 ticks, rechecking occupancy, speed, range and service. Walking and exit probes sample the reachable ground below a height ceiling and test solid and car footprints.
* Near decisions use 6 Hz for people and 20 Hz for motors. Distant decisions use 1.5 and 6 Hz. Hysteresis is 100/130 m for residents and 90/110 m for vehicles, with duty and incident exceptions. Moving traffic retains physical simulation across distances. Remote unoccupied cars can skip physics when stationary and clear. This is two decision tiers, without distant event-only traffic integration.
* The opening collision comes from initial approach speed and real contacts. A stopped van can independently become visible. Only a report creates its call. Each witness reacts to their own observation. The first location is ambiguous. Subsequent accounts, desk confirmation and unit delivery are separate events. The default unit is headed for the upper deck until the correction reaches it before the turn. The other unit is committed to a lost bag. The van and its follower may remain delayed in pedestrian traffic.
* `CitySnapshot` v4 reads v3 and checks the CRC, length, seat mapping and version. It retains controls already applied to cars, poses, deck, wheel state, door transactions, schedules, pending messages, jobs and eight memories per resident. Input is released on resume. A single nonrecursive opening checkpoint supports alternate roles. Preview uses the active policy generation. The Android writer owns the separate ordered ledger outbox.
* Street Replay samples the actual population every half second plus the first impact, storing up to 600 samples. It records the latest recollection, decision time, top proposals, requested intent and actuator state. The recording is transient and expires as new samples replace old ones. The database keeps attributed statements and receipts across restarts.

## Host evidence and limits

With bundle `2e489781e48bdc87f670a110f6d375a12661a2d82e6c06fac7a4ee3f25c36f56`, CityChecks verified the following.

| Evidence | Scope |
|---|---|
| Opening delivery and exit at (−1.56, −35.94) | Fixed control inputs, including a save five ticks into Enter. |
| Upper deck y = 7 and lower y = 0 | Continuous drive to the upper deck, on-foot exit and reentry. A separate fixture tests a failed exit and a lower-deck exit. |
| Unit receipt at ticks 252 and 852 | Delaying personal delivery by 600 ticks changed the physical route. At the same later tick, one car was at y = 0 and the other at y = 6.69. A distant private memory and destination change left three observers' input and score arrays identical for 240 ticks. |
| Three speakers and published report | Normal policies through source, assignment, correction, response, return, approval and publication. A second run restored at tick 90 retained byte-identical checkpoints. |
| Completion mask fff | All twelve objective gates in order. Later jobs use fixture placement at stops. These checks do not establish continuous traversal of the entire campaign. |
| Same requests, different cars | Two drivers independently drove a compact 3.276 m and a van 2.933 m in a 90-tick test with the same straight route cue. Wear stayed on the van and memory on the driver. This combines learned motor output and distinct physics. |

The game uses local numeric sensing and a scripted route graph. Its first report wording and some case follow-ups are authored. The log distinguishes personal experience from corrected information, but does not model free-form dialogue. The current walker controller can pause at obstructions and vehicles can queue indefinitely. Local contact checks prevent walking through people and cars, but cannot plan a long detour. Service disables entry and resets wear at completion, without a separate towing simulation. The campaign uses a primary dispatch chain and a secondary duty assignment, with limited concurrent routing. The timing experiment repeats both delivery schedules after exchanging the two officers’ networks. See [phone results](../STATUS.md) for measured performance and the automated campaign. Human usability remains unverified.

## Playing straight through

[Trip.java](Trip.java) runs a separate control-only route with the packaged networks. It walks to the car, reverses to pick up Dev, powers down at East Quay, approaches the van from the east road and changes to the desk. Kit calls for a ride, exits after a short trip and walks back to the compact. Nia files the report, climbs Express on foot and catches the florist. After repair Kit crosses the upper deck. Finally control moves to Sid. The city reloads after each job. The script can see the exact state for steering. It never writes positions, puts someone in a seat or changes case outcomes directly. It uses traffic gaps particular to the opening seed. The separate SQL campaign test accepts all 94 resulting events.

Street contacts use a 35 cm radius around each walker. The simulation first tests walking against scenery, other walkers and oriented car bodies. Blocked NPCs try local tangents. Next the shared vehicle simulation advances. StreetSpace checks the swept vehicle body against everyone still outside, including boarding pedestrians. A blocked vehicle yields at its previous pose. Movement and turning contribute to the sweep. Height separates the two decks. The tests independently recompute clearances for the whole 21,696-tick route. Queues and obstructed destinations are still possible.


## Showcase changes

The extra label while standing near another resident uses the same nearest neighbor as conversation. The distance badge measures horizontal range. A vertical cue distinguishes an upper-road destination from the quay below. Dev needs an available passenger seat. Bring the car within 3.6 m and stop before offering the ride. Street Replay stores reverse, brake, handbrake and responding lights with the sampled car, so reviewing an earlier response uses its own light phase.

Pedestrians can walk to the nearer end of a stopped car to pass it. Late long-distance commuters jog. A frightening sight has a short initial stress peak. The active report decision still comes from the resident's network. A driver can briefly back clear after trying to move for over two seconds, subject to rear clearance. A deliberate stop or short queue gap cancels that request.

In the host evaluation of 30 fixed 70-second scenes, the deployed policies with these rules reached publication in 30 cases and missed two of 1,140 walking goals. Earlier rules reached publication in 28 and missed 341 goals. Impacts per kilometer changed from 0.65 to 0.64 and total low-speed time while requesting more than 2 m/s went from 69.92 to 71.38 seconds. The latter includes accelerating from rest. A fresh fit had 30 publications, five missed walking goals, 0.62 impacts/km and 74.50 low-speed seconds. This build keeps the original bundle for better arrival and waiting results and compatibility with existing lessons. These are controlled host comparisons. Congestion and missed appointments remain possible.

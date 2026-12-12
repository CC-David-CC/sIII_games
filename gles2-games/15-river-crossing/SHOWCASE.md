# Play checks for Games 15–29

Run `python3 check_models.py {15..29}` from `gles2-games` in Bash. All 15 JVM checks passed on December 12, 2026. The game Kotlin sources also compiled against the local Android SDK and core. The 99 bundled WAV files decoded as 16-bit PCM with distinct sample data, nonzero peaks and no full-scale samples. Mixing, audio latency, sensor feel and frame pacing still need device checks. Use the collection test results for the build and device status.

## What to try on the phone

Repeat with music and effects disabled. Each event should still be readable. After a pause or app switch, resume without a held input. Report the game, level, control mode and action just before a problem.

| Game | Change and play check |
| --- | --- |
| 15 River Crossing | Watch a log wake approach the bank. Hop off on the edge warning, collect the glowing firefly and follow the flag. Check the one-life and one-hop labels. |
| 16 Flick Curling | In drills, compare the target rings with the power meter and short-shot cue. Watch the ice spray and stone stop on opposite sides of the goal radius. |
| 17 Beat Lanes | Learn the four numbered pads. Follow the bright rails and timing band, pause mid-song and restart for a full count-in. Try a chord in slow practice and check the early or late advice without changing the tour score. |
| 18 Shadow Patrol | Preview a risky wait. Verify the warning, spend a turn and follow the sight line back to the owl that raised the alarm. |
| 19 Pocket Pet | Tap the butterfly in three alternating window panes. Willow should leap and earn the day's bow while keeping the same wish. Reopen the game, tap Willow on the menu to change outfits and check the six-day album. |
| 20 Switchyard | Set a route and compare the first train's destination badge with the switches. Time the next change by the draining lock bar. Look for headlights in the night yard. |
| 21 Garden Defense | Compare blue coverage dots for two sprinkler types. Watch the nozzle aim at its target, the spray recharge and the rain timer run down. |
| 22 Island Tactics | Hold a two-step tile to trace the route. Collect a shell, then check that the goal brackets move to the other side's home. |
| 23 Lantern Dungeon | Follow footprints back through a lit room. Check the next-turn hazard on Wait and the arrows, and revisit the trail after restoring. |
| 24 Tile Town | Use the dotted lots to connect a road. Preview the last missing segment to a stranded home and compare the highlighted links and projected tax with construction. |
| 25 Hill Climb Trial | Jump in practice, compare the axle gauge to the buggy and tip the nose with each pedal. Look for both tire indicators on landing. |
| 26 Pocket Pinball | Hold one flipper to catch. Aim past an obstacle and check the first-bounce marker. Slide back down to cancel, then release a shot and check its point popup. |
| 27 Stack the Skyline | Center the two bars and compare the lit overlap with the trim. Check progress toward a three-drop repair and inspect the frozen bars after a miss. Finish a tower to raise its flag. |
| 28 Marble Maze | Set neutral flat, then with the phone angled toward you. Lower each edge and compare the direction label, gauge and marble. Recenter while moving, pause, resume and try the stick on the striped pit boards. |
| 29 Mini Golf 3D | Aim a bank shot using the gold diamonds. Ease off a hot approach and watch the speed gauge at the cup. Check the stop marker and try a second bank in practice. |

## Added regression checks

The host tests cover the pet's optional hunt and old saves, whole-network forecasts in Tile Town, predicted pinball positions against real releases, and synthetic tilt samples at three resting angles. The instrumented tours include the first bow, the rhythm restart and the singular life label. Physical tilt and speaker quality require a person holding the phone.

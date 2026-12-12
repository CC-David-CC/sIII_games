# The Fourth Keeper • room and tape guide

Room files are plain UTF-8. See [West Window](fixtures/west-window.room), a separate thirteenth fixture. Campaign maps in [Tower.java](../app/src/main/java/com/ksu/phonegames/keeper41/Tower.java) go through the same parser. No room names or solutions are recognized by the walker or mechanisms.

Run from the Game 41 directory with JDK 17.

```sh
tests/replay.sh 2 tests/solutions/02.tape
tests/replay.sh 2 tests/solutions/02.tape --compare tests/fixtures/late.tape
tests/replay.sh tests/fixtures/west-window.room tests/fixtures/west-window.tape --all
tests/replay.sh suite
tests/replay.sh suite --quiet
```

Replace the two fixture filenames with your own for a new room. The default trace reports changes of position, orders, blocked and crossed thresholds, station owners, power, outcome tick and a SHA-256 digest of the final typed fields. Use `--all` for every tick, including step progress, tide phase, charge and decay. `--compare` compares two replays in the same room field by field on every tick until the first difference. `suite` checks the 12 main routes and the independent room. `--quiet` suppresses the successful trace.

## Authoring format

Start with `tower1 number title`, then a rectangular map up to 9 columns and 8 rows. Cell coordinates start at (0,0) in the upper left and increase right and down. Use `#` for rock, `.` for a safe tile and a single `@` for the entry. Leave a rock border around new rooms intended for the phone. Put `--` on its own line. Add the mechanisms below, one per line. All IDs are unique alphanumeric tokens starting with a letter. Replace spaces within display names with underscores. Declare sources before their consumers. Each consumer needs *all* listed sources.

```text
plate   id name x,y
winch   id name x,y chargeTicks decayTicks
relay   id name x,y holdTicks source [source ...]
shutter id name x,y x,y source [source ...]
tide    id name x,y x,y periodTicks openTicks phaseTicks
lift    id name x,y source [source ...]
beacon  id name x,y source [source ...]
```

Plates, winches and the single exit occupy different floor tiles. Relays occupy rocks. Shutters and tide gates span edges between adjacent safe tiles. Gates take no standing space. Opening a blocked gate releases a pending order. Entering on an open tick reserves that crossing, even if power drops immediately. The closed gate refuses all later arrivals. Tides admit at tick t if `(t + phaseTicks) % periodTicks < openTicks`.

The loader rejects missing or repeated IDs, forward or duplicate dependencies, invalid dimensions, overlapping stations or thresholds, nonadjacent gates and disconnected cells. A second reachability pass even allows every visited source to stay powered forever. It rejects a self-locked region that remains unreachable under this generous assumption. This geometric test cannot prove a room is solvable within thirty seconds. Supply a winning tape.

A line in a tape file is `slot tick target`. Slot 0 is live and 1–3 are echoes. Commands use ticks 0–899. Targets are an operating station ID, `@`, an x,y tile, or `wait`. A winch tap means operate, whether given by coordinate or ID. Keep orders in nondecreasing time per slot. Multiple commands in one tick are applied in file order. A final `cut` entry on an echo documents the rewind time up to tick 900. It cannot stop an order. The host tool defaults the cut to the last command when omitted. Blank lines and `#` comments are permitted in tapes.

## Committed state

Every floor begins with all keepers at the clock, no job, all memory cleared and the tide in its marked phase. An order starts time, or Start runs without an order. Each edge takes 12 ticks at 30 Hz. The route uses breadth-first search with north, east, south, west tie-breaking and assumes shutters are traversable. A closed door waits without replanning. Replacing an order midway finishes the current edge first. The maximum remaining wait for this step is 11 ticks. Wait releases a winch immediately. A stationary body still presses a plate.

For the transition from t to t+1, apply each actor's commands at t and move from committed gate state t. Count each safe arrival once. The worker mask includes everyone actively turning a drum and everyone standing on each plate. Occupancy is boolean. Advance each node once in dependency order using the combined inputs. New power admits passage on the next transition. The live keeper then checks the exit, followed by timeout at 900. A relay latches when it reaches its consecutive hold duration. An unpowered relay clears incomplete progress immediately. A winch turns at one unit per worked tick. Once full it stays powered until its decay runs out, or stays locked if its decay is zero. Releasing a direct drum with one tick of decay removes power on that transition. Partial progress on a ratchet resets on release. The other drums lose partial progress one tick at a time. Reapplying a fading drum rebuilds lost charge.

A save carries a separate checksummed score block plus an attempt block with room checksum, rules version, active tick, order streams, mute flags, creation order and assisted state. Stored cell IDs are row-major, and winch jobs carry stable node indices within that revision. Tape cuts and commands are separate. Loading, seeking and branching replay the commands without replaying sounds or awarding scores. A branch removes live orders at and after its tick. Review holds the winning state after a successful exit. The original attempt remains untouched until branch confirmation.

## The climb

Coordinates below are the same zero-based map coordinates as the files. Times are committed ticks. A command specified at 90 is applied as tick 90 starts. These routes illustrate play and make no optimality claim.

| Floor and teaching goal | One recording plan | Timing and an alternative | Failure and shortcut check |
| --- | --- | --- | --- |
| [01 Clock Room](solutions/01.tape) • charge then leave | From (2,4) tap W (2,1), then X (5,2) at 120. | W fills at 80 and leaves seven seconds of residual charge. Finish at 168. A saved keeper can turn W continuously instead. | Leaving at 50 loses the partial charge. X cannot power itself. |
| [02 Someone at the Door](solutions/02.tape) • the same walk can change | From (1,2) record W (7,2) and cut at 90. Tap P (1,3) at 90 and X (4,1) at 150. | Reach the launch side of S (4,2) after three steps or 36 ticks. P takes one step, lighting S at 102. Three more steps give W at 138. Finish at 210. Pressing P at zero lets the echo arrive at 72 without stopping. | Without P the echo waits from tick 36 through 900. Releasing W removes lift power. W and X cannot share a body. |
| [03 The Long Cable](solutions/03.tape) • hold a distant circuit | From (2,3) save P (2,5) and walk to X (5,5). | P powers both S and X at 24. Finish at 180. Wait on P is also valid. | Leaving P after crossing S drops X. No single body can occupy both. |
| [04 Two Bells](solutions/04.tape) • overlap two duties | From (4,4) save W (1,2). Tap P (7,2), then X (4,1) at 180. | Both light at 60. R locks at 119. Finish at 252. Swap the live and echo jobs. | Moving off at 118 prevents the last count. Two distinct stations require two keepers. |
| [05 Low Water](solutions/05.tape) • let the float lead | From (3,3) record W (7,3), then tap X (5,5). | T opens at 180 and closes at 270. The waiting keeper reaches W at 288. Finish at 312. Departing on the next tide also works. | Giving up at T drops the order. W is on the far side and must stay worked. |
| [06 Borrowed Hands](solutions/06.tape) • interrupt after a ratchet | From (5,3) save A (1,1) then B (7,1) at 150. Head to X (6,5). | A locks at 116. B and the lift light at 270. Separate keepers can split A and B. | Switching to B at 90 stops A too early. The two doors and B's direct link prevent bypassing the job. |
| [07 Split Stair](solutions/07.tape) • choose a route | From (4,5) save P (2,6). Hold W (2,5) then issue X (3,1) at 150. | West crosses the tide at 180 and finishes at 228. [East](solutions/07-east.tape) uses another echo on B (6,6). Walk via (7,1) then X at 120 to finish at 168. | Leaving W at 75 loses power before passing S. The west route is shorter in tiles. P must remain occupied on either route. |
| [08 The Dry Dock](solutions/08.tape) • repair an early decision | From (1,3) save A (7,2) then B (6,5) at 240. Take P (2,1) immediately and X (1,5) at 360. | P lights at 36 and A locks at 125. B lights at 288. Finish at 420. Branching at 45 to issue P also works. | Issuing P at 180 leaves the worker short of A when B interrupts. H stays closed. Going straight to X cannot skip B. |
| [09 Counterweight](solutions/09.tape) • coast on stored power | From (1,4) operate W (1,1), then P (7,5) at 240 and X (2,4) at 450. | W fills at 191. R locks at 404 before W expires at 465. Finish at 522. An echo can steady W. | Waiting at X instead of P never latches R. The two stations are ten steps apart. |
| [10 Three Voices](solutions/10.tape) • synchronize three jobs | From (4,4) save A (1,1) and B (7,1). Take C (4,6), then X (4,1) at 210. | All three light by 72 and lock at 161. Finish at 270. Any one of the three can be the live job. | Leaving just before 161 resets R. Two keepers cannot supply all three inputs. |
| [11 The Missing Minute](solutions/11.tape) • pass access along a chain | From (4,3) save A (1,1), B (7,1), C (7,6). Hold P (2,6) then issue X (4,1) at 180. | P, C, B, A light at 60, 84, 120, 156. Finish at 264. The echoes can be saved in reverse order. | Leaving P before C starts crossing breaks the chain. All three distinct remote jobs must still be held at exit. |
| [12 First Light](solutions/12.tape) • bring four hands together | From (4,4) save A (1,2), B (7,2), C (7,6). Press P (1,5), D (4,2) at 150 and X (4,1) at 600. | C crosses H after 48. D lights at 222. T opens at 390. B lights at 414, opening S for A at 438. At 17 s the lens has 73 of 90 ticks. R locks at 527. Finish at 612 with 9.6 s left. A later move to D also works. | Leaving D at 526 prevents the latch. R reads four distinct plates directly, each requiring a stationary body. Three bodies can never supply four. After the latch the live keeper still has to walk to X. |

The [tests](CampaignTest.java) compare every canonical tick with shuffled seeks and reconstruct the same solution using player-facing order and rewind operations. For timing margins they shift each order one tick at a time in both directions within valid order and loop bounds, stopping at the first failure. The reported minimum is the smallest distance to such a failure minus one tick, ignoring changes forbidden by order or loop bounds. The tests separately perturb all orders together by up to 15 ticks, clipping negative ticks to zero and moving cuts later as necessary. Automated input tolerance does not establish human puzzle comprehension.

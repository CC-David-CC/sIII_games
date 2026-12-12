# The Fourth Keeper on the Galaxy S III

See the [S III collection update](../checks/showcase/README.md) for the latest tour and frame measurements. Earlier tests below retain their original scope.

The puzzle works on the target phone. **Frame spacing still misses the original target.** At the busiest point, ten minutes of four-keeper play averaged 30.19 presented FPS with 26 frames in the slowest sliding second. The p95 and p99 intervals were 49.66 and 66.17 ms. [Hardware report](REVIEW.txt).

[![At tick 525 all four keepers are in place and the lens has charged for 88 of 90 ticks](evidence/frames/full/12-tick-525.png)](evidence/frames/full/12-tick-540.png)

## How to inspect a missed latch

Choose floor 12 and record A, B and C as separate echoes. Keep the order even when the door is closed. Tap P, then D after five seconds. At 17 seconds the last input has run for 73 of 90 ticks. Leaving half a second later still loses the latch. Open Review and look at [tick 525](evidence/frames/full/12-tick-525.png). All four lamps are lit and the relay needs two more ticks. Compare [tick 540](evidence/frames/full/12-tick-540.png). In a failed attempt, select an earlier tick and choose Practice from here. Leave D only after the ring locks. A practice win has a separate record.

## Acceptance checks

| Requirement | Result | Evidence |
| --- | --- | --- |
| Same tape, different futures | Passed | [Host tests](evidence/models.txt) show the same order first works at tick 72 or 138, or waits 864 ticks at the shutter. [Replay trace](evidence/trace.txt). |
| Tick contract, crossings, occupied stations, 89/90 boundary, last tick, clock, branch, incompatible and truncated saves | Passed in JVM | [Regression tests](tests/OrdersTest.java), [shuffled reconstruction](tests/CampaignTest.java) and [results](evidence/models.txt). |
| Twelve rooms, two paths on floor 7, all four final positions required | Passed in JVM | [Floor notes](tests/ROOMS.md). The tightest individual shift tested was 34 ticks. Final replay at tick 612 leaves 9.6 seconds. |
| Replays, independent fixture, malformed inputs, 1,200 seeded attempts | Passed in JVM | [Commands](tests/README.md), [external room](tests/fixtures/west-window.room) and [output](evidence/models.txt). |
| Restore after process death | Passed on phone | [Saved orders](evidence/touch/restore/touch-interrupt.txt) and [resumed tick 230](evidence/touch/restore/touch-restore.txt). Three echoes and a win at 593. |
| 100 seeks below 100 ms p95 | Passed by conservative bound | [Repeated identical frames](evidence/perf/repeated/seek-bounds.json) gave a 95.59 ms p95 bound and 109.14 ms maximum. [Original single-frame measurement](evidence/perf/single/summary.json) could not match the delayed fences. |
| Rapid drag and release | Passed | [100 final positions](evidence/perf/drag/drag.json) after 1,700 requests. Up to 32.63 ms from final motion to draw callback. Presentation latency for these rapid gestures is unverified. |
| Sustained 24 FPS over every sliding second | Passed | [Measured full profile](evidence/perf/full/summary.json), [display rings](evidence/perf/full/rings.jsonl.gz) and [device metadata](evidence/perf/full/meta.json). |
| Original 30 FPS pacing | Failed | 29.6 FPS in the worst ten seconds. The p95 and p99 limits failed. No interval above 100 ms. |
| First-time player discovery and explanation of a missed latch | Unverified | A new player still needs to try the game. Automated touchscreen tests cannot establish intuition or enjoyment. |

## Artwork comparison

These are matching review ticks on the phone from independent runs. The test sends D near second five, so exact order times can differ by a few ticks. Each timing comparison below uses a separate 45-second active run after five seconds of warmup. These profiles are local to the isolated measurement build. All use the same room, orders, sound and touch targets.

| Renderer | At 5 seconds | Waiting at 12.5 s | Four inputs at 17.5 s | Latched at 18 s | FPS | p95 / p99 ms |
| --- | --- | --- | --- | --- | ---: | ---: |
| [flat](evidence/perf/flat/summary.json) | [View](evidence/frames/flat/12-tick-150.png) | [View](evidence/frames/flat/12-tick-375.png) | [View](evidence/frames/flat/12-tick-525.png) | [View](evidence/frames/flat/12-tick-540.png) | 30.18 | 49.66 / 50.11 |
| [iron](evidence/perf/iron/summary.json) | [View](evidence/frames/iron/12-tick-150.png) | [View](evidence/frames/iron/12-tick-375.png) | [View](evidence/frames/iron/12-tick-525.png) | [View](evidence/frames/iron/12-tick-540.png) | 30.20 | 49.66 / 66.14 |
| [full](evidence/perf/short/summary.json) | [View](evidence/frames/full/12-tick-150.png) | [View](evidence/frames/full/12-tick-375.png) | [View](evidence/frames/full/12-tick-525.png) | [View](evidence/frames/full/12-tick-540.png) | 30.20 | 49.66 / 66.05 |

The iron pass adds a cached stone deck, riveted plates, coiled rope and a brass clock dial. The final pass adds rain and pulses on energized cables. The flat view has a better p99, but the same missed p95. None passes all original thresholds. The full treatment retains the sustained floor and shows circuit direction. Reduced motion disables the ambient animation.

## Touch evidence on the SPH-L710

Two fresh automated touchscreen tours passed on the finished build. See [run one](evidence/touch/final-1.txt), [run two](evidence/touch/final-2.txt) and [the touch driver](app/src/androidTest/java/com/ksu/phonegames/keeper41/KeeperTour.java). These are Android touch events with state checks for coordinates and timing. Neither the host solver nor a direct method call moves a keeper in these captures.

| Step | Phone screenshot |
| --- | --- |
| Ask the live keeper to reach W across the shutter | [Blocked destination](evidence/touch/02-blocked.png) |
| Keep and start again | [Echo waiting](evidence/touch/02-blue-waiting.png) |
| Step on P to let the original order finish | [Winch powering the lift](evidence/touch/02-through.png) |
| Let the same echo wait 30 seconds with no help | [Timeout](evidence/touch/02-no-power.png) |
| Revisit the failed run at tick 105 | [Review and edit](evidence/touch/02-repair.png) |
| Hold the four final inputs and leave once the ring locks | [Charging](evidence/touch/12-hold.png), [latched](evidence/touch/12-lit.png), [coast](evidence/touch/12-return.png) |
| Scrub the successful loop or return after activity recreation | [Review](evidence/touch/12-review.png), [restored](evidence/touch/12-restored.png) |

The [complete touchscreen campaign](evidence/touch/campaign.txt) finished all twelve floors in order, including First Light at tick 613 with three echoes. The [100-cycle memory measurement](evidence/perf/memory/summary.json) completed. Each cycle records, seeks, branches, retries and resets. Process PSS grew from 30,536 to 34,318 KiB. Allocated heap grew 334 KiB, including 13 KiB of managed heap. EGL and graphics PSS were unchanged. The two samples do not establish long-term leak freedom. Room history is bounded at four 900-tick rows.

The [regular APK checksum](evidence/apk.sha256) matched the phone after installation. See the [launch capture](evidence/regular-launch.png) and [build notes](REVIEW.txt).

[Home and display sleep](evidence/touch/screen.txt) passed on the isolated build. The first two runs timed out when the phone's swipe screen kept focus. For the successful run, an external swipe on the unsecured lock screen returned focus after wakeup. The game stayed paused at 44 and 80 ticks respectively. No lock settings changed.

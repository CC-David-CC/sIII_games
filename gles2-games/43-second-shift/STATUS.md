# Second Shift on the Galaxy S III

See the [S III collection update](../checks/showcase/README.md) for the latest tour and frame measurements. Earlier tests below retain their original scope.

The regular APK starts offline. Install with [these commands](tests/README.md#regular-offline-install). The app and phone test have separate saves. The [brief](GOALS.txt) includes stretch goals that remain open.

The checkout started at `9f0d4c5`. Game 43 links to Game 42's existing Java physics and roads. Game 42 and the shared library retain their original code. Phone qualification used app revision `242f8de` and the test package hash in [device metadata](evidence/perf/full/meta.json). The [trainer record](trainer/evidence.txt) identifies the policy image and host runs. The [storage mapping](STORAGE.md) describes the two upstream sources and the local migrations. All residents and incidents are fictional.

| Goal | Result | Evidence and scope |
|---|---|---|
| Walk, board, change driver, cross decks and exit | Passed | [Model checks](evidence/models.txt) cover occupancy, refused exits, deck height and persistent identity. [Phone tour](evidence/phone/tour-1.txt) uses injected touches and two simultaneous controls. |
| Solid people and cars | Passed in tested routes | [Street checks](evidence/collision.txt) on Android, 5,400 busy ticks and independent clearance checks throughout the campaign. A blocked vehicle stops. A local avoidance step can still leave people waiting. |
| Patrol roof lights | Passed | [Phone view](evidence/phone/officer.png) and 264 pose checks at both detail levels, including steering, tilt and interpolation. |
| Intake through publication | Passed in tested chain | [SQLite checks](evidence/ledger.txt), [Android SQLite 3.9.2](evidence/phone/device-sql.txt) and the [live trace](evidence/models.txt) cover three speakers, correction, unit response, return, resubmission, approval and publication. A second duty assignment exists. General concurrent dispatch remains limited. |
| Personal perspective | Passed in sampled experiments | [Identical inputs and outputs](trainer/evidence.txt) with an unrelated change and different physical routes when a correction arrives late. Repeating the paired runs with the two officers’ learned parameters exchanged gave the same split between decks. |
| Local neural policies | Passed | [Reproduction](trainer/README.md) for 64 residents and 24 vehicles. The host fits ran in 2.988 s locally and 1.825 s across llm-49 and llm-60. Simulated loss with retry took 1.974 s. Disabling one motor network changed its path by up to 28.05 m in five seconds. |
| Autonomous reliability | Failed on some seeds | 28 of 30 published, versus 30 for the pooled baseline. 341 of 1,140 foot trips missed the 70 s window. Updating every model at full rate also yielded 28 publications, 345 missed trips and 0.62 impacts per km versus 0.65 with scheduling. Boundary continuity, general detours and congestion recovery need more work. |
| Twelve jobs, service and role changes | Passed by automated controls | [Host](evidence/models.txt) and [offline phone campaign](evidence/phone/campaign.txt) reached 1,070 points in 21,696 ticks. The route reads game state and issues controls. The separate placement fixtures are identified in the [play guide](tests/CITY.md). No human campaign test. |
| Street Replay and persistence | Passed for recorded checks | [Impact](evidence/phone/impact.png), [records](evidence/phone/records.png), [restored screen](evidence/phone/restored.png), [radio states](evidence/phone/radio.txt). The timeline covers five minutes. The role preview leaves the original city paused. |
| Local lesson and rollback | Passed | [Phone exercise](evidence/phone/lesson.txt) transferred a retrained officer using 32 observations. Generation 1 → 2 → 1 left all 25 event rows unchanged. Publication rates stayed at 28 of 30. |
| Audio interruption and Back | Passed | [On-device test](evidence/phone/interrupt.txt) checked the mixer stopping on transient focus loss, starting on regain and stopping on pause. |
| Normal package | Passed | [Signature and installed hash](evidence/phone/install.txt), [launch screen](evidence/phone/regular.png). Fresh install followed by a same-version replacement. A cross-version Android upgrade remains unverified. |
| Frame rate | Passed for displayed timestamps | See below. Unique changing poses remain unverified. |
| Frame spacing | Failed | All three interval limits were exceeded. |
| Visitor handoff | Unverified | A new player still needs to follow a ferry worker, compare the accounts and describe the next shift without coaching. |

## Device workload

SPH-L710, Android 7.1.2, 720 × 1280, Adreno 225, GLES 2.0. After two minutes of warmup, the isolated build ran three five-minute scripted loops with finished scenery, local policies and SQLite active. The [summary](evidence/perf/full/summary.json) includes stops, changes of role and hitches. The drive includes a stop request and response. It does not establish an escalated pursuit or a passenger decision under sustained load. The separate campaign covers passenger travel. The scheduler uses two update ranges. Event-only distance simulation and exact per-role deadline misses remain unverified.

SurfaceFlinger recorded 27,181 distinct presentation timestamps over 900 seconds. The mean was 30.20 FPS, the lowest sliding second had 28 frames and the worst ten seconds averaged 30.00 FPS. The first and last loops averaged 30.197 and 30.200 FPS. Two submissions repeated the same tick and interpolation time. The median interval was 33.08 ms, p95 was 49.69 ms, p99 was 66.17 ms and the longest was 114.76 ms. There were 433 intervals above 51 ms and one above 100 ms. A full second stayed above the requested 24 FPS floor even though individual frames could be late.

[Per-identity samples](evidence/perf/full/activity.json) averaged 85.2 active identities per interval, including distant updates. These counters do not establish that everyone was nearby. The simulation averaged 60.001 ticks/s with zero reported dropped time. PSS started at 52,118 KiB, peaked at 64,247 and ended at 61,935. The maximum sampled writer queue was two. Sampled last commit time was 81 ms at p95 and 243 ms at worst, on the background thread. The trial database ended at 2,207,744 bytes across the warmup and three loops.

[Compare all runs](evidence/perf/comparison.csv) with the [base](evidence/phone/quality0.png), [shops](evidence/phone/quality1.png) and [finished](evidence/phone/quality2.png) views. The five short controls each cover one minute. The sparse control reduces occupied traffic. The simple control counts teacher evaluations in place of neural passes. Only the full run measures sustained play.

The finished, flat, shops, sparse and teacher runs all averaged 30.18–30.22 FPS. Their p95 intervals were 49.69–49.72 ms. The finished renderer spent 18.59 ms at p95 in draw calls versus 15.93 ms for flat. Removing detail did not improve the observed frame spacing in this sample, so the normal build retains both art passes. These single trials cannot isolate the cause of the long tail.

The [manual gear update](tests/README.md#manual-gear-selection) passed its [phone test](evidence/phone/gear.txt). The [current APK hash](evidence/apk.sha256) matched the installed package after an in-place update. Earlier performance captures and install logs describe the previous build.

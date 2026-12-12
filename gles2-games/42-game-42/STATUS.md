# Game 42 on the Galaxy S III

See the [S III collection update](../checks/showcase/README.md) for the latest tour and frame measurements. Earlier tests below retain their original scope.

The main shortfall is uneven frame spacing. The final city averaged **30.22 displayed FPS** and never fell below 28 frames in any one-second window. A 49.69 ms p95 misses the original 35 ms goal. The 24 FPS floor holds over a second. Individual gaps can still exceed 41.67 ms. [Run report](REVIEW.txt) and [reproduction steps](tests/README.md).

[![Finished native view](evidence/render/asphalt/motion.png)](evidence/render/asphalt/rest.png)

## Acceptance checks

| Requirement | Result | Evidence and limits |
| --- | --- | --- |
| Connected city and practice | Passed | [Survey](evidence/world.txt) and [map notes](tests/WORLD.md). 5.116 km, 32 junctions, 20 independent cycles. |
| Vehicle behavior, thin barriers, mixed support, stability, clock and recovery | Passed in JVM tests | [13 model checks](evidence/models.txt), [handling results](evidence/handling.csv) and [test tolerances](tests/DYNAMICS.md). |
| All cars and events | Passed in JVM tests | [18 legal gold times](evidence/medals.csv) from [control tapes](evidence/tapes/reference.csv). No claim that the difficulty suits a new driver. |
| Six events in one phone session | Passed with recorded controls | [Gate and result log](evidence/phone/campaign.log) and [tour result](evidence/phone/tours/campaign.txt). The 42 Run finished tick 5,742, six gates, zero penalty, no replay mismatch. |
| Lesson, two pointers, mirror, cancel, pause, time manipulation, retry, failure, background and process restore | Passed with automated touch | [Touch test](app/src/androidTest/java/com/ksu/phonegames/game42/TouchTour.java), [result](evidence/touch/touch.log), [Stop Line](evidence/touch/touch-result.png), [restore](evidence/touch/restore.log). The isolated test reads the speed to adjust the pedal. |
| Two fresh repository tours | Passed | [First](evidence/phone/tours/repeat-1.txt) and [second](evidence/phone/tours/repeat-2.txt). |
| Same geometry in all inspection modes | Passed for four captures | [Frozen state and camera hashes](evidence/phone/survey/survey.csv). Each row below uses one pose. No visible roof holes or deck swaps in these captures. The freeze panel obscures part of the horizon. |
| Qualification workload | Passed | [15 checked minutes](evidence/phone/coverage.json), [host side-contact and turn audit](evidence/workload-host.csv) and [raw frame telemetry](evidence/phone/finished/game.log.gz). All eight traffic vehicles remained active. |
| Sustained 24 FPS over every second | Passed | [Complete display report](evidence/phone/finished/summary.json), including worst ten seconds, per-minute memory and frame tails. |
| 30 FPS pacing | Failed | p95 above 35 ms in all tested modes. Other finished-view thresholds passed. [Display rings](evidence/phone/finished/rings.jsonl.gz) and [metadata](evidence/phone/finished/meta.json). |
| First-time van drive and coupe retry | Unverified | [Human route](tests/DRIVER.md). No person was observed judging steering or navigation. Audio quality and interruption by another audio app need a listening test. |

## Inspection captures

| Pose | Flat | Hidden lines | Probes | Finished |
| --- | --- | --- | --- | --- |
| upper | [View](evidence/phone/survey/survey-upper-road.png) | [View](evidence/phone/survey/survey-upper-wire.png) | [View](evidence/phone/survey/survey-upper-collision.png) | [View](evidence/phone/survey/survey-upper-finished.png) |
| lower | [View](evidence/phone/survey/survey-lower-road.png) | [View](evidence/phone/survey/survey-lower-wire.png) | [View](evidence/phone/survey/survey-lower-collision.png) | [View](evidence/phone/survey/survey-lower-finished.png) |
| landing | [View](evidence/phone/survey/survey-landing-road.png) | [View](evidence/phone/survey/survey-landing-wire.png) | [View](evidence/phone/survey/survey-landing-collision.png) | [View](evidence/phone/survey/survey-landing-finished.png) |
| scrape | [View](evidence/phone/survey/survey-scrape-road.png) | [View](evidence/phone/survey/survey-scrape-wire.png) | [View](evidence/phone/survey/survey-scrape-collision.png) | [View](evidence/phone/survey/survey-scrape-finished.png) |

## Diagnostic timing

The three one-minute runs use the same garage-to-tower inputs, eight other vehicles and five seconds of lead-in. Each reached 30.22 displayed FPS. The collision mode adds the probe overlay to wireframe. Its p95 combined CPU time was 0.82 ms higher in this sample. These are separate runs with normal device variation. The frame interval p95 did not improve in flat shading.

| Profile | Worst sliding second | Worst ten seconds | p95 CPU ms | p95 / p99 display ms | Max display ms |
| --- | ---: | ---: | ---: | ---: | ---: |
| [Road](evidence/phone/road/summary.json) | 29 | 30.1 | 13.00 | 49.69 / 49.81 | 66.26 |
| [Wireframe](evidence/phone/wire/summary.json) | 28 | 30.1 | 17.82 | 49.72 / 49.87 | 66.87 |
| [Collision](evidence/phone/collision/summary.json) | 28 | 30.2 | 18.65 | 49.72 / 49.93 | 66.26 |

The [renderer notes](tests/RENDER.md) cover spatial bounds, textures, splats and the resolution experiment. All profiles below ran for 60 seconds. The final column reports the last process PSS sample. PSS varies with the driver, the process heap and other running services.

| Profile | Stationary | Accelerating | End PSS KiB |
| --- | --- | --- | ---: |
| [Geometry](evidence/render/geometry/perf/summary.json) | [Garage](evidence/render/geometry/rest.png) | [41 km/h](evidence/render/geometry/motion.png) | 43,901 |
| [Light](evidence/render/light/perf/summary.json) | [Garage](evidence/render/light/rest.png) | [41 km/h](evidence/render/light/motion.png) | 44,274 |
| [Trim](evidence/render/trim/perf/summary.json) | [Garage](evidence/render/trim/rest.png) | [Drive](evidence/render/trim/motion.png) | 40,613 |
| [Asphalt](evidence/render/asphalt/perf/summary.json) | [Van](evidence/render/asphalt/van-rest.png) | [Drive](evidence/render/asphalt/van-motion.png) | 40,454 |

A separate 10.98-second Android screen recording is in the local build directory at `build/evidence/harbor.mp4`. [Capture metadata](evidence/phone/harbor.json) and [SHA-256](evidence/phone/video.sha256) identify it. The recorder downscaled the screen to 432 × 768. The game surface remained native. The captured video may contain duplicates and capture-induced slowdowns. It was excluded from all timings.

The [regular APK checksum](evidence/apk.sha256) matched the phone after installation. See the [launch capture](evidence/regular-launch.png) and [build notes](REVIEW.txt).

An independent manual ADB check of the regular package used a held accelerator at the garage. [The car reached 42 km/h](evidence/phone/regular-drive.png) and [reopened stationary](evidence/phone/restore42.png) after force-stop. The regular package did not run the privileged test workload. Full performance equivalence between the regular and isolated APKs remains unverified.

The [manual gear update](tests/README.md#manual-gear-selection) passed its [phone test](evidence/phone/gear.txt). The [current APK hash](evidence/apk.sha256) matched the installed package after an in-place update. Earlier performance captures and install logs describe the previous build.

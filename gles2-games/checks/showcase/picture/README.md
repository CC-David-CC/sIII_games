# Games 44–50 on the Galaxy S III

Each game ran in a separate disposable .tour package. Android instrumentation sent touchscreen events using known controls and read screen descriptions. The tests can use known answers. The device is a Samsung SPH-L710 on Android 7.1.2 with a 720 × 1280 display. See the [commands](../../README.md) and [parent report](../README.md).

## Play and interruption

On a separate run the phone opened each activity, started play, went Home, replaced the background process and reopened the app. The images show play before leaving and after pressing Resume. The Android report links include the original and replacement process IDs.

| Game | Automated play | What returned | Captures |
|---|---|---|---|
| [44 · Shape Harbor](44.txt) | 18 boards, an incorrect match, dragging, both tap orders and the island map | The window remains fitted. The roof stays on the boat. | [Before](44-before.png) · [Resumed](44-resumed.png) |
| [45 · Hide and Peep](45.txt) | Four habitats, visible prompts, a wrong voice and muted duets | The cow and chick remain visible on the farm. | [Before](45-before.png) · [Resumed](45-resumed.png) |
| [46 · Paint Puddle](46.txt) | Painting, saving, reopening, a wrong mix, all 12 recipes and a new stamp | The first red drop remains in the bowl. Back reveals the red dot on the paper. | [Before](46-before.png) · [Resumed](46-resumed.png) |
| [47 · Snack Safari](47.txt) | 20 picnics, undo, a wrong basket, uneven sharing, passport and surprise meal | One fruit is on the plate and one remains on the tray. | [Before](47-before.png) · [Resumed](47-resumed.png) |
| [48 · Button Buggy](48.txt) | Three trails, three stars, three repairs and a saved build | Honey Hill resumes driving. The route advances during capture. This checks continuation, not the exact pause tick. | [Before](48-before.png) · [Resumed](48-resumed.png) |
| [49 · Pocket Band](49.txt) | Recording three instruments, pause, undo, nine patterns and a saved mix | The loop resumes with its original score. See the extra note below. | [Before](49-before.png) · [Resumed](49-resumed.png) |
| [50 · The Lantern Map](50.txt) | Three stories, an incorrect picture note, all six endings and the stamp map | The same acorn is missing from the scene and present in the tray. | [Before](50-before.png) · [Resumed](50-resumed.png) |

## Pocket Band follow-up

The first interrupted run showed a diamond before the two requested notes. The unexpected note was visible both before leaving and after resuming. The [second run before leaving](49-retest-before.png) and [after Resume](49-retest-resumed.png) shows only the expected circle and flower, with a [different process](49-retest-process.txt). During three additional [clean starts](49-notes.txt), we checked the stored score after every tap. All three began blank and recorded only the intended notes. The separate timing probe also recorded two notes. The original extra input remains unexplained. The workbook flags it for human review. [Repeat the check](../../../49-pocket-band/tests/README.md) and watch for an unintended note on a clean launch.

## Short presentation samples

A separate run opened each illustrated scene and sampled eight seconds of the activity layer after the opening touches. No screenshots were taken during these samples. The script counts distinct actual presentation timestamps from overlapping SurfaceFlinger polls. It includes long intervals. The rate and lowest sliding second describe the tested view only. They cannot establish sustained play, control latency, suitability for children or performance while streaming.

| Game | Scene | FPS | Lowest sliding second | p95 ms | p99 ms | Longest ms | Trace warnings |
|---|---|---:|---:|---:|---:|---:|---|
| [44](44.json) | Beacon Bay with the first shape fitted | 60.25 | 59 | 16.6031 | 16.6641 | 33.1146 | None |
| [45](45.json) | Clover Farm with two animals revealed | 55.25 | 51 | 33.0841 | 33.1146 | 33.1146 | None |
| [46](46.json) | First recipe with red selected | 59.5 | 58 | 16.6336 | 33.0841 | 33.1146 | None |
| [47](47.json) | First fruit served to the elephant | 60.25 | 59 | 16.6336 | 16.8472 | 33.0841 | None |
| [48](48.json) | Honey Hill with the default build | 57.625 | 53 | 17.1524 | 33.1146 | 49.6261 | None |
| [49](49.json) | Two notes in an eight-beat loop | 53.875 | 49 | 33.1146 | 33.1146 | 33.3282 | None |
| [50](50.json) | Acorn Hollow with one acorn collected | 60.375 | 60 | 16.5726 | 16.6336 | 17.5187 | None |

Each linked summary has a corresponding numbered .json.gz file containing the raw timestamp polls. The [probe](../../picture_pace.py) uses the shared [interval math](../../../42-game-42/tests/perf/analyze.py). Human first play, speaker quality, accessibility and extended use remain open.

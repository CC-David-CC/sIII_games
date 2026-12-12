# Second Shift policies

Run from `gles2-games/43-second-shift` with JDK 17, Python 3.10+ and a C++17 compiler named `g++`. The measured Linux host used Python 3.14.4, OpenJDK 17.0.21.1 and GCC 15.2 on little-endian x86-64. No Python packages, GPU, SSH service or Android SDK are needed for the local run.

```sh
python3 -u trainer/train.py --evaluate
sha256sum build/policies/city.nn
sha256sum app/src/main/assets/city.nn
```

To recreate the installed generation 1 training set, run these commands in a separate checkout of revision `85ce7a6`. That source predates the new walking, stress and traffic rules. A fresh fit here is a candidate, and the existing game keeps its deployed weights. [Showcase evaluation](showcase.txt) compares those deployed weights with all-active, pooled and teacher runs on the current simulator. Use the generation 1 pooled image from the earlier checkout when reproducing its pooled baseline.

```sh
mkdir -p build/recheck
javac -d build/recheck app/src/main/java/com/ksu/phonegames/game42/*.java trainer/*.java
cp app/src/main/assets/city.nn build/recheck/
java -ea -cp build/recheck com.ksu.phonegames.game42.Evaluate build/recheck 30 4200 city all teacher
```

The first command in the training section trains twice, exports, tests the production Java reader, exercises a local lesson, then runs five matched 30-seed evaluations. Omit `--evaluate` for the faster build and proof. The script writes under ignored `build/policies/` and leaves the packaged model alone. A compiler, CPU or floating-point library change can alter the trained bytes. Compare behavior as well as digests if the build differs. `--reuse` skips fitting and reuses existing intermediate files for the same revision.

[Manifest](manifest.json) records hashes of the sources, teacher and student traces, each personal training set and its weights. Generation 1 has 88 independently fitted models, 448,800 bytes of FP32 parameters plus a 32-byte header and SHA-256 trailer. The manifest also documents scales, role and output order. The app never invokes the trainer. The desktop starter ran separately and its 1,920 Java vector decisions agreed. None of its fitted models or scripted rows enter this bundle.

## What each decision can see

`City.decide` and `City.motor` fill the same `Observation` used for inference, teaching and host playback. The index selects a model outside the input. Measurements are clipped relative to their own scale, followed by 19 measured bits and a one-hot role. Vehicle-only derived features are a speed-compensated steering angle from lookahead and wheelbase, scaled speed error, and a requested halt. An occupied vehicle observes a scalar target set by the driver and route planner. The steering rack, contact solver and surface response remain Game 42 physics. Input masks distinguish missing and measured zero even where a fitted coefficient happens to be zero.

The model is stateless. Every decision reads the observer's current activity and local cues. Witness status expires after six seconds. Assignment, local destination and correction receipt change immediately upon delivery. Case truth, verdicts, names, absolute coordinates, current player ID, future events, other people's memories and training metadata stay outside the vector. Local gap and destination are coarse geometric cues. They do not simulate line-of-sight through windows or give people conversational reasoning.

Each model occupies 1,275 floats in stable index order, residents 0–63 then vehicle IDs 0–23 at slots 64–87. The big-endian header contains magic SS43, schema 0x43010001 (including action order), count 88, width 47, hidden 20, outputs 15, parameter count 1,275 and generation. Each layer stores neurons in output order with bias followed by incoming weights. The hidden layer uses ReLU. Human outputs are logits. Vehicle outputs 0–2 request steering, gas and brake, clipped by `Controls`. Remaining vehicle rows are zero padding skipped at runtime. The loader checks shape, generation, exact length, digest and finite bounded weights. A checksum detects corruption. It does not authenticate an untrusted producer.

## Training and traces

* `Experience.java` records production decision inputs and raw outputs. The teacher only sees these inputs. First fit uses 153,996 records. Each resident receives 840 targeted short drills in seeded reset cities (10,000–10,839) for rare roles, gaps, assignments, witnessing, seating and requests. These drills set starting conditions and sample one real decision. They do not establish closed-loop performance.
* Each car also runs eight six-second starts on city survey lines using `City.sense`, `City.motor` and `Car.step`, varying orientation, speed target and stop. Other vehicles in this exercise are stationary obstacles. Road trial IDs are 11,000 + 24 × route trial + car ID, with one sequential route RNG seeded at 11,000. Full population plays five 25-second trips seeded 12,000–12,004.
* Re-run roads and traffic under the first learned generation with seeds offset by 10,000. The restricted teacher labels these 99,921 additional student-visited states, including mistakes. Refit each model using only that observer's rows from both passes. No human demonstrations were used.
* `fit.cpp` uses identical initialization and shuffle seed 617158 per person, 1,200 mini-batches of 32 and Adam updates. Role-specific input selection removes distracting channels for the officers and desk. Vehicle models learn separate steering and longitudinal piecewise linear responses. The ReLU knots include the car's observed 75th-percentile error magnitudes. A regularized least-squares solve fits the bounded teacher controls. The pooled comparison fits one human model with officers and desk oversampled and one pooled car model. The teacher's timing and habit thresholds are common across residents. Learned differences arise from their own examples. This is supervised imitation, with no claim that the learned variation is always desirable.
* Files `train.bin` and `student.bin` contain 340-byte big-endian records. Five int32s give trial, observer, tick, elapsed ticks and reason (0 ongoing, 1 single-decision drill, 2 last control of road exercise). Then two floats give displacement since prior observation and current walking pace or car impact, followed by int32 workflow stage. The remaining floats contain 47 inputs, 15 teacher values and 15 observed outputs. The last record of each observer's timed city trial ends at the 1,500-tick horizon. Only inputs and teacher values enter fitting. The metadata and scores are diagnostic.
* Optional `python3 -u trainer/train.py --lan --evaluate` compares the identical final fit with two explicitly configured hosts. A single native CPU worker on llm-49 fits slots 0–43 and one on llm-60 fits 44–87. Both hosts had g++ and lacked Python NumPy. Synthetic numeric rows and trainer source go over strict host-key SSH into temporary directories. The host compares returned bytes to the local result before combining cohorts. A second run simulates a disconnected first worker and retries that cohort locally. No local play lesson is accepted with this option. [Evidence](evidence.txt) times only the final fit including process startup and worker transfer, excluding common simulation and local compilation. Timing is a single sample.

## What the host measured

All rows below use the same held-out seeds 73,001–73,030, 70 simulated seconds per seed at 60 Hz, with all decisions autonomous. The designated passenger rides car 5 and sometimes requests a stop. Alternate seeds also start the courier driving. Full results by role, including action age and incorrect interruptions, are in [evidence.txt](evidence.txt).

| Controller | Reported / assigned / acknowledged | Corrected | Arrived and published | Impact events/km | Stuck car seconds | Missed foot destinations |
| --- | --- | --- | --- | --- | --- | --- |
| Individual, scheduled | 30 / 30 / 30 | 28 | 28 | 0.65 | 69.92 | 341 / 1,140 |
| Individual, all active | 30 / 30 / 30 | 28 | 28 | 0.62 | 70.08 | 345 / 1,140 |
| Pooled | 30 / 30 / 30 | 30 | 30 | 0.57 | 71.30 | 340 / 1,140 |
| Scripted teacher | 30 / 30 / 30 | 25 | 25 | 0.71 | 68.43 | 340 / 1,140 |
| One resident lesson | 30 / 30 / 30 | 29 | 29 | 0.65 | 69.95 | 340 / 1,140 |

Impact events use City’s per-vehicle threshold and cooldown, so both cars can contribute to one collision. Kilometers sum occupied vehicle travel. Stuck time sums car ticks below 0.25 m/s with target above 2 m/s. Reversals count successive signed steering products below −0.09. Interventions count backup or brake changes above 0.2 at motor decisions. Smoothness is mean absolute speed change per second. A missed foot destination means no outward-leg completion by the horizon among people 25–63 excluding the passenger. The 341 misses and two open cases are real limitations. Traffic and geometry still impede some routes. Repeated arrivals at a plausible yet wrong site are possible without a second statement.

| Role, scheduled | Decisions | Disagreed with teacher | Action age p95 / max ticks |
| --- | ---: | ---: | ---: |
| Walker | 369,506 | 5,191 | 34 / 39 |
| Driver | 199,835 | 780 | 30 / 39 |
| Vehicle | 830,091 | 0.00106 mean absolute output error | 3 / 11 |
| Officer | 25,260 | 14 | 9 / 9 |
| Dispatcher | 12,630 | 0 | 9 / 9 |
| Passenger | 9,811 | 0 | 32 / 39 |

The role matrix measures imitation agreement on visited states. Passenger ride completion, subjective comfort and campaign playability need separate gameplay evaluation. Scheduler age includes distant residents and doorway transitions. `build/policies/cadence.csv` lists per-observer decisions each second. [Activity](activity.csv) is a separate moving-observer test with courier driving on seed 73,001. It counts actors with at least one decision, and moving people and vehicles at each second boundary. Empty cars do not run inference. Near uses the production active classification, including incident participants. Among 39 vehicle range changes the largest single simulation step was 0.149 m. The same seven distinct receipt contents reached participants in both schedules. This does not establish equal delivery ticks for every case.

[Worst replay](worst-city.csv.gz) contains the scheduled vehicle and decision trace every 30 ticks for seed 73,021. The evaluation also keeps the terminal checkpoint in `build/policies/worst-city.save`. It ranks each run by unfinished workflow stages, impacts and stalled seconds. To replay the seed with all actions recomputed use `Evaluate.scene(73024)` and step 4,200 times, or repeat the command above and compare the generated CSV.

`PolicyProof` checks 1,408 independent Python/Java vectors, masked zero, hidden-state isolation, swapped officers, model rejection and a complete rollback. The delayed-correction experiment runs parallel copies of the same responding officer. A 900-tick delivery delay produces a maximum separation of 49.96 m by the city's deck-weighted metric. The comparison repeats after swapping officer weights. The driver test deliberately selects two contrasting decisions at 4.5 m clearance, then exchanges weights on the same held-out coast road. Driver 25's one-second speed changes from 2.468 to 1.781 m/s with driver 36's weights. Changing only the car policy yields 2.466 m/s. Changing to the physical van yields 2.329 m/s. These are causal probes of one situation. None of the host timings qualify display performance or human play on a phone.

## Optional lesson between shifts

Select a resident in Street Replay who has made autonomous decisions. In Field Guide tap **Export** for that name. The APK writes at most 32 recent local observations to private `files/lesson.tsv`. For a debug installation on an authorized phone, run the following from the game directory. Use the package ending in `.tour` only for the isolated tour.

```sh
pkg=com.ksu.phonegames.secondshift
adb exec-out run-as "$pkg" cat files/lesson.tsv > lesson.tsv
python3 trainer/train.py --lesson lesson.tsv
```

The host checks the export and uses the restricted teacher to relabel the logged observations. It adds each example eight times to the selected resident's own original training set, refits that individual, and compares both generations on the same 30 seeds. Use `--parent /path/to/installed.nn` when starting from a later generation and keep a copy of the parent outside `build/policies`. Other actors' weights remain unchanged. For the included demonstration the host exported 32 decisions from resident 49, seed 66,666. Its lesson raised publication count by one and increased walker disagreements. Review the comparison before adopting a lesson.

```sh
adb shell -T run-as "$pkg" sh -c "'cat > files/update.nn'" < build/policies/update.nn
```

Select **Apply update** in Field Guide, then advance to the next shift. **Roll back** at another shift boundary restores the preceding bank. The transfer carries the complete 448,864-byte verified image so a failed patch cannot modify an active array in place. Policy installation is separate from personal history. The store keeps the prior generation and can recover from a committed SQLite checkpoint. Host tests cover the file transaction and interrupted-install recovery. The separate [phone exercise](../evidence/phone/lesson.txt) exported 32 decisions for officer 1, transferred generation 2 and restored generation 1. Both versions published 28 of 30 cases.

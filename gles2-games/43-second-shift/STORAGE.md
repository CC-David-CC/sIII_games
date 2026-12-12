# Second Shift local records

The sources reviewed were [Police Dispatch at b1dcbaa63414](https://github.com/CC-David-CC/police-dispatch/tree/b1dcbaa634143ad9c3f150233d000dfd10018a387e3d73ce230210753a8bbbd8) (README, schema, dispatch.py, training.py and rehearsal/qualify.py) and [Police Records at 92a91d47c5aa](https://github.com/CC-David-CC/police-records/tree/92a91d47c5aaa6ea6be41f78fbee485553ee2bc8d525a601d675bd325ea0d758) (README, schema and records.py). The supplied starter city.sql informed the constraints. Game migrations create their own schema. They never open the demo database or contact WebOS.

## Mapping

| Original | Android implementation | Checks in tests/ledger.py |
| --- | --- | --- |
| Exercise, seat and unit | Save-local IDs, persistent person and vehicle rosters, separate duty and occupancy tables. Unit 1 and 2 are independent of their cars. One save spans every shift. | callbacks, service, process_death |
| Source, source_detail, call, caller | A submitted SOURCE carries speaker, logging desk, location and tick. Call ID also identifies the source. Same intake retry returns without inserting. Each CALLER has its own event, even a callback from the same speaker. CORRECT leaves the original unchanged. | callbacks, simulator |
| Event and assignment | Only a desk can assign or close. Desk or the unit's officer can acknowledge, arrive or clear. Early clear is legal. A partial unique index excludes cleared assignments. Other units can assist and every active unit must clear before closure. | contention, simulator |
| Report, revision | Report ID equals its call ID, negative IDs are independent walk-ins. Revision subject is the expected current version. Only the owner edits and resubmits, only a reviewer returns or approves. | records, simulator |
| Party, property | Independent events on an editable draft. Subject identifies a person or vehicle, −1 leaves the description unresolved. | records |
| Release | A clerk supplies a public extract against the current approval or supplement. The bulletin view joins the exact release, excluding internal narrative. | records, simulator |
| Personal experience and receipts | Actor means recipient on RECEIPT. Sender, message text and incident link to the most recent matching earlier message, ordered by sequence. A correction leaves personal history intact. | callbacks, simulator |
| Garage | Booking links worker, car, garage, 75-credit quote and completion appointment 3,600 ticks ahead. A booked car cannot be occupied. Only a matching repair after the appointment releases it. | service |

Desk, officer, reviewer and clerk are fictional app roles. Authentication, access codes, enrollment, live accounts, attachments, photos, files, real addresses, network polling and PostgreSQL functions stay outside the APK. The campaign creates linked reports with party and property entries. Independent walk-ins are exercised by the SQL suite.

## Write and recovery boundary

* The 60 Hz simulation owns motion. Ledger records meaningful changes. CityStore captures its outbox, seat maps, model generation and checksummed CitySnapshot together on the simulation thread. It sends immutable state to a single executor. Only the newest pending snapshot waits behind an active one, retaining intervening events. Street Replay samples and training traces stay outside the database.
* Android SQLiteOpenHelper enables foreign keys in onConfigure before transactions. A fresh installation runs app/src/main/assets/city/1.sql then 2.sql and 3.sql. Version 2 adds generation, service, receipt and bulletin support. Version 3 stores the validated active and optional previous network bytes together, written on first save and each policy change. These files separate statements with blank lines so triggers can contain semicolons. All values are bound. Sequence IDs come from the previous maximum inside the writer transaction, giving stable same-tick order. The event INSERT and its SQL triggers update related rows together. The transaction replaces occupancy and the single snapshot per save alongside the new events.
* Normal play requests checkpoints on outbox changes, stage and player-car changes, pause and at most 300 simulation ticks apart. Sudden termination recovers the last committed tick. Typical exposure is up to five seconds plus writer lag. A stalled or failing disk can extend this window. The UI displays a write error and the store retains the batch for retry on a later save. Durable time advances only after commit. Before replacing policy files the app flushes the old shift. The following shift and its policy pair commit together. On startup the committed SQLite bytes take precedence over a partially installed external pair. A version 2 save can still recover the matching legacy generation when available in that file. Training updates interrupted after external adoption but before the checkpoint may need retransferring.
* One slot is active by default. Android instrumentation uses a disposable filename. Motion does not append records per frame. Storage grows with meaningful history and service jobs. The UI can query pages of 64 events. Permanent event history has no automatic expiry.

## Reproduction

From 43-second-shift with JDK 17 and Python on Linux run

```sh
python3 tests/ledger.py
```

The simulator case compiles the production Java sources and runs 5,400 steps with the packaged network bundle, reloading with a fresh policy bank at tick 1,200. It feeds actual output into the same migration scripts. Other cases deliberately inject commands, race two SQLite connections, and kill a host child process at ten transaction boundaries. The process test covers the SQL snapshot, generation field and policy row. PolicyRecovery.java in the repository model suite separately checks legacy recovery, interrupted installation, rollback and malformed pairs.

Run platform tests on an authorized target with

```sh
./gradlew -PtourTest :app:installDebug :app:installDebugAndroidTest
adb shell am instrument -w -e class com.ksu.phonegames.game42.CityStoreTest \
  com.ksu.phonegames.secondshift.tour.test/android.test.InstrumentationTestRunner
adb logcat -d -s CityStoreTest:I
```

The four instrumentation cases exercise migration and partial indexes, a failed transaction plus reopen, simulated interruption after a real policy file swap, and 5,400 simulation ticks through the Android background writer. They use the isolated test-ledger.db only. The deliberate rejected close in testCheckpoint logs an expected error. These are model and storage checks, independent of touchscreen and frame pacing evidence.

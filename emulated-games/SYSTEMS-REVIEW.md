# Galaxy S III · 36 additional Astra apps

The development SPH-L710 ran Android 7.1.2 on ARMv7. The work started at revision 92f38ad with other local changes. These are private technical diagnostics only. These 36 apps have text test results. The [catalog](APPS.md) links to available GB/GBC screenshots. The source tree contains no cartridge payloads or Android packages. The build, private inputs, device logs, hashes and local reports are excluded from Git.

## Automated results

The 36 new ordinary installations opened in the foreground and each wrote its own nonempty resume file after leaving the app. The installed APKs of all 49 titles matched the local SHA-256 values and had 49 distinct Android user IDs. The earlier 13 ordinary saves were left alone. All 49 app source directories carry attribution and the local-use restriction.

All 36 isolated builds accepted the tested touchscreen combinations, saved and loaded a bookmark and restored after process termination. All produced changing video samples. Eleven first samples were silent. Follow-up checks on 19 games found sound in ten of those eleven. A longer run confirmed sound in Final Fantasy VI. That extra run coincided with package installation, so it is flagged separately in the table.

| System | Tested | Median opening speed relative to requested rate | Slowest opening |
| --- | ---: | ---: | --- |
| Game Boy Advance | 12 | 101.2% | Metroid Zero Mission 100.6% |
| Super Nintendo | 13 | 101.0% | Super Mario World 97.4% |
| NES | 11 | 97.3% | Castlevania 95.5% |

These figures compare the first three seconds of emulation in each control test with the requested core rate. Initial audio buffering and short timing windows can produce measured rates above 100%.

### Audio follow-up

An earlier Yoshi’s Island build dropped to 44.7 Hz during one three-second sample. In a separate clean run its AudioTrack counter reached 33. This game now has a 6,144-frame audio buffer and runs its emulation thread with Android display priority. The larger buffer can add audio latency. The same fresh-start input sequence produced the following results with package installation stopped.

| Game and build | Sampled duration | Mean emulation rate | Highest underrun count |
| --- | ---: | ---: | ---: |
| Yoshi’s Island before tuning | 39 s | 50.34 Hz | 33 |
| Yoshi’s Island after tuning | 39 s | 50.40 Hz | 0 |
| Final Fantasy VI | 36 s | 59.79 Hz | 1 |

The tuned Yoshi’s Island build also passed the bookmark and cold-start check. A separate six-second follow-up still logged one underrun in its first window. These short trials cannot establish sustained audio quality.

Android reported at least one underrun on seven SNES games, two NES games and one GBA game, including that supplemental run. An underrun indicates a possible audio gap. The local table reports the highest counter seen in a window for each app. Counters can reset when the app creates a new audio track.

## Scope

- GBA uses gpSP with built-in firmware. Each installation verifies the private cartridge and keeps its own battery image. NES uses FCEUmm with explicit PAL selection for nine European copies. SNES uses Snes9x 2005 Plus, including variable picture sizes. The source, exact title, engine revision and ROM hash are listed in each [app notice](SYSTEMS.md).
- Each package runs independently, requests no Android permissions and uses private storage with backup disabled. Touch input, game memory and bookmarks are isolated. An app update preserves its files. Clearing data or uninstalling removes them.
- The automated test variant receives Android UiAutomation touches. It records input masks, video dimensions, counts of changing sampled pixels, app emulation rate and Android audio counters. The ordinary app omits test logging. Both use the same engine, control code and save format.
- Host checks cover signed APK identity, one expected game and engine per package, notice consistency and the save envelope. The device checks cover combinations, a bookmark, a change of input, bookmark restoration, save CRCs and resume after force-stop. Duck Hunt tests absolute picture coordinates. A registered tap does not verify an in-game hit.
- Native PAL rates are around 50 Hz. Other titles request around 60 Hz. The reported speed sample is three seconds near launch. It includes initialization and scheduling delays. The audio figures are Android AudioTrack counters. There was no measurement of unique screen presentations, end-to-end audio latency or subjective sound quality.

## Findings during testing

The first version of the test expected a files directory before an app’s first launch. That is now optional. Larger GBA cartridges needed a longer wait to leave a complete sampling window. Two large bookmark transfers initially failed validation. Three fresh reads of each matched the device hashes and CRCs. The repeat check verifies the transfer against the device hash before interpreting a save. It still rejects a damaged save.

An experimental audio buffer size was not divisible by the stereo frame size at 32,040 Hz. It was corrected and the SNES group returned to 4,096 audio frames per buffer. Yoshi’s Island has the separate buffer adjustment above. Earlier test builds are excluded from the final per-app results. Short tests cannot establish sustained gameplay, every level, every in-game save or the behavior of each real-time clock across a date change. No human play or game completion is claimed.

## Reproduction

Use [the build and device procedures](tests/README.md). The local file `build/ports/SIII-cartridges.csv` contains the ordinary and test APK digests, UID, timing, sound observations and input profile for each new title. The local table `build/astra/SIII-compatibility.html` separates Android evidence from unpaced core timings. It covers 87 pack entries including 47 installed games. The two separately supplied cartridges are outside that inventory. No game data or phone captures are embedded in either report.

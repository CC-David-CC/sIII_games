# Galaxy S III cartridge comparison

This is a private Astra hardware test. See [the restrictions](ASTRA.txt). The report covers the four new input files. The two older cartridge apps have separate package and preservation checks in [the review](../REVIEW.md).

## Reproduce on the development phone

From emulated-games use the [Android build environment](../README.md) plus adb and curl. Keep the original four files in phoneGames. The inventory verifies their source hashes, excludes an unrelated save, checks ambiguous cartridge headers and deduplicates by SHA-256. No ROM download is part of the test. The bootstrap accepts only Android ARMv7 engines matching [cores.sha256](cores.sha256). If the upstream [Libretro Android builds](https://buildbot.libretro.com/nightly/android/latest/armeabi-v7a/) rotate, use the matching cached libraries in build/probes. Gambatte builds from the pinned source.

```sh
export ANDROID_SERIAL=751ddf46
python3 benchmark/suite.py
# To regenerate the report from existing results without connecting the phone
python3 benchmark/report.py
```

The suite uses the owner's development SPH-L710. It runs one engine process at a time from a private temporary directory. It installs no applications and removes the device workspace on exit. The ordinary packages and their save directories stay separate. A disconnected device can interrupt cleanup. The exact temporary path is printed at startup.

## Evidence and interpretation

- [Inventory](../build/probes/inventory.json) records paths, matching copies, source links and digests. [scan.jsonl](../build/probes/scan.jsonl) contains the 87 original runs. Each process sends a fixed sequence of button inputs. An unpaced run measures how quickly the core can compute the opening. Software cores start with 360 warmup updates and measure 900, copying the supplied pixels and sampling video and stereo audio. A graphics callback or a changing hash cannot validate the whole scene.
- Mupen64Plus-Next renders via GLES 2 with a requested 320 × 240 viewport on an EGL pbuffer. The probe synchronizes every 30 updates and samples 32 × 32 center pixels every 60. Runs warm up for 180 and measure 480 updates with a 50-second limit. These PAL copies request 50 updates/s. Unique animation frames can differ from the core's update rate.
- [PAL reruns](../build/probes/pal.jsonl) override the initial 60 Hz detection for nine European NES images. The [extended sound test](../build/probes/repeat.jsonl) warms up for 600 calls and measures 2,400 for Wonder Boy III. The report uses these reruns for the corresponding rows.
- [N64 comparisons](../build/probes/fast.jsonl) request disabled framebuffer emulation. Resident Evil 2 also receives a later sample of 720 calls after 600 warmup updates, so its two results cannot isolate a single setting. [Engine comparisons](../build/probes/alternate.jsonl) use Snes9x 2010 and mGBA on the same opening workload as Snes9x 2005 Plus and gpSP. These supplemental data do not replace primary timings.
- Divide measured updates per second by the rate requested by the core to obtain the speed ratio. At 1× the workload alone fills the time budget. The automated classification flags low average speed, missing video or sampled sound, a slow 95th percentile, unusual controls or display mode and unfinished probes. A sample peak of zero only establishes silence at sampled positions. Unpaced timings exclude Android composition, speaker playback, controls on screen and persistence.
- [App checks](../tests/README.md) exercise separate Android test packages. Installed and touch flags come from local device evidence. The short normal speed sample comes from the reopened test app with AudioTrack running. No new report implies a fresh intervention on the phone unless those tests were rerun.
- [Search the results](../build/astra/SIII-compatibility.html) or [open the CSV](../build/astra/SIII-compatibility.csv). Age bands are rough estimates for reading, navigation and timing. They do not certify content suitability or grant permission to play these test copies. No subjective playability, completion, sustained temperature or display pacing assessment was made.

## Diagnostics for uncertain results

[Additional Sega inputs](../build/probes/action.jsonl) repeated the longer sample with timed action buttons instead of Start. [Longer N64 sessions](../build/probes/extended.jsonl) measured the next 1,500 updates after a 660-update warmup. The terminal frames were at Super Mario 64 file selection and Mario Kart 64 character selection. [A separate Mario Kart input sequence](../build/probes/grid.jsonl) pressed Start, accepted defaults and held acceleration. It warmed up for 1,750 calls and measured 1,350 with an 85-second limit.

[Matched surface probes](../build/probes/matched.jsonl) repeated three samples using a 320 × 240 pbuffer in place of the 640 × 480 pbuffer. The core still requested 320 × 240. A terminal readback after the timed interval permits visual comparison in build/probes. Earlier samples taken before the readback was added have timing data only. The lower edge defects in the captures persisted in this comparison. The cause is unresolved. These buffers are internal evidence and cannot establish what an Android frontend would present.

After the device checks, run `python3 tests/check_report.py` from emulated-games to validate the local report, probe coverage and package evidence.

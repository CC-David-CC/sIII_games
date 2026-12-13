# Astra · Galaxy S III results

See [the three-system review](SYSTEMS-REVIEW.md) for the later GBA, SNES and NES installations. The initial review below records the earlier 13-app baseline and the independent 87-cartridge speed scan. Its installation counts and links describe that earlier pass.

## Initial GB/GBC pass

Private automated diagnostics on the owner's SPH-L710, Android 7.1.2, 720 × 1280, ARMv7, Adreno 225, GLES 2.0. The working tree started at 92f38ad. This initial pass covered eleven new GB/GBC apps and two earlier ones. The S III age folders now include all [49 test apps](APPS.md). The 51-game handoff archive stays separate. No copy is authorized for sale, distribution or recreation. Others must legally own the ROM and have permission to use their copy.

[Filter all 87 new inputs](build/astra/SIII-compatibility.html) · [CSV including hashes and timing](build/astra/SIII-compatibility.csv) · [Reproduce the benchmarks](benchmark/README.md)

## Application evidence

| Check | Result |
| --- | --- |
| Host tests | [Passed](build/astra/regular.log) for the three save formats, wrong game, wrong slot, corruption, truncation and trailing bytes. |
| Package integrity | [All 13 installed SHA-256 matches and distinct UIDs](build/astra/on-phone.txt). Each APK contains one verified cartridge, the source-built Gambatte core, its license and one source and ownership notice. No Android permissions requested. |
| Prior saves | The four files from Yellow and Sour Crystal match [before](build/astra/pre-update.txt) and [after](build/astra/post-update.txt) the in-place upgrades. Neither game received gameplay inputs in this pass. |
| Source notice | All 13 checked against both the variant and private input directory. [Kirby device capture](build/astra/kirby-terms.png) shows Pause → Source & terms. |
| Automated touch | [11/11 passed](build/astra/tours.log) in isolated variants, including simultaneous direction and action, the Mario run chord, pause, bookmark creation, restore request, save-file CRCs and resume after a force-stop. No test requires access to an ordinary save. |
| Ordinary launch | [11/11 passed](build/astra/smoke.log) on launch, foreground focus, background and private resume file creation. The nine battery-backed cartridges wrote RAM files. Kirby and Super Mario Land use resume files and bookmarks. [Only ordinary variants remain](build/astra/packages.txt). |
| Short audio and speed check | Across the eleven reopened test apps, the five-second samples averaged 59.8 emulated frames/s, ranging from 59.0 to 60.3. All eleven reported nonzero audio and zero AudioTrack underruns in that sample. The per-title logs and four captures per app are in build/astra. |
| Scope | [After input](build/astra/frames-game.html) and [cold restart](build/astra/frames-cold.html) show Kirby, Metroid II and three Mario titles in game scenes, including a paused World 1-1. Red and Blue reached introductory dialogue. All three Zelda titles and Mystic Quest reached name entry. These checks cannot verify a full game, touch comfort, fun, every in-game save or unique displayed frames. Link cable support is absent. |

[The earlier two-app review](build/proof/previous-review.md) records previous clock, battery and restoration tests. The old hashes in that review are historical. Current package hashes are in the device evidence above.

## Other systems

All 76 non-N64 tests exceeded their requested update rate on average. Only the eleven handheld apps above ran in the Android frontend. The other 65 are unpaced core tests. The biggest unknown is whether later levels and full touchscreen controls remain usable. The [inventory](build/probes/inventory.json) has no PlayStation disc. Resident Evil 2 in the PS1 folder has an N64 header.

- GBA is the strongest next platform to test in an app. All twelve gpSP openings exceeded 5× real time. Even Advance Wars measured 5.42×. An independent mGBA comparison also cleared real time for Advance Wars, Mario Kart and Metroid Fusion.
- SNES averaged at least 2.23×. Yoshi's Island had a 21.1 ms 95th percentile against a 19.9 ms budget, with a similar miss on Snes9x 2010. Racing with a full grid and later effects-heavy levels still need testing.
- The European NES samples benefit from an explicit PAL setting for correct timing. Duck Hunt needs touch pointing. Super Street Fighter II on Mega Drive needs a workable six-button layout.
- The Game Gear Castle of Illusion file returned 256 × 192 instead of the 160 × 144 seen on the other six. Wonder Boy III generated changing video but no nonzero sampled audio, even with longer and alternate inputs. Neither observation proves that the source file is broken.

## N64 remains experimental

The normal GLES 2 run missed the 50 Hz target on nine of eleven games. Super Smash Bros. timed out at 50 seconds. Resident Evil 2 cleared the target in a silent opening. In the [lighter configuration](build/probes/fast.jsonl) all eleven averaged above the requested rate with framebuffer emulation disabled. Every sample still contained a gap above 100 ms. Both Zelda openings had gaps above one second. Several [offscreen captures](build/astra/gpu.png) showed a damaged lower edge or displaced text. [Matching the surface size](build/astra/final-gpu.png) did not clear the observed problems. The probe cannot attribute them to the final Android presentation.

The [Mario Kart 64 race test](build/probes/grid.jsonl) reached lap one. The last frame shows eighth place against a barrier at about 26 seconds. With 1,350 calls timed, the average was 95.1 updates/s, p95 was 25.7 ms and the worst call took 184.1 ms. No complete race or Android touch controls were verified. Super Mario 64 reached file selection in the longer sample. Its timing cannot establish platforming speed.

The combined review covers 122 probe attempts. The compatibility report separates 11 installed Astra apps, 60 promising core-only tests, five requiring specific checks and eleven N64 experiments. No result proves a permanent hardware exclusion. The temporary probe, its on-device cartridges and the disposable Android test variants were removed after testing.

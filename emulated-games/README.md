# Astra · private cartridge diagnostics

These randomly selected ROMs extend technical tests after Astra passed the owner's previous tests. The owner reports purchasing the games legitimately. Installation is limited to the owner's development Samsung Galaxy S III SPH-L710. No sale, redistribution or recreational use. Others must legally own the ROM and have permission to use their copy. Nothing in these files grants rights to the games.

The project builds 49 independent test applications in two groups. The first group contains 13 GB/GBC titles. The second adds 12 GBA, 13 SNES and 11 NES titles. Each has its own Android UID, files, controller, icon and verified ROM. An existing application is updated in place with the same signing key. No app needs a network, external storage, another emulator or a launcher service. The five age folders on the development S III include shortcuts to all 49 apps alongside the 51 originals. A repeated shortcut opens the same app and save. Only the originals belong in the separate tester archive.

Each app has a source notice in its Android source directory and its private input folder. The APK includes the same notice, accessible from Pause → Source & terms. The first two inputs came directly from the owner. The handheld archive matches the [Nano ROM Pack](https://archive.org/details/nano-rom-pack_202506). Deluxe matches [the separate GBC listing](https://archive.org/download/super-mario-bros.-deluxe-usa-europe).

## Source checkout

[Browse all 49 apps](APPS.md) by system, age folder and available phone screenshot. Each app directory marks its ROM as missing from Git and links to its attribution. Android and native integration code is shared. The original commercial game code and data are absent. Build inputs stay in the ignored `originals/` directory.

## GB and Game Boy Color

| Test | Android package | Notice | Input folder | Test controls |
| --- | --- | --- | --- | --- |
| Pokémon Yellow | `com.ksu.cartridge.yellow` | [Astra](app/src/yellow/ASTRA.txt) | `originals/yellow/` | Four-way pad |
| Sour Crystal | `com.ksu.cartridge.crystal` | [Astra](app/src/crystal/ASTRA.txt) | `originals/sour-crystal/` | Four-way pad |
| Kirby’s Dream Land | `com.ksu.cartridge.kirby` | [Astra](app/src/kirby/ASTRA.txt) | `originals/kirby/` | Eight-way pad · no battery RAM |
| Zelda · Awakening DX | `com.ksu.cartridge.awakening` | [Astra](app/src/awakening/ASTRA.txt) | `originals/awakening/` | Eight-way pad + save chord |
| Pokémon Blue | `com.ksu.cartridge.blue` | [Astra](app/src/blue/ASTRA.txt) | `originals/blue/` | Four-way pad |
| Pokémon Red | `com.ksu.cartridge.red` | [Astra](app/src/red/ASTRA.txt) | `originals/red/` | Four-way pad |
| Mario Land 2 | `com.ksu.cartridge.land2` | [Astra](app/src/land2/ASTRA.txt) | `originals/land2/` | Eight-way pad + run assist |
| Super Mario Land | `com.ksu.cartridge.land` | [Astra](app/src/land/ASTRA.txt) | `originals/land/` | Eight-way pad + run assist · no battery RAM |
| Mystic Quest | `com.ksu.cartridge.mystic` | [Astra](app/src/mystic/ASTRA.txt) | `originals/mystic/` | Eight-way pad |
| Metroid II | `com.ksu.cartridge.metroid` | [Astra](app/src/metroid/ASTRA.txt) | `originals/metroid/` | Eight-way pad |
| Zelda · Oracle of Ages | `com.ksu.cartridge.ages` | [Astra](app/src/ages/ASTRA.txt) | `originals/ages/` | Eight-way pad |
| Zelda · Oracle of Seasons | `com.ksu.cartridge.seasons` | [Astra](app/src/seasons/ASTRA.txt) | `originals/seasons/` | Eight-way pad |
| Mario Bros. Deluxe | `com.ksu.cartridge.deluxe` | [Astra](app/src/deluxe/ASTRA.txt) | `originals/deluxe/` | Eight-way pad + run assist |

## Game Boy Advance, Super Nintendo and NES

The [36-title catalog](systems.tsv) gives each app a stable package suffix, target system, title, SHA-256, accent, input profile, region and original archive entry. For example, `ruby` uses package `com.ksu.cartridge.ruby` and [this notice](app/src/ruby/ASTRA.txt). [The full listing](SYSTEMS.md) links every notice. Only the owner's local files supply the game data.

- The NES pad has A, B, Start and Select. The three Mario platformers offer a run toggle. Duck Hunt uses the picture as an absolute touchscreen input on port two. The nine European NES titles explicitly select PAL timing.
- The SNES pad includes a four-button diamond, L and R. Compatible platformers can hold Y while moving. Secret of Mana is the French version. The display accepts changing dimensions, including 512-pixel output.
- GBA uses a 3:2 picture, L and R and two action buttons. The two Pokémon versions have separate save files. The GBA engine uses built-in firmware and the system clock. It reads a verified private cartridge file to avoid allocating the entire ROM on the Java heap.
- All three use the loaded core’s requested update rate. Automatic snapshots and bookmarks also carry an explicit copy of exposed cartridge memory. They are private to one installation. Uninstalling an ordinary app removes its saves.

## Storage and inputs

The original archives remain in phoneGames. The private ROM folders contain byte-identical copies with their SHA-256 pinned in cartridges.tsv or systems.tsv. The supplied Link’s Awakening save stays in the ZIP. Builds check cartridge checksums and package one game. Git ignores private inputs, compiled APKs, saves and raw screen captures. The selected documentation images in `gallery/` are checked separately. They are excluded from the original arcade handoff.

On pause or after about 15 seconds of active emulation, the app writes a checked resume snapshot and any updated battery RAM. Each file has its own atomic write. Sudden termination can lose the latest interval. Manual bookmarks restore the older machine state, including its older battery data. Restart reinitializes the processor and preserves available battery data and the real-time clock. For cartridges without battery RAM only the resume snapshot and manual bookmark persist. Clearing application data or uninstalling removes local progress.

Run assist sends B while holding a horizontal direction. The Awakening DX save shortcut sends A + B + Select + Start. Pause releases all controls. Technical speed tests use the separate unpaced probe in [benchmark](benchmark/README.md). The apps pace the emulator at the rate requested by each system.

## Build locally

Use Linux with JDK 17, Git, make, Python 3, Android platform 36, Build Tools 35.0.0 and NDK r27d. Set ANDROID_NDK_HOME if the NDK is outside the SDK. A project-local NDK in build/android-ndk-r27d is also supported. The Gradle wrapper and the native build fetch dependencies on first use. Device tests run offline.

```sh
cd phoneGames/emulated-games
export ANDROID_HOME="$HOME/Android/Sdk"
./build.sh
# Only with the authorized development phone connected
ANDROID_SERIAL=751ddf46 ./build.sh --install
```

For the other three systems use the same environment and the following commands. The archive stays at the root of phoneGames. The build also accepts individual matching copies in the corresponding private originals folders.

```sh
./build-systems.sh
ANDROID_SERIAL=751ddf46 ./build-systems.sh --install
python3 tests/source_only.py
```

The first helper runs host save tests, assembles all thirteen GB/GBC debug APKs and checks their signatures, package names, assets, native methods and permissions. Installation also compares the installed APK hashes and checks for separate Android UIDs. See [device tests](tests/README.md).

The second builds 36 independent APKs locally under `build/ports/ordinary`. The native libraries use the same ARMv7 digests checked during profiling. They are cached in `build/probes`. A changed upstream library is rejected. The build will need the matching engine from the original cache if it is no longer available upstream.

## Repository boundary

Keep game bytes, raw captures, recordings, compiled packages, archives, native binaries, keys, saves and device logs local. Only the reviewed Galaxy S III PNGs listed in [the image manifest](gallery/reviewed.sha256) may accompany source, metadata, original vector icons, tests and documentation. The checks verify the exact filename and digest of each screenshot. The wrapper uses the arcade’s existing Gradle 8.13 wrapper JAR in a source-only checkout. The original arcade tester kit stays separate. Run `python3 tests/source_only.py` to inspect both indexed and addable files.

## Engine and license

The frontend and native integration are GPL-2.0-only. The unmodified [Gambatte libretro core](https://github.com/libretro/gambatte-libretro/tree/b14881d382d251c75dcf465ccc9e0f1e1bb39ca9) by Sindre Aamås and contributors is pinned in native/build.sh and compiled locally without networking. [GPL version 2](app/src/main/assets/GPL-2.0.txt) is included in each build. Third-party tools retain their own licenses. Game data and artwork belong to their respective owners. This project supplies no ROM downloads.

The additional private builds use [gpSP](https://github.com/libretro/gpsp/tree/5819380), [Snes9x 2005 Plus](https://github.com/libretro/snes9x2005/tree/a79dfe9) and [FCEUmm](https://github.com/libretro/libretro-fceumm/tree/fb919fb). Each engine retains its own license, including the Snes9x terms. The frontend license grants no rights to the engines or cartridge data.

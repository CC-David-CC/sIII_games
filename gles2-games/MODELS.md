# JVM model checks

Use Python 3.8 or newer and JDK 17 with `java` and `javac` on PATH. Run the full suite or select game numbers from the `gles2-games` directory.

```sh
python3 check_models.py
python3 check_models.py -v 06 15 31 33
```

Each game compiles separately in a temporary directory. The runner compiles its production Java files and the Java files directly under `tests/`. It runs every test file with a public static main method and enables assertions. The working directory is the game folder so tests can read bundled assets. Keep each test entry class in a matching filename.

The summary counts games and successful Java programs. Failed tests print their output and produce a nonzero final exit code. Add `-v` to see all output. These checks need no Android SDK or phone. Use `verify_tour.py` separately to test touchscreen controls and rendering on the S III.

## Games 41 and 42

Run `python3 check_models.py 41 42 -v` for both projects.

- [The Fourth Keeper](41-the-fourth-keeper/tests/README.md) checks the same recording with three different shutter outcomes, all twelve floors, seek and branch equivalence, saves and randomized attempts. The [replay guide](41-the-fourth-keeper/tests/ROOMS.md) explains how to trace a new room.
- [Game 42](42-game-42/tests/README.md) checks driving physics, road and bridge support, collisions, traffic, camera, scoring and ghosts. [Recorded controls](42-game-42/tests/DRIVER.md) exercise timed routes. The Android campaign uses those commands alongside menu taps.

## Game 43

Run `python3 check_models.py 43 -v`. The [campaign controller](43-second-shift/tests/Trip.java) drives the 12 shifts and checks collisions throughout. [StreetChecks](43-second-shift/tests/StreetChecks.java) isolates walker, car and deck boundaries. See the [test guide](43-second-shift/tests/README.md) for SQLite migrations, individual policy training, physical input and display pacing.

## Games 44–50

Use `python3 check_models.py 44 45 46 47 48 49 50 -v` for the seven additions. The production models cover shape matching, animal discovery, drawing and color recipes, sharing, vehicle trials, music loops and story choices. See each game's tests/README.md for touch coverage and the limits of the host tests.

## Game 51

Run `python3 check_models.py 51 -v` for the independent exact-cover solution counts, hints, edits, bounded history and save corruption checks. [Sudoku tests](51-sudoku/tests/README.md) also cover book generation and phone replay.

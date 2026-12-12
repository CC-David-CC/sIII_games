# JVM model checks

Use Python 3.8 or newer and JDK 17 with `java` and `javac` on PATH. Run the full suite or select game numbers from the `gles2-games` directory.

```sh
python3 check_models.py
python3 check_models.py -v 06 15 31 33
```

Each game compiles separately in a temporary directory. The runner compiles its production Java files and the Java files directly under `tests/`. It runs every test file with a public static main method and enables assertions. The working directory is the game folder so tests can read bundled assets. Keep each test entry class in a matching filename.

The summary counts games and successful Java programs. Failed tests print their output and produce a nonzero final exit code. Add `-v` to see all output. These checks need no Android SDK or phone. Use `verify_tour.py` separately to test touchscreen controls and rendering on the S III.

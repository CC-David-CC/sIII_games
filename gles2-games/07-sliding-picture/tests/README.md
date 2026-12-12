# Sliding Picture verification

Use JDK 17 from the game directory.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/sliding_picture/Tray.java tests/TrayTest.java
java -cp "$out" com.ksu.phonegames.sliding_picture.TrayTest
python3 ../verify_tour.py 07 --output /tmp/sliding-run
```

TrayTest enumerates the reachable positions by breadth-first search using legal slides from the solved state. It compares the resulting shortest distances to the shipped hint data, then checks every tour board, the introductory slide and 3,000 practice boards. Append `--generate` to the Java command to regenerate the packaged one-byte-per-permutation distance table.

GalleryTour uses fixed optimal paths without accessing game state. It touches the same screen cells as a player, tests a distant tile, holds preview, pauses, resumes, solves the gallery and requests a hint in numbered practice. The evidence folder has both initial trays and completed images. See [art details](ART.md) for image paths and prompt text.

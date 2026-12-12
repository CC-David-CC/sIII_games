# Shape Harbor checks

From `gles2-games`, run `python3 check_models.py 44 -v` and
`python3 verify_tour.py 44 --fresh --runs 2 --output "$(mktemp -d)"`.
From this game directory run `python3 tests/audio.py` to regenerate the six
WAV resources, then `./gradlew --offline :app:assembleDebug` for the ordinary app.

The host suite exercises 324 board loads and both correct and rejected joins.
The isolated tour uses Android touch events to visit all 18 puzzles. It reads
the same piece names exposed by the screen, tries one wrong socket, pauses,
drags and uses both tap orders. It captures each island and the completed map.

For a fresh 720 × 1280 handset tap (200, 1024) and (220, 528). Leave the roof
empty, background the game and recreate the process. Resume should show one
round window installed. Check a canceled drag, a second finger and toggling
effects and music independently. Compare completing a board muted with doing
it by ear. Human play and device pacing need separate observations.

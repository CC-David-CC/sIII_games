# Hide and Peep checks

Run `python3 check_models.py 45 -v` and
`python3 verify_tour.py 45 --fresh --runs 2 --output "$(mktemp -d)"` from
`gles2-games`. To regenerate the 12 voices, music and two effects run
`python3 tests/audio.py` from the game directory. Build the ordinary APK with
`./gradlew --offline :app:assembleDebug` there.

The host exercises 3,000 stage loads, all calls, mistakes, repeated taps,
partial duets and restarts. The isolated touch tour presses the eye, reads the
visible portrait descriptions and taps the matching animal. It deliberately
chooses a wrong friend and checks that progress remains. It completes the last
nine pages muted. The tour verifies interaction and cannot judge sound quality.

On a fresh 720 × 1280 installation tap (180, 472) then (540, 848). Background
the game. After process replacement expect a pause menu and the same two animals
on resume. Also interrupt a duet after answering the first call. Replay should
cue the second voice. Test tapping a revealed friend, releasing a touch outside
its original hiding place, independent effects and music, and replaying a page.

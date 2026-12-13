# Beat Lanes checks

With JDK 17, run in the game directory.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/beat_lanes/Chart.java tests/ChartTest.java
java -cp "$out" com.ksu.phonegames.beat_lanes.ChartTest
python3 ../verify_tour.py 17 --output /tmp/beat-run
```

The Java suite probes the boundaries of the lesson window, queued input, wrong lanes, extra taps, an empty run in every stage, signed timing offsets and 12,000 runs with up to 120 ms of jitter. It checks note registration separately from the 70% grade requirement.

The touch tour uses a memorized score, like playing sheet music. It synchronizes to the visible count-in via accessibility. It sends DOWN and UP at the bottom pads and uses two simultaneous pointers for the linked notes. It has no access to the live playback head, scoring or future notes. The tests include all eight normal tracks, a silent player on the finale, a lesson with two intentional misses and pause before the final note, a slow two-thumb rehearsal, and a timing check. Practice results do not advance the tour.

Listening with the actual speaker and testing comfort with different thumb reaches still require a person. Touch automation can check recognition of chords and timing drift, but cannot measure how the drums sound or how comfortable the patterns feel.

The follow-up suite checks all 361 signed millisecond settings from −180 through +180 against the displayed beat, both lanes of a missed chord, and a failed track with every note hit 100 ms late. Learn starts on track one even after selecting Night train. The tour checks this path, calibrates with taps roughly 100 ms after the sound schedule, plays First steps against the shifted count-in and resets timing.

Sync uses four lead-in clicks, then ten taps with no moving notes. Its median measures the combined delay between the playback head and the player's usual response to a sound. It cannot isolate speaker latency. The music continues on the original clock. Falling notes, rings, count-in and scoring share the same signed shift. Players following the picture can therefore still hit the visible line. Press Reset timing during or after Sync to return to zero.

The lesson also inspects the transition to its recap. On the first draw
after the lesson finishes, the recap must already have been drawn in the
preceding frame. Waiting for a settled screenshot would miss a blank frame.
The mixed performance test keeps the full press-to-result intervals and
also measures animated sections using test-only screen state timestamps.

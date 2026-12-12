# 26 · Pocket Pinball

## Baseline and plan

Read GOALS, REVIEW, code and FIXLOG. In the S III baseline an automatic launch lit one bumper for 100 points. The gold ring showed well, but the table looked sparse and both flippers sit under natural thumb positions. The source gives an extra ball after the zero count, ignores a bumper entirely during its score cooldown, applies extra flipper impulse even during separation and keeps advancing within a tick after a win. The third table was tuned around exact scripted timings and its earlier goal counted after the win.

1. Preserve all three table themes, gold bonuses, first launch help and per-table bests. Give each a different return geometry. Add more boards if tests support meaningful choices. Keep traditional flipper taps, plus a magnetic catch when holding a raised bat. Let the player aim a visible trajectory before releasing a catch. Teach the catch, offer slower practice with unlimited relaunches and keep normal play to three balls.
2. Use one coordinate system for a bright arcade cabinet, metallic rails, bumper lamps, glass ball and pivoting padded bats. Reserve thumb space below the flippers, keep independent pointer IDs and clear input on interruption. Add tactile synth cues, music, records, pause, retry, table selection and saved state.
3. Fixed physics substeps, capped velocity, capsule contact and contact-latched scoring. Test fast rails, bumper cooldown, independent flippers, drains, terminal state, trajectories and feasible deliberate shots from both sides. Verify whole boards by ordinary device touches without outcome shortcuts.

## Changes and local evidence

Five cosmic tables have different rails, numbered lamps, chrome ball, neon side controls, a gold ring and independent records in the original preferences. A tap drives the moving flipper. Holding just one side lets the player catch and aim at a target. A brief slowdown gives time to set up a return. Unlit targets pay 100 points, repeats 25, the ring 500 and each spare ball 100 at completion. Practice uses slower unlimited balls and leaves records untouched. Optional synth music and six cues accompany catches, shots and drains.

The 240 Hz capsule simulation caps flight at 830 units per second. Score cooldown never removes solid contact and end states freeze immediately. An early randomized test exposed a path below the left return. Extending the rail and moving the drain below the tips fixed it. Both builds and all JVM checks passed. Five deliberate routes clear without a lost ball over 57 hold timings each. Tests cover 800 random flipper traces, independent fingers at the simulation level, max-speed rails, practice, restoration, gold shots, three drains and final-score freeze. Device measurements belong in the collection tracker. These tests do not establish human timing comfort or extended stability.

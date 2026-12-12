# 13 · One-Button Platformer

## Baseline and plan

Read GOALS.txt, REVIEW.txt, the 13 entry of FIXLOG.md and all app source. The earlier version already has a 120 Hz simulation, three distinct layouts, input buffering, edge grace and a forward-looking camera. On the S III, the runner walked off the opening edge 2.484 seconds in. A tap at 2.867 seconds was buffered too far into the fall to recover. The runner vanished beneath an otherwise empty scene and the course silently restarted. The previous timing evidence used state-setting intents. The center point alone defines support, ledge sides have no response, the finish checks X alone and buffer and grace timers survive a reset.

1. Retain the grounded single jump, 120 Hz world and edge forgiveness. Use a consistent foot span and solid ledge geometry. Detect side impacts and misses. Require reaching the finish platform. Make restart an explicit choice and discard stale input on interruptions.
2. Rebuild the opening gap, rising staircase and alternating courses. Add step-downs, launch flowers and a finale that links them. Give a long opening, a warning strip, visual tap cues, practice with slower time and checkpoints and optional airborne sun pickups. Preserve course records and a reason to repeat each run.
3. Draw a running scarf-wearing red panda, layered mountain scenery, floating islands, flower launchers and flags. Compose original audio. Test every crossing with delayed and varied taps in the production simulation and repeat with normal touchscreen presses on the Galaxy S III. Keep scripted evidence separate from player judgement.

## Rebuild and local checks

Mountain Mail now has six courses, from a single jump to a route combining climbs, walk-offs and automatic flowers. Striped launch zones turn gold. The runner has a 14-pixel boot span. A 120 Hz simulation runs at 70% speed in practice, where a fall offers the last safe ledge. A regular retry starts from the beginning. Each flag requires support on its own island. The map records suns on completed unassisted routes. Original red panda animation, layered scenery, launch, landing, pickup, fall and finish cues and a 16-second original loop replace the placeholder presentation.

Normal and tour builds passed locally. The JVM passed 5,142 full timing runs on all six courses, plus edge expiry, early input, airborne double-tap, retry and practice restoration tests. All suns were reachable on the nominal paths. The phone test uses a visible jump cue and ordinary touches. Human comfort, actual speaker balance and long thermal soak remain open.

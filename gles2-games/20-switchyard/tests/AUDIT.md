# Switchyard audit and plan

The S III baseline showed two offset levers, plain rectangular trains and a hexagon for the circle depot. The queue only listed words. Around the first switch lock, the first train went straight and a later tap set the switch right. The game reported rejections through logcat alone. The follow-up screenshot was corrupt. The December 9 record relied mostly on an autopilot which retries blocked taps. The source also accepts taps on a separate thread from train movement, skips the remaining trains for the frame of a delivery and does not check the entry segment for conflicts.

1. Retain the three schedules' destination orders, then add a turnout, a fourth destination and two shifts with mixed routes. Give players time to inspect and set routes before dispatch. Add slower practice, shift selection, repeatable best scores and an efficiency challenge.
2. Author the tracks as a graph shared by simulation and art. Model occupancy from spawn to depot. Reject late taps with a visible lock and sound. Use the same symbol on each train, depot and departure board, with directional arrows on the active rails and thumb controls below the track. Illustrate a mountain railway with illuminated stations, sleepers, steam and miniature locomotives. Write original sound cues and optional music.
3. Verify each schedule including practice, jittered tap timing, lock boundaries, entry, occupied track and wrong-depot outcomes with JVM tests. Use ordinary touchscreen events on the S III to run every shift, check lock rejection and exercise failures, pause, restart and practice.

## Rebuild and local verification

Five shifts use 3, 3, 4, 5 and 7 trains. Copper Spur adds a diamond destination and a third switch. Night Freight alternates both sides under sustained traffic. Trains, highlighted blocks, lock limits and the routes all use the same track graph. A 120 Hz simulation checks occupancy from entry to exit. Taps during crossing are rejected immediately. Separate practice runs at 60% speed. Normal personal bests count flips, with the minimum computed from each ordered set of branch decisions.

The illustrated railway has alpine scenery, smoking locomotives, lit station windows and matching destination markings. Six original effects include a lever, blocked switch, whistle and depot chime. Music and sound preferences persist separately.

Normal and isolated instrumentation builds passed. All 5,505 JVM runs reached every required depot using the minimum number of flips, including 1,000 regular and 100 slow runs per shift with independent timing errors of up to half a second in simulation time. Branch and entry collisions, a wrong depot, late switch rejection and release after passage passed separate checks. See the progress tracker for S III findings.

The first full phone run cleared every shift but slowed to roughly 25 FPS on the busier junctions. The renderer now prepares track and scenery bitmaps once per layout, clipping a second layer to show occupied blocks. Only trains, turnout indications and interface elements change each frame. Both layers together use about 4.25 MiB of bitmap pixels at S III resolution. This revision leaves the timetables and simulation unchanged.

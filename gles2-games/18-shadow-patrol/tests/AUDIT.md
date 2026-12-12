# 18 · Shadow Patrol

## Baseline and plan

Read GOALS.txt, REVIEW.txt, all source and the 18 entry in FIXLOG.md. The S III run accepted the tile above the courier and moved to (3,5). It also showed overlapping red guards, elongated tiles and a beam seemingly reaching behind a pillar. One pair of patrols shares a turning square. Occupying a guard’s exact position currently bypasses spotting. The post-alarm immunity window can allow movement through danger. Earlier evidence used intent drills and a built-in autopilot. The original room layouts and hints are useful.

1. Keep the first three maps and expand to six. Give patrols non-overlapping paths and one predictable step per action with a dedicated wait control. Use the same blocked cells for square tiles, light clipping and spotting. A tile must be safe both before and after the patrol step. Show upcoming danger, keep exits subject to the same checks and explain the exact reason for an alarm.
2. Give the courier a lantern, create hovering owl sentries and a nighttime palace, add optional seals, separate records, practice undo, sound cues and music. No stealth immunity, automatic player or debug level extras.
3. Search all rooms with patrol phase and seal state, replay shortest normal and seal paths, test alarms, wait, cover, turn order, walls and restoration. On the S III play from the entrance of every room through neighboring tile touches and waits. Distinguish scripted evidence from human tests.

## Changes and local evidence

Six gallery puzzles use one turn per move or wait, preview without advancing, a square grid, ray-clipped fans, matching danger markers, and separate alarms for walking into light and an owl moving onto a tile. The marked gate requires the same safe move as the rest of the floor. Optional seals and two personal bests per room give reasons to return. Practice can undo the last 256 actions including a capture. Animated owl sentries, a hooded lantern courier, carved stone cover and a moonlit palette accompany five synthesized cues and optional music.

Both debug builds passed. The JVM verifier found shortest exits in 12, 14, 12, 10, 8 and 20 moves and shortest seal escapes in 16, 19, 23, 12, 13 and 21. It covered all patrol phases, blocking, contact, legal and invalid movement, alarm freezes, practice history, restoration and all twelve paths. The device tour uses the same tile and button controls and includes all six seals. Device measurements belong in the collection tracker. Human enjoyment and sustained thermal stability remain unverified by the local checks.

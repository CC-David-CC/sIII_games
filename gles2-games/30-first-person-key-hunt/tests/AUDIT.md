# 30 · First-Person Key Hunt

## Baseline and plan

Read GOALS, REVIEW, the original app and FIXLOG. The S III shows an eye-level perspective, but the walk and turn sequence ended facing a featureless brown wall. Controls are invisible. A tiny gold box stands for a key, the door never opens on screen, and the rightward drag turns left. The renderer rebuilds and uploads the entire maze every frame. The earlier drill steers using internal coordinates.

1. Retain the three rooms and extend the campaign to six, each with an optional blue crystal on a detour, separate normal times and crystal records. Give learners a guided mode that offers a next-step cue. Keep a minimap and visible objective. Validate a key, optional detour, locked door and ordinary completion on every layout.
2. Keep analog walk and independent drag-to-look. Add visible thumb feedback, precise one-tile walking and quarter-turn buttons for tight doors. Use fixed-step circle-wall tests and line-of-sight-aware exit contact. Save on interruption. Provide restart, selection, audio settings and score screens.
3. Build eye-level 3D courtyards with colored stone courses, paving, doors and landmarks, a brass key with a recognizable bow and teeth, floating crystal, compass and soundscape. Upload static geometry once per map or context. Test both movement styles and simultaneous gestures, route feasibility and physical play with ordinary inputs.

## Changes and verification

Six 3D rooms include a courtyard, twin wings, a tower ring, a garden, an arch and a keep. The key and crystal hover over marked paving. Amber masonry, colored banners, pointed towers, a striped gate and its brass lock use depth-tested meshes. The gate rises on arrival with a key. Independent drag walking and turning share a 120 Hz collision model with visible step and turn controls. Guided practice offers shortest-route cues, and normal runs save separate time and crystal records. Footsteps, a blocked-door sound and collectible bells accompany optional music.

Both builds and JVM tests passed. The search exposed an inaccessible Moon Keep key in an early layout, fixed by opening a north passage. Routes now reach the locked door, crystal, key and return on every map. Circle clearance held for 360,000 randomized walk-and-turn ticks. Guided turns, restoration and normal routes passed. The device test covers an analog two-thumb gesture and uses step buttons for the full routes. Human navigation feedback and a longer thermal run remain open. Device telemetry belongs in the collection tracker.

### Analog follow-up

With analog errors, one approach stopped 0.089 tile from the center of the square facing a gate but outside the original interaction range. Increased reach from 1.08 to 1.26 while requiring alignment on the adjacent floor square. All 300 free-stick routes with 150 ms intent updates, angular noise and stick error now pass, including each crystal. The phone test adds a guided run with five analog movement holds after a single step for alignment.

### Facing travel

The player asked for the camera to face movement. Auto turn now starts enabled. Left-stick movement anchors to the yaw at touch-down, with a bounded turn rate toward travel and slower movement through sharp turns. Holding sideways therefore makes one turn. The step buttons turn to face the requested neighbor. Right drag still works at rest. Free look on the menu and pause screen restores independent walking, strafing and turning. The heading and minimap follow the camera. Both builds passed again. JVM checks now include 300 noisy routes per mode, sustained lateral drags without looping, a new gesture from the resulting heading, stationary look and manual strafing. The updated phone test checks an eastward drag, the original manual guided route and all six auto-facing crystal routes.

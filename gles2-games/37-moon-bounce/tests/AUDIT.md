# Moon Bounce design and verification plan

There is no prior app or phone baseline. This new circus game should be approachable by a child without instructions.

1. Illustrate two costumed mice, a wooden seesaw, spotlight rings, floating star balloons, treats and a moonlit big top. Use a matching icon, musical effects and an optional original score.
2. Author six acts with alternating launches. Show exactly where to catch, keep the raised seat under the drag position and make near-perfect catches worth replaying for. Let young players recover indefinitely from misses and let older players try a three-heart show. Use independent pause, restart and saved records.
3. Simulate every landing using bounded movement, imperfect steering, misses and frame changes. Test ordinary touchscreen gestures for every act, retries, a gentle recovery, settings, cancellation and pause. Check timing on the actual S III separately.

## Local verification

Six acts alternate two costumed mice, vary the height of the toss, introduce curved flights and shorten selected beats. A marked cushion catches the returning mouse while the other launches. Every second flight offers a cookie, sweet or doughnut for a centered catch. Stars are secured on landing. In Gentle a cloud sends a missed mouse back up for as many attempts as necessary. The three-heart show saves separate records.

The normal and isolated builds passed. JVM simulations finished 612 acts cleanly. They included reactions up to 900 ms and steering offsets up to 50 physical pixels. Exact runs collected every treat. Separate checks covered unlimited recovery, process state restoration, left and right positions and game over on a third miss. Automated touch results and actual performance are tracked separately. Young players' intuitions and the comfort of repeated wide swipes need human feedback.

## S III follow-up

The first device tour cleared Gentle and lost the first show after three successful catches. The fourth swipe traveled 204 logical pixels. Its last move sample was 34 pixels short of release, outside the 32-pixel catch margin. The renderer ignored the finger-up position. It now applies that position unless the seats changed under a resting finger. The existing margins are unchanged.

A JVM regression repeats the six-sample swipes and finger releases through every show, including the failing fourth catch, a canceled drag and a seat change under a held finger. The tour follows the visible star and treat counts with a reaction delay. Physical retest is tracked separately.

## 25 · Hill Climb Trial

### Audit and plan

The Galaxy S III showed a tiny slab and detached triangle, a mostly blank sky and no indication of the next hill or distance left. Holding accelerated from 0 to 9.8. The clock advanced before launch. The historical log records a sprint finish with no landing. Source inspection confirms airborne velocity changes without moving the body vertically. Ground contact teleports the chassis to the terrain midpoint. A finish can register in the air.

1. Replace the pose snap with two tire contacts on one rotating chassis, exact contact against short terrain segments, gravity and airborne rotation, visible ground contact, roof crashes, and a grounded finish. Check slow and fast traversals, imperfect throttle timing, crashes, retries, repeated jumps and stable frame-rate independence.
2. Keep the rolling start, crest lesson, landing sprint and route records. Add three routes, accessible practice and timing targets. Show upcoming hazards early, a progress profile, the horizon, and pedal-specific guidance. Use separate held pedals with brake priority and cancellation. Start the clock with the first throttle input.
3. Illustrate the buggy, rotating tires, parallax landscapes, soil and course markers. Add sound and music settings and pause restoration. Exercise all courses, practice, a deliberate crash, recovery and records by ordinary touchscreen input on the phone.

### Local verification and tracker notes

- Six selectable courses feature a route profile, early crest warnings, gold signs for releasing Drive and green signs for accelerating again. The first route permits continuous throttle. The other five reward learning to coast and adjust pitch. Practice runs at 70% speed and leaves timed records alone. The original per-route preference keys are preserved.
- The physics step runs at 180 Hz. Each wheel receives positional and velocity impulses at its closest terrain segment, acting through the same chassis. Contact with the roof or landing at an extreme angle ends the attempt. Winning requires both tires down past the flag. Animated tires and bodywork, mountain layers, warning signs and a finish flag share the playfield. Original start, landing, warning and result sounds accompany optional music.
- Each course cleared at all 25 tested throttle-response delays from 0 to 400 ms, with every guided jump landing before the finish. A slow run cleared each track. Holding Drive continuously rolled on routes 2–6. JVM tests also exercised practice, delayed starts, braking, serialization, wheel clearance and 150 randomized mixed-pedal runs. These are automated checks. Human difficulty and longer thermal testing remain open.

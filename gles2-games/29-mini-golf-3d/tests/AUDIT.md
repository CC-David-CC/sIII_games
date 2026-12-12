## 29 · Mini Golf 3D

### Audit and plan

On the S III the tee was crowded against the right edge and the near rails ran off screen. An off-ball swipe struck a putt. The previous physics used the absolute end position of any touch, so even a tap could shoot, and a full diagonal pull from the opening tee would require dragging off-screen. The sphere and cup were drawn with different radii than their collision regions. The bank mesh could bury both, some slopes pushed the wrong way, and a resumed GL surface appended sphere vertices again.

1. Retain two three-hole layouts and add a third course with new lines around obstacles. Use an angled perspective mesh fitting all rails, with ball, flag, walls and guide following the same elevation as the simulated ball. Project drags onto the green and provide a second reachable pull area for edge shots. A tap, canceled gesture or unrelated touch must not launch a putt.
2. Resolve true radius contacts, including rounded corner rebounds, in fixed substeps. Use rolling friction and downhill force with predictable settling. Teach aim, power, rebound, overspeed and bank behavior. Add practice, hole retries, persistent bests, scorecards, original scenery and sounds.
3. Validate every hole via both a conservative route and a shorter one through ordinary gestures. Check power margins, projection, contacts, loss and recovery, save restoration and performance. Use real touchscreen input on the phone for the complete tour.

### Local verification and tracker notes

- Nine holes span three selectable courses. The third adds a dogleg, a cross-slope and staggered gates. Practice lets players choose any hole without a stroke cap. A round allows eight putts per hole, preserves earlier scores on a retry, and saves best three-hole cards.
- A cached perspective height mesh, raised timber rails, arrow markings, ball shadows and patterned turf replace the cropped view. The green height determines both rendering and downhill force. Inverse projection uses both drag endpoints. Start on the ball or the gold pad. Return to the starting point to cancel. The dotted guide uses the real shot simulation. Practice continues past the second rebound. Original strike, rail and cup sounds accompany an optional loop.
- JVM tests sank all nine holes by two routes each. The faster routes took 1/1/1, 1/1/1 and 2/2/1 strokes. Simulated layups took 2/2/2, 2/2/2 and 3/3/3. Across a ±10 physical pixel grid of shared release offsets, the shorter routes succeeded in 67–121 of 121 trials. Multi-shot layups can require re-aiming after a miss, especially at the offset gates. Checks covered 2,700 projection round trips, 1,800 randomized sessions, corner clearance, overspeed, canceled and invalid actions, eight-shot loss, retry, scorecards and mid-stroke restoration. Automated outcomes do not measure human enjoyment.

# Showcase play checks for Games 01–14

From `gles2-games`, run `python3 check_models.py {1..14}` in Bash. All 14 games passed the 15 JVM checks in this pass. New tests cover Orchard's two-turn buffer, Depot's recovery with redo and an expired history, and the practice jump guide against the actual flight. The Crate Keeper device tour now presses Rescue, redoes the trap and undoes it.

The host audio check decoded all 94 WAV files, checked for nonzero samples and matched resource references against the packaged files. All 14 themes have different digests. Check sound levels, interruptions and music separately on the handset. The JVM checks do not measure display timing or human play.

## Handset checklist

Use a fresh isolated tour build for automated runs. For hand play, try each row once with effects and again muted. Put the app in the background during play, resume, and check that the board and score still match. Record the game number, mode, level and last action for each problem.

| Game | Changes | What to try |
| --- | --- | --- |
| 01 Tap to Dodge | Route planets, engine lights, delivery progress and a rail warning tied to cargo clearance | Stay on the safe rail through a crossing. Switch when the prompt changes and compare with an early switch. |
| 02 Clockwork Workshop | Press lamps, production and purchase feedback, timing bonuses and five illustrated receipts | Try buying the press too early. Check the price gap, earn a timed bonus and compare the final receipt to the order. |
| 03 Paddle Duel | Three court surfaces, point lamps and practice landing dots | Track a wall reflection in practice. Return the ball, then finish a deciding Cup match. |
| 04 Orchard Snake | Two queued corners, turn cues, collision warnings and orchard detail | Swipe two perpendicular turns before the next step. Check that each takes one step and that a reversal is refused. |
| 05 Memory Pairs | Reef animation, pair bubbles, air counters, peek timing and restored picks | Pause after one pick. Resume, miss once in Challenge and check the air count. Try Peek during a Study turn. |
| 06 Brick Breaker | Etched tiles, a trail of actual ball positions, serve target and charged return marker | Bounce off a side wall, center the paddle under the marker and check the pulse and combo feedback. |
| 07 Sliding Picture | Picture frames, gap arrows and a fix for interruption during the last slide | Compare the arrows with movable tiles. Background during a winning slide and resume to see the completed picture. |
| 08 Crate Keeper | Dock lamps and Rescue back to the last solvable state | In room 1 walk down, right, right. Try Rescue, Redo, Undo and Hint. Only the hint should disable a record. |
| 09 Pocket Nonogram | Stitched squares, axis highlights, clue symbols and restored tool and hint | Cross a cell in a full row, look for the conflict mark, then undo. Interrupt the game with Cross selected. |
| 10 Word Trail | Partial-word underlines, mismatch guidance and a trail map | Start a target, take a wrong turn, slide back one letter and finish the word. Lift only when prompted. |
| 11 Golf Solitaire | Stock layers, a par marker, cleared-pile flags and a restored guide | Clear one pile, touch the empty green and undo. Check stock use against the par marker. |
| 12 Gem Swap | Objective bars, socket sparkle, neighbor brackets and a swap arrow | Tap one gem and resume after interruption. Try a diagonal swipe and a valid swap with no match. Both should preserve the move budget. |
| 13 Mountain Mail | Mountain tram, landing milestones, timing strip and a practice jump arc | Use the dots in Copper Pass, then try a walk-off and an automatic flower bounce. Check that practice cannot overwrite a record. |
| 14 Space Shooter | Sector planets, pulse landing zones, shield meter and practice retry fix | Advance one practice wave and retry it. On the guardian, compare each of the three incoming pulses with its marker. |

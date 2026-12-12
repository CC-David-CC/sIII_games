## 12 · Gem Swap

### Audit and plan

The S III prototype counted 14 gems on a single opening swap with nine moves left, then a tap above the board selected the top-left gem. The gems look like square counters. The goal bar is tiny and the field has little guidance. Source review found paused cascades continue, successful swaps skip their animation, marked rounds can spend below zero because their loss check compares against zero gems, and round restarts retain state. The earlier tests used intent extras to clear objectives directly.

1. Keep the original 6 × 6 openings and gold targets. Add five more boards with collection and mixed objectives, cross blasts for long matches, a guided unlimited practice option and separate move records. Check legal starts, stable refills, full cascades, intersection accounting, reshuffle, loss, retry and campaign solutions.
2. Put animation and input on the UI thread, block input outside the board and through every settling phase, add swipe or two-tap controls with cancellation, and freeze play under pause. Draw distinctive faceted jewels and gold sockets, show goals, chain feedback, hints, feedback for rejected swaps and a clear move budget. Add original chimes, optional music and saved progress.
3. Verify full solutions with ordinary touchscreen input, including invalid moves, pause and resume during a cascade, practice, a real loss and retry. Compare hardware frame timing to the phone target and record open limitations separately.

### Jewel mines rebuild

Eight seeded mines retain the first three opening grids and two gold patterns. Color quotas, mixed goals, four-in-a-row cross blasts, unlimited practice, hints, personal records, faceted silhouettes, chimes and an optional 16-second loop add variety. Both taps and swipes use the board bounds. Swap, reversal, removal, fall and redeal are serialized and input is locked while settling. Each round starts clean and only settles the outcome after its final cascade.

[Host tests](12-gem-swap/tests/README.md) verified all eight mines with a visible-match heuristic, two-stage opening, reversal, dead board, losing round, practice, intersection masks, mid-cascade restoration and 800 noisy runs. These runs are automated. Human playtesting and long thermal soak are open.

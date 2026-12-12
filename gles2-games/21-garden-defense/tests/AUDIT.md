## 21 · Garden Defense

### Audit and plan

The S III build screen put the vault under the HUD and the entrance against the controls. A rejected purchase had no persistent explanation. Both sprinklers looked like blue squares. Source review found the range preview disappears at purchase, the path switch can put a sprinkler on a new lane, and mutable lists cross render and UI threads. The previous fixes added valuable wave previews, two routes, three beetle kinds and a four-wave arc.

1. Keep four waves per garden. Add three selectable gardens with dedicated planting sites clear of both routes, visible range before committing, refunds between waves, upgrades, previews of the beetle mix, a tactical rain action and a faster playback option. Let players retry a failed wave and save their best defenses.
2. Render the garden between dedicated controls. Illustrate the vault and gate, distinctive sprinklers, segmented beetles, grass and flowers. Animate water, damage and movement with persistent sound and music settings. Use the same coordinate model for tap targets and drawing, fixed steps on a single thread and bounded pools.
3. Verify range, timing, priority, budget, path changes, leak cost, retry, failure, and multiple successful builds. Exercise every wave with ordinary touchscreen input, including a loss, pause, refund and recovery.

### Local verification and tracker notes

- Three selectable gardens have four waves apiece, with a change of route at halftime. Planting sites keep both trails clear. Fast and long sprays have distinct artwork and an exact range preview. Between waves, players can recover their full budget and move the defense. During waves they can plant, double damage, slow the swarm once or accelerate time. A failed wave can be rebuilt with the previous vault balance. Each garden saves its best vault score.
- Hardware Canvas reuses cached trail paintings and animated beetle sprites. An illustrated gate, seed vault, grass, flower clusters, spray jets and rain occupy the playfield. Original effects and a looping tune have separate persistent controls.
- JVM checks cleared each garden perfectly using two distinct build orders without rain. They covered exact range limits, furthest-target selection, cooldown timing, leak cost, retry and refund budgets, restored mid-wave state at different frame rates, 300 randomized defenses, and all taps within ±32 physical pixels per axis of each build site. The simulations do not establish human difficulty.
- The phone operator tracks physical test results separately. Human strategy feedback and an extended thermal soak remain open.

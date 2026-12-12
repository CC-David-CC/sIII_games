# Otter Rapids design and verification plan

This is an original addition. There is no older app to play.

1. Draw a friendly otter captain, three fruit rafts, paddling ducklings, stars, dangerous splashes and their waiting parent. Use changing riverbanks and light, a large illustrated play control, simple picture cues and animated reunions. Add a matching launcher icon, original sounds and an optional tune.
2. Keep an unobstructed drag strip under the action. Permit tap positioning and opt-in calibrated tilt. Keep the first mode gentle. Wait for a child to steer to a missed duckling, preserve progress and keep stars optional. Make six faster challenges with speed variation, currents, moving rescues, paired foam gates and personal records.
3. Use a bounded fixed-step model for pickups and collisions. Test every route via imperfect touch positions, retries, full-width movement, loss, indefinite waiting and restored state. Run ordinary touch gestures on the S III for all stretches, pause, rescue, failure and a reunion. Check real tilt separately.

## Local checks

Six river stretches cycle through three fruit boats with moving friends, stars, foam gates and currents. Gentle mode has no failure condition and waits indefinitely for a missed duckling. Rapids requires a rescue quota and leaves three chances against the waves. Records keep the most stars and a separate mark for returning with all passengers without taking a splash.

Both builds passed locally. A JVM suite ran 606 rescue trips across all levels. Every trip got home including finger offsets up to ±28 physical pixels and timing jitter up to ±180 ms. One run missed a perfect result. Separate checks covered failure by missed friends, three splashes, a 90-second gentle wait, state restoration and accelerometer sign. Physical tilt, child comfort and sustained battery use require separate checks.

# 38 · Parade Pals

## Design and verification plan

No prior application or baseline exists. Four little animals should look like a marching band making music together. A second lane game would miss the chance to teach listening and imitation.

1. Compose five marches with a four-beat introduction and alternating listen and echo phrases. Start with two very different shapes and long gaps, then add more instruments and longer phrases. A bouncing baton, highlighted musician and visible response card share the beat. Add optional ABCD marks to both the card and pads.
2. In rehearsal, slow down and wait at an unanswered echo. Allow every correction. In the parade keep going through missed beats, celebrate participation and store best matches per song. Provide a song list, retry, pause, resume, persistent letters, sound and music. Render the accompaniment and demonstrations from the same note schedule that scores the player's taps.
3. Verify clock boundaries, one response per note, recovery, rehearsal holds, input jitter, pause and saved state on the JVM. Build both variants. Run ordinary touches through five songs, a wrong attempt and a stopped rehearsal with the isolated S III package. Human timing comfort and sound quality need separate listening.

## Implementation and local verification

Pip the duck, Bo the bear, Dot the frog and Lulu the rabbit march past orchards, puddles and fireflies. Children watch the group demonstrate a phrase, then echo the shapes on four instrument pads. Optional ABCD labels, rehearsal holds and corrections support younger players. The parade continues through mistakes. Star ratings and best match counts reward replay. A playback-head clock drives the marching animation, cues and scoring. Music and sound switches persist independently.

The five original marches contain 8, 8, 12, 16 and 20 echoes. JVM tests covered all 64 echoes and demonstrations, rehearse-and-recover, pauses through serialized waits, duplicate taps, early and late input and 7,500 jittered replays. Both debug builds passed. The S III test uses ordinary presses during visible prompts and a memorized score. Device measurements belong in the collection tracker. Speaker balance, human timing and child comprehension remain open.

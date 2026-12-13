# Paint Puddle

Run from this tests folder.

```sh
python3 audio.py
python3 ../../check_models.py 46 -v
python3 ../../verify_tour.py 46 --offline --fresh --output "$(mktemp -d)"
```

The Java checks cover each ordering of the 12 recipes, failed tries, stamp selection, old strokes after palette changes, data corruption, 1,000 undo boundaries and a full page. The Android tour uses real touch events in a fresh isolated sandbox and checks the on-screen state. It draws strokes and stamps, undoes, saves, clears, reopens, pauses, retries, completes the book and paints with an earned sticker.

For a first visit, let a child put a mark anywhere on the paper. Try leaving the app halfway through a mixture. Resume, pour the last drop and take the new color back to the page. Try with the sound muted. Check whether the child can change a picture without replacing a favorite saved frame.

After the color book, relaunch the drawing with five marks using a
fresh activity. Resume it and add a sixth mark. Check the new picture
and the saved gallery copy separately.

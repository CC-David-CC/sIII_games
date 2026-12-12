#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
dir="$(mktemp -d)"
trap 'rm -rf "$dir"' EXIT
src=app/src/main/java/com/ksu/phonegames/keeper41
javac -encoding UTF-8 -d "$dir" "$src"/*.java tests/Replay.java
java -ea -cp "$dir" com.ksu.phonegames.keeper41.Replay "$@"

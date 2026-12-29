#!/bin/sh
# Make the game from your own disc:  ./build-game.sh /path/to/disc.cue
exec python3 "$(dirname "$0")/recomp/tools/local/setup_game.py" "$@"

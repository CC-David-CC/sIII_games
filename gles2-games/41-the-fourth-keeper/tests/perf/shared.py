"""Reuse the arcade's Android bridge, clock units and interval math."""
from pathlib import Path
import re
import sys

GAME = Path(__file__).resolve().parents[2]
BASE = 'com.ksu.phonegames.keeper41'
APP = BASE + '.tour'
LAYER = APP + '/' + BASE + '.MainActivity'
TAG = 'K41Perf'
LOG = re.compile(r'^\S+\s+\S+\s+(\d+)\s+\d+\s+I\s+' + TAG + r'\s*:\s*(.*)$')
sys.dont_write_bytecode = True
sys.path.insert(0, str(GAME.parent / '42-game-42/tests/perf'))
from capture import Device
from analyze import NS, valid, stats, timing
from analyze import load_rings

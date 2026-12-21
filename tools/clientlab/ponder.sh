#!/bin/bash
# ponder.sh <hotbar slot 1..9> <name> <seconds...>  : open the creative inventory, hover the slot, hold W, shoot at the given times
cd /home/claude/client/lab
X=$((266 + ($1-1)*36)); N=$2; shift 2
python3 x.py key e; sleep 2; python3 x.py move $((X-3)) 340; sleep 0.3; python3 x.py move $X 344; sleep 1; python3 x.py hold w 3.0
T=0; i=1
for t in "$@"; do sleep $((t-T)); T=$t; DISPLAY=:77 import -window root ${N}_$i.png; i=$((i+1)); done
python3 x.py key Escape; sleep 1.5

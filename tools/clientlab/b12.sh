#!/bin/bash
cd /home/claude/client/lab; rm -f b12_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doDaylightCycle false"
S="90 -60 0"; i=0
for cam in "101.5 -58.5 0.5 facing 97 -58.5 0.5" "78.5 -58.5 0.5 facing 83 -58.5 0.5" "90.5 -58.5 -11 facing 90.5 -58.5 -7"; do
 for e in 0 1100000 2100000 4000000; do i=$((i+1)); c "data merge block $S {Energy:$e}" 1; c "tp Tester $cam" 2.5; ./lab.sh shot b12_$(printf %02d $i) >/dev/null; done; done
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b12_*.png')); S=Image.new('RGB',(480*4,270*3))
for i,f in enumerate(fs): S.paste(Image.open(f).resize((480,270)),(480*(i%4),270*(i//4)))
S.save('b12s.png')
PY
./lab.sh down >/dev/null 2>&1; echo B12 DONE

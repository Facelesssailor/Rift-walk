#!/bin/bash
# b13.sh <jar>: the ward wall at its new height (160 above the pylons), and that the protection reaches as high as the wall
cd /home/claude/client/lab; rm -f b13_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-90; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b13_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "forceload add 40 -10 100 40"
W="68 -60 10"; for p in "62 4" "74 4" "74 16" "62 16"; do set -- $p; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 16; c "riftwalk link $W ward_rifts 15" 2; c "riftwalk link $W ward_intruders 15" 3
echo "ward: closed=$(q "$W" Closed)"
c "tp Tester 110 -40 52 facing 68 0 10" 6; shot "whole wall, day, from 60 blocks" ""
c "tp Tester 84 -56 26 facing 68 -30 10" 4; shot "from the ground near by, looking up" ""
c "tp Tester 68 -58 10 facing 74 40 16" 4; shot "inside, looking up a corner" ""
c "tp Tester 68 130 40 facing 68 95 10" 5; shot "the top edge from outside" ""
c "time set 12600" 3; c "tp Tester 120 -45 60 facing 68 0 10" 5; shot "sunset, whole wall" ""; c "time set 6000"
for y in 80 95 110; do c "summon minecraft:husk 68 $y 10 {NoGravity:1b,PersistenceRequired:1b,Tags:[\"h$y\"]}" 0.5; done; sleep 12
for y in 80 95 110; do c "data get entity @e[tag=h$y,limit=1] Pos" 0.8; echo "husk put at y $y (pylons at -60; wall top at 100): $(last 110 | sed 's/.*data: //')"; done
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b13_*.png')); S=Image.new('RGB',(640*3,360*2))
for i,f in enumerate(fs[:6]): S.paste(Image.open(f).resize((640,360)),(640*(i%3),360*(i//3)))
S.save('b13s.png')
PY
./lab.sh down >/dev/null 2>&1; echo B13 DONE

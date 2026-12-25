#!/bin/bash
# b15.sh <jar>: the wall's longer fade toward its top, and INTRUDERS up the height of the wall (difficulty easy)
cd /home/claude/client/lab; rm -f b15_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-90; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "difficulty easy"; c "forceload add 40 -10 100 40"
W="68 -60 10"; for p in "62 4" "74 4" "74 16" "62 16"; do set -- $p; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 16; c "riftwalk link $W ward_rifts 15" 2; c "riftwalk link $W ward_intruders 15" 3
echo "ward: closed=$(q "$W" Closed)"
c "tp Tester 20 -30 100 facing 68 20 10" 6; ./lab.sh shot b15_01 >/dev/null
c "tp Tester 84 -56 26 facing 68 -30 10" 4; ./lab.sh shot b15_02 >/dev/null
c "tp Tester 68 -58 10 facing 74 40 16" 4; ./lab.sh shot b15_03 >/dev/null
c "time set 12600" 3; c "tp Tester 30 -45 80 facing 68 10 10" 5; ./lab.sh shot b15_04 >/dev/null
c "time set 18000" 3; ./lab.sh shot b15_05 >/dev/null; c "tp Tester 78 -58 20 facing 68 -50 10" 4; ./lab.sh shot b15_06 >/dev/null; c "time set 6000"
c "summon minecraft:husk 66.5 -60 8.5 {PersistenceRequired:1b,Tags:[\"g\"]}" 0.5
for y in 80 95 110; do c "summon minecraft:husk 66.5 $y 8.5 {NoGravity:1b,PersistenceRequired:1b,Tags:[\"h$y\"]}" 0.5; done; sleep 12
c "data get entity @e[tag=g,limit=1] Pos" 0.8; echo "ground husk put at 66.5 -60 8.5 (ring x 62..74, z 4..16): $(last 120 | sed 's/.*data: //')"
for y in 80 95 110; do c "data get entity @e[tag=h$y,limit=1] Pos" 0.8; echo "husk put at 66.5 $y 8.5 (wall top y 100): $(last 120 | sed 's/.*data: //')"; done
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b15_*.png')); S=Image.new('RGB',(640*3,360*2))
for i,f in enumerate(fs[:6]): S.paste(Image.open(f).resize((640,360)),(640*(i%3),360*(i//3)))
S.save('b15s.png')
PY
./lab.sh down >/dev/null 2>&1; echo B15 DONE

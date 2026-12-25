#!/bin/bash
# b10.sh <jar>: Lance ALL kills every listed creature; a RIFTS ward keeps the Lance out and takes no load; the ward as a wall
cd /home/claude/client/lab; rm -f b10_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-90; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b10_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
cnt(){ c "execute if entity @e[tag=$1]" 0.8; last 40 | grep -o "[0-9]*$" || echo 0; }
D="0 -60 0"; G="40 -60 0"; W="68 -60 10"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "kill @e[type=!minecraft:player]"
for p in "62 4" "74 4" "74 16" "62 16"; do set -- $p; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
c "data merge block $D {Energy:2000000}"; c "data merge block $G {Energy:2000000}"; c "riftwalk link $D open 15" 2; c "riftwalk link $D caps 15"; c "riftwalk link $D ignite 15" 1; c "riftwalk link $G pumps 15"; c "riftwalk link $G precharge 15" 20
c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 14; c "riftwalk link $W ward_rifts 15" 3; c "riftwalk link $W ward_fields 15" 2
echo "ward: closed=$(q "$W" Closed) rifts=$(q "$W" Rifts) pylon trip=$(q "62 -60 4" TripAt) load=$(q "62 -60 4" Load)"
c "gamemode spectator Tester"; c "tp Tester 86 -52 28 facing 68 -52 10" 5; shot "ward as a wall, day, from outside" ""; c "tp Tester 68 -58 10 facing 74 -40 16" 4; shot "inside the ward looking up at a corner" ""; c "tp Tester 68 -20 40 facing 68 -50 10" 4; shot "from above: is the top open?" ""
c "time set 12600" 3; c "tp Tester 90 -54 30 facing 68 -48 10" 5; shot "ward at dusk" ""; c "time set 6000"
c "setblock 50 -60 -12 riftwalk:rift_lance" 1
for i in $(seq 0 23); do c "summon minecraft:cow $((56 + i % 8 * 3)).5 -60 $((-36 + i / 8 * 4)).5 {NoAI:1b,Tags:[\"herd\"]}" 0.15; done
for i in 0 1 2 3 4 5; do c "summon minecraft:cow $((65 + i % 3 * 3)).5 -60 $((8 + i / 3 * 4)).5 {NoAI:1b,Tags:[\"safe\"]}" 0.15; done
echo "before: herd $(cnt herd) warded $(cnt safe)"
open(){ c "gamemode creative Tester"; c "tp Tester 52.5 -60 -11.5 facing 50.5 -61.2 -11.5" 3; python3 x.py btn 3; sleep 3; python3 x.py click 656 76; sleep 2; }
open; c "data get block 50 -60 -12 Armed" 0.8; last 60 | grep -q "1b" || { python3 x.py click 656 332; sleep 1.5; }; python3 x.py click 506 279; sleep 3; shot "ALL pressed" ""; python3 x.py key Escape; sleep 22
echo "after ALL: herd $(cnt herd) of 24, warded $(cnt safe) of 6; ward closed=$(q "$W" Closed) pylon trip=$(q "62 -60 4" TripAt) load=$(q "62 -60 4" Load) hit=$(q "62 -60 4" HitAt)"
c "data merge block $G {Energy:2000000}"; sleep 8; open; shot "list after ALL (only warded cows should be left)" ""; python3 x.py click 580 116; sleep 1; python3 x.py click 508 332; sleep 9; shot "seek on a warded cow +9s" "$(c "data get block 50 -60 -12" 0.8; last 400 | grep -o 'Status[A-Za-z]*: *"[^"]*"' | tr '\n' ' ')"
c "data get block 50 -60 -12 Armed" 0.8; last 60 | grep -q "1b" || { python3 x.py click 656 332; sleep 1.5; }; python3 x.py press 584 392 2.5; sleep 6; shot "fire held on a warded cow +6s" "$(c "data get block 50 -60 -12" 0.8; last 400 | grep -o 'Status[A-Za-z]*: *"[^"]*"' | tr '\n' ' ')"; python3 x.py key Escape; sleep 14
echo "after a shot at a warded cow: warded $(cnt safe) of 6; ward closed=$(q "$W" Closed) pylon trip=$(q "62 -60 4" TripAt) load=$(q "62 -60 4" Load)"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b10_*.png')); S=Image.new('RGB',(640*3,360*3))
for i,f in enumerate(fs[:9]): S.paste(Image.open(f).resize((640,360)),(640*(i%3),360*(i//3)))
S.save('b10s.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B10 DONE

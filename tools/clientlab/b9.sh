#!/bin/bash
# b9.sh <jar>: the Lance's ALL with 40 creatures round the player (the list used to stop at 12)
cd /home/claude/client/lab; rm -f b9_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b9_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
D="0 -60 0"; G="40 -60 0"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "kill @e[type=!minecraft:player]"
c "data merge block $D {Energy:2000000}"; c "data merge block $G {Energy:2000000}"; c "riftwalk link $D open 15" 2; c "riftwalk link $D caps 15"; c "riftwalk link $D ignite 15" 1; c "riftwalk link $G pumps 15"; c "riftwalk link $G precharge 15" 34
c "setblock 50 -60 -12 riftwalk:rift_lance" 1
for i in $(seq 0 39); do c "summon minecraft:cow $((56 + i % 8 * 3)).5 -60 $((-36 + i / 8 * 4)).5 {NoAI:1b,Tags:[\"herd\"]}" 0.15; done
c "execute if entity @e[tag=herd]" 1; echo "cows before: $(last 40)"
c "gamemode creative Tester"; c "tp Tester 52.5 -60 -11.5 facing 50.5 -61.2 -11.5" 3; python3 x.py btn 3; sleep 3; python3 x.py click 656 76; sleep 2; shot "Creatures tab with 40 cows near" ""
python3 x.py click 656 332; sleep 1.5; shot "key armed" "$(c "data get block 50 -60 -12 Armed" 0.8; last 60)"; python3 x.py click 680 139; sleep 3; shot "ALL pressed +3s" "$(c "data get block 50 -60 -12" 0.8; last 300 | grep -o 'Status[^,]*,[^,]*')"
python3 x.py key Escape; sleep 1; c "gamemode spectator Tester"; c "tp Tester 68 -40 -6 facing 68 -60 -28" 6; shot "herd from above +10s" ""; sleep 10; shot "herd +20s" ""
c "execute if entity @e[tag=herd]" 1; echo "cows after: $(last 40)"; c "data get block $G State" 1; echo "generator: $(last 80)"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b9_*.png')); S=Image.new('RGB',(640*3,360*2))
for i,f in enumerate(fs[:6]): S.paste(Image.open(f).resize((640,360)),(640*(i%3),360*(i//3)))
S.save('b9s.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B9 DONE

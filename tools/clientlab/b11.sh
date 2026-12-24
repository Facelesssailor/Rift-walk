#!/bin/bash
# b11.sh <jar>: a person in a gate's walkway when SEAL is pressed; a ward pylon burnt by real load under HOLD; Spire towers by day
cd /home/claude/client/lab; rm -f b11_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-90; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b11_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
p(){ c "data merge block $1 {TestPress:\"$2\"}" ${3:-1}; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "forceload add 20 40 60 100"
for z in 60 90; do c "fill 33 -61 $((z-3)) 47 -47 $((z+3)) minecraft:air" 1; c "setblock 40 -61 $z riftwalk:rift_gate[facing=south]"; c "fill 33 -61 $((z-3)) 39 -61 $((z+3)) riftwalk:rift_frame"; c "fill 41 -61 $((z-3)) 47 -61 $((z+3)) riftwalk:rift_frame"; c "fill 40 -61 $((z-3)) 40 -61 $((z-1)) riftwalk:rift_frame"; c "fill 40 -61 $((z+1)) 40 -61 $((z+3)) riftwalk:rift_frame"; done
W="68 -60 10"; for q_ in "62 4" "74 4" "74 16" "62 16"; do set -- $q_; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
D="0 -60 0"; G="40 -60 0"; S="90 -60 0"; A="40 -61 60"; B="40 -61 90"
echo "== Spire towers by day"; c "data merge block $S {Energy:0}" 3; c "tp Tester 104 -42 14 facing 90 -44 0" 4; shot "towers, store empty" "E=$(q "$S" Energy)"; c "data merge block $S {Energy:2000000}" 4; shot "towers, store half" "E=$(q "$S" Energy)"; c "data merge block $S {Energy:4000000}" 4; shot "towers, store full" "E=$(q "$S" Energy)"
echo "== person in the walkway"; for x in "$A" "$B"; do c "data merge block $x {Energy:1900000}"; p "$x" power_on 2; done; sleep 14; p "$A" next 1.5; p "$A" link_on 4; for i in $(seq 40); do sleep 2; [ "$(q "$A" State)" = '"LINKED"' ] && break; done
c "data merge block $A {TestField:3}" 12; p "$A" open 3; for i in $(seq 60); do sleep 2; [ "$(q "$A" State)" = '"OPEN"' ] && break; done; echo "A=$(q "$A" State)"
n0=$(wc -l < server.log); p "$A" walkway 4; L=$(sed -n "$((n0+1)),\$p" server.log | grep -a "test walkway at" | grep -a -o "lane -\?[0-9]*" | head -1 | grep -o -E "\-?[0-9]+"); Z=$((L*32+16)); echo "walkway lane $L -> corridor z $Z"
c "gamemode survival Tester"; c "execute in riftwalk:rift_corridor run tp Tester 10.5 65 $Z.5" 6; c "data get entity Tester Dimension" 1; echo "player in: $(last 80)"; c "data get entity Tester Pos" 1; echo "  at $(last 100)"; shot "standing in the walkway" ""
p "$A" seal 4; echo "SEAL with a person in the walkway: A=$(q "$A" State)"; p "$A" power_off 4; echo "POWER off with a person in the walkway: A=$(q "$A" State)"; p "$A" stop 3; echo "STOP: A=$(q "$A" State)"
c "data get entity Tester Dimension" 1; echo "player still in: $(last 80)"
c "execute in minecraft:overworld run tp Tester 40.5 -50 80" 4; c "gamemode spectator Tester"; sleep 3; p "$A" seal 6; echo "SEAL with the walkway empty: A=$(q "$A" State)"
echo "== pylon burnt by real load"; c "data merge block $D {Energy:2000000}"; c "data merge block $G {Energy:2000000}"; c "riftwalk link $D open 15" 2; c "riftwalk link $D caps 15"; c "riftwalk link $D ignite 15" 1; c "riftwalk link $G pumps 15"; c "riftwalk link $G precharge 15" 30
c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 14; c "riftwalk link $W ward_rifts 15" 3; c "riftwalk link $W ward_hold 15" 2
c 'data merge block 40 -60 0 {TargetDim:"minecraft:overworld",TX:64.5d,TY:-59.0d,TZ:6.5d}'; c "tp Tester 56 -55 -2 facing 62 -57 4" 3
pl(){ echo "load=$(q "62 -60 4" Load) over=$(q "62 -60 4" OverAt) mode=$(q "62 -60 4" Mode) trip=$(q "62 -60 4" TripAt | cut -c1-40) closed=$(q "$W" Closed) hold=$(q "$W" Hold)"; }
echo "start: $(pl)"
for i in $(seq 1 14); do c "riftwalk link $G open 0" 0.3; c "riftwalk link $G open 15" 0.5; [ $((i%3)) = 0 ] && echo "after $i attempts: $(pl) gen=$(q "$G" Status)"; done
shot "pylon under load, HOLD on" "$(pl)"; sleep 6; shot "+6s" "$(pl)"; sleep 15; shot "+21s" "$(pl)"; sleep 30; shot "+51s" "$(pl)"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b11_*.png')); S=Image.new('RGB',(640*3,360*3))
for i,f in enumerate(fs[:9]): S.paste(Image.open(f).resize((640,360)),(640*(i%3),360*(i//3)))
S.save('b11s.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B11 DONE

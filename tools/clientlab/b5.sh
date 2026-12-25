#!/bin/bash
# b5.sh <jar>: check-list batch 5. The leftovers: Destabilizer laser, lamps behind a wall, travel through the Generator's rift,
# Spire towers, under the tear, Spire overload, gate flicker measured in numbers, the Supersized Gate close up.
cd /home/claude/client/lab; rm -f b5_*.png fl_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-60; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b5_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
cam(){ c "tp Tester $1 facing $2" ${3:-4}; }
c "gamemode spectator Tester"; c "time set 18000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "forceload add 20 40 60 130"
for g in "rift_gate 60 7 3" "rift_gate 90 7 3" "rift_gate_large 122 13 6"; do set -- $g; c "fill $((40-$3)) -61 $(($2-$4)) $((40+$3)) -40 $(($2+$4)) minecraft:air" 1; c "setblock 40 -61 $2 riftwalk:$1[facing=south]"; c "fill $((40-$3)) -61 $(($2-$4)) 39 -61 $(($2+$4)) riftwalk:rift_frame"; c "fill 41 -61 $(($2-$4)) $((40+$3)) -61 $(($2+$4)) riftwalk:rift_frame"; c "fill 40 -61 $(($2-$4)) 40 -61 $(($2-1)) riftwalk:rift_frame"; c "fill 40 -61 $(($2+1)) 40 -61 $(($2+$4)) riftwalk:rift_frame"; done
c "fill 49 -60 -7 49 -50 7 minecraft:stone" 1
D="0 -60 0"; G="40 -60 0"; S="90 -60 0"
c "data merge block $D {Energy:2000000}"; c "data merge block $G {Energy:2000000}"; c "riftwalk link $D open 15" 2; c "riftwalk link $D caps 15"; c "riftwalk link $D ignite 15" 1; c "riftwalk link $G pumps 15"; c "riftwalk link $G precharge 15" 30
cam "5.5 -56 5.5" "0.5 -57.5 0.5"; shot "D running, core and laser (3/4)" "On=$(q "$D" On)"; cam "0.5 -52 7" "0.5 -58 0.5"; shot "D from above the cage" ""
cam "58 -55 0.5" "40 -56 0.5"; shot "lamps: Generator behind a stone wall (night, from outside the wall)" ""; cam "47 -55 9" "40 -56 0"; shot "same lamps from the machine's side of the wall" ""
c 'data merge block 40 -60 0 {TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}'; c "riftwalk link $G open 15" 1; for i in $(seq 40); do sleep 2; [ "$(q "$G" State)" = '"OPEN"' ] && break; done
c "riftwalk body way 40 -60 0" 1; WAY=$(tail -1 server.log | sed 's/.*\]: //'); echo "way: $WAY"
P=$(echo "$WAY" | grep -o -E '\-?[0-9]+(\.[0-9]+)?[ ,]+\-?[0-9]+(\.[0-9]+)?[ ,]+\-?[0-9]+(\.[0-9]+)?' | head -1 | tr ',' ' ')
c "gamemode creative Tester"; c "tp Tester $P" 5; c "data get entity Tester Pos" 1; echo "through the rift: sent to [$P], now at $(tail -1 server.log | sed 's/.*entity data: //')"
c "gamemode spectator Tester"; c "riftwalk link $G open 0" 1
# Spire
c "data merge block $S {Energy:0}"; cam "101 -44 11" "90 -46 0"; shot "S towers, store empty" "E=$(q "$S" Energy)"; c "data merge block $S {Energy:4000000}" 4; shot "S towers, store full" "E=$(q "$S" Energy)"
for k in pylons prime iris align arm; do c "riftwalk link $S $k 15" 5; done; c "riftwalk link $S throttle 15" 8; c "data merge block $S {TargetDim:\"minecraft:the_nether\",TX:300.5d,TZ:300.5d}" 1; c "riftwalk link $S open 0"; c "riftwalk link $S open 15" 5
for i in $(seq 50); do sleep 2; [ "$(q "$S" State)" = '"OPEN"' ] && break; done; sleep 20
cam "112 -58.5 22" "95 -57 5"; shot "under the tear, at ground level +20s" "$(q "$S" State)"; sleep 20; cam "100 -58.5 -14" "92 -56 -2"; shot "under the tear +45s (other side)" ""
c "execute if entity @e[type=!minecraft:player,x=60,y=-64,z=-30,dx=60,dy=40,dz=60]" 1; echo "things near the Spire: $(tail -1 server.log | cut -c60-120)"
cam "130 -38 34" "90 -30 0"; c "data merge block $S {Overload:1}" 5; shot "S overload started +5s" "$(q "$S" State) over=$(q "$S" Overload) $(q "$S" Status)"; sleep 20; shot "S overload +25s" "$(q "$S" State) over=$(q "$S" Overload) $(q "$S" Status)"; sleep 30; shot "S overload +55s" "$(q "$S" State) over=$(q "$S" Overload) burnt=$(q "$S" Burnt) $(q "$S" Status)"
c "riftwalk link $S open 0" 2
# gates: flicker measured, not eyeballed
A="40 -61 60"; B="40 -61 90"; p(){ c "data merge block $1 {TestPress:\"$2\"}" ${3:-1}; }
flick(){ for i in 1 2 3 4 5 6 7 8 9 10; do ./lab.sh shot fl_$1_$i >/dev/null; sleep 0.3; done; python3 -c "
from PIL import Image, ImageStat
v=[ImageStat.Stat(Image.open('fl_$1_%d.png'%i).convert('L').crop((277,100,577,400))).mean[0] for i in range(1,11)]
print('flicker $1: brightness of the gate over 10 frames min %.1f max %.1f spread %.1f%%'%(min(v),max(v),100*(max(v)-min(v))/max(1,sum(v)/10)))"; }
c "data merge block $A {Energy:1900000}"; c "data merge block $B {Energy:1900000}"; cam "40.5 -55 74" "40.5 -55 60"; flick off
p "$A" power_on 3; p "$B" power_on 14; flick idle; p "$A" next 1.5; p "$A" link_on 4; for i in $(seq 40); do sleep 2; [ "$(q "$A" State)" = '"LINKED"' ] && break; done; flick linked
c "data merge block $A {TestField:3}" 12; p "$A" open 3; for i in $(seq 60); do sleep 2; [ "$(q "$A" State)" = '"OPEN"' ] && break; done; flick open; shot "G open at night" "$(q "$A" State)"
p "$A" safety_off 2; shot "G safety off +2s" "safety=$(q "$A" SafetyOff) vent=$(q "$A" Venting)"; p "$A" safety_on 1
# Supersized gate
BG="40 -61 122"; cam "62 -50 150" "40 -50 122"; shot "Supersized gate, off" "formed=$(q "$BG" Formed)"; c "data merge block $BG {Energy:1900000}"; p "$BG" power_on 16; shot "Supersized gate, powered" "$(q "$BG" State)"
cam "40.5 -57 134" "40.5 -56 122"; shot "Supersized gate front, low" ""; cam "52 -56 131" "46 -57 126"; shot "Supersized gate desk side, close" ""
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b5_*.png'))
for k in range(0,len(fs),12):
    S=Image.new('RGB',(427*4,240*3))
    for i,f in enumerate(fs[k:k+12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
    S.save(f'b5s{k//12}.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B5 DONE

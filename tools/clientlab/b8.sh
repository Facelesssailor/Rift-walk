#!/bin/bash
# b8.sh <jar>: the rows handed to the owner on 23 Dec that can still be tried here.
cd /home/claude/client/lab; rm -f b8_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-70; }
has(){ c "execute if block $1 $2" 0.5; tail -1 server.log | grep -q "Test passed" && echo yes || echo no; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b8_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
cam(){ c "tp Tester $1 facing $2" ${3:-4}; }
p(){ c "data merge block $1 {TestPress:\"$2\"}" ${3:-1}; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "forceload add -20 40 60 130"; c "kill @e[type=!minecraft:player]"
for g in "rift_gate 60 7 3" "rift_gate 90 7 3" "rift_gate_large 122 13 6"; do set -- $g; c "fill $((40-$3)) -61 $(($2-$4)) $((40+$3)) -40 $(($2+$4)) minecraft:air" 1; c "setblock 40 -61 $2 riftwalk:$1[facing=south]"; c "fill $((40-$3)) -61 $(($2-$4)) 39 -61 $(($2+$4)) riftwalk:rift_frame"; c "fill 41 -61 $(($2-$4)) $((40+$3)) -61 $(($2+$4)) riftwalk:rift_frame"; c "fill 40 -61 $(($2-$4)) 40 -61 $(($2-1)) riftwalk:rift_frame"; c "fill 40 -61 $(($2+1)) 40 -61 $(($2+$4)) riftwalk:rift_frame"; done
W="0 -60 60"; for q_ in "-8 52" "8 52" "8 68" "-8 68"; do set -- $q_; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
D="0 -60 0"; G="40 -60 0"; S="90 -60 0"; A="40 -61 60"; B="40 -61 90"; BG="40 -61 122"
# Spire port feeding a machine that takes FE (a Ward Console set beside the port)
c "setblock 96 -61 0 riftwalk:rift_power_port"; c "setblock 97 -61 0 riftwalk:ward_console" 1
# gauge + comparator + lamp; signal port + lamp
c "setblock 20 -60 8 riftwalk:rift_gauge"; c "setblock 20 -60 9 minecraft:comparator[facing=north]"; c "setblock 20 -60 10 minecraft:redstone_lamp"; c "setblock 22 -60 8 riftwalk:rift_gauge"; c "setblock 22 -60 9 minecraft:comparator[facing=south]"; c "setblock 22 -60 10 minecraft:redstone_lamp"
c "setblock 46 -61 0 riftwalk:rift_signal_port"; c "setblock 47 -61 0 minecraft:redstone_lamp" 1
echo "== station blocks on the Generator"; for b in rift_display rift_scanner rift_gauge rift_breaker rift_console rift_estop; do f=""; for x in 34 35 36 37 38 39 40 41 42 43 44 45 46; do for z in -6 6; do for y in -60 -59 -56; do [ "$(has "$x $y $z" riftwalk:$b)" = yes ] && f="$f ($x,$y,$z)"; done; done; done; echo "  $b:$f"; done
echo "lamps before: gauge $(has "20 -60 10" "minecraft:redstone_lamp[lit=true]")/$(has "22 -60 10" "minecraft:redstone_lamp[lit=true]") signal port $(has "47 -61 0" "minecraft:redstone_lamp[lit=true]")"
c "data merge block $D {Energy:2000000}"; c "data merge block $G {Energy:2000000}"; c "riftwalk link $D open 15" 2; c "riftwalk link $D caps 15"; c "riftwalk link $D ignite 15" 1; c "riftwalk link $G pumps 15"; c "riftwalk link $G precharge 15" 34
echo "lamps, field up: gauge $(has "20 -60 10" "minecraft:redstone_lamp[lit=true]")/$(has "22 -60 10" "minecraft:redstone_lamp[lit=true]")"
c 'data merge block 40 -60 0 {TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}'; c "riftwalk link $G open 15" 1; for i in $(seq 40); do sleep 2; [ "$(q "$G" State)" = '"OPEN"' ] && break; done
c "data get block 46 -61 0" 0.5; c "execute if block 46 -61 0 riftwalk:rift_signal_port[power=0]" 0.6; echo "rift open: signal port at power 0: $(last 30); lamp beside it lit: $(has "47 -61 0" "minecraft:redstone_lamp[lit=true]")"
# the Lance beside the Generator, a cow to seek
c "setblock 50 -60 -12 riftwalk:rift_lance" 1; c "summon minecraft:cow 80.5 -60 -40.5 {NoAI:1b,Tags:[\"tgt\"]}"; c "gamemode creative Tester"; c "tp Tester 52.5 -60 -11.5 facing 50.5 -61.2 -11.5" 3; python3 x.py btn 3; sleep 3; shot "Lance screen beside a Generator" ""
python3 x.py click 656 76; sleep 1.5; shot "Creatures tab" ""; python3 x.py click 580 116; sleep 1; python3 x.py click 508 332; sleep 4; shot "first creature picked, Seek pressed +4s" "$(c "data get block 50 -60 -12" 0.8; last 260)"
python3 x.py click 656 332; sleep 1; python3 x.py click 584 392; sleep 3; shot "Key turned, fire pressed +3s" "$(c "data get block 50 -60 -12" 0.8; last 260)"; sleep 10; c "execute if entity @e[tag=tgt]" 1; echo "the cow 40 blocks off after the Lance was keyed: $(last 40)"; python3 x.py key Escape; sleep 1
c "gamemode spectator Tester"; c "riftwalk link $G open 0" 1
echo "== Spire output"; c "data merge block $S {Energy:4000000}"; for k in pylons prime iris align arm; do c "riftwalk link $S $k 15" 5; done; c "riftwalk link $S throttle 15" 8; c "data merge block $S {TargetDim:\"minecraft:the_nether\",TX:300.5d,TZ:300.5d}" 1; echo "console beside the port before: $(q "97 -61 0" Energy)"; c "riftwalk link $S open 0"; c "riftwalk link $S open 15" 5
for i in $(seq 50); do sleep 2; [ "$(q "$S" State)" = '"OPEN"' ] && break; done; sleep 25; echo "tear open 25 s: console beside the port has $(q "97 -61 0" Energy) FE; spire ports=$(q "$S" Ports)"; c "riftwalk link $S open 0" 1
echo "== gates"; for x in "$A" "$B" "$BG"; do c "data merge block $x {Energy:1900000}"; done
cam "62 -50 150" "40 -50 122"; p "$BG" power_on 2; shot "Supersized: powering +2s" "$(q "$BG" State)"; sleep 5; shot "Supersized: powering +8s" "$(q "$BG" State)"; sleep 8; shot "Supersized: idle" "$(q "$BG" State)"
grep -a "console .* placed at" server.log | grep -a -i "sign\|board\|lac" | tail -6 | sed 's/.*Rift Walk: //' | cut -c1-140
p "$A" power_on 2; p "$B" power_on 14; p "$A" next 1.5; echo "A partner pick: $(q "$A" DestPos)"; p "$A" link_on 4; for i in $(seq 40); do sleep 2; [ "$(q "$A" State)" = '"LINKED"' ] && break; done; echo "A=$(q "$A" State) B=$(q "$B" State) BG=$(q "$BG" State)"
c "data merge block $A {TestField:3}" 12; p "$A" open 3; for i in $(seq 60); do sleep 2; [ "$(q "$A" State)" = '"OPEN"' ] && break; done
cam "46 -50 68" "40 -50 60"; shot "gate top, before venting" "$(q "$A" State)"; c "data merge block $A {Strain:0.78f}" 1; shot "venting +1s" "vent=$(q "$A" Venting) strain=$(q "$A" Strain)"; sleep 1; shot "venting +3s" "vent=$(q "$A" Venting)"; sleep 6
p "$A" safety_off 2; shot "SAFETY off +2s" "safety=$(q "$A" SafetyOff)"; p "$A" safety_off 2; shot "SAFETY second press +2s" "safety=$(q "$A" SafetyOff)"; p "$A" safety_on 2; echo "safety back: $(q "$A" SafetyOff)"
echo "== person in the lane"; n0=$(wc -l < server.log); p "$A" walkway 4; sed -n "$((n0+1)),\$p" server.log | grep -a "test walkway" | sed 's/.*Rift Walk: //' | cut -c1-160
L=$(sed -n "$((n0+1)),\$p" server.log | grep -a -o "lane -\?[0-9]*" | head -1 | grep -o -E "\-?[0-9]+"); Z=$((L*16)); echo "lane $L -> corridor z $Z"
c "execute in riftwalk:rift_corridor run forceload add 0 $Z 40 $Z" 2; for x in 0 15 30; do echo "  corridor ($x,63,$Z) floor: $(has "$x 63 $Z" minecraft:polished_blackstone_bricks) -- needs dimension"; done
c "gamemode survival Tester"; c "execute in riftwalk:rift_corridor run tp Tester 15.5 64 $Z.5" 4; c "data get entity Tester Dimension" 1; echo "player now in: $(last 80)"; shot "standing in the walkway corridor" ""
p "$A" seal 4; echo "SEAL with a person in the lane: A=$(q "$A" State) status=$(q "$A" Status)"; p "$A" power_off 4; echo "POWER off with a person in the lane: A=$(q "$A" State)"
c "execute in minecraft:overworld run tp Tester 40.5 -50 80" 3; c "gamemode spectator Tester"; p "$A" seal 5; echo "SEAL once the lane is empty: A=$(q "$A" State)"
echo "== ward pylon burn"; c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 14; c "riftwalk link $W ward_fields 15" 2; c "riftwalk link $W ward_hold 15" 2
c "time query gametime" 1; T=$(last 60 | grep -o "[0-9]*$"); cam "-2 -55 58" "-8 -56 52"; c "data merge block -8 -60 52 {OverAt:${T}L}" 2; shot "pylon over-load stamped (HOLD on) +2s" "$(c "data get block -8 -60 52" 0.8; last 200 | grep -o "OverAt[^,]*\|MendAt[^,]*\|Lit[^,]*")"; sleep 8; shot "pylon +10s" "closed=$(q "$W" Closed)"; sleep 20; shot "pylon +30s" "$(c "data get block -8 -60 52" 0.8; last 300 | grep -o "OverAt[^,]*\|MendAt[^,]*\|Lit[^,]*\|Burn[^,]*") closed=$(q "$W" Closed)"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b8_*.png'))
for k in range(0,len(fs),12):
    S=Image.new('RGB',(427*4,240*3))
    for i,f in enumerate(fs[k:k+12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
    S.save(f'b8s{k//12}.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B8 DONE

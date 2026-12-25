#!/bin/bash
# b6.sh <jar>: check-list batch 6, the last "not started" rows.
cd /home/claude/client/lab; rm -f b6_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-70; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b6_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
cam(){ c "tp Tester $1 facing $2" ${3:-4}; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "forceload add -20 40 60 130"; c "kill @e[type=!minecraft:player]"
for g in "rift_gate 60 7 3" "rift_gate 90 7 3" "rift_gate_large 122 13 6"; do set -- $g; c "fill $((40-$3)) -61 $(($2-$4)) $((40+$3)) -40 $(($2+$4)) minecraft:air" 1; c "setblock 40 -61 $2 riftwalk:$1[facing=south]"; c "fill $((40-$3)) -61 $(($2-$4)) 39 -61 $(($2+$4)) riftwalk:rift_frame"; c "fill 41 -61 $(($2-$4)) $((40+$3)) -61 $(($2+$4)) riftwalk:rift_frame"; c "fill 40 -61 $(($2-$4)) 40 -61 $(($2-1)) riftwalk:rift_frame"; c "fill 40 -61 $(($2+1)) 40 -61 $(($2+$4)) riftwalk:rift_frame"; done
W="0 -60 60"; for p in "-8 52" "8 52" "8 68" "-8 68"; do set -- $p; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
c "setblock 96 -61 0 riftwalk:rift_power_port" 1; c "setblock 60 -60 -40 riftwalk:rift_lance" 1
i=0; for b in rift_estop rift_breaker rift_gauge rift_display rift_scanner rift_anchor; do c "setblock $((34+i)) -60 8 riftwalk:$b" 0.4; i=$((i+2)); done; c "setblock 46 -61 0 riftwalk:rift_signal_port"
D="0 -60 0"; G="40 -60 0"; S="90 -60 0"
echo "== A generator link inputs"; c "riftwalk link $G" 1; last 600
c "data merge block $D {Energy:2000000}"; c "data merge block $G {Energy:2000000}"; c "riftwalk link $D open 15" 2; c "riftwalk link $D caps 15"; c "riftwalk link $D ignite 15" 30
echo "== L small control blocks beside the Generator (Destabilizer running)"; i=0; for b in estop breaker gauge display scanner anchor; do c "data get block $((34+i)) -60 8" 0.8; echo "$b: $(last 230)"; i=$((i+2)); done; c "data get block 46 -61 0" 0.8; echo "signal port: $(last 200)"
cam "40 -55 16" "39 -60 8"; shot "control blocks row" ""
echo "== A cold-coil burst"; for k in interlock safety bypass; do c "riftwalk link $G $k 0" 0.8; echo "  $k 0 -> $(last 120)"; done
c 'data merge block 40 -60 0 {TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d,CoilCharge:0.0f,CoilsOn:0b}'; cam "56 -52 -14" "40 -55 -2"; c "riftwalk link $G pumps 15" 1; c "riftwalk link $G open 15" 2; shot "G open asked with cold coils +2s" "$(q "$G" State) burst=$(q "$G" BurstAt) $(q "$G" Status)"; c "riftwalk link $G open 0" 1
echo "== B adrift"; c "riftwalk link $G precharge 15" 30; c "riftwalk link $G open 15" 1; for i in $(seq 40); do sleep 2; [ "$(q "$G" State)" = '"OPEN"' ] && break; done
c "summon minecraft:item 6.5 -58 6.5 {Item:{id:\"minecraft:diamond\",count:1},PickupDelay:32767,Tags:[\"adr\"]}" 4; c "data get entity @e[tag=adr,limit=1] NoGravity" 1; echo "item in the field: NoGravity=$(last 90)"; c "data get entity @e[tag=adr,limit=1] Pos" 1; echo "  pos $(last 120)"
c "summon minecraft:cow 5.5 -60 -5.5 {Tags:[\"anm\"],NoAI:1b}" 8; c "data get entity @e[tag=anm,limit=1] active_effects" 1; echo "cow in the field after 8 s: $(last 160)"; c "riftwalk link $G open 0" 1
echo "== D,E spire"; c "data merge block $S {Energy:4000000}"; for k in pylons prime iris align arm; do c "riftwalk link $S $k 15" 5; done; c "riftwalk link $S throttle 15" 8; c "data merge block $S {TargetDim:\"minecraft:the_nether\",TX:300.5d,TZ:300.5d}" 1; c "riftwalk link $S open 0"; c "riftwalk link $S open 15" 5
for i in $(seq 50); do sleep 2; [ "$(q "$S" State)" = '"OPEN"' ] && break; done; sleep 15
echo "spire ports=$(q "$S" Ports) inrate=$(q "$S" InRate) energy=$(q "$S" Energy)"; c "data get block 96 -61 0" 1; echo "  port: $(last 200)"
cam "130 -38 34" "90 -30 0"; c "data merge block $S {Strain:999999.0f}" 4; shot "S overload +4s" "$(q "$S" State) over=$(q "$S" Overload) $(q "$S" Status)"; sleep 10; shot "S overload +14s" "$(q "$S" State) over=$(q "$S" Overload) $(q "$S" Status)"; sleep 20; shot "S overload +34s" "$(q "$S" State) over=$(q "$S" Overload) burnt=$(q "$S" Burnt) $(q "$S" Status)"; sleep 30; shot "S +64s" "$(q "$S" State) over=$(q "$S" Overload) burnt=$(q "$S" Burnt) $(q "$S" Status)"
echo "== F,G gates"; A="40 -61 60"; B="40 -61 90"; BG="40 -61 122"; p(){ c "data merge block $1 {TestPress:\"$2\"}" ${3:-1}; }
for x in "$A" "$B" "$BG"; do c "data merge block $x {Energy:1900000}"; p "$x" power_on 2; done; sleep 14
cam "62 -50 150" "40 -50 122"; shot "Supersized gate powered (day)" "$(q "$BG" State) formed=$(q "$BG" Formed)"; cam "40.5 -54 142" "40.5 -52 122"; shot "Supersized gate front" ""; cam "55 -57 132" "47 -58 126"; shot "Supersized gate, desk corner close" ""; cam "27 -57 132" "33 -58 126"; shot "Supersized gate, other corner close" ""
p "$A" next 1.5; p "$A" link_on 4; for i in $(seq 40); do sleep 2; [ "$(q "$A" State)" = '"LINKED"' ] && break; done; echo "A dest=$(q "$A" DestPos) state=$(q "$A" State) partner state B=$(q "$B" State) BG=$(q "$BG" State)"
c "data merge block $A {TestField:3}" 12; p "$A" open 3; for i in $(seq 60); do sleep 2; [ "$(q "$A" State)" = '"OPEN"' ] && break; done
cam "51 -55 73" "40 -55 60"; c "data merge block $A {Strain:0.7f}" 3; shot "G strain 0.7 +3s (vent?)" "$(q "$A" State) vent=$(q "$A" Venting) strain=$(q "$A" Strain)"; sleep 4; shot "G vent +7s" "vent=$(q "$A" Venting) strain=$(q "$A" Strain)"
p "$A" walkway 3; c "gamemode survival Tester"; c "tp Tester 40.5 -60 62.5 180 0" 2; c "tp Tester 40.5 -60 60.6 180 0" 4; c "data get entity Tester Dimension" 1; echo "player stepped into the gate with LANE on: $(last 120)"; c "data get entity Tester Pos" 1; echo "  $(last 120)"
p "$A" seal 4; echo "SEAL pressed with the player in the lane: A=$(q "$A" State) status=$(q "$A" Status)"; p "$A" power_off 4; echo "POWER off pressed: A=$(q "$A" State)"
shot "inside the lane (player view)" ""; c "execute in minecraft:overworld run tp Tester 40.5 -50 80" 3; c "gamemode spectator Tester"
echo "== I ward pylon faults"; c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 14; c "riftwalk link $W ward_fields 15" 3
cam "17 -52 79" "0 -57 60"; c "data merge block -8 -60 52 {Load:1.1f}" 2; shot "W pylon load 1.1, HOLD off +2s (trip)" "trip=$(q "$W" TripAt) pylon load=$(q "-8 -60 52" Load) mains=$(q "$W" Mains)"; sleep 5; shot "W +7s" "closed=$(q "$W" Closed) fields=$(q "$W" Fields)"
c "riftwalk link $W ward_reset 15" 2; c "riftwalk link $W ward_link 15" 1; c "data merge block $W {TestLink:1b}" 14; c "riftwalk link $W ward_fields 15" 2; c "riftwalk link $W ward_hold 15" 2; c "data merge block -8 -60 52 {Load:1.5f}" 3; shot "W pylon load 1.5, HOLD on +3s (burn)" "over=$(q "-8 -60 52" OverAt) hold=$(q "$W" Hold)"; sleep 10; shot "W +13s" "pylon: $(c "data get block -8 -60 52" 0.8; last 160)"; sleep 15; shot "W +28s" "closed=$(q "$W" Closed)"
echo "== J,K lance"; c "summon minecraft:cow 60.5 -60 -90.5 {NoAI:1b,Tags:[\"open\"]}"; c "fill 68 -56 -92 72 -56 -88 minecraft:stone"; c "fill 68 -57 -92 72 -57 -88 minecraft:stone"; c "fill 68 -58 -92 72 -58 -88 minecraft:stone"; c "summon minecraft:cow 70.5 -60 -90.5 {NoAI:1b,Tags:[\"roof\"]}"
cam "60.5 -40 -70" "60.5 -60 -90.5" 3; c "execute as Tester at Tester anchored eyes run riftwalk testlance" 14; c "execute if entity @e[tag=open]" 1; echo "cow in the open after a strike on it: $(last 60)"
cam "70.5 -40 -70" "70.5 -55.5 -90.5" 3; c "execute as Tester at Tester anchored eyes run riftwalk testlance" 3; shot "X strike on a stone roof +3s" ""; sleep 11; c "execute if entity @e[tag=roof]" 1; echo "cow under a 3-block stone roof after a strike on the roof: $(last 60)"; c "execute if block 70 -56 -90 minecraft:stone" 1; echo "  roof block still there: $(last 60)"
c "gamemode creative Tester"; c "tp Tester 62.5 -60 -39.5 facing 60.5 -59.5 -39.5" 3; python3 x.py btn 3; sleep 3; shot "Lance block right-clicked" "$(c "data get block 60 -60 -40" 0.8; last 200)"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b6_*.png'))
for k in range(0,len(fs),12):
    S=Image.new('RGB',(427*4,240*3))
    for i,f in enumerate(fs[k:k+12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
    S.save(f'b6s{k//12}.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B6 DONE

#!/bin/bash
# b2.sh <jar>: check-list batch 2. Rift Spire and two Rift Gates, every stage, spectator camera, server state beside each still.
cd /home/claude/client/lab; rm -f b2_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-60; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b2_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
cam(){ c "tp Tester $1 facing $2" ${3:-4}; }
S="90 -60 0"; ss(){ echo "S: $(q "$S" State) strain=$(q "$S" Strain) over=$(q "$S" Overload) $(q "$S" Status)"; }
c "gamemode spectator Tester"; c "time set 12600"; c "gamerule doDaylightCycle false"; c "forceload add 20 40 60 100"
# gates built now so they have time to form
for z in 60 90; do c "fill 33 -61 $((z-3)) 47 -47 $((z+3)) minecraft:air" 1; c "setblock 40 -61 $z riftwalk:rift_gate[facing=south]"; c "fill 33 -61 $((z-3)) 39 -61 $((z+3)) riftwalk:rift_frame"; c "fill 41 -61 $((z-3)) 47 -61 $((z+3)) riftwalk:rift_frame"; c "fill 40 -61 $((z-3)) 40 -61 $((z-1)) riftwalk:rift_frame"; c "fill 40 -61 $((z+1)) 40 -61 $((z+3)) riftwalk:rift_frame"; done
c "data merge block $S {Energy:4000000}"
cam "112 -52 22" "90 -46 0"; shot "S idle" "$(ss)"
c "riftwalk link $S pylons 15" 6; shot "S pylons +6s" "$(ss)"; c "riftwalk link $S prime 15" 6; c "riftwalk link $S iris 15" 5; shot "S prime, iris" "$(ss)"
c "riftwalk link $S align 15" 6; c "riftwalk link $S arm 15" 5; c "riftwalk link $S throttle 15" 10; shot "S aligned, armed, throttle" "$(ss)"
c "data merge block $S {TargetDim:\"minecraft:the_nether\",TX:300.5d,TZ:300.5d}" 2; c "riftwalk link $S open 0"; c "riftwalk link $S open 15" 6
cam "130 -38 34" "90 -30 0"; shot "S run-up +10s" "$(ss)"; sleep 15; shot "S run-up +28s" "$(ss)"
for i in $(seq 50); do sleep 2; [ "$(q "$S" State)" = '"OPEN"' ] && break; done; sleep 4; shot "S tear open (wide)" "$(ss)"
cam "104 -56 10" "90 -40 0"; shot "S tear from the foot" "$(ss)"
cam "92.5 -58 2.5" "90 -10 0"; shot "S under the tear, looking up" "$(ss)"
cam "130 -38 34" "90 -30 0"; c "data merge block $S {Strain:0.99f}" 6; shot "S strain forced high +6s" "$(ss)"; sleep 14; shot "S +20s" "$(ss)"; sleep 25; shot "S +45s" "$(ss)"
c "riftwalk link $S open 0" 8; shot "S closing +8s" "$(ss)"; sleep 20; shot "S after close" "$(ss)"
# ---- gates ----
A="40 -61 60"; B="40 -61 90"; p(){ c "data merge block $1 {TestPress:\"$2\"}" ${3:-1}; }; gs(){ echo "A: $(q "$A" State) strain=$(q "$A" Strain) | B: $(q "$B" State)"; }
cam "51 -55 73" "40 -55 60"; c "data merge block $A {Energy:1900000}"; c "data merge block $B {Energy:1900000}"; shot "G off" "$(gs) formed=$(q "$A" Formed)"
p "$A" power_on 3; p "$B" power_on 3; shot "G powering +6s" "$(gs)"; sleep 12; shot "G idle" "$(gs)"
p "$A" next 1.5; p "$A" link_on 4; shot "G linking +4s" "$(gs)"; for i in $(seq 40); do sleep 2; [ "$(q "$A" State)" = '"LINKED"' ] && break; done; shot "G linked" "$(gs)"
c "data merge block $A {TestField:3}" 12; p "$A" open 3; shot "G opening +3s" "$(gs)"; for i in $(seq 60); do sleep 2; [ "$(q "$A" State)" = '"OPEN"' ] && break; done; shot "G open" "$(gs)"
cam "40.5 -57 70" "40.5 -56 60"; shot "G open, straight on" "$(gs)"
c "summon minecraft:pig 40.5 -60 61.6 {Motion:[0.0d,0.0d,-0.6d]}" 4; c "execute if entity @e[type=minecraft:pig,x=30,y=-62,z=84,dx=20,dy=8,dz=12]" 1; echo "pig at far gate: $(tail -1 server.log | cut -c34-110)"
p "$A" walkway 3; shot "G walkway (LANE)" "$(gs) lane=$(q "$A" TrackMode)"
c "data merge block $A {Strain:0.85f}" 5; shot "G strain 0.85 +5s (ease)" "$(gs)"; c "data merge block $A {Strain:1.0f}" 5; shot "G strain 1.0 +5s" "$(gs)"; sleep 12; shot "G +17s" "$(gs)"
p "$A" safety_off 1; c "data merge block $A {Energy:1900000}"; p "$A" reset 4; shot "G reset +4s" "$(gs)"; sleep 20; shot "G +24s" "$(gs)"
p "$A" power_off 6; shot "G power off +6s" "$(gs)"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b2_*.png'))
for k in range(0,len(fs),12):
    S=Image.new('RGB',(427*4,240*3))
    for i,f in enumerate(fs[k:k+12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
    S.save(f'b2s{k//12}.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B2 DONE

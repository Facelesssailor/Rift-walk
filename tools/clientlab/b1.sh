#!/bin/bash
# b1.sh <jar>: check-list batch 1. Destabilizer and Generator stages, close up, with the server's state beside each still.
cd /home/claude/client/lab; rm -f b1_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
q(){ c "data get block $1 -60 0 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-80; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b1_$(printf %02d $n) >/dev/null; echo "[$n] $1 | D: On=$(q 0 On) Str=$(q 0 Strength) | G: $(q 40 State) $(q 40 Status)"; }
cam(){ c "tp Tester $1 facing $2" ${3:-4}; }
c "gamemode spectator Tester"; c "time set 12600"; c "gamerule doDaylightCycle false"
c "data merge block 0 -60 0 {Energy:2000000}"; c "data merge block 40 -60 0 {Energy:2000000}"
cam "6.5 -58 6.5" "0 -57.5 0"; shot "D idle"
c "riftwalk link 0 -60 0 open 15" 3; c "riftwalk link 0 -60 0 caps 15" 3; shot "D cage open, caps"
c "riftwalk link 0 -60 0 ignite 15" 6; shot "D igniting +6s"; sleep 22; shot "D running +28s (close)"
cam "4.5 -58 0.5" "0 -57 0.5"; shot "D core and laser close"
cam "0.5 -50 42" "0 -54 0"; shot "D field from 40 blocks"
cam "3.5 -58 3.5" "60 -40 -20"; shot "inside field looking out"
cam "47 -57 7" "42 -58 2"; c "riftwalk link 40 -60 0 pumps 15" 4; shot "G pumps +4s"
cam "48 -56 8" "43 -57 4"; c "riftwalk link 40 -60 0 precharge 15" 8; shot "G precharge +8s"; sleep 20; shot "G precharged"
c 'data merge block 40 -60 0 {TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}'
cam "50.5 -52 -9" "40.5 -54 -8"; c "riftwalk link 40 -60 0 open 15" 3; shot "G charging +3s (head, side on)"; sleep 2.5; shot "G charging +6s"; sleep 2.5; shot "G charging +9s"; sleep 3; shot "G charging +12s"
for i in $(seq 30); do sleep 2; c "data get block 40 -60 0 State" 0.4; tail -1 server.log | grep -q '"OPEN"' && break; done
cam "51 -54 -24" "40 -54 -13"; shot "G rift open (front quarter)"
c "riftwalk link 40 -60 0 open 0" 2; shot "G closing +2s"; sleep 6; shot "G closing +8s"; sleep 12; shot "G after close"
c "riftwalk link 40 -60 0 open 15" 1; for i in $(seq 40); do sleep 2; c "data get block 40 -60 0 State" 0.4; tail -1 server.log | grep -q '"OPEN"' && break; done
cam "56 -52 -14" "40 -55 -2"; c "data merge block 40 -60 0 {Overload:1b}" 4; shot "G overload +4s"; sleep 8; shot "G overload +12s"
c "data merge block 40 -60 0 {OverloadTicks:99999}" 2; shot "G meltdown +2s"; sleep 6; shot "G meltdown +8s"; sleep 20; shot "G wreck +28s"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b1_*.png'))
for k in range(0,len(fs),12):
    S=Image.new('RGB',(427*4,240*3))
    for i,f in enumerate(fs[k:k+12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
    S.save(f'b1s{k//12}.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; grep -i "exception\|error" client.log | grep -i riftwalk | head -3 | cut -c1-200; echo B1 DONE

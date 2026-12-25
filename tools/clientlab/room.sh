#!/bin/bash
# room.sh <jar>: control room built with Destabilizer + Generator running; four scouting stills (rm1..4.png)
cd /home/claude/client/lab; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
c "forceload add -5 -100 80 -30" 3; c "fill 36 -60 -90 70 -51 -51 minecraft:air" 1; c "setblock 40 -57 -60 riftwalk:control_room_core"; c 'data merge block 40 -57 -60 {TestBuild:"north"}' 4
c "data merge block 0 -60 0 {Energy:2000000}"; c "data merge block 40 -60 0 {Energy:2000000}"; c "data merge block 90 -60 0 {Energy:4000000}"
c "riftwalk link 0 -60 0 open 15" 2; c "riftwalk link 0 -60 0 caps 15"; c "riftwalk link 40 -60 0 pumps 15"; c "riftwalk link 40 -60 0 precharge 15" 4; c "riftwalk link 0 -60 0 ignite 15" 30
c "time set 13000"; python3 x.py key F1
rat(){ echo "$((40+$1-3)) $((-58+$2)) $((-58-$3))"; }
i=0; for v in "12 3 2 12 0 18" "12 1 9 12 2 18" "3 3 3 20 -1 16" "13 0 16 11 2 2"; do set -- $v; i=$((i+1)); c "tp Tester $(rat $1 $2 $3) facing $(rat $4 $5 $6)" 6; ./lab.sh shot rm$i >/dev/null; done
python3 -c "
from PIL import Image
S=Image.new('RGB',(854*2,480*2))
for i in range(4): S.paste(Image.open(f'rm{i+1}.png'),(854*(i%2),480*(i//2)))
S.resize((1280,720)).save('rm.png')"
echo ROOM DONE

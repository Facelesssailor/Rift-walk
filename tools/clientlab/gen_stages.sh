#!/bin/bash
# gen_stages.sh <jar>: the Generator's closing, emergency stop and overload-to-wreck, photographed with the server's state beside each
cd /home/claude/client/lab; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
st(){ c "data get block 40 -60 0 State" 0.8; s=$(tail -1 server.log | grep -o '"[A-Z_]*"$'); c "data get block 40 -60 0 Status" 0.8; echo "$1 state=$s status=$(tail -1 server.log | sed 's/.*block data: //' | cut -c1-90)"; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot gs$n >/dev/null; st "shot$n $1"; }
open_rift(){ c "data merge block 0 -60 0 {Energy:2000000}"; c "data merge block 40 -60 0 {Energy:2000000}"; c "riftwalk link 40 -60 0 open 0"; c "riftwalk link 40 -60 0 pumps 15"; c "riftwalk link 40 -60 0 precharge 0" 1; c "riftwalk link 40 -60 0 precharge 15" 28
  c 'data merge block 40 -60 0 {TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}'; c "riftwalk link 40 -60 0 open 15" 1; for i in $(seq 40); do sleep 2; c "data get block 40 -60 0 State" 0.5; tail -1 server.log | grep -q '"OPEN"' && break; done; }
c "data merge block 0 -60 0 {Energy:2000000}"; c "riftwalk link 0 -60 0 open 15" 2; c "riftwalk link 0 -60 0 caps 15"; c "riftwalk link 0 -60 0 ignite 15" 30
c "time set 12800"; c "tp Tester 52.5 -54 -11.5 facing 40 -55 -1" 3; python3 x.py key F1
open_rift; shot "rift open"
c "riftwalk link 40 -60 0 open 0" 1.5; shot "closing +2s"; sleep 4; shot "closing +7s"; sleep 12; shot "after close"
open_rift; c "riftwalk link 40 -60 0 estop 15" 1.5; shot "estop +2s"; sleep 5; shot "estop +8s"; c "riftwalk link 40 -60 0 estop 0" 1
c "data get block 40 -60 0 EStop" 1; sleep 35
open_rift; st "before overload"; c "execute as Tester positioned 40 -60 0 run riftwalk testoverload 14" 2; tail -1 server.log | cut -c1-160; shot "overload +3s"; sleep 6; shot "overload +10s"; sleep 7; shot "overload +17s (after the limit)"; sleep 15; shot "wreck +32s"
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('gs[0-9]*.png'),key=lambda f:int(f[2:-4])); S=Image.new('RGB',(427*4,240*3))
for i,f in enumerate(fs[:12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
S.save('gs.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; grep -c -i "exception" client.log; echo STAGES DONE

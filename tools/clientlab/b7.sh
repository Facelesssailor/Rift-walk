#!/bin/bash
# b7.sh <jar>: Spire overload with a (non-spectator) player near, and the Lance's screen
cd /home/claude/client/lab; rm -f b7_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-70; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b7_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
S="90 -60 0"; c "time set 6000"; c "gamerule doDaylightCycle false"; c "setblock 60 -60 -40 riftwalk:rift_lance" 1
c "gamemode creative Tester"; c "tp Tester 62.5 -60 -39.5 facing 60.5 -61.2 -39.5" 3; python3 x.py btn 3; sleep 3; shot "Lance block right-clicked (creative, 2 blocks away)" ""; python3 x.py key Escape; sleep 1
c "data merge block $S {Energy:4000000}"; for k in pylons prime iris align arm; do c "riftwalk link $S $k 15" 5; done; c "riftwalk link $S throttle 15" 8; c "data merge block $S {TargetDim:\"minecraft:the_nether\",TX:300.5d,TZ:300.5d}" 1; c "riftwalk link $S open 0"; c "riftwalk link $S open 15" 5
c "tp Tester 130 -60 34 facing 90 -20 0" 2
for i in $(seq 50); do sleep 2; [ "$(q "$S" State)" = '"OPEN"' ] && break; done; sleep 6
ss(){ echo "$(q "$S" State) over=$(q "$S" Overload) strain=$(q "$S" Strain) burnt=$(q "$S" Burnt) $(q "$S" Status)"; }
c "data merge block $S {Strain:999999.0f}" 3; shot "S strain forced, player near +3s" "$(ss)"; for t in 10 20 35 50 70 95; do sleep $((t>20?15:8)); shot "S overload ~+${t}s" "$(ss)"; done
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b7_*.png')); S=Image.new('RGB',(427*4,240*2))
for i,f in enumerate(fs[:8]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
S.save('b7s.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B7 DONE

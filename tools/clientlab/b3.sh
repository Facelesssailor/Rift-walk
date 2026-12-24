#!/bin/bash
# b3.sh <jar>: check-list batch 3. Ward, Chrono Loom, Courier Bays, Rift Lance.
cd /home/claude/client/lab; rm -f b3_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-70; }
n=0; shot(){ n=$((n+1)); ./lab.sh shot b3_$(printf %02d $n) >/dev/null; echo "[$n] $1 | $2"; }
cam(){ c "tp Tester $1 facing $2" ${3:-4}; }
c "gamemode spectator Tester"; c "time set 12600"; c "gamerule doDaylightCycle false"; c "gamerule doMobSpawning false"; c "forceload add -20 40 110 80"; c "forceload add 120 -30 140 0"
# ---- build everything first ----
W="0 -60 60"; for p in "-8 52" "8 52" "8 68" "-8 68"; do set -- $p; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 2
L="90 -60 60"; c "fill 84 -61 54 96 -61 66 riftwalk:rift_frame" 1; c "setblock 90 -61 66 riftwalk:rift_power_port"; c "setblock $L riftwalk:chrono_loom" 2
CA="130 -60 -12"; CB="130 -60 -22"; for z in -12 -22; do c "setblock 130 -60 $z riftwalk:rift_courier"; c "fill 127 -61 $((z-3)) 133 -61 $((z+3)) riftwalk:rift_frame"; done; sleep 14
# ---- ward ----
ws(){ echo "W: mains=$(q "$W" Mains) layers=$(q "$W" Layers) ring=$(q "$W" Ring) $(q "$W" Status)"; }
cam "17 -52 79" "0 -57 60"; shot "W placed, off" "$(ws)"
c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; shot "W mains on" "$(ws)"
c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 5; shot "W linking +7s" "$(ws)"; sleep 9; shot "W ring closed" "$(ws)"
for k in ward_rifts ward_time ward_fields; do c "riftwalk link $W $k 15" 3; done; shot "W three layers up" "$(ws)"
c "riftwalk link $W ward_intruders 15" 3; c "summon minecraft:husk 0.5 -60 63.5 {NoAI:1b,PersistenceRequired:1b}" 1; shot "W intruders: husk inside +1s" "$(ws)"; sleep 8; c "execute if entity @e[type=minecraft:husk,x=-7,y=-62,z=53,dx=14,dy=6,dz=14]" 1; shot "W intruders +9s" "husk still inside: $(tail -1 server.log | cut -c60-110)"
cam "-5 -58 55" "-8 -55 52"; shot "W pylon close" "$(ws)"; c "kill @e[type=minecraft:husk]"; c "riftwalk link $W ward_mains 0" 5; cam "17 -52 79" "0 -57 60"; shot "W mains off +5s" "$(ws)"
# ---- loom ----
ls_(){ echo "L: formed=$(q "$L" Formed) $(q "$L" State) strain=$(q "$L" Strain) core=$(q "$L" CoreLife) tore=$(q "$L" Tore)"; }
cam "107 -49 77" "90 -49 60"; shot "L idle" "$(ls_)"
c "data merge block $L {Energy:4000000,CoreLife:36000,Spin:1b,Radius:40.0f,Mode:0}" 5; shot "L spinning +5s" "$(ls_)"; sleep 12; shot "L spun +17s" "$(ls_)"
c "data merge block $L {State:\"WOVEN\",Engage:1b}" 6; shot "L woven, engaged" "$(ls_)"
cam "150 -34 100" "90 -50 60"; shot "L field from outside" "$(ls_)"
cam "107 -49 77" "90 -49 60"; c "data merge block $L {Strain:1.0f}" 5; shot "L strain forced 1.0 +5s" "$(ls_)"; sleep 10; shot "L +15s" "$(ls_)"
c "data merge block $L {Engage:0b,Spin:0b}" 8; shot "L spin-down +8s" "$(ls_)"
# ---- courier ----
t(){ c "data get block $1 Tube.$2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-40; }
cam "142 -54 -5" "130 -55 -17"; shot "C two bays" "A formed=$(t "$CA" Formed) B formed=$(t "$CB" Formed)"
c "data merge block $CA {Tube:{Energy:900000,PowerOn:1b}}"; c "data merge block $CB {Tube:{Energy:900000,PowerOn:1b}}" 2
DEST=$(python3 -c "x,y,z=130,-60,-22; v=((x&0x3FFFFFF)<<38)|((z&0x3FFFFFF)<<12)|(y&0xFFF); print(v-(1<<64) if v>=1<<63 else v)")
c "data merge block $CA {Items:[{Slot:0b,id:\"minecraft:diamond\",count:3}],DestDim:\"minecraft:overworld\",DestPos:${DEST}L}"; c "data merge block $CA {ForceSend:1b}" 2
for i in 1 2 3 4 5 6 7; do shot "C send +$((i*4-2))s" "A=$(t "$CA" Stage) B=$(t "$CB" Stage)"; sleep 2.3; done
sleep 20; shot "C after" "A=$(t "$CA" Stage) B=$(t "$CB" Stage) B items: $(q "$CB" Items | cut -c1-60)"
# ---- lance ----
cam "60 -40 -60" "60 -60 -100" 3; c "execute as Tester at Tester anchored eyes run riftwalk testlance" 2; echo "lance: $(tail -1 server.log | cut -c34-150)"; shot "X lance +2s" ""; sleep 3; shot "X lance +5s" ""; sleep 4; shot "X lance +9s" ""; sleep 6; shot "X lance +15s" ""
python3 - <<'PY'
from PIL import Image
import glob
fs=sorted(glob.glob('b3_*.png'))
for k in range(0,len(fs),12):
    S=Image.new('RGB',(427*4,240*3))
    for i,f in enumerate(fs[k:k+12]): S.paste(Image.open(f).resize((427,240)),(427*(i%4),240*(i//4)))
    S.save(f'b3s{k//12}.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD; echo B3 DONE

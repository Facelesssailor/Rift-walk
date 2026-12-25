#!/bin/bash
# b14.sh <jar>: INTRUDERS with the difficulty on easy (the lab's peaceful setting removes hostile mobs by itself): on the ground and up the wall
cd /home/claude/client/lab; rm -f b14_*.png; ./start.sh "$1" >/dev/null 2>&1 </dev/null
c(){ ./lab.sh c "$1"; sleep ${2:-0.6}; }
last(){ tail -1 server.log | sed 's/^[^]]*\] \[[^]]*\] \[[^]]*\]: //' | cut -c1-${1:-150}; }
q(){ c "data get block $1 $2" 0.7; tail -1 server.log | sed 's/.*block data: //' | cut -c1-90; }
c "gamemode spectator Tester"; c "time set 6000"; c "gamerule doMobSpawning false"; c "difficulty easy"; c "forceload add 40 -10 100 40"
W="68 -60 10"; for p in "62 4" "74 4" "74 16" "62 16"; do set -- $p; c "setblock $1 -60 $2 riftwalk:ward_pylon" 0.4; done; c "setblock $W riftwalk:ward_console" 1
c "data merge block $W {Energy:400000}"; c "riftwalk link $W ward_mains 15" 6; c "riftwalk link $W ward_link 15" 2; c "data merge block $W {TestLink:1b}" 16; c "riftwalk link $W ward_intruders 15" 3
echo "ward: closed=$(q "$W" Closed)"; c "tp Tester 80 -54 22 facing 68 -59 10" 3
c "summon minecraft:husk 66.5 -60 8.5 {PersistenceRequired:1b,Tags:[\"g\"]}" 0.5
for y in 80 95 110; do c "summon minecraft:husk 66.5 $y 8.5 {NoGravity:1b,PersistenceRequired:1b,Tags:[\"h$y\"]}" 0.5; done
./lab.sh shot b14_01 >/dev/null; sleep 12; ./lab.sh shot b14_02 >/dev/null
c "data get entity @e[tag=g,limit=1] Pos" 0.8; echo "ground husk put at 66.5 -60 8.5 (ring is x 62..74, z 4..16): $(last 120 | sed 's/.*data: //')"
for y in 80 95 110; do c "data get entity @e[tag=h$y,limit=1] Pos" 0.8; echo "husk put at 66.5 $y 8.5 (wall top y 100): $(last 120 | sed 's/.*data: //')"; done
./lab.sh down >/dev/null 2>&1; echo B14 DONE

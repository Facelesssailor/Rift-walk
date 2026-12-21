#!/bin/bash
# start.sh <jar>: server + three machines + client joined, creative, noon
cd /home/claude/client/lab
./lab.sh up "$1"; for i in $(seq 60); do sleep 3; grep -q "Done (" server.log && break; done
./lab.sh c "forceload add -32 -32 120 32"; ./lab.sh c "gamerule doDaylightCycle false"; ./lab.sh c "time set 6000"; ./lab.sh c "difficulty peaceful"; ./lab.sh c "defaultgamemode creative"; ./lab.sh c "gamerule doWeatherCycle false"
for spec in "0 2 rift_destabilizer" "40 6 rift_projector" "90 6 rift_spire"; do set -- $spec; ./lab.sh c "fill $(($1-$2)) -61 -$2 $(($1+$2)) -61 $2 riftwalk:rift_frame"; sleep 1; ./lab.sh c "setblock $1 -60 0 riftwalk:$3"; done
./lab.sh client; for i in $(seq 100); do sleep 3; grep -q "joined the game" server.log && break; done
sleep 25; ./lab.sh c "op Tester"; ./lab.sh c "gamemode creative Tester"; grep -c "joined the game" server.log

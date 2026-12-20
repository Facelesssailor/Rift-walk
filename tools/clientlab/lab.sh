#!/bin/bash
# client lab: one server and one real client on a virtual screen. Never while a test run holds test.lock.
L=/home/claude/client/lab
case "$1" in
 up)   # up <riftwalk jar>
   [ -e /home/claude/logs/test.lock ] && { echo "test.lock held"; exit 1; }
   touch /home/claude/logs/test.lock
   pkill -9 -f bootstraplauncher; sleep 1
   rm -f /home/claude/srv/mods/riftwalk-*.jar /home/claude/srv/mods/rw*.jar /home/claude/client/game/mods/*.jar
   cp "$2" /home/claude/srv/mods/rw310.jar
   cp /mnt/user-data/uploads/mods/Patchouli-1.21.1-93-NEOFORGE.jar /home/claude/srv/mods/
   cp /home/claude/srv/mods/*.jar /home/claude/client/game/mods/
   rm -rf /home/claude/srv/world; rm -f $L/in; mkfifo $L/in
   (tail -f $L/in | /home/claude/srv/run2.sh > $L/server.log 2>&1 &)
   ;;
 client) /home/claude/client/run_client.sh $L/client.log --quickPlayMultiplayer localhost:25599 ;;
 c)    shift; echo "$*" > $L/in ;;
 shot) DISPLAY=:77 import -window root $L/$2.png; echo $L/$2.png ;;
 down) pkill -9 -f bootstraplauncher; pkill -f "tail -f $L/in"; rm -f /home/claude/srv/mods/Patchouli*.jar /home/claude/logs/test.lock; echo down ;;
esac

#!/bin/bash
# smoke.sh <jar>: a real client opens the guide book (every entry, every page) and every Ponder scene.
# Prints SMOKE PASS / SMOKE FAIL and leaves contact sheets smoke_book.png and smoke_ponder.png to look at.
cd /home/claude/client/lab; rm -f sb_*.png sp_*_*.png /home/claude/client/game/crash-reports/*
./start.sh "$1" >/dev/null
alive(){ pgrep -f forgeclient >/dev/null; }
go(){ python3 x.py click $1 $2; sleep 2.2; }
./lab.sh c 'give Tester patchouli:guide_book[patchouli:book="riftwalk:field_manual"]'; sleep 3; python3 x.py btn 3; sleep 4
for cat in 474 520; do for ey in 146 168 190; do
  go $cat 162; go 520 $ey; DISPLAY=:77 import -window root sb_${cat}_${ey}.png
  for i in 1 2 3 4 5 6 7; do go 690 417; done
  for i in 1 2 3 4 5 6 7 8 9 10; do go 426 417; done
  alive || { echo "SMOKE FAIL: client died in the guide book ($cat $ey)"; ls /home/claude/client/game/crash-reports; exit 1; }
done; done
python3 x.py key Escape; sleep 1; ./lab.sh c "clear Tester"
i=1; for it in rift_projector rift_gate rift_spire chrono_loom rift_destabilizer rift_courier ward_pylon rift_lance control_room_core; do ./lab.sh c "give Tester riftwalk:$it"; done; sleep 2
for i in 1 2 3 4 5 6 7 8 9; do ./ponder.sh $i sp_$i 45 >/dev/null; alive || { echo "SMOKE FAIL: client died in Ponder scene $i"; exit 1; }; done
python3 - <<'PY'
from PIL import Image,glob
PY
python3 - <<'PY'
from PIL import Image
import glob
def sheet(files,out,cols=3):
    ims=[Image.open(f).resize((427,240)) for f in files]; rows=(len(ims)+cols-1)//cols
    W=Image.new('RGB',(427*cols,240*rows))
    for i,im in enumerate(ims): W.paste(im,((i%cols)*427,(i//cols)*240))
    W.save(out)
sheet(sorted(glob.glob('sb_*.png')),'smoke_book.png'); sheet(sorted(glob.glob('sp_*_1.png')),'smoke_ponder.png')
PY
E=$(grep -c "riftwalk.*Exception\|Exception.*riftwalk" client.log)
echo "SMOKE PASS: guide book and nine Ponder scenes, client alive; riftwalk exceptions in client log: $E"

#!/bin/bash
# pages.sh <jar>: every guide book page as a picture (bk0.png, bk1.png ...) and the Loom Ponder at six moments (lm.png)
cd /home/claude/client/lab; rm -f bk_*.png lm_*.png bk[0-9].png
./start.sh "$1" >/dev/null 2>&1 </dev/null
go(){ python3 x.py click $1 $2; sleep 2; }
./lab.sh c 'give Tester patchouli:guide_book[patchouli:book="riftwalk:field_manual"]'; sleep 3; python3 x.py btn 3; sleep 4
for cat in 474 520; do for ey in 146 168 190; do go $cat 162; go 520 $ey
  for i in 0 1 2 3 4 5 6 7; do DISPLAY=:77 import -window root -crop 560x370+147+55 bk_${cat}_${ey}_$i.png; go 690 417; done
  for i in 1 2 3 4 5 6 7 8 9 10; do go 426 417; done; done; done
python3 x.py key Escape; sleep 1; ./lab.sh c "clear Tester"; ./lab.sh c "give Tester riftwalk:chrono_loom"; sleep 2
./ponder.sh 1 lm 41 43 45 47 49 51 >/dev/null
python3 - <<'PY'
import glob,hashlib
from PIL import Image
seen=set(); fs=[]
for f in sorted(glob.glob('bk_*.png')):
    h=hashlib.md5(Image.open(f).tobytes()).hexdigest()
    if h not in seen: seen.add(h); fs.append(f)
print('pages',len(fs))
for k in range(0,len(fs),9):
    S=Image.new('RGB',(560*3,370*3))
    for i,f in enumerate(fs[k:k+9]): S.paste(Image.open(f),(560*(i%3),370*(i//3)))
    S.save(f'bk{k//9}.png')
fs=sorted(glob.glob('lm_*.png')); S=Image.new('RGB',(854*2,480*3))
for i,f in enumerate(fs): S.paste(Image.open(f),(854*(i%2),480*(i//2)))
S.resize((1024,864)).save('lm.png')
PY
pgrep -f forgeclient >/dev/null && echo CLIENT ALIVE || echo CLIENT DEAD

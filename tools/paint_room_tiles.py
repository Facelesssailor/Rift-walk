"""3.6: the control room's own blocks, painted at 16 x 16 in the machines' style (dark gunmetal, rivets, gold trim, a
little orange). Run: python3 tools/paint_room_tiles.py  (writes src/main/resources/assets/riftwalk/textures/block/room_*.png)"""
import os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'riftwalk', 'textures', 'block')
R = random.Random(3606)

def hexc(h, a=255):
    h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

def noise(base, amp, seed):
    r = random.Random(seed)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            d = r.randint(-amp, amp)
            im.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base[:3]) + (255,))
    return im

def px(im, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        im.putpixel((x, y), c)

def hline(im, y, c, x0=0, x1=15):
    for x in range(x0, x1 + 1):
        px(im, x, y, c)

def vline(im, x, c, y0=0, y1=15):
    for y in range(y0, y1 + 1):
        px(im, x, y, c)

def rect(im, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px(im, x, y, c)

GUN = hexc('#353a42'); GUN_D = hexc('#262a30'); GUN_L = hexc('#4a505a'); SEAM = hexc('#1c1f24')
GOLD = hexc('#c9a24a'); GOLD_D = hexc('#8f7130'); RIVET = hexc('#8d939b')
ORANGE = hexc('#e07a2e'); TEAL = hexc('#3fd0c9'); TEAL_D = hexc('#145a5e'); GLASS_D = hexc('#0b1116')

def rivets(im, pts=((2, 2), (13, 2), (2, 13), (13, 13))):
    for x, y in pts:
        px(im, x, y, RIVET)

def save(im, name):
    im.save(os.path.join(OUT, name + '.png'))

# wall panel: two tall panels with a seam, rivets
w = noise(GUN, 5, 1)
vline(w, 7, SEAM); vline(w, 8, GUN_L)
hline(w, 0, SEAM); hline(w, 15, GUN_D)
rivets(w, ((2, 2), (5, 2), (10, 2), (13, 2), (2, 13), (5, 13), (10, 13), (13, 13)))
save(w, 'room_wall')

# wall with the gold band (runs under the ceiling and along the overview wall's top)
t = w.copy()
rect(t, 0, 6, 15, 9, GUN_D); hline(t, 7, GOLD); hline(t, 8, GOLD_D)
save(t, 'room_wall_trim')

# pillar: darker, gold edges
p = noise(GUN_D, 4, 2)
vline(p, 0, GOLD_D); vline(p, 15, GOLD_D); vline(p, 1, GOLD); vline(p, 14, GOLD)
for y in range(1, 16, 4):
    hline(p, y, SEAM, 3, 12)
save(p, 'room_pillar')

# floor: tread plate (raised diamonds) on dark steel, a faint seam every block
f = noise(hexc('#3b4049'), 4, 3)
for y in range(16):
    for x in range(16):
        if (x + y * 3) % 8 == 0 and (x * 2 - y) % 4 == 0:
            px(f, x, y, GUN_L)
hline(f, 0, GUN_D); vline(f, 0, GUN_D)
save(f, 'room_floor')

# ceiling: dark grid of acoustic tiles
c = noise(hexc('#2a2e35'), 3, 4)
for i in (0, 8):
    hline(c, i, SEAM); vline(c, i, SEAM)
for y in range(16):
    for x in range(16):
        if x % 2 == 1 and y % 2 == 1 and x % 8 and y % 8:
            px(c, x, y, hexc('#24282e'))
save(c, 'room_ceiling')

# ceiling light: a warm diffuser panel in a frame (and its alarm red)
for name, lit, edge in (('room_light', hexc('#ffe9b8'), hexc('#f2c16b')), ('room_light_alarm', hexc('#ff6a5a'), hexc('#c23b3b'))):
    l = noise(hexc('#2a2e35'), 3, 5)
    rect(l, 2, 2, 13, 13, edge); rect(l, 3, 3, 12, 12, lit)
    for x in (5, 8, 11):
        vline(l, x, edge, 3, 12)
    save(l, name)

# screen glass of the overview wall: near-black glass, a thin bezel at the block's edge
s = Image.new('RGBA', (16, 16), GLASS_D)
for y in range(16):
    for x in range(16):
        if (x + y) % 11 == 0:
            px(s, x, y, hexc('#121a21'))
save(s, 'room_screen')

# step tread: tread plate with a gold nosing along one edge (the top of the model's front)
st = f.copy()
hline(st, 0, GOLD); hline(st, 1, GOLD_D)
save(st, 'room_step')

# rail: dark post steel and the gold top bar
rl = noise(GUN_D, 3, 6)
save(rl, 'room_rail')
rg = Image.new('RGBA', (16, 16), GOLD)
for x in range(16):
    px(rg, x, 0, hexc('#e2c06a')); px(rg, x, 15, GOLD_D)
save(rg, 'room_rail_gold')

# window: tinted glass with a frame
g = Image.new('RGBA', (16, 16), (40, 70, 84, 110))
for i in range(16):
    px(g, i, 0, SEAM); px(g, i, 15, SEAM); px(g, 0, i, SEAM); px(g, 15, i, SEAM)
for i in range(3, 9):
    px(g, i, 12 - i, (150, 200, 215, 130))
save(g, 'room_glass')

# camera screen on the side wall: a monitor showing a machine (teal), in the wall panel
cm = w.copy()
rect(cm, 2, 3, 13, 12, SEAM); rect(cm, 3, 4, 12, 11, TEAL_D)
for y in range(5, 11):
    for x in range(4, 12):
        if (x * 7 + y * 5) % 9 < 3:
            px(cm, x, y, hexc('#2a8f8a'))
hline(cm, 10, TEAL, 4, 11); px(cm, 12, 13, ORANGE)
save(cm, 'room_camera')

# shift board: a dark board with amber lines of text
sb = w.copy()
rect(sb, 1, 1, 14, 14, SEAM); rect(sb, 2, 2, 13, 13, hexc('#101820'))
hline(sb, 3, hexc('#f2c16b'), 3, 10)
for y in (6, 8, 10, 12):
    hline(sb, y, hexc('#9fb4bb'), 3, 3 + (y * 5) % 9 + 2)
save(sb, 'room_shift')

# beacon: orange lens in a dark cage (lit and dark)
for name, lens, hi in (('room_beacon', hexc('#5a2e12'), hexc('#7a4420')), ('room_beacon_lit', ORANGE, hexc('#ffc27a'))):
    b = noise(GUN_D, 3, 7)
    rect(b, 3, 3, 12, 12, lens); rect(b, 5, 4, 7, 6, hi)
    for i in (3, 8, 12):
        vline(b, i, SEAM, 3, 12)
    save(b, name)
print('painted')

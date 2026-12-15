"""2.161: checks the Rift Gate's unseen solid cells (machine/GateShape.java) against its model's boxes.
    python3 tools/gate_cells.py [MODEL.json]        (default: the model in the machine folder)

Every block cell over the 15 x 7 platform, 14 high, is sampled on a 6 x 6 x 6 grid; a sample counts as filled if it
is inside any box of the model as authored (dead and sealed), the desk and the moving parts included. It prints, layer
by layer through the gate (d = -3 .. 3), how full each cell is, and lists:
  - cells the code makes solid that the model leaves nearly empty, under a fifth full (you would bump into nothing);
  - cells the model fills half or more that the code leaves open (you would walk through metal);
  - anything at all inside the 43 opening cells in the plane, or in the way through on either side of it.
The cell rules are read out of GateShape.java, so this follows the code.
"""
import json, math, os, re, sys
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'src/main/resources/assets/riftwalk/machine/rift_gate.json')
src = open(os.path.join(ROOT, 'src/main/java/com/riftwalk/machine/GateShape.java')).read()
OPEN_HALF = [int(v) for v in re.search(r'OPEN_HALF = \{([^}]*)\}', src).group(1).split(',')]
RING_HALF = [int(v) for v in re.search(r'RING_HALF = \{([^}]*)\}', src).group(1).split(',')]
m = re.search(r'for \(int a = (\d+); a <= (\d+); a\+\+\) \{\s*for \(int d = (-?\d+); d <= (\d+); d\+\+\) \{\s*for \(int y = (\d+); y <= (\d+); y\+\+\)', src)
BUT = [int(v) for v in m.groups()]
m = re.search(r'for \(int a = (-?\d+); a <= (\d+); a\+\+\) \{\s*for \(int d = (-?\d+); d <= (\d+); d\+\+\) \{\s*out\.add\(new BlockPos\(a, (\d+), d\)\);\s*out\.add\(new BlockPos\(a, (\d+), d\)\)', src)
CROWN = [int(v) for v in m.groups()]
DESK = [(-7, 1, 3), (-6, 1, 3), (-5, 1, 3)]      # 2.166: the small gate's desk (GateShape works it out from the platform's size now)

def in_opening(a, row):
    return 0 <= row < len(OPEN_HALF) and abs(a) <= OPEN_HALF[row]

solid = set()
for d in (-1, 0, 1):
    for row, half in enumerate(RING_HALF):
        for a in range(-half, half + 1):
            if not in_opening(a, row):
                solid.add((a, 1 + row, d))
for side in (-1, 1):
    for a in range(BUT[0], BUT[1] + 1):
        for d in range(BUT[2], BUT[3] + 1):
            for y in range(BUT[4], BUT[5] + 1):
                solid.add((side * a, y, d))
for a in range(CROWN[0], CROWN[1] + 1):
    for d in range(CROWN[2], CROWN[3] + 1):
        solid.add((a, CROWN[4], d)); solid.add((a, CROWN[5], d))
for e in re.findall(r'\{(-?\d+), (-?\d+), (-?\d+)\}', re.search(r'EXTRA = \{(.*?)\};', src).group(1)):
    a, y, d = (int(v) for v in e)
    for sa in (-1, 1):
        for sd in (-1, 1):
            solid.add((sa * a, y, sd * d))
m = re.search(r'EXTRA_LR = \{(.*?)\};', src)          # 2.163: mirrored left and right only
for e in (re.findall(r'\{(-?\d+), (-?\d+), (-?\d+)\}', m.group(1)) if m else []):
    a, y, d = (int(v) for v in e)
    for sa in (-1, 1):
        solid.add((sa * a, y, d))
desk = set(DESK)
opening = {(a, 1 + row, 0) for row in range(len(OPEN_HALF)) for a in range(-OPEN_HALF[row], OPEN_HALF[row] + 1)}

def rot(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
    Ym = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
    Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
    return X @ Ym @ Z

def tr(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M

model = json.load(open(MODEL))
boxes = []          # (inverse matrix, half sizes, node path)
def walk(n, M, path):
    M = M @ tr(*n.get('pos', [0, 0, 0])) @ rot(*n.get('rot', [0, 0, 0]))
    name = path + '/' + (n.get('name') or '')
    for b in n.get('boxes', []):
        BM = M @ tr(*b[:3]) @ rot(*b[6:9])
        boxes.append((np.linalg.inv(BM), np.array(b[3:6]) / 2.0, name))
    for c in n.get('children', []):
        walk(c, M, name)
walk(model['root'], np.eye(4), '')

N = 6
offs = (np.arange(N) + 0.5) / N - 0.5
fill = {}
who = {}
cells = [(a, y, d) for a in range(-7, 8) for y in range(1, 15) for d in range(-3, 4)]
pts = np.array([[a + ox, (y - 1) + 0.5 + oy, d + oz, 1.0] for (a, y, d) in cells for ox in offs for oy in offs for oz in offs])
inside = np.zeros(len(pts), dtype=bool)
owner = np.full(len(pts), -1)
for i, (inv, half, name) in enumerate(boxes):
    q = pts @ inv.T
    hit = (np.abs(q[:, 0]) <= half[0]) & (np.abs(q[:, 1]) <= half[1]) & (np.abs(q[:, 2]) <= half[2])
    owner[hit & ~inside] = i
    inside |= hit
per = N ** 3
for k, c in enumerate(cells):
    seg = inside[k * per:(k + 1) * per]
    fill[c] = seg.mean()
    ids = set(owner[k * per:(k + 1) * per][seg].tolist())
    who[c] = sorted({boxes[i][2].split('/')[-1] or boxes[i][2].split('/')[-2] for i in ids})

print('model:', MODEL, ' boxes:', len(boxes))
print('each cell (% full at the right): # solid in code and at least a fifth full, + solid in code but under a fifth, o open in code but at least half full, . open, T threshold, D desk')
for d in range(-3, 4):
    print('d = %d' % d)
    for y in range(14, 0, -1):
        row = ''
        for a in range(-7, 8):
            c = (a, y, d); f = fill[c]
            ch = 'T' if c in opening else ('D' if c in desk else ('#' if c in solid and f >= 0.2 else ('+' if c in solid else ('o' if f >= 0.5 else '.'))))
            row += ch
        print('  y=%2d  %s   %s' % (y, row, ' '.join('%2d' % round(fill[(a, y, d)] * 99) for a in range(-7, 8))))
empty = sorted(c for c in solid if fill[c] < 0.2)
full = sorted(c for c in cells if c not in solid and c not in desk and c not in opening and fill[c] >= 0.5)
print('solid in code, under a fifth full in the model (%d):' % len(empty))
for c in empty:
    print('   ', c, '%.0f%%' % (fill[c] * 100))
print('open in code, 50%% or more full in the model (%d):' % len(full))
for c in full:
    print('   ', c, '%.0f%%' % (fill[c] * 100), who[c][:4])
way = sorted(c for c in cells if (c in opening or (c[0], c[1], 0) in opening and abs(c[2]) <= 3) and fill[c] > 0.0)
print('anything in the opening or the way through it (%d cells):' % len(way))
for c in way:
    print('   ', c, '%.1f%%' % (fill[c] * 100), who[c][:5])
print('desk cells:', [(c, '%.0f%%' % (fill[c] * 100)) for c in sorted(desk)])
print('cells: %d solid, %d desk, %d threshold' % (len(solid), len(desk), len(opening)))

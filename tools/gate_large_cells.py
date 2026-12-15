"""The supersized Rift Gate's unseen solid cells. Writes machine/GateShapeLarge.java (a table GateShape reads).
    python3 tools/gate_large_cells.py [MODEL.json]       (default: the installed rift_gate_large.json)
2.166: from the small gate's model drawn 13/7 the size. 2.170: from the supersized gate's own model
(tools/rift_gate_large_model.py), which is drawn at its own size (scale 1); its desk node is the desk at the
platform's front left corner and is left out here (the desk's cells are solid by rule).
A cell is solid when the model fills 40% of it or more, except the opening, the way through it (the opening's
columns, the whole depth of the platform, as high as the opening) and the desk's and consoles' cells. It also says
how full the cells the start-up test looks at are, and whether any solid cell is in the opening, the way, the desk."""
import json, math, os, sys
import numpy as np
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'src/main/resources/assets/riftwalk/machine/rift_gate_large.json')
S = 13.0 / 7.0
HA, HD, H = 13, 6, 26
def w(y):   # half the large opening at a height above the sill (blocks): the cells' rule, unchanged since 2.166
    return 6.5 if y <= 4.0 * S else 6.5 - (6.5 - 1.5 * S) * (y - 4.0 * S) / (7.0 * S - 4.0 * S)
OPEN_HALF = [int(math.floor(w(r + 0.5) - 0.5 + 1e-6)) for r in range(13)]
opening = {(a, 1 + r, 0) for r in range(13) for a in range(-OPEN_HALF[r], OPEN_HALF[r] + 1)}
way = {(a, y, d) for (a, y, _) in opening for d in range(-HD, HD + 1)}
desk = {(-13, 1, HD), (-12, 1, HD), (-11, 1, HD)}
consoles = {(-13, 2, HD), (-11, 2, HD), (-12, 2, HD)}
model = json.load(open(MODEL))
SCALE = 1.0 if model.get('gate', {}).get('scale') else S       # the small model (no gate.scale) is drawn 13/7 the size
def rot(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
    Ym = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
    Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
    return X @ Ym @ Z
def tr(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M
boxes = []
def walk(n, M, path):
    M = M @ tr(*n.get('pos', [0, 0, 0])) @ rot(*n.get('rot', [0, 0, 0]))
    name = n.get('name') or ''
    if name == 'desk':
        return
    for b in n.get('boxes', []):
        BM = M @ tr(*b[:3]) @ rot(*b[6:9])
        boxes.append((np.linalg.inv(BM), np.array(b[3:6]) / 2.0))
    for c in n.get('children', []):
        walk(c, M, path + '/' + name)
walk(model['root'], np.eye(4), '')
N = 4
offs = (np.arange(N) + 0.5) / N - 0.5
allcells = [(a, y, d) for a in range(-HA, HA + 1) for y in range(1, H + 1) for d in range(-HD, HD + 1)]
pts = np.array([[(a + ox) / SCALE, ((y - 1) + 0.5 + oy) / SCALE, (d + oz) / SCALE, 1.0] for (a, y, d) in allcells for ox in offs for oy in offs for oz in offs])
inside = np.zeros(len(pts), dtype=bool)
for inv, half in boxes:
    q = pts @ inv.T
    inside |= (np.abs(q[:, 0]) <= half[0]) & (np.abs(q[:, 1]) <= half[1]) & (np.abs(q[:, 2]) <= half[2])
per = N ** 3
fill = {c: float(inside[k * per:(k + 1) * per].mean()) for k, c in enumerate(allcells)}
solid = [c for c in allcells if c not in way and c not in desk and c not in consoles and fill[c] >= 0.4]
print('model', os.path.basename(MODEL), 'drawn at', round(SCALE, 4), 'boxes', len(boxes))
print('OPEN_HALF', OPEN_HALF, 'opening', len(opening), 'solid', len(solid))
for c, what in (((0, 14, 0), 'ring top (test: gl.x, Y+13, gl.z)'), ((13, 2, 0), 'buttress (test: gl.x+13, Y+2, gl.z)'), ((-13, 2, 0), 'other buttress')):
    print('  %-40s %s fill %.2f solid %s' % (what, c, fill[c], c in solid))
print('  solid in the opening/way/desk/consoles:', [c for c in solid if c in way or c in desk or c in consoles])
print('  most filled cells left open in the way (the threshold and the way through):', sorted(((round(fill[c], 2), c) for c in way if fill[c] > 0.05), reverse=True)[:8])
print('  layers (cells solid per y):', [sum(1 for c in solid if c[1] == y) for y in range(1, H + 1)])
rows = ',\n      '.join(', '.join('{%d, %d, %d}' % c for c in solid[i:i + 8]) for i in range(0, len(solid), 8))
out = '''package com.riftwalk.machine;

/** Written by tools/gate_large_cells.py: the supersized Rift Gate's unseen solid cells ({a, y, d}), from its own model (rift_gate_large.json). */
final class GateShapeLarge {
   static final int[] OPEN_HALF = {%s};
   static final int[][] BODY = {
      %s
   };

   private GateShapeLarge() {
   }
}
''' % (', '.join(map(str, OPEN_HALF)), rows)
if '--dry' not in sys.argv:
    open(os.path.join(ROOT, 'src/main/java/com/riftwalk/machine/GateShapeLarge.java'), 'w').write(out)
    print('written machine/GateShapeLarge.java')

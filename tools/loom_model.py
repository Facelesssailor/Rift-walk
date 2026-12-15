"""2.147: the Chrono Loom's model, second pass. Run: python3 tools/loom_model.py OUT.json   (then clip_author.py, then
machine_blend.py to look at it in Blender).
Origin: bottom centre of the controller block, which stands on the middle of a 13 x 13 Rift Frame platform.

What it is: a loom for time, 28 blocks tall. Four eight-sided columns carry two heavy toothed heddle rings, one low
and one high, which turn against each other; light is strung between their teeth as the warp (drawn by the renderer).
Round the middle a two-rail track carries four gold shuttles. In the centre an open cage holds the Temporal Core in
four claws: the claws stand open and the seat is dark and empty until a core is seated. A domed crown of eight ribs
carries an escapement wheel and the lens.

Second-pass rules (from the owner's notes on the first pass: thin, bright, no sign of the core):
  mass      nothing structural thinner than 0.4; columns are octagons, not square posts; rings are 32-sided with a
            lip top and bottom; arms have gussets; the crown is a deep beam with a cornice, not rods
  colour    dark gunmetal body (fluted steel, slate enamel), gold and copper trim, orange only as enamel and light
  read      big: four columns + dome. middle: two rings, track, cage. small: teeth, bands, cards, studs. Plain
            stretches are left between the bands so the detail has somewhere to rest
  the core  its own node, drawn only when one is seated; four claws that close on it; a lamp on every column and
            on the desk that lights when it is in

Named nodes: pylon_0..3, crown, escapement, ring_lo, ring_hi, shuttles, shuttle_0..3, cradle, claw_0..3, core, desk,
corelamp and safelamp (several each; safelamp is red and lit only with the safety off). The model is authored with the claws closed and the core in (the renderer opens and hides them)."""
import json, math, sys

STEEL, DARK, PLATE, COPPER, BRASS, GRATE, HAZARD, CHROME, RUBBER, RED, GLOW, GLOW_WHITE, AMBER, SCREEN, GLOW_RED, GLASS = range(16)
GILDED = 18
SLATE, FLUTED, WEAVE, ENAMEL, DIAL, CARDS = 21, 22, 23, 24, 25, 26     # the Loom's own tiles (tools/paint_loom_tiles.py)

def box(cx, cy, cz, w, h, d, mat, rx=0.0, ry=0.0, rz=0.0):
    return [round(cx, 4), round(cy, 4), round(cz, 4), round(w, 4), round(h, 4), round(d, 4), round(rx, 4), round(ry, 4), round(rz, 4), mat, 0.0, 0]

def node(name=None, pos=(0, 0, 0), boxes=None, children=None, rot=(0, 0, 0)):
    n = {'pos': list(pos), 'rot': [round(v, 4) for v in rot], 'boxes': boxes or [], 'children': children or []}
    if name:
        n['name'] = name
    return n

def octa(cx, cz, y0, h, apothem, mat):
    """A regular octagonal prism as four crossed boxes."""
    w = 2 * apothem * math.tan(math.pi / 8)
    return [box(cx, y0 + h / 2, cz, 2 * apothem, h, w, mat, ry=k * math.pi / 4) for k in range(4)]

def ring(y, radius, n, seg_h, seg_d, mat, slack=1.03, phase=0.0):
    """n straight segments round a circle (each long enough to meet its neighbours)."""
    L = 2 * radius * math.tan(math.pi / n) * slack
    out = []
    for k in range(n):
        a = 2 * math.pi * k / n + phase
        out.append(box(radius * math.cos(a), y, radius * math.sin(a), seg_d, seg_h, L, mat, ry=-a))
    return out

def strut(x0, y0, z0, x1, y1, z1, w, d, mat):
    """A beam from one point to another (rises or falls, any heading)."""
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    run = math.hypot(dx, dz)
    L = math.hypot(run, dy)
    return box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, L, w, d, mat, ry=-math.atan2(dz, dx), rz=math.atan2(dy, run))

PY = 5.0            # column centres, +-x and +-z
RING_R = 4.2        # heddle rings
TRACK_R = 5.15      # shuttle track
LO, HI, MID = 5.0, 19.0, 12.0
TEETH = 16
CORNERS = ((1, 1), (-1, 1), (-1, -1), (1, -1))

root = node()
fixed = node('frame')
root['children'].append(fixed)
B = fixed['boxes']

# ---- dais: four octagonal steps, each with a gold edge
for y0, h, ap, mat in ((0.0, 0.5, 4.4, STEEL), (0.5, 0.45, 3.6, SLATE), (0.95, 0.55, 2.6, DIAL), (1.5, 0.3, 1.6, WEAVE)):
    B += octa(0, 0, y0, h, ap, mat)
B += ring(0.44, 4.4, 8, 0.08, 0.08, GILDED, 1.0)
B += ring(0.9, 3.6, 8, 0.08, 0.08, GILDED, 1.0)
B += ring(1.44, 2.6, 8, 0.1, 0.08, COPPER, 1.0)
for k in range(8):
    a = 2 * math.pi * k / 8
    B.append(box(4.0 * math.cos(a), 0.53, 4.0 * math.sin(a), 0.3, 0.08, 0.3, GILDED, ry=-a))       # studs on the first step

# ---- lower spindle: dais to the core seat
B += octa(0, 0, 1.8, 8.3, 0.38, FLUTED)
for y in (3.5, 6.5, 9.2):
    B += octa(0, 0, y - 0.18, 0.36, 0.56, WEAVE)
    B += octa(0, 0, y + 0.18, 0.1, 0.48, COPPER)
B += octa(0, 0, 10.1, 0.5, 0.7, COPPER)                 # the seat: a cup the core stands in
B += octa(0, 0, 10.6, 0.16, 0.9, GILDED)
B += octa(0, 0, 10.76, 0.2, 0.5, DARK)                  # dark socket (what you see when it is empty)

# ---- columns
for i, (sx, sz) in enumerate(CORNERS):
    px, pz = sx * PY, sz * PY
    p = node('pylon_%d' % i)
    pb = p['boxes']
    pb.append(box(px, 0.25, pz, 2.4, 0.5, 2.4, STEEL))                       # base: three steps and a torus
    pb.append(box(px, 0.72, pz, 2.0, 0.44, 2.0, SLATE))
    pb += octa(px, pz, 0.94, 0.26, 1.0, GILDED)
    pb += octa(px, pz, 1.2, 6.6, 0.78, FLUTED)                               # lower shaft 1.2..7.8
    pb += octa(px, pz, 7.8, 0.5, 0.96, COPPER)                               # band
    pb += octa(px, pz, 8.3, 0.2, 0.86, WEAVE)
    pb += octa(px, pz, 8.5, 7.3, 0.62, FLUTED)                               # middle shaft 8.5..15.8
    pb += octa(px, pz, 11.5, 1.0, 0.68, CARDS)                               # the card chain, once, in the middle
    pb += octa(px, pz, 11.38, 0.12, 0.74, GILDED)
    pb += octa(px, pz, 12.5, 0.12, 0.74, GILDED)
    pb += octa(px, pz, 15.8, 0.45, 0.8, COPPER)
    pb += octa(px, pz, 16.25, 0.18, 0.7, WEAVE)
    pb += octa(px, pz, 16.43, 4.9, 0.5, FLUTED)                              # upper shaft ..21.33
    pb += octa(px, pz, 21.33, 0.3, 0.62, COPPER)                             # capital: three flaring steps, the middle one a lamp
    pb += octa(px, pz, 21.63, 0.3, 0.76, AMBER)
    pb += octa(px, pz, 21.93, 0.57, 0.95, WEAVE)                             # ..22.5, carries the crown
    pb.append(box(px, 23.3, pz, 0.4, 1.6, 0.4, STEEL))                       # finial
    pb.append(box(px, 22.9, pz, 0.7, 0.2, 0.7, GILDED))
    pb.append(box(px, 24.2, pz, 0.3, 0.3, 0.3, GLOW_WHITE))
    r_p = math.hypot(px, pz)
    ux, uz = px / r_p, pz / r_p
    # raked buttress out toward the corner, and a heavier one in toward the dais
    pb.append(strut(px + ux * 0.6, 5.2, pz + uz * 0.6, px + ux * 1.3, 0.6, pz + uz * 1.3, 0.5, 0.5, STEEL))
    pb.append(box(px + ux * 1.2, 0.4, pz + uz * 1.2, 0.7, 0.8, 0.7, SLATE, ry=-math.atan2(uz, ux)))
    pb.append(strut(px - ux * 0.6, 4.6, pz - uz * 0.6, px - ux * 2.3, 0.5, pz - uz * 2.3, 0.6, 0.6, STEEL))
    pb.append(strut(px - ux * 0.66, 4.86, pz - uz * 0.66, px - ux * 2.36, 0.76, pz - uz * 2.36, 0.1, 0.3, GILDED))
    pb.append(box(px - ux * 2.2, 0.75, pz - uz * 2.2, 1.0, 0.5, 0.9, SLATE, ry=-math.atan2(uz, ux)))
    # the yokes that carry the rings and the track: an arm, a gusset under it, a shoe the ring rides on
    for y, to_r in ((LO - 0.75, RING_R), (HI - 0.75, RING_R), (MID - 0.42, TRACK_R)):
        col_r = r_p - 0.5
        pb.append(strut(ux * col_r, y, uz * col_r, ux * (to_r - 0.35), y, uz * (to_r - 0.35), 0.5, 0.5, STEEL))
        pb.append(strut(ux * col_r, y - 1.5, uz * col_r, ux * (to_r + 0.1), y - 0.2, uz * (to_r + 0.1), 0.4, 0.4, STEEL))
        pb.append(box(ux * to_r, y + 0.28, uz * to_r, 0.9, 0.14, 0.7, COPPER, ry=-math.atan2(uz, ux)))
        pb += octa(ux * col_r + ux * 0.05, uz * col_r + uz * 0.05, y - 1.8, 2.3, 0.2, GILDED)[:1]   # a gold strap where the yoke meets the column
    # enamel cartouche on the two inward faces at eye level, each with the core lamp above it
    for fx, fz in ((-sx, 0), (0, -sz)):
        pb.append(box(px + fx * 0.8, 2.6, pz + fz * 0.8, 0.1 if fx else 0.62, 1.1, 0.62 if fx else 0.1, ENAMEL))
        lamp = node('corelamp', boxes=[box(px + fx * 0.82, 3.6, pz + fz * 0.82, 0.14 if fx else 0.4, 0.4, 0.4 if fx else 0.14, AMBER)])
        p['children'].append(lamp)
        p['children'].append(node('safelamp', boxes=[box(px + fx * 0.82, 4.25, pz + fz * 0.82, 0.14 if fx else 0.4, 0.4, 0.4 if fx else 0.14, GLOW_RED)]))
    # 2.148: the column's own origin is its foot (it was the model's centre, so when the failure clip racked a column
    # its foot swung up off the platform; seen in the posed renders). Everything on it is moved into that frame
    p['pos'] = [px, 0, pz]
    for holder in [p] + p['children']:
        for q in holder['boxes']:
            q[0] = round(q[0] - px, 4); q[2] = round(q[2] - pz, 4)
    fixed['children'].append(p)

# ---- shuttle track (fixed): two rails on ties
B += ring(MID - 0.1, TRACK_R - 0.22, 32, 0.14, 0.12, STEEL)
B += ring(MID - 0.1, TRACK_R + 0.22, 32, 0.14, 0.12, STEEL)
B += ring(MID - 0.02, TRACK_R - 0.22, 32, 0.04, 0.06, GILDED)
B += ring(MID - 0.02, TRACK_R + 0.22, 32, 0.04, 0.06, GILDED)
for k in range(32):
    a = 2 * math.pi * (k + 0.5) / 32
    B.append(box(TRACK_R * math.cos(a), MID - 0.21, TRACK_R * math.sin(a), 0.8, 0.1, 0.28, DARK, ry=-a))

# ---- crown: a deep beam round the column heads with a cornice, eight ribs to a lantern, the upper spindle hanging from it
crown = node('crown')
cb = crown['boxes']
for k in range(4):
    a = k * math.pi / 2
    cx, cz = PY * math.cos(a), PY * math.sin(a)
    cb.append(box(cx, 22.95, cz, 0.8, 0.9, 2 * PY, SLATE, ry=-a))
    cb.append(box(cx, 23.46, cz, 1.0, 0.14, 2 * PY + 0.2, WEAVE, ry=-a))
    cb.append(box(cx, 22.46, cz, 0.94, 0.1, 2 * PY, COPPER, ry=-a))
HUB_Y = 26.6
def rib(a, r0):
    pts = [(r0 * (1 - t) + 0.5 * t, 23.5 + (HUB_Y - 23.5) * math.sin(t * math.pi / 2)) for t in (0.0, 0.22, 0.45, 0.7, 1.0)]
    out = []
    for (ra, ya), (rb, yb) in zip(pts, pts[1:]):
        out.append(strut(ra * math.cos(a), ya, ra * math.sin(a), rb * math.cos(a), yb, rb * math.sin(a), 0.5, 0.5, STEEL))
        out.append(strut(ra * math.cos(a), ya + 0.28, ra * math.sin(a), rb * math.cos(a), yb + 0.28, rb * math.sin(a), 0.1, 0.2, GILDED))
    return out
for k in range(4):
    cb += rib(k * math.pi / 2 + math.pi / 4, math.hypot(PY, PY) - 0.3)
    cb += rib(k * math.pi / 2, PY - 0.1)
cb += octa(0, 0, HUB_Y - 0.5, 1.0, 0.9, SLATE)          # lantern
cb += octa(0, 0, HUB_Y + 0.5, 0.2, 1.05, WEAVE)
cb += octa(0, 0, HUB_Y - 0.7, 0.2, 1.05, COPPER)
cb.append(box(0, HUB_Y + 1.2, 0, 0.44, 1.0, 0.44, STEEL))
cb.append(box(0, HUB_Y + 2.0, 0, 0.8, 0.8, 0.8, GLOW_WHITE))
cb.append(box(0, HUB_Y + 2.0, 0, 1.0, 0.16, 1.0, GILDED))
cb += octa(0, 0, 13.7, HUB_Y - 0.5 - 13.7, 0.38, FLUTED)   # upper spindle, hanging from the lantern down to the cage
for y in (15.0, 18.0, 21.0):
    cb += octa(0, 0, y - 0.18, 0.36, 0.56, WEAVE)
fixed['children'].append(crown)

# ---- escapement: a toothed wheel on the upper spindle under the lantern, steps round
esc = node('escapement', (0, 24.6, 0))
eb = esc['boxes']
eb += ring(0.0, 1.7, 16, 0.2, 0.3, GILDED, 1.02)
for k in range(16):
    a = 2 * math.pi * k / 16
    eb.append(box(2.02 * math.cos(a), 0.0, 2.02 * math.sin(a), 0.5, 0.16, 0.16, BRASS, ry=-a + 0.4))
for k in range(4):
    eb.append(box(0, 0.0, 0, 3.4, 0.12, 0.2, BRASS, ry=k * math.pi / 4))
eb += octa(0, 0, -0.15, 0.3, 0.6, COPPER)
fixed['children'].append(esc)

# ---- heddle rings: 32-sided, a lip top and bottom, a copper liner, teeth toward the other ring
for name, y, up in (('ring_lo', LO, 1), ('ring_hi', HI, -1)):
    rn = node(name, (0, y, 0))
    rb = rn['boxes']
    rb += ring(0.0, RING_R, 32, 0.9, 0.7, DIAL)
    rb += ring(0.5 * up, RING_R, 32, 0.14, 0.86, WEAVE)
    rb += ring(-0.5 * up, RING_R, 32, 0.14, 0.86, COPPER)
    rb += ring(0.0, RING_R - 0.37, 32, 0.6, 0.06, COPPER)
    rb += ring(0.0, RING_R + 0.37, 32, 0.16, 0.06, AMBER)
    for k in range(TEETH):
        a = 2 * math.pi * k / TEETH
        rb.append(box(RING_R * math.cos(a), 0.95 * up, RING_R * math.sin(a), 0.3, 0.8, 0.3, GILDED, ry=-a))
        rb.append(box(RING_R * math.cos(a), 1.42 * up, RING_R * math.sin(a), 0.16, 0.16, 0.16, GLOW_WHITE, ry=-a))
    fixed['children'].append(rn)

# ---- shuttles: four gold boats on the track, pointed at both ends
sh = node('shuttles', (0, MID, 0))
for k in range(4):
    a = 2 * math.pi * k / 4 + math.pi / 4 + 0.6
    s = node('shuttle_%d' % k, (TRACK_R * math.cos(a), 0.0, TRACK_R * math.sin(a)), rot=(0, -a, 0))
    s['boxes'] = [box(0, 0.28, 0, 0.6, 0.46, 1.2, WEAVE), box(0, 0.28, 0.78, 0.42, 0.34, 0.4, GILDED), box(0, 0.28, -0.78, 0.42, 0.34, 0.4, GILDED),
                  box(0, 0.28, 1.06, 0.22, 0.2, 0.2, COPPER), box(0, 0.28, -1.06, 0.22, 0.2, 0.2, COPPER),
                  box(0, 0.54, 0, 0.3, 0.08, 0.7, AMBER), box(0, 0.02, 0, 0.7, 0.1, 0.9, DARK)]
    sh['children'].append(s)
fixed['children'].append(sh)

# ---- the cage: two hoops on spokes, four posts, open sides so the core can be seen from the ground
CR = 1.6
cr = node('cradle', (0, MID, 0))
kb = cr['boxes']
for yy in (-1.7, 1.7):
    kb += ring(yy, CR, 16, 0.24, 0.24, WEAVE, 1.02)
    for k in range(4):
        kb.append(box(0, yy, 0, 2 * CR, 0.14, 0.2, COPPER, ry=k * math.pi / 4))
for k in range(4):
    a = k * math.pi / 2
    kb.append(box(CR * math.cos(a), 0.0, CR * math.sin(a), 0.2, 3.4, 0.2, GILDED, ry=-a))
# the claws: hinged on the lower hoop between the posts, closed on the core here
for k in range(4):
    a = k * math.pi / 2 + math.pi / 4
    c = node('claw_%d' % k, (CR * math.cos(a), -1.7, CR * math.sin(a)), rot=(0, -a, 0.5))
    c['boxes'] = [box(0, 0.95, 0, 0.26, 1.9, 0.3, COPPER), box(-0.14, 1.9, 0, 0.5, 0.26, 0.34, GILDED), box(0, 0.1, 0, 0.4, 0.3, 0.4, STEEL)]
    cr['children'].append(c)
# the core: a cube stood on its corner inside a second, with a bright heart. Only drawn when one is seated
core = node('core', (0, 0.05, 0))
core['boxes'] = [box(0, 0, 0, 1.0, 1.0, 1.0, AMBER, rx=0.6155, rz=0.7854), box(0, 0, 0, 0.74, 0.74, 0.74, GLOW_WHITE, ry=0.7854),
                 box(0, 0, 0, 1.22, 0.12, 1.22, GILDED, ry=0.3927), box(0, -0.68, 0, 0.44, 0.44, 0.44, ENAMEL)]
cr['children'].append(core)
fixed['children'].append(cr)

# ---- the control desk (authored on the +z side; the renderer turns it to the side the consoles stand on)
desk = node('desk')
db = desk['boxes']
DZ = PY                      # one block in from the platform edge
db.append(box(0, 0.48, DZ, 3.0, 0.96, 0.96, SLATE))                          # a block high: the consoles stand on it
db.append(box(0, 0.05, DZ, 3.1, 0.1, 1.04, STEEL))
db.append(box(0, 0.98, DZ, 3.06, 0.04, 1.0, GILDED))
db.append(box(0, 0.8, DZ - 0.5, 3.0, 1.6, 0.1, STEEL))                       # back panel, on the machine's side
db.append(box(0, 1.63, DZ - 0.5, 3.1, 0.08, 0.2, WEAVE))
db.append(box(0, 1.03, DZ, 0.5, 0.06, 0.5, ENAMEL))                          # between the two consoles: the core lamp on a plaque
desk['children'].append(node('corelamp', boxes=[box(0, 1.12, DZ, 0.26, 0.14, 0.26, AMBER)]))
desk['children'].append(node('safelamp', boxes=[box(0, 1.76, DZ - 0.5, 0.5, 0.18, 0.2, GLOW_RED)]))   # on the back panel's top rail: lit = safety off
fixed['children'].append(desk)

model = {'glow_from': 10, 'core': [0, MID, 0], 'lens': [0, HUB_Y + 2.0, 0], 'ring': RING_R,
         'tips': [[sx * PY, 24.2, sz * PY] for sx, sz in CORNERS],
         'loom': {'lo': LO + 1.5, 'hi': HI - 1.5, 'mid': MID, 'ring_r': RING_R, 'track_r': TRACK_R, 'teeth': TEETH},
         'root': root}

# ---- contact check: every box must connect, through boxes that touch, down to the ground
import numpy as np
def rot_xyz(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
    Yy = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
    Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
    return X @ Yy @ Z
def tr(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M
allb = []
def walk(n, M, path):
    M = M @ tr(*n['pos']) @ rot_xyz(*n['rot'])
    name = path + (n.get('name') or '')
    for b in n['boxes']:
        BM = M @ tr(*b[:3]) @ rot_xyz(*b[6:9])
        pts = np.array([(BM @ np.array([sx * b[3], sy * b[4], sz * b[5], 1.0]))[:3] for sx in (-.5, .5) for sy in (-.5, .5) for sz in (-.5, .5)])
        allb.append((pts.min(0), pts.max(0), name, b))
    for c in n['children']:
        walk(c, M, name + '/')
walk(root, np.eye(4), '')
T = 0.05
def touch(a, b):
    return all(a[0][i] <= b[1][i] + T and b[0][i] <= a[1][i] + T for i in range(3))
n = len(allb)
parent = list(range(n))
def find(i):
    while parent[i] != i:
        parent[i] = parent[parent[i]]; i = parent[i]
    return i
for i in range(n):
    for j in range(i + 1, n):
        if touch(allb[i], allb[j]):
            parent[find(i)] = find(j)
ground = {find(i) for i in range(n) if allb[i][0][1] <= T}
floating = [allb[i][2] + ' ' + str(allb[i][3][:6]) for i in range(n) if find(i) not in ground]
under = [allb[i][2] for i in range(n) if allb[i][0][1] < -0.01]
ext = [max(abs(allb[i][k][a]) for i in range(n) for k in (0, 1)) for a in (0, 2)]
print(n, 'boxes; footprint +-%.2f x +-%.2f; top %.2f' % (ext[0], ext[1], max(b[1][1] for b in allb)))
print('floating:', len(floating), floating[:40])
print('underground:', len(under))
json.dump(model, open(sys.argv[1] if len(sys.argv) > 1 else '/tmp/rr/chrono_loom.json', 'w'))

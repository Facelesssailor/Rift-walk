"""2.153: the Ward Pylon. Run: python3 tools/ward_pylon_model.py OUT.json   (then clip_author.py with the output named
ward_pylon.json, then machine_blend.py to look at it in Blender).
Origin: bottom centre of the pylon's block, which stands on the middle of a 3 x 3 Rift Frame pad. Everything in the
authored pose is inside x and z -1.5..1.5.

What it is (docs/references/ward_pylon.md, section 4): a short, thick lighthouse. An eight-sided foot with four
buttresses, a lower shaft, a waist of four round sheds on a ribbed core, two vane collars that turn, a plain neck
with five grading rings, and a fat ring crown with a shallow dome and a lamp stub. The link arm stands up the -x side
from a hinge at the top of the shaft into a clip under the lower collar; the relief flap is on the shaft's +x face.

AUTHORED POSE: link arm UP in its clip, crown SEATED, both vanes along +x, horn prongs closed, locking pin withdrawn
(out on the +z side of the clip), relief flap shut. Clip "link" frame 0 hangs the arm; see clip_author.py, 2.153.

What must be readable on the model:
  powered            foot strips (footstrip), thin bands up the core (coreglow), the white lamp (beacon)
  in the ring / out  arm up in the clip and crown raised / arm hanging and crown seated
  which neighbours   where the two vanes point (collar_lo, collar_hi; the renderer turns them about Y)
  which protections  band_0..3 under the four sheds, bottom to top; the top one is orange
  strength           grade_0..4 on the neck, uncovered one by one as the crown rises
  tripped / locked   arm hanging, beaconred
  safety off         pin across the clip, holdlamp
  burnt out          flap hanging open, pin lying across the hinge bracket, collars at odd angles

Named nodes: frame, footstrip, coreglow, band_0..3, collar_lo, collar_hi, horn_lo_a, horn_lo_b, horn_hi_a, horn_hi_b,
grade_0..4, crown, beacon, beaconred, beaconamber, arm, pin, holdlamp, flap. Glow nodes hold glow boxes only."""
import json, math, sys

STEEL, DARK, PLATE, COPPER, BRASS, GRATE, HAZARD, CHROME, RUBBER, RED, GLOW, GLOW_WHITE, AMBER, SCREEN, GLOW_RED, GLASS = range(16)
GILDED = 18
SLATE, FLUTED, WEAVE, ENAMEL, DIAL, CARDS = 21, 22, 23, 24, 25, 26
COIL, CANISTER = 27, 28

def box(cx, cy, cz, w, h, d, mat, rx=0.0, ry=0.0, rz=0.0):
    return [round(cx, 4), round(cy, 4), round(cz, 4), round(w, 4), round(h, 4), round(d, 4), round(rx, 4), round(ry, 4), round(rz, 4), mat, 0.0, 0]

def node(name=None, pos=(0, 0, 0), boxes=None, children=None, rot=(0, 0, 0)):
    n = {'pos': [round(v, 4) for v in pos], 'rot': [round(v, 4) for v in rot], 'boxes': boxes or [], 'children': children or []}
    if name:
        n['name'] = name
    return n

def poly(y0, h, apothem, mat, n=8, cx=0.0, cz=0.0, step=0.0):
    """A solid n-sided prism (n even) standing on y0: n/2 crossed boxes. Flats face the axes. step lifts each box's
    top a hair above the last, so the crossed tops do not flicker where they would lie in one plane."""
    w = 2 * apothem * math.tan(math.pi / n)
    out = []
    for k in range(n // 2):
        hk = h + step * k
        out.append(box(cx, y0 + hk / 2, cz, 2 * apothem, hk, w, mat, ry=k * 2 * math.pi / n))
    return out

def octa(y0, h, apothem, mat, cx=0.0, cz=0.0):
    return poly(y0, h, apothem, mat, 8, cx, cz)

def disc(y0, h, radius, mat, step=0.0015):
    return poly(y0, h, radius, mat, 16, step=step)

def ring(y, radius, n, seg_h, seg_d, mat, slack=1.03, phase=0.0, cx=0.0, cz=0.0):
    L = 2 * radius * math.tan(math.pi / n) * slack
    out = []
    for k in range(n):
        a = 2 * math.pi * k / n + phase
        out.append(box(cx + radius * math.cos(a), y, cz + radius * math.sin(a), seg_d, seg_h, L, mat, ry=-a))
    return out

def strut(x0, y0, z0, x1, y1, z1, w, d, mat):
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    run = math.hypot(dx, dz)
    L = math.hypot(run, dy)
    return box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, L, w, d, mat, ry=-math.atan2(dz, dx), rz=math.atan2(dy, run))

def at(r, a, y, w, h, d, mat):
    """A box r out from the axis in direction a, its w along the radius."""
    return box(r * math.cos(a), y, r * math.sin(a), w, h, d, mat, ry=-a)

# ---- heights
SKIRT, BODY, FOOT = 0.2, 0.85, 1.0             # tops of the foot's three steps
FOOT_R, BODY_R, SHOULDER_R = 1.46, 1.2, 1.08
SHAFT_R, SHAFT_TOP = 1.0, 2.2
STACK0, PITCH, GAP = 2.2, 0.675, 0.255         # each shed: GAP of bare core (the band lives here), then the shed
SHED_R = (1.125, 1.065, 1.005, 0.95)
CORE_R = 0.625
SEAT = (4.9, 5.0)                              # fixed ring the lower collar turns on; carries the clip
COL_H, COL_R = 0.35, 0.75
COL_LO_Y, COL_HI_Y = 5.175, 5.575              # middles of the two collars
NECK = (5.75, 6.6); NECK_R = 0.5
CROWN_Y, CROWN_H, CROWN_R = 6.1, 0.6, 1.125    # middle of the crown when seated
RISE = 0.75
GRADES = [5.885 + 0.15 * k for k in range(5)]  # middles of the grading rings
HINGE = (-1.3, 2.25, 0.0)
ARM_TIP = 2.41                                 # hinge to the top of the contact blade
HANG = math.radians(147)                       # clip "link" frame 0: 33 degrees out from straight down
CLIP_Y = 4.67
PIN_SLIDE = -0.46
HORN_X = 1.04                                  # prong roots, out from the axis
PRONG_SPLAY = math.radians(32)

root = node()
fixed = node('frame')
root['children'].append(fixed)
B = fixed['boxes']

# ---- the foot: skirt, body, shoulder; a bolt circle on the skirt, gold round the top of the body
B += octa(0.0, SKIRT, FOOT_R, DARK)
B += octa(SKIRT, BODY - SKIRT, BODY_R, STEEL)
B += octa(BODY, FOOT - BODY, SHOULDER_R, PLATE)
B += ring(BODY - 0.02, BODY_R + 0.01, 8, 0.06, 0.05, GILDED, 1.0)
for k in range(8):
    a = k * math.pi / 4
    for s in (-0.42, 0.42):                                                       # two bolts to a flat
        x, z = 1.36 * math.cos(a) - s * math.sin(a), 1.36 * math.sin(a) + s * math.cos(a)
        B.append(box(x, SKIRT + 0.03, z, 0.09, 0.06, 0.09, BRASS, ry=-a))
# the pylon's number: a stamped card in a brass frame on the +z flat
B.append(box(0, 0.62, BODY_R + 0.01, 0.44, 0.28, 0.02, BRASS))
B.append(box(0, 0.62, BODY_R + 0.025, 0.36, 0.2, 0.02, CARDS))
# four buttresses on the diagonals, down to the corners of the pad; a copper earth strap along the top of each
for k in range(4):
    a = math.pi / 4 + k * math.pi / 2
    ca, sa = math.cos(a), math.sin(a)
    r0, y0, r1, y1 = 1.12, 0.92, 1.72, 0.22
    B.append(strut(r0 * ca, y0, r0 * sa, r1 * ca, y1, r1 * sa, 0.3, 0.36, STEEL))
    B.append(at(1.67, a, 0.11, 0.46, 0.22, 0.42, DARK))                           # the shoe on the pad
    nr, ny = 0.759 * 0.165, 0.651 * 0.165                                         # off the strut's top face
    B.append(strut((r0 + nr) * ca, y0 + ny, (r0 + nr) * sa, (r1 + nr) * ca, y1 + ny, (r1 + nr) * sa, 0.04, 0.14, COPPER))
    B.append(at(1.74, a, 0.245, 0.1, 0.05, 0.1, BRASS))                           # strap bolt
fs = node('footstrip')
for k in range(4):
    fs['boxes'].append(at(BODY_R + 0.015, k * math.pi / 2, 0.33, 0.04, 0.07, 0.8, GLOW))
fixed['children'].append(fs)

# ---- the lower shaft: flange, panelled body, top collar, two straps
B += octa(FOOT, 0.1, SHAFT_R + 0.05, DARK)
B += octa(FOOT + 0.1, 0.95, SHAFT_R, PLATE)
B += octa(2.05, SHAFT_TOP - 2.05, SHAFT_R + 0.06, STEEL)
B += ring(1.14, SHAFT_R + 0.01, 8, 0.05, 0.04, GILDED, 1.0)
B += ring(2.02, SHAFT_R + 0.01, 8, 0.05, 0.04, COPPER, 1.0)
# -z face: a panel seam and the maker's plate
B.append(box(0.2, 1.58, -(SHAFT_R + 0.005), 0.03, 0.86, 0.02, DARK))
B.append(box(-0.12, 1.72, -(SHAFT_R + 0.012), 0.34, 0.2, 0.03, BRASS))
# +z face: a conduit from a junction box on the foot up the shaft and in under the bottom shed
CX = 0.25
B.append(box(CX, 1.14, 1.1, 0.3, 0.28, 0.2, STEEL))
B.append(box(CX, 1.3, 1.1, 0.2, 0.04, 0.14, COPPER))
B.append(box(CX, 1.785, 1.12, 0.12, 0.95, 0.12, COPPER))
B.append(box(CX, 2.255, 0.86, 0.12, 0.11, 0.64, COPPER))
B.append(box(CX, 1.55, 1.13, 0.22, 0.06, 0.16, BRASS))
B.append(box(CX, 1.93, 1.13, 0.22, 0.06, 0.16, BRASS))
B.append(box(CX, 2.26, 1.13, 0.18, 0.14, 0.16, BRASS))                            # the elbow
# +x face: the relief flap's opening (dark behind), jambs, sill and the two fixed hinge knuckles
FLAP = (SHAFT_R + 0.05, 2.0, 0.0)
B.append(box(SHAFT_R, 1.615, 0, 0.04, 0.72, 0.7, DARK))
for s in (-1, 1):
    B.append(box(SHAFT_R + 0.02, 1.62, s * 0.41, 0.06, 0.8, 0.05, STEEL))
    B.append(box(FLAP[0], FLAP[1], s * 0.36, 0.13, 0.13, 0.1, STEEL))
B.append(box(SHAFT_R + 0.03, 1.215, 0, 0.08, 0.05, 0.86, COPPER))
flap = node('flap', pos=FLAP)
flap['boxes'] += [box(0, -0.385, 0, 0.05, 0.75, 0.75, STEEL),                    # the plate, hanging from its hinge
                  box(0.03, -0.42, 0, 0.03, 0.44, 0.5, GRATE),                    # the grille
                  box(0, 0, 0, 0.1, 0.1, 0.6, CHROME),                            # hinge barrel
                  box(0.03, -0.08, -0.2, 0.03, 0.14, 0.1, BRASS), box(0.03, -0.08, 0.2, 0.03, 0.14, 0.1, BRASS),
                  box(0.035, -0.7, 0, 0.04, 0.08, 0.14, BRASS)]                   # latch
fixed['children'].append(flap)
# -x face: the link arm's hinge bracket: back plate, two ears, gussets, the hinge pin, a stop bar the hanging arm
#          rests against
B.append(box(-(SHAFT_R + 0.04), 1.85, 0, 0.1, 0.7, 0.56, STEEL))
for s in (-1, 1):
    B.append(box(-1.24, 2.23, s * 0.225, 0.44, 0.3, 0.09, STEEL))
    B.append(strut(-1.05, 1.72, s * 0.225, -1.38, 2.1, s * 0.225, 0.12, 0.09, STEEL))
    for y in (1.6, 1.92):
        B.append(box(-(SHAFT_R + 0.1), y, s * 0.2, 0.05, 0.08, 0.08, BRASS))
B.append(box(HINGE[0], HINGE[1], 0, 0.08, 0.08, 0.62, CHROME))
B.append(box(-1.27, 1.95, 0, 0.1, 0.1, 0.54, DARK))

# ---- the shed stack: a ribbed core, four round sheds getting smaller upward, each with a drooping lip
B += octa(STACK0, SEAT[0] - STACK0, CORE_R, RUBBER)
cg = node('coreglow')
BANDS = []
for i, R in enumerate(SHED_R):
    base = STACK0 + i * PITCH
    y0 = base + GAP
    B += ring(y0 - 0.01, R - 0.04, 16, 0.12, 0.1, PLATE)                          # the drooping lip
    B += disc(y0 + 0.05, 0.03, R + 0.012, GILDED, 0.0)                            # a gold line along the drip edge
    B += disc(y0, 0.2, R, PLATE)
    B += disc(y0 + 0.2, 0.11, R - 0.15, PLATE)                                    # the top steps in, left plain
    B += disc(y0 + 0.31, 0.11, R - 0.27, PLATE)
    cg['boxes'] += octa(base + 0.005, 0.035, CORE_R + 0.02, GLOW)
    BANDS.append(base + 0.13)
    fixed['children'].append(node('band_%d' % i, boxes=octa(base + 0.07, 0.12, CORE_R + 0.035, AMBER if i == 3 else GLOW)))
fixed['children'].append(cg)

# ---- the seat ring and the clip the link arm stands in; the locking pin and the HOLD lamp
B += disc(SEAT[0], SEAT[1] - SEAT[0], 0.86, STEEL)
B.append(box(-1.13, 4.93, 0, 0.7, 0.14, 0.46, STEEL))                             # the bracket
B.append(box(-1.47, 4.93, 0, 0.03, 0.1, 0.4, GILDED))
for s in (-1, 1):
    B.append(box(-1.31, CLIP_Y, s * 0.19, 0.34, 0.34, 0.08, COPPER))              # the two jaws
PIN = (-1.42, CLIP_Y - 0.07, 0.0)
B.append(box(PIN[0], PIN[1], 0.27, 0.14, 0.14, 0.08, STEEL))                      # the pin's guide on the +z jaw
fixed['children'].append(node('pin', pos=PIN, boxes=[box(0, 0, 0.5, 0.07, 0.07, 0.56, CHROME), box(0, 0, 0.83, 0.13, 0.13, 0.1, RED)]))
fixed['children'].append(node('holdlamp', boxes=[box(-1.3, 4.93, s * 0.245, 0.2, 0.1, 0.04, GLOW_RED) for s in (-1, 1)]))

# ---- the link arm: authored up; node at its hinge
arm = node('arm', pos=HINGE)
arm['boxes'] += [box(0, 0, 0, 0.24, 0.24, 0.3, CHROME),                           # knuckle between the ears
                 box(0, 0.62, 0, 0.22, 1.0, 0.3, FLUTED),                         # pale, so it shows against the stack
                 box(0, 1.17, 0, 0.26, 0.1, 0.34, BRASS),
                 box(0, 1.72, 0, 0.2, 1.0, 0.26, FLUTED),
                 box(0, ARM_TIP - 0.12, 0, 0.14, 0.24, 0.2, COPPER),              # the contact blade that enters the clip
                 box(-0.115, 1.17, 0, 0.03, 1.9, 0.08, GILDED),                   # spine down the outer face
                 box(-0.13, 2.02, 0, 0.1, 0.14, 0.06, BRASS)]                     # pull eye
fixed['children'].append(arm)

# ---- the two vane collars, each on the axis at its own height, each with one vane along +x ending in a horn
B += octa(COL_LO_Y + COL_H / 2, COL_HI_Y - COL_LO_Y - COL_H, 0.7, GILDED)         # the race between them
B += octa(COL_HI_Y + COL_H / 2, CROWN_Y - CROWN_H / 2 - COL_HI_Y - COL_H / 2, 0.62, DARK)
def collar(name, y, tag):
    c = node(name, pos=(0, y, 0))
    cb = c['boxes']
    cb += disc(-COL_H / 2, COL_H, COL_R, STEEL, 0.0)
    cb += disc(-COL_H / 2, 0.045, COL_R + 0.025, GILDED, 0.0)
    for k in range(1, 8):                                                         # notches (none where the vane is)
        cb.append(at(COL_R + 0.005, k * math.pi / 4, 0.03, 0.04, 0.2, 0.12, DARK))
    cb.append(box(0.8, 0, 0, 0.2, 0.3, 0.4, STEEL))                               # the vane's root
    cb.append(box(0.93, 0, 0, 0.26, 0.2, 0.26, COPPER))                           # the vane
    cb.append(box(0.9, 0, 0, 0.05, 0.24, 0.3, BRASS))
    cb.append(box(0.93, 0.11, 0, 0.24, 0.02, 0.05, GILDED))
    for s, sfx in ((1, 'a'), (-1, 'b')):                                          # the horn: two prongs that curve outward
        p = node('horn_%s_%s' % (tag, sfx), pos=(HORN_X, 0, s * 0.075))
        p['boxes'] += [box(0, 0, 0, 0.06, 0.17, 0.06, CHROME),                    # hinge knuckle
                       box(0.065, 0, 0, 0.15, 0.14, 0.07, COPPER),
                       box(0.12 + 0.085 * math.cos(PRONG_SPLAY), 0, s * 0.085 * math.sin(PRONG_SPLAY), 0.18, 0.12, 0.06, COPPER, ry=-s * PRONG_SPLAY)]
        c['children'].append(p)
    return c
fixed['children'].append(collar('collar_lo', COL_LO_Y, 'lo'))
fixed['children'].append(collar('collar_hi', COL_HI_Y, 'hi'))
HORN_R = math.hypot(HORN_X + 0.12 + 0.17 * math.cos(PRONG_SPLAY), 0.075 + 0.17 * math.sin(PRONG_SPLAY))

# ---- the neck (plain), a spigot the crown stays on when it is up, and the five grading rings
B += octa(NECK[0], NECK[1] - NECK[0], NECK_R, FLUTED)
B += octa(NECK[1], 0.22, 0.12, CHROME)
for k, y in enumerate(GRADES):
    B += octa(y - 0.055, 0.03, NECK_R + 0.025, GILDED)
    fixed['children'].append(node('grade_%d' % k, boxes=octa(y - 0.025, 0.05, NECK_R + 0.035, GLOW)))

# ---- the crown: a thick plain ring, a shallow dome, a lamp stub with three lamp bands
crown = node('crown', pos=(0, CROWN_Y, 0))
kb = crown['boxes']
T = CROWN_H / 2
kb += disc(-T, CROWN_H, CROWN_R, PLATE)                                           # outer face left plain
kb += disc(T, 0.035, 1.0, GILDED)
kb += disc(T, 0.08, 0.93, PLATE)
kb += disc(T + 0.08, 0.07, 0.7, PLATE)
kb += octa(T + 0.15, 0.05, 0.42, STEEL)
kb += octa(T + 0.2, 0.05, 0.26, DARK)
kb += octa(T + 0.2, 0.36, 0.13, DARK)                                             # the stub's post
kb += octa(T + 0.54, 0.04, 0.24, STEEL)                                           # cap
LAMP = T + 0.49
crown['children'].append(node('beaconamber', boxes=octa(T + 0.26, 0.07, 0.19, AMBER)))
crown['children'].append(node('beaconred', boxes=octa(T + 0.35, 0.07, 0.19, GLOW_RED)))
crown['children'].append(node('beacon', boxes=octa(T + 0.44, 0.1, 0.2, GLOW_WHITE)))
fixed['children'].append(crown)
TOP = CROWN_Y + T + 0.58

model = {'glow_from': 10, 'core': [0, round((STACK0 + SEAT[0]) / 2, 4), 0], 'lens': [0, round(CROWN_Y + LAMP, 4), 0], 'ring': CROWN_R,
         'tips': [[round(HORN_R, 4), COL_LO_Y, 0], [round(HORN_R, 4), COL_HI_Y, 0]],
         'ward': {'crown_y': CROWN_Y, 'lamp_y': round(CROWN_Y + LAMP, 4), 'collar_lo_y': COL_LO_Y, 'collar_hi_y': COL_HI_Y,
                  'horn_r': round(HORN_R, 4), 'arm_hinge': list(HINGE), 'sheds': [round(y, 4) for y in BANDS], 'top': round(TOP, 4),
                  # extras (not asked for; here so nothing has to be measured off the model twice)
                  'rise': RISE, 'grades': [round(y, 4) for y in GRADES], 'arm_len': ARM_TIP, 'hang': round(HANG, 5),
                  'clip': [HINGE[0], CLIP_Y, 0.0], 'flap_hinge': list(FLAP), 'crown_r': CROWN_R, 'shed_r': list(SHED_R)},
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
TOL = 0.05
def touch(a, b):
    return all(a[0][i] <= b[1][i] + TOL and b[0][i] <= a[1][i] + TOL for i in range(3))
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
ground = {find(i) for i in range(n) if allb[i][0][1] <= TOL}
floating = [allb[i][2] + ' ' + str(allb[i][3][:6]) for i in range(n) if find(i) not in ground]
under = [allb[i][2] for i in range(n) if allb[i][0][1] < -0.01]
ext = [max(abs(allb[i][k][a]) for i in range(n) for k in (0, 1)) for a in (0, 2)]
outside = sorted({allb[i][2] for i in range(n) if max(abs(allb[i][k][a]) for k in (0, 1) for a in (0, 2)) > 1.5001})
glow_nodes = ('footstrip', 'coreglow', 'band_', 'grade_', 'beacon', 'holdlamp')
def glow_only(nd, bad):
    nm = nd.get('name', '')
    if nm.startswith(glow_nodes) and any(b[9] not in (GLOW, GLOW_WHITE, AMBER, GLOW_RED) for b in nd['boxes']):
        bad.append(nm)
    for c in nd['children']:
        glow_only(c, bad)
    return bad
print(n, 'boxes; footprint +-%.3f x +-%.3f; top %.3f' % (ext[0], ext[1], max(b[1][1] for b in allb)))
print('floating:', len(floating), floating[:40])
print('underground:', len(under))
print('outside the 3 x 3:', outside)
print('glow nodes with a box that is not a glow tile:', glow_only(root, []))
print('ward:', json.dumps(model['ward']))
json.dump(model, open(sys.argv[1] if len(sys.argv) > 1 else '/tmp/rr/ward/ward_pylon.json', 'w'))

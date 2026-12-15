"""2.150: the Courier Bay's launch tube. Run: python3 tools/courier_tube_model.py OUT.json   (then clip_author.py, then
machine_blend.py to look at it in Blender).
Origin: bottom centre of the bay block, which stands on the middle of a 7 x 7 Rift Frame platform.
Authored with the operator's desk on +z, the gantry behind the tube on -z, the OUT cradle (what is to be sent) on -x
and the IN cradle (what has arrived) on +x. The renderer turns the whole model to the side the desk stands on.

What it is (docs/references/courier.md, section 4): a naval gun stood on end beside its gantry. A fat eight-sided
breech with a door each side and a lit slit window; a loading rail straight through it with a cradle at each end; a
striped lock collar; a barrel that slides in a sleeve, carrying five coil collars spaced wider toward the top; a
flared muzzle with four petals that close to a point; a stout gantry behind with two clamp arms, a beacon and two
accumulator drums at its foot.

What must be readable on the model:
  parcel waiting     a canister standing on the OUT cradle (node can_out; the renderer hides it when there is none)
  loaded             the canister seen through the slit window, chamber lamp lit, the gold flag up (node flag)
  locked             stripes on the lock collar (node lock) in line with the stripes on the breech
  charged            0..5 coil collars lit bottom up (coilglow_0..4), accumulator bands to match (accglow)
  armed / catching   petals (petal_0..3) part open with red rim lamps (rimlamp) / wide open with a white beacon
  arrived            a canister standing on the IN cradle (can_in)
  override           a red shutter plate over the lock stripes (node shutter)
  wreck              barrel low in its sleeve, one petal splayed, the fourth collar dark with its cover open (cover_3)

Named nodes: frame, door_out, door_in, carriage_out, can_out, carriage_in, can_in, lock, shutter, flag, address,
barrel, coil_0..4, coilglow_0..4, cover_3, petal_0..3, rimlamp, beacon, accglow, chamberlamp, floorstrip, desk."""
import json, math, sys

STEEL, DARK, PLATE, COPPER, BRASS, GRATE, HAZARD, CHROME, RUBBER, RED, GLOW, GLOW_WHITE, AMBER, SCREEN, GLOW_RED, GLASS = range(16)
GILDED = 18
SLATE, FLUTED, WEAVE, ENAMEL, DIAL, CARDS = 21, 22, 23, 24, 25, 26
COIL, CANISTER = 27, 28                    # the tube's own tiles (tools/paint_courier_tiles.py)

def box(cx, cy, cz, w, h, d, mat, rx=0.0, ry=0.0, rz=0.0):
    return [round(cx, 4), round(cy, 4), round(cz, 4), round(w, 4), round(h, 4), round(d, 4), round(rx, 4), round(ry, 4), round(rz, 4), mat, 0.0, 0]

def node(name=None, pos=(0, 0, 0), boxes=None, children=None, rot=(0, 0, 0)):
    n = {'pos': list(pos), 'rot': [round(v, 4) for v in rot], 'boxes': boxes or [], 'children': children or []}
    if name:
        n['name'] = name
    return n

def octa(cx, cz, y0, h, apothem, mat):
    w = 2 * apothem * math.tan(math.pi / 8)
    return [box(cx, y0 + h / 2, cz, 2 * apothem, h, w, mat, ry=k * math.pi / 4) for k in range(4)]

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

BR = 1.5                       # breech apothem
BED = 0.6                      # top of the loading rail's bed
BTOP = 3.4                     # top of the breech
SLEEVE = (4.0, 4.6)
BARREL = (4.2, 11.0)
COILS = (5.1, 6.05, 7.2, 8.55, 10.1)     # collar bottoms; the gaps widen toward the muzzle
COIL_H, COIL_R = 0.75, 1.25
CROWN = (11.0, 12.2)
HINGE_R, PETAL_L = 1.0, 1.5
GZ = -2.25                     # gantry column centre
CRADLE_X = 2.6

root = node()
fixed = node('frame')
root['children'].append(fixed)
B = fixed['boxes']

# ---- the bed and the loading rail: straight through the breech, a cradle at each end
B.append(box(0, BED / 2, 0, 6.6, BED, 1.0, STEEL))
B.append(box(0, 0.06, 0, 6.8, 0.12, 1.2, DARK))
for sz in (-1, 1):
    B.append(box(0, BED + 0.03, sz * 0.3, 6.5, 0.06, 0.08, CHROME))               # the two rails
    B.append(box(0, 0.36, sz * 0.52, 6.6, 0.1, 0.05, GILDED))                     # a gold line along the bed
for sx in (-1, 1):
    x = sx * CRADLE_X
    B.append(box(sx * 3.3, 0.5, 0, 0.16, 1.0, 1.1, SLATE))                        # end stop
    B.append(box(sx * 3.3, 1.03, 0, 0.22, 0.08, 1.16, GILDED))
    for sz in (-1, 1):                                                            # the cradle: two cheeks the canister stands between
        B.append(box(x, 0.85, sz * 0.5, 0.9, 0.5, 0.1, SLATE))
        B.append(box(x, 1.12, sz * 0.5, 0.96, 0.06, 0.14, COPPER))
        B.append(strut(x - 0.4, BED, sz * 0.56, x - 0.4, 1.1, sz * 0.56, 0.08, 0.08, STEEL))
        B.append(strut(x + 0.4, BED, sz * 0.56, x + 0.4, 1.1, sz * 0.56, 0.08, 0.08, STEEL))
# OUT side marked with an orange plate, IN side with a white one (which end is which, at a glance)
B.append(box(-3.3, 0.7, 0.57, 0.2, 0.3, 0.04, HAZARD))
B.append(box(3.3, 0.7, 0.57, 0.2, 0.3, 0.04, CHROME))

# ---- the breech: a hollow eight-sided drum on a solid foot, a door each side (+-x), a slit window toward the desk (+z)
B += octa(0, 0, 0.0, BED, BR + 0.12, STEEL)
B += ring(BED - 0.05, BR + 0.12, 8, 0.1, 0.08, GILDED, 1.0, math.pi / 8 * 0)
SEG = 2 * BR * math.tan(math.pi / 8)          # width of one flat of the drum
WALL = 0.3
for k in range(8):
    a = k * math.pi / 4
    cx, cz = (BR - WALL / 2) * math.cos(a), (BR - WALL / 2) * math.sin(a)
    if k in (0, 4):                            # door openings: only the lintel above
        B.append(box(cx, (2.0 + BTOP) / 2, cz, WALL, BTOP - 2.0, SEG * 1.03, FLUTED, ry=-a))
    elif k == 2:                               # the window flat: cheeks either side of the slit, sill and head
        for s in (-1, 1):
            B.append(box(s * (SEG / 2 + 0.2) / 2 + 0.0, (BED + BTOP) / 2, cz, (SEG - 0.4) / 2 + 0.02, BTOP - BED, WALL, FLUTED))
        B.append(box(0, (BED + 1.0) / 2, cz, 0.42, 1.0 - BED, WALL, FLUTED))
        B.append(box(0, (1.9 + BTOP) / 2, cz, 0.42, BTOP - 1.9, WALL, FLUTED))
        B.append(box(0, 1.45, cz + 0.05, 0.4, 0.9, 0.06, GLASS))
        for s in (-1, 1):
            B.append(box(s * 0.24, 1.45, BR + 0.02, 0.06, 1.0, 0.06, GILDED))  # gold frame round the slit
        B.append(box(0, 0.97, BR + 0.02, 0.54, 0.06, 0.06, GILDED))
        B.append(box(0, 1.93, BR + 0.02, 0.54, 0.06, 0.06, GILDED))
    else:
        B.append(box(cx, (BED + BTOP) / 2, cz, WALL, BTOP - BED, SEG * 1.03, FLUTED, ry=-a))
        # a riveted band and a rib on each plain flat
        ox, oz = (BR + 0.02) * math.cos(a), (BR + 0.02) * math.sin(a)
        B.append(box(ox, 1.3, oz, 0.06, 0.12, SEG * 0.9, COPPER, ry=-a))
        B.append(box(ox, 2.6, oz, 0.06, 0.12, SEG * 0.9, COPPER, ry=-a))
B += octa(0, 0, BTOP - 0.3, 0.3, BR, PLATE)                                      # the roof of the chamber
B += ring(BTOP - 0.04, BR + 0.04, 8, 0.1, 0.1, GILDED, 1.0)
# door frames: two guide rails each side, a housing lip above
for sx in (-1, 1):
    for sz in (-1, 1):
        B.append(box(sx * (BR + 0.07), 2.0, sz * 0.7, 0.14, 2.9, 0.1, STEEL))
    B.append(box(sx * (BR + 0.09), 3.42, 0, 0.2, 0.1, 1.5, COPPER))
# the stripes on the breech that the lock's stripes line up with (four, on the diagonal flats' tops)
for k in (1, 3, 5, 7):
    a = k * math.pi / 4
    B.append(box((BR - 0.12) * math.cos(a), BTOP + 0.03, (BR - 0.12) * math.sin(a), 0.24, 0.06, 0.34, HAZARD, ry=-a))
# chamber lamp (inside, on the back wall) and the floor strips round the foot
fixed['children'].append(node('chamberlamp', boxes=[box(0, 2.5, -(BR - WALL - 0.04), 0.5, 0.2, 0.08, AMBER),
                                                    box(0, 0.63, 0, 0.9, 0.04, 0.5, AMBER)]))
fs = node('floorstrip')
for k in range(8):
    a = k * math.pi / 4 + math.pi / 8
    r = BR + 0.5
    fs['boxes'].append(box(r * math.cos(a), 0.03, r * math.sin(a), 0.1, 0.06, 0.9, GLOW, ry=-a))
fixed['children'].append(fs)

# doors: a plate over each opening, sliding up its rails (clip "load" works door_out, "unload" works door_in)
def door(name, sx):
    d = node(name)
    d['boxes'].append(box(sx * (BR + 0.07), 1.35, 0, 0.1, 1.5, 1.3, PLATE))
    d['boxes'].append(box(sx * (BR + 0.13), 1.35, 0, 0.04, 0.5, 0.9, HAZARD))
    d['boxes'].append(box(sx * (BR + 0.13), 0.75, 0, 0.06, 0.1, 1.2, CHROME))
    return d
fixed['children'].append(door('door_out', -1))
fixed['children'].append(door('door_in', 1))

# carriages and canisters (authored on their cradles; the clips roll them into / out of the chamber)
def canister():
    b = octa(0, 0, 0.0, 1.2, 0.33, CANISTER)
    b += octa(0, 0, 0.0, 0.1, 0.38, COPPER) + octa(0, 0, 0.55, 0.1, 0.37, COPPER) + octa(0, 0, 1.1, 0.1, 0.38, COPPER)
    b += octa(0, 0, 1.2, 0.08, 0.26, GILDED)
    b.append(box(0, 1.33, 0, 0.3, 0.1, 0.08, CHROME))                           # the lifting handle
    b.append(box(-0.12, 1.3, 0, 0.06, 0.1, 0.08, CHROME)); b.append(box(0.12, 1.3, 0, 0.06, 0.1, 0.08, CHROME))
    return b
def carriage(name, can, sx):
    c = node(name, pos=(sx * CRADLE_X, 0, 0))
    c['boxes'].append(box(0, BED + 0.11, 0, 0.8, 0.1, 0.76, DARK))
    for wx in (-0.3, 0.3):
        for wz in (-0.3, 0.3):
            c['boxes'].append(box(wx, BED + 0.06, wz, 0.16, 0.12, 0.08, CHROME))
    c['children'].append(node(can, pos=(0, BED + 0.16, 0), boxes=canister()))
    return c
fixed['children'].append(carriage('carriage_out', 'can_out', -1))
fixed['children'].append(carriage('carriage_in', 'can_in', 1))

# ---- lock collar (turns a sixteenth to lock), its stripes, and the override shutter
lock = node('lock')
lock['boxes'] += ring(BTOP + 0.3, 1.5, 16, 0.5, 0.26, SLATE)
lock['boxes'] += octa(0, 0, BTOP + 0.06, 0.5, 1.4, DARK)
for k in range(8):
    a = k * math.pi / 4 + math.pi / 8
    lock['boxes'].append(box(1.66 * math.cos(a), BTOP + 0.3, 1.66 * math.sin(a), 0.2, 0.36, 0.4, COPPER, ry=-a))        # lugs
for k in (1, 3, 5, 7):
    a = k * math.pi / 4 - math.pi / 8                                                                               # a sixteenth off when unlocked
    lock['boxes'].append(box(1.52 * math.cos(a), BTOP + 0.3, 1.52 * math.sin(a), 0.3, 0.52, 0.34, HAZARD, ry=-a))
fixed['children'].append(lock)
sh = node('shutter')
for k in (1, 3, 5, 7):
    a = k * math.pi / 4
    sh['boxes'].append(box(1.72 * math.cos(a), BTOP + 0.2, 1.72 * math.sin(a), 0.08, 0.7, 0.5, RED, ry=-a))
fixed['children'].append(sh)

# flag (rises out of the breech shoulder on the desk side) and the address drum beside it
fixed['children'].append(node('flag', pos=(-0.75, BTOP - 0.42, 1.05), boxes=[box(0, 0.25, 0, 0.1, 0.5, 0.1, CHROME), box(0.14, 0.4, 0, 0.3, 0.2, 0.06, GILDED)]))
B.append(box(-0.75, BTOP + 0.03, 1.05, 0.24, 0.06, 0.24, COPPER))
B.append(box(0.75, BTOP + 0.16, 1.05, 0.5, 0.3, 0.3, SLATE))                     # the drum's cheeks
ad = node('address', pos=(0.75, BTOP + 0.2, 1.05))
ad['boxes'] += [box(0, 0, 0, 0.36, 0.34, 0.34, DIAL, rx=k * math.pi / 4) for k in range(2)]
ad['boxes'].append(box(0, 0.19, 0, 0.3, 0.04, 0.06, GILDED))
fixed['children'].append(ad)

# ---- the sleeve the barrel slides in
B += octa(0, 0, SLEEVE[0] - 0.1, SLEEVE[1] - SLEEVE[0] + 0.1, 1.0, STEEL)
B += ring(SLEEVE[1] - 0.05, 1.02, 16, 0.12, 0.1, GILDED)
B += ring(SLEEVE[0] + 0.15, 1.02, 16, 0.1, 0.08, COPPER)

# ---- the barrel: everything that recoils
bar = node('barrel')
bb = bar['boxes']
bb += octa(0, 0, BARREL[0], BARREL[1] - BARREL[0], 0.75, FLUTED)
for i, y0 in enumerate(COILS):
    c = node('coil_%d' % i)
    cb = c['boxes']
    cb += ring(y0 + COIL_H / 2, COIL_R - 0.14, 16, COIL_H, 0.28, COIL)
    cb += octa(0, 0, y0 + 0.04, COIL_H - 0.08, COIL_R - 0.26, DARK)
    cb += ring(y0 + 0.05, COIL_R - 0.1, 16, 0.1, 0.34, COPPER)
    cb += ring(y0 + COIL_H - 0.05, COIL_R - 0.1, 16, 0.1, 0.34, COPPER)
    for k in range(4):                                                            # four terminal blocks round each collar
        a = k * math.pi / 2 + math.pi / 4
        cb.append(box((COIL_R + 0.05) * math.cos(a), y0 + COIL_H / 2, (COIL_R + 0.05) * math.sin(a), 0.16, 0.4, 0.3, BRASS, ry=-a))
    g = node('coilglow_%d' % i)
    g['boxes'] += ring(y0 + COIL_H / 2, COIL_R + 0.02, 16, 0.16, 0.06, GLOW)
    c['children'].append(g)
    if i == 3:                                                                    # the cover that springs open in a misfire
        cv = node('cover_3', pos=(0, y0 + COIL_H, COIL_R + 0.05))
        cv['boxes'].append(box(0, -COIL_H / 2, 0.04, 0.7, COIL_H - 0.1, 0.06, PLATE))
        cv['boxes'].append(box(0, -0.04, 0.04, 0.76, 0.08, 0.1, COPPER))
        c['children'].append(cv)
    bar['children'].append(c)
# bus bars up the back of the barrel, joining the collars (so no collar hangs on the glow alone)
for sx in (-0.3, 0.3):
    bb.append(box(sx, (COILS[0] + COILS[-1] + COIL_H) / 2, -0.8, 0.12, COILS[-1] + COIL_H - COILS[0], 0.12, COPPER))
# buffer rods (slide into the cylinders on the lower clamp)
for sx in (-1, 1):
    bb.append(box(sx * 0.95, 4.75, -0.55, 0.12, 0.9, 0.12, CHROME))
    bb.append(box(sx * 0.95, 5.16, -0.55, 0.3, 0.12, 0.3, STEEL))
# muzzle crown: flares out, a square rim the petals hinge on, four red rim lamps
bb += octa(0, 0, CROWN[0], 0.5, 0.9, STEEL)
bb += octa(0, 0, CROWN[0] + 0.5, 0.4, 1.1, SLATE)
bb += octa(0, 0, CROWN[0] + 0.9, 0.3, 1.25, STEEL)
bb += ring(CROWN[0] + 0.46, 0.94, 16, 0.1, 0.1, GILDED)
bb += ring(CROWN[1] - 0.04, 1.27, 16, 0.12, 0.1, GILDED)
bb += octa(0, 0, CROWN[1] - 0.02, 0.06, 0.55, DARK)                               # the bore, seen when the petals are open
rl = node('rimlamp')
for k in range(4):
    a = k * math.pi / 2 + math.pi / 4
    rl['boxes'].append(box(1.22 * math.cos(a), CROWN[1] + 0.06, 1.22 * math.sin(a), 0.22, 0.14, 0.22, GLOW_RED, ry=-a))
bar['children'].append(rl)
LEAN = math.asin(HINGE_R / PETAL_L)                                               # closed: tips meet over the bore
for k in range(4):
    a = k * math.pi / 2
    # local frame: +y up the petal, +x outward; node turned to its side of the rim, then leaned in
    p = node('petal_%d' % k, pos=(HINGE_R * math.cos(a), CROWN[1], HINGE_R * math.sin(a)), rot=(0, -a, LEAN))
    pb = p['boxes']
    pb.append(box(0, 0.0, 0, 0.16, 0.16, 1.9, CHROME))                            # hinge barrel
    for y0, h, w in ((0.0, 0.5, 1.9), (0.5, 0.4, 1.3), (0.9, 0.35, 0.8), (1.25, 0.25, 0.36)):
        pb.append(box(0.02, y0 + h / 2, 0, 0.1, h, w, PLATE))
        pb.append(box(0.08, y0 + h / 2, 0, 0.04, h * 0.6, w * 0.5, SLATE))
    pb.append(box(0.07, 0.75, 0, 0.06, 1.4, 0.1, GILDED))                         # spine
    bar['children'].append(p)
fixed['children'].append(bar)

# ---- the gantry: a stout column behind the tube, two clamp arms, gussets, the beacon, two accumulator drums
B += octa(0, GZ, 0.0, 0.5, 1.0, STEEL)
B += octa(0, GZ, 0.5, 9.0, 0.75, SLATE)
for y in (2.2, 4.3, 6.4, 8.4):
    B += octa(0, GZ, y, 0.22, 0.82, DARK)
    B += octa(0, GZ, y + 0.22, 0.06, 0.8, COPPER)
B += octa(0, GZ, 9.5, 0.3, 0.9, STEEL)
B += ring(9.76, 0.92, 8, 0.1, 0.1, GILDED, 1.0, 0.0, 0, GZ)
B += octa(0, GZ, 9.8, 0.25, 0.3, DARK)
fixed['children'].append(node('beacon', boxes=octa(0, GZ, 10.05, 0.4, 0.26, GLOW_WHITE) + [box(0, 10.5, GZ, 0.4, 0.08, 0.4, STEEL)]))
# lower clamp: round the sleeve; carries the two buffer cylinders
B.append(box(0, 4.3, -1.3, 1.6, 0.5, 0.9, STEEL))
B += ring(4.3, 1.12, 16, 0.4, 0.16, STEEL)
B.append(strut(0, 3.2, GZ + 0.7, 0, 4.1, -1.2, 0.2, 0.9, DARK))                    # gusset
for sx in (-1, 1):
    B.append(box(sx * 0.95, 4.5, -0.55, 0.3, 0.5, 0.3, DARK))                      # buffer cylinders
    B.append(box(sx * 0.95, 4.3, -0.85, 0.34, 0.3, 0.5, STEEL))
# upper clamp: a guide ring between the fourth and fifth collars
UY = (COILS[3] + COIL_H + COILS[4]) / 2
B.append(box(0, UY, -1.15, 1.0, 0.4, 0.9, STEEL))
B += ring(UY, 0.92, 16, 0.36, 0.18, STEEL)
B += ring(UY, 0.94, 16, 0.1, 0.2, GILDED)
B.append(strut(0, UY - 1.4, GZ + 0.7, 0, UY - 0.15, -1.0, 0.2, 0.8, DARK))        # gusset
# accumulator drums at the gantry's foot, with a band that fills with the charge
for sx in (-1, 1):
    x = sx * 1.45
    B += octa(x, GZ, 0.0, 0.2, 0.6, STEEL)
    B += octa(x, GZ, 0.2, 1.5, 0.5, COIL)
    B += octa(x, GZ, 1.7, 0.16, 0.56, COPPER)
    B += octa(x, GZ, 1.86, 0.14, 0.3, BRASS)
    B.append(box(sx * 0.9, 0.9, GZ, 0.5, 0.2, 0.2, COPPER))                        # feed pipe to the column
ag = node('accglow')
for sx in (-1, 1):
    ag['boxes'] += ring(1.0, 0.53, 8, 0.9, 0.05, GLOW, 1.0, math.pi / 8, sx * 1.45, GZ)
fixed['children'].append(ag)
# feed pipes from the column to the breech along the floor
for sx in (-0.35, 0.35):
    B.append(box(sx, 0.2, (GZ + 0.7 - BR) / 2 - 0.05, 0.16, 0.16, abs(GZ + 0.7 + BR) + 0.5, COPPER))

# ---- the desk: two plinths a block high (the consoles stand on them) with the middle left open, so the operator
#      sees the slit window between them
desk = node('desk')
db = desk['boxes']
DZ = 2.0
for sx in (-1, 1):
    db.append(box(sx * 1.0, 0.48, DZ, 0.96, 0.96, 0.96, SLATE))
    db.append(box(sx * 1.0, 0.05, DZ, 1.04, 0.1, 1.04, STEEL))
    db.append(box(sx * 1.0, 0.98, DZ, 1.0, 0.04, 1.0, GILDED))
    db.append(box(sx * 1.0, 0.5, DZ + 0.49, 0.5, 0.3, 0.03, sx < 0 and HAZARD or CHROME))   # which console is which
db.append(box(0, 0.12, DZ, 1.1, 0.24, 0.5, STEEL))                                # the kick rail joining them
db.append(box(0, 0.26, DZ, 1.06, 0.04, 0.4, COPPER))
fixed['children'].append(desk)

model = {'glow_from': 10, 'core': [0, 1.2, 0], 'lens': [0, CROWN[1], 0], 'ring': COIL_R,
         'tips': [[0, CROWN[1] + PETAL_L * math.cos(LEAN), 0]],
         'tube': {'coils': [y + COIL_H / 2 for y in COILS], 'muzzle': CROWN[1], 'cradle_x': CRADLE_X, 'lean': LEAN},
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
json.dump(model, open(sys.argv[1] if len(sys.argv) > 1 else '/tmp/rr/courier_tube.json', 'w'))

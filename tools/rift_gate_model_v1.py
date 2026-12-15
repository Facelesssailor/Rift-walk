"""2.161: the Rift Gate. Run:  python3 tools/rift_gate_model.py OUT.json      (writes the model, prints the checks)
                              python3 tools/rift_gate_model.py --check POSED.json [index=rad]   (the checks on any model file)
Then clip_author.py with the output named rift_gate.json, then zfight_check.py --fix, then copy to the machine folder
(docs/rift_gate_model_notes.md has the whole line).

Origin: the centre of the platform's top (the controller is the block under it). +z is the gate's front, +x runs
along the plane to the operator's right as he looks at the front. Platform x -7.5..7.5, z -3.5..3.5.

What it is (docs/references/rift_gate.md, section 5): an upright eight-sided ring, 11 across and 3 deep, standing in
the deck up to its waist, held between two battered buttresses that grip it at its widest point with a yoke each. A
round index ring rides on each face of it (one node: it turns about the ring's axis), six lock shoes sit on the ring's
six corners that are above the deck, a hooded crown housing sits on top with a pointer, and the two seam jaws point
into the opening from the crown and from the sill. A barrier rises across the way on each face and a semaphore
stands to the left of the way on each face.

AUTHORED POSE = dead and sealed: shoes drawn back (a gap of SHOE_GAP to the index ring), jaws shut, vanes flat, locking
bars parked at the +z end of their rails, barriers up, semaphore arms level.

What must be readable on the model:
  powered            lamp strips strip_0..7 (plinth outward, up the buttresses, to the crown); pump shafts turning;
                     vanes a little ajar
  linked             the six shoes hard on the index ring, inset_0..5 lit, the gold mark turned off its parked place,
                     linkband lit
  sealed / open      jaws shut, barriers up, arms level / jaws parted, barriers down in their kerbs, arms dropped
  armed (safety off) a locking bar across each vane bank, safeglow lit
  easing             vanes wide, dump_l and dump_r glowing
  fault              one shoe hanging on its ram, vanes hanging wide, the bars knocked back and leaning, ring off its mark

Named nodes: frame, desk, index, shoe_0..5 (each with a child inset_k), jaw_crown_l, jaw_crown_r, jaw_sill_l,
jaw_sill_r, vane_l_0..3, vane_r_0..3, bar_l, bar_r, barrier_f, barrier_b, sema_f, sema_b, pump_l, pump_r, and the
glow-only nodes strip_0..7, inset_0..5, linkband, safeglow, dump_l, dump_r, lanelamp."""
import json, math, sys
import numpy as np

STEEL, DARK, PLATE, COPPER, BRASS, GRATE, HAZARD, CHROME, RUBBER, RED, GLOW, GLOW_WHITE, AMBER, SCREEN, GLOW_RED, GLASS = range(16)
GILDED, TREAD = 18, 20
SLATE, FLUTED, WEAVE, ENAMEL, DIAL, CARDS = 21, 22, 23, 24, 25, 26
COIL, CANISTER = 27, 28
GLOWS = (GLOW, GLOW_WHITE, AMBER, GLOW_RED)

PI = math.pi
T8 = math.tan(PI / 8)

# ---- the numbers everything hangs on
RC = 3.5                              # the ring's axis is this far above the deck
A_IN, A_DIAG = 3.5, 3.54              # inner flats: the upright and crown flats; the two chamfer flats (a hair back, so
                                      # the 43 cells are clear to their corners)
A_COL, A_OUT = 4.55, 5.5              # the collar (full depth) ends here; the web (the shelf the index ring rides on)
D_COL, D_WEB = 1.5, 1.1               # half depths
IDX_IN, IDX_OUT = 4.95, 5.6           # the index ring. 4.95 is the least that clears the 7-wide sill
IDX_Z0, IDX_Z1 = 1.1, 1.56
IDX_N = 32
SUNK_ARC = True                       # the index ring is a whole ring: about a quarter of it is under the deck, inside the
                                      # platform, as the reference has it ("its lowest part is sunk in the plinth"). A ring
                                      # round a sill 7 wide at deck level cannot be whole and stay above y = 0. False leaves
                                      # out every index box that reaches under the deck as authored: the check then prints
                                      # no sunk boxes, but a GAP comes up out of the deck as soon as the ring is turned.
MARK = 5 * 2 * PI / IDX_N             # the gold mark's parked place: 56.25 deg from +x, 33.75 deg clockwise of the crown
SHOE_A = [math.radians(a) for a in (-22.5, 22.5, 67.5, 202.5, 157.5, 112.5)]    # shoe_0..5; pairs 0+3, 1+4, 2+5 mirror
SHOE_GAP = 0.3
SHOE_R = IDX_OUT + 0.03                # where a shoe's nose meets the ring: its swept edge (the corners of its 32 sides)
JAW_PART = 0.5
CROWN_TIP, SILL_TIP = 6.25, 0.36      # the seam's two ends
PIER_IN = 6.15                        # the buttress's inner face
FACE_X0, FACE_Y0, FACE_K = 7.35, 1.0, 0.35 / 7.0     # its battered outer face: x at y = 1, and how fast it comes in
LEAN = math.atan(FACE_K)
COSL, SINL = math.cos(LEAN), math.sin(LEAN)
PIER_TOP = 8.0
VANE_Y = (4.36, 3.88, 3.40, 2.92)     # hinge heights on the face, vane 0 at the top
VANE_U = -0.21                        # the vane bank sits in a recess 0.3 deep, so an open vane stays inside the platform
REC_Y, REC_Z = (2.05, 4.82), (-1.45, 1.95)
VANE_AJAR, VANE_WIDE, VANE_HANG = 0.14, 0.85, 1.1
BAR_Y, BAR_U, BAR_Z, BAR_TRAVEL = 3.43, -0.03, 1.62, -1.62
BARRIER_Z, BARRIER_Y, BARRIER_DROP = 2.0, 0.72, -0.63
SEMA = ((-4.15, 4.3, 3.28), (4.15, 4.3, -3.28))
SEMA_DROP = 0.87
PUMP = (6.85, 1.9)                    # the pump shaft runs along z through the pier; a coupling disc on each face
POINTER = (0.0, 9.12, 1.71)
TOP = 11.15


def box(cx, cy, cz, w, h, d, mat, rx=0.0, ry=0.0, rz=0.0):
    return [round(cx, 4), round(cy, 4), round(cz, 4), round(w, 4), round(h, 4), round(d, 4), round(rx, 4), round(ry, 4), round(rz, 4), mat, 0.0, 0]


def bx(x0, x1, y0, y1, z0, z1, mat):
    """An upright box by its six limits."""
    return box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, abs(x1 - x0), abs(y1 - y0), abs(z1 - z0), mat)


def node(name=None, pos=(0, 0, 0), boxes=None, children=None, rot=(0, 0, 0)):
    n = {'pos': [round(v, 4) for v in pos], 'rot': [round(v, 4) for v in rot], 'boxes': boxes or [], 'children': children or []}
    if name:
        n['name'] = name
    return n


def rad(th, r0, r1, t0, t1, z0, z1, mat, oy=RC):
    """A box in the ring's own terms: r0..r1 out from the axis along direction th, t0..t1 across it (positive is
    counter-clockwise seen from the front), z0..z1. oy = 0 for boxes inside the index node (its origin is the axis)."""
    c, s = math.cos(th), math.sin(th)
    r, t = (r0 + r1) / 2, (t0 + t1) / 2
    return box(r * c - t * s, oy + r * s + t * c, (z0 + z1) / 2, abs(r1 - r0), abs(t1 - t0), abs(z1 - z0), mat, rz=th)


def polyz(cx, cy, z0, z1, apothem, mat, n=8, step=0.004):
    """A prism with its axis along z: n/2 crossed boxes. Each is a hair longer than the last, so the crossed end
    faces do not lie in one plane."""
    w = 2 * apothem * math.tan(PI / n)
    sg = 1 if z1 >= z0 else -1
    out = []
    for k in range(n // 2):
        zk = z1 + sg * step * k
        out.append(box(cx, cy, (z0 + zk) / 2, 2 * apothem, w, abs(zk - z0), mat, rz=k * 2 * PI / n))
    return out


def polyy(cx, cz, y0, h, apothem, mat, n=8, step=0.004, under=False):
    """The same standing up. under: step the undersides too (for a collar whose underside can be seen)."""
    w = 2 * apothem * math.tan(PI / n)
    out = []
    for k in range(n // 2):
        lo = y0 - (step * k if under else 0.0)
        hi = y0 + h + step * k
        out.append(box(cx, (lo + hi) / 2, cz, 2 * apothem, hi - lo, w, mat, ry=k * 2 * PI / n))
    return out


def strut(x0, y0, z0, x1, y1, z1, w, d, mat):
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    run = math.hypot(dx, dz)
    L = math.hypot(run, dy)
    return box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, L, w, d, mat, ry=-math.atan2(dz, dx), rz=math.atan2(dy, run))


def face_x(y):
    return FACE_X0 - (y - FACE_Y0) * FACE_K


def lean_pt(sx, u, y, z=0.0):
    """A point u out from a buttress's battered outer face, at the height y on the face."""
    return sx * (face_x(y) + u * COSL), y + u * SINL, z


def lbox(sx, u0, u1, y0, y1, z0, z1, mat):
    """A box lying on the battered face: u0..u1 out from it, y0..y1 up it, z0..z1 along it."""
    x, y, _ = lean_pt(sx, (u0 + u1) / 2, (y0 + y1) / 2)
    return box(x, y, (z0 + z1) / 2, u1 - u0, y1 - y0, abs(z1 - z0), mat, rz=sx * LEAN)


def build():
    root = node()
    fixed = node('frame')
    root['children'].append(fixed)
    B = fixed['boxes']
    kids = fixed['children']
    anchors = []                       # fixed boxes that are allowed inside the opening: the jaws' guide rails

    # ================================================================= the fixed ring: five flats above the deck
    for k in range(5):
        th = k * PI / 4
        st = 0.004 if k % 2 else 0.0                                   # neighbours overlap at the corners: not in one plane
        a_in = A_DIAG if k % 2 else A_IN
        B.append(rad(th, a_in, A_COL, -A_COL * T8, A_COL * T8, -(D_COL + st), D_COL + st, STEEL))
        B.append(rad(th, A_COL - 0.05, A_OUT, -A_OUT * T8, A_OUT * T8, -(D_WEB + st), D_WEB + st, PLATE))
    for sx in (-1, 1):
        # where the ring goes into the deck: the body, and the collar stepping in under the index ring's sweep
        B.append(bx(sx * 3.516, sx * 5.6, 0.0, 1.3, -1.14, 1.14, PLATE))
        for (x1, y0, y1, d, xi) in ((4.3, 1.15, 1.7, 1.496, 3.504), (4.05, 0.75, 1.15, 1.492, 3.508), (3.78, 0.35, 0.75, 1.488, 3.512)):
            B.append(bx(sx * xi, sx * x1, y0, y1, -d, d, STEEL))
        # the sill housings: the index ring runs into the deck through these, one on each face
        for sz in (-1, 1):
            B.append(bx(sx * 3.5, sx * 5.6, 0.0, 0.6, sz * 1.02, sz * 1.8, STEEL))
            B.append(bx(sx * 3.52, sx * 5.58, 0.52, 0.58, sz * 1.8, sz * 1.815, GILDED))
            B.append(bx(sx * 4.9, sx * 5.4, 0.12, 0.42, sz * 1.8, sz * 1.82, BRASS))          # inspection plate
        # the trench cover between the ring's foot and the buttress
        B.append(bx(sx * 5.6, sx * PIER_IN, 0.0, 0.55, -1.9, 1.9, TREAD))

    # numbered bearing ticks round the collar, a long one every 45 degrees
    for j in range(-2, 19):
        a = j * PI / 16
        deg = math.degrees(a)
        if any(abs(deg - c) < 13 for c in (0, 180)) or any(abs(deg - c) < 6 for c in (45, 90, 135)):
            continue                                                   # under a yoke cheek or a rib's foot
        long = j % 4 == 0
        for sz in (-1, 1):
            B.append(rad(a, 3.95 if long else 4.0, 4.2, -0.03, 0.03, sz * 1.49, sz * 1.522, BRASS))

    # ================================================================= the index ring (one node, origin on the axis)
    idx = node('index', pos=(0, RC, 0))
    L = 2 * IDX_OUT * math.tan(PI / IDX_N)
    for j in range(IDX_N):
        a = j * 2 * PI / IDX_N
        st = 0.004 if j % 2 else 0.0
        for sz in (-1, 1):
            idx['boxes'].append(rad(a, IDX_IN, IDX_OUT, -L / 2, L / 2, sz * (IDX_Z0 - st), sz * (IDX_Z1 + st), SLATE if j % 2 else DIAL, oy=0))
            idx['boxes'].append(rad(a + PI / IDX_N, 5.22, 5.33, -0.055, 0.055, sz * 1.55, sz * 1.59, BRASS, oy=0))   # a bolt on every joint
    for sz in (-1, 1):                                                 # the gold mark, and a pip on its middle
        idx['boxes'].append(rad(MARK, IDX_IN + 0.03, IDX_OUT - 0.03, -0.36, 0.36, sz * 1.5, sz * 1.582, WEAVE, oy=0))
        idx['boxes'].append(rad(MARK, 5.12, 5.42, -0.09, 0.09, sz * 1.5, sz * 1.595, BRASS, oy=0))
    if not SUNK_ARC:
        def low(b):
            c, s_ = abs(math.cos(b[8])), abs(math.sin(b[8]))
            return RC + b[1] - (b[3] * s_ + b[4] * c) / 2
        idx['boxes'] = [b for b in idx['boxes'] if low(b) >= -0.01]
    kids.append(idx)

    # ================================================================= coil ribs with the roller trucks, on the flats
    def rollers(th, t0, t1, r1):
        for sz in (-1, 1):
            for sg in (-1, 1):
                B.append(rad(th, A_COL + 0.03, r1, sg * t0, sg * t1, sz * IDX_Z0, sz * 1.5, CHROME))
                B.append(rad(th, A_COL + 0.1, r1 - 0.07, sg * (t0 + 0.08), sg * (t1 - 0.08), sz * 1.5, sz * 1.53, BRASS))
    for th in (PI / 4, 3 * PI / 4):
        for sz in (-1, 1):
            B.append(rad(th, 4.0, 4.52, -0.34, 0.34, sz * 1.5, sz * 1.84, STEEL))               # the rib's foot on the collar
            B.append(rad(th, 4.4, 5.88, -0.3, 0.3, sz * 1.6, sz * 1.82, COIL))                  # the bridge over the index ring
            for r in (4.66, 5.28, 5.74):
                B.append(rad(th, r - 0.06, r + 0.06, -0.2, -0.08, sz * 1.82, sz * 1.86, BRASS))  # truck bolts
                B.append(rad(th, r - 0.06, r + 0.06, 0.08, 0.2, sz * 1.82, sz * 1.86, BRASS))
        B.append(rad(th, A_OUT - 0.05, 5.7, -0.26, 0.26, -1.05, 1.05, STEEL))                    # pedestal on the rim
        B.append(rad(th, 5.66, 5.9, -0.31, 0.31, -1.8, 1.8, COIL))                               # the bar over the rim
        rollers(th, 0.38, 0.7, 4.88)

    # ================================================================= the six lock shoes, on the corners above the deck
    for k, th in enumerate(SHOE_A):
        # fixed: the boss on the corner, the two ram housings, the gaiters
        B.append(rad(th, 5.75, 6.48, -0.36, 0.36, -1.08, 1.08, STEEL))
        B.append(rad(th, 6.3, 6.5, -0.3, 0.3, -1.0, 1.0, GILDED))
        for sz in (-1, 1):
            B.append(rad(th, 6.25, 6.48, -0.3, 0.3, sz * 1.08, sz * 1.6, STEEL))
            B.append(rad(th, 6.2, 6.27, -0.17, 0.17, sz * 1.16, sz * 1.5, RUBBER))
            B.append(rad(th, 6.3, 6.4, -0.2, 0.2, sz * 1.6, sz * 1.63, BRASS))
        # moving: a wedge pad on each face on its ram; x is outward along the radius from the ring's edge
        sh = node('shoe_%d' % k, pos=(SHOE_R * math.cos(th), RC + SHOE_R * math.sin(th), 0), rot=(0, 0, th))
        ins = node('inset_%d' % k)
        for sz in (-1, 1):
            zc = sz * 1.33
            sh['boxes'] += [box(SHOE_GAP + 0.06, 0, zc, 0.12, 0.4, 0.42, COPPER),               # the nose
                            box(SHOE_GAP + 0.21, 0, zc, 0.18, 0.64, 0.42, BRASS),               # the pad
                            box(SHOE_GAP + 0.41, 0, zc, 0.26, 0.14, 0.14, CHROME)]              # the ram
            ins['boxes'].append(box(SHOE_GAP + 0.21, 0, sz * 1.5525, 0.1, 0.4, 0.025, GLOW))
        sh['children'].append(ins)
        kids.append(sh)

    # ================================================================= the crown housing and its pointer
    B.append(bx(-1.5, 1.5, 8.98, 9.3, -1.05, 1.05, STEEL))                                       # between the two index rings
    B.append(bx(-1.55, 1.55, 9.3, 11.0, -1.78, 1.78, SLATE))                                     # the hood
    B.append(bx(-1.65, 1.65, 11.0, TOP, -1.88, 1.88, STEEL))
    B.append(bx(-1.6, 1.6, 10.9, 10.98, -1.82, 1.82, GILDED))
    for sz in (-1, 1):
        B.append(bx(-1.45, 1.45, 9.34, 9.56, sz * 1.78, sz * 1.8, DIAL))                         # the bearing scale over the ring
        B.append(bx(-0.5, 0.5, 9.85, 10.3, sz * 1.78, sz * 1.8, BRASS))                          # the maker's plate
        B.append(bx(-0.09, 0.09, POINTER[1], 9.36, sz * 1.62, sz * 1.83, WEAVE))                 # the pointer
        B.append(bx(-0.16, 0.16, 9.3, 9.42, sz * 1.8, sz * 1.86, BRASS))
    for sx in (-1, 1):
        B.append(bx(sx * 1.55, sx * 1.85, 9.0, 10.2, -1.05, 1.05, STEEL))                        # a shoulder each side
        B.append(bx(sx * 1.85, sx * 1.87, 9.45, 10.05, -0.8, 0.8, GRATE))                        # with a grille
        B.append(bx(sx * 1.53, sx * 1.87, 10.2, 10.26, -1.08, 1.08, GILDED))
    s7 = node('strip_7', boxes=[bx(-1.2, 1.2, 10.5, 10.62, sz * 1.78, sz * 1.805, GLOW) for sz in (-1, 1)])

    # ================================================================= the jaws: two halves each, meeting on x = 0
    for sz in (-1, 1):                                                 # guide rails: the only fixed things in the opening
        for (y0, y1) in ((6.9, 7.0), (0.0, 0.08)):
            b = bx(-1.45, 1.45, y0, y1, sz * 0.34, sz * 0.48, GILDED)
            B.append(b); anchors.append(id(b))
    def jaw(name, sx, up):
        """up = 1: the sill jaw, standing on the deck; up = -1: the crown jaw, hanging from the crown flat."""
        base = 0.0 if up > 0 else 7.0
        n = node(name)
        def lay(x0, x1, a, b, hz, mat):
            n['boxes'].append(bx(sx * x0, sx * x1, base + up * a, base + up * b, -hz, hz, mat))
        if up > 0:
            lay(0.0, 0.9, 0.0, 0.14, 0.32, STEEL); lay(0.0, 0.5, 0.14, 0.26, 0.22, COPPER); lay(0.0, 0.22, 0.26, SILL_TIP, 0.14, WEAVE)
        else:
            lay(0.0, 0.9, 0.0, 0.28, 0.32, STEEL); lay(0.0, 0.5, 0.28, 0.55, 0.22, COPPER); lay(0.0, 0.22, 0.55, 7.0 - CROWN_TIP, 0.14, WEAVE)
        lay(0.6, 0.84, 0.03, 0.1 if up > 0 else 0.2, 0.34, BRASS)                                # the slide's keeper
        return n
    kids += [jaw('jaw_crown_l', -1, -1), jaw('jaw_crown_r', 1, -1), jaw('jaw_sill_l', -1, 1), jaw('jaw_sill_r', 1, 1)]

    # ================================================================= the buttresses
    strips = [node('strip_%d' % i) for i in range(7)] + [s7]
    dump = {-1: node('dump_l'), 1: node('dump_r')}
    for sx in (-1, 1):
        tag = 'l' if sx < 0 else 'r'
        B.append(bx(sx * PIER_IN, sx * 7.47, 0.0, 1.0, -2.5, 2.5, STEEL))                        # the foot
        B.append(bx(sx * PIER_IN, sx * 6.85, 1.0, PIER_TOP, -2.1, 2.1, PLATE))                   # the pier's upright core
        # the battered outer slab: a back, and a front layer left open where the vane bank sits
        B.append(lbox(sx, -0.55, -0.3, 0.96, PIER_TOP, -2.08, 2.08, STEEL))
        B.append(lbox(sx, -0.3, 0.0, 0.96, REC_Y[0], -2.08, 2.08, STEEL))
        B.append(lbox(sx, -0.3, 0.0, REC_Y[1], PIER_TOP, -2.08, 2.08, STEEL))
        B.append(lbox(sx, -0.3, 0.0, REC_Y[0], REC_Y[1], -2.08, REC_Z[0], STEEL))
        B.append(lbox(sx, -0.3, 0.0, REC_Y[0], REC_Y[1], REC_Z[1], 2.08, STEEL))
        B.append(bx(sx * 6.05, sx * 7.1, PIER_TOP, 8.25, -2.2, 2.2, STEEL))                      # the cap
        B.append(bx(sx * 6.1, sx * 7.05, 7.86, 7.94, -2.13, 2.13, GILDED))
        for sz in (-1, 1):
            B.append(bx(sx * (PIER_IN + 0.02), sx * 7.45, 0.9, 0.98, sz * 2.5, sz * 2.515, GILDED))   # a gold line round the foot
        B.append(bx(sx * 7.47, sx * 7.485, 0.9, 0.98, -2.48, 2.48, GILDED))
        # the yoke: a cheek over each face of the ring at its widest point, a trunnion in each, the block between
        B.append(bx(sx * A_OUT, sx * (PIER_IN + 0.05), 2.95, 4.05, -1.05, 1.05, STEEL))
        for sz in (-1, 1):
            B.append(bx(sx * 4.45, sx * 6.2, 2.8, 4.2, sz * 1.62, sz * 2.12, STEEL))
            B.append(bx(sx * 4.5, sx * 6.1, 4.2, 4.38, sz * 1.64, sz * 2.1, COIL))
            B.append(bx(sx * 4.5, sx * 6.1, 2.62, 2.8, sz * 1.64, sz * 2.1, COIL))
            B.extend(polyz(sx * 5.05, RC, sz * 2.12, sz * 2.26, 0.46, CHROME))
            B.extend(polyz(sx * 5.05, RC, sz * 2.12, sz * 2.34, 0.2, BRASS))
            for (dx_, dy_) in ((-0.5, -0.52), (0.62, -0.52), (-0.5, 0.52), (0.62, 0.52)):
                B.append(bx(sx * (5.05 + dx_ - 0.06), sx * (5.05 + dx_ + 0.06), RC + dy_ - 0.06, RC + dy_ + 0.06, sz * 2.12, sz * 2.16, BRASS))
        th0 = 0.0 if sx > 0 else PI
        for sz in (-1, 1):                                             # the rollers showing above and below each cheek
            for sg in (-1, 1):
                B.append(rad(th0, A_COL + 0.03, 4.8, sg * 0.82, sg * 1.1, sz * IDX_Z0, sz * 1.5, CHROME))
                B.append(rad(th0, A_COL + 0.1, 4.73, sg * 0.9, sg * 1.02, sz * 1.5, sz * 1.53, BRASS))
        # the head arm: from the pier's head in over the ring to the rib on its upper flat, and the haunch under it
        B.append(strut(sx * 6.3, 7.6, 0, sx * 4.1, 7.35, 0, 0.8, 2.0, STEEL))
        B.append(strut(sx * 6.3, 8.01, 0, sx * 4.1, 7.76, 0, 0.05, 0.5, GILDED))
        B.append(strut(sx * 6.2, 6.55, 0, sx * 5.35, 7.15, 0, 0.4, 1.6, STEEL))
        # the pump: a casing on the pier's front and back, the shaft through the pier (its own node) with a coupling
        # disc on each end; the cable trunk from each casing over the foot and down to the platform
        px, py = sx * PUMP[0], PUMP[1]
        pm = node('pump_%s' % tag, pos=(px, py, 0))
        pm['boxes'].append(box(0, 0, 0, 0.14, 0.14, 4.7, CHROME))
        for sz in (-1, 1):
            B.append(bx(px - 0.35, px + 0.35, 1.4, 2.4, sz * 2.06, sz * 2.3, CANISTER))
            B.append(bx(px - 0.38, px + 0.38, 1.36, 1.44, sz * 2.06, sz * 2.33, COPPER))
            B.append(bx(px - 0.05, px + 0.05, 1.0, 1.4, sz * 2.1, sz * 2.2, COPPER))
            B.append(bx(px - 0.045, px + 0.045, 1.0, 1.08, sz * 2.14, sz * 2.56, COPPER))
            B.append(bx(px - 0.055, px + 0.055, 0.0, 1.07, sz * 2.5, sz * 2.58, COPPER))
            B.append(bx(px - 0.09, px + 0.09, 0.5, 0.58, sz * 2.5, sz * 2.6, BRASS))
            pm['boxes'] += polyz(0, 0, sz * 2.3, sz * 2.42, 0.32, BRASS, step=0.003)              # the coupling disc
            pm['boxes'] += polyz(0, 0, sz * 2.3, sz * 2.5, 0.11, CHROME, step=0.003)              # the shaft's end
            for (kx, ky) in ((0.21, 0.0), (-0.21, 0.0), (0.0, 0.21)):                             # three keys, not four: shows the turning
                pm['boxes'].append(box(kx, ky, sz * 2.445, 0.1, 0.1, 0.05, COPPER))
        kids.append(pm)
        # the vane bank in its recess: a louvred back, the bar's two rails, wear streaks under it
        B.append(lbox(sx, -0.3, -0.27, REC_Y[0], REC_Y[1], REC_Z[0], REC_Z[1], DARK))
        B.append(lbox(sx, -0.27, 0.06, 4.6, 4.74, -0.25, REC_Z[1], STEEL))
        B.append(lbox(sx, -0.27, 0.06, 2.13, 2.27, -0.25, REC_Z[1], STEEL))
        for (z, y0) in ((-0.85, 1.5), (-0.3, 1.3), (0.35, 1.58), (0.9, 1.4)):
            B.append(lbox(sx, 0.0, 0.012, y0, REC_Y[0], z - 0.05, z + 0.05, RUBBER))
        for i, yh in enumerate(VANE_Y):
            x, y, _ = lean_pt(sx, VANE_U, yh)
            v = node('vane_%s_%d' % (tag, i), pos=(x, y, 0), rot=(0, 0 if sx > 0 else PI, LEAN))
            v['boxes'] += [box(0, 0, 0, 0.07, 0.07, 2.52, COPPER),                                # hinge barrel
                           box(0, -0.225, 0, 0.05, 0.43, 2.44, FLUTED),                           # the slat, hanging from it
                           box(0.03, -0.42, 0, 0.05, 0.05, 2.44, GILDED)]                         # its lip
            kids.append(v)
        x, y, _ = lean_pt(sx, BAR_U, BAR_Y)
        kids.append(node('bar_%s' % tag, pos=(x, y, BAR_Z), rot=(0, 0, sx * LEAN),
                         boxes=[box(0, 0, 0, 0.1, 2.2, 0.24, RED), box(0, 1.13, 0, 0.16, 0.14, 0.3, STEEL), box(0, -1.13, 0, 0.16, 0.14, 0.3, STEEL),
                                box(sx * 0.06, 0, 0, 0.06, 0.3, 0.16, BRASS)]))
        # two dump bars above the bank: a block with fins, the glow between the fins
        for yb in (5.15, 5.95):
            B.append(lbox(sx, 0.0, 0.16, yb, yb + 0.5, -1.15, 1.15, STEEL))
            for j in range(7):
                z = -1.05 + j * 0.35
                B.append(lbox(sx, 0.16, 0.3, yb - 0.03, yb + 0.53, z - 0.045, z + 0.045, PLATE))
            dump[sx]['boxes'].append(lbox(sx, 0.16, 0.185, yb + 0.06, yb + 0.44, -1.0, 1.0, AMBER))
        # lamp strips: two along the sill housings, four up the pier, one up the ring's flat to the crown
        for sz in (-1, 1):
            strips[0]['boxes'].append(bx(sx * 3.6, sx * 4.5, 0.6, 0.625, sz * 1.62, sz * 1.76, GLOW))
            strips[1]['boxes'].append(bx(sx * 4.62, sx * 5.56, 0.6, 0.625, sz * 1.62, sz * 1.76, GLOW))
            for i, (y0, y1) in enumerate(((1.15, 2.55), (2.7, 4.3), (4.45, 6.05), (6.2, 7.75))):
                strips[2 + i]['boxes'].append(bx(sx * 6.24, sx * 6.36, y0, y1, sz * 2.1, sz * 2.125, GLOW))
        th = PI / 4 if sx > 0 else 3 * PI / 4
        strips[6]['boxes'].append(rad(th, A_OUT, A_OUT + 0.025, sx * 0.42, sx * 1.82, -0.07, 0.07, GLOW))
    kids += strips + [dump[-1], dump[1]]

    # ================================================================= glow bands on the ring's faces
    lb, sg = node('linkband'), node('safeglow')
    for k in range(5):
        th = k * PI / 4
        st = 0.004 if k % 2 else 0.0
        a_in = A_DIAG if k % 2 else A_IN
        for sz in (-1, 1):
            lb['boxes'].append(rad(th, 4.33, 4.43, -4.43 * T8, 4.43 * T8, sz * 1.49, sz * (1.53 + st), GLOW))
            sg['boxes'].append(rad(th, a_in + 0.06, a_in + 0.14, -(a_in + 0.14) * T8, (a_in + 0.14) * T8, sz * 1.49, sz * (1.528 + st), AMBER))
    for sx in (-1, 1):
        for sz in (-1, 1):
            sg['boxes'].append(bx(sx * 3.56, sx * 3.64, 0.36, 2.0, sz * 1.48, sz * 1.524, AMBER))
    kids += [lb, sg]
    kids.append(node('lanelamp', boxes=[bx(sx * 1.29, sx * 1.41, 0.0, 0.03, sz * 0.56, sz * 1.2, GLOW) for sx in (-1, 1) for sz in (-1, 1)]))

    # ================================================================= barriers: a bar between two posts, sinking into its kerbs
    for sz, tag in ((1, 'f'), (-1, 'b')):
        z = sz * BARRIER_Z
        for sx in (-1, 1):
            B.append(bx(sx * 3.52, sx * 4.02, 0.0, 1.0, z - 0.26, z + 0.26, STEEL))               # the post the bar runs in
            B.append(bx(sx * 3.5, sx * 4.04, 1.0, 1.06, z - 0.28, z + 0.28, GILDED))
            B.append(bx(sx * 3.515, sx * 3.53, 0.02, 0.96, z - 0.2, z + 0.2, RUBBER))             # the slot
        for s2 in (-1, 1):                                             # rail-height chequer kerbs either side of the bar's slot
            B.append(bx(-3.5, 3.5, 0.0, 0.2, z + s2 * 0.22, z + s2 * 0.34, TREAD))
            a = math.atan2(0.2, 0.4)
            B.append(box(0, 0.12, z + s2 * 0.54, 7.0, 0.04, math.hypot(0.4, 0.2), TREAD, rx=s2 * a))   # the ramp down to the deck
        kids.append(node('barrier_%s' % tag, pos=(0, BARRIER_Y, z),
                         boxes=[box(0, 0, 0, 7.0, 0.17, 0.4, HAZARD), box(0, 0.1, 0, 6.96, 0.03, 0.2, CHROME)]))

    # ================================================================= semaphores: a post left of the way on each face
    for (px, py, pz), tag in zip(SEMA, 'fb'):
        sz = 1 if pz > 0 else -1
        cz = sz * 2.95
        B.extend(polyy(px, cz, 0.0, 0.25, 0.34, STEEL))
        B.extend(polyy(px, cz, 0.25, 0.9, 0.3, STEEL))
        B.extend(polyy(px, cz, 1.15, 1.45, 0.24, FLUTED))
        B.extend(polyy(px, cz, 2.6, 2.15, 0.2, FLUTED))
        for y in (1.15, 2.56, 4.0):
            B.extend(polyy(px, cz, y, 0.1, 0.27, GILDED, under=True))
        B.extend(polyy(px, cz, 4.75, 0.12, 0.27, STEEL, under=True))
        B.extend(polyy(px, cz, 4.87, 0.3, 0.1, BRASS))
        B.append(bx(px - 0.2, px + 0.2, py - 0.28, py + 0.28, cz + sz * 0.19, cz + sz * 0.285, STEEL))    # the bracket
        B.append(bx(px - 0.08, px + 0.08, py - 0.08, py + 0.08, cz + sz * 0.28, cz + sz * 0.41, CHROME))  # the pivot pin
        arm = node('sema_%s' % tag, pos=(px, py, pz), rot=(0, 0 if sz > 0 else PI, 0))
        arm['boxes'] += [box(-1.0, 0, 0, 2.0, 0.32, 0.07, RED), box(-1.55, 0, 0, 0.22, 0.33, 0.084, CHROME),
                         box(-1.97, 0, 0, 0.07, 0.34, 0.09, GILDED), box(0, 0, 0, 0.3, 0.3, 0.1, STEEL),
                         box(0.3, 0, 0, 0.36, 0.24, 0.06, BRASS)]
        kids.append(arm)

    # ================================================================= the desk: three cells at the -x end of the front row
    desk = node('desk')
    for i, cx in enumerate((-7.0, -6.0, -5.0)):
        desk['boxes'] += [bx(cx - 0.48, cx + 0.48, 0.0, 0.96, 2.52, 3.48, SLATE), bx(cx - 0.5, cx + 0.5, 0.0, 0.1, 2.51, 3.5, STEEL),
                          bx(cx - 0.49, cx + 0.49, 0.96, 1.0, 2.51, 3.49, GILDED if i != 1 else STEEL)]
    desk['boxes'] += [bx(-7.2, -6.8, 0.35, 0.65, 3.48, 3.5, HAZARD), bx(-5.2, -4.8, 0.35, 0.65, 3.48, 3.5, CHROME)]
    kids.append(desk)

    opening = [[x, y] for y in range(7) for x in range(-3, 4) if abs(x) <= (3 if y < 5 else 2 if y == 5 else 1)]
    dch = A_DIAG * math.sqrt(2) + RC                                   # the chamfer flat is x + y = this
    gate = {'opening': opening, 'ring_r': round((IDX_IN + IDX_OUT) / 2, 4), 'ring_z': IDX_Z1, 'sill_y': SILL_TIP, 'crown_y': CROWN_TIP,
            'pointer': list(POINTER),
            # extras (not asked for; here so nothing has to be measured off the model twice)
            'centre': [0, RC, 0], 'ring_in': IDX_IN, 'ring_out': IDX_OUT, 'inner': A_IN, 'half_depth': D_COL,
            'outline': [[-3.5, 0], [3.5, 0], [3.5, round(dch - 3.5, 4)], [round(dch - 7.0, 4), 7.0], [round(7.0 - dch, 4), 7.0], [-3.5, round(dch - 3.5, 4)]],
            'mark': round(MARK, 5), 'slew': round(2 * PI / 3, 5), 'shoes': [round(a, 5) for a in SHOE_A], 'shoe_gap': SHOE_GAP,
            'jaw_part': JAW_PART, 'barrier_z': BARRIER_Z, 'barrier_drop': BARRIER_DROP, 'sema': [list(p) for p in SEMA], 'sema_drop': SEMA_DROP,
            'vane_y': list(VANE_Y), 'vane_ajar': VANE_AJAR, 'vane_wide': VANE_WIDE, 'vane_hang': VANE_HANG, 'bar_travel': BAR_TRAVEL,
            'pumps': [[PUMP[0], PUMP[1], 0], [-PUMP[0], PUMP[1], 0]], 'pump_axis': 'z', 'lean': round(LEAN, 5), 'pier_top': 8.25, 'top': TOP, 'strips': 8}
    model = {'glow_from': 10, 'core': [0, RC, 0], 'lens': [0, 7.0, 0], 'ring': IDX_OUT, 'tips': [[0, TOP, 0]], 'gate': gate, 'root': root}
    return model, anchors


# ---------------------------------------------------------------------------------------------------- the checks
def rot_xyz(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
    Yy = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
    Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
    return X @ Yy @ Z


def tr(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M


GLOW_NODES = ('strip_', 'inset_', 'linkband', 'safeglow', 'dump_', 'lanelamp')
WANTED = ['frame', 'index'] + ['shoe_%d' % i for i in range(6)] + ['jaw_crown_l', 'jaw_crown_r', 'jaw_sill_l', 'jaw_sill_r'] \
    + ['vane_%s_%d' % (s, i) for s in 'lr' for i in range(4)] + ['bar_l', 'bar_r', 'barrier_f', 'barrier_b', 'sema_f', 'sema_b', 'pump_l', 'pump_r'] \
    + ['strip_%d' % i for i in range(8)] + ['inset_%d' % i for i in range(6)] + ['linkband', 'safeglow', 'dump_l', 'dump_r', 'lanelamp']


def check(model, label='', anchors=(), turn=None):
    """The contact check (every box must connect, through boxes that touch, down to the ground; none under it; none
    outside the platform), the glow nodes, the names, and the opening. turn: extra rotation of the index node about z."""
    root = model['root']
    allb, names = [], set()
    def walk(n, M, path):
        M = M @ tr(*n['pos']) @ rot_xyz(*n['rot'])
        if turn and n.get('name') == 'index':
            M = M @ rot_xyz(0, 0, turn)
        if n.get('name'):
            names.add(n['name'])
        name = path + (n.get('name') or '')
        for b in n['boxes']:
            BM = M @ tr(*b[:3]) @ rot_xyz(*b[6:9])
            pts = np.array([(BM @ np.array([sx * b[3], sy * b[4], sz * b[5], 1.0]))[:3] for sx in (-.5, .5) for sy in (-.5, .5) for sz in (-.5, .5)])
            allb.append((pts.min(0), pts.max(0), name, b, BM))
        for c in n['children']:
            walk(c, M, name + '/')
    walk(root, np.eye(4), '')
    n = len(allb)
    lo = np.array([b[0] for b in allb]); hi = np.array([b[1] for b in allb])
    TOL = 0.05
    parent = list(range(n))
    def find(i):
        while parent[i] != i:
            parent[i] = parent[parent[i]]; i = parent[i]
        return i
    order = np.argsort(lo[:, 0])
    for ii in range(n):
        i = order[ii]
        for jj in range(ii + 1, n):
            j = order[jj]
            if lo[j, 0] > hi[i, 0] + TOL:
                break
            if lo[i, 1] <= hi[j, 1] + TOL and lo[j, 1] <= hi[i, 1] + TOL and lo[i, 2] <= hi[j, 2] + TOL and lo[j, 2] <= hi[i, 2] + TOL:
                parent[find(i)] = find(j)
    ground = {find(i) for i in range(n) if lo[i, 1] <= TOL}
    floating = [allb[i][2] + ' ' + str(allb[i][3][:6]) for i in range(n) if find(i) not in ground]
    under = [allb[i][2] for i in range(n) if lo[i, 1] < -0.01]
    sunk = [u for u in under if u.split('/')[-1] == 'index']
    outside = sorted({allb[i][2] for i in range(n) if max(abs(lo[i, 0]), abs(hi[i, 0])) > 7.5001 or max(abs(lo[i, 2]), abs(hi[i, 2])) > 3.5001})
    def glow_only(nd, bad):
        nm = nd.get('name', '')
        if nm.startswith(GLOW_NODES) and any(b[9] not in GLOWS for b in nd['boxes']):
            bad.append(nm)
        for c in nd['children']:
            glow_only(c, bad)
        return bad
    # the opening: the 43 cells, one block deep round the plane, sampled; and the same outline through the ring's whole depth
    cells = model.get('gate', {}).get('opening', [])
    g = np.linspace(0.02, 0.98, 7)
    def inside(zs, skip):
        P = np.array([(cx - 0.5 + u, cy + v, z, 1.0) for cx, cy in cells for u in g for v in g for z in zs])
        hit = {}
        for i in range(n):
            nm = allb[i][2].split('/')[-1]
            if skip(nm, allb[i][3]):
                continue
            if hi[i, 1] < 0.0 or lo[i, 0] > 3.5 or hi[i, 0] < -3.5 or lo[i, 1] > 7.0 or lo[i, 2] > max(zs) or hi[i, 2] < min(zs):
                continue
            q = (np.linalg.inv(allb[i][4]) @ P.T).T[:, :3]
            m = np.all(np.abs(q) <= np.array(allb[i][3][3:6]) / 2 - 1e-6, axis=1)
            if m.any():
                hit[allb[i][2]] = hit.get(allb[i][2], 0) + 1
        return hit
    aid = set(anchors)
    plane = inside((-0.49, -0.25, 0.0, 0.25, 0.49), lambda nm, b: nm.startswith('jaw_') or id(b) in aid or (not aid and nm == 'frame' and b[9] == GILDED and abs(b[2]) < 0.5 and b[4] <= 0.11))
    deep = inside((-1.45, -1.2, -0.9, -0.6, 0.6, 0.9, 1.2, 1.45), lambda nm, b: nm.startswith('jaw_'))
    print('%s%d boxes; footprint +-%.3f x +-%.3f; top %.3f' % (label, n, max(abs(lo[:, 0]).max(), abs(hi[:, 0]).max()), max(abs(lo[:, 2]).max(), abs(hi[:, 2]).max()), hi[:, 1].max()))
    print('  floating:', len(floating), floating[:12])
    print('  underground:', len(under) - len(sunk), sorted(set(under) - set(sunk))[:12], '| the index ring\'s arc under the deck: %d boxes, lowest %.2f' % (len(sunk), lo[:, 1].min()) if sunk else '')
    print('  outside the 15 x 7:', outside)
    print('  glow nodes with a box that is not a glow tile:', glow_only(root, []))
    print('  named nodes missing:', [w for w in WANTED if w not in names])
    print('  boxes in the 43 cells within half a block of the plane (jaws and their guide rails aside):', plane)
    print('  boxes in the opening\'s outline further out, to the ring\'s faces (jaws aside):', deep)
    return len(floating), len(under) - len(sunk), len(sunk)


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == '--check':
        m = json.load(open(sys.argv[2]))
        turn = None
        for a in sys.argv[3:]:
            if a.startswith('index='):
                turn = float(a.split('=')[1])
        check(m, sys.argv[2].split('/')[-1] + ': ', turn=turn)
    else:
        model, anchors = build()
        check(model, 'authored: ', anchors)
        for t in (0.6, 2 * PI / 3, 2.5):
            f, u, s = check(model, 'index turned %.2f: ' % t, anchors, turn=t)
        print('gate:', json.dumps(model['gate']))
        json.dump(model, open(sys.argv[1] if len(sys.argv) > 1 else '/tmp/rr/gate/rift_gate.json', 'w'))

"""2.170: the supersized Rift Gate's own model (owner: "its own model, detailed for its size, not the small Rift Gate
scaled up"). Run:
    python3 tools/rift_gate_large_model.py OUT.json                     (writes the model, prints the checks)
    python3 tools/rift_gate_large_model.py --check POSED.json [index=rad] (the checks on any model file)
Then clip_author.py with the output named rift_gate_large.json, then zfight_check.py --fix, then copy to the machine
folder (docs/references/supersized_gate_notes.md has the whole line). Do not pipe this into head.

The same machine as tools/rift_gate_model.py, part for part and node for node (the clip names and bones are the small
gate's, so the renderer's animation driver plays it as it is), laid out 13/7 the size, because the opening is: the
liner's inner outline, the ring's axis, the emitter arms' hinges and lengths and every moving part's travel are the
small gate's numbers times S = 13/7 exactly, so the portal, the beams and the opening's cells line up as they did.
What is NOT scaled is the detail: bolts, seams, plate and band thicknesses, rails, rungs and handrails keep real
sizes (a bolt is a bolt and a ladder rung is 0.3 apart on any machine), and where the small gate has one of a thing
over a length the large one has as many as that length takes at the same pitch:
  ring      liner panels at the same 1.3 pitch (twice as many), a second seam round each face; coil packs at the same
            pitch, eleven grille bars instead of five; two bolt rows on each face of the outer ring; ribs along the
            whole rim; a 96-segment index ring with 180 teeth (pinions of 30 teeth, still 6 to 1), nine roller trucks a
            face with three rollers each; twin motors on each gearbox, cooling fins, an oil glass
  shoes     twin rams a face, three teeth on the nose (the index ring's pitch), bolted housings
  buttress  six bays (was three) of truss with X-braces, a vane bank of ten (was six), human-size ladder and cage,
            walkway and handrails; the platform's edge: its outer face now ends on the platform (x 13.5), where the
            scaled small gate stood 0.43 over it
  booms     lattice booms (two chords and lacing) instead of solid bars: a 7.3-block barrier is a truss
  caps      rings every 0.3 on each telescoping stage, twelve-sided cans, an insulator stack on top
  crown     a railed roof, two doors a face, nine louvres a side
  deck      seams and more drains on the way (all under 0.03 high), the trench grilles in more sections
The desk is the small gate's desk at its own size at the platform's front left corner (cells -13..-11, 1, 6), as the
code expects; it is part of this model now (the renderer no longer moves it).

Origin: the centre of the platform's top. +z is the gate's front, +x along the plane to the operator's right.
Platform x -13.5..13.5, z -6.5..6.5. Ring axis y 6.5. Authored pose = dead and sealed, as the small gate's."""
import json, math, os, sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import rift_gate_model as G
from rift_gate_model import (STEEL, DARK, PLATE, COPPER, BRASS, GRATE, HAZARD, CHROME, RUBBER, RED, GLOW, GLOW_WHITE, AMBER,
                             GLOW_RED, GLASS, GILDED, TREAD, SLATE, FLUTED, WEAVE, DIAL, CARDS, COIL, CANISTER, GLOWS,
                             box, node, mx, mz, Rx, Ry, Rz, euler, obox, beam, polyz, polyy, polyx, PI, S2)

S = 13.0 / 7.0
# ---------------------------------------------------------------- the small gate's numbers, times S
RC = 3.5 * S                                          # ring axis 6.5
DG = 0.04 * S
A_IN, A_LIN, A_STA, A_OUT = 3.5 * S, 3.85 * S, 4.6 * S, 5.5 * S
Z_LIN = Z_OUT = 1.45 * S
Z_STA = 1.06 * S
Z_BODY = 0.86 * S                                     # the stator body's half depth (the coil packs sit on it)
IDX_IN, IDX_MID, IDX_ROOT, IDX_OUT = 4.95 * S, 5.17 * S, 5.42 * S, 5.6 * S
IDX_Z0, IDX_Z1 = 1.47 * S, 1.75 * S
IDX_N, TEETH = 96, 180
RP = (IDX_ROOT + IDX_OUT) / 2
PIN_R = RP / 6.0                                      # the renderer turns the pinions 6x the index ring, the other way
PIN_C = RP + PIN_R
PIN_TEETH = TEETH // 6
GEAR_A = (PI / 4, 3 * PI / 4)
MARK = G.MARK
SHOE_A = G.SHOE_A
SHOE_GAP = G.SHOE_GAP * S
SHOE_R = IDX_OUT + 0.03
PIN_DROP = G.PIN_DROP * S
PIER_IN = 6.15 * S
FOOT_X0 = 5.95 * S
EDGE_X, EDGE_Z = 13.5, 6.5                            # the platform
FACE_Y0, FACE_K = 0.4 * S, G.FACE_K
FACE_X0 = 13.2                                        # the battered outer face at y FACE_Y0 (the small gate's 7.3 x S would stand off the platform)
LEAN = math.atan(FACE_K)
COSL, SINL = math.cos(LEAN), math.sin(LEAN)
PIER_TOP = 7.75 * S
WALK_Y = 7.95 * S
REC_Y, REC_Z = (1.75 * S, 5.32 * S), (-1.3 * S, 1.95 * S)
N_VANE = 10
VANE_CHORD = 0.62
VANE_Y = tuple(round(REC_Y[1] - 0.3 - k * (REC_Y[1] - 0.3 - (REC_Y[0] + 0.7)) / (N_VANE - 1), 4) for k in range(N_VANE))
VANE_U = -0.21 * S
VANE_AJAR, VANE_WIDE, VANE_HANG = G.VANE_AJAR, G.VANE_WIDE, G.VANE_HANG
BAR_Y, BAR_U, BAR_Z, BAR_TRAVEL = G.BAR_Y * S, G.BAR_U * S, G.BAR_Z * S, G.BAR_TRAVEL * S
LADDER_Z = (-1.92 * S, -1.48 * S)
FAN_YZ = ((6.78 * S, 1.12 * S), (6.78 * S, -0.42 * S))
PUMP = (13.1 - 0.46 * S, 1.45 * S)                     # the pump shaft through the buttress, under the walkway's middle
BOOM_X, BOOM_Y, BOOM_Z, BOOM_L = G.BOOM_X * S, G.BOOM_Y * S, G.BOOM_Z * S, G.BOOM_L * S
SEMA = tuple((p[0] * S, p[1] * S, p[2] * S) for p in G.SEMA)
SEMA_POST_Z = G.SEMA_POST_Z * S
SEMA_DROP = G.SEMA_DROP
CAP_X, CAP_Z = G.CAP_X * S, G.CAP_Z * S
CAP_RISE = tuple(v * S for v in G.CAP_RISE)
CAP_BASE_TOP = G.CAP_BASE_TOP * S
TOP_HOOD = G.TOP_HOOD * S
EMIT_R = [((h[0] * S, h[1] * S), phi) for h, phi in G.EMIT_R]
EMIT_LEN = [L * S for L in G.EMIT_LEN]
EMIT_HOLDS = list(G.EMIT_HOLDS)                         # angles do not change with size
EMIT_UNF = list(G.EMIT_UNF)
POCKET = [(k, t0 * S, t1 * S) for k, t0, t1 in G.POCKET]
OPEN_HALF = [6, 6, 6, 6, 6, 6, 6, 5, 5, 4, 3, 3, 2]       # GateShapeLarge.OPEN_HALF (the cells; unchanged)
DESK_CELLS = [(-13, 1, 6), (-12, 1, 6), (-11, 1, 6)]


# ---------------------------------------------------------------- ring helpers (as the small gate's, about this axis)
def bx(x0, x1, y0, y1, z0, z1, mat=STEEL):
    """An axis-aligned box between two corners (either order); mat may be set afterwards (b[9])."""
    return box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, abs(x1 - x0), abs(y1 - y0), abs(z1 - z0), mat)


def rad(th, r0, r1, t0, t1, z0, z1, mat, oy=RC):
    c, s = math.cos(th), math.sin(th)
    r, t = (r0 + r1) / 2, (t0 + t1) / 2
    return box(r * c - t * s, oy + r * s + t * c, (z0 + z1) / 2, abs(r1 - r0), abs(t1 - t0), abs(z1 - z0), mat, rz=th)


def pol(th, r, t, oy=RC):
    c, s = math.cos(th), math.sin(th)
    return (r * c - t * s, oy + r * s + t * c)


def ct(a):
    return (a + DG) * S2 - a


def hc(a):
    return S2 * a - (a + DG)


def flats(a):
    c, h = ct(a), hc(a)
    return [(0.0, a, -RC, c, 0), (PI / 4, a + DG, -h, h, 1), (PI / 2, a, -c, c, 0), (3 * PI / 4, a + DG, -h, h, 1), (PI, a, -c, RC, 0)]


def face_x(y):
    return FACE_X0 - (y - FACE_Y0) * FACE_K


def lean_pt(u, y):
    return face_x(y) + u * COSL, y + u * SINL


def lbox(u0, u1, y0, y1, z0, z1, mat=STEEL):
    x, y = lean_pt((u0 + u1) / 2, (y0 + y1) / 2)
    return box(x, y, (z0 + z1) / 2, u1 - u0, y1 - y0, abs(z1 - z0), mat, rz=LEAN)


def zs(sz, a, b):
    """A z range a..b (both positive, out from the plane) on face sz (+1 front, -1 back)."""
    return (sz * a, sz * b)


def spaced(a, b, pitch, inset=0.0):
    """Points along a..b about pitch apart (at least one), clear of each end by inset."""
    a2, b2 = a + inset, b - inset
    n = max(1, int(round((b2 - a2) / pitch)))
    return [a2 + (i + 0.5) * (b2 - a2) / n for i in range(n)]


def build():
    root = node()
    fixed = node('frame')
    root['children'].append(fixed)
    B = fixed['boxes']
    kids = fixed['children']
    R = []                 # right-half boxes of the frame, mirrored to the left at the end

    # ============================================================== LINER: full depth, panels, emitter pockets
    PZ = 0.25 * S
    LD = A_LIN - A_IN                                   # 0.65
    ZSEAM = 1.55                                        # a second seam round each face
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_LIN)[k]
        a0 = A_IN + (DG if odd else 0.0)
        st = 0.004 if odd else 0.0
        n_p = max(1, int(round((th_ - tl) / 1.3)))
        cuts = [tl + (th_ - tl) * i / n_p for i in range(n_p + 1)]
        for i in range(n_p):
            ta, tb = cuts[i] + (0.025 if i else 0.0), cuts[i + 1] - (0.025 if i < n_p - 1 else 0.0)
            for sz in (-1, 1):
                B.append(rad(th, a0, a0 + LD, ta, tb, sz * PZ, sz * (ZSEAM - 0.03), PLATE))
                B.append(rad(th, a0, a0 + LD, ta, tb, sz * (ZSEAM + 0.03), sz * (Z_LIN + st), PLATE))
            if i:
                for sz in (-1, 1):
                    B.append(rad(th, a0 + 0.04, a0 + LD, cuts[i] - 0.035, cuts[i] + 0.035, sz * PZ, sz * (Z_LIN - 0.01), DARK))
        for sz in (-1, 1):                              # the seam round the face
            B.append(rad(th, a0 + 0.04, a0 + LD, tl, th_, sz * (ZSEAM - 0.04), sz * (ZSEAM + 0.04), DARK))
        if k <= 2:
            mine = sorted([(p[1], p[2]) for p in POCKET if p[0] == k])
        else:
            mine = sorted([(-p[2], -p[1]) for p in POCKET if p[0] == 4 - k])
        edges = [tl] + [v for p in mine for v in p] + [th_]
        for i in range(0, len(edges), 2):
            if edges[i + 1] - edges[i] > 0.01:
                B.append(rad(th, a0, a0 + LD, edges[i], edges[i + 1], -PZ + 0.001 * k, PZ - 0.001 * k, STEEL))
        for (p0, p1) in mine:
            B.append(rad(th, a0 + 0.61, a0 + LD, p0, p1, -PZ, PZ, DARK))                         # the pocket's floor
            for e, sg in ((p0, 1), (p1, -1)):                                                     # its end blocks
                B.append(rad(th, a0 + 0.03, a0 + 0.61, e + (0 if sg > 0 else -0.09), e + (0.09 if sg > 0 else 0), -PZ, PZ, BRASS))
            for sz in (-1, 1):                                                                    # a wear strip along each lip of the slot
                B.append(rad(th, a0 + 0.03, a0 + 0.61, p0 + 0.09, p1 - 0.09, sz * (PZ - 0.04), sz * PZ, CHROME))
        for sz in (-1, 1):                              # the lip: a brass edge, the step down to the stator, bolts on the step
            B.append(rad(th, a0, a0 + LD + 0.01, tl, th_, sz * (Z_LIN + st), sz * (Z_LIN + 0.06 + st), GILDED))
            B.append(rad(th, a0 + 0.33, a0 + LD + 0.01, tl, th_, sz * (Z_LIN + 0.06), sz * (Z_LIN + 0.1 + st), STEEL))
            for t in spaced(tl, th_, 0.55, 0.2):
                if k == 0 and t < -RC + 0.5 or k == 4 and t > RC - 0.5:
                    continue
                B.append(rad(th, a0 + 0.45, a0 + 0.53, t - 0.04, t + 0.04, sz * (Z_LIN + 0.1), sz * (Z_LIN + 0.125 + st), BRASS))

    # ============================================================== STATOR: recessed, coil packs behind grilles
    coil = node('coilglow')
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_STA)[k]
        a0 = A_LIN + (DG if odd else 0.0)
        a1 = A_STA + (DG if odd else 0.0)
        st = 0.004 if odd else 0.0
        B.append(rad(th, a0 - 0.01, a1 + 0.01, tl, th_, -Z_BODY - st, Z_BODY + st, DARK))
        lo, hi = (tl + 0.15 if k != 0 else -RC + 0.15), (th_ - 0.15 if k != 4 else RC - 0.15)
        n_c = max(1, int((hi - lo) / 0.62))
        pitch = (hi - lo) / n_c
        for sz in (-1, 1):
            for i in range(n_c):
                ta = lo + i * pitch + 0.06
                tb = lo + (i + 1) * pitch - 0.06
                B.append(rad(th, a0 + 0.1, a1 - 0.1, ta, tb, sz * Z_BODY, sz * (Z_BODY + 0.24 + st), COIL))
                B.append(rad(th, a0 + 0.2, a1 - 0.2, ta + 0.08, tb - 0.08, sz * (Z_BODY + 0.24), sz * (Z_BODY + 0.27 + st), COPPER))
                coil['boxes'].append(rad(th, a0 + 0.16, a1 - 0.16, tb, tb + 0.12, sz * Z_BODY, sz * (Z_BODY + 0.08 + st), GLOW))
            coil['boxes'].append(rad(th, a0 + 0.16, a1 - 0.16, lo - 0.06, lo + 0.06, sz * Z_BODY, sz * (Z_BODY + 0.08 + st), GLOW))
            # the grille: eleven bars along the flat, in a frame at each edge
            for j in range(11):
                rr = 0.13 + 0.12 * j
                B.append(rad(th, a0 + rr - 0.025, a0 + rr + 0.025, tl, th_, sz * (Z_STA - 0.02 + 0.0007 * j), sz * (Z_STA + 0.02 + st), CHROME))
            B.append(rad(th, a0 - 0.01, a0 + 0.07, tl, th_, sz * Z_BODY, sz * (Z_STA + 0.05 + st), STEEL))
            B.append(rad(th, a1 - 0.07, a1 + 0.01, tl, th_, sz * Z_BODY, sz * (Z_STA + 0.05 + st), STEEL))
            for i in range(1, n_c, 2):                  # a strap over the grille every two packs, bolted three times
                t = lo + i * pitch
                B.append(rad(th, a0 + 0.04, a1 - 0.04, t - 0.04, t + 0.04, sz * (Z_STA + 0.01), sz * (Z_STA + 0.06 + st), STEEL))
                for rr in (0.12, 0.7, 1.28):
                    B.append(rad(th, a0 + rr - 0.035, a0 + rr + 0.035, t - 0.035, t + 0.035, sz * (Z_STA + 0.06), sz * (Z_STA + 0.085 + st), BRASS))
    kids.append(coil)

    # ============================================================== OUTER RING: cast segments
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_OUT)[k]
        a0 = A_STA + (DG if odd else 0.0)
        a1 = A_OUT + (DG if odd else 0.0)
        st = 0.004 if odd else 0.0
        B.append(rad(th, a0, a1, tl, th_, -(Z_OUT + st), Z_OUT + st, STEEL))
        B.append(rad(th, a1 - 0.01, a1 + 0.08, tl, th_, -(2.45 + st), 2.45 + st, PLATE))        # the rim band
        for zz in (-1.2, 0.0, 1.2):                                                               # three hoops on the rim
            B.append(rad(th, a1 + 0.08, a1 + 0.13, tl, th_, zz - 0.05 - st, zz + 0.05 + st, STEEL))
        for sz in (-1, 1):
            for rr in (0.16, 0.46):                                                               # two bolt rows on the ledge
                for t in spaced(tl, th_, 0.45, 0.1):
                    if k == 0 and t < -RC + 0.3 or k == 4 and t > RC - 0.3:
                        continue
                    B.append(rad(th, a0 + rr - 0.04, a0 + rr + 0.04, t - 0.04, t + 0.04, sz * Z_OUT, sz * (Z_OUT + 0.03 + st), BRASS))
            B.append(rad(th, a0 - 0.002, a0 + 0.06, tl, th_, sz * Z_OUT, sz * (Z_OUT + 0.012 + st), GILDED))
    # ribs along the rim (right half), clear of the yoke, the shoe bosses, the gearbox and the crown housing
    def rim_ribs(k, tlist):
        th, apo, tl, th_, odd = flats(A_OUT)[k]
        a1 = A_OUT + (DG if odd else 0.0) + 0.13
        for t in tlist:
            R.append(rad(th, a1, a1 + 0.36, t - 0.06, t + 0.06, -2.3, 2.3, STEEL))
            R.append(rad(th, a1 + 0.3, a1 + 0.38, t - 0.1, t + 0.1, -2.36, 2.36, PLATE))
    c0 = ct(A_OUT); h1 = hc(A_OUT)
    t_shoe0 = A_OUT * math.tan(PI / 8)
    rim_ribs(0, [t for t in np.arange(-RC + 0.6, c0 - 0.4, 0.95) if abs(t) > 2.1 and abs(abs(t) - t_shoe0) > 1.05])
    rim_ribs(1, [t for t in np.arange(-h1 + 0.5, h1 - 0.4, 0.8) if abs(t) > 2.45 and abs(t) < h1 - 1.0])
    c2 = ct(A_OUT)
    rim_ribs(2, [-t for t in np.arange(3.4, c2 - 0.9, 0.8)])
    # bolted joints of the cast segments on the chamfer, and on the uprights over the yoke
    for (k, t) in ((1, -2.07), (1, 2.07), (0, 2.3), (0, -2.3)):
        th, apo, tl, th_, odd = flats(A_OUT)[k]
        a1 = A_OUT + (DG if odd else 0.0) + 0.13
        for sg in (-1, 1):
            R.append(rad(th, a1 - 0.05, a1 + 0.42, t + sg * 0.03, t + sg * 0.19, -2.62, 2.62, STEEL))
            for zz in (-2.2, -1.4, -0.6, 0.2, 1.0, 1.8):
                zc_ = zz + 0.2
                R.append(rad(th, a1 + 0.1, a1 + 0.26, t + sg * 0.19, t + sg * 0.25, zc_ - 0.08, zc_ + 0.08, BRASS))
        for sz in (-1, 1):
            a0 = A_STA + (DG if odd else 0.0)
            R.append(rad(th, a0 + 0.03, a0 + 0.62, t - 0.18, t + 0.18, sz * Z_OUT, sz * (Z_OUT + 0.04), STEEL))
            for rr in (0.15, 0.5):
                for sg in (-1, 1):
                    R.append(rad(th, a0 + rr - 0.04, a0 + rr + 0.04, t + sg * 0.1 - 0.04, t + sg * 0.1 + 0.04, sz * (Z_OUT + 0.04), sz * (Z_OUT + 0.065), BRASS))
    # lifting eyes on the chamfer rim, either side of the gearbox
    for t in (-1.55, 1.6):
        a1 = A_OUT + DG + 0.13
        R.append(rad(PI / 4, a1, a1 + 0.16, t - 0.34, t + 0.34, -0.32, 0.32, STEEL))
        R.append(rad(PI / 4, a1 + 0.16, a1 + 0.82, t - 0.3, t - 0.17, -0.1, 0.1, STEEL))
        R.append(rad(PI / 4, a1 + 0.16, a1 + 0.82, t + 0.17, t + 0.3, -0.1, 0.1, STEEL))
        R.append(rad(PI / 4, a1 + 0.7, a1 + 0.84, t - 0.3, t + 0.3, -0.101, 0.101, STEEL))
        R.append(rad(PI / 4, a1 + 0.4, a1 + 0.5, t - 0.36, t + 0.36, -0.07, 0.07, CHROME))
    # where the ring meets the deck: the foot block
    R.append(bx(A_IN + 0.003, A_OUT + 0.14, 0.0, 0.65, -(Z_OUT + 0.11), Z_OUT + 0.11, STEEL))
    R.append(bx(A_IN + 0.02, A_OUT + 0.17, 0.65, 0.73, -(Z_OUT + 0.14), Z_OUT + 0.14, GILDED))
    for zz in (-2.2, -1.1, 0.0, 1.1, 2.2):                       # its anchor bolts
        R.append(bx(A_OUT + 0.14, A_OUT + 0.2, 0.1, 0.55, zz - 0.06, zz + 0.06, BRASS))

    # ============================================================== INDEX RING (one node; origin on the axis)
    idx = node('index', pos=(0, RC, 0))
    IB = idx['boxes']
    for j in range(IDX_N):
        a = j * 2 * PI / IDX_N
        st = 0.003 if j % 2 else 0.0
        L1 = 2 * IDX_ROOT * math.tan(PI / IDX_N)
        L2 = 2 * (IDX_MID + 0.03) * math.tan(PI / IDX_N)
        for sz in (-1, 1):
            IB.append(rad(a, IDX_MID, IDX_ROOT, -L1 / 2, L1 / 2, sz * (IDX_Z0 + 0.002), sz * (IDX_Z1 + st), DIAL, oy=0))
            IB.append(rad(a, IDX_IN, IDX_MID + 0.03, -L2 / 2, L2 / 2, sz * (IDX_Z0 + 0.001 - st * 0.3), sz * (IDX_Z1 - 0.02 + st), SLATE, oy=0))
            for rr in (9.37, 9.95):                                    # two bolts at each joint, inner band and dial
                IB.append(rad(a + PI / IDX_N, rr - 0.04, rr + 0.04, -0.04, 0.04, sz * (IDX_Z1 - 0.02), sz * (IDX_Z1 + 0.014), BRASS, oy=0))
            if j % 4 == 0:                                             # a tick every 15 degrees, a long one every 45
                long_ = j % 12 == 0
                IB.append(rad(a, IDX_MID + 0.06, IDX_ROOT - (0.04 if long_ else 0.22), -0.025, 0.025, sz * IDX_Z1, sz * (IDX_Z1 + 0.01 + st), GILDED, oy=0))
    for j in range(TEETH):
        a = j * 2 * PI / TEETH
        st = 0.002 if j % 2 else 0.0
        for sz in (-1, 1):
            IB.append(rad(a, IDX_ROOT - 0.03, IDX_OUT, -0.08, 0.08, sz * (IDX_Z0 + 0.01 + st), sz * (IDX_Z1 - 0.01 - st), STEEL, oy=0))
    for sz in (-1, 1):                                                 # the gold mark and its pip
        IB.append(rad(MARK, IDX_MID + 0.03, IDX_ROOT - 0.04, -0.55, 0.55, sz * (IDX_Z1 - 0.01), sz * (IDX_Z1 + 0.018), WEAVE, oy=0))
        IB.append(rad(MARK, 9.75, 9.95, -0.13, 0.13, sz * IDX_Z1, sz * (IDX_Z1 + 0.05), BRASS, oy=0))
    kids.append(idx)

    # roller trucks on each face's ledge (not at 0 and 180 degrees: the yokes' cheeks are there)
    for ang_d in (-22.5, 22.5, 45.0, 67.5, 90.0):
        ang = math.radians(ang_d)
        tgt = B if ang_d == 90.0 else R
        for sz in (-1, 1):
            tgt.append(rad(ang, 8.58, 9.16, -0.62, 0.62, sz * (Z_OUT - 0.01), sz * (Z_OUT + 0.08), STEEL))
            for tt in (-0.4, 0.0, 0.4):
                x, y = pol(ang, 8.95, tt)
                tgt.extend(polyz(x, y, sz * (Z_OUT + 0.08), sz * (IDX_Z1 - 0.03), 0.2, CHROME, spin=0.2))
                tgt.extend(polyz(x, y, sz * (IDX_Z1 - 0.03), sz * (IDX_Z1 + 0.08), 0.1, BRASS))
            tgt.append(rad(ang, 8.65, 9.52, -0.2, 0.2, sz * (IDX_Z1 + 0.016), sz * (IDX_Z1 + 0.09), STEEL))
            tgt.append(rad(ang, 8.58, 8.8, -0.2, 0.2, sz * (Z_OUT + 0.08), sz * (IDX_Z1 + 0.09), STEEL))
            tgt.append(rad(ang, 9.25, 9.4, -0.08, 0.08, sz * (IDX_Z1 + 0.09), sz * (IDX_Z1 + 0.115), BRASS))
            for tt in (-0.52, 0.52):
                tgt.append(rad(ang, 8.64, 8.72, tt - 0.04, tt + 0.04, sz * (Z_OUT + 0.08), sz * (Z_OUT + 0.105), BRASS))

    # ============================================================== GEARBOXES and the four PINIONS (upper chamfers)
    ga = GEAR_A[0]
    T = R
    a1 = A_OUT + DG
    GB_OUT = 12.9
    T.append(rad(ga, a1 - 0.05, GB_OUT, -0.93, 0.93, -2.56, 2.56, CANISTER))
    T.append(rad(ga, a1 - 0.05, GB_OUT + 0.05, -1.04, 1.04, -1.95, 1.95, STEEL))
    T.append(rad(ga, GB_OUT, GB_OUT + 0.18, -0.8, 0.8, -2.3, 2.3, PLATE))                         # its lid
    T.append(rad(ga, GB_OUT + 0.18, GB_OUT + 0.24, -0.6, 0.6, -1.9, 1.9, GILDED))
    for tt in (-0.98, 0.98):                                           # flanges down its sides, bolted in a grid
        T.append(rad(ga, a1 + 0.08, GB_OUT - 0.08, tt - 0.07, tt + 0.07, -2.62, 2.62, STEEL))
        for rr in np.arange(a1 + 0.4, GB_OUT - 0.2, 0.42):
            for zz in (-2.2, -1.1, 0.0, 1.1, 2.2):
                T.append(rad(ga, rr - 0.045, rr + 0.045, tt + (0.07 if tt > 0 else -0.12), tt + (0.12 if tt > 0 else -0.07), zz - 0.045, zz + 0.045, BRASS))
    for i, rr in enumerate(np.arange(a1 + 0.5, GB_OUT - 0.3, 0.3)):   # cooling fins on the casing's faces
        for sz in (-1, 1):
            T.append(rad(ga, rr - 0.03, rr + 0.03, -0.85, 0.85, sz * 2.56, sz * (2.68 + 0.002 * (i % 2)), STEEL))
    for sz in (-1, 1):                                                 # an oil glass and a drain on each face
        T.append(rad(ga, 11.3, 11.6, 0.35, 0.65, sz * 2.56, sz * 2.6, BRASS))
        T.append(rad(ga, 11.36, 11.54, 0.41, 0.59, sz * 2.6, sz * 2.62, GLASS))
    # the motors on top: two ribbed drums lying along z, a brake drum between them, fed from the buttress
    mx_, my_ = pol(ga, GB_OUT + 0.24 + 0.5, 0)
    for z0, z1 in ((0.18, 2.2), (-2.2, -0.18)):
        T.extend(polyz(mx_, my_, z0, z1, 0.5, CANISTER, n=12))
        for zz in np.arange(min(z0, z1) + 0.25, max(z0, z1) - 0.2, 0.3):
            T.extend(polyz(mx_, my_, zz - 0.03, zz + 0.03, 0.55, STEEL, n=12))
        e = z1 if abs(z1) > abs(z0) else z0
        sg = 1 if e > 0 else -1
        T.extend(polyz(mx_, my_, e, e + sg * 0.14, 0.42, STEEL, n=12))
        T.extend(polyz(mx_, my_, e + sg * 0.14, e + sg * 0.2, 0.2, BRASS, n=8))
    T.extend(polyz(mx_, my_, -0.18, 0.18, 0.36, RED, n=12))
    T.append(rad(ga, GB_OUT + 0.24, GB_OUT + 0.36, -0.45, 0.45, -2.0, 2.0, STEEL))                # the motors' cradle
    px, py = pol(ga, PIN_C, 0)
    for sz in (-1, 1):                                                 # the pinion shaft bosses
        T.extend(polyz(px, py, sz * 2.56, sz * (IDX_Z0 - 0.015), 0.56, STEEL, n=12))
        for a in range(8):
            c, s_ = math.cos(a * PI / 4 + 0.2), math.sin(a * PI / 4 + 0.2)
            T.append(box(px + 0.46 * c, py + 0.46 * s_, sz * (IDX_Z0 - 0.005), 0.08, 0.08, 0.02, BRASS))
    pin_nodes = []
    for gi, ga_ in enumerate(GEAR_A):
        px, py = pol(ga_, PIN_C, 0)
        for fi, sz in enumerate((1, -1)):
            k = [0, 1, 2, 3][fi * 2 + gi]
            pn = node('pinion_%d' % k, pos=(px, py, sz * (IDX_Z0 + IDX_Z1) / 2))
            P = pn['boxes']
            zh = (IDX_Z1 - IDX_Z0) / 2
            P.extend(polyz(0, 0, -zh, zh, PIN_R - 0.17, STEEL, n=16))
            face = zh * sz
            P.extend(polyz(0, 0, face, face + sz * 0.07, 0.95, PLATE, n=16))
            P.extend(polyz(0, 0, face + sz * 0.07, face + sz * 0.22, 0.36, CHROME, n=8))
            contact = ga_ + PI
            for j in range(PIN_TEETH):
                a = contact + (j + 0.5) * 2 * PI / PIN_TEETH
                P.append(rad(a, PIN_R - 0.18, PIN_R + 0.16, -0.08, 0.08, -zh + 0.01, zh - 0.01, BRASS, oy=0))
            for j in range(8):                                         # bolt circle, lightening holes between spokes
                a = j * PI / 4
                c, s_ = math.cos(a), math.sin(a)
                P.append(box(0.62 * c, 0.62 * s_, face + sz * 0.085, 0.09, 0.09, 0.03, BRASS, rz=a))
                a2 = a + PI / 8
                P.append(box(1.18 * math.cos(a2), 1.18 * math.sin(a2), face + sz * 0.006, 0.26, 0.17, 0.012, DARK, rz=a2))
            P.append(box(0.0, 0.0, face + sz * 0.23, 0.18, 0.56, 0.02, RED))
            pin_nodes.append((k, pn))
    for k, pn in sorted(pin_nodes, key=lambda q: q[0]):
        kids.append(pn)

    # ============================================================== LOCK SHOES and their PINS
    for k, th in enumerate(SHOE_A):
        right = math.cos(th) > 0
        lst = []
        lst.append(rad(th, 10.62, 12.74, -0.7, 0.7, -2.6, 2.6, STEEL))                          # the boss on the corner
        lst.append(rad(th, 12.44, 12.8, -0.6, 0.6, -2.23, 2.23, GILDED))
        lst.append(rad(th, 12.74, 12.86, -0.41, 0.41, -1.67, 1.67, STEEL))
        for zz in (-1.9, -0.95, 0.0, 0.95, 1.9):                                                 # bolts down the boss's end
            for tt in (-0.5, 0.5):
                lst.append(rad(th, 12.8, 12.83, tt - 0.045, tt + 0.045, zz - 0.045, zz + 0.045, BRASS))
        for sz in (-1, 1):
            z0, z1 = 2.6, 3.53
            for tt in (-0.29, 0.29):                                   # twin ram housings on each face
                lst.append(rad(th, 11.7, 12.74, tt - 0.26, tt + 0.26, sz * z0, sz * z1, STEEL))
                lst.append(rad(th, 11.74, 12.7, tt - 0.28, tt + 0.28, sz * 2.88, sz * 3.0, PLATE))
                lst.append(rad(th, 12.74, 12.82, tt - 0.18, tt + 0.18, sz * 2.78, sz * 3.36, CHROME))
                lst.append(rad(th, 11.56, 11.71, tt - 0.19, tt + 0.19, sz * 2.83, sz * 3.3, RUBBER))
                for zz in (2.72, 3.4):
                    lst.append(rad(th, 12.82, 12.845, tt - 0.05, tt + 0.05, sz * zz - 0.05, sz * zz + 0.05, BRASS))
            lst.append(rad(th, 11.92, 12.4, 0.55, 1.15, sz * 2.79, sz * 3.34, STEEL))           # the pin housing, on the up side
            lst.append(rad(th, 11.96, 12.36, 1.15, 1.22, sz * 2.83, sz * 3.3, GILDED))
            lst.append(rad(th, 12.4, 12.48, 0.62, 1.08, sz * 2.86, sz * 3.27, COPPER))           # its hydraulic line
        B.extend(lst)
        sh = node('shoe_%d' % k, pos=(SHOE_R * math.cos(th), RC + SHOE_R * math.sin(th), 0), rot=(0, 0, th))
        ins = node('inset_%d' % k)
        g = SHOE_GAP
        for sz in (-1, 1):
            zc = sz * (IDX_Z0 + IDX_Z1) / 2
            dz = (IDX_Z1 - IDX_Z0) - 0.07
            sh['boxes'] += [box(g + 0.11, 0, zc, 0.22, 0.93, dz, COPPER)]                       # the nose
            for yy in (-0.35, 0.0, 0.35):                                                      # three teeth at the index ring's pitch
                sh['boxes'].append(box(g + 0.03, yy, zc, 0.06, 0.12, dz - 0.03, COPPER))
            sh['boxes'] += [box(g + 0.45, 0, zc, 0.45, 1.15, dz + 0.07, BRASS),               # the wedge pad
                            box(g + 0.45, 0, zc + sz * (dz / 2 + 0.05), 0.37, 0.93, 0.03, STEEL),
                            box(g + 0.67, 0.0, zc, 0.11, 0.93, dz + 0.11, STEEL),              # the pin plate
                            box(g + 0.98, 0.0, zc, 0.22, 0.37, 0.37, STEEL)]                   # the pin socket
            for yy in (-0.29, 0.29):                                                           # the twin rams
                sh['boxes'].append(box(g + 1.0, yy, zc, 0.62, 0.2, 0.2, CHROME))
            for yy in (-0.42, 0.42):                                                           # bolts on the pad's cover
                sh['boxes'].append(box(g + 0.45, yy, zc + sz * (dz / 2 + 0.075), 0.08, 0.08, 0.02, BRASS))
            ins['boxes'].append(box(g + 0.45, 0, zc + sz * (dz / 2 + 0.075), 0.15, 0.62, 0.012, GLOW))
        sh['children'].append(ins)
        kids.append(sh)
        if right:
            prot = (0, 0, th)
        else:
            prot = (0, PI, PI - th)
        pp = pol(th, SHOE_R + 0.98, 0)
        pn = node('pin_%d' % k, pos=(pp[0], pp[1], 0), rot=prot)
        for sz in (-1, 1):
            zc = sz * 3.06
            pn['boxes'] += [box(0, 0.87, zc, 0.17, 0.78, 0.17, CHROME), box(0, 1.08, zc, 0.22, 0.05, 0.22, STEEL),
                            box(0, 1.3, zc, 0.28, 0.11, 0.28, RED), box(0, 1.385, zc, 0.11, 0.06, 0.11, BRASS)]
        kids.append(pn)

    # ============================================================== YOKES: a cheek over each face at the ring's widest
    R.append(bx(A_OUT - 0.04, PIER_IN + 0.11, 4.74, 8.26, -2.66, 2.66, STEEL))
    for sz in (-1, 1):
        R.append(bx(A_STA + 0.06, 11.6, 4.64, 8.36, *sorted(zs(sz, 3.45, 4.23))))                 # the cheek
        R.append(bx(A_STA + 0.15, 11.51, 4.75, 8.25, *sorted(zs(sz, 4.23, 4.29))))
        R[-1][9] = PLATE
        R[-2][9] = STEEL
        R.append(bx(A_STA + 0.06, IDX_IN - 0.09, 4.83, 8.17, *sorted(zs(sz, Z_OUT, 3.45))))
        R[-1][9] = STEEL
        R.append(bx(10.59, 11.52, 4.87, 8.13, *sorted(zs(sz, 2.66, 3.45))))
        R[-1][9] = STEEL
        for (y0, y1) in ((4.42, 4.64), (8.36, 8.58)):
            R.append(bx(A_STA + 0.19, 11.42, y0, y1, *sorted(zs(sz, 3.49, 4.18))))
            R[-1][9] = COIL
        R.extend(polyz(9.79, RC, sz * 4.29, sz * 4.55, 0.84, CHROME, n=16))                       # the trunnion
        R.extend(polyz(9.79, RC, sz * 4.55, sz * 4.7, 0.41, BRASS, n=12))
        for a in range(12):
            c, s_ = math.cos(a * PI / 6 + 0.13), math.sin(a * PI / 6 + 0.13)
            R.append(box(9.79 + 0.66 * c, RC + 0.66 * s_, sz * 4.565, 0.09, 0.09, 0.03, BRASS))
        for dx_ in (-1.05, -0.35, 0.35, 1.05, 1.6):                                                 # bolts round the cheek
            for dy_ in (-1.5, 1.5):
                if dx_ > 1.5:
                    continue
                R.append(bx(9.79 + dx_ - 0.06, 9.79 + dx_ + 0.06, RC + dy_ - 0.06, RC + dy_ + 0.06, *sorted(zs(sz, 4.29, 4.33))))
                R[-1][9] = BRASS
        for dy_ in (-0.7, 0.0, 0.7):
            for dx_ in (-1.15, 1.6):
                R.append(bx(9.79 + dx_ - 0.06, 9.79 + dx_ + 0.06, RC + dy_ - 0.06, RC + dy_ + 0.06, *sorted(zs(sz, 4.29, 4.33))))
                R[-1][9] = BRASS

    # ============================================================== CROWN HOUSING and its pointer (on x = 0: into B)
    HX, HZ = 1.6 * S, 1.75 * S                                       # 2.97, 3.25
    B.append(bx(-1.45 * S, 1.45 * S, 9.0 * S, 9.32 * S, -1.42 * S, 1.42 * S, STEEL))
    B.append(bx(-HX, HX, 9.32 * S, TOP_HOOD, -HZ + 0.01, HZ - 0.01, SLATE))                        # the hood
    B.append(bx(-HX - 0.08, HX + 0.08, 9.32 * S, 9.32 * S + 0.18, -HZ - 0.07, HZ + 0.07, STEEL))  # its sill band
    B.append(bx(-HX - 0.04, HX + 0.04, 19.1, 19.24, -HZ - 0.04, HZ + 0.04, GILDED))
    for xx in (-1.5, 0.0, 1.5):                                                                    # panel seams up the hood's faces
        for sz in (-1, 1):
            B.append(bx(xx - 0.03, xx + 0.03, 17.5, 20.0, *sorted(zs(sz, HZ - 0.01, HZ + 0.005))))
            B[-1][9] = DARK
    B.append(bx(-HX - 0.13, HX + 0.13, TOP_HOOD, TOP_HOOD + 0.22, -HZ - 0.12, HZ + 0.12, STEEL))  # cornice
    B.append(bx(-HX - 0.02, HX + 0.02, TOP_HOOD + 0.22, TOP_HOOD + 0.34, -HZ - 0.01, HZ + 0.01, PLATE))
    RT = TOP_HOOD + 0.34                                                                            # the roof
    B.append(bx(-1.76, 1.76, RT, RT + 0.56, -1.34, 1.34, CANISTER))                               # roof vent
    B.append(bx(-1.84, 1.84, RT + 0.56, RT + 0.62, -1.42, 1.42, GRATE))
    for xx in np.arange(-1.5, 1.6, 0.3):                                                           # its louvre slats
        for sz in (-1, 1):
            B.append(box(xx, RT + 0.28, sz * 1.37, 0.05, 0.42, 0.06, STEEL))
    for sx in (-1, 1):
        for zz in (-2.6, 2.6):                                                                     # lifting eyes on the roof
            B.append(bx(sx * 2.2, sx * 2.62, RT, RT + 0.12, zz - 0.36, zz + 0.36, STEEL))
            B.append(bx(sx * 2.33, sx * 2.49, RT + 0.12, RT + 0.62, zz - 0.32, zz - 0.18, STEEL))
            B.append(bx(sx * 2.33, sx * 2.49, RT + 0.12, RT + 0.62, zz + 0.18, zz + 0.32, STEEL))
            B.append(bx(sx * 2.33, sx * 2.49, RT + 0.62, RT + 0.74, zz - 0.32, zz + 0.32, STEEL))
        # the shoulders, with grilles, and nine louvres on each side of the hood
        B.append(bx(sx * HX, sx * 3.81, 16.71, 18.85, -2.14, 2.14, STEEL))
        B.append(bx(sx * HX, sx * 3.86, 18.85, 18.98, -2.22, 2.22, GILDED))
        B.append(bx(sx * 3.81, sx * 3.84, 17.08, 18.48, -1.67, 1.67, GRATE))
        for zz in (-1.0, 0.0, 1.0):
            B.append(bx(sx * 3.81, sx * 3.86, 17.06, 18.5, zz - 0.03, zz + 0.03, STEEL))
        for j in range(9):
            y = 19.38 + j * 0.085
            B.append(box(sx * (HX + 0.03), y, 0, 0.06, 0.05, 2 * HZ - 0.4, STEEL, rz=sx * 0.5))
    for sz in (-1, 1):
        B.append(bx(-2.79, 2.79, 17.53, 17.94, *sorted(zs(sz, HZ - 0.01, HZ + 0.03))))            # bearing scale over the ring
        B[-1][9] = DIAL
        for j in range(15):                                                                        # its graduations
            xx = -2.6 + j * 5.2 / 14
            B.append(bx(xx - 0.012, xx + 0.012, 17.6, 17.84 if j % 7 else 17.92, *sorted(zs(sz, HZ + 0.03, HZ + 0.04))))
            B[-1][9] = DARK
        for x0 in (-2.62, 0.82):                                                                   # two access doors
            x1 = x0 + 1.8 if x0 < 0 else 2.62
            x1 = min(x1, -0.25) if x0 < 0 else x1
            B.append(bx(x0, x1, 18.1, 19.0, *sorted(zs(sz, HZ - 0.01, HZ + 0.04))))
            B[-1][9] = PLATE
            hx = x0 + 0.04 if x0 < 0 else x1 - 0.04
            for yy in (18.22, 18.88):
                B.append(bx(hx - 0.06, hx + 0.06, yy - 0.06, yy + 0.06, *sorted(zs(sz, HZ - 0.01, HZ + 0.07))))
                B[-1][9] = BRASS
            gx = x1 - 0.18 if x0 < 0 else x0 + 0.18
            B.append(bx(gx - 0.04, gx + 0.04, 18.45, 18.7, *sorted(zs(sz, HZ + 0.04, HZ + 0.08))))
            B[-1][9] = CHROME
        B.append(bx(-0.2, 0.6, 18.3, 18.8, *sorted(zs(sz, HZ - 0.01, HZ + 0.035))))                # maker's plate
        B[-1][9] = BRASS
        B.append(bx(-2.4, 2.4, 19.5, 19.72, *sorted(zs(sz, HZ - 0.01, HZ + 0.015))))
        B[-1][9] = CARDS
        B.append(bx(-0.15, 0.15, 16.99, 17.53, *sorted(zs(sz, 3.01, 3.45))))                       # the pointer
        B[-1][9] = WEAVE
        B.append(bx(-0.28, 0.28, 17.42, 17.6, *sorted(zs(sz, 3.27, 3.53))))
        B[-1][9] = BRASS
    lx, lz = 0.0, -0.84                                                                            # the warning lamp on the roof
    B.extend(polyy(lx, lz, RT + 0.62, 0.14, 0.3, STEEL))
    B.extend(polyy(lx, lz, RT + 0.76, 0.4, 0.22, GLASS))
    B.extend(polyy(lx, lz, RT + 1.16, 0.09, 0.28, STEEL))
    B.extend(polyy(lx, lz, RT + 1.25, 0.12, 0.08, BRASS))
    # a handrail round the roof (the people who service the lamp are not 13/7 the size)
    for sx in (-1, 1):
        for zz in (-2.9, -1.45, 0.0, 1.45, 2.9):
            B.append(bx(sx * 2.85 - 0.03, sx * 2.85 + 0.03, RT, RT + 1.0, zz - 0.03, zz + 0.03, GILDED))
    for (yy, w) in ((RT + 0.98, 0.05), (RT + 0.52, 0.035)):
        for sx in (-1, 1):
            B.append(bx(sx * 2.85 - 0.025, sx * 2.85 + 0.025, yy - w / 2, yy + w / 2, -2.93, 2.93, GILDED))
        for zz in (-2.9, 2.9):
            B.append(bx(-2.82, 2.82, yy - w / 2, yy + w / 2, zz - 0.025, zz + 0.025, GILDED))
    for sx in (-1, 1):                                                                             # insulator posts on the hood
        for zz in (-2.4, -1.75, 1.75, 2.4):
            B.extend(polyy(sx * 1.0, zz, RT, 0.16, 0.1, BRASS))
            B.extend(polyy(sx * 1.0, zz, RT + 0.16, 0.08, 0.06, COPPER))
    s7 = node('strip_7', boxes=[bx(-2.69, 2.69, 19.83, 19.98, *sorted(zs(sz, HZ - 0.01, HZ + 0.025))) for sz in (-1, 1)])
    for b in s7['boxes']:
        b[9] = GLOW

    # conduits from the crown's shoulders down the chamfer rim to the gearbox (right half; mirrored), with clamps
    for zz in (-1.15, -0.85, 0.85, 1.15):
        R.append(bx(3.81, 4.6, 17.66, 17.88, zz - 0.11, zz + 0.11, COPPER))
        p0, p1 = (4.5, 17.77, zz), (6.04, 16.29, zz)
        R.append(beam(p0, p1, 0.22, 0.22, COPPER))
        for f in (0.3, 0.6, 0.9):
            q = (p0[0] + (p1[0] - p0[0]) * f, p0[1] + (p1[1] - p0[1]) * f, zz)
            R.append(beam((q[0] - 0.05, q[1] + 0.048, zz), (q[0] + 0.05, q[1] - 0.048, zz), 0.27, 0.27, STEEL))
        R.append(beam((5.95, 16.37, zz), (6.69, 15.94, zz), 0.3, 0.3, STEEL))

    # ============================================================== BUTTRESSES (right one; mirrored)
    strips = [node('strip_%d' % i) for i in range(7)] + [s7]
    dump_r = node('dump_r')
    # foot, anchor bolts
    R.append(bx(FOOT_X0, EDGE_X, 0.0, 0.62, -4.64, 4.64, STEEL))
    R.append(bx(FOOT_X0 + 0.04, EDGE_X - 0.04, 0.62, 0.72, -4.6, 4.6, GILDED))
    for x in (11.4, 12.4, 13.25):
        for z in (-4.35, -2.2, 2.2, 4.35):
            R.extend(polyy(x, z, 0.62, 0.14, 0.09, CHROME))
    # the core: an inner wall and the body, its outer face battered
    R.append(bx(PIER_IN, 12.1, 0.72, PIER_TOP, -3.62, 3.62, SLATE))
    R.append(lbox(-1.1, -0.55, 0.72, PIER_TOP, -3.62, 3.62, SLATE))
    R.append(lbox(-0.58, -0.5, 0.72, PIER_TOP, -3.62, 3.62, DARK))
    # a battered plinth under the vane bank: the lowest part of a pier is its heaviest (and the cells there solid)
    R.append(lbox(-0.55, -0.15, 0.72, REC_Y[0] - 0.33, -3.62, 3.62, SLATE))
    R.append(lbox(-0.15, -0.12, REC_Y[0] - 0.4, REC_Y[0] - 0.33, -3.62, 3.62, GILDED))
    for y in np.arange(1.9, PIER_TOP - 0.5, 1.6):                   # panel seams on the inner wall's faces
        for sz in (-1, 1):
            R.append(bx(PIER_IN + 0.05, 12.06, y - 0.035, y + 0.035, *sorted(zs(sz, 3.62, 3.645))))
            R[-1][9] = DARK
    # columns: inner (upright) and outer (battered), front and back, as H sections
    GYS = (4.6, 6.6, 8.6, 10.5, 12.4, PIER_TOP - 0.1)
    for sz in (-1, 1):
        zc = sz * 4.18
        R.append(bx(PIER_IN, 12.0, 0.72, PIER_TOP + 0.1, zc - 0.08, zc + 0.08, STEEL))             # web
        R.append(bx(PIER_IN, 12.0, 0.72, PIER_TOP + 0.1, *sorted((zc + sz * 0.3, zc + sz * 0.39))))
        R[-1][9] = STEEL
        R.append(bx(PIER_IN, 12.0, 0.72, PIER_TOP + 0.1, *sorted((zc - sz * 0.39, zc - sz * 0.3))))
        R[-1][9] = STEEL
        R.append(bx(11.68, 11.74, 0.72, PIER_TOP + 0.1, *sorted((zc - sz * 0.3, zc + sz * 0.3))))
        R[-1][9] = PLATE
        R.append(lbox(-0.62, 0.0, 0.72, PIER_TOP + 0.1, zc - 0.08, zc + 0.08, STEEL))
        R.append(lbox(-0.62, 0.0, 0.72, PIER_TOP + 0.1, *sorted((zc + sz * 0.3 - 0.03 * sz, zc + sz * 0.39))))
        R.append(lbox(-0.62, 0.0, 0.72, PIER_TOP + 0.1, *sorted((zc - sz * 0.39, zc - sz * 0.3 + 0.03 * sz))))
        R.append(lbox(-0.34, -0.28, 0.72, PIER_TOP + 0.1, *sorted((zc - sz * 0.3, zc + sz * 0.3))))
        R[-1][9] = PLATE
        for y in np.arange(1.2, PIER_TOP, 0.9):                     # rivet lines on the flanges
            R.append(bx(11.52, 11.9, y - 0.035, y + 0.035, *sorted((zc + sz * 0.39, zc + sz * 0.415))))
            R[-1][9] = BRASS
        # girders across the face and the X-braces in the bays (the lowest bay holds the pump)
        for gy in GYS:
            xo = face_x(gy) - 0.3
            R.append(bx(12.0, xo, gy - 0.17, gy + 0.17, zc - 0.13, zc + 0.13, STEEL))
            R.append(bx(12.0, xo, gy - 0.2, gy + 0.2, *sorted((zc + sz * 0.13, zc + sz * 0.18))))
            R[-1][9] = PLATE
        for (ya, yb) in zip(GYS[:-1], GYS[1:]):
            ya2, yb2 = ya + 0.2, yb - 0.2
            xa, xb = 12.0, face_x(yb2) - 0.62
            xc = face_x(ya2) - 0.62
            R.append(beam((xa, ya2, zc), (xb, yb2, zc), 0.14, 0.12, STEEL))
            R.append(beam((xa, yb2, zc + sz * 0.07), (xc, ya2, zc + sz * 0.07), 0.14, 0.09, STEEL))
            cxm, cym = (xa + xb) / 2, (ya2 + yb2) / 2
            R.append(bx(cxm - 0.12, cxm + 0.12, cym - 0.12, cym + 0.12, *sorted((zc + sz * 0.09, zc + sz * 0.14))))
            R[-1][9] = BRASS
            for (gx, gy2) in ((xa + 0.13, ya2 + 0.13), (xb - 0.04, yb2 - 0.13), (xa + 0.13, yb2 - 0.13), (xc - 0.04, ya2 + 0.13)):
                R.append(bx(gx - 0.16, gx + 0.16, gy2 - 0.16, gy2 + 0.16, *sorted((zc - sz * 0.05, zc + sz * 0.055))))
                R[-1][9] = PLATE
    # front and back faces: dark vent panels in the bays, a cable tray up the inner column
    for sz in (-1, 1):
        for (ya, yb) in zip(GYS[:-1], GYS[1:]):
            R.append(bx(12.02, face_x(yb) - 0.68, ya + 0.2, yb - 0.2, *sorted(zs(sz, 3.62, 3.67))))
            R[-1][9] = DARK
            R.append(bx(12.02, face_x(yb) - 0.68, ya + 0.15, ya + 0.2, *sorted(zs(sz, 3.62, 3.69))))
            R[-1][9] = GILDED
            for xx in np.arange(12.15, face_x(yb) - 0.75, 0.16):     # its slots
                R.append(bx(xx - 0.02, xx + 0.02, ya + 0.35, yb - 0.35, *sorted(zs(sz, 3.67, 3.68))))
                R[-1][9] = STEEL
        zt = sz * 4.68
        R.append(bx(11.6, 11.9, 0.72, PIER_TOP, zt - 0.08, zt + 0.08, STEEL))
        for xx in (11.64, 11.7, 11.76, 11.82, 11.88):
            R.append(bx(xx - 0.02, xx + 0.02, 0.72, PIER_TOP + 0.05, *sorted((zt + sz * 0.08, zt + sz * 0.12))))
            R[-1][9] = COPPER
        for y in np.arange(1.1, PIER_TOP - 0.3, 0.55):
            R.append(bx(11.58, 11.92, y - 0.035, y + 0.035, *sorted((zt - sz * 0.085, zt + sz * 0.14))))
            R[-1][9] = STEEL
        for gy in GYS[:-1]:                                          # rivets along the girders
            xo = face_x(gy) - 0.3
            for x in np.arange(12.1, xo - 0.05, 0.16):
                R.append(bx(x - 0.025, x + 0.025, gy - 0.025, gy + 0.025, *sorted(zs(sz, 4.36, 4.375))))
                R[-1][9] = BRASS
    # girders along the outer face (under and over the vane bank) and plates beside the ladder
    for gy in (1.11, REC_Y[0] - 0.15, REC_Y[1] + 0.11, 11.37, PIER_TOP - 0.18):
        R.append(lbox(-0.3, 0.03, gy - 0.16, gy + 0.16, -3.9, 3.9, STEEL))
    for (zs_, ze) in ((-3.81, LADDER_Z[0] - 0.04), (REC_Z[1] + 0.04, 3.81)):
        R.append(lbox(-0.2, -0.03, 1.3, REC_Y[0] - 0.33, zs_, ze, PLATE))
    yb0, yb1 = 1.3, REC_Y[0] - 0.33                                 # cross-braces on the outer face under the vane bank
    xa_, ya_ = lean_pt(-0.1, yb0); xb_, yb_ = lean_pt(-0.1, yb1)
    for (za, zb) in ((LADDER_Z[1] + 0.1, 0.6), (0.6, REC_Z[1] - 0.1)):
        R.append(beam((xa_, ya_, za), (xb_, yb_, zb), 0.13, 0.1, STEEL))
        R.append(beam((xb_ + 0.01, yb_, za), (xa_ + 0.01, ya_, zb), 0.13, 0.1, STEEL))
    # the vane bank, its recess, the bar's rails, wear streaks
    R.append(lbox(-0.56, -0.52, REC_Y[0], REC_Y[1], REC_Z[0], REC_Z[1], DARK))
    for (y0, y1) in ((REC_Y[0] - 0.03, REC_Y[0] + 0.08), (REC_Y[1] - 0.08, REC_Y[1] + 0.03)):
        R.append(lbox(-0.52, 0.05, y0, y1, REC_Z[0], REC_Z[1], STEEL))
    for zz in (REC_Z[0] - 0.06, REC_Z[1] + 0.06):
        R.append(lbox(-0.55, 0.06, REC_Y[0] - 0.03, REC_Y[1] + 0.03, zz - 0.06, zz + 0.06, STEEL))
    for zz in np.linspace(REC_Z[0] + 1.48, REC_Z[1] - 1.48, 3):         # three posts across the recess carry the vanes' bearings
        R.append(lbox(-0.52, -0.42, REC_Y[0], REC_Y[1], zz - 0.04, zz + 0.04, STEEL))
    R.append(lbox(-0.52, 0.12, 9.75, 9.93, -0.37, REC_Z[1], CHROME))                            # the bar's upper rail
    R.append(lbox(-0.52, 0.12, 3.35, 3.53, -0.37, REC_Z[1], CHROME))                            # and lower rail
    for (z, y0) in ((-1.6, 2.3), (-0.6, 2.05), (0.6, 2.45), (1.7, 2.2), (2.8, 2.35), (-2.2, 2.5)):
        R.append(lbox(0.03, 0.041, y0, REC_Y[0] - 0.34, z - 0.07, z + 0.07, RUBBER))
    yb = 10.12                                                       # the dump bar over the bank: a block with fins
    R.append(lbox(-0.1, 0.26, yb, yb + 1.02, REC_Z[0], REC_Z[1], STEEL))
    for j in range(16):
        z = REC_Z[0] + 0.15 + j * (REC_Z[1] - REC_Z[0] - 0.3) / 15
        R.append(lbox(0.26, 0.55, yb - 0.05, yb + 1.07, z - 0.05, z + 0.05, PLATE))
    dump_r['boxes'].append(lbox(0.26, 0.29, yb + 0.1, yb + 0.92, REC_Z[0] + 0.08, REC_Z[1] - 0.08, AMBER))
    # the two fans' cowls on the outer face, above the dump bar
    fan_nodes = []
    for fi, (fy, fz) in enumerate(FAN_YZ):
        H = 1.12
        R.append(lbox(-0.1, 0.34, fy - H, fy + H, fz - H, fz + H, STEEL))
        R.append(lbox(0.34, 0.4, fy - H + 0.03, fy + H - 0.03, fz - H + 0.03, fz - H + 0.2, PLATE))
        R.append(lbox(0.34, 0.4, fy - H + 0.03, fy + H - 0.03, fz + H - 0.2, fz + H - 0.03, PLATE))
        R.append(lbox(0.34, 0.4, fy - H + 0.03, fy - H + 0.2, fz - H + 0.2, fz + H - 0.2, PLATE))
        R.append(lbox(0.34, 0.4, fy + H - 0.2, fy + H - 0.03, fz - H + 0.2, fz + H - 0.2, PLATE))
        for (dy_, dz_) in ((-0.97, -0.97), (-0.97, 0.97), (0.97, -0.97), (0.97, 0.97)):
            R.append(lbox(0.4, 0.43, fy + dy_ - 0.05, fy + dy_ + 0.05, fz + dz_ - 0.05, fz + dz_ + 0.05, BRASS))
        sx_, sy_ = lean_pt(0.34, fy)
        for j in range(16):                                          # the shroud
            a = j * PI / 8
            c, s = math.cos(a), math.sin(a)
            ux, uy = -SINL, COSL
            pc = (sx_ + COSL * 0.12 + ux * 0.86 * s, sy_ + SINL * 0.12 + uy * 0.86 * s, fz + 0.86 * c)
            Rm = Rz(LEAN) @ Rx(-a + PI / 2)
            R.append(obox(pc, (0.3 + 0.002 * (j % 2), 0.1, 0.36), Rm, STEEL))
        gx, gy = lean_pt(0.6, fy)                                    # the guard: three bars each way and a boss
        for d in (-0.5, 0.0, 0.5):
            R.append(obox((gx, gy + d * COSL, fz), (0.04, 0.04, 1.74), Rz(LEAN), CHROME))
            R.append(obox((gx + 0.006, gy, fz + d), (0.04, 1.74, 0.04), Rz(LEAN), CHROME))
        R.append(obox((gx - 0.01, gy, fz), (0.07, 0.24, 0.24), Rz(LEAN), CHROME))
        mx2, my2 = lean_pt(0.25, fy)
        R.append(obox((mx2, my2, fz), (0.2, 0.46, 0.46), Rz(LEAN), DARK))
        fx_, fy_ = lean_pt(0.44, fy)
        fan_nodes.append(((fx_, fy_, fz), fi))
    # the ladder up the outer face to the walkway: rungs 0.3 apart, a cage from 2.2 up
    for zr in LADDER_Z:
        p0 = lean_pt(0.08, 0.72); p1 = lean_pt(0.08, WALK_Y + 1.0)
        R.append(beam((p0[0], p0[1], zr), (p1[0], p1[1], zr), 0.08, 0.06, STEEL))
        for y in np.arange(1.5, WALK_Y, 1.8):                        # stand-offs to the face
            q = lean_pt(0.02, y)
            R.append(box(q[0], q[1], zr, 0.14, 0.06, 0.06, STEEL, rz=LEAN))
    y = 1.0
    while y < WALK_Y - 0.05:
        p = lean_pt(0.08, y)
        R.append(box(p[0], p[1], sum(LADDER_Z) / 2, 0.045, 0.045, abs(LADDER_Z[1] - LADDER_Z[0]) - 0.06, CHROME, rz=LEAN))
        y += 0.3
    zc = sum(LADDER_Z) / 2
    hw = (LADDER_Z[1] - LADDER_Z[0]) / 2 + 0.12
    for y in np.arange(8.3, WALK_Y + 0.3, 0.9):                     # hoops of the cage (from where it fits on the platform)
        p = lean_pt(0.62, y)
        R.append(box(p[0], p[1], zc, 0.045, 0.045, 2 * hw, STEEL, rz=LEAN))
        for zr in (zc - hw, zc + hw):
            q = lean_pt(0.35, y)
            R.append(box(q[0], q[1], zr, 0.56, 0.045, 0.045, STEEL, rz=LEAN))
    for zr in (zc - hw, zc - hw / 3, zc + hw / 3, zc + hw):
        uu = 0.62
        p0 = lean_pt(uu, 8.3); p1 = lean_pt(uu, 8.3 + 0.9 * int((WALK_Y + 0.3 - 8.3) / 0.9))
        R.append(beam((p0[0], p0[1], zr), (p1[0], p1[1], zr), 0.04, 0.04, STEEL))
    # the cap and the walkway on top: grating, toe boards, handrails (a gap where the ladder comes up)
    xo = min(face_x(PIER_TOP) + 0.3, EDGE_X - 0.02)
    R.append(bx(11.1, face_x(PIER_TOP) + 0.08, PIER_TOP, PIER_TOP + 0.15, -4.55, 4.55, STEEL))
    R.append(bx(11.14, xo, PIER_TOP + 0.15, WALK_Y, -4.64, 4.64, GRATE))
    rails = ((11.14, xo, 4.58, 4.64), (11.14, xo, -4.64, -4.58), (xo - 0.06, xo, -4.58, LADDER_Z[0] - 0.08),
             (xo - 0.06, xo, LADDER_Z[1] + 0.08, 4.58), (11.14, 11.2, -4.58, 4.58))
    for (x0, x1, z0, z1) in rails:
        R.append(bx(x0, x1, WALK_Y, WALK_Y + 0.15, z0, z1, STEEL))
    posts = [(11.17, z) for z in (4.61, 3.1, 1.55, 0.0, -1.55, -3.1, -4.61)] + \
            [(xo - 0.03, z) for z in (4.61, 3.1, 1.55, 0.0, -1.55, LADDER_Z[1] + 0.11, LADDER_Z[0] - 0.11, -4.61)] + \
            [((11.17 + xo) / 2, 4.61), ((11.17 + xo) / 2, -4.61)]
    for (x, z) in posts:
        R.append(bx(x - 0.03, x + 0.03, WALK_Y + 0.15, WALK_Y + 1.05, z - 0.03, z + 0.03, GILDED))
    for (yy, w) in ((WALK_Y + 1.03, 0.05), (WALK_Y + 0.6, 0.035)):
        for (x0, x1, z0, z1) in rails:
            R.append(bx(x0, x1, yy - w / 2, yy + w / 2, z0 + (0.004 if z0 < 0 else 0), z1 - (0.004 if z1 > 0 else 0), GILDED))
    # junction box on the walkway and the feeds to the gearbox's motors
    R.append(bx(11.35, 12.15, WALK_Y, WALK_Y + 1.1, -0.6, 0.6, CANISTER))
    R.append(bx(11.32, 12.18, WALK_Y + 1.1, WALK_Y + 1.18, -0.64, 0.64, STEEL))
    R.append(bx(12.15, 12.17, WALK_Y + 0.3, WALK_Y + 0.8, -0.36, 0.36, HAZARD))
    R.append(bx(12.15, 12.18, WALK_Y + 0.88, WALK_Y + 1.0, -0.1, 0.1, AMBER if False else BRASS))
    gm = pol(PI / 4, GB_OUT + 0.74, 0)
    for zz in (-0.38, 0.38):
        R.append(beam((11.36, WALK_Y + 0.55, zz), (gm[0] + 0.45, WALK_Y + 0.55, zz), 0.18, 0.18, COPPER))
        R.append(beam((gm[0] + 0.53, WALK_Y + 0.55, zz), (gm[0] + 0.15, gm[1] + 0.05, zz), 0.18, 0.18, COPPER))
    gb = pol(PI / 4, 12.25, 0)                                       # the head beam from the pier to the gearbox, and its haunch
    R.append(bx(gb[0] - 0.18, PIER_IN + 0.04, 13.84, 14.45, -0.78, 0.78, STEEL))
    R.append(bx(gb[0] - 0.15, PIER_IN, 14.45, 14.52, -0.56, 0.56, GILDED))
    R.append(beam((PIER_IN, 12.26, 0.0), (gb[0] + 0.46, 13.93, 0.0), 0.56, 1.11, STEEL))
    # the pump: casing on the front and back faces in the lowest bay, the shaft through the core (its own node)
    pump_r = node('pump_r', pos=(PUMP[0], PUMP[1], 0))
    pump_r['boxes'].append(box(0, 0, 0, 0.24, 0.24, 9.3, CHROME))
    for sz in (-1, 1):
        R.append(bx(12.08, 13.32, 1.02, 4.36, *sorted(zs(sz, 3.62, 4.49))))
        R[-1][9] = CANISTER
        for yy in (1.86, 2.7, 3.55):
            R.append(bx(12.05, 13.35, yy - 0.075, yy + 0.075, *sorted(zs(sz, 3.62, 4.55))))
            R[-1][9] = COPPER
        R.append(bx(12.12, 13.28, 0.83, 1.02, *sorted(zs(sz, 3.62, 4.46))))
        R[-1][9] = STEEL
        R.extend(polyz(PUMP[0], PUMP[1], sz * 4.49, sz * 4.64, 0.6, STEEL, n=12))
        pump_r['boxes'] += polyz(0, 0, sz * 4.64, sz * 4.82, 0.54, BRASS, n=12, step=0.002)
        pump_r['boxes'] += polyz(0, 0, sz * 4.64, sz * 4.94, 0.19, CHROME, step=0.002)
        for a in range(4):
            c, s_ = math.cos(a * PI / 2), math.sin(a * PI / 2)
            pump_r['boxes'].append(box(0.36 * c, 0.36 * s_, sz * 4.87, 0.15, 0.15, 0.1, COPPER))
        R.append(bx(12.2, 12.44, 0.0, 1.11, *sorted(zs(sz, 4.49, 4.73))))                         # the discharge pipe
        R[-1][9] = COPPER
        R.append(bx(12.16, 12.48, 0.56, 0.67, *sorted(zs(sz, 4.45, 4.77))))
        R[-1][9] = BRASS
    kids.append(pump_r)
    # lamp strips
    for sz in (-1, 1):
        strips[0]['boxes'].append(bx(6.72, 8.36, 0.78, 0.82, *sorted(zs(sz, 2.93, 3.16))))
        strips[1]['boxes'].append(bx(8.58, 10.21, 0.78, 0.82, *sorted(zs(sz, 2.93, 3.16))))
        for i, (y0, y1) in enumerate(((1.1, 4.4), (4.8, 8.4), (8.8, 11.6), (12.0, 14.1))):
            strips[2 + i]['boxes'].append(bx(PIER_IN + 0.03, PIER_IN + 0.13, y0, y1, *sorted(zs(sz, 4.25, 4.27))))
    for st_ in strips[:6]:
        for b in st_['boxes']:
            b[9] = GLOW
    th = PI / 4
    a1s = A_OUT + DG + 0.13
    strips[6]['boxes'].append(rad(th, a1s, a1s + 0.03, 2.5, 3.6, -0.12, 0.12, GLOW))
    strips[6]['boxes'].append(rad(th, a1s, a1s + 0.03, -3.6, -2.5, -0.12, 0.12, GLOW))

    # the vanes (right), the bar (right)
    vane_nodes = []
    L = REC_Z[1] - REC_Z[0] - 0.24
    zc_v = (REC_Z[0] + REC_Z[1]) / 2
    for i, yh in enumerate(VANE_Y):
        x, y = lean_pt(VANE_U, yh)
        v = node('vane_r_%d' % i, pos=(x, y, zc_v), rot=(0, 0, LEAN))
        v['boxes'] += [box(0, 0, 0, 0.1, 0.1, L + 0.14, COPPER), box(0, -VANE_CHORD / 2 - 0.02, 0, 0.06, VANE_CHORD, L, PLATE),
                       box(0.035, -VANE_CHORD + 0.02, 0, 0.065, 0.06, L, GILDED)]
        for zz in (-L / 3, 0.0, L / 3):
            v['boxes'].append(box(0.04, -VANE_CHORD / 2 - 0.02, zz, 0.02, VANE_CHORD, 0.08, STEEL))
        for sg in (-1, 1):
            v['boxes'].append(box(0.0, -0.08, sg * (L / 2 + 0.03), 0.14, 0.24, 0.05, STEEL))
        vane_nodes.append(v)
    x, y = lean_pt(BAR_U, BAR_Y)
    bh = 6.13
    bar_r = node('bar_r', pos=(x, y, BAR_Z), rot=(0, 0, LEAN),
                 boxes=[box(0, 0, 0, 0.16, bh, 0.36, RED), box(0, bh / 2 + 0.13, 0, 0.26, 0.26, 0.5, STEEL), box(0, -bh / 2 - 0.13, 0, 0.26, 0.26, 0.5, STEEL),
                        box(0.1, 0, 0, 0.1, 0.74, 0.28, BRASS)] +
                       [box(0.09, yy, 0, 0.02, 0.5, 0.3, HAZARD) for yy in (-2.2, -1.1, 1.1, 2.2)] +
                       [box(0.1, yy, 0, 0.03, 0.08, 0.08, BRASS) for yy in (-2.75, 2.75)])

    # ============================================================== CAP STACKS (right; mirrored as nodes below)
    def cap_base(T):
        T.extend(polyy(CAP_X, CAP_Z, 0.0, 0.33, 0.87, STEEL, n=12))
        T.extend(polyy(CAP_X, CAP_Z, 0.33, CAP_BASE_TOP - 0.52, 0.78, CANISTER, n=12))
        for y in (0.75, 1.05, 1.35, 1.65):
            T.extend(polyy(CAP_X, CAP_Z, y, 0.06, 0.82, STEEL, n=12, under=True))
        T.extend(polyy(CAP_X, CAP_Z, CAP_BASE_TOP - 0.19, 0.19, 0.83, GILDED, n=12, under=True))
        T.extend(polyy(CAP_X, CAP_Z, CAP_BASE_TOP - 0.19 - 0.28, 0.28, 0.8, STEEL, n=12))
        T.append(bx(CAP_X + 0.7, CAP_X + 1.3, 0.56, 1.58, CAP_Z - 0.41, CAP_Z + 0.41, STEEL))    # terminal box
        T.append(bx(CAP_X + 1.3, CAP_X + 1.33, 0.75, 1.4, CAP_Z - 0.3, CAP_Z + 0.3, HAZARD))
        T.append(bx(CAP_X + 1.3, 11.6, 1.15, 1.34, CAP_Z - 0.11, CAP_Z + 0.11, COPPER))           # the busbar to the buttress
        T.append(bx(11.42, 11.6, 1.15, 1.34, CAP_Z + 0.11, -4.46, COPPER))
        for xx in (11.05, 11.42):
            T.append(bx(xx - 0.09, xx + 0.09, 0.0, 1.15, CAP_Z - 0.09, CAP_Z + 0.09, STEEL))
    cap_base(R)

    def cap_stage(side, k, parent_top):
        tag = 'r' if side > 0 else 'l'
        apo = (0.36 * S, 0.29 * S, 0.22 * S)[k]
        depth = (1.12 * S, 1.02 * S, 0.93 * S)[k]
        pos = (side * CAP_X, CAP_BASE_TOP, CAP_Z) if k == 0 else (0, parent_top, 0)
        st = node('cap_%s_%d' % (tag, k), pos=pos)
        SB = st['boxes']
        SB.extend(polyy(0, 0, -depth, depth + 0.22, apo, FLUTED, n=12))
        for j, yy in enumerate(np.arange(-depth + 0.35, -0.05, 0.3)):            # rings every 0.3 down the can
            SB.extend(polyy(0, 0, float(yy) + (0.0 if k else 0.22), 0.06, apo + 0.045, CHROME if j % 2 else STEEL, n=12, under=True))
        SB.extend(polyy(0, 0, 0.22, 0.17, apo + 0.06, GILDED, n=12, under=True))   # the collar
        top = 0.41
        if k == 2:                                                                 # the insulator stack and terminal
            SB.extend(polyy(0, 0, 0.39, 0.12, 0.22, CHROME, n=12))
            for j in range(3):
                SB.extend(polyy(0, 0, 0.51 + j * 0.13, 0.05, 0.3 - 0.03 * j, BRASS, n=12, under=True))
                SB.extend(polyy(0, 0, 0.56 + j * 0.13, 0.08, 0.16, CHROME, n=8))
            SB.extend(polyy(0, 0, 0.9, 0.16, 0.11, COPPER, n=8))
        gnode = node('capglow_%s_%d' % (tag, k))
        gnode['boxes'].extend(polyy(0, 0, 0.0, 0.11, apo + 0.015, GLOW, n=12, under=True))
        st['children'].append(gnode)
        return st, top

    # ============================================================== BOOM POSTS (arms are nodes)
    for sz in (-1, 1):
        zc = sz * (BOOM_Z + 0.5)
        R.append(bx(6.98, 7.76, 0.0, 0.22, zc - 0.41, zc + 0.41, STEEL))
        for (dx_, dz_) in ((-0.3, -0.3), (-0.3, 0.3), (0.3, -0.3), (0.3, 0.3)):
            R.extend(polyy(BOOM_X + dx_, zc + dz_, 0.22, 0.06, 0.05, CHROME))
        R.extend(polyy(BOOM_X, zc, 0.22, 1.86, 0.32, STEEL, n=12))
        R.extend(polyy(BOOM_X, zc, 0.22, 0.15, 0.37, GILDED, n=12))
        for y in (0.9, 1.4):
            R.extend(polyy(BOOM_X, zc, y, 0.05, 0.35, STEEL, n=12, under=True))
        R.append(bx(BOOM_X - 0.28, BOOM_X + 0.28, 2.23, 2.45, zc - 0.28, zc + 0.28, STEEL))
        R.append(bx(BOOM_X - 0.13, BOOM_X + 0.13, 2.45, 2.64, zc - 0.13, zc + 0.13, RED))
        R.append(bx(BOOM_X - 0.2, BOOM_X + 0.2, 1.11, 1.58, *sorted((zc + sz * 0.32, zc + sz * 0.37))))   # rating plate
        R[-1][9] = BRASS
        R.append(bx(BOOM_X - 0.26, BOOM_X + 0.26, BOOM_Y - 0.26, BOOM_Y + 0.26, *sorted((sz * (BOOM_Z + 0.17), zc - sz * 0.22))))
        R[-1][9] = STEEL

    # ============================================================== DECK (way: flat, under 0.03; elsewhere plates)
    W = 3.5 * S                                                      # 6.5: the way's half width
    B.append(bx(-1.2 * S, 1.2 * S, 0.0, 0.02, -6.28, 6.28, TREAD))
    R.append(bx(1.2 * S, W, 0.0, 0.018, -6.28, 6.28, PLATE))
    for zz in (-3.6, -2.05, 2.05, 3.6):                              # seams across the plates (decals, under 0.03; clear of the drains)
        R.append(bx(1.2 * S + 0.02, W - 0.02, 0.018, 0.024, zz - 0.025, zz + 0.025, DARK))
    R.append(bx(4.35, 4.4, 0.018, 0.022, -6.26, 6.26, DARK))
    for sz in (-1, 1):
        B.append(bx(-W, W, 0.0, 0.025, *sorted(zs(sz, 0.93, 1.63))))                               # chevrons at the threshold
        B[-1][9] = HAZARD
        B.append(bx(-W, W, 0.0, 0.022, *sorted(zs(sz, 6.28, 6.5))))                                 # edge of the platform
        B[-1][9] = GILDED
        for sx in (-1, 1):
            for (z0, z1) in ((2.3, 2.95), (5.1, 4.2)):
                for (x0, x1) in ((5.2, 5.85), (3.2, 3.85)):
                    B.append(bx(sx * x0, sx * x1, 0.0, 0.026, *sorted(zs(sz, min(z0, z1), max(z0, z1)))))   # drains
                    B[-1][9] = GRATE
    # outside the way: plates, the trench grilles (ring foot to buttress, and beside the posts)
    for sz in (-1, 1):
        R.append(bx(W, FOOT_X0, 0.0, 0.03, *sorted(zs(sz, Z_OUT + 0.11, 4.64))))
        R[-1][9] = TREAD
        if sz < 0:
            R.append(bx(W, EDGE_X, 0.0, 0.03, -4.64, -6.28, TREAD))
            R.append(bx(W, EDGE_X, 0.0, 0.035, -6.28, -6.5, HAZARD))
    R.append(bx(A_OUT + 0.14, FOOT_X0, 0.0, 0.025, -(Z_OUT + 0.11), Z_OUT + 0.11, DARK))           # the trench under the ring's side
    for z0 in np.arange(-(Z_OUT + 0.08), Z_OUT + 0.08 - 0.5, 1.12):                               # its grille in sections
        R.append(bx(A_OUT + 0.17, FOOT_X0 - 0.03, 0.025, 0.06, z0 + 0.02, min(z0 + 1.1, Z_OUT + 0.08), GRATE))
    R.append(bx(10.44, 10.89, 0.025, 0.045, -Z_OUT, Z_OUT, COPPER))
    for sz in (-1, 1):                                                # trench beside the boom post, to the buttress
        z0, z1 = sz * 4.83, sz * 5.66
        R.append(bx(7.98, FOOT_X0, 0.03, 0.045, *sorted((z0, z1))))
        R[-1][9] = DARK
        for x0 in np.arange(8.0, FOOT_X0 - 0.4, 1.0):
            R.append(bx(x0 + 0.02, min(x0 + 0.98, FOOT_X0 - 0.02), 0.045, 0.075, *sorted((z0 + sz * 0.03, z1 - sz * 0.03))))
            R[-1][9] = GRATE
        R.append(bx(7.98, FOOT_X0, 0.03, 0.1, *sorted((z0 - sz * 0.05, z0))))
        R[-1][9] = STEEL
        R.append(bx(7.98, FOOT_X0, 0.03, 0.1, *sorted((z1, z1 + sz * 0.05))))
        R[-1][9] = STEEL
    for sz in (-1, 1):                                                # the sill blocks where the index ring goes into the deck
        R.append(bx(A_IN + 0.005, 10.31, 0.0, 0.78, *sorted(zs(sz, Z_OUT + 0.11, 3.71))))
        R[-1][9] = STEEL
        R.append(bx(A_IN + 0.03, 10.28, 0.0, 0.15, *sorted(zs(sz, 3.71, 3.79))))
        R[-1][9] = GILDED
        R.append(bx(7.52, 9.19, 0.19, 0.63, *sorted(zs(sz, 3.71, 3.75))))
        R[-1][9] = BRASS
    B.append(bx(W, EDGE_X, 0.0, 0.03, 4.64, 6.28, TREAD))
    B.append(bx(-8.4, -W, 0.0, 0.03, 4.64, 6.28, TREAD))
    B.append(bx(W, EDGE_X, 0.0, 0.035, 6.28, 6.5, HAZARD))
    B.append(bx(-8.4, -W, 0.0, 0.035, 6.28, 6.5, HAZARD))

    # ============================================================== mirror the right half into the frame
    B.extend(R)
    B.extend(mx(b) for b in R)

    for side in (1, -1):
        tag = 'r' if side > 0 else 'l'
        if side < 0:
            kids.append(node('dump_l', boxes=[mx(b) for b in dump_r['boxes']]))
            kids.append(node('pump_l', pos=(-PUMP[0], PUMP[1], 0), boxes=[mx(b) for b in pump_r['boxes']]))
        else:
            kids.append(dump_r)
        for i, v in enumerate(vane_nodes):
            if side > 0:
                kids.append(v)
            else:
                kids.append(node('vane_l_%d' % i, pos=(-v['pos'][0], v['pos'][1], v['pos'][2]), rot=(0, PI, LEAN), boxes=[list(b) for b in v['boxes']]))
        if side > 0:
            kids.append(bar_r)
        else:
            kids.append(node('bar_l', pos=(-bar_r['pos'][0], bar_r['pos'][1], bar_r['pos'][2]), rot=(0, 0, -LEAN), boxes=[mx(b) for b in bar_r['boxes']]))
        s0, t0 = cap_stage(side, 0, 0)
        s1, t1 = cap_stage(side, 1, t0)
        s2, _ = cap_stage(side, 2, t1)
        s1['children'].append(s2)
        s0['children'].append(s1)
        kids.append(s0)
    for (p, fi) in fan_nodes:
        for side in (1, -1):
            k = (0 if side > 0 else 2) + fi
            Rm = Rz(side * LEAN) @ Ry(side * PI / 2)
            fnode = node('fan_%d' % k, pos=(side * p[0], p[1], p[2]), rot=euler(Rm))
            F = fnode['boxes']
            F.extend(polyz(0, 0, -0.1, 0.12, 0.22, STEEL, n=12))
            F.extend(polyz(0, 0, 0.12, 0.19, 0.12, BRASS, n=8))
            for j in range(9):
                a = j * 2 * PI / 9
                Rb = Rz(a) @ Rx(0.42)
                c = (0.5 * math.cos(a), 0.5 * math.sin(a), 0.0)
                F.append(obox(c, (0.6, 0.24, 0.035), Rb, STEEL if j else PLATE))
            kids.append(fnode)
    fans = sorted([n for n in kids if n.get('name', '').startswith('fan_')], key=lambda n: n['name'])
    others = [n for n in kids if not n.get('name', '').startswith('fan_')]
    kids[:] = others + fans

    # booms: lattice arms along local +x from the pivot; the right ones turned half round so +drz raises all four
    for sz, fb in ((1, 'f'), (-1, 'b')):
        for side, lr in ((-1, 'l'), (1, 'r')):
            pos = (side * BOOM_X, BOOM_Y, sz * BOOM_Z)
            rot = (0, PI, 0) if side > 0 else (0, 0, 0)
            bm = node('boom_%s_%s' % (fb, lr), pos=pos, rot=rot)
            A = bm['boxes']
            A.extend(polyz(0, 0, -0.17, 0.17, 0.24, STEEL, n=12))
            A.extend(polyz(0, 0, -0.2, 0.2, 0.09, CHROME, n=8))
            Lb = BOOM_L
            A.append(box(0.62, 0, 0, 0.82, 0.42, 0.22, STEEL))                       # the root casting
            for yy in (0.2, -0.2):                                                    # the two chords, hazard-striped
                A.append(box(Lb / 2 + 0.47, yy, 0, Lb - 1.1, 0.1, 0.14, HAZARD))
            n_l = 13
            x0, x1 = 1.0, Lb - 0.3
            for i in range(n_l):                                                      # the lacing
                xa = x0 + (x1 - x0) * i / n_l
                xb = x0 + (x1 - x0) * (i + 1) / n_l
                ya, yb = (0.16, -0.16) if i % 2 == 0 else (-0.16, 0.16)
                A.append(beam((xa, ya, 0), (xb, yb, 0), 0.05, 0.06, STEEL))
            for xx in np.arange(1.6, Lb - 0.3, 1.4):                                  # battens and bands
                A.append(box(xx, 0, 0, 0.07, 0.48, 0.17, STEEL))
            A.append(box(Lb - 0.12, 0, 0, 0.24, 0.48, 0.2, RED))                      # the tip and its lamp
            A.append(box(Lb - 0.12, 0.27, 0, 0.12, 0.06, 0.12, GLASS))
            A.append(box(-0.6, 0, 0, 0.74, 0.5, 0.32, STEEL))                         # the counterweight, in plates
            for xx in (-0.85, -0.6, -0.35):
                A.append(box(xx, 0, 0, 0.2, 0.53, 0.34, PLATE))
            kids.append(bm)

    # ============================================================== SEMAPHORES: a post left of the way on each face
    for (px, py, pz), tag in zip(SEMA, 'fb'):
        sz = 1 if pz > 0 else -1
        cz = sz * SEMA_POST_Z
        B.extend(polyy(px, cz, 0.0, 0.46, 0.63, STEEL, n=12))
        B.extend(polyy(px, cz, 0.46, 1.67, 0.56, STEEL, n=12))
        B.extend(polyy(px, cz, 2.13, 2.7, 0.45, FLUTED, n=12))
        B.extend(polyy(px, cz, 4.83, 4.0, 0.37, FLUTED, n=12))
        for y in (2.13, 4.75, 7.43):
            B.extend(polyy(px, cz, y, 0.19, 0.5, GILDED, n=12, under=True))
        for y in (3.4, 6.1):
            B.extend(polyy(px, cz, y, 0.06, 0.47, STEEL, n=12, under=True))
        B.extend(polyy(px, cz, 8.82, 0.22, 0.5, STEEL, n=12, under=True))
        B.extend(polyy(px, cz, 9.04, 0.56, 0.19, BRASS, n=8))
        B.append(bx(px - 0.37, px + 0.37, py - 0.52, py + 0.52, *sorted((cz + sz * 0.35, cz + sz * 0.53))))
        B[-1][9] = STEEL
        B.append(bx(px - 0.15, px + 0.15, py - 0.15, py + 0.15, *sorted((cz + sz * 0.52, pz - sz * 0.09))))
        B[-1][9] = CHROME
        B.append(bx(px - 0.32, px + 0.32, 6.04, 7.15, *sorted((cz - sz * 0.35, cz - sz * 0.78))))   # the lamp case
        B[-1][9] = CANISTER
        B.append(bx(px - 0.22, px + 0.22, 6.22, 6.96, *sorted((cz - sz * 0.78, cz - sz * 0.81))))
        B[-1][9] = GLASS
        # rungs up the post's side, human size, on two stiles
        for dz_ in (-0.2, 0.2):
            B.append(bx(px - 0.62, px - 0.56, 0.46, 8.6, cz + dz_ - 0.03, cz + dz_ + 0.03, STEEL))
        for y in np.arange(0.8, 8.5, 0.3):
            B.append(bx(px - 0.64, px - 0.56, y - 0.02, y + 0.02, cz - 0.2, cz + 0.2, CHROME))
        arm = node('sema_%s' % tag, pos=(px, py, pz), rot=(0, 0 if sz > 0 else PI, 0))
        AL = 3.71
        arm['boxes'] += [box(-AL / 2, 0, 0, AL, 0.59, 0.11, RED), box(-AL + 0.65, 0, 0, 0.41, 0.6, 0.13, CHROME),
                         box(-AL + 0.07, 0, 0, 0.13, 0.62, 0.14, GILDED), box(0, 0, 0, 0.56, 0.56, 0.18, STEEL),
                         box(0.6, 0, 0, 0.67, 0.45, 0.1, BRASS), box(0.67, -0.09, 0, 0.33, 0.26, 0.12, GLASS)]
        for xx in (-0.9, -1.6, -2.3, -2.9):
            arm['boxes'].append(box(xx, 0, 0, 0.06, 0.56, 0.125, STEEL))
        arm['boxes'].append(box(-AL / 2, 0.27, 0, AL - 0.3, 0.05, 0.13, STEEL))
        arm['boxes'].append(box(-AL / 2, -0.27, 0, AL - 0.3, 0.05, 0.13, STEEL))
        kids.append(arm)

    # ============================================================== EMITTER ARMS (folded into their pockets)
    def arm_boxes(A, Gl, L):
        """Arm along local +x from the hinge; local +y points into the opening once it is in its pocket. A box girder:
        two side plates with dark lightening holes, flanges top and bottom, ribs, a cylinder and the feeds."""
        yc = -0.06 * S
        A.extend(polyz(0, yc, -0.43, 0.43, 0.22, CHROME, n=12))                    # the knuckle
        A.extend(polyz(0, yc, -0.45, 0.45, 0.09, BRASS, n=8))
        for sg in (-1, 1):                                                          # side plates
            A.append(box(L * 0.47, yc, sg * 0.27, L * 0.8, 0.42, 0.06, STEEL))
            for f in (0.3, 0.5, 0.7):
                A.append(box(L * f, yc, sg * 0.302, 0.22, 0.16, 0.012, DARK))
        A.append(box(L * 0.47, yc + 0.19, 0, L * 0.8, 0.05, 0.6, PLATE))         # flanges
        A.append(box(L * 0.47, yc - 0.19, 0, L * 0.8, 0.05, 0.6, PLATE))
        A.append(box(L * 0.47, yc, 0, L * 0.8, 0.33, 0.48, DARK))                  # the web inside
        for f in (0.12, 0.25, 0.42, 0.58, 0.74):
            A.append(box(L * f, yc, 0, 0.08, 0.44, 0.66, GILDED))                  # ribs
        A.append(box(L * 0.45, yc + 0.07, 0.35, L * 0.55, 0.12, 0.08, CHROME))     # the cylinder along the side
        A.append(box(L * 0.45, yc + 0.07, -0.35, L * 0.55, 0.09, 0.07, COPPER))    # the feed
        A.append(box(L * 0.45, yc - 0.07, -0.35, L * 0.55, 0.09, 0.07, COPPER))
        A.append(box(L - 0.5, yc, 0, 0.48, 0.48, 0.8, DARK))                       # the head
        A.append(box(L - 0.5, yc, 0, 0.37, 0.5, 0.85, BRASS))
        for zz in (-0.26, 0.26):
            A.append(box(L - 0.15, yc, zz, 0.3, 0.19, 0.13, BRASS))                # its two prongs
        Gl.append(box(L - 0.15, yc, 0, 0.22, 0.15, 0.22, GLOW))
        Gl.append(box(L - 0.03, yc, 0, 0.06, 0.11, 0.11, GLOW_WHITE))
    for k in range(8):
        if k < 4:
            (hx, hy), phi = EMIT_R[k]
            pos, rot = (hx, hy, 0), (0, 0, phi)
        else:
            (hx, hy), phi = EMIT_R[7 - k]
            pos, rot = (-hx, hy, 0), (0, PI, phi)
        em = node('emit_%d' % k, pos=pos, rot=rot)
        gl = node('emitglow_%d' % k)
        arm_boxes(em['boxes'], gl['boxes'], EMIT_LEN[k if k < 4 else 7 - k])
        em['children'].append(gl)
        kids.append(em)

    # ============================================================== glow bands on the faces
    lb, sg_ = node('linkband'), node('safeglow')
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_OUT)[k]
        st = 0.004 if odd else 0.0
        a0 = A_STA + (DG if odd else 0.0)
        for sz in (-1, 1):
            lb['boxes'].append(rad(th, a0 + 0.07, a0 + 0.12, tl + (0.7 if k == 0 else 0), th_ - (0.7 if k == 4 else 0), sz * Z_OUT, sz * (Z_OUT + 0.016 + st), GLOW))
        th, apo, tl, th_, odd = flats(A_LIN)[k]
        a0 = A_IN + (DG if odd else 0.0)
        for sz in (-1, 1):
            sg_['boxes'].append(rad(th, a0 + 0.1, a0 + 0.24, tl + (0.9 if k == 0 else 0), th_ - (0.9 if k == 4 else 0), sz * (Z_LIN + 0.06), sz * (Z_LIN + 0.078 + st), AMBER))
    kids += [lb, sg_] + strips
    kids.append(node('lanelamp', boxes=[bx(sx * 2.41, sx * 2.64, 0.0, 0.028, *sorted(zs(sz, 1.76, 2.88))) for sx in (-1, 1) for sz in (-1, 1)]))
    for b in kids[-1]['boxes']:
        b[9] = GLOW

    # ============================================================== the desk: the small gate's, at its own size, front left
    desk = node('desk')
    for i, (a, _, d) in enumerate(DESK_CELLS):
        cx, cz = float(a), float(d)
        desk['boxes'] += [bx(cx - 0.47, cx + 0.47, 0.1, 0.9, cz - 0.47, cz + 0.47, SLATE), bx(cx - 0.5, cx + 0.5, 0.0, 0.1, cz - 0.5, cz + 0.5, STEEL),
                          bx(cx - 0.49, cx + 0.49, 0.9, 1.0, cz - 0.49, cz + 0.49, GILDED if i != 1 else STEEL),
                          bx(cx - 0.4, cx + 0.4, 0.2, 0.75, cz + 0.47, cz + 0.49, PLATE)]
    fz = DESK_CELLS[0][2] + 0.49
    desk['boxes'] += [bx(-13.2, -12.8, 0.35, 0.65, fz, fz + 0.01, HAZARD), bx(-11.2, -10.8, 0.35, 0.65, fz, fz + 0.01, CHROME),
                      bx(-12.3, -11.7, 0.3, 0.7, fz, fz + 0.01, BRASS)]
    kids.append(desk)

    # ---------------------------------------------------------------- the "gate" numbers (the large gate's own)
    opening = [[a, r] for r in range(len(OPEN_HALF)) for a in range(-OPEN_HALF[r], OPEN_HALF[r] + 1)]
    dch = (A_IN + DG) * S2 + RC
    hold, tipw, tips = [], [], []
    for k in range(8):
        j = k if k < 4 else 7 - k
        (hx, hy), phi = EMIT_R[j]
        sgn = 1 if k < 4 else -1
        tip = (EMIT_LEN[j], -0.06 * S, 0.0)
        tips.append([round(tip[0], 4), round(tip[1], 4), 0.0])
        for ang, out in ((phi + EMIT_HOLDS[j], hold), (phi + EMIT_UNF[j], tipw)):
            c, s_ = math.cos(ang), math.sin(ang)
            out.append([round(sgn * (hx + tip[0] * c - tip[1] * s_), 4), round(hy + tip[0] * s_ + tip[1] * c, 4), 0.0])
    W2 = 3.5 * S
    top = round(RT + 1.37, 3)
    gate = {'opening': opening, 'scale': round(S, 6), 'ring_r': round((IDX_IN + IDX_OUT) / 2, 4), 'ring_z': round(IDX_Z1, 4), 'sill_y': 0.03, 'crown_y': round(7.0 * S, 4),
            'pointer': [0.0, 16.99, 3.45],
            'centre': [0, RC, 0], 'ring_in': round(IDX_IN, 4), 'ring_out': round(IDX_OUT, 4), 'inner': A_IN, 'half_depth': round(Z_LIN + 0.06, 4),
            'outline': [[-W2, 0], [W2, 0], [W2, round(dch - W2, 4)], [round(dch - 2 * W2, 4), 7.0 * S], [round(2 * W2 - dch, 4), 7.0 * S], [-W2, round(dch - W2, 4)]],
            'mark': round(MARK, 5), 'slew': round(2 * PI / 3, 5), 'shoes': [round(a, 5) for a in SHOE_A], 'shoe_gap': round(SHOE_GAP, 4),
            'pin_drop': round(PIN_DROP, 4), 'teeth': TEETH, 'pinion_teeth': PIN_TEETH, 'pinion_ratio': -6,
            'pinions': [[round(v, 4) for v in (math.cos(GEAR_A[i % 2]) * PIN_C, RC + math.sin(GEAR_A[i % 2]) * PIN_C, (1 if i < 2 else -1) * (IDX_Z0 + IDX_Z1) / 2)] for i in range(4)],
            'emit_tip': tips, 'emit_hold': hold, 'emit_aim': tipw,
            'emit_unfold': [EMIT_UNF[k if k < 4 else 7 - k] for k in range(8)], 'emit_hold_angle': [EMIT_HOLDS[k if k < 4 else 7 - k] for k in range(8)],
            'booms': [[round(-BOOM_X, 4), round(BOOM_Y, 4), round(BOOM_Z, 4)], [round(BOOM_X, 4), round(BOOM_Y, 4), round(BOOM_Z, 4)],
                      [round(-BOOM_X, 4), round(BOOM_Y, 4), round(-BOOM_Z, 4)], [round(BOOM_X, 4), round(BOOM_Y, 4), round(-BOOM_Z, 4)]], 'boom_raise': round(PI / 2, 5),
            'caps': [[round(-CAP_X, 4), round(CAP_BASE_TOP, 4), round(CAP_Z, 4)], [round(CAP_X, 4), round(CAP_BASE_TOP, 4), round(CAP_Z, 4)]], 'cap_rise': [round(v, 4) for v in CAP_RISE],
            'fans': [[round(s * p[0], 4), round(p[1], 4), round(p[2], 4)] for s in (1, -1) for (p, fi) in fan_nodes], 'fan_axis': 'local z (the outer face\'s normal)',
            'sema': [[round(v, 4) for v in p] for p in SEMA], 'sema_drop': SEMA_DROP,
            'vane_y': list(VANE_Y), 'vanes': N_VANE, 'vane_ajar': VANE_AJAR, 'vane_wide': VANE_WIDE, 'vane_hang': VANE_HANG, 'bar_travel': round(BAR_TRAVEL, 4),
            'pumps': [[round(PUMP[0], 4), round(PUMP[1], 4), 0], [round(-PUMP[0], 4), round(PUMP[1], 4), 0]], 'pump_axis': 'z', 'lean': round(LEAN, 5), 'pier_top': round(WALK_Y, 4),
            'top': top, 'strips': 8, 'desk': [list(c) for c in DESK_CELLS]}
    model = {'glow_from': 10, 'core': [0, RC, 0], 'lens': [0, round(7.0 * S, 4), 0], 'ring': round(IDX_OUT, 4), 'tips': [[0, top, 0]], 'gate': gate, 'root': root}
    return model


# ---------------------------------------------------------------------------------------------------- the checks
GLOW_NODES = G.GLOW_NODES
WANTED = (['frame', 'desk', 'index'] + ['shoe_%d' % i for i in range(6)] + ['pin_%d' % i for i in range(6)]
          + ['vane_%s_%d' % (s, i) for s in 'lr' for i in range(N_VANE)] + ['bar_l', 'bar_r', 'sema_f', 'sema_b', 'pump_l', 'pump_r']
          + ['pinion_%d' % i for i in range(4)] + ['fan_%d' % i for i in range(4)]
          + ['cap_%s_%d' % (s, i) for s in 'lr' for i in range(3)] + ['capglow_%s_%d' % (s, i) for s in 'lr' for i in range(3)]
          + ['emit_%d' % i for i in range(8)] + ['emitglow_%d' % i for i in range(8)]
          + ['boom_f_l', 'boom_f_r', 'boom_b_l', 'boom_b_r', 'coilglow']
          + ['strip_%d' % i for i in range(8)] + ['inset_%d' % i for i in range(6)] + ['linkband', 'safeglow', 'dump_l', 'dump_r', 'lanelamp'])


def check(model, label='', turn=None, quiet=False):
    """Contact (every box connects down to the ground, as tools/bug_screen.py check 8 sees it, and at the model
    script's tighter 0.05), nothing under the ground but the index ring's arc, nothing off the platform, the glow
    nodes, the names, nothing in the opening's cells (any depth within the ring) or standing on the way, nothing in
    the desk's cells but the desk."""
    allb, names = G.flat_boxes(model, turn)
    n = len(allb)
    lo = np.array([b[0] for b in allb]); hi = np.array([b[1] for b in allb])
    out = {}
    for TOL, ground_at in ((0.05, 0.05), (0.08, 0.12)):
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
        ground = {find(i) for i in range(n) if lo[i, 1] <= ground_at}
        out[TOL] = [allb[i][2] + ' ' + str([round(v, 3) for v in allb[i][3][:6]]) for i in range(n) if find(i) not in ground]
    under = [allb[i][2] for i in range(n) if lo[i, 1] < -0.01]
    sunk = [u for u in under if u.split('/')[-1] == 'index']
    outside = sorted({allb[i][2] for i in range(n) if max(abs(lo[i, 0]), abs(hi[i, 0])) > EDGE_X + 0.0001 or max(abs(lo[i, 2]), abs(hi[i, 2])) > EDGE_Z + 0.0001})

    def glow_only(nd, bad):
        nm = nd.get('name', '')
        g = nm.startswith(GLOW_NODES)
        if g and any(b[9] not in GLOWS for b in nd['boxes']):
            bad.append(nm)
        if not g and any(b[9] in GLOWS for b in nd['boxes']):
            bad.append('(glow tile outside a glow node) ' + (nm or '?'))
        for c in nd['children']:
            glow_only(c, bad)
        return bad
    gpts = np.linspace(0.02, 0.98, 6)

    def inside(cells, zlist, skip=lambda nm: False):
        P = np.array([(a - 0.5 + u, (y - 1) + v, z, 1.0) for (a, y) in cells for u in gpts for v in gpts for z in zlist])
        hit = {}
        for i in range(n):
            if skip(allb[i][2]) or hi[i, 1] <= 0.031:          # deck decals (chevrons, drains, lane lamps, seams) are not in the way
                continue
            if hi[i, 1] < P[:, 1].min() or lo[i, 1] > P[:, 1].max() or lo[i, 0] > P[:, 0].max() or hi[i, 0] < P[:, 0].min() or lo[i, 2] > max(zlist) or hi[i, 2] < min(zlist):
                continue
            q = (np.linalg.inv(allb[i][4]) @ P.T).T[:, :3]
            m = np.all(np.abs(q) <= np.array(allb[i][3][3:6]) / 2 - 1e-6, axis=1)
            if m.any():
                hit[allb[i][2]] = hit.get(allb[i][2], 0) + int(m.sum())
        return hit
    cells = [(a, 1 + r) for r in range(len(OPEN_HALF)) for a in range(-OPEN_HALF[r], OPEN_HALF[r] + 1)]
    way = [allb[i][2] + ' top %.3f' % hi[i, 1] for i in range(n) if hi[i, 0] > -6.499 and lo[i, 0] < 6.499 and lo[i, 1] < 0.5 and hi[i, 1] > 0.031]
    print('%s%d boxes; footprint +-%.3f x +-%.3f; top %.3f' % (label, n, max(abs(lo[:, 0]).max(), abs(hi[:, 0]).max()), max(abs(lo[:, 2]).max(), abs(hi[:, 2]).max()), hi[:, 1].max()))
    print('  floating (0.05):', len(out[0.05]), out[0.05][:10])
    print('  floating (bug_screen, 0.08):', len(out[0.08]), out[0.08][:10])
    print('  underground:', len(under) - len(sunk), sorted(set(under) - set(sunk))[:12], '| index arc under the deck: %d boxes, lowest %.2f' % (len(sunk), lo[:, 1].min()) if sunk else '')
    print('  outside the 27 x 13:', outside)
    if not quiet:
        print('  glow problems:', glow_only(model['root'], []))
        print('  named nodes missing:', [w for w in WANTED if w not in names], ' duplicated:', sorted({x for x in names if names.count(x) > 1}))
        print('  in the opening\'s cells, through the ring\'s depth (z -2.7..2.7):', inside(cells, (-2.69, -2.0, -1.2, -0.49, 0.0, 0.49, 1.2, 2.0, 2.69)))
        print('  in the way (x -6.5..6.5, any z), higher than 0.03 under y 0.5:', sorted(set(way))[:12], len(way))
        dk = inside([(a, y) for (a, y, d) in DESK_CELLS] + [(a, 2) for (a, y, d) in DESK_CELLS], [d + o for (a, y, d) in DESK_CELLS[:1] for o in (-0.45, 0.0, 0.45)], skip=lambda nm: nm.endswith('desk'))
        print('  in the desk and console cells but the desk:', dk)
    return len(out[0.08]), len(under) - len(sunk), len(sunk)


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == '--check':
        m = json.load(open(sys.argv[2]))
        turn = None
        for a in sys.argv[3:]:
            if a.startswith('index='):
                turn = float(a.split('=')[1])
        check(m, sys.argv[2].split('/')[-1] + ': ', turn=turn)
    else:
        model = build()
        out = sys.argv[1] if len(sys.argv) > 1 else '/tmp/rr/gatebig/raw/rift_gate_large.json'
        os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
        json.dump(model, open(out, 'w'))
        print('written', out)
        check(model, 'authored: ')
        if '--turns' in sys.argv:
            for t in (0.6, 2 * PI / 3, 2.5):
                check(model, 'index turned %.2f: ' % t, turn=t, quiet=True)

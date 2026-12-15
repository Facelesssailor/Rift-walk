"""2.163: the Rift Gate, rebuilt (the first one, 2.161, is tools/rift_gate_model_v1.py). Run:
    python3 tools/rift_gate_model.py OUT.json                    (writes the model, prints the checks)
    python3 tools/rift_gate_model.py --check POSED.json [index=rad] (the checks on any model file, e.g. from pose_model.py)
Then clip_author.py with the output named rift_gate.json, then zfight_check.py --fix, then copy to the machine folder
(docs/rift_gate_model_notes.md has the whole line). Do not pipe this into head: it writes the file after it prints.

Origin: the centre of the platform's top (the controller is the block under it). +z is the gate's front, +x runs
along the plane to the operator's right as he looks at the front. Platform x -7.5..7.5, z -3.5..3.5. Ring axis y 3.5.

The brief is docs/references/rift_gate_revamp_sheet.md, sections 1 and 2. What stands where:
  ring       three layers in depth round the 43-cell opening: the LINER (3.5 to 3.85 out from the axis, full depth,
             eight emitter pockets), the STATOR (3.85 to 4.6, recessed: copper coil packs behind grille bars, the
             glow node coilglow in the gaps), the OUTER RING of cast segments (4.6 to 5.5, ribs on the rim, bolted
             flanges, lifting eyes). The toothed INDEX ring rides on each face (4.95 to 5.6, 96 teeth) on roller
             trucks, and four drive PINIONS mesh with it from two gearboxes on the upper chamfers.
  shoes      six lock shoes on the ring's six corners above the deck; a locking pin drops through each when it seats.
  emitters   eight arms folded into pockets in the liner, numbered clockwise from the front starting at the crown.
  buttresses a solid core wrapped in a truss (columns, girders, cross-braces), a vane bank of six and two fans on the
             outer face, a pump on the front and back, a ladder and a railed walkway on top; a yoke grips the ring.
  caps       a telescoping capacitor stack of three stages behind each side, between the ring and the buttress.
  booms      two pairs of barrier booms on posts at the sides of the way, front and back; down they meet.
  deck       plates, gratings over cable trenches, hazard chevrons at the threshold, drains. The way through
             (x -3.5..3.5) is flat: nothing on it stands higher than 0.03.

AUTHORED POSE = dead and sealed: shoes back, pins up, caps down, emitters folded, vanes shut, bars clear, booms down,
semaphore arms level. Clip conventions (clip_author.py, section 2.163): shoe dx -SHOE_GAP seats; pin dy -PIN_DROP
drops; cap dy + rises; emit drz + unfolds; vane drz + opens; bar dz -BAR_TRAVEL... (see the gate dict); boom drz +
raises; sema drz + drops."""
import json, math, sys
import numpy as np

STEEL, DARK, PLATE, COPPER, BRASS, GRATE, HAZARD, CHROME, RUBBER, RED, GLOW, GLOW_WHITE, AMBER, SCREEN, GLOW_RED, GLASS = range(16)
GILDED, TREAD = 18, 20
SLATE, FLUTED, WEAVE, ENAMEL, DIAL, CARDS = 21, 22, 23, 24, 25, 26
COIL, CANISTER = 27, 28
GLOWS = (GLOW, GLOW_WHITE, AMBER, GLOW_RED)

PI = math.pi
S2 = math.sqrt(2.0)
T8 = math.tan(PI / 8)

# ---------------------------------------------------------------- the numbers everything hangs on
RC = 3.5                      # ring axis height
DG = 0.04                     # the chamfer flats stand this much further out than the upright and crown flats
A_IN, A_LIN, A_STA, A_OUT = 3.5, 3.85, 4.6, 5.5      # liner inner face / liner-stator / stator-outer ring / outer rim
Z_LIN, Z_OUT, Z_STA = 1.45, 1.45, 1.06               # half depths: liner, outer ring, the stator's grille plane
IDX_IN, IDX_ROOT, IDX_OUT = 4.95, 5.42, 5.6          # index ring: inner edge, tooth root, tooth tip
IDX_Z0, IDX_Z1 = 1.47, 1.75
IDX_N, TEETH = 48, 96
RP = (IDX_ROOT + IDX_OUT) / 2                        # pitch radius 5.51
PIN_R = RP / 6.0                                     # pinion pitch radius: the renderer turns the pinions 6x, the other way
PIN_C = RP + PIN_R                                   # pinion centre from the axis
GEAR_A = (PI / 4, 3 * PI / 4)
MARK = 5 * 2 * PI / 32                               # the gold mark's parked place (56.25 deg from +x), as 2.161
SHOE_A = [math.radians(a) for a in (-22.5, 22.5, 67.5, 202.5, 157.5, 112.5)]
SHOE_GAP = 0.35
SHOE_R = IDX_OUT + 0.02
PIN_DROP = 0.3
PIER_IN = 6.15
FACE_X0, FACE_Y0, FACE_K = 7.3, 0.4, 0.35 / 7.4
LEAN = math.atan(FACE_K)
COSL, SINL = math.cos(LEAN), math.sin(LEAN)
PIER_TOP = 7.75
WALK_Y = 7.95                                        # top of the walkway grating
VANE_Y = (5.05, 4.5, 3.95, 3.4, 2.85, 2.3)           # hinge heights, vane 0 at the top
VANE_U = -0.21
REC_Y, REC_Z = (1.75, 5.32), (-1.3, 1.95)
VANE_AJAR, VANE_WIDE, VANE_HANG = 0.14, 0.85, 1.1
BAR_Y, BAR_U, BAR_Z, BAR_TRAVEL = 3.52, -0.03, 1.72, -1.62
LADDER_Z = (-1.92, -1.48)
FAN_YZ = ((6.78, 1.12), (6.78, -0.42))               # outer-face fans: (y, z) of fan 0 (front) and fan 1 (back) each side
PUMP = (6.84, 1.45)
BOOM_X, BOOM_Y, BOOM_Z, BOOM_L = 3.97, 1.06, 2.0, 3.95
SEMA = ((-4.2, 4.3, 3.42), (4.2, 4.3, -3.42))
SEMA_POST_Z = 3.06
SEMA_DROP = 0.87
CAP_X, CAP_Z = 5.15, -2.92
CAP_RISE = (1.0, 0.95, 0.9)
CAP_BASE_TOP = 1.3
TOP_HOOD = 10.85

# the eight emitter hinges, right half (left is the mirror): hinge point (0.1 behind the liner face), fold direction
# (along the liner, toward the crown), arm length, hold angle (the tip about 0.5 inside the liner's face)
def _cham(t):
    """A point on the right chamfer's face, t along it from its middle (+ toward the crown), pushed 0.1 behind it."""
    a = A_IN + DG
    n, tg = (0.70711, 0.70711), (-0.70711, 0.70711)
    return (a * n[0] + t * tg[0] + 0.1 * n[0], RC + a * n[1] + t * tg[1] + 0.1 * n[1])


EMIT_R = [((1.45, 7.1), PI), (_cham(-1.22), 3 * PI / 4), ((3.6, 3.0), PI / 2), ((3.6, 0.4), PI / 2)]
EMIT_LEN = [1.3, 2.0, 1.9, 1.9]
EMIT_HOLDS = [round(math.asin(0.17 / L), 4) for L in EMIT_LEN]      # (review 2.163 C3) tips end on the liner face, where the settled membrane meets the ring (was 0.6: 0.45 inside it)
EMIT_HOLD = EMIT_HOLDS[0]
POCKET = [(2, -1.57, -0.15), (1, -1.34, 0.9), (0, -0.62, 1.47), (0, -3.22, -1.14)]


def _unfold(h, phi):
    a = math.atan2(RC - h[1], -h[0]) - phi
    while a < 0:
        a += 2 * PI
    return a


EMIT_UNF = [round(_unfold(h, phi), 4) for h, phi in EMIT_R]


# ---------------------------------------------------------------- box helpers
def box(cx, cy, cz, w, h, d, mat, rx=0.0, ry=0.0, rz=0.0):
    return [round(cx, 4), round(cy, 4), round(cz, 4), round(w, 4), round(h, 4), round(d, 4), round(rx, 5), round(ry, 5), round(rz, 5), mat, 0.0, 0]


def bx(x0, x1, y0, y1, z0, z1, mat):
    return box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, abs(x1 - x0), abs(y1 - y0), abs(z1 - z0), mat)


def node(name=None, pos=(0, 0, 0), boxes=None, children=None, rot=(0, 0, 0)):
    n = {'pos': [round(v, 4) for v in pos], 'rot': [round(v, 5) for v in rot], 'boxes': boxes or [], 'children': children or []}
    if name:
        n['name'] = name
    return n


def rad(th, r0, r1, t0, t1, z0, z1, mat, oy=RC):
    """A box in the ring's terms: r0..r1 out from the axis along th, t0..t1 across (positive counter-clockwise from
    the front), z0..z1. oy = 0 inside the index node (its origin is the axis)."""
    c, s = math.cos(th), math.sin(th)
    r, t = (r0 + r1) / 2, (t0 + t1) / 2
    return box(r * c - t * s, oy + r * s + t * c, (z0 + z1) / 2, abs(r1 - r0), abs(t1 - t0), abs(z1 - z0), mat, rz=th)


def pol(th, r, t, oy=RC):
    c, s = math.cos(th), math.sin(th)
    return (r * c - t * s, oy + r * s + t * c)


def mx(b):
    """Mirror a box in x = 0."""
    return [-b[0], b[1], b[2], b[3], b[4], b[5], b[6], -b[7], -b[8], b[9], b[10], b[11]]


def mz(b):
    return [b[0], b[1], -b[2], b[3], b[4], b[5], -b[6], -b[7], b[8], b[9], b[10], b[11]]


def Rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def Ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def Rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler(R):
    sy = max(-1.0, min(1.0, R[0, 2]))
    ry = math.asin(sy)
    if abs(sy) < 0.99999:
        rx = math.atan2(-R[1, 2], R[2, 2]); rz = math.atan2(-R[0, 1], R[0, 0])
    else:
        rx = math.atan2(R[2, 1], R[1, 1]); rz = 0.0
    return rx, ry, rz


def obox(c, size, R, mat):
    rx, ry, rz = euler(R)
    return box(c[0], c[1], c[2], size[0], size[1], size[2], mat, rx, ry, rz)


def frame_to(p0, p1):
    """A rotation whose x axis runs from p0 to p1 (y kept as near world up as it can be)."""
    d = np.array(p1, float) - np.array(p0, float)
    L = np.linalg.norm(d)
    x = d / L
    up = np.array([0, 1.0, 0]) if abs(x[1]) < 0.95 else np.array([1.0, 0, 0])
    z = np.cross(x, up); z /= np.linalg.norm(z)
    y = np.cross(z, x)
    return np.column_stack([x, y, z]), L


def beam(p0, p1, w, h, mat, ext=0.0):
    """A bar from p0 to p1, w across (its local y) and h deep (local z)."""
    R, L = frame_to(p0, p1)
    c = (np.array(p0, float) + np.array(p1, float)) / 2
    return obox(c, (L + 2 * ext, w, h), R, mat)


def prism(p0, p1, apo, mat, n=8, step=0.003, spin=0.0):
    """An n-sided bar along p0..p1 (n/2 crossed boxes; each a hair longer, so their end faces are not one plane)."""
    R, L = frame_to(p0, p1)
    w = 2 * apo * math.tan(PI / n)
    out = []
    for k in range(n // 2):
        Lk = L + step * k
        c = np.array(p0, float) + R[:, 0] * Lk / 2
        out.append(obox(c, (Lk, 2 * apo, w), R @ Rx(spin + k * 2 * PI / n), mat))
    return out


def polyz(cx, cy, z0, z1, apo, mat, n=8, step=0.003, spin=0.0):
    w = 2 * apo * math.tan(PI / n)
    sg = 1 if z1 >= z0 else -1
    out = []
    for k in range(n // 2):
        zk = z1 + sg * step * k
        out.append(box(cx, cy, (z0 + zk) / 2, 2 * apo, w, abs(zk - z0), mat, rz=spin + k * 2 * PI / n))
    return out


def polyy(cx, cz, y0, h, apo, mat, n=8, step=0.003, under=False, spin=0.0):
    w = 2 * apo * math.tan(PI / n)
    out = []
    for k in range(n // 2):
        lo = y0 - (step * k if under else 0.0)
        hi = y0 + h + step * k
        out.append(box(cx, (lo + hi) / 2, cz, 2 * apo, hi - lo, w, mat, ry=spin + k * 2 * PI / n))
    return out


def polyx(cy, cz, x0, x1, apo, mat, n=8, step=0.003):
    w = 2 * apo * math.tan(PI / n)
    sg = 1 if x1 >= x0 else -1
    out = []
    for k in range(n // 2):
        xk = x1 + sg * step * k
        out.append(box((x0 + xk) / 2, cy, cz, abs(xk - x0), 2 * apo, w, mat, rx=k * 2 * PI / n))
    return out


def face_x(y):
    return FACE_X0 - (y - FACE_Y0) * FACE_K


def lean_pt(u, y):
    """Right buttress: a point u out from the battered outer face at height y on it."""
    return face_x(y) + u * COSL, y + u * SINL


def lbox(u0, u1, y0, y1, z0, z1, mat):
    """Right buttress: a box lying on the battered face, u0..u1 out from it, y0..y1 up it."""
    x, y = lean_pt((u0 + u1) / 2, (y0 + y1) / 2)
    return box(x, y, (z0 + z1) / 2, u1 - u0, y1 - y0, abs(z1 - z0), mat, rz=LEAN)


# ---------------------------------------------------------------- ring flats
def ct(a):
    """Where the upright (or crown) flat at apothem a meets the chamfer flat at a + DG: t on the upright flat."""
    return (a + DG) * S2 - a


def hc(a):
    """Half the chamfer flat's length at apothem a + DG."""
    return S2 * a - (a + DG)


def flats(a):
    """The five flats above the deck at apothem a (chamfers at a + DG): (th, apothem, t_lo, t_hi, odd)."""
    c, h = ct(a), hc(a)
    return [(0.0, a, -RC, c, 0), (PI / 4, a + DG, -h, h, 1), (PI / 2, a, -c, c, 0), (3 * PI / 4, a + DG, -h, h, 1), (PI, a, -c, RC, 0)]


def band(a0, a1, z0, z1, mat, step=0.004, ks=range(5), trim=0.0):
    """The ring's five flats from apothem a0 to a1 (t taken at a1), z0..z1; chamfer flats a step deeper each way."""
    out = []
    F = flats(a1)
    for k in ks:
        th, _, tl, th_, odd = F[k]
        da = DG if odd else 0.0
        st = step if odd else 0.0
        tl2 = tl + (trim if k != 0 else 0.0)
        th2 = th_ - (trim if k != 4 else 0.0)
        out.append(rad(th, a0 + da, a1 + da, tl2, th2, z0 - (st if z0 < 0 else -st) if False else z0 - st * (1 if z0 <= 0 else -1), z1 + st * (1 if z1 >= 0 else -1), mat))
    return out


def on_flat(k, a, t0, t1, r0, r1, z0, z1, mat, side=1):
    """A box on flat k (0..2 of the right half; side -1 mirrors to the left), radial r0..r1 measured from that flat's
    own apothem line (a is the flat's nominal apothem; chamfers get + DG), t0..t1 along it in the right half's t."""
    th, apo, _, _, odd = flats(a)[k]
    b = rad(th, apo + r0, apo + r1, t0, t1, z0, z1, mat)
    return b if side > 0 else mx(b)


def build():
    root = node()
    fixed = node('frame')
    root['children'].append(fixed)
    B = fixed['boxes']
    kids = fixed['children']
    R = []                 # right-half boxes of the frame, mirrored to the left at the end (nothing here crosses x = 0)

    def both_faces(lst, b):
        lst.append(b); lst.append(mz(b))

    # ============================================================== LINER: 3.5 .. 3.85, full depth, emitter pockets
    # pockets (right half): flat index, t range of the slot (z -0.27..0.27, 0.31 deep from the face)
    PZ = 0.25
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_LIN)[k]
        a0 = A_IN + (DG if odd else 0.0)
        st = 0.004 if odd else 0.0
        # front and back plates, with panel seams every ~1.2
        n_p = max(1, int(round((th_ - tl) / 1.25)))
        cuts = [tl + (th_ - tl) * i / n_p for i in range(n_p + 1)]
        for i in range(n_p):
            ta, tb = cuts[i] + (0.025 if i else 0.0), cuts[i + 1] - (0.025 if i < n_p - 1 else 0.0)
            for sz in (-1, 1):
                B.append(rad(th, a0, a0 + 0.35, ta, tb, sz * PZ, sz * (Z_LIN + st), PLATE))
            if i:
                for sz in (-1, 1):
                    B.append(rad(th, a0 + 0.03, a0 + 0.35, cuts[i] - 0.03, cuts[i] + 0.03, sz * PZ, sz * (Z_LIN - 0.01), DARK))
        # the middle strip, with the pockets left out
        if k <= 2:
            mine = sorted([(p[1], p[2]) for p in POCKET if p[0] == k])
        else:
            mine = sorted([(-p[2], -p[1]) for p in POCKET if p[0] == 4 - k])
        edges = [tl] + [v for p in mine for v in p] + [th_]
        for i in range(0, len(edges), 2):
            if edges[i + 1] - edges[i] > 0.01:
                B.append(rad(th, a0, a0 + 0.35, edges[i], edges[i + 1], -PZ + 0.001 * k, PZ - 0.001 * k, STEEL))
        for (p0, p1) in mine:
            B.append(rad(th, a0 + 0.33, a0 + 0.35, p0, p1, -PZ, PZ, DARK))                     # the pocket's floor
            for e, sg in ((p0, 1), (p1, -1)):                                                     # its two end blocks
                B.append(rad(th, a0 + 0.02, a0 + 0.33, e + (0 if sg > 0 else -0.06), e + (0.06 if sg > 0 else 0), -PZ, PZ, BRASS))
        # the lip at each face: brass edge, the step down to the stator
        for sz in (-1, 1):
            B.append(rad(th, a0, a0 + 0.36, tl, th_, sz * (Z_LIN + st), sz * (Z_LIN + 0.05 + st), GILDED))
            B.append(rad(th, a0 + 0.2, a0 + 0.36, tl, th_, sz * (Z_LIN + 0.05), sz * (Z_LIN + 0.075 + st), STEEL))

    # ============================================================== STATOR: 3.85 .. 4.6, recessed, coils behind grilles
    coil = node('coilglow')
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_STA)[k]
        a0 = A_LIN + (DG if odd else 0.0)
        a1 = A_STA + (DG if odd else 0.0)
        st = 0.004 if odd else 0.0
        B.append(rad(th, a0 - 0.01, a1 + 0.01, tl, th_, -0.86 - st, 0.86 + st, DARK))          # the stator's body
        # coil packs on each face: copper, with glow in the gaps; the side flats stop under the deck line
        lo, hi = (tl + 0.12 if k != 0 else -RC + 0.1), (th_ - 0.12 if k != 4 else RC - 0.1)
        if k == 2:
            lo, hi = tl + 0.1, th_ - 0.1
        n_c = max(1, int((hi - lo) / 0.62))
        pitch = (hi - lo) / n_c
        for sz in (-1, 1):
            for i in range(n_c):
                ta = lo + i * pitch + 0.06
                tb = lo + (i + 1) * pitch - 0.06
                B.append(rad(th, a0 + 0.08, a1 - 0.08, ta, tb, sz * 0.86, sz * (0.99 + st), COIL))
                B.append(rad(th, a0 + 0.14, a1 - 0.14, ta + 0.08, tb - 0.08, sz * 0.99, sz * (1.01 + st), COPPER))  # the pack's band
                coil['boxes'].append(rad(th, a0 + 0.12, a1 - 0.12, tb, tb + 0.12, sz * 0.86, sz * (0.93 + st), GLOW))
            coil['boxes'].append(rad(th, a0 + 0.12, a1 - 0.12, lo - 0.06, lo + 0.06, sz * 0.86, sz * (0.93 + st), GLOW))
            # the grille: bars running along the flat, held in a frame at each edge
            for j, rr in enumerate((0.13, 0.25, 0.37, 0.49, 0.61)):
                B.append(rad(th, a0 + rr - 0.025, a0 + rr + 0.025, tl, th_, sz * (Z_STA - 0.02 + 0.0007 * j), sz * (Z_STA + 0.02 + st), CHROME))
            B.append(rad(th, a0 - 0.01, a0 + 0.06, tl, th_, sz * 0.86, sz * (Z_STA + 0.05 + st), STEEL))
            B.append(rad(th, a1 - 0.06, a1 + 0.01, tl, th_, sz * 0.86, sz * (Z_STA + 0.05 + st), STEEL))
            # a cross strap every two packs, bolted
            for i in range(1, n_c, 2):
                t = lo + i * pitch
                B.append(rad(th, a0 + 0.04, a1 - 0.04, t - 0.035, t + 0.035, sz * (Z_STA + 0.01), sz * (Z_STA + 0.06 + st), STEEL))
                for rr in (0.1, 0.65):
                    B.append(rad(th, a0 + rr - 0.03, a0 + rr + 0.03, t - 0.03, t + 0.03, sz * (Z_STA + 0.06), sz * (Z_STA + 0.085 + st), BRASS))
    kids.append(coil)

    # ============================================================== OUTER RING: cast segments, 4.6 .. 5.5
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_OUT)[k]
        a0 = A_STA + (DG if odd else 0.0)
        a1 = A_OUT + (DG if odd else 0.0)
        st = 0.004 if odd else 0.0
        B.append(rad(th, a0, a1, tl, th_, -(Z_OUT + st), Z_OUT + st, STEEL))
        # the rim: a raised band round the outside with a groove each side
        B.append(rad(th, a1 - 0.01, a1 + 0.06, tl, th_, -(1.32 + st), 1.32 + st, PLATE))
        for sz in (-1, 1):
            # the face: a ledge (4.6..4.93) with a bolt every 0.45, and a gilt line at its inner edge
            n_b = int((th_ - tl) / 0.45)
            for i in range(n_b):
                t = tl + (i + 0.5) * (th_ - tl) / n_b
                if k == 0 and t < -2.9 or k == 4 and t > 2.9:
                    continue
                B.append(rad(th, a0 + 0.2, a0 + 0.27, t - 0.035, t + 0.035, sz * Z_OUT, sz * (Z_OUT + 0.025 + st), BRASS))
            B.append(rad(th, a0 - 0.002, a0 + 0.05, tl, th_, sz * Z_OUT, sz * (Z_OUT + 0.012 + st), GILDED))
    # ribs on the rim, flanges at the segment joints, lifting eyes
    def rim_rib(ang):
        R.append(rad(ang, 5.5, 5.74, -0.04, 0.04, -1.28, 1.28, STEEL) if False else None)
    ribs = [math.radians(a) for a in (-29, -15.5, 12.5, 17.5, 27.5, 31.0, 38.0, 41.0, 49.0, 52.0, 59.0, 62.5)]
    for ang in ribs:
        # the rim's radius along that line (it is a flat): out to 5.5/cos(off), then 0.24 more
        k = 0 if ang < PI / 8 else 1
        th0 = 0.0 if k == 0 else PI / 4
        off = ang - th0
        a1 = A_OUT + (DG if k else 0.0) + 0.06
        t = a1 * math.tan(off)
        R.append(rad(th0, a1, a1 + 0.22, t - 0.04, t + 0.04, -1.24, 1.24, STEEL))
        R.append(rad(th0, a1 + 0.17, a1 + 0.23, t - 0.06, t + 0.06, -1.27, 1.27, PLATE))
    for ang_d in (33.75, 56.25):                                        # joints of the cast segments on the chamfer
        ang = math.radians(ang_d)
        a1 = A_OUT + DG + 0.06
        t = a1 * math.tan(ang - PI / 4)
        for sg in (-1, 1):
            R.append(rad(PI / 4, a1, a1 + 0.3, t + sg * 0.02, t + sg * 0.14, -1.42, 1.42, STEEL))
            for zz in (-1.15, -0.55, 0.0, 0.55, 1.15):
                R.append(rad(PI / 4, a1 + 0.08, a1 + 0.2, t + sg * 0.14, t + sg * 0.19, zz - 0.06, zz + 0.06, BRASS))
        for sz in (-1, 1):                                              # a strap across the joint on each face's ledge
            R.append(rad(PI / 4, A_STA + DG + 0.03, A_STA + DG + 0.32, t - 0.12, t + 0.12, sz * Z_OUT, sz * (Z_OUT + 0.03), STEEL))
            for rr in (0.09, 0.25):
                for sg in (-1, 1):
                    R.append(rad(PI / 4, A_STA + DG + rr - 0.03, A_STA + DG + rr + 0.03, t + sg * 0.07 - 0.03, t + sg * 0.07 + 0.03, sz * (Z_OUT + 0.03), sz * (Z_OUT + 0.05), BRASS))
    # lifting eyes on the chamfer rim, either side of the gearbox
    for t in (-1.0, 1.05):
        a1 = A_OUT + DG + 0.06
        R.append(rad(PI / 4, a1, a1 + 0.12, t - 0.22, t + 0.22, -0.2, 0.2, STEEL))
        R.append(rad(PI / 4, a1 + 0.12, a1 + 0.5, t - 0.2, t - 0.11, -0.07, 0.07, STEEL))
        R.append(rad(PI / 4, a1 + 0.12, a1 + 0.5, t + 0.11, t + 0.2, -0.07, 0.07, STEEL))
        R.append(rad(PI / 4, a1 + 0.42, a1 + 0.52, t - 0.2, t + 0.2, -0.071, 0.071, STEEL))
        R.append(rad(PI / 4, a1 + 0.26, a1 + 0.34, t - 0.25, t + 0.25, -0.05, 0.05, CHROME))   # the pin through it

    # where the ring meets the deck, each side: the foot block, and the trench cover to the buttress
    R.append(bx(A_IN + 0.003, A_OUT + 0.08, 0.0, 0.35, -(Z_OUT + 0.06), Z_OUT + 0.06, STEEL))
    R.append(bx(A_IN + 0.02, A_OUT + 0.1, 0.35, 0.42, -(Z_OUT + 0.08), Z_OUT + 0.08, GILDED))

    # ============================================================== INDEX RING (one node; origin on the axis)
    idx = node('index', pos=(0, RC, 0))
    IB = idx['boxes']
    for j in range(IDX_N):
        a = j * 2 * PI / IDX_N
        st = 0.003 if j % 2 else 0.0
        L1 = 2 * IDX_ROOT * math.tan(PI / IDX_N)
        L2 = 2 * 5.17 * math.tan(PI / IDX_N)
        for sz in (-1, 1):
            IB.append(rad(a, 5.17, IDX_ROOT, -L1 / 2, L1 / 2, sz * (IDX_Z0 + 0.002), sz * (IDX_Z1 + st), DIAL, oy=0))
            IB.append(rad(a, IDX_IN, 5.19, -L2 / 2, L2 / 2, sz * (IDX_Z0 + 0.001 - st * 0.3), sz * (IDX_Z1 - 0.02 + st), SLATE, oy=0))
            IB.append(rad(a + PI / IDX_N, 5.04, 5.11, -0.035, 0.035, sz * (IDX_Z1 - 0.02), sz * (IDX_Z1 + 0.012), BRASS, oy=0))
            if j % 6 == 0:                                              # a long tick every 45 degrees on the dial
                IB.append(rad(a, 5.21, 5.4, -0.02, 0.02, sz * IDX_Z1, sz * (IDX_Z1 + 0.01 + st), GILDED, oy=0))
    for j in range(TEETH):
        a = j * 2 * PI / TEETH
        st = 0.002 if j % 2 else 0.0
        for sz in (-1, 1):
            IB.append(rad(a, IDX_ROOT - 0.02, IDX_OUT, -0.08, 0.08, sz * (IDX_Z0 + 0.01 + st), sz * (IDX_Z1 - 0.01 - st), STEEL, oy=0))
    for sz in (-1, 1):                                                  # the gold mark and its pip
        IB.append(rad(MARK, 5.19, 5.4, -0.3, 0.3, sz * (IDX_Z1 - 0.01), sz * (IDX_Z1 + 0.018), WEAVE, oy=0))
        IB.append(rad(MARK, 5.25, 5.34, -0.07, 0.07, sz * IDX_Z1, sz * (IDX_Z1 + 0.04), BRASS, oy=0))
    kids.append(idx)

    # roller trucks on each face's ledge: two rollers on the index ring's inner edge, a strap over its face
    for ang in (0.0, PI / 4, PI / 2, 3 * PI / 4, PI, math.radians(-30), math.radians(210)):
        tgt = B if abs(math.cos(ang)) < 1e-6 else R
        if ang > PI / 2 + 0.01:
            continue                                                    # built on the right and mirrored
        for sz in (-1, 1):
            if abs(ang - PI / 2) < 1e-6:
                tgt = B
                sides = (0,)
            else:
                tgt = R
                sides = (0,)
            tgt.append(rad(ang, 4.62, 4.93, -0.36, 0.36, sz * (Z_OUT - 0.01), sz * (Z_OUT + 0.06), STEEL))
            for tt in (-0.21, 0.21):
                x, y = pol(ang, 4.82, tt)
                tgt.extend(polyz(x, y, sz * (Z_OUT + 0.06), sz * (IDX_Z1 - 0.02), 0.115, CHROME, spin=0.2))
                tgt.extend(polyz(x, y, sz * (IDX_Z1 - 0.02), sz * (IDX_Z1 + 0.06), 0.06, BRASS))
            tgt.append(rad(ang, 4.66, 5.12, -0.12, 0.12, sz * (IDX_Z1 + 0.012), sz * (IDX_Z1 + 0.07), STEEL))
            tgt.append(rad(ang, 4.62, 4.75, -0.12, 0.12, sz * (Z_OUT + 0.06), sz * (IDX_Z1 + 0.07), STEEL))
            tgt.append(rad(ang, 4.98, 5.07, -0.05, 0.05, sz * (IDX_Z1 + 0.07), sz * (IDX_Z1 + 0.09), BRASS))

    # ============================================================== GEARBOXES and the four PINIONS (upper chamfers)
    pin_nodes = []
    for gi, ga in enumerate(GEAR_A[:1]):                                # right one built here, mirrored below
        T = R
        a1 = A_OUT + DG
        T.append(rad(ga, a1 - 0.05, 6.95, -0.5, 0.5, -1.38, 1.38, CANISTER))                    # the gearbox
        T.append(rad(ga, a1 - 0.05, 6.98, -0.56, 0.56, -1.05, 1.05, STEEL))
        T.append(rad(ga, 6.95, 7.08, -0.4, 0.4, -1.2, 1.2, PLATE))                             # its lid
        T.append(rad(ga, 7.08, 7.12, -0.3, 0.3, -0.9, 0.9, GILDED))
        for tt in (-0.53, 0.53):                                        # flanges down its sides, bolted
            T.append(rad(ga, a1 + 0.05, 6.9, tt - 0.04, tt + 0.04, -1.42, 1.42, STEEL))
            for rr in (5.85, 6.25, 6.65):
                for zz in (-1.1, 0.0, 1.1):
                    T.append(rad(ga, rr - 0.04, rr + 0.04, tt + (0.04 if tt > 0 else -0.08), tt + (0.08 if tt > 0 else -0.04), zz - 0.04, zz + 0.04, BRASS))
        # the motor on top: a ribbed drum lying along z, fed from the buttress
        mx_, my_ = pol(ga, 7.35, 0)
        T.extend(polyz(mx_, my_, -0.85, 0.85, 0.27, CANISTER, n=12))
        for zz in (-0.6, -0.3, 0.0, 0.3, 0.6):
            T.extend(polyz(mx_, my_, zz - 0.03, zz + 0.03, 0.3, STEEL, n=12))
        for sz in (-1, 1):
            T.extend(polyz(mx_, my_, sz * 0.85, sz * 0.95, 0.22, STEEL, n=12))
        T.append(rad(ga, 7.05, 7.12, -0.25, 0.25, -0.55, 0.55, STEEL))                         # its feet
        # the pinion shaft bosses on each face
        px, py = pol(ga, PIN_C, 0)
        for sz in (-1, 1):
            T.extend(polyz(px, py, sz * 1.38, sz * (IDX_Z0 - 0.01), 0.3, STEEL))
    for gi, ga in enumerate(GEAR_A):
        px, py = pol(ga, PIN_C, 0)
        for fi, sz in enumerate((1, -1)):
            k = [0, 1, 2, 3][fi * 2 + gi]                               # pinion_0 front right, 1 front left, 2 back right, 3 back left
            pn = node('pinion_%d' % k, pos=(px, py, sz * (IDX_Z0 + IDX_Z1) / 2))
            P = pn['boxes']
            zh = (IDX_Z1 - IDX_Z0) / 2
            P.extend(polyz(0, 0, -zh, zh, PIN_R - 0.1, STEEL, n=16))
            P.extend(polyz(0, 0, -zh - 0.02 * sz, zh + 0.06 * sz if sz > 0 else -zh - 0.06, 0.42, PLATE, n=12) if False else [])
            face = zh * sz
            P.extend(polyz(0, 0, face, face + sz * 0.05, 0.5, PLATE, n=12))
            P.extend(polyz(0, 0, face + sz * 0.05, face + sz * 0.16, 0.2, CHROME, n=8))
            contact = ga + PI                                           # the side that faces the ring: a gap there
            for j in range(16):
                a = contact + (j + 0.5) * 2 * PI / 16
                P.append(rad(a, PIN_R - 0.12, PIN_R + 0.09, -0.08, 0.08, -zh + 0.01, zh - 0.01, BRASS, oy=0))
            for j in range(6):                                          # bolt circle and lightening holes (dark)
                a = j * PI / 3
                c, s = math.cos(a), math.sin(a)
                P.append(box(0.36 * c, 0.36 * s, face + sz * 0.065, 0.07, 0.07, 0.03, BRASS, rz=a))
                P.append(box(0.66 * c, 0.66 * s, face + sz * 0.004, 0.16, 0.1, 0.01, DARK, rz=a + PI / 6) if False else
                         box(0.66 * math.cos(a + PI / 6), 0.66 * math.sin(a + PI / 6), face + sz * 0.006, 0.17, 0.11, 0.012, DARK, rz=a + PI / 6))
            P.append(box(0.0, 0.0, face + sz * 0.17, 0.12, 0.3, 0.02, RED))                     # a mark that shows it turning
            pin_nodes.append((k, pn))
    for k, pn in sorted(pin_nodes, key=lambda q: q[0]):
        kids.append(pn)

    # ============================================================== LOCK SHOES and their PINS
    for k, th in enumerate(SHOE_A):
        right = math.cos(th) > 0
        lst = []
        # fixed: the boss on the corner, the ram housing on each face, gaiters, the pin housing
        lst.append(rad(th, 5.72, 6.86, -0.38, 0.38, -1.4, 1.4, STEEL))
        lst.append(rad(th, 6.7, 6.9, -0.32, 0.32, -1.2, 1.2, GILDED))
        lst.append(rad(th, 6.86, 6.93, -0.22, 0.22, -0.9, 0.9, STEEL))
        for sz in (-1, 1):
            lst.append(rad(th, 6.3, 6.86, -0.3, 0.3, sz * 1.4, sz * 1.9, STEEL))                 # ram housing
            lst.append(rad(th, 6.32, 6.84, -0.32, 0.32, sz * 1.55, sz * 1.62, PLATE))            # its band
            lst.append(rad(th, 6.84, 6.9, -0.18, 0.18, sz * 1.5, sz * 1.82, CHROME))             # the cylinder's end cap
            lst.append(rad(th, 6.22, 6.31, -0.2, 0.2, sz * 1.52, sz * 1.78, RUBBER))             # gaiter
            for tt in (-0.24, 0.24):
                for zz in (1.47, 1.83):
                    lst.append(rad(th, 6.78, 6.86, tt - 0.035, tt + 0.035, sz * zz - 0.035, sz * zz + 0.035, BRASS) if False else
                               rad(th, 6.86, 6.885, tt - 0.035, tt + 0.035, sz * zz - 0.035, sz * zz + 0.035, BRASS))
            # pin housing on the side of the ram housing that is up (local +t for these frames)
            ups = 1.0
            lst.append(rad(th, 6.42, 6.68, 0.3 * ups, 0.62 * ups, sz * 1.5, sz * 1.8, STEEL) if ups > 0 else None)
            lst.append(rad(th, 6.44, 6.66, 0.62, 0.66, sz * 1.52, sz * 1.78, GILDED))
        lst = [b for b in lst if b]
        if k in (3, 4, 5):
            pass
        B.extend(lst)
        sh = node('shoe_%d' % k, pos=(SHOE_R * math.cos(th), RC + SHOE_R * math.sin(th), 0), rot=(0, 0, th))
        ins = node('inset_%d' % k)
        g = SHOE_GAP
        for sz in (-1, 1):
            zc = sz * (IDX_Z0 + IDX_Z1) / 2
            dz = (IDX_Z1 - IDX_Z0) - 0.04
            sh['boxes'] += [box(g + 0.06, 0, zc, 0.12, 0.5, dz, COPPER),                       # the toothed nose
                            box(g + 0.03, -0.18, zc, 0.06, 0.1, dz - 0.02, COPPER), box(g + 0.03, 0.0, zc, 0.06, 0.1, dz - 0.02, COPPER),
                            box(g + 0.03, 0.18, zc, 0.06, 0.1, dz - 0.02, COPPER),
                            box(g + 0.24, 0, zc, 0.24, 0.62, dz + 0.04, BRASS),                 # the wedge pad
                            box(g + 0.24, 0, zc + sz * (dz / 2 + 0.03), 0.2, 0.5, 0.02, STEEL),
                            box(g + 0.5, 0, zc, 0.36, 0.16, 0.16, CHROME),                      # the ram
                            box(g + 0.36, 0.0, zc, 0.06, 0.5, dz + 0.06, STEEL),                # the pin plate
                            box(g + 0.53, 0.0, zc, 0.12, 0.2, 0.2, STEEL)]                      # the pin socket (where the pin goes)
            ins['boxes'].append(box(g + 0.24, 0, zc + sz * (dz / 2 + 0.045), 0.08, 0.36, 0.012, GLOW))
        sh['children'].append(ins)
        kids.append(sh)
        # the pin: stands over the socket in the seated position, dy -PIN_DROP drops it through
        if right:
            prot = (0, 0, th)
            pp = pol(th, SHOE_R + 0.53, 0)
        else:
            th_m = PI - th                                              # the right-hand twin's angle
            prot = (0, PI, th_m)
            pp = pol(th, SHOE_R + 0.53, 0)
        pn = node('pin_%d' % k, pos=(pp[0], pp[1], 0), rot=prot)
        for sz in (-1, 1):
            zc = sz * 1.65
            pn['boxes'] += [box(0, 0.47, zc, 0.09, 0.42, 0.09, CHROME), box(0, 0.7, zc, 0.15, 0.06, 0.15, RED),
                            box(0, 0.74, zc, 0.06, 0.04, 0.06, BRASS)]
        kids.append(pn)

    # ============================================================== YOKES: a cheek over each face at the ring's widest
    for sz in (-1, 1):
        R.append(bx(A_OUT - 0.02, PIER_IN + 0.06, 2.55, 4.45, -1.43, 1.43, STEEL)) if sz > 0 else None
        R.append(bx(A_STA + 0.03, 6.25, 2.5, 4.5, sz * 1.86, sz * 2.28, STEEL))                   # the cheek
        R.append(bx(A_STA + 0.08, 6.2, 2.56, 4.44, sz * 2.28, sz * 2.33, PLATE))
        R.append(bx(A_STA + 0.03, 4.9, 2.6, 4.4, sz * Z_OUT, sz * 1.86, STEEL))                   # its foot on the ledge
        R.append(bx(5.7, 6.2, 2.62, 4.38, sz * 1.43, sz * 1.86, STEEL))                          # and on the yoke block
        for (y0, y1) in ((2.38, 2.5), (4.5, 4.62)):
            R.append(bx(A_STA + 0.1, 6.15, y0, y1, sz * 1.88, sz * 2.25, COIL))                  # the copper bands top and bottom
        R.extend(polyz(5.27, RC, sz * 2.33, sz * 2.47, 0.45, CHROME, n=12))                     # the trunnion
        R.extend(polyz(5.27, RC, sz * 2.47, sz * 2.55, 0.22, BRASS, n=8))
        for a in range(6):
            c, s = math.cos(a * PI / 3 + 0.3), math.sin(a * PI / 3 + 0.3)
            R.append(box(5.27 + 0.34 * c, RC + 0.34 * s, sz * 2.485, 0.07, 0.07, 0.04, BRASS))
        for (dx_, dy_) in ((-0.55, -0.78), (0.75, -0.78), (-0.55, 0.78), (0.75, 0.78)):
            R.append(bx(5.27 + dx_ - 0.06, 5.27 + dx_ + 0.06, RC + dy_ - 0.06, RC + dy_ + 0.06, sz * 2.33, sz * 2.36, BRASS))

    # ============================================================== CROWN HOUSING and its pointer (on x = 0: into B)
    B.append(bx(-1.45, 1.45, 9.0, 9.32, -1.42, 1.42, STEEL))                                     # between the index rings
    B.append(bx(-1.6, 1.6, 9.32, TOP_HOOD, -1.75, 1.75, SLATE))                                   # the hood
    B.append(bx(-1.66, 1.66, 9.32, 9.42, -1.81, 1.81, STEEL))                                     # its sill band
    B.append(bx(-1.64, 1.64, 10.28, 10.36, -1.79, 1.79, GILDED))
    B.append(bx(-1.72, 1.72, TOP_HOOD, TOP_HOOD + 0.14, -1.87, 1.87, STEEL))                      # cornice
    B.append(bx(-1.62, 1.62, TOP_HOOD + 0.14, TOP_HOOD + 0.22, -1.77, 1.77, PLATE))
    B.append(bx(-0.95, 0.95, TOP_HOOD + 0.22, TOP_HOOD + 0.52, -0.72, 0.72, CANISTER))            # roof vent
    B.append(bx(-1.0, 1.0, TOP_HOOD + 0.52, TOP_HOOD + 0.56, -0.77, 0.77, GRATE))
    for sx in (-1, 1):
        for sz in (-1, 1):
            B.append(bx(sx * 0.82, sx * 0.97, TOP_HOOD + 0.22, TOP_HOOD + 0.5, sz * 0.6, sz * 0.75, STEEL))
        # lifting eyes on the roof
        B.append(bx(sx * 1.2, sx * 1.42, TOP_HOOD + 0.22, TOP_HOOD + 0.3, -0.25, 0.25, STEEL))
        B.append(bx(sx * 1.25, sx * 1.37, TOP_HOOD + 0.3, TOP_HOOD + 0.62, -0.22, -0.12, STEEL))
        B.append(bx(sx * 1.25, sx * 1.37, TOP_HOOD + 0.3, TOP_HOOD + 0.62, 0.12, 0.22, STEEL))
        B.append(bx(sx * 1.25, sx * 1.37, TOP_HOOD + 0.62, TOP_HOOD + 0.7, -0.22, 0.22, STEEL))
        # the shoulders, with grilles, and the louvres on the hood's sides
        B.append(bx(sx * 1.6, sx * 2.05, 9.0, 10.15, -1.15, 1.15, STEEL))
        B.append(bx(sx * 1.6, sx * 2.08, 10.15, 10.22, -1.2, 1.2, GILDED))
        B.append(bx(sx * 2.05, sx * 2.07, 9.2, 9.95, -0.9, 0.9, GRATE))
        for j in range(5):
            y = 10.45 + j * 0.075
            B.append(box(sx * 1.63, y, 0, 0.06, 0.05, 2.6, STEEL, rz=sx * 0.5))
    for sz in (-1, 1):
        B.append(bx(-1.5, 1.5, 9.44, 9.66, sz * 1.75, sz * 1.77, DIAL))                           # bearing scale over the ring
        B.append(bx(-1.2, -0.3, 9.75, 10.2, sz * 1.75, sz * 1.79, PLATE))                         # access door, hinges, handle
        for yy in (9.82, 10.13):
            B.append(bx(-1.27, -1.19, yy - 0.04, yy + 0.04, sz * 1.75, sz * 1.81, BRASS))
        B.append(bx(-0.42, -0.36, 9.9, 10.05, sz * 1.79, sz * 1.82, CHROME))
        B.append(bx(0.2, 1.2, 9.82, 10.13, sz * 1.75, sz * 1.79, BRASS))                          # maker's plate
        B.append(bx(-1.3, 1.3, 10.5, 10.62, sz * 1.75, sz * 1.765, CARDS))
        B.append(bx(-0.08, 0.08, 9.15, 9.44, sz * 1.62, sz * 1.86, WEAVE))                        # the pointer
        B.append(bx(-0.15, 0.15, 9.38, 9.47, sz * 1.76, sz * 1.9, BRASS))
    B.extend(polyy(0.0, -0.45, TOP_HOOD + 0.56, 0.08, 0.16, STEEL))
    B.extend(polyy(0.0, -0.45, TOP_HOOD + 0.64, 0.22, 0.12, GLASS))
    B.extend(polyy(0.0, -0.45, TOP_HOOD + 0.86, 0.05, 0.15, STEEL))
    for sx in (-1, 1):
        for zz in (-1.3, -0.95, 0.95, 1.3):
            B.extend(polyy(sx * 0.55, zz, TOP_HOOD + 0.22, 0.09, 0.06, BRASS))
            B.extend(polyy(sx * 0.55, zz, TOP_HOOD + 0.31, 0.05, 0.035, COPPER))
    s7 = node('strip_7', boxes=[bx(-1.45, 1.45, 10.68, 10.76, sz * 1.75, sz * 1.768, GLOW) for sz in (-1, 1)])

    # conduits from the crown's shoulders down the chamfer rim to the gearbox (right half; mirrored)
    for zz in (-0.62, 0.62):
        R.append(bx(2.05, 2.5, 9.55, 9.7, zz - 0.08, zz + 0.08, COPPER))
        p0, p1 = (2.42, 9.62, zz), (3.25, 8.82, zz)
        R.append(beam(p0, p1, 0.15, 0.15, COPPER))
        R.append(beam((3.2, 8.86, zz), (3.6, 8.63, zz), 0.2, 0.2, STEEL))

    # ============================================================== BUTTRESSES (right one; mirrored)
    strips = [node('strip_%d' % i) for i in range(7)] + [s7]
    dump_r = node('dump_r')
    fx0 = face_x(0.4)
    # foot
    R.append(bx(5.95, 7.5, 0.0, 0.36, -2.5, 2.5, STEEL))
    R.append(bx(5.98, 7.47, 0.36, 0.42, -2.47, 2.47, GILDED))
    for (x, z) in ((6.15, 2.3), (7.3, 2.3), (6.15, -2.3), (7.3, -2.3), (6.72, 2.32), (6.72, -2.32)):
        R.extend(polyy(x, z, 0.36, 0.1, 0.07, CHROME))
    # the core: an inner wall (the ring's backing) and the body, its outer face battered
    R.append(bx(PIER_IN, 6.62, 0.42, PIER_TOP, -1.95, 1.95, SLATE))
    R.append(lbox(-0.62, -0.32, 0.42, PIER_TOP, -1.95, 1.95, SLATE))
    R.append(bx(6.6, 6.85, 0.42, PIER_TOP, -1.95, 1.95, DARK))
    for y in (1.6, 2.8, 4.6, 6.0):                                      # panel seams on the inner wall's faces
        for sz in (-1, 1):
            R.append(bx(PIER_IN + 0.04, 6.6, y - 0.03, y + 0.03, sz * 1.95, sz * 1.97, DARK))
    # notches in the inner wall for shoes 0 and 1 are left by the wall's line (shoe housings stop at x 6.46): a cap over each
    # columns: inner (upright) and outer (battered), front and back, as H sections
    for sz in (-1, 1):
        zc = sz * 2.25
        R.append(bx(PIER_IN, 6.5, 0.42, PIER_TOP + 0.1, zc - 0.05, zc + 0.05, STEEL))              # web
        R.append(bx(PIER_IN, 6.5, 0.42, PIER_TOP + 0.1, zc + sz * 0.15, zc + sz * 0.21, STEEL))    # outer flange
        R.append(bx(PIER_IN, 6.5, 0.42, PIER_TOP + 0.1, zc - sz * 0.21, zc - sz * 0.15, STEEL))    # inner flange
        R.append(bx(6.3, 6.35, 0.42, PIER_TOP + 0.1, zc - sz * 0.15, zc + sz * 0.15, PLATE))
        R.append(lbox(-0.36, 0.0, 0.42, PIER_TOP + 0.1, zc - 0.05, zc + 0.05, STEEL))
        R.append(lbox(-0.36, 0.0, 0.42, PIER_TOP + 0.1, zc + sz * 0.15 - 0.03 * sz, zc + sz * 0.21, STEEL))
        R.append(lbox(-0.36, 0.0, 0.42, PIER_TOP + 0.1, zc - sz * 0.21, zc - sz * 0.15 + 0.03 * sz, STEEL))
        R.append(lbox(-0.21, -0.15, 0.42, PIER_TOP + 0.1, zc - sz * 0.15, zc + sz * 0.15, PLATE))
        for y in (0.9, 2.0, 3.1, 4.2, 5.3, 6.4, 7.4):                                             # rivet lines
            R.append(bx(6.22, 6.43, y - 0.03, y + 0.03, zc + sz * 0.21, zc + sz * 0.23, BRASS))
        # girders across the face and the X-braces in the bays (the lowest bay holds the pump)
        gys = (2.55, 4.55, 6.35, PIER_TOP - 0.1)
        for gy in gys:
            xo = face_x(gy) - 0.18
            R.append(bx(6.5, xo, gy - 0.11, gy + 0.11, zc - 0.09, zc + 0.09, STEEL))
            R.append(bx(6.5, xo, gy - 0.13, gy + 0.13, zc + sz * 0.09, zc + sz * 0.12, PLATE))
        for (ya, yb) in ((2.66, 4.44), (4.66, 6.24), (6.46, PIER_TOP - 0.21)):
            xa, xb = 6.5, face_x(yb) - 0.36
            xc = face_x(ya) - 0.36
            R.append(beam((xa, ya, zc), (xb, yb, zc), 0.1, 0.08, STEEL))
            R.append(beam((xa, yb, zc + sz * 0.05), (xc, ya, zc + sz * 0.05), 0.1, 0.06, STEEL))
            R.append(bx((xa + xb) / 2 - 0.08, (xa + xb) / 2 + 0.08, (ya + yb) / 2 - 0.08, (ya + yb) / 2 + 0.08, zc + sz * 0.06, zc + sz * 0.1, BRASS))
            for (gx, gy2) in ((xa + 0.08, ya + 0.08), (xb - 0.02, yb - 0.08), (xa + 0.08, yb - 0.08), (xc - 0.02, ya + 0.08)):
                R.append(bx(gx - 0.1, gx + 0.1, gy2 - 0.1, gy2 + 0.1, zc - sz * 0.03, zc + sz * 0.035, PLATE))   # gussets
        # the face panel behind the truss, set back
        R.append(bx(PIER_IN + 0.3, face_x(4.0) - 0.4, 0.42, PIER_TOP, sz * 1.95, sz * 2.02, PLATE) if False else None)
    R[:] = [b for b in R if b]
    # front and back faces: dark vent panels in the bays behind the braces, a cable tray up the inner column
    for sz in (-1, 1):
        for (ya, yb) in ((2.68, 4.42), (4.68, 6.22), (6.48, PIER_TOP - 0.23)):
            R.append(bx(6.52, face_x(yb) - 0.4, ya, yb, sz * 1.95, sz * 1.985, DARK))
            R.append(bx(6.52, face_x(yb) - 0.4, ya - 0.03, ya, sz * 1.95, sz * 2.0, GILDED))
        zt = sz * 2.52
        R.append(bx(6.47, 6.63, 0.42, PIER_TOP, zt - 0.06, zt + 0.06, STEEL))               # the tray's back
        for xx in (6.5, 6.55, 6.6):
            R.append(bx(xx - 0.018, xx + 0.018, 0.42, PIER_TOP + 0.05, zt + sz * 0.02, zt + sz * 0.06, COPPER))
        y = 0.75
        while y < PIER_TOP - 0.2:
            R.append(bx(6.46, 6.64, y - 0.035, y + 0.035, zt - 0.065, zt + sz * 0.085, STEEL)) if sz > 0 else \
                R.append(bx(6.46, 6.64, y - 0.035, y + 0.035, zt - sz * 0.065 if False else zt - 0.085, zt + 0.065, STEEL))
            y += 0.55
        # rivets along the girders
        for gy in (2.55, 4.55, 6.35):
            xo = face_x(gy) - 0.18
            n_r = int((xo - 6.55) / 0.14)
            for i in range(n_r):
                x = 6.6 + i * 0.14
                R.append(bx(x - 0.02, x + 0.02, gy - 0.02, gy + 0.02, sz * 2.37, sz * 2.385, BRASS))
    # girders along the outer face (under and over the vane bank) and the outer face's frame
    for gy in (0.6, REC_Y[0] - 0.08, REC_Y[1] + 0.06, 6.12, PIER_TOP - 0.1):
        R.append(lbox(-0.18, 0.02, gy - 0.1, gy + 0.1, -2.1, 2.1, STEEL))
    for (zs, ze) in ((-2.05, LADDER_Z[0] - 0.02), (REC_Z[1] + 0.02, 2.05)):
        for (ya, yb) in ((0.7, REC_Y[0] - 0.18),):
            R.append(lbox(-0.12, -0.02, ya, yb, zs, ze, PLATE))
    # cross-braces on the outer face beside the vane bank and under it
    yb0, yb1 = 0.7, REC_Y[0] - 0.18
    xa_, ya_ = lean_pt(-0.06, yb0); xb_, yb_ = lean_pt(-0.06, yb1)
    R.append(beam((xa_, ya_, LADDER_Z[1] + 0.05), (xb_, yb_, REC_Z[1] - 0.05), 0.09, 0.07, STEEL))
    R.append(beam((xb_ + 0.01, yb_, LADDER_Z[1] + 0.05), (xa_ + 0.01, ya_, REC_Z[1] - 0.05), 0.09, 0.07, STEEL))
    # the vane bank, its recess, the bar's rails, wear streaks
    R.append(lbox(-0.32, -0.29, REC_Y[0], REC_Y[1], REC_Z[0], REC_Z[1], DARK))
    for (y0, y1) in ((REC_Y[0] - 0.02, REC_Y[0] + 0.05), (REC_Y[1] - 0.05, REC_Y[1] + 0.02)):
        R.append(lbox(-0.29, 0.03, y0, y1, REC_Z[0], REC_Z[1], STEEL))
    for zz in (REC_Z[0] - 0.04, REC_Z[1] + 0.04):
        R.append(lbox(-0.31, 0.04, REC_Y[0] - 0.02, REC_Y[1] + 0.02, zz - 0.04, zz + 0.04, STEEL))
    R.append(lbox(-0.29, 0.07, 5.2, 5.3, -0.2, REC_Z[1], CHROME))                               # the bar's upper rail
    R.append(lbox(-0.29, 0.07, 1.8, 1.9, -0.2, REC_Z[1], CHROME))                               # and lower rail
    for (z, y0) in ((-0.85, 1.25), (-0.3, 1.1), (0.35, 1.32), (0.9, 1.18), (1.5, 1.27)):
        R.append(lbox(0.02, 0.031, y0, REC_Y[0] - 0.19, z - 0.05, z + 0.05, RUBBER))
    # the dump bar over the bank: a block with fins, the glow between them
    yb = 5.45
    R.append(lbox(-0.05, 0.14, yb, yb + 0.55, REC_Z[0], REC_Z[1], STEEL))
    for j in range(9):
        z = REC_Z[0] + 0.12 + j * (REC_Z[1] - REC_Z[0] - 0.24) / 8
        R.append(lbox(0.14, 0.3, yb - 0.03, yb + 0.58, z - 0.04, z + 0.04, PLATE))
    dump_r['boxes'].append(lbox(0.14, 0.165, yb + 0.06, yb + 0.49, REC_Z[0] + 0.05, REC_Z[1] - 0.05, AMBER))
    # the two fans' cowls on the outer face, above the dump bar
    fan_nodes = []
    for fi, (fy, fz) in enumerate(FAN_YZ):
        cx, cy = lean_pt(0.08, fy)
        R.append(lbox(-0.05, 0.2, fy - 0.62, fy + 0.62, fz - 0.62, fz + 0.62, STEEL))
        R.append(lbox(0.2, 0.24, fy - 0.6, fy + 0.6, fz - 0.6, fz - 0.5, PLATE))
        R.append(lbox(0.2, 0.24, fy - 0.6, fy + 0.6, fz + 0.5, fz + 0.6, PLATE))
        R.append(lbox(0.2, 0.24, fy - 0.6, fy - 0.5, fz - 0.5, fz + 0.5, PLATE))
        R.append(lbox(0.2, 0.24, fy + 0.5, fy + 0.6, fz - 0.5, fz + 0.5, PLATE))
        # the shroud: a 12-sided ring standing out of the cowl
        sx_, sy_ = lean_pt(0.2, fy)
        for j in range(12):
            a = j * PI / 6
            c, s = math.cos(a), math.sin(a)
            # in the face's own frame: across (z) and up the face
            ux, uy = -SINL, COSL                                        # up the face
            pc = (sx_ + COSL * 0.07 + ux * 0.49 * s, sy_ + SINL * 0.07 + uy * 0.49 * s, fz + 0.49 * c)
            Rm = Rz(LEAN) @ Rx(-a + PI / 2)
            R.append(obox(pc, (0.18 + 0.002 * (j % 2), 0.06, 0.27), Rm, STEEL))
        # guard: two bars across in front of the blades, a boss in the middle
        gx, gy = lean_pt(0.36, fy)
        R.append(obox((gx, gy, fz), (0.03, 0.98, 0.04), Rz(LEAN), CHROME))
        R.append(obox((gx + 0.005, gy, fz), (0.03, 0.04, 0.98), Rz(LEAN), CHROME))
        R.append(obox((gx - 0.005, gy, fz), (0.05, 0.14, 0.14), Rz(LEAN), CHROME))
        # behind the blades: the motor
        mx2, my2 = lean_pt(0.15, fy)
        R.append(obox((mx2, my2, fz), (0.12, 0.26, 0.26), Rz(LEAN), DARK))
        # the fan itself (axis along the face's normal: rot y +90 deg, then the lean)
        fx_, fy_ = lean_pt(0.26, fy)
        fan_nodes.append(((fx_, fy_, fz), fi))
    # the ladder up the outer face (z LADDER_Z) to the walkway, and grab rails above it; a cage round its upper part
    for zr in LADDER_Z:
        p0 = lean_pt(0.05, 0.42); p1 = lean_pt(0.05, WALK_Y + 0.9)
        R.append(beam((p0[0], p0[1], zr), (p1[0], p1[1], zr), 0.07, 0.05, STEEL))
    y = 0.75
    while y < WALK_Y - 0.05:
        p = lean_pt(0.05, y)
        R.append(box(p[0], p[1], sum(LADDER_Z) / 2, 0.04, 0.04, abs(LADDER_Z[1] - LADDER_Z[0]) - 0.05, CHROME, rz=LEAN))
        y += 0.3
    zc = sum(LADDER_Z) / 2
    for y in (5.6, 6.5, 7.4):                                           # hoops of the cage
        p = lean_pt(0.3, y)
        R.append(box(p[0], p[1], zc, 0.04, 0.04, 0.66, STEEL, rz=LEAN))
        for zr in (zc - 0.33, zc + 0.33):
            q = lean_pt(0.175, y)
            R.append(box(q[0], q[1], zr, 0.25, 0.04, 0.04, STEEL, rz=LEAN))
    for zr in (zc - 0.33, zc + 0.33):
        p0 = lean_pt(0.3, 5.6); p1 = lean_pt(0.3, 7.4)
        R.append(beam((p0[0], p0[1], zr), (p1[0], p1[1], zr), 0.035, 0.035, STEEL))
    # the cap and the walkway on top: grating, toe boards, handrails (a gap where the ladder comes up)
    R.append(bx(6.0, face_x(PIER_TOP) + 0.05, PIER_TOP, PIER_TOP + 0.08, -2.45, 2.45, STEEL))
    R.append(bx(6.02, face_x(PIER_TOP) + 0.2, PIER_TOP + 0.08, WALK_Y, -2.5, 2.5, GRATE))
    xo = face_x(PIER_TOP) + 0.2
    for (x0, x1, z0, z1) in ((6.02, xo, 2.44, 2.5), (6.02, xo, -2.5, -2.44), (xo - 0.06, xo, -2.44, LADDER_Z[0] - 0.05),
                             (xo - 0.06, xo, LADDER_Z[1] + 0.05, 2.44), (6.02, 6.08, -2.44, 2.44)):
        R.append(bx(x0, x1, WALK_Y, WALK_Y + 0.12, z0, z1, STEEL))
    posts = [(6.05, 2.47), (6.05, 0.8), (6.05, -0.8), (6.05, -2.47), (xo - 0.03, 2.47), (xo - 0.03, 0.4), (xo - 0.03, LADDER_Z[1] + 0.08),
             (xo - 0.03, LADDER_Z[0] - 0.08), (xo - 0.03, -2.47), ((6.05 + xo) / 2, 2.47), ((6.05 + xo) / 2, -2.47)]
    for (x, z) in posts:
        R.append(bx(x - 0.03, x + 0.03, WALK_Y + 0.12, WALK_Y + 1.0, z - 0.03, z + 0.03, GILDED))
    for (yy, w) in ((WALK_Y + 0.98, 0.05), (WALK_Y + 0.55, 0.035)):
        for (x0, x1, z0, z1) in ((6.02, xo, 2.44, 2.5), (6.02, xo, -2.5, -2.44), (xo - 0.06, xo, -2.44, LADDER_Z[0] - 0.05),
                                 (xo - 0.06, xo, LADDER_Z[1] + 0.05, 2.44), (6.02, 6.08, -2.44, 2.44)):
            R.append(bx(x0, x1, yy - w / 2, yy + w / 2, z0 + (0.004 if z0 < 0 else 0), z1 - (0.004 if z1 > 0 else 0), GILDED))
    # junction box on the walkway and the feed to the gearbox's motor
    R.append(bx(6.15, 6.6, WALK_Y, WALK_Y + 0.6, -0.35, 0.35, CANISTER))
    R.append(bx(6.12, 6.63, WALK_Y + 0.6, WALK_Y + 0.66, -0.38, 0.38, STEEL))
    R.append(bx(6.6, 6.62, WALK_Y + 0.15, WALK_Y + 0.45, -0.2, 0.2, HAZARD))
    gm = pol(PI / 4, 7.35, 0)
    for zz in (-0.2, 0.2):
        R.append(beam((6.15, WALK_Y + 0.3, zz), (gm[0] + 0.25, WALK_Y + 0.3, zz), 0.12, 0.12, COPPER))
        R.append(beam((gm[0] + 0.3, WALK_Y + 0.3, zz), (gm[0] + 0.05, gm[1] - 0.05, zz), 0.12, 0.12, COPPER))
    # the head beam from the pier to the gearbox, under the walkway's inner edge
    gb = pol(PI / 4, 6.6, 0)
    R.append(bx(gb[0] - 0.1, PIER_IN + 0.02, 7.45, 7.78, -0.42, 0.42, STEEL))
    R.append(bx(gb[0] - 0.08, PIER_IN, 7.78, 7.82, -0.3, 0.3, GILDED))
    R.append(beam((PIER_IN, 6.6, 0.0), (gb[0] + 0.25, 7.5, 0.0), 0.3, 0.6, STEEL))               # its haunch
    # the pump: casing on the front and back faces in the lowest bay, the shaft through the core (its own node)
    pump_r = node('pump_r', pos=(PUMP[0], PUMP[1], 0))
    pump_r['boxes'].append(box(0, 0, 0, 0.14, 0.14, 5.0, CHROME))
    for sz in (-1, 1):
        R.append(bx(6.52, 7.18, 0.55, 2.35, sz * 1.95, sz * 2.42, CANISTER))
        R.append(bx(6.5, 7.2, 1.0, 1.08, sz * 1.95, sz * 2.45, COPPER))
        R.append(bx(6.5, 7.2, 1.85, 1.93, sz * 1.95, sz * 2.45, COPPER))
        R.append(bx(6.55, 7.15, 0.45, 0.55, sz * 1.95, sz * 2.4, STEEL))
        R.extend(polyz(PUMP[0], PUMP[1], sz * 2.42, sz * 2.5, 0.33, STEEL, n=12))
        pump_r['boxes'] += polyz(0, 0, sz * 2.5, sz * 2.6, 0.29, BRASS, n=12, step=0.002)
        pump_r['boxes'] += polyz(0, 0, sz * 2.5, sz * 2.66, 0.1, CHROME, step=0.002)
        for (kx, ky) in ((0.19, 0.0), (-0.19, 0.0), (0.0, 0.19)):
            pump_r['boxes'].append(box(kx, ky, sz * 2.625, 0.09, 0.09, 0.05, COPPER))
        # the pump's discharge pipe down into the deck trench
        R.append(bx(6.6, 6.72, 0.0, 0.6, sz * 2.42, sz * 2.54, COPPER))
        R.append(bx(6.58, 6.74, 0.3, 0.36, sz * 2.4, sz * 2.56, BRASS))
    kids.append(pump_r)
    # lamp strips: on the sill blocks, then up the inner columns' front and back faces, then the chamfer rim
    for sz in (-1, 1):
        strips[0]['boxes'].append(bx(3.62, 4.5, 0.42, 0.445, sz * 1.58, sz * 1.7, GLOW))
        strips[1]['boxes'].append(bx(4.62, 5.5, 0.42, 0.445, sz * 1.58, sz * 1.7, GLOW))
        for i, (y0, y1) in enumerate(((0.6, 2.4), (2.7, 4.4), (4.7, 6.2), (6.5, 7.6))):
            strips[2 + i]['boxes'].append(bx(PIER_IN + 0.02, PIER_IN + 0.08, y0, y1, sz * 2.46, sz * 2.475, GLOW))
    th = PI / 4
    strips[6]['boxes'].append(rad(th, A_OUT + DG + 0.06, A_OUT + DG + 0.085, 1.45, 2.0, -0.08, 0.08, GLOW))
    strips[6]['boxes'].append(rad(th, A_OUT + DG + 0.06, A_OUT + DG + 0.085, -2.0, -1.45, -0.08, 0.08, GLOW))

    # the vanes (right), the bar (right), the fans (right)
    vane_nodes = {1: [], -1: []}
    for i, yh in enumerate(VANE_Y):
        x, y = lean_pt(VANE_U, yh)
        L = REC_Z[1] - REC_Z[0] - 0.12
        zc = (REC_Z[0] + REC_Z[1]) / 2
        v = node('vane_r_%d' % i, pos=(x, y, zc), rot=(0, 0, LEAN))
        v['boxes'] += [box(0, 0, 0, 0.07, 0.07, L + 0.08, COPPER), box(0, -0.25, 0, 0.05, 0.47, L, PLATE),
                       box(0.03, -0.46, 0, 0.05, 0.05, L, GILDED), box(0.035, -0.25, 0, 0.012, 0.47, 0.06, STEEL)]
        vane_nodes[1].append(v)
    x, y = lean_pt(BAR_U, BAR_Y)
    bar_r = node('bar_r', pos=(x, y, BAR_Z), rot=(0, 0, LEAN),
                 boxes=[box(0, 0, 0, 0.1, 3.3, 0.24, RED), box(0, 1.69, 0, 0.16, 0.14, 0.3, STEEL), box(0, -1.69, 0, 0.16, 0.14, 0.3, STEEL),
                        box(0.06, 0, 0, 0.06, 0.4, 0.16, BRASS), box(0.055, 0.9, 0, 0.012, 0.3, 0.2, HAZARD), box(0.055, -0.9, 0, 0.012, 0.3, 0.2, HAZARD)])

    # ============================================================== CAP STACKS (right; mirrored as nodes below)
    def cap_base(T):
        T.extend(polyy(CAP_X, CAP_Z, 0.0, 0.18, 0.47, STEEL))
        T.extend(polyy(CAP_X, CAP_Z, 0.18, CAP_BASE_TOP - 0.28, 0.42, CANISTER))
        for y in (0.5, 0.8):
            T.extend(polyy(CAP_X, CAP_Z, y, 0.05, 0.45, STEEL, under=True))
        T.extend(polyy(CAP_X, CAP_Z, CAP_BASE_TOP - 0.1, 0.1, 0.45, GILDED, under=True))
        T.extend(polyy(CAP_X, CAP_Z, CAP_BASE_TOP - 0.1 - 0.15, 0.15, 0.43, STEEL))
        # terminal box and the busbar to the buttress
        T.append(bx(CAP_X + 0.38, CAP_X + 0.7, 0.3, 0.85, CAP_Z - 0.22, CAP_Z + 0.22, STEEL))
        T.append(bx(CAP_X + 0.7, 6.25, 0.62, 0.72, CAP_Z - 0.06, CAP_Z + 0.06, COPPER))
        T.append(bx(6.15, 6.25, 0.62, 0.72, CAP_Z, -2.4, COPPER))
        for xx in (5.95, 6.15):
            T.append(bx(xx - 0.05, xx + 0.05, 0.0, 0.62, CAP_Z - 0.05, CAP_Z + 0.05, STEEL))   # its stands
    cap_base(R)

    def cap_stage(side, k, parent_top):
        tag = 'r' if side > 0 else 'l'
        apo = (0.36, 0.29, 0.22)[k]
        depth = (1.12, 1.02, 0.93)[k]
        pos = (side * CAP_X, CAP_BASE_TOP, CAP_Z) if k == 0 else (0, parent_top, 0)
        st = node('cap_%s_%d' % (tag, k), pos=pos)
        S = st['boxes']
        S.extend(polyy(0, 0, -depth, depth + 0.12, apo, FLUTED if k != 1 else ENAMEL if False else FLUTED))
        for j, yy in enumerate((-0.75, -0.45, -0.15)):
            S.extend(polyy(0, 0, yy + (0.0 if k else 0.12), 0.05, apo + 0.035, CHROME if j % 2 else STEEL, under=True))
        S.extend(polyy(0, 0, 0.12, 0.1, apo + 0.04, GILDED, under=True))   # the collar
        top = 0.22
        if k == 2:
            S.extend(polyy(0, 0, 0.22, 0.12, 0.12, CHROME))
            S.extend(polyy(0, 0, 0.34, 0.05, 0.18, BRASS, under=True))
            S.extend(polyy(0, 0, 0.39, 0.12, 0.07, CHROME))
        g = node('capglow_%s_%d' % (tag, k))
        g['boxes'].extend(polyy(0, 0, 0.0, 0.06, apo + 0.012, GLOW, under=True))
        st['children'].append(g)
        return st, top

    # ============================================================== BOOMS (posts in R; arms as nodes)
    for sz in (-1, 1):
        zc = sz * (BOOM_Z + 0.27)
        R.append(bx(3.76, 4.2, 0.0, 0.12, zc - 0.22, zc + 0.22, STEEL))
        R.extend(polyy(BOOM_X, zc, 0.12, 1.12, 0.17, HAZARD if False else STEEL))
        R.extend(polyy(BOOM_X, zc, 0.12, 0.08, 0.2, GILDED))
        R.append(bx(BOOM_X - 0.15, BOOM_X + 0.15, 1.2, 1.32, zc - 0.15, zc + 0.15, STEEL))
        R.append(bx(BOOM_X - 0.07, BOOM_X + 0.07, 1.32, 1.42, zc - 0.07, zc + 0.07, RED))
        R.append(bx(BOOM_X - 0.11, BOOM_X + 0.11, 0.6, 0.85, zc + sz * 0.17, zc + sz * 0.2, BRASS))   # rating plate
        # the hub bracket the boom turns on
        R.append(bx(BOOM_X - 0.14, BOOM_X + 0.14, BOOM_Y - 0.14, BOOM_Y + 0.14, sz * (BOOM_Z + 0.09), zc - sz * 0.12, STEEL))

    # ============================================================== DECK (way: flat, under 0.03; elsewhere plates)
    # the way, x -3.5..3.5, both sides of the plane: tread down the middle, plate either side
    B.append(bx(-1.2, 1.2, 0.0, 0.02, -3.38, 3.38, TREAD))
    R.append(bx(1.2, 3.5, 0.0, 0.018, -3.38, 3.38, PLATE))
    for sz in (-1, 1):
        B.append(bx(-3.5, 3.5, 0.0, 0.025, sz * 0.5, sz * 0.88, HAZARD))                          # chevrons at the threshold
        B.append(bx(-3.5, 3.5, 0.0, 0.022, sz * 3.38, sz * 3.5, GILDED))                          # edge of the platform
        for sx in (-1, 1):
            B.append(bx(sx * 2.8, sx * 3.15, 0.0, 0.026, sz * 1.25, sz * 1.6, GRATE))            # drains
            B.append(bx(sx * 2.8, sx * 3.15, 0.0, 0.026, sz * 2.75, sz * 2.25, GRATE))
    # outside the way: plates, the trench grilles (ring foot to buttress, and beside the posts)
    for sz in (-1, 1):
        R.append(bx(3.5, 5.95, 0.0, 0.03, sz * (Z_OUT + 0.06), sz * 2.5, TREAD))
        if sz < 0:
            R.append(bx(3.5, 7.5, 0.0, 0.03, -2.5, -3.38, TREAD))
        if sz < 0:
            R.append(bx(3.5, 7.5, 0.0, 0.035, -3.38, -3.5, HAZARD))
    R.append(bx(A_OUT + 0.08, 5.95, 0.0, 0.025, -(Z_OUT + 0.06), Z_OUT + 0.06, DARK))             # the trench under the ring's side
    R.append(bx(A_OUT + 0.1, 5.93, 0.025, 0.06, -(Z_OUT + 0.04), Z_OUT + 0.04, GRATE))
    for zz in (-0.4, 0.3):
        R.append(bx(5.62, 5.86, 0.025, 0.045, -(Z_OUT), Z_OUT, COPPER) if zz < 0 else None)
    R[:] = [b for b in R if b]
    for sz in (-1, 1):                                                  # trench along x beside the boom post, to the buttress
        z0, z1 = sz * 2.6, sz * 3.05
        R.append(bx(4.3, 5.95, 0.03, 0.045, z0, z1, DARK))
        R.append(bx(4.32, 5.93, 0.045, 0.075, z0 + sz * 0.02, z1 - sz * 0.02, GRATE))
        R.append(bx(4.3, 5.95, 0.03, 0.09, z0 - sz * 0.03, z0, STEEL))
        R.append(bx(4.3, 5.95, 0.03, 0.09, z1, z1 + sz * 0.03, STEEL))
    # the sill blocks where the index ring goes into the deck (beside the way, on each face)
    for sz in (-1, 1):
        R.append(bx(A_IN + 0.005, 5.55, 0.0, 0.42, sz * (Z_OUT + 0.06), sz * 2.0, STEEL))
        R.append(bx(A_IN + 0.02, 5.52, 0.0, 0.08, sz * 2.0, sz * 2.05, GILDED))
        R.append(bx(4.05, 4.95, 0.1, 0.34, sz * 2.0, sz * 2.02, BRASS))
        R.append(bx(A_IN + 0.03, 5.5, 0.42, 0.44, sz * 1.48, sz * 1.98, RUBBER) if False else None)
    R[:] = [b for b in R if b]

    B.append(bx(3.5, 7.5, 0.0, 0.03, 2.5, 3.38, TREAD))
    B.append(bx(-4.5, -3.5, 0.0, 0.03, 2.5, 3.38, TREAD))
    B.append(bx(3.5, 7.5, 0.0, 0.035, 3.38, 3.5, HAZARD))
    B.append(bx(-4.5, -3.5, 0.0, 0.035, 3.38, 3.5, HAZARD))
    # ============================================================== mirror the right half into the frame
    B.extend(R)
    B.extend(mx(b) for b in R)

    # nodes for both sides
    for side in (1, -1):
        tag = 'r' if side > 0 else 'l'
        if side < 0:
            dl = node('dump_l', boxes=[mx(b) for b in dump_r['boxes']])
            kids.append(dl)
            pl = node('pump_l', pos=(-PUMP[0], PUMP[1], 0), boxes=[mx(b) for b in pump_r['boxes']])
            kids.append(pl)
        else:
            kids.append(dump_r)
        for i, v in enumerate(vane_nodes[1]):
            if side > 0:
                kids.append(v)
            else:
                kids.append(node('vane_l_%d' % i, pos=(-v['pos'][0], v['pos'][1], v['pos'][2]), rot=(0, PI, LEAN), boxes=[list(b) for b in v['boxes']]))
        if side > 0:
            kids.append(bar_r)
        else:
            kids.append(node('bar_l', pos=(-bar_r['pos'][0], bar_r['pos'][1], bar_r['pos'][2]), rot=(0, 0, -LEAN), boxes=[mx(b) for b in bar_r['boxes']]))
        # cap stack
        s0, t0 = cap_stage(side, 0, 0)
        s1, t1 = cap_stage(side, 1, t0)
        s2, _ = cap_stage(side, 2, t1)
        s1['children'].append(s2)
        s0['children'].append(s1)
        kids.append(s0)
    # fans: fan_0 right front, fan_1 right back, fan_2 left front, fan_3 left back. Axis = local z = the face's normal
    for (p, fi) in fan_nodes:
        for side in (1, -1):
            k = (0 if side > 0 else 2) + fi
            rot = (0, PI / 2, 0) if side > 0 else (0, -PI / 2, 0)
            # the face leans by LEAN: tilt the axis up with it (about the world z axis, applied last)
            Rm = Rz(side * LEAN) @ Ry(side * PI / 2)
            rot = euler(Rm)
            fnode = node('fan_%d' % k, pos=(side * p[0], p[1], p[2]), rot=rot)
            F = fnode['boxes']
            F.extend(polyz(0, 0, -0.06, 0.07, 0.12, STEEL, n=8))
            F.extend(polyz(0, 0, 0.07, 0.11, 0.07, BRASS, n=8))
            for j in range(6):
                a = j * PI / 3
                Rb = Rz(a) @ Rx(0.42)
                c = (0.27 * math.cos(a), 0.27 * math.sin(a), 0.0)
                F.append(obox(c, (0.34, 0.15, 0.025), Rb, STEEL if j else PLATE))
            kids.append(fnode)
    kids.sort(key=lambda n: 0)
    # put fan nodes in number order
    fans = sorted([n for n in kids if n.get('name', '').startswith('fan_')], key=lambda n: n['name'])
    others = [n for n in kids if not n.get('name', '').startswith('fan_')]
    kids[:] = others + fans

    # booms: arm along local +x from the pivot; the right ones turned half round so +drz raises all four
    for sz, fb in ((1, 'f'), (-1, 'b')):
        for side, lr in ((-1, 'l'), (1, 'r')):
            pos = (side * BOOM_X, BOOM_Y, sz * BOOM_Z)
            rot = (0, PI, 0) if side > 0 else (0, 0, 0)
            bm = node('boom_%s_%s' % (fb, lr), pos=pos, rot=rot)
            A = bm['boxes']
            zs = 1 if side < 0 else -1                                  # local z: in the left boom's frame +z is world +z; the right one's is world -z
            A.extend(polyz(0, 0, -0.1, 0.1, 0.13, STEEL, n=8))
            A.append(box(BOOM_L / 2 + 0.06, 0, 0, BOOM_L - 0.12, 0.15, 0.09, HAZARD))
            A.append(box(BOOM_L / 2 + 0.06, 0.09, 0, BOOM_L - 0.2, 0.03, 0.05, CHROME))
            A.append(box(BOOM_L - 0.06, 0, 0, 0.12, 0.17, 0.11, RED))
            A.append(box(0.32, 0, 0, 0.44, 0.22, 0.13, STEEL))
            for xx in (1.0, 2.0, 3.0):
                A.append(box(xx, 0, 0, 0.06, 0.17, 0.11, STEEL))           # bands round the boom
            A.append(box(-0.42, 0, 0, 0.42, 0.26, 0.16, STEEL))            # counterweight
            A.append(box(-0.42, 0, 0, 0.3, 0.28, 0.17, PLATE))
            kids.append(bm)

    # ============================================================== SEMAPHORES: a post left of the way on each face
    for (px, py, pz), tag in zip(SEMA, 'fb'):
        sz = 1 if pz > 0 else -1
        cz = sz * SEMA_POST_Z
        B.extend(polyy(px, cz, 0.0, 0.25, 0.34, STEEL))
        B.extend(polyy(px, cz, 0.25, 0.9, 0.3, STEEL))
        B.extend(polyy(px, cz, 1.15, 1.45, 0.24, FLUTED))
        B.extend(polyy(px, cz, 2.6, 2.15, 0.2, FLUTED))
        for y in (1.15, 2.56, 4.0):
            B.extend(polyy(px, cz, y, 0.1, 0.27, GILDED, under=True))
        B.extend(polyy(px, cz, 4.75, 0.12, 0.27, STEEL, under=True))
        B.extend(polyy(px, cz, 4.87, 0.3, 0.1, BRASS))
        B.append(bx(px - 0.2, px + 0.2, py - 0.28, py + 0.28, cz + sz * 0.19, cz + sz * 0.285, STEEL))
        B.append(bx(px - 0.08, px + 0.08, py - 0.08, py + 0.08, cz + sz * 0.28, pz - sz * 0.05, CHROME))
        # a ladder up the post's back, and the lamp case under the pivot
        B.append(bx(px - 0.17, px + 0.17, 3.25, 3.85, cz - sz * 0.19, cz - sz * 0.42, CANISTER))
        B.append(bx(px - 0.12, px + 0.12, 3.35, 3.75, cz - sz * 0.42, cz - sz * 0.44, GLASS))
        arm = node('sema_%s' % tag, pos=(px, py, pz), rot=(0, 0 if sz > 0 else PI, 0))
        arm['boxes'] += [box(-1.0, 0, 0, 2.0, 0.32, 0.07, RED), box(-1.55, 0, 0, 0.22, 0.33, 0.084, CHROME),
                         box(-1.97, 0, 0, 0.07, 0.34, 0.09, GILDED), box(0, 0, 0, 0.3, 0.3, 0.1, STEEL),
                         box(0.32, 0, 0, 0.36, 0.24, 0.06, BRASS), box(0.36, -0.05, 0, 0.18, 0.14, 0.075, GLASS),
                         box(-0.6, 0, 0, 0.04, 0.3, 0.08, STEEL), box(-1.2, 0, 0, 0.04, 0.3, 0.08, STEEL)]
        kids.append(arm)

    # ============================================================== EMITTER ARMS (folded into their pockets)
    def arm_boxes(A, G, L):
        """Arm along local +x from the hinge; local +y points into the opening once it is in its pocket."""
        yc = -0.06
        A.extend(polyz(0, yc, -0.23, 0.23, 0.12, CHROME, n=8))                       # the knuckle
        A.extend(polyz(0, yc, -0.24, 0.24, 0.05, BRASS, n=8))
        A.append(box(L * 0.42, yc, 0, L * 0.72, 0.24, 0.34, PLATE))                    # the arm, tapering in two steps
        A.append(box(L * 0.3, yc, 0, L * 0.4, 0.26, 0.4, STEEL))
        for xx in (0.2, L * 0.4, L * 0.62):
            A.append(box(xx, yc, 0, 0.06, 0.27, 0.42, GILDED))                       # ribs
        A.append(box(L * 0.45, yc + 0.11, 0.13, L * 0.6, 0.05, 0.05, COPPER))         # the feeds along it
        A.append(box(L * 0.45, yc + 0.11, -0.13, L * 0.6, 0.05, 0.05, COPPER))
        A.append(box(L - 0.27, yc, 0, 0.26, 0.27, 0.44, DARK))                        # the head
        A.append(box(L - 0.27, yc, 0, 0.2, 0.28, 0.46, BRASS))
        for zz in (-0.14, 0.14):
            A.append(box(L - 0.08, yc, zz, 0.16, 0.1, 0.07, BRASS))                   # its two prongs
        G.append(box(L - 0.08, yc, 0, 0.12, 0.08, 0.12, GLOW))
        G.append(box(L - 0.015, yc, 0, 0.03, 0.06, 0.06, GLOW_WHITE))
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
    lb, sg = node('linkband'), node('safeglow')
    for k in range(5):
        th, apo, tl, th_, odd = flats(A_OUT)[k]
        st = 0.004 if odd else 0.0
        a0 = A_STA + (DG if odd else 0.0)
        for sz in (-1, 1):
            lb['boxes'].append(rad(th, a0 + 0.07, a0 + 0.13, tl + (0.4 if k == 0 else 0), th_ - (0.4 if k == 4 else 0), sz * Z_OUT, sz * (Z_OUT + 0.016 + st), GLOW))
        th, apo, tl, th_, odd = flats(A_LIN)[k]
        a0 = A_IN + (DG if odd else 0.0)
        for sz in (-1, 1):
            sg['boxes'].append(rad(th, a0 + 0.07, a0 + 0.15, tl + (0.5 if k == 0 else 0), th_ - (0.5 if k == 4 else 0), sz * (Z_LIN + 0.05), sz * (Z_LIN + 0.068 + st), AMBER))
    kids += [lb, sg] + strips
    kids.append(node('lanelamp', boxes=[bx(sx * 1.3, sx * 1.42, 0.0, 0.028, sz * 0.95, sz * 1.55, GLOW) for sx in (-1, 1) for sz in (-1, 1)]))

    # ============================================================== the desk: three cells at the -x end of the front row
    desk = node('desk')
    for i, cx in enumerate((-7.0, -6.0, -5.0)):
        desk['boxes'] += [bx(cx - 0.47, cx + 0.47, 0.1, 0.9, 2.53, 3.47, SLATE), bx(cx - 0.5, cx + 0.5, 0.0, 0.1, 2.5, 3.5, STEEL),
                          bx(cx - 0.49, cx + 0.49, 0.9, 1.0, 2.51, 3.49, GILDED if i != 1 else STEEL),
                          bx(cx - 0.4, cx + 0.4, 0.2, 0.75, 3.47, 3.49, PLATE)]
    desk['boxes'] += [bx(-7.2, -6.8, 0.35, 0.65, 3.49, 3.5, HAZARD), bx(-5.2, -4.8, 0.35, 0.65, 3.49, 3.5, CHROME),
                      bx(-6.3, -5.7, 0.3, 0.7, 3.49, 3.5, BRASS)]
    kids.append(desk)

    # ---------------------------------------------------------------- the "gate" numbers
    opening = [[x, y] for y in range(7) for x in range(-3, 4) if abs(x) <= (3 if y < 5 else 2 if y == 5 else 1)]
    dch = (A_IN + DG) * S2 + RC
    hold, tipw, tips = [], [], []
    for k in range(8):
        j = k if k < 4 else 7 - k
        (hx, hy), phi = EMIT_R[j]
        sgn = 1 if k < 4 else -1
        tip = (EMIT_LEN[j], -0.06, 0.0)
        tips.append([tip[0], tip[1], 0.0])
        for ang, out in ((phi + EMIT_HOLDS[j], hold), (phi + EMIT_UNF[j], tipw)):
            c, s_ = math.cos(ang), math.sin(ang)
            out.append([round(sgn * (hx + tip[0] * c - tip[1] * s_), 4), round(hy + tip[0] * s_ + tip[1] * c, 4), 0.0])
    gate = {'opening': opening, 'ring_r': round((IDX_IN + IDX_OUT) / 2, 4), 'ring_z': IDX_Z1, 'sill_y': 0.03, 'crown_y': 7.0,
            'pointer': [0.0, 9.15, 1.8],
            'centre': [0, RC, 0], 'ring_in': IDX_IN, 'ring_out': IDX_OUT, 'inner': A_IN, 'half_depth': Z_LIN + 0.05,
            'outline': [[-3.5, 0], [3.5, 0], [3.5, round(dch - 3.5, 4)], [round(dch - 7.0, 4), 7.0], [round(7.0 - dch, 4), 7.0], [-3.5, round(dch - 3.5, 4)]],
            'mark': round(MARK, 5), 'slew': round(2 * PI / 3, 5), 'shoes': [round(a, 5) for a in SHOE_A], 'shoe_gap': SHOE_GAP,
            'pin_drop': PIN_DROP, 'teeth': TEETH, 'pinion_ratio': -6,
            'pinions': [[round(v, 4) for v in (math.cos(GEAR_A[i % 2]) * PIN_C, RC + math.sin(GEAR_A[i % 2]) * PIN_C, (1 if i < 2 else -1) * (IDX_Z0 + IDX_Z1) / 2)] for i in range(4)],
            'emit_tip': tips, 'emit_hold': hold, 'emit_aim': tipw,
            'emit_unfold': [EMIT_UNF[k if k < 4 else 7 - k] for k in range(8)], 'emit_hold_angle': [EMIT_HOLDS[k if k < 4 else 7 - k] for k in range(8)],
            'booms': [[-BOOM_X, BOOM_Y, BOOM_Z], [BOOM_X, BOOM_Y, BOOM_Z], [-BOOM_X, BOOM_Y, -BOOM_Z], [BOOM_X, BOOM_Y, -BOOM_Z]], 'boom_raise': round(PI / 2, 5),
            'caps': [[-CAP_X, CAP_BASE_TOP, CAP_Z], [CAP_X, CAP_BASE_TOP, CAP_Z]], 'cap_rise': list(CAP_RISE),
            'fans': [[round(s * p[0], 4), round(p[1], 4), round(p[2], 4)] for s in (1, -1) for (p, fi) in fan_nodes], 'fan_axis': 'local z (the outer face\'s normal)',
            'sema': [list(p) for p in SEMA], 'sema_drop': SEMA_DROP,
            'vane_y': list(VANE_Y), 'vane_ajar': VANE_AJAR, 'vane_wide': VANE_WIDE, 'vane_hang': VANE_HANG, 'bar_travel': BAR_TRAVEL,
            'pumps': [[PUMP[0], PUMP[1], 0], [-PUMP[0], PUMP[1], 0]], 'pump_axis': 'z', 'lean': round(LEAN, 5), 'pier_top': WALK_Y,
            'top': round(TOP_HOOD + 0.92, 3), 'strips': 8}
    model = {'glow_from': 10, 'core': [0, RC, 0], 'lens': [0, 7.0, 0], 'ring': IDX_OUT, 'tips': [[0, round(TOP_HOOD + 0.92, 3), 0]], 'gate': gate, 'root': root}
    return model


# ---------------------------------------------------------------------------------------------------- the checks
def rot_xyz(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
    Yy = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
    Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
    return X @ Yy @ Z


def tr(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M


GLOW_NODES = ('strip_', 'inset_', 'linkband', 'safeglow', 'dump_', 'lanelamp', 'coilglow', 'capglow_', 'emitglow_')
WANTED = (['frame', 'desk', 'index'] + ['shoe_%d' % i for i in range(6)] + ['pin_%d' % i for i in range(6)]
          + ['vane_%s_%d' % (s, i) for s in 'lr' for i in range(6)] + ['bar_l', 'bar_r', 'sema_f', 'sema_b', 'pump_l', 'pump_r']
          + ['pinion_%d' % i for i in range(4)] + ['fan_%d' % i for i in range(4)]
          + ['cap_%s_%d' % (s, i) for s in 'lr' for i in range(3)] + ['capglow_%s_%d' % (s, i) for s in 'lr' for i in range(3)]
          + ['emit_%d' % i for i in range(8)] + ['emitglow_%d' % i for i in range(8)]
          + ['boom_f_l', 'boom_f_r', 'boom_b_l', 'boom_b_r', 'coilglow']
          + ['strip_%d' % i for i in range(8)] + ['inset_%d' % i for i in range(6)] + ['linkband', 'safeglow', 'dump_l', 'dump_r', 'lanelamp'])
GONE = ['barrier_f', 'barrier_b', 'jaw_crown_l', 'jaw_crown_r', 'jaw_sill_l', 'jaw_sill_r', 'vane_l_4x']


def flat_boxes(model, turn=None):
    allb, names = [], []
    def walk(n, M, path):
        M = M @ tr(*n['pos']) @ rot_xyz(*n['rot'])
        if turn and n.get('name') == 'index':
            M = M @ rot_xyz(0, 0, turn)
        if n.get('name'):
            names.append(n['name'])
        name = path + (n.get('name') or '')
        for b in n['boxes']:
            BM = M @ tr(*b[:3]) @ rot_xyz(*b[6:9])
            pts = np.array([(BM @ np.array([sx * b[3], sy * b[4], sz * b[5], 1.0]))[:3] for sx in (-.5, .5) for sy in (-.5, .5) for sz in (-.5, .5)])
            allb.append((pts.min(0), pts.max(0), name, b, BM))
        for c in n['children']:
            walk(c, M, name + '/')
    walk(model['root'], np.eye(4), '')
    return allb, names


def check(model, label='', turn=None, quiet=False):
    """Contact (every box connects, through boxes that touch, down to the ground), nothing under the ground but the
    index ring's arc, nothing outside the platform, the glow nodes, the names, the opening."""
    allb, names = flat_boxes(model, turn)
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
    def glow_only(nd, bad, inglow):
        nm = nd.get('name', '')
        g = nm.startswith(GLOW_NODES)
        if g and any(b[9] not in GLOWS for b in nd['boxes']):
            bad.append(nm)
        if not g and any(b[9] in GLOWS for b in nd['boxes']):
            bad.append('(glow tile outside a glow node) ' + (nm or '?'))
        for c in nd['children']:
            glow_only(c, bad, g)
        return bad
    cells = model.get('gate', {}).get('opening', [])
    g = np.linspace(0.02, 0.98, 7)
    def inside(zs):
        P = np.array([(cx - 0.5 + u, cy + v, z, 1.0) for cx, cy in cells for u in g for v in g for z in zs])
        hit = {}
        for i in range(n):
            if hi[i, 1] < 0.0 or lo[i, 0] > 3.5 or hi[i, 0] < -3.5 or lo[i, 1] > 7.0 or lo[i, 2] > max(zs) or hi[i, 2] < min(zs):
                continue
            q = (np.linalg.inv(allb[i][4]) @ P.T).T[:, :3]
            m = np.all(np.abs(q) <= np.array(allb[i][3][3:6]) / 2 - 1e-6, axis=1)
            if m.any():
                hit[allb[i][2]] = hit.get(allb[i][2], 0) + 1
        return hit
    way = [allb[i][2] + ' top %.3f' % hi[i, 1] for i in range(n) if hi[i, 0] > -3.499 and lo[i, 0] < 3.499 and lo[i, 1] < 0.5 and hi[i, 1] > 0.031 and hi[i, 1] > 0]
    print('%s%d boxes; footprint +-%.3f x +-%.3f; top %.3f' % (label, n, max(abs(lo[:, 0]).max(), abs(hi[:, 0]).max()), max(abs(lo[:, 2]).max(), abs(hi[:, 2]).max()), hi[:, 1].max()))
    print('  floating:', len(floating), floating[:12])
    print('  underground:', len(under) - len(sunk), sorted(set(under) - set(sunk))[:12], '| index ring\'s arc under the deck: %d boxes, lowest %.2f' % (len(sunk), lo[:, 1].min()) if sunk else '')
    print('  outside the 15 x 7:', outside)
    if not quiet:
        print('  glow problems:', glow_only(model['root'], [], False))
        print('  named nodes missing:', [w for w in WANTED if w not in names], ' duplicated:', sorted({x for x in names if names.count(x) > 1}), ' old names left:', [w for w in GONE if w in names])
        print('  boxes in the 43 cells within half a block of the plane:', inside((-0.49, -0.25, 0.0, 0.25, 0.49)))
        print('  boxes in the opening\'s outline further out, to the ring\'s faces:', inside((-1.45, -1.2, -0.9, -0.6, 0.6, 0.9, 1.2, 1.45)))
        print('  in the way through (x -3.5..3.5, any z) and higher than 0.03 under y 0.5:', sorted(set(way))[:12], len(way))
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
        model = build()
        out = sys.argv[1] if len(sys.argv) > 1 else '/tmp/rr/gate2w/raw/rift_gate.json'
        json.dump(model, open(out, 'w'))
        print('written', out)
        check(model, 'authored: ')
        if '--turns' in sys.argv:
            for t in (0.6, 2 * PI / 3, 2.5):
                check(model, 'index turned %.2f: ' % t, turn=t, quiet=True)
        print('gate:', json.dumps({k: v for k, v in model['gate'].items() if k != 'opening'}))

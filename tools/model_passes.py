"""
Detail passes over the machine models (assets/riftwalk/machine/*.json). Originals are kept in tools/machine_v1/.

  python3 model_passes.py SRC_DIR DST_DIR

Passes (each returns how many things it changed):
  bolts  tiny chrome boxes (bolts, rivets) sample only the top-left 3 x 3 pixels of their tile, which on chrome
         is the brightest band, so in game every bolt showed as a pure white dot. They take steel instead, whose
         corner pixels read as a lit bolt head.
  stairs the field generator's solid stepped columns become open stairs (see open_stairs).
"""
import json, math, os, sys

def walk(n, fn):
    for b in n['boxes']:
        fn(b)
    for c in n['children']:
        walk(c, fn)

def bolts(model):
    count = [0]
    def fix(b):
        if b[9] == 7 and max(b[3:6]) <= 0.1:
            b[9] = 0
            count[0] += 1
    walk(model['root'], fix)
    return count[0]

def open_stairs(model):
    """
    The field generator's two flights at x = +-4 were solid plate columns from the ground up, one per step, so
    they read as black stepped walls. Each column becomes a grate tread with a thin plate nose beneath it, and
    two steel stringers run up the sides. The hazard nosings and the inner handrail are left as they were.
    """
    if 'surge_top' not in model:          # field generator only
        return 0
    deck = model['root']['children'][0]['boxes']
    keep, n = [], 0
    stairs = {}
    for b in deck:
        if b[9] == 2 and abs(abs(b[0]) - 4.0) < 1e-3 and abs(b[3] - 0.96) < 1e-3 and abs(b[5] - 0.5) < 1e-3 \
                and b[6] == 0 and b[7] == 0 and -2.5 < b[2] < 1.5 and abs(b[4] - (b[1] * 2)) < 1e-3:
            top = b[1] + b[4] / 2
            keep.append([b[0], top - 0.045, b[2], 0.96, 0.09, 0.5, 0, 0, 0, 5, top, 0])        # grate tread
            keep.append([b[0], top - 0.13, b[2] - 0.2, 0.96, 0.08, 0.06, 0, 0, 0, 2, top, 0])   # plate nose under it
            stairs.setdefault(b[0], []).append(top)
            n += 1
        else:
            keep.append(b)
    for x, tops in stairs.items():
        # stringers either side, on the line through the treads' undersides
        z0, z1 = -2.62, 1.5
        for sx in (x - 0.5, x + 0.5):
            mz, L = (z0 + z1) / 2, (z1 - z0) * 2 ** 0.5
            my = (mz + 2.5) + 0.18
            keep.append([sx, my, mz, 0.07, 0.3, L, -0.7854, 0, 0, 0, my, 0])
            # bolted brackets where each tread meets the stringer
            for t in tops:
                zf = t - 2.5 - 0.5 + 0.25
                keep.append([sx - 0.045 * (1 if sx < x else -1), t - 0.12, zf, 0.03, 0.1, 0.22, 0, 0, 0, 1, t, 0])
        # a foot plate where the flight meets the ground
        keep.append([x, 0.02, -2.62, 1.12, 0.04, 0.3, 0, 0, 0, 2, 0.02, 0])
    deck[:] = keep
    return n

def destab_detail(model):
    """
    Rift Destabilizer (2.106): the octagonal ring's segments and the two legs were wide flat steel slabs. Each side
    segment's front and back cover plate gets two inset armour panels with a seam between them, a brass rib across
    the middle and a row of rivets along the outer edge, a steel lip along the inner edge, and heat-sink fins on the
    outer face either side of the existing housing. Each leg's front and back cover gets two inset panels, and its
    outer face gets a pair of cable conduits held by brass clamps.
    """
    frame = model['root']['children'][0]
    kids = frame['children']
    # the destabilizer only: its frame has the eight ring segments, the first one 2.1 out on +x
    if 'tips' not in model or len(kids) < 10 or abs(kids[2]['pos'][0] - 2.1) > 1e-3:
        return 0
    added = 0
    def box(lst, x, y, z, w, h, d, mat):
        nonlocal added
        lst.append([round(x, 4), round(y, 4), round(z, 4), w, h, d, 0, 0, 0, mat, 0.0, 0])
        added += 1
    for k in (2, 3, 5, 6, 7, 9):
        b = frame['children'][k]['boxes']
        for zs in (1, -1):
            z = zs * 0.415
            for y0 in (-0.47, 0.47):
                box(b, 0.0, y0, z, 0.46, 0.84, 0.03, 1)                      # inset armour panels
            box(b, 0.0, 0.0, zs * 0.432, 0.52, 0.07, 0.03, 4)               # brass rib
            for yy in (-0.78, -0.39, 0.39, 0.78):
                box(b, 0.25, yy, zs * 0.44, 0.05, 0.05, 0.03, 0)            # rivets
            box(b, -0.285, 0.0, zs * 0.4, 0.04, 1.8, 0.04, 0)               # inner lip
        for yy in (0.66, 0.78, 0.9, -0.66, -0.78, -0.9):
            box(b, 0.31, yy, 0.0, 0.1, 0.04, 0.56, 1)                       # heat-sink fins
    legs = frame['boxes']
    for xs in (1, -1):
        x = xs * 2.05
        for zs in (1, -1):
            for y0 in (1.95, 3.25):
                box(legs, x, y0, zs * 0.525, 0.52, 1.2, 0.02, 1)            # inset panels on the covers
        for dz in (-0.2, 0.2):
            box(legs, x + xs * 0.4, 2.5, dz, 0.09, 3.2, 0.09, 8)            # conduit
            for yy in (1.2, 2.0, 2.8, 3.6):
                box(legs, x + xs * 0.38, yy, dz, 0.15, 0.06, 0.15, 4)       # clamps
    return added


def gen_console(model):
    """
    The control desk under the field generator's deck (the cabinet at x -1.5..2.5, z -6) had a bare back panel.
    It gets three status screens, a row of indicator lights under each, a keyboard slab and two knobs on the desk.
    """
    if 'surge_top' not in model:
        return 0
    deck = model['root']['children'][0]['boxes']
    if not any(abs(b[2] + 6.47) < 0.02 and abs(b[3] - 4.1) < 0.02 and abs(b[1] - 1.55) < 0.02 for b in deck):
        return 0
    add = []
    for i, x in enumerate((-0.85, 0.5, 1.85)):
        add.append([x, 1.62, -6.43, 0.78, 0.5, 0.03, 0, 0, 0, 1, 0.0, 0])       # bezel
        add.append([x, 1.63, -6.41, 0.66, 0.38, 0.02, 0, 0, 0, 13, 0.0, 0])     # screen
        for k, mat in enumerate((12, 12, 14) if i != 1 else (12, 14, 12)):
            add.append([x - 0.22 + 0.22 * k, 1.25, -6.42, 0.08, 0.08, 0.04, 0, 0, 0, mat, 0.0, 0])
        add.append([x, 1.05, -5.85, 0.9, 0.04, 0.32, 0, 0, 0, 1, 0.0, 0])        # keyboard slab
        add.append([x, 1.075, -5.85, 0.8, 0.02, 0.24, 0, 0, 0, 0, 0.0, 0])      # keys
    for x in (-1.3, 2.3):
        add.append([x, 1.08, -5.75, 0.12, 0.1, 0.12, 0, 0, 0, 4, 0.0, 0])        # brass knobs
    deck.extend(add)
    return len(add)

def spire_shaft(model):
    """
    The Spire's shaft tiers read as a flat chequer of plate panels. Each panel gets a steel frame top and bottom,
    a grate vent in its middle and four rivets, and each tier gets a dark rib on all eight corners.
    """
    if 'lens' not in model or 'ring' not in model or len(model['root']['children']) < 31:
        return 0
    kids = model['root']['children']
    secs = [kids[8], kids[9], kids[10], kids[11]['children'][0], kids[12]['children'][1]]
    n = 0
    import math
    for sec in secs:
        add = []
        tiers = {}
        for b in sec['boxes']:
            if b[9] == 2 and abs(b[5] - 0.05) < 1e-3 and abs(b[4] - 1.1) < 1e-3:
                phi = b[7]
                r = math.hypot(b[0], b[2])
                nx, nz = math.sin(phi), math.cos(phi)
                tx, tz = math.cos(phi), -math.sin(phi)
                pw = b[3]
                def at(du, dy, dr, w, h, d, mat):
                    rr = r + dr
                    add.append([nx * rr + tx * du, b[1] + dy, nz * rr + tz * du, w, h, d, 0, phi, 0, mat, 0.0, 0])
                at(0, 0.56, 0.02, pw + 0.06, 0.06, 0.05, 0)
                at(0, -0.56, 0.02, pw + 0.06, 0.06, 0.05, 0)
                at(0, 0.05, 0.03, pw * 0.5, 0.36, 0.03, 1)
                at(0, 0.05, 0.045, pw * 0.42, 0.28, 0.02, 5)
                for su in (-1, 1):
                    for sy in (-1, 1):
                        at(su * (pw / 2 - 0.1), sy * 0.42, 0.04, 0.06, 0.06, 0.04, 0)
            elif b[9] in (0, 1) and abs(b[4] - 2.0) < 0.1 and abs(b[7]) < 1e-3 and b[3] > 4:
                tiers[round(b[1], 3)] = b[3] / 2
        for y, a in tiers.items():
            R = a / math.cos(math.pi / 8) - 0.02
            for k in range(8):
                phi = k * math.pi / 4
                add.append([math.sin(phi) * R, y, math.cos(phi) * R, 0.16, 1.6, 0.16, 0, phi, 0, 1, 0.0, 0])
        sec['boxes'].extend(add)
        n += len(add)
    return n

def _rxyz(rx, ry, rz):
    import math
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Y = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Z = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    mm = lambda A, B: [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mm(mm(X, Y), Z)

def _local(b, du, dv, dw, w, h, d, mat):
    """A box in the local frame of box b (same rotation), offset (du, dv, dw) along b's own x, y, z axes."""
    R = _rxyz(b[6], b[7], b[8])
    o = [R[i][0] * du + R[i][1] * dv + R[i][2] * dw for i in range(3)]
    return [round(b[0] + o[0], 4), round(b[1] + o[1], 4), round(b[2] + o[2], 4), w, h, d, b[6], b[7], b[8], mat, 0.0, 0]

def gen_columns(model):
    """
    Field generator (2.106): the deck's I-beam columns ran bare from foot plate to deck. The eight outer columns
    get a pair of knee braces up into the deck beams, and every column gets a hazard-striped kick band on its
    flanges just above the foot, a brass ID plate at eye height and a pair of bolted splice plates at mid height.
    """
    if 'surge_top' not in model:
        return 0
    deck = model['root']['children'][0]['boxes']
    add = []
    webs = [b for b in deck if b[9] == 1 and b[4] > 3.5 and b[6] == b[7] == b[8] == 0
            and ((abs(b[3] - 0.18) < 1e-3 and abs(b[5] - 0.05) < 1e-3) or (abs(b[3] - 0.05) < 1e-3 and abs(b[5] - 0.18) < 1e-3))]
    for b in webs:
        x, z = b[0], b[2]
        alongx = b[3] > b[5]          # web runs along x, flanges face +-x
        fo = 0.105                    # flange outer face offset from the web centre
        for s in (1, -1):
            if alongx:
                fx, fz, fw, fd = x + s * fo, z, 0.012, 0.23
            else:
                fx, fz, fw, fd = x, z + s * fo, 0.23, 0.012
            add.append([fx, 0.38, fz, fw, 0.5, fd, 0, 0, 0, 6, 0.0, 0])                     # kick band
            add.append([fx, 1.95, fz, fw + (0.02 if alongx else 0), 0.42, fd + (0 if alongx else 0.02), 0, 0, 0, 1, 0.0, 0])  # splice plate
            for dy in (1.8, 2.1):
                for t in (-0.06, 0.06):
                    add.append([fx + (s * 0.015 if alongx else t), dy, fz + (t if alongx else s * 0.015), 0.04, 0.04, 0.04, 0, 0, 0, 0, 0.0, 0])
        # ID plate on the +flange side
        if alongx:
            add.append([x + fo + 0.015, 1.4, z, 0.015, 0.1, 0.16, 0, 0, 0, 4, 0.0, 0])
        else:
            add.append([x, 1.4, z + fo + 0.015, 0.16, 0.1, 0.015, 0, 0, 0, 4, 0.0, 0])
        # knee braces under the deck on the outer columns, off the web's two faces
        if alongx and abs(abs(x) - 4.47) < 0.01:
            for s in (1, -1):
                a = -0.757 * s
                add.append([x, 3.46, z + s * 0.325, 0.06, 0.06, 0.76, a, 0, 0, 0, 0.0, 0])
                add.append([x, 3.2, z + s * 0.06, 0.1, 0.12, 0.03, 0, 0, 0, 1, 0.0, 0])         # brace shoe
    deck.extend(add)
    return len(add)

def spire_struts(model):
    """
    Rift Spire (2.106): the eight raking struts that hold the shaft were plain bars end to end. Each gets bolted
    clamp bands every two blocks with a rivet either side, and a brass index plate near its foot.
    """
    if 'lens' not in model or 'ring' not in model or len(model['root']['children']) < 31:
        return 0
    n = 0
    def visit(node):
        nonlocal n
        add = []
        for b in node['boxes']:
            if b[9] == 0 and abs(b[3] - 0.5) < 1e-3 and abs(b[4] - 0.35) < 1e-3 and b[5] > 9:
                L = b[5]
                k = int(L // 2.0)
                for i in range(k):
                    w = -L / 2 + (i + 0.5) * L / k
                    add.append(_local(b, 0, 0, w, 0.58, 0.43, 0.12, 1))                    # clamp band
                    for su in (-1, 1):
                        add.append(_local(b, su * 0.3, 0, w, 0.04, 0.07, 0.07, 0))          # rivet heads
                add.append(_local(b, 0, 0.19, -L / 2 + 1.0, 0.3, 0.02, 0.4, 4))             # index plate
        node['boxes'].extend(add)
        n += len(add)
        for c in node['children']:
            visit(c)
    visit(model['root']['children'][19])
    return n

_FACEBIT = {(1, '+'): 0, (1, '-'): 1, (2, '-'): 2, (2, '+'): 3, (0, '-'): 4, (0, '+'): 5}

def zfix(model):
    """
    Final pass (2.107): find unrotated boxes in the same node whose same-facing faces lie in one plane and
    overlap, with different materials and both faces drawn. Those flicker in game (z-fighting). The smaller
    face's box is pushed 0.004 out on that side so it sits cleanly on top, as an inlay or stripe was meant to.
    """
    n = 0
    def visit(node):
        nonlocal n
        L = [b for b in node['boxes'] if b[6] == b[7] == b[8] == 0]
        for a in range(len(L)):
            A = L[a]
            for c in range(a + 1, len(L)):
                B = L[c]
                if A[9] == B[9]:
                    continue
                for ax in range(3):
                    o = [k for k in range(3) if k != ax]
                    ext = lambda b, k: (b[k] - b[3 + k] / 2, b[k] + b[3 + k] / 2)
                    if not all(min(ext(A, k)[1], ext(B, k)[1]) - max(ext(A, k)[0], ext(B, k)[0]) > 1e-3 for k in o):
                        continue
                    for sgn in ('+', '-'):
                        fa = ext(A, ax)[1 if sgn == '+' else 0]
                        fb = ext(B, ax)[1 if sgn == '+' else 0]
                        bit = 1 << _FACEBIT[(ax, sgn)]
                        ma = A[11] if len(A) > 11 else 0
                        mb = B[11] if len(B) > 11 else 0
                        if abs(fa - fb) < 2e-3 and not (ma & bit) and not (mb & bit):
                            area = lambda b: b[3 + o[0]] * b[3 + o[1]]
                            S = A if area(A) <= area(B) else B
                            d = 0.004
                            S[3 + ax] = round(S[3 + ax] + d, 4)
                            S[ax] = round(S[ax] + (d / 2 if sgn == '+' else -d / 2), 4)
                            n += 1
        for ch in node['children']:
            visit(ch)
    for _ in range(3):
        before = n
        visit(model['root'])
        if n == before:
            break
    return n

def destab_panel(model):
    """
    Rift Destabilizer (2.108): the overload control desk in the front bay between the breaker post and the e-stop,
    under the header board (raised 0.35 so it hangs overhead), which becomes its annunciator. Everything that moves
    or lights sits in its own node with a show / hide key the renderer fills from the machine's live state:
      d1 d2 d3        DRIVE lever notch           key_on        SAFETIES key turned
      chanA chanB     trip channel cover closed    cage_open     VENT cage lifted
      panel_armed / panel_heat / panel_crit / panel_alarm      lamps, beacons, vent cap
      s1..s5          strain bar segments on the screen
    Hidden when an add-on control block takes the bay, like the posts it sits between.
    """
    if 'tips' not in model:
        return 0
    try:
        bay = model['root']['children'][0]['children'][10]['children'][0]
    except (IndexError, KeyError):
        return 0
    if bay.get('hide') != 'addon:pedestal' or len(bay['boxes']) < 7:
        return 0
    import math
    U = 0.35
    for i in (4, 5, 6):
        bay['boxes'][i][1] = round(bay['boxes'][i][1] + U, 4)
    for i in (1, 3):
        b = bay['boxes'][i]
        b[4] = round(b[4] + U, 4)
        b[1] = round(b[1] + U / 2, 4)
    hy = bay['boxes'][4][1]
    count = 0
    def node(key=None, show=True):
        n = {'pos': [0, 0, 0], 'rot': [0, 0, 0], 'boxes': [], 'children': []}
        if key:
            n['show' if show else 'hide'] = 'addon:' + key
        bay['children'].append(n)
        return n['boxes']
    static = bay['boxes']
    def box(dst, x, y, z, w, h, d, mat):
        nonlocal count
        dst.append([round(x, 4), round(y, 4), round(z, 4), w, h, d, 0, 0, 0, mat, 0.0, 0]); count += 1
    face = [0, 0.97, 1.99, 0.88, 0.05, 0.52, 0.5, 0, 0, 1, 0.0, 0]
    def L(dst, u, v, w, sw, sh, sd, mat):
        nonlocal count
        dst.append(_local(face, u, 0.025 + v, w, sw, sh, sd, mat)); count += 1
    def hinged(dst, u, v, w, sw, sh, sd, mat, hv, hw, ang):
        """A part of a lid hinged on the line (v = hv, w = hw) of the face, swung up by ang (radians)."""
        nonlocal count
        dv, dw = v - hv, w - hw
        nv = dv * math.cos(ang) - dw * math.sin(ang)
        nw = dv * math.sin(ang) + dw * math.cos(ang)
        b = _local(face, u, 0.025 + hv + nv, hw + nw, sw, sh, sd, mat)
        b[6] = round(face[6] + ang, 4)
        dst.append(b); count += 1
    # cabinet
    box(static, 0, 0.16, 2.0, 0.9, 0.08, 0.46, 0)
    box(static, 0, 0.52, 1.98, 0.84, 0.66, 0.4, 1)
    box(static, 0, 0.32, 2.183, 0.84, 0.07, 0.012, 6)
    box(static, 0, 0.62, 2.183, 0.32, 0.08, 0.01, 4)
    for i in range(5):
        box(static, -0.3 + i * 0.15, 0.46, 2.181, 0.1, 0.022, 0.008, 8)
    for x in (-0.425, 0.425):
        box(static, x, 0.52, 1.98, 0.02, 0.68, 0.42, 0)
    static.append(face); count += 1
    L(static, 0, 0.004, 0, 0.84, 0.006, 0.48, 8)
    L(static, 0, 0.012, 0.25, 0.88, 0.02, 0.03, 7)
    # SAFETIES key: plate and barrel fixed, bow upright (on) or turned across (off)
    L(static, -0.31, 0.012, -0.11, 0.18, 0.014, 0.18, 4)
    L(static, -0.31, 0.04, -0.11, 0.09, 0.05, 0.09, 7)
    L(node('key_on'), -0.31, 0.09, -0.11, 0.024, 0.08, 0.09, 4)
    L(node('key_on', False), -0.31, 0.09, -0.11, 0.09, 0.08, 0.024, 4)
    # strain screen with a 5-segment bar
    L(static, -0.02, 0.012, -0.11, 0.36, 0.016, 0.22, 7)
    L(static, -0.02, 0.022, -0.11, 0.32, 0.008, 0.18, 19)
    for i in range(5):
        u = -0.14 + i * 0.06
        L(static, u, 0.027, -0.11, 0.045, 0.004, 0.12, 8)                 # unlit segment
        L(node('s%d' % (i + 1)), u, 0.03, -0.11, 0.045, 0.006, 0.12, 10 if i < 3 else (12 if i == 3 else 14))
    # trip channels: plate and bat fixed; red cover closed over the bat (channel on) or flipped back (off)
    for k, key in ((0.24, 'chanA'), (0.355, 'chanB')):
        L(static, k, 0.012, -0.11, 0.09, 0.014, 0.12, 1)
        L(static, k, 0.05, -0.12, 0.02, 0.08, 0.02, 7)
        L(node(key), k, 0.062, -0.1, 0.095, 0.035, 0.12, 9)
        hinged(node(key, False), k, 0.062, -0.1, 0.095, 0.035, 0.12, 9, 0.045, -0.16, -1.7)
    # DRIVE lever: slot, notches, and the lever in one of three notches
    L(static, -0.2, 0.012, 0.13, 0.08, 0.014, 0.2, 8)
    for n in range(3):
        L(static, -0.14, 0.014, 0.06 + n * 0.07, 0.04, 0.008, 0.016, 4)
        dst = node('d%d' % (n + 1))
        L(dst, -0.2, 0.08, 0.06 + n * 0.07, 0.03, 0.14, 0.03, 7)
        L(dst, -0.2, 0.16, 0.06 + n * 0.07, 0.08, 0.06, 0.08, 9)
    # VENT: collar and mushroom fixed, cap lit in an overload, cage closed or swung up on its back edge
    L(static, 0.14, 0.012, 0.12, 0.22, 0.016, 0.22, 6)
    L(static, 0.14, 0.045, 0.12, 0.13, 0.05, 0.13, 9)
    L(node('panel_alarm'), 0.14, 0.073, 0.12, 0.09, 0.012, 0.09, 14)
    L(node('panel_alarm', False), 0.14, 0.073, 0.12, 0.09, 0.012, 0.09, 9)
    cage = [(du, 0.075, dw, 0.018, 0.14, 0.018) for du in (-0.095, 0.095) for dw in (0.025, 0.215)]
    cage += [(0.0, 0.145, dw, 0.21, 0.018, 0.018) for dw in (0.025, 0.12, 0.215)]
    cage += [(du, 0.145, 0.12, 0.018, 0.018, 0.2) for du in (-0.095, 0.095)]
    shut, lifted = node('cage_open', False), node('cage_open')
    for du, v, w, sw, sh, sd in cage:
        L(shut, 0.14 + du, v, w, sw, sh, sd, 4)
        hinged(lifted, 0.14 + du, v, w, sw, sh, sd, 4, 0.005, 0.025, -1.75)
    # 2.110 start-up: CAPS toggle with its charged lamp (front left), IGNITE button (front right)
    L(static, -0.37, 0.012, 0.15, 0.08, 0.014, 0.1, 1)
    L(node('caps_on'), -0.37, 0.05, 0.17, 0.02, 0.08, 0.02, 7)
    L(node('caps_on', False), -0.37, 0.05, 0.13, 0.02, 0.08, 0.02, 7)
    L(static, -0.37, 0.012, 0.04, 0.07, 0.012, 0.07, 7)
    L(node('caps_full'), -0.37, 0.03, 0.04, 0.05, 0.025, 0.05, 10)
    L(node('caps_full', False), -0.37, 0.03, 0.04, 0.05, 0.025, 0.05, 2)
    L(static, 0.37, 0.012, 0.13, 0.11, 0.016, 0.11, 7)
    L(node('ignite_ready'), 0.37, 0.04, 0.13, 0.08, 0.04, 0.08, 12)
    L(node('ignite_ready', False), 0.37, 0.04, 0.13, 0.08, 0.04, 0.08, 4)
    # header board annunciator: ARMED / HEAT / CRITICAL along its lower edge (the readout text sits above them)
    for x, key, lit, dark in ((-0.34, 'panel_armed', 10, 2), (0.0, 'panel_heat', 12, 4), (0.34, 'panel_crit', 14, 9)):
        box(static, x, hy - 0.14, 2.068, 0.14, 0.12, 0.02, 7)
        box(node(key), x, hy - 0.14, 2.08, 0.11, 0.09, 0.02, lit)
        box(node(key, False), x, hy - 0.14, 2.08, 0.11, 0.09, 0.02, dark)
    top = hy + 0.26
    for x, lit, dark in ((-0.6, 12, 4), (0.6, 14, 9)):
        box(static, x, top + 0.015, 2.0, 0.12, 0.03, 0.12, 7)
        box(node('panel_alarm'), x, top + 0.095, 2.0, 0.09, 0.13, 0.09, lit)
        box(node('panel_alarm', False), x, top + 0.095, 2.0, 0.09, 0.13, 0.09, dark)
        box(static, x, top + 0.17, 2.0, 0.12, 0.02, 0.12, 7)
    return count

def destab_sections(model):
    """
    Rift Destabilizer (2.109): split the frame's single node into named functional sections so each can be animated
    (Blender clips) and powered on or off on its own, and name the existing nodes. Boxes are only moved between nodes
    with identity transforms, so nothing shifts. Sections:
      frame, base, leg_left, leg_right, cap_ne, cap_nw, cap_se, cap_sw, coil, seg_0..seg_7, gauge_front, gauge_back,
      desk, gimbal_outer, gimbal_inner, core
    """
    if 'tips' not in model:
        return 0
    root = model['root']
    try:
        fr = root['children'][0]
        kids = fr['children']
    except (IndexError, KeyError):
        return 0
    if len(kids) < 11 or fr.get('name') == 'frame':
        return 0
    def cls(b):
        x, y, z = b[0], b[1], b[2]
        if y < 0.55:
            return 'base'
        if abs(abs(x) - 1.85) < 0.9 and abs(abs(z) - 1.85) < 0.9 and y < 3.2:
            return 'cap_' + ('n' if z < 0 else 's') + ('e' if x > 0 else 'w')
        if abs(x) < 1.0 and abs(z) < 1.0 and y < 4.7:
            return 'coil'
        if abs(abs(x) - 2.05) < 0.9 and y >= 0.5:
            return 'leg_' + ('right' if x > 0 else 'left')
        return None
    groups, keep = {}, []
    for b in fr['boxes']:
        k = cls(b)
        if k is None:
            keep.append(b)
        else:
            groups.setdefault(k, []).append(b)
    fr['boxes'] = keep
    fr['name'] = 'frame'
    for k in sorted(groups):
        kids.append({'name': k, 'pos': [0, 0, 0], 'rot': [0, 0, 0], 'boxes': groups[k], 'children': []})
    kids[0]['name'] = 'gauge_front'
    kids[1]['name'] = 'gauge_back'
    for i in range(8):
        kids[2 + i]['name'] = 'seg_%d' % i
    try:
        kids[10]['children'][0]['name'] = 'desk'
        root['children'][1]['name'] = 'gimbal_outer'
        root['children'][1]['children'][0]['children'][0]['name'] = 'gimbal_inner'
        root['children'][2]['name'] = 'core'
    except (IndexError, KeyError):
        pass
    return sum(len(v) for v in groups.values())

def tower_lights(model):
    """
    2.110.1: obstruction lights, mounted on real surfaces and carried by the part they sit on (so they move with it).
    Each light is a chrome base, a red lens and a cap added to that node, and a "lights" entry [x, y, z, kind] on the
    node in its own local space (lens centre; kind 0 red). The renderer draws the glow wherever the node is this frame.
      Rift Spire: the four corners of the crown's top rail; one side-mounted light on each coil pylon mast, facing out,
      just under the crystal's glow ring (the pylons rise, the lights go with them).
      Destabilizer: none (its top is the beam's exit hole; 2.110.1 removed the plate and lamp that covered it).
    """
    def lamp(node, x, base_y, z, bracket=None):
        if bracket:
            bx, bz, blen, ang = bracket
            node['boxes'].append([round(bx, 4), round(base_y - 0.02, 4), round(bz, 4), blen, 0.05, 0.05, 0, ang, 0, 7, 0.0, 0])
        node['boxes'] += [
            [round(x, 4), round(base_y + 0.02, 4), round(z, 4), 0.16, 0.04, 0.16, 0, 0, 0, 7, 0.0, 0],
            [round(x, 4), round(base_y + 0.11, 4), round(z, 4), 0.11, 0.14, 0.11, 0, 0, 0, 9, 0.0, 0],
            [round(x, 4), round(base_y + 0.195, 4), round(z, 4), 0.13, 0.03, 0.13, 0, 0, 0, 7, 0.0, 0],
        ]
        node.setdefault('lights', []).append([round(x, 4), round(base_y + 0.11, 4), round(z, 4), 0])
        return 3 + (1 if bracket else 0)
    n = 0
    kids = model['root']['children']
    if 'lens' in model and 'ring' in model and len(kids) >= 31:
        crown = kids[21]
        if crown.get('lights'):
            return 0
        for x in (-1.5303, 1.5303):
            for z in (-1.5303, 1.5303):
                n += lamp(crown, x, 70.8 + 0.0663, z)
        import math
        for k in range(22, 26):
            mast = kids[k]['children'][1]
            px, pz = kids[k]['pos'][0], kids[k]['pos'][2]
            l = math.hypot(px, pz) or 1.0
            ox, oz = px / l, pz / l
            # bracket from the mast face (r ~0.36) out to the lamp at r 0.52, lamp seated on the bracket
            ang = math.atan2(-oz, ox)
            n += lamp(mast, ox * 0.52, 0.62, oz * 0.52, bracket=(ox * 0.44, oz * 0.44, 0.2, ang))
            # 2.111: the crystal itself is a charge point (kind 2): it lights as the pylons charge
            mast['lights'].append([0, 1.5, 0, 2])
    return n

def wide_pedestal(model):
    """
    Rift Destabilizer (2.110.2): the add-on pedestal becomes a three-block cabinet, so three Create Controlling
    consoles can sit side by side on it and join into one wide desk. The back pedestal is mirrored from this one.
    """
    if 'tips' not in model or model.get('ring', 0) >= 3.0:
        return 0
    try:
        front = model['root']['children'][0]['children'][10]['children'][1]
    except (IndexError, KeyError):
        return 0
    if front.get('show') != 'addon:pedestal' or front.get('wide'):
        return 0
    b = front['boxes']
    # 0 plinth, 1 neck, 2 cabinet, 3 cap, 4 door, 5 handle, 6 conduit, 7 conduit clamp
    # 2.6 wide, clear of the corner tanks' copper bands (which reach in to x = 1.33)
    b[0][3] = 2.56
    b[1][3] = 2.46
    b[2][3] = 2.6
    b[3][3] = 2.64
    door, handle = list(b[4]), list(b[5])
    added = 0
    for x in (-1.0, 1.0):
        d = list(door); d[0] = x; b.append(d)
        h = list(handle); h[0] = x; b.append(h)
        added += 2
    # seams between the three bays, so it reads as one cabinet built from three
    for x in (-0.5, 0.5):
        b.append([x, 1.104, 2.0, 0.03, 0.96, 1.006, 0, 0, 0, 8, 0.0, 0])
        added += 1
    front['wide'] = True
    return added + 4


def gen_startup(model):
    """
    Rift Generator (2.111): the start-up desk. The four base fans are named "pump" so they turn with the coolant
    pumps, and the add-on desk pedestal grows one bay (x = -4) for the START-UP console.
    """
    if 'head' not in model or 'beacons' not in model:
        return 0
    kids = model['root']['children'][0]['children']
    n = 0
    for i in range(4):
        fan = kids[i]['children'][0]
        if fan.get('anim', '').startswith('spin') and fan.get('name') != 'pump':
            fan['name'] = 'pump'
            n += 1
    # 2.112: the coil stacks and their tops are named for the pre-charge and burst clips
    for k in range(4):
        stack = kids[8 + k]
        if stack.get('name') != 'coil_%d' % k:
            stack['name'] = 'coil_%d' % k
            stack['children'][1]['name'] = 'coiltop_%d' % k
            n += 1
    # 2.114: pump housings and the head, for the pump start, opening and boil-over clips
    for i in range(4):
        if kids[i].get('name') != 'pumpbody_%d' % i:
            kids[i]['name'] = 'pumpbody_%d' % i
            n += 1
    try:
        head = model['root']['children'][2]['children'][0]
        if head.get('anim', '').startswith('recoil') and head.get('name') != 'head':
            head['name'] = 'head'
            n += 1
    except (IndexError, KeyError):
        pass
    # 2.121 revamp: the parts the new opening, closing and overload act on
    if not model.get('revamp'):
        import math
        body = model['root']['children'][0]
        for k in range(4):
            sx, sz = kids[8 + k]['pos'][0], kids[8 + k]['pos'][2]
            # 2.124: the clamp table is gone (the user did not want a platform there). The jaws now ride on four short
            # arms that stick out from the foot of the stack itself, so they are carried by the stack and nothing stands
            # on the floor
            # the feed: a copper strap from the stack's top plate to the contact shoe on the cable tray above, so the
            # charge has a conductor all the way (stack -> tray -> junction box -> cable -> body)
            sgx, sgz = (1 if sx > 0 else -1), (1 if sz > 0 else -1)
            ax, ay, bx, by = sgx * 2.74, 3.24, sgx * 2.49, 3.72
            body['boxes'].append([(ax + bx) / 2, (ay + by) / 2, sgz * 3.84, math.hypot(bx - ax, by - ay) + 0.06, 0.05, 0.14, 0, 0, math.atan2(by - ay, bx - ax), 3, 0.0, 0])
            body['boxes'].append([bx, by + 0.01, sgz * 3.84, 0.12, 0.1, 0.18, 0, 0, 0, 4, 0.0, 0])
            n += 12
            # 2.126: the clamp jaws and their arms are gone too (they were still in the way); the stack foot is bare
        for i in range(4):
            px, py, pz = kids[i]['pos']
            # a relief stack over each coolant pump (where the steam comes from)
            body['boxes'] += [[px, py + 0.52, pz, 0.16, 0.7, 0.16, 0, 0, 0, 8, 0.0, 0], [px, py + 0.89, pz, 0.24, 0.05, 0.24, 0, 0, 0, 7, 0.0, 0],
                              [px, py + 0.3, pz, 0.2, 0.04, 0.2, 0, 0, 0, 4, 0.0, 0]]
            n += 3
        # (2.123: the suspension yokes are gone. The head is bolted into its mount and does not move.)
        model['revamp'] = True
    desk = model['root']['children'][1]
    if desk.get('show') == 'addon:desk' and not desk.get('wide'):
        b = desk['boxes']
        for i in (0, 1):
            b[i][0] = round(b[i][0] - 0.47, 4)
            b[i][3] = round(b[i][3] + 0.94, 4)
        for src in (2, 3):
            nb = list(b[src]); nb[0] = -4; b.append(nb)
            n += 1
        desk['wide'] = True
    return n


# 2.152b (owner: "shrink radius so glass is on par with radius of plasma emitter base"): the emitter bases (the dark
# rings that carry the two cyan contact rings) are 1.006 out; the glass stands a hair outside them
GLASS_R, GLASS_Z0, GLASS_Z1 = 1.03, -1.33, 1.03


def gen_core(model):
    """2.143: the Generator's core bay is its glass enclosure, not its shell (2.139 split the shell sections and slid
    them apart; the user wants the outside structure left alone). The sixteen glass staves of the tube round the
    chamber each become a node named glass_00..glass_15 (index k sits at angle k*22.5 degrees round the machine's
    axis, 0 = +x, 4 = top, 12 = bottom) with its origin on the axis, so the renderer can roll each one round the axis
    like a shutter."""
    n = 0
    if model.get('bay'):
        return 0
    def walk(node):
        nonlocal n
        bx = node.get('boxes') or []
        staves = [q for q in bx if q[9] == 15 and abs(q[3] - 0.02) < 1e-6 and abs(q[5] - 1.98) < 1e-6]
        if len(staves) == 16 and not n:
            node['boxes'] = [q for q in bx if q not in staves]
            for k, q in enumerate(staves):
                # 2.151: full length again, end collar to end collar, as it was to begin with. (2.147 cut it to 1.3: a
                # misreading of the owner's note, which was saying the glass had been shortened, not asking for it.)
                # 2.152 (owner: "wider and more clear, the pixels a dark tint, touching the base where the plasma
                # contacts are"): the tube is moved out from radius 0.86 to GLASS_R, level with the plasma emitter
                # bases; it is lengthened to reach the base ring at each end (z -1.33..1.03,
                # past both plasma contact rings); and it is smoked glass (tile 29, drawn see-through).
                q = list(q)
                r0 = math.hypot(q[0], q[1])
                q[0] = round(q[0] * GLASS_R / r0, 4); q[1] = round(q[1] * GLASS_R / r0, 4)
                q[4] = round(q[4] * GLASS_R / r0 * 1.02, 4)
                q[2] = round((GLASS_Z0 + GLASS_Z1) / 2, 4); q[5] = round(GLASS_Z1 - GLASS_Z0, 4)
                q[9] = 29
                node.setdefault('children', []).append({'name': 'glass_%02d' % k, 'pos': [0, 0, 0], 'rot': [0, 0, 0], 'boxes': [q], 'children': []})
            # the two base rings the tube stands in (steel, with a copper lip): what the glass touches at each end
            for z0, z1 in ((GLASS_Z0 - 0.05, GLASS_Z0 + 0.09), (GLASS_Z1 - 0.09, GLASS_Z1 + 0.05)):
                for k in range(16):
                    a = k * math.pi / 8
                    w = 2 * (GLASS_R + 0.05) * math.tan(math.pi / 16) * 1.04
                    node['boxes'].append([round((GLASS_R + 0.03) * math.cos(a), 4), round((GLASS_R + 0.03) * math.sin(a), 4), round((z0 + z1) / 2, 4), 0.1, round(w, 4), round(z1 - z0, 4), 0, 0, round(a, 4), 0, 0.0, 0])
                    node['boxes'].append([round((GLASS_R - 0.2) * math.cos(a), 4), round((GLASS_R - 0.2) * math.sin(a), 4), round((z0 + z1) / 2, 4), 0.36, round(w * 0.85, 4), 0.05, 0, 0, round(a, 4), 3, 0.0, 0])
            n = 16
            return
        for ch in node.get('children', []):
            walk(ch)
    walk(model['root'])
    if n:
        model['bay'] = True
    return n


def spire_beacons(model):
    """2.131: the eight lamps round the Spire's base were rotating beacons (a lamp with a reflector plate at its side,
    spinning). The user wants them fixed and pointing up: the spin is removed and the reflector becomes a dish under
    the lamp with a short hood, so each is an uplight."""
    n = 0
    for node in model['root']['children'][0].get('children', []):
        if str(node.get('anim', '')).startswith('spin:1.2:y:6') and len(node.get('boxes', [])) == 2 and node['boxes'][0][9] == 12:
            node.pop('anim', None)
            lamp = node['boxes'][0]
            node['boxes'] = [lamp,
                             [0, -0.21, 0, 0.46, 0.06, 0.46, 0, 0, 0, 7, 0.0, 0],
                             [0, -0.3, 0, 0.2, 0.14, 0.2, 0, 0, 0, 7, 0.0, 0]]
            n += 1
    return n


def spire_names(model):
    """Rift Spire (2.112): the two crown rings are named for the lens alignment clip."""
    if 'lens' not in model or 'ring' not in model or len(model['root']['children']) < 31:
        return 0
    crown = model['root']['children'][21]['children']
    n = 0
    for k in range(8):
        if crown[4 + k].get('anim', '').startswith('petal') and crown[4 + k].get('name') != 'petal_%d' % k:
            crown[4 + k]['name'] = 'petal_%d' % k
            n += 1
    for k in range(4):
        mast = model['root']['children'][22 + k]['children'][1]
        if mast.get('name') != 'mast_%d' % k:
            mast['name'] = 'mast_%d' % k
            n += 1
    for idx, name in ((13, 'crown_a'), (14, 'crown_b')):
        if crown[idx].get('name') != name:
            crown[idx]['name'] = name
            n += 1
    return n


def back_pedestal(model):
    """
    Rift Destabilizer (2.109.1): with add-on consoles, a second pedestal behind the machine carries the overload
    console. Its model is the front add-on pedestal mirrored front to back, shown under the same "addon:pedestal" key.
    """
    if 'tips' not in model or model.get('ring', 0) >= 3.0:
        return 0
    try:
        holder = model['root']['children'][0]['children'][10]
        front = holder['children'][1]
    except (IndexError, KeyError):
        return 0
    if front.get('show') != 'addon:pedestal' or any(c.get('name') == 'pedestal_back' for c in holder['children']):
        return 0
    boxes = []
    for b in front['boxes']:
        nb = list(b)
        nb[2] = -b[2]
        nb[6] = -b[6]
        nb[8] = -b[8]
        if len(nb) > 11 and nb[11]:
            m = nb[11]
            # swap the -z (bit 2) and +z (bit 3) hidden-face flags
            nb[11] = (m & ~0b1100) | ((m >> 1) & 0b0100) | ((m << 1) & 0b1000)
        boxes.append(nb)
    holder['children'].append({'name': 'pedestal_back', 'pos': [0, 0, 0], 'rot': [0, 0, 0], 'show': 'addon:pedestal', 'boxes': boxes, 'children': []})
    return len(boxes)

PASSES = [('bolts', bolts), ('stairs', open_stairs), ('destab', destab_detail), ('console', gen_console), ('columns', gen_columns), ('struts', spire_struts), ('panel', destab_panel), ('lights', tower_lights), ('wideped', wide_pedestal), ('genstart', gen_startup), ('spirenames', spire_names), ('beacons', spire_beacons), ('gencore', gen_core), ('backped', back_pedestal), ('zfix', zfix), ('sections', destab_sections)]  # spire_shaft: tried in 2.106, too little gain for +1464 boxes

def main(src, dst):
    os.makedirs(dst, exist_ok=True)
    for f in sorted(os.listdir(src)):
        if not f.endswith('.json'):
            continue
        m = json.load(open(os.path.join(src, f)))
        report = {name: p(m) for name, p in PASSES}
        with open(os.path.join(dst, f), 'w') as o:
            json.dump(m, o, separators=(',', ':'))
        print(f, report)

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])

"""Whole-machine collision, read off the machine models (0.3.7.9).

Owner, from his test videos: "You need to refine collision. I'm just walking through beams and things." Until now only
floors, rails and a machine's solid core could be touched; the coil banks, pylon legs, lattice, columns, gate frames and
the rest were drawn and nothing more.

For every machine model this writes src/main/resources/riftwalk_shapes/<model>_body.txt (and <model>_addon_body.txt
where the model is drawn differently when the console add-ons stand its consoles): for each of the four ways the
model can be turned, every block cell that standing geometry passes through and the boxes it fills there, on a grid of
two pixels (an eighth of a block). ModelBody (Java) puts an invisible structure block of kind BODY in each such cell that
is otherwise empty and gives it that shape.

Everything drawn is solid: moving parts where they rest (a gate has a second set for when it is powered and its
capacitor banks stand raised), glass included. Left out: wreckage, parts drawn only with an add-on (they have their own
set), glowing parts, anything smaller than a pixel and a half, a gate's way through, and, over the floors a machine
keeps for walking on (read from a dump of a built machine, tools/walkcells), whatever only hangs at head height.

    # <pose angle>            the angle the renderer turns the model by about Y (Axis.YP), 0 90 180 270
    dx dy dz b b b ...        b = six digits x0 y0 z0 x1 y1 z1, each 0..8 (eighths of a block)

Run it again whenever a model changes:  python3 tools/gen_body_shapes.py
"""
import json, math, os, sys
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
MODELS = ['rift_spire', 'rift_generator', 'rift_destabilizer', 'rift_gate', 'rift_gate_large', 'chrono_loom', 'courier_tube', 'ward_pylon']
G = 8                                   # voxels per block
STILL = ('lift',)                       # node animations small enough to stand in for the part at rest
MOVE_T, MOVE_R = 0.6, 0.2               # a clip that carries a node further than this (blocks, radians) makes it a moving part
FAILING = {'fail', 'break', 'recover', 'misfire'}   # what a part does only as the machine breaks does not make it a moving part
SKIP_NAMES = {'chrono_loom': {'desk'}}   # its desk is stood on any side by the block entity, not with the model

def rx(a): c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def ry(a): c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def rz(a): c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
def rxyz(r): return rx(r[0]) @ ry(r[1]) @ rz(r[2])

def movers(model):
    out = set()
    for cname, clip in (model.get('clips') or {}).items():
        if cname in FAILING:
            continue
        for name, t in clip.get('tracks', {}).items():
            a = np.abs(np.array(t, dtype=float).reshape(-1, 6))
            if a[:, :3].max() > MOVE_T or a[:, 3:].max() > MOVE_R:
                out.add(name)
    return out

# parts a model draws only with (show) or only without (hide) the console add-ons: pedestals and frames for Create
# Controlling consoles, the lab desk. The other "addon:" keys are lamps and switch positions, too small to matter.
STRUCT = {'breakerped', 'breaker', 'breakerframe', 'cc', 'desk', 'pedestal'}

def has_variant(model):
    found = []
    def walk(n):
        for k in ('show', 'hide'):
            v = n.get(k) or ''
            if v.startswith('addon:') and v[6:] in STRUCT: found.append(v)
        for ch in n.get('children', []): walk(ch)
    walk(model['root'])
    return bool(found)

def flatten(model, name, addon=False, pose=None):
    """Every drawn box as (centre, rotation, size), in model space (origin: middle of the controller block's base).
    Moving parts are taken where they rest, or where `pose` ({clip: frame}) holds them.
    addon: as the machine is drawn when the console add-ons stand its consoles (its own desks hidden, their pedestals shown)."""
    glow = model.get('glow_from', 10 ** 9); skip = SKIP_NAMES.get(name, set()); out = []
    mats = model.get('materials') or []
    delta = {}
    for clip, frame in (pose or {}).items():
        for node, t in model['clips'][clip]['tracks'].items():
            a = np.array(t, dtype=float).reshape(-1, 6)
            delta[node] = delta.get(node, np.zeros(6)) + a[min(int(frame), len(a) - 1)]
    def walk(n, R, T):
        show = n.get('show') or ''; hide = n.get('hide') or ''
        if show and not (addon and show.startswith('addon:') and show[6:] in STRUCT):
            return
        if addon and hide.startswith('addon:') and hide[6:] in STRUCT:
            return
        if n.get('name') in skip:
            return
        # 0.3.7.12 (owner: "door to spire control room is blocked"): a door that slides open for whoever walks up to
        # it is not part of the body. Taken at rest (shut) it was a wall across its own doorway
        if str(n.get('anim') or '').startswith('slide'):
            return
        T2 = T + R @ np.array(n.get('pos', [0, 0, 0]), dtype=float); R2 = R @ rxyz(n.get('rot', [0, 0, 0]))
        d = delta.get(n.get('name'))
        if d is not None:
            T2 = T2 + R2 @ d[:3]; R2 = R2 @ rxyz(d[3:])
        for b in n.get('boxes', []):
            if len(b) > 9 and b[9] >= glow and not (b[9] < len(mats) and mats[int(b[9])] == 'glass'):
                continue
            if max(b[3:6]) < 0.09 or sorted(b[3:6])[1] < 0.03:
                continue
            out.append((T2 + R2 @ np.array(b[0:3], dtype=float), R2 @ rxyz(b[6:9]), np.array(b[3:6], dtype=float)))
        for ch in n.get('children', []):
            walk(ch, R2, T2)
    walk(model['root'], np.eye(3), np.zeros(3))
    return out

def voxels(boxes):
    """The set of voxels (eighths of a block, model space, x and z measured from the controller block's corner)."""
    keys = []
    for c, R, s in boxes:
        # a face is rounded to the nearest eighth, not outward: each side is drawn in half a voxel before sampling, so a
        # plinth whose top is at 0.52 is half a block high (a step) and not five eighths (a jump)
        s = np.maximum(s - 1.0 / G, 0.0)
        n = [max(2, int(math.ceil(v / 0.055)) + 1) for v in s]
        # a side drawn in to nothing (a thin plate, a rod) is sampled a hair under its middle: a plate whose middle
        # lies exactly on an eighth goes to the voxel below, flush with the floor it is drawn on, not a lip above it
        ax = [np.linspace(-v / 2, v / 2, k) if v > 2e-3 else np.full(1, -1e-4) for v, k in zip(s, n)]
        p = np.stack(np.meshgrid(*ax, indexing='ij'), -1).reshape(-1, 3) @ R.T + c
        p[:, 0] += 0.5; p[:, 2] += 0.5
        keys.append(np.unique(np.floor(p * G).astype(np.int64), axis=0))
    return np.unique(np.concatenate(keys), axis=0)

def unturn_cell(c, pose):
    """A cell offset as dumped from a machine turned by `pose`, back in the model's own frame."""
    x, y, z = c
    for _ in range((4 - (pose // 90) % 4) % 4):       # YP(90) on cells: x' = z, z' = -x
        x, z = z, -x
    return (x, y, z)

WALK_TOP = {'floor': 8, 'deck': 4, 'step': 8}       # where the feet are, in eighths above the cell's own floor

def load_walk(base):
    """The machine's own blocks, from a /riftwalk body dump of a built one (tools/walkcells/<model>.json): the cells a
    player walks on ({cell: height of the surface in eighths}), its ladders, and every cell that is not air."""
    path = os.path.join(HERE, 'walkcells', base + '.json')
    if not os.path.exists(path):
        return {}, set(), {}
    d = json.load(open(path)); walk = {}; ladders = set(); own = {}
    for x, y, z, block, props in d['blocks']:
        c = unturn_cell((x, y, z), d['pose'])
        kind = block.split(':')[1]
        if block == 'riftwalk:rift_structure':
            kind = props.split('kind=')[1].split(',')[0].rstrip(']')
            if kind in WALK_TOP: walk[c] = WALK_TOP[kind]
        elif 'ladder' in block:
            ladders.add(c)
        elif 'obs_floor' in block or 'threshold' in block:
            walk[c] = 8
        if block != 'riftwalk:rift_body':
            own[c] = kind
    return walk, ladders, own

def headroom(v, walk):
    """Over a floor, deck or step the machine keeps for walking on: take out what hangs between a block and a quarter
    and two blocks over the surface with nothing under it at that height (a cross-brace, a pipe, the underside of a
    cable tray). Rails (a block high), posts and anything standing on the surface stay. Everywhere else nothing is cut."""
    if not walk:
        return v
    lo = v.min(axis=0); hi = v.max(axis=0)
    a = np.zeros(hi - lo + 1, bool); a[v[:, 0] - lo[0], v[:, 1] - lo[1], v[:, 2] - lo[2]] = True
    for (cx, cy, cz), top in walk.items():
        x0 = cx * G - lo[0]; z0 = cz * G - lo[2]; y = cy * G + top - lo[1]          # the surface, in array rows
        if x0 < 0 or z0 < 0 or x0 + G > a.shape[0] or z0 + G > a.shape[2]:
            continue
        b0, b1 = y + 10, min(y + 16, a.shape[1])                                     # the band: 1.25 to 2 blocks up
        if b0 >= a.shape[1] or b0 - 1 < 0:
            continue
        hanging = ~a[x0:x0 + G, b0 - 1, z0:z0 + G]                                   # nothing just under the band
        a[x0:x0 + G, b0:b1, z0:z0 + G] &= ~hanging[:, None, :]
    return np.argwhere(a) + lo

def shaft(v, ladders):
    """0.3.7.12 (owner: "Can't get to the top of the ladder"): a climber's way. Nothing in a ladder's own cells, nor in
    the two cells over the top of a ladder run, where a climber's body is as he comes off it (the stiles that stand
    up past a deck, a cage hoop, a rung drawn past the last ladder block)."""
    if not ladders:
        return v
    clear = set()
    for (cx, cy, cz) in ladders:
        clear.update(((cx, cy, cz), (cx, cy + 1, cz), (cx, cy + 2, cz)))
    keep = np.array([(int(x) >> 3, int(y) >> 3, int(z) >> 3) not in clear for x, y, z in v])
    return v[keep]

def treads(v, own):
    """0.3.7.13 (owner: "we can't walk up the stairs. On the Rift generator, you have to jump up manually"): a stair
    cell's own block is two half-block steps, each just within a walker's reach. A tread drawn an eighth proud of
    it, at the nose of the upper step, made that rise five eighths, which cannot be walked. Nothing stands in the
    first quarter block over a stair cell; rails and stringers beside the stair are still there above that."""
    over = {(c[0], c[1] + 1, c[2]) for c, k in own.items() if k == 'step'}
    if not over:
        return v
    keep = np.array([not ((int(x) >> 3, int(y) >> 3, int(z) >> 3) in over and (int(y) & 7) < 2) for x, y, z in v])
    return v[keep]

def opening(v, model):
    """A gate's way through: nothing in line with its opening, at any depth."""
    cells_ = (model.get('gate') or {}).get('opening')
    if not cells_:
        return v
    open_ = {(int(a), int(r)) for a, r in cells_}
    keep = np.array([(int(x) >> 3, int(y) >> 3) not in open_ for x, y in zip(v[:, 0], v[:, 1])])
    return v[keep]


def turn(v, pose):
    """Voxels after the renderer's turn about Y by `pose` degrees (about the middle of the controller block)."""
    q = (pose // 90) % 4
    x, y, z = v[:, 0] - G // 2, v[:, 1], v[:, 2] - G // 2        # voxel i covers [i, i+1): its mirror is -i-1
    for _ in range(q):                                           # YP(90): x' = z, z' = -x
        x, z = z, -x - 1
    return np.stack([x + G // 2, y, z + G // 2], -1)

def greedy(m):
    out = []; m = m.copy()
    for y in range(G):
        for z in range(G):
            for x in range(G):
                if not m[x, y, z]: continue
                x1 = x
                while x1 + 1 < G and m[x1 + 1, y, z]: x1 += 1
                z1 = z
                while z1 + 1 < G and m[x:x1 + 1, y, z1 + 1].all(): z1 += 1
                y1 = y
                while y1 + 1 < G and m[x:x1 + 1, y1 + 1, z:z1 + 1].all(): y1 += 1
                m[x:x1 + 1, y:y1 + 1, z:z1 + 1] = False
                out.append((x, y, z, x1 + 1, y1 + 1, z1 + 1))
    return out

def cells(v):
    out = {}
    cell = v >> 3; loc = v & 7
    order = np.lexsort((cell[:, 2], cell[:, 1], cell[:, 0]))
    cell, loc = cell[order], loc[order]
    cut = np.flatnonzero(np.any(np.diff(cell, axis=0) != 0, axis=1)) + 1
    for a, b in zip(np.r_[0, cut], np.r_[cut, len(cell)]):
        if b - a < 2:
            continue
        m = np.zeros((G, G, G), bool); l = loc[a:b]; m[l[:, 0], l[:, 1], l[:, 2]] = True
        if m.sum() >= G ** 3 * 0.94:
            bx = [(0, 0, 0, G, G, G)]
        else:
            bx = greedy(m)
            if len(bx) > 20:                                    # too fussy for a collision shape: a quarter-block grid
                c = m.reshape(4, 2, 4, 2, 4, 2).any(axis=(1, 3, 5)).repeat(2, 0).repeat(2, 1).repeat(2, 2)
                bx = greedy(c)
        out[tuple(int(k) for k in cell[a])] = bx
    return out

# machines that are drawn differently while they run: {suffix: pose}. The block entity picks the one that fits (ModelBody.Spec).
POSES = {'rift_gate': {'': None, '_on': {'power': 100}}, 'rift_gate_large': {'': None, '_on': {'power': 100}}}

def main():
    os.makedirs(os.path.join(RES, 'riftwalk_shapes'), exist_ok=True)
    for base in MODELS:
        model = json.load(open(os.path.join(RES, 'assets', 'riftwalk', 'machine', base + '.json')))
        walk, ladders, own = load_walk(base)
        for addon in ((False, True) if has_variant(model) else (False,)):
            for suffix, pose in POSES.get(base, {'': None}).items():
                boxes = flatten(model, base, addon, pose); v0 = voxels(boxes); full = len(v0)
                v0 = treads(shaft(opening(headroom(v0, walk), model), ladders), own); lines = []; n = 0
                name = base + ('_addon' if addon else '') + suffix
                for turn_ in (0, 90, 180, 270):
                    c = cells(turn(v0, turn_)); n = len(c)
                    lines.append('# %d' % turn_)
                    for (dx, dy, dz), bx in sorted(c.items()):
                        lines.append('%d %d %d %s' % (dx, dy, dz, ' '.join('%d%d%d%d%d%d' % b for b in bx)))
                path = os.path.join(RES, 'riftwalk_shapes', name + '_body.txt')
                open(path, 'w').write('\n'.join(lines) + '\n')
                if base == 'chrono_loom' and not addon and not suffix:
                    # 0.3.7.16 (CurseForge issue 3: the Loom's console has the wrong hitbox): the Loom's desk is drawn on
                    # whichever side the block entity stood it, so it gets a body of its own for each side: the model
                    # without the desk, plus the desk turned as the renderer turns it (YP by -deskSide.toYRot())
                    keep = SKIP_NAMES.pop(base); desk_and_all = voxels(flatten(model, base, addon, pose)); SKIP_NAMES[base] = keep
                    rest = set(map(tuple, voxels(boxes)))
                    desk = np.array([t for t in map(tuple, desk_and_all) if t not in rest], dtype=int).reshape(-1, 3)
                    for d in (0, 90, 180, 270):
                        both = np.concatenate([v0, turn(desk, d)]) if len(desk) else v0
                        both = np.unique(both, axis=0)
                        dl = []
                        for turn_ in (0, 90, 180, 270):
                            dl.append('# %d' % turn_)
                            for (dx, dy, dz), bx in sorted(cells(turn(both, turn_)).items()):
                                dl.append('%d %d %d %s' % (dx, dy, dz, ' '.join('%d%d%d%d%d%d' % b for b in bx)))
                        open(os.path.join(RES, 'riftwalk_shapes', '%s_d%d_body.txt' % (base, d)), 'w').write('\n'.join(dl) + '\n')
                    print('%-24s desk %d voxels, four sides' % (base, len(desk)))
                drawn = set(cells(v0).keys())
                bare = sorted(c for c, k in own.items() if k == 'solid' and c not in drawn)
                print('%-24s %5d boxes  %7d voxels (%d cut)  %5d cells  %4d KB  walk cells %d  solid cells with nothing drawn %d' % (
                    name, len(boxes), len(v0), full - len(v0), n, os.path.getsize(path) // 1024, len(walk), len(bare)))

if __name__ == '__main__':
    main()

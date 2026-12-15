#!/usr/bin/env python3
"""
Z-fighting check for a machine model (2.154). Two faces flicker in game when they lie in the same plane, face the
same way, overlap, and the overlap can be seen. This flattens the model to world space (node and box rotations
included, so octagons built from turned boxes are covered), finds every such pair across all nodes, and tests
whether the overlap is exposed (a point just off the surface that is inside no other box).

  python3 tools/zfight_check.py MODEL.json                  report
  python3 tools/zfight_check.py MODEL.json --fix OUT.json   push the smaller face of each pair out a hair, write OUT

Both look at the model at rest and in every pose it is HELD in (the table below, by file name: a loaded tube, a
pylon in the ring, a wreck). A pose is a list of clip=frame, as tools/pose_model.py takes. Poses a part only
passes through are not looked at. This is the last step of building a model: model script, clip_author.py, then
this with --fix, then copy to the machine folder. tools/bug_screen.py runs the report (check 9).

--fix works in each box's own frame: the face is moved outward by level x 0.006, where overlapping faces in one
plane get different levels. The thicker box (measured through the face) stays where it is and the thinner one is
moved out over it, so a cap, flange, stripe or inlay ends up on top of the body it lies on; between boxes of one
thickness the larger face stays. LOOK at a before and after render when two different materials were involved:
the rule picks a winner, it does not know what was meant.
"""
import json, math, sys
import numpy as np

# the poses each machine stays in (besides the pose it is authored in)
HELD = {
    'courier_tube': ['load=100', 'load=100 petals=100', 'catch=206', 'misfire=60', 'load=100 misfire=60'],
    'ward_pylon': ['link=0', 'link=100', 'link=100 intruders=20', 'link=100 hold=10', 'link=100 trip=40', 'link=100 hold=10 burn=40', 'link=0 mend=40'],
    'chrono_loom': ['spin=100', 'spin=100 weave=100', 'spin=100 weave=100 hold=40', 'fail=139'],
    # 2.163: powered; linked; open with the way clear (arms in the hold pose, booms raised); the same easing off; the
    # same with SAFETY off; open with the way still shut; the wreck (break = 80 on its four base clips)
    'rift_gate': ['power=100', 'power=100 link=240', 'power=100 link=240 open=240 clear=30', 'power=100 link=240 open=240 clear=30 vent=20',
                  'power=100 link=240 open=240 clear=30 safety=10', 'power=100 link=240 open=240',
                  'power=100 link=240 open=240 safety=10 break=80'],
    # 2.170: the supersized gate holds the same poses (its own clips, the same names and frame counts)
    'rift_gate_large': ['power=100', 'power=100 link=240', 'power=100 link=240 open=240 clear=30', 'power=100 link=240 open=240 clear=30 vent=20',
                        'power=100 link=240 open=240 clear=30 safety=10', 'power=100 link=240 open=240',
                        'power=100 link=240 open=240 safety=10 break=80'],
}

STEP = 0.006        # clear of the depth buffer's grain out to about 70 blocks
ZF_SLACK = 0.35     # 2.170: how far apart two faces' corner boxes may be and still be compared (see find)
FACEBIT = {(1, 1): 0, (1, -1): 1, (2, -1): 2, (2, 1): 3, (0, -1): 4, (0, 1): 5}

def rot_xyz(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
    Y = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
    Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
    return X @ Y @ Z

def tr(x, y, z):
    M = np.eye(4); M[:3, 3] = (x, y, z); return M

def flatten(root, clips=None, pose=''):
    """[(matrix 4x4 box frame to world, box list, node path)], the clips of a pose added as Clips.apply does in game."""
    out = []
    spec = []
    for a in pose.split():
        cn, fr = a.split('=')
        if clips and cn in clips:
            spec.append((clips[cn], float(fr)))
    def walk(n, M, path):
        M = M @ tr(*n['pos']) @ rot_xyz(*n['rot'])
        d = np.zeros(6)
        for clip, frame in spec:
            t = clip['tracks'].get(n.get('name'))
            if t:
                f = max(0.0, min(clip['frames'] - 1, frame)); f0 = int(f); f1 = min(clip['frames'] - 1, f0 + 1); k = f - f0
                d += (1 - k) * np.array(t[f0 * 6:f0 * 6 + 6]) + k * np.array(t[f1 * 6:f1 * 6 + 6])
        if d.any():
            M = M @ tr(*d[:3]) @ rot_xyz(*d[3:])
        name = path + (n.get('name') or '')
        for b in n['boxes']:
            out.append((M @ tr(*b[:3]) @ rot_xyz(*b[6:9]), b, name))
        for c in n['children']:
            walk(c, M, name + '/')
    walk(root, np.eye(4), '')
    return out

def faces(boxes):
    F = []
    for bi, (M, b, name) in enumerate(boxes):
        h = np.array(b[3:6]) / 2
        mask = b[11] if len(b) > 11 else 0
        for ax in range(3):
            o = [k for k in range(3) if k != ax]
            for sg in (1, -1):
                if mask & (1 << FACEBIT[(ax, sg)]):
                    continue
                n = M[:3, ax] * sg
                c = M[:3, 3] + n * h[ax]
                u, v = M[:3, o[0]], M[:3, o[1]]
                poly = [c + su * u * h[o[0]] + sv * v * h[o[1]] for su, sv in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
                F.append({'box': bi, 'ax': ax, 'sg': sg, 'n': n, 'd': float(n @ c), 'poly': poly, 'area': 4 * h[o[0]] * h[o[1]], 'thick': 2 * h[ax],
                          'lo': np.min(poly, axis=0), 'hi': np.max(poly, axis=0)})
    return F

def clip(subject, clipper):
    """Sutherland-Hodgman, 2D convex polygons (clipper any winding)."""
    def area(p):
        return 0.5 * sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p)))
    if area(clipper) < 0:
        clipper = clipper[::-1]
    out = subject
    for i in range(len(clipper)):
        a, b = clipper[i], clipper[(i + 1) % len(clipper)]
        inp, out = out, []
        if not inp:
            break
        def side(p):
            return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])
        for j in range(len(inp)):
            p, q = inp[j], inp[(j + 1) % len(inp)]
            sp, sq = side(p), side(q)
            if sp >= 0:
                out.append(p)
            if (sp >= 0) != (sq >= 0):
                t = sp / (sp - sq)
                out.append((p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])))
    return out, (abs(area(out)) if len(out) >= 3 else 0.0)

def find(boxes, min_area=0.0015):
    F = faces(boxes)
    inv = [np.linalg.inv(M) for M, _, _ in boxes]
    half = [np.array(b[3:6]) / 2 for _, b, _ in boxes]
    lo = np.array([np.min([(M @ np.array([sx * b[3], sy * b[4], sz * b[5], 1.0]))[:3] for sx in (-.5, .5) for sy in (-.5, .5) for sz in (-.5, .5)], axis=0) for M, b, _ in boxes])
    hi = np.array([np.max([(M @ np.array([sx * b[3], sy * b[4], sz * b[5], 1.0]))[:3] for sx in (-.5, .5) for sy in (-.5, .5) for sz in (-.5, .5)], axis=0) for M, b, _ in boxes])
    def inside_any(p, skip):
        if p[1] < 0.0:
            return True          # under the floor the machine stands on
        cand = np.nonzero(np.all((lo <= p + 1e-6) & (hi >= p - 1e-6), axis=1))[0]
        for k in cand:
            if k in skip:
                continue
            q = inv[k] @ np.array([p[0], p[1], p[2], 1.0])
            if np.all(np.abs(q[:3]) <= half[k] - 1e-5):
                return True
        return False
    # bucket by normal and plane offset
    buckets = {}
    for i, f in enumerate(F):
        key = (round(f['n'][0], 2), round(f['n'][1], 2), round(f['n'][2], 2), round(f['d'] / 0.004))
        buckets.setdefault(key, []).append(i)
    pairs = []
    seen = set()
    for key, L in list(buckets.items()):
        near = list(L)
        for dk in (-1, 1):
            near += buckets.get(key[:3] + (key[3] + dk,), [])
        for i in L:
            for j in near:
                if j <= i or (i, j) in seen:
                    continue
                seen.add((i, j))
                a, b = F[i], F[j]
                if a['box'] == b['box'] or a['n'] @ b['n'] < 0.9995 or abs(a['d'] - b['d']) > 0.0015:
                    continue
                # 2.170 (speed only): two faces whose corners' boxes are apart by more than either can lean (normals
                # within 1.8 degrees, faces up to 10 long) cannot overlap in the plane; the result is the same
                if np.any(a['lo'] > b['hi'] + ZF_SLACK) or np.any(b['lo'] > a['hi'] + ZF_SLACK):
                    continue
                n = a['n']
                u = np.cross(n, [0, 1, 0] if abs(n[1]) < 0.9 else [1, 0, 0]); u /= np.linalg.norm(u)
                v = np.cross(n, u)
                pa = [(float(p @ u), float(p @ v)) for p in a['poly']]
                pb = [(float(p @ u), float(p @ v)) for p in b['poly']]
                poly, ar = clip(pa, pb)
                if ar < min_area:
                    continue
                # exposed? sample the overlap, a hair off the surface
                cx = sum(p[0] for p in poly) / len(poly); cy = sum(p[1] for p in poly) / len(poly)
                samples = [(cx, cy)] + [((p[0] * 0.8 + cx * 0.2), (p[1] * 0.8 + cy * 0.2)) for p in poly]
                shown = 0
                for s in samples:
                    P = u * s[0] + v * s[1] + n * (a['d'] + 0.012)
                    if not inside_any(P, ()):
                        shown += 1
                if shown:
                    pairs.append((i, j, ar, shown / len(samples), u * cx + v * cy + n * a['d']))
    return F, pairs

def poses_of(path):
    import os
    return [''] + HELD.get(os.path.basename(path).rsplit('.', 1)[0], [])

def report(model, label='', poses=('',)):
    """Prints one line per pose; returns (boxes, faces, pairs) of the worst pose and the total."""
    worst, total = None, 0
    for pose in poses:
        boxes = flatten(model['root'], model.get('clips'), pose)
        F, pairs = find(boxes)
        total += len(pairs)
        print('%s%-34s %d boxes, %d coplanar overlapping pairs that can be seen' % (label, pose or '(at rest)', len(boxes), len(pairs)))
        if worst is None or len(pairs) > len(worst[2]):
            worst = (boxes, F, pairs)
    return worst + (total,)

def fix(model, rounds=8, poses=('',)):
    total = 0
    for _ in range(rounds):
        moved = 0
        for pose in poses:
            moved += fix_once(model, pose)
        total += moved
        if not moved:
            break
    return total

def fix_once(model, pose):
    total = 0
    for _ in range(1):
        boxes = flatten(model['root'], model.get('clips'), pose)
        F, pairs = find(boxes)
        if not pairs:
            break
        # colour each plane's overlap graph: overlapping faces get different levels, largest face first (level 0)
        adj = {}
        for i, j, ar, sh, c in pairs:
            adj.setdefault(i, set()).add(j); adj.setdefault(j, set()).add(i)
        level = {}
        for i in sorted(adj, key=lambda k: (-round(F[k]['thick'], 3), -F[k]['area'], k)):
            used = {level[j] for j in adj[i] if j in level}
            l = 0
            while l in used:
                l += 1
            level[i] = l
        mixed = fix_once.__dict__.setdefault('mixed', {})
        for i in level:
            for j in adj[i]:
                mi, mj = boxes[F[i]['box']][1][9], boxes[F[j]['box']][1][9]
                if level[i] > level[j] and mi != mj:
                    mixed[(mi, mj)] = mixed.get((mi, mj), 0) + 1
        for i, l in level.items():
            if l == 0:
                continue
            f = F[i]
            b = boxes[f['box']][1]
            d = STEP * l
            ax, sg = f['ax'], f['sg']
            # grow the box on that side, in its own frame: the centre moves half the growth along its local axis
            R = rot_xyz(*b[6:9])[:3, :3]
            shift = R[:, ax] * sg * d / 2
            b[3 + ax] = round(b[3 + ax] + d, 4)
            for k in range(3):
                b[k] = round(b[k] + float(shift[k]), 4)
            total += 1
    return total

if __name__ == '__main__':
    model = json.load(open(sys.argv[1]))
    poses = poses_of(sys.argv[1])
    if '--fix' in sys.argv:
        out = sys.argv[sys.argv.index('--fix') + 1]
        poses = poses_of(out) if len(poses_of(out)) > len(poses) else poses
        report(model, 'before: ', poses)
        n = fix(model, poses=poses)
        print('%d faces moved' % n)
        boxes, F, pairs, total = report(model, 'after:  ', poses)
        json.dump(model, open(out, 'w'))
    else:
        boxes, F, pairs, total = report(model, '', poses)
    print('TOTAL', total)
    if '--fix' in sys.argv and getattr(fix_once, 'mixed', None):
        print('different materials decided (on top / under: faces):')
        for k, v in sorted(fix_once.mixed.items(), key=lambda kv: -kv[1]):
            print('   mat %d over mat %d: %d' % (k[0], k[1], v))
    by = {}
    for i, j, ar, sh, c in sorted(pairs, key=lambda p: -p[2]):
        a, b = boxes[F[i]['box']], boxes[F[j]['box']]
        k = (a[2], b[2], tuple(round(float(x), 1) for x in F[i]['n']))
        by.setdefault(k, []).append((ar, c, a[1][9], b[1][9]))
    for k, L in sorted(by.items(), key=lambda kv: -sum(x[0] for x in kv[1]))[:40]:
        ar, c, ma, mb = L[0]
        print('  %-28s x %-28s n=%s  %d pairs, area %.2f, e.g. at (%.2f, %.2f, %.2f) mats %d/%d' % (k[0][-28:], k[1][-28:], k[2], len(L), sum(x[0] for x in L), c[0], c[1], c[2], ma, mb))

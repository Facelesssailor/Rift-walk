"""
2.148: bake a pose into a machine model, so a moment of an animation can be looked at in Blender (machine_blend.py
only draws the rest pose).
    python3 tools/pose_model.py MODEL.json OUT.json [clip=frame[*weight] ...] [spin name=radians ...] [hide name ...] [rot name=rx,ry,rz ...]
  clip=frame        add that clip's transform for every node it has a track for, at that frame (weight 1)
  spin name=rad     turn the named node about its own Y axis (what the renderers do in code)
  rot name=rx,ry,rz extra rotation on the named node, radians, XYZ order (e.g. open the Loom's claws: rot claw_0=0,0,-0.8)
  hide name         leave the named node (and its children) out
The clip transform goes after the node's own position and rotation, as Clips.apply does in game.
"""
import json, math, sys
import numpy as np

def rot(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx.real]]) if False else np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return X @ Y @ Z

def euler_xyz(R):
    """Inverse of rot(): R = Rx @ Ry @ Rz."""
    sy = max(-1.0, min(1.0, R[0, 2]))
    ry = math.asin(sy)
    if abs(sy) < 0.99999:
        rx = math.atan2(-R[1, 2], R[2, 2]); rz = math.atan2(-R[0, 1], R[0, 0])
    else:
        rx = math.atan2(R[2, 1], R[1, 1]); rz = 0.0
    return rx, ry, rz

def main(argv):
    model = json.load(open(argv[0]))
    clips, spins, hides, rots = [], {}, set(), {}
    i = 2
    while i < len(argv):
        a = argv[i]
        if a == 'spin':
            n, v = argv[i + 1].split('='); spins[n] = float(v); i += 2
        elif a == 'hide':
            hides.add(argv[i + 1]); i += 2
        elif a == 'rot':
            n, v = argv[i + 1].split('='); rots[n] = [float(q) for q in v.split(',')]; i += 2
        else:
            n, v = a.split('=')
            w = 1.0
            if '*' in v:
                v, w = v.split('*'); w = float(w)
            clips.append((n, float(v), w)); i += 1
    def walk(node):
        node['children'] = [c for c in node.get('children', []) if c.get('name') not in hides]
        name = node.get('name')
        d = np.zeros(6)
        for cn, frame, w in clips:
            clip = model.get('clips', {}).get(cn)
            t = clip and clip['tracks'].get(name)
            if not t:
                continue
            f = max(0.0, min(clip['frames'] - 1, frame)); f0 = int(f); f1 = min(clip['frames'] - 1, f0 + 1); k = f - f0
            d += w * ((1 - k) * np.array(t[f0 * 6:f0 * 6 + 6]) + k * np.array(t[f1 * 6:f1 * 6 + 6]))
        R = rot(*node.get('rot', [0, 0, 0]))
        pos = np.array(node.get('pos', [0, 0, 0]), float) + R @ d[:3]
        R = R @ rot(d[3], d[4], d[5])
        if name in spins:
            R = R @ rot(0, spins[name], 0)
        if name in rots:
            R = R @ rot(*rots[name])
        node['pos'] = [round(float(v), 5) for v in pos]
        node['rot'] = [round(float(v), 5) for v in euler_xyz(R)]
        for c in node['children']:
            walk(c)
    walk(model['root'])
    model.pop('clips', None)
    json.dump(model, open(argv[1], 'w'))

if __name__ == '__main__':
    main(sys.argv[1:])

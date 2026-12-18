"""Can a player still get about? A walk over a machine's body voxels (tools/gen_body_shapes.py), as a player would:
0.6 wide, 1.8 tall, steps up half a block, drops any distance. Prints which targets (model block coords, any height)
can be reached from outside the machine at ground level. The machine's own floors, ladders and core are not in this:
it answers only "does the body by itself wall anything off"."""
import json, sys, os, numpy as np
from collections import deque
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_body_shapes as g
def audit(name, targets, R=16, H=8):
    model = json.load(open(os.path.join(g.RES, 'assets', 'riftwalk', 'machine', name + '.json')))
    v = g.opening(g.headroom(g.voxels(g.flatten(model, name)), g.load_walk(name)[0]), model)
    N = R * 16; NY = H * 8
    occ = np.zeros((N, NY + 24, N), bool)
    x = v[:, 0] + N // 2; y = v[:, 1]; z = v[:, 2] + N // 2
    ok = (x >= 0) & (x < N) & (z >= 0) & (z < N) & (y >= 0) & (y < NY + 24)
    occ[x[ok], y[ok], z[ok]] = True
    # blocked[x, y, z]: a player whose feet are at voxel height y, centred on voxel (x, z), overlaps the body
    wide = np.zeros_like(occ)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            wide |= np.roll(np.roll(occ, dx, 0), dz, 2)
    blocked = np.zeros((N, NY, N), bool)
    for dy in range(15):
        blocked |= wide[:, dy:dy + NY, :]
    # ground under the feet: the floor (y = 0) or body just below, anywhere under the footprint
    floor = np.zeros((N, NY, N), bool); floor[:, 0, :] = True; floor[:, 1:, :] |= wide[:, 0:NY - 1, :]
    stand = ~blocked & floor
    seen = np.zeros_like(stand); q = deque([(2, 0, 2)]); seen[2, 0, 2] = True
    while q:
        x, y, z = q.popleft()
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            X, Z = x + a, z + b
            if not (0 <= X < N and 0 <= Z < N): continue
            for Y in range(min(NY - 1, y + 4), -1, -1):       # up to half a block up, or down as far as it goes
                if Y > y and blocked[x, y:Y + 1, z].any(): continue      # head room to rise before stepping on
                if stand[X, Y, Z]:
                    if not seen[X, Y, Z]: seen[X, Y, Z] = True; q.append((X, Y, Z))
                    break
                if blocked[X, Y, Z] and Y <= y: break
    out = []
    for t in targets:
        cx = int((t[0] + 0.5) * 8) + N // 2; cz = int((t[1] + 0.5) * 8) + N // 2
        w = seen[cx - 5:cx + 6, :, cz - 5:cz + 6]
        ys = sorted(set((np.nonzero(w)[1] / 8).tolist()))
        out.append((t, bool(w.any()), ys[:6]))
    return out
if __name__ == '__main__':
    for name, targets, R in (
        ('rift_spire', [(0, -5), (1, -5), (-1, -5), (0, 10), (0, 12), (5, 5), (-5, 5), (0, 8)], 16),
        ('rift_generator', [(3.5, 0), (4.8, 0), (0, 5), (0, -5), (3, 3), (-3, -3), (0, -10), (0, 7)], 18),
        ('rift_destabilizer', [(0, 2), (0, -2), (2, 0), (-2, 0)], 8),
        ('chrono_loom', [(0, 6), (6, 0), (0, -6), (-6, 0), (0, 4), (4, 0)], 12),
        ('courier_tube', [(0, 2), (0, -2), (3, 0), (-3, 0)], 8),
        ('rift_gate', [(0, 2), (0, -2), (-6, 3), (6, 3)], 12),
        ('rift_gate_large', [(0, 4), (0, -4), (-12, 6), (12, 6)], 20)):
        for t, ok, ys in audit(name, targets, R):
            print('%-18s %-12s %s  feet at %s' % (name, t, 'reached' if ok else 'NOT REACHED', ys))

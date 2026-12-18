"""Rail and walkway shapes for the Rift Spire's three catwalks, read off the model itself.

The Spire's catwalks are drawn as octagons with a rail round the outside. Blocks are square, so until 0.3.7.7 the plates
and rails you could touch were a stair-stepped guess at that octagon: the rail you bumped into sat up to half a block from
the rail you could see, and on the slanted sides it did not follow it at all.

This reads rift_spire.json, finds each catwalk's plate and its top rail (straight and slanted bars alike), and writes,
for every block cell they pass through, the boxes that match them, to src/main/resources/riftwalk_shapes/rift_spire.json:

    { "south": [ [dx, dy, dz, "plate"|"rail", [outline boxes], [collision boxes]], ... ], "west": ..., ... }

Boxes are [x0, y0, z0, x1, y1, z1] in pixels inside the cell. A rail's outline stops at the visible top bar; its collision
goes a block and a half up, as a vanilla fence's does. Run it again whenever the Spire's model changes.
"""
import json, math, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, '..', 'src', 'main', 'resources')
PLATE_TOPS = (19, 31, 43)          # the three catwalks: plate tops, in blocks above the controller's base
def rx(a): c, s = math.cos(a), math.sin(a); return [[1, 0, 0], [0, c, -s], [0, s, c]]
def ry(a): c, s = math.cos(a), math.sin(a); return [[c, 0, s], [0, 1, 0], [-s, 0, c]]
def rz(a): c, s = math.cos(a), math.sin(a); return [[c, -s, 0], [s, c, 0], [0, 0, 1]]
def mm(a, b): return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
def mv(m, v): return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]
def rxyz(r): return mm(mm(rx(r[0]), ry(r[1])), rz(r[2]))
def flatten(root, yrot_deg):
    """Every box as (centre, rotation matrix, size), placed as RiftSpireRenderer places it for a facing."""
    out = []
    def walk(n, R, T):
        if n.get('show') == 'wreck': return
        T2 = [T[i] + mv(R, n.get('pos', [0, 0, 0]))[i] for i in range(3)]; R2 = mm(R, rxyz(n.get('rot', [0, 0, 0])))
        for b in n.get('boxes', []):
            out.append(([T2[i] + mv(R2, b[0:3])[i] for i in range(3)], mm(R2, rxyz(b[6:9])), b[3:6]))
        for ch in n.get('children', []): walk(ch, R2, T2)
    walk(root, ry(math.radians(-yrot_deg)), [0.5, 0.0, 0.5])
    return out
N = 16; LO = -10; W = 21 * N      # raster: 1 px, x and z from -10 to +11 blocks
def px(v): return int(math.floor((v - LO) * N))
def rects(cellmask):
    """Greedy rectangles over a 16x16 boolean cell."""
    m = [row[:] for row in cellmask]; out = []
    for z in range(16):
        for x in range(16):
            if not m[z][x]: continue
            x1 = x
            while x1 + 1 < 16 and m[z][x1 + 1]: x1 += 1
            z1 = z
            while z1 + 1 < 16 and all(m[z1 + 1][k] for k in range(x, x1 + 1)): z1 += 1
            for zz in range(z, z1 + 1):
                for xx in range(x, x1 + 1): m[zz][xx] = False
            out.append((x, z, x1 + 1, z1 + 1))
    return out
LEAKS = {}
def leak(plate, rail):
    """Walk from the plate without crossing a rail pixel: where can you step off the plate's edge? Returns the edge pixels."""
    seen = set(); out = []
    st = [(x, z) for z in range(W) for x in range(W) if plate[z][x] and not rail[z][x]][:1]
    seen.update(st)
    while st:
        x, z = st.pop()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            X, Z = x + dx, z + dz
            if not (0 <= X < W and 0 <= Z < W) or (X, Z) in seen or rail[Z][X]: continue
            if not plate[Z][X]:
                out.append((X, Z)); continue
            seen.add((X, Z)); st.append((X, Z))
    return out
def build(root, yrot):
    boxes = flatten(root, yrot); cells = []
    for top in PLATE_TOPS:
        plate = [[False] * W for _ in range(W)]; rail = [[False] * W for _ in range(W)]; bar_top = top + 1.1
        for (c, R, sz) in boxes:
            axes = [[R[0][i], R[1][i], R[2][i]] for i in range(3)]          # the box's own x, y, z in the world
            # ---- plate: a thin slab lying flat, its top at the catwalk's level
            flat = [i for i in range(3) if abs(axes[i][1]) > 0.95]
            if flat and sz[flat[0]] <= 0.3 and abs(c[1] + sz[flat[0]] / 2 - top) <= 0.2:
                a, b = [i for i in range(3) if i != flat[0]]
                if sz[a] * sz[b] >= 0.05:
                    na, nb = max(2, int(sz[a] * N * 2)), max(2, int(sz[b] * N * 2))
                    for i in range(na + 1):
                        for j in range(nb + 1):
                            u, v = (i / na - 0.5) * sz[a], (j / nb - 0.5) * sz[b]
                            x = c[0] + axes[a][0] * u + axes[b][0] * v; z = c[2] + axes[a][2] * u + axes[b][2] * v
                            if 0 <= px(x) < W and 0 <= px(z) < W: plate[px(z)][px(x)] = True
            # ---- top rail: a long thin bar lying level, about 1.1 blocks above the plate
            long = max(range(3), key=lambda i: sz[i]); others = [i for i in range(3) if i != long]
            if sz[long] >= 0.8 and all(sz[i] <= 0.2 for i in others) and abs(axes[long][1]) < 0.2:
                t = c[1] + 0.5 * sum(abs(axes[i][1]) * sz[i] for i in range(3))
                if top + 0.95 <= t <= top + 1.3:
                    bar_top = max(bar_top, t); n = max(2, int(sz[long] * N * 3))
                    for i in range(n + 1):
                        u = (i / n - 0.5) * sz[long]
                        x = c[0] + axes[long][0] * u; z = c[2] + axes[long][2] * u
                        for ox in (-1, 0):                                   # two pixels thick
                            for oz in (-1, 0):
                                X, Z = px(x) + ox + (1 if (x * N) % 1 >= 0.5 else 0), px(z) + oz + (1 if (z * N) % 1 >= 0.5 else 0)
                                if 0 <= X < W and 0 <= Z < W: rail[Z][X] = True
        # close 2 px gaps in the plate (it is drawn as panels with seams)
        for _ in range(2):
            g = [row[:] for row in plate]
            for z in range(1, W - 1):
                for x in range(1, W - 1):
                    if not g[z][x] and (g[z][x - 1] or g[z][x + 1] or g[z - 1][x] or g[z + 1][x]): plate[z][x] = True
        for _ in range(2):
            g = [row[:] for row in plate]
            for z in range(1, W - 1):
                for x in range(1, W - 1):
                    if g[z][x] and not (g[z][x - 1] and g[z][x + 1] and g[z - 1][x] and g[z + 1][x]): plate[z][x] = False
        seen = [[False] * W for _ in range(W)]; best = []
        for z0 in range(W):
            for x0 in range(W):
                if plate[z0][x0] and not seen[z0][x0]:
                    comp = []; st = [(x0, z0)]; seen[z0][x0] = True
                    while st:
                        x, z = st.pop(); comp.append((x, z))
                        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                            X, Z = x + dx, z + dz
                            if 0 <= X < W and 0 <= Z < W and plate[Z][X] and not seen[Z][X]: seen[Z][X] = True; st.append((X, Z))
                    if len(comp) > len(best): best = comp
        plate = [[False] * W for _ in range(W)]
        for (x, z) in best: plate[z][x] = True
        LEAKS[(yrot, top)] = leak(plate, rail)
        oh = min(24, int(math.ceil((bar_top - top) * N)))                   # the outline stops at the visible top bar
        for cz in range(W // N):
            for cx in range(W // N):
                pm = [[plate[cz * N + j][cx * N + i] for i in range(N)] for j in range(N)]
                rm = [[rail[cz * N + j][cx * N + i] for i in range(N)] for j in range(N)]
                if sum(map(sum, pm)) >= 8:
                    r = [[x0, 14, z0, x1, 16, z1] for (x0, z0, x1, z1) in rects(pm)]
                    cells.append([cx + LO, top - 1, cz + LO, 'plate', r, r])
                if sum(map(sum, rm)) >= 2:
                    rr = rects(rm)
                    cells.append([cx + LO, top, cz + LO, 'rail', [[x0, 0, z0, x1, oh, z1] for (x0, z0, x1, z1) in rr], [[x0, 0, z0, x1, 24, z1] for (x0, z0, x1, z1) in rr]])
    return cells
if __name__ == '__main__':
    root = json.load(open(os.path.join(SRC, 'assets', 'riftwalk', 'machine', 'rift_spire.json')))['root']
    out = {f: build(root, y) for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270))}
    os.makedirs(os.path.join(SRC, 'riftwalk_shapes'), exist_ok=True)
    p = os.path.join(SRC, 'riftwalk_shapes', 'rift_spire.json')
    json.dump(out, open(p, 'w'), separators=(',', ':'))
    for f, c in out.items():
        print(f, len([x for x in c if x[3] == 'plate']), 'plate cells,', len([x for x in c if x[3] == 'rail']), 'rail cells,', sum(len(x[5]) for x in c), 'boxes')
    print('wrote', os.path.relpath(p), os.path.getsize(p), 'bytes')
    for (yrot, top), L in sorted(LEAKS.items()):
        if yrot != 0: continue
        outer = sorted(set((round((x / N + LO) * 2) / 2, round((z / N + LO) * 2) / 2) for (x, z) in L if math.hypot(x / N + LO - 0.5, z / N + LO - 0.5) > 3.0))
        print(f'catwalk {top}: plate edge reachable without crossing a rail, away from the column: {len(outer)} half-block spots', outer[:24])

    if '--show' in sys.argv:
        for top in PLATE_TOPS:
            P = {(c[0], c[2]): c for c in out['south'] if c[3] == 'plate' and c[1] == top - 1}; Rl = {(c[0], c[2]): c for c in out['south'] if c[3] == 'rail' and c[1] == top}
            print('catwalk', top)
            for z in range(-7, 9):
                for half in (0, 8):
                    row = ''
                    for x in range(-7, 8):
                        for hx in (0, 8):
                            def on(c, x=x, z=z, hx=hx, half=half):
                                return c is not None and any(b[0] < hx + 8 and b[3] > hx and b[2] < half + 8 and b[5] > half for b in c[5])
                            row += 'R' if on(Rl.get((x, z))) else ('#' if on(P.get((x, z))) else '.')
                    print('  ', row)

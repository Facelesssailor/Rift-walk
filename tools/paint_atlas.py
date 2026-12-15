"""
Repaints the hard-surface tiles (0-9) of the machine atlas, textures/entity/rift_generator_atlas.png.

Each tile covers one block face (or a quarter of one on thin parts), so every tile is drawn as a panel: a 1 px
bevel (lit top-left edge, shaded bottom-right edge), a seam, surface grain, wear on the edges and grime pooling
low. Mean colours stay close to the originals so nothing changes hue in game; the dark metals are lifted a
little so their shapes read under Minecraft's flat lighting. Tiles 10 and up (glows, screen, glass, Spire
specials) are copied unchanged.

  python3 paint_atlas.py IN.png OUT.png
"""
import sys
import numpy as np
from PIL import Image

N = 32

def rng(seed):
    return np.random.default_rng(seed)

def noise(seed, scale=1.0, blur=0):
    r = rng(seed).normal(0, 1, (N, N))
    for _ in range(blur):
        r = (r + np.roll(r, 1, 0) + np.roll(r, -1, 0) + np.roll(r, 1, 1) + np.roll(r, -1, 1)) / 5
    r = r / (r.std() + 1e-9)
    return r * scale

def grain_h(seed, scale):
    """Brushed grain running across the tile."""
    r = rng(seed)
    rows = r.normal(0, 1, (N, 1)) * 0.7
    streak = r.normal(0, 1, (N, N))
    streak = (streak + np.roll(streak, 1, 1) + np.roll(streak, 2, 1) + np.roll(streak, -1, 1)) / 4
    return (rows + streak * 0.6) * scale

def base(col):
    t = np.zeros((N, N, 3))
    t[:] = np.array(col, float)
    return t

def bevel(t, hi=22, lo=-26, inner=True):
    t[0, :, :] += hi; t[:, 0, :] += hi * 0.8
    t[N - 1, :, :] += lo; t[:, N - 1, :] += lo * 0.9
    if inner:
        t[1, 1:N - 1, :] += hi * 0.3; t[1:N - 1, 1, :] += hi * 0.25
        t[N - 2, 1:N - 1, :] += lo * 0.35; t[1:N - 1, N - 2, :] += lo * 0.3
    return t

def grime(t, amt):
    """Darker toward the bottom of the panel, as dirt settles."""
    y = np.linspace(0, 1, N)[:, None, None]
    t *= 1 - amt * y ** 2
    return t

def edge_wear(t, seed, col, chance=0.18):
    """A few chipped runs along the outer edge where brighter metal shows through."""
    r = rng(seed)
    runs = max(1, int(chance * 14))
    col = np.array(col, float)
    for _ in range(runs):
        side = r.integers(0, 4)
        start, L = r.integers(2, N - 8), r.integers(2, 6)
        for k in range(L):
            i = start + k
            y, x = [(0, i), (i, 0), (N - 1, i), (i, N - 1)][side]
            t[y, x] = col * (0.85 + 0.15 * r.random())
            if k in (1, 2) and r.random() < 0.6:
                yy = 1 if y == 0 else (N - 2 if y == N - 1 else y)
                xx = 1 if x == 0 else (N - 2 if x == N - 1 else x)
                t[yy, xx] = col * 0.7 + t[yy, xx] * 0.3
    return t

def rivet(t, y, x, head, shadow, hi):
    t[y, x] = head
    t[y + 1, x + 1] = shadow
    t[y, x + 1] = head * 0.85 + shadow * 0.15
    t[y + 1, x] = head * 0.8 + shadow * 0.2
    t[y - 1, x - 1] = t[y - 1, x - 1] * 0.5 + hi * 0.5
    return t

def scratches(t, seed, n, amt):
    r = rng(seed)
    for _ in range(n):
        y, x = r.integers(3, N - 3, 2)
        L = r.integers(3, 9); dy = r.choice([-1, 0, 1]); dx = 1
        for k in range(L):
            yy, xx = y + (k * dy) // 3, x + k * dx
            if 2 <= yy < N - 2 and 2 <= xx < N - 2:
                t[yy, xx] += amt
    return t

def clamp(t):
    return np.clip(t, 0, 255)

# ---------------------------------------------------------------- tiles

def steel():
    t = base((60, 64, 73))
    t += grain_h(10, 4.0)[..., None]
    t += noise(11, 3.0, 1)[..., None]
    # a seam a quarter of the way in, as a two-panel plate
    t[9, 2:N - 2] -= 14; t[10, 2:N - 2] += 8
    t = scratches(t, 12, 5, 9)
    t = grime(t, 0.16)
    t = bevel(t, 26, -24)
    for (y, x) in ((3, 3), (3, N - 5), (N - 5, 3), (N - 5, N - 5)):
        t = rivet(t, y, x, np.array((92, 97, 108.)), np.array((26, 28, 33.)), np.array((120, 126, 138.)))
    t = edge_wear(t, 13, (104, 110, 122))
    return clamp(t)

def dark():
    t = base((27, 30, 35))
    t += grain_h(20, 2.5)[..., None]
    t += noise(21, 2.0, 1)[..., None]
    # louvred vent: three slots with a lit lip above and deep shadow inside
    for y0 in (12, 16, 20):
        t[y0, 7:N - 7] = (10, 11, 13)
        t[y0 + 1, 7:N - 7] = (6, 7, 8)
        t[y0 - 1, 7:N - 7] += 18
        t[y0 + 2, 7:N - 7] += 6
    t[10:23, 6] += 10; t[10:23, N - 7] -= 8
    t = grime(t, 0.12)
    t = bevel(t, 20, -16)
    for (y, x) in ((3, 3), (3, N - 5), (N - 5, 3), (N - 5, N - 5)):
        t = rivet(t, y, x, np.array((60, 64, 72.)), np.array((8, 9, 10.)), np.array((84, 90, 100.)))
    t = edge_wear(t, 23, (70, 75, 84), 0.12)
    return clamp(t)

def plate():
    t = base((46, 50, 57))
    t += grain_h(30, 3.0)[..., None]
    t += noise(31, 2.0, 2)[..., None]
    # a vertical weld bead off-centre: bright crest, dark toes
    for y in range(2, N - 2):
        x = 21 + (1 if (y // 3) % 2 else 0)
        t[y, x] += 26; t[y, x - 1] -= 10; t[y, x + 1] -= 14
    t = scratches(t, 32, 4, 8)
    t = grime(t, 0.12)
    t = bevel(t, 22, -22)
    t = edge_wear(t, 33, (86, 92, 104), 0.14)
    return clamp(t)

def copper():
    t = base((112, 62, 30))
    # wire windings: 2 px wires, each with a highlight on top and a shadow line below
    for y in range(0, N, 3):
        t[y, :] = (150, 84, 42)
        t[(y + 1) % N, :] = (118, 64, 31)
        t[(y + 2) % N, :] = (64, 34, 16)
    t += noise(40, 6.0, 1)[..., None] * np.array((1.0, 0.6, 0.35))
    # oxidised flecks
    r = rng(41)
    for _ in range(14):
        y, x = r.integers(0, N, 2)
        t[y, x] = (62, 108, 86)
    # binding strap
    t[:, 14:18] = (58, 46, 34)
    t[:, 14] += 26; t[:, 17] -= 14
    for y in range(2, N, 8):
        t[y, 15:17] = (150, 130, 96)
    return clamp(t)

def brass():
    t = base((110, 83, 36))
    t += grain_h(50, 6.0)[..., None] * np.array((1, 0.85, 0.5))
    # engraved bands and a machined boss
    for y in (8, 23):
        t[y, 3:N - 3] -= 30; t[y + 1, 3:N - 3] += 22
    yy, xx = np.mgrid[0:N, 0:N]
    rr = np.hypot(yy - 15.5, xx - 15.5)
    t[(rr > 3.2) & (rr < 4.4)] -= 30
    t[(rr <= 3.2)] += 18
    t[(rr <= 3.2) & (yy < 15) & (xx < 15)] += 16
    t = grime(t, 0.18)
    t = bevel(t, 34, -30)
    t = edge_wear(t, 53, (196, 160, 88), 0.15)
    return clamp(t)

def grate():
    t = base((7, 8, 10))
    t += noise(60, 1.2, 2)[..., None]
    bar = np.array((58, 64, 74.))
    starts = [0, 6, 13, 19, 26]        # five holes across, bars two pixels wide
    for e in starts:
        for d in (0, 1):
            t[e + d, :] = bar; t[:, e + d] = bar
    for e in starts:
        t[e, :] += 24; t[:, e] += 16                       # lit top and left lip
        t[e + 1, :] -= 14; t[:, e + 1] -= 10               # shaded far side
        t[e + 2, :] = np.minimum(t[e + 2, :], (4, 5, 6))   # shadow falling into the hole
    for e in starts:
        for d in (0, 1):
            t[e + d, :] = np.maximum(t[e + d, :], bar * 0.75)
            t[:, e + d] = np.maximum(t[:, e + d], bar * 0.75)
    t[N - 1, :] -= 20; t[:, N - 1] -= 16
    return clamp(t)

def hazard(old):
    t = old.astype(float).copy()
    # keep the stripes, add a bevel, wear and grime
    t += noise(70, 3.0, 1)[..., None]
    r = rng(71)
    for _ in range(30):
        y, x = r.integers(1, N - 1, 2)
        t[y, x] = t[y, x] * 0.4 + np.array((50, 52, 58)) * 0.6
    t = grime(t, 0.15)
    t = bevel(t, 24, -30)
    return clamp(t)

def chrome():
    t = np.zeros((N, N, 3))
    y = np.arange(N)
    # environment bands: bright sky above, sharp horizon, dark ground below, soft kick near the bottom
    prof = np.interp(y, [0, 9, 14, 16, 22, 28, 31], [176, 164, 140, 98, 104, 122, 100])
    t[:] = prof[:, None, None]
    t *= np.array((0.95, 0.98, 1.04))
    t += grain_h(80, 3.0)[..., None]
    t[:, 0] += 12; t[:, N - 1] -= 18
    t[0, :] += 10; t[N - 1, :] -= 18
    return clamp(t)

def rubber():
    t = base((24, 27, 30))
    for x in range(0, N, 4):
        t[:, x] += 9
        t[:, (x + 3) % N] -= 6
    t += noise(90, 1.8, 1)[..., None]
    t = grime(t, 0.1)
    t = bevel(t, 10, -8)
    return clamp(t)

def red():
    t = base((104, 22, 20))
    t += noise(100, 4.0, 2)[..., None] * np.array((1, 0.4, 0.4))
    r = rng(101)
    for _ in range(40):
        y, x = r.integers(1, N - 1, 2)
        t[y, x] = t[y, x] * 0.5 + np.array((60, 30, 28)) * 0.5
    t = grime(t, 0.2)
    t = bevel(t, 30, -28)
    t = edge_wear(t, 103, (110, 104, 104), 0.25)
    for (y, x) in ((3, 3), (3, N - 5), (N - 5, 3), (N - 5, N - 5)):
        t = rivet(t, y, x, np.array((150, 60, 56.)), np.array((40, 8, 8.)), np.array((200, 110, 100.)))
    return clamp(t)

def main(src, dst):
    im = Image.open(src).convert('RGBA')
    a = np.array(im)
    tile = lambda i: a[(i // 4) * N:(i // 4 + 1) * N, (i % 4) * N:(i % 4 + 1) * N]
    new = {0: steel(), 1: dark(), 2: plate(), 3: copper(), 4: brass(), 5: grate(), 6: hazard(tile(6)[..., :3]),
           7: chrome(), 8: rubber(), 9: red()}
    for i, t in new.items():
        y, x = (i // 4) * N, (i % 4) * N
        a[y:y + N, x:x + N, :3] = t.astype(np.uint8)
        a[y:y + N, x:x + N, 3] = 255
    Image.fromarray(a).save(dst)

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])

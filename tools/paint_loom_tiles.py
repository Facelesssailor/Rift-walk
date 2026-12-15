"""
Paints the Chrono Loom's own tiles (2.145) into the free slots 21-26 of the machine atlas.

  21 pearl      white enamel panel: a soft top-lit gradient, a silver frame, a hairline gold inlay, pins in the corners
  22 fluted     silver column fluting: four vertical flutes with a lit left flank and a shaded right
  23 weave      gold twill: over-two-under-two diagonal weave, each thread lit along its crown
  24 enamel     orange enamel in a gold frame, a paler bloom toward the top, a gold stud in the middle
  25 dial       brushed silver engraved with hour ticks along the top and a fine double line (the clock side of it)
  26 cards      a chain of cream Jacquard cards, punched, laced together at the edges
Fixed seeds. Mean colours: 21 and 22 are the white-silver body, 23 gold, 24 orange.

  python3 paint_loom_tiles.py ATLAS.png
"""
import sys
import numpy as np
from PIL import Image
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from paint_atlas import N, rng, noise, grain_h, base, bevel, clamp

GOLD = np.array((214, 168, 62.0)); GOLD_HI = np.array((255, 226, 130.0)); GOLD_LO = np.array((120, 84, 26.0))
SILVER = np.array((176, 184, 196.0))


def pearl():
    # 2.147: darkened at the owner's request: slate enamel, not white
    t = base((62, 68, 82))
    y = np.linspace(0, 1, N)[:, None, None]
    t -= 16 * y ** 1.5                                   # top-lit
    t += noise(210, 2.0, 2)[..., None]
    t[2:N - 2, 2] = SILVER * 0.5; t[2:N - 2, N - 3] = SILVER * 0.3; t[2, 2:N - 2] = SILVER * 0.6; t[N - 3, 2:N - 2] = SILVER * 0.25
    t[5, 5:N - 5] = GOLD; t[N - 6, 5:N - 5] = GOLD * 0.85; t[5:N - 5, 5] = GOLD * 0.95; t[5:N - 5, N - 6] = GOLD * 0.8
    for (py, px) in ((3, 3), (3, N - 4), (N - 4, 3), (N - 4, N - 4)):
        t[py, px] = GOLD_HI
    t[8:10, 8:14] += 12                                  # a glint on the enamel
    bevel(t, 14, -20, inner=False)
    return clamp(t)


def fluted():
    t = np.zeros((N, N, 3))
    x = np.arange(N)
    prof = np.interp(x % 8, [0, 1, 3, 5, 6, 7], [40, 132, 104, 78, 56, 30])   # one flute: lit flank, body, shaded flank, groove
    t[:] = prof[None, :, None]
    t *= np.array((0.95, 0.98, 1.04))
    y = np.linspace(0, 1, N)[:, None, None]
    t *= 1.0 - 0.14 * y
    t += noise(220, 2.5, 1)[..., None]
    return clamp(t)


def weave():
    t = np.zeros((N, N, 3))
    for yy in range(N):
        for xx in range(N):
            cx, cy = xx // 4, yy // 4
            over = ((cx + cy) // 2) % 2 == 0             # twill: floats of two, stepping one each row
            if over:                                     # a horizontal thread on top: lit along its upper edge
                k = yy % 4
                c = (GOLD_HI, GOLD, GOLD * 0.86, GOLD_LO)[k]
            else:                                        # a vertical thread on top
                k = xx % 4
                c = (GOLD_HI * 0.92, GOLD * 0.95, GOLD * 0.8, GOLD_LO * 0.9)[k]
            t[yy, xx] = c
    t += noise(230, 4.0, 0)[..., None]
    bevel(t, 16, -30, inner=False)
    return clamp(t)


def enamel():
    t = base((232, 112, 28))
    y = np.linspace(0, 1, N)[:, None, None]
    t += np.array((18, 34, 22.0)) * (1 - y) ** 2 - 30 * y ** 2
    t += noise(240, 3.0, 2)[..., None]
    for k, c in ((0, GOLD_LO), (1, GOLD_HI), (2, GOLD), (3, GOLD_LO)):
        t[k, k:N - k] = c; t[N - 1 - k, k:N - k] = c * 0.8; t[k:N - k, k] = c * 0.95; t[k:N - k, N - 1 - k] = c * 0.75
    t[14:18, 14:18] = GOLD; t[14, 14:17] = GOLD_HI; t[17, 15:18] = GOLD_LO; t[15:17, 15:17] = GOLD_HI * 0.95
    t[6:8, 6:12] += 30
    return clamp(t)


def dial():
    t = base(SILVER * 0.42)
    t += grain_h(250, 5.0)[..., None]
    y = np.linspace(0, 1, N)[:, None, None]
    t -= 12 * y
    dark = SILVER * 0.16
    for xx in range(1, N, 2):                            # minute ticks, a long one every fourth, the hour in gold
        L = 7 if xx % 8 == 1 else 3
        t[3:3 + L, xx] = GOLD if xx % 8 == 1 else SILVER * 0.8
    t[13, 1:N - 1] = dark; t[14, 1:N - 1] += 14; t[16, 1:N - 1] = GOLD_LO
    for xx in range(4, N - 3, 8):                        # a row of engraved diamonds below
        for dy, dx in ((0, 1), (1, 0), (1, 2), (2, 1)):
            t[21 + dy, xx + dx] = dark
        t[22, xx + 1] = GOLD
    bevel(t, 16, -18, inner=False)
    return clamp(t)


def cards():
    t = base((48, 44, 40))
    r = rng(260)
    for row in range(4):
        y0 = row * 8
        t[y0 + 1:y0 + 7, 2:N - 2] = np.array((188, 170, 132.0)) - 8 * row + r.normal(0, 2, (6, N - 4, 1))
        t[y0 + 1, 2:N - 2] += 14; t[y0 + 6, 2:N - 2] -= 40
        for cx in range(5, N - 5, 3):                    # the punched holes: the pattern the loom reads
            for cy in (2, 4):
                if r.random() < 0.55:
                    t[y0 + cy, cx] = (30, 26, 24); t[y0 + cy + 1, cx] = np.array((30, 26, 24.0)) * 1.4
        for cx in (3, N - 4):                            # lacing
            t[y0 + 3:y0 + 5, cx] = GOLD_LO
            t[y0 + 6:y0 + 9 if y0 + 9 <= N else N, cx] = GOLD * 0.8
    return clamp(t)


def main(path):
    a = np.array(Image.open(path).convert('RGBA'))
    for i, t in {21: pearl(), 22: fluted(), 23: weave(), 24: enamel(), 25: dial(), 26: cards()}.items():
        y, x = (i // 4) * N, (i % 4) * N
        a[y:y + N, x:x + N, :3] = t.astype(np.uint8)
        a[y:y + N, x:x + N, 3] = 255
    Image.fromarray(a).save(path)
    print('painted tiles 21-26')


if __name__ == '__main__':
    main(sys.argv[1])

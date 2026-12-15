"""
Paints the Courier launch tube's own tiles (2.150) into slots 27 and 28 of the machine atlas.

  27 coil       a wound copper coil seen side on: fine horizontal turns, each lit along its crown, a dark gap between
                turns, two steel clamp bands across them, a soft sheen down the middle (reads as a round winding)
  29 smoked     smoked glass for the Generator's core chamber (translucent: thin dark tint, heavier rim, one sheen)
  28 canister   a banded steel parcel canister: brushed dark steel, a paler top-lit shoulder, two rolled bands, a
                column of rivets, one gold index line and a small orange address plate
Fixed seeds.

  python3 paint_courier_tiles.py ATLAS.png
"""
import sys
import numpy as np
from PIL import Image
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from paint_atlas import N, rng, noise, grain_h, base, bevel, clamp

COPPER = np.array((196, 112, 60.0)); COPPER_HI = np.array((250, 176, 110.0)); COPPER_LO = np.array((84, 40, 20.0))
GOLD = np.array((214, 168, 62.0))


def coil():
    t = np.zeros((N, N, 3))
    for y in range(N):
        ph = y % 4                                        # a turn every four pixels
        c = (COPPER_LO * 0.7, COPPER, COPPER_HI, COPPER * 0.8)[ph]
        t[y, :] = c
    x = np.linspace(-1, 1, N)[None, :, None]
    t *= 0.72 + 0.34 * np.exp(-(x * 1.6) ** 2)            # sheen down the middle: a round winding
    t += noise(310, 3.0, 2)[..., None]
    for y0 in (6, N - 9):                                 # clamp bands
        t[y0:y0 + 3, :] = (58, 62, 72)
        t[y0, :] = (120, 126, 138)
        t[y0 + 2, :] = (30, 32, 38)
        for px in range(3, N, 8):
            t[y0 + 1, px] = (190, 196, 206)
    return clamp(t)


def canister():
    t = base((70, 76, 88))
    t += grain_h(320, 5.0)[..., None]
    y = np.linspace(0, 1, N)[:, None, None]
    t += 26 * np.exp(-((y - 0.12) * 6) ** 2)              # top-lit shoulder
    x = np.linspace(-1, 1, N)[None, :, None]
    t *= 0.8 + 0.28 * np.exp(-(x * 1.4) ** 2)
    for y0 in (9, N - 11):                                # rolled bands
        t[y0, :] = (150, 156, 168); t[y0 + 1, :] = (104, 110, 122); t[y0 + 2, :] = (36, 40, 48)
    for py in range(4, N, 6):
        t[py, 4] = (176, 182, 194); t[py, N - 5] = (120, 126, 138)
    t[2:N - 2, N // 2] = GOLD * 0.9                       # index line
    t[14:19, 7:13] = (226, 120, 40); t[14, 7:13] = (250, 170, 90); t[18, 7:13] = (130, 60, 16)   # address plate
    bevel(t, 10, -16, inner=False)
    return clamp(t)


def smoked():
    """29 smoked glass (2.152, the Generator's core chamber): see-through with a dark tint. Drawn translucent, so the
    alpha matters: a thin even tint, a slightly heavier rim, two small glints. Returns RGBA."""
    t = np.zeros((N, N, 4))
    t[..., :3] = (30, 36, 48)
    t[..., 3] = 30          # 2.152b: clearer still (owner)
    t[0, :, 3] = t[N - 1, :, 3] = 46
    t[:, 0, 3] = t[:, N - 1, 3] = 40
    for (y, x) in ((6, 9), (7, 10), (8, 11), (21, 20), (22, 21)):      # two small glints, nothing more: it is meant to be clear
        t[y, x, :3] = (150, 172, 196)
        t[y, x, 3] = 58
    return np.clip(t, 0, 255).astype(np.uint8)


def main(path):
    a = np.array(Image.open(path).convert('RGBA'))
    for slot, fn in ((27, coil), (28, canister)):
        r, c = divmod(slot, 4)
        a[r * N:(r + 1) * N, c * N:(c + 1) * N, :3] = fn()
        a[r * N:(r + 1) * N, c * N:(c + 1) * N, 3] = 255
    r, c = divmod(29, 4)
    a[r * N:(r + 1) * N, c * N:(c + 1) * N] = smoked()
    Image.fromarray(a).save(path)


if __name__ == '__main__':
    main(sys.argv[1])

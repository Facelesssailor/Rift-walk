"""2.141: the Courier Bay's block model and textures, generated (so they can be regenerated and checked).
Shape language, big to small: a heavy square plinth and deck (it reads as a machine base from far off), a recessed
body between four corner posts (so the silhouette has depth), a copper band and a lit slot on each side (the one
accent colour, where the eye should go), and a launch tube with a collar and a wider muzzle ring on top (the part that
says what it does). Every element touches another: nothing floats.
Run: python3 tools/courier_model.py   (writes the model json and the textures; prints a contact check)"""
import json, os
from PIL import Image

R = 'src/main/resources/assets/riftwalk/'
D0, D1, D2, D3 = (30, 33, 44), (46, 50, 66), (66, 71, 92), (96, 103, 128)      # dark metal ramp
C0, C1, C2 = (120, 66, 34), (176, 104, 54), (224, 150, 84)                     # copper ramp
G0, G1 = (214, 150, 60), (255, 226, 140)                                       # glow

def tex(name, fn):
    im = Image.new('RGBA', (16, 16)); px = im.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = tuple(fn(x, y)) + (255,)
    im.save(R + 'textures/block/' + name + '.png')

def noise(x, y, k=7):
    return ((x * 73 + y * 151 + x * y * 17) % k) == 0

def body(x, y):          # plated panel: lit top edge, shadowed bottom, a seam and two rivets per plate
    if y == 0: return D3
    if y == 15: return D0
    if x in (0, 8): return D0
    if x in (1, 9) : return D2 if y < 8 else D1
    if (x % 8, y) in ((2, 2), (6, 2), (2, 13), (6, 13)): return D3
    return D2 if noise(x, y) else D1

def plinth(x, y):        # heavier, darker, with a hazard-free plain kick strip
    if y == 0: return D3
    if y >= 13: return D0
    return D1 if noise(x, y, 5) else D0

def post(x, y):          # lighter uprights with a vertical highlight
    if x in (0, 15): return D1
    if x in (6, 7): return D3
    if y % 5 == 0: return D1
    return D2

def deck(x, y):          # top: framed plate with the tube's footprint darker in the middle
    d = max(abs(x - 7.5), abs(y - 7.5))
    if d > 6.9: return D3
    if d > 5.9: return D1
    if d < 4.6: return D0
    return D2 if (x + y) % 2 else D1

def copper(x, y):
    if y in (0,): return C2
    if y >= 14: return C0
    if x % 4 == 0: return C0
    return C2 if noise(x, y, 6) else C1

def tube(x, y):          # ribbed barrel
    if y % 4 == 0: return D0
    if y % 4 == 1: return D3
    return D2 if x in (5, 6, 7) else D1

def muzzle(x, y):        # top of the tube: a bright rim round a dark bore
    d = max(abs(x - 7.5), abs(y - 7.5))
    # the face that shows this is the muzzle's 8x8 top (pixels 4..11), so the rim and bore are drawn inside that
    if d > 3.4: return D3
    if d > 2.4: return C2
    if d > 1.4: return C0
    return (12, 13, 18)

def glow(x, y):
    return G1 if (x + y) % 3 == 0 or y in (7, 8) else G0

for n, f in (('courier_body', body), ('courier_plinth', plinth), ('courier_post', post), ('courier_top', deck),
             ('courier_copper', copper), ('courier_tube', tube), ('courier_muzzle', muzzle), ('courier_glow', glow)):
    tex(n, f)
for old in ('courier_side',):
    p = R + 'textures/block/' + old + '.png'
    if os.path.exists(p): os.remove(p)

def el(f, t, side, up=None, down=None, name=''):
    faces = {k: {'texture': side} for k in ('north', 'south', 'east', 'west')}
    faces['up'] = {'texture': up or side}
    faces['down'] = {'texture': down or side}
    return {'name': name, 'from': f, 'to': t, 'faces': faces}

E = [
    el([0, 0, 0], [16, 2, 16], '#plinth', '#top', '#plinth', 'plinth'),
    el([1, 2, 1], [15, 8, 15], '#body', name='body'),
    el([0, 8, 0], [16, 10, 16], '#plinth', '#top', '#plinth', 'deck'),
    el([0.5, 4.8, 0.5], [15.5, 6.2, 15.5], '#copper', name='band'),
    el([3, 10, 3], [13, 11.5, 13], '#copper', name='collar'),
    el([4.5, 11.5, 4.5], [11.5, 15, 11.5], '#tube', name='barrel'),
    el([4, 15, 4], [12, 16, 12], '#post', '#muzzle', '#post', 'muzzle'),
]
for i, (x, z) in enumerate(((0, 0), (14, 0), (0, 14), (14, 14))):
    E.append(el([x, 2, z], [x + 2, 8, z + 2], '#post', name='post%d' % i))
# a lit slot on each side, just proud of the body, under the band
E += [el([5, 2.8, 0.8], [11, 4.0, 1.0], '#glow', name='slot_n'), el([5, 2.8, 15.0], [11, 4.0, 15.2], '#glow', name='slot_s'),
      el([0.8, 2.8, 5], [1.0, 4.0, 11], '#glow', name='slot_w'), el([15.0, 2.8, 5], [15.2, 4.0, 11], '#glow', name='slot_e')]

model = {'parent': 'minecraft:block/block',
         'textures': {'particle': 'riftwalk:block/courier_body', 'body': 'riftwalk:block/courier_body', 'plinth': 'riftwalk:block/courier_plinth',
                      'post': 'riftwalk:block/courier_post', 'top': 'riftwalk:block/courier_top', 'copper': 'riftwalk:block/courier_copper',
                      'tube': 'riftwalk:block/courier_tube', 'muzzle': 'riftwalk:block/courier_muzzle', 'glow': 'riftwalk:block/courier_glow'},
         'elements': [{k: v for k, v in e.items() if k != 'name'} for e in E]}
json.dump(model, open(R + 'models/block/rift_courier.json', 'w'), indent=1)

# ---- checks: inside the block, positive size, every element touching (or overlapping) another, none hidden entirely
def touch(a, b, tol=0.01):
    return all(a['from'][i] <= b['to'][i] + tol and b['from'][i] <= a['to'][i] + tol for i in range(3))
def inside(a, b):
    return all(b['from'][i] <= a['from'][i] and a['to'][i] <= b['to'][i] for i in range(3))
bad = []
for e in E:
    if any(e['to'][i] <= e['from'][i] for i in range(3)): bad.append('zero size: ' + e['name'])
    if min(e['from']) < 0 or max(e['to']) > 16: bad.append('outside the block: ' + e['name'])
    if not any(o is not e and touch(e, o) for o in E): bad.append('floating: ' + e['name'])
    if any(o is not e and inside(e, o) for o in E): bad.append('hidden inside another: ' + e['name'])
grounded = {e['name'] for e in E if e['from'][1] == 0}
grew = True
while grew:
    grew = False
    for e in E:
        if e['name'] not in grounded and any(o['name'] in grounded and touch(e, o) for o in E):
            grounded.add(e['name']); grew = True
for e in E:
    if e['name'] not in grounded: bad.append('not connected to the ground: ' + e['name'])
print(len(E), 'elements;', 'checks:', bad or 'all pass')
json.dump(E, open('/tmp/courier_elements.json', 'w'))

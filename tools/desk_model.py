"""
2.148: the Rift Control Desk's block model and textures (Rift Walk's own console, used when Create Controlling is absent).
    python3 tools/desk_model.py            (from the project root; writes the model, the blockstate and three textures)
Shape: a steel pedestal body with a kick plate, and a control face sloped up toward the machine at 22.5 degrees, with a
raised rim at its top edge. The operator stands on the low side: with FACING = north the low edge is to the south.
Textures are 16 x 16 and drawn here: a dark steel side with a bevel, seam and gold strip; a face with rows of lamps,
switches, a knob and a small green display, so the block reads as a console from across the room.
"""
import json, os
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, 'src/main/resources/assets/riftwalk')
rng = np.random.default_rng(148)

def save(name, t):
    Image.fromarray(np.clip(t, 0, 255).astype(np.uint8), 'RGB').save(os.path.join(A, 'textures/block', name + '.png'))

def side():
    t = np.zeros((16, 16, 3)); t[:] = (52, 57, 66)
    t += rng.normal(0, 2.5, (16, 16, 1))
    t[0, :] += 26; t[:, 0] += 16; t[15, :] -= 24; t[:, 15] -= 18          # bevel
    t[3, 1:15] = (200, 156, 58); t[4, 1:15] = (112, 80, 26)               # gold strip under the face
    t[9, 1:15] -= 20; t[10, 1:15] += 10                                   # seam
    for x in (2, 13):
        t[12, x] = (150, 158, 170); t[13, x] = (24, 26, 30)               # two bolts
    t[14:16, :] = t[14:16, :] * 0.7                                        # kick plate
    return t

def face():
    t = np.zeros((16, 16, 3)); t[:] = (38, 42, 50)
    t += rng.normal(0, 2.0, (16, 16, 1))
    t[0, :] = (200, 156, 58); t[15, :] = (24, 26, 30); t[:, 0] += 14; t[:, 15] -= 14
    t[2:5, 2:9] = (8, 28, 26); t[3, 3:8] = (70, 230, 200)                 # the display, one bright line of text
    for i, c in enumerate(((60, 230, 240), (255, 216, 60), (255, 80, 60))):   # three lamps
        t[2:4, 10 + 2 * i] = c
        t[2, 10 + 2 * i] = np.minimum(255, np.array(c) + 60)
    for i in range(4):                                                    # a row of switches: slot, lever, pip
        x = 2 + 3 * i
        t[7:11, x:x + 2] = (12, 13, 16)
        t[7 if i % 2 == 0 else 9, x:x + 2] = (255, 154, 46) if i % 2 == 0 else (120, 128, 140)
    t[7:11, 13:15] = (150, 24, 20); t[7, 13:15] = (255, 90, 70)            # the guarded switch
    t[12:14, 2:4] = (90, 98, 110); t[12, 2] = (255, 154, 46)              # knob
    t[12:14, 6:11] = (10, 11, 14); t[12:14, 6:9] = (90, 220, 90)          # bar meter, part full
    t[12:14, 12:14] = (220, 40, 30)                                       # stop button
    return t

def top():
    t = np.zeros((16, 16, 3)); t[:] = (44, 48, 56)
    t += rng.normal(0, 2.0, (16, 16, 1))
    t[0, :] += 20; t[15, :] -= 20; t[:, 0] += 12; t[:, 15] -= 12
    return t

save('rift_control_desk_side', side()); save('rift_control_desk_face', face()); save('rift_control_desk_top', top())

def el(fr, to, faces, rotation=None):
    e = {'from': fr, 'to': to, 'faces': faces}
    if rotation:
        e['rotation'] = rotation
    return e
S, F, T = '#side', '#face', '#top'
def all_faces(tex, top=None):
    f = {d: {'texture': tex} for d in ('north', 'south', 'east', 'west', 'down')}
    f['up'] = {'texture': top or tex}
    return f
elements = [
    el([1, 0, 1], [15, 7, 15], all_faces(S, T)),                                   # body
    el([2, 0, 13.5], [14, 1.5, 15.5], all_faces(S, T)),                            # toe step on the operator's side
    el([1, 7, 1], [15, 11.5, 4], all_faces(S, T)),                                 # the riser the face leans on (machine side)
    el([0.5, 11.5, 0.5], [15.5, 12.5, 4.5], all_faces(T)),                         # rim along the top edge
    # the face: a slab hinged on the operator's edge, lifted 22.5 degrees toward the machine
    el([1, 7, 1.4], [15, 8, 15], {'up': {'texture': F, 'uv': [0, 0, 16, 16]}, 'down': {'texture': T}, 'north': {'texture': S}, 'south': {'texture': S},
                                  'east': {'texture': S}, 'west': {'texture': S}}, {'angle': 22.5, 'axis': 'x', 'origin': [8, 7, 15]}),
]
model = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
         'textures': {'side': 'riftwalk:block/rift_control_desk_side', 'face': 'riftwalk:block/rift_control_desk_face', 'top': 'riftwalk:block/rift_control_desk_top',
                      'particle': 'riftwalk:block/rift_control_desk_side'},
         'elements': elements}
json.dump(model, open(os.path.join(A, 'models/block/rift_control_desk.json'), 'w'), indent=1)
state = {'variants': {'facing=north': {'model': 'riftwalk:block/rift_control_desk'}, 'facing=east': {'model': 'riftwalk:block/rift_control_desk', 'y': 90},
                      'facing=south': {'model': 'riftwalk:block/rift_control_desk', 'y': 180}, 'facing=west': {'model': 'riftwalk:block/rift_control_desk', 'y': 270}}}
json.dump(state, open(os.path.join(A, 'blockstates/rift_control_desk.json'), 'w'), indent=1)

# checks: every element inside the block (the face may lean up to 14 at its high edge), each touches another or the ground
import math
ok = True
boxes = []
for e in elements:
    lo, hi = list(e['from']), list(e['to'])
    if 'rotation' in e:
        a = math.radians(e['rotation']['angle']); oy, oz = e['rotation']['origin'][1], e['rotation']['origin'][2]
        ys, zs = [], []
        for y in (lo[1], hi[1]):
            for z in (lo[2], hi[2]):
                dy, dz = y - oy, z - oz
                ys.append(oy + dy * math.cos(a) - dz * math.sin(a)); zs.append(oz + dy * math.sin(a) + dz * math.cos(a))
        lo[1], hi[1], lo[2], hi[2] = min(ys), max(ys), min(zs), max(zs)
    boxes.append((lo, hi))
    if min(lo) < -0.01 or max(hi[0], hi[2]) > 16.01 or hi[1] > 16.01:
        ok = False; print('outside the block:', e['from'], e['to'], [round(v, 2) for v in lo], [round(v, 2) for v in hi])
for i, (lo, hi) in enumerate(boxes):
    touch = lo[1] <= 0.01 or any(j != i and all(lo[k] <= b[1][k] + 0.3 and b[0][k] <= hi[k] + 0.3 for k in range(3)) for j, b in enumerate(boxes))
    if not touch:
        ok = False; print('floating element', i)
print(len(elements), 'elements; face high edge at y = %.1f; checks' % boxes[-1][1][1], 'all pass' if ok else 'FAILED')

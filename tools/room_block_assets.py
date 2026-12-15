"""3.6: blockstates and models for the designed control room's blocks. Run: python3 tools/room_block_assets.py"""
import json, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'riftwalk')
BS, MD = os.path.join(ROOT, 'blockstates'), os.path.join(ROOT, 'models', 'block')
GLOW = {'block_light': 15, 'sky_light': 15}
Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

def w(path, obj):
    with open(path, 'w') as f:
        json.dump(obj, f, indent=1)

def tex(n):
    return 'riftwalk:block/' + n

def cube_all(name, t, glow=False, render=None):
    if not glow:
        m = {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex(t), 'particle': tex(t)}}
    else:
        faces = {d: {'texture': '#all', 'cullface': d} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
        m = {'parent': 'minecraft:block/block', 'textures': {'all': tex(t), 'particle': tex(t)},
             'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces, 'neoforge_data': GLOW}]}
    if render:
        m['render_type'] = render
    w(os.path.join(MD, name + '.json'), m)

def simple_state(name, model=None):
    w(os.path.join(BS, name + '.json'), {'variants': {'': {'model': 'riftwalk:block/' + (model or name)}}})

for n in ('room_wall', 'room_wall_trim', 'room_pillar', 'room_floor', 'room_ceiling'):
    cube_all(n, n); simple_state(n)
cube_all('room_screen', 'room_screen', glow=True); simple_state('room_screen')
cube_all('room_glass', 'room_glass', render='minecraft:translucent'); simple_state('room_glass')
for n in ('room_light', 'room_beacon'):
    cube_all(n, n, glow=(n == 'room_light'))
    cube_all(n + '_alarm', n + ('_alarm' if n == 'room_light' else '_lit'), glow=True)
    w(os.path.join(BS, n + '.json'), {'variants': {'alarm=false': {'model': 'riftwalk:block/' + n}, 'alarm=true': {'model': 'riftwalk:block/' + n + '_alarm'}}})

def faced_state(name):
    w(os.path.join(BS, name + '.json'), {'variants': {f'facing={d}': ({'model': 'riftwalk:block/' + name, 'y': a} if a else {'model': 'riftwalk:block/' + name}) for d, a in Y.items()}})

# camera screen and shift board: the picture on the north face (turned by the blockstate), wall panel elsewhere
for n in ('room_camera', 'room_shift'):
    faces = {d: {'texture': '#side', 'cullface': d} for d in ('south', 'east', 'west', 'up', 'down')}
    m = {'parent': 'minecraft:block/block', 'textures': {'side': tex('room_wall'), 'front': tex(n), 'particle': tex('room_wall')},
         'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces},
                      {'from': [0, 0, -0.01], 'to': [16, 16, 0], 'faces': {'north': {'texture': '#front', 'cullface': 'north'}}, 'neoforge_data': GLOW}]}
    w(os.path.join(MD, n + '.json'), m)
    faced_state(n)

# the step: facing north = you walk up it northwards (the upper half is at the north side)
step_top = Image.open(os.path.join(ROOT, 'textures', 'block', 'room_floor.png')).convert('RGBA')
for x in range(16):
    for y, c in ((6, (201, 162, 74, 255)), (7, (143, 113, 48, 255)), (14, (201, 162, 74, 255)), (15, (143, 113, 48, 255))):
        step_top.putpixel((x, y), c)
step_top.save(os.path.join(ROOT, 'textures', 'block', 'room_step_top.png'))
w(os.path.join(MD, 'room_step.json'), {'parent': 'minecraft:block/block', 'textures': {'top': tex('room_step_top'), 'side': tex('room_wall'), 'particle': tex('room_floor')},
    'elements': [
        {'from': [0, 0, 0], 'to': [16, 8, 16], 'faces': {'up': {'texture': '#top', 'uv': [0, 8, 16, 16]}, 'down': {'texture': '#side', 'cullface': 'down'},
            'north': {'texture': '#side', 'cullface': 'north'}, 'south': {'texture': '#side', 'cullface': 'south'}, 'east': {'texture': '#side', 'cullface': 'east'}, 'west': {'texture': '#side', 'cullface': 'west'}}},
        {'from': [0, 8, 0], 'to': [16, 16, 8], 'faces': {'up': {'texture': '#top', 'uv': [0, 0, 16, 8], 'cullface': 'up'}, 'north': {'texture': '#side', 'cullface': 'north'},
            'south': {'texture': '#side'}, 'east': {'texture': '#side', 'cullface': 'east'}, 'west': {'texture': '#side', 'cullface': 'west'}}}]})
faced_state('room_step')

# the rail: facing north = it runs along the north edge
def bar(x0, y0, z0, x1, y1, z1, t):
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': {d: {'texture': t} for d in ('north', 'south', 'east', 'west', 'up', 'down')}}
w(os.path.join(MD, 'room_rail.json'), {'parent': 'minecraft:block/block', 'textures': {'dark': tex('room_rail'), 'gold': tex('room_rail_gold'), 'particle': tex('room_rail')},
    'elements': [bar(1, 0, 0.5, 3, 14, 2.5, '#dark'), bar(13, 0, 0.5, 15, 14, 2.5, '#dark'), bar(0, 7, 1, 16, 8.5, 2, '#dark'), bar(0, 14, 0, 16, 16, 3, '#gold')]})
faced_state('room_rail')
print('room block assets written')

"""0.3.7.0: the Ponder schematics for the Rift Gate, the Ward, the Rift Lance and the control room.

Each is a white concrete base plate (layer 0) with the machine's floor and blocks on it, as the older scenes' files are.
Run: python3 tools/ponder_schematics.py src/main/resources/assets/riftwalk/ponder
"""
import os
import sys
import nbtlib
from nbtlib import Compound, Int, List, String


def write(path, size, blocks):
    """blocks: {(x, y, z): (name, {prop: value})}. Layer 0 is the base plate."""
    palette, index, out = [], {}, []
    sx, sy, sz = size
    for x in range(sx):
        for z in range(sz):
            blocks.setdefault((x, 0, z), ('minecraft:white_concrete', {}))
    for pos in sorted(blocks):
        name, props = blocks[pos]
        key = (name, tuple(sorted(props.items())))
        if key not in index:
            index[key] = len(palette)
            c = Compound({'Name': String(name)})
            if props:
                c['Properties'] = Compound({k: String(v) for k, v in props.items()})
            palette.append(c)
        out.append(Compound({'pos': List[Int]([Int(pos[0]), Int(pos[1]), Int(pos[2])]), 'state': Int(index[key])}))
    root = Compound({'DataVersion': Int(3955), 'size': List[Int]([Int(sx), Int(sy), Int(sz)]),
                     'palette': List[Compound](palette), 'blocks': List[Compound](out), 'entities': List[Compound]([])})
    nbtlib.File(root, gzipped=True).save(path)


def main(out):
    frame = ('riftwalk:rift_frame', {})
    # Rift Gate: a 15 by 7 floor of frames, the gate block in its middle (plate 17)
    b = {}
    for x in range(1, 16):
        for z in range(5, 12):
            b[(x, 1, z)] = frame
    b[(8, 2, 8)] = ('riftwalk:rift_gate', {})
    write(os.path.join(out, 'gate_build.nbt'), (17, 16, 17), b)
    # Ward: four pylons round the area, the console at the front (plate 11)
    b = {}
    for p in ((2, 1, 2), (8, 1, 2), (2, 1, 8), (8, 1, 8)):
        b[p] = ('riftwalk:ward_pylon', {})
    b[(5, 1, 10)] = ('riftwalk:ward_console', {})
    write(os.path.join(out, 'ward.nbt'), (11, 8, 11), b)
    # Rift Lance: the two-block fire-control panel (plate 5)
    b = {(2, 1, 2): ('riftwalk:rift_lance', {'facing': 'south', 'half': 'lower', 'powered': 'false'}),
         (2, 2, 2): ('riftwalk:rift_lance', {'facing': 'south', 'half': 'upper', 'powered': 'false'})}
    write(os.path.join(out, 'lance.nbt'), (5, 4, 5), b)
    # Control room: the core on the supervisor's platform (plate 7)
    b = {(3, 1, 3): ('riftwalk:control_room_core', {'lit': 'true'})}
    write(os.path.join(out, 'control_room.nbt'), (7, 4, 7), b)


if __name__ == '__main__':
    main(sys.argv[1])

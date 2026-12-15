"""
2.148: the Ponder schematics for the scenes added in this version, made from the Spire's (a white base plate with a
13 x 13 layer of Rift Frames on it, which is exactly the Chrono Loom's platform).
    python3 tools/ponder_schems.py
  loom_build.nbt   base plate, 13 x 13 Rift Frames, the Chrono Loom on the middle frame
  courier.nbt      base plate, one Courier Bay in the middle of it
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from schem import Schem
P = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/resources/assets/riftwalk/ponder')

s = Schem(os.path.join(P, 'spire_build.nbt'))
for p, v in list(s.blocks.items()):
    if v[0] in ('riftwalk:rift_spire', 'riftwalk:rift_anchor'):
        del s.blocks[p]
s.put((7, 2, 7), 'riftwalk:chrono_loom')
s.save(os.path.join(P, 'loom_build.nbt'))
print('loom_build', s.size, len(s.blocks))

s = Schem(os.path.join(P, 'destabilizer_build.nbt'))
for p, v in list(s.blocks.items()):
    if p[1] > 0:
        del s.blocks[p]
# 2.150: one bay in the middle of the 7 x 7 plate (the scene forms it into the launch tube)
s.put((3, 1, 3), 'riftwalk:rift_courier', {'formed': 'false'})
s.save(os.path.join(P, 'courier.nbt'))
print('courier', s.size, len(s.blocks))

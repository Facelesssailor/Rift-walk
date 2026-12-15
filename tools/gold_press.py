"""2.95.0: the Ingot Press splits in two. Iron stays; gold nuggets go to a Gold Press built 32 blocks west
(x 21..27, the same spacing as the chain nodes, so its frogports keep the same chain targets), driven off the
free south side of the corner gearbox at the west end of aisle B's overhead line."""
import copy, json, sys
from nbtlib import String
from schem import Schem
s = Schem(sys.argv[1])
FLOOR = ("create:polished_cut_andesite", "minecraft:ochre_froglight", "minecraft:pearlescent_froglight", "minecraft:smooth_stone")
DX = -32
src = sorted(p for p, (n, pr, nbt) in s.blocks.items()
             if 53 <= p[0] <= 59 and 1 <= p[1] <= 16 and 44 <= p[2] <= 47
             and n not in FLOOR + ("minecraft:air", "minecraft:yellow_terracotta")
             and not (p[0] == 57 and p[1] == 13 and p[2] in (44, 45, 46))       # its branch off the line: not copied
             and p != (59, 1, 45))                                               # the andesite press's sender timer
added = []
for p in src:
    n, pr, nbt = s.get(p)
    q = (p[0] + DX, p[1], p[2])
    assert s.get(q)[0] in FLOOR + ("minecraft:air",), (p, q, s.get(q)[0])
    s.put(q, n, pr, copy.deepcopy(nbt))
    added.append(q)
# the copied station's frogports get their own addresses; their chain targets are relative and carry over
for q, (old, new) in (((22, 2, 45), ("Ingot Press Out", "Gold Press Out")), ((24, 5, 45), ("Ingot Press", "Gold Press"))):
    n = s.get(q)[2]
    assert str(n["AddressFilter"]) == old, (q, n["AddressFilter"])
    n["AddressFilter"] = String(new)
# drive: south from the corner gearbox, east into the column's top gearbox (which now takes it from the west)
for z in range(43, 47):
    s.put((23, 13, z), "create:andesite_encased_shaft", {"axis": "z"}); added.append((23, 13, z))
s.put((23, 13, 47), "create:gearbox", {"axis": "y"}); added.append((23, 13, 47))
s.put((24, 13, 47), "create:andesite_encased_shaft", {"axis": "x"}); added.append((24, 13, 47))
assert s.get((25, 13, 47))[0] == "create:gearbox"
s.blocks[(25, 13, 47)][1]["axis"] = "z"
# signs
def sign_lines(nbt, lines):
    msgs = [String(json.dumps({"text": t})) for t in (lines + ["", "", "", ""])[:4]]
    for side in ("front_text", "back_text"):
        for i, m in enumerate(msgs):
            nbt[side]["messages"][i] = m
sign_lines(s.get((21, 4, 44))[2], ["GOLD PRESS", "9 nuggets > ingot", "(gold)"])
sign_lines(s.get((53, 4, 44))[2], ["INGOT PRESS", "9 nuggets > ingot", "(iron)"])
# the gold-from-nuggets gauge orders from the Gold Press
g = s.get((19, 4, 30))[2]["top_left"]
assert str(g["Filter"]["id"]) == "minecraft:gold_ingot" and str(g["RecipeAddress"]) == "Ingot Press", g["RecipeAddress"]
g["RecipeAddress"] = String("Gold Press")
s.save(sys.argv[2])
print("placed", len(added), "blocks")

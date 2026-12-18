"""0.3.7.9 (owner: "all the second floor support beams are sticking about halfway out into the next block, as well as the
gangway support beams ... being in the middle of 2 blocks"): the Rift Generator's deck columns and gangway trestles stood
on the lines between blocks. This moves each one (its web, flanges, foot and cap) so it stands wholly inside one block.
Run once on the model as it was in 0.3.7.8; running it again changes nothing (the old positions are no longer there)."""
import json, os
P = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'riftwalk', 'machine', 'rift_generator.json')
d = json.load(open(P)); main = d['root']['children'][0]
# (old x, old z) -> (new x, new z); every box within R of the old axis and below the deck moves with it
MOVES = {}
for sx in (-1, 1):
    for oz, nz in ((-6.47, -6.32), (-3.6, -3.68), (3.5, 3.68), (6.47, 6.32)):
        MOVES[(sx * 4.47, oz)] = (sx * 4.32, nz)
    MOVES[(sx * 1.42, 5.2)] = (sx * 1.32, 5.2)
    MOVES[(sx * 1.42, 6.47)] = (sx * 1.32, 6.32)
    for oz, nz in ((-7.4, -7.32), (-10.5, -10.32), (-13.6, -13.32)):
        MOVES[(sx * 0.42, oz)] = (sx * 0.32, nz)
MOVES[(-2.62, -6.47)] = (-2.70, -6.32); MOVES[(2.6, -6.47)] = (2.68, -6.32)
R, TOP = 0.3, 4.0
count = {k: 0 for k in MOVES}
def fix(node):
    for b in node.get('boxes', []):
        if b[1] - b[4] / 2 > TOP or max(b[3], b[5]) > 0.9:
            continue
        for (ox, oz), (nx, nz) in MOVES.items():
            if abs(b[0] - ox) <= R and abs(b[2] - oz) <= R:
                b[0] = round(b[0] + nx - ox, 4); b[2] = round(b[2] + nz - oz, 4); count[(ox, oz)] += 1
                break
for n in [main] + [main['children'][i] for i in (24, 122, 123)]:
    assert n.get('pos', [0, 0, 0]) == [0, 0, 0] and not any(n.get('rot', [0, 0, 0]))
    fix(n)
json.dump(d, open(P, 'w'), separators=(',', ':'))
for k, v in sorted(count.items()): print(k, '->', MOVES[k], v, 'boxes')

# The X-braces between each pair of trestle posts were then re-cut to the narrower pair by hand (0.3.7.9): moved to the
# posts' new line, 1.27 long, turned 0.527 rad (they were 1.38 long at 0.65 rad for posts 0.84 apart).

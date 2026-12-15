import nbtlib
from nbtlib import Compound, String, Int, List
class Schem:
    def __init__(self, path):
        self.f = nbtlib.load(path)
        self.pal = [ (str(e['Name']), {str(k): str(v) for k, v in e.get('Properties', {}).items()}) for e in self.f['palette']]
        self.blocks = {}
        for b in self.f['blocks']:
            p = tuple(int(v) for v in b['pos'])
            self.blocks[p] = [self.pal[int(b['state'])][0], dict(self.pal[int(b['state'])][1]), b.get('nbt')]
        self.size = [int(v) for v in self.f['size']]
    def get(self, p): return self.blocks.get(tuple(p), ["minecraft:air", {}, None])
    def put(self, p, name, props=None, nbt=None): self.blocks[tuple(p)] = [name, dict(props or {}), nbt]
    def save(self, path):
        pal, idx, blocks = [], {}, []
        for p, (n, pr, nbt) in sorted(self.blocks.items()):
            key = (n, tuple(sorted(pr.items())))
            if key not in idx:
                idx[key] = len(pal)
                e = Compound({'Name': String(n)})
                if pr: e['Properties'] = Compound({k: String(v) for k, v in pr.items()})
                pal.append(e)
            b = Compound({'pos': List[Int]([Int(v) for v in p]), 'state': Int(idx[key])})
            if nbt is not None: b['nbt'] = nbt
            blocks.append(b)
        self.f['palette'] = List[Compound](pal); self.f['blocks'] = List[Compound](blocks)
        self.f.save(path, gzipped=True)

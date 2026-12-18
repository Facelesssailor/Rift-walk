import struct, zlib, io, os, math, nbtlib
def chunks(region_dir):
    for fn in sorted(os.listdir(region_dir)):
        if not fn.endswith('.mca'): continue
        data = open(os.path.join(region_dir, fn), 'rb').read()
        if len(data) < 8192: continue
        for i in range(1024):
            off = struct.unpack('>I', data[i*4:i*4+4])[0]
            o, n = off >> 8, off & 0xFF
            if o == 0: continue
            L, comp = struct.unpack('>IB', data[o*4096:o*4096+5])
            raw = data[o*4096+5:o*4096+4+L]
            if comp != 2: continue
            try: yield nbtlib.File.parse(io.BytesIO(zlib.decompress(raw)))
            except Exception as e: pass
def blocks(region_dir, want):
    """yield (x,y,z,name,props) for every block whose name passes want(name)"""
    for c in chunks(region_dir):
        cx, cz = int(c['xPos']), int(c['zPos'])
        for sec in c.get('sections', []):
            bs = sec.get('block_states')
            if not bs: continue
            pal = bs['palette']
            if not any(want(str(p['Name'])) for p in pal): continue
            sy = int(sec['Y'])
            data = bs.get('data')
            bits = max(4, (len(pal) - 1).bit_length())
            per = 64 // bits; mask = (1 << bits) - 1
            for idx in range(4096):
                if data is None: pi = 0
                else:
                    v = int(data[idx // per]) & 0xFFFFFFFFFFFFFFFF
                    pi = (v >> ((idx % per) * bits)) & mask
                p = pal[pi]; name = str(p['Name'])
                if not want(name): continue
                y = idx >> 8; z = (idx >> 4) & 15; x = idx & 15
                yield (cx*16 + x, sy*16 + y, cz*16 + z, name, {str(k): str(v) for k, v in p.get('Properties', {}).items()})

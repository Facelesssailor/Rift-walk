"""Edit block entities in a Minecraft region file (.mca) in place.

usage: python3 region_edit.py <region.mca> <out.mca>
Sets ScrollValue to 0 on every create:steam_engine block entity in the factory's engine bank.
"""
import sys, io, zlib, struct
import nbtlib
from nbtlib import Int

ENGINES = {(-746, y, z) for y in range(101, 107) for z in (-297, -296, -295)}


def read_chunks(data):
    for i in range(1024):
        off = int.from_bytes(data[i * 4:i * 4 + 3], "big")
        cnt = data[i * 4 + 3]
        if off == 0:
            continue
        p = off * 4096
        ln = struct.unpack(">i", data[p:p + 4])[0]
        comp = data[p + 4]
        yield i, off, cnt, comp, data[p + 5:p + 4 + ln]


def main(src, dst):
    data = bytearray(open(src, "rb").read())
    changed = 0
    for i, off, cnt, comp, raw in list(read_chunks(data)):
        if comp != 2:
            continue
        root = nbtlib.File.parse(io.BytesIO(zlib.decompress(raw)))
        hit = 0
        for be in root.get("block_entities", []):
            if str(be.get("id")) == "create:steam_engine" and (int(be["x"]), int(be["y"]), int(be["z"])) in ENGINES:
                if int(be.get("ScrollValue", 0)) != 0:
                    be["ScrollValue"] = Int(0)
                    hit += 1
        if not hit:
            continue
        buf = io.BytesIO()
        root.write(buf)
        body = zlib.compress(buf.getvalue())
        payload = struct.pack(">i", len(body) + 1) + bytes([2]) + body
        need = -(-len(payload) // 4096)
        if need <= cnt:
            p = off * 4096
            data[p:p + cnt * 4096] = payload + b"\0" * (cnt * 4096 - len(payload))
        else:                                   # append at the end of the file
            new_off = len(data) // 4096
            data += payload + b"\0" * (need * 4096 - len(payload))
            data[i * 4:i * 4 + 4] = new_off.to_bytes(3, "big") + bytes([need])
        changed += hit
        print("chunk", i, "engines reset:", hit)
    open(dst, "wb").write(data)
    print("total engines reset:", changed)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])

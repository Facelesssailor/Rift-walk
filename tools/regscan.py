import io, zlib, struct, glob, os, nbtlib
def scan(world, x0,x1,z0,z1,y0,y1):
    bes={}
    for f in glob.glob(os.path.join(world,'region','*.mca')):
        d=open(f,'rb').read()
        for i in range(1024):
            off=int.from_bytes(d[i*4:i*4+3],'big')
            if not off: continue
            p=off*4096; ln=struct.unpack('>i',d[p:p+4])[0]
            if d[p+4]!=2: continue
            root=nbtlib.File.parse(io.BytesIO(zlib.decompress(d[p+5:p+4+ln])))
            for be in root.get('block_entities',[]):
                x,y,z=int(be['x']),int(be['y']),int(be['z'])
                if x0<=x<=x1 and z0<=z<=z1 and y0<=y<=y1: bes[(x,y,z)]=be
    return bes

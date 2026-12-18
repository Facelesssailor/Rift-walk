import pickle, sys, collections, math
name=sys.argv[1]
boxes,S,ctrl=pickle.load(open(f'/home/claude/audit/{name}.pkl','rb'))
DIR={'north':(0,-1),'south':(0,1),'west':(-1,0),'east':(1,0)}
# ---- collision rail slabs: (x0,x1,z0,z1,y0,y1, surface y, block, dir)
slabs=[]
for (x,y,z,_,p) in S:
    k=p.get('kind')
    if k not in ('rail','floor','deck'): continue
    for d,(dx,dz) in DIR.items():
        if p.get('rail_'+d)!='true': continue
        if k=='rail': y0,y1,surf=y,y+1.5,y
        elif k=='floor': y0,y1,surf=y+0.5,y+2.0,y+1.0
        else: y0,y1,surf=y,y+2.0,y+0.5
        if dx: xe=x+(1 if dx>0 else 0); slabs.append((xe-1/16 if dx>0 else xe, xe if dx>0 else xe+1/16, z, z+1, y0,y1,surf,(x,y,z,k),d))
        else:  ze=z+(1 if dz>0 else 0); slabs.append((x,x+1, ze-1/16 if dz>0 else ze, ze if dz>0 else ze+1/16, y0,y1,surf,(x,y,z,k),d))
# a floor plate with a rail block right above it double-counts the same edge: keep one per (edge plane, cell column, surface)
print(name,'collision rail segments:',len(slabs), collections.Counter(s[7][3] for s in slabs))
def hit(x0,x1,y0,y1,z0,z1):
    return [b for b in boxes if b[0][0]<x1 and b[1][0]>x0 and b[0][1]<y1 and b[1][1]>y0 and b[0][2]<z1 and b[1][2]>z0]
# ---- A: is there anything to see where the collision rail is?
bare=[]; offs=[]; tops=[]
for (x0,x1,z0,z1,y0,y1,surf,blk,d) in slabs:
    dx,dz=DIR[d]; cov=0
    for i in range(5):
        t=(i+0.5)/5
        if dx: px0,px1=(x0+x1)/2-0.3,(x0+x1)/2+0.3; pz0,pz1=z0+t-0.05,z0+t+0.05
        else:  pz0,pz1=(z0+z1)/2-0.3,(z0+z1)/2+0.3; px0,px1=x0+t-0.05,x0+t+0.05
        h=hit(px0,px1,surf+0.45,surf+1.3,pz0,pz1)
        if h: cov+=1
    if cov<=1: bare.append((blk,d,cov))
    # top bar near this edge
    if dx: h=hit((x0+x1)/2-0.6,(x0+x1)/2+0.6,surf+0.6,surf+1.6,z0+0.1,z1-0.1)
    else:  h=hit(x0+0.1,x1-0.1,surf+0.6,surf+1.6,(z0+z1)/2-0.6,(z0+z1)/2+0.6)
    bars=[b for b in h if (b[1][1]-b[0][1])<=0.2 and ((b[1][2]-b[0][2])>=0.8 if dx else (b[1][0]-b[0][0])>=0.8) and ((b[1][0]-b[0][0])<=0.25 if dx else (b[1][2]-b[0][2])<=0.25)]
    if bars:
        b=max(bars,key=lambda b:b[1][1])
        c=((b[0][0]+b[1][0])/2-(x0+x1)/2)*dx if dx else ((b[0][2]+b[1][2])/2-(z0+z1)/2)*dz
        offs.append(round(c,2)); tops.append(round(b[1][1]-surf,2))
print(' A. collision rails with nothing visible there:',len(bare),'of',len(slabs))
print('    by kind:',collections.Counter(b[0][3] for b in bare))
print('    examples:',bare[:8])
print('    visible top bar offset from the collision plane (+ = outward), blocks:',collections.Counter(offs).most_common(8))
print('    visible top bar height above the walking surface, blocks:',collections.Counter(tops).most_common(8))
# ---- C: visible rail bars with no collision
surfaces=collections.defaultdict(list)
for (x,y,z,_,p) in S:
    k=p.get('kind'); top={'solid':y+1,'floor':y+1,'deck':y+0.5,'step':y+0.5}.get(k)
    if top is not None: surfaces[(x,z)].append(top)
bars=[]
for b in boxes:
    w,h,dp=b[1][0]-b[0][0],b[1][1]-b[0][1],b[1][2]-b[0][2]
    if h<=0.16 and ((w>=0.9 and dp<=0.2) or (dp>=0.9 and w<=0.2)): bars.append(b)
ung=collections.Counter(); tot=0; ungl=0; ex=[]
for b in bars:
    alongx=(b[1][0]-b[0][0])>(b[1][2]-b[0][2]); top=b[1][1]
    L=(b[1][0]-b[0][0]) if alongx else (b[1][2]-b[0][2]); n=max(1,int(L/0.5))
    for i in range(n):
        t=(i+0.5)/n
        px=b[0][0]+t*(b[1][0]-b[0][0]) if alongx else (b[0][0]+b[1][0])/2
        pz=(b[0][2]+b[1][2])/2 if alongx else b[0][2]+t*(b[1][2]-b[0][2])
        # is this a handrail: a walking surface 0.8..1.3 below it within 0.7
        near=[sy for (sx,sz),tops_ in surfaces.items() if abs(sx+0.5-px)<=1.0 and abs(sz+0.5-pz)<=1.0 for sy in tops_ if 0.8<=top-sy<=1.3]
        if not near: continue
        tot+=L/n
        g=[s for s in slabs if s[0]-0.4<=px<=s[1]+0.4 and s[2]-0.4<=pz<=s[3]+0.4 and s[4]<=top-0.3<=s[5]+0.2]
        if not g:
            ungl+=L/n; ung[(round(px),round(top),round(pz))]+=1
            if len(ex)<10: ex.append((round(px,2),round(top,2),round(pz,2),b[2]))
print(f' C. handrail-height bars in the model: {tot:.0f} blocks of rail; with no collision behind them: {ungl:.0f} blocks')
print('    examples:',ex[:10])
print('    by height:',sorted(collections.Counter(k[1] for k in ung.elements()).items()))

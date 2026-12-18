import json, math, pickle, sys, collections
A='/home/claude/pkg/RiftWalk/src/main/resources/assets/riftwalk/machine/'
def rx(a): c,s=math.cos(a),math.sin(a); return [[1,0,0],[0,c,-s],[0,s,c]]
def ry(a): c,s=math.cos(a),math.sin(a); return [[c,0,s],[0,1,0],[-s,0,c]]
def rz(a): c,s=math.cos(a),math.sin(a); return [[c,-s,0],[s,c,0],[0,0,1]]
def mm(a,b): return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
def mv(m,v): return [sum(m[i][k]*v[k] for k in range(3)) for i in range(3)]
def rxyz(r): return mm(mm(rx(r[0]),ry(r[1])),rz(r[2]))   # Quaternionf.rotationXYZ = Rx*Ry*Rz
def flatten(model_root, ctrl, yrot_deg):
    out=[]
    R0=ry(math.radians(-yrot_deg)); T0=[ctrl[0]+0.5, ctrl[1], ctrl[2]+0.5]
    def walk(n,R,T,path):
        if n.get('show')=='wreck': return
        p=n.get('pos',[0,0,0]); r=n.get('rot',[0,0,0])
        T2=[T[i]+mv(R,p)[i] for i in range(3)]; R2=mm(R,rxyz(r))
        for b in n.get('boxes',[]):
            c=b[0:3]; sz=b[3:6]; br=b[6:9]
            Rb=mm(R2,rxyz(br)); cw=[T2[i]+mv(R2,c)[i] for i in range(3)]
            lo=[1e9]*3; hi=[-1e9]*3
            for sx in (-.5,.5):
                for sy in (-.5,.5):
                    for sz_ in (-.5,.5):
                        q=mv(Rb,[sx*sz[0],sy*sz[1],sz_*sz[2]])
                        for i in range(3):
                            lo[i]=min(lo[i],cw[i]+q[i]); hi[i]=max(hi[i],cw[i]+q[i])
            out.append((lo,hi,n.get('name',path),b[9]))
        for i,ch in enumerate(n.get('children',[])): walk(ch,R2,T2,path+'/'+str(ch.get('name',i)))
    walk(model_root,R0,T0,'')
    return out
YROT={'south':0,'west':90,'north':180,'east':270}
if __name__=='__main__':
    B=pickle.load(open('/home/claude/audit/blocks.pkl','rb'))
    name,ctrlname,key=sys.argv[1],sys.argv[2],sys.argv[3]
    ctrl=[b for b in B if b[3]=='riftwalk:'+ctrlname][0]
    d=json.load(open(A+name+'.json'))
    yr=YROT[ctrl[4]['facing']]
    if len(sys.argv)>4 and sys.argv[4]=='gen': yr=-(180-yr)
    boxes=flatten(d[key],ctrl[:3],yr)
    lo=[min(b[0][i] for b in boxes) for i in range(3)]; hi=[max(b[1][i] for b in boxes) for i in range(3)]
    print('model bounds',[round(v,2) for v in lo],[round(v,2) for v in hi],len(boxes))
    S=[b for b in B if b[3]=='riftwalk:rift_structure' and lo[0]-3<=b[0]<=hi[0]+3 and lo[2]-3<=b[2]<=hi[2]+3]
    print('structure blocks',len(S),'x',min(b[0] for b in S),max(b[0] for b in S),'y',min(b[1] for b in S),max(b[1] for b in S),'z',min(b[2] for b in S),max(b[2] for b in S))
    pickle.dump((boxes,S,ctrl),open(f'/home/claude/audit/{name}.pkl','wb'))

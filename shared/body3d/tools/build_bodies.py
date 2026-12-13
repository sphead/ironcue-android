# MakeHuman (CC0) male/female: arms lowered, face and chest smoothed into mannequins,
# muscle groups baked into a texture (region id + dark muscle lines), for the 3D sample.
import numpy as np, json, base64
from PIL import Image
D='/tmp/mhsrc/makehuman-1.3.0/makehuman/data/'
V=[];VT=[];F=[];grp=None
for line in open(D+'3dobjs/base.obj'):
    if line.startswith('v '): V.append([float(x) for x in line.split()[1:4]])
    elif line.startswith('vt '): VT.append([float(x) for x in line.split()[1:3]])
    elif line.startswith('g '): grp=line.split()[1]
    elif line.startswith('f ') and grp=='body':
        F.append([(int(t.split('/')[0])-1,int(t.split('/')[1])-1) for t in line.split()[1:]])
V=np.array(V); VT=np.array(VT); N=len(V)
TRI=[]
for f in F:
    TRI.append([f[0],f[1],f[2]])
    if len(f)==4: TRI.append([f[0],f[2],f[3]])
TRI=np.array(TRI)            # (T,3,2) -> vertex, uv
TV=TRI[:,:,0]; TUV=TRI[:,:,1]
def target(name):
    off=np.zeros_like(V)
    for line in open(D+'targets/'+name):
        if line[0]=='#' or not line.strip(): continue
        p=line.split(); off[int(p[0])]=[float(p[1]),float(p[2]),float(p[3])]
    return off
sk=json.load(open(D+'rigs/default.mhskel')); Wj=json.load(open(D+'rigs/default_weights.mhw'))['weights']; bones=sk['bones']
names=list(Wj.keys()); bidx={n:i for i,n in enumerate(names)}
Wm=np.zeros((N,len(names)))
for n,l in Wj.items():
    for vi,w in l: Wm[vi,bidx[n]]=w
s=Wm.sum(1,keepdims=True); Wm=np.divide(Wm,s,out=np.zeros_like(Wm),where=s>0)
def desc(b):
    out={b}; ch=True
    while ch:
        ch=False
        for k,v in bones.items():
            if v['parent'] in out and k not in out: out.add(k); ch=True
    return out
def jpos(v,j): return v[sk['joints'][j]].mean(0)
def wsum(bs): return Wm[:,[bidx[b] for b in bs if b in bidx]].sum(1)
# bone groups
G={}
G['head']=wsum(desc('head')|{'neck03'})
G['neck']=wsum(['neck01','neck02'])
G['torso']=wsum(['spine01','spine02','spine03','spine04','spine05','breast.L','breast.R','root'])
G['pelvis']=wsum(['pelvis.L','pelvis.R'])
for sd in 'LR':
    G['shoulder'+sd]=wsum(['clavicle.'+sd,'shoulder01.'+sd])
    G['upperarm'+sd]=wsum(['upperarm01.'+sd,'upperarm02.'+sd])
    G['lowerarm'+sd]=wsum(['lowerarm01.'+sd,'lowerarm02.'+sd])
    G['hand'+sd]=wsum(desc('wrist.'+sd))
    G['upperleg'+sd]=wsum(['upperleg01.'+sd,'upperleg02.'+sd])
    G['lowerleg'+sd]=wsum(['lowerleg01.'+sd,'lowerleg02.'+sd])
    G['foot'+sd]=wsum(desc('foot.'+sd))
GN=list(G.keys()); GM=np.stack([G[k] for k in GN],1)
# neighbours for smoothing
nb=[set() for _ in range(N)]
for t in TV:
    for a in range(3):
        nb[t[a]].update(t[[b for b in range(3) if b!=a]])
nb=[np.array(sorted(x)) for x in nb]
def smooth(v,mask,it,lam=.5):
    ids=np.where(mask)[0]
    for _ in range(it):
        avg=np.array([v[nb[i]].mean(0) if len(nb[i]) else v[i] for i in ids])
        v[ids]+= lam*(avg-v[ids])
    return v
def rotz(p,c,a):
    ca,sa=np.cos(a),np.sin(a); d=p-c
    return c+np.stack([d[:,0]*ca-d[:,1]*sa, d[:,0]*sa+d[:,1]*ca, d[:,2]],1)
def lower_arms(v,deg):
    out=v.copy()
    for sd in 'LR':
        sh=jpos(v,f'shoulder01.{sd}____head'); ua=jpos(v,f'upperarm01.{sd}____head')
        th=np.radians(deg)*(-1 if ua[0]>0 else 1)
        wa=wsum(desc(f'upperarm01.{sd}')); ws=wsum([f'shoulder01.{sd}'])
        p1=rotz(v,sh,th*.2); ua1=rotz(ua[None],sh,th*.2)[0]; p2=rotz(p1,ua1,th*.8)
        out+=ws[:,None]*(p1-v)+wa[:,None]*(p2-v)
    return out
REG=['empty','skin','other','chest','core','shoulders','upperback','back','arms','armsback','legs','legsback','glutes','calves']
R={n:i for i,n in enumerate(REG)}
SZ=2048
def build(g,mix,deg):
    v=V.copy()
    for race in ['african','asian','caucasian']: v+=target(f'macrodetails/{race}-{g}-young.target')/3
    for m,w in mix.items(): v+=w*target(f'macrodetails/universal-{g}-young-{m}-averageweight.target')
    # mannequin: smooth face details and nipples
    hw=GM[:,GN.index('head')]
    def taubin(v,mask,it,lam=.55,mu=-.58):
        for _ in range(it):
            v=smooth(v,mask,1,lam); v=smooth(v,mask,1,mu)
        return v
    v=taubin(v,hw>0.55,45)
    v=taubin(v,hw>0.3,6)
    for sd in 'LR':
        nip=v[sk['joints'][f'breast.{sd}____tail']].mean(0)
        v=smooth(v,np.linalg.norm(v-nip,axis=1)<0.45,25,.6)
    def chain_rot(v,root,pivot_joint,ang,share=None):
        out=v.copy(); c=jpos(v,pivot_joint); w=wsum(desc(root))
        out+=w[:,None]*(rotz(v,c,ang)-v); return out
    for sd in 'LR':
        a=jpos(v,f'upperarm01.{sd}____head'); b=jpos(v,f'lowerarm01.{sd}____head'); d=b-a
        cur=np.degrees(np.arctan2(abs(d[0]),-d[1])); want=8.2
        sgn=-1 if a[0]>0 else 1
        v=chain_rot(v,f'upperarm01.{sd}',f'upperarm01.{sd}____head',np.radians(cur-want)*sgn)
        a=jpos(v,f'upperleg01.{sd}____head'); b=jpos(v,f'lowerleg01.{sd}____head'); d=b-a
        cur=np.degrees(np.arctan2(d[0]*(1 if a[0]>0 else -1),-d[1])); want=-1.8
        v=chain_rot(v,f'upperleg01.{sd}',f'upperleg01.{sd}____head',np.radians(cur-want)*sgn)
        a=jpos(v,f'lowerleg01.{sd}____head'); b=jpos(v,f'foot.{sd}____head'); d=b-a
        cur=np.degrees(np.arctan2(d[0]*(1 if a[0]>0 else -1),-d[1])); want=-0.4
        v=chain_rot(v,f'lowerleg01.{sd}',f'lowerleg01.{sd}____head',np.radians(cur-want)*sgn)
        # elbow: forearm in line with the upper arm when seen from the side (keep 8 deg natural bend)
        sh=jpos(v,f'upperarm01.{sd}____head'); el=jpos(v,f'lowerarm01.{sd}____head'); wr=jpos(v,f'wrist.{sd}____head')
        u=el-sh; f=wr-el
        au=np.arctan2(u[2],-u[1]); af=np.arctan2(f[2],-f[1]); da=(af-au)-np.radians(8)
        w=wsum(desc(f'lowerarm01.{sd}'))
        c=el; d=v-c; ca,sa=np.cos(da),np.sin(da)
        rx=c+np.stack([d[:,0], d[:,1]*ca-d[:,2]*sa, d[:,1]*sa+d[:,2]*ca],1)
        v=v+w[:,None]*(rx-v)
        # hands 18% smaller, scaled about the wrist
        wr=jpos(v,f'wrist.{sd}____head'); w=wsum(desc(f'wrist.{sd}'))
        v=v+w[:,None]*((wr+(v-wr)*0.82)-v)
    m=v*0.1  # metres
    shY=jpos(m,'shoulder01.L____head')[1]; hipY=jpos(m,'upperleg01.L____head')[1]
    ua={sd:jpos(m,f'upperarm01.{sd}____head') for sd in 'LR'}
    knee={sd:jpos(m,f'lowerleg01.{sd}____head') for sd in 'LR'}
    ankle={sd:jpos(m,f'foot.{sd}____head') for sd in 'LR'}
    # frontness: torso vs local centre per height, limbs vs local centre per bone & height
    y,z=m[:,1],m[:,2]
    front=np.zeros(N)
    prim=np.array(GN)[GM.argmax(1)]
    primk=np.where(np.isin(prim,['torso','pelvis','neck']),'core',prim)
    for key in set(primk):
        ids=np.where(primk==key)[0]
        if not len(ids): continue
        bb=np.linspace(y[ids].min(),y[ids].max()+1e-6,30); b2=np.clip(np.digitize(y[ids],bb),1,29)
        for b in range(1,30):
            mm=ids[b2==b]
            if len(mm): front[mm]=z[mm]-(z[mm].min()+z[mm].max())/2
    # bake texture
    reg=np.zeros((SZ,SZ),np.uint8); P=np.zeros((SZ,SZ,3),np.float32); NN=np.zeros((SZ,SZ,3),np.float32); A=np.zeros((SZ,SZ,len(GN)),np.float32); FR=np.zeros((SZ,SZ),np.float32)
    fn=np.cross(m[TV[:,1]]-m[TV[:,0]],m[TV[:,2]]-m[TV[:,0]]); vn=np.zeros_like(m)
    for k in range(3): np.add.at(vn,TV[:,k],fn)
    vn/=np.linalg.norm(vn,axis=1,keepdims=True)+1e-12
    uv=VT[TUV]*(SZ-1); uv[...,1]=(SZ-1)-uv[...,1]
    for t in range(len(TV)):
        a,b,c=uv[t]
        x0,y0=np.floor(np.minimum(np.minimum(a,b),c)).astype(int); x1,y1=np.ceil(np.maximum(np.maximum(a,b),c)).astype(int)
        x0,y0=max(x0,0),max(y0,0); x1,y1=min(x1,SZ-1),min(y1,SZ-1)
        xs,ys=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
        den=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
        if abs(den)<1e-9: continue
        l1=((b[1]-c[1])*(xs-c[0])+(c[0]-b[0])*(ys-c[1]))/den; l2=((c[1]-a[1])*(xs-c[0])+(a[0]-c[0])*(ys-c[1]))/den; l3=1-l1-l2
        ins=(l1>=-.02)&(l2>=-.02)&(l3>=-.02)
        if not ins.any(): continue
        iy=(ys[ins]-.5).astype(int); ix=(xs[ins]-.5).astype(int); L=np.stack([l1[ins],l2[ins],l3[ins]],1)
        vi=TV[t]
        P[iy,ix]=L@m[vi]; NN[iy,ix]=L@vn[vi]; A[iy,ix]=L@GM[vi]; FR[iy,ix]=L@front[vi]; reg[iy,ix]=1
    filled=reg>0
    px,py,pz=P[...,0],P[...,1],P[...,2]
    gi=A.argmax(2); gname=np.array(GN)[gi]
    import trimesh
    from trimesh.ray.ray_pyembree import RayMeshIntersector
    BM=np.load('/tmp/bp/bpmesh.npz'); meta=json.load(open('/tmp/bp/bpmesh.json'))
    isbone=np.array([k=='bone' for k in meta['kind']])
    bpm=trimesh.Trimesh(BM['V'],BM['F'],process=False); FL=BM['L']
    BP=BM['V']
    mh_lo,mh_hi=m[:,1].min(),m[:,1].max(); bp_lo,bp_hi=BP[:,1].min(),BP[:,1].max()
    sc=(bp_hi-bp_lo)/(mh_hi-mh_lo)
    def chestz(pts,lo,hi):
        y=lo+(hi-lo)*0.72; sl=pts[(np.abs(pts[:,1]-y)<0.02)&(np.abs(pts[:,0])<0.12)]; return (sl[:,2].min()+sl[:,2].max())/2
    mz=chestz(m,mh_lo,mh_hi); bz=chestz(BP,bp_lo,bp_hi)
    Q=np.stack([px*sc,(py-mh_lo)*sc+bp_lo,(pz-mz)*sc+bz],2)
    fl=filled.ravel(); qq=Q.reshape(-1,3)[fl]; nn=NN.reshape(-1,3)[fl]; nn/=np.linalg.norm(nn,axis=1,keepdims=True)+1e-9
    ri=RayMeshIntersector(bpm)
    org=qq+nn*0.06
    tri=ri.intersects_first(org,-nn)
    hitlab=np.full(len(qq),-1)
    ok=tri>=0
    # how deep the hit is: ignore hits far inside (ray went through a gap)
    ftri=bpm.triangles[tri[ok]].mean(1); depth=np.einsum('ij,ij->i',org[ok]-ftri,nn[ok])
    l=FL[tri[ok]]; good=(depth<0.13)&~isbone[l]
    tmp=np.full(ok.sum(),-1); tmp[good]=l[good]; hitlab[ok]=tmp
    # fallback for limbs where the trace missed: nearest muscle within 4 cm
    from scipy.spatial import cKDTree
    S=np.load('/tmp/bp/samples.npz'); smeta=json.load(open('/tmp/bp/samples.json'))
    keep=np.array([k=='muscle' and 'platysma' not in n.lower() for n,k in zip(smeta['names'],smeta['kind'])])[S['L']]
    name2id={n:i for i,n in enumerate(meta['names'])}
    sl=np.array([name2id.get(n,-1) for n in smeta['names']])[S['L'][keep]]
    tree=cKDTree(S['P'][keep])
    gfl=gname.ravel()[fl]
    limb=np.isin(gfl,['lowerarmL','lowerarmR','upperarmL','upperarmR','lowerlegL','lowerlegR'])&(hitlab<0)
    if limb.any():
        dd,ii=tree.query(qq[limb],k=1,workers=-1); hitlab[np.where(limb)[0]]=np.where(dd<0.04,sl[ii],-1)
    lab=np.full(SZ*SZ,-1); lab[np.where(fl)[0]]=hitlab; lab=lab.reshape(SZ,SZ)
    GRX=[('chest',r'pectoralis major'),('shoulders',r'deltoid'),
      ('arms',r'biceps brachii|brachialis|brachioradialis|coracobrachialis|flexor carpi|flexor digitorum superficialis|flexor digitorum profundus|flexor pollicis longus|palmaris longus|pronator'),
      ('armsback',r'triceps|anconeus|extensor carpi|extensor digitorum(?! longus|brevis)|extensor digiti minimi|extensor pollicis|abductor pollicis longus|extensor indicis|supinator'),
      ('core',r'rectus abdominis|external oblique|internal oblique|serratus anterior|pyramidalis|intercostal|iliacus'),
      ('upperback',r'trapezius|rhomboid|infraspinatus|teres minor|supraspinatus|levator scapulae'),
      ('back',r'serratus posterior|latissimus|teres major|iliocostalis|longissimus|spinalis|multifidus|quadratus lumborum'),
      ('glutes',r'gluteus|tensor fasciae latae|piriformis'),
      ('legs',r'rectus femoris|vastus|sartorius|adductor longus|adductor brevis|adductor magnus|gracilis|pectineus'),
      ('legsback',r'biceps femoris|semitendinosus|semimembranosus'),
      ('calves',r'gastrocnemius|soleus|plantaris')]
    import re as _re
    m2g=np.full(len(meta['names'])+1,R['other'])
    for i,nm in enumerate(meta['names']):
        for gname_,rx in GRX:
            if _re.search(rx,nm.lower()): m2g[i]=R[gname_]; break
    out=np.where(lab>=0,m2g[np.maximum(lab,0)],R['skin']).astype(np.uint8)
    if False:
        import collections
        oth=lab[(out==R['other'])]; cnt=collections.Counter(oth.tolist())
        print([(meta['names'][k],v) for k,v in cnt.most_common(25)])
    # head, hands and feet stay plain mannequin skin
    out[np.isin(gname,['head','handL','handR','footL','footR'])]=R['skin']
    lab[np.isin(gname,['head','handL','handR','footL','footR'])]=-1
    out[~filled]=R['empty']
    # a dark line wherever one muscle meets another (or meets skin)
    # simpler outlines: merge small muscles into the big ones people know
    UNITS=[('pec',r'pectoralis major'),('delt',r'deltoid'),('biceps',r'biceps brachii|brachialis|coracobrachialis'),('triceps',r'triceps|anconeus'),
      ('forearm_f',r'brachioradialis|flexor (carpi|digitorum superficialis|digitorum profundus|pollicis longus)|palmaris|pronator'),
      ('forearm_b',r'extensor (carpi|digitorum(?! longus|brevis)|digiti minimi|pollicis|indicis)|abductor pollicis longus|supinator'),
      ('abs',r'rectus abdominis|pyramidalis'),('oblique',r'oblique|intercostal'),('serratus',r'serratus anterior'),
      ('traps',r'trapezius|levator scapulae|rhomboid|supraspinatus'),('scap',r'infraspinatus|teres'),('lats',r'latissimus|serratus posterior'),
      ('erector',r'iliocostalis|longissimus|spinalis|multifidus|quadratus lumborum'),('glutes',r'gluteus|tensor fasciae|piriformis'),
      ('rf',r'rectus femoris|vastus intermedius'),('vl',r'vastus lateralis'),('vm',r'vastus medialis'),('sart',r'sartorius'),('add',r'adductor|gracilis|pectineus|iliacus'),
      ('hl',r'biceps femoris'),('hm',r'semitendinosus|semimembranosus'),('gastro',r'gastrocnemius'),('soleus',r'soleus|plantaris')]
    uid=np.full(len(meta['names']),-2)
    for i,nm in enumerate(meta['names']):
        side=0 if nm.lower().startswith('left') else 1
        for j,(u,rx) in enumerate(UNITS):
            if _re.search(rx,nm.lower()): uid[i]=j*2+side; break
    ul=np.where(lab>=0,uid[np.maximum(lab,0)],-1)
    line=np.zeros((SZ,SZ),bool)
    for dy,dx in ((0,1),(1,0),(1,1),(1,-1),(0,2),(2,0)):
        la=ul; lb=np.roll(np.roll(ul,dy,0),dx,1); ob=np.roll(np.roll(out,dy,0),dx,1)
        pb=np.roll(np.roll(P,dy,0),dx,1); close=np.linalg.norm(P-pb,axis=2)<0.02
        line|=(la!=lb)&(out!=0)&(ob!=0)&close&~((la<0)&(lb<0))&~((la==-2)&(lb<0))&~((lb==-2)&(la<0))
    from scipy import ndimage
    cc,nc=ndimage.label(line,structure=np.ones((3,3)))
    if nc:
        sizes=ndimage.sum(line,cc,range(1,nc+1)); line&=np.isin(cc,np.where(sizes>=35)[0]+1)
    line=line|(np.roll(line,1,0)&(out!=0))|(np.roll(line,1,1)&(out!=0))
    # pad islands so mip/bilinear never samples empty
    for _ in range(6):
        e=out==0
        for dy,dx in ((0,1),(0,-1),(1,0),(-1,0)):
            nbv=np.roll(np.roll(out,dy,0),dx,1); nbl=np.roll(np.roll(line,dy,0),dx,1)
            take=e&(nbv!=0); out[take]=nbv[take]; line[take]=nbl[take]; e=out==0
    img=np.stack([out*18,line.astype(np.uint8)*255,np.zeros_like(out)],2).astype(np.uint8)
    Image.fromarray(img).save(f'/home/claude/bodies/view/{g}_regions.png')
    # mesh: split vertices per (v,uv)
    pairs={}
    vi=[];ti=[];idx=np.zeros(TV.shape,int)
    for t in range(len(TV)):
        for k in range(3):
            key=(TV[t,k],TUV[t,k])
            if key not in pairs: pairs[key]=len(vi); vi.append(key)
            idx[t,k]=pairs[key]
    vi=np.array(vi)
    pos=m[vi[:,0]].astype('<f4'); uvs=VT[vi[:,1]].astype('<f4')
    json.dump({'pos':base64.b64encode(pos.tobytes()).decode(),'uv':base64.b64encode(uvs.tobytes()).decode(),'idx':base64.b64encode(idx.astype('<u2').tobytes()).decode(),'vid':base64.b64encode(vi[:,0].astype('<u2').tobytes()).decode(),'names':REG},open(f'/home/claude/bodies/view/{g}.json','w'))
    print(g,len(pos),np.bincount(out.ravel(),minlength=len(REG)))
build('male',{'maxmuscle':.6,'averagemuscle':.4},30)
build('female',{'averagemuscle':.7,'maxmuscle':.3},30)

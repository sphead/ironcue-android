import sys,numpy as np,cv2
sys.path.insert(0,'/home/claude/bench');sys.path.insert(0,'/home/claude/bench/mmap');sys.path.insert(0,'/home/claude/bench/mm2')
from scipy import ndimage as nd
from scipy.spatial import cKDTree
from groups import *
from fine import subdivide
from map3d import project,normals
import map3d2 as M2
SLOTS={'chest':3,'core':4,'shoulders':5,'upperback':6,'back':7,'arms':8,'armsback':9,'legs':10,'legsback':11,'glutes':12,'calves':13}
GROUPS=['chest','shoulders','arms','armsback','core','upperback','back','glutes','legs','legsback','calves']
GI=[SLOTS[g] for g in GROUPS]+[1]
TOG={'chest':0,'shoulders':1,'biceps':2,'triceps':3,'abs':4,'obliques':4,'traps':5,'upperback':5,'lats':5,'neck':5,'lowerback':6,'glutes':7,'quads':8,'hamstrings':9,'calves':10,'none':11}
def gidx(f):
    f=int(f);G=f%32;view=(f//32)//100000;nm=NAMES[G]
    if nm=='forearms': return 2 if view in (0,2) else 3
    return TOG[nm]
def slot(f): return GI[gidx(f)]
def isb(a,b):
    a=int(a);b=int(b)
    if a==b: return False
    ga,gb=gidx(a),gidx(b)
    if ga!=gb: return True
    return ((a//32)//100000)==((b//32)//100000)
_cache={}
def maps(path,x0,x1,cxs,rules,gzs):
    key=(path,tuple(x0),tuple(x1))
    if key in _cache: return _cache[key]
    Gs=[];R=None
    H,W=cv2.imread(path,0).shape
    Gt=np.zeros((H,W),np.int16);Rt=np.zeros((H,W),np.int32);line_all=None
    for (cx,rule,gz,xa,xb) in zip(cxs,rules,gzs,x0,x1):
        G,line,lab=groupmap(path,xa,xb,cx,rule,gz)
        box=np.zeros((H,W),bool);box[:,xa:xb]=True
        Gt[box]=G[box];Rt[box]=lab[box]
        line_all=line if line_all is None else np.maximum(line_all,line)
    sz=np.bincount(Rt.ravel());tiny=sz[Rt]<250
    bg=np.unique(np.r_[Rt[0],Rt[-1],Rt[:,0],Rt[:,-1]]);bg=bg[bg>0]
    invalid=(line_all>0)|(tiny&(Rt>0))|np.isin(Rt,bg)
    d,(iy,ix)=nd.distance_transform_edt(invalid,return_indices=True)
    Gt=Gt[iy,ix];Rt=Rt[iy,ix]
    _cache[key]=(Gt,Rt);return Gt,Rt
def LABELER(which):
    c=M2.CFG[which];V=np.load(f'/home/claude/bench/{c["mesh"]}_V.npy');F=np.load(f'/home/claude/bench/{c["mesh"]}_F.npy')
    for _ in range(2):V,F=subdivide(V,F)
    Nd=normals(V,F);tree=cKDTree(V)
    cs=M2.sidecentre(c['side'])
    Gfb,Rfb=maps(c['img'],[100,1650],[950,2450],[c['cf'],c['cb']],[front_rule,back_rule],[True,False])
    Gs,Rs=maps(c['side'],[1000],[1650],[cs],[side_rule],[False])
    ymin,ymax=V[:,1].min(),V[:,1].max();s=(c['bot']-c['top'])/(ymax-ymin)
    def evalL(Q):
        N=Nd[tree.query(Q)[1]];arm=(np.abs(Q[:,0])>0.26)&(Q[:,1]>-0.25)
        us=(np.abs(N[:,0])>np.abs(N[:,2]))&(~arm);front=N[:,2]>=0
        out=np.zeros(len(Q),np.int64)
        for view in (0,1,2):
            m=(us if view==2 else (~us)&(front if view==0 else ~front))
            if not m.any(): continue
            q=Q[m]
            if view==2:
                px=cs-q[:,2]*s;py=c['bot']-(q[:,1]-ymin)*s;G,R=Gs,Rs
            else:
                px,py=project(q,c,c['cf'] if view==0 else c['cb'],1 if view==0 else -1);G,R=Gfb,Rfb
            ix=np.clip(np.round(px).astype(int),0,G.shape[1]-1);iy=np.clip(np.round(py).astype(int),0,G.shape[0]-1)
            out[m]=((view*100000+R[iy,ix])*32+G[iy,ix])
        return out
    return evalL

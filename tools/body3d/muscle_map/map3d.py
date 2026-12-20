import sys,numpy as np,cv2
sys.path.insert(0,'/home/claude/bench');sys.path.insert(0,'/home/claude/bench/mmap')
from scipy import ndimage as nd
from groups import *
from fine import subdivide
from view import draw
from PIL import Image
CFG={'male':dict(img='/mnt/user-data/uploads/14a18160-image.jpg',mesh='study',top=73,bot=1376,cf=522,cb=2055,piv_x=0.26,piv_y=0.473,th=13)}
def normals(V,F):
    n=np.zeros_like(V);fn=np.cross(V[F[:,1]]-V[F[:,0]],V[F[:,2]]-V[F[:,0]])
    for k in range(3): np.add.at(n,F[:,k],fn)
    return n/(np.linalg.norm(n,axis=1,keepdims=True)+1e-9)
def project(V,c,cx,sg):
    ymin,ymax=V[:,1].min(),V[:,1].max();s=(c['bot']-c['top'])/(ymax-ymin)
    px=sg*V[:,0]*s;py=-(V[:,1]-ymin)*s;P=np.stack([px,py],1)
    th=np.radians(c['th']);arm=(np.abs(V[:,0])>0.26)&(V[:,1]>-0.25)
    for side in (-1,1):
        m=arm&(np.sign(px)==side);piv=np.array([side*c['piv_x']*s,-(c['piv_y']-ymin)*s])
        d=P[m]-piv;t=np.clip((np.linalg.norm(d,axis=1)-0.05*s)/(0.18*s),0,1);a=side*th*t
        co,si=np.cos(a),np.sin(a);P[m]=piv+np.stack([co*d[:,0]-si*d[:,1],si*d[:,0]+co*d[:,1]],1)
    return cx+P[:,0],c['bot']+P[:,1]
def build(name):
    c=CFG[name];V=np.load(f'/home/claude/bench/{c["mesh"]}_V.npy');F=np.load(f'/home/claude/bench/{c["mesh"]}_F.npy')
    for _ in range(2):V,F=subdivide(V,F)
    Gf,line,lab=groupmap(c['img'],100,950,c['cf'],front_rule)
    Gb,_,_=groupmap(c['img'],1650,2450,c['cb'],back_rule)
    G=np.maximum(Gf,Gb).astype(np.int16)
    thin=cv2.dilate((cv2.imread(c['img'],0)<170).astype(np.uint8),np.ones((3,3),np.uint8))
    free=(line==0)
    dist,(iy,ix)=nd.distance_transform_edt(line>0,return_indices=True)
    G[~free]=G[iy,ix][~free]       # lines take nearest muscle label
    L=np.zeros((2,len(V)),np.int16);LN=np.zeros((2,len(V)),bool)
    for view,(cx,sg) in enumerate(((c['cf'],1),(c['cb'],-1))):
        px,py=project(V,c,cx,sg);ix_=np.clip(px.round().astype(int),0,G.shape[1]-1);iy_=np.clip(py.round().astype(int),0,G.shape[0]-1)
        L[view]=G[iy_,ix_];LN[view]=thin[iy_,ix_]>0
    nz=normals(V,F)[:,2]
    return V,F,L,LN,nz
SETS={'legs':['quads','hamstrings','glutes','calves'],'push':['chest','shoulders','triceps'],'pull':['lats','upperback','traps','biceps','forearms'],'core':['abs','obliques','lowerback'],'biceps':['biceps'],'back':['lats','upperback','traps','lowerback']}
BASE=np.array([226,227,233]);LINEC=np.array([70,76,96]);ACC=np.array([55,105,228])
def colour(L,LN,nz,names):
    front=nz>=0;lab=np.where(front,L[0],L[1]);ln=np.where(front,LN[0],LN[1])
    ids=[ID[n] for n in names];col=np.tile(BASE,(len(lab),1)).astype(float)
    col[np.isin(lab,ids)]=ACC;col[ln]=LINEC
    return col.astype(np.uint8)
if __name__=='__main__':
    V,F,L,LN,nz=build('male');np.savez('male_map.npz',L=L,LN=LN,nz=nz)
    W,H=330,640;views=[(0,'legs'),(np.pi,'legs'),(0,'push'),(np.pi,'pull'),(0,'core'),(0,'biceps'),(np.pi,'back'),(np.pi/2,'push')]
    img=Image.new('RGB',(W*8,H),(255,255,255))
    for j,(yaw,k) in enumerate(views):
        img.paste(Image.fromarray(draw(V,F,colour(L,LN,nz,SETS[k]),yaw,0,W,H,330,np.zeros(3),bg=(255,255,255),ss=2)),(j*W,0))
    img.save('/tmp/b2_male.png')

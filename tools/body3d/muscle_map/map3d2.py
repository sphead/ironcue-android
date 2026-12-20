import sys,numpy as np,cv2
sys.path.insert(0,'/home/claude/bench');sys.path.insert(0,'/home/claude/bench/mmap')
from scipy import ndimage as nd
from groups import *
from fine import subdivide
from view import draw
from PIL import Image
from map3d import project,normals,colour,SETS,BASE
M='/mnt/user-data/uploads/14a18160-image.jpg';FN='/mnt/user-data/uploads/f4ff0381-image.jpg';FO='/mnt/user-data/uploads/1257c372-image.jpg'
CFG={'male':dict(img=M,side=M,mesh='study',top=73,bot=1376,cf=522,cb=2055,cs=1285,piv_x=0.26,piv_y=0.473,th=13),
     'female':dict(img=FN,side=FO,mesh='mann',top=75,bot=1382,cf=508,cb=2065,cs=1285,piv_x=0.26,piv_y=0.47,th=0)}
def sidecentre(p):
    b=cv2.imread(p,0)<200;r=np.nonzero(b[600,1000:1650])[0]+1000;return (r.min()+r.max())/2
def gmap(path,x0,x1,cx,rule,gz=False):
    G,line,lab=groupmap(path,x0,x1,cx,rule,gz)
    free=(line==0);dist,(iy,ix)=nd.distance_transform_edt(line>0,return_indices=True)
    G=G.astype(np.int16);G[~free]=G[iy,ix][~free]
    thin=cv2.dilate((cv2.imread(path,0)<170).astype(np.uint8),np.ones((3,3),np.uint8))
    return G,thin
def build(name):
    c=CFG[name];V=np.load(f'/home/claude/bench/{c["mesh"]}_V.npy');F=np.load(f'/home/claude/bench/{c["mesh"]}_F.npy')
    for _ in range(2):V,F=subdivide(V,F)
    cs=sidecentre(c['side']);print(name,'side centre',cs)
    Gf,tf=gmap(c['img'],100,950,c['cf'],front_rule,True);Gb,tb=gmap(c['img'],1650,2450,c['cb'],back_rule)
    Gs,ts=gmap(c['side'],1000,1650,cs,side_rule)
    G=np.maximum(Gf,Gb);T=np.maximum(tf,tb)
    L=np.zeros((3,len(V)),np.int16);LN=np.zeros((3,len(V)),bool)
    for v,(cx,sg) in enumerate(((c['cf'],1),(c['cb'],-1))):
        px,py=project(V,c,cx,sg);ix=np.clip(px.round().astype(int),0,G.shape[1]-1);iy=np.clip(py.round().astype(int),0,G.shape[0]-1)
        L[v]=G[iy,ix];LN[v]=T[iy,ix]>0
    ymin,ymax=V[:,1].min(),V[:,1].max();s=(c['bot']-c['top'])/(ymax-ymin)
    px=(cs-V[:,2]*s);py=c['bot']-(V[:,1]-ymin)*s
    ix=np.clip(px.round().astype(int),0,Gs.shape[1]-1);iy=np.clip(py.round().astype(int),0,Gs.shape[0]-1)
    L[2]=Gs[iy,ix];LN[2]=ts[iy,ix]>0
    N=normals(V,F);arm=(np.abs(V[:,0])>0.26)&(V[:,1]>-0.25)
    use_side=(np.abs(N[:,0])>np.abs(N[:,2])*1.0)&(~arm)
    return V,F,L,LN,N[:,2],use_side
def pick(L,LN,nz,us,sidepick=True):
    front=nz>=0;lab=np.where(front,L[0],L[1]);ln=np.where(front,LN[0],LN[1])
    if sidepick: lab=np.where(us,L[2],lab);ln=np.where(us,LN[2],ln)
    return lab,ln
def col(lab,ln,names):
    ids=[ID[n] for n in names];c=np.tile(BASE,(len(lab),1)).astype(float);c[np.isin(lab,ids)]=(55,105,228);c[ln]=(70,76,96);return c.astype(np.uint8)
if __name__=='__main__':
    for name in ('male','female'):
        V,F,L,LN,nz,us=build(name);np.savez(f'{name}_map2.npz',L=L,LN=LN,nz=nz,us=us)
        lab,ln=pick(L,LN,nz,us)
        W,H=330,640;views=[(0,'legs'),(np.pi,'legs'),(0,'push'),(np.pi,'pull'),(0,'core'),(np.pi/2,'push'),(np.pi/2,'legs'),(-np.pi/2,'core')]
        img=Image.new('RGB',(W*8,H),(255,255,255))
        for j,(yaw,k) in enumerate(views):
            img.paste(Image.fromarray(draw(V,F,col(lab,ln,SETS[k]),yaw,0,W,H,330,np.zeros(3),bg=(255,255,255),ss=2)),(j*W,0))
        img.save(f'/tmp/b3_{name}.png')

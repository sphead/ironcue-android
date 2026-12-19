# Ironcue muscle map v2: our own bodies, body landmarks + standard anatomy shapes only (no third-party data).
import numpy as np
from scipy.sparse import coo_matrix
GROUPS=['chest','shoulders','arms','armsback','core','upperback','back','glutes','legs','legsback','calves']
CFG={
 'male':dict(S=(0.29,0.52),E=(0.355,0.31),W=(0.48,0.08),rA=0.075,delt=(0.30,0.55,0.105),k=1.0,chestlow=0.36),
 'female':dict(S=(0.20,0.52),E=(0.27,0.27),W=(0.352,0.0),rA=0.058,delt=(0.215,0.55,0.08),k=0.85,chestlow=0.375),
}
def sm(v,lo,hi):
    t=np.clip((v-lo)/(hi-lo),0,1);return t*t*(3-2*t)
def band(v,lo,hi,s=0.02): return sm(v,lo-s,lo+s)*(1-sm(v,hi-s,hi+s))
def seg_t(P,A,B):
    ab=B-A;t=np.clip(((P-A)@ab)/(ab@ab),0,1);q=A+t[:,None]*ab;return np.linalg.norm(P-q,axis=1),t
def build(which,V,F,Q=None):
    c=CFG[which];k=c['k'];x,y,z=V[:,0],V[:,1],V[:,2];a=np.abs(x)
    ys=np.linspace(-0.95,0.95,191)
    m=np.full(len(ys),np.nan);tw=np.full(len(ys),np.nan)
    for i,yy in enumerate(ys):
        s=(np.abs(y-yy)<0.012)&(a<0.2)
        if s.sum()>15:m[i]=(z[s].min()+z[s].max())/2
        s2=(np.abs(y-yy)<0.012)&(a<0.27)
        if s2.sum()>15:tw[i]=a[s2].max()
    ok=~np.isnan(m);MZ=np.interp(ys,ys[ok],m[ok]);midz=np.interp(y,ys,MZ)
    ok=~np.isnan(tw);TW=np.interp(ys,ys[ok],tw[ok]);twy=np.interp(y,ys,TW)
    # torso half width, smoothed
    S=np.array([c['S'][0],c['S'][1],0.]);E=np.array([c['E'][0],c['E'][1],0.]);W=np.array([c['W'][0],c['W'][1],0.])
    P2=np.c_[a,y,np.zeros_like(a)]
    d1,t1=seg_t(P2,S,E);d2,t2=seg_t(P2,E,W)
    dist=np.minimum(d1,d2);rA=c['rA']
    armmask=(1-sm(dist,rA*0.8,rA*1.35))*(a>c['S'][0]-0.02)
    chain=np.where(d1<=d2,t1*0.5,0.5+t2*0.5)
    upperw=1-sm(chain,0.46,0.58);forew=sm(chain,0.42,0.54)
    armsel=armmask>0.3;zcs=np.full(len(ys),np.nan)
    for i,yy in enumerate(ys):
        q=armsel&(np.abs(y-yy)<0.02)
        if q.sum()>12:zcs[i]=np.median(z[q])
    okz=~np.isnan(zcs);ZC=np.interp(ys,ys[okz],zcs[okz]);zc=np.interp(y,ys,ZC)
    if Q is not None:   # evaluate the same map at any points (exact border positions for the app files)
        x,y,z=Q[:,0],Q[:,1],Q[:,2];a=np.abs(x)
        midz=np.interp(y,ys,MZ);twy=np.interp(y,ys,TW);zc=np.interp(y,ys,ZC)
        P2=np.c_[a,y,np.zeros_like(a)]
        d1,t1=seg_t(P2,S,E);d2,t2=seg_t(P2,E,W)
        dist=np.minimum(d1,d2)
        armmask=(1-sm(dist,rA*0.8,rA*1.35))*(a>c['S'][0]-0.02)
        chain=np.where(d1<=d2,t1*0.5,0.5+t2*0.5)
        upperw=1-sm(chain,0.46,0.58);forew=sm(chain,0.42,0.54)
    af=sm(z-zc,-0.01,0.01);ab=1-af
    wdir=(W-E)/np.linalg.norm(W-E);past=((P2-W)@wdir)
    armmask=armmask*(1-sm(past,0.0,0.03))
    front=sm(z-midz,-0.008,0.008);back=1-front
    side_front=sm(z-midz,-0.05,-0.01)   # front plus the flanks (obliques)
    R={}
    # deltoid cap: elongated down the arm, wraps front/side/back
    dc=c['delt'];dd=np.sqrt((a-dc[0])**2+(np.where(y<dc[1],(y-dc[1])*0.75,(y-dc[1])*1.15))**2+((z-midz)*0.9)**2)
    R['shoulders']=(1-sm(dd,dc[2]*0.85,dc[2]*1.35))
    nosh=1-R['shoulders']
    # chest: fan with slanted lower edge, outer edge at the armpit
    ylow=c['chestlow']+0.75*k*np.clip(a,0,0.17)
    ytop=0.575-0.12*np.clip(a,0,0.2)
    inner=1.0  # no gap down the middle of the chest
    outer=1-sm(a,0.165*k+0.02,0.165*k+0.05)
    R['chest']=front*inner*outer*sm(y,ylow-0.015,ylow+0.015)*(1-sm(y,ytop-0.015,ytop+0.015))*nosh*(1-armmask)
    R['arms']=armmask*(upperw*af+forew)*nosh
    R['armsback']=armmask*upperw*ab*nosh
    # core: abs + obliques, to the torso edge (fronts and flanks), below the chest fan, above the hip line
    coreTop=np.minimum(c['chestlow']+0.75*k*np.clip(a,0,0.17),0.47)
    cz=0.07*k+0.0
    R['core']=side_front*sm(y,0.035,0.06)*(1-sm(y,coreTop-0.02,coreTop+0.01))*(1-sm(a,twy-0.012,twy+0.01))*(1-armmask)*nosh*(1-R['chest'])
    # upper back: trapezius diamond (neck to mid back), widest at shoulder line
    dia=a/(0.20*max(k,0.95))+np.where(y>0.54,(y-0.54)/0.17,(0.54-y)/0.24)
    ytr=0.665-0.9*np.clip(a-0.04,0,0.3)
    fr=front
    lo=ytr-0.05-0.07*(1-fr);hi=ytr+0.03+0.03*(1-fr);ain=0.035*fr
    trap=sm(a,ain,ain+0.012)*(1-sm(a,c['S'][0]+0.0,c['S'][0]+0.06))*sm(y,lo,lo+0.03)*(1-sm(y,hi,hi+0.025))*(y>0.5)
    # the colour stops at the base of the neck: the neck (narrowest at y about 0.70) and the head stay plain skin
    R['upperback']=np.maximum(back*(1-sm(dia,0.95,1.08)),trap)*nosh*(1-armmask)*(1-sm(y,0.655,0.68))
    # lats: wing, narrow low, wide high, to the torso edge; lower back (erectors) strip along the spine
    ytl=0.27+1.5*np.clip(a-0.05*k,0,0.2)           # medial top edge slants up toward the armpit
    ytl=np.minimum(0.54-0.24*np.clip(1-a/(0.2*max(k,0.95)),0,1)+0.035,0.49)
    wing=back*sm(a,0.045*k,0.075*k)*(1-sm(a,twy-0.012,twy+0.012))*sm(y,0.06,0.085)*(1-sm(y,ytl-0.015,ytl+0.015))
    lowb=back*(1-sm(a,0.07*k,0.10*k))*band(y,0.06,0.30,0.02)
    R['back']=np.maximum(wing,lowb)*nosh*(1-armmask)*(1-R['upperback'])
    # glutes: rounded, lower border at the gluteal fold
    gl=1-sm(((a-0.10)/0.145)**2+((y-0.0)/np.where(y>0,0.085,0.125))**2,0.6,1.05)
    R['glutes']=back*gl*sm(y,-0.15,-0.11)*(1-armmask)
    leg=1-sm(a,0.27,0.31)
    R['legs']=front*band(y,-0.47,0.04,0.03)*leg*(1-armmask)
    R['legsback']=back*band(y,-0.47,-0.12,0.03)*leg*(1-R['glutes'])*(1-armmask)
    R['calves']=band(y,-0.88,-0.5,0.03)*leg   # calf and shin together
    Wt=np.stack([np.clip(R[g],0,1) for g in GROUPS],1)
    if Q is not None or F is None: return Wt,None
    n=len(V)
    rr=np.concatenate([F[:,0],F[:,1],F[:,2],F[:,1],F[:,2],F[:,0]]);cc2=np.concatenate([F[:,1],F[:,2],F[:,0],F[:,0],F[:,1],F[:,2]])
    A=coo_matrix((np.ones(len(rr)),(rr,cc2)),shape=(n,n)).tocsr();A.data[:]=1
    deg=np.asarray(A.sum(1)).ravel()
    X=np.c_[Wt,np.full(n,0.12)]
    for _ in range(40): X=(A@X+X)/(deg[:,None]+1)
    lab=np.argmax(X,1)
    for _ in range(8):   # remove specks: majority vote of neighbours
        oh=np.eye(12)[lab];cnt=A@oh+oh*0.5;lab=np.argmax(cnt,1)
    return Wt,lab

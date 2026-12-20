import numpy as np,cv2
from scipy import ndimage as nd
NAMES=['none','chest','shoulders','biceps','triceps','forearms','abs','obliques','traps','lats','upperback','lowerback','glutes','quads','hamstrings','calves','neck']
ID={n:i for i,n in enumerate(NAMES)}
def regions(path,dil=3):
    g=cv2.imread(path,0)
    line=(g<150).astype(np.uint8)
    line=cv2.dilate(line,np.ones((3,3),np.uint8),iterations=dil)
    lab,n=nd.label(line==0)
    return g,line,lab,n
def front_rule(dx,y,sx):   # dx = x-cx (signed), returns group name
    a=abs(dx)
    if y<262: return 'none'
    if y<335 and a<70: return 'neck'
    if y<335: return 'traps'
    if y>1290: return 'none'
    if y>690 and a>200 and y<880 and a>200: return 'none' if y>735 else 'forearms'
    armline=135+0.25*(y-430)
    if y>=420 and a>armline:
        return 'biceps' if y<575 else 'forearms'
    if y<425 and a>110: return 'shoulders'
    if y<470: return 'chest'
    if y<700:
        return 'abs' if a<75 else 'obliques'
    if y<1010: return 'quads'
    return 'calves'
def back_rule(dx,y,sx):
    a=abs(dx)
    if y<215: return 'none'
    if y<335 and a<45: return 'neck'
    if y<335: return 'traps'
    if y>1290: return 'none'
    if y>690 and a>200: return 'none' if y>735 else 'forearms'
    armline=140+0.25*(y-430)
    if y>=420 and a>armline:
        return 'triceps' if y<575 else 'forearms'
    if y<430 and a>110: return 'shoulders'
    if y<430: return 'traps' if a<75 else 'upperback'
    ycut=645+55*min(1.0,max(0.0,1-a/100.0))
    if y<ycut: return 'lowerback' if (a<42 or y>=640) else 'lats'
    if y<800: return 'glutes'
    if y<1040: return 'hamstrings'
    return 'calves'
def side_rule(dx,y,sx):
    u=dx
    if y<262: return 'none'
    if y>1290: return 'none'
    if y<335: return 'traps' if u>40 else 'neck'
    if y<430:
        if u<-40: return 'chest'
        return 'shoulders' if u<60 else 'traps'
    if y<640:
        if u<-20: return 'chest' if y<470 else ('abs' if u<-60 else 'obliques')
        return 'lats' if u>70 else ('biceps' if (u<20 and y<575) else ('triceps' if y<575 else 'forearms'))
    if y<735 and u>-25 and u<40 and y<700: return 'forearms'
    if y<650: return 'abs' if u<-20 else 'lowerback'
    if y<700: return 'obliques' if u<-25 else ('glutes' if u>10 else 'none')
    if y<800 and u>0: return 'glutes'
    if y<1010: return 'quads' if u<12 else 'hamstrings'
    return 'calves'
def groupmap(path,x0,x1,cx,rule,giant_zero=False):
    g,line,lab,n=regions(path)
    H,W=lab.shape
    border=set(np.unique(np.r_[lab[0],lab[-1],lab[:,0],lab[:,-1]]))
    ys,xs=np.mgrid[0:H,0:W]
    G=np.zeros((H,W),np.uint8)
    sz=np.bincount(lab.ravel(),minlength=n+1)
    cy=nd.center_of_mass(np.ones_like(lab),lab,range(1,n+1))
    cxs=nd.mean(xs,lab,range(1,n+1))
    inbox=(xs>=x0)&(xs<x1)
    for i in range(1,n+1):
        if i in border or sz[i]<40: continue
        m=(lab==i)&inbox
        if not m.any(): continue
        if sz[i]>(12000 if giant_zero else 25000):     # merged region -> per pixel rule on coarse grid
            yy,xx=np.nonzero(m)
            # rule vectorised through a lookup on 4px grid
            keys=(yy//4,xx//4);cache={}
            res=np.empty(len(yy),np.uint8)
            for j,(a,b) in enumerate(zip(*keys)):
                k=(a,b)
                if k not in cache: cache[k]=ID[rule(b*4-cx,a*4,0)]
                res[j]=cache[k]
            if giant_zero: res[np.isin(res,[ID['abs'],ID['obliques']])]=0
            G[yy,xx]=res
        else:
            yy,xx=np.nonzero(m)
            sub=np.arange(0,len(yy),max(1,len(yy)//400))
            votes=np.bincount([ID[rule(xx[j]-cx,yy[j],0)] for j in sub],minlength=len(NAMES))
            G[m]=votes.argmax()
    knee=1010 if rule is not back_rule else 1040
    for lo,hi in (('quads','calves'),('hamstrings','calves')):
        up=(G==ID[lo])&inbox;dn=(G==ID[hi])&inbox
        both=up|dn
        if rule is back_rule and lo=='quads': continue
        if rule is not back_rule and lo=='hamstrings' and rule is not side_rule: continue
        G[both&(ys<knee)]=ID[lo];G[both&(ys>=knee)]=ID[hi]
    if giant_zero:
        for i in range(1,n+1):
            m=(lab==i)&inbox
            if not m.any(): continue
            if np.isin(G[m],[ID['abs'],ID['obliques']]).any():
                xx=np.nonzero(m.any(0))[0];yy=np.nonzero(m.any(1))[0]
                if xx.max()-xx.min()>125 or yy.max()-yy.min()>200: G[m]=0
    G[(ys>1290)&inbox]=0
    return G,line,lab
if __name__=='__main__':
    import sys
    p='/mnt/user-data/uploads/14a18160-image.jpg'
    Gf,lf,labf=groupmap(p,100,950,522,front_rule)
    Gb,lb,labb=groupmap(p,1650,2450,2055,back_rule)
    G=np.maximum(Gf,Gb)
    np.save('m_G.npy',G);np.save('m_lab.npy',np.where((G>0),labf+0,0))
    import colorsys;pal=np.array([[int(255*c) for c in colorsys.hsv_to_rgb(i/len(NAMES),0.7,0.95)] for i in range(len(NAMES))]);pal[0]=255
    out=pal[G].astype(np.uint8);out[lf>0]=(40,40,40)
    for k,nm in enumerate(NAMES):
        ys,xs=np.nonzero(G==k)
        if k and len(ys):cv2.putText(out,nm,(int(xs.mean())-30,int(ys.mean())),cv2.FONT_HERSHEY_SIMPLEX,0.6,(0,0,0),2)
    cv2.imwrite('/tmp/groups_m.png',out)

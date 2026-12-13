# Sample points on every BodyParts3D muscle (and bone) surface, labelled per muscle, saved for the transfer.
import re, numpy as np, trimesh, json
SRC='/tmp/bp/isa_BP3D_4.0_obj_99/'
rows=[l.rstrip('\n').split('|') for l in open('/tmp/bp/classes.txt')]
def load(f):
    V=[];F=[]
    for line in open(SRC+f):
        if line.startswith('v '): V.append(line.split()[1:4])
        elif line.startswith('f '):
            p=[int(t.split('/')[0])-1 for t in line.split()[1:]]
            for i in range(1,len(p)-1): F.append([p[0],p[i],p[i+1]])
    V=np.array(V,float); return np.stack([V[:,0],V[:,2],-V[:,1]],1)/1000.0, np.array(F,int)
pts=[];lab=[];names=[];kind=[]
for f,n,k in rows:
    if k=='skip' or re.search(r'eyeball|ocul|of eye|tongue|larynx|pharyn|palat|tympan|stapedius|tensor tympani|auricular',n.lower()): continue
    v,fc=load(f)
    if not len(fc): continue
    m=trimesh.Trimesh(v,fc,process=False)
    cnt=int(np.clip(m.area*2.5e5,30,20000))
    p,_=trimesh.sample.sample_surface(m,cnt)
    pts.append(p); lab.append(np.full(len(p),len(names))); names.append(n); kind.append(k)
P=np.vstack(pts); L=np.concatenate(lab)
np.savez_compressed('/tmp/bp/samples.npz',P=P,L=L)
json.dump({'names':names,'kind':kind},open('/tmp/bp/samples.json','w'))
print(len(names),len(P),P.min(0).round(3),P.max(0).round(3))

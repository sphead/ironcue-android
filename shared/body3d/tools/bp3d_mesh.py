# One combined BodyParts3D mesh (muscles + bones), with a muscle/bone label per triangle, for ray tracing.
import re, numpy as np, json, fast_simplification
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
Vs=[];Fs=[];Ls=[];names=[];kind=[];off=0
for f,n,k in rows:
    if k=='skip' or re.search(r'eyeball|ocul|of eye|tongue|larynx|pharyn|palat|tympan|stapedius|auricular|platysma',n.lower()): continue
    v,fc=load(f)
    if not len(fc): continue
    want=int(max(200,min(len(fc)*.35,6000)))
    if len(fc)>want:
        try: v,fc=fast_simplification.simplify(v.astype(np.float32),fc.astype(np.int32),target_reduction=1-want/len(fc))
        except Exception: pass
    Vs.append(v);Fs.append(fc+off);Ls.append(np.full(len(fc),len(names)));off+=len(v);names.append(n);kind.append(k)
np.savez_compressed('/tmp/bp/bpmesh.npz',V=np.vstack(Vs),F=np.vstack(Fs),L=np.concatenate(Ls))
json.dump({'names':names,'kind':kind},open('/tmp/bp/bpmesh.json','w'))
print(len(names),sum(len(f) for f in Fs))

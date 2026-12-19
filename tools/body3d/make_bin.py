# Builds the app body files (ICB2) from our own Meshy bodies and our own muscle map (no third-party anatomy data).
# Borders are cut exactly through the triangles, a thin line strip is cut along each border, and shorts/top are cloth.
import sys, struct, numpy as np
sys.path.insert(0, '/home/claude/bench/mmap')
import build_map as B, fast_simplification as fs
from scipy.sparse import coo_matrix
from scipy.spatial import cKDTree
SLOT = {'chest':3,'core':4,'shoulders':5,'upperback':6,'back':7,'arms':8,'armsback':9,'legs':10,'legsback':11,'glutes':12,'calves':13}
GI = [SLOT[g] for g in B.GROUPS] + [1]          # label 11 = no group -> "skin"
LINE_W = 0.0016                                   # metres each side of a border (about 3 mm line)

def weld(V, F):
    k = np.round(V, 5); u, inv = np.unique(k, axis=0, return_inverse=True)
    return u.astype(np.float64), inv.reshape(-1)[F]

def normals(V, F):
    fn = np.cross(V[F[:,1]]-V[F[:,0]], V[F[:,2]]-V[F[:,0]])
    N = np.zeros_like(V)
    for i in range(3): np.add.at(N, F[:,i], fn)
    return N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-12)

def scores(which, V, F):
    W, _ = B.build(which, V, F)
    n = len(V); r = np.concatenate([F[:,0],F[:,1],F[:,2]]); c = np.concatenate([F[:,1],F[:,2],F[:,0]])
    A = coo_matrix((np.ones(len(r)),(r,c)),shape=(n,n)).tocsr(); A = A + A.T; A.data[:] = 1; deg = np.asarray(A.sum(1)).ravel()
    X = np.c_[W, np.full(n, 0.03)]
    for _ in range(1): X = (A @ X + X) / (deg[:,None] + 1)
    return X

def isocut(V, F, f, level):
    # Cut every triangle that crosses f = level, sharing the new points between neighbours.
    V = list(V); f = list(f); cache = {}; out = []
    def mid(i, j):
        key = (min(i,j), max(i,j))
        if key not in cache:
            t = (level - f[i]) / (f[j] - f[i]); V.append(V[i] + (V[j]-V[i])*t); f.append(level); cache[key] = len(V)-1
        return cache[key]
    for tri in F:
        s = [f[v] > level for v in tri]
        if s[0] == s[1] == s[2] or any(abs(f[v]-level) < 1e-9 for v in tri): out.append(tri); continue
        for r in range(3):
            if s[r] != s[(r+1)%3] and s[r] != s[(r+2)%3]: break
        i, j, k = tri[r], tri[(r+1)%3], tri[(r+2)%3]
        a, b = mid(i,j), mid(i,k)
        out += [[i,a,b],[a,j,k],[a,k,b]]
    return np.array(V), np.array(out)

CUTS = {'male': [-0.276, 0.10], 'female': [-0.118, 0.085, 0.34, 0.40, 0.47, 0.50]}

def cloth_flag(which, V):
    x, y, z = V[:,0], V[:,1], V[:,2]; a = np.abs(x)
    if which == 'male': return (y > -0.276) & (y < 0.10) & (a < 0.3)
    mid = np.median(z[(np.abs(y) < 0.4) & (a < 0.2)])
    return (((y > -0.118) & (y < 0.085)) | ((y > 0.34) & (y < 0.50) & (z > mid)) | ((y > 0.40) & (y < 0.47) & (z <= mid))) & (a < 0.3)

def build(which, src, target_verts):
    V = np.load(f'/home/claude/bench/{src}_V.npy').astype(np.float64); F = np.load(f'/home/claude/bench/{src}_F.npy')
    red = 1 - target_verts / len(V)
    V2, F2 = fs.simplify(V.astype(np.float32), F.astype(np.int64), target_reduction=red)
    V, F = weld(V2.astype(np.float64), F2)
    F = F[(F[:,0]!=F[:,1])&(F[:,1]!=F[:,2])&(F[:,0]!=F[:,2])]
    for t in CUTS[which]: V, F = isocut(V, F, V[:,1], t)
    Vref = np.load(f'/home/claude/bench/{src}_V.npy').astype(np.float64)
    wx = B.CFG[which]['W'][0]
    def raw(Q):
        W, _ = B.build(which, Vref, None, Q=Q); return np.c_[W, np.full(len(Q), 0.03)]
    X0 = raw(V); l0 = np.argmax(X0, 1)
    keep = l0 < 11; tree = cKDTree(V[keep]); lk = l0[keep]
    def evalW(Q):
        X = raw(Q)
        # Only the head, hands and feet stay without a group; any other gap takes the nearest group.
        free = ((Q[:,1] > 0.62) & (np.abs(Q[:,0]) < 0.13)) | (Q[:,1] < -0.86) | (np.abs(Q[:,0]) > wx - 0.01)
        gap = (np.argmax(X, 1) == 11) & ~free
        if gap.any():
            X[gap] = 0; X[np.where(gap)[0], lk[tree.query(Q[gap])[1]]] = 1
        return X
    X = evalW(V); lab = np.argmax(X, 1)
    # exact crossing on every edge whose ends are in different groups: sample the map along the edge
    E = np.sort(np.concatenate([F[:,[0,1]], F[:,[1,2]], F[:,[2,0]]]), 1); E = np.unique(E, axis=0)
    E = E[lab[E[:,0]] != lab[E[:,1]]]
    K = 24; ts = np.linspace(0, 1, K)
    Qs = (V[E[:,0]][:,None,:] + (V[E[:,1]]-V[E[:,0]])[:,None,:]*ts[None,:,None]).reshape(-1,3)
    L2 = np.argmax(evalW(Qs), 1).reshape(len(E), K)
    TCUT = {}
    for e, row in zip(E, L2):
        a = lab[e[0]]; k = np.argmax(row != a) if (row != a).any() else K//2
        TCUT[(e[0], e[1])] = float(np.clip((ts[max(k-1,0)] + ts[k]) / 2, 0.02, 0.98))
    N = normals(V, F); cl = cloth_flag(which, V)
    # --- pass 1: cut every triangle whose corners have different groups
    P = list(V); NN = list(N); CL = list(cl.astype(float)); S = list(X)
    def add(p, n, c, s): P.append(p); NN.append(n); CL.append(c); S.append(s); return len(P)-1
    cache = {}
    def cross(i, j):
        key = (min(i,j), max(i,j))
        if key in cache: return cache[key]
        t = TCUT.get((i, j)); t = (1 - TCUT[(j, i)]) if t is None else t
        k = add(V[i]+(V[j]-V[i])*t, N[i]+(N[j]-N[i])*t, cl[i] if t < .5 else cl[j], X[i]+(X[j]-X[i])*t)
        cache[key] = k; return k
    tris = []; tl = []; border = []
    for f in F:
        L = lab[f]
        if L[0]==L[1]==L[2]: tris.append(f); tl.append(L[0]); continue
        if len(set(L)) == 2:
            for r in range(3):
                i, j, k = f[r], f[(r+1)%3], f[(r+2)%3]
                if lab[j]==lab[k]!=lab[i]: break
            m1, m2 = cross(i,j), cross(i,k)          # i is the odd one
            tris.append([i,m1,m2]); tl.append(lab[i])
            tris.append([m1,j,k]); tl.append(lab[j]); tris.append([m1,k,m2]); tl.append(lab[j])
            border.append((m1,m2))
        else:
            i, j, k = f
            mij, mjk, mki = cross(i,j), cross(j,k), cross(k,i)
            c = add((V[i]+V[j]+V[k])/3, (N[i]+N[j]+N[k])/3, float(cl[i]), (X[i]+X[j]+X[k])/3)
            for v0, a, b in ((i,mij,mki),(j,mjk,mij),(k,mki,mjk)):
                tris.append([v0,a,c]); tl.append(lab[v0]); tris.append([v0,c,b]); tl.append(lab[v0])
            border += [(mij,c),(mjk,c),(mki,c)]
    P = np.array(P); NN = np.array(NN); CL = np.array(CL); T = np.array(tris); TL = np.array(tl)
    # --- distance to the nearest border (only borders where at least one side is a group)
    pts = []
    for a, b in border:
        for t in np.linspace(0, 1, 5): pts.append(P[a]+(P[b]-P[a])*t)
    D = cKDTree(np.array(pts)).query(P)[0]
    for a, b in border: D[a] = 0; D[b] = 0
    # --- pass 2: cut each triangle at D = LINE_W; the part closer to the border becomes the line
    P = list(P); NN = list(NN); CL = list(CL); D = list(D); cache2 = {}
    def cut(i, j):
        key = (min(i,j), max(i,j))
        if key in cache2: return cache2[key]
        t = (LINE_W - D[i]) / (D[j] - D[i]); t = min(max(t, 0.0), 1.0)
        P.append(P[i]+(P[j]-P[i])*t); NN.append(NN[i]+(NN[j]-NN[i])*t); CL.append(CL[i] if t < .5 else CL[j]); D.append(LINE_W)
        cache2[key] = len(P)-1; return cache2[key]
    out = []                                         # (v0,v1,v2, label, isLine)
    for f, L in zip(T, TL):
        inside = [D[v] < LINE_W for v in f]
        if L == 11: out.append((*f, L, 0)); continue  # no lines inside "no group"
        if all(inside): out.append((*f, L, 1)); continue
        if not any(inside): out.append((*f, L, 0)); continue
        for r in range(3):
            i, j, k = f[r], f[(r+1)%3], f[(r+2)%3]
            if inside[r] != inside[(r+1)%3] and inside[r] != inside[(r+2)%3]: break
        a, b = cut(i,j), cut(i,k)
        odd = 1 if inside[r] else 0
        out.append((i,a,b,L,odd)); out.append((a,j,k,L,1-odd)); out.append((a,k,b,L,1-odd))
    P = np.array(P); NN = np.array(NN); CL = np.array(CL)
    NN /= np.maximum(np.linalg.norm(NN, axis=1, keepdims=True), 1e-12)
    # --- scale to app size (feet at 0, front +z) and pick rows: 0 skin, 1 skin line, 2 cloth, 3 cloth line
    P0 = P.copy()
    h = 1.76 if which == 'male' else 1.64
    s = h / (P[:,1].max() - P[:,1].min()); P = (P - [0, P[:,1].min(), 0]) * s
    verts = {}; vp = []; vn = []; vu = []; idx = []
    for f0, f1, f2, L, line in out:
        c = 1 if cloth_flag(which, (P0[[f0,f1,f2]].mean(0))[None])[0] else 0
        row = c * 2 + line
        u = (GI[L] + 0.5) / 16; v = (row + 0.5) / 4
        tri = []
        for vi in (f0, f1, f2):
            k = (vi, u, v)
            if k not in verts: verts[k] = len(vp); vp.append(P[vi]); vn.append(NN[vi]); vu.append((u, v))
            tri.append(verts[k])
        idx.append(tri)
    n = len(vp); assert n < 65536, n
    idx = np.array(idx, np.uint16).reshape(-1)
    blob = b'ICB2' + struct.pack('<ii', n, len(idx)) + np.array(vp,'<f4').tobytes() + np.array(vn,'<f4').tobytes() + np.array(vu,'<f4').tobytes() + idx.astype('<u2').tobytes()
    return blob, n, len(idx)//3

if __name__ == '__main__':
    for which, src, tv in (('male','study',30000), ('female','mann',30000)):
        blob, n, t = build(which, src, tv)
        open(f'{which}.bin','wb').write(blob); print(which, n, 'verts', t, 'tris', len(blob)//1024, 'KB')

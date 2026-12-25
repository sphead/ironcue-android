"""Packs the four iron models (13 shapes each, from raw iron to finished) for both apps.
Needs the .npz files made by the modelling script (not in the repo): python3 shared/iron/build.py FOLDER
File: "IRN1", points, triangles, then raw deflate of: indices by corner, positions as differences between shapes, shade."""
import sys, zlib, struct, os
import numpy as np
src = sys.argv[1]
for k in ("kb", "db", "pl", "hd"):
    d = np.load(f"{src}/{k}.npz")
    p = np.round(d["P"] / 1.7 * 32767).astype("<i4")
    dl = np.concatenate([p[:1], np.diff(p, axis=0)]).astype("<i2")
    raw = d["F"].astype("<u2").T.tobytes() + dl.transpose(0, 2, 1).tobytes() + np.round(d["A"] * 255).astype(np.uint8).tobytes()
    z = zlib.compressobj(9, zlib.DEFLATED, -15)
    out = b"IRN1" + struct.pack("<II", p.shape[1], len(d["F"])) + z.compress(raw) + z.flush()
    for f in ("app/src/main/assets/iron3d", os.environ.get("REPWISE_IOS", "../ironcue-ios") + "/App/Resources/Iron3D"):
        open(f"{f}/{'iron3d_' if 'Resources' in f else ''}{k}.bin", "wb").write(out)
    print(k, p.shape[1], len(d["F"]), len(out))

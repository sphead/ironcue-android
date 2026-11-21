#!/usr/bin/env python3
"""Render RepWise exercise clips.

    python3 render.py sheet [names...]   key-frame contact sheets for review (sheet_side.png, sheet_front.png)
    python3 render.py mp4 [names...]     out/ex_<slug>.mp4 (side) and out/ex_<slug>_front.mp4
    python3 render.py gif <name> [view]  a preview GIF
"""
import os
import re
import subprocess
import sys

from PIL import Image, ImageDraw

import rig
from exercises import EX

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
TIMING = (0.30, 1.20, 0.30, 1.10)      # hold start, move, hold end, return


def slug(name):
    return "ex_" + "_".join(p for p in re.split(r"[^a-z0-9]+", name.lower()) if p)


def d_at(t, timing):
    h0, go, h1, back = timing
    if t < h0:
        return 0.0
    t -= h0
    if t < go:
        return rig.ease(t / go)
    t -= go
    if t < h1:
        return 1.0
    t -= h1
    if t < back:
        return 1 - rig.ease(t / back)
    return 0.0


def frames_spec(e):
    timing = e["timing"] or TIMING
    per = sum(timing)
    n = int(round(per * rig.FPS))
    return [(rep, d_at(i / rig.FPS, timing)) for rep in range(e["reps"]) for i in range(n)]


def items_for(e, d, rep):
    J, eq = e["fn"](d, rep)
    return J, rig.figure(J, e["muscle"], d) + eq


def fit(e, samples):
    """One scale for every view of an exercise; each view centred on its own content."""
    bnds = {}
    for view in e["views"]:
        xs0, xs1, ys0, ys1 = [], [], [], []
        for rep, d in samples:
            _, its = items_for(e, d, rep)
            a, b, c, dd = rig.bounds(its, view)
            xs0.append(a), xs1.append(b), ys0.append(c), ys1.append(dd)
        y0 = min(ys0)
        if e["floor"]:
            y0 = min(y0, -6)
        bnds[view] = (min(xs0), max(xs1), y0, max(ys1))
    m = 22
    k = min(1.12, *[min((rig.W - 2 * m) / (b[1] - b[0]), (rig.H - 2 * m) / (b[3] - b[2])) for b in bnds.values()])
    cams = {}
    for view, (x0, x1, y0, y1) in bnds.items():
        ox = rig.W / 2 - (x0 + x1) / 2 * k
        oy = rig.H / 2 + (y0 + y1) / 2 * k
        if e["floor"]:
            oy = max(oy, rig.H - 70)          # keep a strip of floor visible
            oy = min(oy, rig.H - m + (y0 + 6) * k + 6 * k) if False else oy
        cams[view] = rig.Cam(view, k, ox, oy)
    return cams


def render_frame(e, cam, d, rep):
    J, its = items_for(e, d, rep)
    pts = [J["P"], J["S"]] + [J["ank", s] for s in (1, -1)]
    sx = sum(cam.uv(p)[0] for p in pts) / len(pts)
    return rig.raster(its, cam, floor=e["floor"], shadow_x=sx)


def cams_for(e):
    samples = [(r, d) for r in range(e["reps"]) for d in (0, 0.25, 0.5, 0.75, 1.0)]
    return fit(e, samples)


def sheet(names, view, path, thumb=200, cols=6):
    names = [n for n in names if view in EX[n]["views"]]
    rows = (len(names) + cols - 1) // cols
    W = cols * thumb * 2 + (cols - 1) * 8
    img = Image.new("RGB", (W, rows * (thumb + 24)), (255, 255, 255))
    dr = ImageDraw.Draw(img)
    for i, n in enumerate(names):
        e = EX[n]
        cam = cams_for(e)[view]
        x, y = (i % cols) * (2 * thumb + 8), (i // cols) * (thumb + 24)
        for j, d in enumerate((0.0, 1.0)):
            img.paste(render_frame(e, cam, d, 0).resize((thumb, thumb), Image.LANCZOS), (x + j * thumb, y + 20))
        dr.text((x + 4, y + 4), n, fill=(0, 0, 0))
    img.save(path)
    print(path, len(names))


def encode(e, view, cam, path):
    spec = frames_spec(e)
    p = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24",
                          "-s", f"{rig.W}x{rig.H}", "-r", str(rig.FPS), "-i", "-",
                          "-c:v", "libx264", "-preset", "veryfast", "-crf", "26", "-pix_fmt", "yuv420p",
                          "-movflags", "+faststart", "-an", path], stdin=subprocess.PIPE)
    for rep, d in spec:
        p.stdin.write(render_frame(e, cam, d, rep).tobytes())
    p.stdin.close()
    p.wait()


def gif(e, view, cam, path):
    fr = [render_frame(e, cam, d, rep) for i, (rep, d) in enumerate(frames_spec(e)) if i % 2 == 0]
    fr[0].save(path, save_all=True, append_images=fr[1:], duration=int(2000 / rig.FPS), loop=0, optimize=True)


def main():
    cmd, args = sys.argv[1], sys.argv[2:]
    names = args or list(EX)
    if cmd == "sheet":
        sheet(names, "side", os.path.join(HERE, "sheet_side.png"))
        sheet(names, "front", os.path.join(HERE, "sheet_front.png"))
    elif cmd == "mp4":
        os.makedirs(OUT, exist_ok=True)
        for n in names:
            e = EX[n]
            cams = cams_for(e)
            for view in e["views"]:
                suffix = "" if view == "side" else "_front"
                encode(e, view, cams[view], os.path.join(OUT, slug(n) + suffix + ".mp4"))
            print("done", n, flush=True)
    elif cmd == "gif":
        e = EX[args[0]]
        view = args[1] if len(args) > 1 else "side"
        gif(e, view, cams_for(e)[view], os.path.join(HERE, slug(args[0]) + ("" if view == "side" else "_front") + ".gif"))


if __name__ == "__main__":
    main()

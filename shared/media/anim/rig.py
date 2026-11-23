#!/usr/bin/env python3
"""Ironcue exercise-animation rig.

A flat-style figure driven by a small 3D skeleton, drawn with an orthographic camera from the side
(figure faces right) or from the front. Pure code, no third-party artwork, so Ironcue owns every clip.

World units are pixels at 1x: x = forward, y = up (floor at y = 0), z = the figure's right.
Segment angles (a, b): a is in the side plane, 0 = straight down, 90 = forward, 180 = up, -90 = back;
b tilts the segment outward (sideways).
"""
import math

import numpy as np
from PIL import Image, ImageChops, ImageDraw

S = 3                       # supersampling
W = H = 480
FPS = 30

# Colours
BG = (244, 246, 250)
FLOOR = (214, 219, 228)
SHADOW = (199, 205, 216)
SKIN, SKIN_FAR = (233, 196, 167), (212, 171, 141)
SHIRT = (37, 99, 235)
SHORTS, SHORTS_FAR = (30, 58, 138), (25, 48, 115)
HAIR = (55, 41, 33)
EYE = (40, 30, 25)
SHOE, SHOE_FAR = (31, 41, 55), (21, 28, 40)
SOLE = (229, 231, 235)
TOECAP = (75, 85, 99)
HIGHLIGHT = (239, 68, 68)
BAR = (100, 108, 120)
SLEEVE = (150, 156, 166)
PLATE, PLATE_IN = (17, 24, 39), (55, 65, 81)
DB_HEAD = (40, 48, 62)
PAD = (51, 65, 85)
FRAME, FRAME_D = (165, 172, 184), (138, 146, 160)
CABLE = (70, 75, 85)

# Body proportions
TORSO, THIGH, SHIN = 118, 100, 96
UPPER, FORE = 72, 64
NECK, HEAD_R = 16, 24
HIP_W, SH_W = 19, 38
ANK_H = 18                  # ankle height with the foot flat
FOOT = 28


def V(x, y, z=0.0):
    return np.array([x, y, z], float)


def unit(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else v


def dirv(a, b=0.0, side=1):
    a, b = math.radians(a), math.radians(b)
    return V(math.sin(a) * math.cos(b), -math.cos(a) * math.cos(b), side * math.sin(b))


def lerp(a, b, s):
    return a + (b - a) * s


def ease(x):
    x = max(0.0, min(1.0, x))
    return 0.5 - 0.5 * math.cos(math.pi * x)


def mix(c1, c2, t):
    return tuple(int(round(a + (b - a) * t)) for a, b in zip(c1, c2))


def ik(a, t, l1, l2, hint):
    """Two-bone IK: returns (middle joint, end point). The middle joint bends toward hint."""
    v = t - a
    dist = np.linalg.norm(v)
    e = v / dist if dist > 1e-9 else V(0, -1)
    dc = min(max(dist, abs(l1 - l2) + 1), (l1 + l2) * 0.9995)
    p = hint - np.dot(hint, e) * e
    p = unit(p) if np.linalg.norm(p) > 1e-6 else unit(np.cross(e, V(0, 0, 1)))
    x = (l1 * l1 - l2 * l2 + dc * dc) / (2 * dc)
    h = math.sqrt(max(l1 * l1 - x * x, 0.0))
    return a + e * x + p * h, a + e * dc


# ------------------------------------------------------------------ skeleton

DIR_KEYS = {"u", "f", "l", "hd", "fh"}


def body(P, t, legs, arms, head=None):
    """Build the joints. t = torso lean from vertical (+ forward). head = head lean (defaults to t).
    legs[side] = ('a', thigh_a, thigh_b, shin_a, shin_b, foot_a) or ('ik', ankle, knee_hint, foot_a)
    arms[side] = ('a', upper_a, upper_b, fore_a, fore_b) or ('ik', hand or fn(J), elbow_hint)"""
    tr = math.radians(t)
    u, f, l = V(math.sin(tr), math.cos(tr)), V(math.cos(tr), -math.sin(tr)), V(0, 0, 1)
    J = {"P": np.array(P, float), "u": u, "f": f, "l": l}
    J["S"] = J["P"] + u * TORSO
    hr = math.radians(t if head is None else head)
    J["hd"], J["fh"] = V(math.sin(hr), math.cos(hr)), V(math.cos(hr), -math.sin(hr))
    J["Hc"] = J["S"] + J["hd"] * (NECK + HEAD_R)
    for s in (1, -1):
        hip = J["P"] + l * s * HIP_W
        spec = legs[s]
        if spec[0] == "a":
            _, ta, tb, sa, sb, fa = spec
            knee = hip + dirv(ta, tb, s) * THIGH
            ank = knee + dirv(sa, sb, s) * SHIN
        else:
            _, tgt, hint, fa = spec
            knee, ank = ik(hip, np.array(tgt, float), THIGH, SHIN, np.array(hint, float))
        J["hip", s], J["knee", s], J["ank", s], J["foot", s] = hip, knee, ank, dirv(fa)
    for s in (1, -1):
        sh = J["S"] + l * s * SH_W - u * 4
        spec = arms[s]
        if spec[0] == "a":
            _, ua, ub, fa_, fb = spec
            el = sh + dirv(ua, ub, s) * UPPER
            ha = el + dirv(fa_, fb, s) * FORE
        else:
            _, tgt, hint = spec
            tgt = tgt(J) if callable(tgt) else tgt
            el, ha = ik(sh, np.array(tgt, float), UPPER, FORE, np.array(hint, float))
        J["sh", s], J["el", s], J["ha", s] = sh, el, ha
    return J


def shift(J, delta):
    for k, v in J.items():
        if (k if isinstance(k, str) else k[0]) not in DIR_KEYS and not (isinstance(k, tuple) and k[0] == "foot"):
            J[k] = v + delta
    return J


# ------------------------------------------------------------------ drawables

def item(kind, geom, color=None, layer=0, bias=0.0, ref=None, views=None, **kw):
    d = dict(kind=kind, geom=geom, color=color, layer=layer, bias=bias, ref=ref, views=views)
    d.update(kw)
    return d


def cap(p, q, r, color, **kw):
    return item("cap", (np.array(p, float), np.array(q, float), r), color, **kw)


def hull(pts, color, r=0.0, **kw):
    return item("hull", ([np.array(p, float) for p in pts], r), color, **kw)


def circle(c, r, color, **kw):
    return item("circle", (np.array(c, float), r), color, **kw)


def basis(axis):
    axis = unit(np.array(axis, float))
    e1 = unit(np.cross(axis, V(0, 1, 0) if abs(axis[1]) < 0.9 else V(1, 0, 0)))
    return axis, e1, np.cross(axis, e1)


def disc(c, axis, R, half, color, n=20, **kw):
    """A cylinder (plate, wheel, pad roller) as the outline of both end faces."""
    axis, e1, e2 = basis(axis)
    pts = []
    for sgn in (-1, 1):
        for i in range(n):
            a = 2 * math.pi * i / n
            pts.append(c + axis * half * sgn + (e1 * math.cos(a) + e2 * math.sin(a)) * R)
    return hull(pts, color, 0.0, ref=[c], **kw)


def obox(c, axes, halves, color, r=0.0, **kw):
    c = np.array(c, float)
    pts = []
    for sx in (-1, 1):
        for sy in (-1, 1):
            for sz in (-1, 1):
                pts.append(c + np.array(axes[0], float) * halves[0] * sx + np.array(axes[1], float) * halves[1] * sy
                           + np.array(axes[2], float) * halves[2] * sz)
    return hull(pts, color, r, ref=[c], **kw)


def box(x0, x1, y0, y1, z0, z1, color, layer=-1, r=0.0, **kw):
    return obox(V((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), (V(1, 0), V(0, 1), V(0, 0, 1)),
                ((x1 - x0) / 2, (y1 - y0) / 2, (z1 - z0) / 2), color, r, layer=layer, **kw)


def cable(p, q, **kw):
    return cap(p, q, 1.4, CABLE, bias=-0.5, **kw)


def barbell(c, half=190, R=34, inner=128, bias=0.0):
    """Bar along z through c, plates both sides. bias nudges its draw order (+ = nearer the camera)."""
    c = np.array(c, float)
    z = V(0, 0, 1)
    its = [cap(c - z * inner, c + z * inner, 3.2, BAR)]
    for s in (1, -1):
        its.append(cap(c + z * s * inner, c + z * s * half, 4.6, SLEEVE))
        p0 = c + z * s * (inner + 14)
        its.append(disc(p0, z, R, 7, PLATE))
        its.append(disc(p0 + z * s * 0.5, z, R * 0.5, 7.6, PLATE_IN, bias=0.1))
        its.append(disc(c + z * s * (inner + 28), z, R * 0.72, 5, PLATE))
        its.append(disc(c + z * s * (inner + 4), z, 7, 3, SLEEVE))
    for it in its:
        it["bias"] += bias
    return its


def dumbbell(c, axis=V(0, 0, 1), R=14):
    c = np.array(c, float)
    axis = unit(np.array(axis, float))
    its = [cap(c - axis * 12, c + axis * 12, 3.4, BAR, bias=0.2)]
    for s in (1, -1):
        its.append(disc(c + axis * s * 19, axis, R, 6.5, DB_HEAD, bias=0.2))
    return its


def bench(x0, x1, top, z=26, layer=-1):
    return [
        box(x0, x1, top - 12, top, -z, z, PAD, layer=layer, r=3),
        box(x0 + 14, x0 + 26, 0, top - 12, -z * 0.6, z * 0.6, FRAME_D, layer=layer),
        box(x1 - 26, x1 - 14, 0, top - 12, -z * 0.6, z * 0.6, FRAME_D, layer=layer),
    ]


def column(x0, x1, z0, z1, h=440, views=None):
    return [box(x0, x1, 0, h, z0, z1, FRAME, layer=-2, views=views),
            box(x0 + 6, x1 - 6, 20, 150, z0 + 4, z1 - 4, FRAME_D, layer=-2, views=views)]


def pulley(c, views=None):
    return [disc(c, V(0, 0, 1), 9, 4, BAR, layer=-1, views=views)]


# ------------------------------------------------------------------ the figure

LEG_MUSCLES = {"QUADS", "HAMSTRINGS", "GLUTES"}
ARM_MUSCLES = {"BICEPS", "TRICEPS"}


def shoe(J, s, near):
    """A sneaker: dark upper, white sole, grey toe cap. Built in 3D so it reads from any side."""
    a, fd = J["ank", s], J["foot", s]
    up = J["knee", s] - a
    up = unit(up - np.dot(up, fd) * fd)
    lat = unit(np.cross(fd, up))
    ref = [J["knee", s], a]
    body_pts, sole_pts, toe_pts = [], [], []
    for along, w, top in ((-11, 10, 3), (0, 12, 3), (14, 13, -4), (26, 10, -9)):
        base = a + fd * along
        for sl in (-1, 1):
            body_pts += [base + lat * sl * w + up * top, base + lat * sl * w - up * 12]
            sole_pts += [base + lat * sl * (w + 1) - up * 12, base + lat * sl * (w + 1) - up * 16]
            if along >= 14:
                toe_pts += [base + lat * sl * (w - 3) - up * 11, base + lat * sl * (w - 3) - up * 4]
    col = SHOE if near else SHOE_FAR
    return [hull(body_pts, col, 3.0, ref=ref, bias=0.45),
            hull(sole_pts, SOLE, 1.5, ref=ref, bias=0.46),
            hull(toe_pts, TOECAP, 2.0, ref=ref, bias=0.47, front_only=fd)]


def figure(J, muscle, d):
    its = []
    glow = 0.28 + 0.27 * d
    u, f, l = J["u"], J["f"], J["l"]
    P, Sh = J["P"], J["S"]
    for s in (1, -1):
        near = s == 1
        skin = SKIN if near else SKIN_FAR
        hip, knee, ank = J["hip", s], J["knee", s], J["ank", s]
        thigh = mix(skin, HIGHLIGHT, glow) if muscle in LEG_MUSCLES else skin
        legref = [hip, knee]
        its.append(cap(knee, ank, 13.5, skin, bias=1.0))
        its += [dict(x, bias=x["bias"] + 1.0) for x in shoe(J, s, near)]
        its.append(cap(hip, knee, 17, thigh, bias=1.1, ref=legref))
        its.append(cap(hip, hip + (knee - hip) * 0.42, 19, SHORTS if near else SHORTS_FAR, bias=1.11, ref=legref))
        kf = unit(unit(knee - hip) - unit(ank - knee))
        if np.linalg.norm(unit(knee - hip) - unit(ank - knee)) < 0.25:
            kf = f
        its.append(circle(knee + kf * 7, 8.5, mix(thigh, (255, 255, 255), 0.22), bias=1.12, ref=legref, facing=kf))
        # arms
        sh, el, ha = J["sh", s], J["el", s], J["ha", s]
        upper = mix(skin, HIGHLIGHT, glow) if muscle in ARM_MUSCLES else skin
        sleeve = mix(SHIRT, HIGHLIGHT, glow * 0.8) if muscle == "SHOULDERS" else SHIRT
        aref = [sh, el]
        its.append(cap(sh, el, 10.5, upper, bias=2.0, ref=aref))
        its.append(cap(sh, sh + (el - sh) * 0.38, 13, sleeve, bias=2.01, ref=aref))
        its.append(circle(sh, 14, sleeve, bias=2.02, ref=aref))
        its.append(cap(el, ha, 9.5, skin, bias=2.03, ref=[el, ha]))
        its.append(circle(ha, 9.5, skin, bias=2.04, ref=[el, ha]))
    # torso: a rounded box from hips to shoulders
    pts = []
    for c, w, dp in ((Sh + u * 8, 30, 11), (Sh - u * 4, 34, 14), (P + u * 55, 28, 14), (P - u * 6, 27, 13)):
        for sl in (-1, 1):
            for sf in (-1, 1):
                pts.append(c + l * sl * w + f * sf * dp)
    tref = [Sh, Sh, Sh, P]
    its.append(hull(pts, SHIRT, 10, ref=tref))
    sp = []
    for c, w, dp in ((P + u * 24, 28, 14), (P - u * 7, 27, 13)):
        for sl in (-1, 1):
            for sf in (-1, 1):
                sp.append(c + l * sl * w + f * sf * dp)
    its.append(hull(sp, SHORTS, 10, ref=tref, bias=0.01))
    its.append(cap(Sh, Sh + J["hd"] * (NECK + 4), 9.5, SKIN_FAR, ref=tref, bias=-0.5))
    its.append(item("head", (J["Hc"], J["hd"], J["fh"], l), bias=2.5, ref=[J["Hc"]]))
    return its


# ------------------------------------------------------------------ camera + raster

class Cam:
    def __init__(self, view, k=1.0, ox=0.0, oy=0.0):
        self.view, self.k, self.ox, self.oy = view, k, ox, oy
        self.dir = V(0, 0, 1) if view == "side" else V(1, 0, 0)

    def uv(self, p):
        return (p[0], p[1]) if self.view == "side" else (-p[2], p[1])

    def depth(self, p):
        return p[2] if self.view == "side" else p[0]

    def xy(self, p):
        u, y = self.uv(p)
        return ((self.ox + u * self.k) * S, (self.oy - y * self.k) * S)


def geom_points(it):
    k = it["kind"]
    g = it["geom"]
    if k == "cap":
        return [(g[0], g[2]), (g[1], g[2])]
    if k == "hull":
        return [(p, g[1]) for p in g[0]]
    if k == "circle":
        return [(g[0], g[1])]
    if k == "head":
        return [(g[0], HEAD_R)]
    return []


def depth_of(it, cam):
    ref = it["ref"] or [p for p, _ in geom_points(it)]
    return sum(cam.depth(p) for p in ref) / len(ref) + it["bias"]


def convex(points):
    pts = sorted(set(points))
    if len(pts) <= 2:
        return pts

    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
    lo, hi = [], []
    for p in pts:
        while len(lo) >= 2 and cross(lo[-2], lo[-1], p) <= 0:
            lo.pop()
        lo.append(p)
    for p in reversed(pts):
        while len(hi) >= 2 and cross(hi[-2], hi[-1], p) <= 0:
            hi.pop()
        hi.append(p)
    return lo[:-1] + hi[:-1]


def draw_cap(dr, a, b, r, col):
    dr.line([a, b], fill=col, width=max(1, int(round(2 * r))))
    for p in (a, b):
        dr.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=col)


def draw_head(img, dr, cam, Hc, hd, fh, l):
    cx, cy = cam.xy(Hc)
    r = HEAD_R * cam.k * S
    box_ = [cx - r, cy - r * 1.06, cx + r, cy + r * 1.06]
    dr.ellipse(box_, fill=HAIR)
    if np.dot(fh, cam.dir) > -0.4:
        fu, fy = cam.uv(fh)
        hu, hy = cam.uv(hd)
        ox, oy = fu * 0.44 - hu * 0.16, fy * 0.44 - hy * 0.16
        fc = (cx + ox * r, cy - oy * r)
        x0, y0 = int(cx - r) - 2, int(cy - r * 1.06) - 2
        w, h = int(2 * r) + 5, int(2.12 * r) + 5
        m1 = Image.new("L", (w, h), 0)
        ImageDraw.Draw(m1).ellipse([box_[0] - x0, box_[1] - y0, box_[2] - x0, box_[3] - y0], fill=255)
        m2 = Image.new("L", (w, h), 0)
        rr = r * 0.88
        ImageDraw.Draw(m2).ellipse([fc[0] - rr - x0, fc[1] - rr * 1.04 - y0, fc[0] + rr - x0, fc[1] + rr * 1.04 - y0], fill=255)
        img.paste(SKIN, (x0, y0), ImageChops.multiply(m1, m2))
    for s in (1, -1):
        e = Hc + HEAD_R * (0.80 * fh + 0.40 * l * s + 0.14 * hd)
        if np.dot(e - Hc, cam.dir) > 0.12 * HEAD_R:
            ex, ey = cam.xy(e)
            er = 2.6 * cam.k * S
            dr.ellipse([ex - er, ey - er, ex + er, ey + er], fill=EYE)


def raster(items, cam, floor=True, shadow_x=0.0):
    img = Image.new("RGB", (W * S, H * S), BG)
    dr = ImageDraw.Draw(img)
    if floor:
        fy = cam.oy * S
        dr.rectangle([0, fy, W * S, H * S], fill=FLOOR)
        sx = (cam.ox + shadow_x * cam.k) * S
        dr.ellipse([sx - 120 * cam.k * S, fy - 7 * cam.k * S, sx + 120 * cam.k * S, fy + 7 * cam.k * S], fill=SHADOW)
    vis = [it for it in items if not it["views"] or cam.view in it["views"]]
    vis.sort(key=lambda it: (it["layer"], depth_of(it, cam)))
    for it in vis:
        k, g = it["kind"], it["geom"]
        if it.get("facing") is not None and np.dot(it["facing"], cam.dir) < 0.35:
            continue
        if it.get("front_only") is not None and cam.view == "front" and np.dot(it["front_only"], cam.dir) < -0.2:
            continue
        if k == "cap":
            draw_cap(dr, cam.xy(g[0]), cam.xy(g[1]), g[2] * cam.k * S, it["color"])
        elif k == "circle":
            x, y = cam.xy(g[0])
            r = g[1] * cam.k * S
            dr.ellipse([x - r, y - r, x + r, y + r], fill=it["color"])
        elif k == "hull":
            pts = convex([tuple(round(c, 1) for c in cam.xy(p)) for p in g[0]])
            r = g[1] * cam.k * S
            if len(pts) >= 3:
                dr.polygon(pts, fill=it["color"])
            if r > 0:
                for i in range(len(pts)):
                    draw_cap(dr, pts[i], pts[(i + 1) % len(pts)], r, it["color"])
        elif k == "head":
            draw_head(img, dr, cam, *g)
    return img.resize((W, H), Image.LANCZOS)


def bounds(items, view):
    cam = Cam(view)
    xs, ys = [], []
    for it in items:
        if it["views"] and view not in it["views"]:
            continue
        for p, r in geom_points(it):
            u, y = cam.uv(p)
            xs += [u - r, u + r]
            ys += [y - r, y + r]
    return min(xs), max(xs), min(ys), max(ys)

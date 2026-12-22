"""Ironcue brand mark + wordmark generator. One geometry, every output."""
import math, subprocess
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

# Red since Dec 21, 2026 (icon A). Names kept: main, deep and light shade.
BLUE, DEEP, SKY = "#B01E38", "#9A1A30", "#E5405A"
PALE = "#F3A5B2"          # the "next" chevron
WHITE, INK = "#FFFFFF", "#111827"

def hex_pts(cx, cy, r):
    return [(cx + r*math.sin(math.radians(a)), cy - r*math.cos(math.radians(a))) for a in range(0, 360, 60)]

def mark_parts(s=1.0, cx=54, cy=54):
    """Mark in a 108 box, scaled by s about the centre. Returns (hex points, join width, chev lo, chev hi, stroke)."""
    P = lambda x, y: (cx + (x-54)*s, cy + (y-54)*s)
    hexp = [P(x, y) for x, y in hex_pts(54, 54, 29)]
    lo = [P(42, 66), P(54, 54), P(66, 66)]
    hi = [P(42, 52), P(54, 40), P(66, 52)]
    return hexp, 6*s, lo, hi, 7*s

def f(v): return f"{v:.2f}".rstrip("0").rstrip(".")
def poly(pts, close=False):
    d = "M" + " L".join(f"{f(x)},{f(y)}" for x, y in pts)
    return d + ("Z" if close else "")

def mark_svg(s=1.0, hexfill=WHITE, lo=BLUE, hi=PALE, cx=54, cy=54):
    h, jw, l, u, sw = mark_parts(s, cx, cy)
    return (f'<path d="{poly(h, True)}" fill="{hexfill}" stroke="{hexfill}" stroke-width="{f(jw)}" stroke-linejoin="round"/>'
            f'<path d="{poly(u)}" fill="none" stroke="{hi}" stroke-width="{f(sw)}" stroke-linecap="round" stroke-linejoin="round"/>'
            f'<path d="{poly(l)}" fill="none" stroke="{lo}" stroke-width="{f(sw)}" stroke-linecap="round" stroke-linejoin="round"/>')

def mark_vector(s=1.0, hexfill=WHITE, lo=BLUE, hi=PALE, tag=True):
    h, jw, l, u, sw = mark_parts(s)
    a = lambda c: "#FF" + c[1:]
    return (f'    <path android:fillColor="{a(hexfill)}" android:strokeColor="{a(hexfill)}" android:strokeWidth="{f(jw)}" android:strokeLineJoin="round"\n        android:pathData="{poly(h, True)}" />\n'
            f'    <path android:strokeColor="{a(hi)}" android:strokeWidth="{f(sw)}" android:strokeLineCap="round" android:strokeLineJoin="round"\n        android:pathData="{poly(u)}" />\n'
            f'    <path android:strokeColor="{a(lo)}" android:strokeWidth="{f(sw)}" android:strokeLineCap="round" android:strokeLineJoin="round"\n        android:pathData="{poly(l)}" />\n')

# ---- wordmark: "Iron" + "cue" as outlines from Plus Jakarta Sans ExtraBold ----
FONT = "/home/claude/RepWise/app/src/main/res/font/jakarta_800.ttf"
def word_paths(text_parts, size=100, tracking=-0.02):
    font = TTFont(FONT); gs = font.getGlyphSet(); cmap = font.getBestCmap()
    upm = font["head"].unitsPerEm; k = size / upm
    asc = font["hhea"].ascent
    x = 0; out = []
    for part in text_parts:
        pen = SVGPathPen(gs)
        for ch in part:
            g = cmap[ord(ch)]
            tp = TransformPen(pen, (k, 0, 0, -k, x, asc*k*0.78))
            gs[g].draw(tp)
            x += gs[g].width*k + tracking*size
        out.append(pen.getCommands())
    capH = font["OS/2"].sCapHeight * k
    return out, x - tracking*size, asc*k*0.78, capH

def tile_svg(px=1024, rx=0, s=1.0):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{px}" height="{px}">'
            f'<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{SKY}"/><stop offset="1" stop-color="{DEEP}"/></linearGradient></defs>'
            f'<rect width="108" height="108" rx="{rx}" fill="url(#g)"/>{mark_svg(s, lo=DEEP)}</svg>')

def lockup_svg(scale=1.0, on_blue=True, vertical=True):
    """Mark above (or beside) the wordmark."""
    (iron, cue), w, base, capH = word_paths(["Iron", "cue"], size=44)
    c1, c2 = (WHITE, "#C9DAFF") if on_blue else (INK, BLUE)
    if vertical:
        W, H = max(w, 108) + 8, 108 + 14 + 50
        mx = (W - 108)/2
        body = (f'<g transform="translate({f(mx)},0)">{mark_svg(1.0, WHITE if on_blue else BLUE, BLUE if on_blue else WHITE, PALE if on_blue else "#93B4F5")}</g>'
                f'<g transform="translate({f((W-w)/2)},{108+14 - 2})"><path d="{iron}" fill="{c1}"/><path d="{cue}" fill="{c2}"/></g>')
    else:
        W, H = 108*0.62 + 8 + w + 6, 108*0.62
        body = (f'<g transform="scale(0.62)">{mark_svg(1.0, BLUE, WHITE, "#93B4F5")}</g>'
                f'<g transform="translate({f(108*0.62+6)},{f(H/2 - base + capH/2 + 1)})"><path d="{iron}" fill="{c1}"/><path d="{cue}" fill="{c2}"/></g>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {f(W)} {f(H)}" width="{f(W*scale)}" height="{f(H*scale)}">{body}</svg>'), W, H

def render(svg, out, w=None, h=None):
    open("/tmp/_r.svg", "w").write(svg)
    cmd = ["rsvg-convert", "/tmp/_r.svg", "-o", out]
    if w: cmd += ["-w", str(w)]
    if h: cmd += ["-h", str(h)]
    subprocess.run(cmd, check=True)

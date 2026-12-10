#!/usr/bin/env python3
"""Render the pasted v3 splash (6s) to an animated GIF."""
import math, os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 2
W, H = 390, 844
CW, CH = W * S, H * S
DUR = 6.0
FPS = 15
N = int(DUR * FPS)

FONT = "/system/fonts/Roboto-Regular.ttf"
ACCENT = (46, 229, 141)
CYAN = (0, 229, 255)
PINK = (255, 45, 111)

def fnt(px): return ImageFont.truetype(FONT, int(px))
def clamp(v, a=0.0, b=1.0): return max(a, min(b, v))
def prog(t, a, b): return 1.0 if b <= a else clamp((t - a) / (b - a))
def ez(x): return 1 if x >= 1 else 1 - 2 ** (-10 * x)
def eq(x): return 1 - (1 - x) ** 5
def eio(x): return 3 * x * x - 2 * x * x * x
def mix(a, b, x): return a + (b - a) * x
def A(c, a): return (c[0], c[1], c[2], int(clamp(a, 0, 1) * 255))

# black canvas (the pasted design is pure black, no vignette)
BG = Image.new("RGB", (CW, CH), (0, 0, 0))

ICON = int(93.6 * S)
ICON_CX, ICON_CY = CW // 2, 680
WSS_TOP = ICON_CY - ICON // 2 + ICON + 26 * S
WSS_H = int(38 * S * 1.05)
SUB_TOP = WSS_TOP + WSS_H + 9 * S

def map_arrow(x, y):
    sc = (ICON * 0.72) / 100.0
    cx = ICON_CX - (ICON * 0.72) / 2
    cy = ICON_CY - (ICON * 0.72) / 2
    return (cx + x * sc, cy + y * sc)

def arc_points(cx, cy, r, a0, a1, steps=40):
    return [(cx + r * math.cos(math.radians(mix(a0, a1, i / steps))),
             cy + r * math.sin(math.radians(mix(a0, a1, i / steps)))) for i in range(steps + 1)]

def polyline(d, pts, fill, width):
    if len(pts) < 2 or width <= 0: return
    for i in range(len(pts) - 1):
        d.line([pts[i], pts[i + 1]], fill=fill, width=width)
    r = width / 2
    for p in (pts[0], pts[-1]):
        d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=fill)

def partial(points, p):
    if p <= 0: return []
    if p >= 1: return points
    segs, total = [], 0
    for i in range(len(points) - 1):
        a, b = points[i], points[i + 1]
        L = math.dist(a, b); segs.append((a, b, L)); total += L
    want, out, acc = total * p, [points[0]], 0
    for a, b, L in segs:
        if acc + L <= want:
            out.append(b); acc += L
        else:
            f = (want - acc) / L if L else 0
            out.append((mix(a[0], b[0], f), mix(a[1], b[1], f))); break
    return out

def tracked_width(text, font, tr):
    d = ImageDraw.Draw(Image.new("RGBA", (1, 1)))
    return sum(d.textlength(ch, font=font) for ch in text) + tr * (len(text) - 1)

def draw_tracked(d, cx, top, text, font, tr, fill, stroke=0):
    widths = [d.textlength(ch, font=font) for ch in text]
    total = sum(widths) + tr * (len(text) - 1)
    x = cx - total / 2
    for ch, w in zip(text, widths):
        d.text((x, top), ch, font=font, fill=fill, stroke_width=stroke, stroke_fill=fill)
        x += w + tr

# ---------------------------------------------------------------- icon
def draw_icon(t):
    pad = 4 * S
    size = ICON
    rv = ez(prog(t, 0.30, 0.852))
    if rv <= 0:
        return None, 0
    op = clamp(prog(t, 0.30, 0.55))
    lift = 14 * S * (1 - ez(prog(t, 0.702, 1.302)))
    scale = mix(0.86, 1.0, rv)

    inner = size - 2 * pad
    grad = Image.new("RGBA", (inner, inner), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    for y in range(inner):
        f = y / inner
        gd.line([(0, y), (inner, y)],
                fill=(int(mix(12, 5, f)), int(mix(13, 5, f)), int(mix(16, 7, f)), 255))
    mask = Image.new("L", (inner, inner), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, inner - 1, inner - 1],
                                           radius=int(inner * 0.24), fill=255)
    grad.putalpha(mask)

    # glass sheen 1.44s -> 2.76s
    sp = prog(t, 1.44, 2.76)
    if 0 < sp < 1:
        sheen = Image.new("RGBA", (inner, inner), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sheen)
        ss = sp * sp * (3 - 2 * sp)
        pos = mix(-1.15, 1.15, ss) * inner
        band = int(inner * 0.55)
        for i in range(band):
            a = int(56 * (1 - abs(i - band / 2) / (band / 2)))
            x = pos + i - band / 2
            sd.line([(x, 0), (x - inner * 0.42, inner)], fill=(255, 255, 255, a))
        sheen.putalpha(Image.composite(sheen.getchannel("A"), Image.new("L", (inner, inner), 0), mask))
        grad.alpha_composite(sheen)

    # rim
    rim = Image.new("RGBA", (inner + 2 * pad, inner + 2 * pad), (0, 0, 0, 0))
    ImageDraw.Draw(rim).rounded_rectangle(
        [0, 0, inner + 2 * pad - 1, inner + 2 * pad - 1],
        radius=int((inner + 2 * pad) * 0.24), outline=(255, 255, 255, 64), width=max(1, S))

    # emblem
    esz = int(size * 0.72)
    emblem = Image.new("RGBA", (esz, esz), (0, 0, 0, 0))
    ed = ImageDraw.Draw(emblem)
    ec = esz / 2
    er = esz * 0.36
    rot = mix(-65, 0, ez(prog(t, 0.0, 0.648)))
    ap = ez(prog(t, 0.0, 0.648))
    aop = clamp(prog(t, 0.0, 0.06))
    cols = [(46, 229, 141), (229, 229, 234), (140, 140, 148)]
    for i, (col, st) in enumerate(zip(cols, [-78, 42, 162])):
        a0 = st + rot
        pts = arc_points(ec, ec, er, a0, a0 + 94 * ap, 40)
        polyline(ed, pts, A(col, aop), max(2, int(3.1 * S * 0.72)))

    stem_p = ez(prog(t, 0.33, 0.75))
    chev_p = ez(prog(t, 0.41, 0.83))
    tray_p = ez(prog(t, 0.45, 0.85))
    aop2 = clamp(prog(t, 0.30, 0.42))
    aw = max(2, int(3.2 * S * 0.72))
    col = (245, 245, 247, int(255 * aop2))
    ex, ey = ICON_CX - esz / 2, ICON_CY - esz / 2 + lift
    loc = lambda pts: [(x - ex, y - ey) for x, y in pts]
    polyline(ed, loc(partial([map_arrow(50, 34), map_arrow(50, 56)], stem_p)), col, aw)
    polyline(ed, loc(partial([map_arrow(41.5, 48.5), map_arrow(50, 57), map_arrow(58.5, 48.5)], chev_p)), col, aw)
    polyline(ed, loc(partial([map_arrow(39, 65), map_arrow(61, 65)], tray_p)), col, aw)

    icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    icon.paste(grad, (pad, pad), grad)
    icon.alpha_composite(rim)
    icon.alpha_composite(emblem, ((size - esz) // 2, (size - esz) // 2))
    if abs(scale - 1) > 1e-4:
        ns = max(1, int(size * scale))
        icon = icon.resize((ns, ns), Image.LANCZOS)
    if op < 1:
        icon.putalpha(icon.getchannel("A").point(lambda v: int(v * op)))
    return icon, lift

# ---------------------------------------------------------------- frame
def render(t):
    f = BG.convert("RGBA")
    icon, lift = draw_icon(t)
    if icon is not None:
        f.alpha_composite(icon, (ICON_CX - icon.size[0] // 2,
                                 ICON_CY - icon.size[1] // 2))

    # WSS — whole word rises through a baseline mask
    p = ez(prog(t, 0.702, 1.23))
    if p > 0:
        tf = fnt(38 * S)
        tr = 38 * S * 0.14
        tw = tracked_width("WSS", tf, tr)
        rise = int((1 - p) * WSS_H)
        line = Image.new("RGBA", (int(tw) + 40, WSS_H + rise + 40), (0, 0, 0, 0))
        # gradient fill via mask
        m = Image.new("L", line.size, 0)
        draw_tracked(ImageDraw.Draw(m), line.size[0] / 2, rise + 4, "WSS", tf, tr, 255, stroke=2)
        g = Image.new("RGBA", line.size, (0, 0, 0, 0))
        gd = ImageDraw.Draw(g)
        for y in range(rise + 4, rise + 4 + int(40 * S)):
            fq = clamp((y - rise) / (40 * S))
            gd.line([(0, y), (line.size[0], y)],
                    fill=(int(mix(255, 168, fq)), int(mix(255, 168, fq)),
                          int(mix(255, 178, fq)), 255))
        g.putalpha(m)
        line = g.crop((0, 0, line.size[0], WSS_H))
        line.putalpha(line.getchannel("A").point(lambda v: int(v * p)))
        f.alpha_composite(line, (int(CW / 2 - line.size[0] / 2), WSS_TOP))

    # subtitle
    p = ez(prog(t, 0.822, 1.35))
    if p > 0:
        sf = fnt(11 * S)
        st = 11 * S * 0.34
        rise = int((1 - p) * 34 * S)
        sub = Image.new("RGBA", (CW, 34 * S + rise + 8), (0, 0, 0, 0))
        draw_tracked(ImageDraw.Draw(sub), CW / 2, rise, "WHATSAPP STATUS SAVER", sf, st,
                     (113, 113, 122, int(255 * p)))
        sub = sub.crop((0, 0, CW, 34 * S))
        f.alpha_composite(sub, (0, SUB_TOP))

    # footer
    fp = ez(prog(t, 0.0, 1.20))
    fadeout = 1 - prog(t, 5.28, 6.0)
    if fp > 0 and fadeout > 0:
        ff = fnt(10 * S)
        bottom = CH - 28 * S
        stf = fnt(16 * S)
        studio_top = bottom - int(16 * S)
        from_top = studio_top - 10 * S - 8 * S
        fd = ImageDraw.Draw(f)
        draw_tracked(fd, CW / 2, from_top + int((1 - fp) * 4 * S), "FROM", ff,
                     10 * S * 0.34, (90, 90, 96, int(255 * fp * fadeout)))

        # Gl1tched: blur / tracking in, then sheen + glitch
        gp = prog(t, 0.0, 1.20)
        ls = mix(1.0, 0.4, ez(gp)) * 16 * S
        op = ez(gp) * fadeout
        blur = 10 * (1 - ez(gp))
        if t > 5.28:
            ls = mix(0.4, 0.46, prog(t, 5.28, 6.0)) * 16 * S
            blur = max(blur, 6 * prog(t, 5.28, 6.0))
        line = Image.new("RGBA", (CW, int(30 * S)), (0, 0, 0, 0))
        m = Image.new("L", line.size, 0)
        draw_tracked(ImageDraw.Draw(m), CW / 2, 2, "Gl1tched", stf, ls, 255)
        # sheen sweep 1.44 -> 2.76
        shp = prog(t, 1.44, 2.76)
        base = Image.new("RGBA", line.size, (0, 0, 0, 0))
        bd = ImageDraw.Draw(base)
        band_center = mix(-0.4, 1.4, shp)
        for x in range(CW):
            fx = x / CW
            v = 1 - min(1, abs(fx - band_center) / 0.16)
            shade = int(mix(111, 255, clamp(v)))
            bd.line([(x, 0), (x, line.size[1])], fill=(shade, shade, shade, 255))
        # silver body base
        body = Image.new("RGBA", line.size, (150, 150, 150, 255))
        body.paste(base, (0, 0), m)
        silver = Image.new("RGBA", line.size, (0, 0, 0, 0))
        silver.paste(body, (0, 0), m)

        # glitch bursts
        g1 = 3.36 <= t <= 3.66
        g2 = 4.42 <= t <= 4.52
        if g1 or g2:
            dx = -4 * S if g1 else 3 * S
            for col, off in ((CYAN, -3), (PINK, 3)):
                lay = Image.new("RGBA", line.size, A(col, 0.8))
                lay.putalpha(m)
                band_top = int((8 * S) if off < 0 else (18 * S))
                band = lay.crop((0, band_top, CW, band_top + int(6 * S)))
                line.alpha_composite(band, (off * S, band_top))
            silver = Image.new("RGBA", line.size, (0, 0, 0, 0))
            silver.paste(body, (dx, 0), m)
        if blur > 0.2:
            silver = silver.filter(ImageFilter.GaussianBlur(blur * S / 2))
        if op < 1:
            silver.putalpha(silver.getchannel("A").point(lambda v: int(v * op)))
        f.alpha_composite(silver, (0, studio_top))

    # hero dissolve 5.28 -> 6.0
    if t > 5.28:
        ep = eq(prog(t, 5.28, 6.0))
        sc = 1 - 0.025 * ep
        nw, nh = int(CW * sc), int(CH * sc)
        img = f.resize((nw, nh), Image.LANCZOS)
        img.putalpha(img.getchannel("A").point(lambda v: int(v * (1 - ep))))
        out = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
        out.alpha_composite(img, ((CW - nw) // 2, (CH - nh) // 2))
        f = out

    return f

out_dir = "/data/user/0/ai.antigem/files/usr/tmp/opencode/splashframes_v3"
os.makedirs(out_dir, exist_ok=True)
frames = []
for i in range(N):
    t = i / FPS
    img = render(t).convert("RGB").resize((340, 736), Image.LANCZOS)
    img.save(os.path.join(out_dir, f"f{i:03d}.png"))
    frames.append(img.convert("P", palette=Image.ADAPTIVE, colors=64))
    if i % 10 == 0:
        print("frame", i, "of", N, flush=True)

gif = "/data/user/0/ai.antigem/files/home/projects/WSS-by-gl1tched/preview/wss-splash-v3.gif"
frames[0].save(gif, save_all=True, append_images=frames[1:], duration=int(1000 / FPS),
               loop=0, optimize=True, disposal=2)
print("saved", gif, os.path.getsize(gif))

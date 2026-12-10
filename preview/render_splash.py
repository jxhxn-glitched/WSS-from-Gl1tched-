#!/usr/bin/env python3
"""Render the WSS splash intro to an animated GIF (offline, PIL only)."""
import math, os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 2                      # supersample factor
W, H = 390, 844
CW, CH = W * S, H * S
DUR = 4.2
FPS = 18
N = int(DUR * FPS)

FONT = "/system/fonts/Roboto-Regular.ttf"
ACCENT = (46, 229, 141)
ACCENT2 = (25, 179, 107)

def fnt(px):
    return ImageFont.truetype(FONT, int(px))

def clamp(v, a=0.0, b=1.0):
    return max(a, min(b, v))

def prog(t, a, b):
    if b <= a:
        return 1.0 if t >= b else 0.0
    return clamp((t - a) / (b - a))

def ease_out_expo(x):
    return 1 if x >= 1 else 1 - 2 ** (-10 * x)

def ease_out_quint(x):
    return 1 - (1 - x) ** 5

def ease_in_out(x):
    return 3 * x * x - 2 * x * x * x

def mix(a, b, x):
    return a + (b - a) * x

def alpha(c, a):
    return (c[0], c[1], c[2], int(clamp(a, 0, 1) * 255))

# ---------------------------------------------------------------- backdrop
bg = Image.new("RGB", (CW, CH), (0, 0, 0))
# faint emerald top wash
glow = Image.new("L", (64, 64), 0)
gd = ImageDraw.Draw(glow)
for y in range(64):
    for x in range(64):
        dx = (x - 32) / 32.0
        dy = (y - 24) / 40.0
        v = max(0.0, 1.0 - math.hypot(dx, dy))
        gd.point((x, y), int(10 * v * v * 255))
glow = glow.resize((CW, CH), Image.BICUBIC)
bg = Image.composite(Image.new("RGB", (CW, CH), (2, 12, 9)), bg, glow)

# vignette overlay
vig = Image.new("L", (48, 48), 0)
vd = ImageDraw.Draw(vig)
for y in range(48):
    for x in range(48):
        dx = (x - 23.5) / 23.5
        dy = (y - 21.0) / 24.0
        r = math.hypot(dx, dy) / 1.28
        vd.point((x, y), int(clamp((r - 0.52) / 0.55) ** 1.6 * 190))
vig = vig.resize((CW, CH), Image.BICUBIC)
VIGNETTE = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
VIGNETTE.putalpha(vig)

# ---------------------------------------------------------------- aura sprite
def radial(size, color):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c = size / 2
    steps = 90
    for i in range(steps, 0, -1):
        t = i / steps
        a = int(255 * (1 - t) ** 2.2)
        r = c * t
        d.ellipse([c - r, c - r, c + r, c + r], fill=(color[0], color[1], color[2], a))
    return img.filter(ImageFilter.GaussianBlur(size * 0.055))

AURA = radial(300, ACCENT)

# ---------------------------------------------------------------- geometry
ICON = 108 * S
ICON_CX, ICON_CY = W * S // 2, 680
HERO_TOP = ICON_CY - ICON // 2
WSS_TOP = HERO_TOP + ICON + 26 * S
WSS_H = int(38 * S * 1.05)
SUB_TOP = WSS_TOP + WSS_H + 9 * S

def map_arrow(x, y):
    sc = (ICON * 0.72) / 100.0
    cx = ICON_CX - (ICON * 0.72) / 2
    cy = ICON_CY - (ICON * 0.72) / 2
    return (cx + x * sc, cy + y * sc)

def arc_points(cx, cy, r, a0, a1, steps=48):
    pts = []
    for i in range(steps + 1):
        a = math.radians(mix(a0, a1, i / steps))
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts

def polyline(d, pts, fill, width):
    if len(pts) < 2:
        return
    for i in range(len(pts) - 1):
        d.line([pts[i], pts[i + 1]], fill=fill, width=width)
    r = width / 2
    for p in (pts[0], pts[-1]):
        d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=fill)

def partial(points, p):
    """Return the first p fraction (by length) of a polyline."""
    if p <= 0:
        return []
    if p >= 1:
        return points
    segs = []
    total = 0
    for i in range(len(points) - 1):
        a, b = points[i], points[i + 1]
        L = math.dist(a, b)
        segs.append((a, b, L))
        total += L
    want = total * p
    out = [points[0]]
    acc = 0
    for a, b, L in segs:
        if acc + L <= want:
            out.append(b)
            acc += L
        else:
            f = (want - acc) / L if L else 0
            out.append((mix(a[0], b[0], f), mix(a[1], b[1], f)))
            break
    return out

def gradient_text_size(text, font, tracking):
    d = ImageDraw.Draw(Image.new("RGBA", (1, 1)))
    w = sum(d.textlength(ch, font=font) for ch in text) + tracking * (len(text) - 1)
    b = d.textbbox((0, 0), "Hg", font=font)
    return w, b

def draw_gradient_text(canvas, cx, top, text, font, tracking, c1, c2, size_h, stroke=0):
    """Draw centered text with a vertical gradient, returning nothing."""
    tmp = Image.new("L", canvas.size, 0)
    td = ImageDraw.Draw(tmp)
    widths = [td.textlength(ch, font=font) for ch in text]
    total = sum(widths) + tracking * (len(text) - 1)
    x = cx - total / 2
    for ch, w in zip(text, widths):
        td.text((x, top), ch, font=font, fill=255, stroke_width=stroke, stroke_fill=255)
        x += w + tracking
    grad = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    for y in range(int(top), int(top + size_h) + 1):
        f = clamp((y - top) / max(1, size_h))
        col = (int(mix(c1[0], c2[0], f)), int(mix(c1[1], c2[1], f)),
               int(mix(c1[2], c2[2], f)), 255)
        gd.line([(0, y), (CW, y)], fill=col)
    canvas.paste(grad, (0, 0), tmp)

def draw_solid_tracked(d, cx, top, text, font, tracking, fill):
    widths = [d.textlength(ch, font=font) for ch in text]
    total = sum(widths) + tracking * (len(text) - 1)
    x = cx - total / 2
    for ch, w in zip(text, widths):
        d.text((x, top), ch, font=font, fill=fill)
        x += w + tracking
    return total

# ---------------------------------------------------------------- icon
def draw_icon(t, float_y):
    layer = Image.new("RGBA", (ICON + 40 * S, ICON + 40 * S), (0, 0, 0, 0))
    ox = oy = 20 * S
    size = ICON
    pad = 6

    # reveal
    rv = ease_out_expo(prog(t, 0.21, 0.60))
    if rv <= 0:
        return layer, 0
    scale = mix(0.86, 1.015, rv)
    if t > 0.60:
        scale = mix(1.015, 1.0, ease_out_quint(prog(t, 0.60, 0.80)))
    op = clamp(prog(t, 0.21, 0.40))

    inner = size - 2 * pad
    # interior gradient
    grad = Image.new("RGBA", (inner, inner), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    c_top, c_bot = (12, 12, 16), (5, 5, 7)
    for y in range(inner):
        f = y / inner
        gd.line([(0, y), (inner, y)], fill=(int(mix(c_top[0], c_bot[0], f)),
                                            int(mix(c_top[1], c_bot[1], f)),
                                            int(mix(c_top[2], c_bot[2], f)), 255))
    mask = Image.new("L", (inner, inner), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, inner - 1, inner - 1],
                                           radius=int(inner * 0.255), fill=255)
    grad.putalpha(mask)

    # sheen sweep inside
    shp = prog(t, 0.48, 0.92)
    if 0 < shp < 1:
        sheen_img = Image.new("RGBA", (inner, inner), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sheen_img)
        ss = shp * shp * (3 - 2 * shp)
        pos = mix(-1.2, 1.2, ss) * inner
        band = int(inner * 0.55)
        for i in range(band):
            a = int(52 * (1 - abs(i - band / 2) / (band / 2)))
            x = pos + i - band / 2
            sd.line([(x, 0), (x - inner * 0.42, inner)], fill=(255, 255, 255, a))
        sheen_img.putalpha(Image.composite(sheen_img.getchannel("A"), Image.new("L", (inner, inner), 0), mask))
        grad.alpha_composite(sheen_img)

    # rim
    rim = Image.new("RGBA", (inner + 2 * pad, inner + 2 * pad), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rim)
    rd.rounded_rectangle([0, 0, inner + 2 * pad - 1, inner + 2 * pad - 1],
                         radius=int((inner + 2 * pad) * 0.255),
                         outline=(255, 255, 255, 62), width=max(1, S))

    emblem = Image.new("RGBA", (int(size * 0.78), int(size * 0.78)), (0, 0, 0, 0))
    ed = ImageDraw.Draw(emblem)
    ec = emblem.size[0] / 2
    er = emblem.size[0] * 0.36
    rot = math.radians(mix(-65, 0, ease_out_expo(prog(t, 0.0, 0.46)))) if t < 2.3 else math.radians(mix(0, 12, ease_in_out(prog(t, 2.3, DUR))))
    arc_p = ease_out_expo(prog(t, 0.0, 0.46))
    arc_op = clamp(prog(t, 0.0, 0.06))
    colors = [(46, 229, 141), (229, 229, 234), (140, 140, 148)]
    starts = [-78, 42, 162]
    for i, (col, st) in enumerate(zip(colors, starts)):
        a0 = st + math.degrees(rot)
        a1 = a0 + 94 * arc_p
        pts = arc_points(ec, ec, er, a0, a1, 40)
        w = max(2, int(3.1 * S * 0.78))
        pulse = 1.0
        if t > 1.7 and i == 0:
            pulse = 0.78 + 0.22 * (0.5 + 0.5 * math.sin((t - 1.7) * 2.4))
        col_a = alpha(col, arc_op * pulse)
        polyline(ed, pts, col_a, w)

    # arrow
    stem_p = ease_out_expo(prog(t, 0.23, 0.53))
    chev_p = ease_out_expo(prog(t, 0.29, 0.59))
    tray_p = ease_out_expo(prog(t, 0.32, 0.60))
    aw = max(2, int(3.2 * S * 0.78))
    aop = clamp(prog(t, 0.22, 0.28))
    A = (245, 245, 247, int(255 * aop))
    stem = [map_arrow(50, 34), map_arrow(50, 56)]
    chev = [map_arrow(41.5, 48.5), map_arrow(50, 57), map_arrow(58.5, 48.5)]
    tray = [map_arrow(39, 65), map_arrow(61, 65)]
    # emblem-local coords: subtract emblem offset
    ex = ICON_CX - emblem.size[0] / 2
    ey = ICON_CY - emblem.size[0] / 2
    local = lambda pts: [(x - ex, y - ey) for x, y in pts]
    polyline(ed, local(partial(stem, stem_p)), A, aw)
    polyline(ed, local(partial(chev, chev_p)), A, aw)
    polyline(ed, local(partial(tray, tray_p)), A, aw)

    # composite icon
    icon_img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    icon_img.paste(grad, (pad, pad), grad)
    icon_img.alpha_composite(rim)
    icon_img.alpha_composite(emblem, (int((size - emblem.size[0]) / 2), int((size - emblem.size[1]) / 2)))

    # pop + scale
    pop = 1.0
    if 0.57 <= t <= 0.97:
        pp = prog(t, 0.57, 0.71) if t < 0.71 else 1 - prog(t, 0.71, 0.97)
        pop = 1 + 0.07 * math.sin(pp * math.pi)
    final = scale * pop
    if abs(final - 1) > 1e-4:
        ns = max(1, int(size * final))
        icon_img = icon_img.resize((ns, ns), Image.LANCZOS)
    iw, ih = icon_img.size
    if op < 1:
        a = icon_img.getchannel("A").point(lambda v: int(v * op))
        icon_img.putalpha(a)
    layer.alpha_composite(icon_img, (int(layer.size[0] / 2 - iw / 2),
                                     int(layer.size[1] / 2 - ih / 2 + float_y)))
    return layer, op

# ---------------------------------------------------------------- frame
def render(t):
    frame = bg.convert("RGBA")

    # float
    fy = 0
    if t > 2.18:
        if t < 3.11:
            fy = -3 * S * ease_in_out(prog(t, 2.18, 3.11))
        elif t < 3.86:
            fy = -3 * S * (1 - ease_in_out(prog(t, 3.11, 3.86)))

    # aura
    au = 0
    if t < 0.29:
        au = 0
    elif t < 0.67:
        au = ease_in_out(prog(t, 0.29, 0.67))
    elif t < 1.95:
        au = 1
    elif t < 2.6:
        au = mix(1, 0.55, ease_in_out(prog(t, 1.95, 2.6)))
    else:
        au = mix(0.55, 0.8, ease_in_out(prog(t, 2.6, 3.45)))
    if t > 3.53:
        au *= 1 - prog(t, 3.53, 4.0)
    if au > 0.01:
        breathe = 1 + 0.03 * math.sin(t * 3.0)
        sz = int(ICON * 2.6 * (0.92 + 0.08 * au) * breathe)
        aura = AURA.resize((sz, sz), Image.BILINEAR)
        a = aura.getchannel("A").point(lambda v: int(v * au))
        aura.putalpha(a)
        frame.alpha_composite(aura, (ICON_CX - sz // 2, ICON_CY - sz // 2 + int(fy)))

    # pulse ring
    pp = prog(t, 0.55, 1.05)
    if 0 < pp < 1:
        pr = ICON * (0.55 + 0.17 * ease_out_quint(pp))
        ring = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
        d = ImageDraw.Draw(ring)
        a = 0.45 * (1 - ease_in_out(pp))
        d.ellipse([ICON_CX - pr, ICON_CY - pr + fy, ICON_CX + pr, ICON_CY + pr + fy],
                  outline=alpha(ACCENT, a), width=max(1, S))
        frame.alpha_composite(ring)

    icon, iop = draw_icon(t, fy)
    if iop > 0:
        frame.alpha_composite(icon, (ICON_CX - icon.size[0] // 2, ICON_CY - icon.size[1] // 2))

    # wordmark
    tf = fnt(38 * S)
    tr = 38 * S * 0.14
    letters = "WSS"
    d = ImageDraw.Draw(frame)
    widths = [d.textlength(ch, font=tf) for ch in letters]
    total = sum(widths) + tr * 2
    x = CW / 2 - total / 2
    for i, (ch, w) in enumerate(zip(letters, widths)):
        start = 0.49 + i * 0.055
        p = ease_out_expo(prog(t, start, start + 0.37))
        if p <= 0:
            x += w + tr
            continue
        rise = int((1 - p) * WSS_H)
        line = Image.new("RGBA", (int(w) + 20, WSS_H + rise + 20), (0, 0, 0, 0))
        draw_gradient_text(line, line.size[0] / 2, rise + 2, ch, tf, 0,
                           (255, 255, 255), (168, 168, 178), 38 * S, stroke=2)
        line = line.crop((0, 0, line.size[0], WSS_H))
        a = line.getchannel("A").point(lambda v: int(v * p))
        line.putalpha(a)
        frame.alpha_composite(line, (int(x - 10), WSS_TOP))
        x += w + tr

    # subtitle
    sp = ease_out_expo(prog(t, 0.58, 0.95))
    if sp > 0:
        sf = fnt(11 * S)
        st = 11 * S * 0.34
        rise = int((1 - sp) * 30 * S)
        sub = Image.new("RGBA", (CW, 30 * S + rise + 10), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sub)
        draw_solid_tracked(sd, sub.size[0] / 2, rise, "WHATSAPP STATUS SAVER", sf, st,
                           (113, 113, 122, int(255 * sp)))
        sub = sub.crop((0, 0, CW, 30 * S))
        frame.alpha_composite(sub, (0, SUB_TOP))

    # footer
    fp = ease_out_expo(prog(t, 0.87, 1.30))
    if fp > 0:
        from_f = fnt(9 * S)
        stf = fnt(17 * S)
        bottom = CH - 36 * S
        studio_top = bottom - int(17 * S * 1.0)
        from_top = studio_top - int(9 * S * 1.0) - 7 * S
        fd = ImageDraw.Draw(frame)
        draw_solid_tracked(fd, CW / 2, from_top + int((1 - fp) * 4 * S), "FROM",
                           from_f, 9 * S * 0.42, (92, 92, 100, int(255 * fp)))
        # studio sheen + glitch
        shp = prog(t, 1.29, 1.61)
        glitch = 1.61 <= t <= 1.73
        soff = int((1 - fp) * 5 * S)
        line = Image.new("RGBA", (CW, int(26 * S)), (0, 0, 0, 0))
        draw_gradient_text(line, CW / 2, 0, "Gl1tched", stf, 17 * S * 0.28,
                           (232, 232, 238), (132, 132, 142), 17 * S, stroke=1)
        if glitch:
            for col, dx in ((ACCENT, -3), ((255, 30, 110), 3)):
                gl = line.copy()
                colored = Image.new("RGBA", gl.size, alpha(col, 0.55))
                colored.putalpha(gl.getchannel("A"))
                band_top = int(6 * S) if dx < 0 else int(15 * S)
                band = colored.crop((0, band_top, CW, band_top + int(5 * S)))
                frame.alpha_composite(band, (dx * S // 2, studio_top + soff + band_top))
                line = line  # base drawn below
        a = line.getchannel("A").point(lambda v: int(v * fp))
        line.putalpha(a)
        frame.alpha_composite(line, (0, studio_top + soff))

    # exit
    if t >= 3.53:
        ep = ease_out_quint(prog(t, 3.53, DUR))
        sc = 1 + 0.035 * ep
        nw, nh = int(CW * sc), int(CH * sc)
        img = frame.resize((nw, nh), Image.LANCZOS)
        img = img.filter(ImageFilter.GaussianBlur(2.6 * S * ep))
        a = img.getchannel("A").point(lambda v: int(v * (1 - ep)))
        img.putalpha(a)
        out = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
        out.alpha_composite(img, ((CW - nw) // 2, (CH - nh) // 2))
        frame = out

    frame.alpha_composite(VIGNETTE)
    return frame

# ---------------------------------------------------------------- run
out_dir = "/data/user/0/ai.antigem/files/usr/tmp/opencode/splashframes"
os.makedirs(out_dir, exist_ok=True)
frames = []
for i in range(N):
    t = i / FPS
    img = render(t).convert("RGB").resize((360, 779), Image.LANCZOS)
    img.save(os.path.join(out_dir, f"f{i:03d}.png"))
    frames.append(img.convert("P", palette=Image.ADAPTIVE, colors=64))
    if i % 10 == 0:
        print("frame", i, "of", N, flush=True)

gif = "/data/user/0/ai.antigem/files/home/projects/WSS-by-gl1tched/preview/wss-splash.gif"
frames[0].save(gif, save_all=True, append_images=frames[1:], duration=int(1000 / FPS),
               loop=0, optimize=True, disposal=2)
print("saved", gif, os.path.getsize(gif))

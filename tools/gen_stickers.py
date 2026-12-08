"""Membuat 150 stiker baru (25 bentuk x 6 warna) bergaya sama dengan stiker lama: gradasi vertikal,
outline putih, glow lembut. Output res/drawable-nodpi/st_<bentuk>_<warna>.png (256x256 RGBA) + catalog/stickers.json."""
import json, os, math
import numpy as np, cv2
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
CAT = os.path.join(ROOT, 'app/src/main/assets/catalog/stickers.json')
S = 512; C = S/2.0
def P(x, y): return (int(round(C + x*S)), int(round(C + y*S)))     # koordinat -0.5..0.5, y ke bawah
def new(): return np.zeros((S, S), np.uint8)
def poly(m, pts): cv2.fillPoly(m, [np.array([P(*p) for p in pts], np.int32)], 255, cv2.LINE_AA)
def circ(m, x, y, r): cv2.circle(m, P(x, y), int(r*S), 255, -1, cv2.LINE_AA)
def line(m, pts, w):
    ps = [P(*p) for p in pts]
    cv2.polylines(m, [np.array(ps, np.int32)], False, 255, int(w*S), cv2.LINE_AA)
    for p in ps: cv2.circle(m, p, int(w*S/2), 255, -1, cv2.LINE_AA)
def ell(m, x, y, a, b, ang=0): cv2.ellipse(m, P(x, y), (int(a*S), int(b*S)), ang, 0, 360, 255, -1, cv2.LINE_AA)
def rrect(m, x0, y0, x1, y1, r):
    poly(m, [(x0 + r, y0), (x1 - r, y0), (x1, y0 + r), (x1, y1 - r), (x1 - r, y1), (x0 + r, y1), (x0, y1 - r), (x0, y0 + r)])
    for cx, cy in [(x0 + r, y0 + r), (x1 - r, y0 + r), (x1 - r, y1 - r), (x0 + r, y1 - r)]: circ(m, cx, cy, r)

def star(n, ro, ri, rot=-math.pi/2):
    m = new(); pts = []
    for i in range(n*2):
        r = ro if i % 2 == 0 else ri; a = rot + i*math.pi/n; pts.append((r*math.cos(a), r*math.sin(a)))
    poly(m, pts); return m
def flower(n, pr, pw, cr):
    m = new()
    for i in range(n):
        a = i*2*math.pi/n; ell(m, pr*math.cos(a), pr*math.sin(a), pw, pw*0.62, math.degrees(a))
    circ(m, 0, 0, cr); return m

def sh_matahari():
    m = new(); circ(m, 0, 0, 0.19)
    for i in range(12):
        a = i*math.pi/6; b = 0.055
        poly(m, [(0.25*math.cos(a - b), 0.25*math.sin(a - b)), (0.39*math.cos(a), 0.39*math.sin(a)), (0.25*math.cos(a + b), 0.25*math.sin(a + b))])
    return m
def sh_salju():
    m = new()
    for i in range(6):
        a = i*math.pi/3; ex, ey = 0.36*math.cos(a), 0.36*math.sin(a); line(m, [(0, 0), (ex, ey)], 0.06)
        for t in (0.55, 0.8):
            bx, by = ex*t, ey*t
            for s in (-1, 1):
                aa = a + s*math.pi/4; line(m, [(bx, by), (bx + 0.1*math.cos(aa), by + 0.1*math.sin(aa))], 0.045)
    circ(m, 0, 0, 0.06); return m
def sh_daun():
    m = new(); a = math.radians(-45); pts = []
    for t in np.linspace(0, 1, 40):
        w = 0.2*math.sin(math.pi*t)**0.9; y = 0.38 - 0.76*t
        pts.append((w, y))
    pts = pts + [(-x, y) for x, y in reversed(pts)]
    ca, sa = math.cos(a), math.sin(a); poly(m, [(x*ca - y*sa, x*sa + y*ca) for x, y in pts])
    return m
def sh_api():
    m = new(); pts = []
    for t in np.linspace(0, 1, 50):
        w = 0.26*math.sin(math.pi*t**0.75)*(1 - 0.25*t); y = 0.38 - 0.78*t; x = 0.07*math.sin(t*2.6*math.pi)*t
        pts.append((x + w, y))
    left = [(2*0.0 + (x - 2*0.0) - 2*(x - 0.0) + 0.0, y) for x, y in []]
    right = pts; leftp = []
    for t in np.linspace(1, 0, 50):
        w = 0.26*math.sin(math.pi*t**0.75)*(1 - 0.25*t); y = 0.38 - 0.78*t; x = 0.07*math.sin(t*2.6*math.pi)*t
        leftp.append((x - w, y))
    poly(m, right + leftp); return m
def sh_bintang6(): return star(6, 0.4, 0.2)
def sh_bintang8(): return star(8, 0.4, 0.24)
def sh_bintang12(): return star(12, 0.4, 0.31)
def sh_bunga6(): return flower(6, 0.17, 0.17, 0.11)
def sh_bunga8(): return flower(8, 0.2, 0.15, 0.1)
def sh_spiral():
    m = new(); pts = [(0.015*t*math.cos(t), 0.015*t*math.sin(t)) for t in np.linspace(0.5, 23, 160)]
    k = 0.38/max(max(abs(x), abs(y)) for x, y in pts); line(m, [(x*k, y*k) for x, y in pts], 0.075); return m
def sh_gelombang():
    m = new(); line(m, [(x, 0.13*math.sin(x*math.pi*3.2)) for x in np.linspace(-0.38, 0.38, 80)], 0.1); return m
def sh_zigzag():
    m = new(); line(m, [(-0.36, 0.12), (-0.18, -0.12), (0.0, 0.12), (0.18, -0.12), (0.36, 0.12)], 0.1); return m
def sh_tanda_seru():
    m = new(); rrect(m, -0.075, -0.4, 0.075, 0.12, 0.07); circ(m, 0, 0.3, 0.09); return m
def sh_pita():
    m = new(); poly(m, [(-0.42, -0.17), (0.42, -0.17), (0.32, 0.0), (0.42, 0.17), (-0.42, 0.17), (-0.32, 0.0)]); return m
def sh_label():
    m = new(); poly(m, [(-0.42, 0.0), (-0.22, -0.2), (0.4, -0.2), (0.4, 0.2), (-0.22, 0.2)])
    cv2.circle(m, P(-0.2, 0), int(0.045*S), 0, -1, cv2.LINE_AA); return m
def sh_kapsul():
    m = new(); rrect(m, -0.4, -0.15, 0.4, 0.15, 0.15); return m
def sh_jajaran():
    m = new(); poly(m, [(-0.3, -0.2), (0.42, -0.2), (0.3, 0.2), (-0.42, 0.2)]); return m
def sh_trapesium():
    m = new(); poly(m, [(-0.2, -0.2), (0.2, -0.2), (0.42, 0.2), (-0.42, 0.2)]); return m
def sh_layang():
    m = new(); poly(m, [(0, -0.42), (0.26, -0.08), (0, 0.42), (-0.26, -0.08)]); return m
def sh_setengah():
    m = new(); cv2.ellipse(m, P(0, 0.12), (int(0.4*S), int(0.4*S)), 0, 180, 360, 255, -1, cv2.LINE_AA)
    poly(m, [(-0.4, 0.12), (0.4, 0.12), (0.4, 0.2), (-0.4, 0.2)]); return m
def sh_kepala_panah():
    m = new(); poly(m, [(-0.2, -0.38), (0.0, -0.38), (0.26, 0.0), (0.0, 0.38), (-0.2, 0.38), (0.06, 0.0)]); return m
def sh_garis_tiga():
    m = new()
    for y in (-0.22, 0.0, 0.22): rrect(m, -0.36, y - 0.055, 0.36, y + 0.055, 0.055)
    return m
def sh_titik_tiga():
    m = new()
    for x in (-0.26, 0.0, 0.26): circ(m, x, 0, 0.11)
    return m
def sh_bintang_jatuh():
    m = star(5, 0.2, 0.09)
    m2 = new(); cv2.warpAffine(m, np.float32([[1, 0, 90], [0, 1, -90]]), (S, S), m2); m = m2
    poly(m, [(-0.4, 0.4), (0.0, -0.16), (0.16, 0.0)]); return m
def sh_gigi():
    m = new(); circ(m, 0, 0, 0.3)
    for i in range(10):
        a = i*math.pi/5; b = 0.1
        poly(m, [(0.27*math.cos(a - b), 0.27*math.sin(a - b)), (0.4*math.cos(a - b*0.6), 0.4*math.sin(a - b*0.6)),
                 (0.4*math.cos(a + b*0.6), 0.4*math.sin(a + b*0.6)), (0.27*math.cos(a + b), 0.27*math.sin(a + b))])
    cv2.circle(m, P(0, 0), int(0.11*S), 0, -1, cv2.LINE_AA); return m

SHAPES = [("matahari", "Matahari", sh_matahari), ("salju", "Kristal Salju", sh_salju), ("daun", "Daun", sh_daun), ("api", "Api", sh_api),
          ("bintang6", "Bintang 6", sh_bintang6), ("bintang8", "Bintang 8", sh_bintang8), ("bintang12", "Segel", sh_bintang12),
          ("bunga6", "Bunga 6", sh_bunga6), ("bunga8", "Bunga 8", sh_bunga8), ("spiral", "Spiral", sh_spiral),
          ("gelombang", "Gelombang", sh_gelombang), ("zigzag", "Zigzag", sh_zigzag), ("tandaseru", "Tanda Seru", sh_tanda_seru),
          ("pita", "Pita", sh_pita), ("label", "Label", sh_label), ("kapsul", "Kapsul", sh_kapsul), ("jajaran", "Jajaran Genjang", sh_jajaran),
          ("trapesium", "Trapesium", sh_trapesium), ("layang", "Layang-layang", sh_layang), ("setengah", "Setengah Lingkaran", sh_setengah),
          ("kepalapanah", "Kepala Panah", sh_kepala_panah), ("garistiga", "Tiga Garis", sh_garis_tiga), ("titiktiga", "Tiga Titik", sh_titik_tiga),
          ("bintangjatuh", "Bintang Jatuh", sh_bintang_jatuh), ("gigi", "Roda Gigi", sh_gigi)]
COLORS = [("merah", "Merah", (255, 125, 115), (218, 38, 52)), ("kuning", "Kuning", (255, 238, 125), (248, 186, 18)),
          ("pink", "Pink", (255, 155, 205), (232, 56, 138)), ("tosca", "Tosca", (125, 244, 232), (18, 166, 170)),
          ("emas", "Emas", (255, 230, 140), (196, 134, 16)), ("hitam", "Hitam", (104, 104, 118), (18, 18, 28))]

def render(mask, top, bot):
    ys = np.linspace(0, 1, S, dtype=np.float32)[:, None, None]
    ys0, ys1 = np.where(mask.any(1))[0][[0, -1]]
    t = np.clip((ys - ys0/S)/max((ys1 - ys0)/S, 1e-3), 0, 1)
    fill = np.array(top, np.float32)*(1 - t) + np.array(bot, np.float32)*t            # (S,1,3)
    fill = np.repeat(fill, S, axis=1)
    m = mask.astype(np.float32)/255
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (19, 19))
    outline = cv2.dilate(mask, k).astype(np.float32)/255
    glow = cv2.GaussianBlur(cv2.dilate(mask, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (31, 31))).astype(np.float32)/255, (0, 0), 11)
    # gloss: elips terang di bagian atas, dipotong oleh bentuk
    gl = np.zeros((S, S), np.float32); cv2.ellipse(gl, (int(C - 0.05*S), int(ys0 + (ys1 - ys0)*0.28)), (int(0.22*S), int(0.07*S)), -12, 0, 360, 1.0, -1, cv2.LINE_AA)
    gl = cv2.GaussianBlur(gl, (0, 0), 9)*m*0.28
    rgb = fill*(1 - gl[..., None]) + 255*gl[..., None]
    gcol = np.array(bot, np.float32)*0.5 + 128*0.5
    a_glow = np.clip(glow*0.65, 0, 1)
    out_rgb = gcol*a_glow[..., None]; out_a = a_glow                                    # glow (premultiplied)
    wa = outline[..., None]; out_rgb = 255*wa + out_rgb*(1 - wa); out_a = outline + out_a*(1 - outline)
    fa = m[..., None]; out_rgb = rgb*fa + out_rgb*(1 - fa); out_a = m + out_a*(1 - m)
    pre = np.dstack([out_rgb, out_a*255]).clip(0, 255).astype(np.uint8)                # RGB premultiplied-ish
    im = Image.fromarray(np.dstack([np.where(out_a[..., None] > 1e-4, out_rgb/np.maximum(out_a[..., None], 1e-4), 0).clip(0, 255), out_a[..., None]*255]).astype(np.uint8), 'RGBA')
    im = im.convert('RGBa').resize((256, 256), Image.LANCZOS).convert('RGBA')
    return im

cat = json.load(open(CAT)); items = [i for i in cat['items'] if not i.get('new')]
for sid, sname, fn in SHAPES:
    mask = fn()
    for cid, cname, top, bot in COLORS:
        render(mask, top, bot).save(os.path.join(DRAW, f"st_{sid}_{cid}.png"), optimize=True)
        items.append({"id": f"{sid}_{cid}", "name": f"{sname} {cname}", "group": sname, "new": True})
cat['items'] = items
json.dump(cat, open(CAT, 'w'), ensure_ascii=False, separators=(',', ':'))
print("stiker total", len(items))

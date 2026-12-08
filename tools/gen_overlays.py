"""Membuat 80 overlay baru (8 jenis x 10, 640x360, latar hitam = transparan untuk blend Screen) dan
thumbnail ovp_*.jpg (192px) untuk SEMUA overlay (lama + baru). Update assets/catalog/overlays.json."""
import json, os, math, glob
import numpy as np, cv2
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
CAT = os.path.join(ROOT, 'app/src/main/assets/catalog/overlays.json')
W, H = 640, 360
def canvas(): return np.zeros((H, W, 3), np.float32)
def blur(img, s): return cv2.GaussianBlur(img, (0, 0), s)
def save(img, path): Image.fromarray((np.clip(img, 0, 1)*255 + 0.5).astype(np.uint8)).save(path, optimize=True)
PAL = {"hangat": [(1.0, 0.75, 0.3), (1.0, 0.5, 0.15), (1.0, 0.9, 0.6)], "dingin": [(0.5, 0.8, 1.0), (0.7, 0.9, 1.0), (0.4, 0.6, 1.0)],
       "pink": [(1.0, 0.5, 0.8), (1.0, 0.7, 0.9), (0.9, 0.4, 1.0)], "emas": [(1.0, 0.85, 0.4), (1.0, 0.75, 0.2), (1.0, 0.95, 0.7)],
       "pelangi": [(1, .3, .3), (1, .8, .2), (.3, 1, .4), (.3, .6, 1), (.8, .4, 1)], "hijau": [(0.5, 1.0, 0.6), (0.3, 0.9, 0.5), (0.8, 1.0, 0.7)]}
PK = list(PAL.keys())

def bara(rng, i):
    img = canvas(); pal = PAL[PK[i % 4]]; n = 60 + i*25
    for _ in range(n):
        x, y = rng.uniform(0, W), rng.uniform(0, H); c = np.array(pal[rng.integers(len(pal))])*rng.uniform(0.5, 1)
        r = rng.uniform(0.8, 3.2); L = rng.uniform(0, 16); dx, dy = rng.normal(0, 1)*L*0.4, -L
        cv2.line(img, (int(x), int(y)), (int(x + dx), int(y + dy)), tuple(float(v) for v in c*0.7), 1, cv2.LINE_AA)
        cv2.circle(img, (int(x), int(y)), int(r), tuple(float(v) for v in c), -1, cv2.LINE_AA)
    return np.clip(img + blur(img, 4)*1.6 + blur(img, 12)*0.8, 0, 1)
def konfeti(rng, i):
    img = canvas(); n = 70 + i*22
    for _ in range(n):
        x, y = rng.uniform(0, W), rng.uniform(0, H); c = np.array(PAL["pelangi"][rng.integers(5)])*rng.uniform(0.6, 1)
        w, h = rng.uniform(3, 9), rng.uniform(2, 5); a = rng.uniform(0, 180)
        box = cv2.boxPoints(((x, y), (w, h), a)).astype(np.int32)
        if rng.random() < 0.3: cv2.circle(img, (int(x), int(y)), int(max(w, h)/2), tuple(float(v) for v in c), -1, cv2.LINE_AA)
        else: cv2.fillPoly(img, [box], tuple(float(v) for v in c), cv2.LINE_AA)
    return np.clip(blur(img, 0.6)*1.1, 0, 1)
def gelembung(rng, i):
    img = canvas(); n = 14 + i*5; pal = PAL[PK[(i + 1) % len(PK)]]
    for _ in range(n):
        x, y = rng.uniform(0, W), rng.uniform(0, H); r = rng.uniform(8, 44); c = np.array(pal[rng.integers(len(pal))])
        cv2.circle(img, (int(x), int(y)), int(r), tuple(float(v)*0.55 for v in c), 2, cv2.LINE_AA)
        cv2.circle(img, (int(x - r*0.35), int(y - r*0.35)), max(int(r*0.18), 1), (0.9, 0.9, 0.9), -1, cv2.LINE_AA)
        fill = np.zeros_like(img); cv2.circle(fill, (int(x), int(y)), int(r), tuple(float(v)*0.12 for v in c), -1, cv2.LINE_AA); img += fill
    return np.clip(blur(img, 0.8) + blur(img, 6)*0.5, 0, 1)
def garis_cahaya(rng, i):
    img = canvas(); cols = [(0.4, 0.7, 1.0), (1.0, 0.6, 0.25), (0.8, 0.4, 1.0), (0.3, 1.0, 0.9), (1.0, 0.4, 0.5)]
    c = np.array(cols[i % 5]); n = 2 + i % 3
    for k in range(n):
        y = int(rng.uniform(0.2, 0.8)*H); x0 = rng.uniform(0, W*0.4); x1 = rng.uniform(W*0.6, W)
        cv2.line(img, (int(x0), y), (int(x1), y), tuple(float(v) for v in c), 2, cv2.LINE_AA)
    horiz = blur(img, 1.0)*1.0 + cv2.GaussianBlur(img, (0, 0), sigmaX=60, sigmaY=3)*3.0 + blur(img, 10)*0.5
    return np.clip(horiz, 0, 1)
def prisma(rng, i):
    img = canvas(); ang = math.radians(25 + i*14); cx, cy = rng.uniform(0.1, 0.9)*W, rng.uniform(0.1, 0.9)*H
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); d = ((xx - cx)*math.cos(ang) + (yy - cy)*math.sin(ang))/ (W*0.12)
    for k, c in enumerate([(1, .1, .1), (1, .6, .1), (1, 1, .2), (.2, 1, .3), (.2, .6, 1), (.6, .2, 1)]):
        band = np.exp(-((d - (k - 2.5)*0.45)**2)*3.0)[..., None]*np.array(c, np.float32); img += band*0.55
    mask = np.exp(-((yy*math.cos(ang) - xx*math.sin(ang) - (cy*math.cos(ang) - cx*math.sin(ang)))/(H*0.55))**2)[..., None]
    return np.clip(blur(img*mask, 3), 0, 1)
def sinar(rng, i):
    cx, cy = [(0.0, 0.0), (1.0, 0.0), (0.5, -0.1), (0.0, 0.5), (1.0, 0.5)][i % 5]; cx *= W; cy *= H
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); a = np.arctan2(yy - cy, xx - cx); d = np.sqrt((xx - cx)**2 + (yy - cy)**2)
    rays = (0.5 + 0.5*np.sin(a*(14 + i*3) + rng.uniform(0, 6)))**3*(0.5 + 0.5*np.sin(a*5.0 + 1.0)); fall = np.exp(-d/(W*0.6))
    col = np.array([(1, .85, .5), (.7, .85, 1), (1, .6, .8), (.8, 1, .7), (1, .75, .4)][i % 5], np.float32)
    return np.clip(blur((rays*fall)[..., None]*col*0.8, 2.0) + blur(np.exp(-d/(W*0.15))[..., None]*col*0.5, 8), 0, 1)
def kabut(rng, i):
    acc = np.zeros((H, W), np.float32)
    for o in range(5):
        s = 2**(o + 1); small = rng.random((H//(120//s*2 + 1) + 2, W//(120//s*2 + 1) + 2)).astype(np.float32)
        acc += cv2.resize(small, (W, H), interpolation=cv2.INTER_CUBIC)/(1.6**o)
    acc = (acc - acc.min())/(acc.max() - acc.min()); acc = np.clip((acc - 0.35)*1.6, 0, 1)**1.5
    tints = [(0.55, 0.65, 0.9), (0.8, 0.6, 0.9), (0.7, 0.75, 0.8), (1.0, 0.8, 0.6), (0.6, 0.9, 0.85)]
    return np.clip(acc[..., None]*np.array(tints[i % 5], np.float32)*(0.45 + 0.05*(i//5 + 1)), 0, 1)
def glitter(rng, i):
    img = canvas(); pal = PAL[["emas", "pink", "dingin", "pelangi", "hangat"][i % 5]]; n = 90 + i*30
    for _ in range(n):
        x, y = int(rng.uniform(0, W)), int(rng.uniform(0, H)); c = np.array(pal[rng.integers(len(pal))])*rng.uniform(0.6, 1); r = int(rng.uniform(1, 7)); cc = tuple(float(v) for v in c)
        cv2.line(img, (x - r, y), (x + r, y), cc, 1, cv2.LINE_AA); cv2.line(img, (x, y - r), (x, y + r), cc, 1, cv2.LINE_AA)
        cv2.circle(img, (x, y), 1, (1, 1, 1), -1, cv2.LINE_AA)
    return np.clip(img + blur(img, 3)*1.5, 0, 1)
TYPES = [("bara", "Bara Api", bara), ("konfeti", "Konfeti", konfeti), ("gelembung", "Gelembung", gelembung), ("garis", "Garis Cahaya", garis_cahaya),
         ("prisma", "Prisma", prisma), ("sinar", "Sinar", sinar), ("kabut", "Kabut", kabut), ("glitter", "Glitter", glitter)]

cat = json.load(open(CAT)); items = [i for i in cat['items'] if not i.get('new')]
for tid, tname, fn in TYPES:
    for i in range(10):
        rng = np.random.default_rng(1000*(TYPES.index((tid, tname, fn)) + 1) + i)
        save(fn(rng, i), os.path.join(DRAW, f"ov_{tid}_{i + 1:02d}.png"))
        items.append({"id": f"{tid}_{i + 1:02d}", "name": f"{tname} {i + 1:02d}", "group": tname, "new": True})
cat['items'] = items
json.dump(cat, open(CAT, 'w'), ensure_ascii=False, separators=(',', ':'))
base = np.array(Image.open(os.path.join(DRAW, 'fx_original.png')).convert('RGB').resize((192, 192), Image.LANCZOS)).astype(np.float32)/255
for it in items:
    ov = np.array(Image.open(os.path.join(DRAW, f"ov_{it['id']}.png")).convert('RGB').resize((192, 192), Image.LANCZOS)).astype(np.float32)/255
    out = 1 - (1 - base)*(1 - ov)
    Image.fromarray((out*255 + 0.5).astype(np.uint8)).save(os.path.join(DRAW, f"ovp_{it['id']}.jpg"), quality=84, optimize=True)
print("overlay total", len(items))

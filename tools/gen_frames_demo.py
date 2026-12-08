"""Membuat 60 bingkai (res fr_*.png 512x512 RGBA, 9-slice 18% dipakai frame.frag), preview frp_*.jpg,
dan catalog/frames.json."""
import json, os, math
import numpy as np, cv2
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
CAT = os.path.join(ROOT, 'app/src/main/assets/catalog/frames.json')
S = 512; B = 92
COL = {"putih": (250, 250, 250), "hitam": (18, 18, 22), "emas": (222, 176, 60), "merah": (214, 40, 54), "biru": (24, 52, 120), "pink": (240, 96, 160)}
def rgba(): return np.zeros((S, S, 4), np.uint8)
def rect(im, x0, y0, x1, y1, c, th=-1): cv2.rectangle(im, (x0, y0), (x1, y1), (*c, 255), th, cv2.LINE_AA)
def frame_ring(im, c, t):  # cincin tebal t px dari tepi
    rect(im, 0, 0, S - 1, S - 1, c, -1); im[t:S - t, t:S - t] = 0
def f_garis_tipis(c): im = rgba(); rect(im, 22, 22, S - 23, S - 23, c, 6); return im
def f_garis_ganda(c): im = rgba(); rect(im, 14, 14, S - 15, S - 15, c, 6); rect(im, 32, 32, S - 33, S - 33, c, 3); return im
def f_tebal(c): im = rgba(); frame_ring(im, c, 60); rect(im, 70, 70, S - 71, S - 71, c, 3); return im
def f_sudut(c):
    im = rgba(); L, t, o = 80, 9, 22
    for sx in (0, 1):
        for sy in (0, 1):
            x = o if sx == 0 else S - o; y = o if sy == 0 else S - o; dx = 1 if sx == 0 else -1; dy = 1 if sy == 0 else -1
            cv2.line(im, (x, y), (x + dx*L, y), (*c, 255), t, cv2.LINE_AA); cv2.line(im, (x, y), (x, y + dy*L), (*c, 255), t, cv2.LINE_AA)
    return im
def f_polaroid(c):
    im = rgba(); frame_ring(im, c, 88)
    sh = np.zeros((S, S), np.float32); sh[88:S - 88, 88:S - 88] = 1; sh = cv2.GaussianBlur(sh, (0, 0), 7)
    a = (1 - sh)*0.0; edge = cv2.GaussianBlur(1 - sh, (0, 0), 3)
    inner = (np.abs(cv2.GaussianBlur(sh, (0, 0), 5) - sh) > 0)  # tidak dipakai
    return im
def f_bulat(c):
    im = rgba(); rect(im, 0, 0, S - 1, S - 1, c, -1)
    m = np.zeros((S, S), np.uint8); r = 46; m2 = m.copy()
    cv2.rectangle(m2, (70 + r, 70), (S - 71 - r, S - 71), 255, -1); cv2.rectangle(m2, (70, 70 + r), (S - 71, S - 71 - r), 255, -1)
    for cx, cy in [(70 + r, 70 + r), (S - 71 - r, 70 + r), (70 + r, S - 71 - r), (S - 71 - r, S - 71 - r)]: cv2.circle(m2, (cx, cy), r, 255, -1, cv2.LINE_AA)
    im[..., 3] = 255 - m2; return im
def f_film(c):
    im = rgba(); frame_ring(im, c, 80); hole = (235, 235, 235) if sum(c) < 300 else (60, 60, 60)
    for k in range(10):
        p = 40 + k*48
        for (x, y) in [(p, 22), (p, S - 58), (22, p), (S - 58, p)]: cv2.rectangle(im, (x, y), (x + 22, y + 36 if y in (22, S - 58) else y + 22), (*hole, 255), -1, cv2.LINE_AA)
    return im
def f_renda(c):
    im = rgba(); frame_ring(im, c, 56)
    for k in range(16):
        p = int((k + 0.5)*S/16)
        for (x, y) in [(p, 56), (p, S - 57), (56, p), (S - 57, p)]: cv2.circle(im, (x, y), 17, (*c, 255), -1, cv2.LINE_AA)
    return im
def f_gradien(c):
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32); d = np.minimum(np.minimum(xx, S - 1 - xx), np.minimum(yy, S - 1 - yy))
    a = np.clip(1 - d/B, 0, 1)**1.6; im = np.zeros((S, S, 4), np.uint8); im[..., :3] = c; im[..., 3] = (a*235).astype(np.uint8); return im
def f_bintang(c):
    im = rgba(); rect(im, 30, 30, S - 31, S - 31, c, 4)
    for (x, y) in [(30, 30), (S - 31, 30), (30, S - 31), (S - 31, S - 31)]:
        pts = [(x + (30 if i % 2 == 0 else 13)*math.cos(-math.pi/2 + i*math.pi/5), y + (30 if i % 2 == 0 else 13)*math.sin(-math.pi/2 + i*math.pi/5)) for i in range(10)]
        cv2.fillPoly(im, [np.array(pts, np.int32)], (*c, 255), cv2.LINE_AA)
    return im
STY = [("garis_tipis", "Garis Tipis", f_garis_tipis), ("garis_ganda", "Garis Ganda", f_garis_ganda), ("tebal", "Tebal", f_tebal), ("sudut", "Sudut", f_sudut),
       ("polaroid", "Polaroid", f_polaroid), ("bulat", "Jendela Bulat", f_bulat), ("film", "Film", f_film), ("renda", "Renda", f_renda),
       ("gradien", "Gradien", f_gradien), ("bintang", "Bintang", f_bintang)]
base = Image.open(os.path.join(DRAW, 'fx_original.png')).convert('RGBA').resize((192, 192), Image.LANCZOS)
items = []
for sid, sname, fn in STY:
    for cid, c in COL.items():
        im = fn(c); pil = Image.fromarray(im, 'RGBA')
        pil.save(os.path.join(DRAW, f"fr_{sid}_{cid}.png"), optimize=True)
        pv = base.copy(); pv.alpha_composite(pil.resize((192, 192), Image.LANCZOS)); pv.convert('RGB').save(os.path.join(DRAW, f"frp_{sid}_{cid}.jpg"), quality=84)
        items.append({"id": f"{sid}_{cid}", "name": f"{sname} {cid.capitalize()}", "group": sname})
json.dump({"version": 1, "slice": 0.18, "items": items}, open(CAT, 'w'), ensure_ascii=False, separators=(',', ':'))
print("bingkai", len(items))

print("selesai")

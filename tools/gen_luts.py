"""Menambah 200 LUT 3D 17x17x17 (strip PNG 289x17 + preview 192px) dan memperbarui assets/catalog/luts.json.
Layout strip: baris = G, kolom = B*17 + R (sama dengan lut.frag). Jalankan dari root project."""
import json, os, sys
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from looks import *

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
CAT = os.path.join(ROOT, 'app/src/main/assets/catalog/luts.json')
cat = json.load(open(CAT))
items = [i for i in cat['items'] if int(i['id']) <= 120]
N = 17
g, b, r = np.meshgrid(np.arange(N), np.arange(N), np.arange(N), indexing='ij')   # [g][b][r]
lattice = np.stack([r, g, b], -1).astype(np.float32)/(N - 1)                      # (G,B,R,3)
base = np.array(Image.open(os.path.join(DRAW, 'fx_original.png')).convert('RGB').resize((192, 192), Image.LANCZOS)).astype(np.float32)/255

picks = [1, 3, 4, 5, 6]     # Lembut, Standar, Pekat, Terang, Gelap
ALL = [("WARNA", WARNA), ("SINEMA", SINEMA), ("POTRET", POTRET)]
n = 121
for _, d in ALL:
    for an, arch in d.items():
        for vi in picks:
            if n > 320: break
            var = VARIANTS[vi]; P = vary(arch, var); P['vig'] = 0; P['grain'] = 0
            out = grade_color(lattice, P)                                   # (G,B,R,3)
            strip = (out.reshape(N, N*N, 3)*255 + 0.5).astype(np.uint8)     # baris G, kolom B*17+R
            Image.fromarray(strip).save(os.path.join(DRAW, f"lut_{n:03d}.png"), optimize=True)
            prev = (grade_color(base, P)*255 + 0.5).astype(np.uint8)
            Image.fromarray(prev).save(os.path.join(DRAW, f"lutp_{n:03d}.jpg"), quality=84, optimize=True)
            items.append({"id": f"{n:03d}", "name": f"LUT {an} {var[0]}", "group": an}); n += 1
cat['items'] = items
json.dump(cat, open(CAT, 'w'), ensure_ascii=False, separators=(',', ':'))
print("LUT total", len(items))

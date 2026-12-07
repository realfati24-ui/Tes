"""Menambah 50 preset kategori SILUET (style mode 7) + thumbnail ke presets.json. Idempoten."""
import json, os, sys
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from fxlib import render_thumb
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
J = os.path.join(ROOT, 'app/src/main/assets/presets/presets.json'); D = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
PAL = [("Senja", (1, .55, .15), (.35, .1, .35), (.03, .02, .05)), ("Fajar Pink", (1, .7, .6), (.5, .35, .7), (.06, .03, .08)),
       ("Jingga Api", (1, .35, .1), (.2, 0, .05), (0, 0, 0)), ("Biru Malam", (.3, .5, .9), (.02, .04, .2), (.01, .01, .04)),
       ("Neon Ungu", (1, .2, .7), (.15, .05, .4), (.02, 0, .06)), ("Hijau Aurora", (.3, 1, .7), (.02, .15, .2), (0, .03, .04)),
       ("Emas", (1, .85, .4), (.6, .3, .1), (.05, .02, 0)), ("Putih Kabut", (1, 1, 1), (.7, .8, .9), (.1, .12, .18)),
       ("Merah Tua", (.9, .1, .15), (.25, 0, .05), (0, 0, 0)), ("Tosca Pagi", (.7, 1, .95), (.2, .6, .7), (.02, .08, .1))]
LV = [("Tipis", .30, .06, 0.0), ("Sedang", .42, .05, 0.0), ("Tebal", .55, .04, 0.0), ("Detail", .42, .08, .25)]
r4 = lambda t: [round(float(x), 4) for x in t]
def layer(thr, soft, keep, inv, bot, top, sil):
    return {"f": "style", "m": 7.0, "a": r4((thr, soft, keep, 1.0 if inv else 0.0)), "b": r4((*bot, 0)), "c": r4((0, 0, 0, 0)), "c1": r4(sil), "c2": r4(top)}
new = []; n = 1
for name, bot, top, sil in PAL:
    for lv, thr, soft, keep in LV:
        new.append({"id": f"siluet_{n:03d}", "name": f"Siluet {name} {lv}", "cat": "SILUET", "layers": [layer(thr, soft, keep, False, bot, top, sil)]}); n += 1
for name, bot, top, sil in PAL:
    new.append({"id": f"siluet_{n:03d}", "name": f"Siluet Terbalik {name}", "cat": "SILUET", "layers": [layer(.5, .06, 0.0, True, bot, top, sil)]}); n += 1
data = json.load(open(J)); data['presets'] = [p for p in data['presets'] if p['cat'] != 'SILUET'] + new
data['count'] = len(data['presets']); json.dump(data, open(J, 'w'), ensure_ascii=False, separators=(',', ':'))
base = np.array(Image.open(os.path.join(D, 'fx_original.png')).convert('RGB'))
for p in new:
    Image.fromarray(render_thumb(base, p['layers'], 192, 2, time=0.6)).save(os.path.join(D, f"fxp_{p['id']}.jpg"), quality=84, optimize=True)
print("siluet", len(new), "total preset", data['count'])

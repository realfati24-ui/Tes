"""Menambah ~1100 preset baru ke assets/presets/presets.json dan membuat ulang SEMUA thumbnail fxp_*.jpg
dengan satu pipeline (port shader di fxlib.py). Jalankan dari root project: python3 tools/gen_presets.py"""
import json, os, sys, math, random
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from fxlib import render_thumb
from looks import *

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, 'app/src/main/assets/presets/presets.json')
DRAW = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
rnd = random.Random(20261206)
r4 = lambda t: [round(float(x), 4) for x in t]

def pad4(t): t = list(t); return t + [0.0]*(4 - len(t))
def L(f, m=0.0, a=(0, 0, 0, 0), b=(0, 0, 0, 0), c=(0, 0, 0, 0), c1=(0, 0, 0), c2=(0, 0, 0)):
    return {"f": f, "m": float(m), "a": r4(pad4(a)), "b": r4(pad4(b)), "c": r4(pad4(c)), "c1": r4(c1), "c2": r4(c2)}

def lerp(a, b, t): return a + (b - a)*t
def spread(lo, hi, i, n): return lerp(lo, hi, i/max(n - 1, 1))

new = []
def add(pid, name, cat, layers): new.append({"id": pid, "name": name, "cat": cat, "layers": layers})

# ---------------------------------------------------------------- WARNA / SINEMA / POTRET
def grade_family(arch_dict, cat, prefix, start):
    n = start
    for an, arch in arch_dict.items():
        for var in VARIANTS:
            add(f"{prefix}_{n:03d}", f"{an} {var[0]}", cat, [grade_layer(vary(arch, var))]); n += 1
grade_family(WARNA, "WARNA", "grade", 261)
grade_family(SINEMA, "SINEMA", "cine", 1)
grade_family(POTRET, "POTRET", "portrait", 1)

# ---------------------------------------------------------------- NEON (grade + light)
NEON = {
 "Ungu Malam":  (A(con=1.25, sat=1.35, exp=-0.12, tint=0.4, vig=0.3, split=0.9, c1=(0.06, -0.02, 0.10), c2=(0.12, 0.0, 0.12)), (0.8, 0.3, 1.0), (0.7, 0.2, 1.0)),
 "Cyan Laser":  (A(con=1.25, sat=1.35, exp=-0.10, warm=-0.5, vig=0.3, split=0.9, c1=(-0.06, 0.02, 0.08), c2=(-0.02, 0.10, 0.12)), (0.3, 1.0, 1.0), (0.1, 0.8, 1.0)),
 "Pink Panas":  (A(con=1.25, sat=1.45, exp=-0.08, tint=0.7, vig=0.3, split=0.9, c1=(0.08, -0.02, 0.04), c2=(0.14, 0.0, 0.08)), (1.0, 0.3, 0.7), (1.0, 0.2, 0.6)),
 "Lime Radiasi": (A(con=1.25, sat=1.40, exp=-0.10, tint=-0.5, vig=0.3, split=0.9, c1=(-0.02, 0.06, -0.02), c2=(0.04, 0.12, -0.02)), (0.6, 1.0, 0.2), (0.7, 1.0, 0.1)),
 "Merah Laser": (A(con=1.30, sat=1.35, exp=-0.12, warm=0.4, vig=0.35, split=0.9, c1=(0.08, -0.03, -0.03), c2=(0.14, 0.0, -0.02)), (1.0, 0.2, 0.2), (1.0, 0.1, 0.1)),
 "Synthwave":   (A(con=1.25, sat=1.40, exp=-0.08, tint=0.5, vig=0.3, split=1.0, c1=(0.04, -0.02, 0.10), c2=(0.14, 0.04, 0.0)), (1.0, 0.4, 0.9), (0.3, 0.8, 1.0)),
 "Tokyo Malam": (A(con=1.30, sat=1.25, exp=-0.15, warm=-0.2, vig=0.4, split=0.8, c1=(-0.04, 0.0, 0.06), c2=(0.10, 0.02, 0.08)), (1.0, 0.6, 0.6), (0.4, 0.6, 1.0)),
 "Kabut Neon":  (A(con=1.05, sat=1.20, exp=0.0, fade=0.12, tint=0.3, vig=0.2, split=0.6, c1=(0.04, 0.02, 0.06), c2=(0.06, 0.04, 0.10)), (0.8, 0.7, 1.0), (0.7, 0.9, 1.0)),
 "Cyber Biru":  (A(con=1.28, sat=1.30, exp=-0.10, warm=-0.6, vig=0.3, split=0.9, c1=(-0.04, 0.0, 0.10), c2=(0.0, 0.06, 0.14)), (0.3, 0.6, 1.0), (0.2, 0.5, 1.0)),
 "Vapor":       (A(con=1.10, sat=1.30, exp=0.0, fade=0.08, tint=0.4, vig=0.2, split=0.8, c1=(0.06, 0.02, 0.08), c2=(0.02, 0.10, 0.10)), (1.0, 0.7, 1.0), (0.5, 1.0, 0.9)),
}
n = 1
corner = [(0.1, 0.9), (0.9, 0.9), (0.1, 0.1), (0.9, 0.1), (0.5, 0.95), (0.5, 0.05)]
for an, (garch, bloom, glow) in NEON.items():
    for vi, var in enumerate(VARIANTS):
        s = var[1]; P = vary(garch, var)
        gx, gy = corner[(n + vi) % len(corner)]
        lay2 = L('light', 0, a=(0.45 + 0.7*s, 0.45, 0.20, 0.9 + 0.3*s), b=(0.25 + 0.35*s, gx, gy, 0.7 + 0.3*s),
                 c=(0, 0.5, 0.5, 0), c1=bloom, c2=glow)
        add(f"neon_{n:03d}", f"{an} {var[0]}", "NEON", [grade_layer(P), lay2]); n += 1

# ---------------------------------------------------------------- GLITCH (+110)
GL = [("Geser RGB", 14, lambda t: L('glitch', a=(spread(0.002, 0.022, t[0], t[1]), 0, 0, 0))),
      ("Blok Rusak", 14, lambda t: L('glitch', a=(0.004, spread(0.06, 0.5, t[0], t[1]), 0, 0.02))),
      ("Garis Scan", 14, lambda t: L('glitch', a=(0.003, 0, spread(0.2, 0.9, t[0], t[1]), 0.02))),
      ("Statis TV", 14, lambda t: L('glitch', a=(0.002, 0.05, 0.15, spread(0.06, 0.36, t[0], t[1])))),
      ("Piksel Retak", 14, lambda t: L('glitch', a=(0.003, 0.08, 0, 0), b=(spread(24, 150, t[0], t[1]), 0, 0, 0))),
      ("Goyang Sinyal", 14, lambda t: L('glitch', a=(0.004, 0.12, 0.2, 0.03), b=(0, spread(0.5, 3.0, t[0], t[1]), 0, 0))),
      ("VHS Pecah", 14, lambda t: L('glitch', a=(spread(0.003, 0.012, t[0], t[1]), 0.15, 0.35, 0.08), b=(0, 1.2, 0, 0))),
      ("Kamera Rusak", 14, lambda t: L('glitch', a=(spread(0.004, 0.014, t[0], t[1]), 0.25, 0.4, 0.12), b=(60 + t[0]*4, 1.5, 0, 0)))]
n = 61
for nm, cnt, fn in GL:
    for i in range(cnt):
        add(f"glitch_{n:03d}", f"{nm} {i + 1:02d}", "GLITCH", [fn((i, cnt))]); n += 1

# ---------------------------------------------------------------- DISTORSI (+100)
DS = [("Gelombang Air", 15, lambda i, c: L('distort', 0, a=(spread(0.003, 0.025, i, c), spread(5, 40, i, c), spread(0.5, 5, i, c)))),
      ("Pusaran", 15, lambda i, c: L('distort', 1, a=(spread(1.5, 9.0, i, c), 0, 0, 0))),
      ("Pusaran Balik", 8, lambda i, c: L('distort', 1, a=(-spread(1.5, 8.0, i, c), 0, 0, 0))),
      ("Lensa Cembung", 12, lambda i, c: L('distort', 2, a=(spread(0.15, 0.95, i, c), 0, 0, 0))),
      ("Lensa Cekung", 5, lambda i, c: L('distort', 2, a=(-spread(0.2, 0.6, i, c), 0, 0, 0))),
      ("Kaleidoskop", 14, lambda i, c: L('distort', 4, a=(0, 3 + i*(13/(c - 1)), 0, 0))),
      ("Zoom Cepat", 12, lambda i, c: L('distort', 5, a=(spread(0.05, 0.5, i, c), 0, 0, 0))),
      ("Riak Kolam", 16, lambda i, c: L('distort', 6, a=(spread(0.003, 0.02, i, c), spread(20, 90, i, c), spread(1, 6, i, c))))]
n = 51
for nm, cnt, fn in DS:
    for i in range(cnt):
        add(f"distort_{n:03d}", f"{nm} {i + 1:02d}", "DISTORSI", [fn(i, cnt)]); n += 1
for i, (nm, w) in enumerate([("Cermin Kiri-Kanan", 0.0), ("Cermin Atas-Bawah", 1.0), ("Cermin Empat Arah", 2.0)]):
    add(f"distort_{n:03d}", nm, "DISTORSI", [L('distort', 3, a=(0, 0, 0, w))]); n += 1

# ---------------------------------------------------------------- CAHAYA (+100)
COL = {"Putih": (1, 1, 1), "Hangat": (1, 0.85, 0.6), "Dingin": (0.6, 0.85, 1), "Pink": (1, 0.6, 0.8), "Emas": (1, 0.8, 0.3),
       "Ungu": (0.75, 0.55, 1), "Hijau": (0.6, 1, 0.7), "Oranye": (1, 0.55, 0.2), "Biru": (0.3, 0.55, 1), "Merah": (1, 0.3, 0.3)}
cn = list(COL.keys())
n = 41
for i in range(20):   # bloom
    col = cn[i % len(cn)]; t = i//len(cn)
    add(f"light_{n:03d}", f"Bloom {col} {t + 1:02d}", "CAHAYA",
        [L('light', a=(spread(0.45, 1.3, i, 20), spread(0.35, 0.75, 20 - i, 20), 0.1*(i % 3), spread(0.6, 1.6, i, 20)), c1=COL[col], c2=COL[col])]); n += 1
spots = [(0.05, 0.95), (0.95, 0.95), (0.05, 0.05), (0.95, 0.05), (0.5, 0.98), (0.5, 0.02), (0.02, 0.5), (0.98, 0.5), (0.3, 0.8), (0.7, 0.8)]
for i in range(30):   # cahaya sudut
    col = cn[(i*3) % len(cn)]; sx, sy = spots[i % len(spots)]
    add(f"light_{n:03d}", f"Cahaya {col} {i + 1:02d}", "CAHAYA",
        [L('light', a=(0, 0.6, 0.1, 0.6), b=(spread(0.35, 1.0, i % 10, 10), sx, sy, spread(0.5, 1.1, (i*7) % 10, 10)), c1=(1, 1, 1), c2=COL[col])]); n += 1
for i in range(20):   # lens flare
    fx = 0.2 + 0.6*((i*37) % 100)/100; fy = 0.2 + 0.6*((i*53) % 100)/100
    add(f"light_{n:03d}", f"Lens Flare {i + 1:02d}", "CAHAYA",
        [L('light', a=(0.2, 0.7, 0.05, 0.6), b=(0, 0.5, 0.5, 0.5), c=(spread(0.4, 1.0, i, 20), fx, fy, 0), c1=COL[cn[i % len(cn)]], c2=(1, 1, 1))]); n += 1
for i in range(15):   # vignette
    add(f"light_{n:03d}", f"Vignette {i + 1:02d}", "CAHAYA", [L('light', a=(0, 0.6, spread(0.25, 1.0, i, 15), 0.5), b=(0, 0.5, 0.5, 0.5))]); n += 1
for i in range(15):   # sinar
    warm = i % 2 == 0; sx, sy = spots[i % len(spots)]
    add(f"light_{n:03d}", f"Sinar {'Hangat' if warm else 'Dingin'} {i//2 + 1:02d}", "CAHAYA",
        [L('light', a=(spread(0.3, 0.8, i, 15), 0.5, 0.35, 1.0), b=(spread(0.3, 0.7, i, 15), sx, sy, 0.9),
           c1=COL["Hangat" if warm else "Dingin"], c2=COL["Oranye" if warm else "Biru"])]); n += 1

# ---------------------------------------------------------------- STILISASI (+90)
DUO = [("Ungu Kuning", (.10, .02, .30), (1, .85, .2)), ("Biru Pink", (.02, .05, .35), (1, .5, .7)), ("Hijau Krem", (.03, .2, .12), (.98, .95, .75)),
       ("Merah Putih", (.35, .02, .05), (1, .95, .92)), ("Teal Oranye", (0, .2, .25), (1, .6, .2)), ("Navy Emas", (.02, .04, .18), (1, .8, .35)),
       ("Hitam Cyan", (0, 0, .05), (.3, 1, 1)), ("Magenta Biru", (.4, 0, .4), (.3, .7, 1)), ("Coklat Krem", (.15, .07, .03), (1, .92, .8)),
       ("Indigo Mint", (.1, .05, .35), (.6, 1, .8)), ("Maroon Pink", (.25, 0, .1), (1, .7, .8)), ("Hijau Lime", (0, .15, 0), (.8, 1, .3)),
       ("Abu Es", (.1, .12, .18), (.85, .95, 1)), ("Violet Peach", (.2, .05, .3), (1, .75, .6)), ("Zaitun Kuning", (.12, .15, 0), (1, .95, .5)),
       ("Hitam Putih", (0, 0, 0), (1, 1, 1)), ("Merah Hitam", (0, 0, 0), (1, .15, .15)), ("Biru Hitam", (0, 0, 0), (.2, .5, 1)),
       ("Pink Hitam", (0, 0, 0), (1, .3, .7)), ("Hijau Hitam", (0, 0, 0), (.2, 1, .4)), ("Oranye Biru Tua", (0, .05, .25), (1, .55, .1)),
       ("Sakura", (.35, .1, .2), (1, .9, .93)), ("Lavender", (.2, .15, .4), (.95, .9, 1)), ("Mint Teal", (0, .25, .25), (.85, 1, .95)),
       ("Senja Ungu", (.15, 0, .3), (1, .5, .3)), ("Kopi", (.1, .05, .02), (.9, .75, .55)), ("Emas Gelap", (.08, .05, 0), (1, .85, .3)),
       ("Samudra", (0, .1, .3), (.4, .9, 1)), ("Api", (.2, 0, 0), (1, .8, .1)), ("Galaksi", (.05, 0, .2), (.9, .4, 1))]
n = 41
for i in range(10):
    add(f"style_{n:03d}", f"Poster Warna {i + 1:02d}", "STILISASI", [L('style', 0, a=(2 + i*0.9, 0, 0, 0), c1=(1, 1, 1))]); n += 1
for nm, d, l in DUO:
    add(f"style_{n:03d}", f"Duotone {nm}", "STILISASI", [L('style', 1, c1=d, c2=l)]); n += 1
BG = [(1, 1, 1), (.98, .94, .85), (0, 0, 0), (.05, .08, .2), (1, .85, .9), (.85, .95, 1), (.1, .1, .1), (1, .95, .6), (.9, 1, .9), (.2, .0, .25)]
for i, bg in enumerate(BG):
    add(f"style_{n:03d}", f"Halftone {i + 1:02d}", "STILISASI", [L('style', 2, a=(spread(24, 96, i, 10), 0, 0, 0), c1=bg)]); n += 1
PAPER = [((.98, .95, .85), (.1, .1, .1)), ((1, 1, 1), (0, 0, 0)), ((.95, .9, .75), (.3, .15, .05)), ((.9, .95, 1), (.05, .1, .3)),
         ((1, .92, .92), (.4, .0, .1)), ((.92, 1, .92), (.0, .25, .1)), ((.1, .1, .15), (.9, .9, 1)), ((.05, .1, .2), (.6, .9, 1)),
         ((.2, .1, .0), (1, .85, .5)), ((.95, .95, .95), (.25, .25, .3))]
for i, (pp, ink) in enumerate(PAPER):
    add(f"style_{n:03d}", f"Sketsa {i + 1:02d}", "STILISASI", [L('style', 3, a=(spread(3, 12, i, 10), 0, 0, 0), c1=pp, c2=ink)]); n += 1
NE = [(0.2, 1, 1), (1, 0.2, 0.8), (0.6, 1, 0.2), (1, 0.6, 0.1), (0.5, 0.4, 1), (1, 0.2, 0.2), (0.2, 1, 0.6), (1, 1, 0.3), (0.3, 0.6, 1), (1, 1, 1)]
for i, cc in enumerate(NE):
    add(f"style_{n:03d}", f"Garis Neon {i + 1:02d}", "STILISASI", [L('style', 4, a=(spread(4, 14, i, 10), 0, 0, 0), c1=cc)]); n += 1
for i in range(8):
    add(f"style_{n:03d}", f"Emboss {i + 1:02d}", "STILISASI", [L('style', 5, a=(spread(1.5, 8, i, 8), 0, 0, 0))]); n += 1
for i in range(12):
    add(f"style_{n:03d}", f"Solarisasi {i + 1:02d}", "STILISASI", [L('style', 6, a=(spread(0.25, 0.8, i, 12), 0, 0, 0))]); n += 1

# ---------------------------------------------------------------- BLUR (+60)
n = 31
for i in range(15): add(f"blur_{n:03d}", f"Blur Lembut {i + 1:02d}", "BLUR", [L('blur', 0, a=(spread(0.5, 4.0, i, 15), 0, 0, 0))]); n += 1
for i in range(15): add(f"blur_{n:03d}", f"Blur Arah {i + 1:02d}", "BLUR", [L('blur', 1, a=(spread(0.002, 0.03, i, 15), (i*math.pi/15) % math.pi, 0, 0))]); n += 1
for i in range(15): add(f"blur_{n:03d}", f"Blur Putar {i + 1:02d}", "BLUR", [L('blur', 2, a=(spread(0.03, 0.5, i, 15), 0, 0, 0))]); n += 1
for i in range(15): add(f"blur_{n:03d}", f"Miniatur {i + 1:02d}", "BLUR", [L('blur', 3, a=(spread(0.6, 3.0, i, 15), spread(0.05, 0.3, (i*4) % 15, 15), 0, 0))]); n += 1

# ---------------------------------------------------------------- KOMBO (+120)
ALLG = {**WARNA, **SINEMA, **POTRET}
def glt(ax=0.004, ay=0.0, az=0.0, aw=0.0, bx=0.0, by=0.0): return lambda s: L('glitch', a=(ax*s, ay*s, az*s, aw*s), b=(bx, by*s, 0, 0))
def lgt(bl=0.0, th=0.5, vg=0.0, rd=1.0, gl=0.0, gx=0.5, gy=0.5, gr=0.8, fl=0.0, fx=0.5, fy=0.5, c1=(1, 1, 1), c2=(1, 1, 1)):
    return lambda s: L('light', a=(bl*s, th, vg*s, rd), b=(gl*s, gx, gy, gr), c=(fl*s, fx, fy, 0), c1=c1, c2=c2)
def dst(mode, ax, ay=0.0, az=0.0): return lambda s: L('distort', mode, a=(ax*s, ay, az, 0))
def blr(mode, ax, ay=0.0): return lambda s: L('blur', mode, a=(ax*s, ay, 0, 0))
THEMES = [
 ("Mimpi Digital", "Ungu Senja", glt(0.006, aw=0.05)), ("Kaset Tua", "Sepia Kuno", glt(0.004, az=0.35, aw=0.08, by=1.2)),
 ("Pesta Neon", "Magenta Pop", lgt(bl=0.9, th=0.4, rd=1.2, gl=0.5, gx=0.9, gy=0.9, c1=(1, 0.4, 0.9), c2=(0.4, 0.8, 1))),
 ("Hujan Kota", "Biru Samudra", dst(6, 0.004, 40, 2)), ("Musim Gugur", "Merah Bata", lgt(vg=0.6, bl=0.4, c1=(1, 0.6, 0.2))),
 ("Kolase Retro", "Madu Senja", lgt(bl=0.5, gl=0.5, gx=0.1, gy=0.9, c2=(1, 0.5, 0.3))), ("Pagi Berkabut", "Embun Pagi", blr(0, 1.5)),
 ("Layar Rusak", "Hitam Putih", glt(0.01, 0.35, 0.5, 0.15, by=2)), ("Aurora", "Hijau Rimba", lgt(gl=0.7, gx=0.5, gy=0.95, gr=1.0, bl=0.4, c1=(0.4, 1, 0.7), c2=(0.3, 1, 0.8))),
 ("Pantai Sore", "Teal Oranye", lgt(fl=0.8, fx=0.75, fy=0.75, bl=0.3, c1=(1, 0.8, 0.5))), ("Kota Cyberpunk", "Teal Blockbuster", glt(0.009, 0.1, 0.4, 0.05)),
 ("Dunia Lain", "Magenta Pop", dst(1, 2.5)), ("Es Kutub", "Dingin Es", lgt(bl=0.8, th=0.4, c1=(0.7, 0.9, 1), vg=0.3)),
 ("Padang Emas", "Kuning Gading", lgt(gl=0.7, gx=0.9, gy=0.9, gr=1.1, bl=0.4, c1=(1, 0.9, 0.5), c2=(1, 0.8, 0.3))), ("Mimpi Lembut", "Mawar Pastel", blr(0, 1.2)),
 ("Gelombang Rasa", "Biru Samudra", dst(0, 0.006, 15, 1.5)), ("Kristal", "Abu Metalik", lgt(fl=0.9, fx=0.3, fy=0.7, bl=0.5, c1=(0.7, 0.9, 1))),
 ("Retro Arcade", "Vivid Cerah", glt(0.004, az=0.6, bx=80)), ("Film Kenangan", "Film Emas", lgt(vg=0.7, bl=0.3, c1=(1, 0.85, 0.6))),
 ("Panas Terik", "Merah Bata", dst(0, 0.004, 25, 3)), ("Hutan Misteri", "Horor Pucat", lgt(vg=0.8, bl=0.2)),
 ("Gerak Cepat", "Kontras Tegas", blr(1, 0.012, 0.0)), ("Roda Waktu", "Sepia Kuno", blr(2, 0.15)),
 ("Layar Plasma", "Ungu Senja", dst(6, 0.008, 60, 4)), ("Matahari Terbit", "Golden Hour", lgt(gl=0.9, gx=0.5, gy=0.1, gr=1.0, bl=0.4, c2=(1, 0.7, 0.3))),
 ("Malam Biru", "Film Biru", lgt(bl=0.9, th=0.4, c1=(0.4, 0.6, 1), vg=0.4)), ("Kota Tua", "Western Debu", glt(0.002, 0.05, 0.1, 0.12)),
 ("Taman Pastel", "Pastel Wajah", lgt(bl=0.6, th=0.45, rd=1.4, c1=(1, 0.8, 0.9))), ("Lensa Rusak", "Matte Redup", dst(2, 0.35)),
 ("Pelangi Digital", "Vivid Cerah", glt(0.012, 0.3, aw=0.04)),
]
LEVELS = [("Ringan", 0.55), ("Sedang", 0.8), ("Kuat", 1.0), ("Ekstrem", 1.25)]
n = 21
for tn, gname, fn in THEMES:
    for lv, s in LEVELS:
        g = vary(ALLG[gname], ("", min(s, 1.1), 0, 1, 1, 0, 0))
        add(f"combo_{n:03d}", f"{tn} {lv}", "KOMBO", [grade_layer(g), fn(s)]); n += 1

# ---------------------------------------------------------------- gabung + validasi + thumbnail
data = json.load(open(ASSET)); old = [p for p in data['presets'] if not p['id'].split('_')[0] in ('cine', 'portrait', 'neon')]
old = old[:500]
ids = {p['id'] for p in old}
names = {p['name'].lower() for p in old}
for p in new:
    assert p['id'] not in ids, p['id']; ids.add(p['id'])
    base = p['name']; k = 2
    while p['name'].lower() in names: p['name'] = f"{base} {k}"; k += 1
    names.add(p['name'].lower())
    for ly in p['layers']:
        assert len(ly['a']) == len(ly['b']) == len(ly['c']) == 4 and len(ly['c1']) == len(ly['c2']) == 3, p['id']
        assert all(math.isfinite(x) for k_ in ('a', 'b', 'c', 'c1', 'c2') for x in ly[k_]), p['id']
allp = old + new
json.dump({"version": 2, "count": len(allp), "presets": allp}, open(ASSET, 'w'), ensure_ascii=False, separators=(',', ':'))
print("preset total", len(allp), "baru", len(new))

base = np.array(Image.open(os.path.join(DRAW, 'fx_original.png')).convert('RGB'))
for i, p in enumerate(allp):
    img = render_thumb(base, p['layers'], out=192, ss=2, time=0.6)
    Image.fromarray(img).save(os.path.join(DRAW, f"fxp_{p['id']}.jpg"), quality=82, optimize=True)
    if i % 200 == 0: print(i, flush=True)
print("thumbnail selesai")

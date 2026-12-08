"""Definisi 'look' warna (arketipe + varian) yang dipakai gen_presets.py dan gen_luts.py.
Parameter mengikuti shader grade: a=[exposure, contrast, saturation, warmth], b=[tint, fade, vignette, grain],
c=[splitTone, desat], c1=warna bayangan, c2=warna highlight."""
N = dict(exp=0.0, con=1.0, sat=1.0, warm=0.0, tint=0.0, fade=0.0, vig=0.0, grain=0.0, split=0.0, desat=0.0,
         c1=(0.0, 0.0, 0.0), c2=(0.0, 0.0, 0.0))

def A(**k):
    d = dict(N); d.update(k); return d

# --- WARNA (20) ---
WARNA = {
 "Teal Oranye":   A(con=1.12, sat=1.10, warm=0.10, split=0.9, c1=(-0.08, 0.0, 0.08), c2=(0.10, 0.04, -0.08)),
 "Madu Senja":    A(exp=0.05, sat=1.10, warm=0.50, fade=0.04, vig=0.15, split=0.5, c2=(0.10, 0.05, -0.06)),
 "Embun Pagi":    A(exp=0.12, con=0.95, sat=0.85, warm=-0.25, fade=0.08, split=0.4, c1=(-0.02, 0.02, 0.05)),
 "Hijau Rimba":   A(sat=1.15, tint=-0.50, con=1.05, split=0.5, c1=(-0.03, 0.04, -0.02), c2=(0.02, 0.06, -0.04)),
 "Magenta Pop":   A(sat=1.30, tint=0.60, con=1.10),
 "Kopi Susu":     A(sat=0.70, warm=0.35, fade=0.10, con=1.05, split=0.5, c2=(0.08, 0.05, 0.0)),
 "Biru Samudra":  A(sat=1.10, warm=-0.60, con=1.08, split=0.6, c1=(-0.05, 0.0, 0.08), c2=(0.0, 0.04, 0.06)),
 "Kuning Gading": A(exp=0.15, sat=0.90, warm=0.60, fade=0.12),
 "Mawar Pastel":  A(exp=0.15, sat=0.80, con=0.92, fade=0.12, tint=0.25, split=0.5, c2=(0.08, 0.0, 0.04)),
 "Ungu Senja":    A(con=1.10, warm=-0.15, tint=0.50, vig=0.20, split=0.7, c1=(0.04, -0.02, 0.08), c2=(0.08, 0.0, 0.06)),
 "Hitam Putih":   A(sat=0.0, con=1.20, vig=0.20, grain=0.03),
 "Monokrom Lembut": A(sat=0.0, con=0.95, fade=0.10, exp=0.05),
 "Sepia Kuno":    A(sat=0.15, fade=0.12, vig=0.30, grain=0.05, split=1.0, c1=(0.04, 0.02, 0.0), c2=(0.14, 0.08, 0.0)),
 "Kontras Tegas": A(con=1.45, sat=1.15, exp=-0.05),
 "Matte Redup":   A(con=0.85, fade=0.22, sat=0.85, exp=-0.05, vig=0.10),
 "Vivid Cerah":   A(sat=1.55, con=1.10, exp=0.10),
 "Dingin Es":     A(exp=0.10, con=1.05, sat=0.75, warm=-0.50, c1=(-0.02, 0.0, 0.05)),
 "Merah Bata":    A(con=1.15, sat=1.20, warm=0.30, tint=0.15, split=0.6, c2=(0.10, 0.0, -0.04)),
 "Lemon Segar":   A(exp=0.12, sat=1.25, warm=0.35, tint=-0.25),
 "Abu Metalik":   A(con=1.20, sat=0.35, warm=-0.20, split=0.5, c1=(-0.03, 0.0, 0.03)),
}
# --- SINEMA (12) ---
SINEMA = {
 "Film Emas":      A(con=1.10, sat=0.95, warm=0.45, fade=0.10, grain=0.06, vig=0.25, split=0.6, c2=(0.12, 0.07, -0.05)),
 "Film Hijau":     A(con=1.10, sat=0.90, tint=-0.40, fade=0.08, grain=0.06, vig=0.25, split=0.5, c1=(-0.04, 0.03, -0.02)),
 "Film Biru":      A(con=1.12, sat=0.95, warm=-0.45, fade=0.08, grain=0.05, vig=0.25, split=0.6, c1=(-0.04, 0.0, 0.08)),
 "Teal Blockbuster": A(con=1.25, sat=1.15, warm=0.05, vig=0.30, split=1.0, c1=(-0.10, 0.0, 0.09), c2=(0.12, 0.04, -0.10)),
 "Noir Perak":     A(sat=0.0, con=1.40, vig=0.45, grain=0.08, exp=-0.05),
 "Western Debu":   A(sat=0.55, warm=0.55, con=1.15, fade=0.12, vig=0.35, grain=0.07, split=0.7, c2=(0.12, 0.07, -0.04)),
 "Sci-Fi Dingin":  A(sat=0.65, warm=-0.55, con=1.25, vig=0.30, split=0.8, c1=(-0.05, 0.0, 0.07), c2=(-0.02, 0.05, 0.08)),
 "Horor Pucat":    A(sat=0.45, tint=-0.35, con=1.20, exp=-0.15, vig=0.55, grain=0.08, fade=0.10),
 "Drama Hangat":   A(sat=1.05, warm=0.35, con=1.15, vig=0.30, fade=0.06, split=0.5, c2=(0.09, 0.04, -0.04)),
 "Romansa Pink":   A(exp=0.10, sat=0.95, tint=0.35, warm=0.15, fade=0.12, con=0.95, vig=0.15, split=0.5, c2=(0.09, 0.0, 0.04)),
 "Thriller Kelabu": A(sat=0.50, con=1.30, warm=-0.25, vig=0.40, grain=0.05, exp=-0.10),
 "Epik Emas":      A(sat=1.10, warm=0.55, con=1.25, vig=0.30, split=0.8, c1=(-0.04, 0.0, 0.05), c2=(0.14, 0.08, -0.06)),
}
# --- POTRET (10) ---
POTRET = {
 "Kulit Cerah":    A(exp=0.20, sat=0.92, warm=0.10, fade=0.05, con=0.95),
 "Kulit Hangat":   A(exp=0.10, sat=1.0, warm=0.35, con=1.0, fade=0.04, split=0.3, c2=(0.06, 0.03, 0.0)),
 "Kulit Matte":    A(exp=0.05, sat=0.85, fade=0.15, con=0.95, warm=0.12),
 "Studio Lembut":  A(exp=0.12, con=0.90, sat=0.95, fade=0.06, vig=0.08),
 "Golden Hour":    A(exp=0.10, sat=1.10, warm=0.60, vig=0.18, split=0.5, c2=(0.10, 0.05, -0.05)),
 "Pastel Wajah":   A(exp=0.18, sat=0.80, con=0.90, fade=0.14, tint=0.20, warm=0.10),
 "Potret Dingin":  A(exp=0.08, sat=0.90, warm=-0.30, con=1.05, split=0.3, c1=(-0.02, 0.0, 0.04)),
 "Glow Natural":   A(exp=0.15, sat=1.05, fade=0.06, con=0.98, warm=0.12),
 "Potret Retro":   A(sat=0.85, warm=0.35, fade=0.12, grain=0.05, vig=0.20, con=1.05, split=0.4, c2=(0.07, 0.04, -0.02)),
 "Segar Alami":    A(exp=0.10, sat=1.12, warm=0.05, con=1.02),
}
# variant: (akhiran, kekuatan, exp_offset, con_mul, sat_mul, vig_add, grain_add)
VARIANTS = [
 ("Tipis", 0.45, 0.0, 1.0, 1.0, 0.0, 0.0), ("Lembut", 0.65, 0.0, 1.0, 1.0, 0.0, 0.0),
 ("Halus", 0.80, 0.0, 1.0, 1.0, 0.0, 0.0), ("Standar", 1.00, 0.0, 1.0, 1.0, 0.0, 0.0),
 ("Pekat", 1.30, 0.0, 1.0, 1.05, 0.0, 0.0), ("Terang", 0.90, 0.20, 1.0, 1.0, 0.0, 0.0),
 ("Gelap", 0.90, -0.20, 1.0, 1.0, 0.0, 0.0), ("Cerah", 0.90, 0.10, 1.0, 1.15, 0.0, 0.0),
 ("Redup", 0.90, -0.10, 1.0, 0.85, 0.0, 0.0), ("Dramatis", 1.15, -0.10, 1.15, 1.0, 0.25, 0.02),
]
def clampv(x, lo, hi): return max(lo, min(hi, x))

def vary(arch, var):
    """Kembalikan dict parameter grade untuk satu varian dari arketipe."""
    _, s, eo, cm, sm, va, ga = var
    P = {}
    for k in ('exp', 'con', 'sat', 'warm', 'tint', 'fade', 'vig', 'grain', 'split', 'desat'):
        P[k] = N[k] + (arch[k] - N[k])*s
    for k in ('c1', 'c2'):
        P[k] = tuple(arch[k][i]*s for i in range(3))
    P['exp'] += eo; P['con'] *= cm; P['sat'] = P['sat']*sm if P['sat'] > 0.05 else P['sat']
    P['vig'] += va; P['grain'] += ga
    P['con'] = clampv(P['con'], 0.6, 1.8); P['sat'] = clampv(P['sat'], 0.0, 2.0)
    P['exp'] = clampv(P['exp'], -0.6, 0.6); P['fade'] = clampv(P['fade'], 0.0, 0.4)
    P['vig'] = clampv(P['vig'], 0.0, 0.9); P['grain'] = clampv(P['grain'], 0.0, 0.15)
    P['split'] = clampv(P['split'], 0.0, 1.2)
    return P

def grade_layer(P):
    r = lambda t: [round(float(x), 4) for x in t]
    return {"f": "grade", "m": 0.0, "a": r((P['exp'], P['con'], P['sat'], P['warm'])),
            "b": r((P['tint'], P['fade'], P['vig'], P['grain'])), "c": r((P['split'], P['desat'], 0, 0)),
            "c1": r(P['c1']), "c2": r(P['c2'])}

def grade_color(rgb, P):
    """Terapkan grade (tanpa vignette/grain) ke array (...,3) float 0..1. Dipakai untuk membuat LUT."""
    import numpy as np
    r = rgb.astype(np.float32).copy()
    r = r*(2.0**P['exp'])
    r[..., 0] *= 1.0 + 0.25*P['warm']; r[..., 2] *= 1.0 - 0.25*P['warm']
    r[..., 1] *= 1.0 - 0.20*P['tint']; r[..., 0] *= 1.0 + 0.08*P['tint']; r[..., 2] *= 1.0 + 0.08*P['tint']
    lum = lambda c: (c[..., 0]*0.299 + c[..., 1]*0.587 + c[..., 2]*0.114)[..., None]
    l = lum(r); r = l*(1 - P['sat']) + r*P['sat']
    r = (r - 0.5)*P['con'] + 0.5
    l = lum(r); c1 = np.array(P['c1'], np.float32); c2 = np.array(P['c2'], np.float32)
    r = r + (c1*(1 - l) + c2*l)*P['split']
    r = r*(1 - P['desat']) + lum(r)*P['desat']
    r = r*(1.0 - P['fade']) + P['fade']*0.45
    return np.clip(r, 0, 1)

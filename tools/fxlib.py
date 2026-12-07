"""Port numpy dari 6 shader 'family' (assets/shaders/family/*.frag) untuk membuat thumbnail
preset di luar perangkat. Semua koordinat memakai konvensi shader: uv dengan v ke ATAS.
Dipakai oleh gen_presets.py dan gen_luts.py. Hanya untuk pembuatan aset, tidak ikut ke APK."""
import numpy as np
import cv2

def luma(c): return c[..., 0]*0.299 + c[..., 1]*0.587 + c[..., 2]*0.114
def fract(x): return x - np.floor(x)
def hash2(x, y): return fract(np.sin(x*12.9898 + y*78.233)*43758.5453)
def smoothstep(a, b, x):
    t = np.clip((x-a)/(b-a), 0.0, 1.0); return t*t*(3-2*t)
def mix(a, b, t): return a*(1-t) + b*t

class Img:
    """Tekstur sumber: array HxWx3 float 0..1, baris 0 = atas. sample(u,v) bilinear + clamp (cv2.remap)."""
    def __init__(self, arr): self.a = np.ascontiguousarray(arr.astype(np.float32)); self.h, self.w = arr.shape[:2]
    def __call__(self, u, v):
        x = (u*self.w - 0.5).astype(np.float32); y = ((1.0 - v)*self.h - 0.5).astype(np.float32)
        return cv2.remap(self.a, x, y, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)

def grid(w, h):
    j, i = np.mgrid[0:h, 0:w]
    u = (i + 0.5)/w; v = 1.0 - (j + 0.5)/h
    return u.astype(np.float32), v.astype(np.float32)

def run_layer(T, layer, inten, w, h, time=0.0):
    f = layer['f']; m = layer['m']
    A = layer['a']; B = layer['b']; C = layer['c']; C1 = np.array(layer['c1'], np.float32); C2 = np.array(layer['c2'], np.float32)
    u, v = grid(w, h); c = T(u, v); r = c.copy()
    px = np.array([1.0/w, 1.0/h], np.float32)
    if f == 'grade':
        r = r*(2.0**A[0])
        r[..., 0] *= 1.0 + 0.25*A[3]; r[..., 2] *= 1.0 - 0.25*A[3]
        r[..., 1] *= 1.0 - 0.20*B[0]; r[..., 0] *= 1.0 + 0.08*B[0]; r[..., 2] *= 1.0 + 0.08*B[0]
        l = luma(r)[..., None]; r = mix(l, r, A[2])
        r = (r - 0.5)*A[1] + 0.5
        l = luma(r)[..., None]; r = r + mix(C1, C2, l)*C[0]
        r = mix(r, luma(r)[..., None], C[1])
        r = r*(1.0 - B[1]) + B[1]*0.45
        d = np.sqrt((u-0.5)**2 + (v-0.5)**2)
        r = r*np.maximum(1.0 - B[2]*np.power(d*1.3, 2.2), 0.0)[..., None]
        r = r + (hash2(u*w + time, v*h + time) - 0.5)[..., None]*B[3]
    elif f == 'glitch':
        uu = u.copy(); vv = v.copy()
        if B[0] > 0.5:
            gx, gy = B[0], B[0]*h/w
            uu = (np.floor(uu*gx) + 0.5)/gx; vv = (np.floor(vv*gy) + 0.5)/gy
        t = np.floor(time*8.0)
        bx = np.floor(u*1.0) + t; by = np.floor(v*14.0) + t
        hh = hash2(bx, by); h2 = hash2(bx + 7.0, by + 7.0)
        on = (hh >= 1.0 - A[1]).astype(np.float32)
        uu = uu + on*(h2 - 0.5)*0.15
        uu = uu + np.sin(v*80.0 + time*20.0)*0.003*B[1]*(hash2(np.floor(time*10.0), np.floor(v*30.0)) >= 0.9)
        o = A[0] + 0.01*on
        r = np.stack([T(uu + o, vv)[..., 0], T(uu, vv)[..., 1], T(uu - o, vv)[..., 2]], -1)
        r = r*(1.0 - A[2]*(0.5 - 0.5*np.sin(v*h*3.14159)))[..., None]
        r = r + (hash2(u*w + time, v*h + time) - 0.5)[..., None]*A[3]
    elif f == 'distort':
        px_, py_ = u - 0.5, v - 0.5
        if m < 0.5:
            r = T(u + np.sin(v*A[1] + time*A[2])*A[0], v + np.cos(u*A[1] + time*A[2])*A[0])
        elif m < 1.5:
            d = np.sqrt(px_**2 + py_**2); a = (0.5 - d)*A[0]*(d <= 0.5); s = np.sin(a); co = np.cos(a)
            r = T(co*px_ + s*py_ + 0.5, -s*px_ + co*py_ + 0.5)
        elif m < 2.5:
            qx, qy = px_*2.0, py_*2.0; d = np.sqrt(qx**2 + qy**2); k = (1.0 - A[0] + A[0]*d*d)*0.5
            r = T(qx*k + 0.5, qy*k + 0.5)
        elif m < 3.5:
            ux, uy = u.copy(), v.copy()
            if A[3] < 0.5: ux = np.where(ux > 0.5, 1.0 - ux, ux)
            elif A[3] < 1.5: uy = np.where(uy > 0.5, 1.0 - uy, uy)
            else: ux = np.where(ux > 0.5, 1.0 - ux, ux); uy = np.where(uy > 0.5, 1.0 - uy, uy)
            r = T(ux, uy)
        elif m < 4.5:
            a = np.arctan2(py_, px_); d = np.sqrt(px_**2 + py_**2); seg = 6.2831853/A[1]
            a = np.abs(np.mod(a, seg) - seg*0.5); r = T(0.5 + d*np.cos(a), 0.5 + d*np.sin(a))
        elif m < 5.5:
            s = 0
            for i in range(12):
                k = i/12.0; s = s + T(px_*(1.0 - A[0]*k) + 0.5, py_*(1.0 - A[0]*k) + 0.5)
            r = s/12.0
        else:
            d = np.sqrt(px_**2 + py_**2); n = np.sqrt((px_+1e-5)**2 + (py_+1e-5)**2)
            k = np.sin(d*A[1] - time*A[2])*A[0]
            r = T(u + (px_+1e-5)/n*k, v + (py_+1e-5)/n*k)
    elif f == 'light':
        s = 0
        for i in range(8):
            an = i*0.785398; dx, dy = np.cos(an), np.sin(an)
            s = s + T(u + dx*0.012*A[3], v + dy*0.012*A[3]) + T(u + dx*0.03*A[3], v + dy*0.03*A[3])
        s = s/16.0
        r = c + np.maximum(s - A[1], 0.0)*A[0]*C1
        g = 1.0 - smoothstep(0.0, max(B[3], 1e-4), np.sqrt((u-B[1])**2 + (v-B[2])**2))
        r = r + g[..., None]*C2*B[0]
        dd = np.sqrt((u-C[1])**2 + (v-C[2])**2)
        f_ = (np.array([1.0, 0.9, 0.7], np.float32)*0.5)[None, None, :]/(1.0 + dd*dd*60.0)[..., None]
        Px = C[1]*(1-1.6) + 0.5*1.6; Py = C[2]*(1-1.6) + 0.5*1.6
        ring = 1.0 - smoothstep(0.0, 0.1, np.abs(np.sqrt((u-Px)**2 + (v-Py)**2) - 0.05))
        r = r + (f_ + np.array([0.3, 0.6, 1.0], np.float32)*ring[..., None]*0.5)*C[0]
        d = np.sqrt((u-0.5)**2 + (v-0.5)**2)
        r = r*np.maximum(1.0 - A[2]*np.power(d*1.3, 2.2), 0.0)[..., None]
    elif f == 'style':
        def edge(k):
            ex, ey = k/w, k/h
            gx = luma(T(u + ex, v)) - luma(T(u - ex, v)); gy = luma(T(u, v + ey)) - luma(T(u, v - ey))
            return np.sqrt(gx*gx + gy*gy)
        if m < 0.5: r = np.floor(c*A[0] + 0.5)/A[0]
        elif m < 1.5: r = mix(C1, C2, luma(c)[..., None])
        elif m < 2.5:
            gx, gy = u*A[0], v*A[0]*h/w; fx, fy = fract(gx) - 0.5, fract(gy) - 0.5
            rad = np.sqrt(luma(c))*0.6; mm = 1.0 - smoothstep(rad - 0.1, rad, np.sqrt(fx*fx + fy*fy))
            r = mix(C1, c*1.1, mm[..., None])
        elif m < 3.5:
            e = 1.0 - np.clip(edge(1.0)*A[0], 0, 1); r = mix(C2, C1, e[..., None])
        elif m < 4.5:
            e = np.clip(edge(1.0)*A[0], 0, 1)[..., None]; r = np.array([0.02, 0.02, 0.08], np.float32) + e*C1 + c*0.15
        elif m < 5.5:
            ex, ey = 1.5/w, 1.5/h
            val = 0.5 + (luma(T(u + ex, v + ey)) - luma(T(u - ex, v - ey)))*A[0]
            r = np.stack([val]*3, -1)
        elif m < 6.5:
            r = np.where(c >= A[0], 1.0 - c, c)
        else:
            l = luma(c); w = max(A[1], 0.01)
            mk = 1.0 - smoothstep(A[0] - w, A[0] + w, l)
            if A[3] >= 0.5: mk = 1.0 - mk
            bg = np.array(B[:3], np.float32)*(1 - v)[..., None] + C2*v[..., None]
            bg = mix(bg, c*(0.6 + 0.8*l)[..., None], float(np.clip(A[2], 0, 1)))
            r = mix(bg, C1, mk[..., None])
    elif f == 'blur':
        if m < 0.5:
            s = 0; ww = 0
            for x in range(-3, 4):
                for y in range(-3, 4):
                    k = np.exp(-(x*x + y*y)/6.0); s = s + T(u + x*px[0]*A[0], v + y*px[1]*A[0])*k; ww += k
            r = s/ww
        elif m < 1.5:
            dx, dy = np.cos(A[1]), np.sin(A[1]); s = 0
            for i in range(-6, 7): s = s + T(u + dx*i*A[0], v + dy*i*A[0])
            r = s/13.0
        elif m < 2.5:
            s = 0; px_, py_ = u - 0.5, v - 0.5
            for i in range(12):
                an = (i/11.0 - 0.5)*A[0]; ca, sa = np.cos(an), np.sin(an)
                s = s + T(ca*px_ - sa*py_ + 0.5, sa*px_ + ca*py_ + 0.5)
            r = s/12.0
        else:
            mm = smoothstep(A[1], A[1] + 0.25, np.abs(v - 0.5)); s = 0
            for i in range(-4, 5): s = s + T(u, v + i*0.006*mm*A[0])
            s = s/9.0; r = mix(c, s, mm[..., None]); r = mix(luma(r)[..., None], r, 1.1)
    return np.clip(mix(c, np.clip(r, 0, 1), inten), 0, 1)

def render_preset(base, layers, size=192, inten=1.0, time=0.0):
    """base: array HxWx3 uint8/float. Mengembalikan uint8 size x size x 3."""
    cur = base.astype(np.float32)
    if cur.max() > 1.5: cur = cur/255.0
    for ly in layers:
        ly = {k: (np.array(v, np.float32) if k in ('a','b','c') else v) for k, v in ly.items()}
        ly['m'] = float(ly['m'])
        cur = run_layer(Img(cur), ly, inten, size, size, time)
    return (np.clip(cur, 0, 1)*255 + 0.5).astype(np.uint8)


def render_thumb(base_big, layers, out=192, ss=2, inten=1.0, time=0.0):
    """Render pada resolusi ss kali lebih besar lalu kecilkan (mendekati hasil resolusi tinggi di aplikasi)."""
    n = out*ss
    b = cv2.resize(base_big, (n, n), interpolation=cv2.INTER_AREA if base_big.shape[0] > n else cv2.INTER_CUBIC)
    img = render_preset(b, layers, size=n, inten=inten, time=time)
    return cv2.resize(img, (out, out), interpolation=cv2.INTER_AREA)

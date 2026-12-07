attribute vec4 aPos;
attribute vec2 aUv;
uniform vec2 uRes;      // ukuran target (piksel)
uniform vec2 uCenter;   // pusat stiker, NDC (-1..1), y ke atas
uniform vec2 uHalfPx;   // setengah lebar/tinggi stiker (piksel)
uniform float uRot;     // radian, berlawanan jarum jam
varying vec2 vUv;
void main(){
  vec2 p = aPos.xy * uHalfPx;
  float c = cos(uRot); float s = sin(uRot);
  p = vec2(c * p.x - s * p.y, s * p.x + c * p.y);
  gl_Position = vec4(uCenter + p / (uRes * 0.5), 0.0, 1.0);
  vUv = vec2(aUv.x, 1.0 - aUv.y);   // PNG tidak di-flip, gambar utama di-flip
}

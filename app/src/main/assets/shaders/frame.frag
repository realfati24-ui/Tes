#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uAux;       // bingkai 512x512 RGBA (premultiplied), irisan 9 bagian
uniform vec2 uRes;
uniform float uSlice;         // lebar tepi bingkai pada tekstur (0..0.5), mis. 0.18
uniform float uIntensity;
float mp(float t, float ext, float s){
  if (t < ext) return t / ext * s;
  if (t > 1.0 - ext) return 1.0 - (1.0 - t) / ext * s;
  return s + (t - ext) / max(1.0 - 2.0 * ext, 0.0001) * (1.0 - 2.0 * s);
}
void main(){
  float band = uSlice * min(uRes.x, uRes.y);              // tebal tepi di layar (piksel)
  vec2 ext = min(vec2(band) / uRes, vec2(0.49));
  vec2 t = vec2(mp(vUv.x, ext.x, uSlice), mp(vUv.y, ext.y, uSlice));
  gl_FragColor = texture2D(uAux, vec2(t.x, 1.0 - t.y)) * uIntensity;
}

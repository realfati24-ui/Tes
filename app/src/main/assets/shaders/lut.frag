#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTex;
uniform sampler2D uAux;   // strip LUT 289x17 (baris = G, kolom = B*17 + R)
uniform float uIntensity;
const float N = 17.0;
vec3 lut(vec3 c){
  c = clamp(c, 0.0, 1.0);
  float b = c.b * (N - 1.0);
  float s0 = floor(b);
  float s1 = min(s0 + 1.0, N - 1.0);
  float f = b - s0;
  float y = (c.g * (N - 1.0) + 0.5) / N;
  float x = c.r * (N - 1.0) + 0.5;
  vec3 a = texture2D(uAux, vec2((s0 * N + x) / (N * N), y)).rgb;
  vec3 d = texture2D(uAux, vec2((s1 * N + x) / (N * N), y)).rgb;
  return mix(a, d, f);
}
void main(){
  vec3 c = texture2D(uTex, vUv).rgb;
  gl_FragColor = vec4(mix(c, lut(c), uIntensity), 1.0);
}

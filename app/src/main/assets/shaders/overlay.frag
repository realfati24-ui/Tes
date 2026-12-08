#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTex;
uniform sampler2D uAux;   // overlay: latar hitam = transparan, blend Screen
uniform float uIntensity;
void main(){
  vec3 c = texture2D(uTex, vUv).rgb;
  vec3 o = texture2D(uAux, vec2(vUv.x, 1.0 - vUv.y)).rgb;   // gambar utama sudah di-flip, overlay tidak
  vec3 r = 1.0 - (1.0 - c) * (1.0 - o);
  gl_FragColor = vec4(mix(c, r, uIntensity), 1.0);
}

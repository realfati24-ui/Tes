precision mediump float;
varying vec2 vUv;
uniform sampler2D uAux;       // stiker/bingkai, alpha ter-premultiply
uniform float uIntensity;     // transparansi 0..1
void main(){ gl_FragColor = texture2D(uAux, vUv) * uIntensity; }

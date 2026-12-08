#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTex;
uniform float uTime;
uniform float uIntensity;
uniform vec2 uRes;
float luma(vec3 c){return dot(c,vec3(0.299,0.587,0.114));}
float hash(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}
vec2 rot(vec2 v,float a){return vec2(cos(a)*v.x-sin(a)*v.y,sin(a)*v.x+cos(a)*v.y);}
#define T(p) texture2D(uTex,(p)).rgb
void main(){
  vec2 uv=vUv;
  vec3 c=T(uv);
  vec3 r=c;
  vec2 px=1.0/uRes; float gx=luma(T(uv+vec2(px.x,0.0)))-luma(T(uv-vec2(px.x,0.0))); float gy=luma(T(uv+vec2(0.0,px.y)))-luma(T(uv-vec2(0.0,px.y))); float e=clamp(length(vec2(gx,gy))*5.0,0.0,1.0); r=vec3(0.02,0.02,0.08)+e*vec3(0.1,0.9,1.0)+c*0.15;
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

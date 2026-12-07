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
  float t=floor(uTime*8.0); vec2 b=floor(uv*vec2(1.0,14.0))+t; float h=hash(b); float h2=hash(b+7.0); vec2 u2=vec2(uv.x+(h>0.8?(h2-0.5)*0.15:0.0),uv.y); float o=0.01*step(0.8,h); r=vec3(T(u2+vec2(o,0.0)).r,T(u2).g,T(u2-vec2(o,0.0)).b);
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

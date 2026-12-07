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
uniform float uMode;
uniform vec4 uA;
uniform vec4 uB;
uniform vec4 uC;
uniform vec3 uCol1;
uniform vec3 uCol2;
float luma(vec3 c){return dot(c,vec3(0.299,0.587,0.114));}
float hash(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}
vec2 rot(vec2 v,float a){return vec2(cos(a)*v.x-sin(a)*v.y,sin(a)*v.x+cos(a)*v.y);}
#define T(p) texture2D(uTex,(p)).rgb
void main(){
  vec2 uv=vUv;
  vec3 c=T(uv);
  vec3 r=c;
  r*=exp2(uA.x);
  r.r*=1.0+0.25*uA.w; r.b*=1.0-0.25*uA.w;
  r.g*=1.0-0.20*uB.x; r.r*=1.0+0.08*uB.x; r.b*=1.0+0.08*uB.x;
  float l=luma(r);
  r=mix(vec3(l),r,uA.z);
  r=(r-0.5)*uA.y+0.5;
  l=luma(r);
  r+=mix(uCol1,uCol2,l)*uC.x;
  r=mix(r,vec3(luma(r)),uC.y);
  r=r*(1.0-uB.y)+uB.y*0.45;
  r*=max(1.0-uB.z*pow(length(uv-0.5)*1.3,2.2),0.0);
  r+=(hash(uv*uRes+uTime)-0.5)*uB.w;
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

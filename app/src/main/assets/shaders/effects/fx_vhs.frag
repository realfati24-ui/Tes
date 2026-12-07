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
  float j=sin(uv.y*80.0+uTime*20.0)*0.003*step(0.9,hash(vec2(floor(uTime*10.0),floor(uv.y*30.0)))); vec2 u2=uv+vec2(j+0.004,0.0); r=vec3(T(u2+vec2(0.006,0.0)).r,T(u2).g,T(u2-vec2(0.006,0.0)).b); r*=0.85+0.15*sin(uv.y*uRes.y*1.5); r+=(hash(uv*uRes+uTime)-0.5)*0.08;
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

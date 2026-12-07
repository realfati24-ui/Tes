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
  vec2 u=uv;
  if(uB.x>0.5){ vec2 g=vec2(uB.x,uB.x*uRes.y/uRes.x); u=(floor(u*g)+0.5)/g; }
  float t=floor(uTime*8.0);
  vec2 b=floor(uv*vec2(1.0,14.0))+t;
  float h=hash(b); float h2=hash(b+7.0);
  float on=step(1.0-uA.y,h);
  u.x+=on*(h2-0.5)*0.15;
  u.x+=sin(uv.y*80.0+uTime*20.0)*0.003*uB.y*step(0.9,hash(vec2(floor(uTime*10.0),floor(uv.y*30.0))));
  float o=uA.x+0.01*on;
  r=vec3(T(u+vec2(o,0.0)).r,T(u).g,T(u-vec2(o,0.0)).b);
  r*=1.0-uA.z*(0.5-0.5*sin(uv.y*uRes.y*3.14159));
  r+=(hash(uv*uRes+uTime)-0.5)*uA.w;
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

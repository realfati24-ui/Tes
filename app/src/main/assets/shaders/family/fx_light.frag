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
  vec3 s=vec3(0.0);
  for(int i=0;i<8;i++){ float an=float(i)*0.785398; vec2 d=vec2(cos(an),sin(an)); s+=T(uv+d*0.012*uA.w); s+=T(uv+d*0.03*uA.w); }
  s/=16.0;
  r=c+max(s-uA.y,0.0)*uA.x*uCol1;
  float g=1.0-smoothstep(0.0,max(uB.w,0.0001),distance(uv,uB.yz));
  r+=g*uCol2*uB.x;
  float dd=distance(uv,uC.yz);
  vec3 f=vec3(1.0,0.9,0.7)*0.5/(1.0+dd*dd*60.0);
  vec2 P=mix(uC.yz,vec2(0.5),1.6);
  float ring=1.0-smoothstep(0.0,0.1,abs(distance(uv,P)-0.05));
  r+=(f+vec3(0.3,0.6,1.0)*ring*0.5)*uC.x;
  r*=max(1.0-uA.z*pow(length(uv-0.5)*1.3,2.2),0.0);
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

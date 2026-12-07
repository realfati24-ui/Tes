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
  vec2 p=uv-0.5;
  if(uMode<0.5){
    vec2 px=1.0/uRes; vec3 s=vec3(0.0); float w=0.0;
    for(int x=-3;x<=3;x++){ for(int y=-3;y<=3;y++){ float k=exp(-float(x*x+y*y)/6.0); s+=T(uv+vec2(float(x),float(y))*px*uA.x)*k; w+=k; } }
    r=s/w;
  } else if(uMode<1.5){
    vec2 dir=vec2(cos(uA.y),sin(uA.y)); vec3 s=vec3(0.0);
    for(int i=-6;i<=6;i++){ s+=T(uv+dir*float(i)*uA.x); }
    r=s/13.0;
  } else if(uMode<2.5){
    vec3 s=vec3(0.0);
    for(int i=0;i<12;i++){ float an=(float(i)/11.0-0.5)*uA.x; s+=T(rot(p,an)+0.5); }
    r=s/12.0;
  } else {
    float m=smoothstep(uA.y,uA.y+0.25,abs(uv.y-0.5)); vec3 s=vec3(0.0);
    for(int i=-4;i<=4;i++){ s+=T(uv+vec2(0.0,float(i)*0.006*m*uA.x)); }
    s/=9.0; r=mix(c,s,m); r=mix(vec3(luma(r)),r,1.1);
  }
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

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
    r=T(uv+vec2(sin(uv.y*uA.y+uTime*uA.z)*uA.x,cos(uv.x*uA.y+uTime*uA.z)*uA.x));
  } else if(uMode<1.5){
    float d=length(p); float a=(0.5-d)*uA.x*step(d,0.5); float s=sin(a); float co=cos(a);
    r=T(vec2(co*p.x+s*p.y,-s*p.x+co*p.y)+0.5);
  } else if(uMode<2.5){
    vec2 q=p*2.0; float d=length(q); r=T(q*(1.0-uA.x+uA.x*d*d)*0.5+0.5);
  } else if(uMode<3.5){
    vec2 u2=uv;
    if(uA.w<0.5){ if(u2.x>0.5) u2.x=1.0-u2.x; }
    else if(uA.w<1.5){ if(u2.y>0.5) u2.y=1.0-u2.y; }
    else { if(u2.x>0.5) u2.x=1.0-u2.x; if(u2.y>0.5) u2.y=1.0-u2.y; }
    r=T(u2);
  } else if(uMode<4.5){
    float a=atan(p.y,p.x+1e-5); float d=length(p); float seg=6.2831853/max(uA.y,1.0);
    a=abs(mod(a,seg)-seg*0.5); r=T(0.5+d*vec2(cos(a),sin(a)));
  } else if(uMode<5.5){
    vec3 s=vec3(0.0);
    for(int i=0;i<12;i++){ float k=float(i)/12.0; s+=T(p*(1.0-uA.x*k)+0.5); }
    r=s/12.0;
  } else {
    float d=length(p); r=T(uv+normalize(p+vec2(1e-5))*sin(d*uA.y-uTime*uA.z)*uA.x);
  }
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

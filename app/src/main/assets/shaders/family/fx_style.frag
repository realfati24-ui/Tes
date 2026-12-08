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
float edgeAt(vec2 uv,float k){vec2 px=k/uRes; float gx=luma(T(uv+vec2(px.x,0.0)))-luma(T(uv-vec2(px.x,0.0))); float gy=luma(T(uv+vec2(0.0,px.y)))-luma(T(uv-vec2(0.0,px.y))); return length(vec2(gx,gy));}
void main(){
  vec2 uv=vUv;
  vec3 c=T(uv);
  vec3 r=c;
  if(uMode<0.5){ r=floor(c*uA.x+0.5)/max(uA.x,1.0); }
  else if(uMode<1.5){ r=mix(uCol1,uCol2,luma(c)); }
  else if(uMode<2.5){
    vec2 g=uv*vec2(uA.x,uA.x*uRes.y/uRes.x); vec2 f=fract(g)-0.5;
    float rad=sqrt(luma(c))*0.6; float m=1.0-smoothstep(rad-0.1,rad,length(f));
    r=mix(uCol1,c*1.1,m);
  } else if(uMode<3.5){ float e=1.0-clamp(edgeAt(uv,1.0)*uA.x,0.0,1.0); r=mix(uCol2,uCol1,e); }
  else if(uMode<4.5){ float e=clamp(edgeAt(uv,1.0)*uA.x,0.0,1.0); r=vec3(0.02,0.02,0.08)+e*uCol1+c*0.15; }
  else if(uMode<5.5){ vec2 px=1.5/uRes; r=vec3(0.5+(luma(T(uv+px))-luma(T(uv-px)))*uA.x); }
  else if(uMode<6.5){ r=mix(c,1.0-c,step(vec3(uA.x),c)); }
  else {
    // SILUET: area gelap (luma < ambang A.x) jadi warna siluet Col1; latar = gradasi bawah B.xyz -> atas Col2.
    // A.y = kehalusan tepi, A.z = detail foto yang dipertahankan di latar, A.w >= 0.5 membalik (siluet area terang).
    float l=luma(c); float w=max(uA.y,0.01);
    float m=1.0-smoothstep(uA.x-w,uA.x+w,l);
    m=mix(m,1.0-m,step(0.5,uA.w));
    vec3 bg=mix(uB.xyz,uCol2,clamp(uv.y,0.0,1.0));
    bg=mix(bg,c*(0.6+0.8*l),clamp(uA.z,0.0,1.0));
    r=mix(bg,uCol1,m);
  }
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

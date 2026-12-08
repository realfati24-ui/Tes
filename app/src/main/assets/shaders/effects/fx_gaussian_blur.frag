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
  vec2 px=1.0/uRes; vec3 s=vec3(0.0); float w=0.0; for(int x=-3;x<=3;x++){for(int y=-3;y<=3;y++){float k=exp(-float(x*x+y*y)/6.0); s+=T(uv+vec2(float(x),float(y))*px*2.0)*k; w+=k;}} r=s/w;
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

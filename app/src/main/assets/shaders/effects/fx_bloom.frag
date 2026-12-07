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
  vec3 s=vec3(0.0); for(int i=0;i<8;i++){float a=float(i)*0.785398; vec2 d=vec2(cos(a),sin(a)); s+=T(uv+d*0.012); s+=T(uv+d*0.03);} s/=16.0; r=1.0-(1.0-c)*(1.0-max(s-0.35,0.0)*1.6);
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

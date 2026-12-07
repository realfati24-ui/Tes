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
  vec2 L=vec2(0.75,0.25); float d=distance(uv,L); vec3 f=vec3(1.0,0.9,0.7)*0.5/(1.0+d*d*60.0); vec2 P=mix(L,vec2(0.5),1.6); float ring=1.0-smoothstep(0.0,0.1,abs(distance(uv,P)-0.05)); r=c+f+vec3(0.3,0.6,1.0)*ring*0.5;
  gl_FragColor=vec4(mix(c,clamp(r,0.0,1.0),uIntensity),1.0);
}

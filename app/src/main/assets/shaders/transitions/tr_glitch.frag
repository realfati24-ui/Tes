#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTexA;
uniform sampler2D uTexB;
uniform float uProgress;
uniform vec2 uRes;
float luma(vec3 c){return dot(c,vec3(0.299,0.587,0.114));}
float hash(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}
vec2 rot(vec2 v,float a){return vec2(cos(a)*v.x-sin(a)*v.y,sin(a)*v.x+cos(a)*v.y);}
vec3 A(vec2 p){return texture2D(uTexA,p).rgb;}
vec3 B(vec2 p){return texture2D(uTexB,p).rgb;}
void main(){
  vec2 uv=vUv;
  float p=uProgress;
  vec3 r=vec3(0.0);
  float t=floor(p*14.0); float h=hash(vec2(floor(uv.y*24.0),t)); float amt=sin(p*3.14159); vec2 u2=uv+vec2(step(0.6,h)*(h-0.5)*0.2*amt,0.0); float m=step(hash(floor(uv*vec2(10.0,24.0))+t),p); vec3 a=vec3(A(u2+vec2(0.01*amt,0.0)).r,A(u2).g,A(u2-vec2(0.01*amt,0.0)).b); vec3 b=vec3(B(u2+vec2(0.01*amt,0.0)).r,B(u2).g,B(u2-vec2(0.01*amt,0.0)).b); r=mix(a,b,m);
  gl_FragColor=vec4(clamp(r,0.0,1.0),1.0);
}

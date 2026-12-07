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
  float d=length((uv-0.5)*vec2(uRes.x/uRes.y,1.0)); float rad=p*1.2; float m=1.0-smoothstep(rad-0.02,rad,d); r=mix(A(uv),B(uv),m);
  gl_FragColor=vec4(clamp(r,0.0,1.0),1.0);
}

layout(location=0) in vec2 aPos;
uniform mat4 uVP; uniform vec4 uLevel;   // centre x,z, cell, half width in cells
uniform sampler2D uHgt,uHgtF; uniform vec4 uHgtP; // detailed and whole-island heights; lowest, range
uniform vec4 uWinQ;
float H(ivec2 i){vec2 c=texelFetch(uHgt,i&1023,0).rg;return c.r*255./65535.+c.g*65280./65535.;}
float HF(ivec2 i){vec2 c=texelFetch(uHgtF,clamp(i,ivec2(0),ivec2(2047)),0).rg;return c.r*255./65535.+c.g*65280./65535.;}
float landY(vec2 p){vec2 d=abs(p-uWinQ.xy);float w=1.-smoothstep(uWinQ.z*.80,uWinQ.z,max(d.x,d.y)),a=0.,b=0.;
  if(w>0.){vec2 i=floor(p),f=p-i;ivec2 q=ivec2(i);a=mix(mix(H(q),H(q+ivec2(1,0)),f.x),mix(H(q+ivec2(0,1)),H(q+ivec2(1,1)),f.x),f.y);}
  if(w<1.){vec2 e=p*.25;vec2 i=floor(e),f=e-i;ivec2 q=ivec2(i);b=mix(mix(HF(q),HF(q+ivec2(1,0)),f.x),mix(HF(q+ivec2(0,1)),HF(q+ivec2(1,1)),f.x),f.y);}
  return uHgtP.x+uHgtP.y*mix(b,a,w);}
#ifdef WATER
uniform sampler2D uWL; uniform float uWMax;
float WL(ivec2 i){vec2 c=texelFetch(uWL,clamp(i,ivec2(0),ivec2(1023)),0).rg;return c.r*255./65535.+c.g*65280./65535.;}
#else
uniform sampler2D uFine; uniform vec4 uFineP; // centre x,z, fade radius, 1/size
#endif
out vec3 vP; out float vFine;
void main(){
  vec2 g=aPos; float m=max(abs(g.x),abs(g.y))/uLevel.w; float k=clamp((m-.68)/.18,0.,1.);
  vec2 odd=mod(abs(g),2.); g-=odd*sign(g)*k;
  vec2 p=uLevel.xy+g*uLevel.z; vFine=0.;
#ifdef WATER
  vec2 e=p/8.;vec2 i=floor(e),f=e-i;ivec2 q=ivec2(i);float y=uWMax*mix(mix(WL(q),WL(q+ivec2(1,0)),f.x),mix(WL(q+ivec2(0,1)),WL(q+ivec2(1,1)),f.x),f.y);
#else
  float y=landY(p);
  vec2 d=abs(p-uFineP.xy); float w=1.-smoothstep(uFineP.z*.8,uFineP.z,max(d.x,d.y));
  if(w>0.&&uLevel.z<1.5) y+=textureLod(uFine,(p*8.+.5)*uFineP.w,0.).r*w;
  vFine=w;
#endif
  vP=vec3(p.x,y,p.y); gl_Position=uVP*vec4(vP,1.);
}

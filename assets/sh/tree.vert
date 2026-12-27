layout(location=0) in vec3 aP; layout(location=1) in vec3 aN; layout(location=2) in vec2 aT; layout(location=3) in vec4 aC;
layout(location=4) in vec4 iA; layout(location=5) in vec2 iB;
uniform mat4 uVP; uniform float uTime; uniform vec2 uFade; uniform vec3 uShape; /* from, to, 1 for the full shape, -1 for the simple one */ uniform highp vec3 uCam;
out vec3 vP,vN; out vec2 vT; out float vA,vF,vH,vG;
float sq2(float x){return x*x;}
void main(){
  float ug=step(90.,iB.y),cell=iB.y-100.; // undergrowth: one shape, many pictures; it sinks into the ground at the edge of sight
  float c=cos(iB.x),s=sin(iB.x);float d=distance(iA.xyz,uCam);vF=smoothstep(uFade.x,uFade.y,d);vec3 q=aP*iA.w*(1.-ug*vF);vG=uShape.z*(1.+smoothstep(uShape.x,uShape.y,d*(fract(iB.y)>.2?2.5:1.)));vec3 w=vec3(q.x*c+q.z*s,q.y,-q.x*s+q.z*c);float r=length(q.xz);float gu=.35+1.5*sq2(.5+.5*sin(uTime*.37-iA.x*.021-iA.z*.013))*(.6+.4*sin(uTime*.83+iA.z*.05));float b=gu*(sin(uTime*1.3+iA.x*.7+iA.z)*.5+sin(uTime*2.9+iA.z*1.3+q.y)*.3+.35*gu*sin(uTime*7.+q.y*3.+r*5.)*.3);w.x+=b*(q.y*q.y*.0007+r*.018);w.z+=b*(q.y*q.y*.0004+r*.012);w+=iA.xyz;vH=fract(sin(dot(floor(iA.xz*4.),vec2(12.99,78.23)))*4375.5);
  vN=vec3(aN.x*c+aN.z*s,aN.y,-aN.x*s+aN.z*c);vP=w;vT=aT+ug*vec2(mod(cell,6.)/6.,(floor(cell/6.)-1.)*.25);vA=aC.r*(1.-.30*ug);gl_Position=uVP*vec4(w,1.);}

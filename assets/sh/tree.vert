layout(location=0) in vec3 aP; layout(location=1) in vec3 aN; layout(location=2) in vec2 aT; layout(location=3) in vec4 aC;
layout(location=4) in vec4 iA; layout(location=5) in vec2 iB;
uniform mat4 uVP; uniform float uTime; uniform vec2 uFade; uniform highp vec3 uCam;
out vec3 vP,vN; out vec2 vT; out float vA,vF;
void main(){
  float ug=step(90.,iB.y),cell=iB.y-100.; // undergrowth: one shape, many pictures; it sinks into the ground at the edge of sight
  float c=cos(iB.x),s=sin(iB.x);float d=distance(iA.xyz,uCam);vF=smoothstep(uFade.x,uFade.y,d);vec3 q=aP*iA.w*(1.-.6*ug*vF);vec3 w=vec3(q.x*c+q.z*s,q.y,-q.x*s+q.z*c);float r=length(q.xz);float b=sin(uTime*1.3+iA.x*.7+iA.z)*.5+sin(uTime*2.9+iA.z*1.3+q.y)*.3;w.x+=b*(q.y*q.y*.0007+r*.018);w.z+=b*(q.y*q.y*.0004+r*.012);w+=iA.xyz;
  vN=vec3(aN.x*c+aN.z*s,aN.y,-aN.x*s+aN.z*c);vP=w;vT=aT+ug*vec2(mod(cell,6.)/6.,(floor(cell/6.)-1.)*.25);vA=aC.r*(1.-.30*ug);gl_Position=uVP*vec4(w,1.);}

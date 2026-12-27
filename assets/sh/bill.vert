layout(location=0) in vec2 aP; layout(location=4) in vec4 iA; layout(location=5) in vec2 iB; // iB.y type
uniform mat4 uVP; uniform highp vec3 uCam; uniform vec2 uFade; uniform float uReach; uniform vec4 uBox[26];
out vec3 vP,vR; out vec2 vT; out float vF,vU,vH;
void main(){int k=int(iB.y+.5);vec3 d=iA.xyz-uCam;float l=length(d);vF=smoothstep(uFade.x,uFade.y,l);
  if(vF<=0.){gl_Position=vec4(2.,2.,2.,1.);return;}
  vec2 h=normalize(d.xz);vec3 r=vec3(-h.y,0.,h.x);vec4 b=uBox[k];float rg=min(uReach,b.z*iA.w*300.),z=iA.w*(1.-smoothstep(.66*rg,rg,l)); // smaller and smaller, so none goes at once
  vec3 w=iA.xyz+r*(aP.x*b.x*z)+vec3(0.,(b.y+(b.z-b.y)*aP.y)*z,0.);
  if(z<=0.){gl_Position=vec4(2.,2.,2.,1.);return;}
  float fl=fract(iB.x*3.)>.5?-1.:1.;vH=fract(sin(dot(floor(iA.xz*4.),vec2(12.99,78.23)))*4375.5);vT=vec2((float(k%13)+.5+aP.x*.5*fl*.985)/13.,(float(k/13)+.004+aP.y*.992)*.5);vR=r;vU=aP.x;vP=w;gl_Position=uVP*vec4(w,1.);}

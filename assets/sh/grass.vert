layout(location=0) in vec3 aP; layout(location=1) in vec3 aN; layout(location=2) in vec2 aT; layout(location=3) in vec4 aC;
layout(location=4) in vec4 iA; layout(location=5) in vec2 iB; // place and size; picture + 32 x turn + rank, when it was planted
uniform mat4 uVP; uniform float uTime; uniform highp vec3 uCam; uniform vec4 uGr; // thickest up to, ends at, clock
uniform sampler2D uFine; uniform vec4 uFineP; uniform vec4 uCar[8]; // vehicles that press it down: place, direction and half sizes
out vec3 vP,vN; out vec2 vT; out float vA,vF,vH;
float sq2(float x){return x*x;}
void main(){
  vec3 at=iA.xyz; float d=distance(at.xz,uCam.xz),code=floor(iB.x),rank=iB.x-code,cell=mod(code,32.),yaw=floor(code/32.)*.0982;
  float r=uGr.x/max(d,1.),edge=1.-smoothstep(uGr.y*.62,uGr.y,d),thick=r*sqrt(r)*edge;
  float up=smoothstep(0.,1.,(thick/rank-1.)*1.3)*smoothstep(0.,1.4,uGr.z-iB.y)*min(1.,edge*2.5);
  if(up<=.0){gl_Position=vec4(2.,2.,2.,1.);return;}
  vec2 f=abs(at.xz-uFineP.xy);float w=1.-smoothstep(uFineP.z*.8,uFineP.z,max(f.x,f.y));
  if(w>0.){vec2 c=textureLod(uFine,(at.xz*8.+.5)*uFineP.w,0.).rg;at.y+=c.r*w;up*=1.-.92*smoothstep(.04,.22,c.g*w);}
  if(d<40.)for(int i=0;i<4;i++){vec4 k=uCar[i*2+1];if(k.z<=0.)break;vec2 q=at.xz-uCar[i*2].xy;float a=abs(dot(q,k.xy)),b=abs(q.x*k.y-q.y*k.x);up*=1.-.72*(1.-smoothstep(k.z-.1,k.z+.45,a))*(1.-smoothstep(k.w-.1,k.w+.40,b));}
  float wide=clamp(pow(d/uGr.x,.62),1.,2.6),third=gl_VertexID>7?1.-smoothstep(24.,37.5,d):1.;
  float c=cos(yaw),s=sin(yaw);vec3 q=vec3(aP.x*wide*third,aP.y,aP.z*wide*third)*iA.w*vec3(.4+.6*up,up,.4+.6*up);vec3 p=vec3(q.x*c+q.z*s,q.y,-q.x*s+q.z*c);
  float gu=.35+1.5*sq2(.5+.5*sin(uTime*.37-at.x*.021-at.z*.013))*(.6+.4*sin(uTime*.83+at.z*.05)),b=gu*(sin(uTime*1.3+at.x*.7+at.z)*.5+sin(uTime*2.9+at.z*1.3+q.y)*.3+.35*gu*sin(uTime*7.+q.y*3.)*.3);
  p.x+=b*max(q.y,0.)*.075;p.z+=b*max(q.y,0.)*.05;p+=at;
  vH=fract(sin(dot(floor(iA.xz*4.),vec2(12.99,78.23)))*4375.5);vN=vec3(0.,1.,0.);vP=p;vT=aT+vec2(mod(cell,6.)/6.,(floor(cell/6.)-1.)*.25);vA=aC.r*.70;vF=smoothstep(14.,70.,d);gl_Position=uVP*vec4(p,1.);}

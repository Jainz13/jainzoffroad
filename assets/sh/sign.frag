in vec3 vP; in vec2 vT; layout(location=0) out vec4 oC; uniform sampler2D uImp;
void main(){float a=texture(uImp,vT).a;if(a<.05)discard;vec3 N=normalize(cross(dFdx(vP),dFdy(vP))),V=normalize(uCam-vP);if(dot(N,V)<0.)N=-N;vec3 alb=vec3(.62),sp;vec3 c=alb*(ambient(N)*.9+uSunCol*max(dot(N,uSunDir),0.)*.25)+lamps(vP,N,V,.3,.5,vec3(.03),alb,sp);
  if(uHC.r>0.){vec3 t=vP-uHP[0];float r2=dot(t,t);c+=alb*uHC*beam(t,sqrt(r2))*9./(6.+r2*.10);}oC=vec4(fogged(c,vP),a);}

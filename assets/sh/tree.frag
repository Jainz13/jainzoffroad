in vec3 vP,vN; in vec2 vT; in float vA,vF; layout(location=0) out vec4 oC;
uniform mediump sampler2D uBr; uniform vec4 uClip; uniform float uGrass;
void main(){
  if(uClip.y>.5&&(vP.y-uClip.x)*uClip.z<0.) discard;
  vec4 t=texture(uBr,vT); if(t.a<.42) discard; if(vF>0.&&hash12(gl_FragCoord.xy)<vF) discard;
  vec3 alb=t.rgb*t.rgb; {float w=clamp((alb.r-alb.b)/(alb.r+.02)*1.3-.35,0.,1.)*step(alb.g,alb.r);alb=mix(alb,dot(alb,vec3(.4,.5,.1))*vec3(1.22,.94,.48),w*.62*(1.-.55*uGrass));alb*=1.-.50*uGrass*(1.-smoothstep(.30,.55,alb.b));} vec3 N=normalize(vN),V=normalize(uCam-vP); vec4 mb=mapB(vP.xz);
#ifdef BAKE
  oC=vec4(sqrt(alb)*mix(.45,1.,vA),1.); return;
#endif
  // bark and needles catch the light on their ridges
  {float dd=length(vP-uCam);if(dd<26.){float hh=sqrt(dot(alb,vec3(.33)));vec3 px=dFdx(vP),py=dFdy(vP);float hx=dFdx(hh),hy=dFdy(hh);vec3 r1=cross(py,N),r2=cross(N,px);float dt=dot(px,r1);if(abs(dt)>1e-9){vec3 gd=sign(dt)*(hx*r1+hy*r2);N=normalize(abs(dt)*N-clamp(gd*.05*(1.-dd/26.),vec3(-1.),vec3(1.))*min(1.,abs(dt)/max(length(gd*.05),1e-9)));}}}
  float sn=smoothstep(.25,.6,min(alb.r,alb.b)); alb*=1.-.30*uWx.y*(1.-sn); float ao=vA*mix(.62,1.,mb.g);
  float sh=sunShadow(vP,N*3.,mb.b),nl=dot(N,uSunDir); vec3 L=uSunCol*sh; float w=.55; float d=clamp((nl+w)/(1.+w),0.,1.);
  float th=pow(max(dot(V,-uSunDir),0.),3.)*.55;
  vec3 lsp; vec3 col=alb*(L*(d+th*mix(vec3(.8,1.,.5),vec3(1.),sn))*.32+ambient(N)*ao*.92)+lamps(vP,N,V,.6,.8,vec3(.03),alb*vA,lsp);
  col+=(1.-sn)*uWx.y*.05*skyRefl(reflect(-V,N),.45)*ao;
  oC=vec4(fogged(col,vP),1.);
}

in vec3 vP,vN; in vec2 vT; in float vA,vF,vH;
#ifndef GRASS
in float vG;
#define SHADE .92
#else
#define SHADE 2.0
#endif
 layout(location=0) out vec4 oC;
uniform mediump sampler2D uBr; uniform vec4 uClip; uniform float uGrass;
void main(){
  if(uClip.y>.5&&(vP.y-uClip.x)*uClip.z<0.) discard;
#ifdef GRASS
  vec4 t=texture(uBr,vT); if(t.a<mix(.42,.13,vF)) discard;
#else
  vec4 t=texture(uBr,vT); if(t.a<.42) discard; if(vF>0.&&hash12(gl_FragCoord.xy)<vF) discard;
#ifndef BAKE
  if(vG!=0.){float h=1.+hash12(gl_FragCoord.xy+17.);if(vG>0.?h<vG:h>=-vG)discard;}
#endif
#endif
  vec3 alb=t.rgb*t.rgb; {float w=clamp((alb.r-alb.b)/(alb.r+.02)*1.3-.35,0.,1.)*step(alb.g,alb.r);alb=mix(alb,dot(alb,vec3(.4,.5,.1))*vec3(1.04,.88,.56),w*.70*(1.-.55*uGrass));alb*=1.-.50*uGrass*(1.-smoothstep(.30,.55,alb.b));} vec3 N=normalize(vN),V=normalize(uCam-vP); vec4 mb=mapB(vP.xz);
#ifdef BAKE
  oC=vec4(sqrt(alb)*mix(.45,1.,vA),1.); return;
#endif
  float leaf=clamp((max(alb.r,alb.g)-alb.b)/(max(alb.r,alb.g)+.02)*1.6-.25,0.,1.);alb*=mix(vec3(1.),mix(vec3(.78,.93,.90),vec3(1.14,1.,.88),vH)*(.80+.36*fract(vH*7.3)),max(leaf,.4));
  // bark and needles catch the light on their ridges
  {float dd=length(vP-uCam);if(dd<26.){float hh=sqrt(dot(alb,vec3(.33)));vec3 px=dFdx(vP),py=dFdy(vP);float hx=dFdx(hh),hy=dFdy(hh);vec3 r1=cross(py,N),r2=cross(N,px);float dt=dot(px,r1);if(abs(dt)>1e-9){vec3 gd=sign(dt)*(hx*r1+hy*r2);N=normalize(abs(dt)*N-clamp(gd*.05*(1.-dd/26.),vec3(-1.),vec3(1.))*min(1.,abs(dt)/max(length(gd*.05),1e-9)));}}}
  float sn=smoothstep(.25,.6,min(alb.r,alb.b)); alb*=1.-.30*uWx.y*(1.-sn); float ao=vA*mix(.62,1.,mb.g);
  float sh=sunShadow(vP,N*3.,mb.b),nl=dot(N,uSunDir); vec3 L=uSunCol*sh; float w=.55; float d=clamp((nl+w)/(1.+w),0.,1.);
  float th=(pow(max(dot(V,-uSunDir),0.),3.)*.95+.16*clamp(-nl,0.,1.))*mix(.35,1.,leaf);   // light through the leaves, strongest against the sun
  vec3 lsp; vec3 col=alb*(L*(d+th*mix(vec3(.95,1.05,.42),vec3(1.),sn))*.32+ambient(N)*ao*SHADE)+lamps(vP,N,V,.6,.8,vec3(.03),alb*vA,lsp);
  col+=(1.-sn)*uWx.y*.05*skyRefl(reflect(-V,N),.45)*ao;
  oC=vec4(fogged(col,vP),1.);
}

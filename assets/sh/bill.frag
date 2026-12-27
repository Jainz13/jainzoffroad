in vec3 vP,vR; in vec2 vT; in float vF,vU; layout(location=0) out vec4 oC; uniform mediump sampler2D uImp; uniform vec4 uClip;
void main(){
  if(uClip.y>.5&&(vP.y-uClip.x)*uClip.z<0.) discard;
  vec4 t=texture(uImp,vT,-.5); if(t.a<.38) discard; if(vF<1.&&hash12(gl_FragCoord.xy)>=vF) discard;
  vec3 V=normalize(uCam-vP); vec3 N=normalize(vR*vU*1.15+vec3(V.x,0.,V.z)*.75+vec3(0.,.55,0.)); vec3 alb=t.rgb/max(t.a,.3); alb*=alb; vec4 mb=mapB(vP.xz);
  float sh=sunShadow(vP+N*.8,N,mb.b); float d=clamp((dot(N,uSunDir)+.55)/1.55,0.,1.); vec3 L=uSunCol*sh;
  float th=pow(max(dot(V,-uSunDir),0.),3.)*.45; vec3 lsp;
  vec3 col=alb*(L*(d+th)*.32+ambient(N)*mix(.55,.95,fract(vT.y*2.))*mix(.75,1.,mb.g)*.92)+lamps(vP,N,V,.6,.8,vec3(.03),alb,lsp);
  oC=vec4(fogged(col,vP),1.);
}

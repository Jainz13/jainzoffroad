in vec2 vT; in vec4 vC; in vec3 vP; in float vK; layout(location=0) out vec4 oC; uniform float uInMap;
void main(){vec2 d=vT*2.-1.;float r=dot(d,d);if(r>1.)discard;float a;if(vK<.5){a=(1.-r)*(1.-r);a*=.55+.9*texture(uNoise,vT*.35+vP.xz*.07).r;}else a=smoothstep(1.,.45,r);a*=vC.a;if(a<.004)discard;
  vec3 V=normalize(uCam-vP);vec4 mb=mapB(vP.xz);float sh=sunShadow(vP,vec3(0.,1.,0.),mb.b);float ph=.55+1.3*pow(max(dot(-V,uSunDir),0.),4.);vec3 lsp;
  vec3 c=vC.rgb*(uSunCol*sh*.17*ph+ambient(vec3(0.,1.,0.))*.75)+lamps(vP,V,V,1.,1.,vec3(0.),vC.rgb,lsp)*.8;oC=vec4(fogged(c,vP),a);}

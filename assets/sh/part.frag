in vec2 vT; in vec4 vC; in vec3 vP; in float vK,vG; layout(location=0) out vec4 oC; uniform float uInMap; uniform vec3 uRt,uUp;
// kinds: 0 a puff, 1 a solid bit, 2 a cloud of dust or smoke (big, so its light is worked out cheaply)
void main(){vec2 d=vT*2.-1.;float r=dot(d,d);if(r>1.)discard;float a;if(vK<.5||vK>1.5){a=(1.-r)*(1.-r);a*=.25+1.45*texture(uNoise,vT*.32+vC.rg*3.+vP.xz*.05).r;a*=smoothstep(0.,1.,vG);}else a=smoothstep(1.,.45,r);a*=vC.a;if(a<.004)discard;
  vec3 V=normalize(uCam-vP),lsp;float ph=.55+1.3*pow(max(dot(-V,uSunDir),0.),4.);
  if(vK>1.5){vec3 n=normalize(uRt*d.x+uUp*d.y+V*(1.1-r));vec4 q=uSM1*vec4(vP,1.);vec3 f=abs(q.xyz*2.-1.);float s=max(f.x,f.y)<.98?texture(uShadow1,vec3(q.xy,q.z-.001)):1.;s*=mix(1.,mapB(vP.xz).b,uShadowP.z);
    vec3 c=vC.rgb*(uSunCol*s*.20*ph*(.45+.75*clamp(dot(n,uSunDir)*.5+.5,0.,1.))+ambient(n)*.85);oC=vec4(fogged(c,vP),a);return;}
  vec4 mb=mapB(vP.xz);float sh=sunShadow(vP,vec3(0.,1.,0.),mb.b);
  vec3 c=vC.rgb*(uSunCol*sh*.17*ph+ambient(vec3(0.,1.,0.))*.75)+lamps(vP,V,V,1.,1.,vec3(0.),vC.rgb,lsp)*.8;oC=vec4(fogged(c,vP),a);}

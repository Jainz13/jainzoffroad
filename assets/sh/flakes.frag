in vec2 vT; in vec3 vP; in float vA; layout(location=0) out vec4 oC;
uniform float uRain;
void main(){if(uRain>.5){float a=(1.-vT.x*vT.x)*(1.-vT.y*vT.y)*vA;if(a<.004)discard;vec3 V=normalize(uCam-vP);vec3 lsp;vec3 c=(ambient(vec3(0,1,0))*1.15+fogCol(-V)*.5+uSunCol*.05)+lamps(vP,V,V,1.,1.,vec3(0.),vec3(.9),lsp)*2.2;oC=vec4(c,a);return;}
  float r=dot(vT,vT);if(r>1.)discard;vec3 V=normalize(uCam-vP);vec3 lsp;vec3 c=vec3(.9)*(uSunCol*.10*(1.+2.*pow(max(dot(-V,uSunDir),0.),4.))+ambient(vec3(0,1,0)))+lamps(vP,V,V,1.,1.,vec3(0.),vec3(.9),lsp)*1.6;oC=vec4(c,(1.-r)*vA);}

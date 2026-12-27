in vec2 vUV; layout(location=0) out vec4 oC; uniform mat4 uIVP;
void main(){vec2 p=vUV*2.-1.;vec4 a=uIVP*vec4(p,1.,1.);vec3 d=normalize(a.xyz/a.w-uCam);vec3 c=skyColor(d,true);float f=exp(-max(d.y,0.)*26.)*.55;oC=vec4(mix(c,fogCol(d),f),1.);}

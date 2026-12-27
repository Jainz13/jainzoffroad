in vec2 vUV; layout(location=0) out vec4 oC; uniform vec3 uF,uR,uU;
void main(){vec2 p=vUV*2.-1.;vec3 d=normalize(uF+uR*p.x+uU*p.y);vec3 c=skyColor(vec3(d.x,abs(d.y),d.z),false);if(d.y<0.)c*=vec3(.50,.52,.58);oC=vec4(c,1.);}

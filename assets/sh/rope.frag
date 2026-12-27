in vec3 vP; layout(location=0) out vec4 oC; uniform vec4 uCol; void main(){vec3 N=normalize(cross(dFdx(vP),dFdy(vP)));oC=vec4(fogged(uCol.rgb*(ambient(vec3(0,1,0))+uSunCol*.15),vP),uCol.a);}

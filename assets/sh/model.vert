layout(location=0) in vec3 aP; layout(location=1) in vec3 aN; layout(location=2) in vec4 aC; layout(location=3) in vec4 aX;
#ifdef INST
layout(location=4) in vec4 iA; layout(location=5) in vec2 iB;   // x,y,z,scale  yaw, extra
#else
uniform mat4 uM;
#endif
uniform mat4 uVP;
#ifdef ROAD
uniform vec4 uFat; // eye, and how wide one unit is at 1 m away: wires never get thinner than that
#endif
out vec3 vP,vN,vO; out vec4 vC,vX;
void main(){
#ifdef ROAD
  float c=cos(iB.x),s=sin(iB.x);vec3 q=vec3(aP.xy,aP.z*iA.w);q.y+=aP.z*iB.y*(uFat.w<0.?1.:iA.w);vec3 n=normalize(vec3(aN.x,aN.y,aN.z));vN=vec3(n.x*c+n.z*s,n.y,-n.x*s+n.z*c);vec3 w=vec3(q.x*c+q.z*s,q.y,-q.x*s+q.z*c)+iA.xyz;vO=aP;if(uFat.w<0.)w+=vN*max(0.,-uFat.w*distance(w,uFat.xyz)-.012);
#elif defined(INST)
  float c=cos(iB.x),s=sin(iB.x);vec3 q=aP*iA.w;vec3 w=vec3(q.x*c+q.z*s,q.y,-q.x*s+q.z*c)+iA.xyz;vN=vec3(aN.x*c+aN.z*s,aN.y,-aN.x*s+aN.z*c);vO=aP*iA.w+iB.y;
#else
  vec3 w=(uM*vec4(aP,1.)).xyz;vN=mat3(uM)*aN;vO=aP;
#endif
  vP=w;vC=aC;vX=aX*vec4(1.,1.,255.,1.);gl_Position=uVP*vec4(w,1.);
}

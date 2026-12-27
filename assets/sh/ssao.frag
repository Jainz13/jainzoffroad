in vec2 vUV; layout(location=0) out vec4 oC; uniform sampler2D uDepth; uniform mat4 uIVP; uniform vec3 uCam; uniform vec4 uP; precision highp float;
float hash12(vec2 p){vec3 p3=fract(vec3(p.xyx)*.1031);p3+=dot(p3,p3.yzx+33.33);return fract((p3.x+p3.y)*p3.z);}
vec3 W(vec2 u){float z=textureLod(uDepth,u,0.).r;vec4 a=uIVP*vec4(u*2.-1.,z*2.-1.,1.);return a.xyz/a.w;}
void main(){vec3 p=W(vUV);float L=distance(p,uCam);if(L>70.){oC=vec4(1.);return;}vec2 e=uP.xy;vec3 a=W(vUV+vec2(e.x,0.))-p,a2=p-W(vUV-vec2(e.x,0.)),b=W(vUV+vec2(0.,e.y))-p,b2=p-W(vUV-vec2(0.,e.y));
  vec3 N=normalize(cross(dot(a,a)<dot(a2,a2)?a:a2,dot(b,b)<dot(b2,b2)?b:b2));if(dot(N,uCam-p)<0.)N=-N;float r=.65/L*uP.z,o=0.;float an=hash12(gl_FragCoord.xy)*6.28;
  for(int i=0;i<9;i++){float t=(float(i)+.6)/9.;float g=an+float(i)*2.39996;vec2 u=vUV+vec2(cos(g)*uP.w,sin(g))*r*t;vec3 d=W(u)-p;float l=dot(d,d);o+=max(dot(d,N)/sqrt(l+1e-4)-.12,0.)/(1.+l*2.2);}
  oC=vec4(vec3(1.-clamp(o/9.*2.1,0.,.85)),1.);}

layout(location=0) in vec2 aP; uniform mat4 uVP; uniform highp vec3 uCam; uniform vec3 uVel,uRt,uUp; uniform float uTime,uAmt; out vec2 vT; out vec3 vP; out float vA;
float h(float n){return fract(sin(n)*43758.5453);}
void main(){float i=float(gl_InstanceID);vec3 s=vec3(h(i*1.13+.1),h(i*2.37+.7),h(i*3.71+.3));const float B=22.;vec3 q=s*B;q.y-=uTime*(1.1+s.x*.7);q.x+=sin(uTime*.7+i)*.5+uTime*.5;q.z+=cos(uTime*.6+i*1.7)*.5;q=mod(q-uCam,B)-B*.5;vec3 c=q+uCam;
  float sz=.011+.012*s.y;vec3 st=uVel*.011;float sl=length(st);vec3 r=uRt*sz,u=uUp*sz;if(sl>sz){vec3 d=st/sl;r=normalize(cross(d,normalize(q)))*sz;u=d*min(sl,.55);}
  vec3 w=c+r*aP.x+u*(aP.y*2.-1.);vT=vec2(aP.x,aP.y*2.-1.);float l=length(q);vA=smoothstep(.6,2.,l)*(1.-smoothstep(7.,11.,l))*uAmt*mix(1.,.45,clamp(sl*3.,0.,1.));vP=w;gl_Position=uVP*vec4(w,1.);}

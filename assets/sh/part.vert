layout(location=0) in vec2 aP; layout(location=4) in vec4 iA; layout(location=5) in vec4 iB; layout(location=6) in vec4 iC; // pos,size  stretch xyz,alpha  colour,kind
uniform mat4 uVP; uniform vec3 uRt,uUp; uniform highp vec3 uCam; out vec2 vT; out vec4 vC; out vec3 vP; out float vK;
void main(){vec3 r=uRt*iA.w,u=uUp*iA.w;float sl=length(iB.xyz);if(sl>iA.w){vec3 d=iB.xyz/sl;vec3 v=normalize(iA.xyz-uCam);vec3 s=normalize(cross(d,v));r=s*iA.w;u=d*sl;}
  vec3 w=iA.xyz+r*aP.x+u*(aP.y*2.-1.);vT=vec2(aP.x*.5+.5,aP.y);vC=vec4(iC.rgb,iB.w);vK=iC.w;vP=w;gl_Position=uVP*vec4(w,1.);}

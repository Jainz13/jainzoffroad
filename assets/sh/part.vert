layout(location=0) in vec2 aP; layout(location=4) in vec4 iA; layout(location=5) in vec4 iB; layout(location=6) in vec4 iC; // pos,size  solid: stretch xyz, soft: ground height and slope; alpha  colour,kind
uniform mat4 uVP; uniform vec3 uRt,uUp; uniform highp vec3 uCam; out vec2 vT; out vec4 vC; out vec3 vP; out float vK,vG;
void main(){vec3 r=uRt*iA.w,u=uUp*iA.w;bool solid=iC.w>.5&&iC.w<1.5;if(solid){float sl=length(iB.xyz);if(sl>iA.w){vec3 d=iB.xyz/sl;vec3 v=normalize(iA.xyz-uCam);vec3 s=normalize(cross(d,v));r=s*iA.w;u=d*sl;}}
  vec3 w=iA.xyz+r*aP.x+u*(aP.y*2.-1.);if(!solid)w+=normalize(uCam-iA.xyz)*min(iA.w*.6,length(uCam-iA.xyz)*.3);
  vG=solid?1.:(w.y-iB.x-dot(iB.yz,w.xz-iA.xz))/(iA.w*.75+.02);vT=vec2(aP.x*.5+.5,aP.y);vC=vec4(iC.rgb,iB.w);if(!solid)vC.a*=smoothstep(iC.w>1.5?1.:.4,iC.w>1.5?6.5:2.2,length(uCam-iA.xyz));vK=iC.w;vP=w;gl_Position=uVP*vec4(w,1.);}

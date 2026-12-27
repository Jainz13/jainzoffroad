// visible light in the air: lamp beams and low sun between the trees
in vec2 vUV; layout(location=0) out vec4 oC; uniform sampler2D uDepth; uniform mat4 uIVP; uniform vec4 uVolP; // steps, sun, lamps, frame
float hg(float c,float g){float k=1.+g*g-2.*g*c;return (1.-g*g)/(4.*PI*k*sqrt(k));}
void main(){
  float z=texture(uDepth,vUV).r;vec4 a=uIVP*vec4(vUV*2.-1.,z*2.-1.,1.);vec3 e=a.xyz/a.w,d=e-uCam;float L=length(d);d/=L;float T=min(L,46.);
  int n=int(uVolP.x);float j=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715)))+uVolP.w*.618);vec3 c=vec3(0.);
  float ps=hg(dot(d,uSunDir),.62)+.05;
  for(int i=0;i<n;i++){float s=(float(i)+j)/float(n);float t=T*s*s;float dt=T*2.*s/float(n);vec3 p=uCam+d*t;
    float den=uMist.x*26.*exp(-max(p.y-uMist.z,0.)*uMist.y)*(.35+1.3*texture(uNoise,p.xz*.031+uWx.w*vec2(.004,.002)+p.y*.03).a)+uWx.x*.5+.55+.9*texture(uNoise,p.xz*.021+p.y*.05).r*exp(-max(p.y-uFog.z,0.)*.05);
    if(uVolP.y>0.){vec4 q=uSM1*vec4(p,1.);vec3 f=abs(q.xyz*2.-1.);float sh=max(f.x,f.y)<.98?texture(uShadow1,vec3(q.xy,q.z-.001)):.6;c+=uSunCol*ps*sh*den*dt*uVolP.y;}
    if(uVolP.z>0.)for(int k=0;k<2;k++){vec3 h=p-uHP[k];float r2=dot(h,h),r=sqrt(r2);float b=beam(h,r);if(b>0.){float cs=dot(d,-h/r);c+=uHC*b/(1.5+r2)*(hg(cs,.5)+hg(cs,-.35)*.6+.035)*den*dt*uVolP.z;}}
  }
  oC=vec4(c,L);
}

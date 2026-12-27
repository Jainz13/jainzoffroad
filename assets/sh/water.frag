in vec3 vP; in float vFine; layout(location=0) out vec4 oC; uniform sampler2D uFine,uRefl; uniform vec4 uFineP; uniform float uTime; uniform vec3 uView; uniform vec4 uWake[4];
uniform sampler2D uHgt,uHgtF; uniform vec4 uHgtP; // detailed and whole-island heights; lowest, range
uniform vec4 uWinQ;
float H(ivec2 i){vec2 c=texelFetch(uHgt,i&1023,0).rg;return c.r*255./65535.+c.g*65280./65535.;}
float HF(ivec2 i){vec2 c=texelFetch(uHgtF,clamp(i,ivec2(0),ivec2(2047)),0).rg;return c.r*255./65535.+c.g*65280./65535.;}
float landY(vec2 p){vec2 d=abs(p-uWinQ.xy);float w=1.-smoothstep(uWinQ.z*.80,uWinQ.z,max(d.x,d.y)),a=0.,b=0.;
  if(w>0.){vec2 i=floor(p),f=p-i;ivec2 q=ivec2(i);a=mix(mix(H(q),H(q+ivec2(1,0)),f.x),mix(H(q+ivec2(0,1)),H(q+ivec2(1,1)),f.x),f.y);}
  if(w<1.){vec2 e=p*.25;vec2 i=floor(e),f=e-i;ivec2 q=ivec2(i);b=mix(mix(HF(q),HF(q+ivec2(1,0)),f.x),mix(HF(q+ivec2(0,1)),HF(q+ivec2(1,1)),f.x),f.y);}
  return uHgtP.x+uHgtP.y*mix(b,a,w);}
void main(){
  vec2 p=vP.xz;float g=landY(p);vec2 fd=abs(p-uFineP.xy);if(max(fd.x,fd.y)<uFineP.z)g+=textureLod(uFine,(p*8.+.5)*uFineP.w,0.).r;
  float dep=vP.y-g;if(dep<=0.)discard;float dist=length(vP-uCam);
  float sea=smoothstep(1.2,.3,vP.y);vec2 n=(texture(uNoise,p*.11+uTime*vec2(.012,.008)).rg+texture(uNoise,p*.27-uTime*vec2(.017,-.011)).gr-1.)*.10;n+=(texture(uNoise,p*.016+uTime*vec2(.006,.004)).rg-.5)*.30*sea*smoothstep(.3,3.,dep);n*=1.-.75*smoothstep(150.,1200.,dist);float fo=0.;
  if(dist<60.)for(int k=0;k<4;k++){vec2 d=p-uWake[k].xy;float r=length(d);if(r<4.5&&uWake[k].z>0.){float w=sin(r*7.-uTime*13.)*exp(-r*.9)*uWake[k].z;n+=d/max(r,.1)*w*.22;fo+=smoothstep(1.1,.2,r)*uWake[k].z*.5;}}
  if(uWx.x>0.&&dist<28.)n+=drops(p)*(1.-dist/28.)*.12;
  vec4 mb=mapB(p);vec3 N=normalize(vec3(n.x,1.,n.y)),V=normalize(uCam-vP);float nv=max(dot(N,V),0.),fr=.03+.97*pow(1.-nv,5.);vec3 R=reflect(-V,N);
  vec3 rc=skyRefl(vec3(R.x,abs(R.y)+.02,R.z),.10);
  float sh=sunShadow(vP,N,mb.b);vec3 lsp;vec3 alb=mix(mix(vec3(.066,.054,.034),vec3(.016,.026,.024),smoothstep(.15,2.6,dep)),mix(vec3(.030,.085,.085),vec3(.010,.032,.045),smoothstep(.5,7.,dep)),sea);vec3 body=alb*(uSunCol*sh*max(uSunDir.y,0.)*.4+ambient(N))+lamps(vP,N,V,.2,.12,vec3(.03),alb*1.5,lsp)+lsp;
  float surf=sea*smoothstep(1.1,.0,dep)*smoothstep(.45,.75,texture(uNoise,p*.05+vec2(uTime*.01,0.)).r*.6+.4*sin(dep*7.+uTime*1.1)*.5+.2);
  float lap=.045+.030*sin(uTime*.8+dot(p,vec2(.21,.13))+n.x*20.);float foam=smoothstep(.05,.0,dep)*.22+smoothstep(.03,.0,abs(dep-lap))*smoothstep(.40,.66,texture(uNoise,p*.9+uTime*.01).g)*.55+fo*texture(uNoise,p*.6).b*.9+surf*.7;vec3 col=mix(body,rc,fr)+uSunCol*sh*spec(N,V,uSunDir,mix(.12,.22,sea),vec3(.03))*.3;col=mix(col,(ambient(vec3(0,1,0))+uSunCol*sh*.05)*vec3(.72,.70,.66),clamp(foam,0.,.75));
  float a=clamp(1.-exp(-dep*mix(7.5,2.2,sea)),0.,1.);a=max(a,fr);a*=smoothstep(0.,.035,dep);oC=vec4(fogged(col,vP),a);
}

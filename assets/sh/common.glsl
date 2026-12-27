precision highp float;
precision highp int;
precision highp sampler2D;
precision highp sampler2DArray;
precision highp sampler2DShadow;
precision highp samplerCube;
uniform vec3 uCam, uSunDir, uSunCol, uSH[9];
uniform vec4 uFog;            // density, height falloff, base height, amount of light in the haze
uniform mediump samplerCube uSky; // colours need only half precision, which phones draw faster; heights, places and depth stay exact
uniform sampler2DShadow uShadow0, uShadow1;
uniform mat4 uSM0, uSM1;
uniform vec4 uShadowP;        // texel size, softness, use baked long shadows, sample count
uniform vec3 uHP[2], uHD, uHC; // headlamps: positions, direction, colour
uniform vec4 uLit[6],uLitP;     // street lamps close by: head, strength; how far on they are
uniform vec4 uTail;           // rear lamps: position, strength
uniform mediump sampler2D uNoise;
uniform mediump sampler2DArray uWin,uFar; uniform vec4 uWinP; // detailed ground around the player, and the whole island; centre x,z, reach
uniform vec4 uWx;             // rain falling, wetness of the ground, lightning, time
uniform vec4 uMist;           // valley mist: density, height falloff, level it lies at, 1 = patchy
const float PI=3.14159265;
float winW(vec2 p){vec2 d=abs(p-uWinP.xy);return 1.-smoothstep(uWinP.z*.80,uWinP.z,max(d.x,d.y));}
vec4 land4(vec2 p,float l,float w){vec4 a=vec4(0.),b=vec4(0.);vec2 u=(p+.5)/1024.,v=(p+2.)/8192.;if(w>0.)a=textureLod(uWin,vec3(u,l),0.);if(w<1.)b=texture(uFar,vec3(v,l));return mix(b,a,w);}
vec4 mapB(vec2 p){vec4 a=land4(p,0.,winW(p));return vec4(0.,a.b,a.a,0.);}
float sq(float x){return x*x;}
float hash12(vec2 p){vec3 p3=fract(vec3(p.xyx)*.1031);p3+=dot(p3,p3.yzx+33.33);return fract((p3.x+p3.y)*p3.z);}
vec3 ambient(vec3 n){
  vec3 c=uSH[0]*.282095+uSH[1]*.488603*n.y+uSH[2]*.488603*n.z+uSH[3]*.488603*n.x+uSH[4]*1.092548*n.x*n.y+uSH[5]*1.092548*n.y*n.z+uSH[6]*.315392*(3.*n.z*n.z-1.)+uSH[7]*1.092548*n.x*n.z+uSH[8]*.546274*(n.x*n.x-n.y*n.y);
  return max(c,vec3(0.))+uWx.z*vec3(.75,.85,1.1)*(.55+.45*n.y);
}
const vec2 PD[8]=vec2[8](vec2(-.33,-.94),vec2(.55,-.65),vec2(.93,.02),vec2(.42,.70),vec2(-.24,.95),vec2(-.88,.38),vec2(-.72,-.40),vec2(.08,.08));
float pcf(sampler2DShadow s,vec3 c,float r,float a){
  float cs=cos(a),sn=sin(a),v=0.; int n=int(uShadowP.w);
  for(int i=0;i<n;i++){vec2 o=PD[i];v+=texture(s,vec3(c.xy+vec2(o.x*cs-o.y*sn,o.x*sn+o.y*cs)*r,c.z));}
  return v/float(n);
}
/** soft sun shadow: sharp map near the truck, wide map for the forest, baked hills beyond */
float sunShadow(vec3 p,vec3 n,float baked){
  float hill=mix(1.,baked,uShadowP.z); if(hill<.004)return 0.; // behind a hill: nothing to look up
  float a=hash12(gl_FragCoord.xy)*6.2832; vec3 q=p+n*.05;
  vec4 c=uSM0*vec4(q,1.); vec3 e=abs(c.xyz*2.-1.); float m=max(e.x,e.y);
  float w0=1.-smoothstep(.86,.97,m);
  float s=1.;
  vec4 d=uSM1*vec4(p+n*.16,1.); vec3 f=abs(d.xyz*2.-1.); float m1=max(f.x,f.y);
  if(w0<1.){ float w1=(1.-smoothstep(.85,.98,m1))*(1.-smoothstep(68.,112.,distance(p,uCam))); s=w1>0.?mix(1.,pcf(uShadow1,vec3(d.xy,d.z-.0012),uShadowP.x*1.7,a),w1):1.; }
  if(w0>0.) s=mix(s,pcf(uShadow0,vec3(c.xy,c.z-.0011),uShadowP.x*uShadowP.y,a),w0);
  return s*hill;
}
vec3 skyRefl(vec3 r,float rough){return textureLod(uSky,r,rough*6.).rgb;}
float D_GGX(float nh,float a){float a2=a*a;float d=nh*nh*(a2-1.)+1.;return a2/(PI*d*d);}
vec3 spec(vec3 n,vec3 v,vec3 l,float rough,vec3 f0){
  vec3 h=normalize(v+l);float nh=max(dot(n,h),0.),nl=max(dot(n,l),0.),nv=max(dot(n,v),.02),vh=max(dot(v,h),0.);float a=max(rough*rough,.004);
  float k=a*.5+.0001;float g=1./((nl*(1.-k)+k)*(nv*(1.-k)+k)*4.);
  return (f0+(1.-f0)*pow(1.-vh,5.))*min(D_GGX(nh,a)*g,60.)*nl;
}
float beam(vec3 toP,float dist){ // headlamp pattern, cut off above like a dipped lamp
  vec3 d=toP/dist;float c=dot(d,uHD);if(c<.35)return 0.;
  float up=d.y-uHD.y;float b=pow(smoothstep(.55,1.,c),3.)*.30+pow(smoothstep(.86,1.,c),2.5)*1.0;
  return b*(1.-.72*smoothstep(.015,.14,up));
}
/** light of the truck's own lamps on a surface */
vec3 lamps(vec3 p,vec3 n,vec3 v,float wrap,float rough,vec3 f0,vec3 alb,out vec3 sp){
  vec3 d=vec3(0.);sp=vec3(0.);
  if(uHC.r>0.) for(int i=0;i<2;i++){vec3 t=p-uHP[i];float r2=dot(t,t),r=sqrt(r2);if(r>95.)continue;float b=beam(t,r)/(1.2+r2)*(1.-smoothstep(60.,95.,r));if(b<1e-5)continue;vec3 l=-t/r;float nl=clamp((dot(n,l)+wrap)/(1.+wrap),0.,1.);d+=uHC*b*nl;sp+=uHC*b*spec(n,v,l,rough,f0)*.6;}
  if(uTail.w>0.){vec3 t=uTail.xyz-p;float r2=dot(t,t);if(r2<150.){float nl=clamp((dot(n,t)/sqrt(r2)+.4)/1.4,0.,1.);d+=vec3(1.,.035,.02)*uTail.w*nl/(1.+r2*1.6);}}
  if(uLitP.x>0.)for(int i=0;i<6;i++){if(uLit[i].w<=0.)break;vec3 t=uLit[i].xyz-p;float r2=dot(t,t);if(r2>900.)continue;float r=sqrt(r2),c=t.y/r;if(c<.12)continue;float nl=clamp((dot(n,t)/r+wrap)/(1.+wrap),0.,1.);float b=uLit[i].w*uLitP.x*smoothstep(.12,.62,c)*(1.-smoothstep(380.,900.,r2))/(3.+r2);d+=vec3(1.,.70,.38)*52.*b*nl;sp+=vec3(1.,.70,.38)*52.*b*spec(n,v,t/r,max(rough,.3),f0)*.5;}
  return d*alb;
}
float mistAmt(vec3 p){if(uMist.x<=0.)return 0.;vec3 d=p-uCam;float l=length(d);float t=d.y*uMist.y;float f=abs(t)>.001?(1.-exp(-t))/t:1.;float o=l*uMist.x*exp(-max(uCam.y-uMist.z,-6.)*uMist.y)*f;
  vec2 a=mix(uCam.xz,p.xz,.45),b=mix(uCam.xz,p.xz,.9);float n=textureLod(uNoise,a*.0042+uWx.w*vec2(.0011,.0006),0.).a*.6+textureLod(uNoise,b*.013-uWx.w*vec2(.0016,.0009),0.).r*.55;return o*mix(1.,smoothstep(.22,.85,n)*2.1,uMist.w*smoothstep(4.,40.,l));}
float fogAmt(vec3 p){vec3 d=p-uCam;float l=length(d);float k=uFog.y;float y0=uCam.y-uFog.z;float t=d.y*k;float f=abs(t)>.001?(1.-exp(-t))/t:1.;return 1.-exp(-l*uFog.x*exp(-max(y0,-30.)*k)*f-mistAmt(p));}
vec3 fogCol(vec3 dir){vec3 c=textureLod(uSky,normalize(vec3(dir.x,max(dir.y,.03)+.05,dir.z)),4.).rgb;float s=max(dot(dir,uSunDir),0.);return c*.92+uSunCol*(pow(s,8.)*.07+pow(s,40.)*.09)*uFog.w+uWx.z*vec3(.35,.4,.5);}
// rings of falling drops
vec2 drops(vec2 p){vec2 o=vec2(0.);for(int i=0;i<2;i++){vec2 q=p*(3.1+1.7*float(i))+float(i)*7.3;vec2 c=floor(q);float h=hash12(c+float(i)*19.);float t=fract(uWx.w*(1.1+.5*h)+h*7.);vec2 d=fract(q)-.5-.28*(vec2(hash12(c+3.),hash12(c+9.))-.5);float r=length(d),w=smoothstep(.09,.0,abs(r-t*.46))*(1.-t)*step(h,.35+.65*uWx.x);o+=d/max(r,.02)*w*sin((r-t*.46)*52.);}return o*uWx.x;}
vec3 fogged(vec3 c,vec3 p){vec3 d=normalize(p-uCam);float f=fogAmt(p);return mix(c,fogCol(d),f);}

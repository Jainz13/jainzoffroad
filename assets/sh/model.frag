in vec3 vP,vN,vO; in vec4 vC,vX; layout(location=0) out vec4 oC;
uniform vec4 uPaint; uniform vec4 uDirt; // mud, snow, wet, frost
uniform vec4 uDust; // colour of the road dust, how much of it
uniform vec4 uLampOn; // headlamps, brake, tail, reverse
uniform float uNoSnow,uBar,uMask,uInMap,uTurn,uGlass; uniform vec4 uClip; uniform sampler2DArray uGA,uGN; uniform mediump sampler2DArray uBd;
#ifndef ROCK
#ifndef INST
uniform mat4 uM;
#define LOCAL(v) ((v)*mat3(uM))
#define WORLD(v) (mat3(uM)*(v))
#else
#define LOCAL(v) (v)
#define WORLD(v) (v)
#endif
uniform vec4 uArch; uniform vec3 uGround; // wheel centres (front z, rear z, height, radius), light coming off the ground
/** what a panel mirrors: sky, a dark band of forest, a soft horizon, then the ground, darkest right under the car */
vec3 around(vec3 r,float rough){vec3 s=skyRefl(vec3(r.x,max(r.y,.03),r.z),rough);float w=.025+rough*.55;vec3 g=uGround*(.40+.60*smoothstep(-.95,-.15,r.y));
  return mix(g,mix(s*.40+uGround*.30,s,smoothstep(.11-w,.15+w,r.y)),smoothstep(-.05-w,.015+w,r.y));}
/** drops running down glass and panels; xy bend the surface, z how much water is there */
vec3 runs(vec2 p){vec2 g=p*vec2(24.,3.6);float c=floor(g.x),i=hash12(vec2(c,3.7)),y=g.y+uWx.w*(.35+.9*i)+i*9.,f=fract(y),h=hash12(vec2(c,floor(y)));
  float x=fract(g.x)-.5-(h-.5)*.4-.10*sin(y*9.+i*6.),d=smoothstep(.20,.04,length(vec2(x,(f-.14)*1.9))),t=smoothstep(.10,.02,abs(x))*smoothstep(.12,.22,f)*(1.-f)*.6;
  vec2 b=fract(p*vec2(47.,41.)+h)-.5;float e=hash12(floor(p*vec2(47.,41.)+h)+11.),s=smoothstep(.30,.10,length(b))*step(.72,e)*.6;
  float on=step(h,.25+.7*uWx.x);return vec3(x*(d*5.+t*4.)*on+b.x*s*2.,((f-.14)*d*7.)*on+b.y*s*2.,max(max(d,t)*on,s))*min(1.,uWx.x*2.);}
#ifndef SELF
// what walls and roofs are made of, kinds 20 to 31: width of the picture in metres, and the colour of joints, rust and bare spots
const float BT[12]=float[12](3.,2.16,2.,2.,3.,2.28,2.,1.92,2.,1.92,2.,2.);
const vec3 BJ[12]=vec3[12](vec3(.27,.23,.19),vec3(.24,.21,.18),vec3(.33,.31,.28),vec3(.27,.26,.24),vec3(.10,.095,.085),vec3(.20,.075,.028),vec3(.060,.065,.030),vec3(.050,.050,.035),vec3(.10,.08,.04),vec3(.030,.022,.016),vec3(.30,.28,.24),vec3(.085,.080,.045));
void wall(int m,vec3 ox,vec3 oy,vec3 no,vec3 no2,inout vec3 N,inout vec3 alb,inout float rough,inout float metal,inout float ao){
  vec3 g=cross(ox,oy),an=abs(g)/max(length(g),1e-9);bool lie=an.y>.93,xs=an.x>an.z;float sl=lie?1.:1./max(.25,floor(sqrt(max(0.,1.-an.y*an.y))*16.+.5)/16.),k=1./BT[m];
  vec2 q=lie?vO.xz:vec2(xs?vO.z:vO.x,-vO.y*sl),qx=lie?ox.xz:vec2(xs?ox.z:ox.x,-ox.y*sl),qy=lie?oy.xz:vec2(xs?oy.z:oy.x,-oy.y*sl);
  mediump vec4 b=textureGrad(uBd,vec3(q*k,float(m)),qx*k,qy*k);
  // turn its slope the way this wall stands
  vec3 p1=dFdx(vP),p2=dFdy(vP),c2=cross(p2,N),c1=cross(N,p1),T=c2*qx.x+c1*qy.x,B=-(c2*qx.y+c1*qy.y);float iv=inversesqrt(max(max(dot(T,T),dot(B,B)),1e-20));float big=texture(uNoise,q*.043+.2).r,bare=smoothstep(.55,.68,big);vec2 st=(b.gb*2.-1.)*(m==0?mix(.45,1.,bare):m==5?.7:1.);N=normalize(N+(T*st.x+B*st.y)*iv*1.1);
  float run=texture(uNoise,vec2(q.x*.55,q.y*.028)).g,up=lie||an.y>.3?1.:0.,mk=b.a;if(m<2)mk=mix(1.,mk,bare); // paint and plaster come off here and there, not everywhere
  alb*=b.r*2.*mix(vec3(1.05,1.,.94),vec3(.94,1.,1.06),no.g)*(.80+.40*big);if(m==10||m==11||m==7)alb*=mix(vec3(1.12,1.,.84),vec3(.92,1.,1.10),smoothstep(.35,.65,b.r));
  alb=mix(BJ[m]*(.5+b.r),alb,mk);metal*=mk;rough=mix(.92,clamp(rough+(b.r-.5)*-.15,.05,1.),mk);
  float wash=(1.-up)*smoothstep(.50,.70,run)*(m==5?.22:.30);alb*=mix(vec3(1.),vec3(.62,.60,.56),wash);                                   // dark runs under edges where rain comes down
  if(m==5)alb=mix(alb,vec3(.17,.065,.025)*(.6+b.r),smoothstep(.60,.72,run*.55+big*.5)*.75);                                              // sheets rust in runs
  float foot=lie?0.:(1.-up)*(1.-smoothstep(.05,1.05,vO.y+(no.r-.5)*.9));alb=mix(alb,mix(vec3(.115,.085,.058),vec3(.060,.070,.030),no2.g)*(.55+.9*b.r),foot*.72);rough=mix(rough,.95,foot); // splashed earth and green near the ground
  float moss=up*(m==5?0.:m==11?.6:1.)*smoothstep(.54,.68,big*.6+no2.b*.45-(b.r-.5)*.25);alb=mix(alb,vec3(.062,.074,.022)*(.5+b.r),moss*.55);rough=mix(rough,.95,moss);
  alb=mix(alb,alb*1.10+.012,up*(1.-moss)*.6);ao*=mix(.62,1.,b.a);}
#endif
#endif
void main(){
  if(uClip.y>.5&&(vP.y-uClip.x)*uClip.z<0.) discard;
  vec3 N=normalize(vN),V=normalize(uCam-vP); int k=int(vX.z+.5); vec3 alb=vC.rgb*vC.rgb; float rough=vX.x,metal=vX.y,ao=vC.a; vec3 em=vec3(0.); float sss=0.;
#ifdef ROAD
  if(dot(N,V)<0.)N=-N;
#endif
  vec3 ox=dFdx(vO),oy=dFdy(vO); vec4 mb=mapB(vP.xz); float sun=mix(1.,mb.b,uInMap);
#ifdef ROCK
  vec3 an=abs(N);vec2 q=an.y>.6?vO.xz:(an.x>an.z?vO.zy:vO.xy);vec4 ta=texture(uGA,vec3(q*.42,3.)),tn=texture(uGN,vec3(q*.42,3.));alb=ta.rgb*ta.rgb*1.05;rough=tn.z;
  {float rw=winW(vP.xz);vec4 g2=land4(vP.xz,2.,rw);float dry=smoothstep(.12,.5,g2.b),st=texture(uNoise,vec2(vP.y*.32,vO.x*.03)).r; // sandstone with its beds in the desert, moss on the shady tops in the woods
    alb=mix(alb,dot(alb,vec3(.34))*mix(vec3(2.7,1.62,.92),vec3(3.2,2.25,1.42),smoothstep(.35,.65,st)),dry);
    float wood=texture(uFar,vec3((vP.xz+2.)/8192.,3.)).b;float ms=smoothstep(.35,.75,N.y*.6+(texture(uNoise,q*.6).g-.5)*.9+(1.-mb.b)*.2)*smoothstep(.10,.35,wood+g2.g*.5)*(1.-dry);alb=mix(alb,vec3(.055,.075,.022)*(.6+.9*ta.a),ms*.85);rough=mix(rough,.95,ms);}ao*=tn.w*mix(.6,1.,mb.g);
  N=normalize(N+vec3(tn.x-.5,0.,tn.y-.5)*.7);float sn=smoothstep(.52,.72,N.y+(texture(uNoise,vP.xz*.25).r-.5)*.5)*smoothstep(.04,.14,land4(vP.xz,1.,winW(vP.xz)).r);vec4 s0=texture(uGA,vec3(vP.xz*.25,0.));alb=mix(alb,s0.rgb*s0.rgb,sn);rough=mix(rough,.65,sn);sss=sn;
#else
  vec3 no=texture(uNoise,vO.zy*.55+vO.x*.13).rgb,no2=texture(uNoise,vO.xz*.45).rgb; float coat=0.; vec3 N0=N; float dc=length(vP-uCam);
  float water=0.; bool lens=k>=3&&k<=7; vec2 lu=vC.rg*2.-1.; float core=0.,cell=1.; // lamps and panes carry their place on the part in place of a colour
  if(k==1){alb=uPaint.rgb;coat=1.;if(uPaint.a>1.5)alb=mix(alb,vec3(.60,.59,.55),step(.94,vO.y));else if(uPaint.a>.5){metal=.45;rough=.34;alb*=1.6-.7*(1.-max(dot(N,V),0.));}
    alb*=mix(.50,1.,smoothstep(.02,.30,ao));ao=mix(ao,1.,.30);}   // gaps between panels go dark
  if(k==2)alb=vec3(.0006,.0009,.0010);
  if(k==0&&metal>.9&&vC.r>.58){metal=1.;rough=.07;alb=vec3(.70,.72,.74);coat=-1.;}   // chrome
  {vec3 nx=dFdx(vN),ny=dFdy(vN);rough=sqrt(rough*rough+min(.45,1.5*(dot(nx,nx)+dot(ny,ny))));}   // edges thinner than a pixel are dull, or they show as bright dashes
  if(k==9&&uNoSnow>.5)discard;if(k==9){vec4 s0=texture(uGA,vec3(vO.xz*.25,0.));alb=s0.rgb*s0.rgb;sss=1.;rough=.7;}
  if(lens){ // a lamp is a glass cover with a hollow bowl behind it: look through the cover to a point on the bowl
    float hb=floor(vC.b*255.+.5);vec2 hs=vec2(floor(hb/16.)+1.,mod(hb,16.)+1.)*.02;vec3 l=LOCAL(V);float side=abs(l.z)>.05?sign(l.z):1.;
    vec2 q=lu;if(k!=5)q-=clamp(l.xy/max(abs(l.z),.30)*.7,-1.2,1.2)*min(.055,min(hs.x,hs.y)*1.1)/hs;
    vec2 e=abs(q);float wall=smoothstep(.80,1.12,max(e.x,e.y)),rr=length(q*hs)/min(hs.x,hs.y);core=smoothstep(.46,.10,rr);
    if(k==3||k==7){float fl=sin(q.x*hs.x*420.)*.16*(1.-smoothstep(5.,11.,dc));N=normalize(WORLD(vec3(-q.x*1.05+fl,-q.y*1.05,side)));alb=mix(vec3(.80,.82,.85),vec3(.03),wall*.85);metal=1.-wall;rough=.13;ao*=1.-.55*wall;
      float bulb=smoothstep(.34,.24,rr);alb=mix(alb,vec3(.30,.31,.33),bulb*.7);ao*=1.-.6*smoothstep(.06,.0,abs(rr-.36));
      float look=clamp(l.z*side,0.,1.);look*=look;em=k==3?vec3(1.,.93,.80)*uLampOn.x:vec3(.92,.96,1.)*uBar;em*=(core*24.*look+exp(-rr*rr*1.1)*2.4*(.35+.65*look)*(1.+2.*fl)+.22)*(1.-.75*wall);}
    else{vec2 c=fract(q*hs*62.)-.5;float f=1.-smoothstep(3.5,9.,dc);cell=mix(1.,1.35-1.5*dot(c,c)*2.,f);N=normalize(N+WORLD(vec3(c*.55*f,0.)));float gl=exp(-dot(q,q)*1.3);
      vec3 tint=k==4?vec3(.34,.006,.004):k==5?vec3(.60,.17,.010):vec3(.62,.64,.66);alb=tint*(.45+.55*gl)*cell*(1.-.6*wall);rough=.30;
      if(k==4)em=vec3(1.,.022,.012)*(uLampOn.z*(.10+.55*gl)+uLampOn.y*(.8+3.2*gl))*cell+vec3(1.,.20,.09)*core*(uLampOn.y*8.+uLampOn.z*.6);
      if(k==5)em=vec3(1.,.33,.02)*uLampOn.x*(.06+.28*gl)*cell;
      if(k==6)em=vec3(1.,.97,.92)*uLampOn.w*(.3+1.3*gl+core*8.)*cell;}
    coat=1.;}
#ifndef SELF
  if(k>=20&&k<32)wall(k-20,ox,oy,no,no2,N,alb,rough,metal,ao);
#endif
  if(k==13)em=vec3(1.,.74,.42)*max(0.,uLitP.x)*9.;
  if(k==14&&uHC.r>0.){vec3 t=vP-uHP[0];float r2=dot(t,t),r=sqrt(r2);em+=alb*uHC*beam(t,r)*4./(6.+r2*.10)*max(dot(N,V),0.);}   // foil that throws lamp light back
  if(k==8){float on=.10+.90*clamp(uLitP.x,0.,1.);vec2 r8=fract((abs(vN.x)>.6?vO.zy:vO.xy)*vec2(.9,1.));em=vec3(1.,.55,.21)*(.55+.45*r8.y)*1.25*on;alb=mix(vec3(.05,.06,.07),alb*.6,on);rough=.12;}
  if(k==11)em=vec3(.020,.046,.055)*step(.001,uLampOn.x);
  bool cabin=k>=10&&k<13; bool in_=k==2&&dot(N,V)<0.;if(in_)N=-N;
  // dirt climbs from the sills, snow sits on what faces up
  float aw=min(length(vO.zy-uArch.xz),length(vO.zy-uArch.yz)),arch=uTurn>0.?0.:1.-smoothstep(uArch.w*.95,uArch.w*1.9,aw);
  float low=clamp(.62-vO.y*.95+uTurn+arch*.45,0.,1.4); float pat=no.r*.55+no.g*.35+no2.b*.2;
  if(uDirt.x+uDirt.y>.02&&!cabin){vec2 fi=texture(uNoise,vO.zy*vec2(2.9,2.1)+vO.x*vec2(.9,1.7)).rg;pat=pat*.5+fi.r*.35+fi.g*.20;}
  float md=cabin?0.:smoothstep(.0,.35,uDirt.x*(low*1.25+.25)*vX.w-pat*.72+.05)*vX.w; md*=k==2?.75:1.;
  if(!cabin&&!lens){float dust=clamp(uDirt.x*(low*.9+.12)*vX.w,0.,1.)*(1.-md)*.45*(k==2?.5:1.);alb=mix(alb,vec3(.105,.075,.050),dust*(.7+.6*no.g));rough=mix(rough,.8,dust);coat*=1.-dust;metal*=1.-dust;}
  // road dust: a thin even film, thick low down and behind the wheels, thin on top, wiped off the edges; rain turns it dark
  float du=0.;if(uDust.w>.004&&!cabin){float up1=smoothstep(.5,.95,vN.y);du=uDust.w*clamp(low*.95+.16+up1*.22,0.,1.)*(.62+.55*no.g+.25*(no2.r-.5))*(1.-md)*min(1.,vX.w+.25)*(k==2?.40:lens?.45:1.);du=clamp(du,0.,.80)*(1.-.6*uWx.y);
    alb=mix(alb,uDust.rgb*uDust.rgb*1.15,du);rough=mix(rough,.92,min(1.,du*1.5));coat*=1.-min(1.,du*1.25);metal*=1.-du;em*=1.-.4*du;}
  vec3 mc=mix(vec3(.215,.142,.086),vec3(.085,.053,.031),clamp(no.b*.7+max(uDirt.z,uWx.y)*.7,0.,1.)); alb=mix(alb,mc,md); rough=mix(rough,mix(.88,.4,uDirt.z),md); metal*=1.-md; coat*=1.-md; em*=1.-.75*md;
  float up=smoothstep(.35,.9,vN.y),sd=cabin?0.:smoothstep(.0,.30,uDirt.y*(low*.95+up*.55+.1)*min(1.,vX.w+.2)-pat*.62+.04)*(k==2?.45:1.)*(k==3||k==7?.2:1.);
  alb=mix(alb,vec3(.80,.85,.93),sd); rough=mix(rough,.8,sd); metal*=1.-sd; coat*=1.-sd; sss=max(sss,sd*.7);
  if(uDirt.z>.01&&uWx.y<.3&&!cabin&&k!=2){float ww=uDirt.z*(1.-sd);alb*=1.-.30*ww*(1.-max(coat,0.));rough=mix(rough,min(rough,.24),ww*.7);}   // still wet from a ford
#endif
#ifndef ROCK
  // worn paint and metal: rubbed edges, scratches along the body, rust in the seams; seats and rubber get a grain
  if(k<=1&&coat>=0.){float wn=no.b*.6+no2.g*.4,sc=texture(uNoise,vec2(vO.z*.9,vO.y*7.+vO.x*3.)).r;float rub=(1.-md)*(1.-sd);
    if(k==1){float w=smoothstep(.70,.80,sc)*smoothstep(.45,.65,wn)*.35*rub;alb=mix(alb,alb*.55+vec3(.10),w);rough=mix(rough,.55,w);coat*=1.-w;float rs=smoothstep(.66,.78,wn)*(1.-smoothstep(.35,.8,ao))*.7*rub;alb=mix(alb,vec3(.11,.045,.018),rs);rough=mix(rough,.85,rs);coat*=1.-rs;}
    else{vec2 g=vec2(texture(uNoise,vO.zy*2.6+vO.x).r-.5,texture(uNoise,vO.xz*2.6+vO.y).g-.5);N=normalize(N+(vec3(g.x,0.,g.y)*.30)*(1.-metal*.6)*(1.-smoothstep(6.,22.,length(vP-uCam))));rough=clamp(rough+(wn-.5)*.28,.05,1.);alb*=.86+.28*wn;}}
  if(k==10){ // seats: a fine grain, creases, and rubbed lighter where people sit and climb in
    vec2 q=vO.zy*vec2(1.,.8)+vO.x*vec2(.9,.35);float g=texture(uNoise,q*7.).g,c=texture(uNoise,q*1.9+.3).r,b=texture(uNoise,vO.xz*1.1).b;float w=smoothstep(.46,.72,c*.6+b*.4)*smoothstep(.3,.8,ao);float cr=smoothstep(.035,.0,abs(texture(uNoise,q*3.1).r-.5))*(.25+.75*w);
    alb=mix(alb,alb*2.1+vec3(.018,.014,.010),w*.6);alb*=(.82+.36*g)*(1.-.45*cr);rough=clamp(mix(rough,.34,w*.6)+(g-.5)*.22,.1,1.);N=normalize(N+(vec3(g,c,b)-.5)*.10);}
  if(k==12){float g=texture(uNoise,vO.xz*9.+vO.y*5.).g;alb*=.88+.24*g;}
  if(!cabin){float rw=uWx.y*(1.-sd);alb*=1.-.22*rw*(1.-coat)*(k==1||k==2?0.:1.);rough=mix(rough,min(rough,.22),rw*.75*(.4+.6*max(N.y,0.)));if(uWx.x>0.&&dc<14.){vec3 rn;if(vN.y>.75&&k!=2){vec2 dn=drops(vO.xz*2.2);rn=vec3(dn.x,0.,dn.y)*.5;}else{rn=runs(vec2(abs(vN.x)>.6?vO.z:vO.x,vO.y));water=rn.z;rn=vec3(rn.xy,0.);rn=abs(vN.x)>.6?rn.zyx:rn;}if(!lens)N=normalize(N+rn*.22);N0=normalize(N0+rn*.22);}}
  {float t=dot(N,V);if(t<.04&&k!=2)N=normalize(N+V*(.04-t));}   // at the very edge a smoothed normal can look away from the eye: those points came out black
  float spark=0.; if(!lens&&!cabin&&k!=2)N0=N; if(k==2)N0=N;
  if(k==1&&dc<7.){float f=(1.-smoothstep(2.5,6.,dc))*max(coat,0.);vec2 q=vN.y*vN.y>.5?vO.xz:(abs(vN.x)>.6?vO.zy:vO.xy);vec3 pl=texture(uNoise,q*8.).rgb-.5;N0=normalize(N+pl*.020*f);
    if(uPaint.a>.5&&uPaint.a<1.5){vec2 fq=q*460.;float fw=max(length(dFdx(fq)),length(dFdy(fq)));float h=hash12(floor(fq));spark=smoothstep(.90,1.,fract(h*5.+dot(V,vec3(5.1,3.7,6.3))))*(1.-smoothstep(.6,1.6,fw))*f;}}
#else
  {float rw=uWx.y*(1.-sn);alb*=1.-.38*rw;rough=mix(rough,.30,rw*.8);}
#endif
  float nl=dot(N,uSunDir),wrap=.4*sss,sh=nl>-wrap?sunShadow(vP,N,sun):0.; vec3 L=uSunCol*sh; vec3 f0=mix(vec3(.04),alb,metal); vec3 da=alb*(1.-metal);
  vec3 am=ambient(N)*ao*mix(1.,mix(.55,1.,mb.g),uInMap); vec3 lsp;
  vec3 col=da*(L*clamp((nl+wrap)/(1.+wrap),0.,1.)*.32+am*.92); 
#ifdef SELF
  if(uTail.w>0.) col+=vec3(0.);
#else
  col+=lamps(vP,N,V,.3*sss,max(rough,.3),f0,da,lsp)+lsp;
#endif
  col+=L*spec(N,V,uSunDir,max(rough,.10),f0)*.32;
  vec3 R=reflect(-V,N);float nv=max(dot(N,V),0.),fr=pow(1.-nv,5.);
  float occ=clamp(ao*1.3-.1,0.,1.);
#ifdef ROCK
  vec3 env=skyRefl(R,rough); if(R.y<0.)env*=.75;
#else
  vec3 env=k==2?vec3(0.):around(R,rough); if(k==2)f0=vec3(0.);
#endif
  col+=env*(f0+(1.-f0)*fr*(1.-rough*.9))*occ;
#ifndef ROCK
  if(k==1||lens){ // clear coat, or the cover glass of a lamp
    vec3 nw=fwidth(vN);float g=max(coat,0.)/(1.+3.*(nw.x+nw.y+nw.z));   // edges thinner than a pixel must not glitter
    float nc=max(dot(N0,V),0.),fc=.045+.955*pow(1.-nc,5.);col*=1.+spark*(k==1?1.5:0.);
    col=mix(col,around(reflect(-V,N0),.035)*mix(.35,1.,smoothstep(.05,.55,ao)),fc*.88*g);col+=L*spec(N0,V,uSunDir,.11,vec3(.04))*.32*g;
  }
#endif
  col+=em; float a=uMask;
#ifndef ROCK
  if(k==2){ // a pane: dark tint, a band along the top of the windscreen, and the surroundings on it, strongest at a slant
    float hb=floor(vC.b*255.+.5);bool mirror=max(floor(hb/16.),mod(hb,16.))<7.;float F=mirror?.75:(in_?.03:.11)+(in_?.25:.90)*fr;float clean=(1.-md)*(1.-sd);
    vec3 re=around(R,.02)*mix(.55,1.,occ);col+=re*F*clean+L*spec(N,V,uSunDir,.09,vec3(.05))*.32*clean;
    float band=smoothstep(.80,.93,vC.g+.012*(no.r-.5))*smoothstep(.25,.45,LOCAL(vN).z)*(mirror?0.:1.);
    float t=in_?.10+.72*band:.34+.52*band;if(water>0.)col+=water*clean*around(vec3(-V.x,.35,-V.z),.3)*.14;
    if(uGlass>0.){a=mix(1.,clamp(1.-(1.-t)*(1.-F)*(1.-.75*md)*(1.-.8*sd)+water*.06,0.,1.),uGlass);oC=vec4(col,a);return;}
  }
#endif
  oC=vec4(fogged(col,vP),a);
}

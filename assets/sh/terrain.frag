in vec3 vP; in float vFine;
layout(location=0) out vec4 oC;
uniform sampler2D uFine; uniform mediump sampler2D uLug,uRefl; uniform vec4 uFineP,uLugP; uniform mediump sampler2DArray uGA,uGN;
uniform vec4 uClip;    // plane height, on, side
uniform vec3 uView;    // 1/width, 1/height, reflection available
uniform float uTime; uniform vec4 uBlob; uniform vec4 uBlobD; // soft contact shade under the truck
uniform int uQ;
bool plain; // Low only: far ground takes its average roughness instead of the full lookup
void lay(float i,vec2 uv,vec2 dx,vec2 dy,out mediump vec4 a,out mediump vec4 n){a=textureGrad(uGA,vec3(uv,i),dx,dy);n=plain?textureLod(uGN,vec3(uv,i),7.):textureGrad(uGN,vec3(uv,i),dx,dy);a.rgb*=a.rgb;}
// one of the ground pictures, w metres wide: shifted from patch to patch so no repeat shows, and near the wheels moved by its own height
vec2 hop,par; vec2 pp,ddx,ddy;
void ground(float i,float k,out mediump vec4 a,out mediump vec4 n){vec2 uv=pp*k+hop,dx=ddx*k,dy=ddy*k;if(par.x!=0.)uv+=par*k*(textureGrad(uGA,vec3(uv,i),dx,dy).a-.7);lay(i,uv,dx,dy,a,n);}
// where two kinds of ground meet the higher one wins, so stones stick out of sand and grass grows ragged into the gravel
// (each height is taken from the middle height of its own picture, so neither kind gains ground on the whole)
const float HM[12]=float[12](0.61,0.5,0.3,0.57,0.71,0.5,0.45,0.55,0.52,0.46,0.16,0.65);
float base; float hb(float w,int i,float h,float under){h-=HM[i];w=uQ<1?w:smoothstep(.22,.78,w+(h-under+base)*3.4*w*(1.-w));if(w>.5)base=HM[i];return w;}
void main(){
  if(uClip.y>.5&&(vP.y-uClip.x)*uClip.z<0.) discard;
  vec2 p=vP.xz; float dist=length(vP-uCam); plain=uQ<1&&dist>45.;
  float ww=winW(p); vec4 Z=land4(p,0.,ww),A=land4(p,1.,ww),B=land4(p,2.,ww),E=land4(p,3.,ww);
  float snow=A.r*.75,mud=A.g,rock=A.b,pack=A.a,ice=smoothstep(.35,.65,B.r),ao=Z.b,sun=Z.a,thaw=B.g,sand=B.b,grass=B.a,tar=E.r,forest=E.b*(1.-ww)*(1.-E.r);
  // across the road (metres from the middle), along it (0..1..0 every 12 m), and what kind it is
  float hwy=(1.-E.a)*step(.2,tar)*ww,sd=hwy>.5?E.g*10.:(E.g-.5)*9.,asd=abs(sd),trk=(1.-E.a)*(1.-tar)*ww,rut=trk*(1.-smoothstep(.18,.44,abs(asd-.82))),mid=trk*(1.-smoothstep(.26,.52,asd)),grv=E.a*pack*(1.-tar)*ww*(1.-smoothstep(2.7,3.1,asd));
  grass=max(grass*(1.-rut),mid*.8*(1.-sand)*(1.-smoothstep(.03,.12,snow)));pack*=1.-mid*.8;mud=max(mud*(1.-mid*.6),rut*.42*(1.-sand)*(1.-smoothstep(.05,.2,snow)));snow*=1.-.45*rut;
  vec2 bn=(Z.rg*2.-1.)*1.5;
  // fine layer: height of ruts and how worked the ground is
  float fw=vFine; vec2 fg=vec2(0.); float churn=0.,press=0.,conv=0.;
  if(fw>0.){vec2 fu=(p*8.+.5)*uFineP.w;float e=uFineP.w;vec2 c=textureLod(uFine,fu,0.).rg;
    float l=textureLod(uFine,fu-vec2(e,0),0.).r,r=textureLod(uFine,fu+vec2(e,0),0.).r,d=textureLod(uFine,fu-vec2(0,e),0.).r,u=textureLod(uFine,fu+vec2(0,e),0.).r;
    float ff=fw*(1.-smoothstep(25.,60.,dist)*.6); fg=vec2(r-l,u-d)*4.*ff; churn=c.g*fw; conv=clamp((c.r-(l+r+d+u)*.25)*14.,-1.,1.)*ff;}
  // tread pattern pressed by the tyre lugs, 3 cm cells
  float lug=0.; vec2 ld=abs(p-uLugP.xy); float lw=(1.-smoothstep(uLugP.z*.75,uLugP.z,max(ld.x,ld.y)))*(1.-smoothstep(9.,20.,dist));
  if(lw>0.){vec2 lu=p*32.*uLugP.w;float e=uLugP.w;float c=textureLod(uLug,lu,0.).r;lug=c*lw;fg+=vec2(textureLod(uLug,lu+vec2(e,0),0.).r-textureLod(uLug,lu-vec2(e,0),0.).r,textureLod(uLug,lu+vec2(0,e),0.).r-textureLod(uLug,lu-vec2(0,e),0.).r)*-.62*lw;}
  vec2 nb=bn-fg; vec3 N=normalize(vec3(nb.x,1.,nb.y));
  vec4 nz=texture(uNoise,p*.021),n2=texture(uNoise,p*.13); float slope=1.-1./sqrt(1.+dot(bn,bn));
  vec2 dx=dFdx(p),dy=dFdy(p);
  // ---- what the ground is made of, built up from the bottom
  pp=p;ddx=dx;ddy=dy;par=vec2(0.);hop=vec2(0.);float close=uQ>0?1.-smoothstep(7.,17.,dist):0.;
  float patchId=floor(nz.a*8.+(hash12(gl_FragCoord.xy)-.5)*.35);hop=patchId*vec2(.37,.61);
  if(close>0.){vec3 v=normalize(uCam-vP);par=-v.xz/max(v.y,.3)*.055*close;}
  mediump vec4 a,n; mediump vec3 alb; mediump vec3 dt; mediump float rough,mao,wet=0.;
  ground(5.,.36,a,n); base=HM[5];float li=5.,lk=.36; vec2 lq=p; alb=a.rgb; dt=vec3(n.xy*2.-1.,a.a); rough=n.z; mao=n.w;
  // big soft patches keep wide fields from looking tiled
  float big=texture(uNoise,p*.0031).a;
  float wg=smoothstep(.25,.62,grass+(nz.g-.5)*.55-tar);
  if(wg>.01){mediump vec4 a2,n1;ground(7.,.40,a2,n1);wg=hb(wg,7,a2.a,dt.z);if(wg>.5){li=7.;lk=.40;}vec3 gc=a2.rgb*1.5*mix(vec3(1.18,1.02,.62),vec3(.74,.92,.60),smoothstep(.35,.65,big*.7+nz.b*.3));alb=mix(alb,gc,wg);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),wg);rough=mix(rough,n1.z,wg);mao=mix(mao,n1.w,wg);}
  float wood=uQ>0&&dist<220.?texture(uFar,vec3((p+2.)/8192.,3.)).b*(1.-pack):0.,wl=smoothstep(.16,.48,wood+(nz.g-.5)*.5)*(1.-tar)*(1.-.5*wg)*.9;
  if(wl>.01){mediump vec4 a2,n1;ground(9.,.45,a2,n1);wl=hb(wl,9,a2.a,dt.z);if(wl>.5){li=9.;lk=.45;}alb=mix(alb,a2.rgb*mix(.75,1.15,nz.b),wl);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),wl);rough=mix(rough,n1.z,wl);mao=mix(mao,n1.w,wl);}
  // ---- grass standing on the ground, for where plants thin out and beyond: their colours and the shade between them
  float gfar=smoothstep(uQ>0?18.:6.,uQ>0?110.:46.,dist)*(1.-smoothstep(.08,.24,pack))*(1.-smoothstep(.01,.06,tar))*(1.-smoothstep(.25,.45,rock+slope*.7))*(1.-smoothstep(.22,.40,sand))*(1.-smoothstep(.02,.12,snow))*(1.-ice);
  if(gfar>.01){float gcov=clamp(.50+grass*.45+thaw*.30+(n2.g-.5)*1.1+(nz.r-.5)*.7,0.,1.)*gfar,gk=smoothstep(.30,.70,nz.b*.55+big*.45);vec3 gt=mix(mix(vec3(.150,.106,.030),vec3(.128,.114,.022),gk),vec3(.104,.082,.022),smoothstep(.30,.60,thaw));gt*=mix(.62,1.22,smoothstep(.25,.75,n2.r*.6+n2.b*.4))*1.75;alb=mix(alb,gt,gcov*.9);dt=mix(dt,vec3(dt.xy*.5,.7),gcov);rough=mix(rough,.95,gcov);mao=mix(mao,.92,gcov);}
  float wa=smoothstep(.22,.60,sand+(nz.r-.5)*.45);
  if(wa>.01){mediump vec4 a2,n1;float cv=clamp(max(churn*1.2,pack),0.,1.);vec2 hp=hop;hop=patchId*vec2(.5,-1./11.);ground(6.,.21,a2,n1);hop=hp;wa=hb(wa,6,a2.a,dt.z);if(wa>.5){li=6.;lk=.21;}vec3 sc=a2.rgb*mix(.86,1.12,big)*mix(vec3(1.),vec3(.88,.86,.84),cv);alb=mix(alb,sc,wa);dt=mix(dt,vec3((n1.xy*2.-1.)*(1.-cv*.8),a2.a),wa);rough=mix(rough,n1.z,wa);mao=mix(mao,mix(n1.w,1.,cv),wa);}
  float pan=uQ>0?wa*smoothstep(.60,.68,big+(nz.r-.5)*.15)*(1.-smoothstep(.01,.05,slope))*(1.-churn)*(1.-pack):0.; // clay flats between the dunes
  if(pan>.01){mediump vec4 a2,n1;ground(11.,.24,a2,n1);alb=mix(alb,a2.rgb*vec3(1.25,1.15,1.),pan);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),pan);rough=mix(rough,n1.z,pan);mao=mix(mao,n1.w,pan);}
  float wp=pack*(1.-tar)*(1.-.75*sand); if(wp>.05){mediump vec4 a2,n1;ground(10.,.50,a2,n1);wp=hb(wp,10,a2.a,dt.z);if(wp>.5){li=10.;lk=.50;}vec3 gv=a2.rgb*.80+vec3(.045,.038,.030);alb=mix(alb,gv,wp);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),wp);rough=mix(rough,.88,wp);mao=mix(mao,n1.w,wp);
    // gravel: two swept tracks, loose stones between and at the edge, damp hollows
    if(grv>.01){float tr=1.-smoothstep(.15,.50,abs(asd-.82));alb*=mix(1.,mix(1.16,.80,tr),grv);dt.xy*=1.-.45*tr*grv;alb=mix(alb,alb*vec3(.55,.50,.45),grv*smoothstep(.56,.70,n2.b*.5+nz.r*.5)*.6);}}
  float broke=(1.-hwy)*smoothstep(3.05,3.75,asd)*ww; float wt=smoothstep(.35,.62,tar-broke*smoothstep(.40,.66,n2.g*.6+n2.r*.4)*.8);
  if(wt>.01){mediump vec4 a2,n1;float ts=hwy>.5?.80:.55;lay(8.,p*ts+hop,dx*ts,dy*ts,a2,n1);wt=hb(wt,8,a2.a+.12,dt.z);if(wt>.5){li=8.;lk=ts;}vec3 tc=a2.rgb*mix(.75,1.2,nz.b);float px=dist*.0011,al=E.b,near1=1.-smoothstep(60.,200.,dist),wear=mix(smoothstep(.34,.60,n2.g*.6+nz.r*.4),smoothstep(.22,.40,n2.g*.6+nz.r*.4),hwy)*ww,ln=0.;
    float nb1=1.;
    if(hwy>.5){ // smooth dark tarmac: solid lines at the edges, broken ones between the lanes, a joint every 12 m, concrete under the barrier
      tc=mix(tc,vec3(dot(tc,vec3(.333)))*vec3(1.,1.,1.03),.6)*.86;ln=1.-smoothstep(.07,.10+px,abs(asd-7.35));ln+=1.-smoothstep(.07,.10+px,abs(asd-1.10));ln+=(1.-smoothstep(.06,.09+px,abs(asd-4.22)))*smoothstep(.60,.64,al);
      tc*=1.-.13*(1.-smoothstep(.25,.75,abs(abs(asd-mix(2.66,5.80,step(4.22,asd)))-.80)));tc*=1.-.5*(1.-smoothstep(.006,.014,min(al,1.-al)))*near1;
      tc=mix(tc,vec3(.24,.235,.22)*(.8+.4*n2.r),1.-smoothstep(.62,.70,asd));nb1=.55;
      float pt=smoothstep(.62,.64,texture(uNoise,p*.011+.37).g);tc*=1.-.28*pt;}
    else{ // an older road: cracks sealed with tar, darker repairs, dashes in the middle
      ln=(1.-smoothstep(.05,.08+px,abs(asd-3.05)))+(1.-smoothstep(.05,.08+px,asd))*smoothstep(.46,.52,al);tc*=1.-.22*(1.-smoothstep(.2,.8,abs(asd-1.5)));
      float pt=smoothstep(.60,.615,texture(uNoise,p*.017).g);tc=mix(tc,tc*.55+.004,pt*.8);nb1=1.-.4*pt;
      if(dist<55.){float c1=texture(uNoise,p*.045+n2.rg*.02).r,c2=texture(uNoise,p*.083+.5).b;float cr=(1.-smoothstep(.004,.013,abs(c1-.5)))*smoothstep(.45,.6,nz.g)+(1.-smoothstep(.004,.012,abs(c2-.47)))*smoothstep(.5,.62,nz.r)*.8;tc*=1.-.62*clamp(cr,0.,1.)*(1.-smoothstep(20.,55.,dist));}}
    float whl=1.-smoothstep(.25,.75,hwy>.5?abs(abs(asd-mix(2.66,5.80,step(4.22,asd)))-.80):abs(asd-1.5)); // polished where the wheels run: stones flat, tar gone from their tops
    tc*=1.+whl*(a2.a-.35)*.55;nb1*=1.-.35*whl;a2.a=mix(a2.a,.5,whl*.4);
    float dusty=(hwy>.5?smoothstep(7.2,8.2,asd+(n2.r-.5)*1.4):smoothstep(2.3,3.6,asd+(n2.r-.5)*1.7))*(.75-.5*a2.a);tc=mix(tc,mix(vec3(.145,.115,.085),vec3(.42,.30,.17),wa),dusty*.8);
    wear*=smoothstep(.10,.50,wear*.55+n2.b*.35+(.55-a2.a)*.55); // paint goes first from the tops of the stones
    tc=mix(tc,vec3(.46,.45,.42)*(.80+.25*n2.r),clamp(ln,0.,1.)*wear*.88*near1);alb=mix(alb,tc,wt);dt=mix(dt,vec3((n1.xy*2.-1.)*nb1,a2.a),wt);rough=mix(rough,mix(n1.z,.62,hwy*.6),wt);mao=mix(mao,mix(n1.w,1.,hwy*.5),wt);}
  float wm=smoothstep(.12,.55,mud+(nz.r-.5)*.5)*(1.-.9*wt);
  if(wm>.01){mediump vec4 a2,n1;ground(2.,.30,a2,n1);wm=hb(wm,2,a2.a,dt.z);if(wm>.5){li=2.;lk=.30;} float crk=uQ>0?(1.-smoothstep(.12,.34,thaw+churn*.6+uWx.y))*smoothstep(.45,.6,nz.b*.5+nz.a*.5):0.; if(crk>.01){mediump vec4 a3,n3;ground(11.,.30,a3,n3);a2=mix(a2,vec4(a3.rgb*.62,.6+.4*a3.a),crk);n1=mix(n1,n3,crk);} wet=clamp(thaw*.7+churn*.6+(.45-a2.a)*1.2,0.,1.)*wm; alb=mix(alb,a2.rgb*(1.-.35*wet),wm);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),wm);rough=mix(rough,n1.z-.45*wet,wm);mao=mix(mao,n1.w,wm);}
  float gr=uQ>0?smoothstep(.05,.24,rock+slope*.35+(nz.r-.5)*.22)*(1.-tar)*(1.-pack):0.; // loose stones around rock and below steep ground
  if(gr>.01&&dist<260.){mediump vec4 a2,n1;ground(10.,.38,a2,n1);gr=hb(gr,10,a2.a,dt.z);if(gr>.5){li=10.;lk=.38;}a2.rgb=mix(a2.rgb,a2.rgb*vec3(1.55,1.12,.72),wa);alb=mix(alb,a2.rgb,gr);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),gr);rough=mix(rough,n1.z,gr);mao=mix(mao,n1.w,gr);wet*=1.-gr;}
  float wr=smoothstep(.25,.6,rock+slope*.8+(nz.g-.5)*.4);
  if(wr>.01){mediump vec4 a2,n1;vec3 an=abs(N);vec2 q=an.x>an.z?vec2(p.y,vP.y):vec2(p.x,vP.y);vec2 ru=mix(p,q,step(.5,slope*2.))*.22;lay(3.,ru,dFdx(ru),dFdy(ru),a2,n1);wr=hb(wr,3,a2.a,dt.z);if(wr>.5){li=3.;lk=.22;lq=ru/.22;}alb=mix(alb,mix(a2.rgb,dot(a2.rgb,vec3(.34))*mix(vec3(2.6,1.6,.95),vec3(3.1,2.2,1.4),smoothstep(.4,.6,texture(uNoise,vec2(vP.y*.05,.3)).r)),smoothstep(.12,.5,sand)),wr);dt=mix(dt,vec3(n1.xy*2.-1.,a2.a),wr);rough=mix(rough,n1.z,wr);mao=mix(mao,n1.w,wr);wet*=1.-wr;}
  float grit=n2.r*.6+nz.b*.4;
  float left=snow*(1.-.55*churn); float ws=smoothstep(.012,.075,left+(grit-.5)*.085-max(0.,a.a-.6)*.03); ws*=1.-ice*(1.-smoothstep(.02,.09,snow+(grit-.55)*.12));
  float sss=0.; float hard=clamp(max(pack*.95,churn*1.25),0.,1.);
  if(ws>.01){mediump vec4 a0,n0,a1,n1;ground(0.,.25,a0,n0);
    if(hard>.02){ground(1.,.55,a1,n1);a0=mix(a0,a1,hard);n0=mix(n0,n1,hard*.8);a0.rgb*=mix(vec3(1.),vec3(.86,.85,.84),hard*smoothstep(.2,.02,snow));}
    // low ground stains the snow
    a0.rgb=mix(a0.rgb,a0.rgb*vec3(.62,.50,.38),clamp(thaw*1.4+mud*.8,0.,.75)*hard);
    alb=mix(alb,a0.rgb,ws);dt=mix(dt,vec3(n0.xy*2.-1.,a0.a),ws);rough=mix(rough,n0.z,ws);mao=mix(mao,mix(1.,n0.w,.6),ws);sss=ws*(1.-.45*hard);wet*=1.-ws;}
  if(ws>.5){li=hard>.5?1.:0.;lk=hard>.5?.55:.25;lq=p;}
  float wi=ice*(1.-ws); vec3 deep=vec3(0.);
  vec3 V=normalize(uCam-vP);
  if(wi>.01){mediump vec4 a2,n1;vec2 iu=p*.085;lay(4.,iu,dx*.085,dy*.085,a2,n1);
    vec2 par=-V.xz/max(V.y,.12)*.10;vec4 a3=textureGrad(uGA,vec3(iu*1.0+par*.085*3.,4.),dx*.085,dy*.085);a3.rgb*=a3.rgb;
    vec3 c=mix(a2.rgb,max(a2.rgb,a3.rgb*.55),.8);float scr=churn*.5+smoothstep(.62,.8,n2.b)*.12;c=mix(c,vec3(.55,.62,.68),scr);
    alb=mix(alb,c,wi);rough=mix(rough,clamp(n1.z*.55+scr*.35+snow*2.,.05,.8),wi);dt=mix(dt,vec3((n1.xy*2.-1.)*.35,.5),wi);mao=mix(mao,1.,wi);}
  // close by, the same ground once more, nearly five times finer: grains on the stones and crumbs on the earth
  if(uQ>1&&dist<8.&&wi<.5){float fd=1.-smoothstep(3.,8.,dist),fk=lk*(li>6.5&&li<9.5&&li!=8.?2.3:4.7);vec2 fu=lq*fk+.31;mediump vec4 f=textureGrad(uGN,vec3(fu,li),dFdx(lq)*fk,dFdy(lq)*fk);dt.xy+=(f.xy*2.-1.)*.6*fd;alb*=mix(1.,.50+.62*f.w,fd);}
  // ---- surface direction with texture detail
  float df=1.-smoothstep(30.,140.,dist)*.75;
  float dk=(.55+.40*close)*df;N=normalize(vec3(nb.x+dt.x*dk,1.,nb.y+dt.y*dk));
  // forest seen from far away
  float wf=smoothstep(.12,.5,forest+(n2.a-.5)*.3+(nz.r-.5)*.5)*.85; if(wf>.01){vec3 fc=mix(mix(vec3(.030,.050,.028),vec3(.17,.095,.022),smoothstep(.5,.75,big)*.6),vec3(.16,.20,.23),clamp(snow*4.,0.,1.));alb=mix(alb,fc,wf);sss*=1.-wf;rough=mix(rough,.95,wf);ao*=1.-.25*wf;}
  ao*=mix(1.,mao,df); ao*=1.-.35*clamp(-conv,0.,1.); ao*=1.-lug*.28;
  {vec2 q=p-uBlob.xy;float l=dot(q,uBlobD.xy)/uBlob.z,s=(q.x*uBlobD.y-q.y*uBlobD.x)/uBlob.w;ao*=1.-uBlobD.z*(1.-smoothstep(.45,1.25,length(vec2(l,s))));}
  // rain: everything darkens and shines, and water stands where the ground is level or rutted
  float pud=0.; {float rw=uWx.y*(1.-ws)*(1.-wi)*(1.-wf);if(rw>.01){float open=1.-.45*wa;alb*=1.-.42*rw*open;wet=max(wet,rw*(.45+.35*wt+.2*pack)*open);
    float lv=smoothstep(.10,.02,length(nb))*(1.-wa)*(1.-smoothstep(.1,.4,wr));float pn=n2.a*.45+nz.r*.35+.2*texture(uNoise,p*.047).g+max(-conv,0.)*.30+churn*.10+.06*pack-.05*wg;pud=smoothstep(.54-.13*rw,.62-.13*rw,pn)*max(lv,.8*churn*(1.-wa))*rw*(1.-smoothstep(70.,190.,dist));
    if(pud>.01){vec2 rp=dist<28.?drops(p)*(1.-dist/28.)*.16:vec2(0.);N=normalize(mix(N,vec3(rp.x,1.,rp.y),pud));alb=mix(alb,alb*.38,pud);rough=mix(rough,.06,pud);wet=max(wet,pud);ao=mix(ao,1.,pud*.5);}}}
  float nl=dot(N,uSunDir); float sh=nl>0.||sss>.01?sunShadow(vP,N,sun):0.; vec3 L=uSunCol*sh;
  vec3 f0=vec3(.028+.02*wet+.01*wi); rough=clamp(mix(rough,mix(.16,.06,pud),wet*.8),.05,1.);
  // light goes into snow and comes out bluer a little further on
  float wrap=.45*sss; vec3 dif=L*mix(vec3(max(nl,0.)),pow(vec3(clamp((nl+wrap)/(1.+wrap),0.,1.)),vec3(1.35,1.12,.92)),sss);
  float thin=sss*(.35+.65*clamp(conv*1.5+.2,0.,1.)); float back=pow(clamp(dot(V,-uSunDir)*.5+.5,0.,1.),4.);
  dif+=L*thin*back*vec3(.34,.30,.36)*(.4+.6*clamp(1.-nl*2.,0.,1.));
  vec3 amb=ambient(N)*ao; amb+=sss*ao*ambient(vec3(0.,1.,0.))*vec3(.03,.06,.12);
  vec3 lsp; vec3 col=alb*(dif/PI*PI*.32+amb*.92)+lamps(vP,N,V,.35*sss,max(rough,.25),f0,alb,lsp)+lsp*(1.-.6*sss);
  float nv=max(dot(N,V),0.),fr=pow(1.-nv,5.);
  vec3 R=reflect(-V,N);
  vec3 sp=L*spec(N,V,uSunDir,max(rough,.12),f0)*.32;
  vec3 env=skyRefl(vec3(R.x,abs(R.y),R.z),rough)*ao;
  float fres=mix(f0.x,1.,fr*(1.-rough*.85));
  if(wi>.01){vec2 su=gl_FragCoord.xy*uView.xy;vec3 fn=normalize(vec3(N.x*.35,1.,N.z*.35));float nf=max(dot(fn,V),0.);float ff=.045+.955*pow(1.-nf,5.);
    vec3 mr=uView.z>.5?textureLod(uRefl,clamp(su+N.xz*vec2(.05,.10),.002,.998),clamp((rough-.05)*5.,0.,3.)).rgb:env;
    env=mix(env,mr,wi);fres=mix(fres,clamp(ff*1.35,0.,.95)*(1.-rough*.75),wi);}
  col=col*(1.-fres)+env*fres+sp;
  // glitter: tiny crystals that catch the sun or the lamps
  if(ws>.3&&dist<(uQ<1?12.:26.)){vec2 gp=p*70.;vec2 gi=floor(gp);float h=hash12(gi);if(h>.965){vec3 gn=normalize(vec3(hash12(gi+7.)-.5,.55,hash12(gi+13.)-.5));float t=pow(max(dot(reflect(-V,gn),uSunDir),0.),60.);vec3 hl=normalize(uHP[0]-vP);float t2=pow(max(dot(reflect(-V,gn),hl),0.),50.)*(uHC.r>0.?1.:0.)*beam(vP-uHP[0],length(vP-uHP[0]))/(1.+.02*dot(vP-uHP[0],vP-uHP[0]));vec2 gf=fract(gp)-.5;float dd=smoothstep(.45,.1,length(gf));col+=(t*L*1.6+t2*vec3(1.6))*dd*(1.-dist/26.)*ws*(1.-hard*.6);}}
  oC=vec4(fogged(col,vP),1.);
}

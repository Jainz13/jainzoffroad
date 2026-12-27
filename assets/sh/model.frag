in vec3 vP,vN,vO; in vec4 vC,vX; layout(location=0) out vec4 oC;
uniform vec4 uPaint; uniform vec4 uDirt; // mud, snow, wet, frost
uniform vec4 uLampOn; // headlamps, brake, tail, reverse
uniform float uNoSnow,uBar,uMask,uInMap,uTurn,uGlass; uniform vec4 uClip; uniform sampler2DArray uGA,uGN;
void main(){
  if(uClip.y>.5&&(vP.y-uClip.x)*uClip.z<0.) discard;
  vec3 N=normalize(vN),V=normalize(uCam-vP); int k=int(vX.z+.5); vec3 alb=vC.rgb*vC.rgb; float rough=vX.x,metal=vX.y,ao=vC.a; vec3 em=vec3(0.); float sss=0.;
  vec4 mb=mapB(vP.xz); float sun=mix(1.,mb.b,uInMap);
#ifdef ROCK
  vec3 an=abs(N);vec2 q=an.y>.6?vO.xz:(an.x>an.z?vO.zy:vO.xy);vec4 ta=texture(uGA,vec3(q*.42,3.)),tn=texture(uGN,vec3(q*.42,3.));alb=ta.rgb*ta.rgb*1.05;rough=tn.z;ao*=tn.w*mix(.6,1.,mb.g);
  N=normalize(N+vec3(tn.x-.5,0.,tn.y-.5)*.7);float sn=smoothstep(.52,.72,N.y+(texture(uNoise,vP.xz*.25).r-.5)*.5);vec4 s0=texture(uGA,vec3(vP.xz*.25,0.));alb=mix(alb,s0.rgb*s0.rgb,sn);rough=mix(rough,.65,sn);sss=sn;
#else
  vec3 no=texture(uNoise,vO.zy*.55+vO.x*.13).rgb,no2=texture(uNoise,vO.xz*.45).rgb; float coat=0.;
  if(k==1){alb=uPaint.rgb;coat=1.;if(uPaint.a>1.5)alb=mix(alb,vec3(.60,.59,.55),step(.94,vO.y));else if(uPaint.a>.5){metal=.55;rough=.30;alb*=1.25;}}
  {vec3 nx=dFdx(vN),ny=dFdy(vN);rough=sqrt(rough*rough+min(.45,1.5*(dot(nx,nx)+dot(ny,ny))));}   // edges thinner than a pixel are dull, or they show as bright dashes
  if(k==9&&uNoSnow>.5)discard;if(k==9){vec4 s0=texture(uGA,vec3(vO.xz*.25,0.));alb=s0.rgb*s0.rgb;sss=1.;rough=.7;}
  if(k==3){em=vec3(1.,.93,.80)*uLampOn.x*14.;}
  if(k==7){em=vec3(.92,.96,1.)*uBar*16.;}
  if(k==4){em=vec3(1.,.02,.01)*(uLampOn.z*.9+uLampOn.y*5.);}
  if(k==5){em=vec3(1.,.35,.02)*(uLampOn.x*.35);}
  if(k==6){em=vec3(1.)*uLampOn.w*3.;}
  if(k==8){em=vec3(1.,.52,.18)*2.6;}
  if(k==11)em=vec3(.020,.046,.055)*uLampOn.x;
  bool cabin=k>=10; if(k==2)N*=dot(N,V)<0.?-1.:1.;
  // dirt climbs from the sills, snow sits on what faces up
  float low=clamp(.62-vO.y*.95+uTurn,0.,1.3); float pat=no.r*.55+no.g*.35+no2.b*.2;
  float md=cabin?0.:smoothstep(.0,.35,uDirt.x*(low*1.25+.25)*vX.w-pat*.72+.05)*vX.w; md*=k==2?.75:1.;
  vec3 mc=mix(vec3(.115,.070,.040),vec3(.055,.034,.020),no.b+uDirt.z*.4); alb=mix(alb,mc,md); rough=mix(rough,mix(.88,.4,uDirt.z),md); metal*=1.-md; coat*=1.-md; em*=1.-.75*md;
  float up=smoothstep(.35,.9,vN.y),sd=cabin?0.:smoothstep(.0,.30,uDirt.y*(low*.95+up*.55+.1)*min(1.,vX.w+.2)-pat*.62+.04)*(k==2?.45:1.)*(k==3||k==7?.2:1.);
  alb=mix(alb,vec3(.80,.85,.93),sd); rough=mix(rough,.8,sd); metal*=1.-sd; coat*=1.-sd; sss=max(sss,sd*.7);
#endif
#ifndef ROCK
  // worn paint and metal: rubbed edges, scratches along the body, rust in the seams; seats and rubber get a grain
  if(k<=1){float wn=no.b*.6+no2.g*.4,sc=texture(uNoise,vec2(vO.z*.9,vO.y*7.+vO.x*3.)).r;float rub=(1.-md)*(1.-sd);
    if(k==1){float w=smoothstep(.70,.80,sc)*smoothstep(.45,.65,wn)*.35*rub;alb=mix(alb,alb*.55+vec3(.10),w);rough=mix(rough,.55,w);coat*=1.-w;float rs=smoothstep(.66,.78,wn)*(1.-smoothstep(.35,.8,ao))*.7*rub;alb=mix(alb,vec3(.11,.045,.018),rs);rough=mix(rough,.85,rs);coat*=1.-rs;}
    else{vec2 g=vec2(texture(uNoise,vO.zy*2.6+vO.x).r-.5,texture(uNoise,vO.xz*2.6+vO.y).g-.5);N=normalize(N+(vec3(g.x,0.,g.y)*.30)*(1.-metal*.6)*(1.-smoothstep(6.,22.,length(vP-uCam))));rough=clamp(rough+(wn-.5)*.28,.05,1.);alb*=.86+.28*wn;}}
  if(k==10){ // seats: a fine grain, creases, and rubbed lighter where people sit and climb in
    vec2 q=vO.zy*vec2(1.,.8)+vO.x*vec2(.9,.35);float g=texture(uNoise,q*7.).g,c=texture(uNoise,q*1.9+.3).r,b=texture(uNoise,vO.xz*1.1).b;float w=smoothstep(.46,.72,c*.6+b*.4)*smoothstep(.3,.8,ao);float cr=smoothstep(.035,.0,abs(texture(uNoise,q*3.1).r-.5))*(.25+.75*w);
    alb=mix(alb,alb*2.1+vec3(.018,.014,.010),w*.6);alb*=(.82+.36*g)*(1.-.45*cr);rough=clamp(mix(rough,.34,w*.6)+(g-.5)*.22,.1,1.);N=normalize(N+(vec3(g,c,b)-.5)*.10);}
  if(k==12){float g=texture(uNoise,vO.xz*9.+vO.y*5.).g;alb*=.88+.24*g;}
  if(!cabin){float rw=uWx.y*(1.-sd);alb*=1.-.22*rw*(1.-coat)*(k==1||k==2?0.:1.);rough=mix(rough,min(rough,.22),rw*.75*(.4+.6*max(N.y,0.)));if(uWx.x>0.&&length(vP-uCam)<14.){vec2 q=vN.y>.5?vO.xz:(abs(vN.x)>.5?vO.zy:vO.xy);N=normalize(N+vec3(drops(q*2.2),0.).xzy*.10);}}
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
  vec3 env=skyRefl(R,rough); float occ=clamp(ao*1.3-.1,0.,1.); if(R.y<0.)env*=.75;
  col+=env*(f0+(1.-f0)*fr*(1.-rough*.9))*occ;
  if(k==1||k==2){
#ifndef ROCK
    vec3 nw=fwidth(vN);float cr=.05+.95*fr;float g=(k==2?1.:coat)/(1.+3.*(nw.x+nw.y+nw.z));   // edges thinner than a pixel must not glitter
col=mix(col,skyRefl(R,.06)*occ,cr*.75*g);col+=L*spec(N,V,uSunDir,.13,vec3(.04))*.32*g;
#endif
  }
  col+=em; float a=uMask;
#ifndef ROCK
  if(uGlass>0.&&k==2){a=mix(1.,clamp(.26+.55*md+.6*sd+.5*fr,0.,1.),uGlass);oC=vec4(col,a);return;}
#endif
  oC=vec4(fogged(col,vP),a);
}

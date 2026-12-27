uniform vec3 uZen,uHor,uGlow; uniform vec4 uSkyP; // cloud amount, stars, sun disc, storm
uniform float uTimeS;
vec3 skyColor(vec3 d,bool detail){
  float h=max(d.y,0.),s=max(dot(d,uSunDir),0.); float az=dot(normalize(d.xz+1e-5),normalize(uSunDir.xz))*.5+.5; az=clamp(az,0.,1.); s=min(s,1.);
  vec3 c=mix(uZen,uHor,exp(-h*4.2)); c=mix(c,uGlow,exp(-h*7.5)*pow(az,2.2)*.85); c+=uGlow*(pow(s,5.)*.16+pow(s,28.)*.45)*(.35+.65*exp(-h*3.));
  c*=.75+.25*smoothstep(-.02,.25,d.y);
  if(d.y>.01){vec2 u=d.xz/(d.y+.16); vec4 a=textureLod(uNoise,u*.055+uTimeS*.00025,0.),b=textureLod(uNoise,u*vec2(.16,.10)+a.rg*.07-uTimeS*.0005,0.);
    float cl=smoothstep(.50,.86,a.a*.62+b.r*.42+b.g*.10+uSkyP.x*.18-.10)*smoothstep(.0,.14,d.y); float lit=.35+.65*pow(az,1.5);
    vec3 cc=mix(uZen*.75+uHor*.50,uGlow*.95+uHor*.42,lit*exp(-h*1.1)); cc*=.70+.62*b.g; c=mix(c,cc,cl*.80*uSkyP.x);}
  float st=uSkyP.w; if(st>.01){ // heavy cloud: broad banks, torn lower edges, light leaking in at the horizon
    float dy=max(d.y,0.);vec2 u=d.xz/(dy*.85+.13),sd2=normalize(uSunDir.xz);float t=uTimeS;
    float n1=textureLod(uNoise,u*.030+t*vec2(.0009,.0004),0.).a,n2=textureLod(uNoise,u*.083+n1*.16+t*vec2(.0021,.0008),0.).r,n3=textureLod(uNoise,u*.24-n1*.2+t*vec2(.0040,.0017),0.).g;
    float ds=n1*.52+n2*.32+n3*.16,up=textureLod(uNoise,(u+sd2*.55)*.030+t*vec2(.0009,.0004),0.).a*.6+textureLod(uNoise,(u+sd2*.3)*.083+n1*.16+t*vec2(.0021,.0008),0.).r*.4;
    float mass=smoothstep(.34,.66,ds),edge=clamp((ds-up)*2.4+.45,0.,1.);vec3 gr=mix(uZen,uHor,.6);
    vec3 cc=gr*(.42+.95*edge)*mix(1.25,.55,mass);cc+=(uGlow*.5+uHor*.5)*exp(-dy*7.)*(.25+.75*pow(az,1.5))*(1.-.55*mass);
    float veil=smoothstep(.42,.60,textureLod(uNoise,vec2(atan(d.z,d.x)*1.9,.12+dy*.35),0.).a)*exp(-dy*9.)*.45;cc*=1.-veil;c=mix(c,cc,st*.97);}
  if(detail){c+=uSunCol*uSkyP.z*(smoothstep(.99955,.9998,s)*6.);
    if(uSkyP.y>0.&&d.y>.05){vec3 q=floor(d*210.);float r=hash12(q.xy+q.z*17.);if(r>.9972){vec3 f=fract(d*210.)-.5;c+=vec3(.8,.9,1.)*uSkyP.y*smoothstep(.35,.0,length(f))*fract(r*977.);}}}
  // far snowy ranges, so the world doesn't end at the last hill
  float ang=atan(d.z,d.x)/6.28318; float r1=.050+.075*textureLod(uNoise,vec2(ang*2.,.31),1.5).a+.022*textureLod(uNoise,vec2(ang*7.,.7),1.).r;
  float r2=.012+.085*textureLod(uNoise,vec2(ang*3.+.4,.83),1.5).a+.018*textureLod(uNoise,vec2(ang*11.,.2),1.).g;
  vec3 hz=mix(uHor,uGlow,pow(az,2.)*.6);
  if(d.y<r1-.012) c=mix(c,mix(uZen*1.5+vec3(.02),hz,.52),smoothstep(r1-.012,r1-.018,d.y));
  if(d.y<r2-.012) c=mix(c,mix(uZen*1.1,hz,.34),smoothstep(r2-.012,r2-.016,d.y));
  return c;
}

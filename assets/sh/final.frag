precision highp float; in vec2 vUV; layout(location=0) out vec4 oC; uniform mediump sampler2D uT,uBloom,uVol,uAO; uniform sampler2D uDepth; uniform vec4 uP; // exposure, bloom, vignette, time
uniform vec4 uG; // saturation, contrast, warmth, grain
uniform vec4 uS; // speed 0..1, ao on, vol texel
float hash12(vec2 p){vec3 p3=fract(vec3(p.xyx)*.1031);p3+=dot(p3,p3.yzx+33.33);return fract((p3.x+p3.y)*p3.z);}
vec3 film(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
#ifdef MOTION
uniform mat4 uIVP,uPVP; uniform vec4 uM; // strength, samples, longest
vec3 streaks(vec4 c){if(c.a<.5)return c.rgb;float z=textureLod(uDepth,vUV,0.).r;vec4 w=uIVP*vec4(vUV*2.-1.,z*2.-1.,1.);w/=w.w;vec4 q=uPVP*vec4(w.xyz,1.);vec2 v=(vUV-(q.xy/q.w*.5+.5))*uM.x;float l=length(v);if(l<.0007)return c.rgb;v*=min(1.,uM.z/l);
  int n=int(uM.y);float j=hash12(gl_FragCoord.xy)-.5;vec3 s=c.rgb;float t=1.;for(int i=0;i<n;i++){vec2 u=vUV+v*((float(i)+.5+j)/float(n)-.5);vec4 k=textureLod(uT,u,0.);float m=k.a;s+=k.rgb*m;t+=m;}return s/t;}
#endif
void main(){
  vec2 c=vUV-.5;vec4 h4=texture(uT,vUV);vec3 h=h4.rgb;
#ifdef MOTION
  h=streaks(h4);
#endif
  if(uS.x>0.){float r=smoothstep(.22,.75,length(c))*uS.x;if(r>.01){vec3 s=h;for(int i=1;i<5;i++)s+=texture(uT,vUV-c*r*.022*float(i)).rgb;h=s/5.;}}   // edges stream at speed
  if(uS.y>.5){vec2 e=uS.zw;float a=(texture(uAO,vUV+e).r+texture(uAO,vUV-e).r+texture(uAO,vUV+vec2(e.x,-e.y)).r+texture(uAO,vUV+vec2(-e.x,e.y)).r)*.25;h*=mix(1.,a,.85);}
  {vec2 e=uS.zw*1.0;vec3 v=texture(uVol,vUV).rgb*.28+(texture(uVol,vUV+e).rgb+texture(uVol,vUV-e).rgb+texture(uVol,vUV+vec2(e.x,-e.y)).rgb+texture(uVol,vUV+vec2(-e.x,e.y)).rgb)*.18;h+=v;}
  h+=texture(uBloom,vUV).rgb*uP.y;
  h*=uP.x;h*=vec3(1.+.06*uG.z,1.,1.-.05*uG.z);
  {float y=dot(h,vec3(.2126,.7152,.0722));h=mix(h,vec3(y),.42*smoothstep(.55,5.,y));h+=.0035*(1.-smoothstep(0.,.10,y));}   // very bright light bleaches to white as on film, instead of turning yellow; the deepest darks keep some detail
  vec3 g=film(h);g=pow(g,vec3(1./2.2));
  // grade: cool shadows, warm highlights, gentle S-curve
  float l=dot(g,vec3(.299,.587,.114));g=mix(vec3(l),g,uG.x);g+=vec3(-.020,.002,.030)*(1.-smoothstep(0.,.45,l))*uG.z;g+=vec3(.030,.010,-.022)*smoothstep(.45,1.,l)*uG.z;g=mix(g,g*g*(3.-2.*g),uG.y);
  g*=1.-uP.z*smoothstep(.28,.95,length(c*vec2(1.12,1.)));g+=(hash12(gl_FragCoord.xy+fract(uP.w)*91.)-.5)*uG.w;
  oC=vec4(g,dot(g,vec3(.299,.587,.114)));
}

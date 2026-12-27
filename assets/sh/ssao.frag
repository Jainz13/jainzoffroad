// how much of the sky the close surroundings hide. All in metres from the camera, never in map metres: there a phone's numbers are too coarse and draw level bands over flat snow
in vec2 vUV; layout(location=0) out vec4 oC; uniform sampler2D uDepth; uniform vec4 uP,uV; precision highp float; // texel x,y, zoom, height by width; half view x,y, near, far
float hash12(vec2 p){vec3 p3=fract(vec3(p.xyx)*.1031);p3+=dot(p3,p3.yzx+33.33);return fract((p3.x+p3.y)*p3.z);}
float far(ivec2 t){float z=texelFetch(uDepth,t,0).r;return uV.z*uV.w/(uV.w-z*(uV.w-uV.z));}
vec3 W(vec2 u){vec2 s=1./uP.xy;ivec2 t=ivec2(clamp(u*s,vec2(0.),s-1.));float d=far(t);return vec3(((vec2(t)+.5)*uP.xy*2.-1.)*uV.xy,-1.)*d;}
void main(){vec3 p=W(vUV);float L=length(p);if(L>70.){oC=vec4(1.);return;}
  // the slope from points a hand apart, not from the next dot: that differs by less than the depth can tell
  float k=max(1.,ceil(.035/L*uP.z/uP.y));vec2 e=uP.xy*k;vec3 a=W(vUV+vec2(e.x,0.))-p,a2=p-W(vUV-vec2(e.x,0.)),b=W(vUV+vec2(0.,e.y))-p,b2=p-W(vUV-vec2(0.,e.y));
  vec3 N=normalize(cross(dot(a,a)<dot(a2,a2)*.5?a:dot(a2,a2)<dot(a,a)*.5?a2:a+a2,dot(b,b)<dot(b2,b2)*.5?b:dot(b2,b2)<dot(b,b)*.5?b2:b+b2));if(dot(N,p)>0.)N=-N;
  float r=.65/L*uP.z,o=0.;float an=hash12(gl_FragCoord.xy)*6.28,low=.12+.0035*L;
  for(int i=0;i<9;i++){float t=(float(i)+.6)/9.;float g=an+float(i)*2.39996;vec2 u=vUV+vec2(cos(g)*uP.w,sin(g))*r*t;vec3 d=W(u)-p;float l=dot(d,d);o+=max(dot(d,N)/sqrt(l+1e-3)-low,0.)/(1.+l*2.2);}
  oC=vec4(vec3(1.-clamp(o/9.*2.1,0.,.85)),1.);}

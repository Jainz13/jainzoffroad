precision highp float; in vec2 vUV; layout(location=0) out vec4 oC; uniform sampler2D uT,uDepth; uniform mat4 uIVP,uPVP; uniform vec4 uP; // strength, samples, max
float hash12(vec2 p){vec3 p3=fract(vec3(p.xyx)*.1031);p3+=dot(p3,p3.yzx+33.33);return fract((p3.x+p3.y)*p3.z);}
void main(){vec4 c=texture(uT,vUV);if(c.a<.5||uP.x<=0.){oC=c;return;}float z=textureLod(uDepth,vUV,0.).r;vec4 w=uIVP*vec4(vUV*2.-1.,z*2.-1.,1.);w/=w.w;vec4 q=uPVP*vec4(w.xyz,1.);vec2 v=(vUV-(q.xy/q.w*.5+.5))*uP.x;float l=length(v);if(l<.0007){oC=c;return;}v*=min(1.,uP.z/l);
  int n=int(uP.y);float j=hash12(gl_FragCoord.xy)-.5;vec3 s=c.rgb;float t=1.;for(int i=0;i<n;i++){vec2 u=vUV+v*((float(i)+.5+j)/float(n)-.5);vec4 k=textureLod(uT,u,0.);float m=k.a;s+=k.rgb*m;t+=m;}oC=vec4(s/t,1.);}

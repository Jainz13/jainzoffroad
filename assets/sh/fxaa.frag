precision highp float; in vec2 vUV; layout(location=0) out vec4 oC; uniform mediump sampler2D uT; uniform vec4 uP;
void main(){vec2 e=uP.xy;vec4 m=texture(uT,vUV);float a=texture(uT,vUV+vec2(-e.x,-e.y)).a,b=texture(uT,vUV+vec2(e.x,-e.y)).a,c=texture(uT,vUV+vec2(-e.x,e.y)).a,d=texture(uT,vUV+e).a;float lo=min(m.a,min(min(a,b),min(c,d))),hi=max(m.a,max(max(a,b),max(c,d)));
  if(hi-lo<max(.035,hi*.09)){oC=vec4(m.rgb,1.);return;}
  // one dark point between bright ones is the edge of something thinner than a pixel: take what is round it, or edges come out dotted
  if(m.a<min(min(a,b),min(c,d))-.05){vec4 q=(texture(uT,vUV+vec2(e.x,0.))+texture(uT,vUV-vec2(e.x,0.))+texture(uT,vUV+vec2(0.,e.y))+texture(uT,vUV-vec2(0.,e.y)))*.25;oC=vec4(mix(m.rgb,q.rgb,.8),1.);return;}
  vec2 g=vec2(-((a+b)-(c+d)),(a+c)-(b+d));float r=max((a+b+c+d)*.03125,.0078125);float k=1./(min(abs(g.x),abs(g.y))+r);g=clamp(g*k,-8.,8.)*e;
  vec3 A=.5*(texture(uT,vUV+g*(1./3.-.5)).rgb+texture(uT,vUV+g*(2./3.-.5)).rgb);vec3 B=A*.5+.25*(texture(uT,vUV-g*.5).rgb+texture(uT,vUV+g*.5).rgb);float l=dot(B,vec3(.299,.587,.114));oC=vec4(l<lo||l>hi?A:B,1.);}

layout(location=0) in vec3 aP; layout(location=1) in vec2 aT; uniform mat4 uVP; out vec3 vP; out vec2 vT; void main(){vP=aP;vT=aT;gl_Position=uVP*vec4(aP,1.);}

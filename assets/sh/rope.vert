layout(location=0) in vec3 aP; uniform mat4 uVP; out vec3 vP; void main(){vP=aP;gl_Position=uVP*vec4(aP,1.);}

precision highp float;
#ifdef TREE
in vec2 vT; uniform mediump sampler2D uBr; void main(){if(texture(uBr,vT).a<.42)discard;}
#else
void main(){}
#endif

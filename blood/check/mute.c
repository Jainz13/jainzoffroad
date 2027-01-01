#include <string.h>
#include <stdlib.h>
typedef unsigned U; static U id=1; long mute_bytes=0, mute_calls=0, mute_allocs=0;
long mute_take(int k){ long*v=k==0?&mute_bytes:k==1?&mute_calls:&mute_allocs; long r=*v; *v=0; return r; }
static void gen(int n,U*o){ for(int i=0;i<n;i++) o[i]=id++; }
void glGenBuffers(int n,U*o){gen(n,o);} void glGenTextures(int n,U*o){gen(n,o);} void glGenFramebuffers(int n,U*o){gen(n,o);} void glGenVertexArrays(int n,U*o){gen(n,o);} void glGenQueries(int n,U*o){gen(n,o);}
U glCreateProgram(void){return id++;} U glCreateShader(U k){return id++;} U glCheckFramebufferStatus(U t){return 0x8CD5;} U glGetError(void){return 0;} int glGetUniformLocation(U p,const char*n){return 1;}
static char scratch[1<<26]; static void take(const void*p,long n){ mute_bytes+=n; mute_calls++; if(p&&n<=(long)sizeof scratch) memcpy(scratch,p,n); }
void glGetShaderiv(U s,U n,int*o){*o=1;} 
void glGetProgramiv(U s,U n,int*o){*o= n==0x8B86?0:1;}
void glGetIntegerv(U n,int*o){*o=0;} void glGetQueryObjectuiv(U q,U n,U*o){*o= n==0x8867?1:3000000;}
static int ps(U f,U t){ int c=f==0x1908?4:f==0x1907?3:f==0x8227?2:1; return c*(t==0x1401?1:t==0x1406?4:2); }
void glTexSubImage2D(U t,int l,int x,int y,int w,int h,U f,U k,const void*p){ take(p,(long)w*h*ps(f,k)); }
void glTexSubImage3D(U t,int l,int x,int y,int z,int w,int h,int d,U f,U k,const void*p){ take(p,(long)w*h*d*ps(f,k)); }
void glTexImage2D(U t,int l,int i,int w,int h,int b,U f,U k,const void*p){ if(p) take(p,(long)w*h*ps(f,k)); }
void glTexImage3D(U t,int l,int i,int w,int h,int d,int b,U f,U k,const void*p){ if(p) take(p,(long)w*h*d*ps(f,k)); }
void glBufferData(U t,long n,const void*p,U u){ if(p) take(p,n); } void glBufferSubData(U t,long o,long n,const void*p){ take(p,n); }
void glGetActiveUniform(U p,U i,int n,int*a,int*b,U*c,char*d){*a=0;*b=0;}
void glGetShaderInfoLog(U s,int n,int*l,char*t){*l=0;} void glGetProgramInfoLog(U s,int n,int*l,char*t){*l=0;}
void glActiveTexture(void){mute_calls++;}
void glAttachShader(void){mute_calls++;}
void glBeginQuery(void){mute_calls++;}
void glBindBuffer(void){mute_calls++;}
void glBindFramebuffer(void){mute_calls++;}
void glBindTexture(void){mute_calls++;}
void glBindVertexArray(void){mute_calls++;}
void glBlendFunc(void){mute_calls++;}
void glBlendFuncSeparate(void){mute_calls++;}
void glClear(void){mute_calls++;}
void glClearColor(void){mute_calls++;}
void glColorMask(void){mute_calls++;}
void glCompileShader(void){mute_calls++;}
void glCullFace(void){mute_calls++;}
void glDeleteBuffers(void){mute_calls++;}
void glDeleteFramebuffers(void){mute_calls++;}
void glDeleteShader(void){mute_calls++;}
void glDeleteTextures(void){mute_calls++;}
void glDeleteVertexArrays(void){mute_calls++;}
void glDepthFunc(void){mute_calls++;}
void glDepthMask(void){mute_calls++;}
void glDisable(void){mute_calls++;}
void glDrawArrays(void){mute_calls++;}
void glDrawArraysInstanced(void){mute_calls++;}
void glDrawBuffers(void){mute_calls++;}
void glDrawElements(void){mute_calls++;}
void glDrawElementsInstanced(void){mute_calls++;}
void glEnable(void){mute_calls++;}
void glEnableVertexAttribArray(void){mute_calls++;}
void glEndQuery(void){mute_calls++;}
void glFinish(void){mute_calls++;}
void glFramebufferTexture2D(void){mute_calls++;}
void glGenerateMipmap(void){mute_calls++;}
void glInvalidateFramebuffer(void){mute_calls++;}
void glLinkProgram(void){mute_calls++;}
void glPixelStorei(void){mute_calls++;}
void glPolygonOffset(void){mute_calls++;}
void glReadBuffer(void){mute_calls++;}
void glReadPixels(void){mute_calls++;}
void glShaderSource(void){mute_calls++;}
void glTexParameterf(void){mute_calls++;}
void glTexParameteri(void){mute_calls++;}
void glUniform1f(void){mute_calls++;}
void glUniform1i(void){mute_calls++;}
void glUniform2f(void){mute_calls++;}
void glUniform3f(void){mute_calls++;}
void glUniform4f(void){mute_calls++;}
void glUniformMatrix4fv(void){mute_calls++;}
void glUseProgram(void){mute_calls++;}
void glVertexAttribDivisor(void){mute_calls++;}
void glVertexAttribPointer(void){mute_calls++;}
void glViewport(void){mute_calls++;}

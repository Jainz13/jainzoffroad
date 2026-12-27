"""Ground textures, tree models, and the font and icon sheet. All generated here, except the lettering:
Barlow Condensed SemiBold (SIL Open Font License, see tools/Barlow-OFL.txt)."""
import numpy as np, struct, os, math, random, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage as ndi
from scipy.spatial import cKDTree
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); OUT=ROOT+'/assets/tex/'; os.makedirs(OUT,exist_ok=True)
S=1024; F=S//512   # pixels across one ground picture; lengths below are written for 512
def spec(lo,hi,beta,seed,ax=1,ay=1):
    """repeating noise with energy between lo and hi waves per tile; ax, ay stretch it"""
    if hi>=200: hi*=F
    r=np.random.default_rng(seed); f=np.fft.fft2(r.standard_normal((S,S))); k=np.hypot(*np.meshgrid(np.fft.fftfreq(S)*S*ax,np.fft.fftfreq(S)*S*ay))
    w=np.where((k>=lo)&(k<=hi),1/np.maximum(k,1)**beta,0); n=np.real(np.fft.ifft2(f*w)); return (n/n.std()).astype(np.float32)
def cells(n,seed):
    r=np.random.default_rng(seed); p=r.random((n,2))*S; q=np.concatenate([p+[a*S,b*S] for a in(-1,0,1) for b in(-1,0,1)]); t=cKDTree(q); y,x=np.mgrid[0:S,0:S]
    d,i=t.query(np.stack([y.ravel(),x.ravel()],1),k=2,workers=-1); d/=F; return d[:,0].reshape(S,S),d[:,1].reshape(S,S),(i[:,0]%n).reshape(S,S)
def blur(a,s): return ndi.gaussian_filter(a,s,mode='wrap')
def gb(a,s): return blur(a,s*F)
def ss(a,b,v): t=np.clip((v-a)/(b-a),0,1); return t*t*(3-2*t)
def rgb(*c): return np.array(c,np.float32)
def mix(a,b,t): return a*(1-t[...,None])+b*t[...,None]
def layer(i,alb,h,rough,strength,ao=None):
    """albedo is linear light; stored with gamma. Three small jpg files: colour; slope and height; roughness and hollows"""
    strength*=F
    gx=(np.roll(h,-1,1)-np.roll(h,1,1))*strength; gy=(np.roll(h,-1,0)-np.roll(h,1,0))*strength
    l=np.sqrt(gx*gx+gy*gy+1); hn=(h-h.min())/(h.max()-h.min())
    if ao is None: ao=np.clip(1+(h-gb(h,6))*.5/max(h.std(),1e-6)*.35,.35,1)
    for k,q,v in(('a',88,np.clip(alb,0,1)**(1/2.2)),('n',84,np.stack([-gx/l*.5+.5,-gy/l*.5+.5,hn],-1)),('m',80,np.stack([np.clip(rough,0,1),ao,ao*0+.5],-1))): Image.fromarray((np.clip(v,0,1)*255+.5).astype(np.uint8),'RGB').save(OUT+f'g{i}{k}.jpg',quality=q,subsampling=0 if k!='a' else 2)
def pull(c,m):
    """keep the average colour of a layer at m, so far-off ground and what others matched to it stay as they were"""
    k=np.array(m,np.float32)/np.maximum(c.reshape(-1,3).mean(0),1e-4); return c*(k*.4+k.mean()*.6)
def stones(n,rad,seed,keep=.6,wild=.10):
    """broken stones: each a small many-sided block with flat faces and its own size, tilt and shade. Height 0..1, outline, shade 0..1, number"""
    r=np.random.default_rng(seed); p=r.random((n,2))*S; q=np.concatenate([p+[a*S,b*S] for a in(-1,0,1) for b in(-1,0,1)]); q=q[((q>-60*F)&(q<S+60*F)).all(1)]; own=np.concatenate([np.arange(n)]*9)[((np.concatenate([p+[a*S,b*S] for a in(-1,0,1) for b in(-1,0,1)])>-60*F)&(np.concatenate([p+[a*S,b*S] for a in(-1,0,1) for b in(-1,0,1)])<S+60*F)).all(1)]
    y,x=np.mgrid[0:S,0:S]; g=np.stack([y.ravel(),x.ravel()],1); d,i=cKDTree(q).query(g,k=2,workers=-1); off=((g-q[i[:,0]])/F).astype(np.float32); gap=((d[:,1]-d[:,0])/F).astype(np.float32); j=own[i[:,0]]
    size=(rad*(.42+.85*r.random(n)**1.6)*(r.random(n)<keep)+1e-3).astype(np.float32); e=np.zeros(S*S,np.float32); turn=r.random(n)*6.28; K=7
    for k in range(K): a=(turn+k*6.283/K+r.uniform(-.3,.3,n))[j]; e=np.maximum(e,(off[:,0]*np.sin(a)+off[:,1]*np.cos(a)).astype(np.float32)/(size*r.uniform(.62,1.15,n).astype(np.float32))[j])
    e=e.reshape(S,S)+wild*spec(20,120,.9,seed+500); e=np.maximum(e,1.15-gap.reshape(S,S)*.45); ta=r.random(n)*6.28; tl=(off[:,0]*np.sin(ta)[j]+off[:,1]*np.cos(ta)[j]).reshape(S,S)/rad*.30
    d=np.clip(1-e,0,1); h=np.clip(np.minimum(d*2.1,.80+.10*d)+tl*ss(0,.3,d),0,1.2); return h.astype(np.float32),ss(.0,.16,d),r.random(n).astype(np.float32)[j].reshape(S,S),j.reshape(S,S)
def rockcol(tone,warm):
    """grey, brown, rusty, pale and nearly black stones, linear light"""
    P=np.array([(.085,.083,.082),(.17,.165,.155),(.24,.225,.20),(.20,.150,.105),(.155,.095,.060),(.29,.272,.238),(.13,.135,.125),(.235,.185,.130)],np.float32); return P[np.minimum((warm*8).astype(int),7)]*(.62+.75*tone)[...,None]
def draw(n,fn,seed,bg=0):
    """many small things drawn at twice the size over the edges of the tile, colour and height at once. fn(R,t) gives polygons: points, colour, height"""
    M=2*S; im=Image.new('RGB',(M,M),(0,0,0)); hi=Image.new('L',(M,M),bg); a=ImageDraw.Draw(im); b=ImageDraw.Draw(hi); R=random.Random(seed)
    for k in range(n):
        x0,y0=R.random()*M,R.random()*M
        for P,c,h in fn(R,k/n):
            xs=[u for u,_ in P]; ys=[v for _,v in P]; l,r_,t,d=min(xs)+x0,max(xs)+x0,min(ys)+y0,max(ys)+y0
            for ox in((0,) if l>=0 and r_<M else (-M,0,M)):
                for oy in((0,) if t>=0 and d<M else (-M,0,M)):
                    if r_+ox<0 or l+ox>M or d+oy<0 or t+oy>M: continue
                    q=[(u+x0+ox,v+y0+oy) for u,v in P]; a.polygon(q,fill=tuple(int(max(1,min(255,z))) for z in c)); b.polygon(q,fill=int(max(1,min(255,h))))
    c=np.asarray(im.resize((S,S),Image.BOX),np.float32)/255; h=np.asarray(hi.resize((S,S),Image.BOX),np.float32)/255; return c,h
def curve(a,l,w,bend,n=4):
    """a blade or root as two rows of points: bent, thin at the end"""
    L=[];Q=[];x=y=0.
    for k in range(n+1):
        t=k/n; b=a+bend*t; c,d=math.cos(b),math.sin(b); ww=w*(1-t)**.7; L.append((x-d*ww,y+c*ww)); Q.append((x+d*ww,y-c*ww)); x+=l/n*c; y+=l/n*d
    return L,Q
OLD={0: [0.8594, 0.8988, 0.9541], 1: [0.7372, 0.7769, 0.831], 2: [0.094, 0.0588, 0.0334], 3: [0.2086, 0.194, 0.1871], 4: [0.0521, 0.101, 0.128], 5: [0.1017, 0.077, 0.0572], 6: [0.4513, 0.2915, 0.1485], 7: [0.0663, 0.0553, 0.0107], 8: [0.0667, 0.0652, 0.066], 9: [0.0442, 0.0191, 0.0047], 10: [0.1557, 0.1318, 0.1107], 11: [0.188, 0.1374, 0.0918]}
def ground():
    global S,F
    one=np.ones((S,S,3),np.float32)
    # 0 fresh snow: soft wind texture with grains
    cr=spec(3,60,1.25,61,.45,1.9); h=spec(2,14,1.2,1)*.38+np.minimum(cr,.55)*.62+spec(10,60,1.0,2)*.14+spec(90,250,.2,3)*.10; gr,_,gt,_=stones(26000,1.6,120,.8,.2); h+=gr*.16*ss(.2,1.2,spec(2,30,1.1,121)+.6)   # wind crust: long low ridges with a sharp lee
    layer(0,one*rgb(.86,.90,.96)*(1+.02*spec(3,40,.8,4)+.05*(gt-.5)*(gr>.2))[...,None],h,.62+.05*spec(30,200,.3,5),.55)
    # 1 pressed snow: crumbly plates, a little dirty
    d1,d2,i=cells(900,6); cr=ss(0,3.5,d2-d1); h=cr*.6+spec(5,40,1,7)*.35+spec(60,250,.2,8)*.12
    c=mix(one*rgb(.68,.71,.76),one*rgb(.77,.81,.87),np.clip(cr*.7+.3*ss(-1,1,spec(3,20,1,9)),0,1)); layer(1,c,h,.46+.10*(1-cr),.75)
    # 2 mud: clods pushed up between smeared hollows, bits of straw and stones pressed in
    b=1-np.abs(spec(4,26,1.2,10)); h=b*.75+spec(3,18,1.3,82)*.45+spec(14,70,1.0,11)*.22; dry=ss(-.5,.9,h); s1,m1,t1,_=stones(5200,4.6,83,.75,.22); s2,m2,t2,_=stones(16000,2.1,84,.7,.20); s3,m3,t3,w3=stones(420,5.5,85,.45)
    h=np.maximum(h,-.85)+s1*m1*dry*.62+s2*m2*dry*.26+spec(60,250,.5,12)*.06*(.3+dry); w=ss(.15,-.8,h)
    c=mix(one*rgb(.120,.076,.043),one*rgb(.045,.028,.017),w)*(1+.14*spec(8,120,.7,13)+.35*(t1-.5)*m1*dry)[...,None]; c=mix(c,one*rgb(.165,.112,.068),ss(.35,1.2,h)*.55*dry); c=mix(c,rockcol(t3,np.random.default_rng(6).random(420)[w3]),m3*.8); h+=s3*m3*.5
    def straw(R,t): L,Q=curve(R.random()*6.28,R.uniform(14,60),R.uniform(1.2,2.4),R.uniform(-.4,.4),3); g=R.uniform(.5,1.1); return [(L+Q[::-1],(168*g,136*g,82*g),200)]
    q,k=draw(520,straw,86); k=ss(.1,.7,k); c=mix(c,q**2.2,k*.75); layer(2,pull(c,OLD[2]),h+k*.12,.80-.54*w,1.25)
    # 3 rock: tilted beds that broke off in steps, cracks across them, lichen on top
    y,x=np.mgrid[0:S,0:S]/S; wx=spec(1,8,1.4,87)*.030+spec(6,50,1.2,88)*.006; v=(y*9+np.sin(x*2*np.pi)*.45+wx*9); n=np.floor(v); f=v-n; bed=np.random.default_rng(89).random(64)[(n%9).astype(int)]; n2=np.floor(v*4+spec(2,30,1.3,90)*.9); b2=np.random.default_rng(91).random(64)[(n2%36).astype(int)]
    d1,d2,i=cells(70,16); ck=ss(0,3.2,d2-d1+2.2*spec(8,90,1.1,17)); e1,e2,_=cells(620,92); fck=ss(0,1.6,e2-e1+1.2*spec(12,120,1.,93)); fa=np.random.default_rng(1).random(70)[i]
    h=bed*1.0+b2*.17+fa*.55+(1-np.abs(spec(3,40,1.3,14)))*.35+spec(20,250,.9,18)*.16-(ss(.10,.0,f)+ss(.93,1.,f))*.45; h=h*(.55+.45*ck)-(1-ck)*.7-(1-fck)*.14
    c=mix(one*rgb(.215,.205,.200),one*rgb(.265,.225,.180),bed)*(.80+.22*b2+.22*fa+.10*spec(4,90,.8,19)+.07*spec(80,250,.1,94))[...,None]; c*=((.36+.64*ck)*(.78+.22*fck))[...,None]; c=mix(c,one*rgb(.23,.13,.075),ss(.9,2.,spec(3,30,1,20))*.55)
    li=ss(.55,.95,spec(10,70,.9,95)+.9*spec(2,8,1.2,96)-.7); lr=np.clip(np.abs(spec(60,250,.3,97))*.5+.4,0,1); c=mix(c,one*rgb(.36,.37,.30),li*lr*.85); li2=ss(1.0,1.4,spec(14,90,.8,98)+.9*spec(2,7,1.2,99)-1.0); c=mix(c,one*rgb(.34,.225,.055),li2*.30)
    layer(3,pull(c,OLD[3]),h,.82+.05*spec(20,200,.4,21),1.15)
    # 4 lake ice: clear dark blue, white cracks, frozen bubbles
    def cracks(n,seed,wd,wob): d1,d2,_=cells(n,seed); return np.exp(-np.maximum(d2-d1+wob*spec(6,40,1,seed+50),0)/wd)
    keep=ss(-.6,.5,spec(1,6,1.2,29)); c1=cracks(7,22,1.6,1.2)*keep; c2=cracks(24,23,1.0,.8)*.55*ss(-.2,.8,spec(1,8,1.2,24)); c3=cracks(90,24,.8,.5)*.16; ck=np.clip(c1+c2+c3,0,1); cl=ss(-.4,1.8,spec(1,8,1.3,25))
    d1,d2,i=cells(420,26); rr=np.random.default_rng(3).random(420)[i]*4.5; bub=ss(rr,rr-1.5,d1)*(rr>1.6)
    c=mix(one*rgb(.020,.055,.075),one*rgb(.10,.19,.23),cl*.8); c=mix(c,one*rgb(.55,.68,.74),np.clip(ck*.75,0,1)); c=mix(c,one*rgb(.45,.58,.65),bub*.55)
    layer(4,c,-ck*.4+spec(4,40,1.2,27)*.06,.07+.33*ck+.15*cl*.5+.1*bub,.55,np.ones((S,S)))
    # 5 bare earth: crumbs and clods, small stones, needles, twigs and thin roots
    M=1024*F; s1,m1,t1,_=stones(17000,1.9,100,.72,.25); s2,m2,t2,_=stones(3000,4.2,101,.55,.22); s3,m3,t3,w3=stones(1300,4.4,28,.34,.05); s4,m4,t4,w4=stones(70,11.,102,.7,.035); B=spec(3,24,1.2,30)
    h=B*.32+s1*m1*.24+s2*m2*.42+spec(60,250,.3,31)*.05; c=one*rgb(.078,.054,.035)*(1+.16*spec(4,80,.7,32)+.5*(t1-.5)*m1+.45*(t2-.5)*m2)[...,None]; c=mix(c,one*rgb(.050,.034,.022),ss(.4,-.5,h)*.7)
    def bits(R,t):
        if R.random()<.045: g=R.uniform(.6,1.1); L,Q=curve(R.random()*6.28,R.uniform(90,340),R.uniform(2.5,6.5),R.uniform(-1.6,1.6),9); return [(L+Q[::-1],(92*g,68*g,48*g),150),([(x*.98,y-1) for x,y in L]+[(x*.5+u*.5,y*.5+v*.5) for (x,y),(u,v) in zip(L,Q)][::-1],(126*g,98*g,72*g),215)]
        g=R.uniform(.55,1.15); k=R.random(); L,Q=curve(R.random()*6.28,R.uniform(12,34),R.uniform(1.0,1.7),R.uniform(-.5,.5),2); return [(L+Q[::-1],((150*g,104*g,62*g) if k<.6 else (108*g,84*g,60*g) if k<.85 else (128*g,122*g,62*g)),190)]
    q,k=draw(4600,bits,4); k=ss(.12,.7,k); c=mix(c,q**2.2,k*.92); h=h+k*.22
    for a,m,t,w,z,sd in((s3,m3,t3,w3,.55,5),(s4,m4,t4,w4,1.1,6)): c=mix(c,rockcol(t,np.random.default_rng(sd).random(1300)[w])*(1+.10*spec(40,250,.4,sd+110))[...,None],m); h=h*(1-m)+(h*.4+a*z+.10)*m
    layer(5,pull(c,OLD[5]),h,.90-.08*np.maximum(m3,m4),1.15)
    # 6 sand: wind ripples with a steep lee side that join and end, coarse dark grains in the troughs, a few pebbles and bits of shell
    y,x=np.mgrid[0:S,0:S]/S*2*np.pi; ph=y*24+x*3+spec(1,6,1.3,40)*1.5+spec(4,20,1.2,41)*.8; u=(ph/(2*np.pi))%1.; rp=np.where(u<.70,ss(0,.70,u),1-ss(.70,1.,u)); amp=.55+.45*ss(-1.2,.8,spec(1,7,1.2,103)); h=rp*amp*1.15+spec(6,50,1,42)*.14+spec(100,250,.0,43)*.045
    g1=spec(180,250,0,44); g2=spec(120,250,0,104); c=mix(one*rgb(.39,.245,.120),one*rgb(.53,.36,.195),np.clip(h/1.2+.10*g1,0,1)); c*=(1-.42*ss(1.5,2.4,g2+(1-rp)*.9))[...,None]; c=mix(c,one*rgb(.74,.62,.44),ss(2.3,3.0,g1)*.7)
    s1,m1,t1,w1=stones(900,2.6,105,.22); c=mix(c,mix(rockcol(t1,np.random.default_rng(7).random(900)[w1]),one*rgb(.62,.54,.42),(t1>.7)*1.),m1*.85); h=h+s1*m1*.35; layer(6,pull(c,OLD[6]),h,.88+.04*g1,.66)
    # 7 autumn grass: bent blades of three kinds in clumps, dead ones flat below, clover and moss in the gaps
    F0=spec(2,9,1.1,106)
    def blade(R,t):
        if t<.30: g=R.uniform(.45,.8); L,Q=curve(R.random()*6.28,R.uniform(30,110),R.uniform(1.8,3.2),R.uniform(-.7,.7),4); return [(L+Q[::-1],(112*g,94*g,56*g),40+90*t)]
        if R.random()<.05:
            g=R.uniform(.6,1.); o=[]; 
            for j in range(3): a=j*2.09+R.random(); r=R.uniform(7,11); cx,cy=r*math.cos(a),r*math.sin(a); o.append(([(cx+r*.95*math.cos(b*.785),cy+r*.95*math.sin(b*.785)) for b in range(8)],(62*g,82*g,36*g),110+60*t))
            return o
        k=R.random(); g=(.42+.72*t)*R.uniform(.8,1.15); col=(96,92,40) if k<.5 else (74,86,36) if k<.75 else (138,116,62); w=R.uniform(2.0,4.6); L,Q=curve(R.gauss(-1.57,.95),R.uniform(36,120),w,R.gauss(0,.8),5); mid=[(x*.5+u*.5,y*.5+v*.5) for (x,y),(u,v) in zip(L,Q)]; b=90+150*t
        return [(L+mid[::-1],tuple(v*g for v in col),b),(Q+mid[::-1],tuple(v*g*.70 for v in col),b-22)]
    q,k=draw(21000,blade,14,12); base=(one*rgb(.030,.026,.013))*(1+.3*spec(20,200,.5,107))[...,None]; c=mix(base,q**2.2,ss(.03,.16,k)); c*=(1+.10*F0)[...,None]; c*=(.45+.75*ss(.05,.75,k))[...,None]; layer(7,pull(c,OLD[7]),k*5+spec(4,30,1,46)*.25,np.full((S,S),.80),.72)
    # 8 asphalt: broken stone of mixed kinds in tar, worn flat on top, pits where one came out, hairlines. Long cracks and repairs come in the shader, or they would show the repeat
    s1,m1,t1,w1=stones(15000,2.7,47,.86,.10); s2,m2,t2,w2=stones(2600,4.0,108,.42,.08); g=spec(150,250,0,109); lost=(np.random.default_rng(8).random(15000)[w1]<.05)*m1; h=spec(3,30,1,48)*.05+spec(90,250,.2,110)*.05
    c=one*rgb(.036,.036,.039)*(1+.28*g)[...,None]; w=np.random.default_rng(9).random(15000)[w1]; c=mix(c,rockcol(t1,np.where(w<.86,w*.42,w))*.74,m1*(1-lost)*.92); c=mix(c,rockcol(t2,np.random.default_rng(10).random(2600)[w2]*.45)*.86,m2*.92); h=h+np.minimum(s1,.55)*m1*(1-lost)*.55-lost*.45; h=np.maximum(h,np.minimum(s2,.6)*m2*.72)
    d1,d2,i=cells(150,49); ck=np.exp(-np.maximum(d2-d1+1.8*spec(8,90,1,51),0)/.7)*ss(.2,1.1,spec(2,9,1.1,52)); c=mix(c,one*rgb(.014,.014,.014),ck*.8); layer(8,pull(c,OLD[8]),h-ck*.5,.80-.12*np.maximum(m1,m2)+.1*lost,1.0)
    # 9 leaf litter: fallen leaves over needles and earth
    im=Image.new('RGB',(M,M),(38,28,18)); hi=Image.new('L',(M,M),0); dr=ImageDraw.Draw(im); dh=ImageDraw.Draw(hi); R=random.Random(24)
    for k in range(7000):
        t=k/7000; x0,y0,a=R.random()*M,R.random()*M,R.random()*6.28; twig=k%9==0; l=(R.uniform(16,60) if twig else R.uniform(7,15))*F; w=l*R.uniform(.28,.42); b=.42+.7*t; g=R.random(); col=(78,62,48) if twig else [(150,96,34),(118,66,26),(92,58,34),(168,120,48),(104,40,22),(84,78,40)][int(g*5.99)]; col=tuple(int(c*b*R.uniform(.8,1.1)) for c in col); c,d=math.cos(a),math.sin(a)
        P=[(0,0),(l,.3*w),(l*1.02,.2*w),(0,-2*F)] if twig else [(-l,0),(-l*.45,w*.8),(l*.2,w),(l*.75,w*.45),(l*1.1,0),(l*.75,-w*.5),(l*.2,-w*.9),(-l*.45,-w*.8)]
        for ox in(-M,0,M):
            for oy in(-M,0,M):
                if -70*F<x0+ox<M+70*F and -70*F<y0+oy<M+70*F:
                    q=[(x0+ox+u*c-v*d,y0+oy+u*d+v*c) for u,v in P]; dr.polygon(q,fill=col); dh.polygon(q,fill=int(60+190*t))
                    if not twig: dr.line([q[0],q[4]],fill=tuple(int(v*.72) for v in col),width=F)
    a=np.asarray(im.resize((S,S),Image.LANCZOS),np.float32)/255; hh=np.asarray(hi.resize((S,S),Image.LANCZOS),np.float32)/255; layer(9,a**2.2*.72,gb(hh,.6)*2.2+spec(4,30,1,63)*.25,np.full((S,S),.82),.9)
    # 10 gravel: broken stones from grit to fist size, each with its own faces, colour and shade
    h=spec(40,250,.3,64)*.05; c=(one*rgb(.115,.095,.078))*(1+.22*spec(60,250,.2,65))[...,None]
    for n,rad,sd,kp in((24000,1.7,66,.85),(6200,3.5,67,.66),(1300,7.0,68,.52),(110,14.,69,.55)):
        a,m,t,w=stones(n,rad,sd,kp,.10 if rad<3 else .045); wr=np.random.default_rng(sd).random(n)[w]; c=mix(c,rockcol(t,wr)*(.94+.10*spec(50,250,.3,sd+120)+.16*a)[...,None],m); c*=(1-.40*ss(.0,.5,m)*(1-ss(.5,1.,m)))[...,None]; h=h*(1-m)+(h*.45+a*rad*.17+.12)*m
    layer(10,pull(c,OLD[10]),h,.86-.06*ss(.2,1,h),.85)
    # 11 dry mud: plates with curled edges between cracks
    d1,d2,i=cells(170,70); e=d2-d1+1.6*spec(8,70,1,71); ck=ss(.2,3.0,e); f1,f2,j2=cells(900,72); fine=ss(0,1.3,f2-f1+.8*spec(10,90,1,73)); lip=np.exp(-((e-5)/3.2)**2); tn=np.random.default_rng(74).random(170)[i]*.22+.89; h=ck*1.5+lip*.42+fine*.16+spec(10,120,.8,75)*.13
    c=(one*rgb(.215,.158,.104))*(tn*(1+.08*spec(6,200,.7,76)))[...,None]; c*=((.16+.84*ck)*(.80+.20*fine))[...,None]; layer(11,c,h,.90-.02*lip,1.0)
    # plain noise for shaders: four independent channels
    S,F=512,1; q=[np.clip(n*.18+.5,0,1) for n in(spec(2,30,1.1,33),spec(6,90,.9,34),spec(40,250,.1,35),spec(1,6,1.2,36))]; Image.fromarray((np.stack(q,-1)*255).astype(np.uint8),'RGBA').save(OUT+'noise.png')

def buildings():
    """walls, roofs and paving, twelve pictures for material kinds 20 to 31: how light (.5 is the paint as it is), slope, and what is the thing itself (1) or its joints, rust and bare spots (0). Heights are in centimetres"""
    global S,F
    S=768; F=1.5; one=np.ones((S,S),np.float32); y,x=np.mgrid[0:S,0:S]/S; R=np.random.default_rng(300)
    def put(k,tile,shade,mask,h):
        e=S/(tile*100)*.5*1.25; gx=(np.roll(h,-1,1)-np.roll(h,1,1))*e; gy=(np.roll(h,-1,0)-np.roll(h,1,0))*e; l=np.sqrt(gx*gx+gy*gy+1); shade=shade/np.average(shade,weights=mask+1e-3)*.5
        for q,v in(('c',np.stack([shade,-gx/l*.5+.5,gy/l*.5+.5],-1)),('m',np.stack([mask]*3,-1))): Image.fromarray((np.clip(v,0,1)*255+.5).astype(np.uint8),'RGB').save(OUT+f'b{k}{q}.jpg',quality=84,subsampling=0)
    def bond(nx,ny,shift=.5,wob=.0,seed=0):
        """bricks in rows: place in the brick 0..1 both ways, and its number; every other row moved along"""
        v=y*ny+wob*spec(3,20,1.2,310+seed); j=np.floor(v); u=x*nx+(j%2)*shift+wob*spec(3,20,1.2,311+seed); i=np.floor(u); return u-i,v-j,((i%nx)+(j%ny)*nx).astype(int)
    def edge(u,v,a,b): return np.minimum(np.minimum(u,1-u)*a,np.minimum(v,1-v)*b)      # centimetres to the edge
    def cracks(n,seed,wd,part): d1,d2,_=cells(n,seed); return np.exp(-np.maximum(d2-d1+2.2*spec(5,60,1.1,seed+1),0)/wd)*ss(part,part+.8,spec(1,6,1.2,seed+2))
    fine=spec(80,250,.2,320); mid=spec(6,60,1.,321); big=spec(1,7,1.2,322)
    streak=ndi.gaussian_filter(R.standard_normal((S,S)).astype(np.float32),(70,1.6),mode='wrap'); streak/=streak.std()
    # 0 plaster, 3 m: trowel marks, hairlines, spots where it fell off the wall
    ck=cracks(9,330,.7,.0); off=ss(1.75,1.95,spec(2,40,1.5,333)); tr=np.abs(spec(4,30,1.3,334)); put(0,3.,(1+.05*mid+.06*big+.05*fine-.05*ss(.2,.0,tr))*(1-.45*ck)*(1-.10*ss(1.45,1.75,spec(2,40,1.5,333))*(1-off)),1-off,fine*.035+mid*.05+tr*.05-ck*.25-off*(.9-.12*spec(40,200,.5,335)))
    # 1 painted boards lying over each other, 18 cm, 2.16 m
    v=y*12; j=np.floor(v).astype(int); f=v-j; g=ndi.gaussian_filter(R.standard_normal((S,S)).astype(np.float32),(1.0,38),mode='wrap'); g/=g.std(); jx=(x+R.random(12)[j])%1; joint=ss(.0028,.0010,np.minimum(jx,1-jx)); peel=ss(1.25,1.6,.75*g+.75*spec(3,40,1.1,340)+.9*ss(.75,1.,f)); nail=np.zeros((S,S))
    for q in(.25,.5,.75): nail=np.maximum(nail,ss(.0030,.0014,np.hypot(jx-q,(f-.82)/12)))
    put(1,2.16,(1+.05*g+.10*(R.random(12)[j]-.5)+.03*fine)*(1-.62*ss(.93,.985,f)-.25*ss(.05,.0,f))*(1-.6*joint)*(1-.4*nail),(1-peel)*(1-joint),f*1.7*ss(1.,.965,f)+g*.03-peel*.10-joint*.6-nail*.12)
    # 2 bricks, 25 by 7.7 cm, 2 m
    u,v,n=bond(8,26,.5,.012); e=edge(u,v,25,7.7)+.10*spec(20,150,.7,350); m=ss(.42,.72,e); t=R.random(208)[n]; t2=R.random(208)[n]; chip=ss(1.5,2.2,spec(10,90,.9,351))*m; put(2,2.,mix1(1.,(.66+.62*t)*(1+.09*mid+.09*fine)*(1-.35*(t2<.10)),m)*(1+.25*chip),m,m*(.75+.25*t2)+fine*.03+m*mid*.05-chip*.25)
    # 3 concrete block, 40 by 20 cm, 2 m
    u,v,n=bond(5,10,.5,.004,2); e=edge(u,v,40,20)+.10*spec(20,150,.7,360); m=ss(.45,.8,e); pit=ss(1.4,2.2,spec(60,200,.2,361)); put(3,2.,(1+.20*(R.random(50)[n]-.5)+.08*fine+.05*mid)*(1-.35*pit),m,m*.75+fine*.05-pit*.22*m)
    # 4 poured concrete, 3 m: the boards of the form, tie holes, pores, water stains
    j=np.floor(y*15).astype(int); f=y*15-j; line=ss(.045,.0,np.minimum(f,1-f)); pl=ss(.0022,.0,np.abs(((x*2.)%1)-.5)/2)+ss(.0025,.0,np.abs(y-.5)); hole=np.zeros((S,S))
    for a in(.125,.375,.625,.875):
        for b in(.25,.75): hole=np.maximum(hole,ss(.0062,.0048,np.hypot(x-a,y-b)))
    pore=ss(2.0,2.6,spec(50,180,.3,370)); ck=cracks(6,371,.7,.5); put(4,3.,(1+.07*(R.random(15)[j]-.5)+.07*big+.04*mid+.05*fine-.05*streak)*(1-.30*line)*(1-.4*np.clip(pl,0,1))*(1-.65*hole)*(1-.45*pore)*(1-.55*ck),1-np.clip(hole+ck*.8+pore*.5,0,1),(R.random(15)[j])*.10-line*.08+fine*.03-np.clip(pl,0,1)*.2-hole*1.4-pore*.35-ck*.25)
    # 5 corrugated sheet, waves of 7.6 cm, 2.28 m: laps, screws, rust from the ends and the screws downward
    wv=np.sin(x*30*2*np.pi)*.5+.5; k=np.floor(y*2).astype(int); f=y*2-k; lap=ss(.985,.992,f); ru=np.zeros((S,S)); sc=np.zeros((S,S))
    for a in range(10):
        for b in(.03,.53): X=(a*3+.25)/30; dx=np.abs(x-X); dy=(y-b)%1; sc=np.maximum(sc,ss(.0042,.0030,np.hypot(dx,np.minimum(dy,1-dy)))); ru=np.maximum(ru,ss(.006,.0,dx)*np.exp(-dy/.07)*ss(.0,.004,dy)*R.uniform(.3,1.1))
    rust=ss(.55,1.15,ru+.5*ss(.86,1.,f)+.42*spec(3,60,1.,380)+.16*streak-.12); sx=np.minimum((x*3)%1,1-(x*3)%1); put(5,2.28,(1+.06*mid+.05*streak)*(.90+.16*wv)*(1-.5*ss(.985,1.,f))*(1-.35*ss(.006,.0,sx))*(1-.5*sc),1-rust,wv*1.6+lap*0+(1-f)*-.25+sc*.5+rust*fine*.05+ss(.012,.0,sx)*.25)
    # 6 clay tiles, 25 cm each way, 2 m: a hump and a trough, each row over the one below
    j=np.floor(y*8).astype(int); f=y*8-j; u=x*8; i=np.floor(u).astype(int); a=u-i; hump=np.where(a<.62,np.sin(a/.62*np.pi),-.35*np.sin((a-.62)/.38*np.pi)); n=(i%8)+j*8; low=f+.05*(R.random(64)[n]-.5); gap=ss(.965,.99,low); moss=ss(1.0,1.7,spec(5,60,1.,390)+.8*ss(.7,1.,f)); put(6,2.,(1+.34*(R.random(64)[n]-.5)+.06*mid+.05*fine)*(1-.70*gap)*(1-.35*ss(.03,.0,np.minimum(a,1-a)))*(.80+.20*ss(-.3,.5,hump)),1-np.clip(moss*.7+gap,0,1),hump*2.4+low*2.0*(1-gap)+moss*.25+fine*.03)
    # 7 wooden shingles, rows of 16 cm, 1.92 m
    j=np.floor(y*12).astype(int); f=y*12-j; cutx=np.sort(R.random((12,15))+np.arange(15)*.9,1); cutx=np.cumsum(R.uniform(.6,1.4,(12,15)),1); cutx/=cutx[:,-1:]; xx=(x+R.random(12)[j])%1; n=(xx[...,None]>cutx[j]).sum(-1); lo=np.take_along_axis(np.concatenate([np.zeros((12,1)),cutx],1)[j],n[...,None],2)[...,0]; hi=np.take_along_axis(cutx[j],np.minimum(n,14)[...,None],2)[...,0]; sd=np.minimum(xx-lo,hi-xx); q=n+j*15; low=f+.12*(R.random(180)[q]-.5); gap=np.maximum(ss(.0022,.0008,sd),ss(.93,.965,low)); g=ndi.gaussian_filter(R.standard_normal((S,S)).astype(np.float32),(22,.9),mode='wrap'); g/=g.std(); put(7,1.92,(1+.50*(R.random(180)[q]-.5)+.09*g)*(1-.72*gap),1-np.clip(gap+.5*ss(1.2,1.9,mid),0,1),low*1.5*(1-gap)+g*.05+R.random(180)[q]*.35-gap*.5)
    # 8 thatch, 2 m: straw lying down the slope in thick courses
    g=ndi.gaussian_filter(R.standard_normal((S,S)).astype(np.float32),(16,.8),mode='wrap'); g/=g.std(); g2=ndi.gaussian_filter(R.standard_normal((S,S)).astype(np.float32),(34,3),mode='wrap'); g2/=g2.std(); f=(y*4+.05*spec(6,80,.8,400))%1; end=ss(.90,.99,f); put(8,2.,(1+.20*g+.12*g2+.08*big)*(1-.55*end),np.clip(1-end-.35*ss(.8,1.8,mid),0,1),g*.28+g2*.35+f*3.*(1-end))
    # 9 raw standing planks, 16 cm, 1.92 m, knots and gaps
    i=np.floor(x*12).astype(int); a=x*12-i; kx=(i+.2+.6*R.random(12)[i])/12; ky=R.random(12)[i]; dy=(y-ky+.5)%1-.5; kn=np.hypot((x-kx)*1.0,dy*.55); warp=x*230+3.2*np.exp(-(kn/.022)**2)*np.sign(x-kx)+2.0*spec(1,14,1.3,410)+R.random(12)[i]*40; g=np.sin(warp)*.5+ndi.gaussian_filter(R.standard_normal((S,S)).astype(np.float32),(26,.8),mode='wrap')*14; knot=ss(.0075,.0050,kn); gap=ss(.030,.012,np.minimum(a,1-a)); split=ss(2.0,2.5,streak)*.7; put(9,1.92,(1+.42*(R.random(12)[i]-.5)+.13*g+.05*big)*(1-.6*knot)*(1-.85*gap)*(1-.6*split),1-np.clip(gap+split*.6,0,1),R.random(12)[i]*.5+g*.05-gap*1.6-split*.3-knot*.05)
    # 10 field stone in mortar, 2 m
    d1,d2,i=cells(150,420); e=(d2-d1)*200/512+.35*spec(6,70,1.,421); m=ss(.5,1.3,e); t=R.random(150)[i]; dome=ss(.4,5.,e); put(10,2.,mix1(1.1,(.62+.74*t)*(1+.11*mid+.08*fine)*(.80+.20*dome),m),m,m*(1.0+dome*1.4+.6*R.random(150)[i])+mid*.12*m+fine*.05)
    # 11 paving, setts of 20 by 10 cm, 2 m, worn round, grit and moss between
    u,v,n=bond(10,20,.5,.03,11); e=edge(u,v,20,10)+.12*spec(15,120,.8,430); m=ss(.35,.95,e); put(11,2.,mix1(.6,(.74+.52*R.random(200)[n])*(1+.07*mid+.09*fine),m),m,m*.9+ss(.4,2.6,e)*.55+.25*R.random(200)[n]*m+fine*.04)
    S,F=1024,2
def mix1(a,b,t): return a*(1-t)+b*t

# ------------------------------------------------------------------ branches and trees
def branches():
    K=4; W=1024*K//2; im=Image.new('RGBA',(W*2,W),(0,0,0,0)); R=random.Random(8); q=W//2
    def needles(img,x0,y0,L,n,snow):
        """a frond lying to the right; snow sits on the upper side of each twig"""
        d=ImageDraw.Draw(img)
        def twig(x,y,a,l,depth):
            ex,ey=x+l*math.cos(a),y+l*math.sin(a); d.line([x,y,ex,ey],fill=(58,42,30,255),width=max(2,int(l*.03)))
            m=int(l/4.2)
            for i in range(m):
                t=i/m; px,py=x+(ex-x)*t,y+(ey-y)*t
                for s in(-1,1):
                    b=a+s*R.uniform(.55,1.0); nl=R.uniform(13,24)*(1-.35*t); g=R.randint(0,26); d.line([px,py,px+nl*math.cos(b),py+nl*math.sin(b)],fill=(20+g//2,44+g,32+g//2,255),width=3)
            if depth:
                k=int(l/30)
                for i in range(1,k):
                    t=i/k
                    for s in(-1,1): twig(x+(ex-x)*t,y+(ey-y)*t,a+s*R.uniform(.65,.95),l*(1-t*.72)*R.uniform(.34,.44),depth-1)
        twig(x0,y0,0,L,1)
    f=Image.new('RGBA',(q,q)); needles(f,14,q//2,q-40,0,True); a=np.asarray(f,np.float32)
    al=a[...,3]/255; r=np.random.default_rng(3); n=blur(r.standard_normal((q,q)),14); n/=n.std(); n2=blur(r.standard_normal((q,q)),4); n2/=n2.std()
    den=blur(al,7); yy,xx=np.mgrid[0:q,0:q]; sn=ss(.42,.70,den+.13*n+.06*n2)*ss(0,.25,xx/q)
    sh=np.clip(1-.16*n2-.08*n,0,1); col=np.stack([205*sh+10,216*sh+12,232*sh+14],-1); a[...,:3]=a[...,:3]*(1-sn[...,None])+col*sn[...,None]; a[...,3]=np.maximum(a[...,3],255*ss(.35,.6,sn)*ss(.12,.3,den)); fr=Image.fromarray(a.clip(0,255).astype(np.uint8),'RGBA')
    im.paste(fr,(0,0)); im.paste(f,(2*q,0))
    # bare twigs (birch)
    b=Image.new('RGBA',(q,q)); d=ImageDraw.Draw(b)
    def bare(x,y,a,l,w):
        if l<16: return
        ex,ey=x+l*math.cos(a),y+l*math.sin(a); d.line([x,y,ex,ey],fill=(70,58,54,255),width=max(2,int(w)))
        d.line([x,y-w*.6,ex,ey-w*.6],fill=(200,208,220,255),width=max(1,int(w*.5)))
        for _ in range(3): t=R.uniform(.35,1); bare(x+(ex-x)*t,y+(ey-y)*t,a+R.uniform(-.75,.75),l*R.uniform(.45,.72),w*.62)
    for _ in range(4): bare(6,q//2+R.uniform(-10,10),R.uniform(-.25,.25),q*.42,11)
    im.paste(b,(q,0))
    # dry grass
    g=Image.new('RGBA',(q,q)); d=ImageDraw.Draw(g)
    for _ in range(85):
        x=q/2+R.gauss(0,q*.13); a=-math.pi/2+R.gauss(0,.33); l=q*R.uniform(.35,.93); p=[]
        for i in range(9): t=i/8; p.append((x+l*t*math.cos(a+R.choice([-1,1])*0+.35*t*t*(1 if a>-1.57 else -1)),q-2+l*t*math.sin(a)+l*.10*t*t))
        c=R.randint(-22,22); d.line(p,fill=(128+c,104+c,66+c//2,255),width=R.choice([5,6,8]))
    im.paste(g,(0,q))
    # bark, birch left and pine right
    bk=np.zeros((q,q,4),np.uint8); nn=np.repeat(blur(r.standard_normal((q//16,q)),(1,3)),16,0)[:q]; nn/=nn.std(); v=ndi.gaussian_filter(r.standard_normal((q,q)),(26,3),mode='wrap'); v/=v.std()
    bi=np.clip(200+10*nn,0,255); dark=ndi.gaussian_filter(r.standard_normal((q,q)),(3,22),mode='wrap'); dark=ss(1.4,1.9,dark/dark.std()); h=q//2
    for k,c in enumerate((1.0,.97,.93)): bk[:,:h,k]=np.clip(bi[:,:h]*c*(1-.85*dark[:,:h]),0,255)
    v2=ndi.gaussian_filter(r.standard_normal((q,q)),(20,5),mode='wrap'); v2/=v2.std(); v3=ndi.gaussian_filter(r.standard_normal((q,q)),(3,1.2),mode='wrap'); v3/=v3.std(); fur=ss(.0,.38,np.abs(v2+.25*v3))
    for k,(c,e) in enumerate(((66,100),(52,72),(44,56))): t=ss(-.8,1.2,v[:,h:]); bk[:,h:,k]=np.clip((c*(1-t)+e*t)*(.34+.72*fur[:,h:])*(1+.10*v3[:,h:]),0,255)
    thin=ndi.gaussian_filter(r.standard_normal((q,q)),(1.3,13),mode='wrap'); thin=ss(1.5,2.2,thin/thin.std()); bk[:,:h,:3]=np.clip(bk[:,:h,:3]*(1-.55*thin[:,:h,None])*(1+.05*v3[:,:h,None]),0,255)
    bk[...,3]=255; im.paste(Image.fromarray(bk,'RGBA'),(q,q))
    # autumn leaves on a twig
    b=Image.new('RGBA',(q,q)); d=ImageDraw.Draw(b)
    def leafy(x,y,a,l,w):
        if l<22: return
        ex,ey=x+l*math.cos(a),y+l*math.sin(a); d.line([x,y,ex,ey],fill=(66,52,44,255),width=max(2,int(w)))
        for _ in range(4): t=R.uniform(.3,1); leafy(x+(ex-x)*t,y+(ey-y)*t,a+R.uniform(-.8,.8),l*R.uniform(.45,.7),w*.6)
        for _ in range(int(l/9)):
            t=R.uniform(.15,1.05); lx,ly=x+(ex-x)*t+R.gauss(0,10),y+(ey-y)*t+R.gauss(0,10); r0=R.uniform(6,12); g=R.random(); d.ellipse([lx-r0,ly-r0*.62,lx+r0,ly+r0*.62],fill=(int(150+70*g),int(92+62*g),int(24+16*g),255))
    for _ in range(4): leafy(6,q//2+R.uniform(-10,10),R.uniform(-.25,.25),q*.42,10)
    im.paste(b,(3*q,0))
    # palm frond
    b=Image.new('RGBA',(q,q)); d=ImageDraw.Draw(b); d.line([4,q//2,q-16,q//2],fill=(112,98,58,255),width=9)
    for i in range(74):
        t=i/74; x=10+(q-34)*t; l=q*.44*math.sin(math.pi*min(1,.16+t*.9))**.7+10
        for s in(-1,1):
            g=R.randint(-14,14); a=s*(1.12-.55*t)+R.uniform(-.06,.06); d.line([x,q//2,x+l*math.cos(a),q//2+l*math.sin(a)],fill=(78+g,96+g,44+g//2,255),width=6)
    im.paste(b,(2*q,q))
    # thorny desert bush
    b=Image.new('RGBA',(q,q)); d=ImageDraw.Draw(b)
    def thorn(x,y,a,l,w):
        if l<14: return
        ex,ey=x+l*math.cos(a),y+l*math.sin(a); g=R.randint(-14,14); d.line([x,y,ex,ey],fill=(122+g,102+g,70+g,255),width=max(2,int(w)))
        for _ in range(3): t=R.uniform(.4,1); thorn(x+(ex-x)*t,y+(ey-y)*t,a+R.uniform(-.7,.7),l*R.uniform(.5,.74),w*.66)
        if l<60:
            for _ in range(3): lx,ly=ex+R.gauss(0,7),ey+R.gauss(0,7); d.ellipse([lx-5,ly-4,lx+5,ly+4],fill=(96+g,104+g,62+g,255))
    for _ in range(11): thorn(q//2+R.gauss(0,16),q-4,-math.pi/2+R.uniform(-.95,.95),q*.27,9)
    im.paste(b,(3*q,q))
    old=im.resize((2048,1024),Image.LANCZOS); im=Image.new('RGBA',(CC*1024,CR*1024),(0,0,0,0)); more(im); im=im.resize((CC*512,CR*512),Image.LANCZOS); im.paste(old,(0,0))
    # keep colour under see-through pixels, so edges don't go dark
    a=np.asarray(im).astype(np.float32); al=a[...,3:]/255
    rgbp=a[...,:3]*al; w=al.copy(); o=rgbp.copy(); ow=w.copy()
    for s in(2,6,16,40): o+=ndi.gaussian_filter(rgbp,(s,s,0))*.02; ow+=ndi.gaussian_filter(w,(s,s,0))*.02
    a[...,:3]=o/np.maximum(ow,1e-4); a=a.clip(0,255).astype(np.uint8); Image.fromarray(a[...,:3],'RGB').save(OUT+'branch.jpg',quality=88,subsampling=0); Image.fromarray(a[...,3],'L').save(OUT+'brancha.png',optimize=True)   # colour and outline apart: a third of the size
CC,CR=6,4     # pictures across and down the sheet, 512 pixels each
def more(sheet):
    """the newer leaves, grasses and barks, each drawn at 1024 and halved"""
    q=1024; R=random.Random(77); rn=np.random.default_rng(77)
    def cell(c,r,fn): b=Image.new('RGBA',(q,q),(0,0,0,0)); fn(ImageDraw.Draw(b),b); sheet.paste(b,(c*q,r*q))
    def jit(c,k,b=1): g=R.uniform(-k,k); return tuple(int(max(0,min(255,(v+g)*b))) for v in c)+(255,)
    def leaf(d,x,y,a,l,w,c,rib=True):
        ca,sa=math.cos(a),math.sin(a); P=[(0,0),(.28,.75),(.55,1),(.82,.55),(1,0),(.82,-.55),(.55,-1),(.28,-.75)]
        d.polygon([(x+u*l*ca-v*w*sa,y+u*l*sa+v*w*ca) for u,v in P],fill=c)
        if rib:      # one half in its own shade, a pale middle vein and thin side veins
            Q=[(0,0),(.28,.75),(.55,1),(.82,.55),(1,0)]; d.polygon([(x+u*l*ca-v*w*sa,y+u*l*sa+v*w*ca) for u,v in Q],fill=tuple(int(v*.80) for v in c[:3])+(255,)); li=tuple(min(255,int(v*1.22+6)) for v in c[:3])+(255,)
            for u in(.22,.42,.62):
                for e in(-1,1): d.line([x+u*l*ca,y+u*l*sa,x+(u+.18)*l*ca-e*w*.62*sa,y+(u+.18)*l*sa+e*w*.62*ca],fill=tuple(int(v*(.66 if e>0 else .84)) for v in c[:3])+(255,),width=2)
            d.line([x,y,x+l*ca,y+l*sa],fill=li,width=2)
    def spray(d,x,y,a,l,w,wood,tip,depth,spread=.75):
        """a branch to the right with something at every twig"""
        if depth==0 or l<24: tip(d,x,y,a); return
        n=4; px,py=x,y
        for i in range(n):
            a2=a+R.uniform(-.12,.12); ex,ey=px+l/n*math.cos(a2),py+l/n*math.sin(a2); d.line([px,py,ex,ey],fill=jit(wood,8),width=max(2,int(w*(1-.6*i/n)))); px,py=ex,ey
            for s in(-1,1): spray(d,px,py,a+s*R.uniform(.45,1)*spread,l*R.uniform(.36,.52)*(1.12-.12*i),w*.5,wood,tip,depth-1,spread)
        spray(d,px,py,a+R.uniform(-.2,.2),l*.4,w*.4,wood,tip,depth-1,spread)
    # golden larch: short tufts of needles along hanging twigs
    def larch(d,b):
        def tw(x,y,a,l,dp):
            ex,ey=x+l*math.cos(a),y+l*math.sin(a); d.line([x,y,ex,ey],fill=jit((84,64,44),8),width=max(3,int(l*.016)))
            for i in range(int(l/13)):
                t=i/(l/13); px,py=x+(ex-x)*t,y+(ey-y)*t; g=R.random(); c=(int(158+58*g),int(118+46*g),int(30+18*g))
                for _ in range(8): an=R.uniform(0,6.28); ln=R.uniform(12,23); d.line([px,py,px+ln*math.cos(an),py+ln*math.sin(an)],fill=jit(c,14),width=3)
            if dp:
                k=int(l/62)
                for i in range(1,k+1):
                    for s in(-1,1): tw(x+(ex-x)*i/k*.95,y+(ey-y)*i/k*.95,a+s*R.uniform(.55,.95),l*(1.05-i/k*.75)*R.uniform(.30,.46),dp-1)
        tw(8,q//2,0,q-70,1)
    cell(4,0,larch)
    def pine(d,b):
        def tip(d,x,y,a):
            g=R.uniform(-10,14)
            for _ in range(58): an=a+R.gauss(0,.95); ln=R.uniform(34,72); sh=R.uniform(.62,1.25); d.line([x,y,x+ln*math.cos(an),y+ln*math.sin(an)],fill=jit((58+g,82+g,50+g),8,sh),width=3)
        spray(d,6,q//2,0,q*.84,17,(96,62,40),tip,2,1.0)
    cell(5,0,pine)
    def alder(d,b):
        def tip(d,x,y,a):
            for _ in range(15): an=R.uniform(0,6.28); rr=R.uniform(4,46); l=R.uniform(24,42); sh=R.uniform(.55,1.25); c=(92,96,40) if R.random()<.72 else (140,120,44); leaf(d,x+rr*math.cos(an),y+rr*math.sin(an),R.uniform(0,6.28),l,l*.32,jit(c,10,sh))
        spray(d,6,q//2,0,q*.86,16,(74,62,52),tip,2,1.05)
    cell(4,1,alder)
    def oak(d,b):
        def tip(d,x,y,a):
            for _ in range(15): an=R.uniform(0,6.28); rr=R.uniform(4,50); l=R.uniform(28,48); sh=R.uniform(.55,1.25); c=[(150,80,34),(168,104,42),(120,58,28),(136,110,48)][int(R.random()*3.99)]; leaf(d,x+rr*math.cos(an),y+rr*math.sin(an),R.uniform(0,6.28),l,l*.34,jit(c,10,sh))
        spray(d,6,q//2,0,q*.86,18,(80,66,54),tip,2,1.05)
    cell(5,1,oak)
    def blades(n,c1,c2,lo,hi,bend,w,sp,head=None):
        def fn(d,b):
            for k in range(n):
                t=k/n; x=q/2+R.gauss(0,q*sp); a=-math.pi/2+R.gauss(0,bend); l=q*R.uniform(lo,hi); g=R.random(); c=jit(tuple(int(u*(1-g)+v*g) for u,v in zip(c1,c2)),8,.55+.55*t); P=[]; s=1 if a>-math.pi/2 else -1; cu=R.uniform(.1,.6)*s
                for i in range(10): u=i/9; P.append((x+l*u*math.cos(a+cu*u*u),q-3+l*u*math.sin(a+cu*u*u)))
                m=len(P)
                for i in range(m-1): d.line([P[i],P[i+1]],fill=c,width=max(2,int(R.choice(w)*(1.1-.75*i/m))))
                if head: head(d,P[-1],P[-2],k)
        return fn
    def ear(d,p,o,k):
        if k%3: return
        a=math.atan2(p[1]-o[1],p[0]-o[0])
        for i in range(11): u=i*7; leaf(d,p[0]+u*math.cos(a),p[1]+u*math.sin(a),a+(.5 if i%2 else -.5),17,4,jit((172,146,92),16),False)
    cell(0,2,blades(150,(96,104,44),(150,136,66),.42,.90,.24,(5,7,9),.15,ear))
    cell(1,2,blades(130,(92,90,50),(132,114,68),.45,.95,.30,(9,12,15),.10))
    def snowy(d,b):
        blades(95,(104,88,56),(140,118,76),.35,.8,.36,(6,8,10),.13)(d,b); a=np.asarray(b).astype(np.float32); al=a[...,3]/255; up=np.clip(al-np.roll(al,16,0),0,1); top=np.linspace(1,0,q)[:,None]; m=ss(.15,.9,blur(up,3)*2.2+.5*top-.08)*(al>.2); cap=np.zeros((q,q)); yy,xx=np.mgrid[0:q,0:q]; cap=ss(1.05,.92,np.hypot((xx-q/2)/(q*.30),(yy-q)/(q*.13)))
        a[...,:3]=a[...,:3]*(1-m[...,None])+np.array([214,224,238])*m[...,None]; a[...,:3]=a[...,:3]*(1-cap[...,None])+np.array([208,219,236])*cap[...,None]; a[...,3]=np.maximum(a[...,3],cap*255); b.paste(Image.fromarray(a.clip(0,255).astype(np.uint8),'RGBA'))
    cell(2,2,snowy)
    def fern(d,b):
        for k in range(11):
            a=-math.pi/2+(k-5)*.24+R.uniform(-.08,.08); l=q*R.uniform(.56,.80); cu=(k-5)*.13; c=[(104,92,38),(140,92,36),(82,94,40)][k%3]
            for i in range(46):
                u=i/46; an=a+cu*u*u*2; x=q/2+(k-5)*9+l*u*math.cos(a+cu*u*u); y=q-6+l*u*math.sin(a+cu*u*u); w=l*.20*math.sin(math.pi*min(1,.10+u*.92))**.8
                for s in(-1,1): leaf(d,x,y,an+s*1.12,w,w*.045+2.5,jit(c,9,.72+.5*u),False)
                d.ellipse([x-3,y-3,x+3,y+3],fill=jit((92,70,38),6))
    cell(3,2,fern)
    def heather(d,b):
        for k in range(120):
            x=q/2+R.gauss(0,q*.12); a=-math.pi/2+R.gauss(0,.46); l=q*R.uniform(.22,.62); ex,ey=x+l*math.cos(a),q-4+l*math.sin(a); d.line([x,q-4,ex,ey],fill=jit((84,66,50),10),width=4)
            for i in range(int(l/9)):
                u=.25+.75*i/(l/9); px,py=x+(ex-x)*u+R.gauss(0,6),q-4+(ey-q+4)*u+R.gauss(0,4); bl=u>.55 and k%3; d.ellipse([px-6,py-5,px+6,py+5],fill=jit((142,72,104) if bl else (74,80,44),16))
    cell(4,2,heather)
    def flowers(d,b):
        blades(75,(84,98,40),(124,124,56),.3,.62,.34,(5,7),.16)(d,b)
        for k in range(20):
            x=q/2+R.gauss(0,q*.16); a=-math.pi/2+R.gauss(0,.2); l=q*R.uniform(.42,.82); ex,ey=x+l*math.cos(a),q+l*math.sin(a); d.line([x,q,ex,ey],fill=jit((88,96,42),8),width=5); c=[(226,222,206),(214,172,44),(150,112,190),(226,222,206)][k%4]
            for i in range(9): leaf(d,ex,ey,i*.7,24,7,jit(c,10),False)
            d.ellipse([ex-8,ey-8,ex+8,ey+8],fill=jit((168,120,30),8))
    cell(5,2,flowers)
    # four barks side by side: oak, pine, grey dead wood, stone
    def barks(d,b):
        h=q//4; a=np.zeros((q,q,4),np.uint8); a[...,3]=255
        def n(sy,sx): v=ndi.gaussian_filter(rn.standard_normal((q,h)),(sy,sx),mode='wrap'); return v/v.std()
        def plates(ny,nx,sy,wob):
            """long plates between furrows; wraps round the trunk and up it"""
            p=np.stack([rn.random(ny*nx),rn.random(ny*nx)],1); P=np.concatenate([p+[e,f] for e in(-1,0,1) for f in(-1,0,1)])*[q/sy,h]; yy,xx=np.mgrid[0:q,0:h]; wy,wx=n(18,6)*wob/sy,n(14,5)*wob; dd,ii=cKDTree(P).query(np.stack([(yy/sy+wy).ravel(),(xx+wx).ravel()],1),k=2); return (dd[:,1]-dd[:,0]).reshape(q,h),(ii[:,0]%(ny*nx)).reshape(q,h)
        fine=n(9,1.1); grit=n(1.2,1.0); e,ii=plates(9,9,5.,5.); fu=ss(.5,9.,e+2.2*fine); tn=rn.random(81)[ii]; m=np.clip((.24+.80*fu)*(.82+.30*tn)*(1+.10*fine+.06*grit),.1,1.35); mo=ss(.9,1.7,n(40,16))*.55*fu
        for k,(c,g) in enumerate(((118,86),(102,98),(84,54))): a[:,:h,k]=np.clip((c*(1-mo)+g*mo)*m,0,255)
        e,ii=plates(11,6,2.2,4.); fu=ss(.8,6.,e+1.2*grit); tn=rn.random(66)[ii]; fl=ss(.0,.25,np.abs(n(16,10)))*.25+.75; t=np.clip(tn*.7+.3*ss(-.6,1.,n(40,20)),0,1); m=(.22+.80*fu)*(1+.09*n(3,3)+.06*grit)*fl
        for k,(c,e2) in enumerate(((104,142),(78,96),(62,68))): a[:,h:2*h,k]=np.clip((c*(1-t)+e2*t)*m,0,255)
        m=np.clip(.80+.13*n(70,1.6)+.10*n(20,3)+.05*grit-.62*ss(1.3,1.8,n(70,1.5)),.1,1.3)
        for k,c in enumerate((142,132,120)): a[:,2*h:3*h,k]=np.clip(c*m,0,255)
        m=np.clip(.85+.14*n(9,9)+.09*n(2,2)+.07*grit-.35*ss(.10,.0,np.abs(n(22,14))),.3,1.3)
        for k,c in enumerate((112,108,102)): a[:,3*h:,k]=np.clip(c*m,0,255)
        b.paste(Image.fromarray(a,'RGBA'))
    cell(0,3,barks)
    def willow(d,b):      # hangs down: the top edge is the branch
        for k in range(30):
            x=q*(.06+.88*k/30)+R.gauss(0,10); l=q*R.uniform(.55,.97); sw=R.uniform(-50,50); n=int(l/13)
            for i in range(n):
                u=i/n; px,py=x+sw*u*u,4+l*u; d.line([px,py,x+sw*(u+1/n)**2,4+l*(u+1/n)],fill=jit((120,104,52),8),width=3)
                for s in(-1,1): leaf(d,px,py,math.pi/2+s*R.uniform(.25,.7),R.uniform(26,42),4.5,jit((158,146,56) if R.random()<.5 else (122,124,58),12,.75+.4*R.random()),False)
    cell(1,3,willow)
    def acacia(d,b):
        def tip(d,x,y,a):
            for _ in range(11):
                an=a+R.gauss(0,1.2); l=R.uniform(44,84)
                for i in range(9): u=i/9; [leaf(d,x+l*u*math.cos(an),y+l*u*math.sin(an),an+s*1.2,13,4,jit((86,96,50),12,R.uniform(.6,1.2)),False) for s in(-1,1)]
        spray(d,6,q//2,0,q*.62,14,(116,92,66),tip,2,1.0)
    cell(2,3,acacia)
    def broom(d,b):
        for k in range(210):
            x=q/2+R.gauss(0,q*.05); a=-math.pi/2+R.gauss(0,.52); l=q*R.uniform(.35,.82); cu=R.uniform(-.3,.3); P=[(x+l*u*math.cos(a+cu*u),q-3+l*u*math.sin(a+cu*u)) for u in(0,.25,.5,.75,1)]; d.line(P,fill=jit((108,99,64) if k%3 else (96,80,58),14,.6+.55*k/210),width=5)
            for u in(.55,.7,.85,1.): px,py=x+l*u*math.cos(a+cu*u),q-3+l*u*math.sin(a+cu*u); an=a+R.uniform(-.8,.8); d.line([px,py,px+30*math.cos(an),py+30*math.sin(an)],fill=jit((112,106,68),14),width=4)
    cell(3,3,broom)
    def plume(d,p,o,k):
        if k%4: return
        a=math.atan2(p[1]-o[1],p[0]-o[0])
        for i in range(34): u=R.uniform(-20,46); an=a+R.uniform(-.7,.7); x,y=p[0]+u*math.cos(a),p[1]+u*math.sin(a); d.line([x,y,x+22*math.cos(an),y+22*math.sin(an)],fill=jit((150,120,88),14),width=4)
    cell(4,3,blades(64,(122,104,56),(160,136,80),.45,.88,.11,(7,9,11),.12,plume))
    def juniper(d,b):
        def tip(d,x,y,a):
            for _ in range(30): an=a+R.gauss(0,1.2); l=R.uniform(18,44); d.line([x,y,x+l*math.cos(an),y+l*math.sin(an)],fill=jit((62,82,50),12,R.uniform(.6,1.3)),width=5)
            if R.random()<.2: d.ellipse([x-7,y-7,x+7,y+7],fill=jit((150,44,30),8))
        for k in range(9): spray(d,q//2+R.gauss(0,24),q-6,-math.pi/2+(k-4)*.27,q*R.uniform(.34,.52),11,(84,66,50),tip,2,.8)
    cell(5,3,juniper)

class TM:
    def __init__(s): s.v=[]; s.i=[]
    def quadstrip(s,rows,nrm,ao):
        """rows of (left,right,vcoord)"""
        b=len(s.v)
        for k,(l,r,u,uv0,uv1) in enumerate(rows):
            for p,uv in((l,uv0),(r,uv1)): s.v.append((*p,*nrm(p),*uv,ao(p)))
        for k in range(len(rows)-1): a=b+k*2; s.i+=[a,a+1,a+3,a,a+3,a+2]
    def trunk(s,pts,rad,n,u0,u1,ao0=.6):
        b=len(s.v)
        for k,(p,r) in enumerate(zip(pts,rad)):
            for j in range(n+1):
                a=2*math.pi*j/n; c,d=math.cos(a),math.sin(a); s.v.append((p[0]+r*c,p[1],p[2]+r*d,c,.1,d,u0+(u1-u0)*j/n,.5+.5*((p[1]*.22)%1.0)*.98,ao0+(1-ao0)*min(1,k/2)))
        for k in range(len(pts)-1):
            for j in range(n): a=b+k*(n+1)+j; s.i+=[a,a+n+1,a+1,a+1,a+n+1,a+n+2]
def shift(t,du):
    """use the same leaf shapes from another part of the sheet"""
    t.v=[v[:6]+(v[6]+du,)+v[7:] if v[7]<=.5 else v for v in t.v]; return t
def palm(seed):
    R=random.Random(seed); t=TM(); p=[(0,-.3,0)]; x=0
    for k in range(1,7): x+=.03+.05*k*.3; p.append((x,k*1.05,.02*k))
    t.trunk(p,[.21,.17,.155,.15,.145,.14,.15],7,.78,.98,.7); top=p[-1]
    for j in range(15):
        a=j*2.4; c,d=math.cos(a),math.sin(a); el=.75-.085*j; L=2.7; w=.62; rows=[]
        for u in(0,.35,.7,1.):
            r=L*u*math.cos(el*(1-u*.5)); y=top[1]+L*(math.sin(el)*u-.62*u*u); q=(top[0]+c*r,y,top[2]+d*r); rows.append(((q[0]-d*w,q[1]-.12,q[2]+c*w),(q[0]+d*w,q[1]-.12,q[2]-c*w),u,(1+u*.5,.5),(1+u*.5,1.)))
        t.quadstrip(rows,lambda p:norm((c*.6,.8,d*.6)),lambda p:.6+.4*min(1,math.hypot(p[0]-top[0],p[2]-top[2])))
    return t
def bush():
    t=TM()
    for j in range(4): c,d=math.cos(j*.785),math.sin(j*.785); w=1.05; t.quadstrip([((-c*w,-.08,-d*w),(c*w,-.08,d*w),0,(1.51,.995),(1.99,.995)),((-c*w,1.45,-d*w),(c*w,1.45,d*w),1,(1.51,.51),(1.99,.51))],lambda p:norm((p[0],.9,p[2])),lambda p:.55 if p[1]<0 else 1)
    return t
def norm(v): l=math.sqrt(sum(c*c for c in v)) or 1; return tuple(c/l for c in v)
def spruce(H,Rb,tiers,per,seed,z0=.9,fat=.62):
    R=random.Random(seed); t=TM(); t.trunk([(0,-.3,0),(0,H*.4,0),(0,H*.93,0)],[.17*H/11,.11*H/11,.015],6,.78,.98)
    for k in range(tiers):
        f=k/(tiers-1); y=z0+(H-z0-.35)*f**.92; r=Rb*(1-f)**.82+.22; n=max(4,int(round(per*(1-.35*f)))); ph=R.random()*6.28
        for j in range(n):
            a=ph+2*math.pi*j/n+R.uniform(-.18,.18); rr=r*R.uniform(.84,1.12); c,d=math.cos(a),math.sin(a); w=rr*fat*R.uniform(.9,1.1); dr=.10+.30*(1-f)+R.uniform(-.05,.05); tl=R.uniform(-.25,.25)
            rows=[]
            for u,(q,up) in zip((0,.5,1),((.02,.10),(.55,.02-dr*.35),(1.0,-dr))):
                cx,cz=rr*q*c,rr*q*d; yy=y+rr*up; ww=w*(.55 if u==0 else .62 if u==.5 else .5); cup=-.10*rr
                rows.append(((cx-d*ww,yy+cup*u+tl*ww*.5,cz+c*ww),(cx+d*ww,yy+cup*u-tl*ww*.5,cz-c*ww),u,(u*.5,.0),(u*.5,.5)))
            t.quadstrip(rows,lambda p:norm((p[0],.75*rr+.0,p[2])),lambda p:.34+.66*min(1,math.hypot(p[0],p[2])/rr)*(.75+.25*f))
    a=.32
    for j in range(3): c,d=math.cos(j*1.05),math.sin(j*1.05); t.quadstrip([((-c*a,H-1.05,-d*a),(c*a,H-1.05,d*a),0,(.05,.1),(.05,.4)),((-c*.03,H+.15,-d*.03),(c*.03,H+.15,d*.03),1,(.5,.2),(.5,.3))],lambda p:(0,.8,.6),lambda p:1)
    return t
def birch(seed):
    R=random.Random(seed); t=TM(); p=[(0,-.3,0)]; x=z=0
    for k in range(1,6): x+=R.uniform(-.14,.14); z+=R.uniform(-.14,.14); p.append((x,k*1.9,z))
    t.trunk(p,[.14,.12,.10,.07,.045,.015],6,.52,.72)
    for k in range(15):
        y=2.6+k*.46; f=min(4.99,y/1.9); i=int(f); q=[p[i][c]*(1-f+i)+p[i+1][c]*(f-i) for c in range(3)]; a=k*2.4+R.uniform(-.3,.3); L=2.3*(1-.055*k)*R.uniform(.8,1.1); c,d=math.cos(a),math.sin(a); up=.62
        for o in(0,1):
            w=L*.42; ux,uy,uz=(-d*w,0,c*w) if o==0 else (-c*.3*w,w*.95,-d*.3*w)
            e=(q[0]+c*L,q[1]+L*up,q[2]+d*L); t.quadstrip([((q[0]-ux,q[1]-uy,q[2]-uz),(q[0]+ux,q[1]+uy,q[2]+uz),0,(.5,.0),(.5,.5)),((e[0]-ux,e[1]-uy,e[2]-uz),(e[0]+ux,e[1]+uy,e[2]+uz),1,(1,.0),(1,.5))],lambda p:norm((c,.8,d)),lambda p:.9)
    return t
def dead(seed):
    R=random.Random(seed); t=TM(); t.trunk([(0,-.3,0),(.05,2,0),(.12,4.2,.05),(.1,5.6,.1)],[.17,.13,.09,.05],6,.78,.98)
    for k in range(9):
        y=1.6+k*.42; a=k*2.2; L=R.uniform(.4,1.1); c,d=math.cos(a),math.sin(a); t.trunk([(0.06,y,0),(c*L,y+L*R.uniform(-.1,.35),d*L)],[.03,.006],3,.78,.98)
    return t
# the newer plants say where on the sheet they are in whole pictures (column, row)
def at(c,r,u,v): m=.004; return ((c+m+(1-2*m)*u)/CC*2,(r+m+(1-2*m)*v)/CR)
def bark(t,pts,rad,n,strip,ao0=.55,tile=2.2):
    """a round stem; rings go up and down the bark picture in turn. strip: 0 oak, 1 pine, 2 dead wood, 3 stone, 4 birch"""
    b=len(t.v); L=0; c0,r0,u0,uw=(1,1,.02,.46) if strip==4 else (0,3,strip*.25+.01,.23)
    for k,(p,r) in enumerate(zip(pts,rad)):
        if k: L+=math.dist(p,pts[k-1])
        a=[pts[min(k+1,len(pts)-1)][i]-pts[max(k-1,0)][i] for i in range(3)]; a=norm(a); e=norm((a[1],-a[0],0)) if abs(a[2])<.9 else (1,0,0); f=(a[1]*e[2]-a[2]*e[1],a[2]*e[0]-a[0]*e[2],a[0]*e[1]-a[1]*e[0]); q=L/tile%2; q=q if q<1 else 2-q
        for j in range(n+1):
            g=2*math.pi*j/n; c,d=math.cos(g),math.sin(g); m=[e[i]*c+f[i]*d for i in range(3)]; w=1-abs(2*j/n-1); t.v.append((p[0]+r*m[0],p[1]+r*m[1],p[2]+r*m[2],*norm((m[0],m[1]+.1,m[2])),*at(c0,r0,u0+uw*w,q),ao0+(1-ao0)*min(1,k/2)))
    for k in range(len(pts)-1):
        for j in range(n): a=b+k*(n+1)+j; t.i+=[a,a+n+1,a+1,a+1,a+n+1,a+n+2]
def frond(t,p,d,L,W,cell,droop=.0,roll=0.,ao=(.6,1.),nup=.7,seg=2):
    """a flat leaf picture that grows from p along d; roll turns it about its own length"""
    d=norm(d); h=norm((-d[2],0,d[0])) if abs(d[1])<.98 else (1,0,0); u=(h[1]*d[2]-h[2]*d[1],h[2]*d[0]-h[0]*d[2],h[0]*d[1]-h[1]*d[0]); c,s=math.cos(roll),math.sin(roll); w=[h[i]*c+u[i]*s for i in range(3)]; rows=[]
    for k in range(seg+1):
        f=k/seg; m=[p[i]+d[i]*L*f for i in range(3)]; m[1]-=droop*L*f*f; ww=W/2; rows.append(([m[i]-w[i]*ww for i in range(3)],[m[i]+w[i]*ww for i in range(3)],f,at(*cell,f,0),at(*cell,f,1)))
    b=len(t.v); N=norm((d[0]*.6,nup,d[2]*.6))
    for l,r,f,a0,a1 in rows:
        for q,e in((l,a0),(r,a1)): t.v.append((*q,*N,*e,ao[0]+(ao[1]-ao[0])*f))
    for k in range(seg): a=b+k*2; t.i+=[a,a+1,a+3,a,a+3,a+2]
def cross(t,n,W,H,cell,y=-.08,lean=0.,at0=(0,0),ph=0.,ao=.5):
    """upright pictures through each other"""
    for j in range(n):
        a=ph+j*math.pi/n; c,d=math.cos(a),math.sin(a); b=len(t.v); lx,lz=-d*lean*H,c*lean*H
        for s,v in((-1,0),(1,0),(-1,1),(1,1)): t.v.append((at0[0]+s*c*W+v*lx,y+v*H,at0[1]+s*d*W+v*lz,*norm((s*c*.5,.9,s*d*.5)),*at(*cell,.5+.5*s,1-v),ao if v==0 else 1.))
        t.i+=[b,b+1,b+3,b,b+3,b+2]
def stem(R,H,r,n=5,wob=.12):
    p=[(0,-.35,0)]; x=z=0
    for k in range(1,n+1): x+=R.uniform(-wob,wob); z+=R.uniform(-wob,wob); p.append((x,H*k/n,z))
    return p,[r*(1.35 if k==0 else 1)*(1-.86*k/n) for k in range(n+1)]
def along(p,y):
    for a,b in zip(p,p[1:]):
        if y<=b[1]: f=(y-a[1])/(b[1]-a[1]); return tuple(a[i]+(b[i]-a[i])*f for i in range(3))
    return p[-1]
def oldspruce(seed,H=15.5,snow=False):
    """broad, heavy, with branches that hang and turn up, and gaps where some broke off"""
    R=random.Random(seed); t=TM(); p,r=stem(R,H,.30,5,.05); bark(t,p,r,7,0); n=16; fir=(0 if snow else 2,0)
    for k in range(n):
        f=k/(n-1); y=1.5+(H-1.9)*f**.95; L=3.7*(1-f)**.72+.35; m=max(4,int(8*(1-.4*f)))
        for j in range(m):
            if R.random()<.10 and f<.8: continue
            a=k*1.3+6.283*j/m+R.uniform(-.25,.25); l=L*R.uniform(.72,1.12); frond(t,along(p,y),(math.cos(a),.10-.28*(1-f),math.sin(a)),l,l*(.86 if j%2 else .62),fir,.24*(1-f)+.06,R.uniform(-.3,.3) if j%2 else R.choice((-1,1))*R.uniform(.9,1.25),(.30,.95),.75)
    cross(t,2,.34,1.2,fir,H-.9); return t
def bent(seed):
    """a young spruce bowed down by snow"""
    R=random.Random(seed); t=TM(); H=5.2; p=[(0,-.3,0)]+[(1.9*(k/6)**2.4,H*(k/6-.17*(k/6)**4),.1*math.sin(k)) for k in range(1,7)]; bark(t,p,[.10,.085,.07,.055,.04,.025,.01],5,0)
    for k in range(9):
        f=k/8; q=p[min(6,1+int(f*5.5))]; L=1.35*(1-f)+.42
        for j in range(5): a=k*1.1+j*1.257+R.uniform(-.2,.2); frond(t,(q[0],q[1]-.3*(1-f),q[2]),(math.cos(a),-.35,math.sin(a)),L*R.uniform(.85,1.1),L*.9,(0,0),.42,0,(.4,1),.85)
    frond(t,p[5],(.8,-.5,.05),1.1,.9,(0,0),.7,0,(.6,1),.9); return t
def larch(seed):
    R=random.Random(seed); t=TM(); H=14.5; p,r=stem(R,H,.23,5,.09); bark(t,p,r,6,1)
    for k in range(24):
        f=k/23; y=2.4+(H-2.9)*f; L=(2.7*(1-f)**.8+.5)*R.uniform(.8,1.15)
        for j in range(3 if f<.75 else 2): a=k*2.1+j*2.09+R.uniform(-.3,.3); frond(t,along(p,y),(math.cos(a),.12,math.sin(a)),L,L*.74,(4,0),.28,R.choice((-1,1))*R.uniform(.3,1.15),(.5,1.),.7)
    cross(t,2,.30,1.1,(4,0),H-.8); return t
def pine(seed,H=14.):
    """a bare orange trunk and a flat, uneven crown"""
    R=random.Random(seed); t=TM(); p,r=stem(R,H,.24,6,.20); bark(t,p,r,7,1)
    for k in range(4): y=3+k*1.5; a=R.uniform(0,6.28); q=along(p,y); bark(t,[q,(q[0]+.9*math.cos(a),y+R.uniform(-.1,.3),q[2]+.9*math.sin(a))],[.035,.008],3,2)
    for k in range(13):
        f=k/12; y=H*(.58+.41*f); a=k*2.4; L=(2.9*(1-f**1.7)+.8)*R.uniform(.75,1.15); q=along(p,y); e=(q[0]+L*.62*math.cos(a),y+L*.30,q[2]+L*.62*math.sin(a)); bark(t,[q,e],[.06*(1-.5*f),.02],3,1,.8)
        for o in range(4): b=a+(o-1.5)*.75; frond(t,e if o%2 else tuple((q[i]+e[i])/2 for i in range(3)),(math.cos(b),.35,math.sin(b)),L*.62,L*.62,(5,0),.12,R.uniform(-.9,.9),(.5,1.),.85,1)
    return t
def broad(seed,H,Rc,cell,strip,rad,stems=1,low=.30,flat=1.,n=15,W=.95):
    """a leaf tree: a stem that forks, and leaf pictures at the ends of the limbs"""
    R=random.Random(seed); t=TM()
    for s in range(stems):
        a0=s*6.283/stems+R.uniform(-.3,.3); lean=0 if stems==1 else .20; p,r=stem(R,H*(.80 if s==0 else R.uniform(.62,.78)),rad,4,.16); p=[(x+math.cos(a0)*lean*max(0,y)+(.12*math.cos(a0) if stems>1 else 0),y,z+math.sin(a0)*lean*max(0,y)+(.12*math.sin(a0) if stems>1 else 0)) for x,y,z in p]; bark(t,p,r,7 if stems==1 else 5,strip); m=n//stems+(3 if stems>1 else 0); top=p[-1][1]
        for k in range(m):
            f=k/(m-1); y=H*low+(top-H*low)*f; a=a0+k*2.4; q=along(p,y); el=.25+.85*f; L=Rc*(1-.45*f**2)*R.uniform(.8,1.1); d=(math.cos(a)*math.cos(el),math.sin(el)*flat,math.sin(a)*math.cos(el)); e=tuple(q[i]+d[i]*L*.45 for i in range(3)); bark(t,[q,e],[max(.03,rad*.34*(1-.5*f)),.018],3,strip,.7)
            for o in range(3): b=a+(o-1)*.85; g=el*.7+R.uniform(-.25,.35); frond(t,e if o!=1 else tuple((q[i]*.35+e[i]*.65) for i in range(3)),(math.cos(b)*math.cos(g),math.sin(g)*flat,math.sin(b)*math.cos(g)),L*.66,L*.66*W,cell,.14,R.uniform(-1.2,1.2) if flat>.7 else R.uniform(-.3,.3),(.48,1.),.8,1)
    return t
def willow(seed):
    R=random.Random(seed); t=TM(); p,r=stem(R,4.2,.34,3,.12); r=[.44,.34,.30,.22]; bark(t,p,r,8,0)
    for k in range(9):
        a=k*2.4+R.uniform(-.2,.2); f=k/8; q=along(p,2.4+1.7*f); L=2.6*(1-.35*f); m=(q[0]+L*.55*math.cos(a),q[1]+1.5+1.1*f,q[2]+L*.55*math.sin(a)); e=(q[0]+L*math.cos(a),m[1]+.1,q[2]+L*math.sin(a)); bark(t,[q,m,e],[.10,.055,.02],4,0,.8)
        for o in range(3):
            g=(m,e,((m[0]+e[0])/2,m[1]+.4,(m[2]+e[2])/2))[o]; b=a+(1.57 if o==2 else .4*(o*2-1)); W=1.5; H=2.7+.7*(1-f); c,d=math.cos(b),math.sin(b); i0=len(t.v)
            for s,v in((-1,0),(1,0),(-1,1),(1,1)): t.v.append((g[0]-d*s*W+c*.35*(1-v),g[1]+.35-H*(1-v),g[2]+c*s*W+d*.35*(1-v),*norm((c*.7,.6,d*.7)),*at(1,3,.5+.5*s,1-v),.62 if v==0 else 1.))
            t.i+=[i0,i0+1,i0+3,i0,i0+3,i0+2]
    return t
def palm2(seed,H,lean,n,L):
    R=random.Random(seed); t=TM(); p=[(0,-.3,0)]+[(lean*(k/7)**1.8*H,H*k/7,.03*k) for k in range(1,8)]; bark(t,p,[.30 if H<4 else .22]+[.24 if H<4 else .15]*6+[.19],7,0,.7,.9); top=p[-1]
    for j in range(n): a=j*2.4; el=.95-1.25*j/n; frond(t,top,(math.cos(a)*math.cos(el),math.sin(el),math.sin(a)*math.cos(el)),L*R.uniform(.88,1.1),1.35,(2,1),.55,R.uniform(-.2,.2),(.55,1.),.8,3)
    for j in range(5): a=j*1.26; frond(t,(top[0],top[1]-.15,top[2]),(math.cos(a)*.35,-1,math.sin(a)*.35),L*.5,.8,(3,3),0,0,(.4,.7),.4,1)
    return t
def fallen(seed):
    R=random.Random(seed); t=TM(); p=[(-1.9,.10,0),(-.7,.17,.05),(.6,.19,.0),(1.9,.13,-.06)]; bark(t,[(-1.93,.10,0)]+p+[(1.93,.13,-.06)],[.01,.21,.20,.18,.14,.01],8,2,.75)
    for k in range(5): x=-1+k*.62; a=R.uniform(.3,2.8); bark(t,[(x,.2,0),(x+.25,.2+.55*math.sin(a),.55*math.cos(a))],[.045,.01],3,2,.8)
    cross(t,2,.42,.55,(3,2),-.05,0,(-1.5,.35)); return t
def stump(seed):
    R=random.Random(seed); t=TM(); n=9; bark(t,[(0,-.15,0),(0,.12,0),(.02,.52,0)],[.44,.30,.25],n,0); b=len(t.v); t.v.append((.02,.50,0,0,1,0,*at(0,3,.62,.5),1.))
    for j in range(n+1): g=6.283*j/n; t.v.append((.02+.25*math.cos(g),.52+R.uniform(-.02,.07),.25*math.sin(g),0,1,0,*at(0,3,.62+.10*math.cos(g),.5+.03*math.sin(g)),.9))
    for j in range(n): t.i+=[b,b+1+(j+1)%n,b+1+j]
    for j in range(5): g=j*1.26+.3; bark(t,[(.2*math.cos(g),.14,.2*math.sin(g)),(.62*math.cos(g),-.06,.62*math.sin(g))],[.09,.03],4,0,.6)
    return t
def shrub(cell,n,W,H,off=.0):
    t=TM(); cross(t,n,W,H,cell)
    if off: cross(t,2,W*.7,H*.72,cell,-.08,0,(off,off*.6),.5); cross(t,2,W*.75,H*.66,cell,-.08,0,(-off*.7,off*.8),.9)
    return t
def pebbles():
    """a few stones and two twigs for the ground close to the wheels"""
    R=random.Random(9); t=TM()
    for k in range(6):
        x,z,r=R.uniform(-.42,.42),R.uniform(-.42,.42),R.uniform(.025,.075); b=len(t.v); n=5; t.v.append((x,r*.72,z,0,1,0,*at(0,3,.87,.5),1.))
        for j in range(n): g=6.283*j/n+k; q=r*R.uniform(.8,1.2); t.v.append((x+q*math.cos(g),-.01,z+q*math.sin(g),*norm((math.cos(g),.7,math.sin(g))),*at(0,3,.87+.08*math.cos(g),.5+.03*math.sin(g)),.55))
        for j in range(n): t.i+=[b,b+1+(j+1)%n,b+1+j]
    for k in range(2): a=R.uniform(0,6.28); x,z=R.uniform(-.2,.2),R.uniform(-.2,.2); bark(t,[(x,.012,z),(x+.34*math.cos(a),.03,z+.34*math.sin(a))],[.011,.005],3,2)
    return t
def tuft():
    t=TM()
    for j in range(3): c,d=math.cos(j*1.047),math.sin(j*1.047); w=.34; t.quadstrip([((-c*w,-.05,-d*w),(c*w,-.05,d*w),0,(.02,.99),(.48,.99)),((-c*w,.62,-d*w),(c*w,.62,d*w),1,(.02,.51),(.48,.51))],lambda p:(0,1,0),lambda p:.55 if p[1]<0 else 1)
    return t
def trees():
    L=[('tree0',spruce(12.5,2.5,13,7,1)),('tree1',spruce(14.5,1.95,15,6,2,1.3)),('tree2',birch(3)),('tree3',dead(4)),('tree4',spruce(4.2,1.35,7,6,5,.25)),('tree5',shift(spruce(12.,2.6,12,7,11,1.5),1.)),('tree6',shift(birch(13),1.)),('tree7',bush()),('tree8',palm(3)),('tuft',tuft())]
    N=[('tree9',oldspruce(21)),('tree10',bent(22)),('tree11',larch(23)),('tree12',pine(24)),('tree13',oldspruce(25,14.,True)),('tree14',broad(26,8.,2.6,(4,1),0,.13,3,.25)),('tree15',willow(27)),('tree16',broad(28,11.,4.4,(5,1),0,.36,1,.26,1.,19)),('tree17',broad(29,8.5,3.2,(3,0),2,.20,1,.24,1.,15)),('tree18',palm2(30,8.2,.22,17,3.0)),('tree19',palm2(31,2.6,.05,19,2.6)),('tree20',broad(32,6.2,4.3,(2,3),1,.20,2,.50,.42,18,1.05)),('tree21',shrub((3,3),3,1.05,1.35,.45)),('tree22',fallen(33)),('tree23',stump(34)),('tree24',shrub((4,3),3,.95,2.1,.55)),('tree25',shrub((5,3),3,1.0,1.7,.4)),('pebble',pebbles())]
    with open(ROOT+'/assets/trees.bin','wb') as f:
        f.write(struct.pack('<4sI',b'JOT1',len(L+N)))
        for n,t in L+N:
            f.write(struct.pack('<16sII',n.encode(),len(t.v),len(t.i))); 
            o=(4/CC,2/CR) if (n,t) in L else (1,1)      # the first nine were drawn on a smaller sheet
            for v in t.v: f.write(struct.pack('<8f4B',*v[:6],v[6]/2*o[0],v[7]*o[1],int(v[8]*255),0,0,255))
            f.write(struct.pack(f'<{len(t.i)}I',*t.i)); print(n,len(t.i)//3,'triangles')

# ------------------------------------------------------------------ letters and icons
def sheet():
    from fontTools.ttLib import TTFont
    tt=TTFont(ROOT+'/tools/barlow-condensed-latin-600-normal.woff2'); tt.flavor=None; tt.save('/tmp/font.ttf')
    A=Image.new('L',(1024,1024),0); meta=[]; x=y=2; rowh=0
    def put(im):
        nonlocal x,y,rowh
        if x+im.width+3>1024: x=2; y+=rowh+3; rowh=0
        A.paste(im,(x,y)); r=(x,y,im.width,im.height); x+=im.width+3; rowh=max(rowh,im.height); return r
    for size in(30,64):
        fo=ImageFont.truetype('/tmp/font.ttf',size); asc,desc=fo.getmetrics(); meta.append(f'font {size} {asc} {desc}')
        for ch in ''.join(chr(c) for c in range(32,127))+'°·²–':
            b=fo.getbbox(ch); w=max(1,b[2]-b[0]); hh=max(1,b[3]-b[1]); im=Image.new('L',(w,hh),0); ImageDraw.Draw(im).text((-b[0],-b[1]),ch,font=fo,fill=255); r=put(im); meta.append(f'c {ord(ch)} {r[0]} {r[1]} {r[2]} {r[3]} {b[0]} {b[1]} {fo.getlength(ch):.2f}')
    I=512
    def icon(name,fn,size=112):
        im=Image.new('L',(I,I),0); fn(ImageDraw.Draw(im)); r=put(im.resize((size,size),Image.LANCZOS)); meta.append(f'i {name} {r[0]} {r[1]} {r[2]} {r[3]}')
    y+=rowh+3; x=2; rowh=0; W=34
    def arc(d,c,r,a,b,w=W): d.arc([c[0]-r,c[1]-r,c[0]+r,c[1]+r],a,b,fill=255,width=w)
    def ln(d,p,w=W):
        d.line(p,fill=255,width=w,joint='curve')
        for q in(p[0],p[-1]): d.ellipse([q[0]-w/2,q[1]-w/2,q[0]+w/2,q[1]+w/2],fill=255)
    def rr(d,b,r,w=W,f=None): d.rounded_rectangle(b,r,fill=f,outline=255,width=w)
    icon('winch',lambda d:(ln(d,[(256,40),(256,190)]),rr(d,[206,180,306,250],20,f=255),arc(d,(256,340),92,-80,190),ln(d,[(166,350),(140,300)],30)))
    def lock(d):
        for q in((96,110),(416,110),(96,402),(416,402)): rr(d,[q[0]-42,q[1]-74,q[0]+42,q[1]+74],20,f=255)
        ln(d,[(96,110),(416,110)],26); ln(d,[(96,402),(416,402)],26); ln(d,[(256,110),(256,402)],26); ln(d,[(206,206),(306,306)],30); ln(d,[(306,206),(206,306)],30)
    icon('lock',lock)
    def light(d): d.pieslice([40,110,320,402],90,270,fill=255); d.rectangle([178,110,230,402],fill=255); [ln(d,[(280,150+k*70),(450,150+k*70+(k-1.5)*26)],28) for k in range(4)]
    icon('light',light)
    icon('cam',lambda d:(rr(d,[50,150,462,410],46),d.rounded_rectangle([180,96,332,160],20,fill=255),arc(d,(256,280),74,0,360)))
    icon('map',lambda d:(d.polygon([(60,130),(190,80),(322,130),(452,80),(452,382),(322,432),(190,382),(60,432)],outline=255,width=30),ln(d,[(190,90),(190,380)],24),ln(d,[(322,135),(322,425)],24)))
    icon('menu',lambda d:[ln(d,[(100,150+k*106),(412,150+k*106)],40) for k in range(3)])
    icon('recover',lambda d:(arc(d,(256,266),150,-50,230,40),d.polygon([(330,40),(330,210),(456,140)],fill=255)))
    icon('hand',lambda d:(arc(d,(256,256),140,0,360,34),ln(d,[(256,180),(256,268)],38),d.ellipse([234,306,278,350],fill=255),arc(d,(256,256),216,-50,50,30),arc(d,(256,256),216,130,230,30)))
    icon('fuel',lambda d:(rr(d,[90,70,310,440],26),d.rectangle([130,115,270,220],fill=255),ln(d,[(310,240),(372,240),(372,360),(430,360),(430,190),(370,130)],26)))
    icon('engine',lambda d:(rr(d,[120,170,380,390],24),ln(d,[(180,110),(320,110)],30),ln(d,[(250,110),(250,170)],30),ln(d,[(60,220),(60,340)],30),ln(d,[(60,280),(120,280)],30),ln(d,[(450,200),(450,360)],30),ln(d,[(380,280),(450,280)],30)))
    icon('left',lambda d:d.polygon([(350,70),(350,442),(110,256)],fill=255)); icon('right',lambda d:d.polygon([(162,70),(162,442),(402,256)],fill=255))
    def wheel(d):
        arc(d,(256,256),236,0,360,42); d.ellipse([196,196,316,316],fill=255); d.polygon([(40,230),(256,206),(472,230),(472,276),(256,300),(40,276)],fill=255); d.polygon([(226,256),(286,256),(278,470),(234,470)],fill=255)
    icon('wheel',wheel,250)
    def pedal(d,n):
        rr(d,[110,40,402,472],54,26); [d.rounded_rectangle([160,96+k*(330/n),352,96+k*(330/n)+34],14,fill=255) for k in range(n)]
    icon('gas',lambda d:pedal(d,6),160); icon('brake',lambda d:(rr(d,[50,130,462,382],54,26),[d.rounded_rectangle([110+k*76,180,146+k*76,332],14,fill=255) for k in range(4)]),160)
    icon('dot',lambda d:d.ellipse([16,16,496,496],fill=255),128); icon('ring',lambda d:arc(d,(256,256),244,0,360,18),160); icon('arrow',lambda d:d.polygon([(256,30),(440,460),(256,370),(72,460)],fill=255),64)
    def soft(d): [d.ellipse([256-r,256-r,256+r,256+r],fill=int(255*(1-r/256)**1.5)) for r in range(255,0,-2)]
    icon('soft',soft,96); im=Image.new('L',(8,8),255); r=put(im); meta.append(f'i white {r[0]+2} {r[1]+2} 4 4')
    print('sheet used to',y+rowh); w=Image.new('LA',A.size); w.putalpha(A); w=Image.merge('LA',(Image.new('L',A.size,255),A)); w.save(OUT+'ui.png'); open(OUT+'ui.txt','w').write('\n'.join(meta))
def appicon():
    n=432; im=Image.new('RGB',(n*2,n*2)); d=ImageDraw.Draw(im); m=n*2
    for y in range(m): t=y/m; d.line([0,y,m,y],fill=tuple(int(a*(1-t)+b*t) for a,b in zip((28,38,74),(240,136,72))))
    d.polygon([(0,560),(180,330),(300,450),(470,250),(650,470),(864,360),(864,864),(0,864)],fill=(58,66,104)); d.polygon([(0,700),(864,560),(864,864),(0,864)],fill=(226,232,246))
    for x,h in((90,240),(210,170),(760,260),(660,150)):
        for k in range(3): d.polygon([(x,640-h+k*h*.22),(x-h*(.16+.09*k),640-h*.62+k*h*.27),(x+h*(.16+.09*k),640-h*.62+k*h*.27)],fill=(22,40,48))
    d.polygon([(214,560),(300,545),(352,420),(600,420),(612,540),(650,550),(650,668),(214,668)],fill=(196,74,36)); d.polygon([(330,535),(368,446),(470,446),(470,535)],fill=(24,28,36)); d.polygon([(486,446),(580,446),(588,535),(486,535)],fill=(24,28,36)); d.rectangle([200,632,670,672],fill=(24,26,30)); d.rectangle([222,574,250,606],fill=(255,244,200))
    for x in(310,560): d.ellipse([x-78,600,x+78,756],fill=(20,21,24)); d.ellipse([x-36,642,x+36,714],fill=(140,146,156))
    d.polygon([(0,740),(864,700),(864,864),(0,864)],fill=(226,232,246)); im.resize((192,192),Image.LANCZOS).save(ROOT+'/android/res/drawable/icon.png')
for n in sys.argv[1:] or ['ground','buildings','branches','trees','sheet','appicon']: globals()[n]()

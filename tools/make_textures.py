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
def ground():
    global S,F
    one=np.ones((S,S,3),np.float32)
    # 0 fresh snow: soft wind texture with grains
    cr=spec(3,60,1.25,61,.45,1.9); h=spec(2,14,1.2,1)*.38+np.minimum(cr,.55)*.62+spec(10,60,1.0,2)*.14+spec(90,250,.2,3)*.10   # wind crust: long low ridges with a sharp lee
    layer(0,one*rgb(.86,.90,.96)*(1+.02*spec(3,40,.8,4))[...,None],h,.62+.05*spec(30,200,.3,5),.55)
    # 1 pressed snow: crumbly plates, a little dirty
    d1,d2,i=cells(900,6); cr=ss(0,3.5,d2-d1); h=cr*.6+spec(5,40,1,7)*.35+spec(60,250,.2,8)*.12
    c=mix(one*rgb(.68,.71,.76),one*rgb(.77,.81,.87),np.clip(cr*.7+.3*ss(-1,1,spec(3,20,1,9)),0,1)); layer(1,c,h,.46+.10*(1-cr),.75)
    # 2 mud: lumps, smears, wet hollows
    h=spec(3,18,1.3,10)*.7+spec(14,70,1.0,11)*.38+spec(60,250,.5,12)*.13; w=ss(.2,-1.1,h)
    c=mix(one*rgb(.115,.072,.040),one*rgb(.045,.028,.017),w)*(1+.12*spec(8,120,.7,13))[...,None]; layer(2,c,np.maximum(h,-1.0),.78-.52*w,1.5)
    # 3 rock: layered, cracked
    r1=1-np.abs(spec(2,20,1.4,14)); r2=1-np.abs(spec(8,60,1.2,15)); d1,d2,i=cells(38,16); ck=ss(0,5,d2-d1+2*spec(10,60,1,17)); h=r1*.7+r2*.35+ck*.6+spec(60,250,.4,18)*.10
    g=np.random.default_rng(1).random(38)[i]*.3+.85; h-=.35*(ss(.0,1.2,np.abs(spec(2,30,1.2,62,.35,2.2)))<.10)*1.; c=(one*rgb(.215,.205,.20))*(g*(1+.13*spec(4,90,.8,19)))[...,None]; c=mix(c,one*rgb(.28,.24,.19),ss(.6,1.8,spec(3,16,1,20))*.5); c*=(.45+.55*ck)[...,None]; layer(3,c,h,.80+.05*spec(20,200,.4,21),1.6)
    # 4 lake ice: clear dark blue, white cracks, frozen bubbles
    def cracks(n,seed,wd,wob): d1,d2,_=cells(n,seed); return np.exp(-np.maximum(d2-d1+wob*spec(6,40,1,seed+50),0)/wd)
    keep=ss(-.6,.5,spec(1,6,1.2,29)); c1=cracks(7,22,1.6,1.2)*keep; c2=cracks(24,23,1.0,.8)*.55*ss(-.2,.8,spec(1,8,1.2,24)); c3=cracks(90,24,.8,.5)*.16; ck=np.clip(c1+c2+c3,0,1); cl=ss(-.4,1.8,spec(1,8,1.3,25))
    d1,d2,i=cells(420,26); rr=np.random.default_rng(3).random(420)[i]*4.5; bub=ss(rr,rr-1.5,d1)*(rr>1.6)
    c=mix(one*rgb(.020,.055,.075),one*rgb(.10,.19,.23),cl*.8); c=mix(c,one*rgb(.55,.68,.74),np.clip(ck*.75,0,1)); c=mix(c,one*rgb(.45,.58,.65),bub*.55)
    layer(4,c,-ck*.4+spec(4,40,1.2,27)*.06,.07+.33*ck+.15*cl*.5+.1*bub,.55,np.ones((S,S)))
    # 5 frozen earth with needles and small stones
    d1,d2,i=cells(1500,28); d1=d1+.7*spec(12,70,1,80); rr=2+np.random.default_rng(5).random(1500)[i]*4; st=ss(rr,rr-2.5,d1); tone=np.random.default_rng(6).random(1500)[i]
    M=1024*F; im=Image.new('L',(M,M),0); dr=ImageDraw.Draw(im); R=random.Random(4)
    for _ in range(5200):
        x,y,a=R.random()*M,R.random()*M,R.random()*6.28; l=R.uniform(8,26)*F
        for ox in(-M,0,M):
            for oy in(-M,0,M):
                if -40*F<x+ox<M+40*F and -40*F<y+oy<M+40*F: dr.line([x+ox,y+oy,x+ox+l*math.cos(a),y+oy+l*math.sin(a)],fill=R.randint(90,255),width=2*F)
    nd=np.asarray(im.resize((S,S),Image.LANCZOS),np.float32)/255; h=st*1.0+spec(4,40,1,30)*.5+nd*.5+spec(60,250,.3,31)*.12
    c=one*rgb(.075,.052,.034)*(1+.2*spec(4,80,.7,32))[...,None]; c=mix(c,one*rgb(.20,.115,.055),nd*.7); c=mix(c,(one*rgb(.21,.20,.19))*(.6+.7*tone)[...,None],st); layer(5,c,h,.88-.1*st,1.1)
    # 6 sand: wind ripples
    y,x=np.mgrid[0:S,0:S]/S*2*np.pi; rp=np.sin(y*22+x*4+spec(1,6,1.3,40)*1.5+spec(4,16,1.2,41)*.5); h=(rp*.5+.5)**1.4*1.1+spec(6,50,1,42)*.18+spec(90,250,.1,43)*.10
    c=mix(one*rgb(.40,.255,.125),one*rgb(.52,.35,.185),np.clip(h/1.3+.05*spec(100,250,0,44),0,1)); layer(6,c,h,.86+.04*spec(60,250,.2,45),.62)
    # 7 autumn grass: blades over earth
    im=Image.new('RGB',(M,M),(30,24,14)); dr=ImageDraw.Draw(im); R=random.Random(14)
    for k in range(26000):
        x0,y0=R.random()*M,R.random()*M; a=R.gauss(-1.57,.75); l=R.uniform(12,44)*F; t=k/26000; g=R.random(); col=(int((52+58*g)*(.45+.75*t)),int((56+38*g)*(.45+.75*t)),int((22+18*g)*(.45+.75*t)))
        for ox in(-M,0,M):
            for oy in(-M,0,M):
                if -50*F<x0+ox<M+50*F and -50*F<y0+oy<M+50*F: dr.line([x0+ox,y0+oy,x0+ox+l*math.cos(a),y0+oy+l*math.sin(a)],fill=col,width=R.choice([3,4,5,6]))
    a=np.asarray(im.resize((S,S),Image.LANCZOS),np.float32)/255; lum=a.mean(-1); layer(7,a**2.2*1.15,lum*6+spec(4,30,1,46)*.25,np.full((S,S),.85),.9)
    # 8 old asphalt: stones in tar, patches and cracks
    d1,d2,i=cells(5200,47); d1=d1+.4*spec(20,110,1,81); tn=np.random.default_rng(8).random(5200)[i]; st=ss(3.6,1.6,d1); h=st*.8+spec(3,30,1,48)*.2; c=mix(one*rgb(.040,.040,.043),(one*rgb(.125,.122,.118))*(.55+.8*tn)[...,None],st); d1,d2,i=cells(9,49); ck=np.exp(-np.maximum(d2-d1+1.4*spec(8,60,1,51),0)/1.3)*ss(-.3,.6,spec(1,6,1.2,52)); c=mix(c,one*rgb(.012,.012,.012),ck*.9); c*=(1+.10*spec(1,10,1.2,53))[...,None]; layer(8,c,h-ck*1.2,.74-.10*st+.0*ck,.8)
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
    # 10 gravel: stones of three sizes bedded in grit
    h=spec(40,250,.3,64)*.10; c=(one*rgb(.12,.10,.082))*(1+.2*spec(30,250,.3,65))[...,None]
    for n,rad,sd in((9000,1.9,66),(2600,4.1,67),(420,8.4,68)):
        d1,d2,i=cells(n,sd); q=np.random.default_rng(sd).random((n,3)); rr=(rad*(.45+.75*q[:,0]))[i]*(q[:,1]<.62)[i]+1e-3; e=np.minimum(d1+.10*rad*spec(8,60,1,sd+9),d1*1.3); dome=np.sqrt(np.clip(1-(e/rr)**2,0,1)); st=ss(0,.35,dome); tone=.55+.8*q[:,2][i]; warm=q[:,1][i]*1.6; c=mix(c,(one*rgb(.205,.198,.19)*(1-warm[...,None])+one*rgb(.235,.185,.135)*warm[...,None])*tone[...,None]*(1+.1*spec(40,250,.4,sd+20))[...,None],st); h=h*(1-st)+(h*.3+dome*rad*.20+.25)*st
    layer(10,c,h,.84-.06*ss(.2,1,h),1.0)
    # 11 dry mud: plates with curled edges between cracks
    d1,d2,i=cells(170,70); e=d2-d1+1.6*spec(8,70,1,71); ck=ss(.2,3.0,e); f1,f2,j2=cells(900,72); fine=ss(0,1.3,f2-f1+.8*spec(10,90,1,73)); lip=np.exp(-((e-5)/3.2)**2); tn=np.random.default_rng(74).random(170)[i]*.22+.89; h=ck*1.5+lip*.42+fine*.16+spec(10,120,.8,75)*.13
    c=(one*rgb(.215,.158,.104))*(tn*(1+.08*spec(6,200,.7,76)))[...,None]; c*=((.16+.84*ck)*(.80+.20*fine))[...,None]; layer(11,c,h,.90-.02*lip,1.0)
    # plain noise for shaders: four independent channels
    S,F=512,1; q=[np.clip(n*.18+.5,0,1) for n in(spec(2,30,1.1,33),spec(6,90,.9,34),spec(40,250,.1,35),spec(1,6,1.2,36))]; Image.fromarray((np.stack(q,-1)*255).astype(np.uint8),'RGBA').save(OUT+'noise.png')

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
    for k,c in enumerate((74,58,48)): bk[:,h:,k]=np.clip(c*(1+.33*v[:,h:]),0,255)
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
        if rib: d.line([x,y,x+l*ca,y+l*sa],fill=tuple(int(v*.74) for v in c[:3])+(255,),width=2)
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
        ridge=1-np.abs(n(24,5)); fine=n(6,1.6); m=np.clip(.62+.30*ridge+.10*fine,.12,1.3)
        for k,c in enumerate((112,96,80)): a[:,:h,k]=np.clip(c*m,0,255)
        pl=n(16,8); ck=ss(.0,.35,np.abs(pl)); t=ss(-.6,1.,n(40,20)); m=(.30+.70*ck)*(1+.10*n(3,2))
        for k,(c,e) in enumerate(((112,128),(82,92),(62,70))): a[:,h:2*h,k]=np.clip((c*(1-t)+e*t)*m,0,255)
        m=np.clip(.80+.13*n(70,1.6)+.10*n(20,3)-.5*ss(1.5,2.1,n(60,2)),.1,1.3)
        for k,c in enumerate((142,132,120)): a[:,2*h:3*h,k]=np.clip(c*m,0,255)
        m=np.clip(.85+.16*n(9,9)+.08*n(2,2),.3,1.3)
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
for n in sys.argv[1:] or ['ground','branches','trees','sheet','appicon']: globals()[n]()

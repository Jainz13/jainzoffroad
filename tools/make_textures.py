"""Ground textures, tree models, and the font and icon sheet. All generated here, except the lettering:
Barlow Condensed SemiBold (SIL Open Font License, see tools/Barlow-OFL.txt)."""
import numpy as np, struct, os, math, random, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage as ndi
from scipy.spatial import cKDTree
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); OUT=ROOT+'/assets/tex/'; os.makedirs(OUT,exist_ok=True)
S=512
def spec(lo,hi,beta,seed):
    """repeating noise with energy between lo and hi waves per tile"""
    r=np.random.default_rng(seed); f=np.fft.fft2(r.standard_normal((S,S))); k=np.hypot(*np.meshgrid(np.fft.fftfreq(S)*S,np.fft.fftfreq(S)*S))
    w=np.where((k>=lo)&(k<=hi),1/np.maximum(k,1)**beta,0); n=np.real(np.fft.ifft2(f*w)); return (n/n.std()).astype(np.float32)
def cells(n,seed):
    r=np.random.default_rng(seed); p=r.random((n,2))*S; q=np.concatenate([p+[a*S,b*S] for a in(-1,0,1) for b in(-1,0,1)]); t=cKDTree(q); y,x=np.mgrid[0:S,0:S]
    d,i=t.query(np.stack([y.ravel(),x.ravel()],1),k=2); return d[:,0].reshape(S,S),d[:,1].reshape(S,S),(i[:,0]%n).reshape(S,S)
def blur(a,s): return ndi.gaussian_filter(a,s,mode='wrap')
def ss(a,b,v): t=np.clip((v-a)/(b-a),0,1); return t*t*(3-2*t)
def rgb(*c): return np.array(c,np.float32)
def mix(a,b,t): return a*(1-t[...,None])+b*t[...,None]
def layer(i,alb,h,rough,strength,ao=None):
    """albedo is linear light; stored with gamma"""
    gx=(np.roll(h,-1,1)-np.roll(h,1,1))*strength; gy=(np.roll(h,-1,0)-np.roll(h,1,0))*strength
    l=np.sqrt(gx*gx+gy*gy+1); hn=(h-h.min())/(h.max()-h.min())
    if ao is None: ao=np.clip(1+(h-blur(h,6))*.5/max(h.std(),1e-6)*.35,.35,1)
    a=np.concatenate([np.clip(alb,0,1)**(1/2.2),hn[...,None]],-1); n=np.stack([-gx/l*.5+.5,-gy/l*.5+.5,np.clip(rough,0,1),ao],-1)
    Image.fromarray((a*255+.5).astype(np.uint8),'RGBA').save(OUT+f'g{i}a.png'); Image.fromarray((n*255+.5).astype(np.uint8),'RGBA').save(OUT+f'g{i}n.png')
def ground():
    one=np.ones((S,S,3),np.float32)
    # 0 fresh snow: soft wind texture with grains
    h=spec(2,14,1.2,1)*.55+spec(10,60,1.0,2)*.22+spec(90,250,.2,3)*.10
    layer(0,one*rgb(.86,.90,.96)*(1+.02*spec(3,40,.8,4))[...,None],h,.62+.05*spec(30,200,.3,5),.55)
    # 1 pressed snow: crumbly plates, a little dirty
    d1,d2,i=cells(900,6); cr=ss(0,3.5,d2-d1); h=cr*.6+spec(5,40,1,7)*.35+spec(60,250,.2,8)*.12
    c=mix(one*rgb(.68,.71,.76),one*rgb(.77,.81,.87),np.clip(cr*.7+.3*ss(-1,1,spec(3,20,1,9)),0,1)); layer(1,c,h,.46+.10*(1-cr),.75)
    # 2 mud: lumps, smears, wet hollows
    h=spec(3,18,1.3,10)*.7+spec(14,70,1.0,11)*.38+spec(60,250,.5,12)*.13; w=ss(.2,-1.1,h)
    c=mix(one*rgb(.115,.072,.040),one*rgb(.045,.028,.017),w)*(1+.12*spec(8,120,.7,13))[...,None]; layer(2,c,np.maximum(h,-1.0),.78-.52*w,1.5)
    # 3 rock: layered, cracked
    r1=1-np.abs(spec(2,20,1.4,14)); r2=1-np.abs(spec(8,60,1.2,15)); d1,d2,i=cells(38,16); ck=ss(0,5,d2-d1+2*spec(10,60,1,17)); h=r1*.7+r2*.35+ck*.6+spec(60,250,.4,18)*.10
    g=np.random.default_rng(1).random(38)[i]*.3+.85; c=(one*rgb(.215,.205,.20))*(g*(1+.13*spec(4,90,.8,19)))[...,None]; c=mix(c,one*rgb(.28,.24,.19),ss(.6,1.8,spec(3,16,1,20))*.5); c*=(.45+.55*ck)[...,None]; layer(3,c,h,.80+.05*spec(20,200,.4,21),1.6)
    # 4 lake ice: clear dark blue, white cracks, frozen bubbles
    def cracks(n,seed,wd,wob): d1,d2,_=cells(n,seed); return np.exp(-np.maximum(d2-d1+wob*spec(6,40,1,seed+50),0)/wd)
    keep=ss(-.6,.5,spec(1,6,1.2,29)); c1=cracks(7,22,1.6,1.2)*keep; c2=cracks(24,23,1.0,.8)*.55*ss(-.2,.8,spec(1,8,1.2,24)); c3=cracks(90,24,.8,.5)*.16; ck=np.clip(c1+c2+c3,0,1); cl=ss(-.4,1.8,spec(1,8,1.3,25))
    d1,d2,i=cells(420,26); rr=np.random.default_rng(3).random(420)[i]*4.5; bub=ss(rr,rr-1.5,d1)*(rr>1.6)
    c=mix(one*rgb(.020,.055,.075),one*rgb(.10,.19,.23),cl*.8); c=mix(c,one*rgb(.55,.68,.74),np.clip(ck*.75,0,1)); c=mix(c,one*rgb(.45,.58,.65),bub*.55)
    layer(4,c,-ck*.4+spec(4,40,1.2,27)*.06,.07+.33*ck+.15*cl*.5+.1*bub,.55,np.ones((S,S)))
    # 5 frozen earth with needles and small stones
    d1,d2,i=cells(1500,28); rr=2+np.random.default_rng(5).random(1500)[i]*4; st=ss(rr,rr-2.5,d1); tone=np.random.default_rng(6).random(1500)[i]
    im=Image.new('L',(S*2,S*2),0); dr=ImageDraw.Draw(im); R=random.Random(4)
    for _ in range(5200):
        x,y,a=R.random()*S*2,R.random()*S*2,R.random()*6.28; l=R.uniform(8,26)
        for ox in(-S*2,0,S*2):
            for oy in(-S*2,0,S*2):
                if -40<x+ox<S*2+40 and -40<y+oy<S*2+40: dr.line([x+ox,y+oy,x+ox+l*math.cos(a),y+oy+l*math.sin(a)],fill=R.randint(90,255),width=2)
    nd=np.asarray(im.resize((S,S),Image.LANCZOS),np.float32)/255; h=st*1.0+spec(4,40,1,30)*.5+nd*.5+spec(60,250,.3,31)*.12
    c=one*rgb(.075,.052,.034)*(1+.2*spec(4,80,.7,32))[...,None]; c=mix(c,one*rgb(.20,.115,.055),nd*.7); c=mix(c,(one*rgb(.21,.20,.19))*(.6+.7*tone)[...,None],st); layer(5,c,h,.88-.1*st,1.1)
    # 6 sand: wind ripples
    y,x=np.mgrid[0:S,0:S]/S*2*np.pi; rp=np.sin(y*22+x*4+spec(1,6,1.3,40)*1.5+spec(4,16,1.2,41)*.5); h=(rp*.5+.5)**1.4*1.1+spec(6,50,1,42)*.18+spec(90,250,.1,43)*.10
    c=mix(one*rgb(.40,.255,.125),one*rgb(.52,.35,.185),np.clip(h/1.3+.05*spec(100,250,0,44),0,1)); layer(6,c,h,.86+.04*spec(60,250,.2,45),.62)
    # 7 autumn grass: blades over earth
    im=Image.new('RGB',(S*2,S*2),(30,24,14)); dr=ImageDraw.Draw(im); R=random.Random(14)
    for k in range(17000):
        x0,y0=R.random()*S*2,R.random()*S*2; a=R.gauss(-1.57,.75); l=R.uniform(12,44); t=k/17000; g=R.random(); col=(int((52+58*g)*(.45+.75*t)),int((56+38*g)*(.45+.75*t)),int((22+18*g)*(.45+.75*t)))
        for ox in(-S*2,0,S*2):
            for oy in(-S*2,0,S*2):
                if -50<x0+ox<S*2+50 and -50<y0+oy<S*2+50: dr.line([x0+ox,y0+oy,x0+ox+l*math.cos(a),y0+oy+l*math.sin(a)],fill=col,width=R.choice([2,3,4]))
    a=np.asarray(im.resize((S,S),Image.LANCZOS),np.float32)/255; lum=a.mean(-1); layer(7,a**2.2*1.15,lum*6+spec(4,30,1,46)*.25,np.full((S,S),.85),.9)
    # 8 old asphalt: stones in tar, patches and cracks
    d1,d2,i=cells(5200,47); tn=np.random.default_rng(8).random(5200)[i]; st=ss(3.6,1.6,d1); h=st*.8+spec(3,30,1,48)*.2; c=mix(one*rgb(.040,.040,.043),(one*rgb(.125,.122,.118))*(.55+.8*tn)[...,None],st); d1,d2,i=cells(9,49); ck=np.exp(-np.maximum(d2-d1+1.4*spec(8,60,1,51),0)/1.3)*ss(-.3,.6,spec(1,6,1.2,52)); c=mix(c,one*rgb(.012,.012,.012),ck*.9); c*=(1+.10*spec(1,10,1.2,53))[...,None]; layer(8,c,h-ck*1.2,.74-.10*st+.0*ck,.8)
    # plain noise for shaders: four independent channels
    q=[np.clip(n*.18+.5,0,1) for n in(spec(2,30,1.1,33),spec(6,90,.9,34),spec(40,250,.1,35),spec(1,6,1.2,36))]; Image.fromarray((np.stack(q,-1)*255).astype(np.uint8),'RGBA').save(OUT+'noise.png')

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
    # keep colour under see-through pixels, so edges don't go dark
    a=np.asarray(im.resize((2048,1024),Image.LANCZOS)).astype(np.float32); al=a[...,3:]/255
    rgbp=a[...,:3]*al; w=al.copy(); o=rgbp.copy(); ow=w.copy()
    for s in(2,6,16,40): o+=ndi.gaussian_filter(rgbp,(s,s,0))*.02; ow+=ndi.gaussian_filter(w,(s,s,0))*.02
    a[...,:3]=o/np.maximum(ow,1e-4); Image.fromarray(a.clip(0,255).astype(np.uint8),'RGBA').save(OUT+'branch.png')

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
def tuft():
    t=TM()
    for j in range(3): c,d=math.cos(j*1.047),math.sin(j*1.047); w=.34; t.quadstrip([((-c*w,-.05,-d*w),(c*w,-.05,d*w),0,(.02,.99),(.48,.99)),((-c*w,.62,-d*w),(c*w,.62,d*w),1,(.02,.51),(.48,.51))],lambda p:(0,1,0),lambda p:.55 if p[1]<0 else 1)
    return t
def trees():
    L=[('tree0',spruce(12.5,2.5,13,7,1)),('tree1',spruce(14.5,1.95,15,6,2,1.3)),('tree2',birch(3)),('tree3',dead(4)),('tree4',spruce(4.2,1.35,7,6,5,.25)),('tree5',shift(spruce(12.,2.6,12,7,11,1.5),1.)),('tree6',shift(birch(13),1.)),('tree7',bush()),('tree8',palm(3)),('tuft',tuft())]
    with open(ROOT+'/assets/trees.bin','wb') as f:
        f.write(struct.pack('<4sI',b'JOT1',len(L)))
        for n,t in L:
            f.write(struct.pack('<16sII',n.encode(),len(t.v),len(t.i))); 
            for v in t.v: f.write(struct.pack('<8f4B',*v[:6],v[6]/2,v[7],int(v[8]*255),0,0,255))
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

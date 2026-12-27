"""Makes the country: an invented island of 16 x 16 km, squeezed to half size (SCALE) so it is 8 x 8 km to drive. The plan behind it: docs/map-plan.md.
Stores a 4 m height map and 8 m ground maps, plus the road lines; the game adds the finer detail around the player.
Everything comes from noise and the lists below. Run: python3 tools/bake_world.py [previewdir]"""
import numpy as np, struct, gzip, sys, os, time
from scipy import ndimage as ndi, sparse
from scipy.sparse.csgraph import dijkstra
from scipy.spatial import cKDTree
from concurrent.futures import ThreadPoolExecutor
SCALE=.5                      # 1 km of country = 500 m of game
REAL_KM=16.384; SIZE=int(round(REAL_KM*1000*SCALE)); N=2048; C=SIZE/N        # C: metres per height cell
assert C in(2.,4.,8.),"the game expects a power of two"
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); T0=time.time()
ex=ThreadPoolExecutor(4); a1=(np.arange(N,dtype=np.float32)+.0)*C; x=a1[None,:]; z=a1[:,None]
def ss(a,b,v): t=np.clip((v-a)/(b-a),0,1); return t*t*(3-2*t)
def vnoise(wave,seed):
    freq=C/wave; r=np.random.default_rng(seed); n=int(np.ceil(N*freq))+5; c=ndi.spline_filter(r.standard_normal((n,n)),order=3,mode='nearest').astype(np.float32)
    def basis(off):
        t=np.arange(N)*freq+off; i=np.floor(t).astype(int); f=t-i; B=np.zeros((N,n),np.float32)
        for k,wt in enumerate(((1-f)**3/6,(3*f**3-6*f**2+4)/6,(-3*f**3+3*f**2+3*f+1)/6,f**3/6)): np.add.at(B,(np.arange(N),np.clip(i-1+k,0,n-1)),wt)
        return B
    return basis(1.7)@c@basis(1.3).T
def fbm(wave,octs,seed,gain=.5):
    a=1;s=0;t=0
    for o in range(octs): s=s+a*vnoise(wave/2**o,seed+o); t+=a; a*=gain
    return s/t
def blob(cx,cz,rx,rz,w=0,k=1.): return np.exp(-((((x-cx+w)/rx)**2+((z-cz+w*.6)/rz)**2)**k))
jobs=dict(w1=(900,3,1),w2=(420,3,20),a=(1500,5,30),b=(260,4,40),c=(700,5,50),d=(90,3,60),e=(330,4,70),f=(150,3,80),g=(60,2,90),h=(1100,3,100),i=(200,3,110),j=(46,2,120),k=(520,3,130))
F=dict(zip(jobs,ex.map(lambda q:fbm(*q),jobs.values()))); print('noise',round(time.time()-T0,1))
w1,w2=F['w1']*170,F['w2']*70
# ---- outline of the island: sea all round
cx=cz=SIZE/2; ang=np.arctan2(z-cz,x-cx); rad=np.hypot((x-cx)*1.0,(z-cz)*1.03)/(SIZE*.462)*(1+.05*np.sin(ang*3+1)+.035*np.sin(ang*5+.4))+F['a']*.05+F['e']*.012
land=1-ss(.90,1.02,rad)
# ---- regions, 0..1
MOUNT=np.clip(blob(2300,1500,1150,800,w1,1.3)+blob(3550,1050,900,560,w1,1.3)+.5*blob(1500,2500,520,560,w1),0,1)
SNOWF=ss(3350,2500,z+w1*2.6-.12*(x-4200)+w2*3.2+150*F["i"])                               # the north
MARSH=blob(2150,6080,950,760,w1*1.2,1.7)
DESERT=np.clip(blob(6050,6150,1350,1050,w1,2.0)+blob(6900,5150,800,700,w1,1.7),0,1)
CANYON=blob(7050,4950,560,520,w1,1.8)
# ---- land shape
ridge=1-np.abs(F['c']); ridge2=1-np.abs(F['e'])
h=26+26*F['a']+13*F['b']+2.6*F['d']
h+=SNOWF*(62+20*F['k']+8*F['i'])
h+=MOUNT*(135+150*np.clip(ridge,-.2,1)**2+58*ridge2+22*F['f'])*1.02+MOUNT*7*F['g']
h=h*(1-MARSH)+MARSH*(2.05+.75*F['i']+.55*F['g']+.25*F['j'])
dune=(1-np.abs(np.sin((x*.55+z*.83)/118+F['k']*2.1+F['i']*.55)))**1.35; dune2=(1-np.abs(np.sin((x*.7+z*.7)/41+F['e']*1.7)))**1.4
sandy=DESERT*(1-CANYON); h=h*(1-sandy)+sandy*(15+7*F['k']+26*dune*ss(-.8,.7,F['h'])+4.6*dune2)
mesa=np.clip(F['e']*1.2+F['k']*.7,-2,2); step=lambda v:np.floor(v)+ss(.62,.95,v-np.floor(v)); h=h*(1-CANYON)+CANYON*(16+24*step(mesa*1.25+1.2)+1.5*F['g'])
# plain in the middle for the long road
plain=blob(4000,4150,3100,480,w1*.6,2)*(1-MOUNT); h=h*(1-.72*plain)+.72*plain*(24+6*F['h']+2*F['b'])
h=np.maximum(h,3.2+1.5*F['i'])*(1-MARSH*.98)+h*MARSH*.98
h=h*land+(-16)*(1-land); h=np.where((land>.02)&(land<.98)&(h<4),h*1.0,h)
# ---- frozen lake
LX,LZ=5750.,1720.; LAKE_Y=96.; ld=np.sqrt(((x-LX)/520)**2+((z-LZ)/330)**2)+.13*F['e']+.05*F['f']; lk=1-ss(1.,1.9,ld); shore=LAKE_Y+1.6+13*np.clip(ld-1,0,1)+1.6*F['f']
h=h*(1-lk)+shore*lk; h=np.where(ld<1.05,LAKE_Y+1.6*ss(.985,1.05,ld)-7*ss(1.0,.7,ld),h); icem=(ld<1.02).astype(np.float32)
print('shape',round(time.time()-T0,1))
# ---- river: falls from the range, through the plain, into the marsh
def spline(P,step):
    P=np.array(P,float); P=np.vstack([2*P[0]-P[1],P,2*P[-1]-P[-2]]); o=[]
    for i in range(1,len(P)-2):
        p0,p1,p2,p3=P[i-1:i+3]; n=max(2,int(np.linalg.norm(p2-p1)/step))
        for t in np.linspace(0,1,n,endpoint=False): o.append(.5*((2*p1)+(-p0+p2)*t+(2*p0-5*p1+4*p2-p3)*t*t+(-p0+3*p1-3*p2+p3)*t**3))
    o.append(P[-2]); return np.array(o)
samp=lambda f,p:ndi.map_coordinates(f,[p[:,1]/C,p[:,0]/C],order=1,mode='nearest')
def near(pts,maxd):
    """distance to a line and the nearest point on it, for cells within maxd"""
    lo=np.maximum(((pts.min(0)-maxd)/C).astype(int),0); hi=np.minimum(((pts.max(0)+maxd)/C).astype(int)+2,N); sl=(slice(lo[1],hi[1]),slice(lo[0],hi[0])); X,Z=np.meshgrid(a1[sl[1]],a1[sl[0]]); d,i=cKDTree(pts).query(np.stack([X.ravel(),Z.ravel()],1),distance_upper_bound=maxd,workers=4)
    d=np.where(np.isfinite(d),d,1e4); return sl,d.reshape(X.shape).astype(np.float32),np.minimum(i,len(pts)-1).reshape(X.shape)
RIV=spline([(3080,2050),(3000,2350),(3120,2650),(2960,2950),(2760,3200),(2820,3500),(2700,3850),(2480,4150),(2560,4500),(2420,4850),(2250,5150),(2320,5450),(2200,5750)],6)
rh=samp(ndi.gaussian_filter(h,8),RIV); rl=np.minimum.accumulate(ndi.gaussian_filter1d(rh,20)-3.0); rl=np.maximum(ndi.gaussian_filter1d(rl,12),2.0); rl=np.minimum.accumulate(rl)
water=np.zeros((N,N),np.float32); water=np.maximum(water,2.0*(MARSH>.12)); sl,d,i=near(RIV,150); wid=8+5*np.linspace(0,1,len(RIV))[i]; bed=rl[i]-1.1*(1-ss(.2,1.0,d/wid)); bank=1-ss(wid*.9,wid*1.2+26+np.abs(h[sl]-rl[i])*1.3,d); h[sl]=np.where(d<1e3,h[sl]*(1-bank)+(bed+1.6*ss(.85,1.6,d/wid))*bank,h[sl]); water[sl]=np.where(d<70,np.maximum(water[sl],rl[i]),water[sl])
# ---- places
SITES=[("Lakeside",5290,1990,1),("Sawmill",4720,2720,2),("Crossroads",4060,4090,1),("Harbour",820,4300,1),("Quarry",3560,2880,3),("High station",2420,1560,4),("Radio mast",3560,1010,5),("Farm",3120,4640,2),("Marsh camp",2080,6060,4),("Fishing pier",1830,6640,2),("Dune camp",6130,6420,1),("Canyon mine",7020,5080,3),("East port",7420,3760,2),("South bay",4320,7010,1),("Hill farm",5650,3330,2)]
hs=ndi.gaussian_filter(h,5); gz,gx=np.gradient(hs,C); sl0=np.hypot(gx,gz); S=[]
for n,sx,sz,k in SITES:
    ix,iz=int(sx/C),int(sz/C); r=45; w=(slice(iz-r,iz+r),slice(ix-r,ix+r)); yy,xx=np.mgrid[-r:r,-r:r]; cost=sl0[w]*8+np.hypot(xx,yy)*.012+(hs[w]<max(water[iz,ix]+1.4,1.8))*9+(ld[w]<1.12)*9+(np.abs(hs[w]-water[w])<1.2)*4; j=np.unravel_index(cost.argmin(),cost.shape); sx,sz=(ix-r+j[1])*C,(iz-r+j[0])*C
    y=max(float(samp(hs,np.array([[sx,sz]]))[0]),float(water[int(sz/C),int(sx/C)])+1.3); d=np.hypot(x-sx,z-sz); w=1-ss(30,95,d); h=h*(1-w)+y*w; S.append([n,sx,sz,y,k])
P={s[0]:np.array(s[1:3]) for s in S}
# ---- roads find their own way: cheapest line that isn't too steep, which makes hairpins in the mountains
EDGES=[("Harbour","Farm",0),("Farm","Crossroads",0),("Crossroads","Hill farm",0),("Hill farm","East port",0),("Crossroads","South bay",0),("Hill farm","Sawmill",0),("Sawmill","Lakeside",0),
 ("Crossroads","Quarry",1),("Quarry","High station",1),("Harbour","High station",1),("East port","Canyon mine",1),("Canyon mine","Dune camp",1),("South bay","Dune camp",1),("South bay","Marsh camp",1),("Harbour","Fishing pier",1),("Lakeside","East port",1),
 ("High station","Radio mast",2),("Radio mast","Lakeside",2),("Harbour","Quarry",2),("Sawmill","East port",2),("Canyon mine","Hill farm",2),("Farm","South bay",2),("Marsh camp","Farm",2),("Marsh camp","Fishing pier",2),("Quarry","Sawmill",2),("Dune camp","Hill farm",2)]
OWN={("Lakeside","East port"),("Harbour","High station"),("Marsh camp","Farm"),("Dune camp","Hill farm"),("Radio mast","Lakeside"),("Harbour","Quarry"),("Farm","South bay"),("Marsh camp","Fishing pier"),("Quarry","Sawmill"),("Harbour","Fishing pier")}
HW=[3.7,2.9,2.2,8.,1.5]; AV=None; ROADS=[]; onroad=np.zeros((N,N),bool)
def route(A,B,kind,own,new=False):
    g=int((32 if kind<2 else 24)/C); H=ndi.gaussian_filter(h,(5,4,3,6,3)[kind])[::g,::g]; n=H.shape[0]; W=water[::g,::g]; wet=np.clip(W+1.0-H,0,4); icy=icem[::g,::g]; used=ndi.maximum_filter(onroad,g+1)[::g,::g]
    id_=np.arange(n*n).reshape(n,n); R=[];Q=[];V=[]; gm=(.085,.115,.17,.055,.20)[kind]
    for dx,dz in((1,0),(0,1),(1,1),(1,-1),(2,1),(1,2),(2,-1),(1,-2)):
        a=(slice(max(0,-dz),n-max(0,dz)),slice(0,n-dx)); b=(slice(max(0,dz),n+min(0,dz)),slice(dx,n)); L=np.hypot(dx,dz)*g*C; gr=np.abs(H[b]-H[a])/L; c=L*(1+1.2*(gr/gm)**2+70*np.maximum(gr/gm-1.05,0)+(5 if kind<2 else 1.2)*(wet[a]+wet[b])+(30 if kind<2 else 14)*(icy[a]+icy[b])); c*=np.where(used[a]&used[b],1.5 if new else .75 if own else .34,1); c+=1e3*(H[a]<-.5)
        if new: c*=1+4*AV[::g,::g][a]
        R+=[id_[a].ravel(),id_[b].ravel()];Q+=[id_[b].ravel(),id_[a].ravel()];V+=[c.ravel(),c.ravel()]
    G=sparse.csr_matrix((np.concatenate(V),(np.concatenate(R),np.concatenate(Q))),shape=(n*n,n*n)); nd=lambda p:int(round(p[1]/C/g))*n+int(round(p[0]/C/g)); s,t=nd(A),nd(B); dist,pr=dijkstra(G,indices=s,return_predecessors=True); q=[t]
    while q[-1]!=s: q.append(pr[q[-1]])
    q=q[::-1]; p=np.array([(k%n*g*C,k//n*g*C) for k in q],float); p[0]=A; p[-1]=B; return p
def densify(p,step):
    L=np.r_[0,np.cumsum(np.hypot(*np.diff(p,axis=0).T))]; k=max(2,int(L[-1]/step)); t=np.linspace(0,L[-1],k); return np.stack([np.interp(t,L,p[:,0]),np.interp(t,L,p[:,1])],1)
def carve(q,ph,hw,kind):
    global h
    sl,d,i=near(q,120); dh=np.abs(h[sl]-ph[i]); wb=1-ss(hw+.8,hw+6+dh*(1.15 if kind<2 else .8),d); h[sl]=np.where(d<1e3,h[sl]*(1-wb)+ph[i]*wb,h[sl]); onroad[sl]|=d<14
for a,b,kind in EDGES:
    p=route(P[a],P[b],kind,(a,b) in OWN); q=densify(p,4.)
    for _ in range(2): q[1:-1]=np.stack([ndi.gaussian_filter1d(q[:,k],(5,4.5,3.5)[kind],mode='nearest') for k in(0,1)],1)[1:-1]
    q=densify(q,6.)
    if ROADS:                                       # keep only the parts that aren't already road, tied to it at both ends
        allq=np.vstack([r[0] for r in ROADS]); ally=np.concatenate([r[1] for r in ROADS]); d,i=cKDTree(allq).query(q); new=d>26
        runs=[];k=0
        while k<len(q):
            if new[k]:
                e=k
                while e<len(q) and new[e]: e+=1
                runs.append((k,e)); k=e
            else: k+=1
    else: runs=[(0,len(q))];allq=None
    for s0,e0 in runs:
        if (e0-s0)*6<(170 if s0>0 and e0<len(q) else 40): continue
        seg=q[s0:e0]; pin0=pin1=None
        if allq is not None and s0>0: seg=np.vstack([allq[i[s0-1]],seg]); pin0=ally[i[s0-1]]
        if allq is not None and e0<len(q): seg=np.vstack([seg,allq[i[e0]]]); pin1=ally[i[e0]]
        ph=samp(h,seg); wl=samp(water,seg); hh=ndi.gaussian_filter1d(ph,(7,5,2.6)[kind],mode='nearest'); m=min(16,len(seg)//3); r=np.clip(np.arange(len(seg))/m,0,1); r=r*r*(3-2*r)
        e_a=pin0 if pin0 is not None else S[[s[0] for s in S].index(a)][3]; e_b=pin1 if pin1 is not None else S[[s[0] for s in S].index(b)][3]
        low=samp(ndi.maximum_filter(water*(h<water+.1),5),seg); hh=np.maximum(hh,np.where(low>0.01,low+(1.3 if kind<2 else -.28),-99)); hh=np.maximum(hh,.9 if kind<2 else .25); 
        g=(.095,.15,.25)[kind]*6; e=np.arange(len(hh))*g                      # never steeper than the vehicles can use
        up=np.maximum(np.maximum.accumulate(hh+e)-e,np.maximum.accumulate((hh+e[::-1])[::-1])[::-1]-e[::-1]); lo=np.minimum(np.minimum.accumulate(hh-e)+e,np.minimum.accumulate((hh-e[::-1])[::-1])[::-1]+e[::-1]); hh=(up+lo)/2
        for v,t in((e_a,e),(e_b,e[::-1])): hh=np.clip(hh,v-t,v+t)
        hh=ndi.gaussian_filter1d(hh,1.5,mode='nearest'); hh[0]=e_a; hh[-1]=e_b
        carve(seg,hh,HW[kind],kind); ROADS.append((seg,hh,kind)); L=np.hypot(*np.diff(seg,axis=0).T).sum(); gr=np.abs(np.diff(hh))/6; print(f'{a}-{b} kind {kind}: {L/1000:.2f} km, steepest {gr.max()*100:.0f}%, usual {np.percentile(gr,95)*100:.0f}%')
for n,sx,sz,y,k in S: d=np.hypot(x-sx,z-sz); w=1-ss(24,46,d); h=h*(1-w)+y*w
print('first roads',round(time.time()-T0,1), 'total km',round(sum(np.hypot(*np.diff(r[0],axis=0).T).sum() for r in ROADS)/1000,1))
# ==== second layer (docs/map-plan.md): more varied land, places with a lane of their own, the highway and the small roads. Nothing above moves.
OLDN=len(ROADS); far=ndi.distance_transform_edt(~onroad)*C
for s in S: far=np.minimum(far,np.hypot(x-s[1],z-s[2]))
free=ss(35,150,far)*land*(1-lk); dryland=ss(5,14,h-water)*ss(4,12,h)*(1-MARSH); h0=h.copy()
soft=ndi.gaussian_filter(h,3)
def stairs(v,s): q=v/s; f=np.floor(q); return (f+ss(.55,.95,q-f))*s
tea=blob(5330,3760,430,330,w2*.4,1.6)*free*dryland; h=h*(1-tea)+tea*(stairs(soft+ss(0,1,(4000-z)/500)*14,4.6))                       # terraces above the highway
low_=stairs(soft,7.5); wt=blob(3000,3650,420,300,w2,1.5)*.8*free*dryland; h=h*(1-wt)+wt*low_                                       # benches by the stone yard
gul=ss(.86,.985,1-np.abs(F['e']))*(1-DESERT)*(1-plain)*(1-MOUNT)*dryland*free; h-=gul*(5.5+3*F['k'])                               # gullies in the green hills
esc=blob(1500,3250,900,700,w1*.5,1.5)+blob(3500,6500,900,600,w1*.5,1.5)+.8*blob(6500,2300,700,600,w1*.4,1.5); h+=esc*free*dryland*(20*ss(-.04,.05,F['k'])-6)     # cliffs with gaps between them
sad=blob(5900,3450,900,320,w2,1.4)*free*dryland; h+=sad*(16*np.sin((x+z*.4)/210)+5*F['f'])                                         # saddles of the eastern hills
W_=spline([(5950,4420),(5600,4800),(5180,5080),(4980,5550),(5130,6050),(5000,6600),(5230,7250)],6); sl,d,i=near(W_,140); wy=samp(ndi.gaussian_filter(h,9),W_); wy=np.maximum(np.minimum.accumulate(ndi.gaussian_filter1d(wy,14)-4.5),3.); cut=(1-ss(13,17+np.abs(h[sl]-wy[i])*1.1+14,d))*free[sl]; h[sl]=np.where(d<1e3,h[sl]*(1-cut)+(wy[i]+.8*F['j'][sl])*cut,h[sl]); WADI=np.zeros((N,N),np.float32); WADI[sl]=(1-ss(11,22,d))*(far[sl]>14)   # a dry river
h=np.where(water>.01,np.where(h0>water+1,np.maximum(h,water+1),h),h); h=np.where(h0>3,np.maximum(h,2.6),h)
print('varied land',round(time.time()-T0,1))
# name, x, z, kind (6 village, 7 a small spot without goods on trailers), heading of its lane, half length, kind of lane, half width of the level yard
box_=lambda cx,cz,q:(slice(max(0,int((cz-q)/C)),int((cz+q)/C)+1),slice(max(0,int((cx-q)/C)),int((cx+q)/C)+1)); allq=np.vstack([r[0] for r in ROADS]); ally=np.concatenate([r[1] for r in ROADS]); KT=cKDTree(allq)
PL=[("Market town",4820,4640,6,90,125,0,62),("Harbour town",1380,4900,6,62,95,0,56),("Barley farm",2560,5000,2,80,60,1,48),("Greenhouses",3560,4950,2,20,60,1,46),("Hay farm",2950,3950,2,100,60,1,46),
 ("Pump house",2680,3600,2,10,46,1,36),("Cedar camp",1500,3450,2,60,52,1,44),("Hunter hut",930,3380,7,30,26,4,24),("North light",430,2990,7,130,34,1,30),("Old mine",1750,2450,7,45,46,2,40),
 ("Pass hut",3560,2230,7,75,26,2,24),("Ridge view",4420,1230,7,100,26,2,24),("Ice fishers",5650,2260,4,80,40,1,34),("North shore",6150,1160,2,95,50,1,42),("Pine camp",6650,2260,2,150,54,1,46),
 ("Airstrip",6850,2740,2,62,205,1,44),("Upper cutting",4250,2250,2,80,52,1,44),("Log landing",5620,2740,2,20,50,1,42),("Stone yard",3130,3230,3,60,52,1,46),("Tea terraces",5360,3790,2,95,54,1,40),
 ("Sheep farm",6130,3520,2,70,54,1,46),("Highway fuel",6090,4030,1,102,64,0,46),("Pipe yard",6850,4130,3,85,64,1,52),("Scrapyard",6480,4430,2,40,54,1,46),("Old diggings",6420,4860,7,120,34,2,32),
 ("Oasis",5380,5480,4,60,44,2,40),("Drill site",5880,5060,3,75,50,1,44),("Lost convoy",6980,5870,7,20,44,2,30),("Dune well",5620,6480,7,60,24,2,24),("South cutting",3500,6480,2,30,54,1,46),
 ("Shell cove",5060,7120,6,85,80,0,50),("South fuel",4180,5520,1,88,56,0,44),("Fish farm",1620,5420,2,20,54,1,44),("Reed hut",2650,6330,7,50,24,4,24),("Sunk barge",3080,5930,7,70,30,2,30),
 ("Beacon point",2800,7130,7,60,30,2,28),("Shrine wood",3330,5330,7,150,30,2,30)]
hs=ndi.gaussian_filter(h,6); gz,gx=np.gradient(hs,C); sl0=np.hypot(gx,gz); far=ndi.distance_transform_edt(~onroad)*C; NEW=[]
for n,sx,sz,k,ang_,hl,lk_,R_ in PL:
    ix,iz=int(sx/C),int(sz/C); r=18; w=(slice(iz-r,iz+r),slice(ix-r,ix+r)); yy,xx=np.mgrid[-r:r,-r:r]; cost=ndi.uniform_filter(sl0,int(R_/C))[w]*8+np.hypot(xx,yy)*.02+(hs[w]<water[w]+1.4)*6+(hs[w]<2.2)*9+(ld[w]<1.10)*9+(far[w]<R_+26)*3; j=np.unravel_index(cost.argmin(),cost.shape); sx,sz=(ix-r+j[1])*C,(iz-r+j[0])*C
    a=np.radians(ang_); f=np.array([np.sin(a),np.cos(a)]); lane=np.array([sx,sz])+np.arange(-hl,hl+.1,2*hl/max(2,round(2*hl/6)))[:,None]*f; b_=box_(sx,sz,hl+R_+70); xb,zb=x[:,b_[1]],z[b_[0]]; along=np.clip((xb-sx)*f[0]+(zb-sz)*f[1],-hl,hl); d=np.hypot(xb-sx-along*f[0],zb-sz-along*f[1]); rd_,ri=KT.query([sx,sz]); y=float(np.median(samp(hs,lane))); y+=(ally[ri]-y)*float(ss(330,110,rd_)); y=max(y,float(samp(water,lane).max())+1.3,2.4)
    w=1-ss(R_,R_+26+22*(k!=7),d); h[b_]=h[b_]*(1-w)+y*w; onroad[b_]|=d<12; NEW.append(dict(b=b_,n=n,x=sx,z=sz,y=y,k=k,r=R_,d=d,f=f,hl=hl,ends=(lane[0],lane[-1]))); S.append([n,sx,sz,y,k]); ROADS.append((lane,np.full(len(lane),y),lk_)); P[n]=np.array([sx,sz])
NW={s['n']:s for s in NEW}
# fields: place, along the lane, across it, half width, half length, crop (0 green, 1 ploughed, 2 stubble, 3 paddy)
FL=[("Barley farm",-10,95,60,34,2),("Barley farm",-5,175,55,34,1),("Barley farm",105,110,36,50,0),("Barley farm",20,-85,44,26,2),("Greenhouses",70,95,40,36,0),("Greenhouses",-45,100,44,40,1),("Greenhouses",-20,-95,60,34,3),("Hay farm",-10,95,62,36,2),("Hay farm",20,-100,60,40,0),("Hay farm",110,-95,24,42,1),("Hay farm",-100,-90,40,40,2),
 ("Sheep farm",0,90,60,34,0),("Sheep farm",-20,-92,60,36,0),("Tea terraces",-20,78,50,24,0),("Tea terraces",10,-82,56,28,0),("Market town",-40,115,46,38,1),("Market town",60,115,44,38,2),("Market town",-60,-118,44,40,0),("Market town",45,-118,48,40,3),("Harbour town",-20,110,50,36,3),("Harbour town",60,-110,40,36,0)]
FIELDS=[]
for n,u,v,hu,hv,k in FL:
    s=NW[n]; f=s['f']; cx_,cz_=s['x']+u*f[0]+v*f[1],s['z']+u*f[1]-v*f[0]; b_=box_(cx_,cz_,np.hypot(hu,hv)+30); xb,zb=x[:,b_[1]],z[b_[0]]; X=(xb-s['x'])*f[0]+(zb-s['z'])*f[1]-u; Z=(xb-s['x'])*f[1]-(zb-s['z'])*f[0]-v; a,b=hu-np.abs(X),hv-np.abs(Z); FIELDS.append((b_,np.minimum(a,b),X,k)); w=ss(-22,2,np.minimum(a,b))*free[b_]
    if n!="Tea terraces": h[b_]=h[b_]*(1-w*.85)+ndi.gaussian_filter(h[b_],8)*w*.85
AV=np.zeros((N,N),np.float32)
for s in NEW: AV[s['b']]=np.maximum(AV[s['b']],s['d']<s['r'])
for s in S[:OLDN and 15]: AV=np.maximum(AV,.4*(np.hypot(x-s[1],z-s[2])<30))
print('places',round(time.time()-T0,1))
def lay(q,kind,ya,yb,name):
    """one more road: only what isn't road already, tied in at both ends, never steeper than its kind allows"""
    global h
    q=densify(q,6.); allq=np.vstack([r[0] for r in ROADS]); ally=np.concatenate([r[1] for r in ROADS]); TR=cKDTree(allq); d,i=TR.query(q); runs=[]; made=0
    if kind==3:                                     # straight on over the roads it meets, level with them
        cr=[k for k in range(len(q)) if d[k]<7 and d[k]==d[max(0,k-9):k+10].min()]; cr=[0 if d[0]<60 else -1]+[k for k in cr if 9<k<len(q)-10]+[len(q)-1]
        for a,b in zip(cr,cr[1:]): runs.append((max(a,0),b+1,a>=0,d[b]<60))
    else:
        new=d>22; k=0
        while k<len(q):
            if new[k]:
                e=k
                while e<len(q) and new[e]: e+=1
                runs.append((k,e,k>0,e<len(q))); k=e
            else: k+=1
    for s0,e0,t0,t1 in runs:
        if (e0-s0)*6<(90 if t0 and t1 else 48): continue
        seg=q[s0:e0]; dd=d[s0:e0]; near_y=ally[i[s0:e0]]; e_a=e_b=None
        if kind==3:
            if t0: e_a=ally[i[s0]]; seg=seg.copy(); seg[0]=allq[i[s0]]
            if t1: e_b=ally[i[e0-1]]; seg=seg.copy(); seg[-1]=allq[i[e0-1]]
        else:
            if t0: seg=np.vstack([allq[i[s0-1]],seg]); dd=np.r_[0,dd]; e_a=ally[i[s0-1]]; near_y=np.r_[e_a,near_y]
            if t1: seg=np.vstack([seg,allq[i[e0]]]); dd=np.r_[dd,0]; e_b=ally[i[e0]]; near_y=np.r_[near_y,e_b]
            sm=seg.copy()
            for _ in range(2): sm[1:-1]=np.stack([ndi.gaussian_filter1d(sm[:,k],(3,2.5,2,3,1.6)[kind],mode='nearest') for k in(0,1)],1)[1:-1]
            seg=densify(sm,6.); dd,ii=TR.query(seg); near_y=ally[ii]          # evenly spaced again, or tight bends come out steeper than planned
        if e_a is None and s0==0: e_a=ya
        if e_b is None and e0==len(q): e_b=yb
        good=kind in(0,1,3); hh=ndi.gaussian_filter1d(samp(h,seg),(7,5,2.6,16,2.2)[kind],mode='nearest'); low=samp(ndi.maximum_filter(water*(h<water+.1),5),seg); hh=np.maximum(hh,np.where(low>.01,low+(1.6 if kind==3 else 1.3 if good else -.22),-99)); hh=np.maximum(hh,.9 if good else .3); w=ss(42,14,dd); hh=hh*(1-w)+near_y*w
        g=(.095,.14,.24,.062,.26)[kind]*6; g=max(g,abs(e_a-e_b)/len(hh)*1.2) if e_a is not None and e_b is not None else g; e=np.arange(len(hh))*g
        up=np.maximum(np.maximum.accumulate(hh+e)-e,np.maximum.accumulate((hh+e[::-1])[::-1])[::-1]-e[::-1]); lo=np.minimum(np.minimum.accumulate(hh-e)+e,np.minimum.accumulate((hh-e[::-1])[::-1])[::-1]+e[::-1]); hh=(up+lo)/2
        for v,t in((e_a,e),(e_b,e[::-1])):
            if v is not None: hh=np.clip(hh,v-t,v+t)
        hh=ndi.gaussian_filter1d(hh,4 if kind==3 else 1.5,mode='nearest')
        fade=ss(14,0,np.arange(len(hh)))*(len(hh)>3)
        if e_a is not None: hh=hh+(e_a-hh[0])*fade; hh[0]=e_a
        if e_b is not None: hh=hh+(e_b-hh[-1])*fade[::-1]*(np.arange(len(hh))>0); hh[-1]=e_b
        hw=HW[kind]; sl,dq,iq=near(seg,150 if kind==3 else 100); dh=np.abs(h[sl]-hh[iq]); wb=1-ss(hw+(2.5 if kind==3 else .8),hw+(9 if kind==3 else 5)+dh*(1.5 if kind==3 else 1.15 if good else .8),dq); h[sl]=np.where(dq<1e3,h[sl]*(1-wb)+hh[iq]*wb,h[sl]); onroad[sl]|=dq<(20 if kind==3 else 14); ROADS.append((seg,hh,kind)); made+=np.hypot(*np.diff(seg,axis=0).T).sum(); st=np.abs(np.diff(hh)).max()/6
        if st>(.125,.19,.32,.085,.34)[kind]: print(f'   steep: {name} kind {kind} {st*100:.0f}% at {seg[np.abs(np.diff(hh)).argmax()].round()}')
    return made
# the highway: laid out by hand, wide curves, over the plain from port to port with a leg south and a leg north
HWY=[[(1000,4400),(1500,4330),(2100,4270),(2750,4250),(3300,4215),(3790,4235),(4300,4330),(4900,4250),(5500,4090),(6100,3880),(6680,3830),(7230,3760)],[(4400,4335),(4480,4800),(4520,5400),(4650,5950),(4660,6420),(4470,6780),(4330,6960)],[(4900,4250),(4900,3850),(4880,3400),(4890,2980),(4960,2600),(5060,2270)]]
for k,p in enumerate(HWY): print(f'highway {k}: {lay(spline(p,6),3,None,None,"highway "+str(k))/1000:.2f} km')
E2=[("Harbour town",(1300,4560),0),("Harbour town","Fish farm",1),("Fish farm",(1200,5600),1),("Barley farm",(2480,4664),0),("Barley farm","Harbour town",1),("Barley farm","Fish farm",4),("Harbour town",(1150,5150),4),
 ("North light","Harbour",1),("North light","Hunter hut",2),("Hunter hut","Cedar camp",4),("Cedar camp",(1650,3600),1),("Cedar camp",(2050,4270),1),("Hunter hut",(1050,3950),2),("Cedar camp","Old mine",2),("Old mine",(1920,3080),2),("North light","Old mine",4),("Hunter hut",(1330,2830),4),("North light",(330,3700),4),("Cedar camp",(1150,3700),4),
 ("Pump house",(2750,4250),1),("Pump house","Hay farm",2),("Pump house",(2160,3440),4),("Hay farm",(3150,4220),0),("Hay farm","Stone yard",2),("Hay farm","Crossroads",1),("Stone yard","Quarry",1),("Stone yard","Pump house",4),("Cedar camp","Pump house",4),("Stone yard",(3560,3500),2),
 ("Pass hut",(3130,1800),2),("Pass hut","Quarry",2),("Pass hut","Upper cutting",4),("High station",(2050,1750),4),("Old mine","High station",4),("Ridge view",(4500,860),2),("Ridge view","Upper cutting",2),("Ridge view",(4880,1440),4),("Radio mast",(3800,1300),4),
 ("Upper cutting","Sawmill",1),("Upper cutting","Quarry",2),("Upper cutting",(5100,2250),1),("Upper cutting",(3950,1800),4),
 ("Ice fishers","Lakeside",1),("Ice fishers","Pine camp",2),("North shore","Lakeside",1),("North shore","Pine camp",2),("North shore",(6700,1300),4),("North shore",(4700,900),4),("Pine camp","Airstrip",1),("Airstrip",(6400,3050),1),("Pine camp",(7250,2050),4),("Airstrip",(7450,3000),4),("Airstrip","East port",2),("Pine camp",(6200,2650),4),
 ("Log landing",(5950,2330),1),("Log landing","Hill farm",2),("Log landing",(5050,2900),1),("Log landing","Ice fishers",4),("Sawmill",(5040,2720),1),("Log landing",(5300,2450),4),
 ("Tea terraces",(5500,4090),1),("Tea terraces","Hill farm",2),("Tea terraces",(4900,3750),4),("Sheep farm",(6000,3200),1),("Sheep farm","Highway fuel",2),("Sheep farm","East port",4),("Highway fuel",(5880,3960),0),("Highway fuel",(6400,3840),0),("Pipe yard",(6680,3830),0),("Pipe yard","Scrapyard",1),("Scrapyard","Highway fuel",1),("Scrapyard","Old diggings",2),("Old diggings","Canyon mine",2),("Old diggings","Drill site",2),("Pipe yard",(7000,4500),2),("Scrapyard","Drill site",4),("Pipe yard",(7400,4250),4),("Canyon mine",(7300,4700),4),
 ("Market town",(4470,4700),0),("Market town",(5000,4240),0),("Market town","Drill site",1),("Market town","Oasis",2),("Market town","Tea terraces",2),("Crossroads",(4250,4320),0),("Crossroads",(4400,3300),4),("Greenhouses",(3850,4900),0),("Greenhouses","Farm",1),("Greenhouses","Shrine wood",2),("Shrine wood",(3870,5560),2),("Shrine wood","Barley farm",4),("South fuel",(3880,5500),0),("South fuel",(4520,5400),0),("South fuel","Market town",2),("Shrine wood",(3080,5640),4),
 ("Oasis",(4560,5700),1),("Oasis","Drill site",2),("Oasis","Dune well",2),("Dune well",(5000,6850),4),("Dune well","Dune camp",2),("Lost convoy","Dune camp",2),("Lost convoy",(6560,5600),4),("Drill site",(6280,4720),1),("Lost convoy",(7200,5350),4),("Dune camp",(6800,6550),4),("Dune camp",(6100,7100),4),("Oasis",(6350,5450),4),
 ("Shell cove","South bay",0),("Shell cove","Dune well",4),("Shell cove",(5900,7250),4),("South cutting","South bay",1),("South cutting",(3780,5820),1),("South cutting","Sunk barge",2),("South cutting","Beacon point",2),("South cutting","Reed hut",4),("Beacon point","South bay",2),("Beacon point","Fishing pier",2),("South cutting",(4100,6350),4),("South bay",(3500,7250),4),("Shell cove",(4650,6300),4),
 ("Reed hut","Marsh camp",4),("Reed hut","Sunk barge",4),("Sunk barge",(3100,5640),2),("Fish farm","Marsh camp",2),("Reed hut","Beacon point",4),("Fishing pier","Reed hut",4),("Marsh camp",(1500,6100),4),("Marsh camp","Barley farm",4)]
def end(e,to):
    """where a road leaves a place: the lane end nearer to where it is going; a bare spot joins the road beside it, or is a dead end"""
    if isinstance(e,str): return (min(NW[e]['ends'],key=lambda q:np.hypot(*(q-to))),NW[e]['y']) if e in NW else (P[e],S[[s[0] for s in S].index(e)][3])
    allq=np.vstack([r[0] for r in ROADS]); d,i=cKDTree(allq).query(e); return (allq[i],float(np.concatenate([r[1] for r in ROADS])[i])) if d<130 else (np.array(e,float),None)
mid=lambda e:P[e] if isinstance(e,str) else np.array(e,float)
KM=[0]*5
for a,b,kind in sorted(E2,key=lambda e:(0,1,2,0,3)[e[2]]):
    (A,ya),(B,yb)=end(a,mid(b)),end(b,mid(a)); p=route(A,B,kind,True,True); q=densify(p,4.)
    for _ in range(2): q[1:-1]=np.stack([ndi.gaussian_filter1d(q[:,k],(5,4.5,3.5,5,3)[kind],mode='nearest') for k in(0,1)],1)[1:-1]
    lay(q,kind,ya,yb,f'{a} to {b}')
for s in NEW: w=1-ss(s['r'],s['r']+10,s['d']); b_=s['b']; w=np.where(onroad[b_]&(s['d']>s['r']*.8),0,w); h[b_]=h[b_]*(1-w)+s['y']*w
for q,hh,k in ROADS: KM[k]+=np.hypot(*np.diff(q,axis=0).T).sum()/1000
print('roads',round(time.time()-T0,1),len(ROADS),'pieces, km sealed %.1f gravel %.1f trail %.1f highway %.1f side track %.1f'%tuple(KM),'total %.1f'%sum(KM))
# ==== third layer: the settlements of 0.7. Laid on last, so no older road, place or number changes; their roads go to the nearest road that can carry the goods.
far=ndi.distance_transform_edt(~onroad)*C; keep_=ss(4,30,far); hs=ndi.gaussian_filter(h,6); gz,gx=np.gradient(hs,C); sl0=np.hypot(gx,gz); OLDR=len(ROADS); allq=np.vstack([r[0] for r in ROADS]); ally=np.concatenate([r[1] for r in ROADS]); KT=cKDTree(allq)
# as PL, then kind of road for the way in and for the way out (None: only one way), and a side street: metres along the lane, how far to the right (below 0: left)
PL3=[("Bridge town",2160,4440,6,88,128,0,64,0,1,(44,-92)),("Stilt village",2560,5790,6,80,70,1,46,1,4,None),("Pass village",3330,2560,6,60,72,1,44,1,2,None),("Sand wells",6330,5880,6,70,56,1,48,1,2,None),("Orchard village",4560,3560,6,20,78,0,50,0,1,None),("Sawyers hamlet",6330,2960,2,150,62,1,46,1,4,None),
 ("Paddy farm",1960,4870,2,95,56,1,46,1,None,None),("Dairy farm",1760,3960,2,30,56,1,46,1,None,None),("West fuel",3420,4370,1,88,66,0,46,0,0,None),("Winter inn",5050,1010,7,95,34,2,32,2,None,None),("Bay campsite",3720,7230,7,85,40,2,36,2,None,None),("East quay",7400,4400,2,8,62,1,44,1,None,None)]
NEW3=[]
for n,sx,sz,k,ang_,hl,lk_,R_,*_ in PL3:
    ix,iz=int(sx/C),int(sz/C); r=22; w=(slice(iz-r,iz+r),slice(ix-r,ix+r)); yy,xx=np.mgrid[-r:r,-r:r]; cost=ndi.uniform_filter(sl0,int(R_/C))[w]*8+np.hypot(xx,yy)*.02+(hs[w]<water[w]+1.2)*(2 if n=="Stilt village" else 6)+(hs[w]<2.)*9+(ld[w]<1.10)*9+np.clip((R_+30-far[w])/30,0,2)*4; j=np.unravel_index(cost.argmin(),cost.shape); sx,sz=(ix-r+j[1])*C,(iz-r+j[0])*C; st_=PL3[len(NEW3)][10]
    a=np.radians(ang_); f=np.array([np.sin(a),np.cos(a)]); g_=np.array([f[1],-f[0]]); lane=np.array([sx,sz])+np.arange(-hl,hl+.1,2*hl/max(2,round(2*hl/6)))[:,None]*f; b_=box_(sx,sz,hl+R_+70); xb,zb=x[:,b_[1]],z[b_[0]]; U=(xb-sx)*f[0]+(zb-sz)*f[1]; V=(xb-sx)*g_[0]+(zb-sz)*g_[1]; d=np.hypot(U-np.clip(U,-hl,hl),V)
    if st_: d=np.minimum(d,np.hypot(U-st_[0],V-np.clip(V,min(0,st_[1]),max(0,st_[1])))+14)
    rd_,ri=KT.query([sx,sz]); y=float(np.median(samp(hs,lane))); y+=(ally[ri]-y)*float(ss(330,110,rd_)); y=max(y,float(samp(water,lane).max())+1.3,2.4)
    w=(1-ss(R_*(.55 if n=="Stilt village" else 1),R_+(6 if n=="Stilt village" else 26+22*(k!=7)),d))*keep_[b_]; h[b_]=h[b_]*(1-w)+y*w; onroad[b_]|=d<12; NEW3.append(dict(b=b_,n=n,x=sx,z=sz,y=y,k=k,r=R_,d=d,f=f,hl=hl,ends=(lane[0],lane[-1]))); S.append([n,sx,sz,y,k]); ROADS.append((lane,np.full(len(lane),y),lk_)); P[n]=np.array([sx,sz])
    if st_: q=np.array([sx,sz])+st_[0]*f+np.linspace(0,1,max(3,round(abs(st_[1])/6)+1))[:,None]*st_[1]*g_; ROADS.append((q,np.full(len(q),y),1 if lk_ else 0))
    print(f'{n}: {sx:.0f},{sz:.0f} height {y:.1f}, moved the ground by {np.abs(y-hs[int(sz/C)-4:int(sz/C)+4,int(sx/C)-4:int(sx/C)+4]).max():.1f}, nearest road {rd_:.0f} m')
NW.update({s['n']:s for s in NEW3}); free3=keep_*(h>water+.3)
for n,u,v,hu,hv,k in [("Paddy farm",-10,90,58,34,3),("Paddy farm",20,-92,60,36,3),("Dairy farm",0,92,60,38,0),("Dairy farm",10,-92,56,36,2),("Orchard village",-10,96,60,34,0),("Orchard village",10,-96,60,34,0),("Bridge town",-70,112,46,34,2)]:
    s=NW[n]; f=s['f']; cx_,cz_=s['x']+u*f[0]+v*f[1],s['z']+u*f[1]-v*f[0]; b_=box_(cx_,cz_,np.hypot(hu,hv)+30); xb,zb=x[:,b_[1]],z[b_[0]]; X=(xb-s['x'])*f[0]+(zb-s['z'])*f[1]-u; Z=(xb-s['x'])*f[1]-(zb-s['z'])*f[0]-v; e=np.minimum(hu-np.abs(X),hv-np.abs(Z)); FIELDS.append((b_,np.minimum(e,(far[b_]-8)),X,k)); w=ss(-22,2,e)*free3[b_]; h[b_]=h[b_]*(1-w*.8)+ndi.gaussian_filter(h[b_],8)*w*.8
for s in NEW3: AV[s['b']]=np.maximum(AV[s['b']],s['d']<s['r'])
old_=np.vstack([r[0] for r in ROADS[:OLDR]]); oky=np.concatenate([np.full(len(r[0]),r[2]) for r in ROADS[:OLDR]]); olh=np.concatenate([r[1] for r in ROADS[:OLDR]])
for (n,sx,sz,k,ang_,hl,lk_,R_,in_,out_,st_) in PL3:
    s=NW[n]; used_=None
    for kind in (in_,out_):
        if kind is None: continue
        m_=np.isin(oky,{0:(0,3),1:(0,1,3),2:(0,1,2,3),4:(0,1,2,3,4)}[kind]); T_=old_[m_]; H_=olh[m_]; best=None
        for e in (0,1):
            if e==used_: continue
            q=s['ends'][e]; o=(q-s['ends'][1-e])/np.hypot(*(q-s['ends'][1-e])); t=T_-q; L=np.hypot(*t.T); c=L*(1.5-(t@o)/np.maximum(L,1))+(L<20)*1e4+np.maximum(0,np.abs(H_-s['y'])-L*(.075,.10,.15,.05,.18)[kind])*30      # near, straight ahead, and not a wall to climb
            if used_ is not None: c=c+(np.hypot(*(T_-hit_).T)<160)*1e3
            j=c.argmin()
            if best is None or c[j]<best[0]: best=(c[j],e,T_[j])
        _,used_,hit_=best; p=route(s['ends'][used_],hit_,kind,True,True); q=densify(p,4.)
        for _ in range(2): q[1:-1]=np.stack([ndi.gaussian_filter1d(q[:,k_],(5,4.5,3.5,5,3)[kind],mode='nearest') for k_ in(0,1)],1)[1:-1]
        i=cKDTree(np.vstack([r[0] for r in ROADS])).query(hit_)[1]; yh=float(np.concatenate([r[1] for r in ROADS])[i]); made=lay(q,kind,s["y"],yh,n)
        if made==0:                                 # too short for the way finder: straight across
            e_=s['ends'][used_]; k_=max(3,int(np.hypot(*(hit_-e_))/6)+1); t=np.linspace(0,1,k_); seg=e_+t[:,None]*(hit_-e_); hh=s['y']+(yh-s['y'])*t*t*(3-2*t); hw=HW[kind]; sl,dq,iq=near(densify(seg,1.),60); fine=np.interp(np.linspace(0,1,len(densify(seg,1.))),t,hh); dh=np.abs(h[sl]-fine[iq]); wb=1-ss(hw+.8,hw+5+dh*1.15,dq); h[sl]=np.where(dq<1e3,h[sl]*(1-wb)+fine[iq]*wb,h[sl]); onroad[sl]|=dq<12; ROADS.append((seg,hh,kind)); made=np.hypot(*(hit_-e_)); print(f'   steepest {np.abs(np.diff(hh)).max()/np.hypot(*(seg[1]-seg[0]))*100:.0f}%')
        print(f'   way of {n}, kind {kind}: {made:.0f} m to {hit_.round()}')
for s in NEW3: w=(1-ss(s['r'],s['r']+10,s['d']))*keep_[s['b']]*(1 if s['n']!="Stilt village" else 0); b_=s['b']; w=np.where(onroad[b_]&(s['d']>s['r']*.8),0,w); h[b_]=h[b_]*(1-w)+s['y']*w
NEW+=NEW3; assert len(S)<=64,"the save keeps one bit for each place"; print('settlements',round(time.time()-T0,1),len(ROADS),'pieces, %.1f km more'%sum(np.hypot(*np.diff(r[0],axis=0).T).sum()/1000 for r in ROADS[OLDR:]))
# ---- ground
solid=np.where(icem>0,np.maximum(h,LAKE_Y),h); gz,gx=np.gradient(solid,C); slope=np.degrees(np.arctan(np.hypot(gx,gz))); dep=np.maximum(0,water-h)
rd=np.full((N,N),1e3,np.float32); rk=np.zeros((N,N),np.int8)
for q,hh,kind in ROADS:
    sl,d,i=near(densify(q,3.),40); d=np.maximum(0,d-(5 if kind==3 else 0)); t=d<rd[sl]; rd[sl]=np.where(t,d,rd[sl]); rk[sl]=np.where(t,kind,rk[sl])
yard=np.full((N,N),1e3,np.float32)
for s in S: yard=np.minimum(yard,np.hypot(x-s[1],z-s[2]))
for s in NEW: yard[s['b']]=np.minimum(yard[s['b']],np.maximum(0,s['d']-s['r']+30))
cold=np.clip(SNOWF+ss(150,215,h+18*F['i']),0,1)*(1-DESERT); snow=cold*(.42+.12*F['i']+.06*F['j'])*(1-.85*ss(33,48,slope))
rock=np.clip(ss(33,46,slope)+MOUNT*.6*ss(.5,1.2,F['f'])+CANYON*.55*(.6+.4*F['f']),0,1)*(1-icem); snow*=1-.7*rock
sand=np.clip(np.maximum(DESERT*1.15*(1-.5*CANYON),(1-ss(2.2,5.5,h))*(1-MARSH*1.6)*(1-cold)),0,1)*(1-rock)
wet=np.clip(MARSH*1.25,0,1); low=ss(.35,1.0,F['i'])*(1-ss(10,16,slope))*(1-sand)*(1-ss(60,90,h)); mud=np.clip(wet*(.72+.35*F['j'])+low*.55*(1-cold)+cold*low*.0,0,1)*(1-ss(18,28,slope))*(1-rock); bank=ss(1.4,.1,np.where(water>.1,h-water,9))*(1-sand); mud=np.maximum(mud,bank*.8*(1-icem)); wet=np.maximum(wet,bank)
grass=np.clip(1-snow*4,0,1)*(1-sand)*(1-rock)*(1-.8*np.clip(mud,0,1))
dens=ss(-.45,.6,F['b']*.7+F['f']*.5)*.9+.06; dens*=1-ss(31,41,slope); dens*=(.92*cold*(1-ss(225,265,h))+(1-cold)*(.50*ss(-.2,.7,F['k'])+.12))
dens=dens*(1-sand)+sand*.035*DESERT; dens*=1-.72*np.clip(MARSH*1.3,0,1); dens*=(dep<.05)*(ld>1.03)*(h>1.3); dens*=ss(26,42,yard); snow*=np.where(ld<1.02,.0,1); snow=np.where((ld<1.02),.02+.10*ss(0,.9,F['j']),snow)
# farmland: every field its own crop and soil, with bare strips between; yards are worn down to earth
def lift(a,b_,w,v): a[b_]=a[b_]*(1-w)+v*w
for b_,e,X,k in FIELDS:
    w=ss(0,5,e); warm=w*(snow[b_]<.05); dens[b_]*=1-ss(-9,0,e); rock[b_]*=1-w; lift(sand,b_,warm,(.05,.10,.42,.0)[k]); lift(mud,b_,warm,(.20,.62,.06,.10)[k]*(.8+.4*(np.sin(X*.39)>0))); lift(grass,b_,warm,(1.,.10,.55,.75)[k]); lift(wet,b_,w,(.1,.15,.0,.5)[k])
for s in NEW: b_=s['b']; w=1-ss(s['r']*.45,s['r']*.85,s['d']); grass[b_]*=1-.62*w; mud[b_]=np.maximum(mud[b_]*(1-.5*w),.22*w*(1-np.clip(snow[b_]*4,0,1))*(1-np.clip(sand[b_],0,1))); snow[b_]*=1-.45*w; rock[b_]*=1-w
sand=np.maximum(sand,WADI*(1-np.clip(snow*4,0,1))*.9); grass*=1-WADI*.8; dens*=1-WADI
# ---- shade: hollows and the long shadows of the fixed evening sun
sm=ndi.gaussian_filter(solid,1); hb=ndi.gaussian_filter(solid,10)-sm; ao=np.clip(1-.45*np.clip(ndi.gaussian_filter(dens,2)*1.1,0,1)*(1-sand)-np.clip(hb*.012,-.05,.3),.25,1)
AZ,EL=np.radians(248.),np.radians(9.); sd=(np.cos(AZ),np.sin(AZ)); sh=np.ones((N,N),np.float32)
def shade(k): m=k*C; s=ndi.shift(solid,(-sd[1]*k,-sd[0]*k),order=1,mode='nearest',prefilter=False); return 1-np.clip((s-(solid+m*np.tan(EL)))/(m*.035+.8)+.5,0,1)
for r in ex.map(shade,np.unique(np.round(1.5*1.055**np.arange(105)).astype(int))): sh=np.minimum(sh,r)
print('ground',round(time.time()-T0,1),'height',h.min(),h.max(),'lit',sh.mean())
# ---- write
hmin=float(h.min())-1; hr=float(h.max())+1-hmin; enc=lambda v,lo,r:np.clip(np.round((v-lo)/r*65535),0,65535).astype(np.int32)
def pack16(q): d=q.copy(); d[:,1:]=q[:,1:]-q[:,:-1]; d=(d&0xffff); return (d&255).astype(np.uint8).tobytes()+(d>>8).astype(np.uint8).tobytes()
half=lambda a:(a[::2,::2]+a[1::2,::2]+a[::2,1::2]+a[1::2,1::2])/4; b8=lambda a:np.clip(half(a.astype(np.float32))*255+.5,0,255).astype(np.uint8).tobytes(); wmax=float(water.max())+1
B=[struct.pack('<4sIffffffff',b'JOW2',N,C,hmin,hr,LAKE_Y,wmax,LX,LZ,SCALE),pack16(enc(h,hmin,hr)),pack16(enc(water[::2,::2],0,wmax))]
for a in(snow/.75,mud,rock,icem,wet,sand,grass,dens,ao,sh): B.append(b8(a))
B.append(struct.pack('<I',len(ROADS))+b''.join(struct.pack('<II',len(q),k)+np.concatenate([q,hh[:,None]],1).astype('<f4').tobytes() for q,hh,k in ROADS))
B.append(struct.pack('<I',len(S))+b''.join(struct.pack('<16sfffI',n.encode(),sx,sz,y,k) for n,sx,sz,y,k in S))
assert all(len(s[0].encode())<=16 for s in S)
open(ROOT+'/assets/world.bin','wb').write(gzip.compress(b''.join(B),6,mtime=0)); print('world.bin',round(os.path.getsize(ROOT+'/assets/world.bin')/1e6,1),'MB',round(time.time()-T0,1),'s')
if len(sys.argv)>1:
    from PIL import Image,ImageDraw
    c=np.ones((N,N,3))*np.array([.42,.44,.24]); m=lambda c,k,w:c*(1-w[...,None])+np.array(k)*w[...,None]
    c=m(c,[.86,.72,.48],sand);c=m(c,[.36,.27,.17],np.clip(mud,0,1));c=m(c,[.50,.46,.43],rock);c=m(c,[.93,.95,1],np.clip(snow*4,0,1));c=m(c,[.10,.20,.15],np.clip(dens*.75,0,1));c=m(c,[.5,.72,.86],icem.astype(float));c=c*np.clip(.72+(-gx*.8-gz*.8),.35,1.4)[...,None];c=m(c,[.12,.27,.38],np.clip(dep*2,0,1)*(icem<1))
    for k,col in((4,[.75,.38,.2]),(2,[.9,.6,.3]),(1,[.98,.86,.6]),(0,[.15,.15,.17]),(3,[.85,.1,.12])): c=np.where(((rd<5)&(rk==k))[...,None],np.array(col),c)
    im=Image.fromarray((c.clip(0,1)*255).astype(np.uint8)).resize((1536,1536),Image.LANCZOS); d=ImageDraw.Draw(im)
    for n,sx,sz,y,k in S: q=1536/SIZE; d.ellipse([sx*q-4,sz*q-4,sx*q+4,sz*q+4],fill=(255,60,30)); d.text((sx*q+6,sz*q-6),n,fill=(255,255,255),stroke_width=1,stroke_fill=(0,0,0))
    im.save(sys.argv[1]+'/map.png')

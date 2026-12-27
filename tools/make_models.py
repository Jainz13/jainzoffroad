"""Models of the vehicles, cabin and rocks. Every shape is our own design, built here from code with
Blender's Python module (pip install bpy). Writes assets/models.bin and assets/rocks.bin.
Blender axes: X right, Y forward, Z up, ground at Z=0. Game axes: x left, y up, z forward."""
import bpy, bmesh, math, struct, os, sys, random, numpy as np
from mathutils import Vector, Matrix, noise
from mathutils.bvhtree import BVHTree
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
# material: r,g,b, rough, metal, kind, dirt    kind 0 plain 1 paint 2 glass 3 headlamp 4 tail 5 amber 6 reverse 7 light bar 8 warm window
M=dict(paint=(1,1,1,.32,.0,1,1), black=(.030,.031,.034,.62,0,0,1), rubber=(.022,.022,.024,.88,0,0,1), glass=(.02,.024,.028,.07,0,2,.55),
 chrome=(.62,.63,.65,.24,1,0,.8), steel=(.30,.31,.33,.42,1,0,1), dark=(.012,.012,.013,.9,0,0,.6), lamp=(.85,.88,.9,.12,0,3,.35), tail=(.45,.02,.015,.2,0,4,.4),
 amber=(.75,.27,.03,.2,0,5,.4), rev=(.8,.8,.8,.2,0,6,.4), bar=(.9,.92,.95,.12,0,7,.3), rim=(.40,.41,.43,.38,1,0,1), rimd=(.055,.056,.06,.42,.6,0,1), can=(.16,.19,.10,.55,0,0,1), red=(.42,.03,.02,.45,0,0,1),
 wood=(.21,.125,.07,.82,0,0,0), wood2=(.15,.09,.052,.86,0,0,0), snow=(.88,.92,.98,.75,0,9,0), window=(1.0,.62,.25,.4,0,8,0), stone=(.25,.25,.26,.85,0,0,0), can2=(.42,.46,.47,.5,.3,0,.7), blue=(.03,.09,.25,.4,0,0,.8), cut=(.45,.30,.16,.8,0,0,.3), tarp=(.10,.13,.16,.8,0,0,.8), canvas=(.30,.27,.2,.85,0,0,.9), roofm=(.10,.06,.05,.6,0,0,0), yellow=(.75,.5,.03,.5,0,0,.6))
MI=list(M)
def clear():
    for o in list(bpy.data.objects): bpy.data.objects.remove(o,do_unlink=True)
    for m in list(bpy.data.meshes): bpy.data.meshes.remove(m)
PARTS=[]
def add(verts,faces,mat,bevel=0,seg=2,ang=30,smooth=True,xf=None):
    me=bpy.data.meshes.new('m'); me.from_pydata([tuple(v) for v in verts],[],[tuple(f) for f in faces]); me.validate()
    bm=bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm,faces=bm.faces); bm.to_mesh(me); bm.free()
    if xf is not None: me.transform(xf)
    o=bpy.data.objects.new('o',me); bpy.context.scene.collection.objects.link(o); o['mat']=MI.index(mat); o['ang']=ang; o['smooth']=smooth
    if bevel>0:
        b=o.modifiers.new('b','BEVEL'); b.width=bevel; b.segments=seg; b.limit_method='ANGLE'; b.angle_limit=math.radians(28); b.use_clamp_overlap=True
        w=o.modifiers.new('w','WEIGHTED_NORMAL'); w.keep_sharp=False
    PARTS.append(o); return o
def box(c,s,mat,bevel=.012,rot=None,seg=2,taper=None):
    x,y,z=s[0]/2,s[1]/2,s[2]/2; v=[Vector((i*x,j*y,k*z)) for k in(-1,1) for j in(-1,1) for i in(-1,1)]
    if taper:
        for p in v:
            if p.z>0: p.x*=taper[0]; p.y*=taper[1]
    f=[(0,1,3,2),(4,5,7,6),(0,1,5,4),(2,3,7,6),(0,2,6,4),(1,3,7,5)]
    xf=Matrix.Translation(c)
    if rot: xf=xf@Matrix.Rotation(rot[2],4,'Z')@Matrix.Rotation(rot[1],4,'Y')@Matrix.Rotation(rot[0],4,'X')
    return add(v,f,mat,min(bevel,min(s)*.45),seg,xf=xf)
def both(c,s,mat,bevel=.012,rot=None,**k):
    box(c,s,mat,bevel,rot,**k); box((-c[0],c[1],c[2]),s,mat,bevel,(rot[0],-rot[1],-rot[2]) if rot else None,**k)
def prism(prof,x0,x1,mat,bevel=.02,shape=None,seg=2):
    """profile of (y,z) pulled across x from x0 to x1; shape(x,y,z)->(x,y,z) bends it"""
    n=len(prof); v=[(x0,y,z) for y,z in prof]+[(x1,y,z) for y,z in prof]
    if shape: v=[shape(*p) for p in v]
    f=[tuple(range(n)),tuple(range(2*n-1,n-1,-1))]+[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)]
    return add(v,f,mat,bevel,seg)
def cyl(a,b,r,mat,n=16,r2=None,bevel=0,cap=True):
    a=Vector(a);b=Vector(b); r2=r if r2 is None else r2; d=(b-a).normalized(); u=d.orthogonal().normalized(); w=d.cross(u)
    v=[a+(u*math.cos(t)+w*math.sin(t))*r for t in [2*math.pi*i/n for i in range(n)]]+[b+(u*math.cos(t)+w*math.sin(t))*r2 for t in [2*math.pi*i/n for i in range(n)]]
    f=[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)]
    if cap: f+=[tuple(range(n)),tuple(range(2*n-1,n-1,-1))]
    return add(v,f,mat,bevel,1)
def tube(pts,r,mat,n=8):
    for a,b in zip(pts,pts[1:]): cyl(a,b,r,mat,n)
    for p in pts[1:-1]: ball(p,r,mat,n)
def ball(c,r,mat,n=8,sq=(1,1,1)):
    v=[];f=[];m=max(4,n//2+1)
    for i in range(m+1):
        t=math.pi*i/m
        for j in range(n): v.append((c[0]+r*sq[0]*math.sin(t)*math.cos(2*math.pi*j/n),c[1]+r*sq[1]*math.sin(t)*math.sin(2*math.pi*j/n),c[2]+r*sq[2]*math.cos(t)))
    for i in range(m):
        for j in range(n): f.append((i*n+j,i*n+(j+1)%n,(i+1)*n+(j+1)%n,(i+1)*n+j))
    add(v,f,mat)
class Patch:
    """a four cornered wall; strips and panes are placed on it by fractions along (u) and up (v)"""
    def __init__(s,a,b,c,d): s.p=[Vector(q) for q in(a,b,c,d)]; s.n=(s.p[1]-s.p[0]).cross(s.p[3]-s.p[0]).normalized()
    def at(s,u,v): a,b,c,d=s.p; return (a*(1-u)+b*u)*(1-v)+(d*(1-u)+c*u)*v
    def slab(s,quad,t0,t1,mat,bevel=.006):
        q=[s.at(*p) for p in quad]; n=len(q); v=[p+s.n*t0 for p in q]+[p+s.n*t1 for p in q]
        add(v,[tuple(range(n)),tuple(range(2*n-1,n-1,-1))]+[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)],mat,bevel)
    def rect(s,u0,u1,v0,v1,t0,t1,mat,bevel=.006): s.slab([(u0,v0),(u1,v0),(u1,v1),(u0,v1)],t0,t1,mat,bevel)

def arch(yc,r,top,z0):
    """opening for a wheel, listed from front to back"""
    return [(yc+r,z0),(yc+r*.93,z0+(top-z0)*.55),(yc+r*.62,top),(yc-r*.62,top),(yc-r*.93,z0+(top-z0)*.55),(yc-r,z0)]
def flare(yc,r,top,z0,x,out,mat='black',w=.055):
    a=arch(yc,r,top,z0); b=arch(yc,r+w,top+w,z0-.0)
    for sx in(1,-1):
        for i in range(5):
            q=[a[i],a[i+1],b[i+1],b[i]]
            v=[(sx*(x-.03),y,z) for y,z in q]+[(sx*(x+out),y,z) for y,z in q[:2]]+[(sx*(x+out*.55),y,z) for y,z in q[2:]]
            add(v,[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],mat,.006,1)

def wheel(R,W,rim,style,lugs=26):
    """axle along X, centred, outer face +X"""
    prof=[(-.38*W,rim),(-.46*W,rim+.01),(-.52*W,rim+.35*(R-rim)),(-.52*W,rim+.62*(R-rim)),(-.47*W,R-.030),(-.38*W,R-.014),(0,R-.010),(.38*W,R-.014),(.47*W,R-.030),(.52*W,rim+.62*(R-rim)),(.52*W,rim+.35*(R-rim)),(.46*W,rim+.01),(.38*W,rim)]
    n=48; v=[];f=[];k=len(prof)
    for i in range(n):
        t=2*math.pi*i/n
        for x,r in prof: v.append((x,r*math.cos(t),r*math.sin(t)))
    for i in range(n):
        for j in range(k-1): f.append((i*k+j,i*k+j+1,((i+1)%n)*k+j+1,((i+1)%n)*k+j))
    add(v,f,'rubber',ang=40)
    def lug(t,dt,x0,x1,sk,r0,r1,xs=0):
        v=[]
        for r in(r0,r1):
            g=.0 if r==r0 else .12
            for x,s in((x0,0),(x1,1)):
                for e in(-1,1):
                    a=t+sk*s+e*dt*(1-g); xx=x*(1-g*.15); v.append((xx,r*math.cos(a),r*math.sin(a)))
        add(v,[(0,1,3,2),(4,5,7,6),(0,1,5,4),(2,3,7,6),(0,2,6,4),(1,3,7,5)],'rubber',smooth=False)
    st=2*math.pi/lugs
    for i in range(lugs):
        t=i*st
        lug(t,st*.30,.06*W,.33*W,st*.42,R-.016,R+.004); lug(t+st*.5,st*.30,-.06*W,-.33*W,st*.42,R-.016,R+.004)
        lug(t+st*.62,st*.29,.35*W,.53*W,st*.05,R-.05,R-.002); lug(t+st*.12,st*.29,-.35*W,-.53*W,st*.05,R-.05,R-.002)
    # rim
    m='rimd' if style=='steel' else 'rim'
    prof=[(.40*W,rim+.012),(.44*W,rim-.004),(.40*W,rim-.022),(.18*W,rim-.034),(-.36*W,rim-.03),(-.44*W,rim)]
    v=[];f=[];k=len(prof); n=32
    for i in range(n):
        t=2*math.pi*i/n
        for x,r in prof: v.append((x,r*math.cos(t),r*math.sin(t)))
    for i in range(n):
        for j in range(k-1): f.append((i*k+j,i*k+j+1,((i+1)%n)*k+j+1,((i+1)%n)*k+j))
    add(v,f,m,ang=35)
    cyl((-.20*W,0,0),(-.14*W,0,0),rim*.93,'dark',24); cyl((-.12*W,0,0),(-.02*W,0,0),rim*.62,'steel',24)     # back and brake disc
    if style=='steel':
        cyl((.05*W,0,0),(.16*W,0,0),rim*.90,m,24,rim*.55,0); cyl((.16*W,0,0),(.13*W,0,0),rim*.55,m,24,rim*.3)
        for i in range(8):
            t=2*math.pi*i/8; r=rim*.72; ball((.115*W,r*math.cos(t),r*math.sin(t)),.030,'dark',8,(.5,1,1))
    else:
        for i in range(6):
            t=2*math.pi*i/6
            for s in(-1,1):
                a=t+s*.13; c=Vector((.20*W,0,0)); e=Vector((.27*W,(rim-.02)*math.cos(a),(rim-.02)*math.sin(a))); cyl(c+Vector((0,.05*math.cos(t),.05*math.sin(t))),e,.026,m,6,.021)
    cyl((.05*W,0,0),(.27*W,0,0),.062,m,14,.052); cyl((.27*W,0,0),(.34*W,0,0),.034,'black',12,.030)
    for i in range(6): t=2*math.pi*(i+.5)/6; cyl((.22*W,.075*math.cos(t),.075*math.sin(t)),(.29*W,.075*math.cos(t),.075*math.sin(t)),.010,'chrome',6)

def axle(track,R,diffx,rear):
    """beam axle seen from the hub height; origin at its middle"""
    cyl((-track/2+.12,0,0),(track/2-.12,0,0),.045,'dark',10); ball((diffx,0,0),.135,'dark',12,(1,.95,1.05)); cyl((diffx,-.16 if not rear else .0,0),(diffx,.0 if not rear else .16,0),.06,'dark',10)
    for s in(-1,1): cyl((s*(track/2-.20),0,0),(s*(track/2-.10),0,0),.105,'dark',14)

def lights_row(y,z,xs,s,mat): 
    for x in xs: both((x,y,z),s,mat,.012)

def suv():
    z0=.60; F=1.32; B=-1.48; top=.99; r=.56; hw=.905
    low=[(2.20,.70),(2.23,1.00),(2.16,1.115),(1.95,1.15),(.66,1.205),(-2.28,1.19),(-2.34,1.10),(-2.32,.70),(-2.24,z0)]+arch(B,r,top,z0)[::-1]+[(B+r+.06,.50),(F-r-.06,.50)]+arch(F,r,top,z0)[::-1]+[(2.12,z0)]
    def sh(x,y,z): return (x*(1-.045*max(0,(.80-z)/.3)-.03*max(0,(z-1.0)/.2)-.035*max(0,(y-1.7)/.5)),y,z)
    prism(low,-hw,hw,'paint',.028,sh)
    box((0,0,.72),(1.36,4.1,.44),'dark',.02)                                        # inner body behind the arches
    # shoulder crease and lower cladding
    both((.905,-.08,.60),(.05,1.62,.16),'black',.02); both((.93,-.08,.43),(.10,1.66,.07),'black',.025)
    for y in(-.6,.45): both((.86,y,.45),(.12,.05,.05),'dark',.01)
    both((.907,-.06,1.02),(.018,4.05,.030),'black',.006)
    # bonnet: raised middle with a step, vents
    prism([(2.08,1.118),(2.0,1.158),(.74,1.232),(.70,1.18)],-.56,.56,'paint',.02); both((.36,1.02,1.222),(.20,.34,.012),'black',.005,(-.058,0,0))
    # cabin walls
    bz,tz=1.19,1.80; f0,f1=.62,.14; b0,b1=-2.30,-2.20; w0,w1=.875,.755
    A=lambda s:(s*w0,f0,bz); Bq=lambda s:(s*w0,b0,bz); C=lambda s:(s*w1,b1,tz); D=lambda s:(s*w1,f1,tz)
    add([A(-1),A(1),Bq(1),Bq(-1),D(-1),D(1),C(1),C(-1)],[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],'glass',.01)
    L=Patch(Bq(1),A(1),D(1),C(1)); Rr=Patch(A(-1),Bq(-1),C(-1),D(-1))
    for P,fl in((L,lambda u:u),(Rr,lambda u:1-u)):
        def st(u0,u1,v0,v1,t=.022,m='paint'):
            a,b=sorted((fl(u0),fl(u1))); P.rect(a,b,v0,v1,-.01,t,m,.008)
        st(0,1,-.02,.07); st(0,1,.93,1.02); st(0,.05,0,1); st(.285,.33,0,1); st(.60,.635,0,1,.020,'black'); st(.955,1.0,0,1)
        st(.05,.285,.07,.10,.012,'black'); st(.33,.955,.07,.10,.012,'black')
    fr=Patch(A(-1),A(1),D(1),D(-1)); fr.n=-fr.n if fr.n.y<0 else fr.n
    for u in((0,.055),(.945,1)): fr.rect(u[0],u[1],0,1,-.01,.018,'paint')
    fr.rect(0,1,.94,1.02,-.01,.018,'paint'); fr.rect(0,1,-.03,.05,-.01,.018,'black')
    for x in(.18,.62): fr.slab([(x,.05),(x+.02,.05),(x+.30,.13),(x+.30,.11)],.01,.026,'black',.002)
    bk=Patch(Bq(1),Bq(-1),C(-1),C(1)); bk.n=-bk.n if bk.n.y>0 else bk.n
    bk.rect(0,.07,0,1,-.01,.02,'paint'); bk.rect(.93,1,0,1,-.01,.02,'paint'); bk.rect(0,1,.9,1.02,-.01,.02,'paint'); bk.rect(0,1,-.02,.12,-.01,.02,'paint'); bk.rect(.56,.60,0,1,-.01,.018,'paint')
    prism([(f1+.02,tz),(f1-.06,tz+.055),(-.9,tz+.085),(b1+.06,tz+.07),(b1-.02,tz+.01)],-w1-.012,w1+.012,'paint',.03,lambda x,y,z:(x*(1-.10*max(0,(z-tz)/.08)),y,z))
    # roof rack with a spare can, box and light bar
    for x in(.62,-.62): tube([(x,-.05,1.93),(x,-2.05,1.93)],.016,'black',6)
    for y in np.linspace(-.05,-2.05,8): cyl((-.62,y,1.93),(.62,y,1.93),.012,'black',6)
    for y in(-.1,-1.05,-2.0): both((.62,y,1.895),(.03,.04,.08),'black',.004)
    box((.28,-1.35,2.02),(.62,.95,.16),'black',.03); box((-.33,-1.62,2.00),(.30,.42,.13),'can',.03); box((-.33,-1.05,1.985),(.42,.52,.10),'canvas',.04)
    box((0,.02,1.965),(1.18,.07,.085),'black',.015); 
    for x in np.linspace(-.52,.52,10): box((x,.058,1.965),(.095,.02,.06),'bar',.004)
    # face: recessed band, three slats, paired lamps
    box((0,2.205,.925),(1.60,.07,.235),'black',.02); 
    for z in(.865,.925,.985): box((0,2.247,z),(.86,.022,.026),'steel',.006)
    box((0,2.252,.925),(.10,.03,.19),'steel',.012)
    for x in(.53,.70): both((x,2.238,.925),(.145,.035,.165),'dark',.015); both((x,2.255,.925),(.118,.02,.138),'lamp',.02)
    both((.845,2.17,.925),(.075,.09,.15),'amber',.02); both((.845,2.17,.80),(.08,.07,.05),'black',.01)
    # steel bumpers, winch, hooks
    prism([(2.18,.50),(2.40,.55),(2.42,.74),(2.36,.80),(2.16,.80)],-.93,.93,'black',.022,lambda x,y,z:(x,y-.16*max(0,(abs(x)-.55)/.4),z+.05*max(0,(abs(x)-.55)/.4)*(1 if z<.6 else 0)))
    box((0,2.425,.655),(.52,.03,.13),'steel',.008); box((0,2.445,.655),(.26,.03,.055),'dark',.01); both((.42,2.44,.60),(.05,.08,.08),'red',.012); both((.70,2.36,.665),(.15,.05,.085),'dark',.01); both((.70,2.38,.665),(.115,.02,.06),'lamp',.01)
    tube([(-.46,2.36,.80),(-.46,2.34,1.03),(.46,2.34,1.03),(.46,2.36,.80)],.024,'black',8)
    prism([(2.17,.42),(2.30,.50),(2.10,.52),(1.86,.44)],-.55,.55,'steel',.01)
    prism([(-2.30,.56),(-2.47,.58),(-2.47,.76),(-2.30,.78)],-.92,.92,'black',.02); both((.45,-2.475,.60),(.05,.06,.07),'red',.012)
    # rear door with wheel, lamps, ladder
    both((.80,-2.345,.98),(.11,.03,.30),'black',.01); both((.80,-2.362,1.06),(.085,.02,.12),'tail',.01); both((.80,-2.362,.955),(.085,.02,.05),'amber',.008); both((.80,-2.362,.89),(.085,.02,.05),'rev',.008)
    box((.14,-2.335,.95),(.012,.012,.50),'dark',.002); box((-.62,-2.345,1.05),(.04,.03,.14),'black',.01); box((.42,-2.345,.86),(.34,.012,.12),'steel',.006)
    # door lines, handles, mirrors, filler, exhaust, flaps
    for y in(.60,-.42,-1.02): both((.899,y,.86),(.012,.010,.50),'dark',.002)
    both((.899,-.42+.51,.62),(.01,1.02,.008),'dark',.001)
    for y in(-.28,-.90+.03): both((.905,y,1.085),(.03,.16,.03),'black',.01)
    both((1.00,.50,1.27),(.17,.09,.19),'black',.03); both((.90,.52,1.21),(.12,.05,.04),'black',.01)
    both((1.0,.453,1.275),(.135,.008,.15),'glass',.004)
    box((-.90,-1.72,1.09),(.012,.15,.13),'dark',.004); cyl((-.62,-2.2,.46),(-.62,-2.50,.44),.035,'steel',10)
    both((.80,B-.60,.52),(.25,.018,.26),'rubber',.004); both((.80,F-.61,.50),(.22,.018,.20),'rubber',.004)
    flare(F,r,top,z0,.895,.075); flare(B,r,top,z0,.895,.075)
    both((.40,0,.50),(.09,4.2,.12),'dark',.01); cyl((.12,1.0,.52),(.12,-1.2,.50),.04,'dark',8); box((0,.35,.50),(.42,.75,.20),'dark',.04)
    return dict(R=.415,W=.285,rim=.225,style='alloy',track=1.60,F=F,B=B,hub=.415,com=.775,spare=((.0-.20,-2.50,1.02),'y'))

def pickup():
    z0=.62; F=1.34; B=-1.76; top=1.02; r=.575; hw=.88
    cabB=-.78
    low=[(2.16,.72),(2.20,.96),(2.12,1.12),(1.9,1.165),(.72,1.215),(cabB,1.215),(cabB,.52),(F-r-.06,.52)]+arch(F,r,top,z0)[::-1]+[(2.10,z0)]
    def sh(x,y,z): return (x*(1-.05*max(0,(.82-z)/.3)-.03*max(0,(z-1.05)/.2)-.06*max(0,(y-1.55)/.6)),y,z)
    prism(low,-hw,hw,'paint',.034,sh); box((0,.55,.74),(1.32,2.9,.42),'dark',.02)
    prism([(2.02,1.13),(1.9,1.175),(.80,1.245),(.76,1.19)],-.60,.60,'paint',.03); prism([(1.35,1.20),(1.28,1.262),(.86,1.272),(.84,1.22)],-.26,.26,'paint',.014); box((0,1.335,1.238),(.44,.03,.030),'dark',.004)
    # bed
    bf,bb=-.83,-2.82; bt=1.16
    wall=[(bf,bt),(bb,bt),(bb,.70),(bb+.10,z0)]+arch(B,r,top,z0)[::-1]+[(B+r+.05,.55),(bf,.55)]
    for s in(1,-1): prism(wall,s*(hw-.07),s*hw,'paint',.016); both((hw-.035,(bf+bb)/2,bt+.008),(.09,bf-bb,.022),'black',.008) if s==1 else None
    box((0,(bf+bb)/2,.74),(1.64,bf-bb,.05),'black',.004); box((0,bf-.02,.95),(1.64,.05,.44),'paint',.01); box((0,bb+.03,.94),(1.60,.06,.46),'paint',.014)
    for x in np.linspace(-.7,.7,9): box((x,(bf+bb)/2,.772),(.05,bf-bb-.1,.014),'dark',.003)
    both((.66,B,.89),(.24,.86,.26),'black',.03)                                     # wheel boxes
    box((0,bb-.004,.97),(.9,.012,.20),'dark',.003); box((0,bb-.012,1.10),(.22,.02,.05),'black',.006)
    both((.80,bb+.01,.93),(.10,.05,.34),'black',.01); both((.80,bb-.02,1.03),(.08,.02,.12),'tail',.01); both((.80,bb-.02,.93),(.08,.02,.05),'amber',.008); both((.80,bb-.02,.85),(.08,.02,.06),'rev',.008)
    # cab
    bz,tz=1.20,1.755; f0,f1=.70,.12; b0,b1=cabB+.01,cabB+.10; w0,w1=.85,.715
    A=lambda s:(s*w0,f0,bz); Bq=lambda s:(s*w0,b0,bz); C=lambda s:(s*w1,b1,tz); D=lambda s:(s*w1,f1,tz)
    add([A(-1),A(1),Bq(1),Bq(-1),D(-1),D(1),C(1),C(-1)],[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],'glass',.012)
    L=Patch(Bq(1),A(1),D(1),C(1)); Rr=Patch(A(-1),Bq(-1),C(-1),D(-1))
    for P,fl in((L,lambda u:u),(Rr,lambda u:1-u)):
        def st(u0,u1,v0,v1,t=.022,m='paint'):
            a,b=sorted((fl(u0),fl(u1))); P.rect(a,b,v0,v1,-.01,t,m,.008)
        st(0,1,-.02,.07); st(0,1,.92,1.02); st(0,.085,0,1); st(.44,.49,0,1,.020,'black'); st(.945,1.0,0,1); st(.085,.945,.07,.10,.012,'black')
    fr=Patch(A(-1),A(1),D(1),D(-1)); fr.n=-fr.n if fr.n.y<0 else fr.n
    for u in((0,.055),(.945,1)): fr.rect(u[0],u[1],0,1,-.01,.018,'paint')
    fr.rect(0,1,.93,1.02,-.01,.018,'paint'); fr.rect(0,1,-.03,.05,-.01,.018,'black')
    for x in(.18,.62): fr.slab([(x,.05),(x+.02,.05),(x+.30,.13),(x+.30,.11)],.01,.026,'black',.002)
    bk=Patch(Bq(1),Bq(-1),C(-1),C(1)); bk.n=-bk.n if bk.n.y>0 else bk.n
    for q in((0,.1,0,1),(.9,1,0,1),(0,1,.86,1.02),(0,1,-.02,.16)): bk.rect(*q,-.01,.02,'paint')
    prism([(f1+.02,tz),(f1-.08,tz+.055),(-.35,tz+.075),(b1+.04,tz+.05),(b1-.02,tz+.005)],-w1-.012,w1+.012,'paint',.03,lambda x,y,z:(x*(1-.12*max(0,(z-tz)/.08)),y,z))
    # face: tall split opening, stacked lamps
    box((0,2.165,.93),(1.02,.07,.30),'black',.03); 
    for x in np.linspace(-.42,.42,9): box((x,2.205,.93),(.026,.02,.25),'steel',.006)
    box((0,2.212,.93),(.98,.02,.035),'paint',.006)
    both((.655,2.115,.93),(.25,.09,.30),'dark',.03,(0,0,-.16)); both((.66,2.155,.995),(.19,.03,.115),'lamp',.02,(0,0,-.16)); both((.66,2.16,.87),(.19,.025,.07),'lamp',.016,(0,0,-.16)); both((.81,2.06,.93),(.05,.12,.24),'amber',.02,(0,0,-.3))
    prism([(2.10,.50),(2.34,.56),(2.37,.72),(2.30,.79),(2.10,.79)],-.90,.90,'black',.022,lambda x,y,z:(x,y-.20*max(0,(abs(x)-.45)/.45),z+.07*max(0,(abs(x)-.45)/.45)*(1 if z<.6 else 0)))
    box((0,2.372,.64),(.50,.03,.12),'steel',.008); box((0,2.392,.64),(.25,.03,.05),'dark',.01); both((.38,2.38,.585),(.05,.08,.08),'red',.012)
    tube([(-.62,2.24,.78),(-.50,2.27,1.12),(.50,2.27,1.12),(.62,2.24,.78)],.028,'black',8); both((.27,2.325,1.03),(.20,.06,.20),'black',.06); both((.27,2.36,1.03),(.155,.02,.155),'bar',.05)
    prism([(2.12,.42),(2.26,.50),(2.06,.54),(1.80,.44)],-.52,.52,'steel',.01)
    box((0,bb-.09,.60),(1.55,.12,.13),'black',.02); both((.40,bb-.16,.56),(.05,.06,.07),'red',.012)
    # snorkel
    tube([(-.86,1.02,1.08),(-.90,.86,1.16),(-.885,.66,1.27),(-.755,.10,1.80)],.036,'black',8); box((-.75,.09,1.885),(.10,.13,.15),'black',.03); box((-.875,1.02,1.06),(.05,.20,.10),'black',.02)
    # hoop, spare, cans and a tool box in the bed
    for y in(-1.0,-1.16): tube([(-.70,y,.80),(-.70,y+.02,1.50),(-.54,y+.03,1.70),(.54,y+.03,1.70),(.70,y+.02,1.50),(.70,y,.80)],.030,'black',8)
    both((.70,-1.55,1.30),(.045,.80,.045),'black',.01,(.62,0,0)); box((0,-1.0,1.765),(1.02,.06,.075),'black',.014)
    for x in np.linspace(-.44,.44,8): box((x,-.965,1.765),(.10,.02,.054),'bar',.004)
    box((-.52,-1.42,.98),(.18,.36,.44),'can',.03); box((-.31,-1.42,.98),(.18,.36,.44),'red',.03); box((.42,-2.45,.93),(.62,.42,.30),'steel',.02); box((-.42,-2.42,.87),(.55,.5,.18),'tarp',.05)
    both((.905,0-.10,.58),(.05,1.45,.12),'black',.02); both((.92,-.10,.45),(.10,1.50,.06),'black',.024)
    for y in(.66,-.06,-.74): both((.876,y,.88),(.012,.010,.54),'dark',.002)
    for y in(.06+.02,-.62): both((.882,y,1.10),(.03,.15,.03),'black',.01)
    both((.97,.56,1.29),(.18,.09,.17),'black',.035); both((.88,.58,1.24),(.12,.05,.04),'black',.01); both((.97,.513,1.292),(.145,.008,.13),'glass',.004)
    both((.77,B-.62,.52),(.25,.018,.27),'rubber',.004); both((.77,F-.63,.50),(.22,.018,.20),'rubber',.004)
    flare(F,r,top,z0,.865,.10); flare(B,r,top,z0,.865,.10)
    both((.42,-.3,.55),(.09,4.7,.12),'dark',.01); cyl((.10,1.0,.55),(0,-1.5,.50),.04,'dark',8); box((0,.35,.53),(.42,.75,.20),'dark',.04); cyl((-.6,-1.2,.50),(-.72,-2.3,.50),.035,'steel',10)
    return dict(R=.43,W=.275,rim=.215,style='steel',track=1.58,F=F,B=B,hub=.43,com=.78,spare=((.30,-1.62,1.02),'t'))

def mini():
    z0=.54; F=1.06; B=-1.19; top=.88; r=.49; hw=.745
    low=[(1.55,.62),(1.57,.94),(1.50,1.02),(1.35,1.045),(.52,1.075),(-1.64,1.06),(-1.70,1.0),(-1.68,.62),(-1.64,z0)]+arch(B,r,top,z0)[::-1]+[(B+r+.05,.44),(F-r-.05,.44)]+arch(F,r,top,z0)[::-1]+[(1.50,z0)]
    prism(low,-hw,hw,'paint',.030,lambda x,y,z:(x*(1-.05*max(0,(.72-z)/.3)-.02*max(0,(y-1.2)/.35)),y,z)); box((0,0,.62),(1.08,2.9,.36),'dark',.02)
    prism([(1.46,1.02),(1.38,1.065),(.60,1.10),(.57,1.06)],-.50,.50,'paint',.02)
    bz,tz=1.055,1.60; f0,f1=.50,.26; b0,b1=-1.66,-1.60; w0,w1=.725,.665
    A=lambda s:(s*w0,f0,bz); Bq=lambda s:(s*w0,b0,bz); C=lambda s:(s*w1,b1,tz); D=lambda s:(s*w1,f1,tz)
    add([A(-1),A(1),Bq(1),Bq(-1),D(-1),D(1),C(1),C(-1)],[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],'glass',.012)
    L=Patch(Bq(1),A(1),D(1),C(1)); Rr=Patch(A(-1),Bq(-1),C(-1),D(-1))
    for P,fl in((L,lambda u:u),(Rr,lambda u:1-u)):
        def st(u0,u1,v0,v1,t=.022,m='paint'):
            a,b=sorted((fl(u0),fl(u1))); P.rect(a,b,v0,v1,-.01,t,m,.008)
        st(0,1,-.02,.09); st(0,1,.92,1.02); st(0,.10,0,1); st(.46,.53,0,1); st(.94,1.0,0,1)
    fr=Patch(A(-1),A(1),D(1),D(-1)); fr.n=-fr.n if fr.n.y<0 else fr.n
    for u in((0,.06),(.94,1)): fr.rect(u[0],u[1],0,1,-.01,.018,'paint')
    fr.rect(0,1,.93,1.02,-.01,.018,'paint'); fr.rect(0,1,-.03,.06,-.01,.018,'black')
    for x in(.18,.60): fr.slab([(x,.06),(x+.02,.06),(x+.30,.15),(x+.30,.13)],.01,.026,'black',.002)
    bk=Patch(Bq(1),Bq(-1),C(-1),C(1)); bk.n=-bk.n if bk.n.y>0 else bk.n
    for q in((0,.09,0,1),(.91,1,0,1),(0,1,.88,1.02),(0,1,-.02,.16)): bk.rect(*q,-.01,.02,'paint')
    prism([(f1+.02,tz),(f1-.05,tz+.05),(-.6,tz+.075),(b1+.05,tz+.055),(b1-.02,tz+.005)],-w1-.012,w1+.012,'black',.03,lambda x,y,z:(x*(1-.09*max(0,(z-tz)/.08)),y,z))
    for y in(0,-1.2): box((0,y,1.72),(1.24,.05,.03),'black',.008)
    box((0,-.62,1.755),(.86,1.02,.05),'black',.012); box((.05,-.80,1.83),(.60,.50,.12),'canvas',.05)
    # face: one wide slot, square lamps in chamfered frames
    box((0,1.555,.845),(1.26,.06,.22),'black',.05)
    for x in np.linspace(-.22,.22,5): box((x,1.588,.845),(.05,.02,.13),'dark',.012); box((x,1.59,.92),(.05,.015,.012),'steel',.003)
    both((.46,1.585,.845),(.20,.04,.18),'dark',.045); both((.46,1.602,.845),(.158,.025,.138),'lamp',.04); both((.655,1.545,.845),(.06,.07,.10),'amber',.02)
    prism([(1.48,.48),(1.66,.52),(1.69,.64),(1.63,.70),(1.48,.70)],-.72,.72,'black',.02,lambda x,y,z:(x,y-.12*max(0,(abs(x)-.38)/.34),z)); box((0,1.70,.60),(.40,.03,.10),'steel',.008); both((.30,1.70,.545),(.045,.07,.07),'red',.012); both((.54,1.62,.60),(.11,.05,.06),'lamp',.012)
    prism([(-1.66,.50),(-1.78,.52),(-1.78,.66),(-1.66,.68)],-.72,.72,'black',.02); both((.62,-1.79,.59),(.12,.02,.07),'tail',.008); both((.45,-1.79,.59),(.07,.02,.05),'rev',.008); both((.30,-1.785,.53),(.045,.06,.06),'red',.01)
    for y in(.50,-.50): both((.741,y,.76),(.012,.010,.48),'dark',.002)
    both((.745,-.38,.965),(.03,.14,.03),'black',.01); both((.83,.40,1.13),(.15,.08,.15),'black',.03); both((.75,.42,1.09),(.10,.04,.035),'black',.01); both((.83,.358,1.13),(.12,.008,.115),'glass',.004)
    both((.745,-.07,.54),(.045,1.1,.12),'black',.02); both((.68,B-.52,.45),(.20,.016,.22),'rubber',.004)
    flare(F,r,top,z0,.735,.085,w=.06); flare(B,r,top,z0,.735,.085,w=.06)
    both((.33,0,.46),(.08,3.0,.10),'dark',.01); box((0,.25,.45),(.36,.6,.17),'dark',.03); cyl((-.45,-1.5,.42),(-.45,-1.80,.41),.026,'steel',10)
    return dict(R=.37,W=.215,rim=.200,style='steel',track=1.42,F=F,B=B,hub=.37,com=.70,spare=((0,-1.82,.93),'y'))

def cabin():
    """log cabin, origin at its floor middle, door to +X"""
    L,Wd,H=5.6,6.8,2.5
    for k in range(10):
        z=.18+k*.25
        for s in(-1,1): cyl((s*L/2,-Wd/2-.25,z),(s*L/2,Wd/2+.25,z),.13,'wood' if k%2 else 'wood2',8); cyl((-L/2-.25,s*Wd/2,z+.12),(L/2+.25,s*Wd/2,z+.12),.13,'wood2' if k%2 else 'wood',8)
    box((0,0,1.35),(L-.1,Wd-.1,2.6),'wood2',0)
    for s in(-1,1):
        add([(-L/2,s*Wd/2,2.7),(L/2,s*Wd/2,2.7),(0,s*Wd/2,4.6),(-L/2,s*(Wd/2-.12),2.7),(L/2,s*(Wd/2-.12),2.7),(0,s*(Wd/2-.12),4.6)],[(0,1,2),(3,4,5),(0,1,4,3),(1,2,5,4),(2,0,3,5)],'wood')
        a=math.atan2(1.9,2.8); box((s*1.62,0,3.62),(4.0,Wd+1.3,.10),'roofm',.02,(0,s*a,0)); box((s*1.60,0,3.80),(3.85,Wd+1.15,.26),'snow',.12,(0,s*a,0),seg=3)
    box((0,0,4.80),(.7,Wd+1.1,.28),'snow',.13,seg=3)
    box((L/2+.12,.9,1.15),(.10,1.0,2.05),'roofm',.02); box((L/2+.17,1.28,1.1),(.05,.05,.16),'steel',.01)
    for y in(-1.35,): box((L/2+.13,y,1.55),(.10,1.35,1.0),'wood',.02); box((L/2+.17,y,1.55),(.06,1.15,.80),'window',.0); box((L/2+.21,y,1.55),(.03,.05,.80),'wood',.004); box((L/2+.21,y,1.55),(.03,1.15,.05),'wood',.004)
    for s in(-1,1): box((-.6,s*(Wd/2+.13),1.55),(1.2,.10,.95),'wood',.02); box((-.6,s*(Wd/2+.17),1.55),(1.0,.06,.75),'window',0); box((-.6,s*(Wd/2+.21),1.55),(.05,.03,.75),'wood',.004); box((-.6,s*(Wd/2+.21),1.55),(1.0,.03,.05),'wood',.004)
    box((L/2+1.0,0,.10),(1.9,Wd,.20),'wood',.03)
    for y in(-3.1,3.1): cyl((L/2+1.75,y,.1),(L/2+1.75,y,2.65),.09,'wood',8)
    box((L/2+1.0,0,2.72),(2.2,Wd+.7,.09),'roofm',.02,(0,.10,0)); box((L/2+1.0,0,2.85),(2.1,Wd+.6,.20),'snow',.09,(0,.10,0),seg=3)
    box((-1.2,-1.6,4.5),(.8,.8,2.2),'stone',.05); box((-1.2,-1.6,5.68),(.95,.95,.16),'snow',.07,seg=3)
    ball((L/2+.35,1.7,2.35),.09,'window',10); 
    # wood pile
    random.seed(3)
    for i in range(7):
        for j in range(4-(i%2)): cyl((-L/2-.35-.0,-2.6+i*.26,.16+j*.23),(-L/2-1.1,-2.6+i*.26,.16+j*.23),.12,'wood' if (i+j)%2 else 'wood2',8)
def pump():
    box((0,0,.08),(1.1,1.1,.16),'stone',.03); box((0,0,.95),(.62,.46,1.6),'red',.05); box((0,-.235,1.32),(.44,.02,.30),'window',.01); box((0,.235,1.32),(.44,.02,.30),'window',.01); box((0,0,1.80),(.70,.54,.12),'snow',.05,seg=3); tube([(.32,0,1.2),(.52,0,.9),(.50,0,.5),(.36,0,.35)],.022,'black',6)
def flagpole():
    cyl((0,0,0),(0,0,3.2),.035,'wood',8,.025); box((0,.42,2.85),(.02,.80,.46),'yellow',.004); cyl((0,0,0),(0,0,.25),.13,'snow',10,.06)

def trailer():
    # ground at 0, bed at 0.66, coupling at the front
    com=.62; f,b=1.70,-2.32
    box((0,(f+b)/2,.62),(1.90,f-b,.07),'steel',.01)
    for y in np.linspace(b+.15,f-.15,9): box((0,y,.665),(1.78,.36,.03),'wood',.006)
    both((.93,(f+b)/2,.70),(.05,f-b,.20),'black',.01); box((0,f,.80),(1.90,.05,.40),'black',.01); box((0,b,.70),(1.90,.05,.20),'black',.01)
    for s in(-1,1): tube([(s*.80,f-.05,.52),(0,3.02,.52)],.045,'black',8)
    box((0,3.05,.54),(.13,.22,.12),'steel',.03); cyl((.22,2.55,.10),(.22,2.55,.78),.028,'steel',8); cyl((.17,2.55,.09),(.27,2.55,.09),.09,'rubber',12)
    both((1.04,-.18,.80),(.30,1.95,.05),'black',.02); both((1.18,-.18,.72),(.03,1.95,.14),'black',.01)
    both((.78,b-.03,.62),(.20,.03,.09),'tail',.01); both((.50,b-.03,.62),(.14,.03,.07),'amber',.01); both((.4,-.2,.50),(.08,3.6,.12),'dark',.01)
    return dict(R=.36,W=.235,rim=.20,style='steel',track=1.78,com=com)
def lorry():
    com=.99; F=1.95; B=-1.80
    both((.42,-.1,.86),(.10,6.0,.20),'dark',.01)
    # cab over the front axle
    prism([(3.05,.55),(3.10,1.25),(2.98,1.50),(2.66,2.42),(1.42,2.50),(1.36,.95),(2.38,.95),(2.38,.60)],-1.02,1.02,'paint',.05,lambda x,y,z:(x*(1-.06*max(0,(z-1.5)/.9)),y,z))
    prism([(3.006,1.56),(2.71,2.30),(2.66,2.30),(2.95,1.56)],-.90,.90,'glass',.01,lambda x,y,z:(x*(1-.05*max(0,(z-1.5)/.9)),y+.012,z))
    for s in(-1,1): prism([(2.80,1.58),(2.60,2.24),(1.78,2.28),(1.74,1.58)],s*1.0,s*.955,'glass',.01,lambda x,y,z:(x*(1-.055*max(0,(z-1.5)/.9))*1.012,y,z))
    box((0,3.09,1.02),(1.35,.06,.36),'black',.03); [box((0,3.13,.90+k*.08),(1.25,.02,.03),'steel',.006) for k in range(4)]
    both((.80,3.07,.82),(.30,.08,.18),'dark',.03); both((.80,3.10,.82),(.24,.05,.13),'lamp',.03); both((.99,3.02,.82),(.06,.10,.13),'amber',.02); box((0,3.06,.60),(2.02,.22,.22),'black',.03)
    both((1.18,2.82,1.95),(.10,.16,.46),'black',.04); both((1.07,2.80,2.12),(.18,.04,.04),'black',.01); both((.98,1.98,.62),(.14,.60,.06),'black',.01); box((0,2.0,2.56),(1.5,.5,.14),'paint',.06)
    # box body
    box((0,-1.0,1.10),(2.10,4.36,.12),'steel',.01); box((0,-1.0,2.10),(2.08,4.30,1.90),'can2',.04)
    for y in np.linspace(-3.0,1.0,9): both((1.045,y,2.10),(.012,.05,1.80),'steel',.003)
    for s in(-1,1): box((s*1.03,-1.0,3.04),(.06,4.34,.06),'steel',.01); box((s*1.03,-1.0,1.17),(.06,4.34,.06),'steel',.01)
    box((0,-3.17,2.1),(.02,.03,1.8),'dark',.004); both((.35,-3.18,1.8),(.03,.03,1.1),'steel',.006); box((0,-3.12,.80),(2.0,.12,.14),'black',.02); both((.84,-3.20,.80),(.22,.03,.11),'tail',.01); both((.56,-3.20,.80),(.16,.03,.09),'amber',.01)
    both((.98,B,1.03),(.32,1.10,.05),'black',.02); both((.72,.35,.70),(.42,.80,.42),'steel',.08)
    return dict(R=.44,W=.25,rim=.26,style='steel',track=1.80,com=com)
def crates():
    # sits on z=0, about 1.5 x 1.3
    for x,y,z,s in((-.38,-.32,.30,.60),(.32,-.34,.27,.54),(-.36,.34,.27,.54),(.33,.33,.30,.60),(-.05,0,.84,.52)):
        box((x,y,z),(s,s,s),'wood',.012)
        for q in(-1,1): box((x,y,z+q*(s/2-.03)),(s+.03,s+.03,.07),'wood2',.008); box((x+q*(s/2-.03),y,z),(.07,s+.03,s),'wood2',.008)
    box((0,0,.62),(1.42,.05,.015),'yellow',.003); box((.0,.0,1.11),(.10,.62,.012),'yellow',.003)
def logs():
    R=random.Random(4)
    for x,z in((-.60,.20),(-.20,.20),(.20,.20),(.60,.20),(-.40,.53),(0,.53),(.40,.53),(-.2,.86),(.2,.86)):
        r=R.uniform(.175,.20); a,b=1.55+R.uniform(-.1,.1),-1.95+R.uniform(-.1,.1); cyl((x,a,z),(x,b,z),r,'wood2',10,bevel=0); cyl((x,a+.004,z),(x,a+.01,z),r*.93,'cut',10); cyl((x,b-.004,z),(x,b-.01,z),r*.93,'cut',10)
    for y in(.9,-1.2): both((.86,y,.5),(.05,.05,1.0),'steel',.008); box((0,y,1.07),(.8,.05,.012),'yellow',.003)
def barrels():
    for x,y,m in((-.45,-.45,'blue'),(.18,-.45,'blue'),(-.45,.18,'red'),(.18,.18,'blue'),(-.14,.80,'red')):
        cyl((x,y,0),(x,y,.88),.29,m,18,bevel=.012); [cyl((x,y,z),(x,y,z+.03),.302,m,18) for z in(.27,.57)]; cyl((x+.13,y,.88),(x+.13,y,.90),.04,'steel',8)
    box((-.14,.05,.46),(1.35,1.3,.03),'yellow',.006)
def shed():
    # open steel workshop, 8 x 7 m, door to +X
    L,Wd,H=7.0,8.0,3.7
    box((0,0,.06),(L+1.2,Wd+.8,.12),'stone',.02)
    for y in np.linspace(-Wd/2,Wd/2,28): box((-L/2,y,H/2),(.05,.16,H),'can2' if int((y+9)*3)%2 else 'steel',.0)
    box((-L/2,0,H/2),(.03,Wd,H),'can2',0)
    for s in(-1,1):
        box((0,s*Wd/2,H/2),(L,.03,H),'can2',0)
        for x in np.linspace(-L/2,L/2,24): box((x,s*Wd/2,H/2),(.12,.06,H),'steel' if int((x+9)*3)%3==0 else 'can2',0)
        a=.16; box((0,s*2.05,H+.36),(L+.7,4.35,.09),'roofm',.01,(-s*a,0,0))
        cyl((L/2,s*(Wd/2-.1),0),(L/2,s*(Wd/2-.1),H),.10,'steel',8)
    box((L/2,0,H-.10),(.18,Wd,.30),'red',.02); add([(L/2,-Wd/2,H),(L/2,Wd/2,H),(L/2,0,H+.66),(L/2-.05,-Wd/2,H),(L/2-.05,Wd/2,H),(L/2-.05,0,H+.66)],[(0,1,2),(3,4,5),(0,1,4,3),(1,2,5,4),(2,0,3,5)],'can2')
    box((-L/2+.6,2.2,.55),(.7,2.4,.9),'wood2',.02); box((-L/2+.5,-2.4,1.0),(.5,1.6,1.9),'red',.03); box((0,0,H-.15),(.25,2.0,.08),'window',.01); [cyl((1.9+.0,-3.2,.16+k*.27),(1.9,-3.2,.40+k*.27),.40,'rubber',18) for k in range(4)]
def container():
    box((0,0,1.30),(2.44,6.06,2.59),'red',.03)
    for y in np.linspace(-2.85,2.85,20): both((1.225,y,1.30),(.03,.13,2.30),'red',.006)
    for x in(-.35,.35): box((x,3.05,1.3),(.04,.05,2.3),'steel',.01)
def tent():
    for s in(-1,1): add([(s*1.7,-2.1,0),(s*1.7,2.1,0),(0,2.1,2.15),(0,-2.1,2.15)],[(0,1,2,3)],'canvas'); add([(s*1.66,-2.1,0),(s*1.66,2.1,0),(0,2.1,2.10),(0,-2.1,2.10)],[(0,1,2,3)],'canvas')
    add([(-1.7,-2.08,0),(1.7,-2.08,0),(0,-2.08,2.13)],[(0,1,2)],'canvas'); add([(-1.7,-2.05,0),(1.7,-2.05,0),(0,-2.05,2.13)],[(0,1,2)],'canvas'); cyl((0,-2.3,2.15),(0,2.3,2.15),.03,'wood',6); [cyl((0,y,0),(0,y,2.15),.035,'wood',6) for y in(-2.1,2.1)]
    ball((0,1.2,1.75),.08,'window',8); box((2.6,1.0,.35),(1.4,.7,.06),'wood',.01); [box((2.6+q*.6,1.0,.17),(.06,.6,.34),'wood2',.01) for q in(-1,1)]
def mast():
    H=26.
    for k in range(3):
        a=2.0944*k; b=2.0944*(k+1); p=lambda t,z:((.75*(1-z/H)+.16)*math.cos(t),(.75*(1-z/H)+.16)*math.sin(t),z)
        for i in range(13):
            z=i*2.; cyl(p(a,z),p(a,z+2),.045,'red' if i%4<2 else 'chrome',5,cap=False); cyl(p(a,z),p(b,z+2),.022,'steel',4,cap=False); cyl(p(a,z),p(b,z),.022,'steel',4,cap=False)
    ball((0,0,H+.3),.16,'tail',8); cyl((0,0,H),(0,0,H+2.6),.03,'steel',5); box((2.4,1.2,1.1),(2.2,1.8,2.2),'can2',.03); box((3.52,1.2,1.4),(.03,.5,.4),'window',.0); box((0,0,.1),(2.4,2.4,.2),'stone',.03)
def pier():
    for y in range(12): box((0,-y*.95,.95),(2.6,.86,.09),'wood' if y%2 else 'wood2',.01)
    for y in range(0,12,3): both((1.2,-y*.95,.0),(.18,.18,2.6),'wood2',.02)
def bake(name,off=(0,0,0),ao=True,keep=1.0,occl=None):
    """turn the parts so far into one vertex list with per-vertex occlusion"""
    dg=bpy.context.evaluated_depsgraph_get(); V=[];N=[];C=[];A=[];T=[]; allv=[];allf=[]
    recs=[]
    for o in PARTS:
        e=o.evaluated_get(dg); me=e.to_mesh(); me.calc_loop_triangles()
        ang=math.cos(math.radians(o['ang'])); mats=M[MI[o['mat']]]
        base=len(allv); allv+= [v.co.copy() for v in me.vertices]; allf+=[tuple(base+i for i in t.vertices) for t in me.loop_triangles]
        bev=len(o.modifiers)>0
        # normals: bevelled parts use weighted corner normals, the rest smooth by angle
        fn=[p.normal.copy() for p in me.polygons]; area=[p.area for p in me.polygons]; vf=[[] for _ in me.vertices]
        for p in me.polygons:
            for vi in p.vertices: vf[vi].append(p.index)
        key={}
        for t in me.loop_triangles:
            tri=[]
            for li,vi in zip(t.loops,t.vertices):
                f=t.polygon_index
                if not o['smooth']: n=fn[f]
                else:
                    n=Vector((0,0,0)); lim=.55 if bev else ang
                    for g in vf[vi]:
                        if fn[g].dot(fn[f])>lim: n+=fn[g]*area[g]
                    n=n.normalized() if n.length>1e-9 else fn[f]
                k=(vi,round(n.x,2),round(n.y,2),round(n.z,2))
                if k not in key: key[k]=len(recs); recs.append((me.vertices[vi].co.copy(),n.copy(),mats))
                tri.append(key[k])
            T.append(tri)
        e.to_mesh_clear()
    aos=[1.0]*len(recs)
    if ao:
        bvh=BVHTree.FromPolygons(allv,allf); rnd=random.Random(1); dirs=[]
        for i in range(40):
            z=(i+.5)/40; a=i*2.39996; s=math.sqrt(1-z*z); dirs.append(Vector((s*math.cos(a),s*math.sin(a),z)))
        for i,(p,n,m) in enumerate(recs):
            q=n.to_track_quat('Z','Y'); h=0; s0=p+n*.006
            for d in dirs:
                w=q@d
                if w.z<0 and s0.z+w.z*.9<0: h+=.55*d.z; continue
                r=bvh.ray_cast(s0,w,.9)
                if r[0] is not None: h+=(1-(r[3]/.9)**1.0)*1.0*d.z
            aos[i]=max(.06,1-h/(40*.5)*1.05)
    out=[]
    for (p,n,m),a in zip(recs,aos):
        q=(-(p.x-off[0]),p.z-off[2],p.y-off[1]); nn=(-n.x,n.z,n.y)
        b=lambda f:max(0,min(255,int(round(f*255))))
        g=lambda f:b(max(0,f)**(1/2.2))
        out.append(struct.pack('<6f8B',*q,*nn,g(m[0]),g(m[1]),g(m[2]),b(a),b(m[3]),b(m[4]),m[5],b(m[6])))
    idx=[i for t in T for i in t]
    MODELS.append((name,out,idx)); print(f'{name}: {len(out)} vertices, {len(idx)//3} triangles'); clear(); PARTS.clear()
MODELS=[]
def rocks():
    RH=48; tops=[]
    for v in range(4):
        random.seed(40+v); bm=bmesh.new(); bmesh.ops.create_icosphere(bm,subdivisions=4,radius=1); sq=[(1,.85,.72),(.9,1.05,.60),(1.05,.8,.85),(.95,1,.5)][v]
        planes=[]
        for i in range(11):
            d=Vector((random.gauss(0,1),random.gauss(0,1),random.gauss(0,.8))).normalized(); planes.append((d,random.uniform(.66,.92)))
        for p in bm.verts:
            c=p.co.copy()
            for d,h in planes:
                k=c.dot(d)
                if k>h: c-=d*(k-h)*.92
            c*=1+.10*noise.noise(c*1.7+Vector((v*9,0,0)))+.035*noise.noise(c*5)
            p.co=Vector((c.x*sq[0],c.y*sq[1],c.z*sq[2]))
        me=bpy.data.meshes.new('r'); bm.to_mesh(me); bm.free(); o=bpy.data.objects.new('r',me); bpy.context.scene.collection.objects.link(o); o['mat']=MI.index('stone'); o['ang']=38; o['smooth']=True; PARTS.append(o)
        tree=BVHTree.FromPolygons([q.co for q in me.vertices],[tuple(f.vertices) for f in me.polygons]); t=[]
        for iz in range(RH):
            for ix in range(RH):
                gx=(ix/(RH-1)*2-1)*1.2; gz=(iz/(RH-1)*2-1)*1.2; r=tree.ray_cast(Vector((-gx,gz,5)),Vector((0,0,-1)))
                t.append(r[0].z if r[0] is not None and r[0].z>-.3 else -9.)
        tops.append(t); bake(f'rock{v}')
    open(ROOT+'/assets/rocks.bin','wb').write(b''.join(struct.pack(f'<{RH*RH}f',*t) for t in tops))
ALL=['suv','pickup','mini','trailer','lorry','props','yard','rocks']
if __name__=='__main__':
    clear(); which=sys.argv[1:] or ALL
    for n,fn in(('suv',suv),('pickup',pickup),('mini',mini)):
        if n not in which: continue
        d=fn(); sp,o=d['spare']; hold=PARTS[:]; PARTS.clear(); wheel(d['R']*.985,d['W']*.95,d['rim'],d['style'])
        rot={'y':Matrix.Rotation(-math.pi/2,4,'Z'),'t':Matrix.Rotation(math.radians(-75),4,'Y')}[o]
        for q in PARTS: q.data.transform(Matrix.Translation(sp)@rot); 
        PARTS[:0]=hold; bake(n+'.body',(0,0,d['com']))
        wheel(d['R'],d['W'],d['rim'],d['style']); bake(n+'.wheel'); 
        axle(d['track'],d['R'],.18,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True); bake(n+'.axleR',ao=False)
    for n,fn in(('trailer',trailer),('lorry',lorry)):
        if n in which: d=fn(); bake(n+'.body',(0,0,d['com'])); wheel(d['R'],d['W'],d['rim'],d['style'],22); bake(n+'.wheel'); axle(d['track'],d['R'],0,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True); bake(n+'.axleR',ao=False)
    if 'yard' in which:
        for fn in(crates,logs,barrels,shed,container,tent,mast,pier): fn(); bake(fn.__name__)
    if 'props' in which: cabin(); bake('cabin'); pump(); bake('pump'); flagpole(); bake('flag')
    if 'rocks' in which: rocks()
    part='-part' if len(which)<len(ALL) else ''
    with open(ROOT+f'/assets/models{part}.bin' if not part else f'/tmp/models-{which[0]}.bin','wb') as f:
        f.write(struct.pack('<4sI',b'JOM1',len(MODELS)))
        for n,v,i in MODELS: f.write(struct.pack('<16sII',n.encode(),len(v),len(i))+b''.join(v)+struct.pack(f'<{len(i)}I',*i))

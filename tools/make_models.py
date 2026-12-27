"""Models of the vehicles, cabin and rocks. Every shape is our own design, built here from code with
Blender's Python module (pip install bpy). Writes assets/models.bin and assets/rocks.bin.
Blender axes: X right, Y forward, Z up, ground at Z=0. Game axes: x left, y up, z forward."""
import bpy, bmesh, math, struct, os, sys, random, numpy as np
from mathutils import Vector, Matrix, noise
from mathutils.bvhtree import BVHTree
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
# material: r,g,b, rough, metal, kind, dirt    kind 0 plain 1 paint 2 glass 3 headlamp 4 tail 5 amber 6 reverse 7 light bar 8 warm window 9 snow 10 leather 11 dials 12 cabin trim
M=dict(paint=(1,1,1,.32,.0,1,1), black=(.030,.031,.034,.62,0,0,1), rubber=(.022,.022,.024,.88,0,0,1), glass=(.02,.024,.028,.07,0,2,.55),
 chrome=(.62,.63,.65,.24,1,0,.8), steel=(.30,.31,.33,.42,1,0,1), dark=(.012,.012,.013,.9,0,0,.6), lamp=(.85,.88,.9,.12,0,3,.35), tail=(.45,.02,.015,.2,0,4,.4),
 amber=(.75,.27,.03,.2,0,5,.4), rev=(.8,.8,.8,.2,0,6,.4), bar=(.9,.92,.95,.12,0,7,.3), rim=(.40,.41,.43,.38,1,0,1), rimd=(.055,.056,.06,.42,.6,0,1), can=(.16,.19,.10,.55,0,0,1), red=(.42,.03,.02,.45,0,0,1),
 wood=(.21,.125,.07,.82,0,0,0), wood2=(.15,.09,.052,.86,0,0,0), snow=(.88,.92,.98,.75,0,9,0), window=(1.0,.62,.25,.4,0,8,0), stone=(.25,.25,.26,.85,0,0,0), can2=(.42,.46,.47,.5,.3,0,.7), blue=(.03,.09,.25,.4,0,0,.8), cut=(.45,.30,.16,.8,0,0,.3), tarp=(.10,.13,.16,.8,0,0,.8), canvas2=(.085,.095,.075,.78,0,10,0), canvas=(.30,.27,.2,.85,0,0,.9), roofm=(.10,.06,.05,.6,0,0,0), yellow=(.75,.5,.03,.5,0,0,.6),
 leather=(.150,.066,.030,.52,0,10,0), leather2=(.050,.040,.034,.50,0,10,0), vinyl=(.115,.100,.078,.60,0,10,0), trim=(.040,.039,.039,.70,0,12,0), trim2=(.105,.098,.088,.80,0,12,0), dial=(.02,.025,.03,.2,0,11,0), silver=(.34,.35,.36,.38,.7,0,1), white=(.60,.59,.55,.34,0,0,1), rimw=(.50,.49,.45,.45,0,0,1))
MI=list(M)
def clear():
    for o in list(bpy.data.objects): bpy.data.objects.remove(o,do_unlink=True)
    for m in list(bpy.data.meshes): bpy.data.meshes.remove(m)
PARTS=[]; LAY=['body']   # layer that new parts go to: body, fine (cabin and small parts, drawn near the camera only) or glass
def add(verts,faces,mat,bevel=0,seg=2,ang=30,smooth=True,xf=None):
    me=bpy.data.meshes.new('m'); me.from_pydata([tuple(v) for v in verts],[],[tuple(f) for f in faces]); me.validate()
    bm=bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm,faces=bm.faces); bm.to_mesh(me); bm.free()
    if xf is not None: me.transform(xf)
    o=bpy.data.objects.new('o',me); bpy.context.scene.collection.objects.link(o); o['mat']=MI.index(mat); o['ang']=ang; o['smooth']=smooth; o['lay']=LAY[0]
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
def prism(prof,x0,x1,mat,bevel=.02,shape=None,seg=2,xs=1):
    """profile of (y,z) pulled across x from x0 to x1 in xs steps; shape(x,y,z)->(x,y,z) bends it"""
    n=len(prof); v=[(x0+(x1-x0)*k/xs,y,z) for k in range(xs+1) for y,z in prof]
    if shape: v=[shape(*p) for p in v]
    f=[tuple(range(n)),tuple(range(n*(xs+1)-1,n*xs-1,-1))]+[(k*n+i,k*n+(i+1)%n,(k+1)*n+(i+1)%n,(k+1)*n+i) for k in range(xs) for i in range(n)]
    return add(v,f,mat,bevel,seg)
def hull(prof,hw,bevel,shape,zs,ys,seg=2):
    """the painted lower body: like prism, but cut into strips first, so it can curve and shade evenly"""
    n=len(prof); bm=bmesh.new(); a=[bm.verts.new((-hw,y,z)) for y,z in prof]; b=[bm.verts.new((hw,y,z)) for y,z in prof]; bm.faces.new(a); bm.faces.new(b[::-1])
    for i in range(n): j=(i+1)%n; bm.faces.new((a[i],a[j],b[j],b[i]))
    for ax,vals in ((2,zs),(1,ys)):
        for q in vals:
            co=[0,0,0]; no=[0,0,0]; co[ax]=q; no[ax]=1; bmesh.ops.bisect_plane(bm,geom=bm.verts[:]+bm.edges[:]+bm.faces[:],plane_co=co,plane_no=no,dist=.004)
    bm.verts.index_update(); v=[shape(*p.co) for p in bm.verts]; f=[[q.index for q in g.verts] for g in bm.faces]; bm.free(); return add(v,f,'paint',bevel,seg)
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

def wheel(R,W,rim,style,lugs=26,deep=0):
    """axle along X, centred, outer face +X"""
    prof=[(-.38*W,rim),(-.46*W,rim+.01),(-.52*W,rim+.35*(R-rim)),(-.52*W,rim+.62*(R-rim)),(-.47*W,R-.030-deep),(-.38*W,R-.014-deep),(0,R-.010-deep),(.38*W,R-.014-deep),(.47*W,R-.030-deep),(.52*W,rim+.62*(R-rim)),(.52*W,rim+.35*(R-rim)),(.46*W,rim+.01),(.38*W,rim)]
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
        lug(t,st*.30,.06*W,.33*W,st*.42,R-.016-deep,R+.004); lug(t+st*.5,st*.30,-.06*W,-.33*W,st*.42,R-.016-deep,R+.004)
        lug(t+st*.62,st*.29,.35*W,.53*W,st*.05,R-.05-deep,R-.002); lug(t+st*.12,st*.29,-.35*W,-.53*W,st*.05,R-.05-deep,R-.002)
    # rim
    m={'steel':'rimd','holes':'rimw','work':'rimd'}.get(style,JI_RIMM.get(style,'rim'))
    prof=[(.40*W,rim+.012),(.44*W,rim-.004),(.40*W,rim-.022),(.18*W,rim-.034),(-.36*W,rim-.03),(-.44*W,rim)]
    v=[];f=[];k=len(prof); n=32
    for i in range(n):
        t=2*math.pi*i/n
        for x,r in prof: v.append((x,r*math.cos(t),r*math.sin(t)))
    for i in range(n):
        for j in range(k-1): f.append((i*k+j,i*k+j+1,((i+1)%n)*k+j+1,((i+1)%n)*k+j))
    add(v,f,m,ang=35)
    cyl((-.20*W,0,0),(-.14*W,0,0),rim*.93,'dark',24); cyl((-.12*W,0,0),(-.02*W,0,0),rim*.62,'steel',24)     # back and brake disc
    if style in JI_RIMM: ji_rim(style,W,rim)
    elif style=='five':      # five broad spokes, dished
        for i in range(5):
            t=2*math.pi*i/5; e=lambda r,q,x:(x,r*math.cos(t+q),r*math.sin(t+q)); ro=rim-.018
            add([e(.05,-.55,.16*W),e(.05,.55,.16*W),e(ro,.27,.24*W),e(ro,-.27,.24*W),e(.05,-.55,.24*W),e(.05,.55,.24*W),e(ro*.55,.20,.33*W),e(ro,.21,.36*W),e(ro,-.21,.36*W),e(ro*.55,-.20,.33*W)],[(3,2,1,0),(4,5,6,9),(9,6,7,8),(0,1,5,4),(1,2,7,6,5),(3,0,4,9,8),(2,3,8,7)],m,.006,1)
    elif style in('holes','work'):      # pressed steel: a dished plate with slots, deep for the work truck
        d=.16 if style=='holes' else -.10
        cyl((d*W,0,0),((d+.10)*W,0,0),rim*.90,m,28,rim*.60,0); cyl(((d+.10)*W,0,0),((d+.04)*W,0,0),rim*.60,m,24,rim*.34)
        for i in range(12 if style=='holes' else 8):
            t=2*math.pi*i/(12 if style=='holes' else 8); r=rim*.77; ball(((d+.055)*W,r*math.cos(t),r*math.sin(t)),.024 if style=='holes' else .032,'dark',8,(.45,1,1))
        if style=='work':
            cyl((-.05*W,0,0),(.30*W,0,0),.085,'steel',14,.070); cyl((.30*W,0,0),(.33*W,0,0),.050,'red',12,.045)
            for i in range(8): t=2*math.pi*(i+.5)/8; cyl((-.04*W,.112*math.cos(t),.112*math.sin(t)),(.08*W,.112*math.cos(t),.112*math.sin(t)),.012,'chrome',6)
    elif style=='steel':
        cyl((.05*W,0,0),(.16*W,0,0),rim*.90,m,24,rim*.55,0); cyl((.16*W,0,0),(.13*W,0,0),rim*.55,m,24,rim*.3)
        for i in range(8):
            t=2*math.pi*i/8; r=rim*.72; ball((.115*W,r*math.cos(t),r*math.sin(t)),.030,'dark',6,(.5,1,1))
    else:
        for i in range(6):
            t=2*math.pi*i/6
            for s in(-1,1):
                a=t+s*.13; c=Vector((.20*W,0,0)); e=Vector((.27*W,(rim-.02)*math.cos(a),(rim-.02)*math.sin(a))); cyl(c+Vector((0,.05*math.cos(t),.05*math.sin(t))),e,.026,m,6,.021)
    cyl((.05*W,0,0),(.27*W,0,0),.062,m,14,.052); cyl((.27*W,0,0),(.34*W,0,0),.034,'black',12,.030)
    for i in range(6): t=2*math.pi*(i+.5)/6; cyl((.22*W,.075*math.cos(t),.075*math.sin(t)),(.29*W,.075*math.cos(t),.075*math.sin(t)),.010,'chrome',6)

def axle(track,R,diffx,rear,full=True):
    """beam axle seen from the hub height; origin at its middle"""
    cyl((-track/2+.12,0,0),(track/2-.12,0,0),.045,'dark',10); ball((diffx,0,0),.135,'dark',12,(1,.95,1.05)); cyl((diffx,-.16 if not rear else .0,0),(diffx,.0 if not rear else .16,0),.06,'dark',10)
    for s in(-1,1):
        cyl((s*(track/2-.20),0,0),(s*(track/2-.10),0,0),.105,'dark',12); x=s*(track/2-.30)
        if not full: continue
        cyl((x,.0,.03),(x,.0,.06),.075,'steel',10); cyl((x-s*.09,-.10 if rear else .10,-.03),(x-s*.13,-.16 if rear else .13,.34),.026,'yellow',7); cyl((x-s*.09,-.10 if rear else .10,-.05),(x-s*.10,-.12 if rear else .11,.12),.034,'black',7)
        pts=[(x+.062*math.cos(t),.062*math.sin(t),.06+.26*t/(2*math.pi*4)) for t in [2*math.pi*4*i/24 for i in range(25)]]; [cyl(a,b,.010,'black',4,cap=False) for a,b in zip(pts,pts[1:])]
        cyl((s*.36,0,-.04),(s*.40,.62 if rear else -.62,.03),.022,'dark',6)
    if full and not rear: cyl((-track/2+.16,-.13,.02),(track/2-.16,-.13,.02),.016,'steel',6); cyl((-track/2+.2,.10,.06),(track/2-.45,.12,.10),.015,'steel',6)

def rarch(yc,r,top,z0,n=9):
    """rounded opening for a wheel, listed from front to back"""
    return [(yc+r,z0)]+[(yc+r*math.copysign(abs(math.cos(t))**.80,math.cos(t)),z0+(top-z0)*math.sin(t)**.80) for t in [math.pi*(i+.8)/(n+.6) for i in range(n)]]+[(yc-r,z0)]
def lip(yc,r,top,z0,x,out,mat='black',w=.06,round_=.45,fn=None):
    """flare that follows any arch: a flat lip and a sloping outside"""
    fn=fn or rarch; a=fn(yc,r,top,z0); b=fn(yc,r+w,top+w,z0); n=len(a)
    for sx in(1,-1):
        v=[]
        for (y,z),(Y,Z) in zip(a,b): v+=[(sx*(x-.03),y,z),(sx*(x+out),y,z),(sx*(x+out),y+(Y-y)*.35,z+(Z-z)*.35),(sx*(x+out*round_),y+(Y-y)*.8,z+(Z-z)*.8),(sx*(x-.03),Y,Z)]
        f=[(i*5+j,i*5+j+1,(i+1)*5+j+1,(i+1)*5+j) for i in range(n-1) for j in range(4)]+[tuple(range(5)),tuple((n-1)*5+j for j in range(4,-1,-1))]
        add(v,f,mat,ang=42)
def cut(o,c,s):
    """takes a box out of a part"""
    k=box(c,s,'dark',0); PARTS.pop(); k.hide_render=True; b=o.modifiers.new('c','BOOLEAN'); b.object=k; b.operation='DIFFERENCE'; b.solver='EXACT'
def tub(o,hw,f,b,floor,B=None,over=None):
    """hollows the body for the cabin; behind the rear arch the floor is higher"""
    m=b if B is None else B
    cut(o,(0,(f+m)/2,floor+1),(2*hw,f-m,2))
    if B is not None: cut(o,(0,(B+.03+b)/2,over+1),(2*hw,B+.03-b,2))
def lbox(M_,c,s,mat,bevel=.012,seg=1):
    x,y,z=s[0]/2,s[1]/2,s[2]/2; v=[Vector((c[0]+i*x,c[1]+j*y,c[2]+k*z)) for k in(-1,1) for j in(-1,1) for i in(-1,1)]
    return add(v,[(0,1,3,2),(4,5,7,6),(0,1,5,4),(2,3,7,6),(0,2,6,4),(1,3,7,5)],mat,min(bevel,min(s)*.45),seg,xf=M_)
def seat(x,y,z,w,mat,h=.56,head=True,lean=.20):
    """a seat: z is the top of the cushion, y the middle of it"""
    box((x,y,z-.075),(w*.70,.48,.15),mat,.045,(.07,0,0)); 
    for s in(-1,1): box((x+s*w*.42,y,z-.055),(w*.17,.50,.17),mat,.045,(.07,0,0),seg=1)
    Q=Matrix.Translation((x,y-.23,z-.05))@Matrix.Rotation(lean,4,'X')
    lbox(Q,(0,-.055,h/2),(w*.72,.11,h),mat,.04,2)
    for s in(-1,1): lbox(Q,(s*w*.42,-.025,h*.47),(w*.17,.15,h*.88),mat,.045)
    n=4
    for i in range(n): lbox(Q,(0,.004,h*(.20+.70*i/(n-1))),(w*.60,.022,h*.19),mat,.010); 
    for i in range(3): box((x,y-.12+i*.13,z-.002+.009*i),(w*.60,.115,.022),mat,.010,(.07,0,0),seg=1)
    if head:
        lbox(Q,(0,-.05,h+.135),(.27,.095,.17),mat,.04,2)
        for s in(-1,1): lbox(Q,(s*.07,-.05,h+.03),(.014,.014,.08),'chrome',0)
HELM={}
def inside(name,hw,f0,b0,floor,belt,w1,tz,f1,b1,mat,rows,doors,dx=.36,rear=None):
    """the cabin: dashboard, wheel, seats, door linings, roof lining. rows: (y, seats) or (y, 'bench')"""
    LAY[0]='fine'; c=tz-.80; W=hw*2-.03
    # dashboard with a padded top, hood over the dials, middle stack and a grab bar
    box((0,f0-.19,belt-.12),(W,.32,.26),'trim2',.03); box((0,f0-.17,belt+.022),(W,.42,.05),'trim',.022); box((-dx,f0-.33,belt+.062),(.38,.15,.075),'trim',.03)
    box((-dx,f0-.372,belt-.010),(.34,.03,.115),'black',.01,seg=1); 
    for x,r in((-.075,.048),(.075,.048),(0,.030)): cyl((-dx+x,f0-.385,belt-.008),(-dx+x,f0-.392,belt-.008),r,'dial',14); box((-dx+x+r*.32,f0-.3935,belt-.008+r*.25),(r*.85,.002,.004),'amber',0,(0,-.65,0))
    box((0,f0-.33,belt-.16),(.27,.14,.34),'trim',.02); box((0,f0-.405,belt-.065),(.20,.012,.085),'dial',.004,seg=1); [box((x,f0-.402,belt-.155),(.10,.012,.045),'black',.006,seg=1) for x in(-.06,.06)]; [cyl((x,f0-.398,belt-.225),(x,f0-.420,belt-.225),.018,'chrome',8) for x in(-.07,0,.07)]
    box((dx+.02,f0-.352,belt-.135),(.40,.012,.13),'trim',.004,seg=1); tube([(dx-.13,f0-.36,belt-.03),(dx-.13,f0-.415,belt-.03),(dx+.15,f0-.415,belt-.03),(dx+.15,f0-.36,belt-.03)],.012,'black',6)
    for x in(-hw+.10,hw-.10): box((x,f0-.375,belt-.045),(.11,.012,.055),'black',.006,seg=1)
    # steering column; the wheel itself is a model of its own, so it can turn
    hy,hz=f0-.50,belt+.035; HELM[name]=(-dx,hy,hz); cyl((-dx,f0-.24,belt-.115),(-dx,hy+.03,hz-.018),.034,'trim',10); [cyl((-dx,f0-.40,belt-.025),(-dx+s*.16,f0-.42,belt-.005),.008,'black',5) for s in(-1,1)]
    # console, levers, handbrake
    ce=rows[0][0]-.20; box((0,(f0-.38+ce)/2,floor+.13),(.21,f0-.38-ce,.27),'trim',.025); cyl((0,f0-.56,floor+.25),(.0,f0-.64,floor+.47),.010,'chrome',6); ball((0,f0-.645,floor+.485),.027,'black',8); cyl((.06,f0-.66,floor+.25),(.06,f0-.71,floor+.38),.009,'chrome',6); ball((.06,f0-.713,floor+.39),.021,'black',6); box((-.05,rows[0][0]+.05,floor+.31),(.028,.26,.03),'black',.01,(.25,0,0),seg=1)
    # floor mat and pedals
    box((0,(f0+rows[0][0]-.35)/2,floor+.008),(W,f0-rows[0][0]+.35,.016),'trim',.0)
    for x in(-.10,.02,.12): box((-dx+x,f0-.14,floor+.16),(.055,.02,.09),'black',.005,(-.5,0,0),seg=1)
    for y,n in rows:
        if n=='bench':
            for x in(-W/4+.01,W/4-.01): seat(x,y,c,W/2-.05,mat,.54)
            box((0,y,floor+(c-.15-floor)/2),(W-.1,.44,c-.15-floor),'trim',.02,seg=1)
        else:
            for x in(-dx,dx): seat(x,y,c,.50,mat,.60); box((x,y,floor+(c-.15-floor)/2),(.42,.42,c-.15-floor),'trim',.02,seg=1)
    if rear:   # load floor
        box((0,(rear[0]+rear[1])/2,rear[2]+.012),(W,rear[0]-rear[1],.024),'trim2',.0)
    # door linings with armrest, pull and winder
    for a,b in doors:
        both((hw-.012,(a+b)/2,(belt+floor)/2+.02),(.03,a-b-.03,belt-floor-.12),'trim2',.012,seg=1); both((hw-.045,(a+b)/2-.03,belt-.20),(.07,(a-b)*.55,.05),mat,.018,seg=1); both((hw-.035,a-.18,belt-.10),(.02,.10,.02),'chrome',.004,seg=1); both((hw-.030,(a+b)/2,belt-.03),(.02,a-b-.05,.04),mat,.01,seg=1)
    # roof lining, visors, mirror
    box((0,(f1+b1)/2,tz-.012),(2*w1-.02,f1-b1-.02,.02),'trim2',0); both((dx-.02,f1-.12,tz-.040),(.36,.16,.022),'trim2',.008,(.25,0,0),seg=1); box((0,f1-.03,tz-.075),(.22,.03,.06),'black',.012,seg=1); box((0,f1-.046,tz-.075),(.20,.004,.045),'chrome',0)
    LAY[0]='body'
def helm():
    """steering wheel, axis up"""
    n,m=24,6; R,r=.188,.0145; v=[];f=[]
    for i in range(n):
        a=2*math.pi*i/n
        for j in range(m): b=2*math.pi*j/m; q=R+r*math.cos(b); v.append((q*math.cos(a),q*math.sin(a),r*math.sin(b)))
    for i in range(n):
        for j in range(m): f.append((i*m+j,((i+1)%n)*m+j,((i+1)%n)*m+(j+1)%m,i*m+(j+1)%m))
    add(v,f,'leather2'); cyl((0,0,-.045),(0,0,.004),.050,'trim',14,.042)
    for a in(0,math.pi,-math.pi/2): c,s=math.cos(a),math.sin(a); add([(c*.03-s*w,s*.03+c*w,z-.012) for w in(-.020,.020) for z in(-.007,.007)]+[(c*.185-s*w,s*.185+c*w,z) for w in(-.013,.013) for z in(-.006,.006)],[(0,1,3,2),(4,5,7,6),(0,1,5,4),(2,3,7,6),(0,2,6,4),(1,3,7,5)],'trim',.003,1)
def house(bz,tz,f0,f1,b0,b1,w0,w1,side,back,a=.055,ft=.94,wip=(.18,.62)):
    """the glass and its pillars. side: strips on the side walls, back: strips on the rear wall"""
    A=lambda s:(s*w0,f0,bz); Bq=lambda s:(s*w0,b0,bz); C=lambda s:(s*w1,b1,tz); D=lambda s:(s*w1,f1,tz)
    LAY[0]='glass'; o=add([A(-1),A(1),Bq(1),Bq(-1),D(-1),D(1),C(1),C(-1)],[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],'glass'); LAY[0]='body'
    bm=bmesh.new(); bm.from_mesh(o.data); bmesh.ops.delete(bm,geom=[f for f in bm.faces if abs(f.normal.z)>.95],context='FACES'); bm.to_mesh(o.data); bm.free()
    L=Patch(Bq(1),A(1),D(1),C(1)); Rr=Patch(A(-1),Bq(-1),C(-1),D(-1))
    for P,fl in((L,lambda u:u),(Rr,lambda u:1-u)):
        for q in side: u0,u1=sorted((fl(q[0]),fl(q[1]))); P.rect(u0,u1,q[2],q[3],-.022,q[4] if len(q)>4 else .022,q[5] if len(q)>5 else 'paint',.008)
    fr=Patch(A(-1),A(1),D(1),D(-1)); fr.n=-fr.n if fr.n.y<0 else fr.n
    for u in((0,a),(1-a,1)): fr.rect(u[0],u[1],0,1,-.022,.018,'paint')
    fr.rect(0,1,ft,1.02,-.022,.018,'paint'); fr.rect(0,1,-.03,.05,-.022,.018,'black')
    LAY[0]='fine'
    for x in wip: fr.slab([(x,.05),(x+.02,.05),(x+.30,.13),(x+.30,.11)],.01,.026,'black',.002)
    LAY[0]='body'; bk=Patch(Bq(1),Bq(-1),C(-1),C(1)); bk.n=-bk.n if bk.n.y>0 else bk.n
    for q in back: bk.rect(*q[:4],-.022,q[4] if len(q)>4 else .02,'paint')
def gaps(x,ys,z0,z1,sills=()):
    for y in ys: both((x,y,(z0+z1)/2),(.012,.010,z1-z0),'dark',.002,seg=1)
    for a,b in sills: both((x,(a+b)/2,z0),(.012,a-b,.010),'dark',.002,seg=1)
def handle(x,y,z,m='black'): both((x-.004,y,z),(.012,.17,.055),'dark',.005,seg=1); both((x+.012,y,z+.006),(.024,.15,.022),m,.008,seg=1)
def hook(x,y,z,m='red',d=1):
    for s in(-1,1): tube([(s*x-.028,y,z+.03),(s*x-.028,y+d*.055,z),(s*x+.028,y+d*.055,z),(s*x+.028,y,z+.03)],.013,m,6)
def mirror(x,y,z,s=(.17,.09,.19)):
    both((x,y,z),s,'black',.03); both((x-.10,y+.02,z-s[2]*.32),(.14,.045,.035),'black',.01,seg=1); both((x,y-s[1]/2-.003,z),(s[0]-.035,.008,s[2]-.04),'glass',.004,seg=1)
def under(F,B,floor,tank=-1,ex=(-.6,-2.5),x=.40):
    """what hangs below: gearbox, transfer case, shafts, tank, exhaust"""
    LAY[0]='fine'; z=floor-.12
    box((0,F-.55,z-.02),(.36,.66,.22),'steel',.05,seg=1); box((.02,F-1.12,z-.03),(.40,.34,.20),'steel',.05,seg=1); cyl((.18,F-.25,z-.09),(.18,F-1.05,z-.05),.028,'dark',8); cyl((0,F-1.28,z-.02),(0,B+.18,z-.08),.036,'dark',8); [ball((0,y,q),.05,'steel',6) for y,q in((F-1.30,z-.02),(B+.20,z-.08))]
    for y in(F-1.1,(F+B)/2-.45): box((0,y,z+.02),(.95,.09,.06),'dark',.01,seg=1)
    box((x*tank*-1*.9,B+.75,z-.02),(.34,.62,.20),'black',.05,seg=1)
    X=x*tank*.92; tube([(X*.5,F-.75,z),(X,F-1.05,z-.02),(X,B+.62,z-.02)],.026,'steel',7); cyl((X,B+1.15,z-.02),(X,B+.62,z-.02),.075,'steel',12); tube([(X,B+.62,z-.02),(X*1.15,B+.25,z+.13),(X*1.15,B-.25,z+.13),(ex[0],ex[1]+.25,z),(ex[0],ex[1],z-.015)],.027,'steel',7)
    LAY[0]='body'
def lights_row(y,z,xs,s,mat): 
    for x in xs: both((x,y,z),s,mat,.012)

def suv():
    z0=.60; F=1.32; B=-1.48; top=.99; r=.56; hw=.905
    low=[(2.20,.70),(2.23,1.00),(2.16,1.115),(1.95,1.15),(.66,1.205),(-2.28,1.19),(-2.34,1.10),(-2.32,.70),(-2.24,z0)]+arch(B,r,top,z0)[::-1]+[(B+r+.06,.50),(F-r-.06,.50)]+arch(F,r,top,z0)[::-1]+[(2.12,z0)]
    def sh(x,y,z): return (x*(1-.045*max(0,(.80-z)/.3)-.03*max(0,(z-1.0)/.2)-.035*max(0,(y-1.7)/.5)),y,z)
    o=hull(low,hw,.028,sh,(.80,.92,1.06),(-1.9,-.78,-.42,.10,.60,1.7,2.0)); tub(o,.80,.60,-2.24,.64,B+r+.05,top+.05)
    box((0,1.38,.72),(1.36,1.34,.44),'dark',.02); box((0,B-.02,.72),(1.36,1.24,.44),'dark',.02)                                        # inner body behind the arches
    # shoulder crease and lower cladding
    both((.905,-.08,.60),(.05,1.62,.16),'black',.02); both((.93,-.08,.43),(.10,1.66,.07),'black',.025)
    for y in(-.6,.45): both((.86,y,.45),(.12,.05,.05),'dark',.01)
    both((.907,-.06,1.02),(.018,4.05,.030),'black',.006)
    # bonnet: raised middle with a step, vents
    prism([(2.08,1.118),(2.0,1.158),(.74,1.232),(.70,1.18)],-.56,.56,'paint',.02); both((.36,1.02,1.222),(.20,.34,.012),'black',.005,(-.058,0,0))
    # cabin walls
    bz,tz=1.19,1.80; f0,f1=.62,.14; b0,b1=-2.30,-2.20; w0,w1=.875,.755
    house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.02,.07),(0,1,.93,1.02),(0,.05,0,1),(.285,.33,0,1),(.60,.635,0,1,.020,'black'),(.955,1.0,0,1),(.05,.285,.07,.10,.012,'black'),(.33,.955,.07,.10,.012,'black')],[(0,.07,0,1),(.93,1,0,1),(0,1,.9,1.02),(0,1,-.02,.12),(.56,.60,0,1,.018)])
    inside('suv',.80,f0,b0,.64,1.19,w1,tz,f1,b1,'leather',[(-.12,2),(-.60,'bench')],[(.50,-.40),(-.44,-.84)],rear=(-.88,b0+.08,top+.05))
    both((w1+.016,(f1+b1)/2,tz-.002),(.030,f1-b1+.05,.018),'black',0); box((0,f1+.022,tz+.001),(2*w1+.04,.03,.020),'black',.006,seg=1)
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
    prism([(2.18,.50),(2.40,.55),(2.42,.74),(2.36,.80),(2.16,.80)],-.93,.93,'black',.022,lambda x,y,z:(x,y-.16*max(0,(abs(x)-.55)/.4),z+.05*max(0,(abs(x)-.55)/.4)*(1 if z<.6 else 0)),xs=8)
    box((0,2.425,.655),(.52,.03,.13),'steel',.008); box((0,2.445,.655),(.26,.03,.055),'dark',.01); both((.42,2.44,.60),(.05,.08,.08),'red',.012); both((.70,2.36,.665),(.15,.05,.085),'dark',.01); both((.70,2.38,.665),(.115,.02,.06),'lamp',.01)
    tube([(-.46,2.36,.80),(-.46,2.34,1.03),(.46,2.34,1.03),(.46,2.36,.80)],.024,'black',8)
    prism([(2.17,.42),(2.30,.50),(2.10,.52),(1.86,.44)],-.55,.55,'steel',.01)
    prism([(-2.30,.56),(-2.47,.58),(-2.47,.76),(-2.30,.78)],-.92,.92,'black',.02); both((.45,-2.475,.60),(.05,.06,.07),'red',.012)
    # rear door with wheel, lamps, ladder
    both((.80,-2.345,.98),(.11,.03,.30),'black',.01); both((.80,-2.362,1.06),(.085,.02,.12),'tail',.01); both((.80,-2.362,.955),(.085,.02,.05),'amber',.008); both((.80,-2.362,.89),(.085,.02,.05),'rev',.008)
    box((.14,-2.335,.95),(.012,.012,.50),'dark',.002); box((-.62,-2.345,1.05),(.04,.03,.14),'black',.01); box((.42,-2.345,.86),(.34,.012,.12),'steel',.006)
    # door lines, handles, mirrors, filler, exhaust, flaps
    for y in(.60,-.42,-1.02): both((.904,y,.86),(.012,.010,.50),'dark',.002)
    both((.899,-.42+.51,.62),(.01,1.02,.008),'dark',.001)
    for y in(-.28,-.90+.03): both((.905,y,1.085),(.03,.16,.03),'black',.01)
    both((1.00,.50,1.27),(.17,.09,.19),'black',.03); both((.90,.52,1.21),(.12,.05,.04),'black',.01)
    both((1.0,.453,1.275),(.135,.008,.15),'glass',.004)
    box((-.90,-1.72,1.09),(.012,.15,.13),'dark',.004); 
    under(F,B,.50+.10,-1,(-.62,-2.50))
    both((.80,B-.60,.52),(.25,.018,.26),'rubber',.004); both((.80,F-.61,.50),(.22,.018,.20),'rubber',.004)
    flare(F,r,top,z0,.895,.075); flare(B,r,top,z0,.895,.075)
    both((.40,0,.50),(.09,4.2,.12),'dark',.01)
    return dict(R=.415,W=.285,rim=.225,style='alloy',track=1.60,F=F,B=B,hub=.415,com=.775,spare=((.0-.20,-2.50,1.02),'y'))

# ---- Jitsubishi: shared shapes of the family. Everything lies on the curved skin of the body, so nothing floats or sinks
M['ji_gold']=(.50,.33,.10,.36,.8,0,1); M['ji_gun']=(.13,.135,.145,.34,.8,0,1); M['ji_frog']=(.10,.42,.09,.30,0,0,.5); MI[:]=list(M)
def ji_lerp(t,z):
    if z<=t[0][0]: return t[0][1]
    for (a,p),(b,q) in zip(t,t[1:]):
        if z<=b: return p+(q-p)*(z-a)/(b-a)
    return t[-1][1]
def ji_c(t): return max(0.,min(1.,t))
def ji_arch(yc,r,top,z0,n=13): return [(yc+r*math.copysign(abs(math.cos(t))**.92,math.cos(t)),z0+(top-z0)*math.sin(t)**.92) for t in [math.pi*i/(n-1) for i in range(n)]]
def ji_shape(hw,ins,crease,rise,ft,rr,crown,scr):
    """bends the plain block: ins: how far each height sits in, crease: the shoulder line that climbs to the rear,
    ft and rr: (start y, end y, how far the corners sweep back, how much narrower), crown: how much the bonnet domes, scr: foot of the screen"""
    lo,mid,hi=crease
    def sh(x,y,z):
        u=min(1.,abs(x)/hw); f=ji_c((y-ft[0])/(ft[1]-ft[0])); b=ji_c((rr[0]-y)/(rr[0]-rr[1])); Z=z
        w=ji_c((z-lo)/(mid-lo)) if z<mid else ji_c((hi-z)/(hi-mid)); Z+=rise*w*(ji_c((ft[1]-y)/(ft[1]-rr[1]))-.45)*u
        Z-=crown*u**2.4*ji_c((y-scr)/.30)*ji_c((z-lo)/(hi-lo))
        return (x*(1-ji_lerp(ins,z)/hw)*(1-ft[3]*f**1.6-rr[3]*b**1.6),y-ft[2]*u**2.6*f+rr[2]*u**2.6*b,Z)
    return sh
def ji_hull(prof,x0,x1,bevel,sh,zs,ys,xs=(),mat='paint',seg=2):
    n=len(prof); bm=bmesh.new(); a=[bm.verts.new((x0,y,z)) for y,z in prof]; b=[bm.verts.new((x1,y,z)) for y,z in prof]; bm.faces.new(a); bm.faces.new(b[::-1])
    for i in range(n): j=(i+1)%n; bm.faces.new((a[i],a[j],b[j],b[i]))
    for ax,vals in ((2,zs),(1,ys),(0,xs)):
        for q in vals:
            co=[0,0,0]; no=[0,0,0]; co[ax]=q; no[ax]=1; bmesh.ops.bisect_plane(bm,geom=bm.verts[:]+bm.edges[:]+bm.faces[:],plane_co=co,plane_no=no,dist=.004)
    bm.verts.index_update(); v=[sh(*p.co) for p in bm.verts]; f=[[q.index for q in g.verts] for g in bm.faces]; bm.free(); return add(v,f,mat,bevel,seg)
class ji_Body:
    """front, deck, tail: the outline from the front bumper over the bonnet to the tail; under: the rest, with the arches"""
    def __init__(s,front,deck,tail,under,hw,sh): s.pr=front+deck+tail+under; s.f=sorted((z,y) for y,z in front); s.d=sorted(deck); s.t=sorted((z,y) for y,z in tail); s.hw=hw; s.sh=sh
    def front(s,x,z): return Vector(s.sh(x,ji_lerp(s.f,z),z))
    def tail(s,x,z): return Vector(s.sh(x,ji_lerp(s.t,z),z))
    def deck(s,x,y): return Vector(s.sh(x,y,ji_lerp(s.d,y)))
    def side(s,k): return lambda y,z: Vector(s.sh(k*s.hw,y,z))
FY=Vector((0,1,0)); RY=Vector((0,-1,0)); UZ=Vector((0,0,1)); SX=lambda k:Vector((k,0,0))
def ji_n(fn,n0,a,b,e=.012):
    n=(fn(a+e,b)-fn(a-e,b)).cross(fn(a,b+e)-fn(a,b-e)); n.normalize(); return -n if n.dot(n0)<0 else n
def ji_on(fn,n0,q,t0,t1,mat,nu=1,nv=1,bevel=0,seg=1,back=False):
    """a sheet from t0 to t1 above a surface fn(a,b); q: its four corners in a and b"""
    v=[]; k=nu+1
    for t in(t1,t0):
        for j in range(nv+1):
            for i in range(k):
                u,w=i/nu,j/nv; a,b=[(q[0][c]*(1-u)+q[1][c]*u)*(1-w)+(q[3][c]*(1-u)+q[2][c]*u)*w for c in(0,1)]; v.append(fn(a,b)+ji_n(fn,n0,a,b)*t)
    m=k*(nv+1); f=[(j*k+i,j*k+i+1,(j+1)*k+i+1,(j+1)*k+i) for j in range(nv) for i in range(nu)]
    ring=[i for i in range(k)]+[j*k+nu for j in range(1,nv+1)]+[nv*k+i for i in range(nu-1,-1,-1)]+[j*k for j in range(nv-1,0,-1)]
    f+=[(a,b,b+m,a+m) for a,b in zip(ring,ring[1:]+ring[:1])]
    if back: f+=[(m+j*k+i,m+(j+1)*k+i,m+(j+1)*k+i+1,m+j*k+i+1) for j in range(nv) for i in range(nu)]      # seen from inside too
    return add(v,f,mat,bevel,seg)
def ji_r(a0,a1,b0,b1): return [(a0,b0),(a1,b0),(a1,b1),(a0,b1)]
def ji_disc(fn,n0,a,b,ra,rb,t0,t1,mat,n=14):
    v=[]
    for t in(t1,t0): v+=[fn(a+ra*math.cos(i*2*math.pi/n),b+rb*math.sin(i*2*math.pi/n))+ji_n(fn,n0,a,b)*t for i in range(n)]
    add(v,[tuple(range(n))]+[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)],mat)
def ji_frog(fn,n0,a,b,s=.055):
    """the maker's badge: a grinning frog, two round eyes on a wide mouth"""
    ji_disc(fn,n0,a,b,s*1.10,s*.62,-.004,.010,'chrome',18); ji_disc(fn,n0,a,b,s*.98,s*.51,.0,.0125,'ji_frog',18)
    for k in(-1,1): ji_disc(fn,n0,a+k*s*.55,b+s*.56,s*.36,s*.36,-.004,.014,'chrome',12); ji_disc(fn,n0,a+k*s*.55,b+s*.58,s*.17,s*.20,0,.017,'dark',8)
    p=[(-.82+1.64*i/6) for i in range(7)]; top=[(x,-.02-.30*(1-x*x/.67)) for x in p]; low=[(x,-.05-.42*(1-x*x/.67)) for x in p]; v=[]
    for t in(.0155,.0): v+=[fn(a+x*s,b+z*s)+ji_n(fn,n0,a,b)*t for x,z in top+low[::-1]]
    add(v,[(i,i+1,12-i,13-i) for i in range(6)]+[(i,(i+1)%14,14+(i+1)%14,14+i) for i in range(14)],'dark')
def ji_text(txt,fn,n0,a,b,width,mat='chrome',t=.007,tall=1.,flip=1):
    """raised letters laid on a surface, about 300 triangles"""
    cu=bpy.data.curves.new('t','FONT'); cu.body=txt; cu.resolution_u=2; cu.extrude=.5; cu.space_character=1.12; cu.offset=.012; o=bpy.data.objects.new('t',cu); bpy.context.scene.collection.objects.link(o); bpy.context.view_layer.update(); me=o.to_mesh()
    P=[p.co.copy() for p in me.vertices]; x0=min(p.x for p in P); x1=max(p.x for p in P); y0=min(p.y for p in P); y1=max(p.y for p in P); k=width/(x1-x0)
    v=[]
    for p in P: aa=a+flip*(p.x-(x0+x1)/2)*k; bb=b+(p.y-(y0+y1)/2)*k*tall; v.append(fn(aa,bb)+ji_n(fn,n0,a,b)*(t if p.z>0 else -.002))
    f=[tuple(q.vertices) for q in me.polygons if not all(P[i].z<0 for i in q.vertices)]; o.to_mesh_clear(); bpy.data.objects.remove(o,do_unlink=True); bpy.data.curves.remove(cu)
    add(v,f,mat,smooth=False)
def ji_flare(B_,yc,r,top,z0,out,w,mat):
    """a round arch that swells out of the side and dies away into it"""
    A=ji_arch(yc,r,top,z0,15); rows=((0,-.05),(0,.90),(.05,1.),(.30,.97),(.58,.66),(.82,.24),(1.,-.05)); n=len(A); m=len(rows)
    for k in(1,-1):
        v=[]
        for i,(y,z) in enumerate(A):
            t=math.pi*i/(n-1)
            for j,(q,o) in enumerate(rows): Y=y+w*q*math.cos(t); Z=z+w*q*math.sin(t); p=B_.side(k)(Y,Z); v.append((p.x+k*(out*o if j else -.07),p.y,p.z))
        add(v,[(i*m+j,i*m+j+1,(i+1)*m+j+1,(i+1)*m+j) for i in range(n-1) for j in range(m-1)]+[tuple(range(m)),tuple((n-1)*m+j for j in range(m-1,-1,-1))],mat,ang=62)
def ji_house(bz,tz,f0,f1,b0,b1,w0,w1,side,back,bow=.09,rb=.04,barrel=.014,a=.05,ft=.93,pil='paint',wip=(.12,.56)):
    """curved glass, rubber and pillars. side and back: (u0,u1,v0,v1[,mat]) or ([four corners][,mat]); u runs from the rear to the front"""
    W=lambda v:w0+(w1-w0)*v+barrel*4*v*(1-v)*(1 if 0<v<1 else 0)
    fr=lambda u,v:Vector(((2*u-1)*W(v),f0+(f1-f0)*v+bow*(1-(2*u-1)**2),bz+(tz-bz)*v)); bk=lambda u,v:Vector(((2*u-1)*W(v),b0+(b1-b0)*v-rb*(1-(2*u-1)**2),bz+(tz-bz)*v))
    sd=lambda k:(lambda u,v:Vector((k*W(v),(b0+(b1-b0)*v)*(1-u)+(f0+(f1-f0)*v)*u,bz+(tz-bz)*v)))
    LAY[0]='glass'
    for fn,n0,nu in((fr,FY,8),(bk,RY,6),(sd(1),SX(1),1),(sd(-1),SX(-1),1)):
        v=[fn(i/nu,j/4) for j in range(5) for i in range(nu+1)]; add(v,[(j*(nu+1)+i,j*(nu+1)+i+1,(j+1)*(nu+1)+i+1,(j+1)*(nu+1)+i) for j in range(4) for i in range(nu)],'glass',ang=60)
    LAY[0]='body'
    def strip(fn,n0,s,su,nu):
        q=ji_r(*s[:4]) if not isinstance(s[0],list) else s[0]; mat=s[-1] if isinstance(s[-1],str) else pil; tall=abs(q[3][1]-q[0][1])>.4; g=(4,1) if tall else (1,nu)
        ji_on(fn,n0,q,-.020,.020 if mat!='black' else .017,mat,g[1],g[0],.007,back=True)
        if mat=='black': return
        c=[sum(p[i] for p in q)/4 for i in(0,1)]; e=(.016/su,.030); ji_on(fn,n0,[(p[0]+math.copysign(e[0],p[0]-c[0]),p[1]+math.copysign(e[1] if not tall else 0,p[1]-c[1])) for p in q],-.014,.010,'black',g[1],g[0])
    for k in(1,-1):
        for s in side: strip(sd(k),SX(k),s,f0-b0,1)
    for s in back: strip(bk,RY,s,2*w0,6)
    for s in((0,a,0,1),(1-a,1,0,1),(0,1,ft,1.01)): strip(fr,FY,s,2*w0,8)
    ji_on(fr,FY,ji_r(0,1,-.04,.05),-.022,.016,'black',8,1,back=True)
    LAY[0]='fine'
    for x in wip: ji_on(fr,FY,[(x,.055),(x+.02,.055),(x+.34,.145),(x+.34,.125)],.012,.026,'black',4,1); p=fr(x+.01,.05); cyl(p,p+Vector((0,.03,.02)),.014,'black',6)
    LAY[0]='body'; return fr,bk,sd
def ji_roof(tz,f1,b1,w1,h,bow,rb,mat='paint',over=(.03,.03),e=.022,nx=10,ny=8,hb=None):
    """a roof that domes both ways, its front edge follows the screen"""
    v=[]; W=w1+e; hb=h if hb is None else hb
    U=[-1,-.965,-.86,-.64,-.33,0,.33,.64,.86,.965,1]; S=[0,.035,.13,.32,.52,.72,.88,.97,1]; nx=len(U)-1; ny=len(S)-1
    for t in S:
        for u in U:
            yf=f1+over[0]+bow*(1-u*u); yb=b1-over[1]-rb*(1-u*u); d=(1-abs(u)**5)**.7*min(1,(1-abs(2*t-1)**7)**.6); g=h+(hb-h)*t; v.append((u*W,yf+(yb-yf)*t,tz-.012+(g*(.42+.38*(1-u*u)+.20*(1-(2*t-1)**2))+.012)*d))
    k=nx+1; m=len(v); v+=[(x*.985,y,tz-.030) for x,y,z in v[:]]
    f=[(j*k+i,j*k+i+1,(j+1)*k+i+1,(j+1)*k+i) for j in range(ny) for i in range(nx)]; ring=[i for i in range(k)]+[j*k+nx for j in range(1,ny+1)]+[ny*k+i for i in range(nx-1,-1,-1)]+[j*k for j in range(ny-1,0,-1)]
    f+=[(a,b,b+m,a+m) for a,b in zip(ring,ring[1:]+ring[:1])]; used=set(ring); add(v,f,mat,ang=48)
    def top(x,y): t=ji_c((f1-y)/(f1-b1)); u=x/W; g=h+(hb-h)*t; return Vector((x,y,tz+g*(.42+.38*(1-u*u)+.20*(1-(2*t-1)**2))-.004))
    return top
def ji_bumper(prof,hw,bow,mat,bevel=.022,lift=0,xs=10,p=2.4):
    """a bumper that wraps round the corners; gives back its front as a surface"""
    d=1 if prof[0][0]<prof[1][0] else -1; g=lambda x:(min(1,abs(x)/hw))**p
    sh=lambda x,y,z:(x,y-d*bow*g(x),z+lift*g(x)*(1 if z<prof[1][1]+.03 else 0)); prism(prof,-hw,hw,mat,bevel,sh,2,xs=xs)
    q=sorted((z,y) for y,z in prof if d*(y-prof[0][0])>.01); return lambda x,z: Vector(sh(x,ji_lerp(q,z),z))
def ji_lamp(fn,q,n0=FY,rings=(.30,.68),r=.034,brow=True,frame='black'):
    """headlamp: dark housing, round lights in chrome cups, a bright brow along the top and clear glass over it all"""
    at=lambda u,v:tuple((q[0][c]*(1-u)+q[1][c]*u)*(1-v)+(q[3][c]*(1-u)+q[2][c]*u)*v for c in(0,1))
    for k in(1,-1):
        g=lambda a,b,k=k:fn(k*a,b); Q=lambda u0,u1,v0,v1:[at(u0,v0),at(u1,v0),at(u1,v1),at(u0,v1)]
        ji_on(g,n0,Q(-.05,1.04,-.10,1.12),-.02,.006,frame,5,1); ji_on(g,n0,Q(0,1,0,1),0,.009,'dark',5,1)
        for u in rings: a,b=at(u,.42); ji_disc(g,n0,a,b,r*1.18,r*1.18,.004,.022,'chrome',14); ji_disc(g,n0,a,b,r*.92,r*.92,.01,.0245,'lamp',12)
        if brow: ji_on(g,n0,Q(.02,.98,.83,.99),0,.030,'lamp',5,1)
        for s in(Q(-.05,1.04,1.0,1.12),Q(-.05,1.04,-.10,.0),Q(-.05,.0,-.10,1.12),Q(1.,1.05,-.10,1.12)): ji_on(g,n0,s,0,.036,frame,5 if abs(s[0][0]-s[1][0])>.1 else 1,1,.004)
        LAY[0]='glass'; ji_on(g,n0,Q(0,1,0,1),.030,.033,'glass',5,1); LAY[0]='body'
def ji_mouth(fn,q,bars=3,net=True,frame=None):
    """the big lower intake: dark opening, frame and fine bars"""
    ji_on(fn,FY,q,-.01,.004,'dark',8,1); at=lambda u,v:tuple((q[0][c]*(1-u)+q[1][c]*u)*(1-v)+(q[3][c]*(1-u)+q[2][c]*u)*v for c in(0,1)); Q=lambda u0,u1,v0,v1:[at(u0,v0),at(u1,v0),at(u1,v1),at(u0,v1)]
    LAY[0]='fine'
    for i in range(bars): v=(i+.5)/bars; ji_on(fn,FY,Q(.01,.99,v-.045,v+.045),0,.014,'black',8,1)
    if net: [ji_on(fn,FY,Q(u-.004,u+.004,0,1),0,.011,'black') for u in np.linspace(.08,.92,11)]
    LAY[0]='body'
    if frame:
        for s in(Q(-.02,1.02,-.09,.02),Q(-.02,1.02,.98,1.09)): ji_on(fn,FY,s,-.01,.020,frame,8,1,.005)
        for s in(Q(-.02,.01,-.09,1.09),Q(.99,1.02,-.09,1.09)): ji_on(fn,FY,s,-.01,.020,frame,1,1,.005)
def ji_slot(b,a,z0,z1,mat='silver',lift=0):
    """the thin slot between the lamps"""
    ji_on(b.front,FY,ji_r(-a,a,z0,z1),-.01,.006,'dark',8,1)
    for z in(z0-.004,z1-.006): ji_on(b.front,FY,ji_r(-a,a,z,z+.012),-.01,.022,mat,8,1,.003)
    LAY[0]='fine'; [ji_on(b.front,FY,ji_r(x-.006,x+.006,z0,z1),0,.013,'black') for x in np.linspace(-a*.94,a*.94,16)]; LAY[0]='body'
def ji_gap(fn,n0,p): 
    """panel gaps: thin dark lines through the given points"""
    for (a,b),(c,d) in zip(p,p[1:]):
        L=math.hypot(c-a,d-b); x,y=-(d-b)/L*.0042,(c-a)/L*.0042; ji_on(fn,n0,[(a-x,b-y),(c-x,d-y),(c+x,d+y),(a+x,b+y)],-.004,.0045,'dark',max(1,int(L/.075)),1)
def ji_door(b,y0,y1,z0,z1,hinge=.05,h=None,mat='paint',cap=None):
    """gaps round a door and its handle in a shallow cup"""
    for k in(1,-1):
        S=b.side(k); ji_gap(S,SX(k),[(y0,z1),(y0,(z0+z1)/2),(y0-hinge*.3,z0+.04),(y0-hinge,z0),(y1+.04,z0),(y1,z0+.05),(y1,(z0+z1)/2),(y1,z1)])
        if h: ji_on(S,SX(k),ji_r(y1+.05,y1+.23,h-.030,h+.030),-.004,.003,'dark',2,1); ji_on(S,SX(k),ji_r(y1+.045,y1+.235,h-.002,h+.024),.008,.030,mat,2,1,.006)
def ji_mirror(x,y,z,root,s=(.17,.10,.15),cap='paint'):
    for k in(1,-1):
        box((k*x,y,z),s,cap,.040,(0,0,-k*.12),seg=3,taper=(.92,.85)); box((k*x,y-s[1]/2+.004,z-.002),(s[0]-.030,.016,s[2]-.030),'black',.006,(0,0,-k*.12),seg=1); box((k*x,y-s[1]/2-.006,z-.002),(s[0]-.050,.006,s[2]-.050),'glass',.002,(0,0,-k*.12),seg=1)
        box((k*(x-s[0]*.62),y+.012,z-s[2]*.36),(s[0]*.9,.055,.030),'black',.010,(0,k*.35,0),seg=1)
def ji_spokes(n,W,mat,r0,r1,a0,a1,x0,x1,th=.10,sw=0,ph=0,bev=0):
    """n spokes: half widths a0 at the hub and a1 at the edge in metres, faces at x0 and x1 (parts of the width), sw: how far they swirl"""
    for i in range(n):
        t=2*math.pi*(i+ph)/n; v=[]
        for d in(th,0):
            for r,a,x,s in((r0,a0,x0,0),((r0+r1)*.55,(a0*.45+a1*.55),x0+(x1-x0)*.75,sw*.4),(r1,a1,x1,sw)):
                for e in(-1,1): q=t+s+e*a/r; v.append(((x-d)*W,r*math.cos(q),r*math.sin(q)))
        add(v,[(6,7,9,8),(8,9,11,10),(0,1,7,6),(4,5,11,10),(0,2,8,6),(2,4,10,8),(1,3,9,7),(3,5,11,9)],mat,bev,1,ang=35)
JI_RIMM=dict(ji_claw='ji_gun',ji_daisy='rimw',ji_rally='ji_gold',ji_swirl='rim')
def ji_rim(style,W,rim):
    r=rim-.012
    if style=='ji_claw':      # pickup: six split claws and a bolted ring
        ji_spokes(12,W,'ji_gun',.055,r,.016,.020,.26,.36,.14,0,.18); ji_spokes(6,W,'ji_gun',.05,rim*.62,.030,.040,.24,.25,.12)
        cyl((.37*W,0,0),(.42*W,0,0),rim+.004,'ji_gun',28,rim-.004,cap=False)
        for i in range(9): t=2*math.pi*(i+.5)/9; c,s=(rim-.002)*math.cos(t),(rim-.002)*math.sin(t); cyl((.40*W,c,s),(.455*W,c,s),.009,'chrome',6)
    elif style=='ji_daisy':   # mini: eight round petals of pressed steel
        cyl((-.02*W,0,0),(.02*W,0,0),rim*.93,'dark',24); ji_spokes(8,W,'rimw',.05,r,.020,.040,.30,.24,.16,0,0,.006); cyl((.12*W,0,0),(.30*W,0,0),rim*.52,'rimw',20,rim*.40)
    elif style=='ji_rally':   # short: ten straight spokes in gold
        ji_spokes(10,W,'ji_gold',.045,r,.013,.019,.27,.37,.13,0,0)
    else:                     # comfy: a fan of swept blades
        ji_spokes(9,W,'silver',.045,r,.016,.034,.25,.38,.10,.42); ji_spokes(9,W,'ji_gun',.045,r,.012,.022,.17,.30,.08,.42,.5)

def pickup():
    """double-cab pickup: tall on black flares, lamp hoop over an open bed"""
    z0=.62; F=1.34; B=-1.76; top=1.02; r=.565; hw=.88; cabB=-.78
    sh=ji_shape(hw,[(.52,.050),(.64,.016),(.78,.0),(.94,.006),(1.03,.017),(1.065,.0),(1.14,.008),(1.215,.026)],(1.00,1.065,1.215),.060,(1.78,2.20,.17,.05),(-2.5,-2.82,.03,.01),.040,.75)
    b=ji_Body([(2.13,.64),(2.19,.80),(2.185,.97),(2.13,1.075),(2.05,1.125)],[(1.85,1.165),(1.35,1.205),(.72,1.222),(cabB,1.215)],[(cabB,.52)],[(F-r-.06,.52)]+ji_arch(F,r,top,z0)[::-1],hw,sh)
    zs=(.78,.86,.94,1.03,1.065,1.14); xs=[-.80,-.62,-.36,0,.36,.62,.80]
    o=ji_hull(b.pr,-hw,hw,.030,sh,zs,(-.45,-.06,.32,.66,1.05,1.55,1.78,1.92),xs); tub(o,.775,.68,cabB+.05,.66); box((0,1.38,.74),(1.32,1.22,.42),'dark',.02)
    D=b.deck; ji_on(D,UZ,[(-.40,1.92),(.40,1.92),(.55,.80),(-.55,.80)],-.02,.020,'paint',6,5,.012,2); [ji_on(D,UZ,ji_r(k*.27-.10,k*.27+.10,1.10,1.36),.010,.034,'black',2,2,.010) for k in(1,-1)]
    LAY[0]='fine'; [ji_gap(D,UZ,[(k*.80,.76),(k*.795,1.4),(k*.76,1.98)]) for k in(1,-1)]
    ji_door(b,.655,-.045,.66,1.205,.05,1.115,'black'); ji_door(b,-.055,-.735,.66,1.205,-.02,1.115,'black'); LAY[0]='body'
    # bed: the same skin, carried on behind the cab
    bf,bb=-.83,-2.82; bt=1.185
    wall=[(bf,bt),(bb+.02,bt),(bb,bt-.03),(bb,.72),(bb+.08,z0)]+ji_arch(B,r,top,z0)[::-1]+[(B+r+.05,.55),(bf,.55)]
    for s in(1,-1): ji_hull(wall,s*(hw-.07),s*hw,.014,sh,zs[:-1],(-1.1,-2.4,-2.6)); ji_hull([(bf,bt-.004),(bb+.01,bt-.004),(bb+.01,bt+.018),(bf,bt+.018)],s*(hw-.105),s*(hw-.002),.008,sh,(),(),(),'black',1)
    box((0,(bf+bb)/2,.74),(1.64,bf-bb,.05),'black',.004); box((0,bf-.02,.95),(1.64,.05,.46),'paint',.01); 
    for x in np.linspace(-.7,.7,9): box((x,(bf+bb)/2,.772),(.05,bf-bb-.1,.014),'dark',.003,seg=1)
    both((.66,B,.89),(.24,.86,.26),'black',.03)
    # tailgate with the maker's name pressed across it
    G=lambda x,z:Vector((x,bb-.012-.022*math.sin(math.pi*ji_c((z-.72)/.46))-.010*(1-(x/.70)**2),z))
    ji_on(G,RY,ji_r(-.695,.695,.715,1.185),-.075,0,'paint',8,5,.012,2); ji_on(G,RY,ji_r(-.56,.56,.865,1.020),-.01,.005,'black',8,3); ji_text('JITSUBISHI',G,RY,0,.942,.92,'white',.014,1.05); box((0,bb-.045,1.115),(.24,.030,.055),'black',.010); ji_frog(G,RY,-.60,1.10,.045)
    for k in(1,-1):
        T=lambda x,z,k=k:Vector((k*x,bb-.004-.02*(1-((x-.70)/.16)**2*.9),z)); ji_on(T,RY,ji_r(.712,.852,.75,1.165),-.05,.004,'black',2,1,.010); ji_on(T,RY,ji_r(.728,.838,1.01,1.145),0,.018,'tail',2,1,.006); ji_on(T,RY,ji_r(.728,.838,.905,.995),0,.016,'amber',2,1,.006); ji_on(T,RY,ji_r(.728,.838,.80,.89),0,.016,'rev',2,1,.006)
    # cab
    bz,tz=1.205,1.755; f0,f1=.70,.12; b0,b1=cabB+.01,cabB+.10; w0,w1=.835,.715
    ji_house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.03,.07),(0,1,.92,1.01),([(0,0),(.075,0),(.12,1),(0,1)],),(.44,.49,.05,.95,'black'),(.945,1.0,0,1)],[(0,.08,0,1),(.92,1,0,1),(0,1,.88,1.01),(0,1,-.02,.14)],.10,.02)
    inside('pickup',.775,f0,b0,.66,1.20,w1,tz,f1,b1,'vinyl',[(.06,2),(-.42,'bench')],[(.58,-.04),(-.10,-.68)],dx=.35)
    ji_roof(tz,f1,b1,w1,.072,.09,.01,over=(.035,.03)); ji_mirror(.975,.56,1.30,.86,(.18,.10,.17),'black')
    # face
    ji_slot(b,.33,1.015,1.060,'silver'); ji_lamp(b.front,[(.385,.945),(.80,1.005),(.83,1.095),(.385,1.062)],r=.036); ji_frog(b.front,FY,0,1.115,.052)
    N=ji_bumper([(2.02,.52),(2.29,.55),(2.355,.64),(2.350,.80),(2.27,.93),(2.02,.945)],.90,.25,'black',.026,.07)
    ji_mouth(N,[(-.40,.605),(.40,.605),(.54,.865),(-.54,.865)],4,True,'ji_gun')
    for k in(1,-1): g=lambda a,c,k=k:N(k*a,c); ji_on(g,FY,[(.64,.70),(.80,.73),(.80,.83),(.64,.83)],-.01,.006,'dark',2,1); ji_disc(g,FY,.715,.775,.040,.040,0,.024,'lamp',12); ji_disc(g,FY,.715,.775,.048,.048,0,.016,'chrome',12); ji_on(g,FY,[(.52,.565),(.66,.60),(.70,.655),(.56,.62)],-.01,.018,'silver',2,1,.004)
    prism([(2.12,.42),(2.30,.52),(2.12,.56),(1.80,.44)],-.50,.50,'silver',.01); LAY[0]='fine'; hook(.44,2.32,.53); LAY[0]='body'
    ji_bumper([(bb+.06,.53),(bb-.10,.54),(bb-.125,.60),(bb-.10,.665),(bb+.06,.68)],.86,.05,'black',.018); box((0,bb-.118,.605),(.34,.012,.09),'steel',.004,seg=1); LAY[0]='fine'; hook(.44,bb-.10,.54,'red',-1); LAY[0]='body'
    # snorkel, on the skin of the wing
    tube([(-.875,1.00,1.13),(-.905,.86,1.17),(-.885,.66,1.27),(-.755,.10,1.80)],.034,'black',9); box((-.75,.09,1.885),(.10,.13,.15),'black',.03); box((-.873,1.02,1.12),(.05,.22,.10),'black',.02)
    # hoop with lamps, spare, cans and a tool box in the bed
    for y in(-1.0,-1.16): tube([(-.70,y,.80),(-.70,y+.02,1.50),(-.54,y+.03,1.70),(.54,y+.03,1.70),(.70,y+.02,1.50),(.70,y,.80)],.030,'black',7)
    for s in(1,-1): tube([(s*.70,-1.14,1.52),(s*.70,-1.95,1.19)],.026,'black',7); ball((s*.70,-1.95,1.19),.034,'black',8)
    for x in(-.42,-.14,.14,.42): cyl((x,-1.02,1.80),(x,-.95,1.80),.070,'black',16,.086); cyl((x,-.95,1.80),(x,-.942,1.80),.076,'bar',16,.066)
    box((-.52,-1.42,.98),(.18,.36,.44),'can',.03); box((-.31,-1.42,.98),(.18,.36,.44),'red',.03); box((.42,-2.45,.93),(.62,.42,.30),'steel',.02); box((-.42,-2.42,.87),(.55,.5,.18),'tarp',.05)
    for k in(1,-1): tube([(k*.88,.66,.56),(k*.95,.50,.47),(k*.95,-.66,.47),(k*.88,-.82,.56)],.034,'black',7)
    both((.77,B-.62,.52),(.25,.018,.27),'rubber',.004); both((.77,F-.63,.50),(.22,.018,.20),'rubber',.004)
    ji_flare(b,F,r,top,z0,.105,.120,'black'); ji_flare(b,B,r,top,z0,.105,.120,'black')
    both((.42,-.3,.55),(.09,4.7,.12),'dark',.01); under(F,B,.62,-1,(-.72,-2.72),.42)
    return dict(R=.43,W=.275,rim=.215,style='ji_claw',track=1.58,F=F,B=B,hub=.43,com=.78,spare=((.30,-1.62,1.02),'t'))

def mini():
    """tiny and tall, two big round eyes, cream roof and petal wheels, a frog on the spare wheel"""
    z0=.54; F=1.06; B=-1.19; top=.88; r=.460; hw=.745
    sh=ji_shape(hw,[(.44,.045),(.55,.014),(.68,.0),(.82,.005),(.885,.017),(.920,.0),(1.0,.009),(1.07,.026)],(.86,.920,1.07),.045,(1.44,1.60,.085,.05),(-1.52,-1.70,.05,.03),.045,.50)
    b=ji_Body([(1.53,.56),(1.59,.70),(1.592,.86),(1.55,.965),(1.47,1.02)],[(1.28,1.052),(.95,1.070),(.52,1.080),(-1.62,1.065)],[(-1.68,1.025),(-1.70,.90),(-1.685,.62),(-1.65,z0)],ji_arch(B,r,top,z0)[::-1]+[(B+r+.05,.44),(F-r-.05,.44)]+ji_arch(F,r,top,z0)[::-1],hw,sh)
    o=ji_hull(b.pr,-hw,hw,.028,sh,(.68,.78,.885,.920,1.0),(-1.5,-1.35,-.50,0,.50,.75,1.1,1.36,1.45),(-.70,-.54,-.32,0,.32,.54,.70)); tub(o,.645,.48,-1.60,.56,B+r+.05,top+.05); box((0,1.00,.62),(1.08,.90,.36),'dark',.02); box((0,B+.02,.62),(1.08,.92,.36),'dark',.02)
    D=b.deck; ji_on(D,UZ,[(-.30,1.38),(.30,1.38),(.42,.62),(-.42,.62)],-.02,.018,'paint',5,4,.010,2); ji_on(D,UZ,ji_r(-.13,.13,.70,.78),.010,.026,'black',3,1,.006)
    LAY[0]='fine'; [ji_gap(D,UZ,[(k*.655,.56),(k*.65,1.0),(k*.62,1.44)]) for k in(1,-1)]; ji_door(b,.47,-.48,.57,1.06,.05,.970,'black'); LAY[0]='body'
    bz,tz=1.060,1.600; f0,f1=.50,.27; b0,b1=-1.62,-1.555; w0,w1=.700,.650
    ji_house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.03,.07),(0,1,.92,1.01),(0,.095,0,1),(.46,.53,0,1),(.935,1.0,0,1)],[(0,.09,0,1),(.91,1,0,1),(0,1,.89,1.01),(0,1,-.02,.13)],.070,.035,.016,.055,wip=(.14,.55))
    inside('mini',.645,f0,b0,.56,1.055,w1-.01,tz,f1,b1,'canvas2',[(-.18,2)],[(.42,-.46)],dx=.30,rear=(-.62,b0+.08,top+.05))
    T=ji_roof(tz,f1,b1,w1,.085,.066,.035,'white',(.03,.03),.026)
    for y in(-.18,-1.12): tube([(-.60,y,tz+.035),(-.58,y,tz+.125),(.58,y,tz+.125),(.60,y,tz+.035)],.015,'black',7)
    # face: big round eyes under a bright brow
    ji_slot(b,.215,.905,.945,'silver'); ji_lamp(b.front,[(.265,.770),(.600,.800),(.640,.950),(.265,.915)],rings=(.42,),r=.056); ji_frog(b.front,FY,0,1.000,.046)
    for k in(1,-1): g=lambda y,z,k=k:b.side(k)(y,z); ji_on(g,SX(k),ji_r(1.50,1.565,.80,.86),0,.012,'amber',1,1,.003)
    N=ji_bumper([(1.48,.47),(1.63,.49),(1.690,.56),(1.690,.67),(1.63,.745),(1.48,.755)],.765,.15,'black',.022,.05); ji_mouth(N,[(-.30,.535),(.30,.535),(.40,.690),(-.40,.690)],3,True,'ji_gun')
    for k in(1,-1): g=lambda a,c,k=k:N(k*a,c); ji_disc(g,FY,.545,.620,.046,.046,0,.012,'chrome',12); ji_disc(g,FY,.545,.620,.038,.038,0,.020,'lamp',12)
    prism([(1.52,.40),(1.64,.47),(1.52,.50),(1.30,.41)],-.36,.36,'silver',.008); LAY[0]='fine'; hook(.34,1.66,.47); LAY[0]='body'
    # tail: letters on the bumper, the spare wears a cover
    R_=ji_bumper([(-1.62,.50),(-1.765,.51),(-1.790,.56),(-1.780,.68),(-1.62,.70)],.755,.06,'black',.020); ji_text('JITSUBISHI',R_,RY,0,.612,.66,'white',.007,1.0)
    for k in(1,-1): g=lambda x,z,k=k:b.tail(k*x,z); ji_on(g,RY,ji_r(.535,.675,.735,1.005),-.01,.012,'black',2,2,.008); ji_disc(g,RY,.605,.945,.050,.050,.0,.026,'tail',14); ji_disc(g,RY,.605,.845,.038,.038,.0,.024,'amber',12); ji_disc(g,RY,.605,.770,.028,.028,.0,.022,'rev',10)
    c=(.0,.985); q=lambda x,z:Vector((x,-1.862,z)); cyl((0,-1.67,c[1]),(0,-1.72,c[1]),.10,'black',12); cyl((0,-1.70,c[1]),(0,-1.862,c[1]),.350,'black',30,.350,.02); ji_disc(q,RY,0,c[1],.318,.318,-.01,.007,'paint',30); ji_frog(q,RY,0,c[1]-.02,.175)
    LAY[0]='fine'; box((.45,-1.690,1.02),(.10,.03,.035),'black',.01,seg=1); hook(.36,-1.78,.50,'red',-1); LAY[0]='body'
    ji_mirror(.835,.42,1.150,.72,(.15,.09,.14),'white')
    for k in(1,-1): ji_on(b.side(k),SX(k),ji_r(-.62,.50,.565,.655),-.01,.022,'black',4,1,.008)
    both((.70,B-.50,.45),(.20,.016,.22),'rubber',.004)
    ji_flare(b,F,r,top,z0,.095,.095,'black'); ji_flare(b,B,r,top,z0,.095,.095,'black')
    both((.33,0,.46),(.08,3.0,.10),'dark',.01); under(F,B,.55,-1,(-.45,-1.80),.33)
    return dict(R=.37,W=.215,rim=.200,style='ji_daisy',track=1.42,F=F,B=B,hub=.37,com=.70,spare=None)

def short():
    """three-door with rally dreams: wide painted arches, bonnet scoop, dark roof, big wing, gold wheels and red mud flaps"""
    z0=.58; F=1.15; B=-1.27; top=.97; r=.495; hw=.835
    sh=ji_shape(hw,[(.48,.050),(.60,.018),(.74,.0),(.90,.007),(.985,.022),(1.030,.0),(1.11,.010),(1.185,.032)],(.96,1.030,1.185),.080,(1.66,1.975,.19,.06),(-1.55,-1.91,.12,.06),.050,.62)
    b=ji_Body([(1.90,.62),(1.965,.76),(1.965,.89),(1.915,.99),(1.83,1.045)],[(1.62,1.100),(1.20,1.155),(.62,1.190),(-1.78,1.180)],[(-1.88,1.125),(-1.915,.98),(-1.90,.72),(-1.84,z0)],ji_arch(B,r,top,z0)[::-1]+[(B+r+.05,.48),(F-r-.05,.48)]+ji_arch(F,r,top,z0)[::-1],hw,sh)
    o=ji_hull(b.pr,-hw,hw,.034,sh,(.74,.84,.94,.985,1.030,1.11),(-1.78,-1.66,-.62,-.05,.58,.95,1.40,1.68,1.80),(-.78,-.62,-.36,0,.36,.62,.78)); tub(o,.735,.58,-1.74,.62,B+r+.05,top+.05); box((0,1.26,.70),(1.20,1.10,.40),'dark',.02); box((0,B,.70),(1.20,1.00,.40),'dark',.02)
    ji_flare(b,F,r,top,z0,.105,.150,'paint'); ji_flare(b,B,r,top,z0,.105,.150,'paint')
    for y in(F,B):          # dark edge inside the painted arch
        ji_flare(b,y,r-.004,top-.004,z0,.110,.022,'black')
    # bonnet: raised middle, a proper scoop and two vents
    D=b.deck; ji_on(D,UZ,[(-.34,1.74),(.34,1.74),(.50,.72),(-.50,.72)],-.02,.018,'paint',6,5,.012,2)
    prism([(1.33,1.155),(1.35,1.212),(1.30,1.228),(1.10,1.232),(.86,1.205),(.86,1.17)],-.20,.20,'paint',.020,lambda x,y,z:(x*(1+.10*(y-.86)/.5),y,z-.02*(x/.2)**2),3,xs=4); box((0,1.349,1.186),(.33,.010,.034),'dark',.003,seg=1)
    [ji_on(D,UZ,[(k*.29,1.30),(k*.41,1.26),(k*.41,1.06),(k*.29,1.10)],.010,.025,'black',1,1,.004) for k in(1,-1)]
    LAY[0]='fine'; [ji_gap(D,UZ,[(k*.755,.66),(k*.74,1.2),(k*.70,1.74)]) for k in(1,-1)]; ji_door(b,.56,-.61,.62,1.175,.05,1.075,'black'); LAY[0]='body'
    # side: rising stripes and a black sill
    for k in(1,-1):
        S=b.side(k); ji_on(S,SX(k),[(-.70,.50),(.60,.50),(.60,.600),(-.70,.600)],-.02,.028,'black',5,1,.010); LAY[0]='fine'
        for c,m in((0,'white'),(.052,'black'),(.104,'red')): ji_on(S,SX(k),[(-.58+c*1.2,.665),(-.40+c*1.2,.665),(-.02+c*1.2,.935),(-.20+c*1.2,.935)],-.002,.0030,m,2,4) if c==0 else ji_on(S,SX(k),[(-.40+(c-.045)*1.9,.665),(-.40+c*1.9,.665),(-.02+c*1.9,.935),(-.02+(c-.045)*1.9,.935)],-.002,.0030,m,1,4)
        LAY[0]='body'
    bz,tz=1.172,1.755; f0,f1=.60,.03; b0,b1=-1.755,-1.60; w0,w1=.780,.680
    ji_house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.03,.07),(0,1,.92,1.01),([(0,0),(.085,0),(.150,1),(0,1)],),([(.06,.05),(.36,.05),(.12,.34),(.06,.34)],),(.44,.52,0,1,'black'),(.94,1.0,0,1)],[(0,.10,0,1),(.90,1,0,1),(0,1,.88,1.01),(0,1,-.02,.14)],.10,.085,.016,.055)
    inside('short',.735,f0,b0,.62,1.17,w1-.01,tz,f1,b1,'leather',[(-.16,2),(-.55,'bench')],[(.50,-.56)],dx=.34,rear=(-.86,b0+.08,top+.05))
    ji_roof(tz,f1,b1,w1,.080,.095,.080,'black',(.035,.03),.024)
    # wing on two feet
    W_=lambda x,y,z:(x,y+.10*(abs(x)/.70)**2.2,z-.030*(abs(x)/.70)**2.2); prism([(b1+.02,tz+.082),(b1-.02,tz+.100),(b1-.20,tz+.112),(b1-.24,tz+.100),(b1-.18,tz+.080)],-.66,.66,'paint',.010,W_,2,xs=8); both((.42,b1-.03,tz+.055),(.035,.15,.08),'black',.010,(.15,0,0),seg=1); box((0,b1-.242,tz+.100),(.34,.012,.014),'tail',.003,seg=1)
    # face
    ji_slot(b,.300,.925,.965,'red'); ji_lamp(b.front,[(.350,.845),(.735,.905),(.770,1.000),(.350,.965)],r=.034); ji_frog(b.front,FY,0,1.018,.050)
    N=ji_bumper([(1.80,.47),(2.03,.49),(2.090,.56),(2.085,.72),(2.00,.835),(1.80,.85)],.865,.27,'paint',.026,.06); ji_mouth(N,[(-.40,.535),(.40,.535),(.52,.765),(-.52,.765)],3,True,'black')
    for k in(1,-1):
        g=lambda a,c,k=k:N(k*a,c); ji_on(g,FY,[(.60,.585),(.77,.63),(.77,.745),(.60,.735)],-.01,.010,'black',2,1,.004); ji_disc(g,FY,.675,.670,.040,.040,.004,.018,'chrome',12); ji_disc(g,FY,.675,.670,.032,.032,.004,.024,'lamp',12)
        cyl((k*.215,2.075,.800),(k*.215,2.135,.800),.070,'black',18,.092); cyl((k*.215,2.135,.800),(k*.215,2.143,.800),.084,'bar',18,.072); box((k*.215,2.07,.745),(.03,.05,.08),'steel',.004,seg=1)
    prism([(1.84,.40),(2.04,.47),(1.86,.51),(1.60,.42)],-.46,.46,'silver',.01); LAY[0]='fine'; hook(.44,2.04,.47); LAY[0]='body'
    # tail: name across the door, swept lamps that point up and out
    G=b.tail; ji_on(G,RY,ji_r(-.62,.62,.845,.965),-.01,.010,'black',8,3); ji_text('JITSUBISHI',G,RY,0,.905,.98,'white',.016,1.0); ji_frog(G,RY,0,1.055,.046)
    for k in(1,-1):
        g=lambda x,z,k=k:b.tail(k*x,z); ji_on(g,RY,[(.645,.790),(.790,.830),(.800,1.085),(.560,1.010)],-.02,.010,'black',3,3,.006); ji_on(g,RY,[(.665,.955),(.785,.980),(.785,1.060),(.590,1.000)],0,.028,'tail',3,1,.005); ji_on(g,RY,[(.672,.885),(.785,.905),(.785,.960),(.670,.935)],0,.026,'amber',2,1,.004); ji_on(g,RY,[(.672,.820),(.785,.850),(.785,.890),(.672,.868)],0,.026,'rev',2,1,.004)
    R_=ji_bumper([(-1.80,.52),(-1.985,.53),(-2.010,.59),(-1.995,.71),(-1.80,.76)],.855,.16,'paint',.026); ji_on(R_,RY,ji_r(-.58,.58,.555,.660),-.01,.016,'black',8,4); box((0,-2.022,.608),(.32,.010,.085),'steel',.004,seg=1); [cyl((.50+d,-1.80,.515),(.50+d,-2.030,.515),.040,'chrome',14,.044) for d in(-.05,.05)]
    LAY[0]='fine'; ji_gap(G,RY,[(-.60,1.10),(-.62,.99),(-.63,.78)]); ji_gap(G,RY,[(.60,1.10),(.62,.99),(.63,.78)]); hook(.36,-1.99,.50,'red',-1)
    for s in(-1,1): box((s*.80,B-r-.05,.46),(.26,.016,.24),'red',.004,seg=1); box((s*.80,F-r-.03,.47),(.24,.016,.18),'red',.004,seg=1)
    LAY[0]='body'; ji_mirror(.925,.50,1.265,.80,(.17,.10,.13),'black'); ji_on(b.side(-1),SX(-1),ji_r(-1.60,-1.47,1.060,1.155),-.002,.004,'dark',1,1)
    both((.36,0,.50),(.08,3.5,.11),'dark',.01); under(F,B,.58,-1,(.50,-1.90),.36)
    return dict(R=.40,W=.285,rim=.225,style='ji_rally',track=1.52,F=F,B=B,hub=.40,com=.74,spare=None)

def wagon():
    """tall slab-sided work wagon: round lamps, white roof with a gutter, flat roof platform, steel wheels"""
    z0=.62; F=1.30; B=-1.43; top=1.04; r=.53; hw=.835
    low=[(2.02,.74),(2.05,1.10),(2.00,1.165),(1.86,1.195),(.76,1.245),(-2.18,1.225),(-2.24,1.17),(-2.24,.74),(-2.20,z0)]+arch(B,r,top,z0)[::-1]+[(B+r+.06,.52),(F-r-.06,.52)]+arch(F,r,top,z0)[::-1]+[(1.98,z0)]
    sh=lambda x,y,z:(x*(1-.035*max(0,(.80-z)/.3)-.03*max(0,(z-1.08)/.15)-.035*max(0,(y-1.6)/.45)),y,z)
    o=hull(low,hw,.022,sh,(.80,.94,1.08),(-1.9,-.90,-.18,.25,.70,1.6,1.85)); tub(o,.735,.70,-2.16,.66,B+r+.05,top+.05); box((0,1.40,.74),(1.26,1.16,.42),'dark',.02); box((0,B-.02,.74),(1.26,1.16,.42),'dark',.02)
    flare(F,r,top,z0,hw-.012,.075,'black',.050); flare(B,r,top,z0,hw-.012,.075,'black',.050)
    # bonnet with a raised centre, catches and a rolled edge along the wings
    prism([(1.96,1.168),(1.84,1.215),(.80,1.275),(.77,1.235)],-.46,.46,'paint',.022); both((.60,1.35,1.216),(.030,1.10,.026),'paint',.012,(-.045,0,0))
    LAY[0]='fine'; both((.50,1.90,1.185),(.035,.10,.03),'steel',.008,seg=1); both((.24,1.10,1.262),(.16,.30,.012),'black',.004,(-.055,0,0),seg=1); [both((.24,1.0+i*.07,1.270-.004*i),(.13,.018,.010),'dark',0) for i in range(4)]
    gaps(.840,(.70,-.18,-.98),.68,1.19,[(.70,-.18),(-.18,-.90)]); handle(.840,-.04,1.11); handle(.840,-.82,1.11,'chrome'); handle(.840,-.04,1.11,'chrome')
    for y in(.62,-.26): [both((.846,y,z),(.022,.05,.05),'black',.006,seg=1) for z in(.80,1.08)]
    both((.840,-.05,.93),(.014,4.0,.022),'black',.004,seg=1); LAY[0]='body'
    both((.80,-.08,.50),(.20,1.36,.040),'black',.012); both((.72,-.08,.56),(.05,1.30,.10),'dark',.01)
    bz,tz=1.225,1.870; f0,f1=.76,.52; b0,b1=-2.20,-2.15; w0,w1=.810,.745
    house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.02,.06),(0,1,.93,1.02),(0,.045,0,1),(.26,.30,0,1),(.565,.605,0,1),(.83,.845,.06,.93,.014,'black'),(.955,1.0,0,1),(.045,.955,.06,.09,.012,'black')],[(0,.07,0,1),(.93,1,0,1),(0,1,.90,1.02),(0,1,-.02,.12),(.47,.53,0,1)],a=.05,wip=(.12,.40,.68))
    inside('wagon',.735,f0,b0,.66,1.225,w1,tz,f1,b1,'canvas2',[(.10,2),(-.60,'bench')],[(.64,-.14),(-.22,-.84)],dx=.34,rear=(-.90,b0+.08,top+.05))
    prism([(f1+.05,tz),(f1-.03,tz+.075),(-.8,tz+.105),(b1+.05,tz+.085),(b1-.04,tz+.01)],-w1-.010,w1+.010,'white',.035,lambda x,y,z:(x*(1-.10*max(0,(z-tz)/.10)),y,z)); both((w1+.018,(f1+b1)/2,tz+.004),(.030,f1-b1+.10,.022),'white',.007); box((0,f1+.045,tz+.004),(2*w1+.05,.05,.022),'white',.007)
    # roof platform with legs, a chest, two sand boards and work lamps
    Z=tz+.17
    for x in(.70,-.70): box((x,-.90,Z),(.035,2.45,.045),'black',.010,seg=1); [box((x*1.02,y,tz+.09),(.022,.05,.17),'black',.004,seg=1) for y in(.15,-.90,-1.95)]
    for y in np.linspace(.32,-2.12,9): box((0,y,Z+.008),(1.38,.055,.020),'black',.005,seg=1)
    LAY[0]='fine'; box((0,-1.62,Z+.13),(.98,.52,.22),'steel',.022); [box((x,-1.355,Z+.17),(.05,.02,.07),'black',.004,seg=1) for x in(-.32,.32)]; box((-.42,-.75,Z+.045),(.32,1.05,.035),'yellow',.010,seg=1); box((-.42,-.75,Z+.080),(.32,1.05,.030),'yellow',.010,seg=1); [box((-.42,-.75+q*.16,Z+.098),(.24,.06,.012),'dark',0) for q in range(-3,4)]; cyl((.36,-.30,Z+.115),(.36,-1.10,Z+.115),.095,'tarp',12); [cyl((.36,y,Z+.115),(.36,y+.03,Z+.115),.100,'black',12) for y in(-.45,-.92)]
    LAY[0]='body'
    for x in(-.50,-.17,.17,.50): cyl((x,.30,Z+.07),(x,.375,Z+.07),.062,'black',16,.075); cyl((x,.375,Z+.07),(x,.385,Z+.07),.064,'bar',16)
    # face: wide pressed panel, upright slots, big round lamps in bright rings
    box((0,2.045,.925),(1.56,.045,.315),'white',.028)
    box((0,2.066,.925),(.68,.02,.235),'dark',.012,seg=1); LAY[0]='fine'; [box((x,2.082,.925),(.030,.026,.225),'white',.008,seg=1) for x in np.linspace(-.29,.29,8)]; LAY[0]='body'
    for s in(-1,1):
        cyl((s*.555,2.055,.935),(s*.555,2.100,.935),.128,'chrome',28,.118); cyl((s*.555,2.092,.935),(s*.555,2.104,.935),.102,'lamp',24,.086); cyl((s*.555,2.104,.935),(s*.555,2.114,.935),.086,'lamp',24,.045)
        cyl((s*.735,2.03,1.02),(s*.735,2.095,1.02),.042,'amber',14,.036); cyl((s*.735,2.03,.90),(s*.735,2.085,.90),.034,'rev',12,.030)
        box((s*.76,1.62,1.235),(.055,.13,.045),'black',.010,seg=1); box((s*.76,1.69,1.235),(.046,.012,.034),'amber',.004,seg=1)
    # flat channel bumpers, winch between, hooks
    box((0,2.200,.655),(1.72,.10,.175),'black',.014); box((0,2.255,.655),(1.66,.02,.09),'dark',.004,seg=1); box((0,2.255,.660),(.50,.05,.13),'steel',.008); box((0,2.284,.660),(.26,.02,.050),'dark',.008,seg=1); both((.44,2.05,.62),(.08,.32,.12),'dark',.01,seg=1)
    tube([(-.60,2.23,.73),(-.60,2.26,1.12),(.60,2.26,1.12),(.60,2.23,.73)],.022,'black',9); both((.22,2.24,.92),(.030,.03,.38),'black',.008,seg=1)
    LAY[0]='fine'; hook(.62,2.24,.60); hook(.50,-2.35,.58,'red',-1); LAY[0]='body'
    for s in(-1,1): box((s*.60,-2.30,.655),(.50,.11,.15),'black',.014)
    box((0,-2.29,.60),(.72,.08,.07),'dark',.01,seg=1)
    # tail: two doors, small stacked round lamps, ladder on the left door
    for s in(-1,1):
        box((s*.755,-2.250,.93),(.12,.03,.34),'black',.012,seg=1); cyl((s*.755,-2.262,1.03),(s*.755,-2.285,1.03),.047,'tail',14,.040); cyl((s*.755,-2.262,.93),(s*.755,-2.285,.93),.042,'amber',14,.036); cyl((s*.755,-2.262,.835),(s*.755,-2.285,.835),.038,'rev',14,.032)
    LAY[0]='fine'; box((0,-2.242,.95),(.012,.012,.56),'dark',0); both((.675,-2.242,.95),(.010,.012,.56),'dark',0); box((-.08,-2.255,1.06),(.035,.03,.13),'black',.008,seg=1); box((-.30,-2.250,.77),(.32,.012,.11),'steel',.005,seg=1)
    tube([(-.62,-2.255,.80),(-.62,-2.31,.86),(-.62,-2.26,1.90),(-.62,-2.12,2.04)],.014,'black',6); tube([(-.32,-2.255,.80),(-.32,-2.31,.86),(-.32,-2.26,1.90),(-.32,-2.12,2.04)],.014,'black',6); [cyl((-.62,-2.31+.048*(z-.86),z),(-.32,-2.31+.048*(z-.86),z),.012,'black',6) for z in(.98,1.22,1.46,1.70)]
    for s in(-1,1): box((s*.76,B-r-.08,.52),(.20,.016,.24),'rubber',.004,seg=1); box((s*.76,F-r-.05,.52),(.20,.016,.20),'rubber',.004,seg=1)
    # snorkel up the right pillar
    LAY[0]='body'; tube([(.835,1.12,1.10),(.875,1.02,1.20),(.865,.80,1.28),(.790,.53,1.86),(.790,.51,2.00)],.034,'black',9); box((.79,.53,2.04),(.095,.13,.13),'black',.025); mirror(.955,.62,1.40,(.15,.07,.23)); box((-.836,-1.72,1.10),(.012,.15,.13),'dark',.004,seg=1)
    both((.38,-.05,.54),(.09,4.2,.12),'dark',.01); under(F,B,.62,-1,(-.60,-2.34),.38)
    return dict(R=.42,W=.235,rim=.215,style='holes',track=1.52,F=F,B=B,hub=.42,com=.80,spare=((.32,-2.375,1.00),'y'))

def heavy():
    """long work pickup with an extended cab, a wooden flat bed and a lamp rack"""
    z0=.74; F=1.62; B=-1.90; top=1.20; r=.62; hw=.925; cabB=-1.02
    low=[(2.48,.86),(2.53,1.18),(2.47,1.305),(2.24,1.355),(.97,1.415),(cabB,1.415),(cabB,.62),(F-r-.06,.62)]+rarch(F,r,top,z0)[::-1]+[(2.42,z0)]
    sh=lambda x,y,z:(x*(1-.045*max(0,(.92-z)/.3)-.030*max(0,(z-1.22)/.2)-.05*max(0,(y-1.9)/.6)),y,z)
    o=hull(low,hw,.032,sh,(.92,1.07,1.22),(-.80,-.40,-.12,.40,.90,1.9,2.2)); tub(o,.825,.92,cabB+.05,.76); box((0,1.70,.88),(1.42,1.40,.46),'dark',.02); lip(F,r,top,z0,hw-.012,.115,'black',.085,.50)
    prism([(2.36,1.318),(2.20,1.372),(1.05,1.452),(1.0,1.405)],-.60,.60,'paint',.03); box((0,1.62,1.440),(.52,.46,.055),'paint',.020,(-.069,0,0)); box((0,1.858,1.422),(.44,.012,.030),'dark',.004,seg=1)
    LAY[0]='fine'; gaps(.930,(.90,-.12,-.80),.80,1.38,[(.90,-.12)]); handle(.930,.06,1.28); both((.930,.35,1.06),(.014,2.0,.05),'black',.006,seg=1); both((.750,1.70,1.372),(.008,1.40,.012),'dark',0,(-.045,0,0)); LAY[0]='body'
    both((.90,-.04,.60),(.20,1.60,.045),'black',.014); both((.80,-.04,.68),(.05,1.50,.14),'dark',.01); LAY[0]='fine'; both((.92,.40,.626),(.13,.40,.010),'steel',.003,seg=1); both((.92,-.40,.626),(.13,.30,.010),'steel',.003,seg=1); LAY[0]='body'
    bz,tz=1.41,2.030; f0,f1=.95,.42; b0,b1=-1.00,-.93; w0,w1=.895,.775
    house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.02,.07),(0,1,.92,1.02),(0,.075,0,1),(.345,.42,0,1),(.95,1.0,0,1),(.075,.95,.07,.10,.012,'black')],[(0,.1,0,1),(.9,1,0,1),(0,1,.86,1.02),(0,1,-.02,.16)],ft=.93)
    inside('heavy',.825,f0,b0,.76,1.41,w1,tz,f1,b1,'leather2',[(.26,2),(-.52,'bench')],[(.82,-.08)],dx=.38)
    both((w1+.016,(f1+b1)/2,tz+.001),(.030,f1-b1+.05,.020),'paint',.006,seg=1); box((0,f1+.022,tz+.001),(2*w1+.04,.03,.020),'paint',.006,seg=1)
    prism([(f1+.02,tz),(f1-.08,tz+.060),(-.35,tz+.085),(b1+.05,tz+.060),(b1-.02,tz+.005)],-w1-.013,w1+.013,'paint',.032,lambda x,y,z:(x*(1-.11*max(0,(z-tz)/.09)),y,z)); box((0,f1+.045,tz-.010),(1.42,.17,.030),'black',.012,(.10,0,0))
    for x in(-.56,-.28,0,.28,.56): box((x,f1-.10,tz+.078),(.11,.07,.035),'black',.012,seg=1); box((x,f1-.062,tz+.078),(.085,.012,.022),'amber',.004,seg=1)
    # face: tall opening, three heavy bars, twin square lamps stacked at each corner
    box((0,2.525,1.075),(1.62,.06,.34),'black',.03,seg=1)
    for z in(.975,1.075,1.175): box((0,2.565,z),(.92,.035,.046),'chrome',.014)
    LAY[0]='fine'; [box((x,2.553,1.075),(.012,.02,.28),'dark',0) for x in np.linspace(-.42,.42,13)]; LAY[0]='body'
    for s in(-1,1):
        box((s*.635,2.535,1.075),(.27,.06,.310),'dark',.02,seg=1)
        for z in(1.148,1.002): box((s*.635,2.560,z),(.235,.030,.130),'chrome',.020,seg=1); box((s*.635,2.575,z),(.198,.022,.098),'lamp',.020)
        box((s*.835,2.48,1.075),(.075,.12,.30),'amber',.022)
    # steel front with bull bar and winch
    prism([(2.46,.60),(2.72,.66),(2.76,.86),(2.68,.93),(2.46,.93)],-1.0,1.0,'black',.022,lambda x,y,z:(x,y-.22*max(0,(abs(x)-.55)/.45),z+.09*max(0,(abs(x)-.55)/.45)*(1 if z<.7 else 0)),xs=8)
    box((0,2.758,.765),(.56,.035,.150),'steel',.008); box((0,2.780,.765),(.30,.03,.055),'dark',.010,seg=1); cyl((-.13,2.775,.765),(.13,2.775,.765),.024,'steel',8); both((.72,2.64,.775),(.17,.08,.11),'dark',.012,(0,0,-.30),seg=1); both((.725,2.685,.775),(.13,.02,.08),'lamp',.012,(0,0,-.30))
    tube([(-.66,2.66,.92),(-.58,2.70,1.34),(.58,2.70,1.34),(.66,2.66,.92)],.030,'black',10); tube([(-.62,2.70,1.12),(.62,2.70,1.12)],.022,'black',8); both((.24,2.70,1.02),(.05,.030,.62),'black',.010,seg=1); prism([(2.44,.50),(2.62,.60),(2.38,.64),(2.05,.54)],-.62,.62,'steel',.01)
    for x in(-.42,.42): cyl((x,2.71,1.42),(x,2.78,1.42),.070,'black',18,.085); cyl((x,2.78,1.42),(x,2.79,1.42),.072,'bar',18)
    LAY[0]='fine'; hook(.44,2.74,.68); hook(.55,-3.17,.72,'red',-1); LAY[0]='body'
    # flat bed: frame, planks, headboard, drop sides
    bf,bb=-1.12,-3.14; bt=1.165
    both((.44,-.55,.86),(.10,5.1,.17),'dark',.01); [box((0,y,1.05),(l,.08,.11),'dark',.01,seg=1) for y,l in((bf-.15,1.80),(-1.72,1.20),(-2.12,1.20),(bb+.15,1.80))]
    box((0,(bf+bb)/2,bt-.045),(1.94,bf-bb,.050),'steel',.008,seg=1)
    for x in np.linspace(-.84,.84,9): box((x,(bf+bb)/2,bt-.008),(.195,bf-bb-.05,.028),'wood',.005,seg=1)
    for s in(-1,1):
        box((s*.955,(bf+bb)/2,bt+.10),(.035,bf-bb,.270),'paint',.010); [box((s*.978,y,bt+.10),(.020,.06,.27),'black',.005,seg=1) for y in np.linspace(bf-.08,bb+.08,5)]; box((s*.955,(bf+bb)/2,bt+.24),(.050,bf-bb,.025),'black',.008,seg=1)
    box((0,bb+.018,bt+.10),(1.88,.035,.270),'paint',.010); box((0,bb-.004,bt+.10),(1.2,.012,.14),'dark',.003,seg=1); box((0,bf-.02,bt+.10),(1.88,.04,.27),'black',.010,seg=1)
    for x in(-.90,-.30,.30,.90): box((x,bf-.02,bt+.46),(.05,.05,.92),'black',.010,seg=1)
    for z in(bt+.50,bt+.90): box((0,bf-.02,z),(1.85,.05,.05),'black',.010,seg=1)
    LAY[0]='fine'; [box((0,bf-.02,z),(1.80,.012,.020),'black',0) for z in np.linspace(bt+.30,bt+.82,7)]; LAY[0]='body'
    box((0,bf-.01,bt+.965),(1.30,.075,.080),'black',.014); [box((x,bf+.032,bt+.965),(.11,.02,.058),'bar',.004,seg=1) for x in np.linspace(-.58,.58,10)]; both((.80,bf-.02,bt+.955),(.09,.09,.09),'amber',.025)
    # tail lamps on a bar, bumper, mud guards behind the rear wheels, twin stacks
    box((0,bb-.03,.86),(1.86,.10,.13),'black',.014); both((.80,bb-.085,.865),(.18,.02,.095),'tail',.010); both((.62,bb-.085,.865),(.12,.02,.085),'amber',.010); both((.48,bb-.085,.865),(.10,.02,.075),'rev',.010); box((0,bb-.086,.865),(.34,.012,.11),'steel',.004,seg=1)
    LAY[0]='fine'
    for s in(-1,1): box((s*.82,B-.72,.80),(.30,.018,.56),'rubber',.004,seg=1); box((s*.84,F-r-.06,.62),(.26,.018,.26),'rubber',.004,seg=1)
    LAY[0]='body'
    for s in(-1,1): cyl((s*.80,-1.075,.80),(s*.80,-1.075,2.24),.042,'steel',12); cyl((s*.80,-1.075,1.35),(s*.80,-1.075,1.86),.060,'chrome',14); cyl((s*.80,-1.075,2.23),(s*.80,-1.145,2.33),.042,'steel',12)
    both((.72,-1.05,.86),(.40,.36,.36),'steel',.05); box((-.62,-1.42,.86),(.42,.24,.30),'black',.02,seg=1)
    mirror(1.075,.80,1.60,(.17,.10,.30)); under(F,B,.70,-1,(-.60,-2.7),.46)
    return dict(R=.48,W=.31,rim=.235,style='work',track=1.66,F=F,B=B,hub=.48,com=.95,spare=((-.40,-1.33,bt+.49),'y'))

def crown(tz,w,k=.10,h=.09,c=.45): return lambda x,y,z:(x*(1-k*max(0,(z-tz)/h)),y,tz+(z-tz)*(1-c*(x/w)**2) if z>tz else z)
def comfy():
    """the smooth one: long and low, bright window line, one lamp across the whole tail, big swept wheels"""
    z0=.55; F=1.33; B=-1.47; top=.95; r=.520; hw=.925
    sh=ji_shape(hw,[(.46,.055),(.58,.022),(.72,.0),(.88,.008),(.965,.024),(1.010,.0),(1.09,.012),(1.175,.045)],(.94,1.010,1.175),.065,(1.87,2.19,.26,.11),(-1.95,-2.37,.17,.10),.055,.74)
    b=ji_Body([(2.10,.62),(2.18,.76),(2.19,.89),(2.145,.99),(2.05,1.045)],[(1.80,1.100),(1.38,1.148),(.74,1.180),(-2.10,1.170)],[(-2.26,1.120),(-2.35,.98),(-2.37,.76),(-2.30,z0)],ji_arch(B,r,top,z0)[::-1]+[(B+r+.05,.46),(F-r-.05,.46)]+ji_arch(F,r,top,z0)[::-1],hw,sh)
    o=ji_hull(b.pr,-hw,hw,.040,sh,(.72,.82,.92,.965,1.010,1.09),(-2.2,-2.05,-1.95,-.94,-.30,.60,1.05,1.60,1.88,1.98),(-.86,-.68,-.40,0,.40,.68,.86)); tub(o,.785,.62,-2.06,.60,B+r+.05,top+.05); box((0,1.32,.70),(1.34,1.22,.40),'dark',.02); box((0,B,.70),(1.34,1.10,.40),'dark',.02)
    ji_flare(b,F,r,top,z0,.040,.085,'paint'); ji_flare(b,B,r,top,z0,.040,.085,'paint')
    # bonnet: one smooth crown with a soft crease on each side
    D=b.deck; [ji_on(D,UZ,[(k*.40,1.96),(k*.43,1.96),(k*.60,.84),(k*.54,.84)],-.02,.014,'paint',1,6,.006,2) for k in(1,-1)]
    LAY[0]='fine'; [ji_gap(D,UZ,[(k*.835,.80),(k*.82,1.4),(k*.765,1.94)]) for k in(1,-1)]
    ji_door(b,.60,-.29,.60,1.165,.05,1.060,'silver'); ji_door(b,-.30,-.95,.60,1.165,-.02,1.060,'silver'); LAY[0]='body'
    for k in(1,-1): S=b.side(k); ji_on(S,SX(k),ji_r(-.92,.78,.475,.590),-.02,.026,'black',6,1,.012); ji_on(S,SX(k),ji_r(-.90,.76,.596,.614),-.01,.018,'silver',6,1,.004)
    bz,tz=1.165,1.690; f0,f1=.74,.02; b0,b1=-2.07,-1.74; w0,w1=.842,.700
    ji_house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.03,.05),(0,1,.93,1.01),([(0,0),(.075,0),(.165,1),(0,1)],),(.300,.340,.04,.95,'black'),(.585,.625,.04,.95,'black'),(.955,1.0,0,1),(.075,.955,.048,.085,'silver')],[(0,.09,0,1),(.91,1,0,1),(0,1,.90,1.01),(0,1,-.02,.10)],.13,.10,.020,.045,.94)
    inside('comfy',.785,f0,b0,.60,1.165,w1-.01,tz,f1,b1,'leather2',[(-.14,2),(-.70,'bench')],[(.52,-.28),(-.34,-.88)],rear=(-.96,b0+.08,top+.05))
    ji_roof(tz,f1,b1,w1,.075,.125,.095,'paint',(.035,.03),.024,hb=.050)
    for s in(-1,1): tube([(s*.625,-.16,tz+.020),(s*.625,-.26,tz+.085),(s*.625,-1.45,tz+.080),(s*.625,-1.58,tz+.015)],.014,'silver',8)
    W_=lambda x,y,z:(x,y+.09*(abs(x)/.64)**2.2,z-.020*(abs(x)/.64)**2.2); prism([(b1-.04,tz+.030),(b1-.10,tz+.048),(b1-.24,tz+.036),(b1-.25,tz+.026),(b1-.06,tz+.004)],-.64,.64,'paint',.010,W_,2,xs=8); box((0,b1-.254,tz+.031),(.32,.010,.012),'tail',.003,seg=1); box((0,-1.50,tz+.078),(.045,.13,.055),'black',.02,seg=1)
    ji_on(D,UZ,ji_r(-.45,.45,.79,.80),0,.002,'dark',4,1)
    # face: the slimmest slot and lamps of the family
    ji_slot(b,.375,.925,.958,'chrome'); ji_lamp(b.front,[(.420,.868),(.850,.930),(.885,1.000),(.420,.955)],rings=(.18,.44,.70),r=.026,frame='ji_gun'); ji_frog(b.front,FY,0,1.012,.050)
    N=ji_bumper([(2.02,.42),(2.20,.45),(2.270,.55),(2.275,.70),(2.21,.825),(2.02,.845)],.915,.32,'paint',.030,.05); ji_mouth(N,[(-.44,.525),(.44,.525),(.56,.745),(-.56,.745)],4,False,'silver')
    for k in(1,-1): g=lambda a,c,k=k:N(k*a,c); ji_on(g,FY,[(.660,.560),(.800,.610),(.815,.700),(.660,.720)],-.01,.010,'black',2,1,.004); ji_on(g,FY,[(.675,.640),(.795,.655),(.800,.685),(.675,.690)],0,.018,'lamp',2,1,.003)
    prism([(2.00,.39),(2.21,.435),(2.20,.475),(1.88,.45)],-.60,.60,'silver',.010)
    # tail: one thin lamp across, the name under it
    G=b.tail; ji_on(G,RY,ji_r(-.86,.86,.955,1.050),-.02,.008,'black',12,1,.005); ji_on(G,RY,ji_r(-.84,.84,.995,1.032),0,.020,'tail',12,1,.004)
    for k in(1,-1): g=lambda x,z,k=k:b.tail(k*x,z); ji_on(g,RY,ji_r(.66,.84,.965,.990),0,.018,'amber',3,1,.003); ji_on(g,RY,ji_r(.46,.64,.965,.990),0,.018,'rev',2,1,.003)
    ji_text('JITSUBISHI',G,RY,0,.885,.86,'white',.008,.95); ji_frog(G,RY,0,1.095,.040); box((0,-2.385,.79),(.36,.014,.09),'steel',.004,seg=1)
    R_=ji_bumper([(-2.24,.44),(-2.41,.46),(-2.440,.54),(-2.425,.67),(-2.24,.72)],.905,.24,'paint',.028); ji_on(R_,RY,ji_r(-.70,.70,.475,.590),-.01,.014,'black',10,4); ji_on(R_,RY,ji_r(-.66,.66,.490,.506),0,.024,'silver',8,1,.004); both((.56,-2.40,.530),(.16,.06,.050),'chrome',.016)
    LAY[0]='fine'; [ji_gap(G,RY,[(k*.70,1.11),(k*.72,.95),(k*.70,.74)]) for k in(1,-1)]; hook(.46,2.22,.41); hook(.40,-2.42,.44,'red',-1)
    LAY[0]='body'; ji_mirror(.995,.56,1.255,.87,(.18,.11,.135),'paint'); ji_on(b.side(-1),SX(-1),ji_r(-1.86,-1.72,1.055,1.135),-.002,.004,'dark',1,1)
    both((.38,0,.47),(.08,3.8,.10),'dark',.01); under(F,B,.56,-1,(.60,-2.36),.38)
    return dict(R=.39,W=.260,rim=.245,style='ji_swirl',track=1.60,F=F,B=B,hub=.39,com=.745,spare=None)

def grand():
    """heavy-duty family wagon: very wide and tall, stepped roof, three rows, upright face with stacked lamps"""
    z0=.68; F=1.46; B=-1.56; top=1.13; r=.60; hw=.985
    low=[(2.38,.80),(2.42,1.10),(2.38,1.235),(2.18,1.290),(.90,1.350),(-2.56,1.335),(-2.63,1.25),(-2.63,.80),(-2.56,z0)]+rarch(B,r,top,z0)[::-1]+[(B+r+.06,.56),(F-r-.06,.56)]+rarch(F,r,top,z0)[::-1]+[(2.32,z0)]
    sh=lambda x,y,z:(x*(1-.045*max(0,(.88-z)/.3)-.030*max(0,(z-1.18)/.17)-.060*max(0,(y-1.85)/.55)**1.4-.030*max(0,(-y-2.2)/.4)),y,z)
    o=hull(low,hw,.036,sh,(.86,1.02,1.18),(-2.3,-.88,-.42,.12,.62,.86,1.95,2.18)); tub(o,.875,.84,-2.54,.72,B+r+.05,top+.05); box((0,1.55,.84),(1.48,1.36,.46),'dark',.02); box((0,B-.02,.84),(1.48,1.26,.46),'dark',.02)
    lip(F,r,top,z0,hw-.014,.095,'black',.080,.45); lip(B,r,top,z0,hw-.014,.095,'black',.080,.45)
    both((.975,-.05,.665),(.045,1.62,.17),'black',.020); both((.992,-.05,1.125),(.016,4.55,.055),'silver',.008)
    both((1.02,-.05,.515),(.20,1.66,.055),'black',.020)
    # bonnet with a wide raised middle and two intakes
    prism([(2.28,1.255),(2.12,1.320),(.98,1.395),(.93,1.34)],-.52,.52,'paint',.030); both((.30,1.45,1.372),(.20,.42,.040),'paint',.016,(-.065,0,0)); both((.30,1.245,1.380),(.17,.012,.024),'dark',.004)
    LAY[0]='fine'; both((1.02,.38,.546),(.13,.44,.010),'steel',.003,seg=1); both((1.02,-.48,.546),(.13,.44,.010),'steel',.003,seg=1)
    gaps(.990,(.80,-.10,-.94),.76,1.30,[(.80,-.10),(-.10,-.90)]); handle(.990,.06,1.215,'chrome'); handle(.990,-.78,1.215,'chrome'); both((.700,1.58,1.300),(.008,1.40,.012),'dark',0,(-.048,0,0)); LAY[0]='body'
    bz,tz=1.340,1.950; f0,f1=.90,.42; b0,b1=-2.58,-2.48; w0,w1=.950,.840
    house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.02,.07),(0,1,.93,1.02),(0,.045,0,1),(.300,.360,0,1),(.555,.590,0,1,.020,'black'),(.795,.812,.07,.93,.014,'black'),(.96,1.0,0,1),(.045,.96,.07,.10,.012,'silver')],[(0,.07,0,1),(.93,1,0,1),(0,1,.90,1.02),(0,1,-.02,.12)],a=.05,wip=(.14,.54))
    inside('grand',.875,f0,b0,.72,1.34,w1,tz,f1,b1,'leather',[(.12,2),(-.56,'bench')],[(.76,-.06),(-.14,-.86)],dx=.40,rear=(-.88,b0+.08,top+.05))
    LAY[0]='fine'; [seat(x,-1.42,top+.24,.72,'leather',.44,False) for x in(-.40,.40)]; LAY[0]='body'
    prism([(f1+.03,tz),(f1-.06,tz+.060),(-.70,tz+.085),(-.82,tz+.085),(-.98,tz+.150),(b1+.12,tz+.140),(b1+.02,tz+.100),(b1-.03,tz+.005)],-w1-.014,w1+.014,'paint',.032,lambda x,y,z:(x*(1-.09*max(0,(z-tz)/.10)),y,z),3)
    both((w1+.018,(f1+b1)/2,tz+.001),(.030,f1-b1+.05,.020),'paint',.006,seg=1); box((0,-.872,tz+.120),(1.10,.030,.040),'glass',.008,(.95,0,0),seg=1)
    for s in(-1,1): box((s*.70,-1.70,tz+.185),(.040,1.30,.035),'silver',.012,seg=1); [box((s*.70,y,tz+.158),(.035,.06,.045),'black',.006,seg=1) for y in(-1.15,-2.25)]
    # face: body-colour frame, six short upright bars, a pair of tall stacked lamps
    box((0,2.405,1.055),(1.70,.055,.300),'black',.030,seg=1); box((0,2.430,1.180),(.92,.050,.050),'silver',.016); box((0,2.430,.930),(.92,.050,.050),'silver',.016)
    for x in np.linspace(-.375,.375,6): box((x,2.430,1.055),(.055,.040,.205),'silver',.014,seg=1)
    LAY[0]='fine'; [box((x,2.434,1.055),(.008,.012,.20),'steel',0) for x in np.linspace(-.30,.30,5)]; LAY[0]='body'
    for s in(-1,1):
        box((s*.640,2.415,1.055),(.290,.060,.290),'dark',.030,seg=1)
        for z,h in((1.122,.115),(.985,.105)): cyl((s*.580,2.440,z),(s*.580,2.455,z),h*.5,'lamp',18,h*.42); cyl((s*.710,2.436,z),(s*.710,2.450,z),h*.5,'lamp',18,h*.42)
        box((s*.850,2.360,1.055),(.075,.13,.27),'amber',.022,(0,0,-s*.25))
    prism([(2.32,.56),(2.56,.61),(2.60,.82),(2.52,.89),(2.32,.90)],-1.0,1.0,'black',.024,lambda x,y,z:(x,y-.20*max(0,(abs(x)-.56)/.44),z+.06*max(0,(abs(x)-.56)/.44)*(1 if z<.65 else 0)),xs=8)
    prism([(2.50,.655),(2.612,.665),(2.612,.800),(2.50,.810)],-.40,.40,'steel',.012); box((0,2.618,.732),(.60,.012,.070),'dark',.006,seg=1); both((.74,2.500,.745),(.16,.07,.10),'dark',.016,(0,0,-.32)); both((.745,2.535,.745),(.12,.025,.065),'lamp',.018,(0,0,-.32)); prism([(2.30,.47),(2.50,.56),(2.28,.60),(1.95,.50)],-.62,.62,'steel',.01)
    # tail: split doors, tall lamps on the corners, spare on the right door
    prism([(-2.58,.60),(-2.76,.62),(-2.76,.82),(-2.58,.85)],-.98,.98,'black',.022,lambda x,y,z:(x,y+.07*max(0,(abs(x)-.62)/.36),z),xs=6); box((0,-2.764,.72),(1.00,.012,.07),'dark',.004,seg=1)
    both((.885,-2.638,1.05),(.125,.035,.40),'dark',.016,seg=1); both((.885,-2.658,1.165),(.095,.020,.140),'tail',.012); both((.885,-2.658,1.035),(.095,.020,.075),'amber',.010); both((.885,-2.658,.935),(.095,.020,.070),'rev',.010)
    LAY[0]='fine'; box((-.10,-2.637,1.05),(.012,.012,.54),'dark',0); both((.79,-2.637,1.05),(.010,.012,.54),'dark',0); box((-.22,-2.650,1.16),(.12,.035,.035),'chrome',.008,seg=1); box((-.46,-2.645,.90),(.34,.012,.11),'steel',.005,seg=1); hook(.52,2.58,.62); hook(.52,-2.75,.62,'red',-1)
    for s in(-1,1): box((s*.86,B-r-.06,.60),(.24,.018,.28),'rubber',.004,seg=1); box((s*.86,F-r-.04,.60),(.24,.018,.22),'rubber',.004,seg=1)
    LAY[0]='body'; mirror(1.130,.76,1.500,(.19,.11,.27)); box((-.992,-2.12,1.03),(.012,.16,.14),'dark',.004,seg=1)
    both((.43,0,.58),(.10,4.6,.14),'dark',.01); under(F,B,.68,-1,(-.64,-2.80),.44)
    return dict(R=.455,W=.300,rim=.250,style='alloy',track=1.70,F=F,B=B,hub=.455,com=.90,spare=((.30,-2.80,1.13),'y'))

# parts from the workshop, each a model of its own that is drawn over the vehicle
def snork(hw,y,z,bz,tz,f0,f1,w0,w1):
    """air intake up the pillar on the right"""
    e=.045; P=lambda t:(w0+(w1-w0)*t+e,f0+(f1-f0)*t+.015,bz+(tz-bz)*t)
    box((hw+.004,y,z),(.05,.26,.13),'black',.022); tube([(hw+.022,y-.06,z+.01),(hw+.030,(y+f0)/2-.02,bz-.03),P(.06),P(1.0),(w1+e-.004,f1-.01,tz+.13)],.034,'black',9)
    for t in(.35,.80): p=P(t); box(p,(.085,.085,.035),'steel',.008,seg=1)
    box((w1+e-.004,f1+.005,tz+.17),(.100,.150,.130),'black',.028); box((w1+e-.004,f1+.083,tz+.17),(.075,.010,.095),'dark',.004,seg=1); [box((w1+e-.004,f1+.089,tz+.17+k*.028),(.075,.006,.010),'steel',0) for k in(-1,0,1)]
def winchset(y,z,w=.56):
    """drum, motor and gear housings, rope guide and hook; y: front of the bumper, z: its top"""
    box((0,y-.10,z+.012),(w+.10,.24,.024),'steel',.006,seg=1)
    cyl((-w*.24,y-.10,z+.105),(w*.24,y-.10,z+.105),.058,'yellow',18)
    for k in range(9): x=-w*.22+w*.44*k/8; cyl((x-.008,y-.10,z+.105),(x+.008,y-.10,z+.105),.064,'yellow',14)
    for s in(-1,1): cyl((s*w*.24,y-.10,z+.105),(s*w*.27,y-.10,z+.105),.088,'dark',18); box((s*w*.38,y-.10,z+.105),(w*.22,.17,.165),'black',.030)
    box((0,y-.10,z+.205),(w*.62,.10,.040),'black',.014,seg=1); box((0,y+.012,z+.085),(w*.62,.022,.110),'steel',.010); box((0,y+.026,z+.085),(w*.42,.010,.045),'dark',.012,seg=1)
    cyl((0,y+.01,z+.085),(0,y+.07,z+.072),.011,'yellow',6); tube([(0,y+.065,z+.075),(.030,y+.095,z+.050),(.022,y+.105,z+.010),(-.020,y+.095,z+.005)],.013,'red',7)
def plate(y0,z0,F,z,hw):
    """steel under the engine and gearbox"""
    prism([(y0,z0),(y0-.02,z0+.03),(F+.42,z+.03),(F-1.0,z+.03),(F-1.0,z),(F+.40,z)],-hw,hw,'silver',.006); both((hw*.55,(y0+F+.4)/2,(z0+z)/2+.012),(.06,abs(y0-F-.4)*.8,.012),'steel',.003,(math.atan2(z0-z,y0-F-.4),0,0),seg=1)
    for y in(F+.1,F-.35,F-.8): both((hw*.8,y,z-.004),(.035,.035,.012),'dark',.003,seg=1)
#      snorkel: wing x, y, z, belt, roof, screen foot and top y, pillar foot and top x | winch y, z | guard: front y, z, height below the middle, half width
FRONT=dict(suv=1.32,pickup=1.34,mini=1.06,short=1.15,wagon=1.30,heavy=1.62,comfy=1.33,grand=1.46)
TYRE=dict(suv=(.415,.285,.225,'alloy'),pickup=(.43,.275,.215,'steel'),mini=(.37,.215,.200,'steel'),short=(.40,.285,.225,'five'),wagon=(.42,.235,.215,'holes'),heavy=(.48,.31,.235,'work'),comfy=(.39,.260,.245,'five'),grand=(.455,.300,.250,'alloy'))
KIT=dict(suv=((.88,1.18,1.09,1.19,1.80,.62,.14,.875,.755),(2.42,.80),(2.36,.50,.40,.42)), pickup=(None,(2.36,.79),(2.30,.52,.42,.42)), mini=((.735,.98,.99,1.055,1.60,.50,.26,.725,.665),(1.68,.70),(1.64,.47,.36,.34)),
 short=((.825,1.12,1.07,1.17,1.755,.60,.02,.81,.685),(2.10,.76),(2.04,.45,.38,.38)), wagon=(None,(2.25,.745),(2.20,.52,.42,.38)), heavy=((.905,1.62,1.28,1.41,2.03,.95,.42,.895,.775),(2.76,.93),(2.66,.58,.50,.48)),
 comfy=((.880,1.20,1.06,1.165,1.690,.72,.02,.862,.700),(2.30,.86),(2.22,.42,.35,.40)), grand=((.955,1.50,1.22,1.34,1.95,.90,.42,.950,.840),(2.60,.89),(2.52,.54,.44,.48)))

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
    for y in range(0,12,3): both((1.2,-y*.95,.0),(.18,.18,2.6),'wood2',.02)# what the shop fits to the Jitsubishis
TYRE.update(pickup=(.43,.275,.215,'ji_claw'),mini=(.37,.215,.200,'ji_daisy'),short=(.40,.285,.225,'ji_rally'),comfy=(.39,.260,.245,'ji_swirl'))

def bake(name,off=(0,0,0),ao=True,keep=1.0,occl=None):
    """turn the parts so far into one vertex list with per-vertex occlusion"""
    dg=bpy.context.evaluated_depsgraph_get(); V=[];N=[];C=[];A=[];T=[]; allv=[];allf=[]
    recs=[]; lays=[]; TL=[]
    for o in PARTS:
        e=o.evaluated_get(dg); me=e.to_mesh(); me.calc_loop_triangles()
        ang=math.cos(math.radians(o['ang'])); mats=M[MI[o['mat']]]
        base=len(allv); allv+= [v.co.copy() for v in me.vertices]; allf+=[tuple(base+i for i in t.vertices) for t in me.loop_triangles] if o['lay']!='glass' else []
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
                if k not in key: key[k]=len(recs); recs.append((me.vertices[vi].co.copy(),n.copy(),mats)); lays.append(o['lay'])
                tri.append(key[k])
            T.append(tri); TL.append(o['lay'])
        e.to_mesh_clear()
    aos=[1.0]*len(recs)
    if ao:
        bvh=BVHTree.FromPolygons(allv,allf); rnd=random.Random(1); dirs=[]
        for i in range(40):
            z=(i+.5)/40; a=i*2.39996; s=math.sqrt(1-z*z); dirs.append(Vector((s*math.cos(a),s*math.sin(a),z)))
        for i,(p,n,m) in enumerate(recs):
            if lays[i]=='glass': continue
            q=n.to_track_quat('Z','Y'); h=0; s0=p+n*.006
            for d in dirs:
                w=q@d
                if w.z<0 and s0.z+w.z*.9<0: h+=.55*d.z; continue
                r=bvh.ray_cast(s0,w,.9)
                if r[0] is not None: h+=(1-(r[3]/.9)**1.0)*1.0*d.z
            aos[i]=max(.06,1-h/(40*.5)*1.05)
            if m[5]>=10: aos[i]=.30+.70*aos[i]                 # light comes in through the glass from every side
    def pack(p,n,m,a):
        q=(-(p.x-off[0]),p.z-off[2],p.y-off[1]); nn=(-n.x,n.z,n.y)
        b=lambda f:max(0,min(255,int(round(f*255))))
        g=lambda f:b(max(0,f)**(1/2.2))
        return struct.pack('<6f8B',*q,*nn,g(m[0]),g(m[1]),g(m[2]),b(a),b(m[3]),b(m[4]),m[5],b(m[6]))
    for lay in sorted(set(TL)):
        at={}; out=[]; idx=[]
        for t,l in zip(T,TL):
            if l!=lay: continue
            for i in t:
                if i not in at: at[i]=len(out); out.append(pack(*recs[i],aos[i]))
                idx.append(at[i])
        nm=name if lay=='body' and '.' not in name else name.split('.')[0]+'.'+lay if '.body' in name else name
        MODELS.append((nm,out,idx)); print(f'{nm}: {len(out)} vertices, {len(idx)//3} triangles')
    clear(); PARTS.clear()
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
        me=bpy.data.meshes.new('r'); bm.to_mesh(me); bm.free(); o=bpy.data.objects.new('r',me); bpy.context.scene.collection.objects.link(o); o['mat']=MI.index('stone'); o['lay']='body'; o['ang']=38; o['smooth']=True; PARTS.append(o)
        tree=BVHTree.FromPolygons([q.co for q in me.vertices],[tuple(f.vertices) for f in me.polygons]); t=[]
        for iz in range(RH):
            for ix in range(RH):
                gx=(ix/(RH-1)*2-1)*1.2; gz=(iz/(RH-1)*2-1)*1.2; r=tree.ray_cast(Vector((-gx,gz,5)),Vector((0,0,-1)))
                t.append(r[0].z if r[0] is not None and r[0].z>-.3 else -9.)
        tops.append(t); bake(f'rock{v}')
    open(ROOT+'/assets/rocks.bin','wb').write(b''.join(struct.pack(f'<{RH*RH}f',*t) for t in tops))
ALL=['suv','pickup','mini','short','wagon','heavy','comfy','grand','kit','trailer','lorry','props','yard','rocks']
if __name__=='__main__':
    clear(); which=sys.argv[1:] or ALL
    for n,fn in(('suv',suv),('pickup',pickup),('mini',mini),('short',short),('wagon',wagon),('heavy',heavy),('comfy',comfy),('grand',grand)):
        if n not in which: continue
        d=fn()
        if d['spare']:
            sp,o=d['spare']; hold=PARTS[:]; PARTS.clear(); wheel(d['R']*.985,d['W']*.95,d['rim'],d['style'],20)
            rot={'y':Matrix.Rotation(-math.pi/2,4,'Z'),'t':Matrix.Rotation(math.radians(-75),4,'Y'),'f':Matrix.Rotation(math.radians(-90),4,'Y')}[o]
            for q in PARTS: q.data.transform(Matrix.Translation(sp)@rot)
            PARTS[:0]=hold
        bake(n+'.body',(0,0,d['com'])); h=HELM[n]; print('  Spec: helm = {%.3ff, %.3ff, %.3ff}'%(-h[0],h[2]-d['com'],h[1]))
        wheel(d['R'],d['W'],d['rim'],d['style']); bake(n+'.wheel'); 
        axle(d['track'],d['R'],.18,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True); bake(n+'.axleR',ao=False)
    if 'kit' in which:
        com=dict(suv=.775,pickup=.78,mini=.70,short=.74,wagon=.80,heavy=.95,comfy=.745,grand=.90)
        for n,(sn,wi,gu) in KIT.items():
            for q,fn,a in(('snork',snork,sn),('winch',winchset,wi),('guard',plate,gu[:2]+(FRONT[n],)+gu[2:])):
                if a: fn(*a); bake(n+'.'+q,(0,0,com[n]))
            a=TYRE[n]; wheel(a[0],a[1]*1.08,*a[2:],lugs=15,deep=.014); bake(n+'.mud')
    for n,fn in(('trailer',trailer),('lorry',lorry)):
        if n in which: d=fn(); bake(n+'.body',(0,0,d['com'])); wheel(d['R'],d['W'],d['rim'],d['style'],22); bake(n+'.wheel'); axle(d['track'],d['R'],0,False,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True,False); bake(n+'.axleR',ao=False)
    if 'suv' in which: helm(); bake('helm')
    if 'yard' in which:
        for fn in(crates,logs,barrels,shed,container,tent,mast,pier): fn(); bake(fn.__name__)
    if 'props' in which: cabin(); bake('cabin'); pump(); bake('pump'); flagpole(); bake('flag')
    if 'rocks' in which: rocks()
    if len(which)<len(ALL):      # some only: put them in place of the ones in the file, or at its end
        b=open(ROOT+'/assets/models.bin','rb').read(); o=8; sh=b[:4]==b'JOM2'; new={m[0]:m for m in MODELS}; old=[]
        for _ in range(struct.unpack_from('<I',b,4)[0]):
            n,nv,ni=struct.unpack_from('<16sII',b,o); o+=24; n=n.rstrip(b'\0').decode(); w,iw=('H',2) if sh and nv<65536 else ('I',4); old.append(new.pop(n) if n in new else (n,[b[o:o+nv*32]],struct.unpack_from(f'<{ni}{w}',b,o+nv*32))); o+=nv*32+ni*iw
        MODELS[:]=old+list(new.values())
    with open(ROOT+'/assets/models.bin','wb') as f:
        f.write(struct.pack('<4sI',b'JOM2',len(MODELS)))
        for n,v,i in MODELS: d=b''.join(v); f.write(struct.pack('<16sII',n.encode(),len(d)//32,len(i))+d+struct.pack(f'<{len(i)}'+('H' if len(d)//32<65536 else 'I'),*i))      # short numbers where they fit

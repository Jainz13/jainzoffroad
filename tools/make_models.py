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
 wood=(.21,.125,.07,.82,0,0,0), wood2=(.15,.09,.052,.86,0,0,0), snow=(.88,.92,.98,.75,0,9,0), window=(1.0,.62,.25,.4,0,8,0), stone=(.25,.25,.26,.85,0,0,0), can2=(.42,.46,.47,.5,.3,0,.7), blue=(.03,.09,.25,.4,0,0,.8), cut=(.45,.30,.16,.8,0,0,.3), tarp=(.10,.13,.16,.8,0,0,.8), canvas2=(.085,.095,.075,.78,0,10,0), canvas=(.30,.27,.2,.85,0,0,.9), roofm=(.10,.06,.05,.6,0,27,0), yellow=(.75,.5,.03,.5,0,0,.6),
 leather=(.150,.066,.030,.52,0,10,0), leather2=(.050,.040,.034,.50,0,10,0), vinyl=(.115,.100,.078,.60,0,10,0), trim=(.040,.039,.039,.70,0,12,0), trim2=(.105,.098,.088,.80,0,12,0), dial=(.02,.025,.03,.2,0,11,0), silver=(.34,.35,.36,.38,.7,0,1), white=(.60,.59,.55,.34,0,0,1), rimw=(.50,.49,.45,.45,0,0,1))
MI=list(M)
def clear():
    for o in list(bpy.data.objects): bpy.data.objects.remove(o,do_unlink=True)
    for m in list(bpy.data.meshes): bpy.data.meshes.remove(m)
PARTS=[]; LAY=['body']   # layer that new parts go to: body, fine (cabin and small parts, drawn near the camera only) or glass
def add(verts,faces,mat,bevel=0,seg=2,ang=30,smooth=True,xf=None,foot=True):
    me=bpy.data.meshes.new('m'); me.from_pydata([tuple(v) for v in verts],[],[tuple(f) for f in faces]); me.validate()
    bm=bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm,faces=bm.faces); bm.faces.ensure_lookup_table(); [bm.faces.remove(bm.faces[0]) for _ in [0] if not foot]; bm.to_mesh(me); bm.free()   # foot: tread blocks have no face against the tyre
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
    n=36 if style=='ji_yama' else 48; v=[];f=[];k=len(prof)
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
        add(v,[(0,1,3,2),(4,5,7,6),(0,1,5,4),(2,3,7,6),(0,2,6,4),(1,3,7,5)],'rubber',smooth=False,foot=False)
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
    if style.startswith('jo'): jo_rim(R,W,rim,style,m)
    elif style in JI_RIMM: ji_rim(style,W,rim)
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

# ---- Joyota family: helpers. Surfaces are maps (a,b,d) -> point: a along, b up, d out of the panel
def jo_obj(v,f,mat,ang=40,merge=0):
    """like add(), but keeps the winding it is given, so open panels face the right way"""
    me=bpy.data.meshes.new('m'); me.from_pydata([tuple(p) for p in v],[],[tuple(q) for q in f])
    bm=bmesh.new(); bm.from_mesh(me)
    if merge: bmesh.ops.remove_doubles(bm,verts=bm.verts[:],dist=merge)
    bmesh.ops.dissolve_degenerate(bm,dist=1e-5,edges=bm.edges[:]); bm.to_mesh(me); bm.free()
    o=bpy.data.objects.new('o',me); bpy.context.scene.collection.objects.link(o); o['mat']=MI.index(mat); o['ang']=ang; o['smooth']=True; o['lay']=LAY[0]; PARTS.append(o); return o
def jo_flip(m,a,b):
    p=Vector(m(a,b,0)); e=.004; return (Vector(m(a+e,b,0))-p).cross(Vector(m(a,b+e,0))-p).dot(Vector(m(a,b,e))-p)<0
def jo_rr(cx,cy,w,h,r,d,k=4,nx=0):
    """rounded rectangle, counter clockwise; nx more points along its top and foot, so wide ones can follow a curve"""
    r=min(r,w/2-1e-4,h/2-1e-4); o=[]
    for i,(sx,sy) in enumerate(((1,1),(-1,1),(-1,-1),(1,-1))):
        o+=[(cx+sx*(w/2-r)+r*math.cos(t),cy+sy*(h/2-r)+r*math.sin(t),d) for t in [math.pi/2*(i+j/(k-1)) for j in range(k)]]
        if i in(0,2): o+=[(cx+sx*(w/2-r)*(1-2*(j+1)/(nx+1)),cy+sy*h/2,d) for j in range(nx)]
    return o
def jo_loft(m,loops,mat,cap=True,ang=40):
    """skin through loops from the outside in; cap closes the last one"""
    n=len(loops[0]); v=[m(*p) for l in loops for p in l]; f=[(k*n+i,k*n+(i+1)%n,(k+1)*n+(i+1)%n,(k+1)*n+i) for k in range(len(loops)-1) for i in range(n)]
    if cap: e=(len(loops)-1)*n; f+=[(e+i,e+i+1,e+n-2-i,e+n-1-i) for i in range(n//2-1)] if abs(loops[-1][0][0]+loops[-1][n//2][0]-loops[-1][n-1][0]-loops[-1][n//2-1][0])<1e-6 and abs(loops[-1][0][0]-loops[-1][n-1][0])<1e-6 else [tuple(e+i for i in range(n))]
    if jo_flip(m,loops[-1][0][0],loops[-1][0][1]): f=[q[::-1] for q in f]
    return jo_obj(v,f,mat,ang)
def jo_btn(m,cx,cy,w,h,r,d0,d1,mat,e=.006,k=3): q=7 if w>.5 else 0; return jo_loft(m,[jo_rr(cx,cy,w,h,r,d0,k,q),jo_rr(cx,cy,w,h,r,d1-e,k,q),jo_rr(cx,cy,w-1.4*e,h-1.4*e,r,d1,k,q)],mat)
def jo_text(m,s,cx,cy,width,mat,d0,d1,res=2,high=None):
    c=bpy.data.curves.new('t','FONT'); c.body=s; c.resolution_u=res; c.extrude=.5; c.offset=.016; c.align_x='CENTER'; c.space_character=1.12; o=bpy.data.objects.new('t',c); bpy.context.scene.collection.objects.link(o)
    me=bpy.data.meshes.new_from_object(o.evaluated_get(bpy.context.evaluated_depsgraph_get())); P=[p.co.copy() for p in me.vertices]; F=[tuple(p.vertices) for p in me.polygons]; bpy.data.objects.remove(o,do_unlink=True)
    x0,x1=min(p.x for p in P),max(p.x for p in P); y0,y1=min(p.y for p in P),max(p.y for p in P); k=width/(x1-x0); q=high/(y1-y0) if high else k
    o=add([m(cx+(p.x-(x0+x1)/2)*k,cy+(p.y-(y0+y1)/2)*q,d0 if p.z<0 else d1) for p in P],F,mat,ang=20)
    bm=bmesh.new(); bm.from_mesh(o.data); bmesh.ops.remove_doubles(bm,verts=bm.verts[:],dist=1e-4); bmesh.ops.recalc_face_normals(bm,faces=bm.faces); bm.to_mesh(o.data); bm.free(); return o
def jo_tri(cx,cy,s,d,top=9,k=4):
    """rounded triangle with bowed sides, point up"""
    out=[]; r=.30*s
    for i,(x,y) in enumerate(((0,.34),(-.30,-.20),(.30,-.20))):
        a0=[math.radians(30),math.radians(150),math.radians(270)][i]
        for j in range(k): t=a0+math.radians(120)*j/(k-1); out.append((cx+x*s+r*math.cos(t),min(cy+y*s+r*math.sin(t),cy+top*s),d))
    return out
def jo_badge(m,cx,cy,s,d=0):
    """our rice ball: white rice in a bright rim, dark band at the foot, a red J"""
    jo_loft(m,[jo_tri(cx,cy,s,d),jo_tri(cx,cy,s,d+.014),jo_tri(cx,cy,s*.94,d+.018),jo_tri(cx,cy,s*.86,d+.014)],'chrome'); jo_loft(m,[jo_tri(cx,cy,s*.86,d+.012),jo_tri(cx,cy,s*.80,d+.019)],'white')
    jo_loft(m,[jo_tri(cx,cy,s*.87,d+.013,-.22),jo_tri(cx,cy,s*.83,d+.022,-.23)],'dark'); jo_text(m,'J',cx-.01*s,cy+.10*s,s*.26,'red',d+.016,d+.025,2,s*.46)
def jo_shape(hw,sill,shz,belt,yf,yr,tf=.09,tr=.05,bow=.06,crown=.03,step=.035,L=.55):
    """section and plan of the family: straight shoulder with a hollow under it, full doors, sills and corners tucked in"""
    c=lambda t:max(0,min(1,t))
    def sh(x,y,z):
        X=x/hw; q=shz-.050
        if z>=shz: s=1-step*c((z-shz)/(belt-shz))**1.2
        elif z>=q: s=1-.030*c((shz-z)/.050)
        else: t=c((q-z)/(q-sill)); s=.970+.016*math.sin(math.pi*min(1,t*1.25)) if t<.8 else .970-.030*(t-.8)/.2
        s-=tf*c((y-(yf-L))/L)**2.2+tr*c((yr+.45-y)/.45)**2.2
        return (x*s,y-bow*X*X*c((y-(yf-.40))/.40)+.7*bow*X*X*c((yr+.30-y)/.30),z-crown*X*X*c((z-shz)/(belt-shz)))
    return sh
def jo_hull(prof,hw,bevel,sh,zs,ys):
    """body with cuts along and across, so sides, nose and tail all curve"""
    n=len(prof); bm=bmesh.new(); a=[bm.verts.new((-hw,y,z)) for y,z in prof]; b=[bm.verts.new((hw,y,z)) for y,z in prof]; bm.faces.new(a); bm.faces.new(b[::-1])
    for i in range(n): j=(i+1)%n; bm.faces.new((a[i],a[j],b[j],b[i]))
    for ax,vals in ((2,zs),(1,ys),(0,[-hw*.85,-hw*.55,0,hw*.55,hw*.85])):
        for q in vals: co=[0,0,0]; no=[0,0,0]; co[ax]=q; no[ax]=1; bmesh.ops.bisect_plane(bm,geom=bm.verts[:]+bm.edges[:]+bm.faces[:],plane_co=co,plane_no=no,dist=.004)
    bm.verts.index_update(); v=[sh(*p.co) for p in bm.verts]; f=[[q.index for q in g.verts] for g in bm.faces]; bm.free(); return add(v,f,'paint',bevel,3)
def jo_maps(sh,hw,yf,yr):
    """front, rear and the two sides as maps; read from outside, a runs to the right (sides: a is y)"""
    fr=lambda a,b,d:(-a,sh(-a,yf,b)[1]+d,b); re=lambda a,b,d:(a,sh(a,yr,b)[1]-d,b); sd=[(lambda a,b,d,s=s:(s*(sh(hw,a,b)[0]+d),a,b)) for s in(-1,1)]; return fr,re,sd
def jo_arch(yc,r,top,z0,c=.42):
    """squared wheel opening with rounded corners, front to back"""
    c*=r; w=r*.93; return [(yc+r,z0),(yc+r*.97,z0+(top-c-z0)*.6)]+[(yc+w-c+c*math.cos(t),top-c+c*math.sin(t)) for t in [math.pi/2*j/4 for j in range(5)]]+[(yc-w+c+c*math.cos(t),top-c+c*math.sin(t)) for t in [math.pi/2*(1+j/4) for j in range(5)]]+[(yc-r*.97,z0+(top-c-z0)*.6),(yc-r,z0)]
def jo_flare(sd,yc,r,top,z0,out,mat='black',w=.075):
    P=[(0,-.07),(0,out-.008),(.10,out),(.42,out),(.62,out*.80),(1,.0)]
    for m in sd:
        rows=[[(y,z,d) for y,z in jo_arch(yc,r+w*t,top+w*t,z0)] for t,d in P]; n=len(rows[0]); v=[m(*p) for q in rows for p in q]; f=[(k*n+i,(k+1)*n+i,(k+1)*n+i+1,k*n+i+1) for k in range(len(P)-1) for i in range(n-1)]
        f=f if not jo_flip(m,yc,top) else [q[::-1] for q in f]; jo_obj(v,f,mat,42)
        for e in(0,n-1): add([v[k*n+e] for k in range(len(P))]+[(v[k*n+e][0]*.98,v[k*n+e][1],v[k*n+e][2]+.012) for k in range(len(P))],[tuple(range(len(P)))],mat)
def jo_seam(ms,pts,w=.009,mat='dark',d=.003,n=4):
    """panel gap: a thin dark line that follows the surface"""
    for m in ms:
        v=[];f=[]
        for (a,b),(A,B) in zip(pts,pts[1:]):
            l=math.hypot(A-a,B-b); p,q=-(B-b)/l*w/2,(A-a)/l*w/2; k=len(v)
            for i in range(n+1): t=i/n; x,z=a+(A-a)*t,b+(B-b)*t; v+=[m(x+p,z+q,d),m(x-p,z-q,d)]
            f+=[(k+2*i,k+2*i+1,k+2*i+3,k+2*i+2) for i in range(n)]
        jo_obj(v,f if not jo_flip(ms[0] if len(ms)==1 else m,pts[0][0],pts[0][1]) else [q[::-1] for q in f],mat)
def jo_handle(sd,y,z,mat='black'):
    for m in sd: jo_loft(m,[jo_rr(y,z,.185,.066,.03,.003,3),jo_rr(y,z,.165,.05,.022,.001,3)],'dark'); jo_btn(m,y,z+.006,.165,.026,.012,.002,.026,mat,.007)
def jo_grid(fn,us,vs,mat,ang=50,flip=False):
    v=[fn(a,b) for b in vs for a in us]; n=len(us); f=[(j*n+i,j*n+i+1,(j+1)*n+i+1,(j+1)*n+i) for j in range(len(vs)-1) for i in range(n-1)]; return jo_obj(v,f if not flip else [q[::-1] for q in f],mat,ang)
JO_U=(-1,-.995,-.97,-.92,-.80,-.60,-.40,-.32,-.15,0,.15,.32,.40,.60,.80,.92,.97,.995,1)
def jo_bonnet(sh,hw,zt,y0,y1,w,bulge=.02,mat='paint',e=.60):
    """bonnet: a crowned lid with rolled edges and a raised middle; zt(y) is the body under it"""
    s=lambda t:max(0,min(1,t))**2*(3-2*max(0,min(1,t)))
    def fn(a,b):
        t=(b+1)/2; y=y1+(y0-y1)*t; x=a*w*(1-.07*t); p=sh(x,y,zt(y)); k=(1-abs(a)**18)*(1-max(0,b)**22); return (x,p[1]-.05*(1-k)*0,p[2]-.006+.026*k**.6+bulge*(1-s((abs(a)-.36)/.10*.5+.25))*(1-s((b-.55)/.45)))
    jo_grid(fn,JO_U,(-1,-.6,-.2,.2,.5,.7,.85,.94,.98,.995,1),mat)
def jo_roof(tz,f1,b1,w1,h,bow,mat='paint',lin=True,r=.022,rb=.022,p=3.2):
    """crowned roof with rounded edges and a rain gutter all round"""
    def out(a,b,g=0): y=(b1-rb-g)+(f1+r+g-(b1-rb-g))*(b+1)/2; return (a*(w1+r+g),y+bow*(1-a*a)*max(0,b),0)
    def fn(a,b): x,y,_=out(a,b); return (x,y,tz+.004+h*max(0,1-abs(a)**p)**.62*max(0,1-abs(b)**9)**.55)
    U=(-1,-.992,-.97,-.92,-.80,-.55,-.28,0,.28,.55,.80,.92,.97,.992,1); jo_grid(fn,U,(-1,-.994,-.975,-.93,-.80,-.4,0,.4,.80,.93,.975,.994,1),mat)
    R=[(a,1) for a in U[::-1]]+[(-1,b) for b in(.5,0,-.5)]+[(a,-1) for a in U]+[(1,b) for b in(-.5,0,.5)]; n=len(R); q=[]
    for g,z in((-.006,-.004),(0,.006),(.014,.005),(.014,-.028),(-.03,-.034)):
        for a,b in R: x,y,_=out(a,b,g); q.append((x,y,tz+z))
    jo_obj(q,[(k*n+i,(k+1)*n+i,(k+1)*n+(i+1)%n,k*n+(i+1)%n) for k in range(4) for i in range(n)],mat,30)
    if lin: LAY[0]='fine'; jo_grid(lambda a,b:(out(a,b,-.03)[0],out(a,b,-.03)[1],tz-.004),(-1,-.5,0,.5,1),(-1,0,1),'trim2',flip=True); LAY[0]='body'
def jo_house(bz,tz,f0,f1,b0,b1,w0,w1,side,back,bow=.05,bul=.014,a=.055,ft=.075,wip=(.10,.52),frame='paint',rub='black',t=.020):
    """the cabin top: curved walls with round cornered windows, rubber seals, pillars and glass set behind them
    side: windows (u0,u1,U0,U1): u of the lower corners and of the upper ones, 0 rear 1 front. back: the same across"""
    H=tz-bz; W=lambda v:w0+(w1-w0)*v+bul*4*max(0,v)*(1-v); by=lambda v:b0+(b1-b0)*v; fy=lambda v:f0+(f1-f0)*v; sl=(f0-f1)/H; nf=math.hypot(1,sl); sb=(b1-b0)/H; bb=.4*bow
    S=[(lambda u,v,d,s=s:(s*(W(v)+d),by(v)+(fy(v)-by(v))*u,bz+H*v)) for s in(-1,1)]
    F=lambda u,v,d:((1-2*u)*W(v),fy(v)+bow*(1-(1-2*u)**2)+d/nf,bz+H*v+d*sl/nf); K=lambda u,v,d:((2*u-1)*W(v),by(v)-bb*(1-(1-2*u)**2)-d,bz+H*v+d*sb)
    def wall(m,L,wins,cells,lo=-.07,v0=.085,v1=.90,rad=.045):
        nx=5 if m in(F,K) else 0; ix=[(c,j) for c in range(4) for j in list(range(5))+[9]*(nx if c in(0,2) else 0)]
        for (u0,u1,U0,U1),(c0,c1,C0,C1) in zip(wins,cells):
            def lp(g,d,k=5):
                o=[]; r=max(.008,rad-g)
                h0=v0+g/H; h1=v1-g/H
                for x,y,_ in jo_rr(.5*(u1-u0)*L,.5*(h1-h0)*H,(u1-u0)*L-2*g,(h1-h0)*H,r,0,k,nx): v=h0+y/H; q=x/((u1-u0)*L); e=(v-v0)/(v1-v0); o.append((u0+(U0-u0)*e+q*((u1-u0)*(1-e)+(U1-U0)*e),v,d))
                return o
            h=lp(0,t); o=[]
            for i,(u,v,d) in enumerate(h):
                c,j=ix[i]; lft=c in(1,2); top=c in(0,1); ev=1.0 if top else lo; e=lambda vv:(C0+(0) if 0 else (c0+(C0-c0)*max(0,vv)) if lft else (c1+(C1-c1)*max(0,vv)))
                onside=(j<2 if c in(0,2) else 2<j<9); o.append((e(ev),ev,t) if j==2 else (e(v),v,t) if onside else (u,ev,t))
            yield m,o,h,lp
    walls=[]
    def cellsof(wins,e0,e1):
        n=len(wins); L=[e0]+[(wins[i][1]+wins[i+1][0])/2 for i in range(n-1)]+[e1]; T=[e0]+[(wins[i][3]+wins[i+1][2])/2 for i in range(n-1)]+[e1]; return [(L[i],L[i+1],T[i],T[i+1]) for i in range(n)]
    for m,L,wins,rad in((S[0],f0-b0,side,.050),(S[1],f0-b0,side,.050),(F,2*w0,[(a,1-a,a,1-a)],.055),(K,2*w0,back,.055)):
        for m,o,h,lp in wall(m,L,wins,cellsof(wins,0,1),v1=1-ft,rad=rad):
            jo_loft(m,[o,h,[(u,v,t-.012) for u,v,d in h]],frame,False,50); jo_loft(m,[lp(-.004,t-.004),lp(.002,t+.002),lp(.020,t-.002),lp(.025,-.006)],rub,False,50)
            LAY[0]='fine'; q=jo_loft(m,[[(u,v,-.024) for u,v,d in o],[(u,v,-.024) for u,v,d in h],lp(.024,-.008)],'trim2',False,50); q.data.flip_normals(); LAY[0]='body'
    # pillars at the corners, rounded from wall to wall
    V=(-.07,0,.25,.5,.75,1.0)
    for s in(0,1):
        for M_,uu,ux,g in((F,1-s,1,1),(K,s,0,-1)):
            rows=[]
            for v in V: p=Vector(S[s](ux,v,t)); q=Vector(M_(uu,v,t)); c=Vector(S[s](ux,v,0)); r1=(p-c); r2=(q-c); rows.append([Vector(S[s](ux+(.012 if ux==0 else -.012),v,t-.004)),p]+[c+r1*math.cos(x)+r2*math.sin(x) for x in(.5,1.07)]+[q,Vector(M_(uu+(.015 if uu==0 else -.015),v,t-.004))])
            v=[p for r_ in rows for p in r_]; f=[(j*6+i,j*6+i+1,(j+1)*6+i+1,(j+1)*6+i) for j in range(len(V)-1) for i in range(5)]
            jo_obj(v,f if (s==1)==(g>0) else [q[::-1] for q in f],frame,60)
    LAY[0]='glass'
    for m in S+[F,K]: n=8 if m is F else 4; G=jo_grid(lambda a,b:m(a,b,-.002),[.012+.976*i/n for i in range(n+1)],(.0,.25,.5,.75,.985),'glass'); (G.data.flip_normals() if jo_flip(m,.5,.5) else None)
    LAY[0]='fine'
    for x in wip:      # wiper arms and blades
        for (p,q,w,d) in(((x,.045),(x+.20,.16),.012,.040),((x+.03,.125),(x+.36,.185),.010,.026)): cyl(F(1-p[0],p[1],d),F(1-q[0],q[1],d),w*.7,'black',5)
    LAY[0]='body'; return S,F,K
def jo_lamp(m,cx,cz,w,h,kind='square',d=.006):
    """headlamp: bright bezel, a deep reflector and the lens behind it"""
    r=.022 if kind=='square' else min(w,h)/2; k=4 if kind=='square' else 7
    jo_loft(m,[jo_rr(cx,cz,w,h,r,d,k),jo_rr(cx,cz,w,h,r,d+.034,k),jo_rr(cx,cz,w-.012,h-.012,r,d+.040,k),jo_rr(cx,cz,w-.022,h-.022,r,d+.034,k),jo_rr(cx,cz,w*.74,h*.70,r,d+.012,k)],'chrome',False); jo_loft(m,[jo_rr(cx,cz,w*.75,h*.71,r,d+.012,k),jo_rr(cx,cz,w*.62,h*.56,r,d+.020,k)],'lamp')
def jo_face(m,cz,w,h,frame,bar,nb,lw,lamps,badge,rad=.05,mesh=True,bh=.6,fd=.05):
    """upright face: wide frame, thick level bars, square lamps set into the frame, badge in the middle"""
    jo_loft(m,[jo_rr(0,cz,w,h,rad,-.02,5,9),jo_rr(0,cz,w,h,rad,fd-.012,5,9),jo_rr(0,cz,w-.022,h-.022,rad,fd,5,9),jo_rr(0,cz,w-.060,h-.060,rad*.8,fd,5,9),jo_rr(0,cz,w-.074,h-.074,rad*.7,fd-.010,5,9),jo_rr(0,cz,w-.078,h-.078,rad*.7,.004,5,9)],frame,False); jo_loft(m,[jo_rr(0,cz,w-.07,h-.07,rad*.7,.009,5,11)],'dark')
    iw,ih=w-.078,h-.078; gw=iw-2*lw-.05
    for s in(-1,1): 
        lx=s*(iw/2-lw/2-.004); jo_btn(m,s*(gw/2+.012),cz,.024,ih,.004,.004,fd-.006,frame)
        if lamps=='square2': [jo_lamp(m,lx+q*lw*.25,cz,lw*.48,ih*.90) for q in(-1,1)]
        elif lamps=='stack': [jo_lamp(m,lx,cz+q*ih*.245,lw*.94,ih*.46) for q in(-1,1)]
        elif lamps=='round': jo_btn(m,lx,cz,lw*.98,ih*.98,.03,.004,.012,frame); jo_lamp(m,lx,cz,min(lw,ih)*.90,min(lw,ih)*.90,'round',.012)
        else: jo_lamp(m,lx,cz+ih*.10,lw*.94,ih*.74); jo_btn(m,lx,cz-ih*.39,lw*.92,ih*.15,.01,.004,.030,'amber')
    if mesh:
        LAY[0]='fine'
        for x in np.linspace(-gw/2+.03,gw/2-.03,int(gw/.036)): jo_btn(m,x,cz,.006,ih,.002,.004,.014,'black',.002,2)
        LAY[0]='body'
    p=ih/nb
    for i in range(nb): jo_btn(m,0,cz-ih/2+p*(i+.5),gw,p*bh,.012,.006,fd-.012,bar,.010)
    if badge: jo_badge(m,0,cz-.012,badge,fd-.006)
def jo_nose(yf,z0,z1,w,mat,d=.20,bow=.13,rise=.05,xs=12,seg=3,bev=.030):
    """front bumper: full rounded section, ends swept back round the corners"""
    h=z1-z0; return prism([(yf-d,z0),(yf-.05,z0),(yf,z0+h*.22),(yf,z0+h*.74),(yf-.045,z1),(yf-d,z1)],-w,w,mat,bev,lambda x,y,z:(x,y-bow*(abs(x)/w)**2.6,z+rise*max(0,(abs(x)/w-.55)/.45)*(1 if z<z0+h*.3 else 0)),seg,xs=xs)
def jo_tail(m,cx,cz,w,h,parts,bez='black'):
    """tail lamp: a dark housing with separate lenses standing in it"""
    jo_loft(m,[jo_rr(cx,cz,w,h,.022,-.02),jo_rr(cx,cz,w,h,.022,.024),jo_rr(cx,cz,w-.014,h-.014,.018,.030),jo_rr(cx,cz,w-.024,h-.024,.015,.024),jo_rr(cx,cz,w-.026,h-.026,.015,.010)],bez); z=cz+h/2-.014; H=h-.028
    for mat,f in parts: q=H*f; jo_loft(m,[jo_rr(cx,z-q/2,w-.032,q-.006,.010,.010),jo_rr(cx,z-q/2,w-.032,q-.006,.010,.022),jo_rr(cx,z-q/2,w-.060,q-.026,.008,.029)],mat); z-=q
def jo_plate(m,cx,cz):
    jo_btn(m,cx,cz,.36,.125,.012,.0,.012,'black'); jo_btn(m,cx,cz,.335,.10,.008,.010,.016,'white',.002); jo_text(m,'RICE 1',cx,cz,.24,'dark',.014,.018,1)
def jo_mirror(x,y,z,s=(.17,.10,.19),mat='black'):
    """door mirror: rounded shell on an arm"""
    for q in(-1,1):
        m=lambda a,b,d,q=q:(q*(x+a),y-d,z+b); jo_loft(m,[jo_rr(0,0,s[0]*.45,s[2]*.5,.05,-s[1]*.62,4),jo_rr(0,0,s[0]*.85,s[2]*.86,.05,-s[1]*.42,4),jo_rr(0,0,s[0],s[2],.045,-s[1]*.05,4),jo_rr(0,0,s[0],s[2],.045,s[1]*.45,4),jo_rr(0,0,s[0]-.02,s[2]-.02,.038,s[1]*.5,4),jo_rr(0,0,s[0]-.028,s[2]-.028,.034,s[1]*.42,4)],mat)
        k=jo_loft(m,[jo_rr(0,0,s[0]*.45,s[2]*.5,.05,-s[1]*.62,4)],mat); k.data.flip_normals(); jo_loft(m,[jo_rr(0,0,s[0]-.034,s[2]-.034,.032,s[1]*.44,4)],'silver')
    both((x-.10,y+.01,z-s[2]*.30),(.15,.05,.040),'black',.012,seg=1)
def jo_steps(x,y0,y1,z,w=.18):
    """running board with a grip strip and brackets"""
    both((x,(y0+y1)/2,z),(w,y0-y1,.045),'black',.016); LAY[0]='fine'; both((x+.01,(y0+y1)/2,z+.024),(w*.6,(y0-y1)*.92,.008),'steel',.003,seg=1); [both((x-.10,y,z+.03),(.12,.05,.04),'dark',.006,seg=1) for y in(y0-.2,y1+.2)]; LAY[0]='body'
def jo_wraps(sd,yf,cz,h,y=.085,w=.10,mat='amber'):
    for m in sd: jo_btn(m,yf-y,cz,w,h,.015,-.01,.014,mat,.008)
def jo_rim(R,W,rim,style,m):
    """wheel centres of the family. jo6: six broad flat spokes. jo10: five pairs of slim spokes"""
    n=6 if style=='jo6' else 5
    def spoke(t,h0,h1,x0,x1,r0,r1):
        e=lambda r,q,x:(x,r*math.cos(t)-q*math.sin(t),r*math.sin(t)+q*math.cos(t)); v=[]
        for r,h,x in((r0,h0,x0),((r0+r1)*.5,(h0+h1)*.47,(x0+x1)*.5+.012),(r1*.93,h1,x1),(r1,h1*1.25,x1-.008)): v+=[e(r,-h,x-.050),e(r,-h,x-.008),e(r,-h*.70,x),e(r,h*.70,x),e(r,h,x-.008),e(r,h,x-.050)]
        add(v,[(k*6+i,k*6+(i+1)%6,(k+1)*6+(i+1)%6,(k+1)*6+i) for k in range(3) for i in range(6)]+[tuple(range(6)),tuple(range(23,17,-1))],m,ang=35)
    ro=rim-.016
    for i in range(n):
        t=2*math.pi*i/n
        if style=='jo6': spoke(t,.040,.040,.26*W,.36*W,.045,ro)
        else: [spoke(t+s*.17,.017,.020,.27*W,.37*W,.050,ro) for s in(-1,1)]
    cyl((.05*W,0,0),(.27*W,0,0),.082,m,20,.076,.006)
def jo_wins(bz,tz,f0,f1,b0,b1,ft,ys):
    """side windows given by their y at the foot and at the top"""
    u=lambda y,v:(y-(b0+(b1-b0)*v))/((f0+(f1-f0)*v)-(b0+(b1-b0)*v)); return [(u(a,.085),u(b,.085),u(A,1-ft),u(B,1-ft)) for a,b,A,B in ys]
def suv():
    """Joyota Kumado: the family long one. Dark cladding, body colour bumpers, six spoke alloys, roof rack, covered spare on the tail"""
    z0=.60; F=1.32; B=-1.48; top=.99; r=.56; hw=.905; yf,yr=2.215,-2.335
    low=[(2.17,.62),(yf,.66),(yf,1.10),(2.17,1.155),(1.95,1.170),(.66,1.205),(-2.27,1.19),(yr,1.15),(yr,.66),(-2.30,z0)]+jo_arch(B,r,top,z0)[::-1]+[(B+r+.06,.50),(F-r-.06,.50)]+jo_arch(F,r,top,z0)[::-1]
    sh=jo_shape(hw,.50,1.065,1.19,yf,yr); FM,RM,SD=jo_maps(sh,hw,yf,yr)
    o=jo_hull(low,hw,.024,sh,(.62,.70,.80,.92,1.015,1.065,1.13),(-2.18,-2.05,-1.9,-.78,-.42,.10,.60,1.7,1.82,1.94,2.04,2.12)); tub(o,.80,.60,-2.24,.64,B+r+.05,top+.05)
    box((0,1.36,.72),(1.36,1.26,.44),'dark',.02); box((0,B-.02,.72),(1.36,1.24,.44),'dark',.02)
    jo_flare(SD,F,r,top,z0,.060); jo_flare(SD,B,r,top,z0,.060); jo_steps(.93,.66,-.82,.43)
    for m in SD: jo_btn(m,-.08,.625,1.36,.13,.03,-.01,.028,'black',.012); jo_btn(m,-.08,.720,1.30,.018,.006,.0,.012,'silver',.005)
    zt=lambda y:1.205-.035*(y-.66)/1.29; jo_bonnet(sh,hw,zt,2.10,.70,.765,.022); both((.52,1.20,1.236),(.13,.30,.012),'black',.005,(-.035,0,0),seg=1)
    LAY[0]='fine'; [both((.52,1.10+i*.05,1.243-.0014*i),(.11,.016,.008),'dark',0) for i in range(5)]
    jo_seam(SD,[(.60,1.17),(.60,.70)]); jo_seam(SD,[(-.42,1.17),(-.42,.70)]); jo_seam(SD,[(-1.05,1.17),(-1.05,1.08)]); jo_seam(SD,[(.60,.70),(-.80,.70)]); jo_seam([SD[0]],[(-1.80,1.13),(-1.63,1.13),(-1.63,1.08),(-1.80,1.08),(-1.80,1.13)],.006)
    jo_handle(SD,-.28,1.015); jo_handle(SD,-.91,1.045); LAY[0]='body'
    bz,tz=1.19,1.80; f0,f1=.62,.14; b0,b1=-2.30,-2.20; w0,w1=.868,.755; ft=.08
    S,G,K=jo_house(bz,tz,f0,f1,b0,b1,w0,w1,jo_wins(bz,tz,f0,f1,b0,b1,ft,[(-2.17,-1.10,-2.09,-1.10),(-1.00,-.46,-1.00,-.46),(-.37,.46,-.37,.06)]),[(.085,.915,.10,.90)],ft=ft)
    inside('suv',.80,f0,b0,.64,1.19,w1,tz,f1,b1,'leather',[(-.12,2),(-.60,'bench')],[(.50,-.40),(-.44,-.84)],rear=(-.88,b0+.08,top+.05)); jo_roof(tz,f1,b1,w1,.060,.05)
    # roof rack with a box, a can and a light bar
    Z=1.93
    for x in(.60,-.60): tube([(x,-.05,Z-.05),(x,-.12,Z),(x,-1.98,Z),(x,-2.05,Z-.05)],.017,'black',7)
    for y in np.linspace(-.15,-1.95,7): cyl((-.60,y,Z),(.60,y,Z),.012,'black',6)
    for y in(-.15,-1.05,-1.95): both((.61,y,1.875),(.035,.07,.10),'black',.008,seg=1)
    box((.24,-1.35,2.02),(.62,.90,.17),'black',.05,seg=3); box((-.36,-1.62,2.00),(.30,.42,.13),'can',.03); box((-.36,-1.05,1.985),(.40,.50,.10),'canvas',.045,seg=3); [box((.24+x,-1.35,2.02),(.03,.915,.185),'steel',.01,seg=1) for x in(-.2,.2)]
    box((0,.02,1.945),(1.12,.075,.080),'black',.02); [box((x,.060,1.945),(.095,.014,.055),'bar',.004,seg=1) for x in np.linspace(-.49,.49,10)]
    # face
    jo_face(FM,.965,1.60,.285,'rimd','silver',3,.31,'square2',.150); jo_wraps(SD,yf,.965,.17)
    jo_nose(2.415,.52,.80,.945,'paint',.24); prism([(2.30,.555),(2.424,.575),(2.424,.715),(2.30,.735)],-.50,.50,'black',.022); 
    LAY[0]='fine'; [box((0,2.426,z),(.92,.012,.016),'steel',.003,seg=1) for z in(.605,.645,.685)]; hook(.36,2.40,.52); hook(.46,-2.50,.55,'red',-1); LAY[0]='body'
    for s in(-1,1): box((s*.70,2.365,.655),(.20,.07,.13),'dark',.03,(0,0,-s*.19)); box((s*.70,2.392,.655),(.13,.03,.075),'lamp',.02,(0,0,-s*.19))
    prism([(2.17,.42),(2.36,.49),(2.34,.54),(1.90,.46)],-.62,.62,'silver',.012)
    # tail: door with a covered spare, upright lamps, plate
    prism([(-2.30,.53),(-2.46,.55),(-2.49,.62),(-2.49,.72),(-2.45,.775),(-2.30,.78)],-.945,.945,'paint',.026,lambda x,y,z:(x,y+.11*(abs(x)/.945)**2.6,z),3,xs=10); box((0,-2.490,.66),(1.10,.025,.10),'black',.010,seg=1); 
    [jo_tail(RM,s*.775,.965,.135,.33,[('tail',.44),('amber',.28),('rev',.28)]) for s in(-1,1)]
    LAY[0]='fine'; jo_seam([RM],[(-.68,1.17),(-.68,.79)]); jo_seam([RM],[(.68,1.17),(.68,.79)]); box((-.52,-2.335,1.07),(.14,.035,.035),'black',.012,seg=1); LAY[0]='body'
    x,z=.10,1.00; cyl((x,-2.30,z),(x,-2.36,z),.13,'dark',14); q=lambda a,b,d:(x+a,-2.36-d,z+b)
    jo_loft(q,[jo_rr(0,0,2*g,2*g,g,d,10) for g,d in((.33,0),(.385,.015),(.405,.05),(.405,.17),(.392,.20),(.362,.215),(.30,.215),(.285,.205))],'black'); jo_loft(q,[jo_rr(0,0,2*g,2*g,g,d,10) for g,d in((.288,.204),(.270,.216))],'paint'); jo_text(q,'JOYOTA',0,-.085,.42,'white',.214,.224); jo_badge(q,0,.085,.17,.214)
    jo_plate(RM,-.50,.86); jo_mirror(1.01,.50,1.285); under(F,B,.60,-1,(-.62,-2.50))
    LAY[0]='fine'; both((.80,B-.62,.52),(.25,.018,.24),'rubber',.004); both((.80,F-.62,.50),(.22,.018,.18),'rubber',.004); LAY[0]='body'; both((.40,0,.50),(.09,4.2,.12),'dark',.01)
    return dict(R=.415,W=.285,rim=.225,style='jo6',track=1.60,F=F,B=B,hub=.415,com=.775,spare=None)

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
JI_RIMM=dict(ji_claw='ji_gun',ji_daisy='rimw',ji_rally='ji_gold',ji_swirl='rim',ji_yama='ji_gun')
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
    elif style=='ji_yama':    # own: seven bright forked blades over a dark barrel, a turned lip and a cap
        ji_spokes(7,W,'ji_alloy',.050,rim*.70,.021,.026,.27,.365,.12); ji_spokes(7,W,'ji_alloy',rim*.60,r,.013,.012,.36,.385,.11,.17); ji_spokes(7,W,'ji_alloy',rim*.60,r,.013,.012,.36,.385,.11,-.17)
        cyl((.385*W,0,0),(.425*W,0,0),rim+.002,'ji_alloy',28,rim-.006,cap=False); cyl((.425*W,0,0),(.385*W,0,0),rim-.006,'ji_alloy',28,rim-.016,cap=False); cyl((.24*W,0,0),(.335*W,0,0),.060,'ji_alloy',22,.050,.003); cyl((.335*W,0,0),(.350*W,0,0),.036,'ji_frog',20,.030)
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
    """Joyota Ganseki: tall work wagon. White roof and face, one round lamp a side, steel wheels, platform with the spare, barn doors"""
    z0=.62; F=1.30; B=-1.43; top=1.04; r=.53; hw=.835; yf,yr=2.055,-2.240
    low=[(2.01,.64),(yf,.70),(yf,1.135),(2.01,1.19),(1.86,1.205),(.76,1.245),(-2.18,1.225),(yr,1.19),(yr,.70),(-2.20,z0)]+jo_arch(B,r,top,z0)[::-1]+[(B+r+.06,.52),(F-r-.06,.52)]+jo_arch(F,r,top,z0)[::-1]
    sh=jo_shape(hw,.52,1.115,1.225,yf,yr,.075,.045,.05,.026,.025); FM,RM,SD=jo_maps(sh,hw,yf,yr)
    o=jo_hull(low,hw,.026,sh,(.64,.74,.84,.95,1.065,1.115,1.17),(-2.1,-1.9,-.90,-.18,.25,.70,1.6,1.72,1.85,1.96)); tub(o,.735,.70,-2.16,.66,B+r+.05,top+.05); box((0,1.37,.74),(1.26,1.10,.42),'dark',.02); box((0,B-.02,.74),(1.26,1.16,.42),'dark',.02)
    jo_flare(SD,F,r,top,z0,.070,'black',.055); jo_flare(SD,B,r,top,z0,.070,'black',.055)
    zt=lambda y:1.245-.040*(y-.76)/1.10; jo_bonnet(sh,hw,zt,1.95,.80,.66,.045)
    LAY[0]='fine'; both((.56,1.88,1.225),(.035,.10,.03),'steel',.008,seg=1); both((.20,.98,1.290),(.18,.22,.010),'black',.004,(-.036,0,0),seg=1); [both((.20,.91+i*.045,1.297-.0016*i),(.16,.014,.008),'dark',0) for i in range(4)]
    for y in(.70,-.18,-.98): jo_seam(SD,[(y,1.20),(y,.68 if y>-.5 else 1.10)])
    jo_seam(SD,[(.70,.68),(-.80,.68)]); jo_handle(SD,-.04,1.055,'chrome'); jo_handle(SD,-.85,1.080,'chrome'); [[both((sh(hw,y,z)[0]+.008,y,z),(.026,.05,.055),'paint',.008,seg=1) for z in(.80,1.06)] for y in(.655,-.225)]; jo_seam([SD[0]],[(-1.80,1.15),(-1.64,1.15),(-1.64,1.03),(-1.80,1.03),(-1.80,1.15)],.006); LAY[0]='body'
    jo_steps(.835,.66,-.80,.50,.17); both((.72,-.08,.57),(.05,1.30,.10),'dark',.01)
    bz,tz=1.225,1.870; f0,f1=.76,.52; b0,b1=-2.20,-2.15; w0,w1=.800,.745; ft=.085
    jo_house(bz,tz,f0,f1,b0,b1,w0,w1,jo_wins(bz,tz,f0,f1,b0,b1,ft,[(-2.09,-1.03,-2.05,-1.03),(-.94,-.23,-.94,-.23),(-.13,.62,-.13,.44)]),[(.085,.465,.085,.465),(.535,.915,.535,.915)],bow=.035,bul=.008,a=.05,ft=ft)
    inside('wagon',.735,f0,b0,.66,1.225,w1,tz,f1,b1,'canvas2',[(.10,2),(-.60,'bench')],[(.64,-.14),(-.22,-.84)],dx=.34,rear=(-.90,b0+.08,top+.05)); jo_roof(tz,f1,b1,w1,.085,.035,'white',r=.030,rb=.03,p=4)
    LAY[0]='fine'; [box((x,(f1+b1)/2,tz+.086),(.030,2.1,.014),'white',.005,seg=1) for x in(-.4,-.2,0,.2,.4)]; LAY[0]='body'
    # roof platform: legs, chest, sand boards, the spare lying flat, work lamps
    Z=tz+.17
    for x in(.70,-.70): box((x,-.90,Z),(.035,2.45,.045),'black',.012,seg=1); [box((x*1.02,y,tz+.09),(.022,.05,.17),'black',.004,seg=1) for y in(.15,-.90,-1.95)]
    for y in np.linspace(.32,-2.12,9): box((0,y,Z+.008),(1.38,.055,.020),'black',.005,seg=1)
    LAY[0]='fine'; box((0,-1.72,Z+.13),(.98,.48,.22),'steel',.030); [box((x,-1.475,Z+.17),(.05,.02,.07),'black',.004,seg=1) for x in(-.32,.32)]; [box((-.49,-.72,Z+.045+.035*k),(.28,1.05,.032),'yellow',.010,seg=1) for k in(0,1)]; [box((-.49,-.72+q*.16,Z+.098),(.20,.06,.012),'dark',0) for q in range(-3,4)]; LAY[0]='body'
    for x in(-.50,-.17,.17,.50): cyl((x,.30,Z+.07),(x,.375,Z+.07),.062,'black',16,.075); cyl((x,.375,Z+.07),(x,.385,Z+.07),.064,'bar',16)
    # face: white panel, one round lamp a side
    jo_face(FM,.965,1.50,.345,'white','white',4,.27,'round',.150,rad=.04,bh=.46); jo_wraps(SD,yf,1.03,.075,.075,.075)
    for s in(-1,1): box((s*.735,1.62,1.232),(.055,.13,.045),'black',.012,seg=1); box((s*.735,1.69,1.232),(.046,.012,.034),'amber',.004,seg=1)
    # flat channel bumpers with a winch between
    box((0,2.200,.655),(1.72,.10,.175),'black',.022,seg=3); box((0,2.252,.655),(1.62,.02,.085),'dark',.006,seg=1); box((0,2.255,.660),(.50,.05,.13),'steel',.012); box((0,2.284,.660),(.26,.02,.050),'dark',.008,seg=1); both((.44,2.05,.62),(.08,.32,.12),'dark',.01,seg=1)
    tube([(-.60,2.21,.73),(-.60,2.23,.79),(.60,2.23,.79),(.60,2.21,.73)],.020,'black',9)
    LAY[0]='fine'; hook(.62,2.24,.60); hook(.50,-2.35,.58,'red',-1); LAY[0]='body'
    prism([(-2.24,.585),(-2.36,.585),(-2.36,.735),(-2.24,.735)],-.86,.86,'black',.018,xs=1); both((.45,-2.15,.62),(.08,.25,.10),'dark',.01,seg=1)
    # tail: barn doors, big letters, stacked round lamps
    for s in(-1,1):
        jo_btn(RM,s*.730,.93,.125,.36,.03,-.01,.016,'black')
        for z,g,mt in((1.035,.047,'tail'),(.930,.043,'amber'),(.832,.040,'rev')): cyl((s*.730,RM(.73,z,.0)[1],z),(s*.730,RM(.73,z,.034)[1],z),g+.006,'black',16,g+.003); cyl((s*.730,RM(.73,z,.02)[1],z),(s*.730,RM(.73,z,.042)[1],z),g,mt,16,g*.80)
    jo_text(RM,'JOYOTA',0,1.085,1.02,'white',.0,.016,2,.10); jo_badge(RM,.38,.905,.15,.0); jo_plate(RM,-.36,.87)
    LAY[0]='fine'; jo_seam([RM],[(0,1.21),(0,.76)]); [jo_seam([RM],[(s*.645,1.21),(s*.645,.76)]) for s in(-1,1)]; [[box((s*.645,-2.252,z),(.07,.03,.05),'paint',.010,seg=1) for z in(.80,1.17)] for s in(-1,1)]; box((.09,-2.262,.93),(.035,.04,.15),'black',.012,seg=1)
    for x in(.62,.34): tube([(x,-2.235,1.30),(x,-2.285,1.34),(x,-2.225,1.93),(x,-2.10,2.04)],.014,'black',6)
    [cyl((.62,-2.285+.10*(z-1.34),z),(.34,-2.285+.10*(z-1.34),z),.012,'black',6) for z in(1.40,1.60,1.80)]
    for s in(-1,1): box((s*.76,B-r-.06,.52),(.20,.016,.22),'rubber',.004,seg=1); box((s*.76,F-r-.05,.52),(.20,.016,.18),'rubber',.004,seg=1)
    LAY[0]='body'; tube([(.830,1.12,1.10),(.875,1.02,1.20),(.868,.82,1.28),(.795,.555,1.86),(.795,.53,2.00)],.034,'black',10); box((.795,.55,2.04),(.095,.13,.13),'black',.030); jo_mirror(.965,.64,1.42,(.15,.08,.23))
    both((.38,-.05,.54),(.09,4.2,.12),'dark',.01); under(F,B,.62,-1,(-.60,-2.34),.38)
    return dict(R=.42,W=.235,rim=.215,style='holes',track=1.52,F=F,B=B,hub=.42,com=.80,spare=((.24,-.72,Z+.135),'f'))

def heavy():
    """Joyota Omoni: long work truck. Tall face with stacked lamps, bull bar, extended cab, wooden flat bed, lamp rack"""
    z0=.74; F=1.62; B=-1.90; top=1.20; r=.62; hw=.925; cabB=-1.02; yf=2.515
    low=[(2.47,.76),(yf,.80),(yf,1.325),(2.45,1.375),(2.24,1.385),(.97,1.415),(cabB,1.415),(cabB,.62),(F-r-.06,.62)]+jo_arch(F,r,top,z0)[::-1]
    sh0=jo_shape(hw,.62,1.285,1.41,yf,-9,.09,0,.07,.030,.033); sh=sh0; FM,_,SD=jo_maps(sh,hw,yf,cabB); RM=lambda a,b,d:(a,cabB-d,b)
    o=jo_hull(low,hw,.030,sh,(.76,.88,1.0,1.12,1.235,1.285,1.35),(-.80,-.40,-.12,.40,.90,1.98,2.12,2.26,2.38,2.46)); tub(o,.825,.92,cabB+.05,.76); box((0,1.66,.88),(1.42,1.30,.46),'dark',.02); jo_flare(SD,F,r,top,z0,.100,'black',.090)
    zt=lambda y:1.415-.030*(y-.97)/1.27; jo_bonnet(sh,hw,zt,2.39,1.00,.775,.050); 
    LAY[0]='fine'; both((.20,1.22,1.462),(.16,.24,.012),'black',.004,(-.024,0,0),seg=1); [both((.20,1.13+i*.045,1.470),(.14,.014,.008),'dark',0) for i in range(5)]
    for y in(.90,-.12): jo_seam(SD,[(y,1.39),(y,.80)])
    jo_seam(SD,[(.90,.80),(-.12,.80)]); jo_seam(SD,[(-.82,1.39),(-.82,.80)]); jo_seam(SD,[(-.12,.80),(-.82,.80)]); jo_handle(SD,.06,1.225); LAY[0]='body'
    for m in SD: jo_btn(m,-.05,.700,1.80,.10,.02,-.01,.020,'black',.010)
    jo_steps(.91,.76,-.84,.60,.20); both((.80,-.04,.68),(.05,1.50,.14),'dark',.01)
    bz,tz=1.41,2.030; f0,f1=.95,.42; b0,b1=-1.00,-.93; w0,w1=.888,.775; ft=.09
    jo_house(bz,tz,f0,f1,b0,b1,w0,w1,jo_wins(bz,tz,f0,f1,b0,b1,ft,[(-.78,-.20,-.74,-.20),(-.06,.79,-.06,.33)]),[(.12,.88,.13,.87)],bow=.055,ft=ft)
    inside('heavy',.825,f0,b0,.76,1.41,w1,tz,f1,b1,'leather2',[(.26,2),(-.52,'bench')],[(.82,-.08)],dx=.38); jo_roof(tz,f1,b1,w1,.075,.055)
    box((0,f1+.115,tz-.004),(1.40,.17,.030),'black',.013,(.14,0,0)); 
    for x in(-.56,-.28,0,.28,.56): box((x,f1-.10,tz+.078-.03*x*x),(.12,.08,.040),'black',.016,seg=2); box((x,f1-.058,tz+.080-.03*x*x),(.085,.012,.022),'amber',.004,seg=1)
    # face, steel front with a bull bar
    jo_face(FM,1.105,1.66,.405,'paint','chrome',3,.26,'stack',.185,rad=.055,bh=.44,fd=.055); jo_wraps(SD,yf,1.105,.25,.095,.10)
    prism([(2.46,.60),(2.72,.66),(2.76,.72),(2.76,.86),(2.70,.93),(2.46,.93)],-1.0,1.0,'black',.026,lambda x,y,z:(x,y-.24*max(0,(abs(x)-.40)/.60)**1.6,z+.09*max(0,(abs(x)-.55)/.45)*(1 if z<.7 else 0)),3,xs=12)
    box((0,2.758,.79),(.56,.035,.120),'steel',.008); box((0,2.780,.79),(.30,.03,.050),'dark',.010,seg=1); cyl((-.13,2.775,.79),(.13,2.775,.79),.022,'steel',8); 
    for s in(-1,1): box((s*.73,2.640,.80),(.19,.07,.12),'dark',.03,(0,0,-s*.34)); box((s*.735,2.672,.80),(.13,.03,.075),'lamp',.02,(0,0,-s*.34))
    tube([(-.50,2.66,.92),(-.48,2.70,1.02),(-.46,2.70,1.40),(-.42,2.70,1.44),(.42,2.70,1.44),(.46,2.70,1.40),(.48,2.70,1.02),(.50,2.66,.92)],.028,'black',10); prism([(2.44,.50),(2.62,.60),(2.38,.64),(2.05,.54)],-.62,.62,'steel',.01)
    for x in(-.30,.30): cyl((x,2.71,1.53),(x,2.78,1.53),.072,'black',18,.087); cyl((x,2.78,1.53),(x,2.79,1.53),.074,'bar',18)
    LAY[0]='fine'; hook(.44,2.74,.68); hook(.55,-3.17,.72,'red',-1); LAY[0]='body'
    # flat bed: frame, planks, headboard, drop sides
    bf,bb=-1.12,-3.14; bt=1.165
    both((.44,-.55,.86),(.10,5.1,.17),'dark',.01); [box((0,y,1.05),(l,.08,.11),'dark',.01,seg=1) for y,l in((bf-.15,1.80),(-1.72,1.20),(-2.12,1.20),(bb+.15,1.80))]
    box((0,(bf+bb)/2,bt-.045),(1.94,bf-bb,.050),'steel',.008,seg=1)
    for x in np.linspace(-.84,.84,9): box((x,(bf+bb)/2,bt-.008),(.195,bf-bb-.05,.028),'wood',.005,seg=1)
    for s in(-1,1):
        box((s*.955,(bf+bb)/2,bt+.10),(.035,bf-bb,.270),'paint',.012); [box((s*.972,(bf+bb)/2,bt+z),(.022,bf-bb-.10,.050),'paint',.010) for z in(.045,.145)]; [box((s*.980,y,bt+.10),(.022,.06,.275),'black',.006,seg=1) for y in np.linspace(bf-.08,bb+.08,4)]; box((s*.955,(bf+bb)/2,bt+.24),(.050,bf-bb,.025),'black',.008,seg=1)
    TM=lambda a,b,d:(a,bb+.001-d,b); box((0,bb+.018,bt+.10),(1.88,.035,.290),'paint',.014); jo_text(TM,'JOYOTA',0,bt+.10,1.18,'white',-.004,.014,2,.145); jo_badge(TM,.80,bt+.10,.17,-.004); [box((x,bb-.006,bt+.215),(.16,.03,.03),'black',.010,seg=1) for x in(-.75,.68)]; box((0,bf-.02,bt+.10),(1.88,.04,.27),'black',.010,seg=1)
    for x in(-.90,-.30,.30,.90): box((x,bf-.02,bt+.46),(.05,.05,.92),'black',.010,seg=1)
    for z in(bt+.50,bt+.90): box((0,bf-.02,z),(1.85,.05,.05),'black',.010,seg=1)
    LAY[0]='fine'; [box((0,bf-.02,z),(1.80,.012,.020),'black',0) for z in np.linspace(bt+.30,bt+.82,7)]; LAY[0]='body'
    box((0,bf-.01,bt+.965),(1.30,.075,.080),'black',.018); [box((x,bf+.032,bt+.965),(.11,.02,.058),'bar',.004,seg=1) for x in np.linspace(-.58,.58,10)]; both((.80,bf-.02,bt+.955),(.09,.09,.09),'amber',.030)
    # tail lamps on a bar, mud guards, twin stacks
    LM=lambda a,b,d:(a,bb-.08-d,b); box((0,bb-.03,.86),(1.86,.10,.15),'black',.020); 
    for s in(-1,1): jo_btn(LM,s*.80,.862,.18,.105,.018,-.004,.018,'tail'); jo_btn(LM,s*.63,.862,.12,.105,.018,-.004,.018,'amber'); jo_btn(LM,s*.49,.862,.11,.105,.018,-.004,.018,'rev')
    jo_plate(LM,0,.862)
    LAY[0]='fine'
    for s in(-1,1): box((s*.82,B-.72,.80),(.30,.018,.56),'rubber',.004,seg=1); box((s*.84,F-r-.07,.62),(.26,.018,.22),'rubber',.004,seg=1)
    LAY[0]='body'
    for s in(-1,1): cyl((s*.84,-1.075,.80),(s*.84,-1.075,2.24),.040,'steel',12); cyl((s*.84,-1.075,1.35),(s*.84,-1.075,1.86),.057,'chrome',16); cyl((s*.84,-1.075,2.23),(s*.84,-1.145,2.33),.040,'steel',12)
    both((.72,-1.05,.86),(.40,.20,.36),'steel',.05); box((-.62,-1.42,.86),(.42,.24,.30),'black',.02,seg=1)
    jo_mirror(1.080,.82,1.62,(.17,.11,.30)); under(F,B,.70,-1,(-.60,-2.7),.46)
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

# ---- the player's own car, drawn after our own family: every line below is a shape of this game
M['ji_hide']=(.205,.150,.098,.50,0,10,0); M['ji_hide2']=(.120,.085,.056,.54,0,10,0); M['ji_thread']=(.50,.40,.27,.70,0,12,0); M['ji_wood']=(.115,.050,.022,.22,0,0,0); M['ji_lcd']=(.030,.070,.085,.10,0,11,0); M['ji_soft']=(.052,.048,.044,.72,0,12,0); M['ji_card']=(.150,.130,.108,.78,0,12,0); M['ji_alloy']=(.50,.51,.53,.30,.85,0,1); MI[:]=list(M)
def ji_s(t): t=ji_c(t); return t*t*(3-2*t)
def ji_pad(M_,w,l,th,bol,mat,nu=13,nv=7,rib=.004,roll=.10,thread=True):
    """a padded panel: u across, v along, raised sides (bol), soft edges, ribs across the middle and two lines of thread"""
    def h(u,v):
        e=min(1,(1-abs(u))/.16,v/roll,(1-v)/roll); e=math.sqrt(max(0,1-(1-ji_c(e))**2)); a=abs(u); s=ji_s((a-.50)/.26)
        return (th+bol*s*(1-.35*ji_s((a-.82)/.18))-(1-s)*rib*abs(math.cos(v*math.pi*5))-.006*math.exp(-((a-.52)/.03)**2))*e
    U=[-1,-.95,-.82,-.62,-.50,.50,.62,.82,.95,1]; V=[0,roll*.25,roll,.30,.50,.70,1-roll,1-roll*.25,1]
    P=lambda u,v,d=0:(u*w/2,v*l,h(u,v)+d); n=len(U); add([P(u,v) for v in V for u in U],[(j*n+i,j*n+i+1,(j+1)*n+i+1,(j+1)*n+i) for j in range(len(V)-1) for i in range(n-1)],mat,ang=70,xf=M_)
    face=lambda o:(o.data.flip_normals() if sum(((f.normal@(M_.to_3x3()@UZ))*f.area for f in o.data.polygons))<0 else None)
    face(PARTS[-1])
    if thread:
        for s in(-1,1): q=[(s*(.565+d),v) for v in V[2:-2] for d in(-.012,.012)]; add([P(a,b,.0022) for a,b in q],[(2*i,2*i+1,2*i+3,2*i+2) for i in range(len(q)//2-1)],'ji_thread',xf=M_); face(PARTS[-1])
def ji_chair(x,y,z,w,lean=.24,h=.60,bol=.045,mat='ji_hide',head=True,back='ji_soft',thread=True):
    """an armchair of a seat; z: top of the cushion, y: its middle"""
    C=Matrix.Translation((x,y-.25,z-.10))@Matrix.Rotation(.10,4,'X'); ji_pad(C,w,.52,.10,bol,mat,thread=thread); lbox(C,(0,.25,-.035),(w*.94,.48,.09),mat,.03,1)
    Q=Matrix.Translation((x,y-.24,z-.02))@Matrix.Rotation(lean,4,'X')@Matrix.Rotation(math.pi/2,4,'X')@Matrix.Rotation(math.pi,4,'Z')@Matrix.Rotation(math.pi,4,'Z'); ji_pad(Q@Matrix.Rotation(math.pi,4,'Y')@Matrix.Translation((0,0,.0)),w,h,.075,bol,mat,thread=thread)
    R=Matrix.Translation((x,y-.24,z-.02))@Matrix.Rotation(lean,4,'X'); lbox(R,(0,-.035,h*.49),(w*.93,.075,h*.94),back,.03,1); lbox(R,(0,-.080,h*.36),(w*.66,.02,h*.42),back,0)
    if head:
        lbox(R,(0,.012,h+.125),(.27,.105,.18),mat,.040,2)
        for s in(-1,1): cyl(R@Vector((s*.065,.0,h-.03)),R@Vector((s*.065,.0,h+.07)),.007,'chrome',5)
def ji_vent(x,y,z,w=.12,h=.07):
    box((x,y,z),(w,.03,h),'black',.012,seg=1); box((x,y-.010,z),(w-.022,.016,h-.022),'dark',0); [box((x,y-.017,z+k*(h-.026)/4),(w-.022,.012,.004),'silver',.0,(.35,0,0)) for k in(-1.4,0,1.4)]; box((x,y-.021,z),(.010,.010,h-.03),'silver',.003,seg=1)
def ji_dial(x,y,z,r,a):
    """a round instrument: ring, face, marks and a needle"""
    cyl((x,y,z),(x,y-.012,z),r*1.10,'chrome',14,r*1.06); cyl((x,y-.006,z),(x,y-.0125,z),r*.98,'ji_lcd',14)
    for i in range(9): t=math.radians(225-i*33.75); box((x+math.cos(t)*r*.84,y-.0135,z+math.sin(t)*r*.84),(r*.18,.001,r*.05),'white',0,(0,-t,0))
    box((x+math.cos(a)*r*.36,y-.0145,z+math.sin(a)*r*.36),(r*.80,.0015,r*.055),'red',0,(0,-a,0)); cyl((x,y-.012,z),(x,y-.018,z),r*.12,'black',8)
def ji_cockpit(name,hw,f0,b0,floor,belt,w1,tz,f1,b1,dx=.37):
    """the cabin of the own car: driver's place, leather seats, a second row in three parts and a third row folded into the floor"""
    LAY[0]='fine'; W=hw*2-.02; c=tz-.86; X=-dx; bow=lambda x,y,z:(x,y-.035*(x/hw)**2,z-.012*(x/hw)**2)
    prism([(f0+.02,belt-.02),(f0-.10,belt+.018),(f0-.26,belt+.030),(f0-.385,belt+.012),(f0-.410,belt-.020),(f0-.400,belt-.055),(f0-.18,belt-.055)],-W/2,W/2,'ji_soft',.012,bow,2,xs=6)                       # soft top with a rounded edge
    prism([(f0-.10,belt-.05),(f0-.388,belt-.05),(f0-.392,belt-.100),(f0-.380,belt-.104),(f0-.10,belt-.104)],-W/2,W/2,'ji_wood',0,bow,1,xs=6); prism([(f0-.10,belt-.104),(f0-.394,belt-.104),(f0-.394,belt-.112),(f0-.10,belt-.112)],-W/2,W/2,'silver',0,bow,1,xs=6)
    prism([(f0-.05,belt-.110),(f0-.380,belt-.110),(f0-.372,belt-.180),(f0-.300,belt-.330),(f0-.05,belt-.330)],-W/2,W/2,'ji_card',.016,bow,1,xs=6)
    # instruments under their own hood
    prism([(f0-.24,belt+.010),(f0-.24,belt+.080),(f0-.30,belt+.098),(f0-.445,belt+.092),(f0-.452,belt+.082),(f0-.30,belt+.084),(f0-.30,belt+.010)],X-.20,X+.20,'ji_soft',.010,lambda x,y,z:(x,y+.03*((x-X)/.20)**2,z-(.050 if z>belt+.05 else 0)*abs((x-X)/.20)**3),1,xs=8)
    y=f0-.395; box((X,y+.012,belt+.012),(.37,.020,.135),'black',.02,seg=2); ji_dial(X-.098,y,belt+.014,.054,math.radians(235)); ji_dial(X+.098,y,belt+.014,.054,math.radians(228)); box((X,y-.001,belt+.022),(.066,.008,.072),'ji_lcd',.006,seg=1); [box((X+k*.018,y-.003,belt-.040),(.010,.004,.008),'amber' if k else 'red',.0) for k in(-1,0,1)]
    # middle: screen, climate knobs, vents
    prism([(f0-.30,belt+.070),(f0-.405,belt+.066),(f0-.425,belt-.120),(f0-.400,belt-.330),(f0-.30,belt-.330)],-.155,.155,'ji_soft',.014,None,2); box((0,f0-.418,belt-.010),(.275,.018,.148),'black',.010,(-.09,0,0),seg=2); box((0,f0-.4275,belt-.008),(.236,.004,.116),'ji_lcd',.002,(-.09,0,0),seg=1)
    for i,(a,b) in enumerate(((-.07,.026),(.045,.020),(.045,-.004),(.045,-.028))): box((a,f0-.431,belt-.008+b*(1 if i else 0)),((.075,.002,.080) if i==0 else (.10,.002,.010)),'blue' if i==0 else 'silver',0,(-.09,0,0))
    [ji_vent(s*.078,f0-.424,belt-.130,.135,.062) for s in(-1,1)]; [ji_vent(s*(hw-.115),f0-.418,belt-.070,.125,.085) for s in(-1,1)]
    for s in(-1,0,1): cyl((s*.090,f0-.410,belt-.215),(s*.090,f0-.440,belt-.217),.027,'chrome',16,.024); cyl((s*.090,f0-.438,belt-.217),(s*.090,f0-.444,belt-.217),.020,'black',14); box((s*.090,f0-.446,belt-.205),(.003,.002,.014),'white',0)
    [box((k*.032,f0-.412,belt-.268),(.024,.012,.014),'black',0) for k in(-3,-2,-1,0,1,2,3)]
    # passenger side: glove box and handle; clock on the wood
    box((dx+.03,f0-.366,belt-.222),(.40,.014,.150),'ji_card',.010,(.30,0,0),seg=1); box((dx+.03,f0-.386,belt-.165),(.10,.012,.018),'silver',.005,seg=1); tube([(hw-.10,f0-.12,tz-.10),(hw-.115,f0-.24,tz-.13)],.012,'ji_soft',6)
    hy,hz=f0-.565,belt+.020; HELM[name]=(X,hy,hz); cyl((X,f0-.30,belt-.120),(X,hy+.030,hz-.018),.040,'ji_soft',12,.032); [tube([(X,f0-.46,belt-.030),(X+s*.10,f0-.475,belt-.012),(X+s*.175,f0-.480,belt-.004)],.0075,'black',5) for s in(-1,1)]
    # tunnel: gear lever in its gate, transfer lever, cups, handbrake, armrest
    r1=-.10; ce=r1-.33; prism([(f0-.34,floor),(f0-.34,floor+.31),(f0-.52,floor+.28),(ce+.24,floor+.27),(ce,floor+.27),(ce,floor)],-.125,.125,'ji_soft',.018); prism([(f0-.42,floor+.302),(f0-.52,floor+.286),(f0-.76,floor+.279),(f0-.76,floor+.272),(f0-.42,floor+.290)],-.090,.090,'ji_wood',.003)
    gy=f0-.555; box((-.030,gy,floor+.290),(.070,.135,.010),'silver',.004,seg=1); box((-.030,gy,floor+.295),(.016,.105,.004),'dark',0); cyl((-.030,gy,floor+.285),(-.030,gy-.030,floor+.395),.0095,'chrome',8); cyl((-.030,gy,floor+.288),(-.030,gy-.008,floor+.330),.030,'ji_hide2',12,.012); ball((-.030,gy-.034,floor+.420),.027,'ji_hide2',12,(1,1.15,1.25)); box((-.030,gy-.036,floor+.4535),(.020,.022,.004),'silver',.002,seg=1)
    box((.055,gy,floor+.288),(.050,.100,.008),'silver',.003,seg=1); cyl((.055,gy,floor+.285),(.055,gy-.018,floor+.355),.008,'chrome',8); cyl((.055,gy,floor+.287),(.055,gy-.006,floor+.315),.022,'ji_hide2',10,.010); ball((.055,gy-.020,floor+.370),.021,'black',10,(1,1,.9))
    for q in(-.045,.045): cyl((q,gy-.150,floor+.272),(q,gy-.150,floor+.284),.038,'chrome',16,.038,cap=False); cyl((q,gy-.150,floor+.270),(q,gy-.150,floor+.2815),.035,'dark',14)
    cyl((-.085,r1+.10,floor+.29),(-.085,r1+.27,floor+.345),.013,'ji_hide2',8); cyl((-.085,r1+.27,floor+.345),(-.085,r1+.30,floor+.354),.012,'chrome',8)
    box((.012,r1-.155,floor+.330),(.180,.330,.110),'ji_hide',.030,seg=3); [box((.012+s*.066,r1-.155,floor+.3862),(.0035,.27,.0015),'ji_thread',0) for s in(-1,1)]
    box((0,(f0+b0)/2,floor+.006),(W,f0-b0-.1,.012),'ji_soft',0); [box((s*dx,f0-.52,floor+.018),(.44,.52,.012),'black',.004,seg=1) for s in(-1,1)]; [box((X+a,f0-.20,floor+.155),(.055+(.05 if a==-.0 else 0),.018,.085),'silver',.005,(-.5,0,0),seg=1) for a in(-.0,.135)]
    for s in(-1,1):
        ji_chair(s*dx,r1,c,.53); box((s*dx,r1,floor+(c-.13-floor)/2),(.40,.42,c-.13-floor),'ji_soft',.02,seg=1); [box((s*dx+q*.24,r1+.02,c-.12),(.02,.40,.09),'ji_soft',.008,seg=1) for q in(-1,1)]
        tube([(s*dx+.18*q,r1-.44,c+.36) for q in(-1,1)],.006,'silver',5)
    r2=-.93
    for x,w in((-dx-.02,.46),(0.02,.27),(dx+.05,.42)): ji_chair(x,r2,c,w,.28,.54,.022 if w>.3 else .006,'ji_hide',True,thread=w>.3)
    box((0,r2,floor+(c-.13-floor)/2),(W-.16,.42,c-.13-floor),'ji_soft',.02,seg=1)
    # third row: two seats folded flat into the load floor
    zf=.965; box((0,(-1.27+b0+.05)/2,zf-.02),(W,-1.27-b0-.05,.05),'ji_soft',.006,seg=1)
    for s in(-1,1): Q=Matrix.Translation((s*.31,-2.17,zf)); ji_pad(Q,.50,.62,.080,.012,'ji_hide2',thread=False); lbox(Q,(0,.68,.035),(.24,.12,.07),'ji_hide2',.025,2); tube([(s*.31-.06,-1.86,zf+.082),(s*.31-.06,-1.86,zf+.10),(s*.31+.06,-1.86,zf+.10),(s*.31+.06,-1.86,zf+.082)],.005,'silver',5)
    # door cards
    for a,b,front in((f0-.26,-.34,1),(-.40,-1.06,0)):
        m=(a+b)/2; L=a-b
        for s in(-1,1):
            x=s*(hw-.010); box((x,m,(belt+floor)/2+.02),(.030,L-.03,belt-floor-.06),'ji_card',.012,seg=1); box((x-s*.014,m,belt-.035),(.030,L-.05,.055),'ji_soft',.014,seg=1); box((x-s*.018,m,belt-.092),(.012,L-.08,.022),'ji_wood',.004,seg=1)
            box((x-s*.016,m-.01,belt-.165),(.022,L*.80,.090),'ji_hide',.009,seg=1); [box((x-s*.0275,m-.01,belt-.165+q*.036),(.0015,L*.74,.003),'ji_thread',0) for q in(-1,1)]
            box((x-s*.040,m-.03,belt-.235),(.075,L*.62,.045),'ji_hide',.018,seg=1); box((x-s*.042,m+L*.16,belt-.2105),(.045,.13,.006),'black',0); [box((x-s*.042,m+L*.16+q*.032,belt-.206),(.018,.020,.006),'silver',0) for q in(-1,1)]
            box((x-s*.024,a-.15,belt-.135),(.020,.110,.026),'silver',.007,seg=1); box((x-s*.030,m-.08,floor+.115),(.045,L*.48,.10),'ji_soft',.012,seg=1)
            if front: cyl((x-s*.012,a-.16,floor+.17),(x-s*.026,a-.16,floor+.17),.078,'silver',14,.076); cyl((x-s*.020,a-.16,floor+.17),(x-s*.0275,a-.16,floor+.17),.070,'black',14)
    for s in(-1,1): box((s*(hw-.008),(-1.10+b0+.10)/2,(belt+.95)/2),(.028,-1.10-b0-.10,belt-.95),'ji_card',.010,seg=1); box((s*(hw+.022),(f0+b0)/2-.02,belt+.004),(.066,f0-b0-.22,.018),'ji_soft',.006,seg=1); box((s*(hw-.030),-1.62,belt-.10),(.03,.62,.07),'ji_hide2',.012,seg=1)
    box((0,b0+.07,belt-.01),(W-.1,.05,.05),'ji_soft',.012,seg=1); box((0,b0+.055,belt-.14),(W-.12,.02,.24),'ji_card',.006,seg=1)
    # roof lining, visors, lamp, mirror, grips
    box((0,(f1+b1)/2,tz-.014),(2*w1-.03,f1-b1-.04,.02),'ji_card',0); both((dx-.01,f1-.11,tz-.040),(.40,.17,.020),'ji_card',.008,(.22,0,0),seg=1); box((0,f1-.13,tz-.040),(.17,.15,.035),'ji_card',.012,seg=1); both((.040,f1-.14,tz-.060),(.050,.045,.006),'white',.002); box((0,f1-.025,tz-.092),(.235,.030,.066),'black',.014,seg=2); box((0,f1-.042,tz-.092),(.212,.003,.048),'chrome',0)
    for s in(-1,1): [tube([(s*(w1-.045),q+.09,tz-.030),(s*(w1-.050),q+.07,tz-.062),(s*(w1-.050),q-.07,tz-.062),(s*(w1-.045),q-.09,tz-.030)],.009,'ji_card',4) for q in(-.25,-.95)]
    LAY[0]='body'
def ji_eye(fn,q):
    """headlamp in layers: seal, dark bowl, two projectors in stepped rings, a row of light blades on top, an amber corner, clear cover"""
    at=lambda u,v:tuple((q[0][c]*(1-u)+q[1][c]*u)*(1-v)+(q[3][c]*(1-u)+q[2][c]*u)*v for c in(0,1))
    for k in(1,-1):
        g=lambda a,b,k=k:fn(k*a,b); Q=lambda u0,u1,v0,v1:[at(u0,v0),at(u1,v0),at(u1,v1),at(u0,v1)]
        ji_on(g,FY,Q(-.045,1.035,-.09,1.09),-.03,.004,'black',6,1); ji_on(g,FY,Q(0,1,0,1),0,.006,'dark',6,1)
        for s in(Q(.02,.98,.0,.07),Q(.02,.98,.72,.78)): ji_on(g,FY,s,0,.020,'ji_gun',6,1)
        for i,(u,r) in enumerate(((.235,.040),(.56,.034))):
            a,b=at(u,.40); ji_disc(g,FY,a,b,r*1.22,r*1.22,.002,.014,'ji_gun',16); ji_disc(g,FY,a,b,r*1.10,r*1.10,.004,.020,'chrome',16); ji_disc(g,FY,a,b,r*.93,r*.93,.004,.0215,'dark',14); ji_disc(g,FY,a,b,r*.82,r*.82,.004,.0245,'lamp',14)
        ji_on(g,FY,Q(.76,.95,.14,.66),0,.016,'chrome',3,1,.003); ji_on(g,FY,Q(.775,.935,.18,.62),0,.0215,'amber',3,1,.003)
        for i in range(9): u=.03+i*.105; ji_on(g,FY,[at(u,.82),at(u+.092,.82),at(u+.098,.955),at(u+.006,.955)],0,.026,'lamp')
        for s in(Q(-.045,1.035,1.0,1.09),Q(-.045,1.035,-.09,.0),Q(-.045,.0,-.09,1.09),Q(1.,1.035,-.09,1.09)): ji_on(g,FY,s,-.01,.034,'black',6 if abs(s[0][0]-s[1][0])>.1 else 1,1,.004)
        LAY[0]='glass'; ji_on(g,FY,Q(0,1,0,1),.028,.031,'glass',6,1); LAY[0]='body'
def ji_indep(track,rear):
    """each wheel on its own arms: diff in the middle, two drive shafts with rubber boots, coil and damper, wishbones"""
    ball((.04 if rear else .12,0,.01),.125,'dark',12,(.85,.95,1.0)); cyl((.04 if rear else .12,0,0),(.04 if rear else .12,.20 if rear else -.20,0),.050,'dark',10); box((0,0,.10),(.62,.09,.06),'black',.02,seg=1)
    for s in(-1,1):
        x=s*(track/2-.16); cyl((s*.17,0,.01),(x,0,0),.021,'steel',10); cyl((s*.20,0,.01),(s*.31,0,.008),.055,'black',10,.030); cyl((x,0,0),(x-s*.10,0,.002),.055,'black',10,.030); cyl((x,0,0),(x+s*.07,0,0),.105,'dark',14); box((x+s*.005,0,.02),(.055,.12,.27),'dark',.02,seg=1)
        for d in(-1,1): cyl((s*.27,d*.20,-.055),(x,d*.02,-.105),.021,'black',7); cyl((s*.33,d*.14,.150),(x,d*.02,.135),.015,'black',7)
        cyl((s*.27,-.23,-.055),(s*.27,.23,-.055),.026,'dark',7); q=x-s*.11; cyl((q,.05,-.085),(q-s*.045,.05,.33),.027,'yellow',9); cyl((q-s*.02,.05,.10),(q-s*.022,.05,.115),.068,'black',12)
        pts=[(q-s*(.02+.025*i/40)+.058*math.cos(i*2*math.pi/9),.05+.058*math.sin(i*2*math.pi/9),.115+.20*i/40) for i in range(41)][::4]; [cyl(a,b,.0095,'ji_gun',3,cap=False) for a,b in zip(pts,pts[1:])]
    tube([(-track/2+.24,-.16,-.02),(-.30,-.24,.02),(.30,-.24,.02),(track/2-.24,-.16,-.02)],.013,'steel',6)
def own():
    """Jitsubishi Yamaneko: the player's own long five-door. Slanted eager face, thin slot between layered lamps, power dome, soft crowned sides, spare wheel in a frog cover"""
    z0=.52; F=1.30; B=-1.48; top=.918; r=.492; hw=.900
    s0=ji_shape(hw,[(.44,.075),(.52,.040),(.60,.020),(.68,.010),(.76,.002),(.84,.0),(.92,.004),(.985,.013),(1.035,.002),(1.09,.010),(1.14,.026),(1.19,.046)],(.955,1.035,1.19),.052,(1.70,2.05,.28,.105),(-1.95,-2.46,.15,.075),.050,.80)
    def sh(x,y,z):
        p=s0(x,y,z); a=abs(x); k=ji_c((z-.97)/.06); f=ji_s((y-.80)/.22)*ji_s((2.03-y)/.45)
        return (p[0],p[1],p[2]+k*f*(.024*ji_s((.56-a)/.13)-.008*math.exp(-((a-.60)/.05)**2)))
    b=ji_Body([(2.00,.58),(2.040,.72),(2.050,.86),(2.030,.965),(1.985,1.025),(1.92,1.062)],[(1.72,1.108),(1.35,1.150),(.80,1.192),(-2.24,1.187)],[(-2.38,1.150),(-2.445,1.03),(-2.460,.84),(-2.440,.66),(-2.40,z0)],ji_arch(B,r,top,z0,17)[::-1]+[(B+r+.05,.45),(F-r-.05,.45)]+ji_arch(F,r,top,z0,17)[::-1],hw,sh)
    o=ji_hull(b.pr,-hw,hw,.036,sh,(.60,.72,.84,.985,1.035,1.09,1.14),(-2.30,-2.12,-1.95,-.40,.80,.90,1.05,1.5,1.72,1.85,1.94),(-.86,-.74,-.57,-.43,0,.43,.57,.74,.86)); tub(o,.765,.70,-2.32,.58,B+r+.05,top+.03); box((0,1.30,.68),(1.30,1.16,.42),'dark',.02); box((0,B,.68),(1.30,1.06,.42),'dark',.02)
    for y in(F,B): ji_flare(b,y,r,top,z0,.034,.085,'paint')
    D=b.deck
    # gaps, doors, handles
    LAY[0]='fine'
    for k in(1,-1): ji_gap(D,UZ,[(k*.800,.80),(k*.800,1.1),(k*.785,1.5),(k*.745,1.80),(k*.728,1.90)])
    for k in(1,-1):
        S=b.side(k); n=SX(k); ji_gap(S,n,[(.62,1.185),(.62,.95),(.60,.75),(.555,.62),(.52,.585),(-.29,.585),(-.32,.62),(-.32,1.185)]); ji_gap(S,n,[(-.335,.585),(-.88,.585),(-.905,.66),(-.945,.78),(-1.02,.90),(-1.09,.99),(-1.12,1.08),(-1.12,1.185)])
        for a in(-.24,-1.03):
            ji_on(S,n,ji_r(a,a+.19,1.052,1.108),-.004,.0025,'dark',2,1); ji_on(S,n,ji_r(a-.005,a+.195,1.086,1.110),.012,.034,'paint',2,1,.007,1); [ji_on(S,n,ji_r(q,q+.030,1.084,1.112),-.004,.031,'silver') for q in(a-.008,a+.168)]
        ji_on(S,n,ji_r(-.90,.78,.462,.560),-.02,.018,'black',7,2,.010); ji_on(S,n,ji_r(-.88,.60,.690,.722),-.01,.012,'paint',7,1,.006,2); ji_on(S,n,ji_r(-.86,.58,.692,.697),0,.0145,'silver',7,1,.001)
        for y in(F+r+.055,): ji_on(S,n,ji_r(y-.01,y+.055,.655,.690),0,.010,'amber',2,1,.003)
    ji_on(b.side(-1),SX(-1),ji_r(-1.90,-1.75,1.02,1.13),-.002,.0025,'dark',2,2); ji_on(b.side(-1),SX(-1),ji_r(-1.895,-1.755,1.025,1.125),0,.004,'paint',2,2,.002)
    LAY[0]='body'
    # side steps with rubber treads
    for k in(1,-1):
        prism([(.70,.395),(.72,.428),(.66,.442),(-.84,.442),(-.90,.428),(-.88,.395)],k*.745,k*.925,'silver',.012,None,2); LAY[0]='fine'; box((k*.850,-.09,.444),(.115,1.40,.008),'black',0); [box((k*(.810+.026*i),-.09,.449),(.010,1.36,.006),'rubber',0) for i in range(4)]; [box((k*.70,y,.455),(.18,.05,.035),'black',.01,seg=1) for y in(.50,-.09,-.70)]; LAY[0]='body'
    # glass house
    bz,tz=1.187,1.742; f0,f1=.80,.13; b0,b1=-2.345,-2.215; w0,w1=.818,.700
    U=lambda y,v:(y-(b0+(b1-b0)*v))/((f0+(f1-f0)*v)-(b0+(b1-b0)*v)); up=lambda ya,yb,mat,ta=0,tb=0:([(U(ya,0),0),(U(yb,0),0),(U(yb+tb,1),1),(U(ya+ta,1),1)],mat)
    ji_house(bz,tz,f0,f1,b0,b1,w0,w1,[(0,1,-.03,.05),(0,1,.935,1.01),up(-2.345,-2.16,'paint',.13,.07),up(-1.21,-1.10,'black',-.02,-.02),up(-.375,-.275,'black',-.02,-.02),(.957,1.0,0,1)],[(0,.085,0,1),(.915,1,0,1),(0,1,.90,1.01),(0,1,-.02,.09)],.105,.060,.022,.045,.94,wip=(.10,.52))
    LAY[0]='fine'
    for k in(1,-1): both_=[(k*(w0+.012),f0-.02),(k*(w0+.012),b0+.16)]; cyl((both_[0][0],both_[0][1],bz+.018),(both_[1][0],both_[1][1],bz+.018),.0075,'silver',7)
    ji_cockpit('own',.765,f0,b0,.58,bz,w1-.01,tz,f1,b1)
    T=ji_roof(tz,f1,b1,w1,.066,.10,.055,'paint',(.035,.045),.026,hb=.052)
    # glass roof hatch, rails, fin, small rear spoiler with a stop lamp
    ji_on(T,UZ,ji_r(-.40,.40,-.42,-.02),-.01,.004,'black',4,3,.003); ji_on(T,UZ,ji_r(-.375,.375,-.395,-.045),0,.0065,'glass',4,3)
    for s in(-1,1):
        tube([(s*.612,-.12,tz+.030),(s*.606,-.22,tz+.082),(s*.600,-1.05,tz+.096),(s*.606,-1.96,tz+.072),(s*.612,-2.06,tz+.026)],.0145,'silver',8); [box((s*.608,y,tz+.055),(.030,.085,.060),'black',.012,seg=1) for y in(-.23,-1.08,-1.95)]
        LAY[0]='fine'; ji_on(T,UZ,[(s*.655,-.02),(s*.664,-.02),(s*.664,-2.15),(s*.655,-2.15)],0,.003,'black',1,6); LAY[0]='body'
    W_=lambda x,y,z:(x,y+.07*(abs(x)/.66)**2.2,z-.020*(abs(x)/.66)**2.2); prism([(b1+.02,tz+.036),(b1-.05,tz+.052),(b1-.15,tz+.040),(b1-.165,tz+.028),(b1-.02,tz+.006)],-.65,.65,'paint',.010,W_,3,xs=12); box((0,b1-.168,tz+.034),(.30,.010,.012),'tail',.003,seg=1); prism([(-1.80,tz+.045),(-1.90,tz+.108),(-1.945,tz+.112),(-1.955,tz+.040)],-.018,.018,'black',.008,lambda x,y,z:(x*(1.5-(z-tz)*8),y,z))
    # face
    ji_slot(b,.370,.892,.950,'chrome'); ji_on(b.front,FY,ji_r(-.365,.365,.915,.926),0,.027,'silver',12,1); ji_eye(b.front,[(.412,.838),(.838,.905),(.872,1.000),(.412,.962)]); ji_frog(b.front,FY,0,.988,.043)
    N=ji_bumper([(1.86,.405),(2.040,.435),(2.115,.530),(2.125,.640),(2.120,.745),(2.070,.812),(1.86,.830)],.900,.33,'paint',.030,.050,14); ji_on(N,FY,[(-.47,.500),(.47,.500),(.56,.672),(-.56,.672)],-.01,.009,'dark',20,3); ji_mouth(N,[(-.47,.500),(.47,.500),(.56,.672),(-.56,.672)],4,True,'ji_gun')
    for k in(1,-1):
        g=lambda a,c,k=k:N(k*a,c); ji_on(g,FY,[(.640,.515),(.800,.560),(.815,.690),(.655,.665)],-.01,.006,'black',4,2,.004); ji_disc(g,FY,.728,.612,.052,.052,.002,.012,'ji_gun',18); ji_disc(g,FY,.728,.612,.043,.043,.002,.016,'chrome',18); ji_disc(g,FY,.728,.612,.036,.036,.002,.020,'lamp',16); ji_on(g,FY,[(.645,.672),(.812,.698),(.812,.708),(.645,.682)],0,.013,'silver',4,1,.002)
    prism([(1.90,.375),(2.055,.420),(2.045,.462),(1.74,.435)],-.56,.56,'silver',.010,lambda x,y,z:(x,y-.05*(x/.56)**2,z),2,xs=8); LAY[0]='fine'; [box((x,2.005,.452),(.05,.10,.012),'dark',.003,(.35,0,0),seg=1) for x in(-.36,-.18,0,.18,.36)]; hook(.47,2.06,.40); LAY[0]='body'
    box((0,2.122,.747),(.385,.030,.120),'black',.006,seg=1)
    # tail
    G=b.tail
    for k in(1,-1):
        g=lambda x,z,k=k:b.tail(k*x,z); ji_on(g,RY,[(.640,.790),(.880,.770),(.890,1.135),(.690,1.150)],-.03,.008,'black',4,3,.005); ji_on(g,RY,[(.655,.800),(.870,.784),(.880,1.122),(.705,1.138)],0,.012,'dark',4,3)
        ji_on(g,RY,[(.690,1.012),(.870,1.000),(.876,1.112),(.712,1.126)],0,.022,'tail',4,2,.004); ji_on(g,RY,[(.672,.905),(.866,.892),(.869,.990),(.686,1.002)],0,.019,'amber',4,1,.004); ji_on(g,RY,[(.664,.812),(.862,.796),(.865,.880),(.670,.894)],0,.019,'rev',4,1,.004); ji_on(g,RY,[(.690,.996),(.870,.985),(.870,.996),(.690,1.007)],0,.024,'silver',4,1,.002); ji_disc(g,RY,.785,1.062,.036,.036,.002,.027,'chrome',16); ji_disc(g,RY,.785,1.062,.030,.030,.002,.030,'tail',16)
        LAY[0]='glass'; ji_on(g,RY,[(.655,.800),(.870,.784),(.880,1.122),(.705,1.138)],.031,.033,'glass',5,2); LAY[0]='body'; ji_on(b.side(k),SX(k),ji_r(-2.40,-2.27,.800,1.115),-.02,.010,'tail',2,3,.004)
    LAY[0]='fine'; [ji_gap(G,RY,[(k*.612,1.150),(k*.612,.70)]) for k in(1,-1)]; ji_gap(G,RY,[(-.612,.705),(.612,.705)]); ji_on(G,RY,ji_r(-.585,-.500,.930,1.000),-.004,.003,'dark',1,1); ji_on(G,RY,ji_r(-.590,-.495,.975,1.000),.006,.024,'silver',1,1,.004); [ji_on(G,RY,ji_r(.590,.635,z,z+.05),-.004,.020,'paint',1,1,.005) for z in(.78,1.05)]; ji_text('YAMANEKO',G,RY,-.485,.775,.215,'chrome',.006,.95); LAY[0]='body'
    R_=ji_bumper([(-2.30,.445),(-2.480,.455),(-2.535,.530),(-2.530,.640),(-2.490,.700),(-2.30,.712)],.895,.20,'paint',.028,.02,12); ji_on(R_,RY,ji_r(-.60,.60,.690,.704),-.004,.006,'black',8,1); ji_on(R_,RY,ji_r(-.62,.62,.470,.520),-.01,.009,'black',10,1,.004); box((-.400,-2.518,.592),(.385,.040,.118),'black',.006,seg=1)
    for k in(1,-1): g=lambda x,z,k=k:R_(k*x,z); ji_on(g,RY,ji_r(.64,.79,.575,.612),0,.012,'tail',3,1,.003)
    c=1.035; cyl((0,-2.44,c),(0,-2.55,c),.105,'black',16)
    prof=[(-2.545,.300),(-2.545,.352),(-2.565,.366),(-2.690,.366),(-2.722,.356),(-2.744,.325),(-2.752,.285),(-2.7535,.262),(-2.7605,.250),(-2.768,.10),(-2.768,.0)]; n=34; v=[(R*math.sin(2*math.pi*i/n),y,c+R*math.cos(2*math.pi*i/n)) for y,R in prof[:-1] for i in range(n)]+[(0,-2.768,c)]; m=len(prof)-1
    add(v,[(j*n+i,j*n+(i+1)%n,(j+1)*n+(i+1)%n,(j+1)*n+i) for j in range(m-1) for i in range(n)]+[((m-1)*n+i,(m-1)*n+(i+1)%n,m*n) for i in range(n)],'paint',ang=50); cyl((0,-2.590,c),(0,-2.612,c),.3685,'silver',34,.3685); 
    q=lambda x,z:Vector((x,-2.7655,z)); ji_frog(q,RY,0,c+.045,.125); ji_text('JITSUBISHI',q,RY,0,c-.120,.36,'black',.006,1.05)
    LAY[0]='fine'; hook(.42,-2.50,.42,'red',-1); cyl((-.56,-2.36,.418),(-.56,-2.560,.412),.036,'chrome',18,.038); cyl((-.56,-2.45,.415),(-.56,-2.562,.4119),.030,'dark',16)
    for k in(1,-1): box((k*.80,B-r-.045,.44),(.24,.016,.26),'rubber',.004,seg=1); box((k*.80,F-r-.035,.44),(.24,.016,.18),'rubber',.004,seg=1)
    tube([(.10,b1-.03,bz+.09),(.12,b0-.045,bz+.075),(.36,b0-.020,bz+.10)],.007,'black',5)
    LAY[0]='body'; ji_mirror(.980,.60,1.285,.86,(.195,.115,.160),'paint'); [ji_on((lambda x,z,k=k:Vector((k*(.985+x),.6605-abs(x)*.12,z))),FY,ji_r(-.06,.075,1.268,1.282),-.012,.004,'amber',2,1,.003) for k in(1,-1)]
    both((.38,-.10,.44),(.08,4.1,.10),'dark',.01); under(F,B,.55,-1,(-.56,-2.40),.38)
    return dict(R=.388,W=.265,rim=.2215,style='ji_yama',track=1.57,F=F,B=B,hub=.388,com=.750,spare=None)

def grand():
    """Joyota Taiju: the big one. Bright frame round a tall face, silver belt, stepped roof, three rows, twin spoke alloys, wide tail with letters"""
    z0=.68; F=1.46; B=-1.56; top=1.13; r=.60; hw=.985; yf,yr=2.415,-2.625
    low=[(2.36,.70),(yf,.75),(yf,1.265),(2.36,1.320),(2.18,1.330),(.90,1.350),(-2.56,1.335),(yr,1.29),(yr,.74),(-2.58,z0)]+jo_arch(B,r,top,z0)[::-1]+[(B+r+.06,.56),(F-r-.06,.56)]+jo_arch(F,r,top,z0)[::-1]
    sh=jo_shape(hw,.56,1.215,1.335,yf,yr,.10,.055,.085,.035,.030); FM,RM,SD=jo_maps(sh,hw,yf,yr)
    o=jo_hull(low,hw,.030,sh,(.70,.82,.93,1.05,1.165,1.215,1.28),(-2.45,-2.3,-2.18,-.88,-.42,.12,.62,.86,1.87,2.02,2.16,2.28)); tub(o,.875,.84,-2.54,.72,B+r+.05,top+.05); box((0,1.50,.84),(1.48,1.26,.46),'dark',.02); box((0,B-.02,.84),(1.48,1.26,.46),'dark',.02)
    jo_flare(SD,F,r,top,z0,.080,'paint',.085); jo_flare(SD,B,r,top,z0,.080,'paint',.085); jo_steps(1.02,.74,-.86,.515,.20)
    for m in SD: jo_btn(m,-.05,.690,1.42,.16,.03,-.01,.026,'black',.012); jo_btn(m,-.05,.800,1.34,.028,.010,.0,.016,'silver',.006)
    zt=lambda y:1.350-.020*(y-.90)/1.28; jo_bonnet(sh,hw,zt,2.29,.93,.835,.040); both((.26,1.32,1.408),(.22,.36,.030),'paint',.014,(-.016,0,0)); both((.26,1.145,1.408),(.18,.014,.020),'dark',.004)
    LAY[0]='fine'
    for y in(.80,-.10): jo_seam(SD,[(y,1.31),(y,.83)])
    jo_seam(SD,[(-1.03,1.31),(-1.03,1.22)]); jo_seam(SD,[(.80,.83),(-.88,.83)]); jo_handle(SD,.06,1.155,'chrome'); jo_handle(SD,-.86,1.170,'chrome'); jo_seam([SD[0]],[(-2.18,1.26),(-2.0,1.26),(-2.0,1.12),(-2.18,1.12),(-2.18,1.26)],.006); LAY[0]='body'
    bz,tz=1.340,1.950; f0,f1=.90,.42; b0,b1=-2.58,-2.48; w0,w1=.940,.840; ft=.08
    jo_house(bz,tz,f0,f1,b0,b1,w0,w1,jo_wins(bz,tz,f0,f1,b0,b1,ft,[(-2.46,-1.82,-2.38,-1.82),(-1.73,-1.09,-1.73,-1.09),(-.99,-.15,-.99,-.15),(-.04,.74,-.04,.33)]),[(.075,.925,.085,.915)],bow=.06,ft=ft)
    for m in SD: jo_obj([m(a,b,d) for a in np.linspace(.86,-2.52,9) for b,d in((1.305,.0),(1.309,.012),(1.327,.012),(1.331,.0))],[(k*4+i,k*4+i+1,k*4+i+5,k*4+i+4) if m is SD[1] else (k*4+i+4,k*4+i+5,k*4+i+1,k*4+i) for k in range(8) for i in range(3)],'silver')
    inside('grand',.875,f0,b0,.72,1.34,w1,tz,f1,b1,'leather',[(.12,2),(-.56,'bench')],[(.76,-.06),(-.14,-.86)],dx=.40,rear=(-.88,b0+.08,top+.05))
    LAY[0]='fine'; [seat(x,-1.42,top+.24,.72,'leather',.44,False) for x in(-.40,.40)]; LAY[0]='body'
    jo_roof(tz,f1,b1,w1,.060,.06); jo_roof(tz+.050,-.85,b1+.05,w1-.050,.105,.05,lin=False)
    for s in(-1,1): tube([(s*.70,-.98,tz+.09),(s*.70,-1.08,tz+.175),(s*.70,-2.20,tz+.175),(s*.70,-2.30,tz+.09)],.018,'silver',8)
    # face, painted bumper with a steel centre
    jo_face(FM,1.065,1.78,.390,'silver','chrome',4,.27,'stack',.200,rad=.06,bh=.60,fd=.060); jo_wraps(SD,yf,1.065,.24,.095,.11)
    jo_nose(2.60,.575,.890,1.03,'paint',.28,.17,.05,12,3,.034); prism([(2.50,.630),(2.612,.645),(2.612,.785),(2.50,.800)],-.46,.46,'black',.022); LAY[0]='fine'; [box((0,2.614,z),(.84,.012,.018),'silver',.004,seg=1) for z in(.68,.715,.75)]; LAY[0]='body'
    for s in(-1,1): box((s*.74,2.530,.735),(.23,.07,.13),'dark',.035,(0,0,-s*.25)); box((s*.74,2.562,.735),(.15,.03,.07),'lamp',.02,(0,0,-s*.25))
    prism([(2.30,.47),(2.54,.545),(2.52,.60),(1.98,.50)],-.66,.66,'silver',.012)
    # tail: one wide door, letters across, tall corner lamps
    prism([(-2.58,.60),(-2.74,.62),(-2.775,.69),(-2.775,.80),(-2.73,.865),(-2.58,.87)],-1.03,1.03,'paint',.030,lambda x,y,z:(x,y+.13*(abs(x)/1.03)**2.6,z),3,xs=10); box((0,-2.775,.735),(1.24,.025,.11),'black',.012,seg=1)
    [jo_tail(RM,s*.855,1.075,.145,.40,[('tail',.50),('amber',.25),('rev',.25)],'silver') for s in(-1,1)]
    jo_btn(RM,0,1.165,1.40,.155,.03,-.004,.016,'black',.008); jo_text(RM,'JOYOTA',0,1.165,1.02,'white',.012,.028,2,.095); jo_btn(RM,0,1.265,1.40,.030,.012,-.004,.022,'silver',.006); jo_plate(RM,0,.985); jo_badge(RM,-.54,.99,.17,.0); jo_text(RM,'TAIJU',.52,.97,.22,'silver',.0,.010,1)
    LAY[0]='fine'; [jo_seam([RM],[(s*.755,1.31),(s*.755,.88)]) for s in(-1,1)]; jo_seam([RM],[(-.755,.885),(.755,.885)]); hook(.52,2.58,.58); hook(.52,-2.76,.62,'red',-1)
    for s in(-1,1): box((s*.86,B-r-.07,.60),(.24,.018,.26),'rubber',.004,seg=1); box((s*.86,F-r-.05,.60),(.24,.018,.20),'rubber',.004,seg=1)
    LAY[0]='body'; jo_mirror(1.125,.78,1.485,(.20,.12,.25),'paint'); both((.43,0,.58),(.10,4.6,.14),'dark',.01); under(F,B,.68,-1,(-.64,-2.80),.44)
    return dict(R=.455,W=.300,rim=.250,style='jo10',track=1.70,F=F,B=B,hub=.455,com=.90,spare=None)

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
FRONT=dict(suv=1.32,pickup=1.34,mini=1.06,short=1.15,wagon=1.30,heavy=1.62,comfy=1.33,grand=1.46,own=1.30)
TYRE=dict(suv=(.415,.285,.225,'jo6'),pickup=(.43,.275,.215,'steel'),mini=(.37,.215,.200,'steel'),short=(.40,.285,.225,'five'),wagon=(.42,.235,.215,'holes'),heavy=(.48,.31,.235,'work'),comfy=(.39,.260,.245,'five'),grand=(.455,.300,.250,'jo10'),own=(.388,.265,.2215,'ji_yama'))
KIT=dict(suv=((.88,1.18,1.09,1.19,1.80,.62,.14,.875,.755),(2.42,.80),(2.36,.50,.40,.42)), pickup=(None,(2.36,.79),(2.30,.52,.42,.42)), mini=((.735,.98,.99,1.055,1.60,.50,.26,.725,.665),(1.68,.70),(1.64,.47,.36,.34)),
 short=((.825,1.12,1.07,1.17,1.755,.60,.02,.81,.685),(2.10,.76),(2.04,.45,.38,.38)), wagon=(None,(2.25,.745),(2.20,.52,.42,.38)), heavy=((.905,1.62,1.28,1.41,2.03,.95,.42,.895,.775),(2.76,.93),(2.66,.58,.50,.48)),
 comfy=((.880,1.20,1.06,1.165,1.690,.72,.02,.862,.700),(2.30,.86),(2.22,.42,.35,.40)), grand=((.955,1.50,1.22,1.34,1.95,.90,.42,.950,.840),(2.60,.89),(2.52,.54,.44,.48)), own=((.860,1.25,1.075,1.187,1.742,.80,.13,.838,.722),(2.16,.835),(2.06,.41,.35,.42)))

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


# ---- what stands along the roads (Roadside.java); forward is the way the traffic beside it goes, faces to read look back
M.update(rdglow=(1.,.80,.52,.4,0,13,0),rdwhite=(.72,.73,.70,.45,0,14,.3),rdred=(.55,.03,.02,.45,0,14,.3),rdyel=(.80,.50,.02,.45,0,14,.3),rdgreen=(.015,.16,.075,.45,0,14,.3),rdink=(.02,.02,.022,.6,0,0,.3),rdzinc=(.42,.43,.44,.45,.6,0,.5),rdconc=(.33,.325,.31,.9,0,0,.4),rdasph=(.050,.050,.052,.9,0,0,.2),rdwood=(.115,.080,.055,.88,0,0,.2),rdwire=(.035,.035,.038,.6,0,0,0),rdcer=(.35,.36,.33,.25,0,0,0)); MI[:]=list(M)
def rd_lamp():
    cyl((0,0,0),(0,0,6.4),.095,'rdzinc',8,.055,cap=False); box((0,0,.55),(.22,.22,1.1),'rdzinc',0); cyl((0,0,6.35),(-1.35,0,6.72),.04,'rdzinc',6,cap=False); box((-1.72,0,6.74),(.78,.28,.11),'rdink',.02,seg=1); box((-1.74,0,6.675),(.62,.20,.03),'rdglow',0)
def rd_lamp2():
    cyl((0,0,0),(0,0,8.9),.12,'rdzinc',8,.07,cap=False)
    for k in(-1,1): cyl((0,0,8.8),(k*1.9,0,9.1),.045,'rdzinc',6,cap=False); box((k*2.28,0,9.12),(.90,.32,.12),'rdink',.02,seg=1); box((k*2.30,0,9.05),(.72,.24,.03),'rdglow',0)
def rd_pole():
    cyl((0,0,0),(0,0,8.4),.15,'rdwood',8,.10,cap=True); box((0,.10,7.75),(2.2,.10,.13),'rdwood',0); box((0,.10,7.0),(1.5,.09,.11),'rdwood',0)
    for x in(-.95,.55,.95): cyl((x,.10,7.80),(x,.10,8.0),.05,'rdcer',6,.035)
    for x in(-.6,.6): cyl((x,.10,7.05),(x,.10,7.2),.04,'rdcer',5)
    box((.35,.12,7.42),(.04,.04,.75),'rdzinc',0,(0,.75,0)); box((-.35,.12,7.42),(.04,.04,.75),'rdzinc',0,(0,-.75,0))
def rd_wire():
    sag=.022
    for x,z in((-.95,8.0),(.55,8.0),(.95,8.0),(-.6,7.2),(.6,7.2)):
        n=8; p=[(x,i/n,z-1.15*4*(i/n)*(1-i/n)) for i in range(n+1)]
        for a,b in zip(p,p[1:]): cyl(a,b,.012,'rdwire',3,cap=False)
RDP=[(0,1.8),(9,1.15),(18,.55),(25,.38)]
def rd_pylon():
    for (z0,w0),(z1,w1) in zip(RDP,RDP[1:]):
        c0=[(w0*i,w0*j,z0) for i,j in((-1,-1),(1,-1),(1,1),(-1,1))]; c1=[(w1*i,w1*j,z1) for i,j in((-1,-1),(1,-1),(1,1),(-1,1))]; m=2; mix=lambda a,b,t:tuple(a[k]*(1-t)+b[k]*t for k in range(3))
        for k in range(4):
            cyl(c0[k],c1[k],.075,'rdzinc',4,cap=False); q=(k+1)%4
            for g in range(m):
                a0,a1=mix(c0[k],c1[k],g/m),mix(c0[k],c1[k],(g+1)/m); b0,b1=mix(c0[q],c1[q],g/m),mix(c0[q],c1[q],(g+1)/m); cyl(a0,b1,.035,'rdzinc',3,cap=False); cyl(b0,a1,.035,'rdzinc',3,cap=False); cyl(a1,b1,.035,'rdzinc',3,cap=False)
    for z,l in((18.5,4.2),(21.5,3.4),(24.5,2.7)):
        for s in(-1,1):
            for y in(-.4,.4): cyl((0,y,z),(s*l,0,z+.35),.045,'rdzinc',4,cap=False); cyl((0,y,z+1.1),(s*l,0,z+.4),.035,'rdzinc',3,cap=False)
            cyl((s*l,0,z+.35),(s*l,0,z-.75),.075,'rdcer',5)
    for i in(-1,1):
        for j in(-1,1): box((i*1.8,j*1.8,.1),(.7,.7,.7),'rdconc',0)
def rd_wireh():
    for x,z in((4.2,17.75),(-4.2,17.75),(3.4,20.75),(-3.4,20.75),(2.7,23.75),(-2.7,23.75),(0,25.)):
        n=12; p=[(x,i/n,z-(4.6 if x else 3.2)*4*(i/n)*(1-i/n)) for i in range(n+1)]
        for a,b in zip(p,p[1:]): cyl(a,b,.02,'rdwire',3,cap=False)
def rd_delin(): box((0,0,.35),(.12,.05,.74),'rdwhite',0); box((0,0,.80),(.12,.05,.16),'rdink',0); box((0,0,.95),(.12,.05,.14),'rdwhite',0); box((0,-.045,.80),(.07,.03,.11),'rdred',0)
def rd_snowp():
    for i in range(5): cyl((0,0,i*.42),(0,0,i*.42+.42),.028,'rdred' if i%2 else 'rdwhite',5,cap=i==4)
def rd_rail():
    p=[(-.01,.47),(-.06,.52),(-.06,.58),(-.01,.62),(-.06,.67),(-.06,.73),(-.01,.78)]
    add([(x,y,z) for y in(0,3) for x,z in p],[(i,i+1,8+i,7+i) for i in range(6)],'rdzinc'); add([(x+.012,y,z) for y in(0,3) for x,z in p],[(i,7+i,8+i,i+1) for i in range(6)],'rdzinc'); box((.09,.12,.30),(.07,.12,1.0),'rdzinc',0); box((-.066,.12,.625),(.012,.05,.08),'rdred',0)
def rd_median(): prism([(-.30,0),(.30,0),(.27,.09),(.12,.32),(.085,.86),(-.085,.86),(-.12,.32),(-.27,.09)],0,3,'rdconc',0); PARTS[-1].data.transform(Matrix.Rotation(math.pi/2,4,'Z')); PARTS[-1].data.transform(Matrix.Translation((0,0,0)))
def rd_frame(x,z,w,h,t,mat):   # a border beside the plate, never behind it: two layers close together flicker far away
    both((x+w/2+t/2,-.03,z),(t,.05,h+2*t),mat,0); box((x,-.03,z+h/2+t/2),(w,.05,t),mat,0); box((x,-.03,z-h/2-t/2),(w,.05,t),mat,0)
def rd_km(): box((0,0,.55),(.07,.05,1.1),'rdzinc',0); box((0,-.03,1.02),(.46,.03,.42),'rdgreen',0); rd_frame(0,1.02,.46,.42,.03,'rdwhite')
def rd_board():
    both((1.3,.06,1.5),(.11,.11,4.0),'rdzinc',0); box((0,-.03,2.35),(3.7,.05,1.75),'rdgreen',0); rd_frame(0,2.35,3.7,1.75,.06,'rdwhite')
def rd_tri(c,r,y,t,mat): x,z=c; v=[(x+r*math.sin(a),yy,z+r*math.cos(a)) for yy in(y,y-t) for a in(0,2.0944,4.18879)]; add(v,[(0,1,2),(5,4,3),(0,3,4,1),(1,4,5,2),(2,5,3,0)],mat)
def rd_warn():
    box((0,.02,.95),(.06,.05,1.9),'rdzinc',0); rd_tri((0,1.95),.60,-.005,.02,'rdred'); rd_tri((0,1.95),.42,-.07,.03,'rdyel')
    for a,b in(((.06,1.76),(.06,1.92)),((.06,1.92),(-.08,2.0)),((-.08,2.0),(-.02,2.12))): cyl((a[0],-.13,a[1]),(b[0],-.13,b[1]),.03,'rdink',4)
def rd_chev():
    both((.38,.03,.6),(.05,.05,1.4),'rdzinc',0); box((0,0,1.2),(1.05,.04,.62),'rdyel',0)
    for x in(-.28,.12):
        for s in(-1,1): box((x+.07,-.055,1.2+s*.12),(.12,.07,.33),'rdink',0,(0,-s*.6,0))
def rd_fence():
    cyl((0,0,-.3),(0,0,1.25),.05,'rdwood',5,.045)
    for z in(.35,.68,1.0): cyl((0,0,z+.02),(0,3,z+.02),.008,'rdwire',3,cap=False)
    box((0,1.5,.45),(.04,.04,1.35),'rdwood',0)
def rd_culv():
    cyl((-.2,0,-.35),(1.2,0,-.42),.42,'rdconc',12,cap=False); cyl((-.2,0,-.35),(1.19,0,-.42),.35,'dark',12); box((.75,0,.12),(.25,2.0,.22),'rdconc',0); both((0,0,0),(0,0,0),'rdconc',0) if False else None
    for s in(-1,1): box((.75,s*.72,-.35),(.25,.55,.95),'rdconc',0)
def rd_span(w,lanes):
    add([(x,y,z) for y in(0,3) for x,z in((-w,-.03),(0,.02),(w,-.03),(w,-.40),(w-.5,-.40),(-w+.5,-.40),(-w,-.40))],[(0,1,8,7),(1,2,9,8),(2,3,10,9),(3,4,11,10),(4,5,12,11),(5,6,13,12),(6,0,7,13)],'rdasph',smooth=False)
    both((w-.18,1.5,.05),(.36,3,.28),'rdconc',0)
    for x in lanes: box((x,1.5,-.75),(.34,3,.75),'rdconc',0)
    for x in((3.05,) if w<6 else (7.4,1.05)): both((x,1.5,.012 if w<6 else .0),(.11,3,.03),'rdwhite',0)
def rd_deck(): rd_span(4.35,(-2.8,0,2.8))
def rd_deckh(): rd_span(8.65,(-7,-3.5,0,3.5,7))
def rd_pier(): box((0,0,-.35),(6.6,.95,.75),'rdconc',0); [cyl((x,0,-13),(x,0,-.6),.42,'rdconc',10,cap=False) for x in(-2,2)]
def rd_para():
    box((0,.05,.62),(.10,.12,1.05),'rdzinc',0); box((0,1.5,.55),(.05,.05,.60),'rdzinc',0)
    for z in(.42,.72,1.1): box((0,1.5,z),(.07,3,.07),'rdzinc',0)
def rd_beam(pts,mat='rdzinc'):   # the steel W along points (x, y, z at its middle)
    pr=[(-.01,-.155),(-.06,-.105),(-.06,-.045),(-.01,-.005),(-.06,.045),(-.06,.105),(-.01,.155)]; n=len(pts); q=[(i*7+a,i*7+a+1,i*7+a+8,i*7+a+7) for i in range(n-1) for a in range(6)]
    for o,f in((0,1),(.012,-1)): add([(x+a+o,y,z+b) for x,y,z in pts for a,b in pr],[t[::f] for t in q],mat)
def rd_raile(): rd_beam([(0,0,.625),(.0,1.0,.56),(.0,2.1,.24),(.0,3,-.22)]); box((.09,.12,.20),(.07,.12,1.1),'rdzinc',0); box((.09,1.3,.05),(.07,.12,.75),'rdzinc',0); box((-.066,.12,.625),(.012,.05,.08),'rdred',0)
def rd_railb(): rd_beam([(0,0,.625),(.10,.5,.61),(.30,1.1,.55),(.34,1.6,.53),(.16,2.3,.60),(0,3,.625)]); box((.13,.12,.28),(.07,.12,1.0),'rdzinc',0,(0,.10,0)); box((.33,1.45,.18),(.07,.12,.7),'rdzinc',0,(0,.5,0))
def rd_post(x,y,h,t=0): cyl((x,y,-.6),(x+t,y,h),.095,'rdwood',7,.085)
def rd_wood():
    rd_post(.10,.15,.92); rd_post(.10,1.65,.92)
    for z in(.36,.68): cyl((0,-.02,z),(0,3.02,z),.075,'rdwood',7,.075)
    for y in(.15,1.65): box((.10,y,.80),(.21,.21,.05),'rdwhite',0)
def rd_woode(): rd_post(.10,.15,.92); rd_post(.06,1.7,.42); cyl((0,-.02,.68),(0,3,-.10),.075,'rdwood',7,.075); cyl((0,-.02,.36),(0,1.7,.22),.075,'rdwood',7,.075); box((.10,.15,.80),(.21,.21,.05),'rdwhite',0)
def rd_woodb():
    rd_post(.10,.15,.90,.16); rd_post(.25,1.65,.35,.35); cyl((0,-.02,.68),(.55,1.25,.42),.075,'rdwood',7,.05); cyl((0,-.02,.36),(.35,1.0,.05),.075,'rdwood',7,.05); cyl((0,3.02,.68),(.9,1.9,.10),.075,'rdwood',7,.05); cyl((0,3.02,.36),(.3,2.2,.03),.075,'rdwood',7,.05)
def rd_jersey(y0,y1,dx=0,rot=0):
    prism([(-.29,-.35),(.29,-.35),(.29,.07),(.16,.27),(.11,.82),(-.11,.82),(-.16,.27),(-.29,.07)],y0,y1,'rdconc',0); PARTS[-1].data.transform(Matrix.Rotation(math.pi/2+rot,4,'Z')); PARTS[-1].data.transform(Matrix.Translation((dx,0,0)))
def rd_block(): rd_jersey(.03,1.485); rd_jersey(1.515,2.97); box((-.135,.75,.62),(.02,.10,.12),'rdred',0); box((-.135,2.25,.62),(.02,.10,.12),'rdwhite',0)
def rd_blockb(): rd_jersey(.03,1.485,.10,-.13); rd_jersey(1.515,2.97,.26,.09); box((.02,2.9,-.0),(.5,.3,.10),'rdconc',0)
def rd_blocke():
    a=[(-.29,.0),(.29,.0),(.16,.27),(.11,.82),(-.11,.82),(-.16,.27)]; add([(x,.03,z) for x,z in a]+[(x,2.95,z*.12-.08) for x,z in a]+[(-.29,.03,-.4),(.29,.03,-.4),(-.29,2.95,-.4),(.29,2.95,-.4)],[(1,7,8,2),(2,8,9,3),(3,9,10,4),(4,10,11,5),(5,11,6,0),(0,1,2,3,4,5),(13,15,7,1),(0,6,14,12)],'rdconc',smooth=False)
RD=(rd_raile,rd_railb,rd_wood,rd_woode,rd_woodb,rd_block,rd_blockb,rd_blocke,rd_lamp,rd_lamp2,rd_pole,rd_pylon,rd_wire,rd_wireh,rd_delin,rd_snowp,rd_rail,rd_median,rd_km,rd_board,rd_warn,rd_chev,rd_fence,rd_culv,rd_deck,rd_deckh,rd_pier,rd_para)

# ---- the denser map: houses, farm, forest and harbour things. Front to +Y, origin on the ground. Few triangles, since a village shows many at once.
MP_M=dict(leaf=(.075,.16,.035,.85,0,0,0), rice=(.22,.33,.06,.85,0,0,0), plaster=(.62,.57,.47,.85,0,20,0), clad=(.30,.36,.36,.55,.2,25,0), tile=(.10,.115,.14,.6,0,26,0), tilered=(.30,.095,.055,.7,0,26,0), straw=(.52,.40,.16,.9,0,28,0), rust=(.24,.10,.045,.85,.2,0,0), concrete=(.40,.39,.37,.88,0,24,0), film=(.55,.62,.62,.35,0,0,0))
for _k,_v in MP_M.items(): M[_k]=_v; MI.append(_k)
# surfaces of buildings, agreed for 0.7: kinds 20 and up are drawn with their own pictures in model.frag
BUILD=dict(b_plast=(.62,.58,.50,.85,0,20,.3),b_clad=(.42,.44,.42,.70,0,21,.3),b_cladr=(.36,.09,.06,.70,0,21,.3),b_cladb=(.14,.22,.30,.70,0,21,.3),b_cladw=(.70,.69,.64,.70,0,21,.3),b_brick=(.34,.14,.09,.88,0,22,.3),b_block=(.42,.41,.39,.90,0,23,.3),b_conc=(.40,.39,.37,.90,0,24,.3),b_corr=(.42,.44,.46,.45,.6,25,.4),b_corrr=(.36,.13,.08,.60,.2,25,.6),b_corrg=(.10,.20,.15,.55,.2,25,.4),b_tile=(.10,.11,.13,.55,0,26,.2),b_tiler=(.36,.13,.07,.65,0,26,.2),b_shing=(.19,.17,.15,.85,0,27,.2),b_thatch=(.36,.28,.14,.95,0,28,.2),b_plank=(.24,.16,.10,.85,0,29,.3),b_stone=(.33,.32,.30,.90,0,30,.3),b_pave=(.36,.35,.33,.90,0,31,.4))
for _k,_v in BUILD.items(): M[_k]=_v; MI.append(_k)
def mp_roof(w,d,z,rise,mat,over=.5,t=.12):
    """gable roof, ridge along X"""
    y=d/2+over; x=w/2+over*.7
    for s in(-1,1): add([(-x,s*y,z-rise*over/(d/2)),(x,s*y,z-rise*over/(d/2)),(x,0,z+rise),(-x,0,z+rise),(-x,s*y,z-rise*over/(d/2)+t),(x,s*y,z-rise*over/(d/2)+t),(x,0,z+rise+t),(-x,0,z+rise+t)],[(0,1,2,3),(4,5,6,7),(0,1,5,4),(2,3,7,6),(0,3,7,4),(1,2,6,5)],mat)
def mp_gable(w,d,z,rise,mat):
    for s in(-1,1): add([(s*w/2,-d/2,z),(s*w/2,d/2,z),(s*w/2,0,z+rise),(s*w/2-s*.1,-d/2,z),(s*w/2-s*.1,d/2,z),(s*w/2-s*.1,0,z+rise)],[(0,1,2),(3,4,5),(0,1,4,3),(1,2,5,4),(2,0,3,5)],mat)
def mp_win(x,y,z,w,h,ax='y',s=1,mat='wood'):
    """window or door leaf on a wall: ax y = on the front or back, x = on a side"""
    if ax=='y': box((x,y+s*.03,z),(w+.16,.06,h+.16),mat,0); box((x,y+s*.07,z),(w,.03,h),'window',0); box((x,y+s*.09,z),(.05,.02,h),mat,0)
    else: box((x+s*.03,y,z),(.06,w+.16,h+.16),mat,0); box((x+s*.07,y,z),(.03,w,h),'window',0); box((x+s*.09,y,z),(.02,.05,h),mat,0)
def mp_house(wall='plaster',roof='tile',w=8.4,d=6.6,up=False):
    H=2.7; box((0,0,-.35),(w+.3,d+.3,1.1),'concrete',0); box((0,0,.2+H/2),(w,d,H),wall,0); box((0,d/2+.02,.55),(w,.05,.7),'wood2',0)
    mp_roof(w,d,.2+H,1.5,roof,.7); mp_gable(w,d,.2+H,1.5,wall)
    if up: box((-.9,0,4.1),(w*.62,d*.72,2.6),wall,0); n=len(PARTS); mp_roof(w*.62,d*.72,5.4,1.15,roof,.5); mp_gable(w*.62,d*.72,5.4,1.15,wall); [o.data.transform(Matrix.Translation((-.9,0,0))) for o in PARTS[n:]]; mp_win(-2.1,d*.36,4.2,1.1,1.); mp_win(.3,d*.36,4.2,1.1,1.)
    box((1.6,d/2+.03,1.2),(1.1,.08,2.),'wood',0); mp_win(-2.2,d/2,1.6,1.9,1.1); mp_win(w/2,-.6,1.6,1.4,1.,'x'); mp_win(-w/2,.4,1.6,1.4,1.,'x',-1); mp_win(0,-d/2,1.6,1.5,.9,'y',-1)
    box((1.6,d/2+.9,2.45),(2.4,1.8,.09),roof,0,(-.12,0,0)); both_=[cyl((x,d/2+1.65,0),(x,d/2+1.65,2.35),.06,'wood',6) for x in(.55,2.65)]; box((-w/2+.7,-d/2+1.1,3.9),(.5,.5,1.4),'concrete',0); box((-w/2-.35,1.9,.55),(.5,.9,.9),'can2',.02)
def mp_house2(): mp_house('clad','tilered',7.2,6.2)
def mp_house3(): mp_house('plaster','tilered',9.6,7.,True)
def mp_shop():
    """a shop with a wide front and awning"""
    w,d,H=9.,7.,3.5; box((0,0,H/2-.2),(w,d,H+.4),'plaster',0); box((0,0,H+.25),(w+.2,d+.2,.35),'concrete',0); box((0,d/2+.05,1.35),(6.6,.08,2.1),'wood2',0)
    for x in(-2.3,-.75,.8): box((x,d/2+.1,1.4),(1.35,.04,1.8),'window',0)
    box((2.5,d/2+.1,1.25),(1.1,.05,2.2),'wood',0); box((0,d/2+.85,2.75),(8.,1.7,.08),'red',0,(-.16,0,0)); box((0,d/2+.1,3.25),(7.4,.12,.62),'white',.01); [box((x,d/2+.17,3.25),(.7,.03,.3),'blue',0) for x in(-2.4,-1.3,-.2,.9,2.)]; box((-3.6,d/2+.7,.35),(1.,.8,.7),'wood',.01); box((2.6,-1.5,H+.8),(1.6,1.2,.8),'steel',.02)
def mp_shrine():
    """a small wooden hall on stone, no signs on it"""
    box((0,0,-.2),(6.4,6.4,1.2),'stone',.03); [box((0,3.3+k*.35,.28-k*.18),(2.4,.36,.2),'stone',.01) for k in range(3)]; box((0,-.4,1.9),(3.8,3.6,2.6),'wood2',0); [cyl((x,y,.4),(x,y,3.2),.13,'wood',8) for x in(-2.4,2.4) for y in(-2.4,2.4)]; box((0,1.43,1.6),(1.5,.06,1.9),'wood',0); mp_roof(5.4,5.4,3.3,2.,'roofm',1.1,.16); mp_gable(5.,4.8,3.3,1.8,'wood'); box((0,0,5.4),(6.4,.35,.3),'wood2',.02)
    for x in(-2.6,2.6): box((x,5.4,.35),(.5,.5,.9),'stone',.03); box((x,5.4,1.05),(.62,.62,.5),'stone',.02); box((x,5.4,1.42),(.9,.9,.16),'stone',.03,taper=(.5,.5)); box((x,5.68,1.05),(.22,.08,.22),'window',0)
def mp_barn():
    w,d,H=11.,8.4,3.6; box((0,0,H/2-.2),(w,d,H+.4),'red',0); mp_roof(w,d,H,2.6,'roofm',.6); mp_gable(w,d,H,2.6,'red'); [box((x,s*(d/2+.02),H/2),(.12,.06,H),'wood2',0) for x in np.linspace(-w/2+.1,w/2-.1,9) for s in(-1,1)]
    box((0,d/2+.06,1.55),(3.4,.08,3.1),'dark',0); [box((s*2.6,d/2+.14,1.55),(1.75,.09,3.1),'wood',.01) for s in(-1,1)]; [box((s*2.6,d/2+.2,1.55),(.12,.03,3.3),'white',0,(0,s*.5,0)) for s in(-1,1)]; box((w/2+.04,0,4.4),(.06,1.2,1.2),'wood',0); box((w/2+.05,0,1.3),(.06,2.2,2.4),'wood',0)
def mp_silo():
    cyl((0,0,-.3),(0,0,8.5),1.75,'can2',18); cyl((0,0,8.5),(0,0,9.9),1.8,'steel',18,.25); [cyl((0,0,z),(0,0,z+.08),1.79,'steel',18) for z in np.arange(1,8.5,1.25)]; [cyl((x,1.85,.2),(x,1.85,8.6),.03,'steel',5) for x in(-.22,.22)]; [box((0,1.85,z),(.44,.03,.03),'steel',0) for z in np.arange(.5,8.5,.5)]
def mp_glass():
    """tunnel greenhouse, 6 x 18 m"""
    for k in range(9):
        a,b=math.pi*k/9,math.pi*(k+1)/9; p=[(3*math.cos(t),2.9*math.sin(t)) for t in(a,b)]; add([(p[0][0],-9,p[0][1]),(p[1][0],-9,p[1][1]),(p[1][0],9,p[1][1]),(p[0][0],9,p[0][1])],[(0,1,2,3)],'film')
    for y in np.linspace(-9,9,8): tube([(3.02*math.cos(t),y,2.93*math.sin(t)) for t in np.linspace(0,math.pi,8)],.035,'steel',4)
    for s in(-1,1): add([(3*math.cos(t),s*9,2.9*math.sin(t)) for t in np.linspace(0,math.pi,10)],[tuple(range(10))],'film'); box((0,s*9.04,1.05),(1.6,.06,2.1),'white',0)
def mp_tower():
    for x,y in((1,1),(-1,1),(-1,-1),(1,-1)): cyl((x*2.1,y*2.1,-.3),(x*1.4,y*1.4,9),.11,'steel',6)
    for z in(.6,3.4,6.2):
        q=2.1-.078*z; r_=2.1-.078*(z+2.8); c=[(q,q),(-q,q),(-q,-q),(q,-q)]; e=[(r_,r_),(-r_,r_),(-r_,-r_),(r_,-r_)]; [cyl((*c[i],z),(*e[(i+1)%4],z+2.8),.04,'steel',4,cap=False) for i in range(4)]; [cyl((*c[i],z),(*c[(i+1)%4],z),.05,'steel',4,cap=False) for i in range(4)]
    cyl((0,0,9),(0,0,9.2),2.7,'steel',18); cyl((0,0,9.2),(0,0,12.4),2.3,'can2',18); cyl((0,0,12.4),(0,0,13.5),2.45,'rust',18,.15); cyl((0,0,0),(0,0,9),.14,'steel',8); [cyl((0,0,z),(0,0,z+.1),2.34,'rust',18) for z in(9.8,11.6)]
def mp_crane():
    """yard gantry crane, 14 m wide"""
    for x in(-6.5,6.5):
        for y in(-2.2,2.2): cyl((x,y,.1),(x,y*.35,7.4),.16,'yellow',6); box((x,y,.2),(.5,.9,.5),'black',.02)
        box((x,0,.5),(.35,5,.35),'yellow',.01)
    for y in(-.8,.8): box((0,y,7.6),(15.6,.3,.7),'yellow',.01)
    box((2,0,8.1),(1.6,2,.7),'steel',.02); [cyl((2+q,0,3.4),(2+q,0,7.8),.025,'dark',4) for q in(-.25,.25)]; box((2,0,3.1),(.8,.35,.6),'red',.03); box((-6.1,1.8,5.2),(1.2,1.4,1.7),'clad',.02); box((-5.47,1.8,5.4),(.04,1.1,.8),'window',0)
def mp_hangar():
    n=14; L=16.; R=8.6; k=.72; P_=[(R*math.cos(t),R*k*math.sin(t)) for t in np.linspace(0,math.pi,n)]
    for a,b in zip(P_,P_[1:]): add([(a[0],-L/2,a[1]),(b[0],-L/2,b[1]),(b[0],L/2,b[1]),(a[0],L/2,a[1]),(a[0]*.985,-L/2,a[1]*.985),(b[0]*.985,-L/2,b[1]*.985),(b[0]*.985,L/2,b[1]*.985),(a[0]*.985,L/2,a[1]*.985)],[(0,1,2,3),(4,5,6,7),(2,3,7,6),(0,1,5,4)],'can2')
    for y in np.linspace(-L/2,L/2,7): tube([(p[0]*1.006,y,p[1]*1.006) for p in P_],.07,'steel',4)
    add([(p[0],-L/2+.05,p[1]) for p in P_],[tuple(range(n))],'clad'); [box((s*7.1,L/2-.2,2.2),(2.8,.12,4.4),'clad',.01) for s in(-1,1)]; box((0,L/2-.1,5.75),(6,.12,.6),'yellow',.01); box((0,0,.02),(16.6,16,.1),'concrete',0); box((-6,-5,.8),(1.6,3,1.4),'red',.03); box((5.8,-5.6,.6),(2,1.4,1.1),'wood',.02)
def mp_stack():
    """a long pile of trunks, 6 m wide"""
    R=random.Random(9)
    for row,n in enumerate((9,8,6)):
        for i in range(n): x=(i-(n-1)/2)*.62+R.uniform(-.04,.04); r=R.uniform(.26,.32); z=.28+row*.52; y=3+R.uniform(-.25,.25); cyl((x,-y,z),(x,y,z),r,'wood2',8); [cyl((x,s*(y+.005),z),(x,s*(y+.02),z),r*.9,'cut',8) for s in(-1,1)]
    for y in(-1.9,1.9): [cyl((x,y,0),(x+math.copysign(.15,x),y,1.9),.07,'steel',6) for x in(-3.05,3.05)]
def mp_pipes():
    for row,n in enumerate((5,4,3)):
        for i in range(n): x=(i-(n-1)/2)*.98; z=.55+row*.85; cyl((x,-5.6,z),(x,5.6,z),.47,('rust','can2','steel')[(i+row)%3],12,cap=False); [cyl((x,s*5.4,z),(x,s*5.58,z),.40,'dark',12) for s in(-1,1)]
    [box((0,y,.05),(5.4,.25,.16),'wood',0) for y in(-4,0,4)]
def mp_run():
    """a stretch of pipeline on trestles, 12 m along Y"""
    for x in(-.42,.42): cyl((x,-6,1.5),(x,6,1.5),.33,'can2' if x>0 else 'rust',12)
    for y in(-4,0,4): [cyl((s*.95,y,-.4),(s*.8,y,1.9),.07,'steel',6) for s in(-1,1)]; box((0,y,1.12),(1.9,.16,.12),'steel',0); [cyl((x,y+.6,1.5),(x,y+.75,1.5),.42,'steel',12) for x in(-.42,.42)]
def mp_wreck():
    """what is left of an old lorry, sunk to the axles"""
    box((0,.1,.55),(.9,6.,.18),'rust',.01,(.05,.0,0)); box((0,2.3,1.35),(2.,1.7,1.5),'rust',.12,(.05,.07,.0),seg=1); box((0,3.17,1.6),(1.6,.06,.6),'dark',0,(.05,.07,0)); [box((s*1.01,2.35,1.65),(.05,1.,.55),'dark',0,(.05,.07,0)) for s in(-1,1)]; box((0,3.5,.75),(1.7,1.,.7),'rust',.1,(.12,.07,0),seg=1)
    box((0,-1.3,1.0),(2.05,3.9,.14),'wood2',.01,(.06,.05,.02)); box((-1.,-1.3,1.45),(.07,3.8,.8),'rust',0,(.06,-.16,0)); [cyl((s*.85,y,.25),(s*1.1,y,.3),.45,'rubber',12) for s,y in((1,2.4),(-1,2.4),(-1,-2.2))]; cyl((1.9,-1.7,.12),(2.0,-1.7,.32),.42,'rust',12)
def mp_boat():
    """fishing boat drawn up on the shore, 7 m"""
    st=[(-3.3,.95,.45),(-1.5,1.2,.25),(.6,1.2,.2),(2.3,.8,.35),(3.6,.06,.75)]; v=[];f=[]
    for y,w,z in st: v+=[(-w,y,1.35+.05*(y+1)**2*.3),(-w*.62,y,z),(w*.62,y,z),(w,y,1.35+.05*(y+1)**2*.3)]
    for i in range(4): f+=[(i*4+j,i*4+j+1,i*4+j+5,i*4+j+4) for j in range(3)]
    add(v,f+[(0,1,2,3)],'white'); add([(p[0]*.96,p[1],p[2]-.18) for k,p in enumerate(v) if k%4 in(0,3)],[(i*2,i*2+1,i*2+3,i*2+2) for i in range(4)],'wood'); box((0,-1.2,2.),(1.5,1.6,1.5),'clad',.04); box((0,-.37,2.25),(1.2,.05,.6),'window',0); box((0,-1.2,2.8),(1.8,2.,.1),'blue',.01); cyl((0,-2.2,1.2),(0,-2.2,4.4),.05,'wood',6); [box((s*.9,q,.1),(.4,.3,.6),'wood2',.01) for s in(-1,1) for q in(-1.8,1.4)]
def mp_jetty():
    """5 m wide wooden quay, 16 m out along Y"""
    for y in np.arange(-7.7,8,.62): box((0,y,1.05),(3.2,.56,.1),'wood' if int(y*3)%2 else 'wood2',0)
    for y in np.arange(-7.5,8,3): [cyl((s*1.5,y,-3),(s*1.5,y,1.9),.13,'wood2',7) for s in(-1,1)]; box((0,y,.92),(3.3,.16,.16),'wood2',0)
def mp_wall():
    """dry stone wall, 6 m along X"""
    R=random.Random(5)
    for z,h,w in((.05,.42,.62),(.42,.36,.52),(.75,.26,.44)):
        x=-3.
        while x<2.95: l=min(R.uniform(.42,.95),3-x); box((x+l/2,R.uniform(-.04,.04),z),(l-.02,w,h),'stone' if R.random()<.7 else 'concrete',.05,seg=1); x+=l
def mp_fence():
    for x in(-3,-1,1,3): cyl((x,0,-.4),(x,0,1.15),.055,'wood2',6)
    for z in(.45,.9): box((0,.05,z),(6.1,.04,.12),'wood',0)
def mp_light():
    """lighthouse with its keeper's room, 17 m"""
    cyl((0,0,-.6),(0,0,.5),3.,'concrete',20); cyl((0,0,.5),(0,0,13.4),2.05,'white',20,1.35); [cyl((0,0,z),(0,0,z+2.),2.07-(z-.5)*.0543,'red',20,2.07-(z+1.5)*.0543,cap=False) for z in(4.,9.)]; cyl((0,0,13.4),(0,0,13.6),2.1,'black',20); cyl((0,0,13.6),(0,0,15.4),1.05,'window',12); [cyl((2*math.cos(a),2*math.sin(a),13.6),(2*math.cos(a),2*math.sin(a),14.5),.03,'black',4) for a in np.linspace(0,6.283,12,endpoint=False)]; cyl((0,0,14.5),(0,0,14.55),2.02,'black',20); cyl((0,0,15.4),(0,0,16.5),1.4,'red',16,.1); box((0,2.05,1.55),(.95,.3,2.1),'blue',.02); [box((0,1.95-.054*z*.98,z+.4),(.5,.25,.8),'window',0) for z in(5.,9.)]
    n=len(PARTS); box((3.9,-1.2,1.4),(3.9,4.4,3.2),'white',0); mp_roof(3.9,4.4,3.,1.1,'tilered',.35); [o.data.transform(Matrix.Translation((3.9,-1.2,0))) for o in PARTS[n+1:]]; mp_win(3.9,1.,1.6,1.1,.9)
def mp_crop(mat='leaf',h=.75,wd=.5):
    """a 16 x 16 m piece of a planted field, rows along Y"""
    R=random.Random(3)
    for i in range(10):
        x=-7.2+i*1.6; v=[];f=[]; n=9
        for k in range(n): y=-8+16*k/(n-1); q=h*R.uniform(.8,1.15); c=R.uniform(-.1,.1); v+=[(x-wd+c,y,-.25),(x-wd*.55+c,y,q*.8),(x+c,y,q),(x+wd*.6+c,y,q*.75),(x+wd+c,y,-.25)]
        for k in range(n-1): f+=[(k*5+j,k*5+j+1,k*5+j+6,k*5+j+5) for j in range(4)]
        add(v,f,mat,ang=80)
def mp_corn(): mp_crop('rice',1.15,.6)
def mp_bale():
    for x,y,z in((-.75,0,.62),(.75,0,.62),(0,0,1.72)): cyl((x,-.6,z),(x,.6,z),.62,'straw',14); [cyl((x,s*.601,z),(x,s*.61,z),.40,'cut',12) for s in(-1,1)]
def mp_adit():
    """way into the old mine: timber frame in a stone face"""
    box((0,-2.,1.9),(8.4,3.,4.8),'stone',.25,seg=1); box((-3.2,-.6,1.),(2.4,1.8,3.),'stone',.3,(.1,.1,.2),seg=1); box((3.3,-.7,.8),(2.2,1.7,2.6),'stone',.3,(-.1,0,-.3),seg=1); box((0,-.42,1.35),(2.7,.2,2.9),'dark',0); [box((s*1.5,-.1,1.4),(.3,.4,3.),'wood',.02) for s in(-1,1)]; box((0,-.1,2.95),(3.7,.45,.35),'wood',.02); box((0,.05,1.3),(3.2,.08,.28),'wood2',0,(0,.5,0)); box((0,.1,1.3),(3.2,.08,.28),'wood2',0,(0,-.45,0)); [box((s*.4,2.6,.06),(.07,5.4,.1),'rust',0) for s in(-1,1)]; [box((0,y,.0),(1.3,.18,.1),'wood2',0) for y in np.arange(.4,5.3,.7)]; box((0,3.7,.75),(1.1,1.7,.8),'rust',.03,taper=(1.15,1.05))
def mp_rig():
    H=15.
    for x,y in((1,1),(-1,1),(-1,-1),(1,-1)): cyl((x*2.4,y*2.4,1.),(x*.5,y*.5,H),.10,'red',6)
    for k in range(6):
        z=1+k*2.33; q=2.4-1.9*k/6; e=2.4-1.9*(k+1)/6; c=[(q,q),(-q,q),(-q,-q),(q,-q)]; d=[(e,e),(-e,e),(-e,-e),(e,-e)]; [cyl((*c[i],z),(*d[(i+1)%4],z+2.33),.035,'steel',4,cap=False) for i in range(4)]; [cyl((*c[i],z),(*c[(i+1)%4],z),.045,'white',4,cap=False) for i in range(4)]
    box((0,0,.5),(6.4,6.4,1.),'steel',.02); cyl((0,0,1),(0,0,H-1),.09,'dark',6); box((0,0,H),(1.4,1.4,.4),'yellow',.02); box((-4.6,0,.9),(2.4,3.4,1.8),'blue',.04); cyl((4.6,-1.6,1.),(4.6,1.6,1.),.9,'can2',14); ball((0,0,H+.4),.14,'tail',8)
def mp_stall():
    for x in(-1.5,1.5): [cyl((x,y,0),(x,y,2.3+(.35 if y<0 else 0)),.045,'wood',6) for y in(-1,1)]
    box((0,0,2.5),(3.4,2.5,.06),'red',0,(.17,0,0)); [box((x,0,2.54),(.42,2.5,.05),'white',0,(.17,0,0)) for x in(-1.1,0,1.1)]; box((0,.5,.8),(2.9,1.1,.08),'wood',0); [box((-1.05+i*.7,.5,.95),(.6,.9,.24),('straw','leaf','red','amber')[i],.03,seg=1) for i in range(4)]; box((0,.95,.4),(2.8,.05,.75),'wood2',0)
def mp_scrap():
    """crushed bodies, three high"""
    R=random.Random(8)
    for z in range(3):
        for x in(-1.1,1.1): box((x+R.uniform(-.15,.15),R.uniform(-.2,.2),.45+z*.78),(1.9,3.9,.7),R.choice(('rust','can2','blue','red','clad')),.12,(0,R.uniform(-.04,.04),R.uniform(-.1,.1)),seg=1)
def mp_belt():
    """gravel conveyor with its heap"""
    box((0,.5,2.6),(.9,9.4,.25),'black',0,(.46,0,0)); [box((s*.5,.5,2.6),(.08,9.4,.35),'yellow',0,(.46,0,0)) for s in(-1,1)]; [cyl((s*.6,y,0),(s*.6,y,2.35+(y-.5)*.49),.07,'steel',6) for s in(-1,1) for y in(0.,3.2)]; box((0,-4.,1.2),(2.4,2.2,1.7),'yellow',.03,taper=(1.35,1.35)); cyl((0,6.4,-.2),(0,6.4,3.2),4.2,'stone',14,.35); cyl((4.4,3.6,-.2),(4.4,3.6,1.9),2.8,'concrete',12,.3)
def mp_dam():
    """weir with its sluice house, 22 m along X"""
    box((0,0,-1.3),(22,2.2,4.6),'concrete',.05); [box((x,1.5,-1.),(.8,1.6,5.),'concrete',.03) for x in(-8,-4,0,4,8)]; [box((x,.2,1.6),(2.6,.12,1.7),'rust',0) for x in(-6,-2,2)]; box((6.8,0,2.9),(4.6,3.8,3.6),'plaster',0); n=len(PARTS); mp_roof(4.6,3.8,4.7,1.1,'tile',.4); [o.data.transform(Matrix.Translation((6.8,0,0))) for o in PARTS[n:]]; mp_win(6.8,1.9,3.2,1.2,1.); [cyl((x,-.9,1.),(x,-.9,2.),.04,'steel',5) for x in np.arange(-10.5,4.5,2)]; box((-3.2,-.9,2.),(14.8,.05,.05),'steel',0)
def mp_sock():
    cyl((0,0,0),(0,0,5.4),.06,'white',8); cyl((0,.05,5.1),(0,1.9,4.7),.32,'amber',10,.16,cap=False)
MP=[('house',mp_house),('house2',mp_house2),('house3',mp_house3),('shop',mp_shop),('shrine',mp_shrine),('barn',mp_barn),('silo',mp_silo),('glasshouse',mp_glass),('watertower',mp_tower),('crane',mp_crane),('hangar',mp_hangar),('stack',mp_stack),('pipes',mp_pipes),('pipeline',mp_run),('wreck',mp_wreck),('boat',mp_boat),('jetty',mp_jetty),('wall',mp_wall),('fence',mp_fence),('lighthouse',mp_light),('crop',mp_crop),('corn',mp_corn),('bale',mp_bale),('adit',mp_adit),('rig',mp_rig),('stall',mp_stall),('scrap',mp_scrap),('belt',mp_belt),('weir',mp_dam),('sock',mp_sock)]

# ---- the settlements of 0.7: buildings with porches, balconies, gutters and real windows. Front to +Y, origin on the ground, stone base reaching well below it. Every function also makes its plain far version (".lo").
TW_M=dict(darkwin=(.035,.048,.060,.10,0,0,0), hedge=(.050,.115,.030,.90,0,0,0), signg=(.02,.15,.09,.55,0,0,0), signb=(.02,.06,.20,.55,0,0,0), awn=(.10,.24,.20,.80,0,0,0), cloth=(.72,.72,.70,.85,0,0,0), clothb=(.12,.22,.42,.85,0,0,0))
for _k,_v in TW_M.items(): M[_k]=_v; MI.append(_k)
FAR_=[False]; TW_N=[0]
def tw_lit(p=.42): TW_N[0]+=1; return (TW_N[0]*.6180339+TW_N[0]//7*.31)%1<p
def tw_bx(c,s,mat,rot=None): return box(c,s,mat,0,rot)
def tw_dt(c,s,mat,rot=None):
    """a small part, left out of the far version"""
    if not FAR_[0]: box(c,s,mat,0,rot)
def tw_win(x,y,z,w,h,ax='y',s=1,frame='white',lit=None,bars=(1,1),sill=True,shut=None):
    """window with a frame that stands out, bars, a sill and maybe shutters; the pane sits back"""
    lit=tw_lit() if lit is None else lit; pane='window' if lit else 'darkwin'
    def b(u,v,o,a,c,t,m):
        if ax=='y': box((x+u,y+s*o,z+v),(a,t,c),m,0)
        else: box((x+s*o,y+u,z+v),(t,a,c),m,0)
    if FAR_[0]: b(0,0,.01,w,h,.05,pane); return
    b(0,0,.005,w,h,.02,pane)
    for q in(-1,1): b(q*(w/2+.04),0,.045,.09,h+.18,.12,frame); b(0,q*(h/2+.045),.045,w,.09,.12,frame)
    for i in range(bars[0]): b(-w/2+w*(i+1)/(bars[0]+1),0,.03,.045,h,.05,frame)
    for i in range(bars[1]): b(0,-h/2+h*(i+1)/(bars[1]+1),.03,w,.04,.045,frame)
    if sill: b(0,-h/2-.115,.10,w+.30,.06,.24,'b_conc')
    if shut: [b(q*(w/2+.09+w*.25),0,.05,w*.5,h+.1,.05,shut) for q in(-1,1)]; [b(q*(w/2+.09+w*.25),v*h,.08,w*.42,.05,.02,'wood2') for q in(-1,1) for v in(-.3,.3)]
def tw_door(x,y,z,mat='wood2',w=1.0,h=2.1,s=1,ax='y',lamp=True,light=True):
    def b(u,v,o,a,c,t,m):
        if ax=='y': box((x+u,y+s*o,z+v),(a,t,c),m,0)
        else: box((x+s*o,y+u,z+v),(t,a,c),m,0)
    b(0,h/2,.03,w,h,.07,mat)
    if FAR_[0]: return
    for q in(-1,1): b(q*(w/2+.05),h/2,.05,.10,h+.1,.14,'white')
    b(0,h+.06,.05,w+.2,.12,.14,'white'); b(w*.38,h*.47,.09,.05,.16,.05,'steel'); b(0,.45,.075,w*.7,.5,.02,'wood'); b(0,h*.72,.07,w*.5,.45,.03,'window' if light else 'darkwin')
    if lamp: b(w/2+.32,h*.92,.10,.14,.24,.16,'window'); b(w/2+.32,h*.92+.15,.10,.20,.05,.22,'black')
def tw_gab(w,d,z,rise,roof,wall,over=.55,x=0,y=0,t=.14,turn=False,gut=True,barge='white',raf=True):
    """gabled roof with ridge, boards at the ends, rafters and gutters; ridge along X, or along Y when turned"""
    n=len(PARTS); W,D=(d,w) if turn else (w,d); ov=rise*over/(D/2); Y=D/2+over; X=W/2+over*.75
    mp_roof(W,D,z,rise,roof,over,t); mp_gable(W,D,z,rise,wall)
    if not FAR_[0]:
        tw_bx((0,0,z+rise+t),(2*X+.04,.30,.12),'steel' if roof.startswith('b_corr') else 'roofm'); L=math.hypot(Y,rise+ov); a=math.atan2(rise+ov,Y)
        for sx in(-1,1):
            for sy in(-1,1): box((sx*(X-.02),sy*Y/2,z+(rise-ov)/2+t*.4),(.06,L,.24),barge,0,(-sy*a,0,0))
        if raf:
            for k in range(int(W/.9)+1):
                q=-W/2+.1+k*(W-.2)/int(W/.9)
                for sy in(-1,1): box((q,sy*(D/2+over*.5),z-ov*.5-.07),(.07,over*1.06,.11),'wood2',0,(-sy*a,0,0))
        if gut:
            for sy in(-1,1): cyl((-X,sy*(Y+.05),z-ov+.03),(X,sy*(Y+.05),z-ov+.03),.065,'steel',6); [tube([(q*(W/2-.12),sy*(Y+.05),z-ov),(q*(W/2-.12),sy*(D/2+.07),z-ov-.35),(q*(W/2-.12),sy*(D/2+.07),.15)],.04,'steel',5) for q in((-1,) if sy>0 else (1,))]
    m=Matrix.Translation((x,y,0))@(Matrix.Rotation(math.pi/2,4,'Z') if turn else Matrix.Identity(4))
    for o in PARTS[n:]: o.data.transform(m)
def tw_base(w,d,h=.35,mat='b_stone',x=0,y=0,deep=2.2): tw_bx((x,y,(h-deep)/2),(w+.3,d+.3,h+deep),mat)
def tw_step(x,y,h,w=1.5,n=2,mat='b_conc'):
    for k in range(n): q=h*(n-k)/(n+1); tw_bx((x,y+.17+k*.32,q/2-.4),(w,.34,q+.8),mat)
def tw_rail(a,b,z,h=.95,mat='wood',gap=.17):
    """railing between two points on the floor plan"""
    L=math.hypot(b[0]-a[0],b[1]-a[1]); al=abs(b[0]-a[0])>abs(b[1]-a[1]); c=((a[0]+b[0])/2,(a[1]+b[1])/2); sz=lambda q,t:(q,t) if al else (t,q)
    if FAR_[0]: tw_bx((*c,z+h*.6),(*sz(L,.03),.5),mat); return
    tw_bx((*c,z+h),(*sz(L+.06,.09),.07),mat); tw_bx((*c,z+.14),(*sz(L,.05),.06),mat); n=max(1,int(L/gap))
    for i in range(1,n): t=i/n; tw_bx((a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,z+h/2+.05),(.035,.035,h-.12),mat)
def tw_porch(x,y,w,d,z,h,roof,floor='b_plank',mat='wood',rails=True,door=0,n=3):
    """veranda in front of the wall at y: floor, posts, lean-to roof, railing with a gap at the door"""
    tw_bx((x,y+d/2,z-.09),(w,d,.18),floor); tw_bx((x,y+d/2,z/2-.6),(w-.3,d-.3,z+.9),'b_stone'); box((x,y+d/2+.12,z+h+.16),(w+.5,d+.62,.09),roof,0,(-.17,0,0)); F=y+d-.12; X=[x-w/2+.1+(w-.2)*i/(n-1) for i in range(n)]
    for q in X: tw_bx((q,F,z+h/2-.08),(.14,.14,h-.02),mat); [tw_dt((q+s*.2,F,z+h-.32),(.06,.08,.5),mat,(0,s*.75,0)) for s in(-1,1)]
    tw_dt((x,F,z+h-.12),(w,.12,.16),mat)
    if rails:
        for a,b in((x-w/2+.1,x+door-.7),(x+door+.7,x+w/2-.1)):
            if b-a>.5: tw_rail((a,F),(b,F),z)
        for s in(-1,1): tw_rail((x+s*(w/2-.1),y+.1),(x+s*(w/2-.1),F),z)
def tw_chim(x,y,z0,z1,mat='b_brick',s=.62): tw_bx((x,y,(z0+z1)/2),(s,s*.85,z1-z0),mat); tw_dt((x,y,z1),(s+.16,s*.85+.16,.12),'b_conc'); [tw_dt((x+q,y,z1+.16),(.17,.17,.28),'b_tiler') for q in(-.15,.15)]
def tw_ac(x,y,z,s=1):
    if FAR_[0]: return
    box((x,y+s*.24,z),(.86,.34,.62),'white',.02); cyl((x-.1,y+s*.42,z),(x-.1,y+s*.43,z),.23,'black',10); tw_bx((x,y+s*.12,z-.36),(.7,.3,.05),'steel')
def tw_dish(x,y,z):
    if FAR_[0]: return
    cyl((x,y,z-.5),(x,y,z),.03,'steel',5); cyl((x,y,z),(x+.1,y+.12,z+.05),.06,'white',12,.36,cap=False); cyl((x,y,z),(x+.24,y+.30,z+.08),.012,'steel',4)
def tw_lean(x0,x1,y0,y1,z0,z1,wall,roof,base=True):
    """an annexe with one sloping roof, high at x0"""
    cx,cy=(x0+x1)/2,(y0+y1)/2; w,d=abs(x1-x0),abs(y1-y0); add([(x,y,z) for y in(y0,y1) for x,z in((x0,-2),(x1,-2),(x1,z1),(x0,z0))],[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],wall); a=math.atan2(z0-z1,w); s=1 if x1>x0 else -1; box((cx+s*.2,cy,(z0+z1)/2+.08-.2*math.tan(a)),(math.hypot(w,z0-z1)+.5,d+.6,.10),roof,0,(0,s*a,0))
def tw_house(wall,roof,trim='white',door='signb',w=8.6,d=6.8,up=True,balc=True,shut=None):
    """two storeys, porch on the left, bay window, balcony above, chimney, side annexe"""
    H=2.75; z=.45; T=z+H*(2 if up else 1); tw_base(w,d,z); tw_bx((0,0,z+(T-z)/2),(w,d,T-z),wall); tw_gab(w,d,T,1.9,roof,wall,barge=trim)
    if up: tw_dt((0,0,z+H),(w+.12,d+.12,.20),trim)
    [tw_dt((sx*(w/2-.02),sy*(d/2-.02),(T+z)/2),(.18,.18,T-z),trim) for sx in(-1,1) for sy in(-1,1)]
    f=d/2; tw_door(-1.9,f,z,door); tw_porch(-1.9,f,4.0,1.7,z,2.35,roof,door=0); tw_step(-1.9,f+1.7,z)
    tw_bx((2.1,f+.35,z+1.05),(2.5,.7,2.1),wall); box((2.1,f+.42,z+2.22),(2.8,.95,.12),roof,0,(-.2,0,0)); tw_win(2.1,f+.7,z+1.35,2.0,1.15,frame=trim,lit=True,bars=(2,1)); [tw_win(2.1+s*1.25,f+.36,z+1.35,.42,1.15,'x',s,trim,True,(0,1),False) for s in(-1,1)]
    if up:
        if balc: tw_bx((2.1,f+.55,z+H+.04),(3.2,1.1,.14),'b_plank'); tw_rail((.55,f+1.05),(3.65,f+1.05),z+H+.1,mat=trim); [tw_rail((q,f+.05),(q,f+1.05),z+H+.1,mat=trim) for q in(.55,3.65)]; tw_door(2.1,f,z+H+.1,'white',1.3,2.0,lamp=False); [tw_dt((q,f+.5,z+H-.3),(.1,.9,.1),trim,(.5,0,0)) for q in(.8,3.4)]
        tw_win(-2.0,f,z+H+1.45,1.5,1.2,frame=trim,shut=shut); [tw_win(x,-f,z+H+1.45,1.1,1.1,'y',-1,trim,shut=shut) for x in(-2.4,.3,2.8)]; [tw_win(s*w/2,.4,z+H+1.45,1.2,1.1,'x',s,trim) for s in(-1,1)]
    tw_win(-w/2,-1.,z+1.45,1.4,1.1,'x',-1,trim); [tw_win(x,-f,z+1.5,1.2,1.0,'y',-1,trim) for x in(-2.4,2.6)]; tw_door(.4,-f,z,'wood',.9,2.0,-1); tw_win(0,-f,T+.55,.8,.7,'y',-1,trim) if 0 else None
    [tw_win(s*w/2,0,T+.55,.8,.75,'x',s,trim,sill=False) for s in(-1,1)]; tw_chim(w*.28,-1.1,T,T+2.5); tw_ac(-3.4,-f,z+.6,-1); tw_dish(w/2-.3,-f+.5,T+.9)
    tw_lean(w/2,w/2+2.2,-f+.3,.6,2.7,2.1,'b_plank',roof); tw_dt((w/2+1.1,.63,1.2),(1.1,.06,1.9),'wood2'); tw_dt((w/2+1.9,1.0,.5),(.5,.6,.9),'can2')
def tw_town(): tw_house('b_cladw','b_tile','white','signb',shut='signb')
def tw_townb(): TW_N[0]+=3; tw_house('b_plast','b_tiler','wood','red',9.2,6.6)
def tw_townc(): TW_N[0]+=5; tw_house('b_brick','b_shing','white','signg',8.2,7.0,True,False)
def tw_cott(wall='b_clad',roof='b_shing',trim='white',door='red'):
    """low cottage with a crossing gable and a porch"""
    w,d,z,H=9.2,6.0,.4,2.6; f=d/2; tw_base(w,d,z); tw_bx((0,0,z+H/2),(w,d,H),wall); tw_gab(w,d,z+H,1.9,roof,wall,barge=trim); tw_base(3.4,2.,z,x=2.5,y=f+.8); tw_bx((2.5,f+.9,z+H/2),(3.4,1.9,H),wall); tw_gab(3.4,3.8,z+H,1.35,roof,wall,.4,2.5,f,turn=True,gut=False,barge=trim)
    tw_win(2.5,f+1.85,z+1.45,1.7,1.25,frame=trim,lit=True,bars=(2,1),shut=door); tw_win(2.5,f+1.85,z+H+.5,.6,.55,frame=trim,sill=False); tw_door(-.6,f,z,door); tw_porch(-1.7,f,4.6,1.6,z,2.25,roof,door=1.1); tw_step(-.6,f+1.6,z); tw_win(-2.9,f,z+1.45,1.3,1.1,frame=trim)
    [tw_win(s*w/2,-.3,z+1.45,1.2,1.1,'x',s,trim) for s in(-1,1)]; [tw_win(x,-f,z+1.5,1.1,1.,'y',-1,trim) for x in(-3,-.4,2.6)]; tw_chim(-2.6,-.9,z+H,z+H+2.7,'b_stone'); tw_bx((-w/2-.35,-1.6,.8),(.6,1.6,1.9),'wood'); tw_ac(1.2,-f,1.0,-1); tw_dish(-w/2+.4,-1.9,z+H+1.4)
def tw_cottb(): TW_N[0]+=2; tw_cott('b_cladb','b_tile','white','wood2')
def tw_north(wall='b_plank',roof='b_shing',trim='wood2',door='red'):
    """timber house with a steep roof and deep eaves for heavy snow, logs under the eaves, drying loft"""
    w,d,z,H=7.4,7.6,.7,2.6; f=d/2; tw_base(w,d,z); tw_bx((0,0,z+H/2),(w,d,H),wall); tw_gab(w,d,z+H,4.1,roof,wall,.95,turn=True,barge=trim); T=z+H
    [tw_dt((sx*(w/2+.02),sy*(f+.02),z+H/2),(.24,.24,H),trim) for sx in(-1,1) for sy in(-1,1)]; tw_dt((0,f+.03,T+.05),(w+.2,.12,.24),trim); tw_door(-.2,f,z,door); tw_win(-2.3,f,z+1.4,1.2,1.1,frame=trim,lit=True,shut='signg'); tw_win(2.1,f,z+1.4,1.2,1.1,frame=trim,shut='signg')
    tw_bx((0,f+.65,T+.12),(5.6,1.3,.14),'b_plank'); tw_rail((-2.7,f+1.22),(2.7,f+1.22),T+.2,mat=trim,gap=.24); [tw_rail((q,f+.05),(q,f+1.22),T+.2,mat=trim,gap=.24) for q in(-2.7,2.7)]; [tw_bx((q,f+1.2,(z+T)/2+.2),(.17,.17,H+.4),trim) for q in(-2.7,2.7)]; tw_door(0,f,T+.2,'wood',.9,1.9,lamp=False); [tw_win(q,f,T+1.4,.7,.8,frame=trim,sill=False) for q in(-1.35,1.35)]
    tw_bx((0,f+.7,z-.1),(5.8,1.4,.16),'b_plank'); tw_step(-.2,f+1.4,z,n=3); [tw_win(s*w/2,q,z+1.4,1.1,1.,'x',s,trim) for s in(-1,1) for q in(-2,1.2)]; tw_win(0,-f,z+1.4,1.4,1.,'y',-1,trim); tw_win(0,-f,T+1.3,.9,.9,'y',-1,trim,sill=False); tw_chim(1.4,-1.4,T+1.,T+5.0,'b_stone',.8)
    if FAR_[0]: tw_bx((-w/2-.45,0,.9),(.6,4.6,1.5),'wood')
    else: [cyl((-w/2-.75,-2.2+i*.31+(k%2)*.15,.35+k*.27),(-w/2-.15,-2.2+i*.31+(k%2)*.15,.35+k*.27),.14,'cut' if (i+k)%3 else 'wood',6) for k in range(5) for i in range(14)]
def tw_northb(): TW_N[0]+=4; tw_north('b_cladr','b_corr','white','wood2')
def tw_coast(wall='b_plast',roof='b_tile'):
    """harbour house on a sea wall base, with a boat shed built on and nets on the rail"""
    w,d,z,H=7.4,6.4,.6,2.7; f=d/2; T=z+H; tw_base(w,d,z); tw_bx((0,0,z+H/2),(w,d,H),wall); tw_bx((-1.1,-.3,T+1.2),(w*.66,d*.8,2.4),wall); tw_gab(w*.66,d*.8,T+2.4,1.25,roof,wall,.6,-1.1,-.3); box((1.3,0,T+.35),(w+.0,d+1.1,.12),roof,0,(0,.13,0)); tw_dt((0,f+.02,z+.35),(w,.06,.7),'b_plank')
    tw_door(1.6,f,z,'signb'); box((1.6,f+.7,z+2.4),(2.2,1.4,.09),roof,0,(-.2,0,0)); [tw_bx((q,f+1.25,z+1.1),(.11,.11,2.2),'wood') for q in(.65,2.55)]; tw_step(1.6,f+.2,z,1.8,3); tw_win(-1.6,f,z+1.45,1.9,1.2,frame='wood',lit=True,bars=(3,1)); [tw_win(q,d*.4-.3,T+1.35,1.1,1.05,frame='wood',shut='signb') for q in(-2.4,.2)]; tw_win(-w/2,0,z+1.45,1.3,1.1,'x',-1,'wood'); tw_win(-1.1-w*.33,-.3,T+1.3,1.1,1.,'x',-1,'wood'); [tw_win(q,-f,z+1.5,1.1,1.,'y',-1,'wood') for q in(-2,1)]; tw_ac(-.6,-f,z+.5,-1); tw_ac(2.6,-f,z+1.6,-1)
    tw_bx((w/2+2.,-.2,1.35),(4.,5.4,4.2),'b_corr'); tw_gab(4.,5.4,3.45,1.0,'b_corrr','b_corr',.35,w/2+2.,-.2,turn=True,gut=False,raf=False); tw_bx((w/2+2.,2.53,1.35),(3.1,.06,2.5),'dark'); [tw_dt((w/2+2.+s*1.75,2.62,1.35),(.5,.08,2.6),'b_plank') for s in(-1,1)]; add([(w/2+2+q*a,y,h) for y,a,h in((1.2,.8,.9),(3.6,.72,.95),(4.7,.05,1.15)) for q in(-1,1)]+[(w/2+2,y,.3) for y in(1.2,3.6,4.5)],[(0,1,3,2),(2,3,5,4),(0,2,7,6),(1,3,7,6),(2,4,8,7),(3,5,8,7)],'red'); tw_chim(-2.6,-1.4,T+2.4,T+4.5)
def tw_coastb(): TW_N[0]+=6; tw_coast('b_cladw','b_tiler')
def tw_farm():
    """farmhouse under thatch with a long veranda"""
    w,d,z,H=11.,7.,.55,2.5; f=d/2; T=z+H; tw_base(w,d,z); tw_bx((0,0,z+H/2),(w,d,H),'b_plast'); add([(sx*a,sy*b,h) for h,a,b in((T-.35,w/2+1.2,f+1.2),(T+2.7,w/2-1.0,.35),(T+3.05,w/2-1.2,.0)) for sx,sy in((-1,-1),(1,-1),(1,1),(-1,1))],[(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7),(4,5,9,8),(5,6,10,9),(6,7,11,10),(7,4,8,11),(0,1,2,3)],'b_thatch'); tw_bx((0,0,T-.33),(w+2.42,2*f+2.42,.26),'b_thatch'); tw_bx((0,0,T+3.05),(w-1.6,.5,.35),'b_thatch'); [tw_dt((q,0,T+3.2),(.12,1.0,.14),'wood2',(0,0,0)) for q in np.linspace(-4.2,4.2,8)]
    [tw_dt((q,f+.02,z+H/2),(.16,.08,H),'wood2') for q in np.linspace(-w/2+.1,w/2-.1,7)]; tw_dt((0,f+.02,z+1.0),(w,.07,.12),'wood2'); tw_bx((0,f+.75,z-.08),(w,1.5,.16),'b_plank'); [tw_bx((q,f+1.35,(z+T)/2-.4),(.16,.16,H+1.0),'wood') for q in np.linspace(-w/2+.15,w/2-.15,5)]; tw_step(0,f+1.5,z); tw_door(0,f,z,'wood2',1.5,2.0); [tw_win(q,f,z+1.4,1.6,1.1,frame='wood',lit=q<0,bars=(3,2)) for q in(-3.6,3.6)]; [tw_win(s*w/2,0,z+1.4,1.3,1.,'x',s,'wood') for s in(-1,1)]; [tw_win(q,-f,z+1.4,1.1,1.,'y',-1,'wood') for q in(-3.4,0,3.4)]; tw_dt((3.2,f+.7,z+.2),(1.5,.4,.4),'wood'); [cyl((-4.6+i*.45,f+1.1,z),(-4.6+i*.45,f+1.1,z+.38),.17,('b_tiler','can2','b_tiler')[i],8) for i in range(3) if not FAR_[0]]; tw_chim(2.2,-1.2,T+1,T+3.7,'b_stone')
def tw_dune(wall='b_plast',cloth='red'):
    """flat roofed block house with parapet, awning, roof tank and an outside stair"""
    w,d,z,H=8.4,7.2,.3,3.1; f=d/2; T=z+H; tw_base(w,d,z,'b_block'); tw_bx((0,0,z+H/2),(w,d,H),wall); [tw_bx((0,s*(f-.1),T+.3),(w,.2,.6),wall) for s in(-1,1)]; [tw_bx((s*(w/2-.1),0,T+.3),(.2,d-.4,.6),wall) for s in(-1,1)]; tw_dt((0,0,T+.03),(w-.3,d-.3,.05),'b_conc'); [tw_dt((q,f+.14,T-.35),(.14,.5,.14),'wood2') for q in np.linspace(-3.6,3.6,9)]
    tw_bx((-1.9,-1.2,T+1.2),(3.6,3.8,2.4),wall); tw_bx((-1.9,-1.2,T+2.45),(3.9,4.1,.16),'b_conc'); tw_win(-1.9,.7,T+1.4,1.2,.9,frame='wood'); tw_door(-.75,.7,T+.05,'signb',.85,1.95,lamp=False); cyl((2.7,-2.1,T+.5),(2.7,-2.1,T+1.9),.75,'black' if not FAR_[0] else 'can2',12); [tw_dt((2.7+a*.6,-2.1+b*.6,T+.3),(.1,.1,.5),'steel') for a in(-1,1) for b in(-1,1)]
    tw_door(.6,f,z,'signb',1.1,2.2); tw_step(.6,f,z,1.7,1); box((-.2,f+1.15,z+2.62),(6.6,2.3,.05),cloth,0,(-.16,0,0)); [tw_dt((-3.05+i*1.14,f+1.15,z+2.65),(.55,2.3,.05),'white',(-.16,0,0)) for i in range(6)]; [cyl((q,f+2.2,-1),(q,f+2.2,z+2.42),.05,'steel',6) for q in(-3.3,-.2,2.9)]; tw_win(-2.3,f,z+1.65,1.3,1.1,frame='wood',lit=True,shut='wood2'); tw_win(2.9,f,z+1.65,.9,1.1,frame='wood',shut='wood2'); [tw_win(-w/2,q,z+1.9,.8,.8,'x',-1,'wood') for q in(-1.8,1.4)]; [tw_win(q,-f,z+1.9,.8,.8,'y',-1,'wood') for q in(-2.5,0,2.5)]
    n=9; [tw_bx((w/2+.55,-2.9+i*.55,(T)*(i+1)/n/2-.3),(1.1,.55,T*(i+1)/n+.6),wall) for i in range(n)] if not FAR_[0] else tw_bx((w/2+.55,0,T/2),(1.1,5,T*.6),wall); tw_dt((-3.2,f+.6,z+.25),(1.6,.5,.45),'wood'); tw_ac(-3.,-f,z+.7,-1); tw_dish(1.2,2.2,T+1.1)
def tw_duneb(): TW_N[0]+=3; tw_dune('b_block','awn')
def tw_stilt(wall='b_plank',roof='b_corr'):
    """fisher's house on posts above the marsh, with a deck all round, ladder, nets and a boat below"""
    z,H=2.3,2.5; w,d=7.,5.6; f=d/2; [cyl((x,y,-3),(x,y,z),.14,'wood2',7) for x in(-4.1,-1.4,1.4,4.1) for y in(-3.2,0,4.4)]; [tw_dt((x,.6,z-.5),(.08,8.6,.12),'wood2',(.25*s,0,0)) for x in(-4.1,4.1) for s in(-1,1)]; tw_bx((0,.6,z),(9.,8.2,.2),'b_plank'); tw_bx((0,0,z+.1+H/2),(w,d,H),wall); T=z+.1+H; tw_gab(w,d,T,1.7,roof,wall,.7,barge='wood2')
    tw_rail((-4.4,4.6),(-1.2,4.6),z+.1); tw_rail((.4,4.6),(4.4,4.6),z+.1); [tw_rail((s*4.4,-3.4),(s*4.4,4.6),z+.1) for s in(-1,1)]; box((0,f+1.0,T-.12),(6.6,2.1,.08),roof,0,(-.16,0,0)); [tw_bx((q,f+1.85,z+1.2),(.11,.11,2.3),'wood') for q in(-3.1,0,3.1)]; tw_door(-.4,f,z+.1,'signg'); tw_win(-2.3,f,z+1.5,1.3,1.,frame='white',lit=True); tw_win(2.,f,z+1.5,1.5,1.,frame='white'); [tw_win(s*w/2,0,z+1.5,1.2,1.,'x',s,'white') for s in(-1,1)]; [tw_win(q,-f,z+1.5,1.,.9,'y',-1,'white') for q in(-1.9,1.9)]
    n=8; [tw_dt((-.4,4.7+i*.33,z-.12-i*.29),(1.4,.30,.08),'b_plank') for i in range(n)]; [box((-.4+s*.72,5.85,z-1.15),(.08,3.5,.22),'wood2',0,(-.72,0,0)) for s in(-1,1)]; [cyl((-2.8+i*.8,4.72,z+.45),(-2.8+i*.8,4.86,z+.45),.24,('red','white','amber')[i%3],10) for i in range(3) if not FAR_[0]]; tw_dt((3.,4.68,z+.65),(1.9,.05,.8),'awn'); cyl((2.4,-1.4,T+.8),(2.4,-1.4,T+2.6),.11,'steel',7); tw_dish(-w/2+.4,1.2,T+1.2); cyl((-4.7,-2.4,z+.1),(-4.7,-2.4,z+1.4),.5,'can2',10) if not FAR_[0] else None
def tw_stiltb(): TW_N[0]+=5; tw_stilt('b_cladb','b_thatch')
def tw_shophouse(wall='b_plast',cloth='awn',sign='signg',top='b_clad'):
    """shop below, home above: wide panes, awning, hanging sign, balcony with washing, tank on the flat roof"""
    w,d,H,z=8.4,9.,3.3,.22; f=d/2; T=z+H+2.9; tw_base(w,d,z,'b_conc'); tw_bx((0,-.2,z+H/2),(w,d-.4,H),wall); tw_bx((0,-.0,z+H+1.45),(w,d,2.9),top); tw_bx((0,0,T+.2),(w+.25,d+.25,.4),'b_conc'); [tw_bx((s*(w/2-.2),f-.05,z+H/2),(.42,.5,H),wall) for s in(-1,1)]; tw_dt((0,f,z+H+.02),(w+.1,.3,.24),'b_conc')
    tw_bx((0,f-.36,.65),(w-.8,.12,.75),'b_plank'); [tw_win(q,f-.4,z+1.75,1.75,1.7,frame='wood2',lit=True,bars=(0,0),sill=False) for q in(-2.9,-.95)]; tw_win(3.0,f-.4,z+1.75,1.35,1.7,frame='wood2',lit=True,bars=(0,0),sill=False); tw_door(1.35,f-.4,z,'wood',1.25,2.4,lamp=False); tw_bx((0,f+.14,z+2.95),(6.4,.12,.62),sign); tw_dt((0,f+.12,z+2.95),(6.6,.10,.74),'white')
    box((0,f+.95,z+2.45),(w-.4,1.9,.05),cloth,0,(-.24,0,0)); [tw_dt((-3.5+i*1.0,f+.95,z+2.48),(.48,1.9,.05),'white',(-.24,0,0)) for i in range(8)]; tw_dt((0,f+1.86,z+2.1),(w-.4,.04,.24),cloth); [tw_dt((s*(w/2-.3),f+.9,z+2.2),(.04,1.8,.04),'steel') for s in(-1,1)]
    tw_bx((-1.6,f+.55,z+H+.12),(4.4,1.1,.14),'b_conc'); tw_rail((-3.75,f+1.05),(.55,f+1.05),z+H+.2,mat='steel'); [tw_rail((q,f),(q,f+1.05),z+H+.2,mat='steel') for q in(-3.75,.55)]; tw_door(-2.7,f,z+H+.2,'white',.9,2.0,lamp=False); tw_win(-.8,f,z+H+1.5,1.4,1.15,frame='white'); tw_win(2.5,f,z+H+1.5,1.5,1.2,frame='white',lit=True); [tw_dt((-3.2+i*.62,f+.98,z+H+1.45),(.5,.03,.6),('cloth','clothb','cloth','red')[i]) for i in range(4)]; tw_dt((-2.2,f+.98,z+H+1.77),(3.2,.02,.02),'black')
    [tw_win(s*w/2,q,z+H+1.5,1.1,1.1,'x',s,'white') for s in(-1,1) for q in(-2.4,1.6)]; [tw_win(q,-f,z+H+1.5,1.1,1.,'y',-1,'white') for q in(-2.4,0,2.4)]; tw_door(2.6,-f,z,'steel',1.,2.1,-1); tw_ac(-2.,-f,1.1,-1); tw_ac(.3,-f,z+H+.5,-1); cyl((2.2,-2,T+.7),(2.2,-2,T+2.1),.8,'can2',12); [tw_dt((2.2+a*.6,-2+b*.6,T+.5),(.09,.09,.6),'steel') for a in(-1,1) for b in(-1,1)]; tw_dt((-2,-1.5,T+.8),(1.6,1.2,.9),'steel'); tw_dish(-3.4,3.2,T+1.1)
    tw_dt((w/2+.02,f+.55,z+H+.9),(.08,.9,.9),'white'); tw_dt((w/2+.02,f+.55,z+H+.9),(.12,.76,.76),sign); [tw_dt((-3.4+i*.75,f+.35,.42),(.62,.5,.4),'wood') for i in range(3)]; [tw_dt((-3.4+i*.75,f+.35,.66),(.52,.4,.12),('red','amber','leaf')[i]) for i in range(3)]
def tw_shopb(): TW_N[0]+=2; tw_shophouse('b_brick','red','signb','b_brick')
def tw_shopc(): TW_N[0]+=6; tw_shophouse('b_cladw','clothb','wood2','b_plast')
def tw_inn():
    """roadside inn: long two storey house, gallery along the upper rooms, lit porch, big chimney"""
    w,d,z,H=15.,7.6,.45,2.8; f=d/2; T=z+2*H; tw_base(w,d,z); tw_bx((0,0,z+H/2),(w,d,H),'b_stone'); tw_bx((0,0,z+H*1.5),(w,d,H),'b_plank'); tw_gab(w,d,T,2.6,'b_tile','b_plank',.8,barge='wood2'); tw_bx((0,f+.8,z+H),(w,1.6,.16),'b_plank'); q_=np.linspace(-w/2+.15,w/2-.15,6)
    [tw_bx((q,f+1.5,T/2-.2),(.18,.18,T+.2),'wood') for q in q_]; tw_rail((-w/2+.1,f+1.5),(w/2-.1,f+1.5),z+H+.08,gap=.25); box((0,f+1.0,T-.1),(w+.8,2.2,.1),'b_tile',0,(-.2,0,0)); tw_bx((0,f+.8,z-.09),(w,1.6,.18),'b_plank'); tw_step(0,f+1.6,z,2.6); tw_door(0,f,z,'signg',1.7,2.2); [tw_win(q,f,z+1.45,1.7,1.35,frame='white',lit=True,bars=(2,1)) for q in(-5.6,-3.1,3.1,5.6)]
    for i,q in enumerate((-6,-3,0,3,6)): tw_door(q-.6,f,z+H+.08,'wood2',.85,2.0,lamp=i%2==0,light=i%3==0); tw_win(q+.7,f,z+H+1.45,.95,1.1,frame='white')
    [tw_win(q,-f,z+1.5+H*k,1.2,1.1,'y',-1,'white') for q in(-5.5,-2,2,5.5) for k in(0,1)]; [tw_win(s*w/2,q,z+1.5+H*k,1.1,1.1,'x',s,'white') for s in(-1,1) for q in(-1.8,1.4) for k in(0,1)]; tw_chim(-4.6,-1.4,T,T+4.1,'b_stone',1.0); tw_bx((0,f+2.42,z+2.72),(4.2,.1,.6),'signg'); box((0,f+2.1,z+3.1),(4.8,1.2,.1),'b_tile',0,(-.25,0,0)); [tw_bx((s*2.1,f+2.45,z+1.2),(.16,.16,3.2),'wood') for s in(-1,1)]; [tw_ac(q,-f,z+.5,-1) for q in(-3.7,3.7)]; tw_dt((4.4,f+1.1,z+.3),(2.,.45,.08),'wood'); [tw_dt((4.4+s*.8,f+1.1,z+.14),(.08,.4,.3),'wood') for s in(-1,1)]
def tw_gar():
    """workshop with two bays, one door up: a lift, tool wall and tyres inside"""
    w,d,H=12.,8.4,4.2; f=d/2; tw_base(w,d,.08,'b_conc'); [tw_bx((s*(w/2-.1),0,H/2),(.2,d,H),'b_block') for s in(-1,1)]; tw_bx((0,-f+.1,H/2),(w-.4,.2,H),'b_block'); tw_bx((0,0,.06),(w-.3,d-.2,.1),'b_conc'); [tw_bx((q,f-.12,1.65),(t,.24,3.3),'b_block') for q,t in((-w/2+.4,.8),(0,.7),(w/2-1.5,3.))]; tw_bx((0,f-.12,3.75),(w,.24,.95),'b_corr'); tw_bx((0,0,H+.12),(w-.05,d-.05,.1),'dark'); box((0,.1,H+.42),(w+.7,d+1.,.12),'b_corr',0,(.045,0,0)); tw_dt((0,f+.62,H+.65),(w+.7,.06,.3),'red')
    tw_bx((1.65,f-.3,1.65),(2.6,.06,3.2),'b_corrg'); tw_bx((-2.95,f-.6,3.2),(4.2,.7,.5),'steel'); tw_door(w/2-1.7,f,.08,'signb'); tw_win(w/2-.55,f,1.7,.7,1.,frame='white',lit=True); tw_bx((-1.6,f+.06,3.85),(6.,.1,.62),'signb')
    if not FAR_[0]:
        tw_bx((-3,-f+.35,.95),(4.6,.6,.9),'red'); tw_bx((-3,-f+.35,1.43),(4.7,.7,.06),'steel'); tw_bx((-3,-f+.24,2.3),(4.4,.05,1.2),'wood'); [tw_bx((-4.8+i*.42,-f+.29,2.3+(i%3-1)*.25),(.06,.04,.45),'steel') for i in range(10)]; [tw_bx((-3+s*1.45,-.2,1.5),(.3,.45,2.9),'yellow') for s in(-1,1)]; box((-3,-.2,1.75),(1.6,3.6,.75),'blue',.12); box((-3,-.5,2.3),(1.45,1.9,.6),'darkwin',.12); [cyl((-3+s*.7,y,1.3),(-3+s*.9,y,1.3),.36,'rubber',12) for s in(-1,1) for y in(-1.4,1.)]; tw_bx((-3,0,H-.02),(1.8,.25,.08),'window')
        [cyl((w/2+.55,1.8-j*.9,i*.24),(w/2+.55,1.8-j*.9,.22+i*.24),.40,'rubber',12) for j in range(3) for i in range(4-j)]; [cyl((-w/2-.5,q,0),(-w/2-.5,q,.9),.29,'signb' if q<0 else 'red',10) for q in(-1.2,-.5,.4)]; tw_ac(w/2-2.5,-f,2.8,-1); cyl((3,-2,H+.4),(3,-2,H+1.3),.2,'steel',8)
    else: tw_bx((-3,-.2,1.5),(3.,3.6,2.),'dark')
def tw_clock(x,y,z,r,ax=(0,1)):
    n=(ax[0],ax[1]); cyl((x,y,z),(x+n[0]*.06,y+n[1]*.06,z),r*1.12,'wood2',20 if not FAR_[0] else 8); cyl((x+n[0]*.05,y+n[1]*.05,z),(x+n[0]*.09,y+n[1]*.09,z),r,'window' if 0 else 'white',20 if not FAR_[0] else 8)
    if FAR_[0]: return
    t=(-n[1],n[0]); P_=lambda a,q,o:(x+n[0]*o+t[0]*math.sin(a)*q,y+n[1]*o+t[1]*math.sin(a)*q,z+math.cos(a)*q)
    for k in range(12): cyl(P_(k*math.pi/6,r*.78,.10),P_(k*math.pi/6,r*.93,.10),.028,'black',4)
    cyl(P_(0,0,.11),P_(-1.0,r*.5,.11),.04,'black',4); cyl(P_(0,0,.12),P_(2.1,r*.78,.12),.028,'black',4)
def tw_hall():
    """town hall: five windows wide, columns at the door, clock tower"""
    w,d,z,H=16.,9.,.8,3.3; f=d/2; T=z+2*H; tw_base(w,d,z); tw_bx((0,0,z+H),(w,d,2*H),'b_plast'); tw_gab(w,d,T,2.3,'b_tiler','b_plast',.6,barge='b_conc'); tw_dt((0,0,z+H),(w+.2,d+.2,.22),'b_conc'); [tw_dt((sx*(w/2-.1),sy*(f-.1),z+H),(.5,.5,2*H),'b_stone') for sx in(-1,1) for sy in(-1,1)]; tw_bx((0,f+.9,z/2-.6),(6.,1.8,z+1.2),'b_stone'); tw_step(0,f+1.8,z,5.,4,'b_stone'); [cyl((q,f+1.4,z),(q,f+1.4,z+H),.2,'white',10) for q in(-2.4,-.9,.9,2.4)]; tw_bx((0,f+.95,z+H+.12),(5.8,1.9,.3),'b_conc'); tw_rail((-2.8,f+1.8),(2.8,f+1.8),z+H+.27,mat='white')
    tw_bx((0,f+.95,z+H-.25),(4.6,1.95,.5),'signb'); tw_door(0,f,z,'wood2',1.8,2.5,lamp=True); tw_door(0,f,z+H+.27,'white',1.4,2.1,lamp=False); [tw_win(q,f,z+1.75+H*k,1.3,1.75,frame='white',bars=(1,2),lit=(k==0 and abs(q)<5) or None) for q in(-6.2,-3.9,3.9,6.2) for k in(0,1)]; [tw_win(q,-f,z+1.75+H*k,1.2,1.6,'y',-1,'white') for q in(-6,-3,0,3,6) for k in(0,1)]; [tw_win(s*w/2,q,z+1.75+H*k,1.2,1.6,'x',s,'white') for s in(-1,1) for q in(-2.2,2.2) for k in(0,1)]
    tw_bx((0,1.6,T+2.4),(3.2,3.2,5.6),'b_plast'); tw_bx((0,1.6,T+5.3),(3.7,3.7,.3),'b_conc'); add([(sx*1.95,1.6+sy*1.95,T+5.4) for sx,sy in((-1,-1),(1,-1),(1,1),(-1,1))]+[(0,1.6,T+8.4)],[(0,1,4),(1,2,4),(2,3,4),(3,0,4),(0,1,2,3)],'b_tiler'); tw_dt((0,1.6,T+8.7),(.06,.06,1.2),'steel'); tw_clock(0,3.2,T+3.9,1.05); tw_clock(1.6,1.6,T+3.9,1.05,(1,0)); tw_clock(-1.6,1.6,T+3.9,1.05,(-1,0)); tw_chim(-6,-1.5,T+.8,T+3.4)
def tw_school():
    """school or clinic: long and low with a glazed entrance"""
    w,d,z,H=18.,7.6,.35,3.1; f=d/2; T=z+H; tw_base(w,d,z,'b_conc'); tw_bx((0,0,z+H/2),(w,d,H),'b_cladw'); tw_dt((0,0,z+.45),(w+.06,d+.06,.9),'b_brick'); tw_gab(w,d,T,1.7,'b_corrg','b_cladw',.7,barge='white'); tw_bx((-3.,f+1.,T/2),(4.2,2.,T),'b_brick'); tw_gab(4.2,4.4,T,1.2,'b_corrg','b_cladw',.4,-3.,f,turn=True,gut=False); tw_win(-3.,f+2.,z+1.35,3.2,2.3,frame='white',lit=True,bars=(3,1),sill=False); tw_step(-3.,f+2.,z,3.6,1); tw_clock(-3,f+2.02,T+.45,.42); [tw_win(q,f,z+1.75,2.,1.5,frame='white',bars=(2,1)) for q in(-7.3,1.2,4.,6.9)]; [tw_win(q,-f,z+1.75,2.,1.5,'y',-1,'white',bars=(2,1)) for q in(-7,-3.5,0,3.5,7)]; [tw_win(s*w/2,0,z+1.75,1.6,1.4,'x',s,'white') for s in(-1,1)]; [tw_ac(q,-f,z+.55,-1) for q in(-5,2)]
def tw_ware():
    """warehouse with a loading ramp and roller doors"""
    w,d,H=18.,12.,5.2; f=d/2; tw_base(w,d,.9,'b_conc'); tw_bx((0,0,.9+H/2),(w,d,H),'b_corr'); tw_gab(w,d,.9+H,1.9,'b_corrr','b_corr',.5,raf=False,barge='red'); tw_bx((0,f+1.1,.1),(w,2.2,1.6),'b_conc'); tw_dt((0,f+2.21,.7),(w,.05,.22),'yellow'); [tw_bx((q,f+.06,2.75),(3.6,.10,3.6),'b_corrg') for q in(-5.6,0)]; tw_bx((5.6,f+.02,2.7),(3.6,.06,3.5),'dark'); tw_bx((5.6,f-.05,4.1),(3.6,.3,.7),'b_corrg'); [tw_dt((q+s*1.9,f+.10,2.75),(.18,.2,3.8),'yellow') for q in(-5.6,0,5.6) for s in(-1,1)]; box((0,f+1.5,5.0),(w-.6,3.2,.10),'b_corr',0,(-.10,0,0)); [tw_dt((q,f+.9,5.5),(.06,2.2,.06),'steel',(-.5,0,0)) for q in np.linspace(-8,8,5)]; [tw_win(s*w/2,q,4.6,1.8,.8,'x',s,'steel',bars=(2,0),sill=False) for s in(-1,1) for q in(-3,0,3)]; tw_bx((-2.8,f+.1,5.65),(7.,.1,.7),'signb'); [tw_dt((3.6+i*1.1,f+1.,1.35),(.95,.95,.9),'wood') for i in range(4)]; [cyl((q,0,7.9),(q,0,8.7),.35,'steel',8) for q in(-5,0,5)]; tw_bx((w/2+.6,f-1,.0),(1.2,2,1.4),'b_conc')
def tw_bus():
    tw_bx((0,0,-.2),(4.2,2.,.6),'b_conc'); [tw_bx((q,-.8,1.4),(.1,.1,2.4),'steel') for q in(-1.9,0,1.9)]; [tw_bx((s*1.9,.7,1.4),(.1,.1,2.4),'steel') for s in(-1,1)]; tw_bx((0,-.86,1.45),(3.8,.04,1.5),'film'); [tw_bx((s*1.95,-.1,1.45),(.04,1.4,1.5),'film') for s in(-1,1)]; box((0,.1,2.68),(4.5,2.4,.12),'red',.02,(.06,0,0),seg=1); tw_bx((0,-.5,.62),(3.2,.4,.07),'wood'); [tw_bx((q,-.5,.35),(.08,.35,.5),'steel') for q in(-1.3,1.3)]; tw_dt((1.5,-.82,1.6),(.7,.05,.9),'white'); cyl((2.7,.6,0),(2.7,.6,2.8),.04,'steel',6); cyl((2.7,.58,2.6),(2.7,.62,2.6),.32,'signb',14); tw_dt((0,-.2,2.5),(1.2,.12,.05),'window')
def tw_green():
    """glass house with a gable, on a low brick wall"""
    w,d=6.,12.; tw_bx((0,0,-.1),(w,d,1.4),'b_brick'); [tw_bx((s*(w/2-.03),0,1.35),(.04,d-.1,1.5),'film') for s in(-1,1)]; [tw_bx((0,s*(d/2-.03),1.35),(w-.1,.04,1.5),'film') for s in(-1,1)]; n=len(PARTS); mp_roof(d,w,2.1,1.6,'film',.1,.04); mp_gable(d,w,2.1,1.6,'film'); [o.data.transform(Matrix.Rotation(math.pi/2,4,'Z')) for o in PARTS[n:]]
    if FAR_[0]: return
    for y in np.linspace(-d/2,d/2,9): [tw_bx((s*w/2,y,1.35),(.07,.07,1.5),'white') for s in(-1,1)]; [box((s*w/4,y,2.93),(math.hypot(w/2,1.6),.06,.07),'white',0,(0,s*math.atan2(1.6,w/2),0)) for s in(-1,1)]
    tw_bx((0,0,3.78),(.1,d,.1),'white'); [tw_bx((s*w/2,0,2.1),(.1,d,.1),'white') for s in(-1,1)]; tw_bx((0,d/2+.03,1.2),(1.1,.06,2.2),'white'); [tw_bx((s*1.9,0,.9),(1.4,d-1,.5),'leaf') for s in(-1,1)]
def tw_fuel():
    """covered fuel stop: roof on four posts, two islands, price board"""
    tw_bx((0,0,-.4),(13.,8.6,.86),'b_pave'); [tw_bx((sx*3.6,sy*2.2,2.6),(.32,.32,5.2),'white') for sx in(-1,1) for sy in(-1,1)]; tw_bx((0,0,5.1),(13.,8.4,.7),'white'); tw_bx((0,0,5.12),(13.1,8.5,.28),'red'); [tw_bx((q,0,4.73),(2.2,.5,.05),'window') for q in(-3.6,0,3.6)]
    for sx in(-1,1): tw_bx((sx*3.6,0,.1),(1.2,5.6,.34),'b_conc'); [(box((sx*3.6,q,1.05),(.75,.55,1.6),'red',.03,seg=1),tw_dt((sx*3.6,q+.29,1.35),(.55,.04,.4),'window'),tw_dt((sx*3.6,q-.29,1.35),(.55,.04,.4),'window'),tw_dt((sx*3.6,q,1.92),(.85,.65,.12),'white'),tw_dt((sx*3.6+.42,q,1.2),(.1,.12,.35),'black')) for q in(-1.1,1.1)]
def tw_mark():
    """market place: a row of three stalls under striped cloth with fruit and fish on them"""
    for j,c in enumerate(('red','awn','clothb')):
        X=(j-1)*3.5; [cyl((X+x,y,0),(X+x,y,2.3+(.4 if y<0 else 0)),.04,'wood',5) for x in(-1.5,1.5) for y in(-1.05,1.05)]; box((X,0,2.55),(3.3,2.7,.05),c,0,(.17,0,0)); [tw_dt((X+q,0,2.59),(.4,2.7,.05),'white',(.17,0,0)) for q in(-1.2,-.4,.4,1.2)]; tw_bx((X,.45,.82),(2.9,1.1,.07),'wood'); tw_bx((X,.95,.42),(2.8,.05,.75),'wood2'); [tw_dt((X-1.05+i*.7,.45,.97),(.6,.9,.24),(('straw','leaf','red','amber'),('white','can2','steel','clothb'),('red','straw','leaf','cut'))[j][i],(.12,0,0)) for i in range(4)]; tw_dt((X,-.85,.3),(1.1,.6,.6),'wood')
def tw_well():
    cyl((0,0,-1),(0,0,.85),1.05,'b_stone',14); cyl((0,0,.85),(0,0,.87),.8,'dark',14); [tw_bx((s*1.0,0,1.5),(.14,.14,2.6),'wood') for s in(-1,1)]; tw_gab(2.4,1.6,2.7,.7,'b_thatch','wood',.25,gut=False,raf=False); cyl((-1.1,0,1.9),(1.25,0,1.9),.09,'wood2',7); cyl((0,0,1.0),(0,0,1.9),.02,'straw',4); cyl((0,0,.95),(0,0,1.25),.16,'can2',8)
def tw_dwall():
    """mud wall of the desert hamlet, 6 m along X, with a rounded top"""
    prism([(-.26,-1.2),(.26,-1.2),(.20,1.55),(.10,1.72),(-.10,1.72),(-.20,1.55)],-3.03,3.03,'b_plast',0); tw_dt((3.,0,.75),(.62,.62,2.2),'b_plast')
def tw_lbox(): tw_bx((0,0,.5),(.08,.08,1.),'wood'); box((0,.05,1.1),(.26,.46,.26),'red',.04,seg=1); tw_bx((.15,.1,1.22),(.02,.05,.2),'white')
def tw_bench(): [tw_bx((0,-.14+i*.14,.46),(1.7,.11,.05),'wood') for i in range(3)]; [tw_bx((0,-.27,.68+i*.17),(1.7,.05,.12),'wood') for i in range(2)]; [tw_bx((s*.7,-.05,.22),(.07,.45,.46),'black') for s in(-1,1)]; [tw_bx((s*.7,-.3,.62),(.06,.05,.55),'black') for s in(-1,1)]
def tw_wash(): [cyl((s*2.4,0,0),(s*2.4,0,2.),.045,'steel',6) for s in(-1,1)]; [tw_bx((s*2.4,0,1.95),(.05,1.1,.05),'steel') for s in(-1,1)]; [tw_bx((0,q,1.95),(4.8,.015,.015),'white') for q in(-.45,.45)]; [tw_bx((-1.9+i*.72,.45 if i%2 else -.45,1.55-(i%3)*.08),(.58,.02,.75+(i%3)*.16),('cloth','clothb','cloth','red','cloth','awn')[i]) for i in range(6)]
def tw_wood():
    [cyl((-1.3+i*.29+(k%2)*.14,-.35,.18+k*.25),(-1.3+i*.29+(k%2)*.14,.35,.18+k*.25),.135,'cut' if (i*3+k)%4 else 'wood',6) for k in range(4) for i in range(10)]; box((0,0,1.32),(3.4,1.1,.06),'steel',0,(.10,0,0)); [tw_bx((s*1.55,q,.6),(.08,.08,1.35),'wood2') for s in(-1,1) for q in(-.42,.42)]
def tw_hedge():
    """clipped hedge, 3 m along X"""
    R=random.Random(4); n=9; v=[];f=[]; P_=[(-.42,-.2),(-.46,.5),(-.36,1.0),(0,1.12),(.36,1.0),(.46,.5),(.42,-.2)]
    for i in range(n): v+=[(-1.55+3.1*i/(n-1),y+R.uniform(-.07,.07),z+R.uniform(-.06,.06)) for y,z in P_]
    for i in range(n-1): f+=[(i*7+j,i*7+j+1,i*7+j+8,i*7+j+7) for j in range(6)]
    add(v,f+[tuple(range(7)),tuple((n-1)*7+j for j in range(7))],'hedge',ang=50)
def tw_gate(): [tw_bx((s*.75,0,.55),(.14,.14,1.5),'white') for s in(-1,1)]; [tw_bx((s*.75,0,1.33),(.2,.2,.08),'white') for s in(-1,1)]; [tw_bx((-.55+i*.22,.02,.6),(.09,.03,.95-.1*abs(i-2.5)),'white') for i in range(6)]; [tw_bx((0,-.01,q),(1.35,.04,.08),'white') for q in(.35,.85)]
def tw_picket(): [tw_bx((q,0,.4),(.10,.10,1.3),'white') for q in(-1.5,0,1.5)]; [tw_bx((0,-.02,q),(3.05,.04,.08),'white') for q in(.35,.8)]; [tw_bx((-1.4+i*.2,.03,.55),(.09,.025,.95),'white') for i in range(15)]
def tw_stonef():
    """low wall of field stone, 3 m along X"""
    R=random.Random(7)
    for z,h,w in((.0,.6,.5),(.42,.3,.42)):
        x=-1.52
        while x<1.48: l=min(R.uniform(.35,.8),1.52-x); box((x+l/2,R.uniform(-.03,.03),z),(l-.02,w,h),'stone' if R.random()<.6 else 'concrete',0,(0,R.uniform(-.04,.04),0)); x+=l
def tw_plant(): tw_bx((0,0,.25),(1.5,.5,.5),'wood'); [ball((-.5+i*.33,R_,.62),.2,('hedge','red','hedge','amber')[i],6) for i,R_ in enumerate((.05,-.05,.06,0))]
def tw_butt(): cyl((0,0,.1),(0,0,1.05),.36,'signg',10,.40); cyl((0,0,1.05),(0,0,1.1),.42,'black',10); [tw_bx((s*.2,0,.05),(.15,.7,.2),'stone') for s in(-1,1)]; cyl((0,.35,.35),(0,.48,.35),.03,'steel',5)
def tw_bins(): [(box((q,0,.55),(.55,.62,.95),c,.04,taper=(1.1,1.1),seg=1),box((q,-.02,1.07),(.66,.74,.09),c,.02,seg=1),cyl((q-.3,-.3,.12),(q+.3,-.3,.12),.12,'rubber',8)) for q,c in((-.4,'signg'),(.4,'signb'))]
def tw_bike():
    for y in(-.52,.52): n=14; [cyl((0,y+.33*math.cos(a),.34+.33*math.sin(a)),(0,y+.33*math.cos(a+6.2832/n),.34+.33*math.sin(a+6.2832/n)),.018,'rubber',4,cap=False) for a in[6.2832*i/n for i in range(n)]]; [cyl((0,y-.32*math.cos(a),.34-.32*math.sin(a)),(0,y+.32*math.cos(a),.34+.32*math.sin(a)),.005,'steel',3,cap=False) for a in(0,1.05,2.1)]
    [cyl(a,b,.02,'red',5) for a,b in(((0,-.52,.34),(0,-.05,.32)),((0,-.05,.32),(0,-.18,.85)),((0,-.05,.32),(0,.38,.82)),((0,-.15,.78),(0,.38,.82)),((0,-.52,.34),(0,-.16,.75)),((0,.52,.34),(0,.36,.98)))]; tw_bx((0,-.2,.9),(.14,.27,.06),'black'); cyl((-.26,.33,1.0),(.26,.33,1.0),.016,'black',5)
def tw_cart(): box((0,0,.62),(1.1,1.7,.08),'wood',0,(.10,0,0)); [box((s*.55,0,.78),(.05,1.7,.3),'wood2',0,(.10,0,0)) for s in(-1,1)]; [cyl((s*.68,0,.36),(s*.60,0,.36),.36,'wood2',12) for s in(-1,1)]; [cyl((s*.4,.85,.70),(s*.36,1.9,.85),.03,'wood',5) for s in(-1,1)]; [ball((q,r,.86),.24,'straw',6) for q,r in((-.25,-.4),(.25,-.2),(0,.3))]
def tw_gen(): box((0,0,.62),(1.,1.7,.9),'yellow',.04,seg=1); [tw_bx((s*.35,0,.08),(.12,1.8,.16),'black') for s in(-1,1)]; [tw_bx((.51,-.5+i*.16,.7),(.02,.1,.5),'black') for i in range(5)]; cyl((.2,-.5,1.05),(.2,-.5,1.5),.05,'steel',6); tw_bx((-.51,.4,.8),(.02,.4,.3),'black')
def tw_name():
    """name board at the way in"""
    [tw_bx((s*1.25,0,.7),(.12,.12,2.4),'wood') for s in(-1,1)]; tw_bx((0,0,1.5),(2.75,.07,.72),'white'); tw_bx((0,.0,1.5),(2.65,.10,.62),'signg'); [ball((-1.2+i*.4,.12,.05),.2,'hedge' if i%2 else 'amber',6) for i in range(7)]; tw_bx((0,.1,-.05),(3.,.5,.2),'stone')
def tw_net(): [cyl((q,0,-.3),(q,0,2.1),.05,'wood2',5) for q in(-2.4,0,2.4)]; tw_bx((0,0,2.05),(5.,.05,.05),'wood'); [add([(-2.4+i*.8,-.02,2.05),(-1.6+i*.8,-.02,2.05),(-1.7+i*.8,.14,.45+(i%2)*.3),(-2.3+i*.8,.14,.45+(i%3)*.2)],[(0,1,2,3)],('awn','can2','clothb')[i%3]) for i in range(6)]; [cyl((-2+i*1.3,.25,.12),(-2+i*1.3,.45,.12),.14,('red','amber')[i%2],8) for i in range(4)]
def tw_deck():
    """boardwalk on posts, 6 m along Y"""
    [tw_bx((0,-2.8+i*.4,.62),(1.8,.36,.07),'wood' if i%3 else 'wood2') for i in range(15)]; [cyl((s*.8,y,-2.5),(s*.8,y,.6),.09,'wood2',6) for s in(-1,1) for y in(-2.4,2.4)]; [tw_bx((s*.8,0,.54),(.1,6.,.1),'wood2') for s in(-1,1)]
def tw_table(): tw_bx((0,0,.75),(1.9,.8,.06),'wood'); [tw_bx((0,s*.75,.45),(1.9,.3,.05),'wood') for s in(-1,1)]; [box((q,0,.38),(.08,1.7,.08),'wood2',0) for q in(-.7,.7)]; [box((q,s*.35,.37),(.08,.08,.85),'wood2',0,(s*.4,0,0)) for q in(-.7,.7) for s in(-1,1)]
def tw_fire(): [ball((.75*math.cos(a),.75*math.sin(a),.08),.19,'stone',6) for a in np.linspace(0,6.283,10,endpoint=False)]; [cyl((.4*math.cos(a),.4*math.sin(a),.06),(0,0,.42),.06,'wood2',5) for a in(0,1.3,2.5,3.8,5.)]; ball((0,0,.16),.24,'window',6)
def tw_van():
    """caravan with an awning"""
    prism([(-2.3,.55),(2.2,.55),(2.5,1.2),(2.2,2.5),(-2.1,2.6),(-2.4,1.3)],-1.05,1.05,'white',.10,seg=1); box((0,0,.95),(2.13,4.7,.22),'clothb',0); [box((s*1.06,.9,1.8),(.03,1.3,.6),'window',0) for s in(-1,1)]; box((1.06,-1.1,1.5),(.04,.7,1.75),'can2',0); box((1.07,-1.1,1.95),(.04,.45,.5),'darkwin',0); [cyl((s*1.05,-.2,.36),(s*.8,-.2,.36),.36,'rubber',12) for s in(-1,1)]; box((0,2.95,.55),(.1,1.2,.1),'steel',0); box((2.0,-.2,2.35),(2.,3.4,.05),'awn',0,(0,.12,0)); [cyl((2.9,q,0),(2.9,q,2.2),.03,'steel',5) for q in(-1.8,1.4)]
def tw_lorry():
    """a parked lorry with a canvas back, seen at fuel stops"""
    tw_bx((0,-.3,.72),(.9,6.2,.22),'black'); box((0,2.25,1.62),(2.1,1.7,1.75),'can2',.10 if not FAR_[0] else 0,taper=(.92,.86)); tw_dt((0,3.03,1.95),(1.75,.12,.62),'darkwin',(.12,0,0)); [tw_dt((s*1.03,2.3,1.95),(.05,.9,.55),'darkwin',(0,-s*.05,0)) for s in(-1,1)]; tw_dt((0,3.14,1.15),(1.9,.08,.42),'black'); [tw_dt((s*.8,3.17,1.15),(.3,.06,.22),'white') for s in(-1,1)]; tw_dt((0,3.2,.72),(2.15,.16,.28),'steel'); box((0,-1.15,2.05),(2.2,4.6,2.1),'tarp',0,taper=(.9,.99)); tw_bx((0,-1.15,1.02),(2.25,4.7,.16),'wood'); [cyl((s*1.08,y,.46),(s*.72,y,.46),.46,'rubber',14 if not FAR_[0] else 8) for s in(-1,1) for y in(2.05,-1.4,-2.45)]; [cyl((s*1.09,y,.46),(s*1.05,y,.46),.22,'can2',10) for s in(-1,1) for y in(2.05,-1.4,-2.45) if not FAR_[0]]
TWB=[('tw_lorry',tw_lorry),('tw_town',tw_town),('tw_townb',tw_townb),('tw_townc',tw_townc),('tw_cott',tw_cott),('tw_cottb',tw_cottb),('tw_north',tw_north),('tw_northb',tw_northb),('tw_coast',tw_coast),('tw_coastb',tw_coastb),('tw_farm',tw_farm),('tw_dune',tw_dune),('tw_duneb',tw_duneb),('tw_stilt',tw_stilt),('tw_stiltb',tw_stiltb),('tw_shop',tw_shophouse),('tw_shopb',tw_shopb),('tw_shopc',tw_shopc),('tw_inn',tw_inn),('tw_gar',tw_gar),('tw_hall',tw_hall),('tw_school',tw_school),('tw_ware',tw_ware),('tw_bus',tw_bus),('tw_green',tw_green),('tw_fuel',tw_fuel),('tw_mark',tw_mark),('tw_well',tw_well),('tw_dwall',tw_dwall)]
TWS=[('tw_lbox',tw_lbox),('tw_bench',tw_bench),('tw_wash',tw_wash),('tw_wood',tw_wood),('tw_hedge',tw_hedge),('tw_gate',tw_gate),('tw_picket',tw_picket),('tw_stonef',tw_stonef),('tw_plant',tw_plant),('tw_butt',tw_butt),('tw_bins',tw_bins),('tw_bike',tw_bike),('tw_cart',tw_cart),('tw_gen',tw_gen),('tw_name',tw_name),('tw_net',tw_net),('tw_deck',tw_deck),('tw_table',tw_table),('tw_fire',tw_fire),('tw_van',tw_van)]
def tw_all():
    for n,fn in TWB:
        for far in(False,True): FAR_[0]=far; TW_N[0]=0; fn(); bake(n+('.lo' if far else ''),ao=not far)
    FAR_[0]=False
    for n,fn in TWS: fn(); bake(n)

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
    """0 to 3 weathered boulders, 4 layered cliff block, 5 flat slab, 6 stepped desert rock, 7 round glacier stone; each with a plain version for far away"""
    RH=48; tops=[]
    for v,lo in [(v,lo) for v in range(8) for lo in(0,1)]:
        random.seed(40+v); bm=bmesh.new(); bmesh.ops.create_icosphere(bm,subdivisions=3 if lo else 5 if v in(4,6) else 4,radius=1); sq=[(1,.85,.72),(.9,1.05,.60),(1.05,.8,.85),(.95,1,.5),(1.02,.88,1.0),(1.1,.92,.40),(1.0,.86,.74),(.92,.98,.74)][v]
        planes=[]
        for i in range([11,11,11,11,9,8,10,3][v]):
            d=Vector((random.gauss(0,1),random.gauss(0,1),random.gauss(0,.8)*(.15 if v in(4,6) else 1))).normalized(); planes.append((d,random.uniform(.66,.92)))
        for p in bm.verts:
            c=p.co.copy()
            for d,h in planes:
                k=c.dot(d)
                if k>h: c-=d*(k-h)*.92
            c*=1+.10*noise.noise(c*1.7+Vector((v*9,0,0)))+.035*noise.noise(c*5)
            if v in(4,5,6):      # beds of harder and softer stone: ledges stand out, the rest is worn back
                n=[4.2,3.,3.4][v-4]; z=c.z*n+.35*noise.noise(Vector((c.x,c.y,v))*1.3); f=z-math.floor(z); k=.90+.16*(noise.noise(Vector((math.floor(z)*3.7+v*5,.5,.5)))+.4)-(.13 if f<.22 else 0); c.x*=k*(1+.12*noise.noise(Vector((c.y*2,math.floor(z)*2.,v)))); c.y*=k; c.z=c.z*.45+(math.floor(z)+min(1,f*1.6)-.35*noise.noise(Vector((c.x,c.y,v))*1.3))/n*.55
            p.co=Vector((c.x*sq[0],c.y*sq[1],c.z*sq[2]))
        me=bpy.data.meshes.new('r'); bm.to_mesh(me); bm.free(); o=bpy.data.objects.new('r',me); bpy.context.scene.collection.objects.link(o); o['mat']=MI.index('stone'); o['lay']='body'; o['ang']=38; o['smooth']=True; PARTS.append(o)
        if lo: bake(f'rock{v}.lo'); continue
        tree=BVHTree.FromPolygons([q.co for q in me.vertices],[tuple(f.vertices) for f in me.polygons]); t=[]
        for iz in range(RH):
            for ix in range(RH):
                gx=(ix/(RH-1)*2-1)*1.2; gz=(iz/(RH-1)*2-1)*1.2; r=tree.ray_cast(Vector((-gx,gz,5)),Vector((0,0,-1)))
                t.append(r[0].z if r[0] is not None and r[0].z>-.3 else -9.)
        tops.append(t); bake(f'rock{v}')
    open(ROOT+'/assets/rocks.bin','wb').write(b''.join(struct.pack(f'<{RH*RH}f',*t) for t in tops))
def ms_lights(b,w,z): both((w-.16,b-.02,z),(.22,.03,.10),'tail',.01); both((w-.42,b-.02,z),(.14,.03,.08),'amber',.01); [box((s*w,y,z),(.015,.09,.05),'amber',.004) for s in(-1,1) for y in(-1.6,.6)]
def ms_neck(f,t,w,z):
    """drawbar, jockey wheel and coupling, z the height of the bar"""
    for s in(-1,1): tube([(s*w,f-.05,z),(s*.10,t-.35,.54)],.055,'yellow',8)
    box((0,t-.25,.54),(.24,.55,.12),'yellow',.02); box((0,t-.02,.54),(.14,.24,.13),'steel',.03); cyl((.26,t-.75,.12),(.26,t-.75,.86),.032,'steel',8); cyl((.20,t-.75,.10),(.32,t-.75,.10),.10,'rubber',12); box((-.02,t-.95,.66),(.42,.30,.20),'black',.02)
def ms_low():
    # low deck between the wheels, coupling at the front; ground at 0, deck at .42
    com=.62; f,b=2.05,-2.90; ms_neck(f,3.40,.66,.42)
    box((0,(f+b)/2,.36),(1.70,f-b,.07),'steel',.01)
    for y in np.linspace(b+.2,f-.2,13): box((0,y,.405),(1.60,.33,.03),'wood2',.005)
    both((.86,(f+b)/2,.40),(.08,f-b,.16),'yellow',.01); box((0,f,.58),(1.76,.06,.44),'yellow',.01); box((0,b,.40),(1.80,.08,.18),'yellow',.01)
    for s in(-1,1):
        box((s*1.08,-.15,.79),(.40,2.05,.05),'black',.02); box((s*1.27,-.15,.72),(.03,2.05,.14),'black',.01); box((s*1.08,.90,.62),(.40,.05,.34),'black',.01); box((s*1.08,-1.20,.62),(.40,.05,.34),'black',.01)
        box((s*.56,b-.10,.95),(.44,.07,1.05),'steel',.01); [box((s*.56,b-.15,.52+k*.17),(.44,.05,.04),'yellow',.004) for k in range(6)]
        for y in(1.5,.6,-1.5,-2.5): box((s*.92,y,.44),(.05,.10,.07),'chrome',.01)
    ms_lights(b-.02,.92,.34); return dict(R=.34,W=.34,rim=.19,style='steel',track=2.16,com=com)
def ms_tan():
    # flat deck over a close pair of axles; deck at .82
    com=.62; f,b=2.30,-3.00; ms_neck(f,3.50,.70,.66)
    box((0,(f+b)/2,.77),(2.16,f-b,.06),'steel',.01)
    for y in np.linspace(b+.2,f-.2,14): box((0,y,.805),(2.04,.33,.03),'wood',.005)
    both((1.06,(f+b)/2,.76),(.07,f-b,.15),'red',.01); box((0,f,1.12),(2.12,.06,.66),'red',.01); box((0,f,1.12),(1.7,.08,.40),'steel',.01); both((.45,(f+b)/2,.66),(.10,f-b,.16),'dark',.01); box((0,b,.76),(2.12,.06,.18),'red',.01)
    for s in(-1,1):
        for y in(1.7,.55,-.75,-2.2): box((s*1.08,y,1.10),(.06,.08,.62),'steel',.01)
        box((s*.96,1.02,.45),(.34,.03,.40),'black',.01); box((s*.96,-1.12,.45),(.34,.03,.40),'black',.01); box((s*.80,1.6,.56),(.40,.60,.30),'black',.03)
    ms_lights(b-.02,1.06,.66); return dict(R=.37,W=.34,rim=.21,style='steel',track=1.86,com=com)
def ms_strap(y,w,h):
    """a strap over the load"""
    box((0,y,h+.012),(w*2+.03,.06,.012),'amber',.003); both((w+.012,y,h/2),(.012,.06,h),'amber',.003); both((w+.03,y,h*.42),(.05,.09,.16),'chrome',.01)
def ms_gen():
    box((0,0,.09),(1.30,2.90,.18),'black',.02); box((0,.05,.90),(1.24,2.70,1.42),'yellow',.05,seg=3); box((0,.05,1.64),(1.10,2.30,.06),'dark',.01)
    for s in(-1,1):
        [box((s*.625,-.75+k*.09,.95),(.02,.05,.90),'dark',0) for k in range(9)]; box((s*.625,.72,.98),(.02,.90,1.05),'steel',.01); box((s*.64,1.02,.98),(.03,.05,.20),'chrome',.008)
    cyl((.35,-.8,1.6),(.35,-.8,2.02),.06,'steel',10); box((0,1.41,1.15),(.70,.03,.45),'dark',.01); [box((-.2+k*.2,1.43,1.22),(.08,.02,.08),('red','amber','silver')[k],.01) for k in range(3)]; ms_strap(-.95,.63,1.62); ms_strap(1.05,.63,1.62)
def ms_digger():
    for s in(-1,1):
        prism([(1.35,.10),(1.52,.30),(1.40,.56),(-1.40,.56),(-1.52,.30),(-1.35,.10)],s*.52,s*.84,'rubber',.05); box((s*.68,0,.32),(.34,2.1,.22),'steel',.02); [cyl((s*.85,y,.26),(s*.87,y,.26),.11,'steel',10) for y in(-1.0,-.5,0,.5,1.0)]; [cyl((s*.85,y,.34),(s*.88,y,.34),.19,'yellow',12) for y in(-1.28,1.28)]
        [box((s*.68,y,.585),(.33,.05,.05),'dark',0) for y in np.linspace(-1.3,1.3,14)]
    cyl((0,0,.40),(0,0,.76),.42,'dark',18); prism([(.55,.76),(.60,1.05),(-1.05,1.52),(-1.42,1.40),(-1.50,.95),(-1.40,.76)],-.80,.80,'yellow',.05)
    [box((-.815,-1.0+k*.09,1.06),(.02,.05,.32),'dark',0) for k in range(6)]; box((0,-1.49,1.05),(1.1,.05,.30),'black',.02); cyl((.45,-1.0,1.4),(.45,-1.0,1.78),.045,'steel',8)
    prism([(.60,.95),(.62,1.55),(.38,2.18),(-.55,2.20),(-.60,.95)],.14,.78,'yellow',.05); prism([(.64,1.05),(.655,1.53),(.42,2.10),(.36,2.10),(.58,1.53),(.58,1.05)],.19,.73,'glass',.01)
    for x in(.125,.795): prism([(.52,1.28),(.53,1.56),(.33,2.08),(-.46,2.10),(-.50,1.28)],x-.012,x+.012,'glass',.006)
    prism([(.45,.95),(.55,1.28),(1.10,1.98),(1.42,2.02),(1.55,1.86),(1.22,1.62),(.85,.98)],-.36,-.10,'yellow',.03); prism([(1.52,2.05),(1.72,1.92),(1.98,.86),(1.86,.80),(1.40,1.80)],-.33,-.13,'yellow',.03)
    cyl((-.23,.78,1.0),(-.23,1.15,1.52),.055,'chrome',10); cyl((-.23,1.0,2.10),(-.23,1.55,2.08),.055,'chrome',10); prism([(1.98,.95),(2.10,.62),(1.92,.24),(1.50,.20),(1.44,.34),(1.70,.52),(1.78,.86)],-.50,.04,'steel',.02); [box((-.46+k*.155,1.46,.24),(.06,.20,.05),'chrome',.01,(.25,0,0)) for k in range(4)]
    for s in(-1,1): [cyl((s*.84,y,.52),(s*.94,y*1.35,.04),.018,'chrome',6) for y in(-1.3,1.2)]
def ms_pipes():
    for row,n in enumerate((4,3,2)):
        for i in range(n):
            x=(i-(n-1)/2)*.48; z=.30+row*.415; m=('rust','can2','rust')[row]; cyl((x,-2.75,z),(x,2.05,z),.225,m,14,cap=False); [cyl((x,y,z),(x,y+.03,z),.20,'dark',14) for y in(-2.74,2.0)]; [cyl((x,y,z),(x,y+.09,z),.24,'steel',14,cap=False) for y in(-2.75,1.96)]
    [box((0,y,.04),(2.0,.14,.08),'wood',.005) for y in(-2.1,-.3,1.5)]
    for y in(-1.8,.0,1.4): box((0,y,1.37),(.72,.06,.012),'amber',0); [cyl((s*.36,y,1.36),(s*.99,y,.45),.012,'amber',4) for s in(-1,1)]; [cyl((s*.99,y,.45),(s*1.0,y,0),.012,'amber',4) for s in(-1,1)]
def ms_trunks():
    R=random.Random(12)
    for row,n in enumerate((4,3,2)):
        for i in range(n): x=(i-(n-1)/2)*.49+R.uniform(-.015,.015); r=R.uniform(.215,.245); z=.24+row*.42; a,b=2.02-R.uniform(0,.12),-2.85+R.uniform(-.15,.1); cyl((x,a,z),(x,b,z),r,'wood2',12,r2=r*.93); cyl((x,a+.004,z),(x,a+.012,z),r*.90,'cut',12); cyl((x,b-.004,z),(x,b-.012,z),r*.84,'cut',12); [cyl((x+r*.8,y,z),(x+r*1.1,y+.05,z+.12),.03,'wood2',5) for y in(R.uniform(-2,1),)]
    for y in(-1.7,.1,1.3): box((0,y,1.34),(.7,.06,.012),'amber',0); [cyl((s*.35,y,1.33),(s*1.0,y,.40),.012,'amber',4) for s in(-1,1)]
def ms_tank():
    box((0,-.1,.10),(1.30,3.3,.14),'black',.02); [prism([(y-.10,.12),(y+.10,.12),(y+.06,.62),(y-.06,.62)],-.62,.62,'steel',.01) for y in(-1.3,0,1.1)]
    cyl((0,-1.75,.98),(0,1.55,.98),.72,'blue',26,bevel=.06); [cyl((0,y,.98),(0,y+.05,.98),.735,'steel',26) for y in(-1.35,-.05,1.12)]; cyl((0,-.1,1.66),(0,-.1,1.80),.24,'steel',16); box((0,-1.8,.45),(.14,.20,.14),'red',.02); cyl((0,-1.98,.45),(0,-1.80,.45),.07,'chrome',10); box((.726,-.1,1.0),(.02,.9,.34),'white',.01)
def ms_trafo():
    box((0,0,.10),(1.40,2.80,.20),'dark',.02); box((0,0,.85),(1.0,2.2,1.30),'can2',.03); box((0,0,1.54),(1.12,2.34,.08),'can2',.02)
    for s in(-1,1): [box((s*.64,-.95+k*.19,.85),(.24,.05,1.05),'can2',.008) for k in range(11)]
    for y in(-.7,0,.7): [cyl((0,y,1.56+k*.09),(0,y,1.61+k*.09),.12-.008*k,'red',12) for k in range(6)]; cyl((0,y,1.5),(0,y,2.16),.04,'chrome',8)
    cyl((-.35,-.7,1.78),(-.35,.7,1.78),.14,'can2',12); box((.35,1.13,.95),(.24,.05,.24),'yellow',.01); ms_strap(-1.0,.80,1.60); ms_strap(.95,.80,1.60)
def ms_stone():
    R=random.Random(5)
    for x,y,z in((-.42,1.0,.36),(.42,1.0,.36),(-.42,-.05,.36),(.42,-.05,.36),(-.42,-1.1,.36),(.42,-1.1,.36),(0,.5,.96),(0,-.6,.96)): box((x,y,z),(.80,1.0,.56),'stone',.035,(0,0,R.uniform(-.03,.03)),seg=3)
    [box((0,y,.04),(1.6,.12,.08),'wood',.005) for y in(-1.35,-.8,-.3,.25,.75,1.25)]; ms_strap(.45,.82,1.24); ms_strap(-.65,.82,1.24)
def ms_boat():
    for y in(-1.4,.9): box((0,y,.10),(1.5,.16,.20),'wood2',.01); [box((s*.58,y,.36),(.10,.14,.44),'wood2',.01,(0,-s*.35,0)) for s in(-1,1)]
    st=[(-2.75,.62,.30,1.12),(-1.4,.80,.20,1.08),(0,.84,.18,1.12),(1.1,.68,.22,1.24),(2.0,.36,.36,1.40),(2.45,.05,.72,1.52)]; n=7; v=[]
    for y,w,k,t in st: v+=[(w*math.sin(a)**.75*(1 if s>0 else -1) if a>0 else 0,y,k+(t-k)*(1-math.cos(a))) for s,a in [(-1 if i<3 else 1,abs(i-3)/3*math.pi/2) for i in range(n)]]
    add(v,[(i*n+j,i*n+j+1,(i+1)*n+j+1,(i+1)*n+j) for i in range(5) for j in range(n-1)]+[tuple(range(n))],'white',ang=50); add([(p[0]*.97,p[1],p[2]-.10) for i in range(6) for p in(v[i*n],v[i*n+n-1])],[(i*2,i*2+1,i*2+3,i*2+2) for i in range(5)],'wood')
    for s in(0,n-1): tube([v[i*n+s] for i in range(6)],.04,'red',6)
    box((0,-.3,1.42),(.92,1.25,.80),'white',.05,taper=(.85,.85)); box((0,.29,1.55),(.74,.05,.34),'glass',.01,(.12,0,0)); both((.445,-.3,1.55),(.03,.80,.30),'glass',.01,(0,-.09,0)); box((0,-.3,1.84),(.90,1.20,.05),'blue',.02); cyl((0,-.6,1.84),(0,-.6,2.5),.025,'steel',6); box((0,-2.85,.95),(.30,.26,.60),'black',.05)
def ms_cont():
    box((0,-.2,1.02),(2.0,4.1,2.0),'can',.03)
    for y in np.linspace(-2.1,1.7,14): both((1.005,y,1.02),(.03,.13,1.75),'can',.006)
    for x in(-.3,.3): box((x,-2.27,1.0),(.04,.05,1.8),'steel',.01)
    both((.98,1.82,1.02),(.09,.09,2.04),'steel',.01); both((.98,-2.22,1.02),(.09,.09,2.04),'steel',.01); both((1.022,-.2,1.25),(.01,1.5,.5),'white',.002)
MS=[ms_gen,ms_digger,ms_pipes,ms_trunks,ms_tank,ms_trafo,ms_stone,ms_boat,ms_cont]

ALL=['suv','pickup','mini','short','wagon','heavy','comfy','grand','own','kit','trailer','lorry','heavies','props','yard','road','map','town','rocks']
if __name__=='__main__':
    clear(); which=sys.argv[1:] or ALL
    for n,fn in(('suv',suv),('pickup',pickup),('mini',mini),('short',short),('wagon',wagon),('heavy',heavy),('comfy',comfy),('grand',grand),('own',own)):
        if n not in which: continue
        d=fn()
        if d['spare']:
            sp,o=d['spare']; hold=PARTS[:]; PARTS.clear(); wheel(d['R']*.985,d['W']*.95,d['rim'],d['style'],20)
            rot={'y':Matrix.Rotation(-math.pi/2,4,'Z'),'t':Matrix.Rotation(math.radians(-75),4,'Y'),'f':Matrix.Rotation(math.radians(-90),4,'Y')}[o]
            for q in PARTS: q.data.transform(Matrix.Translation(sp)@rot)
            PARTS[:0]=hold
        bake(n+'.body',(0,0,d['com'])); h=HELM[n]; print('  Spec: helm = {%.3ff, %.3ff, %.3ff}'%(-h[0],h[2]-d['com'],h[1]))
        wheel(d['R'],d['W'],d['rim'],d['style']); bake(n+'.wheel'); 
        if n=='own': ji_indep(d['track'],False); bake(n+'.axleF',ao=False); ji_indep(d['track'],True); bake(n+'.axleR',ao=False); continue
        axle(d['track'],d['R'],.18,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True); bake(n+'.axleR',ao=False)
    if 'kit' in which:
        com=dict(suv=.775,pickup=.78,mini=.70,short=.74,wagon=.80,heavy=.95,comfy=.745,grand=.90,own=.750)
        for n,(sn,wi,gu) in KIT.items():
            for q,fn,a in(('snork',snork,sn),('winch',winchset,wi),('guard',plate,gu[:2]+(FRONT[n],)+gu[2:])):
                if a: fn(*a); bake(n+'.'+q,(0,0,com[n]))
            a=TYRE[n]; wheel(a[0],a[1]*1.08,*a[2:],lugs=15,deep=.014); bake(n+'.mud')
    for n,fn in(('trailer',trailer),('lorry',lorry)):
        if n in which: d=fn(); bake(n+'.body',(0,0,d['com'])); wheel(d['R'],d['W'],d['rim'],d['style'],22); bake(n+'.wheel'); axle(d['track'],d['R'],0,False,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True,False); bake(n+'.axleR',ao=False)
    if 'heavies' in which:
        for n,fn in(('tr_low',ms_low),('tr_tan',ms_tan)): d=fn(); bake(n+'.body',(0,0,d['com'])); wheel(d['R'],d['W'],d['rim'],d['style'],22); bake(n+'.wheel'); axle(d['track'],d['R'],0,False,False); bake(n+'.axleF',ao=False); axle(d['track'],d['R'],0,True,False); bake(n+'.axleR',ao=False)
        for fn in MS: fn(); bake(fn.__name__)
    if 'suv' in which: helm(); bake('helm')
    if 'yard' in which:
        for fn in(crates,logs,barrels,shed,container,tent,mast,pier): fn(); bake(fn.__name__)
    if 'map' in which:
        for n,fn in MP: fn(); bake(n)
    if 'town' in which: tw_all()
    if 'props' in which: cabin(); bake('cabin'); pump(); bake('pump'); flagpole(); bake('flag')
    if 'road' in which:
        for fn in RD: fn(); bake(fn.__name__,ao=False)
    if 'rocks' in which: rocks()
    if len(which)<len(ALL):      # some only: put them in place of the ones in the file, or at its end
        b=open(ROOT+'/assets/models.bin','rb').read(); o=8; sh=b[:4]==b'JOM2'; new={m[0]:m for m in MODELS}; old=[]
        for _ in range(struct.unpack_from('<I',b,4)[0]):
            n,nv,ni=struct.unpack_from('<16sII',b,o); o+=24; n=n.rstrip(b'\0').decode(); w,iw=('H',2) if sh and nv<65536 else ('I',4); old.append(new.pop(n) if n in new else (n,[b[o:o+nv*32]],struct.unpack_from(f'<{ni}{w}',b,o+nv*32))); o+=nv*32+ni*iw
        MODELS[:]=old+list(new.values())
    with open(ROOT+'/assets/models.bin','wb') as f:
        f.write(struct.pack('<4sI',b'JOM2',len(MODELS)))
        for n,v,i in MODELS: d=b''.join(v); f.write(struct.pack('<16sII',n.encode(),len(d)//32,len(i))+d+struct.pack(f'<{len(i)}'+('H' if len(d)//32<65536 else 'I'),*i))      # short numbers where they fit

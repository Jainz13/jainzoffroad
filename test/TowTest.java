import com.jainz.offroad.*; import java.io.*;
public class TowTest {
    static World w; static float[] q=new float[4];
    static void init() throws Exception { long t0=System.nanoTime(); w=new World(); w.load(new FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin")))); System.out.printf("map %.0f ms%n",(System.nanoTime()-t0)/1e6); }
    static void go(float x,float z){ long t0=System.nanoTime(); w.centre(x,z,true); System.out.printf("land around %.0f,%.0f in %.0f ms%n",x,z,(System.nanoTime()-t0)/1e6); }
    static void steps(Vehicle[] a, float sec, PhysTest.Ctl c){ Sim m=new Sim(); for(Vehicle v:a)m.all.add(v); for(int i=0;i<sec*240;i++){ if(c!=null)c.set(a[0],i/240f); m.step(); } }
    static void say(String n, Vehicle v){ System.out.printf("  %-26s %s at %.1f %.2f %.1f speed %.1f km/h up %.2f load %.0f %.0f %.0f %.0f sink %.2f %.2f rope %.0f%n",n,v.s.id,v.p[0],v.p[1],v.p[2],v.speed()*3.6,v.m[4],v.load[0],v.load[1],v.load[2],v.load[3],v.sink[0],v.sink[2],v.ropeF); }
    /** steer along a road */
    static void follow(Vehicle v, int road, int dir, float kmh){ float[] p=w.roads[road]; int b=0; float bd=1e9f; for(int i=0;i<p.length;i+=3){float d=(float)Math.hypot(p[i]-v.p[0],p[i+1]-v.p[2]); if(d<bd){bd=d;b=i;}} int k=Math.max(0,Math.min(p.length-3,b+dir*3*(1+(int)(Math.abs(v.speed())*.12f)))); float e=(float)Math.atan2(p[k]-v.p[0],p[k+1]-v.p[2])-v.yaw(); e=(float)Math.atan2(Math.sin(e),Math.cos(e)); v.steerIn=Math.max(-1,Math.min(1,e*2.2f)); v.throttle=Math.max(0,Math.min(1,(kmh/3.6f-v.speed())*.35f+.25f)); v.brake=v.speed()*3.6f>kmh*1.2f?.4f:0; }
    static Vehicle on(Spec s,int road,int pt,int dir){ float[] p=w.roads[road]; int i=pt*3,j=Math.max(0,Math.min(p.length-3,i+dir*3)); go(p[i],p[i+1]); Vehicle v=new Vehicle(w,s); v.place(p[i],p[i+1],(float)Math.atan2(p[j]-p[i],p[j+1]-p[i+1])); return v; }
    public static void main(String[] a) throws Exception { init();
        for(int r: new int[]{0,8,18}) for(Spec s:Spec.all()){ Vehicle v=on(s,r,20,1); steps(new Vehicle[]{v},1,null); final int rr=r; float x=v.p[0],z=v.p[2]; steps(new Vehicle[]{v},25,(q,t)->{ if(t%1<.005)w.centre(q.p[0],q.p[2],true); follow(q,rr,1,w.roadKind[rr]==0?70:w.roadKind[rr]==1?40:20);}); System.out.printf("road %d kind %d %s: %.0f m, %.0f km/h, damage %.2f, up %.2f%n",r,w.roadKind[r],s.name,Math.hypot(v.p[0]-x,v.p[2]-z),v.speed()*3.6,v.damage,v.m[4]); }
        for(int r: new int[]{0,8}){ Vehicle v=on(Spec.suv(),r,30,1); Vehicle t=new Vehicle(w,Spec.trailer()); t.passive=true; t.cargo=1200; t.cargoY=.45f; t.cargoZ=-.25f; float L=v.s.zBack-.14f-t.tongueZ(); t.place(v.wx(0,0,L),v.wz(0,0,L),v.yaw()); v.couple(t); steps(new Vehicle[]{v,t},2,null); say("coupled",v); say("",t); final int rr=r; float x=v.p[0],z=v.p[2]; steps(new Vehicle[]{v,t},25,(q,tt)->{ if(tt%1<.005)w.centre(q.p[0],q.p[2],true); follow(q,rr,1,45);}); say("after 25 s",v); say("",t); System.out.printf("  drove %.0f m, ball gap %.3f m%n",Math.hypot(v.p[0]-x,v.p[2]-z),v.gap(t)); }
        System.exit(0);
    }
}

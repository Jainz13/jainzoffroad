import com.jainz.offroad.*; import java.io.*;
public class PhysTest {
    static World w; 
    static void run(Vehicle v, float sec, Ctl c) { int n=(int)(sec*240); for (int i=0;i<n;i++) { if (c!=null) c.set(v, i/240f); v.step(); } }
    interface Ctl { void set(Vehicle v, float t); }
    static void say(String n, Vehicle v) { System.out.printf("%-34s pos %.1f %.2f %.1f  spd %.2f km/h up %.2f rpm %.0f g%d load %.0f %.0f %.0f %.0f sus %.3f %.3f %.3f %.3f sink %.2f %.2f %.2f %.2f spin %.1f %.1f %.1f %.1f dmg %.2f%n", n, v.p[0],v.p[1],v.p[2], v.speed()*3.6f, v.m[4], v.rpm, v.gear, v.load[0],v.load[1],v.load[2],v.load[3], v.sus[0],v.sus[1],v.sus[2],v.sus[3], v.sink[0],v.sink[1],v.sink[2],v.sink[3], v.spin[0],v.spin[1],v.spin[2],v.spin[3], v.damage); }
    static float dist(Vehicle v, float x, float z) { return (float)Math.hypot(v.p[0]-x, v.p[2]-z); }

    /** a clear strip of ground: mean slope along z within lo..hi (tan), soft layer as asked */
    static float[] find(float lo, float hi, float snowMin, float mudMin, float len, int skip) {
        java.util.Random r=new java.util.Random(3);
        for (int k=0;k<400000;k++) { float x=CX+r.nextFloat()*760-380, z=CZ+r.nextFloat()*760-380, yaw=r.nextFloat()*6.28f, dx=(float)Math.sin(yaw), dz=(float)Math.cos(yaw);
            float g=(w.base(x+dx*len,z+dz*len)-w.base(x,z))/len; if (g<lo||g>hi) continue; boolean ok=true; float pr=w.base(x,z);
            for (float d=-3; d<len+4&&ok; d+=1) { float px=x+dx*d,pz=z+dz*d; if (World.b(w.snow,px,pz)*.75f<snowMin||World.b(w.mud,px,pz)<mudMin||World.b(w.ice,px,pz)>.01f) ok=false; float e=w.base(px,pz); if (d>0&&Math.abs(e-w.base(x,z)-g*d)>1.2f) ok=false; float side=Math.abs(w.base(px+dz,pz-dx)-w.base(px-dz,pz+dx))/2; if (side>.12f) ok=false; if (mudMin>0&&w.waterDepth(px,pz)>.25f) ok=false;
                for (int cx=(int)(px/8)-1;cx<=px/8+1&&ok;cx++) for (int cz=(int)(pz/8)-1;cz<=pz/8+1&&ok;cz++) for (int t:w.treesIn(cx,cz)) if (Math.hypot(w.trees[t]-px,w.trees[t+1]-pz)<2.2) ok=false; }
            if (ok&&skip--<=0) return new float[]{x,z,yaw,g}; }
        return null; }
    static void strip(String n, Spec s, float[] at, int drive, boolean lock, float thr, float len) {
        if (at==null) { System.out.println(n+" no place"); return; }
        w.wipe(); Vehicle v=new Vehicle(w,s); v.drive=drive; v.lockers=lock; v.place(at[0],at[1],at[2]); run(v,1.5f,null); float x0=v.p[0],z0=v.p[2],t=0,mx=0,best=0; float yaw=at[2];
        while (t<25&&dist(v,x0,z0)<len) { v.throttle=thr; float e=yaw-v.yaw(); e=(float)Math.atan2(Math.sin(e),Math.cos(e)); v.steerIn=Math.max(-1,Math.min(1,e*2)); v.step(); t+=1/240f; mx=Math.max(mx,v.speed()); }
        System.out.printf("  %-9s %-26s slope %2.0f%% %s thr %.1f: %s %.1f m in %.1f s, top %.0f km/h, sink %.2f, wheels %.1f %.1f %.1f %.1f rpm %.0f g%d%n",s.name,n,at[3]*100,(drive==0?"2H":drive==1?"4H":"4L")+(lock?"+lock":""),thr,dist(v,x0,z0)>=len?"made it":"STUCK  ",dist(v,x0,z0),t,mx*3.6,(v.sink[0]+v.sink[1])/2,v.spin[0]*s.R,v.spin[1]*s.R,v.spin[2]*s.R,v.spin[3]*s.R,v.rpm,v.gear);
    }
    static void init() throws Exception { TowTest.init(); w=TowTest.w; }
    static float CX,CZ;
    public static void main(String[] a) throws Exception {
        init(); Object[][] places={{"snow",5500f,2300f},{"marsh",2150f,6100f},{"desert",6100f,6100f},{"plain",3600f,3700f},{"mountain",2700f,1900f}};
        for (Object[] pl:places) { String n=(String)pl[0]; CX=(Float)pl[1]; CZ=(Float)pl[2]; TowTest.go(CX,CZ); boolean mud=n.equals("marsh");
            float[] flat=find(-.04f,.04f,n.equals("snow")?.28f:0,mud?.7f:0,30,0), hill=find(.18f,.26f,n.equals("snow")?.15f:0,0,22,0);
            for (Spec s:Spec.all()) { strip(n+" flat",s,flat,0,false,.7f,30); strip(n+" flat",s,flat,1,false,.7f,30); strip(n+" flat",s,flat,2,true,.6f,30); strip(n+" hill",s,hill,1,false,.9f,22); strip(n+" hill",s,hill,2,true,.7f,22); } }
        System.exit(0);
    }
}

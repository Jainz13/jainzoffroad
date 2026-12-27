package com.jainz.offroad; import java.io.*;
/** the settlements of 0.7: a load from and to each on paper (TownTest), and driven: TownTest drive 53,54,60 [car] */
public class TownTest {
    public static void main(String[] a) throws Exception {
        World w=JobTest.w=new World(); w.load(new FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin")))); Jobs j=JobTest.j=new Jobs(w); int bad=0; boolean drive=a.length>0&&a[0].equals("drive"); String only=","+(drive?a[1]:"")+",";
        for(int i=52;i<w.sites.length;i++){ World.Site s=w.sites[i]; if(drive&&!only.contains(","+i+","))continue; boolean big=s.kind!=7; World.Site near=null; float bd=1e9f; for(int k=0;k<52;k++){ World.Site t=w.sites[k]; if(t.kind==5||t.kind==7)continue; float d=j.route.between(s.x,s.z,t.x,t.z,big); if(d>600&&d<bd){bd=d;near=t;} }
            if(near==null){System.out.println("NO WAY to "+s.name);bad++;continue;} String[] st=Jobs.stock(s,big,new String[]{"NOTHING OF ITS OWN","crates","500"});
            if(!drive){ Jobs.Job o=j.goods(s,near,st,big),b=j.goods(near,s,Jobs.stock(near,big,new String[]{"heavy crates","crates","1050"}),big); int c=0; for(int d=0;d<40;d++){ j.done=d; j.list(s.x,s.z); for(Jobs.Job q:j.offers)if(q.from==s||q.to==s)c++; } Places.Place p=j.places.of(s); float[] q=new float[4]; boolean rd=w.road(p.bx,p.bz,q); System.out.printf("%d %s, %s: %s %.0f m $%d; back %s; in %d of 40 job lists; bay %.1f m from the lane, water %.2f%n",i,s.name,big?"trailer":"small load",o==null?"NONE":o.title,bd,o==null?0:o.pay,b==null?"NONE":b.title,c,rd?q[0]:-1,w.waterAt(p.bx,p.bz)-w.wild(p.bx,p.bz)); if(o==null||b==null)bad++; continue; }
            for(int dir=0;dir<2;dir++){ j.drop(); j.sim.all.clear(); j.player(new Vehicle(w,Spec.all()[a.length>2?Integer.parseInt(a[2]):1])); JobTest.say("== "+s.name); JobTest.go(dir==0?j.goods(s,near,st,big):j.goods(near,s,st,big)); } }
        System.out.println(bad+JobTest.fails==0?"ALL OK":bad+JobTest.fails+" FAILED"); System.exit(0);
    }
}

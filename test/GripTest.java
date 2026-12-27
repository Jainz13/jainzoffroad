package com.jainz.offroad; import java.io.*;
/** How planted a car feels to a thumb on glass: all pedals and the steering go straight to full. java GripTest [CARS] */
public class GripTest {
    static World w; static final String[] G={"sealed","wet sealed","gravel road","dry grass","wet grass","packed snow","deep snow","sand track","dry sand","mud","ice"};
    static final float X=4040,Z=4000;
    static void fill(byte[] p,float v){ java.util.Arrays.fill(p,(byte)Math.round(v*255)); }
    static void make(int g){ w.wipe(); java.util.Arrays.fill(w.h,600); fill(w.snow,g==5?.25f:g==6?.6f:0); fill(w.mud,g==9?.8f:0); fill(w.packed,g==0||g==1||g==2||g==5||g==7?1:0); fill(w.tar,g<2?1:0); fill(w.sand,g==7||g==8?1:0); fill(w.ice,g==10?1:0); fill(w.rock,0); fill(w.thaw,g==9?.25f:0); w.rainWet=g==1||g==4?1:0; }
    static Vehicle car(int c,int drive,float kmh){ Vehicle v=new Vehicle(w,Spec.all()[c]); v.drive=drive; v.place(X,Z-420,0); for(int i=0;i<240;i++)v.step(); float V=kmh/3.6f; v.v[2]=V; for(int i=0;i<4;i++)v.spin[i]=V/v.s.R; v.gear=kmh>60?3:kmh>25?2:1; return v; }
    static float beta(Vehicle v){ float a=v.v[0]*v.m[0]+v.v[2]*v.m[2],f=v.speed(); return Math.hypot(a,f)<2?0:(float)Math.toDegrees(Math.atan2(Math.abs(a),Math.abs(f))); }
    static String row(int c,int g){ make(g); StringBuilder b=new StringBuilder();
        Vehicle v=car(c,1,60); float z=v.p[2]; int i=0; for(;i<240*14&&v.speed()>.3f;i++){ v.brake=Math.min(1,v.brake+4.5f/240); v.step(); } b.append(String.format("stop from 60 %4.0f m, ",v.p[2]-z));
        v=car(c,1,60); float x=v.p[0]; z=v.p[2]; for(i=0;i<240*14&&v.speed()>1;i++){ v.brake=Math.min(1,v.brake+4.5f/240); v.steerIn=Math.min(.6f,v.steerIn+3.4f/240); v.step(); } b.append(String.format("swerve while braking %4.1f m, ",Math.abs(v.p[0]-x)));
        v=car(c,1,50); float best=0,worst=0,sum=0; int n=0; for(i=0;i<240*5;i++){ v.steerIn=Math.min(1,v.steerIn+3.4f/240); v.throttle=v.speed()<50/3.6f?.45f:0; v.step(); if(i>480){ sum+=Math.abs(v.om[1])*Math.hypot(v.v[0],v.v[2])/9.81f; n++; } worst=Math.max(worst,beta(v)); } b.append(String.format("full lock at 50: %.2f g at %2.0f km/h, side slip %2.0f deg; ",sum/n,Math.hypot(v.v[0],v.v[2])*3.6f,worst));
        for(int d=0;d<2;d++){ v=car(c,d,20); worst=0; float t50=99; for(i=0;i<240*7;i++){ v.throttle=Math.min(1,v.throttle+2.6f/240); v.steerIn=Math.min(.35f,v.steerIn+3.4f/240); v.step(); worst=Math.max(worst,beta(v)); } b.append(String.format("full gas in a bend %s side slip %2.0f; ",d==0?"2H":"4H",worst)); }
        v=car(c,1,0); float slip=0; for(i=0;i<240*20&&v.speed()<50/3.6f;i++){ v.throttle=Math.min(1,v.throttle+2.6f/240); v.step(); for(int k=0;k<4;k++)slip=Math.max(slip,v.slip[k]); } b.append(String.format("0 to 50 %4.1f s, wheelspin %4.1f m/s",i/240f,slip)); return b.toString(); }
    public static void main(String[] a) throws Exception { w=new World(); w.load(new FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin")))); w.centre(X,Z,true);
        java.util.Arrays.fill(w.treeCell,null); java.util.Arrays.fill(w.rockCell,null); w.solids.clear(); java.util.Arrays.fill(w.wc,(short)0);
        for(String q:(a.length>0?a[0]:"0").split(","))for(int g=0;g<G.length;g++){ int c=Integer.parseInt(q); System.out.printf("%-7s %-11s %s%n",Spec.all()[c].id,G[g],row(c,g)); } System.exit(0); }
}

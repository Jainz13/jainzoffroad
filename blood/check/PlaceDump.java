package com.jainz.offroad;
import java.io.*; import java.util.*;
/** Prints what the Java version puts at the places, for comparing with blood/game/placeprobe.blood. Run in a folder with assets/. */
public class PlaceDump {
    static PrintStream o; static void p(String t, float... v) { StringBuilder b = new StringBuilder(t); for (float f : v) b.append(' ').append(Float.floatToIntBits(f)); o.println(b); }
    public static void main(String[] a) throws Exception {
        o = new PrintStream(new BufferedOutputStream(new FileOutputStream(a[0]))); World w = new World(); w.load(new FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin")))); int before = w.side.texts.size(); long t0 = System.nanoTime(); Places all = new Places(w); System.out.println("places " + (System.nanoTime() - t0) / 1000 + " us");
        for (Places.Place q : all.all) { o.println("words " + q.s.name + " " + q.items.size() + " " + q.walls.size() + " " + q.pump); p("place", q.bx, q.bz, q.yaw, q.px, q.pz); for (Places.Item i : q.items) { o.println("words " + i.model + " " + i.snow); p("item", i.x, i.y, i.z, i.yaw, i.hw, i.hl, Places.far(i)); } for (float[] s : q.walls) p("wall", s); Places.Place n = all.near(q.bx + 1, q.bz); int at = -1; for (int i = 0; i < all.all.length; i++) if (all.all[i] == n) at = i; o.println("words near " + at + " " + w.solids.size()); float[] lit = new float[24]; int c = w.side.lights(q.bx, q.bz, lit, 6); for (int k = 0; k < 6; k++) p("lamp", c, lit[k * 4], lit[k * 4 + 1], lit[k * 4 + 2], lit[k * 4 + 3]); }
        for (int i = before; i < w.side.texts.size(); i++) { Roadside.Text t = w.side.texts.get(i); p("sign", t.x, t.y, t.z, t.yaw, t.size); o.println("words " + t.line[0]); } o.close();
    }
}

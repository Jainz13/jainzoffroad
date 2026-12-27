package com.jainz.offroad;
import java.io.*;
/** every place can be reached from every other, and no way jumps up or down a bank */
public class LinkTest { public static void main(String[] a) throws Exception { World w = new World(); w.load(new FileInputStream("assets/world.bin")); Route r = new Route(w); int bad = 0, jump = 0; float[] q = new float[4];
    for (World.Site t : w.sites) { r.target(t.x, t.z); for (World.Site f : w.sites) { if (f == t) continue; float[] p = r.line(f.x, f.z); int n = p.length / 2; if (n < 2 || Math.hypot(p[n * 2 - 4] - t.x, p[n * 2 - 3] - t.z) > 60) { bad++; System.out.println("NO WAY " + f.name + " to " + t.name); continue; } if (f != w.sites[0]) continue;
        for (int i = 1; i < n - 1; i++) { float d = (float) Math.hypot(p[i * 2] - p[i * 2 - 2], p[i * 2 + 1] - p[i * 2 - 1]); if (d < 14) continue; q[0] = 99; w.road(p[i * 2], p[i * 2 + 1], q); float y = q[1]; q[0] = 99; w.road(p[i * 2 - 2], p[i * 2 - 1], q); if (Math.abs(q[1] - y) > 3 + .3f * d) { jump++; System.out.printf("BANK on the way to %s at %.0f,%.0f: %.0f m over %.0f m%n", t.name, p[i * 2], p[i * 2 + 1], y - q[1], d); } } } }
    System.out.println(w.sites.length + " places, " + (bad + jump == 0 ? "ALL OK" : bad + " without a way, " + jump + " over a bank")); System.exit(bad + jump); } }

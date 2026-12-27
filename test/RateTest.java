package com.jainz.offroad;
import java.util.*;
/** Drives the same bit of road with pictures at 30, 60 and 120 a second, on an even and on an uneven clock. The car must end up at the same place to the last digit, and what is drawn must move as evenly as the car. */
public class RateTest {
    static World w; static int bad; static void ok(String n, boolean b) { if (!b) bad++; System.out.println((b ? "ok   " : "FAIL ") + n); }
    /** returns where it stands after 12 s and the unevenness of the drawn way, in mm, with and without Smooth */
    static double[] run(int fps, float wild, boolean smooth) {
        float[] p = w.roads[0]; int k = 20; w.centre(p[k * 3], p[k * 3 + 1], true); w.wipe(); Vehicle v = new Vehicle(w, Spec.all()[0]); v.place(p[k * 3], p[k * 3 + 1], (float) Math.atan2(p[k * 3 + 3] - p[k * 3], p[k * 3 + 4] - p[k * 3 + 1])); List<Vehicle> all = Collections.singletonList(v); Smooth s = new Smooth(); Random q = new Random(1);
        double acc = 0, t = 0, err = 0; int steps = 0, n = 0; double lx = 0, lz = 0, lt = 0, lv = 0; float cam = 0, camT = 0; while (steps < 240 * 12) {
            float dt = 1f / fps * (1 + wild * (q.nextFloat() - .5f)); t += dt; acc += dt; while (acc >= Vehicle.DT) { if (acc < 2 * Vehicle.DT) s.keep(all); v.throttle = .5f; v.v[0] += 0; if (steps < 240 * 12) { v.step(); steps++; } acc -= Vehicle.DT; }
            float[] m = v.m.clone(); float x0 = v.p[0]; if (smooth) s.show((float) (acc / Vehicle.DT)); double x = v.p[0], z = v.p[2]; s.back(); if (v.p[0] != x0 || !Arrays.equals(m, v.m)) throw new RuntimeException("not put back");
            if (n++ > fps * 4 && steps < 240 * 12) { double speed = Math.hypot(x - lx, z - lz) / dt, real = Math.hypot(v.v[0], v.v[2]); err = Math.max(err, Math.abs(speed - real) * dt * 1000); } lx = x; lz = z;
        }
        return new double[]{v.p[0], v.p[1], v.p[2], err};
    }
    public static void main(String[] a) throws Exception {
        w = new World(); w.load(new java.io.FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new java.io.DataInputStream(new java.io.FileInputStream("assets/rocks.bin"))));
        double[] first = null; for (int f : Rate.FPS) for (float wild : new float[]{0, .3f}) { double[] s = run(f, wild, true), r = run(f, wild, false); if (first == null) first = s; ok(f + " a second" + (wild > 0 ? ", uneven clock" : "") + String.format(": same place, drawn way off by at most %.1f mm a picture, %.1f without smoothing", s[3], r[3]), s[0] == first[0] && s[1] == first[1] && s[2] == first[2] && s[3] < 12); }
        // a camera that runs after a car at 20 m/s is the same way behind at every rate
        for (int f : Rate.FPS) { float x = 0; for (int i = 1; i <= f * 3; i++) x = Smooth.follow(x, 20f * (i - 1) / f, 20f * i / f, 34, 1f / f); ok(f + " a second: camera " + (60 - x) + " m behind", Math.abs(60 - x - 20 / 34f) < .01); }
        Rate r = new Rate(); r.pick = 2; ok("warm is told once", r.heat(1, 2) && !r.heat(1, 2) && r.warm); for (int i = 0; i < 14; i++) r.heat(0, 2); ok("not at once back up", r.warm); r.heat(0, 2); r.heat(0, 2); ok("cool again", !r.warm); long t = 1; for (int i = 0; i < 200; i++) r.count(t += 8333333L); ok("counts " + r.fps, Math.abs(r.fps - 120) < .5);
        System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED"); System.exit(bad);
    }
}

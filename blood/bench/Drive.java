package com.jainz.offroad;
import java.io.*; import java.nio.file.*; import java.util.*;
/** The same drives as ../game/bench.blood, for comparing the two and timing them. See run.sh.
 *  make FILE: finds three places and writes what the pedals and the wheel do, ten times a second for a minute.
 *  -Dgrains=N: the grains of the ruts fall differently, to see how far the Java version strays from itself.
 *  run FILE ROUNDS [keep]: drives them. keep: the ruts and the fine ground of the last round stay, so no ground is made while the clock runs. */
public final class Drive {
    static final int STEPS = 14400; static World w; static Spec s; static Roadside side;
    static final class Plan { String name; float cx, cz, x, z, yaw; float[] c = new float[603 * 3]; }
    static void load() throws Exception { w = new World(); w.load(new BufferedInputStream(new FileInputStream("assets/world.bin"), 1 << 16)); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin")))); s = Spec.all()[8]; side = w.side; }
    /** noside: without rails and posts */ static void sides() { w.side = Boolean.getBoolean("noside") ? null : side; }
    static Vehicle down(Plan p) { Vehicle v = new Vehicle(w, s); v.drive = Vehicle.H4; v.place(p.x, p.z, p.yaw); for (int i = 0; i < 240; i++) v.step(); return v; }
    static void set(Vehicle v, float[] c, int i) { int k = i / 24 * 3; v.throttle = c[k]; v.brake = c[k + 1]; v.steerIn = c[k + 2]; }
    static List<Plan> read(String f) throws Exception { List<Plan> l = new ArrayList<Plan>(); Plan p = null; int n = 0; for (String t : Files.readAllLines(Paths.get(f))) { String[] a = t.trim().split(" "); if (a.length == 6) { p = new Plan(); p.name = a[0]; p.cx = Float.parseFloat(a[1]); p.cz = Float.parseFloat(a[2]); p.x = Float.parseFloat(a[3]); p.z = Float.parseFloat(a[4]); p.yaw = Float.parseFloat(a[5]); n = 0; l.add(p); } else for (String q : a) p.c[n++] = Float.parseFloat(q); } return l; }

    public static void main(String[] a) throws Exception {
        Locale.setDefault(Locale.US); load(); if (a[0].equals("make")) { make(a[1]); return; }
        int rounds = Integer.parseInt(a[2]); boolean keep = a.length > 3;
        for (Plan p : read(a[1])) {
            w.side = side; w.centre(p.cx, p.cz, true); w.wipe(); sides(); for (int i = Integer.getInteger("grains", 0); i > 0; i--) w.press(p.cx, p.cz, 0, .001f);
            for (int r = 0; r < rounds; r++) {
                if (!keep) w.wipe(); Vehicle v = down(p); if (r == 0) say(p, v, 0); long t = System.nanoTime();
                if (r == 0) for (int i = 0; i < STEPS; i++) { set(v, p.c, i); v.step(); if ((i + 1) % 240 == 0) say(p, v, (i + 1) / 240); }
                else for (int i = 0; i < STEPS; i++) { set(v, p.c, i); v.step(); }
                t = System.nanoTime() - t; if (r > 0) System.out.printf("T %s %d %.1f%n", p.name, r, t / (double) STEPS);
            }
        }
        System.exit(0);
    }
    static void say(Plan p, Vehicle v, int t) { System.out.printf("P %s %d %.4f %.4f %.4f %.4f %.1f %d %.3f %.3f%n", p.name, t, v.p[0], v.p[1], v.p[2], v.speed(), v.rpm, v.gear, v.damage, (v.sink[0] + v.sink[1] + v.sink[2] + v.sink[3]) / 4); }

    // ------------------------------------------------------------------ choosing the drives
    static float at(float t, float[] k) { for (int i = 2; i < k.length; i += 2) if (t < k[i]) { float f = (t - k[i - 2]) / (k[i] - k[i - 2]); return k[i - 1] + (k[i + 1] - k[i - 1]) * f; } return k[k.length - 1]; }
    static void make(String f) throws Exception {
        PrintWriter o = new PrintWriter(f); Random r = new Random(7);
        road(o); wild(o, "soft", new float[][]{{2150, 6100}, {5500, 2300}, {5176, 2269}}, r); wild(o, "grass", new float[][]{{3600, 3700}, {3856, 5791}}, r); rail(o, r); o.close(); System.exit(0);
    }
    /** the road again, with a heavy hand on the wheel: the drive that rubs along rails and hits posts the most */
    static void rail(PrintWriter o, Random r) throws Exception {
        Plan best = null; float top = -1; for (int n = 0; n < 60; n++) { Plan p = new Plan(); p.name = "rails"; p.cx = asphalt.cx; p.cz = asphalt.cz; p.x = asphalt.x; p.z = asphalt.z; p.yaw = asphalt.yaw; float b = r.nextFloat() * .16f - .08f, c = r.nextFloat() * .1f; for (int i = 0; i < 603; i++) { p.c[i * 3] = Math.min(1, asphalt.c[i * 3] + .1f); p.c[i * 3 + 1] = asphalt.c[i * 3 + 1]; p.c[i * 3 + 2] = Math.round(1e4f * (asphalt.c[i * 3 + 2] * 1.1f + b + c * (float) Math.sin(i * .05f))) / 1e4f; p.c[i * 3] = Math.round(1e4f * p.c[i * 3]) / 1e4f; }
            w.centre(p.cx, p.cz, true); w.wipe(); Vehicle v = down(p); float sum = 0; boolean ok = true; for (int q = 0; q < STEPS && ok; q++) { set(v, p.c, q); v.step(); sum += Math.min(3, v.rub) + Math.min(5, v.hit); if (Math.abs(v.p[0] - p.cx) > 440 || Math.abs(v.p[2] - p.cz) > 440 || v.m[4] < .3f) ok = false; } if (ok && sum > top) { top = sum; best = p; System.out.printf("rails: rubbing and blows %.0f, damage %.2f%n", sum, v.damage); } } put(o, best);
    }
    static Plan asphalt;
    static void put(PrintWriter o, Plan p) { o.printf("%s %.3f %.3f %.3f %.3f %.5f%n", p.name, p.cx, p.cz, p.x, p.z, p.yaw); for (int i = 0; i < 603; i++) o.printf("%.3f %.3f %.4f%n", p.c[i * 3], p.c[i * 3 + 1], p.c[i * 3 + 2]); }
    /** twice more without a knock: the grains of the ruts fall a little differently each time, and a place where that decides everything says nothing */
    static boolean safe(Plan p) { for (int k = 0; k < 2; k++) { w.wipe(); Vehicle v = down(p); for (int i = 0; i < STEPS; i++) { set(v, p.c, i); v.step(); } if (v.damage > .02f) return false; } return true; }
    static float slow(float t) { return at(t, new float[]{0, 1, 27, 1, 28, 0, 32, 0, 33, 1, 60, 1}); }
    /** along sealed road: a driver looks 14 m ahead; what that driver did is the table */
    static void road(PrintWriter o) throws Exception {
        Plan best = null; float far = 0; for (int i = 0; i < w.roads.length; i++) { if (w.roadKind[i] != 0) continue; float len = w.run[i][w.run[i].length - 1]; for (float s0 = 60; s0 < len - 800; s0 += 700) {
            Plan p = new Plan(); p.name = "road"; float[] a = new float[3], b = new float[3], m = new float[3]; spot(i, s0, a); spot(i, s0 + 3, b); spot(i, s0 + 350, m); p.cx = Math.round(m[0]); p.cz = Math.round(m[1]); p.x = a[0]; p.z = a[1]; p.yaw = (float) Math.atan2(b[0] - a[0], b[1] - a[1]); p.x = Math.round(p.x * 100) / 100f; p.z = Math.round(p.z * 100) / 100f; p.yaw = Math.round(p.yaw * 1000) / 1000f; w.centre(p.cx, p.cz, true); w.wipe(); Vehicle v = down(p); float st = 0, way = 0; int seg = 0; boolean ok = true; float now = s0;
            for (int q = 0; q < STEPS && ok; q++) { if (q % 24 == 0) { float bd = 1e9f; for (float e = now; e < now + 6; e += .25f) { spot(i, e, m); float d = (float) Math.hypot(m[0] - v.p[0], m[1] - v.p[2]); if (d < bd) { bd = d; now = e; } } if (bd > 3.6f) ok = false; spot(i, now + 8 + v.speed() * .6f, m); float e = (float) Math.atan2(m[0] - v.p[0], m[1] - v.p[2]) - v.yaw(); e = (float) Math.atan2(Math.sin(e), Math.cos(e)); float t = q / 240f, want = 14 * slow(t); int k = q / 24 * 3; p.c[k] = Math.max(0, Math.min(1, (want - v.speed()) * .35f)); p.c[k + 1] = want < v.speed() - 1.5f ? .35f : 0; p.c[k + 2] = Math.max(-1, Math.min(1, e * 1.6f)); for (int j = 0; j < 3; j++) p.c[k + j] = Float.parseFloat(String.format("%.4f", p.c[k + j])); if (Math.abs(v.p[0] - p.cx) > 420 || Math.abs(v.p[2] - p.cz) > 420) ok = false; } set(v, p.c, q); v.step(); }
            if (ok && v.damage < .01f && safe(p) && now - s0 > far) { far = now - s0; best = p; } } if (best != null) break; }
        System.out.println("road " + far + " m"); asphalt = best; put(o, best);
    }
    static void spot(int i, float s, float[] o) { float[] r = w.run[i], p = w.roads[i]; int k = 0; while (k < r.length - 2 && r[k + 1] < s) k++; float t = Math.max(0, Math.min(1, (s - r[k]) / Math.max(.01f, r[k + 1] - r[k]))); for (int c = 0; c < 3; c++) o[c] = p[k * 3 + c] + (p[k * 3 + 3 + c] - p[k * 3 + c]) * t; }
    /** away from roads, weaving to a fixed pattern; the place where the car gets far over the right ground wins */
    static void wild(PrintWriter o, String name, float[][] mid, Random r) throws Exception {
        Plan best = null; float top = -1; for (float[] c : mid) { w.centre(c[0], c[1], true); for (int n = 0; n < 60; n++) {
            Plan p = new Plan(); p.name = name; p.cx = c[0]; p.cz = c[1]; p.x = Math.round(c[0] + r.nextFloat() * 600 - 300); p.z = Math.round(c[1] + r.nextFloat() * 600 - 300); p.yaw = Math.round(r.nextFloat() * 628) / 100f; float ph = r.nextFloat() * 6;
            if (kind(name, p.x, p.z) < .5f || w.waterDepth(p.x, p.z) > .1f) continue; for (int i = 0; i < 603; i++) { float t = i / 10f; p.c[i * 3] = Math.round(1000 * slow(t) * (.62f + .25f * (float) Math.sin(t * .7f))) / 1000f; p.c[i * 3 + 1] = slow(t) < .1f ? .4f : 0; p.c[i * 3 + 2] = Math.round(1e4f * (.35f * (float) Math.sin(t * .45f + ph) + .12f * (float) Math.sin(t * 1.3f))) / 1e4f; }
            w.wipe(); Vehicle v = down(p); float way = 0, on = 0; boolean ok = true; int q = 0; for (; q < STEPS && ok; q++) { set(v, p.c, q); v.step(); way += Math.abs(v.speed()) * Vehicle.DT; if (q % 60 == 0) { on += kind(name, v.p[0], v.p[2]) * 60; if (Math.abs(v.p[0] - p.cx) > 420 || Math.abs(v.p[2] - p.cz) > 420 || v.m[4] < .5f || v.damage > .02f || w.waterDepth(v.p[0], v.p[2]) > .6f) ok = false; } }
            if (!ok || !safe(p)) continue; float sc = Math.min(way, 260) * on / STEPS; if (sc > top) { top = sc; best = p; System.out.printf("%s %.0f m, right ground %.2f, damage %.3f%n", name, way, on / STEPS, v.damage); } } }
        put(o, best);
    }
    static float kind(String n, float x, float z) { float sn = World.b(w.snow, x, z), m = World.b(w.mud, x, z), pk = World.b(w.packed, x, z), g = World.b(w.grass, x, z); if (n.equals("soft")) return Math.min(1, Math.max(m, sn)) * (1 - pk); return g * (1 - Math.min(1, m + sn)) * (1 - pk); }
}

package com.jainz.offroad; import java.io.*; import java.util.*;
/** Does the wheel display say what the wheels do? Drives on made ground without a picture. java WheelTest [frames a second] */
public class WheelTest {
    static World w; static float FPS = 60; static int bad; static final float X = GripTest.X, Z = GripTest.Z; interface Ctl { void set(Vehicle v, float t); }
    static float[][] share; static int most; static boolean wrong; static float flips;
    /** share[wheel][state] of the time after `from` seconds */
    static WheelShow run(Vehicle v, float sec, float from, Ctl c) {
        WheelShow s = new WheelShow(); share = new float[4][5]; int n = (int) (sec * FPS), all = 0, ch = 0; float[] air = new float[4], spun = new float[4], stuck = new float[4]; wrong = false; double acc = 0; float dt = 1 / FPS;
        for (int f = 0; f < n; f++) { c.set(v, f * dt); acc += dt; while (acc >= Vehicle.DT) { v.step(); acc -= Vehicle.DT; } s.update(v, dt); if (f * dt < from) { ch = s.changes; continue; } all++; for (int i = 0; i < 4; i++) { share[i][s.state[i]]++; air[i] = v.load[i] == 0 ? air[i] + dt : 0; float tread = Math.abs(v.spin[i] * v.s.R), ground = Math.abs(v.spin[i] * v.s.R - v.slip[i]); spun[i] = v.load[i] > 1500 && tread > ground && Math.abs(v.slip[i]) > 1.8f + .15f * ground ? spun[i] + dt : 0; stuck[i] = v.load[i] > 1500 && tread < .01f && ground > 1.2f ? stuck[i] + dt : 0; if (air[i] > .3f && s.state[i] != WheelShow.AIR || spun[i] > .3f && s.state[i] != WheelShow.SPIN || stuck[i] > .3f && s.state[i] != WheelShow.LOCK) wrong = true; } }
        for (float[] a : share) for (int j = 0; j < 5; j++) a[j] /= all; flips = (s.changes - ch) / 4f * 60 / (sec - from); if (wrong) { bad++; System.out.println("BAD: shown state does not follow the physics"); } return s;
    }
    static String line() { StringBuilder b = new StringBuilder(); for (int i = 0; i < 4; i++) { b.append(new String[]{"FL", "FR", "RL", "RR"}[i]); for (int j = 0; j < 5; j++) if (share[i][j] > .005f) b.append(String.format(" %s %.0f%%", WheelShow.NAME[j], share[i][j] * 100)); b.append("; "); } return b + String.format("%.1f changes a wheel a minute", flips); }
    static void want(String n, boolean ok) { if (!ok) bad++; System.out.println((ok ? "ok   " : "BAD  ") + n + ": " + line()); }
    static float both(int a, int b, int s) { return Math.min(share[a][s], share[b][s]); }
    public static void main(String[] a) throws Exception {
        if (a.length > 0) FPS = Float.parseFloat(a[0]); GripTest.w = w = new World(); w.load(new FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin")))); w.centre(X, Z, true);
        Arrays.fill(w.treeCell, null); Arrays.fill(w.rockCell, null); w.solids.clear(); Arrays.fill(w.wc, (short) 0); Spec[] all = Spec.all();
        for (int car = 0; car < all.length; car++) for (int d = 0; d < 3; d++) { GripTest.make(0); final float kmh = d == 2 ? 14 : 50; Vehicle v = GripTest.car(car, d, kmh); v.lockers = false;
            run(v, 14, 1, new Ctl() { public void set(Vehicle v, float t) { v.throttle = Math.max(0, Math.min(1, (kmh / 3.6f - v.speed()) * .35f + .2f)); v.steerIn = (float) Math.sin(t * .8f) * .15f; } }); float g = 1; for (int i = 0; i < 4; i++) g = Math.min(g, share[i][0]); want(all[car].id + " calm on tarmac " + new String[]{"2H", "4H", "4L"}[d], g > .97f && flips < 4); }
        Ctl gas = new Ctl() { public void set(Vehicle v, float t) { v.help = false; v.throttle = 1; } };
        GripTest.make(9); GripTest.fill(w.thaw, 1); GripTest.fill(w.mud, 1); Vehicle v = GripTest.car(8, 1, 0); run(v, 1.6f, .4f, gas); want("full gas in mud, 4H", both(0, 1, 2) > .6f && both(2, 3, 2) > .6f);
        GripTest.make(10); v = GripTest.car(8, 0, 0); run(v, 4, 1, gas); want("full gas on ice, 2H, only the rear", both(2, 3, 2) > .9f && both(0, 1, 0) > .8f);
        GripTest.make(2); v = GripTest.car(8, 1, 70); run(v, 1.8f, .6f, new Ctl() { public void set(Vehicle v, float t) { v.help = false; v.brake = 1; } }); want("full brake on gravel, help off", both(0, 1, 3) > .9f && both(2, 3, 3) > .9f);
        GripTest.make(0); v = GripTest.car(8, 1, 70); run(v, 2.5f, .3f, new Ctl() { public void set(Vehicle v, float t) { v.brake = 1; } }); want("full brake on tarmac, help on, none locked", share[0][3] + share[1][3] + share[2][3] + share[3][3] < .1f);
        GripTest.make(2); v = GripTest.car(8, 0, 40); run(v, 1.5f, .4f, new Ctl() { public void set(Vehicle v, float t) { v.handbrake = true; } }); want("handbrake on gravel, only the rear locked", both(2, 3, 3) > .9f && share[0][3] + share[1][3] < .1f);
        // standing across two humps
        for (int car = 0; car < all.length; car++) { GripTest.make(0); v = new Vehicle(w, all[car]); v.place(X, Z, 0); humps(v); v.place(X, Z, 0); for (int i = 0; i < 1200; i++) { v.brake = 1; v.step(); } run(v, 3, .5f, new Ctl() { public void set(Vehicle v, float t) { v.brake = 1; } }); int up = 0, down = 0; for (int i = 0; i < 4; i++) { if (share[i][4] > .99f) up++; if (share[i][0] > .99f) down++; } want(all[car].id + " with a wheel in the air, loads " + Math.round(v.load[0]) + " " + Math.round(v.load[1]) + " " + Math.round(v.load[2]) + " " + Math.round(v.load[3]), up >= 1 && up + down == 4); }
        System.out.println(bad == 0 ? "wheel display: all right" : bad + " wrong"); System.exit(bad == 0 ? 0 : 1);
    }
    /** humps under front right and rear left: the car stands across them and a wheel of the other two hangs */
    static void humps(Vehicle v) { int n = World.WN - 1; for (int i = 1; i < 3; i++) { float lx = (i & 1) == 0 ? v.s.track / 2 : -v.s.track / 2, lz = i < 2 ? v.s.zFront : v.s.zRear(), x = v.wx(lx, 0, lz), z = v.wz(lx, 0, lz); for (int a = -2; a <= 2; a++) for (int b = -1; b <= 1; b++) { int gx = Math.round(x) + a, gz = Math.round(z) + b; if ((lx > 0 ? gx - x : x - gx) > -.6f) w.h[(gz & n) * World.WN + (gx & n)] += .75f; } } w.wipe(); }
}

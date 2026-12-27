package com.jainz.offroad;
/** the bytes for a PS5 controller, and what the hands feel in known situations */
public class FeelTest {
    static int bad; static void is(String n, boolean ok, String got) { if (!ok) bad++; System.out.println((ok ? "ok   " : "FAIL ") + n + (ok ? "" : ": " + got)); }
    static void eq(String n, String a, String b) { is(n, a.equals(b), a + " expected " + b); }
    /** the checksum as the Linux driver writes it out: seed 0xffffffff, header first, turned over at the end */
    static long slow(byte[] b, int n) { int c = -1; for (int i = -1; i < n; i++) { c ^= (i < 0 ? 0xA2 : b[i] & 255); for (int k = 0; k < 8; k++) c = (c >>> 1) ^ ((c & 1) != 0 ? 0xEDB88320 : 0); } return ~c & 0xffffffffL; }
    static Vehicle v(World w) { return new Vehicle(w, Spec.all()[0]); }
    static void roll(Vehicle v, float sp, float wheel) { v.place(500, 500, 0); v.v[2] = sp; for (int i = 0; i < 4; i++) { v.touch[i] = true; v.spin[i] = wheel / v.s.R; } v.outTorque = 0; v.rpm = 2000; }
    static Feel run(Vehicle v, float secs, float tar) { Feel f = new Feel(); f.stiff = 3; f.vibe = 3; for (int i = 0; i < secs * 60; i++) f.update(v, tar, 1 / 60f); return f; }
    static int sum(int[] a) { int s = 0; for (int x : a) s += x; return s; }
    static void row(String n, Vehicle v, Feel f, float kmh, float secs, float brake, float[] road, int k) {
        double g = 0, b = 0, h = 0, l = 0, r = 0; int hm = 0, lm = 0, tr = 0, mo = 0, pulse = 0, N = 0; Feel.Out old = f.out; float worst = 9;
        for (float t = 0; t < secs; t += 1 / 60f) {
            if (road != null) { float bd = 1e9f; for (int i = k; i < road.length / 3 && i < k + 40; i++) { float d = (float) Math.hypot(road[i * 3] - v.p[0], road[i * 3 + 1] - v.p[2]); if (d < bd) { bd = d; k = i; } } int q = Math.min(road.length / 3 - 1, k + 1 + (int) (Math.abs(v.speed()) * .15f)); float e = (float) Math.atan2(road[q * 3] - v.p[0], road[q * 3 + 1] - v.p[2]) - v.yaw(); v.steerIn = Math.max(-1, Math.min(1, 2 * (float) Math.atan2(Math.sin(e), Math.cos(e)))); }
            v.throttle = brake > 0 ? 0 : Math.max(0, Math.min(1, (kmh / 3.6f - v.speed()) * .4f + .25f)); v.brake = brake; if ((N & 15) == 0) v.w.centre(v.p[0], v.p[2], false); v.w.install(4); for (int i = 0; i < 4; i++) v.step(); f.update(v, World.b(v.w.tar, v.p[0], v.p[2]), 1 / 60f); Feel.Out o = f.out; N++;
            g += sum(o.gasZ); b += sum(o.brakeZ); h += o.heavy; l += o.light; r += f.rough; hm = Math.max(hm, o.heavy); lm = Math.max(lm, o.light); if (!o.triggers(old)) tr++; else if (!o.same(old)) mo++; old = o; if (o.brake == Feel.Out.PULSE) pulse++; }
        System.out.printf("%-30s %3.0f km/h  gas %4.1f  brake %4.1f of 8, beating %2.0f%%  heavy %3.0f (most %d)  light %3.0f (most %d)  springs %.2f  trigger changes %.1f and motor changes %.1f a second%n", n, v.speed() * 3.6, g / N / 10, b / N / 10, 100. * pulse / N, h / N, hm, l / N, lm, r / N, tr / secs, mo / secs);
    }
    /** the real car on real ground: how strong it all is and how many messages it makes */
    static void drive(int car) throws Exception {
        World w = new World(); w.load(new java.io.FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new java.io.DataInputStream(new java.io.FileInputStream("assets/rocks.bin")))); String[] nm = {"sealed road", "gravel road", "trail", "highway", "side track"};
        boolean[] had = new boolean[9]; for (int i = 0; i < w.roads.length; i++) { int kd = w.roadKind[i]; float[] p = w.roads[i]; if (had[kd] || p.length < 180) continue; had[kd] = true; int k = 20; w.centre(p[k * 3], p[k * 3 + 1], true); Vehicle v = new Vehicle(w, Spec.all()[car]); v.place(p[k * 3], p[k * 3 + 1], (float) Math.atan2(p[k * 3 + 3] - p[k * 3], p[k * 3 + 4] - p[k * 3 + 1])); Feel f = new Feel(); f.stiff = f.vibe = 3; row(nm[kd] + ", setting off", v, f, kd == 0 ? 60 : kd == 1 ? 40 : 22, 5, 0, p, k); row(nm[kd] + ", rolling", v, f, kd == 0 ? 60 : kd == 1 ? 40 : 22, 8, 0, p, k); row(nm[kd] + ", hard brake", v, f, 0, 1.2f, 1, p, k); row(nm[kd] + ", standing", v, f, 0, 3, .3f, p, k); }
        float[][] at = {{2150, 6100}, {6100, 6100}, {5500, 2300}, {2700, 1900}}; String[] an = {"marsh", "dunes", "snow", "mountain"}; for (int i = 0; i < 4; i++) { w.centre(at[i][0], at[i][1], true); Vehicle v = new Vehicle(w, Spec.all()[car]); v.place(at[i][0], at[i][1], 1); Feel f = new Feel(); f.stiff = f.vibe = 3; row(an[i] + ", full throttle", v, f, 90, 8, 0, null, 0); }
    }
    public static void main(String[] a) throws Exception {
        if (a.length > 0) { drive(Integer.parseInt(a[0])); System.exit(0); }
        java.util.zip.CRC32 c = new java.util.zip.CRC32(); c.update("123456789".getBytes()); eq("standard check value of this checksum", Long.toHexString(c.getValue()), "cbf43926");
        String z24 = "000000000000000000000000000000000000000000000000";
        // both packed and signed by a separate program, tools of another language
        eq("both triggers off", PadReport.hex(PadReport.build(0, PadReport.off(), PadReport.off(), -1, -1, -1)), "3100100c00000000000000000005000000000000000000000500000000000000000000000000000000000000000000000000" + z24 + "e6958432");
        byte[] r = PadReport.build(15, PadReport.resist(new int[]{1, 2, 3, 4, 5, 6, 7, 8, 8, 8}), PadReport.shake(1, 8, 18), 128, 255, -1);
        eq("rising push, beating, both motors", PadReport.hex(r), "31f0100f00ff8000000000000021ff0388c6fa3f0000000026fe03f8ffff3f00001200000000000000000000000000000000000000000000000000000000000000000000000000000000a04aa15f");
        is("size 78", r.length == 78, "" + r.length); is("checksum as the driver writes it", PadReport.crc(r, 74) == slow(r, 74), "");
        eq("push from 5 on, strength 8", PadReport.hex(PadReport.resist(5, 8)), "21e0030080ff3f00000000"); eq("click 3 to 5, strength 8", PadReport.hex(PadReport.click(3, 5, 8)), "25280007" + "00000000000000"); eq("strength 0 is off", PadReport.hex(PadReport.resist(0, 0)), "0500000000000000000000");
        byte[] l = PadReport.build(1, null, null, -1, -1, 0x102030); is("light bar only", l[3] == 0 && l[4] == 4 && l[47] == 0x10 && l[48] == 0x20 && l[49] == 0x30, PadReport.hex(l));

        World w = new World(); Vehicle v = v(w); roll(v, 0, 0); Feel f = run(v, 1, 1); int stand = sum(f.out.brakeZ), idle = f.out.heavy; is("standing: light push, hardly any shaking", stand > 0 && idle < 60, stand + " " + idle);
        roll(v, 20, 20); v.brake = 1; for (int i = 0; i < 4; i++) v.tyreF[i] = -v.s.mass * 2; f = run(v, 1, 1); int hard = sum(f.out.brakeZ); is("braking hard at speed is firmer", hard > stand * 1.4, hard + " after " + stand); is("and rises on the way down", f.out.brakeZ[9] > f.out.brakeZ[0], ""); is("no beating while the wheels turn", !f.abs, "");
        roll(v, 12, 0); v.brake = 1; f = run(v, .5f, 0); is("locked wheels beat", f.out.brake == Feel.Out.PULSE && f.out.brakeAmp > 5 && f.out.brakeHz >= 9 && f.out.brakeHz <= 18, f.out.brake + " " + f.out.brakeAmp + " " + f.out.brakeHz);
        roll(v, 8, 8); v.brake = 0; v.throttle = v.thrEff = .6f; for (int i = 0; i < 4; i++) v.tyreF[i] = 0; f = run(v, 1, 1); int flat = sum(f.out.gasZ);
        v.m[7] = .35f; f = run(v, 1, 1); int hill = sum(f.out.gasZ); is("uphill is heavier", hill > flat, hill + " after " + flat); v.m[7] = 0;
        for (int i = 0; i < 4; i++) { v.wheelMud[i] = 1; v.sink[i] = .15f; } f = run(v, 1, 0); int mud = sum(f.out.gasZ); is("deep mud is heavier", mud > flat, mud + " after " + flat);
        for (int i = 0; i < 4; i++) v.spin[i] = 14 / v.s.R; v.v[2] = 1; f = run(v, 1, 0); int slip = sum(f.out.gasZ); is("spinning wheels go light", slip < mud * .6, slip + " after " + mud); is("and dig in the heavy motor", f.out.heavy > 60, "" + f.out.heavy);
        roll(v, 12, 12); v.throttle = v.thrEff = 0; for (int i = 0; i < 4; i++) v.wheelMud[i] = v.sink[i] = 0; f = run(v, 1, 1); int road = f.out.light; f = run(v, 1, 0); is("gravel is felt more than tarmac", f.out.light > road, f.out.light + " after " + road);
        v.hit = 8; f.update(v, 0, 1 / 60f); f.update(v, 0, 1 / 60f); is("a hard blow turns both motors up", f.out.heavy > 180 && f.out.light > 120, f.out.heavy + " " + f.out.light); v.hit = 0; for (int i = 0; i < 60; i++) f.update(v, 0, 1 / 60f); is("and is over in a second", f.out.heavy < 70, "" + f.out.heavy);
        roll(v, -3, -3); v.brake = 0; v.throttle = v.thrEff = .6f; v.gearMode = -1; v.m[7] = -.35f; f = run(v, 1, 1); int up = sum(f.out.brakeZ), other = sum(f.out.gasZ); is("backwards uphill: the brake trigger pushes back like an accelerator", up > hill * .8 && f.out.brakeZ[0] > f.out.gasZ[0], up + " and " + other + ", forwards " + hill); roll(v, -8, 0); v.brake = 1; f = run(v, .5f, 1); is("and the beating of locked wheels is in the other one", f.out.gas == Feel.Out.PULSE && f.out.brake == Feel.Out.RESIST, f.out.gas + " " + f.out.brake); v.handbrake = true; f = run(v, .5f, 1); is("held by the parking brake it is a brake again", f.out.brake == Feel.Out.PULSE, "" + f.out.brake); v.handbrake = false; v.gearMode = 1; v.m[7] = 0;
        Feel q = new Feel(); q.stiff = 0; q.vibe = 0; v.hit = 8; q.update(v, 0, .02f); is("both off is nothing", q.out.still(), ""); f.rest(); is("menus are still", f.out == Feel.NOTHING, "");
        for (int i = 0; i < Feel.TESTS.length; i++) is("test " + Feel.TESTS[i], !Feel.test(i, .1f).still() && Feel.test(i, 7).still(), "");
        System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED"); System.exit(bad == 0 ? 0 : 1);
    }
}

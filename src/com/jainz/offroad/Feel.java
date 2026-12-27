package com.jainz.offroad;

/** What the hands feel: how hard the brake and accelerator triggers push back and how strongly the controller shakes, worked out from the car each frame.
 *  Knows nothing of Android or controllers. The game calls update(), the phone's side takes out. */
public final class Feel {
    public static final String[] STIFF = {"Off", "Light", "Medium", "Strong"}, VIBE = {"Off", "Light", "Medium", "Strong", "Boosted"};
    private static final float[] STIFFK = {0, .5f, .75f, 1}, VIBEK = {0, .4f, .7f, 1, 1};
    public int stiff = 0, vibe = 2;                                  // the player's settings

    /** One moment of feel. A new one is made only when something changed, so another thread can hold it. */
    public static final class Out {
        public static final int NONE = 0, RESIST = 1, PULSE = 2, CLICK = 3;
        public int gas, brake;                                       // RESIST and so on
        public int[] gasZ = new int[10], brakeZ = new int[10];       // strength 0..8 at each tenth of the way down
        public int gasHz, brakeHz, gasAmp, brakeAmp;                 // PULSE: beats a second and strength 1..8, CLICK: strength
        public int heavy, light;                                     // motors 0..255
        boolean same(Out o) { return triggers(o) && heavy == o.heavy && light == o.light; }
        public boolean triggers(Out o) { return gas == o.gas && brake == o.brake && gasHz == o.gasHz && brakeHz == o.brakeHz && gasAmp == o.gasAmp && brakeAmp == o.brakeAmp && java.util.Arrays.equals(gasZ, o.gasZ) && java.util.Arrays.equals(brakeZ, o.brakeZ); }
        public boolean still() { return gas == NONE && brake == NONE && heavy == 0 && light == 0; }
    }
    public static final Out NOTHING = new Out();
    public volatile Out out = NOTHING;

    // ---- smooth values, 0..1 unless said
    public float gasPush, brakePush, heavy, light; public boolean abs, spinning, back; public float rough;
    private float gasS, brakeS, kick, knock, land, bottom, fall, air, absT, spinS, used, buzz, t; private int gasL, brakeL; private final float[] was = new float[4];

    private static float to(float a, float b, float k) { return a + (b - a) * Math.min(1, k); }
    private static float in(float a) { return a < 0 ? 0 : a > 1 ? 1 : a; }

    /** let go of everything: menus, pause, map */
    public void rest() { out = NOTHING; gasS = brakeS = kick = knock = land = bottom = fall = air = absT = spinS = used = buzz = heavy = light = rough = gasPush = brakePush = 0; gasL = brakeL = 0; abs = spinning = false; }

    /** v as it is after this frame's steps, tar 0..1 for sealed road under it, dt in seconds */
    public void update(Vehicle v, float tar, float dt) {
        if (dt <= 0) return; t += dt; Spec s = v.s; float sp = v.speed(), as = Math.abs(sp); int n = 0, locked = 0, turning = 0; float slip = 0, soft = 0, hop = 0, deep = 0, low = 0; boolean four = v.drive != Vehicle.H2;
        for (int i = 0; i < 4; i++) {
            hop += Math.abs(v.vs[i]) / 4; float ws = v.spin[i] * s.R; if (!v.touch[i]) { was[i] = v.vs[i]; continue; } n++;
            if (as > 1.2f && Math.abs(ws) < as * .45f) locked++;
            if ((four || i > 1) && Math.abs(ws) > as + 1.2f) { turning++; slip += Math.abs(ws) - as; }
            float g = Math.max(v.wheelMud[i], Math.max(v.wheelSand[i] * .8f, v.wheelSnow[i] * .7f)); soft += in(g) * in(v.sink[i] / .16f + .15f) / 4; deep += v.sink[i] / 4;
            float jolt = Math.abs(v.vs[i] - was[i]); was[i] = v.vs[i]; if (jolt > .35f) kick = Math.max(kick, in((jolt - .35f) / 1.4f));               // a wheel meets a stone or an edge
            if (v.sus[i] > s.bump * .8f && v.vs[i] > -.05f) low = Math.max(low, in((v.sus[i] - s.bump * .8f) / (s.bump * .5f)));
        }
        float body = 0; for (int k = 0; k < 3; k++) body += v.v[k] * v.m[3 + k];
        if (n == 0) { air += dt; fall = Math.min(fall, body); } else { if (air > .12f) land = Math.max(land, in((-fall - .8f) / 4.5f)); air = 0; fall = 0; }
        knock = Math.max(knock, in((v.hit - .8f) / 7)); if (low > bottom) bottom = low; rough = to(rough, hop, dt * (hop > rough ? 14 : 5));
        float down = -dt; kick = Math.max(0, kick + down * 7); land = Math.max(0, land + down * 3.2f); knock = Math.max(0, knock + down * 3.5f); bottom = Math.max(0, bottom + down * 5);

        // ---- brake: firmer with speed and braking, soft while standing, beating when a wheel stops turning on the move
        boolean lock = v.brake > .2f && locked > 0 && n > 0; if (lock) absT = .16f; else absT -= dt; abs = absT > 0;
        float hold = 0; for (int i = 0; i < 4; i++) if (v.touch[i]) hold += Math.max(0, -Math.signum(sp) * v.tyreF[i]); hold = in(hold / (s.mass * 7f));
        float want = .48f + .22f * in(as / 16) + .45f * v.brake * Math.max(hold, in(as / 10) * .5f); if (n == 0) want = .4f; brakeS = to(brakeS, want, dt * 9);
        // ---- accelerator: what the engine has to push against
        float climb = in(v.m[7] * Math.signum(v.gearMode == 0 ? 1 : v.gearMode) / .42f), eng = v.engineOn ? v.thrEff * in(v.outTorque * Math.signum(v.outTorque) / (s.mass * 1.9f)) : 0, tow = v.trailer != null ? .16f : v.roped != null && v.ropeF > 300 ? .2f : 0;
        spinning = turning > 0 && v.throttle > .15f; spinS = to(spinS, spinning ? in(slip / Math.max(1, turning) / 5 + .35f) * turning / (four ? 4f : 2f) : 0, dt * (spinning ? 12 : 5));
        want = .46f + .40f * climb + .36f * soft + .34f * eng + tow; want = Math.min(1, want) * (1 - .70f * in(spinS * 1.4f)); if (!v.engineOn || n == 0) want = .14f; gasS = to(gasS, want, dt * (want < gasS ? 14 : 7));
        // the road knocks on both feet; ripples come from the real movement of the springs, much less on sealed road
        float road = kick * .30f + in(rough * .55f - .03f) * .16f * (float) Math.sin(t * (18 + as * 1.1f)) * in(as / 3) * (1 - .8f * tar);
        gasPush = in(gasS + road * (1 - .5f * spinS)); brakePush = in(brakeS + road);
        back = v.gearMode < 0 && !v.handbrake && v.winchCmd == 0; if (back) { float x = gasPush; gasPush = brakePush; brakePush = x; }      // the brake trigger drives backwards now and the other one brakes, see Pedals

        // ---- the two motors: the heavy one for engine, blows and digging, the light one for the surface
        float winch = v.winchOn && v.winchCmd > 0 ? in(v.ropeF / (s.winchN + 1)) : 0;
        float lug = v.engineOn ? .03f + .20f * v.thrEff * in(1.3f - v.rpm / (s.redline * .75f)) : 0, dig = spinS * (.16f + .34f * in(soft * 1.5f));
        float stones = in(rough * .5f - .02f), gravel = (1 - tar) * in(as / 14) * .13f, hiss = n > 0 ? tar * in(as / 30) * .04f : 0, slide = 0; for (int i = 0; i < 4; i++) if (v.touch[i]) slide += in((Math.abs(v.latSlip[i]) - .8f) / 6) / 4;
        float h = lug + dig + winch * (.16f + .12f * (float) Math.sin(t * 34)) + .30f * stones, l = gravel + hiss + .55f * stones + .30f * slide + .22f * v.scrape + .10f * spinS + (abs ? .12f : 0);
        // the same shaking for a long time tires the hands: what stays is slowly turned down to under half, changes stay
        used = to(used, Math.max(h, l), dt / 5); float ease = 1 - .55f * in(used * 2.2f); h *= ease; l *= ease;
        h = Math.max(h, Math.max(.95f * knock, Math.max(.9f * land, Math.max(.6f * bottom, .5f * kick)))); l = Math.max(l, Math.max(.75f * knock, Math.max(.5f * land, .45f * kick)));
        heavy = to(heavy, in(h), dt * (h > heavy ? 40 : 14)); light = to(light, in(l), dt * (l > light ? 40 : 16));

        Out o = new Out(); float k = STIFFK[stiff];
        if (k > 0) {
            gasL = level(gasPush * k, gasL); brakeL = level(brakePush * k, brakeL); o.gas = Out.RESIST; for (int z = 0; z < 10; z++) { float go = .62f + .42f * z / 9f, stop = .40f + .75f * (float) Math.pow(z / 9f, .8); o.gasZ[z] = push(gasL, back ? stop : go); o.brakeZ[z] = push(brakeL, back ? go : stop); }
            o.brake = Out.RESIST; if (abs) { int amp = Math.max(1, Math.round((3 + 5 * v.brake) * k)), hz = 9 + 3 * Math.round(in(as / 15) * 3); if (back) { o.gas = Out.PULSE; o.gasAmp = amp; o.gasHz = hz; java.util.Arrays.fill(o.gasZ, 0); } else { o.brake = Out.PULSE; o.brakeAmp = amp; o.brakeHz = hz; java.util.Arrays.fill(o.brakeZ, 0); } }
        }
        k = VIBEK[vibe]; o.heavy = motor(heavy * k); o.light = motor(light * k); give(o);
    }
    /** sixteen steps; it only moves when the value is well past the edge of a step, so it doesn't chatter */
    private static int level(float x, int old) { float a = x * 16; return Math.abs(a - old) > .75f ? Math.round(a) : old; }
    private static int push(int level, float shape) { return level <= 0 ? 0 : Math.max(1, Math.min(8, Math.round(level * .5f * shape))); }
    /** motors turn only from about a tenth up, so what is worth feeling starts there; sixteen steps */
    private static int motor(float x) { if (x < .035f) return 0; return Math.min(255, Math.round((.10f + .90f * x) * 16) * 16); }
    private void give(Out o) { Out p = out; if (!o.same(p)) out = o; }

    // ------------------------------------------------------------------ effects by hand, for the test page
    public static final String[] TESTS = {"Brake stiff", "Accelerator stiff", "Both, light to hard", "Brake pulse", "Both with a click", "Heavy motor", "Light motor", "Both motors, full"};
    /** effect number k after s seconds, nothing when it is over */
    public static Out test(int k, float s) {
        Out o = new Out(); if (k < 0 || s < 0 || s > (k == 2 ? 6 : 3)) return NOTHING;
        switch (k) {
            case 0: o.brake = Out.RESIST; java.util.Arrays.fill(o.brakeZ, 8); break;
            case 1: o.gas = Out.RESIST; java.util.Arrays.fill(o.gasZ, 8); break;
            case 2: { int a = Math.min(8, 1 + (int) (s / 6 * 8)); o.gas = o.brake = Out.RESIST; java.util.Arrays.fill(o.gasZ, a); java.util.Arrays.fill(o.brakeZ, a); break; }
            case 3: o.brake = Out.PULSE; o.brakeAmp = 8; o.brakeHz = 12; break;
            case 4: o.gas = o.brake = Out.CLICK; o.gasAmp = o.brakeAmp = 8; break;
            case 5: o.heavy = 255; break; case 6: o.light = 255; break; default: o.heavy = o.light = 255;
        }
        return o;
    }
    /** the eleven bytes for one trigger */
    public static byte[] bytes(int kind, int[] ten, int amp, int hz) { return kind == Out.RESIST ? PadReport.resist(ten) : kind == Out.PULSE ? PadReport.shake(0, amp, hz) : kind == Out.CLICK ? PadReport.click(3, 5, amp) : PadReport.off(); }
}

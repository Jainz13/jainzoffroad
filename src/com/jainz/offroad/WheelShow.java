package com.jainz.offroad;

/** Four wheels seen from above, beside the speed: which ones are driven, which hold and which let go. Only reads the vehicle, and makes no garbage while driving. */
final class WheelShow {
    static final int GRIP = 0, SLIP = 1, SPIN = 2, LOCK = 3, AIR = 4; static final String[] NAME = {"grips", "slips", "spins", "locked", "off the ground"}; private static final String[] DRIVE = {"2H", "4H", "4L"};
    static final float WIDE = 132, HIGH = 132; private static final float TW = 26, TH = 46, HALF = 44, AXLE = 33, HOLD = .07f, FADE = .15f, GAP = 12;
    private static final float[] REST = {.60f, .68f, .76f, 1};
    boolean on = true; /** what each wheel shows now: FL, FR, RL, RR */ final int[] state = new int[4]; /** how often a wheel has changed since the start, for the test */ int changes;
    private final int[] next = new int[4]; private final float[] wait = new float[4], turn = new float[4], along = new float[4], side = new float[4], press = new float[4], roll = new float[4], c = new float[4];
    private final float[][] part = new float[4][5]; private float front, lock, frontLock, angle, time; private Vehicle of;

    void update(Vehicle v, float dt) {
        boolean fresh = of != v; of = v; time += dt; if (time > 100) time -= 100; float k = fresh ? 1 : Math.min(1, dt / .05f), f = fresh ? 1 : Math.min(1, dt / FADE);
        front += step((v.drive != Vehicle.H2 ? 1 : 0) - front, f); lock += step((v.lockers ? 1 : 0) - lock, f); frontLock += step((v.lockers && v.drive != Vehicle.H2 ? 1 : 0) - frontLock, f); angle += (Math.max(-.40f, Math.min(.40f, -v.steer * .7f)) - angle) * k;
        for (int i = 0; i < 4; i++) {
            float still = v.s.mass * 9.81f * (i < 2 ? -v.s.zRear() : v.s.zFront) / v.s.wheelbase / 2;       // what it carries at rest on the flat
            float t = v.spin[i] * v.s.R, q = fresh || Math.abs(t) > .3f || Math.abs(v.slip[i]) + Math.abs(v.latSlip[i]) > 1.5f ? k : Math.min(1, dt / .4f);      // a standing car that rocks on its tyres does not slide
            turn[i] += (t - turn[i]) * k; along[i] = near(along[i], v.slip[i], k, q); side[i] = near(side[i], v.latSlip[i], k, q); press[i] += (Math.min(2, v.load[i] / still) - press[i]) * k;
            int s = judge(state[i], turn[i], along[i], Math.abs(side[i]), press[i]);
            if (fresh) state[i] = next[i] = s; else if (s == state[i]) { next[i] = s; wait[i] = 0; } else { if (s != next[i]) { next[i] = s; wait[i] = 0; } if ((wait[i] += dt) >= HOLD) { state[i] = s; wait[i] = 0; changes++; } }
            for (int j = 0; j < 5; j++) part[i][j] += step((state[i] == j ? 1 : 0) - part[i][j], f);
            float go = state[i] == SPIN ? 85 : state[i] == SLIP ? 26 : 0; roll[i] += (along[i] < 0 ? -go : go) * dt; roll[i] -= GAP * (float) Math.floor(roll[i] / GAP);
        }
    }
    /** follows at once when it calms down, by q when it grows */
    private static float near(float a, float to, float k, float q) { return a + (to - a) * (Math.abs(to) < Math.abs(a) ? k : q); }
    private static float step(float d, float most) { return Math.max(-most, Math.min(most, d)); }
    /** w: speed of the tread, slip: how much faster than the ground it runs, side: speed sideways, all m/s; n: load against rest. A state is left later than it is entered, so nothing flickers */
    private static int judge(int was, float w, float slip, float side, float n) {
        if (n < (was == AIR ? .09f : .03f)) return AIR;
        float ground = Math.abs(w - slip), tread = Math.abs(w), s = Math.abs(slip);
        if (was == LOCK ? ground > .4f && tread < .30f * ground : ground > .9f && tread < .12f * ground) return LOCK;
        if (tread > ground && s > (was == SPIN ? .8f + .06f * ground : 1.4f + .10f * ground)) return SPIN;
        if (was != GRIP && was != AIR ? s > .28f + .04f * ground || side > .28f + .06f * ground : s > .50f + .06f * ground || side > .50f + .10f * ground) return SLIP;
        return GRIP;
    }

    // ------------------------------------------------------------------ the picture
    private Ui ui; private float ox, oy, co, si;
    void draw(Ui ui, float x, float y) {
        if (!on || of == null) return; this.ui = ui; float[] I = OffroadGame.INK, B = OffroadGame.ICE, W = OffroadGame.WHITE; ui.panel(x, y, WIDE, HIGH, 22, I, .55f); float m = x + WIDE / 2, c0 = y + HIGH / 2, a = c0 - AXLE, b = c0 + AXLE;
        // axles and shafts: thick and bright where the engine drives, thin and faint where not
        rod(m - HALF, a, m + HALF, a, front); rod(m, a, m, c0, front); rod(m - HALF, b, m + HALF, b, 1); rod(m, c0, m, b, 1);
        diff(m, a, front, frontLock); diff(m, b, 1, lock);
        // the box in the middle: filled when it ties front and rear together
        ui.panel(m - 21, c0 - 13, 42, 26, 8, B, .45f + .55f * front); if (front < .99f) ui.panel(m - 19, c0 - 11, 38, 22, 6, I, 1 - front); ui.text(DRIVE[of.drive], m, c0 - 13, 23, 0, front > .5f ? I : W, 1);
        for (int i = 0; i < 4; i++) tyre(i, m + ((i & 1) == 0 ? -HALF : HALF), i < 2 ? a : b, i < 2 ? angle : 0, i < 2 ? front : 1);
    }
    private void rod(float x0, float y0, float x1, float y1, float on) { ui.line(x0, y0, x1, y1, 2.5f + 2.5f * on, OffroadGame.ICE, .30f + .70f * on); }
    /** the gears between two wheels; a padlock once they are tied together */
    private void diff(float x, float y, float on, float shut) { float r = 7 + 6 * shut; ui.icon("dot", x - r, y - r, 2 * r, 2 * r, OffroadGame.ICE, .45f + .55f * on); if (shut > .02f) { ui.icon("ring", x - 5.5f, y - 9, 11, 13, OffroadGame.INK, shut); ui.rect(x - 6, y - 1.5f, 12, 8.5f, OffroadGame.INK, shut); } }

    private void tyre(int i, float x, float y, float ang, float driven) {
        ox = x; oy = y; co = (float) Math.cos(ang); si = (float) Math.sin(ang); float[] p = part[i], G = OffroadGame.GREEN, A = OffroadGame.AMBER, R = OffroadGame.RED, I = OffroadGame.INK; float air = p[AIR], some = 1 - air, h = TH / 2;
        shape(TW + 4, TH + 4, I, .8f * some);
        if (some > .01f) {
            float sum = Math.max(.01f, p[GRIP] + p[SLIP] + p[SPIN] + p[LOCK]), bad = p[SPIN] + p[LOCK], beat = 1 - .22f * p[SPIN] * (.5f + .5f * (float) Math.sin(time * 15.708f));      // two and a half slow beats a second
            for (int k = 0; k < 3; k++) c[k] = ((G[k] * driven + REST[k] * (1 - driven)) * p[GRIP] + A[k] * p[SLIP] + R[k] * bad) / sum * beat; c[3] = 1;
            shape(TW, TH, c, (.50f + .25f * bad) * some); float full = Math.min(1, Math.max(.12f, press[i] * .8f)), top = h - TH * full; part(TW, top, h, c, some);      // the brighter part is as high as the load
        }
        // tread that runs, only while it lets go: dark and slow when it slips, white and fast when it spins
        float run = Math.max(p[SLIP], p[SPIN]) * some; if (run > .02f) for (float q = -h - GAP + roll[i]; q < h + GAP; q += GAP) { float yy = q; float[] z = p[SPIN] > .5f ? OffroadGame.WHITE : I; float in = Math.min(1, Math.max(0, (h - 3 - Math.abs(yy)) / 5)); if (in > 0) { stroke(-TW / 2 + 3, yy + 4, 0, yy - 3, 4, z, run * in * .9f); stroke(TW / 2 - 3, yy + 4, 0, yy - 3, 4, z, run * in * .9f); } }
        if (p[LOCK] > .02f) { stroke(-TW / 2 - 5, 0, TW / 2 + 5, 0, 13, I, p[LOCK]); stroke(-TW / 2 - 3, 0, TW / 2 + 3, 0, 8, OffroadGame.WHITE, p[LOCK]); }
        if (air > .02f) { float w = TW / 2 - 1, z = h - 1, d = 5; for (int s = -1; s < 2; s += 2) { stroke(s * w, -z + d, s * w, z - d, 2.6f, OffroadGame.WHITE, air); stroke(-w + d, s * z, w - d, s * z, 2.6f, OffroadGame.WHITE, air); stroke(-w, s * (z - d), -w + d, s * z, 2.6f, OffroadGame.WHITE, air); stroke(w, s * (z - d), w - d, s * z, 2.6f, OffroadGame.WHITE, air); } }
    }
    private float px(float x, float y) { return ox + x * co - y * si; } private float py(float x, float y) { return oy + x * si + y * co; }
    private void stroke(float x0, float y0, float x1, float y1, float w, float[] k, float a) { ui.line(px(x0, y0), py(x0, y0), px(x1, y1), py(x1, y1), w, k, a); }
    private void shape(float w, float h, float[] k, float a) { if (a > .01f) part(w, -h / 2, h / 2, k, a, h / 2); }
    private void part(float w, float y0, float y1, float[] k, float a) { part(w, y0, y1, k, a, TH / 2); }
    /** the piece of a tyre with cut corners between two heights */
    private void part(float w, float y0, float y1, float[] k, float a, float h) {
        float d = 5, a0 = -h + d, a1 = h - d, u = Math.max(y0, a0), l = Math.min(y1, a1), n; w /= 2;
        if (y0 < a0) { n = w - (a0 - y0); slab(n, y0, w, a0, k, a); } if (l > u) slab(w, u, w, l, k, a); if (y1 > a1) { float s = Math.max(y0, a1); slab(w - (s - a1), s, w - (y1 - a1), y1, k, a); }
    }
    private void slab(float w0, float y0, float w1, float y1, float[] k, float a) { float ax = px(-w0, y0), ay = py(-w0, y0), bx = px(w0, y0), by = py(w0, y0), cx = px(w1, y1), cy = py(w1, y1), dx = px(-w1, y1), dy = py(-w1, y1); ui.flat(ax, ay, bx, by, cx, cy, k, a); ui.flat(ax, ay, cx, cy, dx, dy, k, a); }
}

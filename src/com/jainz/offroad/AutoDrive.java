package com.jainz.offroad;
/** Holds a speed (cruise) or drives to the target along the roads (auto). Pure Java, asked once per frame, writes gas, brake and steering of the vehicle. */
public final class AutoDrive {
    public boolean cruise, auto; public float set; public String say; public float sayT;
    /** a way of its own, for a waypoint; null or switched off means the way of the job */
    public Route to;
    private final World w; private Vehicle v; private boolean parking, blocked; private int gear, keepDrive, backs; private boolean keepLock; private float sum, thr, brk, turn, st0, slow, stuck, backing, backSteer, scan, limit, tight, waitT, tx, tz, endX, endZ, endGap, lx, lz, mx, mz, moveT, calm; private float[] P, S, V, LT, GR; private int at; private float s0, side, farE; private boolean towed, open; private int cross; private final float[] G = new float[3], R = new float[4]; private static final float[] AH = {8, 15, 23, 32, 42, 54, 68, 84}; private static final float STEP = 2;
    public AutoDrive(World w) { this.w = w; } World w() { return w; }
    /** where to go: the waypoint if there is one, otherwise the job */
    public Route way(Jobs j) { return to != null && to.on ? to : j.route; }
    String state() { return P == null ? "" : String.format("s %.0f side %.1f far %.2f lim %.1f grade %.2f lat %.1f", s0, side, farE, limit * 3.6f, grade(s0), LT[at]); }
    public boolean on() { return cruise || auto; }
    private void tell(String s, float t) { say = s; sayT = t; }
    private void begin(Vehicle n) { v = n; gear = 1; sum = brk = 0; turn = n.steerIn; thr = n.throttle; slow = stuck = backing = scan = waitT = moveT = calm = 0; backs = 0; limit = runT = lockT = 0; backAt = -99; parking = blocked = false; lx = mx = n.p[0]; lz = mz = n.p[2]; keepDrive = n.drive; keepLock = n.lockers; }
    /** let go without a word, for a new car, a tow to the garage and so on */
    public void off() { if (auto && v != null) { v.drive = keepDrive; v.lockers = keepLock; if (v.gearMode < 0 && backing > 0) v.gearMode = 1; } cruise = auto = parking = false; }
    public void tapCruise(Vehicle n, boolean hand) {
        if (cruise) { off(); tell("Cruise off", 1.5f); return; } off(); if (hand) { tell("Let the parking brake off first", 2); return; } if (n.gearMode != 1) { tell("Cruise needs D", 2); return; } if (n.winchOn && n.roped == null) { tell("Let the winch go first", 2); return; } if (!n.engineOn) { tell("The engine isn't running", 2); return; }
        begin(n); cruise = true; set = Math.max(10, n.speed() * 3.6f); tell("Holding " + Math.round(set) + " km/h", 2);
    }
    public void tapAuto(Vehicle n, Jobs j, boolean hand, float steer) {
        if (auto) { off(); tell("You have control", 1.8f); return; } off(); Route r = way(j); if (n.m[4] < .5f) { tell("The car lies on its side", 2); return; } if (!r.on) { tell("Pick a job or set a waypoint first", 3); return; } if (hand) { tell("Let the parking brake off first", 2); return; } if (n.winchOn && n.roped == null) { tell("Let the winch go first", 2); return; } if (!n.engineOn) { tell("The engine isn't running", 2); return; } if (Math.abs(n.speed()) > 2.5f && n.gearMode != 1) { tell("Slow down first", 2); return; }
        begin(n); aim(r); if (near(r) && !(endGap > 22 && endGap < 60)) { tell("You are there already", 2); return; } if (Math.hypot(P[0] - n.p[0], P[1] - n.p[2]) > 90) { tell("No road within reach. Drive to one first", 4); return; }
        n.gearMode = 1; auto = true; st0 = steer; tell("Driving to the target. Steer or use a pedal to take over", 3);
    }
    /** the last bit of road before the target, and how far off the road the target lies */
    private void aim(Route r) { tx = r.tx; tz = r.tz; float[] a = r.path(v.p[0], v.p[2]); int k = a.length - 4; endX = a[k]; endZ = a[k + 1]; endGap = (float) Math.hypot(tx - endX, tz - endZ); cross = 0; towed = v.trailer != null; line(a, endGap > 22 ? k / 2 + 1 : k / 2 + 2); }
    /** turns the road points into a smooth line that takes bends wide within the width of the road, with the speed each spot allows */
    private void line(float[] a, int n) {
        float len = 0; for (int i = 1; i < n; i++) len += (float) Math.hypot(a[i * 2] - a[i * 2 - 2], a[i * 2 + 1] - a[i * 2 - 1]); int m = Math.max(2, (int) (len / STEP) + 1); float d = len / (m - 1); float[] q = new float[m * 2]; int j = 0; float pos = 0, seg = 0;
        for (int i = 0; i < m; i++) { float w = i * d; while (j < n - 2 && (seg = (float) Math.hypot(a[j * 2 + 2] - a[j * 2], a[j * 2 + 3] - a[j * 2 + 1])) + pos < w) { pos += seg; j++; } if (n > 1) seg = (float) Math.hypot(a[j * 2 + 2] - a[j * 2], a[j * 2 + 3] - a[j * 2 + 1]); float t = seg < .01f || n < 2 ? 0 : Math.min(1, (w - pos) / seg); int e = n < 2 ? j : j + 1; q[i * 2] = a[j * 2] + (a[e * 2] - a[j * 2]) * t; q[i * 2 + 1] = a[j * 2 + 1] + (a[e * 2 + 1] - a[j * 2 + 1]) * t; }
        // the room in tight bends, worked out the way World widens them
        float[] t0 = new float[n], wd = new float[m]; for (int i = 2; i < n - 2; i++) t0[i] = 2.6f * ease((Math.abs(ang((float) Math.atan2(a[i * 2] - a[i * 2 - 4], a[i * 2 + 1] - a[i * 2 - 3]) - (float) Math.atan2(a[i * 2 + 4] - a[i * 2], a[i * 2 + 5] - a[i * 2 + 1]))) - .45f) / .9f); j = 0; pos = 0;
        for (int i = 0; i < m; i++) { float w = i * d; while (j < n - 2 && (seg = (float) Math.hypot(a[j * 2 + 2] - a[j * 2], a[j * 2 + 3] - a[j * 2 + 1])) + pos < w) { pos += seg; j++; } for (int k = -2; k <= 2; k++) if (j + k >= 0 && j + k < n) wd[i] = Math.max(wd[i], t0[j + k] * (1 - Math.max(0, Math.abs(k) - 1) * .33f)); }
        LT = new float[m]; GR = new float[m]; V = new float[m]; S = new float[m]; float[] y = new float[m], lane = new float[m]; float half = v.s.width / 2;
        for (int i = 0; i < m; i++) { R[0] = 99; R[2] = 2; w.road(q[i * 2], q[i * 2 + 1], R); int kd = (int) R[2]; y[i] = R[0] < 6 ? R[1] : i > 0 ? y[i - 1] : 0; LT[i] = R[0] > 6 ? 1.5f : kd == 3 ? .7f : Math.max(.35f, World.HW[kd] - half - .45f + (kd > 0 ? wd[i] * .7f : 0)); lane[i] = R[0] > 6 || i < 5 || i > m - 14 ? 0 : kd == 3 ? 5.8f : kd == 0 ? 1.45f : 0; if (lane[i] > 0 && kd == 0) LT[i] = Math.max(.35f, LT[i] - 1.1f); }
        shift(q, lane, m, d);
        // the bank on the inside of a climbing bend is steep: there the line runs on the outer half
        P = q.clone(); for (int i = 4; i < m - 4; i++) { if (wd[i] < .1f) continue; float up = 0; for (int k = i - 3; k <= i + 3; k++) { int b = Math.max(0, k - 2), e = Math.min(m - 1, k + 2); up = Math.max(up, Math.abs(y[e] - y[b]) / Math.max(1, (e - b) * d)); } float x = (P[i * 2 - 8] + P[i * 2 + 8]) / 2 - P[i * 2], z = (P[i * 2 - 7] + P[i * 2 + 9]) / 2 - P[i * 2 + 1], l = (float) Math.hypot(x, z), o = SH * Math.min(1, wd[i] / 2.2f) * Math.min(1, l / 1.5f) * ease((up - .1f) / .12f); if (l < .3f) continue; q[i * 2] -= x / l * o; q[i * 2 + 1] -= z / l * o; LT[i] = Math.max(.35f, LT[i] - o); }
        P = q.clone(); for (int g = 0; g < 90; g++) for (int i = 2; i < m - 2; i++) { float bx = q[i * 2], bz = q[i * 2 + 1], x = (4 * (P[i * 2 - 2] + P[i * 2 + 2]) - P[i * 2 - 4] - P[i * 2 + 4]) / 6 - bx, z = (4 * (P[i * 2 - 1] + P[i * 2 + 3]) - P[i * 2 - 3] - P[i * 2 + 5]) / 6 - bz, l = (float) Math.sqrt(x * x + z * z); if (l > LT[i]) { x *= LT[i] / l; z *= LT[i] / l; } P[i * 2] = bx + x; P[i * 2 + 1] = bz + z; }
        for (int i = 1; i < m; i++) S[i] = S[i - 1] + (float) Math.hypot(P[i * 2] - P[i * 2 - 2], P[i * 2 + 1] - P[i * 2 - 1]); for (int i = 0; i < m; i++) { int b = Math.max(0, i - 4), e = Math.min(m - 1, i + 4); GR[i] = S[e] - S[b] < 1 ? 0 : (y[e] - y[b]) / (S[e] - S[b]); }
        float al = towed ? 1.5f : 2.4f, br = towed ? 1.1f : 1.6f; for (int i = m - 1; i >= 0; i--) { int b = Math.max(0, i - 2), e = Math.min(m - 1, i + 2); float t = b == i || e == i ? 0 : Math.abs(ang((float) Math.atan2(P[i * 2] - P[b * 2], P[i * 2 + 1] - P[b * 2 + 1]) - (float) Math.atan2(P[e * 2] - P[i * 2], P[e * 2 + 1] - P[i * 2 + 1]))), c = t / Math.max(1, (S[e] - S[b]) / 2), g = al * (World.b(w.snow, P[i * 2], P[i * 2 + 1]) > .12f ? .7f : 1); V[i] = Math.max(2.4f, (float) Math.sqrt(g / Math.max(1e-3f, c))); if (i < m - 1) V[i] = Math.min(V[i], (float) Math.sqrt(V[i + 1] * V[i + 1] + 2 * br * (S[i + 1] - S[i]))); }
        // steep climbs need some way on
        for (int i = 0; i < m; i++) { float up = 0; for (int k = i; k < Math.min(m, i + 7); k++) up = Math.max(up, GR[k]); if (up > .24f) V[i] = Math.max(V[i], V0); }
        at = 0; s0 = 0; side = 0; backAt = -99; runT = 0;
    }
    /** keeps to the right: moves the line over to its lane, gently at both ends and where the kind of road changes */
    private static void shift(float[] q, float[] lane, int m, float d) { float up = Math.min(1, .14f * d); for (int i = 1; i < m; i++) lane[i] = Math.min(lane[i], lane[i - 1] + up); for (int i = m - 2; i >= 0; i--) lane[i] = Math.min(lane[i], lane[i + 1] + up); float[] c = q.clone(); for (int i = 0; i < m; i++) { if (lane[i] <= 0) continue; int a = Math.max(0, i - 2), b = Math.min(m - 1, i + 2); float ux = c[b * 2] - c[a * 2], uz = c[b * 2 + 1] - c[a * 2 + 1], l = Math.max(.01f, (float) Math.hypot(ux, uz)); q[i * 2] -= uz / l * lane[i]; q[i * 2 + 1] += ux / l * lane[i]; } }
    /** km/h for a kind of road: alone, with a trailer, with a car on the rope */
    private static final float[][] PACE = {{66, 46, 30}, {42, 28, 28}, {27, 20, 20}, {96, 62, 40}, {20, 16, 16}};
    private static float ease(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    /** keeps the place on the way, only ever moving on along it; plans again after getting far off it */
    private void follow(Route r) {
        if (r.tx != tx || r.tz != tz || towed != (v.trailer != null)) aim(r); int e = S.length - 1; float x = v.p[0], z = v.p[2], bd = 1e9f; int b = at;
        for (int i = Math.max(0, at - 3); i < Math.min(e, at + 6); i++) { float ux = P[i * 2 + 2] - P[i * 2], uz = P[i * 2 + 3] - P[i * 2 + 1], l = Math.max(.01f, (float) Math.sqrt(ux * ux + uz * uz)), t = Math.max(0, Math.min(l, ((x - P[i * 2]) * ux + (z - P[i * 2 + 1]) * uz) / l)), dx = x - P[i * 2] - ux * t / l, dz = z - P[i * 2 + 1] - uz * t / l, d = dx * dx + dz * dz; if (d < bd - .01f) { bd = d; b = i; s0 = S[i] + t; side = (float) Math.sqrt(d) * (dx * uz - dz * ux > 0 ? 1 : -1); } }
        at = b; if (bd > (at < 8 ? 95 * 95 : 6 * 6) && cross < 1) { R[0] = 99; if (w.road(x, z, R) && R[0] < World.HW[(int) R[2]] + .3f || bd > 900) aim(r); }
        if (cross == 0 && endGap > 22 && endGap < 60 && S[e] - s0 < 26) { cross = clear() ? 1 : 2; if (cross == 1) { int n = 0, i = at; float[] a = new float[(e - at + 1) * 2 + 2]; for (; i <= e; i++) { a[n++] = P[i * 2]; a[n++] = P[i * 2 + 1]; } a[n++] = tx; a[n++] = tz; line(a, n / 2); } }
    }
    /** the ground from the end of the road to the target: gentle, dry, and no tree, rock or wall on it */
    private boolean clear() {
        float ux = (tx - endX) / endGap, uz = (tz - endZ) / endGap, half = v.s.width / 2 + .7f, y0 = w.ground(endX, endZ); for (float s = 2; s <= endGap - 10; s += 2) for (int k = -1; k <= 1; k++) { float x = endX + ux * s + uz * half * k, z = endZ + uz * s - ux * half * k, y = w.ground(x, z); if (k == 0) { if (Math.abs(y - y0) > .5f) return false; y0 = y; } else if (Math.abs(y - y0) > .55f) return false; if (w.waterDepth(x, z) > .15f) return false; for (int r : w.rocksNear(x, z)) if (w.rockAt(r, x, z) > y + .25f) return false; }
        for (float[] o : w.solids) if (beside(o[0], o[1], ux, uz) < half + o[2]) return false; for (int gz = (int) (Math.min(endZ, tz) / 8) - 1; gz <= Math.max(endZ, tz) / 8 + 1; gz++) for (int gx = (int) (Math.min(endX, tx) / 8) - 1; gx <= Math.max(endX, tx) / 8 + 1; gx++) for (int t : w.treesIn(gx, gz)) { float q = World.treeRadius(w.trees, t); if (q > 0 && beside(w.trees[t], w.trees[t + 1], ux, uz) < half + q) return false; } return true;
    }
    private float beside(float x, float z, float ux, float uz) { x -= endX; z -= endZ; float s = x * ux + z * uz; return s < 0 || s > endGap - 8 ? 99 : Math.abs(x * uz - z * ux); }
    /** a point of the way after driving this far along it */
    private void along(float ah) { int e = S.length - 1, i = at; float s = s0 + ah; while (i < e - 1 && S[i + 1] < s) i++; if (e < 1) { G[0] = P[0]; G[1] = P[1]; return; } float t = Math.max(0, Math.min(1, (s - S[i]) / Math.max(.01f, S[i + 1] - S[i]))); G[0] = P[i * 2] + (P[i * 2 + 2] - P[i * 2]) * t; G[1] = P[i * 2 + 1] + (P[i * 2 + 3] - P[i * 2 + 1]) * t; }
    private int index(float s) { int i = at, e = S.length - 1; while (i < e && S[i] < s) i++; return i; }
    private float grade(float s) { return GR[index(s)]; }
    private float left(Route r) { float d = (float) Math.hypot(tx - v.p[0], tz - v.p[2]); return endGap > 22 && cross != 1 ? Math.min(d, (float) Math.hypot(endX - v.p[0], endZ - v.p[2])) : d; }
    private float stopAt() { return endGap > 22 && cross != 1 ? 9 : v.roped != null ? 9 : 14.5f; }
    private boolean near(Route r) { return left(r) < stopAt(); }
    /** come to a halt here, the message has been given */
    void stop() { parking = true; }
    private void park(String s) { parking = true; tell(s, 4); }
    /** touch: a finger or key is on the steering; steer: what the steering input says, gas and brake: the pedals. True when it has set them */
    public boolean update(Vehicle n, Jobs j, boolean touch, float steer, float gas, float brake, boolean hand, float dt) {
        if (!on()) return false; if (n != v || Math.hypot(n.p[0] - lx, n.p[2] - lz) > 6 + Math.abs(n.speed()) * dt * 2) { off(); return false; } lx = n.p[0]; lz = n.p[2]; float sp = v.speed();
        if (cruise) {
            String why = brake > .05f || v.gearMode != 1 || hand || v.winchCmd != 0 || v.winchOn && v.roped == null ? "Cruise off" : !v.engineOn ? "Engine stopped. Cruise off" : v.m[4] < .5f ? "Cruise off" : null; stuck = sp < 1 && thr > .8f ? stuck + dt : 0; if (stuck > 5) why = "Stuck. Cruise off"; if (why != null) { off(); tell(why, 1.8f); return false; }
            if (gas > .05f) { set = Math.max(set, sp * 3.6f); hold(set / 3.6f, dt); thr = v.throttle = Math.max(gas, v.throttle); v.brake = brk = 0; return true; } hold(set / 3.6f, dt); return true;
        }
        if (touch || Math.abs(steer - st0) > .3f || gas > .05f || brake > .05f) { off(); tell("You have control", 1.8f); return false; } if (hand || v.gearMode != gear || v.winchCmd != 0 || v.winchOn && v.roped == null) { off(); tell("Auto drive off", 1.8f); return false; }
        if (!parking) { Route r = way(j); if (!v.engineOn) park("Engine stopped. Auto drive off"); else if (v.m[4] < .45f) park("On its side. Auto drive off"); else if (!r.on) park("No target any more. Auto drive off"); else { follow(r); if (near(r)) park(endGap > 22 && cross != 1 ? "End of the road. The target is " + Math.round(endGap / 10) * 10 + " m away" : "You are there"); else go(r, j, sp, dt); } }
        if (parking) { v.throttle = thr = 0; v.steerIn = turn; v.brake = brk = Math.min(.8f, Math.max(brk, .2f) + dt * 1.2f); if (Math.abs(sp) < .3f) { calm += dt; if (calm > .3f) off(); } }
        return true;
    }
    /** gas and brake for one speed in m/s: the sum learns what a hill or soft ground needs */
    private void hold(float want, float dt) {
        float e = want - v.speed(); if (Math.abs(e) < 3) sum = Math.max(-.6f, Math.min(1, sum + e * .22f * dt * (e * sum < 0 ? 2.5f : 1))); float u = .06f + want * .008f + e * .45f + sum; float t = Math.max(0, Math.min(1, u)); thr += Math.max(-3 * dt, Math.min(1.4f * dt, t - thr)); if (spin > TC) thr = Math.min(thr, Math.max(TF, 1 - (spin - TC) * .4f)); v.throttle = thr;
        float b = e < -.35f && u < 0 ? Math.min(.8f, -u * .7f) : 0; v.brake = brk += Math.max(-2 * dt, Math.min(2.5f * dt, b - brk)); if (brk > .02f) { thr = v.throttle = 0; }
    }
    private static float ang(float a) { return (float) Math.atan2(Math.sin(a), Math.cos(a)); }
    private void go(Route r, Jobs j, float sp, float dt) {
        // no way forward: low gears first, then back off a little, then give up. Low range and locks go in before a steep stretch, not on it
        slow = sp < .8f && !blocked ? slow + dt : Math.max(-3, slow - dt * .7f); int i0 = index(s0), i1 = index(s0 + 14); float up = v.m[7]; boolean bend = false; for (int i = i0; i <= i1; i++) { up = Math.max(up, Math.abs(GR[i])); bend |= V[i] < 4.2f; } boolean steep = up > .13f, spins = false; for (int i = 0; i < 4; i++) spins |= Math.abs(v.slip[i]) > 1.3f; if (steep && (sp < 4.5f || bend) && v.drive != Vehicle.L4) v.drive = Vehicle.L4; if (slow > 1.3f) v.drive = Vehicle.L4; if (slow > .7f || steep && spins) { v.lockers = true; lockT = 1.5f; } else if ((lockT -= dt) < 0 && v.lockers != keepLock) v.lockers = keepLock; if (slow < -2 && !steep && !bend && sp > 2 && v.drive == Vehicle.L4) v.drive = keepDrive;
        moveT += dt; if (blocked || Math.hypot(v.p[0] - mx, v.p[2] - mz) > 3) { mx = v.p[0]; mz = v.p[2]; moveT = 0; if (s0 > backAt + 12) backs = 0; } if (moveT > 5.2f) { park("Stuck. Over to you"); return; }
        // a run at a steep stretch: back down along the way to where it is flatter, then go with more speed
        if (runT > 0) { runT -= dt; float b = s0 - 5; int k = at; while (k > 0 && S[k] > b) k--; float er = ang((float) Math.atan2(P[k * 2] - v.p[0], P[k * 2 + 1] - v.p[2]) - v.yaw() - (float) Math.PI); v.gearMode = gear = -1; v.lockers = false; v.throttle = thr = sp < -1.9f ? 0 : .4f; v.brake = brk = sp < -2.3f ? .4f : 0; v.steerIn = turn += Math.max(-4 * dt, Math.min(4 * dt, Math.max(-1, Math.min(1, -2 * er)) - turn)); slow = 0; if (s0 <= runTo || k == 0 || Math.abs(side) > 3.5f && s0 < backAt - 4 || moveT > 3) runT = 0; if (runT <= 0) { v.gearMode = gear = 1; thr = 0; sum = .5f; moveT = 0; } return; }
        if (backing > 0) { backing -= dt; if (w.ground(v.p[0], v.p[2]) - w.ground(v.wx(0, 0, -5), v.wz(0, 0, -5)) > .9f) backing = Math.min(backing, 0); /* never backwards over an edge */ v.gearMode = gear = -1; v.throttle = thr = sp < -1.6f ? 0 : .5f; v.brake = brk = sp < -2 ? .4f : 0; v.steerIn = turn = backSteer; if (backing <= 0) { v.gearMode = gear = 1; slow = 0; thr = 0; sum = 0; } return; }
        float s1 = Math.max(0, sp), far = head(r, 12 + s1 * 2.2f); boolean tow = v.trailer != null; if (((slow > 3 || moveT > 3.2f) && backs < (grade(s0) > .2f || World.rutted((int) R[2]) ? 4 : 1) || Math.abs(far) > 1.4f && slow > 1.6f && backs < 5) && !tow && v.roped == null) { backs++; backAt = Math.max(backAt, s0); if (Math.abs(far) < 1.5f && grade(s0) > .2f && backs < 5) { int k = at; while (k > 0 && (GR[k] > .16f || s0 - S[k] < 7) && s0 - S[k] < 22) k--; runTo = S[k]; runT = 14; moveT = 0; tell("Taking a run at the climb", 2); return; } moveT = 0; backing = 2.6f; backSteer = Math.abs(far) > 1 ? -Math.signum(far) : -turn * .6f; return; }
        // too wide in a hairpin with the slope falling away ahead: stop there, back off with the other lock and turn in again
        if (!tow && v.roped == null && Math.abs(far) > .9f && R[0] < 90 && R[0] > World.HW[(int) R[2]] + 1.1f && w.ground(v.p[0], v.p[2]) - w.ground(v.wx(0, 0, 6), v.wz(0, 0, 6)) > 1.1f) { if (sp > .5f) { v.throttle = thr = 0; v.brake = brk = Math.min(.8f, brk + 3 * dt); v.steerIn = turn; slow = 0; return; } if (backs >= 5) { park("Too tight here. Over to you"); return; } backs++; backAt = Math.max(backAt, s0); moveT = 0; backing = 3; backSteer = -Math.signum(far); return; }
        // steer after a point close by, wide round a corner with a trailer
        float tightV = V[i0]; for (int i = i0; i <= index(s0 + 7); i++) tightV = Math.min(tightV, V[i]); farE = far; boolean hard = tightV < 4.6f; float e = head(r, hard ? 2.9f + s1 * .55f : 5 + s1 * .75f); if (tow && Math.abs(far) > .6f && Math.abs(far) < 2.4f) { float hy = (float) Math.atan2(G[0] - v.p[0], G[1] - v.p[2]), sd = -Math.signum(far) * 1.4f; e = ang((float) Math.atan2(G[0] + (float) Math.cos(hy) * sd - v.p[0], G[1] - (float) Math.sin(hy) * sd - v.p[2]) - v.yaw()); } if (Math.abs(e) > 1.6f && Math.abs(far) < Math.abs(e)) e = far; e += dodge; tight = Math.abs(e); float want = Math.max(-1, Math.min(1, e * 2)); v.steerIn = turn += Math.max(-5 * dt, Math.min(5 * dt, want - turn)); v.gearMode = gear = 1;
        spin = Math.max(0, Math.max(Math.min(v.slip[0], v.slip[1]), Math.min(v.slip[2], v.slip[3])));
        if ((scan -= dt) <= 0) { scan = .1f; look(r, j, s1); } float k = tight > .6f ? 9 : tight > .35f ? 14 : tight > .22f ? 25 : 99; hold(Math.min(limit, k / 3.6f), dt); if (limit < .3f) { v.throttle = thr = 0; v.brake = brk = Math.max(brk, .5f); }
        if (blocked && sp < .4f) { waitT += dt; if (waitT > 2) park("Something is in the way. Over to you"); } else waitT = 0;
    }
    /** beside the road trees, rocks and walls stand about: free metres in one direction, and the direction closest to the wanted one that is open */
    private float free(float yaw) {
        float s = (float) Math.sin(yaw), c = (float) Math.cos(yaw), f = 14, half = v.s.width / 2 + .3f; for (float[] o : w.solids) f = Math.min(f, gap(o[0], o[1], o[2], s, c, half)); int gx = (int) (v.p[0] / 8), gz = (int) (v.p[2] / 8);
        for (int z = gz - 2; z <= gz + 2; z++) for (int x = gx - 2; x <= gx + 2; x++) { for (int t : w.treesIn(x, z)) { float q = World.treeRadius(w.trees, t); if (q > 0) f = Math.min(f, gap(w.trees[t], w.trees[t + 1], q, s, c, half)); } } return f;
    }
    private float gap(float x, float z, float r, float s, float c, float half) { float dx = x - v.p[0], dz = z - v.p[2], a = dx * s + dz * c; return a < 0 || Math.abs(dx * c - dz * s) > half + r ? 14 : Math.max(0, a - r - v.s.length / 2); }
    private float open(float e) { float b = e, bs = -1e9f, y = v.yaw(); for (int i = 0; i < 13; i++) { float o = (i + 1) / 2 * .2f * ((i & 1) == 0 ? 1 : -1), h = e + o; if (Math.abs(h) > 1.7f && i > 0) continue; float q = Math.min(free(y + h), 14) - Math.abs(o) * 5; if (q > bs) { bs = q; b = h; } } return b - e; }
    private float dodge, lockT, spin, backAt, runTo, runT;
    /** metres to the outside in a climbing hairpin, slowest speed up a steep climb, least gas and slip before wheelspin is held back */
    private static final float SH = 1.9f, V0 = 4, TF = .45f, TC = 1.2f;
    private float head(Route r, float ah) { along(ah); return ang((float) Math.atan2(G[0] - v.p[0], G[1] - v.p[2]) - v.yaw()); }
    /** how fast this stretch can be driven: kind of road, bends ahead, vehicles in the way, the end */
    private void look(Route r, Jobs j, float sp) {
        boolean tow = v.trailer != null, rope = v.roped != null; R[0] = 99; R[2] = 2; w.road(v.p[0], v.p[2], R); int kd = (int) R[2]; float edge = Math.max(5, World.HW[kd] + 1), k = R[0] > edge ? 18 : PACE[kd][rope ? 2 : tow ? 1 : 0]; if (w.waterDepth(v.wx(0, 0, 5), v.wz(0, 0, 5)) > .12f) k = Math.min(k, 12); if (v.damage > .6f) k = Math.min(k, 30); dodge = 0; float room0 = w.solids.isEmpty() && R[0] < edge + 3 ? 14 : free(v.yaw()); boolean yard = !w.solids.isEmpty() && room0 < 13; if (R[0] > edge + 3 && !World.rutted(kd) || yard) { dodge = open(head(r, 9)); k = Math.min(k, 13); if (room0 < 13) k = Math.min(k, 3.6f * (float) Math.sqrt(1 + 3 * Math.max(0, room0 - 1.5f))); } float a = tow ? 1.3f : 1.9f, lim = k / 3.6f, x = v.p[0], z = v.p[2], done = 0, bar = 1e9f; blocked = false; float reach = 14 + sp * sp / (2 * a) + sp;
        lim = Math.min(lim, V[index(s0 + Math.max(1, sp * .35f))]); if (cross == 1) lim = Math.min(lim, 3.2f); float gr = grade(s0 + 4); if (gr < -.1f) lim = Math.min(lim, Math.max(2.4f, 7 + gr * 12)); if (gr > .1f && !World.paved(kd)) lim = Math.min(lim, 8);
        for (int i = 0; i < AH.length; i++) {
            along(AH[i]); float dx = G[0] - x, dz = G[1] - z, l = (float) Math.sqrt(dx * dx + dz * dz); if (l < 1.5f) continue; 
            for (Vehicle o : j.sim.all) { if (o == v || o == v.trailer || o == v.roped) continue; float ox = o.p[0] - x, oz = o.p[2] - z, f = (ox * dx + oz * dz) / l, side = Math.abs(ox * dz - oz * dx) / l; if (f > -1 && f < l + 3 && side < v.s.width / 2 + o.s.width / 2 + .5f + Math.abs(o.m[6] * dz - o.m[8] * dx) / l * (o.s.length - o.s.width) / 2) bar = Math.min(bar, done + f - o.s.length / 2 - v.s.length / 2); }
            x = G[0]; z = G[1]; done += l; if (done > reach && i > 1) break;
        }
        if (bar < 1e8f) { float room = bar - 4.5f; lim = Math.min(lim, room <= 0 ? 0 : (float) Math.sqrt(2 * 1.6f * room)); if (room < 1.2f) blocked = true; if (room < .6f) lim = 0; }
        lim = Math.min(lim, (float) Math.sqrt(2 * 1.4f * Math.max(.6f, left(r) - stopAt() + 1))); limit = lim;
    }
}

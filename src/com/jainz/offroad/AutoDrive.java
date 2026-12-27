package com.jainz.offroad;
/** Holds a speed (cruise) or drives to the target along the roads (auto). Pure Java, asked once per frame, writes gas, brake and steering of the vehicle. */
public final class AutoDrive {
    public boolean cruise, auto; public float set; public String say; public float sayT;
    /** a way of its own, for a waypoint; null or switched off means the way of the job */
    public Route to;
    private final World w; private Vehicle v; private boolean parking, blocked; private int gear, keepDrive, backs; private boolean keepLock; private float sum, thr, brk, turn, st0, slow, stuck, backing, backSteer, scan, limit, tight, waitT, tx, tz, endX, endZ, endGap, lx, lz, mx, mz, moveT, calm; private float[] P; private int at; private final float[] G = new float[3], R = new float[4]; private static final float[] AH = {8, 15, 23, 32, 42, 54, 68, 84};
    public AutoDrive(World w) { this.w = w; } World w() { return w; }
    /** where to go: the waypoint if there is one, otherwise the job */
    public Route way(Jobs j) { return to != null && to.on ? to : j.route; }
    public boolean on() { return cruise || auto; }
    private void tell(String s, float t) { say = s; sayT = t; }
    private void begin(Vehicle n) { v = n; gear = 1; sum = brk = 0; turn = n.steerIn; thr = n.throttle; slow = stuck = backing = scan = waitT = moveT = calm = 0; backs = 0; limit = 0; parking = blocked = false; lx = mx = n.p[0]; lz = mz = n.p[2]; keepDrive = n.drive; keepLock = n.lockers; }
    /** let go without a word, for a new car, a tow to the garage and so on */
    public void off() { if (auto && v != null) { v.drive = keepDrive; v.lockers = keepLock; if (v.gearMode < 0 && backing > 0) v.gearMode = 1; } cruise = auto = parking = false; }
    public void tapCruise(Vehicle n, boolean hand) {
        if (cruise) { off(); tell("Cruise off", 1.5f); return; } off(); if (hand) { tell("Let the parking brake off first", 2); return; } if (n.gearMode != 1) { tell("Cruise needs D", 2); return; } if (n.winchOn && n.roped == null) { tell("Let the winch go first", 2); return; } if (!n.engineOn) { tell("The engine isn't running", 2); return; }
        begin(n); cruise = true; set = Math.max(10, n.speed() * 3.6f); tell("Holding " + Math.round(set) + " km/h", 2);
    }
    public void tapAuto(Vehicle n, Jobs j, boolean hand, float steer) {
        if (auto) { off(); tell("You have control", 1.8f); return; } off(); Route r = way(j); if (n.m[4] < .5f) { tell("The car lies on its side", 2); return; } if (!r.on) { tell("Pick a job or set a waypoint first", 3); return; } if (hand) { tell("Let the parking brake off first", 2); return; } if (n.winchOn && n.roped == null) { tell("Let the winch go first", 2); return; } if (!n.engineOn) { tell("The engine isn't running", 2); return; } if (Math.abs(n.speed()) > 2.5f && n.gearMode != 1) { tell("Slow down first", 2); return; }
        begin(n); aim(r); if (near(r)) { tell("You are there already", 2); return; } if (Math.hypot(P[0] - n.p[0], P[1] - n.p[2]) > 90) { tell("No road within reach. Drive to one first", 4); return; }
        n.gearMode = 1; auto = true; st0 = steer; tell("Driving to the target. Steer or use a pedal to take over", 3);
    }
    /** the last bit of road before the target, and how far off the road the target lies */
    private void aim(Route r) { tx = r.tx; tz = r.tz; P = r.path(v.p[0], v.p[2]); at = 0; int k = P.length - 4; endX = P[k]; endZ = P[k + 1]; endGap = (float) Math.hypot(tx - endX, tz - endZ); }
    /** keeps the place on the way; plans again after getting far off it */
    private void follow(Route r) { if (r.tx != tx || r.tz != tz) aim(r); int b = at, e = P.length / 2 - 1; float bd = 1e9f; for (int i = Math.max(0, at - 2); i <= Math.min(e, at + 9); i++) { float d = (float) Math.hypot(P[i * 2] - v.p[0], P[i * 2 + 1] - v.p[2]); if (d < bd) { bd = d; b = i; } } at = b; if (bd > 45 && at > 0 && at < e - 1) aim(r); }
    /** a point of the way this far from the car */
    private void ahead(float ah) { int i = at, e = P.length / 2 - 1; while (i < e && Math.hypot(P[i * 2] - v.p[0], P[i * 2 + 1] - v.p[2]) < ah) i++; G[0] = P[i * 2]; G[1] = P[i * 2 + 1]; }
    /** a point of the way after driving this far along it */
    private void along(float ah) { int i = Math.min(at + 1, P.length / 2 - 1), e = P.length / 2 - 1; float s = (float) Math.hypot(P[i * 2] - v.p[0], P[i * 2 + 1] - v.p[2]); while (i < e && s < ah) { s += (float) Math.hypot(P[i * 2 + 2] - P[i * 2], P[i * 2 + 3] - P[i * 2 + 1]); i++; } G[0] = P[i * 2]; G[1] = P[i * 2 + 1]; }
    private float left(Route r) { float d = (float) Math.hypot(tx - v.p[0], tz - v.p[2]); return endGap > 22 ? Math.min(d, (float) Math.hypot(endX - v.p[0], endZ - v.p[2])) : d; }
    private float stopAt() { return endGap > 22 ? 9 : v.roped != null ? 9 : 14.5f; }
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
        if (!parking) { Route r = way(j); if (!v.engineOn) park("Engine stopped. Auto drive off"); else if (v.m[4] < .45f) park("On its side. Auto drive off"); else if (!r.on) park("No target any more. Auto drive off"); else { follow(r); if (near(r)) park(endGap > 22 ? "End of the road. The target is " + Math.round(endGap / 10) * 10 + " m away" : "You are there"); else go(r, j, sp, dt); } }
        if (parking) { v.throttle = thr = 0; v.steerIn = turn; v.brake = brk = Math.min(.8f, Math.max(brk, .2f) + dt * 1.2f); if (Math.abs(sp) < .3f) { calm += dt; if (calm > .3f) off(); } }
        return true;
    }
    /** gas and brake for one speed in m/s: the sum learns what a hill or soft ground needs */
    private void hold(float want, float dt) {
        float e = want - v.speed(); if (Math.abs(e) < 3) sum = Math.max(-.6f, Math.min(1, sum + e * .22f * dt * (e * sum < 0 ? 2.5f : 1))); float u = .06f + want * .008f + e * .45f + sum; float t = Math.max(0, Math.min(1, u)); thr += Math.max(-3 * dt, Math.min(1.4f * dt, t - thr)); v.throttle = thr;
        float b = e < -.35f && u < 0 ? Math.min(.8f, -u * .7f) : 0; v.brake = brk += Math.max(-2 * dt, Math.min(2.5f * dt, b - brk)); if (brk > .02f) { thr = v.throttle = 0; }
    }
    private static float ang(float a) { return (float) Math.atan2(Math.sin(a), Math.cos(a)); }
    private void go(Route r, Jobs j, float sp, float dt) {
        // no way forward: low gears first, then back off a little, then give up
        slow = sp < .8f && !blocked ? slow + dt : Math.max(-3, slow - dt * .7f); boolean steep = v.m[7] > .13f; if (steep && sp < 3.6f && v.drive != Vehicle.L4 && slow <= 1.3f) v.drive = Vehicle.L4; if (slow > 1.3f) { v.drive = Vehicle.L4; v.lockers = true; } else if (slow < -2 && !steep && sp > 2 && v.drive == Vehicle.L4) { v.drive = keepDrive; v.lockers = keepLock; }
        moveT += dt; if (blocked || Math.hypot(v.p[0] - mx, v.p[2] - mz) > 3) { mx = v.p[0]; mz = v.p[2]; moveT = 0; if (sp > 3) backs = 0; } if (moveT > 5.2f) { park("Stuck. Over to you"); return; }
        if (backing > 0) { backing -= dt; v.gearMode = gear = -1; v.throttle = thr = sp < -1.6f ? 0 : .5f; v.brake = brk = sp < -2 ? .4f : 0; v.steerIn = turn = backSteer; if (backing <= 0) { v.gearMode = gear = 1; slow = 0; thr = 0; sum = 0; } return; }
        float s1 = Math.max(0, sp), far = head(r, 12 + s1 * 2.2f); boolean tow = v.trailer != null; if (((slow > 3 || moveT > 3.2f) && backs < (R[2] > 1 ? 3 : 1) || Math.abs(far) > 1.4f && slow > 1.6f && backs < 6) && !tow && v.roped == null) { backs++; moveT = 0; backing = 2.6f; backSteer = Math.abs(far) > 1 ? -Math.signum(far) : -turn * .6f; return; }
        // steer after a point close by, wide round a corner with a trailer or on a trail
        boolean hard = Math.abs(far) > .6f && (tow || R[2] > 1 && R[0] < 4); float e = head(r, hard ? 3.2f + s1 * .6f : Math.abs(far) > .6f ? 5 + s1 * .4f : 6 + s1 * .75f); if (hard && Math.abs(far) < 2.4f) { float hy = (float) Math.atan2(G[0] - v.p[0], G[1] - v.p[2]), sd = -Math.signum(far) * (tow ? 1.6f : 1.2f); e = ang((float) Math.atan2(G[0] + (float) Math.cos(hy) * sd - v.p[0], G[1] - (float) Math.sin(hy) * sd - v.p[2]) - v.yaw()); } if (Math.abs(e) > .8f && Math.abs(far) < Math.abs(e)) e = far; e += dodge; tight = Math.max(Math.abs(far), Math.abs(e)); float want = Math.max(-1, Math.min(1, e * 2)); v.steerIn = turn += Math.max(-5 * dt, Math.min(5 * dt, want - turn)); v.gearMode = gear = 1;
        if ((scan -= dt) <= 0) { scan = .1f; look(r, j, s1); } float k = tight > .6f ? 10 : tight > .35f ? 15 : tight > .18f ? 27 : 99; hold(Math.min(limit, k / 3.6f), dt); if (limit < .3f) { v.throttle = thr = 0; v.brake = brk = Math.max(brk, .5f); }
        if (blocked && sp < .4f) { waitT += dt; if (waitT > 2) park("Something is in the way. Over to you"); } else waitT = 0;
    }
    /** beside the road trees, rocks and walls stand about: free metres in one direction, and the direction closest to the wanted one that is open */
    private float free(float yaw) {
        float s = (float) Math.sin(yaw), c = (float) Math.cos(yaw), f = 14, half = v.s.width / 2 + .3f; for (float[] o : w.solids) f = Math.min(f, gap(o[0], o[1], o[2], s, c, half)); int gx = (int) (v.p[0] / 8), gz = (int) (v.p[2] / 8);
        for (int z = gz - 2; z <= gz + 2; z++) for (int x = gx - 2; x <= gx + 2; x++) { for (int t : w.treesIn(x, z)) { float q = World.treeRadius(w.trees, t); if (q > 0) f = Math.min(f, gap(w.trees[t], w.trees[t + 1], q, s, c, half)); } } return f;
    }
    private float gap(float x, float z, float r, float s, float c, float half) { float dx = x - v.p[0], dz = z - v.p[2], a = dx * s + dz * c; return a < 0 || Math.abs(dx * c - dz * s) > half + r ? 14 : Math.max(0, a - r - v.s.length / 2); }
    private float open(float e) { float b = e, bs = -1e9f, y = v.yaw(); for (int i = 0; i < 13; i++) { float o = (i + 1) / 2 * .2f * ((i & 1) == 0 ? 1 : -1), h = e + o; if (Math.abs(h) > 1.7f && i > 0) continue; float q = Math.min(free(y + h), 14) - Math.abs(o) * 5; if (q > bs) { bs = q; b = h; } } return b - e; }
    private float dodge; private float head(Route r, float ah) { ahead(ah); return ang((float) Math.atan2(G[0] - v.p[0], G[1] - v.p[2]) - v.yaw()); }
    /** how fast this stretch can be driven: kind of road, bends ahead, vehicles in the way, the end */
    private void look(Route r, Jobs j, float sp) {
        boolean tow = v.trailer != null, rope = v.roped != null; R[0] = 99; R[2] = 2; w.road(v.p[0], v.p[2], R); float k = R[0] > 5 ? 18 : R[2] > 1 ? tow || rope ? 20 : 27 : R[2] > 0 ? tow || rope ? 28 : 42 : tow ? 42 : rope ? 28 : 58; if (w.waterDepth(v.wx(0, 0, 5), v.wz(0, 0, 5)) > .12f) k = Math.min(k, 12); if (v.damage > .6f) k = Math.min(k, 30); dodge = 0; float room0 = w.solids.isEmpty() && R[0] < 8 ? 14 : free(v.yaw()); boolean yard = !w.solids.isEmpty() && room0 < 13; if (R[0] > 8 && R[2] < 2 || yard) { dodge = open(head(r, 9)); k = Math.min(k, 13); if (room0 < 13) k = Math.min(k, 3.6f * (float) Math.sqrt(1 + 3 * Math.max(0, room0 - 1.5f))); } float a = tow ? 1.3f : 1.9f, lim = k / 3.6f, x = v.p[0], z = v.p[2], h = v.yaw(), done = 0, bar = 1e9f; blocked = false; float reach = 14 + sp * sp / (2 * a) + sp;
        for (int i = 0; i < AH.length; i++) {
            along(AH[i]); float dx = G[0] - x, dz = G[1] - z, l = (float) Math.sqrt(dx * dx + dz * dz); if (l < 1.5f) continue; float hy = (float) Math.atan2(dx, dz);
            if (i > 0) { float t = Math.abs(ang(hy - h)), c = t / Math.max(8, l), vb = (float) Math.sqrt((tow ? 1.7f : 2.6f) / Math.max(1e-3f, c)); if (vb < 2.8f) vb = 2.8f; lim = Math.min(lim, (float) Math.sqrt(vb * vb + 2 * a * Math.max(0, done - 5))); } h = hy;
            for (Vehicle o : j.sim.all) { if (o == v || o == v.trailer || o == v.roped) continue; float ox = o.p[0] - x, oz = o.p[2] - z, f = (ox * dx + oz * dz) / l, side = Math.abs(ox * dz - oz * dx) / l; if (f > -1 && f < l + 3 && side < v.s.width / 2 + o.s.width / 2 + .5f + Math.abs(o.m[6] * dz - o.m[8] * dx) / l * (o.s.length - o.s.width) / 2) bar = Math.min(bar, done + f - o.s.length / 2 - v.s.length / 2); }
            x = G[0]; z = G[1]; done += l; if (done > reach && i > 1) break;
        }
        if (bar < 1e8f) { float room = bar - 4.5f; lim = Math.min(lim, room <= 0 ? 0 : (float) Math.sqrt(2 * 1.6f * room)); if (room < 1.2f) blocked = true; if (room < .6f) lim = 0; }
        lim = Math.min(lim, (float) Math.sqrt(2 * 1.4f * Math.max(.6f, left(r) - stopAt() + 1))); limit = lim;
    }
}

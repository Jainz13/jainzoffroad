package com.jainz.offroad;

/**
 * The truck. A rigid body on four sprung hubs. Each tyre feels the ground at 33 points, the ground
 * gives way under pressure, and grip comes from small tread springs that let go. Sinking, ruts, wheelspin,
 * getting stuck and rolling over all come out of that; none of them is scripted.
 */
public final class Vehicle {
    public static final float DT = 1f / 240f;
    public static final int H2 = 0, H4 = 1, L4 = 2;
    final World w; public final Spec s;

    // ---- body
    public final float[] p = new float[3], v = new float[3], om = new float[3];
    public final float[] q = {0, 0, 0, 1};
    public final float[] m = new float[9];          // columns: left, up, forward -> m[0..2], m[3..5], m[6..8]
    // ---- inputs
    public float throttle, brake, steerIn; public boolean handbrake, lockers; public int gearMode = 1, drive = H4;  // gearMode -1,0,1
    public int winchCmd;                            // 1 pull, -1 let out
    // ---- wheels 0 FL, 1 FR, 2 RL, 3 RR
    public final float[] sus = new float[4], vs = new float[4], spin = new float[4], roll = new float[4];
    final float[] zx = new float[4], zy = new float[4];
    public final float[] load = new float[4], slip = new float[4], latSlip = new float[4], sink = new float[4], wheelWater = new float[4], wheelMud = new float[4], wheelSnow = new float[4], wheelIce = new float[4], wheelSand = new float[4], wheelTar = new float[4];
    public final boolean[] touch = new boolean[4];
    public final float[] cx = new float[4], cy = new float[4], cz = new float[4], dug = new float[4];
    public final float[] tyreF = new float[4], back = new float[4];
    public float steer;                             // road wheel angle, rad, + is left
    // ---- engine
    public float rpm = 800, engW = 84, fuel, damage, stall, flood; public int gear = 1; float shiftT, shiftHold;
    public boolean engineOn = true; public float outTorque, thrEff;
    /** 0..1 the engine labours up a slope in a gear that is too high; brakes: 1 is where they start to fade; times it stalled on a slope */
    public float bog, brakeHeat; public int stalls; private float bogT; private boolean tumbled;
    /** low tyre pressure: a longer footprint that floats on sand and snow, but rolls heavier and leans more */
    public boolean soft; public void air(boolean low) { soft = low; }
    // ---- winch
    public boolean winchOn, winchRear; public float ax, ay, az, ropeL, ropeF, ropeNow;
    // ---- events for sound, camera and dust
    public float hit, scrape; public float hx, hy, hz; public float hullWater, wetT;
    public boolean fragile = true;
    // ---- load on board, things joined to this vehicle
    public float cargo, cargoX, cargoY, cargoZ; public boolean passive; public Vehicle roped; public float rx_, ry_, rz_;       // rope end on the other vehicle, its own axes
    public Vehicle trailer; float tug; boolean chocks; int rest; float join; private final float[] ext = new float[6];

    private final World.Soil soil = new World.Soil();
    private final float[] F = new float[3], M = new float[3];
    public double time;

    public Vehicle(World w, Spec s) { this.w = w; this.s = s; fuel = s.fuelL; mat(); }

    public void place(float x, float z, float yaw) {
        if (w.side != null) w.side.open(x, z, fragile && !passive ? 3 + s.length / 2 : 16);     // no rail may stand in it, and one that waits to be pulled out needs a way
        q[0] = 0; q[1] = (float) Math.sin(yaw / 2); q[2] = 0; q[3] = (float) Math.cos(yaw / 2); mat();
        // rest on the highest of the wheels, tilted to the slope
        float hf = 0, hb = 0, hl = 0, hr = 0, top = -1e9f;
        for (int i = 0; i < 4; i++) {
            float lx = (i & 1) == 0 ? s.track / 2 : -s.track / 2, lz = i < 2 ? s.zFront : s.zRear();
            float g = solid(x + m[0] * lx + m[6] * lz, z + m[2] * lx + m[8] * lz);
            if (i < 2) hf += g / 2; else hb += g / 2; if ((i & 1) == 0) hl += g / 2; else hr += g / 2; top = Math.max(top, g);
        }
        float pitch = -(float) Math.atan2(hf - hb, s.wheelbase), rl = (float) Math.atan2(hl - hr, s.track);
        mulLocal((float) Math.sin(pitch / 2), 0, 0, (float) Math.cos(pitch / 2)); mulLocal(0, 0, (float) Math.sin(rl / 2), (float) Math.cos(rl / 2)); mat();
        p[0] = x; p[2] = z; p[1] = (hf + hb) / 2 - s.hubY + s.R + .06f;
        for (int k = 0; k < 3; k++) { v[k] = 0; om[k] = 0; }
        for (int i = 0; i < 4; i++) { sus[i] = 0; vs[i] = 0; spin[i] = 0; zx[i] = zy[i] = 0; }
        winchOn = false; roped = null; trailer = null; steer = 0; stall = 0; flood = 0; engineOn = true; gear = 1; bog = bogT = brakeHeat = 0; tumbled = false;
    }
    float solid(float x, float z) { float g = w.ground(x, z); for (int r : w.rocksNear(x, z)) g = Math.max(g, w.rockAt(r, x, z)); return g; }

    private void mulLocal(float x, float y, float z, float c) {
        float a = q[3] * x + q[0] * c + q[1] * z - q[2] * y, b = q[3] * y - q[0] * z + q[1] * c + q[2] * x, d = q[3] * z + q[0] * y - q[1] * x + q[2] * c, e = q[3] * c - q[0] * x - q[1] * y - q[2] * z;
        q[0] = a; q[1] = b; q[2] = d; q[3] = e;
    }
    void mat() {
        float x = q[0], y = q[1], z = q[2], c = q[3], l = (float) Math.sqrt(x * x + y * y + z * z + c * c); x /= l; y /= l; z /= l; c /= l; q[0] = x; q[1] = y; q[2] = z; q[3] = c;
        m[0] = 1 - 2 * (y * y + z * z); m[1] = 2 * (x * y + z * c); m[2] = 2 * (x * z - y * c);
        m[3] = 2 * (x * y - z * c); m[4] = 1 - 2 * (x * x + z * z); m[5] = 2 * (y * z + x * c);
        m[6] = 2 * (x * z + y * c); m[7] = 2 * (y * z - x * c); m[8] = 1 - 2 * (x * x + y * y);
    }
    public float speed() { return v[0] * m[6] + v[1] * m[7] + v[2] * m[8]; }
    public float yaw() { return (float) Math.atan2(m[6], m[8]); }
    public float wx(float lx, float ly, float lz) { return p[0] + m[0] * lx + m[3] * ly + m[6] * lz; }
    public float wy(float lx, float ly, float lz) { return p[1] + m[1] * lx + m[4] * ly + m[7] * lz; }
    public float wz(float lx, float ly, float lz) { return p[2] + m[2] * lx + m[5] * ly + m[8] * lz; }

    private void force(float fx, float fy, float fz, float x, float y, float z) {
        F[0] += fx; F[1] += fy; F[2] += fz; x -= p[0]; y -= p[1]; z -= p[2];
        M[0] += y * fz - z * fy; M[1] += z * fx - x * fz; M[2] += x * fy - y * fx;
    }

    // sample directions around the lower part of the tyre
    private static final int NA = 11; private static final float[] SA = new float[NA], CA = new float[NA];
    static { for (int i = 0; i < NA; i++) { double a = Math.toRadians(-70 + 14 * i); SA[i] = (float) Math.sin(a); CA[i] = (float) Math.cos(a); } }

    public void step() {
        final float dt = DT; time += dt;
        F[0] = ext[0]; F[1] = ext[1] - 9.81f * s.mass; F[2] = ext[2]; M[0] = ext[3]; M[1] = ext[4]; M[2] = ext[5]; java.util.Arrays.fill(ext, 0); final float mt = s.mass + cargo;
        if (cargo > 0) force(0, -9.81f * cargo, 0, wx(cargoX, cargoY, cargoZ), wy(cargoX, cargoY, cargoZ), wz(cargoX, cargoY, cargoZ));
        hit *= .93f; scrape *= .95f; hitCool -= dt; if (hitCool < 0) lastBang = 0;
        float fwd = speed();
        // steering: quick at walking pace, calmer when fast
        float lim = s.lock / (1 + Math.max(0, Math.abs(fwd) - 4) * .055f), want = steerIn * lim, rate = 1.9f * s.quick * dt;
        if (help && !passive) { float most = turnMost(fwd); float over = want / most; over *= over; want /= (float) Math.sqrt(Math.sqrt(1 + over * over)); }
        steer += Math.max(-rate, Math.min(rate, want - steer));

        drivetrain(dt, fwd); pedals(fwd);

        chocks = winchCmd > 0 && winchOn && (handbrake || brake > .5f) && Math.abs(fwd) < .8f;      // winching with the brake on: chocks under the wheels
        for (int i = 0; i < 4; i++) wheel(i, dt, fwd);
        steady(fwd);
        // sway bars and springs work on pairs, done after both hubs moved
        for (int i = 0; i < 4; i++) {
            boolean f = i < 2; int o = i ^ 1;
            float k = f ? s.kF : s.kR, c = f ? s.cF : s.cR, rest = s.mass * 9.81f * (f ? -s.zRear() : s.zFront) / s.wheelbase / 2;
            if (passive && cargo > 0) { float up = cargo / s.mass; rest *= 1 + up; k *= 1 + .55f * up; c *= 1 + .75f * up; }      // a trailer's springs are set for its load
            float d = sus[i], fs = rest + k * d + (vs[i] > 0 ? .75f : 1.25f) * c * vs[i] + (f ? s.arbF : s.arbR) * (d - sus[o]);
            if (d > s.bump * .6f) fs += 2.2e5f * (d - s.bump * .6f); 
            if (d < -s.droop) fs += 9e4f * (d + s.droop) ;
            float acc = (hubUp[i] - fs) / s.unsprung - 9.81f * m[4] + 9.81f * 0;
            vs[i] += (acc - bodyUpAcc) * dt; vs[i] *= 1 - 1.5f * dt; sus[i] += vs[i] * dt;
            if (sus[i] > s.bump + .05f) { sus[i] = s.bump + .05f; if (vs[i] > 0) vs[i] = 0; } if (sus[i] < -s.droop - .03f) { sus[i] = -s.droop - .03f; if (vs[i] < 0) vs[i] = 0; }
            float lx = (i & 1) == 0 ? s.track / 2 : -s.track / 2, lz = f ? s.zFront : s.zRear();
            force(m[3] * fs, m[4] * fs, m[5] * fs, wx(lx, 0, lz), wy(lx, 0, lz), wz(lx, 0, lz));
        }
        tug -= dt; hull(dt); trees(dt); winch(dt); hitch(); water(dt);
        if (m[4] < .1f) { if (!tumbled) { tumbled = true; if (fragile && !passive) damage = Math.min(1, damage + .14f * s.tough); } } else if (m[4] > .6f) tumbled = false;       // over on its side or roof: bent metal
        // air
        float sp = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); for (int k = 0; k < 3; k++) F[k] -= s.drag * 1.3f * 1.2f * sp * v[k];

        bodyUpAcc = (F[0] * m[3] + F[1] * m[4] + F[2] * m[5]) / mt; float kx = cargo * (cargoY * cargoY + cargoZ * cargoZ + .3f), ky = cargo * (cargoZ * cargoZ + .4f), kz = cargo * (cargoY * cargoY + .3f), IX = s.ix + kx, IY = s.iy + ky, IZ = s.iz + kz;
        for (int k = 0; k < 3; k++) v[k] += F[k] / mt * dt;
        if ((handbrake || brake > .5f) && sp < .08f) { float g = 1 - 6 * dt; for (int k = 0; k < 3; k++) { v[k] *= g; om[k] *= g; } }       // parked: no trembling
        // spin in body axes
        float tx = M[0] * m[0] + M[1] * m[1] + M[2] * m[2], ty = M[0] * m[3] + M[1] * m[4] + M[2] * m[5], tz = M[0] * m[6] + M[1] * m[7] + M[2] * m[8];
        float ox = om[0] * m[0] + om[1] * m[1] + om[2] * m[2], oy = om[0] * m[3] + om[1] * m[4] + om[2] * m[5], oz = om[0] * m[6] + om[1] * m[7] + om[2] * m[8];
        ox += (tx - (IZ - IY) * oy * oz) / IX * dt; oy += (ty - (IX - IZ) * oz * ox) / IY * dt; oz += (tz - (IY - IX) * ox * oy) / IZ * dt;
        ox *= 1 - .05f * dt; oy *= 1 - .05f * dt; oz *= 1 - .05f * dt;
        float mx = 9; ox = Math.max(-mx, Math.min(mx, ox)); oy = Math.max(-mx, Math.min(mx, oy)); oz = Math.max(-mx, Math.min(mx, oz));
        for (int k = 0; k < 3; k++) om[k] = m[k] * ox + m[3 + k] * oy + m[6 + k] * oz;
        for (int k = 0; k < 3; k++) p[k] += v[k] * dt;
        mulLocal(ox * dt / 2, oy * dt / 2, oz * dt / 2, 1); mat();
        float e = 12; if (p[0] < e) { p[0] = e; v[0] = 0; } if (p[2] < e) { p[2] = e; v[2] = 0; } if (p[0] > World.N - e) { p[0] = World.N - e; v[0] = 0; } if (p[2] > World.N - e) { p[2] = World.N - e; v[2] = 0; }
    }
    // ------------------------------------------------------------------ driving help: what the electronics of a modern 4x4 do
    /** brakes that don't lock, no needless wheelspin, no more steering than the front tyres can use, and a hand against spinning round */
    public boolean help = true; private float ease = 1; private final float[] hold = new float[4], sideF = new float[4];
    /** the steering angle at which the front tyres give the most at this speed */
    private float turnMost(float fwd) {
        float v2 = Math.max(4, fwd * fwd), n = 0, h = 0; for (int i = 0; i < 2; i++) if (touch[i]) { n += load[i]; h += hold[i]; }
        float mu = n > 400 ? h / n : .6f; if (mu > .80f) mu = .80f; return Math.min(s.lock, (float) Math.atan(s.wheelbase * mu * 9.81f / v2) + .055f + .05f * Math.min(1, 6 / Math.max(1, Math.abs(fwd))));
    }
    /** what one tyre can still pass on along its rolling direction, Nm */
    private float room(int i) { float a = hold[i] * hold[i] - sideF[i] * sideF[i]; return s.R * Math.max(.30f * hold[i], a > 0 ? (float) Math.sqrt(a) : 0); }
    private void pedals(float fwd) {
        if (!help || passive) return; float loose = 0; for (int i = 0; i < 4; i++) loose += (wheelMud[i] + wheelSand[i] * (1 - wheelTar[i]) + .6f * wheelSnow[i]) / 4;
        for (int i = 0; i < 4; i++) { if (!touch[i]) continue; float most = room(i), free = .7f + Math.abs(fwd) * .06f, lag = -slip[i] * Math.signum(fwd), late = Math.max(0, Math.min(1, (lag - free) / 1.5f)), fast = Math.max(0, Math.min(1, (slip[i] * gearMode - free - 2.5f * loose) / 2));
            if (Math.abs(fwd) > 1.2f && !(handbrake && i > 1)) brk[i] = Math.min(brk[i], most * (.95f - .30f * Math.min(1, Math.abs(steer) * 6)) * (1 - .75f * late));
            if (drive != L4) { float t = most * (1.02f + .5f * Math.min(1, loose)) + 60; t *= (1 - .6f * fast) * ease; drv[i] = Math.max(-t, Math.min(t, drv[i])); } }
    }
    /** turns the car back when it swings further round than the wheels ask for, no harder than braking one wheel could */
    private void steady(float fwd) {
        if (!help || passive || handbrake || Math.abs(fwd) < 3) ease = 1; if (!help || passive || handbrake || Math.abs(fwd) < 3 || m[4] < .7f) return; float n = 0, h = 0; int on = 0; for (int i = 0; i < 4; i++) if (touch[i]) { on++; n += load[i]; h += hold[i]; } if (on < 3) return;
        float turn = om[0] * m[3] + om[1] * m[4] + om[2] * m[5], most = h / n * 9.81f / Math.abs(fwd), want = fwd * steer / (s.wheelbase * (1 + fwd * fwd / 700)); want = Math.max(-most, Math.min(most, want));
        float e = turn - want, side = v[0] * m[0] + v[1] * m[1] + v[2] * m[2], sl = side / Math.abs(fwd); e -= Math.max(-.6f, Math.min(.6f, Math.abs(sl) > .10f ? (sl - Math.signum(sl) * .10f) * 2.5f * Math.signum(fwd) : 0));
        ease += (1 - Math.min(.9f, Math.max(0, Math.abs(e) - .08f) * 3.5f) - ease) * .08f; if (Math.abs(e) < .05f) return; e -= Math.signum(e) * .05f; float t = Math.max(-.60f * h * s.track * .5f, Math.min(.60f * h * s.track * .5f, -e * s.iy * 7)); M[0] += m[3] * t; M[1] += m[4] * t; M[2] += m[5] * t;
        float cost = Math.abs(t) / (s.track * .5f) * .5f; F[0] -= m[6] * cost * Math.signum(fwd); F[1] -= m[7] * cost * Math.signum(fwd); F[2] -= m[8] * cost * Math.signum(fwd);
    }

    private float bodyUpAcc, gearI, hitCool, lastBang; private final float[] hubUp = new float[4], drv = new float[4], brk = new float[4];

    // ------------------------------------------------------------------ engine to wheels
    private float curve(float r) { float a = r / 500f; int i = (int) a; if (i < 0) return 0; if (i >= s.curve.length - 1) return 0; a -= i; return s.curve[i] * (1 - a) + s.curve[i + 1] * a; }

    private void drivetrain(float dt, float fwd) {
        if (passive) { engineOn = false; rpm = engW = 0; gearI = .02f; for (int i = 0; i < 4; i++) { drv[i] = 0; brk[i] = s.brakeN * s.R * Math.max(brake, handbrake ? 1 : 0); } return; }
        boolean four = drive != H2; float low = drive == L4 ? s.low : 1;
        float health = 1 - .65f * damage; if (fuel <= 0) { engineOn = false; }
        if (flood > 1) { engineOn = false; }
        float front = (spin[0] + spin[1]) / 2, rear = (spin[2] + spin[3]) / 2, ws = four ? (front + rear) / 2 : rear;
        float ratio = gearMode == 0 ? 0 : (gearMode > 0 ? s.gears[gear - 1] : -s.reverse) * s.fin * low;
        gearI = .05f * ratio * ratio / (four ? 4 : 2) * s.mass / 2300f; float turb = ws * ratio;                                                   // speed of the gearbox side
        // gear changes
        shiftT -= dt; shiftHold -= dt;
        if (gearMode > 0 && shiftHold <= 0) {
            float up = 1900 + (s.redline - 2150) * throttle, dn = 1050 + (s.redline * .34f) * throttle, tr = turb * 9.549f;
            boolean grip = Math.abs(fwd) > .55f * Math.abs(ws * s.R);
            if ((tr > (drive == L4 && throttle < .05f ? s.redline * 1.05f : up) && grip || drive == L4 && tr > s.redline * .9f && throttle > .5f && shiftHold < -1.2f) && gear < s.gears.length) { gear++; shiftT = .22f; shiftHold = .9f; }
            else if (tr < dn && gear > 1 && tr * s.gears[gear - 2] / s.gears[gear - 1] < s.redline * .82f) { gear--; shiftT = .18f; shiftHold = .6f; }
        } else if (gearMode <= 0) gear = 1;
        thrEff += ((drive == L4 ? (float) Math.sqrt(throttle) : throttle) - thrEff) * Math.min(1, dt * 9);
        float te = 0;
        if (engineOn) {
            float er = engW * 9.549f;
            float cut = er > s.redline ? 0 : 1;
            float idle = Math.max(0, Math.min(1, (s.idle - er) / 120f + .22f));
            te = curve(Math.max(er, 500)) * Math.max(idle, thrEff * cut) * (shiftT > 0 ? .25f : 1) * health - (6 + er * .009f) * (s.mass / 2300f) * (1 + (1 - thrEff) * (drive == L4 ? 2.6f : .8f));
        } else te = -40;
        // torque converter
        float peak = 0; for (float c : s.curve) peak = Math.max(peak, c);
        labour(dt, fwd, peak); te -= Math.max(0, te) * .45f * bog;
        float stallW = s.redline * .52f / 9.549f, C = peak / (stallW * stallW), tp = 0, tt = 0;
        if (gearMode != 0) {
            float sr = engW > 5 ? turb / engW : 0;
            if (sr <= 1) { float f = Math.min(1, (1 - sr) * 5); tp = C * engW * engW * f; tt = tp * (sr < .85f ? 1.9f - .9f * Math.max(0, sr) / .85f : 1); if (throttle < .02f) { float cr = .3f; tp *= cr; tt *= cr; } }
            else { float f = Math.min(1, (sr - 1) * 5); tp = -C * turb * turb * .22f * f; tt = tp; }
        }
        engW += (te - tp) / (.22f * s.mass / 2300f + .05f) * dt; if (engW < (engineOn ? 45 : 0)) engW = engineOn ? 45 : 0;
        rpm = engW * 9.549f;
        if (tt > 0) tt *= 1 - .78f * bog;
        float tout = tt * ratio * .9f; outTorque = tout;
        // share torque: open differentials give both sides the same push
        for (int i = 0; i < 4; i++) drv[i] = four ? tout / 4 : (i < 2 ? 0 : tout / 2);
        // brakes
        float b = brake, hold = 0; if (throttle < .02f && Math.abs(fwd) < 1.1f && !winchOn && gearMode != 0) hold = Math.min(.7f, (1.1f - Math.abs(fwd)) * 1.2f);
        for (int i = 0; i < 4; i++) brk[i] = s.brakeN * s.R * ((i < 2 ? 1.15f : .8f) * Math.max(b, hold)) + (handbrake && i > 1 ? s.brakeN * s.R * 1.3f : 0);
        // brakes warm up with the work they do and fade once hot; the wind cools them
        float heat = 0; for (int i = 0; i < 4; i++) { heat += Math.min(brk[i], load[i] * s.R) * Math.abs(spin[i]); brk[i] *= 1 - .65f * Math.max(0, Math.min(1, brakeHeat - 1)); }
        brakeHeat = Math.max(0, Math.min(2.2f, brakeHeat + (heat / (s.mass * 380f) - brakeHeat * (.010f + .0012f * Math.abs(fwd))) * dt));
        // fuel: litres, sped up so a tank matters within one long drive
        fuel = Math.max(0, fuel - (engineOn ? (.00035f + Math.max(0, te) * engW * 1.05e-8f * 1.6f) * dt * 2.2f : 0));
        if (!engineOn && fuel > 0 && flood <= 0) { stall += dt; if (stall > 1.2f) { engineOn = true; engW = 60; stall = 0; } } else stall = 0;
    }

    /** What the slope asks against what the engine can hold in high range. Speed helps for a while; too much for too long stalls it. */
    private void labour(float dt, float fwd, float peak) {
        float up = m[7] * gearMode, want = 0;
        if (drive != L4 && up > .06f && throttle > .05f) { float all = s.mass + cargo + (trailer != null ? trailer.s.mass + trailer.cargo : 0), can = peak * s.gears[0] * s.fin / s.R * .36f; want = Math.max(0, Math.min(1, (all * 9.81f * up / can - 1 - Math.max(0, fwd * gearMode) * .05f) * 2.2f)); }
        bog += Math.max(-2.5f * dt, Math.min(.9f * dt, want - bog));
        bogT = bog > .85f && fwd * gearMode < .7f && throttle > .3f && engineOn ? bogT + dt : Math.max(0, bogT - dt); if (bogT > 2.2f) { engineOn = false; stalls++; bogT = 0; stall = -.6f; }
    }

    /** Wheels on one axle, or front and rear, are tied together when locked. Works on speeds, so it can't drift apart. */
    private void ties() {
        if (lockers) { tie(2, 3); if (drive != H2) tie(0, 1); }
        else { limited(2, 3, 55); limited(0, 1, 18); }
        if (passive) return;
        if (drive != H2) { float a = (spin[0] + spin[1]) / 2, b = (spin[2] + spin[3]) / 2, d = (b - a) / 2; spin[0] += d; spin[1] += d; spin[2] -= d; spin[3] -= d; }
    }
    private void tie(int a, int b) { float x = (spin[a] + spin[b]) / 2; spin[a] = spin[b] = x; }
    private void limited(int a, int b, float nm) { float d = spin[a] - spin[b], mx = nm / s.wheelI * DT * 2; d = Math.max(-mx, Math.min(mx, d)) / 2; spin[a] -= d; spin[b] += d; }

    // ------------------------------------------------------------------ one tyre
    private void wheel(int i, float dt, float fwd) {
        boolean front = i < 2, left = (i & 1) == 0;
        float lx = left ? s.track / 2 : -s.track / 2, lz = front ? s.zFront : s.zRear(), ly = s.hubY + sus[i];
        float hxw = wx(lx, ly, lz), hyw = wy(lx, ly, lz), hzw = wz(lx, ly, lz);
        float st = 0; if (front && Math.abs(steer) > .001f) { float rad = s.wheelbase / (float) Math.tan(steer); st = (float) Math.atan(s.wheelbase / (rad - lx)); }
        float c = (float) Math.cos(st), sn = (float) Math.sin(st);
        float fx = m[6] * c + m[0] * sn, fy = m[7] * c + m[1] * sn, fz = m[8] * c + m[2] * sn;       // rolling direction
        float ax_ = m[0] * c - m[6] * sn, ay_ = m[1] * c - m[7] * sn, az_ = m[2] * c - m[8] * sn;    // axle, pointing left
        float ux = m[3], uy = m[4], uz = m[5];
        int[] rk = w.rocksNear(hxw, hzw);
        w.soil(hxw, hzw, soil);
        // speed of the hub
        float rx = hxw - p[0], ry = hyw - p[1], rz = hzw - p[2];
        float hvx = v[0] + om[1] * rz - om[2] * ry + ux * vs[i], hvy = v[1] + om[2] * rx - om[0] * rz + uy * vs[i], hvz = v[2] + om[0] * ry - om[1] * rx + uz * vs[i];
        float K = (passive ? (s.mass + cargo * .6f) * .8f : s.mass) * (soft ? 72f : 95f) / 3f, Fx = 0, Fy = 0, Fz = 0, sw = 0, sx = 0, sy = 0, sz = 0, rockW = 0, dig = 0;
        float area = s.R * .244f * s.W / 3f, sinkSum = 0;
        float R = s.R, wsp = Math.abs(spin[i] * R - (hvx * fx + hvy * fy + hvz * fz));
        float th = Math.max(.004f, soil.T), flo = (soft ? 1.35f : 1) * (1 + .5f * soil.sand * Math.min(1, Math.abs(fwd) / 8)) * (passive ? 1 + .6f * soil.sand + .6f * soil.mud + .4f * soil.snow : 1) * s.wide;
        for (int a = 0; a < NA; a++) {
            float dx = fx * SA[a] - ux * CA[a], dy = fy * SA[a] - uy * CA[a], dz = fz * SA[a] - uz * CA[a];
            if (dy > -.15f) continue;
            for (int kk = 0; kk < 3; kk++) {
                int k = kk == 2 ? -1 : kk; float wo = k * s.W * .36f, px = hxw + dx * R + ax_ * wo, py = hyw + dy * R + ay_ * wo, pz = hzw + dz * R + az_ * wo;
                float g = w.ground(px, pz); boolean onRock = false;
                for (int r : rk) { float t = w.rockAt(r, px, pz); if (t > g) { g = t; onRock = true; } }
                float pen = g - py; if (pen <= 0) { if (kk == 0 && pen < -.14f && rk.length == 0) break; continue; }      // the middle is well clear: so are the edges
                float pr = Math.min(.16f, pen * -dy);
                float vn = (hvx * dx + hvz * dz) * s.rollLoss + hvy * dy;                       // closing speed
                float f = K * pr * (1 + pr * 9) + Math.max(-.6f * K * pr, Math.min(900, vn * s.mass * (passive ? .11f : .055f)));
                if (f <= 0) continue;
                if (!onRock && soil.T > .012f) {
                    float z = w.pressed(px, pz), rr = z / th;
                    float r2 = rr * rr, sup = soil.p0 + soil.p1 * (rr > 0 ? r2 : 0) + (rr > .75f ? 2.2e6f * (rr - .75f) * (rr - .75f) : 0);
                    sup *= flo * (1 - .55f * SA[a] * SA[a]);                                // a loose edge is easier to push over than a floor
                    if (rr < 1 && (SA[a] > .4f || SA[a] < -.4f)) f = Math.min(f, sup * area * 1.35f);
                    float over = f / area - sup;
                    float give = 0;
                    if (over > 0 && rr < 1.25f) give = Math.min(pen * .5f, over / soil.eta * dt);
                    // a spinning tyre throws soil out from under itself
                    if (wsp > .5f && rr < 1.45f && CA[a] > .75f) give += (tug > 0 ? .4f : 1) * soil.slipGain * Math.min(6, wsp) * .035f * dt * (1.45f - rr) * Math.min(1, f / 200f);
                    if (give > 0) {
                        w.press(px, pz, give, give * 14f + dt * .6f); dig += give;
                        float spill = give * (.16f * soil.mud + .08f * soil.snow);
                        if (k != 0 && spill > 0) { float o = (k * (s.W * .5f + .11f)); w.press(hxw + dx * R + ax_ * o, hzw + dz * R + az_ * o, -spill * 2.0f, spill * 5); }
                        if (wsp > 1.5f && CA[a] > .75f) { float bk = -Math.signum(spin[i] * R - fwd) * (R + .28f); w.press(hxw + fx * bk + ax_ * wo, hzw + fz * bk + az_ * wo, -give * .30f, give * 5); }
                    }
                    sinkSum += rr * th * f;
                } else if (!onRock) { w.press(px, pz, 0, dt * .8f); }
                Fx -= dx * f; Fy -= dy * f; Fz -= dz * f; sw += f; sx += px * f; sy += py * f; sz += pz * f; if (onRock) rockW += f;
            }
        }
        float N = (float) Math.sqrt(Fx * Fx + Fy * Fy + Fz * Fz); back[i] = -(Fx * m[6] + Fy * m[7] + Fz * m[8]);
        // what is being pulled runs on wide soft tyres in the tracks of the car ahead: half the push of soft ground against it is gone
        if (tug > 0 && back[i] > 0) { float ease = -.65f * Math.min(1, soil.T * 14) * Math.min(0, Fx * fx + Fy * fy + Fz * fz); Fx += fx * ease; Fy += fy * ease; Fz += fz * ease; }
        load[i] = N; dug[i] = dig; wheelMud[i] = soil.mud; wheelSnow[i] = soil.snow; wheelIce[i] = soil.ice; wheelWater[i] = Math.max(0, soil.water > 0 ? soil.waterY - (hyw - R) : 0); wheelSand[i] = soil.sand; wheelTar[i] = soil.packed;
        touch[i] = N > 40; tyreF[i] = 0;
        float I = s.wheelI + (drive == H2 && front ? 0 : gearI);
        if (N > 40) {
            sx /= sw; sy /= sw; sz /= sw; rockW /= sw; sink[i] = sinkSum / sw; cx[i] = sx; cy[i] = sy; cz[i] = sz;
            float nx = Fx / N, ny = Fy / N, nz = Fz / N;
            float d = fx * nx + fy * ny + fz * nz, tx = fx - nx * d, ty = fy - ny * d, tz = fz - nz * d, tl = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (tl > .05f) {
                tx /= tl; ty /= tl; tz /= tl;
                float bx = ny * tz - nz * ty, by = nz * tx - nx * tz, bz = nx * ty - ny * tx;
                float ex = sx - p[0], ey = sy - p[1], ez = sz - p[2];
                float px = v[0] + om[1] * ez - om[2] * ey, py = v[1] + om[2] * ex - om[0] * ez, pz = v[2] + om[0] * ey - om[1] * ex;
                if (soil.sand > .3f && soil.steep > .45f && rockW < .5f) { float fl = Math.min(.7f, (soil.steep - .45f) * 3) * soil.sand * (1 - soil.packed) / soil.steep; px += soil.gx * fl; pz += soil.gz * fl; }      // a slip face runs down and takes the wheel along
                float vl = px * tx + py * ty + pz * tz, vb = px * bx + py * by + pz * bz;
                float sl = vl - spin[i] * R;
                slip[i] = -sl; latSlip[i] = vb;
                float mu = soil.mu * (1 - rockW) + .78f * rockW, bite = (1 - rockW) * (1 - soil.ice) * (soil.mud * s.gripMud + soil.snow * s.gripSnow + soil.sand * s.gripSand), side = (1 + bite * .5f) * (1 - (1 - rockW) * .10f * (soil.packed * (1 - .7f * soil.tar) + .5f * soil.snow) - (soft ? .1f * soil.tar : 0)); mu *= 1 + bite;
                mu *= Math.max(.78f, Math.min(1.04f, 1.06f - .06f * N / (s.mass * 2.45f)));                     // the harder a tyre is pressed down, the less it holds per kilo
                if (soft) mu *= 1 + .08f * (soil.sand + soil.snow + .5f * soil.mud) - .05f * soil.tar;
                float ss = (float) Math.sqrt(sl * sl + vb * vb);
                // grip fades once the tread lets go; in mud and snow a fast tyre cleans itself and claws some back
                float fade = 1 - (soil.ice > .5f ? .35f : .20f - .07f * soil.packed * (1 - soil.snow) + .06f * soil.snow) * Math.min(1, ss / 2.5f);
                float paddle = (1 - rockW) * (soil.mud * .16f + soil.snow * .10f) * Math.min(1, Math.max(0, Math.abs(spin[i]) * R - 1) / 6f);
                // walls of the rut help sideways and a bit forwards
                float cap = N * (mu * fade + paddle) + Math.min(.3f, sink[i]) * s.mass * .5f; if (chocks) cap *= 1.7f; hold[i] = N * mu;
                float kt = s.mass * 52f, ct = s.mass * .24f, relax = Math.min(.5f, Math.abs(spin[i]) * R / .16f * dt);
                zx[i] += sl * dt; zy[i] += vb * dt;
                float fl = -(kt * zx[i] + ct * sl), fb = -(kt * zy[i] + ct * vb), ff = (float) Math.sqrt(fl * fl + fb * fb / (side * side));
                if (ff > cap) { float g = cap / ff; fl *= g; fb *= g; zx[i] = -fl / kt; zy[i] = -fb / kt; }
                zx[i] *= 1 - relax * .55f; zy[i] *= 1 - relax * .24f;
                tyreF[i] = fl; sideF[i] = fb;
                Fx += tx * fl + bx * fb; Fy += ty * fl + by * fb; Fz += tz * fl + bz * fb;
                spin[i] += (drv[i] - fl * R - Math.signum(spin[i]) * N * R * (soft ? .024f : .014f) * Math.min(1, Math.abs(spin[i]) * 2)) / I * dt;
            }
        } else { zx[i] = zy[i] = 0; slip[i] = spin[i] * R - fwd; latSlip[i] = 0; sink[i] = 0; cx[i] = hxw - ux * R; cy[i] = hyw - uy * R; cz[i] = hzw - uz * R; spin[i] += drv[i] / I * dt; }
        // mud clings: the faster you push through it, the harder it holds
        if (N > 40 && soil.mud > .05f) { float k = s.mass * .30f * soil.mud * soil.T * Math.min(1, N / (s.mass * 2.4f)); Fx -= hvx * k; Fz -= hvz * k; }
        // water and mud stirred by the wheel
        spin[i] *= 1 - Math.min(.5f, (wheelWater[i] * 1.2f + (touch[i] ? soil.mud * sink[i] * 2.0f : 0)) * dt);
        // brakes can stop a wheel but never turn it backwards
        float bm = brk[i] / I * dt; if (Math.abs(spin[i]) <= bm) spin[i] = 0; else spin[i] -= Math.signum(spin[i]) * bm;
        if (i == 3) ties();
        roll[i] += spin[i] * dt; if (roll[i] > 6.2831853f * 64) roll[i] -= 6.2831853f * 64; if (roll[i] < 0) roll[i] += 6.2831853f * 64;
        // the part along the spring moves the hub, the rest pushes the body directly
        float up = Fx * ux + Fy * uy + Fz * uz; hubUp[i] = up;
        if (N > 40) force(Fx - ux * up, Fy - uy * up, Fz - uz * up, sx, sy, sz);
    }

    // ------------------------------------------------------------------ body against ground, trees, rope, water
    private void hull(float dt) {
        float[] a = s.pts; float n = a.length / 3f;
        for (int i = 0; i < a.length; i += 3) {
            if (a[i + 1] < -.45f && !handbrake && passiveTrailer()) continue;       // the front leg is wound up while it is being pulled
            float x = wx(a[i], a[i + 1], a[i + 2]), y = wy(a[i], a[i + 1], a[i + 2]), z = wz(a[i], a[i + 1], a[i + 2]);
            float g = w.ground(x, z); boolean rock = false; for (int r : w.rocksNear(x, z)) { float t = w.rockAt(r, x, z); if (t > g) { g = t; rock = true; } }
            float pen = g - y; if (pen <= 0) continue;
            float rx = x - p[0], ry = y - p[1], rz = z - p[2];
            float vx = v[0] + om[1] * rz - om[2] * ry, vy = v[1] + om[2] * rx - om[0] * rz, vz = v[2] + om[0] * ry - om[1] * rx;
            // slope of whatever it touches
            float e = .12f, gx = 0, gz = 0; if (!rock) { gx = (w.ground(x + e, z) - w.ground(x - e, z)) / (2 * e); gz = (w.ground(x, z + e) - w.ground(x, z - e)) / (2 * e); gx = Math.max(-1, Math.min(1, gx)); gz = Math.max(-1, Math.min(1, gz)); }
            float l = (float) Math.sqrt(gx * gx + gz * gz + 1), nx = -gx / l, ny = 1 / l, nz = -gz / l;
            float vn = vx * nx + vy * ny + vz * nz, f = s.mass * 62f * Math.min(pen, .5f) * 2 - s.mass * 1.6f * vn;
            float mu = .36f;
            if (!rock) {
                w.soil(x, z, soil);
                if (soil.T > .03f) {
                    float rr = w.pressed(x, z) / soil.T, area = .13f, sup = (soil.p0 * .8f + soil.p1 * Math.max(0, rr) + (rr > .7f ? 9e5f * (rr - .7f) : 0)) * area;
                    if (f > sup && rr < 1.1f) { float give = Math.min(pen, (f - sup) / area / (soil.eta * 2.5f) * dt); for (int k = 0; k < 4; k++) w.press(x + (k & 1) * .14f - .07f, z + (k >> 1) * .14f - .07f, give, give * 3); }
                    if (rr < 1f) f = Math.min(f, sup + s.mass * 3);
                    mu = .30f;
                    float dr = soil.p0 * .012f * Math.min(1, pen * 5); force(-vx * dr, -vy * dr * .5f, -vz * dr, x, y, z);
                }
                if (soil.ice > .5f) mu = .08f;
            }
            if (f <= 0) continue;
            float tx = vx - vn * nx, ty = vy - vn * ny, tz = vz - vn * nz, tv = (float) Math.sqrt(tx * tx + ty * ty + tz * tz), ff = Math.min(mu * f, tv * s.mass * .9f);
            float k = tv > .001f ? ff / tv : 0;
            force(nx * f - tx * k, ny * f - ty * k, nz * f - tz * k, x, y, z);
            scrape = Math.max(scrape, Math.min(1, tv * .25f) * (rock ? 1 : .35f));
            if (vn < -1.6f && (rock || soil.T < .1f)) bang(-vn - 1.2f, x, y, z);
        }
    }
    private void bang(float sp, float x, float y, float z) {
        if (sp > lastBang) { if (fragile) damage = Math.min(1, damage + (hurt(sp) - hurt(lastBang)) * s.tough * (y < p[1] - .15f ? s.guard : 1)); lastBang = sp; hitCool = .5f; }      // one blow counts once
        if (sp > hit) { hit = sp; hx = x; hy = y; hz = z; }
    }
    private static float hurt(float sp) { sp = Math.max(0, sp - 1.6f); return sp * sp * .0036f; }

    private void trees(float dt) {
        int gx = (int) (p[0] / 8), gz = (int) (p[2] / 8); float hw = s.width / 2, zf = s.zBack + s.length, zb = s.zBack;
        for (int az_ = gz - 1; az_ <= gz + 1; az_++) for (int ax_ = gx - 1; ax_ <= gx + 1; ax_++) for (int t : w.treesIn(ax_, az_)) {
            float r = World.treeRadius(w.trees, t), tx = w.trees[t], tz = w.trees[t + 1], ddx = tx - p[0], ddz = tz - p[2];
            if (ddx * ddx + ddz * ddz > 12) continue;
            if (r <= 0) { // bushes and young trees bend out of the way and only slow the car a little
                float lx = ddx * m[0] + ddz * m[2], lz = ddx * m[6] + ddz * m[8]; if (Math.abs(lx) < hw && lz > zb && lz < zf) { float k = s.mass * .16f * Math.min(1.2f, w.trees[t + 2] * 1.6f); force(-v[0] * k, 0, -v[2] * k, p[0], p[1], p[2]); } continue;
            }
            pillar(tx, tz, r, hw, zf, zb);
        }
        for (float[] c : w.solids) { float ddx = c[0] - p[0], ddz = c[1] - p[2], rr = c[2] + 4; if (ddx * ddx + ddz * ddz < rr * rr) pillar(c[0], c[1], c[2], hw, zf, zb); } if (w.side != null) for (float[] c : w.side.posts(p[0], p[2])) { float ddx = c[0] - p[0], ddz = c[1] - p[2], rr = c[2] + 4; if (ddx * ddx + ddz * ddz < rr * rr) pillar(c[0], c[1], c[2], hw, zf, zb); }
        rub *= .9f; if (w.side != null) for (float[] c : w.side.walls()) wall(c, hw, zf, zb, dt);
    }
    /** rubbing along a rail: metres a second, where, and true for wood or concrete, which give dust and no sparks */
    public float rub, rubX, rubY, rubZ; public boolean dusty; private static final float[] AT = {0, .33f, .67f, 1};
    /** A rail is a smooth wall between two points. The side the middle of the car is on is the side it is held on, so it slides along and never catches on a joint. */
    private void wall(float[] c, float hw, float zf, float zb, float dt) {
        float dx = p[0] - c[0], dz = p[2] - c[1], along = dx * c[2] + dz * c[3], reach = 4.5f + s.length * .5f; if (along < -reach || along > c[4] + reach) return; float d0 = dx * c[3] - dz * c[2]; if (d0 > reach || d0 < -reach) return; float sd = d0 > 0 ? 1 : -1, nx = c[3] * sd, nz = -c[2] * sd; int id = (int) c[7]; boolean bent = false;
        for (int i = 0; i < 8; i++) {
            float lx = (i & 1) == 0 ? hw : -hw, lz = zb + (zf - zb) * AT[i >> 1], x = p[0] + lx * m[0] + lz * m[6], z = p[2] + lx * m[2] + lz * m[8], t = (x - c[0]) * c[2] + (z - c[1]) * c[3]; if (t < -.02f || t > c[4] + .02f) continue; float d = ((x - c[0]) * c[3] - (z - c[1]) * c[2]) * sd, pen = c[8] - d; if (pen <= 0 || pen > 1.1f) continue;
            float ry = c[5] + c[6] * t + .55f, yb = p[1] + lx * m[1] + lz * m[7]; if (yb + s.belly > ry + .3f || yb + s.height < ry - .4f) continue; if (w.side.strike(id, 0, 1)) return;
            float y = Math.max(yb - .35f, Math.min(yb, ry)), ex = x - p[0], ey = y - p[1], ez = z - p[2], vx = v[0] + om[1] * ez - om[2] * ey, vy = v[1] + om[2] * ex - om[0] * ez, vz = v[2] + om[0] * ey - om[1] * ex, vn = vx * nx + vz * nz;
            if (vn < -2.2f && !bent) { bent = true; if (w.side.strike(id, -vn, s.mass)) { float k = s.mass * 1.6f / dt; force(nx * k, 0, nz * k, x, y, z); bang(-vn * .7f, x, y, z); return; } }
            float f = Math.max(0, s.mass * 170f * Math.min(pen, .25f) - s.mass * 7f * Math.min(0, vn) - s.mass * 1.5f * Math.max(0, vn)), tx = vx - vn * nx, tz = vz - vn * nz, tv = (float) Math.sqrt(tx * tx + tz * tz + vy * vy), k = tv > .001f ? Math.min((c[8] > .2f ? .26f : .17f) * f, tv * s.mass) / tv : 0; force(nx * f - tx * k, -vy * k, nz * f - tz * k, x, y, z);
            if (tv > 1.5f) { if (tv > rub) { rub = tv; rubX = x; rubY = y; rubZ = z; dusty = c[8] > .2f || w.side.kind[id] == Roadside.WOOD; } scrape = Math.max(scrape, Math.min(1, tv * .09f)); if (fragile) damage = Math.min(1, damage + tv * s.tough * .00035f * dt); } if (vn < -1f) bang(-vn, x, y, z);
        }
    }
    private void pillar(float tx, float tz, float r, float hw, float zf, float zb) {
        // work in the plan view of the body at a height the trunk really has
        float gy = w.base(tx, tz), rel = gy + .9f - p[1];
        float dx = tx - p[0], dz = tz - p[2];
        float ly = m[4] > .3f ? 0 : 0, lx = dx * m[0] + rel * m[1] + dz * m[2], lz = dx * m[6] + rel * m[7] + dz * m[8];
        float nx = Math.max(-hw, Math.min(hw, lx)), nz = Math.max(zb, Math.min(zf, lz)), ex = lx - nx, ez = lz - nz, d2 = ex * ex + ez * ez;
        float px, pz, pen;
        if (d2 > r * r) return;
        if (d2 > 1e-6f) { float d = (float) Math.sqrt(d2); pen = r - d; px = -ex / d; pz = -ez / d; }
        else { float a = hw - Math.abs(lx), b = Math.min(zf - lz, lz - zb); if (a < b) { px = lx > 0 ? -1 : 1; pz = 0; pen = r + a; } else { px = 0; pz = zf - lz < lz - zb ? -1 : 1; pen = r + b; } }
        float cy = -.05f, x = wx(nx, cy, nz), y = wy(nx, cy, nz), z = wz(nx, cy, nz);
        float wxn = m[0] * px + m[6] * pz, wyn = m[1] * px + m[7] * pz, wzn = m[2] * px + m[8] * pz;
        float rx = x - p[0], ry = y - p[1], rz = z - p[2], vx = v[0] + om[1] * rz - om[2] * ry, vy = v[1] + om[2] * rx - om[0] * rz, vz = v[2] + om[0] * ry - om[1] * rx;
        float vn = vx * wxn + vy * wyn + vz * wzn, f = s.mass * 220f * Math.min(pen, .4f) - s.mass * 7f * Math.min(0, vn);
        float tx_ = vx - vn * wxn, ty_ = vy - vn * wyn, tz_ = vz - vn * wzn, tv = (float) Math.sqrt(tx_ * tx_ + ty_ * ty_ + tz_ * tz_), k = tv > .001f ? Math.min(.35f * f, tv * s.mass) / tv : 0;
        force(wxn * f - tx_ * k, wyn * f - ty_ * k, wzn * f - tz_ * k, x, y, z);
        if (vn < -1f) bang(-vn, x, y, z);
    }

    /** Hook the rope to the best tree or rock within reach. Returns false when there is nothing to pull on. */
    public boolean hook(boolean wantRear) {
        float best = 1e9f; float bx = 0, by = 0, bz = 0; boolean br = false;
        for (int end = 0; end < 2; end++) {
            boolean rear = end == 1; if (wantRear && !rear) continue;
            float oz = rear ? s.zBack : s.zBack + s.length, ox = wx(0, -.05f, oz), oy = wy(0, -.05f, oz), ozw = wz(0, -.05f, oz), dir = rear ? -1 : 1;
            int gx = (int) (ox / 8), gz = (int) (ozw / 8), n = (int) (s.rope / 8) + 1;
            for (int c = gz - n; c <= gz + n; c++) for (int a = gx - n; a <= gx + n; a++) for (int t : w.treesIn(a, c)) {
                if (!World.holds(w.trees, t)) continue;
                float dx = w.trees[t] - ox, dz = w.trees[t + 1] - ozw, d = (float) Math.sqrt(dx * dx + dz * dz); if (d > s.rope || d < 3) continue;
                float cs = (dx * m[6] + dz * m[8]) * dir / d; if (cs < .5f) continue;
                float score = d * .6f + (1 - cs) * 45 + (rear ? 25 : 0); if (score < best) { best = score; bx = w.trees[t]; bz = w.trees[t + 1]; by = w.base(bx, bz) + 1.0f; br = rear; }
            }
            for (int c = gz - n; c <= gz + n; c++) for (int a = gx - n; a <= gx + n; a++) for (int i : w.rocksNear(a * 8 + 1, c * 8 + 1)) {
                float dx = w.rocks[i] - ox, dz = w.rocks[i + 1] - ozw, d = (float) Math.sqrt(dx * dx + dz * dz); if (d > s.rope || d < 3 || w.rocks[i + 2] < 1.1f) continue;
                float cs = (dx * m[6] + dz * m[8]) * dir / d; if (cs < .5f) continue;
                float score = d * .6f + (1 - cs) * 45 + 6 + (rear ? 25 : 0); if (score < best) { best = score; bx = w.rocks[i]; bz = w.rocks[i + 1]; by = w.base(bx, bz) + .4f * w.rocks[i + 2]; br = rear; }
            }
        }
        // no good tree: a ground anchor is dug in up to 24 m ahead, on the road if there is one. It holds less than a tree
        anchored = false; for (int k = -3; k <= 3; k++) { float z0 = s.zBack + (wantRear ? 0 : s.length), a = yaw() + (wantRear ? (float) Math.PI : 0) + k * .16f, x = wx(0, 0, z0) + (float) Math.sin(a) * 24, z = wz(0, 0, z0) + (float) Math.cos(a) * 24; if (x < 20 || z < 20 || x > World.N - 20 || z > World.N - 20) continue; float score = 25 + Math.abs(k) * 1.5f + Math.max(0, w.waterAt(x, z) - w.base(x, z)) * 30; if (w.road(x, z, near)) score += Math.min(6, near[0]); else score += 6; if (score < best) { best = score; bx = x; bz = z; by = w.base(x, z) + .15f; br = wantRear; anchored = true; } }
        if (best > 1e8f) return false;
        roped = null; ax = bx; ay = by; az = bz; winchRear = br; winchOn = true; ropeNow = ropeLen(); ropeL = ropeNow + .15f; ropeF = 0; return true;
    }
    /** true while the rope is tied to a ground anchor and not to a tree or a rock */
    public boolean anchored; private final float[] near = new float[4];
    public float ropeZ() { return winchRear ? s.zBack : s.zBack + s.length; }
    private float ropeLen() { float z = ropeZ(), x = wx(0, -.05f, z) - ax, y = wy(0, -.05f, z) - ay, zz = wz(0, -.05f, z) - az; return (float) Math.sqrt(x * x + y * y + zz * zz); }
    /** a push from something else, felt in the next step */
    void ext(float fx, float fy, float fz, float x, float y, float z) { ext[0] += fx; ext[1] += fy; ext[2] += fz; x -= p[0]; y -= p[1]; z -= p[2]; ext[3] += y * fz - z * fy; ext[4] += z * fx - x * fz; ext[5] += x * fy - y * fx; }
    private void velAt(float x, float y, float z, float[] o) { x -= p[0]; y -= p[1]; z -= p[2]; o[0] = v[0] + om[1] * z - om[2] * y; o[1] = v[1] + om[2] * x - om[0] * z; o[2] = v[2] + om[0] * y - om[1] * x; }
    private final float[] va = new float[3], vb = new float[3];
    /** tie the rope to the nearer end of another vehicle, from whichever of our ends faces it */
    public void hook(Vehicle o) {
        float best = 1e9f; for (int e = 0; e < 2; e++) for (int f = 0; f < 2; f++) { float z = e == 1 ? s.zBack : s.zBack + s.length, zo = f == 1 ? o.s.zBack : o.s.zBack + o.s.length; float dx = wx(0, -.1f, z) - o.wx(0, -.1f, zo), dz = wz(0, -.1f, z) - o.wz(0, -.1f, zo), d = dx * dx + dz * dz + (f == 1 ? 6 : 0); if (d < best) { best = d; winchRear = e == 1; rz_ = zo; } }
        anchored = false; roped = o; rx_ = 0; ry_ = -.1f; winchOn = true; anchor(); ropeNow = ropeLen(); ropeL = Math.max(3.2f, ropeNow + .2f); ropeF = 0;
    }
    private void anchor() { if (roped != null) { ax = roped.wx(rx_, ry_, rz_); ay = roped.wy(rx_, ry_, rz_); az = roped.wz(rx_, ry_, rz_); } }
    public void unhook() { winchOn = false; roped = null; ropeF = 0; }

    public float hitchZ() { return s.zBack - .14f; } public static final float HY = -.24f;
    /** where the trailer's coupling is, seen from the trailer */
    public float tongueZ() { return s.zBack + s.length; }
    /** distance from our ball to the coupling of a trailer */
    public float gap(Vehicle t) { float dx = wx(0, HY, hitchZ()) - t.wx(0, HY + .16f, t.tongueZ()), dz = wz(0, HY, hitchZ()) - t.wz(0, HY + .16f, t.tongueZ()); return (float) Math.sqrt(dx * dx + dz * dz); }
    public void couple(Vehicle t) { trailer = t; join = gap(t); t.handbrake = false; }
    private void hitch() {
        Vehicle t = trailer; if (t == null) return; float ax = wx(0, HY, hitchZ()), ay = wy(0, HY, hitchZ()), az = wz(0, HY, hitchZ()), bx = t.wx(0, HY + .16f, t.tongueZ()), by = t.wy(0, HY + .16f, t.tongueZ()), bz = t.wz(0, HY + .16f, t.tongueZ());
        velAt(ax, ay, az, va); t.velAt(bx, by, bz, vb); join = Math.max(0, join - 1.2f * DT); float dx = bx - ax, dy = by - ay, dz = bz - az, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6f, e = Math.max(0, d - join) / d; float so = Math.min(1, s.mass / 2000), k = 4.2e5f * so, c = 9500 * so; float fx = dx * e * k + (vb[0] - va[0]) * c, fy = dy * e * k + (vb[1] - va[1]) * c * .5f, fz = dz * e * k + (vb[2] - va[2]) * c; float f = (float) Math.sqrt(fx * fx + fy * fy + fz * fz), mx = 9e4f; if (join > .02f) mx = 2.2e4f; if (f > mx) { f = mx / f; fx *= f; fy *= f; fz *= f; }
        t.brake = handbrake ? 1 : brake * .8f;                              // the trailer brakes along, so it doesn't push the car round
        if (t.s.push > 0 && drive == L4 && throttle > .1f && gearMode != 0 && Math.abs(speed()) < 6) { float g = throttle * gearMode * (t.s.mass + t.cargo) * 9.81f * (t.s.push * Math.max(0, t.m[7] * gearMode) + .06f * (1 - Math.abs(speed()) / 6)); t.ext(t.m[6] * g, t.m[7] * g, t.m[8] * g, t.p[0], t.p[1], t.p[2]); }      // helper motors in the hubs of the heavy trailers, in low range
        t.tug = .3f; force(fx, fy, fz, ax, ay, az); t.ext(-fx, -fy, -fz, bx, by, bz);
    }
    /** two bodies can't share a place */
    static void bump(Vehicle a, Vehicle b) { float dx = a.p[0] - b.p[0], dz = a.p[2] - b.p[2], r = (a.s.length + b.s.length) * .5f + 1.2f; if (dx * dx + dz * dz > r * r) return; a.poke(b); b.poke(a); }
    private void poke(Vehicle o) {
        float zf = o.s.zBack + o.s.length - (o.passiveTrailer() ? 1.35f : 0), hw = o.s.width / 2; for (int i = 24; i < s.pts.length; i += 3) { float x = wx(s.pts[i], s.pts[i + 1], s.pts[i + 2]), y = wy(s.pts[i], s.pts[i + 1], s.pts[i + 2]), z = wz(s.pts[i], s.pts[i + 1], s.pts[i + 2]); float ex = x - o.p[0], ey = y - o.p[1], ez = z - o.p[2]; float lx = ex * o.m[0] + ey * o.m[1] + ez * o.m[2], ly = ex * o.m[3] + ey * o.m[4] + ez * o.m[5], lz = ex * o.m[6] + ey * o.m[7] + ez * o.m[8]; if (Math.abs(lx) > hw || lz > zf || lz < o.s.zBack || ly < o.s.belly || ly > o.s.height - .7f) continue;
            float a = hw - Math.abs(lx), b = Math.min(zf - lz, lz - o.s.zBack), nx, nz, pen; if (a < b) { nx = lx > 0 ? 1 : -1; nz = 0; pen = a; } else { nx = 0; nz = zf - lz < lz - o.s.zBack ? 1 : -1; pen = b; } float wxn = o.m[0] * nx + o.m[6] * nz, wyn = o.m[1] * nx + o.m[7] * nz, wzn = o.m[2] * nx + o.m[8] * nz; velAt(x, y, z, va); o.velAt(x, y, z, vb); float vn = (va[0] - vb[0]) * wxn + (va[1] - vb[1]) * wyn + (va[2] - vb[2]) * wzn, mm = Math.min(s.mass, o.s.mass), f = mm * 130 * Math.min(pen, .35f) - mm * 4 * Math.min(0, vn); ext(wxn * f, wyn * f, wzn * f, x, y, z); o.ext(-wxn * f, -wyn * f, -wzn * f, x, y, z); if (vn < -1.2f) { bang(-vn * .8f, x, y, z); o.bang(-vn * .8f, x, y, z); } }
    }
    boolean passiveTrailer() { return passive && s.id.startsWith("tr"); }

    private void winch(float dt) {
        if (!winchOn) { ropeF = 0; return; } anchor();
        float oz = ropeZ(), x = wx(0, -.05f, oz), y = wy(0, -.05f, oz), z = wz(0, -.05f, oz), dx = ax - x, dy = ay - y, dz = az - z, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        ropeNow = d; dx /= d; dy /= d; dz /= d;
        float rx = x - p[0], ry = y - p[1], rz = z - p[2], vx = v[0] + om[1] * rz - om[2] * ry, vy = v[1] + om[2] * rx - om[0] * rz, vz = v[2] + om[0] * ry - om[1] * rx, vr = vx * dx + vy * dy + vz * dz; if (roped != null) { roped.velAt(ax, ay, az, vb); vr -= vb[0] * dx + vb[1] * dy + vb[2] * dz; }
        float ext = d - ropeL, f = 0, most = s.winchN * (anchored ? .7f : 1);
        if (ext > 0) f = Math.max(0, s.mass * 38f * ext - s.mass * 2.2f * vr);
        if (winchCmd > 0 && ropeL > 1.6f) { if (f < most) ropeL -= s.winchV * (1 - .55f * f / most) * dt; if (ropeL > d + .1f) ropeL -= 2.5f * dt; }
        if (winchCmd < 0) ropeL = Math.min(s.rope + 2, ropeL + 1.5f * dt);
        if (f > most * 1.25f) { ropeL += (f - most * 1.25f) / (s.mass * 38f) * .2f; f = most * 1.25f; }    // the drum slips before it breaks
        ropeF = f; if (f > 0) { force(dx * f, dy * f, dz * f, x, y, z); if (roped != null) { if (f > 300) roped.tug = .3f; roped.ext(-dx * f, -dy * f, -dz * f, ax, ay, az); } }
    }
    private void water(float dt) {
        hullWater = 0; float wy0 = w.waterAt(p[0], p[2]); if (wy0 < p[1] + s.belly - 1.5f || World.b(w.ice, p[0], p[2]) > .3f) { flood = Math.max(0, flood - dt * .3f); return; }
        float hw = s.width * .4f, zs = s.length / 4; int n = 0;
        for (int a = 0; a < 4; a++) for (int b = -1; b <= 1; b += 2) {
            float lz = s.zBack + zs * (a + .5f), x = wx(b * hw, s.belly, lz), y = wy(b * hw, s.belly, lz), z = wz(b * hw, s.belly, lz), d = w.waterAt(x, z) - y;
            if (d <= 0) continue;
            float up = 9810 * s.length * s.width / 8 * Math.min(d, .9f) * .42f, rx = x - p[0], ry = y - p[1], rz = z - p[2], vx = v[0] + om[1] * rz - om[2] * ry, vy = v[1] + om[2] * rx - om[0] * rz, vz = v[2] + om[0] * ry - om[1] * rx;
            float sp = (float) Math.sqrt(vx * vx + vz * vz), k = 130 * Math.min(d, .8f) * (1 + sp);
            force(-vx * k, up - vy * 900 * Math.min(1, d * 3), -vz * k, x, y, z); hullWater = Math.max(hullWater, d);
        }
        float iy = wy(0, s.intakeY, s.zFront), ix_ = wx(0, 0, s.zFront), iz_ = wz(0, 0, s.zFront);
        if (iy < w.waterAt(ix_, iz_)) flood += dt * .7f; else flood = Math.max(0, flood - dt * .3f);
    }
}

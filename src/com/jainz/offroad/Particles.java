package com.jainz.offroad;
import java.util.Random;
/** Snow spray, mud, splashes and exhaust. */
final class Particles {
    static final int MAX = 1400, SZ = 18; final float[] a = new float[MAX * SZ]; int n; final Random r = new Random(9); final World w;
    Particles(World w) { this.w = w; }
    /** how many clouds may hang in the air, set from the picture quality; 0 = none */ int most = 0; private int clouds;
    /** road dust on the lower half of the player's car, 0..1, and its colour */ float dusty; final float[] dustCol = {.36f, .29f, .20f};
    /** soft puffs have kind 0, solid bits kind 1, clouds of dust and smoke kind 2 */
    void add(float x, float y, float z, float vx, float vy, float vz, float size, float grow, float life, float cr, float cg, float cb, float alpha, float kind) {
        int i = n < MAX ? n++ : r.nextInt(MAX); int k = i * SZ; if (a[k + 14] > 1.5f && a[k + 8] > 0) clouds--; if (kind > 1.5f) clouds++; a[k] = x; a[k + 1] = y; a[k + 2] = z; a[k + 3] = vx; a[k + 4] = vy; a[k + 5] = vz; a[k + 6] = size; a[k + 7] = grow; a[k + 8] = life; a[k + 9] = life; a[k + 10] = cr; a[k + 11] = cg; a[k + 12] = cb; a[k + 13] = alpha; a[k + 14] = kind; a[k + 15] = y - .1f; a[k + 16] = a[k + 17] = 0; if (kind != 1) { float g = w.base(x, z); a[k + 15] = g; a[k + 16] = Math.max(-1, Math.min(1, w.base(x + 1, z) - g)); a[k + 17] = Math.max(-1, Math.min(1, w.base(x, z + 1) - g)); }
    }
    void step(float dt) {
        for (int i = 0; i < n; i++) {
            int k = i * SZ; a[k + 8] -= dt;
            if (a[k + 8] <= 0) { if (a[k + 14] > 1.5f) clouds--; n--; if (i < n) System.arraycopy(a, n * SZ, a, k, SZ); a[n * SZ + 8] = 0; i--; continue; }
            boolean cloud = a[k + 14] > 1.5f, solid = a[k + 14] > .5f && !cloud; float drag = solid ? .5f : cloud ? 1.5f : 2.6f; a[k + 3] -= a[k + 3] * drag * dt; a[k + 5] -= a[k + 5] * drag * dt; a[k + 4] -= (solid ? 9.8f : cloud ? .12f : 1.1f) * dt + a[k + 4] * drag * dt;
            if (!solid) { a[k + 3] += .5f * dt; }
            a[k] += a[k + 3] * dt; a[k + 1] += a[k + 4] * dt; a[k + 2] += a[k + 5] * dt; a[k + 6] += a[k + 7] * dt;
            float g = w.base(a[k], a[k + 2]); if (!solid) a[k + 15] = g; if (a[k + 1] < g + .02f) { if (solid) a[k + 8] = Math.min(a[k + 8], .05f); a[k + 1] = g + .02f; a[k + 4] = Math.abs(a[k + 4]) * .1f; a[k + 3] *= .7f; a[k + 5] *= .7f; }
        }
    }
    private float g() { return (float) r.nextGaussian(); }
    private final float[] acc = new float[8];
    private float dry, tar, stone, sand; private final float[] col = new float[3];
    private void look(Vehicle v, int i, float x, float z) {
        tar = World.b(w.tar, x, z); sand = v.wheelSand[i] * (1 - v.wheelMud[i]); stone = Math.max(0, v.wheelTar[i] - tar) * (1 - sand); dry = (1 - Math.min(1, v.wheelMud[i] * 1.6f)) * (1 - Math.min(1, v.wheelSnow[i] * 3)) * (1 - v.wheelIce[i]) * (1 - Math.min(1, w.rainWet * 2.2f)) * (v.wheelWater[i] > .02f ? 0 : 1); float green = World.b(w.grass, x, z) * (1 - stone), d = Math.max(0, 1 - sand - stone); dry *= 1 - .75f * green * d;
        col[0] = .62f * sand + .43f * stone + .36f * d; col[1] = .50f * sand + .385f * stone + .285f * d; col[2] = .345f * sand + .32f * stone + .20f * d;
    }
    /** road dust settles on the player's car slowly; rain, water and snow take it off */
    private void soil(Vehicle v, float fwd, float dt) {
        if (v.passive || Math.abs(fwd) < 1.5f && w.rainWet < .2f && v.wheelWater[2] < .05f) return; look(v, 2, v.cx[2], v.cz[2]); float sp = Math.min(22, Math.abs(fwd)), on = dry * (1 - .93f * tar);
        dusty += on * sp * dt * .0011f * (1 - dusty); dusty -= dusty * dt * (w.rainWet * .09f + Math.min(.6f, v.wheelWater[2] * 1.2f) + v.wheelSnow[2] * .01f); for (int k = 0; k < 3; k++) dustCol[k] += (col[k] * .85f - dustCol[k]) * Math.min(1, on * sp * dt * .004f);
    }
    /** clouds behind the wheels: sand and dry earth by speed, smoke from tyres that slide on tarmac, spray off a wet road */
    private void dust(Vehicle v, int i, float fwd, float sl, float ws, float side, float x, float y, float z, float dir, float fx, float fz, float lx, float lz, float dt) {
        if (most == 0) return; float as = Math.abs(sl), sp = Math.abs(fwd); if (sp + ws < 1) return; look(v, i, x, z); float loose = dry * (1 - tar), back = i > 1 ? 1 : .45f;
        float rate = loose * (sand * 1.0f + stone * .85f + (1 - Math.min(1, sand + stone)) * .75f) * (Math.max(0, sp - 2) * .8f + as * 2.6f + side * 3) * back; rate = Math.min(20, rate);
        if (clouds < most && r.nextFloat() < rate * dt) { float s = r.nextFloat() - .5f, k = Math.min(1, (sp + as * 2) / 16), b = .85f + .3f * r.nextFloat(); add(x + lx * s * .4f + fx * dir * .3f, y + .10f, z + lz * s * .4f + fz * dir * .3f, fx * (fwd * .28f + dir * as * .35f) + lx * s * 1.4f + g() * .3f, .35f + .9f * k * r.nextFloat(), fz * (fwd * .28f + dir * as * .35f) + lz * s * 1.4f + g() * .3f, .22f + .16f * r.nextFloat(), .55f + .85f * k, 1.4f + 1.6f * r.nextFloat(), col[0] * b, col[1] * b, col[2] * b, (.13f + .20f * k) * (.6f + .4f * loose), 2); }
        if (loose * (stone + sand * .8f) > .3f && as > 1.2f) { int c = (int) (Math.min(24, as * 5) * dt + r.nextFloat()); for (int j = 0; j < c; j++) { float q = .25f + .45f * r.nextFloat(); add(x + fx * dir * .2f, y + .06f, z + fz * dir * .2f, fx * (dir * as * q + fwd * .6f) + g() * .5f, .7f + as * .32f * r.nextFloat(), fz * (dir * as * q + fwd * .6f) + g() * .5f, .007f + .014f * r.nextFloat() * r.nextFloat(), 0, 1, col[0] * .55f, col[1] * .55f, col[2] * .55f, 1, 1); } }
        float slide = Math.max(0, side - 1.8f) + Math.max(0, as - 2.2f); if (tar > .5f && slide > 0 && w.rainWet < .3f && clouds < most && r.nextFloat() < Math.min(26, slide * 9) * dt) { float c = .62f + .12f * r.nextFloat(); add(x + g() * .06f, y + .06f, z + g() * .06f, v.v[0] * .25f + g() * .3f, .35f + .3f * r.nextFloat(), v.v[2] * .25f + g() * .3f, .14f, .75f, 1.1f + r.nextFloat(), c, c, c * 1.02f, Math.min(.30f, .10f + slide * .04f), 2); }
        float spray = w.rainWet * Math.max(tar, stone * .6f) * (1 - Math.min(1, v.wheelSnow[i] * 3)); if (spray > .25f && sp > 5 && clouds < most && r.nextFloat() < Math.min(22, (sp - 4) * 1.6f) * spray * back * dt) { float s = r.nextFloat() - .5f; add(x + lx * s * .3f, y + .1f, z + lz * s * .3f, fx * fwd * .45f + lx * s * 1.6f + g() * .3f, .7f + sp * .05f * r.nextFloat(), fz * fwd * .45f + lz * s * 1.6f + g() * .3f, .16f, .95f, .6f + .5f * r.nextFloat(), .62f, .66f, .70f, .12f + Math.min(.10f, sp * .005f), 2); }
    }
    /** sparks off a steel rail, dust and chips off wood and concrete */
    private void rub(Vehicle v, float dt) { if (v.rub < 1.5f) return; float k = Math.min(1, v.rub / 14); if (r.nextFloat() < dt * (v.dusty ? 40 : 90) * (.3f + k)) { float x = v.rubX + g() * .1f, y = v.rubY + g() * .08f, z = v.rubZ + g() * .1f; if (v.dusty) add(x, y, z, v.v[0] * .35f + g() * .4f, .5f, v.v[2] * .35f + g() * .4f, .10f, .7f, .9f, .55f, .52f, .47f, .30f, 0); else add(x, y, z, v.v[0] * .7f + g() * 1.6f, 1.2f + g(), v.v[2] * .7f + g() * 1.6f, .018f, 0, .25f + .35f * r.nextFloat(), 6f, 3.1f, .9f, 1, 1); } }
    /** thrown up by the tyres */
    void wheels(Vehicle v, float dt) {
        float fwd = v.speed(); rub(v, dt); if (v.touch[0] || v.touch[1]) soil(v, fwd, dt);
        for (int i = 0; i < 4; i++) {
            if (!v.touch[i]) continue;
            float sl = v.slip[i], as = Math.abs(sl), ws = Math.abs(v.spin[i] * v.s.R), side = Math.abs(v.latSlip[i]);
            float x = v.cx[i], y = v.cy[i], z = v.cz[i], dir = v.spin[i] >= 0 ? -1 : 1; float fx = v.m[6], fz = v.m[8], lx = v.m[0], lz = v.m[2];
            if (v.wheelWater[i] > .03f) {
                acc[i] += (ws * 5 + 1) * Math.min(1, v.wheelWater[i] * 4) * dt * 8; while (acc[i] > 1) { acc[i]--; float s = (r.nextFloat() - .5f) * 2; add(x + lx * s * .2f, w.waterAt(x, z) + .02f, z + lz * s * .2f, lx * s * ws * .35f + fx * (dir * ws * .15f + fwd * .3f) + g() * .4f, .6f + ws * .28f * r.nextFloat(), lz * s * ws * .35f + fz * (dir * ws * .15f + fwd * .3f) + g() * .4f, .06f + .07f * r.nextFloat(), .35f, .55f + .3f * r.nextFloat(), .55f, .52f, .47f, .42f, 0); }
            }
            dust(v, i, fwd, sl, ws, side, x, y, z, dir, fx, fz, lx, lz, dt);
            float snow = v.wheelSnow[i] * (1 - v.wheelIce[i] * .6f), mud = v.wheelMud[i]; float work = as * .9f + side * 1.1f + Math.max(0, ws - 2.5f) * .22f + v.dug[i] * 60;
            if (snow > .1f && work > .25f) {
                acc[4 + i % 2] += 0; float rate = Math.min(90, work * 26) * snow * dt; int k = (int) (rate + r.nextFloat());
                for (int j = 0; j < k; j++) { float s = (r.nextFloat() - .5f), up = .5f + as * .23f * r.nextFloat() + ws * .06f; add(x + lx * s * .3f + fx * dir * .15f, y + .06f, z + lz * s * .3f + fz * dir * .15f, fx * (dir * as * .42f + fwd * .35f) * r.nextFloat() + lx * (s * 1.6f - Math.signum(v.latSlip[i]) * side * -.35f) + g() * .25f, up, fz * (dir * as * .42f + fwd * .35f) * r.nextFloat() + lz * (s * 1.6f + Math.signum(v.latSlip[i]) * side * .35f) + g() * .25f, .07f + .10f * r.nextFloat(), .55f + ws * .035f, .7f + .8f * r.nextFloat(), .90f, .93f, .98f, .30f, 0); }
                if (as > 1.5f) { int c = (int) (Math.min(40, as * 8) * dt * snow + r.nextFloat()); for (int j = 0; j < c; j++) add(x + fx * dir * .2f, y + .08f, z + fz * dir * .2f, fx * (dir * as * (.35f + .4f * r.nextFloat()) + fwd * .5f) + g() * .5f, 1 + as * .32f * r.nextFloat(), fz * (dir * as * (.35f + .4f * r.nextFloat()) + fwd * .5f) + g() * .5f, .018f + .03f * r.nextFloat() * r.nextFloat(), 0, 1.2f, .88f, .91f, .97f, 1, 1); }
            }
            if (mud > .25f && as + ws * .15f > 1) {
                int c = (int) (Math.min(70, as * 13 + ws * 2) * dt * mud + r.nextFloat()); for (int j = 0; j < c; j++) { float q = .30f + .5f * r.nextFloat(); add(x + fx * dir * .22f + lx * g() * .07f, y + .12f, z + fz * dir * .22f + lz * g() * .07f, fx * (dir * as * q + fwd * .6f) + g() * .45f, .9f + as * .42f * r.nextFloat(), fz * (dir * as * q + fwd * .6f) + g() * .45f, .012f + .045f * r.nextFloat() * r.nextFloat(), 0, 1.4f, .10f, .065f, .038f, 1, 1); }
                if (r.nextFloat() < dt * as * 5 * mud) add(x, y + .1f, z, fx * dir * as * .25f + g() * .3f, .7f, fz * dir * as * .25f + g() * .3f, .12f, .5f, .5f, .13f, .09f, .055f, .28f, 0);
            }
        }
        float load = v.engineOn ? .12f + v.thrEff * (v.rpm / 4000f) : 0; float ex = v.s.width * .32f; if (r.nextFloat() < dt * (9 + 30 * load)) { float px = v.wx(ex, v.s.belly + .02f, v.s.zBack), py = v.wy(ex, v.s.belly + .02f, v.s.zBack), pz = v.wz(ex, v.s.belly + .02f, v.s.zBack); float dk = .55f - .35f * Math.min(1, load) - .15f * v.damage; add(px, py, pz, v.v[0] * .5f - v.m[6] * (1 + load * 2) + g() * .1f, .35f, v.v[2] * .5f - v.m[8] * (1 + load * 2) + g() * .1f, .05f, .55f, 1.1f, dk, dk, dk * 1.03f, .10f + .13f * load, 0); }
        if (v.brakeHeat > .9f) for (int i = 0; i < 2; i++) if (r.nextFloat() < dt * 14 * Math.min(1, v.brakeHeat - .7f)) add(v.cx[i], v.cy[i] + v.s.R, v.cz[i], v.v[0] * .6f + g() * .15f, .5f, v.v[2] * .6f + g() * .15f, .06f, .5f, 1.3f, .62f, .62f, .64f, .22f, 0);       // hot brakes smoke
        if (v.damage > .55f && r.nextFloat() < dt * 25 * v.damage) add(v.wx(g() * .3f, v.s.bonnetY - .05f, v.s.zFront + .2f), v.wy(0, v.s.bonnetY - .05f, v.s.zFront + .2f), v.wz(g() * .3f, 0, v.s.zFront + .2f), v.v[0] * .7f, .8f, v.v[2] * .7f, .10f, .6f, 1.5f, .35f, .35f, .37f, .25f, 0);
    }
}

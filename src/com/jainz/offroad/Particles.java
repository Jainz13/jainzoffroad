package com.jainz.offroad;
import java.util.Random;
/** Snow spray, mud, splashes and exhaust. */
final class Particles {
    static final int MAX = 1400; final float[] a = new float[MAX * 16]; int n; final Random r = new Random(9); final World w;
    Particles(World w) { this.w = w; }
    /** soft puffs have kind 0, solid bits kind 1 */
    void add(float x, float y, float z, float vx, float vy, float vz, float size, float grow, float life, float cr, float cg, float cb, float alpha, float kind) {
        int i = n < MAX ? n++ : r.nextInt(MAX); int k = i * 16; a[k] = x; a[k + 1] = y; a[k + 2] = z; a[k + 3] = vx; a[k + 4] = vy; a[k + 5] = vz; a[k + 6] = size; a[k + 7] = grow; a[k + 8] = life; a[k + 9] = life; a[k + 10] = cr; a[k + 11] = cg; a[k + 12] = cb; a[k + 13] = alpha; a[k + 14] = kind;
    }
    void step(float dt) {
        for (int i = 0; i < n; i++) {
            int k = i * 16; a[k + 8] -= dt;
            if (a[k + 8] <= 0) { n--; if (i < n) System.arraycopy(a, n * 16, a, k, 16); i--; continue; }
            boolean solid = a[k + 14] > .5f; float drag = solid ? .5f : 2.6f; a[k + 3] -= a[k + 3] * drag * dt; a[k + 5] -= a[k + 5] * drag * dt; a[k + 4] -= (solid ? 9.8f : 1.1f) * dt + a[k + 4] * drag * dt;
            if (!solid) { a[k + 3] += .5f * dt; }
            a[k] += a[k + 3] * dt; a[k + 1] += a[k + 4] * dt; a[k + 2] += a[k + 5] * dt; a[k + 6] += a[k + 7] * dt;
            float g = w.base(a[k], a[k + 2]); if (a[k + 1] < g + .02f) { if (solid) a[k + 8] = Math.min(a[k + 8], .05f); a[k + 1] = g + .02f; a[k + 4] = Math.abs(a[k + 4]) * .1f; a[k + 3] *= .7f; a[k + 5] *= .7f; }
        }
    }
    private float g() { return (float) r.nextGaussian(); }
    private final float[] acc = new float[8];
    /** sparks off a steel rail, dust and chips off wood and concrete */
    private void rub(Vehicle v, float dt) { if (v.rub < 1.5f) return; float k = Math.min(1, v.rub / 14); if (r.nextFloat() < dt * (v.dusty ? 40 : 90) * (.3f + k)) { float x = v.rubX + g() * .1f, y = v.rubY + g() * .08f, z = v.rubZ + g() * .1f; if (v.dusty) add(x, y, z, v.v[0] * .35f + g() * .4f, .5f, v.v[2] * .35f + g() * .4f, .10f, .7f, .9f, .55f, .52f, .47f, .30f, 0); else add(x, y, z, v.v[0] * .7f + g() * 1.6f, 1.2f + g(), v.v[2] * .7f + g() * 1.6f, .018f, 0, .25f + .35f * r.nextFloat(), 6f, 3.1f, .9f, 1, 1); } }
    /** thrown up by the tyres */
    void wheels(Vehicle v, float dt) {
        float fwd = v.speed(); rub(v, dt);
        for (int i = 0; i < 4; i++) {
            if (!v.touch[i]) continue;
            float sl = v.slip[i], as = Math.abs(sl), ws = Math.abs(v.spin[i] * v.s.R), side = Math.abs(v.latSlip[i]);
            float x = v.cx[i], y = v.cy[i], z = v.cz[i], dir = v.spin[i] >= 0 ? -1 : 1; float fx = v.m[6], fz = v.m[8], lx = v.m[0], lz = v.m[2];
            if (v.wheelWater[i] > .03f) {
                acc[i] += (ws * 5 + 1) * Math.min(1, v.wheelWater[i] * 4) * dt * 8; while (acc[i] > 1) { acc[i]--; float s = (r.nextFloat() - .5f) * 2; add(x + lx * s * .2f, w.waterAt(x, z) + .02f, z + lz * s * .2f, lx * s * ws * .35f + fx * (dir * ws * .15f + fwd * .3f) + g() * .4f, .6f + ws * .28f * r.nextFloat(), lz * s * ws * .35f + fz * (dir * ws * .15f + fwd * .3f) + g() * .4f, .06f + .07f * r.nextFloat(), .35f, .55f + .3f * r.nextFloat(), .55f, .52f, .47f, .42f, 0); }
            }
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

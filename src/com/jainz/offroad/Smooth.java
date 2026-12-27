package com.jainz.offroad;
import java.util.List;
/** The car moves in steps of 1/240 second, pictures come when the screen wants them, and the two never fit exactly. Every picture therefore shows all vehicles between their last two steps, at most 4 ms ago.
 *  show() puts them there, back() returns them to exactly where the physics left them, so the drive is the same at 30, 60 and 120. */
final class Smooth {
    private static final int N = 16; private static final class One { Vehicle v; final float[] a = new float[N], b = new float[N], m = new float[9]; boolean on; }
    private One[] one = new One[0]; private int n;
    private static void read(Vehicle v, float[] s) { for (int k = 0; k < 3; k++) s[k] = v.p[k]; for (int k = 0; k < 4; k++) { s[3 + k] = v.q[k]; s[7 + k] = v.sus[k]; s[11 + k] = v.roll[k]; } s[15] = v.steer; }
    private static void write(Vehicle v, float[] s) { for (int k = 0; k < 3; k++) v.p[k] = s[k]; for (int k = 0; k < 4; k++) { v.q[k] = s[3 + k]; v.sus[k] = s[7 + k]; v.roll[k] = s[11 + k]; } v.steer = s[15]; }
    /** just before the last step of a picture */
    void keep(List<Vehicle> all) { n = all.size(); if (one.length < n) { One[] o = new One[n + 4]; for (int i = 0; i < o.length; i++) o[i] = i < one.length ? one[i] : new One(); one = o; } for (int i = 0; i < n; i++) { one[i].v = all.get(i); read(one[i].v, one[i].a); } }
    private final float[] s = new float[N];
    /** f: 0 at the step before, 1 at the last one. A vehicle that was put somewhere else since then stays there */
    void show(float f) {
        back(); f = Math.max(0, Math.min(1, f)); for (int i = 0; i < n; i++) {
            One o = one[i]; Vehicle v = o.v; read(v, o.b); if (Math.abs(o.b[0] - o.a[0]) + Math.abs(o.b[1] - o.a[1]) + Math.abs(o.b[2] - o.a[2]) > 1.2f) continue; System.arraycopy(v.m, 0, o.m, 0, 9); o.on = true;
            float dot = 0; for (int k = 3; k < 7; k++) dot += o.a[k] * o.b[k]; for (int k = 0; k < N; k++) { float a = k > 2 && k < 7 && dot < 0 ? -o.a[k] : o.a[k], d = o.b[k] - a; s[k] = k > 10 && k < 15 && Math.abs(d) > 2 ? o.b[k] : a + d * f; } write(v, s); v.mat();
        }
    }
    void back() { for (int i = 0; i < n; i++) if (one[i].on) { one[i].on = false; write(one[i].v, one[i].b); System.arraycopy(one[i].m, 0, one[i].v.m, 0, 9); } }
    /** x runs after something that goes evenly from t0 to t1 in dt seconds: the same path at every frame rate, 1/r seconds behind */
    static float follow(float x, float t0, float t1, float r, float dt) { if (dt <= 0) return x; float lag = (t1 - t0) / dt / r; return t1 - lag + (x - t0 + lag) * (float) Math.exp(-r * dt); }
}

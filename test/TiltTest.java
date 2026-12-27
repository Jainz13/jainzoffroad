package com.jainz.offroad;
/** steering by tilting the phone: both ways of holding it, dead zone, full lock, centre, lying flat */
public class TiltTest {
    static int bad; static void is(String n, float got, float want, float tol) { boolean ok = Math.abs(got - want) <= tol; if (!ok) bad++; System.out.printf("%s %s: %.3f, expected %.3f%n", ok ? "ok  " : "FAIL", n, got, want); }
    /** attitude of a phone whose picture is turned t quarter turns, leaned back by lean and turned like a wheel by deg to the right */
    static float[] hold(int t, double lean, double deg) { double[] q = {0, 0, 0, 1}; q = mul(q, ax(0, 90 - lean)); q = mul(q, ax(2, -deg)); q = mul(q, ax(2, t * 90)); return new float[]{(float) q[0], (float) q[1], (float) q[2], (float) q[3]}; }
    static double[] ax(int i, double d) { double[] q = new double[4]; q[i] = Math.sin(Math.toRadians(d) / 2); q[3] = Math.cos(Math.toRadians(d) / 2); return q; }
    static double[] mul(double[] a, double[] b) { return new double[]{a[3]*b[0]+a[0]*b[3]+a[1]*b[2]-a[2]*b[1], a[3]*b[1]-a[0]*b[2]+a[1]*b[3]+a[2]*b[0], a[3]*b[2]+a[0]*b[1]-a[1]*b[0]+a[2]*b[3], a[3]*b[3]-a[0]*b[0]-a[1]*b[1]-a[2]*b[2]}; }
    static void feed(TiltSteer s, int t, double lean, double from, double to, float secs) { int n = Math.max(1, (int) (secs * 100)); for (int i = 1; i <= n; i++) { float[] q = hold(t, lean, from + (to - from) * i / n); s.attitude(q[0], q[1], q[2], q[3], t, .01f); if (i % 2 == 0) s.step(.02f); } }
    public static void main(String[] a) {
        is("dead zone", TiltSteer.curve(1.9f, 1), 0, 0); is("full lock right", TiltSteer.curve(30, 1), 1, 1e-4f); is("full lock left", TiltSteer.curve(-35, 1), -1, 1e-4f); is("low needs more", TiltSteer.curve(30, 0), .615f, .05f); is("high needs less", TiltSteer.curve(20, 2), 1, 1e-4f);
        for (int t = 1; t <= 3; t += 2) for (int lean = 0; lean <= 80; lean += 40) { TiltSteer s = new TiltSteer(); feed(s, t, lean, 0, 0, .3f); String n = "turn " + t + " lean " + lean; is(n + " straight", s.step(.02f), 0, 0); feed(s, t, lean, 0, 20, .3f); feed(s, t, lean, 20, 20, .3f); is(n + " right 20", s.angle(), 20, .5f); feed(s, t, lean, 20, -40, .5f); feed(s, t, lean, -40, -40, .3f); is(n + " left 40", s.step(.02f), -1, 0); }
        TiltSteer s = new TiltSteer(); feed(s, 1, 90, 0, 0, .3f); feed(s, 1, 90, 0, 25, .4f); feed(s, 1, 90, 25, 25, .3f); is("flat on a table, right 25", s.angle(), 25, 1);
        s = new TiltSteer(); feed(s, 3, 30, 12, 12, .4f); is("starts crooked", s.step(.02f), 0, 0); feed(s, 3, 30, 12, 0, .3f); feed(s, 3, 30, 0, 0, .3f); is("then level", s.angle(), -12, .5f); s.centre(); feed(s, 3, 30, 0, 0, .3f); is("centre pressed", s.angle(), 0, .1f);
        s = new TiltSteer(); for (int i = 0; i < 20; i++) { s.gravity(9.81f, 0, 0, 1, .01f); s.step(.01f); } for (int i = 0; i < 60; i++) { s.gravity(9.81f * .866f, 9.81f * .5f, 0, 1, .01f); s.step(.01f); } is("gravity only, right 30", s.angle(), 30, .5f);
        s = new TiltSteer(); feed(s, 1, 20, 0, 0, .3f); feed(s, 1, 20, 0, 25, .15f); is("quick turn, lag in degrees", 25 - s.angle(), 0, 4); System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED"); System.exit(bad == 0 ? 0 : 1);
    }
}

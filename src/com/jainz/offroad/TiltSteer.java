package com.jainz.offroad;

/** Turns the phone's angle into steering, like a wheel held in both hands. Knows nothing of Android: MainActivity feeds it from the sensors, the desktop test makes angles up.
 *  Angles are in degrees, clockwise (to the right) is positive. Samples come from the sensor thread, step() from the drawing thread. */
public final class TiltSteer {
    static final float DEAD = 2; static final float[] FULL = {42, 30, 20}; static final String[] FEEL = {"Low", "Medium", "High"};
    int feel = 1; private float raw, mid, show, steer; private boolean have, fresh = true; private int turnedTo = -1; private final float[] q0 = new float[4]; private boolean haveQ; private float wait;

    /** which way is up, in the phone's own axes (what a gravity sensor or a phone at rest reports), and how the picture is turned: 0, 1, 2, 3 quarter turns as Android counts them */
    public synchronized void gravity(float x, float y, float z, int turn, float dt) { up(x, y, z, turn, 0, dt); }

    /** the phone's attitude as Android's rotation vector gives it: x, y, z, w. Also follows the turn when the phone lies nearly flat, where up says nothing */
    public synchronized void attitude(float x, float y, float z, float w, int turn, float dt) {
        float spin = 0; if (haveQ) { float d = q0[3] * z - q0[2] * w - q0[0] * y + q0[1] * x, c = q0[0] * x + q0[1] * y + q0[2] * z + q0[3] * w; if (c < 0) d = -d; spin = (float) -Math.toDegrees(2 * Math.asin(Math.max(-1, Math.min(1, d)))); }
        q0[0] = x; q0[1] = y; q0[2] = z; q0[3] = w; haveQ = true; up(2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y), turn, spin, dt);
    }
    private void up(float x, float y, float z, int turn, float spin, float dt) {
        float l = (float) Math.sqrt(x * x + y * y + z * z); if (!(l > .1f)) return; float sx = turn == 1 ? -y : turn == 2 ? -x : turn == 3 ? y : x, sy = turn == 1 ? x : turn == 2 ? -y : turn == 3 ? -x : y, flat = (float) Math.sqrt(sx * sx + sy * sy) / l;
        float a = (float) Math.toDegrees(Math.atan2(-sx, sy)); if (!have || turn != turnedTo) { raw = flat > .12f ? a : 0; have = true; turnedTo = turn; return; }
        float trust = Math.max(0, Math.min(1, (flat - .15f) / .25f)); raw = wrap(raw + spin); raw = wrap(raw + wrap(a - raw) * trust * Math.min(1, dt / .10f));
    }
    /** the angle held now becomes straight ahead */
    public synchronized void centre() { fresh = true; wait = 0; }
    /** the sensor was switched off or on: keep the centre, forget the last sample */
    public synchronized void restart() { have = haveQ = false; }
    /** once a picture: where the wheels should point, -1 full left to 1 full right */
    public synchronized float step(float dt) {
        if (!have) return steer = 0; if (fresh) { mid = show = raw; steer = 0; if ((wait += dt) > .12f) fresh = false; return 0; }
        float d = wrap(raw - show); show = wrap(show + d * Math.min(1, dt * (14 + 6 * Math.abs(d)))); return steer = curve(wrap(show - mid), feel); // still hands: calm. Moving hands: no lag
    }
    public synchronized float angle() { return have && !fresh ? wrap(show - mid) : 0; }
    /** angle to steering: nothing within the dead zone, finer near the middle, full lock at FULL */
    public static float curve(float deg, int feel) { float s = Math.min(1, Math.max(0, Math.abs(deg) - DEAD) / (FULL[feel] - DEAD)); s *= .7f + .3f * s; return deg < 0 ? -s : s; }
    static float wrap(float d) { while (d > 180) d -= 360; while (d < -180) d += 360; return d; }
}

package com.jainz.blood;

/** What fingers, pad and sensors said since the last picture. Android's threads put it in, the drawing thread hands it to the game, in the same order. Nothing is made while playing. */
final class Post {
    static final int TOUCH = 0, AXIS = 1, KEY = 2, LEAN = 3; private static final int SIZE = 8, MOST = 1024 * SIZE;
    private float[] in = new float[MOST], out = new float[MOST]; private int n;
    void add(int kind, float a, float b) { add(kind, a, b, 0, 0, 0, 0, 0); }
    synchronized void add(int kind, float a, float b, float c, float d, float e, float f, float g) {
        if (n + SIZE > MOST) { if (kind != KEY && kind != TOUCH) return; n = 0; }       // never in play; but a key that is let go must not be lost
        float[] t = in; t[n] = kind; t[n + 1] = a; t[n + 2] = b; t[n + 3] = c; t[n + 4] = d; t[n + 5] = e; t[n + 6] = f; t[n + 7] = g; n += SIZE;
    }
    /** drawing thread. Without a game it is thrown away */
    void deliver(long game) {
        int m; float[] t; synchronized (this) { m = n; n = 0; t = in; in = out; out = t; } if (game == 0) return;
        for (int i = 0; i < m; i += SIZE) switch ((int) t[i]) {
            case TOUCH: Native.touch(game, (int) t[i + 1], (int) t[i + 2], t[i + 3], t[i + 4]); break;
            case AXIS: Native.axis(game, (int) t[i + 1], t[i + 2]); break;
            case KEY: Native.key(game, (int) t[i + 1], (int) t[i + 2]); break;
            default: Native.lean(game, (int) t[i + 1], t[i + 2], t[i + 3], t[i + 4], t[i + 5], (int) t[i + 6], t[i + 7]);
        }
    }
}

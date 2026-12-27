package com.jainz.offroad;
/** How many pictures a second: what the player chose, what the phone can take just now, and what it really gets. Knows nothing of Android, see Pacer there. */
final class Rate {
    static final int[] FPS = {30, 60, 120}; int pick = 1; volatile boolean warm; private float cool; float fps = 60, ms = 16.7f; private long from; private int n;
    static int near(int f) { return f < 45 ? 0 : f < 90 ? 1 : 2; }
    int chosen() { return FPS[pick]; }
    /** the aim while driving. fast: the screen beats 100 times a second or more, so it can also do 40 */
    int drive(Pace p, boolean fast) { int f = FPS[pick], low = fast ? 40 : 30; if (f <= 30) return 30; if (f == 120 && (warm || p.less > 0)) f = 60; return p.heat > 1 || p.less > (pick == 2 ? 1 : 0) ? low : f; }
    /** heat 0 to 2, secs since the last time. Goes down at once, and up again only after half a minute in the cool, so that it doesn't swing. True when the player should be told */
    boolean heat(int h, float secs) { if (h > 0) { cool = 0; boolean tell = !warm && pick == 2; warm = true; return tell; } if (warm && (cool += secs) > 30) warm = false; return false; }
    /** one picture more: counted by the clock, twice a second */
    void count(long ns) { if (from == 0 || ns - from > 3000000000L || ns < from) { from = ns; n = 0; return; } n++; if (ns - from >= 500000000L) { ms = (ns - from) / 1e6f / n; fps = 1000 / ms; from = ns; n = 0; } }
    String text(Renderer r) { return Math.round(fps) + " fps  " + Math.round(ms * 10) / 10f + " ms  " + r.W + "x" + r.H; }
}

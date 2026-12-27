package com.jainz.offroad;
/** What each picture setting switches on. */
final class Quality {
    String name; float scale; int shadow, taps, grid, reflect, vol, motion, grass, flakes, ao, bloom; float trees; /** metres up to which grass is thickest, where the last of it ends, and how dense it is */ float lush, meadow, dense; Quality grow(float a, float b, float d) { lush = a; meadow = b; dense = d; return this; }
    private static Quality q(String n, float s, int sh, int taps, int grid, int refl, int vol, int mot, int grass, int fl, int ao, float trees) { Quality q = new Quality(); q.name = n; q.scale = s; q.shadow = sh; q.taps = taps; q.grid = grid; q.reflect = refl; q.vol = vol; q.motion = mot; q.grass = grass; q.flakes = fl; q.ao = ao; q.bloom = 1; q.trees = trees; return q; }
    /** the least that still shows the game */
    static Quality safe() { return q("Safe", 540, 512, 1, 32, 0, 0, 0, 0, 0, 0, 22); }
    /** the same setting at another frame rate: a picture drawn twice as often gets half the time, so the costly extras go first. Motion blur isn't missed at 120 */
    Quality at(int fps) {
        if (fps == 60 || name.equals("Safe")) return this; if (fps < 60) return q(name, scale * 1.08f, shadow, taps, grid, reflect, vol, motion, grass, flakes, ao, trees).grow(lush, meadow, dense);
        return q(name, scale * .9f, shadow, Math.max(4, taps - 2), grid, reflect, Math.max(4, vol * 6 / 10), 0, grass * 6 / 10, flakes * 7 / 10, 0, trees).grow(lush * .85f, meadow * .9f, dense * .8f); }
    static Quality[] all() { return new Quality[]{
        q("Low", 720, 1024, 4, 48, 0, 6, 0, 0, 350, 0, 34).grow(25, 62, .30f),
        q("Medium", 900, 1536, 6, 64, 3, 9, 5, 1400, 700, 0, 48).grow(26, 110, .75f),
        q("High", 1080, 2048, 8, 80, 2, 14, 8, 2600, 1200, 1, 64).grow(33, 158, 1)}; }
}

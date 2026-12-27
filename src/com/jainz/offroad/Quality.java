package com.jainz.offroad;
/** What each picture setting switches on. */
final class Quality {
    String name; float scale; int shadow, taps, grid, reflect, vol, motion, grass, flakes, ao, bloom; float trees;
    private static Quality q(String n, float s, int sh, int taps, int grid, int refl, int vol, int mot, int grass, int fl, int ao, float trees) { Quality q = new Quality(); q.name = n; q.scale = s; q.shadow = sh; q.taps = taps; q.grid = grid; q.reflect = refl; q.vol = vol; q.motion = mot; q.grass = grass; q.flakes = fl; q.ao = ao; q.bloom = 1; q.trees = trees; return q; }
    /** the least that still shows the game */
    static Quality safe() { return q("Safe", 540, 512, 1, 32, 0, 0, 0, 0, 0, 0, 22); }
    static Quality[] all() { return new Quality[]{
        q("Low", 720, 1024, 4, 48, 0, 6, 0, 0, 350, 0, 34),
        q("Medium", 900, 1536, 6, 64, 3, 9, 5, 1400, 700, 0, 48),
        q("High", 1080, 2048, 8, 80, 2, 14, 8, 2600, 1200, 1, 64)}; }
}

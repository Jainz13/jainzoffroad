package com.jainz.offroad;

/** Grass, ferns, heather and flowers in fixed squares of land around the player. A square is planted once, long before it can be seen, and kept until it falls behind.
 *  Every plant has a rank from 0 to 1. It stands only where the grass is thicker than its rank, and grows out of nothing as the grass thickens, so none ever appears at full size. Plants lie in order of rank, so a far square is a short list. */
final class Meadow {
    static final int CELLS = 18, CAP = CELLS * CELLS, STEPS = 24, MAX = 22000; static final float SIDE = 16, C = SIDE / CELLS;
    private static final int DRY = 6, MEADOW = 12, SEDGE = 13, SNOWY = 14, FERN = 15, HEATHER = 16, FLOWERS = 17;   // pictures on the leaf sheet, counted across and down
    final World w; final float full, reach, dense; private final int G, top; private final float[] a; private final int[] key; private final short[] upTo; private final float[] lo, hi; private final int[] ring; private static final short[] ORDER = order();
    float clock = 10; int waiting, planted;
    /** what this frame draws: x, y, z, size, turn and picture and rank in one number, when it was planted. First those with three leaves, then those with two */
    final float[] out = new float[MAX * 6]; int near, all;

    /** full: metres up to which the grass is at its thickest; reach: where the last of it ends; dense: how many of the places in a square are used */
    Meadow(World w, float full, float reach, float dense) {
        top = Math.round(CAP * dense);
        this.w = w; this.full = full; this.reach = reach; this.dense = dense; G = (int) Math.ceil((reach + 24) / SIDE) * 2 + 1; a = new float[G * G * CAP * 6]; key = new int[G * G]; upTo = new short[G * G * (STEPS + 1)]; lo = new float[G * G]; hi = new float[G * G]; java.util.Arrays.fill(key, Integer.MIN_VALUE);
        final int h = G / 2; Integer[] o = new Integer[G * G]; for (int i = 0; i < o.length; i++) o[i] = i; java.util.Arrays.sort(o, new java.util.Comparator<Integer>() { public int compare(Integer p, Integer q) { return d(p) - d(q); } int d(int i) { int x = i % G - h, z = i / G - h; return x * x + z * z; } });
        int n = 0; int[] r = new int[o.length]; for (int i : o) { int x = i % G - h, z = i / G - h; if (Math.sqrt(x * x + z * z) * SIDE < reach + 24) r[n++] = i; } ring = java.util.Arrays.copyOf(r, n);
    }
    /** the cells of a square, each as far as can be from the ones before it, so thin grass is evenly thin */
    private static short[] order() {
        short[] o = new short[CAP]; float[] d = new float[CAP]; java.util.Arrays.fill(d, 1e9f); java.util.Random r = new java.util.Random(4); int at = r.nextInt(CAP);
        for (int k = 0; k < CAP; k++) { o[k] = (short) at; int ax = at % CELLS, az = at / CELLS; d[at] = -1; float best = -1; int bi = 0; for (int i = 0; i < CAP; i++) { if (d[i] < 0) continue; int x = Math.abs(i % CELLS - ax), z = Math.abs(i / CELLS - az); x = Math.min(x, CELLS - x); z = Math.min(z, CELLS - z); d[i] = Math.min(d[i], x * x + z * z); float v = d[i] + r.nextFloat() * .9f; if (v > best) { best = v; bi = i; } } at = bi; }
        return o;
    }
    /** how thick the grass is, the same sum as in grass.vert */
    float thick(float d) { float t = (d - reach * .62f) / (reach * .38f); t = t < 0 ? 0 : t > 1 ? 1 : t; float r = full / Math.max(d, 1); return r * (float) Math.sqrt(r) * (1 - t * t * (3 - 2 * t)); }
    /** how much of its height a plant has here */
    float up(float rank, float d) { float u = (thick(d) / rank - 1) * 1.3f, t = (d - reach * .62f) / (reach * .38f); u = u < 0 ? 0 : u > 1 ? 1 : u; t = t < 0 ? 0 : t > 1 ? 1 : t; return u * u * (3 - 2 * u) * Math.min(1, 2.5f * (1 - t * t * (3 - 2 * t))); }
    private static int id(int x, int z) { return z * 4096 + x; }
    private static int mod(int a, int b) { int m = a % b; return m < 0 ? m + b : m; }
    private int slot(int x, int z) { return mod(z, G) * G + mod(x, G); }

    /** plants what is missing, closest first: a little in every frame, or at once after a jump */
    void tend(float x, float z, float dt) {
        clock += Math.min(dt, .1f); int cx = (int) Math.floor(x / SIDE), cz = (int) Math.floor(z / SIDE), h = G / 2, miss = 0; for (int i : ring) { int tx = cx + i % G - h, tz = cz + i / G - h; if (key[slot(tx, tz)] != id(tx, tz)) miss++; }
        waiting = miss; if (miss == 0) return; boolean jump = miss > ring.length * 6 / 10; int most = jump ? ring.length : miss > ring.length / 5 ? 3 : 1;
        for (int i : ring) { int tx = cx + i % G - h, tz = cz + i / G - h, s = slot(tx, tz); if (key[s] == id(tx, tz)) continue; float x0 = tx * SIDE, z0 = tz * SIDE; if (!w.ready(x0, z0) || !w.ready(x0 + SIDE + 1, z0 + SIDE + 1)) continue; plant(tx, tz, s, jump ? -9 : clock); if (--most <= 0) return; }
    }
    private void plant(int tx, int tz, int s, float born) {
        key[s] = id(tx, tz); planted++; int o = s * CAP * 6, n = 0, e = s * (STEPS + 1), step = 0, sh = tx * 7919 ^ tz * 104729; sh ^= sh >>> 7; int sx = mod(sh, CELLS), sz = mod(sh / CELLS, CELLS); boolean flip = (sh & 64) != 0; float l = 1e9f, m = -1e9f;
        for (int k = 0; k < top; k++) {
            while (step < STEPS && k >= (step + 1) * top / STEPS) upTo[e + ++step] = (short) n;
            int c = ORDER[k], i = c % CELLS, j = c / CELLS; if (flip) { int t = i; i = j; j = t; } i = (i + sx) % CELLS; j = (j + sz) % CELLS; int b = tx * CELLS + i, q = tz * CELLS + j;
            int h = (q * 73856093) ^ (b * 19349663); h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15; if ((h & 15) > 13) continue; float x = (b + ((h >> 4 & 255) / 255f)) * C, z = (q + ((h >> 12 & 255) / 255f)) * C;
            if (World.b(w.tar, x, z) > .02f || World.b(w.ice, x, z) > .1f || World.b(w.packed, x, z) > .2f || World.b(w.rock, x, z) > .4f || World.b(w.sand, x, z) > .35f) continue; float snow = World.b(w.snow, x, z) * .75f, mud = World.b(w.mud, x, z), r = (h >> 20 & 255) / 255f;
            float dn = w.detNoise[((int) (z * 2) & 511) * 512 + ((int) (x * 2) & 511)], wood = w.plane(World.P_DENS, x, z), gg = World.b(w.grass, x, z), wt = World.b(w.thaw, x, z); if (dn < .05f + (mud > .3f ? -.2f : snow * .8f) - gg * .75f - wt * .5f - wood * .25f) continue; float y = w.base(x, z); if (y < w.waterAt(x, z) - .25f) continue;
            float pat = World.vn(x, z, 11, 31), pat2 = World.vn(x, z, 5, 32); int t = snow > .025f ? SNOWY : wt > .35f ? (pat2 > .3f ? DRY : SEDGE) : wood > .30f ? (pat > .1f ? FERN : pat < -.4f ? HEATHER : DRY) : y > 85 ? (pat > -.1f ? HEATHER : DRY) : gg > .3f ? (pat > .45f ? FLOWERS : pat > -.35f ? MEADOW : DRY) : pat > .3f ? HEATHER : DRY;
            float size = .5f + r * .7f; if (t == MEADOW || t == SEDGE) size *= 1.25f; else if (t == FERN) size *= 1.1f; else if (t == HEATHER) size *= .85f;
            int p = o + n++ * 6; a[p] = x; a[p + 1] = y; a[p + 2] = z; a[p + 3] = size; a[p + 4] = t + 32 * (h >>> 5 & 63) + .04f + .95f * (k + r) / top; a[p + 5] = born; l = Math.min(l, y); m = Math.max(m, y);
        }
        while (step < STEPS) upTo[e + ++step] = (short) n; upTo[e] = 0; lo[s] = l; hi[s] = m;
    }
    /** the plants this view needs, packed for one buffer */
    void gather(float[] planes, float x, float z) {
        int cx = (int) Math.floor(x / SIDE), cz = (int) Math.floor(z / SIDE), h = G / 2, n = 0; near = 0;
        for (int i : ring) { int tx = cx + i % G - h, tz = cz + i / G - h, s = slot(tx, tz); if (key[s] != id(tx, tz)) continue; int c = upTo[s * (STEPS + 1) + STEPS]; if (c == 0) continue; float x0 = tx * SIDE, z0 = tz * SIDE, dx = Math.max(0, Math.max(x0 - x, x - x0 - SIDE)), dz = Math.max(0, Math.max(z0 - z, z - z0 - SIDE)), d = (float) Math.sqrt(dx * dx + dz * dz); if (d >= reach) continue;
            if (!M4.sees(planes, x0 - 1, lo[s] - .3f, z0 - 1, x0 + SIDE + 1, hi[s] + 1.2f, z0 + SIDE + 1)) continue; float t = (thick(d) - .04f) / .95f; if (t <= 0) continue; int st = Math.min(STEPS, (int) (t * STEPS) + 1); c = Math.min(MAX - n, upTo[s * (STEPS + 1) + st]); 
            System.arraycopy(a, s * CAP * 6, out, n * 6, c * 6); n += c; if (d < THREE) near = n; if (n >= MAX) break; }
        all = n;
    }
    static final float THREE = 38;   // metres up to which a plant has its third leaf
}

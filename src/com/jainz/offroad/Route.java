package com.jainz.offroad;
import java.util.ArrayList; import java.util.PriorityQueue;
/** Finds the way along the roads. Distances to one target are worked out once, then asking is cheap. */
public final class Route {
    private final float[] nx, nz; private final int[][] to; private final int n; private float[] D, real; private final byte[] rk; /** part of a highway, or a point where another road is tied to it */ private final boolean[] fast; private int[] next; public float tx, tz; public boolean on;
    public Route(World w) {
        int c = 0; for (float[] r : w.roads) c += r.length / 3; n = c; rk = new byte[n]; nx = new float[n]; nz = new float[n]; int[] first = new int[w.roads.length]; @SuppressWarnings("unchecked") ArrayList<Integer>[] e = new ArrayList[n]; c = 0;
        for (int i = 0; i < w.roads.length; i++) { first[i] = c; float[] r = w.roads[i]; for (int k = 0; k < r.length; k += 3) { nx[c] = r[k]; nz[c] = r[k + 1]; rk[c] = (byte) w.roadKind[i]; if (rk[c] == 2 && w.plane(World.P_WET, r[k], r[k + 1]) > .5f) rk[c] = 5; e[c] = new ArrayList<Integer>(); if (k > 0) { e[c].add(c - 1); e[c - 1].add(c); } c++; } }
        for (int i = 0; i < w.roads.length; i++) for (int end = 0; end < 2; end++) { int a = end == 0 ? first[i] : first[i] + w.roads[i].length / 3 - 1; float ay = w.roads[i][(a - first[i]) * 3 + 2]; /* a road that only passes by below a bank is not joined */ for (int j = 0; j < w.roads.length; j++) { if (j == i) continue; int b = -1; float bd = 45 * 45; for (int k = first[j]; k < first[j] + w.roads[j].length / 3; k++) { float d = sq(nx[k] - nx[a]) + sq(nz[k] - nz[a]); if (d < bd && (d < 256 || Math.abs(w.roads[j][(k - first[j]) * 3 + 2] - ay) < 1.5f + .22f * (float) Math.sqrt(d))) { bd = d; b = k; } } if (b >= 0) { e[a].add(b); e[b].add(a); } } }
        fast = new boolean[n]; int hc = 0; int[] hi = new int[n]; for (int i = 0; i < n; i++) if (rk[i] == 3) hi[hc++] = i; for (int i = 0; i < n; i++) { fast[i] = rk[i] == 3; for (int k = 0; k < hc && !fast[i]; k++) if (sq(nx[hi[k]] - nx[i]) + sq(nz[hi[k]] - nz[i]) < 25) fast[i] = true; }
        to = new int[n][]; for (int i = 0; i < n; i++) { to[i] = new int[e[i].size()]; for (int k = 0; k < to[i].length; k++) to[i][k] = e[i].get(k); }
    }
    /** a second traveller on the same roads */
    public Route(Route o) { n = o.n; nx = o.nx; nz = o.nz; to = o.to; rk = o.rk; fast = o.fast; }
    private static float sq(float a) { return a * a; }
    private float len(int a, int b) { return (float) Math.sqrt(sq(nx[a] - nx[b]) + sq(nz[a] - nz[b])); }
    private int near(float x, float z) { int b = 0; float bd = 1e18f; for (int i = 0; i < n; i++) { float d = sq(nx[i] - x) + sq(nz[i] - z); if (d < bd) { bd = d; b = i; } } return b; }
    private static final float[] COST = {1, 1.2f, 2.1f, .78f, 2.4f, 2.4f}, TOWING = {1, 1.25f, 7, .8f, 14, 20};      // sealed, gravel, trail, highway, side track, trail through a marsh
    /** something hangs on the back: trails are only used where nothing else leads there */
    public boolean heavy; /** costs per kind of road in place of the usual ones, or null */ public float[] cost;
    /** trails count as longer than they are, so the way keeps to proper roads where it can */
    private float[] field(int s, int[] nxt) { real = new float[n]; final float[] c = cost != null ? cost : heavy ? TOWING : COST; final float[] d = new float[n]; java.util.Arrays.fill(d, 1e9f); d[s] = 0; if (nxt != null) nxt[s] = -1; PriorityQueue<float[]> h = new PriorityQueue<float[]>(256, new java.util.Comparator<float[]>() { public int compare(float[] a, float[] b) { return Float.compare(a[0], b[0]); } }); h.add(new float[]{0, s}); while (!h.isEmpty()) { float[] t = h.poll(); int i = (int) t[1]; if (t[0] > d[i]) continue; for (int k : to[i]) { float l = len(i, k), v = t[0] + l * Math.max(c[rk[i]], c[rk[k]]); if (v < d[k]) { d[k] = v; real[k] = real[i] + l; if (nxt != null) nxt[k] = i; h.add(new float[]{v, k}); } } } return d; }
    /** metres by road between two places */
    public float between(float ax, float az, float bx, float bz) { float[] keep = real; field(near(bx, bz), null); float l = real[near(ax, az)]; real = keep; return l; }
    public float between(float ax, float az, float bx, float bz, boolean tow) { boolean k = heavy; heavy = tow; float l = between(ax, az, bx, bz); heavy = k; return l; }
    /** the garage with the shortest way for a tow, but not the place itself */
    public World.Site garage(World.Site from, World.Site[] all) { boolean k = heavy; heavy = true; float[] keep = real, d = field(near(from.x, from.z), null); real = keep; heavy = k; World.Site b = null; float bd = 1e9f; for (World.Site s : all) if (s.kind == 1 && s != from) { float v = d[near(s.x, s.z)]; if (v < bd) { bd = v; b = s; } } return b; }
    /** turn a heading round if the way to b leads the other way */
    public float facing(float yaw, float ax, float az, float bx, float bz) { float[] keep = real; int[] nx2 = new int[n]; field(near(bx, bz), nx2); real = keep; int a = near(ax, az), g = 0; int b = a; while (nx2[b] >= 0 && g++ < 4) b = nx2[b]; if (b == a) return yaw; return (float) (Math.sin(yaw) * (nx[b] - nx[a]) + Math.cos(yaw) * (nz[b] - nz[a])) < 0 ? yaw + (float) Math.PI : yaw; }
    private float end; // metres from the last road point to the target
    public void target(float x, float z) { tx = x; tz = z; next = new int[n]; int b = near(x, z); D = field(b, next); end = (float) Math.hypot(nx[b] - x, nz[b] - z); on = true; cur = -1; }
    private int cur = -1; private float along;      // where the traveller is: the road point last passed and metres on from it
    /** keeps the place on the road by going from point to point, never across to another leg of a hairpin; looks round afresh only far off the road */
    private int here(float x, float z) {
        // on along the way first: in the right lane of a highway the points of a side road can be closer than those of the way
        if (cur >= 0) { float d = sq(nx[cur] - x) + sq(nz[cur] - z); for (boolean go = true; go; ) { go = false; float l = 0; for (int k = next[cur], f = cur; k >= 0 && l < 14; f = k, k = next[k]) { l += len(f, k); float e = sq(nx[k] - x) + sq(nz[k] - z); if (e < d - .01f) { d = e; cur = k; go = true; break; } } } lane = fast[cur] && d < 81; }
        if (cur >= 0 && !lane) for (int g = 0; g < 200; g++) { pb = cur; pd = sq(nx[cur] - x) + sq(nz[cur] - z) - .01f; probe(cur, -1, 12.5f, x, z); if (pb == cur) break; cur = pb; }
        if (cur < 0) cur = best(x, z); else if (sq(nx[cur] - x) + sq(nz[cur] - z) > 24 * 24) { int b = best(x, z); if (score(b, x, z) + (heavy ? 200 : 30) < score(cur, x, z)) cur = b; }
        int a = cur, b = next[a]; along = 0; if (b >= 0) { float ux = nx[b] - nx[a], uz = nz[b] - nz[a], l = Math.max(.01f, (float) Math.hypot(ux, uz)); along = Math.max(0, Math.min(l, ((x - nx[a]) * ux + (z - nz[a]) * uz) / l)); } return a;
    }
    private int pb; private float pd; private boolean lane;
    /** the closest road point within a few metres by road, so two points in one spot, as where roads meet, don't hold it up */
    private void probe(int i, int from, float room, float x, float z) { for (int k : to[i]) { if (k == from) continue; float d = sq(nx[k] - x) + sq(nz[k] - z), l = len(i, k) + 3; if (d < pd) { pd = d; pb = k; } if (l < room) probe(k, i, room - l, x, z); } }
    private float pull = 6; // on a road the way starts on that road, off the road a shorter way across is fine
    private float score(int i, float x, float z) { return (float) Math.sqrt(sq(nx[i] - x) + sq(nz[i] - z)) * pull + D[i]; }
    /** out: x and z of a point to head for, metres left */
    public void guide(float x, float z, float[] out) { guide(x, z, out, 38); }
    public void guide(float x, float z, float[] out, float ah) {
        float s = (float) Math.hypot(tx - x, tz - z); int b = here(x, z); float side = next[b] < 0 ? 0 : off(b, x, z), l = Math.max(s, real[b] - along + Math.max(0, side - 5) + end); out[2] = l; if (l < ah || s < ah && (l < s * 1.3f + 6 || side > 12)) { out[0] = tx; out[1] = tz; if (s < ah) out[2] = s; return; }
        float w = ah + along; while (next[b] >= 0) { int k = next[b]; float d = len(b, k); if (w < d) { out[0] = nx[b] + (nx[k] - nx[b]) * w / d; out[1] = nz[b] + (nz[k] - nz[b]) * w / d; if (fast[b] && fast[k] && l > 40) { int a = b, e = k; for (int g = 0; g < 4 && len(a, e) < 15 && next[e] >= 0 && fast[next[e]]; g++) e = next[e]; d = Math.max(.01f, len(a, e)); out[0] -= (nz[e] - nz[a]) / d * 5; out[1] += (nx[e] - nx[a]) / d * 5; } return; } /* a highway has a barrier in the middle: keep to the right of it */ w -= d; b = k; } out[0] = tx; out[1] = tz;
    }
    /** how far beside the road */
    private float off(int a, float x, float z) { int b = next[a]; float l = Math.max(.01f, len(a, b)), t = along / l; return (float) Math.hypot(nx[a] + (nx[b] - nx[a]) * t - x, nz[a] + (nz[b] - nz[a]) * t - z); }
    private int best(float x, float z) { int c = near(x, z); pull = heavy || sq(nx[c] - x) + sq(nz[c] - z) < 14 * 14 ? 40 : 6; int b = 0; float bd = 1e18f; for (int i = 0; i < n; i++) { float d = score(i, x, z); if (d < bd) { bd = d; b = i; } } return b; }
    /** every point of the way, joined at the nearest road, for auto drive: x, z, x, z and the target last */
    public float[] path(float x, float z) { int b = 0; float bd = 1e18f; for (int i = 0; i < n; i++) { float d = (float) Math.sqrt(sq(nx[i] - x) + sq(nz[i] - z)) * 40 + D[i]; if (d < bd) { bd = d; b = i; } } int c = 1; for (int i = b; next[i] >= 0 && c < n; i = next[i]) c++; float[] o = new float[c * 2 + 2]; for (int k = 0; k < c; k++, b = next[b]) { o[k * 2] = nx[b]; o[k * 2 + 1] = nz[b]; } o[c * 2] = tx; o[c * 2 + 1] = tz; return o; }
    /** points of the way for the map */
    public float[] line(float x, float z) { int b = here(x, z); if (along > 0 && next[b] >= 0) b = next[b]; ArrayList<Float> o = new ArrayList<Float>(); o.add(x); o.add(z); for (int g = 0; b >= 0 && g < n; g++, b = next[b]) { if (g % 3 == 0 || next[b] < 0) { o.add(nx[b]); o.add(nz[b]); } } o.add(tx); o.add(tz); float[] r = new float[o.size()]; for (int i = 0; i < r.length; i++) r[i] = o.get(i); return r; }
    /** room that trail() may need */
    public int size() { return 2 * n + 6; }
    /** the way from here to the target as x and z pairs, written into o without making garbage; returns how many numbers */
    public int trail(float x, float z, float[] o) { if (!on) return 0; int b = here(x, z), k = 0; if (along > 0 && next[b] >= 0) b = next[b]; o[k++] = x; o[k++] = z; for (int g = 0; b >= 0 && g < n; g++, b = next[b]) { o[k++] = nx[b]; o[k++] = nz[b]; } o[k++] = tx; o[k++] = tz; return k; }
    /** the closest point of any road */
    public void road(float x, float z, float[] o) { int b = near(x, z); o[0] = nx[b]; o[1] = nz[b]; }
    public boolean joined() { for (float d : field(0, null)) if (d > 1e8f) return false; return true; }
}

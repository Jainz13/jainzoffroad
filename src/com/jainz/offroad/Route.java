package com.jainz.offroad;
import java.util.ArrayList; import java.util.PriorityQueue;
/** Finds the way along the roads. Distances to one target are worked out once, then asking is cheap. */
public final class Route {
    private final float[] nx, nz; private final int[][] to; private final int n; private float[] D, real; private final byte[] rk; private int[] next; public float tx, tz; public boolean on;
    public Route(World w) {
        int c = 0; for (float[] r : w.roads) c += r.length / 3; n = c; rk = new byte[n]; nx = new float[n]; nz = new float[n]; int[] first = new int[w.roads.length]; @SuppressWarnings("unchecked") ArrayList<Integer>[] e = new ArrayList[n]; c = 0;
        for (int i = 0; i < w.roads.length; i++) { first[i] = c; float[] r = w.roads[i]; for (int k = 0; k < r.length; k += 3) { nx[c] = r[k]; nz[c] = r[k + 1]; rk[c] = (byte) w.roadKind[i]; if (rk[c] == 2 && w.plane(World.P_WET, r[k], r[k + 1]) > .5f) rk[c] = 3; e[c] = new ArrayList<Integer>(); if (k > 0) { e[c].add(c - 1); e[c - 1].add(c); } c++; } }
        for (int i = 0; i < w.roads.length; i++) for (int end = 0; end < 2; end++) { int a = end == 0 ? first[i] : first[i] + w.roads[i].length / 3 - 1; for (int j = 0; j < w.roads.length; j++) { if (j == i) continue; int b = -1; float bd = 45 * 45; for (int k = first[j]; k < first[j] + w.roads[j].length / 3; k++) { float d = sq(nx[k] - nx[a]) + sq(nz[k] - nz[a]); if (d < bd) { bd = d; b = k; } } if (b >= 0) { e[a].add(b); e[b].add(a); } } }
        to = new int[n][]; for (int i = 0; i < n; i++) { to[i] = new int[e[i].size()]; for (int k = 0; k < to[i].length; k++) to[i][k] = e[i].get(k); }
    }
    /** a second traveller on the same roads */
    public Route(Route o) { n = o.n; nx = o.nx; nz = o.nz; to = o.to; rk = o.rk; }
    private static float sq(float a) { return a * a; }
    private float len(int a, int b) { return (float) Math.sqrt(sq(nx[a] - nx[b]) + sq(nz[a] - nz[b])); }
    private int near(float x, float z) { int b = 0; float bd = 1e18f; for (int i = 0; i < n; i++) { float d = sq(nx[i] - x) + sq(nz[i] - z); if (d < bd) { bd = d; b = i; } } return b; }
    private static final float[] COST = {1, 1.2f, 2.1f, 2.3f}, TOWING = {1, 1.25f, 7, 20};      // sealed, gravel, trail, trail through a marsh
    /** something hangs on the back: trails are only used where nothing else leads there */
    public boolean heavy;
    /** trails count as longer than they are, so the way keeps to proper roads where it can */
    private float[] field(int s, int[] nxt) { real = new float[n]; final float[] c = heavy ? TOWING : COST; final float[] d = new float[n]; java.util.Arrays.fill(d, 1e9f); d[s] = 0; if (nxt != null) nxt[s] = -1; PriorityQueue<float[]> h = new PriorityQueue<float[]>(256, new java.util.Comparator<float[]>() { public int compare(float[] a, float[] b) { return Float.compare(a[0], b[0]); } }); h.add(new float[]{0, s}); while (!h.isEmpty()) { float[] t = h.poll(); int i = (int) t[1]; if (t[0] > d[i]) continue; for (int k : to[i]) { float l = len(i, k), v = t[0] + l * c[Math.max(rk[i], rk[k])]; if (v < d[k]) { d[k] = v; real[k] = real[i] + l; if (nxt != null) nxt[k] = i; h.add(new float[]{v, k}); } } } return d; }
    /** metres by road between two places */
    public float between(float ax, float az, float bx, float bz) { float[] keep = real; field(near(bx, bz), null); float l = real[near(ax, az)]; real = keep; return l; }
    public float between(float ax, float az, float bx, float bz, boolean tow) { boolean k = heavy; heavy = tow; float l = between(ax, az, bx, bz); heavy = k; return l; }
    /** the garage with the shortest way for a tow, but not the place itself */
    public World.Site garage(World.Site from, World.Site[] all) { boolean k = heavy; heavy = true; float[] keep = real, d = field(near(from.x, from.z), null); real = keep; heavy = k; World.Site b = null; float bd = 1e9f; for (World.Site s : all) if (s.kind == 1 && s != from) { float v = d[near(s.x, s.z)]; if (v < bd) { bd = v; b = s; } } return b; }
    /** turn a heading round if the way to b leads the other way */
    public float facing(float yaw, float ax, float az, float bx, float bz) { float[] keep = real; int[] nx2 = new int[n]; field(near(bx, bz), nx2); real = keep; int a = near(ax, az), g = 0; int b = a; while (nx2[b] >= 0 && g++ < 4) b = nx2[b]; if (b == a) return yaw; return (float) (Math.sin(yaw) * (nx[b] - nx[a]) + Math.cos(yaw) * (nz[b] - nz[a])) < 0 ? yaw + (float) Math.PI : yaw; }
    private float end; // metres from the last road point to the target
    public void target(float x, float z) { tx = x; tz = z; next = new int[n]; int b = near(x, z); D = field(b, next); end = (float) Math.hypot(nx[b] - x, nz[b] - z); on = true; }
    /** out: x and z of a point to head for, metres left */
    public void guide(float x, float z, float[] out) { guide(x, z, out, 38); }
    public void guide(float x, float z, float[] out, float ah) {
        float s = (float) Math.hypot(tx - x, tz - z); if (s < Math.min(60, ah * 1.6f)) { out[0] = tx; out[1] = tz; out[2] = s; return; }
        int b = best(x, z); out[2] = Math.max(s, (float) Math.hypot(nx[b] - x, nz[b] - z) + real[b] + end); int g = 0; while (next[b] >= 0 && g++ < 400 && sq(nx[b] - x) + sq(nz[b] - z) < ah * ah) b = next[b]; out[0] = nx[b]; out[1] = nz[b]; if (next[b] < 0 && sq(nx[b] - x) + sq(nz[b] - z) < ah * ah) { out[0] = tx; out[1] = tz; }
    }
    private int best(float x, float z) { int b = 0; float bd = 1e18f; for (int i = 0; i < n; i++) { float d = (float) Math.sqrt(sq(nx[i] - x) + sq(nz[i] - z)) * (heavy ? 40 : 6) + D[i]; if (d < bd) { bd = d; b = i; } } return b; }
    /** every point of the way, joined at the nearest road, for auto drive: x, z, x, z and the target last */
    public float[] path(float x, float z) { int b = 0; float bd = 1e18f; for (int i = 0; i < n; i++) { float d = (float) Math.sqrt(sq(nx[i] - x) + sq(nz[i] - z)) * 40 + D[i]; if (d < bd) { bd = d; b = i; } } int c = 1; for (int i = b; next[i] >= 0 && c < n; i = next[i]) c++; float[] o = new float[c * 2 + 2]; for (int k = 0; k < c; k++, b = next[b]) { o[k * 2] = nx[b]; o[k * 2 + 1] = nz[b]; } o[c * 2] = tx; o[c * 2 + 1] = tz; return o; }
    /** points of the way for the map */
    public float[] line(float x, float z) { int b = best(x, z); ArrayList<Float> o = new ArrayList<Float>(); o.add(x); o.add(z); for (int g = 0; b >= 0 && g < n; g++, b = next[b]) { if (g % 3 == 0 || next[b] < 0) { o.add(nx[b]); o.add(nz[b]); } } o.add(tx); o.add(tz); float[] r = new float[o.size()]; for (int i = 0; i < r.length; i++) r[i] = o.get(i); return r; }
    /** room that trail() may need */
    public int size() { return 2 * n + 6; }
    /** the way from here to the target as x and z pairs, written into o without making garbage; returns how many numbers */
    public int trail(float x, float z, float[] o) { if (!on) return 0; int b = best(x, z), k = 0; o[k++] = x; o[k++] = z; for (int g = 0; b >= 0 && g < n; g++, b = next[b]) { o[k++] = nx[b]; o[k++] = nz[b]; } o[k++] = tx; o[k++] = tz; return k; }
    /** the closest point of any road */
    public void road(float x, float z, float[] o) { int b = near(x, z); o[0] = nx[b]; o[1] = nz[b]; }
    public boolean joined() { for (float d : field(0, null)) if (d > 1e8f) return false; return true; }
}

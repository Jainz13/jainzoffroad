package com.jainz.offroad;
import java.util.ArrayList;
/** What stands along the roads, set out by rule and kind of road, the same every time: lamps, power lines, posts, rails, signs, fences, culverts and bridges. Pure Java. */
public final class Roadside {
    public static final int LAMP = 0, LAMP2 = 1, POLE = 2, PYLON = 3, WIRE = 4, WIREH = 5, DELIN = 6, SNOWP = 7, RAIL = 8, MEDIAN = 9, KM = 10, BOARD = 11, WARN = 12, CHEV = 13, FENCE = 14, CULV = 15, DECK = 16, DECKH = 17, PIER = 18, PARA = 19, KINDS = 20;
    public static final String[] MODEL = {"rd_lamp", "rd_lamp2", "rd_pole", "rd_pylon", "rd_wire", "rd_wireh", "rd_delin", "rd_snowp", "rd_rail", "rd_median", "rd_km", "rd_board", "rd_warn", "rd_chev", "rd_fence", "rd_culv", "rd_deck", "rd_deckh", "rd_pier", "rd_para"};
    /** metres up to which each is drawn */
    public static final float[] FAR = {520, 620, 420, 1500, 330, 1100, 130, 170, 230, 420, 150, 320, 230, 230, 150, 90, 900, 900, 900, 420};
    /** size of a round post a car can hit; 0 stands in no one's way, below 0 bends over */
    private static final float[] HARD = {.16f, .18f, .19f, 0, 0, 0, -.12f, -.12f, 0, 0, -.12f, 0, -.15f, -.15f, 0, 0, 0, 0, 0, 0};
    public static final int F = 6, CELL = 128, CN = World.SIZE / CELL;
    /** x, y, z, stretch along, turn, slope for each thing; kind; first of each 128 m square */
    public float[] at; public byte[] kind; public int[] first; public final float[] lo = new float[CN * CN], hi = new float[CN * CN]; public boolean[] down; public int count;
    public static final class Text { public float x, y, z, yaw, size; public String[] line; }
    public final ArrayList<Text> texts = new ArrayList<Text>();
    private final World w; private final float[] q = new float[4], P = new float[5]; private ArrayList<float[]> raw = new ArrayList<float[]>(); private final ArrayList<float[]> cross = new ArrayList<float[]>();

    public Roadside(World w) { this.w = w; crossings(); for (int i = 0; i < w.roads.length; i++) if (w.roads[i].length > 12) road(i); pack(); }

    // ------------------------------------------------------------------ helpers
    private void put(int kind, float x, float y, float z, float stretch, float yaw, float slope) { raw.add(new float[]{x, y, z, stretch, yaw, slope, kind}); }
    private int seg; /** point s metres along road i: x, z, y, and the direction */
    private void spot(int i, float s) { float[] r = w.run[i], p = w.roads[i]; int n = r.length; if (seg >= n - 1 || r[seg] > s) seg = 0; while (seg < n - 2 && r[seg + 1] < s) seg++; float l = Math.max(.01f, r[seg + 1] - r[seg]), t = Math.max(0, Math.min(1, (s - r[seg]) / l)); int k = seg * 3; for (int c = 0; c < 3; c++) P[c] = p[k + c] + (p[k + 3 + c] - p[k + c]) * t; int a = Math.max(0, seg - 1) * 3, b = Math.min(n - 1, seg + 2) * 3; P[3] = (float) Math.atan2(p[b] - p[a], p[b + 1] - p[a + 1]); P[4] = (p[k + 5] - p[k + 2]) / l; }
    private float sx(float o) { return P[0] - (float) Math.cos(P[3]) * o; } private float sz(float o) { return P[1] + (float) Math.sin(P[3]) * o; }   // o metres to the right
    private float site(float x, float z) { float b = 1e9f; for (World.Site s : w.sites) b = Math.min(b, (float) Math.hypot(s.x - x, s.z - z)); return b; }
    private float crossing(float x, float z, int own) { float b = 1e9f; for (float[] c : cross) if (c[2] != own || c[3] >= 0) b = Math.min(b, (float) Math.hypot(c[0] - x, c[1] - z)); return b; }
    /** how sharply the road turns here, radians over 24 m; above 0 is a left bend */
    private float bend(int i, float s) { spot(i, s - 12); float a = P[3]; spot(i, s + 12); float b = P[3]; return (float) Math.atan2(Math.sin(b - a), Math.cos(b - a)); }
    private static float hash(int a, int b) { int h = a * 374761393 + b * 668265263; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) & 0xffff) / 65535f; }
    private boolean over(int i, float s) { if (w.bridge[i] != null) for (float[] b : w.bridge[i]) if (s > b[0] - 1 && s < b[1] + 1) return true; return false; }
    private boolean free(float x, float z, float room) { return w.clear(x, z, room) && site(x, z) > 27; }

    /** where a road ends on another one: x, z, road, other road */
    private void crossings() { for (int i = 0; i < w.roads.length; i++) { float[] p = w.roads[i]; int n = p.length / 3; for (int e = 0; e < 2; e++) { int k = e == 0 ? 0 : n - 1; float x = p[k * 3], z = p[k * 3 + 1]; int on = -1; float bd = 26 * 26; for (int j = 0; j < w.roads.length; j++) { if (j == i) continue; float[] o = w.roads[j]; for (int c = 0; c < o.length; c += 3) { float d = (o[c] - x) * (o[c] - x) + (o[c + 1] - z) * (o[c + 1] - z); if (d < bd) { bd = d; on = j; } } } cross.add(new float[]{x, z, i, on}); } } }

    // ------------------------------------------------------------------ one road
    private void road(int i) {
        int kd = w.roadKind[i]; float len = w.run[i][w.run[i].length - 1], hw = World.HW[kd]; if (World.rutted(kd)) return; seg = 0; boolean tar = World.paved(kd), high = kd == 3; float side = hash(i, 3) < .5f ? 1 : -1;
        // lamps: near places, and along the highway where roads meet
        float gap = high ? 38 : 32; int n = 0; if (tar || kd == 1) for (float s = 8; s < len - 4; s += gap) { spot(i, s); float d = site(P[0], P[1]), c = high ? crossing(P[0], P[1], i) : 1e9f; if (!(d < (tar ? 210 : 90) || c < 150) || over(i, s)) continue; float yaw = P[3], y; if (high) { if (c < 26 || d < 45) { for (int k = -1; k < 2; k += 2) lamp(LAMP, k * (hw + 2.0f), yaw, k); } else put(LAMP2, P[0], P[2] + .05f, P[1], 1, yaw, 0); } else { float k = (n++ & 1) == 0 ? side : -side; if (!lamp(LAMP, k * (hw + 1.3f), yaw, k)) lamp(LAMP, -k * (hw + 1.3f), yaw, -k); } }
        // power: wooden poles along sealed roads, steel pylons by the highway
        if (kd == 0 && len > 250) line(i, 46, side * (hw + 3.6f), POLE, WIRE, len); if (high) line(i, 170, side * (hw + 27), PYLON, WIREH, len);
        // posts that show the edge
        for (float s = 20; s < len - 10; s += high ? 50 : kd == 0 ? 40 : 45) { spot(i, s); float sn = w.plane(World.P_SNOW, P[0], P[1]); if (kd == 1 && sn < .2f || over(i, s)) continue; float yaw = P[3]; for (int k = -1; k < 2; k += 2) { float o = k * (hw + (high ? 1.95f : .95f)), x = sx(o), z = sz(o); if (free(x, z, .7f)) put(sn > .2f ? SNOWP : DELIN, x, w.stand(x, z, q) - .05f, z, 1, k > 0 ? yaw : yaw + (float) Math.PI, 0); } }
        rails(i, kd, hw, len, tar, high);
        // bends: a warning ahead, arrows round the outside
        float last = -200; if (kd < 2) for (float s = 70; s < len - 70; s += 6) { float b = bend(i, s); if (Math.abs(b) < (tar ? .62f : .95f) || s - last < 12) continue; spot(i, s); float o = Math.signum(b) * (hw + 1.9f + w.extra(i, seg)); float x = sx(o), z = sz(o); if (free(x, z, .8f)) { put(CHEV, x, w.stand(x, z, q) - .05f, z, 1, P[3], 0); } if (s - last > 70) { for (int k = -1; k < 2; k += 2) { spot(i, s - k * 62); x = sx(k * (hw + 1.5f)); z = sz(k * (hw + 1.5f)); if (free(x, z, .7f)) put(WARN, x, w.stand(x, z, q) - .05f, z, 1, k > 0 ? P[3] : P[3] + (float) Math.PI, 0); } } last = s; }
        if (tar) signs(i, hw, len, high); farm(i, hw, len); if (w.bridge[i] != null) bridges(i, hw, high);
        // culverts under low dams
        last = -400; if (!high) for (float s = 40; s < len - 40; s += 7) { if (s - last < 230 || over(i, s)) continue; spot(i, s); float y = P[2], a = w.coarse(sx(hw + 9), sz(hw + 9)), b = w.coarse(sx(-hw - 9), sz(-hw - 9)); if (y - a < 1.0f || y - b < 1.0f || site(P[0], P[1]) < 60) continue; last = s; float yaw = P[3]; for (int k = -1; k < 2; k += 2) { float o = k * (hw + 2.6f), x = sx(o), z = sz(o); if (w.clear(x, z, 1)) put(CULV, x, w.stand(x, z, q) - .45f, z, 1, yaw + (k > 0 ? 0 : (float) Math.PI), 0); } }
    }
    private boolean lamp(int kind, float o, float yaw, float k) { float x = sx(o), z = sz(o); if (!free(x, z, .7f)) return false; put(kind, x, w.stand(x, z, q) - .1f, z, 1, k > 0 ? yaw : yaw + (float) Math.PI, 0); return true; }   // the arm reaches to the left of its own direction
    private void line(int i, float step, float off, int pole, int wire, float len) {
        boolean big = pole == PYLON; float px = 0, py = 0, pz = 0; boolean has = false; int skip = 0; ArrayList<float[]> set = new ArrayList<float[]>(); ArrayList<Integer> brk = new ArrayList<Integer>(); int m = Math.max(1, Math.round((len - 60) / step)); float st = (len - 60) / m;
        for (int k = 0; k <= m; k++) { spot(i, 30 + k * st); float x = sx(off), z = sz(off), y = w.stand(x, z, q); boolean ok = w.clear(x, z, big ? 5 : 1.4f) && site(x, z) > (big ? 60 : 27) && w.waterAt(x, z) < y + .4f && !(over(i, 30 + k * st) && !big); if (!ok) { if (++skip > 1) has = false; continue; } if (!has) brk.add(set.size()); has = true; skip = 0; set.add(new float[]{x, y, z}); }
        for (int k = 0; k < set.size(); k++) { float[] c = set.get(k); boolean a = k > 0 && !brk.contains(k), b = k + 1 < set.size() && !brk.contains(k + 1); if (!a && !b) continue; float[] f = a ? set.get(k - 1) : c, t = b ? set.get(k + 1) : c; put(pole, c[0], c[1] - .25f, c[2], 1, (float) Math.atan2(t[0] - f[0], t[2] - f[2]), 0); if (b) { float l = (float) Math.hypot(t[0] - c[0], t[2] - c[2]); put(wire, c[0], c[1] - .25f, c[2], l, (float) Math.atan2(t[0] - c[0], t[2] - c[2]), t[1] - c[1]); } }
    }
    private void rails(int i, int kd, float hw, float len, boolean tar, boolean high) {
        int m = Math.max(1, Math.round(len / 3)); float st = len / m; boolean[] need = new boolean[2 * m]; for (int k = 0; k < m; k++) { float s = (k + .5f) * st; if (s < 15 || s > len - 15) continue; float b = bend(i, s); spot(i, s); if (over(i, s)) continue; float y = P[2]; for (int e = 0; e < 2; e++) { float o = e == 0 ? 1 : -1, x = sx(o * (hw + 11)), z = sz(o * (hw + 11)), drop = y - w.coarse(x, z); if (w.waterAt(x, z) > y - 6 && w.waterAt(x, z) > w.coarse(x, z) + .3f) drop += 2; boolean out = b * o > 0; need[k * 2 + e] = tar ? drop > 2.6f || out && Math.abs(b) > .30f && drop > .6f || high && Math.abs(b) > .22f && out : drop > 4.2f && out && Math.abs(b) > .3f; } }
        for (int e = 0; e < 2; e++) { int a = -1; for (int k = 0; k <= m; k++) { boolean on = false; if (k < m) for (int g = Math.max(0, k - 3); g <= Math.min(m - 1, k + 3); g++) on |= need[g * 2 + e]; if (!on) continue; float s = (k + .5f) * st, o = (e == 0 ? 1 : -1) * (hw + (high ? 1.5f : .85f)); if (over(i, s)) continue; spot(i, s); o += (e == 0 ? 1 : -1) * w.extra(i, seg); piece(i, RAIL, s, st, o, e == 0, .5f); } }
        if (high) for (int k = 0; k < m; k++) { float s = (k + .5f) * st; spot(i, s); if (site(P[0], P[1]) < 48 || crossing(P[0], P[1], i) < 26 || s < 12 || s > len - 12) continue; piece(i, MEDIAN, s, st, 0, true, -1); }
    }
    /** one straight piece between two points of a line beside the road; room below 0 asks for none */
    private boolean piece(int i, int kind, float s, float st, float o, boolean right, float room) {
        spot(i, s - st / 2); float ax = sx(o), az = sz(o), ay = P[2]; spot(i, s + st / 2); float bx = sx(o), bz = sz(o), by = P[2]; if (room >= 0 && (!w.clear((ax + bx) / 2, (az + bz) / 2, room * .6f) || !w.clear(ax, az, room * .6f) || !w.clear(bx, bz, room * .6f) || site((ax + bx) / 2, (az + bz) / 2) < 27)) return false;
        if (!right) { float t = ax; ax = bx; bx = t; t = az; az = bz; bz = t; t = ay; ay = by; by = t; } float l = Math.max(.1f, (float) Math.hypot(bx - ax, bz - az)); if (kind == FENCE) { ay = w.stand(ax, az, q); by = w.stand(bx, bz, q); if (Math.abs(ay - by) > l * .5f) return false; } put(kind, ax, ay, az, l / 3, (float) Math.atan2(bx - ax, bz - az), (by - ay) / l); return true;
    }
    private void signs(int i, float hw, float len, boolean high) {
        for (int km = 1; km * 1000 < len - 60; km++) for (int k = -1; k < 2; k += 2) { spot(i, km * 1000); float o = k * (hw + (high ? 2.1f : 1.2f)), x = sx(o), z = sz(o), yaw = k > 0 ? P[3] : P[3] + (float) Math.PI; if (!free(x, z, .6f)) continue; float y = w.stand(x, z, q); put(KM, x, y, z, 1, yaw, 0); text(x, y + 1.13f, z, yaw, .035f, .24f, (k > 0 ? km : Math.max(1, Math.round((len - km * 1000) / 1000))) + ""); }
        for (int k = -1; k < 2; k += 2) for (float s = 95; s < len - 150; s += 1700) { float a = k > 0 ? s : len - s; String[] l = ahead(i, a, k, len); if (l == null) continue; for (int tryN = 0; tryN < 6; tryN++) { spot(i, a + k * tryN * 11); float o = k * (hw + (high ? 4.2f : 3.2f)), x = sx(o), z = sz(o), yaw = k > 0 ? P[3] : P[3] + (float) Math.PI; if (!w.clear(x, z, 2.1f) || site(x, z) < 32) continue; float y = Math.max(w.stand(x, z, q), P[2] - 1); put(BOARD, x, y, z, 1, yaw, 0); text(x, y + 2.95f, z, yaw, .07f, .46f, l); break; } }
    }
    private void text(float x, float y, float z, float yaw, float fwd, float size, String... l) { Text t = new Text(); t.x = x - (float) Math.sin(yaw) * fwd; t.z = z - (float) Math.cos(yaw) * fwd; t.y = y; t.yaw = yaw; t.size = size; t.line = l; texts.add(t); }
    /** the next places along this road and the one near its end, with distances */
    private String[] ahead(int i, float from, int dir, float len) {
        ArrayList<String> o = new ArrayList<String>(); ArrayList<Float> d = new ArrayList<Float>(); float[] p = w.roads[i]; int n = p.length / 3, e = dir > 0 ? n - 1 : 0; for (World.Site s : w.sites) { float b = 1e9f, at = 0; for (int k = 0; k < n; k++) { float v = (float) Math.hypot(p[k * 3] - s.x, p[k * 3 + 1] - s.z); if (v < b) { b = v; at = w.run[i][k]; } } if (b > 160) { boolean closest = true; for (World.Site t : w.sites) if (t != s && Math.hypot(t.x - p[e * 3], t.z - p[e * 3 + 1]) < Math.hypot(s.x - p[e * 3], s.z - p[e * 3 + 1])) closest = false; if (!closest) continue; } float along = (at - from) * dir, all = along + b; if (along < 60 || b > 160 && !(at * dir >= (dir > 0 ? len : 0) - 40 && b < 1800)) continue; if (b > 160) all = along + b * 1.25f; int k = 0; while (k < d.size() && d.get(k) < all) k++; d.add(k, all); o.add(k, s.name); }
        if (o.isEmpty()) return null; int m = Math.min(3, o.size()); String[] r = new String[m]; for (int k = 0; k < m; k++) r[k] = o.get(k) + "\t" + (d.get(k) < 950 ? Math.max(50, Math.round(d.get(k) / 50) * 50) + " m" : String.format(java.util.Locale.US, "%.1f km", d.get(k) / 1000)); return r;
    }
    /** wire fences along the fields of farms */
    private void farm(int i, float hw, float len) { for (float s = 30; s < len - 30; s += 3) { spot(i, s); boolean on = false; for (World.Site t : w.sites) if (t.name.toLowerCase(java.util.Locale.US).contains("farm")) { float d = (float) Math.hypot(t.x - P[0], t.z - P[1]); on |= d > 34 && d < 330; } if (!on || over(i, s)) continue; for (int k = -1; k < 2; k += 2) if (((int) (s / 3) + (k > 0 ? 0 : 19)) % 41 > 3) piece(i, FENCE, s, 3, k * (hw + 5.6f), k > 0, 1.5f); } }
    private void bridges(int i, float hw, boolean high) {
        for (float[] b : w.bridge[i]) { int m = Math.max(1, Math.round((b[1] - b[0]) / 6)); float st = (b[1] - b[0]) / m; for (int k = 0; k < m; k++) { float s = b[0] + (k + .5f) * st; spot(i, s - st / 2); float ax = P[0], ay = P[2], az = P[1], yaw = P[3]; spot(i, s + st / 2); float l = Math.max(.1f, (float) Math.hypot(P[0] - ax, P[1] - az)); put(high ? DECKH : DECK, ax, ay + .06f, az, l / 3, (float) Math.atan2(P[0] - ax, P[1] - az), (P[2] - ay) / l); if (k > 0) for (int g = high ? -1 : 0; g <= (high ? 1 : 0); g += 2) put(PIER, ax - (float) Math.cos(yaw) * g * 4.2f, ay - .55f, az + (float) Math.sin(yaw) * g * 4.2f, 1, yaw, 0); }
            int c = Math.max(1, Math.round((b[1] - b[0]) / 3)); st = (b[1] - b[0]) / c; for (int k = 0; k < c; k++) for (int e = -1; e < 2; e += 2) piece(i, PARA, b[0] + (k + .5f) * st, st, e * (hw + .42f), e > 0, -1); }
    }

    // ------------------------------------------------------------------ by squares, for drawing and for bumping into
    private void pack() {
        int n = count = raw.size(); at = new float[n * F]; kind = new byte[n]; down = new boolean[n]; first = new int[CN * CN + 1]; java.util.Arrays.fill(lo, 1e9f); java.util.Arrays.fill(hi, -1e9f); for (float[] r : raw) first[cell(r[0], r[2]) + 1]++; for (int i = 0; i < CN * CN; i++) first[i + 1] += first[i]; int[] f = first.clone();
        for (float[] r : raw) { int c = cell(r[0], r[2]), o = f[c]++; System.arraycopy(r, 0, at, o * F, F); kind[o] = (byte) r[6]; lo[c] = Math.min(lo[c], r[1] - 14); hi[c] = Math.max(hi[c], r[1] + (kind[o] == PYLON || kind[o] == WIREH ? 30 : 11)); } raw = null;
    }
    static int cell(float x, float z) { int a = Math.max(0, Math.min(CN - 1, (int) (x / CELL))), b = Math.max(0, Math.min(CN - 1, (int) (z / CELL))); return b * CN + a; }
    private final ArrayList<float[]>[] keep = lists(); private final float[] kx = {-1e9f, -1e9f, -1e9f}, kz = new float[3]; private int turn; @SuppressWarnings("unchecked") private static ArrayList<float[]>[] lists() { ArrayList<float[]>[] a = new ArrayList[3]; for (int i = 0; i < 3; i++) a[i] = new ArrayList<float[]>(); return a; }
    /** round posts within reach of a vehicle: x, z, radius. Three vehicles are remembered, so this is cheap to ask every step. Soft posts in the way fall over. */
    public ArrayList<float[]> posts(float x, float z) {
        int b = -1; for (int i = 0; i < 3; i++) if ((x - kx[i]) * (x - kx[i]) + (z - kz[i]) * (z - kz[i]) < 16) b = i; if (b < 0) { b = turn = (turn + 1) % 3; kx[b] = x; kz[b] = z; ArrayList<float[]> o = keep[b]; o.clear(); gather(x, z, o); } return keep[b];
    }
    private void gather(float x, float z, ArrayList<float[]> o) {
        for (int cz = (int) ((z - 14) / CELL); cz <= (int) ((z + 14) / CELL); cz++) for (int cx = (int) ((x - 14) / CELL); cx <= (int) ((x + 14) / CELL); cx++) { if (cx < 0 || cz < 0 || cx >= CN || cz >= CN) continue; int c = cz * CN + cx; for (int i = first[c]; i < first[c + 1]; i++) { float ax = at[i * F], az = at[i * F + 2], dx = ax - x, dz = az - z; if (dx * dx + dz * dz > 15 * 15) continue; int k = kind[i]; float yaw = at[i * F + 4], s = (float) Math.sin(yaw), co = (float) Math.cos(yaw);
            if (HARD[k] > 0) o.add(new float[]{ax, az, HARD[k]}); else if (k == RAIL || k == MEDIAN || k == PARA) { float l = at[i * F + 3] * 3; for (int g = 0; g < 5; g++) o.add(new float[]{ax + s * l * (g + .5f) / 5, az + co * l * (g + .5f) / 5, k == MEDIAN ? .30f : .16f}); } else if (k == PYLON) { for (int g = 0; g < 4; g++) { float u = (g & 1) * 3.6f - 1.8f, v = (g >> 1) * 3.6f - 1.8f; o.add(new float[]{ax + u * co + v * s, az - u * s + v * co, .3f}); } } else if (k == BOARD) { for (int g = -1; g < 2; g += 2) o.add(new float[]{ax + g * 1.3f * co, az - g * 1.3f * s, .10f}); } } }
    }
    /** knocks over soft posts under the car; true when one fell just now */
    public boolean knock(float x, float z, float r) { boolean hit = false; int c = cell(x, z); for (int i = first[c]; i < first[c + 1]; i++) if (HARD[kind[i]] < 0 && !down[i]) { float dx = at[i * F] - x, dz = at[i * F + 2] - z; if (dx * dx + dz * dz < r * r) { down[i] = true; at[i * F + 1] -= kind[i] == DELIN || kind[i] == KM ? .85f : 1.7f; hit = true; if (kind[i] == KM) for (Text t : texts) if (Math.hypot(t.x - at[i * F], t.z - at[i * F + 2]) < .5f) t.y -= 50; } } return hit; }
    /** the nearest lit lamp heads: x, y, z, strength for each, brightest first; returns how many */
    public int lights(float x, float z, float[] o, int max) {
        int n = 0; for (int i = 0; i < o.length; i++) o[i] = 0; float[] ds = new float[max]; for (int cz = (int) ((z - 90) / CELL); cz <= (int) ((z + 90) / CELL); cz++) for (int cx = (int) ((x - 90) / CELL); cx <= (int) ((x + 90) / CELL); cx++) { if (cx < 0 || cz < 0 || cx >= CN || cz >= CN) continue; int c = cz * CN + cx; for (int i = first[c]; i < first[c + 1]; i++) { int k = kind[i]; if (k > LAMP2) continue; float yaw = at[i * F + 4], a = (float) Math.cos(yaw), b = (float) -Math.sin(yaw); for (int e = 0; e <= k; e++) { float r = k == LAMP ? 1.75f : e == 0 ? 2.3f : -2.3f, hx = at[i * F] + a * r, hz = at[i * F + 2] + b * r, hy = at[i * F + 1] + (k == LAMP ? 6.6f : 9.0f), d = (hx - x) * (hx - x) + (hz - z) * (hz - z); if (d > 88 * 88) continue; int j = n < max ? n++ : max; while (j > 0 && ds[j - 1] > d) { if (j < max) { ds[j] = ds[j - 1]; System.arraycopy(o, j * 4 - 4, o, j * 4, 4); } j--; } if (j < max) { ds[j] = d; float fade = Math.min(1, (88 - (float) Math.sqrt(d)) / 25); o[j * 4] = hx; o[j * 4 + 1] = hy; o[j * 4 + 2] = hz; o[j * 4 + 3] = fade * (k == LAMP ? 1 : 1.7f); } } } } return n;
    }
}

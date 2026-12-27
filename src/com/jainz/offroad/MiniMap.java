package com.jainz.offroad;
import com.badlogic.gdx.Preferences;
/** The small map on the driving screen, and the waypoint the player sets on the big one. Makes no garbage while driving. */
final class MiniMap {
    static final float SIZE = 180, TOP = 156, FACE = 86, INSET = 72; static final float[] PINK = {1, .32f, .86f, 1}, SEALED = {.97f, .97f, 1, 1}, GRAVEL = {.93f, .70f, .42f, 1}, HIGH = {1, .84f, .40f, 1}, SHADE = {.62f, .66f, .74f, 1};
    private final OffroadGame g; private World w; private Route way; private boolean set; private float wx, wz; private int site = -1; private String name = "Waypoint";
    /** next point to head for on the way to the waypoint, and metres left */
    public float gx, gz, left; /** counts up each time a waypoint is reached */ public int arrived; private final float[] q = new float[3]; private float tick, slow, half = 240;
    private float[] trail, trailJob; int trailN; private int trailJobN; private float[] mid; private static final int STEP = 12; // road points in one piece
    private final float[] fx = new float[24], fy = new float[24];

    MiniMap(OffroadGame g) { this.g = g; for (int i = 0; i < 24; i++) { int c = i / 6; double a = Math.PI / 2 * (c + (i % 6) / 5.0); float r = 20, ox = c == 0 || c == 3 ? FACE - r : r - FACE, oy = c < 2 ? FACE - r : r - FACE; fx[i] = ox + r * (float) Math.cos(a); fy[i] = oy + r * (float) Math.sin(a); } }
    void load(Preferences p) {
        w = g.w; way = new Route(g.jobs.route); trail = new float[way.size()]; trailJob = new float[way.size()]; int n = 0; for (float[] r : w.roads) n += (r.length / 3 + STEP - 2) / STEP; mid = new float[n * 3]; n = 0;
        for (float[] r : w.roads) for (int a = 0; a + 1 < r.length / 3; a += STEP) { int b = Math.min(r.length / 3 - 1, a + STEP); float x0 = 1e9f, x1 = -1e9f, z0 = 1e9f, z1 = -1e9f; for (int k = a; k <= b; k++) { x0 = Math.min(x0, r[k * 3]); x1 = Math.max(x1, r[k * 3]); z0 = Math.min(z0, r[k * 3 + 1]); z1 = Math.max(z1, r[k * 3 + 1]); } mid[n++] = (x0 + x1) / 2; mid[n++] = (z0 + z1) / 2; mid[n++] = (float) Math.hypot(x1 - x0, z1 - z0) / 2; }
        set = false; if (p.getBoolean("way", false)) { site = p.getInteger("waysite", -1); if (site >= w.sites.length) site = -1; put(p.getFloat("wayx"), p.getFloat("wayz"), site); }
    }
    void save(Preferences p) { if (way == null) return; p.putBoolean("way", set); p.putFloat("wayx", wx); p.putFloat("wayz", wz); p.putInteger("waysite", site); }

    // ------------------------------------------------------------------ for the driving aids
    /** the way to where the player is going: the waypoint if one is set, else the job target, else null. Ask it guide(x, z, out, ahead); tx and tz are the end */
    public Route active() { return way != null && set ? way : g.jobs != null && g.jobs.job != null && g.jobs.route.on ? g.jobs.route : null; }
    float[] trail() { return trail; }
    public boolean waypoint() { return set; }
    public String name() { return name; }
    public float x() { return wx; } public float z() { return wz; }

    // ------------------------------------------------------------------ setting it
    /** s: number of the place, or -1 for a spot on the land */
    void put(float x, float z, int s) { site = s; wx = x; wz = z; name = s < 0 ? "Waypoint" : w.sites[s].name; way.heavy = g.v != null && g.v.trailer != null; way.target(x, z); set = true; tick = slow = 0; if (g.v != null) look(); }
    void clear() { set = false; way.on = false; trailN = 0; }
    /** a finger on the big map: u units are one metre, px and pz are metres */
    void tap(float px, float pz, float u, int label) {
        if (set && Math.hypot(wx - px, wz - pz) * u < 20) { clear(); g.save(); return; }
        int b = -1; float bd = 26 / u; for (int i = 0; i < w.sites.length; i++) { float d = (float) Math.hypot(w.sites[i].x - px, w.sites[i].z - pz); if (d < bd) { bd = d; b = i; } } if (b < 0) b = label;
        if (b >= 0) { if (set && site == b) clear(); else put(w.sites[b].x, w.sites[b].z, b); g.save(); return; }
        boolean deep = w.waterAt(px, pz) - w.coarse(px, pz) > .6f && w.plane(World.P_ICE, px, pz) < .5f; way.road(px, pz, q); if (deep || Math.hypot(q[0] - px, q[1] - pz) * u < 8) { px = q[0]; pz = q[1]; } put(px, pz, -1); g.save();
    }
    private void look() { Vehicle v = g.v; way.guide(v.p[0], v.p[2], q); gx = q[0]; gz = q[1]; left = q[2]; trailN = way.trail(v.p[0], v.p[2], trail); }

    // ------------------------------------------------------------------ every frame while driving
    void update(float dt) {
        if (way == null) return; Vehicle v = g.v; float x = v.p[0], z = v.p[2];
        if (set && Math.hypot(wx - x, wz - z) < (site < 0 ? 15 : 22)) { g.say(site < 0 ? "You have reached your waypoint" : "You have reached " + name, 4); arrived++; clear(); g.save(); }
        if ((tick -= dt) < 0) { tick = .4f; if (set) look(); Route j = g.jobs.route; trailJobN = g.jobs.job != null && j.on ? j.trail(x, z, trailJob) : 0; }
        float want = 240 + 260 * Math.max(0, Math.min(1, (Math.abs(v.speed()) - 7) / 16)); half += (want - half) * Math.min(1, dt * .7f);
    }
    private float cx, cy, co, si, k, ox, oz;
    void draw(Ui ui, float x0, int mapTex) {
        if (way == null) return; Vehicle v = g.v; cx = x0 + SIZE / 2; cy = TOP + SIZE / 2; k = FACE / half; ox = v.p[0]; oz = v.p[2]; float yaw = v.yaw(); si = (float) Math.sin(yaw); co = (float) Math.cos(yaw);
        ui.panel(x0, TOP, SIZE, SIZE, 24, OffroadGame.INK, .72f); ui.use(mapTex); float u0 = ox / World.N, v0 = oz / World.N; for (int i = 0; i < 24; i++) { int j = (i + 1) % 24; ui.tri(cx, cy, u0, v0, cx + fx[i], cy + fy[i], mu(fx[i], fy[i]), mv(fx[i], fy[i]), cx + fx[j], cy + fy[j], mu(fx[j], fy[j]), mv(fx[j], fy[j]), SHADE, .80f); }
        float far = half * 1.45f; int n = 0; for (int pass = 0; pass < 2; pass++) { n = 0; for (int i = 0; i < w.roads.length; i++) { float[] r = w.roads[i]; int kd = w.roadKind[i]; for (int a = 0; a + 1 < r.length / 3; a += STEP, n += 3) { float dx = mid[n] - ox, dz = mid[n + 1] - oz, m = far + mid[n + 2]; if (dx * dx + dz * dz > m * m) continue; int b = Math.min(r.length / 3 - 1, a + STEP); for (int c = a * 3; c < b * 3; c += 3) { if (World.rutted(kd) && (c / 3 & 3) > 1) continue; if (pass == 0) seg(ui, r[c], r[c + 1], r[c + 3], r[c + 4], kd == 3 ? 10 : kd == 0 ? 7.5f : kd == 1 ? 5.4f : kd == 4 ? 3.6f : 4.4f, OffroadGame.INK, .8f); else seg(ui, r[c], r[c + 1], r[c + 3], r[c + 4], kd == 3 ? 6.4f : kd == 0 ? 4.4f : kd == 1 ? 2.8f : kd == 4 ? 1.7f : 2.2f, kd == 3 ? HIGH : kd == 0 ? SEALED : GRAVEL, 1); } } } }
        path(ui, trailJob, trailJobN, OffroadGame.AMBER, set ? 3.4f : 5.4f); if (set) path(ui, trail, trailN, PINK, 5.4f);
        for (int i = 0; i < w.sites.length; i++) { World.Site s = w.sites[i]; float x = sx(s.x - ox, s.z - oz), y = sy(s.x - ox, s.z - oz); if (Math.abs(x) > 76 || Math.abs(y) > 76 || Math.abs(x) + Math.abs(y) > 138) continue; x += cx; y += cy; if (s.kind == 1) { ui.panel(x - 10, y - 10, 20, 20, 6, OffroadGame.INK, 1); ui.icon("fuel", x - 8, y - 8, 16, 16, OffroadGame.WHITE, 1); } else { ui.icon("dot", x - 7, y - 7, 14, 14, OffroadGame.INK, 1); ui.icon("dot", x - 4.5f, y - 4.5f, 9, 9, OffroadGame.WHITE, 1); } }
        float nx = sx(0, -1) * 200, ny = sy(0, -1) * 200, f = pin(nx, ny, 75); ui.icon("dot", cx + nx * f - 11, cy + ny * f - 11, 22, 22, OffroadGame.INK, .85f); ui.text("N", cx + nx * f, cy + ny * f - 11, 19, 0, OffroadGame.WHITE, 1);
        if (trailJobN > 0) { float dx = g.jobs.route.tx - ox, dz = g.jobs.route.tz - oz, x = sx(dx, dz), y = sy(dx, dz); f = pin(x, y, INSET); target(ui, cx + x * f, cy + y * f, 1); }
        if (set) { float x = sx(wx - ox, wz - oz), y = sy(wx - ox, wz - oz); f = pin(x, y, INSET); mark(ui, cx + x * f, cy + y * f, 1); }
        ui.icon("dot", cx - 14, cy - 14, 28, 28, OffroadGame.INK, .75f); ui.spun("arrow", cx, cy, 20, 24, 0, OffroadGame.RED, 1);
    }
    /** the job: a round amber mark. The waypoint: a pink diamond */
    static void target(Ui ui, float x, float y, float s) { ui.icon("dot", x - 12 * s, y - 12 * s, 24 * s, 24 * s, OffroadGame.INK, 1); ui.icon("dot", x - 9 * s, y - 9 * s, 18 * s, 18 * s, OffroadGame.AMBER, 1); }
    static void mark(Ui ui, float x, float y, float s) { diamond(ui, x, y, 15 * s, OffroadGame.INK); diamond(ui, x, y, 11.5f * s, PINK); diamond(ui, x, y, 4.5f * s, OffroadGame.WHITE); }
    private static void diamond(Ui ui, float x, float y, float r, float[] c) { ui.line(x - r / 2, y - r / 2, x + r / 2, y + r / 2, r * 1.414f, c, 1); }
    private float sx(float dx, float dz) { return (dz * si - dx * co) * k; } private float sy(float dx, float dz) { return -(dx * si + dz * co) * k; }
    private float mu(float x, float y) { return (ox - (co * x + si * y) / k) / World.N; } private float mv(float x, float y) { return (oz + (si * x - co * y) / k) / World.N; }
    /** how much shorter an arm must be to stay on the map */
    private static float pin(float x, float y, float in) { float ax = Math.abs(x), ay = Math.abs(y); return Math.min(1, Math.min(in / Math.max(1e-3f, Math.max(ax, ay)), in * 1.78f / Math.max(1e-3f, ax + ay))); }
    /** the part already behind the car is left out, so the line always starts at the car */
    private void path(Ui ui, float[] p, int n, float[] c, float wide) { if (n < 4) return; int a = 2; while (a + 3 < n && a < 60) { float ex = p[a + 2] - p[a], ez = p[a + 3] - p[a + 1]; if ((ox - p[a]) * ex + (oz - p[a + 1]) * ez <= 0) break; a += 2; } for (int s = 0; s < 2; s++) { float x = ox, z = oz; for (int i = a; i + 1 < n; i += 2) { seg(ui, x, z, p[i], p[i + 1], s == 0 ? wide + 3 : wide, s == 0 ? OffroadGame.INK : c, 1); x = p[i]; z = p[i + 1]; if (Math.abs(x - ox) > half * 6 || Math.abs(z - oz) > half * 6) break; } } }
    /** a line in metres, cut off at the edge of the map: four sides and four slanted corners */
    private void seg(Ui ui, float ax, float az, float bx, float bz, float wide, float[] c, float al) {
        float x0 = sx(ax - ox, az - oz), y0 = sy(ax - ox, az - oz), x1 = sx(bx - ox, bz - oz), y1 = sy(bx - ox, bz - oz), t0 = 0, t1 = 1;
        if (Math.max(Math.abs(x0), Math.abs(y0)) > 70 || Math.max(Math.abs(x1), Math.abs(y1)) > 70) for (int i = 0; i < 8; i++) { float nx = i == 0 ? 1 : i == 1 ? -1 : i < 4 ? 0 : (i & 1) == 0 ? 1 : -1, ny = i < 2 ? 0 : i == 2 ? 1 : i == 3 ? -1 : i < 6 ? 1 : -1, lim = i < 4 ? FACE - 2 : 2 * FACE - 15, d0 = x0 * nx + y0 * ny - lim, d1 = x1 * nx + y1 * ny - lim; if (d0 > 0 && d1 > 0) return; if (d0 > 0) t0 = Math.max(t0, d0 / (d0 - d1)); else if (d1 > 0) t1 = Math.min(t1, d0 / (d0 - d1)); }
        if (t0 >= t1) return; float dx = x1 - x0, dy = y1 - y0; ui.line(cx + x0 + dx * t0, cy + y0 + dy * t0, cx + x0 + dx * t1, cy + y0 + dy * t1, wide, c, al);
    }
}

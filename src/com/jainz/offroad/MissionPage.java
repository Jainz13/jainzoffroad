package com.jainz.offroad;
/** The heavy missions on the jobs page, and the straps on the driving screen. */
final class MissionPage {
    private final OffroadGame g; boolean on; int pick; private Renderer.Prop lies; private float lx;
    MissionPage(OffroadGame g) { this.g = g; }
    private static final float[] W = OffroadGame.WHITE, INK = OffroadGame.INK, AMBER = OffroadGame.AMBER, ICE = OffroadGame.ICE, RED = OffroadGame.RED, GREEN = OffroadGame.GREEN;
    private float x() { return g.ui.W / 2 - 520; }
    private static float cx(int i) { return (i & 1) * 262; } private static float cy(int i) { return 112 + (i >> 1) * 85; }
    /** the two tabs in the head of the jobs page; true when this page is the one shown */
    boolean draw() {
        Ui u = g.ui; Jobs j = g.jobs; if (j.job != null) return false; float x = x(); tab("Jobs", x + 410, 140, !on); tab("Heavy missions", x + 556, 270, on); if (!on) return false; Missions b = j.big;
        for (int i = 0; i < Missions.LIST.length; i++) {
            String[] m = Missions.LIST[i]; boolean open = b.open(i), sel = i == pick, done = (b.done >> i & 1) != 0; float cx = x + cx(i), cy = cy(i); u.panel(cx, cy, 254, 77, 18, INK, .82f); if (sel) u.panel(cx, cy, 254, 77, 18, AMBER, .95f); float[] c = sel ? INK : W; float a = open ? 1 : .45f;
            u.text(m[0], cx + 16, cy + 9, fit(m[0], 26, 222), -1, c, a); u.text(tons(i), cx + 16, cy + 42, 24, -1, sel ? INK : ICE, a); dots(cx + 104, cy + 47, level(i), sel ? INK : AMBER, sel ? INK : W, a); if (done) u.text("Done", cx + 238, cy + 42, 24, 1, sel ? INK : GREEN, 1); else if (!open) u.text("Locked", cx + 238, cy + 42, 24, 1, c, .7f);
        }
        String[] m = Missions.LIST[pick]; float rx = x + 532, rw = 508; boolean open = b.open(pick), two = b.two(pick); u.panel(rx, 112, rw, 587, 24, INK, .86f); u.text(m[0], rx + 26, 126, fit(m[0], 40, rw - 52), -1, W, 1); u.text(m[1] + " to " + m[2], rx + 26, 176, 27, -1, ICE, 1);
        wrap(m[11], rx + 26, 220, 24, rw - 52); String[] k = {"Load", "Difficulty", "Best with", "Good to know"}; for (int i = 0; i < 4; i++) { float y = 340 + i * 43; u.text(k[i], rx + 26, y, 25, -1, W, .7f); if (i == 1) dots(rx + 196, y + 6, level(pick), AMBER, W, 1); else { String t = i == 0 ? tons(pick) + (m[5].equals("l") ? " on a low-loader" : " on a heavy trailer") : m[i == 2 ? 9 : 10]; u.text(t, rx + 196, y, fit(t, 25, rw - 222), -1, W, 1); } }
        if (!open) { u.text("Finish " + need() + " to open this one", rx + rw / 2, 590, 26, 0, AMBER, 1); return true; }
        for (int i = 0; i < (two ? 2 : 1); i++) { float bw = two ? 222 : rw - 52, bx = rx + 26 + i * 234, by = 540; u.panel(bx, by, bw, 140, 22, i == 0 ? AMBER : ICE, 1); u.text(!two ? "Take it" : i == 0 ? "Long and good" : "Short and rough", bx + bw / 2, by + 14, two ? 28 : 38, 0, INK, 1); u.text(km(b.way(pick, i == 1)), bx + bw / 2, by + (two ? 50 : 62), 26, 0, INK, 1); u.text("$" + pay(i == 1), bx + bw / 2, by + (two ? 86 : 94), 36, 0, INK, 1); }
        return true;
    }
    private void tab(String s, float x, float w, boolean sel) { g.ui.panel(x, 24, w, 66, 22, sel ? AMBER : INK, .95f); g.ui.text(s, x + w / 2, 40, 32, 0, sel ? INK : W, 1); }
    private String need() { int n = pick - 1 - g.jobs.big.count(); return n <= 1 ? "one more mission" : n + " more missions"; }
    private int pay(boolean hard) { return Math.round(Missions.num(pick, 8) * (hard ? 1.35f : 1) / 10) * 10; }
    private static int level(int i) { return (int) Missions.num(i, 7); }
    private static String tons(int i) { float t = Missions.num(i, 4) / 1000; return String.format(java.util.Locale.US, "%.1f t", t); }
    private static String km(float d) { return String.format(java.util.Locale.US, "%.1f km", d / 1000); }
    private void dots(float x, float y, int n, float[] c, float[] c0, float a) { for (int k = 0; k < 5; k++) g.ui.icon("dot", x + k * 21, y, 16, 16, k < n ? c : c0, k < n ? a : .22f * a); }
    private float fit(String s, float size, float wide) { float w = g.ui.width(s, size); return w <= wide ? size : size * wide / w; }
    private void wrap(String s, float x, float y, float size, float wide) { String line = ""; for (String t : s.split(" ")) { String n = line.length() == 0 ? t : line + " " + t; if (g.ui.width(n, size) > wide) { g.ui.text(line, x, y, size, -1, W, .95f); y += size + 7; line = t; } else line = n; } g.ui.text(line, x, y, size, -1, W, .95f); }
    /** a tap on the jobs page; true when it was for this page */
    boolean tap(float x, float y) {
        if (g.jobs.job != null) return false; float x0 = x(); if (g.in(x, y, x0 + 410, 18, 140, 78)) { on = false; return true; } if (g.in(x, y, x0 + 556, 18, 270, 78)) { on = true; return true; } if (!on) return false;
        for (int i = 0; i < Missions.LIST.length; i++) if (g.in(x, y, x0 + cx(i), cy(i), 254, 80)) { pick = i; return true; }
        if (!g.jobs.big.open(pick)) return true; boolean two = g.jobs.big.two(pick); for (int i = 0; i < (two ? 2 : 1); i++) if (g.in(x, y, x0 + 558 + i * 234, 536, two ? 222 : 456, 148)) { take(pick, i == 1); return true; } return true;
    }
    /** no question, no detour: the way is on the mini map at once */
    void take(int i, boolean hard) { Jobs j = g.jobs; j.take(j.big.make(i, hard)); g.say(j.say, 6); j.say = null; if (g.mini.waypoint()) g.mini.clear(); g.flags(); g.state = OffroadGame.DRIVE; g.save(); }
    /** how the straps are holding, at the right under the buttons; and the load that lies beside the road */
    void hud() {
        Jobs j = g.jobs; Missions b = j.big; if (b.lost == null ? lies != null : lies == null || lx != b.lost[0]) { if (lies != null) g.r.things.remove(lies); lies = null; if (b.lost != null) { lx = b.lost[0]; g.r.things.add(lies = new Renderer.Prop(j.loadOnTrailer, b.lost[0], b.lost[1], b.lost[2], b.lost[3], 400, false)); } }
        if (j.job == null || j.job.mission < 0 || j.stage != 1 || j.trailer == null) return; Ui u = g.ui; float x = g.R() - 236, y = 96; boolean off = b.lost != null; float[] c = off || b.straps < .35f ? RED : b.straps < .7f ? AMBER : GREEN; u.panel(x, y, 236, 74, 18, INK, .5f); u.text(off ? "Load is off" : "Straps", x + 16, y + 8, 23, -1, off ? RED : W, 1); u.text("Load " + Math.round(b.care() * 100) + "%", x + 220, y + 8, 23, 1, W, .9f);
        u.rect(x + 16, y + 40, 204, 7, W, .18f); u.rect(x + 16, y + 40, 204 * (off ? 0 : b.straps), 7, c, 1); float s = Math.min(1, b.strain); u.rect(x + 16, y + 55, 204, 5, W, .18f); u.rect(x + 16, y + 55, 204 * s, 5, s > .9f ? RED : s > .62f ? AMBER : ICE, 1);
    }
    // ---- saved beside the ordinary job, so older saved games open as they are
    void load(com.badlogic.gdx.Preferences p) { g.jobs.big.done = p.getLong("missions", 0); }
    void save(com.badlogic.gdx.Preferences p) { Jobs j = g.jobs; if (j == null || p == null) return; p.putLong("missions", j.big.done); if (g.state == OffroadGame.DRIVE || g.state == OffroadGame.JOBS || g.state == OffroadGame.MAP || g.back == OffroadGame.DRIVE && g.state != OffroadGame.GARAGE && g.state != OffroadGame.SHOP && g.state != OffroadGame.LOAD && g.state != OffroadGame.TRAVEL) { p.putInteger("mission", j.job == null ? -1 : j.job.mission); p.putBoolean("missionHard", j.job != null && j.job.hard); p.putFloat("straps", j.big.straps); if (j.job != null && j.job.mission >= 0) p.putFloat("care", j.big.care()); } }
    void resume(com.badlogic.gdx.Preferences p) { int i = p.getInteger("mission", -1); if (i < 0 || i >= Missions.LIST.length) return; g.jobs.again(g.jobs.big.make(i, p.getBoolean("missionHard", false)), p.getInteger("stage", 0), p.getFloat("care", 1)); g.jobs.big.straps = Math.max(.1f, p.getFloat("straps", 1)); g.jobs.helped = p.getBoolean("helped", false); }
}

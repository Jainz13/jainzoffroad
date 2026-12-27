package com.jainz.offroad;

import java.util.ArrayList;

/** Settings for vibration and stiff triggers, and buttons to try each effect by hand. Opened from the menu. */
final class FeelPage {
    private final OffroadGame g; private int run = -1; private float t; FeelPage(OffroadGame g) { this.g = g; }
    void open() { run = -1; g.state = OffroadGame.FEEL; } void close() { run = -1; g.state = OffroadGame.MENU; g.save(); }
    private float x() { return Math.max(40, g.ui.W / 2 - 560); } private float w() { return g.ui.W - 2 * x(); }
    private float bw() { return (w() - 3 * 14) / 4; } private float bx(int i) { return x() + (i % 4) * (bw() + 14); } private float by(int i) { return 252 + (i / 4) * 92; }

    /** what to feel now: only the effect that is being tried */
    Feel.Out step(float dt) { if (run < 0) return Feel.NOTHING; t += dt; Feel.Out o = Feel.test(run, t); if (o == Feel.NOTHING) run = -1; return o; }
    void draw() {
        Ui ui = g.ui; float x = x(), w = w(), h = (w - 14) / 2; ui.rect(0, 0, ui.W, Ui.H, OffroadGame.INK, .72f); ui.text("Vibration and triggers", x, 34, 50, -1, OffroadGame.WHITE, 1);
        ui.panel(x + w - 180, 30, 180, 66, 22, OffroadGame.AMBER, 1); ui.text("Back", x + w - 90, 42, 38, 0, OffroadGame.INK, 1);
        row("Stiff triggers", Feel.STIFF[g.feel.stiff], x, h); row("Vibration", Feel.VIBE[g.feel.vibe], x + h + 14, h);
        ui.text("Try each one. Hold the trigger halfway down while it runs.", x, 210, 26, -1, OffroadGame.ICE, .95f);
        for (int i = 0; i < Feel.TESTS.length; i++) { boolean on = run == i; ui.panel(bx(i), by(i), bw(), 78, 20, on ? OffroadGame.AMBER : OffroadGame.INK, on ? 1 : .82f); String s = Feel.TESTS[i]; float z = Math.min(29, 29 * (bw() - 20) / Math.max(1, ui.width(s, 29))); ui.text(s, bx(i) + bw() / 2, by(i) + 24, z, 0, on ? OffroadGame.INK : OffroadGame.WHITE, 1); }
        String[] n = {"Triggers", "Vibration", "Answer"}; float y = 452; for (int i = 0; i < 3; i++) { ui.text(n[i], x, y, 26, -1, OffroadGame.WHITE, .75f); y = lines(g.platform.feelInfo(i), x + 130, y, w - 130, 26) + 10; }
    }
    private void row(String a, String b, float x, float w) { Ui ui = g.ui; ui.panel(x, 118, w, 74, 20, OffroadGame.INK, .82f); ui.text(a, x + 24, 138, 32, -1, OffroadGame.WHITE, .9f); ui.text(b, x + w - 24, 138, 32, 1, OffroadGame.AMBER, 1); }
    /** words over as many lines as they need, returns where the next one starts */
    private float lines(String s, float x, float y, float w, float size) { ArrayList<String> l = new ArrayList<String>(); String c = ""; for (String q : s.split(" ")) { String u = c.length() == 0 ? q : c + " " + q; if (c.length() > 0 && g.ui.width(u, size) > w) { l.add(c); c = q; } else c = u; } l.add(c); for (String q : l) { g.ui.text(q, x, y, size, -1, OffroadGame.AMBER, 1); y += size + 6; } return y; }
    void tap(float px, float py) {
        float x = x(), w = w(), h = (w - 14) / 2; if (in(px, py, x + w - 190, 16, 210, 90)) { close(); return; }
        if (in(px, py, x, 112, h, 84)) { g.feel.stiff = (g.feel.stiff + 1) % Feel.STIFF.length; g.platform.stiff(g.feel.stiff > 0, true); g.save(); return; } if (in(px, py, x + h + 14, 112, h, 84)) { g.feel.vibe = (g.feel.vibe + 1) % Feel.VIBE.length; g.save(); return; }
        for (int i = 0; i < Feel.TESTS.length; i++) if (in(px, py, bx(i), by(i), bw(), 84)) { run = run == i ? -1 : i; t = 0; return; }
    }
    private static boolean in(float x, float y, float bx, float by, float bw, float bh) { return x >= bx && y >= by && x <= bx + bw && y <= by + bh; }
}

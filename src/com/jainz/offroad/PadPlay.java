package com.jainz.offroad;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

/** Plays the game with a controller: driving, moving through every page, the signs of the buttons on the screen and the page to change them. */
final class PadPlay {
    static final int PAGE = 20; final Pad pad = new Pad(); final Focus focus = new Focus(); private final OffroadGame g; private boolean on, mine, tab; private int was = -1, dir, asked = -1; private float seen, rep, askT, cx, cy, lookT, unhitchT, hintT = 30; private final float[] lastX = new float[64], lastY = new float[64];
    PadPlay(OffroadGame g) { this.g = g; }
    /** a pad is in use: the touch buttons of the driving screen are hidden. The next finger brings them back */
    boolean on() { return on; }
    /** a finger on the glass. Presses the pad makes itself don't count */
    void touched() { if (mine) return; if (on) { on = false; g.steerT = g.gasT = g.brkT = 0; g.pull = g.letOut = false; } }
    void load() { pad.restore(g.pref.getString("pad", "")); } private void save() { g.pref.putString("pad", pad.store()); g.pref.flush(); }
    private boolean hit(int b) { return (pad.hit >> b & 1) != 0; }

    /** every frame, before the state is played */
    void frame(float dt) {
        boolean late = g.time - seen > .25f; seen = g.time; int n = pad.poll(dt); if (late) pad.hit = 0; if (n > 0) { g.say("Controller connected", 2.5f); hintT = 30; } else if (n < 0) { boolean had = on; on = true; touched(); on = false; asked = -1; if (had && g.state == OffroadGame.DRIVE) { g.keyDown(Input.Keys.BACK); g.say("Controller lost", 3); } }
        if (pad.used()) on = true; if (!on) { was = -1; return; } unhitchT -= dt;
        if (g.state == OffroadGame.DRIVE) { was = g.state; buttons(dt); return; }
        page(dt);
    }

    // ------------------------------------------------------------------ driving
    boolean steers() { return on && Math.abs(pad.x) > .12f; }
    /** the exact places of stick and triggers, in place of fingers */
    void pedals(float dt) {
        if (!on) return; g.steerT = pad.steer(g.v.speed()); g.gasT = pad.pedal(Pad.GAS); g.brkT = pad.pedal(Pad.BRAKE); int w = pad.buttonOf(Pad.WINCH); g.pull = g.v.winchOn && w >= 0 && pad.does(Pad.WINCH) && pad.held(w) > .22f; g.letOut = g.v.winchOn && pad.does(Pad.OUT); look(dt); hintT -= dt;
    }
    private void look(float dt) { float x = pad.rightX, y = pad.rightY; if (x == 0 && y == 0) { if (lookT > 0) { lookT = 0; g.offIdle = Math.max(g.offIdle, 1.2f); } return; } lookT = 1; x *= .4f + .6f * Math.abs(x); y *= .4f + .6f * Math.abs(y); g.offYaw += x * 2.9f * dt; g.offPitch = Math.max(-.6f, Math.min(1, g.offPitch + y * 1.5f * dt * (g.state == OffroadGame.DRIVE && g.camMode >= 2 ? -1 : 1))); g.offIdle = 0; }
    private void gear(int d) { Vehicle v = g.v; int n = Math.max(-1, Math.min(1, v.gearMode + d)); if (n == v.gearMode) return; if (n == 0 || n * v.speed() > -2.5f) v.gearMode = n; else g.say("Slow down before changing direction", 2); }
    private void buttons(float dt) {
        Vehicle v = g.v; float sp = Math.abs(v.speed());
        if (pad.did(Pad.MENU)) { g.keyDown(Input.Keys.BACK); return; } if (pad.did(Pad.MAP)) { g.openMap(); return; } if (pad.did(Pad.JOBS)) { g.openJobs(); return; } if (pad.did(Pad.RECOVER)) { g.recover(); return; }
        if (pad.did(Pad.ACT)) { if (!v.winchOn && g.jobs.action() != null) { g.jobs.act(); if (g.jobs.say != null) { g.say(g.jobs.say, g.jobs.sayT); g.jobs.say = null; } g.flags(); g.save(); } else if (v.trailer != null && !v.winchOn && sp < 1) { if (unhitchT > 0) unhitch(); else { unhitchT = 4; g.say("Press again to take the trailer off", 4); } } else if (sp < 1 && !v.winchOn) { g.openJobs(); return; } }
        if (pad.did(Pad.TRAILER) && v.trailer != null) { if (sp < 1) unhitch(); else g.say("Stop before you unhitch", 2); }
        if (pad.did(Pad.HAND)) g.hand = !g.hand; if (pad.did(Pad.CAM)) { g.camMode = (g.camMode + 1) % 4; g.offYaw = g.offPitch = 0; } if (pad.did(Pad.VIEW)) g.offYaw = g.offPitch = 0; if (pad.did(Pad.GEAR_DOWN)) gear(-1); if (pad.did(Pad.GEAR_UP)) gear(1);
        if (pad.did(Pad.LOW)) { if (v.drive == Vehicle.H4 && sp > 4) { g.say("Low range goes in below 15 km/h", 2); v.drive = Vehicle.H2; } else v.drive = (v.drive + 1) % 3; if (g.msgT <= 0 || v.drive != Vehicle.H2) g.say(new String[]{"Rear wheels only", "Four wheels, normal gears", "Four wheels, crawling gears"}[v.drive], 1.8f); }
        if (pad.did(Pad.DIFFS)) { v.lockers = !v.lockers; g.say(v.lockers ? "Front and rear diffs locked" : "Diffs open", 1.8f); } if (pad.did(Pad.LAMPS)) { if (!g.lamps) { g.lamps = true; g.bar = false; } else if (!g.bar) g.bar = true; else g.lamps = g.bar = false; }
        if (g.ai != null) { if (pad.did(Pad.CRUISE)) g.ai.tapCruise(v, g.hand); if (pad.did(Pad.AUTO)) g.ai.tapAuto(v, g.jobs, g.hand, g.steerT); if (g.ai.say != null) { g.say(g.ai.say, g.ai.sayT); g.ai.say = null; } }
        // the winch: press to hook, then hold to pull and tap to release
        if (v.winchOn) { if (pad.let(Pad.WINCH) && !tab && pad.held(pad.buttonOf(Pad.WINCH)) <= .22f) { v.unhook(); g.pull = g.letOut = false; g.say("Rope off", 1.5f); } if (pad.let(Pad.WINCH)) tab = false; } else if (pad.did(Pad.WINCH)) { if (v.hook(false)) { tab = pad.does(Pad.WINCH); g.say("Hooked " + Math.round(v.ropeNow) + " m away", 3); } else g.say("No tree or rock within " + Math.round(v.s.rope) + " m of either end", 3); }
    }
    private void unhitch() { g.v.trailer.handbrake = true; g.v.trailer = null; unhitchT = 0; g.say("Trailer off", 2); }

    // ------------------------------------------------------------------ pages
    /** asks the page's touch code for its boxes */
    private void boxes() { int own = g.own[11], sure = g.sure; focus.clear(); focus.asking = true; try { g.probe(); } finally { focus.asking = false; g.own[11] = own; g.sure = sure; } }
    private void press(float x, float y) { int sx = (int) (x * Gdx.graphics.getWidth() / g.ui.W), sy = (int) (y * Gdx.graphics.getHeight() / Ui.H); mine = true; try { g.touchDown(sx, sy, 11, 0); g.touchUp(sx, sy, 11, 0); } finally { mine = false; } }
    private void page(float dt) {
        int s = g.state; boolean big = s == OffroadGame.MAP; boxes(); if (s != was) { was = s; dir = 0; if (big) { cx = g.L() + 60 + g.v.p[0] * 672 / World.N; cy = 24 + g.v.p[2] * 672 / World.N; } else first(s); } else if (!big) focus.keep();
        if (asked >= 0) { askT -= dt; for (int b = 0; b < Pad.BUTTONS; b++) if (hit(b)) { if (pad.bind(asked, b)) save(); else g.say(Pad.NAME[pad.map[b]] + " needs a button. Give it another one first", 4); asked = -1; return; } if (askT < 0 || s != PAGE) asked = -1; return; }
        int d = hit(Pad.UP) ? 1 : hit(Pad.DOWN) ? 2 : hit(Pad.LEFT) ? 3 : hit(Pad.RIGHT) ? 4 : 0, h = (pad.down >> Pad.UP & 1) != 0 ? 1 : (pad.down >> Pad.DOWN & 1) != 0 ? 2 : (pad.down >> Pad.LEFT & 1) != 0 ? 3 : (pad.down >> Pad.RIGHT & 1) != 0 ? 4 : 0;
        if (big) { cx += pad.x * (.35f + .65f * Math.abs(pad.x)) * 620 * dt; cy += pad.y * (.35f + .65f * Math.abs(pad.y)) * 620 * dt; cx = Math.max(8, Math.min(g.ui.W - 8, cx)); cy = Math.max(8, Math.min(712, cy)); }
        else if (h == 0 && Math.max(Math.abs(pad.x), Math.abs(pad.y)) > (dir > 0 ? .4f : .6f)) h = Math.abs(pad.y) >= Math.abs(pad.x) ? pad.y < 0 ? 1 : 2 : pad.x < 0 ? 3 : 4;
        if (h != dir) { dir = h; rep = .38f; if (h != 0) d = h; } else if (h != 0 && (rep -= dt) < 0) { rep = .12f; d = h; }
        if (d != 0) { if (big) { focus.x = cx; focus.y = cy; focus.w = focus.h = 0; } if (focus.move(d == 3 ? -1 : d == 4 ? 1 : 0, d == 1 ? -1 : d == 2 ? 1 : 0, big ? 500 : 1e9f) && big) { cx = focus.midX(); cy = focus.midY(); } }
        if (s != PAGE) look(dt); if (s < 64) { lastX[s] = focus.midX(); lastY[s] = focus.midY(); }
        if (hit(Pad.CROSS)) { if (big) press(cx, cy); else if (focus.on) press(focus.midX(), focus.midY()); } else if (hit(Pad.CIRCLE)) { if (s != OffroadGame.GARAGE) g.keyDown(Input.Keys.BACK); } else if (hit(Pad.OPTIONS)) { if (s == OffroadGame.GARAGE) { g.back = OffroadGame.GARAGE; g.state = OffroadGame.MENU; } else g.keyDown(Input.Keys.BACK); } else if (big && hit(Pad.CREATE)) g.keyDown(Input.Keys.BACK);
        if (g.state == s && g.state != OffroadGame.TRAVEL && g.state != OffroadGame.DRIVE) { boxes(); if (!big) focus.keep(); }
    }
    /** where the highlight starts: where it was in garage and menu, else at the main button */
    private void first(int s) { if (s < 64 && lastX[s] != 0 && (s == OffroadGame.GARAGE || s == OffroadGame.MENU)) focus.near(lastX[s], lastY[s]); else if (s == OffroadGame.GARAGE) focus.near(g.R() - 135, 643); else if (s == OffroadGame.JOBS) focus.near(g.ui.W / 2, 164); else if (s == OffroadGame.SHOP) focus.near(g.L() + 100, 170); else if (s == PAGE) focus.near(g.L() + 60, 130); else focus.near(g.ui.W / 2 - 200, 150); }

    // ------------------------------------------------------------------ drawing
    /** on top of the page: the highlight or the cursor, and what the buttons do */
    void draw() {
        if (!on || g.state == OffroadGame.DRIVE || g.state == OffroadGame.TRAVEL || g.state == OffroadGame.LOAD) return; Ui ui = g.ui; float a = .75f + .25f * (float) Math.sin(g.time * 5); boolean big = g.state == OffroadGame.MAP;
        if (big) { boolean b = focus.at(cx, cy, 500) >= 0; if (b) ring(a); for (int i = 0; i < 2; i++) { float[] c = i == 0 ? OffroadGame.INK : OffroadGame.WHITE; float t = i == 0 ? 7 : 3; ui.line(cx - 22, cy, cx - 8, cy, t, c, 1); ui.line(cx + 8, cy, cx + 22, cy, t, c, 1); ui.line(cx, cy - 22, cx, cy - 8, t, c, 1); ui.line(cx, cy + 8, cx, cy + 22, t, c, 1); circle(cx, cy, 14, t, c, 1); } }
        else if (focus.on && asked < 0) ring(a);
        if (asked >= 0) return; String[] t = {big ? focus.at(cx, cy, 500) >= 0 ? "Press" : "Set waypoint" : "Select", g.state == OffroadGame.GARAGE ? "Menu" : "Back"}; int[] b = {Pad.CROSS, g.state == OffroadGame.GARAGE ? Pad.OPTIONS : Pad.CIRCLE}; float w = 24; for (int i = 0; i < 2; i++) w += ui.width(t[i], 20) + 48; float x = g.R() - w, y = 689; ui.panel(x, y, w, 29, 14, OffroadGame.INK, .8f); x += 14; for (int i = 0; i < 2; i++) { sign(b[i], x + 12, y + 14.5f, 22, 1); ui.text(t[i], x + 28, y + 4, 20, -1, OffroadGame.WHITE, 1); x += ui.width(t[i], 20) + 48; }
    }
    /** a white frame with a dark edge, fitted to the plate that is drawn inside the touch box */
    private void ring(float a) { Ui ui = g.ui; float x = focus.x, y = focus.y, w = focus.w, h = focus.h; int k = -1; float best = .42f; for (int i = 0; i < ui.plates * 4; i += 4) { float px = ui.plate[i], py = ui.plate[i + 1], pw = ui.plate[i + 2], ph = ui.plate[i + 3], ow = Math.min(x + w, px + pw) - Math.max(x, px), oh = Math.min(y + h, py + ph) - Math.max(y, py); if (ow <= 0 || oh <= 0) continue; float same = ow * oh / (w * h + pw * ph - ow * oh); if (same >= best) { best = same; k = i; } } if (k >= 0) { x = ui.plate[k]; y = ui.plate[k + 1]; w = ui.plate[k + 2]; h = ui.plate[k + 3]; } frame(x - 4, y - 4, w + 8, h + 8, 24, 8, OffroadGame.INK, .9f); frame(x - 4, y - 4, w + 8, h + 8, 24, 4, OffroadGame.WHITE, a); }
    private void frame(float x, float y, float w, float h, float r, float t, float[] c, float a) { Ui ui = g.ui; r = Math.min(r, Math.min(w, h) / 2); float ox = x + w - r, oy = y + r, px = 0, py = 0, fx = 0, fy = 0; for (int i = 0; i < 24; i++) { int q = i / 6; double an = Math.PI / 2 * (q + (i % 6) / 5.0); ox = q == 0 || q == 3 ? x + w - r : x + r; oy = q < 2 ? y + h - r : y + r; float nx = ox + r * (float) Math.cos(an), ny = oy + r * (float) Math.sin(an); if (i == 0) { fx = nx; fy = ny; } else ui.line(px, py, nx, ny, t, c, a); px = nx; py = ny; } ui.line(px, py, fx, fy, t, c, a); }
    private void circle(float x, float y, float r, float t, float[] c, float a) { for (int i = 0; i < 20; i++) { double p = Math.PI / 10 * i, q = Math.PI / 10 * (i + 1.25); g.ui.line(x + r * (float) Math.cos(p), y + r * (float) Math.sin(p), x + r * (float) Math.cos(q), y + r * (float) Math.sin(q), t, c, a); } }
    private static final float[] ROSE = {.98f, .55f, .78f, 1}, BLUE = {.55f, .72f, 1, 1}, CORAL = {1, .50f, .46f, 1}, MINT = {.42f, .88f, .72f, 1}, GOLD = {1, .82f, .30f, 1}, GREY = {.34f, .38f, .45f, 1};
    /** the sign of a button, drawn round a point, s high */
    void sign(int b, float x, float y, float s, float a) {
        Ui ui = g.ui; float[] W = OffroadGame.WHITE, I = OffroadGame.INK; boolean ps = pad.playstation(); float r = s / 2, t = Math.max(2, s * .10f);
        if (b < 0) { ui.line(x - r * .5f, y, x + r * .5f, y, t, W, a * .5f); return; }
        if (b < 4) { ui.icon("dot", x - r - 1, y - r - 1, s + 2, s + 2, GREY, a); ui.icon("dot", x - r + 1, y - r + 1, s - 2, s - 2, I, a); float q = s * .24f; if (!ps) { ui.text(new String[]{"A", "B", "X", "Y"}[b], x, y - s * .41f, s * .74f, 0, b == 0 ? MINT : b == 1 ? CORAL : b == 2 ? BLUE : GOLD, a); return; }
            if (b == Pad.CROSS) { ui.line(x - q, y - q, x + q, y + q, t, BLUE, a); ui.line(x - q, y + q, x + q, y - q, t, BLUE, a); } else if (b == Pad.CIRCLE) circle(x, y, s * .27f, t, CORAL, a); else if (b == Pad.SQUARE) { float e = q + t / 2; ui.line(x - e, y - q, x + e, y - q, t, ROSE, a); ui.line(x - e, y + q, x + e, y + q, t, ROSE, a); ui.line(x - q, y - q, x - q, y + q, t, ROSE, a); ui.line(x + q, y - q, x + q, y + q, t, ROSE, a); } else { float u = y - s * .30f, d = y + s * .19f, k = s * .30f, e = t * .45f; ui.line(x + e * .5f, u - e, x - k - e * .5f, d + e, t, MINT, a); ui.line(x - e * .5f, u - e, x + k + e * .5f, d + e, t, MINT, a); ui.line(x - k - e, d, x + k + e, d, t, MINT, a); } return; }
        if (b >= Pad.UP && b <= Pad.RIGHT) { float q = s * .17f, l = r * .95f; ui.rect(x - q, y - l, 2 * q, 2 * l, W, a * .45f); ui.rect(x - l, y - q, l - q, 2 * q, W, a * .45f); ui.rect(x + q, y - q, l - q, 2 * q, W, a * .45f); if (b == Pad.UP) ui.rect(x - q, y - l, 2 * q, l - q * .4f, OffroadGame.AMBER, a); else if (b == Pad.DOWN) ui.rect(x - q, y + q * .4f, 2 * q, l - q * .4f, OffroadGame.AMBER, a); else if (b == Pad.LEFT) ui.rect(x - l, y - q, l - q * .4f, 2 * q, OffroadGame.AMBER, a); else ui.rect(x + q * .4f, y - q, l - q * .4f, 2 * q, OffroadGame.AMBER, a); return; }
        if (b == Pad.L3 || b == Pad.R3) { ui.icon("dot", x - r, y - r, s, s, W, a); ui.icon("dot", x - r + t * .8f, y - r + t * .8f, s - t * 1.6f, s - t * 1.6f, I, a); ui.text(ps ? b == Pad.L3 ? "L3" : "R3" : b == Pad.L3 ? "LS" : "RS", x, y - s * .30f, s * .54f, 0, W, a); return; }
        if (b == Pad.TOUCH) { ui.panel(x - r * 1.35f, y - r * .75f, r * 2.7f, r * 1.5f, r * .3f, W, a); ui.panel(x - r * 1.35f + t * .7f, y - r * .75f + t * .7f, r * 2.7f - t * 1.4f, r * 1.5f - t * 1.4f, r * .25f, I, a); ui.icon("dot", x - r * .35f, y - r * .35f, r * .7f, r * .7f, W, a); return; }
        if (b == Pad.CREATE || b == Pad.OPTIONS) { ui.panel(x - r * .72f, y - r, r * 1.44f, s, r * .7f, W, a); if (b == Pad.OPTIONS) for (int i = -1; i < 2; i++) ui.line(x - r * .38f, y + i * r * .34f, x + r * .38f, y + i * r * .34f, t * .8f, I, a); else if (ps) { ui.line(x, y - r * .5f, x, y + r * .35f, t * .8f, I, a); ui.line(x - r * .42f, y - r * .3f, x - r * .22f, y + r * .3f, t * .8f, I, a); ui.line(x + r * .42f, y - r * .3f, x + r * .22f, y + r * .3f, t * .8f, I, a); } else { ui.rect(x - r * .4f, y - r * .4f, r * .55f, r * .55f, I, a); ui.rect(x - r * .1f, y - r * .1f, r * .5f, r * .5f, I, a * .7f); } return; }
        ui.panel(x - r * 1.2f, y - r * .8f, r * 2.4f, r * 1.6f, b >= Pad.L2 ? r * .7f : r * .4f, W, a); ui.text(new String[]{ps ? "L1" : "LB", ps ? "R1" : "RB", ps ? "L2" : "LT", ps ? "R2" : "RT"}[b - 4], x, y - s * .34f, s * .60f, 0, I, a);
    }
    private float hint(int act, String t, float x, float y) { int b = pad.buttonOf(act); Ui ui = g.ui; float w = ui.width(t, 24) + 62; ui.panel(x, y, w, 42, 20, OffroadGame.INK, .62f); sign(b, x + 26, y + 21, 28, 1); ui.text(t, x + 48, y + 8, 24, -1, OffroadGame.WHITE, 1); return w + 10; }
    private void state(String ic, String t, int act, float x, boolean lit, float[] col, float signs) { Ui ui = g.ui; ui.panel(x, 640, 78, 46, 16, lit ? col : OffroadGame.INK, lit ? .92f : .42f); float[] c = lit ? OffroadGame.INK : OffroadGame.WHITE; if (ic != null) ui.icon(ic, x + 23, 647, 32, 32, c, lit ? 1 : .7f); else ui.text(t, x + 39, 652, t.length() > 5 ? 18 : 22, 0, c, lit ? 1 : .8f); if (signs > .01f) sign(pad.buttonOf(act), x + 39, 620, 26, signs); }
    /** the lower half of the driving screen when no touch buttons are needed: gear, drive, diffs and the rest at a glance */
    void hud() {
        Ui ui = g.ui; Vehicle v = g.v; float[] I = OffroadGame.INK, W = OffroadGame.WHITE, A = OffroadGame.AMBER; float signs = Math.max(0, Math.min(1, Math.abs(v.speed()) < 1 ? 1 : hintT)); float x = ui.W / 2 - 372;
        ui.panel(x, 640, 132, 46, 16, I, .5f); String[] gn = {"R", "N", "D"}; for (int i = 0; i < 3; i++) { boolean o = v.gearMode == i - 1; if (o) ui.panel(x + 4 + i * 42, 644, 40, 38, 13, A, 1); ui.text(gn[i], x + 24 + i * 42, 648, 30, 0, o ? I : W, o ? 1 : .6f); } if (signs > .01f) { sign(pad.buttonOf(Pad.GEAR_DOWN), x + 26, 620, 26, signs); sign(pad.buttonOf(Pad.GEAR_UP), x + 106, 620, 26, signs); }
        x += 142; state(null, new String[]{"2H", "4H", "4L"}[v.drive], Pad.LOW, x, v.drive == Vehicle.L4, A, signs); state("lock", null, Pad.DIFFS, x + 86, v.lockers, A, signs); state("winch", null, Pad.WINCH, x + 172, v.winchOn, A, signs); state("hand", null, Pad.HAND, x + 258, g.hand, OffroadGame.RED, signs); state("light", null, Pad.LAMPS, x + 344, g.lamps, g.bar ? W : A, signs);
        boolean cr = g.ai != null && g.ai.cruise, au = g.ai != null && g.ai.auto; state(null, cr ? Math.round(g.ai.set) + " km/h" : "Cruise", Pad.CRUISE, x + 430, cr, A, signs); state(null, "Auto", Pad.AUTO, x + 516, au, A, signs);
        String act = v.winchOn ? null : g.jobs.action();
        if (act != null) { float w = ui.width(act, 40) + 100; ui.panel(ui.W / 2 - w / 2, 518, w, 74, 26, A, 1); sign(pad.buttonOf(Pad.ACT), ui.W / 2 - w / 2 + 44, 555, 42, 1); ui.text(act, ui.W / 2 - w / 2 + 76, 532, 40, -1, I, 1); }
        else if (v.winchOn) { float t = Math.min(1, v.ropeF / v.s.winchN), w = 0; String[] q = {g.pull ? "Pulling" : "Hold to pull", "Tap to let go", g.letOut ? "Letting out" : "Let out"}; for (String s : q) w += ui.width(s, 24) + 72; float y = 548, hx = ui.W / 2 - w / 2; ui.rect(ui.W / 2 - 150, 534, 300, 6, W, .25f); ui.rect(ui.W / 2 - 150, 534, 300 * t, 6, t > .9f ? OffroadGame.RED : A, 1); hx += hint(Pad.WINCH, q[0], hx, y); hx += hint(Pad.WINCH, q[1], hx, y); hint(Pad.OUT, q[2], hx, y); }
        else if (signs > .01f && Math.abs(v.speed()) < 1) { float w = ui.width("Map", 24) + ui.width("Menu", 24) + 144 + (g.jobs.job == null ? ui.width("Pick a job", 24) + 72 : 0), hx = ui.W / 2 - w / 2; if (g.jobs.job == null) hx += hint(Pad.ACT, "Pick a job", hx, 548); hx += hint(Pad.MAP, "Map", hx, 548); hint(Pad.MENU, "Menu", hx, 548); }
    }

    // ------------------------------------------------------------------ the controller page
    void open() { g.state = PAGE; g.msgT = 0; asked = -1; }
    private float rowX(int i) { return g.L() + (i / 10) * 308; } private float rowY(int i) { return 112 + (i % 10) * 57; }
    private float sideX() { return g.L() + 640; } private float sideW() { return g.R() - sideX(); }
    void show() {
        Ui ui = g.ui; float[] I = OffroadGame.INK, W = OffroadGame.WHITE, A = OffroadGame.AMBER; ui.rect(0, 0, ui.W, Ui.H, I, .70f); float l = g.L(), x = sideX(), w = sideW(); ui.text("Controller", l, 22, 56, -1, W, 1);
        String n = pad.connected() ? pad.name().length() == 0 ? "Connected" : pad.name() : "None connected. Pair one in the phone's Bluetooth settings"; boolean told = g.msgT > 0 && g.msg.length() > 0; if (told) n = g.msg; float room = g.R() - 210 - l - 262; ui.text(n, l + 262, 42, 26 * Math.min(1, room / Math.max(1, ui.width(n, 26))), -1, told ? A : OffroadGame.ICE, 1); ui.panel(g.R() - 190, 18, 190, 70, 22, A, 1); ui.text("Back", g.R() - 95, 32, 38, 0, I, 1);
        for (int i = 0; i < Pad.ACTIONS; i++) { boolean q = asked == i; ui.panel(rowX(i), rowY(i), 298, 50, 16, q ? A : I, q ? 1 : .8f); ui.text(q ? "Press a button" : Pad.NAME[i], rowX(i) + 18, rowY(i) + 11, 25, -1, q ? I : W, 1); if (!q) sign(pad.buttonOf(i), rowX(i) + 262, rowY(i) + 25, 32, 1); }
        // everything that moves, live
        ui.panel(x, 112, w, 392, 22, I, .8f); float m = x + w / 2, s = Math.min(1, w / 520); bar(m - 196 * s, "Brake", pad.left, Pad.L2); bar(m + 196 * s, "Gas", pad.right, Pad.R2); boolean ps = pad.playstation();
        light(Pad.L1, m - 196 * s, 218); light(Pad.R1, m + 196 * s, 218); light(Pad.CREATE, m - 100 * s, 196); light(Pad.TOUCH, m, 176); light(Pad.OPTIONS, m + 100 * s, 196); float dx = m - 180 * s, bx = m + 180 * s; light(Pad.UP, dx, 266); light(Pad.DOWN, dx, 346); light(Pad.LEFT, dx - 40, 306); light(Pad.RIGHT, dx + 40, 306); light(Pad.TRIANGLE, bx, 266); light(Pad.CROSS, bx, 346); light(Pad.SQUARE, bx - 40, 306); light(Pad.CIRCLE, bx + 40, 306);
        stick(m - 78 * s, 398, pad.x, pad.y, Pad.L3); stick(m + 78 * s, 398, pad.rightX, pad.rightY, Pad.R3); ui.text("Steer", m - 78 * s, 468, 21, 0, OffroadGame.ICE, 1); ui.text("Look", m + 78 * s, 468, 21, 0, OffroadGame.ICE, 1);
        ui.panel(x, 518, w, 66, 20, I, .8f); ui.text("Steering", x + 24, 535, 30, -1, W, .9f); ui.text(Pad.FEEL[pad.feel], x + w - 24, 535, 30, 1, A, 1); ui.panel(x, 596, w, 66, 20, I, .8f); ui.text("Back to standard buttons", x + w / 2, 613, 30 * Math.min(1, (w - 40) / 320), 0, W, 1);
    }
    private void bar(float x, String t, float v, int b) { Ui ui = g.ui; ui.panel(x - 40, 126, 80, 62, 14, OffroadGame.WHITE, .12f); if (v > .02f) { float h = Math.max(6, 62 * v); ui.panel(x - 40, 126 + 62 - h, 80, h, 14, OffroadGame.AMBER, .9f); } sign(b, x, 146, 26, 1); ui.text(Math.round(v * 100) + "", x, 164, 20, 0, OffroadGame.WHITE, 1); }
    private void light(int b, float x, float y) { boolean d = (pad.down >> b & 1) != 0; if (d) g.ui.icon("dot", x - 25, y - 25, 50, 50, OffroadGame.AMBER, 1); sign(b, x, y, 32, 1); }
    private void stick(float x, float y, float sx, float sy, int b) { Ui ui = g.ui; boolean d = (pad.down >> b & 1) != 0; ui.icon("dot", x - 58, y - 58, 116, 116, OffroadGame.WHITE, .12f); ui.icon("dot", x - 26 + sx * 36, y - 26 + sy * 36, 52, 52, d ? OffroadGame.AMBER : OffroadGame.WHITE, 1); ui.icon("dot", x - 20 + sx * 36, y - 20 + sy * 36, 40, 40, GREY, 1); }
    void tap(float x, float y) {
        if (g.in(x, y, g.R() - 204, 8, 220, 90)) { asked = -1; g.state = OffroadGame.MENU; return; }
        for (int i = 0; i < Pad.ACTIONS; i++) if (g.in(x, y, rowX(i), rowY(i), 298, 54)) { if (!pad.connected()) { g.say("Connect a controller first", 3); return; } asked = i; askT = 8; return; }
        if (g.in(x, y, sideX(), 514, sideW(), 74)) { pad.feel = (pad.feel + 1) % 3; save(); return; } if (g.in(x, y, sideX(), 592, sideW(), 74)) { pad.standard(); save(); g.say("Standard buttons are back", 3); return; } if (!focus.asking) asked = -1;
    }
}

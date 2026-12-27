package com.jainz.offroad;

import java.util.ArrayList;

/** The menu: four pages of big rows on the left, what to do next on the right. A row knows its name, its page, what it says now and what a tap does; other parts of the game add theirs with add(). */
final class MenuPage {
    static final int PICTURE = 0, DRIVING = 1, CONTROLS = 2, GAME = 3; static final String[] TAB = {"Picture", "Driving", "Controls and feel", "Game"};
    abstract static class Row { final int page; final String name; Row(int page, String name) { this.page = page; this.name = name; } abstract String value(); abstract void tap(); /** shown at all just now */ boolean there() { return true; } }
    private final OffroadGame g; private final ArrayList<Row> rows = new ArrayList<Row>(); private final ArrayList<Row> now = new ArrayList<Row>(); int tab; String note = "";
    MenuPage(OffroadGame g) { this.g = g; fill(); }
    void add(Row r) { Row old = find(r.name); if (old != null) rows.set(rows.indexOf(old), r); else rows.add(r); }
    Row find(String name) { for (Row r : rows) if (r.name.equals(name)) return r; return null; }
    void open(int back) { g.back = back; g.state = OffroadGame.MENU; note = ""; }
    /** the next page, or the one before */
    void turn(int d) { tab = (tab + d + TAB.length) % TAB.length; note = ""; }
    private static String on(boolean b) { return b ? "On" : "Off"; }

    private void fill() {
        add(new Row(PICTURE, "Picture quality") { String value() { return g.quals[g.qual].name; } void tap() { g.qual = (g.qual + 1) % 3; g.r.dynScale = 1; g.quality(); } });
        add(new Row(PICTURE, "Frame rate") { String value() { return "" + g.rate.chosen(); } void tap() { g.rate.pick = (g.rate.pick + 1) % 3; g.r.dynScale = 1; g.r.pace.fresh(); g.quality(); g.platform.rate(g.rate.chosen()); int hz = g.platform.hertz(); if (g.rate.pick == 2) note = hz > 0 && hz < 100 ? "This screen shows at most " + hz : "Smoothest, with a slightly softer picture"; } });
        add(new Row(PICTURE, "Contact shadows") { String value() { return on(g.r.contact); } void tap() { g.r.contact = !g.r.contact; } boolean there() { return g.qual == 2; } });
        add(new Row(PICTURE, "Picture shape") { String value() { return OffroadGame.SHAPE[g.shape]; } void tap() { g.shape ^= 1; g.platform.shape(g.shape); } });
        add(new Row(PICTURE, "Weather") { String value() { return OffroadGame.WEATHER[g.weather]; } void tap() { g.weather = (g.weather + 1) % 4; g.wxT = 190; if (g.weather != 3) g.setSky(true); } });
        add(new Row(PICTURE, "Time of day") { String value() { return Env.all()[g.tod].name; } void tap() { g.tod = (g.tod + 1) % 3; g.setSky(true); g.lamps = g.tod != 2; } });
        add(new Row(PICTURE, "Speed readout") { String value() { return on(g.showFps); } void tap() { g.showFps = !g.showFps; } });
        add(new Row(PICTURE, "Show game on") { String value() { return g.platform.screens() == 1 ? "Phone" : "Monitor"; } void tap() { g.platform.otherScreen(); } boolean there() { return g.platform.screens() != 0; } });
        add(new Row(DRIVING, "Grip and stability help") { String value() { return on(g.help); } void tap() { g.help = !g.help; note = g.help ? "" : "Off is for experts: wheels lock and spin"; } });
        add(new Row(DRIVING, "Steering") { String value() { return OffroadGame.STEER[g.steerMode]; } void tap() { boolean none = g.steerMode == 1 && !g.platform.canTilt(); g.steerMode = none ? 0 : (g.steerMode + 1) % 3; if (none) note = "This phone has no tilt sensor"; g.tilt.centre(); } });
        add(new Row(DRIVING, "Tilt sensitivity") { String value() { return TiltSteer.FEEL[g.tilt.feel]; } void tap() { g.tilt.feel = (g.tilt.feel + 1) % 3; } });
        add(new Row(DRIVING, "Wheel display") { String value() { return on(g.wheels.on); } void tap() { g.wheels.on = !g.wheels.on; note = g.wheels.on ? "Four wheels beside the speed show the grip" : ""; } });
        add(new Row(DRIVING, "Damage") { String value() { return on(g.damageOn); } void tap() { g.damageOn = !g.damageOn; g.v.fragile = g.damageOn; } });
        add(new Row(CONTROLS, "Controller") { String value() { return "Open"; } void tap() { g.pads.open(); } });
        add(new Row(CONTROLS, "Vibration and triggers") { String value() { return "Open"; } void tap() { g.feelPage.open(); } });
        add(new Row(GAME, "Sound") { String value() { return on(g.sound); } void tap() { g.sound = !g.sound; } });
        add(new Row(GAME, "Unlimited cash") { String value() { return on(g.jobs != null && g.jobs.free); } void tap() { g.jobs.free = !g.jobs.free; } });
    }

    // ---- places: up to six rows below each other, more stand in two columns
    private float x0() { return Math.max(g.L(), g.ui.W / 2 - 600); } private float x1() { return Math.min(g.R(), g.ui.W / 2 + 600) - 330; } private float wide() { return x1() - 30 - x0(); }
    private void list() { now.clear(); for (Row r : rows) if (r.page == tab && r.there()) now.add(r); }
    private int cols() { return now.size() > 6 ? 2 : 1; } private float rowW() { return cols() == 2 ? (wide() - 14) / 2 : wide(); } private float rowX(int i) { return x0() + i % cols() * (rowW() + 14); } static final float TOP = 184, STEP = 82, HIGH = 72; private float rowY(int i) { return TOP + i / cols() * STEP; }
    private float tabW(int i) { float all = 0; for (String s : TAB) all += g.ui.width(s, 28); return g.ui.width(TAB[i], 28) + (wide() - 36 - all) / 4; } private float tabX(int i) { float x = x0(); for (int k = 0; k < i; k++) x += tabW(k) + 12; return x; }
    private static final String[] OUT = {"Resume", "Recover here", "Respawn at...", "Tow to a garage", "Garage, workshop"}, HOME = {"Back"};
    private String[] side() { return g.back == OffroadGame.DRIVE ? OUT : HOME; }

    void draw() {
        Ui ui = g.ui; float[] I = OffroadGame.INK, W = OffroadGame.WHITE, A = OffroadGame.AMBER; list(); ui.cover(I, .62f); float x = x0(), end = x + wide(); String t = g.back == OffroadGame.DRIVE ? "Paused" : "Settings"; ui.text(t, x, 24, 60, -1, W, 1);
        float room = wide() - ui.width(t, 60) - 40; if (note.length() > 0) ui.text(note, end, 52, 26 * Math.min(1, room / Math.max(1, ui.width(note, 26))), 1, A, 1);
        for (int i = 0; i < TAB.length; i++) { boolean o = i == tab; ui.panel(tabX(i), 104, tabW(i), 62, 20, o ? A : I, o ? 1 : .8f); ui.text(TAB[i], tabX(i) + tabW(i) / 2, 120, 28, 0, o ? I : W, 1); }
        for (int i = 0; i < now.size(); i++) { Row r = now.get(i); float a = rowX(i), y = rowY(i), w = rowW(); ui.panel(a, y, w, HIGH, 20, I, .74f); float vw = ui.width(r.value(), 31), z = Math.min(31, 31 * (w - 70 - vw) / ui.width(r.name, 31)); ui.text(r.name, a + 26, y + 19 + (31 - z) / 2, z, -1, W, .9f); ui.text(r.value(), a + w - 26, y + 19, 31, 1, A, 1); }
        String[] b = side(); float bx = x1(); for (int i = 0; i < b.length; i++) { ui.panel(bx, 104 + i * 92, 330, 78, 22, i == 0 ? A : I, i == 0 ? 1 : .8f); ui.text(b[i], bx + 165, 124 + i * 92, 34, 0, i == 0 ? I : W, 1); } ui.text("Version " + g.platform.version(), bx + 6, 630, 22, -1, W, .5f);
        if (g.pads.on()) { g.pads.sign(Pad.L1, x + 24, 135, 26, .9f); g.pads.sign(Pad.R1, end - 24, 135, 26, .9f); }
    }
    void tap(float x, float y) {
        list(); for (int i = 0; i < TAB.length; i++) if (g.in(x, y, tabX(i), 100, tabW(i), 70)) { tab = i; note = ""; return; }
        for (int i = 0; i < now.size(); i++) if (g.in(x, y, rowX(i), rowY(i), rowW(), HIGH + 6)) { note = ""; now.get(i).tap(); g.save(); return; }
        int n = side().length; for (int i = 0; i < n; i++) if (g.in(x, y, x1(), 104 + i * 92, 330, 84)) { note = ""; g.menuSide(i); return; }
    }
    /** where a pad's highlight starts */
    float firstX() { return rowX(0) + 60; } float firstY() { return TOP + 30; }
}

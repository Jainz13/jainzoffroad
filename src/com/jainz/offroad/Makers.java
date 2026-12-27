package com.jainz.offroad;

/** The two invented car makers: names, slogans, jokes, colours, badges, their vehicles and how each maker tunes them. Rename a maker here and it changes everywhere in the game. */
public final class Makers {
    public static final class Maker {
        public final String name, slogan, history; public final float[] colour; final String[] ids, broken, stuck;
        Maker(String name, String slogan, String history, float[] colour, String[] ids, String[] broken, String[] stuck) { this.name = name; this.slogan = slogan; this.history = history; this.colour = colour; this.ids = ids; this.broken = broken; this.stuck = stuck; }
    }
    /** calm, tough, a bit dull and proud of it */
    public static final Maker JOYOTA = new Maker("Joyota", "Dull for decades. Still running.", "Joyota began with rice cookers. The first one still works, and nobody knows how to switch it off.", new float[]{.16f, .33f, .62f, 1}, new String[]{"suv", "wagon", "heavy", "grand"},
        new String[]{"Head office says this can't happen", "It has only ever done this once", "The driver is still in shock"}, new String[]{"It could wait there for years", "The engine is fine. The mud won", "The driver has made tea"});
    /** eager, sporty, slightly too confident */
    public static final Maker JITSUBISHI = new Maker("Jitsubishi", "Confidence fitted as standard.", "Jitsubishi once came ninth in a rally with nine cars. The trophy cabinet is still being extended.", new float[]{.36f, .62f, .20f, 1}, new String[]{"pickup", "mini", "short", "comfy", "own"},
        new String[]{"The driver blames the finish line", "It was winning until then", "The driver calls it a pit stop"}, new String[]{"The driver saw a short cut", "It looked much faster on the map", "The driver says it was on purpose"});
    public static final Maker[] ALL = {JOYOTA, JITSUBISHI};

    public static Maker of(String id) { for (Maker m : ALL) for (String s : m.ids) if (s.equals(id)) return m; return null; }
    /** maker and vehicle, or the plain name of something nobody signs for */
    public static String full(Spec s) { Maker m = s.maker(); return m == null ? s.name : m.name + " " + s.name; }
    /** a remark about a broken-down or stuck vehicle; the same number gives the same one, and now and then there is none */
    static String remark(Spec s, boolean broken, int n) { Maker m = s.maker(); n = Math.abs(n) % 4; return m == null || n == 3 ? "" : ". " + (broken ? m.broken : m.stuck)[n]; }
    private static final String[] THANKS = {"", "The driver asks you to tell nobody.", "", "The driver would like to blame the road.", "", "You are thanked with a warm boiled egg."};
    /** what the driver says when it is over */
    static String thanks(int n) { return THANKS[Math.abs(n) % THANKS.length]; }

    /**
     * What makes the makers feel different, on top of each vehicle's own numbers. Nothing here takes pull away.
     * Joyota: softer springs, calmer dampers, more pull low down, more fuel, shrugs off knocks.
     * Jitsubishi: revs on for longer, quicker and wider steering, stiffer, stronger brakes, a little easier to dent.
     */
    static Spec tune(Spec s) {
        Maker m = s.maker(); int n = s.curve.length; if (s.id.equals("own")) return s;   // drives by its own figures, untouched
        if (m == JOYOTA) {
            s.kF *= .94f; s.kR *= .94f; s.cF *= 1.06f; s.cR *= 1.06f; s.fuelL = Math.round(s.fuelL * 1.15f / 5) * 5; s.tough = .75f;
            int top = 0; for (int i = 0; i < n; i++) if (s.curve[i] > s.curve[top]) top = i; for (int i = 1; i < top; i++) s.curve[i] = Math.min(s.curve[top], s.curve[i] * (1 + .14f * (1 - i / (float) top)));
        } else if (m == JITSUBISHI) {
            s.kF *= 1.06f; s.kR *= 1.06f; s.cF *= 1.05f; s.cR *= 1.05f; s.arbF *= 1.12f; s.arbR *= 1.12f; s.lock *= 1.03f; s.quick = 1.25f; s.brakeN *= 1.12f; s.tough = 1.15f;
            float up = 1.07f; float[] c = new float[n + 1]; for (int i = 0; i < c.length; i++) { float a = i / up; int k = (int) a; a -= k; float late = k + 1 < n ? s.curve[k] * (1 - a) + s.curve[k + 1] * a : 0; c[i] = Math.max(i < n ? s.curve[i] : 0, late); } s.curve = c; s.redline = Math.round(s.redline * up / 50) * 50;
        }
        return s;
    }

    // ------------------------------------------------------------------ badges
    private static final float[] RICE = {.97f, .96f, .91f, 1}, BLACK = {.05f, .07f, .05f, 1}, WHITE = {1, 1, 1, 1};
    /** the badge in a square of size s; x, y is its top left corner */
    static void badge(Ui ui, Maker m, float x, float y, float s) {
        if (m == JOYOTA) {
            // a rice ball: rounded triangle, flat band along the bottom, a J
            rice(ui, x, y, s, .27f, 1, m.colour); rice(ui, x, y, s, .235f, .755f, RICE);
            ui.text("J", x + s * .5f, y + s * .13f, s * .60f, 0, m.colour, 1);
        } else if (m == JITSUBISHI) {
            // a grinning frog: wide face, two round eyes on top, one big mouth
            dot(ui, x + s * .26f, y + s * .30f, s * .21f, m.colour); dot(ui, x + s * .74f, y + s * .30f, s * .21f, m.colour); ui.icon("dot", x, y + s * .26f, s, s * .68f, m.colour, 1);
            for (int i = 0; i < 2; i++) { float ex = x + s * (i == 0 ? .26f : .74f), ey = y + s * .30f; dot(ui, ex, ey, s * .15f, WHITE); dot(ui, ex + s * .03f, ey + s * .01f, s * .08f, BLACK); }
            float px = 0, py = 0; for (int i = 0; i <= 14; i++) { float a = i / 7f - 1, qx = x + s * (.5f + a * .34f), qy = y + s * (.60f + .19f * (1 - a * a)); if (i > 0) ui.line(px, py, qx, qy, s * .06f, BLACK, 1); dot(ui, qx, qy, s * .03f, BLACK); px = qx; py = qy; }
        }
    }
    private static void dot(Ui ui, float x, float y, float r, float[] c) { ui.icon("dot", x - r, y - r, r * 2, r * 2, c, 1); }
    /** a triangle with corners of radius r, nothing of it lower than low */
    private static void rice(Ui ui, float x, float y, float s, float r, float low, float[] c) {
        float px = 0, py = 0; for (int i = 0; i <= 36; i++) {
            int k = i / 12 % 3; double a = Math.toRadians(-152 + k * 120 + i % 12 * 124 / 11.0); float qx = x + s * ((k == 0 ? .5f : k == 1 ? .73f : .27f) + r * (float) Math.cos(a)), qy = y + s * Math.min(low, (k == 0 ? .29f : .73f) + r * (float) Math.sin(a));
            if (i > 0) ui.flat(x + s * .5f, y + s * .5f, px, py, qx, qy, c, 1); px = qx; py = qy; }
    }
}

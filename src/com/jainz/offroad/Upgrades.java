package com.jainz.offroad;

import com.badlogic.gdx.Preferences;

/** What the workshop sells, what it does to the numbers of a vehicle, and what belongs to the player. The money is only the pay from jobs in the game. */
public final class Upgrades {
    public static final int TYRES = 0, LIFT = 1, WINCH = 2, SNORKEL = 3, ENGINE = 4, TANK = 5, GUARD = 6, N = 7;
    private static final String[] ID = {"tyres", "lift", "winch", "snorkel", "engine", "tank", "guard"}, NAME = {"Tyres", "Suspension", "Winch", "Snorkel", "Engine", "Fuel tank", "Underbody guard"};
    /** one name and one plain line for each level that can be bought */
    private static final String[][] KIND = {{"All-terrain tyres", "Mud tyres"}, {"Raised suspension", "High suspension"}, {"Strong winch", "Heavy winch"}, {"Snorkel"}, {"Tuned engine", "Turbo engine"}, {"Long-range tank"}, {"Underbody guard"}}, WHAT = {
        {"More grip in mud, snow and sand", "Deep tread for the worst mud. Rolls a little heavier"}, {"Longer springs lift the belly over ruts and rocks", "Even more room below. Leans more in fast bends"}, {"Winds the rope faster, pulls harder and reaches further", "Winds twice as fast as the standard one, longest rope"}, {"The engine breathes at roof height, for deep water"},
        {"More pull at all engine speeds", "Much more pull for hills and trailers"}, {"Half again as much fuel on board"}, {"Steel plates halve the harm from rocks and hard landings"}};
    private static final int[][] COST = {{450, 1100}, {500, 1000}, {400, 900}, {350}, {800, 1600}, {300}, {400}};

    final Spec[] base; public final int[][] level; private final boolean[] own;
    public Upgrades(Spec[] all) { base = all; level = new int[all.length][N]; own = new boolean[all.length]; for (int i = 0; i < own.length; i++) own[i] = first(all[i]); }
    /** the three vehicles everyone starts with, whatever a later version asks for them */
    private static boolean first(Spec s) { return s.price <= 0 || s.id.equals("suv") || s.id.equals("pickup") || s.id.equals("mini"); }

    public static int steps(int u) { return COST[u].length; }
    /** some vehicles have the part from the start */
    public static boolean builtIn(Spec s, int u) { return u == SNORKEL && s.intakeY > .9f; }
    public boolean owned(int car) { return own[car]; }
    public boolean full(int car, int u) { return builtIn(base[car], u) || level[car][u] >= steps(u); }
    /** name of what is offered next, or of what is on the vehicle when there is nothing more to buy */
    public String name(int car, int u) { return builtIn(base[car], u) ? NAME[u] : KIND[u][Math.min(level[car][u], steps(u) - 1)]; }
    public String what(int car, int u) { return builtIn(base[car], u) ? "This vehicle came with one" : WHAT[u][Math.min(level[car][u], steps(u) - 1)]; }
    /** parts for a small car cost less than for a big one */
    public int price(int car, int u) { return Math.round(COST[u][Math.min(level[car][u], steps(u) - 1)] * Math.max(.7f, Math.min(1.4f, base[car].mass / 2200)) / 10) * 10; }
    public int fitted(int car) { int n = 0; for (int l : level[car]) n += l; return n; }
    public int most(int car) { int n = 0; for (int u = 0; u < N; u++) if (!builtIn(base[car], u)) n += steps(u); return n; }
    /** takes the money and gives the part; false when there isn't enough */
    public boolean buy(int car, int u, Jobs j) { if (!own[car] || full(car, u) || j.cash < price(car, u)) return false; j.cash -= price(car, u); level[car][u]++; return true; }
    public boolean buyCar(int car, Jobs j) { if (own[car] || j.cash < base[car].price) return false; j.cash -= base[car].price; own[car] = true; return true; }

    /** the vehicle as it stands now, and with one more step of a part */
    public Spec fit(int car) { return fit(base[car].id, level[car]); }
    public Spec next(int car, int u) { int[] l = level[car].clone(); if (!full(car, u)) l[u]++; return fit(base[car].id, l); }
    /** a fresh set of numbers with the parts on; the shared ones stay as they were */
    public static Spec fit(String id, int[] l) {
        Spec s = null; for (Spec a : Spec.all()) if (a.id.equals(id)) s = a; if (s == null) return Spec.suv();
        s.mudTyres = l[TYRES] > 1; s.snorkel = l[SNORKEL] > 0; s.bigWinch = l[WINCH] > 0; s.plate = l[GUARD] > 0;
        if (l[TYRES] > 0) { boolean mud = l[TYRES] > 1; s.gripMud += mud ? .38f : .18f; s.gripSnow += mud ? .28f : .16f; s.gripSand += mud ? .20f : .12f; s.W *= mud ? 1.10f : 1.05f; s.drag *= mud ? 1.08f : 1.03f; }
        if (l[LIFT] > 0) { float up = l[LIFT] > 1 ? .09f : .05f; s.hubY -= up; s.droop += up * .6f; s.bump += up * .3f; s.cF *= 1 + up * 2; s.cR *= 1 + up * 2; }
        if (l[WINCH] > 0) { s.winchN *= l[WINCH] > 1 ? 1.8f : 1.35f; s.rope = l[WINCH] > 1 ? 45 : 38; s.winchV *= l[WINCH] > 1 ? 2 : 1.45f; }
        if (l[SNORKEL] > 0) s.intakeY = Math.max(s.intakeY, 1.05f);
        if (l[ENGINE] > 0) { s.curve = s.curve.clone(); for (int i = 0; i < s.curve.length; i++) s.curve[i] *= l[ENGINE] > 1 ? 1.28f : 1.13f; }
        if (l[TANK] > 0) s.fuelL = Math.round(s.fuelL * 1.5f);
        if (l[GUARD] > 0) s.guard *= .5f;
        return s;
    }
    public static float pull(Spec s) { float p = 0; for (float t : s.curve) p = Math.max(p, t); return p; }
    /** the number a part changes, in words */
    public static String number(Spec s, int u) {
        switch (u) {
            case TYRES: return "Mud grip +" + Math.round(s.gripMud * 100) + "%";
            case LIFT: return "Clearance " + Math.round((s.R - s.hubY + s.belly) * 100) + " cm";
            case WINCH: return String.format(java.util.Locale.US, "Rope %d m, winds %.1f m/s", Math.round(s.rope), s.winchV);
            case SNORKEL: return String.format(java.util.Locale.US, "Air intake %.1f m up", s.R - s.hubY + s.intakeY);
            case ENGINE: return Math.round(pull(s)) + " Nm";
            case TANK: return Math.round(s.fuelL) + " litres";
            default: return "Harm from below " + Math.round(s.guard * 100) + "%";
        }
    }

    /** a save from an older version has none of these keys: the first three vehicles, nothing fitted */
    public void load(Preferences p) { for (int i = 0; i < base.length; i++) { own[i] = first(base[i]) || p.getBoolean("own." + base[i].id, false); for (int u = 0; u < N; u++) level[i][u] = Math.max(0, Math.min(steps(u), p.getInteger("part." + base[i].id + "." + ID[u], 0))); } }
    public void save(Preferences p) { for (int i = 0; i < base.length; i++) { if (own[i]) p.putBoolean("own." + base[i].id, true); for (int u = 0; u < N; u++) if (level[i][u] > 0) p.putInteger("part." + base[i].id + "." + ID[u], level[i][u]); } }
}

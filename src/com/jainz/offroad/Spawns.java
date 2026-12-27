package com.jainz.offroad;
import com.badlogic.gdx.Preferences;
/** Where the player may start or come back to: garages and places already found, and one place in every region from the beginning. */
final class Spawns {
    static final String[] REGION = {"Snow forest", "Mountains", "Marsh", "Farmland", "Dunes"};
    private final OffroadGame g; private World w; private final int[] open = {-1, -1, -1, -1, -1}; /** the last place chosen, kept with the save */ int last = -1;
    /** the map was opened to pick a place to come back to */ boolean asking; /** and that was done from the garage */ boolean home; /** the place tapped on the map */ int pick = -1;
    Spawns(OffroadGame g) { this.g = g; }
    void load(Preferences p) { w = g.w; for (int r = 0; r < open.length; r++) { float b = -1e9f; for (int i = 0; i < w.sites.length; i++) { float v = fits(w.sites[i], r); if (v > b) { b = v; open[r] = i; } } } last = p.getInteger("spawn", -1); if (last >= w.sites.length) last = -1; }
    /** how well a place stands for a region; a garage is a little better than any other place */
    private float fits(World.Site s, int r) {
        float sn = 0, sa = 0, we = 0, de = 0, ro = 0; for (int k = 0; k < 9; k++) { float x = s.x + (k % 3 - 1) * 130, z = s.z + (k / 3 - 1) * 130; sn += w.plane(World.P_SNOW, x, z) / 9; sa += w.plane(World.P_SAND, x, z) / 9; we += w.plane(World.P_WET, x, z) / 9; de += w.plane(World.P_DENS, x, z) / 9; ro += w.plane(World.P_ROCK, x, z) / 9; }
        String n = s.name.toLowerCase(java.util.Locale.US); float v = s.kind == 1 ? .35f : 0;
        switch (r) { case 0: return v + sn * 2 + de - Math.max(0, s.y - 160) * .02f; case 1: return v + s.y * .012f + ro; case 2: return v + we * 3 + (n.contains("marsh") ? 1 : 0); case 3: return v + (n.contains("farm") ? 2 : 0) - sn * 3 - sa * 2 - we; default: return v + sa * 3 + (n.contains("dune") ? 1 : 0); }
    }
    /** may the player start here */
    boolean may(int i) { if (i < 0 || i >= w.sites.length) return false; if (w.sites[i].kind == 1 || (g.found >> i & 1) != 0) return true; for (int o : open) if (o == i) return true; return false; }
    void ask(boolean garage) { asking = true; home = garage; pick = may(last) ? last : -1; }
    void close() { asking = home = false; pick = -1; }
    /** goes there with the car as it is; a load, a trailer or a car on the rope stays behind, so such a job ends */
    void go() {
        final int to = pick; if (!may(to)) return; final boolean inGarage = asking && home; close(); last = to; final Places.Place p = g.jobs.places.all[to]; if (g.v.winchOn) g.v.unhook();
        final boolean lost = g.jobs.job != null && g.jobs.stage > 0; if (lost) { g.jobs.drop(); g.flags(); }
        g.travel(p.bx, p.bz, p.s.name, new Runnable() { public void run() { if (inGarage) g.startAt(p.bx, p.bz, p.yaw); else { g.v.place(p.bx, p.bz, p.yaw); g.v.gearMode = 1; g.camInit = false; g.state = OffroadGame.DRIVE; } g.say(lost ? "You are at " + p.s.name + ". The job was given up, its load stayed behind." : g.jobs.job != null ? "You are at " + p.s.name + ". Your job goes on." : "You are at " + p.s.name, 5); g.save(); } });
    }
}

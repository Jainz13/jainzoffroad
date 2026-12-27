package com.jainz.offroad;
/** Heavy missions: loads of 1.5 to 4.5 t on a big trailer, made by hand for the places on the map. Knows the straps, the load that slides or falls off, and what is open. Pure Java. */
public final class Missions {
    /** title, from, to, load model, weight, trailer (l low-loader, t flatbed), height of its middle over the deck, difficulty, pay, vehicle for it, advice, text; s at the end: there is a short rough way too */
    static final String[][] LIST = {
        {"Hay farm wants a digger", "Stone yard", "Hay farm", "ms_digger", "1800", "l", ".75", "1", "420", "Any big 4x4", "4H", "The digger is needed for one hole. Nobody will say what the hole is for.", "s"},
        {"Water for the marsh", "South cutting", "Marsh camp", "ms_tank", "2000", "l", ".90", "2", "700", "Yamaneko", "4L in the wet", "They live in a swamp and ran out of water. Please don't laugh until you are back.", "s"},
        {"Stone for the harbour wall", "Quarry", "Harbour", "ms_stone", "3000", "t", ".55", "2", "980", "Yamaneko", "4L on climbs", "The sea keeps taking the wall away. We keep bringing it back. This is called a budget.", "s"},
        {"Timber down the mountain", "Log landing", "Market town", "ms_trunks", "2800", "t", ".65", "3", "1100", "Yamaneko", "Low gear downhill", "Nine tree trunks that have waited eighty years to roll downhill. Don't help them."},
        {"Pipes across the dunes", "Pipe yard", "Drill site", "ms_pipes", "2600", "t", ".65", "3", "1050", "Yamaneko", "Low tyre pressure, 4L", "The drill site ordered pipes. Then more pipes. We think they have started to collect them.", "s"},
        {"A boat for the lake", "East port", "Lakeside", "ms_boat", "1600", "l", ".95", "3", "1000", "Yamaneko", "Winter tyres", "The lake is frozen. The buyer knows. He says the boat was a very good price."},
        {"Drill heads for Dune camp", "South bay", "Dune camp", "ms_cont", "2700", "t", ".85", "3", "1250", "Yamaneko", "Low tyre pressure, 4L", "One green box, contents spiky. The camp says it is urgent, as it has been for a year."},
        {"Transformer for the dam", "Harbour town", "Pump house", "ms_trafo", "4000", "l", ".85", "4", "1500", "Omoni or Taiju", "4L, gentle brakes", "Four tonnes of copper and oil, and one tonne of paperwork. The paperwork went ahead by post."},
        {"Generator for Pine camp", "East port", "Pine camp", "ms_gen", "1700", "l", ".85", "3", "1100", "Yamaneko", "Winter tyres, 4L", "Pine camp has had no light for a week. They have started to talk to the trees, and to wait for answers."},
        {"Digger for the canyon", "Dune camp", "Canyon mine", "ms_digger", "3600", "l", ".75", "4", "1500", "Omoni or Taiju", "4L, diff locks", "The last digger is still down there. This one is to dig out the last one."},
        {"Container to the airstrip", "Highway fuel", "Airstrip", "ms_cont", "3300", "t", ".90", "4", "1450", "Omoni or Taiju", "4L on climbs", "It says aircraft parts. It rattles like a lot of cutlery. Not our business.", "s"},
        {"Transformer for the sawmill", "East port", "Sawmill", "ms_trafo", "4300", "l", ".85", "5", "2100", "Omoni or Taiju", "Winter tyres, 4L", "The old one works fine, but it hums in the wrong key and the saws have complained."},
        {"Radar to High station", "Crossroads", "High station", "ms_gen", "2300", "l", ".90", "5", "2300", "Omoni or Taiju", "Winter tyres, 4L, winch", "It can see a storm two hundred kilometres away. You will see it rather sooner."},
        {"The big digger goes up", "Harbour", "Upper cutting", "ms_digger", "4500", "l", ".75", "5", "2800", "Omoni", "Winter tyres, 4L, patience", "Four and a half tonnes, up a mountain, in the snow. The plan fits on one napkin.", "s"}};
    /** the short way: any road will do */
    static final float[] SHORT = {1, 1, 1.05f, 1, 1.15f, 1.6f};
    private final Jobs j; private final World w; public long done;
    /** straps: 1 tight, 0 gone; strain: 0 calm, 1 at the limit; lost: where the load lies, or null */
    public float straps = 1, strain; public float[] lost; private final float[] pv = new float[3], a = new float[3]; private boolean fresh; private float slide, off, warn, tall = 1;
    Missions(Jobs j) { this.j = j; w = j.w; }
    static float num(int i, int k) { return Float.parseFloat(LIST[i][k]); }
    private World.Site site(String n) { for (World.Site s : w.sites) if (s.name.equals(n)) return s; return w.sites[0]; }
    public int count() { return Long.bitCount(done & (1L << LIST.length) - 1); }
    /** two are open at the start and every one done opens the next */
    public boolean open(int i) { return j.free || i < 2 + count() || (done >> i & 1) != 0; }
    public Jobs.Job make(int i, boolean hard) {
        String[] m = LIST[i]; Jobs.Job o = new Jobs.Job(); o.kind = Jobs.GOODS; o.mission = i; o.trailer = true; o.hard = hard; o.from = site(m[1]); o.to = site(m[2]); o.x = o.from.x; o.z = o.from.z; o.load = m[3]; o.goods = m[0]; o.title = m[0]; o.mass = num(i, 4); o.text = m[11]; o.dist = way(i, hard); o.pay = Math.round(num(i, 8) * (hard ? 1.35f : 1) / 10) * 10; return o;
    }
    private final float[][] len = new float[LIST.length][];
    /** metres by the long good way or by the short rough one */
    public float way(int i, boolean hard) { if (len[i] == null) { Route r = new Route(j.route); World.Site a = site(LIST[i][1]), b = site(LIST[i][2]); float l = r.between(a.x, a.z, b.x, b.z, true); r.cost = SHORT; len[i] = new float[]{l, r.between(a.x, a.z, b.x, b.z, true)}; } return len[i][hard ? 1 : 0]; }
    /** worth offering only where it saves a good bit, and where a trailer gets through */
    public boolean two(int i) { return LIST[i].length > 12 && way(i, true) < way(i, false) * .88f; }
    Spec trailer(Jobs.Job o) { return o.mission < 0 ? Spec.trailer() : Spec.heavyTrailer(LIST[o.mission][5].equals("l")); }
    /** height of the deck over the middle of the trailer, for the load drawn on it */
    public float deck() { return j.trailer == null || j.trailer.s.id.equals("trailer") ? .02f : j.trailer.s.id.equals("tr_low") ? -.20f : .20f; }
    void load(Vehicle t, Jobs.Job o) { float h = num(o.mission, 6); t.cargoY = (t.s.id.equals("tr_low") ? -.20f : .20f) + h; t.cargoZ = .16f; t.cargoX = 0; tall = .75f + h * .35f; settle(); }
    void clear() { straps = 1; strain = 0; lost = null; settle(); }
    /** the trailer was put somewhere: that is no jolt */
    void settle() { fresh = true; slide = off = 0; if (j.trailer != null) j.trailer.cargoX = 0; }
    private boolean mine() { return j.job != null && j.job.mission >= 0 && j.trailer != null && j.stage == 1; }
    /** what is felt on the deck: bends and brakes and slopes pull at the straps, loose straps let the load slide, no straps let it go */
    void step(float dt) {
        if (!mine() || dt <= 0) return; Vehicle t = j.trailer; warn -= dt; if (lost != null) { strain = 0; return; }
        if (fresh) { fresh = false; for (int k = 0; k < 3; k++) { pv[k] = t.v[k]; a[k] = k == 1 ? 9.81f : 0; } }
        float f = Math.min(1, dt * 3.5f); for (int k = 0; k < 3; k++) { a[k] += ((t.v[k] - pv[k]) / dt + (k == 1 ? 9.81f : 0) - a[k]) * f; pv[k] = t.v[k]; }
        float side = (a[0] * t.m[0] + a[1] * t.m[1] + a[2] * t.m[2]) / 9.81f, along = (a[0] * t.m[6] + a[1] * t.m[7] + a[2] * t.m[8]) / 9.81f, now = Math.max(Math.abs(side) / .42f, Math.abs(along) / .60f) * tall + Math.min(.5f, Math.max(0, t.hit - 2) * .1f);
        strain += (now - strain) * Math.min(1, dt * 5); float over = strain - .62f; if (over > 0) straps = Math.max(0, straps - over * over * .55f * dt - over * .05f * dt);
        // the load creeps to the low side as far as the straps allow, and never quite back
        float room = .42f * (1 - straps) * (1 - straps); if (Math.abs(side) > .10f) slide += -Math.signum(side) * (Math.abs(side) - .10f) * 1.2f * dt; slide = Math.max(-room, Math.min(room, slide)); t.cargoX = slide;
        if (straps < .5f && over > 0) { j.care = Math.max(.3f, j.care - over * .02f * dt); if (warn <= 0) { warn = 9; tell(straps < .25f ? "The load is sliding. Stop and tighten the straps" : "The straps are working loose. Slow down, or stop and tighten them", 4); } }
        off = straps < .04f && strain > .7f ? off + dt : 0; if (off > .35f || t.m[4] < .35f) fall();
    }
    private void tell(String s, float t) { j.say = s; j.sayT = t; }
    private void fall() { Vehicle t = j.trailer; float s = t.m[1] > 0 ? -2.3f : 2.3f, x = t.wx(s, 0, 0), z = t.wz(s, 0, 0); lost = new float[]{x, w.ground(x, z) + .02f, z, t.yaw() + .35f}; t.cargo = 0; t.cargoX = 0; j.route.cost = null; j.route.target(x, z); tell("The load is off the trailer. Stop beside it, the crane puts it back", 7); }
    /** something to do about the load where we stand, or null */
    String action() { if (!mine() || j.me.trailer != j.trailer) return null; Vehicle t = j.trailer; if (lost != null) return Math.hypot(t.p[0] - lost[0], t.p[2] - lost[2]) < 16 && t.m[4] > .6f ? "Crane" : null; return straps < .8f ? "Tighten" : null; }
    boolean act(String s) {
        if (s.equals("Tighten")) { straps = 1; slide *= .5f; tell("Straps tight", 2); return true; }
        if (s.equals("Crane")) { float c = j.job.mass; lost = null; straps = 1; settle(); j.trailer.cargo = c; load(j.trailer, j.job); j.aim(); j.care = Math.max(.3f, j.care - .15f); tell("Back on the trailer, with a few new dents", 4); return true; } return false;
    }
    void finished(Jobs.Job o) { if (o.mission >= 0) done |= 1L << o.mission; straps = 1; strain = 0; lost = null; }
    /** goods left lying count as fetched when the game was closed, at the price of a crane */
    public float care() { return lost == null ? j.care : Math.max(.3f, j.care - .15f); }
}

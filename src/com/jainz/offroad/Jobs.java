package com.jainz.offroad;
import java.util.ArrayList; import java.util.Random;
/**
 * The work: carry goods, pull stuck cars and lorries back to the road, tow broken ones to a garage, bring in lost trailers.
 * Pure Java, so whole jobs can be driven by a test.
 */
public final class Jobs {
    public static final int GOODS = 0, RESCUE = 1, TOW = 2, LOST = 3;
    public static final class Job { public int kind, pay, road = -1, pt; public World.Site from, to; public String title, text, load = "crates", goods = ""; public float mass, dist, x, z; public boolean trailer; public Spec who; /** heavy missions: number in Missions.LIST, or -1; hard: by the short rough way */ public int mission = -1; public boolean hard; }
    final World w; public final Places places; public final Route route; private final Route scratch; public final Sim sim = new Sim(); public Missions big;
    public Vehicle me; public Vehicle other, trailer; public Job job; public int stage, done, cash; /** unlimited cash: buying costs nothing and the money earned stays as it is */ public boolean free; public boolean can(int cost) { return free || cash >= cost; } public void spend(int cost) { if (!free) cash -= cost; } public String money() { return free ? "Unlimited cash" : "$" + cash; } public float care = 1, ox, oz; public String say; public float sayT; public boolean paid, helped; public String loadOn, loadOnTrailer; public float loadY, loadZ;
    private float okT, ti; private final float[] q = new float[4], g = new float[3]; public float gx, gz, left; public ArrayList<Job> offers = new ArrayList<Job>(); private float idleT;

    public Jobs(World w) { this.w = w; big = new Missions(this); places = new Places(w); route = new Route(w); scratch = route; }
    private void tell(String s, float t) { say = s; sayT = t; }

    // ------------------------------------------------------------------ what is on offer
    private static final String[][] SMALL = {{"tool crates", "crates", "280"}, {"diesel drums", "barrels", "360"}, {"food crates", "crates", "220"}, {"machine parts", "crates", "340"}}, BIG = {{"a load of timber", "logs", "1250"}, {"drums of fuel", "barrels", "900"}, {"heavy crates", "crates", "1050"}};
    /** what a kind of place sends out: names it goes by, a small load, a trailer load */
    private static final String[][] STOCK = {{"Sawyers", "planed boards", "crates", "310", "roof beams", "logs", "1300"}, {"Stilt quay", "smoked fish", "crates", "240", "salt fish in drums", "barrels", "950"}, {"Sand", "dates and salt", "crates", "230", "drums of well water", "barrels", "1100"}, {"Orchard", "boxes of apples", "crates", "250", "cider in drums", "barrels", "1000"}, {"Dairy", "cheese", "crates", "200", "milk churns", "barrels", "1050"}, {"campsite Winter", "camping gear", "crates", "180", "gas bottles", "barrels", "800"}, {"village", "knitted blankets", "crates", "160", "split firewood", "logs", "900"}, {"camp cutting landing Sawmill", "cut boards", "crates", "320", "a load of timber", "logs", "1250"}, {"arm terraces Greenhouses", "fresh vegetables", "crates", "240", "sacks of grain", "crates", "950"}, {"Fish pier cove shore fishers bay", "boxes of fish", "crates", "260", "fish on ice", "crates", "900"}, {"fuel Highway", "diesel drums", "barrels", "360", "drums of fuel", "barrels", "900"}, {"Stone Quarry", "stone samples", "crates", "300", "paving stone", "crates", "1300"}, {"Pipe Drill Pump mine", "pipe fittings", "crates", "340", "drilling mud", "barrels", "1100"}, {"town port Harbour", "mail and parcels", "crates", "180", "shop goods", "crates", "850"}, {"Scrapyard", "used spare parts", "crates", "330", "scrap metal", "crates", "1200"}, {"Airstrip", "air mail", "crates", "160", "aircraft parts", "crates", "800"}};
    static String[] stock(World.Site a, boolean big, String[] other) { if (a.name.equals("Marsh camp") || a.name.equals("Dune camp")) return other; for (String[] t : STOCK) for (String k : t[0].split(" ")) if (a.name.contains(k)) return big ? new String[]{t[4], t[5], t[6]} : new String[]{t[1], t[2], t[3]}; return other; }
    /** five jobs around a place; the same list comes back for the same count and place */
    /** only the first so many places: a job saved by an older version is found again in the list it came from */ public int only = 99;
    public void list(float x, float z) {
        ox = x; oz = z; offers.clear(); Random r = new Random(done * 7919L + 11); final float fx = x, fz = z; ArrayList<World.Site> s = new ArrayList<World.Site>(); for (int i = 0; i < Math.min(only, w.sites.length); i++) s.add(w.sites[i]); java.util.Collections.sort(s, new java.util.Comparator<World.Site>() { public int compare(World.Site a, World.Site b) { return Double.compare(Math.hypot(a.x - fx, a.z - fz), Math.hypot(b.x - fx, b.z - fz)); } });
        String[] cars = {"mini", "pickup", "suv"}; add(stuck(s.get(0), 250, 900, spec(cars[(done + 1) % 3]), r));
        add(goods(s.get(0), s.get(2 + r.nextInt(7)), stock(s.get(0), false, SMALL[r.nextInt(4)]), false)); Job b = null; for (int i = 0; i < 14 && b == null; i++) { World.Site f = s.get(r.nextInt(5)); b = goods(f, s.get(6 + r.nextInt(13)), stock(f, true, BIG[r.nextInt(3)]), true); } add(b); b = null;
        if (done % 2 == 0) { World.Site a = s.get(r.nextInt(3)); add(tow(a, garage(a), spec(cars[r.nextInt(3)]), r)); } else { for (int i = 0; i < 14 && b == null; i++) b = lost(s.get(r.nextInt(3)), s.get(4 + r.nextInt(8)), r); add(b); } add(stuck(s.get(1 + r.nextInt(3)), 300, 1500, Spec.lorry(), r));
    }
    private void add(Job j) { if (j != null) offers.add(j); }
    static Spec spec(String id) { for (Spec s : Spec.all()) if (s.id.equals(id)) return s; return Spec.lorry(); }
    static String noun(Spec s) { return s.maker() == null ? s.name.toLowerCase(java.util.Locale.US) : Makers.full(s); }
    private World.Site garage(World.Site near) { return scratch.garage(near, w.sites); }
    private static int pay(float v) { return Math.round(v / 10) * 10; }
    private static boolean rough(World.Site s) { return s.kind == 5 || s.kind == 7; }
    Job goods(World.Site a, World.Site b, String[] g, boolean big) { if (a == b || big && (rough(a) || rough(b))) return null; Job j = new Job(); j.kind = GOODS; j.from = a; j.to = b; j.x = a.x; j.z = a.z; j.goods = g[0]; j.load = g[1]; j.mass = Float.parseFloat(g[2]); j.trailer = big; j.dist = scratch.between(a.x, a.z, b.x, b.z, big); if (big && j.dist > 7500) return null; j.pay = pay(60 + j.dist / 1000 * (big ? 150 : 90)); j.title = cap(g[0]) + " to " + b.name; j.text = "Pick up at " + a.name + (big ? ", on the trailer" : ""); return j; }
    private static String cap(String s) { if (s.startsWith("a load of ")) s = s.substring(10); return Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    /** a point on a road some way from a place, with soft ground beside it */
    private int[] roadside(World.Site s, float lo, float hi, Random r, int worst, float wet) { int[] best = null; float bs = -1; for (int i = 0; i < 900; i++) { int a = r.nextInt(w.roads.length); int rk = w.roadKind[a]; if (rk == 3 || (rk == 4 ? 2 : rk) > worst) continue; float[] p = w.roads[a]; int k = 6 + r.nextInt(Math.max(1, p.length / 3 - 12)); if (k * 3 + 2 >= p.length) continue; float x = p[k * 3], z = p[k * 3 + 1], d = (float) Math.hypot(x - s.x, z - s.z); if (d < lo || d > hi) continue; boolean site = false; for (World.Site t : w.sites) if (Math.hypot(t.x - x, t.z - z) < 90) site = true; if (site) continue; float dens = w.plane(World.P_DENS, x, z), soft = w.plane(World.P_SNOW, x, z) * 1.4f + w.plane(World.P_WET, x, z) * wet + w.plane(World.P_SAND, x, z) + w.plane(World.P_MUD, x, z), sl = Math.abs(w.coarse(x + 9, z) - w.coarse(x - 9, z)) + Math.abs(w.coarse(x, z + 9) - w.coarse(x, z - 9)); float sc = 1 + soft - dens - sl * .35f + r.nextFloat() * .5f - w.roadKind[a] * .15f; if (w.waterAt(x, z) > p[k * 3 + 2] - .6f) sc -= .8f; if (sc > bs) { bs = sc; best = new int[]{a, k}; } } return best; }
    private void at(Job j, int[] k) { j.road = k[0]; j.pt = k[1]; j.x = w.roads[k[0]][k[1] * 3]; j.z = w.roads[k[0]][k[1] * 3 + 1]; }
    private Job stuck(World.Site s, float lo, float hi, Spec v, Random r) { int[] k = roadside(s, lo, hi, r, v.id.equals("lorry") ? 1 : 2, v.id.equals("lorry") ? -1 : 1); if (k == null) return null; Job j = new Job(); j.kind = RESCUE; j.from = s; at(j, k); j.who = v; boolean l = v.id.equals("lorry"); j.dist = scratch.between(s.x, s.z, j.x, j.z); j.pay = pay((l ? 480 : 220) + j.dist / 1000 * 80); j.title = cap(noun(v)) + " stuck near " + s.name; j.text = "Pull it back onto the road" + Makers.remark(v, false, done + k[0]); return j; }
    private Job tow(World.Site s, World.Site to, Spec v, Random r) { int[] k = roadside(s, 250, 1400, r, 1, 0); if (k == null || to == null) return null; Job j = new Job(); j.kind = TOW; j.from = s; j.to = to; at(j, k); j.who = v; j.dist = scratch.between(j.x, j.z, to.x, to.z, true); j.pay = pay(140 + j.dist / 1000 * 130); j.title = "Broken-down " + noun(v) + " near " + s.name; j.text = "Tow it to the garage at " + to.name + Makers.remark(v, true, done / 2 + k[0]); return j; }
    private Job lost(World.Site s, World.Site to, Random r) { if (s == to || rough(to)) return null; int[] k = roadside(s, 250, 1300, r, 1, 0); if (k == null) return null; Job j = new Job(); j.kind = LOST; j.from = s; j.to = to; at(j, k); j.trailer = true; String[] g = BIG[r.nextInt(3)]; j.goods = g[0]; j.load = g[1]; j.mass = Float.parseFloat(g[2]) * .6f; j.dist = scratch.between(j.x, j.z, to.x, to.z, true); j.pay = pay(200 + j.dist / 1000 * 140); j.title = "Lost trailer near " + s.name; j.text = "Bring it to " + to.name; return j; }

    // ------------------------------------------------------------------ taking and leaving a job
    public void take(Job j) { drop(); job = j; stage = 0; care = 1; helped = false; paid = false; aim(); if (Math.hypot(me.p[0] - j.x, me.p[2] - j.z) > 400) tell(goText(), 6); else tell(goText(), 6); }
    private String goText() { if (big.lost != null) return "Fetch the load, it fell off"; switch (job.kind) { case GOODS: return stage == 0 ? "Drive to " + job.from.name + " and load up" : "Take it to " + job.to.name; case RESCUE: return stage == 0 ? "Find the stuck " + noun(job.who) : "Pull it onto the road"; case TOW: return stage == 0 ? "Find the broken-down " + noun(job.who) : "Tow it to " + job.to.name; default: return stage == 0 ? "Find the lost trailer" : "Bring the trailer to " + job.to.name; } }
    /** short line for the top of the screen */
    public String head() { return goText(); }
    void aim() { if (job == null) { route.on = false; return; } route.cost = stage == 1 && job.hard ? Missions.SHORT : null; route.heavy = stage == 1 && (job.trailer || job.kind == TOW); if (stage == 0) route.target(job.x, job.z); else if (job.to != null) route.target(job.to.x, job.to.z); else route.target(job.x, job.z); ti = 0; }
    public void drop() { if (me != null) { if (me.winchOn) me.unhook(); me.trailer = null; me.cargo = 0; } loadOn = null; if (other != null) { sim.all.remove(other); other = null; } if (trailer != null) { sim.all.remove(trailer); trailer = null; } job = null; route.on = false; route.cost = null; big.clear(); }
    public void player(Vehicle v) { sim.all.remove(me); me = v; sim.all.add(0, v); }
    private void load(Vehicle v, Job j) { v.cargo = j.mass; v.cargoX = 0; if (j.mission >= 0 && v.passive) { big.load(v, j); loadOnTrailer = j.load; } else if (v.passive) { v.cargoY = .5f; v.cargoZ = .1f; loadOnTrailer = j.load; } else { v.cargoY = .35f; v.cargoZ = v.s.bedZ < 0 ? v.s.bedZ + .1f : -1.1f; loadOn = v.s.bedZ < 0 ? j.load : null; loadY = v.s.bedY; loadZ = v.s.bedZ; } }
    private Vehicle makeTrailer(float x, float z, float yaw) { Vehicle t = new Vehicle(w, big.trailer(job)); t.passive = true; t.place(x, z, yaw); t.handbrake = true; load(t, job); sim.all.add(t); trailer = t; return t; }

    // ------------------------------------------------------------------ every frame
    /** what the big button does now, or null */
    public String action() {
        if (job == null || me == null || Math.abs(me.speed()) > 1.2f) return null;
        if (job.kind == GOODS && !job.trailer) { World.Site s = stage == 0 ? job.from : job.to; if (Math.hypot(me.p[0] - s.x, me.p[2] - s.z) < 20) return stage == 0 ? "Load" : "Unload"; return null; }
        if (trailer != null && me.trailer == null) return hitchable() ? "Hitch" : null;
        if (trailer != null && stage == 1 && Math.hypot(me.p[0] - job.to.x, me.p[2] - job.to.z) < 24 && big.lost == null) return "Drop off";
        String b = big.action(); if (b != null) return b;
        if (other != null && me.roped != other && !freed && ropeGap() < 17) return "Tow rope"; return null;
    }
    private boolean hitchable() { return me.gap(trailer) < 3.2f && Math.abs(me.wy(0, 0, me.hitchZ()) - trailer.wy(0, 0, trailer.tongueZ())) < 1.2f && ang(me.yaw() - trailer.yaw()) < 1.1f; }
    private static float ang(float a) { return Math.abs((float) Math.atan2(Math.sin(a), Math.cos(a))); }
    /** nearest ends of the two vehicles */
    public float ropeGap() { float b = 1e9f; for (int e = 0; e < 2; e++) for (int f = 0; f < 2; f++) { float z = me.s.zBack + e * me.s.length, o = other.s.zBack + f * other.s.length; b = Math.min(b, (float) Math.hypot(me.wx(0, 0, z) - other.wx(0, 0, o), me.wz(0, 0, z) - other.wz(0, 0, o))); } return b; }
    public void act() {
        String a = action(); if (a == null) return;
        if (big.act(a)) return;
        if (a.equals("Load")) { load(me, job); stage = 1; aim(); tell(cap(job.goods) + " on board. " + goText(), 5); }
        else if (a.equals("Unload")) { me.cargo = 0; loadOn = null; finish(); }
        else if (a.equals("Hitch")) { if (me.winchOn) me.unhook(); me.couple(trailer); if (stage == 0) { stage = 1; aim(); } tell("Trailer on. " + goText(), 5); }
        else if (a.equals("Drop off")) { me.trailer = null; trailer.handbrake = true; finish(); }
        else if (a.equals("Tow rope")) { me.hook(other); if (stage == 0) { stage = 1; aim(); } tell(job.kind == RESCUE ? "Rope on. Pull gently, 4L helps" : "Rope on. " + goText(), 5); }
    }
    private void finish() { boolean goods = job.kind == GOODS || job.kind == LOST; int p = pay(job.pay * (goods ? care : 1)), a = goods && care > .995f ? pay(job.pay * .1f) : 0, b = helped ? 0 : pay(job.pay * .1f); cash += p + a + b; done++; tell("Job done. $" + p + (goods && care < .97f ? ", goods " + Math.round(care * 100) + "%" : "") + (a > 0 ? ", $" + a + " extra for undamaged goods" : "") + (b > 0 ? ", $" + b + " extra for no recovery" : "") + (goods || Makers.thanks(done).length() == 0 ? "" : ". " + Makers.thanks(done)), 8); big.finished(job); job = null; route.on = false; route.cost = null; paid = true; leaveT = 0; }
    private float leaveT; public boolean freed;
    /** land has to be there before anything can stand on it */
    private void appear() {
        if (job.kind == GOODS) { if (!job.trailer || trailer != null) return; Places.Place p = places.of(job.from); if (!w.ready(p.bx, p.bz) || Math.hypot(me.p[0] - p.bx, me.p[2] - p.bz) > 260 || Math.hypot(me.p[0] - p.bx, me.p[2] - p.bz) < 7) return; makeTrailer(p.bx, p.bz, route.facing(p.yaw, p.bx, p.bz, job.to.x, job.to.z)); route.target(p.bx, p.bz); return; }
        if ((job.kind == LOST ? trailer : other) != null || !w.ready(job.x, job.z) || Math.hypot(me.p[0] - job.x, me.p[2] - job.z) > 330) return;
        float[] s = spot(job.kind == RESCUE ? 9 : 4.7f, job.kind == RESCUE ? 15 : 6.4f); if (job.to != null) s[3] = route.facing(s[3], s[0], s[1], job.to.x, job.to.z); job.x = s[0]; job.z = s[1]; freed = false;
        if (job.kind == LOST) { makeTrailer(s[0], s[1], s[3]); trailer.handbrake = true; }
        else { Vehicle o = other = new Vehicle(w, job.who); o.fragile = false; if (job.kind == TOW) { o.place(s[0], s[1], s[3]); o.passive = true; o.handbrake = true; } else { o.place(s[0], s[1], s[2]); dig(o); } sim.all.add(o); }
        route.target(s[0], s[1]);
    }
    /** let it drive itself into the ground */
    private void dig(Vehicle o) {
        float x = o.p[0], z = o.p[2], yaw = o.yaw(); o.drive = Vehicle.H2; o.throttle = .9f; for (int i = 0; i < 900 && Math.hypot(o.p[0] - x, o.p[2] - z) < 3.5; i++) o.step(); o.throttle = 0; o.brake = 1;
        if (Math.hypot(o.p[0] - x, o.p[2] - z) >= 3.4) { o.place(x, z, yaw); for (int i = 0; i < 4; i++) { float lx = (i & 1) == 0 ? o.s.track / 2 : -o.s.track / 2, lz = i < 2 ? o.s.zFront : o.s.zRear(); for (float a = -.5f; a <= .5f; a += .1f) for (float b = -.22f; b <= .22f; b += .1f) w.press(o.wx(lx + b, 0, lz + a), o.wz(lx + b, 0, lz + a), .22f * (1 - Math.abs(a) * 1.4f), .6f); } }
        for (int i = 0; i < 240; i++) o.step();
    }
    /** x, z, heading away from the road, heading along it */
    private float[] spot(float lo, float hi) {
        float[] p = w.roads[job.road]; float bs = -1e9f; float[] b = null;
        for (int k = Math.max(1, job.pt - 5); k <= Math.min(p.length / 3 - 2, job.pt + 5); k++) { float dx = p[k * 3 + 3] - p[k * 3 - 3], dz = p[k * 3 + 4] - p[k * 3 - 2], l = (float) Math.hypot(dx, dz) + 1e-4f; dx /= l; dz /= l; for (int sd = -1; sd <= 1; sd += 2) for (float o = lo; o <= hi; o += 1.5f) {
            float ux = -dz * sd, uz = dx * sd, x = p[k * 3] + ux * o, z = p[k * 3 + 1] + uz * o; if (!w.ready(x, z)) continue; float sc = (job.to != null ? -1 : 1) * (World.b(w.mud, x, z) + World.b(w.snow, x, z) + World.b(w.sand, x, z) + .5f * World.b(w.thaw, x, z)) - World.b(w.rock, x, z) * 1.5f; if (w.road(x, z, q) && q[0] < lo - .8f) sc -= 4;
            float h0 = w.base(x, z); sc -= (Math.abs(w.base(x + ux * 2, z + uz * 2) - w.base(x - ux * 2, z - uz * 2)) + Math.abs(w.base(x + dx * 2, z + dz * 2) - w.base(x - dx * 2, z - dz * 2))) * 1.6f; sc -= Math.max(0, w.waterDepth(x, z) - .1f) * 9 + Math.abs(h0 - p[k * 3 + 2]) * .35f;
            int c0 = (int) Math.floor(x / 8), c1 = (int) Math.floor(z / 8); for (int gz = c1 - 2; gz <= c1 + 2; gz++) for (int gx = c0 - 2; gx <= c0 + 2; gx++) for (int t : w.treesIn(gx, gz)) { if (World.treeRadius(w.trees, t) <= 0) continue; float ax = w.trees[t] - x, az = w.trees[t + 1] - z, al = -(ax * ux + az * uz), ac = Math.abs(ax * dx + az * dz); if (al > -4 && al < o && ac < 2.2f) sc -= 2.5f; if (job.to != null && Math.abs(ax * ux + az * uz) < 3 && ac < 15) sc -= 2.5f; } for (int r : w.rocksNear(x, z)) sc -= 1.5f;
            if (sc > bs) { bs = sc; b = new float[]{x, z, (float) Math.atan2(ux + dx * .35f, uz + dz * .35f), (float) Math.atan2(dx, dz)}; } } }
        return b != null ? b : new float[]{job.x, job.z, 0, 0};
    }
    /** runs the physics for one frame and looks after the job */
    public void update(float dt) {
        ti -= dt; if (sayT > 0) sayT -= dt; if (route.on && ti <= 0) { ti = .25f; route.guide(me.p[0], me.p[2], g); gx = g[0]; gz = g[1]; left = g[2]; }
        if (job != null && stage == 0) appear();
        if (job == null) { leaveT += dt; if (leaveT > 4) { if (other != null && far(other)) { sim.all.remove(other); other = null; } if (trailer != null && me.trailer != trailer && far(trailer)) { sim.all.remove(trailer); trailer = null; } } return; }
        if ((job.kind == GOODS || job.kind == LOST) && stage == 1) { float h = Math.max(me.hit, trailer != null ? trailer.hit : 0); if (h > 2.6f && idleT <= 0) { care = Math.max(.3f, care - (h - 2) * .02f); idleT = .5f; } idleT -= dt; }
        big.step(dt);
        if (trailer != null && stage == 1 && me.trailer == null && far(trailer)) tell("The trailer is behind you", 2);
        if (other != null && job.kind == RESCUE && !freed) { boolean on = w.road(other.p[0], other.p[2], q) && q[0] < World.HW[(int) q[2]] + 2.2f; okT = on ? okT + dt : 0; if (okT > .5f) { freed = true; okT = 0; if (me.roped == other) me.unhook(); other.throttle = 0; other.brake = 1; other.gearMode = 1; finish(); } }
        if (other != null && job != null && job.kind == TOW && stage == 1 && Math.hypot(other.p[0] - job.to.x, other.p[2] - job.to.z) < 23) { if (me.roped == other) me.unhook(); other.brake = 1; freed = true; finish(); }
        if (other != null && job != null) helper();
    }
    private boolean far(Vehicle v) { return Math.hypot(v.p[0] - me.p[0], v.p[2] - me.p[2]) > 130; }
    /** the driver of the other vehicle steers after the rope and helps with the gas */
    private void helper() {
        Vehicle o = other; if (me.roped != o) { o.throttle = 0; o.brake = 1; o.steerIn = 0; o.handbrake = true; return; } o.handbrake = false; boolean front = me.rz_ > 0; float dx = me.wx(0, 0, me.ropeZ()) - o.wx(0, 0, me.rz_), dz = me.wz(0, 0, me.ropeZ()) - o.wz(0, 0, me.rz_), a = (float) Math.atan2(dx, dz) - o.yaw() - (front ? 0 : (float) Math.PI); a = (float) Math.atan2(Math.sin(a), Math.cos(a)); o.steerIn = Math.max(-1, Math.min(1, (front ? a : -a) * 1.6f)); boolean tight = me.ropeF > 300; float sp = o.speed() * (front ? 1 : -1), mine = (float) Math.hypot(me.v[0], me.v[2]);
        o.brake = !tight && sp > mine + .25f && me.ropeNow < me.ropeL - .3f ? Math.min(.6f, (sp - mine) * .4f + .1f) : 0; if (!o.passive) { o.gearMode = front ? 1 : -1; o.drive = Vehicle.H4; o.throttle = tight && sp < 2.2f ? .55f : 0; }
    }
    /** after a rescue of ourselves: the trailer comes along */
    public void regroup() { helped = true; if (me.winchOn) me.unhook(); if (trailer != null && stage == 1 && job != null) behind(); }
    void behind() { float L = me.s.zBack - .14f - trailer.tongueZ(); float c = trailer.cargo; big.settle(); trailer.place(me.wx(0, 0, L), me.wz(0, 0, L), me.yaw()); trailer.cargo = c; me.couple(trailer); }
    /** carry on with a job after the app was closed: goods and trailers are with us, stranded vehicles are found again */
    public void again(int index, int st, float care) { if (index < 0 || index >= offers.size()) return; again(offers.get(index), st, care); }
    public void again(Job j, int st, float care) { take(j); this.care = care; if (st == 1) { if (job.kind == GOODS || job.kind == LOST) { stage = 1; if (job.trailer) { makeTrailer(me.p[0], me.p[2], me.yaw()); behind(); } else load(me, job); aim(); } } say = null; }
}

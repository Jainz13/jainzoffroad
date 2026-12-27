package com.jainz.offroad;
import java.util.ArrayList;
/** What stands at each named place: buildings, stacks of goods, and a clear bay to park or load in. Pure Java. */
public final class Places {
    public static final class Item { public String model; public float x, y, z, yaw, hw, hl; public boolean snow; }
    public static final class Place { public World.Site s; public final ArrayList<Item> items = new ArrayList<Item>(); public float bx, bz, yaw, px, pz; public boolean pump; public final ArrayList<float[]> walls = new ArrayList<float[]>(); }
    /** Hand made layouts of the places that have a lane of their own. Each thing: model, metres along the lane, metres across it, and the way its front faces
     *  (0 along the lane, 90 to the right; left out: towards the lane). Kept free: 17 m each way in front of the bay at 0,7.5, and the lane itself, so a trailer can turn or pass. */
    private static final String[][] LAY = {
        {"Market town", "shop -104,14 house -88,13 house3 -70,14 shop -52,14 shop 30,15 house2 50,13 house3 68,14 shop 88,14 house 106,13 house2 -102,-13 shop -84,-14 house -64,-13 house3 -44,-14 shop -22,-14 stall -6,-11 stall 0,-11 stall 6,-11 stall 12,-11 shop 32,-14 house 52,-13 house2 72,-13 house3 94,-14 watertower -26,34 barn 26,40 silo 42,42 shrine 2,-38,90 wall -72,30,90 wall -66,30,90 wall -60,30,90 house2 -88,34,90 house -50,36,90 container 0,24,0 crates 9,23 barrels -9,23"},
        {"Harbour town", "house2 -78,12 house -62,13 shop -42,14 house3 28,14 house 46,13 house2 64,12 house 82,13 shop -76,-14 house3 -56,-14 house2 -38,-12 house -20,-13 shop 2,-14 house 20,-13 house3 40,-14 house2 60,-12 boat 76,-14,20 boat 84,-15,10 watertower 54,34 container -12,22,0 container -2,22,0 container 8,22,0 crates 18,21 wall -60,-28,90 wall -54,-28,90 wall -48,-28,90 wall -42,-28,90"},
        {"Barley farm", "barn -32,17 silo -46,16 silo -46,21 house 34,14 shed 12,-14 bale -10,-11 bale -14,-11 bale -18,-12 watertower 38,-16 fence -24,34,90 fence -18,34,90 fence -12,34,90 fence -6,34,90 fence 0,34,90 fence 6,34,90 fence 12,34,90 corn -48,72,0 corn -32,72,0 corn -16,72,0 corn 0,72,0 corn 16,72,0 corn 32,72,0 corn -48,88,0 corn -32,88,0 corn -16,88,0 corn 0,88,0 corn 16,88,0 corn 32,88,0 crop 80,80,0 crop 96,80,0 crop 80,96,0 crop 96,96,0 crop 112,80,0 crop 112,96,0"},
        {"Greenhouses", "glasshouse -50,20,90 glasshouse -42,20,90 glasshouse -34,20,90 glasshouse 28,20,90 glasshouse 36,20,90 glasshouse 44,20,90 house2 -30,-13 shed 6,-14 watertower 30,-16 crates -10,-11 crates -14,-11 barrels 18,-11 crop 46,76,0 crop 62,76,0 crop 78,76,0 crop 46,92,0 crop 62,92,0 crop 78,92,0 crop 46,108,0 crop 62,108,0 corn -52,-80,0 corn -36,-80,0 corn -20,-80,0 corn -4,-80,0 corn 12,-80,0 corn -52,-96,0 corn -36,-96,0 corn -20,-96,0 corn -4,-96,0"},
        {"Hay farm", "barn 30,17 house3 -32,14 bale 46,13 bale 50,13 bale 54,13 silo 14,-15 shed -14,-15 wall -46,-12,90 wall -40,-12,90 wall -34,-12,90 wall -28,-12,90 bale -50,76 bale -30,96 bale -8,82 bale 18,100 bale 36,78 crop -10,-84,0 crop 6,-84,0 crop 22,-84,0 crop 38,-84,0 crop 54,-84,0 crop -10,-100,0 crop 6,-100,0 crop 22,-100,0 crop 38,-100,0"},
        {"Pump house", "house2 -30,12 watertower 28,14 pipeline -10,-13,0 pipeline 2,-13,0 pipeline 14,-13,0 pipeline 26,-13,0 shed -30,-14 barrels -14,-8 container 2,18,0"},
        {"Cedar camp", "stack -32,12,90 stack -38,20,90 stack 30,13,90 stack 40,13,90 stack 34,21,90 cabin 8,-14 cabin 20,-14 shed -14,-15 logs -30,-11 logs -34,-11 crane 38,-13,90 barrels 0,-11"},
        {"Hunter hut", "cabin 4,-12 crates -5,-9 logs 12,-11 tent -14,9 fence -10,-14,90 fence -16,-14,90"},
        {"North light", "lighthouse 16,-15,90 house2 -8,-13 wall 26,-9 wall 28,-22,0 wall 8,-25,90 wall 2,-25,90 boat -26,11,30 crates -18,-10"},
        {"Old mine", "adit -28,-22,90 adit 26,-23,90 belt -4,-19,-90 shed 34,14 wreck -26,13,20 scrap 24,16 cabin -34,20 barrels 14,-10 container 10,20,0"},
        {"Pass hut", "cabin 2,-12 logs -8,-10 wall 12,-10 wall 18,-12 tent -13,9"},
        {"Ridge view", "cabin -2,-12 crates 7,-9 mast 14,13 wall -14,10 wall -20,12"},
        {"Ice fishers", "tent -22,9 tent -28,12 tent 24,10 tent 30,10 cabin -8,-12 cabin 8,-12 boat 20,-13,10 boat 28,-13,0 crates -18,-9 barrels -24,-9 fence 34,-10,90"},
        {"North shore", "house -34,12 house2 32,12 cabin 44,12 cabin -14,-12 shed 4,-15 boat 20,-12,20 boat 28,-13,10 boat 36,-12,0 jetty -34,-20,-90 crates 12,-10 crates 15,-10 container 0,20,0"},
        {"Pine camp", "stack -36,12,90 stack -26,12,90 stack -36,20,90 stack 28,12,90 stack 38,12,90 crane -32,-13,90 cabin 8,-13 cabin 20,-13 cabin 32,-13 shed -10,-15 logs 26,20 barrels 0,-10"},
        {"Airstrip", "hangar -40,24 hangar -66,24 house3 26,15 watertower 44,17 pump -22,14 barrels -24,17 barrels -20,17 container 60,14,0 container 68,14,0 crates 76,13 sock 100,-12 sock -150,-12 wreck -100,20,10 mast 90,22 shed 0,26"},
        {"Upper cutting", "stack 28,12,90 stack 38,12,90 stack 33,20,90 cabin -28,12 cabin -40,12 stack -22,-12,90 stack -32,-12,90 shed 10,-15 crane 34,-13,90 logs -10,-10 barrels 0,-10"},
        {"Log landing", "stack -32,12,90 stack -40,12,90 stack 26,-13,90 stack 36,-13,90 stack 36,-21,90 cabin 28,12 shed -8,-15 logs 8,-10 logs 12,-10 barrels 2,-9"},
        {"Stone yard", "belt -28,18,90 belt -44,18,90 crane 30,15,0 house2 -30,-13 shed 4,-15 wall 26,-10 wall 32,-10 wall 38,-10 wall 26,-13 wall 32,-13 wall 38,-13 container -14,-11,0 barrels 14,-9"},
        {"Tea terraces", "house -30,12 house3 30,13 shed 8,-14 shrine -26,-18,90 wall -40,10 wall 40,10 crates -6,-10 crates -9,-10 crop -58,72,0 crop -42,72,0 crop -26,72,0 crop -10,72,0 crop 6,72,0 crop -58,86,0 crop -42,86,0 crop -26,86,0 crop -10,86,0 crop 6,86,0 crop -36,-76,0 crop -20,-76,0 crop -4,-76,0 crop 12,-76,0 crop 28,-76,0 crop 44,-76,0"},
        {"Sheep farm", "barn -30,16 house 30,13 shed 8,-15 wall -50,-11 wall -44,-11 wall -38,-11 wall -32,-11 wall -26,-11 wall -20,-11 wall -53,-14,0 wall -53,-20,0 wall -17,-14,0 wall -17,-20,0 wall -50,-23 wall -44,-23 wall -38,-23 wall -32,-23 wall -26,-23 wall -20,-23 bale 26,-11 bale 30,-11 silo 44,-14"},
        {"Highway fuel", "shop -2,-22 pump -8,-11 pump 0,-11 pump 8,-11 shed 32,15 shed 44,15 house3 -34,14 container -24,-13,0 container 24,-13,0 container 40,-14,0 watertower -46,-16 barrels 24,12 stall -14,-20"},
        {"Pipe yard", "pipes -42,12,0 pipes -30,12,0 pipes 28,12,0 pipes 41,12,0 crane -30,-14,90 crane 34,-14,90 pipes -46,-14,0 shed 8,-15 house2 -10,-14 pipeline 56,-10,0 pipeline 56,10,0 container -4,20,0 container 6,20,0 pipes 20,-24,0"},
        {"Scrapyard", "scrap -28,11 scrap -34,11 scrap -40,11 scrap -28,17 scrap -36,17 scrap 26,11 scrap 32,11 scrap 38,11 wreck 28,20,30 crane 30,-14,90 shed 4,-15 container -14,-12,0 wreck -30,-13,80 wreck -40,-13,60 scrap -22,-12 barrels 14,-9"},
        {"Old diggings", "adit 0,-24,90 wreck -22,11,20 belt 22,-20,-90 shed 26,13 barrels -12,-10 scrap -24,-12 tent 16,11"},
        {"Oasis", "tent -24,10 tent -30,11 tent 24,10 tent 30,12 tent -6,-11 tent 4,-11 stall 14,-10 watertower -28,-15 crates -14,-9 barrels -17,-9 container 34,-12,0"},
        {"Drill site", "rig -28,18 shed 28,15 container 8,-12,0 container 16,-12,0 house2 -34,-13 pipes 30,-15,0 pipeline -8,-14,0 barrels 22,-9 barrels 25,-9 crane 40,14,90 container -18,-12,0"},
        {"Lost convoy", "wreck -26,9,12 wreck -13,-9,-8 wreck 4,-10,20 wreck 20,-8,150 wreck 32,8,40 container -4,-14,30 crates 12,-12 barrels -20,-11 barrels 26,11 tent 14,-15"},
        {"Dune well", "watertower 8,-12 tent -10,-10 tent -15,9 barrels 2,-8 fence -4,-15,90"},
        {"South cutting", "stack 28,12,90 stack 38,12,90 stack 46,12,90 stack 34,20,90 cabin -28,12 cabin -40,12 shed 6,-15 crane -28,-13,90 stack -30,-12,90 logs 18,-10 logs 22,-10 barrels -8,-10"},
        {"Shell cove", "house -62,12 house2 -46,12 shop -28,14 house2 30,12 house3 48,14 house 66,13 house -58,-13 house2 -40,-12 house3 -20,-14 shed 2,-15 boat 18,-12,30 boat 25,-13,15 boat 32,-12,5 boat 39,-13,350 jetty 52,-20,-90 stall -30,24 crates 11,-10 crates 14,-10 watertower 24,32"},
        {"South fuel", "shop 2,-22 pump -6,-11 pump 2,-11 pump 10,-11 shed -32,15 house -36,-13 container 30,-13,0 container 24,13,0 barrels -22,12 watertower 42,16 stall 16,-20"},
        {"Fish farm", "jetty -34,18,90 jetty -24,18,90 boat -14,16,80 boat 26,11,10 shed 30,-15 house 8,-13 glasshouse -30,-18,90 glasshouse -20,-18,90 watertower 42,14 crates 0,-9 barrels -4,-9 container 34,18,0"},
        {"Reed hut", "cabin 2,-12 jetty -14,-14,-90 boat 14,-10,20 tent 14,9 logs -6,-10"},
        {"Sunk barge", "boat -18,10,40 boat 12,-12,200 wreck 18,10,70 container -6,-12,20 container 2,-17,60 crates -12,-9 barrels 6,-9 tent -22,-10"},
        {"Beacon point", "mast 10,-14 cabin -6,-12 wall 20,9 wall 26,10 wall -20,10 crates 2,-9"},
        {"Shrine wood", "shrine 0,-19,90 wall -12,-9 wall -18,-9 wall 12,-9 wall 18,-9 house2 -22,12 stall 20,-14 logs 18,11"}};
    public final Place[] all; private final World w; private final float[] q = new float[4];
    // half width and half length on the ground
    /** how far away a thing is still drawn, so the number of buildings drawn stays bounded */
    static float far(Item i) { String m = i.model; if (m.equals("mast") || m.equals("lighthouse")) return 3000; if (m.equals("rig") || m.equals("watertower") || m.equals("silo") || m.equals("hangar")) return 1000; if (m.equals("crop") || m.equals("corn") || m.equals("crates") || m.equals("barrels") || m.equals("wall") || m.equals("fence") || m.equals("bale")) return 240; return i.hl > 2 ? 600 : 260; }
    private static float[] size(String m) { if (m.equals("cabin")) return new float[]{4.6f, 4.1f}; if (m.equals("shed")) return new float[]{4.2f, 4.5f}; if (m.equals("container")) return new float[]{1.3f, 3.1f}; if (m.equals("tent")) return new float[]{1.6f, 2.3f}; if (m.equals("mast")) return new float[]{1.3f, 1.3f}; if (m.equals("logs")) return new float[]{.95f, 2.0f}; if (m.equals("pump")) return new float[]{.6f, .6f}; if (m.equals("crates")) return new float[]{.75f, .7f}; for (int i = 0; i < SZ.length; i += 3) if (SZ[i].equals(m)) return new float[]{Float.parseFloat(SZ[i + 1]), Float.parseFloat(SZ[i + 2])}; return new float[]{.85f, 1.1f}; }
    private static final String[] SZ = {"house", "4.4", "3.5", "house2", "3.8", "3.3", "house3", "5", "3.7", "shop", "4.6", "3.6", "shrine", "3", "3", "barn", "5.6", "4.3", "silo", "1.8", "1.8", "glasshouse", "3", "9", "watertower", "2.2", "2.2", "crane", "0", "0", "hangar", "0", "0", "stack", "3.2", "3.1", "pipes", "2.6", "5.6", "pipeline", ".9", "6", "wreck", "1.1", "3.6", "boat", "1.2", "3.4", "jetty", "1.6", "8", "wall", "3", ".35", "fence", "3", ".15", "lighthouse", "2.1", "2.1", "crop", "0", "0", "corn", "0", "0", "bale", "1.4", ".7", "adit", "4.2", "2.6", "rig", "3.2", "3.2", "stall", "1.6", "1.1", "scrap", "2.1", "2", "belt", "2.6", "5", "weir", "11", "1.2", "sock", ".2", ".2", "lorry", "1.1", "3.1"};

    public Places(World w) {
        this.w = w; all = new Place[w.sites.length];
        for (int i = 0; i < all.length; i++) {
            Place p = all[i] = new Place(); p.s = w.sites[i]; String[] mine = null; for (String[] s : LAY) if (s[0].equals(p.s.name)) mine = s; if (mine != null && lay(p, mine[1])) continue; boolean snow = w.plane(World.P_SNOW, p.s.x, p.s.z) > .10f; bay(p);
            String l; switch (p.s.kind) { case 1: l = "cabin pump shed barrels crates"; break; case 2: l = p.s.name.equals("Sawmill") ? "shed logs logs logs container barrels" : "shed container crates crates barrels logs"; break; case 3: l = "shed container container barrels barrels crates"; break; case 4: l = "tent tent tent crates barrels container"; break; default: l = "mast container barrels"; }
            int n = 0; for (String m : l.split(" ")) put(p, m, snow, i * 1.7f + n++ * 2.1f);
        }
    }
    /** sets a place out as its plan says; a thing that would stand on a road moves back from it a little, or stays away */
    private boolean lay(Place p, String plan) {
        float bd = 1e9f, dx = 0, dz = 1; for (float[] r : w.roads) for (int k = 0; k + 5 < r.length; k += 3) { float d = (float) Math.hypot((r[k] + r[k + 3]) / 2 - p.s.x, (r[k + 1] + r[k + 4]) / 2 - p.s.z); if (d < bd) { bd = d; dx = r[k + 3] - r[k]; dz = r[k + 4] - r[k + 1]; } } if (bd > 20) return false;
        p.yaw = (float) Math.atan2(dx, dz); float f = (float) Math.sin(p.yaw), g = (float) Math.cos(p.yaw); p.bx = p.s.x + g * 7.5f; p.bz = p.s.z - f * 7.5f; float[] c = new float[4];
        for (String e : plan.split(" (?=[a-z])")) { int sp = e.indexOf(' '); String m = e.substring(0, sp); String[] n = e.substring(sp + 1).split(","); float u = Float.parseFloat(n[0]), v = Float.parseFloat(n[1]), a = n.length > 2 ? Float.parseFloat(n[2]) : v > 0 ? -90 : 90; float[] s = size(m); boolean low = s[0] == 0; float rad = low ? m.equals("crane") ? 5 : m.equals("hangar") ? 9 : 9.5f : Math.max(s[0], Math.min(s[1], 6));
            for (int t = 0; t < 7; t++) { float vv = v + Math.signum(v) * t * 2.2f, x = p.s.x + f * u + g * vv, z = p.s.z + g * u - f * vv; boolean on = false; for (int q0 = -1; q0 <= 1; q0++) for (int q1 = -1; q1 <= 1; q1++) if (w.road(x + q0 * rad * .7f, z + q1 * rad * .7f, q) && q[0] < World.HW[(int) q[2]] + 1.6f) on = true; if (on) continue; if (w.waterAt(x, z) > w.coarse(x, z) + .3f && !m.equals("jetty") && !m.equals("boat")) break;
                Item o = new Item(); o.model = m; o.x = x; o.z = z; o.snow = w.plane(World.P_SNOW, x, z) > .10f; o.yaw = p.yaw + (float) Math.toRadians(a) + (m.equals("cabin") || m.equals("shed") ? 1.5708f : 0); o.hw = s[0]; o.hl = low ? 8 : s[1]; float cs = (float) Math.cos(o.yaw), sn = (float) Math.sin(o.yaw);
                o.y = Math.hypot(x - p.s.x, z - p.s.z) < 22 ? p.s.y : ground(x, z); if (!m.equals("jetty") && !m.equals("weir")) for (int k = 0; k < 4; k++) { float h0 = (k & 1) == 0 ? rad * .6f : -rad * .6f, h1 = k < 2 ? rad * .6f : -rad * .6f; o.y = Math.min(o.y, ground(x + h0 * cs + h1 * sn, z - h0 * sn + h1 * cs) + .12f); }
                p.items.add(o); if (m.equals("pump")) { p.pump = true; p.px = x; p.pz = z; } if (!low) walls(p, o, s, 1.0f); else if (m.equals("hangar")) for (int k = -8; k <= 8; k += 2) { p.walls.add(new float[]{x + 8.4f * cs + k * sn, z - 8.4f * sn + k * cs, .5f}); p.walls.add(new float[]{x - 8.4f * cs + k * sn, z + 8.4f * sn + k * cs, .5f}); if (Math.abs(k) < 8) p.walls.add(new float[]{x + k * cs - 7.8f * sn, z - k * sn - 7.8f * cs, .5f}); } else if (m.equals("crane")) for (int k = 0; k < 4; k++) { float h0 = (k & 1) == 0 ? 6.5f : -6.5f, h1 = k < 2 ? 2.2f : -2.2f; p.walls.add(new float[]{x + h0 * cs + h1 * sn, z - h0 * sn + h1 * cs, .3f}); }
                break; } }
        return true;
    }
    private float ground(float x, float z) { return w.wild(x, z); }
    private static void walls(Place p, Item o, float[] s, float big) { float c = (float) Math.cos(o.yaw), sn = (float) Math.sin(o.yaw), cr = Math.min(big, Math.min(s[0], s[1])), step = big * 1.75f; for (float u = -s[0] + cr; u <= s[0] - cr + .01f; u += Math.max(.05f, Math.min(step, 2 * (s[0] - cr)))) for (float v = -s[1] + cr; v <= s[1] - cr + .01f; v += Math.max(.05f, Math.min(step, 2 * (s[1] - cr)))) { if (Math.abs(u) < s[0] - cr - step - .05f && Math.abs(v) < s[1] - cr - step - .05f) continue; p.walls.add(new float[]{o.x + u * c + v * sn, o.z - u * sn + v * c, cr}); } }
    /** a level spot beside the road, turned along it */
    private void bay(Place p) {
        float best = 1e9f; for (int a = 0; a < 48; a++) for (int r = 6; r <= 13; r++) { double t = a * Math.PI / 24; float x = p.s.x + (float) Math.sin(t) * r, z = p.s.z + (float) Math.cos(t) * r; if (!w.road(x, z, q)) q[0] = 20; float c = Math.abs(q[0] - 7.5f) * 2 + Math.abs(r - 9) * .3f; if (c < best) { best = c; p.bx = x; p.bz = z; } }
        // direction of the road next to it
        float bd = 1e9f; for (float[] r : w.roads) for (int k = 0; k + 5 < r.length; k += 3) { float d = (float) Math.hypot(r[k] - p.bx, r[k + 1] - p.bz); if (d < bd) { bd = d; p.yaw = (float) Math.atan2(r[k + 3] - r[k], r[k + 4] - r[k + 1]); } }
    }
    private void put(Place p, String m, boolean snow, float a0) {
        float[] s = size(m); float rad = (float) Math.hypot(s[0], s[1]);
        for (int k = 0; k < 600; k++) {
            float a = a0 + k * 2.39996f, r = 10.5f + rad + (k % 11) * 1.1f; if (r > 24.5f) continue; float x = p.s.x + (float) Math.sin(a) * r, z = p.s.z + (float) Math.cos(a) * r; if (w.road(x, z, q) && q[0] < 3.6f + rad + .8f) continue; if (Math.hypot(x - p.bx, z - p.bz) < rad + 5.2f) continue; float fx = (float) Math.sin(p.yaw), fz = (float) Math.cos(p.yaw), al = (x - p.bx) * fx + (z - p.bz) * fz, ac = (x - p.bx) * fz - (z - p.bz) * fx; if (Math.abs(al) < 17 + rad && Math.abs(ac) < 3 + rad) continue;
            boolean ok = true; for (Item o : p.items) if (Math.hypot(o.x - x, o.z - z) < rad + Math.hypot(o.hw, o.hl) + (rad > 3 && o.hl > 2 ? 1.2f : .3f)) ok = false; if (!ok) continue;
            Item o = new Item(); o.model = m; o.x = x; o.y = p.s.y; o.z = z; o.hw = s[0]; o.hl = s[1]; o.snow = snow; o.yaw = (float) Math.atan2(p.s.x - x, p.s.z - z); p.items.add(o); if (m.equals("pump")) { p.pump = true; p.px = x; p.pz = z; }
            float c = (float) Math.cos(o.yaw), sn = (float) Math.sin(o.yaw), step = .8f, cr = Math.min(.45f, Math.min(s[0], s[1])); for (float u = -s[0] + cr; u <= s[0] - cr + .01f; u += Math.max(.05f, Math.min(step, 2 * (s[0] - cr)))) for (float v = -s[1] + cr; v <= s[1] - cr + .01f; v += Math.max(.05f, Math.min(step, 2 * (s[1] - cr)))) { if (Math.abs(u) < s[0] - cr - .85f && Math.abs(v) < s[1] - cr - .85f) continue; p.walls.add(new float[]{x + u * c + v * sn, z - u * sn + v * c, cr}); }
            return;
        }
    }
    private Place last; private float lx = -1e6f, lz;
    /** only the walls within reach of the place we are near are tested against vehicles */
    public Place near(float x, float z) { Place b = null; float bd = 200; for (Place p : all) { float d = (float) Math.hypot(p.s.x - x, p.s.z - z); if (d < bd) { bd = d; b = p; } } if (b != last || Math.hypot(x - lx, z - lz) > 12) { last = b; lx = x; lz = z; w.solids.clear(); if (b != null) for (float[] s : b.walls) if (Math.abs(s[0] - x) < 55 && Math.abs(s[1] - z) < 55) w.solids.add(s); } return bd < 90 ? b : null; }
    public Place of(World.Site s) { for (Place p : all) if (p.s == s) return p; return all[0]; }
}

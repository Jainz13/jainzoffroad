package com.jainz.offroad;
import java.util.ArrayList;
/** What stands at each named place: buildings, stacks of goods, and a clear bay to park or load in. Pure Java. */
public final class Places {
    public static final class Item { public String model; public float x, z, yaw, hw, hl; public boolean snow; }
    public static final class Place { public World.Site s; public final ArrayList<Item> items = new ArrayList<Item>(); public float bx, bz, yaw, px, pz; public boolean pump; public final ArrayList<float[]> walls = new ArrayList<float[]>(); }
    public final Place[] all; private final World w; private final float[] q = new float[4];
    // half width and half length on the ground
    private static float[] size(String m) { if (m.equals("cabin")) return new float[]{4.6f, 4.1f}; if (m.equals("shed")) return new float[]{4.2f, 4.5f}; if (m.equals("container")) return new float[]{1.3f, 3.1f}; if (m.equals("tent")) return new float[]{1.6f, 2.3f}; if (m.equals("mast")) return new float[]{1.3f, 1.3f}; if (m.equals("logs")) return new float[]{.95f, 2.0f}; if (m.equals("pump")) return new float[]{.6f, .6f}; if (m.equals("crates")) return new float[]{.75f, .7f}; return new float[]{.85f, 1.1f}; }

    public Places(World w) {
        this.w = w; all = new Place[w.sites.length];
        for (int i = 0; i < all.length; i++) {
            Place p = all[i] = new Place(); p.s = w.sites[i]; boolean snow = w.plane(World.P_SNOW, p.s.x, p.s.z) > .10f; bay(p);
            String l; switch (p.s.kind) { case 1: l = "cabin pump shed barrels crates"; break; case 2: l = p.s.name.equals("Sawmill") ? "shed logs logs logs container barrels" : "shed container crates crates barrels logs"; break; case 3: l = "shed container container barrels barrels crates"; break; case 4: l = "tent tent tent crates barrels container"; break; default: l = "mast container barrels"; }
            int n = 0; for (String m : l.split(" ")) put(p, m, snow, i * 1.7f + n++ * 2.1f);
        }
    }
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
            Item o = new Item(); o.model = m; o.x = x; o.z = z; o.hw = s[0]; o.hl = s[1]; o.snow = snow; o.yaw = (float) Math.atan2(p.s.x - x, p.s.z - z); p.items.add(o); if (m.equals("pump")) { p.pump = true; p.px = x; p.pz = z; }
            float c = (float) Math.cos(o.yaw), sn = (float) Math.sin(o.yaw), step = .8f, cr = Math.min(.45f, Math.min(s[0], s[1])); for (float u = -s[0] + cr; u <= s[0] - cr + .01f; u += Math.max(.05f, Math.min(step, 2 * (s[0] - cr)))) for (float v = -s[1] + cr; v <= s[1] - cr + .01f; v += Math.max(.05f, Math.min(step, 2 * (s[1] - cr)))) { if (Math.abs(u) < s[0] - cr - .85f && Math.abs(v) < s[1] - cr - .85f) continue; p.walls.add(new float[]{x + u * c + v * sn, z - u * sn + v * c, cr}); }
            return;
        }
    }
    private Place last;
    /** only the walls of the place we are near are tested against vehicles */
    public Place near(float x, float z) { Place b = null; float bd = 90; for (Place p : all) { float d = (float) Math.hypot(p.s.x - x, p.s.z - z); if (d < bd) { bd = d; b = p; } } if (b != last) { last = b; w.solids.clear(); if (b != null) w.solids.addAll(b.walls); } return b; }
    public Place of(World.Site s) { for (Place p : all) if (p.s == s) return p; return all[0]; }
}

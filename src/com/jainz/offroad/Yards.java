package com.jainz.offroad;
import com.badlogic.gdx.utils.BufferUtils; import java.nio.FloatBuffer; import java.util.ArrayList;
/** The many small things of the places, sorted by model, so each kind is drawn in one go. Takes them out of the list it is given. */
final class Yards {
    private static final int MAX = 1200; final String[] name; final int kinds; final int[] first; final FloatBuffer buf = BufferUtils.newFloatBuffer(MAX * 6); private final float[][] at; private final float[] far, size;
    Yards(ArrayList<Renderer.Prop> all) {
        ArrayList<String> n = new ArrayList<String>(); ArrayList<ArrayList<Renderer.Prop>> l = new ArrayList<ArrayList<Renderer.Prop>>(); ArrayList<Renderer.Prop> rest = new ArrayList<Renderer.Prop>();
        for (Renderer.Prop p : all) { if (!Places.small(p.model)) { rest.add(p); continue; } int k = n.indexOf(p.model); if (k < 0) { k = n.size(); n.add(p.model); l.add(new ArrayList<Renderer.Prop>()); } l.get(k).add(p); }
        all.clear(); all.addAll(rest); kinds = n.size(); name = n.toArray(new String[0]); at = new float[kinds][]; far = new float[kinds]; size = new float[kinds]; first = new int[kinds + 1];
        for (int k = 0; k < kinds; k++) { ArrayList<Renderer.Prop> q = l.get(k); at[k] = new float[q.size() * 6]; far[k] = q.get(0).far; size[k] = name[k].equals("crop") || name[k].equals("corn") ? 12 : 3.4f; for (int i = 0; i < q.size(); i++) { Renderer.Prop p = q.get(i); int o = i * 6; at[k][o] = p.x; at[k][o + 1] = p.y; at[k][o + 2] = p.z; at[k][o + 3] = 1; at[k][o + 4] = p.yaw; } }
    }
    /** what is in view and near enough: fills buf and first, returns how many. reach is metres for a shadow, a factor for the picture */
    int pick(float[] view, float[] cam, float reach, boolean shadow) {
        int n = 0; buf.clear(); for (int k = 0; k < kinds; k++) { first[k] = n; float f = shadow ? reach : far[k] * reach, r = size[k]; f *= f; float[] a = at[k]; for (int o = 0; o < a.length && n < MAX; o += 6) { float dx = a[o] - cam[0], dz = a[o + 2] - cam[2]; if (dx * dx + dz * dz > f || !M4.sees(view, a[o] - r, a[o + 1] - 1, a[o + 2] - r, a[o] + r, a[o + 1] + 3, a[o + 2] + r)) continue; buf.put(a, o, 6); n++; } }
        first[kinds] = n; buf.flip(); return n;
    }
}

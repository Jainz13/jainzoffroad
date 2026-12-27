package com.jainz.offroad;

import com.badlogic.gdx.graphics.GL20;
import java.io.*;
import java.nio.*;
import java.util.HashMap;

/** Reads the model files written by tools/make_models.py and tools/make_textures.py. */
public final class Models {
    public static float[][] rockTops(DataInputStream in) throws IOException {
        byte[] b = all(in); FloatBuffer f = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); float[][] t = new float[b.length / (World.RH * World.RH * 4)][World.RH * World.RH]; for (float[] a : t) f.get(a); return t;
    }
    static byte[] all(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); in.close(); return o.toByteArray(); }
    static HashMap<String, GLX.Geo> load(InputStream in, boolean tree) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(all(in)).order(ByteOrder.LITTLE_ENDIAN); boolean tight = b.getInt() == 0x324d4f4a; int n = b.getInt(); HashMap<String, GLX.Geo> out = new HashMap<String, GLX.Geo>(); int F = GL20.GL_FLOAT, B = GL20.GL_UNSIGNED_BYTE;
        int stride = tree ? 36 : 32; int[][] at = tree ? new int[][]{{0, 3, F, 0}, {1, 3, F, 12}, {2, 2, F, 24}, {3, 4, B, 32}} : new int[][]{{0, 3, F, 0}, {1, 3, F, 12}, {2, 4, B, 24}, {3, 4, B, 28}};
        for (int i = 0; i < n; i++) {
            byte[] nm = new byte[16]; b.get(nm); String name = new String(nm, "UTF-8").replace("\0", ""); int nv = b.getInt(), ni = b.getInt();
            byte[] v = new byte[nv * stride]; b.get(v); int[] ix = new int[ni]; for (int k = 0; k < ni; k++) ix[k] = tight && nv < 65536 ? b.getShort() & 0xffff : b.getInt();
            if (!tree) lenses(v, nv, stride, ix); ByteBuffer vb = GLX.bytes(v.length); vb.put(v).flip(); IntBuffer ib = GLX.bytes(ni * 4).asIntBuffer(); ib.put(ix).flip();
            out.put(name, GLX.geo(vb, ib, ni, stride, at));
        }
        return out;
    }
    /** Lamps and panes get their place on the part (across, up, and half sizes in steps of 2 cm) in place of a colour, so the shader can draw a bowl, a bulb and a tinted band.
     *  A part is what hangs together: corners at the same spot count as one, whatever their normals. */
    private static void lenses(byte[] v, int nv, int stride, int[] ix) {
        ByteBuffer b = ByteBuffer.wrap(v).order(ByteOrder.LITTLE_ENDIAN); int[] up = new int[nv]; HashMap<Long, Integer> at = new HashMap<Long, Integer>(); boolean any = false;
        for (int i = 0; i < nv; i++) { up[i] = i; int k = v[i * stride + 30] & 255; if (k < 2 || k > 7) { up[i] = -1; continue; } any = true; long key = k; for (int a = 0; a < 3; a++) key = key * 65536 + (Math.round(b.getFloat(i * stride + a * 4) * 2000) & 0xffff); Integer o = at.get(key); if (o == null) at.put(key, i); else up[i] = o; }
        if (!any) return;
        for (int t = 0; t < ix.length; t += 3) { int a = ix[t]; if (up[a] < 0) continue; for (int j = 1; j < 3; j++) { int c = ix[t + j]; if (up[c] < 0) continue; int p = root(up, a), q = root(up, c); if (p != q) up[Math.max(p, q)] = Math.min(p, q); } }
        float[][] box = new float[nv][];
        for (int i = 0; i < nv; i++) { if (up[i] < 0) continue; int r = root(up, i); float[] e = box[r]; if (e == null) e = box[r] = new float[]{1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f}; for (int a = 0; a < 3; a++) { float x = b.getFloat(i * stride + a * 4); e[a] = Math.min(e[a], x); e[3 + a] = Math.max(e[3 + a], x); } }
        for (int i = 0; i < nv; i++) { if (up[i] < 0) continue; float[] e = box[root(up, i)]; int s = e[3] - e[0] >= e[5] - e[2] ? 0 : 2; float w = Math.max(1e-4f, e[3 + s] - e[s]), h = Math.max(1e-4f, e[4] - e[1]); int o = i * stride;
            v[o + 24] = (byte) Math.round((b.getFloat(o + s * 4) - e[s]) / w * 255); v[o + 25] = (byte) Math.round((b.getFloat(o + 4) - e[1]) / h * 255); v[o + 26] = (byte) (nib(w) * 16 + nib(h)); }
    }
    private static int root(int[] up, int i) { while (up[i] != i) { up[i] = up[up[i]]; i = up[i]; } return i; }
    private static int nib(float d) { return Math.max(0, Math.min(15, Math.round(d / 2 / .02f) - 1)); }
}

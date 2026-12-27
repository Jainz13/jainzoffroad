package com.jainz.offroad;

import com.badlogic.gdx.graphics.GL20;
import java.io.*;
import java.nio.*;
import java.util.HashMap;

/** Reads the model files written by tools/make_models.py and tools/make_textures.py. */
public final class Models {
    public static float[][] rockTops(DataInputStream in) throws IOException {
        byte[] b = all(in); FloatBuffer f = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); float[][] t = new float[4][World.RH * World.RH]; for (float[] a : t) f.get(a); return t;
    }
    static byte[] all(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); in.close(); return o.toByteArray(); }
    static HashMap<String, GLX.Geo> load(InputStream in, boolean tree) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(all(in)).order(ByteOrder.LITTLE_ENDIAN); boolean tight = b.getInt() == 0x324d4f4a; int n = b.getInt(); HashMap<String, GLX.Geo> out = new HashMap<String, GLX.Geo>(); int F = GL20.GL_FLOAT, B = GL20.GL_UNSIGNED_BYTE;
        int stride = tree ? 36 : 32; int[][] at = tree ? new int[][]{{0, 3, F, 0}, {1, 3, F, 12}, {2, 2, F, 24}, {3, 4, B, 32}} : new int[][]{{0, 3, F, 0}, {1, 3, F, 12}, {2, 4, B, 24}, {3, 4, B, 28}};
        for (int i = 0; i < n; i++) {
            byte[] nm = new byte[16]; b.get(nm); String name = new String(nm, "UTF-8").replace("\0", ""); int nv = b.getInt(), ni = b.getInt();
            byte[] v = new byte[nv * stride]; b.get(v); ByteBuffer vb = GLX.bytes(v.length); vb.put(v).flip(); IntBuffer ib = GLX.bytes(ni * 4).asIntBuffer(); for (int k = 0; k < ni; k++) ib.put(tight && nv < 65536 ? b.getShort() & 0xffff : b.getInt()); ib.flip();
            out.put(name, GLX.geo(vb, ib, ni, stride, at));
        }
        return out;
    }
}

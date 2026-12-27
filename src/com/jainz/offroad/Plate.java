package com.jainz.offroad;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** The number plate of the player's vehicle: what it says, and the small model with both plates and their raised letters. It is only made again when the text changes. */
public final class Plate {
    static final int MOST = 8; static final String FIRST = "JAINZ 1";
    /** strokes on a grid 4 wide and 6 high, two digits a point, a space lifts the pen; in the order of ABC */
    private static final String ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final String[] INK = {"0004264440 0242", "0006364534330333 334241300000", "4536160501103041", "00062644422000", "46060040 0333", "460600 0333", "453616050110304143 4323", "0006 4046 0343", "2026 1030 1636", "1646 36311001", "0006 4602 1340", "060040", "0006234640", "00064046", "103041453616050110", "00063645443303", "103041453616050110 2240", "00063645443303 2340", "45361605041333 334241301001", "2026 0646", "060110304146", "062046", "0610233046", "0046 0640", "0623 4623 2320", "06460040", "103041453616050110 1135", "152620 1030", "05163645440040", "05163645443313 334241301001", "30360242", "460603334241301001", "453616050110304142330302", "064610", "13040516364544331302011030414233", "0110304145361605041343"};
    private static final byte[] WHITE = {(byte) 225, (byte) 226, (byte) 222, (byte) 255, 70, 0, 0, (byte) 160}, DARK = {45, 47, 52, (byte) 255, 95, 0, 0, (byte) 120}, GREEN = {90, (byte) 170, 85, (byte) 255, 80, 0, 0, (byte) 140};

    private String text = FIRST; private boolean stale = true; private GLX.Geo geo; private String made = "";
    public String text() { return text; }
    /** keeps letters and digits, eight at most; false when nothing is left */
    public boolean set(String t) { String c = clean(t); if (c.length() == 0) return false; if (!c.equals(text)) stale = true; text = c; return true; }
    public static String clean(String t) {
        StringBuilder b = new StringBuilder(); int n = 0; if (t != null) for (int i = 0; i < t.length() && n < MOST; i++) { char c = Character.toUpperCase(t.charAt(i)); if (ABC.indexOf(c) >= 0) { b.append(c); n++; } else if (c == ' ' && b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(c); }
        return b.toString().trim();
    }
    /** middle of the front plate (y, z) and of the rear one (x, y, z), measured from the centre of mass */
    static float[] place(String id) {
        if (id.equals("own")) return new float[]{-.003f, 2.149f, .40f, -.158f, -2.550f};
        if (id.equals("suv")) return new float[]{-0.115f, 2.432f, 0.00f, 0.045f, -2.584f};
        if (id.equals("pickup")) return new float[]{-0.080f, 2.361f, 0.00f, 0.000f, -2.870f};
        if (id.equals("mini")) return new float[]{-0.080f, 1.698f, 0.45f, -0.080f, -1.798f};
        if (id.equals("short")) return new float[]{-0.120f, 2.096f, 0.00f, -0.132f, -2.035f};
        if (id.equals("wagon")) return new float[]{-0.140f, 2.302f, 0.45f, -0.140f, -2.368f};
        if (id.equals("heavy")) return new float[]{-0.170f, 2.803f, 0.00f, -0.090f, -3.244f};
        if (id.equals("comfy")) return new float[]{-0.125f, 2.282f, 0.00f, 0.045f, -2.400f};
        if (id.equals("grand")) return new float[]{-0.200f, 2.620f, 0.00f, -0.165f, -2.796f};
        return null;
    }
    /** a picture of it for the screens */
    void show(Ui ui, float x, float y, float w, float h) { ui.panel(x, y, w, h, 9, INKC, 1); ui.panel(x + 3, y + 3, w - 6, h - 6, 7, PALE, 1); float s = h * .78f, tw = ui.width(text, s); if (tw > w - 24) s *= (w - 24) / tw; ui.text(text, x + w / 2, y + h / 2 - s * .60f, s, 0, INKC, 1); }
    private static final float[] INKC = {.06f, .07f, .09f, 1}, PALE = {.93f, .93f, .91f, 1};

    GLX.Geo model(String id) {
        float[] at = place(id); if (at == null) return null; if (!stale && made.equals(id)) return geo;
        if (geo != null) GLX.drop(geo); geo = null; stale = false; made = id;
        Mesh m = new Mesh(); for (int side = 0; side < 2; side++) one(m, side == 0 ? 0 : at[2], at[side * 3], side == 0 ? at[1] : at[4], side == 0 ? 1 : -1);
        return geo = m.done();
    }
    private void one(Mesh m, float x, float y, float z, int d) {
        m.x = x; m.y = y; m.z = z; m.d = d; float W = .36f, H = .100f; m.rect(-W / 2 + .018f, -H / 2, W / 2, H / 2, 0, WHITE); m.rect(-W / 2, -H / 2, -W / 2 + .018f, H / 2, 0, GREEN);
        float h = .064f, u = h / 6 * .92f, step = u * 5.6f, gap = u * 2.6f, len = -u * 1.6f; for (int i = 0; i < text.length(); i++) len += text.charAt(i) == ' ' ? gap : step; float fit = Math.min(1, (W - .05f) / len); u *= fit; step *= fit; gap *= fit; float px = .008f - len * fit / 2;
        for (int i = 0; i < text.length(); i++) { char c = text.charAt(i); if (c == ' ') { px += gap; continue; } glyph(m, INK[ABC.indexOf(c)], px, -h / 2, u, h / 6); px += step; }
    }
    private static void glyph(Mesh m, String s, float x, float y, float u, float v) {
        float r = .0050f; for (String line : s.trim().split(" ")) { float ox = 0, oy = 0; for (int i = 0; i + 1 < line.length(); i += 2) { float nx = x + (line.charAt(i) - '0') * u, ny = y + (line.charAt(i + 1) - '0') * v; if (i > 0) m.line(ox, oy, nx, ny, r, .007f, DARK); ox = nx; oy = ny; } }
    }

    /** flat pieces that lie on a plate; right and up as the reader sees them */
    private static final class Mesh {
        final java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); final java.util.ArrayList<Integer> ix = new java.util.ArrayList<Integer>(); int n; float x, y, z; int d;
        private final ByteBuffer t = ByteBuffer.allocate(24).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        // the reader in front of the vehicle has its left side (+x) on the right hand
        void at(float a, float h, float out, byte[] c) { t.clear(); t.putFloat(x + a * d).putFloat(y + h).putFloat(z + out * d).putFloat(0).putFloat(0).putFloat(d); b.write(t.array(), 0, 24); b.write(c, 0, 8); n++; }
        void quad() { int k = n - 4; int[] q = {k, k + 1, k + 2, k, k + 2, k + 3}; for (int i : q) ix.add(i); }
        void rect(float x0, float y0, float x1, float y1, float out, byte[] c) { at(x0, y0, out, c); at(x1, y0, out, c); at(x1, y1, out, c); at(x0, y1, out, c); quad(); }
        void line(float ax, float ay, float bx, float by, float r, float out, byte[] c) { float l = (float) Math.hypot(bx - ax, by - ay); if (l < 1e-6f) return; float ux = (bx - ax) / l * r, uy = (by - ay) / l * r, k = .72f; ax -= ux * k; ay -= uy * k; bx += ux * k; by += uy * k; at(ax + uy, ay - ux, out, c); at(bx + uy, by - ux, out, c); at(bx - uy, by + ux, out, c); at(ax - uy, ay + ux, out, c); quad(); }
        GLX.Geo done() { byte[] v = b.toByteArray(); ByteBuffer vb = GLX.bytes(v.length); vb.put(v).flip(); IntBuffer ib = GLX.bytes(ix.size() * 4).asIntBuffer(); for (int i : ix) ib.put(i); ib.flip(); int F = com.badlogic.gdx.graphics.GL20.GL_FLOAT, B = com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE; return GLX.geo(vb, ib, ix.size(), 32, new int[][]{{0, 3, F, 0}, {1, 3, F, 12}, {2, 4, B, 24}, {3, 4, B, 28}}); }
    }
}

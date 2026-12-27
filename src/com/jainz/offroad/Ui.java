package com.jainz.offroad;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.utils.BufferUtils;
import java.nio.FloatBuffer;
import java.util.HashMap;

/** Flat drawing for buttons, dials and text. The screen is always 720 units high and at least 1280 wide: on a squarer one (4:3) the same page stands in the middle, with room above and below. */
final class Ui {
    final GL30 g = Gdx.gl30; float W = WIDE, top; static final float H = 720, WIDE = 1280; private float px = 1; /** for the page test: every line of text with its box */ static java.util.ArrayList<Object[]> texts; private int prog, vao, vbo, lM; int tex; private final FloatBuffer buf = BufferUtils.newFloatBuffer(8 * 6 * 3000); private int n; int bound; private final HashMap<String, int[]> icon = new HashMap<String, int[]>();
    static final class Face { int size; float asc; final float[][] g = new float[256][]; } final Face small = new Face(), big = new Face();
    float[] white = {1, 1, 1, 1};
    Ui() {
        GLX.Prog p; GLX.g = g; String v = "layout(location=0) in vec4 aP; layout(location=1) in vec4 aC; uniform vec4 uS; out vec2 vT; out vec4 vC; void main(){vT=aP.zw;vC=aC;gl_Position=vec4(aP.x*uS.x-1.,1.-(aP.y+uS.z)*uS.y,0.,1.);}", f = "in vec2 vT; in vec4 vC; uniform sampler2D uT; layout(location=0) out vec4 oC; void main(){oC=texture(uT,vT)*vC;}";
        prog = g.glCreateProgram(); int a = sh(GL20.GL_VERTEX_SHADER, v), b = sh(GL20.GL_FRAGMENT_SHADER, f); g.glAttachShader(prog, a); g.glAttachShader(prog, b); g.glLinkProgram(prog); lM = g.glGetUniformLocation(prog, "uS");
        tex = GLX.image("tex/ui.png", GL20.GL_LINEAR_MIPMAP_LINEAR, GL20.GL_CLAMP_TO_EDGE); vao = GLX.gen(3); g.glBindVertexArray(vao); vbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, vbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, buf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); for (int i = 0; i < 2; i++) { g.glEnableVertexAttribArray(i); g.glVertexAttribPointer(i, 4, GL20.GL_FLOAT, false, 32, i * 16); } g.glBindVertexArray(0);
        Face c = null; for (String l : Gdx.files.internal("tex/ui.txt").readString().split("\n")) { String[] s = l.trim().split(" "); if (s[0].equals("font")) { c = Integer.parseInt(s[1]) < 40 ? small : big; c.size = Integer.parseInt(s[1]); c.asc = Float.parseFloat(s[2]); } else if (s[0].equals("c")) { int ch = Integer.parseInt(s[1]); if (ch == 0x2013) ch = 1; if (ch < 256) { float[] q = new float[7]; for (int i = 0; i < 7; i++) q[i] = Float.parseFloat(s[i + 2]); c.g[ch] = q; } } else if (s[0].equals("i")) icon.put(s[1], new int[]{Integer.parseInt(s[2]), Integer.parseInt(s[3]), Integer.parseInt(s[4]), Integer.parseInt(s[5])}); }
    }
    private int sh(int t, String s) { int k = g.glCreateShader(t); g.glShaderSource(k, "#version 300 es\nprecision highp float;\n" + s); g.glCompileShader(k); GLX.I1.clear(); g.glGetShaderiv(k, GL20.GL_COMPILE_STATUS, GLX.I1); if (GLX.I1.get(0) == 0) throw new RuntimeException("ui " + g.glGetShaderInfoLog(k)); return k; }
    /** sizes follow the window, whatever it was a frame ago */
    void fit() { float w = Math.max(1, Gdx.graphics.getWidth()), h = Math.max(1, Gdx.graphics.getHeight()); W = Math.max(WIDE, H * w / h); top = (W * h / w - H) / 2; px = w / W; }
    float x(int sx) { return sx / px; } float y(int sy) { return sy / px - top; }
    /** a tint over the whole picture, also beside a page that is narrower */
    void cover(float[] c, float a) { rect(0, -top, W, H + 2 * top, c, a); }
    void begin() { fit(); n = 0; plates = 0; buf.clear(); bound = tex; g.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0); g.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight()); g.glDisable(GL20.GL_DEPTH_TEST); g.glDisable(GL20.GL_CULL_FACE); g.glEnable(GL20.GL_BLEND); g.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); g.glUseProgram(prog); g.glUniform4f(lM, 2 / W, 2 / (H + 2 * top), top, 0); }
    void flush() { if (n == 0) return; buf.flip(); g.glUseProgram(prog); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(GL20.GL_TEXTURE_2D, bound); g.glBindVertexArray(vao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, vbo); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, buf.remaining() * 4, buf); g.glDrawArrays(GL20.GL_TRIANGLES, 0, n); g.glBindVertexArray(0); buf.clear(); n = 0; }
    /** the picture that holds the letters, for writing on signs */
    int letters() { return tex; }
    void end() { flush(); g.glDisable(GL20.GL_BLEND); }
    void use(int t) { if (t != bound) { flush(); bound = t; } }
    private void v(float x, float y, float u, float w, float[] c, float a) { buf.put(x).put(y).put(u).put(w).put(c[0]).put(c[1]).put(c[2]).put(c.length > 3 ? c[3] * a : a); n++; }
    void quad(float x, float y, float w, float h, float u0, float v0, float u1, float v1, float[] c, float a) { if (n > 17900) flush(); v(x, y, u0, v0, c, a); v(x + w, y, u1, v0, c, a); v(x + w, y + h, u1, v1, c, a); v(x, y, u0, v0, c, a); v(x + w, y + h, u1, v1, c, a); v(x, y + h, u0, v1, c, a); }
    void tri(float x0, float y0, float u0, float v0, float x1, float y1, float u1, float v1, float x2, float y2, float u2, float v2, float[] c, float a) { if (n > 17900) flush(); v(x0, y0, u0, v0, c, a); v(x1, y1, u1, v1, c, a); v(x2, y2, u2, v2, c, a); }
    void icon(String s, float x, float y, float w, float h, float[] c, float a) { use(tex); int[] r = icon.get(s); quad(x, y, w, h, r[0] / 1024f, r[1] / 1024f, (r[0] + r[2]) / 1024f, (r[1] + r[3]) / 1024f, c, a); }
    void spun(String s, float cx, float cy, float w, float h, float ang, float[] c, float a) { use(tex); if (n > 17900) flush(); int[] r = icon.get(s); float co = (float) Math.cos(ang), si = (float) Math.sin(ang); for (int k = 0; k < 6; k++) { int q = k < 3 ? k : k == 3 ? 0 : k - 2; boolean e = q == 1 || q == 2, d = q > 1; float px = e ? w / 2 : -w / 2, py = d ? h / 2 : -h / 2; v(cx + px * co - py * si, cy + px * si + py * co, (e ? r[0] + r[2] : r[0]) / 1024f, (d ? r[1] + r[3] : r[1]) / 1024f, c, a); } }
    void rect(float x, float y, float w, float h, float[] c, float a) { icon("white", x, y, w, h, c, a); }
    /** the panels drawn so far in this picture, so that a highlight can fit them */
    final float[] plate = new float[160 * 4]; int plates;
    /** rounded panel from quarter discs and strips */
    void panel(float x, float y, float w, float h, float r, float[] c, float a) {
        if (plates < 160) { int k = plates++ * 4; plate[k] = x; plate[k + 1] = y; plate[k + 2] = w; plate[k + 3] = h; }
        use(tex); r = Math.min(r, Math.min(w, h) / 2); int[] d = icon.get("dot"); float u = d[0] / 1024f, vv = d[1] / 1024f, s = d[2] / 2048f; quad(x, y, r, r, u, vv, u + s, vv + s, c, a); quad(x + w - r, y, r, r, u + s, vv, u + 2 * s, vv + s, c, a); quad(x, y + h - r, r, r, u, vv + s, u + s, vv + 2 * s, c, a); quad(x + w - r, y + h - r, r, r, u + s, vv + s, u + 2 * s, vv + 2 * s, c, a);
        rect(x + r, y, w - 2 * r, h, c, a); rect(x, y + r, r, h - 2 * r, c, a); rect(x + w - r, y + r, r, h - 2 * r, c, a);
    }
    /** the big letters also serve small text on screens with many pixels, so it stays sharp there */
    private Face face(float size) { return size > 34 || size * px > 38 ? big : small; }
    float width(String s, float size) { Face f = face(size); float k = size / f.size, w = 0; for (int i = 0; i < s.length(); i++) { float[] c = f.g[s.charAt(i) & 255]; if (c != null) w += c[6] * k; } return w; }
    /** align -1 left, 0 middle, 1 right; y is the top of the line */
    void text(String s, float x, float y, float size, int align, float[] c, float a) {
        use(tex); Face f = face(size); float k = size / f.size; if (align >= 0) x -= width(s, size) * (align == 0 ? .5f : 1); if (texts != null && a > .05f) texts.add(new Object[]{s, x, y, width(s, size), size}); for (int i = 0; i < s.length(); i++) { float[] q = f.g[s.charAt(i) & 255]; if (q == null) continue; quad(x + q[4] * k, y + q[5] * k, q[2] * k, q[3] * k, q[0] / 1024f, q[1] / 1024f, (q[0] + q[2]) / 1024f, (q[1] + q[3]) / 1024f, c, a); x += q[6] * k; }
    }
    /** a plain triangle */
    void flat(float x0, float y0, float x1, float y1, float x2, float y2, float[] c, float a) { use(tex); int[] r = icon.get("white"); float u = (r[0] + 2) / 1024f, t = (r[1] + 2) / 1024f; tri(x0, y0, u, t, x1, y1, u, t, x2, y2, u, t, c, a); }
    void line(float x0, float y0, float x1, float y1, float w, float[] c, float a) { use(tex); if (n > 17900) flush(); int[] r = icon.get("white"); float u = (r[0] + 2) / 1024f, t = (r[1] + 2) / 1024f, dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy) + 1e-4f, nx = -dy / l * w / 2, ny = dx / l * w / 2; v(x0 + nx, y0 + ny, u, t, c, a); v(x1 + nx, y1 + ny, u, t, c, a); v(x1 - nx, y1 - ny, u, t, c, a); v(x0 + nx, y0 + ny, u, t, c, a); v(x1 - nx, y1 - ny, u, t, c, a); v(x0 - nx, y0 - ny, u, t, c, a); }
}

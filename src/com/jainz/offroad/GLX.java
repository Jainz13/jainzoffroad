package com.jainz.offroad;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.BufferUtils;
import java.nio.*;
import java.util.HashMap;

/** Thin helpers over OpenGL ES 3. */
final class GLX {
    static GL30 g;
    static final IntBuffer I1 = BufferUtils.newIntBuffer(16);
    static final FloatBuffer F16 = BufferUtils.newFloatBuffer(256);

    static int gen(int kind) { I1.clear(); switch (kind) { case 0: return g.glGenTexture(); case 1: return g.glGenBuffer(); case 2: return g.glGenFramebuffer(); case 3: g.glGenVertexArrays(1, I1); return I1.get(0); default: return g.glGenRenderbuffer(); } }

    static String read(String f) { return Gdx.files.internal("sh/" + f).readString("UTF-8"); }

    static final class Prog {
        final int id; final String name; private final HashMap<String, Integer> u = new HashMap<String, Integer>();
        Prog(String name, String vert, String frag, boolean common, String... defs) {
            this.name = name; StringBuilder d = new StringBuilder("#version 300 es\n"); for (String s : defs) if (!s.startsWith("+")) d.append("#define ").append(s).append(" 1\n");
            String extra = ""; for (String s : defs) if (s.startsWith("+")) extra += read(s.substring(1));
            int v = sh(GL20.GL_VERTEX_SHADER, d + "precision highp float;precision highp int;precision highp sampler2D;\n" + read(vert)), f = sh(GL20.GL_FRAGMENT_SHADER, d + "precision highp float;precision highp int;precision highp sampler2D;\n" + (common ? read("common.glsl") : "") + extra + read(frag));
            id = g.glCreateProgram(); g.glAttachShader(id, v); g.glAttachShader(id, f); g.glLinkProgram(id); vs = v; fs = f;
        }
        private final int vs, fs; private boolean done;
        /** Asked only once all programs are on their way: phones build them side by side, and a question would make them wait for each. */
        Prog check() {
            if (done) return this; done = true; ok(vs); ok(fs); I1.clear(); g.glGetProgramiv(id, GL20.GL_LINK_STATUS, I1); if (I1.get(0) == 0) throw new RuntimeException("Link " + name + ": " + g.glGetProgramInfoLog(id)); g.glDeleteShader(vs); g.glDeleteShader(fs);
            // Textures of different kinds may never share a slot, even ones a program declares and does not read: phones refuse to draw then.
            g.glUseProgram(id); for (int i = 0; i < SLOT.length; i++) i(SLOT[i], SLOTN[i]); return this;
        }
        private void ok(int s) { I1.clear(); g.glGetShaderiv(s, GL20.GL_COMPILE_STATUS, I1); if (I1.get(0) == 0) throw new RuntimeException("Shader " + name + ": " + g.glGetShaderInfoLog(s)); }
        private static final String[] SLOT = {"uSky", "uShadow0", "uShadow1", "uNoise", "uWin", "uFar", "uGA", "uGN", "uBr", "uImp", "uDepth", "uHgt", "uHgtF", "uFine", "uWL", "uLug", "uRefl", "uBd"}; private static final int[] SLOTN = {0, 1, 2, 3, 4, 13, 10, 11, 5, 5, 5, 5, 7, 6, 8, 9, 12, 14};
    static int dumpN;
        private int sh(int type, String src) { String dump = System.getProperty("offroad.dump"); if (dump != null) Gdx.files.absolute(dump + "/" + (dumpN++) + (type == GL20.GL_VERTEX_SHADER ? ".vert" : ".frag")).writeString(src, false); int s = g.glCreateShader(type); g.glShaderSource(s, src); g.glCompileShader(s); return s; }
        int loc(String n) { Integer i = u.get(n); if (i == null) { i = g.glGetUniformLocation(id, n); u.put(n, i); } return i; }
        void use() { g.glUseProgram(id); }
        void i(String n, int v) { int l = loc(n); if (l >= 0) g.glUniform1i(l, v); }
        void f(String n, float a) { int l = loc(n); if (l >= 0) g.glUniform1f(l, a); }
        void f(String n, float a, float b) { int l = loc(n); if (l >= 0) g.glUniform2f(l, a, b); }
        void f(String n, float a, float b, float c) { int l = loc(n); if (l >= 0) g.glUniform3f(l, a, b, c); }
        void f(String n, float a, float b, float c, float d) { int l = loc(n); if (l >= 0) g.glUniform4f(l, a, b, c, d); }
        private final HashMap<String, int[]> rows = new HashMap<String, int[]>();
        /** a row of values, one at a time: a phone may drop the ones a shader never reads, and then refuses the whole row */
        void v(String n, float[] a, int per) { int[] l = rows.get(n); if (l == null) { l = new int[a.length / per]; for (int i = 0; i < l.length; i++) l[i] = g.glGetUniformLocation(id, n + "[" + i + "]"); rows.put(n, l); } for (int i = 0; i < l.length; i++) { if (l[i] < 0) continue; int k = i * per; if (per == 3) g.glUniform3f(l[i], a[k], a[k + 1], a[k + 2]); else g.glUniform4f(l[i], a[k], a[k + 1], a[k + 2], a[k + 3]); } }
        void m(String n, float[] a) { int l = loc(n); if (l < 0) return; F16.clear(); F16.put(a).flip(); g.glUniformMatrix4fv(l, 1, false, F16); }
        void tex(String n, int unit, int target, int t) { int l = loc(n); if (l < 0) return; g.glActiveTexture(GL20.GL_TEXTURE0 + unit); g.glBindTexture(target, t); g.glUniform1i(l, unit); }
        void tex(String n, int unit, int t) { tex(n, unit, GL20.GL_TEXTURE_2D, t); }
    }

    static int tex2(int ifmt, int w, int h, int fmt, int type, Buffer px, int min, int mag, int wrap) {
        int t = gen(0); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(GL20.GL_TEXTURE_2D, t); g.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1); g.glTexImage2D(GL20.GL_TEXTURE_2D, 0, ifmt, w, h, 0, fmt, type, px);
        g.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, min); g.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, mag); g.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, wrap); g.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, wrap);
        if (min >= 0x2700 && px != null) g.glGenerateMipmap(GL20.GL_TEXTURE_2D);
        return t;
    }
    static Pixmap pix(String f) { Pixmap p = new Pixmap(Gdx.files.internal(f)); if (p.getFormat() != Pixmap.Format.RGBA8888) { Pixmap q = new Pixmap(p.getWidth(), p.getHeight(), Pixmap.Format.RGBA8888); q.setBlending(Pixmap.Blending.None); q.drawPixmap(p, 0, 0); p.dispose(); p = q; } return p; }
    static int image(String f, int min, int wrap) { return image(pix(f), min, wrap); }
    static int image(Pixmap p, int min, int wrap) { ByteBuffer b = p.getPixels(); b.position(0); int t = tex2(GL30.GL_RGBA8, p.getWidth(), p.getHeight(), GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, b, min, GL20.GL_LINEAR, wrap); p.dispose(); return t; }

    /** forget old errors; a phone that lost its graphics repeats one for ever */
    static void calm() { for (int i = 0; i < 20 && g.glGetError() != 0; i++) { } }
    /** tell the phone that these parts of the picture being drawn into are not needed any more, or not yet */
    static void drop(int a, int b) { int k = a == 0x1800 ? 1 : 0; if (dropN[k] < 0) return; I1.clear(); I1.put(a); if (b != 0) I1.put(b); I1.flip(); if (dropN[k] < 12) { calm(); } g.glInvalidateFramebuffer(GL20.GL_FRAMEBUFFER, b != 0 ? 2 : 1, I1); if (dropN[k] < 12) { dropN[k]++; if (g.glGetError() != 0) dropN[k] = -1; } /* only a hint: a driver that refuses it is not asked again */ }
    private static final int[] dropN = new int[2];

    /** a picture that can be drawn into */
    static final class Target {
        int fbo, color, depth, w, h; 
        Target(int w, int h, int cfmt, int fmt, int type, boolean linear, int dfmt, boolean mips) {
            this.w = Math.max(1, w); this.h = Math.max(1, h); fbo = gen(2); g.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
            if (cfmt != 0) { color = tex2(cfmt, this.w, this.h, fmt, type, null, mips ? GL20.GL_LINEAR_MIPMAP_LINEAR : linear ? GL20.GL_LINEAR : GL20.GL_NEAREST, linear ? GL20.GL_LINEAR : GL20.GL_NEAREST, GL20.GL_CLAMP_TO_EDGE); if (mips) g.glGenerateMipmap(GL20.GL_TEXTURE_2D); g.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_2D, color, 0); }
            if (dfmt != 0) {
                boolean sh = cfmt == 0; depth = tex2(dfmt, this.w, this.h, GL20.GL_DEPTH_COMPONENT, dfmt == GL20.GL_DEPTH_COMPONENT16 ? GL20.GL_UNSIGNED_SHORT : GL20.GL_UNSIGNED_INT, null, sh ? GL20.GL_LINEAR : GL20.GL_NEAREST, sh ? GL20.GL_LINEAR : GL20.GL_NEAREST, GL20.GL_CLAMP_TO_EDGE);
                if (sh) { g.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE); g.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_COMPARE_FUNC, GL20.GL_LEQUAL); }
                g.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_TEXTURE_2D, depth, 0);
            }
            if (cfmt == 0) { I1.clear(); I1.put(GL20.GL_NONE).flip(); g.glDrawBuffers(1, I1); g.glReadBuffer(GL20.GL_NONE); }
            ok = g.glCheckFramebufferStatus(GL20.GL_FRAMEBUFFER) == GL20.GL_FRAMEBUFFER_COMPLETE;
        }
        final boolean ok;
        void bind() { g.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo); g.glViewport(0, 0, w, h); }
        /** as bind, for a pass that paints every pixel: what was there need not be fetched back */
        void fresh() { bind(); drop(GL20.GL_COLOR_ATTACHMENT0, 0); }
        void free() { g.glDeleteFramebuffer(fbo); if (color != 0) g.glDeleteTexture(color); if (depth != 0) g.glDeleteTexture(depth); }
    }

    /** geometry in graphics memory */
    static final class Geo { int vao, vbo, ibo, count; int inst; }
    static void drop(Geo m) { int[] b = {m.vbo, m.ibo}; for (int i : b) if (i != 0) g.glDeleteBuffer(i); IntBuffer v = bytes(4).asIntBuffer(); v.put(m.vao).flip(); g.glDeleteVertexArrays(1, v); }
    static Geo geo(ByteBuffer v, IntBuffer ix, int count, int stride, int[][] attr) {
        Geo m = new Geo(); m.vao = gen(3); g.glBindVertexArray(m.vao); m.vbo = gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, m.vbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, v.remaining(), v, GL20.GL_STATIC_DRAW);
        m.ibo = gen(1); g.glBindBuffer(GL20.GL_ELEMENT_ARRAY_BUFFER, m.ibo); g.glBufferData(GL20.GL_ELEMENT_ARRAY_BUFFER, ix.remaining() * 4, ix, GL20.GL_STATIC_DRAW); m.count = count;
        for (int[] a : attr) { g.glEnableVertexAttribArray(a[0]); g.glVertexAttribPointer(a[0], a[1], a[2], a[2] == GL20.GL_UNSIGNED_BYTE, stride, a[3]); }
        g.glBindVertexArray(0); return m;
    }
    static ByteBuffer bytes(int n) { return ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder()); }
}

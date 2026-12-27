package com.jainz.offroad;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.BufferUtils;
import com.jainz.offroad.GLX.*;
import java.nio.*;
import java.util.*;

/** Draws the world: shadows, lake mirror, scene, light in the air, blur, bloom, grading. */
final class Renderer implements World.Listener {
    static final int TEX = GL20.GL_TEXTURE_2D, ARR = GL30.GL_TEXTURE_2D_ARRAY, CUBE = GL20.GL_TEXTURE_CUBE_MAP;
    final GL30 g; final World w; Quality q; Env env; boolean hdr = true, small;
    // what to draw this frame, filled in by the game
    final float[] cam = new float[3], camDir = {0, 0, 1}, camUp = {0, 1, 0}; float fov = 60, time, dt = 1 / 60f, speed; boolean lampsOn = true, barOn, braking, reverse, noMotion; float snowHere, rain, wet, mist, flash; private float mistY = 20;
    Vehicle veh; float[] paint = {.5f, .1f, .04f}; float[] body = M4.id(); Particles parts; boolean hideBody; final ArrayList<float[]> flags = new ArrayList<float[]>();

    Prog pGrass, pRoad, pDepR, pSign, pTer, pSky, pCube, pModel, pInst, pRock, pTree, pBill, pBake, pDep, pDepI, pDepT, pWater, pPart, pFlake, pRope, pVol, pAO, pDown, pUp, pMot, pFin, pFxaa;
    HashMap<String, Geo> models; int tHgt, tHgtF, tWin, tFar, tWL, tFine, tLug, tGA, tGN, tNoise, tBr, tCube, emptyVao; Target tImp;
    Target scene, fin, vol, ao, refl, sh0, sh1; Target[] bl; int W, H, outW, outH; float dynScale = 1; Pace pace;
    /** the soft dark where things meet, High only; the player can switch it off */ public boolean contact = true;
    float[] vp = M4.id(), ivp = M4.id(), pvp, sm0 = M4.id(), sm1 = M4.id(), svp0, svp1; float[] sh = new float[27]; float[] pl;
    float s1x = 1e9f, s1z; int s1age; int frame; int draws, tris;

    // ---- terrain grid
    int gridM; int terVao, terVbo, terIbo; int[] blkOff, blkCnt; int[][] blkBox;
    // ---- scattered things
    static final int KINDS = 26, OLD = 9; int treeVbo, treeBillVao, nearVbo, farVbo; FloatBuffer nearBuf, farBuf, rockBuf; Geo[] tree = new Geo[KINDS + 2]; int[] treeLow = new int[KINDS + 2]; /* the last two: undergrowth, pebbles */
    int rockVbo; static final int ROCKS = 8; int[] rockN = new int[ROCKS * 2], rockAt = new int[ROCKS * 2]; boolean halfTex; int partVao, partVbo; FloatBuffer partBuf; int ropeVao, ropeVbo; FloatBuffer ropeBuf; int quadVbo, flakeVao;
    static final float[][] BOX = {{3.3f, -.3f, 13f}, {2.8f, -.3f, 15f}, {3.2f, -.3f, 11.6f}, {1.3f, -.3f, 5.7f}, {1.9f, -.3f, 4.5f}, {3.3f, -.3f, 12.6f}, {3.4f, -.3f, 11.8f}, {1.15f, -.1f, 1.5f}, {3.6f, -.3f, 8.4f}};

    private static final float[] BOXU = new float[KINDS * 4]; static { for (int i = 0; i < OLD; i++) System.arraycopy(BOX[i], 0, BOXU, i * 4, 3); }

    Renderer(World w) { this.w = w; g = Gdx.gl30; GLX.g = g; }

    // =================================================================== set-up, in steps so a loading bar can move
    int steps() { return 9; } boolean safe; Platform log;
    /** an effect the game can do without: if the phone refuses it, it is left out */
    private Prog opt(String n, String v, String f, boolean c, String... d) { return safe && (n.equals("vol") || n.equals("ao") || n.equals("motion")) ? null : new Prog(n, v, f, c, d); }
    private Prog may(Prog p) { if (p == null) return null; try { if (("," + System.getProperty("offroad.fail", "") + ",").contains("," + p.name + ",")) throw new RuntimeException("test"); return p.check(); } catch (RuntimeException e) { GLX.calm(); if (log != null) log.log("left out " + p.name + ": " + e.getMessage()); return null; } }
    private java.util.concurrent.ExecutorService prep; private final java.util.HashMap<String, java.util.concurrent.Future<?>> soon = new java.util.HashMap<String, java.util.concurrent.Future<?>>();
    /** work that needs no graphics starts at once on the other cores */
    private void prepare() {
        prep = java.util.concurrent.Executors.newFixedThreadPool(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 2))); final byte[][] road = new byte[1][];
        soon.put("wet", prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { return wetSquares(w); } })); soon.put("hgt", prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { return bytes(w.hc); } })); soon.put("wl", prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { return bytes(w.wc); } }));
        final java.util.concurrent.Future<byte[]> rd = prep.submit(new java.util.concurrent.Callable<byte[]>() { public byte[] call() { return roadMap(); } });
        for (int i = 0; i < 4; i++) { final int layer = i; soon.put("far" + i, prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() throws Exception { return farLayer(layer, rd.get()); } })); }
        soon.put("noise", prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { return GLX.pix("tex/noise.png"); } })); soon.put("branch", prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { return join(new String[]{"branch.jpg", "brancha.png"}, new int[]{0, 1, 2, 3}, false); } }));
        for (int i = 0; i < WALLS; i++) { final int k = i; soon.put("b" + i, prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { return join(new String[]{"b" + k + "c.jpg", "b" + k + "m.jpg"}, new int[]{0, 1, 2, 3}, halfTex); } })); }
        for (int i = 0; i < GROUNDS; i++) { final int k = i; soon.put("g" + i, prep.submit(new java.util.concurrent.Callable<Object>() { public Object call() { ByteBuffer[] o = new ByteBuffer[2]; Pixmap a = raw("g" + k + "a.jpg"), n = raw("g" + k + "n.jpg"), m = raw("g" + k + "m.jpg"); o[0] = join(new Pixmap[]{a, n}, new int[]{0, 1, 2, 5}, halfTex); o[1] = join(new Pixmap[]{n, m}, new int[]{0, 1, 3, 4}, halfTex); a.dispose(); n.dispose(); m.dispose(); return o; } })); } prep.shutdown();
    }
    static final int GROUNDS = 12;
    private static Pixmap raw(String f) { return new Pixmap(Gdx.files.internal("tex/" + f)); }
    private static ByteBuffer join(String[] f, int[] from, boolean half) { Pixmap[] p = new Pixmap[f.length]; for (int i = 0; i < f.length; i++) p[i] = raw(f[i]); ByteBuffer b = join(p, from, half); for (Pixmap q : p) q.dispose(); return b; }
    /** puts the channels of a few pictures side by side into one with four; half makes it half as wide and high */
    private static ByteBuffer join(Pixmap[] p, int[] from, boolean half) {
        int w = p[0].getWidth(), h = p[0].getHeight(), st = half ? 2 : 1; int[] per = new int[p.length]; byte[][] row = new byte[p.length][]; ByteBuffer[] src = new ByteBuffer[p.length]; for (int i = 0; i < p.length; i++) { src[i] = p[i].getPixels(); per[i] = src[i].capacity() / (w * h); row[i] = new byte[w * per[i]]; }
        int[] pic = new int[4], ch = new int[4]; for (int c = 0; c < 4; c++) { int k = from[c], i = 0; while (i < p.length - 1 && k >= per[i]) k -= per[i++]; pic[c] = i; ch[c] = k; } ByteBuffer out = GLX.bytes(w / st * (h / st) * 4); byte[] o = new byte[w / st * 4]; int[] sum = new int[o.length];
        for (int y = 0; y < h; y++) { for (int i = 0; i < p.length; i++) { src[i].position(y * row[i].length); src[i].get(row[i]); }
            if (!half) { for (int c = 0; c < 4; c++) { byte[] a = row[pic[c]]; int q = per[pic[c]]; for (int x = 0, k = ch[c], t = c; x < w; x++, k += q, t += 4) o[t] = a[k]; } out.put(o); }
            else { for (int c = 0; c < 4; c++) { byte[] a = row[pic[c]]; int q = per[pic[c]]; for (int x = 0, k = ch[c], t = c; x + 1 < w; x += 2, k += 2 * q, t += 4) sum[t] += (a[k] & 255) + (a[k + q] & 255); } if ((y & 1) == 1) { for (int t = 0; t < o.length; t++) { o[t] = (byte) (sum[t] >> 2); sum[t] = 0; } out.put(o); } } }
        for (int i = 0; i < p.length; i++) src[i].position(0); out.flip(); return out;
    }
    private Object got(String n) { try { return soon.remove(n).get(); } catch (InterruptedException e) { throw new RuntimeException(e); } catch (java.util.concurrent.ExecutionException e) { throw new RuntimeException(n, e.getCause()); } }
    private static ByteBuffer bytes(short[] a) { byte[] t = new byte[a.length * 2]; for (int i = 0; i < a.length; i++) { t[i * 2] = (byte) a[i]; t[i * 2 + 1] = (byte) (a[i] >> 8); } ByteBuffer b = GLX.bytes(t.length); b.put(t).flip(); return b; }
    void setup(int step) throws java.io.IOException {
        switch (step) {
            case 0: {
                prepare();
                GLX.calm();
                hdr = true;
                Target t = new Target(8, 8, GL30.GL_RGBA16F, GL20.GL_RGBA, GL30.GL_HALF_FLOAT, true, GL30.GL_DEPTH_COMPONENT24, false); hdr = t.ok && !safe; t.free(); if (hdr) { t = new Target(8, 8, GL30.GL_R11F_G11F_B10F, GL20.GL_RGB, GL30.GL_UNSIGNED_INT_10F_11F_11F_REV, true, 0, true); small = t.ok && g.glGetError() == 0; t.free(); } GLX.calm();
                pSky = new Prog("sky", "full.vert", "skydraw.frag", true, "+sky.glsl"); pCube = new Prog("cube", "skycube.vert", "skycube.frag", true, "+sky.glsl"); pTer = new Prog("terrain", "terrain.vert", "terrain.frag", true);
                pModel = new Prog("model", "model.vert", "model.frag", true, "SELF"); pInst = new Prog("props", "model.vert", "model.frag", true); pRoad = new Prog("road", "model.vert", "model.frag", true, "INST", "ROAD"); pDepR = new Prog("depthR", "model.vert", "depth.frag", false, "INST", "ROAD"); pSign = opt("sign", "sign.vert", "sign.frag", true); pRock = new Prog("rock", "model.vert", "model.frag", true, "INST", "ROCK"); break; }
            case 1: pGrass = new Prog("grass", "grass.vert", "tree.frag", true, "GRASS"); pTree = new Prog("tree", "tree.vert", "tree.frag", true); pBake = new Prog("bake", "tree.vert", "tree.frag", true, "BAKE"); pBill = new Prog("bill", "bill.vert", "bill.frag", true); pDep = new Prog("depth", "model.vert", "depth.frag", false); pDepI = new Prog("depthI", "model.vert", "depth.frag", false, "INST"); pDepT = new Prog("depthT", "tree.vert", "depth.frag", false, "TREE");
                pWater = opt("water", "terrain.vert", "water.frag", true, "WATER"); pPart = opt("part", "part.vert", "part.frag", true); pFlake = opt("flakes", "flakes.vert", "flakes.frag", true); pRope = opt("rope", "rope.vert", "rope.frag", true); break;
            case 2: pVol = opt("vol", "full.vert", "vol.frag", true); pAO = opt("ao", "full.vert", "ssao.frag", false); pDown = new Prog("down", "full.vert", "down.frag", false); pUp = new Prog("up", "full.vert", "up.frag", false); pMot = opt("motion", "full.vert", "final.frag", false, "MOTION"); pFin = new Prog("final", "full.vert", "final.frag", false); pFxaa = new Prog("fxaa", "full.vert", "fxaa.frag", false); emptyVao = GLX.gen(3); break;
            case 3: maps(); break;
            case 4: tNoise = GLX.image((Pixmap) got("noise"), GL20.GL_LINEAR_MIPMAP_LINEAR, GL20.GL_REPEAT); tBr = GLX.tex2(GL30.GL_RGBA8, 3072, 2048, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, (ByteBuffer) got("branch"), GL20.GL_LINEAR_MIPMAP_LINEAR, GL20.GL_LINEAR, GL20.GL_CLAMP_TO_EDGE); grounds(); walls(); break;
            case 5: models = Models.load(Gdx.files.internal("models.bin").read(), false); tree = loadTrees(); break;
            case 6: for (Prog p : new Prog[]{pSky, pCube, pTer, pModel, pInst, pRoad, pDepR, pRock, pTree, pGrass, pBake, pBill, pDep, pDepI, pDepT, pDown, pUp, pFin, pFxaa}) p.check(); pSign = may(pSign); pWater = may(pWater); pPart = may(pPart); pFlake = may(pFlake); pRope = may(pRope); pVol = may(pVol); pAO = may(pAO); pMot = may(pMot); scatter(); check("plants"); impostors(); check("tree pictures"); break;
            case 7: tFine = GLX.tex2(GL30.GL_RG16F, FS, FS, GL30.GL_RG, GL20.GL_FLOAT, null, GL20.GL_LINEAR, GL20.GL_LINEAR, GL20.GL_REPEAT); tLug = GLX.tex2(GL30.GL_R8, LS, LS, GL30.GL_RED, GL20.GL_UNSIGNED_BYTE, null, GL20.GL_LINEAR, GL20.GL_LINEAR, GL20.GL_REPEAT); w.listener = this; break;
            case 8: pace = new Pace(g); if (log != null) log.log("graphics timer " + (pace.measures() ? "yes" : "no")); break;
        }
        check("set-up step " + step);
    }

    /** one refused call costs a detail, not the game, so it is only written down */
    private void check(String at) { int e = g.glGetError(); if (e == GL20.GL_OUT_OF_MEMORY) throw new RuntimeException("Out of graphics memory at " + at); if (e != 0 && log != null) log.log("GL ERROR 0x" + Integer.toHexString(e) + " at " + at); GLX.calm(); }
    static final int WN = World.WN, BL = World.BL;
    /** whole-island pictures, and empty ones for the land around the player */
    private void maps() {
        wetSq = (boolean[]) got("wet");
        int N = World.NC, P = World.NP; ByteBuffer b = (ByteBuffer) got("hgt"); tHgtF = GLX.tex2(GL30.GL_RG8, N, N, GL30.GL_RG, GL20.GL_UNSIGNED_BYTE, b, GL20.GL_NEAREST, GL20.GL_NEAREST, GL20.GL_CLAMP_TO_EDGE);
        b = (ByteBuffer) got("wl"); tWL = GLX.tex2(GL30.GL_RG8, P, P, GL30.GL_RG, GL20.GL_UNSIGNED_BYTE, b, GL20.GL_NEAREST, GL20.GL_NEAREST, GL20.GL_CLAMP_TO_EDGE);
        tHgt = GLX.tex2(GL30.GL_RG8, WN, WN, GL30.GL_RG, GL20.GL_UNSIGNED_BYTE, null, GL20.GL_NEAREST, GL20.GL_NEAREST, GL20.GL_REPEAT);
        tWin = arr(WN, 4); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_S, GL20.GL_REPEAT); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_T, GL20.GL_REPEAT);
        tFar = arr(N, 4); for (int layer = 0; layer < 4; layer++) { ByteBuffer c = (ByteBuffer) got("far" + layer); for (int z = 0; z < N; z += 256) { c.limit((z + 256) * N * 4).position(z * N * 4); g.glTexSubImage3D(ARR, 0, 0, z, layer, N, 256, 1, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, c); } }
        g.glGenerateMipmap(ARR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR_MIPMAP_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE); hMin = w.hMin; hRange = w.hRange;
    }
    private byte[] roadMap() {
        int N = World.NC;
        // roads as seen from far away
        byte[] road = new byte[N * N * 2]; for (int i = 0; i < w.roads.length; i++) { float[] p = w.roads[i]; int kd = w.roadKind[i]; for (int k = 0; k + 5 < p.length; k += 3) for (int t = 0; t < 4; t++) { float x = (p[k] + (p[k + 3] - p[k]) * t / 4f) / World.C, z = (p[k + 1] + (p[k + 4] - p[k + 1]) * t / 4f) / World.C; int ix = (int) x, iz = (int) z; for (int dz = 0; dz < 2; dz++) for (int dx = 0; dx < 2; dx++) { float q = (dx == 0 ? 1 - (x - ix) : x - ix) * (dz == 0 ? 1 - (z - iz) : z - iz) * (kd == 3 ? 3.2f : kd == 4 ? .8f : kd == 2 ? 1.1f : 1.9f); int o = ((iz + dz) * N + ix + dx) * 2 + (World.paved(kd) ? 0 : 1); if (o < 0 || o >= road.length) continue; road[o] = (byte) Math.max(road[o] & 255, Math.min(255, (int) (q * 255))); } } }
        return road;
    }
    /** one layer of the whole-island picture */
    private ByteBuffer farLayer(int layer, byte[] road) {
        int N = World.NC; ByteBuffer out = GLX.bytes(N * N * 4); byte[] L = new byte[N * 4], A = new byte[N], B = new byte[N], C = new byte[N], D = new byte[N]; int[] t = new int[World.NP]; int[][] P = {{World.P_AO, World.P_SUN}, {World.P_SNOW, World.P_MUD, World.P_ROCK}, {World.P_ICE, World.P_WET, World.P_SAND, World.P_GRASS}, {World.P_DENS}};
            for (int z = 0; z < N; z++) { byte[][] to = {A, B, C, D}; for (int i = 0; i < P[layer].length; i++) row(P[layer][i], z, t, to[i]); for (int x = 0, o = 0; x < N; x++, o += 4) {
                int i = z * N + x, r = i * 2;
                if (layer == 0) { int x0 = Math.max(0, x - 1), x1 = Math.min(N - 1, x + 1), z0 = Math.max(0, z - 1), z1 = Math.min(N - 1, z + 1); float k = w.hRange / 65535f / (2 * World.C); L[o] = World.nrm(((w.hc[z * N + x0] & 0xffff) - (w.hc[z * N + x1] & 0xffff)) * k); L[o + 1] = World.nrm(((w.hc[z0 * N + x] & 0xffff) - (w.hc[z1 * N + x] & 0xffff)) * k); L[o + 2] = A[x]; L[o + 3] = B[x]; }
                else if (layer == 1) { int ta = road[r] & 255, gv = road[r + 1] & 255, on = Math.max(ta, gv); L[o] = mul(A[x], 255 - on * 7 / 10); L[o + 1] = mul(B[x], 255 - ta); L[o + 2] = mul(C[x], 255 - on); L[o + 3] = (byte) gv; }
                else if (layer == 2) { int on = Math.max(road[r] & 255, road[r + 1] & 255); L[o] = A[x]; L[o + 1] = B[x]; L[o + 2] = mul(C[x], 255 - (road[r] & 255)); L[o + 3] = mul(D[x], 255 - on); }
                else { L[o] = road[r]; L[o + 1] = (byte) 255; L[o + 2] = A[x]; L[o + 3] = (byte) 255; }
            } out.put(L); }
        out.flip(); return out;
    }
    private int arr(int n, int layers) { int t = GLX.gen(0); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(ARR, t); g.glTexImage3D(ARR, 0, GL30.GL_RGBA8, n, n, layers, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null); return t; }
    /** one row of an 8 m ground map at 4 m, smoothed */
    private byte[] row(int p, int z, int[] t, byte[] o) { int P = World.NP, iz = Math.max(0, z - 1) >> 1, jz = Math.min(P - 1, iz + 1), fz = (z & 1) == 1 ? 1 : 3; byte[] a = w.cp[p]; for (int i = 0, u = iz * P, v = jz * P; i < P; i++) t[i] = (a[u + i] & 255) * (4 - fz) + (a[v + i] & 255) * fz; for (int x = 0; x < o.length; x++) { int ix = Math.max(0, x - 1) >> 1, jx = Math.min(P - 1, ix + 1), fx = (x & 1) == 1 ? 1 : 3; o[x] = (byte) (t[ix] * (4 - fx) + t[jx] * fx >> 4); } return o; }
    private static byte mul(byte a, int k) { return (byte) ((a & 255) * Math.max(0, k) / 255); }
    private final ByteBuffer bUp = GLX.bytes(BL * BL * 4); private final ArrayList<World.Block> waitB = new ArrayList<World.Block>();
    /** a finished piece of land goes to the graphics memory */
    public void block(World.Block k) {
        int ox = k.bx * BL & WN - 1, oz = k.bz * BL & WN - 1; g.glActiveTexture(GL20.GL_TEXTURE0); g.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1); bUp.clear(); for (float v : k.low != null ? k.low : k.h) { int q = Math.max(0, Math.min(65535, Math.round((v - hMin) / hRange * 65535f))); bUp.put((byte) q).put((byte) (q >> 8)); } bUp.flip(); g.glBindTexture(TEX, tHgt); g.glTexSubImage2D(TEX, 0, ox, oz, BL, BL, GL30.GL_RG, GL20.GL_UNSIGNED_BYTE, bUp);
        g.glBindTexture(ARR, tWin); for (int l = 0; l < 4; l++) { bUp.clear(); byte[] G = k.g; for (int i = l * 4; i < G.length; i += 16) bUp.put(G, i, 4); bUp.flip(); g.glTexSubImage3D(ARR, 0, ox, oz, l, BL, BL, 1, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, bUp); }
        int x0 = k.bx * BL * 8, z0 = k.bz * BL * 8; for (int z = z0; z < z0 + BL * 8; z += 32) for (int x = x0; x < x0 + BL * 8; x += 32) changed(x, z); s1age = 1000;
    }
    private final FloatBuffer sUp = BufferUtils.newFloatBuffer(World.TCAP * 6);
    public void scatter(int slot) { int n = w.treeN[slot]; if (treeVbo == 0) return; sUp.clear(); float[] t = w.trees; int b = slot * World.TCAP * 6; for (int i = b; i < b + n * 6; i += 6) sUp.put(t[i]).put(t[i + 5]).put(t[i + 1]).put(t[i + 2]).put(t[i + 3]).put(t[i + 4]); while (sUp.hasRemaining()) sUp.put(0); /* empty places, so blocks can be drawn together */ sUp.flip(); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, treeVbo); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, slot * World.TCAP * 24, World.TCAP * 24, sUp); }
    float hMin, hRange;

    /** the pictures of walls, roofs and paving, material kinds 20 to 31: how light, slope, and joints */
    static final int WALLS = 12; int tBd;
    private void walls() {
        int n = halfTex ? 384 : 768; tBd = GLX.gen(0); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(ARR, tBd); g.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1); g.glTexImage3D(ARR, 0, GL30.GL_RGBA8, n, n, WALLS, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
        for (int i = 0; i < WALLS; i++) g.glTexSubImage3D(ARR, 0, 0, 0, i, n, n, 1, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, (ByteBuffer) got("b" + i));
        g.glGenerateMipmap(ARR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR_MIPMAP_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_S, GL20.GL_REPEAT); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_T, GL20.GL_REPEAT); if (Gdx.graphics.supportsExtension("GL_EXT_texture_filter_anisotropic")) g.glTexParameterf(ARR, GL20.GL_TEXTURE_MAX_ANISOTROPY_EXT, 4);
    }

    /** the pictures of the ground: colour and height, and slope, roughness and hollows */
    private void grounds() {
        int n = halfTex ? 512 : 1024; int[] t = {GLX.gen(0), GLX.gen(0)}; g.glActiveTexture(GL20.GL_TEXTURE0); g.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1); int L = 0; for (int v = n; v > 0; v /= 2) L++; for (int k = 0; k < 2; k++) { g.glBindTexture(ARR, t[k]); for (int l = 0; l < L; l++) g.glTexImage3D(ARR, l, GL30.GL_RGBA8, n >> l, n >> l, GROUNDS, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null); }
        for (int i = 0; i < GROUNDS; i++) { ByteBuffer[] b = (ByteBuffer[]) got("g" + i); for (int k = 0; k < 2; k++) { g.glBindTexture(ARR, t[k]); g.glTexSubImage3D(ARR, 0, 0, 0, i, n, n, 1, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, b[k]); } }
        for (int k = 0; k < 2; k++) { g.glBindTexture(ARR, t[k]); g.glGenerateMipmap(ARR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR_MIPMAP_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_S, GL20.GL_REPEAT); g.glTexParameteri(ARR, GL20.GL_TEXTURE_WRAP_T, GL20.GL_REPEAT); if (Gdx.graphics.supportsExtension("GL_EXT_texture_filter_anisotropic")) g.glTexParameterf(ARR, GL20.GL_TEXTURE_MAX_ANISOTROPY_EXT, 4); }
        tGA = t[0]; tGN = t[1];
    }

    private void vattr(int i, int n, int stride, int off, int div) { g.glEnableVertexAttribArray(i); g.glVertexAttribPointer(i, n, GL20.GL_FLOAT, false, stride, off); g.glVertexAttribDivisor(i, div); }
    private FloatBuffer fb(float[] a) { FloatBuffer f = BufferUtils.newFloatBuffer(a.length); f.put(a); f.flip(); return f; }

    private void scatter() {
        quadVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, quadVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, 32, fb(new float[]{-1, 0, 1, 0, -1, 1, 1, 1}), GL20.GL_STATIC_DRAW);
        treeVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, treeVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, World.TB * World.TB * World.TCAP * 24, null, GL20.GL_DYNAMIC_DRAW);
        treeBillVao = GLX.gen(3); g.glBindVertexArray(treeBillVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, quadVbo); vattr(0, 2, 8, 0, 0); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, treeVbo); vattr(4, 4, 24, 0, 1); vattr(5, 2, 24, 16, 1);
        // near trees and grass, refilled every frame
        nearBuf = BufferUtils.newFloatBuffer(6 * GMAX); nearVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, nearVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, nearBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); 
        farBuf = BufferUtils.newFloatBuffer(6 * GMAX); farVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, farVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, farBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); rockBuf = BufferUtils.newFloatBuffer(6 * RMAX); rockVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, rockVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, rockBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW);
        partBuf = BufferUtils.newFloatBuffer(Particles.MAX * 12); partVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, partVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, partBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW);
        partVao = GLX.gen(3); g.glBindVertexArray(partVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, quadVbo); vattr(0, 2, 8, 0, 0); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, partVbo); vattr(4, 4, 48, 0, 1); vattr(5, 4, 48, 16, 1); vattr(6, 4, 48, 32, 1);
        flakeVao = GLX.gen(3); g.glBindVertexArray(flakeVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, quadVbo); vattr(0, 2, 8, 0, 0);
        ropeBuf = BufferUtils.newFloatBuffer(3 * 6 * 25 * 3); ropeVbo = GLX.gen(1); ropeVao = GLX.gen(3); g.glBindVertexArray(ropeVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, ropeVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, ropeBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); vattr(0, 3, 12, 0, 0);
        g.glBindVertexArray(0);
    }
    /** the tree shapes, each followed by a simpler list of corners: a bent branch becomes a straight one */
    private Geo[] loadTrees() throws java.io.IOException {
        ByteBuffer b = ByteBuffer.wrap(Models.all(Gdx.files.internal("trees.bin").read())).order(ByteOrder.LITTLE_ENDIAN); b.getInt(); int n = b.getInt(), F = GL20.GL_FLOAT; Geo[] o = new Geo[KINDS + 2]; int[][] at = {{0, 3, F, 0}, {1, 3, F, 12}, {2, 2, F, 24}, {3, 4, GL20.GL_UNSIGNED_BYTE, 32}};
        for (int i = 0; i < n; i++) { byte[] nm = new byte[16]; b.get(nm); String s = new String(nm, "UTF-8").replace("\0", ""); int nv = b.getInt(), ni = b.getInt(); byte[] v = new byte[nv * 36]; b.get(v); ByteBuffer vb = GLX.bytes(v.length); vb.put(v).flip(); int[] x = new int[ni]; for (int k = 0; k < ni; k++) x[k] = b.getInt();
            IntBuffer ib = GLX.bytes(ni * 8).asIntBuffer(); ib.put(x); for (int k = 0; k < ni; ) { if (leaf(x, k) && leaf(x, k + 6) && x[k + 6] == x[k] + 2) { int a = x[k]; ib.put(a).put(a + 1).put(a + 5).put(a).put(a + 5).put(a + 4); k += 12; } else if (leaf(x, k)) { ib.put(x, k, 6); k += 6; } else { ib.put(x, k, 3); k += 3; } }
            int all = ib.position(); ib.flip(); int t = s.equals("tuft") ? KINDS : s.equals("pebble") ? KINDS + 1 : Integer.parseInt(s.substring(4)); if (t >= OLD && t < KINDS) { ByteBuffer e = ByteBuffer.wrap(v).order(ByteOrder.LITTLE_ENDIAN); float a = 0, c = 0; for (int k = 0; k < nv; k++) { a = Math.max(a, Math.abs(e.getFloat(k * 36))); c = Math.max(c, e.getFloat(k * 36 + 4)); } BOXU[t * 4] = a + .05f; BOXU[t * 4 + 1] = -.3f; BOXU[t * 4 + 2] = c + .05f; } o[t] = GLX.geo(vb, ib, ni, 36, at); treeLow[t] = all - ni; }
        return o;
    }
    private static boolean leaf(int[] x, int k) { return k + 6 <= x.length && x[k + 1] == x[k] + 1 && x[k + 2] == x[k] + 3 && x[k + 3] == x[k] && x[k + 4] == x[k] + 3 && x[k + 5] == x[k] + 2; }
    private void attr(Geo m, int vbo, int start) { g.glBindVertexArray(m.vao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, vbo); vattr(4, 4, 24, start * 24, 1); vattr(5, 2, 24, start * 24 + 16, 1); }

    /** photograph each tree once, for the ones far away */
    static final int IMPW = 13;
    private void impostors() {
        tImp = new Target(IMPW * 256, 1024, GL30.GL_RGBA8, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, true, GL30.GL_DEPTH_COMPONENT24, true); tImp.bind(); g.glDisable(GL20.GL_BLEND); g.glDisable(GL20.GL_CULL_FACE); g.glEnable(GL20.GL_DEPTH_TEST); g.glDepthMask(true); g.glClearColor(0, 0, 0, 0); g.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT); pBake.use(); pBake.tex("uBr", 5, tBr); pBake.f("uClip", 0, 0, 0, 0); pBake.f("uFade", 1e6f, 2e6f);
        for (int i = 0; i < KINDS; i++) { nearBuf.clear(); nearBuf.put(new float[]{0, 0, 0, 1, 0, i}).flip(); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, nearVbo); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, 24, nearBuf); Geo m = tree[i]; attr(m, nearVbo, 0); g.glViewport(i % IMPW * 256, i / IMPW * 512, 256, 512); pBake.m("uVP", M4.mul(M4.ortho(-BOXU[i * 4], BOXU[i * 4], BOXU[i * 4 + 1], BOXU[i * 4 + 2], -20, 20), M4.look(0, 0, 0, 0, -.287f, -.958f, 0, 1, 0))); /* a little from above, so flat branches show */ g.glDrawElementsInstanced(GL20.GL_TRIANGLES, m.count, GL20.GL_UNSIGNED_INT, 0, 1); }
        GLX.drop(GL20.GL_DEPTH_ATTACHMENT, 0); g.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(TEX, tImp.color); g.glGenerateMipmap(TEX); g.glBindVertexArray(0);
    }

    // =================================================================== settings
    void quality(Quality nq) {
        q = nq; if (sh0 != null) { sh0.free(); sh1.free(); shB.free(); } sh0 = shade(q.shadow); sh1 = shade(q.shadow); shB = shade(q.shadow); farNow = true;
        buildGrid(q.grid); W = 0; if (q.meadow <= 0) meadow = null; else if (meadow == null || meadow.full != q.lush || meadow.reach != q.meadow || meadow.dense != q.dense) meadow = new Meadow(w, q.lush, q.meadow, q.dense);
    }
    /** 16 bits of depth are plenty for shadows and halve what is moved */
    private static Target shade(int n) { return new Target(n, n, 0, 0, 0, true, GL20.GL_DEPTH_COMPONENT16, false); }
    void time(Env e) {
        if (env == null || env.sun[0] != e.sun[0] || env.sun[1] != e.sun[1] || env.sun[2] != e.sun[2]) farNow = true; env = e; if (tCube == 0) { tCube = GLX.gen(0); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(CUBE, tCube); for (int f = 0; f < 6; f++) g.glTexImage2D(GL20.GL_TEXTURE_CUBE_MAP_POSITIVE_X + f, 0, hdr ? GL30.GL_RGBA16F : GL30.GL_RGBA8, 128, 128, 0, GL20.GL_RGBA, hdr ? GL30.GL_HALF_FLOAT : GL20.GL_UNSIGNED_BYTE, null); g.glTexParameteri(CUBE, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR_MIPMAP_LINEAR); g.glTexParameteri(CUBE, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR); g.glTexParameteri(CUBE, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE); g.glTexParameteri(CUBE, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE); }
        float[][] F = {{1, 0, 0, 0, 0, -1, 0, -1, 0}, {-1, 0, 0, 0, 0, 1, 0, -1, 0}, {0, 1, 0, 1, 0, 0, 0, 0, 1}, {0, -1, 0, 1, 0, 0, 0, 0, -1}, {0, 0, 1, 1, 0, 0, 0, -1, 0}, {0, 0, -1, -1, 0, 0, 0, -1, 0}};
        int fbo = GLX.gen(2); g.glDisable(GL20.GL_DEPTH_TEST); g.glDisable(GL20.GL_BLEND); g.glDisable(GL20.GL_CULL_FACE); g.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo); g.glViewport(0, 0, 128, 128); pCube.use(); skyU(pCube); pCube.tex("uNoise", 3, tNoise); g.glBindVertexArray(emptyVao); FloatBuffer px = BufferUtils.newFloatBuffer(128 * 128 * 4); Arrays.fill(sh, 0); double wsum = 0; boolean read = hdr;
        for (int f = 0; f < 6; f++) {
            g.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_CUBE_MAP_POSITIVE_X + f, tCube, 0); float[] a = F[f]; pCube.f("uF", a[0], a[1], a[2]); pCube.f("uR", a[3], a[4], a[5]); pCube.f("uU", a[6], a[7], a[8]); g.glDrawArrays(GL20.GL_TRIANGLES, 0, 3);
            if (read) { px.clear(); g.glReadPixels(0, 0, 128, 128, GL20.GL_RGBA, GL20.GL_FLOAT, px); if (g.glGetError() != 0) { read = false; break; }
                for (int y = 2; y < 128; y += 4) for (int x = 2; x < 128; x += 4) { float u = (x + .5f) / 64 - 1, v = (y + .5f) / 64 - 1; float dx = a[0] + a[3] * u + a[6] * v, dy = a[1] + a[4] * u + a[7] * v, dz = a[2] + a[5] * u + a[8] * v, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz); float wt = 1 / (l * l * l); int k = (y * 128 + x) * 4; addSH(dx / l, dy / l, dz / l, px.get(k), px.get(k + 1), px.get(k + 2), wt); wsum += wt; } }
        }
        if (!read) { Arrays.fill(sh, 0); wsum = 0; Random r = new Random(1); for (int i = 0; i < 600; i++) { float y = r.nextFloat() * 2 - 1, an = r.nextFloat() * 6.283f, s = (float) Math.sqrt(1 - y * y); float t = (float) Math.exp(-Math.abs(y) * 4.2), k = y < 0 ? .5f : 1; addSH(s * (float) Math.cos(an), y, s * (float) Math.sin(an), k * (env.zen[0] * (1 - t) + env.hor[0] * t), k * (env.zen[1] * (1 - t) + env.hor[1] * t), k * (env.zen[2] * (1 - t) + env.hor[2] * t), 1); wsum++; } }
        float n = (float) (4 * Math.PI / wsum); float[] band = {1, .6667f, .6667f, .6667f, .25f, .25f, .25f, .25f, .25f}; for (int i = 0; i < 9; i++) for (int c = 0; c < 3; c++) sh[i * 3 + c] *= n * band[i]; 
        g.glDeleteFramebuffer(fbo); g.glBindTexture(CUBE, tCube); g.glGenerateMipmap(CUBE); g.glGetError();
    }
    private void addSH(float x, float y, float z, float r, float gg, float b, float wt) { float[] B = {.282095f, .488603f * y, .488603f * z, .488603f * x, 1.092548f * x * y, 1.092548f * y * z, .315392f * (3 * z * z - 1), 1.092548f * x * z, .546274f * (x * x - y * y)}; for (int i = 0; i < 9; i++) { sh[i * 3] += r * B[i] * wt; sh[i * 3 + 1] += gg * B[i] * wt; sh[i * 3 + 2] += b * B[i] * wt; } }
    private void skyU(Prog p) { p.f("uZen", env.zen[0], env.zen[1], env.zen[2]); p.f("uHor", env.hor[0], env.hor[1], env.hor[2]); p.f("uGlow", env.glow[0], env.glow[1], env.glow[2]); p.f("uSkyP", env.cloud, env.stars, env.disc, env.storm); p.f("uTimeS", time); p.f("uSunDir", env.sun[0], env.sun[1], env.sun[2]); p.f("uSunCol", env.sunCol[0], env.sunCol[1], env.sunCol[2]); }

    private void buildGrid(int M) {
        if (gridM == M) return; if (terVao != 0) { g.glDeleteBuffer(terVbo); g.glDeleteBuffer(terIbo); I1v(terVao); } gridM = M; int n = 2 * M + 1; FloatBuffer v = BufferUtils.newFloatBuffer(n * n * 2); for (int z = -M; z <= M; z++) for (int x = -M; x <= M; x++) v.put(x).put(z); v.flip();
        int B = 8, bs = 2 * M / B; IntBuffer ix = BufferUtils.newIntBuffer(4 * M * M * 6 * 2 + 64); blkOff = new int[128]; blkCnt = new int[128]; blkBox = new int[128][];
        // first the full grid by blocks, then the same blocks with the middle cut out
        int hole = M / 2 - 2; for (int pass = 0; pass < 2; pass++) for (int b = 0; b < 64; b++) { int hx = 0, hz = 0; for (int u = 1, d = b; u < 8; u *= 2, d /= 4) { int rx = d / 2 & 1, rz = (d ^ rx) & 1; if (rz == 0) { if (rx == 1) { hx = u - 1 - hx; hz = u - 1 - hz; } int e = hx; hx = hz; hz = e; } hx += u * rx; hz += u * rz; } /* along a Hilbert curve, so pieces seen together lie together */ int x0 = -M + hx * bs, z0 = -M + hz * bs; int k = pass * 64 + b; blkOff[k] = ix.position(); blkBox[k] = new int[]{x0, z0, x0 + bs, z0 + bs};
            for (int z = z0; z < z0 + bs; z++) for (int x = x0; x < x0 + bs; x++) { if (pass == 1 && x >= -hole && x < hole && z >= -hole && z < hole) continue; int a = (z + M) * n + x + M; if (((x + z) & 1) == 0) ix.put(a).put(a + n).put(a + n + 1).put(a).put(a + n + 1).put(a + 1); else ix.put(a).put(a + n).put(a + 1).put(a + 1).put(a + n).put(a + n + 1); } blkCnt[k] = ix.position() - blkOff[k]; }
        ix.flip(); terVao = GLX.gen(3); g.glBindVertexArray(terVao); terVbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, terVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, v.remaining() * 4, v, GL20.GL_STATIC_DRAW); vattr(0, 2, 8, 0, 0); terIbo = GLX.gen(1); g.glBindBuffer(GL20.GL_ELEMENT_ARRAY_BUFFER, terIbo); g.glBufferData(GL20.GL_ELEMENT_ARRAY_BUFFER, ix.remaining() * 4, ix, GL20.GL_STATIC_DRAW); g.glBindVertexArray(0);
    }
    private void I1v(int vao) { GLX.I1.clear(); GLX.I1.put(vao).flip(); g.glDeleteVertexArrays(1, GLX.I1); }

    private void targets() {
        int ow = Gdx.graphics.getBackBufferWidth(), oh = Gdx.graphics.getBackBufferHeight(); float s = Math.min(1, Math.min(q.scale / Math.min(ow, oh), q.scale * 1.56f / (float) Math.sqrt((float) ow * oh))) * dynScale; /* never more pixels than a 22:9 phone has, however wide the screen */ int nw = Math.round(ow * s / 2) * 2, nh = Math.round(oh * s / 2) * 2; outW = ow; outH = oh; if (nw == W && nh == H) return; W = nw; H = nh; GLX.calm(); /* a call refused earlier says nothing about these pictures */
        for (Target t : new Target[]{scene, fin, vol, ao, refl}) if (t != null) t.free(); if (bl != null) for (Target t : bl) t.free();
        int cf = hdr ? GL30.GL_RGBA16F : GL30.GL_RGBA8, ty = hdr ? GL30.GL_HALF_FLOAT : GL20.GL_UNSIGNED_BYTE, R = GL20.GL_RGBA; scene = new Target(W, H, cf, R, ty, true, GL30.GL_DEPTH_COMPONENT24, false); fin = new Target(W, H, GL30.GL_RGBA8, R, GL20.GL_UNSIGNED_BYTE, true, 0, false); int lf = small ? GL30.GL_R11F_G11F_B10F : cf, lr = small ? GL20.GL_RGB : R, lt = small ? GL30.GL_UNSIGNED_INT_10F_11F_11F_REV : ty; /* light without see-through needs half the memory */ vol = new Target(W / 4, H / 4, lf, lr, lt, true, 0, false); ao = q.ao > 0 && pAO != null ? new Target(W / 2, H / 2, GL30.GL_RGBA8, R, GL20.GL_UNSIGNED_BYTE, true, 0, false) : null; refl = q.reflect > 0 ? new Target(W / q.reflect, H / q.reflect, lf, lr, lt, true, GL20.GL_DEPTH_COMPONENT16, true) : null;
        bl = new Target[5]; for (int i = 0; i < 5; i++) bl[i] = new Target(W >> (i + 1), H >> (i + 1), lf, lr, lt, true, 0, false); pvp = null;
        int e = g.glGetError(); if (e != 0 || !scene.ok || !fin.ok) throw new RuntimeException("picture buffers " + W + "x" + H + " error 0x" + Integer.toHexString(e) + " scene " + scene.ok + " final " + fin.ok);
    }

    // =================================================================== ruts and tread, copied to the graphics side
    static final int FS = 1024, LS = 1024; int fcx = 1 << 28, fcz; private final java.util.BitSet fDirty = new java.util.BitSet(1024); final FloatBuffer fUp = BufferUtils.newFloatBuffer(FS * 32 * 2); final byte[] lug = new byte[LS * LS]; int lcx = 1 << 28, lcz; private final java.util.BitSet lDirty = new java.util.BitSet(1024); final ByteBuffer lUp = GLX.bytes(32 * LS);
    public void changed(int ix, int iz) { if (Math.abs(ix - fcx) < FS / 2 && Math.abs(iz - fcz) < FS / 2) fDirty.set(((iz & FS - 1) >> 5) * 32 + ((ix & FS - 1) >> 5)); }
    void fineCentre(float x, float z) {
        int cx = (int) Math.floor(x * 8 / 32) * 32, cz = (int) Math.floor(z * 8 / 32) * 32; if (cx == fcx && cz == fcz) return; int H2 = FS / 2;
        for (int bz = cz - H2; bz < cz + H2; bz += 32) for (int bx = cx - H2; bx < cx + H2; bx += 32) if (!(bx >= fcx - H2 && bx < fcx + H2 && bz >= fcz - H2 && bz < fcz + H2)) fDirty.set(((bz & FS - 1) >> 5) * 32 + ((bx & FS - 1) >> 5));
        fcx = cx; fcz = cz;
    }
    void flushFine(int max, boolean wait) {
        if (fDirty.isEmpty()) return; g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(TEX, tFine); int H2 = FS / 2;
        for (int b = fDirty.nextSetBit(0); b >= 0 && max-- > 0; b = fDirty.nextSetBit(b + 1)) {
            int tx = (b & 31) * 32, tz = (b >> 5) * 32; int gx = fcx - H2 + ((tx - (fcx - H2)) & FS - 1), gz = fcz - H2 + ((tz - (fcz - H2)) & FS - 1); fUp.clear(); int ux = gx >> 7, uz = gz >> 7; World.Tile t = wait || ux < 0 || uz < 0 || ux >= World.TN || uz >= World.TN ? w.tile(ux, uz) : w.tileSoon(ux, uz); if (t == null && ux >= 0 && uz >= 0 && ux < World.TN && uz < World.TN) { max++; continue; } fDirty.clear(b);
            for (int z = 0; z < 32; z++) for (int x = 0; x < 32; x++) { if (t == null) { fUp.put(0).put(0); continue; } int k = ((gz + z) & 127) * World.TS + ((gx + x) & 127); fUp.put((t.det[k] - t.comp[k]) * World.Q).put((t.churn[k] & 255) / 255f); }
            fUp.flip(); g.glTexSubImage2D(TEX, 0, tx, tz, 32, 32, GL30.GL_RG, GL20.GL_FLOAT, fUp);
        }
    }
    void lugCentre(float x, float z) {
        int cx = (int) Math.floor(x) * 32, cz = (int) Math.floor(z) * 32; if (cx == lcx && cz == lcz) return; int H2 = LS / 2;
        for (int bz = cz - H2; bz < cz + H2; bz += 32) for (int bx = cx - H2; bx < cx + H2; bx += 32) if (!(bx >= lcx - H2 && bx < lcx + H2 && bz >= lcz - H2 && bz < lcz + H2)) { int tx = bx & LS - 1, tz = bz & LS - 1; for (int r = 0; r < 32; r++) Arrays.fill(lug, (tz + r) * LS + tx, (tz + r) * LS + tx + 32, (byte) 0); lDirty.set((tz >> 5) * 32 + (tx >> 5)); }
        lcx = cx; lcz = cz;
    }
    private final float[] lx = new float[4], lz = new float[4], lr = new float[4]; private boolean lugInit;
    /** press the tyre blocks into the ground along the path each wheel has taken */
    void stampTread(Vehicle v) {
        for (int i = 0; i < 4; i++) {
            float x = v.cx[i], z = v.cz[i], d = (float) Math.hypot(x - lx[i], z - lz[i]); if (!v.touch[i] || d > 3 || !lugInit) { lx[i] = x; lz[i] = z; lr[i] = v.roll[i]; continue; } if (d < .012f) continue;
            float ang = i < 2 ? v.steer : 0, c = (float) Math.cos(ang), s = (float) Math.sin(ang), fx = v.m[6] * c + v.m[0] * s, fz = v.m[8] * c + v.m[2] * s, l = (float) Math.sqrt(fx * fx + fz * fz); fx /= l; fz /= l; float ax = fz, az = -fx; float W2 = v.s.W * .5f; int n = (int) (d / .020f) + 1; float clean = Math.max(.25f, 1 - Math.abs(v.slip[i]) * .22f - Math.abs(v.latSlip[i]) * .5f) * (v.wheelIce[i] > .5f && v.wheelSnow[i] < .3f ? .15f : 1); float r0 = lr[i], r1 = v.roll[i]; if (Math.abs(r1 - r0) > 3) r0 = r1;
            for (int k = 0; k < n; k++) { float t = (k + 1f) / n, px = lx[i] + (x - lx[i]) * t, pz = lz[i] + (z - lz[i]) * t, a = (r0 + (r1 - r0) * t) * 26 / 6.2831853f;
                for (float o = -W2; o <= W2; o += .022f) { float e = Math.abs(o) / W2, u = a + (o > 0 ? .5f : 0) + e * .85f; u -= Math.floor(u); float h = e < .1f ? .25f : e > .72f ? (u < .55f ? 1 : .15f) : (u < .60f ? 1 : .2f); int val = (int) (h * 255 * clean); int gx = Math.round((px + ax * o) * 32), gz = Math.round((pz + az * o) * 32); if (Math.abs(gx - lcx) >= LS / 2 - 2 || Math.abs(gz - lcz) >= LS / 2 - 2) continue; int tx = gx & LS - 1, tz = gz & LS - 1; lug[tz * LS + tx] = (byte) val; lDirty.set((tz >> 5) * 32 + (tx >> 5)); } }
            lx[i] = x; lz[i] = z; lr[i] = r1;
        }
        lugInit = true;
    }
    private void flushLug() {
        if (lDirty.isEmpty()) return; g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(TEX, tLug); g.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1);
        for (int b = lDirty.nextSetBit(0); b >= 0; b = lDirty.nextSetBit(b + 1)) { int tx = (b & 31) * 32, tz = (b >> 5) * 32; lUp.clear(); for (int z = 0; z < 32; z++) lUp.put(lug, (tz + z) * LS + tx, 32); lUp.flip(); g.glTexSubImage2D(TEX, 0, tx, tz, 32, 32, GL30.GL_RED, GL20.GL_UNSIGNED_BYTE, lUp); } lDirty.clear();
    }

    // =================================================================== one frame
    private void common(Prog p) {
        p.use(); p.f("uCam", rc[0], rc[1], rc[2]); p.f("uSunDir", env.sun[0], env.sun[1], env.sun[2]); p.f("uSunCol", env.sunCol[0], env.sunCol[1], env.sunCol[2]); p.v("uSH", sh, 3); p.f("uWx", rain * (1 - snowHere), wet, flash, time % 1000); p.f("uMist", mist * .0115f, .055f, mistY, 1); p.f("uFog", env.fogD, env.fogH, fogY, env.haze); p.tex("uSky", 0, CUBE, tCube); p.tex("uShadow0", 1, sh0.depth); p.tex("uShadow1", 2, sh1.depth); p.m("uSM0", sm0); p.m("uSM1", sm1); p.f("uShadowP", 1f / q.shadow, 2.1f, env.baked, env.storm > .85f ? Math.min(4, q.taps) : q.taps); p.tex("uNoise", 3, tNoise); p.tex("uWin", 4, ARR, tWin); p.tex("uFar", 13, ARR, tFar); p.f("uWinP", wcx, wcz, WINR, 0);
        p.v("uHP", lampPos, 3); p.f("uHD", lampDir[0], lampDir[1], lampDir[2]); float l = lampsOn && veh != null ? env.lampMul * (barOn ? 85 : 42) : 0; p.f("uHC", l, l * .93f, l * .80f); p.f("uTail", tail[0], tail[1], tail[2], lampsOn ? (braking ? 1.6f : .35f) * env.lampMul : braking ? 1.4f : 0); p.f("uLitP", litOn, 0, 0, 0); if (litOn > 0) p.v("uLit", lit, 4); p.f("uTime", time); p.m("uVP", rvp); p.f("uClip", clip[0], clip[1], clip[2], 0);
    }
    private final float[] lampPos = new float[6], lampDir = new float[3], tail = new float[3], clip = new float[4]; private float[] rc = cam, rvp = vp; float wcx, wcz, fogY = 20;

    void render() {
        frame++; draws = tris = 0; targets(); pace.begin(); g.glDisable(GL20.GL_SCISSOR_TEST);
        float asp = (float) W / H; vp = M4.mul(M4.persp((float) Math.toRadians(fov), asp, .28f, 7000), M4.look(cam[0], cam[1], cam[2], camDir[0], camDir[1], camDir[2], camUp[0], camUp[1], camUp[2])); ivp = M4.inv(vp); pl = M4.planes(vp);
        if (veh != null) { Spec s = veh.s; float hz = s.zBack + s.length + .02f, hx = s.width * .33f, hy = .16f; for (int i = 0; i < 2; i++) { float x = i == 0 ? hx : -hx; for (int k = 0; k < 3; k++) lampPos[i * 3 + k] = body[12 + k] + body[k] * x + body[4 + k] * hy + body[8 + k] * hz; } float dn = -.035f; float l = 0; for (int k = 0; k < 3; k++) { lampDir[k] = body[8 + k] + body[4 + k] * dn; l += lampDir[k] * lampDir[k]; tail[k] = body[12 + k] + body[4 + k] * .18f + body[8 + k] * (s.zBack - .12f); } l = (float) Math.sqrt(l); for (int k = 0; k < 3; k++) lampDir[k] /= l; }
        wcx = w.cx; wcz = w.cz; if (veh != null && Math.abs(body[12] - wcx) + Math.abs(body[14] - wcz) < 40) { wcx = body[12]; wcz = body[14]; } /* the detailed land slides along with the car, so pieces that are still coming lie outside it */ { float lo = w.coarse(cam[0], cam[2]); for (int k = 0; k < 8; k++) for (int j = 1; j < 3; j++) lo = Math.min(lo, w.coarse(cam[0] + (float) Math.cos(k * .785f) * 130 * j, cam[2] + (float) Math.sin(k * .785f) * 130 * j)); lo = Math.max(lo, w.coarse(cam[0], cam[2]) - 26); mistY += (lo + 3 - mistY) * (frame < 3 ? 1 : .015f); } fogY += (w.coarse(cam[0], cam[2]) - fogY) * (frame < 3 ? 1 : .02f); float fx = veh != null ? body[12] : cam[0], fz = veh != null ? body[14] : cam[2]; fineCentre(fx, fz); flushFine(frame < 3 ? 1024 : 64, frame < 3); lugCentre(fx, fz); flushLug();
        lights(); gatherNear(); if (meadow != null) { meadow.tend(cam[0], cam[2], dt); meadow.gather(pl, cam[0], cam[2]); meadowSent = false; } shadows(); g.glDisable(GL20.GL_BLEND); g.glEnable(GL20.GL_DEPTH_TEST);
        reflOn = false; if (refl != null) mirror();
        // ---- the scene
        rc = cam; rvp = vp; clip[1] = 0; scene.bind(); g.glDepthMask(true); g.glClear(GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_COLOR_BUFFER_BIT);
        vehicles(); props(); roadside(pRoad, null, 0); treesNear(); grassy(); treesFar(); terrain(0, 10, false); sky(); water(); signs(); glass(); rope(); particles(); flakes(); rainfall();
        // ---- light in the air
        g.glDisable(GL20.GL_DEPTH_TEST); g.glDepthMask(false); g.glDisable(GL20.GL_BLEND); g.glDisable(GL20.GL_CULL_FACE); g.glBindVertexArray(emptyVao);
        vol.fresh(); if (pVol == null || q.vol == 0) { g.glClearColor(0, 0, 0, 0); g.glClear(GL20.GL_COLOR_BUFFER_BIT); } else { common(pVol); pVol.tex("uDepth", 5, scene.depth); pVol.m("uIVP", ivp); pVol.f("uVolP", q.vol, env.volSun, lampsOn && veh != null ? env.volLamp : 0, frame % 16); tri(); }
        if (ao != null && contact) { ao.fresh(); pAO.use(); pAO.tex("uDepth", 5, scene.depth); { float ty = (float) Math.tan(Math.toRadians(fov / 2)); pAO.f("uV", ty * W / H, ty, .28f, 7000); } pAO.f("uP", 1f / W, 1f / H, 1 / (float) Math.tan(Math.toRadians(fov / 2)) / 2, (float) H / W); tri(); }
        adapt(); int src = scene.color; boolean moves = q.motion > 0 && pMot != null && pvp != null && !noMotion && moved();
        // ---- bloom
        pDown.use(); int in = src; int pw = W, ph = H; for (int i = 0; i < bl.length; i++) { bl[i].fresh(); pDown.tex("uT", 0, in); pDown.f("uP", 1f / pw, 1f / ph, 1.15f / env.exposure, i == 0 ? 1 : 0); tri(); in = bl[i].color; pw = bl[i].w; ph = bl[i].h; }
        pUp.use(); g.glEnable(GL20.GL_BLEND); g.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE); for (int i = bl.length - 1; i > 0; i--) { bl[i - 1].bind(); pUp.tex("uT", 0, bl[i].color); pUp.f("uP", 1f / bl[i].w, 1f / bl[i].h, .82f, 0); tri(); } g.glDisable(GL20.GL_BLEND);
        fin.fresh(); Prog pFin = this.pFin; if (moves) { pFin = pMot; pFin.use(); pFin.tex("uDepth", 5, scene.depth); pFin.m("uIVP", ivp); pFin.m("uPVP", pvp); pFin.f("uM", Math.min(1.2f, .0105f / Math.max(.004f, dt)), q.motion, .045f, 0); } pFin.use(); pFin.tex("uT", 0, src); pFin.tex("uBloom", 1, bl[0].color); pFin.tex("uVol", 2, vol.color); if (ao != null) pFin.tex("uAO", 3, ao.color); else pFin.tex("uAO", 3, bl[0].color); pFin.f("uP", env.exposure * eye, .16f, .42f, time); pFin.f("uG", env.sat, env.contrast, env.warm, .022f); pFin.f("uS", noMotion ? 0 : Math.max(0, Math.min(1, (speed - 8) / 16f)), ao != null && contact ? 1 : 0, 1f / vol.w, 1f / vol.h); tri();
        g.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0); g.glViewport(0, 0, outW, outH); GLX.drop(0x1800, 0x1801); /* the screen: colour and depth */ pFxaa.use(); pFxaa.tex("uT", 0, fin.color); pFxaa.f("uP", 1f / W, 1f / H, 0, 0); tri(); pace.end(); pvp = vp; g.glBindVertexArray(0); g.glActiveTexture(GL20.GL_TEXTURE0);
    }
    /** the eye gets used to a dark forest or a hill's shadow, and to bright snow, over a second or two */
    private float eye = 1; private void adapt() { float wood = w.plane(World.P_DENS, cam[0], cam[2]), lit = World.b(w.sun, cam[0], cam[2]), day = Math.max(0, Math.min(1, env.sunCol[1] / 10)), to = 1 + .16f * wood + .26f * env.baked * (1 - lit) - .20f * snowHere * day * (1 - .5f * wood); eye += (to - eye) * (frame < 3 ? 1 : Math.min(1, dt * .7f)); }
    /** the dust on a car: the player's own gathers it on the way, others carry a little */
    private void dusty(Prog p, Look k) { boolean own = k.v == veh && parts != null; float d = own ? parts.dusty : .30f * (1 - snowHere); if (own) p.f("uDust", parts.dustCol[0], parts.dustCol[1], parts.dustCol[2], d); else p.f("uDust", .33f, .27f, .19f, d); }
    /** has the picture shifted enough since the last frame for any streaks? Looks at the corners and the middle, near and far. */
    private boolean moved() { float str = Math.min(1.2f, .0105f / Math.max(.004f, dt)); for (int i = 0; i < 10; i++) { float x = i == 8 || i == 9 ? 0 : (i & 1) == 0 ? -1 : 1, y = i > 7 ? 0 : (i & 2) == 0 ? -1 : 1, z = i > 7 ? i == 8 ? .7f : 1 : (i & 4) == 0 ? .7f : 1; float a = ivp[0] * x + ivp[4] * y + ivp[8] * z + ivp[12], b = ivp[1] * x + ivp[5] * y + ivp[9] * z + ivp[13], c = ivp[2] * x + ivp[6] * y + ivp[10] * z + ivp[14], d = ivp[3] * x + ivp[7] * y + ivp[11] * z + ivp[15]; a /= d; b /= d; c /= d; float u = pvp[0] * a + pvp[4] * b + pvp[8] * c + pvp[12], v = pvp[1] * a + pvp[5] * b + pvp[9] * c + pvp[13], e = pvp[3] * a + pvp[7] * b + pvp[11] * c + pvp[15]; if (e < .01f || Math.abs(u / e - x) + Math.abs(v / e - y) > .0008f / str) return true; } return false; }
    private void tri() { g.glDrawArrays(GL20.GL_TRIANGLES, 0, 3); }
    private void draw(Geo m) { if (m == null) return; g.glBindVertexArray(m.vao); g.glDrawElements(GL20.GL_TRIANGLES, m.count, GL20.GL_UNSIGNED_INT, 0); draws++; tris += m.count / 3; }

    // ---- shadows
    private static final float[] BIAS = {.5f, 0, 0, 0, 0, .5f, 0, 0, 0, 0, .5f, 0, .5f, .5f, .5f, 1};
    private float[] lightView(float cx, float cy, float cz, float r, float depth) {
        float[] v = M4.look(0, 0, 0, -env.sun[0], -env.sun[1], -env.sun[2], 0, 1, 0); float x = v[0] * cx + v[4] * cy + v[8] * cz, y = v[1] * cx + v[5] * cy + v[9] * cz, z = v[2] * cx + v[6] * cy + v[10] * cz; float px = 2 * r / q.shadow; x = Math.round(x / px) * px; y = Math.round(y / px) * px;
        return M4.mul(M4.ortho(x - r, x + r, y - r, y + r, -z - depth, -z + depth), v);
    }
    private void shadows() {
        g.glEnable(GL20.GL_DEPTH_TEST); g.glDepthMask(true); g.glDisable(GL20.GL_CULL_FACE); g.glEnable(GL20.GL_POLYGON_OFFSET_FILL); g.glPolygonOffset(1.6f, 2.5f);
        float cx = veh != null ? body[12] : cam[0] + camDir[0] * 8, cy = veh != null ? body[13] : cam[1], cz = veh != null ? body[14] : cam[2] + camDir[2] * 8; float r0 = 17;
        cx += camDir[0] * 5; cz += camDir[2] * 5; svp0 = lightView(cx, cy, cz, r0, 90); sm0 = M4.mul(BIAS, svp0); sh0.bind(); g.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        pDep.use(); pDep.m("uVP", svp0); drawAll(pDep); sites(pDep, svp0); roadside(pDepR, svp0, 30); rocks(pDepI, svp0, true); treeDepth(svp0, cx, cz, r0 + 4);
        farShadow(); g.glDisable(GL20.GL_POLYGON_OFFSET_FILL);
    }
    /** the wide shadow picture is renewed bit by bit into a spare one while the old one stays in use, so no single frame is long */
    private int farStep, farN; private Target shB; private float farX, farZ; private final int farParts = 4; private float[] svpB, smB; boolean farNow = true;
    private void farShadow() {
        float dx = cam[0] + camDir[0] * 48, dz = cam[2] + camDir[2] * 48, d = (float) Math.hypot(dx - s1x, dz - s1z); boolean all = farNow || d > 45; if (all) farStep = 0;
        if (farStep == 0) { if (!all && d <= 9 && s1age++ <= 90) return; s1age = 0; farX = dx; farZ = dz; svpB = lightView(dx, w.coarse(dx, dz) + 4, dz, 78, 190); smB = M4.mul(BIAS, svpB); treeList(svpB, dx, dz, 82); farN = gN; if (farN > 0) upload(farVbo, farBuf, farN); System.arraycopy(gAt, 0, farAt, 0, GK + 1); shB.bind(); g.glClear(GL20.GL_DEPTH_BUFFER_BIT); sites(pDep, svpB); roadside(pDepR, svpB, 105); rocks(pDepI, svpB, true); farStep = 1; if (!all) return; }
        else shB.bind();
        do { depthRange(svpB, farVbo, (int) ((long) farN * (farStep - 1) / farParts), (int) ((long) farN * farStep / farParts)); farStep++; } while (all && farStep <= farParts);
        if (farStep > farParts) { farStep = 0; Target o = sh1; sh1 = shB; shB = o; svp1 = svpB; sm1 = smB; s1x = farX; s1z = farZ; farNow = false; }
    }
    /** trees that can throw a shadow into a round area, whichever way the camera looks */
    private void treeDepth(float[] m, float cx, float cz, float r) { treeList(m, cx, cz, r); if (gN > 0) { upload(nearVbo, nearBuf, gN); depthRange(m, nearVbo, 0, gN); } nearReady = false; }
    private void treeList(float[] m, float cx, float cz, float r) {
        float[] p = M4.planes(m, pt); float reach = Math.min(90, 14 / Math.max(.1f, env.sun[1])) + r; float a0 = env.sun[0], a1 = env.sun[1], a2 = env.sun[2], half = reach + 20; gN = 0;
        int n = slots(p, cx, cz, reach); for (int j = 0; j < n; j++) { int b = slot[j] * World.TCAP * 6; for (int k = b, e = b + w.treeN[slot[j]] * 6; k < e && gN < GMAX; k += 6) { float a = T[k], y = T[k + 5], d = T[k + 1]; if (Math.abs(a - cx) > reach || Math.abs(d - cz) > reach || !M4.sees(p, a - 5, y, d - 5, a + 5, y + 20, d + 5)) continue; float away = 1 - ((a - cx) * a0 + (d - cz) * a2 + half) / (2 * half); put(a, y, d, T[k + 2], T[k + 3], T[k + 4], (int) T[k + 4] * 2 + 1, away); } }
        order();
    }
    private void upload(int vbo, FloatBuffer b, int n) { b.clear(); b.put(gOut, 0, n * 6).flip(); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, vbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, b.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, n * 24, b); }
    /** the trees from..to of the list, as shadow makers */
    private void depthRange(float[] m, int vbo, int from, int to) {
        pDepT.use(); pDepT.m("uVP", m); pDepT.tex("uBr", 5, tBr); pDepT.f("uTime", time); pDepT.f("uFade", 1e6f, 2e6f); pDepT.f("uCam", cam[0], cam[1], cam[2]); int[] at = vbo == farVbo ? farAt : gAt;
        for (int t = 0; t < KINDS; t++) { int a = Math.max(from, at[t * 2 + 1]), b = Math.min(to, at[t * 2 + 2]); if (b > a) trees(t, 1, vbo, a, b - a); }
    }
    private void trees(int t, int simple, int vbo, int start, int n) { Geo e = tree[t]; int c = simple > 0 ? treeLow[t] : e.count; attr(e, vbo, start); g.glDrawElementsInstanced(GL20.GL_TRIANGLES, c, GL20.GL_UNSIGNED_INT, simple > 0 ? e.count * 4 : 0, n); draws++; tris += c / 3 * n; }

    // ---- a list of trees, put in order of kind and distance without making garbage
    static final int GMAX = 6000, GB = 16, GK = (KINDS + 2) * 2; private final float[] gRaw = new float[GMAX * 6], gOut = new float[GMAX * 6]; private final short[] gKey = new short[GMAX]; private final int[] gAt = new int[GK + 1], farAt = new int[GK + 1], gFill = new int[GK * GB + 1]; private int gN;
    private void put(float x, float y, float z, float size, float yaw, float kind, int group, float dist) { int o = gN * 6; gRaw[o] = x; gRaw[o + 1] = y; gRaw[o + 2] = z; gRaw[o + 3] = size; gRaw[o + 4] = yaw; gRaw[o + 5] = kind; int b = (int) (dist * GB); gKey[gN++] = (short) (group * GB + (b < 0 ? 0 : b >= GB ? GB - 1 : b)); }
    private void order() { Arrays.fill(gFill, 0); for (int i = 0; i < gN; i++) gFill[gKey[i] + 1]++; for (int i = 1; i < gFill.length; i++) gFill[i] += gFill[i - 1]; for (int i = 0; i <= GK; i++) gAt[i] = gFill[i * GB]; for (int i = 0; i < gN; i++) System.arraycopy(gRaw, i * 6, gOut, gFill[gKey[i]]++ * 6, 6); }

    // ---- trees and grass
    private float[] T; { T = null; }
    /** blocks of trees that a camera or lamp can see */
    private final int[] slot = new int[World.TB * World.TB]; private final float[] slotD = new float[World.TB * World.TB], pt = new float[24], pt2 = new float[24];
    private int slots(float[] p, float cx, float cz, float r) {
        T = w.trees; int n = 0, c = Math.round(w.cx / BL), d = Math.round(w.cz / BL), h = World.TB / 2;
        for (int bz = d - h; bz < d + h; bz++) for (int bx = c - h; bx < c + h; bx++) { int q = (bz & World.TB - 1) * World.TB + (bx & World.TB - 1); if (w.treeN[q] == 0 || w.tHave[q] != key(bx, bz)) continue; float x0 = bx * BL, z0 = bz * BL; if (x0 > cx + r || x0 + BL < cx - r || z0 > cz + r || z0 + BL < cz - r) continue; if (!M4.sees(p, x0 - 5, w.tLo[q], z0 - 5, x0 + BL + 5, w.tHi[q], z0 + BL + 5)) continue; float ex = x0 + BL / 2 - cx, ez = z0 + BL / 2 - cz, v = ex * ex + ez * ez; int i = n++; while (i > 0 && slotD[i - 1] > v) { slot[i] = slot[i - 1]; slotD[i] = slotD[i - 1]; i--; } slot[i] = q; slotD[i] = v; }
        return n;
    }
    private static int key(int bx, int bz) { return (bz + 64) * 1024 + bx + 64; }
    private boolean nearReady; private final int[] nearAt = new int[GK + 1]; private final float[] nearData = new float[6 * GMAX]; private int nearTotal;
    private void gatherNear() {
        float R = q.trees * TB, plain = q.trees * .42f; gN = 0; int n0 = slots(pl, cam[0], cam[2], R); float vx = 0, vz = 0, vl = 0; if (veh != null) { vx = body[12] - cam[0]; vz = body[14] - cam[2]; vl = (float) Math.sqrt(vx * vx + vz * vz) + .01f; }
        for (int s = 0; s < n0; s++) { int b0 = slot[s] * World.TCAP * 6; for (int k = b0, e = b0 + w.treeN[slot[s]] * 6; k < e && gN < 3000; k += 6) { float a = T[k], d = T[k + 1], dx = a - cam[0], dz = d - cam[2], dd = dx * dx + dz * dz; if (dd > R * R || !M4.sees(pl, a - 5, T[k + 5], d - 5, a + 5, T[k + 5] + 20, d + 5)) continue; int t = (int) T[k + 4]; float ts = T[k + 2], sh = ts < .62f ? plain * .4f : plain; boolean little = ts < .62f; if (ts < .75f && t != 7 && veh != null) { float al = (dx * vx + dz * vz) / vl, la = Math.abs(dx * vz - dz * vx) / vl; if (al > -1 && al < vl - veh.s.length * .35f) { ts *= Math.max(0, Math.min(1, (la - 1.0f) / 1.1f)); if (ts < .03f) continue; } }
            if (dd < 20 && ts >= .75f && t < 21 && veh != null && dx * vx + dz * vz > -.5f * vl) { ts *= Math.max(0, Math.min(1, ((float) Math.sqrt(dd) - 2.9f) / 1.5f)); if (ts < .05f) continue; } /* a tree the camera stands in would hide the car */
            dd = (float) Math.sqrt(dd); if (dd < sh * 1.25f) put(a, T[k + 5], d, ts, T[k + 3], little ? t + .4f : t, t * 2, dd / R); if (dd > sh * .85f) put(a, T[k + 5], d, ts, T[k + 3], little ? t + .4f : t, t * 2 + 1, dd / R); } }
        if (q.grass > 0) undergrowth(); order(); System.arraycopy(gAt, 0, nearAt, 0, GK + 1); nearTotal = gN; System.arraycopy(gOut, 0, nearData, 0, gN * 6); nearReady = false;
    }
    /** pebbles and twigs closest to the camera; grass is in Meadow */
    private void undergrowth() {
        float gr = 13, cl = .9f; int gx = (int) Math.floor((cam[0] - gr) / cl), gz = (int) Math.floor((cam[2] - gr) / cl), n = (int) (2 * gr / cl) + 1;
        for (int a = gz; a < gz + n; a++) for (int b = gx; b < gx + n && gN < GMAX - 1; b++) {
            int h = (a * 73856093) ^ (b * 19349663); h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15; if ((h & 15) > 12 || (h & 3) > 1) continue; float x = (b + ((h >> 4 & 255) / 255f)) * cl, z = (a + ((h >> 12 & 255) / 255f)) * cl, dx = x - cam[0], dz = z - cam[2], dd = dx * dx + dz * dz; if (dd > gr * gr || dx * camDir[0] + dz * camDir[2] < -1 || !w.ready(x, z)) continue;
            float k = (h >> 20 & 255) / 255f, pk = World.b(w.packed, x, z); if (pk >= .98f || World.b(w.tar, x, z) > .02f || World.b(w.ice, x, z) > .1f || World.b(w.snow, x, z) * .75f >= .05f || World.b(w.sand, x, z) >= .75f || k >= .12f + World.b(w.rock, x, z) * 1.2f + (pk > .2f && pk < .95f ? .22f : 0) + w.plane(World.P_DENS, x, z) * .35f || w.pressed(x, z) >= .02f) continue;
            put(x, w.ground(x, z), z, .7f + k, (h & 1023) * .01f, 0, KINDS * 2 + 2, (float) Math.sqrt(dd) / gr);
        }
    }
    private void upNear() { if (nearReady) return; nearBuf.clear(); nearBuf.put(nearData, 0, nearTotal * 6).flip(); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, nearVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, nearBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); if (nearTotal > 0) g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, nearTotal * 24, nearBuf); nearReady = true; }
    static final float TA = .85f, TB = 1.36f;   // where the full trees start to turn into pictures, and where the last is one, in parts of the setting
    private Meadow meadow; private boolean meadowSent; private int grassVbo; private FloatBuffer grassBuf; private final float[] press = new float[32];
    private void grassy() {
        if (meadow == null || meadow.all == 0) return; int n = meadow.all; if (grassVbo == 0) { grassVbo = GLX.gen(1); grassBuf = BufferUtils.newFloatBuffer(Meadow.MAX * 6); }
        if (!meadowSent) { grassBuf.clear(); grassBuf.put(meadow.out, 0, n * 6).flip(); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, grassVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, n * 24, grassBuf, GL20.GL_DYNAMIC_DRAW); meadowSent = true; Arrays.fill(press, 0); int k = 0; for (int i = 0; i < looks.size() && k < 32; i++) { Look o = looks.get(i); float dx = o.m[12] - cam[0], dz = o.m[14] - cam[2]; if (dx * dx + dz * dz > 45 * 45) continue; float l = (float) Math.hypot(o.m[8], o.m[10]); if (l < .3f || o.m[13] - w.base(o.m[12], o.m[14]) > 3) continue; float mid = o.v.s.zBack + o.v.s.length * .5f; press[k] = o.m[12] + o.m[8] * mid; press[k + 1] = o.m[14] + o.m[10] * mid; press[k + 4] = o.m[8] / l; press[k + 5] = o.m[10] / l; press[k + 6] = o.v.s.length * .5f; press[k + 7] = o.v.s.width * .5f; k += 8; } }
        g.glDisable(GL20.GL_CULL_FACE); common(pGrass); pGrass.tex("uBr", 5, tBr); pGrass.f("uGrass", 1); pGrass.f("uGr", meadow.full, meadow.reach, meadow.clock, 0); pGrass.tex("uFine", 6, tFine); pGrass.f("uFineP", fcx / 8f, fcz / 8f, 58, 1f / FS); pGrass.v("uCar", press, 4); Geo e = tree[KINDS];
        if (meadow.near > 0) { attr(e, grassVbo, 0); g.glDrawElementsInstanced(GL20.GL_TRIANGLES, 18, GL20.GL_UNSIGNED_INT, 0, meadow.near); draws++; tris += 6 * meadow.near; } if (n > meadow.near) { attr(e, grassVbo, meadow.near); g.glDrawElementsInstanced(GL20.GL_TRIANGLES, 12, GL20.GL_UNSIGNED_INT, 0, n - meadow.near); draws++; tris += 4 * (n - meadow.near); }
    }
    private void treesNear() {
        upNear(); g.glDisable(GL20.GL_CULL_FACE); common(pTree); pTree.tex("uBr", 5, tBr); pTree.f("uFade", q.trees * TA, q.trees * TB); float pn = q.trees * .42f;
        for (int k = 0; k < GK; k++) { int n = nearAt[k + 1] - nearAt[k]; if (n == 0) continue; boolean ug = k / 2 >= KINDS; pTree.f("uGrass", ug ? 1 : 0); pTree.f("uShape", pn * .85f, pn * 1.25f, ug ? 0 : (k & 1) == 0 ? 1 : -1); if (ug) pTree.f("uFade", 7, 13); trees(k / 2, k & 1, nearVbo, nearAt[k], n); }
    }
    private void treesFar() {
        g.glDisable(GL20.GL_CULL_FACE); common(pBill); pBill.tex("uImp", 5, tImp.color); pBill.f("uFade", q.trees * TA, q.trees * TB); float far = q.name.equals("Low") ? 600 : 1000; pBill.f("uReach", far * .93f); pBill.v("uBox", BOXU, 4); g.glBindVertexArray(treeBillVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, treeVbo);
        int n = slots(pl, rc[0], rc[2], far); Arrays.sort(slot, 0, n); for (int i = 0; i < n; ) { int a = slot[i], z = a, last = w.treeN[a]; i++; while (i < n && slot[i] == z + 1 && last > World.TCAP / 4) { z = slot[i++]; last = w.treeN[z]; } int all = (z - a) * World.TCAP + last, off = a * World.TCAP * 24;
            g.glVertexAttribPointer(4, 4, GL20.GL_FLOAT, false, 24, off); g.glVertexAttribPointer(5, 2, GL20.GL_FLOAT, false, 24, off + 16); g.glDrawArraysInstanced(GL20.GL_TRIANGLE_STRIP, 0, 4, all); draws++; tris += 2 * all; }
    }

    // ---- ground
    private void terrain(int from, int to, boolean cheap) {
        g.glEnable(GL20.GL_CULL_FACE); g.glCullFace(cheap ? GL20.GL_FRONT : GL20.GL_BACK); common(pTer); landU(pTer); pTer.tex("uFine", 6, tFine); pTer.f("uFineP", fcx / 8f, fcz / 8f, 58, 1f / FS); pTer.tex("uLug", 9, tLug); pTer.f("uLugP", lcx / 32f, lcz / 32f, 14, 1f / LS); pTer.tex("uGA", 10, ARR, tGA); pTer.tex("uGN", 11, ARR, tGN); pTer.tex("uRefl", 12, !cheap && reflOn ? refl.color : tNoise); pTer.f("uView", 1f / W, 1f / H, !cheap && reflOn ? 1 : 0); pTer.i("uQ", q.scale < 800 ? 0 : q.ao > 0 ? 2 : 1);
        if (veh != null && !cheap) { pTer.f("uBlob", body[12], body[14], veh.s.length * .5f, veh.s.width * .5f); float l = (float) Math.hypot(body[8], body[10]); float gap = Math.max(0, body[13] - w.base(body[12], body[14]) - 1.3f); pTer.f("uBlobD", body[8] / l, body[10] / l, .62f / (1 + gap * 3), 0); } else { pTer.f("uBlob", 0, 0, 1, 1); pTer.f("uBlobD", 0, 1, 0, 0); }
        gridDraw(pTer, from, to);
        g.glDisable(GL20.GL_CULL_FACE); g.glCullFace(GL20.GL_BACK);
    }
    private static final float WINR = 400;   // the land is asked for up to 448 m ahead
    private void landU(Prog p) { p.tex("uHgt", 5, tHgt); p.tex("uHgtF", 7, tHgtF); p.f("uHgtP", hMin, hRange, 0, 0); p.f("uWinQ", wcx, wcz, WINR, 0); }
    private void gridDraw(Prog pTer, int from, int to) {
        g.glBindVertexArray(terVao); float fx = veh != null ? cam[0] * .35f + body[12] * .65f : cam[0], fz = veh != null ? cam[2] * .35f + body[14] * .65f : cam[2]; int M = gridM; float base = 16f / M / 1f * .75f; base = M >= 80 ? .125f : M >= 64 ? .166667f : .25f; if (veh == null) { fx = cam[0] + camDir[0] * 6; fz = cam[2] + camDir[2] * 6; }
        for (int l = from; l < to; l++) { float c = base * (1 << l); if (c * M > 6500 && l > from) break; float sx = Math.round(fx / (2 * c)) * 2 * c, sz = Math.round(fz / (2 * c)) * 2 * c; pTer.f("uLevel", sx, sz, c, M); int off = l == from ? 0 : 64, s0 = -1, s1 = 0;
            for (int b = 0; b < 64; b++) { int k = off + b; if (blkCnt[k] == 0) continue; int[] q4 = blkBox[k]; float x0 = sx + (q4[0] - 1) * c, x1 = sx + (q4[2] + 1) * c, z0 = sz + (q4[1] - 1) * c, z1 = sz + (q4[3] + 1) * c; boolean near = x1 - x0 < 90; float mid = near ? w.coarse((x0 + x1) / 2, (z0 + z1) / 2) : 0, rg = (x1 - x0) * 1.1f + 6; if (!M4.sees(pl, x0, near ? mid - rg : hMin - 1, z0, x1, near ? mid + rg : hMin + hRange + 1, z1) || (pTer == pWater && !wetIn(x0, z0, x1, z1))) continue; if (s0 >= 0 && blkOff[k] - s1 > blkCnt[k]) { piece(s0, s1); s0 = -1; } if (s0 < 0) s0 = blkOff[k]; s1 = blkOff[k] + blkCnt[k]; }
            if (s0 >= 0) piece(s0, s1); }
    }
    private void piece(int a, int b) { g.glDrawElements(GL20.GL_TRIANGLES, b - a, GL20.GL_UNSIGNED_INT, a * 4); draws++; tris += (b - a) / 3; }
    /** 128 m squares that hold any water, with room for small bumps in the land */
    private boolean[] wetSq; private static final int WQ = World.SIZE / BL;
    private static boolean[] wetSquares(World w) { boolean[] o = new boolean[WQ * WQ]; int N = World.NC, P = World.NP, k = P / WQ; for (int z = 0; z < WQ; z++) for (int x = 0; x < WQ; x++) { boolean on = false; for (int j = z * k; j <= Math.min(P - 1, z * k + k) && !on; j++) for (int i = x * k; i <= Math.min(P - 1, x * k + k) && !on; i++) { float wl = (w.wc[j * P + i] & 0xffff) * w.waterMax / 65535f; int a = Math.min(N - 1, j * 2), b = Math.min(N - 1, i * 2); float lo = w.hMin + Math.min(Math.min(w.hc[a * N + b] & 0xffff, w.hc[Math.min(N - 1, a + 1) * N + b] & 0xffff), Math.min(w.hc[a * N + Math.min(N - 1, b + 1)] & 0xffff, w.hc[Math.min(N - 1, a + 1) * N + Math.min(N - 1, b + 1)] & 0xffff)) * w.hRange / 65535f; if (w.cp[World.P_ICE][j * P + i] != 0) lo = Math.max(lo, w.lakeY); on = wl > lo - 2.2f; } o[z * WQ + x] = on; } return o; }
    private boolean wetIn(float x0, float z0, float x1, float z1) { int a = Math.max(0, Math.min(WQ - 1, (int) (x0 / BL))), b = Math.max(0, Math.min(WQ - 1, (int) (x1 / BL))), c = Math.max(0, Math.min(WQ - 1, (int) (z0 / BL))), d = Math.max(0, Math.min(WQ - 1, (int) (z1 / BL))); for (int z = c; z <= d; z++) for (int x = a; x <= b; x++) if (wetSq[z * WQ + x]) return true; return false; }
    private void sky() { g.glDepthFunc(GL20.GL_LEQUAL); g.glDepthMask(false); common(pSky); skyU(pSky); pSky.m("uIVP", rvp == vp ? ivp : M4.inv(rvp)); g.glDisable(GL20.GL_CULL_FACE); g.glBindVertexArray(emptyVao); tri(); g.glDepthMask(true); g.glDepthFunc(GL20.GL_LESS); }

    // ---- the lake (or the pond) as a mirror
    private boolean reflOn;
    private void mirror() {
        float lx = w.lakeX - cam[0], lz = w.lakeZ - cam[2]; if (lx * lx / (1000f * 1000) + lz * lz / (800f * 800) > 1 || !M4.sees(pl, w.lakeX - 620, w.lakeY - 1, w.lakeZ - 420, w.lakeX + 620, w.lakeY + 1, w.lakeZ + 420)) return;
        float y = w.lakeY; if (cam[1] < y + .05f) return; float[] R = M4.id(); R[5] = -1; R[13] = 2 * y; float[] keepPl = pl; rvp = M4.mul(vp, R); rc = new float[]{cam[0], 2 * y - cam[1], cam[2]}; pl = M4.planes(rvp); clip[0] = y - .03f; clip[1] = 1; clip[2] = 1; refl.bind(); g.glDepthMask(true); g.glClear(GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_COLOR_BUFFER_BIT);
        vehicles(); props(); upNear(); treesNear(); grassy(); treesFar(); terrain(3, 10, true); sky(); GLX.drop(GL20.GL_DEPTH_ATTACHMENT, 0); g.glActiveTexture(GL20.GL_TEXTURE0); g.glBindTexture(TEX, refl.color); g.glGenerateMipmap(TEX); pl = keepPl; rvp = vp; rc = cam; clip[1] = 0; reflOn = true;
    }

    // ---- truck, cabin, rocks
    private void modelU(Prog p) { common(p); p.tex("uGA", 10, ARR, tGA); p.tex("uGN", 11, ARR, tGN); p.tex("uBd", 14, ARR, tBd); coat(p, paint); p.f("uMask", 1); p.f("uInMap", 1); p.f("uTurn", 0); p.f("uGlass", 0); p.f("uDirt", 0, 0, 0, 0); p.f("uDust", 0, 0, 0, 0); p.f("uLampOn", 0, 0, 0, 0); p.f("uBar", 0); p.f("uArch", 0, 0, 0, .1f); ground(p, null); }
    /** light coming off the ground beside a vehicle, for the lower half of its reflections */
    private void ground(Prog p, Look k) { float s = k == null ? snowHere : Math.min(1, w.plane(World.P_SNOW, k.m[12], k.m[14]) * 1.6f), up = Math.max(0, env.sun[1]) * .32f * (1 - .9f * env.storm); for (int i = 0; i < 3; i++) gnd[i] = Math.max(0, sh[i] * .282095f + sh[3 + i] * .488603f + up * env.sunCol[i]) * (GND[i] + (SNW[i] - GND[i]) * s); p.f("uGround", gnd[0], gnd[1], gnd[2]); }
    private final float[] gnd = new float[3]; private static final float[] GND = {.16f, .132f, .098f}, SNW = {.62f, .66f, .72f};
    /** one vehicle to draw: where it is, its colour and how dirty */
    static final class Look { Vehicle v; float[] m = M4.id(), paint; float mud, snow, wet; boolean lamps, bar, brake, rev; String load; float lx, ly, lz; }
    Plate number;   // the number plate on the player's vehicle
    final ArrayList<Look> looks = new ArrayList<Look>();
    private void vehicles() {
        g.glEnable(GL20.GL_CULL_FACE); g.glCullFace(rvp == vp ? GL20.GL_BACK : GL20.GL_FRONT);
        for (Look k : looks) { boolean own = k.v == veh; float dx = k.m[12] - cam[0], dz = k.m[14] - cam[2]; if (dx * dx + dz * dz > 380 * 380 || !M4.sees(pl, k.m[12] - 5, k.m[13] - 3, k.m[14] - 5, k.m[12] + 5, k.m[13] + 4, k.m[14] + 5)) continue; Prog p = own ? pModel : pInst; modelU(p); coat(p, k.paint); p.f("uMask", own || (veh != null && veh.trailer == k.v) ? 0 : 1); p.f("uInMap", .6f); float lit = 1 / env.exposure; p.f("uLampOn", k.lamps ? lit : 0, k.brake ? lit : 0, k.lamps ? lit : 0, k.rev ? lit : 0); p.f("uBar", k.lamps && k.bar ? lit : 0); dress(p, k); parts(p, k); }
        g.glDisable(GL20.GL_CULL_FACE);
    }
    /** window panes, after everything behind them; far away they are solid and the cabin is not drawn */
    private void glass() {
        g.glEnable(GL20.GL_BLEND); g.glBlendFuncSeparate(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ZERO, GL20.GL_ONE); g.glEnable(GL20.GL_DEPTH_TEST); g.glDepthMask(false); g.glEnable(GL20.GL_CULL_FACE);
        for (Look k : looks) { Geo pane = models.get(k.v.s.id + ".glass"); float d = far(k); if (pane == null || d > FINE || !M4.sees(pl, k.m[12] - 5, k.m[13] - 3, k.m[14] - 5, k.m[12] + 5, k.m[13] + 4, k.m[14] + 5)) continue; Prog p = k.v == veh ? pModel : pInst; modelU(p); p.f("uInMap", .6f); p.f("uDirt", k.mud, k.snow, k.wet, 0); dusty(p, k); dress(p, k); p.f("uGlass", Math.min(1, (FINE - d) / 8)); p.m("uM", k.m); g.glCullFace(inside(k) ? GL20.GL_FRONT : GL20.GL_BACK); draw(pane); p.f("uGlass", 0); }
        g.glCullFace(GL20.GL_BACK); g.glDisable(GL20.GL_CULL_FACE); g.glDepthMask(true); g.glDisable(GL20.GL_BLEND);
    }
    private void dress(Prog p, Look k) { Spec s = k.v.s; ground(p, k); p.f("uArch", s.zFront, s.zRear(), s.hubY, s.R); }   // what the shader needs to know about this one
    private static final float FINE = 40;   // metres up to which cabins and small parts are drawn
    private float far(Look k) { float x = k.m[12] - cam[0], y = k.m[13] - cam[1], z = k.m[14] - cam[2]; return (float) Math.sqrt(x * x + y * y + z * z) * (float) Math.tan(Math.toRadians(fov / 2)) * 1.9f; }
    /** is the camera in this vehicle's cabin */
    private boolean inside(Look k) { float[] m = k.m; float x = cam[0] - m[12], y = cam[1] - m[13], z = cam[2] - m[14]; Spec s = k.v.s; return Math.abs(x * m[0] + y * m[1] + z * m[2]) < s.width * .44f && Math.abs(x * m[4] + y * m[5] + z * m[6]) < 1.05f && Math.abs(x * m[8] + y * m[9] + z * m[10]) < s.length * .4f; }
    private void drawAll(Prog p) { for (Look k : looks) { float dx = k.m[12] - cam[0], dz = k.m[14] - cam[2]; if (dx * dx + dz * dz < 60 * 60) parts(p, k); } }
    private void parts(Prog p, Look k) {
        Vehicle v = k.v; Spec s = v.s; float[] body = k.m; p.f("uTurn", 0); p.f("uDirt", k.mud, k.snow, k.wet, 0); dusty(p, k); p.m("uM", body); draw(models.get(s.id + ".body")); if (s.snorkel) extra(s, ".snork"); if (s.bigWinch) extra(s, ".winch"); if (s.plate) extra(s, ".guard"); if (number != null && p != pDep && v == veh && far(k) < FINE) { Geo n = number.model(s.id); if (n != null) { g.glEnable(GL20.GL_POLYGON_OFFSET_FILL); g.glPolygonOffset(-1, -6); draw(n); g.glDisable(GL20.GL_POLYGON_OFFSET_FILL); } } if (p != pDep) { Geo pane = models.get(s.id + ".glass"); if (pane != null) { if (rvp == vp && far(k) < FINE) { draw(models.get(s.id + ".fine")); p.m("uM", M4.mul(body, M4.mul(M4.trans(s.helm[0], s.helm[1], s.helm[2]), M4.mul(M4.rx(-1.05f), M4.ry(v.steer * 5))))); draw(models.get("helm")); p.m("uM", body); } else draw(pane); } } if (k.load != null) { p.m("uM", M4.mul(body, M4.trans(k.lx, k.ly, k.lz))); draw(models.get(k.load)); }
        p.f("uTurn", .55f); p.f("uDirt", k.mud * 1.1f, k.snow * .9f, k.wet, 0);
        for (int a = 0; a < 2; a++) { int i = a * 2; float z = a == 0 ? s.zFront : s.zRear(), l = v.sus[i], r = v.sus[i + 1]; float roll = (float) Math.atan2(l - r, s.track); p.m("uM", M4.mul(body, M4.mul(M4.trans(0, s.hubY + (l + r) / 2, z), M4.rz(roll)))); draw(models.get(s.id + (a == 0 ? ".axleF" : ".axleR"))); }
        for (int i = 0; i < 4; i++) { boolean left = (i & 1) == 0, f = i < 2; float x = left ? s.track / 2 : -s.track / 2, z = f ? s.zFront : s.zRear(); float roll = (float) Math.atan2(v.sus[i & 2] - v.sus[i | 1], s.track); float[] m = M4.mul(M4.trans(x, s.hubY + v.sus[i], z), M4.rz(roll)); if (f) m = M4.mul(m, M4.ry(v.steer)); m = M4.mul(m, M4.rx(v.roll[i])); if (left) m = M4.mul(m, M4.ry((float) Math.PI)); p.m("uM", M4.mul(body, m)); Geo mt = s.mudTyres ? models.get(s.id + ".mud") : null; draw(mt != null ? mt : models.get(s.id + ".wheel")); }
    }
    /** a part from the workshop that shows on the vehicle */
    private void extra(Spec s, String part) { Geo e = models.get(s.id + part); if (e != null) draw(e); }
    private static void coat(Prog p, float[] c) { p.f("uPaint", c[0], c[1], c[2], c.length > 3 ? c[3] : 0); }   // the fourth number: 1 metallic, 2 white roof
    /** buildings and other fixed things: model name, x, y, z, turn */
    static final class Prop { /** plain version for afar, or null */ String lo; String model; float x, y, z, yaw, far; float[] m; boolean snow; Prop(String n, float x, float y, float z, float yaw, float far, boolean snow) { model = n; if (n.startsWith("tw_") && !Places.small(n) && !n.equals("tw_van") && !n.equals("tw_fire")) lo = n + ".lo"; this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.far = far; this.snow = snow; m = M4.mul(M4.trans(x, y, z), M4.ry(yaw)); } }
    final ArrayList<Prop> things = new ArrayList<Prop>();
    private final float[] rising = new float[16];
    private void sites(Prog p, float[] m) { p.use(); if (m != null) { p.m("uVP", m); M4.planes(m, pt); } for (Prop t : things) { float dx = t.x - cam[0], dz = t.z - cam[2]; if (dx * dx + dz * dz > t.far * t.far) continue; if (!M4.sees(m == null ? pl : pt, t.x - 11, t.y - 1, t.z - 11, t.x + 11, t.y + 30, t.z + 11)) continue; p.f("uNoSnow", t.snow ? 0 : 1); float up = (1 - (float) Math.sqrt(dx * dx + dz * dz) / t.far) / .22f; if (up < 1 && m == null) { System.arraycopy(t.m, 0, rising, 0, 16); up = up * up * (3 - 2 * up); rising[4] *= up; rising[5] *= up; rising[6] *= up; p.m("uM", rising); } else p.m("uM", t.m); float nr = m != null ? 38 : q.scale < 800 ? 60 : 90; Geo e = models.get(t.lo != null && dx * dx + dz * dz > nr * nr ? t.lo : t.model); if (e != null) draw(e); } }
    /** fences, crops and other small things, all of one kind in a single call */ private Yards yards; private int yardVbo;
    private void yards(Prog p, float[] m, float reach) {
        if (yards == null) { yards = new Yards(things); yardVbo = GLX.gen(1); } float far = m == null ? (q.scale < 800 ? .65f : 1) : Math.min(reach, 60); int n = yards.pick(m == null ? pl : M4.planes(m, pt), cam, far, m != null); if (n == 0) return;
        g.glBindBuffer(GL20.GL_ARRAY_BUFFER, yardVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, n * 24, yards.buf, GL20.GL_DYNAMIC_DRAW); g.glDisable(GL20.GL_CULL_FACE); if (m == null) { modelU(p); p.f("uNoSnow", 1); p.f("uInMap", .5f); p.f("uDirt", .12f, 0, 0, 0); } else { p.use(); p.m("uVP", m); } p.f("uFat", cam[0], cam[1], cam[2], 1);
        for (int k = 0; k < yards.kinds; k++) { int c = yards.first[k + 1] - yards.first[k]; Geo e = c == 0 ? null : models.get(yards.name[k]); if (e == null) continue; g.glBindVertexArray(e.vao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, yardVbo); vattr(4, 4, 24, yards.first[k] * 24, 1); vattr(5, 2, 24, yards.first[k] * 24 + 16, 1); g.glDrawElementsInstanced(GL20.GL_TRIANGLES, e.count, GL20.GL_UNSIGNED_INT, 0, c); draws++; tris += e.count / 3 * c; }
    }
    private void props() { g.glEnable(GL20.GL_CULL_FACE); g.glCullFace(rvp == vp ? GL20.GL_BACK : GL20.GL_FRONT); modelU(pInst); sites(pInst, null); for (float[] f : flags) { float dx = f[0] - cam[0], dz = f[1] - cam[2]; if (dx * dx + dz * dz > 400 * 400) continue; pInst.f("uNoSnow", 1); pInst.m("uM", M4.mul(M4.trans(f[0], w.wild(f[0], f[1]), f[1]), M4.ry((float) Math.sin(time * 1.3f) * .15f))); draw(models.get("flag")); } modelU(pRock); rocks(pRock, null, false); g.glDisable(GL20.GL_CULL_FACE); }
    private static final int RMAX = 1400; private final int[] rIdx = new int[RMAX], rFill = new int[ROCKS * 2]; private final byte[] rGrp = new byte[RMAX]; private final float[] rOut = new float[RMAX * 6];
    private void rocks(Prog p, float[] m, boolean depth) {
        float R = depth ? 55 : 230, near = depth ? 14 : q.scale > 1000 ? 60 : 38; float[] fr = m != null ? M4.planes(m, pt) : pl; int n = 0, c = Math.round(w.cx / BL), d = Math.round(w.cz / BL); int[] cnt = rockN, off = rockAt; Arrays.fill(cnt, 0);
        for (int bz = d - 3; bz < d + 3; bz++) for (int bx = c - 3; bx < c + 3; bx++) { int q = (bz & World.TB - 1) * World.TB + (bx & World.TB - 1); if (w.tHave[q] != key(bx, bz)) continue; int b = q * World.RCAP; for (int i = b; i < b + w.rockN[q] && n < RMAX; i++) { int k = i * 5; float x = w.rocks[k], z = w.rocks[k + 1], s = w.rocks[k + 2], y = w.rockY[i], dx = x - cam[0], dz = z - cam[2], dd = dx * dx + dz * dz; if (dd > R * R * Math.min(1, s * s) || !M4.sees(fr, x - s, y - s, z - s, x + s, y + s, z + s)) continue; int g = (int) w.rocks[k + 4] * 2 + (dd > near * near * Math.max(.3f, s * s) ? 1 : 0); cnt[g]++; rIdx[n] = i; rGrp[n++] = (byte) g; } }
        if (n == 0) return; int at = 0; for (int v = 0; v < ROCKS * 2; v++) { off[v] = rFill[v] = at; at += cnt[v]; } for (int j = 0; j < n; j++) { int i = rIdx[j], k = i * 5, o = rFill[rGrp[j]]++ * 6; rOut[o] = w.rocks[k]; rOut[o + 1] = w.rockY[i]; rOut[o + 2] = w.rocks[k + 1]; float rs = w.rocks[k + 2]; if (!depth) { float rx = rOut[o] - cam[0], rz = rOut[o + 2] - cam[2], e = (1 - (float) Math.sqrt(rx * rx + rz * rz) / (R * Math.min(1, rs))) / .4f; rs *= e >= 1 ? 1 : e < 0 ? 0 : e * e * (3 - 2 * e); } rOut[o + 3] = rs; rOut[o + 4] = w.rocks[k + 3]; rOut[o + 5] = i % 7; }
        rockBuf.clear(); rockBuf.put(rOut, 0, n * 6).flip(); p.use(); if (m != null) p.m("uVP", m); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, rockVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, rockBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, n * 24, rockBuf);
        for (int v = 0; v < ROCKS * 2; v++) { if (cnt[v] == 0) continue; Geo r = models.get("rock" + v / 2 + ((v & 1) == 1 ? ".lo" : "")); g.glBindVertexArray(r.vao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, rockVbo); vattr(4, 4, 24, off[v] * 24, 1); vattr(5, 2, 24, off[v] * 24 + 16, 1); g.glDrawElementsInstanced(GL20.GL_TRIANGLES, r.count, GL20.GL_UNSIGNED_INT, 0, cnt[v]); draws++; tris += r.count / 3 * cnt[v]; }
    }

    // ---- lamps, poles, rails and signs along the roads
    static final int SMAX = 5200; private FloatBuffer roadBuf; private int roadVbo, signVao, signVbo; private FloatBuffer signBuf; private final int[] pick = new int[SMAX], rn = new int[Roadside.KINDS + 1]; final float[] lit = new float[24]; float litOn; Ui ui; int roadDraws, roadTris;
    /** street lamps come on as it gets dark: at dusk, at night, and under a heavy storm */
    private void lights() { litOn = env.name.equals("Day") ? Math.max(0, env.storm - .6f) * 2.4f : env.name.equals("Dusk") ? 1.2f : 1.1f; if (litOn > 0) w.side.lights(cam[0] + camDir[0] * 22, cam[2] + camDir[2] * 22, lit, q.scale < 800 ? 3 : 6); }
    private void roadside(Prog p, float[] m, float reach) {
        yards(p, m, reach);
        Roadside s = w.side; if (roadVbo == 0) { roadBuf = BufferUtils.newFloatBuffer(SMAX * 6); roadVbo = GLX.gen(1); } float[] fr = m == null ? pl : M4.planes(m, pt); int n = 0, cn = Roadside.CN; float far = m == null ? 1500 : reach, less = q.scale < 800 ? .7f : 1; Arrays.fill(rn, 0);
        for (int cz = Math.max(0, (int) ((cam[2] - far) / 128)); cz <= Math.min(cn - 1, (int) ((cam[2] + far) / 128)); cz++) for (int cx = Math.max(0, (int) ((cam[0] - far) / 128)); cx <= Math.min(cn - 1, (int) ((cam[0] + far) / 128)); cx++) { int c = cz * cn + cx, a = s.first[c], e = s.first[c + 1]; if (a == e || !M4.sees(fr, cx * 128 - 6, s.lo[c], cz * 128 - 6, cx * 128 + 134, s.hi[c], cz * 128 + 134)) continue; float ex = Math.max(0, Math.abs(cx * 128 + 64 - cam[0]) - 64), ez = Math.max(0, Math.abs(cz * 128 + 64 - cam[2]) - 64), cd = ex * ex + ez * ez;
            for (int i = a; i < e && n < SMAX; i++) { int k = s.kind[i]; float f = Math.min(far, Roadside.FAR[k] * less); if (cd > f * f || m != null && (k == Roadside.WIRE || k == Roadside.WIREH || k == Roadside.DELIN)) continue; float x = s.at[i * 6], y = s.at[i * 6 + 1], z = s.at[i * 6 + 2], dx = x - cam[0], dz = z - cam[2]; if (dx * dx + dz * dz > f * f) continue; float r = k == Roadside.WIRE ? 50 : k == Roadside.WIREH ? 175 : k == Roadside.PYLON ? 6 : k >= Roadside.DECK ? 11 : 4; if (!M4.sees(fr, x - r, y - (k == Roadside.PIER ? 14 : 5), z - r, x + r, y + (k == Roadside.PYLON || k == Roadside.WIREH ? 45 : 11), z + r)) continue; pick[n++] = i; rn[k + 1]++; } }
        if (n == 0) return; for (int k = 0; k < Roadside.KINDS; k++) rn[k + 1] += rn[k]; if (slotR.length < n) slotR = new int[SMAX]; System.arraycopy(rn, 0, fillR, 0, rn.length); for (int i = 0; i < n; i++) slotR[fillR[s.kind[pick[i]]]++] = pick[i]; roadBuf.clear(); for (int i = 0; i < n; i++) { int j = slotR[i] * 6; roadBuf.put(s.at, j, 6); if (m == null) { int kd = s.kind[slotR[i]]; float f = Roadside.FAR[kd] * less, x = s.at[j] - cam[0], z = s.at[j + 2] - cam[2], e = ((float) Math.sqrt(x * x + z * z) / f - .72f) / .28f; if (e > 0 && Roadside.TALL[kd] > 0) roadBuf.put(roadBuf.position() - 5, s.at[j + 1] - Roadside.TALL[kd] * e * e * (3 - 2 * e)); } } roadBuf.flip(); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, roadVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, n * 24, roadBuf, GL20.GL_DYNAMIC_DRAW);
        g.glDisable(GL20.GL_CULL_FACE); if (m == null) { modelU(p); p.f("uNoSnow", 1); p.f("uInMap", .5f); p.f("uDirt", .12f, 0, 0, 0); } else { p.use(); p.m("uVP", m); } int d0 = draws, t0 = tris;
        for (int k = 0; k < Roadside.KINDS; k++) { int c = rn[k + 1] - rn[k]; Geo e = c == 0 ? null : models.get(Roadside.MODEL[k]); if (e == null) continue; boolean wire = k == Roadside.WIRE || k == Roadside.WIREH; p.f("uFat", cam[0], cam[1], cam[2], wire ? -.38f * 2 * (float) Math.tan(Math.toRadians(fov / 2)) / H : 1); g.glBindVertexArray(e.vao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, roadVbo); vattr(4, 4, 24, rn[k] * 24, 1); vattr(5, 2, 24, rn[k] * 24 + 16, 1); g.glDrawElementsInstanced(GL20.GL_TRIANGLES, e.count, GL20.GL_UNSIGNED_INT, 0, c); draws++; tris += e.count / 3 * c; }
        if (m == null) { roadDraws = draws - d0; roadTris = tris - t0; }
    }
    private int[] slotR = new int[SMAX]; private final int[] fillR = new int[Roadside.KINDS + 1];
    /** the writing on signs close enough to read, all in one draw */
    private void signs() {
        if (pSign == null || ui == null) return; if (signVao == 0) { signBuf = BufferUtils.newFloatBuffer(5 * 6 * 900); signVao = GLX.gen(3); signVbo = GLX.gen(1); g.glBindVertexArray(signVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, signVbo); g.glBufferData(GL20.GL_ARRAY_BUFFER, signBuf.capacity() * 4, null, GL20.GL_DYNAMIC_DRAW); vattr(0, 3, 20, 0, 0); vattr(1, 2, 20, 12, 0); }
        signBuf.clear(); int n = 0; for (Roadside.Text t : w.side.texts) { float dx = t.x - cam[0], dz = t.z - cam[2], s = (float) Math.sin(t.yaw), c = (float) Math.cos(t.yaw), R = t.size > .3f ? 190 : 60; if (dx * dx + dz * dz > R * R || dx * s + dz * c < 0 || !M4.sees(pl, t.x - 2, t.y - 2, t.z - 2, t.x + 2, t.y + 1, t.z + 2)) continue; boolean big = t.line.length > 1 || t.line[0].indexOf('\t') >= 0; float size = t.size * (t.line.length > 2 ? .92f : 1), y = t.y;
            for (String l : t.line) { int tab = l.indexOf('\t'); if (tab < 0) n += word(l, t, 0, y, size, 0, s, c, n); else { float wide = ui.width(l.substring(0, tab), 40) / 40 * size, room = 2.25f, z = Math.min(1, room / wide); n += word(l.substring(0, tab), t, -1.72f, y - size * (1 - z) * .5f, size * z, -1, s, c, n); n += word(l.substring(tab + 1), t, 1.72f, y - size * .12f, size * .74f, 1, s, c, n); } y -= size * 1.12f; } }
        if (n == 0) return; signBuf.flip(); g.glBindVertexArray(signVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, signVbo); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, signBuf.remaining() * 4, signBuf); g.glEnable(GL20.GL_BLEND); g.glBlendFuncSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ZERO, GL20.GL_ONE); g.glDepthMask(false); g.glDisable(GL20.GL_CULL_FACE); g.glEnable(GL20.GL_POLYGON_OFFSET_FILL); g.glPolygonOffset(-2, -4); common(pSign); pSign.tex("uImp", 5, ui.letters()); g.glDrawArrays(GL20.GL_TRIANGLES, 0, n); draws++; tris += n / 3; g.glDisable(GL20.GL_POLYGON_OFFSET_FILL); g.glDepthMask(true); g.glDisable(GL20.GL_BLEND);
    }
    private int word(String l, Roadside.Text t, float x, float y, float size, int align, float s, float c, int have) {
        Ui.Face f = ui.big; float k = size / f.size; int n = 0; if (align >= 0) { float wd = 0; for (int i = 0; i < l.length(); i++) { float[] q = f.g[l.charAt(i) & 255]; if (q != null) wd += q[6] * k; } x -= align == 0 ? wd / 2 : wd; }
        for (int i = 0; i < l.length() && have + n < 5380; i++) { float[] q = f.g[l.charAt(i) & 255]; if (q == null) continue; float x0 = x + q[4] * k, x1 = x0 + q[2] * k, y0 = y - q[5] * k, y1 = y0 - q[3] * k; for (int v = 0; v < 6; v++) { boolean r = v == 1 || v == 2 || v == 4, d = v == 2 || v > 3; float a = r ? x1 : x0; signBuf.put(t.x - c * a).put(d ? y1 : y0).put(t.z + s * a).put((r ? q[0] + q[2] : q[0]) / 1024f).put((d ? q[1] + q[3] : q[1]) / 1024f); } n += 6; x += q[6] * k; } return n;
    }

    // ---- see-through things
    final float[] wake = new float[16];
    private void water() {
        if (pWater == null) return;
        g.glEnable(GL20.GL_BLEND); g.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); g.glDepthMask(false); g.glColorMask(true, true, true, false); common(pWater); landU(pWater); pWater.tex("uWL", 8, tWL); pWater.f("uWMax", w.waterMax); pWater.tex("uFine", 6, tFine); pWater.f("uFineP", fcx / 8f, fcz / 8f, 58, 1f / FS); pWater.v("uWake", wake, 4); g.glDisable(GL20.GL_CULL_FACE); gridDraw(pWater, 2, 10); g.glDepthMask(true); g.glDisable(GL20.GL_BLEND); g.glColorMask(true, true, true, true);
    }
    private void rope() {
        if (pRope == null || veh == null || !veh.winchOn) return; float z = veh.ropeZ(), ax = body[12] + body[8] * z - body[4] * .05f, ay = body[13] + body[9] * z - body[5] * .05f, az = body[14] + body[10] * z - body[6] * .05f, bx = veh.ax, by = veh.ay, bz = veh.az, sag = Math.max(0, veh.ropeL - veh.ropeNow) * .5f + .06f / (1 + veh.ropeF / 2000); int n = 24; ropeBuf.clear(); float r = .013f; float lx = bz - az, lz = ax - bx, l = (float) Math.sqrt(lx * lx + lz * lz) + 1e-5f; lx /= l; lz /= l; float[] P = new float[(n + 1) * 3]; for (int i = 0; i <= n; i++) { float t = i / (float) n; P[i * 3] = ax + (bx - ax) * t; P[i * 3 + 1] = Math.max(w.base(ax + (bx - ax) * t, az + (bz - az) * t) + .05f, ay + (by - ay) * t - sag * 4 * t * (1 - t)); P[i * 3 + 2] = az + (bz - az) * t; }
        for (int i = 0; i < n; i++) for (int s = 0; s < 3; s++) { double a0 = s * 2.0944, a1 = a0 + 2.0944; float c0 = (float) Math.cos(a0) * r, s0 = (float) Math.sin(a0) * r, c1 = (float) Math.cos(a1) * r, s1 = (float) Math.sin(a1) * r; int a = i * 3, b = a + 3; float[] v = {P[a] + lx * c0, P[a + 1] + s0, P[a + 2] + lz * c0, P[b] + lx * c0, P[b + 1] + s0, P[b + 2] + lz * c0, P[a] + lx * c1, P[a + 1] + s1, P[a + 2] + lz * c1, P[b] + lx * c1, P[b + 1] + s1, P[b + 2] + lz * c1}; for (int k : new int[]{0, 1, 2, 2, 1, 3}) ropeBuf.put(v, k * 3, 3); }
        ropeBuf.flip(); g.glBindVertexArray(ropeVao); g.glBindBuffer(GL20.GL_ARRAY_BUFFER, ropeVbo); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, ropeBuf.remaining() * 4, ropeBuf); common(pRope); pRope.f("uCol", .75f, .30f, .05f, 1); g.glDrawArrays(GL20.GL_TRIANGLES, 0, n * 18); draws++;
    }
    private void particles() {
        if (parts != null) parts.most = q.grass > 2000 ? 200 : q.grass > 0 ? 110 : 0; if (pPart == null || parts == null || parts.n == 0) return; float[] a = parts.a; partBuf.clear(); for (int i = 0; i < parts.n; i++) { int k = i * Particles.SZ; float life = a[k + 8] / a[k + 9]; boolean solid = a[k + 14] == 1; float al = a[k + 13] * (solid ? 1 : Math.min(1, life * 1.6f) * Math.min(1, (1 - life) * 9 + .25f)); float st = solid ? .022f : 0; partBuf.put(a[k]).put(a[k + 1]).put(a[k + 2]).put(a[k + 6]).put(solid ? a[k + 3] * st : a[k + 15]).put(solid ? a[k + 4] * st : a[k + 16]).put(solid ? a[k + 5] * st : a[k + 17]).put(al).put(a[k + 10]).put(a[k + 11]).put(a[k + 12]).put(a[k + 14]); } partBuf.flip();
        g.glBindBuffer(GL20.GL_ARRAY_BUFFER, partVbo); g.glBufferSubData(GL20.GL_ARRAY_BUFFER, 0, partBuf.remaining() * 4, partBuf); g.glEnable(GL20.GL_BLEND); g.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); g.glDepthMask(false); g.glColorMask(true, true, true, false); common(pPart); axes(pPart); g.glBindVertexArray(partVao); g.glDrawArraysInstanced(GL20.GL_TRIANGLE_STRIP, 0, 4, parts.n); draws++; g.glDepthMask(true); g.glDisable(GL20.GL_BLEND); g.glColorMask(true, true, true, true);
    }
    private void axes(Prog p) { float rx = -camDir[2], rz = camDir[0], l = (float) Math.sqrt(rx * rx + rz * rz) + 1e-5f; rx /= l; rz /= l; p.f("uRt", rx, 0, rz); p.f("uUp", -rz * camDir[1], rz * camDir[0] - rx * camDir[2], rx * camDir[1]); }
    final float[] camVel = new float[3];
    private void rainfall() { float a = rain * (1 - snowHere); if (pFlake == null || a < .03f) return; int n = (int) ((q.flakes < 100 ? 500 : q.flakes * 2.2f) * Math.min(1, a * 1.1f)); g.glEnable(GL20.GL_BLEND); g.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); g.glDepthMask(false); g.glColorMask(true, true, true, false); common(pFlake); axes(pFlake); pFlake.f("uRain", 1f); pFlake.f("uVel", camVel[0], camVel[1], camVel[2]); pFlake.f("uAmt", .34f + .16f * a); g.glBindVertexArray(flakeVao); g.glDrawArraysInstanced(GL20.GL_TRIANGLE_STRIP, 0, 4, n); draws++; g.glDepthMask(true); g.glDisable(GL20.GL_BLEND); g.glColorMask(true, true, true, true); }
    private void flakes() { if (pFlake == null || env.flakes * snowHere <= .05f) return; g.glEnable(GL20.GL_BLEND); g.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); g.glDepthMask(false); g.glColorMask(true, true, true, false); common(pFlake); axes(pFlake); pFlake.f("uVel", noMotion ? 0 : camVel[0], noMotion ? 0 : camVel[1], noMotion ? 0 : camVel[2]); pFlake.f("uRain", -1.1f * env.storm); pFlake.f("uAmt", (.75f + 1.1f * env.storm) * env.flakes * snowHere); g.glBindVertexArray(flakeVao); g.glDrawArraysInstanced(GL20.GL_TRIANGLE_STRIP, 0, 4, (int) (q.flakes * Math.min(1, .55f * env.flakes) * (1 + 2.2f * env.storm))); draws++; g.glDepthMask(true); g.glDisable(GL20.GL_BLEND); g.glColorMask(true, true, true, true); }
}

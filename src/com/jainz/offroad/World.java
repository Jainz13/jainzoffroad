package com.jainz.offroad;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

/**
 * The country. A coarse map of the whole island stays in memory; the 1 m land around the player is made
 * from it in 128 m pieces on a second thread, and slides along as the player drives. On top lies a
 * 12.5 cm layer near the wheels that snow, sand and mud are pressed into.
 * Pure Java, no graphics, so it can be tested alone.
 */
public final class World {
    public static final int NC = 2048, NP = 1024, C = 4, SIZE = NC * C;   // coarse heights (4 m), ground planes (8 m), metres across
    public static final int WN = 1024, WM = WN - 1, BL = 128, BW = 8;      // detailed window: metres, mask, block size, blocks across
    public static final int N = SIZE;
    public static final int FINE = 8, TS = 128; static final int TN = SIZE / 16; static final float Q = 1f / 8000f;

    // whole island
    public short[] hc; public float hMin, hRange, waterMax; public short[] wc; public byte[][] cp;   // cp: snow mud rock ice wet sand grass dens ao sun
    public static final int P_SNOW = 0, P_MUD = 1, P_ROCK = 2, P_ICE = 3, P_WET = 4, P_SAND = 5, P_GRASS = 6, P_DENS = 7, P_AO = 8, P_SUN = 9;
    public float lakeY, lakeX, lakeZ, scale;
    public float[][] roads; public int[] roadKind;                         // x,z,y per point; 0 sealed, 1 gravel, 2 trail, 3 highway, 4 side track
    static final float[] HW = {3.7f, 2.9f, 2.2f, 8f, 1.5f}, BIAS = {0, .8f, 1.6f, -4.3f, 1.9f};   // half widths; where two roads meet the lower distance plus bias wins
    static boolean paved(int k) { return k == 0 || k == 3; } static boolean rutted(int k) { return k == 2 || k == 4; }
    /** metres along each road up to each point; bridges per road: from, to (metres along), level of the ground below */
    public float[][] run; public float[][][] bridge; public Roadside side;
    public static final class Site { public String name; public float x, z, y; public int kind; }
    public Site[] sites;
    private static final int SC = 64, SN = SIZE / SC; private int[][] segCell = new int[SN * SN][];   // road pieces by 64 m square, packed road<<16|index

    // detailed window, addressed with wrap-around
    public final float[] h = new float[WN * WN];
    public final byte[] snow = new byte[WN * WN], mud = new byte[WN * WN], rock = new byte[WN * WN], packed = new byte[WN * WN], ice = new byte[WN * WN], ao = new byte[WN * WN], sun = new byte[WN * WN], thaw = new byte[WN * WN], sand = new byte[WN * WN], grass = new byte[WN * WN], tar = new byte[WN * WN];
    final int[] have = new int[BW * BW]; public volatile float cx = -1e6f, cz = -1e6f;
    public static final class Block { int bx, bz; final float[] h = new float[BL * BL]; final byte[][] p = new byte[11][BL * BL]; final byte[] g = new byte[BL * BL * 16]; float[] low; /* what is drawn where a bridge spans the ground */ }
    final ConcurrentLinkedQueue<Block> done = new ConcurrentLinkedQueue<Block>(), spare = new ConcurrentLinkedQueue<Block>(); private final ConcurrentHashMap<Integer, Boolean> asked = new ConcurrentHashMap<Integer, Boolean>(); private ThreadPoolExecutor pool;

    // trees and boulders, 16 x 16 blocks around the player
    public static final int TB = 16, TCAP = 700, RCAP = 64;
    public final float[] trees = new float[TB * TB * TCAP * 6]; public final int[] treeN = new int[TB * TB]; final int[] tHave = new int[TB * TB]; public final float[] tLo = new float[TB * TB], tHi = new float[TB * TB]; // x,z,scale,yaw,type,y
    public final float[] rocks = new float[TB * TB * RCAP * 5]; public final int[] rockN = new int[TB * TB]; public final float[] rockY = new float[TB * TB * RCAP];
    static final class Scatter { int bx, bz, n, rn; float[] t = new float[TCAP * 6], r = new float[RCAP * 5], ry = new float[RCAP]; }
    final ConcurrentLinkedQueue<Scatter> tDone = new ConcurrentLinkedQueue<Scatter>();
    static final int GC = TB * BL / 8; final int[][] treeCell = new int[GC * GC][], rockCell = new int[GC * GC][];

    /** posts and walls of buildings: x, z, radius */
    public final ArrayList<float[]> solids = new ArrayList<float[]>();

    // ---- fine layer
    static final class Tile { short[] det = new short[TS * TS]; short[] comp = new short[TS * TS]; byte[] churn = new byte[TS * TS]; boolean used; int stamp; }
    final Tile[] tiles = new Tile[TN * TN];
    private int tileCount, clock;
    static final int DN = 512;
    final float[] detNoise = new float[DN * DN];
    public static final int RH = 48; public float[][] rockTop;

    /** Told about every change, so the picture follows the physics. */
    public interface Listener { void changed(int ix, int iz); void block(Block b); void scatter(int slot); }
    public Listener listener;

    public static float treeRadius(float[] t, int i) {
        float s = t[i + 2]; int kd = (int) t[i + 4]; if (kd > 8) return kd == 22 ? .30f : kd == 23 ? .26f * s : kd == 21 || kd > 23 || s < .55f ? 0 : THICK[kd - 9] * s; if (s < .61f) return 0; switch (kd) { case 2: case 6: return .14f * s; case 3: return .15f * s; case 4: return .07f * s; case 7: return 0; case 8: return .17f * s; default: return .19f * s; }
    }

    // kinds 9..25: old spruce, bowed young spruce, larch, pine, old spruce in snow, alder, willow, oak, maple, leaning palm, date palm, acacia, desert broom, fallen trunk, stump, reeds, juniper
    private static final float[] THICK = {.27f, .10f, .21f, .22f, .27f, .24f, .33f, .33f, .19f, .16f, .26f, .19f, 0};
    /** strong enough for the winch rope? */
    public static boolean holds(float[] t, int i) { int k = (int) t[i + 4]; return k != 4 && k != 7 && k != 10 && k < 21 && t[i + 2] >= .61f; }

    /** for tests: x treats a sealed road as a highway and a trail as a side track, read in turn for each road */
    private static final String TESTKINDS = System.getProperty("offroad.kinds");
    public void load(InputStream in) throws IOException {
        GZIPInputStream g = new GZIPInputStream(in, 1 << 16); ByteArrayOutputStream bo = new ByteArrayOutputStream(22 << 20); byte[] t = new byte[1 << 16]; int r; while ((r = g.read(t)) > 0) bo.write(t, 0, r); g.close();
        ByteBuffer b = ByteBuffer.wrap(bo.toByteArray()).order(ByteOrder.LITTLE_ENDIAN); bo = null; b.getInt(); if (b.getInt() != NC || b.getFloat() != C) throw new IOException("map size");
        hMin = b.getFloat(); hRange = b.getFloat(); lakeY = b.getFloat(); waterMax = b.getFloat(); lakeX = b.getFloat(); lakeZ = b.getFloat(); scale = b.getFloat();
        hc = grid16(b, NC); wc = grid16(b, NP); cp = new byte[10][NP * NP]; for (byte[] p : cp) b.get(p);
        int nr = b.getInt(); roads = new float[nr][]; roadKind = new int[nr]; for (int i = 0; i < nr; i++) { int n = b.getInt(); roadKind[i] = b.getInt(); roads[i] = new float[n * 3]; for (int k = 0; k < n * 3; k++) roads[i][k] = b.getFloat(); roads[i] = grade(unjog(unloop(roads[i])), roadKind[i]); if (TESTKINDS != null && TESTKINDS.length() > 0) roadKind[i] = TESTKINDS.charAt(i % TESTKINDS.length()) == 'x' ? roadKind[i] == 0 ? 3 : roadKind[i] == 2 ? 4 : roadKind[i] : roadKind[i]; } run = new float[nr][]; for (int i = 0; i < nr; i++) { float[] p = roads[i], a = new float[p.length / 3]; for (int k = 1; k < a.length; k++) a[k] = a[k - 1] + (float) Math.hypot(p[k * 3] - p[k * 3 - 3], p[k * 3 + 1] - p[k * 3 - 2]); run[i] = a; } wide = new float[nr][]; for (int i = 0; i < nr; i++) wide[i] = wider(roads[i], roadKind[i]);
        int ns = b.getInt(); sites = new Site[ns]; for (int i = 0; i < ns; i++) { Site s = new Site(); byte[] nm = new byte[16]; b.get(nm); s.name = new String(nm, "UTF-8").replace("\0", ""); s.x = b.getFloat(); s.z = b.getFloat(); s.y = b.getFloat(); s.kind = b.getInt(); sites[i] = s; }
        @SuppressWarnings("unchecked") ArrayList<Integer>[] sc = new ArrayList[SN * SN];
        for (int i = 0; i < nr; i++) for (int k = 0; k + 5 < roads[i].length; k += 3) { float[] p = roads[i]; int x0 = (int) ((Math.min(p[k], p[k + 3]) - 18) / SC), x1 = (int) ((Math.max(p[k], p[k + 3]) + 18) / SC), z0 = (int) ((Math.min(p[k + 1], p[k + 4]) - 18) / SC), z1 = (int) ((Math.max(p[k + 1], p[k + 4]) + 18) / SC); for (int z = Math.max(0, z0); z <= Math.min(SN - 1, z1); z++) for (int x = Math.max(0, x0); x <= Math.min(SN - 1, x1); x++) { if (sc[z * SN + x] == null) sc[z * SN + x] = new ArrayList<Integer>(); sc[z * SN + x].add(i << 16 | k / 3); } }
        segCell = new int[SN * SN][]; for (int i = 0; i < sc.length; i++) if (sc[i] != null) { segCell[i] = new int[sc[i].size()]; for (int k = 0; k < segCell[i].length; k++) segCell[i][k] = sc[i].get(k); }
        java.util.Arrays.fill(have, -1); java.util.Arrays.fill(tHave, -1); makeDetail(); findBridges(); side = new Roadside(this);
        pool = new ThreadPoolExecutor(2, 2, 1, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), new java.util.concurrent.ThreadFactory() { public Thread newThread(Runnable q) { Thread th = new Thread(q, "land"); th.setDaemon(true); th.setPriority(Thread.NORM_PRIORITY - 1); return th; } });
    }
    private static short[] grid16(ByteBuffer b, int n) { byte[] lo = new byte[n * n], hi = new byte[n * n]; b.get(lo); b.get(hi); short[] o = new short[n * n]; for (int z = 0, i = 0; z < n; z++) { int v = 0; for (int x = 0; x < n; x++, i++) { v = (v + (lo[i] & 255) + ((hi[i] & 255) << 8)) & 0xffff; o[i] = (short) v; } } return o; }
    public void setRocks(float[][] top) { rockTop = top; }

    // ------------------------------------------------------------------ the coarse map
    private float hc(int x, int z) { x = x < 0 ? 0 : x >= NC ? NC - 1 : x; z = z < 0 ? 0 : z >= NC ? NC - 1 : z; return (hc[z * NC + x] & 0xffff); }
    private static float cub(float a, float b, float c, float d, float t) { return b + .5f * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a))); }
    /** smooth height of the coarse map */
    public float coarse(float x, float z) { x /= C; z /= C; int ix = (int) Math.floor(x), iz = (int) Math.floor(z); float fx = x - ix, fz = z - iz; float v = cub(cub(hc(ix - 1, iz - 1), hc(ix, iz - 1), hc(ix + 1, iz - 1), hc(ix + 2, iz - 1), fx), cub(hc(ix - 1, iz), hc(ix, iz), hc(ix + 1, iz), hc(ix + 2, iz), fx), cub(hc(ix - 1, iz + 1), hc(ix, iz + 1), hc(ix + 1, iz + 1), hc(ix + 2, iz + 1), fx), cub(hc(ix - 1, iz + 2), hc(ix, iz + 2), hc(ix + 1, iz + 2), hc(ix + 2, iz + 2), fx), fz); return hMin + v * hRange / 65535f; }
    /** a ground plane of the coarse map, 0..1 */
    public float plane(int p, float x, float z) { x = (x - 2) / 8; z = (z - 2) / 8; if (x < 0) x = 0; if (z < 0) z = 0; if (x > NP - 1.001f) x = NP - 1.001f; if (z > NP - 1.001f) z = NP - 1.001f; int ix = (int) x, iz = (int) z, i = iz * NP + ix; float fx = x - ix, fz = z - iz; byte[] a = cp[p]; return (((a[i] & 255) * (1 - fx) + (a[i + 1] & 255) * fx) * (1 - fz) + ((a[i + NP] & 255) * (1 - fx) + (a[i + NP + 1] & 255) * fx) * fz) / 255f; }
    /** the same with the place in the map already worked out */
    private static float at(byte[] a, int i, float fx, float fz) { return (((a[i] & 255) * (1 - fx) + (a[i + 1] & 255) * fx) * (1 - fz) + ((a[i + NP] & 255) * (1 - fx) + (a[i + NP + 1] & 255) * fx) * fz) / 255f; }
    /** level of any water here; the ground may well be above it */
    public float waterAt(float x, float z) { x /= 8; z /= 8; if (x < 0) x = 0; if (z < 0) z = 0; if (x > NP - 1.001f) x = NP - 1.001f; if (z > NP - 1.001f) z = NP - 1.001f; int ix = (int) x, iz = (int) z, i = iz * NP + ix; float fx = x - ix, fz = z - iz; return (((wc[i] & 0xffff) * (1 - fx) + (wc[i + 1] & 0xffff) * fx) * (1 - fz) + ((wc[i + NP] & 0xffff) * (1 - fx) + (wc[i + NP + 1] & 0xffff) * fx) * fz) * waterMax / 65535f; }

    private static float hash(int x, int z, int s) { int v = x * 374761393 + z * 668265263 + s * 1274126177; v = (v ^ (v >>> 13)) * 1274126177; return ((v ^ (v >>> 16)) & 0xffffff) / 16777215f; }
    /** smooth noise -1..1 */
    static float vn(float x, float z, float wave, int s) { x /= wave; z /= wave; int ix = (int) Math.floor(x), iz = (int) Math.floor(z); float fx = x - ix, fz = z - iz; fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz); return ((hash(ix, iz, s) * (1 - fx) + hash(ix + 1, iz, s) * fx) * (1 - fz) + (hash(ix, iz + 1, s) * (1 - fx) + hash(ix + 1, iz + 1, s) * fx) * fz) * 2 - 1; }
    private static float ss(float a, float b, float v) { float t = (v - a) / (b - a); t = t < 0 ? 0 : t > 1 ? 1 : t; return t * t * (3 - 2 * t); }

    /** small shapes the coarse map is too rough for */
    private static float relief(float x, float z, float rk, float sn, float sa, float we) { float a = vn(x, z, 13, 1), b = vn(x, z, 5.2f, 2); float v = .16f * a + .06f * b; if (rk != 0) v += rk * (1.5f * (1 - Math.abs(vn(x, z, 19, 3)) * 1.6f) + .55f * (1 - Math.abs(b) * 1.5f)); if (sn != 0) v += sn * .14f * vn(x, z, 8.5f, 4); if (sa != 0) v += sa * (.16f * (float) Math.sin((x * .5f + z * .86f) / 1.45f + a * 2.4f) + .10f * b); return v * (1 - we * .55f); }
    private float[][] wide;
    /** metres added to both sides of a gravel road or trail in tight bends, so there is room to turn */
    private static float[] wider(float[] p, int kind) {
        int n = p.length / 3; float[] t = new float[n], o = new float[n]; if (paved(kind)) return o;
        for (int i = 2; i < n - 2; i++) { double a = Math.atan2(p[i * 3] - p[i * 3 - 6], p[i * 3 + 1] - p[i * 3 - 5]) - Math.atan2(p[i * 3 + 6] - p[i * 3], p[i * 3 + 7] - p[i * 3 + 1]); t[i] = 2.6f * ss(.45f, 1.35f, (float) Math.abs(Math.atan2(Math.sin(a), Math.cos(a)))); }
        for (int i = 0; i < n; i++) for (int k = -3; k <= 3; k++) if (i + k >= 0 && i + k < n) o[i] = Math.max(o[i], t[i + k] * (1 - Math.max(0, Math.abs(k) - 1) * .33f)); return o;
    }
    /** short zigzags in a road (a sharp bend one way and at once back) are drawn out into a gentle S; real hairpins stay */
    private static float[] unjog(float[] p) {
        int n = p.length / 3; float[] t = new float[n];
        for (int g = 0; g < 14; g++) { for (int i = 1; i < n - 1; i++) { double a = Math.atan2(p[i * 3 + 3] - p[i * 3], p[i * 3 + 4] - p[i * 3 + 1]) - Math.atan2(p[i * 3] - p[i * 3 - 3], p[i * 3 + 1] - p[i * 3 - 2]); t[i] = (float) Math.atan2(Math.sin(a), Math.cos(a)); }
            for (int i = 6; i < n - 6; i++) { float net = 0, most = 0; for (int k = -5; k <= 5; k++) { net += t[i + k]; most = Math.max(most, Math.abs(t[i + k])); } if (most < .5f || Math.abs(net) > .95f) continue; for (int c = 0; c < 2; c++) p[i * 3 + c] += .5f * ((p[i * 3 - 3 + c] + p[i * 3 + 3 + c]) / 2 - p[i * 3 + c]); } }
        return p;
    }
    /** Points pushed closer together keep their heights, which makes a ramp of a gentle climb: such a climb is shared out over more of the road. Both ends stay as they are. */
    static float[] grade(float[] p, int kind) {
        float g = new float[]{.11f, .165f, .27f, .10f, .29f}[kind]; int n = p.length / 3; float[] l = new float[n]; boolean steep = false; for (int i = 1; i < n; i++) { l[i] = Math.max(.01f, (float) Math.hypot(p[i * 3] - p[i * 3 - 3], p[i * 3 + 1] - p[i * 3 - 2])); steep |= l[i] < 5 && Math.abs(p[i * 3 + 2] - p[i * 3 - 1]) > g * 1.28f * l[i]; } if (!steep) return p;
        float[] a = new float[n], b = new float[n]; for (int i = 0; i < n; i++) a[i] = b[i] = p[i * 3 + 2]; for (int i = 1; i < n; i++) { a[i] = Math.max(a[i], a[i - 1] - g * l[i]); b[i] = Math.min(b[i], b[i - 1] + g * l[i]); } for (int i = n - 2; i >= 0; i--) { a[i] = Math.max(a[i], a[i + 1] - g * l[i + 1]); b[i] = Math.min(b[i], b[i + 1] + g * l[i + 1]); }
        float e0 = p[2], e1 = p[n * 3 - 1], s = 0; for (int i = 0; i < n; i++) { s += l[i]; p[i * 3 + 2] = Math.max(e0 - g * s, Math.min(e0 + g * s, (a[i] + b[i]) / 2)); } s = 0; for (int i = n - 1; i >= 0; i--) { p[i * 3 + 2] = Math.max(e1 - g * s, Math.min(e1 + g * s, p[i * 3 + 2])); s += l[i]; } return p;
    }
    /** A road drawn as a loop over itself has two heights in one place. Such a loop becomes a plain hairpin, and the climb is shared out along the way before and after it. */
    static float[] unloop(float[] p) {
        int n = p.length / 3, a = -1, b = 0; for (int i = 2; i < n - 8 && a < 0; i++) for (int j = i + 4; j < Math.min(n - 3, i + 24); j++) { float ax = p[i * 3], az = p[i * 3 + 1], ux = p[i * 3 + 3] - ax, uz = p[i * 3 + 4] - az, bx = p[j * 3], bz = p[j * 3 + 1], vx = p[j * 3 + 3] - bx, vz = p[j * 3 + 4] - bz, d = ux * vz - uz * vx; if (Math.abs(d) < 1e-4f) continue; float s = ((bx - ax) * vz - (bz - az) * vx) / d, t = ((bx - ax) * uz - (bz - az) * ux) / d; if (s >= 0 && s < 1 && t >= 0 && t < 1) { a = i - 1; b = j + 2; break; } }
        if (a < 0) return p;
        float ux = p[a * 3 + 3] - p[a * 3], uz = p[a * 3 + 4] - p[a * 3 + 1], l = (float) Math.hypot(ux, uz), vx = p[b * 3 + 3] - p[b * 3], vz = p[b * 3 + 4] - p[b * 3 + 1], m = (float) Math.hypot(vx, vz), R = 9; ux /= l; uz /= l; vx /= m; vz /= m; float sd = Math.signum(ux * vz - uz * vx), th = (float) Math.acos(Math.max(-1, Math.min(1, ux * vx + uz * vz))), cx = p[a * 3] - uz * sd * R, cz = p[a * 3 + 1] + ux * sd * R;
        java.util.ArrayList<float[]> o = new java.util.ArrayList<float[]>(); for (int i = 0; i <= a; i++) o.add(new float[]{p[i * 3], p[i * 3 + 1], p[i * 3 + 2]}); int st = (int) (th * R / 6) + 1; float ex = 0, ez = 0; for (int i = 1; i <= st; i++) { float q = th * i / st * sd, c = (float) Math.cos(q), s = (float) Math.sin(q), rx = uz * sd * R, rz = -ux * sd * R; ex = cx + rx * c - rz * s; ez = cz + rx * s + rz * c; o.add(new float[]{ex, ez, 0}); }
        float off = (ex - p[b * 3]) * -vz + (ez - p[b * 3 + 1]) * vx; for (int i = b; i < n; i++) { if ((p[i * 3] - ex) * vx + (p[i * 3 + 1] - ez) * vz < 4 && i < b + 20) continue; float f = Math.max(0, 1 - (i - b) / 16f); f = f * f * (3 - 2 * f) * off; o.add(new float[]{p[i * 3] - vz * f, p[i * 3 + 1] + vx * f, p[i * 3 + 2]}); }
        int i0 = Math.max(0, a - 10), i1 = Math.min(o.size() - 1, o.size() - (n - Math.min(n - 1, b + 18))); float[] at = new float[o.size()]; for (int i = i0 + 1; i <= i1; i++) at[i] = at[i - 1] + (float) Math.hypot(o.get(i)[0] - o.get(i - 1)[0], o.get(i)[1] - o.get(i - 1)[1]); for (int i = i0 + 1; i < i1; i++) o.get(i)[2] = o.get(i0)[2] + (o.get(i1)[2] - o.get(i0)[2]) * at[i] / at[i1];
        float[] r = new float[o.size() * 3]; for (int i = 0; i < o.size(); i++) System.arraycopy(o.get(i), 0, r, i * 3, 3); return r;
    }
    /** height at any place on the island, without roads */
    public float wild(float x, float z) { float v = coarse(x, z) + relief(x, z, plane(P_ROCK, x, z), plane(P_SNOW, x, z), plane(P_SAND, x, z), plane(P_WET, x, z)) * ss(0, 1.5f, coarse(x, z) - waterAt(x, z) + .6f); return plane(P_ICE, x, z) > .02f ? Math.max(v, lakeY) : v; }
    /** distance to the nearest road edge line and what it is: out = distance, height, kind, side; false when none is near */
    public boolean road(float x, float z, float[] out) {
        int cx = (int) (x / SC), cz = (int) (z / SC); if (cx < 0 || cz < 0 || cx >= SN || cz >= SN || segCell[cz * SN + cx] == null) return false; float best = 1e9f;
        for (int s : segCell[cz * SN + cx]) { float[] p = roads[s >> 16]; int k = (s & 0xffff) * 3; float ax = p[k], az = p[k + 1], bx = p[k + 3] - ax, bz = p[k + 4] - az, l2 = bx * bx + bz * bz, t = l2 > 0 ? ((x - ax) * bx + (z - az) * bz) / l2 : 0; t = t < 0 ? 0 : t > 1 ? 1 : t; float dx = x - ax - bx * t, dz = z - az - bz * t, d = dx * dx + dz * dz; if (d < best) { best = d; out[1] = p[k + 2] + (p[k + 5] - p[k + 2]) * t; out[2] = roadKind[s >> 16]; out[3] = bx * dz - bz * dx > 0 ? 1 : -1; } }
        out[0] = (float) Math.sqrt(best); return best < 400;
    }
    /** metres this road is wider here, in a bend */
    float extra(int i, int k) { return wide[i][Math.min(k, wide[i].length - 1)]; }
    /** no road, with this much room beside its edge, at this spot */
    boolean clear(float x, float z, float room) {
        int cx = (int) (x / SC), cz = (int) (z / SC); if (cx < 0 || cz < 0 || cx >= SN || cz >= SN) return false; if (segCell[cz * SN + cx] == null) return true;
        for (int s : segCell[cz * SN + cx]) { int i = s >> 16, k = s & 0xffff; float[] p = roads[i]; float ax = p[k * 3], az = p[k * 3 + 1], bx = p[k * 3 + 3] - ax, bz = p[k * 3 + 4] - az, l2 = bx * bx + bz * bz, t = l2 > 0 ? ((x - ax) * bx + (z - az) * bz) / l2 : 0; t = t < 0 ? 0 : t > 1 ? 1 : t; float dx = x - ax - bx * t, dz = z - az - bz * t, m = HW[roadKind[i]] + wide[i][k] + room; if (dx * dx + dz * dz < m * m) return false; } return true;
    }
    /** the same, leaving out road own */
    boolean clear(float x, float z, float room, int own) {
        int cx = (int) (x / SC), cz = (int) (z / SC); if (cx < 0 || cz < 0 || cx >= SN || cz >= SN) return false; if (segCell[cz * SN + cx] == null) return true;
        for (int s : segCell[cz * SN + cx]) { int i = s >> 16, k = (s & 0xffff) * 3; if (i == own) continue; float[] p = roads[i]; float ax = p[k], az = p[k + 1], bx = p[k + 3] - ax, bz = p[k + 4] - az, l2 = bx * bx + bz * bz, t = l2 > 0 ? ((x - ax) * bx + (z - az) * bz) / l2 : 0; t = t < 0 ? 0 : t > 1 ? 1 : t; float dx = x - ax - bx * t, dz = z - az - bz * t, m = HW[roadKind[i]] + room; if (dx * dx + dz * dz < m * m) return false; } return true;
    }
    /** trees keep this far from the edge of a road: well off sealed ones, close to a trail */
    private static float strip(int kind, float least) { return kind == 3 ? 7 : kind == 0 ? 6.4f : kind == 1 ? Math.max(3.4f, least) : least; }
    /** height of the finished land beside a road, near enough to stand things on */
    float stand(float x, float z, float[] q) { float y = wild(x, z); if (!road(x, z, q)) return y; float hw = HW[(int) q[2]], c = q[2] == 3 ? 1 - ss(hw + 1.6f, hw + 7, q[0]) : 1 - ss(hw + .5f, hw + 5, q[0]); return y * (1 - c) + q[1] * c; }
    /** roads go over water and gullies on a deck where the ground on both sides lies well below them */
    private void findBridges() {
        bridge = new float[roads.length][][]; for (int i = 0; i < roads.length; i++) { int kd = roadKind[i]; if (rutted(kd)) continue; float[] p = roads[i]; int n = p.length / 3, from = -1; float bed = 0; ArrayList<float[]> o = new ArrayList<float[]>();
            for (int k = 3; k < n - 3; k++) { float x = p[k * 3], z = p[k * 3 + 1], y = p[k * 3 + 2], ux = p[k * 3 + 3] - p[k * 3 - 3], uz = p[k * 3 + 4] - p[k * 3 - 2], l = Math.max(.01f, (float) Math.hypot(ux, uz)), off = HW[kd] + 14; float a = coarse(x + uz / l * off, z - ux / l * off), b = coarse(x - uz / l * off, z + ux / l * off), w = waterAt(x, z), hi = Math.max(a, b); boolean site = false; for (Site s : sites) if (Math.hypot(s.x - x, s.z - z) < 60) site = true;
                boolean on = !site && wide[i][k] < .1f && plane(P_ICE, x, z) < .1f && y - hi > 1.5f && (w > hi + .3f && w < y - .5f || y - hi > 3.4f); if (on) { if (from < 0) { from = k; bed = 1e9f; } bed = Math.min(bed, Math.min(Math.min(a, b), w > hi ? w - 1.2f : 1e9f)); }
                if ((!on || k == n - 4) && from >= 0) { int len = k - from; if (len >= 2 && len <= 22) o.add(new float[]{run[i][from] - 5, run[i][k - 1] + 5, bed}); from = -1; } }
            if (o.size() > 0) bridge[i] = o.toArray(new float[0][]); }
    }

    // ------------------------------------------------------------------ making one block of 1 m land
    private Block make(int bx, int bz) {
        Block k = spare.poll(); if (k == null) k = new Block(); k.bx = bx; k.bz = bz; int M = BL + 2; float[] H = new float[M * M], D = new float[M * M], PH = new float[M * M]; byte[] K = new byte[M * M]; float[] SD = new float[M * M], WP = new float[M * M]; java.util.Arrays.fill(D, 1e6f); float ox = bx * BL - 1, oz = bz * BL - 1;
        // roads first: distance to the middle line
        int c0 = (int) Math.floor(ox / SC), c1 = (int) Math.floor((ox + M) / SC), d0 = (int) Math.floor(oz / SC), d1 = (int) Math.floor((oz + M) / SC); boolean any = false; float[] AL = new float[M * M], VH = null; k.low = null; int[] RD = new int[M * M];
        for (int cz = Math.max(0, d0); cz <= Math.min(SN - 1, d1); cz++) for (int cx = Math.max(0, c0); cx <= Math.min(SN - 1, c1); cx++) { int[] L = segCell[cz * SN + cx]; if (L == null) continue; for (int s : L) { int kd = roadKind[s >> 16]; final float R = kd == 3 ? 16 : 10.5f; float[] p = roads[s >> 16]; float along = run[s >> 16][s & 0xffff], sl = run[s >> 16][(s & 0xffff) + 1] - along; int q = (s & 0xffff) * 3; float ax = p[q], az = p[q + 1], ux = p[q + 3] - ax, uz = p[q + 4] - az, l2 = Math.max(.01f, ux * ux + uz * uz); int x0 = Math.max(0, (int) (Math.min(ax, ax + ux) - R - ox)), x1 = Math.min(M - 1, (int) (Math.max(ax, ax + ux) + R - ox) + 1), z0 = Math.max(0, (int) (Math.min(az, az + uz) - R - oz)), z1 = Math.min(M - 1, (int) (Math.max(az, az + uz) + R - oz) + 1); float bias = BIAS[kd] - wide[s >> 16][s & 0xffff]; for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { float px = ox + x - ax, pz = oz + z - az, t = (px * ux + pz * uz) / l2; t = t < 0 ? 0 : t > 1 ? 1 : t; float dx = px - ux * t, dz = pz - uz * t, d = (float) Math.sqrt(dx * dx + dz * dz) + bias; int i = z * M + x; float g = dx * dx + dz * dz + .6f; g = 1 / (g * g); PH[i] += (p[q + 2] + (p[q + 5] - p[q + 2]) * t) * g; WP[i] += g; if (d < D[i]) { D[i] = d; K[i] = (byte) kd; RD[i] = s >> 16; AL[i] = along + sl * t; SD[i] = ux * dz - uz * dx > 0 ? d - bias : bias - d; any = true; } } } }
        Site near = null; for (Site s : sites) if (Math.abs(s.x - ox - 64) < 120 && Math.abs(s.z - oz - 64) < 120) near = s;
        for (int z = 0; z < M; z++) for (int x = 0; x < M; x++) {
            int i = z * M + x; float wx = ox + x, wz = oz + z; float px = Math.min(NP - 1.001f, Math.max(0, (wx - 2) / 8)), pz = Math.min(NP - 1.001f, Math.max(0, (wz - 2) / 8)); int ix = (int) px, iz = (int) pz, pi = iz * NP + ix; px -= ix; pz -= iz; float rk = at(cp[P_ROCK], pi, px, pz), sn = at(cp[P_SNOW], pi, px, pz), sa = at(cp[P_SAND], pi, px, pz), we = at(cp[P_WET], pi, px, pz), mu = at(cp[P_MUD], pi, px, pz), gr = at(cp[P_GRASS], pi, px, pz), ic = at(cp[P_ICE], pi, px, pz), pk = 0, ta = 0; float cy = coarse(wx, wz), wl = waterAt(wx, wz); float dry = ss(0, 1.5f, cy - wl + .6f);
            float n1 = vn(wx, wz, 23, 11), n2 = vn(wx, wz, 7, 12); float y = cy + relief(wx, wz, rk, sn, sa, we) * dry; float ry = 0; if (near != null) { float d = (float) Math.hypot(wx - near.x, wz - near.z); float w = 1 - ss(24, 40, d); y = y * (1 - w) + near.y * w; pk = (1 - ss(19, 25, d + n2 * 2)) * .85f; ry = pk; }
            if (any && D[i] < 1e5f) {
                int kd = K[i]; float hw = HW[kd], d = D[i] - BIAS[kd], core = kd == 3 ? 1 - ss(hw + 1.6f, hw + 7, d) : 1 - ss(hw + .5f, hw + 5, d); boolean tm = paved(kd), rut = rutted(kd); float ph = PH[i] / WP[i]; if (tm) ph += kd == 3 ? .09f - .012f * d : .05f - .015f * d; else { float a = Math.abs(d - .82f); ph += (1 - ss(.15f, .75f, a)) * (rut ? -.03f : -.01f) + (rut ? .05f * n2 + .05f * vn(wx, wz, 3.1f, 13) : .02f * n2); }
                float[] br = null; if (bridge[RD[i]] != null) for (float[] c : bridge[RD[i]]) if (AL[i] > c[0] && AL[i] < c[1]) br = c;
                if (br != null) { float e = ss(0, 5, AL[i] - br[0]) * ss(0, 5, br[1] - AL[i]), bed = br[2] + .35f * n1 + Math.max(0, d - hw - 7) * .7f, yl = y + (Math.min(y, bed) - y) * e; y = y * (1 - core) + ph * core; float ow = y + (Math.min(y, yl) - y) * e; if (e > .02f) { if (VH == null) { VH = new float[M * M]; java.util.Arrays.fill(VH, 1e9f); } VH[i] = ow; if (d > hw + 1.1f) y = ow; } }
                else y = y * (1 - core) + ph * core;
                float on = 1 - ss(hw - .3f, hw + .5f, d + (tm ? 0 : n2 * .4f)); 
                if (tm) { ta = on; sn *= 1 - .90f * on; mu *= 1 - .95f * on; sa *= 1 - .93f * on + .0f; pk = Math.max(pk * (1 - on), (1 - ss(hw + .2f, hw + (kd == 3 ? 2.4f : 1.5f), d)) * (1 - on) * .8f); }
                else if (kd == 1) { pk = Math.max(pk, on); sn *= 1 - .84f * on; mu *= 1 - (we > .4f ? .5f : .75f) * on; sa *= 1 - .88f * on; mu = Math.max(mu, on * (1 - sn * 3) * (1 - sa) * ss(.35f, .9f, n1) * .65f); }
                else { pk = Math.max(pk, on * .35f); sn *= 1 - .62f * on; sa *= 1 - .30f * on; mu = Math.max(mu, on * (1 - Math.min(1, sn * 3)) * (1 - sa) * (.35f + .65f * ss(-.35f, .5f, n1))); }
                rk *= 1 - on * (rut ? .6f : 1); gr *= 1 - on * (rut ? .75f : 1); ry = Math.max(ry, on);
            }
            sn *= 1 - .75f * pk * (near != null ? 1 : 0); if (near != null) { gr *= 1 - pk; mu *= 1 - .6f * pk; rk *= 1 - pk; sa *= 1 - .6f * pk; }
            if (ic > .02f && y < lakeY + .02f) { y = lakeY; ic = 1; pk = mu = 0; sn = Math.max(0, .012f + .16f * ss(.1f, .9f, n1) + .03f * n2); } else ic = 0;
            H[i] = y; if (x == 0 || z == 0 || x == M - 1 || z == M - 1) continue; int o = (z - 1) * BL + x - 1; k.h[o] = y; byte[][] P = k.p; P[0][o] = b(sn); P[1][o] = b(mu); P[2][o] = b(rk); P[3][o] = b(pk); P[4][o] = b(ic); P[5][o] = b(we); P[6][o] = b(sa); P[7][o] = b(gr); P[8][o] = b(ta); P[9][o] = b(at(cp[P_AO], pi, px, pz)); P[10][o] = b(at(cp[P_SUN], pi, px, pz));
            int g = o * 16; byte[] G = k.g; G[g + 2] = P[9][o]; G[g + 3] = P[10][o]; G[g + 4] = P[0][o]; G[g + 5] = P[1][o]; G[g + 6] = P[2][o]; G[g + 7] = P[3][o]; G[g + 8] = P[4][o]; G[g + 9] = P[5][o]; G[g + 10] = P[6][o]; G[g + 11] = P[7][o]; G[g + 12] = P[8][o]; if (any && D[i] < 1e5f) { int kd = K[i]; float d = Math.abs(SD[i]), t = AL[i] / 12; t -= (float) Math.floor(t); G[g + 13] = b(kd == 3 ? d / 10 : SD[i] / 9 + .5f); G[g + 14] = d < HW[kd] + 1.5f ? b(Math.abs(t * 2 - 1)) : 0; G[g + 15] = (byte) (kd == 3 && d < 12 || rutted(kd) && d < HW[kd] + 1.5f ? 0 : 255); } else { G[g + 13] = (byte) 255; G[g + 14] = 0; G[g + 15] = (byte) 255; }
            if (VH != null && VH[i] < 1e8f) { G[g + 5] = b(.55f); G[g + 7] = 0; G[g + 12] = 0; G[g + 13] = (byte) 255; G[g + 15] = (byte) 255; G[g + 11] = b(.3f); }
        }
        if (VH != null) { for (int i = 0; i < M * M; i++) if (VH[i] < 1e8f) H[i] = VH[i]; k.low = new float[BL * BL]; for (int z = 0; z < BL; z++) for (int x = 0; x < BL; x++) k.low[z * BL + x] = H[(z + 1) * M + x + 1]; }
        for (int z = 1; z <= BL; z++) for (int x = 1; x <= BL; x++) { int i = z * M + x, g = ((z - 1) * BL + x - 1) * 16; k.g[g] = nrm((H[i - 1] - H[i + 1]) / 2); k.g[g + 1] = nrm((H[i - M] - H[i + M]) / 2); }
        return k;
    }
    static byte b(float v) { return (byte) (v <= 0 ? 0 : v >= 1 ? 255 : (int) (v * 255 + .5f)); } static byte nrm(float v) { return (byte) Math.max(0, Math.min(255, Math.round((v / 1.5f * .5f + .5f) * 255))); }

    /** one of the listed kinds: pairs of kind and share */
    private static int pick(float v, int... k) { int sum = 0; for (int i = 1; i < k.length; i += 2) sum += k[i]; v *= sum; for (int i = 0; i < k.length; i += 2) { v -= k[i + 1]; if (v < 0) return k[i]; } return k[k.length - 2]; }
    /** what grows here. Neighbours are mostly of one kind: g and h are slow noise that says whose stand this is, v is chance. */
    private static int species(float g, float h, float v, float sn, float we, float sa, float y, float above) {
        if (sa > .45f) return above < 7 && y < 30 ? pick(v, 8, 3, 18, 3, 19, 3, 21, 2) : g > .35f ? 20 : pick(v, 21, 6, 20, 1, 7, 2);
        if (above < 1.1f && sn < .10f && we < .4f) return pick(v, 14, 4, 15, 4, 24, 3, 6, 1);                      // along the water
        if (we > .4f) return g > .30f ? pick(v, 14, 6, 6, 2, 7, 1) : g < -.35f ? pick(v, 3, 4, 24, 4, 7, 1) : h > .1f ? pick(v, 15, 3, 14, 2, 24, 3) : pick(v, 6, 3, 3, 1, 24, 2, 7, 1);
        if (sn > .10f) return y > 235 ? pick(v, 10, 4, 4, 4, 1, 2) : g > .38f ? pick(v, 13, 6, 0, 2, 10, 1) : g < -.42f ? pick(v, 2, 6, 10, 1, 4, 1) : h > .42f ? pick(v, 12, 5, 1, 2) : pick(v, 0, 5, 1, 4, 13, 1, 10, 1, 3, 1);
        if (sn > .02f) return g > .25f ? pick(v, 11, 6, 5, 1) : g < -.3f ? pick(v, 9, 3, 5, 4) : pick(v, 5, 3, 12, 3, 0, 1, 11, 1);
        if (sa > .12f) return pick(v, 20, 3, 7, 3, 21, 3, 25, 2);
        if (y > 95) return g > .1f ? pick(v, 12, 5, 11, 2, 25, 1) : pick(v, 9, 2, 5, 4, 11, 1);
        return g > .40f ? pick(v, 16, 5, 17, 2, 6, 1) : g > .05f ? pick(v, 6, 5, 17, 2, 25, 1) : g > -.35f ? pick(v, 5, 5, 9, 2, 6, 1) : pick(v, 12, 5, 9, 1, 25, 1);
    }
    /** trees and boulders of one block; the same every time it is visited */
    private Scatter grow(int bx, int bz) {
        Scatter s = new Scatter(); s.bx = bx; s.bz = bz; if (bx < 0 || bz < 0 || bx >= SIZE / BL || bz >= SIZE / BL) return s; java.util.Random r = new java.util.Random(bx * 7919L + bz * 104729L + 5); float[] q = new float[4]; float ox = bx * BL, oz = bz * BL; int G = 26; float gs = BL / (float) G;
        for (int a = 0; a < G; a++) for (int b = 0; b < G; b++) {
            float x = ox + (b + .1f + .8f * r.nextFloat()) * gs, z = oz + (a + .1f + .8f * r.nextFloat()) * gs, pr = r.nextFloat(), sz = .75f + .6f * r.nextFloat(), yaw = r.nextFloat() * 6.2832f, kd = r.nextFloat(), kd2 = r.nextFloat(); float d = plane(P_DENS, x, z), sa = plane(P_SAND, x, z), g = vn(x, z, 88, 21), h = vn(x, z, 41, 22);
            float open = vn(x, z, 60, 23); d *= open > .50f ? .12f : open < -.2f ? 1.25f : 1; if (sa > .45f) d = Math.max(d, ss(.15f, .6f, h) * .11f); else if (d < .12f && plane(P_ROCK, x, z) < .5f && coarse(x, z) < 300) d = Math.max(d, ss(.12f, .65f, h) * .13f);   // copses in open country
            if (pr > d * .48f || s.n >= TCAP - 150) continue; if (road(x, z, q) && q[0] < HW[(int) q[2]] + strip((int) q[2], 2.4f) || side.wired(x, z)) continue;     // clearings, and thicker stands between them
            float sn = plane(P_SNOW, x, z), we = plane(P_WET, x, z), y = wild(x, z), wa = waterAt(x, z); if (y < wa + .1f) continue; int t = species(g, h, kd, sn, we, sa, y, wa > .5f ? y - wa : sa > .45f && y < 7 ? 1 : 99); if (y > 190) sz *= .8f; if (t == 7 || t == 21) sz *= .8f + kd2; if ((t == 16 || t == 9 || t == 20) && road(x, z, q) && q[0] < HW[(int) q[2]] + 4.6f) sz *= .7f;
            tree(s, x, z, sz, yaw, t, y);
        }
        // young trees and bushes between them, thickest inside the woods and along their edges
        java.util.Random u = new java.util.Random(bx * 6151L + bz * 86243L + 17); for (int e = 0; e < 1500 && s.n < TCAP - 70; e++) {
            float x = ox + u.nextFloat() * BL, z = oz + u.nextFloat() * BL, pr = u.nextFloat(), k = u.nextFloat(), sz = .24f + .36f * u.nextFloat() * u.nextFloat(), yaw = u.nextFloat() * 6.2832f; float d = plane(P_DENS, x, z); if (pr > .34f * d * (1.35f - .5f * d)) continue; boolean tall = d > .30f && u.nextFloat() < .34f; if (tall) sz = .72f + .62f * u.nextFloat(); if (road(x, z, q) && q[0] < HW[(int) q[2]] + (tall ? strip((int) q[2], 3.4f) : paved((int) q[2]) ? 3.2f : 2.0f) || tall && side.wired(x, z)) continue;
            float sn = plane(P_SNOW, x, z), sa = plane(P_SAND, x, z), we = plane(P_WET, x, z), y = wild(x, z); if (sa > .3f || y < waterAt(x, z) + .1f) continue; float g = vn(x, z, 88, 21); int t = we > .4f ? k < .4f ? 24 : k < .6f ? 14 : k < .75f ? 3 : 7 : sn > .10f ? k < .45f ? 0 : k < .70f ? 10 : k < .85f ? 1 : 4 : g > .2f ? k < .3f ? 6 : k < .5f ? 17 : k < .75f ? 25 : 7 : k < .42f ? 5 : k < .55f ? 12 : k < .72f ? 25 : 7; if (t == 7 || t == 25 || t == 24) sz = Math.min(1.15f, sz * 1.9f); else if (t == 10 && !tall) sz += .25f;
            tree(s, x, z, sz, yaw, t, y);
        }
        // reeds along the water, broom in the desert, fallen trunks and stumps in the woods
        for (int e = 0; e < 420 && s.n < TCAP; e++) {
            float x = ox + u.nextFloat() * BL, z = oz + u.nextFloat() * BL, k = u.nextFloat(), k2 = u.nextFloat(), yaw = u.nextFloat() * 6.2832f, sn = plane(P_SNOW, x, z), sa = plane(P_SAND, x, z), g = vn(x, z, 19, 24); if (road(x, z, q) && q[0] < HW[(int) q[2]] + 2.2f) continue; float y = wild(x, z), above = y - waterAt(x, z);
            if (above > -.45f && above < .5f && sn < .08f && plane(P_ICE, x, z) < .01f && waterAt(x, z) > .5f) { if (g > .0f && k < .55f) tree(s, x, z, .55f + .5f * k2, yaw, 24, y); }
            else if (above < .1f) continue;
            else if (sa > .45f && y > 3) { if (g > .25f && k < .16f) tree(s, x, z, .35f + .7f * k2, yaw, k2 > .8f ? 7 : 21, y); }
            else if (k < .05f && plane(P_DENS, x, z) > .28f && (!road(x, z, q) || q[0] > HW[(int) q[2]] + strip((int) q[2], 3.6f)) && !side.wired(x, z)) tree(s, x, z, .8f + .4f * k2, yaw, k < .022f ? 22 : 23, y);
        }
        for (int i = 0; i < 150 && s.rn < RCAP; i++) {
            float x = ox + r.nextFloat() * BL, z = oz + r.nextFloat() * BL, pr = r.nextFloat(), sz = r.nextFloat(), yaw = r.nextFloat() * 6.2832f, k = r.nextFloat(); float rk = plane(P_ROCK, x, z), sa = plane(P_SAND, x, z), g = vn(x, z, 27, 25); if (i >= 60 && rk < .06f && pr > .02f) continue;
            float gx = coarse(x + 5, z) - coarse(x - 5, z), gz = coarse(x, z + 5) - coarse(x, z - 5), sl = (float) Math.sqrt(gx * gx + gz * gz) / 10; float ux = sl > .01f ? gx / 10 / sl : 0, uz = sl > .01f ? gz / 10 / sl : 0, up = sl > .1f ? (coarse(x + ux * 22, z + uz * 22) - coarse(x + ux * 8, z + uz * 8)) / 14 : 0;
            boolean scree = up > .55f && sl < .75f && sl > .15f; float want = scree ? .75f : .035f + rk * (g > 0 ? .9f : .35f); if (pr > want) continue;
            float size = scree ? .22f + .75f * sz * sz : .45f + 1.7f * sz * sz * sz + rk * .5f * sz; if (rk > .3f && sl > .45f && sz > .72f) size *= 1.5f;      // blocks that came down from the cliff
            int v = sa > .3f ? pick(k, 6, 5, 5, 1, 4, 1) : size > 1.6f && rk > .25f ? pick(k, 4, 4, 0, 1, 2, 1) : scree ? pick(k, 0, 1, 1, 1, 3, 1, 5, 2) : rk > .25f ? pick(k, 0, 2, 1, 2, 2, 2, 4, 3, 5, 2) : pick(k, 7, 4, 0, 1, 1, 1, 3, 1);
            boolean rd = road(x, z, q); if (rd && q[0] < HW[(int) q[2]] + size + .4f) { if (q[2] < 2 || rk < .15f || q[2] > 2) continue; size = .28f + .22f * sz; } float y = wild(x, z); if (plane(P_ICE, x, z) > .01f || y < waterAt(x, z) - .5f) continue; if (rd && q[0] < 5) y = q[1]; int o = s.rn++; s.r[o * 5] = x; s.r[o * 5 + 1] = z; s.r[o * 5 + 2] = size; s.r[o * 5 + 3] = yaw; s.r[o * 5 + 4] = v; s.ry[o] = y - (v == 5 ? .12f : .26f) * size;
        }
        for (Site t : sites) if (Math.abs(t.x - ox - 64) < 110 && Math.abs(t.z - oz - 64) < 110) for (int i = 0; i < s.rn; i++) if (Math.hypot(s.r[i * 5] - t.x, s.r[i * 5 + 1] - t.z) < 34) { s.rn--; System.arraycopy(s.r, s.rn * 5, s.r, i * 5, 5); s.ry[i] = s.ry[s.rn]; i--; }
        for (Site t : sites) if (Math.abs(t.x - ox - 64) < 100 && Math.abs(t.z - oz - 64) < 100) for (int i = 0; i < s.n; i++) if (Math.hypot(s.t[i * 6] - t.x, s.t[i * 6 + 1] - t.z) < 27) { s.n--; System.arraycopy(s.t, s.n * 6, s.t, i * 6, 6); i--; }
        return s;
    }
    private static void tree(Scatter s, float x, float z, float sz, float yaw, int t, float y) { if (s.n >= TCAP) return; int i = s.n++ * 6; s.t[i] = x; s.t[i + 1] = z; s.t[i + 2] = sz; s.t[i + 3] = yaw; s.t[i + 4] = t; s.t[i + 5] = y; }

    // ------------------------------------------------------------------ sliding along with the player
    private static int key(int bx, int bz) { return (bz + 64) * 1024 + bx + 64; }
    /** Ask for whatever is missing around a place. With wait it returns only when the land is there. */
    public void centre(float x, float z, boolean wait) {
        cx = x; cz = z; int c = Math.round(x / BL), d = Math.round(z / BL); ArrayList<int[]> need = new ArrayList<int[]>();
        for (int bz = d - BW / 2; bz < d + BW / 2; bz++) for (int bx = c - BW / 2; bx < c + BW / 2; bx++) if (have[(bz & BW - 1) * BW + (bx & BW - 1)] != key(bx, bz) && !asked.containsKey(key(bx, bz))) need.add(new int[]{bx, bz, 0, (bx - c) * (bx - c) + (bz - d) * (bz - d)});
        for (int bz = d - TB / 2; bz < d + TB / 2; bz++) for (int bx = c - TB / 2; bx < c + TB / 2; bx++) if (tHave[(bz & TB - 1) * TB + (bx & TB - 1)] != key(bx, bz) && !asked.containsKey(-key(bx, bz))) need.add(new int[]{bx, bz, 1, (bx - c) * (bx - c) + (bz - d) * (bz - d) + 3});
        java.util.Collections.sort(need, new java.util.Comparator<int[]>() { public int compare(int[] a, int[] b) { return a[3] - b[3]; } });
        int hands = need.size() > 40 ? Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 2)) : 2; if (hands > pool.getCorePoolSize()) { pool.setMaximumPoolSize(hands); pool.setCorePoolSize(hands); } else if (hands < pool.getCorePoolSize() && need.size() > 0) { pool.setCorePoolSize(hands); pool.setMaximumPoolSize(hands); }
        for (final int[] n : need) { asked.put(n[2] == 0 ? key(n[0], n[1]) : -key(n[0], n[1]), true); pool.execute(new Runnable() { public void run() { try { if (n[2] == 0) done.add(make(n[0], n[1])); else tDone.add(grow(n[0], n[1])); } catch (Throwable e) { broken = e; } } }); }
        if (wait) while (busy()) { install(1000); try { Thread.sleep(2); } catch (InterruptedException e) { return; } if (broken != null) throw new RuntimeException(broken); }
    }
    public volatile Throwable broken; public boolean busy() { return !asked.isEmpty(); } public int waiting() { return asked.size(); }
    /** the picture memory was lost: hand everything out again */
    public void forget() { java.util.Arrays.fill(have, -1); java.util.Arrays.fill(tHave, -1); }
    /** is the detailed land here yet? */
    public boolean ready(float x, float z) { int bx = (int) Math.floor(x / BL), bz = (int) Math.floor(z / BL); return have[(bz & BW - 1) * BW + (bx & BW - 1)] == key(bx, bz); }
    /** put finished pieces in place; call from the main thread */
    public void install(int max) {
        takeTiles();        int c = Math.round(cx / BL), d = Math.round(cz / BL);
        for (Block k; max > 0 && (k = done.poll()) != null; max--) { asked.remove(key(k.bx, k.bz)); if (k.bx < c - BW / 2 || k.bx >= c + BW / 2 || k.bz < d - BW / 2 || k.bz >= d + BW / 2) { spare.add(k); continue; } byte[][] P = {snow, mud, rock, packed, ice, thaw, sand, grass, tar, ao, sun}; int ox = k.bx * BL & WM, oz = k.bz * BL & WM; for (int z = 0; z < BL; z++) { int o = (oz + z) * WN + ox; System.arraycopy(k.h, z * BL, h, o, BL); for (int i = 0; i < 11; i++) System.arraycopy(k.p[i], z * BL, P[i], o, BL); } have[(k.bz & BW - 1) * BW + (k.bx & BW - 1)] = key(k.bx, k.bz);
            for (int z = k.bz * 8; z < k.bz * 8 + 8; z++) for (int x = k.bx * 8; x < k.bx * 8 + 8; x++) if (x >= 0 && z >= 0 && x < TN && z < TN) { Tile t = tiles[z * TN + x]; if (t != null && !t.used) { tiles[z * TN + x] = null; tileCount--; } } if (listener != null) listener.block(k); if (spare.size() < 8) spare.add(k); }
        for (Scatter s; max > 0 && (s = tDone.poll()) != null; max--) { asked.remove(-key(s.bx, s.bz)); if (s.bx < c - TB / 2 || s.bx >= c + TB / 2 || s.bz < d - TB / 2 || s.bz >= d + TB / 2) continue; int slot = (s.bz & TB - 1) * TB + (s.bx & TB - 1); tHave[slot] = key(s.bx, s.bz); treeN[slot] = s.n; rockN[slot] = s.rn; System.arraycopy(s.t, 0, trees, slot * TCAP * 6, s.n * 6); System.arraycopy(s.r, 0, rocks, slot * RCAP * 5, s.rn * 5); System.arraycopy(s.ry, 0, rockY, slot * RCAP, s.rn); tLo[slot] = 1e9f; tHi[slot] = -1e9f; for (int i = 0; i < s.n; i++) { tLo[slot] = Math.min(tLo[slot], s.t[i * 6 + 5] - 1); tHi[slot] = Math.max(tHi[slot], s.t[i * 6 + 5] + 22); }
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) { int g = ((s.bz * 16 + z) & GC - 1) * GC + ((s.bx * 16 + x) & GC - 1); treeCell[g] = null; rockCell[g] = null; } for (int i = 0; i < s.n; i++) add(treeCell, s.t[i * 6], s.t[i * 6 + 1], slot * TCAP * 6 + i * 6); for (int i = 0; i < s.rn; i++) { float x = s.r[i * 5], z = s.r[i * 5 + 1], q = s.r[i * 5 + 2] * 1.2f; for (int gz = (int) Math.floor((z - q) / 8); gz <= (int) Math.floor((z + q) / 8); gz++) for (int gx = (int) Math.floor((x - q) / 8); gx <= (int) Math.floor((x + q) / 8); gx++) add(rockCell, gx * 8 + 1, gz * 8 + 1, slot * RCAP * 5 + i * 5); } if (listener != null) listener.scatter(slot); }
    }
    private static void add(int[][] cells, float x, float z, int v) { int g = ((int) Math.floor(z / 8) & GC - 1) * GC + ((int) Math.floor(x / 8) & GC - 1); int[] o = cells[g]; if (o == null) cells[g] = new int[]{v}; else { int[] n = java.util.Arrays.copyOf(o, o.length + 1); n[o.length] = v; cells[g] = n; } }

    // ---- small scale bumps, a repeating 64 m table
    private void makeDetail() {
        java.util.Random rnd = new java.util.Random(5);
        int[] per = {16, 40, 96}; float[] amp = {1f, .55f, .3f};
        for (int o = 0; o < 3; o++) {
            int p = per[o]; float[] g = new float[p * p]; for (int i = 0; i < g.length; i++) g[i] = rnd.nextFloat() * 2 - 1;
            for (int z = 0; z < DN; z++) for (int x = 0; x < DN; x++) {
                float fx = x * (float) p / DN, fz = z * (float) p / DN; int ix = (int) fx, iz = (int) fz; fx -= ix; fz -= iz;
                fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
                int x1 = (ix + 1) % p, z1 = (iz + 1) % p;
                float a = g[iz * p + ix] * (1 - fx) + g[iz * p + x1] * fx, c = g[z1 * p + ix] * (1 - fx) + g[z1 * p + x1] * fx;
                detNoise[z * DN + x] += amp[o] * (a * (1 - fz) + c * fz);
            }
        }
    }

    /** road pieces that cross one 16 m tile and are not tarred */
    private int[] near(int tx, int tz) { int[] o = null; int n = 0; float mx = tx * 16 + 8, mz = tz * 16 + 8; int c0 = Math.max(0, (int) ((mx - 13) / SC)), c1 = Math.min(SN - 1, (int) ((mx + 13) / SC)), d0 = Math.max(0, (int) ((mz - 13) / SC)), d1 = Math.min(SN - 1, (int) ((mz + 13) / SC)); boolean soft = false;
        for (int cz = d0; cz <= d1; cz++) for (int cx = c0; cx <= c1; cx++) if (segCell[cz * SN + cx] != null) for (int s : segCell[cz * SN + cx]) { float[] p = roads[s >> 16]; int k = (s & 0xffff) * 3; if (Math.min(p[k], p[k + 3]) > mx + 13 || Math.max(p[k], p[k + 3]) < mx - 13 || Math.min(p[k + 1], p[k + 4]) > mz + 13 || Math.max(p[k + 1], p[k + 4]) < mz - 13) continue; if (o == null) o = new int[64]; boolean dup = false; for (int i = 0; i < n; i++) dup |= o[i] == s; if (dup || n >= 64) continue; o[n++] = s; soft |= !paved(roadKind[s >> 16]); } return soft ? java.util.Arrays.copyOf(o, n) : null; }
    /** ruts, washboard and holes of gravel roads and tracks, metres up or down */
    private float worn(int[] L, float x, float z, float rock) {
        float best = 1e9f, d = 0, al = 0, sd = 0, wd = 0; int kd = 0, rd = 0; for (int s : L) { int i = s >> 16, k = s & 0xffff; float[] p = roads[i]; float ax = p[k * 3], az = p[k * 3 + 1], ux = p[k * 3 + 3] - ax, uz = p[k * 3 + 4] - az, l2 = Math.max(.01f, ux * ux + uz * uz), t = ((x - ax) * ux + (z - az) * uz) / l2; t = t < 0 ? 0 : t > 1 ? 1 : t; float dx = x - ax - ux * t, dz = z - az - uz * t, q = (float) Math.sqrt(dx * dx + dz * dz), e = q + BIAS[roadKind[i]] - wide[i][k]; if (e < best) { best = e; d = q; kd = roadKind[i]; rd = i; wd = wide[i][k]; al = run[i][k] + (float) Math.sqrt(l2) * t; sd = ux * dz - uz * dx > 0 ? q : -q; } }
        if (paved(kd)) return 0; float on = 1 - ss(HW[kd] + wd - .7f, HW[kd] + wd, d); if (on <= 0) return 0; float a = Math.abs(d - .82f), n = vn(al, rd * 9.7f + (sd > 0 ? 40 : 0), 7, 21), v;
        if (kd == 1) { float wb = ss(.05f, .5f, vn(al, rd * 3.1f, 46, 22)); v = -(1 - ss(.12f, .42f, a)) * (.030f + .015f * n) + .010f * wb * (1 - ss(.35f, .8f, a)) * (float) Math.sin(al * 8.4f + sd * .5f); int c = (int) (al / 4.5f); if (hash(c, rd, 23) < .24f) { float ha = (c + .3f + .4f * hash(c, rd, 24)) * 4.5f, hs = (hash(c, rd, 25) - .5f) * 2.9f, hr = .32f + .34f * hash(c, rd, 26), h = (float) Math.hypot(al - ha, sd - hs) / hr; if (h < 1.4f) v += -(.05f + .05f * hash(c, rd, 27)) * (1 - ss(.35f, 1, h)) + .012f * (1 - ss(.1f, .35f, Math.abs(h - 1.08f))); } }
        else { float dp = kd == 4 ? .16f : .125f; v = -(1 - ss(.10f, .30f, a)) * dp * (.85f + .35f * n) * (1 - .6f * rock) + .035f * (1 - ss(.05f, .20f, Math.abs(a - .36f))) + .02f * (1 - ss(.2f, .5f, d)); }
        return v * on;
    }
    private Tile makeTile(int tx, int tz) {
        Tile t = new Tile(); final int[] rl = near(tx, tz);
        for (int z = 0; z < TS; z++) {
            float wz = tz * 16 + z / (float) FINE;
            for (int x = 0; x < TS; x++) {
                float wx = tx * 16 + x / (float) FINE;
                int gx = tx * TS + x, gz = tz * TS + z;
                float s = b(snow, wx, wz) * .75f, m = b(mud, wx, wz), p = Math.max(b(packed, wx, wz), b(tar, wx, wz) * 1.3f), ic = b(ice, wx, wz), rk = b(rock, wx, wz), sa = b(sand, wx, wz);
                float n = detNoise[(gz & DN - 1) * DN + (gx & DN - 1)];
                float n2 = detNoise[(gz * 3 & DN - 1) * DN + (gx * 3 + 77 & DN - 1)];
                float a = n * (.022f + .07f * s + .02f * sa) * (1 - .75f * p) * (1 - ic) + n * .06f * m + n2 * .05f * rk + ic * (Math.max(0, n) * s * .12f);
                if (rl != null) { float e = worn(rl, wx, wz, rk); if (e != 0) a = a * .6f + e; } t.det[z * TS + x] = (short) (a / Q);
            }
        }
        return t;
    }

    Tile tile(int tx, int tz) {
        if (tx < 0 || tz < 0 || tx >= TN || tz >= TN) return null;
        int k = tz * TN + tx; Tile t = tiles[k];
        if (t == null) {
            if (tileCount > 1600) evict();
            t = makeTile(tx, tz); tiles[k] = t; tileCount++;
        }
        t.stamp = ++clock;
        return t;
    }
    private final ConcurrentLinkedQueue<Object[]> tDoneFine = new ConcurrentLinkedQueue<Object[]>(); private final java.util.BitSet tAsked = new java.util.BitSet();
    /** the fine layer for drawing: null when it isn't there yet, and then it is made in the background. The wheels use tile(), which waits. */
    Tile tileSoon(final int tx, final int tz) {
        final int k = tz * TN + tx; Tile t = tiles[k]; if (t != null) { t.stamp = ++clock; return t; } if (!tAsked.get(k)) { tAsked.set(k); final Integer land = have[(tz >> 3 & BW - 1) * BW + (tx >> 3 & BW - 1)]; pool.execute(new Runnable() { public void run() { Tile n = null; try { n = makeTile(tx, tz); } catch (Throwable e) { broken = e; } tDoneFine.add(new Object[]{k, land, n}); } }); } return null;
    }
    private void takeTiles() { for (Object[] o; (o = tDoneFine.poll()) != null; ) { int k = (Integer) o[0], tx = k % TN, tz = k / TN; tAsked.clear(k); if (o[2] == null || tiles[k] != null || have[(tz >> 3 & BW - 1) * BW + (tx >> 3 & BW - 1)] != (Integer) o[1]) continue; if (tileCount > 1600) evict(); tiles[k] = (Tile) o[2]; tiles[k].stamp = ++clock; tileCount++; } }
    /** Keep memory in check: drop the oldest tiles, untouched ones first. */
    private void evict() {
        for (int pass = 0; pass < 2 && tileCount > 1300; pass++) {
            int lim = clock - (pass == 0 ? 400 : 2000);
            for (int i = 0; i < tiles.length && tileCount > 1300; i++) { Tile t = tiles[i]; if (t != null && t.stamp < lim && (pass == 1 || !t.used)) { tiles[i] = null; tileCount--; } }
        }
    }

    /** forget every rut */
    public void wipe() { for (int i = 0; i < tiles.length; i++) tiles[i] = null; tileCount = 0; }

    /** bilinear lookup in a 1 m byte plane, 0..1 */
    public static float b(byte[] p, float x, float z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z); float fx = x - ix, fz = z - iz; int a = (iz & WM) * WN, c = (iz + 1 & WM) * WN, i = ix & WM, j = ix + 1 & WM;
        return (((p[a + i] & 255) * (1 - fx) + (p[a + j] & 255) * fx) * (1 - fz) + ((p[c + i] & 255) * (1 - fx) + (p[c + j] & 255) * fx) * fz) * (1 / 255f);
    }
    /** height of the coarse land */
    public float base(float x, float z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z); float fx = x - ix, fz = z - iz; int a = (iz & WM) * WN, c = (iz + 1 & WM) * WN, i = ix & WM, j = ix + 1 & WM;
        return (h[a + i] * (1 - fx) + h[a + j] * fx) * (1 - fz) + (h[c + i] * (1 - fx) + h[c + j] * fx) * fz;
    }
    private int fine(int ix, int iz) {
        Tile t = tile(ix >> 7, iz >> 7); if (t == null) return 0;
        int k = (iz & 127) * TS + (ix & 127); return t.det[k] - t.comp[k];
    }
    /** height of the surface you touch (land, bumps and ruts), without rocks */
    public float ground(float x, float z) {
        float fx = x * FINE, fz = z * FINE; int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz); fx -= ix; fz -= iz;
        float f;
        int lx = ix & 127, lz = iz & 127;
        if (lx < 127 && lz < 127) {
            Tile t = tile(ix >> 7, iz >> 7); if (t == null) return base(x, z);
            int k = lz * TS + lx; short[] d = t.det, c = t.comp;
            f = ((d[k] - c[k]) * (1 - fx) + (d[k + 1] - c[k + 1]) * fx) * (1 - fz) + ((d[k + TS] - c[k + TS]) * (1 - fx) + (d[k + TS + 1] - c[k + TS + 1]) * fx) * fz;
        } else f = (fine(ix, iz) * (1 - fx) + fine(ix + 1, iz) * fx) * (1 - fz) + (fine(ix, iz + 1) * (1 - fx) + fine(ix + 1, iz + 1) * fx) * fz;
        return base(x, z) + f * Q;
    }
    /** how far the soft layer has been pressed down here, metres */
    public float pressed(float x, float z) {
        int ix = Math.round(x * FINE), iz = Math.round(z * FINE); Tile t = tile(ix >> 7, iz >> 7);
        return t == null ? 0 : t.comp[(iz & 127) * TS + (ix & 127)] * Q;
    }
    /** press (or with a negative amount, raise) the ground around a point */
    public void press(float x, float z, float amount, float churn) {
        float fx = x * FINE, fz = z * FINE; int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz); fx -= ix; fz -= iz;
        cell(ix, iz, amount * (1 - fx) * (1 - fz), churn); cell(ix + 1, iz, amount * fx * (1 - fz), churn);
        cell(ix, iz + 1, amount * (1 - fx) * fz, churn); cell(ix + 1, iz + 1, amount * fx * fz, churn);
    }
    private final float[] carry = new float[1];
    private int seed = 7919; private float rnd() { seed ^= seed << 13; seed ^= seed >>> 17; seed ^= seed << 5; return (seed >>> 8) * (1 / 16777216f); }
    private void cell(int ix, int iz, float a, float churn) {
        Tile t = tile(ix >> 7, iz >> 7); if (t == null) return;
        int k = (iz & 127) * TS + (ix & 127);
        float v = a / Q; int iv = (int) Math.floor(v + rnd());          // dither, so slow sinking isn't lost to rounding
        int c = t.comp[k] + iv; if (c < -2000) c = Math.min(-2000, t.comp[k]); if (c > 9000) c = 9000;
        int ch = (t.churn[k] & 255) + (int) (churn * 255 + rnd()); if (ch > 255) ch = 255;
        if (c == t.comp[k] && ch == (t.churn[k] & 255)) return;
        t.comp[k] = (short) c; t.churn[k] = (byte) ch; t.used = true;
        if (listener != null) listener.changed(ix, iz);
    }

    // ---- what the ground is like
    public static final class Soil {
        public float T;            // soft thickness, m
        public float p0, p1, eta;  // strength at the top, gain with depth (Pa), flow resistance (Pa s/m)
        public float mu, slipGain; // grip, and how much a spinning tyre digs for more
        public float mud, snow, ice, rock, packed, water, waterY, sand;
        public float tar, steep, gx, gz, loose;   // sealed share; slope as rise over run and its two parts; 0..1 how much the ground here is giving way
    }
    public volatile float rainWet;
    public void soil(float x, float z, Soil s) {
        float ta = b(tar, x, z), sd = b(snow, x, z) * .75f, m = b(mud, x, z), p = Math.max(b(packed, x, z), ta), ic = b(ice, x, z), rk = b(rock, x, z), th = m > .01f ? b(thaw, x, z) : 0, sa = b(sand, x, z);
        s.mud = m; s.snow = Math.min(1, sd / .12f) * (1 - m); s.ice = ic; s.rock = rk; s.packed = p; s.sand = sa * (1 - m); s.tar = ta;
        // slope and hump of the land under the wheel
        float y0 = base(x, z), e0 = base(x + 1.5f, z), e1 = base(x - 1.5f, z), e2 = base(x, z + 1.5f), e3 = base(x, z - 1.5f); s.gx = (e0 - e1) / 3; s.gz = (e2 - e3) / 3; s.steep = (float) Math.sqrt(s.gx * s.gx + s.gz * s.gz); float hump = Math.max(0, 4 * y0 - e0 - e1 - e2 - e3);
        s.waterY = waterAt(x, z); s.water = Math.max(0, s.waterY - y0); if (ic > .3f) s.water = 0;
        float md = m * (.13f + .31f * th) * (1 - .5f * p) + Math.min(s.water, .5f) * .12f * (1 - rk), sn = sd * .8f * (1 - .45f * p), sg = sa * .24f * (1 - .8f * p), gd = .025f * (1 - p);
        s.T = Math.max(Math.max(md, sn), Math.max(sg, gd)) * (1 - .97f * ta);
        float wm = md / (md + sn + sg + .01f), wg = sg / (md + sn + sg + .01f); float soak = 1 - .3f * Math.min(1, s.water * 2);
        // every loose ground has a slope from which it shears off under a tyre: snow first, then sand, mud and turf
        float hold = lerp(lerp(lerp(.62f, .85f, Math.max(p, rk)), .36f, s.snow), .40f, m); hold = lerp(hold, .33f, s.sand * (1 - p)); s.loose = Math.max(0, Math.min(1, (s.steep - hold) / .16f)) * (1 - ta);
        float weak = 1 - .45f * s.loose - .35f * Math.min(1, hump * 1.6f) * s.sand * (1 - p);                     // just below a crest the sand lies loosest
        s.p0 = lerp(lerp(7e3f + 50e3f * p, 16e3f, wg), 10e3f * soak, wm) * weak;
        s.p1 = lerp(lerp(190e3f + 150e3f * p, 175e3f, wg), 125e3f * soak, wm) * weak;
        s.eta = lerp(lerp(1.0e4f, 1.6e4f, wg), 2.4e4f, wm);
        float hard = lerp(lerp(.80f, .98f, p), .92f, rk); hard = lerp(hard, 1.02f, ta);
        float g = lerp(hard, lerp(.65f, .52f, p), Math.min(1, sd / .05f)); g = lerp(g, .57f, sa * (1 - .6f * p));
        s.mu = lerp(g, .60f * soak + .02f, m);
        s.mu *= 1 - (.18f - .08f * ta) * rainWet * (1 - s.snow) * (1 - .5f * s.sand) * (1 - .5f * m);          // rain takes some grip away
        s.mu *= 1 - .22f * s.loose;
        s.mu = lerp(s.mu, .14f + .9f * Math.min(.13f, sd), ic);
        s.slipGain = .26f * m + (.05f * s.snow + .16f * s.sand) * (1 - ic) + .10f * s.loose * (1 - rk) * (1 - p);
    }
    static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    public float waterDepth(float x, float z) { return b(ice, x, z) > .3f ? 0 : Math.max(0, waterAt(x, z) - ground(x, z)); }

    /** top of one rock at a point, or -1e9 when it isn't there */
    public float rockAt(int i, float x, float z) {
        float s = rocks[i + 2], dx = (x - rocks[i]) / s, dz = (z - rocks[i + 1]) / s;
        if (dx * dx + dz * dz > 1.4f) return -1e9f;
        float a = rocks[i + 3], c = (float) Math.cos(a), sn = (float) Math.sin(a);
        float lx = dx * c - dz * sn, lz = dx * sn + dz * c;                    // inverse of the drawing rotation
        float u = (lx / 1.2f * .5f + .5f) * (RH - 1), v = (lz / 1.2f * .5f + .5f) * (RH - 1);
        if (u < 0 || v < 0 || u >= RH - 1 || v >= RH - 1) return -1e9f;
        int iu = (int) u, iv = (int) v; u -= iu; v -= iv; float[] t = rockTop[(int) rocks[i + 4]];
        int k = iv * RH + iu; float a0 = t[k], a1 = t[k + 1], b0 = t[k + RH], b1 = t[k + RH + 1];
        if (a0 < -5 || a1 < -5 || b0 < -5 || b1 < -5) return -1e9f;
        return rockY[i / 5] + s * ((a0 * (1 - u) + a1 * u) * (1 - v) + (b0 * (1 - u) + b1 * u) * v);
    }
    private static final int[] NONE = new int[0];
    public int[] rocksNear(float x, float z) { int[] c = rockCell[((int) Math.floor(z / 8) & GC - 1) * GC + ((int) Math.floor(x / 8) & GC - 1)]; return c == null || rockTop == null ? NONE : c; }
    public int[] treesIn(int cx, int cz) { int[] c = treeCell[(cz & GC - 1) * GC + (cx & GC - 1)]; return c == null ? NONE : c; }
}

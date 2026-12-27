package com.jainz.offroad;

/** A game controller: what its sticks, triggers and buttons do now, and which button does what in the game. Knows nothing of Android: PadInput feeds it there, the desktop test makes input up.
 *  Events come from Android's own thread, poll() from the drawing thread. Buttons are named by their place on a PlayStation pad; A B X Y of other pads sit in the same places. */
public final class Pad {
    static final int CROSS = 0, CIRCLE = 1, SQUARE = 2, TRIANGLE = 3, L1 = 4, R1 = 5, L2 = 6, R2 = 7, CREATE = 8, OPTIONS = 9, L3 = 10, R3 = 11, UP = 12, DOWN = 13, LEFT = 14, RIGHT = 15, TOUCH = 16, BUTTONS = 17;
    static final int GAS = 0, BRAKE = 1, ACT = 2, HAND = 3, WINCH = 4, OUT = 5, CAM = 6, VIEW = 7, LOW = 10, DIFFS = 11, LAMPS = 12, CRUISE = 13, AUTO = 14, MAP = 15, MENU = 16, JOBS = 17, TRAILER = 18, RECOVER = 19, ACTIONS = 20;
    static final String[] NAME = {"Gas", "Brake and reverse", "Job, load, hook up", "Handbrake", "Winch", "Let rope out", "Camera", "Look ahead", null, null, "2H, 4H, 4L", "Lock diffs", "Lights", "Cruise", "Auto drive", "Map", "Menu", "Job list", "Trailer off", "Recover here"};
    static final int[] STANDARD = {ACT, JOBS, WINCH, CAM, HAND, LAMPS, BRAKE, GAS, MAP, MENU, OUT, VIEW, LOW, TRAILER, CRUISE, DIFFS, AUTO}, OLD = {ACT, HAND, WINCH, CAM, 8, 9, BRAKE, GAS, MAP, MENU, OUT, VIEW, LOW, LAMPS, CRUISE, DIFFS, AUTO}; static final String[] FEEL = {"Calm", "Medium", "Quick"};
    /** the actions in the order they are shown. 8 and 9 were the gears, which the pedals change by themselves now: the numbers stay free, so that saved buttons keep their meaning */
    static final int[] SHOWN = {GAS, BRAKE, HAND, LAMPS, WINCH, OUT, ACT, JOBS, TRAILER, LOW, DIFFS, CRUISE, AUTO, CAM, VIEW, MAP, MENU, RECOVER};
    /** action of each button, -1 for none */
    final int[] map = STANDARD.clone(); int feel = 1;

    // ------------------------------------------------------------------ what the device is. Numbers of axes and keys are Android's
    static final int AX = 0, AY = 1, AZ = 11, ARX = 12, ARY = 13, ARZ = 14, HX = 15, HY = 16, ALT = 17, ART = 18, THROTTLE = 19, AGAS = 22, ABRAKE = 23, AXES = 24;
    private boolean there, sony, rawHid, rawKernel; private String name = ""; private final boolean[] has = new boolean[AXES]; private final float[] min = new float[AXES], max = new float[AXES], flat = new float[AXES], val = new float[AXES]; private final boolean[] rest = new boolean[AXES]; private int rx, ry; private int[] lt = {}, rt = {};
    /** a pad was plugged in or used for the first time. ranges: per axis min, max, flat, or null where it has none. keyC: it reports a third face button, as a DualSense does on phones without a key layout for it */
    public synchronized void connect(String n, int vendor, float[][] ranges, boolean keyC) {
        release(); there = true; name = n == null ? "" : n; String q = name.toLowerCase(java.util.Locale.US); sony = vendor == 0x054c || q.contains("dualsense") || q.contains("dualshock") || q.contains("playstation") || q.equals("wireless controller");
        for (int i = 0; i < AXES; i++) { float[] r = i < ranges.length ? ranges[i] : null; has[i] = r != null && r[1] > r[0]; val[i] = 0; rest[i] = false; if (has[i]) { min[i] = r[0]; max[i] = r[1]; flat[i] = r[2]; } }
        boolean trig = has[ALT] && has[ART] || has[AGAS] && has[ABRAKE], all = has[AZ] && has[ARZ] && has[ARX] && has[ARY]; rawHid = sony && !trig && keyC; rawKernel = sony && !trig && !keyC && all;
        if (trig) { lt = has[ALT] ? has[ABRAKE] ? new int[]{ALT, ABRAKE} : new int[]{ALT} : new int[]{ABRAKE}; rt = has[ART] ? has[AGAS] ? new int[]{ART, AGAS} : new int[]{ART} : new int[]{AGAS}; boolean z = has[AZ] && has[ARZ]; rx = z ? AZ : ARX; ry = z ? ARZ : ARY; }
        else if (all) { boolean z = rawHid; rx = z ? AZ : ARX; ry = z ? ARZ : ARY; lt = new int[]{z ? ARX : AZ}; rt = new int[]{z ? ARY : ARZ}; } else { lt = rt = new int[0]; boolean z = has[AZ] && has[ARZ]; rx = z ? AZ : ARX; ry = z ? ARZ : ARY; }
        news = 1;
    }
    public synchronized void gone() { if (!there) return; there = false; release(); news = -1; }
    /** let go of everything, for when the game loses the screen */
    public synchronized void release() { keys = hats = pend = fake = 0; lx = ly = qx = qy = l2 = r2 = 0; }
    public synchronized boolean connected() { return there; } public synchronized String name() { return name; } public synchronized boolean playstation() { return sony; }
    /** all axes of one event */
    public synchronized void axis(int a, float v) { if (a >= 0 && a < AXES && has[a]) { val[a] = v; if (v < min[a] + (max[a] - min[a]) * .3f) rest[a] = true; } }
    public synchronized void axesDone() {
        lx = centred(AX); ly = centred(AY); qx = centred(rx); qy = centred(ry); float k = round(lx, ly, Math.max(flat[AX], flat[AY])); lx *= k; ly *= k; k = round(qx, qy, has[rx] ? flat[rx] : 0); qx *= k; qy *= k; l2 = pull(lt); r2 = pull(rt);
        int h = 0; if (has[HX]) h |= val[HX] < -.5f ? 1 << LEFT : val[HX] > .5f ? 1 << RIGHT : 0; if (has[HY]) h |= val[HY] < -.5f ? 1 << UP : val[HY] > .5f ? 1 << DOWN : 0; pend |= h & ~hats; hats = h; if (Math.abs(lx) + Math.abs(ly) + Math.abs(qx) + Math.abs(qy) > .25f || l2 > .1f || r2 > .1f || h != 0) used = true;
    }
    private float centred(int a) { return has[a] ? Math.max(-1, Math.min(1, (val[a] - (max[a] + min[a]) / 2) * 2 / (max[a] - min[a]))) : 0; }
    /** a round dead zone, so that slanted directions stay exact */
    private static float round(float x, float y, float flat) { float d = Math.max(.07f, Math.min(.2f, flat)), l = (float) Math.sqrt(x * x + y * y); return l <= d ? 0 : Math.min(1, (l - d) / (.97f - d)) / l; }
    /** a trigger that rests at -1 tells nothing until it has been seen at rest: before the first event it reads 0, which would be half gas */
    private float pull(int[] a) { float m = 0; for (int i : a) if (min[i] >= 0 || rest[i]) m = Math.max(m, (val[i] - min[i]) / (max[i] - min[i])); return m < .04f ? 0 : Math.min(1, (m - .04f) / .94f); }
    /** which button an Android key is on this pad, -1 when it isn't one */
    int button(int k) {
        switch (k) { case 19: return UP; case 20: return DOWN; case 21: return LEFT; case 22: return RIGHT; case 23: return CROSS; case 4: return CREATE; case 82: return OPTIONS; case 188: return TOUCH; default: }
        if (k < 96 || k > 109) return -1; if (rawHid) return new int[]{SQUARE, CROSS, CIRCLE, TRIANGLE, L1, R1, L2, R2, CREATE, OPTIONS, TOUCH, -1, R3, L3}[k - 96]; if (rawKernel && (k == 99 || k == 100)) return k == 99 ? TRIANGLE : SQUARE;
        return new int[]{CROSS, CIRCLE, -1, SQUARE, TRIANGLE, -1, L1, R1, L2, R2, L3, R3, OPTIONS, CREATE}[k - 96];
    }
    /** true when the key belongs to the game */
    public synchronized boolean key(int k, boolean down) { int b = button(k); if (b < 0) return false; press(b, down); return true; }
    synchronized void press(int b, boolean down) { int m = 1 << b; if (down) { if ((keys & m) == 0) pend |= m; keys |= m; used = true; } else keys &= ~m; }
    /** a click of the touch pad that is already over */
    public synchronized void click() { pend |= 1 << TOUCH; used = true; }

    // ------------------------------------------------------------------ now, as the drawing thread sees it
    private int keys, hats, pend, fake; private float lx, ly, qx, qy, l2, r2; private boolean used; private int news;
    /** sticks -1 to 1, right and down are positive. down, hit, up are bits by button: held, just pressed, just let go */
    float x, y, rightX, rightY, left, right; int down, hit, up; private final float[] held = new float[BUTTONS];
    /** once a picture. Returns 1 when the pad was just plugged in, -1 when it went away, else 0 */
    synchronized int poll(float dt) {
        x = lx; y = ly; rightX = qx; rightY = qy; int trig = 0; left = lt.length > 0 ? l2 : (keys >> L2 & 1); right = rt.length > 0 ? r2 : (keys >> R2 & 1); trig |= left > ((down >> L2 & 1) != 0 ? .3f : .5f) ? 1 << L2 : 0; trig |= right > ((down >> R2 & 1) != 0 ? .3f : .5f) ? 1 << R2 : 0; int both = 1 << L2 | 1 << R2, now = (keys | hats) & ~both | trig, old = down;
        hit = pend & ~both | now & ~old; up = old & ~now | hit & ~now; down = now; pend = 0; for (int i = 0; i < BUTTONS; i++) held[i] = (now >> i & 1) != 0 ? held[i] + dt : (up >> i & 1) != 0 ? held[i] : 0; int n = news; news = 0; return n;
    }
    /** was anything touched since the last time this was asked */
    synchronized boolean used() { boolean u = used; used = false; return u; }
    float held(int b) { return b < 0 ? 0 : held[b]; }

    // ------------------------------------------------------------------ actions
    /** the button of an action, -1 when it has none */
    int buttonOf(int a) { for (int i = 0; i < BUTTONS; i++) if (map[i] == a) return i; return -1; }
    boolean did(int a) { int b = buttonOf(a); return b >= 0 && (hit >> b & 1) != 0; } boolean let(int a) { int b = buttonOf(a); return b >= 0 && (up >> b & 1) != 0; } boolean does(int a) { int b = buttonOf(a); return b >= 0 && (down >> b & 1) != 0; }
    /** how far a pedal is pressed: exact on a trigger, all or nothing on a button */
    float pedal(int a) { int b = buttonOf(a); return b < 0 ? 0 : b == L2 ? left : b == R2 ? right : down >> b & 1; }
    /** gives an action a new button; the two swap. Refuses to leave gas, brake or menu without one */
    boolean bind(int a, int b) { int old = buttonOf(a), was = map[b]; if (old == b) return true; if (old < 0 && (was == GAS || was == BRAKE || was == MENU)) return false; map[b] = a; if (old >= 0) map[old] = was; return true; }
    void standard() { System.arraycopy(STANDARD, 0, map, 0, BUTTONS); feel = 1; }
    String store() { StringBuilder s = new StringBuilder(); for (int i : map) s.append(i).append(' '); return s.append(feel).toString(); }
    /** takes back what store() gave; anything odd means the standard */
    void restore(String s) { try { String[] p = s.trim().split(" "); if (p.length != BUTTONS + 1) return; int seen = 0; int[] m = new int[BUTTONS]; for (int i = 0; i < BUTTONS; i++) { m[i] = Integer.parseInt(p[i]); if (m[i] >= ACTIONS || m[i] >= 0 && (seen >> m[i] & 1) != 0) return; if (m[i] >= 0) seen |= 1 << m[i]; } int need = 1 << GAS | 1 << BRAKE | 1 << MENU; if ((seen & need) != need) return; if (java.util.Arrays.equals(m, OLD)) m = STANDARD.clone(); for (int i = 0; i < BUTTONS; i++) if (m[i] == 8 || m[i] == 9) { m[i] = (seen >> JOBS & 1) == 0 ? JOBS : (seen >> TRAILER & 1) == 0 ? TRAILER : -1; if (m[i] >= 0) seen |= 1 << m[i]; } System.arraycopy(m, 0, map, 0, BUTTONS); feel = Math.max(0, Math.min(2, Integer.parseInt(p[BUTTONS]))); } catch (NumberFormatException e) { /* keep the standard */ } }
    /** the wheels: fine near the middle, finer still at speed, full lock at the end of the stick. metres a second */
    float steer(float speed) { return curve(x, feel, speed); }
    static float curve(float x, int feel, float speed) { float a = Math.abs(x), fine = (feel == 0 ? .62f : feel == 1 ? .42f : .15f) + .25f * Math.min(1, Math.abs(speed) / 25); return Math.signum(x) * a * (1 - fine + fine * a * a); }
}

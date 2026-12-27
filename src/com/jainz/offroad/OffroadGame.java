package com.jainz.offroad;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.GL20;
import java.io.DataInputStream;
import java.nio.ByteBuffer;

public class OffroadGame extends ApplicationAdapter implements InputProcessor {
    static final int LOAD = 0, GARAGE = 1, DRIVE = 2, MAP = 3, MENU = 4, TRAVEL = 5, JOBS = 6, SHOP = 7; Jobs jobs; int home, listDone = -1; private Runnable arrive; private int askMax; int tick; private String travelText = "";
    final Platform platform; int state = LOAD; int back = GARAGE; World w; Renderer r; Ui ui; Sound snd; Particles parts; Vehicle v; Spec[] specs = Spec.all(); final Upgrades shop = new Upgrades(specs); int car; Preferences pref; private volatile Throwable bad; private volatile boolean worldReady; int loadStep = -1; boolean dead;
    static final float[][] PAINT = {{.42f, .055f, .02f}, {.62f, .60f, .55f}, {.035f, .10f, .055f}, {.03f, .085f, .20f}, {.50f, .33f, .10f}, {.05f, .052f, .058f},
        {.30f, .31f, .33f, 1}, {.13f, .20f, .26f, 1}, {.16f, .30f, .36f, 2}, {.40f, .17f, .035f, 2}, {.80f, .80f, .785f}};   // two metallic ones, two with a white roof, plain white
    int paint; final int[] paints = new int[specs.length]; final Plate plate = new Plate(); private volatile String typed;   // paint: of the vehicle in use, paints: of each; plate text as typed on the phone
    static final int OWN = Spec.all().length - 1;   // the player's own car: last in the list, first in the garage
    static final float[] WHITE = {1, 1, 1, 1}, INK = {.035f, .05f, .085f, 1}, AMBER = {1, .60f, .20f, 1}, ICE = {.62f, .80f, .96f, 1}, RED = {.95f, .25f, .18f, 1}, GREEN = {.45f, .86f, .55f, 1};
    Quality[] quals = Quality.all(); boolean safe; String demo; int qual = 1, weather, tod, camMode, steerMode; boolean sound = true, lamps = true, bar, damageOn = true; long found;
    // ---- controls
    float steerT, steer, gasT, gas, brkT, brk; boolean hand, pull, letOut; final int[] own = new int[12]; final float[] dx0 = new float[12], px = new float[12], py = new float[12]; static final int C_NONE = 0, C_STEER = 1, C_GAS = 2, C_BRAKE = 3, C_CAM = 4, C_PULL = 5, C_LEFT = 6, C_RIGHT = 7, C_OUT = 8;
    boolean kL, kR, kU, kD; public Runnable script; float offYaw, offPitch, offIdle = 9, camYaw, camDist = 6.6f, shake; final float[] cp = new float[3], cl = new float[3]; boolean camInit;
    final TiltSteer tilt = new TiltSteer(); private boolean tiltOn; private String menuNote = ""; static final String[] STEER = {"Wheel", "Arrows", "Tilt"};
    AutoDrive ai; private int reached;
    final Pedals pedals = new Pedals(); boolean help = true;      // brake and reverse on one pedal; grip and stability help
    final SlopeHints slopes = new SlopeHints();
    static final int FEEL = 21; final Feel feel = new Feel(); private final FeelPage feelPage = new FeelPage(this); private boolean feelSet;
    double acc; float time, frameMs = 16, stuckT, msgT; String msg = ""; float hintT; float mudOn, snowOn, wetOn; int hintMask; float saveT; int mapTex; float turn; float fpsShow; boolean showFps; float fixed, paced, mayMs = 16.7f;

    final MiniMap mini = new MiniMap(this); final Spawns spawns = new Spawns(this);
    final PadPlay pads = new PadPlay(this);
    final MissionPage heavy = new MissionPage(this);
    /** a finger that is nowhere: notes every touch box of this page, see Focus */
    void probe() { tap(-1e9f, -1e9f, 11); }
    public OffroadGame(Platform p) { platform = p; }
    /** for the desktop test build: fixed time per frame */
    public OffroadGame fixed(float dt) { fixed = dt; return this; }

    @Override public void create() {
        try {
            pref = Gdx.app.getPreferences("offroad"); car = Math.max(0, pref.getInteger("car", 0)) % specs.length; shop.load(pref); { int old = pref.getInteger("paint", 0); for (int i = 0; i < paints.length; i++) paints[i] = Math.max(0, pref.getInteger("paint." + specs[i].id, i == OWN ? PAINT.length - 1 : old)) % PAINT.length; if (!pref.getBoolean("own.first", false)) car = OWN; paint = paints[car]; plate.set(pref.getString("plate", Plate.FIRST)); } qual = Math.min(2, pref.getInteger("quality", 1)); tod = pref.getInteger("time", 0) % 3; steerMode = pref.getInteger("steer", 0); weather = pref.getInteger("weather", 0) % 4; sound = pref.getBoolean("sound", true); damageOn = pref.getBoolean("damage", true); found = pref.contains("places") ? pref.getLong("places") : pref.getInteger("sites", 0) & 0xffffffffL; home = pref.getInteger("home", 0); camMode = pref.getInteger("cam", 0) % 4; showFps = pref.getBoolean("fps", false); help = pref.getBoolean("help", true);
            steerMode = Math.max(0, Math.min(2, steerMode)); if (steerMode == 2 && !platform.canTilt()) steerMode = 0; tilt.feel = Math.max(0, Math.min(2, pref.getInteger("tilt", 1)));
            shape = pref.getInteger("shape", 0) & 1; platform.shape(shape);
            pads.load();
            if (safe) { qual = 0; quals[0] = Quality.safe(); } platform.log("graphics " + Gdx.gl.glGetString(GL20.GL_RENDERER) + ", " + Gdx.gl.glGetString(GL20.GL_VERSION) + ", " + Gdx.graphics.getWidth() + "x" + Gdx.graphics.getHeight() + ", GL30 " + (Gdx.gl30 != null)); if (Gdx.gl30 == null) throw new RuntimeException("This phone offers no OpenGL ES 3");
            ui = new Ui(); w = new World(); platform.log("letters drawn"); Gdx.input.setInputProcessor(this); Gdx.input.setCatchKey(Input.Keys.BACK, true);
            Thread t = new Thread("world") { public void run() { try { w.load(Gdx.files.internal("world.bin").read(1 << 16)); w.setRocks(Models.rockTops(new DataInputStream(Gdx.files.internal("rocks.bin").read()))); jobs = new Jobs(w); int at = home < w.sites.length && w.sites[home].kind == 1 ? home : 0; w.centre(jobs.places.all[at].bx, jobs.places.all[at].bz, false); worldReady = true; } catch (Throwable e) { bad = e; } } }; t.start();
        } catch (Throwable e) { fail(e); }
    }
    private void fail(Throwable e) { if (dead) return; dead = true; java.io.StringWriter s = new java.io.StringWriter(); e.printStackTrace(new java.io.PrintWriter(s)); String t = s.toString(); Gdx.app.error("offroad", t); String gl = ""; try { gl = Gdx.gl.glGetString(GL20.GL_RENDERER) + "\n"; } catch (Throwable x) { /* no graphics yet */ } platform.fatal(gl + (t.length() > 1500 ? t.substring(0, 1500) : t)); }
    @Override public void render() { if (dead) { Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT); return; } try { if (bad != null) throw bad; frame(); } catch (Throwable e) { fail(e); } }

    private void frame() throws Exception {
        if (checkGl) { checkGl = false; if (!Gdx.gl.glIsTexture(ui.tex)) rebuild(); }
        float dt = fixed > 0 ? fixed : Math.min(.05f, paced > 0 ? paced : Gdx.graphics.getDeltaTime()); time += dt; if (state == LOAD) { loading(); return; } if (state == TRAVEL) { travelling(); return; }
        boolean lean = state == DRIVE && steerMode == 2; if (lean != tiltOn) { tiltOn = lean; tilt.restart(); platform.tilt(lean ? tilt : null); }
        if (fixed <= 0) adapt(); if (typed != null) plateTyped(); if (script != null) script.run(); if (demo != null) demo(dt);
        pads.frame(dt); if (state == TRAVEL) return;
        if (state != TRAVEL && ++tick % 8 == 0) w.centre(v.p[0], v.p[2], false); w.install(2); if (w.broken != null) throw new RuntimeException(w.broken); jobs.places.near(v.p[0], v.p[2]);
        if (state == DRIVE) drive(dt); else if (state == GARAGE || state == SHOP || state == PadPlay.PAGE) { if (state != PadPlay.PAGE || back != DRIVE) garage(dt); msgT -= dt; if (sure >= 0 && (sureT -= dt) < 0) sure = -1; }
        feelStep(dt);
        if (state != MAP) scene(dt); else { Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0); Gdx.gl.glClearColor(.03f, .045f, .075f, 1); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT); }
        ui.begin(); if (state == DRIVE) hud(dt); else if (state == GARAGE) garageUi(); else if (state == SHOP) shopUi(); else if (state == MAP) mapUi(); else if (state == JOBS) jobsUi(); else if (state == FEEL) feelPage.draw(); else if (state == PadPlay.PAGE) pads.show(); else menuUi(); pads.draw(); ui.end();
    }
    /** hands: driving gives the feel of the road, its own page what is being tried, everything else nothing */
    private void feelStep(float dt) {
        if (!feelSet) { feelSet = true; feel.stiff = Math.max(0, Math.min(Feel.STIFF.length - 1, pref.getInteger("stiff", 0))); feel.vibe = Math.max(0, Math.min(Feel.VIBE.length - 1, pref.getInteger("vibe", 2))); if (feel.stiff > 0) platform.stiff(true, false); }
        if (state == DRIVE) { feel.update(v, World.b(w.tar, v.p[0], v.p[2]), dt); platform.feel(feel.out, feel.vibe == 4); } else { feel.rest(); platform.feel(state == FEEL ? feelPage.step(dt) : Feel.NOTHING, state == FEEL && feel.vibe == 4); }
    }

    // ------------------------------------------------------------------ start
    private void loading() throws Exception {
        if (worldReady) { if (loadStep < 0) { platform.log("island read, " + mem()); r = new Renderer(w); r.number = plate; r.ui = ui; r.safe = safe; r.halfTex = safe || qual == 0; r.log = platform; loadStep = 0; } else if (loadStep < r.steps()) { r.setup(loadStep++); platform.log("step " + loadStep + " of " + r.steps() + ", " + mem()); } else { r.quality(quals[qual]); setSky(true); parts = new Particles(w); r.parts = parts; mapPicture(); mini.load(pref); spawns.load(pref); if (snd == null) { snd = new Sound(); snd.start(); Gdx.graphics.setForegroundFPS(fixed > 0 ? 0 : 60); } for (Places.Place p : jobs.places.all) for (Places.Item i : p.items) r.things.add(new Renderer.Prop(i.model, i.x, i.y, i.z, i.yaw, Places.far(i), i.snow)); jobs.cash = pref.getInteger("cash", 0); jobs.free = pref.getBoolean("free", true); jobs.done = pref.getInteger("done", 0); heavy.load(pref); if (home >= w.sites.length || w.sites[home].kind != 1) home = 0; toGarage(home); return; } }
        splash(loadStep < 0 ? .1f : .1f + .6f * loadStep / 9f, "Unrolling the island");
    }
    /** drives itself through the game, for the automatic test: opens the workshop, drives one of the newer vehicles, takes a job, visits every region */
    private int dStep, dFrames; private float dDist; private long dT; private void demo(float dt) {
        if (dT == 0) { dT = System.nanoTime(); platform.log("DEMO garage"); } dFrames++; if (state == DRIVE) { gasT = .7f; brkT = 0; dDist += Math.abs(v.speed()) * dt; } int n = 25; if (dFrames < n) return;
        platform.log("DEMO step " + dStep + " state " + state + " " + v.s.id + " at " + Math.round(v.p[0]) + "," + Math.round(v.p[2]) + " speed " + Math.round(v.speed() * 3.6f) + " km/h, moved " + Math.round(dDist) + " m, " + Math.round((System.nanoTime() - dT) / 1e6f / dFrames) + " ms a frame, gl error " + Gdx.gl.glGetError() + ", " + mem()); dFrames = 0; dT = System.nanoTime(); clearTouch();
        final float[][] at = {{2890, 1785, 5.2f}, {2144, 5930, .7f}, {6128, 6350, 2}}; final String[] nm = {"mountains", "marsh", "dunes"};
        switch (dStep++) { case 0: openShop(); break; case 1: state = GARAGE; car = 3; paint = paints[car]; spawnGarage(); startDrive(false); break; case 2: openJobs(); break; case 3: jobs.take(jobs.offers.get(1)); flags(); state = DRIVE; jobs.act(); break; case 4: state = MAP; way = jobs.route.line(v.p[0], v.p[2]); break; case 5: state = DRIVE; r.quality(quals[qual = Math.min(2, qual + 1)]); break; case 6: case 7: case 8: { final float[] a = at[dStep - 7]; tod = (tod + 1) % 3; weather = dStep % 3; setSky(true); travel(a[0], a[1], nm[dStep - 7], new Runnable() { public void run() { v.place(a[0], a[1], a[2]); camInit = false; state = DRIVE; } }); break; } case 9: r.quality(quals[qual = 2]); break; default: platform.log("DEMO DONE"); demo = null; }
    }
    private static String mem() { Runtime r = Runtime.getRuntime(); return (r.totalMemory() - r.freeMemory() >> 20) + " of " + (r.maxMemory() >> 20) + " MB"; }
    private void splash(float p, String t) { Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0); Gdx.gl.glClearColor(.035f, .05f, .085f, 1); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT); ui.begin(); ui.text("JAINZ OFFROAD", ui.W / 2, 286, 76, 0, WHITE, 1); ui.rect(ui.W / 2 - 180, 402, 360, 4, WHITE, .16f); ui.rect(ui.W / 2 - 180, 402, 360 * p, 4, AMBER, 1); ui.text(t, ui.W / 2, 424, 24, 0, ICE, .8f); ui.end(); }
    /** go somewhere else: the land there is made first, with a loading bar */
    private float goX, goZ; void travel(float x, float z, String text, Runnable then) { state = TRAVEL; goX = x; goZ = z; arrive = then; travelText = text; w.centre(x, z, false); askMax = Math.max(1, w.waiting()); }
    private void travelling() { w.install(12); if (w.broken != null) throw new RuntimeException(w.broken); if (!w.busy() && (w.cx != goX || w.cz != goZ || !w.ready(goX, goZ))) w.centre(goX, goZ, false); if (!w.busy()) { Runnable a = arrive; arrive = null; jobs.places.near(w.cx, w.cz); a.run(); return; } splash((r == null || v == null ? .7f : 0) + (r == null || v == null ? .3f : 1) * (1 - w.waiting() / (float) askMax), travelText); }
    void toGarage(final int site) { home = site; Places.Place p = jobs.places.all[site]; travel(p.bx, p.bz, w.sites[site].name, new Runnable() { public void run() { spawnGarage(); flags(); state = GARAGE; offYaw = offPitch = 0; if (again) { again = false; startDrive(true); } } }); }
    int garageNear(float x, float z) { int b = 0; float bd = 1e9f; for (int i = 0; i < w.sites.length; i++) if (w.sites[i].kind == 1) { float d = (float) Math.hypot(w.sites[i].x - x, w.sites[i].z - z); if (d < bd) { bd = d; b = i; } } return b; }
    void flags() { r.flags.clear(); if (jobs.job != null && jobs.route.on) { boolean away = jobs.job.kind != Jobs.GOODS && jobs.stage == 0; r.flags.add(new float[]{jobs.route.tx + (away ? 3.4f : 0), jobs.route.tz + (away ? 1 : 0)}); } }
    void spawnGarage() { Places.Place p = jobs.places.all[home]; jobs.drop(); jobs.sim.all.clear(); v = new Vehicle(w, shop.fit(car)); v.place(p.bx, p.bz, p.yaw); for (int i = 0; i < 360; i++) v.step(); r.veh = v; jobs.player(v); mudOn = snowOn = wetOn = 0; r.lugCentre(1e6f, 0); }
    private void takeOver(float x, float z, float yaw) { Vehicle n = new Vehicle(w, shop.fit(car)); n.place(x, z, yaw); v = n; v.fragile = damageOn; r.veh = v; jobs.player(v); for (int i = 0; i < 120; i++) v.step(); camInit = false; acc = 0; clearTouch(); tilt.centre(); }
    void startDrive(boolean resume) {
        jobs.drop(); if (!resume) { takeOver(v.p[0], v.p[2], v.yaw()); state = DRIVE; if (jobs.done == 0) say("Pick a job. The main work is hauling goods and pulling out stuck cars.", 7); return; }
        final float x = pref.getFloat("x"), z = pref.getFloat("z"); travel(x, z, "Back to where you were", new Runnable() { public void run() { takeOver(x, z, pref.getFloat("yaw")); v.fuel = Math.min(v.s.fuelL, pref.getFloat("fuel", 99)); v.damage = pref.getFloat("dmg", 0); state = DRIVE; int j = pref.getInteger("job", -1); if (j >= 0) { jobs.list(pref.getFloat("ox"), pref.getFloat("oz")); listDone = jobs.done; jobs.again(j, pref.getInteger("stage", 0), pref.getFloat("care", 1)); jobs.helped = pref.getBoolean("helped", false); flags(); }
            else { heavy.resume(pref); flags(); } } });
    }
    /** out of the garage at another place */
    void startAt(float x, float z, float yaw) { jobs.drop(); takeOver(x, z, yaw); state = DRIVE; }
    void say(String s, float t) { msg = s; msgT = t; }
    private void clearTouch() { java.util.Arrays.fill(own, 0); pull = letOut = false; steerT = gasT = brkT = 0; }
    void save() { if (pref == null) return; heavy.save(pref); shop.save(pref); mini.save(pref); pref.putInteger("car", car); paints[car] = paint; for (int i = 0; i < paints.length; i++) pref.putInteger("paint." + specs[i].id, paints[i]); pref.putBoolean("own.first", true); pref.putString("plate", plate.text()); pref.putInteger("quality", qual); pref.putInteger("time", tod); pref.putInteger("steer", steerMode); pref.putInteger("tilt", tilt.feel); pref.putInteger("weather", weather); pref.putBoolean("sound", sound); pref.putBoolean("damage", damageOn); pref.putInteger("sites", (int) found); pref.putLong("places", found); pref.putInteger("spawn", spawns.last); pref.putInteger("home", home); pref.putInteger("cash", jobs == null ? 0 : jobs.cash); pref.putBoolean("free", jobs == null || jobs.free); pref.putInteger("done", jobs == null ? 0 : jobs.done); if (feelSet) { pref.putInteger("stiff", feel.stiff); pref.putInteger("vibe", feel.vibe); } pref.putInteger("cam", camMode); pref.putBoolean("fps", showFps); pref.putBoolean("help", help); pref.putInteger("shape", shape); if (v != null && (state == DRIVE || state == JOBS || state == MAP || back == DRIVE) && state != LOAD && state != TRAVEL && state != GARAGE && state != SHOP) { pref.putInteger("job", jobs.job == null ? -1 : jobs.offers.indexOf(jobs.job)); pref.putInteger("stage", jobs.stage); if (jobs.job == null || jobs.job.mission < 0) pref.putFloat("care", jobs.care); pref.putBoolean("helped", jobs.helped); pref.putFloat("ox", jobs.ox); pref.putFloat("oz", jobs.oz); pref.putFloat("x", v.p[0]); pref.putFloat("z", v.p[2]); pref.putFloat("yaw", v.yaw()); pref.putFloat("fuel", v.fuel); pref.putFloat("dmg", v.damage); pref.putInteger("scar", car); } pref.flush(); }
    @Override public void pause() { if (snd != null) snd.paused = true; clearTouch(); kL = kR = kU = kD = false; pads.pad.release(); if (tiltOn) { tiltOn = false; platform.tilt(null); } platform.feel(Feel.NOTHING, false); save(); }
    private boolean checkGl; @Override public void resume() { if (snd != null) snd.paused = false; checkGl = true; }
    /** another screen, a window pulled bigger, or a new surface: sizes are read afresh in every picture, so only lost picture memory needs care */
    @Override public void resize(int w, int h) { checkGl = true; platform.log("window " + w + "x" + h); }
    private boolean again; int shape; static final String[] SHAPE = {"Full screen", "16:9"};
    /** Android may throw the picture memory away while the game is in the background */
    private void rebuild() { platform.log("picture memory was lost, made again"); boolean out = state == DRIVE || state == MAP || state == JOBS || (state == MENU && back == DRIVE); if (out) save(); again |= out; arrive = null; msgT = 0; ui = new Ui(); r = null; loadStep = -1; w.listener = null; if (worldReady) { w.forget(); jobs.drop(); } state = LOAD; }
    @Override public void dispose() { if (snd != null) snd.stop(); }

    /** keep it smooth: draw fewer pixels when the phone can't keep up */
    private void adapt() { float ms = (paced > 0 ? paced : Gdx.graphics.getDeltaTime()) * 1000; frameMs += (Math.min(100, ms) - frameMs) * .05f; if (state == DRIVE) r.pace.adapt(r, ms, mayMs); }

    // ------------------------------------------------------------------ driving
    private void drive(float dt) {
        if (steerMode == 2) steerT = tilt.step(dt);
        pads.pedals(dt);
        float st = steerMode == 1 && !pads.on() ? ((held(C_RIGHT) || kR ? 1 : 0) - (held(C_LEFT) || kL ? 1 : 0)) : steerT; if (kL || kR) st = (kR ? 1 : 0) - (kL ? 1 : 0); float rate = Math.abs(st) < Math.abs(steer) ? 7f : 3.4f; if ((steerMode != 1 || pads.on()) && !kL && !kR) rate = 12; steer += Math.max(-rate * dt, Math.min(rate * dt, st - steer));
        float gt = kU ? 1 : gasT, bt = kD ? 1 : brkT; gas += Math.max(-6 * dt, Math.min((pads.on() ? 9 : 2.6f) * dt, gt - gas)); brk += Math.max(-8 * dt, Math.min((pads.on() ? 12 : 4.5f) * dt, bt - brk));
        v.help = help; pedals.step(v, gas, brk, pull || letOut || hand, dt); v.steerIn = -steer; v.throttle = pedals.gas; v.brake = pedals.brake; v.handbrake = hand; v.winchCmd = pull ? 1 : letOut ? -1 : 0; if (gas > .05f && hand && msgT <= 0) say("Handbrake is on", 1.5f);
        if (ai == null || ai.w() != w) ai = new AutoDrive(w);
        if (ai.on() && v.gearMode < 0 && v.throttle > 0 && !ai.auto) v.gearMode = 1; if (ai.auto && ai.to != null && mini.arrived != reached) ai.stop(); reached = mini.arrived; ai.to = mini.waypoint() ? mini.active() : null;
        if (ai.update(v, jobs, held(C_STEER) || held(C_LEFT) || held(C_RIGHT) || kL || kR || pads.steers(), st, gt, bt, hand, dt)) { pedals.clear(); gas = ai.auto ? v.throttle : gas; brk = v.brake; if (ai.auto) steer = -v.steerIn; }
        if (ai.say != null) { say(ai.say, ai.sayT); ai.say = null; }
        acc += dt; int n = 0; while (acc >= Vehicle.DT && n++ < 14) { jobs.sim.step(); acc -= Vehicle.DT; } if (n >= 14) acc = 0; if (w.side.knock(v.p[0] + v.m[6] * v.s.length * .4f, v.p[2] + v.m[8] * v.s.length * .4f, v.s.width * .62f) && snd != null) snd.hit = Math.max(snd.hit, .25f);
        for (Vehicle o : jobs.sim.all) if (o == v || Math.hypot(o.p[0] - v.p[0], o.p[2] - v.p[2]) < 60) parts.wheels(o, dt); parts.step(dt); r.stampTread(v); int st0 = jobs.stage; Jobs.Job j0 = jobs.job; float tx = jobs.route.tx; jobs.update(dt); if (jobs.say != null) { say(jobs.say, jobs.sayT); jobs.say = null; } if (j0 != jobs.job || tx != jobs.route.tx) { flags(); if (j0 != jobs.job) save(); }
        float sp = Math.abs(v.speed()), work = 0, sn = 0; for (int i = 0; i < 4; i++) if (v.touch[i]) { work += v.wheelMud[i] * (sp * .3f + Math.abs(v.slip[i]) * .6f); sn += v.wheelSnow[i] * (sp * .25f + Math.abs(v.slip[i]) * .4f); } mudOn = Math.min(1, mudOn + work * dt * .010f); snowOn = Math.min(1, snowOn + sn * dt * .0055f); shed(sp, dt); wetOn = Math.min(1, wetOn + v.hullWater * dt * .8f); if (v.hullWater > .25f) { mudOn = Math.max(.15f, mudOn - dt * .05f); snowOn = Math.max(0, snowOn - dt * .15f); } if (r.rain * (1 - r.snowHere) > .05f) { float wash = dt * r.rain * (1 - r.snowHere); mudOn = Math.max(Math.min(mudOn, .12f), mudOn - wash * .006f); snowOn = Math.max(0, snowOn - wash * .012f); } wetOn = Math.max(0, wetOn - dt * .01f);
        if (v.hit > 2 && shake < v.hit * .02f) { shake = Math.min(.22f, v.hit * .022f); snd.hit = Math.min(1, v.hit * .10f); }
        // places, pump, hints
        for (int i = 0; i < w.sites.length; i++) if ((found >> i & 1) == 0 && Math.hypot(v.p[0] - w.sites[i].x, v.p[2] - w.sites[i].z) < 30) { found |= 1L << i; if (msgT <= 0) say(w.sites[i].name + " found. " + Long.bitCount(found) + " of " + w.sites.length + ".", 5); save(); }
        Places.Place pl = jobs.places.near(v.p[0], v.p[2]); if (sp < 1 && pl != null && pl.pump && Math.hypot(v.p[0] - pl.px, v.p[2] - pl.pz) < 7.5f && (v.fuel < v.s.fuelL - 1 || v.damage > .01f)) { v.fuel = Math.min(v.s.fuelL, v.fuel + 25 * dt); v.damage = Math.max(0, v.damage - .3f * dt); msg = "Refuelling and repairing"; msgT = .6f; }
        boolean spinning = gas > .3f && sp < .5f && Math.abs(v.spin[0]) + Math.abs(v.spin[1]) + Math.abs(v.spin[2]) + Math.abs(v.spin[3]) > 5; stuckT = spinning ? stuckT + dt : Math.max(0, stuckT - dt * 2);
        String slope = slopes.step(v, dt); if (slope != null && !ai.auto) { say(slope, 5); stuckT = -6; }
        if (stuckT > 2.5f && msgT <= 0) { if (v.drive != Vehicle.L4) say("Stuck? Try 4L and gentle gas.", 5); else if (!v.lockers) say("Lock the diffs so all four wheels turn.", 5); else say("Rock back and forth, or hook the winch to a tree.", 5); stuckT = -6; }
        if (v.m[4] < .25f && sp < 1 && msgT <= 0) say("On its side. Recover is in the menu.", 4); if (!v.engineOn && msgT <= 0) say(v.fuel <= 0 ? "Out of fuel. The menu can tow you to a garage." : v.flood > 0 ? "Water in the engine. Get it out of the deep part." : "Starting", 2); msgT -= dt; saveT += dt; if (saveT > 20) { saveT = 0; save(); }
        // sound
        float sl = 0; for (int i = 0; i < 4; i++) sl += v.touch[i] ? Math.abs(v.slip[i]) + Math.abs(v.latSlip[i]) : 0; snd.on = sound; snd.cyl = v.s.id.equals("pickup") || v.s.id.equals("mini") ? 4 : 6; snd.rpm = v.engineOn ? v.rpm : 0; snd.load = v.thrEff; snd.speed = sp; snd.slip = sl / 4; snd.snow = (v.wheelSnow[0] + v.wheelSnow[3]) / 2; snd.mud = (v.wheelMud[0] + v.wheelMud[3]) / 2; snd.ice = v.wheelIce[0]; snd.winch = v.winchOn && v.winchCmd != 0 ? .4f + v.ropeF / v.s.winchN * .6f : 0; snd.whine = sp * (v.drive == Vehicle.L4 ? 95 : 24); snd.scrape = v.scrape; snd.water = Math.min(1, v.hullWater * Math.min(1, sp)); 
        chase(dt);
    }
    /** off the snow the car sheds it: the wind takes the loose part, warm air melts the rest; dry mud flakes off slowly */
    private void shed(float sp, float dt) {
        float cold = 0, wet = 0; for (int i = 0; i < 4; i++) { cold += v.wheelSnow[i] / 4; wet += v.wheelMud[i] / 4; } float air = World.b(w.snow, v.p[0], v.p[2]), warm = Math.max(0, 1 - Math.max(cold, air) * 4), sand = v.wheelSand[0];
        if (snowOn > 0 && warm > 0) { float m = Math.min(snowOn, warm * dt * (.016f + .0022f * Math.min(20, sp) + .03f * sand)); snowOn -= m; wetOn = Math.min(1, wetOn + m * .7f); }
        if (mudOn > .12f && wet < .05f && v.hullWater <= 0) mudOn -= dt * (.0006f + .00022f * Math.min(20, sp)) * mudOn;
    }
    private boolean held(int c) { for (int o : own) if (o == c) return true; return false; }

    private void chase(float dt) {
        float[] m = v.m; float sp = v.speed(); offIdle += dt; if (offIdle > 2.2f && Math.abs(sp) > 1.5f) { offYaw *= 1 - 1.6f * dt; offPitch *= 1 - 1.6f * dt; }
        float yaw = v.yaw(); float want = yaw; if (v.gearMode < 0 && sp < -1.5f && false) want += Math.PI; if (!camInit) { camYaw = want; camInit = true; for (int k = 0; k < 3; k++) cl[k] = v.p[k]; cp[0] = v.p[0]; cp[1] = v.p[1]; cp[2] = v.p[2]; } float d = (float) Math.atan2(Math.sin(want - camYaw), Math.cos(want - camYaw)); camYaw += d * Math.min(1, dt * 3.2f);
        if (camMode >= 2) { Spec s = v.s; boolean seat = camMode == 3; float px_ = seat ? s.helm[0] : 0, py_ = seat ? s.eyeY() : s.helm[1] + .24f, pz = seat ? s.eyeZ() : s.helm[2] + .62f; r.cam[0] = v.wx(px_, py_, pz); r.cam[1] = v.wy(px_, py_, pz); r.cam[2] = v.wz(px_, py_, pz); float a = -offYaw, c = (float) Math.cos(a), si = (float) Math.sin(a); for (int k = 0; k < 3; k++) { r.camDir[k] = m[6 + k] * c + m[k] * si + m[3 + k] * ((seat ? -.17f : -.10f) + offPitch); r.camUp[k] = m[3 + k]; } r.fov = 66; }
        else {
            float dist = (camMode == 0 ? 1.30f : 2.05f) * v.s.length, high = camMode == 0 ? .30f : .36f; for (int k = 0; k < 3; k++) cl[k] += (v.p[k] - cl[k]) * (cl[0] == 0 ? 1 : Math.min(1, dt * (k == 1 ? 7 : 22))); if (Math.abs(cl[0] - v.p[0]) > 6) for (int k = 0; k < 3; k++) cl[k] = v.p[k];
            float a = camYaw - offYaw, e = Math.max(-.12f, Math.min(1.2f, high + offPitch)); float cx = cl[0] - (float) (Math.sin(a) * Math.cos(e)) * dist, cz = cl[2] - (float) (Math.cos(a) * Math.cos(e)) * dist, cy = cl[1] + .55f + (float) Math.sin(e) * dist; float gy = Math.max(w.base(cx, cz), w.base((cx + cl[0]) / 2, (cz + cl[2]) / 2)) + .75f; if (w.waterDepth(cx, cz) > 0) gy = Math.max(gy, w.waterAt(cx, cz) + .5f); if (cy < gy) cy = gy;
            r.cam[0] = cx; r.cam[1] = cy; r.cam[2] = cz; float ahead = .9f; r.camDir[0] = cl[0] + (float) Math.sin(a) * ahead - cx; r.camDir[1] = cl[1] + .62f - cy; r.camDir[2] = cl[2] + (float) Math.cos(a) * ahead - cz; r.camUp[0] = 0; r.camUp[1] = 1; r.camUp[2] = 0; r.fov = 52 + Math.min(13, Math.abs(sp) * .55f);
        }
        if (shake > .001f) { for (int k = 0; k < 3; k++) r.cam[k] += (float) Math.sin(time * 71 + k * 2) * shake * .35f; shake *= 1 - 7 * dt; }
        r.camVel[0] = v.v[0]; r.camVel[1] = v.v[1]; r.camVel[2] = v.v[2]; r.hideBody = false;
    }
    private void garage(float dt) { turn += dt * .10f; float a = turn + .5f - offYaw, dist = v.s.length * 1.42f, h = .24f + offPitch * .5f; h = Math.max(.05f, Math.min(.7f, h)); float c = (float) Math.cos(h); r.cam[0] = v.p[0] + (float) Math.sin(a) * dist * c; r.cam[2] = v.p[2] + (float) Math.cos(a) * dist * c; r.cam[1] = Math.max(w.base(r.cam[0], r.cam[2]) + .5f, v.p[1] + .1f + (float) Math.sin(h) * dist); float side = .55f; r.camDir[0] = v.p[0] - r.cam[0]; r.camDir[2] = v.p[2] - r.cam[2]; float rx = -r.camDir[2] / dist, rz = r.camDir[0] / dist; r.camDir[0] -= rx * side; r.camDir[2] -= rz * side; r.camDir[1] = v.p[1] - .12f - r.cam[1]; r.camUp[0] = r.camUp[2] = 0; r.camUp[1] = 1; r.fov = 46; for (int k = 0; k < 3; k++) r.camVel[k] = 0; snd.on = sound; snd.rpm = v.rpm = 760; snd.load = 0; snd.speed = snd.slip = snd.winch = snd.whine = snd.water = 0; parts.step(dt); if (time % .1f < dt) { } r.stampTread(v); }

    // ---- weather: clear, mist, storm, or going from one to the next
    static final String[] WEATHER = {"Clear", "Mist", "Storm", "Changing"}; float stormN, mistN, skySt = -1, skyMi, skyT, boltT = 6, wxT; private Env sky;
    void setSky(boolean now) { if (now) { float[] t = target(); stormN = t[0]; mistN = t[1]; r.wet = stormN; } skySt = stormN; skyMi = mistN; r.time(Env.all()[tod].under(stormN, mistN)); }
    private float[] target() { switch (weather) { case 0: return new float[]{0, 0}; case 1: return new float[]{0, 1}; case 2: return new float[]{1, .35f}; default: float t = wxT % 600; return t < 200 ? new float[]{0, 0} : t < 330 ? new float[]{.15f, 1} : t < 520 ? new float[]{1, .3f} : new float[]{.1f, .8f}; } }
    private void weather(float dt) {
        wxT += dt; float[] t = target(); float k = weather == 3 ? dt / 40 : dt / 5; stormN += Math.max(-k, Math.min(k, t[0] - stormN)); mistN += Math.max(-k, Math.min(k, t[1] - mistN)); skyT += dt; if (skyT > .8f && Math.abs(stormN - skySt) + Math.abs(mistN - skyMi) > .012f) { skyT = 0; setSky(false); }
        r.rain = Math.max(0, (stormN - .35f) / .65f); r.mist = mistN; r.wet += Math.max(-dt / 90, Math.min(dt / 14, (r.rain > .05f ? Math.min(1, r.rain * 1.4f) : 0) - r.wet)); w.rainWet = r.wet * (1 - r.snowHere); if (snd != null) snd.rain = r.rain * (1 - r.snowHere);
        r.flash *= Math.max(0, 1 - dt * 9); if (stormN > .8f && (boltT -= dt) < 0) { boltT = 9 + (float) Math.random() * 20; r.flash = tod == 1 ? .30f : .8f; if (snd != null) snd.thunder = .5f + (float) Math.random() * .5f; } else if (r.flash > .02f && r.flash < .05f && boltT > 9 && Math.random() < .3) r.flash = .35f;
    }

    private void scene(float dt) {
        weather(dt);
        float l = (float) Math.sqrt(r.camDir[0] * r.camDir[0] + r.camDir[1] * r.camDir[1] + r.camDir[2] * r.camDir[2]); for (int k = 0; k < 3; k++) r.camDir[k] /= l; float[] b = r.body, m = v.m; float ex = state == DRIVE ? (float) acc : 0; // carry the truck forward to the exact moment being drawn
        carry(v, ex, b); int k0 = 0; while (r.looks.size() > jobs.sim.all.size()) r.looks.remove(r.looks.size() - 1); for (Vehicle o : jobs.sim.all) { Renderer.Look q; if (k0 < r.looks.size()) q = r.looks.get(k0); else r.looks.add(q = new Renderer.Look()); k0++; q.v = o; carry(o, ex, q.m); boolean own_ = o == v; q.load = own_ ? jobs.loadOn : o == jobs.trailer && o.cargo > 0 ? jobs.loadOnTrailer : null; q.lx = own_ ? 0 : o.cargoX; q.ly = own_ ? jobs.loadY : jobs.big.deck(); q.lz = own_ ? jobs.loadZ : -.15f; q.paint = own_ ? PAINT[paint] : o == jobs.trailer ? TRAILER : PAINT[1 + Math.abs(o.s.id.hashCode() + jobs.done) % 5]; float sn = World.b(w.snow, o.p[0], o.p[2]), md = World.b(w.mud, o.p[0], o.p[2]); q.mud = own_ ? mudOn : Math.max(mudOn * .7f, .15f + .5f * md); q.snow = own_ ? snowOn : o == jobs.trailer ? snowOn * .8f : Math.min(.6f, sn); q.wet = own_ ? wetOn : 0; q.lamps = own_ ? lamps && (v.fuel > 0 || state != DRIVE) : o != jobs.trailer; q.bar = own_ && bar; q.brake = own_ ? state == DRIVE && brk > .05f : o.brake > .1f; q.rev = o.gearMode < 0; } r.snowHere += (Math.min(1, w.plane(World.P_SNOW, r.cam[0], r.cam[2]) * 4) - r.snowHere) * Math.min(1, dt * .5f + (tick < 5 ? 1 : 0));
        r.time = time; r.dt = dt; r.speed = state == DRIVE ? Math.abs(v.speed()) : 0; r.lampsOn = lamps && (v.fuel > 0 || state != DRIVE); r.barOn = bar; r.braking = state == DRIVE && v.brake > .05f; r.reverse = v.gearMode < 0; r.paint = PAINT[paint]; for (int i = 0; i < 4; i++) { r.wake[i * 4] = v.cx[i]; r.wake[i * 4 + 1] = v.cz[i]; r.wake[i * 4 + 2] = v.wheelWater[i] > .02f ? Math.min(1, Math.abs(v.spin[i]) * .06f + Math.abs(v.speed()) * .1f) : 0; }
        try { r.render(); } catch (RuntimeException e) { if (qual == 0) throw e; platform.log("picture setting " + quals[qual].name + " failed: " + e.getMessage()); while (Gdx.gl.glGetError() != 0) { } qual--; r.quality(quals[qual]); say("Picture set to " + quals[qual].name, 4); return; }
        if (!seen && state != LOAD && frames++ == 5) { seen = true; int e = Gdx.gl.glGetError(); platform.log("READY, picture " + quals[qual].name + " " + r.W + "x" + r.H + ", hdr " + r.hdr + ", error " + e); if (e != 0) platform.log("GL ERROR 0x" + Integer.toHexString(e) + " in the first pictures"); }
    } private boolean seen; private int frames;

    static final float[] TRAILER = {.10f, .11f, .12f};
    /** where a body is at the exact moment being drawn */
    private static void carry(Vehicle v, float ex, float[] b) { float[] m = v.m; for (int c = 0; c < 3; c++) { float ox = v.om[1] * m[c * 3 + 2] - v.om[2] * m[c * 3 + 1], oy = v.om[2] * m[c * 3] - v.om[0] * m[c * 3 + 2], oz = v.om[0] * m[c * 3 + 1] - v.om[1] * m[c * 3]; b[c * 4] = m[c * 3] + ox * ex; b[c * 4 + 1] = m[c * 3 + 1] + oy * ex; b[c * 4 + 2] = m[c * 3 + 2] + oz * ex; b[c * 4 + 3] = 0; } for (int k = 0; k < 3; k++) b[12 + k] = v.p[k] + v.v[k] * ex; b[15] = 1; }

    // ------------------------------------------------------------------ screens
    /** how far buttons stay from the left (0) or right (1) edge: clear of the camera hole and of round corners */
    private float side(int i) { float k = ui.W / Gdx.graphics.getWidth(), c = platform.edge(2) * k, r = c > 12 ? c - (float) Math.sqrt(c * c - (c - 12) * (c - 12)) : 0; return Math.max(34, Math.max(platform.edge(i) * k + 22, r + 14)); }
    float L() { return side(0); } float R() { return ui.W - side(1); }
    private void chip(String ic, String t, float x, float y, float w_, float h, boolean on, float[] col) { ui.panel(x, y, w_, h, 18, on ? col : INK, on ? .92f : .46f); float[] c = on ? INK : WHITE; if (ic != null) ui.icon(ic, x + w_ / 2 - 21, y + (t == null ? h / 2 - 21 : 9), 42, 42, c, 1); if (t != null) ui.text(t, x + w_ / 2, ic == null ? y + h / 2 - 17 : y + h - 28, ic == null ? 30 : 20, 0, c, 1); }
    // places of the buttons on the driving screen
    private float wheelX() { return L() + 138; } static final float WY = 566, WR = 122;
    private float bx(int i) { return ui.W / 2 - 196 + i * 100; } static final float BY = 612, BS = 88;
    private void hud(float dt) {
        float l = L(), rr = R(); float sp = Math.abs(v.speed()) * 3.6f;
        // dash
        ui.panel(l - 14, 12, 196, 132, 22, INK, .40f);
        ui.text(String.valueOf(Math.round(sp)), l + 84, 20, 74, 1, WHITE, 1); ui.text("km/h", l + 92, 62, 22, -1, ICE, .9f); ui.text(v.gearMode < 0 ? "R" : v.gearMode == 0 ? "N" : "D" + v.gear, l + 92, 32, 30, -1, AMBER, 1);
        float rp = Math.min(1, v.rpm / v.s.redline); ui.rect(l, 100, 168, 5, WHITE, .18f); ui.rect(l, 100, 168 * rp, 5, rp > .92f ? RED : WHITE, .9f); ui.icon("fuel", l - 2, 113, 24, 24, WHITE, .85f); float f = v.fuel / v.s.fuelL; ui.rect(l + 28, 122, 54, 5, WHITE, .18f); ui.rect(l + 28, 122, 54 * f, 5, f < .15f ? RED : GREEN, 1); ui.icon("engine", l + 92, 113, 24, 24, WHITE, .85f); ui.rect(l + 121, 122, 47, 5, WHITE, .18f); ui.rect(l + 121, 122, 47 * (1 - v.damage), 5, v.damage > .5f ? RED : GREEN, 1);
        mini.update(dt); mini.draw(ui, l + 10, mapTex);
        heavy.hud();
        // where to go
        String t0 = null; float gx = 0, gz = 0, far = 0; if (jobs.job != null) { t0 = jobs.head(); gx = jobs.gx; gz = jobs.gz; far = jobs.left; } else if (mini.waypoint()) { t0 = mini.name(); gx = mini.gx; gz = mini.gz; far = mini.left; } else { float bd = 1e9f; for (int i = 0; i < w.sites.length; i++) if ((found >> i & 1) == 0) { float d = (float) Math.hypot(w.sites[i].x - v.p[0], w.sites[i].z - v.p[2]); if (d < bd) { bd = d; t0 = w.sites[i].name; gx = w.sites[i].x; gz = w.sites[i].z; far = d; } } }
        boolean both = jobs.job != null && mini.waypoint(); if (t0 != null) heading(t0, gx, gz, far, 20, jobs.job == null && mini.waypoint() ? MiniMap.PINK : AMBER);
        if (both) heading(mini.name(), mini.gx, mini.gz, mini.left, 64, MiniMap.PINK);
        if (pads.on()) { pads.hud(); message(both ? 112 : 82, .62f); if (showFps) ui.text(Math.round(1000 / Math.max(1, frameMs)) + " fps  " + r.W + "x" + r.H, l + 262, 112, 20, -1, WHITE, .8f); return; }
        // top right
        chip("menu", null, rr - 64, 20, 64, 64, false, AMBER); chip("map", null, rr - 138, 20, 64, 64, false, AMBER); chip("cam", null, rr - 212, 20, 64, 64, false, AMBER); chip("light", null, rr - 286, 20, 64, 64, lamps, bar && lamps ? WHITE : AMBER); chip(null, "JOBS", rr - 384, 20, 88, 64, jobs.job != null, AMBER);
        // steering
        if (steerMode == 0) { boolean h = held(C_STEER); ui.icon("dot", wheelX() - WR, WY - WR, 2 * WR, 2 * WR, INK, h ? .62f : .50f); if (h) ui.icon("ring", wheelX() - WR - 3, WY - WR - 3, 2 * WR + 6, 2 * WR + 6, AMBER, 1); ui.spun("wheel", wheelX(), WY, WR * 1.86f, WR * 1.86f, steer * 1.9f, WHITE, h ? 1 : .88f); } else if (steerMode == 1) { chip("left", null, l, 560, 118, 124, held(C_LEFT), AMBER); chip("right", null, l + 132, 560, 118, 124, held(C_RIGHT), AMBER); } else tiltBar(l);
        // pedals
        pedalUi("gas", rr - 112, 508, 112, 176, held(C_GAS) || kU, gas, AMBER); pedalUi("brake", rr - 262, 556, 134, 128, held(C_BRAKE) || kD, brk, RED);
        if (v.gearMode < 0) { ui.panel(rr - 236, 500, 82, 48, 14, AMBER, .95f); ui.text("R", rr - 195, 502, 40, 0, INK, 1); }      // the brake pedal drives backwards now
        // cruise control and auto drive
        if (ai != null) { chip(null, null, rr - 104, 320, 96, 72, ai.cruise, AMBER); ui.text("CRUISE", rr - 56, ai.cruise ? 326 : 342, 22, 0, ai.cruise ? INK : WHITE, 1); if (ai.cruise) ui.text("" + Math.round(ai.set), rr - 56, 348, 36, 0, INK, 1); chip(null, "AUTO", rr - 104, 404, 96, 72, ai.auto, AMBER); }
        // transfer case, diffs, winch, handbrake
        String[] dn = {"2H", "4H", "4L"}; chip(null, dn[v.drive], bx(0), BY, BS, BS, v.drive == Vehicle.L4, AMBER); chip("lock", "DIFFS", bx(1), BY, BS, BS, v.lockers, AMBER); chip("winch", v.winchOn ? "RELEASE" : "WINCH", bx(2), BY, BS, BS, v.winchOn, AMBER); chip("hand", "PARK", bx(3), BY, BS, BS, hand, RED); if (v.trailer != null) chip("recover", "TRAILER", bx(4), BY, BS, BS, true, AMBER); String act = v.winchOn && jobs.other == null ? null : jobs.action(); if (act != null && !v.winchOn) { ui.panel(ui.W / 2 - 150, 502, 300, 92, 26, AMBER, 1); ui.text(act, ui.W / 2, 522, 46, 0, INK, 1); }
        if (v.winchOn) { float bx = ui.W / 2 - 150; ui.panel(bx, 500, 196, 96, 22, pull ? AMBER : INK, pull ? .95f : .60f); ui.text("PULL", bx + 98, 512, 44, 0, pull ? INK : WHITE, 1); ui.text("hold", bx + 98, 562, 20, 0, pull ? INK : ICE, 1); ui.panel(bx + 206, 500, 94, 96, 22, letOut ? AMBER : INK, letOut ? .95f : .60f); ui.text("OUT", bx + 253, 530, 30, 0, letOut ? INK : WHITE, 1); float t = Math.min(1, v.ropeF / v.s.winchN); ui.rect(bx, 488, 300, 5, WHITE, .2f); ui.rect(bx, 488, 300 * t, 5, t > .9f ? RED : AMBER, 1); }
        message(both ? 112 : 82, .62f);
        if (showFps) ui.text(Math.round(1000 / Math.max(1, frameMs)) + " fps  " + r.W + "x" + r.H + "  " + r.draws + " draws  " + r.tris / 1000 + "k", l + 4, 342, 20, -1, WHITE, .8f);
    }
    /** dark plate like the other buttons, coloured from the bottom up as far as it is pressed */
    private void pedalUi(String ic, float x, float y, float w_, float h, boolean on, float much, float[] col) { ui.panel(x, y, w_, h, 20, INK, on ? .66f : .50f); if (much > .02f) { float f = Math.max(40, h * Math.min(1, much)); ui.panel(x, y + h - f, w_, f, 20, col, .92f); } ui.icon(ic, x + 5, y + 5, w_ - 10, h - 10, WHITE, on ? 1 : .9f); }
    /** how far the phone is turned, and the button that calls this angle straight ahead */
    private void tiltBar(float l) {
        ui.panel(l, 548, 250, 50, 20, INK, .50f); float m = l + 125, x = m + 106 * Math.max(-1, Math.min(1, steer)); ui.rect(m - 106, 571, 212, 4, WHITE, .35f); ui.rect(Math.min(m, x), 569, Math.abs(x - m), 8, AMBER, 1); ui.rect(m - 1.5f, 560, 3, 26, WHITE, .9f); ui.icon("dot", x - 13, 560, 26, 26, WHITE, 1);
        ui.panel(l, 608, 250, 76, 20, INK, .50f); ui.text("CENTRE", m, 629, 30, 0, WHITE, 1);
    }
    /** name and distance with an arrow that points the way */
    private void heading(String n, float gx, float gz, float far, float y, float[] col) { float a = (float) Math.atan2(gx - v.p[0], gz - v.p[2]), c = (float) Math.atan2(r.camDir[0], r.camDir[2]); String t = n + "  " + dist(far); float tw = ui.width(t, 24) + 66, tx = Math.min(ui.W / 2 - tw / 2, R() - 396 - tw); ui.panel(tx, y, tw, 40, 20, INK, .5f); ui.spun("arrow", tx + 24, y + 20, 20, 24, c - a, col, 1); ui.text(t, tx + 44, y + 7, 24, -1, WHITE, 1); }
    void openMap() { spawns.close(); state = MAP; way = jobs.route.on ? jobs.route.line(v.p[0], v.p[2]) : null; clearTouch(); }
    private void message(float y, float dark) { if (msgT > 0 && msg.length() > 0) { float a = Math.min(1, msgT * 2), sz = fit(msg, 28, ui.W - 120), tw = ui.width(msg, sz) + 48; ui.panel(ui.W / 2 - tw / 2, y, tw, 50, 24, INK, dark * a); ui.text(msg, ui.W / 2, y + 10 + (28 - sz) / 2, sz, 0, WHITE, a); } }
    private void garageUi() {
        float l = L(), rr = R(); Spec s = v.s; boolean mine = shop.owned(car); ui.panel(l - 14, 14, 330, 92, 22, INK, .46f); ui.text("JAINZ OFFROAD", l, 22, 40, -1, WHITE, 1); ui.text(w.sites[home].name + "   " + jobs.money() + "   " + jobs.done + (jobs.done == 1 ? " job done" : " jobs done"), l, 68, 24, -1, ICE, .9f); chip("menu", null, rr - 64, 20, 64, 64, false, AMBER); if (mine) chip("map", null, rr - 138, 20, 64, 64, false, AMBER);
        ui.panel(l, 372, 430, 314, 26, INK, .60f); Makers.Maker mk = s.maker(); if (mk != null) { Makers.badge(ui, mk, l + 24, 388, 68); ui.text(mk.slogan, l + 106, 437, 22, -1, ICE, 1); } String full = Makers.full(s); ui.text(full, l + 106, 386, fit(full, 44, 298), -1, WHITE, 1); wrap(s.blurb, l + 26, 476, 22, 380, WHITE);
        String at = ((car + 1) % specs.length + 1) + " of " + specs.length + (mine ? "" : ", not yours yet"); float aw = Math.max(86, ui.width(at, 22) + 36); ui.panel(l + 446, 554, aw, 36, 16, INK, .6f); ui.text(at, l + 446 + aw / 2, 560, 22, 0, mine ? WHITE : AMBER, 1);
        float pk = 0; for (float t : s.curve) pk = Math.max(pk, t); String[] k = {"Pull", "Weight", "Travel"}; float[] q = {pk / 520f, s.mass / 2500f, (s.droop + s.bump) / .32f}; String[] t = {Math.round(pk) + " Nm", Math.round(s.mass) + " kg", Math.round((s.droop + s.bump) * 100) + " cm"}; for (int i = 0; i < 3; i++) { float y = 544 + i * 29; ui.text(k[i], l + 26, y, 22, -1, WHITE, .75f); ui.rect(l + 110, y + 12, 200, 5, WHITE, .18f); ui.rect(l + 110, y + 12, 200 * Math.min(1, q[i]), 5, AMBER, 1); ui.text(t[i], l + 404, y, 22, 1, WHITE, 1); }
        for (int i = 0; i < PAINT.length; i++) { float x = l + 24 + i * 36, y = 643; float[] c = {(float) Math.sqrt(PAINT[i][0]), (float) Math.sqrt(PAINT[i][1]), (float) Math.sqrt(PAINT[i][2]), 1}; ui.icon("dot", x, y, 31, 31, c, 1); if (PAINT[i].length > 3) ui.icon("dot", x + 9, y + (PAINT[i][3] > 1 ? 1 : 7), 14, 9, WHITE, PAINT[i][3] > 1 ? 1 : .45f); if (i == paint) ui.icon("ring", x - 5, y - 5, 41, 41, AMBER, 1); }
        plate.show(ui, l, 310, 190, 50); ui.panel(l + 198, 316, 118, 38, 16, INK, .6f); ui.text("Tap to edit", l + 257, 323, 21, 0, WHITE, 1);
        chip("left", null, l + 446, 600, 86, 86, false, AMBER); chip("right", null, l + 542, 600, 86, 86, false, AMBER);
        if (!mine) { boolean ask = sure == CAR; int c = specs[car].price; ui.panel(rr - 270, 600, 270, 86, 26, jobs.can(c) ? AMBER : INK, jobs.can(c) ? 1 : .8f); if (ask) { ui.panel(rr - 270, 548, 270, 42, 18, INK, .7f); ui.text("Buy for $" + c + "?", rr - 135, 555, 24, 0, WHITE, 1); } ui.text(ask ? "Tap again" : "Buy $" + c, rr - 135, 618, 44, 0, jobs.can(c) ? INK : WHITE, 1); if (!jobs.can(c)) { ui.panel(rr - 270, 548, 270, 42, 18, INK, .6f); ui.text("$" + (c - jobs.cash) + " more to earn", rr - 135, 555, 24, 0, ICE, 1); } message(126, .8f); return; }
        ui.panel(rr - 536, 600, 250, 86, 26, INK, .72f); ui.text("Workshop", rr - 411, 610, 40, 0, WHITE, 1); ui.text(shop.fitted(car) + " of " + shop.most(car) + " parts", rr - 411, 654, 22, 0, ICE, 1); message(126, .8f);
        boolean can = pref.getFloat("x", 0) > 1 && pref.getInteger("scar", -1) == car; ui.panel(rr - 270, 600, 270, 86, 26, AMBER, 1); ui.text(can ? "Continue" : "Drive", rr - 135, 616, 48, 0, INK, 1); if (can) { ui.panel(rr - 270, 526, 270, 60, 22, INK, .6f); ui.text("Start at " + w.sites[home].name, rr - 135, 541, 26, 0, WHITE, 1); }
    }
    /** the phone's own keyboard; the answer may come on another thread */
    private void askPlate() { Gdx.input.getTextInput(new Input.TextInputListener() { public void input(String t) { typed = t; } public void canceled() { } }, "Number plate", plate.text(), "Up to 8 letters and digits"); }
    private void plateTyped() { String t = typed; if (t == null) return; typed = null; if (plate.set(t)) { save(); say("Your plate now says " + plate.text(), 3); } else say("A plate needs letters or digits", 3); }
    // ---- workshop: two columns of parts, bought with a second tap
    static final int CAR = 100; int sure = -1; float sureT; private float shopW() { return (R() - L() - 16) / 2; } private float shopX(int i) { return L() + (i & 1) * (shopW() + 16); } private float shopY(int i) { return 104 + (i >> 1) * 152; }
    private void shopUi() {
        float l = L(), rr = R(), cw = shopW(); ui.cover(INK, .62f); ui.text("Workshop", l, 18, 60, -1, WHITE, 1); boolean told = msgT > 0 && msg.length() > 0; if (specs[car].maker() != null) Makers.badge(ui, specs[car].maker(), l + 240, 24, 60); ui.text(told ? msg : Makers.full(specs[car]) + "   " + jobs.money(), l + 314, 40, told ? fit(msg, 28, rr - 204 - l - 314) : 30, -1, told ? AMBER : ICE, told ? Math.min(1, msgT * 2) : 1); ui.panel(rr - 190, 18, 190, 70, 22, AMBER, 1); ui.text("Back", rr - 95, 32, 38, 0, INK, 1);
        for (int i = 0; i < Upgrades.N; i++) {
            float x = shopX(i), y = shopY(i); boolean full = shop.full(car, i), built = Upgrades.builtIn(specs[car], i); int c = shop.price(car, i); boolean rich = jobs.can(c), ask = sure == i; ui.panel(x, y, cw, 142, 22, INK, .84f); ui.text(shop.name(car, i), x + 22, y + 10, 36, -1, WHITE, 1); float tx = x + 34 + ui.width(shop.name(car, i), 36);
            if (!built) for (int k = 0; k < Upgrades.steps(i); k++) ui.icon("dot", tx + k * 22, y + 24, 16, 16, k < shop.level[car][i] ? GREEN : WHITE, k < shop.level[car][i] ? 1 : .25f);
            wrap(shop.what(car, i), x + 22, y + 54, 22, cw - 244); String a = Upgrades.number(v.s, i); String nx = full ? a : a + ", then " + after[i]; ui.text(nx, x + 22, y + 108, fit(nx, 22, cw - 234), -1, full ? GREEN : AMBER, 1);
            float bx = x + cw - 194; if (full) ui.text("Fitted", bx + 87, y + 52, 34, 0, GREEN, 1); else { ui.panel(bx, y + 24, 174, 94, 22, ask ? AMBER : WHITE, ask ? 1 : rich ? .16f : .06f); ui.text(ask ? "Tap again" : "Buy $" + c, bx + 87, y + (ask ? 36 : 51), ask ? 28 : 36, 0, ask ? INK : WHITE, ask || rich ? 1 : .5f); if (ask) ui.text("$" + c, bx + 87, y + 70, 32, 0, INK, 1); }
        }
        float x = shopX(7), y = shopY(7); ui.text(shop.fitted(car) + " of " + shop.most(car) + " parts fitted", x + 22, y + 8, 30, -1, WHITE, 1); ui.text("Undamaged goods and no recovery each pay a tenth more.", x + 22, y + 44, 22, -1, ICE, 1); if (specs[car].maker() != null) wrap(specs[car].maker().history, x + 22, y + 80, 22, cw - 44, WHITE);
    }
    private final String[] after = new String[Upgrades.N]; private void openShop() { for (int i = 0; i < after.length; i++) after[i] = small(Upgrades.number(shop.next(car, i), i)); sure = -1; state = SHOP; }
    /** the second of two numbers doesn't need its first words again */
    private static String small(String s) { int i = 0; while (i < s.length() && !Character.isDigit(s.charAt(i)) && s.charAt(i) != '+') i++; return s.substring(i); }
    private void wrap(String s, float x, float y, float size, float wide) { wrap(s, x, y, size, wide, ICE); }
    /** the letter size at which a line fits a width */
    private float fit(String s, float size, float wide) { return size * Math.min(1, wide / Math.max(1, ui.width(s, size))); }
    private void wrap(String s, float x, float y, float size, float wide, float[] col) { while (s.length() > 0) { int e = s.length(); while (ui.width(s.substring(0, e), size) > wide) { int b = s.lastIndexOf(' ', e - 1); if (b <= 0) break; e = b; } ui.text(s.substring(0, e), x, y, size, -1, col, 1); s = s.substring(e).trim(); y += size + 3; } }
    /** the first tap asks, the second one buys */
    private boolean pay(int what, int cost) { if (!jobs.can(cost)) { sure = -1; say("You have $" + jobs.cash + ". This costs $" + cost + ", so earn $" + (cost - jobs.cash) + " more.", 4); return false; } if (sure != what) { sure = what; sureT = 5; msgT = 0; return false; } sure = -1; return true; }
    static String dist(float d) { return d < 1000 ? Math.round(d / 10) * 10 + " m" : String.format(java.util.Locale.US, "%.1f km", d / 1000); }
    private void mapPicture() {
        int n = World.NP; ByteBuffer b = GLX.bytes(n * n * 4); byte[][] P = w.cp; int M = World.NC; float hk = w.hRange / 65535f; for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) { int i = z * n + x; int j = z * 2 * M + x * 2, j2 = Math.min(n - 1, z + 1) * 2 * M + Math.min(n - 1, x + 1) * 2; float h = (w.hc[j] & 0xffff) * hk + w.hMin, sl = (h - ((w.hc[j2] & 0xffff) * hk + w.hMin)) * .045f, sh = Math.max(.45f, Math.min(1.3f, .92f + sl)); float R = .47f, G = .50f, B = .30f; float sn = Math.min(1, (P[World.P_SNOW][i] & 255) / 90f), sa = (P[World.P_SAND][i] & 255) / 255f, rk = (P[World.P_ROCK][i] & 255) / 255f, we = (P[World.P_WET][i] & 255) / 255f, fo = (P[World.P_DENS][i] & 255) / 255f, ic = (P[World.P_ICE][i] & 255) / 255f;
            R += (.80f - R) * sa; G += (.66f - G) * sa; B += (.43f - B) * sa; R += (.33f - R) * we * .8f; G += (.36f - G) * we * .8f; B += (.24f - B) * we * .8f; R += (.48f - R) * rk * .8f; G += (.44f - G) * rk * .8f; B += (.40f - B) * rk * .8f; R += (.86f - R) * sn; G += (.90f - G) * sn; B += (.96f - B) * sn; float k = fo * .62f; R += ((sn > .3f ? .36f : .17f) - R) * k; G += ((sn > .3f ? .47f : .27f) - G) * k; B += ((sn > .3f ? .52f : .13f) - B) * k; R *= sh; G *= sh; B *= sh; float wl = (w.wc[i] & 0xffff) * w.waterMax / 65535f; if (h < wl + .05f && sa < 2) { float d = Math.min(1, (wl - h) / 9 + .35f); R = .20f - .10f * d; G = .36f - .17f * d; B = .46f - .17f * d; } R += (.55f - R) * ic; G += (.76f - G) * ic; B += (.90f - B) * ic; b.put(c8(R)).put(c8(G)).put(c8(B)).put((byte) 255); }
        b.flip(); mapTex = GLX.tex2(com.badlogic.gdx.graphics.GL30.GL_RGBA8, n, n, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, b, GL20.GL_LINEAR, GL20.GL_LINEAR, GL20.GL_CLAMP_TO_EDGE);
    }
    private static byte c8(float v) { return (byte) Math.max(0, Math.min(255, Math.round(v * 255))); }
    private float[] way; private void mapUi() {
        float s = 672, x0 = L() + 60, y0 = 24, k = s / World.N; ui.use(mapTex); ui.quad(x0, y0, s, s, 0, 0, 1, 1, WHITE, 1); float[][] rc = {{.13f, .13f, .16f, 1}, {.40f, .22f, .10f, 1}, {.40f, .22f, .10f, 1}, {.62f, .20f, .04f, 1}, {.40f, .22f, .10f, 1}};
        for (int i = 0; i < w.roads.length; i++) { float[] p = w.roads[i]; int kd = w.roadKind[i]; for (int j = 0; j + 8 < p.length; j += 6) if (!World.rutted(kd) || j % 24 < 12) ui.line(x0 + p[j] * k, y0 + p[j + 1] * k, x0 + p[j + 6] * k, y0 + p[j + 7] * k, kd == 3 ? 5 : kd == 0 ? 3.6f : kd == 4 ? 1.5f : 2.2f, rc[kd], .95f); }
        trail(x0, y0, k);
        for (int i = 0; i < w.sites.length; i++) { World.Site q = w.sites[i]; boolean f = (found >> i & 1) != 0; float x = x0 + q.x * k, y = y0 + q.z * k; if (spawns.pick == i || spawns.asking && spawns.may(i)) ui.icon("ring", x - 19, y - 19, 38, 38, spawns.pick == i ? AMBER : GREEN, 1); if (q.kind == 1) { ui.panel(x - 11, y - 11, 22, 22, 6, INK, 1); ui.icon("fuel", x - 9, y - 9, 18, 18, f ? GREEN : AMBER, 1); } else { ui.icon("dot", x - 8, y - 8, 16, 16, INK, 1); ui.icon("dot", x - 5, y - 5, 10, 10, f ? GREEN : AMBER, 1); } if (q.kind == 7 && !f) continue; float tw = ui.width(q.name, 19); boolean lf = x + tw + 26 > x0 + s; float tx = lf ? x - 15 - tw - 10 : x + 13; ui.panel(tx, y - 12, tw + 10, 24, 8, INK, .66f); ui.text(q.name, tx + 5, y - 11, 19, -1, WHITE, 1); }
        float vx = x0 + v.p[0] * k, vy = y0 + v.p[2] * k; ui.icon("dot", vx - 17, vy - 17, 34, 34, INK, .8f); ui.spun("arrow", vx, vy, 22, 26, (float) Math.PI - v.yaw(), RED, 1);
        if (mini.waypoint()) MiniMap.mark(ui, x0 + mini.x() * k, y0 + mini.z() * k, 1.2f);
        float tx = x0 + s + 34; if (jobs.job != null) { String way_ = jobs.head() + "  " + dist(jobs.left); float room = R() - tx; ui.text(jobs.job.title, tx, 32, fit(jobs.job.title, 30, room), -1, WHITE, 1); ui.text(way_, tx, 68, fit(way_, 23, room), -1, AMBER, 1); } else ui.text("No job yet", tx, 32, 34, -1, WHITE, 1);
        MiniMap.mark(ui, tx + 14, 128, 1); if (mini.waypoint()) { ui.text(mini.name(), tx + 40, 104, 30, -1, WHITE, 1); ui.text(dist(mini.left) + " by road", tx + 40, 138, 23, -1, MiniMap.PINK, 1); } else { ui.text("Tap the map to set a waypoint", tx + 40, 115, 24, -1, WHITE, 1); }
        String[] n = {"Sealed road", "Gravel road and trail", "Way to your job", "Way to your waypoint"}; float[][] lc = {rc[0], rc[1], AMBER, MiniMap.PINK}; for (int i = 0; i < 4; i++) { float y = 200 + i * 36; ui.rect(tx, y, 44, 14, i < 2 ? WHITE : INK, .75f); ui.line(tx, y + 7, tx + 44, y + 7, 5, lc[i], 1); ui.text(n[i], tx + 58, y - 8, 24, -1, WHITE, .9f); } ui.icon("fuel", tx + 10, 340, 24, 24, WHITE, 1); ui.text("Garage, fuel and repair", tx + 58, 338, 24, -1, WHITE, .9f); ui.text(Long.bitCount(found) + " of " + w.sites.length + " places found", tx, 384, 24, -1, ICE, .9f);
        if (spawns.asking) { ui.panel(tx - 8, 20, R() - tx + 8, 480, 20, INK, 1); ui.text(spawns.home ? "Start at" : "Respawn at", tx, 32, 44, -1, WHITE, 1); wrap("Tap a place with a green ring. These are the garages, one place in every region, and every place you have found.", tx, 96, 24, R() - tx - 6); if (jobs.job != null && jobs.stage > 0) wrap("Your job would be given up, because its load stays behind.", tx, 232, 24, R() - tx - 6, AMBER); ui.text(Long.bitCount(found) + " of " + w.sites.length + " places found", tx, 318, 24, -1, ICE, .9f); }
        if (spawns.pick >= 0) { String nm = w.sites[spawns.pick].name; ui.panel(tx, 420, 270, 80, 24, GREEN, 1); ui.text("Start here", tx + 135, 428, 36, 0, INK, 1); ui.text(nm, tx + 135, 468, fit(nm, 22, 250), 0, INK, 1); }
        if (mini.waypoint() && !spawns.asking) { ui.panel(tx, 512, 270, 76, 24, INK, 1); ui.panel(tx + 2, 514, 266, 72, 22, WHITE, .16f); ui.text("Clear waypoint", tx + 135, 532, 32, 0, WHITE, 1); } ui.panel(tx, 606, 270, 80, 24, AMBER, 1); ui.text("Back", tx + 135, 622, 44, 0, INK, 1);
    }
    private void trail(float x0, float y0, float k) {
        if (jobs.route.on && way != null) { for (int s = 0; s < 2; s++) for (int j = 0; j + 3 < way.length; j += 2) ui.line(x0 + way[j] * k, y0 + way[j + 1] * k, x0 + way[j + 2] * k, y0 + way[j + 3] * k, s == 0 ? 8 : 5, s == 0 ? INK : AMBER, 1); MiniMap.target(ui, x0 + jobs.route.tx * k, y0 + jobs.route.tz * k, 1.1f); }
        if (mini.waypoint()) { float[] p = mini.trail(); for (int s = 0; s < 2; s++) { int a = 0; for (int j = 2; j + 1 < mini.trailN; j += 2) if (j + 3 >= mini.trailN || Math.abs(p[j] - p[a]) + Math.abs(p[j + 1] - p[a + 1]) > 40) { ui.line(x0 + p[a] * k, y0 + p[a + 1] * k, x0 + p[j] * k, y0 + p[j + 1] * k, s == 0 ? 7 : 4, s == 0 ? INK : MiniMap.PINK, 1); a = j; } } }
    }
    /** any spot on the big map sets the waypoint there; places can be tapped on their name too */
    private void mapTap(float x, float y) {
        float s = 672, x0 = L() + 60, y0 = 24, k = s / World.N, tx = x0 + s + 34; if (in(x, y, tx - 8, 598, 286, 104)) { state = spawns.asking && spawns.home ? GARAGE : DRIVE; spawns.close(); clearTouch(); return; } if (spawns.pick >= 0 && in(x, y, tx - 8, 414, 286, 90)) { spawns.go(); return; } if (mini.waypoint() && !spawns.asking && in(x, y, tx - 8, 504, 286, 90)) { mini.clear(); save(); return; }
        if (!in(x, y, x0, y0, s, s)) return; int lb = -1; for (int i = 0; i < w.sites.length; i++) { World.Site q = w.sites[i]; float qx = x0 + q.x * k, tw = ui.width(q.name, 19), a = qx + tw + 26 > x0 + s ? qx - 25 - tw : qx + 13; if (in(x, y, a, y0 + q.z * k - 14, tw + 10, 28)) lb = i; } int st = lb; float sd = 26; for (int i = 0; i < w.sites.length; i++) { float d = (float) Math.hypot(x0 + w.sites[i].x * k - x, y0 + w.sites[i].z * k - y); if (d < sd) { sd = d; st = i; } } spawns.pick = spawns.may(st) ? st : -1; if (spawns.asking) return; mini.tap((x - x0) / k, (y - y0) / k, k, lb);
    }
    void openJobs() { if (jobs.job == null && (jobs.offers.isEmpty() || listDone != jobs.done || Math.hypot(v.p[0] - jobs.ox, v.p[2] - jobs.oz) > 1200)) { jobs.list(v.p[0], v.p[2]); listDone = jobs.done; } state = JOBS; clearTouch(); }
    private float jx() { return ui.W / 2 - 520; }
    private void jobsUi() {
        ui.cover(INK, .66f); float x = jx(), wd = 1040; ui.text("Jobs", x, 26, 60, -1, WHITE, 1); String mn = jobs.money() + "   " + jobs.done + " done"; ui.text(mn, x + 142, 50, fit(mn, 28, jobs.job == null ? 256 : 500), -1, ICE, 1); ui.panel(x + wd - 190, 24, 190, 66, 22, jobs.job == null ? INK : AMBER, .95f); ui.text("Back", x + wd - 95, 36, 38, 0, jobs.job == null ? WHITE : INK, 1);
        if (jobs.job != null) { Jobs.Job j = jobs.job; ui.panel(x, 116, wd, 190, 24, INK, .82f); ui.text(j.title, x + 30, 134, fit(j.title, 46, wd - 220), -1, WHITE, 1); ui.text(jobs.head(), x + 30, 192, 30, -1, ICE, 1); ui.text(dist(jobs.left) + " to go", x + 30, 240, 30, -1, AMBER, 1); ui.text("$" + j.pay, x + wd - 30, 134, 46, 1, AMBER, 1); ui.panel(x, 326, 240, 70, 22, INK, .82f); ui.text("Give up", x + 120, 340, 36, 0, WHITE, 1); return; }
        if (heavy.draw()) return;
        for (int i = 0; i < jobs.offers.size(); i++) { Jobs.Job j = jobs.offers.get(i); float y = 112 + i * 116; ui.panel(x, y, wd, 104, 22, INK, .82f); String[] kn = {"HAUL", "RESCUE", "TOW", "FIND"}; ui.panel(x + 18, y + 26, 124, 52, 16, j.kind == Jobs.GOODS ? ICE : AMBER, .95f); ui.text(kn[j.kind], x + 80, y + 36, 32, 0, INK, 1); ui.text(j.title, x + 166, y + 16, fit(j.title, 38, wd - 330), -1, WHITE, 1); ui.text(j.text, x + 166, y + 62, fit(j.text, 26, wd - 300), -1, ICE, .95f); ui.text("$" + j.pay, x + wd - 28, y + 16, 40, 1, AMBER, 1); ui.text(dist(j.dist), x + wd - 28, y + 62, 26, 1, WHITE, .85f); }
    }
    private static final String FEELROW = "Vibration and triggers";
    private String[] rows() { int o = platform.screens(); String[] s = rows0(); if (o == 0) return s; s = java.util.Arrays.copyOf(s, s.length + 2); s[s.length - 2] = "Show game on"; s[s.length - 1] = o == 1 ? "Phone" : "Monitor"; return s; }
    private String[] rows0() { return new String[]{"Picture", quals[qual].name, "Weather", WEATHER[weather], "Time of day", Env.all()[tod].name, "Steering", STEER[steerMode], "Sound", sound ? "On" : "Off", "Damage", damageOn ? "On" : "Off", "Speed readout", showFps ? "On" : "Off", "Tilt sensitivity", TiltSteer.FEEL[tilt.feel], "Unlimited cash", jobs != null && jobs.free ? "On" : "Off", "Grip and stability help", help ? "On" : "Off", "Picture shape", SHAPE[shape], FEELROW, "Open"}; }
    /** height of a menu row, so that they all fit */
    private float rowH() { return Math.min(78, 556f / (rows().length / 2)); }
    private void menuUi() {
        ui.cover(INK, .62f); float x = ui.W / 2 - 430; ui.text(back == DRIVE ? "Paused" : "Settings", x, 52, 60, -1, WHITE, 1); String[] s = rows(); float rh = rowH(); for (int i = 0; i < s.length / 2; i++) { float y = 132 + i * rh, ty = y + rh / 2 - 23; ui.panel(x, y, 500, rh - 10, 18, INK, .72f); ui.text(s[i * 2], x + 24, ty, 30, -1, WHITE, .85f); ui.text(s[i * 2 + 1], x + 476, ty, 30, 1, AMBER, 1); } if (menuNote.length() > 0) ui.text(menuNote, x + 500, 76, 24, 1, AMBER, 1);
        ui.panel(x + 530, 508, 330, 78, 22, INK, .8f); ui.text("Controller", x + 695, 528, 34, 0, WHITE, 1);
        float bx = x + 530; String[] b = back == DRIVE ? new String[]{"Resume", "Recover here", "Respawn at...", "Tow to a garage", "Garage, workshop"} : new String[]{"Back"}; for (int i = 0; i < b.length; i++) { ui.panel(bx, 140 + i * 92, 330, 78, 22, i == 0 ? AMBER : INK, i == 0 ? 1 : .8f); ui.text(b[i], bx + 165, 140 + i * 92 + 20, 34, 0, i == 0 ? INK : WHITE, 1); } ui.text("Version 0.5.1", bx, 640, 22, -1, WHITE, .5f);
    }

    // ------------------------------------------------------------------ fingers
    boolean in(float x, float y, float bx, float by, float bw, float bh) { if (pads.focus.asking) { pads.focus.add(bx, by, bw, bh); return false; } return x >= bx && y >= by && x <= bx + bw && y <= by + bh; }
    private float ux(int x) { return ui.x(x); } private float uy(int y) { return ui.y(y); }
    public boolean touchDown(int sx, int sy, int p, int button) { if (state == LOAD || p >= own.length || dead) return false; pads.touched(); float x = ux(sx), y = uy(sy); px[p] = x; py[p] = y; try { tap(x, y, p); } catch (Throwable e) { fail(e); } return true; }
    private void tap(float x, float y, int p) {
        float l = L(), rr = R(); own[p] = C_NONE;
        if (state == GARAGE) {
            if (in(x, y, rr - 74, 10, 84, 84)) { back = GARAGE; state = MENU; return; } if (shop.owned(car) && in(x, y, rr - 146, 10, 72, 84)) { state = MAP; way = null; spawns.ask(true); return; } for (int i = 0; i < PAINT.length; i++) if (in(x, y, l + 23 + i * 36, 624, 36, 66)) { paint = paints[car] = i; save(); return; } if (in(x, y, l, 306, 330, 60)) { askPlate(); return; } int d = in(x, y, l + 446, 600, 90, 90) ? -1 : in(x, y, l + 540, 600, 92, 90) ? 1 : 0; if (d != 0) { sure = -1; msgT = 0; car = (car + d + specs.length) % specs.length; paint = paints[car]; spawnGarage(); save(); return; }
            if (!shop.owned(car)) { if (in(x, y, rr - 280, 540, 290, 160)) { if (pay(CAR, specs[car].price) && shop.buyCar(car, jobs)) { save(); say(Makers.full(specs[car]) + " is yours", 4); } return; } sure = -1; own[p] = C_CAM; return; } if (in(x, y, rr - 540, 592, 256, 110)) { openShop(); return; }
            boolean can = pref.getFloat("x", 0) > 1 && pref.getInteger("scar", -1) == car; if (in(x, y, rr - 280, 592, 290, 110)) { startDrive(can); return; } if (can && in(x, y, rr - 280, 520, 290, 70)) { startDrive(false); return; } own[p] = C_CAM; return;
        }
        if (state == SHOP) {
            if (in(x, y, rr - 204, 8, 220, 90)) { sure = -1; state = GARAGE; return; } for (int i = 0; i < Upgrades.N; i++) { float bx = shopX(i) + shopW() - 204, by = shopY(i) + 8; if (shop.full(car, i) || !in(x, y, bx, by, 200, 126)) continue; String n = shop.name(car, i); if (pay(i, shop.price(car, i)) && shop.buy(car, i, jobs)) { spawnGarage(); openShop(); save(); say(n + " fitted", 3); } return; } sure = -1; return;
        }
        if (state == PadPlay.PAGE) { pads.tap(x, y); return; }
        if (state == MENU && in(x, y, ui.W / 2 + 100, 508, 330, 84)) { pads.open(); return; }
        if (state == TRAVEL) return; if (state == MAP) { mapTap(x, y); return; }
        if (state == JOBS) { float x0 = jx(); if (in(x, y, x0 + 840, 14, 210, 86)) { state = DRIVE; clearTouch(); return; } if (heavy.tap(x, y)) return; if (jobs.job != null) { if (in(x, y, x0, 316, 250, 90)) { jobs.drop(); flags(); save(); openJobs(); } return; } for (int i = 0; i < jobs.offers.size(); i++) if (in(x, y, x0, 112 + i * 116, 1040, 108)) { jobs.take(jobs.offers.get(i)); say(jobs.say, 6); jobs.say = null; flags(); state = DRIVE; clearTouch(); save(); return; } return; }
        if (state == FEEL) { feelPage.tap(x, y); return; }
        if (state == MENU) {
            float mx = ui.W / 2 - 430; float rh = rowH(); int rn = rows().length / 2; for (int i = 0; i < rn; i++) if (in(x, y, mx, 132 + i * rh, 500, rh - 4)) { if (rows()[i * 2].equals("Show game on")) { platform.otherScreen(); return; } if (rows()[i * 2].equals("Picture shape")) { shape ^= 1; platform.shape(shape); save(); return; } if (rows()[i * 2].equals(FEELROW)) { feelPage.open(); return; } switch (i == 1 ? 90 : i > 1 ? i - 1 : 0) { case 90: weather = (weather + 1) % 4; wxT = 190; if (weather != 3) setSky(true); break; case 0: qual = (qual + 1) % 3; r.dynScale = 1; r.quality(quals[qual]); break; case 1: tod = (tod + 1) % 3; setSky(true); lamps = tod != 2; break; case 2: { boolean told = menuNote.length() > 0; menuNote = ""; if (steerMode == 1 && !platform.canTilt() && !told) menuNote = "This phone has no tilt sensor"; else { steerMode = steerMode == 1 && told ? 0 : (steerMode + 1) % 3; tilt.centre(); } break; } case 3: sound = !sound; break; case 4: damageOn = !damageOn; v.fragile = damageOn; break; case 6: tilt.feel = (tilt.feel + 1) % 3; break; case 7: jobs.free = !jobs.free; break; case 8: help = !help; menuNote = help ? "" : "Off is for experts: wheels lock and spin"; break; default: showFps = !showFps; } save(); return; }
            float bx = mx + 530; int n = back == DRIVE ? 5 : 1; for (int i = 0; i < n; i++) if (in(x, y, bx, 140 + i * 92, 330, 84)) { menuNote = ""; if (i == 0) { state = back; clearTouch(); } else if (i == 1) { recover(); state = DRIVE; } else if (i == 2) { openMap(); spawns.ask(false); } else if (i == 3) { final Places.Place g = jobs.places.all[garageNear(v.p[0], v.p[2])]; if (v.winchOn) v.unhook(); travel(g.bx, g.bz, g.s.name, new Runnable() { public void run() { v.place(g.bx, g.bz, g.yaw); v.damage = 0; v.fuel = v.s.fuelL; jobs.regroup(); v.gearMode = 1; camInit = false; state = DRIVE; say("Towed, refuelled and repaired.", 4); } }); } else { save(); back = GARAGE; toGarage(garageNear(v.p[0], v.p[2])); } return; } return;
        }
        if (in(x, y, l + 4, MiniMap.TOP - 6, MiniMap.SIZE + 12, MiniMap.SIZE + 12)) { openMap(); return; }
        // driving: pedals and steering first, they are used the most
        if (x > rr - 122 && y > 494) { own[p] = C_GAS; pedal(p); return; } if (x > rr - 278 && y > 536 && x <= rr - 122) { own[p] = C_BRAKE; pedal(p); return; }
        if (steerMode == 0 ? Math.hypot(x - wheelX(), y - WY) < WR + 40 : false) { own[p] = C_STEER; dx0[p] = x - steer * 150; steerT = steer; return; } if (steerMode == 1 && y > 545 && x < l + 260) { own[p] = x < l + 125 ? C_LEFT : C_RIGHT; return; }
        if (steerMode == 2 && in(x, y, l - 10, 600, 270, 104)) { tilt.centre(); say("This angle is straight ahead", 1.6f); return; }
        if (ai != null && in(x, y, rr - 112, 314, 116, 168)) { if (y < 398) ai.tapCruise(v, hand); else ai.tapAuto(v, jobs, hand, steerT); if (ai.say != null) { say(ai.say, ai.sayT); ai.say = null; } return; }
        if (y < 92) { int i = (int) ((rr + 5 - x) / 74); if (x <= rr - 296 && x > rr - 392) { openJobs(); return; } if (x <= rr + 5 && x > rr - 292 && i < 4) { if (i == 0) { back = DRIVE; state = MENU; clearTouch(); save(); } else if (i == 1) openMap(); else if (i == 2) { camMode = (camMode + 1) % 4; offYaw = offPitch = 0; } else { if (!lamps) { lamps = true; bar = false; } else if (!bar) bar = true; else { lamps = false; bar = false; } } return; } }
        if (y > BY - 6) for (int i = 0; i < 4; i++) if (in(x, y, bx(i) - 5, BY - 6, BS + 11, BS + 20)) { if (i == 0) { if (v.drive == Vehicle.H4 && Math.abs(v.speed()) > 4) { say("Low range goes in below 15 km/h", 2); v.drive = Vehicle.H2; } else v.drive = (v.drive + 1) % 3; say(new String[]{"Rear wheels only", "Four wheels, normal gears", "Four wheels, crawling gears"}[v.drive], 1.8f); } else if (i == 1) { v.lockers = !v.lockers; say(v.lockers ? "Front and rear diffs locked" : "Diffs open", 1.8f); } else if (i == 2) { if (v.winchOn) { v.unhook(); pull = letOut = false; } else if (v.hook(false)) say("Hooked " + Math.round(v.ropeNow) + " m away. Hold Pull.", 3); else say("No tree or rock within " + Math.round(v.s.rope) + " m of either end", 3); } else hand = !hand; return; }
        if (v.trailer != null && in(x, y, bx(4) - 5, BY - 6, BS + 11, BS + 20)) { if (Math.abs(v.speed()) < 1) { v.trailer.handbrake = true; v.trailer = null; say("Trailer off", 2); } else say("Stop before you unhitch", 2); return; } if (!v.winchOn && jobs.action() != null && in(x, y, ui.W / 2 - 156, 494, 312, 108)) { jobs.act(); if (jobs.say != null) { say(jobs.say, jobs.sayT); jobs.say = null; } flags(); save(); return; }
        if (v.winchOn) { float bx = ui.W / 2 - 150; if (in(x, y, bx, 494, 200, 108)) { own[p] = C_PULL; pull = true; return; } if (in(x, y, bx + 202, 494, 104, 108)) { own[p] = C_OUT; letOut = true; return; } }
        own[p] = C_CAM; offIdle = 0;
    }
    void recover() { float bx = v.p[0], bz = v.p[2], yaw = v.yaw(); float best = 1e9f; for (int k = 0; k < 140; k++) { float a = k * 2.4f, d = .4f * (float) Math.sqrt(k) * 1.6f + (k == 0 ? 0 : 1.5f), x = v.p[0] + (float) Math.sin(a) * d, z = v.p[2] + (float) Math.cos(a) * d; if (x < 20 || z < 20 || x > World.N - 20 || z > World.N - 20) continue; float cost = d * .25f + Math.abs(w.base(x + 1.5f, z) - w.base(x - 1.5f, z)) * 3 + Math.abs(w.base(x, z + 1.5f) - w.base(x, z - 1.5f)) * 3 + w.waterDepth(x, z) * 30 + World.b(w.mud, x, z) * 3; for (int gz = (int) (z / 8) - 1; gz <= z / 8 + 1; gz++) for (int gx = (int) (x / 8) - 1; gx <= x / 8 + 1; gx++) for (int t : w.treesIn(gx, gz)) if (World.treeRadius(w.trees, t) > 0 && Math.hypot(w.trees[t] - x, w.trees[t + 1] - z) < 3.1) cost += 50; for (int i : w.rocksNear(x, z)) if (Math.hypot(w.rocks[i] - x, w.rocks[i + 1] - z) < 2.2) cost += 25; if (cost < best) { best = cost; bx = x; bz = z; } } float f = v.fuel, d = v.damage; v.place(bx, bz, yaw); v.fuel = Math.max(f, v.s.fuelL * .1f); v.damage = Math.min(.85f, d); camInit = false; jobs.regroup(); say("Back on its wheels", 2); clearTouch(); }
    private void pedal(int p) { if (own[p] == C_GAS) gasT = Math.max(.22f, Math.min(1, .22f + (690 - py[p]) / 170f * .9f)); else brkT = Math.max(.3f, Math.min(1, .3f + (690 - py[p]) / 125f * .85f)); }
    public boolean touchDragged(int sx, int sy, int p) {
        if (p >= own.length || state == LOAD) return false; float x = ux(sx), y = uy(sy), ddx = x - px[p], ddy = y - py[p]; px[p] = x; py[p] = y;
        switch (own[p]) { case C_STEER: steerT = Math.max(-1, Math.min(1, (x - dx0[p]) / 150)); break; case C_GAS: case C_BRAKE: pedal(p); break; case C_LEFT: case C_RIGHT: own[p] = x < L() + 125 ? C_LEFT : C_RIGHT; break; case C_CAM: offYaw += ddx * .0062f; offPitch = Math.max(-.6f, Math.min(1, offPitch + ddy * .0045f)); offIdle = 0; break; default: } return true;
    }
    public boolean touchUp(int sx, int sy, int p, int b) { if (p >= own.length) return false; int o = own[p]; own[p] = C_NONE; if (o == C_STEER) steerT = 0; if (o == C_GAS) gasT = 0; if (o == C_BRAKE) brkT = 0; if (o == C_PULL) pull = false; if (o == C_OUT) letOut = false; return true; }
    public boolean touchCancelled(int x, int y, int p, int b) { return touchUp(x, y, p, b); }
    public boolean keyDown(int k) { if (k == Input.Keys.BACK || k == Input.Keys.ESCAPE) { if (state == DRIVE) { back = DRIVE; state = MENU; save(); } else if (state == MAP && spawns.asking && spawns.home) { spawns.close(); state = GARAGE; } else if (state == MAP || state == JOBS) { spawns.close(); state = DRIVE; } else if (state == FEEL) feelPage.close(); else if (state == PadPlay.PAGE) state = MENU; else if (state == MENU) state = back; else if (state == SHOP) { sure = -1; state = GARAGE; } else if (state == GARAGE) { save(); Gdx.app.exit(); } clearTouch(); return true; } return key(k, true); }
    public boolean keyUp(int k) { return key(k, false); }
    private boolean key(int k, boolean d) { switch (k) { case Input.Keys.LEFT: case Input.Keys.A: kL = d; break; case Input.Keys.RIGHT: case Input.Keys.D: kR = d; break; case Input.Keys.UP: case Input.Keys.W: kU = d; break; case Input.Keys.DOWN: case Input.Keys.S: kD = d; break; default: return d && shortcut(k); } return true; }
    /** a keyboard at a desk: the same as the buttons, only while driving, apart from closing a page with the key that opened it */
    private boolean shortcut(int k) {
        if ((k == Input.Keys.M && state == MAP) || (k == Input.Keys.J && state == JOBS)) { state = DRIVE; clearTouch(); return true; } if (state != DRIVE || dead) return false;
        switch (k) { case Input.Keys.SPACE: hand = !hand; return true; case Input.Keys.M: openMap(); return true; case Input.Keys.J: openJobs(); return true; case Input.Keys.C: camMode = (camMode + 1) % 4; offYaw = offPitch = 0; return true; case Input.Keys.R: case Input.Keys.F: if (Math.abs(v.speed()) < 2.5f) v.gearMode = k == Input.Keys.R ? -1 : 1; else say("Slow down before changing direction", 2); return true; default: return false; }
    }
    public boolean keyTyped(char c) { return false; } public boolean mouseMoved(int x, int y) { return false; } public boolean scrolled(float a, float b) { return false; }
}

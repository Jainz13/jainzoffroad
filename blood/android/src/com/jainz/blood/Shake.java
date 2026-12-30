package com.jainz.blood;

import android.app.Activity;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.*;
import android.view.InputDevice;

/** Takes what the game worked out (game/feel.blood) to the hands: the controller's motors through Android's ordinary vibration, or the phone's own when no controller can shake, and the triggers through DualSense.
 *  One thread, at most 30 messages a second, only when something changed. It lets go by itself when the game stops telling it what to do. */
final class Shake implements Runnable {
    /** One moment of feel: both triggers as game/padreport.blood packs them, motors 0..255. A new one is made only when something changed, so another thread can hold it */
    static final class Out { final long gas, brake; final int heavy, light; Out(long g, long b, int m) { gas = g; brake = b; heavy = m & 255; light = m >> 8 & 255; } boolean still() { return gas == OFF && brake == OFF && heavy == 0 && light == 0; } boolean triggers(Out o) { return gas == o.gas && brake == o.brake; } }
    static final long OFF = 5; private static final Out NOTHING = new Out(OFF, OFF, 0);
    private static final int BEAT = 34; private static volatile Shake live;
    final DualSense pad; private final HandlerThread th = new HandlerThread("feel"); private final Handler h; private final Vibrator phone; private volatile Out want = NOTHING; private volatile boolean strong, away, busy; private volatile long told;
    private Out done; private long doneAt, shookAt, chose; private boolean rawMotors, on, dead; private int sh, sl; private InputDevice dev; private volatile String route = "Not used yet";

    Shake(Activity a) { pad = new DualSense(a); phone = (Vibrator) a.getSystemService(Context.VIBRATOR_SERVICE); th.setDaemon(true); th.start(); h = new Handler(th.getLooper()); live = this; }

    void feel(long gas, long brake, int motors, boolean strong) {
        told = SystemClock.uptimeMillis(); Out o = want; if (o.gas != gas || o.brake != brake || (o.heavy | o.light << 8) != motors) want = o = new Out(gas, brake, motors); this.strong = strong; if (!busy && !away && (!o.still() || pad.wanted())) { busy = true; h.removeCallbacks(this); h.post(this); } }
    void stiff(boolean on, boolean ask) { pad.on(on, ask); if (!on) h.post(new Runnable() { public void run() { pad.release(); done = null; } }); }
    String info(int i) { return i == 0 ? pad.state : i == 1 ? route + (rawMotors ? ", boosted past Android" : strong && !pad.open() ? ", the boost only works while the triggers are open" : "") : pad.answer; }

    @Override public void run() {
        if (dead) return; long now = SystemClock.uptimeMillis(); Out o = away || now - told > 500 ? NOTHING : want;
        try {
            boolean open = pad.ready(), raw = strong && open;
            if (open) { boolean stop = rawMotors && !raw; if (done == null || stop || !o.triggers(done) || raw && (!rawMotors || o.heavy != done.heavy || o.light != done.light) || !o.still() && now - doneAt > 1500) { pad.set(o.gas, o.brake, raw ? o.heavy : stop ? 0 : -1, raw ? o.light : stop ? 0 : -1); done = o; doneAt = now; rawMotors = raw; } } else { done = null; rawMotors = false; }
            if (raw && !o.still()) route = "Controller, both motors"; motors(raw ? 0 : o.heavy, raw ? 0 : o.light, now);
        } catch (Throwable e) { Main.log("feel " + e); }
        if (away || o.still() && !pad.wanted() && !on) { busy = false; return; } h.removeCallbacks(this); h.postDelayed(this, pad.wanted() || !o.still() ? BEAT : 200);
    }

    // ------------------------------------------------------------------ Android's own vibration
    private void motors(int heavy, int light, long now) {
        if (heavy + light == 0) { if (on) quiet(); return; }
        if (now - chose > 2000) { chose = now; InputDevice d = choose(); if (dev != null && (d == null || d.getId() != dev.getId())) quiet(); dev = d; }
        if (dev == null) { inHand(heavy, light, now); return; }
        if (on && heavy == sh && light == sl && now - shookAt < 700 || now - shookAt < 50) return; boolean two = false;
        if (Build.VERSION.SDK_INT >= 31) two = New.both(dev.getVibratorManager(), heavy, light); else { Vibrator v = dev.getVibrator(); v.vibrate(VibrationEffect.createOneShot(1000, Math.max(1, Math.max(heavy, light)))); }
        route = "Controller, " + (two ? "both motors" : "one strength for all motors"); on = true; sh = heavy; sl = light; shookAt = now;
    }
    /** the phone itself only answers blows and digging, a steady buzz in the hand would be a nuisance */
    private void inHand(int heavy, int light, long now) {
        if (phone == null || !phone.hasVibrator()) { route = "Nothing here can vibrate"; return; } route = "The phone itself"; int a = Math.max(heavy, light * 2 / 3); if (a < 100) { if (on) quiet(); return; } if (now - shookAt < 90 && a <= sh + 40) return;
        AudioAttributes g = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build(); phone.vibrate(VibrationEffect.createOneShot(phone.hasAmplitudeControl() ? 110 : a > 170 ? 45 : 15, phone.hasAmplitudeControl() ? a : VibrationEffect.DEFAULT_AMPLITUDE), g); on = true; sh = a; sl = 0; shookAt = now;
    }
    private static InputDevice choose() {
        InputDevice best = null; for (int i : InputDevice.getDeviceIds()) { InputDevice d = InputDevice.getDevice(i); if (d == null || d.isVirtual() || !d.supportsSource(InputDevice.SOURCE_GAMEPAD) && !d.supportsSource(InputDevice.SOURCE_JOYSTICK)) continue; if (!(Build.VERSION.SDK_INT >= 31 ? New.can(d) : d.getVibrator().hasVibrator())) continue; if (best == null || DualSense.is(d)) best = d; } return best;
    }
    private void quiet() { on = false; sh = sl = 0; try { if (dev != null) { if (Build.VERSION.SDK_INT >= 31) dev.getVibratorManager().cancel(); else dev.getVibrator().cancel(); } else if (phone != null) phone.cancel(); } catch (Throwable e) { /* unplugged */ } }

    // ------------------------------------------------------------------ letting go
    private void letGo() { quiet(); pad.release(); done = null; rawMotors = false; }
    void pause() { away = true; h.post(new Runnable() { public void run() { letGo(); busy = false; } }); }
    void resume() { away = false; }
    void close() { away = true; if (live == this) live = null; Thread t = new Thread("let go") { public void run() { letGo(); dead = true; pad.close(); th.quitSafely(); } }; t.start(); try { t.join(300); } catch (InterruptedException e) { /* leaving anyway */ } }
    /** the game broke: open the triggers before the process ends, but never wait long for it */
    static void crash() { final Shake s = live; if (s == null) return; try { Thread t = new Thread("let go") { public void run() { s.letGo(); } }; t.setDaemon(true); t.start(); t.join(300); } catch (Throwable e) { /* nothing more to do */ } }

    /** calls that older phones don't have, kept apart */
    private static final class New {
        static boolean can(InputDevice d) { return d.getVibratorManager().getVibratorIds().length > 0; }
        /** Android gives a controller's strong motor first and its light one second */
        static boolean both(VibratorManager m, int heavy, int light) { int[] id = m.getVibratorIds(); CombinedVibration.ParallelCombination c = CombinedVibration.startParallel(); int n = 0; for (int i = 0; i < id.length && i < 2; i++) { int a = id.length == 1 ? Math.max(heavy, light) : i == 0 ? heavy : light; if (a > 0) { c.addVibrator(id[i], VibrationEffect.createOneShot(1000, Math.min(255, a))); n++; } } if (n > 0) m.vibrate(c.combine()); return id.length > 1; }
    }
}

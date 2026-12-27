package com.jainz.offroad;

import android.content.Context;
import android.os.*;
import android.view.*;
import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidGraphics;

/** Shows frames at an even distance on the screen's own beat: 30, 60 or 120 a second while driving as the player chose, fewer in menus, on a hot phone or when that can't be held.
 *  Without this a 120 Hz screen gets as many as it can take, unevenly, and the phone gets hot. */
final class Pacer implements ApplicationListener, Choreographer.FrameCallback {
    private final OffroadGame g; private final PowerManager pm; private final HandlerThread th = new HandlerThread("beat", android.os.Process.THREAD_PRIORITY_DISPLAY); private final Handler h; private Choreographer ch; private final Object lock = new Object();
    private long now, last; private double beat = 1e9 / 60; private volatile boolean on; private int asked; private long felt;

    Pacer(Context c, OffroadGame g) { this.g = g; pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE); th.setDaemon(true); th.start(); h = new Handler(th.getLooper()); }

    @Override public void doFrame(long ns) {
        synchronized (lock) { double gap = ns - now; if (gap > 3e6 && gap < beat * 1.4) beat += (gap - beat) * .1; else if (gap > beat * 1.4 && gap < 4e7) beat += (gap - beat) * .02; now = ns; lock.notifyAll(); }
        if (on) ch.postFrameCallback(this);
    }
    private void beats(final boolean go) { if (on == go) return; on = go; last = 0; asked = 0; if (go) h.post(new Runnable() { public void run() { if (ch == null) ch = Choreographer.getInstance(); ch.removeFrameCallback(Pacer.this); ch.postFrameCallback(Pacer.this); } }); }

    /** frames a second wanted now, 0 for as many as possible */
    private int want() {
        Renderer r = g.r; if (g.state == OffroadGame.LOAD || g.state == OffroadGame.TRAVEL || r == null || r.pace == null) return 0; boolean fast = beat < 1.05e7; // a screen of 100 Hz or more can also do 40
        int f = g.rate.drive(r.pace, fast); if (g.state == OffroadGame.DRIVE) return f; f = Math.min(60, f); // no page needs more than 60
        if (g.rate.pick == 2) return f; return g.state == OffroadGame.MAP || g.state == OffroadGame.MENU || g.state == OffroadGame.JOBS ? 30 : g.state == OffroadGame.GARAGE ? Math.min(f, fast ? 40 : 30) : f;
    }
    @Override public void render() {
        int f = want(), n = 1; float dt = 0; long t = System.nanoTime(); if (t - felt > 2000000000L) { float s = Math.min(10, (t - felt) / 1e9f); felt = t; if (Build.VERSION.SDK_INT >= 29 && g.r != null && g.r.pace != null) { int hot = g.r.pace.heat = New.heat(pm); boolean was = g.rate.warm; if (g.rate.heat(hot, s) && g.state == OffroadGame.DRIVE) g.say("The phone is warm, so 60 pictures a second until it cools", 4); if (was != g.rate.warm) App.log(g.rate.warm ? "warm, 60 a second at most" : "cool again"); } }
        if (f > 0 && on) {
            int tell = f < 40 ? 60 : f; if (tell != asked && Build.VERSION.SDK_INT >= 30) New.rate(tell); asked = tell; n = Math.max(1, (int) Math.round(1e9 / f / beat)); /* whole beats of this screen: 60, 75, 90, 100, 120 and 144 Hz all get even steps */ long stop = System.nanoTime() + 100000000L;
            synchronized (lock) { while (on && now - last < (n - .4) * beat) { long left = (stop - System.nanoTime()) / 1000000; if (left <= 0) break; try { lock.wait(left); } catch (InterruptedException e) { break; } } if (last > 0 && now > last && now - last < 250000000L) dt = (now - last) / 1e9f; last = now; }
        }
        g.paced = dt; g.mayMs = f > 0 ? Math.max(1000f / f, (float) (n * beat / 1e6)) : 16.7f; g.render();
    }
    /** another screen: start from its own rate instead of creeping there */
    void rate(float hz) { if (hz > 20 && hz < 400) synchronized (lock) { beat = 1e9 / hz; last = 0; } }
    @Override public void create() { beats(true); g.create(); }
    @Override public void resize(int w, int h) { asked = 0; g.resize(w, h); }
    @Override public void pause() { beats(false); g.pause(); }
    @Override public void resume() { beats(true); g.resume(); }
    @Override public void dispose() { beats(false); th.quitSafely(); g.dispose(); }

    /** calls that older phones don't have, kept apart */
    private static final class New {
        static int heat(PowerManager p) { try { int s = p.getCurrentThermalStatus(); return s >= PowerManager.THERMAL_STATUS_SEVERE ? 2 : s >= PowerManager.THERMAL_STATUS_MODERATE ? 1 : 0; } catch (Throwable e) { return 0; } }
        static void rate(float f) { try { View v = ((AndroidGraphics) Gdx.graphics).getView(); Surface s = v instanceof SurfaceView ? ((SurfaceView) v).getHolder().getSurface() : null; if (s != null && s.isValid()) s.setFrameRate(f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT); } catch (Throwable e) { /* only a hint */ } }
    }
}

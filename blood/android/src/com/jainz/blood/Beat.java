package com.jainz.blood;

import android.opengl.GLSurfaceView;
import android.os.*;
import android.view.Choreographer;

/** Asks for pictures at an even distance on the screen's own beat: 30, 60 or 120 a second while driving as the player chose, fewer on pages, on a hot phone or when that can't be held.
 *  Without this a 120 Hz screen gets as many as it can take, unevenly, and the phone gets hot. On a thread of its own, so that a busy window doesn't disturb it. */
final class Beat implements Choreographer.FrameCallback {
    private static final int ANY = 240; private final HandlerThread th = new HandlerThread("beat", android.os.Process.THREAD_PRIORITY_DISPLAY); private final Handler h; private Choreographer ch; private final GLSurfaceView view;
    private long now, asked; private double beat = 1e9 / 60; private volatile boolean on; private volatile int want = 60; private volatile float hz; /** when the picture asked for last belongs, and one beat, in ns */ volatile long at, step = 16666667;

    Beat(GLSurfaceView v) { view = v; th.setDaemon(true); th.start(); h = new Handler(th.getLooper()); }
    @Override public void doFrame(long ns) {
        float r = hz; if (r > 0) { hz = 0; beat = 1e9 / r; asked = 0; }
        double gap = ns - now; if (gap > 3e6 && gap < beat * 1.4) beat += (gap - beat) * .1; else if (gap > beat * 1.4 && gap < 4e7) beat += (gap - beat) * .02; now = ns; step = (long) beat;
        int f = want, n = f >= ANY ? 1 : Math.max(1, (int) Math.round(1e9 / f / beat)); // whole beats of this screen: 60, 75, 90, 100, 120 and 144 Hz all get even steps
        if (ns - asked >= (n - .4) * beat) { asked = ns; at = ns; view.requestRender(); }
        if (on) ch.postFrameCallback(this);
    }
    void go(final boolean go) { if (on == go) return; on = go; h.post(new Runnable() { public void run() { if (ch == null) ch = Choreographer.getInstance(); ch.removeFrameCallback(Beat.this); if (on) ch.postFrameCallback(Beat.this); } }); }
    void want(int fps) { want = Math.max(10, fps); }
    /** another screen: start from its own rate instead of creeping there */
    void rate(float r) { if (r > 20 && r < 400) hz = r; }
    void close() { on = false; th.quitSafely(); }
}

package com.jainz.blood;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.view.Choreographer;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.RandomAccessFile;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** The thin part Android needs in Java: a window, an even beat, fingers, a drawing thread and a thread that makes land. The game itself is in Blood. */
public final class Main extends Activity implements GLSurfaceView.Renderer, Choreographer.FrameCallback, Runnable, View.OnTouchListener {
    private static final String TAG = "blood";
    private GLSurfaceView view; private TextView text; private File log; private ParcelFileDescriptor logFd; private AssetFileDescriptor data; private boolean demo;
    // drawing thread
    private long game, last, since; private int w, h, frames; private volatile boolean ok, run, over; private volatile long beat; private volatile int want = 60; private int beats; private boolean told;
    // for the second thread: the mail both share, and whether it may work
    private volatile long mail; private long read; private String stop;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); demo = getIntent() != null && getIntent().hasExtra("demo");
        view = new GLSurfaceView(this); view.setEGLContextClientVersion(3); view.setEGLConfigChooser(8, 8, 8, 8, 16, 0); view.setPreserveEGLContextOnPause(true); view.setRenderer(this); view.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY); view.setOnTouchListener(this);
        FrameLayout all = new FrameLayout(this); all.addView(view); text = new TextView(this); text.setTextColor(Color.WHITE); text.setBackgroundColor(0xff2a1010); text.setTextSize(16); text.setPadding(48, 32, 48, 32); text.setVisibility(View.GONE); all.addView(text, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); setContentView(all); full(); mode(60);
    }
    private void full() { getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE); }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); if (on) full(); }
    @Override protected void onResume() { super.onResume(); run = true; view.onResume(); view.queueEvent(new Runnable() { public void run() { last = 0; if (game != 0) Native.resume(game); } }); Choreographer.getInstance().removeFrameCallback(this); Choreographer.getInstance().postFrameCallback(this); }
    @Override protected void onPause() {
        run = false; Choreographer.getInstance().removeFrameCallback(this); final boolean end = isFinishing(); if (end) over = true;
        view.queueEvent(new Runnable() { public void run() { if (game == 0) return; if (end) { ok = false; Native.close(game); game = 0; } else Native.pause(game); } }); view.onPause(); super.onPause();
    }
    @Override protected void onDestroy() { over = true; super.onDestroy(); }

    // ---- an even beat: 60 pictures on a screen of 120 come at every second beat, so all stay on the screen just as long
    @Override public void doFrame(long ns) {
        if (!run) return; Choreographer.getInstance().postFrameCallback(this); float hz = getWindowManager().getDefaultDisplay().getRefreshRate(); int n = Math.max(1, Math.round(hz / Math.max(1, want)));
        if (++beats >= n) { beats = 0; beat = ns; view.requestRender(); }
    }
    /** asks the screen for a rate that divides evenly: the fastest it has for 120, one of 60, 120 and so on for 60 */
    private void mode(int fps) {
        try {
            Display d = getWindowManager().getDefaultDisplay(); Display.Mode m = d.getMode(); int id = 0; float best = 0;
            for (Display.Mode x : d.getSupportedModes()) { if (x.getPhysicalWidth() != m.getPhysicalWidth() || x.getPhysicalHeight() != m.getPhysicalHeight()) continue; float r = x.getRefreshRate(), good = r > 119 && whole(r / 2) ? 1000 - r : r; if (fps > 60 ? r > 61 && good > best : !whole(m.getRefreshRate()) && whole(r)) { best = good; id = x.getModeId(); } }
            WindowManager.LayoutParams p = getWindow().getAttributes(); if (p.preferredDisplayModeId != id) { p.preferredDisplayModeId = id; getWindow().setAttributes(p); } if (Build.VERSION.SDK_INT >= 30) New.rate(view.getHolder().getSurface(), fps); Log.i(TAG, "asks for " + fps + " a second, mode " + id + ", the screen is at " + d.getRefreshRate());
        } catch (Throwable e) { Log.i(TAG, "rate " + e); }
    }
    private static boolean whole(float r) { float k = r / 60; return k > .9f && Math.abs(k - Math.round(k)) < .02f * k; }
    /** things older phones don't have, apart, so that they never look at them */
    private static final class New {
        static void rate(Surface s, int fps) { if (s != null && s.isValid()) s.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT); }
        static int round(WindowInsets i) { int r = 0; for (int k = 0; k < 4; k++) { RoundedCorner c = i.getRoundedCorner(k); if (c != null) r = Math.max(r, c.getRadius()); } return r; }
    }

    // ---- fingers: noted here, handed over by the drawing thread. Five numbers each
    private final float[] note = new float[4 * 512], mine = new float[4 * 512]; private int notes;
    private void note(int finger, int action, float x, float y) { synchronized (note) { if (notes + 4 > note.length) return; note[notes++] = finger; note[notes++] = action; note[notes++] = x; note[notes++] = y; } }
    @Override public boolean onTouch(View v, MotionEvent e) {
        int a = e.getActionMasked(), i = e.getActionIndex();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) note(e.getPointerId(i), 0, e.getX(i), e.getY(i));
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) note(e.getPointerId(i), 2, e.getX(i), e.getY(i));
        else if (a == MotionEvent.ACTION_MOVE) for (int k = 0; k < e.getPointerCount(); k++) note(e.getPointerId(k), 1, e.getX(k), e.getY(k));
        else if (a == MotionEvent.ACTION_CANCEL) for (int k = 0; k < 12; k++) note(k, 2, 0, 0);
        return true;
    }
    private void fingers() { int n; synchronized (note) { n = notes; notes = 0; System.arraycopy(note, 0, mine, 0, n); } for (int i = 0; i < n; i += 4) Native.touch(game, (int) mine[i], (int) mine[i + 1], mine[i + 2], mine[i + 3]); }

    // ---- drawing thread
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig c) {
        try {
            if (game == 0) {
                log = new File(getFilesDir(), "blood.log"); log.delete(); logFd = ParcelFileDescriptor.open(log, ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_APPEND | ParcelFileDescriptor.MODE_READ_WRITE); data = getAssets().openFd("data.pack");
                game = Native.open(data.getParcelFileDescriptor().getFd(), data.getStartOffset(), logFd.getFd()); if (game == 0) { fail("The game could not open its data."); return; }
                if (demo) Native.demo(game); mail = Native.mail(game); Thread t = new Thread(null, this, "land", 8 << 20); t.setPriority(Thread.NORM_PRIORITY - 1); t.setDaemon(true); t.start();
            }
            Log.i(TAG, "phone " + Build.SUPPORTED_ABIS[0] + ", " + gl.glGetString(GL10.GL_RENDERER) + ", " + gl.glGetString(GL10.GL_VERSION)); last = 0; ok = Native.start(game) == 1; if (!ok) fail("The graphics could not start.");
        } catch (Throwable t) { Log.e(TAG, "STOP", t); fail("Could not start: " + t); }
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        this.w = w; this.h = h; if (game == 0) return; float l = 0, r = 0, c = 0; WindowInsets i = view.getRootWindowInsets();
        if (i != null) { DisplayCutout k = i.getDisplayCutout(); if (k != null) { l = k.getSafeInsetLeft(); r = k.getSafeInsetRight(); } if (Build.VERSION.SDK_INT >= 31) c = New.round(i); } Native.edges(game, l, r, c); runOnUiThread(new Runnable() { public void run() { mode(want); } });
    }
    @Override public void onDrawFrame(GL10 gl) {
        if (!ok || game == 0) { gl.glClearColor(0, 0, 0, 1); gl.glClear(GL10.GL_COLOR_BUFFER_BIT); return; }
        fingers(); long now = beat; float dt = last == 0 || now <= last ? 0 : Math.min(.1f, (now - last) / 1e9f); last = now; final int f = Native.frame(game, w, h, dt); if (f < 1) { fail("The game had to stop."); return; }
        if (f != want) { want = f; runOnUiThread(new Runnable() { public void run() { mode(f); } }); }
        if (!told && Native.state(game) == 2) { told = true; Log.i(TAG, "driving"); }
        frames++; long t = System.nanoTime(); if (since == 0) since = t; if (t - since > 1000000000L) { Log.i(TAG, "frames " + Math.round(frames * 1e9f / (t - since)) + " fps, " + w + " x " + h + ", graphics error " + gl.glGetError()); frames = 0; since = t; }
    }
    /** a message instead of a black picture. On the thread where it happened, as only that one knows the reason */
    private void fail(String s) {
        ok = false; over = true; try { if (logFd != null) Native.why(logFd.getFd()); } catch (Throwable t) { /* the library itself is missing */ } tell(); Log.e(TAG, "stopped: " + s); final String all = s + (stop == null ? "" : "\n" + stop) + "\nPlease send a picture of this.";
        runOnUiThread(new Runnable() { public void run() { text.setText(all); text.setVisibility(View.VISIBLE); } });
    }
    /** what the game wrote down goes to the phone's log */
    private synchronized void tell() { try { RandomAccessFile f = new RandomAccessFile(log, "r"); f.seek(read); String s; while ((s = f.readLine()) != null) { Log.i(TAG, "game: " + s); if (s.startsWith("STOP")) stop = s; } read = f.getFilePointer(); f.close(); } catch (Exception e) { /* nothing written yet */ } }

    // ---- the thread that makes land
    @Override public void run() {
        long crew = 0, at = 0; try {
            crew = Native.crew(data.getParcelFileDescriptor().getFd(), data.getStartOffset(), logFd.getFd(), mail); if (crew == 0) { fail("The land could not be read."); return; }
            while (!over) { int r = run ? Native.work(crew) : 0; if (r < 0) { fail("Making land broke."); return; } long t = System.nanoTime(); if (t - at > 1000000000L) { at = t; tell(); } if (r == 0) Thread.sleep(run ? 4 : 100); }
        } catch (InterruptedException e) { /* the end */ } finally { if (crew != 0) Native.home(crew); }
    }
}

package com.jainz.blood;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.RandomAccessFile;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** The thin part Android needs in Java: a window, a drawing thread and the game's data file. */
public final class Main extends Activity implements GLSurfaceView.Renderer {
    private GLSurfaceView view; private TextView text; private long game, last, since; private int w, h, frames; private boolean ok; private File log; private long read; private AssetFileDescriptor data; private ParcelFileDescriptor logFd;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new GLSurfaceView(this); view.setEGLContextClientVersion(3); view.setEGLConfigChooser(8, 8, 8, 8, 16, 0); view.setPreserveEGLContextOnPause(true); view.setRenderer(this);
        FrameLayout all = new FrameLayout(this); all.addView(view); text = new TextView(this); text.setTextColor(Color.WHITE); text.setTextSize(16); text.setShadowLayer(4, 0, 1, Color.BLACK); text.setPadding(48, 32, 48, 32); all.addView(text, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START)); setContentView(all); full();
    }
    private void full() { getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE); }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); if (on) full(); }
    @Override protected void onPause() { super.onPause(); view.onPause(); }
    @Override protected void onResume() { super.onResume(); view.onResume(); }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig c) {
        try {
            if (game == 0) { log = new File(getFilesDir(), "blood.log"); log.delete(); logFd = ParcelFileDescriptor.open(log, ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_APPEND | ParcelFileDescriptor.MODE_READ_WRITE); data = getAssets().openFd("data.pack"); game = Native.open(data.getParcelFileDescriptor().getFd(), data.getStartOffset(), logFd.getFd()); }
            ok = game != 0 && Native.start(game) == 1; Log.i("blood", "phone " + android.os.Build.SUPPORTED_ABIS[0] + ", " + gl.glGetString(GL10.GL_RENDERER) + ", " + gl.glGetString(GL10.GL_VERSION));
        } catch (Throwable t) { Log.e("blood", "STOP", t); say("Could not start: " + t); }
        tell(); if (!ok) say("Could not start"); last = 0;
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { this.w = w; this.h = h; }
    @Override public void onDrawFrame(GL10 gl) {
        if (!ok) return; long now = System.nanoTime(); float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1e9f); last = now; if (Native.frame(game, w, h, dt) != 1) { ok = false; tell(); say("Drawing stopped"); return; }
        frames++; if (since == 0) since = now; if (now - since > 1000000000L) { int f = Math.round(frames * 1e9f / (now - since)); int e = gl.glGetError(); say("Drawn by Blood  " + f + " fps"); Log.i("blood", "frames " + f + " fps, " + w + " x " + h + ", graphics error " + e); frames = 0; since = now; tell(); }
    }
    private void say(final String s) { runOnUiThread(new Runnable() { public void run() { text.setText(s); } }); }
    /** what the game wrote down goes to the phone's log */
    private void tell() { try { RandomAccessFile f = new RandomAccessFile(log, "r"); f.seek(read); String s; while ((s = f.readLine()) != null) Log.i("blood", "game: " + s); read = f.getFilePointer(); f.close(); } catch (Exception e) { } }
}

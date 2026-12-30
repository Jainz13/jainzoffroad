package com.jainz.blood;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.media.AudioManager;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.Window;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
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
    // hands and ears. post: what fingers, pad and sensors said since the last picture
    private final Post post = new Post(); private Screen screen; private Tilt tilt; private Shake shake; private PadInput pads; private volatile Ears ears; private ParcelFileDescriptor save; private volatile boolean here; private boolean up; private int wished, count; private final String[] told3 = new String[3];
    private int[] edge = new int[3]; private volatile boolean edged; private int screens = -1, hertz = -1;
    // for the second thread: the mail both share, and whether it may work
    private volatile long mail; private long read; private String stop;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); setVolumeControlStream(AudioManager.STREAM_MUSIC); wide(); demo = getIntent() != null && getIntent().hasExtra("demo");
        view = new GLSurfaceView(this); view.setEGLContextClientVersion(3); view.setEGLConfigChooser(8, 8, 8, 8, 16, 0); view.setPreserveEGLContextOnPause(true); view.setRenderer(this); view.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY); view.setOnTouchListener(this);
        FrameLayout all = new FrameLayout(this); all.addView(view); text = new TextView(this); text.setTextColor(Color.WHITE); text.setBackgroundColor(0xff2a1010); text.setTextSize(16); text.setPadding(48, 32, 48, 32); text.setVisibility(View.GONE); all.addView(text, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); setContentView(all); full();
        screen = new Screen(this, view); tilt = new Tilt(this, post); shake = new Shake(this); watchEdges();
    }
    static void log(String s) { Log.i(TAG, s); }
    /** the picture also fills the strip beside the camera hole */
    private void wide() {
        Window w = getWindow(); WindowManager.LayoutParams p = w.getAttributes(); p.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? 3 : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(p); if (Build.VERSION.SDK_INT >= 30) New.fill(w);
    }
    /** which side the camera hole is on changes when the phone is turned round, without the picture changing size */
    private void watchEdges() { getWindow().getDecorView().setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { edges(i); screen.insets(i); return v.onApplyWindowInsets(i); } }); }
    private void edges(WindowInsets i) { if (i == null) return; DisplayCutout c = i.getDisplayCutout(); int[] e = {c == null ? 0 : c.getSafeInsetLeft(), c == null ? 0 : c.getSafeInsetRight(), Build.VERSION.SDK_INT >= 31 ? New.round(i) : 0}; synchronized (this) { edge = e; } edged = true; }
    private void full() { getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE); }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); if (on) { full(); screen.focus(); } }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); screen.changed(); }
    // a game controller comes before everything else, see PadInput
    /** Android's way back closes a page; in the garage it closes the game */
    @Override public void onBackPressed() { view.queueEvent(new Runnable() { public void run() { if (up && Native.back(game) == 0) return; runOnUiThread(new Runnable() { public void run() { finish(); } }); } }); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) { screen.used(); return pads != null && pads.key(e) || super.dispatchKeyEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return pads != null && pads.motion(e) || super.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { screen.used(); return pads != null && pads.touchPad(e) || super.dispatchTouchEvent(e); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { super.onRequestPermissionsResult(code, p, r); if (code == DualSense.ASK) shake.pad.answered(r.length > 0 && r[0] == 0); }
    @Override protected void onResume() { super.onResume(); run = true; here = true; shake.resume(); hear(); view.onResume(); view.queueEvent(new Runnable() { public void run() { last = 0; if (game != 0) Native.resume(game); } }); Choreographer.getInstance().removeFrameCallback(this); Choreographer.getInstance().postFrameCallback(this); }
    @Override protected void onPause() {
        run = false; here = false; shake.pause(); tilt.send(false); wished &= ~1; hear(); Choreographer.getInstance().removeFrameCallback(this); final boolean end = isFinishing(); if (end) over = true;
        view.queueEvent(new Runnable() { public void run() { if (game == 0) return; if (end) { ok = false; Native.close(game); game = 0; } else Native.pause(game); } }); view.onPause(); super.onPause();
    }
    @Override protected void onDestroy() { over = true; tilt.send(false); if (pads != null) pads.close(); screen.close(); shake.close(); Ears e = ears; if (e != null) e.close(); super.onDestroy(); }

    // ---- an even beat: 60 pictures on a screen of 120 come at every second beat, so all stay on the screen just as long
    @Override public void doFrame(long ns) {
        if (!run) return; Choreographer.getInstance().postFrameCallback(this); float hz = getWindowManager().getDefaultDisplay().getRefreshRate(); int n = Math.max(1, Math.round(hz / Math.max(1, want)));
        if (++beats >= n) { beats = 0; beat = ns; view.requestRender(); }
    }
    /** things older phones don't have, apart, so that they never look at them */
    private static final class New {
        static void fill(Window w) { w.setDecorFitsSystemWindows(false); }
        static int round(WindowInsets i) { int r = 0; for (int k = 0; k < 4; k++) { RoundedCorner c = i.getRoundedCorner(k); if (c != null) r = Math.max(r, c.getRadius()); } return r; }
    }

    // ---- fingers: noted here, handed over by the drawing thread. Four numbers each
    private void note(int finger, int action, float x, float y) { post.add(Post.TOUCH, finger, action, x, y, 0, 0, 0); }
    @Override public boolean onTouch(View v, MotionEvent e) {
        int a = e.getActionMasked(), i = e.getActionIndex();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) note(e.getPointerId(i), 0, e.getX(i), e.getY(i));
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) note(e.getPointerId(i), 2, e.getX(i), e.getY(i));
        else if (a == MotionEvent.ACTION_MOVE) for (int k = 0; k < e.getPointerCount(); k++) note(e.getPointerId(k), 1, e.getX(k), e.getY(k));
        else if (a == MotionEvent.ACTION_CANCEL) for (int k = 0; k < 12; k++) note(k, 2, 0, 0);
        return true;
    }

    // ---- hands and ears
    /** a pad was plugged in or first used; from Android's thread */
    void pad(final String name, final int vendor, final float[][] r, final boolean keyC) { view.queueEvent(new Runnable() { public void run() {
        if (game == 0) return; Native.range(game, -1, 0, 0, 0); for (int i = 0; i < r.length; i++) if (r[i] != null) Native.range(game, i, r[i][0], r[i][1], r[i][2]); say(1, name == null ? "" : name); Native.pad(game, vendor, keyC ? 1 : 0); } }); }
    /** words for the game, eight plain letters at a time; drawing thread. See Native.word */
    private void say(int what, String s) { int part = 0; for (int i = 0; ; i += 8) { long l = 0; for (int k = 0; k < 8 && i + k < s.length(); k++) { char c = s.charAt(i + k); l |= (long) (c >= 32 && c < 127 ? c : ' ') << 8 * k; } boolean end = i + 8 >= s.length(); if (end && part == 0) { Native.word(game, what, 0, l); Native.word(game, what, 2, 0); return; } Native.word(game, what, end ? 2 : part, l); if (end) return; part = 1; } }
    private void hear() { Ears e = ears; if (e != null) e.quiet(!here || (wished & 128) == 0); }
    /** the game is there now, once: what needs it can begin. Drawing thread */
    private void begin() {
        up = true; Native.tell(game, 0, tilt.there() ? 1 : 0); String v = "?"; try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { /* stays ? */ } say(5, v); say(6, Build.MANUFACTURER + " " + Build.MODEL);
        long box = Native.ears(game); if (box != 0) { wished |= 128; Ears e = new Ears(box); ears = e; hear(); e.start(); }
        runOnUiThread(new Runnable() { public void run() { if (!over && pads == null) pads = new PadInput(Main.this, post); } });
    }
    /** after every picture: what the game wants of the phone, see Native.wish */
    private void hands() {
        final int w = Native.wish(game), was = wished; wished = w & ~(4 | 32 | 64); shake.feel(Native.feel(game, 0), Native.feel(game, 1), (int) Native.feel(game, 2), (w & 8) != 0);
        if (((w ^ was) & 128) != 0) hear();
        if (((w ^ was) & (1 | 2 | 16)) != 0 || (w & (4 | 32 | 64)) != 0) { if ((w & ~was & 1) != 0) Native.lean(game, -1, 0, 0, 0, 0, 0, 0); runOnUiThread(new Runnable() { public void run() {
            if (((w ^ was) & 1) != 0) tilt.send(here && (w & 1) != 0); if (((w ^ was) & 2) != 0 || (w & 4) != 0) shake.stiff((w & 2) != 0, (w & 4) != 0); if (((w ^ was) & 16) != 0) screen.shape((w & 16) != 0 ? 1 : 0); if ((w & 32) != 0) screen.move(); if ((w & 64) != 0) plate(); } }); }
        if (screens != screen.others) Native.tell(game, 1, screens = screen.others); if (hertz != screen.most) Native.tell(game, 2, hertz = screen.most);
        if (++count % 20 == 0) for (int i = 0; i < 3; i++) { String t = shake.info(i); if (!t.equals(told3[i])) { told3[i] = t; say(2 + i, t); } }
    }
    /** the phone's own keyboard for the number plate */
    private void plate() {
        final EditText t = new EditText(this); t.setSingleLine(true); t.setHint("Up to 8 letters and digits"); t.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); t.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI); t.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16)});
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Number plate").setView(t).setNegativeButton("Cancel", null).setPositiveButton("OK", new DialogInterface.OnClickListener() { public void onClick(DialogInterface x, int k) { final String s = t.getText().toString(); view.queueEvent(new Runnable() { public void run() { if (game != 0) say(0, s.length() == 0 ? "-" : s); } }); } }).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); d.show(); t.requestFocus();
    }

    // ---- drawing thread
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig c) {
        try {
            if (game == 0) {
                log = new File(getFilesDir(), "blood.log"); log.delete(); logFd = ParcelFileDescriptor.open(log, ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_APPEND | ParcelFileDescriptor.MODE_READ_WRITE); data = getAssets().openFd("data.pack");
                game = Native.open(data.getParcelFileDescriptor().getFd(), data.getStartOffset(), logFd.getFd()); if (game == 0) { fail("The game could not open its data."); return; }
                try { save = ParcelFileDescriptor.open(new File(getFilesDir(), "save.txt"), ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_READ_WRITE); Native.save_file(game, save.getFd()); } catch (Exception e) { log("nothing can be saved: " + e); } catch (UnsatisfiedLinkError e) { log("this library can't save yet"); }
                if (demo) Native.demo(game); mail = Native.mail(game); Thread t = new Thread(null, this, "land", 8 << 20); t.setPriority(Thread.NORM_PRIORITY - 1); t.setDaemon(true); t.start();
            }
            Log.i(TAG, "phone " + Build.SUPPORTED_ABIS[0] + ", " + gl.glGetString(GL10.GL_RENDERER) + ", " + gl.glGetString(GL10.GL_VERSION)); last = 0; ok = Native.start(game) == 1; if (!ok) fail("The graphics could not start.");
        } catch (Throwable t) { Log.e(TAG, "STOP", t); fail("Could not start: " + t); }
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        this.w = w; this.h = h; edged = true; runOnUiThread(new Runnable() { public void run() { edges(view.getRootWindowInsets()); screen.want(want); } });
    }
    /** what the camera hole and round corners take from the picture; the free strips of a 16:9 picture take some of it over */
    private void trim() { edged = false; int[] e; synchronized (this) { e = edge; } int b = screen.bar; Native.edges(game, Math.max(0, e[0] - b), Math.max(0, e[1] - b), b == 0 ? e[2] : 0); }
    @Override public void onDrawFrame(GL10 gl) {
        if (!ok || game == 0) { gl.glClearColor(0, 0, 0, 1); gl.glClear(GL10.GL_COLOR_BUFFER_BIT); post.deliver(0); return; }
        if (edged) trim(); post.deliver(up ? game : 0); long now = beat; float dt = last == 0 || now <= last ? 0 : Math.min(.1f, (now - last) / 1e9f); last = now; final int f = Native.frame(game, w, h, dt); if (f < 1) { fail("The game had to stop."); return; }
        if (f != want) { want = f; runOnUiThread(new Runnable() { public void run() { screen.want(f); } }); }
        if (up) hands(); else if (Native.state(game) > 0) begin();
        if (!told && Native.state(game) == 2) { told = true; Log.i(TAG, "driving"); }
        frames++; long t = System.nanoTime(); if (since == 0) since = t; if (t - since > 1000000000L) { Log.i(TAG, "frames " + Math.round(frames * 1e9f / (t - since)) + " fps, " + w + " x " + h + ", graphics error " + gl.glGetError()); frames = 0; since = t; }
    }
    /** a message instead of a black picture */
    private void fail(String s) {
        ok = false; over = true; tell(); shake.pause(); Ears q = ears; if (q != null) q.close(); Log.e(TAG, "stopped: " + s); final String all = s + (stop == null ? "\nA fault in the game's own code." : "\n" + stop) + "\nPlease send a picture of this.";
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

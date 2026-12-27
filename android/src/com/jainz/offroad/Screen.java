package com.jainz.offroad;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Gdx;

/** The window on whatever screen it is shown: phone, monitor, glasses or a DeX window. Keeps the picture in the chosen shape, clear of a title bar, full screen where that is possible, and at a rate that divides evenly.
 *  The picture itself is one view; the 16:9 shape only makes that view smaller, so touches and mouse clicks need no sums. */
final class Screen {
    private final Activity a; private final View pic, box; private final Pacer pacer; private int shape, asked, display = -1, want = 60; /** the most pictures a second this screen offers */ volatile int most; private float rate; /** pixels left free at each side */ volatile int bar; /** see Platform.screens */ volatile int others; private final DisplayManager dm; private final DisplayManager.DisplayListener watch;

    Screen(Activity a, View pic, Pacer p) {
        this.a = a; this.pic = pic; pacer = p; dm = (DisplayManager) a.getSystemService(Activity.DISPLAY_SERVICE); watch = new DisplayManager.DisplayListener() { public void onDisplayAdded(int i) { count(); } public void onDisplayRemoved(int i) { count(); } public void onDisplayChanged(int i) { count(); if (i == display) changed(); } }; dm.registerDisplayListener(watch, new Handler(Looper.getMainLooper())); box = a.findViewById(android.R.id.content); if (Build.VERSION.SDK_INT >= 26) pic.setDefaultFocusHighlightEnabled(false);
        box.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { if (r - l != or - ol || b - t != ob - ot) later(); } }); changed();
        int[] keys = {Input.Keys.LEFT, Input.Keys.RIGHT, Input.Keys.UP, Input.Keys.DOWN, Input.Keys.SPACE, Input.Keys.TAB, Input.Keys.ESCAPE}; for (int k : keys) Gdx.input.setCatchKey(k, true); // so that Android doesn't also use them, for example Escape as a second Back
    }
    private void later() { box.post(new Runnable() { public void run() { fit(); } }); }
    void shape(int s) { shape = s; fit(); }
    private void fit() {
        int w = box.getWidth() - box.getPaddingLeft() - box.getPaddingRight(), h = box.getHeight() - box.getPaddingTop() - box.getPaddingBottom(), vw = -1, vh = -1; if (w <= 0 || h <= 0) return;
        if (shape == 1 && Math.abs(w * 9 - h * 16) > h / 8) { if (w * 9 > h * 16) vw = h * 16 / 9; else vh = w * 9 / 16; } bar = vw > 0 ? (w - vw) / 2 : 0;
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) pic.getLayoutParams(); if (p.width == vw && p.height == vh && p.gravity == Gravity.CENTER) return; p.width = vw; p.height = vh; p.gravity = Gravity.CENTER; pic.setLayoutParams(p); App.log("picture " + (vw < 0 ? w : vw) + "x" + (vh < 0 ? h : vh) + " in " + w + "x" + h);
    }
    /** the title bar of a window may not cover the speed */
    void insets(WindowInsets i) { if (i == null || Build.VERSION.SDK_INT < 30) return; int t = New.title(i); if (t != box.getPaddingTop()) { box.setPadding(0, t, 0, 0); later(); } }
    void focus() { pic.requestFocus(); if (Build.VERSION.SDK_INT >= 30) New.hide(a.getWindow()); changed(); used(); }
    /** maybe another screen now */
    void changed() {
        try {
            Display d = a.getWindowManager().getDefaultDisplay(); if (d.getDisplayId() != display) { display = d.getDisplayId(); Display.Mode m = d.getMode(); App.log("screen " + display + " " + d.getName() + ", " + m.getPhysicalWidth() + "x" + m.getPhysicalHeight() + " at " + Math.round(d.getRefreshRate()) + " Hz"); even(d, m); count(); }
            if (Math.abs(d.getRefreshRate() - rate) > .5f) { rate = d.getRefreshRate(); pacer.rate(rate); } later();
        } catch (Throwable e) { App.log("screen " + e); }
    }
    /** the player wants this many pictures a second */
    void want(int fps) { if (want == fps && most > 0) return; want = fps; try { Display d = a.getWindowManager().getDefaultDisplay(); even(d, d.getMode()); } catch (Throwable e) { App.log("rate " + e); } }
    void close() { dm.unregisterDisplayListener(watch); }
    private Display other() { for (Display d : dm.getDisplays()) if (d.getDisplayId() != display && (display == Display.DEFAULT_DISPLAY ? d.isValid() && (d.getFlags() & Display.FLAG_PRIVATE) == 0 && d.getState() != Display.STATE_OFF : d.getDisplayId() == Display.DEFAULT_DISPLAY)) return d; return null; }
    private void count() { try { int n = display > 0 ? 2 : other() != null ? 1 : 0; if (n != others) App.log(n == 0 ? "one screen" : n == 1 ? "another screen is there: " + other().getName() : "on the other screen"); others = n; } catch (Throwable e) { others = 0; } }
    /** A mirrored phone picture never fills a 16:9 monitor. Opened on the monitor itself the game has all of it, at the monitor's own size, and a controller drives it. The game goes on running, only its window moves. */
    void move() {
        try { Display d = other(); if (d == null) return; Intent i = new Intent(a, MainActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); a.startActivity(i, ActivityOptions.makeBasic().setLaunchDisplayId(d.getDisplayId()).toBundle()); App.log("to screen " + d.getDisplayId()); }
        catch (Throwable e) { App.log("can't move: " + e); android.widget.Toast.makeText(a, "This phone doesn't let the game open there. Samsung DeX can.", android.widget.Toast.LENGTH_LONG).show(); }
    }
    /** 60 pictures a second need a screen of 60, 120 or so: at 90 Hz or 75 Hz ask for that where the same size offers it. For 120 ask for 120, or a multiple of it, or else the fastest there is */
    private void even(Display d, Display.Mode m) {
        int id = 0; float top = 0, best = 0; for (Display.Mode x : d.getSupportedModes()) if (x.getPhysicalWidth() == m.getPhysicalWidth() && x.getPhysicalHeight() == m.getPhysicalHeight()) { float r = x.getRefreshRate(), good = r > 119 && whole(r / 2) ? 1000 - r : r; top = Math.max(top, r); if (want > 60 && r > 61 && good > best) { best = good; id = x.getModeId(); } } most = Math.round(top);
        if (want <= 60 && !whole(m.getRefreshRate())) for (Display.Mode x : d.getSupportedModes()) if (x.getPhysicalWidth() == m.getPhysicalWidth() && x.getPhysicalHeight() == m.getPhysicalHeight() && whole(x.getRefreshRate())) id = x.getModeId();
        WindowManager.LayoutParams p = a.getWindow().getAttributes(); if (p.preferredDisplayModeId != id) { App.log("asks for mode " + id + ", " + want + " a second, the screen has up to " + most); p.preferredDisplayModeId = id; a.getWindow().setAttributes(p); }
    }
    private static boolean whole(float r) { float k = r / 60; return k > .9f && Math.abs(k - Math.round(k)) < .02f * k; }
    /** a desktop such as DeX may open the game in a window: ask for the whole screen, once at the start and once more at the first press, as some versions only allow it then. After that the window is the player's */
    void used() { if (Build.VERSION.SDK_INT < 34 || asked > 1 || !a.hasWindowFocus()) return; if (!a.isInMultiWindowMode()) return; asked++; Full.ask(a, this); }

    private static final class New {
        static int title(WindowInsets i) { try { return i.getInsets(WindowInsets.Type.captionBar()).top; } catch (Throwable e) { return 0; } }
        static void hide(Window w) { try { WindowInsetsController c = w.getInsetsController(); if (c == null) return; c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); } catch (Throwable e) { /* the bars stay */ } }
    }
    private static final class Full {
        static void ask(Activity a, final Screen s) { try { a.requestFullscreenMode(Activity.FULLSCREEN_MODE_REQUEST_ENTER, new OutcomeReceiver<Void, Throwable>() { public void onResult(Void v) { s.asked = 9; App.log("whole screen"); } public void onError(Throwable e) { App.log("stays a window: " + e.getMessage()); } }); } catch (Throwable e) { App.log("stays a window: " + e); } }
    }
}

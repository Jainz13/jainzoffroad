package com.jainz.offroad;

import android.os.Build;
import android.os.Bundle;
import android.view.*;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

public class MainActivity extends AndroidApplication implements Platform {
    private boolean shown, ready; private Tilt tilt; private PadInput pads; private final int[] edge = new int[3];

    @Override protected void onCreate(Bundle b) {
        App.write("start.txt", "", false); wide(); super.onCreate(b); App.log("activity open");
        try {
            tilt = new Tilt(this);
            AndroidApplicationConfiguration c = new AndroidApplicationConfiguration();
            c.useGL30 = true;
            c.useAccelerometer = false; // steering by tilting reads its own sensor, see Tilt
            c.useCompass = false;
            c.useGyroscope = false;
            c.useImmersiveMode = true;
            c.useWakelock = true;
            c.renderUnderCutout = true;
            c.depth = 16;
            c.stencil = 0;
            c.numSamples = 0;
            OffroadGame g = new OffroadGame(this); g.safe = getIntent().getBooleanExtra("safe", false); g.demo = getIntent().getStringExtra("demo");
            initialize(new Pacer(this, g), c); pads = new PadInput(this, g.pads.pad); wide(); watchEdges(); App.log("engine open" + (g.safe ? ", safe start" : ""));
        } catch (Throwable e) { fatal(App.trace(e)); }
    }
    /** the picture also fills the strip beside the camera hole */
    private void wide() {
        Window w = getWindow(); if (Build.VERSION.SDK_INT < 28) return; WindowManager.LayoutParams p = w.getAttributes(); p.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(p);
        if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
    }
    /** which side the camera hole is on changes when the phone is turned round, without the picture changing size */
    private void watchEdges() { getWindow().getDecorView().setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { edges(i); return v.onApplyWindowInsets(i); } }); }
    private void edges(WindowInsets i) {
        if (i == null || Build.VERSION.SDK_INT < 28) return; DisplayCutout c = i.getDisplayCutout(); int l = c == null ? 0 : c.getSafeInsetLeft(), r = c == null ? 0 : c.getSafeInsetRight(), k = 0;
        if (Build.VERSION.SDK_INT >= 31) for (int q = 0; q < 4; q++) { RoundedCorner o = i.getRoundedCorner(q); if (o != null) k = Math.max(k, o.getRadius()); }
        if (l != edge[0] || r != edge[1] || k != edge[2]) { edge[0] = l; edge[1] = r; edge[2] = k; App.log("edges left " + l + ", right " + r + ", corners " + k); }
    }
    @Override public int edge(int which) { return edge[which]; }
    @Override public boolean canTilt() { return tilt != null && tilt.there(); }
    @Override public void tilt(TiltSteer to) { if (tilt != null) tilt.send(to); }

    // a game controller comes before everything else, see PadInput
    @Override public boolean dispatchKeyEvent(KeyEvent e) { return pads != null && pads.key(e) || super.dispatchKeyEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return pads != null && pads.motion(e) || super.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { return pads != null && pads.touchPad(e) || super.dispatchTouchEvent(e); }
    @Override protected void onDestroy() { if (pads != null) pads.close(); super.onDestroy(); }

    @Override protected void onPause() { if (!shown && !ready) App.log("LEFT while loading"); super.onPause(); }

    @Override public void fatal(final String text) {
        if (shown) return; shown = true;
        runOnUiThread(new Runnable() { public void run() { App.crashed(MainActivity.this, text); finish(); } });
    }
    @Override public void log(String s) { if (s.startsWith("READY")) ready = true; App.log(s); }
    @Override public String device() { return StartActivity.device(); }
}
